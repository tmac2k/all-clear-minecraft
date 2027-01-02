package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.story.FacsimileScaling;
import com.tmac2k.allclear.story.OwnVoice;
import com.tmac2k.allclear.story.RestlessScaling;
import com.tmac2k.allclear.story.Scenes;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryEvents;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.design.CanopyStation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The hold (Line of Sight, slice E): the player has pulled the carrier lever. STEWARD sends its people up the stairs,
 * once. When the last of them is down the carrier goes with them, and it is over. One lever, one fight.
 *
 * <p>There is no clock in it anywhere, shown or hidden: nobody comes until there is somebody to meet, nothing is lost
 * by walking away, and it cannot be failed.
 *
 * <p>Nobody dies of it: whoever falls is carried back to the lockers and loses nothing. A restart in the middle picks
 * up where it was.
 */
public final class CanopyHold {
    private CanopyHold() {}

    /** (2 was a try that had failed, in worlds from before a hold could not be: it is taken up again as ACTIVE.) */
    public static final int IDLE = 0, ACTIVE = 1, DONE = 3;
    static final int STEP = 5;
    /** From the lever to STEWARD's people stepping onto the floor: the stair doors are heard first. */
    static final int ARRIVE_TICKS = 60;
    public static final int FREEZE_TICKS = 100;
    public static final String SQUAD_TAG = "allclear_canopy_hold", SERIAL_TAG = "allclear_canopy_hold_n";
    /** Per player: the hold (its serial) they stood aboard for. Only they are caught when they fall, and kept from dying. */
    public static final String IN_HOLD_TAG = "CanopyInHold";
    /** The two stair shafts' landings in the core (north-east, south-west), and their doors. */
    static final double[][] SHAFT = {{10.5, 25, -10.5}, {-9.5, 25, 10.5}};
    static final int[][] SHAFT_DOOR = {{9, 25, -10}, {-9, 25, 10}};

    /** How long nobody of STEWARD's has been left standing, in ticks. Not saved. */
    private static int quiet;
    private static ServerBossEvent bar;
    private static final Map<UUID, Long> TOLD = new HashMap<>();

    static void init(IEventBus bus) {
        bus.addListener(CanopyHold::onDamage);
        bus.addListener(CanopyHold::onPlace);
        bus.addListener(CanopyHold::onBucket);
        bus.addListener(CanopyHold::onBucketUse);
    }

    static void clear() {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
        quiet = 0;
        TOLD.clear();
    }

    public static boolean active(Canopy.Data d) {
        return d.story.getInt(CanopyStory.HOLD) == ACTIVE;
    }

    /** STEWARD's people are here, or on the stairs. */
    public static boolean busy(ServerLevel level, Canopy.Data d) {
        return d.story.getInt("Due") > 0 || !squad(level, d).isEmpty();
    }

    // ---------------------------------------------------------------- telling

    /** A line that must land on time: it goes ahead of whatever is waiting. */
    private static void urgent(ServerPlayer p, String id, int voice) {
        Thoughts.again(p, id, voice);
    }

    /** Colour, not news: dropped when the player already has lines waiting. */
    private static void flavour(ServerPlayer p, String id, int voice) {
        if (Thoughts.queued(p) == 0) Thoughts.speak(p, id, voice);
    }

    private static void sound(ServerLevel level, Canopy.Data d, int x, int y, int z, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, d.origin.offset(x, y, z), sound, SoundSource.BLOCKS, volume, pitch);
    }

    private static int[] local(Canopy.Data d, Entity e) {
        return new int[]{e.getBlockX() - d.origin.getX(), e.getBlockY() - d.origin.getY(), e.getBlockZ() - d.origin.getZ()};
    }

    /** In the Switching Core: level 3 of the hub. */
    static boolean inCore(Canopy.Data d, Entity e) {
        int[] l = local(d, e);
        return l[1] >= 24 && l[1] < 32 && (long) l[0] * l[0] + (long) l[2] * l[2] <= 24 * 24;
    }

    private static Vec3 shaft(Canopy.Data d, int i) {
        return new Vec3(d.origin.getX() + SHAFT[i][0], d.origin.getY() + SHAFT[i][1], d.origin.getZ() + SHAFT[i][2]);
    }

    /** Everyone who had a hand in it, wherever they are when it ends: they are owed the ending. */
    static void took(Canopy.Data d, ServerPlayer p) {
        ListTag list = d.story.getList("Took", Tag.TAG_STRING);
        StringTag id = StringTag.valueOf(p.getUUID().toString());
        if (list.contains(id)) return;
        list.add(id);
        d.story.put("Took", list);
        d.setDirty();
    }

    static boolean tookPart(Canopy.Data d, ServerPlayer p) {
        return d.story.getList("Took", Tag.TAG_STRING).contains(StringTag.valueOf(p.getUUID().toString()));
    }

    static boolean participant(Canopy.Data d, ServerPlayer p) {
        return StoryEvents.data(p).getInt(IN_HOLD_TAG) == d.story.getInt("Serial") && d.story.getInt("Serial") != 0;
    }

    // ---------------------------------------------------------------- start, finish

    /** The lever is pulled: STEWARD sends its people, once. */
    public static void start(ServerLevel level, Canopy.Data d, ServerPlayer by) {
        CompoundTag s = d.story;
        clear();
        s.putInt(CanopyStory.HOLD, ACTIVE);
        s.putInt("Serial", s.getInt("Serial") + 1);
        s.putInt("Elapsed", 0);
        s.putInt("LoopAt", 0);
        s.putInt("Falls", 0);
        for (FacsimileEntity f : squad(level, d)) f.discard();
        for (FacsimileEntity f : hubStaff(level, d)) f.setNoAi(false);
        s.remove("FreezeUntil");
        s.remove("ThawLine");
        tidy(level, d);
        sound(level, d, 0, 26, -7, SoundEvents.BEACON_POWER_SELECT, 2F, 0.5F);
        for (ServerPlayer p : CanopyStory.aboard(level, d)) {
            if (Canopy.aboard(p)) StoryEvents.data(p).putInt(IN_HOLD_TAG, s.getInt("Serial"));
            took(d, p);
            Thoughts.drop(p, "canopy_");                                 // whatever was still waiting to be said is not what matters now
            urgent(p, "canopy_fight", Thoughts.STEWARD);
        }
        send(level, d);
        Canopy.refresh(level);
    }

    /** They are on the stairs: heard first, and stepping out only once there is somebody in the hub to meet. */
    private static void send(ServerLevel level, Canopy.Data d) {
        d.story.putInt("Due", ARRIVE_TICKS);
        d.story.putBoolean("Fighting", true);
        d.setDirty();
        for (int[] door : SHAFT_DOOR) for (int k = 0; k < 3; k++) Scenes.after(1 + k * 8, () -> sound(level, d, door[0], door[1], door[2], SoundEvents.IRON_GOLEM_STEP, 3F, 0.7F));
    }

    /** Clears what somebody left anywhere in the core: nothing placed may shield a stair or a player. */
    private static void tidy(ServerLevel level, Canopy.Data d) {
        for (BlockPos at : BlockPos.betweenClosed(d.origin.offset(-22, 25, -22), d.origin.offset(22, 30, 22))) {
            int x = at.getX() - d.origin.getX(), z = at.getZ() - d.origin.getZ();
            if (x * x + z * z > 22.5 * 22.5) continue;
            BlockState have = level.getBlockState(at);
            if (have.isAir() || Canopy.isHull(level, at)) continue;
            if (have.liquid()) level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            else level.destroyBlock(at, true);
        }
        vehicles(level, d);
    }

    /** Boats and minecarts in the core come apart into themselves: nobody is parked in one, and no door is blocked by one. */
    private static void vehicles(ServerLevel level, Canopy.Data d) {
        for (var v : level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.VehicleEntity.class, new AABB(d.origin).inflate(24, 0, 24).move(0, 24, 0).expandTowards(0, 8, 0)))
            if (inCore(d, v)) v.hurt(level.damageSources().generic(), 1000F);
    }

    /** What a hold says while it runs. Dropped when it stops: everything else waiting to be said still has its turn. */
    private static final String[] HOLD_LINES = {"canopy_fight", "canopy_loop", "canopy_back", "canopy_offer_"};

    private static void hush(ServerPlayer p) {
        for (String line : HOLD_LINES) Thoughts.drop(p, line);
    }

    /** The end of the dark at first contact: the lights come back where there is power for them. */
    private static void lightsBack(ServerLevel level, Canopy.Data d) {
        CompoundTag s = d.story;
        Canopy.set(level, CanopyStation.BLACKOUT, false);
        if (s.getInt(CanopyStory.HOLD) == DONE && (s.getInt(CanopyStory.OFFER) == CanopyStory.ACCEPTED || s.getInt(CanopyStory.ROUTE) != CanopyStory.POWER))
            Canopy.set(level, CanopyStation.HUB_POWER, true);
        Canopy.refresh(level);
    }

    /**
     * It is over: the carrier is down (or, the offer taken, STEWARD has sent the message itself). The loop cuts
     * mid-word, everything in the hub stops where it stands, the lights go out but one amber lamp over the console,
     * four seconds of nothing, and then a person.
     */
    public static void finish(ServerLevel level, Canopy.Data d, boolean accepted) {
        CompoundTag s = d.story;
        if (s.getInt(CanopyStory.HOLD) == DONE) return;
        long now = level.getGameTime();
        s.putInt(CanopyStory.HOLD, DONE);
        s.putLong("BarUntil", now + FREEZE_TICKS);
        d.bits &= ~(3L << CanopyStation.OUTER_BIT | 15L << CanopyStation.DOOR_BIT | CanopyStation.ALARM | CanopyStation.BRAKED | CanopyStation.DIMS | CanopyStation.MENDS | CanopyStation.HUB_POWER);
        d.bits |= CanopyStation.CONTACT | CanopyStation.BLACKOUT;                   // real darkness, and one amber lamp
        if (accepted) d.bits |= CanopyStation.AMBER | CanopyStation.EXTERIOR | CanopyStation.PYLONS;      // all eight, back in step
        else d.bits = d.bits & ~(CanopyStation.PYLONS | CanopyStation.EXTERIOR | CanopyStation.SPLICED | 15L << CanopyStation.RELIT_SHIFT) | CanopyStation.AMBER;
        if (!accepted) d.bits = CanopyStation.afterCarrier(d.bits);                  // STEWARD says the ring is dark now, and it is, inside too
        d.setDirty();
        freeze(level, d, now, "dialogue.allclear.settler.canopy.greet");
        ServerBossEvent keep = bar;
        bar = null;
        clear();
        bar = keep;
        Canopy.tellSky(level.getServer());
        Canopy.refresh(level);
        AllClearState.get(level.getServer()).firstTime("carrier_cut");
        BlockPos console = d.origin.offset(CanopyStation.CONSOLE);
        // The lights come back with the people (where there is power for them).
        Scenes.after(FREEZE_TICKS + 120, () -> {
            if (d.origin != null) lightsBack(level, d);
        });
        CanopyStory.afterSigns(level, d, accepted);
        List<ServerPlayer> aboard = CanopyStory.aboard(level, d);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            boolean here = aboard.contains(p);
            if (!here && !tookPart(d, p)) continue;
            CanopyStory.catchUp(p, d, false);
            StoryEvents.data(p).putBoolean(CanopyStory.SEALED_TAG, true);
            if (!here) continue;
            hush(p);
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            p.removeEffect(MobEffects.DARKNESS);
            boolean met = Story.has(p, "marian_contact");                       // on Mars already, or on the line some other way
            p.connection.send(new ClientboundStopSoundPacket(null, null));
            // After the hush, or it would silence her too.
            if (!accepted && !met) Thoughts.again(p, "canopy_loop_cut", Thoughts.MARIAN);      // while STEWARD sent it there was no loop to cut
            if (!Story.has(p, "marian_contact")) Story.award(p, "mission_link");
            Scenes.after(p, 80, () -> Thoughts.again(p, "canopy_marian_clear", Thoughts.MARIAN));
            if (!met) Scenes.after(p, 150, () -> Thoughts.think(p, "marian_human"));
            if (!met) Scenes.after(p, 280, () -> {
                Thoughts.say(p, "marian_2", Thoughts.MARIAN);
                Thoughts.say(p, "marian_3", Thoughts.MARIAN);
            });
            Scenes.after(p, 340, () -> {
                if (!Story.has(p, "marian_contact")) OwnVoice.answered(p, console, "canopy_marian_go");
            });
            Scenes.after(p, 900, () -> {
                Thoughts.speak(p, accepted ? "canopy_after_accept_1" : "canopy_after_1", Thoughts.STEWARD);
                Thoughts.speak(p, accepted ? "canopy_after_accept_2" : "canopy_after_2", Thoughts.STEWARD);
            });
        }
    }

    /** Everything of STEWARD's in the hub stops where it stands; five seconds later its people turn and go. */
    private static void freeze(ServerLevel level, Canopy.Data d, long now, String staffLine) {
        d.story.putLong("FreezeUntil", now + FREEZE_TICKS);
        d.story.putString("ThawLine", staffLine);
        for (FacsimileEntity f : squad(level, d)) {
            f.setTarget(null);
            f.getNavigation().stop();
            f.removeEffect(MobEffects.GLOWING);
            f.setNoAi(true);
        }
        for (FacsimileEntity f : hubStaff(level, d)) {
            f.getNavigation().stop();
            f.setNoAi(true);
        }
    }

    static List<FacsimileEntity> hubStaff(ServerLevel level, Canopy.Data d) {
        return level.getEntitiesOfClass(FacsimileEntity.class, new AABB(d.origin).inflate(26, 0, 26).expandTowards(0, 40, 0), f -> Canopy.isStaff(f) && !Canopy.isGreeter(f));
    }

    public static List<FacsimileEntity> squad(ServerLevel level, Canopy.Data d) {
        return level.getEntitiesOfClass(FacsimileEntity.class, new AABB(d.origin).inflate(170, 80, 170), f -> f.isAlive() && f.getTags().contains(SQUAD_TAG));
    }

    /** Figures of a hold that is no longer running (the station unloaded under them, a restart) are not left aboard. */
    static void sweep(ServerLevel level, Canopy.Data d) {
        CompoundTag s = d.story;
        int hold = s.getInt(CanopyStory.HOLD), serial = s.getInt("Serial");
        long now = level.getGameTime(), thaw = s.getLong("FreezeUntil");
        if ((d.bits & CanopyStation.BLACKOUT) != 0 && now > s.getLong("BarUntil") + 400) lightsBack(level, d);      // a stop in the dark seconds: they still come back
        if (hold == DONE) CanopyStory.afterSigns(level, d, s.getInt(CanopyStory.OFFER) == CanopyStory.ACCEPTED);
        if (hold != ACTIVE && thaw != 0 && now < thaw + 400) return;                        // still walking out
        for (FacsimileEntity f : squad(level, d))
            if (hold != ACTIVE || f.getPersistentData().getInt(SERIAL_TAG) != serial) f.discard();
        if (hold != ACTIVE) for (FacsimileEntity f : hubStaff(level, d)) if (f.isNoAi()) f.setNoAi(false);
    }

    // ---------------------------------------------------------------- the tick

    /** The players in the hub: the ones the hold is against. */
    static List<ServerPlayer> inHub(ServerLevel level, Canopy.Data d) {
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double dx = p.getX() - d.origin.getX(), dz = p.getZ() - d.origin.getZ(), y = p.getY() - d.origin.getY();
            if (dx * dx + dz * dz <= 30 * 30 && y >= -2 && y <= 44) here.add(p);
        }
        return here;
    }

    public static void tick(ServerLevel level, Canopy.Data d) {
        CompoundTag s = d.story;
        if (s.getInt(CanopyStory.HOLD) == 2) s.putInt(CanopyStory.HOLD, ACTIVE);      // a failed try, saved before holds could not be failed
        if (!active(d)) {
            idle(level, d);
            return;
        }
        long now = level.getGameTime();
        List<ServerPlayer> here = inHub(level, d);
        int serial = s.getInt("Serial");
        for (ServerPlayer p : CanopyStory.aboard(level, d))
            if (Canopy.aboard(p)) {
                StoryEvents.data(p).putInt(IN_HOLD_TAG, serial);
                took(d, p);
            }
        if (now % 20 < STEP) vehicles(level, d);
        int elapsed = s.getInt("Elapsed") + STEP;
        s.putInt("Elapsed", elapsed);
        d.setDirty();
        List<FacsimileEntity> squad = new ArrayList<>(squad(level, d));
        // Only the people sent for this fight count: any left from another go, so that beating or losing them ends nothing.
        squad.removeIf(f -> {
            if (f.getPersistentData().getInt(SERIAL_TAG) == serial) return false;
            f.discard();
            return true;
        });
        // A hold saved between two links, from when there were links to pull: they come up once, and that is the end of it.
        if (!s.getBoolean("Fighting") && squad.isEmpty() && s.getInt("Due") == 0) send(level, d);
        s.putBoolean("Fighting", true);
        // They come up the stairs only while there is somebody to meet.
        if (s.getInt("Due") > 0 && !here.isEmpty()) {
            s.putInt("Due", Math.max(0, s.getInt("Due") - STEP));
            if (s.getInt("Due") == 0) {
                int of = squadOf(here.size(), s.getInt("Falls"));
                arrive(level, d, 0, (of + 1) / 2);
                arrive(level, d, 1, of / 2);
                squad = squad(level, d);
            }
        }
        // All of them down, with somebody there to have done it: it is over. (Two seconds of it, so that people not yet loaded are not taken for beaten.)
        quiet = s.getInt("Due") == 0 && squad.isEmpty() && !here.isEmpty() && loaded(level, d) ? quiet + STEP : 0;
        if (quiet >= 40) {
            finish(level, d, false);
            return;
        }
        // The lights are down for it. No door in the room is shut.
        d.bits = d.bits & ~(CanopyStation.DIMS | CanopyStation.MENDS | CanopyStation.BRAKED | 3L << CanopyStation.OUTER_BIT | 15L << CanopyStation.DOOR_BIT) | CanopyStation.ALARM | 1L << CanopyStation.DIM_BIT;
        for (FacsimileEntity f : squad) {
            f.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));      // where they are, through any wall
            climb(d, f);
        }
        // A participant who goes over the side is brought back in. Nobody is ever pulled out of the sky on their way here.
        for (ServerPlayer p : CanopyStory.aboard(level, d))
            if (p.isAlive() && p.getY() < d.origin.getY() - 24 && participant(d, p) && p.getVehicle() == null && !p.isFallFlying()
                    && !p.gameMode.isCreative() && !p.isSpectator() && p.fallDistance > 4F) back(level, d, p);
        if (elapsed - s.getInt("LoopAt") >= 800) {
            s.putInt("LoopAt", elapsed);
            for (ServerPlayer p : here) if (!Story.has(p, "marian_contact")) flavour(p, "canopy_loop_" + (1 + elapsed / 800 % 3), Thoughts.MARIAN);
        }
        bars(level, d, squad.size());
    }

    /** Whether everybody who might be standing in the hub has been loaded with it. */
    private static boolean loaded(ServerLevel level, Canopy.Data d) {
        for (int cx = d.origin.getX() - 26 >> 4; cx <= d.origin.getX() + 26 >> 4; cx++)
            for (int cz = d.origin.getZ() - 26 >> 4; cz <= d.origin.getZ() + 26 >> 4; cz++)
                if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(cx, cz))) return false;
        return true;
    }

    /** A pillar of light on the carrier lever until it is pulled: what to use, seen from anywhere in the room. */
    private static void beam(ServerLevel level, Canopy.Data d) {
        if (inHub(level, d).stream().noneMatch(p -> inCore(d, p))) return;
        Vec3 at = Vec3.atCenterOf(d.origin.offset(CanopyStation.CONSOLE));
        for (double y = 0.7; y <= 4; y += 0.5) level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + y, at.z, 1, 0.05, 0.1, 0.05, 0);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.4, 0.4, 0.4, 0.01);
    }

    /** When it is over the bar says so for a moment, and STEWARD's people stand, then go. */
    private static void idle(ServerLevel level, Canopy.Data d) {
        CompoundTag s = d.story;
        boolean due = s.getInt(CanopyStory.HOLD) == DONE && inHub(level, d).stream().anyMatch(p -> inCore(d, p) && Story.has(p, "marian_contact") && !Story.has(p, "report_sent"));      // the report goes out from it too
        if ((s.getInt(CanopyStory.HOLD) == IDLE || due) && level.getGameTime() % 10 < STEP) beam(level, d);
        long now = level.getGameTime(), thaw = s.getLong("FreezeUntil");
        if (thaw != 0 && now >= thaw) {
            if (s.contains("ThawLine")) {
                String line = s.getString("ThawLine");
                s.remove("ThawLine");
                for (FacsimileEntity f : hubStaff(level, d)) {
                    f.setNoAi(false);
                    if (inCore(d, f)) for (ServerPlayer p : inHub(level, d)) if (inCore(d, p)) CanopyStory.says(p, f, line);
                }
            }
            List<FacsimileEntity> squad = squad(level, d);
            for (FacsimileEntity f : squad) {
                if (f.isNoAi()) {
                    f.setNoAi(false);
                    f.setTarget(null);
                    f.setRole(FacsimileEntity.Role.SETTLER);
                }
                int near = f.distanceToSqr(shaft(d, 0)) <= f.distanceToSqr(shaft(d, 1)) ? 0 : 1;
                Vec3 to = shaft(d, near);
                if (now % 20 < STEP) f.getNavigation().moveTo(to.x, to.y, to.z, 0.6);
                boolean seen = level.players().stream().anyMatch(p -> p.distanceToSqr(f) <= 24 * 24);
                if (!seen || f.distanceToSqr(to) <= 2.5 * 2.5 || now >= thaw + 400) f.discard();
            }
            if (squad.isEmpty() && now >= thaw + 400) s.remove("FreezeUntil");
        }
        if (now >= s.getLong("BarUntil")) {
            if (bar != null) bar.removeAllPlayers();
            bar = null;
            return;
        }
        if (bar == null) bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
        bar.setName(Component.translatable(CanopyStory.accepted(level.getServer()) ? "bossbar.allclear.canopy_sent" : "bossbar.allclear.canopy_down"));
        bar.setProgress(0F);
        bar.setColor(BossEvent.BossBarColor.WHITE);
        watch(bar, CanopyStory.aboard(level, d));
    }

    private static void watch(ServerBossEvent bar, List<ServerPlayer> watching) {
        for (ServerPlayer p : new ArrayList<>(bar.getPlayers())) if (!watching.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : watching) bar.addPlayer(p);
    }

    /** The one bar: in words, the one thing to do. */
    static Component task(int left) {
        return left > 0 ? Component.translatable("bossbar.allclear.canopy_stop", left) : Component.translatable("bossbar.allclear.canopy_coming");
    }

    private static void bars(ServerLevel level, Canopy.Data d, int left) {
        if (bar == null) bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        bar.setName(task(left));
        bar.setProgress(left == 0 ? 1F : Math.min(1F, left / (float) Math.max(1, d.story.getInt("Sent"))));
        bar.setColor(BossEvent.BossBarColor.RED);
        watch(bar, CanopyStory.aboard(level, d));
    }

    // ---------------------------------------------------------------- STEWARD's people

    /** How many come: three for one player, one more for each player more, and one fewer after three falls. */
    public static int squadOf(int players, int falls) {
        return 3 + Math.max(0, Math.min(3, players - 1)) - (falls >= 3 ? 1 : 0);
    }

    /** STEWARD's people step out of a stair shaft on the core's landing. */
    public static void arrive(ServerLevel level, Canopy.Data d, int shaft, int count) {
        List<ServerPlayer> here = inHub(level, d);
        Vec3 at = shaft(d, shaft);
        for (int k = 0; k < count; k++) {
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, BlockPos.containing(at), MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(FacsimileEntity.Role.SQUAD);
            f.setKind(FacsimileEntity.SquadKind.BRAWLER);
            FacsimileScaling.apply(f, RestlessScaling.milestone(level));
            f.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            f.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            if (!here.isEmpty()) f.setTarget(here.get(k % here.size()));
            for (EquipmentSlot slot : EquipmentSlot.values()) f.setDropChance(slot, 0F);
            // The way round to somebody in the other half is fifty blocks and more.
            var range = f.getAttribute(Attributes.FOLLOW_RANGE);
            if (range != null) range.setBaseValue(64);
            f.getNavigation().setMaxVisitedNodesMultiplier(4F);
            f.setPersistenceRequired();
            f.addTag(SQUAD_TAG);
            f.getPersistentData().putInt(SERIAL_TAG, d.story.getInt("Serial"));
        }
        sound(level, d, SHAFT_DOOR[shaft][0], SHAFT_DOOR[shaft][1], SHAFT_DOOR[shaft][2], SoundEvents.IRON_DOOR_OPEN, 2F, 0.7F);
        d.story.putInt("Sent", squad(level, d).size());
        d.setDirty();
    }

    /** The safety net: one of the hold's figures that has ended up anywhere but the core is brought back by the stairs, so none is ever out of reach. */
    private static void climb(Canopy.Data d, FacsimileEntity f) {
        if (!f.isAlive() || inCore(d, f)) {
            f.getPersistentData().remove("allclear_canopy_below");
            return;
        }
        int below = f.getPersistentData().getInt("allclear_canopy_below") + STEP;
        f.getPersistentData().putInt("allclear_canopy_below", below);
        if (below < 100) return;
        f.getPersistentData().remove("allclear_canopy_below");
        Vec3 to = shaft(d, f.getRandom().nextInt(2));
        f.fallDistance = 0;
        f.teleportTo(to.x, to.y, to.z);
    }

    // ---------------------------------------------------------------- the staff

    /** During a hold the staff cannot be hurt: they are not in it. */
    private static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof FacsimileEntity f) || !(f.level() instanceof ServerLevel level) || !Canopy.isStaff(f)) return;
        Canopy.Data d = Canopy.Data.get(level.getServer());
        if (d.origin != null && active(d)) event.setCanceled(true);
    }

    // ---------------------------------------------------------------- nothing left in the core

    private static boolean guarded(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return false;
        Canopy.Data d = Canopy.Data.get(sl.getServer());
        if (d.origin == null) return false;
        int hold = d.story.getInt(CanopyStory.HOLD);
        if (hold == DONE) return false;
        int x = pos.getX() - d.origin.getX(), y = pos.getY() - d.origin.getY(), z = pos.getZ() - d.origin.getZ();
        // Before the hold, only the core: nobody walls it up in advance. During it, the whole hub.
        return (hold == IDLE ? y >= 24 && y <= 31 : y >= 0 && y <= 40) && (long) x * x + (long) z * z <= 25 * 25;
    }

    private static void refuse(Entity e) {
        if (!(e instanceof ServerPlayer p)) return;
        long now = p.level().getGameTime();
        Long last = TOLD.put(p.getUUID(), now);
        if (last != null && now - last < 100) return;
        CanopyStory.bar(p, "message.allclear.canopy.no_placing");
    }

    /** A bucket empties where the player is looking, block or not, by a packet of its own: none is used by anyone standing here. */
    private static void onBucketUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getItemStack().getItem() instanceof BucketItem) || event.getEntity().isCreative() && event.getEntity().hasPermissions(2)) return;
        if (!guarded(event.getLevel(), event.getEntity().blockPosition())) return;
        event.setCanceled(true);
        refuse(event.getEntity());
    }

    /** Until the carrier is down nothing is put down in the core (nor, during a hold, in the hub): no walls round the lever, no box to sit in. */
    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level) || !guarded(level, event.getPos())) return;
        // A wrench that takes a block up is told here as putting air down. Refused, the block comes back and the player keeps the item too.
        if (event.getPlacedBlock().isAir()) return;
        if (event.getEntity() instanceof ServerPlayer p && p.gameMode.isCreative() && p.hasPermissions(2)) return;
        event.setCanceled(true);
        refuse(event.getEntity());
    }

    private static void onBucket(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getItemStack().getItem() instanceof BucketItem) || event.getEntity().isCreative() && event.getEntity().hasPermissions(2)) return;
        net.minecraft.core.Direction face = event.getFace() == null ? net.minecraft.core.Direction.UP : event.getFace();
        if (!guarded(event.getLevel(), event.getPos()) && !guarded(event.getLevel(), event.getPos().relative(face))) return;
        event.setCanceled(true);
        refuse(event.getEntity());
    }

    // ---------------------------------------------------------------- back to the lockers

    /** Carried back to the refuge lockers at the hub airlock, whole, with everything they had. Nothing is lost by it. */
    public static void back(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        BlockPos refuge = d.origin.offset(CanopyStation.REFUGE);
        p.stopRiding();
        p.teleportTo(level, refuge.getX() + 0.5, refuge.getY(), refuge.getZ() + 0.5, 90F, 0F);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.getPersistentData().putInt(Canopy.EXPOSURE_TAG, 0);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4, false, false, true));
        if (active(d)) {
            d.story.putInt("Falls", d.story.getInt("Falls") + 1);
            d.setDirty();
        }
        level.playSound(null, refuge, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1F, 0.8F);
        urgent(p, "canopy_back", Thoughts.STEWARD);
        CanopyStory.bar(p, "message.allclear.canopy.back");
    }
}

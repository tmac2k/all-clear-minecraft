package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.ai.facsimile.LinemanGoal;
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
import java.util.Iterator;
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
import net.minecraft.world.InteractionHand;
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
 * The hold (Line of Sight, slice E): the player has refused STEWARD's offer and is taking the carrier down by hand.
 * Three links round the Switching Core carry it. Pull one and it stays out; STEWARD sends its people, who hold the
 * others in; stop them and the next comes free. The third ends it.
 *
 * <p>There is no clock in it anywhere, shown or hidden. Nothing happens until the first link is pulled, nothing is
 * lost by standing still or walking away, and it cannot be failed: every step waits for the player to take it. One
 * bar says the one thing to do next, in words.
 *
 * <p>Nobody dies of it: whoever falls is carried back to the lockers and loses nothing. A restart in the middle picks
 * up where it was.
 */
public final class CanopyHold {
    private CanopyHold() {}

    /** (2 was a try that had failed, in worlds from before a hold could not be: it is taken up again as ACTIVE.) */
    public static final int IDLE = 0, ACTIVE = 1, DONE = 3;
    static final int STEP = 5;
    /** From a link coming out to STEWARD's people stepping onto the floor: the stair doors are heard first. */
    static final int ARRIVE_TICKS = 60;
    public static final int LINEMAN_HEALTH = 36, FREEZE_TICKS = 100;
    public static final String SQUAD_TAG = "allclear_canopy_hold", SERIAL_TAG = "allclear_canopy_hold_n";
    /** Per player: the hold (its serial) they stood aboard for. Only they are caught when they fall, and kept from dying. */
    public static final String IN_HOLD_TAG = "CanopyInHold";
    /** The two stair shafts' landings in the core (north-east, south-west), and their doors. */
    static final double[][] SHAFT = {{10.5, 25, -10.5}, {-9.5, 25, 10.5}};
    static final int[][] SHAFT_DOOR = {{9, 25, -10}, {-9, 25, 10}};

    private record Held(UUID holder, long until) {}
    private record Reach(UUID player, long at) {}

    private static ServerBossEvent bar;
    private static final Map<UUID, Held> HELD = new HashMap<>();
    private static final Map<UUID, Long> GRAB_AFTER = new HashMap<>(), TOLD = new HashMap<>();
    private static final Map<UUID, Reach> REACH = new HashMap<>();

    static void init(IEventBus bus) {
        bus.addListener(CanopyHold::onDamage);
        bus.addListener(CanopyHold::onPlace);
        bus.addListener(CanopyHold::onBucket);
        bus.addListener(CanopyHold::onBucketUse);
    }

    static void clear() {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
        HELD.clear();
        GRAB_AFTER.clear();
        TOLD.clear();
        REACH.clear();
    }

    public static boolean active(Canopy.Data d) {
        return d.story.getInt(CanopyStory.HOLD) == ACTIVE;
    }

    /** How many of the three links are out. */
    public static int out(Canopy.Data d) {
        return 3 - Long.bitCount(d.bits & CanopyStation.SPLICED);
    }

    static boolean in(Canopy.Data d, int link) {
        return (d.bits >> (CanopyStation.SPLICE_BIT + link) & 1) != 0;
    }

    /** STEWARD's people are here, or on the stairs: no link comes out until they are stopped. */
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

    public static void start(ServerLevel level, Canopy.Data d, ServerPlayer by) {
        CompoundTag s = d.story;
        clear();
        s.putInt(CanopyStory.HOLD, ACTIVE);
        s.putInt("Serial", s.getInt("Serial") + 1);
        s.putInt("Elapsed", 0);
        s.putInt("LoopAt", 0);
        s.putInt("Due", 0);
        s.putBoolean("Fighting", false);
        s.remove("FreezeUntil");
        s.remove("ThawLine");
        d.bits = (d.bits | CanopyStation.ALARM | CanopyStation.SPLICED) & ~(CanopyStation.CONTACT | CanopyStation.DIMS | CanopyStation.MENDS);
        d.setDirty();
        for (FacsimileEntity f : squad(level, d)) f.discard();
        for (FacsimileEntity f : hubStaff(level, d)) f.setNoAi(false);
        tidy(level, d);
        sound(level, d, 0, 26, -7, SoundEvents.BEACON_POWER_SELECT, 2F, 0.5F);
        for (ServerPlayer p : CanopyStory.aboard(level, d)) {
            if (Canopy.aboard(p)) StoryEvents.data(p).putInt(IN_HOLD_TAG, s.getInt("Serial"));
            took(d, p);
            Thoughts.drop(p, "canopy_");                                 // whatever was still waiting to be said is not what matters now
            urgent(p, "canopy_link_0", Thoughts.SELF);
        }
        Canopy.refresh(level);
    }

    /** Clears what somebody left anywhere in the core: nothing placed may shield a splice, a stair or a player. */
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
    private static final String[] HOLD_LINES = {"canopy_hold", "canopy_loop", "canopy_link", "canopy_back", "canopy_offer_", "canopy_accept", "canopy_wait_"};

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
        s.putInt(CanopyStory.WAIT, 0);
        s.putLong("BarUntil", now + FREEZE_TICKS);
        d.bits &= ~(3L << CanopyStation.OUTER_BIT | 15L << CanopyStation.DOOR_BIT | CanopyStation.ALARM | CanopyStation.BRAKED | CanopyStation.DIMS | CanopyStation.MENDS | CanopyStation.HUB_POWER);
        d.bits |= CanopyStation.CONTACT | CanopyStation.BLACKOUT;                   // real darkness, and one amber lamp
        if (accepted) d.bits |= CanopyStation.AMBER | CanopyStation.EXTERIOR | CanopyStation.PYLONS;      // all eight, back in step
        else d.bits = d.bits & ~(CanopyStation.PYLONS | CanopyStation.EXTERIOR | CanopyStation.SPLICED | 15L << CanopyStation.RELIT_SHIFT) | CanopyStation.AMBER;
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
            f.getPersistentData().remove(LinemanGoal.BREAKER_TAG);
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
        int elapsed = s.getInt("Elapsed") + STEP, out = out(d);
        s.putInt("Elapsed", elapsed);
        d.setDirty();
        if (out == 3) {
            finish(level, d, false);
            return;
        }
        // They come up the stairs only while there is somebody to meet.
        if (s.getInt("Due") > 0 && !here.isEmpty()) {
            s.putInt("Due", Math.max(0, s.getInt("Due") - STEP));
            if (s.getInt("Due") == 0) round(level, d, out, here.size());
        }
        List<FacsimileEntity> squad = squad(level, d);
        boolean busy = s.getInt("Due") > 0 || !squad.isEmpty();
        if (!busy && !here.isEmpty() && s.getBoolean("Fighting")) {
            s.putBoolean("Fighting", false);
            sound(level, d, 0, 26, 0, SoundEvents.BEACON_ACTIVATE, 2F, 1.2F);
            for (ServerPlayer p : here) {
                letGo(p);
                urgent(p, "canopy_link_free", Thoughts.SELF);
            }
        }
        // The room shows how far it has got: a third of the light goes with each link. No door in it is shut.
        long want = d.bits & ~(CanopyStation.DIMS | CanopyStation.MENDS | CanopyStation.BRAKED | 3L << CanopyStation.OUTER_BIT | 15L << CanopyStation.DOOR_BIT) | CanopyStation.ALARM;
        for (int k = 0; k < out; k++) want |= 1L << (CanopyStation.DIM_BIT + k);
        d.bits = want;
        if (busy) {
            restrain(level, d, here, squad, now);
            if (now % 40 < STEP) assign(d, here, squad);
            for (FacsimileEntity f : squad) {
                f.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));      // where they are, through any wall
                climb(d, f);
            }
        } else if (now % 10 < STEP) beams(level, d);
        // A participant who goes over the side is brought back in. Nobody is ever pulled out of the sky on their way here.
        for (ServerPlayer p : CanopyStory.aboard(level, d))
            if (p.isAlive() && p.getY() < d.origin.getY() - 24 && participant(d, p) && p.getVehicle() == null && !p.isFallFlying()
                    && !p.gameMode.isCreative() && !p.isSpectator() && p.fallDistance > 4F) back(level, d, p);
        if (elapsed - s.getInt("LoopAt") >= 800) {
            s.putInt("LoopAt", elapsed);
            for (ServerPlayer p : here) if (!Story.has(p, "marian_contact")) flavour(p, "canopy_loop_" + (1 + out), Thoughts.MARIAN);
        }
        bars(level, d, out, squad.size());
    }

    /** A pillar of light on every link that can be pulled now: what to use, seen from anywhere in the room. */
    private static void beams(ServerLevel level, Canopy.Data d) {
        for (int i = 0; i < 3; i++) {
            if (!in(d, i)) continue;
            Vec3 at = Vec3.atCenterOf(d.origin.offset(CanopyStation.SPLICES[i]));
            for (double y = 0.7; y <= 4; y += 0.5) level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + y, at.z, 1, 0.05, 0.1, 0.05, 0);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 4, 0.5, 0.5, 0.5, 0.01);
        }
    }

    /** When it is over the bar says so for a moment, and STEWARD's people stand, then go. */
    private static void idle(ServerLevel level, Canopy.Data d) {
        CompoundTag s = d.story;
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

    /** The one bar: how much of the carrier is left, a third a link, and in words the one thing to do next. */
    static Component task(Canopy.Data d, int out, int left) {
        if (left > 0) return Component.translatable("bossbar.allclear.canopy_stop", out, left);
        if (d.story.getInt("Due") > 0) return Component.translatable("bossbar.allclear.canopy_coming", out);
        return out == 0 ? Component.translatable("bossbar.allclear.canopy_pull_first") : Component.translatable("bossbar.allclear.canopy_pull_next", out);
    }

    private static void bars(ServerLevel level, Canopy.Data d, int out, int left) {
        if (bar == null) bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        bar.setName(task(d, out, left));
        bar.setProgress((3 - out) / 3F);
        bar.setColor(left > 0 || d.story.getInt("Due") > 0 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE);
        watch(bar, CanopyStory.aboard(level, d));
    }

    // ---------------------------------------------------------------- the links

    /** Pulls a link: at once, and for good. While STEWARD's people are about they hold the rest in. */
    public static void pull(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        CompoundTag s = d.story;
        int hold = s.getInt(CanopyStory.HOLD);
        if (hold != ACTIVE) {
            Thoughts.think(p, hold == DONE ? "canopy_console_dead" : "canopy_splice_locked");
            CanopyStory.bar(p, hold == DONE ? "message.allclear.canopy.splice_done" : "message.allclear.canopy.splice_locked");
            return;
        }
        if (!in(d, i)) {
            CanopyStory.bar(p, "message.allclear.canopy.splice_is_out");
            return;
        }
        BlockPos at = d.origin.offset(CanopyStation.SPLICES[i]);
        if (busy(level, d)) {
            level.playSound(null, at, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1.5F, 0.6F);
            CanopyStory.bar(p, "message.allclear.canopy.link_held");
            return;
        }
        d.bits &= ~(1L << (CanopyStation.SPLICE_BIT + i));
        d.setDirty();
        level.playSound(null, at, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 2F, 1.2F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 40, 0.4, 0.4, 0.4, 0.2);
        int out = out(d);
        if (out == 3) {
            finish(level, d, false);
            return;
        }
        s.putInt("Due", ARRIVE_TICKS);
        s.putBoolean("Fighting", true);
        for (int[] door : SHAFT_DOOR) for (int k = 0; k < 3; k++) Scenes.after(1 + k * 8, () -> sound(level, d, door[0], door[1], door[2], SoundEvents.IRON_GOLEM_STEP, 3F, 0.7F));
        boolean dark = out == 2 && s.getInt(CanopyStory.ROUTE) == CanopyStory.POWER;
        if (dark) sound(level, d, 0, 26, 0, SoundEvents.BEACON_DEACTIVATE, 3F, 0.5F);
        for (ServerPlayer q : inHub(level, d)) {
            if (dark && inCore(d, q)) q.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120, 0, false, false, true));
            urgent(q, out == 1 ? "canopy_link_1" : dark ? "canopy_link_2_dark" : "canopy_link_2", Thoughts.STEWARD);
        }
        Canopy.refresh(level);
    }

    /** Each Lineman goes to a link that is still in and stands holding it: the one with the fewest on it, and of those the farthest from any player. */
    static void assign(Canopy.Data d, List<ServerPlayer> here, List<FacsimileEntity> squad) {
        int[] count = new int[3];
        List<FacsimileEntity> free = new ArrayList<>();
        for (FacsimileEntity f : squad) {
            if (f.getKind() != FacsimileEntity.SquadKind.LINEMAN || f.isNoAi()) continue;
            int mine = assigned(d, f);
            if (mine >= 0 && in(d, mine) && count[mine] == 0) count[mine]++;
            else free.add(f);
        }
        for (FacsimileEntity f : free) {
            int best = -1;
            double bestFar = -1;
            for (int i = 0; i < 3; i++) {
                if (!in(d, i)) continue;
                Vec3 at = Vec3.atCenterOf(d.origin.offset(CanopyStation.SPLICES[i]));
                double far = Double.MAX_VALUE;
                for (ServerPlayer p : here) far = Math.min(far, p.distanceToSqr(at));
                if (best < 0 || count[i] < count[best] || count[i] == count[best] && far > bestFar) {
                    best = i;
                    bestFar = far;
                }
            }
            if (best < 0) continue;
            count[best]++;
            f.getPersistentData().putLong(LinemanGoal.BREAKER_TAG, d.origin.offset(CanopyStation.SPLICES[best]).asLong());
            f.getPersistentData().putBoolean(LinemanGoal.IDLE_TAG, false);
        }
        for (FacsimileEntity f : squad) if (f.getKind() == FacsimileEntity.SquadKind.LINEMAN) via(d, f);
    }

    /**
     * The core is two halves joined at the rim, and the way round is longer than one path can see: a Lineman whose
     * splice is in the other half walks to the gap first, by whichever of the two stands open and is shorter.
     */
    private static void via(Canopy.Data d, FacsimileEntity f) {
        CompoundTag pd = f.getPersistentData();
        BlockPos to = BlockPos.of(pd.getLong(LinemanGoal.BREAKER_TAG)).subtract(d.origin);
        int[] l = local(d, f);
        int side = to.getZ() > 0 ? 1 : -1, best = 0;
        double bestWay = Double.MAX_VALUE;
        if (l[2] * side <= 0 && inCore(d, f))
            for (int gap = 0; gap < 2; gap++) {
                if ((d.bits >> (CanopyStation.DOOR_BIT + 2 + gap) & 1) != 0) continue;
                int x = gap == 0 ? 20 : -20;
                double way = Math.hypot(l[0] - x, l[2]) + Math.hypot(to.getX() - x, to.getZ());
                if (way < bestWay) {
                    bestWay = way;
                    best = x;
                }
            }
        if (best == 0) pd.remove(LinemanGoal.VIA_TAG);
        else pd.putLong(LinemanGoal.VIA_TAG, d.origin.offset(best, 25, 2 * side).asLong());
    }

    /** The splice a Lineman has been sent to, or -1. */
    public static int assigned(Canopy.Data d, FacsimileEntity f) {
        if (!f.getPersistentData().contains(LinemanGoal.BREAKER_TAG)) return -1;
        long to = f.getPersistentData().getLong(LinemanGoal.BREAKER_TAG);
        for (int i = 0; i < 3; i++) if (to == d.origin.offset(CanopyStation.SPLICES[i]).asLong()) return i;
        return -1;
    }

    // ---------------------------------------------------------------- STEWARD's people

    /** Who comes after link {@code out} (1 or 2) is pulled: {linemen, sentries}. More of each in company; a sentry fewer after three falls. */
    public static int[] roundOf(int out, int players, int falls) {
        int extra = Math.max(0, Math.min(3, players - 1));
        return new int[]{2 + extra, Math.max(1, (out <= 1 ? 1 : 2) + extra - (falls >= 3 ? 1 : 0))};
    }

    private static void round(ServerLevel level, Canopy.Data d, int out, int players) {
        int[] of = roundOf(out, players, d.story.getInt("Falls"));
        // Half by each stair, and never two sentries by the same one while there is another.
        arrive(level, d, 0, (of[0] + 1) / 2, of[1] / 2);
        arrive(level, d, 1, of[0] / 2, (of[1] + 1) / 2);
    }

    /** STEWARD's people step out of a stair shaft on the core's landing. */
    public static void arrive(ServerLevel level, Canopy.Data d, int shaft, int linemen, int sentries) {
        List<ServerPlayer> here = inHub(level, d);
        Vec3 at = shaft(d, shaft);
        for (int k = 0; k < linemen + sentries; k++) {
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, BlockPos.containing(at), MobSpawnType.EVENT);
            if (f == null) continue;
            boolean lineman = k < linemen;
            f.setRole(FacsimileEntity.Role.SQUAD);
            f.setKind(lineman ? FacsimileEntity.SquadKind.LINEMAN : FacsimileEntity.SquadKind.BRAWLER);
            FacsimileScaling.apply(f, RestlessScaling.milestone(level));
            if (lineman) {
                // Killing one should cost less than the splice it would have put back.
                var health = f.getAttribute(Attributes.MAX_HEALTH);
                if (health != null) {
                    health.removeModifier(FacsimileScaling.ID);
                    health.setBaseValue(LINEMAN_HEALTH);
                }
                f.setHealth(f.getMaxHealth());
                f.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.LIGHTNING_ROD));
                ItemStack cap = new ItemStack(Items.LEATHER_HELMET);
                cap.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0xF2C21A, false));
                f.setItemSlot(EquipmentSlot.HEAD, cap);
            } else {
                f.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                f.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                if (!here.isEmpty()) f.setTarget(here.get(k % here.size()));
            }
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
        assign(d, here, squad(level, d));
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

    private static void letGo(ServerPlayer p) {
        if (HELD.remove(p.getUUID()) != null) p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    /** During a hold the staff cannot be hurt. Struck, one lets go and stands off for twenty seconds. */
    private static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof FacsimileEntity f) || !(f.level() instanceof ServerLevel level) || !Canopy.isStaff(f)) return;
        Canopy.Data d = Canopy.Data.get(level.getServer());
        if (d.origin == null || !active(d)) return;
        event.setCanceled(true);
        if (!(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        long now = level.getGameTime();
        if (GRAB_AFTER.getOrDefault(f.getUUID(), 0L) < now + 200)
            CanopyStory.bar(p, "message.allclear.canopy.staff_says", com.tmac2k.allclear.entity.SettlerTalk.nameOf(f), Component.translatable("dialogue.allclear.settler.canopy_hold.let_go"));
        GRAB_AFTER.put(f.getUUID(), now + 400);
        REACH.remove(f.getUUID());
        HELD.entrySet().removeIf(e -> {
            if (!e.getValue().holder().equals(f.getUUID())) return false;
            ServerPlayer held = level.getServer().getPlayerList().getPlayer(e.getKey());
            if (held != null) held.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            return true;
        });
    }

    /**
     * The staff do not hit. One that reaches a player stops, says "Excuse me." and reaches for a second; anyone still
     * within arm's length is taken by the arm: slowed, drawn back, apologised to, and unable to pull a splice until
     * they step away from it or make it let go.
     */
    private static void restrain(ServerLevel level, Canopy.Data d, List<ServerPlayer> here, List<FacsimileEntity> squad, long now) {
        for (Iterator<Map.Entry<UUID, Held>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Held> e = it.next();
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
            Entity holder = level.getEntity(e.getValue().holder());
            if (p != null && holder != null && now < e.getValue().until() && p.distanceToSqr(holder) <= 3.5 * 3.5) continue;
            if (p != null) p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            it.remove();
        }
        List<ServerPlayer> targets = new ArrayList<>();
        for (ServerPlayer p : here) {
            if (!inCore(d, p) || p.gameMode.isCreative()) continue;
            boolean sentry = false;
            for (FacsimileEntity f : squad) if (f.getKind() != FacsimileEntity.SquadKind.LINEMAN && f.distanceToSqr(p) <= 16) sentry = true;
            if (!sentry) targets.add(p);                                                                         // never with a sentry on them
        }
        List<FacsimileEntity> all = hubStaff(level, d), staff = new ArrayList<>();
        for (FacsimileEntity f : all) if (inCore(d, f) && f.getRole() == FacsimileEntity.Role.SETTLER && !f.isDark()) staff.add(f);
        // One more of the staff for each player more, brought up from the floors below.
        int wanted = Math.min(5, 2 + Math.min(3, here.size() - 1));
        if (staff.size() < wanted && staff.size() >= 2 && now % 100 < STEP)
            for (FacsimileEntity f : all) {
                int ly = f.getBlockY() - d.origin.getY();
                if (ly < 8 || ly >= 24 || f.getRole() != FacsimileEntity.Role.SETTLER) continue;
                int door = staff.size() % 2;
                Vec3 to = shaft(d, door);
                f.teleportTo(to.x, to.y, to.z);
                sound(level, d, SHAFT_DOOR[door][0], 25, SHAFT_DOOR[door][2], SoundEvents.IRON_DOOR_OPEN, 1.5F, 0.9F);
                break;
            }
        for (FacsimileEntity f : staff) {
            if (GRAB_AFTER.getOrDefault(f.getUUID(), 0L) > now) continue;
            String name = com.tmac2k.allclear.entity.SettlerTalk.nameOf(f);
            Reach reach = REACH.get(f.getUUID());
            if (reach != null) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(reach.player());
                f.getNavigation().stop();
                if (p != null) f.getLookControl().setLookAt(p, 30F, 30F);
                if (now - reach.at() < 20) continue;
                REACH.remove(f.getUUID());
                if (p == null || !targets.contains(p) || f.distanceToSqr(p) > 3 * 3 || HELD.containsKey(p.getUUID())) {
                    GRAB_AFTER.put(f.getUUID(), now + 60);
                    continue;
                }
                GRAB_AFTER.put(f.getUUID(), now + 240);
                HELD.put(p.getUUID(), new Held(f.getUUID(), now + 60));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false, true));
                Vec3 away = f.position().subtract(p.position()).multiply(1, 0, 1);
                if (away.lengthSqr() > 1e-4) {
                    p.setDeltaMovement(p.getDeltaMovement().add(away.normalize().scale(0.3)));
                    p.hurtMarked = true;
                }
                f.swing(InteractionHand.MAIN_HAND, true);
                level.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1F, 0.8F);
                CanopyStory.bar(p, "message.allclear.canopy.staff_says", name, Component.translatable("dialogue.allclear.settler.canopy_hold." + (1 + f.getRandom().nextInt(CanopyStory.STAFF_HOLD_LINES))));
                continue;
            }
            ServerPlayer near = null;
            for (ServerPlayer p : targets) if (!HELD.containsKey(p.getUUID()) && (near == null || p.distanceToSqr(f) < near.distanceToSqr(f))) near = p;
            if (near == null) continue;
            if (f.distanceToSqr(near) > 2.4 * 2.4) {
                if (now % 20 < STEP) f.getNavigation().moveTo(near, 1.15);
                continue;
            }
            REACH.put(f.getUUID(), new Reach(near.getUUID(), now));
            f.getNavigation().stop();
            f.getLookControl().setLookAt(near, 30F, 30F);
            f.swing(InteractionHand.MAIN_HAND, true);
            level.playSound(null, f.blockPosition(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.NEUTRAL, 1F, 1.2F);
            CanopyStory.bar(near, "message.allclear.canopy.staff_says", name, Component.translatable("dialogue.allclear.settler.canopy_hold.excuse"));
        }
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

    /** Until the carrier is down nothing is put down in the core (nor, during a hold, in the hub): no walls round a splice, no box to sit in. */
    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level) || !guarded(level, event.getPos())) return;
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
        letGo(p);
        if (active(d)) {
            d.story.putInt("Falls", d.story.getInt("Falls") + 1);
            d.setDirty();
        }
        level.playSound(null, refuge, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1F, 0.8F);
        urgent(p, "canopy_back", Thoughts.STEWARD);
        CanopyStory.bar(p, "message.allclear.canopy.back");
    }
}

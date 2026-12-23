package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.ai.facsimile.LinemanGoal;
import com.tmac2k.allclear.item.DomeglassVisorItem;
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
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The hold (Line of Sight, slice E): the player has refused STEWARD's offer and is taking the carrier down by hand.
 * Three splices round the Switching Core carry it. Each one pulled out bleeds the carrier away; with all three out it
 * is gone in six minutes. STEWARD's Linemen put them back, its staff take the player by the arm and apologise, its
 * sentries do not apologise.
 *
 * <p>The two ways in make two fights. Power: the station is dark, nothing of STEWARD's works, its people walk in by
 * both stairs and in the last third the lamps in the core go out. Timing: everything works and STEWARD uses it: its
 * people ride the tram (a clock the player can read and brake), the bulkheads swap, and in the last third it opens
 * the outer doors.
 *
 * <p>It cannot be lost for good: fail and the relay recharges, with half the ground kept. Nobody dies of it: whoever
 * falls is carried back to the lockers, and that costs a minute. A restart in the middle picks up where it was.
 */
public final class CanopyHold {
    private CanopyHold() {}

    public static final int IDLE = 0, ACTIVE = 1, RECHARGING = 2, DONE = 3;
    static final int STEP = 5;
    /** Six minutes with all three splices out, counted in thirds of a tick. A minute of it is what a fall costs alone. */
    public static final int TOTAL = 7200 * 3, MINUTE = 1200 * 3;
    public static final int PULL_TICKS = 40, WHEEL_TICKS = 60, RESPLICE_TICKS = 120, RECHARGE_TICKS = 1200;
    /** How long the core may stand empty, and how long all three splices may stay in, before the try is over. */
    public static final int ABSENT_TICKS = 1200, SPLICED_TICKS = 900, GRACE_TICKS = 600;
    public static final int FIRST_WAVE = 200, WAVE_EVERY = 600, WAVE_EVERY_CROWD = 500, LIFT_DELAY = 200, BRAKE_TICKS = 600, BRAKE_TICKS_LEVER = 900;
    public static final int LINEMAN_HEALTH = 36, FREEZE_TICKS = 100;
    /** How many of each kind stand at once, alone. One kind never keeps the other out. */
    public static final int LINEMEN_CAP = 5, SENTRY_CAP = 4;
    /** How long an outer door stands open before STEWARD shuts it, and how long before its wheel will open it again. */
    public static final int DOOR_TICKS = 600;
    public static final String SQUAD_TAG = "allclear_canopy_hold", SERIAL_TAG = "allclear_canopy_hold_n", OUT_TAG = "allclear_canopy_out";
    /** Per player: the hold (its serial) they stood aboard for. Only they are caught when they fall, and kept from dying. */
    public static final String IN_HOLD_TAG = "CanopyInHold";
    /** The two stair shafts' landings in the core (north-east, south-west), and their doors. */
    static final double[][] SHAFT = {{10.5, 25, -10.5}, {-9.5, 25, 10.5}};
    static final int[][] SHAFT_DOOR = {{9, 25, -10}, {-9, 25, 10}};

    private record Pull(UUID player, long start) {}
    private record Held(UUID holder, long until) {}
    private record Reach(UUID player, long at) {}
    private record Lift(long at, int shaft, int linemen, int sentries) {}

    private static ServerBossEvent bar, tramBar;
    private static final int[] WORK = new int[3];
    private static final Map<Integer, Pull> PULLS = new HashMap<>(), TURNS = new HashMap<>();
    private static final Map<UUID, Held> HELD = new HashMap<>();
    private static final Map<UUID, Long> GRAB_AFTER = new HashMap<>(), COST_AT = new HashMap<>(), TOLD = new HashMap<>(), CORE_AT = new HashMap<>();
    private static final Map<UUID, Reach> REACH = new HashMap<>();
    private static final List<Lift> LIFTS = new ArrayList<>();
    private static int absent, allIn;
    private static boolean bells;

    static void init(IEventBus bus) {
        bus.addListener(CanopyHold::onDamage);
        bus.addListener(CanopyHold::onPlace);
        bus.addListener(CanopyHold::onBucket);
        bus.addListener(CanopyHold::onBucketUse);
    }

    static void clear() {
        if (bar != null) bar.removeAllPlayers();
        if (tramBar != null) tramBar.removeAllPlayers();
        bar = tramBar = null;
        PULLS.clear();
        TURNS.clear();
        HELD.clear();
        GRAB_AFTER.clear();
        COST_AT.clear();
        TOLD.clear();
        CORE_AT.clear();
        REACH.clear();
        LIFTS.clear();
        java.util.Arrays.fill(WORK, 0);
        absent = allIn = 0;
        bells = false;
    }

    public static boolean active(Canopy.Data d) {
        return d.story.getInt(CanopyStory.HOLD) == ACTIVE;
    }

    /** How far the carrier has bled, 0 to 1. */
    public static float progress(Canopy.Data d) {
        return d.story.getInt("Prog") / (float) TOTAL;
    }

    // ---------------------------------------------------------------- telling

    /** A line that must land on time: it goes ahead of whatever is waiting. */
    private static void urgent(ServerPlayer p, String id, int voice) {
        Thoughts.again(p, id, voice);
    }

    /** Colour, not news: dropped when the player already has lines waiting. */
    private static void flavour(ServerPlayer p, String id, int voice) {
        if (Thoughts.queued(p) <= 2) Thoughts.speak(p, id, voice);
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

    // ---------------------------------------------------------------- start, fail, finish

    public static void start(ServerLevel level, Canopy.Data d, ServerPlayer by) {
        CompoundTag s = d.story;
        clear();
        int route = s.getInt(CanopyStory.ROUTE), fails = s.getInt("Fails");
        s.putInt(CanopyStory.HOLD, ACTIVE);
        s.putInt("Serial", s.getInt("Serial") + 1);
        s.putInt("Elapsed", 0);
        s.putInt("NextWave", FIRST_WAVE);
        s.putInt("Phase", Math.min(2, s.getInt("Prog") * 3 / TOTAL));
        s.putInt("Breach", 0);
        s.putInt("Waves", 0);
        s.putBoolean("Push", false);
        s.putBoolean("Dark", false);
        s.putInt("LoopAt", 0);
        for (int i = 0; i < 2; i++) {
            s.putInt("DoorAt" + i, 0);
            s.putInt("ShutAt" + i, -DOOR_TICKS);
        }
        s.remove("FreezeUntil");
        s.remove("ThawLine");
        // The west splice is already loose: the first thing to see is the thing to do, and the bar is already moving.
        d.bits = (d.bits | CanopyStation.ALARM | CanopyStation.SPLICED) & ~(1L << (CanopyStation.SPLICE_BIT + 1) | CanopyStation.CONTACT | CanopyStation.DIMS | CanopyStation.MENDS);
        for (ServerPlayer p : CanopyStory.aboard(level, d)) if (Canopy.aboard(p)) StoryEvents.data(p).putInt(IN_HOLD_TAG, s.getInt("Serial"));
        d.setDirty();
        for (FacsimileEntity f : squad(level, d)) f.discard();
        for (FacsimileEntity f : hubStaff(level, d)) f.setNoAi(false);
        tidy(level, d);
        sound(level, d, 0, 26, -7, SoundEvents.BEACON_POWER_SELECT, 2F, 0.5F);
        BlockPos west = d.origin.offset(CanopyStation.SPLICES[1]);
        level.playSound(null, west, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 2F, 1.2F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, west.getX() + 0.5, west.getY() + 0.5, west.getZ() + 0.5, 40, 0.4, 0.4, 0.4, 0.2);
        for (ServerPlayer p : CanopyStory.aboard(level, d)) {
            took(d, p);
            urgent(p, fails == 0 ? "canopy_hold_1" : fails == 1 ? "canopy_hold_again" : "canopy_hold_again_2", Thoughts.STEWARD);
            if (fails == 0) {
                Thoughts.speak(p, route == CanopyStory.POWER ? "canopy_hold_power" : "canopy_hold_timing", Thoughts.STEWARD);
                Thoughts.think(p, "canopy_hold_self");
            }
            if (!Story.has(p, "marian_contact")) Thoughts.speak(p, "canopy_loop_" + (1 + s.getInt("Phase")), Thoughts.MARIAN);      // nobody calls for somebody they have met
            p.sendSystemMessage(Component.translatable("message.allclear.canopy.hold_how").withStyle(ChatFormatting.GOLD));
            if (route == CanopyStory.TIMING) p.sendSystemMessage(Component.translatable("message.allclear.canopy.hold_how_brake").withStyle(ChatFormatting.GOLD));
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
    private static final String[] HOLD_LINES = {"canopy_hold", "canopy_loop", "canopy_wave", "canopy_breach", "canopy_splice", "canopy_dark", "canopy_push",
            "canopy_brake", "canopy_back", "canopy_caught", "canopy_offer_", "canopy_accept", "canopy_wait_"};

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

    /** The try is over: the reply came back as noise. Half the ground is kept and the relay recharges. */
    public static void fail(ServerLevel level, Canopy.Data d, String why) {
        CompoundTag s = d.story;
        if (s.getInt(CanopyStory.HOLD) != ACTIVE) return;
        long now = level.getGameTime();
        s.putInt(CanopyStory.HOLD, RECHARGING);
        s.putLong("Recharge", now + RECHARGE_TICKS);
        s.putInt("Prog", s.getInt("Prog") / 2);
        s.putInt("Fails", s.getInt("Fails") + 1);
        s.putBoolean("ReadyTold", false);
        d.bits = (d.bits | CanopyStation.SPLICED) & ~(3L << CanopyStation.OUTER_BIT | 15L << CanopyStation.DOOR_BIT | CanopyStation.ALARM | CanopyStation.BRAKED | CanopyStation.DIMS | CanopyStation.MENDS);
        d.setDirty();
        freeze(level, d, now, "dialogue.allclear.settler.canopy_hold.stopped");
        clear();
        for (ServerPlayer p : CanopyStory.aboard(level, d)) {
            hush(p);
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            Thoughts.speak(p, "canopy_fail_noise", Thoughts.MARIAN);
            Thoughts.speak(p, why, Thoughts.STEWARD);
            Thoughts.speak(p, "canopy_fail_self", Thoughts.SELF);
        }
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
        s.putInt("Prog", TOTAL);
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
            if (!accepted && !met) Thoughts.again(p, "canopy_loop_cut", Thoughts.MARIAN);      // while STEWARD sent it there was no loop to cut
            p.connection.send(new ClientboundStopSoundPacket(null, null));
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
        CanopyTram.reset();
        LIFTS.clear();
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
        if (s.getInt(CanopyStory.HOLD) != ACTIVE) {
            idle(level, d);
            return;
        }
        long now = level.getGameTime();
        List<ServerPlayer> here = inHub(level, d);
        List<FacsimileEntity> squad = squad(level, d);
        int serial = s.getInt("Serial");
        for (ServerPlayer p : CanopyStory.aboard(level, d))
            if (Canopy.aboard(p)) {
                StoryEvents.data(p).putInt(IN_HOLD_TAG, serial);
                took(d, p);
            }
        for (ServerPlayer p : here) if (inCore(d, p)) CORE_AT.put(p.getUUID(), now);
        if (now % 20 < STEP) vehicles(level, d);
        int elapsed = s.getInt("Elapsed") + STEP;
        s.putInt("Elapsed", elapsed);
        d.setDirty();
        if (here.isEmpty()) {
            absent += STEP;
            if (absent >= ABSENT_TICKS) {
                fail(level, d, "canopy_fail_left");
                return;
            }
        } else absent = 0;
        int out = 3 - Long.bitCount(d.bits & CanopyStation.SPLICED);
        int prog = Math.min(TOTAL, s.getInt("Prog") + STEP * out);
        s.putInt("Prog", prog);
        if (out == 0 && elapsed > GRACE_TICKS) {
            allIn += STEP;
            if (allIn % 100 == 0) sound(level, d, 0, 26, 0, SoundEvents.BELL_BLOCK, 3F, 0.5F);
            if (allIn >= SPLICED_TICKS) {
                fail(level, d, "canopy_fail_spliced");
                return;
            }
        } else allIn = 0;
        if (prog >= TOTAL) {
            finish(level, d, false);
            return;
        }
        int route = s.getInt(CanopyStory.ROUTE), players = Math.max(1, here.size());
        int phase = Math.min(2, prog * 3 / TOTAL);
        if (phase > s.getInt("Phase")) {
            s.putInt("Phase", phase);
            if (phase == 1) for (ServerPlayer p : here) urgent(p, route == CanopyStory.TIMING ? "canopy_hold_2_timing" : "canopy_hold_2", Thoughts.STEWARD);
            s.putInt("LoopAt", elapsed);
            for (ServerPlayer p : here) if (!Story.has(p, "marian_contact")) Thoughts.speak(p, "canopy_loop_" + (1 + phase), Thoughts.MARIAN);
        } else if (phase < s.getInt("Phase")) s.putInt("Phase", phase);
        // The room shows the phase: the alarms are lit, and where there is light it steps down a third each time.
        // In the dark's own seconds even the alarms are out.
        int dark = elapsed - s.getInt("DarkAt") - 100;
        boolean pulse = route == CanopyStory.POWER && s.getBoolean("Dark") && dark >= 0 && dark % 600 < 120;
        long want = d.bits & ~(CanopyStation.DIMS | CanopyStation.ALARM) | (pulse ? 0L : CanopyStation.ALARM);
        for (int k = 0; k < phase; k++) want |= 1L << (CanopyStation.DIM_BIT + k);
        d.bits = want;
        if (elapsed >= s.getInt("NextWave")) {
            // On the timing way the first car leaves on the heels of the first Lineman: it has half a minute to ride.
            boolean car = route == CanopyStory.TIMING && s.getInt("Waves") == 0;
            s.putInt("NextWave", elapsed + (car ? 60 : players >= 3 ? WAVE_EVERY_CROWD : WAVE_EVERY));
            wave(level, d, phase, players, route, squad);
        }
        if (!s.getBoolean("Push") && prog >= TOTAL * 9 / 10) {
            s.putBoolean("Push", true);
            for (ServerPlayer p : here) urgent(p, "canopy_push", Thoughts.STEWARD);
            LIFTS.add(new Lift(now + 60, 0, 1, 1));
            LIFTS.add(new Lift(now + 60, 1, 1, 0));
        }
        lifts(level, d, here, now);
        splices(level, d, here, squad, now);
        wheels(level, d, now);
        restrain(level, d, here, squad, now);
        if (route == CanopyStory.TIMING) {
            breach(level, d, s, phase, here, elapsed);
            bulkheads(level, d, elapsed);
        } else if (phase >= 2) dark(level, d, s, here, elapsed);
        doors(level, d, here, squad);
        if (!active(d)) return;
        for (FacsimileEntity f : squad) {
            if (f.getY() < d.origin.getY() - 24) f.discard();                                 // it went over the side: it is gone, not in the sea
            else climb(d, f);
        }
        // A participant who goes over the side is brought back in. Nobody is ever pulled out of the sky on their way here.
        for (ServerPlayer p : CanopyStory.aboard(level, d))
            if (p.isAlive() && p.getY() < d.origin.getY() - 24 && participant(d, p) && p.getVehicle() == null && !p.isFallFlying()
                    && !p.gameMode.isCreative() && !p.isSpectator() && p.fallDistance > 4F) back(level, d, p, MINUTE);
        if (elapsed - s.getInt("LoopAt") >= 800) {
            s.putInt("LoopAt", elapsed);
            for (ServerPlayer p : here) if (!Story.has(p, "marian_contact")) flavour(p, "canopy_loop_" + (1 + phase), Thoughts.MARIAN);
        }
        bars(level, d, prog, out);
    }

    /** Between holds: the bar says what the relay is doing, and STEWARD's people stand, then go. */
    private static void idle(ServerLevel level, Canopy.Data d) {
        CompoundTag s = d.story;
        long now = level.getGameTime();
        int hold = s.getInt(CanopyStory.HOLD);
        if (tramBar != null) {
            tramBar.removeAllPlayers();
            tramBar = null;
        }
        long thaw = s.getLong("FreezeUntil");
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
        boolean down = now < s.getLong("BarUntil");
        if (!down && hold != RECHARGING) {
            if (bar != null) {
                bar.removeAllPlayers();
                bar = null;
            }
            return;
        }
        if (bar == null) bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_6);
        if (down) {
            bar.setName(Component.translatable(CanopyStory.accepted(level.getServer()) ? "bossbar.allclear.canopy_sent" : "bossbar.allclear.canopy_down"));
            bar.setProgress(0F);
            bar.setColor(BossEvent.BossBarColor.WHITE);
        } else {
            long left = s.getLong("Recharge") - now;
            if (left > 0) {
                bar.setName(Component.translatable("bossbar.allclear.canopy_recharging", String.format("%d:%02d", left / 1200, left / 20 % 60)));
                bar.setProgress(Math.max(0F, Math.min(1F, 1F - left / (float) RECHARGE_TICKS)));
                bar.setColor(BossEvent.BossBarColor.YELLOW);
            } else {
                bar.setName(Component.translatable("bossbar.allclear.canopy_ready"));
                bar.setProgress(1F);
                bar.setColor(BossEvent.BossBarColor.GREEN);
                if (!s.getBoolean("ReadyTold")) {
                    s.putBoolean("ReadyTold", true);
                    sound(level, d, 0, 26, -7, SoundEvents.BEACON_ACTIVATE, 2F, 1F);
                }
            }
        }
        watch(bar, CanopyStory.aboard(level, d));
    }

    private static void watch(ServerBossEvent bar, List<ServerPlayer> watching) {
        for (ServerPlayer p : new ArrayList<>(bar.getPlayers())) if (!watching.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : watching) bar.addPlayer(p);
    }

    private static Component spliceState(Canopy.Data d, int i) {
        if ((d.bits >> (CanopyStation.SPLICE_BIT + i) & 1) != 0) return Component.translatable("bossbar.allclear.canopy_splice.in");
        if (WORK[i] > 0) return Component.translatable("bossbar.allclear.canopy_splice.mending", Math.max(1, (RESPLICE_TICKS - WORK[i] + 19) / 20));
        return Component.translatable("bossbar.allclear.canopy_splice.out");
    }

    private static void bars(ServerLevel level, Canopy.Data d, int prog, int out) {
        List<ServerPlayer> watching = CanopyStory.aboard(level, d);
        if (bar == null) bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_6);
        if (allIn > 0) bar.setName(Component.translatable("bossbar.allclear.canopy_all_in", Math.max(1, (SPLICED_TICKS - allIn + 19) / 20)));
        else bar.setName(Component.translatable("bossbar.allclear.canopy_carrier", Math.round(100F - prog * 100F / TOTAL), spliceState(d, 0), spliceState(d, 1), spliceState(d, 2)));
        bar.setProgress(Math.max(0F, 1F - prog / (float) TOTAL));
        bar.setColor(out == 0 ? BossEvent.BossBarColor.RED : out == 3 ? BossEvent.BossBarColor.GREEN : BossEvent.BossBarColor.BLUE);
        watch(bar, watching);
        // The tram is a clock: how far off the next car is, and whether somebody has it held.
        int[] car = CanopyTram.leading();
        if (car == null) {
            bells = false;
            if (tramBar != null) {
                tramBar.removeAllPlayers();
                tramBar = null;
            }
            return;
        }
        if (tramBar == null) tramBar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        Component stop = Component.translatable("message.allclear.canopy.stop_" + car[0]);
        int seconds = (car[1] + 19) / 20;
        if (car[2] > 0) {
            tramBar.setName(Component.translatable("bossbar.allclear.canopy_car_held", stop, (car[2] + 19) / 20));
            tramBar.setColor(BossEvent.BossBarColor.RED);
        } else {
            tramBar.setName(Component.translatable("bossbar.allclear.canopy_car", stop, seconds));
            tramBar.setColor(BossEvent.BossBarColor.YELLOW);
        }
        tramBar.setProgress(Math.max(0F, Math.min(1F, car[1] / (float) Math.max(1, car[3]))));
        watch(tramBar, watching);
        if (!bells && seconds <= 10 && car[2] == 0) {
            bells = true;
            sound(level, d, 0, 26, 0, SoundEvents.BELL_BLOCK, 3F, 1.4F);
            Scenes.after(8, () -> sound(level, d, 0, 26, 0, SoundEvents.BELL_BLOCK, 3F, 1.4F));
        }
    }

    // ---------------------------------------------------------------- splices

    /** Starts pulling a splice out: a short hold, close to it, with nobody on your arm. */
    public static void pull(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        int hold = d.story.getInt(CanopyStory.HOLD);
        if (hold != ACTIVE) {
            Thoughts.think(p, hold == DONE ? "canopy_console_dead" : "canopy_splice_locked");
            CanopyStory.bar(p, hold == DONE ? "message.allclear.canopy.splice_done" : "message.allclear.canopy.splice_locked");
            return;
        }
        Component name = Component.translatable("message.allclear.canopy.splice_" + i);
        if ((d.bits >> (CanopyStation.SPLICE_BIT + i) & 1) == 0) {
            CanopyStory.bar(p, "message.allclear.canopy.splice_is_out", name);
            return;
        }
        if (HELD.containsKey(p.getUUID())) {
            CanopyStory.bar(p, "message.allclear.canopy.held");
            return;
        }
        PULLS.put(i, new Pull(p.getUUID(), level.getGameTime()));
        level.playSound(null, d.origin.offset(CanopyStation.SPLICES[i]), SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, 1.5F, 0.6F);
        CanopyStory.bar(p, "message.allclear.canopy.pulling", name);
    }

    private static void splices(ServerLevel level, Canopy.Data d, List<ServerPlayer> here, List<FacsimileEntity> squad, long now) {
        d.bits &= ~CanopyStation.MENDS;
        for (int i = 0; i < 3; i++) {
            long bit = 1L << (CanopyStation.SPLICE_BIT + i);
            BlockPos at = d.origin.offset(CanopyStation.SPLICES[i]);
            Vec3 centre = Vec3.atCenterOf(at);
            Pull pull = PULLS.get(i);
            if (pull != null) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(pull.player());
                if ((d.bits & bit) == 0 || p == null || !p.isAlive() || p.distanceToSqr(centre) > 4.5 * 4.5 || HELD.containsKey(pull.player())) PULLS.remove(i);
                else if (now - pull.start() >= PULL_TICKS) {
                    PULLS.remove(i);
                    d.bits &= ~bit;
                    WORK[i] = 0;
                    level.playSound(null, at, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 2F, 1.2F);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, centre.x, centre.y, centre.z, 30, 0.4, 0.4, 0.4, 0.2);
                    if (Thoughts.queued(p) <= 2) Thoughts.say(p, "canopy_splice_first", Thoughts.STEWARD);
                } else level.sendParticles(ParticleTypes.ELECTRIC_SPARK, centre.x, centre.y, centre.z, 4, 0.3, 0.3, 0.3, 0.05);
            }
            if ((d.bits & bit) != 0) {
                WORK[i] = 0;
                continue;
            }
            boolean worked = false;
            for (FacsimileEntity f : squad) {
                if (f.getKind() != FacsimileEntity.SquadKind.LINEMAN) continue;
                if (f.distanceToSqr(centre) <= 6 * 6) f.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
                if (f.getPersistentData().getLong(LinemanGoal.BREAKER_TAG) == at.asLong() && LinemanGoal.working(f, at)) worked = true;
            }
            if (!worked) {
                WORK[i] = Math.max(0, WORK[i] - 2);
                continue;
            }
            d.bits |= 1L << (CanopyStation.MEND_BIT + i);
            if ((WORK[i] += STEP) >= RESPLICE_TICKS) {
                WORK[i] = 0;
                d.bits = d.bits | bit;
                level.playSound(null, at, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 2F, 0.8F);
                level.playSound(null, at, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 3F, 0.6F);
            } else if (WORK[i] % 20 == 0) level.playSound(null, at, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 3F, 0.6F + WORK[i] / (float) RESPLICE_TICKS);
        }
        if (now % 40 < STEP) {
            assign(d, here, squad);
            for (FacsimileEntity f : squad)
                if (f.getKind() == FacsimileEntity.SquadKind.LINEMAN && f.getDeltaMovement().horizontalDistanceSqr() > 0.001)
                    level.playSound(null, f.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.5F, 0.8F);
        }
    }

    /**
     * No two Linemen go to one splice: each takes the out splice with the fewest already on it, and of those the one
     * farthest from any player. One with nothing to mend waits by the console.
     */
    static void assign(Canopy.Data d, List<ServerPlayer> here, List<FacsimileEntity> squad) {
        int[] count = new int[3];
        List<FacsimileEntity> free = new ArrayList<>();
        for (FacsimileEntity f : squad) {
            if (f.getKind() != FacsimileEntity.SquadKind.LINEMAN || f.isNoAi()) continue;
            int mine = assigned(d, f);
            if (mine >= 0 && (d.bits >> (CanopyStation.SPLICE_BIT + mine) & 1) == 0 && count[mine] == 0) count[mine]++;
            else free.add(f);
        }
        for (FacsimileEntity f : free) {
            int best = -1;
            double bestFar = -1;
            for (int i = 0; i < 3; i++) {
                if ((d.bits >> (CanopyStation.SPLICE_BIT + i) & 1) != 0) continue;
                Vec3 at = Vec3.atCenterOf(d.origin.offset(CanopyStation.SPLICES[i]));
                double far = Double.MAX_VALUE;
                for (ServerPlayer p : here) far = Math.min(far, p.distanceToSqr(at));
                if (best < 0 || count[i] < count[best] || count[i] == count[best] && far > bestFar) {
                    best = i;
                    bestFar = far;
                }
            }
            BlockPos to = best < 0 ? CanopyStation.CONSOLE.offset(2, 0, 3) : CanopyStation.SPLICES[best];
            if (best >= 0) count[best]++;
            f.getPersistentData().putLong(LinemanGoal.BREAKER_TAG, d.origin.offset(to).asLong());
            f.getPersistentData().putBoolean(LinemanGoal.IDLE_TAG, best < 0);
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

    // ---------------------------------------------------------------- waves

    /**
     * How many of each kind wave {@code n} (from 0) brings: {linemen, sentries}. Power sends a sentry more from the
     * second third; Timing sends none until the last. A second failed try and after, one sentry fewer.
     */
    public static int[] waveOf(int phase, int n, int players, int route, int fails) {
        int linemen = phase == 0 ? n % 2 == 0 ? 1 : 2 : 2;
        int sentries = phase == 0 ? 0 : phase == 1 ? 1 : n % 2 == 1 ? 2 : 1;
        if (route == CanopyStory.POWER && phase >= 1) sentries++;
        if (route == CanopyStory.TIMING) sentries = phase < 2 ? 0 : 1;
        int extra = Math.min(3, players - 1);
        linemen += extra;
        if (sentries > 0) sentries += extra;
        if (players <= 1) sentries = Math.min(2, sentries);
        if (fails >= 2 && sentries > 0) sentries--;
        return new int[]{linemen, sentries};
    }

    /** Wave {@code n} as it would step out now: trimmed to the room there is for each kind, never one kept out by the other. */
    public static int[] compose(ServerLevel level, Canopy.Data d, int n) {
        CompoundTag s = d.story;
        int players = Math.max(1, inHub(level, d).size()), extra = Math.min(3, players - 1);
        // Three falls ease it as two failed tries do.
        int[] of = waveOf(s.getInt("Phase"), n, players, s.getInt(CanopyStory.ROUTE), s.getInt("Falls") >= 3 ? 2 : s.getInt("Fails"));
        int linemen = 0, sentries = 0;
        for (FacsimileEntity f : squad(level, d)) if (f.getKind() == FacsimileEntity.SquadKind.LINEMAN) linemen++; else sentries++;
        of[0] = Math.max(0, Math.min(of[0], LINEMEN_CAP + extra - linemen));
        of[1] = Math.max(0, Math.min(of[1], SENTRY_CAP + extra - sentries));
        return of;
    }

    private static void wave(ServerLevel level, Canopy.Data d, int phase, int players, int route, List<FacsimileEntity> squad) {
        CompoundTag s = d.story;
        int n = s.getInt("Waves");
        s.putInt("Waves", n + 1);
        long now = level.getGameTime();
        boolean both = route == CanopyStory.POWER || players >= 3;
        List<ServerPlayer> here = inHub(level, d);
        if (n == 0 || route == CanopyStory.POWER) {
            // The first comes by the north-east stair, in sight of the console. In the dark they all walk.
            if (n > 0) for (ServerPlayer p : here) if (Thoughts.queued(p) <= 2) Thoughts.say(p, "canopy_wave_foot", Thoughts.STEWARD);
            schedule(now + (n == 0 ? 60 : LIFT_DELAY), n == 0 ? 0 : n % 2, both && n > 0, compose(level, d, n));
            return;
        }
        int q = n % 4;
        for (ServerPlayer p : here) if (Thoughts.queued(p) <= 2) Thoughts.say(p, "canopy_wave_tram", Thoughts.STEWARD);
        sound(level, d, 0, 26, 0, SoundEvents.BELL_BLOCK, 3F, 1.4F);
        int serial = s.getInt("Serial");
        CanopyTram.wave(level, d.origin, q, () -> {
            if (!active(d) || d.story.getInt("Serial") != serial) return;
            d.bits &= ~CanopyStation.BRAKED;
            sound(level, d, 0, 26, 0, SoundEvents.NOTE_BLOCK_CHIME.value(), 3F, 0.8F);
            schedule(level.getGameTime() + LIFT_DELAY, n % 2, both, compose(level, d, n));      // who rides is settled when it docks
        });
    }

    private static void schedule(long at, int shaft, boolean both, int[] of) {
        if (!both) {
            LIFTS.add(new Lift(at, shaft, of[0], of[1]));
            return;
        }
        LIFTS.add(new Lift(at, shaft, (of[0] + 1) / 2, of[1] / 2));
        LIFTS.add(new Lift(at, 1 - shaft, of[0] / 2, (of[1] + 1) / 2));
    }

    /** The staff lift: three heavy steps behind a stair door, and three seconds later STEWARD's people walk out of it. */
    private static void lifts(ServerLevel level, Canopy.Data d, List<ServerPlayer> here, long now) {
        for (Iterator<Lift> it = LIFTS.iterator(); it.hasNext(); ) {
            Lift lift = it.next();
            if (lift.linemen() + lift.sentries() == 0) {
                it.remove();
                continue;
            }
            long left = lift.at() - now;
            if (left > 55 && left <= 60) {
                int[] door = SHAFT_DOOR[lift.shaft()];
                for (int k = 0; k < 3; k++) Scenes.after(1 + k * 8, () -> sound(level, d, door[0], door[1], door[2], SoundEvents.IRON_GOLEM_STEP, 3F, 0.7F));
                for (ServerPlayer p : here)
                    if (PULLS.values().stream().noneMatch(x -> x.player().equals(p.getUUID())) && !HELD.containsKey(p.getUUID()))
                        CanopyStory.bar(p, "message.allclear.canopy.lift", Component.translatable("message.allclear.canopy.shaft_" + lift.shaft()));
            }
            if (left > 0) continue;
            it.remove();
            arrive(level, d, lift.shaft(), lift.linemen(), lift.sentries());
        }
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

    /** The safety net: one of the hold's figures that has ended up below the core is brought back up by the staff lift. */
    private static void climb(Canopy.Data d, FacsimileEntity f) {
        if (!f.isAlive() || f.getY() >= d.origin.getY() + 23.5 || !Canopy.aboard(f)) {
            f.getPersistentData().remove("allclear_canopy_below");
            return;
        }
        int below = f.getPersistentData().getInt("allclear_canopy_below") + STEP;
        f.getPersistentData().putInt("allclear_canopy_below", below);
        if (below < 200) return;
        f.getPersistentData().remove("allclear_canopy_below");
        Vec3 to = shaft(d, f.getRandom().nextInt(2));
        f.teleportTo(to.x, to.y, to.z);
    }

    /** The tram brake: a car on its way in stands still. Once a car. The console's repeater holds half a minute, the lever in the concourse longer. */
    public static void brake(ServerLevel level, Canopy.Data d, ServerPlayer p, int ticks) {
        if (!active(d) || !CanopyTram.waveOnItsWay()) {
            CanopyStory.bar(p, "message.allclear.canopy.brake_idle");
            return;
        }
        if (!CanopyTram.brake(ticks)) {
            CanopyStory.bar(p, "message.allclear.canopy.brake_used");
            return;
        }
        d.bits |= CanopyStation.BRAKED;
        d.setDirty();
        level.playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1F, 0.6F);
        CanopyStory.bar(p, "message.allclear.canopy.brake_held", ticks / 20);
        if (Thoughts.queued(p) <= 2) Thoughts.say(p, "canopy_brake", Thoughts.STEWARD);
        Canopy.refresh(level);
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
        boolean east = (d.bits >> CanopyStation.OUTER_BIT & 1) != 0, west = (d.bits >> (CanopyStation.OUTER_BIT + 1) & 1) != 0;
        for (ServerPlayer p : here) {
            if (!inCore(d, p) || p.gameMode.isCreative()) continue;
            int lx = p.getBlockX() - d.origin.getX(), lz = p.getBlockZ() - d.origin.getZ();
            if (east && lx >= 17 && Math.abs(lz) <= 6 || west && lx <= -17 && Math.abs(lz) <= 6) continue;      // never at an open door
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

    // ---------------------------------------------------------------- Power: the lamps go out

    private static void dark(ServerLevel level, Canopy.Data d, CompoundTag s, List<ServerPlayer> here, int elapsed) {
        if (!s.getBoolean("Dark")) {
            s.putBoolean("Dark", true);
            s.putInt("DarkAt", elapsed);
            for (ServerPlayer p : here) urgent(p, "canopy_dark", Thoughts.STEWARD);
        }
        if ((elapsed - s.getInt("DarkAt")) % 600 != 100) return;
        sound(level, d, 0, 26, 0, SoundEvents.BEACON_DEACTIVATE, 3F, 0.5F);
        for (ServerPlayer p : here) if (inCore(d, p)) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120, 0, false, false, true));
    }

    // ---------------------------------------------------------------- Timing: the bulkheads, the outer doors

    /** The station works, and STEWARD uses it: one way through the core's bulkhead is shut at a time, with three seconds' notice. */
    private static void bulkheads(ServerLevel level, Canopy.Data d, int elapsed) {
        long east = 1L << (CanopyStation.DOOR_BIT + 2), west = 1L << (CanopyStation.DOOR_BIT + 3);
        boolean shutEast = elapsed / 400 % 2 == 0;
        if (elapsed < 340) return;                                                       // both stand open until the first notice has been given
        if (elapsed % 400 == 340) {
            int x = shutEast ? -20 : 20;                                                 // the one about to shut
            sound(level, d, x, 26, 0, SoundEvents.NOTE_BLOCK_CHIME.value(), 3F, 0.6F);
            Scenes.after(20, () -> sound(level, d, x, 26, 0, SoundEvents.NOTE_BLOCK_CHIME.value(), 3F, 0.6F));
            level.sendParticles(ParticleTypes.WAX_ON, d.origin.getX() + x + 0.5, d.origin.getY() + 26.5, d.origin.getZ() + 0.5, 30, 1.5, 1, 0.3, 0.1);
        }
        if (elapsed < 400) return;
        long want = d.bits & ~(east | west) | (shutEast ? east : west);
        if (want != d.bits) {
            d.bits = want;
            sound(level, d, shutEast ? 20 : -20, 26, 0, SoundEvents.IRON_DOOR_CLOSE, 2F, 0.7F);
        }
    }

    static boolean sealed(ServerPlayer p) {
        return p.gameMode.isCreative() || DomeglassVisorItem.sealed(p);
    }

    /** Breach: 0 not yet, 1 said (waiting to be heard), 2 heard (eight seconds), 3 open, 4 over (the doors are the player's now). */
    private static void breach(ServerLevel level, Canopy.Data d, CompoundTag s, int phase, List<ServerPlayer> here, int elapsed) {
        int breach = s.getInt("Breach");
        long doors = 3L << CanopyStation.OUTER_BIT;
        // Each door stands open half a minute and no longer, whoever opened it.
        boolean mine = false;
        for (int i = 0; i < 2; i++) {
            if ((d.bits >> (CanopyStation.OUTER_BIT + i) & 1) == 0 || elapsed - s.getInt("DoorAt" + i) < DOOR_TICKS) continue;
            d.bits &= ~(1L << (CanopyStation.OUTER_BIT + i));
            s.putInt("ShutAt" + i, elapsed);
            sound(level, d, i == 0 ? 20 : -20, 26, 0, SoundEvents.IRON_DOOR_CLOSE, 3F, 0.6F);
            mine = true;
        }
        if (mine) for (ServerPlayer p : here) if (Thoughts.queued(p) <= 2) Thoughts.say(p, "canopy_breach_closed", Thoughts.STEWARD);
        if (breach == 0 && phase >= 2 && !here.isEmpty()) {
            boolean sealed = here.stream().allMatch(CanopyHold::sealed);
            for (ServerPlayer p : here) urgent(p, sealed ? "canopy_breach_1" : "canopy_breach_unsealed", Thoughts.STEWARD);
            s.putInt("Breach", sealed ? 1 : 4);
            s.putInt("BreachAt", elapsed);
        } else if (breach == 1) {
            // The eight seconds run from when the warning is heard, not from when it was queued.
            boolean waiting = false;
            for (ServerPlayer p : here) if (Thoughts.queuedIds(p).contains("canopy_breach_1")) waiting = true;
            if (waiting && elapsed - s.getInt("BreachAt") < 300) return;
            s.putInt("Breach", 2);
            s.putInt("BreachAt", elapsed);
        } else if (breach == 2 && elapsed - s.getInt("BreachAt") >= 160) {
            // Only with somebody there to see it, and only if they are all still sealed: it said it had checked.
            if (here.isEmpty()) return;
            if (!here.stream().allMatch(CanopyHold::sealed)) {
                s.putInt("Breach", 4);
                for (ServerPlayer p : here) urgent(p, "canopy_breach_unsealed", Thoughts.STEWARD);
                return;
            }
            d.bits |= doors;
            s.putInt("DoorAt0", elapsed);
            s.putInt("DoorAt1", elapsed);
            s.putInt("Breach", 3);
            s.putInt("BreachAt", elapsed);
            sound(level, d, 0, 26, 0, SoundEvents.GENERIC_EXPLODE.value(), 3F, 0.5F);
            for (int k = 0; k < 3; k++) {
                float volume = 2F - k * 0.8F;
                Scenes.after(1 + k * 13, () -> sound(level, d, 0, 26, 0, SoundEvents.ELYTRA_FLYING, volume, 0.6F));
            }
            for (ServerPlayer p : here) {
                Thoughts.speak(p, "canopy_breach_self", Thoughts.SELF);
                p.sendSystemMessage(Component.translatable("message.allclear.canopy.breach_how").withStyle(ChatFormatting.GOLD));
            }
        } else if (breach == 3) {
            if ((d.bits & doors) == 0) {
                s.putInt("Breach", 4);
                if (!mine) for (ServerPlayer p : here) Thoughts.speak(p, "canopy_breach_sealed", Thoughts.STEWARD);
            }
        }
    }

    /** While an outer door stands open: everything loose in the core goes toward it, and what goes out is gone. */
    private static void doors(ServerLevel level, Canopy.Data d, List<ServerPlayer> here, List<FacsimileEntity> squad) {
        boolean east = (d.bits >> CanopyStation.OUTER_BIT & 1) != 0, west = (d.bits >> (CanopyStation.OUTER_BIT + 1) & 1) != 0;
        if (!east && !west) {
            for (FacsimileEntity f : squad) f.getPersistentData().remove(OUT_TAG);
            return;
        }
        // Nobody unsealed is ever left in it: STEWARD shuts the doors itself.
        for (ServerPlayer p : here)
            if (inCore(d, p) && !sealed(p)) {
                d.bits &= ~(3L << CanopyStation.OUTER_BIT);
                if (d.story.getInt("Breach") == 3) d.story.putInt("Breach", 4);
                for (ServerPlayer q : here) urgent(q, "canopy_breach_visitor", Thoughts.STEWARD);
                sound(level, d, 0, 26, 0, SoundEvents.IRON_DOOR_CLOSE, 3F, 0.6F);
                return;
            }
        double cx = d.origin.getX() + 0.5, cy = d.origin.getY() + 26.5, cz = d.origin.getZ() + 0.5;
        for (int side = 0; side < 2; side++) {
            if (side == 0 ? !east : !west) continue;
            int sign = side == 0 ? 1 : -1;
            for (int k = 2; k <= 22; k += 4) {
                level.sendParticles(ParticleTypes.CLOUD, cx + sign * k, cy, cz, 0, sign, 0, 0, 0.9);
                level.sendParticles(ParticleTypes.WHITE_ASH, cx + sign * k, cy, cz, 6, 1.5, 1, 2, 0.05);
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(cx - 25, cy - 2.5, cz - 25, cx + 25, cy + 5, cz + 25))) {
            double strength;
            if (e instanceof ServerPlayer p) {
                if (p.isSpectator() || p.gameMode.isCreative() || p.isShiftKeyDown()) continue;
                strength = 0.45;
                if (p.tickCount % 30 < STEP) p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.VOICE, 4F, 0.8F);
            } else if (e instanceof FacsimileEntity f) {
                if (Canopy.isStaff(f) || !f.getTags().contains(SQUAD_TAG) || f.isNoAi()) continue;
                int mine = assigned(d, f);
                if (mine >= 0 && LinemanGoal.working(f, d.origin.offset(CanopyStation.SPLICES[mine]))) continue;      // working, it holds on
                strength = 0.5;
            } else continue;
            // Not in the stair shafts: people still step out of them, into it.
            int lx = e.getBlockX() - d.origin.getX(), lz = e.getBlockZ() - d.origin.getZ();
            if (lx >= 9 && lz <= -9 || lx <= -9 && lz >= 9) continue;
            boolean toEast = east && (!west || e.getX() >= cx);
            Vec3 pull = new Vec3(cx + (toEast ? 25 : -25), e.getY(), cz).subtract(e.position()).multiply(1, 0, 1);
            if (pull.lengthSqr() < 0.25) pull = new Vec3(toEast ? 1 : -1, 0, 0);
            e.setDeltaMovement(e.getDeltaMovement().add(pull.normalize().scale(strength)));
            e.hurtMarked = true;
        }
        // What leaves by a door: STEWARD's own are gone; a player is caught and carried in, for half the usual price.
        for (FacsimileEntity f : squad) {
            if (Canopy.aboard(f)) {
                f.getPersistentData().remove(OUT_TAG);
                continue;
            }
            int outside = f.getPersistentData().getInt(OUT_TAG) + STEP;
            f.getPersistentData().putInt(OUT_TAG, outside);
            if (outside >= 20) f.discard();
        }
        for (ServerPlayer p : CanopyStory.aboard(level, d)) {
            if (!p.isAlive() || p.isSpectator() || p.gameMode.isCreative() || !participant(d, p) || Canopy.aboard(p) || p.getVehicle() != null || p.isFallFlying()) continue;
            int[] l = local(d, p);
            long rr = (long) l[0] * l[0] + (long) l[2] * l[2];
            // Only somebody who was in the core a moment ago went out by a door. The landing deck is just the landing deck.
            if (level.getGameTime() - CORE_AT.getOrDefault(p.getUUID(), -1000L) <= 60 && rr > 24 * 24 && rr < 60 * 60 && l[1] > -24 && l[1] < 34) back(level, d, p, MINUTE / 2, "canopy_caught");
        }
    }

    /** A hand wheel: three seconds beside it shuts its outer door, or (in the last third, on the Timing way) opens it again. */
    public static void wheel(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        boolean open = (d.bits >> (CanopyStation.OUTER_BIT + i) & 1) != 0;
        Component door = Component.translatable("message.allclear.canopy.door_" + i);
        if (!open && !(active(d) && d.story.getInt(CanopyStory.ROUTE) == CanopyStory.TIMING && d.story.getInt("Breach") >= 3
                && inHub(level, d).stream().allMatch(CanopyHold::sealed))) {
            CanopyStory.bar(p, "message.allclear.canopy.wheel_shut");
            return;
        }
        if (!open && d.story.getInt("Elapsed") - d.story.getInt("ShutAt" + i) < DOOR_TICKS) {
            CanopyStory.bar(p, "message.allclear.canopy.wheel_rest", door);
            return;
        }
        if (HELD.containsKey(p.getUUID())) {
            CanopyStory.bar(p, "message.allclear.canopy.held");
            return;
        }
        TURNS.put(i, new Pull(p.getUUID(), level.getGameTime()));
        level.playSound(null, d.origin.offset(CanopyStation.WHEELS[i]), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5F, 0.6F);
        CanopyStory.bar(p, open ? "message.allclear.canopy.wheel_sealing" : "message.allclear.canopy.wheel_opening", door);
    }

    private static void wheels(ServerLevel level, Canopy.Data d, long now) {
        for (Iterator<Map.Entry<Integer, Pull>> it = TURNS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Pull> e = it.next();
            int i = e.getKey();
            BlockPos at = d.origin.offset(CanopyStation.WHEELS[i]);
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getValue().player());
            if (p == null || !p.isAlive() || p.distanceToSqr(Vec3.atCenterOf(at)) > 3.5 * 3.5 || HELD.containsKey(p.getUUID())) {
                it.remove();
                continue;
            }
            if (now - e.getValue().start() < WHEEL_TICKS) {
                if (now % 10 < STEP) level.playSound(null, at, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 1F, 0.7F);
                continue;
            }
            it.remove();
            seal(level, d, p, i, (d.bits >> (CanopyStation.OUTER_BIT + i) & 1) != 0);
        }
    }

    /** Shuts (or opens) one outer door of the core at once: what the wheel does when it has been turned. */
    public static void seal(ServerLevel level, Canopy.Data d, ServerPlayer p, int i, boolean shut) {
        long bit = 1L << (CanopyStation.OUTER_BIT + i);
        BlockPos at = d.origin.offset(CanopyStation.WHEELS[i]);
        d.bits = shut ? d.bits & ~bit : d.bits | bit;
        d.story.putInt((shut ? "ShutAt" : "DoorAt") + i, d.story.getInt("Elapsed"));
        d.setDirty();
        BlockState lever = level.getBlockState(at);
        if (lever.hasProperty(LeverBlock.POWERED)) level.setBlock(at, lever.cycle(LeverBlock.POWERED), 3);
        level.playSound(null, at, shut ? SoundEvents.IRON_DOOR_CLOSE : SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2F, 0.6F);
        CanopyStory.bar(p, shut ? "message.allclear.canopy.wheel_sealed" : "message.allclear.canopy.wheel_opened", Component.translatable("message.allclear.canopy.door_" + i));
        Canopy.refresh(level);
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

    /** What a fall costs: a minute alone, less of it each in company. */
    public static int cost(int players) {
        return Math.max(MINUTE / 3, MINUTE / Math.max(1, players));
    }

    public static void back(ServerLevel level, Canopy.Data d, ServerPlayer p, int cost) {
        back(level, d, p, cost, "canopy_back");
    }

    /** Carried back to the refuge lockers at the hub airlock, whole, with everything they had. It costs time, at most once a minute each. */
    public static void back(ServerLevel level, Canopy.Data d, ServerPlayer p, int cost, String line) {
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
        long now = level.getGameTime();
        boolean charged = false;
        if (cost > 0 && active(d) && now - COST_AT.getOrDefault(p.getUUID(), -10000L) >= 1200) {
            COST_AT.put(p.getUUID(), now);
            int players = Math.max(1, inHub(level, d).size());
            // A fall never gives back a third already won.
            int prog = d.story.getInt("Prog"), third = Math.min(2, prog * 3 / TOTAL) * (TOTAL / 3);
            d.story.putInt("Prog", Math.max(third, prog - (int) ((long) cost * cost(players) / MINUTE)));
            d.story.putInt("Falls", d.story.getInt("Falls") + 1);
            d.setDirty();
            charged = true;
        }
        level.playSound(null, refuge, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1F, 0.8F);
        urgent(p, line, Thoughts.STEWARD);
        CanopyStory.bar(p, charged ? "message.allclear.canopy.back" : "message.allclear.canopy.back_free");
    }
}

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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The hold (Line of Sight, slice E): the player has refused STEWARD's offer and is taking the carrier down by hand.
 * Three splices round the Switching Core carry it. Each one pulled out bleeds the carrier away; with all three out it
 * is gone in six minutes. STEWARD's Linemen put them back, its staff take the player by the arm and apologise, its
 * sentries do not apologise, and in the last third it opens the outer doors.
 *
 * <p>It cannot be lost for good: fail and the relay recharges, with half the ground kept. Nobody dies of it: whoever
 * falls is carried back to the lockers, and that costs a minute. A restart in the middle picks up where it was.
 */
public final class CanopyHold {
    private CanopyHold() {}

    public static final int IDLE = 0, ACTIVE = 1, RECHARGING = 2, DONE = 3;
    static final int STEP = 5;
    /** Six minutes with all three splices out, counted in thirds of a tick. A minute of it is what a fall costs. */
    public static final int TOTAL = 7200 * 3, MINUTE = 1200 * 3;
    public static final int PULL_TICKS = 40, RESPLICE_TICKS = 100, RECHARGE_TICKS = 1200;
    /** How long the core may stand empty, and how long all three splices may stay in, before the try is over. */
    static final int ABSENT_TICKS = 1200, SPLICED_TICKS = 900, GRACE_TICKS = 600;
    static final int WAVE_EVERY = 900, WAVE_EVERY_TIMING = 1100, FOOT_DELAY = 400, BRAKE_TICKS = 600;
    public static final String SQUAD_TAG = "allclear_canopy_hold", SPAWNED_TAG = "allclear_canopy_spawned";

    private record Pull(UUID player, long start) {}

    private static ServerBossEvent bar;
    private static final int[] WORK = new int[3];
    private static final Map<Integer, Pull> PULLS = new HashMap<>();
    private static final Map<UUID, Long> HELD = new HashMap<>(), GRAB_AFTER = new HashMap<>();
    private static int absent, allIn;

    static void clear() {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
        PULLS.clear();
        HELD.clear();
        GRAB_AFTER.clear();
        java.util.Arrays.fill(WORK, 0);
        absent = allIn = 0;
    }

    public static boolean active(Canopy.Data d) {
        return d.story.getInt(CanopyStory.HOLD) == ACTIVE;
    }

    /** How far the carrier has bled, 0 to 1. */
    public static float progress(Canopy.Data d) {
        return d.story.getInt("Prog") / (float) TOTAL;
    }

    // ---------------------------------------------------------------- start, fail, finish

    public static void start(ServerLevel level, Canopy.Data d, ServerPlayer by) {
        CompoundTag s = d.story;
        clear();
        s.putInt(CanopyStory.HOLD, ACTIVE);
        s.putInt("Elapsed", 0);
        s.putInt("NextWave", 300);
        s.putInt("Phase", Math.min(2, s.getInt("Prog") * 3 / TOTAL));
        s.putInt("Breach", s.getInt("Breach") >= 2 ? 3 : 0);
        s.putInt("Waves", 0);
        d.bits |= CanopyStation.ALARM | CanopyStation.SPLICED;
        d.setDirty();
        level.playSound(null, d.origin.offset(CanopyStation.CONSOLE), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2F, 0.5F);
        for (ServerPlayer p : CanopyStory.aboard(level, d)) {
            Thoughts.speak(p, "canopy_hold_1", Thoughts.STEWARD);
            Thoughts.think(p, "canopy_hold_self");
            p.sendSystemMessage(Component.translatable("message.allclear.canopy.hold_how").withStyle(net.minecraft.ChatFormatting.GOLD));
        }
    }

    /** The try is over: the reply came back as noise. Half the ground is kept and the relay recharges. */
    public static void fail(ServerLevel level, Canopy.Data d, String why) {
        CompoundTag s = d.story;
        if (s.getInt(CanopyStory.HOLD) != ACTIVE) return;
        s.putInt(CanopyStory.HOLD, RECHARGING);
        s.putLong("Recharge", level.getGameTime() + RECHARGE_TICKS);
        s.putInt("Prog", s.getInt("Prog") / 2);
        d.bits = (d.bits | CanopyStation.SPLICED) & ~(3L << CanopyStation.OUTER_BIT | 15L << CanopyStation.DOOR_BIT | CanopyStation.ALARM | CanopyStation.BRAKED);
        d.setDirty();
        standDown(level, d);
        clear();
        for (ServerPlayer p : CanopyStory.aboard(level, d)) {
            Thoughts.speak(p, "canopy_fail_noise", Thoughts.MARIAN);
            Thoughts.speak(p, why, Thoughts.STEWARD);
            Thoughts.speak(p, "canopy_fail_self", Thoughts.SELF);
        }
    }

    /**
     * It is over: the carrier is down (or, the offer taken, STEWARD has sent the message itself). Everything stops,
     * the ring changes for everyone, and a real person answers.
     */
    public static void finish(ServerLevel level, Canopy.Data d, boolean accepted) {
        CompoundTag s = d.story;
        if (s.getInt(CanopyStory.HOLD) == DONE) return;
        s.putInt(CanopyStory.HOLD, DONE);
        s.putInt(CanopyStory.WAIT, 0);
        s.putInt("Prog", TOTAL);
        d.bits &= ~(3L << CanopyStation.OUTER_BIT | 15L << CanopyStation.DOOR_BIT | CanopyStation.ALARM | CanopyStation.BRAKED);
        if (accepted) d.bits |= CanopyStation.AMBER | CanopyStation.EXTERIOR;
        else d.bits = d.bits & ~(CanopyStation.PYLONS | CanopyStation.EXTERIOR | CanopyStation.SPLICED | 15L << CanopyStation.RELIT_SHIFT) | CanopyStation.AMBER;
        d.setDirty();
        standDown(level, d);
        clear();
        Canopy.tellSky(level.getServer());
        Canopy.refresh(level);
        AllClearState.get(level.getServer()).firstTime("carrier_cut");
        BlockPos console = d.origin.offset(CanopyStation.CONSOLE);
        level.playSound(null, console, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 3F, 0.5F);
        for (ServerPlayer p : CanopyStory.aboard(level, d)) {
            Story.award(p, "carrier_cut");
            com.tmac2k.allclear.story.StoryEvents.data(p).putBoolean(CanopyStory.CAUGHT_TAG, true);
            Thoughts.dropExcept(p, "canopy_marian");
            Thoughts.speak(p, "canopy_marian_clear", Thoughts.MARIAN);
            if (!Story.has(p, "marian_contact")) {
                Story.award(p, "mission_link");
                Scenes.after(p, 100, () -> OwnVoice.contact(p, console));
            }
            Scenes.after(p, 900, () -> {
                Thoughts.speak(p, accepted ? "canopy_after_accept_1" : "canopy_after_1", Thoughts.STEWARD);
                Thoughts.speak(p, accepted ? "canopy_after_accept_2" : "canopy_after_2", Thoughts.STEWARD);
            });
        }
    }

    /** STEWARD's people stop: the figures a hold sent are gone, and the staff go back to work. */
    private static void standDown(ServerLevel level, Canopy.Data d) {
        CanopyTram.reset();
        for (FacsimileEntity f : squad(level, d)) {
            level.sendParticles(ParticleTypes.POOF, f.getX(), f.getY() + 1, f.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
            f.discard();
        }
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, new AABB(d.origin).inflate(40, 60, 40), Canopy::isStaff)) f.getNavigation().stop();
    }

    public static List<FacsimileEntity> squad(ServerLevel level, Canopy.Data d) {
        return level.getEntitiesOfClass(FacsimileEntity.class, new AABB(d.origin).inflate(170, 80, 170), f -> f.getTags().contains(SQUAD_TAG));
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
            if (bar != null) clear();
            return;
        }
        List<ServerPlayer> here = inHub(level, d);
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
            if (allIn >= SPLICED_TICKS) {
                fail(level, d, "canopy_fail_spliced");
                return;
            }
        } else allIn = 0;
        if (prog >= TOTAL) {
            finish(level, d, false);
            return;
        }
        int phase = Math.min(2, prog * 3 / TOTAL);
        if (phase > s.getInt("Phase")) {
            s.putInt("Phase", phase);
            if (phase == 1) for (ServerPlayer p : here) Thoughts.speak(p, "canopy_hold_2", Thoughts.STEWARD);
        }
        int route = s.getInt(CanopyStory.ROUTE);
        if (elapsed >= s.getInt("NextWave")) {
            s.putInt("NextWave", elapsed + (route == CanopyStory.TIMING ? WAVE_EVERY_TIMING : WAVE_EVERY));
            wave(level, d, phase, Math.max(1, here.size()), route);
        }
        splices(level, d, here);
        restrain(level, d, here);
        breach(level, d, s, phase, here, elapsed);
        if (route == CanopyStory.TIMING) {
            // The station works, and STEWARD uses it: one way through the core's bulkhead is shut at a time.
            long east = 1L << (CanopyStation.DOOR_BIT + 2), west = 1L << (CanopyStation.DOOR_BIT + 3);
            boolean shutEast = elapsed / 400 % 2 == 0;
            long want = d.bits & ~(east | west) | (shutEast ? east : west);
            if (want != d.bits) {
                d.bits = want;
                level.playSound(null, d.origin.offset(shutEast ? 20 : -20, 26, 0), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.5F, 0.7F);
            }
        }
        for (FacsimileEntity f : squad(level, d)) climb(level, d, f);
        // Anyone who goes over the side is brought back in.
        for (ServerPlayer p : CanopyStory.aboard(level, d)) if (p.getY() < d.origin.getY() - 24 && p.isAlive()) back(level, d, p, true);
        if (elapsed % 600 == 0) for (ServerPlayer p : here) Thoughts.speak(p, "canopy_loop_" + (1 + elapsed / 600 % 3), Thoughts.STEWARD);
        if (bar == null) bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_6);
        bar.setName(Component.translatable("bossbar.allclear.canopy_carrier", out));
        bar.setProgress(Math.max(0F, 1F - prog / (float) TOTAL));
        bar.setColor(out == 0 ? BossEvent.BossBarColor.RED : out == 3 ? BossEvent.BossBarColor.GREEN : BossEvent.BossBarColor.BLUE);
        List<ServerPlayer> watching = CanopyStory.aboard(level, d);
        for (ServerPlayer p : new ArrayList<>(bar.getPlayers())) if (!watching.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : watching) bar.addPlayer(p);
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
        if ((d.bits >> (CanopyStation.SPLICE_BIT + i) & 1) == 0) {
            CanopyStory.bar(p, "message.allclear.canopy.splice_is_out", i + 1);
            return;
        }
        if (HELD.getOrDefault(p.getUUID(), 0L) > level.getGameTime()) {
            CanopyStory.bar(p, "message.allclear.canopy.held");
            return;
        }
        PULLS.put(i, new Pull(p.getUUID(), level.getGameTime()));
        level.playSound(null, d.origin.offset(CanopyStation.SPLICES[i]), SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, 1.5F, 0.6F);
        CanopyStory.bar(p, "message.allclear.canopy.pulling", i + 1);
    }

    private static void splices(ServerLevel level, Canopy.Data d, List<ServerPlayer> here) {
        long now = level.getGameTime();
        for (int i = 0; i < 3; i++) {
            long bit = 1L << (CanopyStation.SPLICE_BIT + i);
            BlockPos at = d.origin.offset(CanopyStation.SPLICES[i]);
            Vec3 centre = Vec3.atCenterOf(at);
            Pull pull = PULLS.get(i);
            if (pull != null) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(pull.player());
                if ((d.bits & bit) == 0 || p == null || !p.isAlive() || p.distanceToSqr(centre) > 4.5 * 4.5 || HELD.getOrDefault(pull.player(), 0L) > now) PULLS.remove(i);
                else if (now - pull.start() >= PULL_TICKS) {
                    PULLS.remove(i);
                    d.bits &= ~bit;
                    WORK[i] = 0;
                    level.playSound(null, at, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 2F, 1.2F);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, centre.x, centre.y, centre.z, 30, 0.4, 0.4, 0.4, 0.2);
                    CanopyStory.bar(p, "message.allclear.canopy.splice_out", i + 1, 3 - Long.bitCount(d.bits & CanopyStation.SPLICED));
                    Thoughts.say(p, "canopy_splice_first", Thoughts.STEWARD);
                } else level.sendParticles(ParticleTypes.ELECTRIC_SPARK, centre.x, centre.y, centre.z, 4, 0.3, 0.3, 0.3, 0.05);
            }
            if ((d.bits & bit) != 0) continue;
            boolean worked = !level.getEntitiesOfClass(FacsimileEntity.class, new AABB(at).inflate(4), f -> f.getTags().contains(SQUAD_TAG) && LinemanGoal.working(f, at)).isEmpty();
            if (!worked) WORK[i] = Math.max(0, WORK[i] - 1);
            else if ((WORK[i] += STEP) >= RESPLICE_TICKS) {
                WORK[i] = 0;
                d.bits |= bit;
                level.playSound(null, at, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 2F, 0.8F);
                for (ServerPlayer p : here) CanopyStory.bar(p, "message.allclear.canopy.splice_back", i + 1);
            }
        }
        if (now % 40 >= STEP) return;
        // A Lineman with nothing to mend goes to a splice that is out.
        for (FacsimileEntity f : squad(level, d)) {
            if (f.getKind() != FacsimileEntity.SquadKind.LINEMAN) continue;
            var data = f.getPersistentData();
            int mine = -1;
            for (int i = 0; i < 3; i++) if (data.getLong(LinemanGoal.BREAKER_TAG) == d.origin.offset(CanopyStation.SPLICES[i]).asLong()) mine = i;
            if (mine >= 0 && (d.bits >> (CanopyStation.SPLICE_BIT + mine) & 1) == 0) continue;
            int next = splice(level, d, f);
            if (next >= 0) data.putLong(LinemanGoal.BREAKER_TAG, d.origin.offset(CanopyStation.SPLICES[next]).asLong());
        }
    }

    /** The splice a Lineman should go to: one that is out, the nearest to it; or -1 if all three are in. */
    private static int splice(ServerLevel level, Canopy.Data d, FacsimileEntity f) {
        int best = -1;
        for (int i = 0; i < 3; i++) {
            if ((d.bits >> (CanopyStation.SPLICE_BIT + i) & 1) != 0) continue;
            if (best < 0 || f.distanceToSqr(Vec3.atCenterOf(d.origin.offset(CanopyStation.SPLICES[i]))) < f.distanceToSqr(Vec3.atCenterOf(d.origin.offset(CanopyStation.SPLICES[best])))) best = i;
        }
        return best;
    }

    // ---------------------------------------------------------------- waves

    /** How many of each kind a wave brings: {linemen, sentries}. */
    public static int[] waveOf(int phase, int players, int route) {
        int linemen = phase >= 2 ? 2 : 1, sentries = phase >= 1 ? 1 : 0;
        int extra = Math.min(3, players - 1);
        linemen += extra;
        if (phase >= 1) sentries += extra;
        if (route == CanopyStory.TIMING && sentries > 0) sentries--;                 // the station is doing some of the work
        else if (route == CanopyStory.TIMING && linemen > 1) linemen--;
        return new int[]{linemen, sentries};
    }

    private static void wave(ServerLevel level, Canopy.Data d, int phase, int players, int route) {
        CompoundTag s = d.story;
        if (squad(level, d).size() >= 6 + 2 * Math.min(3, players - 1)) return;
        int[] of = waveOf(phase, players, route);
        int n = s.getInt("Waves");
        s.putInt("Waves", n + 1);
        int q = n % 4;
        List<ServerPlayer> here = inHub(level, d);
        if (route == CanopyStory.POWER) {
            // No tram: they come on foot, later, and by every gate at once.
            for (ServerPlayer p : here) Thoughts.say(p, "canopy_wave_foot", Thoughts.STEWARD);
            Scenes.after(FOOT_DELAY, () -> {
                if (active(d)) for (int k = 0; k < of[0] + of[1]; k++) arrive(level, d, (q + k) % 4, k < of[0] ? 1 : 0, k < of[0] ? 0 : 1);
            });
            return;
        }
        for (ServerPlayer p : here) {
            Thoughts.say(p, "canopy_wave_tram", Thoughts.STEWARD);
            CanopyStory.bar(p, "message.allclear.canopy.car_coming", Component.translatable("message.allclear.canopy.stop_" + q));
        }
        level.playSound(null, d.origin.offset(0, 2, 0), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3F, 1.4F);
        CanopyTram.wave(level, d.origin, q, () -> {
            if (active(d)) arrive(level, d, q, of[0], of[1]);
        });
    }

    /** A car's worth of STEWARD's people step off at a hub gate. */
    public static void arrive(ServerLevel level, Canopy.Data d, int q, int linemen, int sentries) {
        d.bits &= ~CanopyStation.BRAKED;
        List<ServerPlayer> here = inHub(level, d);
        for (int k = 0; k < linemen + sentries; k++) {
            int u = 17 - k % 3, v = -1 + k / 3;
            BlockPos at = d.origin.offset(CanopyStation.frameX(q, u, v), 1, CanopyStation.frameZ(q, u, v));
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, at, MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(FacsimileEntity.Role.SQUAD);
            f.setKind(k < linemen ? FacsimileEntity.SquadKind.LINEMAN : FacsimileEntity.SquadKind.BRAWLER);
            FacsimileScaling.apply(f, RestlessScaling.milestone(level));
            f.setPersistenceRequired();
            f.addTag(SQUAD_TAG);
            f.getPersistentData().putLong(SPAWNED_TAG, level.getGameTime());
            if (k < linemen) {
                int target = splice(level, d, f);
                f.getPersistentData().putLong(LinemanGoal.BREAKER_TAG, d.origin.offset(CanopyStation.SPLICES[target < 0 ? k % 3 : target]).asLong());
            } else if (!here.isEmpty()) f.setTarget(here.get(k % here.size()));
            level.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 8, 0.3, 0.6, 0.3, 0.02);
        }
        level.playSound(null, d.origin.offset(CanopyStation.frameX(q, 17, -1), 1, CanopyStation.frameZ(q, 17, -1)), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 2F, 0.8F);
    }

    /** One of the hold's figures that has not found the stairs in forty seconds is brought up by the staff lift. */
    private static void climb(ServerLevel level, Canopy.Data d, FacsimileEntity f) {
        long spawned = f.getPersistentData().getLong(SPAWNED_TAG);
        if (spawned == 0 || level.getGameTime() - spawned < 800) return;
        f.getPersistentData().remove(SPAWNED_TAG);
        if (f.getY() >= d.origin.getY() + 24) return;
        boolean north = f.getRandom().nextBoolean();
        f.teleportTo(d.origin.getX() + (north ? 7.5 : -6.5), d.origin.getY() + 25, d.origin.getZ() + (north ? -9.5 : 10.5));
        level.sendParticles(ParticleTypes.POOF, f.getX(), f.getY() + 1, f.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
    }

    /** The tram brake in the concourse: a car on its way in stands for half a minute. Once a car. */
    public static void brake(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        BlockPos at = d.origin.offset(CanopyStation.BRAKE);
        if (!active(d) || !CanopyTram.waveOnItsWay()) {
            CanopyStory.bar(p, "message.allclear.canopy.brake_idle");
            return;
        }
        if (!CanopyTram.brake(BRAKE_TICKS)) {
            CanopyStory.bar(p, "message.allclear.canopy.brake_used");
            return;
        }
        d.bits |= CanopyStation.BRAKED;
        d.setDirty();
        level.playSound(null, at, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1F, 0.6F);
        CanopyStory.bar(p, "message.allclear.canopy.brake_held", BRAKE_TICKS / 20);
        Thoughts.say(p, "canopy_brake", Thoughts.STEWARD);
        Canopy.refresh(level);
    }

    // ---------------------------------------------------------------- the staff

    /**
     * The staff do not hit. One that reaches the player takes them by the arm: three seconds of being slowed and drawn
     * away from the core, and an apology. Hit it, and it lets go and keeps its distance for a while.
     */
    private static void restrain(ServerLevel level, Canopy.Data d, List<ServerPlayer> here) {
        long now = level.getGameTime();
        AABB core = new AABB(d.origin.getX() - 25, d.origin.getY() + 24, d.origin.getZ() - 25, d.origin.getX() + 26, d.origin.getY() + 32, d.origin.getZ() + 26);
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, core, e -> Canopy.isStaff(e) && e.getRole() == FacsimileEntity.Role.SETTLER && !e.isDark())) {
            ServerPlayer near = null;
            for (ServerPlayer p : here) if (core.contains(p.position()) && (near == null || p.distanceToSqr(f) < near.distanceToSqr(f))) near = p;
            if (near == null) continue;
            if (f.getLastHurtByMob() == near && f.tickCount - f.getLastHurtByMobTimestamp() < 60) {
                if (GRAB_AFTER.getOrDefault(f.getUUID(), 0L) < now + 200) {
                    GRAB_AFTER.put(f.getUUID(), now + 400);
                    HELD.remove(near.getUUID());
                    near.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    CanopyStory.says(near, f, "dialogue.allclear.settler.canopy_hold.let_go");
                }
                continue;
            }
            if (GRAB_AFTER.getOrDefault(f.getUUID(), 0L) > now) continue;
            if (f.distanceToSqr(near) > 2.4 * 2.4) {
                if (now % 20 < STEP) f.getNavigation().moveTo(near, 1.15);
                continue;
            }
            GRAB_AFTER.put(f.getUUID(), now + 240);
            HELD.put(near.getUUID(), now + 60);
            near.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4, false, false, true));
            // Drawn back from the middle of the room, toward whoever has hold of them.
            Vec3 away = f.position().subtract(near.position()).multiply(1, 0, 1);
            if (away.lengthSqr() > 1e-4) {
                near.setDeltaMovement(near.getDeltaMovement().add(away.normalize().scale(0.45)));
                near.hurtMarked = true;
            }
            level.playSound(null, near.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1F, 0.8F);
            CanopyStory.says(near, f, "dialogue.allclear.settler.canopy_hold." + (1 + f.getRandom().nextInt(CanopyStory.STAFF_HOLD_LINES)));
            CanopyStory.bar(near, "message.allclear.canopy.held");
        }
    }

    // ---------------------------------------------------------------- the outer doors

    private static void breach(ServerLevel level, Canopy.Data d, CompoundTag s, int phase, List<ServerPlayer> here, int elapsed) {
        int breach = s.getInt("Breach");
        long doors = 3L << CanopyStation.OUTER_BIT;
        if (breach == 0 && phase >= 2 && !here.isEmpty()) {
            boolean sealed = here.stream().allMatch(DomeglassVisorItem::sealed);
            for (ServerPlayer p : here) Thoughts.speak(p, sealed ? "canopy_breach_1" : "canopy_breach_unsealed", Thoughts.STEWARD);
            s.putInt("Breach", sealed ? 1 : 3);
            s.putInt("BreachAt", elapsed);
        } else if (breach == 1 && elapsed - s.getInt("BreachAt") >= 160) {
            // Only if they are all still sealed: it said it had checked.
            if (!here.stream().allMatch(DomeglassVisorItem::sealed)) {
                s.putInt("Breach", 3);
                return;
            }
            d.bits |= doors;
            s.putInt("Breach", 2);
            level.playSound(null, d.origin.offset(0, 26, 0), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2F, 0.5F);
            for (ServerPlayer p : here) {
                Thoughts.speak(p, "canopy_breach_self", Thoughts.SELF);
                p.sendSystemMessage(Component.translatable("message.allclear.canopy.breach_how").withStyle(net.minecraft.ChatFormatting.GOLD));
            }
        } else if (breach == 2) {
            if ((d.bits & doors) == 0) {
                s.putInt("Breach", 3);
                for (ServerPlayer p : here) Thoughts.speak(p, "canopy_breach_sealed", Thoughts.STEWARD);
                return;
            }
            if (elapsed - s.getInt("BreachAt") >= 160 + 1800) {
                d.bits &= ~doors;
                s.putInt("Breach", 3);
                for (ServerPlayer p : here) Thoughts.speak(p, "canopy_breach_closed", Thoughts.STEWARD);
                return;
            }
            // Everything loose in the core goes toward the nearest open door. Crouching holds on.
            AABB core = new AABB(d.origin.getX() - 25, d.origin.getY() + 24, d.origin.getZ() - 25, d.origin.getX() + 26, d.origin.getY() + 32, d.origin.getZ() + 26);
            boolean east = (d.bits >> CanopyStation.OUTER_BIT & 1) != 0, west = (d.bits >> (CanopyStation.OUTER_BIT + 1) & 1) != 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, core)) {
                if (e instanceof ServerPlayer p && (p.isSpectator() || p.gameMode.isCreative() || p.isShiftKeyDown())) continue;
                if (e instanceof FacsimileEntity f && (Canopy.isStaff(f) || working(d, f))) continue;
                double dx = e.getX() - d.origin.getX();
                boolean toEast = east && (!west || dx >= 0);
                Vec3 door = new Vec3(d.origin.getX() + (toEast ? 25.5 : -24.5), e.getY(), d.origin.getZ() + 0.5);
                Vec3 pull = door.subtract(e.position()).multiply(1, 0, 1);
                if (pull.lengthSqr() < 0.25) pull = new Vec3(toEast ? 1 : -1, 0, 0);
                e.setDeltaMovement(e.getDeltaMovement().add(pull.normalize().scale(e instanceof ServerPlayer ? 0.2 : 0.16)));
                e.hurtMarked = true;
            }
            if (elapsed % 20 == 0) level.playSound(null, d.origin.offset(0, 26, 0), SoundEvents.ELYTRA_FLYING, SoundSource.BLOCKS, 1.5F, 0.6F);
        }
        // What goes out of the doors is gone.
        for (FacsimileEntity f : squad(level, d)) if (f.getY() < d.origin.getY() - 12) f.discard();
    }

    private static boolean working(Canopy.Data d, FacsimileEntity f) {
        for (int i = 0; i < 3; i++) if (LinemanGoal.working(f, d.origin.offset(CanopyStation.SPLICES[i]))) return true;
        return false;
    }

    /** A hand wheel: seals one outer door of the core. */
    public static void seal(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        long bit = 1L << (CanopyStation.OUTER_BIT + i);
        BlockPos at = d.origin.offset(CanopyStation.WHEELS[i]);
        if ((d.bits & bit) == 0) {
            CanopyStory.bar(p, "message.allclear.canopy.wheel_shut");
            return;
        }
        d.bits &= ~bit;
        d.setDirty();
        BlockState lever = level.getBlockState(at);
        if (lever.hasProperty(LeverBlock.POWERED)) level.setBlock(at, lever.cycle(LeverBlock.POWERED), 3);
        level.playSound(null, at, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2F, 0.6F);
        CanopyStory.bar(p, "message.allclear.canopy.wheel_sealed", Component.translatable("message.allclear.canopy.door_" + i));
        Canopy.refresh(level);
    }

    // ---------------------------------------------------------------- back to the lockers

    /** Carried back to the refuge lockers at the hub airlock, whole, with everything they had. It costs a minute. */
    public static void back(ServerLevel level, Canopy.Data d, ServerPlayer p, boolean cost) {
        BlockPos refuge = d.origin.offset(CanopyStation.REFUGE);
        p.stopRiding();
        p.teleportTo(level, refuge.getX() + 0.5, refuge.getY(), refuge.getZ() + 0.5, 90F, 0F);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        p.getPersistentData().putInt(Canopy.EXPOSURE_TAG, 0);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4, false, false, true));
        HELD.remove(p.getUUID());
        if (cost && active(d)) {
            d.story.putInt("Prog", Math.max(0, d.story.getInt("Prog") - MINUTE));
            d.setDirty();
        }
        level.playSound(null, refuge, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1F, 0.8F);
        Thoughts.speak(p, "canopy_back", Thoughts.STEWARD);
        CanopyStory.bar(p, "message.allclear.canopy.back");
    }
}

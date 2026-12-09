package com.tmac2k.allclear.story;

import com.tmac2k.allclear.world.AllClearState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;

/**
 * B7: lattice surges in the hex hall and the pod room. The floor lights in a faint cyan grid with a rising hum; two
 * seconds later it surges for five. Anything raised is cover (a plinth, a step, your own blocks). On the floor a
 * suit holds some charge before the burn starts: Cradle 1 s, Vigil 3 s, Sovereign the whole surge.
 */
public final class LatticeSurge {
    private LatticeSurge() {}

    public static final int TELL = 40, SURGE = 100;
    static final int[] HELD = {0, 1, 3, 8};   // charge (seconds on the floor) each suit tier holds before burning

    /** A room's clock: when its next tell starts (game time). Runtime only. */
    static final Map<String, Long> NEXT = new HashMap<>();
    static final Map<UUID, Integer> CHARGE = new HashMap<>();
    static final Map<UUID, Integer> FLOOR_TICKS = new HashMap<>();

    /** The gap before the next tell: 40-60 s, or 25-35 s at alert level 2 and up. */
    public static int gap(int alert, net.minecraft.util.RandomSource rnd) {
        return alert >= 2 ? 500 + rnd.nextInt(201) : 800 + rnd.nextInt(401);
    }

    /** The surge phase at {@code now} for a room whose tell starts at {@code start}: 0 quiet, 1 tell, 2 surge. */
    public static int phase(long now, long start) {
        if (now < start) return 0;
        if (now < start + TELL) return 1;
        if (now < start + TELL + SURGE) return 2;
        return 0;
    }

    /** Which surge room a local position is in, or null. */
    static String room(BlockPos local) {
        for (var r : new com.tmac2k.allclear.worldgen.design.Facility.Room[] {com.tmac2k.allclear.worldgen.design.Facility.HEX_HALL, com.tmac2k.allclear.worldgen.design.Facility.PODS})
            if (local.getX() >= r.x0() && local.getX() <= r.x1() && local.getZ() >= r.z0() && local.getZ() <= r.z1() && local.getY() >= -1 && local.getY() <= r.h())
                return r.name();
        return null;
    }

    /** Feet on the room's floor (local y 0) and on the ground. Anything raised is cover. */
    public static boolean onFloor(BlockPos local, boolean grounded) {
        return grounded && local.getY() <= 0;
    }

    /** Whether the burn starts after {@code charge} seconds on the floor, for a suit of {@code tier}. */
    public static boolean burns(int tier, int charge) {
        return charge > HELD[Math.max(0, Math.min(3, tier))];
    }

    /** From {@link FacilityLife#tick}, every tick, for a player inside a facility. */
    static void tick(ServerPlayer p, ServerLevel level, Arena frame) {
        if (p.gameMode.getGameModeForPlayer() != GameType.SURVIVAL && p.gameMode.getGameModeForPlayer() != GameType.ADVENTURE) return;
        if (AllClearState.get(level).isStewardDestroyed() || Endings.defending(p) || p.getPersistentData().getBoolean(Monolith.MONOLITH_TAG)) return;
        BlockPos local = frame.local(p.blockPosition());
        String room = room(local);
        if (room == null) return;
        long now = level.getGameTime();
        String key = frame.origin().asLong() + ":" + room;
        Long start = NEXT.get(key);
        if (start == null || now >= start + TELL + SURGE) {
            start = now + gap(FacilityAlert.level(), p.getRandom());
            NEXT.put(key, start);
        }
        int ph = phase(now, start);
        if (ph == 0) {
            CHARGE.remove(p.getUUID());
            FLOOR_TICKS.remove(p.getUUID());
            return;
        }
        if (ph == 1) {
            if ((now - start) % 10 == 0) tell(p, level, frame, local);
            if (now - start == 0) p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.Holder.direct(SoundEvents.BEACON_POWER_SELECT), SoundSource.HOSTILE, p.getX(), p.getY(), p.getZ(), 0.8F, 0.6F, 0));
            return;
        }
        if (now - start == TELL) {
            level.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 0.6F, 1.8F);
            if (Thoughts.say(p, "steward_surge", Thoughts.STEWARD)) Story.award(p, "surge_seen");
        }
        if (FacilityDefenses.graced(p, now)) return;   // fresh from a respawn: no charge
        if (!onFloor(local, p.onGround())) return;
        int ft = FLOOR_TICKS.merge(p.getUUID(), 1, Integer::sum);
        if (ft % 20 != 0) return;
        int charge = CHARGE.merge(p.getUUID(), 1, Integer::sum);
        level.sendParticles(p, net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, false, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.3, 0.05, 0.3, 0.1);
        if (burns(SuitGates.suitTier(p), charge)) {
            p.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
            Thoughts.think(p, "surge_first");
        }
    }

    /** Cyan dust on the floor cells near the player, sent to them alone, at most 60. */
    static void tell(ServerPlayer p, ServerLevel level, Arena frame, BlockPos local) {
        var dust = new DustParticleOptions(new Vector3f(0.3F, 0.9F, 1F), 0.9F);
        var rnd = p.getRandom();
        int floorY = frame.world(0, 0, 0).getY();
        for (int i = 0; i < 60; i++) {
            double x = p.getX() + (rnd.nextDouble() - 0.5) * 20, z = p.getZ() + (rnd.nextDouble() - 0.5) * 20;
            level.sendParticles(p, dust, false, x, floorY + 0.05, z, 1, 0, 0, 0, 0);
        }
    }

    public static boolean surging(ServerLevel level, Arena frame) {
        long now = level.getGameTime();
        for (var e : NEXT.entrySet()) if (e.getKey().startsWith(frame.origin().asLong() + ":") && phase(now, e.getValue()) > 0) return true;
        return false;
    }

    static void forget(UUID id) {
        CHARGE.remove(id);
        FLOOR_TICKS.remove(id);
    }

    static void clearAll() {
        NEXT.clear();
        CHARGE.clear();
        FLOOR_TICKS.clear();
    }

    // ---------------------------------------------------------------- cover (B7)

    /** Raised spots to stand on in a room, away from its walls: a solid block on the floor with two of air above. */
    public static int coverSpots(net.minecraft.server.level.ServerLevel level, Monolith.Vault v, com.tmac2k.allclear.worldgen.design.Facility.Room r) {
        int n = 0;
        for (int x = r.x0() + 1; x < r.x1(); x++) for (int z = r.z0() + 1; z < r.z1(); z++)
            if (standable(level, FacilityHardware.at(v, x, 0, z))) n++;
        return n;
    }

    static boolean standable(net.minecraft.server.level.ServerLevel level, BlockPos p) {
        return level.getBlockState(p).isFaceSturdy(level, p, net.minecraft.core.Direction.UP)
                && level.getBlockState(p.above()).isAir() && level.getBlockState(p.above(2)).isAir();
    }

    public static final int MIN_COVER = 4;

    /**
     * Once per Facility: any surge room with fewer than {@link #MIN_COVER} raised spots gets service steps, polished
     * blackstone stairs against its long walls, three a side, so nobody is left with nowhere to stand.
     */
    public static int ensureCover(net.minecraft.server.level.ServerLevel level, Monolith.Vault v) {
        int placed = 0;
        for (var r : new com.tmac2k.allclear.worldgen.design.Facility.Room[] {com.tmac2k.allclear.worldgen.design.Facility.HEX_HALL, com.tmac2k.allclear.worldgen.design.Facility.PODS}) {
            if (coverSpots(level, v, r) >= MIN_COVER) continue;
            int[] zs = {r.z0() + 3, (r.z0() + r.z1()) / 2, r.z1() - 3};
            for (int z : zs) {
                placed += step(level, v, r.x0() + 1, z, net.minecraft.core.Direction.WEST);
                placed += step(level, v, r.x1() - 1, z, net.minecraft.core.Direction.EAST);
            }
        }
        if (placed > 0) com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] {} service steps added for surge cover at {}", placed, v.origin());
        return placed;
    }

    /** One step at local (x, 0, z), its high side to the wall; only into clear air. */
    static int step(net.minecraft.server.level.ServerLevel level, Monolith.Vault v, int x, int z, net.minecraft.core.Direction toWall) {
        BlockPos p = FacilityHardware.at(v, x, 0, z);
        if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir() || level.getBlockState(p.below()).isAir()) return 0;
        level.setBlock(p, net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, v.rot().rotate(toWall)), 2);
        return 1;
    }
}

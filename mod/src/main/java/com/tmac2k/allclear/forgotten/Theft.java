package com.tmac2k.allclear.forgotten;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.ForgottenEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

/**
 * Vehicle theft (docs/forgotten-spec.md section 6). A Forgotten getting away with something leaves in an empty,
 * unlocked vehicle nearby: any Immersive Aircraft (the Kestrel included), a boat in the water, or a tamed,
 * saddled horse that isn't tied up. Never the skiff or any other contraption. The vehicle goes to the nearest
 * ruined town ({@code allclear:ruins}, vanilla villages being gone from this world), is left there, and is
 * never deleted. While a player is near it travels for real; once it's more than {@link #UNSEEN} blocks from
 * every player it's set down at the town at once, so it never strands in an unloaded chunk.
 */
public final class Theft {
    public static final TagKey<Structure> TOWNS = TagKey.create(Registries.STRUCTURE, AllClear.id("forgotten_towns"));
    /** Beyond this from every player, the trip is finished at once. */
    public static final double UNSEEN = 96;
    /** How far they look for a vehicle to take. */
    public static final double VEHICLE_RANGE = 20;

    private Theft() {}

    /** Whether a Forgotten may leave in this vehicle. */
    public static boolean canTake(Entity v) {
        if (!v.isAlive() || v.isVehicle() || v.isPassenger()) return false;
        if (v instanceof immersive_aircraft.entity.VehicleEntity) {
            return ForgottenConfig.stealAircraft() && !AircraftKeys.isLocked(v);
        }
        if (!ForgottenConfig.stealVehicles()) return false;
        if (v instanceof Boat b) {
            return b.isInWater() || b.level().getFluidState(b.blockPosition()).is(FluidTags.WATER)
                    || b.level().getFluidState(b.blockPosition().below()).is(FluidTags.WATER);
        }
        if (v instanceof AbstractHorse h) {
            return h.isTamed() && h.isSaddled() && !h.isLeashed() && !h.isBaby();
        }
        return false;
    }

    public static boolean isAircraft(Entity v) {
        return v instanceof immersive_aircraft.entity.VehicleEntity;
    }

    /** The nearest ruined town to a point ~300 blocks out along {@code away}, at least 150 from the start. */
    public static BlockPos destination(ServerLevel level, Vec3 from, Vec3 away) {
        Vec3 dir = away.horizontalDistanceSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(away.x, 0, away.z).normalize();
        BlockPos probe = BlockPos.containing(from.add(dir.scale(300)));
        BlockPos town = null;
        try {
            town = level.findNearestMapStructure(TOWNS, probe, 24, false);
        } catch (RuntimeException e) {
            AllClear.LOGGER.warn("Forgotten: town search failed", e);
        }
        if (town != null && town.distToCenterSqr(from) >= 150 * 150) return town;
        return BlockPos.containing(from.add(dir.scale(400)));
    }

    /** The ground (top solid or fluid) at x, z, loading the chunk if it must. */
    public static BlockPos ground(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return new BlockPos(x, y, z);
    }

    public static boolean unseen(Entity e) {
        for (ServerPlayer p : ((ServerLevel) e.level()).players()) {
            if (!p.isSpectator() && p.distanceToSqr(e) < UNSEEN * UNSEEN) return false;
        }
        return true;
    }

    /** "north-east" and so on, from one point to another. */
    public static String heading(Vec3 from, BlockPos to) {
        double dx = to.getX() + 0.5 - from.x, dz = to.getZ() + 0.5 - from.z;
        double deg = Math.toDegrees(Math.atan2(dx, -dz));   // 0 = north, 90 = east
        String[] names = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};
        return names[Math.floorMod((int) Math.round(deg / 45.0), 8)];
    }

    /** Tells the players near the vehicle what happened and where it went. */
    public static void announce(ServerLevel level, Entity vehicle, BlockPos dest) {
        Component dir = Component.translatable("direction.allclear." + heading(vehicle.position(), dest));
        Component msg = Component.translatable("message.allclear.forgotten.vehicle_taken", vehicle.getDisplayName(), dir);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(vehicle) < 128 * 128) p.sendSystemMessage(msg);
        }
    }

    /**
     * The scripted flight for a stolen aircraft, used by the vehicle mixin in place of IA's own velocity:
     * a short takeoff run, a climb to ~28 blocks over the ground, cruise toward the town, then a descent onto it.
     * Returns null when the thief isn't flying this aircraft.
     */
    public static Vec3 flight(Entity aircraft) {
        if (!(aircraft.getFirstPassenger() instanceof ForgottenEntity thief) || thief.theftDestination() == null) return null;
        ServerLevel level = (ServerLevel) aircraft.level();
        BlockPos dest = thief.theftDestination();
        int t = thief.tickTheft();
        Vec3 p = aircraft.position();
        double dx = dest.getX() + 0.5 - p.x, dz = dest.getZ() + 0.5 - p.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        Vec3 dir = dist < 1.0E-3 ? Vec3.ZERO : new Vec3(dx / dist, 0, dz / dist);

        // Face where it's going, turning at most 5 degrees a tick.
        float want = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        float yaw = Mth.approachDegrees(aircraft.getYRot(), want, 5F);
        aircraft.setYRot(yaw);
        Vec3 fwd = new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));

        int groundHere = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
        Vec3 ahead = p.add(fwd.scale(12));
        int groundAhead = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(ahead.x), Mth.floor(ahead.z));
        double speed = Math.min(0.9, 0.05 + t * 0.02);
        double vy;
        if (dist > 40) {
            double cruise = Math.max(groundHere, groundAhead) + 28;
            vy = t < 20 && !aircraft.horizontalCollision ? 0 : Mth.clamp((cruise - p.y) * 0.08, -0.25, 0.3);
        } else {
            speed = Math.max(0.12, Math.min(speed, dist / 40 * 0.9));
            vy = Mth.clamp((groundHere + 0.2 - p.y) * 0.06, -0.3, 0.1);
        }
        if (aircraft.horizontalCollision) vy = 0.3;
        aircraft.setXRot((float) Mth.clamp(-vy * 60, -20, 20));
        return fwd.scale(speed).add(0, vy, 0);
    }
}

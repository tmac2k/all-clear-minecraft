package com.tmac2k.allclear.forgotten;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.ForgottenEntity;
import java.util.Comparator;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

/**
 * Vehicle theft (docs/forgotten-spec.md section 6, review 0156). A Forgotten getting away with something leaves
 * in an empty vehicle nearby: any Immersive Aircraft with fuel in its boiler (the Kestrel included), a boat in the water, or a
 * tamed, saddled horse that isn't tied up. Never the skiff or any other contraption. An aircraft spools up for
 * {@link #SPOOL_TICKS} first, loudly, and a hit or a player at the door pulls the thief out. The vehicle goes to
 * the nearest ruined town ({@code allclear:ruins}) within reach, is left there with a signal fire and a barrel
 * holding what the thief stole, and is never deleted. While a player is near it travels for real; once nobody
 * is close enough to keep it ticking it's set down there as soon as that chunk has loaded.
 */
public final class Theft {
    public static final TagKey<Structure> TOWNS = TagKey.create(Registries.STRUCTURE, AllClear.id("forgotten_towns"));
    /** Beyond this from every player, the trip is finished at once (less with a short simulation distance). */
    public static final double UNSEEN = 96;
    /** How far they look for a vehicle to take. */
    public static final double VEHICLE_RANGE = 20;
    /** An aircraft's engines spool up this long before it moves: the window to stop the theft. */
    public static final int SPOOL_TICKS = 60;
    /** Towns nearer than this, or farther, aren't used. */
    static final int MIN_TRIP = 150, MAX_TRIP = 700;
    /** Who last rode a vehicle, so a theft tells its owner wherever they are. */
    public static final String OWNER = "allclear_owner";
    /** An aircraft the thief bailed out of glides down for this many ticks under the theft script. */
    public static final String GLIDE = "allclear_glide";
    private static final TicketType<ChunkPos> TICKET = TicketType.create("allclear_theft", Comparator.comparingLong(ChunkPos::toLong), 200);

    private Theft() {}

    /** Whether a Forgotten may leave in this vehicle. */
    public static boolean canTake(Entity v) {
        if (!v.isAlive() || v.isVehicle() || v.isPassenger()) return false;
        if (v instanceof immersive_aircraft.entity.VehicleEntity) {
            return ForgottenConfig.stealAircraft() && AircraftFuel.hasFuel(v);
        }
        if (!ForgottenConfig.stealVehicles()) return false;
        if (v instanceof Boat b) {
            if (b.isLeashed()) return false;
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

    /**
     * The nearest ruined town to a point ~300 blocks out along {@code away}, between {@link #MIN_TRIP} and
     * {@link #MAX_TRIP} from the start; otherwise a point 400 blocks out. The search radius is in placement
     * cells (ruins: 10 chunks apart), so 4 covers ~640 blocks around the probe and stays cheap.
     */
    public static BlockPos destination(ServerLevel level, Vec3 from, Vec3 away) {
        Vec3 dir = away.horizontalDistanceSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(away.x, 0, away.z).normalize();
        BlockPos probe = BlockPos.containing(from.add(dir.scale(300)));
        BlockPos town = null;
        try {
            town = level.findNearestMapStructure(TOWNS, probe, 4, false);
        } catch (RuntimeException e) {
            AllClear.LOGGER.warn("Forgotten: town search failed", e);
        }
        if (town != null) {
            double dx = town.getX() + 0.5 - from.x, dz = town.getZ() + 0.5 - from.z;
            double d2 = dx * dx + dz * dz;
            if (d2 >= MIN_TRIP * MIN_TRIP && d2 <= MAX_TRIP * MAX_TRIP) return town;
        }
        return BlockPos.containing(from.add(dir.scale(400)));
    }

    /**
     * Keeps the chunk at x, z loading (off the server thread) and says whether it's ready: blocks and entities
     * both. A vehicle moved into a chunk whose entities are still loading is lost (the theft test checks).
     */
    public static boolean ready(ServerLevel level, int x, int z) {
        ChunkPos cp = new ChunkPos(x >> 4, z >> 4);
        level.getChunkSource().addRegionTicket(TICKET, cp, 2, cp);
        return level.getChunkSource().getChunkNow(cp.x, cp.z) != null && level.areEntitiesLoaded(cp.toLong());
    }

    /** Where to leave a vehicle near the town: the lowest of a few dry spots (street level, not a rooftop). */
    public static BlockPos landing(ServerLevel level, BlockPos town, RandomSource r) {
        BlockPos best = null;
        for (int i = 0; i < 8; i++) {
            int x = town.getX() + r.nextInt(13) - 6, z = town.getZ() + r.nextInt(13) - 6;
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (!level.getFluidState(p.below()).isEmpty()) continue;
            if (best == null || p.getY() < best.getY()) best = p;
        }
        if (best == null) best = new BlockPos(town.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, town.getX(), town.getZ()), town.getZ());
        return best;
    }

    /** Water near the town for a boat, or null. */
    @Nullable
    public static BlockPos water(ServerLevel level, BlockPos near) {
        for (int ring = 0; ring <= 24; ring += 2)
            for (int dx = -ring; dx <= ring; dx += 2)
                for (int dz = -ring; dz <= ring; dz += 2) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    int x = near.getX() + dx, z = near.getZ() + dz;
                    if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
                    BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
                    if (level.getFluidState(top).is(FluidTags.WATER)) return top.above();
                }
        return null;
    }

    /**
     * Leaves the vehicle where it was taken to: a boat in water if there's any, a horse tied to a fence post,
     * and beside it a signal fire (smoke seen from afar) and a barrel holding what the thief took.
     */
    public static void leave(ServerLevel level, Entity v, BlockPos town, ItemStack loot, RandomSource r) {
        BlockPos spot = landing(level, town, r);
        if (v instanceof Boat) {
            BlockPos w = water(level, spot);
            if (w != null) spot = w;
        }
        v.teleportTo(level, spot.getX() + 0.5, spot.getY() + 0.05, spot.getZ() + 0.5, java.util.Set.of(), v.getYRot(), 0F);
        v.setDeltaMovement(Vec3.ZERO);
        v.fallDistance = 0;
        if (v instanceof AbstractHorse horse) {
            BlockPos post = free(level, spot, 2);
            if (post != null) {
                level.setBlockAndUpdate(post, Blocks.OAK_FENCE.defaultBlockState());
                horse.setLeashedTo(LeashFenceKnotEntity.getOrCreateKnot(level, post), true);
            }
        }
        signal(level, spot, loot, r);
    }

    /** A hay bale with a lit campfire on it (signal smoke) and a barrel of the stolen goods next to it. */
    public static void signal(ServerLevel level, BlockPos near, ItemStack loot, RandomSource r) {
        BlockPos fire = free(level, near.offset(r.nextBoolean() ? 3 : -3, 0, r.nextBoolean() ? 2 : -2), 0);
        if (fire == null || !level.getBlockState(fire.above()).canBeReplaced()) return;
        level.setBlockAndUpdate(fire, Blocks.HAY_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(fire.above(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
        if (loot.isEmpty()) return;
        BlockPos barrel = free(level, fire.offset(1, 0, 0), 0);
        if (barrel == null) barrel = free(level, fire.offset(-1, 0, 0), 0);
        if (barrel == null) return;
        level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
        if (level.getBlockEntity(barrel) instanceof BarrelBlockEntity b) b.setItem(13, loot.copy());
    }

    /** A replaceable spot on the ground at or around {@code at} (within {@code r}), or null. */
    @Nullable
    static BlockPos free(ServerLevel level, BlockPos at, int r) {
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                int x = at.getX() + dx, z = at.getZ() + dz;
                if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
                BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (Math.abs(p.getY() - at.getY()) > 2 || !level.getFluidState(p.below()).isEmpty()) continue;
                if (level.getBlockState(p).canBeReplaced() && level.getBlockState(p.below()).isSolid()) return p;
            }
        return null;
    }

    /** Nobody close enough to see it, or to keep its chunk ticking. */
    public static boolean unseen(Entity e) {
        ServerLevel level = (ServerLevel) e.level();
        double range = Math.min(UNSEEN, level.getServer().getPlayerList().getSimulationDistance() * 16 - 24);
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && p.distanceToSqr(e) < range * range) return false;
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

    /** Tells the owner (wherever they are in this dimension) and anyone near the vehicle what happened. */
    public static void announce(ServerLevel level, Entity vehicle, BlockPos dest) {
        Component dir = Component.translatable("direction.allclear." + heading(vehicle.position(), dest));
        Component msg = Component.translatable("message.allclear.forgotten.vehicle_taken", vehicle.getDisplayName(), dir);
        AllClear.LOGGER.info("Forgotten: {} taken from {} toward {}", vehicle.getName().getString(), vehicle.blockPosition().toShortString(), dest.toShortString());
        UUID owner = owner(vehicle);
        for (ServerPlayer p : level.players()) {
            if (p.getUUID().equals(owner) || p.distanceToSqr(vehicle) < 128 * 128) {
                p.sendSystemMessage(msg);
                // Who they are comes first, if this is how the player meets them.
                com.tmac2k.allclear.story.Thoughts.think(p, "forgotten");
                com.tmac2k.allclear.story.Thoughts.think(p, "forgotten_doors");
                com.tmac2k.allclear.story.Thoughts.think(p, "forgotten_vehicle");
                com.tmac2k.allclear.story.Story.award(p, "forgotten_seen");
                com.tmac2k.allclear.story.Story.stewardForgotten(p);
            }
        }
    }

    @Nullable
    public static UUID owner(Entity vehicle) {
        if (vehicle instanceof AbstractHorse h && h.getOwnerUUID() != null) return h.getOwnerUUID();
        var tag = vehicle.getPersistentData();
        return tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
    }

    /**
     * The scripted flight for a stolen aircraft, used by the vehicle mixin in place of IA's own velocity: engines
     * spool up on the spot, then a short takeoff run, a climb to ~28 blocks over the treetops, cruise toward the
     * town, then a descent onto it. An aircraft the thief bailed out of glides down. Returns null when neither
     * applies, leaving IA in charge.
     */
    @Nullable
    public static Vec3 flight(Entity aircraft) {
        if (!(aircraft.getFirstPassenger() instanceof ForgottenEntity thief) || !thief.isAlive() || thief.theftDestination() == null) {
            return glide(aircraft);
        }
        ServerLevel level = (ServerLevel) aircraft.level();
        BlockPos dest = thief.theftDestination();
        int t = thief.tickTheft();
        if (aircraft instanceof immersive_aircraft.entity.EngineVehicle ev) ev.setEngineTarget(1F);   // engine sound and glow
        if (t == 0) {
            level.playSound(null, aircraft.blockPosition(), com.tmac2k.allclear.flyer.KestrelEntity.startupSound(), SoundSource.NEUTRAL, 4F, 1F);
        }
        if (t < SPOOL_TICKS) return new Vec3(0, Math.min(0, aircraft.getDeltaMovement().y), 0);
        t -= SPOOL_TICKS;
        Vec3 p = aircraft.position();
        double dx = dest.getX() + 0.5 - p.x, dz = dest.getZ() + 0.5 - p.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        Vec3 dir = dist < 1.0E-3 ? Vec3.ZERO : new Vec3(dx / dist, 0, dz / dist);

        // Face where it's going, turning at most 5 degrees a tick.
        float want = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        float yaw = Mth.approachDegrees(aircraft.getYRot(), want, 5F);
        aircraft.setYRot(yaw);
        Vec3 fwd = new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));

        int groundHere = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(p.x), Mth.floor(p.z));
        Vec3 ahead = p.add(fwd.scale(12));
        int groundAhead = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(ahead.x), Mth.floor(ahead.z));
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

    /** An empty aircraft whose thief bailed out: it sinks gently and slows until it's down. */
    @Nullable
    private static Vec3 glide(Entity aircraft) {
        var tag = aircraft.getPersistentData();
        int left = tag.getInt(GLIDE);
        if (left <= 0) return null;
        if (aircraft.isVehicle() || aircraft.onGround() || aircraft.isInWater()) {
            tag.remove(GLIDE);
            if (aircraft instanceof immersive_aircraft.entity.EngineVehicle ev) ev.setEngineTarget(0F);
            return null;
        }
        tag.putInt(GLIDE, left - 1);
        aircraft.fallDistance = 0;
        Vec3 v = aircraft.getDeltaMovement();
        return new Vec3(v.x * 0.94, Math.max(-0.15, Math.min(v.y, 0) - 0.02), v.z * 0.94);
    }
}

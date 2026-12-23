package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.design.CanopyStation;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * CANOPY's tram: a small car that runs the lane beside the walkway, from the hub out each spoke and round the
 * ring. A visitor calls it at a stop and rides; during a hold STEWARD's people arrive in it. The car is an unseen
 * stand carrying a few display blocks, moved along a line of points: no rails, nothing to derail.
 */
public final class CanopyTram {
    private CanopyTram() {}

    public static final String TAG = "allclear_canopy_tram";
    /** Blocks a tick: the long spoke in six seconds. */
    static final double SPEED = 0.8;
    /** A car bringing STEWARD's people in rides a quarter of the ring and then the spoke: about half a minute, so it can be read and braked. */
    static final double WAVE_SPEED = 0.45;
    static final List<Car> CARS = new ArrayList<>();

    static final class Car {
        final List<Vec3> path;          // world points
        final double length;
        double travelled;
        int held;                       // ticks the brake still holds it
        boolean wasHeld;
        @Nullable Entity stand;
        final List<Entity> parts = new ArrayList<>();
        @Nullable java.util.UUID rider;
        @Nullable Runnable arrive;
        Vec3 off;                       // where a rider is put down
        final boolean wave;
        double speed = SPEED;
        int q;

        Car(List<Vec3> path, Vec3 off, boolean wave) {
            this.path = path;
            this.off = off;
            this.wave = wave;
            double l = 0;
            for (int i = 1; i < path.size(); i++) l += path.get(i).distanceTo(path.get(i - 1));
            length = l;
        }

        Vec3 at(double d) {
            for (int i = 1; i < path.size(); i++) {
                double seg = path.get(i).distanceTo(path.get(i - 1));
                if (d <= seg || i == path.size() - 1) return path.get(i - 1).lerp(path.get(i), seg <= 0 ? 1 : Math.min(1, d / seg));
                d -= seg;
            }
            return path.get(path.size() - 1);
        }
    }

    static void reset() {
        for (Car c : CARS) discard(c);
        CARS.clear();
    }

    /** A point in the lane of spoke {@code q}, {@code u} out from the hub. */
    private static Vec3 lane(BlockPos o, int q, double u) {
        return new Vec3(o.getX() + CanopyStation.frameX(q, 0, 0) + 0.5 + fx(q, u, -5), o.getY() + 1, o.getZ() + 0.5 + fz(q, u, -5));
    }

    private static double fx(int q, double u, double v) {
        return switch (q) { case 0 -> u; case 1 -> -v; case 2 -> -u; default -> v; };
    }

    private static double fz(int q, double u, double v) {
        return switch (q) { case 0 -> v; case 1 -> u; case 2 -> -v; default -> -u; };
    }

    private static Vec3 platform(BlockPos o, int q, boolean hub) {
        return hub ? new Vec3(o.getX() + 0.5 + fx(q, 17, -1), o.getY() + 1, o.getZ() + 0.5 + fz(q, 17, -1))
                : new Vec3(o.getX() + 0.5 + fx(q, 109, 0), o.getY() + 1, o.getZ() + 0.5 + fz(q, 109, 0));
    }

    /** The line out a spoke: hub berth to ring stop, or back. */
    static List<Vec3> spoke(BlockPos o, int q, boolean outward) {
        List<Vec3> path = new ArrayList<>(List.of(lane(o, q, 16), lane(o, q, 114)));
        if (!outward) java.util.Collections.reverse(path);
        return path;
    }

    /** The quarter of the ring from stop {@code q} to the next, clockwise (east, south, west, north) or back. */
    static List<Vec3> arc(BlockPos o, int q, boolean clockwise) {
        List<Vec3> path = new ArrayList<>();
        path.add(lane(o, q, 114));
        for (int step = 1; step <= 17; step++) {
            double a = Math.toRadians(q * 90 + (clockwise ? step : -step) * 5);
            path.add(new Vec3(o.getX() + 0.5 + Math.cos(a) * 115, o.getY() + 1, o.getZ() + 0.5 + Math.sin(a) * 115));
        }
        path.add(lane(o, Math.floorMod(q + (clockwise ? 1 : -1), 4), 114));
        return path;
    }

    /** A visitor's ride: from the hub out spoke q (kind 0), in from stop q (1), or round to the next stop (2 clockwise, 3 anticlockwise). */
    public static boolean ride(ServerLevel level, BlockPos o, ServerPlayer p, int q, int kind) {
        for (Car c : CARS) if (p.getUUID().equals(c.rider)) return false;
        int to = kind == 2 ? Math.floorMod(q + 1, 4) : kind == 3 ? Math.floorMod(q - 1, 4) : q;
        Car car = new Car(kind == 0 ? spoke(o, q, true) : kind == 1 ? spoke(o, q, false) : arc(o, q, kind == 2), platform(o, to, kind == 1), false);
        build(level, car);
        if (car.stand == null) return false;
        car.rider = p.getUUID();
        p.startRiding(car.stand, true);
        level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.6F);
        CARS.add(car);
        return true;
    }

    /** A car sent in from stop q during a hold: {@code arrive} runs when it reaches the hub. */
    static Car wave(ServerLevel level, BlockPos o, int q, Runnable arrive) {
        List<Vec3> path = new ArrayList<>(arc(o, Math.floorMod(q - 1, 4), true));
        path.addAll(spoke(o, q, false));
        Car car = new Car(path, platform(o, q, true), true);
        car.arrive = arrive;
        car.speed = WAVE_SPEED;
        car.q = Math.floorMod(q - 1, 4);
        build(level, car);
        CARS.add(car);
        return car;
    }

    /** The brake: the car nearest the hub that has not been held yet stands still for this long. Once a car. */
    static boolean brake(int ticks) {
        Car first = null;
        for (Car c : CARS) if (c.wave && !c.wasHeld && (first == null || c.length - c.travelled < first.length - first.travelled)) first = c;
        if (first == null) return false;
        first.held = ticks;
        first.wasHeld = true;
        return true;
    }

    /** The car that will dock next: {the stop it left from, ticks still to run, ticks the brake still holds it, ticks the whole ride takes}, or null. */
    static int[] leading() {
        Car first = null;
        for (Car c : CARS) if (c.wave && (first == null || c.length - c.travelled + c.held * c.speed < first.length - first.travelled + first.held * first.speed)) first = c;
        if (first == null) return null;
        return new int[]{first.q, (int) Math.ceil((first.length - first.travelled) / first.speed), first.held, (int) Math.ceil(first.length / first.speed)};
    }

    /** Tests: every car on its way in is nearly there. */
    public static void hurry() {
        for (Car c : CARS) if (c.wave) {
            c.travelled = Math.max(c.travelled, c.length - 8);
            c.held = 0;
        }
    }

    /** Whether the car that docks next is being held by the brake. */
    public static boolean held() {
        int[] car = leading();
        return car != null && car[2] > 0;
    }

    public static boolean waveOnItsWay() {
        for (Car c : CARS) if (c.wave) return true;
        return false;
    }

    private static void build(ServerLevel level, Car car) {
        Vec3 at = car.path.get(0);
        if (!level.isLoaded(BlockPos.containing(at))) return;                        // nobody near enough to see it: it runs unseen
        ArmorStand stand = EntityType.ARMOR_STAND.create(level);
        if (stand == null) return;
        stand.setPos(at.x, at.y, at.z);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.setInvulnerable(true);
        stand.setSilent(true);
        CompoundTag small = new CompoundTag();
        stand.addAdditionalSaveData(small);
        small.putBoolean("Small", true);
        small.putBoolean("NoBasePlate", true);
        stand.readAdditionalSaveData(small);
        stand.addTag(TAG);
        level.addFreshEntity(stand);
        car.stand = stand;
        // The car: a glossy pad, a light under it, a cyan rail fore and aft.
        part(level, car, ModBlocks.BLACK_GLOSSY_PANEL.get().defaultBlockState(), -1.2F, -0.95F, -1.2F, 2.4F, 0.25F, 2.4F);
        part(level, car, CanopyStation.LIT, -0.4F, -1.1F, -0.4F, 0.8F, 0.2F, 0.8F);
        part(level, car, Blocks.CYAN_STAINED_GLASS.defaultBlockState(), -1.2F, -0.7F, -1.2F, 2.4F, 0.7F, 0.12F);
        part(level, car, Blocks.CYAN_STAINED_GLASS.defaultBlockState(), -1.2F, -0.7F, 1.08F, 2.4F, 0.7F, 0.12F);
    }

    private static void part(ServerLevel level, Car car, BlockState state, float x, float y, float z, float sx, float sy, float sz) {
        Entity display = EntityType.BLOCK_DISPLAY.create(level);
        if (display == null || car.stand == null) return;
        CompoundTag tag = new CompoundTag();
        display.saveWithoutId(tag);
        tag.put("block_state", NbtUtils.writeBlockState(state));
        CompoundTag t = new CompoundTag();
        t.put("translation", floats(x, y, z));
        t.put("scale", floats(sx, sy, sz));
        t.put("left_rotation", floats(0, 0, 0, 1));
        t.put("right_rotation", floats(0, 0, 0, 1));
        tag.put("transformation", t);
        tag.putInt("teleport_duration", 3);
        display.load(tag);
        display.setPos(car.stand.getX(), car.stand.getY(), car.stand.getZ());
        display.addTag(TAG);
        level.addFreshEntity(display);
        display.startRiding(car.stand, true);
        car.parts.add(display);
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float v : values) list.add(FloatTag.valueOf(v));
        return list;
    }

    private static void discard(Car car) {
        if (car.stand != null) {
            car.stand.ejectPassengers();
            car.stand.discard();
        }
        for (Entity e : car.parts) e.discard();
    }

    /** Every tick: each car moves along its line; at the end it sets its rider down, or lets its wave off. */
    static void tick(ServerLevel level) {
        if (CARS.isEmpty()) return;
        for (Iterator<Car> it = CARS.iterator(); it.hasNext(); ) {
            Car car = it.next();
            if (car.held > 0) car.held--;
            else car.travelled += car.speed;
            Vec3 at = car.at(car.travelled);
            if (car.stand != null && car.stand.isAlive()) {
                Vec3 ahead = car.at(car.travelled + 1);
                car.stand.setYRot((float) Math.toDegrees(Math.atan2(-(ahead.x - at.x), ahead.z - at.z)));
                car.stand.setPos(at.x, at.y, at.z);
                if (level.getGameTime() % 8 == 0 && car.held == 0) level.playSound(null, BlockPos.containing(at), SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5F, 1.8F);
            }
            ServerPlayer rider = car.rider == null ? null : level.getServer().getPlayerList().getPlayer(car.rider);
            boolean left = car.rider != null && (rider == null || car.stand == null || rider.getVehicle() != car.stand);
            if (car.travelled < car.length && !left) continue;
            it.remove();
            discard(car);
            if (rider != null && !left) {
                rider.teleportTo(level, car.off.x, car.off.y, car.off.z, rider.getYRot(), rider.getXRot());
                level.playSound(null, rider.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8F, 1.2F);
            }
            if (car.arrive != null && car.travelled >= car.length) car.arrive.run();
        }
    }

    /** Anything of a tram's left behind by a restart: no car owns it, so it goes. */
    static void sweep(ServerLevel level, BlockPos o) {
        var box = new net.minecraft.world.phys.AABB(o).inflate(170, 60, 170);
        for (Entity e : level.getEntities((Entity) null, box, e -> e.getTags().contains(TAG))) {
            boolean owned = false;
            for (Car c : CARS) if (c.stand == e || c.parts.contains(e)) owned = true;
            if (!owned) e.discard();
        }
    }
}

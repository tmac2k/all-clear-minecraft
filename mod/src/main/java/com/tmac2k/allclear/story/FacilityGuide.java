package com.tmac2k.allclear.story;

import com.tmac2k.allclear.worldgen.design.Facility.Room;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.joml.Vector3f;

/**
 * Polish plan C5 / C6, fun review P1-13: the way forward inside STEWARD's facility. While you're on its ground
 * floor, a line of motes runs along the floor ahead of you toward the next thing you haven't done: the pods until
 * the crew are out (or you've been in the pods room), then the map room, then the hex hall. Each goal has its zone's
 * colour (pods warm white, the map room deep blue, the hex hall STEWARD red), and the line burns brighter while you're closing on it. Drawn at run
 * time from the facility's own floor plan, so it works in worlds made before it existed.
 */
public final class FacilityGuide {
    private FacilityGuide() {}

    /** How far ahead of you the line runs, in blocks; once a second, from the story tick. */
    static final int AHEAD = 16;

    /** Routes in the facility's local frame (x, z), from the gate along the corridors to the middle of each goal room. */
    public static final int[][] PODS = {{0, -36}, {0, -20}, {10, -20}, {20, -15}};
    public static final int[][] MAP = {{0, -36}, {0, 0}, {-7, 0}, {-18, 0}};
    public static final int[][] HEX = {{0, -36}, {0, 6}, {-2, 8}, {-2, 12}, {0, 14}, {0, 30}};   // round the figure at (0, 10)

    /** Zone colours (C5); the hex hall is STEWARD's own red, so its line can't be taken for the pods' warm white. */
    static final Vector3f WARM = new Vector3f(1F, 0.85F, 0.6F), BLUE = new Vector3f(0.25F, 0.4F, 1F), RED = new Vector3f(0.95F, 0.12F, 0.1F);

    /** Saved in the player's story data once they've stood in the pods room: the line moves on from there. */
    static final String PODS_VISITED = "FacilityPodsVisited";

    /** Each player's last distance to their goal, so the line can brighten when they close on it. */
    private static final Map<UUID, Double> LAST = new HashMap<>();

    /**
     * Which goal, or null when there's nothing left to guide to (or STEWARD's fight is on). The pods until the crew
     * are out or the player has been in the pods room (they've seen it; freeing the rest is up to them), then the map
     * room, then the hex hall.
     */
    static String goal(ServerPlayer p) {
        if (Endings.ended(p) || Endings.defending(p) || !Story.has(p, "facility_entered")) return null;
        if (!Story.has(p, "crew_all") && !StoryEvents.data(p).getBoolean(PODS_VISITED)) return "pods";
        if (!Story.has(p, "map_room")) return "map";
        return "hex";
    }

    static int[][] route(String goal) {
        return switch (goal) { case "pods" -> PODS; case "map" -> MAP; default -> HEX; };
    }

    static Room room(String goal) {
        return switch (goal) {
            case "pods" -> com.tmac2k.allclear.worldgen.design.Facility.PODS;
            case "map" -> com.tmac2k.allclear.worldgen.design.Facility.MAP;
            default -> com.tmac2k.allclear.worldgen.design.Facility.HEX_HALL;
        };
    }

    static Vector3f colour(String goal) {
        return switch (goal) { case "pods" -> WARM; case "map" -> BLUE; default -> RED; };
    }

    /** Which ground-floor room (local coords) you're in, or null in a corridor. */
    static Room roomAt(BlockPos local) {
        for (Room r : com.tmac2k.allclear.worldgen.design.Facility.ROOMS)
            if (local.getX() >= r.x0() && local.getX() <= r.x1() && local.getZ() >= r.z0() && local.getZ() <= r.z1() && local.getY() >= -1 && local.getY() <= r.h()) return r;
        return null;
    }

    /**
     * C7: each zone sounds like itself, for you alone, every few seconds: the pods breathe, the growth chambers
     * bubble, the map room chimes, the hex hall hums low, the corridors carry STEWARD's faint machine tone.
     */
    static void ambience(ServerPlayer player, Room room) {
        if (player.tickCount % 120 != 0 || Endings.defending(player)) return;
        var rnd = player.getRandom();
        float pitch = 0.8F + rnd.nextFloat() * 0.3F;
        String name = room == null ? "corridor" : room.name();
        switch (name) {
            case "pods" -> player.playNotifySound(net.minecraft.sounds.SoundEvents.CONDUIT_AMBIENT, net.minecraft.sounds.SoundSource.AMBIENT, 0.5F, 0.6F);
            case "growth" -> player.playNotifySound(net.minecraft.sounds.SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, net.minecraft.sounds.SoundSource.AMBIENT, 0.7F, pitch);
            case "map" -> player.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.AMBIENT, 0.8F, 1.4F + rnd.nextFloat() * 0.4F);
            case "hex_hall" -> player.playNotifySound(net.minecraft.sounds.SoundEvents.BEACON_AMBIENT, net.minecraft.sounds.SoundSource.AMBIENT, 0.9F, 0.5F);
            case "vault_stair" -> player.playNotifySound(net.minecraft.sounds.SoundEvents.BEACON_AMBIENT, net.minecraft.sounds.SoundSource.AMBIENT, 0.6F, 1.2F);
            default -> player.playNotifySound(net.minecraft.sounds.SoundEvents.BEACON_AMBIENT, net.minecraft.sounds.SoundSource.AMBIENT, 0.3F, 0.8F);
        }
    }

    /** From {@link StoryEvents}' player tick. */
    static void tick(ServerPlayer player, ServerLevel level) {
        Arena here = Arena.find(player);
        if (here != null) {
            FacilityLife.tick(player, level, here);   // C7: screens, moving light, watching sentries
            FacilityAlert.tick(level, here);   // B3
            BlockPos l = here.local(player.blockPosition());
            Room in = roomAt(l);
            if (in == com.tmac2k.allclear.worldgen.design.Facility.PODS) StoryEvents.data(player).putBoolean(PODS_VISITED, true);
            if (in == com.tmac2k.allclear.worldgen.design.Facility.GROWTH) Adam.onGrowth(player, level, here);   // 8.3: he wakes
            if (!com.tmac2k.allclear.world.AllClearState.get(level).isStewardDestroyed() && l.getY() >= -2 && l.getY() <= 30) ambience(player, in);
        }
        String goal = goal(player);
        if (goal == null) { LAST.remove(player.getUUID()); return; }
        Arena frame = here;   // the facility's halls piece carries the shared local frame
        if (frame == null) { LAST.remove(player.getUUID()); return; }
        BlockPos local = frame.local(player.blockPosition());
        if (local.getY() < -2 || local.getY() > 8) return;   // the ground floor only
        Room r = room(goal);
        if (local.getX() >= r.x0() && local.getX() <= r.x1() && local.getZ() >= r.z0() && local.getZ() <= r.z1()) return;   // there
        double[] along = path(route(goal), local.getX(), local.getZ());
        if (along == null) return;
        double left = along[1];
        Double before = LAST.put(player.getUUID(), left);
        boolean closing = before != null && left < before - 0.5;
        DustParticleOptions dust = new DustParticleOptions(colour(goal), closing ? 1.6F : 0.9F);
        int[][] route = route(goal);
        for (double s = along[0] + 1; s <= Math.min(along[0] + AHEAD, total(route)); s += 1) {
            double[] at = point(route, s);
            BlockPos w = frame.world((int) Math.floor(at[0]), 0, (int) Math.floor(at[1]));
            level.sendParticles(player, dust, false, w.getX() + 0.5, w.getY() + 0.15, w.getZ() + 0.5, 1, 0.1, 0, 0.1, 0);
        }
    }

    /** Total length of a route. */
    public static double total(int[][] r) {
        double t = 0;
        for (int i = 1; i < r.length; i++) t += Math.hypot(r[i][0] - r[i - 1][0], r[i][1] - r[i - 1][1]);
        return t;
    }

    /**
     * Where (x, z) is along the route: {distance along it of the nearest point, distance left to the end}, or null
     * when it's more than 12 blocks from the route (off in a side room, where a line on the floor would mislead).
     */
    public static double[] path(int[][] r, double x, double z) {
        double best = Double.MAX_VALUE, bestS = 0, s = 0;
        for (int i = 1; i < r.length; i++) {
            double ax = r[i - 1][0], az = r[i - 1][1], dx = r[i][0] - ax, dz = r[i][1] - az, len = Math.hypot(dx, dz);
            double t = len == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (z - az) * dz) / (len * len)));
            double d = Math.hypot(ax + dx * t - x, az + dz * t - z);
            if (d < best) { best = d; bestS = s + t * len; }
            s += len;
        }
        return best > 12 ? null : new double[] {bestS, s - bestS};
    }

    /** The point {@code s} blocks along the route. */
    public static double[] point(int[][] r, double s) {
        for (int i = 1; i < r.length; i++) {
            double ax = r[i - 1][0], az = r[i - 1][1], dx = r[i][0] - ax, dz = r[i][1] - az, len = Math.hypot(dx, dz);
            if (s <= len || i == r.length - 1) { double t = len == 0 ? 0 : Math.min(1, s / len); return new double[] {ax + dx * t, az + dz * t}; }
            s -= len;
        }
        return new double[] {r[0][0], r[0][1]};
    }

    static void forget(UUID id) {
        LAST.remove(id);
    }

    static void clearAll() {
        LAST.clear();
    }
}

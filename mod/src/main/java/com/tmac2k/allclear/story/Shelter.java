package com.tmac2k.allclear.story;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * Is this a shelter (game plan 1.4)? A flood fill through open space from where the player stands:
 * the space is <b>sealed</b> when it closes in under a roof without reaching the sky or wandering
 * too far, <b>solid</b> when none of its walls are soft (the Restless claw through those), and
 * <b>lit</b> when some of it is bright. Works for any base, not just the Pilgrim.
 *
 * <p>When it leaks, {@link #showDrafts} puts drifting dust where the openings are, so the player
 * sees where to build instead of guessing.
 */
public final class Shelter {
    private Shelter() {}

    /** Bigger than any day-one shelter, small enough to check in a tick. */
    public static final int MAX_CELLS = 3000;
    public static final int MAX_RADIUS = 24;
    public static final int LIT_LEVEL = 8;

    public record Result(boolean sealed, int cells, List<BlockPos> drafts, List<BlockPos> softWalls, List<BlockPos> woodWalls, int light, boolean tooBig) {
        public boolean solid() {
            return softWalls.isEmpty();
        }

        public boolean lit() {
            return light >= LIT_LEVEL;
        }
    }

    /** Open to walk and squeeze through: no collision box (air, plants, open doors, light strips). */
    public static boolean passable(BlockGetter level, BlockPos p) {
        return open(level, p);
    }

    static boolean open(BlockGetter level, BlockPos p) {
        var s = level.getBlockState(p);
        // An open door is a gap: its panel stands at the edge of the cell (the cockpit hatch, a shelter door left open).
        if (s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock && s.getValue(net.minecraft.world.level.block.DoorBlock.OPEN)) return true;
        return s.getCollisionShape(level, p).isEmpty();
    }

    /**
     * A wall the Restless can claw through: earthy, leafy or woolly blocks (anything softer than
     * glass to mine, glass itself excepted), wooden doors and trapdoors, fence gates and glass panes.
     * Stone, planks, glass blocks, metal and hull plate hold.
     */
    public static boolean soft(BlockGetter level, BlockPos p, BlockState s) {
        if (s.isAir()) return false;
        if (s.is(CLAW_PROOF)) return false;
        if (s.is(BlockTags.WOODEN_DOORS) || s.is(BlockTags.WOODEN_TRAPDOORS) || s.is(BlockTags.FENCE_GATES)
                || s.is(Tags.Blocks.GLASS_PANES)) return true;
        if (s.is(Tags.Blocks.GLASS_BLOCKS)) return false;
        float hardness = s.getDestroySpeed(level, p);
        return hardness >= 0 && hardness < 0.9F;
    }

    /** Blocks the Restless never claw: story fixtures, holograms, the hatch, and pipes, cables, belts and shafts ({@code machine_links}). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> CLAW_PROOF =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, com.tmac2k.allclear.AllClear.id("claw_proof"));

    /** Beds, carpets, ladders and the like: part of the room, not its walls. */
    static boolean furniture(BlockState s) {
        return s.is(BlockTags.BEDS) || s.is(BlockTags.WOOL_CARPETS) || s.is(BlockTags.CLIMBABLE) || s.is(BlockTags.BANNERS);
    }

    /**
     * Light strips: a sliver of glass on a wall, not the wall. The check looks through them to what they're
     * mounted on (the Pilgrim's cockpit ceiling strips read as three soft walls, owner Dec 8).
     */
    static boolean lamp(BlockState s) {
        return s.getBlock() instanceof com.tmac2k.allclear.block.LightStripBlock;
    }

    /** Wood: planks, logs, wooden stairs, slabs and fences. They hold for a while, not for good. */
    public static boolean wooden(BlockState s) {
        return !s.is(CLAW_PROOF) && (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || s.is(BlockTags.WOODEN_STAIRS)
                || s.is(BlockTags.WOODEN_SLABS) || s.is(BlockTags.WOODEN_FENCES));
    }

    /** Anything a Restless can get through, given time. */
    public static boolean clawable(BlockGetter level, BlockPos p, BlockState s) {
        if (level instanceof net.minecraft.world.level.Level world && CradleDefence.keeps(world, p, s)) return false;
        return soft(level, p, s) || wooden(s);
    }

    /** Ticks for one Restless to claw through: seconds for soft walls, longer for doors, about 25 s for wood. */
    public static int clawTicks(BlockGetter level, BlockPos p, BlockState s) {
        if (wooden(s)) return 500;
        if (s.is(BlockTags.WOODEN_DOORS) || s.is(BlockTags.WOODEN_TRAPDOORS) || s.is(BlockTags.FENCE_GATES)) return 120;
        return 70;
    }

    /** Nothing above this cell blocks movement all the way up: open to the sky (the height map, so it is right at once). */
    static boolean openSky(ServerLevel level, BlockPos p) {
        return p.getY() >= level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ());
    }

    public static Result check(ServerLevel level, BlockPos start) {
        if (!open(level, start)) start = start.above();
        Set<BlockPos> seen = new HashSet<>();
        Set<BlockPos> softSeen = new HashSet<>();
        List<BlockPos> drafts = new ArrayList<>(), soft = new ArrayList<>(), wood = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        int light = 0;
        boolean overflow = false;
        BlockPos edge = null;
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            light = Math.max(light, level.getBrightness(LightLayer.BLOCK, p));
            boolean far = Math.abs(p.getX() - start.getX()) > MAX_RADIUS || Math.abs(p.getZ() - start.getZ()) > MAX_RADIUS
                    || Math.abs(p.getY() - start.getY()) > MAX_RADIUS;
            if (far || openSky(level, p)) {
                if (drafts.size() < 24) drafts.add(p.immutable());
                continue;   // don't follow it outside
            }
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n)) continue;
                if (open(level, n) || lamp(level.getBlockState(n))) {
                    if (seen.size() >= MAX_CELLS) { overflow = true; if (edge == null) edge = n.immutable(); continue; }
                    seen.add(n);
                    queue.add(n);
                } else if (d != Direction.DOWN && softSeen.add(n) && !furniture(level.getBlockState(n))) {   // the floor isn't a wall
                    BlockState ns = level.getBlockState(n);
                    if (soft(level, n, ns)) soft.add(n.immutable());
                    else if (wooden(ns)) wood.add(n.immutable());
                }
            }
        }
        boolean sealed = drafts.isEmpty() && !overflow;
        // Ran out of room without finding the sky: it opens into caves or a huge hall. Mark the edge it reached.
        if (overflow && drafts.isEmpty()) drafts.add(edge != null ? edge : start);
        return new Result(sealed, seen.size(), drafts, soft, wood, light, overflow);
    }

    /** Drifting dust at each opening and a few sparks on each soft wall, for about two seconds. */
    public static void showDrafts(ServerLevel level, Result r) {
        for (BlockPos p : r.drafts()) {
            level.sendParticles(ParticleTypes.WHITE_ASH, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.01);
            level.sendParticles(ParticleTypes.CLOUD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.0);
        }
        for (BlockPos p : r.softWalls().subList(0, Math.min(16, r.softWalls().size()))) {
            level.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8, 0.4, 0.4, 0.4, 0.0);
        }
        for (BlockPos p : r.woodWalls().subList(0, Math.min(16, r.woodWalls().size()))) {
            level.sendParticles(ParticleTypes.CRIT, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.05);
        }
    }
}

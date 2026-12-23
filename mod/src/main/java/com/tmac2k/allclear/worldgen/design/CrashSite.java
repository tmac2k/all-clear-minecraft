package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.LightStripBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * L1: the Pilgrim crash site (A1.4-A1.6, A1.8), first thing every player sees.
 *
 * <p>Local frame: the Pilgrim lies along x with its nose at +x; it slid in nose first, so the skid
 * trail runs back from the tail (-x). It came to rest up on splayed landing legs, the port-front leg
 * snapped, its port side (-z) torn open in a tall arch. A fallen hull plate makes a ramp from the breach
 * down to the mud, and a track of drag marks and wet footprints leads out across the meadow. The player
 * wakes inside the cabin, in the aisle between the empty crew seats, facing the breach and the way out.
 * An old ravine runs along the starboard side at z ~ +28.
 *
 * <p>The ship is drawn in its own frame (sx along the axis, sy up from the keel, sz across) as four rigid
 * cars joined by recessed couplings: a hammerhead nose car, the cabin car, the cargo car and the tail.
 * Each car sits at its own height (nose down, tail up) and the rear cars are kinked toward +z, so every
 * line is straight inside a car and only steps at a coupling.
 */
public class CrashSite implements Design {
    /** Ravine floor height (local y) along its deep part. */
    public static final int FLOOR = -14;
    /** Where the player wakes: feet on the cabin deck in the aisle between the crew seats (local). */
    public static final BlockPos WAKE = new BlockPos(1, CrashSite.BASE + 2 + dy(1, 0), 0);   // (qualified: BASE is declared further down)
    /** Which way they face on waking (local): toward the torn port flank, the way out. */
    public static final Direction WAKE_FACING = Direction.NORTH;
    /** The ravine's deep west end, where the old storyboard woke the player; the dropped light is still there. */
    static final BlockPos RAVINE_END = new BlockPos(-12, FLOOR, ravineZ(-12));
    static final int RAVINE_X0 = -24, RAVINE_X1 = 24;

    @Override
    public void build(Builder b) {
        clearing(b);
        scrape(b);
        skid(b);
        spoilBank(b);                                            // after the skid, which would clear it under the stern
        dragTrack(b);
        ravine(b);
        ship(b);
        chinFill(b);
        struts(b);
        bellyFill(b);                                            // after the legs, round their pistons
        ramp(b);
        debris(b);
        clearPlants(b);
        frameTrees(b);
        puddles(b);
    }

    // ---------------------------------------------------------------- helpers

    /** Smooth value noise in [0, 1) on a grid of {@code s} blocks. */
    static double smooth(Builder b, int x, int z, int s, int salt) {
        int x0 = Math.floorDiv(x, s), z0 = Math.floorDiv(z, s);
        double fx = (x - x0 * s) / (double) s, fz = (z - z0 * s) / (double) s;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = b.noise(x0, 0, z0, salt), c = b.noise(x0 + 1, 0, z0, salt);
        double d = b.noise(x0, 0, z0 + 1, salt), e = b.noise(x0 + 1, 0, z0 + 1, salt);
        return (a + (c - a) * fx) * (1 - fz) + (d + (e - d) * fx) * fz;
    }

    static BlockState s(Block block) {
        return block.defaultBlockState();
    }

    static BlockState light(int level) {
        return s(Blocks.LIGHT).setValue(LightBlock.LEVEL, level);
    }

    // ---------------------------------------------------------------- clearing

    /** The reveal camera (local): low on the meadow, looking down the drag track at the torn flank. */
    static final int CAM_X = 11, CAM_Z = -38;

    /** 0 at the middle of the clearing, 1 at its ragged edge. */
    static double clearingDist(Builder b, int x, int z) {
        double dx = (x + 4) / 56.0, dz = (z + 12) / 48.0;
        return Math.sqrt(dx * dx + dz * dz) + (smooth(b, x, z, 9, 1) - 0.5) * 0.3;
    }

    private void clearing(Builder b) {
        for (int x = -68; x <= 58; x++)
            for (int z = -54; z <= 46; z++) {
                if (!b.columnInChunk(x, z)) continue;
                double d = clearingDist(b, x, z);
                if (d > 1.4) continue;
                int g = b.ground(x, z);
                if (d > 1.15) continue;                      // the transition ring: trees stay (see strayCanopy)
                // Standing water in the clearing: shallow pools filled in, water above the ground cleared.
                for (int y = g; y <= g + 10; y++)
                    if (!b.get(x, y, z).getFluidState().isEmpty()) {
                        if (y <= 0) { b.set(x, y, z, s(Blocks.DIRT)); g = y + 1; }
                        else b.set(x, y, z, s(Blocks.AIR));
                    }
                // Level the meadow: flat near the wreck, easing back to the natural ground at the edge.
                double ease = Math.max(0, Math.min(1, (d - 0.45) / 0.7));
                ease = ease * ease * (3 - 2 * ease);
                int target = (int) Math.round(g * ease);
                for (int y = g - 1; y < target - 1; y++) b.set(x, y, z, s(Blocks.DIRT));
                g = target;
                b.clearAbove(x, g, z, 40);
                double moss = smooth(b, x, z, 5, 3);
                b.set(x, g - 1, z, moss < 0.3 ? s(Blocks.MOSS_BLOCK) : moss > 0.85 ? s(Blocks.COARSE_DIRT) : s(Blocks.GRASS_BLOCK));
                // Plants: the target's knee-high meadow grass, thinning toward the wreck, dense round the camera.
                boolean nearCam = Math.hypot(x - CAM_X, z - CAM_Z) < 7;
                double plants = nearCam && Math.hypot(x - CAM_X, z - CAM_Z) < 3 ? 0.3 : nearCam ? 0.7 : d < 0.45 ? 0.12 : 0.45;
                double tallP = nearCam && Math.hypot(x - CAM_X, z - CAM_Z) < 3 ? 0 : nearCam ? 0.07 : d > 0.5 ? 0.12 : 0;
                if (b.chance(x, 2, z, 6, tallP)) {
                    BlockState tall = b.pick(x, 2, z, 7, s(Blocks.TALL_GRASS), s(Blocks.TALL_GRASS), s(Blocks.LARGE_FERN), s(Blocks.OXEYE_DAISY));
                    b.set(x, g, z, tall);
                    if (tall.hasProperty(DoublePlantBlock.HALF)) b.set(x, g + 1, z, tall.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
                } else if (b.chance(x, 1, z, 4, plants))
                    b.set(x, g, z, b.pick(x, 1, z, 5, s(Blocks.SHORT_GRASS), s(Blocks.SHORT_GRASS), s(Blocks.SHORT_GRASS), s(Blocks.FERN)));
            }
        // One relaxation pass: no column stands more than one above a neighbour (no pillars or dirt walls).
        for (int x = -68; x <= 58; x++)
            for (int z = -54; z <= 46; z++) {
                if (!b.columnInChunk(x, z) || clearingDist(b, x, z) > 1.15) continue;
                int g = b.ground(x, z), low = g;
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int nx = x + dir.getStepX(), nz = z + dir.getStepZ();
                    if (b.columnInChunk(nx, nz)) low = Math.min(low, b.ground(nx, nz));
                }
                if (g > low + 1) {
                    BlockState top = b.get(x, g - 1, z);
                    b.clearAbove(x, g - 1, z, 3);
                    b.set(x, g - 2, z, top);
                }
            }
        strayCanopy(b);
    }

    /**
     * The set piece is drawn in the last decoration step, after the trees, one chunk at a time. A tree grown
     * in a neighbour drawn later spills its crown over this chunk's edge after this chunk was cleared, then
     * the neighbour's own clearing cuts its trunk: the crown is left hanging over the wreck. So each chunk
     * also tidies 12 blocks into its neighbours (as far as a crown reaches): no tree remains over the clearing,
     * and in the ring round it no leaves without a log near enough to hold them up.
     */
    private void strayCanopy(Builder b) {
        Builder w = b.widened(12);
        for (int x = -80; x <= 70; x++)
            for (int z = -66; z <= 58; z++) {
                if (!w.columnInChunk(x, z)) continue;
                double d = clearingDist(w, x, z);
                if (d > 1.15) continue;
                boolean frame = x == FRAME_X && z == FRAME_Z;
                for (int y = -24, top = w.ground(x, z) + 48; y < top; y++) {
                    BlockState here = w.get(x, y, z);
                    if (here.is(BlockTags.LOGS) && !frame || here.is(Blocks.BEE_NEST)
                            || wildLeaves(here))
                        w.set(x, y, z, s(Blocks.AIR));
                }
            }
        // Soil those trees carried up (modded crowns hold clods of dirt and grass): clumps of up to 4 blocks that
        // touch nothing else. Checked 5 short of the widened edge, so a clump's whole neighbourhood is in view.
        Builder near = b.widened(7);
        for (int x = -75; x <= 65; x++)
            for (int z = -61; z <= 53; z++) {
                if (!near.columnInChunk(x, z) || clearingDist(w, x, z) > 1.15) continue;
                for (int y = 2; y < 64; y++) {
                    if (!w.get(x, y, z).is(BlockTags.DIRT)) continue;
                    java.util.List<BlockPos> clump = clod(w, x, y, z);
                    if (clump == null) continue;
                    for (BlockPos p : clump) {
                        w.set(p.getX(), p.getY(), p.getZ(), s(Blocks.AIR));
                        for (int k = 1; k <= 2 && w.get(p.getX(), p.getY() + k, p.getZ()).canBeReplaced()
                                && w.get(p.getX(), p.getY() + k, p.getZ()).getFluidState().isEmpty(); k++)
                            w.set(p.getX(), p.getY() + k, p.getZ(), s(Blocks.AIR));   // the plant it carried
                    }
                }
            }
        // The ring, after the clearing is done, so a log cut down there no longer counts as holding leaves up.
        for (int x = -80; x <= 70; x++)
            for (int z = -66; z <= 58; z++) {
                if (!w.columnInChunk(x, z)) continue;
                double d = clearingDist(w, x, z);
                if (d <= 1.15 || d >= 1.3) continue;
                int g = w.ground(x, z);
                for (int y = g + 2; y < g + 30; y++) {
                    BlockState here = w.get(x, y, z);
                    if (wildLeaves(here) && !nearLog(w, x, y, z))
                        w.set(x, y, z, s(Blocks.AIR));
                }
            }
    }

    /**
     * The clump of soil, logs and wild leaves joined to (x, y, z), or null when it has more than 4 blocks or
     * touches anything else solid (the ground, the hull, water): only a clod hanging in the air comes back.
     */
    static java.util.List<BlockPos> clod(Builder w, int x, int y, int z) {
        java.util.List<BlockPos> seen = new java.util.ArrayList<>();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
        BlockPos start = new BlockPos(x, y, z);
        seen.add(start);
        todo.add(start);
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n)) continue;
                BlockState st = w.get(n.getX(), n.getY(), n.getZ());
                if (!st.getFluidState().isEmpty()) return null;
                if (st.isAir() || st.canBeReplaced()) continue;
                if (!(st.is(BlockTags.DIRT) || st.is(BlockTags.LOGS) || wildLeaves(st)) || seen.size() >= 4) return null;
                seen.add(n);
                todo.add(n);
            }
        }
        return seen;
    }

    /** Leaves grown by a tree (not the persistent ones the set piece places itself). */
    static boolean wildLeaves(BlockState st) {
        return st.is(BlockTags.LEAVES) && !(st.hasProperty(LeavesBlock.PERSISTENT) && st.getValue(LeavesBlock.PERSISTENT));
    }

    /** Whether a log is within 4 blocks to hold up leaves at (x, y, z) (as far as {@code b} can see). */
    static boolean nearLog(Builder b, int x, int y, int z) {
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++)
                for (int dy = -4; dy <= 2; dy++)
                    if (Math.abs(dx) + Math.abs(dz) + Math.abs(dy) <= 5 && b.get(x + dx, y + dy, z + dz).is(BlockTags.LOGS)) return true;
        return false;
    }

    /** Ground cover where the landing tore the turf up: churned mud and earth, in clusters. */
    static BlockState scorched(Builder b, int x, int z) {
        double n = smooth(b, x, z, 6, 11), k = b.noise(x, 0, z, 12);
        if (n < 0.26) return s(Blocks.MUD);
        if (n < 0.42) return s(Blocks.PACKED_MUD);
        if (n < 0.68) return k < 0.8 ? s(Blocks.COARSE_DIRT) : s(Blocks.ROOTED_DIRT);
        if (n < 0.78) return s(Blocks.GRAVEL);
        return s(Blocks.GRASS_BLOCK);
    }

    /** Burns one meadow column whose ground surface is at {@code g - 1}: the turf to char and baked earth, its plants gone. */
    static void burn(Builder b, int x, int g, int z) {
        if (!b.get(x, g - 1, z).is(BlockTags.DIRT)) return;          // only turf and earth: not stone, water or a puddle's rim
        double n = b.noise(x, 4, z, 32);
        b.set(x, g - 1, z, n < 0.3 ? s(Blocks.COARSE_DIRT) : n < 0.45 ? s(Blocks.TUFF) : n < 0.6 ? s(Blocks.DEEPSLATE) : n < 0.72 ? s(Blocks.COBBLED_DEEPSLATE)
                : n < 0.85 ? s(Blocks.PACKED_MUD) : n < 0.93 ? s(Blocks.MUD) : s(Blocks.BLACKSTONE));
        for (int y = g; y <= g + 1; y++) {
            BlockState plant = b.get(x, y, z);
            if (!plant.isAir() && plant.canBeReplaced()) b.set(x, y, z, s(Blocks.AIR));
        }
    }

    // ---------------------------------------------------------------- scrape, berm and skid

    /** < 1 inside the shallow scrape the hull sits over. */
    static double scrapeE(Builder b, int x, int z) {
        double dx = (x + 1) / 36.0, dz = (z + 1) / 14.0;
        return dx * dx + dz * dz + (smooth(b, x, z, 6, 13) - 0.5) * 0.3;
    }

    /** The plough berm: a smooth crescent ridge round the nose, concave toward the ship. */
    static final int BERM_X = 41, BERM_Z = -1, BERM_R = 9;

    /**
     * The ground under and around the hull levelled to local y 0 (the first free block), so the legs
     * stand on one plane and the hull hovers over a dark gap; then the plough berm ahead of the nose.
     */
    private void scrape(Builder b) {
        for (int x = -40; x <= 56; x++)
            for (int z = -22; z <= 20; z++) {
                if (!b.columnInChunk(x, z)) continue;
                double e = scrapeE(b, x, z);
                int g = b.ground(x, z);
                if (e < 1.3) {
                    double t = Math.max(0, Math.min(1, (e - 1.0) / 0.3));   // 0 inside, easing out to the edge
                    int target = (int) Math.round(g * t);
                    if (g > target) b.clearAbove(x, target, z, g - target + 30);
                    for (int y = g - 1; y < target - 1; y++) b.set(x, y, z, s(Blocks.DIRT));
                    if (e < 1.05) b.set(x, target - 1, z, scorched(b, x, z));
                    g = target;
                } else if (e < 2.1 && b.chance(x, 9, z, 31, 1.0 - (e - 1.3) / 0.8 * 0.85)) {
                    burn(b, x, g, z);   // the burn ring: the landing's heat scorched the meadow well past the scrape, thinning out
                }
                // The berm: the nose ploughed a crescent of earth ahead of it, higher on the port horn.
                double r = Math.hypot(x - BERM_X, z - BERM_Z), off = r - BERM_R;
                boolean front = x >= 34 || z < -5 && x >= 26;
                if (front && Math.abs(off) < 3.5) {
                    int h = (int) Math.round(3.2 * (1 - (off / 3.5) * (off / 3.5)) + (z < -3 ? 1 : z > 3 ? -1 : 0) + (smooth(b, x, z, 5, 16) - 0.5) * 0.8);
                    for (int y = g; y < g + h; y++) b.set(x, y, z, s(Blocks.DIRT));
                    if (h > 0) {
                        boolean inner = off < 0;
                        BlockState top = inner ? b.pick(x, 0, z, 17, s(Blocks.COARSE_DIRT), s(Blocks.ROOTED_DIRT), s(Blocks.MUD), s(Blocks.COARSE_DIRT))
                                : smooth(b, x, z, 3, 18) < 0.2 ? s(Blocks.MOSS_BLOCK) : s(Blocks.GRASS_BLOCK);
                        b.set(x, g + h - 1, z, top);
                        if (inner && off > -2.2 && b.chance(x, 2, z, 19, 0.06)) b.set(x, g + h - 1, z, s(ModBlocks.TORN_HULL_PLATE.get()));
                        if (inner && x < 40 && off > -1.6 && b.chance(x, 3, z, 20, 0.03)) b.set(x, g + h - 1, z, s(Blocks.MAGMA_BLOCK));
                        if (!inner && b.chance(x, 4, z, 21, 0.05)) b.set(x, g + h, z, s(Blocks.MOSS_BLOCK));   // torn sod flipped up
                    }
                } else if (front && off >= -5.5 && off < -3.5 && x <= 50) {
                    // The plough trench between the ridge and the nose.
                    b.clearAbove(x, g - 1, z, 3);
                    b.set(x, g - 2, z, s(Blocks.MUD));
                }
            }
    }

    /**
     * Earth the hull shoved up along its starboard side as it slid: a bank packed up to the belly that steps
     * down outward. From the port side the dark gap under the hull then ends in shadowed earth instead of
     * the sunlit horizon, and the ship reads as sitting in the ground, not standing on stilts.
     */
    private void spoilBank(Builder b) {
        for (int sx = LEN0 - 1; sx <= 17; sx++)
            for (int lz = 5; lz <= 14; lz++) {
                int sz = lz + zoff(sx);
                if (!b.columnInChunk(sx, sz)) continue;
                // Packed up to the hull's own underside at its edge, then one continuous 1:1 slope out to the meadow.
                int lc = Math.min(lz, 7), edge = Math.min(lc, hwAt(sx, 2));
                int s0 = 0;
                while (s0 < 6 && !inside(sx, s0, edge + zoff(sx))) s0++;
                int top = y(sx, s0, sz) - 1 - Math.max(0, lc - edge);
                if (seam(sx)) top = Math.min(top, y(sx, 1, sz) - 2);   // the couplings keep a dark slot
                if (lz > 7) top -= (int) Math.round((lz - 7) * 0.75 + (smooth(b, sx, lz, 4, 98) - 0.5) * 1.5);   // irregular treads, not terraces
                int g = b.ground(sx, sz);
                for (int y = g; y <= top; y++) {
                    BlockState st = s(Blocks.DIRT);
                    if (y == top) st = b.chance(sx, y, sz, 99, 0.05) ? s(ModBlocks.TORN_HULL_PLATE.get())
                            : lz >= 7 ? (smooth(b, sx, sz, 3, 97) < 0.6 ? s(Blocks.MOSS_BLOCK) : s(Blocks.GRASS_BLOCK))
                            : b.pick(sx, y, sz, 93, s(Blocks.COARSE_DIRT), s(Blocks.MUD), s(Blocks.ROOTED_DIRT), s(Blocks.DIRT));
                    b.set(sx, y, sz, st);
                }
            }
        // The stern berm: earth the hull shoved off its starboard quarter, along the skid's outer ridge. It
        // closes the last line of sight from the port meadow under the tail to the sky.
        for (int x = -30; x >= -42; x--)
            for (int z = 8; z <= 15; z++) {
                if (!b.columnInChunk(x, z)) continue;
                double cz = 0.8 * Math.sin(x * 0.09) + 2.5;
                if (z < cz + 5) continue;                               // keep the ruts and the inner ridge
                int top = 4 - (-30 - x) / 5 - Math.max(0, z - 11) + (int) Math.round((smooth(b, x, z, 4, 106) - 0.5) * 2);
                int g = b.ground(x, z);
                for (int y = g; y <= top; y++)
                    b.set(x, y, z, y < top ? s(Blocks.DIRT) : smooth(b, x, z, 3, 97) < 0.6 ? s(Blocks.MOSS_BLOCK) : s(Blocks.GRASS_BLOCK));
            }
    }

    private void skid(Builder b) {
        // The trail back from the tail: two tread ruts dug into mud with ridges thrown up outside them,
        // churned earth between, puddles in the ruts near the wreck, narrowing with distance.
        for (int x = -66; x <= -27; x++) {
            double t = (-27 - x) / 39.0;                       // 0 at the tail, 1 at the far end
            double cz = 0.8 * Math.sin(x * 0.09) + 2.5;
            double hw = 6 - 2.5 * t;
            for (int z = (int) Math.floor(cz - hw - 2); z <= (int) Math.ceil(cz + hw + 2); z++) {
                if (!b.columnInChunk(x, z)) continue;
                double w = Math.abs(z - cz) + (b.noise(x, 0, z, 18) - 0.5) * 0.8;
                if (w > hw + 1) continue;
                int g = x > -36 ? 0 : b.ground(x, z);
                double rutD = Math.abs(Math.abs(z - cz) - 3);
                boolean rut = rutD < 0.75, rutEdge = !rut && rutD < 1.5, ridge = Math.abs(z - cz) > 4.2 && w <= hw + 1;
                b.clearAbove(x, g, z, 30);
                if (rut) {
                    b.set(x, g - 1, z, s(Blocks.AIR));
                    boolean wet = t < 0.6 && Math.floorMod(x, 4) == 0;
                    b.set(x, g - 2, z, s(Blocks.MUD));
                    if (wet) b.set(x, g - 1, z, s(Blocks.WATER));
                } else if (rutEdge) {
                    b.set(x, g - 1, z, s(Blocks.PACKED_MUD));
                } else if (ridge && w > hw - 0.5 && t < 0.8) {
                    b.set(x, g - 1, z, s(Blocks.COARSE_DIRT));
                    if (b.chance(x, 3, z, 18, 0.6)) b.set(x, g, z, b.pick(x, 3, z, 19, s(Blocks.COARSE_DIRT), s(Blocks.ROOTED_DIRT)));
                } else if (w <= hw) {
                    b.set(x, g - 1, z, b.pick(x, 2, z, 20, s(Blocks.COARSE_DIRT), s(Blocks.ROOTED_DIRT), s(Blocks.MUD), s(Blocks.COARSE_DIRT)));
                    if (b.chance(x, 4, z, 19, 0.02)) b.set(x, g - 1, z, s(ModBlocks.TORN_HULL_PLATE.get()));
                }
            }
        }
    }

    /** The drag track's centerline (local x) at z: from the ramp foot it bows out and sweeps off the frame's lower right. */
    static double trackX(int z) {
        double t = -17 - z;
        return 3.5 + 0.30 * t - 0.012 * t * t;
    }

    static boolean onTrack(int x, int z, double half) {
        return z <= -14 && z >= -48 && Math.abs(x - trackX(z)) < half;
    }

    /**
     * Someone walked out of here, dragging something: two scored grooves from the ramp foot out across the
     * meadow and a line of wet footprints, in soft brown churned earth. Mud only in the grooves and under
     * the prints (under the shader at dusk a field of mud reads as asphalt). The bed sits flush at meadow
     * level; near the camera the grooves are flush strips rather than holes; the edge is ragged grass.
     */
    private void dragTrack(Builder b) {
        for (int z = -17; z >= -48; z--) {
            double cx = trackX(z);
            boolean near = z <= -30;
            for (int x = (int) Math.floor(cx - 5); x <= (int) Math.ceil(cx + 5); x++) {
                if (!b.columnInChunk(x, z)) continue;
                double d = x - cx, ad = Math.abs(d);
                int g = b.ground(x, z);
                if (ad >= 3.2) {
                    // Ragged edge: some churned earth, the rest stays meadow.
                    if (ad < 4.0 && b.chance(x, 5, z, 21, 0.25)) b.set(x, g - 1, z, s(Blocks.COARSE_DIRT));
                    continue;
                }
                // Flush bed at y 0: fill where the ground is low, cut where the eased hillside is high.
                for (int y = g - 1; y < -1; y++) b.set(x, y, z, s(Blocks.DIRT));
                b.clearAbove(x, 0, z, Math.max(4, g + 3));
                double n = smooth(b, x, z, 3, 90);
                BlockState field = n < 0.45 ? s(Blocks.PACKED_MUD) : n < 0.75 ? s(Blocks.COARSE_DIRT) : n < 0.9 ? s(Blocks.ROOTED_DIRT) : s(Blocks.MUD);
                boolean print = ad >= 2.2 && ad < 3.0 && Math.floorMod(z, 2) == 0 && (d < 0) == (Math.floorMod(z, 4) == 0) && b.chance(x, 6, z, 22, 0.8);
                if (Math.abs(ad - 1.6) < 0.5 && !print) {        // two continuous drag grooves
                    if (near) b.set(x, -1, z, s(Blocks.MUD));
                    else { b.set(x, -1, z, s(Blocks.AIR)); b.set(x, -2, z, s(Blocks.MUD)); }
                } else if (print) {
                    b.set(x, -2, z, s(Blocks.MUD));
                    b.set(x, -1, z, s(Blocks.WATER));
                } else {
                    b.set(x, -1, z, field);
                }
            }
        }
    }

    // ---------------------------------------------------------------- ravine

    /** The ravine's centerline (local z) at x: along the starboard side. Fixed, so the old wake point is a constant. */
    public static int ravineZ(int x) {
        return 28 + (int) Math.round(1.5 * Math.sin(x * 0.17));
    }

    /**
     * Floor height along the ravine: flat and deep from the west wall to x = 2, then a walkable slope
     * east (rising 4 blocks in every 5, so there's a flat step to rest on) up to the meadow.
     */
    static int floorAt(int x) {
        if (x < -17) return FLOOR + (-17 - x) * 2;
        if (x <= 2) return FLOOR;
        int run = x - 2;
        return FLOOR + run - run / 5;
    }

    /** Half-width of the ravine at height {@code y} in column (x, z), given that column's ground. */
    static double ravineHalfWidth(Builder b, int x, int y, int floor, int g, int side) {
        double t = (y - floor) / (double) Math.max(1, g - floor);
        double hw = 2.2 + 3.6 * Math.pow(Math.max(0, t), 1.3);
        hw += (b.noise(x, y / 3, 0, 7) - 0.5) * 1.5;            // ledges and recesses every few blocks
        hw += (smooth(b, x, y, 6, 8) - 0.5) * 1.2;
        // Asymmetric walls: one side leans back while the other stands steep, swapping along the way.
        if (side != 0) hw *= 1 + 0.28 * side * Math.sin(x * 0.19 + 1.3);
        return y <= floor + 3 ? Math.max(hw, 2.0) : hw;     // the walking route stays 5 wide with head room
    }

    private void ravine(Builder b) {
        for (int x = RAVINE_X0; x <= RAVINE_X1; x++) {
            int cz = ravineZ(x), floor = floorAt(x);
            for (int z = cz - 9; z <= cz + 9; z++) {
                if (!b.columnInChunk(x, z)) continue;
                int g = b.ground(x, z);
                if (floor >= g) continue;
                int dz = Math.abs(z - cz), side = Integer.signum(z - cz);
                for (int y = floor; y <= g + 2; y++) {
                    double hw = ravineHalfWidth(b, x, y, floor, g, side);
                    if (dz <= hw) b.set(x, y, z, s(Blocks.AIR));
                    else if (dz <= hw + 1.5) {
                        // The wall: no aquifer leaks, and layered rock instead of one flat stone face.
                        BlockState here = b.get(x, y, z);
                        if (!here.getFluidState().isEmpty() || here.isAir() && y < g
                                || here.is(net.neoforged.neoforge.common.Tags.Blocks.ORES)) b.set(x, y, z, s(Blocks.STONE));
                        else if (here.is(BlockTags.BASE_STONE_OVERWORLD) || here.is(BlockTags.DIRT)) {
                            BlockState wall = y >= g - 2 ? b.pick(x, y, z, 21, s(Blocks.ROOTED_DIRT), s(Blocks.COARSE_DIRT), s(Blocks.DIRT))
                                    : y <= floor + 2 && b.chance(x, y, z, 22, 0.4) ? s(Blocks.MOSSY_COBBLESTONE)
                                    : smooth(b, x * 2 + z, y, 3, 23) < 0.3 ? s(Blocks.ANDESITE)
                                    : smooth(b, x * 2 + z, y, 3, 24) < 0.2 ? s(Blocks.TUFF) : null;
                            if (wall != null) b.set(x, y, z, wall);
                        }
                    }
                }
                if (dz <= 2) {
                    b.set(x, floor - 1, z, b.pick(x, 2, z, 25, s(Blocks.GRAVEL), s(Blocks.COARSE_DIRT), s(Blocks.MOSS_BLOCK), s(Blocks.STONE)));
                    if (b.chance(x, 3, z, 9, 0.18)) b.set(x, floor, z, b.pick(x, 3, z, 10, s(Blocks.SHORT_GRASS), s(Blocks.FERN), s(Blocks.MOSS_CARPET)));
                    if (dz == 2 && side == (Math.sin(x * 0.31) > 0 ? 1 : -1) && x % 7 != 0) b.set(x, floor, z, b.pick(x, 4, z, 26, s(Blocks.STONE), s(Blocks.ANDESITE), s(Blocks.MOSSY_COBBLESTONE)));
                }
            }
        }
        // Sparse vines and hanging roots on the walls.
        for (int x = RAVINE_X0; x <= RAVINE_X1; x++) {
            int cz = ravineZ(x), floor = floorAt(x);
            for (int z = cz - 8; z <= cz + 8; z++) {
                if (!b.columnInChunk(x, z)) continue;
                for (int y = floor + 3; y <= 2; y++) {
                    if (!b.get(x, y, z).isAir()) continue;
                    if (b.get(x, y + 1, z).is(Blocks.ROOTED_DIRT)) { b.set(x, y, z, s(Blocks.HANGING_ROOTS)); continue; }
                    if (!b.chance(x, y, z, 11, 0.12)) continue;
                    if (b.get(x, y, z + 1).isSolidRender(b.level(), BlockPos.ZERO))
                        b.set(x, y, z, s(Blocks.VINE).setValue(VineBlock.SOUTH, true));
                    else if (b.get(x, y, z - 1).isSolidRender(b.level(), BlockPos.ZERO))
                        b.set(x, y, z, s(Blocks.VINE).setValue(VineBlock.NORTH, true));
                }
            }
        }
        // The ravine's deep end: a hull plate that came down in the crash and a dropped emergency light.
        int wx = RAVINE_END.getX(), wz = RAVINE_END.getZ();
        b.set(wx + 2, FLOOR, wz + 1, s(ModBlocks.LIGHT_STRIPS.get("orange").get()).setValue(LightStripBlock.FACING, Direction.UP));
        b.set(wx - 1, FLOOR, wz - 1, s(ModBlocks.TORN_HULL_PLATE_ORANGE.get()));
        b.set(wx + 3, FLOOR, wz - 2, s(ModBlocks.TORN_HULL_PLATE.get()));
        b.set(wx + 4, FLOOR, wz - 2, s(Blocks.GRAVEL));
    }

    // ---------------------------------------------------------------- the Pilgrim: shape

    /** Keel height (local y) of the cabin car. */
    public static final int BASE = 4;
    static final int LEN0 = -28, LEN1 = 35;

    /** Couplings between the four cars: nose (12..31) | cabin (-6..10) | cargo (-18..-8) | tail (-28..-20). */
    static boolean seam(int sx) {
        return sx == 11 || sx == -7 || sx == -19;
    }

    /** The rear cars are kinked toward +z: a broken back. */
    static int zoff(int sx) {
        return sx <= -20 ? 3 : sx <= -8 ? 1 : 0;
    }

    /** The nose undercut in half blocks: from the belly at sx 23 it climbs two halves every three blocks to sy 4 at the tip. */
    static int chin2(int sx) {
        return Math.max(0, (sx - 23) * 2 / 3);
    }

    /**
     * The flight-deck canopy, a glazed blister 5 wide on the flat of the nose roof, two rows proud of it so it
     * breaks the top line from the meadow: a dark window band (sy 13, sx 25-30) under a chamfered lid (sy 14,
     * sx 26-29), its rear stepping down to the deck, its front a short light wall (sy 12) where the rake begins.
     * Half-width, or -1 where it isn't.
     */
    static int canopyHw(int sx, int sy) {
        if (sy == 14 && sx >= 26 && sx <= 29 || sy == 13 && sx >= 25 && sx <= 30 || sy == 12 && sx == 30) return 2;
        return -1;
    }

    static boolean canopyCell(int sx, int sy) {
        return canopyHw(sx, sy) >= 0 && sy > roofTop(sx);
    }

    /** Where the pilot stands in the canopy, at the console under the windscreen (local, before rotation). */
    public static final BlockPos COCKPIT = new BlockPos(28, CrashSite.BASE + 12 + dy(28, 0), 0);

    /** The flight console and the crash seat of the port navigator's station, in the cockpit (local, before rotation): the first day's arrows. */
    public static final BlockPos LOG_CONSOLE = new BlockPos(23, CrashSite.BASE + 5 + dy(23, 3), 3);
    public static final BlockPos COCKPIT_SEAT = new BlockPos(21, CrashSite.BASE + 5 + dy(21, 4), 4);

    /**
     * Roof row of a hull column. The nose stands tallest, flat to sx 29, rakes down one in two, then at 45 degrees
     * down to the glowing slit at the tip (sy 6): the slit is the nose's furthest-forward edge, light plating
     * raking up and back above it.
     */
    static int roofTop(int sx) {
        if (seam(sx)) return sx == -19 ? 9 : 10;
        if (sx >= 12) return Math.min(12 - Math.max(0, sx - 28) / 2, LEN1 + 6 - sx);
        return sx <= -20 ? 10 : 11;                              // each car aft sits a step lower
    }

    /**
     * How far forward the nose reaches in row sy, below the slit: each dark row a block further back, so under
     * the point the face is a stack of bands stepping back into shadow, like the painting's.
     */
    static int frontReach(int sy) {
        return sy >= 6 ? LEN1 : LEN1 - 6 + sy;
    }

    /** Keel row of a hull column: on the nose a long shallow undercut climbs from the belly to the slit under the leading edge. */
    static int chin(int sx) {
        if (seam(sx)) return 1;
        return sx >= 12 ? chin2(sx) / 2 : 0;
    }

    /** Body rows from the keel: a tucked belly under a hard bottom lip at sy 2, then a flat flank. */
    static final int[] BOTTOM = {4, 5};
    /** Rows from the roof: the shoulder bevel. */
    static final int[] SHOULDER = {5, 6};

    /** Half-width of the hull at (sx, sy), or -1 outside it. */
    static int hwAt(int sx, int sy) {
        if (sx < LEN0 || sx > LEN1) return -1;
        int top = roofTop(sx), c = chin(sx);
        if (sy > top) return canopyHw(sx, sy);
        if (sy < c || sy > top) return -1;
        if (sx >= 12 && sx > frontReach(sy)) return -1;
        if (seam(sx)) return 5;
        int fromTop = top - sy;
        boolean noseCar = sx >= 28;                              // the tapering tip: a square shoulder (the rake bevels it)
        int hw = Math.min(sy < 2 ? BOTTOM[sy] : 7, fromTop < 2 && !noseCar ? SHOULDER[fromTop] : 7);
        // In plan the nose tapers one in two over its last eight blocks to a 7-wide brow: long angled cheeks, a
        // blunt point, not a square front.
        if (sx >= 28) hw = Math.min(hw, 7 - (sx - 27) / 2);
        if (sx <= -8) hw--;                                      // the cargo car and tail are narrower
        return hw;
    }

    /** Inside the hull (ship frame), before damage. */
    static boolean inside(int sx, int sy, int sz) {
        int hw = hwAt(sx, sy);
        return hw >= 0 && Math.abs(sz - zoff(sx)) <= hw;
    }

    /**
     * True if a world position is inside the Pilgrim's hull (its walls, decks, loft and cockpit), given the
     * crash site piece's origin and rotation. The roof outside is not inside.
     */
    public static boolean inHull(BlockPos origin, net.minecraft.world.level.block.Rotation rot, BlockPos at) {
        var back = net.minecraft.world.level.block.Rotation.values()[(4 - rot.ordinal()) % 4];
        BlockPos local = at.subtract(origin).rotate(back);
        int sx = local.getX(), sz = local.getZ();
        if (sx < LEN0 - 1 || sx > LEN1 + 1) return false;
        int sy = local.getY() - BASE - dy(sx, sz);
        return inside(sx, sy, sz);
    }

    static boolean shell(int sx, int sy, int sz) {
        if (!inside(sx, sy, sz)) return false;
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++)
                    if (!inside(sx + dx, sy + dy, sz + dz)) return true;
        return false;
    }

    /** The resting pose: rigid cars, the nose car down a block, the rear cars up. */
    static int dy(int sx, int sz) {
        if (sx >= 12) return -1;
        if (sx >= -6) return 0;
        if (sx >= -19) return 1;
        return 2;
    }

    /** How far inside the port-side breach arch a hull cell is (> 0.5: torn away; above -0.35: the torn rim). */
    static double breach(Builder b, int sx, int sy, int sz) {
        int lz = sz - zoff(sx);
        if (lz > -3 || sx < -8 || sx > 7 || sy == 1 && lz > -5) return -9;
        double half = switch (sy) {
            case 1 -> 3.5; case 2, 3, 4, 5 -> 4.0; case 6 -> 3.4; case 7 -> 2.4; case 8 -> 1.2;
            default -> -9;
        };
        // The arch leans forward as it rises: a big surviving armour section aft, smaller fragments fore.
        double centre = -0.5 + (sy - 3) * 0.3;
        return half - Math.abs(sx - centre) + (b.noise(sx, sy, 0, 30) - 0.5) * 1.4;
    }

    /** Smoke sources: the main plume over the cabin, a secondary behind the flight-deck hump, a vent aft. */
    static final int[][] FIRES = {{-5, -4}, {-4, -4}, {-3, -4}, {-5, -3}, {-4, -3}, {-3, -3}, {-5, -2}, {-4, -2}, {-3, -2}};

    /** The roof holes the smoke pours out of. */
    static boolean roofHole(int sx, int sy, int sz) {
        if (sy < roofTop(sx) - 1) return false;
        int lz = sz - zoff(sx);
        for (int[] f : FIRES) if (f[0] == sx && f[1] == lz) return true;
        return false;
    }

    /**
     * The engines: two matched bells (centres lz = +-3, sy 4, low like exhausts) standing out of a dark thrust frame recessed across
     * the aft cap. Two dark holes on a white disc read as a skull; two bells on dark machinery read as engines,
     * and the frame's horizontal beam and sill keep any vertical "nose" out of the middle. The starboard bell is
     * crushed up from below; both are cold, so neither reads as a lit pupil.
     * Codes: 1 dark plate, 2 air, 3 throat back, 4 torn plate, 5 sooty exit lip, 8 the beam, 10 a bent lip.
     */
    static int engine(int sx, int sy, int sz) {
        if (sx < LEN0 - 3 || sx > LEN0 + 1) return 0;
        int lz = sz - zoff(sx);
        for (int c : new int[]{-3, 3}) {
            int dz = Math.abs(lz - c), dv = Math.abs(sy - 4);
            boolean core = dz == 0 && dv == 0, throat = dz <= 1 && dv <= 1, bell = dz <= 2 && dv <= 2 && !(dz == 2 && dv == 2);
            if (sx == LEN0 + 1) { if (core) return 3; continue; }                     // the throat's back plate, inside the recess
            if (sx >= LEN0 - 1) { if (throat) return core ? 2 : 1; continue; }        // the narrow throat
            if (!bell) continue;                                                      // the bell flares
            if (c > 0 && sx == LEN0 - 3) {                                            // starboard lip crushed up from below
                if (sy == 2) return lz == c + 1 ? 4 : 2;
                if (sy == 3 && lz == c + 2) return 4;
                if (sy == 3 && lz == c) return 10;
            }
            if (c > 0 && sx == LEN0 - 2 && sy == 2) return 2;
            if (dz == 2 || dv == 2) return sx == LEN0 - 3 ? 5 : 1;                    // exit lip, casing
            return 2;
        }
        // The thrust frame: a dark recess across the cap, a chamfered beam over it and a sill under it.
        if (Math.abs(lz) <= 5) {
            if (sx == LEN0 + 1 && sy >= 2 && sy <= 7) return 1;
            if (sx == LEN0) {
                if (sy == 7) return 8;
                if (sy == 2) return 1;
                if (sy >= 3 && sy <= 7) return 2;
            }
        }
        return 0;
    }

    void put(Builder b, int sx, int sy, int sz, BlockState state) {
        b.set(sx, y(sx, sy, sz), sz, state);
    }

    BlockState at(Builder b, int sx, int sy, int sz) {
        return b.get(sx, y(sx, sy, sz), sz);
    }

    static int y(int sx, int sy, int sz) {
        return BASE + sy + dy(sx, sz);
    }

    // ---------------------------------------------------------------- the Pilgrim: skin

    /** Window slit centres along the flanks (sy 6, under the band). */
    static final int[] WINDOWS = {8, -10, -15, -24};

    /** The hull, its interior and fittings. Package-visible: {@link PilgrimRefit#place} builds it again into an empty berth. */
    void ship(Builder b) {
        for (int sx = LEN0 - 3; sx <= LEN1 + 1; sx++)
            for (int sz = -10; sz <= 12; sz++) {
                if (!b.columnInChunk(sx, sz)) continue;
                int lz = sz - zoff(sx);
                for (int sy = 0; sy <= 14; sy++) {
                    int eng = engine(sx, sy, sz);
                    if (eng > 0) {
                        BlockState st = switch (eng) {
                            case 2 -> s(Blocks.AIR);
                            case 3 -> dark();
                            case 4 -> s(ModBlocks.TORN_HULL_PLATE.get());
                            case 5 -> scorch();
                            case 8 -> s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, Direction.EAST).setValue(StairBlock.HALF, Half.TOP);
                            case 10 -> s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, Direction.WEST);
                            default -> dark();
                        };
                        put(b, sx, sy, sz, st);
                        continue;
                    }
                    if (!inside(sx, sy, sz)) continue;
                    if (!shell(sx, sy, sz)) { interiorCell(b, sx, sy, sz); continue; }
                    double br = breach(b, sx, sy, sz);
                    if (br > 0.5 || roofHole(sx, sy, sz)) { put(b, sx, sy, sz, s(Blocks.AIR)); continue; }
                    put(b, sx, sy, sz, skin(b, sx, sy, sz, br));
                }
            }
        chamfers(b);
        noseSteps(b);
        // Couplings: hydraulic hoses across the recess.
        for (int sx : new int[]{11, -7, -19})
            for (int side : new int[]{-1, 1})
                for (int sy : new int[]{4, 8})
                    put(b, sx, sy, side * 6 + zoff(sx), s(Blocks.CHAIN).setValue(ChainBlock.AXIS, Direction.Axis.X));
        // Running lights: horizontal dashes under the band, on alternate cars.
        for (int[] run : new int[][]{{4, 5, 1}})
            for (int sx = run[0]; sx <= run[1]; sx++) {
                int side = run[2], sz = side * 8 + zoff(sx);
                put(b, sx, 9, sz, strip(side < 0 ? Direction.NORTH : Direction.SOUTH, true));
            }
        // A torn heat-shield plate that came off the stern lies half-buried in the berm.
        if (b.columnInChunk(-34, 9)) b.set(-34, b.ground(-34, 9) - 1, 9, s(ModBlocks.TORN_HULL_PLATE.get()));
        if (b.columnInChunk(-33, 10)) { int gy = b.ground(-33, 10) - 1; b.set(-33, gy, 10, s(ModBlocks.TORN_HULL_PLATE.get())); b.set(-33, gy + 1, 10, s(ModBlocks.HULL_PLATE_SCORCHED_SLAB.get())); }
        if (b.columnInChunk(-34, 10)) b.set(-34, b.ground(-34, 10) - 1, 10, s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, Direction.NORTH));
        if (b.columnInChunk(-32, 11)) b.set(-32, b.ground(-32, 11) - 1, 11, grime());
        roofKit(b);
        breachDressing(b);
        starboardDamage(b);
        noseDamage(b);
        smoke(b);
        interior(b);
    }

    /** The outer skin of one shell cell. */
    private BlockState skin(Builder b, int sx, int sy, int sz, double br) {
        int lz = sz - zoff(sx), hw = hwAt(sx, sy), side = lz < 0 ? -1 : 1;
        boolean front = !inside(sx + 1, sy, sz);
        boolean flank = Math.abs(lz) == hw;
        boolean under = !inside(sx, sy - 1, sz);
        BlockState white = s(ModBlocks.HULL_PLATE.get()), dark = dark();
        // Couplings: dark necks between the cars.
        if (seam(sx)) return dark;
        // The nose car: a light upper box over a dark tucked lower body, and a wedge prow (see nose()).
        if (sx >= 12) return nose(b, sx, sy, sz, lz, hw, side, front, flank, under);
        // The belly: near-black metal with a vent line down the keel.
        if (sy <= 1) {
            if (lz == 0 && sy == 0 && Math.floorMod(sx, 6) < 3) return s(Blocks.IRON_BARS);
            return b.chance(sx, sy, sz, 44, 0.25) ? s(Blocks.POLISHED_BASALT) : dark;
        }
        if (under) return dark;                                       // underside of the bottom lip
        // The torn rim and its graded scorch halo.
        double d = -br;
        if (br > -0.35) {
            if (sy >= 2 && sy <= 5 && b.chance(sx, sy, sz, 45, 0.05)) return s(Blocks.MAGMA_BLOCK);   // embers pool low on the jambs
            if (sy == 7 || sy == 8) return s(ModBlocks.TORN_HULL_PLATE_ORANGE.get());
            return b.chance(sx, sy, sz, 49, 0.55) ? scorch() : s(ModBlocks.TORN_HULL_PLATE.get());   // the wound is darker than the flank
        }
        if (d < 0.8 && flank) return scorch();
        if (d < 1.1 && flank && (sy < 7 || sy > 8)) return scorch();
        // The aft cap round the thrust frame: a sooty lip hugging the recess, grimy plate outside it.
        if (sx == LEN0 && !inside(sx - 1, sy, sz)) {
            if ((Math.abs(lz) == 6 && sy >= 1 && sy <= 8 || (sy == 1 || sy == 8) && Math.abs(lz) <= 6) && b.chance(sx, sy, sz, 119, 0.6)) return scorch();
            return smooth(b, lz, sy, 3, 105) < 0.55 ? grime() : white;
        }
        // Soot round the engines on the tail cone.
        if (sx <= -26 && flank && Math.abs(sy - 4) <= 3) return scorch();
        // The starboard window at -15 blew out: a soot tongue licks up through the band above it.
        boolean blown = side > 0 && flank && Math.abs(sx + 15) <= 1;
        if (blown && sy >= 7 && sy <= 9) return scorch();
        // One continuous orange stripe down both flanks of the three rear cars, straight over the breach.
        // Two full rows: at 35 to 50 blocks anything thinner reads as a pinstripe. Worn on both sides.
        if (flank && (sy == 7 || sy == 8) && sx <= 10) {
            if (d < 1.8) return s(ModBlocks.TORN_HULL_PLATE_ORANGE.get());
            if (side > 0 && sy == 8 && (sx == -3 || sx == -2 || sx == -23)) return grime();
            return sy == 8 && smooth(b, sx, side, 3, 95) < 0.18 ? s(ModBlocks.TORN_HULL_PLATE_ORANGE.get()) : s(ModBlocks.HULL_PLATE_ORANGE.get());
        }
        // The burnt transition round the wound: brown and orange heat-tint between the soot and the plate.
        if (d < 1.8 && flank) return b.pick(sx, sy, sz, 48, s(Blocks.BROWN_TERRACOTTA), s(Blocks.ORANGE_TERRACOTTA), scorch());
        if (d < 2.8 && flank) return grime();
        // Window slits under the band: all dark but one on the starboard cabin; grime runs down from them.
        if (flank && sx <= 10) {
            for (int c : WINDOWS) {
                int dd = Math.abs(sx - c);
                if (sy == 6 && dd <= 1) {
                    if (blown) return dd == 0 ? s(Blocks.IRON_BARS) : s(Blocks.AIR);
                    return side > 0 && c == 8 && dd == 0 ? s(Blocks.OCHRE_FROGLIGHT) : s(Blocks.BLACK_STAINED_GLASS);
                }
                if (sy == 6 && dd == 2) return s(Blocks.POLISHED_DEEPSLATE);
                if (sy < 6 && sy >= 6 - 2 - (int) (b.noise(sx, side, 0, 51) * 3) && dd <= 1 && b.noise(sx, side, 1, 52) < 0.6) return grime();
            }
            // Streaks down from the couplings.
            if ((seam(sx - 1) || seam(sx + 1)) && sy >= 3 && sy <= 7) return grime();
        }
        // The starboard side ploughed the bank: raking soot and grime streaks running aft, low on the flank.
        if (flank && side > 0 && sy >= 2 && sy <= 5) {
            double t = smooth(b, sx, sy * 7, 6, 94);
            if (t < 0.16 + 0.04 * (5 - sy)) return scorch();
            if (t < 0.30 + 0.04 * (5 - sy)) return grime();
        }
        if (flank && (sy <= 3 || side > 0 && sy <= 4)) return smooth(b, sx, sy * 3 + side, 3, 53) < (side > 0 ? 0.85 : 0.65) ? grime() : white;
        // Broad grime washes low on the flank, 3-5 blocks across.
        if (flank && sy >= 2 && sy <= 5 && smooth(b, sx, sy + 9 * side, 4, 91) < 0.18) return grime();
        return white;
    }

    /**
     * The nose car's skin. Side on: light plate over a dark lower band (sy 5 down) whose bottom edge climbs
     * with the undercut, so the side reads as one long wedge. A glowing strip (sy 6) runs down both flanks,
     * round the long tapering cheeks and across the face's lit band, under a projecting light brow (sy 8-9);
     * the bands below step back into shadow. On the deck a tall glazed canopy where the pilots sat. The
     * starboard cheek was crushed: dead glass.
     */
    private BlockState nose(Builder b, int sx, int sy, int sz, int lz, int hw, int side, boolean front, boolean flank, boolean under) {
        BlockState white = s(ModBlocks.HULL_PLATE.get()), glass = s(Blocks.BLACK_STAINED_GLASS), lit = s(Blocks.OCHRE_FROGLIGHT);
        // The canopy: a white lid chamfered all round over a dark window band that wraps it, light walls below.
        if (canopyCell(sx, sy)) {
            if (sy == 14) {
                Direction f = sx == 29 ? Direction.WEST : sx == 26 ? Direction.EAST : flank ? (side > 0 ? Direction.NORTH : Direction.SOUTH) : null;
                return f != null ? s(ModBlocks.HULL_PLATE_STAIRS.get()).setValue(StairBlock.FACING, f) : white;
            }
            if (sx == 25) return s(ModBlocks.HULL_PLATE_STAIRS.get()).setValue(StairBlock.FACING, Direction.EAST);   // the rear, stepping down to the deck
            if (sy == 13 && sx >= 27) return s(Blocks.TINTED_GLASS);                 // one dark window band, round the front and back down the sides
            return flank && smooth(b, sx, sy + side, 2, 122) < 0.4 ? grime() : white;
        }
        // The glowing strip: down both flanks, round the cheeks and across the point of the nose. Port lit with
        // even dark mullions, starboard dead glass forward of the crush; the face itself lit right across.
        if (sy == 6 && sx >= 20 && (front || flank)) {
            if (front && sx >= LEN1 - 1) return lit;
            if (side < 0) return sx == 25 || sx == 30 ? dark() : lit;
            return sx >= 27 ? glass : lit;
        }
        // The brow's underside and the lit band under it stay light; everything lower is dark plate stepping back.
        if (under && sy >= 7) return white;
        // The lower bands, the undercut and the belly: dark plate, soot dragged aft on the port side, two vents.
        if (sy <= 5 || under) {
            if (lz == 0 && sy == 0 && Math.floorMod(sx, 6) < 3) return s(Blocks.IRON_BARS);
            if (flank && sy == 3 && (sx == 15 || sx == 21)) return s(Blocks.IRON_BARS);
            if (flank && side < 0 && smooth(b, sx, sy * 5, 3, 112) < 0.22) return scorch();
            return dark();
        }
        // The face above the strip, the cheeks and the rake's risers: light plate.
        if (front) return smooth(b, sx * 2 + lz, sy, 2, 120) < 0.3 ? grime() : white;
        // The cockpit's side ledge (inside only).
        if (!flank && sy == 6) return dark();
        if (flank) {
            if (side < 0 && sy >= 7 && sy <= 9 && sx >= 15 && smooth(b, sx, sy * 7, 4, 102) < 0.3) return scorch();   // soot dragged aft
            if (sy >= 6 && sy <= 11 && Math.floorMod(sx, 4) == 0 && smooth(b, sx, side, 2, 107) < 0.6) return grime();   // panel seams
            if (sy == 10 && side < 0 && sx >= 14 && sx <= 21 && b.chance(sx, sy, sz, 108, 0.25)) return s(ModBlocks.TORN_HULL_PLATE.get());
            if (smooth(b, sx, sy + 9 * side, 5, 103) < 0.38) return grime();
            return white;
        }
        // The roof: clean plate, one grime patch, faint panel seams.
        if (smooth(b, sx, lz, 4, 111) < 0.15) return grime();
        if (Math.floorMod(sx, 4) == 0 && smooth(b, sx, lz, 2, 114) < 0.35) return grime();
        return white;
    }

    /** Dark hull plate: belly, couplings, struts, housings. */
    static BlockState dark() {
        return s(ModBlocks.HULL_PLATE_DARK.get());
    }

    /** Grime: low on the flanks and running down from features. */
    static BlockState grime() {
        return s(ModBlocks.HULL_PLATE_GRIMY.get());
    }

    /** Soot round wounds, holes and engines. */
    static BlockState scorch() {
        return s(ModBlocks.HULL_PLATE_SCORCHED.get());
    }

    /** Hull-plate stairs and slabs soften the roof steps, so the top reads as a bevelled armoured surface. */
    private void chamfers(Builder b) {
        for (int sx = LEN0; sx <= LEN1; sx++)
            for (int sz = -10; sz <= 12; sz++) {
                if (!b.columnInChunk(sx, sz)) continue;
                int lz = sz - zoff(sx), side = lz < 0 ? -1 : 1;
                for (int sy = 8; sy <= 13; sy++) {
                    if (sx >= 28) continue;                     // the nose tip and its rake do their own (noseSteps, nose())
                    if (!inside(sx, sy, sz) || inside(sx, sy + 1, sz) || roofHole(sx, sy, sz) || seam(sx)) continue;
                    if (at(b, sx, sy, sz).isAir() || !at(b, sx, sy + 1, sz).isAir()) continue;
                    BlockState st = null;
                    if (lz != 0 && inside(sx, sy + 1, sz - side))
                        st = s(ModBlocks.HULL_PLATE_STAIRS.get()).setValue(StairBlock.FACING, side > 0 ? Direction.NORTH : Direction.SOUTH);
                    else if (lz != 0 && inside(sx, sy + 1, sz - 2 * side))
                        st = s(ModBlocks.HULL_PLATE_SLAB.get());
                    else if (sx < 24 && !seam(sx - 1) && inside(sx - 1, sy + 1, sz))
                        st = s(ModBlocks.HULL_PLATE_STAIRS.get()).setValue(StairBlock.FACING, Direction.WEST);
                    if (st != null) put(b, sx, sy + 1, sz, st);
                }
            }
    }

    /** The same plate as a slab, for the nose's half steps, or null for anything that isn't plain plate. */
    static BlockState asSlab(BlockState st, SlabType type) {
        Block bl = st.getBlock(), slab = bl == ModBlocks.HULL_PLATE.get() ? ModBlocks.HULL_PLATE_SLAB.get()
                : bl == ModBlocks.HULL_PLATE_GRIMY.get() ? ModBlocks.HULL_PLATE_GRIMY_SLAB.get()
                : bl == ModBlocks.HULL_PLATE_SCORCHED.get() ? ModBlocks.HULL_PLATE_SCORCHED_SLAB.get()
                : bl == ModBlocks.HULL_PLATE_DARK.get() ? ModBlocks.HULL_PLATE_DARK_SLAB.get() : null;
        return slab == null ? null : s(slab).setValue(SlabBlock.TYPE, type);
    }

    /**
     * Smoothing on the nose: each one-block drop of the rake (and the leading edge itself) gets a plate stair, so
     * the deck reads as one 1:2 slope with no riser lips; the shallow undercut ends its half steps in top slabs.
     */
    private void noseSteps(Builder b) {
        for (int sx = 12; sx <= LEN1; sx++)
            for (int sz = -10; sz <= 12; sz++) {
                if (!b.columnInChunk(sx, sz)) continue;
                if (sx >= 28 && (sx == LEN1 || roofTop(sx + 1) < roofTop(sx))) {
                    int sy = roofTop(sx);
                    if (inside(sx, sy, sz) && !inside(sx, sy + 1, sz)) {
                        Block here = at(b, sx, sy, sz).getBlock();
                        if (here == ModBlocks.HULL_PLATE.get() || here == ModBlocks.HULL_PLATE_GRIMY.get())
                            put(b, sx, sy, sz, s(ModBlocks.HULL_PLATE_STAIRS.get()).setValue(StairBlock.FACING, Direction.WEST));
                    }
                }
                // The brow's underside bevelled too, so it ends in a sharp lip over the glowing band.
                if (sx == LEN1 && inside(sx, 8, sz) && !inside(sx, 7, sz)) {
                    Block here = at(b, sx, 8, sz).getBlock();
                    if (here == ModBlocks.HULL_PLATE.get() || here == ModBlocks.HULL_PLATE_GRIMY.get())
                        put(b, sx, 8, sz, s(ModBlocks.HULL_PLATE_STAIRS.get()).setValue(StairBlock.FACING, Direction.WEST).setValue(StairBlock.HALF, Half.TOP));
                }
                if (chin2(sx) % 2 == 1) {
                    int sy = chin(sx);
                    if (inside(sx, sy, sz) && !inside(sx, sy - 1, sz)) {
                        BlockState sl = asSlab(at(b, sx, sy, sz), SlabType.TOP);
                        if (sl != null) put(b, sx, sy, sz, sl);
                    }
                }
            }
    }

    /** Topside: the flight-deck hump with its sensor mast, a raised spine with vents, housings. */
    private void roofKit(Builder b) {
        // The nose roof stays clean plate. The equipment housing sits at the spine's forward end on the cabin
        // car, so the rail runs into it as one assembly: a low dark-rimmed box with its mast.
        for (int sx = 6; sx <= 9; sx++)
            for (int sz = -2; sz <= 2; sz++)
                put(b, sx, roofTop(sx) + 1, sz, Math.abs(sz) == 2 || sx == 6 || sx == 9 ? dark() : grime());
        put(b, 8, roofTop(8) + 2, 1, s(Blocks.IRON_BARS));
        put(b, 8, roofTop(8) + 3, 1, s(Blocks.IRON_BARS));
        put(b, 8, roofTop(8) + 4, 1, s(Blocks.LIGHTNING_ROD));
        put(b, 7, roofTop(7) + 2, -1, strip(Direction.UP, false));
        // The spine: a low dark rail down the cabin and cargo roofs, with vent boxes.
        for (int sx = -17; sx <= 5; sx++) {
            if (seam(sx) || sx >= -6 && sx <= -2) continue;   // broken where the smoke comes out
            int top = roofTop(sx) + 1, zo = zoff(sx);
            put(b, sx, top, zo, s(Blocks.POLISHED_DEEPSLATE_SLAB));
            for (int side : new int[]{-1, 1})
                put(b, sx, top, zo + side, Math.floorMod(sx, 2) == 0 ? s(Blocks.IRON_BARS) : s(Blocks.POLISHED_DEEPSLATE_SLAB));
        }
        for (int[] v : new int[][]{{4, 0}, {-12, 1}})
            for (int dx = 0; dx <= 1; dx++) put(b, v[0] + dx, roofTop(v[0]) + 1, v[1], s(Blocks.POLISHED_DEEPSLATE));
        // Housings: low dark boxes breaking the roofline.
        for (int[] h : new int[][]{{0, 3}, {-14, -3}})
            for (int dx = 0; dx <= 1; dx++)
                for (int dz = 0; dz <= 1; dz++) {
                    int sx = h[0] + dx, sz = h[1] + dz + zoff(h[0]);
                    put(b, sx, roofTop(sx) + 1, sz, dx == 0 && dz == 0 ? s(Blocks.POLISHED_DEEPSLATE) : dark());
                }
        // The stepped rear module on the tail car: tall nose, low middle, a stepped rear.
        for (int sy = 11; sy <= 12; sy++)
            for (int sx = -27 + (sy - 11); sx <= -21 - (sy - 11); sx++)
                for (int lz = -3 + (sy - 11); lz <= 3 - (sy - 11); lz++) {
                    boolean rim = sx == -27 + (sy - 11) || sx == -21 - (sy - 11) || Math.abs(lz) == 3 - (sy - 11);
                    put(b, sx, sy, lz + zoff(sx), rim ? dark() : s(ModBlocks.HULL_PLATE.get()));
                }
        for (int sx = -25; sx <= -23; sx++) put(b, sx, 13, zoff(sx), s(Blocks.IRON_BARS));
        put(b, -22, 13, -2 + zoff(-22), s(Blocks.LIGHTNING_ROD));
    }

    /** The torn flank: a bent rib stub, curled petals of plate, cables and wiring, and the warm light inside. */
    private void breachDressing(Builder b) {
        BlockState chain = s(Blocks.CHAIN), chainX = chain.setValue(ChainBlock.AXIS, Direction.Axis.X);
        // The broken frame rib: only a stub hangs from the lintel, bent outward.
        put(b, 0, 7, -7, s(Blocks.POLISHED_DEEPSLATE_WALL));
        put(b, 0, 6, -8, s(Blocks.IRON_BARS));
        // Petals: two curled plates peeled outward at the top corners of the arch.
        for (int sx = 4; sx <= 5; sx++)
            for (int sy = 5; sy <= 7; sy++) put(b, sx, sy, sy == 7 ? -9 : -8, sy == 7 ? s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, Direction.SOUTH) : sx == 4 ? scorch() : s(ModBlocks.TORN_HULL_PLATE.get()));
        for (int sx = -6; sx <= -5; sx++)
            for (int sy = 4; sy <= 6; sy++) put(b, sx, sy, sy == 6 ? -9 : -8, sy == 6 ? s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, Direction.SOUTH) : sx == -6 ? scorch() : s(ModBlocks.TORN_HULL_PLATE.get()));
        put(b, 4, 6, -8, scorch());
        put(b, -5, 5, -8, scorch());
        // Cables: chains hanging from the lintel and the loft edge, of varied length.
        int[][] cables = {{-3, -6, 3}, {-1, -6, 4}, {1, -7, 2}, {2, -6, 3}, {-2, -5, 2}, {0, -5, 3}, {3, -5, 3}};
        for (int[] c : cables) hang(b, c[0], c[1], c[2], chain);
        // Catenary loops: down two, across three, down two.
        for (int[] loop : new int[][]{{-3, 1, -6}, {-1, 3, -5}, {-4, -1, -4}}) {
            int x0 = loop[0], x1 = loop[1], sz = loop[2];
            for (int sx : new int[]{x0, x1})
                for (int sy = 6; sy >= 5; sy--) if (at(b, sx, sy, sz).isAir()) put(b, sx, sy, sz, chain);
            for (int sx = x0 + 1; sx < x1; sx++) if (at(b, sx, 4, sz).isAir()) put(b, sx, 4, sz, chainX);
        }
        // Hot wiring: dark red frayed bundles.
        for (int[] v : new int[][]{{-2, -7}, {2, -6}, {-3, -5}}) {
            int top = lowestCeiling(b, v[0], v[1]);
            if (top < 0) continue;
            for (int k = 1; k <= 3; k++) {
                if (!at(b, v[0], top - k, v[1]).isAir()) break;
                put(b, v[0], top - k, v[1], k == 3 ? s(Blocks.WEEPING_VINES) : s(Blocks.WEEPING_VINES_PLANT));
            }
        }
        // Copper conduits sticking out sideways from the rim.
        put(b, -5, 7, -8, s(Blocks.LIGHTNING_ROD).setValue(LightningRodBlock.FACING, Direction.NORTH));
        put(b, 4, 4, -8, s(Blocks.LIGHTNING_ROD).setValue(LightningRodBlock.FACING, Direction.NORTH));
        // Light: two glowing bars in the ceiling just inside, a jamb tube, warm panels on the far wall,
        // a warm-coloured back wall to bounce it, hidden fill light, lanterns up under the loft.
        // (The two bars over the waking eye line are strips, and the jamb light faces outward, so the wake
        // view is backlit by the exit rather than floodlit.)
        for (int sx = -3; sx <= 3; sx++) if (sx != 0) put(b, sx, 7, -4, sx == -2 || sx == -1 ? s(Blocks.OCHRE_FROGLIGHT) : strip(Direction.DOWN, true));
        put(b, -4, 3, -6, s(Blocks.OCHRE_FROGLIGHT));
        for (int sy = 4; sy <= 5; sy++) put(b, -4, sy, -7, strip(Direction.NORTH, false));
        for (int sx = -4; sx <= 4; sx++)
            for (int sy = 2; sy <= 6; sy++) put(b, sx, sy, 6, b.chance(sx, sy, 6, 76, 0.5) ? s(Blocks.ORANGE_TERRACOTTA) : s(Blocks.TERRACOTTA));
        for (int sx : new int[]{-2, 2})
            for (int sy : new int[]{4, 9}) put(b, sx, sy, 5, s(Blocks.OCHRE_FROGLIGHT));
        for (int[] l : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) put(b, l[0], 3, l[1], light(13));
        // On the reveal camera's sightline through the arch: a lit back wall, and light flooding the arch mouth.
        for (int sx = -6; sx <= -2; sx++)
            for (int sy = 2; sy <= 5; sy++) put(b, sx, sy, 6, b.chance(sx, sy, 6, 77, 0.5) ? s(Blocks.ORANGE_TERRACOTTA) : s(Blocks.TERRACOTTA));
        for (int[] l : new int[][]{{-5, 3}, {-3, 3}, {-4, 5}}) put(b, l[0], l[1], 4, light(15));   // a warm-lit wall, not a glazed window
        for (int sx = -3; sx <= 3; sx++) put(b, sx, 7, -3, strip(Direction.DOWN, true));            // the arch ceiling as one warm plane
        for (int sx = -2; sx <= 2; sx += 2) put(b, sx, 3, -6, light(15));
        for (int sx = -3; sx <= 3; sx += 2) put(b, sx, 2, -5, light(15));
        for (int sx : new int[]{-3, 3}) put(b, sx, 6, -1, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
        put(b, -1, 1, -4, s(Blocks.SHROOMLIGHT));
        put(b, 1, 1, -4, s(Blocks.SHROOMLIGHT));
    }


    /** Puts a block at (sx, sy, lz) in a car's own frame (lz before the kink). */
    void putL(Builder b, int sx, int sy, int lz, BlockState state) {
        put(b, sx, sy, lz + zoff(sx), state);
    }

    /**
     * The clean side still hit the ground: tears where the back broke at the couplings, a dent in the cargo
     * car, soot trailing aft across the roof from the fire, a torn roof panel.
     */
    private void starboardDamage(Builder b) {
        BlockState torn = s(ModBlocks.TORN_HULL_PLATE.get());
        for (int sx : new int[]{-7, -19}) {
            putL(b, sx, 4, 5, s(Blocks.AIR));
            putL(b, sx, 5, 5, s(Blocks.AIR));
            putL(b, sx, 3, 5, torn);
            putL(b, sx, 6, 5, torn);
        }
        for (int sy = 6; sy <= 8; sy++) putL(b, -8, sy, hwAt(-8, sy), torn);
        putL(b, -8, 8, hwAt(-8, 8) + 1, s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, Direction.NORTH));
        for (int sy = 5; sy <= 7; sy++) putL(b, -20, sy, hwAt(-20, sy), torn);
        // The dent: plate stove in, the lining behind it buckled.
        for (int sx = -14; sx <= -12; sx++)
            for (int sy = 3; sy <= 5; sy++) {
                putL(b, sx, sy, hwAt(sx, sy), s(Blocks.AIR));
                putL(b, sx, sy, hwAt(sx, sy) - 1, b.chance(sx, sy, 0, 85, 0.5) ? scorch() : torn);
            }
        // A soot stain tapering aft from the fire holes across the cargo car's roof.
        for (int sx = -7; sx >= -18; sx--) {
            int top = roofTop(sx), reach = 2 - (-7 - sx) / 6;
            for (int lz = -reach; lz <= reach; lz++)
                if (b.chance(sx, top, lz, 86, 0.5) && !at(b, sx, top, lz + zoff(sx)).isAir()) putL(b, sx, top, lz, scorch());
        }
        // A torn roof panel with its flap standing up.
        for (int sx = -14; sx <= -12; sx++)
            for (int lz = 1; lz <= 2; lz++) putL(b, sx, roofTop(sx), lz, s(Blocks.AIR));
        putL(b, -11, roofTop(-11) + 1, 2, s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, Direction.WEST));
    }

    /** The starboard cheek of the nose was crushed in: plate stove in round a hole, one flap peeled out. */
    private void noseDamage(Builder b) {
        // One deliberate scar on the starboard cheek: a plate punched in, torn plate round it, a bent flap above.
        BlockState torn = s(ModBlocks.TORN_HULL_PLATE.get());
        putL(b, 31, 7, hwAt(31, 7), s(Blocks.AIR));
        for (int[] t : new int[][]{{30, 7}, {32, 7}, {31, 6}, {31, 8}}) putL(b, t[0], t[1], hwAt(t[0], t[1]), torn);
        putL(b, 31, 8, hwAt(31, 8) + 1, s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, Direction.SOUTH));
    }

    /**
     * The ground at the prow. The nose stands up on its legs over open, scraped ground, so the undercut reads as
     * shadow; a few blocks ahead of it a low crescent of earth it ploughed up, higher toward starboard where it
     * dug in. Bare on its inner face, mossy on top and outside, so its 1:1 slopes show no orange risers.
     */
    private void chinFill(Builder b) {
        // Scraped ground under the prow: no grass, a little rubble, a chain hanging from the belly.
        for (int sx = 21; sx <= 37; sx++)
            for (int lz = -7; lz <= 8; lz++) {
                if (!b.columnInChunk(sx, lz)) continue;
                int g = floor(b, sx, lz);
                BlockState top = b.get(sx, g, lz);
                if (!top.is(Blocks.GRASS_BLOCK) && !top.is(Blocks.DIRT) && !top.is(Blocks.MOSS_BLOCK) && !top.is(Blocks.PODZOL)) continue;
                b.set(sx, g, lz, b.pick(sx, g, lz, 115, s(Blocks.COARSE_DIRT), s(Blocks.COARSE_DIRT), s(Blocks.COARSE_DIRT),
                        s(Blocks.ROOTED_DIRT), s(Blocks.ROOTED_DIRT), s(Blocks.MUD), s(Blocks.GRAVEL)));
                if (b.get(sx, g + 1, lz).canBeReplaced()) b.set(sx, g + 1, lz, s(Blocks.AIR));
            }
        if (b.columnInChunk(27, -2)) b.set(27, floor(b, 27, -2) + 1, -2, s(ModBlocks.TORN_HULL_PLATE.get()));
        if (b.columnInChunk(25, 3)) b.set(25, floor(b, 25, 3) + 1, 3, s(ModBlocks.HULL_PLATE_SCORCHED_SLAB.get()));
        if (b.columnInChunk(28, 1)) hang(b, 28, 1, 3, s(Blocks.CHAIN));
        // The ploughed lip.
        for (int sx = 37; sx <= 42; sx++)
            for (int lz = -5; lz <= 9; lz++) {
                if (!b.columnInChunk(sx, lz)) continue;
                double hd = 3 - Math.abs(sx - 39) * 0.8 - Math.max(0, Math.abs(lz - 2) - 3) * 0.6 + (smooth(b, sx, lz, 3, 87) - 0.5) * 1.2;
                int h = Math.max(0, Math.min(3, (int) Math.round(hd)));
                if (h == 0) continue;
                int g = floor(b, sx, lz) + 1;
                boolean inner = sx <= 38;
                for (int yy = g; yy < g + h; yy++) {
                    BlockState st = s(Blocks.DIRT);
                    if (yy == g + h - 1) st = inner
                            ? b.pick(sx, yy, lz, 116, s(Blocks.COARSE_DIRT), s(Blocks.COARSE_DIRT), s(Blocks.ROOTED_DIRT))
                            : smooth(b, sx, lz, 2, 104) < 0.6 ? s(Blocks.MOSS_BLOCK) : s(Blocks.GRASS_BLOCK);
                    else if (inner) st = b.pick(sx, yy, lz, 117, s(Blocks.COARSE_DIRT), s(Blocks.ROOTED_DIRT), s(Blocks.DIRT));
                    b.set(sx, yy, lz, st);
                }
                // A torn plate or two the nose shoved up, sticking out of the inner face.
                if (inner && h >= 2 && b.chance(sx, g, lz, 118, 0.12)) b.set(sx, g + h, lz, s(ModBlocks.TORN_HULL_PLATE.get()));
                else if (b.get(sx, g + h, lz).canBeReplaced()) b.set(sx, g + h, lz, s(Blocks.AIR));
            }
    }

    /**
     * Earth the slide shoved up under the belly, flush with the keel, under the wider flank, so the shadow line and the legs
     * still read. Playtest, Dec 5: the open space under the hull was the nearest ground to anyone in the cabin, so
     * every hunting Restless went there, right under its prey, clung to the underside and stayed the night.
     */
    private void bellyFill(Builder b) {
        for (int sx = LEN0; sx <= 22; sx++) {   // not under the nose's undercut: that shadow is the art
            int keel = chin(sx), hw = hwAt(sx, keel);
            if (hw < 0) continue;
            for (int lz = -hw; lz <= hw; lz++) {
                int sz = lz + zoff(sx);
                if (!b.columnInChunk(sx, sz)) continue;
                int top = y(sx, keel - 1, sz);
                for (int yy = floor(b, sx, sz) + 1; yy <= top; yy++) {
                    BlockState here = b.get(sx, yy, sz);
                    if (!here.isAir() && !here.canBeReplaced()) continue;   // a leg's piston, a chain: leave it
                    b.set(sx, yy, sz, yy == top ? s(Blocks.DEEPSLATE)
                            : b.pick(sx, yy, sz, 119, s(Blocks.COBBLED_DEEPSLATE), s(Blocks.DEEPSLATE), s(Blocks.TUFF)));   // dark, so it reads as the shadow under the hull; hard, so claws don't dig it out
                }
            }
        }
    }

    /** The top solid block of the natural ground in a column, scanning down from under the hull. */
    private static int floor(Builder b, int x, int z) {
        for (int yy = 2; yy > -8; yy--) {
            BlockState st = b.get(x, yy, z);
            if (!st.isAir() && !st.canBeReplaced()) return yy;
        }
        return -1;
    }

    /** Hangs a chain of up to {@code len} links under the ceiling above (sx, sz). */
    private void hang(Builder b, int sx, int sz, int len, BlockState chain) {
        int top = lowestCeiling(b, sx, sz);
        if (top < 0) return;
        for (int k = 1; k <= len; k++) {
            if (!at(b, sx, top - k, sz).isAir()) return;
            put(b, sx, top - k, sz, chain);
        }
    }

    /** The first solid cell going up from sy 3 in a column (ship frame), or -1. */
    private int lowestCeiling(Builder b, int sx, int sz) {
        for (int sy = 3; sy <= 13; sy++) if (!at(b, sx, sy, sz).isAir()) return sy;
        return -1;
    }

    /** One thick signal plume: a cluster of campfires on hay in the roof hole, a scorch ring; a wisp from the port engine. */
    private void smoke(Builder b) {
        for (int[] f : FIRES) {
            int sx = f[0], sz = f[1] + zoff(f[0]), top = roofTop(sx);
            put(b, sx, top - 2, sz, s(Blocks.HAY_BLOCK));
            put(b, sx, top - 1, sz, s(Blocks.CAMPFIRE).setValue(CampfireBlock.SIGNAL_FIRE, true));
        }
        for (int sx = -16; sx <= 24; sx++)
            for (int sz = -5; sz <= 5; sz++) {
                boolean near = false;
                for (int[] f : FIRES) near |= Math.abs(f[0] - sx) <= 2 && Math.abs(f[1] + zoff(f[0]) - sz) <= 2;
                if (!near) continue;
                if (roofHole(sx, roofTop(sx), sz) || seam(sx) || !inside(sx, roofTop(sx), sz) || !b.chance(sx, 0, sz, 57, 0.6)) continue;
                if (!at(b, sx, roofTop(sx), sz).isAir())
                    put(b, sx, roofTop(sx), sz, b.pick(sx, 0, sz, 58, scorch(), scorch(), s(Blocks.BLACKSTONE)));
            }
    }

    // ---------------------------------------------------------------- the Pilgrim: inside

    /** One interior cell: decks, bulkheads, the raised cockpit floor, the loft, the inner lining. */
    private void interiorCell(Builder b, int sx, int sy, int sz) {
        int lz = sz - zoff(sx);
        BlockState deck = s(Blocks.POLISHED_DEEPSLATE);
        if (sy == 1) { put(b, sx, sy, sz, lz == 0 && sx > -19 && !seam(sx) ? s(Blocks.IRON_BLOCK) : deck); return; }
        // The flight deck: a raised floor so the pilots look out through the nose slit, steps up to it.
        if (sx >= 11 && sy <= 4) {
            // Steps start past the bulkhead, so its doorway has a flat floor for the cockpit hatch.
            int stepTop = Math.min(4, sx - 10);
            if (sy < stepTop || sx >= 14) { put(b, sx, sy, sz, sy == 4 ? deck : s(Blocks.DEEPSLATE_TILES)); return; }
            if (sy == stepTop) { put(b, sx, sy, sz, s(Blocks.POLISHED_DEEPSLATE_STAIRS).setValue(StairBlock.FACING, Direction.EAST)); return; }
        }
        // Bulkheads at the couplings, each with a 3-wide, 3-high doorway (taller into the cockpit).
        if (seam(sx)) {
            int doorTop = sx == 11 ? 6 : 4;
            boolean door = Math.abs(lz) <= 1 && sy <= doorTop, jamb = Math.abs(lz) == 2 && sy <= doorTop + 1 || sy == doorTop + 1 && Math.abs(lz) <= 2;
            put(b, sx, sy, sz, door ? s(Blocks.AIR) : jamb ? s(Blocks.POLISHED_DEEPSLATE) : s(Blocks.LIGHT_GRAY_CONCRETE));
            return;
        }
        // The loft deck over the cabin and cargo bay, torn through at the breach.
        if (sy == 7 && sx >= -18 && sx <= 10) {
            boolean torn = lz <= -5 && Math.abs(sx + 0.5) < 4.5 + (b.noise(sx, 7, sz, 59) - 0.5) * 2;
            if (torn) { put(b, sx, sy, sz, s(Blocks.AIR)); return; }
            put(b, sx, sy, sz, lz <= -3 && Math.abs(sx) < 7 && b.chance(sx, 7, sz, 60, 0.4) ? s(Blocks.IRON_BARS) : deck);
            return;
        }
        // The pilots' mezzanine up in the canopy, reached by a stair up the middle from the flight deck.
        if (sy == 11 && sx >= 28 && sx <= 29 && Math.abs(lz) <= 1) { put(b, sx, sy, sz, deck); return; }
        // Inner lining along the walls, a step darker than the outer skin, with black seams (none in the canopy, so the glass shows).
        boolean lining = shell(sx, sy, sz + 1) || shell(sx, sy, sz - 1);
        if (lining && sy >= 2 && !(sx >= 25 && sx <= 30 && sy >= 11)) {
            if (breach(b, sx, sy, sz - 1) > 0.5 && lz < 0 || breach(b, sx, sy, sz) > 0.5) { put(b, sx, sy, sz, s(Blocks.AIR)); return; }
            BlockState wall = Math.floorMod(sx, 5) == 0 ? s(Blocks.BLACK_CONCRETE)
                    : b.pick(sx, sy, sz, 61, s(Blocks.LIGHT_GRAY_CONCRETE), s(Blocks.LIGHT_GRAY_CONCRETE), s(Blocks.POLISHED_ANDESITE));
            put(b, sx, sy, sz, wall);
            return;
        }
        put(b, sx, sy, sz, s(Blocks.AIR));
    }

    static BlockState seat(Direction facing) {
        return s(ModBlocks.CRASH_SEAT.get()).setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, facing);
    }

    static BlockState strip(Direction facing, boolean across) {
        return s(ModBlocks.LIGHT_STRIPS.get("orange").get()).setValue(LightStripBlock.FACING, facing).setValue(LightStripBlock.ACROSS, across);
    }

    private void interior(Builder b) {
        // 0. The cockpit vestibule: the bulkhead doorway plated down to one hull hatch, left open the way the
        //    crew ran. Shut it and the cockpit is a shelter on night one (team feedback, fun review r1 batch 2).
        for (int lz = -1; lz <= 1; lz++)
            for (int sy = 2; sy <= 6; sy++) {
                if (lz == 0 && sy <= 3) continue;
                put(b, 11, sy, lz, s(ModBlocks.HULL_PLATE.get()));
            }
        BlockState hatch = s(com.tmac2k.allclear.registry.StoryItems.HULL_HATCH.get())
                .setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.WEST)
                .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, true);
        put(b, 11, 2, 0, hatch.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
        put(b, 11, 3, 0, hatch.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        // 1. Abandoned crew positions: four mission seats, two a side, all empty; a suit liner dropped by
        //    one, a restraint hanging loose on another.
        for (int sx : new int[]{-1, 3}) {
            put(b, sx, 2, -3, seat(Direction.SOUTH));
            put(b, sx, 2, 3, seat(Direction.NORTH));
        }
        put(b, 0, 2, -2, s(Blocks.LIGHT_GRAY_CARPET));
        put(b, 3, 3, 3, s(Blocks.CHAIN));
        put(b, -1, 4, -3, s(Blocks.CHAIN));
        put(b, 2, 3, 4, s(ModBlocks.MONITOR.get()).setValue(com.tmac2k.allclear.block.MonitorBlock.FACING, Direction.NORTH)
                .setValue(com.tmac2k.allclear.block.MonitorBlock.DAY, 7));
        // Ceiling lights under the loft: most dead, a few still on.
        for (int sx = -17; sx <= 9; sx += 3)
            if (sx != 1 && b.chance(sx, 6, 0, 38, 0.35)) put(b, sx, 6, 0, strip(Direction.DOWN, true));
        put(b, 2, 6, 2, strip(Direction.DOWN, true));
        // Low emergency light along both deck edges.
        for (int sx = -17; sx <= 9; sx += 2)
            for (int sz : new int[]{-4, 4})
                if (!(sz == -4 && Math.abs(sx - 1) <= 2) && at(b, sx, 2, sz).isAir() && !at(b, sx, 1, sz).isAir()) put(b, sx, 2, sz, strip(Direction.UP, true));
        // A sagging grate and a cable loop at head height.
        put(b, -3, 6, 1, s(Blocks.IRON_BARS));
        put(b, -4, 6, 1, s(Blocks.IRON_BARS));
        put(b, -4, 5, 2, s(Blocks.CHAIN));
        // 2. Disturbed emergency storage by the breach: a barrel knocked over, earth tracked in.
        put(b, 3, 2, -2, s(Blocks.LIGHT_GRAY_SHULKER_BOX).setValue(ShulkerBoxBlock.FACING, Direction.EAST));
        // A locker bank on the port wall forward of the breach, one door hanging open; a ceiling panel fallen on its chain.
        for (int sx = 4; sx <= 6; sx++)
            for (int sy = 2; sy <= 5; sy++) put(b, sx, sy, -5, dark());
        put(b, 5, 3, -4, s(Blocks.IRON_TRAPDOOR).setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.EAST));
        put(b, -2, 6, -1, s(Blocks.CHAIN));
        put(b, -2, 5, -1, s(Blocks.POLISHED_DEEPSLATE_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
        put(b, -2, 2, -2, s(ModBlocks.TORN_HULL_PLATE.get()));
        for (int sx = 0; sx <= 2; sx++)                          // a trail of mud tracked in from the breach (dried hard: soft mud here drew claws from under the deck)
            for (int sz = -4; sz <= -1; sz++)
                if (b.chance(sx, 1, sz, 39, 0.8 - 0.2 * (sz + 4))) put(b, sx, 1, sz, b.pick(sx, 1, sz, 43, s(Blocks.PACKED_MUD), s(Blocks.MUD_BRICKS)));
        // Cargo bay behind the cabin: lockers, barrels, a toppled crate stack.
        b.chest(-10, y(-10, 2, -3), -3, Direction.SOUTH, AllClear.id("chests/lander"));
        b.chest(-10, y(-10, 2, 5), 5, Direction.NORTH, AllClear.id("chests/lander"));
        put(b, -13, 2, -2, s(Blocks.BARREL));
        put(b, -13, 2, 4, s(Blocks.BARREL));
        put(b, -13, 3, 4, s(Blocks.BARREL));
        put(b, -15, 2, 1, s(Blocks.SCAFFOLDING));
        put(b, -15, 2, 3, s(Blocks.WHITE_SHULKER_BOX));
        // Loft: stores, visible through the torn deck.
        put(b, -6, 8, 3, s(Blocks.BARREL));
        put(b, 5, 8, 4, s(Blocks.ORANGE_SHULKER_BOX));
        put(b, 4, 8, 4, s(Blocks.WHITE_SHULKER_BOX));
        // 3. Interrupted flight deck: the navigators' stations either side of the stair, consoles still showing
        //    the descent, the log open on a lectern at its last entry, the third locker; up the stair, the two
        //    pilot seats under the canopy glass.
        for (int side : new int[]{-1, 1}) {
            put(b, 21, 5, side * 4, seat(Direction.EAST));
            for (int lz = 3; lz <= 4; lz++) {
                put(b, 23, 5, side * lz, s(ModBlocks.FLIGHT_CONSOLE.get()).setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.WEST));
                put(b, 23, 6, side * lz, s(ModBlocks.MONITOR.get()).setValue(com.tmac2k.allclear.block.MonitorBlock.FACING, Direction.WEST)
                        .setValue(com.tmac2k.allclear.block.MonitorBlock.DAY, 7));
            }
        }
        for (int k = 0; k <= 6; k++)                             // the stair up to the mezzanine
            for (int lz = -1; lz <= 1; lz++) {
                put(b, 21 + k, 5 + k, lz, s(Blocks.POLISHED_DEEPSLATE_STAIRS).setValue(StairBlock.FACING, Direction.EAST));
                for (int a = 1; a <= 2; a++) if (inside(21 + k, 5 + k + a, lz) && !shell(21 + k, 5 + k + a, lz)) put(b, 21 + k, 5 + k + a, lz, s(Blocks.AIR));
            }
        // Light over the stair, so the way up reads from the flight deck: strips on the ceiling, a warm wash by the stations.
        for (int sx : new int[]{19, 22, 25}) {
            int floor = sx >= 21 ? 5 + sx - 21 : 4, sy = floor + 3;   // from above head height over the stair
            while (sy < 15 && at(b, sx, sy, 0).isAir()) sy++;
            if (sy < 15 && sy > floor + 3) put(b, sx, sy - 1, 0, strip(Direction.DOWN, true));
        }
        // Headroom where the stair passes under the canopy's rear edge: the roof row over the fifth step and the
        // canopy wall over the sixth caught your head on the step up, so you couldn't climb to the seats (owner,
        // Dec 4). The canopy's rear stairs and lid sit over both cells, so the roof stays closed. After the lights,
        // so no ceiling strip drops into the gap.
        for (int lz = -1; lz <= 1; lz++) {
            put(b, 25, 12, lz, s(Blocks.AIR));
            put(b, 26, 13, lz, s(Blocks.AIR));
        }
        for (int side : new int[]{-1, 1}) put(b, 21, 7, side * 3, light(11));
        // The pod under the canopy: two pilot seats facing the windscreen, the console under its glass.
        // Seats you can sit in (Create's, low as a slab), so the climb ends in the pilot's chair, not against a
        // full-height block (team feedback, fun review r1 batch 2). Crash seats only if Create is missing.
        for (int lz : new int[]{-1, 1}) {
            BlockState pilot = Builder.foreign("create:orange_seat", null);
            put(b, 28, 12, lz, pilot != null ? pilot : seat(Direction.EAST));
        }
        for (int lz = -1; lz <= 1; lz++)
            put(b, 29, 12, lz, s(ModBlocks.FLIGHT_CONSOLE.get()).setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.WEST));
        put(b, 27, 13, 1, light(9));
        b.lectern(17, y(17, 5, -3), -3, Direction.EAST, Builder.book("Pilgrim flight log", "Pilgrim crew",
                "Day 212. Earth in the window all morning. Nobody talked much.",
                "Day 213. Beacon acquired on the Keystone channel. Cold white light, steady as a lighthouse. Following it down.",
                "Day 214. Hard landing. Port side opened up but all six of us walked away. Perimeter lights out at dusk.",
                "Day 214, night. Movement in the trees. A lot of it. Getting everyone insi"));
        // The cockpit locker stands against the port wall: the starboard wall is the stores console (PilgrimStation).
        b.chest(15, y(15, 5, -5), -5, Direction.SOUTH, AllClear.id("chests/lander_cockpit"));
        put(b, 19, 8, 0, strip(Direction.DOWN, true));
        interiorLights(b);
        loftAccess(b);
        PilgrimStation.build(b);
    }

    /** The ladder up from the cargo bay into the aft loft (ship frame), bolted to the aft face of the x -7 bulkhead. One in from the hull: beside it the loft is a block tall. */
    static final int LADDER_X = -8, LADDER_SZ = 3;
    /** The loft hatch through the x -7 bulkhead, at loft height (ship frame, lower half). */
    static final int LOFT_HATCH_SY = 7;
    /** A spot on the floor of each loft room (local, feet), for tests: aft over the cargo bay, fore over the cabin. */
    public static final BlockPos LOFT_AFT = new BlockPos(-12, CrashSite.BASE + 8 + dy(-12, 1), 1),
            LOFT_FORE = new BlockPos(2, CrashSite.BASE + 8 + dy(2, 0), 0);

    /**
     * The loft was two rooms with no way in (owner, Dec 6): the x -7 bulkhead walls it in two above the lower
     * doorway, and the only hole in its deck is the torn patch against the hull by the breach. A metal ladder
     * now climbs from the cargo bay through the loft deck into the aft room, and a hull hatch in the bulkhead
     * leads on to the fore room. The cargo car sits a block higher than the cabin ({@link #dy}), and under the
     * bulkhead's roof there is no headroom for a step on the fore side: the hatch is flush with the fore loft
     * floor, and a stair let into the aft loft deck climbs the block from it.
     */
    private void loftAccess(Builder b) {
        BlockState ladder = Builder.foreign("create:andesite_ladder", "facing=west");
        if (ladder == null) ladder = s(Blocks.LADDER).setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.WEST);
        for (int sy = 2; sy <= 8; sy++) put(b, LADDER_X, sy, LADDER_SZ, ladder);   // through the loft deck at sy 7
        // Floor strips at the foot and the head of the shaft, so the way up reads from the hold.
        put(b, LADDER_X - 1, 2, LADDER_SZ, strip(Direction.UP, true));
        put(b, LADDER_X - 1, 8, LADDER_SZ, strip(Direction.UP, true));
        // The hatch, shut, framed like the doorways below.
        int sy = LOFT_HATCH_SY;
        for (int lz : new int[]{-1, 1})
            for (int k = 0; k <= 1; k++) put(b, -7, sy + k, lz, s(Blocks.POLISHED_DEEPSLATE));
        BlockState hatch = s(com.tmac2k.allclear.registry.StoryItems.HULL_HATCH.get())
                .setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.WEST);
        put(b, -7, sy, 0, hatch.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
        put(b, -7, sy + 1, 0, hatch.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        // From the hatch up the block into the aft loft: a stair let into its deck.
        put(b, -8, 7, 0, s(Blocks.POLISHED_DEEPSLATE_STAIRS).setValue(StairBlock.FACING, Direction.WEST));
    }

    /**
     * Ship's power still running in the back of the wreck (playtest, Dec 5: skeletons spawned in the dark cargo
     * bay and loft). Orange and teal ceiling panels down the cargo bay and tail, end-rod emergency lights hung
     * along the loft, teal guide strips on the tail deck. The cabin is left as lit for the waking scene. Simply
     * Light's panels if it is installed, our own strips if not. (WorldEvents also refuses monster spawns inside
     * the hull, for the corners no light reaches.)
     */
    private void interiorLights(Builder b) {
        BlockState orangePanel = Builder.foreign("simplylight:illuminant_panel_orange", "facing=down");
        BlockState tealPanel = Builder.foreign("simplylight:illuminant_panel_cyan", "facing=down");
        BlockState teal = s(ModBlocks.LIGHT_STRIPS.get("cyan").get()).setValue(LightStripBlock.FACING, Direction.DOWN).setValue(LightStripBlock.ACROSS, true);
        if (orangePanel == null) orangePanel = strip(Direction.DOWN, true);
        if (tealPanel == null) tealPanel = teal;
        // Ceiling panels, two rows, alternating colour: under the loft in the cargo bay, under the roof in the tail.
        int n = 0;
        for (int sx = -27; sx <= -8; sx += 3) {
            if (seam(sx)) continue;
            for (int side : new int[]{-1, 1}) {
                int sz = side * 2 + zoff(sx);
                ceilingLight(b, sx, 2, sz, (n++ % 2 == 0) ? orangePanel : tealPanel);
            }
        }
        // The loft: end rods hung from the roof along its length, like the emergency lights of a dark hold.
        BlockState rod = s(Blocks.END_ROD).setValue(net.minecraft.world.level.block.EndRodBlock.FACING, Direction.DOWN);
        for (int sx = -17; sx <= 9; sx += 4) {
            if (seam(sx)) continue;
            for (int side : new int[]{-1, 1}) ceilingLight(b, sx, 8, side * 3 + zoff(sx), rod);
        }
        // Teal guide strips along the tail deck, toward the engine room.
        BlockState guide = s(ModBlocks.LIGHT_STRIPS.get("cyan").get()).setValue(LightStripBlock.FACING, Direction.UP).setValue(LightStripBlock.ACROSS, true);
        for (int sx = -27; sx <= -20; sx += 2)
            for (int side : new int[]{-1, 1}) {
                int sz = side * 2 + zoff(sx);
                if (at(b, sx, 2, sz).isAir() && !at(b, sx, 1, sz).isAir()) put(b, sx, 2, sz, guide);
            }
        // Rod lamps standing in the cargo bay's corners (Simply Light), or end rods.
        BlockState lamp = Builder.foreign("simplylight:rodlamp_cyan", "axis=y");
        if (lamp == null) lamp = s(Blocks.END_ROD);
        for (int sx : new int[]{-17, -9})
            for (int side : new int[]{-1, 1}) {
                int sz = side * 4 + zoff(sx);
                if (inside(sx, 2, sz) && !shell(sx, 2, sz) && at(b, sx, 2, sz).isAir() && !at(b, sx, 1, sz).isAir()) put(b, sx, 2, sz, lamp);
            }
        // Fill: a sparse grid of hidden light so no pocket of the hold, the crawlspace under the canopy or the
        // loft is pitch dark (not the cabin, which keeps its lit-for-the-camera look).
        for (int sx = LEN0 + 1; sx <= LEN1 - 1; sx += 4) {
            if (sx > -6 && sx < 11) continue;
            for (int lz = -4; lz <= 4; lz += 4)
                for (int sy = 3; sy <= 12; sy += 3) {
                    int sz = lz + zoff(sx);
                    if (!b.columnInChunk(sx, sz) || !inside(sx, sy, sz) || shell(sx, sy, sz)) continue;
                    if (at(b, sx, sy, sz).isAir()) put(b, sx, sy, sz, light(10));
                }
        }
        // ...and the loft over the cabin, out of the camera's sight.
        for (int sx = -4; sx <= 8; sx += 4)
            for (int lz = -4; lz <= 4; lz += 4) {
                int sz = lz + zoff(sx);
                if (b.columnInChunk(sx, sz) && inside(sx, 9, sz) && !shell(sx, 9, sz) && at(b, sx, 9, sz).isAir()) put(b, sx, 9, sz, light(10));
            }
    }

    /** From (sx, fromSy, sz) up through air to the first solid block inside the hull; hang a light under it. */
    private void ceilingLight(Builder b, int sx, int fromSy, int sz, BlockState light) {
        if (!b.columnInChunk(sx, sz)) return;
        int sy = fromSy;
        while (sy < 15 && inside(sx, sy, sz) && at(b, sx, sy, sz).isAir()) sy++;
        if (sy >= 15 || !inside(sx, sy, sz) || sy - 1 < fromSy + 1) return;   // open to the sky, or no headroom
        if (at(b, sx, sy, sz).isAir()) return;
        put(b, sx, sy - 1, sz, light);
    }

    // ---------------------------------------------------------------- landing legs and the ramp

    /**
     * Six splayed landing legs: a vertical piston under the belly and a diagonal strut from the bottom lip
     * out to a wide foot pad with a glowing foot. The port-front leg snapped (the list, and the hull corner
     * resting on a heap of wreckage); the starboard-mid leg is bent. Nothing frames the breach but hull.
     */
    private void struts(Builder b) {
        for (int sx0 : new int[]{19, -11, -24})
            for (int side : new int[]{-1, 1}) {
                // The starboard nose leg snapped; the port one is the hero leg, rust-lit, on a hot foot.
                boolean snapped = sx0 == 19 && side > 0, bent = sx0 == -11 && side > 0, hero = sx0 == 19 && side < 0;
                Direction out = side < 0 ? Direction.NORTH : Direction.SOUTH, in = out.getOpposite();
                for (int dx = 0; dx <= 1; dx++) {
                    int sx = sx0 + dx, zo = zoff(sx);
                    // Just under the bottom lip, wherever the hull's underside is at the strut's line.
                    int s0 = 0;
                    while (s0 < 8 && !inside(sx, s0, side * 7 + zo)) s0++;
                    int lip = y(sx, s0, side * 7 + zo) - 1;
                    int belly = y(sx, 1, side * 5 + zo) - 1;
                    // Vertical piston under the belly.
                    if (!snapped) {
                        int mid = (belly + 1) / 2;
                        for (int yy = 1; yy <= belly; yy++)
                            b.set(sx, yy, side * (bent && yy > mid ? 4 : 5) + zo, bent && yy == mid + 1 ? s(Blocks.IRON_BARS) : dark());
                        for (int yy = 2; yy < lip - 1; yy++) if (side < 0 || b.get(sx, yy, side * 6 + zo).isAir()) b.set(sx, yy, side * 6 + zo, s(Blocks.CHAIN));
                    }
                    // The diagonal strut, one out per one down, to lz 10, then straight down.
                    int yy = lip, lz = 7;
                    int stop = snapped ? lip - 2 : 1;
                    while (yy >= stop) {
                        int x = sx;
                        BlockState body = hero && yy >= lip - 1 ? s(ModBlocks.TORN_HULL_PLATE_ORANGE.get()) : dark();   // the rust-lit thigh
                        b.set(x, yy, side * lz + zo, body);
                        if (lz < 10) {
                            if (side < 0 || b.get(x, yy, side * (lz + 1) + zo).isAir())
                                b.set(x, yy, side * (lz + 1) + zo, s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, in).setValue(StairBlock.HALF, Half.TOP));
                            lz++;
                        }
                        yy--;
                    }
                    if (snapped) for (int k = 1; k <= 2; k++) b.set(sx, stop - 1, side * (lz + k) + zo, s(Blocks.POLISHED_BASALT).setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                }
                int zo = zoff(sx0), padZ = snapped ? side * 14 : side * 10 + zo, padX = snapped ? sx0 + 2 : sx0;
                boolean noPad = sx0 == -11 && side < 0, buried = sx0 == -24 && side < 0;   // one pad torn off, one sunk in the mud
                for (int dx = -1; dx <= 2; dx++)
                    for (int dz = -1; dz <= 1; dz++) {
                        int x = padX + dx, z = padZ + dz;
                        if (!b.columnInChunk(x, z)) continue;
                        boolean core = (dx == 0 || dx == 1) && dz == 0, foot = dx == 0 && dz == side;
                        if (noPad) { b.set(x, -1, z, s(Blocks.MUD)); continue; }
                        if (buried) { b.set(x, 0, z, s(Blocks.MUD)); b.set(x, -1, z, core ? s(Blocks.POLISHED_BLACKSTONE) : s(Blocks.MUD)); continue; }
                        if (hero && dx == 2 && dz == side) { b.set(x, 0, z, s(Blocks.MAGMA_BLOCK)); continue; }   // the foot still hot
                        b.set(x, snapped && dz == -side ? -1 : 0, z, foot ? s(Blocks.OCHRE_FROGLIGHT) : core ? s(Blocks.POLISHED_BLACKSTONE) : s(Blocks.POLISHED_BLACKSTONE_SLAB));
                    }
                if (snapped) {
                    // The lower strut lies in the mud by its pad; the hull corner rests on a heap of wreckage.
                    for (int k = 0; k < 3; k++) if (b.columnInChunk(sx0 + 3 + k, side * 12)) b.set(sx0 + 3 + k, 0, side * 12, dark());
                    for (int sx = 17; sx <= 22; sx++)
                        for (int lz = 4 * side; Math.abs(lz) <= 9; lz += side) {
                            if (!b.columnInChunk(sx, lz)) continue;
                            int low = -1;
                            for (int sy = 0; sy <= 8; sy++) if (inside(sx, sy, lz)) { low = y(sx, sy, lz); break; }
                            int heapTop = low > 0 ? low : 2 - Math.abs(lz - 7 * side);
                            if (Math.abs(lz - 6 * side) + Math.abs(sx - 19) > 5) continue;
                            for (int yy = 0; yy < heapTop; yy++)
                                b.set(sx, yy, lz, b.pick(sx, yy, lz, 77, s(ModBlocks.TORN_HULL_PLATE.get()), s(Blocks.COARSE_DIRT), s(Blocks.COARSE_DIRT), s(ModBlocks.HULL_PLATE.get())));
                        }
                }
            }
    }

    /**
     * A hull plate that fell out of the breach and lies askew as a ramp from the sill down into the mud:
     * a half-block-per-step slab plate with an orange frame, cocked half a step along one edge. It is the
     * way out of the cabin, so it stays walkable.
     */
    private void ramp(Builder b) {
        int sill = y(0, 1, -5);                                 // the sill block, level with the cabin deck
        int last = 0;
        for (int k = 0; ; k++) {
            int sz = -5 - k, shift = Math.min(2, k / 2);   // it pivoted as it tore off the sill, then runs straight
            int top2 = 2 * sill + 1 - k;                         // height in half blocks: top-slab surface at the sill
            if (top2 < 0) { last = sz; break; }
            for (int i = -3; i <= 3; i++) {
                int sx = i + shift;
                if (!b.columnInChunk(sx, sz)) continue;
                int h2 = top2 + Math.floorDiv(i + 3, 2) - 1;            // canted across: the plate lies twisted
                if (h2 < 0) continue;
                int yy = Math.floorDiv(h2, 2);
                boolean upper = Math.floorMod(h2, 2) == 1;
                if (i == -3 && k >= 9) continue;                         // a corner broke off the plate
                double wear = smooth(b, sx, sz, 3, 96);
                Block slab = Math.abs(i) == 3 ? (top2 <= 1 ? Blocks.SMOOTH_RED_SANDSTONE_SLAB : Blocks.POLISHED_BLACKSTONE_SLAB)
                        : wear < 0.45 ? ModBlocks.HULL_PLATE_SCORCHED_SLAB.get() : wear < 0.8 ? ModBlocks.HULL_PLATE_GRIMY_SLAB.get() : ModBlocks.HULL_PLATE_SLAB.get();
                BlockState st = s(slab).setValue(SlabBlock.TYPE, upper ? SlabType.TOP : SlabType.BOTTOM);
                if (top2 <= 1 && Math.abs(i) <= 1 && b.chance(sx, 1, sz, 66, 0.4)) st = s(Blocks.MUD);   // dug into the mud
                b.set(sx, yy, sz, st);
                // Under the plate: earth shoved up. The high half by the sill is packed hard: a hollow under the plate's
                // thin edge there, or soft dirt the Restless could claw at, trapped every hunt aimed at the cabin under
                // the half-slab ramp (playtest, Dec 5).
                for (int fy = 0; fy < yy; fy++)
                    b.set(sx, fy, sz, k <= 5 ? b.pick(sx, fy, sz, 67, s(Blocks.PACKED_MUD), s(Blocks.PACKED_MUD), s(Blocks.TUFF))
                            : b.chance(sx, fy, sz, 67, 0.5) ? s(Blocks.COARSE_DIRT) : s(Blocks.MUD));
                for (int a = 1; a <= 3; a++) b.set(sx, yy + a, sz, s(Blocks.AIR));
            }
        }
        // The low end digs into the mud, pushing up a lip; ember and shards at its foot.
        for (int i = -3; i <= 3; i++) {
            int sx = i + 2;
            if (!b.columnInChunk(sx, last)) continue;
            b.set(sx, -1, last, b.chance(sx, 1, last, 64, 0.5) ? s(ModBlocks.TORN_HULL_PLATE.get()) : s(Blocks.MUD));
            b.set(sx, -1, last - 1, s(Blocks.MUD));
            if (Math.abs(i) <= 1 && b.chance(sx, 2, last, 65, 0.6)) b.set(sx, 0, last - 1, s(Blocks.MUD));
        }
        int fx = 6 + 2;
        b.set(fx, -1, last + 1, s(Blocks.MAGMA_BLOCK));
        b.set(fx + 1, 0, last + 1, s(ModBlocks.TORN_HULL_PLATE.get()));
        b.set(fx, 0, last + 2, s(ModBlocks.TORN_HULL_PLATE.get()));
        // Two cables draped over the sill and down the ramp's edge.
        for (int k = 1; k <= 4; k++) {
            int sx = -3 + Math.min(2, k / 2), yy = Math.floorDiv(2 * sill + 1 - k, 2) + 1;
            if (b.columnInChunk(sx, -5 - k)) b.set(sx, yy, -5 - k, s(Blocks.CHAIN).setValue(ChainBlock.AXIS, Direction.Axis.Z));
            if (b.columnInChunk(sx + 1, -5 - k) && k <= 3) b.set(sx + 1, yy, -5 - k, s(Blocks.CHAIN).setValue(ChainBlock.AXIS, Direction.Axis.Z));
        }
        // A second plate leans against the hull aft of the breach, an ember at its foot.
        for (int sx = -8; sx <= -6; sx++)
            for (int yy = 0; yy <= 3; yy++) {
                int sz = yy <= 1 ? -10 : -9;
                b.set(sx, yy, sz, yy == 3 ? scorch() : b.chance(sx, yy, sz, 83, 0.5) ? scorch() : s(ModBlocks.TORN_HULL_PLATE.get()));
            }
        b.set(-7, -1, -11, s(Blocks.MAGMA_BLOCK));
    }

    // ---------------------------------------------------------------- dressing the clearing

    /** Clears plants off the wreck, out of the breach and from the track, so nothing hides the way in. */
    private void clearPlants(Builder b) {
        for (int x = -40; x <= 40; x++)
            for (int z = -50; z <= 14; z++) {
                if (!b.columnInChunk(x, z)) continue;
                boolean wreck = scrapeE(b, x, z) < 0.85, track = onTrack(x, z, 3.6);
                if (!wreck && !track) continue;
                for (int y = -8; y <= 22; y++) {
                    BlockState here = b.get(x, y, z);
                    if (here.is(BlockTags.REPLACEABLE) && here.getFluidState().isEmpty() && !here.isAir() && !here.is(Blocks.LIGHT)   // keep the hidden lights
                            || here.is(Blocks.SWEET_BERRY_BUSH) || here.is(Blocks.MOSS_CARPET)
                            || here.is(BlockTags.LEAVES))
                        b.set(x, y, z, s(Blocks.AIR));
                }
            }
    }

    /** Trees framing the reveal: an oak whose canopy fringe hangs into the top-left, another on the far right. */
    private void frameTrees(Builder b) {
        tree(b, FRAME_X, FRAME_Z, 9, 4, 0, 0, false);
    }

    /** The framing oak's trunk column, which the tidy of stray trees over the clearing leaves standing. */
    static final int FRAME_X = -31, FRAME_Z = -20;

    /** A 1x1 oak with its canopy offset by (cdx, cdz); {@code vines} hangs strands from its underside. */
    private void tree(Builder b, int tx, int tz, int h, int r, int cdx, int cdz, boolean vines) {
        BlockState log = s(Blocks.OAK_LOG);
        boolean frame = cdx != 0;                                   // the reveal's framing tree: light azalea leaves, kept above the prow
        int g = b.columnInChunk(tx, tz) ? b.ground(tx, tz) : 0;
        int cx = tx + cdx, cz = tz + cdz;
        for (int x = cx - r - 1; x <= cx + r + 1; x++)
            for (int z = cz - r - 1; z <= cz + r + 1; z++) {
                if (!b.columnInChunk(x, z)) continue;
                for (int y = g + h - 2; y <= g + h + 2; y++) {
                    double dd = Math.hypot((x - cx) / (r + 0.8), (z - cz) / (r + 0.8)) + Math.abs(y - g - h) / 3.0
                            + (b.noise(x, y, z, 78) - 0.5) * 0.45;
                    if (frame && z > -31 && y < g + h - 1) continue;
                    BlockState leaf = (frame ? s(Blocks.AZALEA_LEAVES) : s(Blocks.OAK_LEAVES))
                            .setValue(LeavesBlock.PERSISTENT, true);
                    if (dd < 1 && b.get(x, y, z).isAir()) b.set(x, y, z, leaf);
                }
                // Hanging strands under the canopy.
                if (vines && Math.hypot(x - cx, z - cz) < r && b.chance(x, 1, z, 80, 0.3)) {
                    int top = g + h - 2;
                    if (!b.get(x, top, z).is(Blocks.OAK_LEAVES)) continue;
                    int len = 2 + (int) (b.noise(x, 2, z, 81) * 3);
                    for (int y = top - 1; y >= top - len && y > g + 3; y--) {
                        if (!b.get(x, y, z).isAir()) break;
                        b.set(x, y, z, s(Blocks.VINE).setValue(VineBlock.UP, true));
                    }
                }
            }
        if (b.columnInChunk(tx, tz)) {
            for (int y = g; y < g + h; y++) b.set(tx, y, tz, log);
            b.set(tx, g - 1, tz, s(Blocks.DIRT));
        }
        // A bough reaching toward the canopy.
        if (cdx != 0)
            for (int k = 1; k <= 4; k++)
                if (b.columnInChunk(tx + Integer.signum(cdx) * k, tz))
                    b.set(tx + Integer.signum(cdx) * k, g + h - 2 + k / 3, tz, log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
    }

    /**
     * Shallow puddles where the lights will reflect: at the ramp foot, in the plough trench, beside the
     * track and the flare, in the skid ruts. Drawn only when whole in one chunk.
     */
    private void puddles(Builder b) {
        int[][] spots = {{4, -18, 1}, {27, -7, 1}, {7, -34, 1}, {5, -26, 1}, {-38, 6, 1}, {-46, 0, 1}};
        for (int[] p : spots) {
            int px = p[0], pz = p[1], r = p[2];
            boolean whole = true;
            int level = Integer.MAX_VALUE;
            for (int x = px - r - 1; x <= px + r + 1 && whole; x++)
                for (int z = pz - r - 1; z <= pz + r + 1; z++) {
                    if (!b.columnInChunk(x, z)) { whole = false; break; }
                    level = Math.min(level, b.ground(x, z));
                }
            if (!whole) continue;
            for (int x = px - r - 1; x <= px + r + 1; x++)
                for (int z = pz - r - 1; z <= pz + r + 1; z++) {
                    boolean water = z == pz && (x == px || x == px + 1) || r > 0 && z == pz + 1 && x == px;   // an offset blob, not a cross
                    for (int y = level - 1; y < level + 3; y++) b.set(x, y, z, s(Blocks.AIR));
                    b.set(x, level - 2, z, s(Blocks.MUD));
                    b.set(x, level - 1, z, water ? s(Blocks.WATER) : s(Blocks.PACKED_MUD));
                }
        }
    }

    /** Whether any part of the hull stands over this column. */
    static boolean hullColumn(int x, int z) {
        for (int sy = 0; sy <= 12; sy++) if (inside(x, sy, z)) return true;
        return engine(x, 4, z) > 0;
    }


    private void debris(Builder b) {
        // Wreckage thrown out of the breach and along the trail behind the tail. The drag track and the
        // ramp apron stay clear; nothing clean lies in the grass (clean white bits read as sugar cubes).
        for (int x = -52; x <= 34; x++)
            for (int z = -26; z <= 18; z++) {
                if (!b.columnInChunk(x, z) || hullColumn(x, z) || hullColumn(x, z - 1) || hullColumn(x, z + 1)) continue;
                if (onTrack(x, z, 6) || z <= -5 && z >= -24 && x >= -6 && x <= 9) continue;
                double nearBreach = 1 - Math.min(1, Math.hypot(x, z + 12) / 14.0);
                double nearTrail = x < -28 ? 1 - Math.min(1, Math.abs(z - 2) / 8.0) : 0;
                if (!b.chance(x, 30, z, 40, 0.006 + nearBreach * 0.06 + nearTrail * 0.03)) continue;
                int g = b.ground(x, z);
                if (!b.get(x, g, z).isAir() && !b.get(x, g, z).canBeReplaced()) continue;
                Block piece = b.pick(x, 30, z, 41, ModBlocks.TORN_HULL_PLATE.get(), ModBlocks.HULL_PLATE_SCORCHED.get(),
                        Blocks.POLISHED_DEEPSLATE, ModBlocks.TORN_HULL_PLATE_ORANGE.get());
                boolean sunk = b.chance(x, 32, z, 42, 0.7);
                b.set(x, sunk ? g - 1 : g, z, s(piece));
            }
        // Big hull sections ripped off in the slide, lying along the skid.
        int[][] chunks = {{-36, 11, 0}, {-48, -6, 1}, {-31, -10, 0}};
        for (int[] c : chunks)
            for (int i = 0; i < 5; i++)
                for (int j = 0; j < 3; j++) {
                    int x = c[0] + (c[2] == 0 ? i : j), z = c[1] + (c[2] == 0 ? j : i);
                    if (!b.columnInChunk(x, z)) continue;
                    int g = b.ground(x, z);
                    boolean stripe = j == 1;
                    b.set(x, g, z, stripe ? s(ModBlocks.HULL_PLATE_ORANGE.get()) : grime());
                    if (i <= 1 && j != 1) b.set(x, g + 1, z, s(ModBlocks.TORN_HULL_PLATE.get()));
                }
        container(b);
        crates(b);
        foreground(b);
    }

    /**
     * The big cargo container that tumbled out, off to the right of the tail: 9 long, tipped hard (aft end up
     * on a lump, the open end sunk in the mud toward the breach, +x), hull-plate walls with a thin orange
     * trim along the top edges, a warm glow inside and its cargo spilling out of the mouth.
     */
    private void container(Builder b) {
        int x0 = -20, z0 = -26;                                   // 9 long (x), 4 wide (z), 4 tall
        for (int k = 0; k < 9; k++) {
            int x = x0 + k, shift = k >= 6 ? 2 : k >= 3 ? 1 : 0, lift = k <= 2 ? 1 : k >= 7 ? -1 : 0;
            for (int i = 0; i < 4; i++)
                for (int j = 0; j < 4; j++) {
                    int z = z0 + i + shift;
                    if (!b.columnInChunk(x, z)) continue;
                    boolean edgeZ = i == 0 || i == 3, edgeY = j == 0 || j == 3, end = k == 0 || k == 8;
                    boolean wall = edgeZ || edgeY;
                    BlockState st;
                    if (k == 8) st = edgeZ && edgeY ? s(Blocks.IRON_BLOCK) : wall ? s(Blocks.ORANGE_TERRACOTTA) : s(Blocks.AIR);   // the open end, ringed
                    else if (!wall && !end) st = s(Blocks.AIR);
                    else if (edgeZ && edgeY && j == 3) st = s(Blocks.ORANGE_TERRACOTTA);       // thin trim along the top edges
                    else if (j == 0) st = grime();                                              // the grimy low side
                    else st = Math.floorMod(k, 2) == 0 ? s(ModBlocks.HULL_PLATE.get()) : grime();
                    b.set(x, j + lift, z, st);
                    if (lift > 0 && j == 0) b.set(x, 0, z, s(Blocks.COARSE_DIRT));
                    if (lift < 0 && j == 0 && b.columnInChunk(x + 1, z)) b.set(x + 1, 0, z, s(Blocks.MUD));   // the mud lip at the mouth
                }
        }
        if (b.columnInChunk(x0 + 1, z0 + 1)) b.set(x0 + 1, 3, z0 + 1, s(Blocks.OCHRE_FROGLIGHT));
        if (b.columnInChunk(x0 + 3, z0 + 2)) b.set(x0 + 3, 2, z0 + 2, light(12));
        // Cargo spilling from the mouth toward the breach.
        int[][] spill = {{-11, -23, 0}, {-10, -22, 1}, {-9, -24, 2}, {-10, -25, 3}, {-8, -21, 2}, {-9, -22, 4}, {-11, -21, 1}};
        for (int[] p : spill) {
            if (!b.columnInChunk(p[0], p[1])) continue;
            int g = b.ground(p[0], p[1]);
            BlockState st = switch (p[2]) {
                case 0 -> s(Blocks.BARREL).setValue(BarrelBlock.FACING, Direction.EAST);
                case 1 -> s(Blocks.WHITE_SHULKER_BOX);
                case 2 -> s(Blocks.BARREL);
                case 3 -> s(Blocks.ORANGE_SHULKER_BOX).setValue(ShulkerBoxBlock.FACING, Direction.NORTH);
                default -> s(ModBlocks.TORN_HULL_PLATE.get());
            };
            b.set(p[0], g, p[1], st);
        }
    }

    /** Small cargo cases in clusters right of the track: lidded boxes, barrels, a 2-tall stack. */
    private void crates(Builder b) {
        int[][] clusters = {{-1, -21}, {-4, -26}, {-7, -21}, {1, -30}, {-10, -25}};
        for (int c = 0; c < clusters.length; c++) {
            int cx = clusters[c][0], cz = clusters[c][1];
            for (int i = 0; i < 4; i++) {
                int x = cx + (i % 2) * (1 + (c & 1)), z = cz + (i / 2);
                if (!b.columnInChunk(x, z) || onTrack(x, z, 4.5) || !b.chance(x, 70, z, 67, 0.75)) continue;
                int g = b.ground(x, z);
                int kind = (int) (b.noise(x, 71, z, 68) * 5);
                switch (kind) {
                    case 0 -> b.set(x, g, z, s(Blocks.WHITE_SHULKER_BOX));
                    case 1 -> b.set(x, g, z, s(Blocks.ORANGE_SHULKER_BOX));
                    case 2 -> b.set(x, g, z, s(Blocks.BARREL).setValue(BarrelBlock.FACING, b.pick(x, 72, z, 69, Direction.EAST, Direction.NORTH, Direction.UP)));
                    default -> {
                        b.set(x, g, z, b.chance(x, 73, z, 70, 0.25) ? s(Blocks.ORANGE_TERRACOTTA) : grime());
                        b.set(x, g + 1, z, s(Blocks.SPRUCE_TRAPDOOR).setValue(TrapDoorBlock.HALF, Half.BOTTOM));
                    }
                }
                if (c == 3 && i == 0) {                           // a 2-tall stack with a glowing seam
                    b.set(x, g + 1, z, s(Blocks.WHITE_SHULKER_BOX));
                    b.set(x, g + 2, z, strip(Direction.UP, true));
                }
            }
        }
    }

    /** Close to the camera: a helmet in the grass, an open case glowing inside, a dropped flare, low rocks. */
    private void foreground(Builder b) {
        // Clear the meadow round the props so they read: bare within a block, short grass out to two.
        int[][] props = {{13, -33, 13, -33}, {11, -28, 12, -27}};
        for (int[] p : props)
            for (int x = p[0] - 2; x <= p[2] + 2; x++)
                for (int z = p[1] - 2; z <= p[3] + 2; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    int g = b.ground(x, z);
                    boolean close = x >= p[0] - 1 && x <= p[2] + 1 && z >= p[1] - 1 && z <= p[3] + 1;
                    for (int y = g; y <= g + 1; y++) {
                        BlockState here = b.get(x, y, z);
                        if (here.is(BlockTags.REPLACEABLE) && here.getFluidState().isEmpty() && !here.isAir() && !here.is(Blocks.LIGHT)   // keep the hidden lights
                                && (close || here.is(Blocks.TALL_GRASS) || here.is(Blocks.LARGE_FERN) || y > g))
                            b.set(x, y, z, s(Blocks.AIR));
                    }
                }
        // The helmet, lying in the grass with its visor toward the camera.
        if (b.columnInChunk(13, -33)) b.set(13, b.ground(13, -33), -33, s(ModBlocks.CREW_HELMET.get()).setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.NORTH));
        // The open supply case, its lid up and its orange contents glowing.
        if (b.columnInChunk(11, -28)) b.set(11, b.ground(11, -28), -28, s(ModBlocks.SUPPLY_CASE.get()).setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.NORTH));
        // The flare, glowing in the mud.
        if (b.columnInChunk(12, -34)) {
            int g = b.ground(12, -34);
            b.set(12, g, -34, strip(Direction.UP, true));
            b.set(12, g + 1, -34, light(10));
        }
        // Rocks: a low flat bed framing the helmet's left side, a single mossy rock, a taller one at the right.
        for (int x = 14; x <= 16; x++)
            for (int z = -35; z <= -33; z++) {
                if (!b.columnInChunk(x, z) || Math.abs(x - 15) + Math.abs(z + 34) > 2 || x == 14 && z == -33) continue;
                int g = b.ground(x, z);
                b.set(x, g, z, x == 16 && z == -34 ? s(Blocks.MOSSY_COBBLESTONE)
                        : b.pick(x, 0, z, 74, s(Blocks.MOSSY_COBBLESTONE_SLAB), s(Blocks.ANDESITE_SLAB), s(Blocks.SMOOTH_STONE_SLAB)));
            }
        if (b.columnInChunk(10, -32)) b.set(10, b.ground(10, -32), -32, s(Blocks.MOSSY_COBBLESTONE));
        if (b.columnInChunk(2, -33) && b.columnInChunk(3, -33)) {
            int g = b.ground(2, -33);
            b.set(2, g, -33, s(Blocks.ANDESITE));
            b.set(2, g + 1, -33, s(Blocks.MOSSY_COBBLESTONE));
            b.set(3, g, -33, s(Blocks.ANDESITE_SLAB));
        }
        for (int[] r : new int[][]{{18, -39}, {3, -45}, {-4, -38}})
            if (b.columnInChunk(r[0], r[1])) b.set(r[0], b.ground(r[0], r[1]), r[1], s(Blocks.MOSSY_COBBLESTONE));
    }
}

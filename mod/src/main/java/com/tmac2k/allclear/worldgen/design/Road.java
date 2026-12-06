package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A2: the streets of a ruin cluster. The cross-section, from the center line out: 7 blocks of asphalt
 * (gray concrete, about 15% light gray patches; nothing darker) with a dashed center line, a 1-wide smooth
 * stone curb standing half a block proud, a 3-wide sidewalk of smooth stone with andesite joints, a 2-wide paved lot edge, and the forest cut back one block
 * more; {@link #GROUND} pieces turn the rest of the cluster's terrain into lots first, and an arm's
 * {@link #END} piece frays out into the forest. Rubble off the facades lies against the curbs.
 * Forty years of growth, all flush AT grade: 1-wide crack lines (2-4 long) where the asphalt block itself
 * has turned to moss or coarse dirt, street trees in coarse-dirt pits, now and then a sinkhole. Nothing
 * stands on the asphalt above grade but the rubble piles at the curbs. Nothing hangs
 * over the street: the lamp posts stand bare, and about one in 40 blocks lies fallen along the gutter.
 * By variant:
 * <ul>
 * <li>a {@link #street} piece: one {@link #SEGMENT}-long stretch of street along local +x on a graded
 * bed: it climbs or falls at most half a block in three, in half-block steps (slabs), filled up to grade
 * and cleared above, so it never follows the terrain's steps and water never stands on it. Where the bed
 * stands 2+ over the ground the outer verge is a stone-brick retaining wall; where it is cut 2+ into a
 * bank, the bank's face is walled. The cluster layout computes the grade, so neighbouring pieces meet
 * exactly. Center line dashes 3 on, 3 off; a bench now and then, and by flag a bus shelter
 * ({@link #BUS_STOP}) or a sinkhole ({@link #SINKHOLE}); the {@link #CAR_LEFT}, {@link #CAR_RIGHT} and
 * {@link #BARRICADE} flags are kept for the layout but draw nothing in the lanes.</li>
 * <li>{@link #INTERSECTION}: where two streets cross at the origin, flat at the origin's level: a paved
 * square, curbed sidewalk corners and a dead traffic signal.</li>
 * <li>{@link #PLAZA}: a small civic square at the head of a T-junction, flat at the origin's level, local
 * x 10 to {@link #PLAZA_END} - 1 out along local +x and 19 wide: paving in big tiles, a dry fountain,
 * benches and two trees; the landmark closes it.</li>
 * <li>{@link #FORECOURT}: a flat 12 x 8 parking lot behind the sidewalk (x along the street, z away
 * from it), bay lines and one or two wrecked cars.</li>
 * </ul>
 */
public final class Road implements Design {
    public static final int INTERSECTION = -1, FORECOURT = -2, PLAZA = -3;
    /** Where a T-junction's plaza ends, out from the crossing: the landmark's front wall. */
    public static final int PLAZA_END = 23;
    /** Length of a street piece, and the spacing of the grade's control points. */
    public static final int SEGMENT = 6;
    /** Half-width of a street piece: asphalt to 3, curb 4, sidewalk 5-7, verge 8-9, tree cut 10. */
    public static final int HALF = 10;
    public static final int BUS_STOP = 1 << 16, CAR_LEFT = 1 << 22, CAR_RIGHT = 2 << 22, BARRICADE = 1 << 24, SINKHOLE = 1 << 25;
    /** Street flag: the arm's last piece, where the street frays out into the forest. */
    public static final int END = 1 << 26;
    /** A {@link #ground} piece: see {@link #ground(int, int, boolean)}. */
    public static final int GROUND = 1 << 27;

    /**
     * The variant of an urban-ground piece: a strip {@code len} blocks along local +x from the origin and
     * {@code half} to each side, whose terrain becomes town (see {@link #ground(Builder)}); with
     * {@code fray}, its far end runs out into the forest over its last 10 blocks.
     */
    public static int ground(int len, int half, boolean fray) {
        return GROUND | Math.min(255, len) | Math.min(63, half) << 8 | (fray ? 1 << 14 : 0);
    }

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /**
     * A street piece's variant: {@code len} blocks long, starting {@code along} blocks from the crossing,
     * its surface climbing {@code rise} half blocks over a {@link #SEGMENT}, starting half a block up if
     * {@code half}. Flags are or'ed on.
     */
    public static int street(int len, int along, int rise, boolean half) {
        return (len & 0xFF) | (along & 0xFF) << 8 | (Math.max(-8, Math.min(7, rise)) + 8) << 17 | (half ? 1 << 21 : 0);
    }

    /** The surface (in half blocks) {@code x} blocks along a segment graded from {@code a} to {@code b}. */
    public static int grade(int a, int b, int x) {
        return a + Math.round((b - a) * x / (float) SEGMENT);
    }

    @Override
    public void build(Builder b) {
        if (b.variant > 0 && (b.variant & GROUND) != 0) { ground(b); return; }
        if (b.variant == INTERSECTION) { intersection(b); return; }
        if (b.variant == FORECOURT) { forecourt(b); return; }
        if (b.variant == PLAZA) { plaza(b); return; }
        street(b);
    }

    /** The first free block over a surface {@code s} half blocks above the piece's origin. */
    private static int airAt(int s) {
        return (s >> 1) + (s & 1);
    }

    private static void cutTrees(Builder b, int x, int g, int z) {
        for (int y = g; y < g + 20; y++)
            if (b.get(x, y, z).is(BlockTags.LOGS) || b.get(x, y, z).is(BlockTags.LEAVES)) b.set(x, y, z, AIR);
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    /**
     * {@code n} crack lines starting in x0..x1, |z| <= zMax: each a connected 1-wide run of 2-4 cells
     * stepping along or across the street, of one material (0 coarse dirt, 1 moss). Layout random: call first.
     */
    private static Map<Long, Integer> cracks(Builder b, int x0, int x1, int zMax, int n) {
        Map<Long, Integer> m = new HashMap<>();
        for (int i = 0; i < n; i++) {
            int x = x0 + b.layout.nextInt(x1 - x0 + 1), z = -zMax + b.layout.nextInt(2 * zMax + 1);
            int len = 2 + b.layout.nextInt(3), mat = b.layout.nextInt(2);
            int dx = b.layout.nextBoolean() ? 1 : -1, dz = b.layout.nextBoolean() ? 1 : -1;
            for (int k = 0; k < len; k++) {
                m.put(key(x, z), mat);
                if (b.layout.nextInt(3) == 0) {
                    z += dz;
                    if (Math.abs(z) > zMax) { dz = -dz; z += 2 * dz; }
                } else x += dx;
            }
        }
        return m;
    }

    private static BlockState crackBlock(Builder b, int x, int z, int mat) {
        if (mat != 0 && b.chance(x, 0, z, 72, 0.3)) mat = 0;
        return (mat == 0 ? Blocks.COARSE_DIRT : Blocks.MOSS_BLOCK).defaultBlockState();
    }

    /**
     * One column of street surface {@code az} blocks from the center line (0-3 asphalt, 4 curb, 5-7
     * sidewalk, 8+ verge): the top block at {@code base} and, on a half step, a slab over it; filled down
     * to the ground. {@code along} is the distance from the crossing (asphalt patches).
     */
    private static void column(Builder b, int x, int z, int az, int base, boolean half, boolean dash, int along, Map<Long, Integer> cracks) {
        column(b, x, z, az, base, half, dash, along, cracks, 0);
    }

    /**
     * As above; {@code fray} (0-1) is how far the street has run out toward its end: that share of the
     * paving (more at the edges) has broken up into gravel, earth, grass and loose stone, without a curb.
     */
    private static void column(Builder b, int x, int z, int az, int base, boolean half, boolean dash, int along, Map<Long, Integer> cracks,
                               double fray) {
        column(b, x, z, az, base, half, dash, along, cracks, fray, true, false);
    }

    /**
     * As above; a crack only goes in where it lies flush ({@code crackOk}: a full-block step whose
     * neighbours along the street are no lower), so no crack's earth ever shows a side as a raised cube.
     * {@code riser}: a full-block column right above a half step, whose top block's upper half shows as the
     * step's riser: in the lanes it is tuff, so a slope reads as tuff steps (tuff slabs on the half steps),
     * never as stacked dark asphalt.
     */
    private static void column(Builder b, int x, int z, int az, int base, boolean half, boolean dash, int along, Map<Long, Integer> cracks,
                               double fray, boolean crackOk, boolean riser) {
        if (fray > 0 && b.noise(x, 9, z, 124) < fray * (0.55 + az * 0.06)) {
            BlockState top = b.pick(x, 10, z, 125, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.GRASS_BLOCK, Blocks.ANDESITE,
                    Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK).defaultBlockState();
            b.set(x, base, z, top);
            b.set(x, base + 1, z, top.is(Blocks.GRASS_BLOCK) && b.chance(x, 11, z, 126, 0.5) ? Blocks.SHORT_GRASS.defaultBlockState() : AIR);
            b.foundation(x, base, z, Blocks.DIRT.defaultBlockState());
            return;
        }
        BlockState top, cap = null, fill = Blocks.STONE.defaultBlockState();
        if (az <= 3) {
            // Asphalt: gray concrete, about 15% of it in light gray patches (5 along x 3 across), the
            // center dashes white. Half steps in tuff slabs, the riser over one in tuff: nothing darker.
            boolean patch = b.noise(Math.floorDiv(along, 5), 0, Math.floorDiv(z, 3), 71) > 0.85;
            top = (riser ? Blocks.TUFF : dash ? Blocks.WHITE_CONCRETE : patch ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.GRAY_CONCRETE).defaultBlockState();
            if (half) cap = (dash ? Blocks.SMOOTH_QUARTZ_SLAB : patch ? Blocks.ANDESITE_SLAB : Blocks.TUFF_SLAB).defaultBlockState();
        } else if (az == 4) {                                                      // curb, half a block proud
            top = Blocks.SMOOTH_STONE.defaultBlockState();
            cap = (half ? Blocks.SMOOTH_STONE : Blocks.SMOOTH_STONE_SLAB).defaultBlockState();
        } else if (az <= 7) {                                                      // sidewalk: smooth stone, andesite joints
            top = (Math.floorMod(along, 4) == 0 ? Blocks.ANDESITE : Blocks.SMOOTH_STONE).defaultBlockState();
            if (half) cap = (Math.floorMod(along, 4) == 0 ? Blocks.ANDESITE_SLAB : Blocks.SMOOTH_STONE_SLAB).defaultBlockState();
        } else {                                                                   // the lot's edge behind the sidewalk
            top = urban(b, x, z, 9);
        }
        // Cracks only in the asphalt, flush at grade: the road block itself turns to moss or coarse dirt,
        // nothing grows up out of it.
        Integer crack = az > 3 || !crackOk || half || riser ? null : cracks.get(key(x, z));
        if (crack != null) {
            top = crackBlock(b, x, z, crack);
            cap = null;
        }
        b.set(x, base, z, top);
        if (cap != null) b.set(x, base + 1, z, cap);
        b.foundation(x, base, z, fill);
    }

    // ---------------------------------------------------------------- street

    private void street(Builder b) {
        int v = b.variant, len = Math.max(1, v & 0xFF), along = (v >> 8) & 0xFF, rise = ((v >> 17) & 0xF) - 8, s0 = (v >> 21) & 1;
        boolean bus = (v & BUS_STOP) != 0;
        boolean sink = (v & SINKHOLE) != 0, end = (v & END) != 0;
        int piece = along / SEGMENT;
        Map<Long, Integer> cracks = cracks(b, 0, len - 1, 7, 2 + b.layout.nextInt(2));
        int[] sx = new int[len];
        for (int x = 0; x < len; x++) sx[x] = grade(s0, s0 + rise, x);
        for (int x = 0; x < len; x++) {
            int s = sx[x], base = (s >> 1) - 1, air = airAt(s);
            boolean half = (s & 1) != 0;
            for (int z = -HALF; z <= HALF; z++) {
                if (!b.columnInChunk(x, z)) continue;
                int az = Math.abs(z), g = b.ground(x, z);          // the terrain before the street went in
                if (az == HALF) {
                    cutTrees(b, x, air - 2, z);
                    // Cut into a bank: its face is walled, up to 8 high.
                    if (g - air >= 2) for (int y = air; y < Math.min(g, air + 8); y++) b.set(x, y, z, retaining(b, x, y, z));
                    continue;
                }
                b.clearAbove(x, air, z, 20);
                boolean flush = grade(s0, s0 + rise, x - 1) >= s && grade(s0, s0 + rise, x + 1) >= s;
                column(b, x, z, az, base, half, z == 0 && Math.floorMod(along + x, 6) < 3, along + x, cracks, end ? (x + 1) / (double) len : 0,
                        flush, !half && !flush);
                // Built up 2+ over the ground: the outer verge is a retaining wall with a low parapet.
                if (az == HALF - 1 && base - (g - 1) >= 2) {
                    for (int y = base; y >= g; y--) b.set(x, y, z, retaining(b, x, y, z));
                    b.set(x, base + 1, z, base - (g - 1) >= 3 ? Blocks.STONE_BRICK_WALL.defaultBlockState() : AIR);
                }
            }
        }
        if (sink && len >= 6) sinkhole(b, sx);
        // Street trees in their pits, staggered on the two sidewalks, heaving the paving round them.
        if (len >= 6 && piece >= 2) {
            if (piece % 3 == 2 && !bus) streetTree(b, 3, 6, sx, piece % 7 != 4);
            if (piece % 3 == 0) streetTree(b, 3, -6, sx, true);
        }
        for (int x = 0; x < len; x++) {
            int ga = along + x, a = airAt(sx[x]);
            // Bare dead lamp posts by the curbs (no arms over the street).
            if (x == 1 && piece >= 2 && piece % 7 != 4 && (piece % 4 == 2 && !bus || piece % 4 == 0)) {
                int z = piece % 4 == 2 ? 5 : -5;
                b.set(x, a, z, Blocks.ANDESITE_WALL.defaultBlockState());
                for (int y = 1; y <= 3; y++) b.set(x, a + y, z, Blocks.IRON_BARS.defaultBlockState());
                b.set(x, a + 4, z, Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState());
            }
            // A bench on the far sidewalk now and then, its back to the verge.
            if (ga % 17 == 13)
                b.set(x, a, -7, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        }
        // One streetlight in about 40 blocks lies where it fell, along the +z gutter: stump, pole, lamp head.
        if (piece % 7 == 4 && len >= 6 && !bus) {
            b.set(0, airAt(sx[0]), 5, Blocks.ANDESITE_WALL.defaultBlockState());
            for (int x = 1; x <= 4; x++) b.set(x, airAt(sx[x]), 5, Blocks.IRON_BARS.defaultBlockState());
            b.set(5, airAt(sx[5]), 5, Blocks.REDSTONE_LAMP.defaultBlockState());
        }
        if (bus && len >= 5) shelter(b, 0, sx);
        // Nothing stands on the asphalt above grade but the rubble piles at the curbs: the CAR_* and
        // BARRICADE flags no longer draw in the lanes (a wreck there read as a raised dirt cube mid-street).
        if (!bus && !end && len >= 4) debris(b, along, len, sx);
        if (!bus && !end && len >= 5) abandonedCar(b, along, len, sx);
    }

    /**
     * Now and then a car left in the outbound lane on the night of the seventh day: every one points
     * away from the crossing (local +x, out of town), the driver's door hanging open on the centre-line
     * side, nobody in it. Low and glassed, so it reads as a car, not a block.
     */
    private static void abandonedCar(Builder b, int along, int len, int[] sx) {
        if (b.noise(along, 3, 0, 141) >= 0.22) return;
        int x0 = (int) (b.noise(along, 4, 0, 141) * (len - 4));
        Block[] bodies = {Blocks.LIGHT_GRAY_CONCRETE, Blocks.WHITE_TERRACOTTA, Blocks.CYAN_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.LIGHT_BLUE_TERRACOTTA};
        BlockState body = bodies[(int) (b.noise(along, 5, 0, 141) * bodies.length)].defaultBlockState();
        for (int dx = 0; dx < 4; dx++)
            for (int z = 2; z <= 3; z++) {
                int x = x0 + dx, a = airAt(sx[x]);
                if (!b.columnInChunk(x, z) || !b.get(x, a, z).isAir()) continue;
                b.set(x, a, z, body);
                // A dark glass cabin over the middle two; the hood and trunk stay low.
                if (dx == 1 || dx == 2) b.set(x, a + 1, z, Blocks.GRAY_STAINED_GLASS.defaultBlockState());
            }
        // Wheels: black buttons on both flanks at either end.
        for (int dx : new int[]{0, 3})
            for (int[] side : new int[][]{{1, 0}, {4, 1}}) {
                int x = x0 + dx, a = airAt(sx[x]);
                if (b.columnInChunk(x, side[0]) && b.get(x, a, side[0]).isAir())
                    b.set(x, a, side[0], Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.ButtonBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                            .setValue(net.minecraft.world.level.block.ButtonBlock.FACING, side[1] == 0 ? Direction.NORTH : Direction.SOUTH));
            }
        // The driver's door, swung open into the next lane.
        int x = x0 + 2, a = airAt(sx[x]);
        if (b.columnInChunk(x, 1) && b.get(x, a, 1).isAir())
            b.set(x, a, 1, Blocks.IRON_TRAPDOOR.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.EAST)
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true));
    }

    /**
     * What came off the facades: in about three pieces in five, a low spill of broken concrete 3 long
     * against one curb, highest in the middle and on the sidewalk, sloping into the gutter in stairs and
     * slabs; nothing out in the lanes.
     */
    private static void debris(Builder b, int along, int len, int[] sx) {
        if (b.noise(along, 0, 0, 127) >= 0.6) return;
        int sd = b.noise(along, 1, 0, 127) < 0.5 ? 1 : -1, x0 = (int) (b.noise(along, 2, 0, 127) * (len - 2));
        Block[] bits = {Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.CRACKED_STONE_BRICKS, Blocks.GRAY_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE};
        for (int dx = 0; dx < 3 && x0 + dx < len; dx++)
            for (int t = 0; t < 4; t++) {
                int x = x0 + dx, z = sd * (6 - t), a = airAt(sx[x]);
                if (!b.columnInChunk(x, z) || !b.get(x, a, z).isAir()) continue;
                double hgt = (dx == 1 ? 1.5 : 0.9) - t * 0.4 + (b.noise(x, t, z, 128) - 0.5) * 0.5;
                if (hgt >= 1) {
                    b.set(x, a, z, b.pick(x, a, z, 129, bits).defaultBlockState());
                    if (hgt >= 1.45 && b.get(x, a + 1, z).isAir()) b.set(x, a + 1, z, Blocks.COBBLESTONE_SLAB.defaultBlockState());
                } else if (hgt >= 0.55) {
                    // Mixed rough stairs at random turns: the kind steps along x, so never three alike in a row.
                    Block st = new Block[]{Blocks.COBBLESTONE_STAIRS, Blocks.ANDESITE_STAIRS, Blocks.STONE_STAIRS}[Math.floorMod(x + 2 * t, 3)];
                    b.set(x, a, z, st.defaultBlockState().setValue(StairBlock.FACING,
                            Direction.from2DDataValue((int) (b.noise(x, t, z, 131) * 4))));
                } else if (hgt >= 0.2)
                    b.set(x, a, z, (b.chance(x, t, z, 132, 0.5) ? Blocks.ANDESITE_SLAB : Blocks.COBBLESTONE_SLAB).defaultBlockState());
            }
    }

    /** Stone bricks for a retaining wall, cracked and mossy here and there. */
    private static BlockState retaining(Builder b, int x, int y, int z) {
        double r = b.noise(x, y, z, 84);
        return (r < 0.2 ? Blocks.CRACKED_STONE_BRICKS : r < 0.4 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
    }

    /**
     * A sinkhole 3-5 across in the asphalt, 1-2 deep, floored with rubble or standing water, its rim
     * broken. Needs the whole 6-block piece.
     */
    private static void sinkhole(Builder b, int[] sx) {
        double cx = 2.5 + (b.noise(0, 0, 0, 85) - 0.5), cz = -1 + (int) (b.noise(0, 1, 0, 85) * 3);
        double rad = 1.5 + b.noise(0, 2, 0, 85) * 0.9;
        int depth = b.noise(0, 3, 0, 85) < 0.5 ? 1 : 2;
        boolean water = b.noise(0, 4, 0, 85) < 0.4;
        for (int x = 0; x < 6; x++)
            for (int z = -4; z <= 4; z++) {
                if (!b.columnInChunk(x, z)) continue;
                double dd = Math.hypot(x - cx, z - cz);
                int base = (sx[x] >> 1) - 1;
                if (dd <= rad && Math.abs(z) <= 3) {
                    for (int y = base - depth + 1; y <= base + 1; y++) b.set(x, y, z, AIR);
                    int fy = base - depth + 1;
                    if (water) b.set(x, fy, z, Blocks.WATER.defaultBlockState());
                    else if (b.chance(x, fy, z, 86, 0.6))
                        b.set(x, fy, z, b.pick(x, fy, z, 87, Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.MOSSY_COBBLESTONE, Blocks.GRAVEL)
                                .defaultBlockState());
                } else if (dd <= rad + 1 && Math.abs(z) <= 3) {                         // the broken rim
                    b.set(x, base, z, (b.chance(x, base, z, 88, 0.5) ? Blocks.GRAY_CONCRETE : Blocks.COARSE_DIRT).defaultBlockState());
                    b.set(x, base + 1, z, b.chance(x, base + 1, z, 89, 0.3) ? Blocks.MOSS_CARPET.defaultBlockState() : AIR);
                }
            }
    }

    /**
     * A street tree in a pit on the sidewalk at (x, z), 4-5 high with a crown kept off the buildings,
     * and its pit: coarse dirt flush in the flags beside it and, by {@code curb}, a crack in the
     * asphalt at the curb. Only drawn when the whole crown lies in one chunk, so it is never cut in half.
     */
    private static void streetTree(Builder b, int x, int z, int[] sx, boolean curb) {
        for (int[] c : new int[][]{{x - 2, z - 2}, {x + 2, z - 2}, {x - 2, z + 2}, {x + 2, z + 2}})
            if (!b.columnInChunk(c[0], c[1])) return;
        int sgn = z > 0 ? 1 : -1, base = (sx[x] >> 1) - 1;
        boolean birch = b.noise(x, 0, z, 77) < 0.4;
        BlockState log = (birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG).defaultBlockState();
        BlockState leaf = (birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).defaultBlockState()
                .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        int n = 4 + (int) (b.noise(x, 1, z, 77) * 2);
        b.set(x, base, z, Blocks.MOSSY_COBBLESTONE.defaultBlockState());          // the pit (not soil: ruins keep it)
        for (int k = 1; k <= n; k++) b.set(x, base + k, z, log);
        for (int dy = n - 1; dy <= n + 2; dy++) {
            int r = dy >= n + 1 ? 1 : 2;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    int zz = z + dz;
                    if (Math.abs(zz) > 7 || (dx == 0 && dz == 0 && dy <= n)) continue;
                    if (Math.abs(dx) == r && Math.abs(dz) == r && (r == 1 || b.chance(x + dx, dy, zz, 70, 0.6))) continue;
                    if (b.get(x + dx, base + dy, zz).isAir()) b.set(x + dx, base + dy, zz, leaf);
                }
        }
        // The tree pit and its roots, all flush AT grade (nothing lifted above the paving): coarse dirt in
        // the flags either side of the trunk and, by {@code curb}, one cell of the asphalt at the curb
        // cracked to coarse dirt. Only on full-block steps, so a half-step slab never leaves a hole.
        for (int dx : new int[]{-1, 1})
            if ((sx[x + dx] & 1) == 0) b.set(x + dx, (sx[x + dx] >> 1) - 1, z, Blocks.COARSE_DIRT.defaultBlockState());
        if (curb && b.chance(x, 2, z, 77, 0.6) && (sx[x - 1] & 1) == 0)
            b.set(x - 1, (sx[x - 1] >> 1) - 1, 3 * sgn, Blocks.COARSE_DIRT.defaultBlockState());
    }

    /** P2: a bus shelter on the +z sidewalk, its back to the buildings, bench and poster facing the street. */
    private void shelter(Builder b, int x0, int[] sx) {
        int a = Integer.MIN_VALUE;
        for (int x = x0; x <= x0 + 4; x++) a = Math.max(a, airAt(sx[x]));
        BlockState wall = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        for (int x = x0; x <= x0 + 4; x++)
            for (int z = 6; z <= 7; z++) {
                b.clearAbove(x, a, z, 5);
                b.set(x, a - 1, z, Blocks.SMOOTH_STONE.defaultBlockState());
                b.foundation(x, a - 1, z, Blocks.STONE.defaultBlockState());
            }
        for (int x = x0; x <= x0 + 4; x++)
            for (int y = a; y <= a + 2; y++) b.set(x, y, 7, wall);                          // back wall
        for (int y = a; y <= a + 2; y++)                                                     // side screens, one cracked out
            for (int x : new int[]{x0, x0 + 4})
                if (!(y == a + 2 && b.chance(x, y, 6, 78, 0.5))) b.set(x, y, 6, Blocks.GLASS_PANE.defaultBlockState());
        for (int x = x0; x <= x0 + 4; x++)
            for (int z = 6; z <= 7; z++) b.set(x, a + 3, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        for (int x = x0 + 1; x <= x0 + 3; x++)                                               // bench, facing the street
            b.set(x, a, 6, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
        b.poster(x0 + 3, a + 1, 6, Direction.NORTH, Ruins.id(b.noise(x0, 0, 0, 79) < 0.5 ? "truce_breathe" : "truce_family_faded"),
                2, 2, wall);
    }

    /** A wreck 4 long and 2 wide in a lane, nose along the street: rusted body, hood and trunk lids of iron trapdoors. */
    private void car(Builder b, int x0, int z0, int[] sx) {
        int a = Integer.MIN_VALUE;
        for (int dx = 0; dx < 4; dx++) a = Math.max(a, airAt(sx[x0 + dx]));
        wreck(b, x0, a, z0, true);
    }

    /** A wrecked car at (x0, y, z0), 4 long along x (or z) and 2 wide. */
    static void wreck(Builder b, int x0, int y, int z0, boolean alongX) {
        Block paint = b.pick(x0, y, z0, 80, Blocks.GRAY_CONCRETE, Blocks.TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.LIGHT_GRAY_CONCRETE,
                Blocks.TERRACOTTA);
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 2; j++) {
                int x = alongX ? x0 + i : x0 + j, z = alongX ? z0 + j : z0 + i;
                b.set(x, y, z, (b.chance(x, y, z, 81, 0.3) ? Blocks.TERRACOTTA : paint).defaultBlockState());
                BlockState top;
                if (i == 0 || i == 3) top = Blocks.IRON_TRAPDOOR.defaultBlockState();          // hood and trunk
                else if (i == 1) top = b.chance(x, y + 1, z, 82, 0.5) ? Blocks.GLASS_PANE.defaultBlockState() : AIR;   // windscreen
                else top = paint.defaultBlockState();                                           // cabin roof
                b.set(x, y + 1, z, top);
            }
    }

    /** A barricade across the street: sandbags (packed mud under mud brick slabs) over the road and curbs, a gap in one lane, fences on the sidewalks. */
    private void barricade(Builder b, int x, int[] sx) {
        int a = airAt(sx[x]);
        for (int z = -7; z <= 7; z++) {
            int az = Math.abs(z);
            if (z == 2 || z == 3) continue;
            if (az <= 4) {
                b.set(x, a, z, Blocks.PACKED_MUD.defaultBlockState());
                b.set(x, a + 1, z, Blocks.MUD_BRICK_SLAB.defaultBlockState());
            } else {
                b.set(x, a, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                b.set(x, a + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
            }
        }
    }

    // ---------------------------------------------------------------- urban ground

    /**
     * Inside a cluster the ground is town, not forest: drawn before the streets and buildings, over a strip
     * along local +x ({@link #ground(int, int, boolean)}), every dry column's top becomes paving: a sidewalk
     * band of concrete flags just past the street, then lots (parking asphalt, concrete yards, gravel and
     * cobble yards, by 8 x 8 lot), green only in cracks and in patches, under 30% of it. Every tree and
     * plant standing on it goes: no wild trees grow tall in town. The strip's sides and (by flag) its far
     * end fray out over 4 and 10 blocks, in broken patches rather than a line.
     */
    private static void ground(Builder b) {
        int v = b.variant, len = v & 0xFF, hw = (v >> 8) & 0x3F;
        boolean fray = (v & (1 << 14)) != 0;
        for (int x = 0; x < len; x++)
            for (int z = -hw; z <= hw; z++) {
                if (!b.columnInChunk(x, z)) continue;
                int az = Math.abs(z);
                double keep = Math.min(1, (hw - az + 0.5) / 4.0);
                if (fray) keep = Math.min(keep, (len - x - 0.5) / 10.0);
                double n = 0.6 * b.noise(Math.floorDiv(x, 2), 0, Math.floorDiv(z, 2), 120) + 0.4 * b.noise(x, 0, z, 120);
                if (n >= keep) continue;
                int g = b.ground(x, z);
                if (g < -14 || g > 30) continue;
                if (!b.get(x, g, z).getFluidState().isEmpty() || !b.get(x, g - 1, z).getFluidState().isEmpty()) continue;   // water stays water
                for (int y = g; y < g + 32; y++) {
                    BlockState s = b.get(x, y, z);
                    if (s.isAir()) continue;
                    if (s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.canBeReplaced() && s.getFluidState().isEmpty()) b.set(x, y, z, AIR);
                }
                BlockState top = urban(b, x, z, az);
                b.set(x, g - 1, z, top);
                if (top.is(Blocks.GRASS_BLOCK) && b.chance(x, 12, z, 130, 0.3)) b.set(x, g, z, Blocks.SHORT_GRASS.defaultBlockState());
                else if (top.is(Blocks.MOSS_BLOCK) && b.chance(x, 12, z, 130, 0.4)) b.set(x, g, z, Blocks.MOSS_CARPET.defaultBlockState());
            }
    }

    /**
     * The paving of town ground {@code az} from a street's center line: 8-12 a sidewalk band of concrete
     * flags, further out lots by 8 x 8 cell. Green patches (grass, moss) take about a fifth of it, and
     * cracks of earth, moss and grass a few percent more.
     */
    static BlockState urban(Builder b, int x, int z, int az) {
        // The sidewalk band: smooth stone flags with andesite joints every 4, and nothing else (no grass,
        // gravel, cobble or coarse dirt patchwork).
        if (az <= 12) return (Math.floorMod(x, 4) == 0 ? Blocks.ANDESITE : Blocks.SMOOTH_STONE).defaultBlockState();
        double patch = b.noise(Math.floorDiv(x, 3), 0, Math.floorDiv(z, 3), 121), crack = b.noise(x, 1, z, 122);
        if (patch < 0.18) return (b.noise(x, 2, z, 122) < 0.7 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK).defaultBlockState();
        if (crack < 0.05) return (b.noise(x, 3, z, 122) < 0.5 ? Blocks.COARSE_DIRT : Blocks.MOSS_BLOCK).defaultBlockState();
        double lot = b.noise(Math.floorDiv(x, 8), 5, Math.floorDiv(z, 8), 123), r = b.noise(x, 6, z, 123);
        if (lot < 0.4) return (r < 0.15 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.GRAY_CONCRETE).defaultBlockState();          // parking
        if (lot < 0.72) return (r < 0.6 ? Blocks.LIGHT_GRAY_CONCRETE : r < 0.85 ? Blocks.POLISHED_ANDESITE : Blocks.ANDESITE).defaultBlockState();  // yard
        return (r < 0.5 ? Blocks.GRAVEL : r < 0.8 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE).defaultBlockState();       // gravel yard
    }

    // ---------------------------------------------------------------- intersection

    /**
     * Two streets crossing at the origin, flat at its level: the asphalt cross where they meet (center
     * dashes only, no crosswalk stripes), curbed sidewalk corners, and a dead traffic signal over one arm.
     */
    private void intersection(Builder b) {
        Map<Long, Integer> cracks = cracks(b, -9, 9, 9, 4);
        for (int x = -HALF; x <= HALF; x++)
            for (int z = -HALF; z <= HALF; z++) {
                if (!b.columnInChunk(x, z)) continue;
                int ax = Math.abs(x), az = Math.abs(z), lo = Math.min(ax, az), hi = Math.max(ax, az);
                if (hi == HALF) { cutTrees(b, x, -2, z); continue; }
                b.clearAbove(x, 0, z, 20);
                // Asphalt where either street runs, curb and sidewalk round the four corners, verge beyond.
                column(b, x, z, lo <= 3 ? 1 : lo == 4 ? 4 : lo <= 7 ? 5 : 8, -1, false, false, x, cracks);
            }
        // A dead traffic signal on one corner: a post with its tuff head on top, nothing over the street.
        int q = (int) (b.noise(0, 0, 0, 79) * 4), sx = (q & 1) == 0 ? 1 : -1, sz = (q & 2) == 0 ? 1 : -1;
        int px = 5 * sx, pz = 5 * sz;
        b.set(px, 0, pz, Blocks.ANDESITE_WALL.defaultBlockState());
        for (int y = 1; y <= 3; y++) b.set(px, y, pz, Blocks.IRON_BARS.defaultBlockState());
        b.set(px, 4, pz, Blocks.TUFF.defaultBlockState());
        b.set(px, 5, pz, Blocks.TUFF.defaultBlockState());
        b.set(px, 6, pz, Blocks.ANDESITE_SLAB.defaultBlockState());
    }

    // ---------------------------------------------------------------- plaza

    /**
     * A small square at the head of a T-junction, local x 10 (the crossing's rim) to {@link #PLAZA_END} - 1 and z -9 to 9,
     * flat at the origin's level: paving in 3 x 3 tiles of two stones with a smooth stone border, crack
     * lines of moss and grass, a dry fountain basin in the middle, benches facing it and two trees.
     */
    private void plaza(Builder b) {
        int x0 = HALF, x1 = PLAZA_END - 1;
        Map<Long, Integer> cracks = cracks(b, x0, x1, 8, 5);
        double fx = (x0 + x1) / 2.0, fz = 0;
        for (int x = x0; x <= x1; x++)
            for (int z = -HALF; z <= HALF; z++) {
                if (!b.columnInChunk(x, z)) continue;
                if (Math.abs(z) == HALF) { cutTrees(b, x, -2, z); continue; }
                b.clearAbove(x, 0, z, 20);
                boolean border = Math.abs(z) == HALF - 1 || x == x1;
                BlockState top = border ? Blocks.SMOOTH_STONE.defaultBlockState()
                        : ((Math.floorDiv(x, 3) + Math.floorDiv(z, 3)) & 1) == 0 ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                        : Blocks.STONE_BRICKS.defaultBlockState();
                Integer crack = border ? null : cracks.get(key(x, z));
                BlockState cap = null;
                if (crack != null) {
                    top = crackBlock(b, x, z, crack);
                    if (top.is(Blocks.MOSS_BLOCK) && b.chance(x, 5, z, 75, 0.5)) cap = Blocks.MOSS_CARPET.defaultBlockState();
                    else if (top.is(Blocks.GRASS_BLOCK) && b.chance(x, 5, z, 75, 0.6)) cap = Blocks.SHORT_GRASS.defaultBlockState();
                } else if (top.is(Blocks.STONE_BRICKS) && b.chance(x, 0, z, 83, 0.25)) top = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                b.set(x, -1, z, top);
                if (cap != null) b.set(x, 0, z, cap);
                b.foundation(x, -1, z, Blocks.STONE.defaultBlockState());
                // The fountain: a round stone-brick rim 7 across, its bowl dry earth and moss, a pedestal in the middle.
                double dd = Math.hypot(x - fx, z - fz);
                if (dd < 3.5 && dd >= 2.5) b.set(x, 0, z, Blocks.STONE_BRICKS.defaultBlockState());
                else if (dd < 2.5) {
                    b.set(x, -1, z, (b.chance(x, -1, z, 84, 0.5) ? Blocks.MOSS_BLOCK : Blocks.COARSE_DIRT).defaultBlockState());
                    b.set(x, 0, z, AIR);
                    if (dd < 0.8) for (int y = 0; y <= 2; y++)
                        b.set(x, y, z, (y == 2 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState());
                }
            }
        // Benches facing the fountain, and two trees on the far corners.
        for (int dx : new int[]{-2, 2}) {
            int bx = (int) Math.round(fx) + dx;
            b.set(bx, 0, -6, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
            b.set(bx, 0, 6, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
        }
        int[] flat = new int[PLAZA_END + 4];                // the surface is flat: half-block 0, top at -1
        for (int z : new int[]{-6, 6}) streetTree(b, x0 + 2, z, flat, false);
    }

    // ---------------------------------------------------------------- forecourt

    /** P2: a parking forecourt, flat at the piece's own height: four bays nosed in toward a back curb. */
    private void forecourt(Builder b) {
        for (int x = 0; x < 12; x++)
            for (int z = 0; z < 8; z++) {
                b.clearAbove(x, 0, z, 12);
                double crack = b.noise(x / 3, 0, z / 3, 90);
                BlockState top;
                if (z == 7) top = Blocks.SMOOTH_STONE.defaultBlockState();                     // back curb
                else if (crack < 0.12 && (x + z) % 2 == 0) top = Blocks.COARSE_DIRT.defaultBlockState();
                else if (z >= 2 && x % 3 == 0) top = Blocks.WHITE_CONCRETE.defaultBlockState();   // bay lines
                else top = (b.noise(x / 4, 1, z / 4, 91) > 0.85 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.GRAY_CONCRETE).defaultBlockState();
                b.set(x, -1, z, top);
                b.foundation(x, -1, z, Blocks.STONE.defaultBlockState());
                if (z == 7) b.set(x, 0, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
            }
        // One or two wrecks left in their bays.
        int first = (int) (b.noise(0, 0, 0, 92) * 4);
        wreck(b, 3 * first + 1, 0, 2, false);
        if (b.noise(0, 0, 0, 93) < 0.5) wreck(b, 3 * ((first + 2) % 4) + 1, 0, 2, false);
        // A dead lamp on the back curb.
        b.set(11, 1, 7, Blocks.ANDESITE_WALL.defaultBlockState());
        for (int y = 2; y <= 5; y++) b.set(11, y, 7, Blocks.IRON_BARS.defaultBlockState());
        b.set(10, 5, 7, Blocks.IRON_BARS.defaultBlockState());
    }
}

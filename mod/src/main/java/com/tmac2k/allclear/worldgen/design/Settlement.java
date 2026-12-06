package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.block.LightStripBlock;
import com.tmac2k.allclear.block.StillBannerBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The Facsimile settlement (A2.1-A2.9): a white-walled town in warm white and faded powder blue, a
 * diluted copy of STEWARD's colors. Local frame shared by all its pieces: the town is centered on
 * (0, 0), the walls run at +/-{@value #R}, the gate is in the south wall (+z) and the boulevard runs
 * north from it to the hall.
 */
public final class Settlement {
    /** Half-size of the walled square. */
    public static final int R = 36, WALL_H = 10;

    static final BlockState WHITE = Blocks.WHITE_CONCRETE.defaultBlockState();
    static final BlockState TRIM = Blocks.CALCITE.defaultBlockState();
    static final BlockState QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    /**
     * The town's one blue: the custom powder-blue plaster (texture average about #8FAFD5). Every vanilla
     * candidate is wrong: light-blue concrete (#2489C7), concrete powder (#4AB5D5), wool (#3AAFD9) and
     * glazed terracotta (#5FA5D1) are all STEWARD's saturated cyan, and light-blue terracotta (#716D8A)
     * renders dusty mauve. The plaster is tuned a step deeper and cooler than a pastel so that warm
     * sunlight under shaders leaves it reading powder blue, not sand.
     */
    static final BlockState BLUE = ModBlocks.POWDER_BLUE_PLASTER.get().defaultBlockState();
    /** The gate's blue: single straight plaster bands on white (hems, pylon and lintel bands, reveal stripes). */
    static final BlockState GATE_BLUE = BLUE;
    /** The town's one powder-blue accent band (wall, hall, tower frieze), the same as the gate's. */
    static final BlockState BAND = BLUE;
    /**
     * The outside's blue: the deeper powder plaster (about #6F93C2). From the approach the pale plaster
     * washed out to grey-lavender on the white, so every band seen from outside the wall (the curtain's
     * two-course band, the pilaster caps, the gate lintel and canopy fascia, the pylon and tower friezes
     * and their corner pilasters) is this one; the houses inside keep the paler {@link #BLUE}.
     */
    static final BlockState DEEP = ModBlocks.POWDER_BLUE_PLASTER_DEEP.get().defaultBlockState();
    /** The houses' parapet and floor bands: powder blue, one course. */
    static final BlockState HOUSE_BAND = BLUE;
    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** The graphite shadow seam at floor lines: one dark course that gives the white volumes an edge. */
    static final BlockState SEAM = Blocks.GRAY_CONCRETE.defaultBlockState();
    /** Spacing of every path light in town, so the night routes share one rhythm. */
    static final int LIGHT_STEP = 6;

    private Settlement() {}

    static BlockState strip(Direction facing, boolean across) {
        return ModBlocks.LIGHT_STRIPS.get("warm_white").get().defaultBlockState()
                .setValue(LightStripBlock.FACING, facing).setValue(LightStripBlock.ACROSS, across);
    }

    static BlockState banner(Direction facing) {
        return ModBlocks.STILL_BANNER.get().defaultBlockState().setValue(StillBannerBlock.FACING, facing);
    }

    // ================================================================ S1 ground

    /** Levels the town: clears everything above the floor, fills below, lawns and the white boulevard. */
    public static final class Ground implements Design {
        @Override
        public void build(Builder b) {
            for (int x = -R - 3; x <= R + 3; x++)
                for (int z = -R - 3; z <= R + 3; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    boolean inside = Math.abs(x) < R && Math.abs(z) < R;
                    b.clearAbove(x, 0, z, 34);
                    b.set(x, -1, z, inside ? lawnOrPath(b, x, z) : Blocks.GRASS_BLOCK.defaultBlockState());
                    b.set(x, -2, z, Blocks.DIRT.defaultBlockState());
                    b.foundation(x, -2, z, Blocks.STONE.defaultBlockState());
                    // An apron of path outside the gate.
                    if (z >= R && z <= R + 3 && Math.abs(x) <= 4) b.set(x, -1, z, Blocks.SMOOTH_STONE.defaultBlockState());
                    if (inside) pathLight(b, x, z);
                }
            int[] grade = null;
            // The gate cut: a 9x7 paved forecourt on a level landing, and stepped retaining walls round it.
            if (anyColumn(b, -CUT_X, R + 4, CUT_X, CUT_Z)) {
                grade = roadGrade(b);
                gateCut(b, grade);
            }
            // The approach: a 7-wide pale road running {@value #ROAD} blocks out from the forecourt down over the
            // land, the scrub cleared off it, so the town is seen and reached head on, up through the ruins.
            // P3: it is graded, not draped: its surface (in half blocks) never rises or falls more than a
            // slab per block, and a continuous smooth-stone kerb runs half a block proud of it either side.
            for (int z = LAND_Z + 1; z <= R + ROAD; z++)
                for (int x = -3; x <= 3; x++) {
                    if (!b.columnInChunk(x, z)) continue;
                    if (grade == null) grade = roadGrade(b);
                    int hh = grade[z - R - 4], y = Math.floorDiv(hh, 2);
                    boolean half = (hh & 1) == 1, kerb = Math.abs(x) == 3;
                    b.clearAbove(x, y, z, 14);
                    b.set(x, y - 1, z, Blocks.SMOOTH_STONE.defaultBlockState());
                    b.foundation(x, y - 1, z, Blocks.STONE.defaultBlockState());
                    if (half) b.set(x, y, z, kerb ? SLAB_DOUBLE : SLAB);
                    else if (kerb) b.set(x, y, z, SLAB);
                    // Flush warm dashes along both kerbs, on the town's one rhythm of six: on the kerb where
                    // its top is a full block, else in the paving just inside it.
                    if (Math.floorMod(z, LIGHT_STEP) == 0) {
                        if (half && kerb) b.set(x, y + 1, z, strip(Direction.UP, false));
                        else if (!half && Math.abs(x) == 2) b.set(x, y, z, strip(Direction.UP, false));
                    }
                }
            // The land either side of the road: a mown verge by the wall, then the old amber town's ground.
            fieldGround(b);
            approachRuins(b);
            // A2.1: four still banners on pale posts out on the approach, two a side, eight apart (R + 45
            // and R + 53, so from the approach camera they stand at the edges of the frame and the gate
            // is clear between them): a single calcite column {@value #POST_X} off the centre line (two
            // clear blocks of verge between it and the kerb), four high under a deep-blue cap, five in
            // all. One banner hangs on the post's south face (+z, square to whoever walks
            // up), its rod just under the cap, a low clump of leaves at the post's outer foot. Not one moves.
            for (int z : new int[]{R + 45, R + 53})
                for (int s : new int[]{-1, 1}) {
                    int px = POST_X * s;
                    if (!anyColumn(b, Math.min(px, px + s), z - 1, Math.max(px, px + s), z + 1)) continue;
                    if (grade == null) grade = roadGrade(b);
                    int y = roadY(grade, z);
                    for (int xx : new int[]{px, px + s})
                        for (int zz = z - 1; zz <= z + 1; zz++) {
                            if (!b.columnInChunk(xx, zz)) continue;
                            b.clearAbove(xx, y, zz, 10);
                            b.set(xx, y - 1, zz, Blocks.GRASS_BLOCK.defaultBlockState());
                            b.foundation(xx, y - 1, zz, Blocks.DIRT.defaultBlockState());
                        }
                    b.set(px, y - 1, z, TRIM);
                    b.foundation(px, y - 1, z, Blocks.STONE.defaultBlockState());
                    for (int yy = y; yy <= y + 3; yy++) b.set(px, yy, z, TRIM);
                    b.set(px, y + 4, z, DEEP);
                    b.set(px, y + 3, z + 1, banner(Direction.SOUTH));
                    b.set(px + s, y, z, leaves(Blocks.OAK_LEAVES));
                    b.set(px + s, y, z - 1, leaves(Blocks.OAK_LEAVES));
                    b.set(px + s, y + 1, z, leaves(Blocks.OAK_LEAVES));
                }
            // Mirrored welcome on the landing either side of the forecourt: a planter with a bench against
            // the paving, a cypress beyond, and a warm lantern bollard at each outer corner of the paving.
            // (The pylons' eye-height banner piers stand at x 5..7 on R + 4, so the bench sits behind them.)
            for (int s : new int[]{-1, 1}) {
                planter(b, 7 * s, R + 6);
                bench(b, 5 * s, R + 7, mx(Direction.EAST, s));
                cypress(b, 9 * s, R + 9);
                bollard(b, 4 * s, R + 4);
                bollard(b, 5 * s, R + 9);
            }
            // S4: a welcoming party. Four stand in one straight line on the paved apron three blocks out
            // from the gate's outer face (the hangings and piers at R + 4), on block columns -3, -1, 1, 3
            // about the gate's centre column, all facing down the road (+z, outward: the road runs from
            // R + 4 to R + ROAD) at whoever comes up it, and held on their marks. Two more wait in the
            // passage (see Wall.gatehouse); nobody stands off the paving, behind a hedge or planter.
            for (double x : new double[]{-2.5, -0.5, 1.5, 3.5}) greeter(b, x, R + 7.5);
        }

        /** The gate cut: everything within about 12 blocks of the gate. Columns are local x, z. */
        static final int CUT_X = 20, CUT_Z = R + 18;
        /** The level landing outside the gate (|x| <= LAND_X, z <= LAND_Z), the 9x7 forecourt paved in its middle. */
        static final int LAND_X = 10, LAND_Z = R + 10;

        static boolean anyColumn(Builder b, int x0, int z0, int x1, int z1) {
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) if (b.columnInChunk(x, z)) return true;
            return false;
        }

        /** Walk level of the land as generated (before anything is built): the same from every chunk. */
        static int natural(Builder b, int x, int z) {
            var level = b.level();
            var source = level.getLevel().getChunkSource();
            net.minecraft.core.BlockPos p = b.world(x, 0, z);
            return source.getGenerator().getBaseHeight(p.getX(), p.getZ(),
                    net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState())
                    - b.world(0, 0, 0).getY();
        }

        static int roadY(int[] grade, int z) {
            return Math.floorDiv(grade[z - R - 4], 2);
        }

        /** The town's own strip outside the wall, or the landing: level with the town floor. */
        private static boolean landing(int x, int z) {
            return z <= R + 3 || (Math.abs(x) <= LAND_X && z <= LAND_Z);
        }

        /** Columns the gate cut rebuilds: the landing and the terraces, not the road (|x| <= 3) or the town strip. */
        private static boolean cutColumn(int x, int z) {
            int ax = Math.abs(x);
            return z >= R + 4 && z <= CUT_Z && ax <= CUT_X && !(ax <= 3 && z > LAND_Z);
        }

        /**
         * The walk level the gate cut gives a column: 0 on the landing, the road's level on the road and its
         * verge, and on the terraces the land's own level held within a cap that grows two blocks for every
         * three out from the landing or the road, rounded to even steps, so the land comes down to the gate
         * in clean two-block terraces. Outside the cut, the land as generated.
         */
        private static int cutLevel(Builder b, int x, int z, int[] grade) {
            if (landing(x, z)) return 0;
            int ax = Math.abs(x);
            if (z > LAND_Z && ax <= 4) return roadY(grade, z);
            int n = natural(b, x, z);
            if (ax > CUT_X || z > CUT_Z) return n;
            int d = Math.max(Math.max(0, ax - LAND_X), Math.max(0, z - LAND_Z)), base = 0;
            if (z > LAND_Z && ax - 4 < d) {
                base = roadY(grade, z);
                d = ax - 4;
            }
            int cap = 2 * ((d + 2) / 3);
            int v = Math.max(-cap, Math.min(cap, n - base));
            v = v >= 0 ? (v + 1) / 2 * 2 : -((-v + 1) / 2 * 2);
            return base + Math.max(-cap, Math.min(cap, v));
        }

        /**
         * No raw cut faces near the gate: every column of the landing and the terraces is levelled to its
         * {@link #cutLevel}; where a column stands above a neighbour its face is a stone-brick retaining wall
         * down to the lower ground under a smooth quartz cap, and a clipped hedge runs on the terrace just
         * behind each cap. The forecourt (|x| <= 4, R+4..R+10) is paved and quartz-bordered. Every level comes
         * from the generator's height, so each chunk draws its share the same way.
         */
        private static void gateCut(Builder b, int[] grade) {
            int x0 = -CUT_X - 1, z0 = R + 3, nx = 2 * CUT_X + 3, nz = CUT_Z + 2 - z0;
            int[][] s = new int[nx][nz];
            for (int i = 0; i < nx; i++)
                for (int j = 0; j < nz; j++) s[i][j] = cutLevel(b, x0 + i, z0 + j, grade);
            int[][] low = new int[nx][nz];
            boolean[][] wall = new boolean[nx][nz];
            for (int i = 1; i < nx - 1; i++)
                for (int j = 1; j < nz - 1; j++) {
                    low[i][j] = Math.min(Math.min(s[i - 1][j], s[i + 1][j]), Math.min(s[i][j - 1], s[i][j + 1]));
                    wall[i][j] = cutColumn(x0 + i, z0 + j) && low[i][j] < s[i][j];
                }
            for (int i = 1; i < nx - 1; i++)
                for (int j = 1; j < nz - 1; j++) {
                    int x = x0 + i, z = z0 + j, t = s[i][j];
                    if (!cutColumn(x, z) || !b.columnInChunk(x, z)) continue;
                    boolean pave = Math.abs(x) <= 4 && z <= LAND_Z;
                    b.clearAbove(x, t, z, 26);
                    if (wall[i][j]) {
                        b.set(x, t - 1, z, QUARTZ);
                        for (int y = t - 2; y >= low[i][j] - 1; y--) b.set(x, y, z, Blocks.STONE_BRICKS.defaultBlockState());
                        b.foundation(x, Math.min(t - 1, low[i][j] - 1), z, Blocks.STONE.defaultBlockState());
                        continue;
                    }
                    BlockState top = pave ? (Math.abs(x) == 4 || z == LAND_Z ? QUARTZ : Blocks.SMOOTH_STONE.defaultBlockState())
                            : Blocks.GRASS_BLOCK.defaultBlockState();
                    b.set(x, t - 1, z, top);
                    b.set(x, t - 2, z, Blocks.DIRT.defaultBlockState());
                    b.foundation(x, t - 2, z, Blocks.STONE.defaultBlockState());
                    if (landing(x, z) || Math.abs(x) <= 4) continue;
                    boolean behindCap = wall[i - 1][j] && s[i - 1][j] == t || wall[i + 1][j] && s[i + 1][j] == t
                            || wall[i][j - 1] && s[i][j - 1] == t || wall[i][j + 1] && s[i][j + 1] == t;
                    if (behindCap) b.set(x, t, z, leaves(Blocks.OAK_LEAVES));
                }
        }

        /**
         * The land beside the road outside the cut, to the edge of the ground piece. A clean grass verge six
         * blocks wide runs either side of the road (|x| 4..9) all the way down, nothing growing on it. Past
         * it, from 19 blocks out from the wall the old town's ground breaks through: coarse dirt and
         * podzol in broad patches, with dead bushes, thickening to about six columns in ten by 25 blocks out
         * and holding to the end of the piece (R + 70); it fades in over the first few blocks off the verge
         * so the road keeps a calm green margin. Each column reads only its own ground.
         */
        private static void fieldGround(Builder b) {
            for (int z = R + 4; z <= R + 70; z++)
                for (int x = -R - 3; x <= R + 3; x++) {
                    int ax = Math.abs(x);
                    if (ax <= 3 || cutColumn(x, z) || !b.columnInChunk(x, z)) continue;
                    int dz = z - R;
                    boolean verge = ax <= 9;
                    double p = dz < 19 ? 0 : dz < 25 ? 0.6 * (dz - 19) / 6 : 0.6;
                    p *= Math.min(1, Math.max(0, (ax - 9) / 6.0));
                    int cx = Math.floorDiv(x, 3), cz = Math.floorDiv(z, 3);
                    boolean patch = !verge && p > 0 && (b.noise(cx, 0, cz, 301) < p * 0.75
                            || b.noise(Math.floorDiv(x + 1, 3), 1, Math.floorDiv(z + 2, 3), 302) < p * 0.45);
                    if (!verge && !patch && dz > 24) continue;
                    int g = b.ground(x, z);
                    if (!b.get(x, g, z).getFluidState().isEmpty() || !b.get(x, g - 1, z).getFluidState().isEmpty()) continue;
                    for (int y = g; y <= g + 1; y++) {
                        BlockState here = b.get(x, y, z);
                        if (!here.isAir() && here.canBeReplaced()) b.set(x, y, z, AIR);
                    }
                    if (verge) {
                        b.set(x, g - 1, z, Blocks.GRASS_BLOCK.defaultBlockState());
                        continue;
                    }
                    if (!patch) continue;
                    // Coarse dirt and podzol, a column of orange terracotta here and there (about one in
                    // sixteen): the orange belongs to the ruins themselves, not the ground under them.
                    Block main = b.pick(cx, 0, cz, 305, Blocks.COARSE_DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL);
                    Block ground = b.chance(x, 0, z, 303, 0.06) ? Blocks.ORANGE_TERRACOTTA
                            : b.chance(x, 0, z, 304, 0.15) ? (main == Blocks.PODZOL ? Blocks.COARSE_DIRT : Blocks.PODZOL) : main;
                    b.set(x, g - 1, z, ground.defaultBlockState());
                    if (b.chance(x, g, z, 306, 0.04)) b.set(x, g, z, Blocks.DEAD_BUSH.defaultBlockState());
                }
        }

        /** How far the approach road runs out from the gate (the ground piece reaches z = R + 70). */
        static final int ROAD = 68;

        private static final BlockState SLAB = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
        private static final BlockState SLAB_DOUBLE = SLAB.setValue(SlabBlock.TYPE, SlabType.DOUBLE);

        /**
         * The road's walking surface, in half blocks above the town floor, for z = R + 4 .. R + ROAD. Level
         * with the forecourt to R + 10, then following the land's noise height down the centre line (a
         * five-block running mean, from the generator, so it is the same in every chunk and doesn't see
         * anything already built), limited to one half block of change per block.
         */
        private static int[] roadGrade(Builder b) {
            int n = ROAD - 3;
            var level = b.level();
            var source = level.getLevel().getChunkSource();
            var gen = source.getGenerator();
            var rs = source.randomState();
            int oy = b.world(0, 0, 0).getY();
            int[] raw = new int[n + 4];
            for (int i = 0; i < raw.length; i++) {
                net.minecraft.core.BlockPos p = b.world(0, 0, R + 2 + i);
                raw[i] = gen.getBaseHeight(p.getX(), p.getZ(), net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, rs) - oy;
            }
            int[] out = new int[n];
            int prev = 0;
            for (int i = 0; i < n; i++) {
                int target = 0;
                if (R + 4 + i > LAND_Z) {
                    int sum = 0;
                    for (int k = 0; k < 5; k++) sum += raw[i + k];
                    target = Math.round(sum * 2f / 5f);
                }
                prev = Math.max(prev - 1, Math.min(prev + 1, target));
                out[i] = prev;
            }
            return out;
        }

        /** The approach posts stand this far either side of the centre line: two clear blocks of verge past the kerb (x 3). */
        static final int POST_X = 6;

        /**
         * The old town that was here before: three ruined houses out in the field, every one more than 20
         * blocks off the road's centre line, so the road runs up between clean verges and the ruins frame it
         * from the sides. Each is a cluster round one tall silhouette: a 2-thick front wall 8 long, broadside
         * to the road (a gable end peaking 8 high, or a broken eaves wall with a 9-high brick chimney stack
         * standing in the house behind it), a 2-thick side wall running back from its outer end and falling
         * away, and a low back stump; window holes go right through the walls, and rubble lies fallen round
         * and inside them on a floor of coarse dirt. The walls are orange terracotta render banded with
         * white-terracotta courses, the cracked stone-brick core showing at the footing, round the windows
         * and where the render fell. Each row is {x of the silhouette wall's road end, z of its outer face
         * past the wall, 0 gable or 1 chimney, 1 if turned}; the house runs out from the road and back toward
         * the wall. The near-left house is turned so its gable faces the road and the field camera.
         * Every wall stands on the land's generated height under its footprint and every shape comes from
         * fixed noise, so each chunk draws its share the same way.
         */
        private static final int[][] RUINS = {{-22, 30, 0, 1}, {26, 26, 1, 0}, {-24, 62, 0, 0}};

        /**
         * A ruin house's plan, in k (along its silhouette wall, 0 at the road end) and d (depth from that
         * wall's outer face). Normally the silhouette wall is the front, along x, facing +z down the road; a
         * turned house (row[3] == 1) has it on the end facing the road instead, so it is seen broadside from
         * across the field as well as from the road.
         */
        private static int ruinX(int[] row, int k, int d) {
            int s = Integer.signum(row[0]);
            return row[0] + s * (row[3] == 1 ? d : k);
        }

        private static int ruinZ(int[] row, int k, int d) {
            return R + row[1] - (row[3] == 1 ? k : d);
        }

        private static void approachRuins(Builder b) {
            for (int n = 0; n < RUINS.length; n++) {
                int[] row = RUINS[n];
                boolean gable = row[2] == 0;
                int order = n % 3;
                int xa = ruinX(row, -3, -3), xb = ruinX(row, 10, 12), za = ruinZ(row, -3, -3), zb = ruinZ(row, 10, 12);
                if (!anyColumn(b, Math.min(xa, xb), Math.min(za, zb), Math.max(xa, xb), Math.max(za, zb))) continue;
                int base = Integer.MAX_VALUE;
                for (int[] c : new int[][]{{0, 0}, {7, 0}, {0, 9}, {7, 9}}) base = Math.min(base, natural(b, ruinX(row, c[0], c[1]), ruinZ(row, c[0], c[1])));
                // First the ground: a coarse-dirt floor inside, rubble fallen in and round the walls.
                for (int k = -2; k <= 9; k++)
                    for (int d = -3; d <= 11; d++) {
                        int x = ruinX(row, k, d), z = ruinZ(row, k, d);
                        if (!b.columnInChunk(x, z)) continue;
                        int g = b.ground(x, z);
                        if (!b.get(x, g - 1, z).getFluidState().isEmpty()) continue;
                        boolean inside = k >= 0 && k <= 7 && d >= 0 && d <= 9;
                        if (inside) b.set(x, g - 1, z, (b.chance(x, 1, z, 232, 0.3) ? Blocks.PODZOL : Blocks.COARSE_DIRT).defaultBlockState());
                        if (!b.chance(x, 0, z, 224, inside ? 0.24 : 0.12)) continue;
                        BlockState here = b.get(x, g, z);
                        if (!here.isAir() && here.canBeReplaced()) b.set(x, g, z, AIR);
                        b.soft(x, g, z, b.pick(x, 0, z, 226, Blocks.GRANITE, Blocks.BROWN_TERRACOTTA, Blocks.GRANITE_SLAB,
                                Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICK_SLAB, Blocks.ORANGE_TERRACOTTA).defaultBlockState());
                    }
                // The silhouette wall: a gable end (5 at the eaves, 8 at the ridge, one eave crumbled on some),
                // or a broken eaves wall falling off along its length with a bite out of it. Two windows
                // through it, and a slot under the gable's ridge.
                int[] front = new int[8];
                boolean crumbled = b.chance(n, 0, 0, 231, 0.5);
                for (int k = 0; k < 8; k++)
                    front[k] = gable ? 5 + Math.min(k, 7 - k) : 6 - Math.round(k * 2 / 7f) - (k == 4 ? 2 : 0);
                if (gable && crumbled) { front[0] -= 2; front[1] -= 1; }
                for (int k = 0; k < 8; k++) {
                    boolean window = k == 2 || k == 5, slot = gable && (k == 3 || k == 4);
                    for (int d = 0; d <= 1; d++)
                        ruinColumn(b, ruinX(row, k, d), ruinZ(row, k, d), base, front[k], order,
                                window ? 2 : slot ? 5 : -1, window ? 3 : slot ? 5 : -1);
                }
                // The side wall back from the far end, falling away, a window through it.
                int[] side = gable ? new int[]{6, 5, 5, 4, 3, 2} : new int[]{5, 5, 4, 3, 3, 2};
                for (int j = 0; j < side.length; j++)
                    for (int k = 6; k <= 7; k++)
                        ruinColumn(b, ruinX(row, k, 2 + j), ruinZ(row, k, 2 + j), base, side[j], order, j == 2 ? 2 : -1, j == 2 ? 3 : -1);
                // The back wall's stump.
                for (int k = 2; k <= 5; k++)
                    for (int d = 8; d <= 9; d++)
                        ruinColumn(b, ruinX(row, k, d), ruinZ(row, k, d), base, 2 + (b.chance(n, k, 0, 233, 0.5) ? 1 : 0), order, -1, -1);
                if (!gable)
                    chimney(b, Math.min(ruinX(row, 3, 3), ruinX(row, 4, 4)), Math.min(ruinZ(row, 3, 3), ruinZ(row, 4, 4)), 9);
            }
        }

        /**
         * One column of a ruin wall h high from base: a cracked stone-brick footing, then orange render banded
         * with white courses, the core showing in patches; a hole from y lo to hi (none when lo < 0) framed by
         * the core above and below. Plants in the wall line above it are cleared.
         */
        private static void ruinColumn(Builder b, int x, int z, int base, int h, int order, int lo, int hi) {
            if (!b.columnInChunk(x, z)) return;
            b.foundation(x, base, z, Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 0; y < h; y++) {
                if (lo >= 0 && y >= lo && y <= hi) { b.set(x, base + y, z, AIR); continue; }
                boolean core = y == 0 || lo >= 0 && (y == lo - 1 || y == hi + 1)
                        || b.noise(Math.floorDiv(x, 2), Math.floorDiv(y, 2), Math.floorDiv(z, 2), 229) < 0.2;
                b.set(x, base + y, z, core ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : band(order, y));
            }
            for (int y = h; y < h + 2; y++) {
                BlockState here = b.get(x, base + y, z);
                if (!here.isAir() && here.canBeReplaced()) b.set(x, base + y, z, AIR);
            }
        }

        /**
         * The course at height y of a ruin wall: orange terracotta render with a single course of white
         * terracotta every third row (the band's phase set per wall), one material right across the wall.
         */
        private static BlockState band(int order, int y) {
            return (Math.floorMod(y + order, 3) == 2 ? Blocks.WHITE_TERRACOTTA : Blocks.ORANGE_TERRACOTTA).defaultBlockState();
        }

        /**
         * A 2x2 brick chimney stack h high, seated on the land's generated height (the same from every
         * chunk), a white-terracotta band two courses under its top, its crown broken: one corner a
         * course short and a brick slab on the opposite one.
         */
        private static void chimney(Builder b, int x0, int z0, int h) {
            if (!anyColumn(b, x0, z0, x0 + 1, z0 + 1)) return;
            int g = Integer.MAX_VALUE;
            for (int dx = 0; dx <= 1; dx++)
                for (int dz = 0; dz <= 1; dz++) g = Math.min(g, natural(b, x0 + dx, z0 + dz));
            for (int dx = 0; dx <= 1; dx++)
                for (int dz = 0; dz <= 1; dz++) {
                    int x = x0 + dx, z = z0 + dz;
                    if (!b.columnInChunk(x, z)) continue;
                    int top = h - (dx == 0 && dz == 1 ? 1 : 0);
                    b.foundation(x, g, z, Blocks.STONE_BRICKS.defaultBlockState());
                    for (int y = 0; y < top; y++)
                        b.set(x, g + y, z, y == h - 3 ? Blocks.WHITE_TERRACOTTA.defaultBlockState()
                                : y == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.BRICKS.defaultBlockState());
                    if (dx == 1 && dz == 0) b.set(x, g + top, z, Blocks.BRICK_SLAB.defaultBlockState());
                    else b.set(x, g + top, z, AIR);
                }
        }

        /**
         * Night paths: warm-white strips laid flush in the paving every {@value #LIGHT_STEP} blocks, along
         * the centre of the ring road and the cross streets, so every way through town reads after dark.
         * The boulevard has its own kerb lamps and azaleas (in {@link Gardens}) on the same spacing.
         */
        static void pathLight(Builder b, int x, int z) {
            int ax = Math.abs(x), az = Math.abs(z), ring = R - 2;
            if (z > 0 && ax <= 4) return;                                           // the boulevard and gate
            boolean ns = az == ring && ax <= ring, ew = ax == ring && az <= ring;
            if (ns && Math.floorMod(x, LIGHT_STEP) == 0) b.set(x, 0, z, strip(Direction.UP, true));
            else if (ew && Math.floorMod(z, LIGHT_STEP) == 0) b.set(x, 0, z, strip(Direction.UP, false));
            else if ((z == 4 || z == 18) && ax > 6 && ax < R - 4 && Math.floorMod(x, LIGHT_STEP) == 0)
                b.set(x, 0, z, strip(Direction.UP, true));
        }

        static BlockState lawnOrPath(Builder b, int x, int z) {
            if (Math.abs(x) <= 3 && z > -20) return Math.abs(x) == 3 ? TRIM : QUARTZ;           // boulevard
            if (z >= -20 && z <= -17 && Math.abs(x) <= 14) return QUARTZ;                        // plaza before the hall
            if (Math.abs(x) >= R - 4 || Math.abs(z) >= R - 4) return Blocks.SMOOTH_STONE.defaultBlockState();  // ring road
            if ((z == 4 || z == 18) && Math.abs(x) < R - 4) return Blocks.SMOOTH_STONE.defaultBlockState();  // cross streets
            return Blocks.GRASS_BLOCK.defaultBlockState();
        }
    }

    // ================================================================ S1 walls and gate

    /** The white curtain wall with pilasters, light strips and banners, and the towered south gate. */
    public static final class Wall implements Design {
        @Override
        public void build(Builder b) {
            for (int i = -R; i <= R; i++)
                for (int side = 0; side < 4; side++) {
                    int x = switch (side) { case 0 -> i; case 1 -> i; case 2 -> -R; default -> R; };
                    int z = switch (side) { case 0 -> -R; case 1 -> R; case 2 -> i; default -> i; };
                    if (!b.columnInChunk(x, z)) continue;
                    boolean gate = side == 1 && Math.abs(i) <= 2;
                    wallColumn(b, x, z, side, i, gate);
                }
            gatehouse(b);
        }

        /** Outward direction of each side: north, south, west, east. */
        static Direction out(int side) {
            return switch (side) { case 0 -> Direction.NORTH; case 1 -> Direction.SOUTH; case 2 -> Direction.WEST; default -> Direction.EAST; };
        }

        private void wallColumn(Builder b, int x, int z, int side, int i, boolean gate) {
            Direction out = out(side);
            int ix = x - out.getStepX(), iz = z - out.getStepZ();          // inner skin
            for (int y = 0; y <= WALL_H; y++) {
                if (gate && y <= 7) continue;
                // A plinth, white curtain, a two-course deep-blue band under the top course, a calcite cap.
                b.set(x, y, z, y == WALL_H || y == 0 ? TRIM : y == WALL_H - 2 || y == WALL_H - 3 ? DEEP : y == 1 ? Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState() : WHITE);
                b.set(ix, y, iz, TRIM);
            }
            b.foundation(x, 0, z, Blocks.STONE.defaultBlockState());
            // Walkway and a continuous modern parapet (no crenels: a planned town, not a castle).
            b.set(ix - out.getStepX(), WALL_H, iz - out.getStepZ(), QUARTZ.getBlock().defaultBlockState());
            b.set(x, WALL_H + 1, z, QUARTZ);
            if (gate) return;
            // Pilasters every 8 with a vertical warm-white strip; a banner between each pair (A2.1). Each
            // pilaster ends in a powder-blue cap that rises through the coping, so the long white wall
            // breaks into bays on the skyline.
            int ox = x + out.getStepX(), oz = z + out.getStepZ();
            // The south face either side of the gate, seen from the approach, carries just four still banners,
            // at i = +/-14 and +/-28, between the pilasters.
            boolean gateFace = side == 1;
            if (Math.floorMod(i, 8) == 0 && Math.abs(i) < R) {
                for (int y = 0; y < WALL_H; y++) b.set(ox, y, oz, TRIM);
                b.set(ox, WALL_H, oz, DEEP);
                b.set(ox, WALL_H + 1, oz, DEEP);
                b.set(x, WALL_H + 1, z, DEEP);
                int sx = ox + out.getStepX(), sz = oz + out.getStepZ();
                for (int y = 2; y <= WALL_H - 2; y++) b.set(sx, y, sz, strip(out, false));
                // The inside face gets strips too.
                int jx = ix - out.getStepX(), jz = iz - out.getStepZ();
                for (int y = 2; y <= WALL_H - 3; y++) b.set(jx, y, jz, strip(out.getOpposite(), false));
            } else if (gateFace ? Math.abs(i) == 14 || Math.abs(i) == 28 : Math.floorMod(i, 8) == 4 && Math.abs(i) < R - 2) {
                b.set(ox, WALL_H - 1, oz, banner(out));
            }
        }

        /** Two monumental pylons flanking the gate, each with a banner and a powder-blue inset, and a lit arch (A2.2). */
        private void gatehouse(Builder b) {
            int top = WALL_H + 5;
            for (int tx : new int[]{-6, 6}) {
                for (int x = tx - 3; x <= tx + 3; x++)
                    for (int z = R - 3; z <= R + 3; z++) {
                        if (!b.columnInChunk(x, z)) continue;
                        boolean edge = Math.abs(x - tx) == 3 || Math.abs(z - R) == 3;
                        boolean corner = Math.abs(x - tx) == 3 && Math.abs(z - R) == 3;
                        b.foundation(x, 0, z, Blocks.STONE.defaultBlockState());
                        for (int y = 0; y <= top; y++) {
                            if (edge || y == 0 || y == top)
                                // A deep-blue frieze two courses tall under the cornice, all the way round, and a
                                // full-height deep-blue pilaster up each corner.
                                b.set(x, y, z, y == top ? TRIM : y == 0 ? SEAM : y == 1 && !corner ? Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState()
                                        : edge && (y == top - 1 || y == top - 2) || corner && y < top ? DEEP : WHITE);
                            else b.set(x, y, z, AIR);
                        }
                        // A flat slab cap overhanging the pylon by a block, instead of battlements.
                        b.set(x, top + 1, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                    }
                for (int x = tx - 4; x <= tx + 4; x++)
                    for (int z = R - 4; z <= R + 4; z++)
                        if (Math.abs(x - tx) == 4 || Math.abs(z - R) == 4) b.set(x, top, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
                hanging(b, tx, R + 4);
                // Two still banners over each hanging, under the cornice, on the pylon's south face, facing the approach.
                for (int dx : new int[]{-2, 2}) b.set(tx + dx, top - 1, R + 4, banner(Direction.SOUTH));
                // At eye height, under the hanging: a 3-wide calcite pier standing one block proud of the
                // pylon's outer face, a still banner hung square on it either side of its middle, so a
                // walker coming up the forecourt meets the cloth face on at arm's length. (Nothing hangs on
                // the inner or passage faces: seen from the road those were only ever edge-on.)
                // The pier's outer face is a powder-blue panel from y 1 to 4 under a calcite cap, so the
                // steel-blue, white-bordered cloth hung on it (rod at y 4, cloth over y 2..3) reads against
                // a coloured ground instead of vanishing pale on pale.
                for (int x = tx - 1; x <= tx + 1; x++) {
                    if (b.columnInChunk(x, R + 4)) b.foundation(x, 0, R + 4, Blocks.STONE.defaultBlockState());
                    b.set(x, 0, R + 4, SEAM);
                    for (int y = 1; y <= 5; y++) b.set(x, y, R + 4, y <= 4 ? BLUE : TRIM);
                }
                for (int dx : new int[]{-1, 1}) b.set(tx + dx, 3, R + 5, banner(Direction.SOUTH));
            }
            // A portal canopy between the pylons: a quartz slab roof projecting over the way in, a powder-blue
            // fascia along its edge.
            for (int x = -3; x <= 3; x++) {
                for (int z = R + 1; z <= R + 3; z++)
                    b.set(x, 9, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
                // The deep-blue fascia over the way in, two courses tall, seen from the road.
                b.set(x, 9, R + 4, DEEP);
                if (Math.abs(x) <= 2) b.set(x, 8, R + 4, DEEP);
                if (Math.abs(x) <= 2) b.set(x, 9, R, DEEP);
            }
            // The arch: a lintel of light over the open gate.
            for (int x = -2; x <= 2; x++) {
                b.set(x, 8, R, TRIM);
                b.set(x, 8, R + 1, strip(Direction.DOWN, true));
                b.set(x, 8, R - 2, strip(Direction.DOWN, true));
            }
            // P2: the portal proper, the opening through the wall, is a lit recess: its white reveals carry a
            // single light-blue stripe up the middle, warm strips are set into them full height, and a strip
            // soffit runs across the top, so the way in glows softly like a doorway left lit for you.
            for (int z = R - 1; z <= R + 1; z++)
                for (int y = 1; y <= 7; y++) {
                    BlockState reveal = z == R ? GATE_BLUE : WHITE;
                    b.set(-3, y, z, reveal);
                    b.set(3, y, z, reveal);
                    if (y <= 6) {
                        b.set(-2, y, z, strip(Direction.EAST, false));
                        b.set(2, y, z, strip(Direction.WEST, false));
                    }
                }
            for (int x = -2; x <= 2; x++)
                for (int z = R - 1; z <= R; z++) b.set(x, 7, z, strip(Direction.DOWN, true));
            // S4: two smiling settlers wait in the passage itself, either side of its axis, facing out to
            // greet you (A2.2); the line of four stands on the apron outside (Ground).
            greeter(b, -0.5, R + 0.5);
            greeter(b, 1.5, R + 0.5);
        }

        /**
         * A tall hanging on a pylon's outer face at (tx, z), facing south: a calcite rod across the top and
         * a 5-wide, 5-high white concrete cloth one block proud of the pylon, finished with one straight hem
         * band of light-blue terracotta along its foot (no stepped point, no vertical hems: with the lintel
         * band those drew a big cyan H across the gate). It stops above the eye-height banner pier. A warm
         * strip down each side so it reads at night.
         */
        private void hanging(Builder b, int tx, int z) {
            int rod = 12;
            for (int x = tx - 3; x <= tx + 3; x++) b.set(x, rod, z, TRIM);
            for (int y = 7; y < rod; y++)
                for (int x = tx - 2; x <= tx + 2; x++) b.set(x, y, z, y == 7 ? DEEP : WHITE);
            for (int y = 4; y < rod; y++) {
                b.set(tx - 3, y, z, strip(Direction.SOUTH, false));
                b.set(tx + 3, y, z, strip(Direction.SOUTH, false));
            }
        }
    }

    // ================================================================ S2 houses

    /**
     * A settler's house, 9x9, door in the middle of local z = 0 (facing -z). White volumes with a
     * graphite seam at the floor line, framed windows (a projecting sill and hood so each reads as set
     * back), a powder-blue door surround under a flat quartz canopy. Inside, one of three plans: made
     * beds never slept in, a table laid for two with nobody at it, shelves, a rug, white flowers; no
     * stove, no chest, nothing for children. And a utility cupboard in the back wall that is, on a
     * closer look, exactly one person deep, with an iron plate on its floor and a soft strip overhead.
     */
    public static final class House implements Design {
        public static final int W = 9;

        @Override
        public void build(Builder b) {
            int h = 5;
            boolean tall = b.layout.nextInt(3) == 0;                   // some have an upper floor
            int top = tall ? 9 : h;
            for (int x = 0; x < W; x++)
                for (int z = 0; z < W; z++) {
                    b.set(x, -1, z, QUARTZ);
                    for (int y = 0; y <= top; y++) {
                        boolean edge = x == 0 || x == W - 1 || z == 0 || z == W - 1;
                        boolean corner = (x == 0 || x == W - 1) && (z == 0 || z == W - 1);
                        if (y == top) { b.set(x, y, z, edge ? TRIM : WHITE); continue; }
                        if (tall && y == h) { b.set(x, y, z, edge ? HOUSE_BAND : Blocks.BIRCH_PLANKS.defaultBlockState()); continue; }
                        if (!edge) { b.set(x, y, z, AIR); continue; }
                        if (y == 0) { b.set(x, y, z, SEAM); continue; }               // shadow seam at the floor line
                        int along = (z == 0 || z == W - 1) ? x : z;
                        boolean band = y % h == 2 || y % h == 3;
                        boolean window = !corner && band && (along == 2 || along == 6);
                        // P1: flush powder-blue shutters either side of every front and back window.
                        boolean shutter = !corner && band && (z == 0 || z == W - 1) && along % 2 == 1;
                        if (window) b.set(x, y, z, pane(z == 0 || z == W - 1));
                        else b.set(x, y, z, shutter ? BLUE : corner ? TRIM : WHITE);
                    }
                    if (x == 0 || x == W - 1 || z == 0 || z == W - 1) {   // a continuous low parapet over a light-gray band
                        b.set(x, top + 1, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                        b.set(x, top, z, HOUSE_BAND);
                    }
                }
            windowFrames(b, tall ? new int[]{0, h} : new int[]{0});
            entrance(b);
            // Warm-white strips flush with the ceiling, no hanging lamps.
            for (int x = 3; x <= 5; x++) b.set(x, h - 1, 4, strip(Direction.DOWN, true));
            int plan = Math.floorMod(b.variant, 3);
            switch (plan) {
                case 0 -> twinRoom(b);
                case 1 -> coupleRoom(b);
                default -> studyRoom(b);
            }
            // Every house keeps one book on a lectern just inside the door: the settlers' story of the Truce.
            int[] stand = switch (plan) {
                case 0 -> new int[]{1, 3};
                case 1 -> new int[]{1, 2};
                default -> new int[]{1, 1};
            };
            b.lectern(stand[0], 0, stand[1], Direction.EAST, SettlementBooks.forHouse(b.variant));
            cupboard(b);
            if (tall) {                                                    // a ladder up, a bedroom under the roof
                for (int y = 0; y < h; y++) b.set(7, y, 3, Blocks.LADDER.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.WEST));
                b.set(7, h, 3, AIR);
                int f = h + 1;
                bed(b, 1, f, 6, Direction.SOUTH, plan == 1 ? Blocks.LIGHT_BLUE_BED : Blocks.WHITE_BED);
                b.set(2, f, 7, topSlab(Blocks.BIRCH_SLAB));
                b.set(2, f + 1, 7, Blocks.POTTED_LILY_OF_THE_VALLEY.defaultBlockState());
                for (int x = 3; x <= 5; x++)
                    for (int z = 5; z <= 6; z++) b.set(x, f, z, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
                b.set(7, f, 7, Blocks.BOOKSHELF.defaultBlockState());
                for (int x = 3; x <= 5; x++) b.set(x, top - 1, 4, strip(Direction.DOWN, true));
            }
            // A small garden of flowers out front; no vegetables anywhere.
            for (int x : new int[]{1, 2, 6, 7}) {
                b.set(x, -1, -1, Blocks.GRASS_BLOCK.defaultBlockState());
                b.set(x, 0, -1, b.pick(x, 0, -1, 90, Blocks.LILY_OF_THE_VALLEY, Blocks.OXEYE_DAISY, Blocks.WHITE_TULIP, Blocks.AZURE_BLUET).defaultBlockState());
            }
            nightWindows(b);
            boulevardWindows(b, tall, h, top);
            // S4: whoever "lives" here, out on the front step (never seen standing inside a lit window).
            settler(b, 4.5, 0, -1.5, 4, -2);
            if (tall) settler(b, 3.5, 0, -1.5, 4, -2);
        }

        /**
         * Houses lit from inside at night: both front windows of six of the sixteen (mirrored pairs across
         * the boulevard, by slot: see Layouts.settlement), about 40% of the front windows. The light is a
         * warm strip on the ceiling just behind each window head, hidden by the wall above the glass, so
         * the window glows and the room behind it looks lived in.
         */
        private static void nightWindows(Builder b) {
            switch (b.variant) {
                case 2, 3, 6, 7, 14, 15 -> {
                    for (int a : new int[]{2, 6}) b.set(a, 4, 1, strip(Direction.DOWN, true));
                }
                default -> { }
            }
        }

        /**
         * Every window in the side wall that faces the boulevard is lit at night, on every floor: a warm
         * strip in the ceiling one block in from the glass. With two windows a side on each of the eight
         * houses flanking the boulevard that is at least sixteen lit windows, evenly spaced up both sides
         * (the outer houses' matching windows glow behind them). Which local side faces x = 0 follows the
         * slot order in Layouts.settlement: slots 1-8 are turned 180, and in each row of four the first two
         * are west of the boulevard.
         */
        private static void boulevardWindows(Builder b, boolean tall, int h, int top) {
            int v = b.variant;
            if (v < 1 || v > 16) return;
            boolean west = Math.floorMod(v - 1, 4) < 2, turned = v <= 8;
            int lx = west != turned ? W - 2 : 1;
            for (int a : new int[]{2, 6}) {
                b.set(lx, h - 1, a, strip(Direction.DOWN, false));
                if (tall) b.set(lx, top - 1, a, strip(Direction.DOWN, false));
            }
        }

        /**
         * A quartz sill (top slab, under the glass) and hood (bottom slab, over it) projecting a block
         * out from every window, so the flush panes read as recessed into a thick white wall.
         */
        private static void windowFrames(Builder b, int[] storeys) {
            for (int base : storeys)
                for (int a : new int[]{2, 6}) {
                    int[][] outside = {{a, -1}, {a, W}, {-1, a}, {W, a}};   // front, back, west, east
                    for (int[] o : outside) {
                        b.set(o[0], base + 1, o[1], topSlab(Blocks.SMOOTH_QUARTZ_SLAB));
                        b.set(o[0], base + 4, o[1], Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                    }
                }
        }

        /**
         * The front door: a powder-blue surround, a flat quartz canopy projecting over the step with a
         * warm strip under it. Houses 5-12 face each other across the narrow first street (see
         * Layouts.settlement's slot order), so theirs project one block, the rest two.
         */
        private static void entrance(Builder b) {
            b.set(4, 0, 0, door(true));
            b.set(4, 1, 0, door(false));
            for (int y = 0; y <= 2; y++) {
                b.set(3, y, 0, BLUE);
                b.set(5, y, 0, BLUE);
            }
            b.set(4, 2, 0, BLUE);
            int depth = b.variant >= 5 && b.variant <= 12 ? 1 : 2;
            for (int d = 1; d <= depth; d++) {
                for (int x = 3; x <= 5; x++) b.set(x, 3, -d, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                b.set(4, 2, -d, strip(Direction.DOWN, false));
            }
        }

        /** Plan A: twin beds against the back wall, a table for two in the middle, matching shelves by the door. */
        private static void twinRoom(Builder b) {
            bed(b, 1, 0, 6, Direction.SOUTH, Blocks.WHITE_BED);
            bed(b, 7, 0, 6, Direction.SOUTH, Blocks.LIGHT_BLUE_BED);
            for (int x = 3; x <= 5; x++) b.set(x, 0, 4, topSlab(Blocks.BIRCH_SLAB));
            chair(b, 2, 4, Direction.WEST);
            chair(b, 6, 4, Direction.EAST);
            place(b, 3, 4);
            place(b, 5, 4);
            b.set(4, 1, 4, Blocks.POTTED_WHITE_TULIP.defaultBlockState());
            for (int x = 3; x <= 5; x++)
                for (int z = 1; z <= 2; z++) b.set(x, 0, z, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
            for (int x : new int[]{1, 7}) {
                b.set(x, 0, 1, Blocks.BOOKSHELF.defaultBlockState());
                b.set(x, 1, 1, x == 1 ? Blocks.POTTED_LILY_OF_THE_VALLEY.defaultBlockState() : Blocks.POTTED_WHITE_TULIP.defaultBlockState());
            }
        }

        /** Plan B: a made double bed on the west wall with two nightstands, shelving opposite, a table for two by the window. */
        private static void coupleRoom(Builder b) {
            bed(b, 2, 0, 5, Direction.WEST, Blocks.WHITE_BED);
            bed(b, 2, 0, 6, Direction.WEST, Blocks.WHITE_BED);
            for (int z : new int[]{4, 7}) {
                b.set(1, 0, z, topSlab(Blocks.BIRCH_SLAB));
                b.set(1, 1, z, Blocks.POTTED_LILY_OF_THE_VALLEY.defaultBlockState());
            }
            for (int z = 5; z <= 6; z++) b.set(3, 0, z, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
            for (int z = 5; z <= 7; z++) {
                b.set(7, 0, z, Blocks.BOOKSHELF.defaultBlockState());
                b.set(7, 1, z, Blocks.BOOKSHELF.defaultBlockState());
                b.set(7, 2, z, topSlab(Blocks.BIRCH_SLAB));
            }
            b.set(7, 3, 6, Blocks.POTTED_WHITE_TULIP.defaultBlockState());
            for (int z = 2; z <= 3; z++) {
                b.set(6, 0, z, topSlab(Blocks.BIRCH_SLAB));
                place(b, 6, z);
            }
            chair(b, 6, 1, Direction.NORTH);
            chair(b, 6, 4, Direction.SOUTH);
            b.set(1, 0, 1, Blocks.POTTED_WHITE_TULIP.defaultBlockState());
        }

        /** Plan C: twin beds in the back corner, a table for two under the west window, a low credenza, a rug. */
        private static void studyRoom(Builder b) {
            bed(b, 6, 0, 6, Direction.SOUTH, Blocks.WHITE_BED);
            bed(b, 7, 0, 6, Direction.SOUTH, Blocks.LIGHT_BLUE_BED);
            b.set(5, 0, 7, topSlab(Blocks.BIRCH_SLAB));
            b.set(5, 1, 7, Blocks.POTTED_AZURE_BLUET.defaultBlockState());
            for (int z = 3; z <= 4; z++) {
                b.set(2, 0, z, topSlab(Blocks.BIRCH_SLAB));
                place(b, 2, z);
            }
            chair(b, 2, 2, Direction.NORTH);
            chair(b, 2, 5, Direction.SOUTH);
            for (int x = 1; x <= 2; x++) {
                b.set(x, 0, 7, Blocks.BOOKSHELF.defaultBlockState());
                b.set(x, 1, 7, topSlab(Blocks.BIRCH_SLAB));
            }
            b.set(1, 2, 7, Blocks.POTTED_WHITE_TULIP.defaultBlockState());
            for (int x = 4; x <= 5; x++)
                for (int z = 3; z <= 5; z++) b.set(x, 0, z, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
            b.set(7, 0, 1, Blocks.POTTED_LILY_OF_THE_VALLEY.defaultBlockState());
        }

        /**
         * The "utility cupboard": an ordinary birch door in the middle of the back wall. Behind it, a
         * white cell one person wide and one deep, an iron plate on the floor, a soft strip in its
         * ceiling, and nothing to store. It bumps out behind the house under a quartz cap.
         */
        private static void cupboard(Builder b) {
            for (int x = 3; x <= 5; x++)
                for (int z = W; z <= W + 1; z++) {
                    b.set(x, -1, z, QUARTZ);
                    for (int y = 0; y <= 3; y++)
                        b.set(x, y, z, x == 4 && z == W && y <= 2 ? AIR : y == 0 ? SEAM : TRIM);
                    b.set(x, 4, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                }
            b.set(4, 0, W - 1, door(true));
            b.set(4, 1, W - 1, door(false));
            b.set(4, 2, W - 1, WHITE);
            b.set(4, 0, W, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState());
            b.set(4, 2, W, strip(Direction.DOWN, false));
        }

        /** A chair (birch stair) at floor level with its back toward {@code back}. */
        private static void chair(Builder b, int x, int z, Direction back) {
            b.set(x, 0, z, Blocks.BIRCH_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, back));
        }

        /** A place laid on the table top at (x, 0, z): an empty bowl on a mat. Nobody will eat from it. */
        private static void place(Builder b, int x, int z) {
            b.itemFrame(x, 1, z, Direction.UP, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOWL));
        }

        static void bed(Builder b, int x, int y, Block bed) {
            bed(b, x, y, 6, Direction.SOUTH, bed);
        }

        /** A made bed with its foot at (x, y, z) and its head one block toward {@code head}. */
        static void bed(Builder b, int x, int y, int z, Direction head, Block bed) {
            b.set(x, y, z, bedPart(bed, head, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
            b.set(x + head.getStepX(), y, z + head.getStepZ(), bedPart(bed, head, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        }

        static BlockState bedPart(Block bed, net.minecraft.world.level.block.state.properties.BedPart part) {
            return bedPart(bed, Direction.SOUTH, part);
        }

        static BlockState bedPart(Block bed, Direction head, net.minecraft.world.level.block.state.properties.BedPart part) {
            return bed.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, head)
                    .setValue(net.minecraft.world.level.block.BedBlock.PART, part);
        }

        static BlockState door(boolean lower) {
            return Blocks.BIRCH_DOOR.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.SOUTH)
                    .setValue(net.minecraft.world.level.block.DoorBlock.HALF, lower
                            ? net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                            : net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
        }
    }

    static BlockState pane(boolean alongX) {
        BlockState p = Blocks.GLASS_PANE.defaultBlockState();
        return alongX ? p.setValue(net.minecraft.world.level.block.IronBarsBlock.EAST, true).setValue(net.minecraft.world.level.block.IronBarsBlock.WEST, true)
                : p.setValue(net.minecraft.world.level.block.IronBarsBlock.NORTH, true).setValue(net.minecraft.world.level.block.IronBarsBlock.SOUTH, true);
    }

    // ================================================================ S2 the hall

    /**
     * The settlement's hall at the north end of the boulevard (A2.3, A2.8): a white colonnade, long
     * tables with powder-blue blueprints, shelves, and on one shelf, in a frame, a Pilgrim crew patch
     * (W5) that has no business being here.
     */
    public static final class Hall implements Design {
        @Override
        public void build(Builder b) {
            int x0 = -11, x1 = 11, z0 = -34, z1 = -22, h = 9;
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) {
                    b.set(x, -1, z, QUARTZ);
                    for (int y = 0; y <= h; y++) {
                        boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                        if (y == h) { b.set(x, y, z, edge ? TRIM : WHITE); continue; }
                        if (!edge) { b.set(x, y, z, AIR); continue; }
                        boolean front = z == z1;
                        if (front && Math.abs(x) <= 2 && y <= 4) { b.set(x, y, z, AIR); continue; }       // wide doorway
                        if (y == 0) { b.set(x, y, z, SEAM); continue; }                                    // shadow seam
                        if (y == 1) { b.set(x, y, z, BAND); continue; }                                  // P1: powder-blue plinth band
                        boolean tallWindow = (front || z == z0) && Math.floorMod(x, 4) == 2 && y >= 2 && y <= 6;
                        b.set(x, y, z, tallWindow ? pane(true) : (Math.floorMod(x, 4) == 0 ? TRIM : WHITE));
                    }
                    if (x == x0 || x == x1 || z == z0 || z == z1) {
                        b.set(x, h + 1, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                        b.set(x, h, z, BAND);
                    }
                }
            // The tall windows front and back get a projecting quartz sill and hood, so they read as set
            // deep into the wall (the front pair by the door are clerestories over the doorway: hood only).
            for (int x = -10; x <= 10; x += 4)
                for (int[] o : new int[][]{{z1 + 1, 1}, {z0 - 1, 0}}) {
                    if (o[1] == 0 || Math.abs(x) > 2) b.set(x, 1, o[0], topSlab(Blocks.SMOOTH_QUARTZ_SLAB));
                    b.set(x, 7, o[0], Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                }
            // Colonnade in front, symmetrical about the door, with strips up each column and banners
            // between (A2.1).
            for (int x : new int[]{-11, -7, -3, 3, 7, 11}) {
                for (int y = 0; y < h; y++) b.set(x, y, z1 + 2, Blocks.QUARTZ_PILLAR.defaultBlockState());
                b.set(x, -1, z1 + 2, SEAM);
                for (int y = 2; y < h - 1; y++) b.set(x, y, z1 + 3, strip(Direction.SOUTH, false));
            }
            for (int x = x0; x <= x1; x++) b.set(x, h, z1 + 2, BAND);   // P1: a powder-blue fascia on the portico
            for (int x = x0; x <= x1; x++) b.set(x, h, z1 + 1, TRIM);
            // Recessed downlights in the portico soffit over the walk, the same rhythm as the columns.
            for (int x : new int[]{-9, -5, -1, 0, 1, 5, 9}) b.set(x, h - 1, z1 + 2, strip(Direction.DOWN, true));
            for (int x : new int[]{-9, -5, 5, 9}) b.set(x, h - 1, z1 + 1, banner(Direction.SOUTH));
            // Inside: two long tables with blueprints, benches, a dais, shelves, lights.
            for (int z = z0 + 3; z <= z1 - 3; z++)
                for (int x : new int[]{-6, 6}) {
                    b.set(x, 0, z, Blocks.BIRCH_FENCE.defaultBlockState());
                    b.set(x, 1, z, Blocks.BIRCH_PRESSURE_PLATE.defaultBlockState());
                    if (Math.floorMod(z, 3) == 0) b.set(x, 1, z, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());   // blueprints
                    b.set(x - 1, 0, z, Blocks.BIRCH_SLAB.defaultBlockState());
                    b.set(x + 1, 0, z, Blocks.BIRCH_SLAB.defaultBlockState());
                }
            for (int x = -4; x <= 4; x++) b.set(x, 0, z0 + 1, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
            for (int x = x0 + 1; x <= x1 - 1; x++) {
                if (Math.abs(x) <= 4) continue;
                b.set(x, 0, z0 + 1, Blocks.BOOKSHELF.defaultBlockState());
                b.set(x, 1, z0 + 1, Blocks.BOOKSHELF.defaultBlockState());
                b.set(x, 2, z0 + 1, topSlab(Blocks.BIRCH_SLAB));
            }
            // Linear warm-white strips flush with the ceiling, one over each long table and one down the
            // aisle, in place of hanging lamps.
            for (int z = z0 + 2; z <= z1 - 2; z++)
                for (int x : new int[]{-6, 0, 6}) b.set(x, h - 1, z, strip(Direction.DOWN, false));
            for (int z = z0 + 2; z <= z1 - 2; z += 2) {
                b.set(x0 + 1, 5, z, strip(Direction.EAST, false));
                b.set(x1 - 1, 5, z, strip(Direction.WEST, false));
            }
            b.set(0, h - 2, z0 + 1, banner(Direction.SOUTH));
            tower(b, h);
            // The clue (A2.8): a crew member's patch, framed on the shelf to the right of the dais.
            int crew = 1 + Math.floorMod((int) (b.noise(0, 0, 0, 91) * 1000), 5);
            b.set(7, 3, z0 + 1, Blocks.SMOOTH_QUARTZ.defaultBlockState());
            b.itemFrame(7, 3, z0 + 2, Direction.SOUTH,
                    new net.minecraft.world.item.ItemStack(com.tmac2k.allclear.registry.ModItems.CREW_PATCHES.get(crew - 1).get()));
            b.set(6, 3, z0 + 1, Blocks.POTTED_LILY_OF_THE_VALLEY.defaultBlockState());
            // The story of the Truce, on three lecterns in the aisle in front of the dais, facing the door.
            b.lectern(-2, 0, z0 + 3, Direction.SOUTH, SettlementBooks.giftOfTheTruce());
            b.lectern(0, 0, z0 + 3, Direction.SOUTH, SettlementBooks.bookOfRemembrance());
            b.lectern(2, 0, z0 + 3, Direction.SOUTH, SettlementBooks.publicNotice());
            // S4: two settlers poring over the blueprints (A2.3). (Claire was removed on Nov 30.)
            settler(b, -3.5, 0, -28.5, -3, -28);
            settler(b, 3.5, 0, -28.5, 3, -28);
        }

        /** Local height of the tower's finial: well over the wall coping (y {@value #WALL_H} + 1) and the pylons. */
        static final int SPIRE = 25;

        /**
         * The town's one vertical: a slim 5x5 white tower rising from the hall's central bay on the
         * boulevard's axis, so from the approach it stands dead centre between the gate pylons. Calcite
         * corners, a powder-blue slot up the middle of each face with a warm strip in front of it, a
         * powder-blue frieze, and a stepped powder-blue cap. Too clean for a bell tower: there is no bell.
         */
        private static void tower(Builder b, int roof) {
            int x0 = -2, x1 = 2, z0 = -30, z1 = -26, top = SPIRE - 4;
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++)
                    for (int y = roof + 1; y <= top; y++) {
                        boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                        boolean slot = (x == 0 || z == -28) && y >= roof + 3 && y <= top - 2;
                        b.set(x, y, z, y >= top - 1 ? DEEP : y == roof + 1 ? SEAM : corner ? DEEP : slot ? BLUE : WHITE);
                    }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int fx = d.getStepX() * 3, fz = -28 + d.getStepZ() * 3;
                for (int y = roof + 4; y <= top - 3; y++) b.set(fx, y, fz, strip(d, false));
            }
            // The cap: a projecting quartz cornice, then powder blue stepping in to a single finial.
            for (int x = x0 - 1; x <= x1 + 1; x++)
                for (int z = z0 - 1; z <= z1 + 1; z++)
                    if (x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1) b.set(x, top, z, topSlab(Blocks.SMOOTH_QUARTZ_SLAB));
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) b.set(x, top + 1, z, DEEP);
            for (int x = -1; x <= 1; x++)
                for (int z = -29; z <= -27; z++) b.set(x, top + 2, z, DEEP);
            b.set(0, top + 3, -28, DEEP);
            b.set(0, SPIRE, -28, TRIM);
        }
    }

    // ================================================================ S2 boulevard and market

    /**
     * Along the boulevard (A2.2). The east side is the market: three striped stalls with awnings, their
     * counters laid with linens, candles and potted flowers (no food anywhere), flower pots at their
     * ends and stacked crates between. The west side is the community: a fountain court with paired
     * benches, a laundry line of white sheets beside a pad of white flower beds. At the hall end a matching
     * pair of dining pergolas, a reading corner and a chalkboard, and at the gate a mirrored forecourt.
     * Everything is perfectly kept, perfectly aligned, and none of it has ever been used. The boulevard
     * itself (|x| <= 3) is kept clear from the gate to the hall doors.
     */
    public static final class Gardens implements Design {
        @Override
        public void build(Builder b) {
            for (int s : new int[]{-1, 1}) {
                cypress(b, 5 * s, -14);                                  // a pair framing the plaza
                planter(b, 8 * s, -12);
                planter(b, 8 * s, 0);
                pergola(b, s);
                bench(b, 4 * s, -8, mx(Direction.EAST, s));
                bench(b, 4 * s, 16, mx(Direction.EAST, s));
                forecourt(b, s);
                // Matching pedestals with flowers either end of the reading corner and the chalkboard.
                for (int z : new int[]{-17, -13}) {
                    b.set(11 * s, 0, z, TRIM);
                    b.set(11 * s, 1, z, Blocks.POTTED_LILY_OF_THE_VALLEY.defaultBlockState());
                }
            }
            // Along both kerbs, every six blocks: a white planter with its warm strip, then an azalea, then a
            // planter (planters twelve apart).
            for (int k = 0, z = -11; z <= 31; z += LIGHT_STEP, k++)
                for (int s : new int[]{-1, 1}) {
                    if (k % 2 == 0) kerbPlanter(b, 4 * s, z, k % 4 == 2);
                    else azalea(b, 4 * s, z, k % 4 == 1);
                }
            // Daylight-visible warm lights: a lantern on a quartz bollard on both kerbs between the planters.
            for (int z : new int[]{-2, 10, 22, 28})
                for (int s : new int[]{-1, 1}) bollard(b, 4 * s, z);
            for (int z = 8; z <= 20; z += 6) stall(b, 6, z);
            crates(b, 8, 12);
            crates(b, 8, 24);
            readingCorner(b);
            chalkboard(b);
            fountain(b);
            laundry(b);
            memorial(b);
            // Planters at either end of the plaza before the hall.
            for (int x : new int[]{-16, 16}) planter(b, x, -19);
            // S4: stallholders behind two of the counters, and one taking the air by the fountain (off the
            // boulevard, so the view from the gate to the hall is clear).
            settler(b, 8.5, 0, 9.5, 8, 9);
            settler(b, 8.5, 0, 21.5, 8, 21);
            settler(b, -6.5, 0, 16.5, -7, 11);
        }

        /** A market stall: quartz posts, a blue and white striped roof running on as an awning over the counter. */
        private void stall(Builder b, int x, int z) {
            for (int dx = 0; dx <= 3; dx++)
                for (int dz = 0; dz <= 3; dz++) {
                    boolean post = (dx == 0 || dx == 3) && (dz == 0 || dz == 3);
                    if (post) for (int y = 0; y <= 2; y++) b.set(x + dx, y, z + dz, Blocks.QUARTZ_PILLAR.defaultBlockState());
                    b.set(x + dx, 3, z + dz, dz % 2 == 0 ? BLUE : Blocks.WHITE_WOOL.defaultBlockState());
                }
            BlockState candles = Blocks.WHITE_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3);
            for (int dz = 0; dz <= 3; dz++) {
                b.set(x - 1, 3, z + dz, dz % 2 == 0 ? BLUE : Blocks.WHITE_WOOL.defaultBlockState());   // the awning
                b.set(x, 0, z + dz, dz % 2 == 0 ? QUARTZ : BLUE);                       // white and blue counter facing the boulevard
                // Goods nobody buys: folded linens, unlit candles, potted white flowers.
                b.set(x, 1, z + dz, b.pick(x, 1, z + dz, 92, candles, Blocks.WHITE_CARPET.defaultBlockState(),
                        Blocks.LIGHT_BLUE_CARPET.defaultBlockState(), Blocks.POTTED_WHITE_TULIP.defaultBlockState(),
                        Blocks.POTTED_AZURE_BLUET.defaultBlockState(), Blocks.POTTED_LILY_OF_THE_VALLEY.defaultBlockState()));
            }
            // Pots of cut flowers on the paving either end of the counter, the middle left open to customers.
            for (int dz : new int[]{0, 3})
                b.set(x - 1, 0, z + dz, b.pick(x - 1, 0, z + dz, 94, Blocks.POTTED_WHITE_TULIP, Blocks.POTTED_AZURE_BLUET,
                        Blocks.POTTED_OXEYE_DAISY, Blocks.POTTED_LILY_OF_THE_VALLEY).defaultBlockState());
        }

        /** A 2x2 stack of closed barrels between stalls, folded cloth on top. Never opened. */
        private void crates(Builder b, int x, int z) {
            BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP);
            for (int dx = 0; dx <= 1; dx++)
                for (int dz = 0; dz <= 1; dz++) b.set(x + dx, 0, z + dz, barrel);
            b.set(x + 1, 1, z + 1, barrel);
            b.set(x, 1, z, Blocks.WHITE_CARPET.defaultBlockState());
            b.set(x + 1, 1, z, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
        }

        /**
         * One of a mirrored pair of dining pergolas (s = -1 west, +1 east) at z -10..-2: quartz posts, blue
         * beams, quartz slats, a long table for ten laid with empty bowls and a pot of tulips in the
         * middle, every chair pushed in square.
         */
        private void pergola(Builder b, int s) {
            for (int x = 5; x <= 9; x++)
                for (int z = -10; z <= -2; z++) {
                    int wx = s * x;
                    b.set(wx, -1, z, QUARTZ);
                    boolean beam = x == 5 || x == 9;
                    if (beam && (z == -10 || z == -2))
                        for (int y = 0; y <= 2; y++) b.set(wx, y, z, Blocks.QUARTZ_PILLAR.defaultBlockState());
                    b.set(wx, 3, z, beam ? BLUE : Math.floorMod(z, 2) == 0 ? Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState() : AIR);
                }
            for (int z = -8; z <= -4; z++) {
                b.set(s * 7, 0, z, topSlab(Blocks.BIRCH_SLAB));
                seat(b, s * 6, 0, z, Blocks.BIRCH_STAIRS, mx(Direction.WEST, s));
                seat(b, s * 8, 0, z, Blocks.BIRCH_STAIRS, mx(Direction.EAST, s));
                if (z == -6) b.set(s * 7, 1, z, Blocks.POTTED_WHITE_TULIP.defaultBlockState());
                else b.itemFrame(s * 7, 1, z, Direction.UP, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOWL));
            }
            b.set(s * 7, 2, -6, strip(Direction.DOWN, false));
        }

        /** By the hall, west: a low bookcase, two chairs and a side table, and a reading stand with the residents' guide. */
        private void readingCorner(Builder b) {
            for (int x = -11; x <= -7; x++)
                for (int z = -17; z <= -13; z++) b.set(x, -1, z, QUARTZ);
            for (int z = -16; z <= -14; z++) {
                b.set(-11, 0, z, Blocks.BOOKSHELF.defaultBlockState());
                b.set(-11, 1, z, Blocks.BOOKSHELF.defaultBlockState());
                b.set(-11, 2, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                b.set(-10, 0, z, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
            }
            seat(b, -9, 0, -16, Blocks.BIRCH_STAIRS, Direction.WEST);
            seat(b, -9, 0, -14, Blocks.BIRCH_STAIRS, Direction.WEST);
            b.set(-9, 0, -15, topSlab(Blocks.BIRCH_SLAB));
            b.set(-9, 1, -15, Blocks.POTTED_AZURE_BLUET.defaultBlockState());
            b.lectern(-7, 0, -15, Direction.EAST, Builder.book("Welcome Home", "Your Neighbors",
                    "WELCOME HOME\n\nA short guide for new residents of our community.",
                    "Everyone here was new once. Nobody will ask where you came from. You are safe now.",
                    "Supper is taken together at the Hall. Quiet hours are 10pm to 7am. The gate is always open to you.",
                    "Please keep to the paths.\nPlease do not climb the walls.\nPlease be happy here.\n\nWe are so glad you came."));
        }

        /** By the hall, east, mirroring the reading corner: a chalkboard of notices on birch legs, written in a perfect hand. */
        private void chalkboard(Builder b) {
            for (int x = 7; x <= 11; x++)
                for (int z = -17; z <= -13; z++) b.set(x, -1, z, QUARTZ);
            for (int z = -16; z <= -14; z++) {
                if (z != -15) b.set(11, 0, z, Blocks.BIRCH_FENCE.defaultBlockState());
                b.set(11, 1, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                b.set(11, 2, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
            }
            sign(b, 10, 1, -16, Direction.WEST, "WELCOME,", "new neighbor!", "", "Ask anyone :)");
            sign(b, 10, 1, -15, Direction.WEST, "TODAY", "Supper together", "Hall, 6 o'clock", "All welcome");
            sign(b, 10, 1, -14, Direction.WEST, "Quiet hours", "10pm - 7am", "", "Sleep well!");
        }

        /**
         * West, between the streets: a paved court round a square basin of still water on a blue floor, a
         * spout in the middle with nothing coming out of it, and a bench facing it from either side.
         */
        private void fountain(Builder b) {
            for (int x = -9; x <= -5; x++)
                for (int z = 7; z <= 15; z++) {
                    b.set(x, -1, z, QUARTZ);
                    boolean basin = z >= 9 && z <= 13, inner = basin && x >= -8 && x <= -6 && z >= 10 && z <= 12;
                    if (inner) {
                        b.set(x, -1, z, BLUE);
                        b.set(x, 0, z, Blocks.WATER.defaultBlockState());
                    } else if (basin) b.set(x, 0, z, TRIM);
                }
            for (int y = 0; y <= 1; y++) b.set(-7, y, 11, Blocks.QUARTZ_PILLAR.defaultBlockState());
            b.set(-7, 2, 11, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
            for (int z : new int[]{10, 12})
                b.set(-7, 0, z, strip(Direction.UP, false).setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true));
            for (int x = -8; x <= -6; x++) {
                seat(b, x, 0, 8, Blocks.SMOOTH_QUARTZ_STAIRS, Direction.NORTH);
                seat(b, x, 0, 14, Blocks.SMOOTH_QUARTZ_STAIRS, Direction.SOUTH);
            }
            for (int x : new int[]{-9, -5})
                for (int z : new int[]{7, 15}) b.set(x, 0, z, Blocks.POTTED_AZURE_BLUET.defaultBlockState());
        }

        /**
         * West, past the second street: a washing line on birch posts with two white sheets hung exactly
         * square that never stir in any wind, and beside it a pad of identical white flower beds.
         */
        private void laundry(Builder b) {
            for (int z = 19; z <= 25; z++) {
                b.set(-9, 3, z, Blocks.BIRCH_FENCE.defaultBlockState());
                b.set(-7, -1, z, Blocks.SMOOTH_STONE.defaultBlockState());
                b.set(-6, -1, z, Blocks.SMOOTH_STONE.defaultBlockState());
            }
            for (int z : new int[]{19, 25})
                for (int y = 0; y <= 2; y++) b.set(-9, y, z, Blocks.BIRCH_FENCE.defaultBlockState());
            for (int z : new int[]{20, 21, 23, 24})
                for (int y = 1; y <= 2; y++) b.set(-9, y, z, Blocks.WHITE_WOOL.defaultBlockState());
            // Beside it, where a bicycle rack would be, a paved pad with three white flower beds let into it,
            // the flowers all the same height.
            for (int z : new int[]{20, 22, 24})
                for (int x = -7; x <= -6; x++) {
                    b.set(x, -1, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    b.set(x, 0, z, Blocks.LILY_OF_THE_VALLEY.defaultBlockState());
                }
        }

        /**
         * East of the boulevard, between the pergola's planter and the market: a small, perfect memorial
         * garden for the seventh day. A white stele with two plaques, four white stones with a lit white
         * candle on each, lilies between, everything spotless. The settlers' answer to the Restless'
         * rough graves out in the ruins.
         */
        private void memorial(Builder b) {
            for (int x = 7; x <= 12; x++)
                for (int z = 3; z <= 6; z++) {
                    boolean bed = x <= 11;
                    b.set(x, -1, z, bed ? Blocks.GRASS_BLOCK.defaultBlockState() : QUARTZ);
                    b.set(x, 0, z, bed && (x + z) % 2 == 0 ? Blocks.LILY_OF_THE_VALLEY.defaultBlockState() : AIR);
                }
            for (int[] st : new int[][]{{8, 3}, {8, 5}, {10, 4}, {10, 6}}) {
                b.set(st[0], 0, st[1], Blocks.CALCITE.defaultBlockState());
                b.set(st[0], 1, st[1], Blocks.WHITE_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
            }
            for (int z = 4; z <= 5; z++) {
                for (int y = 0; y <= 1; y++) b.set(12, y, z, Blocks.CALCITE.defaultBlockState());
                b.set(12, 2, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                b.set(11, 1, z, Blocks.BIRCH_WALL_SIGN.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.WallSignBlock.FACING, Direction.WEST));
            }
            // Read facing east: z 4 is on the left.
            signText(b, 11, 1, 4, net.minecraft.world.item.DyeColor.BLACK, "IN MEMORY", "of our", "neighbours,", "the seventh day");
            signText(b, 11, 1, 5, net.minecraft.world.item.DyeColor.BLACK, "Their names are", "kept in the Hall.", "We were the", "lucky ones.");
            // Someone always tending it.
            settler(b, 9.5, 0, 7.5, 9, 5);
        }

        /** Just inside the gate, one side of a mirrored welcome: a bench facing the boulevard, a blue planter, a flower pedestal. */
        private void forecourt(Builder b, int s) {
            bench(b, 6 * s, 27, mx(Direction.EAST, s));
            planter(b, 9 * s, 28);
            b.set(6 * s, 0, 30, TRIM);
            b.set(6 * s, 1, 30, Blocks.POTTED_WHITE_TULIP.defaultBlockState());
        }
    }

    /** Mirrors a direction across x = 0 for the west side (s = -1) of a symmetric layout drawn for the east. */
    static Direction mx(Direction d, int s) {
        return s > 0 || d.getAxis() != Direction.Axis.X ? d : d.getOpposite();
    }

    /** A seat (a stair) at (x, y, z) with its back toward {@code back}. */
    static void seat(Builder b, int x, int y, int z, Block stairs, Direction back) {
        b.set(x, y, z, stairs.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, back));
    }

    /** A two-seat white bench at (x, z) running along z, its back to {@code back}. */
    static void bench(Builder b, int x, int z, Direction back) {
        for (int dz = 0; dz <= 1; dz++) seat(b, x, 0, z + dz, Blocks.SMOOTH_QUARTZ_STAIRS, back);
    }

    /** A slim cypress, planted, its leaves kept. */
    static void cypress(Builder b, int x, int z) {
        b.set(x, -1, z, Blocks.GRASS_BLOCK.defaultBlockState());
        for (int y = 0; y < 6; y++) b.set(x, y, z, Blocks.SPRUCE_LOG.defaultBlockState());
        for (int y = 2; y <= 7; y++)
            for (Direction d : Direction.Plane.HORIZONTAL)
                if (y < 7 || d == Direction.NORTH) b.soft(x + d.getStepX(), y, z + d.getStepZ(), leaves(Blocks.SPRUCE_LEAVES));
        b.set(x, 6, z, leaves(Blocks.SPRUCE_LEAVES));
        b.set(x, 7, z, leaves(Blocks.SPRUCE_LEAVES));
    }

    /**
     * A kerb lamp, half a block high: a quartz slab on a smooth quartz pad, with a warm strip laid flush
     * in the paving beside it on the side toward the town's axis. Nothing upright, nothing like a stone.
     */
    static void post(Builder b, int x, int z) {
        b.set(x, -1, z, QUARTZ);
        b.set(x, 0, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
        b.set(x - Integer.signum(x), 0, z, strip(Direction.UP, false));
    }

    /**
     * A warm light you can see by day: a lantern standing on a one-high quartz pillar on a quartz pad.
     */
    static void bollard(Builder b, int x, int z) {
        b.set(x, -1, z, QUARTZ);
        b.set(x, 0, z, Blocks.QUARTZ_PILLAR.defaultBlockState());
        b.set(x, 1, z, Blocks.LANTERN.defaultBlockState());
    }

    private static BlockState rimSlab() {
        return Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
    }

    /**
     * A boulevard kerb planter at (x, z), |x| = 4: a flowering azalea or a white tulip in a flush bed of
     * grass, held in a low smooth-quartz slab rim on its other three sides and open to the boulevard,
     * where a warm strip lies flush on the kerb in front of it. The rim never displaces anything already
     * standing there.
     */
    static void kerbPlanter(Builder b, int x, int z, boolean tulip) {
        int o = Integer.signum(x);
        b.set(x, -1, z, Blocks.GRASS_BLOCK.defaultBlockState());
        b.set(x, 0, z, (tulip ? Blocks.WHITE_TULIP : Blocks.FLOWERING_AZALEA).defaultBlockState());
        for (int dz = -1; dz <= 1; dz++) {
            if (dz != 0) b.soft(x, 0, z + dz, rimSlab());
            b.soft(x + o, 0, z + dz, rimSlab());
        }
        b.set(x - o, 0, z, strip(Direction.UP, false));
    }

    /** A kerb planter: an azalea bush (flowering or not) in a square of grass let into the paving. */
    static void azalea(Builder b, int x, int z, boolean flowering) {
        b.set(x, -1, z, Blocks.GRASS_BLOCK.defaultBlockState());
        b.set(x, 0, z, (flowering ? Blocks.FLOWERING_AZALEA : Blocks.AZALEA).defaultBlockState());
    }

    /**
     * A 3x3 flower bed, one high: a grass bed flush with the paving behind a low smooth-quartz slab rim,
     * and one flower in the middle.
     */
    static void planter(Builder b, int x, int z) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                boolean rim = Math.abs(dx) == 1 || Math.abs(dz) == 1;
                b.set(x + dx, -1, z + dz, Blocks.GRASS_BLOCK.defaultBlockState());
                b.set(x + dx, 0, z + dz, rim ? rimSlab() : AIR);
            }
        b.set(x, 0, z, b.pick(x, 1, z, 93, Blocks.LILY_OF_THE_VALLEY, Blocks.OXEYE_DAISY, Blocks.WHITE_TULIP, Blocks.AZURE_BLUET).defaultBlockState());
    }

    /**
     * A chalkboard notice: a dark oak wall sign facing {@code facing}, written in white and waxed so
     * nobody can change it. The text is loaded as data, since in worldgen the sign has no level to
     * send an update to.
     */
    static void sign(Builder b, int x, int y, int z, Direction facing, String... lines) {
        b.set(x, y, z, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.WallSignBlock.FACING, facing));
        signText(b, x, y, z, net.minecraft.world.item.DyeColor.WHITE, lines);
    }

    /** Writes waxed front text on the sign already standing at local (x, y, z). */
    static void signText(Builder b, int x, int y, int z, net.minecraft.world.item.DyeColor color, String... lines) {
        if (!b.inChunk(x, y, z)) return;
        if (!(b.level().getBlockEntity(b.world(x, y, z)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)) return;
        var text = new net.minecraft.world.level.block.entity.SignText().setColor(color);
        for (int i = 0; i < Math.min(4, lines.length); i++) text = text.setMessage(i, net.minecraft.network.chat.Component.literal(lines[i]));
        var registries = b.level().registryAccess();
        var tag = new net.minecraft.nbt.CompoundTag();
        net.minecraft.world.level.block.entity.SignText.DIRECT_CODEC
                .encodeStart(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), text)
                .result().ifPresent(t -> tag.put("front_text", t));
        tag.putBoolean("is_waxed", true);
        sign.loadWithComponents(tag, registries);
    }

    // ================================================================ S4 people

    /**
     * S4: a settler (disguised Facsimile) standing at local (x, y, z), going about its day round
     * {@code home} (local). They never sleep, never eat, and the Restless walk past them.
     */
    static void settler(Builder b, double x, int y, double z, int homeX, int homeZ) {
        net.minecraft.core.BlockPos home = b.world(homeX, 0, homeZ);
        b.entity(x, y, z, lvl -> com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get().create(lvl), f -> {
            f.setVariant(com.tmac2k.allclear.entity.FacsimileEntity.Variant.SETTLER);
            f.setRole(com.tmac2k.allclear.entity.FacsimileEntity.Role.SETTLER);
            f.setHome(new net.minecraft.core.BlockPos(home.getX(), home.getY() + y, home.getZ()));
        });
    }

    /**
     * S4: a settler in the gate forecourt at local (x, 0, z), turned to face down the road (local +z,
     * outward) at whoever is walking up it, and kept to its spot.
     */
    static void greeter(Builder b, double x, double z) {
        // Local +z (south, out of the gate) in world terms. Builder.world() rotates positions with
        // BlockPos.rotate, which agrees with Rotation.rotate on directions, and toYRot gives Minecraft's
        // yaw for that heading (0 = +z), so the settler looks out down the road at an arriving player.
        float yaw = b.rotation().rotate(Direction.SOUTH).toYRot();
        net.minecraft.core.BlockPos home = b.world((int) Math.floor(x), 0, (int) Math.floor(z));
        b.entity(x, 0, z, lvl -> com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get().create(lvl), f -> {
            f.setVariant(com.tmac2k.allclear.entity.FacsimileEntity.Variant.SETTLER);
            f.setRole(com.tmac2k.allclear.entity.FacsimileEntity.Role.SETTLER);
            f.setHome(home);
            // Held on the mark: a settler's day goal would walk it off into the town within seconds.
            f.setNoAi(true);
            f.setPersistenceRequired();
            f.setYRot(yaw);
            f.yRotO = yaw;
            f.setYHeadRot(yaw);
            f.yHeadRotO = yaw;
            f.setYBodyRot(yaw);
            f.yBodyRotO = yaw;
        });
    }

    /** Persistent leaves for planted (not wild) trees. */
    static BlockState leaves(Block block) {
        return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    static BlockState topSlab(Block slab) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }
}

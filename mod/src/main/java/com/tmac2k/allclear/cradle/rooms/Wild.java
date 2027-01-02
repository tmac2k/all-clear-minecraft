package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the years did above ground, drawn over the finished terrace: dirt and ivy on the white buildings, moss and seedlings
 * on their roofs, a wood of living and dead trees on the land round them, and what was left standing out there: the old
 * road, a fence full of gaps, two pylons (one down), a hut without a roof, a truck in the reeds. Nothing under ground, no
 * doorway, no ship's pad and no sun machine is touched. Trees keep inside one chunk, as they stand on land of any height.
 */
public final class Wild {
    private static final String GRASS = "minecraft:grass_block", COARSE = "minecraft:coarse_dirt", MOSS = "minecraft:moss_block", PODZOL = "minecraft:podzol",
            ROOTED = "minecraft:rooted_dirt", GRAVEL = "minecraft:gravel", MUD = "minecraft:mud", BARS = "minecraft:iron_bars", CHAIN = "minecraft:chain[axis=y]",
            PLATE = "allclear:hull_plate|minecraft:white_concrete", GRIMY = "allclear:hull_plate_grimy|minecraft:light_gray_concrete",
            SCORCHED = "allclear:hull_plate_scorched|minecraft:gray_concrete", TORN = "allclear:torn_hull_plate|minecraft:light_gray_concrete",
            TORN_ORANGE = "allclear:torn_hull_plate_orange|minecraft:orange_terracotta", ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete",
            STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete", RUST = "minecraft:terracotta", BROWN = "minecraft:brown_terracotta",
            WALL = "minecraft:andesite_wall", POST = "minecraft:polished_deepslate_wall", BRICK = "minecraft:stone_bricks", CRACKED = "minecraft:cracked_stone_bricks", MOSSY = "minecraft:mossy_stone_bricks",
            COBBLE = "minecraft:mossy_cobblestone", DRUM = "chipped:metal_barrel[facing=up]|minecraft:cauldron";
    private static final int X0 = CradlePlan.X0 - 28, X1 = 164, Z0 = CradlePlan.Z0 - 28, Z1 = 180;
    /** Where the fence runs: west, north and south. */
    private static final int WEST = -23, NORTH = 65, SOUTH = 158;

    private final Builder b;
    private final Kit c;

    private Wild(Builder b) {
        this.b = b;
        this.c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
    }

    public static void grow(Builder b) {
        boolean near = false;
        for (int x = X0; x <= X1 && !near; x += 4) for (int z = Z0; z <= Z1 && !near; z += 4) near = b.columnInChunk(x, z);
        if (!near) return;
        Wild w = new Wild(b);
        w.things();
        w.weather(-20, 70, 150, 152, false);
        w.land();
    }

    // ---------------------------------------------------------------- where things are

    private static boolean in(int x, int z, int x0, int z0, int x1, int z1) { return x >= x0 && x <= x1 && z >= z0 && z <= z1; }

    /** Within {@code by} blocks of a building, the yard or the deck. */
    private static boolean built(int x, int z, int by) {
        for (CradlePlan.Card card : CradlePlan.CARDS.values()) {
            if (!card.id().startsWith("T")) continue;
            for (CradlePlan.Box a : card.boxes()) if (in(x, z, a.x0() - by, a.z0() - by, a.x1() + by, a.z1() + by)) return true;
        }
        return false;
    }

    private static boolean plant(BlockState s) {
        return s.canBeReplaced() && s.getFluidState().isEmpty() || s.is(Blocks.VINE) || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.FLOWERS);
    }

    /** The highest block of the land in this column, or -999 if it is not being drawn. */
    private int land(int x, int z) {
        if (!b.columnInChunk(x, z)) return -999;
        int y = b.ground(x, z) - 1;
        while (y > 40 && (b.get(x, y, z).isAir() || plant(b.get(x, y, z)))) y--;
        return y;
    }

    private boolean free(int x, int y, int z) {
        BlockState s = b.get(x, y, z);
        return b.inChunk(x, y, z) && (s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty());
    }

    private static boolean full(BlockState s) { return s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO); }

    private static boolean soil(BlockState s) {
        return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT) || s.is(Blocks.DIRT);
    }

    private double n(int x, int y, int z, int salt) { return b.noise(x, y, z, 700 + salt); }

    private int roll(int x, int z, int salt, int n) { return (int) (n(x, 0, z, salt) * n); }

    // ---------------------------------------------------------------- the buildings

    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    /** Left alone: the sun deck and the sky round it, and the mountain. */
    private static boolean spared(int x, int z) { return in(x, z, 63, 69, 95, 87) || x > 150 || in(x, z, 65, 88, 87, 110); }

    /** The reservoir's outside, once its walls are up: they are put in whole, after everything else. */
    public static void dam(Builder b) { new Wild(b).weather(-19, 120, 9, 153, true); }

    private static boolean basin(int x, int z) { return in(x, z, -17, 122, 12, 151); }

    private void weather(int x0, int z0, int x1, int z1, boolean dam) {
        int[][] top = new int[X1 - X0 + 3][Z1 - Z0 + 3];
        for (int[] r : top) java.util.Arrays.fill(r, -999);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (!b.columnInChunk(x, z)) continue;
            int y = 145;
            while (y > 84) {
                BlockState s = b.get(x, y, z);
                if (!s.isAir() && !plant(s)) break;
                y--;
            }
            top[x - X0 + 1][z - Z0 + 1] = y;
        }
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            int t = top[x - X0 + 1][z - Z0 + 1];
            if (t == -999 || spared(x, z) || dam && basin(x, z)) continue;
            for (Direction s : SIDES) {
                int nx = x + s.getStepX(), nz = z + s.getStepZ(), nt = top[nx - X0 + 1][nz - Z0 + 1];
                if (nt <= t || spared(nx, nz) || dam && !basin(nx, nz)) continue;
                for (int y = Math.max(t + 1, 88); y <= nt; y++) face(nx, y, nz);
                ivy(x, z, t, nt, s, nx, nz);
            }
            if (!dam && t >= 103 && !in(x, z, 51, 122, 75, 145)) roof(x, t, z, top);
        }
    }

    /** A block that stands in the open: streaked and grimy, a few burnt or torn, some of the high glass out. */
    private void face(int x, int y, int z) {
        BlockState was = b.get(x, y, z);
        String id = BuiltInRegistries.BLOCK.getKey(was.getBlock()).getPath();
        double streak = n(x, Math.floorDiv(y, 7), z, 1), cloud = Geode.wave(x * 1.7 + z * 0.6, y * 1.3 + z * 1.1, 2.7), one = n(x, y, z, 2);
        boolean foot = y <= 101;
        switch (id) {
            case "hull_plate", "white_concrete" -> {
                if (cloud > 1.1 && one < 0.55) c.set(x, y, z, one < 0.1 ? TORN : SCORCHED);
                else if (streak < 0.34 || cloud > 0.5 || foot && one < 0.6) c.set(x, y, z, GRIMY);
            }
            case "hull_plate_orange" -> {
                if (cloud > 0.6 && one < 0.3) c.set(x, y, z, TORN_ORANGE);
            }
            case "hull_plate_slab" -> {
                BlockState g = Kit.state("allclear:hull_plate_grimy_slab");
                if (g != null && one < 0.35) b.set(x, y, z, g.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, was.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)));
            }
            case "framed_glass", "horizontal_framed_glass", "vertical_framed_glass", "tiled_glass" -> {
                // Panes gone in patches, and only where nothing could climb in; the dam's wheel house keeps its glass, and so does a sign.
                if (y >= 104 && !signed(x, y, z) && !in(x, z, -20, 118, 29, 152) && n(Math.floorDiv(x, 2), Math.floorDiv(y, 2), Math.floorDiv(z, 2), 3) < 0.2) c.set(x, y, z, "minecraft:air");
            }
            default -> { }
        }
    }

    /** Whether a sign may be hanging on this block: one stands beside it. */
    private boolean signed(int x, int y, int z) {
        for (Direction s : SIDES) if (b.get(x + s.getStepX(), y, z + s.getStepZ()).getBlock() instanceof net.minecraft.world.level.block.SignBlock) return true;
        return false;
    }

    /** Curtains from the edge of a roof, and runs up from the soil. Both stop at whatever is no plain wall: a door, a window sill, a sign. */
    private void ivy(int x, int z, int floor, int wall, Direction s, int nx, int nz) {
        var side = VineBlock.getPropertyForFace(s);
        int f = s.get2DDataValue();
        BlockState vine = Blocks.VINE.defaultBlockState().setValue(side, true);
        if (wall - floor >= 3 && n(Math.floorDiv(x, 4), f, Math.floorDiv(z, 4), 4) < 0.58 && n(x, f, z, 5) < 0.68) {
            int len = 3 + (int) (n(x, f, z, 6) * 9);
            int from = full(b.get(nx, wall, nz)) ? wall : wall - 1;                 // a rail stands on some edges
            for (int y = from; y > Math.max(floor, from - len); y--) {
                if (!b.get(x, y, z).isAir() || !full(b.get(nx, y, nz))) break;
                b.set(x, y, z, vine);
            }
        }
        if (soil(b.get(x, floor, z)) && n(Math.floorDiv(x, 5), f, Math.floorDiv(z, 5), 7) < 0.4 && n(x, f, z, 8) < 0.6) {
            int len = 2 + (int) (n(x, f, z, 9) * 6);
            for (int y = floor + 1; y <= Math.min(wall, floor + len); y++) {
                if (!free(x, y, z) || !full(b.get(nx, y, nz))) break;
                b.set(x, y, z, vine);
            }
        }
    }

    private static final java.util.Set<String> ROOFING = java.util.Set.of("hull_plate", "hull_plate_grimy", "hull_plate_dark", "hull_plate_orange", "smooth_stone", "white_concrete",
            "light_gray_concrete", "gray_concrete", "stone_bricks", "stone", "polished_andesite", "quartz_bricks", "smooth_quartz", "iron_block");

    /** Soil has gathered in the low corners of a roof; the rest has moss on it here and there. */
    private void roof(int x, int y, int z, int[][] top) {
        BlockState s = b.get(x, y, z);
        if (!ROOFING.contains(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath()) || !b.get(x, y + 1, z).isAir()) return;
        boolean wide = true, edge = false;
        for (Direction d : SIDES) {
            int t = top[x + d.getStepX() - X0 + 1][z + d.getStepZ() - Z0 + 1];
            wide &= t == -999 || t >= y;
            edge |= t > y;
        }
        double patch = Geode.wave(x * 2.1, z * 1.9, y * 0.7), one = n(x, y, z, 10);
        if (wide && patch > (edge ? 0.1 : 0.55)) {
            c.set(x, y, z, one < 0.7 ? MOSS : ROOTED);
            double g = n(x, y, z, 11);
            if (g < 0.4) c.set(x, y + 1, z, "minecraft:short_grass");
            else if (g < 0.52) c.set(x, y + 1, z, "minecraft:fern");
            else if (g < 0.6) c.set(x, y + 1, z, g < 0.56 ? "minecraft:azalea" : "minecraft:oak_leaves[persistent=true]");
        } else if (patch > 0.1 && one < 0.3) c.set(x, y + 1, z, "minecraft:moss_carpet");
        else if (!wide && one < 0.12) c.set(x, y + 1, z, "minecraft:oak_leaves[persistent=true]");
    }

    // ---------------------------------------------------------------- what was left out there

    private void things() {
        road();
        fence();
        board();
        pylons();
        hut();
        pipes();
        truck();
        pond();
        // Two cars that never left, beside the gate and behind the yard.
        for (int[] p : new int[][]{{-15, 117}, {-20, 114}, {-28, 117}, {-31, 113}}) roadside(p[0], p[1]);
        car(-6, 103, false);
        car(30, 74, true);
        car(52, 148, true);
    }

    /** The road goes on west of the gate, less of it with every step. */
    private void road() {
        for (int x = X0; x <= -5; x++) for (int z = 112; z <= 120; z++) {
            int y = land(x, z);
            if (y == -999) continue;
            double w = Geode.wave(x * 1.6, z * 1.9, 1.1), v = Geode.wave(x * 2.4, z * 1.3, 3.3), gone = (-5 - x) / 30.0;
            for (int k = 1; k <= 4; k++) if (free(x, y + k, z)) c.set(x, y + k, z, "minecraft:air");
            boolean verge = z == 112 || z == 120;
            if (w > 1.2 - gone * 1.3 || verge && v > 0) { c.set(x, y, z, v > 0.2 ? GRASS : COARSE); continue; }
            c.set(x, y, z, verge ? GRAVEL : z == 116 && Math.floorMod(x, 7) < 3 ? "minecraft:orange_terracotta" : v > 0.9 ? MUD : v > 0.5 ? GRAVEL : w < -0.5 ? CRACKED
                    : v < -0.9 ? MOSSY : "minecraft:smooth_stone");
        }
        // Its lamps: one still up, one broken off, one lying across the verge.
        post(-11, 121, 4);
        post(-17, 111, 2);
        int y = land(-27, 121);
        if (y != -999) c.set(-27, y + 1, 121, WALL);
        for (int z = 122; z <= 125; z++) {
            int h = land(-27, z);
            if (h != -999) c.set(-27, h + 1, z, "minecraft:polished_basalt[axis=z]");
        }
    }

    private void post(int x, int z, int high) {
        int y = land(x, z);
        if (y == -999) return;
        c.set(x, y, z, STEEL).fill(x, y + 1, z, x, y + high, z, WALL);
        if (high > 3) c.set(x, y + high + 1, z, ORANGE).set(x, y + high + 2, z, "minecraft:redstone_lamp[lit=false]");
    }

    /** Posts every six, mesh between them, and more gap than mesh in places. */
    private void fence() {
        for (int x = WEST; x <= 148; x++) for (int z : new int[]{NORTH, SOUTH}) fence(x, z, x - WEST);
        for (int z = NORTH; z <= SOUTH; z++) if (z < 111 || z > 121) fence(WEST, z, z - NORTH);
    }

    private void fence(int x, int z, int along) {
        int y = land(x, z);
        if (y == -999 || !full(b.get(x, y, z))) return;
        boolean post = Math.floorMod(along, 6) == 0;
        double state = n(Math.floorDiv(along, 6), x == WEST ? 1 : 2, z == SOUTH ? 1 : 0, 12), one = n(x, 1, z, 13);
        if (post) {
            int high = one < 0.2 ? 1 : 3;
            c.fill(x, y + 1, z, x, y + high, z, one > 0.82 ? STEEL : POST);
            if (high == 3 && one > 0.82) {
                Kit at = x == WEST ? Kit.at(b, x - 1, y + 2, z, Direction.WEST) : Kit.at(b, x, y + 2, z + (z == NORTH ? -1 : 1), z == NORTH ? Direction.NORTH : Direction.SOUTH);
                Lights.sign(at, "CRADLE-01/NO WAY IN/USE THE GATE");
            }
            return;
        }
        int high = state < 0.3 ? 0 : state < 0.5 ? 1 + (int) (one * 2) : 3;
        if (one < 0.06) high = Math.min(high, 1);
        if (high > 0) c.fill(x, y + 1, z, x, y + high, z, BARS);
        else if (one < 0.25) c.set(x, y + 1, z, "minecraft:iron_trapdoor[half=bottom]");
    }

    /** The name board by the road, for whoever comes from the west: half its plates are gone. */
    private void board() {
        for (int z : new int[]{103, 109}) c.fill(-10, 96, z, -10, 105, z, STEEL);
        for (int y = 102; y <= 106; y++) for (int z = 101; z <= 110; z++) {
            double one = n(1, y, z, 14);
            if (z > 107 && y > 104 || one < 0.12) { if (one > 0.05) c.set(-10, y, z, BARS); continue; }
            c.set(-10, y, z, y == 103 ? (one < 0.3 ? TORN_ORANGE : ORANGE) : one < 0.5 ? GRIMY : one < 0.6 ? SCORCHED : PLATE);
        }
        c.fill(-10, 104, 104, -10, 105, 106, PLATE);
        Lights.sign(Kit.at(b, -11, 105, 104, Direction.WEST), "CRADLE-01");
        Lights.sign(Kit.at(b, -11, 105, 105, Direction.WEST), "MINE AND/WORKSHOPS");
        Lights.sign(Kit.at(b, -11, 105, 106, Direction.WEST), "VISITORS:/REPORT AT/THE GATE");
        // The plates that fell.
        for (int[] p : new int[][]{{-12, 108}, {-13, 109}, {-12, 110}}) {
            int y = land(p[0], p[1]);
            if (y != -999) c.set(p[0], y + 1, p[1], "allclear:hull_plate_grimy_slab[type=bottom]|minecraft:smooth_stone_slab[type=bottom]");
        }
    }

    /** One pylon still up, its wires hanging; the next one flat on its side, its feet torn out of the ground. */
    private void pylons() {
        int x = 46, z = 78;
        for (int dx : new int[]{-2, 2}) for (int dz : new int[]{-2, 2}) {
            c.fill(x + dx, 99, z + dz, x + dx, 100, z + dz, BRICK).fill(x + dx, 101, z + dz, x + dx, 106, z + dz, STEEL);
            c.fill(x + dx / 2, 107, z + dz / 2, x + dx / 2, 114, z + dz / 2, BARS);
        }
        for (int y : new int[]{103, 106}) {
            c.fill(x - 1, y, z - 2, x + 1, y, z - 2, BARS).fill(x - 1, y, z + 2, x + 1, y, z + 2, BARS).fill(x - 2, y, z - 1, x - 2, y, z + 1, BARS).fill(x + 2, y, z - 1, x + 2, y, z + 1, BARS);
        }
        c.fill(x - 1, 107, z - 1, x + 1, 107, z + 1, STEEL).fill(x, 107, z, x, 118, z, STEEL);
        for (int y : new int[]{110, 114}) {
            c.fill(x, y, z - 5, x, y, z + 5, STEEL);
            for (int dz : new int[]{-5, 5}) c.fill(x, y - 1 - (y == 110 ? 4 : 2) - (dz > 0 ? 2 : 0), z + dz, x, y - 1, z + dz, CHAIN);
        }
        c.set(x, 119, z, "minecraft:redstone_lamp[lit=false]");
        // The fallen one, pointing at the first.
        for (int dz : new int[]{-2, 2}) c.fill(16, 99, z + dz, 17, 100, z + dz, BRICK).set(16, 101, z + dz, CRACKED).set(20, 99, z + dz, COARSE).set(19, 99, z + dz, COARSE);
        for (int u = 19; u <= 36; u++) {
            int half = u < 27 ? 2 : 1;
            boolean rib = Math.floorMod(u, 4) == 3;
            for (int dz = -half; dz <= half; dz++) {
                boolean rail = Math.abs(dz) == half;
                if (rail || rib) c.set(u, 100, z + dz, rail ? n(u, 0, dz, 15) < 0.25 ? RUST : STEEL : BARS);
                if (rail && u < 31 && (rib || n(u, 1, dz, 15) < 0.6)) c.set(u, 101, z + dz, BARS);
                if (rib && u < 27) c.set(u, 102, z + dz, n(u, 2, dz, 15) < 0.3 ? "minecraft:air" : STEEL);
            }
        }
        c.fill(33, 100, z - 5, 33, 100, z + 4, STEEL).set(33, 101, z + 4, BARS).fill(33, 101, z - 5, 33, 103, z - 5, STEEL);
        c.fill(34, 100, z + 5, 39, 100, z + 5, "minecraft:chain[axis=x]");
    }

    /** The weather hut: walls of every height, its roof on the floor, and an oak where the desk was. */
    private void hut() {
        int x0 = 3, x1 = 13, z0 = 76, z1 = 84;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            double w = Geode.wave(x * 2.2, z * 2.6, 0.4), one = n(x, 0, z, 16);
            c.set(x, 99, z, w > 0.9 ? MOSS : one < 0.4 ? CRACKED : one < 0.55 ? MOSSY : BRICK);
            boolean side = x == x0 || x == x1 || z == z0 || z == z1;
            if (!side) continue;
            if (z == z1 && (x == 8 || x == 9)) continue;                                      // the way in, from the yard side
            int high = Math.max(1, Math.min(5, 3 + (int) Math.round(1.6 * Geode.wave(x * 1.1, z * 1.1, 5.5))));
            if ((x == x0 || x == x1) && (z == z0 || z == z1)) high = 5;
            for (int y = 100; y < 100 + high; y++) {
                double k = n(x, y, z, 17);
                boolean window = y >= 101 && y <= 102 && (z == z0 && (x == 5 || x == 6 || x == 10 || x == 11) || x == x1 && (z == 79 || z == 80));
                c.set(x, y, z, window ? k < 0.5 ? BARS : "minecraft:air" : y == 100 ? STEEL : k < 0.2 ? SCORCHED : k < 0.65 ? GRIMY : PLATE);
            }
            if (high < 5 && one < 0.3) c.set(x, 100 + high, z, BARS);
        }
        // A corner of the roof still up, the rest of it in pieces below.
        c.fill(x0, 105, z0, x0 + 4, 105, z0 + 3, GRIMY).set(x0 + 4, 105, z0 + 3, "minecraft:air").set(x0 + 4, 105, z0 + 2, BARS).set(x0 + 3, 105, z0 + 3, BARS);
        c.fill(x0, 104, z0, x0 + 3, 104, z0, GRIMY).fill(x0, 104, z0, x0, 104, z0 + 3, GRIMY);
        for (int[] p : new int[][]{{9, 79, 2}, {10, 79, 1}, {10, 80, 1}, {11, 80, 2}, {11, 81, 1}, {9, 78, 1}, {12, 82, 1}}) {
            for (int y = 0; y < p[2]; y++) c.set(p[0], 100 + y, p[1], n(p[0], y, p[1], 18) < 0.5 ? GRIMY : COBBLE);
            if (p[2] == 1) c.set(p[0], 101, p[1], "allclear:hull_plate_grimy_slab[type=bottom]|minecraft:smooth_stone_slab[type=bottom]");
        }
        // What they measured with.
        c.fill(4, 100, 77, 4, 100, 79, "allclear:hull_plate_dark_slab[type=top]|minecraft:smooth_stone_slab[type=top]").set(4, 101, 77, "minecraft:lightning_rod[facing=up]");
        c.set(4, 101, 79, "minecraft:flower_pot").set(5, 100, 77, DRUM).set(4, 100, 81, "allclear:lab_case[facing=east]").put(4, 100, 81, "minecraft:spyglass", "minecraft:bread*6", "minecraft:paper*8", "minecraft:lightning_rod*2").set(4, 100, 82, "minecraft:cobweb").set(6, 100, 78, "minecraft:cobweb");
        c.set(4, 101, 78, "farmersdelight:canvas_sign[rotation=12]|minecraft:birch_sign[rotation=12]").write(4, 101, 78, "RAIN, WIND, SKY/twice a day./Ioan", net.minecraft.world.item.DyeColor.BLACK, false);
        c.set(7, 101, 85, "minecraft:air");
        Lights.sign(Kit.at(b, 7, 101, z1 + 1, Direction.SOUTH), "WEATHER HUT");
        // The oak.
        c.set(8, 99, 80, ROOTED).fill(8, 100, 80, 8, 107, 80, "minecraft:oak_log[axis=y]").set(7, 104, 80, "minecraft:oak_log[axis=x]").set(8, 105, 81, "minecraft:oak_log[axis=z]");
        for (int y = 105; y <= 109; y++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            double r = Math.hypot(dx, dz) + Math.abs(y - 107) * 0.9;
            if (r < 3.2 + n(8 + dx, y, 80 + dz, 19) * 0.6 && free(8 + dx, y, 80 + dz)) c.set(8 + dx, y, 80 + dz, "minecraft:oak_leaves[persistent=true]");
        }
    }

    /** Three lengths of drain the builders never laid. */
    private void pipes() {
        for (int i = 0; i < 2; i++) pipe(54, 61, 81 + i * 4, 100, i == 1);
        pipe(55, 60, 83, 103, false);
        Lights.sign(Kit.at(b, 62, 100, 84, Direction.EAST), "DRAIN, 9 OF 12");
        c.set(61, 100, 84, STEEL);
    }

    private void pipe(int x0, int x1, int z, int y, boolean broken) {
        for (int x = x0; x <= x1; x++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 2; dy++) {
            if (dz == 0 && dy == 1) continue;
            double one = n(x, y + dy, z + dz, 20);
            if (broken && x >= 58 && dy > 0 && one < 0.65) continue;
            c.set(x, y + dy, z + dz, one < 0.2 ? MOSSY : one < 0.4 ? "minecraft:andesite" : dy == 0 && one < 0.6 ? MOSS : "minecraft:smooth_stone");
        }
    }

    /** A mine truck, nose down at the edge of the water, its bed full of somebody's topsoil. */
    private void truck() {
        int z = 78;
        c.fill(122, 100, z, 131, 100, z + 3, STEEL).fill(122, 101, z, 127, 101, z + 3, GRIMY);
        for (int x = 122; x <= 127; x++) for (int dz = 0; dz <= 3; dz++) {
            boolean rim = x == 122 || x == 127 || dz == 0 || dz == 3;
            double one = n(x, 1, dz, 21);
            if (rim) c.set(x, 102, z + dz, one < 0.3 ? RUST : one < 0.45 ? BROWN : ORANGE);
            else c.set(x, 102, z + dz, one < 0.5 ? COARSE : MOSS).set(x, 103, z + dz, one < 0.3 ? "minecraft:fern" : one < 0.6 ? "minecraft:short_grass" : one < 0.8 ? "minecraft:azalea" : "minecraft:air");
        }
        c.fill(129, 101, z, 131, 103, z + 3, ORANGE).air(129, 101, z + 1, 130, 102, z + 2).fill(131, 102, z + 1, 131, 102, z + 2, "minecraft:glass_pane[north=true,south=true]").set(131, 102, z + 2, "minecraft:air");
        c.set(129, 103, z, TORN_ORANGE).set(131, 101, z + 3, RUST).set(130, 103, z + 3, RUST).set(130, 102, z, "minecraft:air").set(130, 102, z + 3, "minecraft:iron_trapdoor[half=bottom,facing=north,open=true]");
        c.set(129, 101, z + 1, "allclear:lab_case[facing=east]").put(129, 101, z + 1, "create:wrench", "create:brass_ingot*8", "minecraft:coal*32", "minecraft:music_disc_cat").set(130, 101, z + 2, "minecraft:fern").set(130, 100, z + 2, MOSS);
        c.fill(128, 101, z + 1, 128, 101, z + 2, BARS);
        for (int x : new int[]{123, 126, 130}) for (int dz : new int[]{-1, 4}) if (x != 126 || dz != 4) c.set(x, 100, z + dz, "minecraft:polished_blackstone").set(x, 99, z + dz, MUD);
        c.set(125, 100, z + 6, "minecraft:polished_blackstone_slab[type=bottom]");                 // the wheel that came off
        Lights.sign(Kit.at(b, 125, 102, z + 4, Direction.SOUTH), "TRUCK 3/NO BRAKES/WENDELL");
    }

    /** Rain has nowhere to go behind the ore works: reeds, lilies, a drum and a crate. */
    private void pond() {
        for (int x = 133; x <= 148; x++) for (int z = 73; z <= 85; z++) {
            double r = Math.hypot((x - 140.5) / 6.6, (z - 79) / 4.8) + 0.07 * Geode.wave(x * 2.2, z * 2.4, 1.9);
            if (r < 0.85) {
                c.set(x, 97, z, "minecraft:clay").set(x, 98, z, r < 0.5 ? "minecraft:water" : MUD).set(x, 99, z, "minecraft:water");
                if (roll(x, z, 22, 100) < 14) c.set(x, 100, z, "minecraft:lily_pad");
            } else if (r < 1.12) {
                c.set(x, 98, z, "minecraft:dirt").set(x, 99, z, roll(x, z, 23, 10) < 6 ? MUD : GRASS);
                if (r < 1.0 && roll(x, z, 24, 10) < 5) {
                    boolean wet = false;
                    for (Direction s : SIDES) wet |= Math.hypot((x + s.getStepX() - 140.5) / 6.6, (z + s.getStepZ() - 79) / 4.8) + 0.07 * Geode.wave((x + s.getStepX()) * 2.2, (z + s.getStepZ()) * 2.4, 1.9) < 0.85;
                    if (wet) c.fill(x, 100, z, x, 101 + roll(x, z, 25, 2), z, "minecraft:sugar_cane");
                }
            }
        }
        c.set(139, 99, 80, DRUM).set(143, 99, 77, "allclear:lab_case[facing=west]").put(143, 99, 77, "minecraft:fishing_rod", "minecraft:string*12", "minecraft:lily_pad*4", "minecraft:raw_gold*6").set(142, 99, 77, "minecraft:mangrove_roots");
    }

    /** A car on the old road, where its whole length lies in one chunk: the land is of any height out there. */
    private void roadside(int x0, int z0) {
        int y = -999;
        for (int x = x0; x < x0 + 4; x++) for (int z = z0; z < z0 + 2; z++) {
            int h = land(x, z);
            if (h == -999) return;
            y = Math.max(y, h);
        }
        for (int x = x0; x < x0 + 4; x++) for (int z = z0; z < z0 + 2; z++) c.fill(x, land(x, z) + 1, z, x, Math.max(land(x, z) + 1, y), z, COARSE);
        car(x0, y + 1, z0, true);
    }

    private void car(int x0, int z0, boolean alongX) { car(x0, 100, z0, alongX); }

    /** A wreck four long and two wide, as they stand in the city's streets. */
    private void car(int x0, int y, int z0, boolean alongX) {
        for (int i = 0; i < 4; i++) for (int j = 0; j < 2; j++) {
            int x = alongX ? x0 + i : x0 + j, z = alongX ? z0 + j : z0 + i;
            double one = n(x, 0, z, 26);
            c.set(x, y - 1, z, one < 0.5 ? COARSE : GRAVEL).set(x, y, z, one < 0.35 ? RUST : one < 0.5 ? BROWN : x0 < 0 ? "minecraft:light_gray_terracotta" : "minecraft:cyan_terracotta");
            if (i == 0 || i == 3) c.set(x, y + 1, z, "minecraft:iron_trapdoor[half=bottom]");
            else if (i == 1) c.set(x, y + 1, z, one < 0.5 ? "minecraft:glass_pane" : "minecraft:air");
            else c.set(x, y + 1, z, one < 0.3 ? "minecraft:iron_trapdoor[half=top]" : "minecraft:light_gray_terracotta").set(x, y + 2, z, one < 0.6 ? "minecraft:moss_carpet" : "minecraft:air");
        }
    }

    // ---------------------------------------------------------------- the land itself

    private void land() {
        // Trees first, one try to every patch of seven by seven, so that they stand apart.
        for (int px = Math.floorDiv(X0, 7); px <= 150 / 7; px++) for (int pz = Math.floorDiv(Z0, 7); pz <= Z1 / 7; pz++) {
            int x = px * 7 + 1 + roll(px, pz, 30, 5), z = pz * 7 + 1 + roll(px, pz, 31, 5);
            if (x < X0 + 3 || x > 148 || z < Z0 + 3 || z > Z1 - 3 || !clear(x, z, 3)) continue;
            double wood = Geode.wave(x * 0.5, z * 0.55, 0.6);
            if (n(px, 2, pz, 32) < 0.52 + 0.28 * wood) tree(x, z, n(px, 3, pz, 33));
        }
        for (int x = X0; x <= X1; x++) for (int z = Z0; z <= Z1; z++) {
            int y = land(x, z);
            if (y == -999 || built(x, z, 0) || !b.get(x, y, z).is(Blocks.GRASS_BLOCK)) continue;
            if (x < -4 && z >= 113 && z <= 119) {
                if (n(x, 0, z, 34) < 0.55 && free(x, y + 1, z)) c.set(x, y + 1, z, "minecraft:short_grass");
                continue;
            }
            cover(x, y, z);
        }
    }

    /** Room for a tree: nothing built within reach, and its whole crown inside the chunk being drawn. */
    private boolean clear(int x, int z, int r) {
        for (int i : new int[]{-r, r}) for (int k : new int[]{-r, r}) if (!b.columnInChunk(x + i, z + k)) return false;
        if (built(x, z, 3) || in(x, z, X0, 108, -4, 124) || in(x, z, 0, 73, 64, 88) || in(x, z, 119, 70, 150, 88) || in(x, z, 60, 64, 98, 88) || in(x, z, -14, 99, -4, 112)) return false;
        return Math.abs(z - NORTH) > 2 && Math.abs(z - SOUTH) > 2 && Math.abs(x - WEST) > 2 && soil(b.get(x, land(x, z), z));
    }

    private void leaf(int x, int y, int z, String kind) {
        if (free(x, y, z) && !built(x, z, 1)) c.set(x, y, z, "minecraft:" + kind + "_leaves[persistent=true]");
    }

    private void blob(int x, int y, int z, double r, String kind) {
        int k = (int) Math.ceil(r);
        for (int dx = -k; dx <= k; dx++) for (int dy = -k; dy <= k; dy++) for (int dz = -k; dz <= k; dz++)
            if (Math.sqrt(dx * dx + dy * dy * 1.7 + dz * dz) < r - 0.5 + 0.6 * n(x + dx, y + dy, z + dz, 35)) leaf(x + dx, y + dy, z + dz, kind);
    }

    private void tree(int x, int z, double kind) {
        int y = land(x, z), h = 5 + roll(x, z, 36, 5);
        c.set(x, y, z, ROOTED);
        if (kind < 0.36) {                                                                        // an oak, hung with vines
            c.fill(x, y + 1, z, x, y + h, z, "minecraft:oak_log[axis=y]");
            blob(x, y + h, z, 3.1, "oak");
            blob(x + 1, y + h + 2, z, 2.1, "oak");
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (Direction s : SIDES) {
                if (n(x + dx, s.get2DDataValue(), z + dz, 37) > 0.16 || !b.get(x + dx, y + h - 1, z + dz).isAir() || !b.get(x + dx + s.getStepX(), y + h - 1, z + dz + s.getStepZ()).is(Blocks.OAK_LEAVES)) continue;
                for (int k = 0; k < 2 + roll(x + dx, z + dz, 38, 4) && b.get(x + dx, y + h - 1 - k, z + dz).isAir(); k++)
                    b.set(x + dx, y + h - 1 - k, z + dz, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(s), true));
            }
        } else if (kind < 0.52) {
            c.fill(x, y + 1, z, x, y + h + 1, z, "minecraft:spruce_log[axis=y]");
            for (int k = 2; k <= h + 2; k++) {
                int r = k > h ? 1 : k % 2 == 0 ? k < h / 2 + 2 ? 3 : 2 : 1;
                for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (Math.abs(dx) + Math.abs(dz) <= r + (r > 1 ? 1 : 0)) leaf(x + dx, y + k, z + dz, "spruce");
            }
            leaf(x, y + h + 3, z, "spruce");
        } else if (kind < 0.64) {
            c.fill(x, y + 1, z, x, y + h, z, "minecraft:birch_log[axis=y]");
            blob(x, y + h, z, 2.4, "birch");
        } else if (kind < 0.82) {                                                                  // dead where it stands
            c.fill(x, y + 1, z, x, y + h, z, "minecraft:spruce_log[axis=y]").fill(x, y + h + 1, z, x, y + h + 2, z, "minecraft:spruce_fence");
            for (int i = 0; i < 7; i++) {
                Direction s = SIDES[roll(x + i, z, 39, 4)];
                int at = y + h + 1 - i, len = 1 + roll(x + i, z + 1, 39, 2) + (i > 2 ? 1 : 0);
                if (at < y + 3) break;
                for (int k = 1; k <= len; k++) c.set(x + s.getStepX() * k, at, z + s.getStepZ() * k, "minecraft:spruce_fence");
                if (i % 2 == 0) c.set(x + s.getStepX() * len, at + 1, z + s.getStepZ() * len, "minecraft:spruce_fence");
            }
        } else if (kind < 0.92) {                                                                  // and one that came down
            c.fill(x - 3, y + 1, z, x - 3, y + 2, z, "minecraft:oak_log[axis=y]");
            for (int i = -1; i <= 3; i++) {
                int g = land(x + i, z);
                if (Math.abs(g - y) > 1) break;
                c.set(x + i, y + 1, z, "minecraft:oak_log[axis=x]");
                if (free(x + i, y + 2, z) && n(x + i, 4, z, 40) < 0.7) c.set(x + i, y + 2, z, "minecraft:moss_carpet");
            }
        } else for (int dx = -2; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {                   // or a boulder
            int g = land(x + dx, z + dz), t = 2 - Math.abs(dx) / 2 - Math.abs(dz);
            for (int k = 0; k <= t; k++) c.set(x + dx, g + k, z + dz, n(x + dx, k, z + dz, 41) < 0.5 ? COBBLE : n(x + dx, k, z + dz, 41) < 0.8 ? "minecraft:stone" : "minecraft:andesite");
        }
    }

    private static final String[] FLOWERS = {"oxeye_daisy", "cornflower", "azure_bluet", "dandelion", "allium"};

    /** What grows on one block of open land: thickets, tall meadow, bare earth and moss, each in its own patches. */
    private void cover(int x, int y, int z) {
        if (!free(x, y + 1, z)) return;
        double lush = Geode.wave(x * 0.9, z * 1.1, 0.3), dry = Geode.wave(x * 1.3, z * 0.9, 4.1), one = n(x, 5, z, 42);
        boolean leaves = false;
        for (int k = 2; k <= 9 && !leaves; k++) leaves = b.get(x, y + k, z).is(net.minecraft.tags.BlockTags.LEAVES);
        if (leaves && one < 0.5) c.set(x, y, z, one < 0.3 ? PODZOL : ROOTED);
        else if (dry > 1.05) c.set(x, y, z, one < 0.55 ? COARSE : one < 0.75 ? GRAVEL : ROOTED);
        else if (lush > 1.1 && one < 0.6) c.set(x, y, z, MOSS);
        double g = n(x, 6, z, 43);
        boolean bare = dry > 1.05;
        if (bare) {
            if (g < 0.12 && !b.get(x, y, z).is(Blocks.GRAVEL)) c.set(x, y + 1, z, "minecraft:dead_bush");
            else if (g < 0.3 && soil(b.get(x, y, z))) c.set(x, y + 1, z, "minecraft:short_grass");
            return;
        }
        double tall = lush > 0.9 ? 0.34 : lush > 0.1 ? 0.14 : 0.03, low = lush > -0.5 ? 0.3 : 0.14;
        if (g < tall && free(x, y + 2, z)) {
            String p = one < 0.72 ? "minecraft:tall_grass" : "minecraft:large_fern";
            c.set(x, y + 1, z, p + "[half=lower]").set(x, y + 2, z, p + "[half=upper]");
        } else if (g < tall + low) c.set(x, y + 1, z, "minecraft:short_grass");
        else if (g < tall + low + 0.1) c.set(x, y + 1, z, "minecraft:fern");
        else if (g < tall + low + 0.14) c.set(x, y + 1, z, "minecraft:" + FLOWERS[Math.floorMod(Math.floorDiv(x, 6) + Math.floorDiv(z, 5), FLOWERS.length)]);
        else if (lush > 0.7 && g < tall + low + 0.21) {
            c.set(x, y + 1, z, one < 0.5 ? "minecraft:oak_leaves[persistent=true]" : "minecraft:azalea_leaves[persistent=true]");
            if (one < 0.25 && free(x, y + 2, z)) c.set(x, y + 2, z, "minecraft:oak_leaves[persistent=true]");
        } else if (g < tall + low + 0.23) c.set(x, y + 1, z, one < 0.5 ? "minecraft:azalea" : "minecraft:moss_carpet");
    }
}

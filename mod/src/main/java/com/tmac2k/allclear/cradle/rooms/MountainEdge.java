package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;

/**
 * T11, Mountain edge, open air. The face of the mountain at the east end of the road: a white collar with an orange ring
 * round the tunnel mouth, 01 over it, and eight blocks in a pair of steel doors that stay shut. Not a way in: solid rock
 * behind. The stream comes down the south side in its channel. Lab coordinates.
 */
public final class MountainEdge {
    public static final CradleSpec SPEC = new CradleSpec()
            .hero(152, 105, 116)
            .clear(150, 100, 114, 157, 104, 118, "the road into the tunnel mouth, up to the closed doors")
            .target("before the doors", 157, 100, 115).target("picnic table", 151, 100, 112)
            .allow("minecraft:stone", "minecraft:andesite", "minecraft:tuff", "minecraft:deepslate", "minecraft:spruce_leaves")
            .view("road-far", 125, 100, 116, 153, 105, 116).view("doors", 153, 100, 115, 160, 102, 116)
            .view("picnic", 147, 100, 107, 154, 104, 117).view("stream", 149, 100, 125, 155, 102, 119);

    private static final String STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", COLLAR = "minecraft:white_concrete", RING = "minecraft:orange_concrete",
            GLOW = "minecraft:ochre_froglight", BOARD = "minecraft:gray_concrete", LETTER = "minecraft:smooth_quartz", PALE = "minecraft:smooth_stone",
            CUT = "minecraft:polished_andesite", GRASS = "minecraft:grass_block", MOSS = "minecraft:moss_block", COARSE = "minecraft:coarse_dirt",
            BARS = "minecraft:iron_bars[north=true,south=true]", WALL = "minecraft:andesite_wall", AIR = "minecraft:air";

    private MountainEdge() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        mountain(c);
        apron(c);
        collar(c);
        name(c);
        tunnel(c);
        doors(c);
        kit(c);
        stream(c);
        net(c);
        finds(c);
        growth(c);
    }

    // ---------------------------------------------------------------- the rock

    private static double wave(double a, double d, double phase) { return Geode.wave(a, d, phase); }

    /** Four shades of natural stone, in bands that dip a little, as a cut face shows them. */
    private static String rock(int x, int y, int z) {
        double n = y * 0.9 + wave(x * 0.8, z * 0.9, 1.4) * 1.6 + x * 0.15;
        return switch (Math.floorMod((int) Math.floor(n / 2.3), 5)) {
            case 0 -> "minecraft:deepslate";
            case 1, 3 -> "minecraft:stone";
            case 2 -> "minecraft:andesite";
            default -> "minecraft:tuff";
        };
    }

    /** {x, z, ledge height} of the small trees. */
    private static final int[][] TREES = {{157, 111, 107}, {162, 121, 107}, {164, 113, 106}, {158, 122, 106}, {161, 110, 106}, {165, 119, 105}, {156, 121, 106}};

    /** The highest rock block of a column: high behind the collar, ragged to the sides and the back. */
    private static int top(int x, int z) {
        for (int[] t : TREES) if (t[0] == x && t[1] == z) return t[2];
        if (x <= 155 && z >= 112 && z <= 120) return Math.min(111, 110 + (int) Math.round(wave(x * 2.7, z * 2.2, 5.5) * 0.9));
        int h = 108 + Math.min(2, (x - 154) / 2) + (int) Math.round(wave(x * 2.1, z * 2.3, 0.3));
        int d = Math.max(112 - z, z - 120);
        if (d > 0) h -= new int[]{0, 1, 3, 5, 7}[Math.min(4, d)] + (wave(x * 3.1, z * 1.7, 2.2) > 0.2 ? 1 : 0);
        if (x > 162) h -= (x - 162) + (wave(x * 1.7, z * 3.0, 4.0) > 0.3 ? 1 : 0);
        return Math.min(111, h);
    }

    /** The same past the box's back: one more step down. */
    private static int height(int x, int z) { return x == 167 ? top(166, z) - 3 - (z % 3) : top(x, z); }

    /** Where the face stands at a height: it steps back into ledges and juts out again over them. */
    private static int face(int y, int z) {
        if (z >= 112 && z <= 120) return 154;
        if (z <= 109 || z >= 123) return 154 + Math.floorMod(y / 2 + z, 3);   // the ragged ends of the cliff
        if (z <= 111) return y == 109 ? 153 : y >= 110 ? 155 : 154;                 // north: a brow the net hangs under
        if (y <= 104) return 154;
        return y <= 106 ? 155 : y <= 108 ? 154 : 157;                               // south: a ledge, an overhang
    }

    private static void mountain(Kit c) {
        for (int x = 151; x <= 167; x++) for (int z = 108; z <= 124; z++) {
            // Air only as far as the site eases the land: past that the true mountain stays over the rock, so nothing is sliced.
            boolean box = x <= 164 && z >= 111 && z <= 121;
            if (x == 167 && (z <= 110 || z >= 122)) continue;
            int h = x >= 153 ? height(x, z) : 99;
            if (z < 110 || z > 122) {   // past the skin: rock only, laid on the land as it is
                for (int y = 99; y <= Math.min(111, h); y++) if (x >= 154 && x >= face(y, z)) c.set(x, y, z, rock(x, y, z));
                continue;
            }
            for (int y = 98; y <= 111; y++) {
                boolean solid = y <= 99 || x >= face(y, z) && y <= h;
                if (solid) c.set(x, y, z, rock(x, y, z));
                else if (box && y >= 100) c.set(x, y, z, AIR);
            }
        }
        // Drill marks: the halves of the bore holes left down the cut face.
        for (int y = 100; y <= 106; y++) {
            if (y <= top(154, 110)) c.set(154, y, 110, CUT);
            if (y <= 103 && y <= top(154, 122)) c.set(154, y, 122, CUT);
        }
        for (int y = 104; y <= 106; y++) c.set(155, y, 122, CUT);
        for (int y = 106; y <= 108; y++) c.set(154, y, 111, CUT);
        // Boulders at the foot of the south side, so that it is no clean cut.
        c.set(153, 99, 122, "minecraft:stone").set(153, 100, 122, "minecraft:mossy_cobblestone").set(153, 101, 122, "minecraft:andesite");
    }

    // ---------------------------------------------------------------- the road up to the mouth

    private static void apron(Kit c) {
        for (int x = 149; x <= 153; x++) for (int z = 110; z <= 121; z++) {
            double w = wave(x * 1.3, z * 1.7, 1.3);
            boolean road = z >= 113 && z <= 119;
            if (x == 149 && !road) continue;
            c.set(x, 99, z, road ? (z == 113 || z == 119 ? "minecraft:gravel" : w < -0.9 ? "minecraft:cracked_stone_bricks" : w > 0.9 ? CUT : PALE)
                    : w > 0.7 ? COARSE : w < -0.8 ? MOSS : GRASS);
        }
    }

    // ---------------------------------------------------------------- the hero

    /** Nine wide, eight high, two deep: white, then the orange ring with its lamps, then the five-wide mouth. */
    private static void collar(Kit c) {
        for (int x = 152; x <= 153; x++) {
            c.fill(x, 100, 112, x, 106, 120, COLLAR).fill(x, 107, 113, x, 107, 119, COLLAR);
            c.set(x, 107, 112, AIR).set(x, 107, 120, AIR);
            c.fill(x, 100, 113, x, 105, 119, RING);
            c.fill(x, 100, 114, x, 104, 118, AIR);
            // The mouth's corners are rounded off.
            c.set(x, 104, 114, RING).set(x, 104, 118, RING);
        }
        for (int y : new int[]{101, 103}) c.set(152, y, 113, GLOW).set(152, y, 119, GLOW);
        for (int z : new int[]{114, 116, 118}) c.set(152, 105, z, GLOW);
        c.fill(152, 99, 112, 153, 99, 120, PALE);
    }

    private static final String[] NOUGHT = {"###", "#.#", "#.#", "###"}, ONE = {".#.", "##.", ".#.", "###"};

    /** 01 in white on a black board over the collar, and the whole name on the board under it. */
    private static void name(Kit c) {
        c.fill(153, 108, 113, 153, 111, 119, BOARD);
        // The board is let into the rock: its ends are stone, not the same height.
        for (int y = 108; y <= 110; y++) {
            if (y < 110) c.set(153, y, 112, rock(153, y, 112));
            c.set(153, y, 120, rock(153, y, 120));
        }
        for (int r = 0; r < 4; r++) for (int i = 0; i < 3; i++) {
            if (NOUGHT[r].charAt(i) == '#') c.set(153, 111 - r, 113 + i, LETTER);
            if (ONE[r].charAt(i) == '#') c.set(153, 111 - r, 117 + i, LETTER);
        }
        String[] words = {" ", "CRADLE-01", " "};
        for (int i = 0; i < 3; i++) Lights.sign(c.to(151, 106, 115 + i).turned(Rotation.CLOCKWISE_90), words[i]);
        // On the collar's two legs: what it said when it was open, and what it says now.
        Lights.sign(c.to(151, 102, 120).turned(Rotation.CLOCKWISE_90), "CRADLE-01/HARD HATS/GOOD BOOTS/COME IN BY LIFT");
        Lights.sign(c.to(151, 102, 112).turned(Rotation.CLOCKWISE_90), "TUNNEL CLOSED./USE THE DEEP/LIFT OR ANY/LIFT");
    }

    private static void tunnel(Kit c) {
        // Lining: dark foot, pale wall, steel ribs and a roof with lamps.
        for (int x = 154; x <= 160; x++) {
            boolean rib = x == 156 || x == 159;
            for (int z : new int[]{113, 119}) c.set(x, 100, z, STEEL).fill(x, 101, z, x, 104, z, rib ? ORANGE : "minecraft:light_gray_concrete");
            c.fill(x, 105, 114, x, 105, 118, rib ? ORANGE : STEEL);
            c.fill(x, 100, 114, x, 104, 118, AIR);
            c.fill(x, 99, 113, x, 99, 119, PALE).set(x, 99, 114, "minecraft:gravel").set(x, 99, 118, "minecraft:gravel");
        }
        for (int x : new int[]{155, 158}) c.set(x, 105, 116, GLOW);
        // The drill marks go on inside.
        for (int x : new int[]{155, 158}) for (int z : new int[]{113, 119}) c.fill(x, 101, z, x, 103, z, CUT);
        // Rails from the road to the buffer stop.
        for (int x = 149; x <= 157; x++) c.set(x, 100, 116, "minecraft:rail[shape=east_west]");
        c.set(158, 100, 116, ORANGE);
    }

    /** two leaves, a steel post between them, an orange band and a painted sill, all flush. No handle, no button, and rock behind. */
    private static void doors(Kit c) {
        c.fill(160, 100, 114, 160, 104, 118, STEEL);
        c.fill(160, 100, 114, 160, 100, 118, "minecraft:yellow_concrete");
        c.fill(160, 101, 116, 160, 104, 116, "create:industrial_iron_block|minecraft:iron_block");
        for (int z : new int[]{114, 115, 117, 118}) c.set(160, 103, z, ORANGE);
        for (int z : new int[]{114, 118}) c.set(159, 104, z, "minecraft:lantern[hanging=true]");
        Lights.sign(c.to(159, 102, 116).turned(Rotation.CLOCKWISE_90), "TUNNEL CLOSED./USE THE DEEP/LIFT OR ANY/LIFT");
    }

    /** What the last shift left by the doors: cases of hard hats, a water drum and the tunnel bell. */
    private static void kit(Kit c) {
        c.set(155, 100, 114, "allclear:supply_case").set(155, 100, 118, "chipped:metal_barrel[facing=up]|minecraft:cauldron");
        c.set(159, 100, 114, "minecraft:bell[attachment=floor,facing=west]").set(159, 100, 118, "allclear:supply_case");
    }

    // ---------------------------------------------------------------- the stream

    /** A spring under the south ledge, a fall, and a channel at ground level: closed in, so that it stays in its bed. */
    private static void stream(Kit c) {
        for (int x = 151; x <= 154; x++) {
            c.set(x, 98, 121, "minecraft:stone").set(x, 99, 122, CUT).set(x, 99, 120, CUT);
            c.set(x, 99, 121, "minecraft:water");
        }
        c.set(150, 99, 121, CUT).set(155, 99, 121, CUT);
        for (int y = 100; y <= 105; y++) c.set(154, y, 122, rock(154, y, 122)).set(155, y, 121, rock(155, y, 121));
        c.set(153, 104, 121, "minecraft:mossy_cobblestone");
        for (int y = 100; y <= 103; y++) c.set(154, y, 121, "minecraft:water[level=8]");
        c.set(154, 104, 121, "minecraft:water");
        c.set(154, 105, 121, "minecraft:mossy_cobblestone");
    }

    // ---------------------------------------------------------------- the landslide net

    private static void net(Kit c) {
        for (int z = 110; z <= 111; z++) c.set(153, 99, z, "minecraft:stone").fill(153, 100, z, 153, 108, z, BARS);
        // The one very large rock it holds.
        c.fill(154, 101, 110, 154, 103, 111, "minecraft:mossy_cobblestone").set(153, 102, 111, "minecraft:cobblestone");
        Lights.note(c.to(152, 102, 111).turned(Rotation.CLOCKWISE_90), "LANDSLIDE NET/check after/rain. Tibor");
    }

    // ---------------------------------------------------------------- the finds

    private static void finds(Kit c) {
        // Bethan's picnic table: three places worn, one of them low.
        String top = "allclear:hull_plate_slab[type=top]|minecraft:smooth_stone_slab[type=top]";
        for (int x = 149; x <= 152; x++) c.set(x, 99, 110, x == 150 ? COARSE : GRASS);
        c.set(151, 100, 111, top).set(152, 100, 111, top);
        c.set(150, 100, 111, "bits_n_bobs:white_chair[facing=east]|minecraft:andesite_stairs[facing=west]");
        c.set(151, 100, 110, "bits_n_bobs:orange_chair[facing=south]|minecraft:andesite_stairs[facing=north]");
        c.set(152, 100, 110, "minecraft:smooth_stone_slab[type=bottom]");
        c.lay(151, 101, 111, "minecraft:bread", 1).lay(152, 101, 111, "minecraft:flower_pot", 0);
        Lights.note(c.to(150, 100, 110).turned(Rotation.CLOCKWISE_90), "THREE PLACES/one of them/low");

        // Ioan's first stake, never taken out.
        c.set(152, 99, 122, "minecraft:stone").set(152, 100, 122, "minecraft:andesite").set(152, 101, 122, WALL).set(152, 102, 122, "minecraft:orange_carpet");
        Lights.note(c.to(152, 100, 121).turned(Rotation.CLOCKWISE_180), "SURVEY STAKE/No. 1/I. Prys");

        // The old sign to the landing field.
        c.set(150, 99, 122, "minecraft:stone").set(150, 100, 121, WALL).set(150, 101, 121, STEEL);
        Lights.sign(c.to(150, 101, 120).turned(Rotation.CLOCKWISE_180), "LANDING FIELD/FOLLOW ROAD/1 KM/CRADLE-01");

        // Goat tracks: down to the water to drink.
        for (int[] p : new int[][]{{149, 119}, {150, 120}, {151, 120}}) c.set(p[0], 99, p[1], "minecraft:mud");
        c.set(152, 99, 120, COARSE).set(152, 100, 120, "minecraft:andesite");
        Lights.note(c.to(152, 100, 119).turned(Rotation.CLOCKWISE_180), "GOAT TRACKS");
    }

    // ---------------------------------------------------------------- grass and trees

    private static final String[] FLOWERS = {"oxeye_daisy", "cornflower", "dandelion", "azure_bluet", "moss_carpet", "azalea"};

    private static boolean treed(int x, int z) {
        for (int[] t : TREES) if (Math.abs(t[0] - x) <= 1 && Math.abs(t[1] - z) <= 1) return true;
        return false;
    }

    private static void growth(Kit c) {
        for (int x = 154; x <= 167; x++) for (int z = 108; z <= 124; z++) {
            if (x == 167 && (z <= 110 || z >= 122)) continue;
            int h = height(x, z);
            if (h < 100 || treed(x, z)) continue;
            // Bare rock at the brow; soil and grass behind it.
            if (x < face(h, z) || x < 156 && z >= 112 && z <= 120 || wave(x * 2.4, z * 2.0, 3.1) < -0.6 || h > 110) continue;
            c.set(x, h, z, wave(x * 1.9, z * 2.7, 0.8) > 0.7 ? MOSS : GRASS);
            int n = c.roll(x, h, z, 7, 100);
            if (n < 25) c.set(x, h + 1, z, "minecraft:short_grass");
            else if (n < 34) c.set(x, h + 1, z, "minecraft:fern");
            else if (n < 66) c.set(x, h + 1, z, "minecraft:" + FLOWERS[Math.floorMod(x + z * 2, FLOWERS.length)]);
        }
        // The ledge over the south side's foot.
        c.set(154, 104, 122, GRASS).set(154, 105, 122, "minecraft:fern");
        for (int i = 0; i < TREES.length; i++) {
            int x = TREES[i][0], z = TREES[i][1], y = TREES[i][2];
            String kind = i % 3 == 1 ? "oak" : "spruce", leaves = "minecraft:" + kind + "_leaves[persistent=true]";
            c.set(x, y, z, "minecraft:rooted_dirt").fill(x, y + 1, z, x, y + 2, z, "minecraft:" + kind + "_log[axis=y]");
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) c.set(x + dx, y + 2, z + dz, leaves);
                if (dx == 0 || dz == 0) c.set(x + dx, y + 3, z + dz, leaves);
            }
            c.set(x, y + 4, z, leaves);
        }
    }
}

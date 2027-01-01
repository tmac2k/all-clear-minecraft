package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Lights.Lamp;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * C1, Crystal Geode. Its card is in docs/cradle/rooms.md. A natural cave, not a box: the crystal stand on the north wall,
 * the pool in the middle, the roped path round it, the survey camp east and the striking stone west. Lab coordinates.
 */
public final class Geode {
    private static final String STRIKE = "C1:strike";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(214, 75, 89)
            .clear(211, 67, 94, 217, 68, 99, "the pool")
            .clear(208, 67, 101, 220, 68, 102, "the path south of the pool").clear(208, 67, 92, 209, 68, 102, "the path west of the pool")
            .clear(219, 67, 92, 220, 68, 102, "the path east of the pool").clear(208, 67, 92, 220, 68, 92, "the path under the crystals")
            .clear(212, 67, 103, 216, 70, 108, "the steps from the door")
            .clear(211, 70, 108, 217, 75, 108, "the doorway, cut after the room is drawn")
            .target("striking stone", 207, 68, 102).target("survey camp", 222, 68, 99).target("under the crystals", 213, 68, 92)
            .then(STRIKE, (level, at, on, player) -> {
                if (!on) return;
                level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2.0F, 0.7F);
                for (float pitch : new float[]{0.75F, 1.0F, 1.5F}) level.playSound(null, at, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.6F, pitch);
                level.playSound(null, at, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.8F, 1.6F);
            })
            .view("camp", 218, 68, 102, 225, 69, 98).view("crystals", 209, 68, 95, 216, 74, 87).view("stone", 209, 68, 104, 206, 69, 99);

    private Geode() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        rock(h);
        pool(h);
        steps(h);
        path(b, h);
        hero(h);
        clusters(h);
        drips(h);
        stone(h);
        camp(h);
        finds(h);
        struck(h);
        glow(h);
    }

    // ---------------------------------------------------------------- the shape of the cave

    /** Two waves of different lengths, about -1.6 to 1.6: neighbours never jump. */
    static double wave(double a, double c, double phase) {
        return Math.sin(a * 0.47 + c * 0.19 + phase) + 0.6 * Math.sin(a * 0.21 - c * 0.38 + phase * 2.3);
    }

    /** How far a wall stands in from the box, at a spot along it and a height. */
    private static double depth(int along, int y, double phase) {
        return Math.max(1.4, Math.min(4.6, 2.8 + 1.1 * wave(along, y, phase)));
    }

    /** Whether two faces leave this cell open once the crease between them is rounded with radius r. */
    static boolean round(double a, double c, double r) {
        return a >= r || c >= r || (r - a) * (r - a) + (r - c) * (r - c) <= r * r;
    }

    private static boolean camped(int x, int z) { return x >= 219 && z >= 95 && z <= 103; }

    private static boolean walk(int x, int z) {
        return (x >= 208 && x <= 220 && z >= 92 && z <= 102) || (x >= 212 && x <= 216 && z >= 103 && z <= 104)
                || (x >= 206 && x <= 208 && z >= 100 && z <= 103) || (x >= 220 && x <= 227 && z >= 96 && z <= 103);
    }

    /** How many blocks the ground stands above the cavern floor: none on the way, higher towards the walls. */
    private static int ground(int x, int z) {
        if (walk(x, z)) return 0;
        int edge = Math.min(Math.min(x - 200, 228 - x), Math.min(z - 84, 108 - z));
        int f = (edge <= 4 ? 2 : edge <= 6 ? 1 : 0) + (wave(x * 1.4, z * 1.4, 4.1) > 0.5 ? 1 : 0);
        // never more than one block up from the block beside the way
        for (int r = 1; r < f; r++)
            for (int i = -r; i <= r; i++) if (walk(x + i, z - r) || walk(x + i, z + r) || walk(x - r, z + i) || walk(x + r, z + i)) return r;
        return f;
    }

    /** Whether a cell of the cave is open. */
    static boolean open(int x, int y, int z) {
        if (x < 200 || x > 228 || z < 84 || z > 108 || y > 87 || y < 68 + ground(x, z)) return false;
        double west = x - 200 - depth(z, y, 0.4), east = 228 - x - depth(z, y, 2.9);
        double north = z - 84 - depth(x, y, 1.7), south = 108 - z - depth(x, y, 5.2);
        // The camp and the door are let into the rock.
        int camp = Math.max(Math.max(96 - z, z - 103), Math.max(y - 72, 0));
        if (x > 214) east = Math.max(east, 228 - x - 0.6 - camp);
        int door = Math.max(Math.max(211 - x, x - 217), Math.max(y - 75, 0));
        if (z > 101) south = Math.max(south, 108 - z - (double) door);
        double top = 87 - y - Math.max(0.6, 2.4 + 1.2 * wave(x, z, 3.3));
        if (west < 0 || east < 0 || north < 0 || south < 0 || top < 0) return false;
        boolean doorway = z > 101 && door == 0, inCamp = camped(x, z) && y <= 73;
        return round(west, north, 8) && (inCamp || round(east, north, 8) && round(east, south, 8)) && (doorway || inCamp || round(west, south, 8))
                && round(west, top, 6) && round(east, top, 6) && round(north, top, 6) && (doorway || round(south, top, 6));
    }

    /** Four close shades in big soft patches. */
    static String shade(int x, int y, int z) {
        double n = Math.sin(x * 0.23 + z * 0.11) + Math.sin(y * 0.33 + x * 0.09 + 2) + Math.sin(z * 0.21 - y * 0.16 + 4);
        return n < -0.8 ? "minecraft:deepslate" : n < 0.2 ? "minecraft:smooth_basalt" : n < 1.1 ? "minecraft:tuff" : "minecraft:cobbled_deepslate";
    }

    private static void rock(Kit h) {
        for (int x = 199; x <= 229; x++) for (int z = 83; z <= 109; z++) for (int y = 64; y <= 88; y++)
            h.set(x, y, z, open(x, y, z) ? "minecraft:air" : z < 92 && y > 70 && Math.abs(x - 214) < 10 ? "minecraft:deepslate" : shade(x, y, z));
    }

    // ---------------------------------------------------------------- pool, steps, path

    private static boolean wet(int x, int z) {
        return x >= 211 && x <= 217 && z >= 94 && z <= 99 && !((x == 211 || x == 217) && (z == 94 || z == 99));
    }

    private static void pool(Kit h) {
        for (int x = 211; x <= 217; x++) for (int z = 94; z <= 99; z++) {
            if (!wet(x, z)) continue;
            h.set(x, 66, z, "minecraft:polished_blackstone").set(x, 67, z, "minecraft:water");
        }
    }

    private static void steps(Kit h) {
        h.fill(210, 68, 107, 218, 69, 108, "minecraft:polished_deepslate");
        h.fill(212, 69, 108, 216, 69, 108, "minecraft:orange_concrete");
        for (int x = 212; x <= 216; x++) {
            h.set(x, 68, 106, "minecraft:polished_deepslate").set(x, 69, 106, "minecraft:polished_deepslate_stairs[facing=south,half=bottom]");
            h.set(x, 68, 105, "minecraft:polished_deepslate_stairs[facing=south,half=bottom]");
        }
        for (int x : new int[]{210, 211, 217, 218}) h.fill(x, 68, 106, x, 69, 106, shade(x, 68, 106));
        // The rail at the landing's two ends, a lamp on each.
        for (int x : new int[]{210, 218}) h.set(x, 70, 106, "minecraft:iron_bars").set(x, 70, 107, "minecraft:iron_bars").set(x, 71, 106, "minecraft:lantern");
    }

    private static void path(Builder b, Kit h) {
        for (int x = 206; x <= 220; x++) for (int z = 92; z <= 104; z++) {
            if (!walk(x, z) || wet(x, z)) continue;
            boolean rim = x >= 210 && x <= 218 && z >= 93 && z <= 100;
            h.set(x, 67, z, rim ? "minecraft:polished_deepslate" : "minecraft:gravel");
        }
        // The rope: posts with chains between, along the pool's two sides and its near edge.
        for (int x = 210; x <= 218; x++) h.set(x, 68, 100, x % 2 != 0 ? "minecraft:chain[axis=x]" : x == 210 ? "minecraft:iron_bars[east=true,north=true]"
                : x == 218 ? "minecraft:iron_bars[west=true,north=true]" : "minecraft:iron_bars[east=true,west=true]");
        for (int z = 94; z <= 99; z++) for (int x : new int[]{210, 218}) h.set(x, 68, z, z % 2 == 0 ? "minecraft:iron_bars[north=true,south=true]" : "minecraft:chain[axis=z]");
        // The posts again, as they are meant: drawn one at a time they drop their arms, and the chains hang on nothing.
        for (int x = 212; x <= 216; x += 2) join(b, x, 100, "east=true,west=true");
        join(b, 210, 100, "east=true,north=true");
        join(b, 218, 100, "west=true,north=true");
        for (int z = 94; z <= 98; z += 2) for (int x : new int[]{210, 218}) join(b, x, z, "north=true,south=true");
        for (int[] p : new int[][]{{210, 100}, {218, 100}, {210, 94}, {218, 94}}) h.set(p[0], 69, p[1], "minecraft:lantern");
    }

    private static void join(Builder b, int x, int z, String arms) {
        if (b.columnInChunk(x, z)) b.raw(x, 68, z, Kit.state("minecraft:iron_bars[" + arms + "]").rotate(b.rotation()));
    }

    // ---------------------------------------------------------------- crystals

    private static final String ORANGE = "minecraft:orange_stained_glass", YELLOW = "minecraft:yellow_stained_glass", WHITE = "minecraft:white_stained_glass";
    /** Core light, the glass facing the door, the glass at the sides, the stone. */
    private static final String[] AMBER = {"minecraft:shroomlight", ORANGE, "minecraft:honeycomb_block", "minecraft:calcite"},
            HONEY = {"minecraft:ochre_froglight", YELLOW, "minecraft:honeycomb_block", "minecraft:smooth_quartz"},
            MILK = {"minecraft:shroomlight", WHITE, "minecraft:smooth_quartz", "minecraft:calcite"},
            ROSE = {"minecraft:ochre_froglight", "minecraft:pink_stained_glass", WHITE, "minecraft:calcite"};

    /**
     * A leaning prism drawn along a line from a base to a tip, {@code thick} 1 to 3 at the foot and tapering to one: light
     * inside, glass and stone outside in long streaks. With a switch id the glass that faces south lights up with it.
     * {@code k} is a palette as above.
     */
    static void crystal(Kit h, int x0, int y0, int z0, int x1, int y1, int z1, int thick, String[] k, String id) {
        int n = Math.max(1, Math.max(Math.abs(y1 - y0), Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0))));
        boolean burns = y1 - y0 > 10;
        int px = x0, pz = z0;
        for (int i = 0; i <= n; i++) {
            double f = (double) i / n;
            int x = (int) Math.round(x0 + (x1 - x0) * f), y = (int) Math.round(y0 + (y1 - y0) * f), z = (int) Math.round(z0 + (z1 - z0) * f);
            int size = burns ? (f < 0.58 ? 3 : f < 0.86 ? 1 : 0) : thick == 3 ? (f < 0.5 ? 3 : f < 0.72 ? 2 : f < 0.86 ? 1 : 0) : thick == 2 ? (f < 0.65 ? 1 : 0) : 0;
            // Where the line leans, join each level to the one under it, or the thin end floats.
            if (size < 2 && (x != px || z != pz)) {
                h.set(px, y, pz, k[3]);
                if (x != px && z != pz) h.set(x, y, pz, k[3]);
            }
            px = x;
            pz = z;
            if (size == 0) {
                h.set(x, y, z, i == n || f > 0.9 ? k[1] : k[0]);
                continue;
            }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (size == 1 && dx != 0 && dz != 0) continue;                    // a plus
                if (size == 2 && (dx < 0 || dz < 0)) continue;                    // two by two
                if (dx == 0 && dz == 0) {
                    h.set(x, y, z, k[0]);
                    continue;
                }
                // The streaks: the same side of a crystal is the same stuff all the way up.
                boolean front = dz > 0 && dx >= 0, side = dz == 0;
                String skin = front ? k[1] : side ? k[2] : k[3];
                if (burns && dx == 0 && dz == 1 && y % 4 != 0) skin = k[0];
                h.set(x + dx, y, z + dz, skin);
                if (id != null && (front || side)) h.shows(x + dx, y, z + dz, id, skin, k[0]);
            }
        }
    }

    private static void hero(Kit h) {
        // The rocky foot the stand grows from.
        for (int x = 207; x <= 221; x++) for (int z = 85; z <= 91; z++) {
            double d = Math.hypot((x - 214) / 1.5, z - 87.5);
            int high = Math.min(3, (int) Math.round(3.4 - d * 0.8 + 0.4 * wave(x * 1.7, z * 1.7, 0.9)));
            for (int y = 68; y < 68 + high; y++) h.set(x, y, z, y == 67 + high && (x + 2 * z) % 5 < 2 ? "minecraft:calcite" : shade(x, y, z));
        }
        crystal(h, 216, 69, 90, 218, 75, 91, 2, MILK, null);
        crystal(h, 212, 69, 90, 210, 74, 91, 2, AMBER, null);
        crystal(h, 219, 69, 89, 223, 73, 91, 2, HONEY, null);
        crystal(h, 209, 69, 89, 205, 72, 91, 2, ROSE, null);
        crystal(h, 215, 69, 91, 216, 72, 91, 1, ROSE, null);
        crystal(h, 213, 69, 91, 212, 71, 91, 1, HONEY, null);
    }

    /** The crystals that light when the stone is struck: drawn last, so that nothing is set over a block that shows it. */
    private static void struck(Kit h) {
        crystal(h, 214, 69, 88, 213, 81, 90, 3, HONEY, STRIKE);
        crystal(h, 217, 69, 88, 221, 77, 89, 3, AMBER, STRIKE);
        crystal(h, 211, 69, 88, 207, 76, 89, 3, MILK, STRIKE);
        crystal(h, 205, 70, 99, 204, 73, 99, 2, MILK, STRIKE);
    }

    /** A bunch of short crystals growing out of the rock at a spot, along (dx, dy, dz). */
    static void bunch(Kit h, int x, int y, int z, int dx, int dy, int dz, int len, String[] k) {
        crystal(h, x, y, z, x + dx * len, y + dy * len, z + dz * len, 2, k, null);
        int sx = dx == 0 ? 1 : 0, sz = dx == 0 ? 0 : 1, less = Math.max(1, len - 1);
        for (int s : new int[]{1, -1}) {
            int a = x + s * sx, c = z + s * sz;
            // leaning away from the middle one, if it has rock or crystal to grow from
            if (!open(a - dx, y - dy, c - dz)) crystal(h, a, y, c, a + dx * less + s * sx, y + dy * less + (dy == 0 ? s : 0), c + dz * less + s * sz, 1, k, null);
        }
    }

    /** From a spot in the open, go on until rock: the last open cell. */
    static int[] wall(int x, int y, int z, int dx, int dy, int dz) {
        for (int i = 0; i < 30 && open(x + dx, y + dy, z + dz); i++) {
            x += dx;
            y += dy;
            z += dz;
        }
        return new int[]{x, y, z};
    }

    private static void clusters(Kit h) {
        String[][] k = {AMBER, HONEY, MILK, ROSE};
        // On the roof: x, z, length, colour.
        for (int[] c : new int[][]{{207, 91, 3, 1}, {221, 90, 2, 0}, {214, 96, 2, 2}, {205, 97, 2, 0}, {222, 93, 2, 2}, {210, 104, 1, 1}}) {
            int[] p = wall(c[0], 79, c[1], 0, 1, 0);
            bunch(h, p[0], p[1], p[2], 0, -1, 0, c[2], k[c[3]]);
        }
        // On the walls: where to look from, which way (x, z), length, colour.
        int[][] on = {{214, 75, 97, -1, 0, 2, 0}, {214, 74, 91, -1, 0, 1, 1}, {214, 73, 94, 1, 0, 2, 2}, {214, 78, 95, 1, 0, 1, 1},
                {206, 78, 95, 0, -1, 2, 0}, {222, 78, 95, 0, -1, 2, 1}};
        for (int[] c : on) {
            int[] p = wall(c[0], c[1], c[2], c[3], 0, c[4]);
            bunch(h, p[0], p[1], p[2], -c[3], 0, -c[4], c[5], k[c[6]]);
        }
        // Little ones in the rough ground.
        for (int[] c : new int[][]{{204, 94, 2}, {224, 91, 1}, {206, 105, 0}, {222, 106, 2}, {223, 88, 0}, {204, 102, 1}}) {
            int y = 68 + ground(c[0], c[1]);
            crystal(h, c[0], y, c[1], c[0], y + 2, c[1], 2, k[c[2]], null);
            crystal(h, c[0] + 1, y, c[1], c[0] + 2, y + 1, c[1], 1, k[c[2]], null);
        }
    }

    /** Dripstone from the roof and up from the rough ground, by a fixed roll. */
    private static void drips(Kit h) {
        for (int x = 202; x <= 226; x++) for (int z = 86; z <= 106; z++) {
            int r = h.roll(x, 0, z, 7, 17);
            if (r == 0) {
                int[] p = wall(x, 79, z, 0, 1, 0);
                if (!open(p[0], p[1], p[2])) continue;
                boolean two = h.roll(x, 1, z, 8, 2) == 0;
                h.set(x, p[1], z, "minecraft:pointed_dripstone[vertical_direction=down,thickness=" + (two ? "frustum" : "tip") + "]");
                if (two) h.set(x, p[1] - 1, z, "minecraft:pointed_dripstone[vertical_direction=down,thickness=tip]");
            } else if (r == 1 && ground(x, z) > 0 && !camped(x, z) && (z > 93 || x < 205 || x > 223)) {
                int y = 68 + ground(x, z);
                if (open(x, y, z)) h.set(x, y, z, "minecraft:pointed_dripstone[vertical_direction=up,thickness=tip]");
            }
        }
    }

    // ---------------------------------------------------------------- the striking stone

    private static void stone(Kit h) {
        h.fill(206, 67, 101, 208, 67, 102, "minecraft:orange_concrete").set(207, 67, 101, "minecraft:yellow_concrete").set(207, 67, 102, "minecraft:yellow_concrete");
        // The stone itself: a pale boss of rock with one clear crystal on it.
        h.fill(205, 68, 99, 206, 69, 100, "minecraft:calcite").set(206, 68, 101, "minecraft:diorite_wall");
        // The button's post beside the path.
        h.fill(207, 68, 100, 207, 70, 100, "minecraft:polished_andesite").set(207, 71, 100, "minecraft:lantern");
        h.set(207, 69, 101, "minecraft:polished_blackstone_button[face=wall,facing=south]").works(207, 69, 101, STRIKE, CradleControls.How.PRESS);
        Lights.sign(h.to(207, 70, 101), "STRIKE THE/STONE: THE/CRYSTALS CHIME");
    }

    // ---------------------------------------------------------------- the survey camp

    private static void camp(Kit h) {
        String frame = "create:metal_girder[axis=y]|minecraft:iron_bars", cloth = "minecraft:orange_wool";
        // Ground sheet.
        h.fill(222, 67, 97, 226, 67, 102, "minecraft:brown_terracotta").fill(223, 68, 100, 224, 68, 100, "minecraft:white_carpet");
        // Steel frame, orange cloth: eaves north and south, the ridge between.
        for (int[] p : new int[][]{{221, 97}, {226, 97}, {221, 102}, {226, 102}}) h.fill(p[0], 68, p[1], p[0], 69, p[1], frame);
        h.fill(221, 70, 97, 226, 70, 97, cloth).fill(221, 71, 98, 226, 71, 98, cloth).fill(221, 72, 99, 226, 72, 100, cloth)
                .fill(221, 71, 101, 226, 71, 101, cloth).fill(221, 70, 102, 226, 70, 102, cloth);
        h.fill(227, 68, 98, 227, 70, 101, cloth).fill(227, 71, 99, 227, 72, 100, cloth).fill(227, 71, 98, 227, 71, 101, cloth);
        h.set(223, 71, 99, "minecraft:lantern[hanging=true]").set(225, 71, 100, "minecraft:lantern[hanging=true]");
        // The vote, pinned up on a steel board at the back, and under it one apology.
        h.fill(222, 68, 97, 224, 70, 97, "create:industrial_iron_block|minecraft:gray_concrete");
        Lights.note(h.to(222, 70, 98), "Mine the geode/to make up the/load? No:/Gudrun, Ioan,");
        Lights.note(h.to(223, 70, 98), "Lupe, Sefa,/Pranab, Jun./Yes: Tibor.");
        Lights.note(h.to(224, 70, 98), "Left alone./25 April./G.A.");
        Lights.note(h.to(223, 69, 98), "I was counting/tonnes. Sorry./It is a nice/cave. - T.");
        // Table with samples.
        for (int x = 225; x <= 226; x++) for (int z = 98; z <= 99; z++) h.set(x, 68, z, "minecraft:iron_trapdoor[half=top]");
        h.lay(225, 69, 98, "minecraft:quartz", 1).lay(225, 69, 99, "minecraft:paper", 2).lay(226, 69, 99, "minecraft:honeycomb", 3);
        h.set(226, 69, 98, "minecraft:flower_pot").set(225, 68, 97, "minecraft:grindstone[face=floor,facing=south]").set(226, 68, 97, "minecraft:cauldron");
        // Stores, and a brew of tea going cold.
        h.set(226, 68, 101, "minecraft:barrel[facing=up]").put(226, 68, 101, "minecraft:bread", "minecraft:candle").set(226, 69, 101, "minecraft:brewing_stand");
        h.set(225, 68, 101, "minecraft:stonecutter[facing=west]");
        h.set(221, 68, 103, "minecraft:lantern");
        // Sefa's mattress, by the tent's near side.
        h.set(222, 68, 101, "minecraft:orange_bed[facing=east,part=foot]").set(223, 68, 101, "minecraft:orange_bed[facing=east,part=head]");
        // The telescope on its steel leg outside the tent, looking straight up.
        h.set(222, 68, 95, "minecraft:iron_bars").set(222, 69, 95, "create:industrial_iron_block|minecraft:gray_concrete").set(222, 70, 95, "minecraft:lightning_rod[facing=up]");
        h.set(222, 67, 95, "minecraft:yellow_concrete");
    }

    // ---------------------------------------------------------------- finds, piles, light

    private static void finds(Kit h) {
        // Cadi's: one picked crystal glued back, not quite straight.
        h.fill(213, 68, 91, 213, 69, 91, "minecraft:calcite").hang(213, 69, 92, "minecraft:quartz", 1);
        // Jun's proposal, cut small and low on a stone by the west wall.
        h.fill(204, 68, 103, 204, 69, 103, "minecraft:calcite");
        Lights.note(h.to(204, 69, 104), "lupe?//yours, jun");
        // Three falls of stone against the walls.
        for (int[] p : new int[][]{{203, 92}, {224, 89}, {223, 105}}) {
            int y = 68 + ground(p[0], p[1]);
            h.fill(p[0], 68, p[1], p[0] + 1, y, p[1], "minecraft:cobbled_deepslate").set(p[0], y + 1, p[1], "minecraft:cobbled_deepslate_slab[type=bottom]");
            h.set(p[0] + 1, y + 1, p[1], "minecraft:cobbled_deepslate_wall").fill(p[0] - 1, 68, p[1] + 1, p[0] + 1, y - 1, p[1] + 1, "minecraft:tuff");
            h.set(p[0], y, p[1] + 1, "minecraft:cobbled_deepslate_stairs[facing=north,half=bottom]").set(p[0] + 1, y, p[1] + 1, "minecraft:tuff_slab[type=bottom]");
            h.set(p[0] - 1, y, p[1], "minecraft:tuff_stairs[facing=east,half=bottom]");
        }
        // Survey stakes with an orange flag, and two work lamps left on the rock.
        for (int[] s : new int[][]{{206, 93}, {222, 92}}) {
            int y = 68 + ground(s[0], s[1]);
            h.set(s[0], y, s[1], "minecraft:iron_bars").set(s[0], y + 1, s[1], "minecraft:orange_banner[rotation=0]");
        }
        Lights.lamp(h.to(219, 68 + ground(219, 106), 106), Lamp.STAND, 0);
        Lights.lamp(h.to(204, 68 + ground(204, 97), 97), Lamp.STAND, 0);
        // The cave's name at the top of the steps.
        h.fill(218, 68, 107, 218, 72, 107, "minecraft:polished_andesite").set(218, 73, 107, "minecraft:lantern");
        Lights.sign(h.to(218, 71, 108), "CRYSTAL GEODE//LEFT ALONE");
    }

    /** Unseen light, so that nowhere a player stands is black; it is set only in open air, clear of the crystals. */
    private static void glow(Kit h) {
        for (int x = 203; x <= 227; x += 4) for (int z = 87; z <= 107; z += 4) {
            int y = 68 + ground(x, z) + 3;
            if (open(x, y, z) && (x < 207 || x > 221 || z > 100)) h.set(x, y, z, "minecraft:light[level=9]");
        }
    }
}

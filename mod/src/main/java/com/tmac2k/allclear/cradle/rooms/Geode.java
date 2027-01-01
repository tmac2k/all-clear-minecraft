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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
            .target("striking stone", 205, 68, 101).target("survey camp", 222, 68, 99).target("under the crystals", 213, 68, 92)
            .then(STRIKE, (level, at, on, player) -> {
                if (!on) return;
                level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2.0F, 0.7F);
                for (float pitch : new float[]{0.75F, 1.0F, 1.5F}) level.playSound(null, at, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.6F, pitch);
                level.playSound(null, at, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.8F, 1.6F);
            })
            .view("camp", 218, 68, 102, 225, 69, 98).view("crystals", 209, 68, 95, 216, 74, 87).view("stone", 207, 68, 103, 205, 70, 99);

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
        ledges(h);
        stone(h);
        camp(h);
        finds(h);
        glow(h);
        struck(h);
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
                || (x >= 205 && x <= 208 && z >= 100 && z <= 103) || (x >= 220 && x <= 227 && z >= 96 && z <= 103);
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
        // The stand has room of its own, its back broken so that it is no flat wall.
        int off = Math.abs(x - 214);
        if (off <= 12 - (z + y / 2) % 3 && z <= 92 && z >= 86 + (wave(x * 1.6, y * 1.6, 2.0) > 0.4 ? 1 : 0) && y <= 84 - off / 2) return true;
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
            h.set(x, y, z, open(x, y, z) ? "minecraft:air" : z < 92 && y > 69 && Math.abs(x - 214) < 13 ? (wave(x, y * 1.5, 1.1) > 0.3 ? "minecraft:cobbled_deepslate" : "minecraft:deepslate") : shade(x, y, z));
    }

    // ---------------------------------------------------------------- pool, steps, path

    private static boolean wet(int x, int z) {
        // rounded corners, and a rock into the water here and there
        if (x == 211 && z == 97 || x == 217 && z == 95 || x == 214 && z == 94) return false;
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
            h.set(x, 67, z, rim ? shade(x, 67, z) : "minecraft:gravel");
        }
        // Low stones on the far rim.
        for (int x : new int[]{212, 216, 217}) h.set(x, 68, 93, x == 217 ? "minecraft:tuff_slab" : "minecraft:cobbled_deepslate_slab");
        // A thin rope: a post every so often, chains between.
        for (int x = 211; x <= 217; x++) if (x != 214) h.set(x, 68, 100, "minecraft:chain[axis=x]");
        for (int z : new int[]{95, 96, 98, 99}) for (int x : new int[]{210, 218}) h.set(x, 68, z, "minecraft:chain[axis=z]");
        // The posts by hand: drawn one at a time they drop their arms, and the chains hang on nothing.
        join(b, 214, 100, "east=true,west=true");
        join(b, 210, 100, "east=true,north=true");
        join(b, 218, 100, "west=true,north=true");
        for (int x : new int[]{210, 218}) {
            join(b, x, 97, "north=true,south=true");
            join(b, x, 94, "south=true");
        }
        for (int[] p : new int[][]{{210, 100}, {218, 100}, {210, 94}, {218, 94}}) h.set(p[0], 69, p[1], "minecraft:lantern");
    }

    private static void join(Builder b, int x, int z, String arms) {
        if (b.columnInChunk(x, z)) b.raw(x, 68, z, Kit.state("minecraft:iron_bars[" + arms + "]").rotate(b.rotation()));
    }

    // ---------------------------------------------------------------- crystals

    /** A family of crystal: one stuff for a whole crystal. Front edges, west side, east side, back, tip, the light within. */
    record Family(String edge, String west, String east, String back, String tip, String light) {}

    private static final Family MILK = new Family("minecraft:smooth_quartz", "minecraft:calcite", "minecraft:diorite", "minecraft:calcite", "minecraft:white_stained_glass", "minecraft:ochre_froglight"),
            AMBER = new Family("minecraft:honeycomb_block", "minecraft:orange_stained_glass", "minecraft:honeycomb_block", "minecraft:honeycomb_block", "minecraft:orange_stained_glass", "minecraft:shroomlight"),
            ROSE = new Family("minecraft:pink_terracotta", "minecraft:pink_terracotta", "minecraft:pink_terracotta", "minecraft:pink_terracotta", "minecraft:white_stained_glass", "minecraft:pink_terracotta");

    private static void hero(Kit h) {
        // The one rocky foot the seven grow from.
        for (int x = 205; x <= 223; x++) for (int z = 86; z <= 91; z++) {
            if (z == 91 && wave(x * 1.7, z, 0.9) < 0) continue;
            h.fill(x, 68, z, x, z == 91 ? 68 : 69, z, shade(x, 69, z));
        }
        // Rubble on it, so that the giants break out of fallen rock and not off a step: x, z, how high.
        for (int[] r : new int[][]{{208, 90, 1}, {208, 91, 1}, {212, 90, 1}, {216, 90, 1}, {217, 90, 1}, {221, 90, 1}, {217, 91, 1},
                {209, 91, 2}, {219, 91, 2}, {213, 90, 1}, {205, 91, 1}, {211, 90, 2}})
            for (int y = 70; y < 70 + r[2]; y++) h.set(r[0], y, r[1], shade(r[0], y, r[1]));
    }

    /**
     * The seven giants in their fan, drawn last and each block once, so that nothing is set over one that shows the
     * switch. Striking the stone widens the line of light in each.
     */
    private static void struck(Kit h) {
        Map<List<Integer>, String[]> cells = new LinkedHashMap<>();
        h.fill(217, 70, 86, 224, 70, 88, "minecraft:deepslate");                    // the ground stands higher on this side
        // Outermost first: where two meet at the foot the taller one wins.
        prism(cells, 206, 69, 90, -1, 1.0, 5, 2, AMBER);
        prism(cells, 222, 71, 89, 1, 1.0, 5, 2, AMBER);
        prism(cells, 207, 70, 89, -1, 0.5, 8, 3, MILK);
        prism(cells, 220, 70, 88, 1, 0.5, 8, 3, MILK);
        prism(cells, 210, 70, 88, -1, 0.25, 10, 3, AMBER);
        prism(cells, 218, 71, 87, 1, 0.25, 10, 3, AMBER);
        prism(cells, 214, 70, 88, 1, 0.0, 13, 3, MILK);
        cells.forEach((at, k) -> {
            h.set(at.get(0), at.get(1), at.get(2), k[0]);
            if (k[1] != null) h.shows(at.get(0), at.get(1), at.get(2), STRIKE, k[0], k[1]);
        });
    }

    /**
     * One solid crystal: {@code wide} square (3 or 2) for two thirds of its height, then narrowing to a point, leaning
     * {@code lean} blocks a block towards {@code way}. One line of light runs up its face towards the door.
     */
    private static void prism(Map<List<Integer>, String[]> cells, int x, int y, int z, int way, double lean, int high, int wide, Family f) {
        int full = wide == 3 ? (high * 2 + 1) / 3 : high - 1, lit = (high * 2 + 1) / 3;
        for (int i = 0; i < high; i++) {
            int cx = x + way * (int) Math.round(i * lean);
            if (i >= full && (wide == 2 || i >= full + Math.max(1, (high - full) / 2))) {
                // joined to the level under it, where the lean has moved it on
                if (i > 0) cells.putIfAbsent(List.of(x + way * (int) Math.round((i - 1) * lean), y + i, z), new String[]{f.tip(), null});
                cells.put(List.of(cx, y + i, z), new String[]{f.tip(), null});
                continue;
            }
            boolean narrow = wide == 2 || i >= full;
            for (int a = narrow ? 0 : -1; a <= 1; a++) for (int c = narrow ? 0 : -1; c <= 1; c++) {
                int dx = a * (narrow ? way : 1);
                boolean front = c == 1, seam = front && a == 0 && i < lit;
                String off = seam ? f.light() : front ? f.edge() : c == -1 || narrow && c == 0 && a == 0 ? f.back() : a < 0 ? f.west() : a > 0 ? f.east() : f.back();
                cells.put(List.of(cx + dx, y + i, z + c), new String[]{off, front && a != 0 && i < lit ? f.light() : null});
            }
        }
    }

    /** Three small crystals of one family growing up from a spot of floor or rock. */
    static void cluster(Kit h, int x, int y, int z, Family f) {
        h.fill(x, y, z, x + 1, y + 1, z + 1, f.west()).fill(x, y + 2, z, x, y + 2, z + 1, f.edge()).set(x, y + 3, z, f.tip());
        h.fill(x - 1, y, z, x - 1, y + 1, z, f.east()).set(x - 1, y + 2, z, f.tip());
        h.set(x + 2, y, z + 1, f.back()).set(x + 2, y + 1, z + 1, f.tip());
    }

    /** Three milk crystals hanging straight down from the roof. */
    private static void hanging(Kit h, int x, int z, int len) {
        int y = wall(x, 79, z, 0, 1, 0)[1] + 1;
        h.fill(x, y - len + 3, z, x + 1, y, z + 1, MILK.west()).fill(x, y - len + 1, z, x, y - len + 2, z, MILK.edge()).set(x, y - len, z, MILK.tip());
        h.fill(x - 1, y - len + 3, z, x - 1, y, z, MILK.east()).set(x - 1, y - len + 2, z, MILK.tip());
        h.fill(x, y - len + 4, z + 2, x, y, z + 2, MILK.back()).set(x, y - len + 3, z + 2, MILK.tip());
        h.set(x, y - len - 1, z, "minecraft:light[level=10]");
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
        // Three from the floor, each on its own foot of rock.
        int[][] floor = {{204, 96}, {204, 106}, {223, 106}};
        Family[] of = {AMBER, ROSE, MILK};
        for (int i = 0; i < 3; i++) {
            int x = floor[i][0], z = floor[i][1];
            h.fill(x - 1, 68, z - 1, x + 2, 69, z + 1, shade(x, 69, z));
            cluster(h, x, 70, z, of[i]);
        }
        // Two from bulges of the side walls.
        int w = wall(214, 74, 101, -1, 0, 0)[0], e = wall(214, 75, 97, 1, 0, 0)[0];
        h.fill(w - 2, 72, 100, w + 1, 73, 102, shade(w, 73, 101));
        cluster(h, w, 74, 101, MILK);
        h.fill(e - 1, 73, 96, e + 2, 74, 98, shade(e, 74, 97));
        cluster(h, e - 1, 75, 96, AMBER);
        hanging(h, 206, 99, 5);
        hanging(h, 221, 98, 4);
        hanging(h, 211, 104, 3);
    }

    /** Dripstone from the roof and up from the rough ground, by a fixed roll. */
    private static void drips(Kit h) {
        for (int x = 202; x <= 226; x++) for (int z = 86; z <= 106; z++) {
            int r = h.roll(x, 0, z, 7, 20);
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

    /** Where the rough ground steps up, half a block of the same rock softens the step. */
    private static void ledges(Kit h) {
        for (int x = 201; x <= 227; x++) for (int z = 85; z <= 107; z++) {
            int g = ground(x, z), y = 68 + g;
            if (walk(x, z) || wet(x, z) || camped(x, z) || x >= 209 && x <= 219 && z >= 104 || !open(x, y, z) || h.roll(x, 0, z, 9, 3) == 0) continue;
            if (open(x + 1, y, z) && open(x - 1, y, z) && open(x, y, z + 1) && open(x, y, z - 1)) continue;
            String rock = shade(x, y - 1, z);
            h.set(x, y, z, rock.endsWith("tuff") ? "minecraft:tuff_slab" : rock.endsWith("basalt") ? "minecraft:blackstone_slab" : "minecraft:cobbled_deepslate_slab");
        }
    }

    // ---------------------------------------------------------------- the striking stone

    private static void stone(Kit h) {
        h.fill(205, 67, 100, 206, 67, 102, "minecraft:orange_concrete").fill(205, 67, 100, 205, 67, 102, "minecraft:yellow_concrete");
        // The stone itself: a pale boss of rock, and on it the stone that glows when struck.
        h.fill(205, 68, 99, 206, 69, 99, "minecraft:calcite").set(205, 71, 99, "minecraft:ochre_froglight");
        for (int y : new int[]{70, 72}) h.set(205, y, 99, "minecraft:honeycomb_block").shows(205, y, 99, STRIKE, "minecraft:honeycomb_block", "minecraft:shroomlight");
        h.set(205, 69, 100, "minecraft:polished_blackstone_button[face=wall,facing=south]").works(205, 69, 100, STRIKE, CradleControls.How.PRESS);
        Lights.sign(h.to(206, 69, 100), "STRIKE THE/STONE: THE/CRYSTALS CHIME");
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
        // Seen from the door: a steel ridge, striped cloth, and a lamp under the ridge at the open end.
        h.fill(221, 73, 99, 226, 73, 99, "create:metal_girder[axis=x]|minecraft:iron_bars");
        for (int[] c : new int[][]{{70, 97}, {71, 98}, {72, 99}, {72, 100}, {71, 101}, {70, 102}}) for (int x = 222; x <= 226; x += 2) h.set(x, c[0], c[1], "minecraft:white_wool");
        h.set(221, 71, 100, "minecraft:lantern[hanging=true]");
        // The marked way in from the pool, a small lamp to each side.
        h.fill(219, 67, 101, 221, 67, 101, "minecraft:orange_concrete").set(220, 67, 101, "minecraft:yellow_concrete");
        h.set(219, 68, 100, "minecraft:lantern").set(219, 68, 102, "minecraft:lantern");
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
        for (int[] p : new int[][]{{203, 91}, {225, 93}, {208, 106}}) {
            int y = 68 + ground(p[0], p[1]);
            h.fill(p[0], 68, p[1], p[0] + 1, y, p[1], "minecraft:cobbled_deepslate").set(p[0], y + 1, p[1], "minecraft:cobbled_deepslate_slab[type=bottom]");
            h.set(p[0] + 1, y + 1, p[1], "minecraft:cobbled_deepslate_wall").fill(p[0] - 1, 68, p[1] + 1, p[0] + 1, y - 1, p[1] + 1, "minecraft:tuff");
            h.set(p[0], y, p[1] + 1, "minecraft:cobbled_deepslate_stairs[facing=north,half=bottom]").set(p[0] + 1, y, p[1] + 1, "minecraft:tuff_slab[type=bottom]");
            h.set(p[0] - 1, y, p[1], "minecraft:tuff_stairs[facing=east,half=bottom]");
            h.set(p[0] - 1, y, p[1] + 1, "minecraft:tuff_wall").set(p[0], y + 1, p[1] + 1, "minecraft:cobbled_deepslate_wall").set(p[0] + 2, y, p[1], "minecraft:blackstone_wall");
        }
        // Survey stakes with an orange flag, and two work lamps left on the rock.
        for (int[] s : new int[][]{{206, 93}, {222, 93}, {204, 101}, {224, 108}}) {
            int y = 68 + ground(s[0], s[1]);
            h.set(s[0], y, s[1], "minecraft:iron_bars").set(s[0], y + 1, s[1], "minecraft:orange_banner[rotation=0]");
        }
        Lights.lamp(h.to(219, 68 + ground(219, 106), 106), Lamp.STAND, 0);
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

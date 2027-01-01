package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Lights.Lamp;
import com.tmac2k.allclear.cradle.kit.Shells;
import com.tmac2k.allclear.cradle.kit.Shells.Bay;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * P1, The Spine. Its card is in docs/cradle/rooms.md. The main hall: a dark walkway down the middle, glass either side of
 * it and the trunk under the glass. The wall linings stand at z 112 and z 120 and their recesses are the skin; the line
 * shaft runs along them at y 74 in an open slot under a housing. The belts of the trunk are the site's, not this file's.
 */
public final class Spine {
    private static final String PALE = "allclear:hull_plate", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange", GLASS = "create:framed_glass",
            IRON = "create:industrial_iron_block", SHEET = "createdeco:industrial_iron_sheet_metal", YELLOW = "minecraft:yellow_concrete",
            SLAB = "allclear:hull_plate_dark_slab[type=top]", SEAT = "create:orange_seat", PLANTER = "supplementaries:planter";
    private static final String CRANE = "P1:crane";
    private static final Style S = Style.WORKS;

    /** The door crossings: solid floor over the trunk, never more than six long. */
    private static final int[][] CROSSING = {{17, 20}, {39, 42}, {63, 66}, {85, 87}, {93, 96}, {108, 110}, {131, 136}};
    /** The ceiling's orange ribs. */
    private static final int FIRST_RIB = 14, RIB_STEP = 8;
    /** The doors' own columns over the opening, where a name hangs: nothing else goes there. */
    private static final int[] NORTH_NAMES = {18, 41, 67, 95, 130}, SOUTH_NAMES = {19, 40, 63, 86, 109, 136};

    public static final CradleSpec SPEC = spec();

    private static CradleSpec spec() {
        CradleSpec s = new CradleSpec().then(CRANE, Spine::lowered).hero(80, 68, 116)
                .target("container lever", 11, 70, 119).target("packing list", 12, 70, 119).target("guard desk", 144, 70, 117)
                .view("west-end", 12, 70, 114, 120, 70, 116).view("east-end", 145, 70, 116, 30, 70, 116)
                .view("quarter-1", 45, 70, 116, 56, 71, 112).view("quarter-2", 79, 70, 116, 72, 70, 120).view("quarter-3", 113, 70, 116, 126, 71, 112)
                .view("junction", 22, 70, 116, 13, 72, 118).view("drive-end", 135, 70, 115, 146, 71, 119);
        for (int[] c : CROSSING) s.clear(c[0], 70, 113, c[1], 71, 119, "a door crossing: the way over the trunk, with its own floor");
        s.clear(148, 70, 112, 148, 76, 120, "the opening to the Drive Hall, as wide and as high as the hall");
        for (int x : NORTH_NAMES) s.clear(x - (x == 130 ? 4 : 2), 70, 112, x + (x == 130 ? 4 : 2), 73, 112, "a doorway: open into the room beyond");
        for (int x : SOUTH_NAMES) s.clear(x - (x == 136 ? 4 : 2), 70, 120, x + (x == 136 ? 4 : 2), 73, 120, "a doorway: open into the room beyond");
        return s;
    }

    private Spine() {}

    public static void build(Builder b, CradlePlan.Card card) {
        CradleRooms.box(b, 9, 66, 111, 149, 77, 121, Kit.state(DARK));
        CradleRooms.box(b, 10, 70, 112, 148, 76, 120, Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);             // the lab's own coordinates
        trunk(h);
        ceiling(h);
        north(b);
        south(b);
        west(b, h);
        doors(b);
        floor(h);                                               // after the doors: a port's yellow line must not lid the belts
        shaftHousing(h);
        westJunction(b, h);
        eastJunction(b, h);
        finds(b, h);
        westShafts(h);
    }

    // ---------------------------------------------------------------- under the floor

    /** The trench: two galleries either side of a solid spine, a water pipe in one and a power pipe in the other, lamps in their sides. */
    private static void trunk(Kit h) {
        for (int z0 : new int[]{113, 117}) h.air(10, 68, z0, 148, 68, z0 + 2);
        for (int x = 10; x <= 148; x++) {
            boolean joint = x % 7 == 3;
            h.set(x, 68, 113, joint ? "create:copper_casing" : "minecraft:light_blue_terracotta");
            h.set(x, 68, 117, joint ? (x % 21 == 3 ? "create:fluid_tank[shape=window]" : "minecraft:waxed_cut_copper") : "minecraft:orange_concrete");
            if (x % 3 == 2) for (int z : new int[]{112, 116, 120}) h.set(x, 68, z, "minecraft:ochre_froglight");
            h.set(x, 67, 113, "minecraft:light_blue_terracotta").set(x, 67, 117, "minecraft:orange_concrete");
        }
    }

    private static boolean crossing(int x) {
        for (int[] c : CROSSING) if (x >= c[0] && x <= c[1]) return true;
        return false;
    }

    /** Whether a door's sill is there, in its own colour: the two wide doors are the last of their side. */
    private static boolean sill(int[] names, int x) {
        for (int n : names) if (Math.abs(x - n) <= (n == 130 || n == 136 ? 4 : 2)) return true;
        return false;
    }

    private static void floor(Kit h) {
        for (int x = 10; x <= 148; x++) {
            boolean end = x <= 12 || x >= 146, cross = crossing(x);
            if (!sill(NORTH_NAMES, x)) h.set(x, 69, 112, ORANGE);
            if (!sill(SOUTH_NAMES, x)) h.set(x, 69, 120, ORANGE);
            h.set(x, 69, 116, h.roll(x, 69, 116, 3, 9) == 0 ? "allclear:hull_plate_grimy" : DARK);
            for (int z = 113; z <= 119; z++) {
                if (z == 116) continue;
                String s;
                if (end) s = (x + z) % 2 == 0 ? SHEET : "minecraft:polished_deepslate";
                else if (cross) s = !crossing(x - 1) || !crossing(x + 1) ? "allclear:hull_plate_grimy" : (x + z) % 2 == 0 ? SHEET : IRON;
                else s = (z == 113 || z == 119) && x >= 13 && x <= 145 && x % 3 == 0 ? "minecraft:yellow_stained_glass" : x % 5 == 0 ? IRON : GLASS;
                h.set(x, 69, z, s);
            }
        }
    }

    // ---------------------------------------------------------------- ceiling

    private static boolean name(int[] names, int x) {
        for (int n : names) if (x == n) return true;
        return false;
    }

    private static void ceiling(Kit h) {
        for (int x = 9; x <= 149; x++) for (int z = 111; z <= 121; z++)
            h.set(x, 77, z, z == 116 ? DARK : x % 8 == 2 ? "minecraft:light_gray_concrete" : PALE);
        for (int x = 10; x <= 148; x++) {
            int k = (x - 10) / RIB_STEP;
            // The light channel.
            if (x % 3 == 1) h.set(x, 76, 116, "oritech:ceiling_light[face=ceiling,facing=south]");
            else if (x % 3 == 2) h.set(x, 76, 116, "allclear:light_strip_warm_white[facing=down,across=false]");
            // A duct or a cable tray, turn about, changing sides at every second rib.
            boolean ductNorth = (k / 2) % 2 == 0;
            int duct = ductNorth ? 113 : 119, tray = ductNorth ? 119 : 113;
            if (k % 2 == 0) h.set(x, 76, duct, x % 8 == 1 ? "allclear:hull_vent[facing=down]" : "createdeco:iron_sheet_metal[axis=x]");
            else h.set(x, 76, tray, "minecraft:chain[axis=x]");
        }
        for (int x = FIRST_RIB; x <= 146; x += RIB_STEP) {
            h.fill(x, 76, 112, x, 76, 115, ORANGE).fill(x, 76, 117, x, 76, 120, ORANGE).set(x, 76, 116, "oritech:ceiling_light[face=ceiling,facing=south]");
            // The bent knees.
            if (!name(NORTH_NAMES, x)) h.set(x, 75, 113, ORANGE);
            if (!name(SOUTH_NAMES, x)) h.set(x, 75, 119, ORANGE);
            h.set(x, 75, 114, "allclear:hull_plate_slab[type=top]").set(x, 75, 118, "allclear:hull_plate_slab[type=top]");
        }
    }

    // ---------------------------------------------------------------- walls

    /** A hand at the bottom left of the stretch {@code a..z} of a wall, as seen from the hall. */
    private static Kit at(Builder b, boolean north, int a, int z) {
        return north ? Kit.at(b, a, 70, 112, Direction.SOUTH) : Kit.at(b, z, 70, 120, Direction.NORTH);
    }

    private static void bay(Builder b, boolean north, int a, int z, Bay bay) {
        Kit p = at(b, north, a, z);
        int w = z - a + 1;
        Shells.bay(p, w, 5, S, bay);
        top(p, w);
    }

    /** Over a bay: the slot for the line shaft, a pale band with vents and the plate above. */
    private static void top(Kit p, int w) {
        p.fill(0, 4, -1, w - 1, 4, -1, DARK).air(0, 4, 0, w - 1, 4, 0).fill(0, 5, -1, w - 1, 6, -1, DARK).fill(0, 5, 0, w - 1, 6, 0, PALE);
        for (int u = 1; u < w; u += 3) p.set(u, 6, 0, "allclear:hull_vent[facing=south]");
    }

    /** A stretch of my own: dark foot, pale plate, a vent, and a lamp over it. */
    private static Kit plain(Builder b, boolean north, int a, int z) {
        Kit p = at(b, north, a, z);
        int w = z - a + 1;
        p.fill(0, 0, -1, w - 1, 3, -1, DARK).fill(0, 0, 0, w - 1, 0, 0, DARK).fill(0, 1, 0, w - 1, 3, 0, PALE);
        top(p, w);
        Lights.lamp(p.to(w / 2, 3, 0), Lamp.STRIP, 0);
        return p;
    }

    /** An orange post between two bays. */
    private static void rib(Builder b, boolean north, int x) {
        Kit p = at(b, north, x, x);
        p.fill(0, 0, -1, 0, 6, 0, ORANGE).air(0, 4, 0, 0, 4, 0);
        p.set(0, 0, 1, "allclear:hull_plate_dark_stairs[facing=north,half=bottom]").set(0, 5, 1, "allclear:hull_plate_dark_stairs[facing=north,half=top]");
        Lights.lamp(p.to(0, 2, 1), x % 2 == 0 ? Lamp.GUIDE : Lamp.STRIP, 0);
    }

    private static final String[][] FIGURE = {
            {"###", "#.#", "#.#", "###"}, {".#.", "##.", ".#.", "###"}, {"##.", "..#", ".#.", "###"}, {"###", ".##", "..#", "###"}, {"#.#", "#.#", "###", "..#"},
            {"###", "##.", "..#", "##."}, {"#..", "###", "#.#", "###"}, {"###", "..#", ".#.", ".#."}, {"###", "###", "#.#", "###"}, {"###", "#.#", "###", "..#"}};

    /** The door's number in figures four high, in its own colour on a dark ground. */
    private static void number(Builder b, boolean north, int a, int number, String colour) {
        String all = Integer.toString(number);
        int w = all.length() * 4 - 1;
        Kit p = at(b, north, a, a + w - 1);
        // A pale ground, but for white figures.
        String ground = colour.contains("white") ? DARK : PALE;
        p.fill(0, 0, -1, w - 1, 3, -1, ground).fill(0, 0, 0, w - 1, 3, 0, ground);
        top(p, w);
        for (int i = 0; i < all.length(); i++) {
            String[] f = FIGURE[all.charAt(i) - '0'];
            for (int r = 0; r < 4; r++) for (int c = 0; c < 3; c++) if (f[r].charAt(c) == '#') p.set(i * 4 + c, 3 - r, 0, colour);
        }
        // A wide number has a kerb before it.
        if (w > 3) p.fill(0, 0, 1, w - 1, 0, 1, "minecraft:iron_trapdoor[half=bottom]");
    }

    private static void north(Builder b) {
        // Beside the lift: an alcove to step into, out of the way of the shaft.
        plain(b, true, 10, 12).air(1, 0, 0, 2, 1, 0);
        number(b, true, 24, 1, YELLOW);
        bay(b, true, 27, 30, Bay.PIPES);
        rib(b, true, 31);
        bay(b, true, 32, 35, Bay.LOCKERS);
        number(b, true, 47, 2, "minecraft:orange_concrete");
        hands(b);
        bay(b, true, 58, 61, Bay.SCREEN);
        number(b, true, 73, 3, "minecraft:white_concrete");
        bay(b, true, 76, 79, Bay.TOOLS);
        rib(b, true, 80);
        bay(b, true, 81, 84, Bay.SHELVES);
        rib(b, true, 85);
        bay(b, true, 86, 89, Bay.FAN);
        number(b, true, 101, 4, "minecraft:red_concrete");
        bay(b, true, 104, 107, Bay.SEAT);
        rib(b, true, 108);
        terminal(plain(b, true, 109, 112), true);
        rib(b, true, 113);
        bay(b, true, 114, 117, Bay.TANKS);
        rib(b, true, 118);
        bay(b, true, 119, 122, Bay.BOARD);
        number(b, true, 138, 5, "minecraft:brown_concrete");
        bay(b, true, 141, 143, Bay.CABLES);
        rib(b, true, 144);
        bay(b, true, 145, 147, Bay.PANEL);
    }

    private static void south(Builder b) {
        Kit lever = plain(b, false, 10, 13);
        lever.fill(0, 1, 0, 3, 1, 0, DARK).fill(0, 3, 0, 0, 3, 0, ORANGE);
        number(b, false, 25, 6, "minecraft:light_blue_concrete");
        plain(b, false, 28, 30);
        rib(b, false, 31);
        bay(b, false, 32, 34, Bay.BAFFLE);
        number(b, false, 46, 7, "minecraft:orange_concrete");
        bay(b, false, 49, 52, Bay.ROCK);
        rib(b, false, 53);
        lostAndFound(plain(b, false, 54, 57));
        number(b, false, 69, 8, "minecraft:lime_concrete");
        bay(b, false, 72, 75, Bay.GIRDERS);
        rib(b, false, 76);
        Kit tap = plain(b, false, 77, 80);
        tap(tap);
        tap.set(1, 3, 0, "supplementaries:clock_block[facing=south]");
        number(b, false, 92, 9, "minecraft:light_gray_concrete");
        bay(b, false, 95, 96, Bay.GREEN);
        number(b, false, 97, 10, "minecraft:pink_concrete");
        bay(b, false, 115, 118, Bay.SWITCHES);
        rib(b, false, 119);
        terminal(plain(b, false, 120, 121), false);
        number(b, false, 122, 11, YELLOW);
        siteMap(plain(b, false, 144, 147));
    }

    /** A storage terminal: an empty desk with a screen, keys, a seat and what was left on it. */
    private static void terminal(Kit p, boolean wide) {
        p.set(0, 0, 1, "create:metal_girder[axis=y]").set(1, 0, 1, SLAB);
        p.set(0, 1, 1, "allclear:monitor[facing=south]").set(1, 1, 1, "minecraft:heavy_weighted_pressure_plate");
        p.set(1, 2, 0, "createdeco:decal_electrical[face=wall,facing=south]");
        if (wide) {
            p.fill(2, 0, 1, 3, 0, 1, SLAB);
            p.set(1, 0, 2, SEAT).set(2, 1, 1, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]");
            p.set(3, 1, 1, "supplementaries:book_pile[books=2]").hang(2, 2, 1, "minecraft:paper", 1);
            p.set(3, 0, 2, "chipped:metal_barrel[facing=up]");
        } else p.hang(0, 2, 1, "minecraft:map", 0);
    }

    /** A wall of handprints: forty-eight painted plates, one a person, some on a terracotta patch of their own. */
    private static void hands(Builder b) {
        Kit p = plain(b, true, 50, 57);
        String[] paint = {"minecraft:orange_dye", "minecraft:white_dye", "minecraft:brown_dye"};
        String[] clay = {"minecraft:orange_terracotta", "minecraft:white_terracotta", "minecraft:brown_terracotta"};
        p.fill(0, 0, 0, 7, 3, 0, PALE).fill(0, 5, 0, 7, 6, 0, PALE);
        for (int u = 0; u < 8; u++) for (int v : new int[]{0, 1, 2, 3, 5, 6}) {
            int k = p.roll(u, v, 0, 21, 3);
            if (p.roll(u, v, 0, 22, 3) == 0) p.set(u, v, 0, clay[k]);
            p.hang(u, v, 1, paint[(k + 1) % 3], 7 + p.roll(u, v, 0, 23, 3));
        }
        // The lowest is small, and next to a big one in brown.
        p.set(2, 0, 0, "minecraft:brown_terracotta").set(2, 1, 0, "minecraft:brown_terracotta").set(3, 0, 0, PALE);
    }

    private static void lostAndFound(Kit p) {
        p.fill(0, 1, 0, 3, 2, 0, DARK).fill(0, 1, 1, 3, 1, 1, SLAB).fill(0, 3, 1, 3, 3, 1, "createdeco:industrial_iron_trapdoor[facing=south,half=top,open=false]");
        p.hang(0, 2, 1, "minecraft:gold_nugget", 1).hang(1, 2, 1, "minecraft:ghast_tear", 3).hang(2, 2, 1, "minecraft:tripwire_hook", 2);
        Lights.note(p.to(3, 2, 1), "CLAIM BY FRIDAY");
        p.set(0, 0, 1, "supplementaries:sack").set(3, 0, 1, "chipped:metal_barrel[facing=south]").put(3, 0, 1, "minecraft:leather_boots");
    }

    /** The drinking tap and the fire point beside it. */
    private static void tap(Kit p) {
        p.fill(0, 1, 0, 1, 2, 0, "minecraft:quartz_bricks").set(0, 1, 1, "supplementaries:faucet[facing=south]").set(0, 0, 1, "minecraft:water_cauldron[level=3]");
        p.set(1, 0, 1, SLAB).set(1, 1, 1, "supplementaries:jar[facing=south]");
        p.fill(2, 1, 0, 3, 2, 0, "minecraft:red_concrete").hang(2, 2, 1, "minecraft:iron_axe", 1).set(3, 2, 1, "createdeco:decal_warning[face=wall,facing=south]");
        p.set(2, 0, 1, "supplementaries:sack").set(3, 0, 1, "minecraft:cauldron").set(3, 1, 1, "minecraft:red_carpet");
    }

    /** Every sign one way to go. */
    private static final String[] SITE = {"WEST END/HOT LIFT/TO THE REACTOR/AND FUEL", "EAST END/DEEP LIFT/TO THE/TUNNELER", "GOING OUT/LIFTS IN ROOMS/1 5 6 7 8 9/10 11",
            "NORTH DOORS/1 2 3 4 5/PARTS, METAL/AND ORE", "SOUTH DOORS/6 7 8 9 10 11/FLUIDS, FOOD/AND STORES", "MAIN TUNNEL/PAST THE/DRIVE HALL"};

    private static void siteMap(Kit p) {
        p.fill(0, 1, 0, 3, 3, 0, "allclear:black_glossy_panel");
        for (int u = 0; u < 3; u++) for (int v = 1; v <= 2; v++) Lights.sign(p.to(u, v, 1), SITE[(2 - v) * 3 + u]);
        Lights.sign(p.to(3, 2, 1), "MAIN HALL/YOU ARE HERE");
    }

    /** The west end: posts either side of the lift's opening, and its name over it. */
    private static void west(Builder b, Kit h) {
        h.fill(10, 70, 112, 10, 76, 112, ORANGE).fill(10, 75, 113, 10, 76, 113, ORANGE).fill(10, 70, 119, 10, 76, 120, ORANGE);
        h.fill(10, 75, 114, 10, 75, 118, PALE);
        h.set(10, 76, 114, "allclear:hull_vent[facing=east]").set(10, 76, 115, PALE).set(10, 76, 116, "factory_blocks:metalbox").set(10, 76, 117, PALE).set(10, 76, 118, "allclear:hull_vent[facing=east]");
        Kit w = Kit.at(b, 10, 70, 120, Direction.EAST);
        Lights.sign(w.to(4, 5, 1), "HOT LIFT");
        Lights.lamp(w.to(2, 5, 1), Lamp.PILOT, 0);
        Lights.lamp(w.to(6, 5, 1), Lamp.PILOT, 0);
    }

    /** The cells the site runs its shafts through at the west end, cleared last, with a guard and a hood round them. */
    private static void westShafts(Kit h) {
        h.air(10, 74, 112, 10, 74, 120).air(10, 68, 113, 10, 74, 113).air(10, 68, 113, 10, 68, 119);
        h.fill(11, 70, 113, 11, 73, 113, "createdeco:industrial_iron_mesh_fence[north=true,south=true]");
        h.fill(11, 74, 113, 11, 74, 119, "minecraft:chain[axis=z]").fill(11, 75, 113, 11, 75, 115, SLAB).fill(11, 75, 117, 11, 75, 119, SLAB);
    }

    // ---------------------------------------------------------------- doors and ports

    private static void door(Builder b, boolean north, int x, int wide, String colour, String name) {
        Kit p = at(b, north, x, x + wide - 1);
        p.fill(-1, 0, -1, wide, 6, -1, PALE);
        Shells.door(p, wide, 4, 7, S, colour, "");
        p.fill(0, 4, -1, wide - 1, 6, -1, DARK).air(0, 4, 0, wide - 1, 4, 0).fill(0, 5, 0, wide - 1, 5, 0, colour).fill(0, 6, 0, wide - 1, 6, 0, PALE);
        p.fill(-1, 5, 0, -1, 6, 0, ORANGE).fill(wide, 5, 0, wide, 6, 0, ORANGE);
        Lights.sign(p.to(wide / 2, 5, 1), name);
        p.air(wide / 2, 3, 0, wide / 2, 3, 0);                    // the kit's lamp would hang from nothing under the shaft's slot
        for (int u : new int[]{0, wide - 1}) Lights.lamp(p.to(u, 5, 1), Lamp.STRIP, 0);
        // The ports: things at the floor, two to the left and one past the right of the opening, as the lab's x runs.
        // Storage's are the other way round: the trunk is a loop, and it takes everything off before it puts anything on.
        boolean store = "STORAGE".equals(name);
        for (int[] port : new int[][]{{x - 2, store ? 0 : 1}, {x + wide + 1, store ? 1 : 0}}) {
            Kit q = at(b, north, port[0], port[0]);
            q.fill(-1, 0, -1, 1, 3, -1, PALE).fill(-1, 3, 0, 1, 3, 0, PALE);
            Works.portFrame(q, port[1] == 1, PALE);
            q.fill(-1, 3, 0, 1, 3, 0, PALE);                      // its lintel in the wall's own plate
            top(q.to(-1, 0, 0), 3);
        }
        // The door's own colour, up both sides of the opening.
        p.fill(-1, 0, 0, -1, 3, 0, colour).fill(wide, 0, 0, wide, 3, 0, colour);
    }

    private static void doors(Builder b) {
        door(b, true, 16, 5, YELLOW, "DISPATCH");
        door(b, true, 39, 5, "minecraft:orange_concrete", "FIRST LOOP");
        door(b, true, 65, 5, "minecraft:white_concrete", "ASSEMBLY");
        door(b, true, 93, 5, "minecraft:red_concrete", "SMELTERY");
        door(b, true, 126, 9, "minecraft:brown_concrete", "ORE HALL");
        door(b, false, 17, 5, "minecraft:light_blue_concrete", "FLUIDS");
        door(b, false, 38, 5, "minecraft:orange_concrete", "CREW LOBBY");
        door(b, false, 61, 5, "minecraft:lime_concrete", "GROW ROOM");
        door(b, false, 84, 5, "minecraft:light_gray_concrete", "WORKSHOP");
        door(b, false, 107, 5, "minecraft:pink_concrete", "COMPONENTS");
        door(b, false, 132, 9, YELLOW, "STORAGE");
    }

    // ---------------------------------------------------------------- the line shaft's housing

    /** A guard rail and a hood over the shaft the site lays along both walls; every third block of the hood is open. */
    private static void shaftHousing(Kit h) {
        h.air(11, 74, 112, 147, 74, 112).air(11, 74, 120, 147, 74, 120);
        for (int x = 11; x <= 147; x++) for (int side = 0; side < 2; side++) {
            int z = side == 0 ? 113 : 119;
            boolean rib = (x - FIRST_RIB) % RIB_STEP == 0, named = name(side == 0 ? NORTH_NAMES : SOUTH_NAMES, x), wallOfHands = side == 0 && x >= 50 && x <= 57;
            h.set(x, 74, z, x % 6 == 0 ? "createdeco:industrial_iron_support[facing=up]" : side == 0 ? "minecraft:chain[axis=x]" : "minecraft:lightning_rod[facing=east]");
            if (!rib && !named && !wallOfHands && x % 3 != 0) h.set(x, 75, z, "allclear:hull_plate_slab[type=top]");
        }
        // Signs over the doors hang on their own band.
        for (int side = 0; side < 2; side++) for (int x : side == 0 ? NORTH_NAMES : SOUTH_NAMES) h.set(x, 74, side == 0 ? 113 : 119, "minecraft:chain[axis=x]");
    }

    // ---------------------------------------------------------------- the west junction

    /** The yellow gantry and the sealed container under it. One click on the lever sets it down for good, and the case in its foot is full. */
    private static void westJunction(Builder b, Kit h) {
        for (int z : new int[]{113, 119}) h.fill(12, 75, z, 18, 75, z, YELLOW);
        h.fill(13, 76, 114, 13, 76, 118, "minecraft:yellow_terracotta").fill(12, 76, 117, 14, 76, 118, YELLOW);
        for (int z : new int[]{113, 119}) h.set(13, 76, z, "create:metal_girder[axis=y]");
        // One crate beside the middle walk: high under the trolley, or on the floor with its two chains let out. Never between.
        for (int x = 12; x <= 14; x++) for (int z = 117; z <= 118; z++) for (int y = 70; y <= 75; y++) {
            boolean high = y >= 74, low = y <= 71, sling = x != 13 && z == 117;
            String body = x != 13 ? ORANGE : y % 2 == 0 ? PALE : YELLOW;
            String up = high ? body : "minecraft:air", down = x == 13 && y == 70 && z == 118 ? "allclear:lab_case[facing=south]" : low ? body : sling ? "minecraft:chain" : "minecraft:air";
            h.set(x, y, z, up).shows(x, y, z, CRANE, up, down);
        }
        Kit p = Kit.at(b, 13, 70, 120, Direction.NORTH);          // u runs west from x 13
        Works.lever(p.to(2, 0, 0), CRANE, "LOWER THE/CONTAINER", false, How.ONCE);
        Lights.sign(p.to(0, 2, 1), "TO: SHIP TWO/FROM: CRADLE/CONTENTS: A/GOOD START");
        // The hall's own sign, on its board, for whoever steps out of the west lift.
        p.fill(1, 2, 0, 1, 3, 0, "minecraft:orange_concrete");
        Lights.sign(p.to(1, 2, 1), "THE SPINE/EVERY ROOM/OPENS HERE");
        h.lectern(12, 70, 119, Direction.NORTH, packingList());
        // Dunnage and slings waiting for it.
        h.set(26, 70, 119, "chipped:metal_barrel[facing=up]").set(26, 71, 119, "minecraft:lantern");
    }

    /** What Gudrun packed. */
    private static void lowered(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos at, boolean on, net.minecraft.server.level.ServerPlayer player) {
        if (!on) return;
        level.playSound(null, at, net.minecraft.sounds.SoundEvents.CHAIN_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 1.5F, 0.6F);
        level.playSound(null, at, net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, 0.6F);
        for (var p : net.minecraft.core.BlockPos.betweenClosed(at.offset(-4, -3, -4), at.offset(4, 1, 4)))
            if (level.getBlockEntity(p) instanceof com.tmac2k.allclear.block.LabCaseBlock.Case c && c.isEmpty()) {
                String[] in = {"create:andesite_alloy*48", "create:shaft*32", "create:cogwheel*24", "create:belt_connector*6", "create:brass_casing*12", "create:electron_tube*8", "minecraft:iron_ingot*32", "mekanism:ingot_uranium*10", "mekanism:fluorite_gem*5"};
                for (int i = 0; i < in.length; i++) c.setItem(i, Kit.item(in[i]));
                com.tmac2k.allclear.cradle.CradleControls.letGo(level, p.immutable());
                return;
            }
    }

    /** The gate log: who went through, and with what. */
    private static ItemStack logBook() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        String[] days = {"Gate log.\n\n06:10 Pranab in. Good morning to the reactor, he says, not to me.\n\n07:40 Sefa down, with coal and a dumpling. The dumpling is for her, not for it.",
                "09:15 Cadi through on the skateboard. 33.0. Not a record.\n\n09:16 Cadi again. 31.2.\n\n09:20 G.A. asks who painted a finish line on her floor.",
                "13:00 Lupe in with two empty pellet stands. Asked what they were for. \"Pride,\" she said.\n\n17:30 Ioan back from the hut. Rain, he says. It was raining on him when he said it.",
                "22:00 All quiet. Lamps on, lanes running.\n\nI like it best at this hour. You can hear the whole mountain humming."};
        List<Filterable<Component>> pages = new java.util.ArrayList<>();
        for (String d : days) pages.add(Filterable.passThrough(Component.literal(d)));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Gate log"), "B.", 0, pages, true));
        return book;
    }

    private static ItemStack packingList() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Packing list"), "G.A.", 0,
                List.of(Filterable.passThrough(Component.literal("One set of parts, for people starting with nothing. 18.4 tonnes went in at the top and this came out. Whoever opens it, it is yours. G.A."))), true));
        return book;
    }

    // ---------------------------------------------------------------- the east junction

    private static void eastJunction(Builder b, Kit h) {
        // A crane beam across, its hook hanging high.
        h.fill(141, 75, 114, 141, 75, 118, "create:metal_girder[axis=z,z=true]").set(141, 75, 113, YELLOW).set(141, 75, 119, YELLOW).set(141, 74, 117, "minecraft:chain").set(141, 73, 117, "minecraft:grindstone[face=ceiling]");
        // The signpost to the Drive Hall.
        h.fill(144, 70, 113, 144, 71, 113, "create:metal_girder[axis=y]").set(144, 72, 113, DARK).set(144, 73, 113, "minecraft:lantern");
        Lights.sign(Kit.at(b, 143, 72, 113, Direction.WEST), "DRIVE HALL/------>");
        h.set(144, 71, 113, DARK);
        Lights.sign(Kit.at(b, 143, 71, 113, Direction.WEST), "A GOOD START/CONTAINER AT/THE WEST END/<------");
        // The guard's desk: Bet's chair, a lamp, the log book, the radio and a coat on its hook. It stands clear of Storage's port.
        h.fill(145, 70, 116, 145, 70, 118, SLAB).set(145, 71, 116, "minecraft:lantern").lectern(145, 71, 117, Direction.WEST, logBook())
                .set(145, 71, 118, "allclear:short_range_radio[facing=west]").set(144, 70, 117, "bits_n_bobs:orange_chair[facing=east]").set(145, 70, 119, "chipped:metal_barrel[facing=up]").put(145, 70, 119, "minecraft:bread*2", "minecraft:paper*4")
                .set(144, 70, 116, "minecraft:yellow_carpet").set(147, 72, 113, "minecraft:tripwire_hook[facing=south]");
        Kit.at(b, 147, 70, 113, Direction.SOUTH).coat(0, 2, 0, 0x6E4B2A);
    }

    // ---------------------------------------------------------------- finds and odds

    private static void finds(Builder b, Kit h) {
        // Wendell's door: a broom and nothing else. It used to say something else.
        h.air(29, 70, 120, 29, 71, 120).air(29, 70, 121, 29, 71, 121);
        h.set(29, 70, 121, "minecraft:hay_block").set(29, 71, 121, "minecraft:lightning_rod[facing=up]");
        h.set(29, 70, 120, "createdeco:industrial_iron_door[facing=south,half=lower,hinge=left,open=false]").set(29, 71, 120, "createdeco:industrial_iron_door[facing=south,half=upper,hinge=left,open=false]");
        h.fill(28, 70, 120, 28, 72, 120, ORANGE).fill(30, 70, 120, 30, 72, 120, ORANGE).set(29, 72, 120, DARK);
        Kit south = Kit.at(b, 30, 70, 120, Direction.NORTH);
        Lights.sign(south.to(1, 2, 1), "BROOM");
        Lights.note(south.to(0, 1, 1), "§mLIFT§r");
        // Cadi's skateboard, under the next bay.
        h.set(33, 70, 119, "minecraft:heavy_weighted_pressure_plate").lay(33, 70, 119, "create:cogwheel", 2);
        // The finish line, painted across the last of the solid floor, and the times.
        for (int z = 112; z <= 120; z++) h.set(146, 69, z, z % 2 == 0 ? "minecraft:black_concrete" : "minecraft:white_concrete");
        h.set(146, 71, 112, PALE);
        Lights.note(h.to(146, 71, 113), "CADI 31.2 S/JUN 34.0 S/G.A./NO COMMENT");
        // Benches and plants between the doors, each spot its own.
        h.set(25, 70, 113, SEAT).set(26, 70, 113, SEAT);
        h.set(27, 70, 119, PLANTER).set(27, 71, 119, "minecraft:azalea");
        h.set(47, 70, 119, SEAT).set(48, 70, 119, "chipped:metal_barrel[facing=up]").set(48, 71, 119, "minecraft:potted_red_tulip");
        h.set(74, 70, 113, PLANTER).set(74, 71, 113, "minecraft:flowering_azalea").set(75, 70, 113, SEAT);
        h.set(102, 70, 113, PLANTER).set(102, 71, 113, "minecraft:oxeye_daisy").set(103, 70, 113, "minecraft:cauldron");
        h.set(70, 70, 119, SEAT).set(71, 70, 119, SEAT);
        h.set(123, 70, 119, "allclear:lab_case[facing=north]").set(124, 70, 119, "allclear:lab_case[facing=north]").set(127, 70, 119, "create:depot");
    }
}

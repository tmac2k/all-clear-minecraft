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
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Rotation;

/**
 * P2, Yellow Hall. Its card is in docs/cradle/rooms.md. The Hot Level's hall: seven pipes along the north wall, one colour
 * for each fuel step, behind a rail and lit from under; a bay every four blocks on the south wall; a lit map at the east end.
 */
public final class YellowHall {
    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", DARK = "allclear:hull_plate_dark", IRON = "create:industrial_iron_block",
            GIRDER = "create:metal_girder", SLAB = "allclear:hull_plate_dark_slab[type=top]", PSLAB = "allclear:hull_plate_slab[type=top]",
            YELLOW = "minecraft:yellow_concrete", FROG = "minecraft:ochre_froglight", BLACK = "allclear:black_glossy_panel|minecraft:black_concrete",
            GRATE = "minecraft:iron_trapdoor[half=top]", BARS = "createdeco:industrial_iron_bars[east=true,west=true]|minecraft:iron_bars[east=true,west=true]",
            BARREL = "chipped:metal_barrel", CASE = "allclear:supply_case", WARM_DOWN = "allclear:light_strip_warm_white[facing=down,across=false]",
            ORANGE_DOWN = "allclear:light_strip_orange[facing=down,across=false]";
    private static final String ALARM = "P2:alarm";

    /** The seven pipes, top to bottom: Fuel Works' colours in Fuel Works' order. */
    private static final String[] PIPE = {"minecraft:yellow_concrete", "minecraft:light_blue_concrete", "minecraft:orange_concrete", "minecraft:brown_concrete",
            "minecraft:purple_concrete", "minecraft:light_gray_concrete", "minecraft:light_gray_concrete"};

    /** West edge of each door, its colour and name. */
    private record Door(int x, String colour, String name) {}

    private static final Door[] NORTH = {new Door(27, "minecraft:yellow_concrete", "FUEL WORKS"), new Door(62, "minecraft:orange_concrete", "PELLET ROOM"),
            new Door(88, "minecraft:brown_concrete", "WASTE VAULT")};
    private static final Door[] SOUTH = {new Door(14, "minecraft:red_concrete", "SUIT-UP/AIRLOCK"), new Door(38, "minecraft:light_blue_concrete", "CONTROL ROOM"),
            new Door(77, "minecraft:light_gray_concrete", "TURBINE HALL"), new Door(104, "minecraft:lime_concrete", "BATTERY ROOM")};

    /** The countdown: where a stripe crosses the walk, each on a post of the south wall. Metres are x + 9. */
    private static final int[] STRIPES = {31, 47, 63, 82, 93, 109};

    private static final int[] SOUTH_POSTS = {8, 13, 19, 23, 27, 31, 35, 37, 43, 47, 51, 55, 59, 63, 67, 69, 76, 82, 86, 90, 93, 101, 103, 109, 113, 117};
    private static final int[] NORTH_POSTS = {13, 19, 111, 115, 119};

    public static final CradleSpec SPEC = spec();

    private static CradleSpec spec() {
        CradleSpec s = new CradleSpec().hero(45, 22, 112)
                .clear(8, 20, 114, 119, 21, 116, "the walk the whole length of the hall")
                .target("alarm lever", 12, 20, 116).target("emergency store", 97, 20, 116).target("map", 118, 20, 115).target("bench", 10, 20, 114)
                .view("from-lift", 9, 20, 115, 40, 22, 112).view("pipes", 52, 20, 117, 47, 22, 112).view("south-bays", 44, 20, 114, 66, 21, 118)
                .view("map", 111, 20, 115, 119, 22, 115).view("store", 97, 20, 113, 97, 21, 118);
        s.then(ALARM, (level, at, on, player) -> {
            if (on) level.playSound(null, at, net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 3F, 1.2F);
        });
        for (Door d : NORTH) s.clear(d.x, 20, 112, d.x + 4, 23, 114, "a doorway: " + d.name);
        for (Door d : SOUTH) s.clear(d.x, 20, 116, d.x + 4, 23, 118, "a doorway: " + d.name);
        return s;
    }

    private YellowHall() {}

    public static void build(Builder b, CradlePlan.Card card) {
        CradleRooms.box(b, 7, 19, 111, 120, 26, 119, Kit.state(DARK));
        CradleRooms.box(b, 8, 20, 112, 119, 25, 118, Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);             // the lab's own coordinates
        floor(h);
        ceiling(h);
        north(b, h);
        south(b, h);
        for (Door d : NORTH) door(h, d, true);
        for (Door d : SOUTH) door(h, d, false);
        pipes(h);
        arch(h);
        ends(h);
        alarm(h);
        finds(h);
    }

    // ---------------------------------------------------------------- floor and roof

    private static boolean stripe(int x) {
        for (int s : STRIPES) if (x == s) return true;
        return false;
    }

    private static void floor(Kit h) {
        for (int x = 8; x <= 119; x++) {
            h.set(x, 19, 112, "minecraft:gray_concrete").set(x, 19, 113, "minecraft:gray_concrete").set(x, 19, 117, "minecraft:polished_andesite").set(x, 19, 118, "minecraft:gray_concrete");
            for (int z = 114; z <= 116; z++) h.set(x, 19, z, stripe(x) ? YELLOW : z == 115 ? "minecraft:smooth_stone" : "minecraft:polished_andesite");
        }
    }

    private static void ceiling(Kit h) {
        h.fill(8, 26, 112, 119, 26, 118, "minecraft:smooth_quartz");
        for (int x = 11; x <= 119; x += 4) h.fill(x, 25, 114, x, 25, 118, PSLAB);
        for (int x = 13; x <= 117; x += 4) if (x != 25) h.set(x, 25, 115, WARM_DOWN).shows(x, 25, 115, ALARM, WARM_DOWN, ORANGE_DOWN);
        // A second row over the pipes: the north side is the bright one.
        for (int x = 21; x <= 109; x += 4) if (x != 25 && x != 61 && x != 93) h.set(x, 25, 114, WARM_DOWN).shows(x, 25, 114, ALARM, WARM_DOWN, ORANGE_DOWN);
    }

    // ---------------------------------------------------------------- the pipe gallery

    private static boolean doorway(Door[] doors, int x) {
        for (Door d : doors) if (x >= d.x - 1 && x <= d.x + 5) return true;
        return false;
    }

    private static void pipes(Kit h) {
        for (int x = 20; x <= 110; x++) {
            if (doorway(NORTH, x)) {
                // Over a door two of them cross, high up.
                h.set(x, 25, 112, PIPE[1]).set(x, 25, 113, PIPE[6]);
                continue;
            }
            boolean end = x == 110 || doorway(NORTH, x + 1);
            // Three against the wall and three standing a step out from it, so each reads by itself. The seventh runs low behind.
            h.set(x, 25, 112, PIPE[0]).set(x, 24, 113, PIPE[1]).set(x, 23, 112, PIPE[2]).set(x, 22, 113, PIPE[3]).set(x, 21, 112, PIPE[4]);
            h.set(x, 20, 112, PIPE[5]).set(x, 25, 113, PIPE[6]);
            // A run ends in a steel box; its start is left open, so the colours show as one walks up. Flanges between.
            if (end) for (int y = 21; y <= 25; y++) h.set(x, y, 112, IRON);
            if (!end && x > 20 && x % 8 == 4) h.set(x, 21, 112, IRON).set(x, 23, 112, IRON).set(x, 22, 113, IRON).set(x, 24, 113, IRON);
            // Lit from under: a grate over lamps, and the steel rail on it.
            h.set(x, 19, 113, GRATE).set(x, 18, 113, x % 2 == 0 ? FROG : DARK);
            h.set(x, 20, 113, x % 8 == 0 ? GIRDER + "[axis=y]" : BARS);
        }
        // The first ends, lit from behind, are what one sees from the lift.
        h.set(20, 22, 112, FROG).set(20, 24, 112, FROG);
        // A lamp out from every other collar: from the lift, a string of lights down the pipes.
        for (int x : new int[]{36, 44, 52, 76, 84, 100, 108}) h.set(x, 24, 114, FROG);
        // And a lit post where the pipes begin.
        h.fill(20, 24, 114, 20, 25, 114, FROG);
        // A few wheels on the runs against the wall, never the same way up twice.
        for (int x : new int[]{21, 36, 57, 70, 83, 97, 109}) h.set(x, x % 2 == 0 ? 23 : 21, 113, x % 3 == 0 ? "create:orange_valve_handle[facing=south]" : "create:copper_valve_handle[facing=south]");
        Lights.sign(h.to(23, 21, 113), "YELLOW  BLUE/ORANGE  BROWN/PURPLE/AND TWO SPARES");
        Lights.sign(h.to(50, 21, 113), "FUEL LINES/TO FUEL WORKS");
    }

    // ---------------------------------------------------------------- the walls

    private static void post(Kit h, int x, boolean north) {
        int wall = north ? 112 : 118, front = north ? 113 : 117;
        String face = north ? "south" : "north";
        h.fill(x, 20, wall, x, 25, wall, DARK);
        h.set(x, 20, front, "allclear:hull_plate_dark_stairs[facing=" + (north ? "north" : "south") + ",half=bottom]");
        h.set(x, 25, front, "allclear:hull_plate_dark_stairs[facing=" + (north ? "north" : "south") + ",half=top]");
        if (x % 2 == 1 && !stripe(x)) h.set(x, 23, front, "allclear:light_strip_warm_white[facing=" + face + ",across=true]");
    }

    /** One of the kit's bays on the south wall, from x to x + w - 1. */
    private static void bay(Builder b, int x, int w, Bay bay) {
        Shells.bay(Kit.at(b, x + w - 1, 20, 118, Direction.NORTH), w, 6, Style.HOT, bay);
    }

    /** A plain stretch of wall for a thing of my own: pale, a dark foot, the shared yellow line on top. */
    private static void plain(Kit h, int x0, int x1, boolean north) {
        int z = north ? 112 : 118;
        h.fill(x0, 20, z, x1, 20, z, "minecraft:gray_concrete").fill(x0, 21, z, x1, 24, z, "minecraft:quartz_bricks").fill(x0, 25, z, x1, 25, z, YELLOW);
    }

    private static void north(Builder b, Kit h) {
        for (int x : NORTH_POSTS) post(h, x, true);
        h.fill(8, 22, 112, 8, 25, 112, DARK).set(8, 23, 113, "allclear:light_strip_warm_white[facing=south,across=true]");
        // The lobby's bench, worn hollow in the middle.
        plain(h, 9, 12, true);
        h.set(9, 20, 113, "allclear:hull_plate_slab[type=top]").set(10, 20, 113, "allclear:hull_plate_slab[type=bottom]").set(11, 20, 113, "allclear:hull_plate_slab[type=top]");
        h.set(12, 20, 113, BARREL + "[facing=up]").set(12, 21, 113, "minecraft:lantern");
        h.hang(9, 22, 113, "minecraft:clock", 0).hang(10, 23, 113, "minecraft:map", 0);
        Lights.sign(h.to(11, 22, 113), "YELLOW HALL/HOT LEVEL/REACTOR: VIA/SUIT-UP ROOM");
        // The safety board.
        plain(h, 14, 18, true);
        h.fill(15, 21, 112, 17, 23, 112, BLACK).set(14, 24, 112, "allclear:hull_vent[facing=south]").set(18, 24, 112, "allclear:hull_vent[facing=south]");
        Lights.note(h.to(16, 22, 113), "SAFETY AWARD/1,000 DAYS/14 FEBRUARY/and a splinter");
        h.hang(16, 23, 113, "minecraft:gold_ingot", 0).hang(15, 22, 113, "minecraft:paper", 1).hang(17, 21, 113, "minecraft:paper", 7);
        h.fill(15, 20, 113, 17, 20, 113, PSLAB.replace("top", "bottom"));
        h.set(18, 20, 113, "minecraft:cauldron").set(14, 20, 113, "supplementaries:sack");
        // Lockers past the last door.
        Shells.bay(Kit.at(b, 112, 20, 112, Direction.SOUTH), 3, 6, Style.HOT, Bay.LOCKERS);
        // The mop race.
        plain(h, 116, 118, true);
        h.set(116, 20, 113, "minecraft:water_cauldron[level=2]").set(117, 20, 113, "minecraft:cauldron").fill(118, 20, 113, 118, 22, 113, "minecraft:lightning_rod[facing=up]");
        h.set(118, 23, 113, "minecraft:white_carpet");
        Lights.note(h.to(116, 22, 113), "MOP RACE/P.G.  5/JUN    2");
        h.hang(117, 23, 113, "minecraft:brush", 1);
    }

    private static void south(Builder b, Kit h) {
        for (int x : SOUTH_POSTS) post(h, x, false);
        plain(h, 9, 12, false);
        plain(h, 36, 36, false);
        plain(h, 68, 68, false);
        plain(h, 102, 102, false);
        h.set(9, 22, 118, "minecraft:red_concrete").set(10, 22, 118, "createdeco:decal_warning[face=wall,facing=north]").set(9, 23, 118, "minecraft:bell[attachment=single_wall,facing=south]");
        h.set(9, 20, 117, CASE + "[facing=north]").set(10, 20, 117, "minecraft:red_carpet");
        bay(b, 20, 3, Bay.TOOLS);
        hose(h, 24);
        bay(b, 28, 3, Bay.LOCKERS);
        bay(b, 32, 3, Bay.TANKS);
        valves(h, 44);
        bay(b, 48, 3, Bay.FAN);
        bay(b, 52, 3, Bay.SEAT);
        duct(h, 56);
        bay(b, 60, 3, Bay.SHELVES);
        bay(b, 64, 3, Bay.CABLES);
        slot(h);
        bay(b, 83, 3, Bay.SCREEN);
        paint(h, 87);
        bay(b, 91, 2, Bay.BAFFLE);
        store(h);
        bay(b, 110, 3, Bay.PIPES);
        taped(h, 114);
        bay(b, 118, 2, Bay.PANEL);
        // The metres to the reactor, on the post at each stripe.
        for (int x : STRIPES) {
            h.set(x, 23, 117, "minecraft:air");
            Lights.sign(h.to(x, 22, 117).turned(Rotation.CLOCKWISE_180), "REACTOR/" + (x + 9) + " M/-->");
        }
    }

    private static void hose(Kit h, int x) {
        plain(h, x, x + 2, false);
        h.fill(x, 21, 118, x + 2, 23, 118, "minecraft:red_concrete").set(x + 1, 22, 118, IRON);
        h.set(x + 1, 22, 117, "create:orange_valve_handle[facing=north]").set(x, 20, 117, "minecraft:water_cauldron[level=3]");
        h.fill(x + 2, 20, 117, x + 2, 21, 117, "minecraft:chain[axis=y]").set(x + 1, 24, 118, "createdeco:decal_fire[face=wall,facing=north]|createdeco:decal_warning[face=wall,facing=north]");
        Lights.note(h.to(x, 23, 117).turned(Rotation.CLOCKWISE_180), "HOSE TESTED/MONDAYS");
    }

    private static void valves(Kit h, int x) {
        plain(h, x, x + 2, false);
        h.fill(x, 21, 118, x + 2, 21, 118, IRON).fill(x, 23, 118, x + 2, 23, 118, "create:copper_casing|minecraft:copper_block");
        for (int u = 0; u < 3; u++) {
            h.set(x + u, 21 + u % 2 * 2, 117, u == 1 ? "create:orange_valve_handle[facing=north]" : "create:copper_valve_handle[facing=north]");
            h.set(x + u, 22, 118, "create:glass_fluid_pipe[axis=y]");
            h.set(x + u, 20, 117, SLAB.replace("top", "bottom"));
        }
        h.set(x, 23, 117, "create:stressometer[facing=north]").set(x + 2, 23, 117, "create:speedometer[facing=north]");
    }

    private static void duct(Kit h, int x) {
        plain(h, x, x + 2, false);
        h.fill(x, 23, 117, x + 2, 24, 117, "createdeco:iron_sheet_metal[axis=x]|minecraft:iron_block");
        h.fill(x + 1, 20, 118, x + 1, 22, 118, "createdeco:iron_sheet_metal[axis=y]|minecraft:iron_block").set(x + 1, 21, 117, "allclear:hull_vent[facing=north]");
        h.set(x, 22, 118, "allclear:hull_vent[facing=north]").set(x + 2, 20, 117, "create:cardboard_block").set(x, 20, 117, "supplementaries:sack");
    }

    /** The view into the Turbine Hall: glass in my skin only. */
    private static void slot(Kit h) {
        plain(h, 70, 75, false);
        h.air(70, 22, 118, 75, 23, 118).fill(70, 22, 119, 75, 23, 119, "create:framed_glass|minecraft:glass");
        h.fill(70, 21, 117, 75, 21, 117, SLAB).fill(70, 24, 117, 75, 24, 117, PSLAB);
        h.set(72, 20, 117, "create:orange_seat").set(73, 20, 117, "create:orange_seat");
        h.set(70, 20, 117, BARREL + "[facing=up]").set(70, 21, 117, "minecraft:air").set(70, 21, 117, SLAB);
        h.hang(75, 20, 117, "minecraft:paper", 1);
        Lights.sign(h.to(72, 20, 117).turned(Rotation.CLOCKWISE_180), "");
        h.set(72, 20, 117, "create:orange_seat");
        Lights.sign(h.to(73, 24, 116).turned(Rotation.CLOCKWISE_180), "");
        h.set(73, 24, 116, "minecraft:air");
        Lights.sign(h.to(73, 21, 116).turned(Rotation.CLOCKWISE_180), "TURBINE HALL/VIEW SLOT");
    }

    /** Pranab's paint: the tin, the washed brush, and his list of jobs. */
    private static void paint(Kit h, int x) {
        plain(h, x, x + 2, false);
        h.fill(x, 22, 118, x + 2, 22, 118, "minecraft:yellow_terracotta");
        h.set(x, 20, 117, IRON).set(x, 21, 117, "supplementaries:jar[facing=north]").put(x, 21, 117, "minecraft:yellow_dye*16");
        h.set(x + 1, 20, 117, SLAB).hang(x + 1, 22, 117, "minecraft:brush", 1);
        h.lectern(x + 2, 20, 117, Direction.NORTH, book("Arrows", "P.G.", "1. Arrows. 2. Stripes. 3. Arrows again, they looked tired next to the stripes. P.G."));
        h.set(x + 1, 21, 117, "minecraft:yellow_candle[lit=true]");
    }

    private static void store(Kit h) {
        h.fill(94, 20, 119, 100, 24, 119, DARK).fill(94, 20, 118, 100, 24, 118, "minecraft:air").fill(94, 25, 118, 100, 25, 118, "minecraft:red_concrete");
        h.fill(94, 19, 116, 100, 19, 117, "minecraft:red_terracotta");
        for (int x = 94; x <= 100; x++) {
            h.set(x, 22, 118, SLAB).set(x, 24, 118, SLAB);
        }
        h.set(94, 20, 118, CASE + "[facing=north]").set(95, 20, 118, CASE + "[facing=north]");
        h.set(96, 20, 118, "minecraft:water_cauldron[level=3]").set(97, 20, 118, BARREL + "[facing=north]").put(97, 20, 118, "minecraft:bread*16", "minecraft:torch*32");
        h.set(98, 20, 118, "supplementaries:sack").set(99, 20, 118, CASE + "[facing=north]").set(100, 20, 118, "minecraft:cauldron");
        h.set(94, 23, 118, "supplementaries:jar[facing=north]").set(96, 23, 118, "create:cardboard_block").set(97, 23, 118, "supplementaries:book_pile[books=3]")
                .set(99, 23, 118, CASE + "[facing=north]").set(100, 23, 118, "minecraft:lantern");
        h.set(98, 21, 118, "minecraft:red_carpet").hang(96, 21, 118, "minecraft:iron_axe", 1).hang(100, 21, 118, "minecraft:lead", 0);
        h.set(97, 25, 117, "allclear:light_strip_warm_white[facing=down,across=false]");
        Lights.sign(h.to(97, 24, 117).turned(Rotation.CLOCKWISE_180), "EMERGENCY/STORE");
    }

    /** Gudrun's sign, taped over while she thought about it. */
    private static void taped(Kit h, int x) {
        plain(h, x, x + 2, false);
        h.fill(x, 21, 118, x + 2, 23, 118, "minecraft:light_gray_concrete");
        Lights.note(h.to(x + 1, 22, 117).turned(Rotation.CLOCKWISE_180), "\u00a7mVISITORS\u00a7r/\u00a7mWELCOME\u00a7r");
        h.hang(x, 22, 117, "minecraft:paper", 1).hang(x + 2, 22, 117, "minecraft:paper", 3);
        h.set(x, 20, 117, "supplementaries:planter").set(x, 21, 117, "minecraft:fern").set(x + 2, 20, 117, "create:orange_seat");
    }

    // ---------------------------------------------------------------- doors

    private static void door(Kit h, Door d, boolean north) {
        int wall = north ? 112 : 118, front = north ? 113 : 117, near = north ? 114 : 116, x0 = d.x, x1 = d.x + 4;
        for (int x : new int[]{x0 - 1, x1 + 1}) {
            h.fill(x, 20, wall, x, 24, wall, d.colour).set(x, 25, wall, DARK);
            h.set(x, 22, front, "allclear:light_strip_warm_white[facing=" + (north ? "south" : "north") + ",across=false]");
            // A blade in the door's colour, out over the walk like a shop sign, to be seen from either end.
            h.fill(x, 24, Math.min(front, near), x, 25, Math.max(front, near), d.colour);
        }
        h.air(x0, 20, wall, x1, 23, wall).fill(x0, 24, wall, x1, 24, wall, d.colour);
        if (!north) h.fill(x0, 25, wall, x1, 25, wall, DARK);
        Kit s = h.to(x0 + 2, 24, front);
        Lights.sign(north ? s : s.turned(Rotation.CLOCKWISE_180), d.name);
        // Its colour on the floor, as an arrow pointing in.
        h.fill(x0, 19, wall, x1, 19, wall, d.colour).fill(x0 + 1, 19, front, x1 - 1, 19, front, d.colour).set(x0 + 2, 19, near, d.colour);
    }

    // ---------------------------------------------------------------- the arch, the ends

    /** Walk through it on the way in from the reactor: nozzles overhead, lamps, a drain underfoot. */
    private static void arch(Kit h) {
        for (int x : new int[]{22, 25}) {
            h.fill(x, 25, 114, x, 25, 116, "minecraft:yellow_concrete").set(x, 24, 117, "minecraft:lightning_rod[facing=down]");
            h.fill(x, 20, 117, x, 23, 117, GIRDER + "[axis=y]").set(x, 22, 117, IRON).set(x, 24, 117, IRON).fill(x, 25, 117, x, 25, 118, IRON);
        }
        for (int x = 23; x <= 24; x++) {
            h.fill(x, 25, 114, x, 25, 116, "createdeco:iron_sheet_metal[axis=x]|minecraft:iron_block");
            for (int z = 114; z <= 116; z += 2) h.set(x, 24, z, "minecraft:lightning_rod[facing=down]");
            h.fill(x, 19, 114, x, 19, 116, GRATE).fill(x, 18, 114, x, 18, 116, DARK);
        }
        h.set(23, 18, 115, FROG);
        for (int z = 114; z <= 116; z++) h.set(22, 19, z, z == 115 ? "minecraft:black_concrete" : YELLOW).set(25, 19, z, z == 115 ? "minecraft:black_concrete" : YELLOW);
        Lights.sign(h.to(22, 22, 116).turned(Rotation.CLOCKWISE_90), "");
        h.set(22, 22, 116, "minecraft:air");
        Lights.sign(h.to(21, 22, 117).turned(Rotation.CLOCKWISE_90), "DECONTAMINATION/WALK, DO NOT/STOP TO CHAT");
    }

    /** The east end: a lit map of the level, north on the left as one faces it. */
    private static void ends(Kit h) {
        h.fill(119, 20, 114, 119, 25, 118, BLACK).fill(119, 20, 112, 119, 25, 113, BLACK);
        h.fill(119, 20, 115, 119, 25, 115, "minecraft:smooth_quartz").set(119, 20, 115, FROG);
        // Each room beside the hall, in its door's colour, as far along as its door is.
        room(h, 113, 21, NORTH[0].colour);
        room(h, 113, 23, NORTH[1].colour);
        room(h, 113, 25, NORTH[2].colour);
        room(h, 116, 20, SOUTH[0].colour);
        room(h, 116, 22, SOUTH[1].colour);
        room(h, 116, 24, SOUTH[2].colour);
        h.set(119, 25, 117, SOUTH[3].colour).set(119, 25, 116, SOUTH[3].colour);
        // The reactor, past the suit-up room.
        h.set(119, 20, 118, "minecraft:shroomlight").set(119, 21, 118, "minecraft:orange_concrete");
        for (int y = 21; y <= 25; y += 2) h.set(119, y, 112, FROG);
        h.set(119, 23, 118, FROG);
        h.fill(118, 25, 113, 118, 25, 117, "allclear:hull_plate_dark_slab[type=top]");
        Lights.sign(h.to(118, 22, 112).turned(Rotation.CLOCKWISE_90), "");
        h.set(118, 22, 112, "minecraft:air");
        Lights.sign(h.to(118, 22, 118).turned(Rotation.CLOCKWISE_90), "HOT LEVEL/YOU CAME IN/AT THE BOTTOM/LIGHT: REACTOR");
        h.set(118, 20, 112, "supplementaries:planter").set(118, 21, 112, "minecraft:azalea").set(118, 20, 118, "create:orange_seat").set(118, 20, 117, BARREL + "[facing=up]")
                .set(118, 21, 117, "minecraft:lantern");
    }

    private static void room(Kit h, int z, int y, String colour) { h.fill(119, y, z, 119, y, z + 1, colour); }

    // ---------------------------------------------------------------- the one lever

    private static void alarm(Kit h) {
        h.set(12, 20, 117, IRON).set(12, 21, 117, "minecraft:lever[face=floor,facing=north]").works(12, 21, 117, ALARM, How.FLIP);
        h.fill(11, 19, 116, 13, 19, 117, YELLOW);
        h.set(12, 19, 117, IRON).shows(12, 19, 117, ALARM, IRON, "minecraft:shroomlight");
        Lights.sign(h.to(11, 20, 117).turned(Rotation.CLOCKWISE_90), "PRESS TO TEST/IT IS LOUD/I DID WARN/P.G.");
    }

    // ---------------------------------------------------------------- finds

    private static void finds(Kit h) {
        // Stripe 40 m has a very small smiley in it.
        named(h, 31, 20, 116, "minecraft:yellow_dye", ":)  P.G.");
    }

    private static ItemStack book(String title, String by, String text) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), by, 0, List.of(Filterable.passThrough(Component.literal(text))), true));
        return book;
    }

    /** A thing lying on something, with its name on it. */
    private static void named(Kit p, int x, int y, int z, String item, String name) {
        var s = p.spot(x, y, z);
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new net.minecraft.world.entity.decoration.ItemFrame(p.b.level().getLevel(), p.b.world(s.getX(), s.getY(), s.getZ()), Direction.UP);
        var tag = new net.minecraft.nbt.CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        p.b.level().addFreshEntity(f);
    }
}

package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;

/**
 * D3, Service Bay: the garage where Dumpling's cutters are kept. The cutter rack fills the east wall, the pit with its
 * hoist lies in the middle, fuel stands north-west, tyres north-east, paint south-east, the bench along the south wall.
 * Everything is in the lab's own coordinates. Floor blocks at y -41, walls in the skin round the box.
 */
public final class ServiceBay {
    private static final String HOIST = "D3:hoist", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark", PALE = "allclear:hull_plate|minecraft:white_concrete",
            IRON = "create:industrial_iron_block", TILES = "minecraft:deepslate_tiles", WALK = "minecraft:polished_andesite", EDGE = "minecraft:smooth_basalt",
            DRUM = "chipped:metal_barrel[facing=up]", GIRDER = "create:metal_girder[axis=y]|minecraft:iron_bars", WHEEL = "offroad:rockcutting_wheel",
            LAMP = "createdeco:yellow_industrial_iron_lamp", SEAT = "create:orange_seat|allclear:hull_plate_dark_slab", FROG = "minecraft:ochre_froglight",
            CANDLE = "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(215, -37, 113)
            .clear(195, -40, 111, 202, -40, 115, "the way from the door to the pit")
            .clear(203, -42, 112, 210, -40, 115, "the pit")
            .clear(195, -40, 111, 195, -36, 115, "the west door")
            .target("pit floor", 207, -42, 113).target("hoist lever", 200, -40, 117).target("cutter rack", 213, -40, 113).target("fuel store", 198, -40, 106)
            .target("tyres", 212, -40, 108).target("paint corner", 213, -40, 120).target("workbench", 204, -40, 121)
            .allow(WHEEL)
            .view("from-lever", 198, -40, 118, 208, -36, 113).view("bench", 204, -40, 117, 203, -38, 124).view("names", 206, -40, 111, 206, -38, 103);

    private ServiceBay() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 4, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state("minecraft:deepslate_bricks"));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        floor(h);
        walls(h);
        ceiling(h);
        door(h);
        pit(h);
        hoist(h);
        rack(h);
        fuel(h);
        names(b, h);
        tyres(h);
        paint(h);
        bench(h);
        yard(b, h);
    }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        for (int x = 195; x <= 217; x++) for (int z = 104; z <= 124; z++) {
            boolean way = z >= 111 && z <= 115 || x >= 199 && x <= 201;
            String s = way ? WALK : x == 195 || x == 217 || z == 104 || z == 124 ? EDGE : TILES;
            // Oil where people worked: by the bench, the rack and the fuel.
            boolean worked = z >= 120 && x >= 200 && x <= 209 || x >= 212 && z >= 108 && z <= 120 || x <= 200 && z >= 105 && z <= 109 || x >= 202 && x <= 211 && (z == 109 || z == 118);
            if (worked && h.roll(x, -41, z, 31, 5) == 0) s = h.roll(x, -41, z, 32, 2) == 0 ? "minecraft:blackstone" : "minecraft:polished_blackstone";
            h.set(x, -41, z, s);
        }
        h.fill(194, -41, 111, 194, -41, 115, ORANGE);
    }

    /** Dark foot, pale band, dark head; steel ribs every four standing out, a pipe and a duct across them. */
    private static void walls(Kit h) {
        for (int y = -40; y <= -30; y++) {
            String s = y <= -39 ? "createdeco:dusk_bricks|minecraft:deepslate_bricks" : y <= -34 ? PALE : "minecraft:polished_deepslate";
            h.fill(195, y, 103, 217, y, 103, s).fill(195, y, 125, 217, y, 125, s).fill(194, y, 104, 194, y, 124, s).fill(218, y, 104, 218, y, 124, y <= -33 ? DARK : s);
        }
        for (int x : new int[]{198, 202, 210, 214}) for (int z : new int[]{104, 124}) {
            h.fill(x, -40, z, x, -31, z, x == 198 || x == 210 ? GIRDER : "minecraft:polished_deepslate_wall").set(x, -40, z, IRON).set(x, -30, z, IRON);
        }
        for (int z : new int[]{106, 110, 116, 120}) h.fill(195, -40, z, 195, -31, z, z == 106 || z == 120 ? "createdeco:industrial_iron_bars|minecraft:iron_bars" : GIRDER).set(195, -40, z, IRON).set(195, -30, z, IRON);
        for (int x = 195; x <= 217; x++) for (int z : new int[]{104, 124}) {
            if (x % 4 == 2 && x != 206) continue;
            h.set(x, -32, z, "create:glass_fluid_pipe[axis=x]").set(x, -30, z, "createdeco:iron_sheet_metal[axis=x]");
        }
        for (int z = 104; z <= 124; z++) {
            if (z != 106 && z != 110 && z != 116 && z != 120) h.set(195, -33, z, "create:glass_fluid_pipe[axis=z]").set(195, -30, z, "createdeco:iron_sheet_metal[axis=z]");
        }
        for (int x : new int[]{200, 212}) {
            h.set(x, -35, 104, LAMP + "[facing=south,lit=true,inverted=true]|" + FROG).set(x, -35, 124, LAMP + "[facing=north,lit=true,inverted=true]|" + FROG);
        }
        for (int z : new int[]{108, 118}) h.set(195, -35, z, LAMP + "[facing=east,lit=true,inverted=true]|" + FROG);
        h.set(195, -32, 108, "allclear:hull_vent[facing=east]").set(195, -36, 122, "createdeco:decal_warning[face=wall,facing=east]");
        // A duct high over the rack, so the east wall is not one slab.
        h.fill(217, -31, 104, 217, -31, 124, "createdeco:iron_sheet_metal[axis=z]");
        h.set(200, -31, 104, "allclear:hull_vent[facing=south]").set(212, -31, 124, "factory_blocks:fan_four_on[facing=north]|minecraft:observer[facing=north]");
    }

    /** Dark and calm: beams north to south, plates and ducts between, lamps under the beams. */
    private static void ceiling(Kit h) {
        h.fill(195, -29, 104, 217, -29, 124, TILES);
        for (int x : new int[]{196, 200, 204, 208, 212}) {
            h.fill(x, -30, 105, x, -30, 123, DARK);
            for (int z : new int[]{108, 114, 120}) h.set(x, -30, z, "oritech:ceiling_light[face=ceiling,facing=south]|" + FROG);
        }
        for (int z = 105; z <= 123; z++) {
            h.set(198, -30, z, "createdeco:iron_sheet_metal[axis=z]");
            h.set(206, -30, z, z % 5 == 0 ? "allclear:hull_vent[facing=down]" : "minecraft:polished_deepslate_slab[type=top]");
            h.set(210, -30, z, "create:glass_fluid_pipe[axis=z]");
            h.set(215, -30, z, z % 4 == 0 ? "allclear:hull_vent[facing=down]" : "createdeco:iron_sheet_metal[axis=z]");
        }
    }

    private static void door(Kit h) {
        h.fill(195, -40, 110, 195, -35, 110, ORANGE).fill(195, -40, 116, 195, -35, 116, ORANGE);
        h.fill(194, -40, 111, 195, -36, 115, "minecraft:air").fill(195, -35, 111, 195, -35, 115, ORANGE);
        for (int z : new int[]{110, 116}) h.set(196, -36, z, LAMP + "[facing=east,lit=true,inverted=true]|" + FROG);
        Lights.sign(h.to(196, -35, 113).turned(Rotation.COUNTERCLOCKWISE_90), "SERVICE BAY");
    }

    // ---------------------------------------------------------------- the pit and its hoist

    private static void pit(Kit h) {
        h.fill(203, -42, 112, 210, -41, 115, "minecraft:air");
        for (int x = 203; x <= 210; x++) for (int z = 112; z <= 115; z++) {
            int k = h.roll(x, -43, z, 41, 8);
            h.set(x, -43, z, k == 0 ? "minecraft:blackstone" : k == 1 ? "minecraft:polished_blackstone" : "minecraft:smooth_stone");
        }
        h.fill(203, -42, 111, 210, -42, 111, "minecraft:polished_deepslate").fill(203, -42, 116, 210, -42, 116, "minecraft:polished_deepslate").fill(211, -42, 112, 211, -42, 115, "minecraft:polished_deepslate");
        for (int x : new int[]{206, 209}) h.set(x, -42, 111, LAMP + "[facing=south,lit=true,inverted=true]|" + FROG).set(x, -42, 116, LAMP + "[facing=north,lit=true,inverted=true]|" + FROG);
        h.set(211, -42, 113, LAMP + "[facing=west,lit=true,inverted=true]|" + FROG);
        // Steps at the door end, the whole width.
        for (int z = 112; z <= 115; z++) {
            h.set(203, -41, z, "minecraft:polished_andesite_stairs[facing=west,half=bottom]").set(203, -42, z, WALK);
            h.set(204, -42, z, "minecraft:polished_andesite_stairs[facing=west,half=bottom]");
        }
        // The edge: yellow and black along both sides and the far end, grating beyond it.
        for (int x = 203; x <= 211; x++) for (int z : new int[]{111, 116}) h.set(x, -41, z, x % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete");
        for (int z = 112; z <= 115; z++) h.set(211, -41, z, z % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete");
        String grate = "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]";
        for (int x = 203; x <= 211; x++) h.set(x, -41, 110, grate).set(x, -41, 117, grate);
        // What lives down there.
        h.set(210, -42, 112, "minecraft:cauldron").set(210, -42, 115, "create:orange_toolbox[facing=west]").lay(208, -42, 112, "create:wrench", 1);
    }

    /** Two rails, a trolley, and the spare wheel: down on the pit floor, or hung under the rail. */
    private static void hoist(Kit h) {
        for (int x = 201; x <= 213; x++) h.set(x, -31, 115, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
        for (int x : new int[]{201, 204, 208, 213}) h.set(x, -30, 115, GIRDER);
        h.set(207, -31, 115, IRON);
        String wheel = WHEEL + "[facing=west,axis_along_first=true]|minecraft:stonecutter";
        // The hook hangs high over the pit, clear of the view; the wheel lies below until the lever hauls it up.
        h.fill(207, -33, 115, 207, -32, 115, "minecraft:chain");
        h.set(207, -34, 115, "minecraft:chain").shows(207, -34, 115, HOIST, "minecraft:chain", wheel);
        h.set(207, -35, 115, "minecraft:grindstone[face=ceiling,facing=west]").shows(207, -35, 115, HOIST, "minecraft:grindstone[face=ceiling,facing=west]", "minecraft:air");
        h.set(207, -42, 115, wheel).shows(207, -42, 115, HOIST, wheel, "minecraft:air");
        // The lever on its own low post, beside the walk.
        for (int x = 199; x <= 200; x++) for (int z = 117; z <= 119; z++) h.set(x, -41, z, "minecraft:yellow_concrete");
        h.set(200, -40, 118, DARK).set(200, -39, 118, "minecraft:lever[face=floor,facing=west]").works(200, -39, 118, HOIST, How.FLIP);
        Lights.sign(h.to(199, -40, 118).turned(Rotation.CLOCKWISE_90), "SPARE WHEEL/PULL TO LIFT");
    }

    // ---------------------------------------------------------------- the hero

    private static void rack(Kit h) {
        // A dark back and an orange frame.
        h.fill(217, -40, 107, 217, -33, 121, DARK);
        for (int z : new int[]{107, 121}) h.fill(216, -40, z, 216, -33, z, ORANGE);
        h.fill(216, -33, 107, 216, -33, 121, ORANGE);
        for (int z : new int[]{110, 116}) h.fill(216, -40, z, 216, -34, z, GIRDER);
        // The side bays: wheels on two shelves and the floor.
        int n = 0;
        for (int z : new int[]{108, 109, 117, 118, 119, 120}) {
            h.set(216, -38, z, "minecraft:polished_blackstone_slab[type=top]").set(216, -36, z, "minecraft:polished_blackstone_slab[type=top]");
            for (int y : new int[]{-40, -37, -35}) if ((z + y) % 2 == 0) h.set(216, y, z, WHEEL + "[facing=west,axis_along_first=" + (n++ % 2 == 0) + "]|minecraft:stonecutter");
        }
        // The big cutter head, five across, on its stand: a bright steel rim, five cutters on a dark face, teeth.
        for (int dz = -2; dz <= 2; dz++) for (int dy = -2; dy <= 2; dy++) {
            if (Math.abs(dz) == 2 && Math.abs(dy) == 2) continue;
            boolean rim = Math.abs(dz) == 2 || Math.abs(dy) == 2;
            String s = rim ? "minecraft:iron_block" : DARK;
            h.set(215, -37 + dy, 113 + dz, s);
        }
        for (int d : new int[]{-1, 1}) {
            h.set(215, -37 + d, 110, "minecraft:lightning_rod[facing=north]").set(215, -37 + d, 116, "minecraft:lightning_rod[facing=south]");
            h.set(215, -34, 113 + d, "minecraft:lightning_rod[facing=up]");
        }
        h.set(214, -37, 113, WHEEL + "[facing=west,axis_along_first=true]|minecraft:stonecutter");
        for (int dy : new int[]{-1, 1}) for (int dz : new int[]{-1, 1}) h.set(214, -37 + dy, 113 + dz, WHEEL + "[facing=west,axis_along_first=true]|minecraft:stonecutter");
        for (int z : new int[]{112, 114}) h.set(215, -40, z, "minecraft:polished_deepslate_stairs[facing=" + (z == 112 ? "south" : "north") + ",half=bottom]").set(216, -40, z, IRON);
        h.set(215, -40, 113, IRON).set(216, -39, 113, IRON);
        // Lit from above.
        for (int z : new int[]{108, 111, 115, 119}) h.set(215, -33, z, "allclear:hull_plate_dark_slab[type=top]").set(214, -33, z, LAMP + "[facing=west,lit=true,inverted=true]|" + FROG);
        h.set(213, -41, 111, "allclear:light_strip_warm_white[facing=up,across=false]").set(213, -41, 115, "allclear:light_strip_warm_white[facing=up,across=false]");
        h.set(214, -40, 110, IRON).set(214, -39, 110, IRON);
        Lights.sign(h.to(213, -39, 110).turned(Rotation.CLOCKWISE_90), "CUTTER RACK/spare wheels/for DUMPLING");
        // What this place is, toward the door.
        h.set(202, -40, 110, ORANGE).set(202, -39, 110, ORANGE);
        Lights.sign(h.to(201, -39, 110).turned(Rotation.CLOCKWISE_90), "DUMPLING'S/GARAGE/the big drill");
        h.set(214, -40, 117, "minecraft:chest[facing=west]").put(214, -40, 117, WHEEL + "*45");
        Lights.sign(h.to(213, -40, 117).turned(Rotation.CLOCKWISE_90), "ONE HEAD/OF CUTTERS/TAKE THEM");
    }

    // ---------------------------------------------------------------- the zones

    private static void fuel(Kit h) {
        for (int x = 195; x <= 197; x++) h.set(x, -40, 104, DRUM).set(x, -39, 104, x == 196 ? "create:fluid_tank" : DRUM);
        h.set(195, -38, 104, "create:copper_valve_handle[facing=up]|minecraft:lever[face=floor]").set(197, -38, 104, "minecraft:lantern");
        h.set(199, -40, 104, "minecraft:chest[facing=south]").put(199, -40, 104, "minecraft:coal*64", "minecraft:coal*64");
        h.set(200, -40, 104, "minecraft:coal_block").set(201, -40, 104, "minecraft:coal_block").set(201, -39, 104, "minecraft:polished_blackstone_slab").set(200, -40, 105, "minecraft:polished_blackstone_slab");
        Lights.sign(h.to(199, -38, 104), "FEED DUMPLING/BEFORE YOU/FEED YOU/SEFA");
        h.set(196, -40, 105, DRUM).set(195, -40, 105, DRUM).set(195, -40, 107, "create:fluid_tank").set(195, -39, 107, "create:copper_valve_handle[facing=up]|minecraft:lever[face=floor]");
        for (int x = 195; x <= 197; x++) h.set(x, -41, 107, "minecraft:yellow_concrete");
    }

    /** The names for the machine, painted up and voted on. */
    private static void names(Builder b, Kit h) {
        h.fill(203, -39, 103, 209, -34, 103, "minecraft:smooth_quartz");
        for (int x = 203; x <= 209; x++) h.set(x, -34, 104, "minecraft:polished_blackstone_slab[type=top]");
        for (int x : new int[]{203, 209}) h.fill(x, -39, 104, x, -35, 104, DARK);
        Lights.sign(h.to(206, -35, 104), "NAME THE/MACHINE");
        Lights.note(h.to(205, -37, 104), "§mBIG DIG/§mGNASHER/§mTHE DENTIST/§mMOLLY");
        Lights.note(h.to(207, -37, 104), "§mSIR/DUMPLING");
        h.lay(207, -38, 104, Direction.SOUTH, "minecraft:orange_dye", 0).lay(204, -37, 104, Direction.SOUTH, "minecraft:brush", 1);
        Props.draw("bench-seat", Kit.at(b, 204, -40, 104, Direction.SOUTH), 1);
        h.set(208, -40, 104, "minecraft:cauldron").set(208, -40, 105, CANDLE);
    }

    /** Spare tyres, north-east: two stood against the wall, a stack lying flat. */
    private static void tyres(Kit h) {
        for (int x0 : new int[]{211, 215}) for (int dx = 0; dx < 3; dx++) for (int dy = 0; dy < 3; dy++) h.set(x0 + dx, -40 + dy, 104, dx == 1 && dy == 1 ? IRON : "minecraft:black_wool");
        for (int x = 214; x <= 216; x++) for (int z = 106; z <= 108; z++) {
            if (x == 215 && z == 107) continue;
            h.set(x, -40, z, "minecraft:gray_wool").set(x, -39, z, "minecraft:black_wool");
        }
        h.set(214, -38, 106, "minecraft:gray_carpet").set(216, -38, 108, "minecraft:lantern");
        h.lay(213, -40, 105, Direction.UP, "offroad:large_tire", 1).lay(212, -37, 104, Direction.SOUTH, "offroad:tire", 0).lay(216, -37, 104, Direction.SOUTH, "offroad:small_tire", 0);
        h.set(211, -40, 106, IRON);
        Lights.sign(h.to(211, -40, 107), "SPARE TYRES");
    }

    private static void paint(Kit h) {
        h.fill(211, -39, 125, 213, -35, 125, "minecraft:smooth_quartz");
        // Three sizes of hand: Sefa, Jun, Cadi.
        for (int[] o : new int[][]{{213, -36}, {213, -37}, {212, -37}, {211, -38}}) h.lay(o[0], o[1], 124, Direction.NORTH, "minecraft:orange_dye", (o[0] + o[1]) & 1);
        h.set(213, -38, 124, "createdeco:decal_up[face=wall,facing=north]|minecraft:stone_button[facing=north]");
        Lights.note(h.to(212, -39, 124).turned(Rotation.CLOCKWISE_180), "OUR HANDS/SEFA  JUN/CADI");
        // Paint pots, low in the corner.
        h.set(217, -40, 124, "minecraft:orange_concrete_powder").set(216, -40, 124, "supplementaries:jar[facing=north]|minecraft:decorated_pot").set(215, -40, 124, "minecraft:cauldron").set(217, -40, 123, "minecraft:cauldron");
        h.set(217, -40, 122, "minecraft:cauldron").set(216, -40, 120, "minecraft:orange_concrete_powder").set(217, -40, 119, "supplementaries:jar[facing=west]|minecraft:decorated_pot");
        // One drop cloth against the painted wall.
        for (int[] p : new int[][]{{212, 122}, {212, 123}, {212, 124}, {213, 123}, {213, 124}}) h.set(p[0], -40, p[1], "minecraft:orange_carpet");
        h.set(210, -40, 124, "minecraft:polished_blackstone_wall").set(210, -39, 124, "minecraft:lantern");
    }

    /** The workbench on the south wall, the tool outlines over it, and what hides round it. */
    private static void bench(Kit h) {
        h.fill(200, -38, 125, 209, -35, 125, PALE);
        h.air(202, -38, 124, 202, -34, 124);      // no rib in front of the spanner's outline
        // Painted outlines: axe, pick, shears; and the spanner's, orange and empty.
        for (int[] o : new int[][]{{209, -37}, {209, -36}, {209, -35}, {208, -35}, {206, -37}, {206, -36}, {207, -36}, {205, -36}, {204, -35}, {204, -36}}) h.set(o[0], o[1], 125, "minecraft:gray_concrete");
        for (int[] o : new int[][]{{202, -37}, {202, -36}, {202, -35}, {201, -35}, {203, -35}}) h.set(o[0], o[1], 125, "minecraft:orange_concrete");
        h.lay(209, -36, 124, Direction.NORTH, "minecraft:iron_axe", 0).lay(206, -36, 124, Direction.NORTH, "minecraft:iron_pickaxe", 0).lay(204, -36, 124, Direction.NORTH, "minecraft:shears", 2);
        Lights.note(h.to(201, -37, 124).turned(Rotation.CLOCKWISE_180), "13 mm SPANNER/lent to/Assembly");
        // The bench: steel, not wood.
        for (int x = 201; x <= 208; x++) h.set(x, -39, 124, "allclear:hull_plate_slab[type=top]");
        for (int x : new int[]{201, 205, 208}) h.set(x, -40, 124, GIRDER);
        h.set(208, -38, 124, "minecraft:anvil[facing=west]").set(207, -38, 124, "minecraft:heavy_weighted_pressure_plate").lay(206, -38, 124, "minecraft:iron_ingot", 1)
                .set(205, -38, 124, CANDLE).set(203, -38, 124, "create:orange_toolbox[facing=north]").set(201, -38, 124, "minecraft:grindstone[face=floor,facing=north]");
        // Sefa's radio under the bench, its aerial bent.
        h.set(203, -40, 124, "allclear:short_range_radio[facing=north]|minecraft:note_block").set(202, -40, 124, "minecraft:lightning_rod[facing=up]");
        h.set(206, -40, 124, "supplementaries:jar[facing=north]|minecraft:decorated_pot");
        // A stool, and what is left of a cake.
        h.set(204, -40, 122, "create:orange_seat").set(202, -38, 124, "minecraft:cake[bites=3]");
    }

    /** The rest of the floor: carts, an anvil, cable, gas. */
    private static void yard(Builder b, Kit h) {
        Props.draw("parts-bins", Kit.at(b, 198, -40, 124, Direction.NORTH), 0);          // x 196..198
        Props.draw("gas-bottles", Kit.at(b, 195, -40, 120, Direction.EAST), 1);          // z 118..120
        Props.draw("tool-cart", Kit.at(b, 196, -40, 123, Direction.EAST), 2);            // z 122..123
        Props.draw("tool-cart", Kit.at(b, 209, -40, 119, Direction.SOUTH), 0);
        Props.draw("anvil", Kit.at(b, 207, -40, 107, Direction.SOUTH), 0);
        Props.draw("cable-drum", Kit.at(b, 212, -40, 109, Direction.SOUTH), 0);
        // Where links are mended.
        h.set(197, -40, 108, "minecraft:anvil[facing=east]").set(198, -40, 108, IRON).set(198, -39, 108, "minecraft:heavy_weighted_pressure_plate");
        // A drain can and the jack, left where the last oil change was.
        h.set(199, -40, 121, "minecraft:cauldron").set(200, -40, 121, IRON).set(200, -39, 121, "minecraft:lantern");
        // A drive wheel up on blocks, and crates of spare links.
        h.set(210, -40, 121, IRON).set(210, -39, 121, "create:flywheel[axis=x]").set(209, -40, 121, "minecraft:polished_deepslate_slab").set(211, -40, 121, "minecraft:polished_deepslate_slab");
        h.set(201, -40, 108, "allclear:supply_case[facing=south]").set(202, -40, 108, IRON).set(202, -39, 108, "create:shaft[axis=y]").set(197, -40, 118, "allclear:supply_case[facing=east]");
        h.set(197, -40, 120, SEAT).set(205, -40, 109, SEAT);
        for (int z = 118; z <= 120; z++) h.set(195, -38, z, "minecraft:chain[axis=z]");
    }
}

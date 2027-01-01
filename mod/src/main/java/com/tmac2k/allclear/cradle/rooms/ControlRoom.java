package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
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
import net.minecraft.core.Direction;

/**
 * H2, Control Room. Its card is in docs/cradle/rooms.md. From the door, looking south: the big red lever on its pedestal, the
 * operator's desk in its pit, and the long window into the Reactor Hall. The loop diagram west, the alarm panel east, the tea
 * corner with its chess game in the north-east.
 */
public final class ControlRoom {
    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange",
            IRON = "create:industrial_iron_block", PIPE = "create:glass_fluid_pipe", GIRDER = "create:metal_girder", TOP = "allclear:hull_plate_slab[type=top]",
            DTOP = "allclear:hull_plate_dark_slab[type=top]", DLOW = "allclear:hull_plate_dark_slab[type=bottom]", VENT = "allclear:hull_vent", WARM = "allclear:light_strip_warm_white",
            GUIDE = "allclear:light_strip_orange", GLASS = "connectedglass:borderless_glass|minecraft:glass", SHEET = "createdeco:iron_sheet_metal|minecraft:iron_block",
            CEIL = "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight", FROG = "minecraft:ochre_froglight", DULL = "minecraft:redstone_lamp[lit=false]",
            RED = "minecraft:red_concrete", LENS = "minecraft:red_stained_glass", BARREL = "chipped:metal_barrel", BOXM = "factory_blocks:metalbox";
    /** The one lever. */
    private static final String SCRAM = "H2:scram";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(40, 25, 129)
            .clear(38, 20, 121, 42, 25, 127, "the stair up from the door, and room to see the lever from")
            .clear(31, 23, 132, 51, 25, 133, "the walk along the window")
            .target("the red lever", 40, 24, 126).target("window", 41, 23, 133).target("logic adapter", 33, 23, 132)
            .target("tea", 48, 24, 126).target("diagram", 32, 24, 126).target("alarms", 50, 23, 130)
            .whole("H2:window", new Box(32, 23, 134, 50, 29, 136), ControlRoom::window)
            .view("desk", 35, 24, 123, 42, 24, 132).view("window", 41, 23, 132, 41, 23, 150).view("tea", 44, 24, 128, 49, 24, 123);

    private ControlRoom() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, 29, 21, 120, 53, 31, 134, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);                 // the lab's own coordinates
        floor(h);
        stair(b, h);
        ceiling(h);
        north(b, h);
        south(h);
        window(b);
        diagram(b, h);
        alarms(b, h);
        desk(b, h);
        lever(b, h);
        tea(b, h);
        west(b, h);
    }

    // ---------------------------------------------------------------- floor, roof, walls

    private static void floor(Kit h) {
        for (int x = 30; x <= 52; x++) for (int z = 121; z <= 127; z++) {
            boolean edge = x == 30 || x == 52 || z == 121;
            h.set(x, 23, z, edge ? "minecraft:polished_blackstone" : x == 38 || x == 42 ? "minecraft:orange_concrete" : x > 38 && x < 42 ? "minecraft:light_gray_concrete" : "minecraft:polished_andesite");
        }
        // One step down to the operators: a row of stairs, and the floor a block lower under the window.
        h.fill(30, 23, 127, 52, 23, 127, "allclear:hull_plate_dark_stairs[facing=north,half=bottom]");
        h.fill(30, 23, 128, 52, 25, 133, "minecraft:air");
        for (int x = 30; x <= 52; x++) for (int z = 128; z <= 133; z++) {
            h.set(x, 22, z, "minecraft:polished_andesite");
        }
        // Lamps let into the pit's floor along the window, for the feet.
        for (int x = 34; x <= 49; x += 5) h.set(x, 22, 132, FROG);
    }

    /** The door is four below the floor: a stair up through it, five wide, with a rail round the well. */
    private static void stair(Builder b, Kit h) {
        CradleRooms.box(b, 37, 19, 120, 43, 22, 126, Kit.state(DARK));
        CradleRooms.box(b, 38, 20, 121, 42, 23, 125, Kit.state("minecraft:air"));
        for (int x = 38; x <= 42; x++) {
            boolean side = x == 38 || x == 42;
            h.set(x, 19, 121, side ? "minecraft:orange_concrete" : IRON);
            for (int i = 0; i < 4; i++) {
                if (i > 0) h.fill(x, 20, 122 + i, x, 19 + i, 122 + i, DARK);
                h.set(x, 20 + i, 122 + i, (side ? "allclear:hull_plate_dark_stairs" : "minecraft:quartz_stairs") + "[facing=south,half=bottom]");
            }
        }
        for (int x : new int[]{37, 43}) {
            h.fill(x, 20, 121, x, 23, 121, ORANGE).fill(x, 22, 122, x, 22, 125, PALE).set(x, 21, 123, GUIDE + "[facing=" + (x == 37 ? "east" : "west") + ",across=true]");
            h.fill(x, 24, 122, x, 24, 126, "createdeco:industrial_iron_bars|minecraft:iron_bars").set(x, 25, 126, "createdeco:industrial_iron_bars|minecraft:iron_bars");
        }
        sign(b, 38, 22, 122, Direction.EAST, "CONTROL ROOM");
    }

    private static void ceiling(Kit h) {
        h.fill(30, 31, 121, 52, 31, 133, PALE);
        for (int x : new int[]{35, 41, 47}) {
            h.fill(x, 30, 121, x, 30, x == 41 ? 128 : 133, ORANGE);
            for (int z : new int[]{123, 128}) h.set(x, 29, z, "createdeco:yellow_industrial_iron_lamp[facing=down,lit=true,inverted=true]|minecraft:ochre_froglight");
        }
        for (int x = 30; x <= 52; x++) {
            if (x == 35 || x == 41 || x == 47) continue;
            h.set(x, 30, 125, "allclear:hull_plate_slab[type=top]");
        }
        for (int x : new int[]{32, 38, 44, 50}) for (int z : new int[]{123, 127}) h.set(x, 30, z, CEIL);
        // The light trough over the desk.
        for (int x = 34; x <= 48; x++) {
            if (x == 35 || x == 47) continue;
            h.set(x, 30, 129, DTOP).set(x, 30, 131, DTOP).set(x, 30, 130, x % 3 == 0 ? IRON : WARM + "[facing=down,across=false]");
        }
    }

    private static void north(Builder b, Kit h) {
        Kit n = Kit.at(b, 30, 24, 121, Direction.SOUTH);                       // u = x - 30
        n.fill(0, 0, 0, 22, 6, 0, PALE).fill(0, 0, 0, 22, 0, 0, DARK);
        Shells.bay(n.to(1, 0, 0), 3, 7, Style.HOT, Bay.PIPES);
        Shells.bay(n.to(15, 0, 0), 3, 7, Style.HOT, Bay.PANEL);
        Shells.bay(n.to(19, 0, 0), 3, 7, Style.HOT, Bay.GREEN);
        for (int u : new int[]{0, 4, 14, 18, 22}) n.fill(u, 0, 0, u, 6, 0, ORANGE).fill(u, 5, 1, u, 6, 1, GIRDER + "[axis=y]");
        // Over the stair: the room's name and a strip of light, for whoever leaves.
        n.fill(8, 2, 0, 12, 2, 0, ORANGE).fill(8, 4, 0, 12, 4, 0, VENT + "[facing=south]").fill(8, 6, 1, 12, 6, 1, WARM + "[facing=down,across=true]");
        Lights.sign(n.to(10, 2, 1), "CONTROL ROOM");
        // The drill rota, still ticked.
        n.fill(5, 1, 0, 6, 3, 0, "minecraft:smooth_quartz");
        Lights.note(n.to(5, 2, 1), "DRILL ROTA/EVERY TUESDAY/P.G.");
        Lights.note(n.to(6, 2, 1), "3 Mar  x/10 Mar x/17 Mar x/24 Mar x");
        n.set(5, 1, 1, "create:clipboard[face=wall,facing=south]").hang(6, 1, 1, "minecraft:feather", 1).set(5, 3, 1, WARM + "[facing=south,across=true]").set(6, 3, 1, WARM + "[facing=south,across=true]");
        n.set(5, 4, 0, VENT + "[facing=south]").set(6, 4, 0, VENT + "[facing=south]");
        n.set(13, 2, 0, "allclear:monitor[facing=south]").set(13, 4, 1, "create:copper_casing").set(13, 1, 1, BOXM);
        n.fill(5, 5, 1, 6, 5, 1, TOP).fill(15, 5, 1, 17, 5, 1, TOP);
    }

    /** Round the window: the skin is the wall here. */
    private static void south(Kit h) {
        for (int x = 30; x <= 52; x++) {
            boolean frame = x >= 32 && x <= 50;
            h.fill(x, 23, 134, x, 30, 134, frame ? DARK : x % 2 == 0 ? PALE : ORANGE);
            if (frame) h.set(x, 29, 134, IRON).set(x, 30, 134, PALE);
        }
        for (int x : new int[]{31, 51}) h.fill(x, 23, 134, x, 30, 134, ORANGE);
        // Warning lamps over the window: red lenses, dark until the lever is down.
        for (int x : new int[]{35, 38, 44, 47}) {
            h.set(x, 29, 134, DULL).shows(x, 29, 134, SCRAM, DULL, FROG);
            h.set(x, 29, 133, LENS + "_pane[east=true,west=true]");
        }
        h.set(41, 29, 133, "createdeco:decal_electrical[face=wall,facing=north]");
        // The logic adapter's signal, in the wall beside its square.
        h.set(30, 23, 134, DARK).shows(31, 23, 134, SCRAM, DARK, "minecraft:redstone_block");
    }

    /** The long window, through both skins and the hall's lining. Put in after the hall, which draws its wall over it. */
    private static void window(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        for (int x = 33; x <= 49; x++) for (int y = 24; y <= 28; y++) {
            h.set(x, y, 134, x == 36 || x == 46 ? DARK : GLASS);
            h.set(x, y, 135, x == 36 || x == 46 ? DARK : GLASS);
            h.set(x, y, 136, "minecraft:air");
        }
    }

    // ---------------------------------------------------------------- the loop diagram

    /** The reactor loop on the west wall. Seen from the room, north is on the right. */
    private static void diagram(Builder b, Kit h) {
        h.fill(30, 23, 122, 30, 30, 133, PALE).fill(30, 23, 122, 30, 24, 133, DARK);
        h.fill(30, 25, 123, 30, 29, 131, "minecraft:smooth_quartz");
        h.fill(30, 29, 122, 30, 29, 132, ORANGE).fill(30, 25, 122, 30, 29, 122, ORANGE).fill(30, 25, 132, 30, 29, 132, ORANGE);
        // The pool under the core, and the pipes round the loop.
        h.fill(30, 25, 124, 30, 25, 129, "minecraft:blue_concrete");
        h.fill(30, 26, 126, 30, 28, 127, "minecraft:orange_terracotta");
        h.fill(30, 28, 125, 30, 28, 125, "minecraft:orange_concrete").fill(30, 26, 128, 30, 26, 129, "minecraft:orange_concrete").fill(30, 26, 123, 30, 26, 124, IRON);
        h.fill(30, 26, 131, 30, 27, 131, IRON);
        h.fill(30, 27, 123, 30, 28, 124, IRON);
        lamp(h, 130, 26, "H2:pump");
        lamp(h, 127, 27, "H2:core");
        lamp(h, 123, 28, "H2:turbine");
        lamp(h, 126, 25, "H2:pool");
        sign(b, 31, 26, 131, Direction.EAST, "PUMP");
        sign(b, 31, 28, 128, Direction.EAST, "CORE");
        sign(b, 31, 28, 122, Direction.EAST, "TURBINE");
        sign(b, 31, 25, 123, Direction.EAST, "POOL");
        sign(b, 31, 30, 127, Direction.EAST, "REACTOR LOOP");
        h.fill(31, 30, 123, 31, 30, 126, WARM + "[facing=down,across=false]").fill(31, 30, 128, 31, 30, 131, WARM + "[facing=down,across=false]");
        h.set(31, 27, 130, "create:stressometer[facing=east]").set(31, 27, 122, "create:speedometer[facing=east]");
    }

    private static void lamp(Kit h, int z, int y, String id) { h.set(30, y, z, FROG).shows(30, y, z, id, FROG, DULL); }

    private static void sign(Builder b, int x, int y, int z, Direction out, String text) { Lights.sign(Kit.at(b, x, y, z, out), text); }

    // ---------------------------------------------------------------- the alarm panel

    private static void alarms(Builder b, Kit h) {
        h.fill(52, 23, 122, 52, 30, 133, PALE).fill(52, 23, 122, 52, 24, 133, DARK);
        h.fill(52, 25, 126, 52, 29, 133, DARK).fill(52, 29, 126, 52, 29, 133, ORANGE).fill(52, 25, 126, 52, 29, 126, ORANGE);
        // Rows of lamps, most dead.
        for (int z = 127; z <= 132; z++) for (int y = 26; y <= 28; y++) {
            int n = h.roll(52, y, z, 7, 7);
            h.set(52, y, z, n == 0 ? FROG : n == 1 ? BOXM : DULL);
        }
        h.set(52, 27, 128, FROG).set(52, 26, 131, FROG);
        // The warning row: red lenses with their lamps behind.
        for (int z : new int[]{128, 130, 132}) {
            h.set(52, 28, z, DULL).shows(52, 28, z, SCRAM, DULL, FROG);
            h.set(51, 28, z, LENS + "_pane[north=true,south=true]");
        }
        sign(b, 51, 29, 129, Direction.WEST, "ALARMS");
        h.fill(51, 30, 127, 51, 30, 132, WARM + "[facing=down,across=false]");
        h.fill(51, 25, 127, 51, 25, 132, DTOP);
        h.set(51, 23, 129, BARREL + "[facing=west]").put(51, 23, 129, "minecraft:paper*6", "create:wrench").set(51, 23, 130, BOXM).set(51, 23, 131, "create:copper_casing");
        h.set(51, 24, 131, "allclear:supply_case[facing=west]").set(51, 24, 129, "create:nixie_tube|minecraft:lantern");
        h.set(51, 23, 133, "minecraft:potted_fern");
        // North of the panel: the tea corner's wall.
        Kit e = Kit.at(b, 52, 24, 122, Direction.WEST);
        e.fill(0, 0, 0, 3, 0, 0, DARK).fill(0, 4, 0, 3, 4, 0, ORANGE);
        e.set(1, 2, 0, "minecraft:smooth_quartz").set(2, 2, 0, "minecraft:smooth_quartz");
        Lights.lamp(e.to(0, 2, 1), Lamp.SCONCE, 0);
        e.fill(1, 1, 1, 3, 1, 1, TOP);
        e.set(1, 2, 1, "supplementaries:jar[facing=west]").set(2, 2, 1, "minecraft:potted_red_tulip").set(3, 2, 1, "supplementaries:jar[facing=west]");
        e.put(1, 2, 1, "minecraft:cookie*6").put(3, 2, 1, "minecraft:dried_kelp*9");
        e.fill(1, 3, 0, 2, 3, 0, VENT + "[facing=west]");
    }

    // ---------------------------------------------------------------- the desk

    /** A shallow curve of slopes in the pit, its instruments behind them. The lever stands in the gap in its middle. */
    private static void desk(Builder b, Kit h) {
        int[] levers = {35, 38, 44, 48};
        String[] ids = {"H2:pump", "H2:core", "H2:turbine", "H2:pool"}, names = {"PUMP LAMP", "CORE LAMP", "TURBINE LAMP", "POOL LAMP"};
        for (int x = 34; x <= 48; x++) {
            if (x >= 39 && x <= 42) continue;
            int z = x <= 35 || x >= 47 ? 130 : 131;                     // the front row
            h.set(x, 23, z, "minecraft:smooth_quartz_stairs[facing=south,half=bottom]").set(x, 23, z + 1, x % 4 == 0 ? IRON : PALE);
            if (x == 36 || x == 46) h.set(x, 23, 130, "minecraft:smooth_quartz_stairs[facing=south,half=bottom]");
        }
        for (int i = 0; i < 4; i++) {
            int x = levers[i], z = x <= 35 || x >= 47 ? 131 : 132;
            h.set(x, 24, z, "minecraft:lever[face=floor,facing=north]").works(x, 24, z, ids[i], How.FLIP);
            sign(b, x, 23, z - 1, Direction.NORTH, names[i]);
        }
        h.set(34, 24, 131, "create:nixie_tube|minecraft:lantern").set(36, 24, 132, "create:nixie_tube|minecraft:lantern");
        h.set(37, 24, 132, "minecraft:ochre_froglight").set(45, 24, 132, "minecraft:ochre_froglight").set(48, 24, 131, "create:nixie_tube|minecraft:lantern");
        h.set(43, 24, 132, "create:nixie_tube|minecraft:lantern").set(46, 24, 132, "minecraft:heavy_weighted_pressure_plate");
        // The desk's ends, turned back towards the door.
        h.set(33, 23, 130, "allclear:hull_plate_dark_stairs[facing=south]").set(33, 23, 131, ORANGE).set(49, 23, 130, "allclear:hull_plate_dark_stairs[facing=south]").set(49, 23, 131, ORANGE);
        h.set(33, 24, 131, "supplementaries:candle_holder_orange[candles=1,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        h.set(49, 24, 131, "minecraft:lantern");
        h.set(34, 23, 129, "minecraft:smooth_quartz_stairs[facing=east,half=bottom]");
        // What happened to the cushion, beside the brown chair.
        named(h, 46, 23, 129, "minecraft:charcoal", 1, "Burnt cushion");
        Lights.note(Kit.at(b, 47, 23, 129, Direction.NORTH), "sorry. P.");
        // Two seats; the brown one's cushion is the burnt one.
        h.set(37, 23, 129, "bits_n_bobs:orange_chair[facing=south]|create:orange_seat").set(45, 23, 129, "bits_n_bobs:brown_chair[facing=south]|create:brown_seat");
        // The button, low on the lamp post at the window.
        h.set(50, 23, 133, DARK).set(50, 24, 133, DARK).set(49, 24, 133, "minecraft:polished_blackstone_button[face=wall,facing=west]").works(49, 24, 133, "H2:notthis", How.PRESS);
        h.set(50, 25, 133, DULL).shows(50, 25, 133, "H2:notthis", DULL, FROG);
        Lights.note(Kit.at(b, 50, 23, 132, Direction.NORTH), "not this one");
    }

    /** The oversized red lever: an orange pedestal four wide, a red grip between two cheeks, and a slim arm leaning back from it. */
    private static void lever(Builder b, Kit h) {
        h.fill(39, 23, 129, 42, 23, 129, ORANGE).fill(40, 24, 129, 41, 24, 129, RED);
        h.set(39, 24, 129, "allclear:hull_plate_dark_stairs[facing=east,half=bottom]").set(42, 24, 129, "allclear:hull_plate_dark_stairs[facing=west,half=bottom]");
        for (int x = 39; x <= 42; x++) for (int y = 23; y <= 24; y++) h.works(x, y, 129, SCRAM, How.FLIP);
        for (int x = 40; x <= 41; x++) h.set(x, 25, 129, "minecraft:lever[face=floor,facing=north]").works(x, 25, 129, SCRAM, How.FLIP);
        h.fill(41, 24, 130, 41, 25, 130, "minecraft:red_nether_brick_wall").set(41, 26, 130, RED);
        sign(b, 42, 24, 128, Direction.NORTH, "THE BIG ONE/STOPS IT ALL");
        sign(b, 39, 24, 128, Direction.NORTH, "DO NOT LEAN/P.G.");
    }

    // ---------------------------------------------------------------- the tea corner

    private static void tea(Builder b, Kit h) {
        // The board: a game stopped, and no white bishop.
        for (int x = 47; x <= 49; x++) for (int z = 123; z <= 125; z++) h.set(x, 24, z, (x + z) % 2 == 0 ? "minecraft:smooth_quartz" : "minecraft:polished_blackstone");
        h.set(47, 25, 123, "minecraft:end_rod[facing=up]").set(49, 25, 123, "minecraft:white_candle[candles=1]").set(48, 25, 124, "minecraft:birch_button[face=floor]");
        h.set(47, 25, 124, "minecraft:polished_blackstone_button[face=floor]").set(48, 25, 125, "minecraft:black_candle[candles=1]").set(49, 25, 125, "minecraft:black_candle[candles=1]");
        h.set(46, 24, 124, TOP).set(50, 24, 124, TOP);
        mug(h, 46, 25, 124, "Pranab's mug");
        mug(h, 50, 25, 124, "Gudrun's mug");
        h.set(45, 24, 124, "bits_n_bobs:orange_chair[facing=east]|create:orange_seat").set(51, 24, 124, "bits_n_bobs:gray_chair[facing=west]|create:gray_seat");
        // The scrap under his mug.
        Lights.note(Kit.at(b, 46, 24, 123, Direction.WEST), "1. Bishop takes/knight. 2. She/has no answer.");
        Lights.note(Kit.at(b, 46, 24, 125, Direction.WEST), "3. Then what/would we do/at four?");
        // Her side of the board only.
        named(h, 50, 24, 123, "minecraft:wheat_seeds", 1, "Crumbs");
        named(h, 50, 24, 125, "minecraft:wheat_seeds", 5, "Crumbs");
        // The kettle, by the wall.
        h.set(44, 24, 122, BARREL + "[facing=up]").set(44, 25, 122, "farmersdelight:cooking_pot[facing=south]|minecraft:cauldron");
        h.set(45, 24, 122, BARREL + "[facing=south]").put(45, 24, 122, "minecraft:bread*2", "minecraft:sugar*8").set(45, 25, 122, "minecraft:cake");
        h.set(51, 24, 122, "supplementaries:sack").set(51, 24, 126, "minecraft:potted_dead_bush");
        h.fill(46, 24, 126, 50, 24, 126, "minecraft:orange_carpet").set(45, 24, 123, "minecraft:white_carpet").set(45, 24, 125, "minecraft:white_carpet");
    }

    private static void mug(Kit h, int x, int y, int z, String name) { named(h, x, y, z, "create:builders_tea", 0, name); }

    /** A find lying on something, with its name on it. */
    private static void named(Kit p, int x, int y, int z, String item, int spin, String name) {
        var s = p.spot(x, y, z);
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(name));
        var f = new net.minecraft.world.entity.decoration.ItemFrame(p.b.level().getLevel(), p.b.world(s.getX(), s.getY(), s.getZ()), Direction.UP);
        var tag = new net.minecraft.nbt.CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        p.b.level().addFreshEntity(f);
    }

    // ---------------------------------------------------------------- the west side

    /** The logs under the diagram, the plotting table, and the square for the logic adapter. */
    private static void west(Builder b, Kit h) {
        h.set(31, 24, 122, BARREL + "[facing=east]").put(31, 24, 122, "minecraft:paper*9").set(31, 24, 123, BOXM).set(31, 24, 124, "allclear:supply_case[facing=east]");
        h.set(31, 25, 123, "create:clipboard[face=floor,facing=east]").set(31, 24, 125, "create:copper_casing").set(31, 24, 126, DLOW).set(31, 24, 127, BARREL + "[facing=up]");
        h.set(31, 25, 127, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        // The plotting table.
        h.set(33, 24, 124, IRON).set(33, 24, 125, DTOP).set(33, 24, 126, IRON).set(34, 24, 124, DTOP).set(34, 24, 125, DTOP).set(34, 24, 126, DTOP);
        h.set(33, 25, 124, "minecraft:lantern").lay(34, 25, 125, "minecraft:map", 0).lay(34, 25, 126, "minecraft:paper", 1).lay(33, 25, 125, "minecraft:compass", 0).lay(34, 25, 124, "minecraft:clock", 0);
        h.set(35, 24, 125, "create:orange_seat");
        h.set(36, 24, 122, "create:cardboard_block").set(35, 24, 122, "create:cardboard_block").set(35, 25, 122, "supplementaries:sack");
        // The adapter's place, and its cable along the wall to the desk.
        Works.square(Kit.at(b, 31, 23, 132, Direction.SOUTH), 2, 2, "");
        sign(b, 32, 25, 133, Direction.NORTH, "LOGIC ADAPTER");
        h.fill(31, 22, 131, 33, 22, 131, "bits_n_bobs:industrial_grating|minecraft:iron_block");
        h.set(31, 24, 133, "createaddition:connector[facing=south]|minecraft:lightning_rod[facing=north]").set(32, 24, 133, "createdeco:decal_electrical[face=wall,facing=north]");
    }

    // ---------------------------------------------------------------- a look into the hall

    /** {@code h2-window}: this room and the Reactor Hall together, as the world has them, pictured from the door and the glass. */
    public static void checks(java.util.Map<String, java.util.function.Supplier<com.tmac2k.allclear.cradle.CradleLab.Check>> to) {
        to.put("h2-window", () -> new com.tmac2k.allclear.cradle.CradleLab.Check() {
            net.minecraft.core.BlockPos o;

            net.minecraft.core.BlockPos at(int x, int y, int z) { return o.offset(x, y, z); }

            @Override
            public void start(com.tmac2k.allclear.cradle.CradleLab lab) {
                o = lab.at.atY(0).offset(-16, 0, -112);
                var a = at(14, 0, 115).subtract(lab.at);
                var z = at(68, 0, 184).subtract(lab.at);
                lab.hold(a.getX(), a.getZ(), z.getX(), z.getZ());
            }

            private Builder all(com.tmac2k.allclear.cradle.CradleLab lab, int x0, int z0, int x1, int z1) {
                return Builder.live(lab.level, new net.minecraft.world.level.levelgen.structure.BoundingBox(x0, lab.level.getMinBuildHeight(), z0, x1, lab.level.getMaxBuildHeight() - 1, z1), o, net.minecraft.world.level.block.Rotation.NONE);
            }

            @Override
            public String tick(com.tmac2k.allclear.cradle.CradleLab lab, int t) throws Exception {
                var a = at(14, 0, 115);
                var z = at(68, 0, 184);
                if (t == 1) {
                    for (String s : com.tmac2k.allclear.cradle.CradleControls.allOn(lab.level, "")) com.tmac2k.allclear.cradle.CradleControls.turn(lab.level, s, false, net.minecraft.core.BlockPos.ZERO, null);
                    for (int cx = a.getX() >> 4; cx <= z.getX() >> 4; cx++) for (int cz = a.getZ() >> 4; cz <= z.getZ() >> 4; cz++) {
                        CradleRooms.room(all(lab, cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15), "H2");
                        CradleRooms.room(all(lab, cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15), "H3");
                    }
                    window(all(lab, a.getX(), a.getZ(), z.getX(), z.getZ()));
                }
                if (t < 400) return null;
                if (t == 420) {
                    clicked = lamps(lab);
                    click(lab, 40, 24, 129);
                }
                if (t == 440) {
                    String back = lamps(lab);
                    boolean ok = clicked.equals("minecraft:ochre_froglight minecraft:redstone_block") && back.equals("minecraft:redstone_lamp allclear:hull_plate_dark");
                    com.tmac2k.allclear.cradle.CradleLab.say("NOTE one click: " + clicked + "; second click: " + back);
                    for (int cx = at(14, 0, 115).getX() >> 4; cx <= at(68, 0, 184).getX() >> 4; cx++) for (int cz = at(14, 0, 115).getZ() >> 4; cz <= at(68, 0, 184).getZ() >> 4; cz++) lab.level.setChunkForced(cx, cz, false);
                    String walked = walk(lab);
                    return ok ? walked : "FAIL the lever";
                }
                if (t == 410) click(lab, 40, 25, 129);
                if (t != 400) return null;
                java.util.List<com.tmac2k.allclear.test.CradleViews.Eye> eyes = java.util.List.of(
                        new com.tmac2k.allclear.test.CradleViews.Eye("1-door", at(40, 24, 120), at(40, 25, 134)),
                        new com.tmac2k.allclear.test.CradleViews.Eye("2-mid", at(45, 24, 127), at(39, 24, 150)),
                        new com.tmac2k.allclear.test.CradleViews.Eye("3-glass", at(44, 23, 133), at(41, 21, 157)));
                com.tmac2k.allclear.test.CradleViews.eyes(lab.level, "h2window", at(29, 20, 120), at(63, 42, 178), eyes, java.nio.file.Path.of("views"));
                return null;
            }

            /** One click on the lever turns the warning lamps and the adapter's signal on, a second one on its grip turns them off. */
            private String clicked;

            private String lamps(com.tmac2k.allclear.cradle.CradleLab lab) {
                var l = at(35, 29, 134).subtract(lab.at);
                var s = at(31, 23, 134).subtract(lab.at);
                return lab.id(l.getX(), l.getY(), l.getZ()) + " " + lab.id(s.getX(), s.getY(), s.getZ());
            }

            private void click(com.tmac2k.allclear.cradle.CradleLab lab, int x, int y, int z) {
                var p = at(x, y, z).subtract(lab.at);
                lab.use(p.getX(), p.getY(), p.getZ(), net.minecraft.core.Direction.UP);
            }

            /** Measure 11 again, on a box that reaches down to the door: the room report looks only three below the floor, and this door is four. */
            private String walk(com.tmac2k.allclear.cradle.CradleLab lab) {
                var targets = new java.util.ArrayList<com.tmac2k.allclear.test.CradleReport.Target>();
                targets.add(new com.tmac2k.allclear.test.CradleReport.Target("door", at(40, 20, 120)));
                for (var s : SPEC.targets) targets.add(new com.tmac2k.allclear.test.CradleReport.Target(s.name(), at(s.at().getX(), s.at().getY(), s.at().getZ())));
                var res = com.tmac2k.allclear.test.CradleReport.run(lab.level, new com.tmac2k.allclear.test.CradleReport.Room("H2", at(30, 20, 121), at(52, 30, 133), true, 0,
                        java.util.List.of(), targets, java.util.Set.of(), java.util.List.of()));
                for (var line : res.lines()) if (line.no() == 11) {
                    com.tmac2k.allclear.cradle.CradleLab.say("NOTE from the door " + line);
                    return (line.pass() ? "PASS" : "FAIL") + " pictured, and walked from the door";
                }
                return "FAIL no walk";
            }
        });
    }
}

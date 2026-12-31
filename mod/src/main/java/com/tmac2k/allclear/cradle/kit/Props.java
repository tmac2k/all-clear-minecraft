package com.tmac2k.allclear.cradle.kit;

import com.tmac2k.allclear.cradle.kit.Lights.Lamp;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The things people leave in a room (K3): over sixty sets, each {@code wide} along the wall, {@code deep} out of it and never
 * higher than {@code high}. The hand is at the set's left end against the wall, on the first cell over the floor.
 *
 * <p>Every set comes in three variants with other things on it, not other colours, and can be drawn
 * {@linkplain Kit#mirrored mirrored}. The same set stands at most twice in a room. A set is a beginning: the room's builder adds what only
 * belongs there, from the story sheet.
 */
public final class Props {
    private Props() {}

    public interface Draw {
        /** {@code k} is the variant, 0 to 2. */
        void draw(Kit p, int k);
    }

    /** {@code why}: who used it, and for what. A set with no answer to that has no place here. */
    public record Prop(String id, String group, String why, int wide, int deep, int high, Draw draw) {}

    public static final Map<String, Prop> ALL = new LinkedHashMap<>();

    /** Draws a set. An unknown name or variant is a mistake in the room. */
    public static void draw(String id, Kit p, int variant) {
        Prop s = ALL.get(id);
        if (s == null) throw new IllegalArgumentException("no prop set " + id);
        s.draw.draw(p, Math.floorMod(variant, 3));
    }

    private static void add(String id, String group, int wide, int deep, int high, String why, Draw d) { ALL.put(id, new Prop(id, group, why, wide, deep, high, d)); }

    private static String of(int k, String... each) { return each[k]; }

    // Short names for what comes up all the time.
    static final String TOP = "allclear:hull_plate_slab[type=top]", LEG = "create:metal_girder[axis=y]|minecraft:iron_bars", STEEL = "allclear:hull_plate_dark_slab[type=top]", CASE = "create:industrial_iron_block|minecraft:gray_concrete",
            CABINET = "chipped:metal_barrel[facing=south]|minecraft:barrel[facing=south]", BOARD = "createdeco:industrial_iron_trapdoor[facing=south,open=true,half=bottom]", JAR = "supplementaries:jar[facing=south]|minecraft:decorated_pot",
            BOOKS = "supplementaries:book_pile[books=3]|minecraft:candle", FLATBOOKS = "supplementaries:book_pile_horizontal[books=4,facing=south]|minecraft:bookshelf",
            SHELF = "createdeco:industrial_iron_trapdoor[facing=south,half=top,open=false]";

    private static void chair(Kit p, int u, int d, String facing, String colour) { p.set(u, 0, d, "bits_n_bobs:" + colour + "_chair[facing=" + facing + "]|minecraft:spruce_stairs[facing=" + (facing.equals("south") ? "north" : facing.equals("north") ? "south" : facing.equals("east") ? "west" : "east") + "]"); }

    private static void mug(Kit p, int u, int v, int d, int spin) { p.lay(u, v, d, "farmersdelight:hot_cocoa", spin); }

    private static void lamp(Kit p, int u, int v, int d) { Lights.lamp(p.to(u, v, d), Lamp.DESK, 0); }

    /** Drawings in chalk, up to sixteen dots square: {@code #} white, {@code o} orange. */
    private static final Map<String, String[]> CHALK = Map.of(
            // Forty-one went up, seven stayed.
            "sum", new String[]{"#.#..#......###", "#.#.##...#....#", "###..#..###...#", "..#..#...#....#", "..#.###.......#", "", "", "........#.#.###", "....###.#.#.#.#", "........###.###", "....###...#.#.#", "..........#.###"},
            "score", new String[]{"#.#.#.#..#.#..", "#.#.#.o..#.#..", "#.#.o.#..#.#..", "#.o.#.#..#.#..", "o.#.#.#..#.#..", "", "", "", "#.#.#.#..#.#.#", "#.#.#.o..#.#.#", "#.#.o.#..#.#.#", "#.o.#.#..#.#.#", "o.#.#.#..#.#.#"},
            "bird", new String[]{"......#.......", ".....###......", ".....####.....", "#....#####...#", "##...######.##", ".##.#########.", "..##########..", "...########...", "....######....", ".....####.....", "......##......"},
            "tunnel", new String[]{"......#.......", ".....#.#......", "....#...#.#...", "...#.....#.#..", "..#.........#.", ".#...........#", "", "oooooooooooo..", "", ".#...#..###...", "##..##..#.#...", ".#...#..#.#...", ".#...#..#.#...", "###.###.###..."},
            "mug", new String[]{"....#...#....", ".....#...#...", "....#...#....", "", "...#########.", ".###########.", "#..#########.", "#..#########.", ".###########.", "...#########.", "....#######..", "", "ooooooooooooo"},
            "cat", new String[]{".#......#...", ".##....##...", ".########...", ".#o####o#...", ".########...", "..##oo##....", "...####.....", "..######..##", ".########..#", ".########..#", ".###########", ".##.##.##..."},
            // The last load, underlined twice.
            "load", new String[]{".#..###...#.#", "##..#.#...#.#", ".#..###...###", ".#..#.#.....#", "###.###.#...#", "", "#############", "", "#############"},
            "whale", new String[]{"...#.#......", "....#.......", "............", "..#####...#.#", ".########..#.", "##.#######.#.", "############.", "o#########...", ".oo#####.....", "............."},
            // “The orange one is the mountain.”
            "home", new String[]{".....o........", "....ooo.......", "...ooooo......", "..ooooooo.....", ".ooooooooo....", "ooooooooooo...", "", "..#...#....#..", ".###.###..###.", "..#...#....#..", "..#...#....#..", ".#.#.#.#..#.#."},
            "frog", new String[]{"..##....##..", ".#o##..##o#.", ".##########.", "############", "#..........#", "############", ".##########.", "###.####.###", "##........##"});

    /** A blackboard with one of those on it. */
    private static void chalk(Kit p, int u, int v, int d, String what) {
        String[] rows = CHALK.get(what);
        int wide = 0;
        for (String r : rows) wide = Math.max(wide, r.length());
        long[] dots = new long[16];                                      // a column each, four bits a dot from the top
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) {
            char c = rows[y].charAt(x);
            if (c != '.') dots[x + (16 - wide) / 2] |= (c == 'o' ? 15L : 1L) << 4 * (y + (16 - rows.length) / 2);
        }
        p.set(u, v, d, "supplementaries:blackboard[facing=south]|minecraft:black_concrete").data(u, v, d, t -> {
            t.putLongArray("Pixels", dots);
            t.putBoolean("Waxed", true);
        });
    }

    static {
        // ------------------------------------------------------------ work
        add("workbench", "work", 4, 1, 3, "Jun's: a bench with a vice, and the job he was on", (p, k) -> {
            p.set(0, 0, 0, "minecraft:smithing_table").set(1, 0, 0, TOP).set(2, 0, 0, TOP).set(3, 0, 0, of(k, "minecraft:crafting_table", "minecraft:fletching_table", "chipped:metal_barrel[facing=south]"));
            p.set(0, 1, 0, "minecraft:grindstone[face=floor,facing=south]").lay(1, 1, 0, of(k, "create:wrench", "minecraft:shears", "create:precision_mechanism"), 1).lay(2, 1, 0, of(k, "create:cogwheel", "minecraft:iron_nugget", "minecraft:clock"), 3);
            p.set(3, 1, 0, of(k, "create:orange_toolbox[facing=south]|minecraft:barrel", JAR, "supplementaries:lunch_basket[facing=south]|minecraft:flower_pot"));
            p.hang(1, 2, 0, of(k, "minecraft:iron_axe", "create:goggles", "minecraft:iron_shovel"), 1).set(2, 2, 0, "minecraft:tripwire_hook[facing=south]");
            Lights.lamp(p.to(0, 2, 0), Lamp.BULKHEAD, 0);
        });
        add("solder-bench", "work", 3, 2, 3, "Jun's: small parts, a magnifier and a good chair", (p, k) -> {
            p.fill(0, 0, 0, 2, 0, 0, STEEL).set(0, 0, 0, CABINET).lay(1, 1, 0, of(k, "minecraft:comparator", "create:electron_tube", "minecraft:repeater"), k);
            p.set(0, 1, 0, of(k, "supplementaries:hourglass[facing=up]|minecraft:candle", JAR, "minecraft:daylight_detector")).set(2, 1, 0, of(k, "minecraft:redstone_lamp", "create:desk_bell[facing=up]|minecraft:stone_button[face=floor]", BOOKS));
            chair(p, 1, 1, "north", of(k, "white", "orange", "gray"));
            p.hang(0, 2, 0, "minecraft:paper", 7).hang(2, 2, 0, of(k, "minecraft:map", "minecraft:redstone", "minecraft:paper"), 1);
        });
        add("desk", "work", 3, 2, 2, "Gudrun's kind: a desk where somebody ticked things and checked the ticks", (p, k) -> {
            p.set(0, 0, 0, CABINET).set(1, 0, 0, TOP).set(2, 0, 0, k == 1 ? "minecraft:chiseled_bookshelf[facing=south]" : CABINET);
            p.set(0, 1, 0, of(k, BOOKS, "supplementaries:globe[facing=south]|minecraft:flower_pot", FLATBOOKS)).lay(1, 1, 0, of(k, "minecraft:writable_book", "minecraft:paper", "minecraft:book"), of(k, "1", "7", "0").charAt(0) - '0');
            lamp(p, 2, 1, 0);
            chair(p, 1, 1, "north", of(k, "brown", "orange", "black"));
        });
        add("corner-desk", "work", 3, 3, 2, "For somebody who spread out: a desk round a corner", (p, k) -> {
            p.set(0, 0, 0, CABINET).set(1, 0, 0, TOP).set(2, 0, 0, CABINET).set(0, 0, 1, TOP).set(0, 0, 2, "chipped:metal_barrel[facing=east]");
            p.set(0, 1, 0, of(k, "allclear:monitor[facing=south]", BOOKS, "supplementaries:globe_sepia[facing=south]|minecraft:flower_pot")).lay(1, 1, 0, of(k, "minecraft:paper", "minecraft:map", "minecraft:writable_book"), 1);
            lamp(p, 2, 1, 0);
            p.lay(0, 1, 1, of(k, "minecraft:feather", "minecraft:ink_sac", "minecraft:compass"), 3);
            mug(p, 0, 1, 2, 2 + k);
            chair(p, 1, 1, of(k, "north", "west", "north"), of(k, "orange", "gray", "brown"));
        });
        add("drafting-table", "work", 3, 2, 3, "Where the next machine was drawn, and rubbed out, and drawn", (p, k) -> {
            p.set(0, 0, 0, LEG).set(2, 0, 0, LEG).fill(0, 1, 0, 2, 1, 0, "createdeco:industrial_iron_trapdoor[facing=south,half=bottom,open=false]").set(1, 0, 0, "minecraft:cartography_table");
            p.hang(0, 2, 0, "minecraft:map", 0).hang(1, 2, 0, of(k, "minecraft:paper", "minecraft:map", "minecraft:filled_map"), k).set(2, 2, 0, "create:clipboard[face=wall,facing=south]|minecraft:tripwire_hook[facing=south]");
            p.set(k == 1 ? 0 : 2, 0, 1, "supplementaries:urn|minecraft:flower_pot").set(1, 0, 1, of(k, "create:brown_seat|allclear:hull_plate_dark_slab", "create:orange_seat|allclear:hull_plate_dark_slab", "create:black_seat|allclear:hull_plate_dark_slab"));
        });
        add("tool-wall", "work", 4, 1, 3, "Every tool on its own nail; one nail empty", (p, k) -> {
            String[][] t = {{"minecraft:iron_pickaxe", "minecraft:iron_axe", "create:wrench", "minecraft:iron_hoe", "minecraft:shears", "minecraft:brush", "minecraft:iron_shovel"},
                    {"create:wrench", "minecraft:iron_shovel", "minecraft:iron_shovel", "minecraft:shears", "minecraft:iron_pickaxe", "create:super_glue", "minecraft:iron_axe"},
                    {"minecraft:brush", "minecraft:spyglass", "minecraft:iron_pickaxe", "minecraft:compass", "minecraft:iron_axe", "minecraft:lead", "create:wrench"}};
            String[] under = {"minecraft:bucket", "minecraft:iron_ingot", "minecraft:leather_boots", "create:shaft", "create:cogwheel"};
            int n = 0;
            for (int v = 1; v <= 2; v++) for (int u = 0; u < 4; u++) {
                if (v * 4 + u - 4 == 5 - k) p.set(u, v, 0, "minecraft:tripwire_hook[facing=south]");
                else p.hang(u, v, 0, t[k][n++ % 7], u % 2 == 0 ? 7 : 0);
            }
            p.fill(0, 0, 0, 3, 0, 0, STEEL);                             // a low shelf, with what doesn't hang under it
            for (int u = 0; u < 4; u++) if (u != k) p.lay(u, 0, 0, under[(u + 2 * k) % 5], u + k);
            p.set(k, 0, 0, "chipped:metal_barrel[facing=south]").set(3 - k, 0, 0, of(k, "create:orange_toolbox[facing=south]|minecraft:barrel", "supplementaries:sack|minecraft:composter", "minecraft:cauldron"));
        });
        add("tool-cart", "work", 2, 1, 2, "Rolled to where the work was, and left there", (p, k) -> {
            int a = k == 1 ? 1 : 0, c = 1 - a;
            p.set(a, 0, 0, "functionalstorage:framed_4[facing=south,subfacing=south]|minecraft:barrel[facing=south]").put(a, 0, 0, "minecraft:iron_nugget*32", "create:andesite_alloy*12", "create:shaft*8", "create:cogwheel*6");
            p.set(c, 0, 0, STEEL).lay(c, 0, 0, of(k, "minecraft:bucket", "create:cogwheel", "minecraft:lead"), 1).lay(c, 1, 0, of(k, "create:wrench", "minecraft:shears", "create:shaft"), 1 + 2 * k);
            p.set(a, 1, 0, of(k, "create:orange_toolbox[facing=south]|minecraft:barrel", "minecraft:lantern", "supplementaries:lunch_basket[facing=south]|minecraft:barrel")).hang(c, 1, 0, of(k, "create:goggles", "minecraft:paper", "minecraft:leather"), 0);
        });
        add("spares-rack", "work", 3, 1, 4, "Spares, sorted by a person who hated looking for them", (p, k) -> {
            for (int u : new int[]{0, 2}) p.fill(u, 0, 0, u, 3, 0, "createdeco:industrial_iron_bars|minecraft:iron_bars");
            p.set(1, 0, 0, "chipped:metal_barrel[facing=south]").set(1, 1, 0, of(k, "create:cogwheel[axis=z]|minecraft:lightning_rod", "create:large_cogwheel[axis=z]|minecraft:lightning_rod", "create:shaft[axis=y]|minecraft:lightning_rod")).set(1, 2, 0, STEEL).set(1, 3, 0, of(k, "create:encased_fan[facing=south]|minecraft:dispenser[facing=south]", "create:mechanical_drill[facing=south]|minecraft:pointed_dripstone", "create:mechanical_pump[facing=up]|minecraft:hopper"));
            p.hang(0, 1, 0, of(k, "create:shaft", "create:cogwheel", "minecraft:chain"), 1).hang(2, 2, 0, of(k, "create:andesite_alloy", "create:belt_connector", "minecraft:iron_ingot"), 0);
        });
        add("parts-bins", "work", 3, 1, 3, "Small parts in labelled drawers", (p, k) -> {
            String[] full = {"minecraft:iron_nugget*40", "create:andesite_alloy*24", "minecraft:redstone*30", "create:zinc_nugget*50", "minecraft:copper_ingot*16", "minecraft:string*20"};
            for (int u = 0; u < 3; u++) for (int v = 0; v < 2; v++) {
                boolean one = (u + v + k) % 3 == 0;
                p.set(u, v, 0, one ? "functionalstorage:framed_1[facing=south,subfacing=south]|minecraft:barrel[facing=south]" : "functionalstorage:framed_4[facing=south,subfacing=south]|minecraft:barrel[facing=south]").put(u, v, 0, full[(u + v * 3 + k) % 6], full[(u + v * 3 + k + 2) % 6]);
            }
            p.set(k, 2, 0, "create:clipboard[face=floor,facing=south]|minecraft:candle").set((k + 1) % 3, 2, 0, JAR);
        });
        add("sharpening", "work", 3, 2, 2, "For edges: a wheel, a trough and the filings", (p, k) -> {
            p.set(0, 0, 0, "minecraft:grindstone[face=floor,facing=south]").set(1, 0, 0, of(k, "minecraft:water_cauldron[level=3]", "minecraft:stonecutter[facing=south]", "minecraft:water_cauldron[level=1]")).set(2, 0, 0, CASE);
            p.lay(2, 1, 0, of(k, "minecraft:iron_axe", "minecraft:iron_pickaxe", "create:crushed_raw_iron"), 1).lay(0, 0, 1, "minecraft:iron_nugget", 3).set(1, 0, 1, "minecraft:gray_carpet").hang(1, 1, 0, of(k, "minecraft:shears", "minecraft:leather", "create:goggles"), 0);
        });
        add("anvil", "work", 3, 2, 3, "Tibor's: hot work, and a bucket for after it", (p, k) -> {
            p.set(0, 0, 0, of(k, "minecraft:blast_furnace[facing=south]", "minecraft:furnace[facing=south]", "minecraft:blast_furnace[facing=south]")).set(0, 1, 0, "minecraft:cobbled_deepslate_wall").set(0, 2, 0, "minecraft:cobbled_deepslate_wall");
            p.set(1, 0, 1, of(k, "minecraft:anvil[facing=east]", "minecraft:chipped_anvil[facing=south]", "minecraft:damaged_anvil[facing=east]")).set(2, 0, 0, "minecraft:water_cauldron[level=2]").hang(1, 1, 0, "minecraft:iron_axe", 1).hang(2, 1, 0, of(k, "minecraft:leather_chestplate", "minecraft:iron_ingot", "create:goggles"), 0);
        });
        add("sawhorse", "work", 3, 2, 2, "A plank half cut", (p, k) -> {
            p.set(0, 0, 0, LEG).set(2, 0, 0, LEG).fill(0, 1, 0, 2, 1, 0, of(k, "allclear:hull_plate_slab[type=bottom]", "allclear:hull_plate_slab[type=bottom]", "allclear:hull_plate_dark_slab[type=bottom]"));
            p.lay(1, 0, 1, of(k, "minecraft:stick", "create:iron_sheet", "minecraft:iron_axe"), k + 1).set(k == 1 ? 0 : 2, 0, 1, of(k, "chipped:metal_barrel[facing=up]", "supplementaries:sack|minecraft:composter", "minecraft:composter")).set(1, 0, 0, "minecraft:heavy_weighted_pressure_plate");
        });
        add("paint", "work", 3, 1, 3, "Orange for people, yellow for pipes, and a brush gone hard", (p, k) -> {
            p.set(0, 0, 0, "minecraft:cauldron").set(1, 0, 0, STEEL).set(2, 0, 0, of(k, "minecraft:orange_shulker_box", "chipped:metal_barrel[facing=up]", "minecraft:yellow_shulker_box"));
            p.lay(1, 1, 0, "minecraft:brush", 3).set(0, 1, 0, "minecraft:iron_trapdoor[half=bottom]").set(2, 1, 0, of(k, "minecraft:orange_candle[candles=3]", "minecraft:white_candle[candles=4]", "minecraft:yellow_candle[candles=2]"));
            p.hang(0, 2, 0, "minecraft:orange_dye", 0).hang(1, 2, 0, of(k, "minecraft:yellow_dye", "minecraft:white_dye", "minecraft:black_dye"), 0).set(2, 2, 0, "minecraft:tripwire_hook[facing=south]");
        });
        add("gas-bottles", "work", 3, 1, 3, "Welding gas, chained to the wall as the rules say", (p, k) -> {
            for (int u = 0; u < 3; u++) if (u != 2 - k || k == 0) p.set(u, 0, 0, u == 1 ? "create:copper_backtank[facing=south]|minecraft:decorated_pot" : "mekanism:basic_chemical_tank[facing=south]|minecraft:decorated_pot").set(u, 1, 0, "minecraft:chain[axis=x]");
            else p.set(u, 0, 0, "chipped:metal_barrel[facing=up]").set(u, 1, 0, "minecraft:chain[axis=x]");
            p.hang(1, 2, 0, of(k, "minecraft:iron_helmet", "create:goggles", "minecraft:leather_boots"), 0).set(0, 2, 0, "createdeco:decal_fire[face=wall,facing=south]|minecraft:stone_button[facing=south]");
        });
        add("hoist", "work", 3, 2, 5, "Lifts what two people can't; still holding something", (p, k) -> {
            p.fill(0, 0, 0, 0, 4, 0, "create:metal_girder[axis=y]|minecraft:iron_bars").fill(0, 4, 0, 2, 4, 0, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars").set(2, 3, 0, "minecraft:chain").set(2, 2, 0, "minecraft:grindstone[face=ceiling,facing=south]");
            p.set(2, 1, 0, of(k, "minecraft:chain", "create:large_cogwheel[axis=y]|minecraft:chain", "minecraft:iron_bars")).set(2, 0, 0, of(k, "create:industrial_iron_block|minecraft:iron_block", "minecraft:iron_trapdoor[half=bottom]", "create:andesite_casing|minecraft:barrel")).set(1, 0, 0, "minecraft:lever[face=floor,facing=south]").set(1, 0, 1, "minecraft:yellow_carpet").set(2, 0, 1, "minecraft:yellow_carpet");
        });

        // ------------------------------------------------------------ store
        add("pallet", "store", 3, 2, 3, "A delivery nobody has unpacked, strapped down", (p, k) -> {
            p.fill(0, 0, 0, 2, 0, 1, "allclear:hull_plate_dark_slab[type=bottom]");
            String a = of(k, "chipped:metal_barrel[facing=up]", "create:cardboard_block|minecraft:barrel", "farmersdelight:rice_bag|minecraft:hay_block"), c = of(k, "allclear:supply_case[facing=south]", "chipped:metal_barrel[facing=south]", "farmersdelight:potato_crate|minecraft:barrel");
            p.set(0, 1, 0, a).set(1, 1, 0, c).set(2, 1, 0, a).set(0, 1, 1, c).set(k == 1 ? 2 : 1, 1, 1, a).set(k == 2 ? 2 : 0, 2, 0, c).lay(1, 2, 0, "minecraft:paper", 1).set(k == 1 ? 1 : 2, 1, 1, "create:clipboard[face=floor,facing=south]|minecraft:candle");
        });
        add("barrels", "store", 3, 2, 2, "Oil, water and one marked “ask Tibor”", (p, k) -> {
            p.set(0, 0, 0, "chipped:metal_barrel[facing=up]").set(1, 0, 0, "chipped:metal_barrel[facing=south]").set(0, 1, 0, "chipped:metal_barrel[facing=" + of(k, "south", "up", "east") + "]").set(2, 0, 0, of(k, "mekanism:basic_fluid_tank|minecraft:cauldron", "chipped:metal_barrel[facing=up]", "minecraft:cauldron"));
            p.set(1, 1, 0, "supplementaries:faucet[facing=south]|minecraft:lever[face=floor]").set(of(k, "0", "2", "1").charAt(0) - '0', 0, 1, of(k, "minecraft:cauldron", "chipped:metal_barrel[facing=west]", "minecraft:cauldron"));
            if (k == 2) p.lay(1, 0, 1, "minecraft:bucket", 0);
        });
        add("cable-drum", "store", 2, 2, 3, "Cable on its drums, the ends taped down", (p, k) -> {
            String plate = "minecraft:heavy_weighted_pressure_plate";
            if (k == 0) {                                                // one big drum, on its end
                p.fill(0, 0, 0, 1, 0, 1, TOP).fill(0, 1, 0, 1, 1, 1, "minecraft:orange_wool").fill(0, 2, 0, 1, 2, 1, "createdeco:industrial_iron_trapdoor[facing=south,half=bottom,open=false]");
                p.set(1, 2, 0, "create:industrial_iron_block|minecraft:gray_concrete");
                return;
            }
            for (int u = 0; u < 2; u++) p.set(u, 0, 0, TOP).set(u, 1, 0, u == k - 1 ? of(k, "", "minecraft:black_wool", "create:industrial_iron_block|minecraft:gray_concrete") : of(k, "", "minecraft:orange_wool", "minecraft:gray_wool")).set(u, 2, 0, plate);
            if (k == 1) p.set(0, 0, 1, TOP).lay(0, 1, 1, "minecraft:shears", 2).set(1, 0, 1, "minecraft:orange_carpet");
            else p.set(0, 0, 1, "minecraft:gray_carpet").lay(1, 0, 1, "create:wrench", 3);
        });
        add("pipe-rack", "store", 4, 1, 3, "Lengths of pipe, longest at the bottom", (p, k) -> {
            for (int u : new int[]{0, 3}) p.fill(u, 0, 0, u, 2, 0, "minecraft:iron_bars");
            for (int v = 0; v < 3; v++) for (int u = 1; u < 3; u++) p.set(u, v, 0, (v + k) % 3 == 0 ? "create:glass_fluid_pipe[axis=x]|minecraft:lightning_rod[facing=east]" : (v + k) % 3 == 1 ? "create:shaft[axis=x]|minecraft:lightning_rod[facing=east]" : "minecraft:lightning_rod[facing=east]");
            p.hang(0, 1, 0, "create:fluid_pipe", 0).hang(3, 2, 0, of(k, "create:fluid_valve", "minecraft:copper_ingot", "create:copper_valve_handle"), 0);
        });
        add("shelf-unit", "store", 3, 1, 4, "The shelf everything ends up on", (p, k) -> {
            String[] on = {JAR, FLATBOOKS, "supplementaries:sack|minecraft:brown_wool", "farmersdelight:wooden_basket[facing=up]|minecraft:composter", "allclear:supply_case[facing=south]", "minecraft:decorated_pot", "supplementaries:lunch_basket[facing=south]|minecraft:flower_pot", BOOKS, "minecraft:lantern"};
            for (int v = 0; v < 4; v += 2) for (int u = 0; u < 3; u++) p.set(u, v, 0, on[(u * 2 + v + k * 3) % 9]).set(u, v + 1, 0, "allclear:hull_plate_dark_slab[type=top]");
            p.set(k, 2, 0, "chipped:metal_barrel[facing=south]");
        });
        add("crate-stack", "store", 2, 2, 3, "Three boxes and what was put down on them", (p, k) -> {
            String a = of(k, "chipped:metal_barrel[facing=south]", "create:cardboard_block|minecraft:barrel", "allclear:supply_case[facing=south]");
            p.set(0, 0, 0, "chipped:metal_barrel[facing=up]").set(1, 0, 0, a).set(0, 1, 0, a).set(of(k, "1", "0", "1").charAt(0) - '0', 0, 1, "chipped:metal_barrel[facing=east]");
            p.set(0, 2, 0, of(k, "minecraft:lantern", BOOKS, "allclear:crew_helmet[facing=south]")).lay(1, 1, 0, of(k, "minecraft:bread", "minecraft:paper", "minecraft:leather_boots"), 1);
        });
        add("fuel-store", "store", 3, 1, 3, "Fuel behind bars, with a count on the door", (p, k) -> {
            p.set(0, 0, 0, "minecraft:coal_block").set(1, 0, 0, of(k, "chipped:metal_barrel[facing=up]", "minecraft:coal_block", "mekanism:basic_fluid_tank|minecraft:cauldron")).set(2, 0, 0, of(k, "mekanism:basic_fluid_tank|minecraft:cauldron", "chipped:metal_barrel[facing=up]", "minecraft:dried_kelp_block")).fill(0, 1, 0, 2, 1, 0, "minecraft:iron_bars").set(1, 1, 0, "supplementaries:iron_gate[facing=south]|minecraft:iron_trapdoor[facing=south,open=true]");
            p.set(1, 2, 0, "createdeco:decal_fire[face=wall,facing=south]|minecraft:stone_button[facing=south]").hang(2, 2, 0, "minecraft:coal", 0);
        });

        // ------------------------------------------------------------ safety
        add("hose-reel", "safety", 2, 1, 3, "Tested every Monday; the date is on the tag", (p, k) -> {
            p.set(0, 2, 0, "minecraft:iron_trapdoor[facing=south,half=bottom]").set(0, 1, 0, "create:large_cogwheel[axis=z]|minecraft:grindstone[face=wall]");
            p.set(1, 0, 0, "minecraft:red_nether_brick_wall[up=true]").set(1, 1, 0, "create:red_valve_handle[facing=up]|minecraft:lever[face=floor]").set(1, 2, 0, "createdeco:decal_fire[face=wall,facing=south]|minecraft:stone_button[facing=south]");
            p.set(0, 0, 0, of(k, "minecraft:red_carpet", "minecraft:water_cauldron[level=3]", "minecraft:red_shulker_box")).hang(1, 1, 0, of(k, "minecraft:paper", "create:wrench", "minecraft:paper"), k);
            if (k == 2) p.hang(1, 0, 0, "minecraft:bucket", 0);
        });
        add("fire-point", "safety", 3, 1, 3, "Buckets, sand and an axe that was only ever used on the door", (p, k) -> {
            p.set(0, 0, 0, "minecraft:water_cauldron[level=3]").set(1, 0, 0, of(k, "minecraft:sand", "minecraft:red_shulker_box", "minecraft:sand")).set(2, 0, 0, of(k, "minecraft:cauldron", "minecraft:water_cauldron[level=3]", "minecraft:red_nether_brick_wall[up=true]"));
            p.hang(0, 1, 0, "minecraft:bucket", 0).hang(1, 1, 0, "minecraft:iron_axe", 1).set(1, 2, 0, "minecraft:bell[attachment=single_wall,facing=north]");
            if (k == 2) p.set(2, 1, 0, "create:red_valve_handle[facing=up]|minecraft:lever[face=floor]");      // a bottle with a handle on top
            else p.hang(2, 1, 0, of(k, "minecraft:iron_shovel", "minecraft:bucket", ""), 0);
            p.set(0, 2, 0, "createdeco:decal_fire[face=wall,facing=south]|minecraft:stone_button[facing=south]").hang(2, 2, 0, "minecraft:paper", k);
        });
        add("first-aid", "safety", 2, 1, 3, "Lupe's: kept full, hardly opened", (p, k) -> {
            p.set(0, 1, 0, "minecraft:white_shulker_box[facing=south]").set(0, 0, 0, STEEL).set(1, 0, 0, of(k, CABINET, "chipped:metal_barrel[facing=south]", STEEL)).set(1, 1, 0, of(k, "minecraft:potted_poppy", BOOKS, "minecraft:brewing_stand")).hang(1, 2, 0, "minecraft:paper", 0).set(0, 2, 0, "createdeco:decal_cross[face=wall,facing=south]|minecraft:stone_button[facing=south]");
        });
        add("safety-shower", "safety", 2, 2, 4, "Pull the chain and stand still; the basin beside it is for eyes", (p, k) -> {
            p.set(0, 3, 0, "create:copper_casing|minecraft:copper_block").set(0, 3, 1, "minecraft:hopper[facing=down]").fill(0, 1, 0, 0, 2, 0, "minecraft:lightning_rod").fill(0, 0, 0, 0, 0, 1, "minecraft:iron_trapdoor[half=bottom]").set(1, 2, 0, "supplementaries:sconce_lever[facing=south]|minecraft:lever[facing=south]");
            p.set(1, 0, 0, of(k, "minecraft:water_cauldron[level=2]", STEEL, "chipped:metal_barrel[facing=up]")).set(1, 1, 0, of(k, "supplementaries:faucet[facing=south]|minecraft:tripwire_hook[facing=south]", "minecraft:white_candle[candles=2]", "minecraft:light_gray_carpet")).set(1, 0, 1, of(k, "minecraft:yellow_carpet", "minecraft:light_gray_carpet", "minecraft:yellow_carpet"));
            if (k == 1) p.lay(1, 0, 0, "minecraft:leather_boots", 1);
            if (k > 0) p.hang(1, 1, 0, of(k, "", "minecraft:white_wool", "create:goggles"), 0);
            p.hang(1, 3, 0, "minecraft:paper", k);
        });
        add("hard-hats", "safety", 3, 1, 3, "One each, and a shelf for the visitor's", (p, k) -> {
            p.fill(0, 1, 0, 2, 1, 0, "allclear:hull_plate_dark_slab[type=top]");
            for (int u = 0; u < 3; u++) if (u != k) p.set(u, 2, 0, "allclear:crew_helmet[facing=south]");
            else p.lay(u, 2, 0, of(k, "create:goggles", "minecraft:leather_helmet", "minecraft:paper"), 1);
            p.set(0, 0, 0, of(k, "chipped:metal_barrel[facing=south]", "create:orange_seat|allclear:hull_plate_dark_slab", CABINET)).set(2, 0, 0, of(k, "create:orange_seat|allclear:hull_plate_dark_slab", CABINET, "chipped:metal_barrel[facing=south]")).hang(1, 0, 0, "minecraft:leather_boots", 0);
        });
        add("sweeping", "safety", 2, 1, 3, "A broom, a mop and a bucket: they left tidily", (p, k) -> {
            // Bristles down, handle up: a post with a stick on it.
            p.set(1, 0, 0, of(k, "minecraft:end_stone_brick_wall[up=true]", "minecraft:diorite_wall[up=true]", "minecraft:end_stone_brick_wall[up=true]")).set(1, 1, 0, "supplementaries:stick[axis_y=true]|minecraft:iron_bars").set(1, 2, 0, "minecraft:tripwire_hook[facing=south]");
            p.set(0, 0, 0, of(k, "minecraft:composter[level=2]", "minecraft:water_cauldron[level=1]", "chipped:metal_barrel[facing=up]")).set(0, 1, 0, SHELF).set(0, 2, 0, of(k, "minecraft:white_candle[candles=2]", "minecraft:light_gray_carpet", JAR));
            p.hang(0, 1, 0, of(k, "minecraft:iron_shovel", "minecraft:white_wool", "minecraft:brush"), 1);
        });
        add("bins", "safety", 3, 1, 2, "Metal, paper, and “everything else, sorry”", (p, k) -> {
            String[] b = {"minecraft:cauldron", "farmersdelight:wooden_basket[facing=up]|minecraft:barrel[facing=up]", "minecraft:composter[level=" + (2 + k * 2) + "]"}, name = {"METAL", "PAPER", "EVERYTHING/ELSE, SORRY"},
                    in = {of(k, "minecraft:iron_nugget", "create:cogwheel", "minecraft:copper_ingot"), of(k, "minecraft:paper", "minecraft:map", "minecraft:paper"), of(k, "minecraft:rotten_flesh", "minecraft:string", "minecraft:apple")};
            for (int u = 0; u < 3; u++) {
                int i = (u + k) % 3;
                p.set(u, 0, 0, b[i]).lay(u, 1, 0, in[i], u + k);
                Lights.note(p.to(u, 1, 0), name[i]);
            }
        });

        // ------------------------------------------------------------ coming and going
        add("coat-rail", "arrival", 4, 1, 3, "Coats on hooks, boots under them", (p, k) -> {
            int[][] c = {{0xE8E4DA, 0xB03A2E, 0x6E4B2A, 0x7D3C98}, {0xF1C40F, 0x85C1E9, 0xF5B7B1, 0xE8E4DA}, {0x6E4B2A, 0xE67E22, 0x566573, 0xB03A2E}};
            p.fill(0, 2, 0, 3, 2, 0, "createdeco:industrial_iron_trapdoor[facing=south,half=top,open=false]");
            for (int u = 0; u < 4; u++) if (u != 3 - k) p.coat(u, 2, 0, c[k][u]);
            p.set(3 - k, 1, 0, "minecraft:tripwire_hook[facing=south]").set(3 - k, 0, 0, of(k, "supplementaries:sack|minecraft:brown_wool", "chipped:metal_barrel[facing=up]", "create:orange_seat|allclear:hull_plate_dark_slab"));
        });
        add("boot-rack", "arrival", 3, 1, 2, "Boots in pairs, soles knocked clean", (p, k) -> {
            String[] b = {"minecraft:leather_boots", "minecraft:iron_boots", "minecraft:chainmail_boots"};
            p.fill(0, 0, 0, 2, 0, 0, TOP);
            for (int u = 0; u < 3; u++) {
                p.lay(u, 0, 0, b[(u + k + 1) % 3], 0);
                if (u != k) p.lay(u, 1, 0, b[(u + k) % 3], 0);
            }
            p.set(k, 1, 0, of(k, "supplementaries:sack|minecraft:brown_wool", "supplementaries:lunch_basket[facing=south]|minecraft:flower_pot", "farmersdelight:wooden_basket[facing=up]|minecraft:composter"));
            p.hang((k + 1) % 3, 1, 0, "minecraft:brush", 1).hang((k + 2) % 3, 1, 0, of(k, "minecraft:string", "minecraft:paper", "minecraft:leather"), 0);
        });
        add("lockers", "arrival", 4, 1, 3, "Four lockers; one never did shut", (p, k) -> {
            String[] low = {"minecraft:leather_boots", "minecraft:iron_boots", "minecraft:bucket", "minecraft:leather_boots", "minecraft:chainmail_boots", "minecraft:lead"},
                    high = {"minecraft:leather_chestplate", "minecraft:apple", "create:goggles", "minecraft:clock", "minecraft:leather_helmet", "minecraft:book"};
            int open = k == 1 ? 2 : 1;
            for (int u = 0; u < 4; u++) {
                p.set(u, 2, 0, "allclear:hull_plate_dark_slab[type=bottom]");
                if (u % 3 == 0) {
                    p.set(u, 0, 0, "chipped:metal_barrel[facing=south]").set(u, 1, 0, "chipped:metal_barrel[facing=south]");
                    continue;
                }
                // The middle two have real doors, with somebody's things on the wall behind.
                String door = "createdeco:industrial_iron_door[facing=north,hinge=left,open=" + (u == open) + ",half=";
                p.set(u, 0, 0, door + "lower]|minecraft:barrel[facing=south]").set(u, 1, 0, door + "upper]|minecraft:barrel[facing=south]");
                p.hang(u, 0, 0, low[(u + k * 2) % 6], 0).hang(u, 1, 0, high[(u + k * 2) % 6], 0);
            }
        });
        add("bench-seat", "arrival", 3, 1, 3, "Where boots were pulled on and arguments finished", (p, k) -> {
            int box = k == 1 ? 0 : 2;
            for (int u = 0; u < 3; u++) p.set(u, 0, 0, "create:" + of(k, "orange", "gray", "brown") + "_seat|allclear:hull_plate_dark_slab");
            p.set(box, 0, 0, of(k, "chipped:metal_barrel[facing=south]", CABINET, "chipped:metal_barrel[facing=south]")).set(box, 1, 0, of(k, BOOKS, "supplementaries:lunch_basket[facing=south]|minecraft:flower_pot", "minecraft:potted_fern"));
            p.coat(2 - box, 2, 0, new int[]{0xF1C40F, 0x6E4B2A, 0x85C1E9}[k]).hang(1, 2, 0, of(k, "minecraft:paper", "minecraft:clock", "minecraft:map"), 0).hang(1, 1, 0, of(k, "minecraft:leather_helmet", "minecraft:lead", "create:goggles"), 0).set(box, 2, 0, "minecraft:tripwire_hook[facing=south]");
        });
        add("notices", "arrival", 3, 1, 3, "Rota, bets and a lost glove", (p, k) -> {
            p.set(0, 1, 0, "supplementaries:notice_board[facing=south]|minecraft:oak_planks").set(1, 1, 0, "supplementaries:notice_board[facing=south]|minecraft:oak_planks").put(k % 2, 1, 0, "minecraft:paper").hang(2, 1, 0, of(k, "minecraft:leather", "minecraft:paper", "minecraft:map"), 1).set(2, 2, 0, "create:clipboard[face=wall,facing=south]|minecraft:tripwire_hook[facing=south]");
            p.set(0, 0, 0, TOP).set(1, 0, 0, TOP).set(2, 0, 0, of(k, CABINET, "minecraft:composter", "chipped:metal_barrel[facing=south]")).lay(0, 0, 0, of(k, "minecraft:leather_boots", "minecraft:paper", "minecraft:lead"), 1).lay(1, 0, 0, of(k, "minecraft:paper", "minecraft:bucket", "minecraft:book"), 3);
            p.hang((k + 1) % 2, 2, 0, of(k, "minecraft:map", "minecraft:clock", "minecraft:feather"), 0);
            if (k == 1) p.lay(2, 1, 0, "minecraft:paper", 1);
            else p.set(2, 1, 0, of(k, "minecraft:potted_fern", "", BOOKS));
            Lights.lamp(p.to(k % 2, 2, 0), Lamp.STRIP, 0);
        });
        add("blackboard", "arrival", 3, 1, 3, "A sum, a score and a drawing of a bird", (p, k) -> {
            String[][] on = {{"sum", "score", "bird"}, {"tunnel", "mug", ""}, {"cat", "load", "score"}};
            for (int u = 0; u < 3; u++) if (!on[k][u].isEmpty()) chalk(p, u, 1, 0, on[k][u]);
            if (k == 1) p.set(2, 1, 0, "create:clipboard[face=wall,facing=south]|minecraft:tripwire_hook[facing=south]");
            p.fill(0, 0, 0, 2, 0, 0, SHELF).set(k, 0, 0, "chipped:metal_barrel[facing=south]").lay((k + 1) % 3, 1, 0, "minecraft:bone_meal", 1).lay((k + 2) % 3, 1, 0, of(k, "minecraft:white_wool", "minecraft:brush", "minecraft:orange_dye"), 2);
            p.lay((k + 1) % 3, 0, 0, of(k, "minecraft:paper", "minecraft:book", "minecraft:leather_boots"), 3);
            Lights.lamp(p.to(1, 2, 0), Lamp.STRIP, 0);
        });
        add("clock", "arrival", 2, 1, 3, "Set right every noon by Gudrun", (p, k) -> {
            p.set(0, 2, 0, of(k, "create:cuckoo_clock[facing=south]|minecraft:stripped_oak_log", "supplementaries:clock_block[facing=south]|minecraft:stripped_oak_log", "create:cuckoo_clock[facing=south]|minecraft:stripped_oak_log")).set(0, 0, 0, CABINET).set(1, 0, 0, of(k, "minecraft:potted_fern", "create:brown_seat|allclear:hull_plate_dark_slab", CABINET)).set(0, 1, 0, of(k, BOOKS, "minecraft:potted_azalea_bush|minecraft:flower_pot", "minecraft:candle")).hang(1, 1, 0, "minecraft:paper", 1);
        });

        // ------------------------------------------------------------ kitchen
        add("counter", "kitchen", 4, 1, 3, "Tibor's: he cooked by popular demand", (p, k) -> {
            p.set(0, 0, 0, CABINET).set(1, 0, 0, "minecraft:smooth_quartz").set(2, 0, 0, CABINET).set(3, 0, 0, of(k, "chipped:metal_barrel[facing=south]", "minecraft:smooth_quartz", "minecraft:smoker[facing=south]"));
            p.set(1, 1, 0, "farmersdelight:cutting_board[facing=south]|minecraft:oak_pressure_plate").put(1, 1, 0, of(k, "minecraft:bread", "minecraft:carrot", "farmersdelight:onion")).set(0, 1, 0, of(k, JAR, "supplementaries:sack|minecraft:flower_pot", "minecraft:decorated_pot")).set(3, 1, 0, of(k, "minecraft:cake[bites=2]", BOOKS, "minecraft:candle"));
            p.lay(2, 1, 0, of(k, "farmersdelight:iron_knife", "minecraft:bowl", "farmersdelight:tomato"), 1).fill(0, 2, 0, 3, 2, 0, "createdeco:industrial_iron_trapdoor[facing=south,half=bottom,open=false]").hang(3, 2, 0, "farmersdelight:skillet", 0).set(3, 2, 0, "minecraft:tripwire_hook[facing=south]");
        });
        add("stove", "kitchen", 3, 1, 4, "The stove, its pot and the hood over it", (p, k) -> {
            p.set(1, 0, 0, "farmersdelight:stove[facing=south,lit=" + (k != 1) + "]|minecraft:smoker[facing=south]").set(1, 1, 0, of(k, "farmersdelight:cooking_pot[facing=south]|minecraft:cauldron", "farmersdelight:skillet[facing=south]|minecraft:cauldron", "farmersdelight:cooking_pot[facing=south,support=handle]|minecraft:cauldron")).set(1, 3, 0, "minecraft:cut_copper").set(0, 3, 0, "minecraft:cut_copper_stairs[facing=east]").set(2, 3, 0, "minecraft:cut_copper_stairs[facing=west]");
            p.set(0, 0, 0, CABINET).set(2, 0, 0, of(k, "chipped:metal_barrel[facing=south]", CABINET, "minecraft:smooth_quartz")).set(0, 1, 0, of(k, JAR, "minecraft:decorated_pot", BOOKS)).lay(2, 1, 0, of(k, "minecraft:bowl", "farmersdelight:beef_stew", "farmersdelight:vegetable_soup"), k);
        });
        add("sink", "kitchen", 2, 1, 3, "Two plates still in the rack", (p, k) -> {
            p.set(0, 0, 0, "minecraft:water_cauldron[level=" + (1 + k) + "]").set(0, 1, 0, "supplementaries:faucet[facing=south]|minecraft:tripwire_hook[facing=south]").set(1, 0, 0, of(k, CABINET, "minecraft:smooth_quartz", "chipped:metal_barrel[facing=south]"));
            p.hang(0, 2, 0, of(k, "farmersdelight:skillet", "minecraft:white_wool", "farmersdelight:iron_knife"), 0).hang(1, 2, 0, of(k, "minecraft:white_wool", "farmersdelight:skillet", "minecraft:bowl"), 0);
            if (k == 1) p.set(1, 1, 0, "minecraft:potted_dandelion");
            else p.lay(1, 1, 0, of(k, "minecraft:bowl", "", "farmersdelight:cooking_pot"), 0).hang(1, 1, 0, "minecraft:bowl", 1);
        });
        add("pantry", "kitchen", 3, 1, 4, "What was left, in rows, labels to the front", (p, k) -> {
            String[] c = {"farmersdelight:potato_crate|minecraft:barrel", "farmersdelight:carrot_crate|minecraft:barrel", "farmersdelight:rice_bag|minecraft:hay_block", "farmersdelight:onion_crate|minecraft:barrel", JAR, "supplementaries:sack|minecraft:brown_wool", "minecraft:decorated_pot", "farmersdelight:wooden_basket[facing=up]|minecraft:composter"};
            for (int u = 0; u < 3; u++) p.set(u, 0, 0, c[(u + k) % 4]).set(u, 1, 0, "allclear:hull_plate_dark_slab[type=top]").set(u, 2, 0, c[4 + (u + k) % 4]).set(u, 3, 0, "allclear:hull_plate_dark_slab[type=top]");
            p.set(k, 0, 0, "chipped:metal_barrel[facing=south]").put(k, 0, 0, "minecraft:bread*3", "minecraft:potato*5", "minecraft:dried_kelp*4");
        });
        add("cold-box", "kitchen", 2, 1, 3, "The cold store, with a child's drawing on it", (p, k) -> {
            p.set(0, 0, 0, "minecraft:smooth_quartz").set(0, 1, 0, "minecraft:white_shulker_box[facing=south]").set(0, 0, 0, "mekanism:personal_chest[facing=south]|minecraft:chest[facing=south]").set(0, 1, 0, "minecraft:quartz_block").set(0, 2, 0, "minecraft:quartz_slab[type=bottom]").set(1, 0, 0, of(k, "minecraft:snow_block", CABINET, "chipped:metal_barrel[facing=up]")).hang(1, 1, 0, of(k, "minecraft:paper", "minecraft:map", "minecraft:paper"), 1);
            if (k != 1) p.set(1, 1, 0, of(k, "farmersdelight:wooden_basket[facing=up]|minecraft:flower_pot", "", "minecraft:decorated_pot"));
        });
        add("tea", "kitchen", 2, 1, 2, "A kettle, mugs, and the good biscuits behind the tin", (p, k) -> {
            p.set(0, 0, 0, CABINET).set(1, 0, 0, of(k, "chipped:metal_barrel[facing=south]", TOP, CABINET)).set(0, 1, 0, of(k, "minecraft:brewing_stand", "farmersdelight:cooking_pot[facing=south]|minecraft:cauldron", "minecraft:brewing_stand"));
            if (k == 2) p.set(1, 1, 0, JAR).put(1, 1, 0, "minecraft:cookie*7");
            else mug(p, 1, 1, 0, 1 + k * 4);
        });
        add("table", "kitchen", 3, 3, 2, "A small table; the meal was cleared, the cards were not", (p, k) -> {
            p.set(1, 0, 0, TOP).set(1, 0, 1, TOP).lay(1, 1, 1, of(k, "minecraft:paper", "farmersdelight:apple_pie", "minecraft:bread"), k + 1);
            p.set(1, 1, 0, of(k, "supplementaries:candle_holder[candles=1,face=floor,lit=true]|minecraft:candle[lit=true]", "minecraft:potted_oxeye_daisy", JAR)).hang(1, 1, 0, of(k, "minecraft:map", "minecraft:clock", "minecraft:paper"), 0);
            chair(p, 0, 1, "east", of(k, "orange", "brown", "white"));
            chair(p, 2, 1, "west", of(k, "orange", "brown", "gray"));
            if (k == 1) chair(p, 1, 2, "north", "brown");
            p.set(k == 1 ? 0 : 2, 0, 0, of(k, "supplementaries:sack|minecraft:composter", CABINET, "chipped:metal_barrel[facing=south]"));
            if (k == 0) p.lay(0, 0, 0, "minecraft:paper", 3);            // the card that fell
            else mug(p, k == 1 ? 0 : 2, 1, 0, 3);
        });
        add("long-table", "kitchen", 5, 3, 2, "Where everybody ate; one chair pushed back", (p, k) -> {
            for (int u = 0; u < 5; u++) p.set(u, 0, 1, u % 2 == 0 ? "allclear:hull_plate_dark" : TOP);
            String[] c = {"white", "red", "brown", "purple", "yellow"};
            for (int u = 0; u < 5; u += 2) {
                chair(p, u, 0, "south", c[(u + k) % 5]);
                if (u != 2 * k) chair(p, u, 2, "north", c[(u + k + 1) % 5]);
            }
            p.lay(2 * k, 0, 2, of(k, "minecraft:leather_boots", "minecraft:white_wool", "minecraft:feather"), 1);
            p.lay(0, 1, 1, of(k, "minecraft:bowl", "farmersdelight:hot_cocoa", "minecraft:paper"), 1).set(1, 1, 1, of(k, "farmersdelight:roast_chicken_block[facing=south,servings=2]|minecraft:cake", BOOKS, "farmersdelight:apple_pie[facing=south,bites=2]|minecraft:cake[bites=4]"));
            p.set(2, 1, 1, of(k, "supplementaries:candle_holder[candles=3,face=floor,lit=true]|minecraft:candle[lit=true]", "minecraft:potted_cornflower", "supplementaries:candle_holder[candles=2,face=floor,lit=true]|minecraft:candle[lit=true]"));
            p.lay(3, 1, 1, of(k, "minecraft:bread", "minecraft:bowl", "farmersdelight:hot_cocoa"), 3);
            if (k == 1) p.set(4, 1, 1, "supplementaries:goblet|minecraft:candle");
            else p.lay(4, 1, 1, of(k, "minecraft:bowl", "", "minecraft:string"), 2);
        });

        // ------------------------------------------------------------ rest
        add("bunk", "rest", 3, 2, 4, "One over the other: the upper one was always Jun's", (p, k) -> {
            String c = of(k, "orange", "light_gray", "brown"), e = of(k, "white", "orange", "red");
            p.fill(0, 0, 0, 0, 3, 0, "create:industrial_iron_block|minecraft:gray_concrete").set(0, 0, 0, "create:industrial_iron_block|minecraft:gray_concrete");
            p.set(1, 0, 0, "minecraft:" + c + "_bed[facing=west,part=head]").set(2, 0, 0, "minecraft:" + c + "_bed[facing=west,part=foot]").fill(1, 2, 0, 2, 2, 0, "allclear:hull_plate_dark_slab[type=bottom]").set(1, 2, 0, TOP).set(2, 2, 0, TOP);
            p.set(1, 3, 0, "minecraft:" + e + "_bed[facing=west,part=head]").set(2, 3, 0, "minecraft:" + e + "_bed[facing=west,part=foot]").fill(0, 0, 1, 0, 2, 1, "minecraft:ladder[facing=south]").hang(2, 1, 0, of(k, "minecraft:paper", "minecraft:feather", "minecraft:clock"), 1).set(1, 1, 0, of(k, "minecraft:wall_torch[facing=south]", "simplylight:lightbulb[facing=south]|minecraft:wall_torch[facing=south]", "minecraft:wall_torch[facing=south]")).set(2, 0, 1, of(k, "minecraft:orange_carpet", "chipped:metal_barrel[facing=up]", "minecraft:brown_carpet"));
        });
        add("bed", "rest", 3, 3, 2, "A made bed, slippers and a box under the window", (p, k) -> {
            String c = of(k, "white", "red", "light_blue");
            p.set(1, 0, 0, "minecraft:" + c + "_bed[facing=north,part=head]").set(1, 0, 1, "minecraft:" + c + "_bed[facing=north,part=foot]").set(0, 0, 0, CABINET).set(2, 0, 0, of(k, "minecraft:chiseled_bookshelf[facing=south]", "chipped:metal_barrel[facing=south]", BOOKS)).set(1, 0, 2, "chipped:metal_barrel[facing=south]").set(0, 0, 1, "minecraft:" + c + "_carpet").set(2, 0, 1, "minecraft:" + c + "_carpet");
            lamp(p, 0, 1, 0);
            p.lay(2, 0, 2, "minecraft:leather_boots", 7);
            if (k != 2) p.set(2, 1, 0, of(k, "minecraft:potted_oxeye_daisy", "supplementaries:globe[facing=south]|minecraft:flower_pot"  , ""));
        });
        add("hammock", "rest", 4, 1, 2, "For ten minutes, officially", (p, k) -> {
            String h = "comforts:hammock_" + of(k, "orange", "white", "brown") + "[facing=west,part=";
            p.fill(0, 0, 0, 0, 1, 0, LEG).fill(3, 0, 0, 3, 1, 0, LEG).set(1, 1, 0, h + "head]|minecraft:chain[axis=x]").set(2, 1, 0, h + "foot]|minecraft:chain[axis=x]");
            p.set(1, 0, 0, of(k, BOOKS, "minecraft:lantern", "supplementaries:lunch_basket[facing=south]|minecraft:barrel[facing=up]")).lay(2, 0, 0, of(k, "minecraft:leather_boots", "minecraft:book", "minecraft:apple"), 3);
            p.hang(1, 1, 0, of(k, "minecraft:clock", "minecraft:paper", "minecraft:map"), 0).hang(2, 1, 0, of(k, "minecraft:paper", "minecraft:music_disc_cat", "minecraft:leather_helmet"), 1).hang(k == 1 ? 0 : 3, 0, 0, of(k, "minecraft:string", "minecraft:leather_boots", "minecraft:lead"), 0);
        });
        add("sofa", "rest", 4, 2, 2, "A sofa with a dip in the middle, and the blanket nobody admits to knitting", (p, k) -> {
            String c = of(k, "orange", "brown", "gray");
            for (int u = 0; u < 3; u++) p.set(u, 0, 0, "bits_n_bobs:" + c + "_chair[facing=south,left_arm=" + (u == 2) + ",right_arm=" + (u == 0) + "]|minecraft:spruce_stairs[facing=north]");
            p.set(3, 0, 0, CABINET).fill(0, 0, 1, 2, 0, 1, "minecraft:" + of(k, "white", "orange", "light_gray") + "_carpet");
            lamp(p, 3, 1, 0);
            p.set(k, 0, 1, of(k, "create:brown_seat|allclear:hull_plate_dark_slab", TOP, "supplementaries:sack|minecraft:composter"));      // a footstool, a low table, the wool
            if (k == 1) mug(p, 1, 1, 1, 2);
            p.hang(0, 1, 0, of(k, "minecraft:paper", "minecraft:map", "minecraft:feather"), 1).hang(1, 1, 0, of(k, "minecraft:map", "minecraft:paper", "minecraft:clock"), 0).hang(2, 1, 0, of(k, "minecraft:orange_carpet", "minecraft:spyglass", "minecraft:yellow_carpet"), 0);
            p.lay(3, 0, 1, of(k, "minecraft:string", "minecraft:book", "minecraft:yellow_wool"), 2);
        });
        add("reading-corner", "rest", 3, 2, 3, "A chair by a lamp, and a book left open", (p, k) -> {
            chair(p, 1, 0, "south", of(k, "brown", "red", "orange"));
            p.fill(0, 0, 0, 0, 1, 0, "minecraft:bookshelf").set(0, 1, 0, "minecraft:chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_3_occupied=true,slot_4_occupied=true]").set(0, 2, 0, of(k, "minecraft:potted_fern", BOOKS, "supplementaries:globe_sepia[facing=south]|minecraft:flower_pot")).set(2, 0, 0, TOP).lay(2, 1, 0, of(k, "minecraft:book", "minecraft:writable_book", "minecraft:knowledge_book"), 1).set(1, 0, 1, "minecraft:" + of(k, "orange", "brown", "white") + "_carpet");
            Lights.lamp(p.to(2, 2, 0), Lamp.SCONCE, 0);
        });
        add("bookcase", "rest", 3, 1, 4, "Manuals below, novels above, one of each overdue", (p, k) -> {
            for (int u = 0; u < 3; u++) for (int v = 0; v < 3; v++) p.set(u, v, 0, (u + v + k) % 4 == 0 ? "minecraft:chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_2_occupied=true,slot_3_occupied=true]" : (u * 2 + v + k) % 5 == 0 ? FLATBOOKS : "minecraft:bookshelf");
            p.set(k, 3, 0, of(k, "supplementaries:globe[facing=south]|minecraft:flower_pot", BOOKS, "minecraft:potted_azalea_bush")).set((k + 1) % 3, 3, 0, "allclear:hull_plate_dark_slab[type=bottom]");
        });
        add("game-table", "rest", 3, 3, 2, "A game stopped in the middle", (p, k) -> {
            p.set(1, 0, 1, of(k, "supplementaries:checker_block|minecraft:chiseled_quartz_block", TOP, "supplementaries:checker_block|minecraft:chiseled_quartz_block"));
            chair(p, 0, 1, "east", "white");
            chair(p, 2, 1, "west", "light_blue");
            if (k == 1) p.set(1, 0, 0, TOP).lay(1, 1, 1, "minecraft:map", 0).lay(1, 1, 0, "minecraft:map", 2).lay(1, 0, 2, "minecraft:paper", 1);      // a jigsaw; the hunt for a piece had reached the floor
            else p.set(1, 1, 1, of(k, "minecraft:white_candle[candles=3]", "", "minecraft:black_candle[candles=4]")).set(1, 0, 0, of(k, "create:clipboard[face=floor,facing=south]|minecraft:candle", "", BOOKS));
            p.set(0, 0, 0, of(k, TOP, CABINET, TOP)).set(2, 0, 0, of(k, TOP, "chipped:metal_barrel[facing=south]", TOP));
            mug(p, 0, 1, 0, 5);
            if (k == 2) lamp(p, 2, 1, 0);
            else mug(p, 2, 1, 0, 1);
            p.hang(1, 1, 0, of(k, "minecraft:paper", "minecraft:filled_map", "minecraft:clock"), 1);
        });
        add("radio", "rest", 2, 1, 3, "Static, mostly; music when the weather was right", (p, k) -> {
            p.set(0, 0, 0, CABINET).set(0, 1, 0, of(k, "allclear:short_range_radio[facing=south]", "minecraft:jukebox", "allclear:short_range_radio[facing=south]")).hang(0, 2, 0, of(k, "minecraft:paper", "minecraft:clock", "minecraft:music_disc_mall"), 1).set(1, 0, 0, of(k, "create:orange_seat|allclear:hull_plate_dark_slab", "chipped:metal_barrel[facing=south]", CABINET)).hang(1, 2, 0, of(k, "minecraft:music_disc_cat", "minecraft:music_disc_wait", "minecraft:paper"), 0);
            if (k != 0) p.lay(1, 1, 0, of(k, "", "minecraft:music_disc_far", "minecraft:writable_book"), 2);
        });
        add("plants", "rest", 3, 1, 3, "Lupe watered these; they have done well without her", (p, k) -> {
            p.set(0, 0, 0, "supplementaries:planter|minecraft:rooted_dirt").set(0, 1, 0, of(k, "minecraft:azalea", "minecraft:flowering_azalea", "minecraft:fern")).hang(0, 2, 0, of(k, "minecraft:paper", "minecraft:wheat_seeds", "minecraft:paper"), 1);
            p.set(1, 0, 0, of(k, "minecraft:composter[level=5]", "minecraft:water_cauldron[level=2]", "chipped:metal_barrel[facing=south]")).set(2, 0, 0, of(k, "minecraft:water_cauldron[level=1]", "supplementaries:sack|minecraft:composter", "minecraft:composter[level=7]"));
            p.fill(1, 1, 0, 2, 1, 0, SHELF).set(1, 2, 0, of(k, "minecraft:potted_poppy", "minecraft:potted_fern", "minecraft:potted_bamboo")).set(2, 2, 0, of(k, "minecraft:potted_cornflower", "minecraft:potted_oxeye_daisy", "minecraft:potted_flowering_azalea_bush"));
            p.hang(1, 1, 0, of(k, "minecraft:shears", "minecraft:bucket", "minecraft:iron_hoe"), 1).hang(2, 1, 0, of(k, "minecraft:wheat_seeds", "minecraft:shears", "minecraft:beetroot_seeds"), 0);
        });
        add("child-corner", "rest", 3, 2, 2, "Cadi's, nine, unpaid: a board at her height and a chest of toys", (p, k) -> {
            chalk(p, 0, 0, 0, of(k, "whale", "home", "frog"));
            p.set(0, 0, 1, "create:yellow_seat|minecraft:yellow_carpet").hang(0, 1, 0, "minecraft:paper", 1);
            p.set(1, 0, 0, "minecraft:chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_4_occupied=" + (k != 1) + "]").set(1, 1, 0, of(k, "supplementaries:present_orange|minecraft:orange_wool", "supplementaries:globe[facing=south]|minecraft:flower_pot", JAR));
            p.set(2, 0, 0, of(k, "chipped:metal_barrel[facing=south]", "chipped:metal_barrel[facing=up]", "farmersdelight:wooden_basket[facing=up]|minecraft:barrel[facing=up]")).lay(2, 1, 0, of(k, "minecraft:oak_boat", "minecraft:slime_ball", "minecraft:snowball"), 1).hang(2, 1, 0, of(k, "minecraft:paper", "minecraft:map", "minecraft:feather"), 7);
            p.set(1, 0, 1, "minecraft:light_blue_carpet").lay(2, 0, 1, of(k, "minecraft:orange_dye", "minecraft:minecart", "minecraft:paper"), 3);
        });
        add("cat-bed", "rest", 2, 1, 2, "Nobody has ever explained this", (p, k) -> {
            if (k == 0) {                                                // a cushion, a dish and the official position
                p.set(0, 0, 0, "create:orange_seat|minecraft:orange_carpet").lay(1, 0, 0, "minecraft:bowl", 0).hang(1, 1, 0, "minecraft:string", 2);
                Lights.note(p.to(0, 1, 0), "THERE IS/NO CAT/T.");
            } else if (k == 1) p.set(0, 0, 0, "farmersdelight:wooden_basket[facing=up]|minecraft:white_carpet").set(0, 1, 0, "minecraft:brown_carpet").set(1, 0, 0, "create:industrial_iron_block|minecraft:gray_concrete").set(1, 1, 0, "minecraft:white_carpet").hang(1, 1, 0, "minecraft:feather", 2);
            else p.set(0, 0, 0, "create:cardboard_block[axis=x]|minecraft:barrel").set(0, 1, 0, "minecraft:white_carpet").lay(1, 0, 0, "minecraft:cod", 1).hang(1, 1, 0, "minecraft:yellow_wool", 0).hang(0, 1, 0, "minecraft:paper", 1);
        });

        // ------------------------------------------------------------ washing
        add("washstand", "washing", 2, 1, 3, "A basin, a mirror and a scratched tally of shaves", (p, k) -> {
            p.set(0, 0, 0, "minecraft:water_cauldron[level=" + (3 - k) + "]").set(0, 1, 0, "supplementaries:faucet[facing=south]|minecraft:tripwire_hook[facing=south]").set(0, 2, 0, "minecraft:glass_pane").set(1, 0, 0, CABINET).set(1, 1, 0, of(k, "minecraft:white_candle[candles=2]", JAR, "minecraft:potted_lily_of_the_valley")).hang(1, 2, 0, of(k, "minecraft:white_wool", "minecraft:light_blue_wool", "minecraft:orange_wool"), 0);
        });
        add("shower", "washing", 2, 2, 3, "Ninety seconds each, by agreement", (p, k) -> {
            p.fill(0, 0, 0, 0, 0, 1, "minecraft:iron_trapdoor[half=bottom]").set(0, 2, 0, "supplementaries:faucet[facing=south]|minecraft:tripwire_hook[facing=south]").set(0, 1, 0, "create:copper_valve_handle[facing=south]|minecraft:lever[facing=south]");
            p.fill(1, 0, 0, 1, 2, 0, of(k, "minecraft:white_stained_glass_pane", "minecraft:light_gray_stained_glass_pane", "minecraft:orange_stained_glass_pane"));
            p.set(1, 0, 1, of(k, "create:white_seat|minecraft:white_carpet", "chipped:metal_barrel[facing=up]", "farmersdelight:wooden_basket[facing=up]|minecraft:composter"));
            if (k > 0) p.set(1, 1, 1, of(k, "", "minecraft:white_candle[candles=2]", "minecraft:light_blue_carpet"));        // soap; towels
        });
        add("laundry", "washing", 4, 1, 3, "A line, a tub, and Jun's coat that used to be white", (p, k) -> {
            p.set(0, 0, 0, "minecraft:water_cauldron[level=3]").set(0, 1, 0, "minecraft:iron_trapdoor[facing=south,open=true]").fill(0, 2, 0, 3, 2, 0, "minecraft:chain[axis=x]");      // the washboard stands in the tub
            p.set(1, 0, 0, of(k, "farmersdelight:wooden_basket[facing=up]|minecraft:composter", "chipped:metal_barrel[facing=up]", "farmersdelight:wooden_basket[facing=up]|minecraft:composter")).set(1, 1, 0, of(k, "minecraft:red_carpet", "minecraft:white_carpet", "minecraft:orange_carpet"));
            p.worn(2, 1, 0, -0.2, new int[]{0xF5B7B1, 0xB03A2E, 0xE8E4DA}[k], "minecraft:leather_chestplate").worn(3, 1, 0, -0.6, k == 1 ? 0x6E4B2A : 0x566573, "minecraft:leather_leggings");
            p.set(2, 0, 0, of(k, "minecraft:pink_carpet", "minecraft:cauldron", "minecraft:white_carpet")).set(3, 0, 0, of(k, JAR, "supplementaries:sack|minecraft:brown_wool", "minecraft:water_cauldron[level=1]"));
            p.hang(1, 1, 0, of(k, "minecraft:paper", "minecraft:leather_boots", "minecraft:string"), 0);
        });

        // ------------------------------------------------------------ science
        add("core-samples", "science", 4, 1, 3, "Ioan's: a mountain, in order, from the top down", (p, k) -> {
            String[] rock = {"minecraft:dirt", "minecraft:stone", "minecraft:andesite", "minecraft:tuff", "minecraft:deepslate", "minecraft:smooth_basalt", "minecraft:calcite", "allclear:cradlite_ore"};
            for (int u = 0; u < 4; u++) for (int v = 0; v < 2; v++) p.set(u, v, 0, rock[(u + v * 4 + k) % 8]);
            p.set(k, 1, 0, "minecraft:glass").lay(k, 1, 0, of(k, "minecraft:raw_iron", "allclear:raw_cradlite|minecraft:amethyst_shard", "minecraft:amethyst_shard"), 0).fill(0, 2, 0, 3, 2, 0, "allclear:hull_plate_dark_slab[type=bottom]").set(3 - k, 2, 0, BOOKS);
        });
        add("rock-shelf", "science", 3, 1, 3, "Pebbles out of Ioan's pockets, each with a label", (p, k) -> {
            String[] r = {"minecraft:raw_copper", "minecraft:quartz", "minecraft:flint", "minecraft:raw_gold", "minecraft:amethyst_shard", "minecraft:prismarine_crystals", "minecraft:clay_ball", "minecraft:coal", "minecraft:raw_iron"};
            for (int u = 0; u < 3; u++) for (int v = 1; v < 3; v++) p.set(u, v, 0, "supplementaries:item_shelf[facing=south]|minecraft:tripwire_hook[facing=south]").put(u, v, 0, r[(u + v * 3 + k * 2) % 9]);
            p.set(0, 0, 0, CABINET).set(1, 0, 0, of(k, "minecraft:amethyst_cluster[facing=up]", "minecraft:calcite", "minecraft:raw_copper_block")).set(2, 0, 0, CABINET);
        });
        add("microscope", "science", 3, 2, 2, "One slide still under the glass", (p, k) -> {
            p.fill(0, 0, 0, 2, 0, 0, "minecraft:smooth_quartz_slab[type=top]").set(0, 0, 0, CABINET).hang(1, 1, 0, "minecraft:spyglass", 7).lay(1, 1, 0, of(k, "minecraft:glass_pane", "minecraft:amethyst_shard", "minecraft:glass_pane"), 0).lay(1, 0, 0, of(k, "minecraft:leather_boots", "minecraft:paper", "minecraft:string"), 1);
            p.set(0, 1, 0, of(k, JAR, BOOKS, "minecraft:brewing_stand")).lay(2, 1, 0, of(k, "minecraft:flint", "", "minecraft:writable_book"), 1).lay(2, 0, 0, of(k, "minecraft:book", "minecraft:glass_bottle", "minecraft:paper"), 2);
            p.hang(0, 1, 0, "minecraft:paper", k).hang(2, 1, 0, of(k, "minecraft:paper", "minecraft:map", "minecraft:paper"), 0).lay(0, 0, 1, of(k, "minecraft:paper", "minecraft:feather", "minecraft:paper"), 3);
            if (k == 1) lamp(p, 2, 1, 0);
            chair(p, 1, 1, "north", of(k, "white", "gray", "orange"));
        });
        add("scales", "science", 2, 1, 3, "Weighed in, weighed out, both numbers written down", (p, k) -> {
            p.set(0, 0, 0, CASE).set(0, 1, 0, of(k, "minecraft:heavy_weighted_pressure_plate", "supplementaries:sack|minecraft:decorated_pot", "minecraft:raw_iron_block")).hang(0, 2, 0, "minecraft:compass", 0);
            p.set(1, 0, 0, of(k, CABINET, "chipped:metal_barrel[facing=south]", CASE)).set(1, 1, 0, of(k, "createdeco:iron_coinstack[layers=3]|minecraft:candle", "createdeco:brass_coinstack[layers=2]|minecraft:candle", "createdeco:iron_coinstack[layers=4]|minecraft:candle"));      // the weights
            p.set(1, 2, 0, "create:clipboard[face=wall,facing=south]|minecraft:tripwire_hook[facing=south]").hang(1, 1, 0, of(k, "minecraft:feather", "minecraft:paper", "minecraft:iron_shovel"), 1);
        });
        add("survey-gear", "science", 3, 1, 3, "Stakes, rope and a thing on three legs", (p, k) -> {
            p.set(0, 0, 0, LEG).set(0, 1, 0, of(k, "allclear:survey_beacon[lit=true]", "simulated:optical_sensor[facing=south,target=wall]|minecraft:lightning_rod", "supplementaries:globe[facing=south]|minecraft:lightning_rod")).hang(0, 2, 0, of(k, "minecraft:paper", "minecraft:spyglass", "minecraft:paper"), 1);
            p.set(1, 0, 0, of(k, "chipped:metal_barrel[facing=up]", "minecraft:composter", "chipped:metal_barrel[facing=south]")).set(1, 1, 0, of(k, "minecraft:lantern", "supplementaries:stick[axis_y=true]|minecraft:iron_bars", "supplementaries:sack|minecraft:flower_pot"));      // k 1: stakes in a tub
            p.set(2, 0, 0, of(k, "supplementaries:sack|minecraft:composter", CABINET, TOP)).hang(2, 1, 0, "minecraft:compass", 0).hang(1, 2, 0, "minecraft:map", 0).hang(2, 2, 0, of(k, "minecraft:lead", "minecraft:lead", "minecraft:iron_shovel"), 0);
            if (k > 0) p.lay(2, 1, 0, of(k, "", "minecraft:writable_book", "minecraft:string"), 1);
            if (k == 2) p.lay(2, 0, 0, "minecraft:leather_boots", 1);
        });
        add("jars", "science", 3, 1, 3, "Samples in jars, two in somebody else's handwriting", (p, k) -> {
            String[] in = {"minecraft:glowstone_dust*5", "minecraft:redstone*8", "minecraft:sugar*9", "minecraft:gunpowder*4", "minecraft:lapis_lazuli*6", "minecraft:slime_ball*3"};
            p.fill(0, 0, 0, 2, 0, 0, CABINET).set(k, 0, 0, TOP).fill(0, 2, 0, 2, 2, 0, "allclear:hull_plate_dark_slab[type=top]");
            for (int u = 0; u < 3; u++) p.set(u, 1, 0, JAR).put(u, 1, 0, in[(u + k * 2) % 6]);
        });

        // ------------------------------------------------------------ machines and control
        add("console", "control", 3, 2, 3, "Pranab's kind: every lamp has a number, and so has every thought", (p, k) -> {
            p.set(0, 0, 0, "allclear:flight_console[facing=south]").set(1, 0, 0, "allclear:hull_plate_dark").set(2, 0, 0, "allclear:hull_plate_dark").set(1, 1, 0, "allclear:monitor[facing=south]").set(2, 1, 0, of(k, "create:analog_lever[face=floor,facing=south]|minecraft:lever[face=floor,facing=south]", "bits_n_bobs:throttle_lever[face=floor,facing=south]|minecraft:lever[face=floor,facing=south]", "create:desk_bell[facing=up]|minecraft:stone_button[face=floor]")).set(0, 2, 0, "allclear:light_strip_orange[facing=south,across=true]");
            p.set(1, 2, 0, of(k, "create:nixie_tube[double_face=wall,facing=south]|minecraft:stone_button[facing=south]", "simplylight:lightbulb_orange[facing=south]|minecraft:stone_button[facing=south]", "create:clipboard[face=wall,facing=south]|minecraft:stone_button[facing=south]"));
            chair(p, 1, 1, "north", of(k, "light_blue", "gray", "orange"));
        });
        add("switchboard", "control", 3, 1, 3, "Breakers, each with a lamp; one is taped over", (p, k) -> {
            p.fill(0, 0, 0, 2, 0, 0, "factory_blocks:metalbox|minecraft:gray_concrete").set(k, 0, 0, "chipped:metal_barrel[facing=south]");
            for (int u = 0; u < 3; u++) {
                p.set(u, 1, 0, u == (k + 1) % 3 ? "createdeco:decal_no_entry[face=wall,facing=south]|minecraft:stone_button[facing=south]" : "minecraft:lever[face=wall,facing=south,powered=" + (u == k) + "]");
                p.set(u, 2, 0, u == 1 ? "createdeco:decal_electrical[face=wall,facing=south]|minecraft:stone_button[facing=south]" : "simplylight:lightbulb_orange[facing=south]|minecraft:stone_button[facing=south]");
            }
        });
        add("radio-rack", "control", 2, 1, 3, "The rack that talked to the ship, and still listens", (p, k) -> {
            p.set(0, 0, 0, "allclear:comms_rack[facing=south]").set(0, 1, 0, of(k, "allclear:comms_rack[facing=south]", "allclear:monitor[facing=south]", "allclear:comms_rack[facing=south]")).set(1, 0, 0, of(k, "factory_blocks:metalbox|minecraft:gray_concrete", CABINET, "allclear:comms_rack[facing=south]")).set(1, 1, 0, of(k, "allclear:short_range_radio[facing=south]", BOOKS, "create:clipboard[face=floor,facing=south]|minecraft:candle")).set(0, 2, 0, "minecraft:lightning_rod[facing=up]").hang(1, 2, 0, "minecraft:paper", 7);
        });
        add("battery-bank", "control", 3, 1, 2, "Batteries in a row, one swollen and marked", (p, k) -> {
            for (int u = 0; u < 3; u++) {
                p.set(u, 0, 0, u == k ? "minecraft:waxed_copper_block" : "createaddition:modular_accumulator[bottom=true,top=true]|minecraft:waxed_cut_copper").hang(u, 1, 0, u == k ? "minecraft:paper" : of(k, "minecraft:compass", "minecraft:copper_ingot", "create:wrench"), u);
                p.set(u, 1, 0, u == k ? "createdeco:decal_warning[face=floor,facing=south]|minecraft:orange_carpet" : u == (k + 1) % 3 ? "createaddition:large_connector[facing=down]|minecraft:lightning_rod[facing=up]" : "createaddition:connector[facing=down]|minecraft:lightning_rod[facing=up]");
            }
        });
        add("gauge-stand", "control", 2, 1, 3, "Read twice a shift; the pencil is still on its string", (p, k) -> {
            p.set(0, 0, 0, "create:fluid_tank[shape=window,bottom=true,top=false]|minecraft:glass").set(0, 1, 0, "create:fluid_tank[shape=window,bottom=false,top=true]|minecraft:glass").set(0, 2, 0, "create:copper_valve_handle[facing=up]|minecraft:lever[face=floor]");
            p.set(1, 0, 0, of(k, CASE, "chipped:metal_barrel[facing=south]", CASE)).set(1, 1, 0, of(k, "create:stressometer[facing=south]|minecraft:candle", "create:speedometer[facing=south]|minecraft:candle", "create:factory_gauge[face=wall,facing=south]|minecraft:candle"));
            p.set(1, 2, 0, of(k, "create:clipboard[face=wall,facing=south]|minecraft:tripwire_hook[facing=south]", "create:factory_gauge[face=wall,facing=south]|minecraft:tripwire_hook[facing=south]", "create:clipboard[face=wall,facing=south]|minecraft:tripwire_hook[facing=south]"));
            if (k == 2) p.lay(1, 1, 0, "minecraft:feather", 1);
        });
        add("pump", "control", 3, 1, 2, "A pump on its plinth, with the spare seal hung over it", (p, k) -> {
            p.set(0, 0, 0, "create:mechanical_pump[facing=east]|minecraft:lightning_rod[facing=east]").set(1, 0, 0, "create:copper_casing|minecraft:copper_block").set(1, 1, 0, of(k, "create:copper_valve_handle[facing=up]|minecraft:lever[face=floor]", "create:stressometer[facing=south]|minecraft:lever[face=floor]", "create:speedometer[facing=south]|minecraft:lever[face=floor]"));
            p.set(2, 0, 0, of(k, "create:fluid_tank[bottom=true,top=true,shape=window]|minecraft:cauldron", "minecraft:water_cauldron[level=3]", "create:fluid_tank[bottom=true,top=true,shape=plain]|minecraft:cauldron")).hang(0, 1, 0, of(k, "minecraft:slime_ball", "minecraft:leather", "create:wrench"), 0);
            p.hang(2, 1, 0, of(k, "create:wrench", "minecraft:paper", "minecraft:slime_ball"), 1).lay(2, 1, 0, of(k, "minecraft:paper", "", "minecraft:honeycomb"), 1).hang(1, 1, 0, "minecraft:paper", k);
        });
        add("work-lamp", "control", 3, 1, 4, "Two lamps on a stand, turned on whoever is working", (p, k) -> {
            Lights.lamp(p.to(1, 0, 0), Lamp.STAND, 0);
            p.set(0, 0, 0, of(k, "chipped:metal_barrel[facing=up]", "create:brown_seat|allclear:hull_plate_dark_slab", TOP)).set(2, 0, 0, of(k, "minecraft:black_wool", "create:orange_toolbox[facing=south]|minecraft:barrel", "supplementaries:sack|minecraft:composter"));      // k 0: its cable, coiled
            if (k == 0) p.set(2, 1, 0, "minecraft:black_carpet").lay(0, 1, 0, "minecraft:glowstone_dust", 1).hang(0, 1, 0, "create:goggles", 0);
            if (k == 1) p.hang(2, 1, 0, "create:wrench", 1).hang(0, 1, 0, "minecraft:leather", 0);
            if (k == 2) p.set(0, 1, 0, BOOKS).lay(0, 0, 0, "minecraft:bucket", 0).hang(2, 1, 0, "minecraft:paper", 1);
        });
    }
}

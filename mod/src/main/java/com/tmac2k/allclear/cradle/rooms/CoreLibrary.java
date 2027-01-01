package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * T6, Core Library. Its card is in docs/cradle/rooms.md; Bethan's reading room, Ioan's cores. One drill core stands in a
 * stair well on the west side, grass at the roof and bedrock at the floor; four levers at its foot light its stretches.
 * Core racks on the east wall, the map table between, the cutting bench north-east, the reading room on the gallery.
 */
public final class CoreLibrary {
    public static final CradleSpec SPEC = new CradleSpec()
            .then("T6:soil", core(net.minecraft.sounds.SoundEvents.GRAVEL_BREAK, "The top of the mountain: grass, dirt, clay and gravel."))
            .then("T6:stone", core(net.minecraft.sounds.SoundEvents.STONE_BREAK, "Stone: coal, copper and iron."))
            .then("T6:granite", core(net.minecraft.sounds.SoundEvents.STONE_BREAK, "Granite, then deepslate: gold, lapis and redstone."))
            .then("T6:bedrock", core(net.minecraft.sounds.SoundEvents.DEEPSLATE_BREAK, "The bottom: tuff, and diamonds just above the bedrock.")).hero(80, 105, 130)
            .target("core levers", 80, 100, 126).target("stair foot", 83, 100, 127).target("reading room", 80, 106, 136)
            .target("best window", 80, 106, 139).target("map table", 92, 100, 132).target("core racks", 92, 100, 129)
            .target("cutting bench", 91, 100, 125)
            .clear(85, 99, 123, 87, 102, 139, "the way from the door to the lift")
            .clear(79, 99, 126, 82, 102, 127, "standing room at the core's levers")
            .allow("allclear:hull_plate_orange", "allclear:hull_plate_dark", "allclear:hull_plate", "allclear:hull_plate_dark_slab", "functionalstorage:framed_1",
                    "minecraft:iron_bars", "minecraft:mud_brick_wall", "minecraft:andesite_wall", "minecraft:cobbled_deepslate_wall")
            .view("outside-front", 66, 100, 110, 86, 106, 130).view("outside-back", 106, 100, 158, 86, 106, 134)
            .view("core", 86, 100, 126, 80, 105, 131).view("racks", 87, 100, 128, 94, 103, 136).view("reading", 82, 106, 135, 79, 106, 142)
            .view("from-lift", 86, 100, 139, 82, 102, 128).view("bench", 88, 100, 128, 92, 100, 123);

    private static final String PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", GLASS = "create:framed_glass|minecraft:glass",
            TOPSLAB = "allclear:hull_plate_slab[type=top]", DARKTOP = "allclear:hull_plate_dark_slab[type=top]", BARS = "minecraft:iron_bars",
            YELLOW = "minecraft:yellow_concrete", AIR = "minecraft:air", GLOW = "minecraft:ochre_froglight",
            WARM = "allclear:light_strip_warm_white", PILE = "supplementaries:book_pile[books=4]|minecraft:candle",
            ROW = "supplementaries:book_pile_horizontal[books=3]|minecraft:candle",
            CANDLE = "supplementaries:candle_holder_orange[candles=3,face=floor,lit=true]|minecraft:orange_candle[candles=3,lit=true]";

    /** The mountain in one column, from the floor (y 100) to the roof (y 113). */
    private static final String[] ROCKS = {"minecraft:bedrock", "minecraft:tuff", "minecraft:deepslate_gold_ore", "allclear:cradlite_ore|minecraft:deepslate_redstone_ore",
            "minecraft:deepslate", "minecraft:copper_ore", "minecraft:granite", "minecraft:iron_ore", "minecraft:coal_ore", "minecraft:andesite",
            "minecraft:stone", "minecraft:coarse_dirt", "minecraft:dirt", "minecraft:grass_block"};

    private CoreLibrary() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        shell(b, c);
        core(b, c);
        stairAndGallery(c);
        reading(b, c);
        under(b, c);
        racks(b, c);
        mapTable(b, c);
        bench(b, c);
        edges(b, c);
        outside(b, c);
    }

    private static void sign(Builder b, int x, int y, int z, Direction face, String text) { Lights.sign(Kit.at(b, x, y, z, face), text); }

    // ---------------------------------------------------------------- the shell

    /** One outer wall seen from outside: orange ribs, low windows and tall high ones. */
    private static void wall(Kit p, int length) {
        p.fill(0, 0, 0, length - 1, 13, 0, PLATE).fill(0, 0, 0, length - 1, 0, 0, STEEL).fill(0, 13, 0, length - 1, 13, 0, ORANGE);
        int bays = (length - 1) / 5, rest = length - 1 - bays * 5;
        for (int i = 0, u = 0; i <= bays; i++) {
            p.fill(u, 0, 0, u, 13, 0, ORANGE);
            if (i == bays) break;
            int wide = 5 + (i < rest ? 1 : 0), w0 = u + 1 + (wide - 4) / 2;
            p.fill(w0, 2, 0, w0 + 1 + (wide - 5), 3, 0, GLASS).fill(w0, 7, 0, w0 + 1 + (wide - 5), 11, 0, GLASS);
            p.fill(u + 1, 5, 0, u + wide - 1, 5, 0, STEEL);
            u += wide;
        }
    }

    private static void shell(Builder b, Kit c) {
        c.air(78, 100, 123, 94, 113, 144);
        // The floor: a dark edge, a pale field, the way from the door to the lift with its orange line.
        c.fill(77, 99, 122, 95, 99, 145, STEEL).fill(79, 99, 124, 93, 99, 143, "minecraft:polished_deepslate");
        c.fill(85, 99, 123, 87, 99, 139, "minecraft:smooth_stone").fill(86, 99, 123, 86, 99, 139, ORANGE);
        wall(Kit.at(b, 77, 100, 145, Direction.SOUTH), 19);
        wall(Kit.at(b, 95, 100, 122, Direction.NORTH), 19);
        wall(Kit.at(b, 77, 100, 122, Direction.WEST), 24);
        wall(Kit.at(b, 95, 100, 145, Direction.EAST), 24);
        ControlTower.flatRoof(c, 77, 122, 95, 145, 114);
        // The lift's machine house goes through the back wall: nothing of ours in it.
        c.air(83, 106, 141, 91, 110, 144).air(83, 106, 145, 91, 110, 145);
        // Orange beams under the roof, and lamps in a clear pattern between them.
        for (int z : new int[]{126, 136, 140}) c.fill(78, 113, z, 94, 113, z, ORANGE);
        for (int z : new int[]{124, 128, 134, 138, 143}) for (int x : new int[]{80, 86, 92}) c.set(x, 114, z, GLOW);
        c.set(84, 114, 131, GLOW).set(89, 114, 131, GLOW);
        // Lamps on the walls.
        for (int z : new int[]{125, 131, 137, 143}) c.set(94, 108, z, WARM + "[facing=west,across=false]").set(94, 111, z, WARM + "[facing=west,across=false]");
        for (int x : new int[]{80, 84, 89, 93}) c.set(x, 112, 123, WARM + "[facing=south,across=true]");
        for (int x : new int[]{80, 93}) c.set(x, 112, 144, WARM + "[facing=north,across=true]");
        for (int x : new int[]{83, 89}) c.set(x, 104, 123, WARM + "[facing=south,across=true]");
        c.set(92, 104, 144, WARM + "[facing=north,across=true]");
    }

    // ---------------------------------------------------------------- the hero: the drill core

    private static com.tmac2k.allclear.cradle.CradleControls.Then core(net.minecraft.sounds.SoundEvent sound, String what) { return com.tmac2k.allclear.cradle.CradleControls.answers(sound, 1F, what, null); }

    private static void core(Builder b, Kit c) {
        for (int y = 100; y <= 113; y++) c.fill(79, y, 130, 81, y, 132, ROCKS[y - 100]);
        // Its frame: an orange upright each side, and a head under the roof. Each stretch of the uprights lights.
        int[][] stretch = {{111, 113}, {107, 110}, {103, 106}, {100, 102}};
        String[] id = {"T6:soil", "T6:stone", "T6:granite", "T6:bedrock"};
        for (int i = 0; i < 4; i++) for (int y = stretch[i][0]; y <= stretch[i][1]; y++) for (int x : new int[]{78, 82}) c.set(x, y, 130, ORANGE).shows(x, y, 130, id[i], ORANGE, GLOW);
        c.fill(78, 113, 129, 82, 113, 129, ORANGE);
        // Warm lamps beside it.
        for (int y = 101; y <= 113; y += 3) for (int x : new int[]{78, 82}) c.set(x, y, 131, GLOW);
        // The depths, on the east upright, and the layer somebody marked.
        String[][] depth = {{"113", "0 M/GRASS"}, {"112", "3 M/DIRT"}, {"110", "40 M/STONE"}, {"106", "90 M/GRANITE"}, {"104", "220 M/DEEPSLATE"}, {"102", "260 M"}, {"101", "300 M/TUFF"}};
        for (String[] d : depth) sign(b, 82, Integer.parseInt(d[0]), 129, Direction.NORTH, d[1]);
        sign(b, 81, 103, 129, Direction.NORTH, "HERE");
        // Four levers on their own low posts, the top of the mountain on the left as you face it.
        String[] name = {"TOP SOIL", "STONE", "GRANITE", "BEDROCK"};
        c.fill(79, 99, 126, 82, 99, 128, YELLOW);
        for (int i = 0; i < 4; i++) {
            int x = 82 - i;
            c.set(x, 100, 128, ORANGE).set(x, 101, 128, "minecraft:lever[face=floor,facing=south]").works(x, 101, 128, id[i], How.FLIP);
            sign(b, x, 100, 127, Direction.NORTH, name[i] + "/PULL THE/LEVER");
        }
        // Its name, beside it, facing the door.
        c.fill(84, 100, 128, 84, 102, 128, ORANGE);
        sign(b, 84, 102, 127, Direction.NORTH, "THE CORE/THE MOUNTAIN/TOP TO BOTTOM/PICK A DEPTH");
    }

    // ---------------------------------------------------------------- the stair and the gallery

    private static void stairAndGallery(Kit c) {
        for (int i = 0; i < 6; i++) {
            int y = 100 + i, z = 128 + i;
            c.set(83, y, z, "allclear:hull_plate_stairs[half=bottom,facing=south]|minecraft:quartz_stairs[half=bottom,facing=south]");
            if (i > 0) c.set(83, y - 1, z, PLATE);
            if (i > 0) c.set(84, y, z, PLATE).set(84, y + 1, z, BARS);
            if (i >= 3) c.set(82, y, z, PLATE).set(82, y + 1, z, BARS);
        }
        // The gallery, feet at 106: south-west, clear of the lift.
        c.fill(78, 105, 134, 82, 105, 144, PLATE).fill(83, 105, 134, 83, 105, 140, PLATE);
        c.fill(79, 105, 135, 81, 105, 141, "minecraft:smooth_stone");
        c.fill(84, 105, 134, 84, 105, 140, PLATE).fill(84, 106, 134, 84, 106, 140, BARS);
        c.fill(78, 106, 134, 82, 106, 134, BARS);
        c.fill(78, 105, 134, 82, 105, 134, ORANGE);
        c.fill(78, 100, 134, 78, 104, 134, ORANGE).fill(83, 100, 140, 83, 104, 140, ORANGE);
        for (int z : new int[]{136, 141}) for (int x : new int[]{79, 82}) c.set(x, 104, z, WARM + "[facing=down,across=true]");
    }

    // ---------------------------------------------------------------- the reading room, up on the gallery

    private static void reading(Builder b, Kit c) {
        // The best window, its sill, the pebbles and her chair.
        c.fill(77, 106, 136, 77, 110, 141, GLASS).fill(77, 106, 135, 77, 111, 135, ORANGE).fill(77, 106, 142, 77, 111, 142, ORANGE);
        c.fill(78, 106, 137, 78, 106, 140, STEEL);
        c.lay(78, 107, 137, "minecraft:flint", 1).lay(78, 107, 138, "minecraft:flint", 3).lay(78, 107, 139, "minecraft:clay_ball", 0).set(78, 107, 140, CANDLE);
        c.set(79, 106, 138, "bits_n_bobs:orange_chair[facing=west]|allclear:hull_plate_dark_slab");
        sign(b, 79, 106, 140, Direction.EAST, "BEST WINDOW");
        // Shelves along the south wall.
        Props.draw("bookcase", Kit.at(b, 80, 106, 144, Direction.NORTH), 0);
        c.fill(81, 106, 144, 82, 106, 144, PILE).fill(81, 107, 144, 82, 107, 144, TOPSLAB).fill(81, 108, 144, 82, 108, 144, ROW)
                .fill(81, 109, 144, 82, 109, 144, TOPSLAB).fill(81, 110, 144, 82, 110, 144, PILE);
        // The reading table: the pressed flower, a lamp.
        c.fill(81, 106, 137, 81, 106, 138, DARKTOP);
        c.set(81, 106, 137, STEEL);
        c.set(81, 107, 138, CANDLE).lay(81, 107, 137, "minecraft:poppy", 1);
        sign(b, 82, 106, 137, Direction.EAST, "PRESSED/FLOWER");
        c.set(80, 106, 137, "bits_n_bobs:white_chair[facing=east]|allclear:hull_plate_dark_slab");
        c.set(80, 106, 136, "minecraft:orange_carpet").set(80, 106, 138, "minecraft:orange_carpet").set(80, 106, 139, "minecraft:yellow_carpet");
        // Her desk: the overdue note on its stand.
        c.lectern(80, 106, 142, Direction.NORTH, book("Overdue note", "B. Prys",
                "W. Ofori: one paperback, due 1 March. I am going to Mars, Wendell. I will find you there. B. Prys, Core Library"));
        c.set(79, 106, 142, STEEL).set(79, 107, 142, "minecraft:potted_red_tulip");
        sign(b, 79, 106, 141, Direction.NORTH, "OVERDUE");
        c.set(82, 106, 141, "bits_n_bobs:brown_chair[facing=west]|allclear:hull_plate_dark_slab").set(82, 106, 140, PILE);
        // A lamp over the reading, on its chain from the roof.
        c.fill(80, 109, 139, 80, 113, 139, "minecraft:chain[axis=y]").set(80, 108, 139, "minecraft:lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- under the gallery

    private static void under(Builder b, Kit c) {
        // A sorting table under the gallery, trays still out.
        c.fill(80, 100, 136, 80, 100, 138, DARKTOP).set(80, 100, 137, STEEL);
        c.set(80, 101, 136, "minecraft:lantern").lay(80, 101, 137, "minecraft:raw_copper", 1).lay(80, 101, 138, "minecraft:raw_iron", 3);
        c.set(81, 100, 137, "bits_n_bobs:brown_chair[facing=west]|allclear:hull_plate_dark_slab");
        c.set(78, 103, 142, WARM + "[facing=east,across=false]").set(78, 103, 132, WARM + "[facing=east,across=false]");
        c.set(78, 104, 125, WARM + "[facing=east,across=false]").set(78, 104, 127, WARM + "[facing=east,across=false]");
        Props.draw("core-samples", Kit.at(b, 78, 100, 141, Direction.EAST), 0);
        Props.draw("rock-shelf", Kit.at(b, 78, 100, 137, Direction.EAST), 1);
        Props.draw("survey-gear", Kit.at(b, 80, 100, 144, Direction.NORTH), 1);
        Props.draw("microscope", Kit.at(b, 83, 100, 144, Direction.NORTH), 0);
    }

    // ---------------------------------------------------------------- the core racks, east wall

    private static final String[][] CORE = {
            {"minecraft:cobbled_deepslate_wall", "minecraft:cobbled_deepslate_wall", "minecraft:polished_blackstone_wall", "minecraft:tuff_wall"},
            {"minecraft:andesite_wall", "minecraft:andesite_wall", "minecraft:granite_wall", "minecraft:diorite_wall"},
            {"minecraft:mud_brick_wall", "minecraft:mud_brick_wall", "minecraft:brick_wall", "minecraft:sandstone_wall"}};
    private static final String[][] STOCK = {{"minecraft:cobbled_deepslate*8"}, {"minecraft:tuff*8"}, {"minecraft:granite*8"},
            {"minecraft:andesite*8"}, {"minecraft:diorite*8"}, {"minecraft:clay_ball*8"}};

    private static void racks(Builder b, Kit c) {
        for (int bay = 0; bay < 3; bay++) {
            int z = 128 + bay * 4;
            for (int i = 0; i < 3; i++) {
                if (i == 1) c.set(93, 100, z + i, PLATE);
                else Works.drawer(Kit.at(b, 93, 100, z + i, Direction.WEST), 1, true, STOCK[(bay * 2 + i / 2) % STOCK.length]);
                c.set(94, 100, z + i, PLATE);
                for (int tier = 0; tier < 3; tier++) {
                    int y = 101 + tier * 2;
                    for (int x : new int[]{93, 94}) c.set(x, y, z + i, CORE[tier][c.roll(x, y, z + i, 61, 4)]);
                    if (tier < 2) c.fill(93, y + 1, z + i, 94, y + 1, z + i, DARKTOP);
                }
            }
        }
        // One long core lying on its shelf, marked TOP at both ends.
        c.air(93, 103, 132, 93, 103, 134);
        for (int z = 132; z <= 134; z++) c.set(93, 103, z, "minecraft:end_rod[facing=south]");
        for (int z : new int[]{127, 131, 135, 139}) c.fill(93, 100, z, 94, 106, z, ORANGE);
        c.fill(93, 106, 127, 94, 106, 139, ORANGE);
        for (int z : new int[]{129, 133, 137}) c.set(92, 106, z, WARM + "[facing=west,across=false]");
        sign(b, 92, 103, 131, Direction.WEST, "TOP");
        sign(b, 92, 103, 135, Direction.WEST, "TOP");
        sign(b, 92, 105, 127, Direction.WEST, "0 TO 3 M/SOIL");
        sign(b, 92, 103, 127, Direction.WEST, "40 TO 90 M/STONE");
        sign(b, 92, 101, 127, Direction.WEST, "220 TO 300 M/DEEPSLATE");
        sign(b, 92, 102, 139, Direction.WEST, "TOP IS NOW/BOTTOM IS/LONG AGO/B. PRYS");
        sign(b, 92, 104, 139, Direction.WEST, "CORE RACKS");
        // Empty core boxes waiting on top.
        for (int z = 128; z <= 138; z += 4) c.set(94, 107, z, "allclear:lab_case").set(94, 107, z + 1, "create:cardboard_block|minecraft:brown_wool");
    }

    // ---------------------------------------------------------------- the map table

    private static void mapTable(Builder b, Kit c) {
        c.fill(89, 100, 131, 91, 100, 134, STEEL).fill(90, 100, 132, 90, 100, 133, GLOW);
        c.set(89, 100, 132, GLOW).set(91, 100, 133, GLOW);
        String moss = "minecraft:moss_carpet", slab = "minecraft:andesite_slab";
        c.fill(89, 101, 131, 91, 101, 134, moss);
        c.set(90, 101, 132, "minecraft:cobblestone_wall").set(90, 101, 133, "minecraft:stone_brick_wall");
        c.set(89, 101, 132, slab).set(91, 101, 132, "minecraft:stone_slab").set(89, 101, 133, "minecraft:stone_slab").set(91, 101, 133, slab);
        c.set(91, 101, 134, "minecraft:potted_spruce_sapling").set(89, 101, 134, "minecraft:light_blue_carpet").set(90, 101, 134, "minecraft:light_blue_carpet");
        c.set(91, 101, 131, "minecraft:lantern");
        sign(b, 90, 100, 130, Direction.NORTH, "THE MOUNTAIN/IN RELIEF");
        c.fill(90, 106, 132, 90, 113, 132, "minecraft:chain[axis=y]").set(90, 105, 132, "minecraft:lantern[hanging=true]");
        c.set(89, 100, 136, "bits_n_bobs:white_chair[facing=north]|allclear:hull_plate_dark_slab");
    }

    // ---------------------------------------------------------------- the cutting bench

    private static void bench(Builder b, Kit c) {
        c.fill(89, 99, 123, 94, 99, 125, YELLOW);
        c.fill(89, 100, 123, 93, 100, 123, DARKTOP).set(89, 100, 123, STEEL).set(93, 100, 123, STEEL);
        c.set(90, 101, 123, "minecraft:stonecutter[facing=south]");
        c.set(92, 100, 123, "minecraft:water_cauldron[level=3]");
        c.lay(89, 101, 123, "minecraft:gunpowder", 1).lay(91, 101, 123, "minecraft:flint", 2).set(93, 101, 123, CANDLE);
        c.set(91, 100, 124, "minecraft:light_gray_carpet").set(89, 100, 124, "minecraft:light_gray_carpet");
        c.set(90, 100, 125, "bits_n_bobs:orange_chair[facing=north]|allclear:hull_plate_dark_slab");
        sign(b, 91, 102, 123, Direction.SOUTH, "CUTTING BENCH/SAW AND WATER");
        c.set(94, 100, 123, "minecraft:water_cauldron[level=1]").set(94, 100, 124, "create:industrial_iron_block|minecraft:iron_block").set(94, 101, 124, "minecraft:lightning_rod[facing=up]");
    }

    // ---------------------------------------------------------------- the walls' foot, and the sign at the lift

    private static void edges(Builder b, Kit c) {
        Props.draw("rock-shelf", Kit.at(b, 78, 100, 126, Direction.EAST), 2);
        Props.draw("jars", Kit.at(b, 79, 100, 123, Direction.SOUTH), 0);
        Props.draw("sweeping", Kit.at(b, 82, 100, 123, Direction.SOUTH), 1);
        Props.draw("jars", Kit.at(b, 94, 100, 140, Direction.WEST), 2);
        Props.draw("spares-rack", Kit.at(b, 94, 100, 144, Direction.NORTH), 0);
        Props.draw("scales", Kit.at(b, 90, 100, 144, Direction.NORTH), 0);
        // The sorting corner by the lift: a low table, the last tray still on it.
        c.fill(90, 100, 140, 92, 100, 141, DARKTOP).set(90, 101, 140, "minecraft:lantern").lay(91, 101, 140, "minecraft:raw_copper", 1).lay(92, 101, 141, "minecraft:flint", 2);
        c.set(91, 100, 139, "bits_n_bobs:orange_chair[facing=south]|allclear:hull_plate_dark_slab");
        c.fill(88, 100, 137, 88, 102, 137, ORANGE);
        sign(b, 88, 102, 138, Direction.SOUTH, "CORE LIBRARY/CORE: LEFT/READING: STAIRS/DOOR AHEAD");
    }

    // ---------------------------------------------------------------- outside

    private static void outside(Builder b, Kit c) {
        ControlTower.frontDoor(Kit.at(b, 87, 100, 122, Direction.NORTH), "CORE LIBRARY");
        sign(b, 86, 105, 121, Direction.NORTH, "ROCK SAMPLES");
        // One tall window, floor to roof, and the core behind it: the sign of the place from the yard.
        c.fill(78, 102, 122, 82, 112, 122, GLASS);
        // The same beside the door, small: a core as tall as a man, in its orange clamps.
        String[] rock = {"minecraft:deepslate", "minecraft:deepslate_gold_ore", "minecraft:granite", "minecraft:stone", "minecraft:grass_block"};
        c.set(83, 100, 121, ORANGE).set(83, 106, 121, ORANGE);
        for (int i = 0; i < 5; i++) c.set(83, 101 + i, 121, rock[i]);
        c.fill(79, 99, 129, 81, 99, 129, GLOW);
        ControlTower.roofVent(c.to(79, 115, 126));
        ControlTower.roofVent(c.to(91, 115, 126));
        ControlTower.roofVent(c.to(91, 115, 140));
        ControlTower.roofPipes(c.to(83, 115, 132), 6);
        ControlTower.roofPipes(c.to(83, 115, 136), 5);
        ControlTower.roofHatch(c.to(80, 115, 140));
        ControlTower.roofHatch(c.to(89, 115, 129));
        ControlTower.roofLamp(c.to(78, 115, 123));
        ControlTower.roofLamp(c.to(94, 115, 144));
        // The core stands on up through the roof: a glass lamp house over it, the sign of the place from the yard.
        c.fill(78, 115, 129, 82, 115, 133, ORANGE).fill(79, 116, 130, 81, 118, 132, GLASS).fill(80, 115, 131, 80, 118, 131, GLOW).fill(78, 119, 129, 82, 119, 133, ORANGE);
        for (int x : new int[]{78, 82}) for (int z : new int[]{129, 133}) c.fill(x, 116, z, x, 118, z, STEEL);
        c.set(80, 120, 131, "minecraft:lightning_rod[facing=up]");
    }

    private static ItemStack book(String title, String author, String page) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 0,
                java.util.List.of(Filterable.passThrough((Component) Component.literal(page))), true));
        return book;
    }
}

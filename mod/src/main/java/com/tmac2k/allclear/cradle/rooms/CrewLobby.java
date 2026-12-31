package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Lights.Lamp;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Shells;
import com.tmac2k.allclear.cradle.kit.Shells.Bay;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * W7, Crew Lobby: where seven people became a household. Its card is in docs/cradle/rooms.md, its people in story.md.
 *
 * <p>From the door, looking south: the kitchen on the right wall with the larder at the port, the long table, the way
 * through to the lift, the sunken seats under the hanging mine, and the coat wall on the left. Behind them the reading
 * corner, and a bunk alcove on either side of the lift.
 */
public final class CrewLobby {
    public static final CradleSpec SPEC = new CradleSpec().hero(43, 73, 130)
            .target("steps to the pit", 41, 69, 127).target("kitchen", 33, 70, 130).target("table", 39, 70, 130).target("coats", 47, 70, 130)
            .target("reading corner", 34, 70, 136).target("east bunks", 46, 70, 141).target("west bunks", 34, 70, 141)
            .view("mine", 40, 70, 125, 43, 73, 130).view("kitchen", 38, 70, 134, 32, 71, 128).view("coats", 43, 70, 136, 48, 71, 131).view("reading corner", 37, 70, 137, 32, 71, 136)
            .then("W7:radio", (level, at, on, player) -> { if (on) Tune.play(level, at); });

    /** The seven, always in this order: the colour of the coat, the bed and the curtain; how they sign; and what they leave behind. */
    private enum Who {
        GUDRUN("white", 0xE8E4DA, "G.A.", "minecraft:arrow", "A sharp pencil"), TIBOR("red", 0xB03A2E, "T.", "minecraft:wooden_shovel", "A spoon"),
        IOAN("brown", 0x6E4B2A, "I. PRYS", "minecraft:flint", "A pebble"), LUPE("purple", 0x7D3C98, "LUPE", "minecraft:paper", "A paper bird"),
        SEFA("yellow", 0xF1C40F, "SEFA", "minecraft:lead", "A knot in yellow cord"), PRANAB("light_blue", 0x85C1E9, "P.G.", "farmersdelight:hot_cocoa", "A mug, handle left"),
        JUN("pink", 0xF5B7B1, "JUN", "create:cogwheel", "One tiny gear");

        final String dye, signs, thing, called;
        final int coat;

        Who(String dye, int coat, String signs, String thing, String called) {
            this.dye = dye;
            this.coat = coat;
            this.signs = signs;
            this.thing = thing;
            this.called = called;
        }
    }

    private static final Style HOME = Style.HOME;
    private static final String RIB = "allclear:hull_plate_orange|minecraft:orange_concrete", TOP = "allclear:hull_plate_slab[type=top]", PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete", SHEET = "createdeco:iron_sheet_metal|minecraft:white_concrete",
            CABINET = "chipped:metal_barrel[facing=south]|minecraft:barrel[facing=south]", DRAWERS = "chipped:metal_barrel[facing=south]|minecraft:barrel[facing=south]", STONE = "minecraft:smooth_quartz",
            JAR = "supplementaries:jar[facing=south]|minecraft:decorated_pot", SHELF = "createdeco:industrial_iron_trapdoor[facing=south,half=top,open=false]", BOOKS = "supplementaries:book_pile[books=3]|minecraft:candle",
            WARM = "allclear:light_strip_warm_white", GLOW = "allclear:light_strip_orange", DARK = "allclear:light_strip_dark";

    private CrewLobby() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);             // the lab's own coordinates
        shell(b, c);
        floor(c);
        ceiling(c);
        north(Kit.at(b, 32, 70, 123, Direction.SOUTH));
        kitchen(Kit.at(b, 32, 70, 133, Direction.EAST));
        reading(Kit.at(b, 32, 70, 138, Direction.EAST));
        coats(Kit.at(b, 48, 70, 123, Direction.WEST));
        table(c);
        pit(c);
        lift(c);
        eastBunks(b);
        westBunks(b);
        mine(b, c.to(-1, 0, 0));
    }

    // ---------------------------------------------------------------- shell

    private static void shell(Builder b, Kit c) {
        c.fill(31, 69, 122, 49, 77, 145, HOME.back()).air(32, 70, 123, 48, 76, 144);
        // The lining: pale plate over a dark kick plate, a post at every portal, and one orange line down either side.
        // The side walls' posts are dark steel up to that line, so what hangs before them stands out.
        for (int z = 123; z <= 144; z++) for (int x : new int[]{32, 48}) line(c, x, z, z == 123 || z == 125 || z == 133 || z == 138 || z == 141 || z == 144);
        for (int x = 33; x < 48; x++) for (int z : new int[]{123, 144}) line(c, x, z, x == 37 || x == 43);
    }

    private static void line(Kit c, int x, int z, boolean post) {
        if (post) {
            c.fill(x, 70, z, x, 76, z, RIB);
            if (x == 32 || x == 48) c.fill(x, 70, z, x, 73, z, STEEL);
            return;
        }
        c.set(x, 70, z, STEEL).fill(x, 71, z, x, 73, z, PLATE).set(x, 74, z, x == 32 || x == 48 ? RIB : PLATE).fill(x, 75, z, x, 76, z, PLATE);
    }

    private static void floor(Kit c) {
        for (int x = 32; x <= 48; x++) for (int z = 123; z <= 144; z++) {
            boolean way = (x == 39 || x == 40) && z < 139 || z >= 136 && z <= 138 && x > 33 && x < 47 || z < 127 && x > 37 && x < 43, tiles = x <= 34 && z <= 133, edge = x == 32 || x == 48 || z == 123 || z == 144;
            String s;
            if (tiles) s = (x + z) % 2 == 0 ? "minecraft:quartz_bricks" : z >= 129 && z <= 131 && x == 33 ? "minecraft:light_gray_concrete" : "minecraft:smooth_quartz";
            else if (x == 38 && (z < 127 || z > 133) && z < 139 || x == 42 && (z < 127 || z > 135) && z < 139) s = RIB;                // the guide line, door to lift
            else if (x > 38 && x < 42 && z == 126) s = "bits_n_bobs:industrial_grating|minecraft:gray_concrete";       // boots, please
            else if (way) s = "allclear:hull_plate_grimy|minecraft:light_gray_concrete";
            else if (edge) s = STEEL;
            else s = z % 4 == 0 ? "createdeco:industrial_iron_sheet_metal|minecraft:gray_concrete" : "minecraft:polished_andesite";
            c.set(x, 69, z, s);
        }
        // Under the table a woven mat, let into the floor, trodden pale where the chairs go.
        for (int x = 35; x <= 38; x++) for (int z = 127; z <= 133; z++) c.set(x, 69, z, z == 127 || z == 133 ? "chipped:knitted_orange_wool|minecraft:orange_wool" : "chipped:knitted_white_wool|minecraft:white_wool");
        // Boots off here: the mat inside the door.
        for (int x = 39; x <= 41; x++) for (int z = 124; z <= 125; z++) c.set(x, 70, z, x == 40 ? "minecraft:orange_carpet" : "minecraft:white_carpet");
    }

    /** Orange portals with a haunch and a lamp in each elbow, pale plate between them, an air duct, a cable tray and long lamps. */
    private static void ceiling(Kit c) {
        for (int x = 32; x <= 48; x++) for (int z = 123; z <= 144; z++) c.set(x, 77, z, x % 5 == 4 ? "chipped:pegged_white_concrete|minecraft:white_concrete" : "minecraft:white_concrete");
        for (int z : new int[]{125, 129, 133, 137, 141}) {
            for (int x = 33; x <= 47; x++) if (z < 140 || x < 38 || x > 42) c.set(x, 76, z, RIB);
            for (int x : new int[]{32, 33, 47, 48}) c.fill(x, 75, z, x, x == 32 || x == 48 ? 76 : 75, z, RIB);
            // A lamp in each elbow.
            if (z < 138) c.set(34, 75, z, GLOW + "[facing=down,across=true]").set(46, 75, z, GLOW + "[facing=down,across=true]");
        }
        for (int z = 124; z <= 138; z++) if (z % 4 != 1) {
            c.set(38, 76, z, z % 4 == 3 ? "allclear:hull_vent[facing=down]" : "create:industrial_iron_block|minecraft:gray_concrete");          // the air duct
            if (z < 128 || z > 134) c.set(43, 76, z, "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]");   // the cable tray
        }
        // One long lamp in the middle of each bay, on either side and over the way through; the alcoves have a short one.
        for (int z : new int[]{127, 131, 135}) for (int x = 33; x <= 47; x++) if (x != 38 && x != 43 && (z != 131 || x < 38)) c.set(x, 76, z, WARM + "[facing=down,across=true]");
        for (int x : new int[]{33, 34, 35, 36, 44, 45, 46, 47}) for (int z : new int[]{140, 142}) c.set(x, 76, z, WARM + "[facing=down,across=true]");
        for (int x = 42; x <= 44; x++) c.set(x, 76, 130, WARM + "[facing=down,across=true]");
        for (int[] l : new int[][]{{35, 143}, {45, 139}, {35, 139}, {45, 143}}) c.set(l[0], 76, l[1], "minecraft:chain[axis=y]").set(l[0], 75, l[1], "minecraft:lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- the north wall: door, ports, larder

    private static void north(Kit p) {
        // The door's portal. Its name is on the hall's side; from in here it only says where it goes.
        p.air(6, 0, 0, 10, 3, 0);
        for (int u : new int[]{5, 11}) p.fill(u, 0, 0, u, 6, 0, RIB).set(u, 4, 0, RIB);
        p.fill(6, 4, 0, 10, 4, 0, RIB).fill(6, 4, 1, 10, 4, 1, TOP).set(8, 5, 0, RIB).set(6, 3, 0, "allclear:hull_plate_dark_slope[facing=west,half=top]").set(10, 3, 0, "allclear:hull_plate_dark_slope[facing=east,half=top]");
        for (int u = 7; u <= 9; u++) p.set(u, 3, 0, GLOW + "[facing=down,across=true]");
        Works.portFrame(p.to(4, 0, 0), true, PLATE);
        Works.portFrame(p.to(12, 0, 0), false, PLATE);
        // The hall's shaft, water and power come through over the ports, and end in the room's own fittings.
        p.set(4, 4, 0, "create:shaft[axis=z]|minecraft:lightning_rod[facing=south]").set(4, 4, 1, "createdeco:industrial_iron_hull[facing=south]|minecraft:iron_block");
        p.set(12, 4, 0, "create:copper_casing|minecraft:cut_copper").set(12, 4, 1, "create:copper_valve_handle[facing=south]|minecraft:lever[facing=south]");
        p.set(4, 6, 0, "factory_blocks:metalbox|minecraft:gray_concrete").set(4, 6, 1, "createdeco:decal_electrical[face=wall,facing=south]|minecraft:stone_button[facing=south]");
        // The larder: what the belt brings is put away in these.
        p.air(1, 0, 0, 2, 3, 0);
        p.set(1, 0, 0, CABINET).put(1, 0, 0, "minecraft:potato*12", "minecraft:dried_kelp*9", "minecraft:beetroot_seeds*4").set(2, 0, 0, "farmersdelight:carrot_crate|minecraft:barrel").fill(1, 1, 0, 2, 1, 0, SHELF);
        p.set(1, 2, 0, "supplementaries:sack|minecraft:brown_wool").set(2, 2, 0, JAR).put(2, 2, 0, "minecraft:cookie*7").fill(1, 3, 0, 2, 3, 0, SHELF);
        p.lay(1, 1, 0, "minecraft:wheat", 1).lay(2, 1, 0, "minecraft:honey_bottle", 0);
        // What goes back: washed empties, stacked by the barrel.
        p.air(14, 0, 0, 15, 3, 0);
        p.set(14, 0, 0, "allclear:supply_case[facing=south]").set(14, 1, 0, CABINET).set(14, 2, 0, SHELF).set(15, 0, 0, "chipped:metal_barrel[facing=south]|minecraft:barrel").set(15, 2, 0, SHELF).set(14, 3, 0, "minecraft:flower_pot").set(15, 3, 0, JAR);
        // Lupe's big plant, where the draught from the hall finds it.
        p.set(15, 0, 1, "supplementaries:planter|minecraft:rooted_dirt").set(15, 1, 1, "minecraft:flowering_azalea");
    }

    // ---------------------------------------------------------------- kitchen

    /** Tibor's, by popular demand. The hand is at its south end; u runs north to the larder. It stands in the lining, against a tiled skin. */
    private static void kitchen(Kit p) {
        p.air(1, 0, 0, 7, 3, 0).air(9, 0, 0, 9, 2, 0).air(0, 1, 0, 0, 3, 0);
        for (int u = 0; u <= 9; u++) for (int v = 0; v <= 3; v++) p.set(u, v, -1, "minecraft:quartz_bricks");
        p.air(8, 0, 0, 8, 3, 0);
        // The run: radio, basil, switch, stove, board, sink, rack.
        String[] low = {CABINET, CABINET, STONE, "", STONE, CABINET, "minecraft:water_cauldron[level=2]", STONE, "farmersdelight:potato_crate|minecraft:barrel", "mekanism:personal_chest[facing=south]|minecraft:chest[facing=south]"};
        for (int u = 0; u < low.length; u++) if (!low[u].isEmpty()) p.set(u, 0, 0, low[u]);
        p.put(1, 0, 0, "minecraft:charcoal*11", "minecraft:honey_bottle*2").put(5, 0, 0, "minecraft:bowl*7", "farmersdelight:iron_knife", "minecraft:sugar*6").put(0, 0, 0, "minecraft:music_disc_cat");
        // One click on the lever lights the stove, the hood and the dark half of the counter, and this room's lamp in the mine.
        p.shows(3, 0, 0, "W7:main", "farmersdelight:stove[facing=south,lit=false]|minecraft:smoker[facing=south,lit=false]", "farmersdelight:stove[facing=south,lit=true]|minecraft:smoker[facing=south,lit=true]");
        p.set(3, 1, 0, "farmersdelight:cooking_pot[facing=south]|minecraft:cauldron");
        p.set(2, 1, 0, "minecraft:lever[face=wall,facing=south]").works(2, 1, 0, "W7:main", How.FLIP);
        Lights.note(p.to(2, 2, 0), "COOKING ROTA/TIBOR. TIBOR./§mSEFA§r: NO/TIBOR.");
        p.fill(3, 4, 0, 3, 6, 0, "minecraft:waxed_cut_copper").set(2, 4, 1, "minecraft:waxed_cut_copper_stairs[facing=east]").set(3, 4, 1, "minecraft:waxed_cut_copper").set(4, 4, 1, "minecraft:waxed_cut_copper_stairs[facing=west]").set(3, 5, 1, "minecraft:waxed_cut_copper_stairs[facing=north,half=bottom]");
        p.shows(3, 3, 0, "W7:main", DARK + "[facing=down,across=true]", GLOW + "[facing=down,across=true]");
        // The radio, and a pot with one of Tibor's spoons for a label.
        p.set(0, 1, 0, "allclear:short_range_radio[facing=south]").works(0, 1, 0, "W7:radio", How.PRESS).hang(0, 2, 0, "minecraft:music_disc_cat", 1);
        p.set(1, 1, 0, "minecraft:potted_fern");
        thing(p, 1, 1, 0, Direction.SOUTH, "minecraft:wooden_shovel", 5, -1, "One of Tibor's spoons");
        Lights.note(p.to(1, 2, 0), "BASIL, SORRY");
        // The board, the jars, the sink, and the mugs on their hooks.
        p.set(4, 1, 0, "farmersdelight:cutting_board[facing=south]|minecraft:heavy_weighted_pressure_plate").put(4, 1, 0, "minecraft:bread").hang(4, 2, 0, "farmersdelight:iron_knife", 1);
        p.set(5, 1, 0, JAR).put(5, 1, 0, "minecraft:cocoa_beans*8").set(6, 1, 0, "supplementaries:faucet[facing=south]|minecraft:tripwire_hook[facing=south]").set(7, 1, 0, "minecraft:white_candle[candles=2]");
        for (int u = 5; u <= 7; u++) p.hang(u, 2, 0, "farmersdelight:hot_cocoa", 0);
        for (int u = 4; u <= 7; u++) p.shows(u, 2, 0, "W7:main", (u > 5 ? WARM : DARK) + "[facing=down,across=true]", WARM + "[facing=down,across=true]").set(u, 3, 0, u == 5 ? CABINET : u == 7 ? "minecraft:decorated_pot[facing=south]" : SHELF.replace("half=top", "half=bottom"));
        p.set(4, 3, 0, CABINET).put(4, 3, 0, "minecraft:dried_kelp*6", "farmersdelight:rice*9").put(5, 3, 0, "minecraft:sugar*3", "minecraft:wheat*8");
        p.fill(0, 3, 0, 1, 3, 0, WARM + "[facing=down,across=true]");      // over the radio and the basil
        for (int u : new int[]{0, 1, 5, 6, 7, 8}) p.set(u, 4, 1, WARM + "[facing=south,across=true]");
        // Pantry and cold box, next to the larder. Somebody of nine drew on the cold box.
        p.set(8, 1, 0, TOP).set(8, 2, 0, "farmersdelight:rice_bag|minecraft:hay_block").set(8, 3, 0, SHELF).set(9, 1, 0, "minecraft:quartz_slab[type=top]").set(9, 2, 0, "minecraft:quartz_slab[type=bottom]");
        p.put(9, 0, 0, "minecraft:beetroot*4", "minecraft:carrot*6", "minecraft:sweet_berries*9").hang(9, 1, 1, "minecraft:map", 0);
        // Mot's bowl.
        thing(p, 0, 0, 1, Direction.UP, "minecraft:bowl", 1, -1, "Mot's bowl");
    }

    // ---------------------------------------------------------------- the long table

    private static void chair(Kit c, int x, int z, String facing, Who who) { c.set(x, 70, z, "bits_n_bobs:" + who.dye + "_chair[facing=" + facing + "]|allclear:hull_plate_dark_slab"); }

    private static void table(Kit c) {
        for (int z = 128; z <= 132; z++) for (int x = 36; x <= 37; x++) c.set(x, 70, z, z == 128 || z == 132 ? "allclear:hull_plate_stairs[half=top,facing=" + (z == 128 ? "south]" : "north]") : TOP);
        c.fill(36, 70, 130, 37, 70, 130, "create:industrial_iron_block|minecraft:gray_concrete");        // a leg under the middle
        chair(c, 35, 128, "east", Who.LUPE);
        chair(c, 35, 130, "east", Who.TIBOR);
        chair(c, 35, 132, "east", Who.JUN);
        chair(c, 38, 128, "west", Who.PRANAB);
        chair(c, 38, 130, "west", Who.SEFA);
        chair(c, 38, 132, "west", Who.IOAN);
        chair(c, 37, 134, "west", Who.GUDRUN);                   // she went back in to check the lights
        c.set(36, 71, 129, "supplementaries:candle_holder_orange[candles=3,face=floor,lit=true]|minecraft:orange_candle[candles=3,lit=true]").set(37, 71, 131, "minecraft:potted_oxeye_daisy").set(37, 71, 129, "farmersdelight:apple_pie[facing=west,bites=3]|minecraft:cake[bites=6]");
        c.set(36, 71, 131, "supplementaries:book_pile[books=1]|minecraft:candle").lay(36, 71, 130, "minecraft:bowl", 0).lay(37, 71, 130, "minecraft:apple", 2);
        c.lay(37, 71, 132, "farmersdelight:hot_cocoa", 3);
        c.lay(36, 71, 132, "minecraft:arrow", 5).fill(36, 71, 128, 37, 71, 128, "minecraft:orange_carpet");
        for (int z : new int[]{129, 131}) {
            int x = z == 129 ? 36 : 37;
            c.fill(x, 75, z, x, z == 129 ? 75 : 76, z, "minecraft:chain[axis=y]").set(x, 74, z, "minecraft:lantern[hanging=true]");
        }
    }

    // ---------------------------------------------------------------- reading corner

    /** Hand at its south end; u runs north to the kitchen. */
    private static void reading(Kit p) {
        // Pranab's jigsaw: a harbour, 999 pieces of 1,000. The gap is black.
        p.air(1, 1, 0, 1, 2, 0).set(1, 0, 0, CABINET).put(1, 0, 0, "minecraft:paper*3");
        picture(p, 1, 1, 0, "llllllllllllllll", "llyyllllllllwwll", "llyylllwlllwwwwl", "lllllllwwlllllll", "lllllllwwwllllll", "lrrllllwwwwlllll", "rrrrlllwwwwwllll", "wwwwlllnllllllll",
                "wowwlrrrrrrrllgg", "wwwwllrrrrrllggg", "nnnnnbbbbbbbbbgg", "nbnbnbwwbbbbbkbb", "nbnbnbbbbbwwbbbb", "bbbbbbbbbbbbbbbb", "bbwwbbbbwbbbbwwb", "bbbbbbbbbbbbbbbb");
        p.set(1, 2, 0, WARM + "[facing=down,across=true]").fill(1, 3, 0, 1, 3, 0, TOP);
        Lights.note(p.to(0, 1, 1), "A HARBOUR/999 PIECES/OF 1,000");
        // The shelves: steel cabinets, and two open ones of manuals and novels.
        p.air(2, 0, 0, 4, 3, 0);
        p.fill(2, 0, 0, 4, 0, 0, CABINET).set(3, 0, 0, "minecraft:chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_3_occupied=true,slot_5_occupied=true]");
        p.set(2, 1, 0, "minecraft:chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_2_occupied=true,slot_3_occupied=true,slot_4_occupied=true]").set(3, 1, 0, CABINET).set(4, 1, 0, CABINET);
        books(p, 3, 0, 0, 0, 1, 3, 5);
        books(p, 2, 1, 0, 0, 2, 3, 4);
        p.set(2, 2, 0, "supplementaries:globe_sepia[facing=south]|minecraft:flower_pot").set(3, 2, 0, CABINET).set(4, 2, 0, "minecraft:potted_flowering_azalea_bush").fill(2, 3, 0, 4, 3, 0, SHELF);
        for (int u = 1; u <= 4; u++) p.set(u, 4, 1, WARM + "[facing=south,across=true]");
        // The good chair, its lamp and its table.
        p.set(3, 0, 1, "bits_n_bobs:brown_chair[facing=south,left_arm=true,right_arm=true]|allclear:hull_plate_dark_slab").set(2, 0, 1, TOP).set(2, 1, 1, "supplementaries:candle_holder[candles=2,face=floor,lit=true]|minecraft:candle[lit=true]").set(3, 0, 2, "minecraft:brown_carpet");
        p.set(4, 0, 1, "chipped:metal_barrel[facing=up]|minecraft:barrel").lay(4, 1, 1, "minecraft:book", 1);
    }

    // ---------------------------------------------------------------- the coat wall

    /** The east wall, the hand at its north end: u runs south. */
    private static void coats(Kit p) {
        p.hang(1, 2, 1, "minecraft:filled_map", 0);
        p.fill(3, 0, -1, 9, 3, -1, SHEET).fill(11, 0, -1, 14, 3, -1, SHEET);
        // Seven coats, a name over each and on the bench what that person always leaves behind.
        p.air(3, 0, 0, 9, 3, 0);
        for (int i = 0; i < 7; i++) {
            Who w = Who.values()[i];
            int u = 3 + i;
            p.set(u, 0, 0, i == 2 ? DRAWERS : i == 5 ? CABINET : TOP).set(u, 2, 0, SHELF);
            p.coat(u, 2, 0, w.coat);
            Lights.note(p.to(u, 3, 0), w == Who.IOAN ? w.signs + "/ONE BUTTON/MISSING" : w.signs);       // it is on his shelf in the Sorting Room, item 31
            thing(p, u, 1, 0, Direction.UP, w.thing, w == Who.PRANAB ? 6 : i * 3 % 8, -1, w.called);
            p.set(u, 4, 1, WARM + "[facing=south,across=true]");
        }
        p.lay(4, 0, 0, "minecraft:leather_boots", 0).lay(7, 0, 0, "minecraft:leather_boots", 1);
        // Seven masks hung beside them.
        p.air(11, 1, 0, 14, 3, 0);
        for (int i = 0; i < 7; i++) {
            int u = 11 + i % 4, v = 3 - i / 4;
            p.worn(u, v, 0, 0.8, -1, "mekanism:hazmat_mask");
        }
        Lights.note(p.to(10, 2, 1), "COATS HERE/MASKS BESIDE/BOOTS: PLEASE/G.A.");
        p.set(11, 0, 0, DRAWERS).set(12, 0, 0, CABINET).set(13, 0, 0, DRAWERS).set(14, 0, 0, CABINET).put(11, 0, 0, "minecraft:charcoal*4", "minecraft:string*3").put(13, 0, 0, "minecraft:leather_boots", "minecraft:paper*5").put(14, 0, 0, "minecraft:leather*3", "minecraft:string*5");
        p.set(11, 1, 0, JAR).put(11, 1, 0, "minecraft:charcoal*6").hang(14, 2, 0, "minecraft:brush", 1).set(13, 1, 0, "minecraft:potted_red_tulip").lay(14, 1, 0, "minecraft:white_wool", 0);
        for (int u = 11; u <= 14; u++) p.set(u, 4, 1, WARM + "[facing=south,across=true]");
    }

    // ---------------------------------------------------------------- the sunken seats

    private static void sofa(Kit c, int x, int z, String facing, String more) { c.set(x, 68, z, "bits_n_bobs:orange_chair[facing=" + facing + more + "]|allclear:hull_plate_dark_slab"); }

    private static void pit(Kit c) {
        c.fill(40, 66, 127, 47, 68, 135, STEEL);
        for (int x = 40; x <= 47; x++) for (int z = 127; z <= 135; z++) if (x == 40 || x == 47 || z == 127 || z == 135) c.set(x, 69, z, (x == 40 || x == 47) && (z == 127 || z == 135) ? RIB : PLATE);
        c.air(41, 68, 128, 46, 69, 134).fill(41, 67, 128, 46, 67, 134, "minecraft:gray_wool");
        // The seats' backs, up over the rim on the two sides the door looks at.
        c.fill(42, 69, 135, 45, 69, 135, "minecraft:orange_wool").fill(47, 69, 129, 47, 69, 133, "minecraft:orange_wool");
        // Two steps down, nearest the door.
        for (int x = 41; x <= 42; x++) c.set(x, 69, 127, "allclear:hull_plate_stairs[facing=north,half=bottom]").set(x, 68, 128, "allclear:hull_plate_stairs[facing=north,half=bottom]");
        sofa(c, 44, 128, "south", ",left_arm=true");
        sofa(c, 45, 128, "south", "");
        sofa(c, 46, 128, "south", ",corner=true,right_arm=true");
        for (int z = 129; z <= 133; z++) {
            sofa(c, 46, z, "west", "");
            if (z > 129) sofa(c, 41, z, "east", z == 130 ? ",right_arm=true" : "");
        }
        sofa(c, 41, 134, "north", ",corner=true,right_arm=true");
        sofa(c, 46, 134, "north", ",corner=true,left_arm=true");
        for (int x = 42; x <= 45; x++) sofa(c, x, 134, "north", "");
        // Two places in other cloth: mended, not matched.
        c.set(46, 68, 131, "bits_n_bobs:white_chair[facing=west]|allclear:hull_plate_dark_slab").set(43, 68, 134, "bits_n_bobs:brown_chair[facing=north]|allclear:hull_plate_dark_slab");
        // Light under the lip, all round.
        for (int z = 130; z <= 133; z += 3) c.set(41, 69, z, GLOW + "[facing=east,across=true]");
        for (int z = 129; z <= 133; z += 2) c.set(46, 69, z, GLOW + "[facing=west,across=true]");
        for (int x = 42; x <= 45; x += 3) c.set(x, 69, 134, GLOW + "[facing=north,across=true]");
        c.set(45, 69, 128, GLOW + "[facing=south,across=true]");
        // The rug, thin where feet went, and the low table.
        for (int x = 42; x <= 45; x++) for (int z = 129; z <= 133; z++) c.set(x, 68, z, x == 42 && z < 132 ? "minecraft:light_gray_carpet" : (x + z) % 2 == 0 ? "minecraft:orange_carpet" : "minecraft:white_carpet");
        c.fill(43, 68, 130, 44, 68, 132, TOP).fill(43, 68, 131, 44, 68, 131, "create:industrial_iron_block|minecraft:gray_concrete");
        c.set(43, 69, 131, BOOKS).set(44, 69, 130, "minecraft:potted_cornflower").set(44, 69, 132, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]").lay(43, 69, 130, "farmersdelight:hot_cocoa", 2);
        thing(c, 43, 69, 132, Direction.UP, "minecraft:paper", 3, -1, "A paper bird");
        thing(c, 44, 69, 131, Direction.UP, "minecraft:flint", 1, -1, "A pebble");
        // Sefa's end, by the steps: the first sock of a pair for Jun, and her wool.
        c.set(43, 68, 128, CABINET).put(43, 68, 128, "minecraft:yellow_wool*2", "minecraft:string*7", "minecraft:stick*2");
        thing(c, 43, 69, 128, Direction.UP, "minecraft:leather_boots", 1, 0xF1C40F, "A half-knitted sock");
        thing(c, 43, 69, 128, Direction.SOUTH, "minecraft:yellow_wool", 0, -1, "");
    }

    // ---------------------------------------------------------------- the lift's front and the alcoves

    private static void lift(Kit c) {
        for (int x : new int[]{37, 43}) c.fill(x, 70, 139, x, 73, 139, STEEL).fill(x, 74, 139, x, 76, 139, RIB).fill(x, 70, 140, x, 76, 144, PLATE);
        c.fill(38, 73, 139, 42, 73, 139, "allclear:hull_plate_dark_slope[facing=south,half=top]").fill(38, 74, 139, 42, 75, 139, PLATE).fill(38, 76, 139, 42, 76, 139, RIB);
        Kit p = c.to(42, 74, 138).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180);
        // Gudrun's clock, right every noon, among the drawings.
        p.hang(2, 0, 0, "minecraft:clock", 0).hang(0, 0, 0, "minecraft:filled_map", 0).hang(1, 1, 0, "minecraft:paper", 1).hang(3, 1, 0, "minecraft:map", 0).hang(4, 0, 0, "minecraft:paper", 7).hang(3, 0, 0, "minecraft:feather", 0).hang(1, 0, 0, "minecraft:map", 1);
        Lights.sign(p.to(2, -1, 0), "LIFT/LIVING/QUARTERS");
        for (int x : new int[]{38, 42}) c.fill(x, 71, 139, x, 72, 139, GLOW + "[facing=north,across=false]");
        // The alcoves' own beams.
        c.fill(33, 76, 138, 36, 76, 138, RIB).fill(44, 76, 138, 47, 76, 138, RIB);
        c.fill(33, 75, 138, 36, 75, 138, TOP).fill(44, 75, 138, 47, 75, 138, TOP);
        // How tall she was.
        Lights.note(c.to(37, 71, 138).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), "CADI 9/CADI 8/CADI 7/3 APRIL");
        c.set(43, 71, 138, "supplementaries:sconce_wall[facing=north,lit=true]|minecraft:wall_torch[facing=north]").set(37, 73, 138, "supplementaries:sconce_wall[facing=north,lit=true]|minecraft:wall_torch[facing=north]");
    }

    /** One bunk, two long, in the lining: the bed, its curtain drawn back, a lamp, and two things of its owner's on the wall. */
    private static void bunk(Kit p, Who w, String one, String two) {
        p.air(0, 0, 0, 1, 2, 0).fill(0, 0, -1, 1, 2, -1, SHEET);
        p.set(0, 0, 0, "minecraft:" + w.dye + "_bed[facing=west,part=head]").set(1, 0, 0, "minecraft:" + w.dye + "_bed[facing=west,part=foot]");
        p.set(0, 1, 0, "mcwlights:wall_lamp[facing=south,lit=true,dye_color=orange]|minecraft:wall_torch[facing=south]").hang(1, 1, 0, one, 0);
        String cloth = "mcwwindows:" + w.dye + "_curtain[facing=east,tied=";
        p.set(1, 1, 1, cloth + "half_right_tie]").set(1, 0, 1, cloth + "half_right_bottom]");
        if (!two.isEmpty()) p.hang(0, 2, 0, two, 1);
    }

    private static void ladder(Kit p) { p.fill(0, 0, 0, 0, 6, 0, "create:industrial_iron_block|minecraft:gray_concrete").fill(0, 0, 1, 0, 3, 1, "createdeco:industrial_iron_ladder[facing=south]|minecraft:iron_bars"); }

    /** Something soft to put bare feet on. */
    private static void rug(Builder b, int x) {
        Kit c = Kit.at(b, x, 70, 140, Direction.SOUTH);
        for (int d = 0; d < 3; d++) c.fill(0, 0, d, 1, 0, d, d == 1 ? "minecraft:orange_carpet" : "minecraft:white_carpet");
    }

    /** Shelf between a lower and an upper bunk. */
    private static void deck(Kit p) { p.fill(0, 2, 0, 1, 2, 0, TOP); }

    private static void eastBunks(Builder b) {
        // A window on the mountain and two seats under it; no ledge where a head goes, nor before Sefa's bunk.
        Kit s = Kit.at(b, 47, 70, 144, Direction.NORTH);
        Shells.bay(s, 4, 7, HOME, Bay.ROCK);
        s.air(0, 1, 1, 2, 1, 1).set(1, 0, 1, "create:orange_seat").set(2, 0, 1, "create:orange_seat");
        Kit p = Kit.at(b, 48, 70, 139, Direction.WEST);
        // Ioan took the bunk by Sefa's. The two youngest climb.
        bunk(p, Who.IOAN, "minecraft:flint", "");
        bunk(p.to(3, 0, 0), Who.SEFA, "minecraft:string", "");
        bunk(p.to(0, 3, 0), Who.LUPE, "minecraft:paper", "minecraft:poppy");
        bunk(p.to(3, 3, 0), Who.JUN, "create:cogwheel", "minecraft:comparator");
        deck(p);
        deck(p.to(3, 0, 0));
        ladder(p.to(2, 0, 0));
        thing(p, 0, 0, 1, Direction.UP, "minecraft:bone", 1, -1, "Mot's");
        rug(b, 45);
        // Lockers against the lift, one pair each for the four who sleep on this side.
        Kit l = Kit.at(b, 43, 70, 143, Direction.EAST);
        l.air(0, 0, 0, 3, 3, 0);
        locker(l, "minecraft:yellow_wool*2", "minecraft:string*6", "minecraft:stick*2", "minecraft:leather_boots");           // Sefa
        locker(l.to(1, 0, 0), "create:cogwheel*3", "create:copper_nugget*5", "minecraft:paper*2", "minecraft:feather*2");       // Jun
        locker(l.to(2, 0, 0), "minecraft:paper*8", "minecraft:poppy", "minecraft:wheat_seeds*5", "minecraft:flower_pot");          // Lupe
        locker(l.to(3, 0, 0), "minecraft:flint*4", "minecraft:leather_boots", "minecraft:paper*3", "minecraft:clay_ball*2");       // Ioan
        for (int u = 0; u < 4; u++) l.set(u, 2, 0, u % 2 == 0 ? "allclear:hull_vent[facing=south]" : PLATE).set(u, 3, 0, PLATE);
        l.set(1, 4, 1, WARM + "[facing=south,across=true]").set(2, 4, 1, WARM + "[facing=south,across=true]");
    }

    /** A lower and an upper drawer of one person's things. */
    private static void locker(Kit p, String one, String two, String three, String four) {
        Works.drawer(p, 2, false, one, two);
        Works.drawer(p.to(0, 1, 0), 2, false, three, four);
    }

    private static void westBunks(Builder b) {
        Kit p = Kit.at(b, 32, 70, 143, Direction.EAST);
        bunk(p, Who.GUDRUN, "minecraft:clock", "");
        bunk(p.to(0, 3, 0), Who.PRANAB, "minecraft:book", "minecraft:map");
        bunk(p.to(3, 3, 0), Who.TIBOR, "minecraft:wooden_shovel", "minecraft:paper");
        deck(p);
        deck(p.to(3, 0, 0));
        ladder(p.to(2, 0, 0));
        // The eighth place: swept, lit and empty. The player's.
        p.air(3, 0, 0, 4, 1, 0).fill(3, 0, -1, 4, 1, -1, SHEET).set(3, -1, 0, "minecraft:orange_concrete").set(4, -1, 0, "minecraft:orange_concrete");
        p.set(3, 1, 0, "mcwlights:wall_lamp[facing=south,lit=true,dye_color=orange]|minecraft:wall_torch[facing=south]");
        Lights.sign(p.to(4, 1, 0), "YOUR BED/GOES HERE");
        rug(b, 34);
        // The wash place, against the lift.
        Kit w = Kit.at(b, 37, 70, 140, Direction.WEST);
        w.fill(0, 0, 0, 3, 3, 0, "minecraft:quartz_bricks");
        w = w.to(0, 0, 1);
        Props.draw("washstand", w, 0);
        w.set(2, 0, 0, "minecraft:water_cauldron[level=2]").set(2, 1, 0, "supplementaries:faucet[facing=south]|minecraft:tripwire_hook[facing=south]").set(2, 2, 0, "minecraft:glass_pane").set(3, 1, 0, SHELF).set(3, 2, 0, "supplementaries:soap_block|minecraft:pink_wool");
        w.fill(0, 3, 0, 3, 3, 0, WARM + "[facing=down,across=true]").fill(0, 4, 0, 3, 4, 0, "allclear:hull_plate_slab[type=bottom]");
        // Seven towels, one each, folded on two shelves.
        Kit s = Kit.at(b, 36, 70, 144, Direction.NORTH);
        s.air(0, 0, 0, 3, 3, 0).fill(0, 0, -1, 3, 3, -1, "minecraft:quartz_bricks").fill(0, 0, 0, 3, 0, 0, CABINET).set(2, 0, 0, "chipped:metal_barrel[facing=up]|minecraft:barrel[facing=up]").fill(0, 2, 0, 3, 2, 0, TOP);
        for (int i = 0; i < 7; i++) s.lay(i % 4, 1 + i / 4 * 2, 0, "minecraft:" + Who.values()[i].dye + "_carpet", 0);
        s.set(3, 3, 0, JAR);
    }

    // ---------------------------------------------------------------- the hero: a model of the mine

    /**
     * The whole mine on four chains, cut open and three deep: one row of rooms to the north, one to the south, and between them
     * the wall they share, lit from behind. Top to bottom: the terrace, the Works with a lamp for each room, the Hot Level with
     * the reactor, the Deep Level with the tunnel and a tiny Tunneler; orange lift shafts through all of it. North is north: the
     * rooms on the hall's north side have their lamps on that face, the others on the south one, in their own order.
     */
    private static void mine(Builder b, Kit c) {                 // the hand is one west of the lab's own: x 41 here is 40 there
        String edge = "allclear:hull_panel_orange[facing=up]", floor = "allclear:hull_panel[facing=up]", beam = "minecraft:iron_trapdoor[half=top,open=false,facing=north]", rough = "minecraft:cobbled_deepslate_wall", tuff = "minecraft:polished_tuff_wall", up = GLOW + "[across=false,facing=";
        // The wall in the middle: the shafts in orange, the rock behind the tunnel, light behind the reactor and over the lake.
        c.fill(41, 72, 131, 47, 72, 131, "minecraft:deepslate_tiles").fill(41, 73, 131, 47, 73, 131, "minecraft:smooth_quartz").fill(41, 74, 131, 47, 74, 131, "allclear:hull_plate|minecraft:white_concrete");
        c.set(44, 72, 131, "minecraft:ochre_froglight").set(46, 73, 131, "minecraft:ochre_froglight").set(44, 73, 131, "minecraft:ochre_froglight").set(41, 72, 131, "minecraft:cobbled_deepslate").set(41, 73, 131, "minecraft:tuff").set(47, 72, 131, "allclear:cradlite_ore").set(47, 73, 131, "minecraft:tuff");
        c.fill(42, 72, 131, 42, 74, 131, "allclear:hull_plate_orange|minecraft:orange_concrete").fill(45, 73, 131, 45, 74, 131, "allclear:hull_plate_orange|minecraft:orange_concrete");
        // North: the shafts, the Deep Level with its rails, body and drill, the Hot Level with pool, reactor and pipes.
        c.fill(42, 72, 130, 42, 74, 130, up + "north]").fill(45, 73, 130, 45, 74, 130, up + "north]");
        c.set(41, 72, 130, rough).set(43, 72, 130, beam).set(44, 72, 130, beam).lay(43, 72, 130, "minecraft:rail", 2).lay(44, 72, 130, "minecraft:rail", 2).set(45, 72, 130, "regions_unexplored:yellow_painted_stairs[facing=east,half=bottom]|minecraft:yellow_carpet").set(46, 72, 130, "create:mechanical_drill[facing=east]|minecraft:hopper").set(47, 72, 130, "minecraft:cobbled_deepslate_wall");
        c.set(41, 73, 130, tuff).set(43, 73, 130, "minecraft:light_blue_carpet").set(44, 73, 130, "minecraft:heavy_core|minecraft:cauldron").set(46, 73, 130, "createdeco:copper_bars|minecraft:iron_bars").set(47, 73, 130, tuff);
        // South: the geode, the lake with its shore, and over them the Yellow Hall's pipes.
        c.set(41, 72, 132, rough).set(43, 72, 132, "minecraft:medium_amethyst_bud[facing=south]").set(44, 72, 132, "minecraft:small_amethyst_bud[facing=south]").set(45, 72, 132, "minecraft:light_blue_carpet").set(46, 72, 132, "minecraft:light_blue_carpet").set(47, 72, 132, rough);
        c.fill(42, 72, 132, 42, 74, 132, up + "south]");
        String pipe = "create:fluid_pipe[east=true,west=true,north=false,south=false,up=false,down=false]|minecraft:lightning_rod[facing=east]";
        c.set(41, 73, 132, tuff).set(43, 73, 132, "createdeco:copper_bars|minecraft:iron_bars").set(44, 73, 132, floor).set(45, 73, 132, pipe).set(46, 73, 132, pipe).set(47, 73, 132, tuff);
        // The Works: a lamp in every room.
        Kit n = Kit.at(b, 46, 74, 130, Direction.NORTH), s = Kit.at(b, 40, 74, 132, Direction.SOUTH);
        int[] nu = {6, 4, 3, 1, 0}, su = {0, 2, 3, 4, 5, 6};
        for (int i = 0; i < 5; i++) n.shows(nu[i], 0, 0, "W" + (i + 1) + ":main", DARK + "[facing=south,across=true]", GLOW + "[facing=south,across=true]");
        for (int i = 0; i < 6; i++) s.shows(su[i], 0, 0, "W" + (i + 6) + ":main", DARK + "[facing=south,across=true]", GLOW + "[facing=south,across=true]");
        // W7's own once more on the west end, where whoever has the stove's lever in hand sees it.
        Kit.at(b, 39, 74, 131, Direction.WEST).shows(0, 0, 0, "W7:main", DARK + "[facing=south,across=true]", GLOW + "[facing=south,across=true]");
        // The terrace: an orange edge, a path, little roofs, trees and the summit.
        c.fill(42, 75, 130, 46, 75, 130, edge).fill(42, 75, 132, 46, 75, 132, edge).set(41, 75, 131, "minecraft:potted_fern").set(47, 75, 131, "minecraft:potted_spruce_sapling");
        c.set(42, 75, 131, "minecraft:potted_spruce_sapling").set(43, 75, 131, "minecraft:mossy_cobblestone").set(43, 76, 131, "minecraft:potted_azalea_bush").set(44, 75, 131, "minecraft:stone").set(45, 75, 131, "minecraft:andesite_stairs[facing=west,half=bottom]").set(46, 75, 131, "minecraft:daylight_detector").set(44, 76, 131, "minecraft:potted_spruce_sapling");
        c.set(45, 75, 130, "minecraft:potted_azalea_bush").set(46, 75, 132, "minecraft:mossy_cobblestone_slab[type=bottom]");
        for (int x : new int[]{41, 47}) for (int z : new int[]{130, 132}) c.fill(x, 75, z, x, 76, z, "minecraft:chain[axis=y]");
        // The tray it stands on, over the pit and not over its rim, and the lamps under it that light the low table.
        for (int x = 42; x <= 47; x++) c.set(x, 71, 130, "createdeco:industrial_iron_trapdoor[half=top,open=false,facing=north]").set(x, 71, 131, x < 47 ? WARM + "[facing=down,across=true]" : "createdeco:industrial_iron_trapdoor[half=top,open=false,facing=east]").set(x, 71, 132, "createdeco:industrial_iron_trapdoor[half=top,open=false,facing=south]");
    }

    // ---------------------------------------------------------------- things

    /** Something lying or hanging there, as {@link Kit#lay}, but dyed or with a name to be read when looked at. */
    private static void thing(Kit p, int u, int v, int d, Direction side, String item, int spin, int rgb, String name) {
        BlockPos s = p.spot(u, v, d);
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        if (rgb >= 0) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, false));
        if (!name.isEmpty()) stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new ItemFrame(p.b.level().getLevel(), p.b.world(s.getX(), s.getY(), s.getZ()), side == Direction.UP ? side : p.b.face(p.out));
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        p.b.level().addFreshEntity(f);
    }

    /** Real books in the slots a shelf shows. */
    private static void books(Kit p, int u, int v, int d, int... slots) {
        p.data(u, v, d, t -> {
            var all = new net.minecraft.nbt.ListTag();
            for (int i : slots) {
                var one = new CompoundTag();
                one.putByte("Slot", (byte) i);
                one.putString("id", "minecraft:book");
                one.putInt("count", 1);
                all.add(one);
            }
            t.put("Items", all);
        });
    }

    /** A picture sixteen dots square, a letter a colour. */
    private static void picture(Kit p, int u, int v, int d, String... rows) {
        long[] dots = new long[16];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
            dots[x] |= (long) switch (rows[y].charAt(x)) { case 'w' -> 1; case 'l' -> 3; case 'y' -> 4; case 'g' -> 7; case 'b' -> 11; case 'n' -> 12; case 'r' -> 14; case 'o' -> 15; default -> 0; } << 4 * y;
        p.set(u, v, d, "supplementaries:blackboard[facing=south]|minecraft:light_blue_concrete").data(u, v, d, t -> {
            t.putLongArray("Pixels", dots);
            t.putBoolean("Waxed", true);
        });
    }

    /** The radio: static, a few bars of something slow for a small dance floor, and static again. Eight seconds in all. */
    private static final class Tune {
        private record Note(ServerLevel level, BlockPos at, long when, SoundEvent sound, float loud, float pitch) {}

        private static final List<Note> TODO = new ArrayList<>();
        private static boolean listening;
        /** Half steps over F sharp, a beat each; -1 rests. The bass walks under it. */
        private static final int[] SONG = {11, 13, 15, 18, -1, 15, 13, -1, 10, 13, 15, 20, 18, -1, 15, -1, 11, 13, 15, 18, 15, 13, 11, -1}, BASS = {4, 11, 8, 11, 6, 10, 4, 11};

        static void play(ServerLevel level, BlockPos at) {
            if (!listening) NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick());
            listening = true;
            if (TODO.stream().anyMatch(n -> n.at.equals(at) && n.level == level)) return;      // it is still playing
            long t = level.getGameTime();
            for (int i = 0; i < 5; i++) add(level, at, t + i * 4, SoundEvents.REDSTONE_TORCH_BURNOUT, 0.35F - i * 0.05F, 0.5F + i % 3 * 0.12F);
            for (int i = 0; i < SONG.length; i++) if (SONG[i] >= 0) add(level, at, t + 24 + i * 5, SoundEvents.NOTE_BLOCK_GUITAR.value(), 0.8F, pitch(SONG[i]));
            for (int i = 0; i < BASS.length; i++) add(level, at, t + 24 + i * 15, SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, pitch(BASS[i]));
            for (int i = 0; i < 3; i++) add(level, at, t + 148 + i * 5, SoundEvents.REDSTONE_TORCH_BURNOUT, 0.2F, 0.6F - i * 0.05F);
        }

        private static float pitch(int half) { return (float) Math.pow(2, (half - 12) / 12.0); }

        private static void add(ServerLevel l, BlockPos at, long when, SoundEvent s, float loud, float pitch) { TODO.add(new Note(l, at.immutable(), when, s, loud, pitch)); }

        private static void tick() {
            TODO.removeIf(n -> {
                if (n.level.getGameTime() < n.when) return false;
                // One a server restart has left behind is not played late.
                if (n.level.getGameTime() < n.when + 20) n.level.playSound(null, n.at, n.sound, SoundSource.RECORDS, n.loud, n.pitch);
                return true;
            });
        }
    }
}

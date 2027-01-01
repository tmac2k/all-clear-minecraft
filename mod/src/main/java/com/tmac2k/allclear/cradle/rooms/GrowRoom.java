package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;

/**
 * W8, Grow Room: Lupe's. Its card is in docs/cradle/rooms.md, its finds in story.md.
 *
 * <p>From the door, looking south: a middle way to the lift, two double rows of pots under lamp banks on each side. The
 * double row next to the way on the west is the real one: hopper pots over a hopper trough that runs north into one drawer,
 * held shut by the HARVEST lever. The pull box over the middle way turns the lamps up.
 */
public final class GrowRoom {
    private static final BlockPos LEVER = new BlockPos(60, 71, 126), STORE = new BlockPos(59, 70, 126);

    public static final CradleSpec SPEC = new CradleSpec()
            .then("W8:harvest", com.tmac2k.allclear.cradle.CradleControls.answers(net.minecraft.sounds.SoundEvents.COMPOSTER_FILL_SUCCESS, 1F, "The ripe wheat drops into the drawer.", "The harvest stops.")).hero(59, 71, 131)
            .clear(61, 70, 123, 65, 73, 138, "the middle way, door to lift")
            .clear(55, 70, 139, 59, 73, 143, "the altar floor, for the player's infusion altar")
            .target("harvest lever", 60, 70, 127).target("drawer", 57, 70, 125).target("potting bench", 55, 70, 141).target("seed store", 72, 70, 141)
            .target("beehive square", 69, 70, 142).target("altar", 57, 70, 141).target("your row", 69, 70, 130).target("red flower", 67, 70, 137)
            .allow("botanypots:terracotta_hopper_botany_pot", "botanypots:terracotta_botany_pot", "minecraft:hopper")
            .view("rows", 57, 70, 124, 57, 71, 134).view("bench", 54, 70, 139, 52, 70, 142).view("bees", 66, 70, 137, 72, 70, 143).view("flower", 65, 70, 136, 67, 71, 140)
            .line(LEVER, Map.of(), Map.of(STORE, "minecraft:wheat"));

    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            RIB = "allclear:hull_plate_orange|minecraft:orange_concrete", TOP = "allclear:hull_plate_slab[type=top]",
            WARM = "allclear:light_strip_warm_white", DARK = "allclear:light_strip_dark",
            SHELF = "createdeco:industrial_iron_trapdoor[half=top,open=false,facing=", ROD = "minecraft:lightning_rod[facing=",
            POT = "botanypots:terracotta_botany_pot", HOPPER_POT = "botanypots:terracotta_hopper_botany_pot", MOSS = "minecraft:moss_block",
            LEAF = "minecraft:azalea_leaves[persistent=true]", BLOOM = "minecraft:flowering_azalea_leaves[persistent=true]",
            SCONCE = "supplementaries:sconce_wall[facing=north,lit=true]|minecraft:wall_torch[facing=north]";

    private GrowRoom() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);             // the lab's own coordinates
        shell(c);
        floor(c);
        ceiling(c);
        north(b, c);
        rows(b, c);
        lamps(c);
        pull(b, c);
        damp(c);
        bench(b, c);
        seeds(b, c);
        bees(b, c);
        altar(b, c);
        flower(b, c);
        finds(b, c);
    }

    private static void sign(Builder b, int x, int y, int z, Direction face, String text) { Lights.sign(Kit.at(b, x, y, z, face), text); }

    // ---------------------------------------------------------------- shell

    private static void shell(Kit c) {
        c.fill(51, 69, 122, 75, 79, 145, STEEL).air(52, 70, 123, 74, 78, 144);
        for (int x = 52; x <= 74; x++) for (int z = 123; z <= 144; z++) {
            if (x != 52 && x != 74 && z != 123 && z != 144) continue;
            if (z == 144 && x >= 60 && x <= 66) continue;        // the lift's
            boolean post = (x == 52 || x == 74) ? z == 123 || z == 128 || z == 133 || z == 138 || z == 144 : x == 52 || x == 57 || x == 60 || x == 66 || x == 70 || x == 74;
            if (post) { c.fill(x, 70, z, x, 78, z, RIB); continue; }
            c.set(x, 70, z, STEEL).fill(x, 71, z, x, 74, z, PALE).set(x, 75, z, RIB).fill(x, 76, z, x, 78, z, PALE);
            c.set(x, 77, z, "chipped:pegged_white_concrete|minecraft:white_concrete");
        }
    }

    private static void floor(Kit c) {
        for (int x = 52; x <= 74; x++) for (int z = 123; z <= 144; z++) {
            String s = "minecraft:polished_tuff";
            if (x >= 61 && x <= 65) s = "minecraft:polished_andesite";
            if (x == 60 || x == 66) s = RIB;
            if (x == 52 || x == 74 || z == 123 || z == 144) s = "minecraft:polished_deepslate";
            c.set(x, 69, z, s);
        }
        // Where the water runs off: a grate down each aisle between the rows.
        for (int z = 127; z <= 136; z++) for (int x : new int[]{57, 69}) c.set(x, 69, z, "bits_n_bobs:industrial_grating|minecraft:iron_block");
        // Wet and green by the damp walls.
        for (int z = 125; z <= 137; z += 3) for (int x : new int[]{53, 73}) c.set(x, 69, z, MOSS);
    }

    private static void ceiling(Kit c) {
        for (int x = 52; x <= 74; x++) for (int z = 123; z <= 144; z++) c.set(x, 78, z, z % 4 == 0 ? "allclear:hull_plate_bevel|minecraft:smooth_quartz" : PALE);
        for (int z : new int[]{125, 141}) {
            c.fill(53, 77, z, 73, 77, z, STEEL);
            for (int x : new int[]{53, 73}) c.set(x, 76, z, z == 127 || z == 132 || z == 136 ? RIB : TOP);
        }
        for (int z : new int[]{124, 129, 134, 140, 143}) for (int x : new int[]{53, 63, 73}) c.set(x, 78, z, WARM + "[facing=down,across=true]");
        for (int z : new int[]{124, 139, 143}) for (int x : new int[]{57, 69}) c.set(x, 78, z, WARM + "[facing=down,across=true]");
        for (int z : new int[]{129, 133, 137}) for (int x : new int[]{57, 61, 65, 69}) c.set(x, 78, z, WARM + "[facing=down,across=true]");
        // Baskets: moss hung on chains, roots under it.
        int[][] hung = {{54, 131}, {61, 128}, {65, 135}, {72, 129}, {54, 136}, {72, 135}, {61, 137}, {65, 127}};
        for (int[] p : hung) {
            c.fill(p[0], 77, p[1], p[0], 78, p[1], "minecraft:chain[axis=y]");
            c.set(p[0], 76, p[1], MOSS).set(p[0], 75, p[1], "minecraft:hanging_roots");
        }
    }

    // ---------------------------------------------------------------- the door wall: ports, fan, samples

    private static void north(Builder b, Kit c) {
        c.air(61, 70, 122, 65, 73, 123);
        Works.portFrame(Kit.at(b, 59, 70, 123, Direction.SOUTH), true, PALE);
        Works.portFrame(Kit.at(b, 67, 70, 123, Direction.SOUTH), false, PALE);
        c.fill(61, 74, 123, 65, 74, 123, RIB);
        c.set(59, 74, 123, "create:shaft[axis=z]|minecraft:lightning_rod[facing=south]").set(67, 74, 123, "create:copper_casing|minecraft:cut_copper");
        c.set(67, 74, 124, "create:copper_valve_handle[facing=south]|minecraft:lever[facing=south]").set(59, 76, 123, "factory_blocks:metalbox|minecraft:gray_concrete");
        // The north-west fan, in its vents.
        c.fill(53, 73, 123, 56, 76, 123, "allclear:hull_vent[facing=south]");
        c.fill(54, 74, 123, 55, 75, 123, "create:encased_fan[facing=south]|minecraft:iron_block");
        // What goes in and what comes out, beside the door.
        Works.sample(Kit.at(b, 69, 70, 124, Direction.SOUTH), "minecraft:wheat_seeds", true);
        Works.sample(Kit.at(b, 71, 70, 124, Direction.SOUTH), "minecraft:wheat", false);
        sign(b, 70, 72, 124, Direction.SOUTH, "SEEDS IN/WHEAT OUT");
        c.set(70, 72, 123, PALE);
        // Damp stock in the corners: sacks, compost, a tub.
        c.set(73, 70, 123, "supplementaries:sack|minecraft:brown_wool").set(73, 71, 123, "supplementaries:sack|minecraft:brown_wool");
        c.set(72, 70, 123, "farmersdelight:organic_compost|minecraft:coarse_dirt").set(73, 70, 124, "farmersdelight:rich_soil|minecraft:rooted_dirt");
        c.set(53, 70, 123, "minecraft:water_cauldron[level=3]").set(54, 70, 123, "minecraft:composter[level=5]").set(55, 70, 123, "supplementaries:sack|minecraft:brown_wool");
        c.set(56, 70, 123, "minecraft:cauldron");
    }

    // ---------------------------------------------------------------- the rows

    /** A pot with its soil and, if any, its seed. Null: an empty pot. */
    private static void pot(Kit c, int x, int z, String pot, String seed) {
        c.set(x, 71, z, pot);
        if (seed == null) return;
        if (seed.isEmpty()) c.put(x, 71, z, "minecraft:dirt");
        else c.put(x, 71, z, "minecraft:dirt", seed);
    }

    private static void rows(Builder b, Kit c) {
        String[][] kinds = {{"minecraft:carrot", "minecraft:poppy", "minecraft:dandelion"}, {"minecraft:wheat_seeds", "farmersdelight:tomato_seeds", "minecraft:potato"}, {"minecraft:sugar_cane", "minecraft:bamboo", "minecraft:sunflower"}};
        for (int x : new int[]{55, 56, 67, 68, 70, 71}) for (int z = 127; z <= 136; z++) {
            c.set(x, 70, z, "create:industrial_iron_block|minecraft:gray_concrete");
            int far = z >= 134 ? 2 : z >= 130 ? 1 : 0;                                 // low in front, tall at the back
            String seed = x >= 70 ? "" : c.roll(x, 71, z, 4, 7) == 0 ? "" : kinds[far][c.roll(x, 71, z, 11, 3)];      // x 70..71: bare soil, the player's
            pot(c, x, z, POT, seed);
        }
        // The real double row: hopper pots over hoppers that run north into the drawer.
        for (int z = 127; z <= 136; z++) {
            if (z == 127) c.set(58, 70, z, "minecraft:hopper[facing=east]").set(59, 70, z, "minecraft:hopper[facing=north,enabled=false]");
            else c.set(58, 70, z, "minecraft:hopper[facing=north]").set(59, 70, z, "minecraft:hopper[facing=north]");
            pot(c, 58, z, HOPPER_POT, "minecraft:wheat_seeds");
            pot(c, 59, z, HOPPER_POT, "minecraft:wheat_seeds");
        }
        Works.drawer(Kit.at(b, 59, 70, 126, Direction.NORTH), 2, false);
        c.set(58, 70, 126, STEEL).set(58, 71, 126, "minecraft:potted_fern");
        // Its gate, under the floor: power there holds the last hopper shut.
        c.shows(59, 69, 127, "W8:harvest", "minecraft:redstone_block", STEEL);
        c.set(60, 70, 126, RIB).shows(60, 70, 126, "W8:harvest", RIB, "minecraft:ochre_froglight").set(60, 71, 126, "minecraft:lever[face=floor,facing=north]").works(60, 71, 126, "W8:harvest", How.FLIP);
        sign(b, 60, 70, 125, Direction.NORTH, "HARVEST/START - STOP/WHEAT TO THE/DRAWER");
        // The other ends of the rows: steel caps with their names.
        for (int x : new int[]{55, 56, 67, 68, 70, 71}) c.set(x, 70, 126, RIB);
        sign(b, 67, 70, 125, Direction.NORTH, "PLANTED/LEAVE THEM/TO GROW");
        sign(b, 70, 70, 125, Direction.NORTH, "YOUR ROW");
        sign(b, 71, 70, 125, Direction.NORTH, "SOIL IS IN./BRING A SEED");
        c.set(55, 71, 126, LEAF).set(68, 71, 126, LEAF).set(56, 71, 126, BLOOM).set(71, 71, 126, BLOOM);
        for (int x : new int[]{57, 69}) c.set(x, 78, 127, MOSS).set(x, 77, 127, "minecraft:cave_vines_plant[berries=true]").set(x, 76, 127, "minecraft:cave_vines[berries=true]");
        sign(b, 58, 70, 125, Direction.NORTH, "WHEAT GROWS/IN THIS ROW./THE LEVER HERE/HARVESTS IT");
        // Tall green at the far end of each double row, so that it climbs.
        for (int x : new int[]{55, 56, 58, 59, 67, 68, 70, 71}) {
            c.set(x, 70, 137, MOSS);
            int h = c.roll(x, 70, 137, 2, 3);
            if (h == 0) c.set(x, 71, 137, LEAF).set(x, 72, 137, BLOOM).set(x, 73, 137, LEAF);
            else if (h == 1) c.set(x, 71, 137, "minecraft:large_fern[half=lower]").set(x, 72, 137, "minecraft:large_fern[half=upper]");
            else c.set(x, 71, 137, MOSS).set(x, 72, 137, "minecraft:flowering_azalea");
        }
        // Drip pipes: thin copper over every row, a drip over each second pot, hung from the lamp banks.
        for (int x : new int[]{55, 56, 58, 59, 67, 68, 70, 71}) {
            for (int z = 127; z <= 136; z++) {
                c.set(x, 73, z, z == 129 || z == 134 ? "createdeco:copper_bars[north=true,south=true,east=false,west=false]|minecraft:iron_bars[north=true,south=true]" : "minecraft:lightning_rod[facing=south]");
                if (z == 129 || z == 134) c.set(x, 72, z, ROD + "down]");
            }
            for (int z : new int[]{127, 132, 136}) c.set(x, 74, z, "minecraft:chain[axis=y]");
        }
    }

    /** The grow lamps: slabs on orange ribs, on chains. The real row (x 58..59) is always lit; the pull lifts the other three. */
    private static void lamps(Kit c) {
        for (int x0 : new int[]{55, 58, 67, 70}) {
            for (int z = 127; z <= 136; z++) for (int x = x0; x <= x0 + 1; x++) {
                c.set(x, 76, z, z == 127 || z == 132 || z == 136 ? RIB : TOP);
                if (z == 127 || z == 132 || z == 136) c.set(x, 75, z, "minecraft:ochre_froglight");
                else if (x0 == 58 || (x + z) % 2 == 0) c.set(x, 75, z, WARM + "[facing=down,across=true]");
                else c.shows(x, 75, z, "W8:lamps", DARK + "[facing=down,across=true]", WARM + "[facing=down,across=true]");
            }
            for (int z : new int[]{127, 136}) for (int x = x0; x <= x0 + 1; x++) c.fill(x, 77, z, x, 78, z, "minecraft:chain[axis=y]");
        }
    }

    /** The pull box hanging over the middle way, and the room's name at the far end. */
    private static void pull(Builder b, Kit c) {
        c.fill(63, 74, 131, 63, 78, 131, "minecraft:chain[axis=y]").set(63, 73, 131, RIB);
        c.set(63, 72, 131, "minecraft:lever[face=ceiling,facing=north]").works(63, 72, 131, "W8:lamps", How.FLIP);
        sign(b, 63, 73, 130, Direction.NORTH, "PULL ONCE/IT IS MORNING/THEY LIKE IT/LUPE");
        c.fill(61, 75, 138, 65, 75, 138, RIB);
        for (int x : new int[]{61, 65}) c.fill(x, 76, 138, x, 78, 138, "minecraft:chain[axis=y]");
        sign(b, 62, 75, 137, Direction.NORTH, "THE");
        sign(b, 63, 75, 137, Direction.NORTH, "GROW ROOM");
        sign(b, 64, 75, 137, Direction.NORTH, "FOOD, AND/SOMETHING/GREEN");
    }

    // ---------------------------------------------------------------- the damp walls

    private static void damp(Kit c) {
        for (int side = 0; side < 2; side++) {
            int skin = side == 0 ? 51 : 75, face = side == 0 ? 52 : 74;
            String vine = side == 0 ? "minecraft:vine[west=true]" : "minecraft:vine[east=true]";
            for (int z0 : new int[]{124, 129, 134}) for (int z = z0; z <= z0 + 3; z++) {
                for (int y = 71; y <= 74; y++) {
                    int r = c.roll(face, y, z, 5 + side, 10);
                    c.set(skin, y, z, r < 6 ? MOSS : r < 8 ? "minecraft:mossy_cobblestone" : "minecraft:mossy_stone_bricks").air(face, y, z, face, y, z);
                    if (c.roll(face, y, z, 8 + side, 5) < 2) c.set(face, y, z, vine);
                }
                int r = c.roll(face, 70, z, 3 + side, 4);
                c.set(face, 70, z, r == 0 ? MOSS : r == 1 ? "minecraft:mossy_cobblestone" : STEEL);
                if (r == 0) c.set(face, 71, z, "minecraft:fern");
            }
        }
    }

    // ---------------------------------------------------------------- the potting bench, west

    private static void bench(Builder b, Kit c) {
        c.fill(52, 70, 140, 52, 70, 143, TOP);
        c.set(52, 71, 140, "minecraft:flower_pot").set(52, 71, 141, "minecraft:potted_oak_sapling").set(52, 71, 142, "supplementaries:jar|minecraft:decorated_pot").set(52, 71, 143, "minecraft:potted_blue_orchid");
        c.put(52, 71, 142, "minecraft:bone_meal*12");
        c.fill(52, 73, 139, 52, 73, 143, SHELF + "east]");
        c.set(52, 74, 139, "minecraft:decorated_pot").set(52, 74, 141, "minecraft:potted_red_tulip").set(52, 74, 143, "minecraft:flower_pot");
        c.set(52, 70, 144, "supplementaries:sack|minecraft:brown_wool").set(53, 70, 144, "farmersdelight:rich_soil|minecraft:rooted_dirt").set(54, 70, 144, "farmersdelight:organic_compost|minecraft:coarse_dirt");
        c.set(52, 70, 139, "minecraft:water_cauldron[level=3]").set(53, 71, 144, "minecraft:flower_pot");
        c.lay(52, 71, 139, "minecraft:iron_shovel", 3);
        // The kneeling pad.
        c.set(53, 70, 141, "minecraft:brown_carpet");
        thing(c, 53, 70, 141, "minecraft:leather", "Kneeling pad: two hollows, worn through on the left");
        c.fill(53, 70, 144, 53, 70, 144, RIB);
        c.set(54, 73, 144, SCONCE);
        sign(b, 53, 72, 143, Direction.NORTH, "POTTING BENCH/PUT THE LID/BACK ON");
        c.set(53, 72, 144, RIB);
    }

    // ---------------------------------------------------------------- the seed store, east

    private static void seeds(Builder b, Kit c) {
        String[] low = {"minecraft:wheat_seeds*24", "minecraft:beetroot_seeds*9", "minecraft:pumpkin_seeds*5", "minecraft:melon_seeds*5"};
        String[] high = {"minecraft:carrot*12", "minecraft:potato*12", "farmersdelight:tomato_seeds*8", "farmersdelight:cabbage_seeds*8"};
        String[] names = {"WHEAT/CARROT", "BEET/POTATO", "PUMPKIN/TOMATO", "MELON/CABBAGE"};
        for (int i = 0; i < 4; i++) {
            int z = 139 + i;
            Works.drawer(Kit.at(b, 74, 70, z, Direction.WEST), 1, false, low[i]);
            Works.drawer(Kit.at(b, 74, 71, z, Direction.WEST), 1, false, high[i]);
            c.set(74, 72, z, STEEL);
            sign(b, 73, 72, z, Direction.WEST, names[i]);
        }
        c.fill(74, 73, 139, 74, 73, 143, SHELF + "west]");
        c.set(74, 74, 139, "supplementaries:jar|minecraft:decorated_pot").set(74, 74, 141, "minecraft:potted_dead_bush").set(74, 74, 143, "supplementaries:jar|minecraft:decorated_pot");
        c.put(74, 74, 139, "minecraft:wheat_seeds*6").put(74, 74, 143, "minecraft:cocoa_beans*4");
        // Her packets, with what she wrote on them.
        c.fill(71, 72, 144, 73, 73, 144, RIB);
        sign(b, 72, 73, 143, Direction.NORTH, "Carrots. Good/for the eyes.");
        sign(b, 72, 72, 143, Direction.NORTH, "Nobody has seen/a rabbit in/glasses.");
        thing(c, 73, 73, 143, Direction.NORTH, "minecraft:paper", "Carrots. Good for the eyes. Nobody has seen a rabbit in glasses.");
        c.set(73, 70, 144, "supplementaries:sack|minecraft:brown_wool").set(72, 70, 144, "minecraft:composter[level=3]");
    }

    // ---------------------------------------------------------------- the bee corner

    private static void bees(Builder b, Kit c) {
        Works.square(Kit.at(b, 70, 70, 144, Direction.NORTH), 3, 3, "BEEHIVE");
        for (int x = 67; x <= 69; x++) c.set(x, 70, 141, "minecraft:polished_deepslate_wall").set(x, 71, 141, "create:framed_glass_pane|minecraft:glass_pane").set(x, 72, 141, "create:framed_glass_pane|minecraft:glass_pane");
        c.set(67, 70, 142, MOSS).set(67, 71, 142, "minecraft:cornflower").set(67, 70, 143, MOSS).set(67, 71, 143, "minecraft:allium");
        c.set(67, 70, 144, MOSS).set(67, 71, 144, "minecraft:lilac[half=lower]").set(67, 72, 144, "minecraft:lilac[half=upper]");
        c.set(71, 70, 144, "minecraft:potted_dandelion");
        c.set(69, 73, 144, SCONCE);
        c.set(69, 74, 144, RIB);
        sign(b, 69, 74, 143, Direction.NORTH, "BEES, ONE DAY");
    }

    // ---------------------------------------------------------------- the altar spot

    private static void altar(Builder b, Kit c) {
        for (int x = 55; x <= 59; x++) for (int z = 139; z <= 143; z++) {
            int r = Math.max(Math.abs(x - 57), Math.abs(z - 141));
            c.set(x, 69, z, r == 2 ? RIB : r == 1 ? "minecraft:smooth_quartz" : "minecraft:chiseled_quartz_block");
        }
        for (int x = 55; x <= 58; x++) c.set(x, 70, 138, "create:framed_glass|minecraft:glass");
        c.set(54, 70, 138, RIB).set(54, 71, 138, "supplementaries:candle_holder_orange[candles=3,face=floor,lit=true]|minecraft:orange_candle[candles=3,lit=true]");
        c.set(59, 70, 144, "minecraft:potted_white_tulip").set(55, 70, 144, "minecraft:potted_allium");
        c.set(57, 72, 144, RIB);
        sign(b, 57, 72, 143, Direction.NORTH, "INFUSION ALTAR");
        for (int x : new int[]{53, 54, 55, 58, 59}) c.fill(x, 76, 144, x, 77, 144, "allclear:hull_vent[facing=north]");
        c.fill(55, 74, 143, 59, 74, 143, SHELF + "north]");
        c.set(55, 75, 143, "minecraft:potted_fern").set(59, 75, 143, "supplementaries:jar|minecraft:decorated_pot");
        c.set(56, 73, 144, SCONCE).set(58, 73, 144, SCONCE);
    }

    // ---------------------------------------------------------------- Lupe's flower

    private static void flower(Builder b, Kit c) {
        c.set(67, 70, 139, "supplementaries:pedestal|minecraft:quartz_pillar").set(67, 71, 139, "minecraft:potted_poppy");
        c.fill(67, 74, 139, 67, 78, 139, "minecraft:chain[axis=y]").set(67, 73, 139, ROD + "down]");
        c.set(68, 70, 139, STEEL).set(68, 71, 139, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[candles=2,lit=true]");
        Lights.note(Kit.at(b, 67, 70, 138, Direction.NORTH), "Leave the drip./It is doing a/job. Lupe");
    }

    // ---------------------------------------------------------------- finds

    private static void finds(Builder b, Kit c) {
        // The scarecrow: a lab coat on a pole, with a pumpkin for a head.
        c.set(73, 70, 137, "minecraft:iron_bars");
        Kit.at(b, 73, 71, 137, Direction.WEST).worn(0, 0, 0, 0.0, 0xF4F4F0, "minecraft:leather_chestplate", "minecraft:carved_pumpkin");
        sign(b, 73, 70, 136, Direction.NORTH, "NO CROWS HERE./IT WORKED/PERFECTLY");
        // Jun's square melon: the box he built, and what the melon did.
        c.set(53, 70, 135, "minecraft:melon").set(54, 70, 135, "minecraft:iron_trapdoor[half=bottom,facing=west,open=true]");
        c.set(53, 70, 134, "minecraft:iron_trapdoor[half=bottom,facing=north,open=true]");
        c.set(53, 71, 135, "minecraft:iron_trapdoor[half=bottom]");
        thing(c, 53, 71, 135, "minecraft:melon_slice", "He built the box. The melon had other plans. (Jun)");
        // The wind chime: old drill bits on a bar, by the north-west fan.
        c.fill(53, 77, 125, 57, 77, 125, STEEL);
        for (int x = 55; x <= 57; x++) c.set(x, 76, 125, "minecraft:chain[axis=y]").set(x, 75, 125, ROD + "down]");
        sign(b, 53, 72, 124, Direction.SOUTH, "WIND CHIME/RINGS WHEN/THE FANS START");
        thing(c, 55, 70, 125, "minecraft:iron_nugget", "A drill bit off the wind chime");
        // The south-east fan.
        c.fill(70, 73, 144, 73, 76, 144, "allclear:hull_vent[facing=north]");
        c.fill(71, 74, 144, 72, 75, 144, "create:encased_fan[facing=north]|minecraft:iron_block");
    }

    // ---------------------------------------------------------------- things

    /** Something lying on the block under it with a name to be read when looked at. */
    private static void thing(Kit p, int x, int y, int z, String item, String name) { thing(p, x, y, z, Direction.UP, item, name); }

    private static void thing(Kit p, int x, int y, int z, Direction side, String item, String name) {
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(x, y, z)) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new ItemFrame(p.b.level().getLevel(), p.b.world(x, y, z), side == Direction.UP ? side : p.b.face(side));
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        p.b.level().addFreshEntity(f);
    }
}

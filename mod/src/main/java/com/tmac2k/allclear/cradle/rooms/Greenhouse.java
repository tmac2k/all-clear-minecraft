package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;

/**
 * T5, Greenhouse. Its card is in docs/cradle/rooms.md, its keeper, Lupe, in story.md. A white glass house with an orange
 * ridge, one old tree that has lifted a roof panel, forty years of tall beds, and a potting shed that hides the ladder
 * to the roof garden.
 */
public final class Greenhouse {
    public static final CradleSpec SPEC = new CradleSpec().hero(69, 104, 132)
            .target("vent lever", 61, 100, 127).target("ladder", 73, 100, 143).target("potting bench", 72, 100, 139)
            .target("snail track", 70, 100, 127).target("west aisle", 54, 100, 133)
            .clear(62, 99, 123, 64, 102, 140, "the way from the door to the lift")
            .allow("minecraft:oak_wood", "minecraft:oak_leaves", "minecraft:moss_block", "minecraft:vine", "minecraft:moss_carpet",
                    "minecraft:iron_trapdoor", "create:framed_glass", "create:fluid_pipe", "allclear:hull_plate", "allclear:hull_plate_dark")
            .view("tree", 62, 100, 127, 69, 103, 133).view("beds", 62, 100, 134, 54, 101, 128)
            .view("shed", 70, 100, 135, 71, 101, 141).view("ladder", 67, 100, 143, 73, 102, 143);

    private static final String PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", GLASS = "create:framed_glass|minecraft:glass",
            DARKSLAB = "allclear:hull_plate_dark_slab", SLAB = "allclear:hull_plate_slab", BARS = "minecraft:iron_bars",
            AIR = "minecraft:air", SOIL = "minecraft:moss_block", BARK = "minecraft:oak_wood",
            LEAF = "minecraft:oak_leaves[persistent=true]", WET = "minecraft:oak_leaves[persistent=true,waterlogged=true]",
            CARPET = "minecraft:moss_carpet", TRAP = "minecraft:iron_trapdoor",
            LADDER = "createdeco:industrial_iron_ladder|create:andesite_ladder", SACK = "supplementaries:sack|minecraft:brown_wool",
            DRUM = "chipped:metal_barrel|minecraft:cauldron", PLANTER = "supplementaries:planter|minecraft:rooted_dirt",
            HUNG = "minecraft:lantern[hanging=true]", GLOW = "minecraft:ochre_froglight";

    private Greenhouse() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);          // the lab's own coordinates
        house(b, c);
        beds(b, c);
        misting(b, c);
        tree(b, c);
        lever(b, c);
        races(b, c);
        shed(b, c);
        back(b, c);
        creepers(c);
        ladder(b, c);
    }

    // ---------------------------------------------------------------- the glass house

    private static int roofY(int x) {
        int e = Math.min(x - 51, 75 - x);
        return e <= 0 ? 107 : e <= 3 ? 108 : e <= 6 ? 109 : e <= 9 ? 110 : 111;
    }

    private static boolean rib(int z) { return z == 122 || z == 145 || (z - 122) % 4 == 0; }

    private static void house(Builder b, Kit c) {
        c.air(52, 100, 123, 74, 111, 144);
        // The floor: pale stone, the walk with its orange line, a dark foot under the walls.
        c.fill(51, 99, 122, 75, 99, 145, STEEL).fill(52, 99, 123, 74, 99, 144, "minecraft:polished_andesite");
        c.fill(62, 99, 123, 64, 99, 140, "minecraft:smooth_stone").fill(63, 99, 123, 63, 99, 140, ORANGE);
        // Side walls.
        for (int x : new int[]{51, 75}) {
            c.fill(x, 100, 122, x, 100, 145, STEEL).fill(x, 101, 122, x, 106, 145, GLASS).fill(x, 107, 122, x, 107, 145, PLATE);
            for (int z = 126; z <= 142; z += 4) c.fill(x, 101, z, x, 106, z, PLATE);
        }
        // The two gable ends, up into the roof.
        for (int z : new int[]{122, 145}) for (int x = 52; x <= 74; x++) {
            c.set(x, 100, z, STEEL).fill(x, 101, z, x, roofY(x) - 1, z, GLASS).set(x, 107, z, PLATE);
            if (x == 55 || x == 59 || x == 67 || x == 71 || x == 63) c.fill(x, 101, z, x, roofY(x) - 1, z, PLATE);
        }
        // The stepped roof, closed at every step.
        for (int x = 52; x <= 74; x++) {
            int y = roofY(x), in = Math.min(roofY(x - 1), roofY(x + 1));
            for (int z = 122; z <= 145; z++) {
                c.set(x, y, z, x == 63 || z == 122 ? ORANGE : rib(z) ? PLATE : GLASS);
                if (in < y) c.set(x, in, z, z == 122 ? ORANGE : rib(z) ? PLATE : GLASS);
            }
        }
        for (int x : new int[]{51, 75}) for (int z : new int[]{122, 145}) c.fill(x, 100, z, x, 111, z, ORANGE);
        // The lift's machine house stands through the back: nothing of ours in it, a lid over it.
        c.air(60, 106, 141, 65, 110, 145);
        c.fill(60, 111, 141, 66, 111, 145, PLATE).fill(63, 111, 141, 63, 111, 145, ORANGE);
        c.fill(66, 106, 141, 66, 110, 145, PLATE);
        ControlTower.frontDoor(Kit.at(b, 64, 100, 122, Direction.NORTH), "GREENHOUSE");
        // Lamps in the floor.
        for (int z = 124; z <= 140; z += 4) for (int x : new int[]{61, 65}) c.set(x, 99, z, GLOW);
        for (int z : new int[]{128, 133, 138, 143}) for (int x : new int[]{53, 58}) c.set(x, 99, z, GLOW);
        for (int x : new int[]{68, 73}) for (int z : new int[]{123, 127, 136, 139, 143}) c.set(x, 99, z, GLOW);
        // Lanterns under the ribs.
        for (int z : new int[]{126, 134, 142}) for (int x : new int[]{56, 70}) {
            if (x == 70 && z == 134) continue;
            c.fill(x, roofY(x) - 2, z, x, roofY(x) - 1, z, "minecraft:chain[axis=y]").set(x, roofY(x) - 3, z, HUNG);
        }
        // The roof vents: lids that lift when the lever is pulled.
        for (int[] v : new int[][]{{56, 124}, {57, 124}, {56, 128}, {57, 128}, {56, 136}, {57, 136}, {69, 124}, {70, 124}, {69, 137}, {70, 137}}) {
            int x = v[0], z = v[1], y = roofY(x);
            c.shows(x, y, z, "T5:vents", TRAP + "[half=bottom,open=false,facing=east]", AIR);
            c.shows(x, y + 1, z, "T5:vents", AIR, TRAP + "[half=bottom,open=true,facing=east]");
        }
    }

    // ---------------------------------------------------------------- the tall beds

    private static final String[] TALL = {"minecraft:large_fern", "minecraft:rose_bush", "minecraft:lilac", "minecraft:peony", "minecraft:large_fern", "minecraft:tall_grass"};
    private static final String[] LOW = {"minecraft:fern", "minecraft:flowering_azalea", "minecraft:azalea", "minecraft:sweet_berry_bush[age=3]",
            "farmersdelight:wild_tomatoes|minecraft:fern", "farmersdelight:wild_carrots|minecraft:poppy", "farmersdelight:wild_cabbages|minecraft:fern",
            "minecraft:cornflower", "minecraft:poppy", "minecraft:oxeye_daisy", "minecraft:allium", "minecraft:short_grass",
            "farmersdelight:wild_beetroots|minecraft:azalea", "minecraft:orange_tulip"};

    /** One plant, or a clump, on the soil under (x, y, z). */
    private static void plant(Kit c, int x, int y, int z) {
        int k = c.roll(x, y, z, 5, 10);
        if (k < 3) {
            String p = TALL[c.roll(x, y, z, 6, TALL.length)];
            c.set(x, y, z, p + "[half=lower]").set(x, y + 1, z, p + "[half=upper]");
        } else if (k == 3) {
            c.set(x, y, z, "minecraft:big_dripleaf_stem[facing=north]").set(x, y + 1, z, "minecraft:big_dripleaf[facing=north]");
        } else if (k == 4) {
            c.set(x, y, z, LEAF).set(x, y + 1, z, c.roll(x, y, z, 7, 2) == 0 ? "minecraft:flowering_azalea_leaves[persistent=true]" : "minecraft:azalea_leaves[persistent=true]");
        } else {
            c.set(x, y, z, LOW[c.roll(x, y, z, 8, LOW.length)]);
        }
    }

    private static void beds(Builder b, Kit c) {
        int[] rows = {125, 130, 135, 140};
        for (int i = 0; i < rows.length; i++) {
            int z = rows[i], y = i % 2;                       // low, raised, low, raised
            int soil = 100 + y;
            if (y == 1) {
                for (int x : new int[]{53, 57, 60}) for (int dz = 0; dz < 2; dz++) c.set(x, 100, z + dz, "create:metal_girder[axis=y]|" + BARS);
                c.set(55, 100, z, "minecraft:hanging_roots").set(58, 100, z + 1, "minecraft:hanging_roots");
                c.set(54, 100, z + 1, "minecraft:decorated_pot").set(59, 100, z, SACK);
            }
            c.fill(53, soil, z, 60, soil, z + 1, SOIL);
            for (int x = 53; x <= 60; x++) {
                c.set(x, soil, z - 1, TRAP + "[facing=north,half=bottom,open=true]").set(x, soil, z + 2, TRAP + "[facing=south,half=bottom,open=true]");
                for (int dz = 0; dz < 2; dz++) plant(c, x, soil + 1, z + dz);
            }
            c.fill(61, soil, z, 61, soil, z + 1, TRAP + "[facing=east,half=bottom,open=true]");
            c.fill(52, 100, z, 52, soil, z + 1, STEEL);
            c.fill(52, soil + 1, z, 52, soil + 1, z + 1, SOIL);
            // Canes against the glass.
            c.fill(52, soil + 2, z, 52, soil + 4, z, "minecraft:bamboo[leaves=none,age=0]").set(52, soil + 5, z, "minecraft:bamboo[leaves=large,age=0]");
            c.set(52, soil + 2, z + 1, "minecraft:flowering_azalea");
        }
        // Moss that has come over the edges.
        for (int x = 52; x <= 60; x++) for (int z : new int[]{123, 127, 129, 132, 133, 134, 137, 139, 142}) {
            if (c.roll(x, 100, z, 11, 10) < (z == 133 || z == 128 ? 2 : 5)) c.set(x, 100, z, CARPET);
        }
    }

    private static void misting(Builder b, Kit c) {
        String run = "create:fluid_pipe[north=true,south=true,east=false,west=false,up=false,down=false]|" + BARS;
        for (int x : new int[]{54, 58}) {
            c.fill(x, 105, 124, x, 105, 141, run);
            c.set(x, 105, 142, "create:fluid_pipe[north=true,south=false,east=false,west=false,up=false,down=true]|" + BARS);
            c.fill(x, 101, 142, x, 104, 142, "create:fluid_pipe[north=false,south=false,east=false,west=false,up=true,down=true]|" + BARS);
            c.set(x, 100, 142, "create:fluid_tank[bottom=true,top=true,shape=window]|minecraft:cauldron");
            for (int z = 126; z <= 138; z += 4) c.fill(x, 106, z, x, roofY(x) - 1, z, "minecraft:chain[axis=y]");
            for (int z = 125; z <= 140; z += 5) c.set(x, 105, z, "create:fluid_pipe[north=true,south=true,east=false,west=false,up=false,down=true]|" + BARS).set(x, 104, z, "minecraft:lightning_rod[facing=down]");
            // Where a joint weeps, something has taken hold. It drips.
            for (int z : new int[]{128, 133, 138}) {
                int dz = x == 54 ? z : z - 1;
                c.set(x, 105, dz, WET);
            }
        }
        c.fill(56, 100, 143, 56, 102, 143, STEEL);
        Lights.sign(Kit.at(b, 56, 102, 142, Direction.NORTH), "MISTING LINES");
    }

    // ---------------------------------------------------------------- the tree

    private static void tree(Builder b, Kit c) {
        // Where the roots have had the floor up.
        for (int x = 66; x <= 73; x++) for (int z = 128; z <= 136; z++) {
            int far = Math.abs(2 * x - 139) + Math.abs(2 * z - 263);
            if (far < 12 && c.roll(x, 99, z, 21, 10) < 8) c.set(x, 99, z, "minecraft:rooted_dirt");
            if (far < 14 && c.roll(x, 100, z, 22, 10) < 3) c.set(x, 100, z, CARPET);
        }
        // Trunk: thick, and never straight.
        c.fill(69, 100, 131, 70, 101, 132, BARK);
        c.set(68, 100, 132, BARK).set(71, 100, 131, BARK).set(70, 100, 133, BARK).set(70, 100, 130, BARK).set(71, 101, 131, BARK);
        c.fill(69, 102, 132, 70, 103, 133, BARK).set(70, 102, 131, BARK);
        c.fill(68, 104, 132, 69, 104, 133, BARK).set(70, 104, 132, BARK);
        c.fill(69, 105, 132, 69, 106, 132, BARK).set(68, 105, 132, BARK).set(69, 105, 133, BARK);
        // Roots, out across the floor.
        c.fill(66, 100, 133, 68, 100, 133, BARK).set(66, 100, 134, BARK).set(68, 100, 130, BARK).set(68, 100, 129, BARK).set(67, 100, 129, BARK);
        c.fill(70, 100, 134, 70, 100, 135, BARK).fill(72, 100, 131, 73, 100, 131, BARK);
        // Floor plates they have heaved up.
        c.set(66, 100, 132, SLAB + "[type=bottom]").set(67, 100, 130, SLAB + "[type=bottom]").set(71, 100, 133, SLAB + "[type=bottom]")
                .set(67, 100, 134, SLAB + "[type=bottom]").set(72, 100, 130, SLAB + "[type=bottom]").set(69, 100, 134, SLAB + "[type=bottom]");
        // Boughs.
        c.fill(66, 106, 132, 67, 106, 132, BARK).set(66, 107, 132, BARK);
        c.fill(69, 106, 133, 69, 106, 135, BARK).set(69, 107, 135, BARK);
        c.fill(69, 107, 129, 69, 107, 131, BARK).set(69, 106, 131, BARK).set(69, 106, 129, BARK);
        c.fill(70, 106, 132, 72, 106, 132, BARK).set(72, 107, 132, BARK);
        c.set(69, 107, 132, BARK);
        // The crown.
        for (int x = 64; x <= 74; x++) for (int z = 127; z <= 137; z++) for (int y = 105; y <= 109; y++) {
            if (!leaf(c, x, y, z) || bough(x, y, z) || !(held(c, x - 1, y, z) || held(c, x + 1, y, z) || held(c, x, y - 1, z) || held(c, x, y + 1, z) || held(c, x, y, z - 1) || held(c, x, y, z + 1))) continue;
            int k = c.roll(x, y, z, 32, 30);
            c.set(x, y, z, k == 0 ? WET : k < 3 ? "minecraft:flowering_azalea_leaves[persistent=true]" : LEAF);
        }
        // The panel it has pushed up and broken, and the top branch out through the hole.
        for (int x = 68; x <= 72; x++) for (int z = 131; z <= 133; z++) {
            c.set(x, roofY(x), z, AIR);
            if (roofY(x) != roofY(x - 1)) c.set(x, roofY(x - 1), z, AIR);
        }
        c.fill(69, 107, 132, 70, 107, 132, BARK).fill(70, 108, 132, 70, 110, 132, BARK);
        c.fill(71, 111, 131, 72, 111, 133, GLASS).set(72, 110, 131, GLASS).set(72, 110, 133, GLASS).set(72, 111, 132, AIR);
        c.set(67, 110, 131, GLASS).set(68, 110, 131, "minecraft:glass_pane[north=false,south=false,east=false,west=true]");
        for (int[] l : new int[][]{{70, 111, 132}, {69, 110, 132}, {69, 111, 132}, {70, 110, 131}, {70, 110, 133}, {70, 111, 131}, {69, 109, 133}, {69, 109, 132}}) c.set(l[0], l[1], l[2], LEAF);
        // Lamps somebody hung low in it on their chains, and lamps in the floor round it.
        for (int[] l : new int[][]{{67, 132}, {71, 132}, {69, 134}, {69, 131}}) c.set(l[0], 105, l[1], "minecraft:chain[axis=y]").set(l[0], 104, l[1], HUNG);
        for (int[] l : new int[][]{{66, 105, 132}, {69, 105, 135}, {69, 105, 129}, {72, 105, 132}}) c.set(l[0], l[1], l[2], HUNG);
        for (int[] l : new int[][]{{67, 131}, {67, 133}, {68, 135}, {72, 132}, {72, 134}, {69, 129}}) c.set(l[0], 99, l[1], GLOW);
        // Ripe fruit, still coming: hung under the leaves, and some fallen.
        for (int[] f : new int[][]{{66, 104, 130}, {67, 104, 134}, {71, 104, 130}, {72, 104, 134}, {68, 104, 129}}) {
            c.set(f[0], f[1] + 1, f[2], LEAF);
            thing(c, f[0], f[1], f[2], Direction.DOWN, "minecraft:apple", 0, "Ripe fruit");
        }
        thing(c, 67, 100, 132, Direction.UP, "minecraft:apple", 1, "Ripe fruit, fallen");
        c.set(67, 100, 136, "farmersdelight:wooden_basket[facing=up]|minecraft:flower_pot").put(67, 100, 136, "minecraft:apple*7");
        Lights.sign(Kit.at(b, 66, 100, 136, Direction.WEST), "RIPE FRUIT/FORTY SUMMERS");
        Lights.sign(Kit.at(b, 68, 101, 131, Direction.WEST), "IT WILL FIT/IF WE MOVE/THE ROOF/LUPE");
    }

    /** Where the crown has a leaf. */
    private static boolean leaf(Kit c, int x, int y, int z) {
        double dx = (x - 69) / 5.0, dy = (y - 107.3) / 2.3, dz = (z - 132) / 5.0, d = dx * dx + dy * dy + dz * dz;
        return x >= 64 && x <= 74 && z >= 127 && z <= 137 && y >= 105 && y <= 109 && y < roofY(x) && d <= 1.15 && c.roll(x, y, z, 31, 10) >= (d > 0.75 ? 4 : 1);
    }

    private static boolean held(Kit c, int x, int y, int z) { return leaf(c, x, y, z) || bough(x, y, z); }

    private static boolean bough(int x, int y, int z) {
        return x == 69 && z == 132 && y <= 107 || x == 70 && z == 132 && y >= 106 || (y == 106 || y == 107) && (z == 132 && x >= 66 && x <= 72 || x == 69 && z >= 129 && z <= 135)
                || y == 105 && (x == 68 && z == 132 || x == 69 && (z == 133 || z == 135 || z == 129) || (x == 66 || x == 72) && z == 132);
    }

    // ---------------------------------------------------------------- the one click

    private static void lever(Builder b, Kit c) {
        c.fill(61, 99, 127, 61, 99, 129, "minecraft:yellow_concrete").set(62, 99, 128, "minecraft:yellow_concrete");
        c.set(61, 100, 128, ORANGE).set(61, 101, 128, "minecraft:lever[face=floor,facing=south]").works(61, 101, 128, "T5:vents", How.FLIP);
        c.air(61, 100, 127, 61, 101, 127);
        Lights.sign(Kit.at(b, 61, 100, 127, Direction.NORTH), "ROOF VENTS/PULL THE LEVER");
        Lights.sign(Kit.at(b, 61, 100, 129, Direction.SOUTH), "ROOF VENTS/PULL THE LEVER");
        Lights.sign(Kit.at(b, 66, 100, 124, Direction.WEST), "SNAIL RACES/RECORD 41 MIN");
    }

    // ---------------------------------------------------------------- by the door, east: the snail races

    private static void races(Builder b, Kit c) {
        // Two lanes on a low steel table, a line to start and a line to win.
        c.fill(67, 100, 124, 73, 100, 125, DARKSLAB + "[type=top]").set(67, 100, 124, STEEL).set(73, 100, 125, STEEL);
        c.fill(68, 101, 124, 68, 101, 125, "minecraft:white_carpet").fill(72, 101, 124, 72, 101, 125, "minecraft:orange_carpet");
        thing(c, 70, 101, 124, Direction.UP, "minecraft:nautilus_shell", 2, "Snail: Duchess (Cadi's)");
        thing(c, 69, 101, 125, Direction.UP, "minecraft:nautilus_shell", 2, "Snail: The Auditor (Pranab's)");
        thing(c, 73, 101, 124, Direction.UP, "minecraft:clock", 0, "The timekeeper's clock");
        c.set(67, 101, 124, "minecraft:lantern");
        Lights.sign(Kit.at(b, 70, 100, 126, Direction.SOUTH), "SNAIL RACES/RECORD 41 MIN");
        c.set(69, 100, 127, "bits_n_bobs:orange_chair[facing=north]|" + DARKSLAB).set(72, 100, 127, "bits_n_bobs:white_chair[facing=north]|" + DARKSLAB);
        // Planters along the east glass and the front, and what has climbed out of them.
        for (int z = 123; z <= 129; z++) {
            c.set(74, 100, z, PLANTER);
            plant(c, 74, 101, z);
        }
        for (int x = 66; x <= 72; x += 2) {
            c.set(x, 100, 123, PLANTER);
            plant(c, x, 101, 123);
        }
        c.set(67, 100, 123, "minecraft:water_cauldron[level=2]").set(69, 100, 123, "minecraft:decorated_pot").set(71, 100, 123, SACK);
        c.set(73, 100, 127, "minecraft:water_cauldron[level=3]").set(73, 100, 128, CARPET).set(70, 100, 127, CARPET).set(66, 100, 126, "minecraft:potted_fern");
    }

    // ---------------------------------------------------------------- the potting shed

    private static void shed(Builder b, Kit c) {
        // Back wall, posts and a low roof of steel with an orange lip.
        c.fill(69, 99, 137, 74, 99, 140, "minecraft:smooth_stone").set(73, 99, 139, GLOW).set(70, 99, 139, GLOW);
        c.fill(69, 100, 141, 74, 103, 141, PLATE).fill(69, 100, 141, 69, 103, 141, ORANGE);
        c.fill(68, 100, 138, 68, 102, 138, ORANGE).fill(74, 100, 138, 74, 102, 138, ORANGE);
        c.fill(68, 103, 138, 74, 103, 138, ORANGE).fill(68, 103, 139, 74, 103, 140, DARKSLAB + "[type=top]").set(68, 103, 141, ORANGE);
        // The bench, its drawers, and what is on it.
        c.fill(71, 100, 140, 73, 100, 140, DARKSLAB + "[type=top]");
        Works.drawer(Kit.at(b, 69, 100, 140, Direction.NORTH), 2, false, "minecraft:wheat_seeds*24", "minecraft:bone_meal*16");
        Works.drawer(Kit.at(b, 70, 100, 140, Direction.NORTH), 2, false, "minecraft:beetroot_seeds*12", "minecraft:flower_pot*6");
        c.set(74, 100, 140, DRUM);
        c.set(69, 101, 140, "minecraft:potted_oak_sapling").set(70, 101, 140, "supplementaries:jar|minecraft:flower_pot").put(70, 101, 140, "minecraft:wheat_seeds*8").set(74, 101, 140, "minecraft:lantern");
        thing(c, 71, 101, 140, Direction.UP, "minecraft:iron_shovel", 1, "Lupe's trowel");
        Lights.sign(Kit.at(b, 71, 100, 139, Direction.NORTH), "LUPE'S TROWEL");
        thing(c, 72, 101, 140, Direction.UP, "minecraft:wheat_seeds", 2, "Seed packets, unopened");
        c.set(73, 101, 140, "minecraft:flower_pot");
        // Lupe's note, over the bench.
        Lights.note(Kit.at(b, 72, 102, 140, Direction.NORTH), "If a panel/lifts, let it./The tree was/here second");
        Lights.note(Kit.at(b, 71, 102, 140, Direction.NORTH), "but it is/trying harder./Lupe");
        c.set(72, 102, 139, HUNG);
        // Her tools, on their nails.
        c.lay(69, 102, 140, Direction.NORTH, "minecraft:shears", 1).lay(70, 102, 140, Direction.NORTH, "minecraft:bucket", 0).lay(73, 102, 140, Direction.NORTH, "minecraft:iron_hoe", 1).lay(74, 102, 140, Direction.NORTH, "minecraft:brush", 1).lay(73, 101, 140, Direction.NORTH, "minecraft:string", 0);
        // Her hat, on the post where she would reach for it.
        Kit.at(b, 68, 100, 137, Direction.NORTH).worn(0, 0, 0, 0.0, 0xD9B45B, "minecraft:leather_helmet");
        Lights.sign(Kit.at(b, 68, 100, 137, Direction.NORTH), "LUPE'S HAT");
        // Beside it: pots, plants, a sack of soil.
        c.set(73, 100, 137, "minecraft:potted_azalea_bush").set(74, 100, 137, SACK).set(74, 101, 137, "minecraft:potted_red_mushroom")
                .set(74, 100, 136, PLANTER).set(74, 101, 136, "minecraft:flowering_azalea").set(74, 100, 135, SOIL).set(74, 101, 135, "minecraft:fern")
                .set(74, 100, 134, PLANTER).set(74, 101, 134, "minecraft:azalea").set(73, 100, 134, CARPET).set(72, 100, 136, "minecraft:decorated_pot")
                .set(66, 100, 137, PLANTER).set(66, 101, 137, "minecraft:flowering_azalea").set(66, 100, 135, "minecraft:potted_bamboo");
    }

    // ---------------------------------------------------------------- at the back, by the lift

    private static void back(Builder b, Kit c) {
        // The way out, said once at the lift.
        c.fill(66, 100, 141, 66, 103, 141, ORANGE);
        Lights.sign(Kit.at(b, 66, 102, 140, Direction.NORTH), "GREENHOUSE/LUPE'S TREE/DOOR AHEAD");
        // Water butts, sacks and the overwintering pots behind the west beds.
        c.set(52, 100, 143, DRUM).set(52, 100, 144, DRUM).set(52, 101, 144, DRUM).set(53, 100, 144, SACK).set(59, 100, 144, SACK).set(60, 100, 144, SACK).set(60, 101, 144, SACK);
        for (int x = 54; x <= 58; x += 2) {
            c.set(x, 100, 144, PLANTER);
            plant(c, x, 101, 144);
        }
        c.set(53, 100, 143, "minecraft:potted_spruce_sapling").set(59, 100, 143, "minecraft:potted_flowering_azalea_bush").set(57, 100, 144, "minecraft:decorated_pot");
        c.set(55, 100, 144, "minecraft:water_cauldron[level=1]").fill(52, 103, 144, 60, 103, 144, DARKSLAB + "[type=top]");
        for (int x = 52; x <= 60; x++) c.set(x, 104, 144, c.roll(x, 104, 144, 41, 3) == 0 ? "supplementaries:jar|minecraft:flower_pot" : c.roll(x, 104, 144, 42, 2) == 0 ? "minecraft:potted_fern" : "minecraft:flower_pot");
        // The passage behind the shed.
        c.set(68, 100, 144, SACK).set(69, 100, 144, DRUM).set(70, 100, 144, "minecraft:decorated_pot").set(74, 100, 143, SACK).set(74, 100, 144, DRUM);
        c.set(67, 100, 144, PLANTER).set(67, 101, 144, "minecraft:fern");
        c.fill(68, 103, 142, 74, 103, 142, PLATE).set(71, 102, 142, HUNG);
    }

    // ---------------------------------------------------------------- what has got everywhere

    private static void creepers(Kit c) {
        for (int z = 123; z <= 144; z++) {
            if (c.roll(52, 0, z, 51, 10) < 6) {
                for (int y = 103 + c.roll(52, 1, z, 52, 3); y <= 106; y++) if (y > 105 || z % 5 != 0) c.set(52, y, z, "minecraft:vine[west=true]");
            }
            if (c.roll(74, 0, z, 51, 10) < 5 && (z < 130 || z > 134)) {
                for (int y = 103 + c.roll(74, 1, z, 52, 3); y <= 106; y++) c.set(74, y, z, "minecraft:vine[east=true]");
            }
        }
        for (int x = 52; x <= 74; x++) {
            if (x >= 60 && x <= 66) continue;
            if (c.roll(x, 0, 123, 53, 10) < 5) for (int y = 103 + c.roll(x, 1, 123, 54, 3); y <= 106; y++) c.set(x, y, 123, "minecraft:vine[north=true]");
        }
        for (int[] s : new int[][]{{55, 130}, {59, 138}, {67, 126}, {72, 138}, {53, 134}}) c.set(s[0], roofY(s[0]) - 1, s[1], "minecraft:spore_blossom");
    }

    // ---------------------------------------------------------------- the ladder to the roof garden

    private static void ladder(Builder b, Kit c) {
        c.fill(73, 100, 144, 73, 113, 144, PLATE);
        c.fill(73, 100, 143, 73, 113, 143, LADDER + "[facing=north]");
        c.set(73, 99, 143, "minecraft:yellow_concrete");
        c.fill(72, 100, 144, 72, 101, 144, STEEL);
        Lights.sign(Kit.at(b, 72, 101, 143, Direction.NORTH), "ROOF GARDEN/UP THE LADDER");
    }

    // ---------------------------------------------------------------- things

    /** Something lying or hanging there with a name to be read when looked at. */
    private static void thing(Kit c, int x, int y, int z, Direction side, String item, int spin, String name) {
        var p = c.spot(x, y, z);
        ItemStack stack = Kit.item(item);
        if (stack.isEmpty() || !c.b.inChunk(p.getX(), p.getY(), p.getZ())) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new ItemFrame(c.b.level().getLevel(), c.b.world(p.getX(), p.getY(), p.getZ()), side);
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        c.b.level().addFreshEntity(f);
    }
}

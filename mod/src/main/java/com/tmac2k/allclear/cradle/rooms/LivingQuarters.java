package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.DyeColor;

/**
 * T8, Living Quarters. Seven people lived here for 52 days. A porch with seven chairs under a deep roof, three cabins and
 * the washroom below, four cabins above in two raised wings either side of a low spine, and the stair in its own tower
 * beside the lift house. Each cabin is one colour, one trade and one passion.
 */
public final class LivingQuarters {
    public static final CradleSpec SPEC = new CradleSpec().hero(36, 100, 124)
            .target("porch chairs", 33, 100, 123).target("porch lever", 41, 100, 124).target("hall", 40, 100, 132)
            .target("cabin 1", 35, 100, 129).target("cabin 2", 35, 100, 135).target("cabin 3", 45, 100, 129)
            .target("washroom", 45, 100, 135).target("laundry", 45, 100, 140).target("upper hall", 40, 105, 130)
            .target("cabin 4", 35, 105, 129).target("cabin 5", 35, 105, 135).target("cabin 6", 45, 105, 135).target("cabin 7", 45, 105, 129)
            .view("porch", 33, 100, 122, 45, 100, 125).view("cabin 1", 36, 100, 130, 32, 100, 128).view("cabin 2", 36, 100, 135, 32, 100, 133)
            .view("cabin 3", 44, 100, 130, 48, 100, 128).view("cabin 4", 36, 105, 130, 32, 105, 128).view("cabin 5", 36, 105, 133, 32, 105, 136)
            .view("cabin 6", 44, 105, 134, 48, 106, 137).view("cabin 7", 44, 105, 130, 47, 106, 132).view("upper", 40, 105, 138, 40, 106, 127)
            .view("stair", 37, 100, 139, 32, 102, 140).view("laundry", 45, 100, 137, 46, 101, 144);

    private static final String PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", GLASS = "create:framed_glass|minecraft:glass",
            TOP = "allclear:hull_plate_slab[type=top]", DTOP = "allclear:hull_plate_dark_slab[type=top]", DSLAB = "allclear:hull_plate_dark_slab[type=bottom]",
            WARM = "allclear:light_strip_warm_white", GLOW = "allclear:light_strip_orange", IRON = "create:industrial_iron_block|minecraft:gray_concrete",
            BARS = "createdeco:industrial_iron_bars|minecraft:iron_bars", LANTERN = "minecraft:lantern[hanging=true]", CHAIN = "minecraft:chain[axis=y]",
            FLOOR = "minecraft:smooth_stone", UPFLOOR = "minecraft:light_gray_concrete", STAIR = "allclear:hull_plate_stairs",
            VENT = "allclear:hull_vent[facing=up]", SCONCE = "supplementaries:sconce_wall[facing=south,lit=true]|minecraft:wall_torch[facing=south]";

    private LivingQuarters() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);             // the lab's own coordinates
        shell(c);
        outside(b, c);
        porch(b, c);
        stairs(b, c);
        gudrun(new Cabin(b, c, true, 100, 127, "white"));
        tibor(new Cabin(b, c, true, 100, 133, "red"));
        ioan(new Cabin(b, c, false, 100, 127, "brown"));
        lupe(new Cabin(b, c, true, 105, 127, "purple"));
        sefa(new Cabin(b, c, true, 105, 133, "yellow"));
        pranab(new Cabin(b, c, false, 105, 133, "light_blue"));
        jun(new Cabin(b, c, false, 105, 127, "pink"));
        washroom(b, c);
        hall(b, c);
        upperHall(b, c);
    }

    // ---------------------------------------------------------------- shell

    private static void shell(Kit c) {
        c.air(31, 100, 122, 49, 110, 140);
        c.air(31, 100, 141, 36, 110, 145).air(43, 100, 141, 49, 105, 145).air(46, 106, 141, 49, 110, 145);
        // Floors.
        c.fill(31, 99, 122, 49, 99, 145, STEEL).fill(32, 99, 127, 48, 99, 144, FLOOR);
        c.fill(31, 99, 122, 49, 99, 125, UPFLOOR);
        c.fill(31, 104, 126, 49, 104, 139, UPFLOOR).fill(31, 104, 140, 37, 104, 145, UPFLOOR).fill(43, 104, 140, 49, 104, 145, UPFLOOR);

        // Ground walls.
        c.fill(31, 100, 126, 49, 103, 126, PLATE).fill(31, 100, 145, 37, 103, 145, PLATE).fill(43, 100, 145, 49, 103, 145, PLATE);
        c.fill(31, 100, 126, 31, 103, 145, PLATE).fill(49, 100, 126, 49, 103, 145, PLATE);
        // Partitions: the two sides of the hall and the walls between cabins.
        for (int y : new int[]{100, 105}) {
            for (int x : new int[]{37, 43}) c.fill(x, y, 127, x, y + 3, 138, PLATE);
            c.fill(32, y, 132, 36, y + 3, 132, PLATE).fill(44, y, 132, 48, y + 3, 132, PLATE).fill(32, y, 138, 36, y + 3, 138, PLATE);
        }
        c.fill(44, 105, 138, 48, 108, 138, PLATE);
        c.fill(37, 100, 141, 37, 103, 144, PLATE).fill(43, 100, 139, 43, 103, 144, PLATE);
        // Upper walls: the two wings, the spine's front and the stair tower.
        c.fill(31, 105, 126, 31, 108, 138, PLATE).fill(49, 105, 126, 49, 108, 138, PLATE);
        c.fill(31, 105, 126, 49, 108, 126, PLATE);
        c.fill(31, 105, 138, 37, 108, 138, PLATE).fill(43, 105, 138, 49, 108, 138, PLATE);
        c.fill(31, 105, 139, 31, 109, 145, PLATE).fill(31, 105, 145, 37, 109, 145, PLATE).fill(37, 105, 141, 37, 109, 144, PLATE);
        c.fill(31, 109, 138, 36, 109, 138, PLATE);
        c.fill(38, 106, 140, 42, 107, 140, PLATE);
        // Doorways into the cabins and washroom, two high.
        for (int y : new int[]{100, 105}) for (int x : new int[]{37, 43}) for (int z : new int[]{129, 135}) c.air(x, y, z, x, y + 1, z);
        // From the stair's gallery to the upper hall.
        c.air(37, 105, 139, 37, 107, 140);

        // Roofs: two raised wings, a low spine, the stair tower higher again.
        for (int x0 : new int[]{31, 43}) c.fill(x0, 109, 126, x0 + 6, 109, 138, PLATE);
        c.fill(38, 108, 126, 42, 108, 140, PLATE).fill(37, 108, 139, 37, 108, 140, PLATE);
        c.fill(31, 110, 138, 36, 110, 145, DSLAB).fill(32, 110, 139, 35, 110, 144, PLATE);
        c.fill(38, 106, 126, 42, 107, 126, PLATE);
    }

    // ---------------------------------------------------------------- outside

    private static void outside(Builder b, Kit c) {
        // Plinth and the orange band at the upper floor.
        for (int x = 31; x <= 49; x++) for (int z : new int[]{126, 145}) {
            if (z == 145 && x > 37 && x < 43) continue;
            c.set(x, 100, z, z == 126 ? PLATE : STEEL).set(x, 104, z, ORANGE);
        }
        for (int z = 126; z <= 145; z++) for (int x : new int[]{31, 49}) c.set(x, 100, z, z == 126 ? PLATE : STEEL).set(x, 104, z, ORANGE);
        // Corner posts and ribs.
        for (int x : new int[]{31, 37, 43, 49}) c.fill(x, 100, 126, x, 109, 126, ORANGE);
        for (int x : new int[]{31, 49}) for (int z : new int[]{132, 138}) c.fill(x, 100, z, x, 109, z, ORANGE);
        c.fill(31, 100, 145, 31, 109, 145, ORANGE).fill(37, 100, 145, 37, 109, 145, ORANGE).fill(49, 100, 145, 49, 104, 145, ORANGE).fill(43, 100, 145, 43, 104, 145, ORANGE);
        // Windows: every cabin has one, two high and two or three wide.
        for (int y : new int[]{101, 106}) {
            for (int x : new int[]{31, 49}) for (int z : new int[]{128, 134}) c.fill(x, y, z, x, y + 1, z + 2, GLASS);
            c.fill(34, y, 126, 35, y + 1, 126, GLASS).fill(45, y, 126, 46, y + 1, 126, GLASS);
        }
        c.fill(39, 105, 126, 41, 107, 126, GLASS);
        c.fill(49, 101, 141, 49, 102, 142, GLASS).fill(31, 106, 141, 31, 107, 142, GLASS);
        c.fill(33, 101, 145, 34, 102, 145, GLASS).fill(33, 106, 145, 34, 107, 145, GLASS).fill(45, 101, 145, 46, 102, 145, GLASS);
        // The front door, three wide, and its frame.
        c.air(39, 100, 126, 41, 102, 126).fill(38, 100, 126, 38, 103, 126, ORANGE).fill(42, 100, 126, 42, 103, 126, ORANGE).fill(39, 103, 126, 41, 103, 126, ORANGE);

        // Roof edges: sloped shoulders outward, a dark rim, orange at the corners.
        for (int z = 127; z <= 137; z++) {
            c.set(31, 109, z, "allclear:hull_plate_dark_slope[facing=east,half=bottom]|minecraft:gray_concrete");
            c.set(49, 109, z, "allclear:hull_plate_dark_slope[facing=west,half=bottom]|minecraft:gray_concrete");
        }
        for (int x = 32; x <= 48; x++) if (x <= 37 || x >= 43) c.set(x, 110, 126, DSLAB);
        for (int x : new int[]{37, 43}) c.fill(x, 110, 127, x, 110, 137, DSLAB);
        for (int x : new int[]{31, 37, 43, 49}) c.set(x, 109, 126, ORANGE).set(x, 109, 138, ORANGE);
        // Wing plant: vents, a pipe run, a hatch, a lamp.
        ControlTower.roofVent(Kit.at(b, 33, 110, 128, Direction.SOUTH));
        ControlTower.roofHatch(Kit.at(b, 33, 110, 134, Direction.SOUTH));
        ControlTower.roofVent(Kit.at(b, 45, 110, 134, Direction.SOUTH));
        ControlTower.roofPipes(Kit.at(b, 45, 110, 129, Direction.SOUTH), 3);
        c.set(35, 110, 136, IRON).set(35, 111, 136, "minecraft:lantern").set(47, 110, 131, IRON).set(47, 111, 131, "minecraft:lantern");
        // The spine's roof: a skylight down the middle and two vents.
        for (int z = 129; z <= 135; z += 2) c.set(40, 108, z, GLASS);
        c.set(39, 109, 127, VENT).set(41, 109, 138, VENT);
        // The tower's cap.
        c.set(33, 111, 141, VENT).set(33, 111, 142, VENT).set(35, 111, 143, IRON).set(35, 112, 143, "minecraft:lightning_rod");
        // The low roof at the back east: a rim, a water tank, its pipe and a lamp.
        for (int x = 44; x <= 49; x++) c.set(x, 105, 145, DSLAB);
        c.fill(49, 105, 139, 49, 105, 144, DSLAB).set(49, 105, 145, ORANGE);
        c.fill(46, 105, 141, 47, 106, 143, "create:fluid_tank|minecraft:copper_block").set(46, 107, 142, VENT);
        c.fill(46, 105, 139, 46, 105, 140, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars");
        c.set(44, 105, 143, VENT).set(48, 105, 144, "minecraft:lantern");
    }

    // ---------------------------------------------------------------- the porch

    private static void porch(Builder b, Kit c) {
        // The deep roof, its orange posts and its edge.
        c.fill(31, 104, 122, 49, 104, 125, PLATE).fill(31, 104, 122, 49, 104, 122, ORANGE);
        for (int x : new int[]{31, 49}) c.fill(x, 100, 122, x, 103, 122, ORANGE);
        for (int x : new int[]{37, 43}) c.fill(x, 100, 122, x, 103, 122, "create:metal_girder[axis=y]|minecraft:iron_bars");
        for (int x : new int[]{31, 49}) c.fill(x, 104, 123, x, 104, 125, ORANGE);
        for (int x = 31; x <= 49; x++) c.set(x, 105, 122, DSLAB);
        for (int x : new int[]{31, 49}) c.set(x, 105, 122, ORANGE);
        c.fill(40, 99, 122, 40, 99, 125, ORANGE);
        // Seven chairs facing the valley, no two alike. Gudrun's is pulled out.
        String[][] seats = {{"32", "123", "white", ""}, {"34", "124", "red", ""}, {"36", "124", "brown", ",left_arm=true,right_arm=true"}, {"38", "124", "purple", ""},
                {"44", "124", "yellow", ",left_arm=true"}, {"46", "124", "light_blue", ""}, {"48", "124", "pink", ",right_arm=true"}};
        for (String[] s : seats) c.set(Integer.parseInt(s[0]), 100, Integer.parseInt(s[1]), "bits_n_bobs:" + s[2] + "_chair[facing=north" + s[3] + "]|allclear:hull_plate_dark_slab");
        // How each is worn: a blanket, a cushion, a thing left beside it.
        thing(b, 33, 100, 124, Direction.UP, "minecraft:arrow", 3, "A sharp pencil");
        c.set(34, 100, 125, "minecraft:red_carpet").set(36, 100, 125, "minecraft:brown_carpet").set(38, 100, 125, "minecraft:potted_poppy");
        thing(b, 43, 100, 125, Direction.UP, "minecraft:yellow_wool", 0, "Wool, and a sock that is not finished");
        c.set(46, 100, 125, "minecraft:light_blue_carpet").set(48, 100, 125, "minecraft:pink_carpet");
        // Two low tables and their cups.
        for (int x : new int[]{35, 45}) {
            c.set(x, 100, 124, DTOP);
            thing(b, x, 101, 124, Direction.UP, "farmersdelight:hot_cocoa", 2, "A cup");
        }
        thing(b, 47, 100, 124, Direction.UP, "minecraft:bowl", 0, "A cup, handle left");
        c.set(31, 100, 125, "minecraft:potted_fern").set(49, 100, 125, "minecraft:potted_spruce_sapling");
        // Each chair has its own warm light, day and night: a strip over it and one in the pale skirting behind.
        for (String[] s : seats) {
            int x = Integer.parseInt(s[0]);
            c.set(x, 103, 124, WARM + "[facing=down,across=true]").set(x, 100, 126, WARM + "[facing=north,across=true]");
        }
        // Lamps that stay lit, under the roof.
        for (int x : new int[]{33, 37, 43, 47}) c.set(x, 103, 123, LANTERN);
        // The porch lamp: one lever on its own low post, yellow floor beside it.
        c.set(42, 100, 124, STEEL).set(42, 99, 124, "minecraft:yellow_concrete").set(41, 99, 124, "minecraft:yellow_concrete");
        c.set(42, 101, 124, "minecraft:lever[face=floor,facing=north]").works(42, 101, 124, "T8:porch", How.FLIP);
        sign(c, 42, 100, 125, "south", "PULL THE LEVER/PORCH LAMP", true);
        String off = "createdeco:yellow_industrial_iron_lamp[facing=down,lit=false,inverted=false]|minecraft:redstone_lamp[lit=false]",
                on = "createdeco:yellow_industrial_iron_lamp[facing=down,lit=true,inverted=true]|minecraft:ochre_froglight";
        for (int x : new int[]{35, 40, 45}) c.shows(x, 103, 124, "T8:porch", off, on);
        c.fill(42, 100, 123, 42, 101, 123, BARS).shows(42, 102, 123, "T8:porch", "createdeco:yellow_industrial_iron_lamp[facing=up,lit=false,inverted=false]|minecraft:redstone_lamp[lit=false]",
                "createdeco:yellow_industrial_iron_lamp[facing=up,lit=true,inverted=true]|minecraft:ochre_froglight");
        sign(c, 43, 101, 125, "north", "LEAVE IT ON/SOMEONE MAY/BE LATE/G.A.", false);
        // The name, over the porch and again by the door.
        sign(c, 40, 104, 121, "north", "LIVING/QUARTERS", true);
        sign(c, 40, 103, 125, "north", "LIVING QUARTERS/SEVEN CABINS", true);
        for (int x : new int[]{38, 42}) c.set(x, 102, 125, "supplementaries:sconce_wall[facing=north,lit=true]|minecraft:wall_torch[facing=north]");
    }

    // ---------------------------------------------------------------- the stair

    private static void stairs(Builder b, Kit c) {
        c.air(32, 104, 139, 34, 104, 144);
        // Flight one, west, beside cabin 2's wall.
        for (int i = 0; i < 3; i++) {
            int x = 35 - i;
            if (i > 0) c.fill(x, 100, 139, x, 99 + i, 140, PLATE);
            c.fill(x, 100 + i, 139, x, 100 + i, 140, STAIR + "[facing=west,half=bottom]|minecraft:quartz_stairs[facing=west]");
        }
        // The landing, and flight two back east along the outer wall.
        c.fill(32, 100, 139, 32, 102, 144, PLATE);
        for (int i = 0; i < 2; i++) {
            int x = 33 + i;
            c.fill(x, 100, 143, x, 102 + i, 144, PLATE).fill(x, 103 + i, 143, x, 103 + i, 144, STAIR + "[facing=east,half=bottom]|minecraft:quartz_stairs[facing=east]");
        }
        c.fill(35, 100, 143, 35, 103, 144, PLATE);
        // The wall between the flights is the guard rail of both.
        c.fill(33, 100, 141, 35, 104, 142, PLATE).fill(33, 105, 141, 35, 105, 142, DSLAB);
        c.fill(35, 105, 139, 35, 105, 140, BARS).set(34, 102, 141, GLOW + "[facing=north,across=true]").set(34, 104, 142, GLOW + "[facing=south,across=true]");
        // Under the gallery: the broom and mop.
        Props.draw("sweeping", Kit.at(b, 36, 100, 144, Direction.NORTH), 1);
        // Lamps in the tower.
        for (int[] l : new int[][]{{33, 139}, {33, 143}, {36, 141}}) c.fill(l[0], 108, l[1], l[0], 109, l[1], CHAIN).set(l[0], 107, l[1], LANTERN);
        c.set(36, 103, 142, LANTERN).set(36, 103, 139, LANTERN);
        c.fill(36, 109, 139, 36, 109, 144, ORANGE).fill(32, 109, 141, 35, 109, 141, ORANGE);
        // A map and a rota where the stair arrives.
        thing(b, 34, 107, 144, Direction.NORTH, "minecraft:filled_map", 0, "The mountain, drawn from memory");
        thing(b, 32, 105, 140, Direction.EAST, "minecraft:paper", 0, "A stair rota, every box ticked");
        sign(c, 36, 101, 144, "north", "STAIR/CABINS 4 TO 7", true);
    }

    // ---------------------------------------------------------------- the cabins

    /** A cabin 5 by 5: u runs from its window wall to its door, w from north to south. */
    private static final class Cabin {
        final Builder b;
        final Kit c;
        final boolean west;
        final int y, z;
        final String dye;
        final String out;

        Cabin(Builder b, Kit c, boolean west, int y, int z, String dye) {
            this.b = b;
            this.c = c;
            this.west = west;
            this.y = y;
            this.z = z;
            this.dye = dye;
            out = west ? "west" : "east";
        }

        int x(int u) { return west ? 32 + u : 48 - u; }

        Cabin set(int u, int v, int w, String s) {
            c.set(x(u), y + v, z + w, s);
            return this;
        }

        void thing(int u, int v, int w, Direction side, String item, int spin, String name) { LivingQuarters.thing(b, x(u), y + v, z + w, side, item, spin, name); }

        /** On the south wall, facing north. */
        void pin(int u, int v, String item, String name) { thing(u, v, 4, Direction.NORTH, item, 0, name); }

        void note(int u, int v, int w, String facing, String text) { sign(c, x(u), y + v, z + w, facing, text, false); }

        void drawer(int u, int w, int kinds, String... items) { Works.drawer(Kit.at(b, x(u), y, z + w, Direction.SOUTH), kinds, false, items); }

        void sconce() { set(0, 2, 0, SCONCE); }

        /** Bed, coloured walls and cloth, rug, lamp, name plate and banner outside the door. */
        void basics(int number, String name, boolean wide) {
            String wool = "minecraft:" + dye + "_wool";
            int wallIn = west ? 37 : 43, far = z == 127 ? 126 : 138;
            boolean bare = number == 1;
            if (!bare) for (int u = 1; u <= 3; u++) for (int w = 1; w <= 3; w++) set(u, 0, w, "minecraft:" + dye + "_carpet");
            for (int w = 0; w < (wide ? 2 : 1); w++) set(0, 0, w, "minecraft:" + dye + "_bed[facing=" + out + ",part=head]").set(1, 0, w, "minecraft:" + dye + "_bed[facing=" + out + ",part=foot]");
            for (int w = 0; w < 5; w++) {
                c.set(wallIn, y + 3, z + w, wool);
                if (!bare) {
                    c.set(wallIn, y + 2, z + w, wool);
                    if (w != 2) c.set(wallIn, y + 1, z + w, wool);
                }
            }
            if (far != 126 || y != 100) for (int u = 0; u < 5; u++) c.set(x(u), y, far, STEEL);
            for (int w = 0; w < 5; w++) if (w != 2) c.set(wallIn, y, z + w, STEEL);
            c.set(wallIn, y + 2, z + 2, wool);
            if (bare) {
                for (int u = 1; u <= 3; u++) set(u, 0, 2, "minecraft:" + dye + "_carpet");
                set(2, 0, 1, "minecraft:" + dye + "_carpet");
            }
            set(2, 3, 2, LANTERN);
            // Outside: the number and the name, and a banner in the cabin's colour.
            int hx = west ? 38 : 42;
            String face = west ? "east" : "west";
            sign(c, hx, y + 1, z + 3, face, "CABIN " + number + "/" + name, true);
            c.set(hx, y + 2, z + 1, "minecraft:" + dye + "_wall_banner[facing=" + face + "]");
        }

        void desk() { for (int u = 0; u <= 2; u++) set(u, 0, 4, TOP); }

        void chair() { set(1, 0, 3, "bits_n_bobs:" + dye + "_chair[facing=south]|allclear:hull_plate_dark_slab"); }
    }

    /** 1: white and bare. Pencils in a row, a clock that is right, a lever handle for a doorstop. */
    private static void gudrun(Cabin k) {
        k.basics(1, "GUDRUN", false);
        k.desk();
        k.chair();
        for (int u = 0; u <= 2; u++) k.thing(u, 1, 4, Direction.UP, "minecraft:arrow", 5, "A sharp pencil");
        k.pin(1, 2, "minecraft:clock", "A clock that is right");
        k.pin(3, 1, "minecraft:paper", "The shift list, ticked, then the ticks checked");
        k.drawer(4, 0, 1, "minecraft:paper*12");
        k.set(3, 0, 0, DTOP).set(3, 1, 0, "minecraft:potted_white_tulip");
        k.sconce();
        k.thing(4, 0, 3, Direction.UP, "minecraft:lever", 2, "A lever handle, used as a doorstop");
        k.note(4, 1, 4, "north", "DOOR STOP/A LEVER HANDLE");
    }

    /** 2: a red blanket, hanging pans, an empty nail for the good spoon, a soup on the back of a drawing. */
    private static void tibor(Cabin k) {
        k.basics(2, "TIBOR", false);
        k.desk();
        k.chair();
        k.thing(1, 1, 4, Direction.UP, "minecraft:filled_map", 0, "A soup recipe, on the back of the First Loop drawing");
        k.thing(0, 1, 4, Direction.UP, "minecraft:bowl", 0, "A bowl");
        k.set(2, 1, 4, "farmersdelight:cooking_pot[facing=north]|minecraft:cauldron");
        k.pin(0, 2, "farmersdelight:skillet|minecraft:bowl", "A pan");
        k.pin(1, 2, "minecraft:bucket", "A pan");
        k.pin(3, 2, "farmersdelight:skillet|minecraft:bowl", "A pan");
        k.note(2, 2, 4, "north", "SOUP/OVER: FIRST/LOOP");
        k.set(3, 0, 0, "farmersdelight:onion_crate|minecraft:hay_block").set(3, 1, 0, "minecraft:potted_dandelion");
        k.drawer(4, 0, 2, "minecraft:bread*5", "minecraft:potato*9");
        k.set(3, 0, 4, "farmersdelight:rice_bag|minecraft:hay_block");
        k.set(4, 1, 4, "minecraft:tripwire_hook[facing=north]");
        k.note(4, 2, 4, "north", "THE GOOD SPOON");
        k.sconce();
    }

    /** 3: brown and crowded. A drill core for a night lamp, a small second bed, pebbles on every edge, a dog's blanket. */
    private static void ioan(Cabin k) {
        k.basics(3, "I. PRYS", false);
        // Cadi's bed: a child's, with a white pillow and a pink blanket, and room beside her father's.
        k.set(0, 0, 2, "minecraft:quartz_slab[type=bottom]").set(1, 0, 2, "create:pink_table_cloth|minecraft:pink_carpet");
        k.set(2, 0, 0, "minecraft:polished_basalt[axis=y]").set(2, 1, 0, "minecraft:lantern");
        k.note(2, 2, 0, "south", "A DRILL CORE/NIGHT LAMP");
        k.desk();
        k.chair();
        k.drawer(4, 0, 4, "minecraft:flint*7", "minecraft:paper*9", "minecraft:clay_ball*3", "minecraft:amethyst_shard*2");
        k.thing(4, 1, 0, Direction.UP, "minecraft:flint", 2, "A pebble");
        k.thing(0, 1, 4, Direction.UP, "minecraft:flint", 5, "A pebble");
        k.set(1, 1, 4, "supplementaries:book_pile[books=3]|minecraft:candle");
        k.thing(2, 1, 4, Direction.UP, "minecraft:quartz", 1, "A pebble");
        k.pin(0, 2, "minecraft:raw_copper", "A pebble with a long label, crossed out");
        k.pin(1, 2, "minecraft:raw_iron", "A pebble");
        k.pin(2, 2, "minecraft:paper", "A child's drawing of the mountain, orange");
        k.set(3, 0, 4, "supplementaries:sack|minecraft:brown_wool").set(3, 1, 4, "minecraft:flower_pot");
        k.set(4, 0, 4, "minecraft:brown_carpet");
        k.thing(4, 0, 3, Direction.UP, "minecraft:bone", 1, "Mot's");
        k.note(4, 1, 4, "north", "THE DOG'S/BLANKET");
    }

    /** 4: purple, full of plants. The red flower from the Grow Room, and a paper bird on a thread. */
    private static void lupe(Cabin k) {
        k.basics(4, "LUPE", false);
        k.desk();
        k.chair();
        k.set(0, 1, 4, "minecraft:potted_fern").set(1, 1, 4, "minecraft:white_candle[candles=4]").set(2, 1, 4, "minecraft:potted_azalea_bush");
        k.set(4, 0, 4, "minecraft:quartz_pillar").set(4, 1, 4, "minecraft:potted_poppy");
        k.note(4, 2, 4, "north", "THE RED FLOWER");
        // The medic: her white case, rolled bandages on the desk and her bottles.
        k.set(3, 0, 4, "minecraft:white_shulker_box[facing=up]");
        k.note(3, 1, 4, "north", "BANDAGES/TEA/PATIENCE");
        k.set(4, 0, 3, "minecraft:brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=true]");
        k.set(3, 0, 0, "minecraft:potted_azalea_bush").set(2, 0, 0, TOP).set(2, 1, 0, "minecraft:potted_allium");
        k.set(0, 3, 2, "minecraft:azalea_leaves[persistent=true]").set(0, 3, 3, "minecraft:flowering_azalea_leaves[persistent=true]").set(0, 3, 4, "minecraft:flowering_azalea_leaves[persistent=true]");
        k.set(3, 3, 1, CHAIN);
        k.thing(3, 2, 1, Direction.DOWN, "minecraft:paper", 1, "A paper bird on a thread");
        k.drawer(4, 0, 2, "minecraft:paper*8", "minecraft:wheat_seeds*6");
        k.pin(1, 2, "minecraft:paper", "How are you? Asked in round letters");
        k.pin(2, 2, "minecraft:poppy", "A pressed flower");
        k.sconce();
    }

    /** 5: yellow, a wide bed, wool everywhere, a whale book and Dumpling, pulling left. */
    private static void sefa(Cabin k) {
        k.basics(5, "SEFA", true);
        k.desk();
        // Dumpling, carved: a little drill lying crooked on the desk.
        k.set(1, 1, 4, "create:mechanical_drill[facing=west]|minecraft:yellow_carpet");
        k.note(1, 2, 4, "north", "DUMPLING/PULLS LEFT");
        k.set(2, 1, 4, "supplementaries:book_pile[books=1]|minecraft:candle");
        k.pin(3, 2, "minecraft:book", "Sefa's book about whales");
        k.note(3, 1, 4, "north", "WHALE BOOK");
        k.set(3, 0, 3, "bits_n_bobs:yellow_chair[facing=west]|allclear:hull_plate_dark_slab");
        k.set(3, 0, 4, "minecraft:yellow_wool").set(4, 0, 4, "minecraft:white_wool").set(4, 1, 4, "minecraft:yellow_wool");
        k.set(0, 0, 3, "minecraft:yellow_wool").set(0, 1, 3, "minecraft:white_carpet").set(3, 0, 0, "minecraft:orange_wool").set(3, 1, 0, "minecraft:yellow_carpet");
        k.pin(4, 2, "minecraft:lead", "A knot in yellow cord");
        k.thing(3, 2, 0, Direction.SOUTH, "minecraft:string", 0, "Yarn, in a knot");
        k.set(1, 2, 0, SCONCE);
        k.drawer(4, 0, 2, "minecraft:yellow_wool*6", "minecraft:string*11");
    }

    /** 6: light blue. Shelves by height, nine teas in order, yellow arrow paint and a washed brush. */
    private static void pranab(Cabin k) {
        k.basics(6, "P.G.", false);
        for (int u = 0; u <= 2; u++) for (int v = 0; v <= 2 - u; v++)
            k.set(u, v, 4, v == 2 - u ? "supplementaries:jar[facing=north]|minecraft:decorated_pot" : IRON);
        int n = 1;
        for (int v = 3; v >= 1; v--) for (int u = 3; u <= 4; u++) k.pin(u, v, "minecraft:paper", "Tea " + n++);
        for (int u = 0; u <= 2; u++) k.pin(u, 3, "minecraft:paper", "Tea " + n++);
        k.set(3, 0, 4, TOP).set(4, 0, 4, TOP);
        k.set(2, 0, 0, TOP).set(3, 0, 0, TOP);
        k.thing(2, 1, 0, Direction.UP, "minecraft:yellow_dye", 0, "A tin of yellow arrow paint");
        k.thing(3, 1, 0, Direction.UP, "minecraft:brush", 2, "The brush, washed");
        k.note(2, 2, 0, "south", "ARROW PAINT/BRUSH WASHED");
        k.thing(4, 1, 2, Direction.WEST, "minecraft:flower_pot", 6, "A mug, handle turned left");
        k.note(3, 2, 0, "south", "TEAS/1 TO 9");
        k.drawer(4, 0, 1, "minecraft:dried_kelp*9");
        k.chair();
        k.sconce();
    }

    /** 7: pink sheets, wires, a drawing of a purple coat, and a wall clock with no works. */
    private static void jun(Cabin k) {
        k.basics(7, "JUN", false);
        k.desk();
        k.chair();
        k.thing(0, 1, 4, Direction.UP, "create:cogwheel|minecraft:iron_nugget", 0, "One tiny gear");
        k.thing(1, 1, 4, Direction.UP, "minecraft:comparator", 1, "something that did not need mending");
        k.thing(2, 1, 4, Direction.UP, "minecraft:redstone", 3, "wire");
        // Wires along the ceiling and down the corner.
        for (int u = 0; u <= 4; u++) k.set(u, 3, 4, "minecraft:chain[axis=x]");
        for (int w = 1; w <= 3; w++) k.set(0, 3, w, "minecraft:chain[axis=z]");
        k.set(4, 2, 4, CHAIN).set(4, 1, 4, CHAIN).set(4, 0, 4, "create:andesite_alloy_block|minecraft:iron_block");
        // The clock, with no works in it.
        k.set(1, 2, 4, "create:cuckoo_clock[facing=north]|minecraft:iron_trapdoor[facing=north,open=true]");
        k.note(2, 2, 4, "north", "WALL CLOCK/NO WORKS");
        coat(k.c, k.x(3), k.y + 2, k.z + 4);
        k.note(3, 1, 4, "north", "A PURPLE COAT");
        k.drawer(4, 0, 4, "minecraft:copper_ingot*3", "minecraft:redstone*8", "minecraft:iron_nugget*12", "minecraft:string*2");
        k.set(3, 0, 0, TOP).set(3, 1, 0, "minecraft:lightning_rod[facing=up]");
        k.sconce();
    }

    /** Jun's drawing of Lupe's coat. */
    private static void coat(Kit c, int x, int y, int z) {
        String[] rows = {"................", "................", ".....pp..pp.....", "....pppwwppp....", "...pppppppppp...", "..ppppppypppp...", "..pp.ppppppp.pp.", "..pp.pppypp..pp.",
                "..pp.ppppppp.pp.", ".....pppypp.....", ".....ppppppp....", "....pppppppp....", "....ppppwpppp...", "...ppppp.ppppp..", "................", "................"};
        long[] dots = new long[16];
        for (int v = 0; v < 16; v++) for (int u = 0; u < 16; u++)
            dots[u] |= (long) switch (rows[v].charAt(u)) { case 'p' -> 10; case 'w' -> 1; case 'y' -> 4; default -> 0; } << 4 * v;
        c.set(x, y, z, "supplementaries:blackboard[facing=north]|minecraft:purple_concrete").data(x, y, z, t -> {
            t.putLongArray("Pixels", dots);
            t.putBoolean("Waxed", true);
        });
    }

    // ---------------------------------------------------------------- washroom and laundry

    private static void washroom(Builder b, Kit c) {
        c.fill(44, 99, 133, 48, 99, 144, "minecraft:quartz_bricks").fill(46, 99, 134, 46, 99, 143, UPFLOOR);
        c.set(44, 100, 138, IRON).set(44, 101, 138, "minecraft:potted_fern");
        // Basins along the window wall.
        for (int z = 133; z <= 136; z++) {
            c.set(48, 100, z, "minecraft:water_cauldron[level=" + (z == 134 ? 1 : 2) + "]");
            c.set(48, 101, z, "supplementaries:faucet[facing=west]|minecraft:tripwire_hook[facing=west]");
        }
        c.set(48, 103, 135, WARM + "[facing=west,across=true]");
        sign(c, 44, 102, 136, "east", "WASHROOM", true);
        thing(b, 47, 100, 133, Direction.UP, "minecraft:white_carpet", 0, "A towel");
        Props.draw("shower", Kit.at(b, 44, 100, 133, Direction.SOUTH), 2);
        // The stove, its pot and the hood.
        c.set(48, 100, 138, "farmersdelight:stove[facing=west,lit=true]|minecraft:smoker[facing=west,lit=true]").set(48, 101, 138, "farmersdelight:cooking_pot[facing=west]|minecraft:cauldron");
        c.set(48, 103, 138, "minecraft:waxed_cut_copper").set(48, 100, 137, IRON).set(48, 100, 139, IRON).set(48, 101, 139, "supplementaries:soap_block|minecraft:pink_wool");
        thing(b, 48, 101, 137, Direction.UP, "minecraft:honey_bottle", 0, "Soap, Lupe's");
        // Tub and baskets.
        c.set(44, 100, 143, "minecraft:water_cauldron[level=3]").set(44, 100, 142, "minecraft:white_wool").set(44, 100, 144, "supplementaries:sack|minecraft:brown_wool").set(44, 101, 144, "minecraft:white_carpet");
        // The line, and the washing in seven colours.
        c.fill(44, 103, 141, 48, 103, 141, "minecraft:chain[axis=x]");
        int[] cloth = {0xE8E4DA, 0xB03A2E, 0x6E4B2A, 0x7D3C98, 0xF1C40F};
        for (int i = 0; i < 5; i++) Kit.at(b, 44 + i, 102, 141, Direction.NORTH).worn(0, 0, 0, 0.0, cloth[i], "minecraft:leather_chestplate");
        String[] dyes = {"white", "red", "brown", "purple", "yellow"};
        for (int i = 0; i < 5; i++) c.set(44 + i, 102, 144, "minecraft:" + dyes[i] + "_wall_banner[facing=north]");
        c.set(48, 102, 143, "minecraft:light_blue_wall_banner[facing=west]").set(48, 102, 140, "minecraft:pink_wall_banner[facing=west]");
        // Lamps and pipes.
        for (int z : new int[]{135, 139, 143}) c.set(46, 103, z, LANTERN);
        for (int z : new int[]{137, 142}) c.fill(44, 103, z, 48, 103, z, "create:fluid_pipe[east=true,west=true,north=false,south=false,up=false,down=false]|minecraft:lightning_rod[facing=east]");
        sign(c, 44, 101, 140, "east", "LAUNDRY/WHITES APART/TIBOR", false);
    }

    // ---------------------------------------------------------------- the halls

    private static void hall(Builder b, Kit c) {
        // One pale floor with an orange line from the door to the lift.
        c.fill(40, 99, 126, 40, 99, 138, ORANGE);
        // Orange-footed beams, lanterns between, and posts down the walls.
        for (int z : new int[]{128, 131, 134, 137}) c.fill(39, 103, z, 41, 103, z, TOP).set(38, 103, z, ORANGE).set(42, 103, z, ORANGE);
        for (int z : new int[]{130, 133, 136}) c.set(40, 103, z, LANTERN);
        for (int z : new int[]{127, 133, 138}) for (int x : new int[]{38, 42}) c.fill(x, 100, z, x, 102, z, ORANGE);
        // Boots, coats and a green thing by the door and between the doors.
        c.set(38, 100, 128, "minecraft:potted_flowering_azalea_bush").set(42, 100, 128, "supplementaries:sack|minecraft:brown_wool");
        thing(b, 38, 100, 131, Direction.UP, "minecraft:leather_boots", 0, "Boots");
        thing(b, 38, 100, 132, Direction.UP, "minecraft:leather_boots", 1, "Boots");
        c.set(42, 100, 131, DTOP).set(42, 100, 132, DTOP);
        c.set(42, 101, 131, "allclear:short_range_radio[facing=west]|minecraft:note_block").set(42, 101, 132, "minecraft:potted_red_tulip");
        thing(b, 38, 101, 136, Direction.EAST, "minecraft:paper", 1, "Supper at seven. All of you. T.");
        thing(b, 42, 101, 137, Direction.WEST, "minecraft:filled_map", 0, "The valley, from the porch");
        c.set(38, 100, 137, "minecraft:potted_fern");
        sign(c, 40, 103, 127, "south", "LIFT/LIVING/QUARTERS", true);
        sign(c, 37, 102, 140, "north", "STAIR/THIS WAY", true);
    }

    private static void upperHall(Builder b, Kit c) {
        c.fill(40, 104, 127, 40, 104, 139, ORANGE);
        for (int z : new int[]{128, 132, 136}) c.fill(39, 107, z, 41, 107, z, TOP).set(38, 107, z, ORANGE).set(42, 107, z, ORANGE);
        for (int z : new int[]{130, 134, 138}) c.set(39, 107, z, LANTERN).set(41, 107, z, LANTERN);
        // A seat under the front window, looking at the valley.
        c.set(39, 105, 127, "create:orange_seat").set(40, 105, 127, "create:orange_seat").set(41, 105, 127, "create:white_seat");
        c.set(38, 105, 127, "minecraft:potted_azalea_bush").set(42, 105, 127, "minecraft:potted_cornflower");
        // Books and games between the doors.
        c.set(38, 105, 131, "minecraft:chiseled_bookshelf[facing=east,slot_0_occupied=true,slot_3_occupied=true,slot_4_occupied=true]").set(38, 105, 132, "minecraft:chiseled_bookshelf[facing=east,slot_1_occupied=true,slot_2_occupied=true]");
        c.set(38, 106, 131, "supplementaries:globe_sepia[facing=east]|minecraft:flower_pot").set(38, 106, 132, "supplementaries:book_pile[books=2]|minecraft:candle");
        c.set(42, 105, 131, DTOP).set(42, 105, 132, DTOP).set(42, 106, 131, "minecraft:potted_oxeye_daisy");
        thing(b, 42, 106, 132, Direction.UP, "minecraft:paper", 3, "A list of who owes whom a sock");
        c.set(38, 105, 137, "minecraft:potted_flowering_azalea_bush").set(42, 105, 137, "minecraft:potted_fern");
        thing(b, 38, 106, 134, Direction.EAST, "minecraft:paper", 1, "1. Sleep. 2. Tea. 3. Bed. P.G.");
        thing(b, 42, 106, 134, Direction.WEST, "minecraft:map", 0, "A small drawing of a bird");
        sign(c, 38, 106, 138, "east", "STAIR DOWN", true);
    }

    // ---------------------------------------------------------------- things

    private static void sign(Kit c, int x, int y, int z, String facing, String text, boolean printed) {
        String s = printed ? "farmersdelight:black_canvas_wall_sign[facing=" + facing + "]|minecraft:dark_oak_wall_sign[facing=" + facing + "]"
                : "farmersdelight:canvas_wall_sign[facing=" + facing + "]|minecraft:birch_wall_sign[facing=" + facing + "]";
        c.set(x, y, z, s).write(x, y, z, text, printed ? DyeColor.ORANGE : DyeColor.BLACK, printed);
    }

    /** Something lying or hanging there, with a name to be read when looked at. {@code side} is the way it faces. */
    private static void thing(Builder b, int x, int y, int z, Direction side, String item, int spin, String name) {
        var stack = Kit.item(item);
        if (stack.isEmpty() || !b.inChunk(x, y, z)) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        BlockPos w = b.world(x, y, z);
        var f = new ItemFrame(b.level().getLevel(), w, side.getAxis() == Direction.Axis.Y ? side : b.face(side));
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        b.level().addFreshEntity(f);
    }
}

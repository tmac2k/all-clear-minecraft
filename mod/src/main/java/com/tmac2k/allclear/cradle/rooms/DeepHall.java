package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Lights.Lamp;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Rotation;

/**
 * D1, Deep Hall. Its card is in docs/cradle/rooms.md. The Tunneler's parking bay is a half bore in the floor from z 96 to
 * 124, looking north at the rock face and the bore it started. The machine is not drawn here: x 163..177, y -42..-29,
 * z 96..124 is left empty for it. Tools stand west, spares east, the crew bench north-east, the lift landing south.
 *
 * <p>Everything is in the lab's own coordinates, except the wall hands, which look out of their wall.
 */
public final class DeepHall {
    private static final String ON = "D1:lights", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark", IRON = "create:industrial_iron_block",
            BRICK = "createdeco:dusk_bricks|minecraft:deepslate_bricks", POLISHED = "minecraft:polished_deepslate", TILES = "minecraft:deepslate_tiles", WALK = "minecraft:smooth_basalt",
            DRUM = "chipped:metal_barrel[facing=up]", WARM = "allclear:light_strip_warm_white", LAMP = "createdeco:yellow_industrial_iron_lamp", SEAT = "create:orange_seat|allclear:hull_plate_dark_slab";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(170, -36, 95)
            .clear(163, -42, 96, 177, -29, 124, "the Tunneler's parking place")
            .clear(151, -40, 96, 161, -40, 138, "the walk west of the bay").clear(179, -40, 96, 191, -40, 138, "the walk east of the bay")
            .clear(150, -40, 111, 192, -40, 115, "the cross way").clear(162, -40, 125, 178, -40, 138, "the way from the lift")
            .clear(150, -40, 111, 150, -36, 115, "the west door").clear(192, -40, 111, 192, -36, 115, "the east door").clear(168, -40, 139, 172, -36, 139, "the lift door")
            .target("landing", 170, -40, 136).target("rock face", 160, -40, 99).target("crew bench", 185, -40, 104).target("tool wall", 156, -40, 126)
            .target("spares", 184, -40, 126).target("lift lever", 175, -40, 137)
            .allow("create:belt", "offroad:wheel_mount")
            .whole("D1_belt", new Box(148, -41, 108, 163, -37, 110), DeepHall::belt)
            .whole("dumpling", Tunneler.area(), Tunneler::draw).then(Tunneler.SWITCH, Tunneler::turned)
            .view("from-lift", 170, -40, 137, 170, -36, 95).view("bench", 181, -40, 108, 192, -38, 102).view("spares", 182, -40, 128, 192, -38, 122)
            .view("tools", 160, -40, 127, 150, -38, 126);

    private DeepHall() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 4, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state("minecraft:deepslate_bricks"));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        skin(h);
        floor(h);
        ceiling(h);
        walls(h);
        doors(h);
        rockFace(h);
        bay(h);
        masts(b);
        tools(b, h);
        spares(b, h);
        crewBench(b, h);
        landing(b, h);
        yard(b);
        loose(h);
    }

    // ---------------------------------------------------------------- shell

    private static void skin(Kit h) {
        for (int y = -40; y <= -22; y++) {
            String s = y == -40 ? TILES : y >= -28 ? POLISHED : BRICK;
            h.fill(149, y, 96, 149, y, 140, s).fill(193, y, 96, 193, y, 140, s).fill(150, y, 140, 192, y, 140, s);
        }
        h.fill(149, -21, 91, 193, -21, 140, POLISHED);
    }

    private static boolean kept(int x, int z) { return x >= 163 && x <= 177 && z >= 96 && z <= 124; }

    private static void floor(Kit h) {
        for (int x = 150; x <= 192; x++) for (int z = 92; z <= 139; z++) {
            boolean way = z >= 111 && z <= 115 || z >= 127 && z <= 133 || x >= 159 && x <= 162 || x >= 178 && x <= 181;
            String s = way ? WALK : x <= 151 || x >= 191 ? (h.roll(x, -41, z, 3, 3) == 0 ? "minecraft:cobbled_deepslate" : "minecraft:gravel") : TILES;
            if (x >= 155 && x <= 161 || x >= 179 && x <= 185 || z >= 111 && z <= 115) s = "minecraft:polished_andesite";
            if ((z == 110 || z == 116) && (x < 159 || x > 181)) s = ORANGE;
            h.set(x, -41, z, s);
            // Drains along the two walls.
            if (z >= 96 && (x == 151 || x == 191) && z % 5 == 2) h.set(x, -41, z, "minecraft:iron_trapdoor[half=top]").set(x, -42, z, "minecraft:black_concrete");
        }
        // Long lamps let into the floor.
        for (int x : new int[]{155, 160, 180, 186}) for (int z = 101; z <= 137; z += 9) h.set(x, -41, z, WARM + "[facing=up,across=" + (x % 2 == 0) + "]");
    }

    private static boolean isRib(int z) { return z == 100 || z == 108 || z == 116 || z == 124 || z == 132 || z == 139; }

    private static void ceiling(Kit h) {
        int[] beams = {96, 100, 104, 108, 112, 116, 120, 124, 128, 132, 136, 139};
        String[] between = {"createdeco:iron_sheet_metal[axis=x]", "minecraft:polished_deepslate_slab[type=top]", "minecraft:iron_trapdoor[half=top]",
                "allclear:hull_plate_dark_slab[type=top]", "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]", "createdeco:industrial_iron_sheet_metal[axis=x]|minecraft:gray_concrete"};
        int n = 0;
        for (int z : beams) {
            h.fill(150, -22, z, 192, -22, z, isRib(z) ? ORANGE : between[n++ % between.length]);
            if (isRib(z)) for (int x : new int[]{157, 170, 183}) h.set(x, -23, z, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
        }
        // Two air ducts and two pipes, from end to end.
        for (int z = 97; z <= 138; z++) {
            if (z % 4 == 0) continue;
            h.set(153, -22, z, "createdeco:iron_sheet_metal[axis=z]").set(189, -22, z, "createdeco:iron_sheet_metal[axis=z]");
            if (z % 8 == 2) h.set(153, -23, z, "allclear:hull_vent[facing=down]").set(189, -23, z, "allclear:hull_vent[facing=down]");
        }
        h.fill(161, -23, 96, 161, -23, 139, "create:glass_fluid_pipe[axis=z]").fill(179, -23, 96, 179, -23, 139, "create:glass_fluid_pipe[axis=z]");
        // The crane: two rails over the bay on hangers, a bridge, and its hook.
        for (int x : new int[]{166, 174}) {
            h.fill(x, -24, 96, x, -24, 136, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars");
            for (int z : beams) if (z <= 136 && isRib(z)) h.set(x, -23, z, "create:metal_girder[axis=y]|minecraft:iron_bars");
        }
        h.fill(167, -24, 110, 173, -24, 110, "allclear:hull_plate_dark_slab[type=bottom]").set(170, -24, 110, IRON);
        h.fill(170, -26, 110, 170, -25, 110, "minecraft:chain").set(170, -27, 110, "minecraft:grindstone[face=ceiling,facing=south]");
    }

    /** The side walls and the south wall: ribs and risers every four, runs of pipe, duct and cable across them. */
    private static void walls(Kit h) {
        int[] risers = {96, 104, 112, 120, 128, 136};
        for (int[] side : new int[][]{{150, 1}, {192, -1}}) {
            int x = side[0], in = side[1];
            String face = in > 0 ? "east" : "west";
            for (int z = 96; z <= 139; z++) {
                h.set(x, -37, z, "minecraft:polished_deepslate_slab[type=top]").set(x, -34, z, "create:glass_fluid_pipe[axis=z]");
                h.set(x, -31, z, "minecraft:polished_blackstone_slab[type=top]").set(x, -28, z, "createdeco:iron_sheet_metal[axis=z]");
                h.set(x, -25, z, z % 2 == 0 ? "minecraft:chain[axis=z]" : "allclear:hull_plate_dark_slab[type=top]");
                if (z % 6 == 1) h.set(x, -34, z, "create:copper_casing|minecraft:copper_block");
                if (z % 6 == 3) h.set(x, -28, z, "allclear:hull_vent[facing=" + face + "]");
            }
            h.fill(x, -23, 96, x, -23, 139, "minecraft:polished_deepslate_slab[type=bottom]");
            for (int i = 0; i < risers.length; i++) {
                String s = i % 3 == 0 ? "create:glass_fluid_pipe[axis=y]" : i % 3 == 1 ? "create:metal_girder[axis=y]|minecraft:iron_bars" : "minecraft:polished_deepslate_wall";
                h.fill(x, -40, risers[i], x, -26, risers[i], s);
            }
            for (int z = 96; z <= 139; z++) if (isRib(z)) {
                h.fill(x, -40, z, x, -26, z, ORANGE);
                h.fill(x + in, -26, z, x + in, -25, z, ORANGE).fill(x + 2 * in, -25, z, x + 2 * in, -24, z, ORANGE).fill(x + 3 * in, -24, z, x + 3 * in, -23, z, ORANGE);
                h.set(x + in, -40, z, "minecraft:polished_deepslate_stairs[facing=" + (in > 0 ? "west" : "east") + ",half=bottom]");
            }
            for (int z : new int[]{98, 106, 118, 130, 137}) {
                h.set(x, -36, z, LAMP + "[facing=" + face + ",lit=true,inverted=true]|minecraft:ochre_froglight");
                h.set(x, -30, z, "createdeco:decal_" + (z % 4 == 2 ? "electrical" : "warning") + "[face=wall,facing=" + face + "]");
            }
            for (int z : new int[]{102, 122, 134}) h.set(x, -27, z, "amendments:wall_lantern[facing=" + face + ",attachment=wall,lit=true,light_level=15]|minecraft:lantern");
        }
        // The south wall, the same runs the other way.
        for (int x = 151; x <= 191; x++) {
            h.set(x, -37, 139, "minecraft:polished_deepslate_slab[type=top]");
            h.set(x, -34, 139, "create:glass_fluid_pipe[axis=x]").set(x, -31, 139, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
            h.set(x, -28, 139, "createdeco:iron_sheet_metal[axis=x]").set(x, -25, 139, x % 2 == 0 ? "minecraft:chain[axis=x]" : "allclear:hull_plate_dark_slab[type=top]");
        }
        for (int x : new int[]{154, 158, 177, 181, 185, 189}) h.fill(x, -40, 139, x, -23, 139, x % 4 == 2 ? "create:metal_girder[axis=y]|minecraft:iron_bars" : "minecraft:polished_deepslate_wall");
        for (int x : new int[]{163, 170}) h.fill(x, -35, 139, x, -23, 139, ORANGE);
        h.fill(150, -40, 139, 150, -23, 139, ORANGE).fill(192, -40, 139, 192, -23, 139, ORANGE);
        for (int x : new int[]{156, 179, 187}) h.set(x, -36, 139, LAMP + "[facing=north,lit=true,inverted=true]|minecraft:ochre_froglight");
        h.set(183, -30, 139, "factory_blocks:fan_four_on[facing=north]|minecraft:observer[facing=north]").set(152, -30, 139, "allclear:hull_vent[facing=north]");
        paleBand(h);
    }

    /** The three ways in: orange posts, a lintel with its hood and a lamp either side. */
    private static void doors(Kit h) {
        for (int[] side : new int[][]{{150, 1}, {192, -1}}) {
            int x = side[0];
            String face = side[1] > 0 ? "east" : "west";
            h.fill(x, -40, 110, x, -35, 110, ORANGE).fill(x, -40, 116, x, -35, 116, ORANGE);
            h.fill(x, -40, 111, x, -36, 115, "minecraft:air").fill(x, -35, 111, x, -35, 115, ORANGE);
            h.fill(x + side[1], -35, 111, x + side[1], -35, 115, "allclear:hull_plate_dark_slab[type=top]");
            for (int z : new int[]{110, 116}) h.set(x + side[1], -36, z, LAMP + "[facing=" + face + ",lit=true,inverted=true]|minecraft:ochre_froglight");
        }
        h.fill(167, -40, 139, 167, -35, 139, ORANGE).fill(173, -40, 139, 173, -35, 139, ORANGE);
        h.fill(168, -40, 139, 172, -36, 139, "minecraft:air").fill(168, -35, 139, 172, -35, 139, ORANGE);
        for (int x : new int[]{167, 173}) h.set(x, -36, 138, LAMP + "[facing=north,lit=true,inverted=true]|minecraft:ochre_froglight");
        Lights.sign(h.to(170, -35, 138).turned(Rotation.CLOCKWISE_180), "DEEP LIFT");
    }

    // ---------------------------------------------------------------- the rock face

    private static double bore(int x, int y) { return Math.hypot(x - 170, y + 36); }

    private static void rockFace(Kit h) {
        for (int x = 150; x <= 192; x++) for (int y = -43; y <= -22; y++) {
            double d = bore(x, y);
            if (d <= (y <= -41 ? 6.3 : 7.2)) {
                // The started bore: four deep and a block wider than the Tunneler with her side chains. Nothing may stand in it, or she jams.
                h.fill(x, y, 92, x, y, 95, "minecraft:air");
                // Her wheels need the sill at the foot of the cut as it was: take it away and she drops her nose and digs herself in.
                if (y <= -41 && d > 5.3) h.set(x, y, 92, POLISHED).set(x, y, 94, "minecraft:chiseled_deepslate");
                String end = d < 1.2 ? "minecraft:cobbled_deepslate" : d < 2.3 ? "minecraft:tuff" : d < 3.5 ? "minecraft:cobbled_deepslate" : d < 4.5 ? POLISHED : "minecraft:deepslate";
                h.set(x, y, 91, end);
                if (d >= 2.8 && d < 3.8) h.set(x, y, 92, "minecraft:cobbled_deepslate");       // a ring the cutters left
                continue;
            }
            if (y < -40) continue;
            // Rough rock in steps: patches two across, deeper at the foot.
            int hump = 1 + h.roll(x / 2, y / 2, 0, 11, 3) + (y <= -37 ? 1 : 0) + (h.roll(x, y, 0, 12, 4) == 0 ? 1 : 0);
            int deep = d <= 8.2 ? 4 : Math.max(1, Math.min(4, hump));
            for (int z = 92; z < 92 + deep; z++) {
                int k = h.roll(x, y, z, 13, 10);
                h.set(x, y, z, k < 4 ? "minecraft:deepslate" : k < 6 ? "minecraft:tuff" : k < 8 ? "minecraft:cobbled_deepslate" : k < 9 ? "minecraft:smooth_basalt" : "minecraft:deepslate");
            }
            h.set(x, y, 91, "minecraft:deepslate");
        }
        // The collar round the cut: pale dressed stone, painted orange in turns, so the hole reads from the lift.
        for (int x = 161; x <= 179; x++) for (int y = -40; y <= -27; y++) {
            double d = bore(x, y);
            if (d <= 7.2 || d > 8.2) continue;
            boolean paint = (int) Math.floor((Math.atan2(y + 36, x - 170) + Math.PI) * 8 / Math.PI) % 2 == 0;
            h.set(x, y, 95, paint ? "minecraft:orange_concrete" : "minecraft:polished_andesite");
        }
        for (int[] o : new int[][]{{170, -28}, {162, -34}, {178, -34}}) h.fill(o[0], o[1], 92, o[0], o[1], 94, "minecraft:deepslate").set(o[0], o[1], 95, LAMP + "[facing=south,lit=true,inverted=true]|minecraft:ochre_froglight");
        // Cradlite in the face: four uneven clumps, twelve pieces in all, and the orange rock that runs with them.
        int[][] ore = {{181, -31}, {182, -31}, {182, -30}, {183, -32}, {187, -37}, {188, -37}, {188, -36}, {154, -29}, {155, -30}, {153, -30}, {158, -38}, {159, -37}};
        for (int[] o : ore) {
            h.fill(o[0], o[1], 92, o[0], o[1], 94, "minecraft:deepslate").set(o[0], o[1], 95, "allclear:cradlite_ore");
        }
        for (int[] o : new int[][]{{180, -30}, {184, -33}, {186, -37}, {156, -29}, {157, -38}}) h.fill(o[0], o[1], 92, o[0], o[1], 94, "minecraft:granite").set(o[0], o[1], 95, "minecraft:granite");
        for (int[] o : new int[][]{{183, -30}, {189, -35}, {152, -28}}) h.fill(o[0], o[1], 92, o[0], o[1], 94, "minecraft:raw_copper_block").set(o[0], o[1], 95, "minecraft:ochre_froglight");
        // A work lamp stood in the foot of the bore.
        Lights.lamp(h.to(168, -41, 93), Lamp.STAND, 0);
        // Lamps spiked into the rock.
        for (int[] o : new int[][]{{152, -34}, {159, -26}, {170, -27}, {181, -26}, {190, -34}}) {
            h.fill(o[0], o[1], 92, o[0], o[1], 95, "minecraft:deepslate").set(o[0], o[1], 96, LAMP + "[facing=south,lit=true,inverted=true]|minecraft:lantern");
        }
        // Names chalked at the first cut, and the tooth the mountain kept.
        h.fill(161, -39, 92, 161, -38, 95, "minecraft:deepslate");
        Lights.note(h.to(161, -39, 96), "SEFA TIBOR/IOAN RADEK/BRAM");
        h.fill(179, -38, 92, 179, -38, 95, "minecraft:deepslate").lay(179, -38, 96, Direction.SOUTH, "create:mechanical_drill", 1);
        // Fallen stone at its foot.
        String[] rubble = {"minecraft:cobbled_deepslate_slab[type=bottom]", "minecraft:cobbled_deepslate_stairs[facing=north,half=bottom]", "minecraft:cobbled_deepslate_wall", "minecraft:tuff_slab[type=bottom]",
                "minecraft:cobbled_deepslate_stairs[facing=east,half=bottom]", "minecraft:deepslate_brick_slab[type=bottom]"};
        for (int x = 150; x <= 192; x++) for (int z = 96; z <= 98; z++) {
            if (kept(x, z)) continue;
            int k = h.roll(x, -40, z, 17, 10 + (z - 96) * 9);
            if (k < rubble.length) h.set(x, -40, z, rubble[k]);
        }
    }

    // ---------------------------------------------------------------- the parking bay

    private static void bay(Kit h) {
        for (int z = 96; z <= 125; z++) for (int x = 162; x <= 178; x++) for (int y = -43; y <= -41; y++) {
            boolean cut = z <= 124 && bore(x, y) <= 6.3;
            if (cut) h.set(x, y, z, "minecraft:air");
            else if (x >= 166 && x <= 174 && (y < -41 || z == 125 && bore(x, y) <= 6.3)) h.set(x, y, z, z % 4 == 0 ? DARK : BRICK);
        }
        for (int z = 96; z <= 124; z++) {
            // Orange edge lines with a lamp every sixth, and hazard marks outside them.
            String edge = z % 6 == 4 ? "allclear:light_strip_orange[facing=up,across=false]" : "minecraft:orange_concrete";
            h.set(166, -41, z, edge).set(174, -41, z, edge);
            h.set(165, -41, z, z % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete").set(175, -41, z, z % 2 == 0 ? "minecraft:black_concrete" : "minecraft:yellow_concrete");
            if (z >= 111 && z <= 115) continue;                 // open where the cross way comes to look
            String kerb = z % 4 < 2 ? ORANGE : DARK;
            h.set(162, -40, z, kerb).set(178, -40, z, kerb);
        }
        // One chock painted like cheese, so nobody would lose it.
        h.set(179, -40, 104, "minecraft:waxed_cut_copper_stairs[facing=west,half=bottom]");
        // The bay's floor, lit from end to end.
        for (int z = 98; z <= 122; z += 4) h.set(170, -43, z, "allclear:light_strip_orange[facing=up,across=true]");
        // Its south end: two work lamps and whose place it is.
        for (int x : new int[]{163, 177}) Lights.lamp(h.to(x, -40, 125), Lamp.STAND, 0);
        h.set(175, -40, 125, ORANGE);
        Lights.sign(h.to(175, -40, 126), "DUMPLING/PARKS HERE");
        // What she is and that one may get in, on the kerb: nothing of it is hers, so nothing of it weighs on her.
        for (int x : new int[]{162, 178}) h.set(x, -39, 117, ORANGE).set(x, -38, 117, "minecraft:lantern");
        Lights.sign(h.to(162, -39, 118), "CLIMB IN/ONE LEVER/STARTS HER");
        // The driver's log stands in the kerb beside it.
        h.lectern(162, -40, 119, Direction.WEST, Builder.book("Driver's log", "SEFA", "20 MAY\n\nLAST DRIVE. 18.4 TONNES WEIGHED AND IN THE BOOK\n\nNO SHIP YET\n\nGREASED HER ANYWAY\n\nSEFA"));
        Lights.sign(h.to(178, -39, 118), "SHE DRILLS/STRAIGHT INTO/THE ROCK");
        // Where the nose stops.
        h.fill(167, -41, 125, 173, -41, 125, "minecraft:yellow_concrete");
    }

    // ---------------------------------------------------------------- light towers

    private static void masts(Builder b) {
        int[][] at = {{161, 99}, {179, 99}, {161, 122}, {179, 122}};
        for (int i = 0; i < 4; i++) {
            int x = at[i][0], z = at[i][1];
            Kit m = Kit.at(b, x, -40, z, x < 170 ? Direction.EAST : Direction.WEST);   // d is towards the bay
            switch (i) {
                case 0 -> {                                                       // a lattice girder on a plate foot
                    m.set(0, 0, 0, IRON).fill(0, 1, 0, 0, 7, 0, "create:metal_girder[axis=y]|minecraft:iron_bars").set(0, 8, 0, IRON);
                }
                case 1 -> {                                                       // a barred post with collars
                    m.set(0, 0, 0, IRON).fill(0, 1, 0, 0, 7, 0, "createdeco:industrial_iron_bars|minecraft:iron_bars").set(0, 8, 0, DARK);
                    for (int v : new int[]{2, 5}) m.set(0, v, 0, "allclear:hull_plate_dark_slab[type=top]");
                }
                case 2 -> {                                                       // a scaffold with a little deck
                    m.fill(0, 0, 0, 0, 1, 0, IRON).fill(0, 2, 0, 0, 7, 0, "minecraft:polished_blackstone_wall").set(0, 8, 0, IRON);
                    String deck = "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]";
                    m.set(0, 5, 0, IRON).set(1, 5, 0, deck).set(-1, 5, 0, deck);
                }
                default -> {                                                      // a ladder mast
                    m.fill(0, 0, 0, 0, 8, 0, IRON).fill(0, 0, -1, 0, 5, -1, "createdeco:industrial_iron_ladder[facing=north]|minecraft:ladder[facing=north]");
                }
            }
            String back = new String[]{IRON, DARK, ORANGE, "create:copper_casing|minecraft:copper_block"}[i];
            int low = new int[]{4, 5, 7, 6}[i];
            m.set(0, low, 0, back).set(0, 8, 0, back);                            // something solid behind every lamp
            Lights.switched(m.to(0, 8, 1), ON);
            Lights.switched(m.to(0, low, 1), ON);
            m.set(0, 9, 0, "minecraft:lantern");                                  // the marker that stays lit
        }
    }

    // ---------------------------------------------------------------- the tool walls, west

    private static void tools(Builder b, Kit h) {
        // Pegboard behind, between the floor and the pipe.
        h.fill(149, -39, 117, 149, -35, 138, "chipped:pegged_gray_concrete|minecraft:gray_concrete");
        h.fill(150, -40, 117, 150, -36, 138, "minecraft:air");
        // A hand on the west wall: u runs north.
        Kit w = Kit.at(b, 150, -40, 137, Direction.EAST);
        Props.draw("tool-wall", w, 0);                              // z 137..134
        Props.draw("sharpening", w.to(5, 0, 0), 0);                 // the grinding bench, z 132..130
        Props.draw("parts-bins", w.to(9, 0, 0), 1);                 // z 128..126
        Props.draw("spares-rack", w.to(13, 0, 0), 0);               // z 124..122
        Props.draw("tool-wall", w.to(17, 0, 0).mirrored(4), 1);     // z 120..117
        for (int z : new int[]{121, 125, 129, 133, 138}) h.fill(150, -40, z, 150, -35, z, "create:metal_girder[axis=y]|minecraft:iron_bars");
        for (int z = 118; z <= 136; z += 3) h.lay(150, -36, z, Direction.EAST, z % 2 == 0 ? "create:wrench" : "minecraft:chain", z % 3);
        // Spare cutter wheels hung on the board.
        for (int z : new int[]{119, 126, 134}) h.lay(150, -36, z, Direction.EAST, "create:crushing_wheel", z % 8);
        // Oil drums in a rack.
        for (int z = 128; z <= 133; z++) {
            h.set(154, -40, z, z % 3 == 0 ? IRON : DRUM).set(154, -39, z, z % 3 == 1 ? "chipped:metal_barrel[facing=east]" : "allclear:hull_plate_dark_slab[type=bottom]");
        }
        h.put(154, -40, 128, "minecraft:dried_kelp*8");
        h.set(152, -40, 127, "minecraft:anvil[facing=north]").set(152, -40, 129, "minecraft:smithing_table").set(152, -40, 131, "create:orange_toolbox[facing=east]");
        h.set(153, -40, 125, SEAT);
        for (int z : new int[]{119, 127}) h.set(150, -32, z, IRON).set(151, -32, z, LAMP + "[facing=east,lit=true,inverted=true]|minecraft:ochre_froglight");
        h.set(151, -32, 135, "amendments:wall_lantern[facing=east,attachment=wall,lit=true,light_level=15]|minecraft:lantern");
    }

    // ---------------------------------------------------------------- spares, east

    private static void spares(Builder b, Kit h) {
        // The spare great tyre, stood in its cradle against the wall.
        h.fill(192, -40, 117, 192, -36, 125, "minecraft:air");
        for (int z = 117; z <= 125; z++) for (int y = -40; y <= -32; y++) {
            double d = Math.hypot(z - 121, y + 36);
            if (d > 4.3) continue;
            if (d > 2.4) h.set(192, y, z, "minecraft:gray_concrete").set(191, y, z, d > 3.4 ? "minecraft:gray_wool" : "minecraft:light_gray_concrete");
            else h.set(192, y, z, d < 1.1 ? IRON : (z + y) % 2 == 0 ? "minecraft:iron_bars" : "create:metal_girder[axis=y]|minecraft:iron_bars");
        }
        h.set(191, -36, 121, "allclear:hull_plate|minecraft:white_concrete").set(190, -36, 121, "create:shaft[axis=x]");
        for (int z : new int[]{117, 125}) h.set(190, -40, z, "allclear:hull_plate_dark_slab[type=bottom]").set(191, -40, z, "minecraft:polished_deepslate_stairs[facing=" + (z == 117 ? "south" : "north") + "]");
        // An engine on its stand.
        for (int z = 127; z <= 130; z++) {
            h.set(185, -40, z, "minecraft:polished_deepslate_slab[type=bottom]").set(187, -40, z, "minecraft:polished_deepslate_slab[type=bottom]");
            h.set(186, -40, z, IRON).set(186, -39, z, z == 127 || z == 130 ? "create:copper_casing|minecraft:copper_block" : "create:brass_casing|minecraft:cut_copper");
            h.set(186, -38, z, z == 127 ? "minecraft:lightning_rod" : z == 130 ? "minecraft:iron_trapdoor[half=bottom]" : "create:fluid_pipe|minecraft:iron_bars");
        }
        h.set(186, -39, 131, "create:flywheel[axis=z]").set(185, -39, 128, "create:copper_valve_handle[facing=west]|minecraft:lever[facing=west]").set(187, -39, 129, "create:copper_casing|minecraft:copper_block");
        h.set(184, -40, 129, SEAT);
        // The chain hoist, and what came out of the delivery.
        Props.draw("hoist", Kit.at(b, 192, -40, 132, Direction.WEST), 0);     // z 132..134
        Props.draw("pallet", Kit.at(b, 192, -40, 136, Direction.WEST), 1);    // z 136..138
        Props.draw("pipe-rack", Kit.at(b, 190, -40, 139, Direction.NORTH), 0);
        for (int z : new int[]{119, 125, 132}) h.set(192, -30, z, IRON).set(191, -30, z, LAMP + "[facing=west,lit=true,inverted=true]|minecraft:ochre_froglight");
    }

    // ---------------------------------------------------------------- the crew bench

    private static void crewBench(Builder b, Kit h) {
        h.fill(193, -39, 100, 193, -36, 107, "chipped:pegged_white_concrete|minecraft:white_concrete");
        h.fill(192, -40, 101, 192, -36, 103, "minecraft:air").fill(192, -40, 105, 192, -36, 107, "minecraft:air");
        // The map of the veins.
        for (int z = 101; z <= 103; z++) for (int y = -39; y <= -38; y++) h.lay(192, y, z, Direction.WEST, "minecraft:map", 0);
        // A rail spike for a hook, and Ioan's thermos hung on it.
        h.set(192, -38, 106, "minecraft:lightning_rod[facing=west]").lay(192, -39, 106, Direction.WEST, "farmersdelight:milk_bottle", 0);
        h.set(192, -38, 107, "create:clipboard[face=wall,facing=west]|minecraft:tripwire_hook[facing=west]");
        // The table, with its chairs.
        for (int z = 101; z <= 106; z++) h.set(188, -40, z, z == 101 || z == 106 ? "create:metal_girder[axis=y]|minecraft:iron_bars" : "minecraft:iron_bars").set(188, -39, z, "allclear:hull_plate_slab[type=top]");
        h.lay(188, -38, 101, "minecraft:paper", 1).lay(188, -38, 104, "minecraft:bread", 2);
        h.set(188, -38, 102, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]").set(188, -38, 106, "supplementaries:jar[facing=west]|minecraft:decorated_pot").put(188, -38, 106, "minecraft:cookie*8");
        for (int z : new int[]{102, 104, 106}) h.set(186, -40, z, SEAT);
        h.set(190, -40, 103, SEAT);
        Props.draw("scales", Kit.at(b, 192, -40, 98, Direction.WEST), 0);
        h.set(189, -40, 99, DRUM).put(189, -40, 99, "minecraft:bread*3", "minecraft:paper*4").set(189, -39, 99, "supplementaries:book_pile[books=2]|minecraft:candle");
        h.fill(187, -35, 104, 187, -23, 104, "minecraft:chain").set(187, -22, 104, POLISHED).set(187, -36, 104, "minecraft:lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- the lift landing

    private static void landing(Builder b, Kit h) {
        // Seven hooks, six hard hats. The seventh is on the driver's seat.
        h.fill(160, -40, 139, 166, -36, 139, "minecraft:air");
        for (int x = 160; x <= 166; x++) {
            h.set(x, -40, 139, "allclear:hull_plate_dark_slab[type=top]").set(x, -38, 139, "minecraft:tripwire_hook[facing=north]");
            if (x != 160) h.set(x, -39, 139, "allclear:crew_helmet[facing=north]|minecraft:gold_block");
        }
        h.fill(160, -39, 140, 166, -36, 140, DARK);
        Lights.sign(h.to(163, -36, 139).turned(Rotation.CLOCKWISE_180), "HATS ON/OUT THERE/HATS OFF/AT SUPPER");
        h.set(159, -40, 139, "minecraft:polished_blackstone_wall").set(159, -39, 139, LAMP + "[facing=up,lit=true,inverted=true]|minecraft:lantern");
        // Guide lights from the door to the bay.
        for (int z = 127; z <= 137; z += 2) h.set(170, -41, z, "allclear:light_strip_orange[facing=up,across=false]");
        for (int x : new int[]{166, 174}) for (int z = 134; z <= 138; z += 2) h.set(x, -41, z, WARM + "[facing=up,across=false]");
        // The switch for the masts, and the bell.
        h.set(174, -39, 139, DARK);
        Works.lever(Kit.at(b, 175, -40, 139, Direction.NORTH), ON, "BAY LIGHTS", false, How.FLIP);
        h.set(177, -40, 139, IRON).set(177, -39, 139, "minecraft:bell[attachment=floor,facing=north]");
        for (int x = 179; x <= 180; x++) h.set(x, -40, 139, SEAT);
        h.lectern(176, -40, 139, Direction.NORTH, Builder.book("The vote", "I. Prys", "4 May. We put it to the vote again. There is no date for the ship, so there was no need to finish the load.\n\nSeven hands went up. Mine too, please.\n\nI. Prys"));
        Props.draw("boot-rack", Kit.at(b, 158, -40, 139, Direction.NORTH), 0);
    }

    /** Between the ribs the walls go pale from y -33 to -29, with the rail, the decals and the fan standing in front. */
    private static void paleBand(Kit h) {
        String pale = "allclear:hull_plate|minecraft:white_concrete", rail = "minecraft:polished_blackstone_slab[type=top]";
        for (int[] side : new int[][]{{150, 1}, {192, -1}}) {
            int x = side[0], in = side[1];
            String face = in > 0 ? "east" : "west";
            for (int z = 96; z <= 138; z++) {
                if (isRib(z)) continue;
                h.fill(x, -33, z, x, -29, z, pale).set(x + in, -31, z, rail);
            }
            for (int z : new int[]{98, 106, 118, 130, 137}) h.set(x - in, -30, z, pale).set(x, -30, z, "createdeco:decal_" + (z % 4 == 2 ? "electrical" : "warning") + "[face=wall,facing=" + face + "]");      // flush: a chunk edge runs along x 192
        }
        for (int x = 151; x <= 191; x++) {
            if (x == 163 || x == 170) continue;                       // the orange posts
            h.fill(x, -33, 139, x, -29, 139, pale).set(x, -31, 138, rail);
        }
        h.set(183, -30, 138, "factory_blocks:fan_four_on[facing=north]|minecraft:observer[facing=north]").set(152, -30, 138, "allclear:hull_vent[facing=north]");
        for (int x : new int[]{156, 160, 167, 173, 176, 180, 184, 188}) h.fill(x, -33, 138, x, -28, 138, "create:glass_fluid_pipe[axis=y]");
    }

    /** Three piles of stores, each against a wall. */
    private static void yard(Builder b) {
        pile(Kit.at(b, 151, -40, 103, Direction.EAST), 0);      // z 100..103
        pile(Kit.at(b, 186, -40, 138, Direction.NORTH), 1);     // x 183..186
        pile(Kit.at(b, 191, -40, 106, Direction.WEST), 2);      // z 106..109
        // A rail along the cross way, by the drums.
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        for (int x = 153; x <= 158; x++) h.set(x, -40, 117, x % 5 == 3 ? "minecraft:polished_blackstone_wall" : "minecraft:iron_bars");
    }

    /** Four along the wall, three out: high at the back, stepping down. Only whole blocks carry anything. */
    private static void pile(Kit p, int seed) {
        String card = "create:cardboard_block|minecraft:brown_wool";
        String[] top = {"allclear:supply_case[facing=south]", "chipped:metal_barrel[facing=south]", "farmersdelight:wooden_basket[facing=up]|minecraft:composter", DRUM, card};
        for (int u = 0; u < 4; u++) {
            p.set(u, 0, 0, (u + seed) % 2 == 0 ? DRUM : card).set(u, 1, 0, (u + seed) % 3 == 0 ? card : DRUM);
            if ((u + seed) % 3 != 2) p.set(u, 2, 0, top[(u + seed) % 5]);
            p.set(u, 0, 1, (u + seed) % 2 == 0 ? card : DRUM);
            if (u == 1 || u == 2) p.set(u, 1, 1, top[(u + seed + 2) % 5]);
            if ((u + seed) % 2 == 0) p.set(u, 0, 2, top[(u + 2 * seed + 1) % 5]);
        }
    }

    /** Work lamps on their stands. */
    private static void loose(Kit h) {
        for (int[] s : new int[][]{{183, 106}, {183, 129}, {156, 101}, {156, 122}}) Lights.lamp(h.to(s[0], -40, s[1]), Lamp.STAND, 0);
    }

    // ---------------------------------------------------------------- the belt

    /** The ore's way out: a stub of belt to a hopper and chest by the west door, fed by a chute at the bay's side. Unpowered. */
    private static void belt(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        for (int x = 152; x <= 161; x++) h.set(x, -40, 109, "create:belt[facing=west,slope=horizontal,casing=false,part=" + (x == 161 ? "start" : x == 152 ? "end" : "middle") + "]");
        h.set(161, -39, 109, "create:chute[facing=down]").set(161, -38, 109, DRUM);
        h.fill(162, -39, 109, 162, -38, 109, "create:metal_girder[axis=y]|minecraft:iron_bars").set(161, -37, 109, "minecraft:iron_trapdoor[half=bottom]");
        h.set(151, -40, 109, "minecraft:hopper[facing=west]").set(150, -40, 109, "minecraft:chest[facing=east]");
        // Nothing drives it yet: the free end waits, marked, for its shaft.
        h.set(161, -41, 108, ORANGE).set(161, -40, 108, "create:shaft[axis=z]");
        h.set(161, -40, 107, "farmersdelight:black_canvas_sign[rotation=0]|minecraft:dark_oak_sign[rotation=0]").write(161, -40, 107, "POWER/GOES HERE", DyeColor.ORANGE, true);
    }
}

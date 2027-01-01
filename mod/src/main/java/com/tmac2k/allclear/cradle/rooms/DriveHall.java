package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradleLab;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * P3, Drive Hall. Its card is in docs/cradle/rooms.md. The old cutter head stands on its cradle north of the straight way
 * from the Spine to the tunnel; the great door stands open at the east end with the defended front before it; the freight
 * platform is south-west, the Deep Lift head in the south, the guard post by the west door, the parts store north-east and
 * the goal chalked on the south wall.
 *
 * <p>Everything is in the lab's own coordinates. The box is x 151..189, y 70..93, z 93..139; its outer cells are the wall
 * lining.
 */
public final class DriveHall {
    private static final String DOOR = "P3:door", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark", PLATE = "allclear:hull_plate|minecraft:white_concrete",
            IRON = "create:industrial_iron_block", GIRDER = "create:metal_girder[axis=y]|minecraft:iron_bars", BARS = "createdeco:industrial_iron_bars|minecraft:iron_bars",
            DARK_SLAB = "allclear:hull_plate_dark_slab", WARM = "allclear:light_strip_warm_white", LAMP = "createdeco:yellow_industrial_iron_lamp",
            CATWALK = "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]", WHEEL = "offroad:rockcutting_wheel",
            CARTON = "create:cardboard_block", BOUND = "create:bound_cardboard_block", SEAT = "create:orange_seat|allclear:hull_plate_dark_slab",
            DRUM = "chipped:metal_barrel[facing=up]";

    public static final CradleSpec SPEC = new CradleSpec()
            .then(DOOR, CradleControls.answers(net.minecraft.sounds.SoundEvents.PISTON_EXTEND, 0.5F, "The bolt draws back. The way is open.", "The bolt slides home."))
            .hero(170, 79, 103)
            .clear(150, 70, 111, 191, 72, 121, "the straight way from the Spine to the tunnel, for anything that drives")
            .clear(158, 70, 108, 172, 70, 110, "the laying-out floor before the old head")
            .clear(168, 70, 128, 173, 73, 139, "the way from the Deep Lift, its doors and the view of the head")
            .clear(166, 70, 123, 177, 73, 133, "the marshalling floor: wagon loads are set down here, and the head is seen across it")
            .clear(178, 70, 133, 186, 72, 137, "the pitch in front of the chalked goal")
            .clear(149, 70, 112, 152, 76, 120, "the west door").clear(188, 70, 111, 191, 80, 121, "the east door").clear(169, 70, 140, 173, 74, 141, "the lift door")
            .target("guard post", 154, 70, 106).target("parts store", 182, 70, 99).target("platform", 160, 71, 130).target("winch lever", 180, 70, 109)
            .target("north lookout", 174, 72, 107).target("goal", 182, 70, 136).target("cradle deck", 170, 72, 105)
            .view("from-lift", 171, 70, 137, 170, 77, 104).view("great-door", 166, 70, 116, 188, 74, 114).view("freight", 166, 70, 123, 156, 72, 132)
            .view("parts", 176, 70, 108, 184, 71, 95).view("goal", 174, 70, 130, 182, 72, 139);

    private DriveHall() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 4, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        floor(h);
        walls(b, h, r);
        ceiling(h);
        cranes(h);
        cradle(h);
        head(h);
        greatDoor(b, h);
        front(h);
        platform(b, h);
        liftHead(h);
        guardPost(h);
        store(b, h);
        northWest(b, h);
        southEast(b, h);
    }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        for (int x = 151; x <= 189; x++) for (int z = 93; z <= 139; z++) {
            boolean way = z >= 111 && z <= 121, joint = x % 6 == 1 || z % 6 == 3;
            String s = way ? (x % 6 == 1 ? "minecraft:smooth_stone" : "minecraft:polished_andesite") : joint ? DARK : "minecraft:light_gray_concrete";
            if (z == 110 || z == 122) s = x % 4 == 0 ? "minecraft:yellow_concrete" : DARK;
            h.set(x, 69, z, s);
        }
        // Two rails let into the floor, from the platform to the tunnel.
        for (int x = 160; x <= 189; x++) {
            h.set(x, 69, 114, IRON).set(x, 69, 118, IRON);
            if (x % 2 == 0) h.fill(x, 69, 115, x, 69, 117, "minecraft:polished_deepslate");
        }
        for (int z = 119; z <= 125; z++) h.set(160, 69, z, IRON).set(164, 69, z, IRON);
        // Painted loading bays on the marshalling floor.
        for (int x = 166; x <= 177; x++) for (int z = 124; z <= 132; z++) if (x == 166 || x == 177 || x == 171 || x == 172 || z == 124 || z == 132) h.set(x, 69, z, x == 171 || x == 172 ? "minecraft:smooth_stone" : (x + z) % 4 == 0 ? "minecraft:yellow_concrete" : DARK);
        // Lamps let into the floor.
        for (int x = 154; x <= 189; x += 7) for (int z : new int[]{97, 108, 112, 120, 128, 136}) h.set(x, 69, z, WARM + "[facing=up,across=" + (z % 8 == 0) + "]");
    }

    private static void walls(Builder b, Kit h, Box r) {
        Shells.wall(Shells.wallOf(b, r, Direction.NORTH), 39, 24, Style.WORKS, Bay.TOOLS, Bay.PIPES, Bay.PANEL, Bay.CABLES, Bay.GIRDERS, Bay.TANKS, Bay.BAFFLE);
        Shells.wall(Shells.wallOf(b, r, Direction.SOUTH), 39, 24, Style.WORKS, Bay.PANEL, Bay.GIRDERS, Bay.BOARD, Bay.PIPES, Bay.CABLES, Bay.LOCKERS, Bay.FAN);
        Shells.wall(Shells.wallOf(b, r, Direction.WEST), 47, 24, Style.WORKS, Bay.BAFFLE, Bay.PANEL, Bay.PIPES, Bay.GIRDERS, Bay.BOARD, Bay.CABLES, Bay.SEAT, Bay.TANKS);
        Shells.wall(Shells.wallOf(b, r, Direction.EAST), 47, 24, Style.WORKS, Bay.SHELVES, Bay.CABLES, Bay.GIRDERS, Bay.PIPES, Bay.PANEL, Bay.FAN, Bay.TOOLS, Bay.BAFFLE);
        // The four ways out of the lining.
        h.fill(151, 70, 112, 152, 76, 120, "minecraft:air").fill(188, 70, 111, 189, 80, 121, "minecraft:air").fill(169, 70, 138, 173, 74, 139, "minecraft:air");
        h.fill(151, 77, 111, 151, 77, 121, ORANGE).fill(151, 70, 111, 151, 76, 111, ORANGE).fill(151, 70, 121, 151, 76, 121, ORANGE);
        h.fill(151, 69, 112, 151, 69, 120, "minecraft:orange_concrete").fill(189, 69, 111, 189, 69, 121, "minecraft:orange_concrete");
        h.set(189, 69, 116, WARM + "[facing=up,across=false]").set(189, 69, 112, WARM + "[facing=up,across=false]");
        // Pipe and shelf courses in place of two of the kit's slab courses.
        for (int y : new int[]{81, 91}) {
            String along = y == 81 ? "create:glass_fluid_pipe[axis=x]" : "minecraft:polished_blackstone_slab[type=top]", across = y == 81 ? "create:glass_fluid_pipe[axis=z]" : along;
            for (int x = 152; x <= 188; x++) h.set(x, y, 94, along).set(x, y, 138, along);
            for (int z = 95; z <= 137; z++) h.set(152, y, z, across).set(188, y, z, across);
        }
        // The great ribs, with bent knees.
        for (int x : new int[]{156, 164, 176, 184}) for (int side : new int[]{0, 1}) {
            int z = side == 0 ? 94 : 138, in = side == 0 ? 1 : -1;
            String upper = side == 0 && (x == 164 || x == 176) ? DARK : ORANGE;     // quiet behind the head
            h.fill(x, 70, z, x, 71, z, ORANGE).fill(x, 72, z, x, 89, z, upper);
            for (int k = 1; k <= 3; k++) h.fill(x, 88 + k, z + (k - 1) * in, x, 89 + k, z + k * in, upper);
            h.set(x, 76, z + in, LAMP + "[facing=" + (in > 0 ? "south" : "north") + ",lit=true,inverted=true]|minecraft:ochre_froglight").set(x, 75, z + in, DARK_SLAB + "[type=top]");
            h.set(x, 70, z + in, "allclear:hull_plate_dark_stairs[facing=" + (in > 0 ? "north" : "south") + "]");
        }
        for (int z : new int[]{101, 133}) for (int side : new int[]{0, 1}) {
            int x = side == 0 ? 152 : 188, in = side == 0 ? 1 : -1;
            h.fill(x, 70, z, x, 89, z, ORANGE);
            for (int k = 1; k <= 3; k++) h.fill(x + (k - 1) * in, 88 + k, z, x + k * in, 89 + k, z, ORANGE);
        }
        // A pale band at head height on all four walls, and a line of lamps above it.
        for (int x = 152; x <= 188; x++) for (int z : new int[]{93, 139}) {
            if (z == 139 && x >= 169 && x <= 173) continue;
            h.set(x, 78, z, x % 7 == 3 ? "allclear:hull_vent[facing=" + (z == 93 ? "south" : "north") + "]" : z == 93 && x >= 161 && x <= 179 ? DARK : PLATE);
            h.set(x, 85, z, x % 5 == 2 ? "allclear:light_strip_orange[facing=" + (z == 93 ? "south" : "north") + ",across=true]" : DARK);
        }
        for (int z = 94; z <= 138; z++) for (int x : new int[]{151, 189}) {
            if (z >= 111 && z <= 121) continue;
            h.set(x, 85, z, z % 5 == 2 ? "allclear:light_strip_orange[facing=" + (x == 151 ? "east" : "west") + ",across=true]" : DARK);
        }
        for (int[] s : new int[][]{{152, 99}, {152, 127}, {152, 136}, {188, 97}, {188, 127}, {188, 136}})
            Lights.lamp(Kit.at(b, s[0], 76, s[1], s[0] < 170 ? Direction.EAST : Direction.WEST), Lamp.BULKHEAD, 0);
    }

    private static void ceiling(Kit h) {
        for (int x = 151; x <= 189; x++) for (int z = 93; z <= 139; z++) {
            boolean beam = x % 4 == 0, run = z % 4 == 1;
            String s = beam ? (x == 156 || x == 164 || x == 176 || x == 184 ? ORANGE : DARK) : run ? "createdeco:industrial_iron_sheet_metal[axis=x]|minecraft:gray_concrete" : PLATE;
            if (!beam && !run && x % 8 == 2 && z % 8 == 3) s = "allclear:hull_vent[facing=down]";
            h.set(x, 93, z, s);
        }
        // Runs under the beams, crossing, so that no stretch of ceiling is left plain.
        for (int z = 99; z <= 135; z += 6) h.fill(152, 92, z, 188, 92, z, z % 12 == 3 ? "createdeco:iron_sheet_metal[axis=x]" : "createdeco:industrial_iron_sheet_metal[axis=x]|minecraft:gray_concrete");
        h.fill(155, 92, 93, 155, 92, 139, "create:fluid_pipe|minecraft:iron_bars").fill(166, 92, 93, 166, 92, 139, "minecraft:chain[axis=z]").fill(186, 92, 93, 186, 92, 139, "create:fluid_pipe|minecraft:iron_bars");
        for (int x = 154; x <= 189; x += 8) for (int z = 99; z <= 139; z += 8) h.set(x, 92, z, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
        // A duct and two pipes from end to end.
        h.fill(160, 92, 93, 160, 92, 139, "createdeco:iron_sheet_metal[axis=z]").fill(180, 92, 93, 180, 92, 139, "create:glass_fluid_pipe[axis=z]");
        h.fill(172, 92, 93, 172, 92, 139, "create:fluid_pipe|minecraft:iron_bars");
    }

    /** Two rails at y 88 from end to end, the bridge crane on them, and the nest in it. */
    private static void cranes(Kit h) {
        for (int z : new int[]{96, 136}) {
            h.fill(151, 88, z, 189, 88, z, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
            for (int x = 154; x <= 188; x += 11) h.fill(x, 89, z, x, 92, z, GIRDER);
        }
        h.fill(158, 89, 96, 158, 89, 136, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars").fill(159, 89, 96, 159, 89, 136, CATWALK);
        for (int z : new int[]{96, 136}) h.fill(157, 89, z, 160, 89, z, "minecraft:yellow_concrete");
        // The trolley and its hook, over the platform, still holding a crate.
        h.fill(157, 88, 127, 159, 88, 129, "minecraft:yellow_concrete").set(158, 88, 128, IRON);
        h.fill(158, 79, 128, 158, 87, 128, "minecraft:chain").set(158, 78, 128, IRON).set(158, 77, 128, BOUND);
        // The bird's nest.
        h.set(159, 90, 104, "minecraft:hay_block[axis=y]").lay(159, 91, 104, "minecraft:egg", 1);
        h.set(159, 90, 103, "minecraft:hay_block[axis=x]").lay(159, 91, 103, "minecraft:feather", 3);
    }

    // ---------------------------------------------------------------- the old cutter head

    /** The head is turned to the west door by shearing it: each column stands this far south of where a flat disc would. */
    private static int shear(int x) { return (int) Math.round((x - 170) / 3.0); }

    private static void cradle(Kit h) {
        // The deck along its face, with a stair at either end; the saddle is drawn over it where the two meet.
        for (int x = 164; x <= 176; x++) {
            h.set(x, 71, 104, CATWALK).set(x, 71, 105, CATWALK);
            if (x % 4 == 0) h.set(x, 70, 105, GIRDER).set(x, 70, 104, GIRDER);
        }
        // The saddle follows the curve of the disc.
        for (int x = 164; x <= 176; x++) {
            int dx = x - 170, top = (int) Math.floor(79 - Math.sqrt(Math.max(0, 42.25 - dx * dx))) - 1;
            top = Math.min(76, Math.max(70, top));
            for (int z = 99; z <= 103; z++) {
                boolean frame = z == 99 || z == 103;
                for (int y = 70; y <= top; y++) {
                    if (z == 101 || z == 102) h.set(x, y, z + shear(x), y == top ? ORANGE : x % 3 == 2 ? IRON : GIRDER);
                    else if (frame && x % 3 == 2) h.set(x, y, z + shear(x), y == top ? ORANGE : IRON);
                    else if (y == 70) h.set(x, y, z + shear(x), DARK);
                }
            }
        }
        // Lamps in the deck that look up her face.
        for (int x : new int[]{165, 168, 172, 175}) h.set(x, 71, 105, WARM + "[facing=up,across=false]");
        for (int z = 104; z <= 105; z++) {
            String east = "createdeco:industrial_iron_catwalk_stairs[facing=east]|minecraft:stone_brick_stairs[facing=east]", west = "createdeco:industrial_iron_catwalk_stairs[facing=west]|minecraft:stone_brick_stairs[facing=west]";
            h.set(162, 70, z, east).set(163, 70, z, IRON).set(163, 71, z, east);
            h.set(178, 70, z, west).set(177, 70, z, IRON).set(177, 71, z, west);
        }
        // The stand's signs, on a plate in front of the deck.
        h.fill(169, 70, 106, 171, 70, 106, DARK);
        Lights.sign(h.to(169, 70, 107), "GUDRUN IOAN/LUPE SEFA/PRANAB JUN/T.");
        Lights.sign(h.to(171, 70, 107), "THE OLD/CUTTER HEAD");
        // Four flood lamps turned on her.
        for (int[] o : new int[][]{{160, 105}, {180, 105}, {161, 97}, {179, 97}}) {
            h.set(o[0], 70, o[1], IRON).fill(o[0], 71, o[1], o[0], 72, o[1], GIRDER).set(o[0], 73, o[1], IRON);
            h.set(o[0], 73, o[1] + 1, LAMP + "[facing=south,lit=true,inverted=true]|minecraft:ochre_froglight");
            h.set(o[0] + (o[0] < 170 ? 1 : -1), 73, o[1], LAMP + "[facing=" + (o[0] < 170 ? "east" : "west") + ",lit=true,inverted=true]|minecraft:ochre_froglight");
        }
    }

    /** Thirteen across, two deep: dark back, six pale arms, an orange rim, twenty four cutters (stone and steel) and a yellow hub. */
    private static void head(Kit h) {
        for (int x = 163; x <= 177; x++) for (int y = 72; y <= 86; y++) {
            double dx = x - 170, dy = y - 79, d = Math.hypot(dx, dy);
            if (d > 6.6) continue;
            double turn = (Math.atan2(dy, dx) + Math.PI * 2) % (Math.PI * 2);
            double off = Math.abs(turn % (Math.PI / 3) - Math.PI / 6);
            boolean arm = d * Math.sin(Math.PI / 6 - off) < 0.8;
            String back = d > 5.3 ? DARK : arm ? IRON : "minecraft:black_concrete";
            h.set(x, y, 101 + shear(x), back);
            // Where the next column west stands a block further north, its back row is closed too.
            if (x > 163 && shear(x - 1) != shear(x)) h.set(x, y, 101 + shear(x - 1), back);
            String front = null;
            if (d > 5.3) front = ORANGE;                                 // one unbroken rim: that is what makes her a wheel
            else if (d < 2.0) front = "minecraft:yellow_concrete";
            else if (d < 2.8) front = WARM + "[facing=south,across=true]";
            else if (arm) front = PLATE;
            if (front != null) h.set(x, y, 102 + shear(x), front);
        }
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + Math.PI / 12, r = i % 2 == 0 ? 5.8 : 7.1;
            int x = 170 + (int) Math.round(Math.cos(a) * r), y = 79 + (int) Math.round(Math.sin(a) * r);
            h.set(x, y, (i % 2 == 0 ? 102 : 101) + shear(x), i % 2 == 0 ? ORANGE : DARK);     // something to hang on
            h.set(x, y, (i % 2 == 0 ? 103 : 102) + shear(x), "minecraft:grindstone[face=wall,facing=south]");
        }
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            wheel(h, 170 + (int) Math.round(Math.cos(a) * 3.4), 79 + (int) Math.round(Math.sin(a) * 3.4), i);
            int x = 170 + (int) Math.round(Math.cos(a + Math.PI / 6) * 3.6);
            h.set(x, 79 + (int) Math.round(Math.sin(a + Math.PI / 6) * 3.6), 102 + shear(x), "minecraft:grindstone[face=wall,facing=south]");
        }
        h.set(170, 79, 103, "create:brass_casing|minecraft:gold_block");
    }

    private static void wheel(Kit h, int x, int y, int i) {
        h.set(x, y, 102 + shear(x), IRON).set(x, y, 103 + shear(x), WHEEL + "[facing=south,axis_along_first=" + (i % 2 == 0) + "]|minecraft:stonecutter");
    }

    // ---------------------------------------------------------------- the great door

    private static void greatDoor(Builder b, Kit h) {
        // The frame: fifteen wide.
        for (int z : new int[]{109, 110, 122, 123}) h.fill(188, 70, z, 188, 82, z, z == 109 || z == 123 ? DARK : ORANGE);
        h.fill(188, 81, 111, 188, 81, 121, ORANGE).fill(188, 82, 111, 188, 82, 121, DARK);
        // The two leaves, slid open against the wall, two thick with a hazard edge.
        for (int z0 : new int[]{102, 124}) for (int x = 186; x <= 187; x++) for (int z = z0; z <= z0 + 6; z++) for (int y = 70; y <= 80; y++) {
            boolean edge = z == (z0 == 102 ? 108 : 124);
            String s = edge ? ((y + x) % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete") : y == 70 || y == 80 || y == 75 ? DARK : (z - z0) % 3 == 0 ? ORANGE : "createdeco:industrial_iron_sheet_metal[axis=y]|minecraft:gray_concrete";
            h.set(x, y, z, s);
        }
        // The dent on the south leaf (the winch house hides the north one): a truck, nose to the south, pressed one block in, on smooth plate.
        String[] truck = {"..###.", "######", "######", ".#..#."};
        for (int row = 0; row < 4; row++) for (int i = 0; i < 6; i++) {
            int y = 74 - row, z = 125 + i;
            if (truck[row].charAt(i) == '#') h.set(186, y, z, "minecraft:air").set(187, y, z, "minecraft:black_concrete");
            else h.set(186, y, z, PLATE);
        }
        // The track the leaves ride on.
        h.fill(187, 81, 102, 187, 81, 130, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars");
        // The door's lamps and the bolt across the head of the opening: both answer the winch.
        for (int z : new int[]{110, 122}) for (int y : new int[]{72, 76, 80}) Lights.switched(Kit.at(b, 187, y, z, Direction.WEST), DOOR);
        for (int z = 113; z <= 119; z += 2) Lights.switched(Kit.at(b, 187, 82, z, Direction.WEST), DOOR);
        for (int z = 111; z <= 121; z++) h.shows(187, 81, z, DOOR, z <= 112 || z >= 120 ? "minecraft:red_concrete" : "minecraft:black_concrete", "minecraft:yellow_concrete");
        // The counterweight beside the north leaf: high when the bolt is shot, down on its stop when drawn.
        h.fill(182, 70, 108, 182, 84, 108, GIRDER).fill(184, 70, 108, 184, 84, 108, GIRDER).fill(182, 85, 108, 184, 85, 108, DARK);
        for (int y = 71; y <= 83; y++) {
            String up = y >= 78 && y <= 81 ? IRON : y > 81 ? "minecraft:chain" : "minecraft:air";
            String down = y <= 74 ? IRON : "minecraft:chain";
            h.shows(183, y, 108, DOOR, up, down);
        }
        h.set(183, 84, 108, "create:large_cogwheel[axis=z]").set(183, 70, 108, "minecraft:yellow_concrete");
        // The winch house, north of the way.
        h.fill(182, 70, 103, 185, 70, 106, DARK_SLAB + "[type=bottom]");
        h.set(183, 71, 105, "create:flywheel[axis=x]").set(182, 71, 105, IRON).set(184, 71, 105, IRON).set(182, 72, 105, "allclear:hull_vent[facing=south]").set(184, 72, 105, "create:brass_casing|minecraft:cut_copper");
        for (int x : new int[]{182, 185}) h.fill(x, 70, 103, x, 74, 103, GIRDER);
        h.fill(182, 75, 103, 185, 75, 107, DARK_SLAB + "[type=bottom]").set(183, 74, 105, "minecraft:lantern[hanging=true]");
        h.set(185, 70, 107, "create:orange_toolbox[facing=west]").set(181, 70, 104, "minecraft:grindstone[face=floor,facing=west]");
        // The one lever, in plain sight from the west door.
        h.fill(181, 70, 109, 181, 70, 110, IRON).fill(181, 71, 110, 181, 72, 110, DARK);
        Works.lever(Kit.at(b, 181, 70, 109, Direction.WEST), DOOR, "", false, How.FLIP);
        h.fill(181, 73, 109, 181, 74, 109, DARK);
        Lights.sign(Kit.at(b, 180, 73, 109, Direction.WEST), "THE GREAT DOOR/PULL TO DRAW/THE BOLT");
        Lights.lamp(Kit.at(b, 180, 74, 109, Direction.WEST), Lamp.BULKHEAD, 0);
    }

    // ---------------------------------------------------------------- the winch's check

    /** P3-door: one click lights the door's lamps, draws the bolt and drops the counterweight; a second puts all back. */
    public static void checks(java.util.Map<String, java.util.function.Supplier<CradleLab.Check>> to) {
        to.put("P3-door", () -> new CradleLab.Check() {
            private BlockPos o;
            private String off, on;

            private BlockPos at(CradleLab lab, int x, int y, int z) { return o.offset(x, y, z).subtract(lab.at); }

            @Override
            public void start(CradleLab lab) {
                o = lab.at.atY(0).offset(-144, 0, -80);
                BlockPos a = at(lab, 147, 0, 89), z = at(lab, 193, 0, 143);
                lab.hold(a.getX(), a.getZ(), z.getX(), z.getZ());
            }

            /** The door's lamps, the lever's lamp, the bolt and the counterweight, as one line each. */
            private String seen(CradleLab lab) {
                var spots = new java.util.ArrayList<int[]>();
                for (int z : new int[]{110, 122}) for (int y : new int[]{72, 76, 80}) spots.add(new int[]{187, y, z});
                for (int z = 113; z <= 119; z += 2) spots.add(new int[]{187, 82, z});
                spots.add(new int[]{180, 72, 109});
                for (int z = 111; z <= 121; z++) spots.add(new int[]{187, 81, z});
                for (int y = 71; y <= 83; y++) spots.add(new int[]{183, y, 108});
                StringBuilder s = new StringBuilder();
                for (int[] p : spots) {
                    s.append(lab.level.getBlockState(o.offset(p[0], p[1], p[2]))).append(';');
                }
                return s.toString();
            }

            private void click(CradleLab lab) {
                BlockPos r = at(lab, 180, 71, 109);
                lab.use(r.getX(), r.getY(), r.getZ(), Direction.UP);
            }

            @Override
            public String tick(CradleLab lab, int t) {
                BlockPos a = o.offset(147, 0, 89), z = o.offset(193, 0, 143);
                if (t == 1) {
                    CradleControls.turn(lab.level, DOOR, false, BlockPos.ZERO, null);
                    for (int cx = a.getX() >> 4; cx <= z.getX() >> 4; cx++) for (int cz = a.getZ() >> 4; cz <= z.getZ() >> 4; cz++)
                        CradleRooms.room(Builder.live(lab.level, new BoundingBox(cx << 4, lab.level.getMinBuildHeight(), cz << 4, (cx << 4) + 15, lab.level.getMaxBuildHeight() - 1, (cz << 4) + 15), o, Rotation.NONE), "P3");
                }
                if (t == 60) {
                    off = seen(lab);
                    click(lab);
                }
                if (t == 100) {
                    on = seen(lab);
                    click(lab);
                }
                if (t < 140) return null;
                String[] was = off.split(";"), now = on.split(";"), back = seen(lab).split(";");
                int lamps = 0, bolts = 0, weight = 0;
                for (int i = 0; i < was.length; i++) if (!was[i].equals(now[i])) {
                    if (i < 11) lamps++;
                    else if (i < 22) bolts++;
                    else weight++;
                }
                for (int cx = a.getX() >> 4; cx <= z.getX() >> 4; cx++) for (int cz = a.getZ() >> 4; cz <= z.getZ() >> 4; cz++) lab.level.setChunkForced(cx, cz, false);
                String s = lamps + " of 11 lamps, " + bolts + " of 11 bolt blocks, " + weight + " counterweight blocks changed; " + (String.join(";", back).equals(String.join(";", was)) ? "back as before" : "NOT back as before");
                return (lamps == 11 && bolts == 11 && weight > 0 && String.join(";", back).equals(String.join(";", was)) ? "PASS " : "FAIL ") + s;
            }
        });
    }

    // ---------------------------------------------------------------- the defended front

    private static void front(Kit h) {
        for (int z = 111; z <= 121; z++) h.set(178, 69, z, "allclear:flood_strip|" + WARM);
        for (int x = 170; x <= 179; x++) {
            if (x == 174 || x == 175) continue;
            String s = x % 3 == 0 ? DARK : x % 3 == 1 ? "minecraft:white_wool" : "allclear:hull_plate_grimy";
            h.set(x, 70, 123, s);
            if (x % 2 == 0) h.set(x, 71, 123, DARK_SLAB + "[type=bottom]");
            if (x >= 176) h.set(x, 70, 109, s);
        }
        // Sandbags and a drum where the line turns.
        h.set(181, 70, 124, "minecraft:white_wool").set(182, 70, 124, "minecraft:white_wool").set(182, 71, 124, "allclear:hull_plate_dark_slab[type=bottom]").set(183, 70, 124, DRUM);
        // Two lookout steps with their decks.
        for (int z : new int[]{107, 125}) {
            int out = z < 116 ? 1 : -1;
            String up = "allclear:hull_plate_dark_stairs[facing=" + (out > 0 ? "south" : "north") + "]";
            for (int x = 173; x <= 175; x++) {
                h.set(x, 70, z + out, up);
                h.set(x, 70, z, DARK).set(x, 71, z, up);
                h.fill(x, 70, z - out, x, 71, z - out, DARK);
            }
            h.set(173, 72, z - out, "minecraft:white_wool").set(175, 72, z - out, DARK_SLAB + "[type=bottom]");
            h.set(172, 70, z - out, DRUM).set(172, 71, z - out, "minecraft:lantern");
        }
    }

    // ---------------------------------------------------------------- the freight platform

    private static void platform(Builder b, Kit h) {
        for (int x = 152; x <= 164; x++) for (int z = 124; z <= 137; z++) {
            boolean edge = x == 164 || z == 124;
            h.set(x, 70, z, edge ? ((x + z) % 4 == 0 ? "minecraft:yellow_concrete" : DARK) : z == 127 || z == 133 ? "minecraft:polished_deepslate" : DARK);
        }
        for (int z = 129; z <= 131; z++) h.set(165, 70, z, "allclear:hull_plate_dark_stairs[facing=west]");
        // Rails on the deck and two flat wagons.
        h.fill(155, 70, 125, 155, 70, 137, IRON).fill(158, 70, 125, 158, 70, 137, IRON);
        for (int z0 : new int[]{125, 132}) {
            for (int z = z0; z <= z0 + 4; z++) {
                boolean end = z == z0 || z == z0 + 4;
                for (int x : new int[]{155, 158}) h.set(x, 71, z, end ? "create:cogwheel[axis=x]" : "minecraft:polished_blackstone_wall");
                h.fill(156, 71, z, 157, 71, z, IRON);
                h.fill(155, 72, z, 158, 72, z, end ? ORANGE : DARK_SLAB + "[type=top]");
            }
        }
        // The lab's goods.
        h.set(155, 73, 126, CARTON).set(156, 73, 126, BOUND).set(157, 73, 127, CARTON).set(156, 74, 126, CARTON).set(158, 73, 128, "allclear:lab_case").set(156, 73, 128, "allclear:cradlium_block");
        h.set(156, 73, 133, "allclear:cradlium_baffle").set(157, 73, 133, "allclear:cradlium_baffle").set(156, 73, 134, "allclear:cradlium_block").set(157, 73, 135, BOUND).set(156, 74, 133, "allclear:lab_case");
        h.set(155, 73, 135, DRUM).set(158, 73, 134, CARTON);
        // A small crane at the platform's edge.
        h.set(162, 71, 134, "minecraft:yellow_concrete").fill(162, 72, 134, 162, 75, 134, GIRDER).set(162, 76, 134, "minecraft:yellow_concrete");
        h.fill(159, 76, 134, 161, 76, 134, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars").set(163, 76, 134, IRON).fill(160, 74, 134, 160, 75, 134, "minecraft:chain").set(160, 73, 134, "minecraft:grindstone[face=ceiling]");
        h.set(163, 71, 134, "create:copper_valve_handle[facing=east]|minecraft:lever[face=wall,facing=east]");
        h.fill(161, 71, 130, 162, 71, 131, CARTON).set(161, 72, 130, "allclear:lab_case").set(160, 71, 130, BOUND);
        h.fill(151, 71, 127, 151, 74, 137, PLATE);
        Props.draw("pallet", Kit.at(b, 152, 71, 128, Direction.EAST), 0);
        Props.draw("cable-drum", Kit.at(b, 152, 71, 132, Direction.EAST), 1);
        Props.draw("gas-bottles", Kit.at(b, 152, 71, 136, Direction.EAST), 2);
        h.fill(161, 71, 126, 161, 71, 127, CARTON).set(161, 72, 126, BOUND).set(162, 71, 126, "allclear:lab_case").set(162, 71, 137, SEAT);
        for (int z : new int[]{125, 137}) h.set(164, 71, z, "minecraft:polished_blackstone_wall").set(164, 72, z, "minecraft:lantern");
        h.set(164, 70, 138, DARK);
        Lights.sign(h.to(165, 70, 138).turned(Rotation.COUNTERCLOCKWISE_90), "FREIGHT/TO THE TUNNEL");
    }

    // ---------------------------------------------------------------- the Deep Lift head

    private static void liftHead(Kit h) {
        // The portal.
        for (int x : new int[]{168, 174}) h.fill(x, 70, 138, x, 75, 139, ORANGE);
        h.fill(168, 75, 138, 174, 76, 138, ORANGE).fill(169, 75, 139, 173, 76, 139, DARK);
        Lights.sign(h.to(171, 75, 137).turned(Rotation.CLOCKWISE_180), "DEEP LIFT");
        // The headframe and its two sheave wheels.
        for (int x : new int[]{167, 175}) {
            h.fill(x, 70, 136, x, 86, 136, GIRDER).set(x, 70, 136, IRON);
            h.fill(x, 77, 137, x, 86, 137, "minecraft:iron_bars").set(x, 74, 136, IRON).set(x, 86, 138, IRON);
        }
        h.fill(167, 82, 136, 175, 82, 136, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars").fill(167, 86, 136, 175, 86, 136, DARK);
        for (int x : new int[]{169, 173}) {
            h.set(x, 84, 136, "create:large_cogwheel[axis=z]").fill(x, 77, 137, x, 83, 137, "minecraft:chain");
            h.set(x, 84, 137, "create:shaft[axis=z]");
        }
        for (int x : new int[]{167, 175}) h.set(x, 74, 135, LAMP + "[facing=north,lit=true,inverted=true]|minecraft:ochre_froglight");
        // Where the shift waited.
        h.set(166, 70, 138, SEAT).set(165, 70, 138, SEAT).set(176, 70, 138, "create:white_seat|" + DARK_SLAB);
        h.set(167, 70, 138, "minecraft:bell[attachment=floor,facing=north]");
    }

    // ---------------------------------------------------------------- the guard post

    private static void guardPost(Kit h) {
        for (int x = 152; x <= 156; x++) for (int z = 104; z <= 109; z++) {
            h.set(x, 73, z, (x == 152 || x == 156) && (z == 104 || z == 109) ? ORANGE : x == 152 || x == 156 || z == 104 || z == 109 ? DARK : DARK_SLAB + "[type=bottom]");
            boolean post = (x == 152 || x == 156) && (z == 104 || z == 109);
            if (z == 109 || x == 156) h.set(x, 70, z, post ? ORANGE : DARK).set(x, 71, z, post ? GIRDER : "minecraft:glass_pane").set(x, 72, z, post ? GIRDER : PLATE);
            else if (z == 104) h.fill(x, 70, z, x, 72, z, x % 3 == 0 ? GIRDER : PLATE);
        }
        h.fill(156, 70, 106, 156, 71, 107, "minecraft:air");                    // the way in
        h.set(154, 72, 106, "minecraft:lantern[hanging=true]");
        h.set(152, 70, 108, DARK_SLAB + "[type=top]").set(152, 72, 108, "minecraft:air");
        // The desk: visitor book, the gate book, the guard's novel, a lamp.
        for (int x = 153; x <= 155; x++) h.set(x, 70, 108, DARK_SLAB + "[type=top]");
        h.lectern(155, 70, 108, Direction.NORTH, written("Gate book", "G.A.", "3 April: 41 out, 7 in. B. Kuipers, gate.\n\n25 May, 09:40: 7 out, 1 dog. Lights off. G.A."));
        h.lectern(153, 70, 105, Direction.SOUTH, written("Visitor book", "Gate", "4 April. Gudrun Asplund. Visitors: none. Reason for visit: work.",
                "18 April. Ioan Prys. Came to see a cavern. Stayed.", "29 April. Sefa. One dog. Would not sign.", "3 May. Tibor. Supper at six. Visitors welcome.",
                "13 May. jun. i signed so the page has something on it.", "25 May. Gudrun Asplund. Out: seven. Lights checked."));
        h.lay(154, 71, 108, "minecraft:book", 1).lay(153, 71, 108, "minecraft:paper", 3);
        h.set(152, 71, 108, "supplementaries:candle_holder_orange[candles=1,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        h.set(154, 70, 107, "create:orange_seat|" + DARK_SLAB).set(155, 70, 105, "create:orange_toolbox[facing=south]");
        h.set(152, 70, 105, "supplementaries:book_pile[books=3]|minecraft:candle").set(152, 70, 106, "allclear:crew_helmet[facing=south]|minecraft:gold_block");
        h.set(154, 70, 105, "allclear:short_range_radio");
        Lights.sign(h.to(154, 72, 110), "GATE/ALL VISITORS/SIGN THE BOOK");
    }

    private static ItemStack written(String title, String author, String... pages) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 0,
                java.util.Arrays.stream(pages).map(p -> Filterable.passThrough((Component) Component.literal(p))).toList(), true));
        return book;
    }

    // ---------------------------------------------------------------- the parts store

    private static void store(Builder b, Kit h) {
        // Racks of cutter wheels, tyres and chain against the north wall.
        for (int x = 177; x <= 187; x++) {
            if (x % 5 == 2) {
                h.fill(x, 70, 95, x, 75, 95, GIRDER);
                continue;
            }
            for (int y : new int[]{71, 73, 75}) h.set(x, y, 95, CATWALK);
            h.set(x, 70, 95, x % 2 == 0 ? WHEEL + "[facing=south,axis_along_first=true]|minecraft:stonecutter" : CARTON);
            h.set(x, 72, 95, x % 3 == 0 ? "create:crushing_wheel[axis=z]" : x % 3 == 1 ? BOUND : "allclear:lab_case");
            h.set(x, 74, 95, x % 2 == 0 ? "minecraft:black_wool" : CARTON);
        }
        // Spare tyres, stacked.
        h.set(186, 70, 98, "minecraft:black_wool").set(187, 70, 98, "minecraft:gray_wool");
        h.set(186, 70, 99, DRUM).set(185, 70, 98, CARTON);
        Props.draw("workbench", Kit.at(b, 188, 70, 103, Direction.WEST), 2);
        Props.draw("parts-bins", Kit.at(b, 170, 70, 94, Direction.SOUTH), 2);
        h.set(179, 70, 99, "create:orange_toolbox[facing=south]").set(180, 70, 99, "minecraft:anvil[facing=east]").set(183, 70, 101, SEAT);
        Works.drawer(h.to(177, 70, 97), 4, false, "minecraft:chain*32", "create:cogwheel*16", "minecraft:iron_ingot*24", "minecraft:lantern*8");
        h.set(182, 76, 95, DARK);
        Lights.sign(h.to(182, 76, 96), "PARTS STORE");
        Lights.lamp(h.to(181, 92, 99), Lamp.PENDANT, 13);
    }

    /** The north-west corner: where Tibor welded the names. */
    private static void northWest(Builder b, Kit h) {
        Props.draw("anvil", Kit.at(b, 153, 70, 94, Direction.SOUTH), 0);
        Props.draw("gas-bottles", Kit.at(b, 157, 70, 94, Direction.SOUTH), 0);
        Props.draw("tool-wall", Kit.at(b, 160, 70, 94, Direction.SOUTH), 2);
        Props.draw("hoist", Kit.at(b, 165, 70, 94, Direction.SOUTH), 1);
        Props.draw("sharpening", Kit.at(b, 152, 70, 100, Direction.EAST), 1);
        Props.draw("hard-hats", Kit.at(b, 152, 70, 103, Direction.EAST), 0);
        // Spare cutters taken off the head, and one on the welding stand.
        for (int x = 154; x <= 158; x += 2) h.set(x, 70, 99, WHEEL + "[facing=up,axis_along_first=false]|minecraft:stonecutter");
        h.set(159, 70, 101, IRON).set(159, 71, 101, WHEEL + "[facing=up,axis_along_first=true]|minecraft:stonecutter").set(157, 70, 101, SEAT);
        h.set(155, 70, 102, "create:orange_toolbox[facing=north]").set(154, 70, 102, "minecraft:cauldron");
        Props.draw("pipe-rack", Kit.at(b, 152, 70, 97, Direction.EAST), 1);
    }

    // ---------------------------------------------------------------- the south east: the drivers' corner and the goal

    private static void southEast(Builder b, Kit h) {
        // The goal, chalked on the wall: posts, bar and net.
        for (int x = 178; x <= 186; x++) for (int y = 70; y <= 74; y++) {
            boolean frame = x == 178 || x == 186 || y == 74;
            h.fill(x, y, 137, x, y, 138, "minecraft:air").set(x, y, 139, frame ? "minecraft:white_concrete" : x % 2 == 0 ? "minecraft:gray_concrete" : DARK);
        }
        h.lay(181, 70, 135, "minecraft:slime_ball", 2);
        for (int x : new int[]{180, 184}) Lights.lamp(Kit.at(b, x, 72, 138, Direction.NORTH), Lamp.BULKHEAD, 0);
        Props.draw("coat-rail", Kit.at(b, 188, 70, 125, Direction.WEST), 0);
        Props.draw("bench-seat", Kit.at(b, 188, 70, 129, Direction.WEST), 1);
        Props.draw("tea", Kit.at(b, 188, 70, 134, Direction.WEST), 2);
        Props.draw("fire-point", Kit.at(b, 188, 70, 136, Direction.WEST), 0);
        // Backing for what hangs on a wall.
        h.fill(189, 70, 125, 189, 73, 137, PLATE);
        // A wheel change left half done, and the drivers' table.
        h.set(181, 70, 127, IRON).set(181, 71, 127, "offroad:wheel_mount[facing=south]|create:shaft[axis=z]").set(182, 70, 127, "minecraft:black_wool").set(182, 71, 127, "minecraft:black_wool");
        h.set(180, 70, 127, "create:orange_toolbox[facing=south]").set(181, 70, 129, "minecraft:grindstone[face=floor,facing=north]").set(179, 70, 128, DRUM);
        h.set(183, 70, 131, GIRDER).set(183, 71, 131, DARK_SLAB + "[type=bottom]").set(182, 70, 131, "create:white_seat|" + DARK_SLAB).set(184, 70, 131, "create:orange_seat|" + DARK_SLAB);
        h.lay(183, 72, 131, "minecraft:bread", 2);
        Props.draw("notices", Kit.at(b, 163, 70, 138, Direction.NORTH), 1);
        h.fill(161, 70, 139, 165, 73, 139, PLATE);
    }
}

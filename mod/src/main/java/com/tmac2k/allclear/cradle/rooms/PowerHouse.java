package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;

/**
 * T4, Power House and dam. Its card is in docs/cradle/rooms.md, its keeper, Tibor, in story.md.
 *
 * <p>West of the house the dam: a reservoir behind a white wall, three flumes through it, and under them three large water
 * wheels, face on to the house's glass wall, each with its own fall into the tailrace far below. The wheels hang on one
 * line shaft that goes north and then east into the switch room, where it ends at x 12, y 101, z 124 for the trunk.
 *
 * <p>The water's arrangement at every wheel is the one proven in CradleSpikes.Wheels, stood on the other axis. The middle
 * wheel has its fall on the other side: a gearbox turns the line over, so it must turn the other way.
 */
public final class PowerHouse {
    public static final CradleSpec SPEC = new CradleSpec().hero(2, 101, 135)
            .target("sluice lever", 12, 100, 138).target("switch room", 15, 100, 126)
            .target("power board", 24, 100, 126)
            .clear(18, 100, 123, 20, 102, 138, "the way from the door to the lift")
            .view("gallery", 11, 100, 136, 2, 101, 131).view("walk", 6, 98, 146, 2, 101, 134).view("crest", -2, 107, 149, 2, 100, 132)
            .view("switch", 17, 100, 131, 11, 101, 123).view("hall", 14, 100, 131, 27, 101, 132).view("from-lift", 19, 100, 138, 19, 101, 122)
            .view("dam-from-air", 13, 108, 113, 0, 95, 138)
            .whole("T4:wheels", new CradlePlan.Box(-17, 83, 122, 12, 109, 151), PowerHouse::machine);

    static final String PLATE = ControlTower.PLATE, STEEL = ControlTower.STEEL, ORANGE = ControlTower.ORANGE, GLASS = ControlTower.GLASS,
            DARKSLAB = ControlTower.DARKSLAB, DARKSTAIRS = ControlTower.DARKSTAIRS, WARM = ControlTower.WARM, BARS = ControlTower.BARS,
            YELLOW = ControlTower.YELLOW, AIR = ControlTower.AIR;
    static final String DAM = "minecraft:white_concrete", WATER = "minecraft:water", FALL = "minecraft:water[level=8]",
            POST = "create:metal_girder[axis=y]|minecraft:iron_bars", SHAFT = "create:shaft", LAMP = "minecraft:ochre_froglight";

    /** Each wheel's middle along z, and the side its water falls past. */
    private static final int[] WHEEL = {129, 135, 141}, SIDE = {2, -2, 2};

    private PowerHouse() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);          // the lab's own coordinates
        house(b, c);
        gallery(b, c);
        switchRoom(b, c);
        hall(b, c);
        outside(b, c);
    }

    // ---------------------------------------------------------------- the machine: wheels, shafts, water

    private static void machine(Builder b) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        // The dam is drawn here too, all at once: it reaches well past the house, and its water needs every wall up first.
        dam(c);
        floodMarks(b);
        for (int i = 0; i < 3; i++) {
            int z = WHEEL[i], w = z + SIDE[i];
            c.set(2, 101, z, "create:large_water_wheel[axis=x,extension=false]");
            c.fill(-3, 105, w, 2, 105, w, WATER);
            c.fill(2, 87, w, 2, 104, w, FALL);
        }
        // The line shaft behind the wheels, and on into the switch room.
        for (int z = 125; z <= 140; z++) c.set(0, 101, z, SHAFT + "[axis=z]");
        for (int z : WHEEL) c.set(0, 101, z, "create:gearbox[axis=y]").set(1, 101, z, SHAFT + "[axis=x]");
        c.set(0, 101, 124, "create:gearbox[axis=y]");
        c.fill(1, 101, 124, 12, 101, 124, SHAFT + "[axis=x]");
        c.set(11, 101, 124, "create:speedometer[facing=up,axis_along_first=true]|create:shaft[axis=x]");
        // The third sluice: a gate in its flume, and a clutch that lets its wheel stand when the water is gone.
        c.set(1, 101, 141, "create:clutch[axis=x,powered=false]|create:shaft[axis=x]");
        c.shows(1, 100, 141, "T4:sluice", POST, "minecraft:redstone_block");
        int w = WHEEL[2] + SIDE[2];
        c.shows(-1, 105, w, "T4:sluice", WATER, ORANGE);
        for (int x = 0; x <= 2; x++) c.shows(x, 105, w, "T4:sluice", WATER, AIR);
        // What carries the line shaft and the sluice box.
        c.fill(5, 98, 124, 5, 100, 124, POST).set(8, 100, 124, POST);
        c.set(0, 100, 141, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
        Wild.dam(b);
    }

    // ---------------------------------------------------------------- the dam, x -17..8

    private static void dam(Kit c) {
        c.air(-16, 84, 123, 7, 109, 150);
        // The skin that holds it all: a floor, and walls to the ground on the gorge, to the brim round the reservoir.
        c.fill(-17, 83, 122, 8, 83, 151, DAM);
        c.fill(-17, 84, 122, -4, 106, 122, DAM).fill(-17, 84, 151, -4, 106, 151, DAM).fill(-17, 84, 122, -17, 106, 151, DAM);
        c.fill(-3, 84, 122, 8, 99, 122, DAM).fill(-3, 84, 151, 8, 99, 151, DAM).fill(8, 84, 122, 8, 99, 151, DAM);
        // Ribs and coping on the faces a player sees from the ground.
        for (int x = -17; x <= -5; x += 4) c.fill(x, 100, 122, x, 106, 122, ORANGE).fill(x, 100, 151, x, 106, 151, ORANGE);
        for (int z = 122; z <= 151; z += 5) c.fill(-17, 100, z, -17, 106, z, ORANGE);
        c.fill(-17, 99, 122, -4, 99, 122, STEEL).fill(-17, 99, 151, -4, 99, 151, STEEL).fill(-17, 99, 122, -17, 99, 151, STEEL);
        c.fill(-17, 107, 122, -4, 107, 122, BARS).fill(-17, 107, 151, -4, 107, 151, BARS).fill(-17, 107, 122, -17, 107, 151, BARS);
        c.fill(-3, 100, 122, 8, 100, 122, BARS).fill(-3, 100, 151, 8, 100, 151, BARS).fill(8, 100, 146, 8, 100, 150, BARS);
        // The reservoir: rock below, four deep of water.
        c.fill(-16, 84, 123, -4, 101, 150, "minecraft:stone").fill(-16, 102, 123, -4, 105, 150, WATER);
        // The dam itself, with the three flumes' culverts left in it for the machine's water.
        c.fill(-3, 84, 122, -1, 106, 151, DAM);
        for (int i = 0; i < 3; i++) c.air(-3, 105, WHEEL[i] + SIDE[i], -1, 105, WHEEL[i] + SIDE[i]);
        // The tailrace, and warm light from under it.
        c.fill(0, 84, 123, 7, 86, 150, WATER);
        for (int x = 2; x <= 7; x += 5) for (int z = 125; z <= 149; z += 4) c.set(x, 83, z, LAMP);
        // Piers between the bays, their fronts the dam's ribs.
        for (int z : new int[]{126, 132, 138, 144}) {
            c.fill(0, 84, z, 1, 106, z, DAM).fill(2, 84, z, 2, 106, z, ORANGE);
            for (int y : new int[]{90, 95, 104}) c.set(2, y, z, LAMP);
            c.set(1, 107, z, BARS).set(1, 108, z, "minecraft:lantern");
        }
        // The flumes: a floor as far as the fall, two sides and an end.
        for (int i = 0; i < 3; i++) {
            int w = WHEEL[i] + SIDE[i];
            c.fill(0, 104, w - 1, 1, 104, w + 1, STEEL);
            c.fill(0, 105, w - 1, 3, 105, w - 1, STEEL).fill(0, 105, w + 1, 3, 105, w + 1, STEEL).set(3, 105, w, STEEL);
        }
        // Light behind each wheel.
        for (int z : WHEEL) c.set(-1, 103, z, LAMP).set(-1, 98, z, LAMP);
        // The crest walk, its rails and lamps.
        c.fill(-4, 106, 123, 0, 106, 150, "minecraft:light_gray_concrete");
        c.fill(-4, 107, 123, -4, 107, 150, BARS).fill(0, 107, 123, 0, 107, 150, BARS);
        for (int z = 123; z <= 150; z += 9) for (int x : new int[]{-4, 0}) c.set(x, 108, z, BARS).set(x, 109, z, "minecraft:lantern");
        // The gate of the third flume, marked on the walk over it.
        c.fill(-3, 106, 143, -1, 106, 143, ORANGE);
        duckHouse(c);
        spillwayWalk(c);
        // Tibor's rod, at the south end of the crest.
        c.fill(-3, 107, 150, -1, 108, 150, STEEL);
        c.lay(-2, 108, 149, Direction.NORTH, "minecraft:fishing_rod", 1);
    }

    private static void duckHouse(Kit c) {
        c.fill(-9, 105, 143, -7, 105, 147, STEEL);
        c.fill(-9, 106, 143, -9, 106, 147, PLATE);
        for (int z = 143; z <= 147; z += 2) c.fill(-8, 106, z, -7, 106, z, PLATE);
        c.fill(-9, 107, 143, -7, 107, 147, "allclear:hull_plate_orange");
        c.set(-8, 106, 146, "minecraft:lantern");
        c.set(-8, 106, 144, "minecraft:hay_block[axis=x]");
    }

    private static void spillwayWalk(Kit c) {
        // Landing at the door, a flight down each way, and the walk before the wheels.
        c.fill(5, 99, 130, 7, 99, 133, STEEL).fill(8, 99, 130, 8, 99, 134, STEEL);
        c.fill(5, 100, 130, 5, 100, 133, BARS);
        c.fill(6, 99, 129, 7, 99, 129, DARKSTAIRS + "[half=bottom,facing=south]").fill(6, 98, 128, 7, 98, 128, DARKSTAIRS + "[half=bottom,facing=south]");
        c.fill(6, 99, 134, 7, 99, 134, DARKSTAIRS + "[half=bottom,facing=north]").fill(6, 98, 135, 7, 98, 135, DARKSTAIRS + "[half=bottom,facing=north]");
        c.fill(6, 98, 129, 7, 98, 129, STEEL).fill(6, 98, 134, 7, 98, 134, STEEL);
        for (int[] s : new int[][]{{123, 127}, {136, 150}}) c.fill(5, 97, s[0], 7, 97, s[1], STEEL).fill(5, 98, s[0], 5, 98, s[1], BARS);
        for (int z : new int[]{123, 126, 138, 144, 150}) c.fill(5, 87, z, 5, 96, z, POST);
        for (int z : new int[]{125, 139, 147}) c.set(8, 99, z, LAMP);
        // The ladder to the crest, at the south end.
        c.fill(0, 97, 148, 4, 97, 150, STEEL).fill(4, 98, 148, 4, 98, 150, BARS).air(4, 98, 149, 4, 98, 149);
        c.fill(0, 98, 149, 0, 106, 149, "chipped:metal_ladder[facing=east]|minecraft:ladder[facing=east]");
        c.air(0, 107, 149, 0, 109, 149);
        c.air(5, 98, 149, 5, 98, 149);
        // Rails beside both flights, and along the platform's open edge.
        for (int[] s : new int[][]{{128, 98}, {129, 99}, {134, 99}, {135, 98}}) c.set(5, s[1], s[0], STEEL).set(5, s[1] + 1, s[0], BARS);
        c.fill(0, 98, 148, 3, 98, 148, BARS).fill(-3, 107, 122, -1, 107, 122, BARS);
        // Out of the tailrace: a ladder up the south-east wall to the walk.
        for (int y = 84; y <= 97; y++) c.set(7, y, 149, "chipped:metal_ladder[facing=west,waterlogged=" + (y <= 86) + "]|minecraft:ladder[facing=west,waterlogged=" + (y <= 86) + "]");
        // Out of the reservoir: a pillar under the walk, a ladder on it, and a gap in the rail.
        c.fill(-4, 102, 127, -4, 105, 127, DAM);
        for (int y = 102; y <= 106; y++) c.set(-5, y, 127, "chipped:metal_ladder[facing=west,waterlogged=" + (y <= 105) + "]|minecraft:ladder[facing=west,waterlogged=" + (y <= 105) + "]");
        c.air(-4, 107, 127, -4, 107, 127);
        // Pranab's umbrella, left on the walk.
        c.set(7, 98, 145, "minecraft:lightning_rod[facing=up]").set(7, 99, 145, "minecraft:purple_carpet");
    }

    // ---------------------------------------------------------------- the house, x 10..28, z 123..144, y 100..107

    private static void house(Builder b, Kit c) {
        c.air(10, 100, 123, 28, 110, 144);
        c.fill(9, 99, 122, 29, 99, 145, STEEL).fill(11, 99, 124, 27, 99, 143, "minecraft:smooth_stone");
        c.fill(18, 99, 123, 20, 99, 140, PLATE).fill(19, 99, 123, 19, 99, 140, ORANGE);
        ControlTower.outerWall(Kit.at(b, 29, 100, 122, Direction.NORTH), 21, 8);
        ControlTower.outerWall(Kit.at(b, 9, 100, 145, Direction.SOUTH), 21, 8);
        ControlTower.outerWall(Kit.at(b, 29, 100, 145, Direction.EAST), 24, 8);
        // The glass wall: a bay before each wheel, its mullions in line with the piers.
        c.fill(9, 100, 122, 9, 107, 145, GLASS);
        c.fill(9, 100, 122, 9, 100, 145, STEEL).fill(9, 106, 122, 9, 106, 145, ORANGE).fill(9, 107, 122, 9, 107, 145, PLATE);
        for (int z : new int[]{122, 126, 132, 138, 144, 145}) c.fill(9, 100, z, 9, 105, z, STEEL);
        c.air(9, 100, 131, 9, 102, 133);
        // Down to the floor and wide where the wheels are: they are the sight of the house.
        c.fill(9, 100, 127, 9, 103, 130, GLASS).fill(9, 100, 134, 9, 103, 137, GLASS).fill(9, 103, 131, 9, 103, 133, GLASS).fill(9, 100, 139, 9, 103, 143, GLASS);
        c.set(9, 103, 132, STEEL);
        c.fill(9, 99, 131, 9, 99, 133, YELLOW);
        ControlTower.flatRoof(c, 9, 122, 29, 145, 108);
        // The lift's machine house stands through the roof.
        c.air(16, 106, 141, 24, 110, 145);
        c.fill(15, 106, 141, 15, 108, 145, PLATE).fill(25, 106, 141, 25, 108, 145, PLATE).fill(15, 106, 140, 25, 108, 140, PLATE);
        // Beams on posts, and lamps between them in rows.
        for (int z : new int[]{126, 132, 138}) c.fill(10, 107, z, 28, 107, z, ORANGE).fill(28, 100, z, 28, 106, z, ORANGE);
        for (int z : new int[]{123, 129, 135}) for (int x = 12; x <= 26; x += 7) c.fill(x, 107, z, x, 107, z + 1, WARM + "[facing=down,across=false]");
        c.set(12, 107, 143, WARM + "[facing=down,across=true]").set(13, 107, 143, WARM + "[facing=down,across=true]").set(27, 107, 143, WARM + "[facing=down,across=true]");
    }

    // ---------------------------------------------------------------- the wheel gallery, x 10..14

    private static void gallery(Builder b, Kit c) {
        c.fill(10, 99, 127, 13, 99, 143, "minecraft:smooth_stone").fill(14, 99, 127, 14, 99, 143, ORANGE);
        // The sluice: its lever on a low post of its own.
        c.fill(10, 99, 137, 12, 99, 139, YELLOW);
        c.set(11, 100, 138, ORANGE).set(11, 101, 138, "minecraft:lever[face=floor,facing=east]").works(11, 101, 138, "T4:sluice", How.FLIP);
        Lights.sign(Kit.at(b, 12, 100, 138, Direction.EAST), "SLUICE GATE 3/PULL THE LEVER/WHEEL 3 STOPS");
        Lights.note(Kit.at(b, 10, 101, 138, Direction.EAST), "HALF A TURN/IS PLENTY/ASK THE DUCKS/T.");
        // A lamp over the note: lit while the gate is shut.
        Lights.switched(Kit.at(b, 10, 102, 138, Direction.EAST), "T4:sluice");
        Lights.sign(Kit.at(b, 10, 103, 132, Direction.EAST), "THE THREE/WHEELS/SPILLWAY WALK");
        Lights.sign(Kit.at(b, 10, 102, 144, Direction.EAST), "THESE WHEELS/LEFT RUNNING/ON PURPOSE/T.");
        // Low benches to watch the wheels from, and the drawings of the dam on a low table.
        for (int z : new int[]{129, 135}) c.fill(13, 100, z, 13, 100, z + 1, "allclear:hull_plate_slab[type=bottom]");
        c.fill(15, 100, 133, 16, 100, 133, DARKSLAB + "[type=top]");
        c.lay(15, 101, 133, "minecraft:filled_map", 0).lay(16, 101, 133, "minecraft:paper", 1);
        c.set(13, 100, 141, "bits_n_bobs:orange_chair[facing=east]|allclear:hull_plate_dark_slab");
        Lights.sign(Kit.at(b, 10, 102, 126, Direction.EAST), "FLOOD MARKS/ON THE PIER");
    }

    /** On the pier by the north bay. */
    private static void floodMarks(Builder b) {
        Kit pier = Kit.at(b, 3, 98, 126, Direction.EAST);
        Lights.sign(pier, "HIGH WATER/6 APRIL");
        Lights.sign(pier.to(0, 2, 0), "HIGH WATER/17 APRIL");
        Lights.sign(pier.to(0, 4, 0), "HIGHEST/2 MAY/T.");
    }

    // ---------------------------------------------------------------- the switch room, the north end

    private static void switchRoom(Builder b, Kit c) {
        c.fill(10, 99, 123, 15, 99, 126, YELLOW).fill(11, 99, 124, 14, 99, 125, "minecraft:smooth_stone");
        // Switch cabinets with their dials along the north wall, west of the door.
        for (int x = 10; x <= 15; x++) {
            boolean post = x == 10 || x == 13;
            c.fill(x, 100, 123, x, 103, 123, post ? STEEL : "allclear:hull_plate_dark_bevel|minecraft:gray_concrete");
            if (!post) {
                c.hang(x, 102, 124, "minecraft:clock", 0);
                c.set(x, 104, 123, DARKSLAB + "[type=bottom]");
            }
        }
        Lights.sign(c.to(13, 102, 124), "SWITCH ROOM/END OF THE/WHEEL SHAFT");
        Lights.sign(c.to(13, 101, 124), "TO THE WORKS/HALL BELOW");
        c.set(10, 100, 124, POST).set(12, 100, 124, POST);
        Props.draw("tool-cart", Kit.at(b, 15, 100, 128, Direction.SOUTH), 0);
        // The board, east of the door.
        c.fill(22, 100, 123, 27, 104, 123, STEEL).fill(22, 105, 123, 27, 105, 123, ORANGE);
        Lights.sign(c.to(24, 103, 124), "WHERE THE/POWER GOES");
        Lights.sign(c.to(25, 103, 124), "TWELVE WHEELS/NINE ARE BELOW");
        Lights.sign(c.to(23, 102, 124), "FIRST LOOP/ASSEMBLY SHOP/SMELTERY/ORE HALL");
        Lights.sign(c.to(24, 102, 124), "FLUIDS PLANT/GROW ROOM/ACCORD WORKSHOP");
        Lights.sign(c.to(25, 102, 124), "COMPONENT LAB/STORAGE CORE/CREW LOBBY");
        Lights.sign(c.to(26, 102, 124), "DISPATCH");
        for (int x = 23; x <= 26; x++) c.set(x, 104, 124, WARM + "[facing=south,across=true]");
    }

    // ---------------------------------------------------------------- the hall: the old generator, and Tibor's corner

    private static void hall(Builder b, Kit c) {
        // A generator that stands: a drum on a plinth, copper at its coils.
        c.fill(23, 99, 127, 27, 99, 136, YELLOW).fill(24, 99, 128, 26, 99, 135, STEEL);
        c.fill(24, 100, 128, 26, 100, 135, STEEL);
        for (int z = 129; z <= 134; z++) {
            String skin = z == 130 || z == 133 ? "create:copper_casing|minecraft:cut_copper" : PLATE;
            c.fill(24, 101, z, 26, 103, z, skin);
            c.set(24, 103, z, DARKSLAB + "[type=bottom]").set(26, 103, z, DARKSLAB + "[type=bottom]");
        }
        for (int z : new int[]{128, 135}) c.fill(25, 101, z, 25, 102, z, "allclear:hull_vent[facing=" + (z == 128 ? "north" : "south") + "]");
        for (int z : new int[]{131, 132}) c.set(25, 104, z, "minecraft:lightning_rod[facing=up]");
        Lights.sign(Kit.at(b, 23, 102, 131, Direction.WEST), "GENERATOR 1/AT REST");
        // Conduits from the switch room to it, under the ceiling.
        c.fill(13, 106, 124, 25, 106, 124, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
        for (int x : new int[]{13, 19, 25}) c.set(x, 107, 124, "create:metal_girder[axis=y]|minecraft:iron_bars");
        c.fill(25, 106, 125, 25, 106, 131, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars");
        c.set(25, 105, 131, "minecraft:chain[axis=y]");
        // Along the walls.
        Props.draw("lockers", Kit.at(b, 14, 100, 144, Direction.NORTH), 1);
        Props.draw("coat-rail", Kit.at(b, 10, 100, 144, Direction.EAST), 0);
        Props.draw("workbench", Kit.at(b, 28, 100, 144, Direction.NORTH), 2);
        Props.draw("spares-rack", Kit.at(b, 28, 100, 139, Direction.WEST), 0);
        Props.draw("pipe-rack", Kit.at(b, 28, 100, 127, Direction.WEST), 1);
        Props.draw("cable-drum", Kit.at(b, 16, 100, 144, Direction.NORTH), 0);
        Props.draw("fire-point", Kit.at(b, 28, 100, 133, Direction.WEST), 0);
        Props.draw("tea", Kit.at(b, 23, 100, 144, Direction.NORTH), 1);
        Props.draw("sawhorse", Kit.at(b, 24, 100, 138, Direction.SOUTH), 1);
        Props.draw("pallet", Kit.at(b, 23, 100, 140, Direction.SOUTH), 2);
        c.set(15, 106, 126, "minecraft:lantern[hanging=true]").set(15, 106, 129, "minecraft:lantern[hanging=true]").set(15, 107, 129, "minecraft:chain[axis=y]");
        // The second generator, low and opened up: its coils out where Tibor left them.
        c.fill(15, 100, 139, 16, 100, 142, STEEL);
        c.fill(15, 101, 140, 16, 101, 141, "create:copper_casing|minecraft:cut_copper");
        c.fill(15, 101, 139, 16, 101, 139, "allclear:hull_vent[facing=north]").set(15, 101, 142, DARKSLAB + "[type=bottom]");
        c.lay(16, 101, 142, "create:wrench", 1);
        Props.draw("tool-cart", Kit.at(b, 13, 100, 139, Direction.SOUTH), 2);
        c.fill(21, 100, 140, 21, 102, 140, STEEL);
        Lights.sign(Kit.at(b, 21, 102, 139, Direction.NORTH), "POWER HOUSE/WHEELS: WEST/SLUICE: BY THE/GLASS");
    }

    // ---------------------------------------------------------------- outside

    private static void outside(Builder b, Kit c) {
        ControlTower.frontDoor(Kit.at(b, 20, 100, 122, Direction.NORTH), "POWER HOUSE");
        ControlTower.roofVent(c.to(11, 109, 125));
        ControlTower.roofVent(c.to(26, 109, 133));
        ControlTower.roofPipes(c.to(14, 109, 130), 8);
        ControlTower.roofPipes(c.to(14, 109, 136), 8);
        ControlTower.roofHatch(c.to(11, 109, 139));
        ControlTower.roofLamp(c.to(11, 109, 143));
        ControlTower.roofLamp(c.to(27, 109, 124));
        ControlTower.roofHatch(c.to(24, 109, 126));
        ControlTower.roofLamp(c.to(27, 109, 139));
    }
}

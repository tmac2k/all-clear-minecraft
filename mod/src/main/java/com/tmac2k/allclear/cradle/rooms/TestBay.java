package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * T7, Test Bay. Its card is in docs/cradle/rooms.md; Jun's, with Tibor taking notes. A low hall with its west corners cut,
 * and out of its east side a tall buttressed test cell with a chimney over the crater. Between them the blast wall and
 * its long glass slot.
 */
public final class TestBay {
    public static final CradleSpec SPEC = new CradleSpec().hero(116, 102, 133)
            .target("horn lever", 107, 100, 128).target("test stand", 115, 100, 128).target("observation bench", 109, 100, 132)
            .target("parts shelves", 100, 100, 135).target("fuel store", 115, 100, 142).target("safety hooks", 105, 100, 133)
            .clear(108, 99, 123, 110, 102, 139, "the walk from the door to the lift")
            .allow("allclear:hull_plate_dark", "allclear:hull_plate_orange", "create:framed_glass", "chipped:metal_barrel")
            .view("outside-front", 92, 100, 108, 110, 104, 132).view("outside-back", 134, 100, 160, 112, 104, 134)
            .view("bench", 106, 100, 125, 116, 101, 134).view("cell", 115, 100, 127, 116, 101, 134)
            .view("west", 107, 100, 141, 99, 101, 128).view("from-lift", 109, 100, 138, 110, 101, 123)
            .then("T7:horn", (level, at, on, player) -> {
                if (on) level.playSound(null, at, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(1).value(), SoundSource.BLOCKS, 1.5F, 1F);
            });

    private static final String PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", GLASS = "create:framed_glass|minecraft:glass",
            SLAB = "allclear:hull_plate_slab", DARKSLAB = "allclear:hull_plate_dark_slab", IRON = "create:industrial_iron_block|minecraft:iron_block",
            YELLOW = "minecraft:yellow_concrete", AIR = "minecraft:air", BLACK = "minecraft:blackstone", SOOT = "minecraft:polished_blackstone",
            CRACKED = "minecraft:cracked_polished_blackstone_bricks", LAMP = "minecraft:ochre_froglight";

    private TestBay() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);          // the lab's own coordinates
        shell(b, c);
        tower(b, c);
        blastWall(b, c);
        stand(c);
        finds(b, c);
        observation(b, c);
        west(b, c);
        horn(b, c);
        backRooms(b, c);
        outside(b, c);
    }

    // ---------------------------------------------------------------- the low hall

    /** The ground the building stands on, with the two west corners cut and the test cell standing out to the east. */
    private static boolean in(int x, int z) {
        if (z < 122 || z > 145 || x < 97 || x > (z >= 126 && z <= 140 ? 120 : 118)) return false;
        return !(x == 97 && (z <= 123 || z >= 144)) && !(x == 98 && (z == 122 || z == 145));
    }

    private static boolean cell(int x, int z) { return x >= 112 && x <= 120 && z >= 126 && z <= 140; }

    private static boolean liftHouse(int x, int z) { return x >= 106 && x <= 114 && z >= 141; }

    private static void shell(Builder b, Kit c) {
        c.air(98, 100, 123, 119, 104, 144);
        for (int x = 97; x <= 120; x++) for (int z = 122; z <= 145; z++) {
            if (!in(x, z)) continue;
            c.set(x, 99, z, "minecraft:polished_andesite");
            if (cell(x, z)) continue;
            c.set(x, 105, z, PLATE);
            boolean edge = false;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) edge |= !in(x + dx, z + dz);
            if (edge && !liftHouse(x, z)) c.set(x, 106, z, STEEL);
        }
        // The rim round the lift's machine house.
        for (int z = 140; z <= 145; z++) c.set(105, 106, z, STEEL).set(115, 106, z, STEEL);
        c.fill(106, 106, 140, 111, 106, 140, STEEL);
        // The floor: a light walk with the orange line, yellow before the shelves.
        c.fill(108, 99, 122, 110, 99, 139, "minecraft:smooth_stone").fill(109, 99, 122, 109, 99, 139, ORANGE);
        c.fill(101, 99, 124, 101, 99, 143, YELLOW);
        // Walls.
        ControlTower.outerWall(Kit.at(b, 118, 100, 122, Direction.NORTH), 20, 5);
        ControlTower.outerWall(Kit.at(b, 99, 100, 145, Direction.SOUTH), 20, 5);
        ControlTower.outerWall(Kit.at(b, 97, 100, 124, Direction.WEST), 20, 5);
        for (int[] p : new int[][]{{98, 123}, {98, 144}}) c.fill(p[0], 100, p[1], p[0], 104, p[1], ORANGE).set(p[0], 99, p[1], STEEL);
        for (int[] z : new int[][]{{123, 125}, {141, 144}}) {
            c.fill(118, 100, z[0], 118, 104, z[1], PLATE).fill(118, 100, z[0], 118, 100, z[1], STEEL).fill(118, 104, z[0], 118, 104, z[1], ORANGE);
            c.fill(118, 101, z[0] + 1, 118, 102, z[0] + 2, GLASS);
        }
        // Beams, and lamps let into the ceiling between them.
        for (int z : new int[]{126, 131, 136, 141}) c.fill(98, 104, z, 111, 104, z, "minecraft:white_concrete");
        for (int z : new int[]{124, 129, 134, 139, 143}) for (int x : new int[]{100, 105}) c.set(x, 105, z, LAMP);
        for (int z : new int[]{124, 129, 134, 139}) c.set(110, 105, z, LAMP);
        for (int x : new int[]{114, 117}) c.set(x, 105, 124, LAMP).set(x, 105, 142, LAMP);
        for (int x : new int[]{101, 106}) c.set(x, 103, 123, "allclear:light_strip_warm_white[facing=south,across=true]").set(x, 103, 144, "allclear:light_strip_warm_white[facing=north,across=true]");
        for (int z : new int[]{128, 135, 141}) c.set(98, 103, z, "allclear:light_strip_warm_white[facing=east,across=false]");
    }

    // ---------------------------------------------------------------- the test cell

    /** A wall of the cell: orange posts every fourth block, dark bands, a high strip of windows. Never a wide flat patch. */
    private static String cellWall(int u, int y) {
        if (u % 4 == 0) return ORANGE;
        if (y == 99 || y == 100 || y == 104 || y == 107) return STEEL;
        return y == 106 ? GLASS : PLATE;
    }

    private static void tower(Builder b, Kit c) {
        c.air(113, 100, 127, 119, 107, 139);
        for (int y = 99; y <= 107; y++) {
            for (int z = 126; z <= 140; z++) c.set(120, y, z, cellWall(z - 126, y));
            for (int x = 112; x <= 119; x++) c.set(x, y, 126, cellWall(x - 112, y)).set(x, y, 140, cellWall(x - 112, y));
        }
        for (int z : new int[]{128, 137}) c.fill(120, 101, z, 120, 102, z + 1, GLASS);
        // The way in from the north, and the one to the store behind. Glass beside it, so the stand shows from the front door.
        for (int z : new int[]{126, 140}) c.fill(114, 100, z, 117, 103, z, STEEL).fill(114, 103, z, 117, 103, z, ORANGE).air(115, 100, z, 116, 102, z);
        c.fill(112, 101, 126, 114, 104, 126, GLASS).fill(118, 101, 126, 119, 103, 126, GLASS);
        sign(b, 115, 103, 125, Direction.NORTH, "TEST CELL");
        sign(b, 116, 103, 125, Direction.NORTH, "GLASSES ON");
        // Roof, its rim, and the round hole with a grille under a chimney collar.
        c.fill(112, 108, 126, 120, 108, 140, PLATE);
        c.fill(112, 109, 126, 120, 109, 126, STEEL).fill(112, 109, 140, 120, 109, 140, STEEL).fill(112, 109, 126, 112, 109, 140, STEEL).fill(120, 109, 126, 120, 109, 140, STEEL);
        for (int x : new int[]{112, 120}) for (int z : new int[]{126, 140}) c.set(x, 109, z, ORANGE);
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            int far = Math.max(Math.abs(dx), Math.abs(dz)), both = Math.abs(dx) + Math.abs(dz);
            if (far <= 2 && both < 4) c.set(116 + dx, 108, 133 + dz, "createdeco:industrial_iron_trapdoor[half=top,open=false,facing=north]|minecraft:iron_trapdoor[half=top]");
            else if (both < 6) c.fill(116 + dx, 109, 133 + dz, 116 + dx, 111, 133 + dz, STEEL).set(116 + dx, 112, 133 + dz, BLACK);
        }
        // Beams and lamps under the roof.
        for (int z : new int[]{129, 137}) c.fill(113, 107, z, 119, 107, z, PLATE);
        for (int z : new int[]{128, 133, 138}) for (int x : new int[]{113, 119}) c.set(x, 108, z, LAMP);
        for (int z : new int[]{128, 138}) c.set(119, 105, z, "allclear:light_strip_warm_white[facing=west,across=false]").set(113, 105, z, "allclear:light_strip_warm_white[facing=east,across=false]");
        // The floor: light, with one scorched patch round the crater.
        c.fill(113, 99, 127, 119, 99, 139, "minecraft:smooth_stone");
        for (int x = 113; x <= 119; x++) for (int z = 129; z <= 137; z++) {
            int far = Math.abs(x - 116) + Math.abs(z - 133);
            if (far <= 3) c.set(x, 99, z, far == 3 || (x * 5 + z * 3) % 7 == 0 ? CRACKED : SOOT);
        }
        for (int x : new int[]{113, 118}) for (int z : new int[]{128, 138}) c.set(x, 99, z, LAMP);
        // Soot up the east wall, one tall flame of it.
        int[] high = {1, 2, 4, 6, 5, 3, 1};
        for (int i = 0; i < high.length; i++) {
            c.fill(119, 100, 130 + i, 119, 99 + high[i], 130 + i, BLACK);
            if (high[i] > 2) c.set(119, 99 + high[i], 130 + i, SOOT);
        }
    }

    // ---------------------------------------------------------------- the blast wall

    private static void blastWall(Builder b, Kit c) {
        c.fill(112, 99, 127, 112, 107, 139, PLATE).fill(112, 100, 127, 112, 100, 139, STEEL).fill(112, 107, 127, 112, 107, 139, STEEL);
        // Hazard stripes, slanting.
        for (int z = 127; z <= 139; z++) for (int y = 103; y <= 105; y++) c.set(112, y, z, Math.floorMod(z + y, 4) < 2 ? ORANGE : STEEL);
        c.fill(112, 106, 127, 112, 106, 139, GLASS);
        for (int z : new int[]{130, 134, 138}) c.set(112, 106, z, ORANGE);
        // The long slot, scorched round its middle.
        c.fill(112, 101, 127, 112, 102, 138, GLASS);
        c.fill(112, 101, 127, 112, 104, 129, GLASS);          // taller at the corner: the engine shows from the front door
        c.set(112, 103, 132, BLACK).set(112, 103, 133, BLACK).set(112, 103, 134, SOOT).set(112, 100, 133, BLACK).set(112, 100, 134, BLACK);
        // Its thickness: two ribs, a hood over the slot, the bench under it.
        c.fill(111, 100, 139, 111, 103, 139, ORANGE);
        c.fill(111, 103, 127, 111, 103, 138, DARKSLAB + "[type=top]");
        c.fill(111, 100, 127, 111, 100, 138, DARKSLAB + "[type=top]");
        Lights.lamp(Kit.at(b, 111, 104, 132, Direction.WEST), Lights.Lamp.PILOT, 0);
        sign(b, 111, 104, 133, Direction.WEST, "WARNING LAMP");
        sign(b, 111, 104, 128, Direction.WEST, "BLAST WALL/STAND THIS SIDE");
    }

    // ---------------------------------------------------------------- the stand

    private static void stand(Kit c) {
        for (int x : new int[]{114, 118}) for (int z : new int[]{131, 135}) c.fill(x, 100, z, x, 104, z, "create:metal_girder[axis=y]|minecraft:iron_bars");
        for (int x : new int[]{114, 118}) c.fill(x, 104, 132, x, 104, 134, ORANGE);
        for (int z : new int[]{131, 135}) c.fill(115, 104, z, 117, 104, z, ORANGE);
        c.fill(115, 104, 133, 117, 104, 133, ORANGE);
        c.fill(118, 101, 131, 118, 102, 131, IRON);          // a solid stretch of one post: the medal's
        // The drill motor, hung nose down over what it did to the floor.
        c.set(116, 103, 133, "create:fluid_tank|minecraft:copper_block").set(116, 102, 133, "create:fluid_tank|minecraft:copper_block");
        c.set(116, 101, 133, "create:mechanical_drill[facing=down]|minecraft:pointed_dripstone[vertical_direction=down]");
        // Its body: a fat copper drum, three wide, lit from above and from the crater.
        c.fill(115, 103, 132, 117, 103, 134, "minecraft:waxed_copper_block").fill(115, 102, 133, 117, 102, 133, "minecraft:waxed_cut_copper").fill(116, 102, 132, 116, 102, 134, "minecraft:waxed_cut_copper");
        c.set(115, 104, 131, LAMP).set(117, 104, 131, LAMP);          // shining out at the front door
        c.set(116, 105, 133, LAMP).set(115, 104, 133, LAMP).set(117, 104, 133, LAMP);
        // The crater: the floor is gone under the nozzle.
        int[][] hole = {{115, 132}, {115, 133}, {115, 134}, {116, 132}, {116, 133}, {116, 134}, {117, 132}, {117, 133}, {117, 134}, {116, 131}, {117, 135}};
        for (int[] h : hole) {
            c.set(h[0], 99, h[1], AIR);
            c.set(h[0], 98, h[1], (h[0] + h[1]) % 3 == 0 ? CRACKED : BLACK);
        }
        c.set(116, 98, 133, "minecraft:shroomlight").set(116, 99, 131, DARKSLAB + "[type=bottom]");
    }

    // ---------------------------------------------------------------- the finds and the cell's ends

    private static void finds(Builder b, Kit c) {
        c.set(115, 100, 130, STEEL);
        sign(b, 115, 100, 129, Direction.NORTH, "LAKE JUN/FILLS WHEN/IT RAINS");
        // The medal, left on the stand.
        c.lay(118, 102, 130, Direction.NORTH, "createaddition:copper_wire|minecraft:gold_nugget", 0);
        sign(b, 118, 101, 130, Direction.NORTH, "TEST 12");
        // Tibor's good spoon, what is left of it.
        c.set(118, 100, 128, IRON);
        thing(c, 118, 101, 128, "minecraft:iron_nugget", 3, "Tibor's good spoon, melted");
        sign(b, 117, 100, 128, Direction.WEST, "GOOD SPOON/(WAS)/T.");
        Props.draw("fire-point", Kit.at(b, 119, 100, 139, Direction.NORTH), 2);
        c.set(113, 100, 139, "chipped:metal_barrel[facing=north]|minecraft:barrel[facing=north]").put(113, 100, 139, "minecraft:sand*32", "minecraft:iron_nugget*12");
        c.set(113, 101, 139, "minecraft:lantern").set(114, 100, 139, "minecraft:cauldron");
        c.set(113, 100, 127, IRON).set(113, 101, 127, "create:clipboard[face=floor,facing=east]|minecraft:candle");
    }

    // ---------------------------------------------------------------- the observation side

    private static void observation(Builder b, Kit c) {
        for (int z : new int[]{130, 134}) c.set(110, 100, z, "bits_n_bobs:orange_chair[facing=east]|allclear:hull_plate_dark_slab");
        c.set(111, 101, 129, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        c.set(111, 101, 132, "create:clipboard[face=floor,facing=west]|minecraft:candle");
        sign(b, 110, 100, 132, Direction.WEST, "SCORE SHEET/BEST SO FAR: 6");
        c.lay(111, 101, 136, "create:goggles", 1);
        thing(c, 111, 101, 135, "minecraft:paper", 1, "Safety glasses: black outside, clean inside");
        sign(b, 110, 100, 136, Direction.WEST, "TIBOR'S GLASSES/THEY WORKED");
        c.lectern(110, 100, 138, Direction.WEST, book("Score sheet", "T.", "Test 9: flew, briefly. Test 10: flew, sideways. Test 11: my spoon. – T."));
        c.set(111, 101, 138, "minecraft:potted_fern");
    }

    // ---------------------------------------------------------------- the west side: hooks, shelves, bench

    private static void west(Builder b, Kit c) {
        // A screen: glasses on hooks to the walk, tools on its back.
        c.fill(103, 100, 130, 103, 103, 137, STEEL).fill(103, 100, 130, 103, 103, 130, ORANGE).fill(103, 100, 137, 103, 103, 137, ORANGE);
        for (int z : new int[]{131, 133, 135, 136}) {
            c.set(104, 102, z, "minecraft:tripwire_hook[facing=east]");
            if (z != 135) c.lay(104, 101, z, Direction.EAST, "create:goggles", 0);
        }
        sign(b, 104, 103, 133, Direction.EAST, "SAFETY GLASSES");
        sign(b, 104, 103, 135, Direction.EAST, "ONE PAIR OUT");
        String[] tools = {"create:wrench", "minecraft:iron_pickaxe", "minecraft:shears", "minecraft:iron_shovel", "create:super_glue", "minecraft:brush"};
        for (int i = 0; i < 6; i++) c.lay(102, 101 + i % 2, 131 + i, Direction.WEST, tools[i], i % 2 == 0 ? 7 : 0);
        // Along the west wall.
        Props.draw("spares-rack", Kit.at(b, 98, 100, 143, Direction.EAST), 0);
        Props.draw("parts-bins", Kit.at(b, 98, 100, 139, Direction.EAST), 1);
        Props.draw("shelf-unit", Kit.at(b, 98, 100, 135, Direction.EAST), 2);
        Props.draw("workbench", Kit.at(b, 98, 100, 131, Direction.EAST), 0);
        Props.draw("spares-rack", Kit.at(b, 98, 100, 126, Direction.EAST).mirrored(3), 1);
        sign(b, 98, 103, 137, Direction.EAST, "PARTS");
        sign(b, 98, 103, 130, Direction.EAST, "TOOL BENCH");
        // A new nozzle plate, half cut.
        Props.draw("sawhorse", Kit.at(b, 100, 100, 127, Direction.SOUTH), 1);
        // The ends.
        Props.draw("coat-rail", Kit.at(b, 99, 100, 123, Direction.SOUTH), 1);
        Props.draw("first-aid", Kit.at(b, 104, 100, 123, Direction.SOUTH), 2);
        Props.draw("lockers", Kit.at(b, 105, 100, 144, Direction.NORTH), 0);
        Props.draw("cable-drum", Kit.at(b, 100, 100, 144, Direction.NORTH), 1);
        Props.draw("tool-cart", Kit.at(b, 103, 100, 141, Direction.NORTH), 1);
    }

    // ---------------------------------------------------------------- the countdown horn

    private static void horn(Builder b, Kit c) {
        c.fill(105, 99, 126, 107, 99, 129, YELLOW);
        c.set(106, 100, 128, ORANGE).set(106, 101, 128, "minecraft:lever[face=floor,facing=south]").works(106, 101, 128, "T7:horn", How.FLIP);
        sign(b, 106, 100, 127, Direction.NORTH, "COUNTDOWN HORN/PULL THE LEVER");
        c.fill(105, 100, 128, 105, 102, 128, IRON).set(105, 103, 128, "supplementaries:speaker_block[facing=north]|minecraft:note_block");
        Lights.note(Kit.at(b, 105, 102, 127, Direction.NORTH), "THREE BLASTS/THEN ONE/BIG ONE/JUN");
        // The warning lamps: two in the stripes, two on the stand, four on the roof.
        for (int[] l : new int[][]{{112, 104, 129}, {112, 104, 137}, {114, 105, 131}, {118, 105, 135}, {112, 110, 126}, {112, 110, 140}, {120, 110, 126}, {120, 110, 140}})
            c.shows(l[0], l[1], l[2], "T7:horn", "minecraft:orange_stained_glass", "minecraft:shroomlight");
    }

    // ---------------------------------------------------------------- north of the cell, and the store behind it

    private static void backRooms(Builder b, Kit c) {
        Props.draw("bench-seat", Kit.at(b, 112, 100, 123, Direction.SOUTH), 2);
        Props.draw("bins", Kit.at(b, 115, 100, 123, Direction.SOUTH), 0);
        Props.draw("fuel-store", Kit.at(b, 117, 100, 144, Direction.NORTH), 0);
        Props.draw("gas-bottles", Kit.at(b, 114, 100, 144, Direction.NORTH), 1);
        Props.draw("crate-stack", Kit.at(b, 112, 100, 141, Direction.SOUTH), 0);
        sign(b, 117, 102, 141, Direction.SOUTH, "FUEL AND/SPARE NOZZLES");
        // At the lift: which way, and what this is.
        c.fill(106, 100, 137, 106, 102, 137, ORANGE);
        sign(b, 106, 102, 138, Direction.SOUTH, "TEST BAY/ENGINE TESTS/DOOR AHEAD");
        sign(b, 109, 103, 123, Direction.SOUTH, "TEST BAY/WAY OUT");
    }

    // ---------------------------------------------------------------- outside

    private static void outside(Builder b, Kit c) {
        ControlTower.frontDoor(Kit.at(b, 110, 100, 122, Direction.NORTH), "TEST BAY/ENGINE TESTS");
        // Buttresses against the blast, on the cell's outer side.
        for (int z : new int[]{126, 130, 136, 140}) {
            c.fill(121, 99, z, 121, 104, z, STEEL).set(121, 105, z, ORANGE).set(121, 106, z, DARKSLAB + "[type=bottom]");
        }
        ControlTower.roofVent(c.to(100, 106, 127));
        ControlTower.roofVent(c.to(100, 106, 139));
        // The water tank that drowns the noise, up on legs: the building's other landmark.
        for (int x : new int[]{100, 103}) for (int z : new int[]{131, 134}) c.fill(x, 106, z, x, 107, z, "create:metal_girder[axis=y]|minecraft:iron_bars");
        c.fill(100, 108, 131, 103, 110, 134, PLATE).fill(100, 109, 131, 103, 109, 134, ORANGE);
        for (int x : new int[]{100, 103}) for (int z : new int[]{131, 134}) c.set(x, 110, z, AIR);
        ControlTower.roofPipes(c.to(104, 106, 133), 7);
        ControlTower.roofHatch(c.to(106, 106, 126));
        ControlTower.roofLamp(c.to(99, 106, 124));
        ControlTower.roofLamp(c.to(99, 106, 143));
        ControlTower.roofVent(c.to(114, 106, 123));
    }

    // ---------------------------------------------------------------- things

    private static void sign(Builder b, int x, int y, int z, Direction face, String text) {
        Lights.sign(Kit.at(b, x, y, z, face), text);
    }

    /** Something lying there with a name to be read when looked at. */
    private static void thing(Kit c, int x, int y, int z, String item, int spin, String name) {
        var p = c.spot(x, y, z);
        ItemStack stack = Kit.item(item);
        if (stack.isEmpty() || !c.b.inChunk(p.getX(), p.getY(), p.getZ())) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new ItemFrame(c.b.level().getLevel(), c.b.world(p.getX(), p.getY(), p.getZ()), Direction.UP);
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        c.b.level().addFreshEntity(f);
    }

    private static ItemStack book(String title, String author, String page) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 0,
                java.util.List.of(Filterable.passThrough((Component) Component.literal(page))), true));
        return book;
    }
}

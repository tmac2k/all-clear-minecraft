package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Lights.Lamp;
import com.tmac2k.allclear.cradle.kit.Shells;
import com.tmac2k.allclear.cradle.kit.Shells.Bay;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;

/**
 * W1, Dispatch. Its card is in docs/cradle/rooms.md. From the door, looking north: the map of the lab on the west wall with
 * the lever desk before it, the lift ahead, Gudrun's glass office to its right, the waiting bench and parcel shelf on the
 * east wall. Each lever on the desk lights one Works room's lamp on the map.
 */
public final class Dispatch {
    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange",
            IRON = "create:industrial_iron_block", PIPE = "create:glass_fluid_pipe[axis=y]", GIRDER = "create:metal_girder[axis=y]", TOP = "allclear:hull_plate_slab[type=top]",
            DTOP = "allclear:hull_plate_dark_slab[type=top]", VENT = "allclear:hull_vent", WARM = "allclear:light_strip_warm_white", BOX = "create:cardboard_block";

    /** The Works rooms, in the levers' order. */
    private static final String[] ROOMS = {"DISPATCH", "FIRST LOOP", "ASSEMBLY SHOP", "SMELTERY", "ORE HALL", "FLUIDS PLANT", "CREW LOBBY", "GROW ROOM", "ACCORD WORKSHOP", "COMPONENT LAB", "STORAGE CORE"};

    private static final String[] NAMES = {"Dispatch, where you are", "the First Loop. Andesite alloy", "the Assembly Shop. Machine parts", "the Smeltery. Ingots", "the Ore Hall. Crushing and washing", "the Fluids Plant", "the Crew Lobby", "the Grow Room. Food", "the Accord Workshop", "the Component Lab. Circuits", "the Storage Core. Room for everything"};

    public static final CradleSpec SPEC = told(new CradleSpec()
            .hero(10, 74, 100)
            .clear(16, 70, 96, 20, 78, 108, "the way in, and room to see the whole map from")
            .clear(17, 70, 93, 19, 72, 95, "in front of the lift")
            .target("lever desk", 17, 70, 98).target("behind the desk", 12, 70, 100).target("office", 23, 70, 93).target("bench", 24, 70, 101)
            .target("screen square", 12, 70, 91).target("ticker square", 14, 70, 92)
            .view("map", 20, 70, 100, 10, 74, 100).view("desk", 17, 70, 106, 13, 71, 97).view("office", 22, 70, 99, 24, 71, 89).view("bench", 17, 70, 100, 26, 72, 104)
            .view("squares", 12, 70, 97, 13, 72, 88));

    /** Each lever says where its room is. */
    private static CradleSpec told(CradleSpec s) {
        for (int i = 0; i < 11; i++) s.then("W1:map" + (i + 1), com.tmac2k.allclear.cradle.CradleControls.answers(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 0.8F + i * 0.1F,
                "Door " + (i + 1) + ", " + (i < 5 ? "north" : "south") + " side of the main hall: " + NAMES[i], null));
        return s;
    }

    private Dispatch() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, 9, 69, 87, 27, 79, 110, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);                 // the lab's own coordinates
        floor(h);
        ceiling(h);
        walls(b, r, h);
        lift(h);
        map(Shells.wallOf(b, r, Direction.WEST), h);
        desk(h);
        squares(b, h);
        office(b, r, h);
        waiting(b, r);
    }

    // ---------------------------------------------------------------- floor and roof

    private static void floor(Kit h) {
        for (int x = 10; x <= 26; x++) for (int z = 88; z <= 109; z++) {
            boolean edge = x == 10 || x == 26 || z == 88 || z == 109;
            h.set(x, 69, z, edge ? DARK : x == 24 || x == 16 && z < 97 ? ORANGE : "minecraft:polished_deepslate");
        }
        // The track from the door to the desk.
        for (int x = 16; x <= 20; x++) for (int z = 98; z <= 108; z++) {
            boolean way = z >= 102 ? x >= 17 && x <= 19 : x <= 19;
            if (z >= 102 && z <= 103 && x == 16) way = true;
            if (!way) continue;
            h.set(x, 70, z, "minecraft:gray_carpet");
        }
        // Cables under grating, from the foot of the map into the desk.
        for (int z : new int[]{96, 99, 102, 105}) for (int x = 11; x <= 13; x++) h.set(x, 69, z, "bits_n_bobs:industrial_grating|minecraft:iron_block");
    }

    private static void ceiling(Kit h) {
        h.fill(10, 79, 88, 26, 79, 109, PALE);
        // Orange portals across, a dark spine down the middle, a run of pipe and a duct either side.
        for (int z : new int[]{93, 98, 103, 108}) {
            h.fill(11, 78, z, 25, 78, z, ORANGE).set(25, 77, z, ORANGE);
            if (z == 93) h.air(16, 78, z, 20, 78, z);
            Lights.lamp(h.to(24, 77, z), Lamp.CEILING, 0);
            if (z == 93 || z == 108) h.set(11, 77, z, ORANGE);
        }
        for (int z = 89; z <= 108; z++) {
            if (z % 5 == 3) continue;
            h.set(18, 78, z, z % 5 == 0 ? "oritech:ceiling_light[face=ceiling,facing=south]" : IRON);
            h.set(14, 78, z, z % 5 == 1 ? "oritech:ceiling_light[face=ceiling,facing=south]" : "create:glass_fluid_pipe[axis=z]");
            h.set(22, 78, z, z % 5 == 1 ? "oritech:ceiling_light[face=ceiling,facing=south]" : "createdeco:iron_sheet_metal[axis=z]");
        }
        for (int z = 95; z <= 106; z += 5) for (int x : new int[]{16, 20}) h.set(x, 78, z, WARM + "[facing=down,across=true]");
    }

    // ---------------------------------------------------------------- walls

    private static void walls(Builder b, Box r, Kit h) {
        Kit east = Shells.wallOf(b, r, Direction.EAST), south = Shells.wallOf(b, r, Direction.SOUTH), west = Shells.wallOf(b, r, Direction.WEST), north = Shells.wallOf(b, r, Direction.NORTH);
        for (Kit w : new Kit[]{east, west}) w.fill(0, 0, -1, 21, 8, -1, DARK).fill(0, 0, 0, 21, 8, 0, PALE).fill(0, 0, 0, 21, 0, 0, DARK);
        for (Kit w : new Kit[]{north, south}) w.fill(0, 0, -1, 16, 8, -1, DARK).fill(0, 0, 0, 16, 8, 0, PALE).fill(0, 0, 0, 16, 0, 0, DARK);

        // West, north of the map: pipes.
        Shells.bay(west.to(17, 0, 0), 4, 9, Style.WORKS, Bay.PIPES);
        // East: bare steel at the south end.
        Shells.bay(east.to(21, 0, 0), 1, 9, Style.WORKS, Bay.GIRDERS);

        // South: the door, its two ports, and a bay in each corner.
        Shells.bay(south.to(0, 0, 0), 3, 9, Style.WORKS, Bay.PANEL);
        Shells.bay(south.to(14, 0, 0), 3, 9, Style.WORKS, Bay.LOCKERS);
        Shells.door(south.to(6, 0, 0), 5, 4, 9, Style.WORKS, "minecraft:orange_concrete", "DISPATCH");
        Works.portFrame(south.to(12, 0, 0), true, DARK);
        Works.portFrame(south.to(4, 0, 0), false, DARK);
        // The hall's shaft, water and power come through over the ports.
        south.set(12, 4, 0, "create:shaft[axis=z]").set(12, 4, 1, "createdeco:industrial_iron_hull[facing=south]|minecraft:iron_block");
        south.set(4, 4, 0, "create:copper_casing").set(4, 4, 1, "create:copper_valve_handle[facing=south]");
        south.set(12, 6, 0, "factory_blocks:metalbox").set(12, 6, 1, "createdeco:decal_electrical[face=wall,facing=south]");
        for (int u : new int[]{3, 13}) south.fill(u, 4, 0, u, 8, 0, Style.WORKS.rib()).fill(u, 4, 1, u, 7, 1, GIRDER);
        for (int u : new int[]{4, 5, 11, 12}) south.set(u, 7, 0, VENT + "[facing=south]");
        south.fill(4, 5, 1, 5, 5, 1, TOP).fill(11, 5, 1, 12, 5, 1, TOP);
        // The barrel table by the way out.
        south.set(3, 0, 1, "chipped:metal_barrel[facing=up]").lay(3, 1, 1, "minecraft:paper", 1);

        // Upper walls: posts and vents, and inside the office a ledge, so no sheet of white stands anywhere.
        for (int u : new int[]{3, 8, 13, 18}) {
            east.fill(u, 0, 0, u, 8, 0, Style.WORKS.rib());
            if (u < 8) east.set(u, 0, 1, Style.WORKS.stairs() + "[facing=north,half=bottom]").set(u, 7, 1, Style.WORKS.stairs() + "[facing=north,half=top]");
            Lights.lamp(east.to(u, 3, 1), Lamp.STRIP, 0);
        }
        for (int u = 0; u <= 21; u++) {
            if (u % 5 == 3) continue;
            if (u < 8) east.set(u, 5, 1, TOP);
            if (u % 5 == 0 || u % 5 == 1) east.set(u, 7, 0, VENT + "[facing=south]");
        }
    }

    /** The lift's sides, over the marked square and beside the office. Its front is drawn by Lifts, which needs x 16..20, z 92..94. */
    private static void lift(Kit h) {
        // Its west side, over the marked square.
        h.fill(15, 73, 89, 15, 73, 92, TOP).fill(15, 74, 90, 15, 78, 90, PIPE).fill(15, 74, 92, 15, 78, 92, GIRDER).set(15, 76, 89, VENT + "[facing=west]");
        h.set(15, 75, 91, "factory_blocks:metalbox").set(15, 74, 91, "createaddition:connector[facing=east]|minecraft:lightning_rod");
        h.fill(15, 70, 92, 15, 72, 92, PIPE).set(15, 71, 92, "create:copper_casing");
    }

    // ---------------------------------------------------------------- the map

    /**
     * A floor plan of the Works level, flat on the wall, south on the left: the five north rooms over the Spine, the six south
     * rooms under it, and under those a strip for the Hot Level and the Deep. A room's square is white until its lever is down.
     */
    private static final int[] NORTH = {105, 103, 101, 99, 96}, SOUTH = {105, 103, 101, 99, 97, 95};

    private static void map(Kit west, Kit h) {
        h.fill(10, 72, 94, 10, 77, 106, "minecraft:black_concrete").fill(10, 75, 94, 10, 75, 106, "minecraft:orange_concrete");
        h.fill(10, 72, 101, 10, 72, 106, "minecraft:yellow_concrete").fill(10, 72, 94, 10, 72, 99, "minecraft:deepslate");
        for (int i = 0; i < 11; i++) {
            boolean north = i < 5;
            int z = north ? NORTH[i] : SOUTH[i - 5], y = north ? 76 : 74;
            h.set(10, y, z, "minecraft:light_gray_concrete").shows(10, y, z, "W1:map" + (i + 1), "minecraft:light_gray_concrete", "minecraft:ochre_froglight");
            number(h, north ? 77 : 73, z, Integer.toString(i + 1));
        }
        number(h, 72, 104, "HOT");
        number(h, 72, 96, "DEEP");
        number(h, 75, 100, "SPINE");
        // Its frame, the sill, and the lit trough over it.
        for (int u : new int[]{2, 16}) {
            west.fill(u, 0, 0, u, 8, 0, ORANGE).fill(u, 1, 1, u, u == 2 ? 1 : 7, 1, GIRDER).set(u, 0, 1, Style.WORKS.stairs() + "[facing=north,half=bottom]");
            Lights.lamp(west.to(u, 3, 1), Lamp.STRIP, 0);
        }
        west.fill(3, 8, 0, 15, 8, 0, DARK).fill(3, 8, 1, 15, 8, 1, WARM + "[facing=down,across=true]");
        west.fill(3, 1, 1, 15, 1, 1, DTOP).fill(3, 1, 0, 15, 1, 0, IRON);
        number(h, 78, 100, "DISPATCH/LAB MAP");
        // The cables, down to the floor.
        for (int u = 3; u <= 15; u++) {
            if (u % 2 == 0) west.set(u, 0, 1, "minecraft:chain[axis=y]");
            else west.set(u, 0, 0, "factory_blocks:metalbox");
        }
        // South of the map, where the south end was rubbed out and drawn again.
        west.hang(3, 3, 1, "minecraft:string", 0).hang(3, 4, 1, "minecraft:string", 1).hang(1, 4, 1, "minecraft:lead", 1);
        Lights.note(west.to(1, 3, 1), "REDRAWN I.P.");
    }

    /** A glowing sign on the map's wall. */
    private static void number(Kit h, int y, int z, String text) { Lights.sign(Kit.at(h.b, 11, y, z, Direction.EAST), text); }

    // ---------------------------------------------------------------- the desk

    /** Eleven levers in a row, numbered on the desk's front as the map is: 1 at the left hand of whoever stands there. */
    private static void desk(Kit h) {
        for (int i = 0; i < 11; i++) {
            int z = 105 - i;
            // The top and the front change from seat to seat: a desk added to as the lab grew.
            h.set(14, 70, z, i % 3 == 2 ? "minecraft:smooth_quartz" : PALE).set(15, 70, z, i % 2 == 0 ? PALE : i % 4 == 1 ? "minecraft:smooth_quartz" : "minecraft:quartz_bricks");
            h.set(14, 71, z, "minecraft:lever[face=floor,facing=west]").works(14, 71, z, "W1:map" + (i + 1), How.FLIP);
            h.set(13, 70, z, i % 3 == 2 ? DTOP : "allclear:hull_plate_dark_stairs[facing=east,half=top]");
            Lights.sign(Kit.at(h.b, 16, 70, z, Direction.EAST), (i + 1) + "/" + ROOMS[i]);
        }
        for (int z : new int[]{94, 106}) h.set(14, 70, z, ORANGE).set(14, 71, z, "createdeco:yellow_industrial_iron_lamp[facing=up,lit=true,inverted=true]");
        // The one chair with a cushion.
        h.set(17, 70, 100, "bits_n_bobs:orange_chair[facing=west]|create:orange_seat");
    }

    // ---------------------------------------------------------------- the marked squares

    private static void squares(Builder b, Kit h) {
        String[] names = {"SCREEN", "STOCK TICKER"};
        int[] at = {11, 14};
        for (int i = 0; i < 2; i++) {
            Kit p = Kit.at(b, at[i], 70, 89, Direction.SOUTH);
            Works.square(p, 2, 3, names[i]);
            Works.hookups(p.to(0, 0, -1));
        }
        h.fill(13, 70, 88, 13, 78, 88, Style.WORKS.rib()).fill(13, 71, 89, 13, 72, 89, GIRDER).fill(13, 74, 89, 13, 76, 89, GIRDER);
        h.set(13, 70, 89, Style.WORKS.stairs() + "[facing=north,half=bottom]");
        Lights.lamp(h.to(13, 73, 89), Lamp.STRIP, 0);
        h.fill(11, 74, 89, 12, 74, 89, TOP).fill(14, 74, 89, 15, 74, 89, TOP);
        h.fill(11, 75, 88, 12, 76, 88, VENT + "[facing=south]").fill(14, 75, 89, 14, 78, 89, PIPE).set(14, 76, 89, "create:copper_casing").fill(11, 77, 89, 12, 77, 89, "create:glass_fluid_pipe[axis=x]");
        Lights.lamp(h.to(12, 73, 89), Lamp.BULKHEAD, 0);
        h.fill(11, 75, 89, 12, 75, 89, "createdeco:industrial_iron_trapdoor[facing=south,half=bottom,open=false]");
    }

    // ---------------------------------------------------------------- Gudrun's office

    private static void office(Builder b, Box r, Kit h) {
        // The glass front: iron posts, a way in two wide, an orange head.
        for (int x = 21; x <= 25; x++) {
            boolean way = x == 22 || x == 23;
            if (!way) h.set(x, 70, 95, DARK).fill(x, 71, 95, x, 72, 95, "connectedglass:borderless_glass|minecraft:glass");
            h.set(x, 73, 95, ORANGE);
        }
        h.fill(21, 74, 95, 25, 74, 95, "createdeco:industrial_iron_bars|minecraft:iron_bars").fill(21, 75, 95, 25, 75, 95, TOP);
        // The lift's side: spares on iron shelves.
        h.fill(21, 70, 89, 21, 70, 91, "chipped:metal_barrel[facing=east]").fill(21, 72, 89, 21, 72, 91, DTOP);
        h.set(21, 71, 89, "supplementaries:jar[facing=south]").put(21, 71, 89, "minecraft:iron_nugget*9").set(21, 71, 91, "allclear:lab_case[facing=east]");
        h.fill(21, 74, 89, 21, 78, 89, PIPE).fill(21, 74, 92, 21, 78, 92, GIRDER).set(21, 73, 90, "factory_blocks:metalbox").fill(21, 75, 90, 21, 75, 91, VENT + "[facing=east]");
        h.fill(21, 70, 93, 21, 73, 93, ORANGE);
        // Her desk under the rota.
        h.set(22, 70, 89, IRON).fill(23, 70, 89, 24, 70, 89, TOP).set(25, 70, 89, "chipped:metal_barrel[facing=south]").put(25, 70, 89, "minecraft:paper*12", "minecraft:arrow*4");
        h.set(23, 70, 91, "allclear:hull_plate_dark_stairs[facing=south,half=bottom]");
        h.set(22, 71, 89, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[candles=2,lit=true]");
        thing(h, 23, 71, 89, "create:builders_tea", 0, "Cold white mug");
        thing(h, 24, 71, 89, "minecraft:arrow", 5, "A sharp pencil");
        h.set(25, 71, 89, "supplementaries:globe_sepia[facing=south]|minecraft:flower_pot");
        // The rota board, and what she wrote.
        h.fill(22, 71, 88, 25, 75, 88, DARK);
        Lights.sign(h.to(23, 74, 89), "LAST WEEK/SEVEN NAMES/ALL SHIFTS/DONE. G.A.");
        Lights.note(h.to(22, 73, 89), "Asplund./Lakatos. Prys./Arrieta./Tuimavave.");
        Lights.note(h.to(23, 73, 89), "Guha. Arakaki./All shifts/worked./Nobody late.");
        Lights.note(h.to(24, 73, 89), "I checked/twice./G.A.");
        h.fill(22, 75, 89, 25, 75, 89, WARM + "[facing=down,across=true]").set(25, 73, 89, "create:clipboard[face=wall,facing=south]");
        h.fill(22, 76, 89, 25, 76, 89, TOP).fill(22, 77, 88, 25, 77, 88, VENT + "[facing=south]");
        // The spare lever, in its own drawer.
        Works.drawer(h.to(25, 70, 92).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_90), 1, true, "minecraft:lever*1");
        // The bet on the second ship, by day, on the office's east wall.
        h.fill(26, 71, 90, 26, 73, 94, DARK);
        Kit e = Shells.wallOf(b, r, Direction.EAST);
        Lights.note(e.to(3, 2, 1), "Ship two/arrives on:/Gudrun 30./Tibor 35.");
        Lights.note(e.to(4, 2, 1), "Ioan 30,/please./Lupe 31./Sefa 33.");
        Lights.note(e.to(5, 2, 1), "Jun 28./Pranab: late.");
        e.fill(3, 1, 1, 5, 1, 1, TOP);
        h.lay(25, 71, 92, "minecraft:paper", 1).set(25, 70, 94, "minecraft:potted_fern");
        h.set(23, 78, 91, "minecraft:chain[axis=y]").set(23, 77, 91, "minecraft:chain[axis=y]").set(23, 76, 91, "minecraft:lantern[hanging=true]");
        h.set(22, 70, 92, "minecraft:orange_carpet").set(23, 70, 92, "minecraft:orange_carpet").set(24, 70, 92, "minecraft:white_carpet");
    }

    /** A find on a table, with its name on it. */
    private static void thing(Kit p, int x, int y, int z, String item, int spin, String name) {
        var s = p.spot(x, y, z);
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(name));
        var f = new net.minecraft.world.entity.decoration.ItemFrame(p.b.level().getLevel(), p.b.world(s.getX(), s.getY(), s.getZ()), Direction.UP);
        var tag = new net.minecraft.nbt.CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        p.b.level().addFreshEntity(f);
    }

    // ---------------------------------------------------------------- waiting

    /** The hand on the east wall: u = z - 88. */
    private static void waiting(Builder b, Box r) {
        Kit e = Shells.wallOf(b, r, Direction.EAST);
        // The bench, its back on the wall.
        for (int u = 11; u <= 14; u++) e.set(u, 0, 1, u == 13 ? "create:white_seat" : "create:orange_seat").set(u, 1, 0, "allclear:hull_plate_dark_stairs[facing=north,half=top]");
        e.set(15, 0, 1, "chipped:metal_barrel[facing=up]").set(15, 1, 1, "minecraft:potted_red_tulip");
        Lights.sign(e.to(10, 2, 1), "PLEASE WAIT");
        // Where people wait: a shallow lit notice panel.
        e.fill(9, 3, 0, 15, 4, 0, "minecraft:smooth_quartz").fill(9, 2, 0, 15, 2, 0, DARK).fill(9, 5, 0, 15, 5, 0, WARM + "[facing=south,across=true]");
        e.hang(9, 3, 1, "minecraft:paper", 1).hang(11, 4, 1, "minecraft:map", 0).hang(12, 3, 1, "minecraft:paper", 7).hang(15, 3, 1, "minecraft:paper", 0);
        e.set(14, 4, 1, "create:clipboard[face=wall,facing=south]");
        // The parcel shelf.
        for (int u : new int[]{16, 20}) e.fill(u, 0, 1, u, 3, 1, GIRDER);
        e.fill(17, 1, 1, 19, 1, 1, DTOP).fill(17, 3, 1, 19, 3, 1, DTOP);
        e.set(17, 0, 1, BOX).set(18, 0, 1, "supplementaries:sack").set(19, 0, 1, BOX);
        e.set(17, 2, 1, "allclear:lab_case[facing=south]").set(18, 2, 1, BOX).set(19, 2, 1, "farmersdelight:wooden_basket[facing=up]");
        e.set(18, 4, 1, "supplementaries:jar[facing=south]").put(18, 4, 1, "minecraft:string*9");
        e.lay(17, 4, 1, "minecraft:name_tag", 1).lay(19, 4, 1, "minecraft:leather", 2);
    }
}

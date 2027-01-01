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
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * T1, Control Tower: the first building on the terrace, and the pattern for the others. Its card is in
 * docs/cradle/rooms.md, its keeper, Gudrun, in story.md.
 *
 * <p>Outside: a low white hall with orange corners, a slim white stem, and on it the wide glass cab with an orange ring
 * above and below and the beacon on its roof. Inside: the hall (reception, the model of the lab, the lift), a stair two
 * wide up the stem, the radio room halfway and the watch room at the top.
 *
 * <p>Everything is written in the lab's own coordinates. The shared parts for the other buildings are
 * {@link #outerWall}, {@link #flatRoof}, {@link #frontDoor}, {@link #roofVent}, {@link #roofPipes}, {@link #roofHatch}
 * and {@link #roofLamp}.
 */
public final class ControlTower {
    public static final CradleSpec SPEC = new CradleSpec().hero(18, 102, 93)
            .target("radio room", 18, 111, 101).target("watch room", 18, 120, 104).target("beacon lever", 16, 120, 105)
            .target("model", 23, 100, 107).target("reception", 11, 100, 103)
            .clear(16, 99, 93, 20, 102, 109, "the way from the door to the lift")
            .view("outside-front", 2, 100, 117, 18, 113, 101).view("outside-back", 34, 100, 81, 18, 113, 101)
            .view("cab", 18, 120, 97, 18, 121, 110).view("radio", 18, 111, 104, 17, 112, 96)
            .view("stair", 15, 100, 108, 15, 105, 98).view("from-lift", 18, 100, 94, 18, 101, 109);

    static final String PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", GLASS = "create:framed_glass|minecraft:glass",
            SLAB = "allclear:hull_plate_slab", DARKSLAB = "allclear:hull_plate_dark_slab", DARKSTAIRS = "allclear:hull_plate_dark_stairs",
            WARM = "allclear:light_strip_warm_white", GLOW = "allclear:light_strip_orange", BARS = "minecraft:iron_bars",
            YELLOW = "minecraft:yellow_concrete", AIR = "minecraft:air", TALL = "create:vertical_framed_glass|minecraft:glass";

    private ControlTower() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);          // the lab's own coordinates
        hall(b, c);
        stem(b, c);
        cab(c);
        stair(c);
        furnishHall(b, c);
        radio(c);
        watch(b, c);
        outside(b, c);
    }

    // ---------------------------------------------------------------- shared parts for the terrace's buildings

    /**
     * One outer wall, seen from outside: the hand is at its bottom left cell, in the wall itself, looking out. Orange
     * posts at both ends, a dark plinth, windows three wide between white piers, a white head and an orange band on top.
     */
    static void outerWall(Kit p, int length, int high) {
        p.fill(0, 0, 0, length - 1, 0, 0, STEEL).fill(0, 1, 0, length - 1, high - 1, 0, PLATE).fill(0, high - 1, 0, length - 1, high - 1, 0, ORANGE);
        int bays = Math.max(0, (length - 3) / 4), from = (length - (bays * 4 - 1)) / 2;
        for (int i = 0; i < bays; i++) if (high > 3) p.fill(from + i * 4, 1, 0, from + i * 4 + 2, high - 3, 0, GLASS);
        for (int u : new int[]{0, length - 1}) p.fill(u, 0, 0, u, high - 1, 0, ORANGE);
    }

    /** A flat roof at height {@code y} with a low rim round it and orange stubs at the corners. Lab coordinates. */
    static void flatRoof(Kit c, int x0, int z0, int x1, int z1, int y) {
        c.fill(x0, y, z0, x1, y, z1, PLATE);
        c.fill(x0, y + 1, z0, x1, y + 1, z0, STEEL).fill(x0, y + 1, z1, x1, y + 1, z1, STEEL).fill(x0, y + 1, z0, x0, y + 1, z1, STEEL).fill(x1, y + 1, z0, x1, y + 1, z1, STEEL);
        for (int x : new int[]{x0, x1}) for (int z : new int[]{z0, z1}) c.set(x, y + 1, z, ORANGE);
    }

    /**
     * A front door three wide and three high: the hand is at the gap's bottom left, in the wall, looking out. Orange posts,
     * a hood, a lamp at each side and the building's name over it. The door itself is cut by the site.
     */
    static void frontDoor(Kit p, String name) {
        for (int u : new int[]{-1, 3}) p.fill(u, 0, 0, u, 5, 0, ORANGE).set(u, 2, 1, GLOW + "[facing=south,across=false]");
        p.fill(0, 3, 0, 2, 3, 0, ORANGE).fill(0, 4, 0, 2, 5, 0, PLATE).fill(-1, 3, 1, 3, 3, 1, DARKSLAB + "[type=top]").fill(-1, 3, 2, 3, 3, 2, DARKSLAB + "[type=top]");
        Lights.sign(p.to(1, 4, 1), name);
    }

    /** A vent box for a roof: the hand stands on the roof, looking south. */
    static void roofVent(Kit p) { p.fill(0, 0, 0, 1, 0, 0, STEEL).fill(0, 1, 0, 1, 1, 0, "allclear:hull_vent[facing=up]"); }

    /** A run of pipe {@code length} long along u, lifted off the roof at both ends. */
    static void roofPipes(Kit p, int length) {
        p.set(0, 0, 0, STEEL).set(length - 1, 0, 0, STEEL).fill(0, 1, 0, length - 1, 1, 0, "create:metal_girder[axis=x,x=true]|minecraft:lightning_rod[facing=east]");
    }

    static void roofHatch(Kit p) { p.fill(0, 0, 0, 1, 0, 0, "createdeco:industrial_iron_trapdoor[half=bottom,open=false,facing=south]|minecraft:iron_trapdoor"); }

    static void roofLamp(Kit p) { p.set(0, 0, 0, BARS).set(0, 1, 0, "minecraft:lantern"); }

    // ---------------------------------------------------------------- the entrance hall, y 100..105

    private static void hall(Builder b, Kit c) {
        c.air(10, 100, 88, 26, 105, 109);
        // The floor: one dark field, a dark edge, and the orange line from the door to the lift.
        c.fill(9, 99, 87, 27, 99, 110, STEEL).fill(11, 99, 89, 25, 99, 108, "minecraft:polished_deepslate");
        c.fill(17, 99, 93, 19, 99, 109, "minecraft:smooth_stone").fill(18, 99, 93, 18, 99, 109, ORANGE);
        outerWall(Kit.at(b, 9, 100, 110, Direction.SOUTH), 19, 6);
        outerWall(Kit.at(b, 27, 100, 87, Direction.NORTH), 19, 6);
        outerWall(Kit.at(b, 9, 100, 87, Direction.WEST), 24, 6);
        outerWall(Kit.at(b, 27, 100, 110, Direction.EAST), 24, 6);
        flatRoof(c, 9, 87, 27, 110, 106);
        // The stem rises open out of the hall; its four corners stand on orange posts.
        c.air(14, 106, 96, 22, 107, 106);
        for (int x : new int[]{13, 23}) for (int z : new int[]{95, 107}) c.fill(x, 100, z, x, 106, z, ORANGE);
        // The lift house stands through the roof: the ceiling is a block lower under it and the roof is open round it.
        c.air(15, 106, 87, 23, 107, 91).fill(15, 105, 88, 23, 105, 91, PLATE);
        c.fill(14, 107, 87, 14, 107, 92, DARKSLAB).fill(24, 107, 87, 24, 107, 92, DARKSLAB).fill(15, 107, 92, 23, 107, 92, DARKSLAB);
        // Beside the shaft a plant cupboard, shut.
        c.fill(21, 100, 88, 23, 104, 91, PLATE).fill(21, 100, 91, 21, 104, 91, ORANGE);
        // Long lamps let into the ceiling, over either side.
        for (int z = 94; z <= 104; z += 5) for (int x : new int[]{11, 25}) c.fill(x, 106, z, x, 106, z + 1, WARM + "[facing=down,across=false]");
        c.fill(17, 106, 108, 19, 106, 108, WARM + "[facing=down,across=true]").fill(11, 106, 108, 12, 106, 108, WARM + "[facing=down,across=true]").fill(24, 106, 108, 25, 106, 108, WARM + "[facing=down,across=true]");
        for (int x : new int[]{11, 12, 15, 24, 25}) c.set(x, x == 15 ? 105 : 106, 89, WARM + "[facing=down,across=true]");
        // Orange beams across the two sides.
        for (int z : new int[]{92, 101}) c.fill(10, 105, z, 12, 105, z, ORANGE).fill(24, 105, z, 26, 105, z, ORANGE);
    }

    // ---------------------------------------------------------------- the stem, y 107..118

    private static void stem(Builder b, Kit c) {
        c.air(14, 106, 96, 22, 118, 106);
        for (Kit p : new Kit[]{Kit.at(b, 13, 107, 107, Direction.SOUTH), Kit.at(b, 23, 107, 95, Direction.NORTH)}) {
            p.fill(0, 0, 0, 10, 11, 0, PLATE);
            p.fill(4, 1, 0, 6, 3, 0, TALL).fill(4, 5, 0, 6, 7, 0, GLASS).fill(4, 9, 0, 6, 10, 0, TALL);
            for (int u : new int[]{0, 10}) p.fill(u, 0, 0, u, 11, 0, ORANGE);
        }
        for (Kit p : new Kit[]{Kit.at(b, 13, 107, 95, Direction.WEST), Kit.at(b, 23, 107, 107, Direction.EAST)}) {
            p.fill(0, 0, 0, 12, 11, 0, PLATE);
            for (int u : new int[]{2, 9}) p.fill(u, 3, 0, u + 1, 4, 0, GLASS).fill(u, 7, 0, u + 1, 8, 0, GLASS);
            p.fill(5, 1, 0, 7, 3, 0, TALL).fill(5, 5, 0, 7, 7, 0, GLASS).fill(5, 9, 0, 7, 10, 0, TALL);
            for (int u : new int[]{0, 12}) p.fill(u, 0, 0, u, 11, 0, ORANGE);
        }
        // The radio room's wide windows.
        c.fill(16, 111, 107, 20, 113, 107, TALL).fill(16, 111, 95, 20, 113, 95, TALL);
    }

    // ---------------------------------------------------------------- the cab, y 119..125

    private static final int CX = 18, CZ = 101;

    private static boolean in(int x, int z, int r) {
        int dx = Math.abs(x - CX), dz = Math.abs(z - CZ);
        return dx <= r && dz <= r && dx + dz <= r * 2 - 1;
    }

    private static boolean rim(int x, int z, int r) { return in(x, z, r) && !(in(x + 1, z, r) && in(x - 1, z, r) && in(x, z + 1, r) && in(x, z - 1, r)); }

    private static void disc(Kit c, int r, int y, String edge, String inside) {
        for (int x = CX - r; x <= CX + r; x++) for (int z = CZ - r; z <= CZ + r; z++)
            if (rim(x, z, r)) {
                if (edge != null) c.set(x, y, z, edge);
            } else if (in(x, z, r) && inside != null) c.set(x, y, z, inside);
    }

    private static void cab(Kit c) {
        // The flare under it: two steps out from the stem.
        for (int x = 11; x <= 25; x++) for (int z = 93; z <= 109; z++) {
            if (x >= 14 && x <= 22 && z >= 96 && z <= 106) continue;
            if (x >= 12 && x <= 24 && z >= 94 && z <= 108) c.set(x, 117, z, STEEL);
            if (!((x == 11 || x == 25) && (z == 93 || z == 109))) c.set(x, 118, z, PLATE);
        }
        disc(c, 9, 119, ORANGE, "minecraft:smooth_stone");
        disc(c, 6, 119, ORANGE, null);
        disc(c, 8, 119, PLATE, null);
        disc(c, 9, 120, PLATE, AIR);
        for (int y = 121; y <= 123; y++) disc(c, 9, y, GLASS, AIR);
        for (int[] m : new int[][]{{9, 5}, {5, 9}, {9, 8}, {8, 9}, {9, 2}, {2, 9}}) for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) c.fill(CX + sx * m[0], 121, CZ + sz * m[1], CX + sx * m[0], 123, CZ + sz * m[1], STEEL);
        disc(c, 9, 124, ORANGE, PLATE);
        disc(c, 5, 124, ORANGE, null);
        disc(c, 9, 125, SLAB, null);
        disc(c, 6, 125, ORANGE, PLATE);
        // Light in the ceiling, round the ring.
        for (int[] l : new int[][]{{-3, 0}, {3, 0}, {0, -3}, {0, 3}, {2, 2}, {-2, 2}, {2, -2}, {-2, -2}, {0, -7}, {0, 7}, {-7, 0}, {7, 0}, {0, -6}, {0, 6}, {-6, 0}, {6, 0}, {-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) c.set(CX + l[0], 124, CZ + l[1], WARM + "[facing=down,across=true]");
        // The beacon: a lamp of six on the roof, dark glass until somebody throws the lever.
        for (int[] l : new int[][]{{0, 126, 0}, {1, 126, 0}, {-1, 126, 0}, {0, 126, 1}, {0, 126, -1}, {0, 127, 0}})
            c.shows(CX + l[0], l[1], CZ + l[2], "T1:beacon", "minecraft:orange_stained_glass", "minecraft:shroomlight");
        c.set(CX, 128, CZ, "minecraft:lightning_rod[facing=up]");
    }

    // ---------------------------------------------------------------- the stair

    /** One step, two wide, on a dark beam; on the inner side a rail on a stringer of its own. */
    private static void step(Kit c, int x, int y, int z, String up, boolean under, int rail) {
        c.air(x, y + 1, z, x + 1, y + 3, z).fill(x, y, z, x + 1, y, z, DARKSTAIRS + "[half=bottom,facing=" + up + "]");
        if (under) c.fill(x, y - 1, z, x + 1, y - 1, z, PLATE);
        c.set(rail, y, z, ORANGE).set(rail, y + 1, z, BARS);
    }

    private static void stair(Kit c) {
        // Hall to the radio room: up the west side northwards, across a landing, up the east side southwards.
        for (int i = 0; i < 6; i++) {
            if (i > 0) c.fill(14, 100, 104 - i, 15, 99 + i, 104 - i, PLATE);
            step(c, 14, 100 + i, 104 - i, "north", false, 16);
        }
        c.fill(14, 105, 96, 22, 105, 98, PLATE).fill(16, 106, 98, 20, 106, 98, BARS);
        // The radio room's floor; the second flight comes up through it.
        c.fill(14, 110, 96, 22, 110, 106, PLATE).fill(16, 110, 97, 20, 110, 105, "minecraft:smooth_stone");
        c.air(21, 110, 99, 22, 110, 103);
        for (int i = 0; i < 5; i++) step(c, 21, 106 + i, 99 + i, "south", true, 20);
        // Radio room to the watch room.
        for (int i = 0; i < 5; i++) step(c, 14, 111 + i, 103 - i, "north", true, 16);
        c.fill(14, 115, 96, 22, 115, 98, STEEL).fill(16, 116, 98, 20, 116, 98, BARS);
        c.air(21, 119, 99, 22, 119, 102);
        for (int i = 0; i < 4; i++) step(c, 21, 116 + i, 99 + i, "south", true, 20);
        // Round the hole at the top.
        c.fill(20, 120, 98, 20, 120, 102, BARS).fill(23, 120, 98, 23, 120, 102, BARS).fill(21, 120, 98, 22, 120, 98, BARS);
        // Lamps under the landings and in the walls.
        for (int y : new int[]{104, 114}) c.fill(17, y, 97, 19, y, 97, WARM + "[facing=down,across=true]");
        for (int y : new int[]{108, 113, 117}) c.set(13, y, 103, WARM + "[facing=east,across=false]").set(23, y, 99, WARM + "[facing=west,across=false]");
    }

    // ---------------------------------------------------------------- the hall's furniture

    private static void furnishHall(Builder b, Kit c) {
        // The stair's foot: where it goes.
        c.fill(16, 100, 105, 16, 101, 105, STEEL).set(16, 102, 105, "minecraft:lantern");
        Lights.sign(c.to(16, 101, 106), "STAIRS/TO THE RADIO/AND THE WATCH");
        c.fill(14, 99, 105, 15, 99, 106, YELLOW);
        // At the lift.
        Lights.sign(c.to(22, 102, 92), "CONTROL TOWER/RADIO: STAIRS/BEACON LEVER:/THE TOP");
        // Reception, west of the door: a desk, a chair, the visitors' book.
        c.fill(11, 100, 104, 13, 100, 104, DARKSLAB + "[type=top]").set(11, 100, 104, STEEL).set(13, 100, 105, STEEL);
        c.set(12, 100, 102, "bits_n_bobs:white_chair[facing=south]|allclear:hull_plate_dark_slab");
        c.set(11, 101, 104, "supplementaries:candle_holder_orange[candles=3,face=floor,lit=true]|minecraft:orange_candle[candles=3,lit=true]").set(13, 101, 104, "minecraft:potted_fern");
        c.lay(12, 101, 104, "minecraft:writable_book", 1);
        c.set(11, 100, 101, "functionalstorage:framed_1[facing=down,subfacing=east,locked=false]|minecraft:barrel[facing=east]").put(11, 100, 101, "minecraft:paper*8");
        Lights.sign(c.to(13, 100, 106), "RECEPTION");
        Props.draw("clock", Kit.at(b, 10, 100, 109, Direction.EAST), 0);
        Props.draw("coat-rail", Kit.at(b, 10, 100, 100, Direction.EAST), 1);
        Props.draw("bench-seat", Kit.at(b, 10, 100, 95, Direction.EAST), 0);
        Props.draw("hard-hats", Kit.at(b, 10, 100, 88, Direction.SOUTH), 2);
        Props.draw("plants", Kit.at(b, 13, 100, 88, Direction.SOUTH), 0);
        Props.draw("notices", Kit.at(b, 24, 100, 88, Direction.SOUTH), 1);
        Props.draw("tea", Kit.at(b, 26, 100, 94, Direction.WEST), 0);
        Props.draw("cable-drum", Kit.at(b, 11, 100, 91, Direction.SOUTH), 1);
        model(b, c);
        // Seats under the east window, by the model.
        for (int z = 99; z <= 103; z += 2) c.set(26, 100, z, "bits_n_bobs:orange_chair[facing=west]|allclear:hull_plate_dark_slab");
        c.set(26, 100, 109, "minecraft:potted_spruce_sapling");
        c.set(25, 100, 108, "supplementaries:planter|minecraft:rooted_dirt").set(25, 101, 108, "minecraft:flowering_azalea");
    }

    /** The lab as it stands on the terrace: the mountain behind, this tower, and the other roofs, on a lit table. */
    private static void model(Builder b, Kit c) {
        c.fill(21, 99, 97, 25, 99, 106, "minecraft:smooth_stone");
        c.fill(22, 100, 98, 24, 100, 104, STEEL).fill(22, 101, 98, 24, 101, 104, "minecraft:moss_carpet");
        c.set(22, 101, 98, "minecraft:stone").set(23, 101, 98, "minecraft:cobblestone_wall").set(24, 101, 98, "minecraft:andesite_slab");
        c.set(23, 101, 99, SLAB).set(24, 101, 100, SLAB).set(22, 101, 100, "minecraft:end_rod[facing=up]").set(22, 101, 102, SLAB).set(23, 101, 102, DARKSLAB).set(24, 101, 103, SLAB).set(22, 101, 104, "minecraft:potted_azalea_bush");
        c.set(23, 101, 104, "minecraft:potted_spruce_sapling").set(24, 101, 102, "minecraft:light_blue_carpet").set(24, 101, 104, "minecraft:lantern");
        c.fill(21, 100, 98, 21, 100, 104, "createdeco:industrial_iron_trapdoor[facing=west,half=top,open=true]|minecraft:iron_trapdoor[facing=west,half=top,open=true]");
        Lights.sign(c.to(23, 100, 105), "THE LAB/YOU ARE AT/THE WHITE ROD");
        c.fill(23, 103, 101, 23, 105, 101, "minecraft:chain[axis=y]").set(23, 102, 101, "minecraft:lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- the radio room, y 111..115

    private static void radio(Kit c) {
        // Gudrun's bench along the north wall: two sets, the headphones, her sign between them.
        for (int x = 16; x <= 20; x++) c.set(x, 111, 96, x == 18 ? ORANGE : DARKSLAB + "[type=top]");
        c.set(16, 112, 96, "allclear:short_range_radio[facing=south]").set(20, 112, 96, "ad_astra:radio[facing=south]|allclear:short_range_radio[facing=south]");
        c.set(19, 112, 96, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        c.lay(17, 112, 96, "minecraft:leather_helmet", 0);
        thing(c, 18, 112, 96, "minecraft:paper", 1, "Radio log");
        c.fill(21, 111, 96, 22, 114, 96, PLATE);
        Lights.sign(c.to(21, 113, 97), "ANSWER IT/THEN WRITE/IT DOWN/G.A.");
        c.set(17, 111, 98, "bits_n_bobs:brown_chair[facing=north]|allclear:hull_plate_dark_slab").set(19, 111, 98, "bits_n_bobs:white_chair[facing=north]|allclear:hull_plate_dark_slab");
        // The aerial map, west of the bench.
        c.fill(14, 111, 96, 15, 114, 96, STEEL).hang(14, 113, 97, "minecraft:filled_map", 0).hang(15, 113, 97, "minecraft:filled_map", 0).hang(14, 112, 97, "minecraft:map", 0).hang(15, 112, 97, "minecraft:map", 0);
        Lights.sign(c.to(15, 114, 97), "FROM THE AIR");
        // Sefa's scarf: off the chair and halfway across the floor.
        c.fill(18, 111, 99, 18, 111, 100, "minecraft:orange_carpet").fill(18, 111, 101, 18, 111, 102, "minecraft:yellow_carpet").set(18, 111, 103, "minecraft:orange_carpet").set(17, 111, 103, "minecraft:yellow_carpet");
        thing(c, 18, 111, 100, "minecraft:string", 0, "A scarf, two metres too long");
        c.set(16, 111, 106, "functionalstorage:framed_2[facing=down,subfacing=north,locked=false]|minecraft:barrel[facing=north]").put(16, 111, 106, "minecraft:paper*6", "minecraft:yellow_wool*2");
        c.set(19, 111, 106, "minecraft:potted_oxeye_daisy");
        // A riser beside the stair, floor to floor.
        c.fill(22, 111, 105, 22, 118, 105, "create:metal_girder[axis=y]|minecraft:iron_bars");
        // The bird feeder outside the south window, hung from the flare, where nobody can reach it from the ground.
        c.fill(19, 113, 108, 19, 116, 108, "minecraft:chain[axis=y]").set(19, 112, 108, "createdeco:industrial_iron_trapdoor[facing=north,half=top,open=false]|minecraft:iron_trapdoor[half=top]");
        c.lay(19, 113, 108, "minecraft:wheat_seeds", 0);
        // A ceiling over the middle, on two frames, with its lamps.
        for (int z : new int[]{100, 104}) {
            for (int x : new int[]{16, 20}) c.fill(x, 115, z, x, 118, z, ORANGE);
            c.fill(17, 115, z, 19, 115, z, ORANGE);
        }
        c.fill(16, 116, 101, 20, 116, 103, PLATE).fill(18, 115, 101, 18, 115, 103, WARM + "[facing=down,across=false]");
    }

    // ---------------------------------------------------------------- the watch room, y 120..123

    private static void watch(Builder b, Kit c) {
        // A ring of desks under the glass.
        for (int x = CX - 8; x <= CX + 8; x++) for (int z = CZ - 8; z <= CZ + 8; z++)
            if (rim(x, z, 8)) c.set(x, 120, z, !(rim(x + 1, z, 8) && rim(x - 1, z, 8)) && !(rim(x, z + 1, 8) && rim(x, z - 1, 8)) || Math.floorMod(x + z, 7) == 0 ? STEEL : DARKSLAB + "[type=top]");
        // What lies on them.
        c.set(CX - 8, 121, CZ - 4, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        c.set(CX + 8, 121, CZ - 3, "allclear:short_range_radio[facing=west]").set(CX + 8, 121, CZ + 3, "minecraft:potted_fern").set(CX - 3, 121, CZ - 8, "supplementaries:globe_sepia[facing=south]|minecraft:flower_pot");
        c.set(CX + 4, 121, CZ - 8, "minecraft:lantern").set(CX + 8, 121, CZ, "supplementaries:book_pile[books=3]|minecraft:candle");
        c.lay(CX - 8, 121, CZ + 3, "farmersdelight:hot_cocoa", 0).lay(CX + 8, 121, CZ + 1, "minecraft:clock", 0).lay(CX - 5, 121, CZ - 8, "minecraft:compass", 0).lay(CX + 2, 121, CZ - 8, "minecraft:paper", 1).lay(CX + 5, 121, CZ + 8, "minecraft:map", 0);
        c.set(CX - 6, 120, CZ - 2, "bits_n_bobs:orange_chair[facing=west]|allclear:hull_plate_dark_slab").set(CX + 6, 120, CZ + 3, "bits_n_bobs:orange_chair[facing=east]|allclear:hull_plate_dark_slab")
                .set(CX - 2, 120, CZ + 6, "bits_n_bobs:white_chair[facing=south]|allclear:hull_plate_dark_slab").set(CX + 4, 120, CZ - 5, "bits_n_bobs:orange_chair[facing=north]|allclear:hull_plate_dark_slab");
        // The chart table in the middle, under the mast, the sheets still spread.
        c.fill(15, 120, 99, 17, 120, 101, DARKSLAB + "[type=top]").set(16, 120, 100, STEEL);
        c.set(15, 121, 99, "minecraft:lantern").lay(16, 121, 100, "minecraft:filled_map", 0).lay(17, 121, 100, "minecraft:filled_map", 0).lay(16, 121, 101, "minecraft:paper", 1).lay(17, 121, 99, "minecraft:compass", 0);
        // Where the watch sat down: a small table and a chair.
        c.set(20, 120, 105, DARKSLAB + "[type=top]").set(20, 121, 105, "supplementaries:candle_holder_orange[candles=1,face=floor,lit=true]|minecraft:orange_candle[lit=true]").set(21, 120, 105, "bits_n_bobs:white_chair[facing=west]|allclear:hull_plate_dark_slab");
        // The chart drawers, their fronts to the room.
        c.set(12, 120, 104, "functionalstorage:framed_2[facing=down,subfacing=east,locked=false]|minecraft:barrel[facing=east]").put(12, 120, 104, "minecraft:paper*12", "minecraft:map*3").set(12, 121, 104, "minecraft:potted_fern");
        // The corners: the landing console, the survey gear, something green.
        c.fill(22, 121, 93, 24, 122, 93, STEEL);
        Props.draw("console", Kit.at(b, 23, 120, 94, Direction.SOUTH), 0);
        Props.draw("survey-gear", Kit.at(b, 12, 120, 95, Direction.SOUTH), 0);
        Props.draw("plants", Kit.at(b, 24, 120, 107, Direction.NORTH), 1);
        // Binoculars on the south desk, looking out over the door the way the second ship was to come.
        c.set(CX + 1, 120, CZ + 8, STEEL).set(CX + 1, 121, CZ + 8, "minecraft:end_rod[facing=south]");
        thing(c, CX, 121, CZ + 8, "minecraft:spyglass", 0, "Binoculars");
        // The weather diary, open on its stand in the west.
        c.fill(11, 119, 100, 13, 119, 102, YELLOW);
        c.lectern(12, 120, 101, Direction.EAST, book("Weather diary", "G.A.", "3 May. Clear, no wind. A perfect day to land. 4 May. Clear, no wind. 24 May. Clear. Good walking weather, says Sefa. G.A."));
        Lights.sign(Kit.at(b, 13, 120, 101, Direction.EAST), "WEATHER/DIARY");
        // The second ship's landing plan, on a lit table at the north end.
        for (int x = 16; x <= 19; x++) c.set(x, 120, 96, STEEL);
        c.lay(17, 121, 96, "minecraft:filled_map", 0).lay(18, 121, 96, "minecraft:paper", 0);
        thing(c, 19, 121, 96, "minecraft:feather", 2, "Three dates, all rubbed out");
        c.set(16, 121, 96, "minecraft:lantern");
        Lights.sign(c.to(17, 120, 97), "SECOND SHIP");
        Lights.sign(c.to(18, 120, 97), "LANDING PLAN/DUE 3 MAY");
        // The beacon's lever: on its own post by the way to the window.
        c.fill(15, 119, 104, 17, 119, 106, YELLOW);
        c.set(16, 120, 104, ORANGE).set(16, 121, 104, "minecraft:lever[face=floor,facing=south]").works(16, 121, 104, "T1:beacon", How.FLIP);
        Lights.sign(c.to(16, 120, 105), "ROOF BEACON/PULL TO LIGHT");
    }

    // ---------------------------------------------------------------- outside

    private static void outside(Builder b, Kit c) {
        frontDoor(Kit.at(b, 17, 100, 110, Direction.SOUTH), "CONTROL TOWER");
        roofVent(c.to(10, 107, 97));
        roofPipes(c.to(10, 107, 90), 4);
        roofHatch(c.to(11, 107, 104));
        roofVent(c.to(24, 107, 104));
        roofPipes(c.to(25, 107, 94), 2);
        roofLamp(c.to(25, 107, 108));
        roofLamp(c.to(11, 107, 108));
        roofHatch(c.to(24, 107, 97));
    }

    // ---------------------------------------------------------------- things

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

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
import com.tmac2k.allclear.cradle.kit.Shells;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * W5, Ore Hall. Its card is in docs/cradle/rooms.md. The line runs west to east along z 97: feed drawer, belt, climbing belt,
 * two crushing wheels over the platform's gap, chute, washing belt past two fans, three-way sorter.
 *
 * <p>Its turning comes from the hall's shaft: along the south wall, down it, under the floor north to z 92. From there one
 * branch goes through two pairs of cogs (64 down to 16) to a chain drive behind the belts, and the
 * other feeds a chain drive under the floor whose risers turn the wheels and the fans.
 */
public final class OreHall {
    private static final String ON = "W5:line", IRON = "create:industrial_iron_block", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark", PALE = "allclear:hull_plate",
            CLEAR = "connectedglass:borderless_glass|minecraft:glass", SLAB = "allclear:hull_plate_dark_slab", STAIR = "allclear:hull_plate_dark_stairs",
            GIRDER = "create:metal_girder", SHEET = "createdeco:iron_sheet_metal", GRATE = "bits_n_bobs:industrial_grating_panel", PIPE = "create:glass_fluid_pipe";
    private static final int Z = 97;

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(130, 75, Z)
            .clear(126, 70, 101, 134, 72, 108, "the way in, and room to see the whole line from")
            .clear(113, 70, 93, 147, 72, 94, "the lane along the machine bays and to the lift")
            .clear(122, 70, 101, 147, 72, 102, "the aisle in front of the line")
            .clear(113, 70, 89, 117, 72, 92, "machine bay 1, empty for the player")
            .clear(119, 70, 89, 123, 72, 92, "machine bay 2, empty for the player")
            .clear(137, 70, 89, 141, 72, 92, "machine bay 3, empty for the player")
            .clear(143, 70, 89, 147, 72, 92, "machine bay 4, empty for the player")
            .target("lever", 129, 70, 104).target("foreman's box", 117, 72, 106).target("east deck", 134, 74, 98).target("feed", 114, 70, 99).target("stores", 144, 70, 100).target("deck", 126, 74, 99)
            .target("bay 1", 115, 70, 91).target("bay 2", 121, 70, 91).target("bay 3", 139, 70, 91).target("bay 4", 145, 70, 91)
            .target("defended front", 143, 70, 105)
            .allow("create:belt")
            .whole("W5_line", new Box(108, 64, 86, 152, 86, 112), OreHall::line)
            .view("platform", 122, 70, 104, 131, 74, 97).view("stores", 146, 70, 102, 141, 72, 97).view("foreman", 118, 72, 106, 113, 73, 104)
            .line(new BlockPos(130, 71, 103),
                    Map.of(new BlockPos(114, 72, Z), "minecraft:raw_iron"),
                    Map.of(new BlockPos(143, 72, 98), "minecraft:iron_nugget", new BlockPos(144, 72, 98), "minecraft:redstone",
                            new BlockPos(146, 72, Z), "create:experience_nugget"));

    private OreHall() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = lab(b);
        floor(h);
        walls(b, r, h);
        ceiling(h);
        platform(h);
        beds(h);
        wash(h);
        signs(h);
        bays(b, r);
        foreman(h);
        front(b, r, h);
        corners(b, r, h);
    }

    /** A hand whose u, v, d are the lab's own x, y, z. */
    private static Kit lab(Builder b) { return Kit.at(b, 0, 0, 0, Direction.SOUTH); }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        h.fill(112, 69, 88, 148, 69, 109, "minecraft:polished_andesite");
        for (int x = 112; x <= 148; x++) for (int z = 88; z <= 109; z++) {
            if (x == 112 || x == 148 || z == 88 || z == 109) h.set(x, 69, z, DARK);
            else if (z >= 95 && z <= 99) h.set(x, 69, z, IRON);
        }
        // The orange line round the works, and out to the door.
        h.fill(113, 69, 94, 147, 69, 94, ORANGE).fill(122, 69, 101, 147, 69, 101, ORANGE).fill(125, 69, 102, 125, 69, 108, ORANGE).fill(135, 69, 102, 135, 69, 108, ORANGE);
        for (int x = 126; x <= 134; x++) h.set(x, 69, 101, x % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete");
        // Ore dust, where the ore goes in and where it falls.
        for (int x = 113; x <= 133; x++) for (int z = 98; z <= 99; z++) if (h.roll(x, 69, z, 3, 5) == 0) h.set(x, 69, z, h.roll(x, 69, z, 4, 2) == 0 ? "minecraft:tuff" : "minecraft:gravel");
        Works.drain(h.to(137, 70, 99));
        Works.drain(h.to(141, 70, 99));
    }

    /** Three wide between two ribs: dark foot, a recess lit from its top, a ledge, slats or pipes or vents, and plate over. */
    private static void panel(Kit p, int kind) {
        p.fill(0, 0, -1, 2, 14, -1, PALE).fill(0, 0, 0, 2, 14, 0, PALE).fill(0, 0, 0, 2, 0, 0, DARK);
        p.air(0, 1, 0, 2, 4, 0);
        for (int u = 0; u < 3; u++) Lights.lamp(p.to(u, 4, 0), Lamp.STRIP, 0);
        switch (kind % 4) {
            case 0 -> {                                                      // baffles
                for (int u = 0; u < 3; u += 2) p.fill(u, 1, -1, u, 3, -1, "allclear:cradlium_baffle|minecraft:gray_wool");
                p.fill(1, 1, 0, 1, 3, 0, "allclear:cradlium_baffle|minecraft:gray_wool");
            }
            case 1 -> {                                                      // painted pipes with a valve
                p.fill(0, 2, 0, 2, 2, 0, PIPE + "[axis=x]").set(1, 2, 0, "create:copper_casing");
                p.fill(0, 1, 0, 2, 1, 0, SLAB + "[type=bottom]");
            }
            case 2 -> {                                                      // girder and junction box
                p.fill(1, 1, 0, 1, 3, 0, GIRDER + "[axis=y]").set(0, 2, 0, "factory_blocks:metalbox").set(2, 1, 0, "chipped:metal_barrel[facing=south]").set(2, 2, 0, "createaddition:connector[facing=down]");
            }
            default -> p.fill(0, 1, 0, 2, 1, 0, SLAB + "[type=bottom]").set(1, 2, -1, "allclear:hull_vent[facing=south]").set(0, 3, 0, GRATE + "[facing=up]").set(2, 3, 0, GRATE + "[facing=up]");
        }
        p.fill(0, 5, 0, 2, 5, 0, DARK).fill(0, 5, 1, 2, 5, 1, SLAB + "[type=top]");
        p.air(0, 7, 0, 2, 8, 0).fill(0, 7, 0, 2, 7, 0, kind % 2 == 0 ? "allclear:hull_vent[facing=south]" : PIPE + "[axis=x]");
        p.fill(0, 8, 0, 2, 8, 0, kind % 2 == 0 ? PIPE + "[axis=x]" : "createdeco:industrial_iron_bars");
        p.fill(0, 10, 1, 2, 10, 1, SLAB + "[type=bottom]");
        p.air(0, 11, 0, 2, 12, 0).fill(1, 11, 0, 1, 12, 0, GIRDER + "[axis=y]");
        p.fill(0, 13, 0, 2, 13, 0, kind % 3 == 0 ? "createdeco:industrial_iron_bars" : GIRDER + "[axis=x,x=true]");
    }

    /** An orange rib in the wall, with a foot, a haunch under the roof and a lamp in its elbow. */
    private static void rib(Kit p) {
        p.fill(0, 0, -1, 0, 14, 0, ORANGE).fill(0, 6, 1, 0, 14, 1, ORANGE).set(0, 12, 2, ORANGE).set(0, 13, 2, ORANGE).set(0, 13, 3, ORANGE).set(0, 14, 3, ORANGE);
        p.set(0, 5, 1, STAIR + "[facing=north,half=top]").set(0, 11, 2, STAIR + "[facing=north,half=top]");
        Lights.lamp(p.to(0, 6, 2), Lamp.STRIP, 0);
    }

    private static void walls(Builder b, Box r, Kit h) {
        Kit north = Shells.wallOf(b, r, Direction.NORTH), east = Shells.wallOf(b, r, Direction.EAST), south = Shells.wallOf(b, r, Direction.SOUTH), west = Shells.wallOf(b, r, Direction.WEST);
        for (int i = 0; i < 9; i++) panel(north.to(1 + 4 * i, 0, 0), i);
        for (int i = 0; i < 10; i++) {
            rib(north.to(4 * i, 0, 0));
            Lights.lamp(north.to(4 * i, 9, 2), Lamp.STRIP, 0);           // the wall behind the hero is no dark band
        }
        for (Kit side : new Kit[]{east, west}) {
            side.fill(0, 0, -1, 21, 14, 0, PALE);
            for (int i = 0; i < 5; i++) panel(side.to(1 + 4 * i, 0, 0), i + (side == east ? 1 : 3));
            for (int i = 0; i < 6; i++) rib(side.to(Math.min(21, 4 * i), 0, 0));
        }
        south.fill(0, 0, -1, 36, 14, -1, DARK).fill(0, 0, 0, 36, 14, 0, PALE).fill(0, 0, 0, 36, 0, 0, DARK);
        for (int u : new int[]{1, 5, 9, 25, 29, 33}) panel(south.to(u, 0, 0), u / 4 + 2);
        for (int u : new int[]{0, 4, 8, 28, 32, 36}) rib(south.to(u, 0, 0));
        for (int u : new int[]{13, 23}) south.fill(u, 5, 0, u, 14, 0, ORANGE);
        south.fill(14, 7, 0, 22, 8, 0, "allclear:hull_vent[facing=south]").fill(14, 10, 1, 22, 10, 1, SLAB + "[type=bottom]");
        for (int u = 16; u <= 20; u += 2) Lights.lamp(south.to(u, 11, 1), Lamp.STRIP, 0);
        south.fill(14, 11, 0, 22, 12, 0, SHEET + "[axis=x]");
        Shells.door(south.to(14, 0, 0), 9, 4, 5, Style.WORKS, "minecraft:orange_concrete", "ORE HALL");
        Works.portFrame(south.to(24, 0, 0), true, DARK);
        Works.portFrame(south.to(12, 0, 0), false, DARK);
    }

    private static void ceiling(Kit h) {
        h.fill(112, 85, 88, 148, 85, 109, PALE);
        for (int x : new int[]{117, 123, 129, 135, 141}) h.fill(x, 84, 88, x, 84, 109, GIRDER + "[axis=z,z=true]");
        for (int z : new int[]{92, 96, 100, 104, 108}) h.fill(112, 84, z, 148, 84, z, ORANGE);
        // The light channel along the middle, over the line.
        h.fill(113, 84, 98, 147, 84, 98, DARK);
        for (int x = 114; x <= 146; x += 4) h.set(x, 83, 98, "oritech:ceiling_light[face=ceiling,facing=south]");
        // Ducts beside it.
        h.fill(113, 83, 94, 147, 83, 94, SHEET + "[axis=x]").fill(113, 83, 102, 147, 83, 102, PIPE + "[axis=x]");
        for (int x = 115; x <= 145; x += 6) h.set(x, 82, 94, "allclear:hull_vent[facing=down]");
        // Lamps on long chains, so the floor is lit.
        for (int x : new int[]{115, 121, 127, 133, 139, 145}) for (int z : new int[]{92, 104}) Lights.lamp(h.to(z == 104 && x == 127 ? 124 : z == 104 && x == 133 ? 136 : x, 83, z), Lamp.PENDANT, 6);
        for (int x : new int[]{118, 142}) Lights.lamp(h.to(x, 83, 100), Lamp.PENDANT, 6);
        // The travelling crane, parked over the east half.
        h.fill(113, 81, 106, 147, 81, 106, "minecraft:orange_concrete").fill(113, 81, 90, 147, 81, 90, "minecraft:orange_concrete");
        h.fill(138, 80, 90, 138, 80, 106, GIRDER + "[axis=z,z=true]").set(138, 80, 101, "create:rope_pulley[axis=x]").fill(138, 78, 101, 138, 79, 101, "minecraft:chain").set(138, 77, 101, "minecraft:grindstone[face=ceiling]");
    }

    // ---------------------------------------------------------------- the platform

    private static String rail(boolean w, boolean e, boolean n, boolean s) { return "createdeco:copper_catwalk_railing[west=" + w + ",east=" + e + ",north=" + n + ",south=" + s + "]"; }

    private static void platform(Kit h) {
        for (int x = 125; x <= 135; x++) for (int z = 95; z <= 100; z++) h.set(x, 73, z, x == 125 || x == 135 || z == 95 || z == 100 ? ORANGE : SHEET + "[axis=x]");
        h.air(126, 73, Z, 131, 73, Z);
        h.fill(126, 73, 96, 131, 73, 96, SHEET + "[axis=x]").fill(126, 73, 98, 127, 73, 98, "minecraft:yellow_concrete");
        // The front of the deck is open in the middle, so the wheels are seen from the door.
        h.air(128, 73, 98, 132, 73, 100);
        for (int z = 98; z <= 99; z++) h.set(127, 74, z, rail(false, true, false, false)).set(133, 74, z, rail(true, false, false, false));
        for (int x : new int[]{125, 135}) for (int z : new int[]{95, 100}) h.fill(x, 70, z, x, 72, z, ORANGE);
        for (int x = 125; x <= 135; x++) {
            h.set(x, 74, 95, rail(x == 125, x == 135, true, false));
            if (x < 128 || x > 132) h.set(x, 74, 100, rail(x == 125 || x == 133, x == 127 || x == 135, false, true));
        }
        for (int z = 96; z <= 97; z++) h.set(135, 74, z, rail(false, true, false, false));
        // Nobody falls into the slot where the belt climbs to the wheels.
        h.set(126, 74, 96, rail(false, false, false, true)).set(127, 74, 96, rail(false, false, false, true)).set(125, 74, 97, rail(false, true, false, false));
        h.set(126, 74, 98, rail(false, false, true, false)).set(127, 74, 98, rail(false, true, true, false));
        h.set(125, 74, 96, rail(true, false, false, false));
        // Steps at the south-west, up to the deck.
        for (int i = 0; i < 4; i++) {
            for (int z = 98; z <= 99; z++) {
                h.set(121 + i, 70 + i, z, STAIR + "[facing=east,half=bottom]");
                if (i > 0) h.fill(121 + i, 70, z, 121 + i, 69 + i, z, DARK);
            }
            h.set(121 + i, 70 + i, 100, "createdeco:industrial_iron_bars").set(121 + i, 71 + i, 100, "createdeco:industrial_iron_bars");
        }
        // And the same at the east, to the half of the deck the gears cut off.
        for (int i = 0; i < 4; i++) {
            for (int z = 98; z <= 99; z++) {
                h.set(139 - i, 70 + i, z, STAIR + "[facing=west,half=bottom]");
                if (i > 0) h.fill(139 - i, 70, z, 139 - i, 69 + i, z, DARK);
            }
            h.set(139 - i, 70 + i, 100, "createdeco:industrial_iron_bars").set(139 - i, 71 + i, 100, "createdeco:industrial_iron_bars");
        }
        // A plain pale wall behind the wheels, so they stand out.
        h.fill(127, 74, 94, 133, 77, 94, PALE);
        h.fill(126, 74, 94, 126, 78, 94, ORANGE).fill(134, 74, 94, 134, 78, 94, ORANGE).fill(126, 78, 94, 134, 78, 94, ORANGE);
        for (int x : new int[]{127, 128, 130, 132, 133}) h.set(x, 76, 95, "allclear:light_strip_warm_white[facing=south,across=true]");
        // The deck's front edge is the brightest line in the room.
        for (int x : new int[]{125, 127, 133, 135}) h.set(x, 73, 101, "allclear:light_strip_warm_white[facing=south,across=true]");
        for (int x : new int[]{125, 135}) h.set(x, 72, 101, "allclear:light_strip_warm_white[facing=south,across=true]");
        // The wheels' bearing on the east, and the hood over them with its shaft to the roof.
        h.fill(132, 74, Z, 132, 75, Z, IRON);
        for (int x = 128; x <= 132; x++) for (int z = 96; z <= 98; z++) h.set(x, 78, z, x == 128 || x == 132 || z != Z ? ORANGE : DARK);
        h.fill(129, 79, 96, 131, 80, 98, SHEET + "[axis=y]").fill(130, 81, Z, 130, 84, Z, IRON);
        for (int x : new int[]{128, 132}) Lights.lamp(h.to(x, 77, Z), Lamp.CEILING, 0);
        h.set(127, 74, 99, "create:brown_seat").set(134, 74, 99, "create:orange_toolbox[facing=south]");
    }

    // ---------------------------------------------------------------- the line's furniture

    /** What the belts stand on. */
    private static void beds(Kit h) {
        h.fill(115, 70, Z, 123, 70, Z, DARK).fill(130, 70, Z, 145, 70, Z, DARK).fill(114, 70, Z, 114, 71, Z, IRON).fill(146, 70, Z, 146, 71, Z, IRON);
        for (int x = 116; x <= 144; x += 4) h.set(x == 128 ? 130 : x, 70, 98, "allclear:light_strip_warm_white[facing=south,across=true]");
        for (int x = 125; x <= 128; x++) h.fill(x, 70, Z, x, 70 + x - 124, Z, x % 2 == 0 ? GIRDER + "[axis=y]" : "createdeco:industrial_iron_bars");
        // The feed hopper: a funnel of sheet metal over the drawer.
        h.set(114, 73, Z, SHEET + "[axis=y]").set(114, 74, Z, STAIR + "[facing=east,half=top]").set(113, 74, Z, SHEET + "[axis=y]").fill(112, 74, Z, 112, 80, Z, GIRDER + "[axis=y]");
        h.fill(143, 70, 98, 144, 71, 98, IRON);
        h.fill(143, 69, 99, 146, 69, 99, ORANGE);
    }

    /** The water the fans blow through, held behind glass. */
    private static void tank(Kit h, int x0, int x1, int top) {
        h.fill(x0 - 1, 70, 94, x1 + 1, top + 1, 95, IRON).fill(x0, 71, 94, x1, top, 94, CLEAR).fill(x0, 70, 94, x1, 70, 94, "allclear:hull_vent[facing=north]");
        // Glass both sides, so the water is seen from the bays too; orange posts hold it.
        for (int x : new int[]{x0 - 1, x1 + 1}) h.fill(x, 70, 94, x, top + 1, 94, ORANGE);
        h.fill(x0, top + 1, 94, x1, top + 1, 94, SLAB + "[type=bottom]");
        h.fill(x0, 71, 96, x1, top, 96, CLEAR).fill(x0, 70, 96, x1, 70, 96, DARK);
        h.fill(x0, 71, 95, x1, top - 1, 95, "minecraft:water[level=8]").fill(x0, top, 95, x1, top, 95, "minecraft:water");
    }

    private static void wash(Kit h) {
        tank(h, 134, 135, 72);
        tank(h, 140, 142, 73);
        h.fill(140, 74, 95, 142, 74, 95, PIPE + "[axis=x]").set(143, 74, 95, "create:copper_casing").fill(143, 75, 95, 143, 83, 95, PIPE + "[axis=y]");
        h.set(139, 74, 95, "create:copper_casing");
        // A hood over the sorter, with a lamp for each store.
        for (int x : new int[]{142, 147}) h.fill(x, 70, 98, x, 74, 98, ORANGE);
        h.fill(142, 74, 98, 147, 74, 98, "minecraft:orange_concrete").fill(142, 75, 98, 147, 75, 98, SLAB + "[type=bottom]");
        for (int x : new int[]{143, 144, 146}) h.set(x, 73, 98, "allclear:light_strip_warm_white[facing=down,across=true]");
    }

    private static void signs(Kit h) {
        Lights.sign(h.to(125, 71, 101), "1 CRUSHER/BREAKS ORE");
        // The hero, named on the deck over the way in.
        Lights.sign(h.to(126, 73, 101), "THE CRUSHER/RAW IRON IN");
        Lights.sign(h.to(134, 73, 101), "THE CRUSHER/NUGGETS/AT THE EAST");
        h.fill(140, 70, 99, 140, 71, 99, IRON);
        Lights.sign(h.to(140, 71, 100), "2 WASH/CLEANS IT");
        h.set(142, 72, 99, IRON);
        Lights.sign(h.to(142, 72, 100), "3 SORTER");
        Lights.sign(h.to(143, 74, 99), "1 NUGGETS");
        Lights.sign(h.to(144, 74, 99), "2 RED DUST");
        Lights.sign(h.to(146, 74, 99), "3 THE REST");
        // What goes in and what comes out.
        // At the door: what goes in on the left, what comes out on the right.
        h.set(124, 70, 103, IRON).set(136, 70, 103, IRON);
        Works.sample(h.to(124, 71, 103), "minecraft:raw_iron", true);
        Works.sample(h.to(136, 71, 103), "minecraft:iron_nugget", false);
        Lights.sign(h.to(124, 70, 104), "IN/RAW IRON");
        Lights.sign(h.to(136, 70, 104), "OUT/IRON NUGGETS");
        // The one lever, on its post in front of the deck.
        h.fill(130, 70, 102, 130, 71, 102, ORANGE);
        h.set(130, 71, 103, "minecraft:lever[face=wall,facing=south]").works(130, 71, 103, ON, How.FLIP);
        Lights.sign(h.to(130, 70, 103), "ORE HALL/START/STOP");
        h.shows(130, 72, 102, ON, "createdeco:yellow_industrial_iron_lamp[facing=up,lit=false,inverted=false]", "createdeco:yellow_industrial_iron_lamp[facing=up,lit=true,inverted=true]");
        h.set(115, 70, 99, IRON);
        Lights.sign(h.to(115, 70, 100), "RAW IRON IN/IT FEEDS THE/CRUSHER");
        // The best sample anybody brought up.
        Works.sample(h.to(119, 70, 99), "minecraft:raw_iron_block", true);
    }

    // ---------------------------------------------------------------- places for the player

    private static void bays(Builder b, Box r) {
        Kit north = Shells.wallOf(b, r, Direction.NORTH);
        int[] at = {1, 7, 25, 31};
        for (int i = 0; i < 4; i++) {
            Works.square(north.to(at[i], 0, 1), 5, 4, "MACHINE BAY " + (i + 1));
            Works.hookups(north.to(at[i] + 2, 0, 0));
        }
    }

    private static void foreman(Kit h) {
        h.fill(113, 70, 103, 119, 70, 108, DARK).fill(113, 71, 103, 119, 71, 108, "minecraft:gray_concrete");
        h.fill(113, 70, 103, 119, 70, 103, "allclear:hull_vent[facing=north]").set(116, 70, 103, ORANGE);
        h.fill(113, 71, 103, 119, 71, 103, ORANGE).fill(119, 71, 103, 119, 71, 108, ORANGE);
        // Steps up from the lane.
        for (int x = 117; x <= 118; x++) h.set(x, 70, 101, STAIR + "[facing=south,half=bottom]").set(x, 70, 102, DARK).set(x, 71, 102, STAIR + "[facing=south,half=bottom]");
        for (int x : new int[]{116, 119}) h.fill(x, 70, 102, x, 72, 102, "createdeco:industrial_iron_bars");
        h.fill(112, 72, 103, 112, 75, 103, DARK).fill(112, 72, 104, 112, 75, 108, PALE);
        // Window and rail.
        for (int x = 113; x <= 115; x++) h.set(x, 72, 103, SHEET + "[axis=x]").set(x, 73, 103, "minecraft:glass_pane").set(x, 74, 103, "minecraft:glass_pane").set(x, 75, 103, ORANGE);
        h.fill(116, 72, 103, 116, 75, 103, ORANGE).set(119, 72, 103, "createdeco:industrial_iron_bars");
        for (int z = 104; z <= 108; z++) h.set(119, 72, z, rail(false, true, false, false));
        h.fill(113, 76, 103, 116, 76, 108, "allclear:hull_plate_slab[type=bottom]");
        Lights.lamp(h.to(114, 75, 105), Lamp.PENDANT, 0);
        h.set(117, 76, 106, "allclear:hull_plate_slab[type=bottom]");
        Lights.lamp(h.to(117, 75, 106), Lamp.PENDANT, 0);
        // G.A.'s word, and the desk.
        h.fill(113, 72, 108, 119, 75, 108, PALE);
        Lights.note(h.turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180).to(-113, 73, -107), "Baffles stay on/the crushers./People are/asleep up");
        Lights.note(h.turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180).to(-114, 73, -107), "there, and one/of them cooks./G.A.");
        h.fill(113, 72, 107, 115, 72, 107, SLAB + "[type=top]");
        h.set(113, 72, 106, SLAB + "[type=top]").set(113, 73, 106, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]");
        h.set(115, 72, 106, "create:orange_seat");
        h.set(115, 73, 107, "supplementaries:jar[facing=south]").put(115, 73, 107, "minecraft:amethyst_shard*3");
        // Sefa's bench: she sat on her own lunch for a year.
        h.fill(113, 72, 104, 113, 72, 105, STAIR + "[facing=west,half=bottom]");
        h.set(113, 73, 104, "allclear:supply_case[facing=east]");
        h.set(114, 72, 104, IRON);
        Lights.sign(h.to(114, 72, 105), "SEFA/LUNCH/NOT A SEAT");
        // The score, in chalk: tonnes a shift.
        tally(h.to(113, 74, 106).turned(net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90), 23);
    }

    /** Strokes in chalk, five to a bundle. */
    private static void tally(Kit p, int n) {
        long[] dots = new long[16];
        for (int i = 0; i < n; i++) {
            int x = 1 + i / 5 % 2 * 7, y = 1 + i / 10 * 5;
            if (i % 5 < 4) for (int k = 0; k < 4; k++) dots[x + i % 5] |= 1L << 4 * (y + k);
            else for (int k = 0; k < 5; k++) dots[x - 1 + k] |= 1L << 4 * (y + 2);
        }
        p.set(0, 0, 0, "supplementaries:blackboard[facing=south]").data(0, 0, 0, t -> {
            t.putLongArray("Pixels", dots);
            t.putBoolean("Waxed", true);
        });
    }

    private static void front(Builder b, Box r, Kit h) {
        for (int x = 139; x <= 147; x++) h.set(x, 69, 103, x % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete");
        for (int x : new int[]{139, 141, 145, 147}) h.set(x, 70, 104, DARK).set(x, 71, 104, SLAB + "[type=bottom]");
        h.set(140, 70, 104, "allclear:flood_strip").set(146, 70, 104, "allclear:flood_strip");
        h.fill(139, 70, 105, 139, 70, 106, STAIR + "[facing=east,half=bottom]");
        // A hard hat with a dent in it.
        h.lay(141, 72, 104, "minecraft:golden_helmet", 2);
        Kit south = Shells.wallOf(b, r, Direction.SOUTH), east = Shells.wallOf(b, r, Direction.EAST);
        for (int[] s : new int[][]{{8, 2}, {1, 3}, {4, 4}}) south.fill(s[0], 1, 0, s[0] + s[1] - 1, 4, 0, DARK);
        east.fill(17, 1, 0, 19, 4, 0, DARK).fill(13, 1, 0, 15, 4, 0, DARK);
        Props.draw("hose-reel", south.to(8, 0, 1), 0);
        Props.draw("fire-point", south.to(1, 0, 1), 1);
        Props.draw("lockers", south.to(4, 0, 1), 1);
        Props.draw("hard-hats", east.to(17, 0, 1), 0);
        Props.draw("gas-bottles", east.to(13, 0, 1), 2);
    }

    private static void corners(Builder b, Box r, Kit h) {
        Kit west = Shells.wallOf(b, r, Direction.WEST), east = Shells.wallOf(b, r, Direction.EAST), south = Shells.wallOf(b, r, Direction.SOUTH);
        west.fill(8, 1, 0, 10, 4, 0, DARK).fill(14, 1, 0, 15, 4, 0, DARK).fill(17, 1, 0, 18, 4, 0, DARK);
        east.fill(7, 1, 0, 10, 4, 0, DARK).fill(4, 1, 0, 5, 4, 0, DARK);
        // West, between the feed and the bays: spares and the cart. (u runs north from z 109.)
        Props.draw("spares-rack", west.to(8, 0, 1), 0);
        Props.draw("tool-cart", west.to(14, 0, 1), 1);
        Props.draw("cable-drum", west.to(17, 0, 1), 0);
        // East: pipes by the water, and the cat's bed behind them.
        Props.draw("pipe-rack", east.to(7, 0, 1), 0);
        Props.draw("cat-bed", east.to(4, 0, 1), 0);
        // Under the steps: a drum, a case and a jar put down and not picked up again.
        Kit k = h.to(122, 70, 105);
        k.set(0, 0, 0, "chipped:metal_barrel[facing=up]").set(1, 0, 0, "allclear:supply_case[facing=south]").set(0, 1, 0, "supplementaries:jar[facing=south]").set(0, 0, 2, "create:orange_seat");
        // Ear muffs on a hook by the steps.
        h.fill(120, 70, 108, 120, 72, 108, DARK).set(120, 72, 107, "minecraft:tripwire_hook[facing=north]").lay(120, 71, 107, Direction.NORTH, "minecraft:leather_helmet", 0);
    }

    // ---------------------------------------------------------------- the line

    private static void shaft(Kit h, String axis, int x0, int y0, int z0, int x1, int y1, int z1) { h.fill(x0, y0, z0, x1, y1, z1, "create:shaft[axis=" + axis + "]"); }

    private static void chain(Kit h, int x0, int x1, int y, int z, String axis) {
        for (int x = x0; x <= x1; x++) h.set(x, y, z, "create:encased_chain_drive[axis=" + axis + ",axis_along_first=true,part=" + (x == x0 ? "start" : x == x1 ? "end" : "middle") + "]");
    }

    private static void belt(Kit h, int x, int y, String slope, int n) {
        for (int i = 0; i < n; i++) h.set(x + i, y + (slope.equals("upward") ? i : 0), Z, "create:belt[facing=east,slope=" + slope + ",casing=false,part=" + (i == 0 ? "start" : i == n - 1 ? "end" : "middle") + "]");
    }

    private static void upgrade(Kit h, int x, int y, int z) {
        h.data(x, y, z, t -> {
            var slot = new net.minecraft.nbt.CompoundTag();
            slot.putInt("Slot", 0);
            slot.putString("id", "functionalstorage:netherite_upgrade");
            slot.putInt("count", 1);
            var items = new net.minecraft.nbt.ListTag();
            items.add(slot);
            t.getCompound("storageUpgrades").put("Items", items);
        });
    }

    private static void funnel(Builder b, Kit h, int x, String item) {
        h.set(x, 72, Z, "create:brass_belt_funnel[facing=north,shape=pulling]").data(x, 72, Z, t -> t.put("Filter", Kit.item(item).save(b.level().registryAccess())));
    }

    /** Three belts, two wheels, two fans and all that turns them: drawn once, in one piece, after the room. */
    private static void line(Builder b) {
        Kit h = lab(b);
        String box = "create:gearbox[axis=", casing = "create:brass_encased_shaft[axis=";
        // From the port along the south wall, down it, and north under the floor.
        h.set(124, 74, 109, "create:brass_encased_shaft[axis=z]").set(124, 74, 108, box + "y]").set(121, 74, 108, box + "z]");
        shaft(h, "x", 122, 74, 108, 123, 74, 108);
        h.fill(121, 70, 108, 121, 73, 108, casing + "y]");
        shaft(h, "y", 121, 68, 108, 121, 69, 108);
        h.set(121, 67, 108, box + "x]").set(121, 67, 100, box + "y]").set(121, 67, 92, box + "y]");
        // The stop (the lever in front of the deck): one clutch on the whole run, so the crusher and all with it halt.
        h.set(121, 67, 104, "create:clutch[axis=z,powered=true]").shows(121, 68, 104, ON, "minecraft:redstone_block", "factory_blocks:metalbox");
        shaft(h, "z", 121, 67, 105, 121, 67, 107);
        shaft(h, "z", 121, 67, 101, 121, 67, 103);
        shaft(h, "z", 121, 67, 93, 121, 67, 99);
        // West: up between the bays, the clutch, and down to 16 for the belts.
        shaft(h, "x", 119, 67, 92, 120, 67, 92);
        h.set(118, 67, 92, box + "z]");
        h.fill(118, 68, 92, 118, 70, 92, casing + "y]");
        h.set(118, 71, 92, box + "x]").set(118, 71, 93, "create:shaft[axis=z]");
        h.set(118, 71, 94, "create:cogwheel[axis=z]").set(117, 72, 94, "create:large_cogwheel[axis=z]").set(117, 72, 95, "create:cogwheel[axis=z]").set(116, 71, 95, "create:large_cogwheel[axis=z]");
        h.set(117, 71, 94, IRON).set(117, 71, 95, IRON).set(116, 70, 95, IRON);
        chain(h, 115, 130, 71, 96, "z");
        // East: under the floor to the risers of the wheels and the fans.
        shaft(h, "x", 122, 67, 92, 125, 67, 92);
        h.set(126, 67, 92, box + "y]").set(126, 67, 95, box + "x]");
        shaft(h, "z", 126, 67, 93, 126, 67, 94);
        chain(h, 126, 137, 68, 95, "y");
        shaft(h, "y", 129, 69, 95, 129, 74, 95);
        shaft(h, "y", 132, 69, 95, 132, 74, 95);
        h.set(129, 75, 95, box + "x]").set(132, 75, 95, box + "x]").set(129, 75, 96, "create:shaft[axis=z]");
        h.set(132, 75, 96, "create:cogwheel[axis=z]").set(131, 75, 96, "create:cogwheel[axis=z]");
        for (int x : new int[]{131, 137}) {
            shaft(h, "y", x, 69, 95, x, 71, 95);
            h.set(x, 72, 95, box + "x]").set(x, 72, 96, "create:cogwheel[axis=z]").set(x + 1, 72, 96, "create:cogwheel[axis=z]");
            h.set(x + 1, 72, Z, box + "y]").set(x + 2, 72, Z, "create:encased_fan[facing=east]").set(x + 3, 72, Z, "create_connected:fan_splashing_catalyst");
        }

        // The belts: flat from the feed, up to the wheels, and from under them to the sorter.
        belt(h, 115, 71, "horizontal", 9);
        belt(h, 124, 71, "upward", 6);
        belt(h, 130, 71, "horizontal", 16);
        h.set(129, 75, Z, "create:crushing_wheel[axis=z]").set(131, 75, Z, "create:crushing_wheel[axis=z]");
        h.set(130, 76, Z, "create:chute[facing=down]").fill(130, 72, Z, 130, 74, Z, "create:chute[facing=down]");

        // The feed: raw iron for hours.
        Works.drawer(h.to(114, 72, Z), 1, true, "minecraft:raw_iron*12000");
        upgrade(h, 114, 72, Z);
        h.set(115, 72, Z, "create:andesite_belt_funnel[facing=east,shape=pushing]");
        // Three stores.
        funnel(b, h, 143, "minecraft:iron_nugget");
        funnel(b, h, 144, "minecraft:redstone");
        Works.drawer(h.to(143, 72, 98), 1, true, "minecraft:iron_nugget*1");
        upgrade(h, 143, 72, 98);
        Works.drawer(h.to(144, 72, 98), 1, true, "minecraft:redstone*1");
        upgrade(h, 144, 72, 98);
        h.set(145, 72, Z, "create:andesite_belt_funnel[facing=west,shape=retracted]");
        Works.drawer(h.to(146, 72, Z), 2, true, "create:experience_nugget*1", "create:crushed_raw_iron*1");
        upgrade(h, 146, 72, Z);
    }
}

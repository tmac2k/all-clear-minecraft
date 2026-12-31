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
import com.tmac2k.allclear.cradle.kit.Shells.Bay;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;

/**
 * W2, First Loop. Its card is in docs/cradle/rooms.md. The line is a U round a low platform, seen from above:
 *
 * <pre>
 *        30        35        40        45        50
 *    88  2(wheel) (fan) 3= water ==       4            2-4 the stations; 1 is the drills, by the west wall
 *    90  . . M F ~ - - - - - - - - - - v f D .           M millstone, F fan, ~ spray, v funnel, D flint
 *    91  . . /                       |   X   |           X mixer over its basin, under its gantry
 *    93  . . /                               |   +---+
 *    95  . . |     +-------------+           |   | 2 |   2-5 the second line's squares: the same again
 *    98  1 . |     |   [lever]   |           v   | 3 |
 *   100  . d C     |             |           A   +---+   A the alloy drawer; d drill, C cobble, L the lava between
 *   101  . . L     +-----   -----+               | 4 |
 *   102  . d C          step                     +---+
 *   105  bench                                   | 5 |
 *   109  ###board#[in]##  door  ##[out]##shelves######
 * </pre>
 *
 * One shaft turns it all: in over the port, up, along the middle under the roof through the clutch. From there a branch
 * geared up to 128 goes to the two drills, millstone, fan and mixer, and on into the east wall for the second line's
 * squares; another comes down a bare shaft over the platform into the gear pit under its glass, where two pairs of cogs
 * bring 64 down to 16 for the belts.
 *
 * <p>The shell is quiet on purpose: pale plate, slim orange portals, a warm stone floor. Only the machines are busy. Each real
 * machine has a sign with its station's number, so it is not taken for the wall behind it, and what it makes lies under glass.
 */
public final class FirstLoop {
    private static final String ON = "W2:main", IRON = "create:industrial_iron_block", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark", PALE = "allclear:hull_plate",
            CLEAR = "connectedglass:borderless_glass|minecraft:glass", SLAB = "minecraft:polished_andesite", MILLSTONE = "minecraft:polished_andesite";
    private static final BlockPos ANDESITE = new BlockPos(45, 73, 91), ALLOY = new BlockPos(46, 72, 99);
    /** Where the orange portals stand. */
    private static final int[] PORTAL = {91, 95, 99, 103, 107};

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(41, 73, 90)
            .clear(38, 70, 103, 44, 71, 109, "the way in, and room to see the whole line from")
            .target("square 2", 49, 70, 93).target("square 3", 49, 70, 97).target("square 4", 49, 70, 101).target("square 5", 49, 70, 105)
            .target("platform", 38, 71, 98).target("main lever", 40, 71, 100).target("andesite", 45, 70, 94).target("alloy", 46, 70, 101)
            .allow("create:belt")
            .whole("W2_line", new Box(29, 66, 87, 54, 81, 111), FirstLoop::line)
            .view("platform-north", 40, 71, 95, 40, 73, 89).view("cobble", 38, 71, 99, 33, 72, 100).view("mixer", 43, 71, 95, 46, 74, 91).view("second-line", 47, 70, 107, 51, 73, 96)
            .line(new BlockPos(40, 71, 99), Map.of(ANDESITE, "minecraft:andesite"), Map.of(ALLOY, "create:andesite_alloy"));

    private FirstLoop() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, 29, 66, 87, 53, 81, 110, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = lab(b);
        floor(h);
        walls(b, r, h);
        north(h);
        ceiling(h);
        platform(h);
        cobble(b, h);
        machineBed(h);
        wash(h);
        mixing(h);
        secondLine(b, r);
        bench(b, r);
    }

    /** A hand whose u, v, d are the lab's own x, y, z. */
    private static Kit lab(Builder b) { return Kit.at(b, 0, 0, 0, Direction.SOUTH); }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        h.fill(30, 69, 88, 52, 69, 109, SLAB);
        // Trodden smooth on the way in and round the platform, and nowhere else.
        for (int x = 35; x <= 45; x++) for (int z = 92; z <= 108; z++)
            if ((z >= 104 ? x >= 40 && x <= 42 : x == 35 || x == 45 || z == 92) && h.roll(x, 69, z, 8, 5) == 0) h.set(x, 69, z, "minecraft:andesite");
        // The orange line: round the platform, and out to the door.
        h.fill(36, 69, 93, 44, 69, 93, ORANGE).fill(36, 69, 103, 44, 69, 103, ORANGE).fill(36, 69, 93, 36, 69, 103, ORANGE).fill(44, 69, 93, 44, 69, 103, ORANGE).fill(41, 69, 104, 41, 69, 108, ORANGE);
        // Stone dust, thick by the drill.
        for (int x = 34; x <= 35; x++) for (int z = 98; z <= 104; z++) if (h.roll(x, 69, z, 5, 5) > (x == 34 ? 0 : 2)) h.set(x, 69, z, h.roll(x, 69, z, 6, 3) == 0 ? "minecraft:gravel" : "minecraft:tuff");
        // Wet under the wash, with two drains.
        for (int x = 37; x <= 43; x++) for (int z = 91; z <= 92; z++) h.set(x, 69, z, h.roll(x, 69, z, 7, 6) == 0 ? "minecraft:mossy_cobblestone" : "minecraft:polished_blackstone");
        Works.drain(h.to(38, 70, 92));
        Works.drain(h.to(42, 70, 92));
    }

    /**
     * Three wide between two portals: a dark foot, a pale panel set back under a lit edge, and pale plate over it. The hand is at its
     * bottom left, on the lining.
     */
    private static void panel(Kit p, int w) {
        int r = w - 1;
        p.fill(0, 0, -1, r, 10, -1, PALE).fill(0, 0, 0, r, 0, 0, DARK).air(0, 1, 0, r, 4, 0).fill(0, 5, 0, r, 10, 0, PALE);
        for (int u = 0; u <= r; u++) Lights.lamp(p.to(u, 4, 0), Lamp.STRIP, 0);
    }

    private static void walls(Builder b, Box r, Kit h) {
        Kit east = Shells.wallOf(b, r, Direction.EAST), south = Shells.wallOf(b, r, Direction.SOUTH), west = Shells.wallOf(b, r, Direction.WEST);
        for (Kit side : new Kit[]{east, west}) side.fill(0, 0, -1, 21, 10, 0, PALE).fill(0, 0, 0, 21, 0, 0, DARK);
        for (int i = 0; i < 4; i++) {
            panel(east.to(4 + 4 * i, 0, 0), 3);
            panel(west.to(3 + 4 * i, 0, 0), 3);
        }
        for (int y : new int[]{77, 79}) h.fill(30, y, 96, 30, y, 98, "allclear:hull_vent[facing=east]");
        // One portal: a post in each wall, a haunch, a beam. One block wide, one material, and a lamp in each elbow.
        for (int z : PORTAL) {
            h.fill(30, 70, z, 30, 80, z, ORANGE).fill(52, 70, z, 52, 80, z, ORANGE).fill(31, 80, z, 51, 80, z, ORANGE);
            if (z == 91) continue;                              // only a beam: the 2 and the 4 stand behind it
            h.fill(31, 76, z, 31, 80, z, ORANGE).fill(51, 76, z, 51, 80, z, ORANGE).set(32, 79, z, ORANGE).set(50, 79, z, ORANGE);
            Lights.lamp(h.to(32, 78, z), Lamp.CEILING, 0);
            Lights.lamp(h.to(50, 78, z), Lamp.CEILING, 0);
        }
        // South: spare parts, the way out, the door, the way in, the board.
        south.fill(0, 0, -1, 22, 10, -1, DARK).fill(0, 0, 0, 22, 10, 0, PALE).fill(0, 0, 0, 22, 0, 0, DARK);
        Shells.bay(south.to(1, 0, 0), 4, 5, Style.WORKS, Bay.SHELVES);
        Shells.bay(south.to(18, 0, 0), 4, 5, Style.WORKS, Bay.BOARD);
        for (int u : new int[]{1, 18}) south.fill(u, 4, 0, u + 3, 4, 0, PALE).fill(u, 5, 1, u + 3, 5, 1, "allclear:hull_plate_slab[type=bottom]");
        south.set(18, 2, 0, PALE);                              // the bench's lamp hangs there
        // Pale piers from the floor to the roof, for depth without another colour.
        for (int u : new int[]{0, 5, 8, 14, 17, 22}) south.fill(u, u == 8 || u == 14 ? 5 : 0, 1, u, 10, 1, PALE);
        south.fill(11, 8, 1, 11, 10, 1, PALE);                  // starts over the vents
        south.fill(9, 7, 0, 13, 7, 0, "allclear:hull_vent[facing=south]");      // one row over the door
        Shells.door(south.to(9, 0, 0), 5, 4, 5, Style.WORKS, "minecraft:orange_concrete", "FIRST LOOP");
        Works.portFrame(south.to(15, 0, 0), true, DARK);
        Works.portFrame(south.to(7, 0, 0), false, DARK);
    }

    /** The wall behind the line: the wheel, the fan and the water in it, with vents high over them. */
    private static void north(Kit h) {
        h.fill(30, 70, 87, 52, 80, 87, DARK).fill(30, 70, 88, 52, 80, 88, PALE).fill(30, 70, 88, 52, 70, 88, DARK);
        for (int x : new int[]{35, 39, 45, 48}) h.fill(x, x == 45 ? 70 : 76, 89, x, 79, 89, PALE);
        // 2: a wheel of stone as high as two men, standing out of a pale niche. The real millstone turns in front of it.
        h.fill(30, 71, 87, 34, 75, 87, PALE).air(30, 71, 88, 34, 75, 88);
        for (int x = 30; x <= 34; x++) for (int y = 71; y <= 75; y++) {
            int out = Math.max(Math.abs(x - 32), Math.abs(y - 73)), sum = Math.abs(x - 32) + Math.abs(y - 73);
            if (sum == 4) Lights.lamp(h.to(x, y, 88), Lamp.STRIP, 0);
            else h.set(x, y, 88, out == 2 ? "minecraft:polished_tuff" : out == 1 ? "minecraft:andesite" : IRON);
        }
        // 3: the fan's great wheel in a dark ring; it turns with the line.
        h.fill(35, 71, 88, 39, 75, 88, IRON).air(36, 72, 88, 38, 74, 88).fill(36, 72, 87, 38, 74, 87, "minecraft:ochre_froglight");
        for (int x : new int[]{35, 39}) for (int y : new int[]{71, 75}) h.set(x, y, 88, PALE);
        for (int x : new int[]{36, 38}) for (int y : new int[]{72, 74}) h.set(x, y, 87, DARK);
        // One warm lamp over each.
        for (int x : new int[]{34, 38}) h.set(x, 76, 89, "createdeco:yellow_industrial_iron_lamp[facing=south,lit=true,inverted=true]");
        for (int y : new int[]{77, 79}) for (int x : new int[]{31, 41, 49}) h.fill(x, y, 88, x + 2, y, 88, "allclear:hull_vent[facing=south]");
        // Beside the mixer the same lit panel as in the long walls.
        h.fill(49, 71, 87, 51, 73, 87, PALE).air(49, 71, 88, 51, 73, 88);
        for (int x = 49; x <= 51; x++) Lights.lamp(h.to(x, 73, 88), Lamp.STRIP, 0);
    }

    private static void ceiling(Kit h) {
        h.fill(30, 81, 88, 52, 81, 109, PALE);
        for (int z = 88; z <= 109; z++) {
            if (z % 4 == 3) continue;                           // a portal's beam
            // A dark spine over the shaft, lights either side of it, one duct west, one tray east. No more.
            h.fill(39, 81, z, 41, 81, z, DARK);
            if (z >= 91) h.fill(34, 80, z, 35, 80, z, "createdeco:iron_sheet_metal[axis=z]");
            if (z >= 90 && z <= 108) h.set(45, 80, z, z == 108 || z == 90 ? "create:copper_casing" : "create:glass_fluid_pipe[axis=z]");
            if (z >= 91 && z <= 108) h.set(45, 79, z, "bits_n_bobs:industrial_grating_panel[facing=up]");
            if (z % 4 == 1) {
                for (int x : new int[]{33, 38, 42, 49}) h.set(x, 80, z, "oritech:ceiling_light[face=ceiling,facing=south]");
                // Long lamps as well, to carry the light down.
                for (int x : new int[]{36, 37, 43, 44, 46, 47, 48}) h.set(x, 80, z, "allclear:light_strip_warm_white[facing=down,across=true]");
            }
        }
        // Water from its port up to the tray.
        h.set(45, 74, 109, "create:copper_casing").set(45, 74, 108, "create:copper_casing").fill(45, 75, 108, 45, 79, 108, "create:glass_fluid_pipe[axis=y]");
        h.set(37, 76, 109, "factory_blocks:metalbox");
    }

    // ---------------------------------------------------------------- the platform

    /** One step up, so the line is seen over it from the door. The gears are in a pit under its glass. */
    private static void platform(Kit h) {
        h.fill(38, 67, 95, 42, 69, 100, "minecraft:air").fill(38, 66, 95, 42, 66, 100, SLAB);
        for (int[] p : new int[][]{{38, 95}, {38, 100}, {42, 100}, {40, 95}}) h.set(p[0], 67, p[1], "minecraft:ochre_froglight");
        for (int x = 37; x <= 43; x++) for (int z = 94; z <= 101; z++) {
            boolean side = x == 37 || x == 43, end = z == 94 || z == 101;
            h.set(x, 70, z, side || end ? PALE : CLEAR);
            if (z == 94 || side) h.set(x, 71, z, "createdeco:copper_catwalk_railing[west=" + (x == 37) + ",east=" + (x == 43) + ",north=" + (z == 94) + "]");
        }
        for (int x = 38; x <= 42; x++) h.set(x, 70, 102, Style.WORKS.stairs() + "[facing=north]");
        for (int x : new int[]{37, 43}) h.set(x, 70, 102, "allclear:light_strip_warm_white[facing=south,across=true]");
        for (int z : new int[]{96, 99}) h.set(36, 70, z, "allclear:light_strip_warm_white[facing=west,across=true]").set(44, 70, z, "allclear:light_strip_warm_white[facing=east,across=true]");
        // Tibor's stool, for safety checks.
        h.set(38, 71, 95, "create:brown_seat");
    }

    // ---------------------------------------------------------------- the stations

    /** What a station makes, in glass on a dark foot. No lid: it would hide the belt from the platform. */
    private static void made(Kit h, int x, int z, String item) { h.set(x, 70, z, IRON).set(x, 71, z, CLEAR).lay(x, 71, z, item, 0); }

    /** The foot under a belt: dark, with a warm light every other block on the side {@code to} faces. */
    private static void plinth(Kit h, int x0, int z0, int x1, int z1, int dx, int dz, String to) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            h.set(x, 70, z, DARK);
            if ((x - x0 + z - z0) % 2 == 1 && to != null) h.set(x + dx, 70, z + dz, "allclear:light_strip_warm_white[facing=" + to + ",across=true]");
        }
    }

    private static void cobble(Builder b, Kit h) {
        plinth(h, 33, 94, 33, 98, 1, 0, "east");
        // 1: the drills' housing, open in front and behind so they are seen turning, on a dark foot.
        h.fill(31, 70, 99, 32, 71, 103, DARK).fill(31, 70, 103, 31, 71, 103, "allclear:hull_vent[facing=south]").set(32, 71, 103, ORANGE);
        for (int z : new int[]{99, 101, 103}) h.fill(32, 73, z, 32, 74, z, IRON);
        h.fill(32, 75, 99, 32, 75, 103, IRON).fill(32, 74, 99, 32, 74, 103, ORANGE);
        for (int z : new int[]{100, 102}) h.set(33, 75, z, "createdeco:yellow_industrial_iron_lamp[facing=east,lit=true,inverted=true]");
        h.set(31, 70, 98, DARK).set(32, 70, 98, "allclear:hull_plate_dark_slab[type=bottom]").set(32, 70, 97, "allclear:hull_plate_dark_slab[type=bottom]");
        made(h, 35, 100, "minecraft:cobblestone");
        Lights.sign(h.to(35, 71, 101).turned(net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90), "1 DRILLS/CUT STONE");
        // His first try at a drill head, bent, under glass.
        h.set(34, 70, 104, IRON).set(34, 71, 104, CLEAR).lay(34, 71, 104, "create:mechanical_drill", 3);
    }

    /** Behind the climbing belt: pipes, vents and a lamp, not a dead alley. The chain drives at z 93, 94 and 96 and the slab at 97 stay clear. */
    private static void machineBed(Kit h) {
        h.fill(31, 70, 91, 32, 70, 97, IRON).set(32, 70, 97, "allclear:hull_plate_dark_slab[type=bottom]");
        h.set(32, 70, 92, "allclear:light_strip_warm_white[facing=west,across=true]");
        h.set(31, 73, 95, "createdeco:yellow_industrial_iron_lamp[facing=east,lit=true,inverted=true]");
        h.fill(31, 72, 93, 31, 79, 93, "create:glass_fluid_pipe[axis=y]");       // a riser: without it the bare west wall is one flat sheet
        for (int z = 91; z <= 97; z++) {
            h.set(31, 71, z, "create:glass_fluid_pipe[axis=z]");
            if (z == 91 || z == 95) h.set(32, 71, z, z == 91 ? PALE : "allclear:hull_vent[facing=up]");       // pale at the corner, where one stands close
        }
    }

    private static void wash(Kit h) {
        plinth(h, 33, 90, 47, 90, 0, 1, "south");
        h.set(33, 70, 90, PALE);                                   // the end of the foot, pale in that dim corner
        // 2: the mill on its stand, open all round, so the wheel shows behind it.
        h.fill(33, 70, 91, 33, 70, 93, ORANGE).fill(33, 71, 91, 33, 72, 91, "create:metal_girder[axis=y]").set(33, 71, 92, "create:metal_girder[axis=y]");
        made(h, 35, 91, "minecraft:gravel");
        made(h, 40, 91, "minecraft:iron_nugget");
        made(h, 41, 91, "minecraft:flint");
        // 3: a hood over the real fan, so all of its wind goes along the belt.
        h.fill(35, 73, 90, 36, 73, 90, IRON);
        Lights.sign(h.to(35, 73, 91), "3 FAN/GRAVEL TO/IRON NUGGETS");
        // The mill's name, on a block of its own beside it: nothing on the machine itself.
        h.fill(34, 70, 92, 34, 71, 92, IRON);
        Lights.sign(h.to(34, 71, 93), "2 MILLSTONE/STONE TO/GRAVEL");
        // Jun's left boot.
        h.lay(39, 70, 92, "minecraft:leather_boots", 3);
    }

    private static void mixing(Kit h) {
        // 4: the vat round the basin, and the gantry over it.
        h.fill(45, 70, 91, 47, 71, 91, DARK).fill(45, 70, 92, 47, 70, 92, DARK).set(45, 71, 92, MILLSTONE).set(47, 72, 91, CLEAR);
        for (int x : new int[]{44, 48}) h.set(x, 70, 91, IRON).fill(x, 71, 91, x, 78, 91, "create:metal_girder[axis=y]");
        h.set(47, 74, 91, IRON);
        Lights.sign(h.to(47, 74, 92), "4 MIXER/IRON+ANDESITE/MAKES ALLOY");
        h.fill(44, 79, 91, 48, 79, 91, ORANGE).set(45, 78, 91, "createdeco:yellow_industrial_iron_lamp[facing=down,lit=true,inverted=true]");
        plinth(h, 46, 93, 46, 98, -1, 0, "west");
        // The store, under a board of its own.
        h.fill(46, 70, 99, 46, 71, 99, IRON);
        Lights.sign(h.to(46, 71, 100), "ANDESITE/ALLOY");
        // Tibor's count of full drawers in chalk. He pretended not to be counting.
        tally(h.to(45, 71, 99).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_90), 17);
        Lights.sign(h.to(45, 71, 93), "ANDESITE/GOES IN ABOVE/IF IT STOPS:/PUT MORE IN");
        Lights.sign(h.to(48, 71, 92), "FLINT/WHAT IS TOO/MUCH IS THROWN/AWAY");
        // The last andesite brought up from the mine, with the pick it was got with, and what Tibor picked out of the wash for Ioan.
        h.set(47, 70, 93, "chipped:metal_barrel[facing=up]").put(47, 70, 93, "minecraft:andesite*64", "minecraft:andesite*40").lay(47, 71, 93, "minecraft:iron_pickaxe", 1);
        // What goes in, under glass by the mixer; what comes out, the first thing seen on the way in.
        made(h, 44, 92, "minecraft:andesite");
        made(h, 45, 103, "create:andesite_alloy");
        Lights.sign(h.to(45, 70, 104), "THIS ROOM MAKES/ANDESITE ALLOY");
        h.set(47, 70, 98, "chipped:metal_barrel[facing=up]").set(47, 71, 98, "supplementaries:jar[facing=south]").put(47, 71, 98, "minecraft:amethyst_shard*5");
    }

    /**
     * The same again, to be built: stations 2 to 4 and a store. Each square says what it needs. Nothing brings stone here: the
     * drawer is stocked once and refilled by hand. The fan's catalyst waits in a barrel.
     */
    private static void secondLine(Builder b, Box r) {
        Kit east = Shells.wallOf(b, r, Direction.EAST);
        String[] machine = {"create:millstone", "create:encased_fan", "create:mechanical_mixer", "functionalstorage:framed_1"}, sign = {"LINE 2/2 MILLSTONE/PUT COBBLE IN/THE DRAWER", "LINE 2/3 FAN/CATALYST IS/IN THE BARREL", "LINE 2/4 MIXER/NEEDS ANDESITE/TOO", "LINE 2/STORE"};
        for (int i = 0; i < 4; i++) {
            Kit p = east.to(4 + 4 * i, 0, 0);
            Works.square(p.to(0, 0, 2), 3, 3, sign[i]);
            // At this size the kit's corners would make a chequerboard: a plain white frame.
            for (int u : new int[]{0, 2}) for (int d : new int[]{2, 4}) p.set(u, -1, d, "minecraft:white_concrete");
            Works.hookups(p);
            p.air(0, 1, 1, 1, 1, 1).set(1, 1, 0, DARK);         // the power and the tap join nothing here
            if (i == 0) Works.drawer(p.to(2, 1, 0), 1, true, "minecraft:cobblestone*1024");
            if (i == 1) p.set(1, 0, 1, "chipped:metal_barrel[facing=up]").put(1, 0, 1, "create_connected:fan_splashing_catalyst");
            p.set(1, 2, 0, IRON).air(1, 2, 1, 1, 2, 1);          // its orange box and sign, four times over, would outshout the line
            p.hang(2, 2, 0, machine[i], 0);
        }
    }

    private static void bench(Builder b, Box r) {
        Kit south = Shells.wallOf(b, r, Direction.SOUTH);
        Props.draw("workbench", south.to(18, 0, 1), 0);
        Props.draw("tool-cart", south.to(4, 0, 1), 0);
        // His tools, on the wall by the bench.
        Kit w = Shells.wallOf(b, r, Direction.WEST).to(3, 0, 0);
        String[] tools = {"minecraft:iron_pickaxe", "create:wrench", "minecraft:shears", "minecraft:iron_axe", "minecraft:iron_shovel"};
        w.fill(0, 1, 0, 2, 1, 0, "allclear:hull_plate_dark_slab[type=top]");
        for (int i = 0; i < 5; i++) w.hang(i % 3, 2 + i / 3, 0, tools[i], i % 2 == 0 ? 1 : 7);
    }
    /** Strokes in chalk, five to a bundle. */
    private static void tally(Kit p, int n) {
        long[] dots = new long[16];
        for (int i = 0; i < n; i++) {
            int x = 1 + i / 5 % 2 * 7, y = 1 + i / 10 * 7;
            for (int k = 0; k < 5; k++) if (i % 5 < 4) dots[x + i % 5 + (k == 4 && i % 3 == 0 ? 1 : 0)] |= 1L << 4 * (y + k);
            else dots[x - 1 + k] |= 1L << 4 * (y + 3 - k / 2);
        }
        p.set(0, 0, 0, "supplementaries:blackboard[facing=south]").data(0, 0, 0, t -> {
            t.putLongArray("Pixels", dots);
            t.putBoolean("Waxed", true);
        });
    }

    // ---------------------------------------------------------------- the line

    private static void shaft(Kit h, String axis, int x0, int y0, int z0, int x1, int y1, int z1) { h.fill(x0, y0, z0, x1, y1, z1, "create:shaft[axis=" + axis + "]"); }

    /** {@code n} of a belt from (x, y, z), going the way it faces. */
    private static void belt(Kit h, int x, int y, int z, String way, String slope, int n) {
        for (int i = 0; i < n; i++) {
            boolean e = way.equals("east"), up = slope.equals("upward");
            h.set(x + (e ? i : 0), y + (up ? i : 0), z + (e ? 0 : way.equals("north") ? -i : i), "create:belt[facing=" + way + ",slope=" + slope + ",casing=false,part=" + (i == 0 ? "start" : i == n - 1 ? "end" : "middle") + "]");
        }
    }

    private static void pulley(Kit h, int x, int y, int z, String way) { h.set(x, y, z, "create:belt[facing=" + way + ",slope=horizontal,casing=false,part=pulley]"); }

    /** Three belts, five machines and all that turns them: drawn once, in one piece, after the room. */
    private static void line(Builder b) {
        Kit h = lab(b);
        String box = "create:gearbox[axis=", chain = "create:encased_chain_drive[axis=x,axis_along_first=";
        // In over the port, up, across, and along the middle of the roof.
        h.set(37, 74, 109, "create:brass_encased_shaft[axis=z]").set(37, 74, 108, box + "x]").set(37, 79, 108, box + "z]").set(40, 79, 108, box + "y]");
        shaft(h, "y", 37, 75, 108, 37, 78, 108);
        shaft(h, "x", 38, 79, 108, 39, 79, 108);
        shaft(h, "z", 40, 79, 94, 40, 79, 107);
        h.set(40, 79, 104, "create:clutch[axis=z,powered=true]").shows(40, 80, 104, ON, "minecraft:redstone_block", "factory_blocks:metalbox");
        h.set(40, 79, 101, "create:flywheel[axis=z]");          // over the step: it says "running" from the hall
        // A large cog on a small one: twice as fast from here on, close under the roof.
        h.set(40, 79, 93, "create:large_cogwheel[axis=z]").set(41, 80, 93, "create:cogwheel[axis=z]").set(41, 80, 92, "create:shaft[axis=z]").set(41, 80, 91, "create:brass_encased_shaft[axis=z]").set(41, 80, 90, box + "y]");
        h.fill(32, 80, 90, 51, 80, 90, "create:metal_girder_encased_shaft[axis=x]").set(41, 80, 90, box + "y]");
        // The fan's great wheel. A gearbox in a straight shaft turns it back to front, so there is another in the mill's shaft: the
        // real fan must blow, not suck.
        h.set(37, 80, 90, box + "z]").set(37, 73, 90, box + "x]").set(37, 73, 89, "create:flywheel[axis=z]");
        shaft(h, "y", 37, 74, 90, 37, 79, 90);
        // The millstone and the fan.
        h.set(34, 80, 90, box + "z]");
        shaft(h, "y", 34, 74, 90, 34, 79, 90);
        h.set(34, 76, 90, box + "x]").set(34, 73, 90, "create:cogwheel[axis=y]").set(34, 72, 90, box + "z]");
        // The two drills, along the west wall.
        shaft(h, "z", 31, 80, 91, 31, 80, 101);
        h.set(31, 80, 90, box + "y]");
        for (int z : new int[]{100, 102}) {
            h.set(31, 80, z, box + "x]").set(31, 72, z, box + "z]");
            shaft(h, "y", 31, 73, z, 31, 79, z);
        }
        for (int z : new int[]{91, 95, 99}) h.set(31, 80, z, "create:brass_encased_shaft[axis=z]");
        // The mixer, with a great cog in its gantry for all to see.
        h.set(46, 80, 90, box + "z]").set(46, 77, 90, box + "x]").set(46, 77, 91, "create:large_cogwheel[axis=z]").set(46, 74, 90, "create:cogwheel[axis=y]");
        shaft(h, "y", 46, 78, 90, 46, 79, 90);
        shaft(h, "y", 46, 75, 90, 46, 76, 90);
        // The second line's turning: on into the east wall, along it by chain, and out at each marked square. It turns.
        h.set(52, 80, 90, "create:brass_encased_shaft[axis=x]").set(53, 80, 90, box + "z]");
        for (int z = 90; z <= 104; z++) h.set(53, 79, z, "create:encased_chain_drive[axis=y,axis_along_first=false,part=" + (z == 90 ? "start" : z == 104 ? "end" : "middle") + "]");
        for (int z = 92; z <= 104; z += 4) {
            shaft(h, "y", 53, 73, z, 53, 78, z);
            h.set(53, 72, z, box + "z]").set(52, 72, z, "create:brass_encased_shaft[axis=x]").set(51, 72, z, "create:shaft[axis=x]");
        }

        // Down the column to the gear pit: 64, 32, 16.
        h.set(40, 79, 98, box + "x]");
        h.fill(40, 70, 98, 40, 71, 98, "create:brass_encased_shaft[axis=y]");
        shaft(h, "y", 40, 72, 98, 40, 78, 98);                  // bare above the lever, so the machines show past it
        h.set(40, 69, 98, "create:cogwheel[axis=y]").set(41, 69, 97, "create:large_cogwheel[axis=y]").set(41, 68, 97, "create:cogwheel[axis=y]").set(42, 68, 96, "create:large_cogwheel[axis=y]").set(42, 67, 96, box + "z]");
        shaft(h, "x", 33, 67, 96, 41, 67, 96);
        shaft(h, "x", 43, 67, 96, 46, 67, 96);
        for (int x : new int[]{32, 47}) for (int y = 67; y <= 71; y++) h.set(x, y, 96, chain + "true,part=" + (y == 67 ? "start" : y == 71 ? "end" : "middle") + "]");
        h.set(32, 71, 93, chain + "false,part=start]").set(32, 71, 94, chain + "false,part=end]");
        h.set(47, 71, 92, box + "y]").set(47, 71, 91, "create:shaft[axis=z]");
        console(h);

        // Cobblestone: lava runs both ways into the cells in front of the drills and meets water shut in a stair, so neither ever spreads.
        belt(h, 33, 71, 102, "north", "horizontal", 9);
        pulley(h, 33, 71, 96, "north");
        h.fill(32, 72, 99, 32, 72, 103, IRON).set(32, 72, 99, CLEAR).set(32, 72, 103, CLEAR).set(33, 72, 98, IRON).set(33, 72, 104, IRON).fill(33, 70, 103, 33, 71, 104, IRON).fill(34, 70, 99, 34, 71, 103, IRON);
        for (int z : new int[]{100, 102}) h.set(32, 72, z, "create:mechanical_drill[facing=east]");
        h.fill(34, 72, 99, 34, 72, 103, CLEAR).fill(33, 73, 100, 33, 73, 102, CLEAR).set(33, 73, 99, IRON).set(33, 73, 103, IRON);
        h.set(33, 72, 99, "minecraft:stone_brick_stairs[facing=south,half=bottom,waterlogged=true]").set(33, 72, 103, "minecraft:stone_brick_stairs[facing=north,half=bottom,waterlogged=true]").set(33, 72, 101, "minecraft:lava");
        b.level().scheduleTick(b.world(33, 72, 101), Fluids.LAVA, 10);

        // Up, through the millstone, down on the long belt, past the spray.
        belt(h, 33, 71, 93, "north", "upward", 3);
        h.set(33, 73, 90, "create:millstone").set(33, 72, 90, "create:chute[facing=down]");
        belt(h, 33, 71, 90, "east", "horizontal", 15);
        h.set(35, 72, 90, "create:encased_fan[facing=east]").set(36, 72, 90, "create_connected:fan_splashing_catalyst");
        // The water it blows through, falling behind glass in the wall.
        h.fill(39, 70, 88, 45, 70, 88, IRON).fill(40, 71, 89, 44, 75, 89, CLEAR).fill(40, 71, 87, 44, 74, 87, "minecraft:prismarine_bricks").fill(40, 75, 87, 44, 75, 87, "minecraft:ochre_froglight");
        h.fill(40, 71, 88, 44, 74, 88, "minecraft:water[level=8]").fill(40, 75, 88, 44, 75, 88, "minecraft:water");

        // Nuggets come off into the basin; the flint runs on to a drawer of its own.
        h.set(46, 72, 91, "create:basin[facing=south]").set(46, 72, 90, "create:brass_belt_funnel[facing=north,shape=pulling]").data(46, 72, 90, t -> t.put("Filter", Kit.item("minecraft:iron_nugget").save(b.level().registryAccess())));
        h.set(46, 74, 91, "create:mechanical_mixer").set(45, 72, 91, "minecraft:hopper[facing=east]");
        Works.drawer(h.to(45, 73, 91), 1, true, "minecraft:andesite*1024");
        h.put(46, 72, 91, "minecraft:iron_nugget*6");             // he stopped it half way: the first pull shows something at once
        h.set(47, 72, 90, "create:andesite_belt_funnel[facing=west,shape=retracted]").fill(48, 70, 90, 48, 71, 90, IRON);
        Kit f = h.to(48, 72, 90).turned(net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90);      // its front to the east
        Works.drawer(f, 2, true, "minecraft:flint*12", "minecraft:iron_nugget*1");
        f.data(0, 0, 0, t -> {
            // Twice as much flint as nuggets, and nobody to use it: a void upgrade, or a drawer full of it would stop the line.
            var slot = new net.minecraft.nbt.CompoundTag();
            slot.putInt("Slot", 0);
            slot.putString("id", "functionalstorage:void_upgrade");
            slot.putInt("count", 1);
            var items = new net.minecraft.nbt.ListTag();
            items.add(slot);
            t.getCompound("utilityUpgrades").put("Items", items);
            t.putBoolean("isVoid", true);
        });
        belt(h, 46, 71, 92, "south", "horizontal", 7);
        pulley(h, 46, 71, 96, "south");
        h.set(46, 72, 98, "create:andesite_belt_funnel[facing=north,shape=retracted]");
        Works.drawer(h.to(46, 72, 99), 1, true, "create:andesite_alloy*1");   // locked to its own kind: a stray thing cannot block it
        h.shows(46, 73, 99, ON, "createdeco:yellow_industrial_iron_lamp[facing=up,lit=false,inverted=false]", "createdeco:yellow_industrial_iron_lamp[facing=up,lit=true,inverted=true]");
        // Tibor's word on it.
        h.set(45, 74, 91, IRON);
        Lights.note(h.to(45, 74, 92), "Never digging/for iron again./– T.");
    }

    /** The main lever: low on the column, at the head of the platform, its word and its lamp either side. */
    private static void console(Kit h) {
        h.set(39, 71, 98, IRON).set(41, 71, 98, IRON);
        h.set(40, 71, 99, "minecraft:lever[face=wall,facing=south]").works(40, 71, 99, ON, How.FLIP);
        Lights.sign(h.to(39, 71, 99), "DOWN: GOES/UP: STOPS/THAT IS ALL/T.");
        Lights.switched(h.to(41, 71, 99), ON);
    }
}

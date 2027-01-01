package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Rotation;

/**
 * D2, Ore Dock. Its card is in docs/cradle/rooms.md. The sloped belt climbs west from the ore bin to a shaft mouth in
 * the ceiling, and what rides it comes back down a chute into a drawer under the mouth (the lift to the Ore Hall is
 * joined later). There is no trunk power down here: a water wheel in a walled trough behind the bin turns the belt, and
 * the lever by the walk works a clutch beside it. Docking stop south-east, weigh booth south-west.
 */
public final class OreDock {
    private static final String RUN = "D2:belt", BELL = "D2:bell", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark",
            PALE = "allclear:hull_plate|minecraft:white_concrete", IRON = "create:industrial_iron_block", BRICK = "createdeco:dusk_bricks|minecraft:deepslate_bricks",
            WARM = "allclear:light_strip_warm_white", LAMP = "createdeco:yellow_industrial_iron_lamp", SEAT = "create:orange_seat|allclear:hull_plate_dark_slab",
            GLASS = "create:framed_glass|minecraft:glass", PANE = "minecraft:light_gray_stained_glass_pane";

    private static final BlockPos BIN = new BlockPos(139, -38, 107), STORE = new BlockPos(121, -40, 107), LEVER = new BlockPos(141, -39, 110);

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(129, -35, 107)
            .clear(143, -40, 111, 147, -36, 115, "the way in from the Deep Hall").clear(130, -40, 122, 134, -36, 124, "the way to the Quiet Room")
            .clear(122, -40, 111, 142, -40, 115, "the walk across the dock")
            .clear(122, -40, 109, 133, -40, 110, "the lane kept for the second belt")
            .clear(143, -40, 118, 145, -40, 122, "where the Tunneler's load is set down")
            .target("ore bin", 139, -40, 109).target("ore lever", 141, -40, 111).target("ore store", 121, -40, 108).target("dock bell", 142, -40, 116)
            .target("weigh desk", 124, -40, 121).target("docking stop", 145, -40, 120)
            .allow("create:belt")
            .whole("D2_belt", new Box(120, -41, 103, 142, -29, 108), OreDock::line)
            .view("lever", 143, -40, 113, 138, -39, 106).view("store", 125, -40, 113, 121, -38, 107).view("booth", 130, -40, 115, 123, -39, 123)
            .line(LEVER, Map.of(BIN, "minecraft:raw_iron"), Map.of(STORE, "minecraft:raw_iron"));

    private OreDock() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state("minecraft:deepslate_bricks"));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        floor(h);
        walls(h);
        ceiling(h);
        doors(h);
        trestle(h);
        signs(h);
        booth(b, h);
        dock(h);
        bell(h);
        around(b, h);
    }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        for (int x = 121; x <= 147; x++) for (int z = 104; z <= 124; z++) {
            boolean walk = z >= 111 && z <= 115 || x >= 130 && x <= 134 && z >= 116;
            String s = walk ? "minecraft:polished_andesite" : x % 4 == 1 || z % 5 == 1 ? "minecraft:polished_deepslate" : "minecraft:smooth_basalt";
            if ((z == 111 || z == 115) && (x < 130 || x > 134 || z == 111)) s = "minecraft:orange_concrete";
            if ((z == 109 || z == 110) && x >= 122 && x <= 133) s = z == 109 && x % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:polished_andesite";
            h.set(x, -41, z, s);
        }
        for (int x = 124; x <= 144; x += 5) h.set(x, -41, 113, WARM + "[facing=up,across=true]");
        for (int z = 118; z <= 123; z += 5) h.set(132, -41, z, "allclear:light_strip_orange[facing=up,across=false]");
        for (int x : new int[]{126, 136}) h.set(x, -41, 105, WARM + "[facing=up,across=true]");
    }

    /** One stretch of wall: dark brick foot, a pale band with a dark rail, rock above. */
    private static void face(Kit h, int x, int z) {
        h.fill(x, -40, z, x, -39, z, BRICK).fill(x, -38, z, x, -37, z, PALE).set(x, -36, z, "allclear:hull_plate_dark").set(x, -35, z, PALE);
        for (int y = -34; y <= -30; y++) {
            int k = h.roll(x, y, z, 21, 8);
            h.set(x, y, z, k < 3 ? "minecraft:deepslate" : k < 5 ? "minecraft:tuff" : k < 7 ? "minecraft:cobbled_deepslate" : "minecraft:smooth_basalt");
        }
    }

    private static void walls(Kit h) {
        for (int x = 121; x <= 147; x++) { face(h, x, 103); face(h, x, 125); }
        for (int z = 104; z <= 124; z++) { face(h, 120, z); face(h, 148, z); }
        h.fill(141, -38, 104, 141, -31, 104, DARK);
        // Orange ribs, and a lamp on every other one.
        for (int x : new int[]{121, 125, 129, 133, 137, 143, 147}) h.fill(x, -40, 104, x, -31, 104, x >= 125 && x <= 143 ? DARK : ORANGE);
        // A light band behind the belt, so that the grey belt stands out on its way up.
        for (int x : new int[]{129, 133, 137}) h.fill(x, -38, 104, x, -35, 104, PALE);
        for (int x : new int[]{121, 125, 129, 135, 139, 143, 147}) h.fill(x, -40, 124, x, -31, 124, ORANGE);
        for (int z : new int[]{110, 114, 118, 122}) h.fill(121, -40, z, 121, -31, z, DARK);
        for (int z : new int[]{116, 120}) h.fill(147, -40, z, 147, -31, z, ORANGE);
        for (int x : new int[]{125, 129, 137, 143}) h.set(x, -36, 105, LAMP + "[facing=south,lit=true,inverted=true]|minecraft:ochre_froglight");
        for (int x : new int[]{121, 129, 135, 143}) h.set(x, -36, 123, LAMP + "[facing=north,lit=true,inverted=true]|minecraft:ochre_froglight");
        for (int z : new int[]{114, 122}) h.set(122, -36, z, LAMP + "[facing=east,lit=true,inverted=true]|minecraft:ochre_froglight");
        for (int z : new int[]{116, 120}) h.set(146, -36, z, LAMP + "[facing=west,lit=true,inverted=true]|minecraft:ochre_froglight");
        // Pipe and cable runs in front of the rock.
        for (int x = 122; x <= 146; x++) {
            if (x % 4 != 1) h.set(x, -33, 104, "create:glass_fluid_pipe[axis=x]");
            h.set(x, -34, 124, x % 2 == 0 ? "minecraft:chain[axis=x]" : "allclear:hull_plate_dark_slab[type=top]");
        }
        for (int z = 111; z <= 123; z++) {
            if (z % 4 != 2) h.set(121, -33, z, "createdeco:iron_sheet_metal[axis=z]");
            h.set(147, -33, z, "create:glass_fluid_pipe[axis=z]");
        }
        for (int x : new int[]{123, 141}) h.set(x, -35, 124, "allclear:hull_vent[facing=north]");
        for (int z : new int[]{108, 118}) h.set(147, -35, z, "createdeco:decal_warning[face=wall,facing=west]");
        h.set(121, -35, 120, "createdeco:decal_electrical[face=wall,facing=east]");
    }

    private static void ceiling(Kit h) {
        for (int x = 121; x <= 147; x++) for (int z = 104; z <= 124; z++) {
            if (z % 6 == 2) h.set(x, -29, z, "createdeco:iron_sheet_metal[axis=x]");
            else if (z % 3 == 0) h.set(x, -29, z, DARK);
            else if ((x + z) % 5 == 0) h.set(x, -29, z, "allclear:hull_vent[facing=down]");
        }
        for (int x = 121; x <= 145; x += 4) for (int z = 104; z <= 124; z++)
            if (!(x <= 124 && z >= 105 && z <= 109)) h.set(x, -30, z, x >= 125 && x <= 141 ? DARK : ORANGE);
        h.fill(147, -30, 104, 147, -30, 124, ORANGE);
        for (int x : new int[]{129, 137, 145}) for (int z : new int[]{108, 113, 120}) h.set(x, -31, z, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
        // The shaft mouth: a lit throat the belt goes up into.
        h.fill(121, -29, 105, 124, -29, 109, WARM + "[facing=down,across=false]");
        h.fill(121, -31, 105, 125, -30, 105, ORANGE).fill(121, -30, 109, 125, -30, 109, ORANGE);
        for (int z : new int[]{106, 108}) h.set(125, -30, z, "allclear:light_strip_orange[facing=east,across=false]");
        for (int x : new int[]{121, 125}) h.set(x, -31, 109, "minecraft:lantern[hanging=true]");
        // The chute line from the docking stop over to the bin, on its chains.
        String duct = "create:metal_girder[axis=z,z=true]|minecraft:iron_bars";
        h.fill(144, -33, 108, 144, -33, 120, duct).fill(140, -33, 107, 144, -33, 107, "createdeco:iron_sheet_metal[axis=x]");
        h.set(144, -33, 121, ORANGE).set(144, -34, 121, "minecraft:hopper[facing=down]");
        for (int z : new int[]{108, 112, 116, 120}) h.fill(144, -32, z, 144, -30, z, "minecraft:chain");
    }

    private static void doors(Kit h) {
        h.fill(148, -40, 111, 148, -36, 115, "minecraft:air").fill(148, -35, 111, 148, -35, 115, ORANGE);
        for (int z : new int[]{110, 116}) h.fill(148, -40, z, 148, -35, z, ORANGE);
        h.fill(130, -40, 125, 134, -37, 125, "minecraft:air").fill(130, -36, 125, 134, -36, 125, ORANGE);
        for (int x : new int[]{129, 135}) h.fill(x, -40, 125, x, -36, 125, ORANGE);
    }

    // ---------------------------------------------------------------- the belt's furniture

    private static void trestle(Kit h) {
        // An orange stringer up the near side of the belt, so its slope reads from the door.
        for (int x = 122; x <= 133; x++) {
            int y = x >= 125 ? -39 + (133 - x) : -31;
            if (y - 1 >= -40) h.set(x, y - 1, 108, "minecraft:waxed_cut_copper_slab[type=bottom]");
            if (y - 2 >= -40) h.set(x, y - 2, 108, "minecraft:orange_concrete");
        }
        String leg = "create:metal_girder[axis=y]|minecraft:iron_bars";
        for (int x : new int[]{123, 125, 127, 128, 130, 131}) {
            int y = x >= 125 ? -39 + (133 - x) : -31;
            h.fill(x, -40, 107, x, y - 1, 107, leg);
            h.set(x, -40, 108, "allclear:hull_plate_dark_slab[type=bottom]");
        }
        for (int x : new int[]{124, 127, 129, 130}) h.set(x, -39 + (133 - x) - 2, 109, LAMP + "[facing=south,lit=true,inverted=true]|minecraft:ochre_froglight");
        // The second belt: its feet are down, the rest is still to come.
        for (int x : new int[]{125, 128, 131}) h.set(x, -40, 110, "minecraft:polished_deepslate_slab[type=bottom]");
    }

    private static void signs(Kit h) {
        h.fill(136, -40, 109, 136, -39, 109, IRON);
        Lights.sign(h.to(136, -39, 110), "ORE BELT/UP THE SHAFT/TO THE STORE/WEST WALL");
        h.set(134, -40, 109, IRON);
        Lights.sign(h.to(134, -40, 110), "SECOND BELT");
        // The lever on its own low post with a yellow mark.
        h.set(141, -40, 110, IRON).set(141, -41, 110, "minecraft:yellow_concrete").set(141, -41, 111, "minecraft:yellow_concrete");
        h.set(LEVER.getX(), LEVER.getY(), LEVER.getZ(), "minecraft:lever[face=floor,facing=north]").works(LEVER.getX(), LEVER.getY(), LEVER.getZ(), RUN, How.FLIP);
        Lights.sign(h.to(141, -40, 111), "ORE BELT/START / STOP");
        for (int z : new int[]{106, 108}) h.set(121, -38, z, ORANGE);
        h.set(122, -41, 107, "minecraft:yellow_concrete").set(122, -41, 108, WARM + "[facing=up,across=true]");
        Lights.sign(h.to(122, -38, 108).turned(Rotation.COUNTERCLOCKWISE_90), "AND COMES/OUT HERE");
    }

    // ---------------------------------------------------------------- the weigh booth

    private static void booth(Builder b, Kit h) {
        String post = "create:metal_girder[axis=y]|minecraft:iron_bars";
        for (int x = 122; x <= 128; x++) h.set(x, -40, 118, DARK).fill(x, -39, 118, x, -38, 118, PANE);
        for (int z = 118; z <= 124; z++) if (z != 120 && z != 121) h.set(128, -40, z, DARK).fill(128, -39, z, 128, -38, z, PANE);
        for (int[] p : new int[][]{{122, 118}, {125, 118}, {128, 118}, {128, 119}, {128, 122}}) h.fill(p[0], -40, p[1], p[0], -38, p[1], post);
        h.fill(122, -37, 118, 128, -37, 118, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars").fill(128, -37, 119, 128, -37, 124, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars");
        h.fill(121, -40, 119, 121, -38, 120, DARK);
        // The desk, the book and what is stuck to it.
        for (int x = 123; x <= 126; x++) h.set(x, -40, 123, "allclear:hull_plate_slab[type=top]");
        h.lectern(124, -39, 123, Direction.NORTH, weighBook());
        h.lay(125, -39, 123, "minecraft:iron_nugget", 3).lay(126, -39, 123, "minecraft:paper", 1);
        h.set(123, -39, 123, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        h.set(124, -40, 121, SEAT);
        Props.draw("scales", Kit.at(b, 122, -40, 120, Direction.EAST), 1);
        Props.draw("sweeping", Kit.at(b, 127, -40, 124, Direction.NORTH), 0);
        Kit s = h.to(124, -38, 124).turned(Rotation.CLOCKWISE_180);
        Lights.sign(h.to(122, -39, 117).turned(Rotation.CLOCKWISE_180), "WEIGH DESK");
        Lights.note(s, "Gudrun 17.5/Tibor 20/Ioan 16/Lupe 19");
        Lights.note(h.to(123, -38, 124).turned(Rotation.CLOCKWISE_180), "Sefa 18/Pranab 17.9/Jun 18.5");
        h.set(126, -36, 123, "minecraft:lantern[hanging=true]").fill(126, -35, 123, 126, -30, 123, "minecraft:chain");
        h.lay(122, -40, 122, "minecraft:paper", 5).set(122, -40, 123, "supplementaries:book_pile[books=3]|minecraft:candle");
    }

    private static ItemStack weighBook() {
        ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
        s.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Weigh book"), "G.A.", 0,
                List.of(Filterable.passThrough(Component.literal("20 May. §n18.4 tonnes§r. Full. That is the load. All seven present, for once. G.A.\n\n§n18.4§r\n‾‾‾‾"))), true));
        return s;
    }

    // ---------------------------------------------------------------- the docking stop and the bell

    private static void dock(Kit h) {
        for (int x = 142; x <= 146; x++) for (int z = 117; z <= 123; z++)
            if (x == 142 || z == 117 || z == 123) h.set(x, -41, z, (x + z) % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete");
        // Worn bumpers.
        for (int x = 144; x <= 146; x++) h.set(x, -40, 124, x == 145 ? "minecraft:gray_wool" : "minecraft:black_concrete").set(x, -39, 124, "minecraft:polished_blackstone_slab[type=bottom]");
        for (int z : new int[]{119, 122}) h.set(147, -40, z, "minecraft:black_concrete").set(147, -39, z, "minecraft:polished_blackstone_button[face=wall,facing=west]");
        h.fill(147, -40, 123, 147, -38, 123, ORANGE);
        Lights.sign(h.to(145, -38, 124).turned(Rotation.CLOCKWISE_180), "DUMPLING/UNLOADS HERE");
        // The chock painted like cheese, with a bite out of it.
        h.set(146, -40, 118, "minecraft:smooth_sandstone_stairs[facing=east,half=bottom]");
    }

    private static void bell(Kit h) {
        h.set(142, -41, 117, "minecraft:yellow_concrete").set(142, -40, 117, IRON).set(143, -41, 117, "minecraft:yellow_concrete");
        h.set(143, -40, 117, IRON).shows(143, -40, 117, BELL, IRON, "minecraft:redstone_block");
        h.set(143, -39, 117, "minecraft:bell[attachment=floor,facing=north]");
        h.set(142, -39, 117, "minecraft:lever[face=floor,facing=north]").works(142, -39, 117, BELL, How.PRESS);
        Lights.sign(h.to(143, -40, 116).turned(Rotation.CLOCKWISE_180), "ONE: STOP/TWO: GO/THREE: CAKE/SEFA");
    }

    // ---------------------------------------------------------------- everything around

    private static void around(Builder b, Kit h) {
        // Behind the belt: spares along the north wall.
        Props.draw("parts-bins", Kit.at(b, 122, -40, 104, Direction.SOUTH), 0);
        Props.draw("spares-rack", Kit.at(b, 126, -40, 104, Direction.SOUTH), 1);
        Props.draw("gas-bottles", Kit.at(b, 130, -40, 104, Direction.SOUTH), 0);
        Props.draw("barrels", Kit.at(b, 144, -40, 104, Direction.SOUTH), 2);
        // West wall.
        Props.draw("hose-reel", Kit.at(b, 121, -40, 113, Direction.EAST), 0);
        Props.draw("notices", Kit.at(b, 121, -40, 117, Direction.EAST), 1);
        // South wall, east of the Quiet Room's door: spare rollers and a cart.
        Props.draw("pipe-rack", Kit.at(b, 141, -40, 124, Direction.NORTH), 1);
        Props.draw("tool-cart", Kit.at(b, 137, -40, 121, Direction.NORTH), 0);
        Props.draw("pallet", Kit.at(b, 139, -40, 119, Direction.NORTH), 2);
        // Lamp poles.
        for (int[] p : new int[][]{{136, 117}, {129, 117}, {141, 123}}) {
            h.set(p[0], -40, p[1], IRON).fill(p[0], -39, p[1], p[0], -38, p[1], "minecraft:iron_bars").set(p[0], -37, p[1], "minecraft:lantern");
        }
        // Hoses on the floor, coiled and run out.
        h.fill(122, -40, 116, 125, -40, 116, "minecraft:chain[axis=x]").set(126, -40, 116, "create:copper_valve_handle[facing=up]|minecraft:lever[face=floor]");
        h.set(142, -40, 105, "minecraft:cobbled_deepslate_slab[type=bottom]").set(145, -40, 106, "create:fluid_pipe|minecraft:iron_bars");
        // Three piles of spilled ore, and dust round them.
        pile(h, 121, 105, 1, 1);
        pile(h, 147, 108, -1, 1);
        pile(h, 136, 123, 1, -1);
        for (int[] d : new int[][]{{124, 105}, {141, 116}, {137, 124}, {129, 108}, {145, 116}})
            h.set(d[0], -40, d[1], "minecraft:light_gray_carpet");
        // Ioan's bag from the last load.
        h.set(135, -40, 106, IRON).set(135, -39, 106, "supplementaries:sack|minecraft:brown_wool").put(135, -39, 106, "minecraft:raw_iron*3");
        Lights.note(h.to(135, -40, 107), "the last one");
    }

    private static void pile(Kit h, int x, int z, int dx, int dz) {
        h.set(x, -40, z, "minecraft:raw_iron_block").set(x, -39, z, "minecraft:cobbled_deepslate_slab[type=bottom]");
        h.set(x + dx, -40, z, "allclear:cradlite_ore").set(x, -40, z + dz, "minecraft:cobbled_deepslate_stairs[facing=north]");
        h.set(x + 2 * dx, -40, z, "minecraft:tuff_slab[type=bottom]").set(x + dx, -40, z + dz, "minecraft:cobbled_deepslate_slab[type=bottom]");
    }

    // ---------------------------------------------------------------- the line

    private static void belt(Kit h, int x, int y, String slope, int n) {
        for (int i = 0; i < n; i++) h.set(x - i, y + (slope.equals("upward") ? i : 0), 107, "create:belt[facing=west,slope=" + slope + ",casing=false,part=" + (i == 0 ? "start" : i == n - 1 ? "end" : "middle") + "]");
    }

    private static void chain(Kit h, int x0, int y) {
        for (int i = 0; i < 2; i++) h.set(x0 + i, y, 106, "create:encased_chain_drive[axis=z,axis_along_first=true,part=" + (i == 0 ? "start" : "end") + "]");
    }

    /** The water, the wheel, the clutch, the cogs, three belts, the bin and the way down: drawn once, in one piece. */
    private static void line(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        // The trough: water falls past the wheel's east side and stays where it is.
        h.fill(140, -40, 103, 140, -39, 103, IRON).fill(141, -40, 104, 141, -39, 104, IRON).fill(140, -40, 105, 140, -39, 105, GLASS).set(139, -39, 104, GLASS);
        h.set(140, -40, 104, "minecraft:water[level=8]").set(140, -39, 104, "minecraft:water[level=0]");
        h.set(139, -40, 104, "create:water_wheel[facing=south]");
        h.set(139, -40, 105, "create:clutch[axis=z,powered=true]").shows(138, -40, 105, RUN, "minecraft:redstone_block", DARK);
        h.set(139, -40, 106, "create:large_cogwheel[axis=z]").set(138, -39, 106, "create:cogwheel[axis=z]");
        chain(h, 133, -39);
        chain(h, 124, -31);
        belt(h, 138, -39, "horizontal", 5);
        belt(h, 133, -39, "upward", 9);
        belt(h, 124, -31, "horizontal", 3);
        // The bin: a player's ore goes in here, and a funnel lays it on the belt.
        h.fill(139, -40, 107, 139, -39, 107, ORANGE);
        h.fill(139, -41, 108, 139, -41, 110, "minecraft:yellow_concrete");
        Lights.sign(h.to(140, -39, 107).turned(Rotation.COUNTERCLOCKWISE_90), "ORE IN HERE/IT RIDES UP/THE BELT");
        Works.drawer(h.to(BIN.getX(), BIN.getY(), BIN.getZ()), 4, false, "minecraft:raw_iron*128");      // the last load, still waiting; three compartments free for other ores
        h.set(138, -38, 107, "create:andesite_belt_funnel[facing=west,shape=pushing]");
        Lights.sign(h.to(139, -39, 108), "THEN PULL/THE LEVER");
        // At the top a funnel turns it down the chute, into the store at the foot of the wall.
        Works.drawer(h.to(STORE.getX(), STORE.getY(), STORE.getZ()), 4, false);
        h.fill(121, -39, 107, 121, -30, 107, "create:chute[facing=down]");
        h.set(122, -30, 107, "create:andesite_belt_funnel[facing=east,shape=retracted]");
    }
}

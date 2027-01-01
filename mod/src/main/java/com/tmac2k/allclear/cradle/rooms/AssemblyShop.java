package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Shells;
import com.tmac2k.allclear.cradle.kit.Shells.Bay;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * W3, Assembly Shop. Its card is in docs/cradle/rooms.md. Seen from the door: Jun's bench at the left, the belt across the
 * room at a table's height with the press at its west end, and behind it the wall of mechanical crafters with big cogwheels
 * turning round it.
 *
 * <p>One shaft turns it all: in over the port, along the south wall, down and north under the floor. It goes on to the
 * north wall for the cogwheels, which always turn. A branch goes through the lever's clutch to two cogs under the floor
 * grate, which bring 64 down to 32 for the belt and the press.
 */
public final class AssemblyShop {
    private static final String ON = "W3:line", IRON = "create:industrial_iron_block", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark", PALE = "allclear:hull_plate",
            SLAB = "allclear:hull_plate_dark_slab", LAMP = "createdeco:yellow_industrial_iron_lamp", STRIP = "allclear:light_strip_warm_white",
            TRAY = "bits_n_bobs:industrial_grating_panel", GIRDER = "create:metal_girder", BARS = "createdeco:industrial_iron_bars";
    private static final BlockPos FEED = new BlockPos(57, 72, 98), STORE = new BlockPos(75, 72, 98);

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(67, 73, 90)
            .clear(65, 70, 101, 69, 72, 109, "the way in, and the sight of the crafter wall")
            .clear(63, 70, 91, 71, 72, 96, "room to stand at the crafters and load them")
            .clear(64, 70, 99, 66, 72, 100, "square 2, for the player's deployer")
            .clear(68, 70, 99, 70, 72, 100, "square 3, for the player's saw")
            .clear(72, 70, 99, 74, 72, 100, "square 4, for the player's arm")
            .clear(73, 70, 101, 77, 72, 105, "square 5, for the player's assembler")
            .target("crafter wall", 67, 70, 91).target("square 2", 65, 70, 99).target("square 3", 69, 70, 99).target("square 4", 73, 70, 99).target("square 5", 75, 70, 103)
            .target("bench", 60, 70, 105).target("parts cage", 59, 70, 92).target("belt lever", 63, 70, 103)
            .allow("create:belt", "create:mechanical_crafter")
            .whole("W3_line", new Box(55, 64, 87, 79, 80, 112), AssemblyShop::line)
            .then("W3:line", (level, at, on, player) -> {
                int[] n = {0};
                java.util.function.Consumer<net.neoforged.neoforge.event.tick.ServerTickEvent.Post>[] f = new java.util.function.Consumer[1];
                f[0] = e -> {
                    if (++n[0] % 100 != 0) return;
                    for (int[] o : new int[][]{{-1, 2, -4}, {-2, 0, -4}, {-5, 0, -4}, {-6, 1, -4}, {-5, 1, -4}, {12, 1, -4}, {11, 1, -4}}) {
                        var be = level.getBlockEntity(at.offset(o[0], o[1], o[2]));
                        var s = be == null ? "none" : be.saveWithoutMetadata(level.registryAccess()).toString();
                        com.mojang.logging.LogUtils.getLogger().info("[CRADLE] PROBE " + on + " " + o[0] + " " + level.getBlockState(at.offset(o[0], o[1], o[2])).getBlock() + " " + s.substring(0, Math.min(600, s.length())));
                    }
                    if (n[0] >= 300) net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(f[0]);
                };
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(f[0]);
            })
            .view("bench", 61, 70, 101, 58, 71, 106).view("line", 74, 70, 104, 62, 72, 97).view("cage", 63, 70, 96, 58, 71, 91)
            .line(new BlockPos(63, 71, 102), Map.of(FEED, "minecraft:iron_ingot"), Map.of(STORE, "create:iron_sheet"));

    private AssemblyShop() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(PALE));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = lab(b);
        floor(h);
        sides(b, r);
        south(b, r, h);
        north(h);
        ceiling(h);
        crafters(h);
        belt(h);
        squares(h);
        lever(h);
        cage(h);
        bench(h);
        life(b, r, h);
    }

    /** A hand whose u, v, d are the lab's own x, y, z. */
    private static Kit lab(Builder b) { return Kit.at(b, 0, 0, 0, Direction.SOUTH); }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        h.fill(55, 69, 87, 79, 69, 110, DARK);
        for (int x = 57; x <= 77; x++) for (int z = 89; z <= 108; z++) {
            boolean way = x >= 65 && x <= 69 && z >= 101 || z >= 102 && z <= 103 && x >= 59 && x <= 72;
            h.set(x, 69, z, way ? "minecraft:light_gray_concrete" : h.roll(x, 69, z, 3, 14) == 0 ? "minecraft:andesite" : "minecraft:polished_andesite");
        }
        // The orange lines: either side of the way in, and along the front of the line.
        for (int z = 104; z <= 108; z++) h.set(64, 69, z, ORANGE).set(70, 69, z, ORANGE);
        h.fill(59, 69, 101, 77, 69, 101, ORANGE).fill(63, 69, 96, 71, 69, 96, ORANGE);
        // The pit with the belt's drive in it, under a grating, lit.
        h.fill(59, 65, 95, 63, 65, 98, DARK).air(59, 66, 95, 63, 68, 98);
        for (int x = 60; x <= 62; x++) for (int z = 96; z <= 97; z++) h.set(x, 69, z, "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]");
        h.set(59, 65, 96, "minecraft:ochre_froglight").set(63, 65, 96, "minecraft:ochre_froglight");
    }

    /** The long walls: the kit's bays, two tool bays in the east wall that are not alike. */
    private static void sides(Builder b, Box r) {
        Shells.wall(Shells.wallOf(b, r, Direction.EAST), 22, 9, Style.WORKS, Bay.PANEL, Bay.TOOLS, Bay.PIPES, Bay.TOOLS);
        Shells.wall(Shells.wallOf(b, r, Direction.WEST), 22, 9, Style.WORKS, Bay.BOARD, Bay.PANEL, Bay.CABLES, Bay.GIRDERS);
    }

    private static void south(Builder b, Box r, Kit h) {
        Kit s = Shells.wallOf(b, r, Direction.SOUTH);            // u runs from x 78 westwards
        Shells.wall(s, 9, 9, Style.WORKS, Bay.LOCKERS, Bay.PANEL);
        Shells.wall(s.to(14, 0, 0), 9, 9, Style.WORKS, Bay.CABLES, Bay.SHELVES);
        s.fill(9, 0, 0, 13, 8, 0, PALE);
        Shells.door(s.to(9, 0, 0), 5, 4, 9, Style.WORKS, "minecraft:orange_concrete", "ASSEMBLY SHOP");
        h.air(63, 70, 106, 63, 72, 108).air(71, 70, 106, 71, 72, 108);
        Works.portFrame(s.to(15, 0, 0), true, DARK);             // x 63
        Works.portFrame(s.to(7, 0, 0), false, DARK);             // x 71
        // Water and power end over the ports in the room's own fittings.
        h.set(71, 74, 109, "create:copper_casing").set(71, 74, 108, "create:copper_valve_handle[facing=north]");
        h.set(63, 76, 109, "factory_blocks:metalbox").set(63, 76, 108, "createdeco:decal_electrical[face=wall,facing=north]");
    }

    /** Behind the crafters: pale plate cut by orange uprights, a dark backboard, and vents over it. */
    private static void north(Kit h) {
        for (int x = 56; x <= 78; x++) {
            boolean rib = x == 56 || x == 59 || x == 75 || x == 78;
            h.fill(x, 70, 88, x, 78, 88, rib ? ORANGE : PALE).set(x, 70, 88, DARK);
            if (!rib) h.set(x, 74, 88, IRON);
        }
        h.fill(62, 70, 88, 72, 76, 88, DARK);
        for (int x : new int[]{57, 76}) {
            h.fill(x, 72, 88, x + 1, 72, 88, "allclear:hull_vent[facing=south]").fill(x, 76, 88, x + 1, 76, 88, "allclear:hull_vent[facing=south]");
            Lights.lamp(h.to(x, 75, 89), Lights.Lamp.STRIP, 0);
            Lights.lamp(h.to(x + 1, 75, 89), Lights.Lamp.STRIP, 0);
        }
    }

    private static void ceiling(Kit h) {
        for (int z : new int[]{91, 95, 99, 103, 107}) {
            h.fill(57, 78, z, 77, 78, z, ORANGE);
            h.set(57, 77, z, ORANGE).set(77, 77, z, ORANGE);
        }
        for (int z : new int[]{93, 97, 101, 105}) for (int x : new int[]{59, 64, 70, 75}) h.set(x, 78, z, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
        for (int x : new int[]{61, 67, 73}) for (int z : new int[]{93, 101, 105}) h.set(x, 78, z, STRIP + "[facing=down,across=true]");
        for (int z = 88; z <= 109; z++) if (z % 4 != 3) h.set(62, 78, z, TRAY + "[facing=down]").set(72, 78, z, "createdeco:iron_sheet_metal[axis=z]");
        // Conduit and pipe along the roof between the beams.
        for (int z = 88; z <= 109; z++) if (z % 4 != 3) h.set(66, 78, z, "create:glass_fluid_pipe[axis=z]").set(68, 78, z, "create:glass_fluid_pipe[axis=z]")
                .set(58, 78, z, "minecraft:lightning_rod[facing=north]").set(76, 78, z, "minecraft:chain[axis=z]");
        // Lamps over the crafter wall.
        for (int x = 64; x <= 70; x += 2) h.set(x, 78, 91, LAMP + "[facing=down,lit=true,inverted=true]");
        // The hoist rail over the belt, its block and its hook.
        h.fill(57, 77, 98, 77, 77, 98, GIRDER + "[axis=x,x=true]");
        h.set(71, 76, 98, "create:rope_pulley[axis=x]").set(71, 75, 98, "minecraft:chain[axis=y]").set(71, 74, 98, "minecraft:grindstone[face=ceiling,facing=east]");
    }

    // ---------------------------------------------------------------- the hero

    private static void crafters(Kit h) {
        // The frame: a dark foot with lamps, orange posts and head.
        h.fill(63, 70, 90, 71, 70, 90, DARK);
        for (int x : new int[]{63, 71}) h.fill(x, 70, 90, x, 76, 90, ORANGE);
        h.fill(63, 76, 90, 71, 76, 90, ORANGE);
        for (int x = 64; x <= 70; x++) for (int y = 71; y <= 75; y++) h.set(x, y, 90, "create:mechanical_crafter[facing=south,pointing=" + (x == 67 && y == 71 ? "up" : y > 71 ? "down" : x < 67 ? "right" : "left") + "]");
        for (int x : new int[]{63, 71}) for (int y : new int[]{71, 74}) h.set(x, y, 91, LAMP + "[facing=south,lit=true,inverted=true]");
        for (int x : new int[]{64, 70}) h.set(x, 70, 91, STRIP + "[facing=south,across=true]");
        Lights.sign(h.to(67, 76, 91), "CRAFTER WALL/YOURS TO USE");
    }

    // ---------------------------------------------------------------- the line's fittings

    private static void belt(Kit h) {
        // The belt's legs, with a warm light beside each.
        for (int x = 59; x <= 71; x += 4) h.set(x, 70, 98, GIRDER + "[axis=y]").set(x + 1, 70, 98, x == 59 ? DARK : "minecraft:ochre_froglight");
        h.fill(57, 70, 98, 57, 71, 98, IRON).fill(75, 70, 98, 75, 71, 98, IRON).set(62, 70, 98, IRON);
        Lights.sign(h.to(62, 70, 99), "1 PRESS/IRON INGOTS TO/IRON SHEETS");
        Lights.sign(h.to(57, 71, 99), "IRON STOCK");
        Lights.sign(h.to(75, 71, 99), "IRON SHEETS");
    }

    private static void squares(Kit h) {
        Works.square(h.to(64, 70, 99), 3, 2, "2 DEPLOYER");
        Works.square(h.to(68, 70, 99), 3, 2, "3 SAW");
        Works.square(h.to(72, 70, 99), 3, 2, "4 ARM");
        Works.square(h.to(73, 70, 101), 5, 5, "5 ASSEMBLER");
    }

    private static void lever(Kit h) {
        h.set(63, 70, 102, IRON).set(63, 71, 102, "minecraft:lever[face=floor,facing=north]").works(63, 71, 102, ON, How.FLIP);
        Lights.sign(h.to(63, 70, 103), "BELT LEVER/DOWN: GOES/UP: STOPS");
        h.shows(62, 70, 102, ON, LAMP + "[facing=up,lit=false,inverted=false]", LAMP + "[facing=up,lit=true,inverted=true]");
    }

    // ---------------------------------------------------------------- the parts cage

    private static void cage(Kit h) {
        for (int z = 89; z <= 94; z++) h.fill(61, 70, z, 61, 72, z, BARS + "[north=true,south=true]|minecraft:iron_bars[north=true,south=true]");
        for (int x : new int[]{57, 60}) h.fill(x, 70, 94, x, 72, 94, BARS + "[east=true,west=true]|minecraft:iron_bars[east=true,west=true]");
        h.fill(57, 73, 94, 61, 73, 94, GIRDER + "[axis=x,x=true]").fill(61, 73, 89, 61, 73, 93, GIRDER + "[axis=z,z=true]");
        h.fill(58, 70, 94, 58, 72, 94, IRON);
        Lights.sign(h.to(58, 72, 95), "BORROW IT/BRING IT BACK/THE SAME WEEK/G.A.");
        // Labelled bins along the back, a few parts in each.
        String[] parts = {"create:cogwheel*24", "create:large_cogwheel*8", "create:shaft*32", "create:andesite_alloy*16"}, names = {"COGS", "BIG COGS", "SHAFTS", "ALLOY"};
        for (int i = 0; i < 4; i++) {
            int x = 57 + i;
            h.set(x, 70, 89, IRON);
            Works.drawer(h.to(x, 71, 89), 1, true, parts[i]);
            Lights.sign(h.to(x, 70, 90), names[i]);
            h.set(x, 72, 89, "minecraft:iron_trapdoor[half=top]");
        }
        h.set(57, 73, 89, "chipped:metal_barrel[facing=south]").set(58, 73, 89, "supplementaries:jar[facing=south]").put(58, 73, 89, "minecraft:iron_nugget*14");
        h.set(60, 73, 89, "allclear:supply_case[facing=south]").set(57, 70, 92, "chipped:metal_barrel[facing=up]").put(57, 70, 92, "create:iron_sheet*6", "create:wrench");
        h.set(57, 71, 92, "create:orange_toolbox[facing=east]").set(57, 70, 93, "allclear:supply_case[facing=east]");
    }

    // ---------------------------------------------------------------- Jun's bench

    private static void bench(Kit h) {
        // Along the west wall, facing east; the drawings over it.
        h.fill(57, 70, 103, 57, 70, 107, SLAB + "[type=top]").set(57, 70, 103, IRON).set(57, 70, 107, "chipped:metal_barrel[facing=east]");
        h.put(57, 70, 107, "create:brass_sheet*3", "minecraft:feather*5", "minecraft:string*2");
        // The vice, the tray of tiny gears, the magnifier, the lamp.
        h.set(57, 71, 103, "minecraft:grindstone[face=floor,facing=north]");
        h.set(57, 71, 104, "minecraft:light_weighted_pressure_plate").lay(57, 71, 104, "create:cogwheel", 1);
        h.lay(57, 71, 105, "minecraft:spyglass", 3);
        h.set(57, 71, 107, "supplementaries:candle_holder_orange[candles=3,face=floor,lit=true]|minecraft:orange_candle[candles=3,lit=true]");
        // The bird, half finished: a copper body on a thin stand, one wing raised and one not there yet.
        h.set(59, 70, 105, IRON).set(59, 71, 105, "minecraft:lightning_rod[facing=up]").set(59, 72, 105, "minecraft:waxed_cut_copper_stairs[facing=south,half=top]");
        h.set(59, 72, 104, "minecraft:waxed_copper_trapdoor[facing=north,open=true,half=bottom]|minecraft:iron_trapdoor[facing=north,open=true]");
        h.set(59, 72, 106, "minecraft:end_rod[facing=south]");
        Lights.lamp(h.to(59, 70, 106), Lights.Lamp.STRIP, 0);
        // Beside it the 13 mm spanner, and what is still to go in.
        h.set(58, 70, 105, "minecraft:smooth_stone_slab[type=top]").lay(58, 71, 105, "create:wrench", 2);
        h.set(58, 70, 104, "minecraft:smooth_stone_slab[type=top]").lay(58, 71, 104, "create:precision_mechanism", 0);
        h.set(58, 70, 107, "create:brown_seat");
        // Three failed birds, in the bin.
        for (int x = 59; x <= 61; x++) h.set(x, 70, 108, "minecraft:cauldron");
        h.lay(59, 71, 108, "minecraft:iron_ingot", 1).lay(60, 71, 108, "minecraft:iron_nugget", 5).lay(61, 71, 108, "minecraft:charcoal", 3);
        // Over the bench: the wing, copied from a folded bird, and everybody's birthdays.
        Kit w = h.to(57, 72, 104).turned(net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90);
        h.fill(56, 72, 102, 56, 72, 108, DARK);
        w.hang(0, 0, 0, "minecraft:map", 1).hang(1, 0, 0, "minecraft:paper", 1).hang(1, 1, 0, "minecraft:feather", 0);
        Lights.note(w.to(-1, 0, 0), "gudrun 8 jan./ioan 14 feb./(lupe 27 may.)/sefa 11 aug.");
        Lights.note(w.to(-2, 0, 0), "pranab 2 oct./tibor 30 nov/(do not/mention)");
        Lights.note(w.to(-3, 0, 0), "me 19 dec.");
        h.set(57, 74, 105, LAMP + "[facing=east,lit=true,inverted=true]").set(59, 78, 105, "minecraft:chain[axis=y]").set(59, 77, 105, "minecraft:chain[axis=y]").set(59, 76, 105, "minecraft:lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- what was left about

    private static void life(Builder b, Box r, Kit h) {
        Kit north = Shells.wallOf(b, r, Direction.NORTH), east = Shells.wallOf(b, r, Direction.EAST), west = Shells.wallOf(b, r, Direction.WEST);
        Props.draw("spares-rack", north.to(19, 0, 1), 1);
        Props.draw("pallet", h.to(72, 70, 92), 0);
        Props.draw("tool-wall", east.to(4, 0, 1), 1);
        Props.draw("tool-cart", h.to(74, 70, 96), 0);
        Props.draw("pipe-rack", west.to(8, 0, 1), 0);
        Props.draw("gas-bottles", east.to(19, 0, 1), 0);
        h.set(78, 72, 107, PALE);                                   // behind the cylinders' fire mark
        // Iron offcuts under the press end, and sheets stacked by the store.
        h.set(57, 70, 100, IRON).set(57, 71, 100, "minecraft:heavy_weighted_pressure_plate").set(57, 70, 101, SLAB + "[type=bottom]").set(58, 70, 100, "minecraft:iron_trapdoor[half=bottom]");
        h.set(74, 70, 97, IRON).set(74, 71, 97, "minecraft:heavy_weighted_pressure_plate").set(75, 70, 97, "chipped:metal_barrel[facing=up]").put(75, 70, 97, "create:iron_sheet*9");
        // The product, by the door.
        Works.sample(h.to(73, 70, 107), "minecraft:iron_ingot", true, false);
        Works.sample(h.to(75, 70, 107), "create:iron_sheet", false, false);
        h.set(74, 70, 107, IRON);
        Lights.sign(h.to(74, 70, 108), "THIS ROOM MAKES/IRON SHEETS");
    }

    // ---------------------------------------------------------------- the line

    private static void shaft(Kit h, String axis, int x0, int y0, int z0, int x1, int y1, int z1) { h.fill(x0, y0, z0, x1, y1, z1, "create:shaft[axis=" + axis + "]"); }

    /** The belt, the press, both stores and all that turns them and the big cogwheels: drawn once, in one piece, after the room. */
    private static void line(Builder b) {
        Kit h = lab(b);
        String box = "create:gearbox[axis=", casing = "create:brass_encased_shaft[axis=";
        // In over the port, west along the wall, down, and north under the floor.
        h.set(63, 74, 109, box + "y]").set(60, 74, 109, box + "z]");
        shaft(h, "x", 61, 74, 109, 62, 74, 109);
        h.fill(60, 68, 109, 60, 73, 109, casing + "y]");
        h.set(60, 67, 109, box + "x]");
        shaft(h, "z", 60, 67, 89, 60, 67, 108);
        h.set(60, 67, 88, box + "y]");
        // Always turning: the cogwheels round the crafters.
        shaft(h, "x", 61, 67, 88, 73, 67, 88);
        for (int x : new int[]{61, 73}) {
            h.set(x, 67, 88, box + "z]");
            h.fill(x, 68, 88, x, 72, 88, casing + "y]");
            h.set(x, 73, 88, box + "x]").set(x, 73, 89, "create:large_cogwheel[axis=z]");
        }
        h.fill(61, 74, 88, 61, 76, 88, casing + "y]");
        h.set(61, 77, 88, box + "z]");
        shaft(h, "x", 62, 77, 88, 70, 77, 88);
        for (int x : new int[]{64, 70}) h.set(x, 77, 88, box + "y]").set(x, 77, 89, "create:large_cogwheel[axis=z]");
        // The branch for the belt: the lever's clutch, then a small cog on a large one.
        h.set(60, 67, 97, box + "y]").set(61, 67, 97, "create:clutch[axis=x,powered=true]").shows(61, 66, 97, ON, "minecraft:redstone_block", "factory_blocks:metalbox");
        h.set(62, 67, 97, box + "z]").set(62, 68, 97, "create:cogwheel[axis=y]").set(61, 68, 96, "create:large_cogwheel[axis=y]");
        h.fill(61, 69, 96, 61, 70, 96, casing + "y]");
        h.set(61, 71, 96, box + "x]").set(61, 72, 96, casing + "y]").set(61, 73, 96, box + "x]");
        h.set(61, 71, 97, casing + "z]").set(61, 73, 97, casing + "z]").set(61, 73, 98, box + "y]");
        h.set(62, 73, 98, "create:mechanical_press[facing=east]");
        // The belt: stock in at the west end, sheets out at the east.
        for (int x = 58; x <= 74; x++) h.set(x, 71, 98, "create:belt[facing=east,slope=horizontal,casing=false,part=" + (x == 58 ? "start" : x == 74 ? "end" : x == 61 ? "pulley" : "middle") + "]");
        Works.drawer(h.to(57, 72, 98), 1, true, "minecraft:iron_ingot*8192");
        upgrade(h, FEED);
        h.set(58, 72, 98, "create:andesite_belt_funnel[facing=east,shape=pushing]");
        h.set(74, 72, 98, "create:andesite_belt_funnel[facing=west,shape=retracted]");
        Works.drawer(h.to(75, 72, 98), 1, true, "create:iron_sheet*1");      // locked to its own kind: a stray thing cannot block it
        upgrade(h, STORE);
    }

    private static void upgrade(Kit h, BlockPos at) {
        h.data(at.getX(), at.getY(), at.getZ(), t -> {
            var slot = new net.minecraft.nbt.CompoundTag();
            slot.putInt("Slot", 0);
            slot.putString("id", "functionalstorage:netherite_upgrade");
            slot.putInt("count", 1);
            var items = new net.minecraft.nbt.ListTag();
            items.add(slot);
            t.getCompound("storageUpgrades").put("Items", items);
        });
    }
}

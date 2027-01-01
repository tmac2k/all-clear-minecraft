package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradleLab;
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
import java.util.function.Supplier;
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
    private static final BlockPos FEED = new BlockPos(57, 71, 98), STORE = new BlockPos(75, 71, 98);

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(67, 73, 90)
            .clear(65, 70, 101, 69, 72, 109, "the way in, and the sight of the crafter wall")
            .clear(63, 70, 91, 71, 72, 96, "room to stand at the crafters and load them")
            .clear(64, 70, 99, 66, 72, 100, "square 2, for the player's deployer")
            .clear(68, 70, 99, 70, 72, 100, "square 3, for the player's saw")
            .clear(72, 70, 99, 74, 72, 100, "square 4, for the player's arm")
            .clear(73, 70, 101, 77, 72, 105, "square 5, for the player's assembler")
            .target("crafter wall", 67, 70, 91).target("square 2", 65, 70, 99).target("square 3", 69, 70, 99).target("square 4", 73, 70, 99).target("square 5", 75, 70, 103)
            .target("bench", 60, 70, 105).target("parts cage", 59, 70, 92).target("belt lever", 63, 70, 103).target("crafter shaft", 73, 70, 89)
            .allow("create:belt", "create:mechanical_crafter")
            .whole("W3_line", new Box(55, 64, 87, 79, 80, 112), AssemblyShop::line)
            .view("bench", 61, 70, 101, 58, 71, 106).view("line", 74, 70, 104, 62, 72, 97).view("cage", 63, 70, 96, 58, 71, 91)
            .line(new BlockPos(63, 71, 102), Map.of(FEED, "minecraft:iron_ingot"), Map.of(STORE, "alltheores:iron_plate"));

    private AssemblyShop() {}

    public static void checks(Map<String, Supplier<CradleLab.Check>> to) { to.put("W3-crafter", CrafterRuns::new); }

    /** Turns the wall's shaft end, loads an iron pickaxe as a player would, presses the button and looks on the depot. */
    private static final class CrafterRuns implements CradleLab.Check {
        private BlockPos origin;

        private BlockPos at(int x, int y, int z) { return origin.offset(x, y, z); }

        private net.neoforged.neoforge.items.IItemHandler items(CradleLab lab, int x, int y, int z) { return lab.level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, at(x, y, z), null); }

        @Override
        public void start(CradleLab lab) {
            origin = lab.at.atY(0).offset(-(56 & ~15), 0, -(88 & ~15));
            BlockPos a = at(48, 0, 80).subtract(lab.at), b = at(86, 0, 118).subtract(lab.at);
            lab.hold(a.getX(), a.getZ(), b.getX(), b.getZ());
        }

        @Override
        public String tick(CradleLab lab, int t) {
            if (t == 1) for (int cx = origin.getX() + 52 >> 4; cx <= origin.getX() + 82 >> 4; cx++)
                for (int cz = origin.getZ() + 84 >> 4; cz <= origin.getZ() + 114 >> 4; cz++) {
                    var c = new net.minecraft.world.level.ChunkPos(cx, cz);
                    CradleRooms.room(Builder.live(lab.level, new net.minecraft.world.level.levelgen.structure.BoundingBox(c.getMinBlockX(), lab.level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), lab.level.getMaxBuildHeight() - 1, c.getMaxBlockZ()), origin, net.minecraft.world.level.block.Rotation.NONE), "W3");
                }
            if (t == 40) {
                lab.level.setBlockAndUpdate(at(73, 72, 89), Kit.state("create:creative_motor[facing=west]"));
                var motor = lab.level.getBlockEntity(at(73, 72, 89));
                var tag = motor.saveWithoutMetadata(lab.level.registryAccess());
                tag.putInt("ScrollValue", 64);
                motor.loadWithComponents(tag, lab.level.registryAccess());
                motor.setChanged();
            }
            if (t == 100) for (int[] s : new int[][]{{66, 73, 0}, {67, 73, 0}, {68, 73, 0}, {67, 72, 1}, {67, 71, 1}}) {
                var h = items(lab, s[0], s[1], 90);
                var one = Kit.item(s[2] == 0 ? "minecraft:iron_ingot" : "minecraft:stick");
                if (h == null || !h.insertItem(0, one, false).isEmpty()) return "FAIL the crafter at " + s[0] + " " + s[1] + " takes nothing";
            }
            if (t == 140) {
                BlockPos r = at(63, 72, 91).subtract(lab.at);
                lab.use(r.getX(), r.getY(), r.getZ(), Direction.UP);
            }
            if (t < 200 || t % 20 != 0) return null;
            var out = items(lab, 71, 71, 90);
            String held = out == null ? "no depot" : "";
            if (out != null) for (int i = 0; i < out.getSlots(); i++) if (!out.getStackInSlot(i).isEmpty()) held += out.getStackInSlot(i) + " ";
            if (held.contains("iron_pickaxe")) return "PASS an iron pickaxe on the depot";
            if (t < 900) return null;
            return "FAIL on the depot: " + held + "; wall turns at " + lab.level.getBlockEntity(at(67, 73, 90)).saveWithoutMetadata(lab.level.registryAccess()).getFloat("Speed") + "; lying about: " + lab.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at(67, 72, 90)).inflate(8)).stream().map(e -> e.getItem().toString() + e.blockPosition().subtract(origin).toShortString()).toList();
        }
    }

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
        h.set(74, 76, 98, "create:rope_pulley[axis=x]").set(74, 75, 98, "minecraft:chain[axis=y]").set(74, 74, 98, "minecraft:grindstone[face=ceiling,facing=east]");
    }

    // ---------------------------------------------------------------- the hero

    private static void crafters(Kit h) {
        // The frame: a dark foot with lamps, orange posts and head.
        h.fill(63, 70, 90, 71, 70, 90, DARK);
        for (int x : new int[]{63, 71}) h.fill(x, 70, 90, x, 76, 90, ORANGE);
        h.fill(63, 76, 90, 71, 76, 90, ORANGE);
        for (int x = 64; x <= 70; x++) for (int y = 71; y <= 75; y++) h.set(x, y, 90, "create:mechanical_crafter[facing=south,pointing=" + (y > 71 ? "down" : "right") + "]");
        for (int x : new int[]{63, 71}) for (int y : new int[]{71, 74}) h.set(x, y, 91, LAMP + "[facing=south,lit=true,inverted=true]");
        for (int x : new int[]{64, 70}) h.set(x, 70, 91, STRIP + "[facing=south,across=true]");
        // The last of the bottom row hands what it made to the depot.
        h.set(71, 71, 90, "create:depot");
        // Lit from under a hood over it, which carries its name.
        h.fill(63, 76, 91, 71, 76, 91, ORANGE);
        for (int x = 65; x <= 69; x += 2) h.set(x, 75, 91, STRIP + "[facing=down,across=true]");
        Lights.sign(h.to(67, 76, 92), "THE CRAFTER/WALL");
        // A button to start it with slots left empty, and the shaft end behind it for the player's power.
        h.set(63, 72, 91, "minecraft:polished_blackstone_button[face=wall,facing=south]");
        Lights.sign(h.to(63, 73, 91), "SLOTS FILLED?/PRESS TO START");
        // A cog in the frame meshes with the wall; its shaft comes out behind and turns east to an open end.
        h.set(71, 72, 90, "create:cogwheel[axis=z]").set(71, 72, 89, "create:gearbox[axis=y]").set(72, 72, 89, "create:shaft[axis=x]");
        h.set(72, 70, 91, "farmersdelight:black_canvas_sign[rotation=0]|minecraft:dark_oak_sign[rotation=0]").write(72, 70, 91, "NEEDS POWER/SHAFT INTO/THE BACK", net.minecraft.world.item.DyeColor.ORANGE, true);
    }

    // ---------------------------------------------------------------- the line's fittings

    private static void belt(Kit h) {
        h.set(57, 70, 98, IRON).set(75, 70, 98, IRON);
        // A step over the belt, beside the way in, clear of the sight of the wall.
        h.set(71, 70, 99, "allclear:hull_plate_dark_stairs[facing=north,half=bottom]").set(71, 70, 97, "allclear:hull_plate_dark_stairs[facing=south,half=bottom]");
        h.set(71, 71, 98, "allclear:hull_plate_dark_slab[type=bottom]");
        // Held by a post behind the belt.
        h.fill(72, 70, 97, 72, 71, 97, GIRDER + "[axis=y]").set(72, 71, 98, "allclear:hull_plate_dark_slab[type=bottom]");
        h.set(62, 70, 99, "farmersdelight:black_canvas_sign[rotation=0]|minecraft:dark_oak_sign[rotation=0]").write(62, 70, 99, "1 PRESS/IRON INGOTS TO/IRON PLATES", net.minecraft.world.item.DyeColor.ORANGE, true);
        Lights.sign(h.to(57, 71, 99), "IRON STOCK");
        Lights.sign(h.to(75, 71, 99), "IRON PLATES");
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
        h.fill(63, 70, 101, 63, 72, 101, IRON);
        Lights.sign(h.to(63, 72, 102), "START / STOP/THE BELT/ONE LEVER");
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
        h.set(60, 73, 89, "allclear:supply_case[facing=south]").set(57, 70, 92, "chipped:metal_barrel[facing=up]").put(57, 70, 92, "alltheores:iron_plate*6", "create:wrench");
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
        // The bird, half finished, on the bench and looking into the room: a copper body, a beak, one wing made and the other still a bare frame.
        h.set(59, 70, 104, "minecraft:smooth_stone_slab[type=top]").set(59, 70, 105, IRON).set(59, 70, 106, "minecraft:smooth_stone_slab[type=top]");
        h.fill(58, 70, 104, 58, 70, 106, "minecraft:smooth_stone_slab[type=top]").set(58, 71, 105, "minecraft:waxed_cut_copper_slab[type=bottom]").set(59, 71, 105, "minecraft:lightning_rod[facing=east]");
        h.set(58, 71, 104, "minecraft:waxed_copper_trapdoor[facing=north,open=true,half=bottom]|minecraft:iron_trapdoor[facing=north,open=true]").set(58, 71, 106, "minecraft:iron_trapdoor[facing=south,open=true]");
        // Beside it the 13 mm spanner, and what is still to go in.
        h.lay(59, 71, 104, "create:precision_mechanism", 0).lay(59, 71, 106, "create:wrench", 2);
        h.set(58, 70, 107, "create:brown_seat");
        // Three failed birds, each on its own bin.
        for (int x = 59; x <= 61; x++) h.set(x, 70, 107, "chipped:metal_barrel[facing=up]");
        h.set(59, 71, 107, "minecraft:waxed_exposed_copper_trapdoor[half=bottom,facing=east]|minecraft:iron_trapdoor[half=bottom]").lay(59, 71, 107, "minecraft:feather", 3);
        h.set(60, 71, 107, "minecraft:lightning_rod[facing=east]").lay(60, 71, 107, "minecraft:copper_ingot", 1);
        h.set(61, 71, 107, "minecraft:polished_blackstone_button[face=floor,facing=north]").lay(61, 71, 107, "minecraft:charcoal", 5);
        Lights.sign(h.to(60, 70, 106).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), "1 2 3/TOO HEAVY");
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
        Props.draw("tool-wall", east.to(4, 0, 1), 1);
        Props.draw("tool-cart", h.to(74, 70, 96), 0);
        Lights.sign(h.to(74, 70, 98), "HADDAD'S CART/press work:/parts in the/barrel by it");
        Props.draw("pipe-rack", west.to(8, 0, 1), 0);
        Props.draw("gas-bottles", east.to(19, 0, 1), 0);
        h.set(78, 72, 107, PALE);                                   // behind the cylinders' fire mark
        // Iron offcuts under the press end, and sheets stacked by the store.
        h.set(57, 70, 100, IRON).set(57, 71, 100, "minecraft:heavy_weighted_pressure_plate").set(57, 70, 101, SLAB + "[type=bottom]").set(58, 70, 100, "minecraft:iron_trapdoor[half=bottom]");
        h.set(74, 70, 97, IRON).set(74, 71, 97, "minecraft:heavy_weighted_pressure_plate").set(75, 70, 97, "chipped:metal_barrel[facing=up]").put(75, 70, 97, "alltheores:iron_plate*9");
        // The product, by the door.
        Works.sample(h.to(70, 70, 105), "minecraft:iron_ingot", true, false);
        Works.sample(h.to(72, 70, 105), "alltheores:iron_plate", false, false);
        h.set(71, 70, 105, IRON);
        Lights.sign(h.to(71, 70, 106), "THIS ROOM MAKES/IRON PLATES");
        Lights.sign(h.to(70, 70, 106), "GOES IN/IRON INGOTS");
        Lights.sign(h.to(72, 70, 106), "COMES OUT/IRON PLATES");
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
        shaft(h, "x", 61, 67, 88, 72, 67, 88);
        for (int x : new int[]{62, 72}) {
            h.set(x, 67, 88, box + "z]");
            h.fill(x, 68, 88, x, 72, 88, casing + "y]");
            h.set(x, 73, 88, box + "x]").set(x, 73, 89, "create:large_cogwheel[axis=z]");
        }
        h.fill(62, 74, 88, 62, 76, 88, casing + "y]");
        h.set(62, 77, 88, box + "z]");
        shaft(h, "x", 63, 77, 88, 70, 77, 88);
        for (int x : new int[]{64, 70}) h.set(x, 77, 88, box + "y]").set(x, 77, 89, "create:large_cogwheel[axis=z]");
        // The branch for the belt: the lever's clutch, then a small cog on a large one.
        h.set(60, 67, 97, box + "y]").set(61, 67, 97, "create:clutch[axis=x,powered=true]").shows(61, 66, 97, ON, "minecraft:redstone_block", "factory_blocks:metalbox");
        h.set(62, 67, 97, box + "z]").set(62, 68, 97, "create:cogwheel[axis=y]").set(61, 68, 96, "create:large_cogwheel[axis=y]");
        h.set(61, 69, 96, casing + "y]");
        h.set(61, 70, 96, box + "x]").set(61, 71, 96, casing + "y]").set(61, 72, 96, box + "x]");
        h.set(61, 70, 97, casing + "z]").set(61, 72, 97, casing + "z]").set(61, 72, 98, box + "y]");
        h.set(62, 72, 98, "create:mechanical_press[facing=east]");
        // The belt: stock in at the west end, sheets out at the east.
        for (int x = 58; x <= 74; x++) h.set(x, 70, 98, "create:belt[facing=east,slope=horizontal,casing=false,part=" + (x == 58 ? "start" : x == 74 ? "end" : x == 61 ? "pulley" : "middle") + "]");
        Works.drawer(h.to(57, 71, 98), 1, true, "minecraft:iron_ingot*128");
        upgrade(h, FEED);
        h.set(58, 71, 98, "create:andesite_belt_funnel[facing=east,shape=pushing]");
        h.set(74, 71, 98, "create:andesite_belt_funnel[facing=west,shape=retracted]");
        Works.drawer(h.to(75, 71, 98), 1, true, "alltheores:iron_plate*1");      // locked to its own kind: a stray thing cannot block it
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

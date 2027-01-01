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
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;

/**
 * H5, Fuel Works. Its card is in docs/cradle/rooms.md. From the door, looking north: seven numbered plinths in a row, five of
 * them named for the steps of making reactor fuel, and one coloured pipe run over them that dips to each. Four tanks east, the
 * acid corner and the uranium store west, the shift desk by the door.
 */
public final class FuelWorks {
    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange",
            IRON = "create:industrial_iron_block", PIPE = "create:glass_fluid_pipe", GIRDER = "create:metal_girder", WHITE = "minecraft:smooth_quartz",
            TOP = "allclear:hull_plate_slab[type=top]", DTOP = "allclear:hull_plate_dark_slab[type=top]", VENT = "allclear:hull_vent", WARM = "allclear:light_strip_warm_white",
            CEIL = "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight", FROG = "minecraft:ochre_froglight", LEAD = "create:framed_glass|minecraft:glass",
            GRATE = "minecraft:iron_trapdoor[half=top]", BARS = "createdeco:industrial_iron_bars|minecraft:iron_bars", BARREL = "chipped:metal_barrel", BOXM = "factory_blocks:metalbox";
    /** The one lever. */
    private static final String STEPS = "H5:steps";

    /** West edge of each plinth, and each step's colour: the pipe, the dip and the channel wear it. */
    private static final int[] PLINTH = {11, 16, 22, 28, 34, 40, 45};
    private static final String[] COLOUR = {"minecraft:yellow_concrete", "minecraft:light_blue_concrete", "minecraft:orange_concrete", "minecraft:brown_concrete",
            "minecraft:purple_concrete", "minecraft:light_gray_concrete", "minecraft:light_gray_concrete"};

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(29, 26, 95)
            .clear(11, 20, 100, 43, 22, 102, "the walk along the seven cases")
            .clear(27, 20, 103, 31, 22, 109, "the way in from the door")
            .target("enrichment chamber", 12, 20, 98).target("seventh plinth", 46, 20, 98).target("tanks", 45, 20, 104).target("shower", 13, 20, 106)
            .target("uranium store", 13, 20, 102).target("desk", 35, 20, 105).target("lever", 25, 20, 107)
            .view("tanks", 40, 20, 100, 47, 21, 105).view("acid", 17, 20, 103, 10, 21, 107).view("steps", 14, 20, 103, 44, 23, 95);

    private FuelWorks() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);                 // the lab's own coordinates
        floor(h);
        ceiling(h);
        north(b, h);
        walls(b, r);
        plinths(b, h);
        pipes(h);
        cases(b, h);
        lever(b, h);
        tanks(b, h);
        acid(b, h);
        store(b, h);
        desk(b, r, h);
        bench(b, h);
        middle(b, h);
    }

    // ---------------------------------------------------------------- floor and roof

    private static void floor(Kit h) {
        for (int x = 11; x <= 47; x++) for (int z = 93; z <= 108; z++) {
            boolean edge = x == 11 || x == 47 || z == 93 || z == 108;
            h.set(x, 19, z, edge ? "minecraft:gray_concrete" : z == 99 || z == 101 ? "minecraft:smooth_stone" : "minecraft:polished_andesite");
        }
        // Yellow leads from the door to the one lever.
        h.fill(28, 19, 106, 30, 19, 109, "minecraft:yellow_concrete").fill(24, 19, 106, 27, 19, 107, "minecraft:yellow_concrete").fill(24, 19, 105, 26, 19, 105, "minecraft:yellow_concrete");
        // The floor channel under its grating, plinth to plinth, in the pipe's colour.
        for (int x = 12; x <= 46; x++) h.set(x, 18, 98, COLOUR[step(x)]).set(x, 19, 98, GRATE);
    }

    /** Which step's colour a column belongs to: the run into a plinth's middle wears that plinth's colour. */
    private static int step(int x) {
        for (int i = 0; i < 7; i++) if (x <= PLINTH[i] + 1) return i;
        return 6;
    }

    private static void ceiling(Kit h) {
        h.fill(10, 29, 92, 48, 29, 109, WHITE);
        for (int x : new int[]{15, 21, 27, 33, 39, 44}) h.fill(x, 28, 93, x, 28, 108, DARK);
        for (int x = 11; x <= 47; x++) {
            if (x == 15 || x == 21 || x == 27 || x == 33 || x == 39 || x == 44) continue;
            h.set(x, 28, 98, "minecraft:smooth_quartz_slab[type=top]").set(x, 28, 104, "minecraft:smooth_quartz_slab[type=top]");
        }
        for (int x : new int[]{12, 18, 24, 30, 36, 42, 46}) for (int z : new int[]{96, 101, 107}) h.set(x, 29, z, FROG);
    }

    // ---------------------------------------------------------------- walls

    /** The wall behind the plinths: pale, ribbed between them, a pipe and a vent in each gap. */
    private static void north(Builder b, Kit h) {
        h.fill(10, 20, 92, 48, 28, 92, "minecraft:quartz_bricks").fill(10, 20, 92, 48, 20, 92, DARK).fill(10, 26, 92, 48, 26, 92, "minecraft:yellow_concrete");
        for (int x = 11; x <= 47; x += 2) h.set(x, 28, 92, VENT + "[facing=south]");
        for (int x : new int[]{10, 15, 20, 26, 32, 38, 44, 48}) {
            h.fill(x, 20, 92, x, 28, 92, DARK).set(x, 20, 93, "allclear:hull_plate_dark_stairs[facing=north,half=bottom]").set(x, 28, 93, "allclear:hull_plate_dark_stairs[facing=north,half=top]");
            h.set(x, 22, 93, WARM + "[facing=south,across=true]");
        }
        for (int x : new int[]{14, 19, 21, 25, 31, 33, 39, 43}) {
            h.fill(x, 20, 93, x, 27, 93, PIPE + "[axis=y]").set(x, 24, 93, "create:fluid_valve[facing=south,axis_along_first=false]|create:copper_casing");
        }
        h.set(25, 23, 93, "create:mechanical_pump[facing=up]|create:copper_casing").set(37, 23, 93, "createdeco:decal_electrical[face=wall,facing=south]");
        h.set(37, 21, 93, BOXM).set(27, 21, 93, BOXM).set(43, 20, 94, "minecraft:lightning_rod").set(20, 24, 93, "create:stressometer[facing=south]");
        h.set(15, 24, 93, "create:speedometer[facing=south]");
    }

    private static void walls(Builder b, Box r) {
        Kit south = Shells.wallOf(b, r, Direction.SOUTH);                       // u = 48 - x
        Shells.wall(south, 17, 9, Style.HOT, Bay.PIPES, Bay.LOCKERS, Bay.PANEL);
        Shells.wall(south.to(22, 0, 0), 17, 9, Style.HOT, Bay.SHELVES, Bay.TOOLS, Bay.CABLES);
        Shells.door(south.to(17, 0, 0), 5, 4, 9, Style.HOT, "minecraft:yellow_concrete", "FUEL WORKS");
        south.air(17, 0, -1, 21, 3, -1);
        Shells.wall(Shells.wallOf(b, r, Direction.WEST), 18, 9, Style.HOT, Bay.GREEN, Bay.PANEL, Bay.TANKS, Bay.BOARD);
        Shells.wall(Shells.wallOf(b, r, Direction.EAST), 18, 9, Style.HOT, Bay.PANEL, Bay.PIPES, Bay.FAN, Bay.GIRDERS);
    }

    // ---------------------------------------------------------------- the seven plinths

    private static void plinths(Builder b, Kit h) {
        String[] names = {"1 ENRICHMENT", "2 OXIDIZER", "3 DISSOLUTION", "4 INFUSER", "5 CENTRIFUGE", "6 SPARE", "7 SPARE"};
        String[] does = {"10 URANIUM IN/FOR ONE PELLET", "CAKE TO/OXIDE GAS", "5 FLUORITE IN/FOR ONE PELLET", "HF + OXIDE/TO UF6 GAS", "UF6 TO/REACTOR FUEL", "NOT NEEDED/YET", "NOT NEEDED/YET"};
        String[] say = {"1 IS HERE./URANIUM INGOTS/IN THE DRAWER", "PUT A CHEMICAL/OXIDIZER HERE,/SCREEN TO YOU", "PUT A DISSOLU-/TION CHAMBER/HERE, SCREEN/TO YOU", "PUT A CHEMICAL/INFUSER HERE,/SCREEN TO YOU", "PUT A CENTRI-/FUGE HERE,/SCREEN TO YOU", "SPARE", "SPARE"};
        for (int i = 0; i < 7; i++) {
            int x = PLINTH[i];
            // The splash screen: white, its top in the step's colour.
            h.fill(x, 20, 93, x + 2, 22, 93, WHITE).fill(x, 23, 93, x + 2, 23, 93, COLOUR[i]);
            // The hood: a rim round the pipe's dip, a lamp either side of it.
            h.fill(x, 24, 93, x + 2, 24, 96, DTOP).fill(x, 24, 96, x + 2, 24, 96, ORANGE);
            h.set(x, 24, 95, FROG).set(x + 2, 24, 95, FROG).set(x + 1, 25, 95, COLOUR[i]).set(x + 1, 24, 95, COLOUR[i]);
            Lights.sign(h.to(x + 1, 24, 97), names[i] + "/" + does[i]);
            if (i == 0) {
                // The one that is here: its own two lamps, and the machine on a dark foot.
                h.fill(x, 20, 94, x + 2, 20, 96, DARK).set(x, 20, 96, ORANGE).set(x + 2, 20, 96, ORANGE);
                h.set(x + 1, 21, 95, "mekanism:enrichment_chamber[facing=south]|minecraft:blast_furnace[facing=south]");
                h.set(x, 22, 93, FROG).set(x + 2, 22, 93, FROG);
            } else {
                // An empty socket: a ring in the step's colour, waiting for its machine.
                h.fill(x, 20, 94, x + 2, 20, 96, COLOUR[i]).set(x + 1, 20, 95, IRON);
            }
            Lights.sign(h.to(x + 1, 20, 97), say[i]);
        }
        Lights.sign(h.to(36, 20, 97), "FUEL GOES TO/THE REACTOR/UP THIS TUBE");
        // Tibor's word on the empty ones.
        Lights.note(h.to(PLINTH[5] + 1, 21, 94), "MACHINE GONE/WITH LIFEBOAT/SPACE KEPT/T.");
    }

    /** The one run over all seven, its colour changing at each step. Every third block is glass pipe, and glows on the lever. */
    private static void pipes(Kit h) {
        for (int x = 11; x <= 46; x++) {
            if (x % 3 == 0) h.set(x, 26, 95, PIPE + "[axis=x]").shows(x, 26, 95, STEPS, PIPE + "[axis=x]", FROG);
            else h.set(x, 26, 95, COLOUR[step(x)]);
        }
        h.set(10, 26, 95, "create:copper_casing").set(47, 26, 95, "create:copper_casing").fill(47, 27, 95, 47, 28, 95, PIPE + "[axis=y]");
        // Hangers.
        for (int x : new int[]{15, 21, 27, 33, 39, 44}) h.set(x, 27, 95, "minecraft:chain");
    }

    // ---------------------------------------------------------------- the sample cases

    private static void cases(Builder b, Kit h) {
        String[] item = {"mekanism:yellow_cake_uranium", "minecraft:glass_bottle", "mekanism:fluorite_gem", "mekanism:basic_chemical_tank", "mekanismgenerators:fission_fuel_assembly", "", ""};
        String[] name = {"Yellow cake", "Uranium oxide (a gas)", "Fluorite, for the acid", "Uranium hexafluoride", "Reactor fuel", "", ""};
        for (int i = 0; i < 7; i++) {
            int x = PLINTH[i] + 1;
            h.set(x, 19, 99, IRON).shows(x, 19, 99, STEPS, IRON, FROG);
            h.set(x, 20, 99, LEAD);
            if (!item[i].isEmpty()) named(h, x, 20, 99, item[i], name[i]);
        }
    }

    // ---------------------------------------------------------------- the one lever

    private static void lever(Builder b, Kit h) {
        h.set(26, 20, 106, DARK);
        h.set(25, 19, 106, IRON).shows(25, 19, 106, STEPS, IRON, FROG);
        h.set(26, 21, 106, "minecraft:lever[face=floor,facing=north]").works(26, 21, 106, STEPS, How.FLIP);
        Lights.sign(h.to(26, 20, 107), "SHOW ME/THE STEPS");
    }

    // ---------------------------------------------------------------- the tank row

    private static void tanks(Builder b, Kit h) {
        h.fill(45, 19, 101, 47, 19, 108, "minecraft:yellow_concrete").fill(46, 19, 102, 46, 19, 107, GRATE).fill(46, 18, 102, 46, 18, 107, DARK);
        for (int z = 101; z <= 107; z += 2) {
            h.fill(47, 20, z, 47, 22, z, GIRDER + "[axis=y]").set(47, 23, z, IRON);
            h.set(47, 20, z + 1, "mekanism:basic_chemical_tank[facing=west]|minecraft:cauldron");
            h.set(47, 21, z + 1, PIPE + "[axis=y]").set(47, 22, z + 1, PIPE + "[axis=y]").set(47, 23, z + 1, PIPE + "[axis=z]");
            h.set(46, 23, z, WARM + "[facing=down,across=false]").set(46, 23, z + 1, DTOP);
        }
        h.fill(47, 24, 101, 47, 24, 108, DTOP);
        Lights.sign(h.to(46, 22, 103).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_90), "");
        h.set(46, 22, 103, "minecraft:air");
        h.set(46, 23, 103, IRON);
        Lights.sign(h.to(45, 23, 103).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_90), "TANK ROW/FILL ONE/AT A TIME");
        // Pranab's poem, on a tag, written while a tank filled.
        h.set(46, 20, 108, IRON).set(46, 21, 108, "minecraft:potted_fern");
        Lights.note(h.to(45, 20, 108).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_90), "Yellow, then a/gas. Acid. Then/a little tea.");
        h.set(46, 20, 101, IRON);
        Lights.note(h.to(45, 20, 101).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_90), "Step six is/not mine./P.G.");
        h.set(46, 21, 101, "minecraft:lantern");
    }

    // ---------------------------------------------------------------- the acid corner

    private static void acid(Builder b, Kit h) {
        h.fill(11, 19, 104, 14, 19, 108, "minecraft:white_concrete");
        for (int z = 104; z <= 108; z++) h.set(15, 19, z, z % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete");
        h.set(12, 19, 106, GRATE).set(12, 18, 106, DARK);
        // The safety shower: a post, an arm, a head and a chain.
        h.fill(11, 20, 106, 11, 23, 106, GIRDER + "[axis=y]").set(11, 24, 106, "create:copper_casing").set(12, 24, 106, "create:copper_casing").set(12, 23, 106, "minecraft:hopper[facing=down]");
        h.set(12, 22, 106, "minecraft:chain");
        h.fill(11, 25, 106, 11, 27, 106, PIPE + "[axis=y]");
        // Eyewash, and beside it the basin with Lupe's duck in it: people test the shower more often now.
        h.set(11, 20, 107, "minecraft:water_cauldron[level=2]").set(11, 21, 107, "supplementaries:faucet[facing=east]|minecraft:tripwire_hook[facing=east]");
        h.set(11, 20, 105, "minecraft:water_cauldron[level=3]");
        named(h, 11, 21, 105, "minecraft:yellow_dye", "Rubber duck");
        h.set(11, 22, 107, "allclear:light_strip_warm_white[facing=east,across=true]");
        h.set(11, 20, 104, BARREL + "[facing=up]").set(11, 21, 104, "supplementaries:jar[facing=east]").put(11, 21, 104, "minecraft:paper*3");
        h.set(13, 20, 108, "minecraft:white_carpet").set(14, 20, 108, "minecraft:cauldron").set(12, 20, 108, "supplementaries:sack");
        Lights.sign(h.to(11, 22, 105).turned(net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90), "ACID CORNER/PULL CHAIN/EYES FIRST");
        h.set(10, 22, 107, PALE);
        // A glove on its own: a right hand.
        named(h, 13, 20, 104, "aether:leather_gloves|minecraft:leather", "Right-hand glove");
    }

    // ---------------------------------------------------------------- the uranium store

    private static void store(Builder b, Kit h) {
        h.fill(11, 19, 100, 13, 19, 103, "minecraft:gray_concrete").fill(13, 19, 100, 13, 19, 103, "minecraft:yellow_concrete");
        h.fill(11, 20, 99, 11, 22, 103, "minecraft:light_gray_concrete");
        for (int z = 100; z <= 102; z++) {
            h.set(11, 20, z, "allclear:lab_case[facing=east]").set(11, 21, z, z == 101 ? "allclear:lab_case[facing=east]" : BOXM);
            h.fill(12, 20, z, 12, 22, z, BARS);
        }
        // Somebody left the middle one open.
        h.air(12, 21, 101, 12, 21, 101).put(11, 21, 101, "mekanism:ingot_uranium*20", "mekanism:fluorite_gem*10");
        for (int z = 100; z <= 102; z++) h.put(11, 20, z, "mekanism:fluorite_gem*3", "mekanism:raw_uranium*6");
        h.fill(11, 23, 99, 12, 23, 103, DTOP).fill(12, 20, 99, 12, 22, 99, IRON).fill(12, 20, 103, 12, 22, 103, IRON);
        h.set(12, 23, 101, FROG);
        Lights.sign(h.to(13, 22, 103).turned(net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90), "URANIUM STORE/COUNT IT IN/COUNT IT OUT");
    }

    // ---------------------------------------------------------------- the shift desk and the south side

    private static void desk(Builder b, Box r, Kit h) {
        Kit south = Shells.wallOf(b, r, Direction.SOUTH);                       // u = 48 - x
        Props.draw("desk", south.to(12, 0, 1), 0);
        h.set(35, 20, 106, "bits_n_bobs:orange_chair[facing=north]|create:orange_seat");
        h.fill(33, 19, 105, 37, 19, 108, "minecraft:gray_concrete");
        h.set(37, 20, 108, IRON).set(37, 21, 108, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        h.set(33, 20, 108, BARREL + "[facing=up]").set(33, 21, 108, "create:clipboard[face=floor,facing=north]");
        // The list of steps, with the eighth struck out; and the pencil that was sharp when Jun borrowed it.
        h.set(38, 20, 107, IRON).set(38, 21, 107, IRON);
        Lights.note(h.to(38, 21, 106).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), "AFTER STEP 5/COOL AND SEAL/\u00a7mTASTE IT");
        h.set(37, 20, 105, BARREL + "[facing=up]");
        named(h, 37, 21, 105, "minecraft:stick", "Chewed pencil");
        Props.draw("tool-wall", south.to(6, 0, 1), 1);
        Props.draw("pipe-rack", south.to(1, 0, 1), 0);
        Props.draw("spares-rack", south.to(31, 0, 1), 0);
        Props.draw("hard-hats", south.to(23, 0, 1), 0);
        Props.draw("first-aid", south.to(35, 0, 1), 0);
        // Where a bay behind is set back, the things hung on the wall still need it.
        for (int[] p : new int[][]{{13, 22}, {42, 22}}) h.set(p[0], p[1], 109, PALE);
    }

    /** Tibor's wrench, its handle wrapped in tape newer than the wrench. */
    private static void bench(Builder b, Kit h) {
        h.set(20, 20, 106, IRON).set(21, 20, 106, TOP).set(22, 20, 106, IRON);
        h.set(20, 21, 106, "minecraft:lantern").set(22, 21, 106, "minecraft:white_carpet");
        named(h, 21, 21, 106, "create:wrench", "T.L.");
        Lights.note(h.to(22, 20, 105).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), "T.L.");
        h.set(20, 20, 105, "create:orange_seat");
    }

    /** Low things on the open floor either side of the way in. */
    private static void middle(Builder b, Kit h) {
        Props.draw("cable-drum", Kit.at(b, 16, 20, 104, Direction.SOUTH), 0);
        Props.draw("pump", Kit.at(b, 39, 20, 104, Direction.SOUTH), 0);
        h.set(43, 20, 106, "create:cardboard_block").set(42, 20, 106, "supplementaries:sack").set(42, 20, 107, "create:cardboard_block");
        h.set(18, 20, 107, BARREL + "[facing=up]").put(18, 20, 107, "minecraft:paper*4").set(18, 21, 107, "minecraft:flower_pot").set(19, 20, 107, "minecraft:cauldron");
    }

    /** A thing lying on something, with its name on it. */
    private static void named(Kit p, int x, int y, int z, String item, String name) {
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
        p.b.level().addFreshEntity(f);
    }
}

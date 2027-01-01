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
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;

/**
 * H8, Battery Room. From the door, looking south: the cable riser, as thick as a tree, going up through the roof. The knife
 * switch on its post to the left, the marked square for the matrix, switchgear east, the old bank west before the Turbine
 * Hall's glass, the electrician's corner north-east.
 */
public final class BatteryRoom {
    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange",
            IRON = "create:industrial_iron_block", GIRDER = "create:metal_girder", QUARTZ = "minecraft:smooth_quartz", COPPER = "minecraft:waxed_cut_copper",
            BLOCK = "minecraft:waxed_copper_block", BLACK = "minecraft:black_concrete", FROG = "minecraft:ochre_froglight",
            GLASS = "connectedglass:borderless_glass|minecraft:glass", CASE = "create:framed_glass|minecraft:glass", BARS = "createdeco:copper_bars|minecraft:iron_bars",
            GRATE = "minecraft:iron_trapdoor[half=top]", BOXM = "factory_blocks:metalbox", CABLES = "factory_blocks:cables",
            CORE = "allclear:light_strip_orange[facing=north,across=false]";
    private static final String RISER = "H8:riser";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(106, 24, 136)
            .clear(109, 20, 126, 115, 26, 132, "kept clear for the induction matrix")
            .clear(104, 20, 121, 108, 23, 133, "the walk from the door to the riser")
            .target("matrix square", 112, 20, 129).target("knife switch", 110, 20, 134).target("switchgear", 116, 20, 130)
            .target("old bank", 99, 20, 130).target("electrician's corner", 113, 20, 124).target("foot of the riser", 106, 20, 134)
            .view("bank", 102, 20, 135, 97, 21, 127).view("corner", 109, 20, 126, 114, 21, 121).view("gear", 110, 20, 124, 118, 22, 132);

    private BatteryRoom() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);                 // the lab's own coordinates
        walls(b, r);
        west(h);
        floor(h);
        ceiling(h);
        gear(h);
        trays(h);
        riser(h);
        lever(h);
        matrix(h);
        bank(h);
        corner(h);
        odds(b, h);
    }

    // ---------------------------------------------------------------- shell

    private static void walls(Builder b, Box r) {
        Kit north = Shells.wallOf(b, r, Direction.NORTH);                       // u = x - 96
        Shells.wall(north, 7, 11, Style.HOT, Bay.LOCKERS);
        Shells.wall(north.to(14, 0, 0), 9, 11, Style.HOT, Bay.TOOLS, Bay.SHELVES);
        Shells.door(north.to(8, 0, 0), 5, 4, 11, Style.HOT, "minecraft:yellow_concrete", "BATTERY ROOM");
        north.air(8, 0, -1, 12, 3, -1);
        Kit south = Shells.wallOf(b, r, Direction.SOUTH);                       // u = 118 - x
        Shells.wall(south, 9, 11, Style.HOT, Bay.GIRDERS, Bay.CABLES);
        Shells.wall(south.to(16, 0, 0), 7, 11, Style.HOT, Bay.FAN);
    }

    /** The west skin: pale, and the Turbine Hall's window cut in it. */
    private static void west(Kit h) {
        h.fill(95, 20, 121, 95, 30, 139, "minecraft:quartz_bricks").fill(95, 20, 121, 95, 20, 139, DARK).fill(95, 29, 121, 95, 29, 139, "minecraft:yellow_concrete");
        h.fill(94, 22, 124, 95, 27, 134, GLASS).fill(95, 22, 127, 95, 27, 127, IRON).fill(95, 22, 131, 95, 27, 131, IRON).fill(95, 25, 124, 95, 25, 134, IRON);
        for (int z : new int[]{123, 135}) {
            h.fill(96, 20, z, 96, 30, z, DARK);
            h.set(96, 25, z, "allclear:light_strip_warm_white[facing=east,across=true]");
        }
        h.fill(96, 28, 124, 96, 28, 134, "minecraft:quartz_slab[type=top]");
        h.fill(96, 21, 124, 96, 21, 134, "minecraft:quartz_slab[type=top]");
        for (int z : new int[]{121, 137, 139}) h.fill(96, 20, z, 96, 27, z, "oritech:framed_energy_pipe|create:copper_casing");
        for (int z : new int[]{122, 138}) h.set(96, 23, z, "createdeco:decal_electrical[face=wall,facing=east]").set(96, 21, z, BOXM);
    }

    private static void floor(Kit h) {
        for (int x = 96; x <= 118; x++) for (int z = 121; z <= 139; z++) {
            boolean edge = x == 96 || x == 118 || z == 121 || z == 139;
            h.set(x, 19, z, edge ? "minecraft:gray_concrete" : x >= 104 && x <= 108 && z <= 134 ? "minecraft:white_concrete" : "minecraft:smooth_stone");
        }
        // Yellow leads from the door to the knife switch.
        h.fill(108, 19, 123, 108, 19, 134, "minecraft:yellow_concrete").fill(109, 19, 133, 111, 19, 134, "minecraft:yellow_concrete");
        // The riser's roots, copper under grating, out to the bank and the switchgear.
        int[][] roots = {{104, 127, 104, 133}, {106, 130, 106, 133}, {99, 127, 103, 127}, {100, 131, 103, 131}, {107, 133, 107, 134}, {110, 133, 116, 133}, {102, 134, 103, 134}};
        for (int[] q : roots) h.fill(q[0], 18, q[1], q[2], 18, q[3], COPPER).fill(q[0], 19, q[1], q[2], 19, q[3], GRATE);
    }

    private static void ceiling(Kit h) {
        h.fill(96, 31, 121, 118, 31, 139, QUARTZ);
        for (int x : new int[]{99, 103, 109, 113, 117}) h.fill(x, 30, 121, x, 30, 139, "minecraft:quartz_pillar[axis=z]");
        for (int x : new int[]{97, 101, 106, 111, 115}) for (int z : new int[]{123, 128, 133}) h.set(x, 31, z, FROG);
        for (int x : new int[]{97, 101, 111, 115}) for (int z : new int[]{125, 131, 137}) h.set(x, 30, z, "minecraft:smooth_quartz_slab[type=top]");
    }

    /** Two layers of cable trays: high ones from the riser north, low ones across to the side walls. */
    private static void trays(Kit h) {
        h.fill(101, 29, 121, 101, 29, 138, "minecraft:waxed_cut_copper_slab[type=bottom]").fill(111, 29, 121, 111, 29, 138, DARK + "_slab[type=bottom]");
        h.fill(102, 29, 137, 103, 29, 137, "minecraft:waxed_cut_copper_slab[type=bottom]").fill(109, 29, 137, 110, 29, 137, DARK + "_slab[type=bottom]");
        h.fill(96, 27, 137, 102, 27, 137, DARK + "_slab[type=top]").fill(110, 27, 137, 117, 27, 137, "minecraft:waxed_cut_copper_slab[type=top]");
        h.fill(110, 27, 125, 117, 27, 125, DARK + "_slab[type=top]");
        for (int z : new int[]{124, 130, 136}) {
            h.set(101, 30, z, "minecraft:chain").set(111, 30, z, "minecraft:chain");
        }
        h.fill(114, 28, 125, 114, 30, 125, "minecraft:chain").fill(99, 28, 137, 99, 30, 137, "minecraft:chain").fill(114, 28, 137, 114, 30, 137, "minecraft:chain");
    }

    // ---------------------------------------------------------------- the riser

    private static void riser(Kit h) {
        // The wide copper foot.
        h.fill(102, 20, 135, 110, 20, 139, COPPER).fill(103, 21, 136, 109, 21, 139, BLOCK);
        for (int x : new int[]{102, 110}) h.set(x, 20, 135, "minecraft:waxed_cut_copper_stairs[facing=south]");
        for (int x : new int[]{103, 105, 107, 109}) h.set(x, 20, 135, BLOCK).shows(x, 20, 135, RISER, BLOCK, FROG);
        // The bundle, through the roof.
        h.fill(104, 22, 138, 108, 31, 139, BLACK);
        h.fill(104, 22, 137, 104, 31, 137, "minecraft:orange_concrete").fill(105, 22, 136, 105, 31, 136, CABLES).fill(105, 22, 137, 105, 31, 137, BLACK).fill(106, 22, 137, 106, 31, 137, "minecraft:shroomlight");
        h.fill(107, 22, 137, 107, 31, 137, BLACK).fill(108, 22, 136, 108, 31, 137, ORANGE).fill(107, 22, 136, 107, 31, 136, CABLES);
        for (int y = 22; y <= 29; y++) {
            h.set(106, y, 136, CORE).shows(106, y, 136, RISER, CORE, FROG);
            h.set(104, y, 137, "minecraft:orange_concrete").shows(104, y, 137, RISER, "minecraft:orange_concrete", FROG);
            h.set(108, y, 136, ORANGE).shows(108, y, 136, RISER, ORANGE, FROG);
        }
        h.fill(103, 30, 136, 109, 30, 139, COPPER).fill(104, 30, 136, 108, 30, 137, BLOCK).set(106, 30, 136, FROG);
        // Steel rings, each one unbroken.
        for (int y : new int[]{22, 25, 28}) {
            h.fill(103, y, 135, 109, y, 135, IRON).fill(103, y, 136, 103, y, 139, IRON).fill(109, y, 136, 109, y, 139, IRON);
        }
        // Lamps down both sides, so it is the brightest thing in the room before anyone touches it.
        for (int y : new int[]{23, 24, 26, 27}) h.set(103, y, 136, "allclear:light_strip_warm_white[facing=north,across=false]").set(109, y, 136, "allclear:light_strip_warm_white[facing=north,across=false]");
        for (int x : new int[]{102, 110}) {
            Lights.sign(h.to(x, 23, 138).turned(Rotation.CLOCKWISE_180), x == 110 ? "CABLE RISER/UP TO/THE WORKS" : "CABLE RISER/MIND THE/ROOTS");
            h.set(x, 24, 138, "allclear:light_strip_warm_white[facing=north,across=true]").set(x, 27, 138, "allclear:light_strip_warm_white[facing=north,across=true]");
        }
    }

    // ---------------------------------------------------------------- the one lever

    private static void lever(Kit h) {
        h.set(111, 20, 134, IRON);
        h.set(111, 21, 134, "minecraft:lever[face=floor,facing=north]").works(111, 21, 134, RISER, How.FLIP);
        // The riser's roots, creeping over the floor.
        for (int[] p : new int[][]{{100, 135}, {101, 135}, {101, 134}, {111, 136}, {112, 136}, {113, 136}}) h.set(p[0], 20, p[1], "minecraft:waxed_cut_copper_slab[type=bottom]");
        Lights.sign(h.to(111, 20, 133).turned(Rotation.CLOCKWISE_180), "KNIFE SWITCH/LIGHTS THE/RISER");
        // The blades, on the pillar behind.
        h.fill(112, 20, 135, 112, 22, 135, DARK).set(112, 23, 135, BLOCK).set(112, 24, 135, "minecraft:lightning_rod[facing=up]");
        h.set(112, 22, 134, "createdeco:decal_warning[face=wall,facing=north]");
        h.set(111, 19, 133, IRON).shows(111, 19, 133, RISER, IRON, FROG);
    }

    // ---------------------------------------------------------------- the square

    private static void matrix(Kit h) {
        for (int x = 109; x <= 115; x++) for (int z = 126; z <= 132; z++) {
            boolean edge = x == 109 || x == 115 || z == 126 || z == 132;
            h.set(x, 19, z, edge ? "minecraft:orange_concrete" : "minecraft:gray_concrete");
        }
        h.set(116, 20, 129, IRON);
        for (int x : new int[]{109, 115}) for (int z : new int[]{126, 132}) h.set(x, 19, z, FROG);
        // Seen from the door: what belongs on this square.
        h.set(109, 20, 125, DARK);
        Lights.sign(h.to(109, 20, 124).turned(Rotation.CLOCKWISE_180), "INDUCTION/MATRIX HERE./POWER COMES UP/BY THE SWITCH");
        Lights.sign(h.to(115, 20, 129).turned(Rotation.CLOCKWISE_90), "PUT THE/INDUCTION/MATRIX HERE");
    }

    // ---------------------------------------------------------------- switchgear, east

    private static void gear(Kit h) {
        h.fill(118, 20, 121, 118, 30, 139, "minecraft:quartz_bricks").fill(118, 26, 121, 118, 26, 139, "minecraft:yellow_concrete");
        for (int z : new int[]{122, 126, 130, 134, 137}) {
            h.fill(117, 20, z, 117, 25, z, IRON).fill(117, 26, z, 117, 30, z, DARK);
            h.set(116, 24, z, "allclear:light_strip_warm_white[facing=west,across=true]").set(117, 24, z, DARK);
        }
        for (int z = 123; z <= 136; z++) {
            if (z % 4 == 2) continue;
            h.set(117, 25, z, "minecraft:quartz_stairs[facing=east,half=top]").set(117, 28, z, "oritech:framed_energy_pipe|create:copper_casing");
        }
        // Copper bars behind glass: two cases, not alike.
        for (int z = 123; z <= 125; z++) {
            h.set(117, 20, z, BOXM).set(117, 21, z, DARK);
            h.fill(117, 22, z, 117, 23, z, CASE).fill(118, 22, z, 118, 23, z, BARS).set(117, 24, z, ORANGE);
        }
        for (int z = 131; z <= 133; z++) {
            h.set(117, 20, z, DARK).set(117, 24, z, "minecraft:quartz_slab[type=top]");
            h.fill(117, 21, z, 117, 23, z, CASE).fill(118, 21, z, 118, 23, z, z == 132 ? BLOCK : BARS);
        }
        // The gauges.
        for (int z = 127; z <= 129; z++) {
            h.set(117, 20, z, BOXM).set(117, 21, z, "create:copper_casing");
            h.set(117, 22, z, z == 128 ? "create:stressometer[facing=west]" : "create:speedometer[facing=west]");
            h.set(117, 23, z, z == 128 ? FROG : DARK).set(117, 24, z, CABLES);
        }
        for (int z = 135; z <= 136; z++) {
            h.fill(117, 20, z, 117, 22, z, BOXM).set(117, 23, z, z == 135 ? "createdeco:yellow_industrial_iron_lamp[facing=west,lit=true,inverted=true]|" + FROG : CABLES).set(117, 24, z, ORANGE);
        }
        h.set(116, 22, 136, "createdeco:decal_electrical[face=wall,facing=west]");
        for (int z = 123; z <= 136; z++) h.set(116, 20, z, z == 129 || z == 133 ? "minecraft:air" : "minecraft:gray_carpet");
    }

    // ---------------------------------------------------------------- the old bank, west

    private static void bank(Kit h) {
        h.fill(97, 20, 126, 97, 20, 133, GIRDER + "[axis=z]");
        for (int z = 126; z <= 133; z++) h.set(97, 21, z, "mekanism:basic_energy_cube[facing=east]|" + IRON);
        for (int z : new int[]{125, 134}) h.fill(97, 20, z, 97, 21, z, IRON);
        h.set(97, 22, 125, "minecraft:lantern");
        h.set(97, 22, 134, "create:stressometer[facing=east]");
        Lights.sign(h.to(98, 21, 134).turned(Rotation.COUNTERCLOCKWISE_90), "STILL GOING/DAY 52/NOBODY WINS/JUN");
        Lights.sign(h.to(97, 21, 124).turned(Rotation.CLOCKWISE_180), "OLD BANK/8 CUBES/NEARLY FLAT");
        // The bet.
        h.fill(97, 20, 136, 97, 22, 136, DARK);
        Lights.note(h.to(98, 22, 136).turned(Rotation.COUNTERCLOCKWISE_90), "days until/flat:/gudrun 14./tibor 9.");
        Lights.note(h.to(98, 21, 136).turned(Rotation.COUNTERCLOCKWISE_90), "ioan 20./lupe 21./sefa 12./pranab 30.");
        Lights.note(h.to(98, 20, 136).turned(Rotation.COUNTERCLOCKWISE_90), "me 40.");
        h.set(97, 23, 136, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        for (int z = 126; z <= 133; z += 2) h.set(98, 20, z == 128 ? 127 : z, "minecraft:gray_carpet");
    }

    // ---------------------------------------------------------------- the electrician's corner

    private static void corner(Kit h) {
        // The scorch, and its date.
        h.fill(114, 21, 121, 116, 23, 121, "allclear:hull_plate_scorched").set(115, 24, 121, "allclear:hull_plate_scorched");
        h.fill(114, 19, 122, 116, 19, 123, "allclear:hull_plate_scorched");
        Lights.note(h.to(116, 22, 122), "11 FEB/LEARNED A LOT");
        // The bench, and the kettle on the big cable.
        h.set(112, 20, 122, IRON).set(113, 20, 122, DARK + "_slab[type=top]").set(114, 20, 122, IRON);
        h.set(112, 21, 122, "minecraft:lantern").set(112, 22, 122, "minecraft:air");
        h.set(114, 21, 122, "farmersdelight:cooking_pot[facing=south]|minecraft:cauldron");
        h.set(115, 20, 122, "create:copper_casing").set(115, 21, 122, "minecraft:lightning_rod[facing=up]");
        named(h, 113, 21, 122, "minecraft:paper", "Crossword");
        Lights.note(h.to(112, 20, 123), "CROSSWORD/Expected,/seven letters./_ _ _ _ _ _ _");
        h.set(113, 20, 123, "bits_n_bobs:orange_chair[facing=north]|create:orange_seat");
        for (int x = 111; x <= 113; x++) for (int z = 124; z <= 124; z++) h.set(x, 20, z, x == 112 ? "minecraft:black_carpet" : "minecraft:yellow_carpet");
        h.set(117, 20, 121, "chipped:metal_barrel[facing=up]").put(117, 20, 121, "minecraft:copper_ingot*7", "minecraft:redstone*12").set(117, 21, 121, "supplementaries:jar");
        h.set(111, 20, 122, "supplementaries:sack");
        // Jun's right boot.
        h.set(110, 20, 122, "minecraft:gray_carpet");
        named(h, 110, 20, 122, "minecraft:leather_boots", "Rubber boot, right");
    }

    // ---------------------------------------------------------------- the rest of the floor

    private static void odds(Builder b, Kit h) {
        Props.draw("cable-drum", Kit.at(b, 99, 20, 137, Direction.NORTH).to(-1, 0, 0), 0);
        h.set(97, 20, 123, "chipped:metal_barrel[facing=up]").set(98, 20, 123, "create:cardboard_block").set(97, 21, 123, "supplementaries:jar");
        h.set(101, 20, 125, "create:orange_seat").set(102, 20, 126, "minecraft:cauldron");
        // A box that asked not to be labelled.
        h.set(99, 20, 122, BOXM);
        Lights.note(h.to(99, 20, 123), "do not label");
        h.set(100, 20, 122, "create:cardboard_block").set(99, 21, 122, "minecraft:flower_pot");
        h.set(101, 20, 130, IRON).set(101, 21, 130, "minecraft:potted_fern");
        h.set(101, 20, 133, "create:orange_seat");
        h.set(116, 20, 138, IRON).set(115, 20, 138, "allclear:supply_case[facing=north]").set(114, 20, 138, "allclear:supply_case[facing=north]");
        h.set(116, 21, 138, BOXM);
        h.set(113, 20, 138, "minecraft:lightning_rod[facing=up]").set(112, 20, 138, "create:copper_casing").set(112, 22, 138, "minecraft:air");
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

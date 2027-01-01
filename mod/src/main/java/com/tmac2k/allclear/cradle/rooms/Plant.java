package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleSpec.Whole;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * X3: the power plant, whole and joined up, over five rooms. Water goes into the reactor (H3) and comes out as steam; the steam
 * turns the turbine (H4), which gives the water back and power out, to the old bank in H8 and to H6. Spent fuel goes from the
 * reactor through H6 and up the Sun Riser to four activators on the deck (T10); the polonium they make comes back down to the
 * reaction chamber in H6, which presses it into pellets. The line that makes the fuel (H5) is joined up too, but four of its machines are the player's to bring.
 *
 * <p>Drawn after the rooms, each part in one go. Two runs of the same kind of pipe must never lie side by side: they would join.
 * {@link com.tmac2k.allclear.cradle.CradlePlant} fills it, runs it and keeps it safe.
 */
public final class Plant {
    private Plant() {}

    public static final String CASING = "mekanismgenerators:fission_reactor_casing", PORT = "mekanismgenerators:fission_reactor_port", GLASS = "mekanismgenerators:reactor_glass",
            TUBE = "mekanism:ultimate_pressurized_tube", PIPE = "mekanism:ultimate_mechanical_pipe", CABLE = "mekanism:ultimate_universal_cable";
    private static final String DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange", IRON = "create:industrial_iron_block", AIR = "minecraft:air",
            GIRDER = "create:metal_girder[axis=y]", T = "mekanismgenerators:turbine_", TGLASS = "mekanism:structural_glass";
    /** One of each thing the code has to find again. */
    public static final BlockPos REACTOR = new BlockPos(37, 15, 153), TURBINE = new BlockPos(76, 20, 133), TURBINE_POWER = new BlockPos(82, 21, 136), CHAMBER = new BlockPos(74, 21, 102),
            BARREL = new BlockPos(74, 20, 103), CENTRIFUGE = new BlockPos(35, 21, 95);
    public static final List<BlockPos> ACTIVATORS = List.of(new BlockPos(73, 102, 81), new BlockPos(75, 102, 77), new BlockPos(83, 102, 77), new BlockPos(85, 102, 81));

    public static List<Whole> wholes() {
        return List.of(
                new Whole("X3:reactor", new Box(36, 14, 152, 46, 24, 162), Plant::reactor),
                new Whole("X3:turbine", new Box(75, 20, 132, 83, 36, 140), Plant::turbine),
                new Whole("X3:loop", new Box(45, 11, 136, 76, 31, 161), Plant::loop),
                new Whole("X3:fuel", new Box(35, 11, 95, 38, 28, 153), Plant::fuel),
                new Whole("X3:works", new Box(12, 17, 93, 74, 24, 102), Plant::works),
                new Whole("X3:waste", new Box(44, 11, 93, 76, 28, 153), Plant::waste),
                new Whole("X3:power", new Box(74, 17, 101, 112, 21, 138), Plant::power),
                new Whole("X3:pellets", new Box(73, 20, 100, 76, 24, 104), Plant::pellets));
    }

    // ---------------------------------------------------------------- the two machines

    private static void reactor(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        for (int x = 0; x < 9; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 9; z++) {
            int edges = (x % 8 == 0 ? 1 : 0) + (y % 8 == 0 ? 1 : 0) + (z % 8 == 0 ? 1 : 0);
            h.set(37 + x, 15 + y, 153 + z, edges == 0 ? AIR : edges > 1 || y == 0 ? CASING : GLASS);
        }
        for (int x = 39; x <= 43; x += 2) for (int z = 155; z <= 159; z += 2) {
            h.set(x, 15, z, GLASS);                                                                      // over the lamps in the island
            h.fill(x, 16, z, x, 21, z, "mekanismgenerators:fission_fuel_assembly").set(x, 22, z, "mekanismgenerators:control_rod_assembly");
        }
        // North: fuel in, waste out. East: steam out, water in.
        h.set(38, 21, 153, PORT + "[mode=input]").set(44, 21, 153, PORT + "[mode=output_waste]");
        h.set(45, 21, 154, PORT + "[mode=output_coolant]").set(45, 21, 160, PORT + "[mode=input]");
        // One to open and look at, by the lever.
        h.set(37, 17, 155, PORT + "[mode=input]");
    }

    private static void turbine(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        for (int x = 0; x < 7; x++) for (int y = 0; y < 15; y++) for (int z = 0; z < 7; z++) {
            boolean sx = x % 6 == 0, sy = y % 14 == 0, sz = z % 6 == 0;
            int edges = (sx ? 1 : 0) + (sy ? 1 : 0) + (sz ? 1 : 0);
            String s;
            if (edges > 1 || y == 0) s = T + "casing";
            else if (edges == 1) s = y >= 10 && y <= 12 ? T + "vent" : y == 9 || y == 13 ? T + "casing" : TGLASS;      // the vents belong at the dispersers' height or over it
            else if (x == 3 && z == 3 && y <= 8) s = T + "rotor";
            else if (y == 9) s = x == 3 && z == 3 ? "mekanismgenerators:rotational_complex" : "mekanism:pressure_disperser";
            else if (y == 10) s = Math.abs(x - 3) + Math.abs(z - 3) <= 1 ? "mekanismgenerators:electromagnetic_coil" : "mekanismgenerators:saturating_condenser";
            else s = AIR;
            h.set(76 + x, 20 + y, 133 + z, s);
        }
        for (int y = 21; y <= 28; y++) h.data(79, y, 136, t -> t.putInt("blades", 2));
        h.set(76, 21, 136, T + "valve").set(82, 21, 136, T + "valve");
        // The crane lets go of it just over the lid.
        h.set(79, 35, 136, "minecraft:iron_trapdoor[half=top]");
    }

    // ---------------------------------------------------------------- the loop: steam over, water back

    private static void loop(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        // Two frames stand in the pool and carry both.
        for (int x : new int[]{50, 55}) {
            for (int z : new int[]{154, 160}) h.fill(x, 11, z, x, 19, z, GIRDER).set(x, 11, z, IRON).set(x, 20, z, ORANGE);
            h.fill(x, 20, 155, x, 20, 159, DARK);
            h.set(x, 20, 157, "minecraft:ochre_froglight");
        }
        h.fill(46, 21, 154, 64, 21, 154, TUBE).fill(64, 21, 147, 64, 21, 153, TUBE).fill(65, 21, 147, 68, 21, 147, TUBE).fill(68, 21, 136, 68, 21, 146, TUBE).fill(69, 21, 136, 75, 21, 136, TUBE);
        h.fill(75, 21, 138, 75, 30, 138, PIPE).fill(70, 21, 138, 74, 21, 138, PIPE).fill(70, 21, 139, 70, 21, 149, PIPE).fill(65, 21, 149, 69, 21, 149, PIPE);
        h.set(65, 22, 149, PIPE).fill(64, 22, 149, 64, 22, 160, PIPE).fill(46, 21, 160, 64, 21, 160, PIPE);
        Lights.sign(Kit.at(b, 55, 20, 153, Direction.NORTH), "STEAM OUT");
        Lights.sign(Kit.at(b, 55, 20, 161, Direction.SOUTH), "WATER BACK");
    }

    // ---------------------------------------------------------------- fuel in, waste out

    private static void frame(Kit h, int x, int z) { h.fill(x, 11, z, x, 19, z, GIRDER).set(x, 11, z, IRON).set(x, 20, z, ORANGE); }

    /** From the centrifuge's place in H5, over the hall, under the Control Room and across the pool. */
    private static void fuel(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        for (int z : new int[]{150, 144}) frame(h, 38, z);
        h.fill(38, 21, 130, 38, 21, 152, TUBE).fill(35, 21, 130, 37, 21, 130, TUBE).fill(35, 21, 120, 35, 21, 129, TUBE);
        h.fill(35, 22, 120, 35, 24, 120, TUBE).fill(35, 24, 109, 35, 24, 119, TUBE).fill(35, 25, 109, 35, 27, 109, TUBE).fill(35, 27, 108, 37, 27, 108, TUBE);
        h.fill(37, 27, 95, 37, 27, 107, TUBE).fill(37, 21, 95, 37, 26, 95, TUBE).fill(36, 21, 95, 36, 21, 96, TUBE).set(35, 21, 96, TUBE);          // a centrifuge gives its fuel out at the front
    }

    /**
     * H5's five steps joined up: a player sets down the four machines that went with the Lifeboat, and uranium and fluorite become fuel.
     * Every machine gives out to its right, as it comes from the bench, and the infuser takes one gas from each side. Three gases, three runs that never touch.
     */
    private static void works(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        String tube = "mekanism:basic_pressurized_tube", cable = "mekanism:basic_universal_cable";
        // Power from the chamber's riser in H6, under both floors, and a stub up under each machine.
        h.set(73, 18, 102, cable).fill(40, 17, 102, 73, 17, 102, cable).fill(40, 17, 95, 40, 17, 101, cable).fill(12, 17, 95, 39, 17, 95, cable);
        for (int x : new int[]{12, 17, 23, 29, 35}) h.fill(x, 18, 95, x, 20, 95, cable);
        // 1: the one that stayed, its drawer of uranium over it. It pushes its yellow cake on.
        h.set(12, 21, 95, "mekanism:enrichment_chamber[facing=south]").data(12, 21, 95, t -> {
            var c = new net.minecraft.nbt.CompoundTag();
            c.putIntArray("config0", new int[]{1, 1, 1, 1, 1, 1});
            c.putIntArray("config3", new int[]{1, 1, 4, 8, 1, 1});
            c.putBoolean("eject0", false);
            c.putBoolean("eject3", true);
            t.put("component_config", c);
        });
        feed(b, 12, "mekanism:ingot_uranium*10");
        h.fill(13, 21, 95, 16, 21, 95, "mekanism:basic_logistical_transporter").set(14, 20, 95, GIRDER);
        // 2 to 4: uranium oxide, under the floor behind the line, up on the infuser's right.
        h.fill(18, 18, 95, 18, 21, 95, tube).fill(18, 18, 94, 30, 18, 94, tube).fill(30, 18, 95, 30, 21, 95, tube);
        // 3: acid in from the left, fluorite from above, and what it makes straight on to 4.
        h.set(20, 20, 95, IRON).set(20, 21, 95, "mekanism:basic_chemical_tank[facing=east]").data(20, 21, 95, t -> {
            var held = new net.minecraft.nbt.CompoundTag();
            held.putString("id", "mekanism:sulfuric_acid");
            held.putLong("amount", 32_000);
            var tank = new net.minecraft.nbt.CompoundTag();
            tank.put("stored", held);
            tank.putByte("tank", (byte) 0);
            var all = new net.minecraft.nbt.ListTag();
            all.add(tank);
            t.put("chemical_tanks", all);
        });
        Lights.sign(h.to(20, 20, 96), "ACID. IF IT IS/EMPTY: SULPHUR/DUST IN LEFT/SLOT OF 3");
        h.fill(21, 21, 95, 22, 21, 95, tube);
        feed(b, 23, "mekanism:fluorite_gem*5");
        h.fill(24, 21, 95, 28, 21, 95, tube).set(26, 20, 95, GIRDER);
        // 4 to 5: out at the front, and over the oxide's pipe end.
        h.fill(29, 21, 96, 29, 22, 96, tube).fill(30, 22, 96, 33, 22, 96, tube).fill(33, 21, 95, 33, 22, 95, tube).set(34, 21, 95, tube);
    }

    /** A drawer over a machine, and the hopper between. */
    private static void feed(Builder b, int x, String what) {
        Works.drawer(Kit.at(b, x, 23, 95, Direction.SOUTH), 1, true, what);
        Kit.at(b, 0, 0, 0, Direction.SOUTH).set(x, 22, 95, "minecraft:hopper[facing=down]");
    }

    /** Over the pool, under the Control Room, over the hall and round H6 under its ceiling, to the foot of the riser. */
    private static void waste(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        for (int z : new int[]{150, 144}) frame(h, 44, z);
        h.fill(44, 21, 130, 44, 21, 152, TUBE).fill(45, 21, 130, 59, 21, 130, TUBE).fill(59, 21, 120, 59, 21, 129, TUBE);
        h.fill(59, 22, 120, 59, 24, 120, TUBE).fill(59, 24, 108, 59, 24, 119, TUBE).fill(59, 25, 108, 59, 27, 108, TUBE).fill(60, 27, 108, 75, 27, 108, TUBE);
        h.fill(75, 27, 94, 75, 27, 107, TUBE);
        Lights.sign(Kit.at(b, 44, 20, 149, Direction.NORTH), "SPENT FUEL/HOT. LEAVE THIS/TUBE ALONE");
    }

    // ---------------------------------------------------------------- power, and water for the chamber

    private static void power(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        h.fill(83, 18, 136, 83, 21, 136, CABLE);
        // East: the old bank, and the edge of the matrix's square.
        h.fill(84, 18, 136, 97, 18, 136, CABLE).fill(97, 18, 133, 97, 18, 135, CABLE).set(97, 19, 133, CABLE).fill(97, 20, 126, 97, 20, 133, CABLE);
        h.fill(98, 18, 135, 112, 18, 135, CABLE).fill(112, 18, 133, 112, 18, 134, CABLE).fill(112, 19, 133, 112, 20, 133, CABLE).fill(109, 19, 133, 111, 19, 133, CABLE).fill(109, 20, 133, 110, 20, 133, CABLE).fill(113, 20, 133, 115, 20, 133, CABLE);   // under the knife switch's sign
        // North, under the hall, to the chamber.
        h.fill(83, 18, 111, 83, 18, 135, CABLE).fill(74, 18, 111, 82, 18, 111, CABLE).fill(74, 18, 102, 74, 18, 110, CABLE).fill(74, 19, 102, 74, 20, 102, CABLE);
        // The chamber's water, off the loop, one layer lower.
        h.fill(75, 17, 138, 75, 20, 138, PIPE).fill(75, 17, 101, 75, 17, 137, PIPE).fill(75, 18, 101, 75, 21, 101, PIPE).set(74, 21, 101, PIPE);
    }

    /** The reaction chamber on its square: polonium behind, water on one side, what is left down a tube into a barrel on the other, fluorite on top. */
    private static void pellets(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        h.set(74, 20, 103, "mekanism:radioactive_waste_barrel").set(74, 21, 103, TUBE);
        h.set(74, 21, 102, "mekanism:pressurized_reaction_chamber[facing=west]");
        Works.drawer(Kit.at(b, 74, 23, 102, Direction.WEST), 1, true, "mekanism:dust_fluorite*64");
        h.set(74, 22, 102, "minecraft:hopper[facing=down]");
    }

    // ---------------------------------------------------------------- the riser

    static final Box RISER = new Box(73, 21, 76, 86, 103, 102);

    /** Spent fuel up the shaft and under the deck to the four machines; what they make, from the court back down beside it. */
    static void riser(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        h.fill(75, 21, 93, 75, 29, 93, TUBE).set(75, 21, 94, TUBE).fill(76, 29, 93, 79, 29, 93, TUBE).fill(79, 29, 84, 79, 29, 92, TUBE).fill(79, 30, 84, 79, 99, 84, TUBE);
        h.fill(73, 99, 84, 85, 99, 84, TUBE);
        for (int m : new int[]{0, 1}) {                                                                    // the same on both sides
            int a = m == 0 ? 73 : 85, c = m == 0 ? 75 : 83, in = m == 0 ? 74 : 84;
            h.fill(a, 99, 77, a, 99, 83, TUBE).fill(a, 100, 81, a, 101, 81, TUBE).set(in, 99, 77, TUBE).fill(c, 99, 77, c, 101, 77, TUBE);
            h.set(a, 102, 81, "mekanism:solar_neutron_activator[facing=" + (m == 0 ? "east" : "west") + "]").set(c, 102, 77, "mekanism:solar_neutron_activator[facing=south]");
            for (int[] p : new int[][]{{a, 81}, {c, 77}}) {                                                 // the machine is two high: its upper half knows the lower
                var w = b.world(p[0], 102, p[1]);
                h.set(p[0], 103, p[1], "mekanism:bounding_block").data(p[0], 103, p[1], t -> t.putIntArray("main", new int[]{w.getX(), w.getY(), w.getZ()}));
            }
            int k = m == 0 ? 76 : 82;
            h.set(in, 102, 81, TUBE).fill(c, 101, 81, c, 102, 81, TUBE).fill(c, 102, 78, c, 102, 79, TUBE).set(c, 101, 79, TUBE).fill(k, 101, 79, k, 101, 80, TUBE);
        }
        h.fill(76, 101, 81, 82, 101, 81, TUBE).fill(79, 98, 81, 79, 100, 81, TUBE).fill(78, 98, 81, 78, 98, 83, TUBE).fill(78, 33, 83, 78, 97, 83, TUBE);
        h.fill(78, 33, 84, 78, 33, 102, TUBE).fill(78, 21, 102, 78, 32, 102, TUBE).fill(75, 21, 102, 77, 21, 102, TUBE);
    }
}

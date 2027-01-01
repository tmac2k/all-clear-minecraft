package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.cradle.CradleLab;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec.Whole;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** X1b: the last joins between finished rooms. Drawn after the rooms' own wholes. */
public final class Joins {
    private Joins() {}

    private static final String PLATE = ControlTower.PLATE, STEEL = ControlTower.STEEL, ORANGE = ControlTower.ORANGE,
            TUBE = "mekanism:ultimate_logistical_transporter";

    public static List<Whole> wholes() {
        return List.of(
                new Whole("X1b:belt_drive", new Box(191, 60, 104, 199, 73, 112), Joins::drive),
                new Whole("X1b:sorting_lane", new Box(249, 68, 99, 250, 73, 112), Joins::lane),
                new Whole("X1b:ore_lift", new Box(113, -41, 97, 122, 72, 108), Joins::lift),
                new Whole("X1b:dam_water", new Box(15, 68, 121, 24, 76, 127), Joins::water),
                new Whole("X1b:sun_riser", new Box(73, 21, 82, 79, 102, 94), Joins::riser));
    }

    /** P4's ore belt: a wheel house in the rock north of the tunnel, and a catch drawer at the belt's west end. */
    private static void drive(Builder b) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        c.fill(192, 60, 104, 199, 70, 106, STEEL).air(193, 61, 105, 198, 69, 105);
        // 4 turns a minute, three times large onto small: 32 on the belt's shaft, running west.
        c.set(195, 65, 105, "create:large_water_wheel[axis=z,extension=false]").fill(195, 65, 106, 195, 65, 107, "create:shaft[axis=z]");
        for (int i = 0; i < 3; i++) {
            c.set(195 - i, 65 + i, 108 + i, "create:large_cogwheel[axis=z]").set(194 - i, 66 + i, 108 + i, "create:cogwheel[axis=z]");
        }
        c.set(196, 69, 105, STEEL).set(198, 69, 105, STEEL).set(197, 69, 105, "minecraft:water").fill(197, 61, 105, 197, 68, 105, "minecraft:water[level=8]");
        // The house's face in the tunnel wall.
        c.fill(193, 70, 110, 197, 73, 110, ORANGE).fill(194, 70, 110, 196, 72, 110, STEEL);
        Lights.sign(Kit.at(b, 195, 72, 111, Direction.SOUTH), "BELT DRIVE");
        c.set(192, 69, 112, "create:andesite_belt_funnel[facing=east,shape=retracted]");
        Works.drawer(Kit.at(b, 191, 69, 112, Direction.SOUTH), 4, false);
    }

    /** C3 to P4: a funnel takes the line's leftovers out of the end drawer onto a lane that dives under the tunnel wall. */
    private static void lane(Builder b) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        // Off the sorting line's end shaft. Two gearboxes, so that the lane runs south and not north.
        c.set(250, 70, 100, "create:shaft[axis=z]").fill(250, 70, 101, 250, 70, 102, "create:gearbox[axis=y]");
        for (int z = 100; z <= 109; z++)
            c.set(249, 70, z, "create:belt[facing=south,slope=horizontal,casing=false,part=" + (z == 100 ? "start" : z == 109 ? "end" : z == 102 ? "pulley" : "middle") + "]");
        c.set(250, 70, 109, "create:encased_chain_drive[axis=x,axis_along_first=false,part=start]");
        c.set(250, 70, 110, "create:encased_chain_drive[axis=x,axis_along_first=false,part=end]");
        c.set(249, 70, 110, "create:belt[facing=south,slope=downward,casing=false,part=start]");
        c.set(249, 69, 111, "create:belt[facing=south,slope=downward,casing=false,part=end]");
        // A chute takes them the last step: the two belts must not touch, or the one drive turns the other.
        c.set(249, 69, 112, "create:chute[facing=down]");
        c.fill(249, 71, 109, 249, 71, 110, "create:framed_glass|minecraft:glass");
        c.set(249, 71, 100, "create:andesite_belt_funnel[facing=south,shape=pushing]");
    }
    private static int[] sides(Direction side, int how) {
        int[] all = new int[6];
        all[side.get3DDataValue()] = how;
        return all;
    }


    /** D2 to W5: a tube from under the ore store, up through the rock, into the bottom of the Ore Hall's feed drawer. */
    private static void lift(Builder b) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        c.fill(119, -41, 107, 120, -41, 107, TUBE).fill(119, -40, 107, 119, 62, 107, TUBE).fill(119, 62, 97, 119, 62, 106, TUBE);
        c.fill(114, 62, 97, 118, 62, 97, TUBE).fill(114, 63, 97, 114, 71, 97, TUBE);
        // Under the store it pulls; the belt beside its top end is left alone. How each side joins: 0 plainly, 2 pulls, 3 not at all.
        c.set(121, -41, 107, TUBE).data(121, -41, 107, t -> t.putIntArray("connection", sides(Direction.UP, 2)));
        c.data(114, 71, 97, t -> t.putIntArray("connection", sides(b.rotation().rotate(Direction.EAST), 3)));
        Lights.sign(Kit.at(b, 121, -39, 108, Direction.SOUTH), "IRON ORE GOES/UP TO THE/ORE HALL");
    }

    private static String pipe(String sides) {
        StringBuilder s = new StringBuilder("create:fluid_pipe[");
        for (String d : new String[]{"up", "down", "north", "south", "east", "west"}) s.append(d).append('=').append(sides.indexOf(d.charAt(0)) >= 0).append(d.equals("west") ? "]" : ",");
        return s.toString();
    }

    /**
     * W6: the water port stays shut. The plant fills from the still water under its own floor, by a second pump in the
     * riser (the first one is too far), and both are turned off the dam's shaft, brought along from the port's gearbox.
     */
    private static void water(Builder b) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        c.fill(16, 74, 124, 21, 74, 124, "create:shaft[axis=x]").set(22, 74, 124, "create:gearbox[axis=y]").set(22, 74, 123, "create:gearbox[axis=x]");
        c.set(22, 76, 123, "create:cogwheel[axis=y]").set(23, 76, 123, "create:mechanical_pump[facing=up]");
        c.fill(23, 69, 123, 23, 74, 123, pipe("ud")).set(23, 68, 123, pipe("us")).fill(23, 68, 124, 23, 68, 127, pipe("ns"));
        c.fill(23, 74, 121, 23, 74, 122, STEEL);
        Lights.sign(Kit.at(b, 24, 74, 123, Direction.SOUTH), "WATER COMES/FROM UNDER/THE FLOOR");
    }

    /** H6 to T10: one pressurized tube from a mouth at the riser's foot up to the deck's first square. */
    private static void riser(Builder b) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        String tube = "mekanism:basic_pressurized_tube";
        c.set(75, 21, 94, tube).fill(75, 21, 93, 75, 29, 93, tube).fill(76, 29, 93, 79, 29, 93, tube);
        c.fill(79, 29, 84, 79, 29, 92, tube).fill(79, 30, 84, 79, 100, 84, tube).fill(74, 100, 84, 78, 100, 84, tube);
        c.set(74, 100, 83, tube).set(74, 101, 83, tube).set(73, 101, 83, tube).set(73, 102, 83, tube).set(73, 102, 82, tube);
    }

    // ---------------------------------------------------------------- checks

    public static void checks(Map<String, Supplier<CradleLab.Check>> to) {
        to.put("joins", () -> new Join(Rotation.NONE));
        to.put("joins-turned", () -> new Join(Rotation.COUNTERCLOCKWISE_90));
    }

    static final class Join implements CradleLab.Check {
        private final Rotation site;
        private CradleLab lab;
        private BlockPos origin;
        private int feed;
        private String gas = "";

        Join(Rotation site) { this.site = site; }

        private BlockPos rel(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(site)).subtract(lab.at); }

        private int count(int x, int y, int z, String item) { var r = rel(x, y, z); return lab.count(r.getX(), r.getY(), r.getZ(), item); }

        private String put(int x, int y, int z, String item, int n) {
            var r = rel(x, y, z);
            return lab.insert(r.getX(), r.getY(), r.getZ(), null, CradleLab.item(item, n)).getCount() + " left over";
        }

        private float speed(int x, int y, int z) { var r = rel(x, y, z); return lab.speed(r.getX(), r.getY(), r.getZ()); }

        private int loose(int x0, int y0, int z0, int x1, int y1, int z1) {
            BlockPos a = rel(x0, y0, z0), b = rel(x1, y1, z1);
            return lab.loose(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), b.getY(), Math.max(a.getZ(), b.getZ()));
        }

        @Override
        public void start(CradleLab lab) {
            this.lab = lab;
            origin = lab.at.atY(0);
            BlockPos a = rel(0, 0, 64), b = rel(272, 0, 160);
            lab.hold(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()));
        }

        /** Where the first loose item lies, in lab coordinates. */
        private String where() {
            for (var e : lab.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(lab.at).inflate(400))) {
                var p = e.blockPosition().subtract(lab.at).subtract(rel(0, 0, 0)).atY(e.blockPosition().getY() - lab.at.getY() - rel(0, 0, 0).getY()).rotate(site == Rotation.NONE ? Rotation.NONE : Rotation.CLOCKWISE_90);
                return e.getItem() + " " + p.toShortString();
            }
            return "?";
        }

        private void draw() {
            for (String s : CradleControls.allOn(lab.level, "")) CradleControls.turn(lab.level, s, false, BlockPos.ZERO, null);
            var box = BoundingBox.fromCorners(origin.offset(new BlockPos(-8, 0, 60).rotate(site)).atY(lab.level.getMinBuildHeight()),
                    origin.offset(new BlockPos(280, 0, 165).rotate(site)).atY(lab.level.getMaxBuildHeight() - 1));
            Builder all = Builder.live(lab.level, box, origin, site);
            String[] rooms = {"C3", "P4", "D2", "W5", "W6", "H6", "T10"};
            for (String room : rooms) CradleRooms.room(all, room);
            for (String room : rooms) for (var w : CradleRooms.SPECS.get(room).whole) w.draw().accept(all);
            CradleRooms.box(all, 73, 101, 82, 73, 101, 82, Kit.state("mekanism:radioactive_waste_barrel"));
            for (var w : wholes()) w.draw().accept(all);
            // The dam's turning, which comes down to W6 from above, and the machine a player will stand on the deck's first square.
            CradleRooms.box(all, 12, 82, 124, 12, 82, 124, Kit.state("create:creative_motor[facing=down]"));
        }

        /** Puts nuclear waste into the tube at its lower mouth (a barrel under its top end stands for the machine); by reflection, as Mekanism is not ours to compile against. */
        private String feedTube() {
            try {
                Object multi = Class.forName("mekanism.common.capabilities.Capabilities").getField("CHEMICAL").get(null);
                @SuppressWarnings("unchecked")
                var cap = (net.neoforged.neoforge.capabilities.BlockCapability<Object, Direction>) multi.getClass().getMethod("block").invoke(multi);
                Object h = lab.level.getCapability(cap, lab.at.offset(rel(75, 21, 94)), site.rotate(Direction.NORTH));
                if (h == null) return "no handler";
                var tag = new net.minecraft.nbt.CompoundTag();
                tag.putString("id", "mekanism:nuclear_waste");
                tag.putLong("amount", 500);
                var stacks = Class.forName("mekanism.api.chemical.ChemicalStack");
                Object stack = stacks.getMethod("parseOptional", net.minecraft.core.HolderLookup.Provider.class, net.minecraft.nbt.CompoundTag.class).invoke(null, lab.level.registryAccess(), tag);
                var action = Class.forName("mekanism.api.Action");
                var insert = Class.forName("mekanism.api.chemical.IChemicalHandler").getMethod("insertChemical", stacks, action);
                Object left = insert.invoke(h, stack, action.getField("EXECUTE").get(null));
                return "left " + left;
            } catch (ReflectiveOperationException e) {
                return e.toString();
            }
        }

        @Override
        public String tick(CradleLab lab, int t) {
            if (t == 1) draw();
            if (t == 20) CradleControls.turn(lab.level, "C3:belt", true, BlockPos.ZERO, null);
            if (t == 100) {
                feed = count(114, 72, 97, "minecraft:raw_iron");
                put(249, 71, 99, "minecraft:diorite", 16);
                put(121, -40, 107, "minecraft:raw_iron", 32);
            }
            if (t == 200) gas = feedTube();
            if (t < 1900) return null;
            var bad = new ArrayList<String>();
            int hall = count(191, 69, 112, "minecraft:diorite"), up = count(114, 72, 97, "minecraft:raw_iron") - feed;
            int spilt = loose(188, 60, 96, 265, 74, 118);
            if (hall != 16) bad.add("P4's west drawer has " + hall + " of 16 diorite");
            if (up != 32) bad.add("W5's feed got " + up + " of 32 raw iron");
            if (spilt > 0) bad.add(spilt + " items spilt, first at " + where());
            var w = rel(11, 71, 133);
            var tank = lab.level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, lab.at.offset(w), null);
            int water = tank == null ? -1 : tank.getFluidInTank(0).getAmount();
            if (water <= 0) bad.add("W6's first tank is dry");
            var g = rel(73, 101, 82);
            String deck = lab.tag(g.getX(), g.getY(), g.getZ()).toString();
            if (!deck.contains("nuclear_waste")) bad.add("no waste in the deck's machine (" + gas + ")");
            var r = rel(121, -41, 107);
            String s = "P4 belt " + speed(192, 68, 112) + " RPM, lane " + speed(249, 70, 105) + ", dive " + speed(249, 70, 110)
                    + ", sorting line " + speed(250, 70, 99) + "; diorite over " + hall + ", iron up " + up + "; end drawer " + count(249, 71, 99, "minecraft:diorite")
                    + ", store " + count(121, -40, 107, "minecraft:raw_iron")
                    + "; W6 tank " + water + " mB, pump " + speed(23, 76, 123) + "; waste at the deck " + deck.contains("nuclear_waste");
            if (!bad.isEmpty()) s += "; tube " + lab.tag(r.getX(), r.getY(), r.getZ());
            return bad.isEmpty() ? "PASS " + s : "FAIL " + s + "; " + bad;
        }
    }
}

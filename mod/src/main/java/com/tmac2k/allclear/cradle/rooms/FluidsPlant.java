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
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Rotation;

/**
 * W6, Fluids Plant. Its card is in docs/cradle/rooms.md. From the door north: a grated floor over a sump, then four tanks in a
 * row lit from behind, split by an open gate. East the valve wall, north-west the shaft that brings the turning down from the dam, south the catwalk
 * with the lava corner and the separator's square under it.
 */
public final class FluidsPlant {
    private static final String ON = "W6:sight", IRON = "create:industrial_iron_block", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark",
            PALE = "allclear:hull_plate", BLUE = "minecraft:blue_concrete", RED = "minecraft:red_concrete", COPPER = "create:copper_casing",
            GIRDER = "create:metal_girder[axis=y]", DECK = "createdeco:industrial_iron_catwalk[bottom=true]", MUD = "minecraft:brown_terracotta",
            GLASS = "create:framed_glass", PANE = "create:framed_glass_pane", PIPE = "create:glass_fluid_pipe";
    private static final int[] RIB = {125, 131, 137, 143};

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(23, 73, 133)
            .clear(17, 70, 123, 21, 72, 127, "the way in, and the whole row of tanks seen from it")
            .clear(11, 70, 126, 26, 72, 127, "room to stand back from the tanks")
            .clear(10, 70, 135, 28, 72, 140, "the alley behind the tanks, under the catwalk, and the lift's landing")
            .clear(17, 70, 133, 21, 72, 136, "the gate through the tanks")
            .clear(11, 70, 141, 16, 72, 143, "two marked squares for the lava tanks")
            .clear(23, 70, 141, 25, 72, 143, "the separator's marked square")
            .target("lava tank 1", 13, 70, 142).target("lava tank 2", 16, 70, 142).target("separator", 24, 70, 142)
            .target("sight glass valve", 26, 70, 129).target("drip", 26, 70, 125).target("behind the tanks", 19, 70, 136).target("catwalk", 15, 75, 139)
            .allow("create:fluid_tank")
            .view("valve-wall", 22, 70, 127, 28, 72, 131).view("bench", 22, 70, 129, 27, 71, 125).view("catwalk", 13, 75, 139, 24, 75, 138).view("lava", 16, 70, 136, 12, 71, 143).view("through-gate", 19, 70, 131, 19, 74, 139);

    private FluidsPlant() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, 9, 66, 122, 29, 81, 145, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        floor(h);
        walls(b, r, h);
        ceiling(h);
        tanks(h);
        valves(b, r);
        power(h);
        water(h);
        catwalk(h);
        bench(b, r, h);
        corners(b, r, h);
    }

    // ---------------------------------------------------------------- the check

    public static void checks(Map<String, Supplier<CradleLab.Check>> to) { to.put("W6-water", WaterRuns::new); }

    /** Draws the room, gives the port water and the open shaft end a motor, and sees the three water tanks rise. */
    private static final class WaterRuns implements CradleLab.Check {
        private BlockPos origin;
        private final int[] before = new int[4];
        private static final int[] TANKS = {11, 14, 23, 26};

        private BlockPos at(int x, int y, int z) { return origin.offset(x, y, z); }

        private IFluidHandler handler(CradleLab lab, BlockPos p) { return lab.level.getCapability(Capabilities.FluidHandler.BLOCK, p, null); }

        private int held(CradleLab lab, int i) {
            IFluidHandler h = handler(lab, at(TANKS[i], 71, 133));
            return h == null ? -1 : h.getFluidInTank(0).getAmount();
        }

        @Override
        public void start(CradleLab lab) {
            origin = lab.at.atY(0).offset(-(10 & ~15), 0, -(123 & ~15));
            BlockPos a = at(4, 0, 114).subtract(lab.at), b = at(34, 0, 150).subtract(lab.at);
            lab.hold(a.getX(), a.getZ(), b.getX(), b.getZ());
        }

        @Override
        public String tick(CradleLab lab, int t) {
            if (t == 1) for (int cx = origin.getX() + 7 >> 4; cx <= origin.getX() + 31 >> 4; cx++)
                for (int cz = origin.getZ() + 120 >> 4; cz <= origin.getZ() + 147 >> 4; cz++) {
                    ChunkPos c = new ChunkPos(cx, cz);
                    CradleRooms.room(Builder.live(lab.level, new BoundingBox(c.getMinBlockX(), lab.level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), lab.level.getMaxBuildHeight() - 1, c.getMaxBlockZ()), origin, Rotation.NONE), "W6");
                }
            if (t == 100) {
                for (int i = 0; i < 4; i++) before[i] = held(lab, i);
                lab.level.setBlockAndUpdate(at(23, 74, 122), Kit.state("create:creative_fluid_tank"));
                var source = lab.level.getBlockEntity(at(23, 74, 122));
                var full = source.saveWithoutMetadata(lab.level.registryAccess());
                var water = new CompoundTag();
                water.put("Fluid", new FluidStack(Fluids.WATER, 8000).save(lab.level.registryAccess()));
                full.put("TankContent", water);
                source.loadWithComponents(full, lab.level.registryAccess());
                lab.level.setBlockAndUpdate(at(22, 74, 123), Kit.state("create:creative_motor[facing=up]"));
                var motor = lab.level.getBlockEntity(at(22, 74, 123));
                var tag = motor.saveWithoutMetadata(lab.level.registryAccess());
                tag.putInt("ScrollValue", SPEED);
                motor.loadWithComponents(tag, lab.level.registryAccess());
                motor.setChanged();
            }
            if (t < 900) return null;
            String s = "";
            boolean ok = true;
            for (int i = 0; i < 4; i++) {
                int now = held(lab, i), holds = handler(lab, at(TANKS[i], 71, 133)).getTankCapacity(0);
                s += (i == 2 ? " lava " : " water ") + before[i] + " to " + now + " of " + holds + ";";
                ok &= holds == 192_000 && (i == 2 ? now == before[i] && now > 0 : now > before[i]);
            }
            return (ok ? "PASS" : "FAIL") + s;
        }
    }

    private static final int SPEED = -64;      // the way round the pump pushes towards the tanks

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        for (int x = 10; x <= 28; x++) for (int z = 123; z <= 144; z++) {
            int k = h.roll(x, 69, z, 3, 14);
            h.set(x, 69, z, k == 0 ? "minecraft:andesite" : x == 10 || x == 28 || z == 123 || z == 144 ? "minecraft:smooth_basalt" : "minecraft:polished_andesite");
        }
        for (int x : new int[]{16, 22}) h.fill(x, 69, 123, x, 69, 127, ORANGE);
        h.fill(11, 69, 127, 26, 69, 127, ORANGE).fill(11, 69, 132, 26, 69, 132, ORANGE).fill(11, 69, 140, 27, 69, 140, ORANGE);
        // The grated floor: two deep of still water under it, and a few lamps at the bottom.
        for (int x = 12; x <= 25; x++) for (int z = 128; z <= 131; z++) {
            h.set(x, 66, z, x % 4 == 1 && z % 2 == 1 ? "minecraft:ochre_froglight" : "minecraft:black_concrete");
            h.fill(x, 67, z, x, 68, z, "minecraft:water");
            h.set(x, 69, z, x == 15 || x == 19 || x == 23 ? IRON : "createdeco:iron_catwalk[bottom=false]");
        }
        // The way through the gate, orange underfoot.
        h.fill(19, 69, 123, 19, 69, 139, ORANGE);
        // Cadi's boat, waxed, floating.
        h.lay(17, 68, 129, Direction.DOWN, "minecraft:paper", 1);
    }

    /** The lining: pale plate over the brown line of the highest flood, a ledge at head height and a pipe run over it. */
    private static void walls(Builder b, Box r, Kit h) {
        for (Direction side : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            Kit w = Shells.wallOf(b, r, side);
            int wide = side.getAxis() == Direction.Axis.Z ? 19 : 22;
            w.fill(0, 0, 0, wide - 1, 10, 0, PALE).fill(0, 0, 0, wide - 1, 0, 0, MUD);
            for (int u = 1; u < wide - 1; u++) {
                w.set(u, 5, 1, "allclear:hull_plate_dark_slab[type=top]");
                w.set(u, 8, 1, u % 5 == 2 ? COPPER : PIPE + "[axis=x]");
            }
            // Lit niches low, vents high.
            for (int u = 2; u + 1 < wide - 1; u += 4) {
                if (side == Direction.SOUTH && u == 2) continue;          // the hose reel hangs there
                w.air(u, 1, 0, u + 1, 3, 0).fill(u, 1, -1, u + 1, 3, -1, DARK);
                w.set(u, 3, 0, "allclear:light_strip_warm_white[facing=south,across=true]").set(u + 1, 3, 0, "allclear:light_strip_warm_white[facing=south,across=true]");
                w.set(u, 9, 0, "allclear:hull_vent[facing=south]").set(u + 1, 9, 0, "allclear:hull_vent[facing=south]");
            }
        }
        // The orange portals: a post in each long wall, a haunch and a lamp.
        for (int z : RIB) {
            h.fill(10, 70, z, 10, 80, z, ORANGE).fill(28, 70, z, 28, 80, z, ORANGE);
            h.fill(11, 78, z, 11, 80, z, ORANGE).fill(27, 78, z, 27, 80, z, ORANGE).set(12, 80, z, ORANGE).set(26, 80, z, ORANGE);
            Lights.lamp(h.to(11, 77, z), Lights.Lamp.CEILING, 0);
            Lights.lamp(h.to(27, 77, z), Lights.Lamp.CEILING, 0);
        }
        Kit north = Shells.wallOf(b, r, Direction.NORTH);
        Shells.door(north.to(7, 0, 0), 5, 4, 11, Style.WORKS, "minecraft:orange_concrete", "FLUIDS PLANT");
        north.air(7, 0, -1, 11, 3, -1);
        Works.portFrame(north.to(5, 0, 0), true, DARK);
        Works.portFrame(north.to(13, 0, 0), false, DARK);
    }

    private static void ceiling(Kit h) {
        h.fill(10, 81, 123, 28, 81, 144, PALE);
        for (int z : RIB) h.fill(11, 80, z, 27, 80, z, ORANGE);
        for (int z = 123; z <= 144; z++) {
            if (z % 6 == 5) continue;                            // a beam
            h.set(14, 80, z, "create:metal_girder[axis=z,z=true]").set(24, 80, z, "createdeco:iron_sheet_metal[axis=z]");
            h.set(19, 81, z, DARK);
            if (z % 3 == 2) h.set(19, 80, z, "oritech:ceiling_light[face=ceiling,facing=south]");
            if (z % 6 == 2) for (int x : new int[]{12, 17, 21, 26}) h.set(x, 80, z, "oritech:ceiling_light[face=ceiling,facing=south]");
            if (z % 6 == 0) for (int x : new int[]{16, 22}) h.set(x, 80, z, "allclear:light_strip_warm_white[facing=down,across=true]");
        }
    }

    // ---------------------------------------------------------------- the hero

    /** One tank, two by two by six, holding so many of its 24 blocks of fluid. The mod joins the blocks and pools what is in them. */
    private static void tank(Kit h, int x0, String fluid, int full) {
        int n = 0;
        for (int y = 71; y <= 76; y++) for (int x = x0; x <= x0 + 1; x++) for (int z = 133; z <= 134; z++) {
            h.set(x, y, z, "create:fluid_tank[shape=window,bottom=" + (y == 71) + ",top=" + (y == 76) + "]");
            boolean wet = n++ < full;
            h.data(x, y, z, t -> {
                t.putBoolean("Uninitialized", true);
                t.putBoolean("Window", true);
                t.putInt("Size", 1);
                t.putInt("Height", 1);
                if (!wet) return;
                CompoundTag f = new CompoundTag(), in = new CompoundTag();
                f.putString("id", fluid);
                f.putInt("amount", 8000);
                in.put("Fluid", f);
                t.put("TankContent", in);
            });
        }
    }

    private static void tanks(Kit h) {
        int[] at = {11, 14, 23, 26};
        String[] fluid = {"minecraft:water", "minecraft:water", "minecraft:lava", "minecraft:water"};
        String[] name = {"1/WATER", "2/WATER", "3/LAVA", "4/WATER"};
        int[] full = {20, 12, 16, 6};
        // Warm light behind each half of the row; the middle is left open.
        for (int x = 11; x <= 26; x++) if (x < 17 || x > 21) for (int y = 70; y <= 77; y++)
            h.set(x, y, 135, y == 70 || y == 77 ? DARK : x % 4 == 2 || x % 4 == 3 || y % 3 == 0 ? "minecraft:ochre_froglight" : DARK);
        for (int i = 0; i < 4; i++) {
            int x = at[i];
            // Foot and head in steel and orange.
            h.fill(x, 70, 133, x + 1, 70, 134, IRON).fill(x, 77, 133, x + 1, 77, 134, ORANGE);
            tank(h, x, fluid[i], full[i]);
            Lights.sign(h.to(x + 1, 77, 132).turned(Rotation.CLOCKWISE_180), "TANK " + name[i]);
        }
        // The opened backs, seen from the alley: plate, steel and an orange band, with their own lights.
        for (int x = 11; x <= 26; x++) if (x < 17 || x > 21)
            h.fill(x, 70, 136, x, 77, 136, x % 4 == 0 ? GIRDER : PALE).set(x, 70, 136, DARK).set(x, 73, 136, ORANGE).set(x, 76, 136, x % 4 == 0 ? COPPER : PIPE + "[axis=x]");
        for (int x : new int[]{13, 23}) h.set(x, 72, 137, "allclear:light_strip_warm_white[facing=south,across=true]");
        // Niches in them, lit from behind: a pipe going up, a drum or a tool under it; and dark ribs between.
        for (int x : new int[]{12, 15, 24}) {
            h.fill(x, 74, 136, x, 75, 136, PIPE + "[axis=y]").set(x, 72, 136, x == 15 ? "create:copper_valve_handle[facing=south]" : "minecraft:lantern").set(x, 71, 136, "chipped:metal_barrel[facing=up]");
            h.set(x, 72, 135, x == 15 ? IRON : "minecraft:ochre_froglight").fill(x, 74, 135, x, 75, 135, "minecraft:ochre_froglight");
        }
        for (int x : new int[]{11, 14, 23, 26}) h.fill(x, 71, 136, x, 77, 136, DARK);
        // Slim steel between the tanks; the lava one has a steel surround.
        for (int x : new int[]{13, 25}) {
            h.fill(x, 70, 133, x, 76, 133, x == 25 ? IRON : GIRDER).set(x, 70, 133, IRON).set(x, 77, 133, ORANGE);
            h.set(x, 70, 132, "allclear:light_strip_warm_white[facing=north,across=true]");
        }
        // The gate: orange posts, a beam overhead, and the name of the place on it.
        for (int x : new int[]{16, 22}) h.fill(x, 70, 133, x, 78, 133, ORANGE);
        h.fill(17, 78, 133, 21, 78, 133, ORANGE);
        Lights.sign(h.to(19, 78, 132).turned(Rotation.CLOCKWISE_180), "FLUIDS PLANT/FOUR TANKS");
        for (int x : new int[]{17, 21}) h.set(x, 78, 132, "allclear:light_strip_warm_white[facing=north,across=true]");
    }

    // ---------------------------------------------------------------- the valve wall

    /** East wall. u runs south from z 123, d out of the wall. */
    private static void valves(Builder b, Box r) {
        Kit w = Shells.wallOf(b, r, Direction.EAST);
        w.fill(3, 1, 0, 15, 4, 0, PALE).fill(3, 1, -1, 15, 4, -1, DARK);
        // Painted pipes: floor to header.
        int[] u = {3, 7, 14};
        String[] paint = {BLUE, RED, BLUE};
        for (int i = 0; i < 3; i++) {
            w.fill(u[i], 0, 1, u[i], 7, 1, paint[i]).set(u[i], 4, 1, COPPER).set(u[i], 6, 1, COPPER);
        }
        // Tibor says what a pipe is; Jun says what it is really.
        Lights.sign(w.to(3, 3, 2), "WATER");
        Lights.note(w.to(3, 1, 2), "mostly rust/- jun");
        Lights.sign(w.to(7, 3, 2), "LAVA");
        Lights.note(w.to(7, 1, 2), "angry soup/- jun");
        Lights.sign(w.to(9, 2, 1), "BLUE IS WATER/RED IS LAVA/DO CHECK/T.");
        // The sight glass, and the one wheel that fills and drains it.
        w.fill(4, 0, 1, 4, 5, 1, ORANGE).fill(5, 0, 1, 6, 0, 1, ORANGE).fill(5, 5, 1, 6, 5, 1, ORANGE);
        Lights.lamp(w.to(5, 6, 1), Lights.Lamp.BULKHEAD, 0);
        for (int v = 1; v <= 4; v++) w.shows(5, v, 1, ON, GLASS, "connectedglass:borderless_glass_blue|minecraft:blue_stained_glass");
        w.set(6, 2, 1, "create:white_valve_handle[facing=south]").works(6, 2, 1, ON, How.FLIP);
        Lights.sign(w.to(6, 3, 1), "TURN ME/SIGHT GLASS");
        Lights.switched(w.to(6, 4, 1), ON);
        // Gauges, and Tibor's spare wheel on its two hooks.
        for (int i = 0; i < 2; i++) {
            w.set(12 + i, 3, 0, IRON).hang(12 + i, 3, 1, i == 0 ? "minecraft:clock" : "minecraft:compass", 0);
            w.set(12 + i, 4, 1, "minecraft:lightning_rod[facing=south]");
        }
        w.set(13, 1, 1, "minecraft:tripwire_hook[facing=south]").hang(12, 1, 1, "create:copper_valve_handle", 0).set(12, 2, 1, "minecraft:tripwire_hook[facing=south]");
        for (int i = 3; i <= 15; i++) w.set(i, 7, 1, i % 4 == 0 ? COPPER : PIPE + "[axis=x]");
    }

    // ---------------------------------------------------------------- the turning and the water

    /** The shaft from the dam, in a steel cage. Its path is fixed: the lab's turning comes down this way. */
    private static void power(Kit h) {
        h.set(12, 70, 124, "minecraft:ochre_froglight").fill(12, 71, 124, 12, 73, 124, GLASS);
        h.set(12, 74, 124, "create:gearbox[axis=z]").fill(12, 75, 124, 12, 81, 124, "create:shaft[axis=y]");
        h.fill(13, 74, 124, 14, 74, 124, "create:shaft[axis=x]").set(15, 74, 124, "create:gearbox[axis=y]").set(15, 74, 123, "create:shaft[axis=z]");
        for (int x : new int[]{11, 13}) h.fill(x, 70, 125, x, 80, 125, GIRDER).fill(x, 75, 124, x, 79, 124, GLASS);
        h.fill(12, 75, 125, 12, 79, 125, PANE + "[east=true,west=true]").fill(13, 75, 124, 15, 75, 124, GLASS).set(13, 80, 124, DARK).set(11, 80, 124, DARK);
        h.fill(13, 70, 124, 13, 73, 124, GLASS).set(13, 70, 125, GLASS).set(12, 70, 125, DARK);
        Lights.sign(h.to(12, 72, 125), "POWER/FROM THE DAM");
    }

    /** A pipe that joins the sides named, as in "ud": up, down, north, south, east, west. */
    private static String joint(String sides) {
        StringBuilder s = new StringBuilder("create:fluid_pipe[");
        for (String d : new String[]{"up", "down", "north", "south", "east", "west"}) s.append(d).append('=').append(sides.indexOf(d.charAt(0)) >= 0).append(d.equals("west") ? "]" : ",");
        return s.toString();
    }

    /**
     * The water: in at the port, up the wall, along under the roof through a pump and down into the three water tanks. The pump
     * waits for turning: a cogwheel beside it, a shaft back to the wall and down, its end open at (22, 75, 123).
     */
    private static void water(Kit h) {
        h.set(23, 74, 123, joint("un")).fill(23, 75, 123, 23, 78, 123, PIPE + "[axis=y]").set(23, 79, 123, joint("ds"));
        h.fill(23, 79, 124, 23, 79, 131, PIPE + "[axis=z]").set(23, 79, 132, "create:mechanical_pump[facing=south]").set(23, 79, 133, joint("new"));
        h.fill(12, 79, 133, 22, 79, 133, PIPE + "[axis=x]").fill(24, 79, 133, 25, 79, 133, PIPE + "[axis=x]");
        h.set(11, 79, 133, joint("de")).set(14, 79, 133, joint("dew")).set(26, 79, 133, joint("dw"));
        for (int x : new int[]{11, 14, 26}) h.fill(x, 77, 133, x, 78, 133, PIPE + "[axis=y]");
        h.set(22, 79, 132, "create:cogwheel[axis=z]").fill(22, 79, 124, 22, 79, 131, "create:shaft[axis=z]").set(22, 79, 123, "create:gearbox[axis=x]");
        h.fill(22, 75, 123, 22, 78, 123, "create:shaft[axis=y]").set(22, 74, 123, "minecraft:air");
    }

    // ---------------------------------------------------------------- the catwalk

    private static void catwalk(Kit h) {
        h.fill(11, 75, 138, 27, 75, 139, DECK);
        for (int x = 12; x <= 27; x++) h.set(x, 76, 138, "createdeco:copper_catwalk_railing[north=true,east=false,west=false]");
        for (int x : new int[]{16, 22, 27}) h.fill(x, 70, 138, x, 74, 138, GIRDER);
        h.fill(11, 70, 138, 11, 75, 138, IRON).fill(11, 70, 137, 11, 75, 137, "createdeco:industrial_iron_ladder[facing=north]");
        for (int x : new int[]{13, 25}) Lights.lamp(h.to(x, 74, 139), Lights.Lamp.PENDANT, 0);
        // What shows through the gate: the lava pot, lit, before pale plate on the lift's shaft.
        h.fill(17, 76, 139, 21, 79, 139, PALE).fill(17, 79, 139, 21, 79, 139, ORANGE);
        h.set(18, 76, 139, "minecraft:ochre_froglight").set(19, 76, 139, "minecraft:lava_cauldron").set(20, 76, 139, "minecraft:ochre_froglight");
        Lights.sign(h.to(19, 77, 138).turned(Rotation.CLOCKWISE_180), "LAVA CORNER/AND SEPARATOR");
        for (int x : new int[]{17, 21}) h.set(x, 77, 138, "createdeco:yellow_industrial_iron_lamp[facing=north,lit=true,inverted=true]");
        // The lift shaft's sides, clad above head height.
        for (int x : new int[]{16, 22}) h.fill(x, 76, 140, x, 79, 143, PALE).fill(x, 78, 140, x, 78, 143, ORANGE);
        // Beside the separator the whole side: pale plate and a lamp, not a black box.
        h.fill(22, 70, 140, 22, 75, 143, PALE).fill(22, 70, 140, 22, 70, 143, DARK).fill(22, 73, 140, 22, 73, 143, ORANGE);
        h.set(23, 72, 141, "allclear:light_strip_warm_white[facing=east,across=true]");
        // Left up there: a coil, a bucket and a lamp.
        h.set(26, 76, 139, "minecraft:cauldron").set(14, 76, 139, "supplementaries:sack");
        Lights.lamp(h.to(27, 76, 139), Lights.Lamp.DESK, 0);
    }

    // ---------------------------------------------------------------- the bench and the drip

    private static void bench(Builder b, Box r, Kit h) {
        Kit north = Shells.wallOf(b, r, Direction.NORTH);
        Props.draw("jars", north.to(15, 0, 1), 0);
        // The table: the frog's jar, a sample and the notes.
        h.fill(25, 70, 127, 27, 70, 127, IRON);
        h.set(25, 71, 127, "supplementaries:jar[facing=north]");
        Lights.note(h.to(25, 70, 128), "MR HOPPS");
        h.set(26, 71, 127, "minecraft:brewing_stand").set(27, 71, 127, "supplementaries:jar[facing=north]").put(27, 71, 127, "minecraft:clay_ball*4");
        // Mr Hopps, in his jar.
        h.lay(25, 71, 127, "minecraft:tadpole_bucket", 0);
        Lights.lamp(h.to(26, 80, 127), Lights.Lamp.PENDANT, 5);                // a pool of light on the table
        h.set(24, 70, 127, "create:orange_seat");
        // The slow drip: water held in copper, a point of stone under it, and the mug that caught one night of it.
        h.set(27, 75, 125, "minecraft:water");
        h.set(26, 75, 125, COPPER).set(27, 75, 124, COPPER).set(27, 76, 125, COPPER).set(27, 75, 126, COPPER);
        h.set(27, 74, 125, "minecraft:waxed_cut_copper");
        h.set(27, 73, 125, "minecraft:pointed_dripstone[vertical_direction=down,thickness=tip]");
        h.set(27, 70, 125, IRON).set(27, 71, 125, "minecraft:water_cauldron[level=3]");
        h.set(27, 70, 126, IRON).lay(27, 71, 126, "farmersdelight:hot_cocoa", 1);       // chipped
        Lights.note(Shells.wallOf(b, r, Direction.EAST).to(2, 0, 2), "Fix drip/Monday. – T.");
    }

    // ---------------------------------------------------------------- lava corner, spares and piles

    private static void corners(Builder b, Box r, Kit h) {
        Kit south = Shells.wallOf(b, r, Direction.SOUTH), west = Shells.wallOf(b, r, Direction.WEST), east = Shells.wallOf(b, r, Direction.EAST);
        Works.square(south.to(15, 0, 1), 3, 3, "LAVA TANK");
        Works.square(south.to(12, 0, 1), 3, 3, "LAVA TANK");
        Works.square(south.to(3, 0, 1), 3, 3, "SEPARATOR");
        // A pipe stub out of the wall at each lava square, with a valve whose wheel works it.
        for (int x : new int[]{12, 15}) {
            h.set(x, 70, 143, PIPE + "[axis=y]").set(x, 71, 143, "create:fluid_valve[facing=east,axis_along_first=true,enabled=false]").set(x, 72, 143, joint("ds"));
            h.set(x, 71, 142, "create:red_valve_handle[facing=north]");
        }
        h.set(11, 73, 143, "createdeco:decal_warning[face=wall,facing=north]").set(16, 73, 143, "createdeco:decal_fire[face=wall,facing=north]|createdeco:decal_warning[face=wall,facing=north]");
        h.set(11, 70, 140, IRON).set(11, 71, 140, "minecraft:lava_cauldron").set(11, 72, 140, "minecraft:iron_trapdoor[half=bottom]");
        h.set(12, 70, 140, "createdeco:industrial_iron_bars[east=true,west=true]");
        // Three piles against the walls: pipe, the pump's spares, and gas.
        Props.draw("pipe-rack", west.to(13, 0, 1), 0);
        Props.draw("pump", west.to(16, 0, 1), 1);
        Props.draw("gas-bottles", east.to(17, 0, 1), 0);
        Props.draw("hose-reel", south.to(1, 0, 1), 0);
        Props.draw("gauge-stand", west.to(8, 0, 1), 0);
        Props.draw("sweeping", west.to(20, 0, 1), 0);
    }
}

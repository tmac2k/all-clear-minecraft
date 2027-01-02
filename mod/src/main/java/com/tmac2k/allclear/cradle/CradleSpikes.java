package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradleLab.Check;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** The Phase 0 questions about CRADLE-01 (docs/cradle/plan.md, F2 and S1 to S9), each asked of the real mods. */
public final class CradleSpikes {
    public static void add(Map<String, Supplier<Check>> to) {
        to.put("blocks", Blocks::new);
        to.put("look", Look::new);
        to.put("belts", Belts::new);
        to.put("belts-again", BeltsAgain::new);
        to.put("belts-split", BeltsSplit::new);
        to.put("lift30", () -> new Lift(30));
        to.put("lift30-again", () -> new LiftAgain(30));
        to.put("lift110", () -> new Lift(110));
        to.put("lift110-again", () -> new LiftAgain(110));
        to.put("wheels", Wheels::new);
        to.put("wheels-again", WheelsAgain::new);
        to.put("reactor", Reactor::new);
        to.put("loop", () -> new Loop(24_000, false));
        to.put("loop-hour", () -> new Loop(72_000, false));
        to.put("loop-full", () -> new Loop(24_000, true));
        to.put("tunneler", Tunneler::new);
        to.put("tunneler-again", TunnelerAgain::new);
        to.put("seeds", CradleSiteChecks.Seeds::new);
        to.put("site", CradleSiteChecks.Site::new);
        to.put("site-far", CradleSiteChecks.Far::new);
        to.put("walk", CradleSiteChecks.Walk::new);
        to.put("stress-saved", () -> new CradleStress.Saved(true));
        to.put("stress-bare", () -> new CradleStress.Saved(false));
        to.put("site-old", CradleSiteChecks.Old::new);
        to.put("site-old-drawn", CradleSiteChecks.OldDrawn::new);
        to.put("load", Load::new);
        CradleRoomChecks.add(to);
        CradleRoomLifeChecks.add(to);
        CradleKitChecks.add(to);
        to.put("attack", Attack::new);
        to.put("loop-hour-full", () -> new Loop(72_000, true));
        to.put("reactor-again", ReactorAgain::new);
        // Not read afresh: its class is closed to the fresh loader, so it runs only on a server started for it.
        if (CradleSpikes.class.getClassLoader() == CradleLab.class.getClassLoader()) {
            to.put("cradle-story", CradleStoryChecks.Events::new);
            to.put("reactor-lit", ReactorLit::new);
            to.put("cradle-two", CradleTwoChecks.Two::new);
            to.put("cradle-speed", CradleSiteChecks.Speed::new);
        }
    }

    /** F2: the mods are really here, their blocks keep their insides, and every block the room cards name exists. */
    static final class Blocks implements Check {
        static final String[] SOME = {"create:mechanical_press", "mekanism:enrichment_chamber", "functionalstorage:oak_4", "ae2:charger",
                "oritech:assembler_block", "rftoolsbuilder:builder", "powah:energizing_orb", "allclear:flood_strip"};

        public void start(CradleLab lab) {
            lab.hold(0, 0, 31, 0);
            for (int i = 0; i < SOME.length; i++) lab.gen(i * 2, 0, 0, SOME[i]);
        }

        @Nullable
        public String tick(CradleLab lab, int t) {
            if (t < 40) return null;
            var bad = new TreeSet<String>();
            int entities = 0;
            for (int i = 0; i < SOME.length; i++) {
                if (!lab.id(i * 2, 0, 0).equals(SOME[i])) bad.add(SOME[i] + " is " + lab.id(i * 2, 0, 0));
                if (lab.be(i * 2, 0, 0) != null) entities++;
            }
            int named = 0;
            try {
                var ids = new TreeSet<String>();
                var m = Pattern.compile("`([a-z0-9_]+:[a-z0-9_/]+)`").matcher(Files.readString(Path.of("../../../docs/cradle/rooms.md")));
                while (m.find()) ids.add(m.group(1));
                for (String id : ids) {
                    named++;
                    var key = ResourceLocation.parse(id);
                    if (!BuiltInRegistries.BLOCK.containsKey(key) && !BuiltInRegistries.ITEM.containsKey(key)) bad.add("no " + id);
                }
            } catch (java.io.IOException e) {
                bad.add("can't read rooms.md: " + e);
            }
            String s = net.neoforged.fml.ModList.get().size() + " mods; " + SOME.length + " blocks placed, " + entities + " with insides; " + named + " names on the room cards";
            return bad.isEmpty() ? "PASS " + s : "FAIL " + s + "; " + bad;
        }
    }

    /** What a lone motor and shaft are doing: a look inside when nothing turns. */
    static final class Look implements Check {
        public void start(CradleLab lab) {
            lab.hold(-1, -1, 4, 1);
            lab.gen(0, 0, 0, "create:creative_motor[facing=east]");
            lab.gen(1, 0, 0, "create:shaft[axis=x]");
            lab.put(0, 0, 3, "create:creative_motor[facing=east]");
            lab.put(1, 0, 3, "create:shaft[axis=x]");
        }

        @Nullable
        public String tick(CradleLab lab, int t) {
            if (t < 100) return null;
            var p = lab.p(0, 0, 0);
            return "NOTE ticks here " + lab.level.shouldTickBlocksAt(p) + ", runs " + lab.level.tickRateManager().runsNormally() + ", " + lab.level.getBlockState(p) + " " + lab.be(0, 0, 0) + " " + lab.tag(0, 0, 0) + " / shaft " + lab.tag(1, 0, 0) + " / by hand " + lab.tag(0, 0, 3) + " / " + lab.tag(1, 0, 3);
        }
    }

    // ---------------------------------------------------------------- S1: the trunk belts

    static final int LANE = 139;

    /** One trunk lane along +x at (x0, y, z): belts of 20 end to end, joined by chain drives at z + 1, turned from the west end. */
    static void lane(CradleLab lab, int y, int z, int from, int to) {
        for (int x = Math.max(0, from); x <= Math.min(LANE - 1, to); x++) {
            int i = x % 20;
            boolean first = i == 0, last = i == 19 || x == LANE - 1;
            lab.gen(x, y, z, "create:belt[facing=east,slope=horizontal,casing=false,part=" + (first ? "start" : last ? "end" : "middle") + "]");
            if (last && x < LANE - 1) lab.gen(x, y, z + 1, "create:encased_chain_drive[axis=z,axis_along_first=true,part=start]");
            if (first && x > 0) lab.gen(x, y, z + 1, "create:encased_chain_drive[axis=z,axis_along_first=true,part=end]");
        }
    }

    static int belts(CradleLab lab, int y, int z) {
        int n = 0;
        for (int x = 0; x < LANE; x++) if (lab.id(x, y, z).equals("create:belt")) n++;
        return n;
    }

    /** All at once, as world generation sees it: does the whole lane turn and carry? */
    static class Belts implements Check {
        public void start(CradleLab lab) {
            lab.hold(-4, -4, LANE + 4, 4);
            lane(lab, 0, 0, 0, LANE);
            lab.gen(0, 0, -1, "create:creative_motor[facing=south]");
            lab.gen(-1, 0, 0, "create:depot");
            lab.gen(LANE, 0, 0, "create:depot");
        }

        @Nullable
        public String tick(CradleLab lab, int t) {
            if (t < 60) return null;
            if (t == 60) {
                float a = lab.speed(0, 0, 0), b = lab.speed(LANE - 1, 0, 0);
                if (belts(lab, 0, 0) != LANE) return "FAIL only " + belts(lab, 0, 0) + " of " + LANE + " belt pieces are left";
                if (a == 0 || b != a) return "FAIL the near end turns at " + a + ", the far end at " + b;
                // Whichever way it runs, start at the far side.
                for (int i = 0; i < 16; i++) lab.insert(a < 0 ? 0 : LANE - 1, 0, 0, net.minecraft.core.Direction.UP, CradleLab.item("minecraft:cobblestone", 1));
            }
            int got = lab.count(-1, 0, 0, null) + lab.count(LANE, 0, 0, null);
            if (got > 0) return "PASS an item crossed " + LANE + " blocks and 7 belts at " + Math.abs(lab.speed(0, 0, 0)) + " RPM; " + lab.loose(-4, -3, -4, LANE + 4, 4, 4) + " spilt";
            return t > 9000 ? "FAIL nothing arrived" : null;
        }
    }

    /** The same lane after the server was stopped and started. */
    static final class BeltsAgain extends Belts {
        public void start(CradleLab lab) {
            for (int x : new int[]{-1, LANE}) lab.put(x, 0, 0, "minecraft:air");
            for (int x : new int[]{-1, LANE}) lab.gen(x, 0, 0, "create:depot");
        }
    }

    /** Drawn a chunk at a time into loaded land, as Horizon's sites are: a belt that runs over the edge is half there for a while, either half first. */
    static final class BeltsSplit implements Check {
        public void start(CradleLab lab) {
            lab.hold(-4, -4, 44, 20);
            lane(lab, 0, 0, 0, 15);
            for (int x = 16; x < 40; x++) far(lab, x);
        }

        static void far(CradleLab lab, int x) {
            lab.gen(x, 0, 10, "create:belt[facing=east,slope=horizontal,casing=false,part=" + (x == 0 || x == 20 ? "start" : x == 19 || x == 39 ? "end" : "middle") + "]");
        }

        @Nullable
        public String tick(CradleLab lab, int t) {
            if (t == 10) {
                lane(lab, 0, 0, 16, 39);
                for (int x = 0; x < 16; x++) far(lab, x);
            }
            if (t < 60) return null;
            int a = 0, b = 0;
            for (int x = 0; x < 40; x++) {
                if (lab.id(x, 0, 0).equals("create:belt")) a++;
                if (lab.id(x, 0, 10).equals("create:belt")) b++;
            }
            String s = a + " of 40 pieces left when its start is drawn first, " + b + " of 40 when its end is";
            return a == 40 && b == 40 ? "PASS " + s : "NOTE " + s + ". A belt must be drawn whole";
        }
    }

    // ---------------------------------------------------------------- S2: the lifts

    static class Lift implements Check {
        final int depth;
        float top = Float.NaN, bottom;
        net.minecraft.world.entity.Entity rider;

        Lift(int depth) { this.depth = depth; }

        /** The pulley hangs at y = 4 over the cabin, whose floor is at y = -1 upstairs; the lower stop is {@code depth} further down. */
        public void start(CradleLab lab) {
            lab.hold(-8, -8, 8, 8);
            lab.fill(-1, -1, -1, 1, -1, 1, "minecraft:white_concrete");
            lab.fill(-1, 3, -1, 1, 3, 1, "minecraft:white_concrete");
            for (int y = 0; y <= 2; y++) lab.gen(-1, y, -1, "minecraft:orange_concrete");
            lab.gen(1, 3, 0, "create:redstone_contact[facing=east]");
            for (int y : new int[]{3, 3 - depth}) lab.gen(2, y, 0, "create:redstone_contact[facing=west]");
            lab.gen(0, 5, 0, "create:elevator_pulley[facing=south]");
            lab.gen(-1, 5, 0, "create:creative_motor[facing=east]");
            com.tmac2k.allclear.worldgen.Builder.live(lab.level, lab.box(-2, -2, -2, 2, 4, 2), lab.at, net.minecraft.world.level.block.Rotation.NONE).glue(-1, -1, -1, 1, 3, 1);
        }

        float offset(CradleLab lab) { return lab.tag(0, 5, 0).getFloat("Offset"); }

        void call(CradleLab lab, int y) {
            lab.put(3, 3, 0, "minecraft:air");
            lab.put(3, 3 - depth, 0, "minecraft:air");
            lab.put(3, y, 0, "minecraft:redstone_block");
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws ReflectiveOperationException {
            if (t == 40) {
                if (lab.speed(0, 5, 0) == 0) return "FAIL the pulley isn't turning";
                var be = lab.be(0, 5, 0);
                be.getClass().getMethod("clicked").invoke(be);
            }
            if (t == 60) {
                if (!lab.tag(0, 5, 0).getBoolean("Running")) return "FAIL the cabin did not come away: " + lab.tag(0, 5, 0);
                if (!lab.id(2, 3, 0).equals("create:elevator_contact")) return "FAIL the upper stop is " + lab.id(2, 3, 0);
                var pig = net.minecraft.world.entity.EntityType.PIG.create(lab.level);
                pig.moveTo(lab.at.getX() + 0.5, lab.at.getY() + 0.1, lab.at.getZ() + 0.5);
                pig.setPersistenceRequired();
                lab.level.addFreshEntity(pig);
                rider = pig;
                top = offset(lab);
                call(lab, 3 - depth);
            }
            if (t <= 60) return null;
            return ride(lab, t, 60);
        }

        int phase;

        @Nullable
        String ride(CradleLab lab, int t, int from) {
            float now = offset(lab);
            if (phase == 0 && Math.abs(now - top - depth) < 0.6) {
                bottom = now;
                double drop = rider == null ? depth : lab.at.getY() - rider.getY();
                if (Math.abs(drop - depth) > 2) return "FAIL the cabin went down " + depth + " but its rider is " + String.format("%.1f", drop) + " down";
                phase = 1;
                call(lab, 3);
            } else if (phase == 1 && Math.abs(now - top) < 0.6) {
                return "PASS down " + depth + " blocks and back up with a rider aboard, at " + Math.abs(lab.speed(0, 5, 0)) + " RPM";
            }
            return t > from + 12000 ? "FAIL stuck at " + now + " (upper stop " + top + ", depth " + depth + ", phase " + phase + ")" : null;
        }
    }

    static final class LiftAgain extends Lift {
        LiftAgain(int depth) { super(depth); }

        public void start(CradleLab lab) {}

        @Nullable
        public String tick(CradleLab lab, int t) {
            if (t < 60) return null;
            if (t == 60) {
                if (!lab.tag(0, 5, 0).getBoolean("Running")) return "FAIL it is no longer assembled";
                top = offset(lab);
                call(lab, 3 - depth);
            }
            return ride(lab, t, 60);
        }
    }

    // ---------------------------------------------------------------- S3: the dam's wheels

    static class Wheels implements Check {
        /** Three wheels on one shaft along z with water falling past their east side; a speed controller; the first belts of the trunk. */
        public void start(CradleLab lab) {
            lab.hold(-10, -10, 30, 16);
            lab.fill(3, -4, -1, 3, 4, 3, "minecraft:stone");
            lab.fill(2, -4, -1, 2, 4, -1, "minecraft:stone");
            lab.fill(2, -4, 3, 2, 4, 3, "minecraft:stone");
            lab.fill(1, -5, -1, 3, -5, 3, "minecraft:stone");
            for (int z = 0; z < 3; z++) {
                lab.gen(0, 0, z, "create:large_water_wheel[axis=z,extension=" + (z > 0) + "]");
                lab.gen(2, 4, z, "minecraft:water");
                for (int y = -4; y < 4; y++) lab.gen(2, y, z, "minecraft:water[level=8]");
            }
            // Shaft on to a big wheel standing on the speed controller, which turns the trunk's first belt at 32.
            lab.gen(0, 0, 3, "create:shaft[axis=z]");
            lab.gen(0, 0, 4, "create:large_cogwheel[axis=z]");
            lab.gen(0, -1, 4, "create:rotation_speed_controller[axis=x]");
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.putInt("ScrollValue", 32);
            lab.be(0, -1, 4).loadWithComponents(tag, lab.level.registryAccess());
            lab.gen(1, -1, 4, "create:gearbox[axis=y]");
            lab.gen(1, -1, 5, "create:shaft[axis=z]");
            for (int x = 1; x <= 20; x++)
                lab.gen(x, -1, 6, "create:belt[facing=east,slope=horizontal,casing=false,part=" + (x == 1 ? "start" : x == 20 ? "end" : "middle") + "]");
            // Something that needs real force, as the First Loop's drill does.
            lab.gen(20, -1, 7, "create:mechanical_drill[facing=south]");
        }

        @Nullable
        public String tick(CradleLab lab, int t) {
            if (t < 200) return null;
            float w = lab.speed(0, 0, 0), b = lab.speed(20, -1, 6);
            var net = lab.tag(0, 0, 0).getCompound("Network");
            String s = "wheels at " + w + " RPM, trunk at " + b + " RPM, force " + net.getFloat("Stress") + " used of " + net.getFloat("Capacity");
            if (w == 0) return "FAIL the wheels stand still; " + s;
            return Math.abs(b) == 32 ? "PASS " + s : "FAIL " + s;
        }
    }

    static final class WheelsAgain extends Wheels {
        public void start(CradleLab lab) {}
    }

    // ---------------------------------------------------------------- S5: the cold reactor

    static class Reactor implements Check {
        static final String CASING = "mekanismgenerators:fission_reactor_casing", GLASS = "mekanismgenerators:reactor_glass";

        public void start(CradleLab lab) {
            lab.hold(-4, -4, 30, 12);
            shell(lab, 0);
            // Beside it, one a player has finished, to be sure the shell is a true one.
            shell(lab, 14);
            lab.fill(18, 1, 4, 18, 4, 4, "mekanismgenerators:fission_fuel_assembly");
            lab.gen(18, 5, 4, "mekanismgenerators:control_rod_assembly");
            for (int[] p : new int[][]{{16, 1}, {20, 1}, {16, 2}, {20, 2}}) lab.put(p[0], p[1], 0, "mekanismgenerators:fission_reactor_port");
            lab.put(18, 1, 0, "mekanismgenerators:fission_reactor_logic_adapter");
        }

        static void shell(CradleLab lab, int x0) {
            for (int x = 0; x < 9; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 9; z++) {
                int edges = (x % 8 == 0 ? 1 : 0) + (y % 8 == 0 ? 1 : 0) + (z % 8 == 0 ? 1 : 0);
                if (edges > 0) lab.gen(x0 + x, y, z, edges > 1 || y == 0 ? CASING : GLASS);
            }
        }

        static boolean formed(CradleLab lab, int x) throws ReflectiveOperationException {
            var be = lab.be(x, 0, 0);
            Object m = be.getClass().getMethod("getMultiblock").invoke(be);
            return (boolean) m.getClass().getMethod("isFormed").invoke(m);
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws ReflectiveOperationException {
            if (t < 400) return null;
            int left = 0;
            for (int x = 0; x < 9; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 9; z++)
                if (lab.id(x, y, z).startsWith("mekanismgenerators:")) left++;
            boolean cold = formed(lab, 0), done = formed(lab, 14);
            String s = left + " of 386 shell blocks stand; empty shell " + (cold ? "FORMED" : "not formed") + "; finished one " + (done ? "formed" : "NOT formed");
            return left == 386 && !cold && done ? "PASS " + s : "FAIL " + s;
        }
    }

    static final class ReactorAgain extends Reactor {
        public void start(CradleLab lab) {}
    }

    /** The reactor as a player finishes it in the hall's shell, filled and lit: it burns unharmed, makes waste, and the story sees it. */
    static final class ReactorLit implements Check {
        static final double RATE = 5;
        private net.minecraft.server.level.ServerPlayer p;
        private net.minecraft.core.BlockPos origin;
        private Object m;
        private long steam;

        public void start(CradleLab lab) {
            lab.hold(-4, -4, 12, 12);
            lab.fill(0, 0, 0, 8, 8, 8, "minecraft:air");             // the world is kept between runs, and so would a lit one be
            Reactor.shell(lab, 0);
            for (int x = 2; x <= 6; x += 2) for (int z = 2; z <= 6; z += 2) {
                lab.fill(x, 1, z, x, 6, z, "mekanismgenerators:fission_fuel_assembly");
                lab.gen(x, 7, z, "mekanismgenerators:control_rod_assembly");
            }
            for (int[] q : new int[][]{{2, 1}, {6, 1}, {2, 2}, {6, 2}}) lab.put(q[0], q[1], 0, "mekanismgenerators:fission_reactor_port");
            // Where the lab would stand if this were its own reactor.
            origin = lab.p(0, 0, 0).subtract(com.tmac2k.allclear.story.CradleStory.REACTOR);
        }

        private static Object field(Object o, String name) throws ReflectiveOperationException { return o.getClass().getField(name).get(o); }
        private static long stored(Object tank) throws ReflectiveOperationException {
            return (long) Class.forName("mekanism.api.chemical.IChemicalTank").getMethod("getStored").invoke(tank);
        }

        private void fill(CradleLab lab) throws ReflectiveOperationException {
            var key = net.minecraft.resources.ResourceKey.createRegistryKey(net.minecraft.resources.ResourceLocation.parse("mekanism:chemical"));
            Object fuel = lab.level.registryAccess().registryOrThrow(key).getHolder(net.minecraft.resources.ResourceLocation.parse("mekanism:fissile_fuel")).orElseThrow();
            Class<?> stack = Class.forName("mekanism.api.chemical.ChemicalStack");
            Class.forName("mekanism.api.chemical.IChemicalTank").getMethod("setStack", stack)
                    .invoke(field(m, "fuelTank"), stack.getConstructor(net.minecraft.core.Holder.class, long.class).newInstance(fuel, 20_000L));
            water();
            m.getClass().getMethod("setRateLimit", double.class).invoke(m, RATE);
        }

        private void flow() throws ReflectiveOperationException {
            Class.forName("mekanism.api.chemical.IChemicalTank").getMethod("setEmpty").invoke(field(m, "heatedCoolantTank"));
            water();
        }

        private void water() throws ReflectiveOperationException {
            Object coolant = field(m, "coolantTank"), water = coolant.getClass().getMethod("getFluidTank").invoke(coolant);
            Class.forName("mekanism.api.fluid.IExtendedFluidTank").getMethod("setStack", net.neoforged.neoforge.fluids.FluidStack.class)
                    .invoke(water, new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 400_000));
        }

        private boolean seen() {
            com.tmac2k.allclear.story.CradleStory.look(p, origin, net.minecraft.world.level.block.Rotation.NONE);
            return com.tmac2k.allclear.story.Story.has(p, "cradle_lit");
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws ReflectiveOperationException {
            if (t < 200) return null;
            if (t == 200) {
                if (!Reactor.formed(lab, 0)) return "FAIL the finished reactor did not form";
                var be = lab.be(0, 0, 0);
                m = be.getClass().getMethod("getMultiblock").invoke(be);
                p = CradleStoryChecks.Events.player(lab);
                var at = lab.p(-8, 0, 4);
                p.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                if (seen()) return "FAIL the story calls a cold reactor lit";
                fill(lab);
                m.getClass().getMethod("setActive", boolean.class).invoke(m, true);
                return null;
            }
            // Water in and steam out every tick, as a player's pipes would: shut in, the steam overheats it within a minute.
            steam = Math.max(steam, stored(field(m, "heatedCoolantTank")));
            if (t < 800) {
                flow();
                return null;
            }
            double burn = (double) field(m, "lastBurnRate"), hurt = (double) field(m, "reactorDamage");
            long waste = stored(field(m, "wasteTank"));
            boolean lit = seen(), found = com.tmac2k.allclear.story.Story.has(p, "cradle_found");
            var recipes = lab.level.getRecipeManager();
            java.util.List<String> gone = new java.util.ArrayList<>();
            for (String id : new String[]{"mekanism:processing/lategame/plutonium", "mekanism:processing/lategame/plutonium_pellet/from_reaction"})
                if (recipes.byKey(net.minecraft.resources.ResourceLocation.parse(id)).isEmpty()) gone.add(id);
            String s = "burning " + burn + " a tick, damage " + hurt + ", waste " + waste + ", steam " + steam + ", quest " + lit + ", found without a beacon " + found + ", recipes missing " + gone;
            return burn > 0 && hurt == 0 && waste > 1000 && steam > 0 && lit && found && gone.isEmpty() ? "PASS " + s : "FAIL " + s;
        }
    }

    // ---------------------------------------------------------------- S4: the First Loop

    static void spin(CradleLab lab, int x, int y, int z, String facing, int rpm) {
        lab.gen(x, y, z, "create:creative_motor[facing=" + facing + "]");
        tag(lab, x, y, z, t -> t.putInt("ScrollValue", rpm));
    }

    public static void tag(CradleLab lab, int x, int y, int z, java.util.function.Consumer<net.minecraft.nbt.CompoundTag> edit) {
        var tag = lab.tag(x, y, z);
        edit.accept(tag);
        lab.be(x, y, z).loadWithComponents(tag, lab.level.registryAccess());
    }

    static void belt(CradleLab lab, int x0, int x1, int y, int z) {
        for (int x = x0; x <= x1; x++)
            lab.gen(x, y, z, "create:belt[facing=east,slope=horizontal,casing=false,part=" + (x == x0 ? "start" : x == x1 ? "end" : "middle") + "]");
    }

    /**
     * Endless cobblestone, ground to gravel, washed to flint and nuggets, the nuggets mixed with the player's andesite.
     * Lava runs into the cell in front of the drill and meets water shut inside a stair, so neither ever spreads.
     */
    static final class Loop implements Check {
        final int length;
        final boolean full;
        int mid, worst;

        Loop(int length, boolean full) {
            this.length = length;
            this.full = full;
        }

        public void start(CradleLab lab) {
            lab.hold(-8, -8, 28, 10);
            for (int[] p : new int[][]{{-1, 0, 0}, {-2, 1, 0}, {-1, 1, -1}, {-1, 1, 1}, {0, 1, 1}, {1, 1, 1}, {1, 1, -1}, {2, 1, 0}}) lab.gen(p[0], p[1], p[2], "minecraft:deepslate_tiles");
            lab.gen(0, 1, -1, "create:mechanical_drill[facing=south]");
            spin(lab, 0, 1, -2, "south", 64);
            belt(lab, 0, 5, 0, 0);
            spin(lab, 0, 0, 1, "north", 16);
            lab.gen(1, 1, 0, "minecraft:deepslate_tile_stairs[facing=west,half=bottom,waterlogged=true]");
            lab.put(-1, 1, 0, "minecraft:lava");
            lab.gen(6, 0, 0, "create:millstone");
            lab.gen(6, 0, -1, "create:cogwheel[axis=y]");
            spin(lab, 6, -1, -1, "up", 64);
            lab.gen(6, -1, 0, "create:chute[facing=down]");
            belt(lab, 6, 19, -2, 0);
            spin(lab, 6, -2, 1, "north", 16);
            spin(lab, 7, -1, 0, "east", 128);
            lab.gen(8, -1, 0, "create:encased_fan[facing=east]");
            lab.gen(9, -1, 0, "create_connected:fan_splashing_catalyst");
            // Nuggets come off to the mixer; all the rest runs on to its own drawer.
            lab.gen(15, -1, 1, "create:basin[facing=south]");
            lab.gen(15, -1, 0, "create:brass_belt_funnel[facing=north,shape=pulling]");
            tag(lab, 15, -1, 0, t -> t.put("Filter", CradleLab.item("minecraft:iron_nugget", 1).save(lab.level.registryAccess())));
            lab.gen(15, 1, 1, "create:mechanical_mixer");
            lab.gen(16, 1, 1, "create:cogwheel[axis=y]");
            spin(lab, 16, 0, 1, "up", 64);
            lab.gen(14, -1, 1, "minecraft:hopper[facing=east]");
            lab.gen(14, 0, 1, "functionalstorage:oak_1");
            belt(lab, 15, 18, -2, 2);
            spin(lab, 15, -2, 3, "north", 16);
            lab.gen(18, -1, 2, "create:andesite_belt_funnel[facing=west,shape=retracted]");
            lab.gen(19, -1, 2, "functionalstorage:oak_1");
            lab.gen(19, -1, 0, "create:andesite_belt_funnel[facing=west,shape=retracted]");
            lab.gen(20, -1, 0, "functionalstorage:oak_1");
        }

        int alloy(CradleLab lab) { return lab.count(19, -1, 2, "create:andesite_alloy"); }

        int spilt(CradleLab lab) { return lab.loose(-8, -8, -8, 28, 6, 10); }

        @Nullable
        public String tick(CradleLab lab, int t) {
            if (t == 5) {
                for (int i = 0; i < 20; i++) lab.insert(14, 0, 1, null, CradleLab.item("minecraft:andesite", 64));
                if (full) {
                    for (int i = 0; i < 40; i++) lab.insert(19, -1, 2, null, CradleLab.item("create:andesite_alloy", 64));
                    for (int i = 0; i < 40; i++) lab.insert(20, -1, 0, null, CradleLab.item("minecraft:flint", 64));
                }
            }
            if (t % 200 == 0) worst = Math.max(worst, spilt(lab));
            if (t == length / 2) mid = alloy(lab);
            // A full store empties again half way: does the line pick itself up?
            if (full && t == length / 2) for (int[] d : new int[][]{{19, 2}, {20, 0}}) {
                var h = lab.items(d[0], -1, d[1], null);
                for (int n = 0; n < 40; n++) h.extractItem(0, 64, false);
            }
            if (full && t == length / 2 + 1) mid = alloy(lab);
            if (t < length) return null;
            int end = alloy(lab), late = end - mid;
            String s = String.format("%d alloy after %d min (%d in the second half), %d flint, most items lying about %d; stopped by stock %s", end, length / 1200, late,
                    lab.count(20, -1, 0, "minecraft:flint"), worst, full);
            return late > 0 && worst < 40 ? "PASS " + s : "FAIL " + s + "; millstone " + lab.count(6, 0, 0, null) + ", basin " + lab.tag(15, -1, 1).getCompound("InputItems");
        }
    }

    public static float speedOf(net.minecraft.world.level.block.entity.BlockEntity be) {
        return be.saveWithoutMetadata(be.getLevel().registryAccess()).getFloat("Speed");
    }

    // ---------------------------------------------------------------- S6: the Tunneler

    /** The real size of head on a plain frame, driving itself through deepslate on two axles. */
    static class Tunneler implements Check {
        /** The bore's centre over the floor: at 4 the wheels, eight apart, roll on the round hole's shoulders. Any higher and they meet rock. */
        static final int CY = 4;
        Object body;
        int woke, parked;
        double x0, y0, far, last = -99, stop;
        String note = "";

        public void start(CradleLab lab) {
            lab.hold(-24, -20, 100, 20);
            lab.fill(-12, -3, -10, 96, 16, 10, "minecraft:deepslate");
            // It stands in a bay of its own bore, as it does in the Deep Hall.
            for (int y = -6; y <= 6; y++) for (int z = -6; z <= 6; z++) if (y * y + z * z <= 6.3 * 6.3) lab.fill(-12, CY + y, z, 13, CY + y, z, "minecraft:air");
            // The frame: a floor, a spine up to the head, a back wall.
            lab.fill(-7, 2, -2, 8, 2, 2, "allclear:hull_plate");
            lab.fill(-7, 3, -2, -4, 5, 2, "minecraft:iron_block");   // the head is heavy: without this it lies down on its nose
            lab.fill(8, 3, 0, 8, CY - 1, 0, "allclear:hull_plate");
            lab.gen(0, 3, 0, "simulated:physics_assembler[face=floor,facing=east]");
            for (int x : new int[]{-5, 1, 7}) {
                lab.gen(x, 1, -3, "offroad:wheel_mount[facing=north]");
                lab.gen(x, 1, 3, "offroad:wheel_mount[facing=south]");
                for (int z = -2; z <= 2; z++) lab.gen(x, 1, z, z == 0 ? "create:cogwheel[axis=z]" : "create:shaft[axis=z]");
                lab.gen(x, 2, 0, "create:cogwheel[axis=z]");
                engine(lab, x, 2, -1, "south", 0);
                tag(lab, x, 2, -1, e -> e.putInt("BurnTime", 0));
                for (int z : new int[]{-3, 3}) tag(lab, x, 1, z, t -> t.put("CurrentStack", CradleLab.item("offroad:large_tire", 1).save(lab.level.registryAccess())));
            }
            // The head: a cross and a ring of cutters round the bearing, and the drum that must be there to catch the ore.
            lab.gen(9, CY, 0, "offroad:borehead_bearing[facing=east,axis_along_first=false]");
            // Each cutter asks 256 at this speed, and an engine gives 2048.
            for (int dy = -1; dy <= 4; dy++) {
                lab.gen(9, CY + dy, -1, "create:cogwheel[axis=z]");
                engine(lab, 9, CY + dy, -2, "south", dy & 1);
            }
            lab.fill(8, CY, -1, 8, CY, 1, "allclear:hull_plate");
            int cutters = 0;
            for (int y = -5; y <= 5; y++) for (int z = -5; z <= 5; z++) {
                double r = Math.sqrt(y * y + z * z);
                if (r > 5.4) continue;
                lab.gen(10, CY + y, z, Math.abs(y) == 2 && Math.abs(z) == 2 ? "minecraft:barrel" : "allclear:hull_plate_dark");
                // Cutters all over the face, every other block. Rings leave gaps between them, and four arms come round too seldom:
                // a block half cut heals before the next one gets to it, and one block left standing stops the frame.
                boolean cut = (y + z & 1) == 0;
                if (cut) {
                    lab.gen(11, CY + y, z, "offroad:rockcutting_wheel[facing=east,axis_along_first=" + (y != 0) + "]");
                    cutters++;
                }
            }
            // The head itself passes through rock, so nothing would hold the frame back while a layer is still being cut, and
            // the layer it missed then stops it for good. Two feelers beside the head rest on the rock until it is gone.
            lab.fill(8, CY, -5, 8, CY, 5, "allclear:hull_plate");
            // They run the whole length of it, half a block off the walls: with nothing to keep it straight it wanders until
            // its wheels slip off the shoulders of the bore, and it rolls over.
            for (int x : new int[]{-6, 8}) {
                lab.fill(x, CY, -5, x, CY, 5, "allclear:hull_plate");
                glue(lab, x, CY, -6, x, CY, 6);
            }
            for (int z : new int[]{-6, 6}) {
                lab.fill(-7, CY, z, 12, CY, z, "minecraft:chain[axis=x]");
                glue(lab, -7, CY, z, 12, CY, z);
            }
            note = cutters + " cutters";
            glue(lab, -7, 1, -3, 9, CY + 4, 3);
            glue(lab, 10, CY - 5, -5, 11, CY + 5, 5);
        }

        static void glue(CradleLab lab, int x0, int y0, int z0, int x1, int y1, int z1) {
            com.tmac2k.allclear.worldgen.Builder.live(lab.level, lab.box(-40, -40, -40, 99, 40, 40), lab.at, net.minecraft.world.level.block.Rotation.NONE).glue(x0, y0, z0, x1, y1, z1);
        }

        static void engine(CradleLab lab, int x, int y, int z, String facing, int turn) {
            lab.gen(x, y, z, "simulated:orange_portable_engine[facing=" + facing + ",lit=false]");
            tag(lab, x, y, z, t -> {
                t.putInt("ScrollValue", turn);
                t.putInt("BurnTime", 40_000);
            });
        }

        Object call(Object o, String m) throws ReflectiveOperationException { return com.tmac2k.allclear.skiff.SkiffPilot.call(o, m); }

        double coord(Object v, String axis) throws ReflectiveOperationException { return ((Number) v.getClass().getMethod(axis).invoke(v)).doubleValue(); }

        net.minecraft.world.phys.Vec3 head(CradleLab lab) throws ReflectiveOperationException {
            Object pose = call(body, "logicalPose");
            return (net.minecraft.world.phys.Vec3) pose.getClass().getMethod("transformPosition", net.minecraft.world.phys.Vec3.class).invoke(pose, bearing(lab).getBlockPos().getCenter());
        }

        /** Lights or puts out the engines on the axles. */
        void drive(CradleLab lab, boolean on) throws ReflectiveOperationException {
            Object b = call(call(body, "getPlot"), "getBoundingBox");
            for (var q : net.minecraft.core.BlockPos.betweenClosed((int) call(b, "minX"), (int) call(b, "minY"), (int) call(b, "minZ"), (int) call(b, "maxX"), (int) call(b, "maxY"), (int) call(b, "maxZ"))) {
                if (!BuiltInRegistries.BLOCK.getKey(lab.level.getBlockState(q).getBlock()).getPath().equals("orange_portable_engine") || q.getY() > bearing(lab).getBlockPos().getY() - 2) continue;
                var be = lab.level.getBlockEntity(q);
                var tag = be.saveWithoutMetadata(lab.level.registryAccess());
                tag.putInt("BurnTime", on ? 40_000 : 0);
                be.loadWithComponents(tag, lab.level.registryAccess());
            }
        }

        @Nullable net.minecraft.world.level.block.entity.BlockEntity bearing(CradleLab lab) throws ReflectiveOperationException {
            Object b = call(call(body, "getPlot"), "getBoundingBox");
            for (var q : net.minecraft.core.BlockPos.betweenClosed((int) call(b, "minX"), (int) call(b, "minY"), (int) call(b, "minZ"), (int) call(b, "maxX"), (int) call(b, "maxY"), (int) call(b, "maxZ")))
                if (BuiltInRegistries.BLOCK.getKey(lab.level.getBlockState(q).getBlock()).toString().equals("offroad:borehead_bearing")) return lab.level.getBlockEntity(q);
            return null;
        }

        /** What each engine and the head are doing, for when something stands still. */
        void parts(CradleLab lab, String when) throws ReflectiveOperationException {
            Iterable<net.minecraft.core.BlockPos> all;
            if (body == null) all = net.minecraft.core.BlockPos.betweenClosed(lab.p(-1, 0, -6), lab.p(12, 12, 6));
            else {
                Object b = call(call(body, "getPlot"), "getBoundingBox");
                all = net.minecraft.core.BlockPos.betweenClosed((int) call(b, "minX"), (int) call(b, "minY"), (int) call(b, "minZ"), (int) call(b, "maxX"), (int) call(b, "maxY"), (int) call(b, "maxZ"));
            }
            for (var q : all) {
                var s = lab.level.getBlockState(q);
                String n = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
                if (!n.contains("engine") && !n.contains("bearing") && !n.contains("wheel_mount")) continue;
                CradleLab.say("NOTE " + when + " " + s + " " + (lab.level.getBlockEntity(q) == null ? "nothing inside" : lab.level.getBlockEntity(q).saveWithoutMetadata(lab.level.registryAccess())) + " ticks " + lab.level.shouldTickBlocksAt(q));
            }
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 20) {
                int had = com.tmac2k.allclear.skiff.SkiffPilot.subLevels(lab.level).size();
                var be = lab.be(0, 3, 0);
                be.getClass().getMethod("assembleOrDisassemble").invoke(be);
                Object why = be.getClass().getMethod("getLastAssemblyException").invoke(be);
                var now = com.tmac2k.allclear.skiff.SkiffPilot.subLevels(lab.level);
                if (now.size() <= had) return "FAIL it did not come away: " + why;
                body = now.get(now.size() - 1);
                note += String.format(", mass %.0f", (double) call(call(body, "getMassTracker"), "getMass"));
            }
            // Its machinery sleeps until the place it now lives in has woken.
            if (t < 60) return null;
            if (woke == 0) {
                var b = bearing(lab);
                if (b == null) return "FAIL the head was left behind";
                if (com.tmac2k.allclear.cradle.CradleSpikes.speedOf(b) == 0) return t > 2000 ? "FAIL its engines never woke" : null;
                woke = t - 60;
            }
            t -= woke;
            // Where the head is, not the centre of mass: that jumps when the head starts to turn.
            var here = head(lab);
            double x = here.x, y = here.y;
            if (t == 60) {
                x0 = x;
                y0 = y;
                var b = bearing(lab);
                if (b == null) return "FAIL the head was left behind";
                b.getClass().getMethod("setAssembleNextTick", boolean.class).invoke(b, true);
            }
            if (t == 100) {
                var b = bearing(lab);
                var tag = b.saveWithoutMetadata(lab.level.registryAccess());
                note += ", head " + (tag.getBoolean("Running") ? "running" : "NOT running " + tag) + " at " + tag.getFloat("Speed") + " RPM, force " + tag.getCompound("Network").getFloat("Stress") + " of " + tag.getCompound("Network").getFloat("Capacity");
                if (!tag.getBoolean("Running")) return "FAIL " + note;
            }
            if (t == 400) drive(lab, true);
            if (t < 400) return null;
            far = x - x0;
            if (t % 2000 == 0) CradleLab.say(String.format("NOTE tunneler at %d s: moved %.1f, height %+.1f, turned %s", t / 20, far, y - y0, call(call(body, "logicalPose"), "orientation")));
            // Not a hair further in twenty seconds: say what it has cut and what the head says.
            if (t % 1200 == 0) {
                if (far - last < 0.2) {
                    var b = bearing(lab);
                    var tag = b.saveWithoutMetadata(lab.level.registryAccess());
                    CradleLab.say("NOTE head: stalled " + tag.getBoolean("Stalled") + ", turning " + tag.getFloat("RotationSpeed"));
                    int front = (int) Math.floor(x - lab.at.getX()) + 2;
                    for (int cut : new int[]{front - 1, front, front + 1, front + 2}) for (int v = 13; v >= -3; v--) {
                        StringBuilder row = new StringBuilder();
                        for (int z = -8; z <= 8; z++) row.append(lab.level.getBlockState(lab.p(cut, v, z)).isAir() ? '.' : '#');
                        CradleLab.say("NOTE x " + cut + " y " + String.format("%3d ", v) + row);
                    }
                    return String.format("FAIL jammed after %.1f blocks at %d s; ", far, t / 20) + note;
                }
                last = far;
            }
            if (far >= 50 && parked == 0) {
                drive(lab, false);
                parked = t;
            }
            // Parked: engines out, and it must stay where it is.
            if (parked != 0) {
                if (t == parked + 100) stop = x;
                if (t < parked + 700) return null;
                Files.writeString(Path.of("tunneler.txt"), String.valueOf(x - lab.at.getX()));
                return Math.abs(x - stop) < 0.3 ? String.format("PASS dug %.0f blocks in %d s, height %+.1f, parked and stayed; ", far, parked / 20, y - y0) + note
                        : String.format("FAIL dug %.0f blocks but rolls when parked, %.1f in 30 s", far, x - stop);
            }
            if (t > 32_000 || y - y0 < -8) return String.format("FAIL moved %.1f in %d s, height %+.1f; ", far, t / 20, y - y0) + note;
            return null;
        }
    }

    /** After a restart: still where it was parked, and it still digs. */
    static final class TunnelerAgain extends Tunneler {
        double was;

        public void start(CradleLab lab) {
            lab.hold(-24, -20, 100, 20);
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws Exception {
            if (t < 200) return null;
            if (t == 200) {
                was = Double.parseDouble(Files.readString(Path.of("tunneler.txt")));
                for (Object s : com.tmac2k.allclear.skiff.SkiffPilot.subLevels(lab.level)) {
                    body = s;
                    if (bearing(lab) != null) break;
                    body = null;
                }
                if (body == null) return "FAIL it is gone";
                double x = head(lab).x - lab.at.getX();
                if (Math.abs(x - was) > 0.5) return String.format("FAIL it was parked at %.1f and is at %.1f", was, x);
                drive(lab, true);
            }
            double x = head(lab).x - lab.at.getX();
            if (x - was > 4) return String.format("PASS stood where it was parked, and dug on %.1f blocks", x - was);
            return t > 6000 ? String.format("FAIL only %.1f blocks further; head %s", x - was, bearing(lab).saveWithoutMetadata(lab.level.registryAccess()).getBoolean("Running")) : null;
        }
    }

    // ---------------------------------------------------------------- S8, S9: the whole lab running

    /** Everything that turns in the finished lab at once, and more of it: four lanes, eight lines, three sets of wheels, the reactor, ten lifts, the Tunneler at work. */
    static class Works {
        final java.util.List<Check> all = new java.util.ArrayList<>();
        final java.util.List<CradleLab> at = new java.util.ArrayList<>();

        void add(CradleLab lab, int dx, int dz, Check c) {
            CradleLab sub = lab.beside(dx, dz);
            c.start(sub);
            all.add(c);
            at.add(sub);
        }

        void start(CradleLab lab, boolean tunneler) {
            for (int i = 0; i < 4; i++) add(lab, 0, i * 6, new Belts());
            for (int i = 0; i < 8; i++) add(lab, i % 4 * 36, 40 + i / 4 * 20, new Loop(1 << 30, false));
            for (int i = 0; i < 3; i++) add(lab, 160, i * 24, new Wheels());
            for (int i = 0; i < 10; i++) add(lab, i * 14, -30, new Lift(30));
            add(lab, 0, 90, new Reactor());
            if (tunneler) add(lab, 60, 110, new Tunneler());
        }

        /** Keeps the lifts riding and the machines fed. What a single check says no longer matters, only that nothing breaks. */
        void tick(int t) throws Exception {
            for (int i = 0; i < all.size(); i++) {
                Check c = all.get(i);
                if (c instanceof Lift l) {
                    if (t == 40 || t == 60) l.tick(at.get(i), t);
                    else if (t > 60 && t % 700 == 0) l.call(at.get(i), t / 700 % 2 == 0 ? 3 : 3 - l.depth);
                } else if (c instanceof Loop || c instanceof Tunneler) c.tick(at.get(i), t);
            }
        }
    }

    /** Real speed, a minute of it once everything has settled. */
    static final class Load implements Check {
        final Works works = new Works();
        final java.util.List<Double> ticks = new java.util.ArrayList<>();
        double idle;
        long last;

        public void start(CradleLab lab) {
            idle = lab.mspt();
            works.start(lab, true);
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws Exception {
            works.tick(t);
            if (t > 700) {
                long[] times = lab.level.getServer().getTickTimesNanos();
                ticks.add(times[(lab.level.getServer().getTickCount() + 99) % 100] / 1e6);
            }
            if (t < 1900) return null;
            var sorted = ticks.stream().sorted().toList();
            double mean = ticks.stream().mapToDouble(x -> x).average().orElse(0), p95 = sorted.get(sorted.size() * 95 / 100), top = sorted.get(sorted.size() - 1);
            String s = String.format("%.1f ms a tick on average over %d ticks, 95 in 100 under %.1f, worst %.1f; %.1f before anything was built", mean, ticks.size(), p95, top, idle);
            return mean < 40 && p95 < 40 ? "PASS " + s : "FAIL " + s;
        }
    }

    /** Two nights with everything running and nobody there. */
    static final class Attack implements Check {
        final Works works = new Works();

        public void start(CradleLab lab) {
            works.start(lab, false);
            com.tmac2k.allclear.world.AllClearState.get(lab.level).setChapter(4);
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws Exception {
            works.tick(t);
            if (t < 48_000) return null;
            int packs = lab.level.getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, new net.minecraft.world.phys.AABB(lab.at).inflate(260)).size();
            StringBuilder s = new StringBuilder(packs + " Restless near it after two nights with nobody there");
            // And what a player standing in it would be charged.
            for (int[] p : new int[][]{{70, 10}, {70, 50}, {165, 24}}) {
                var scan = com.tmac2k.allclear.story.MachineNoise.scan(lab.level, lab.p(p[0], 0, p[1]), 0, false);
                s.append(String.format("; standing at %d, %d: noise %.0f, %d heat a minute", p[0], p[1], scan.weight(), scan.heat()));
            }
            s.append("; a pack comes at ").append(com.tmac2k.allclear.story.Noise.heatPack(lab.level));
            return packs == 0 ? "PASS " + s : "FAIL " + s;
        }
    }
}

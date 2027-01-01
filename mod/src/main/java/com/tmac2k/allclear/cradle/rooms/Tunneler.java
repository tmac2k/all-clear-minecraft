package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.cradle.CradleLab;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpikes;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.skiff.SkiffPilot;
import com.tmac2k.allclear.test.CradleViews;
import com.tmac2k.allclear.worldgen.Builder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The big drilling machine in the Deep Hall (M1), "Dumpling". The working parts are the proven recipe of
 * {@code CradleSpikes.Tunneler}, block for block, written in its own coordinates (u forward, v up, w sideways) and turned
 * so that the nose points north: lab = (170 + w, -40 + v, 108 - u). The body round them is only for the eye.
 *
 * <p>The room's file must say {@code SPEC.whole("dumpling", Tunneler.area(), Tunneler::draw)} and
 * {@code SPEC.then(Tunneler.SWITCH, Tunneler::turned)}.
 */
public final class Tunneler {
    private Tunneler() {}

    /** The cabin lever's switch. */
    public static final String SWITCH = "M1:dumpling";
    /** Her lever, where she is parked. */
    public static final BlockPos LEVER = new BlockPos(169, -34, 112);
    /** A quarter of an hour in each engine, once. After that somebody feeds them. */
    private static final int FUEL = 18_000;
    private static final String FUEL_KEY = "DumplingFuel", COAL_KEY = "DumplingCoal";
    /** Where the recipe's (0, 0, 0) is in the lab. */
    private static final int X = 170, Y = -40, Z = 108;
    /** The bore's middle over the recipe's floor. */
    private static final int CY = 4;

    /** All it touches, glue and all. */
    public static CradlePlan.Box area() { return new CradlePlan.Box(164, -41, 96, 176, -31, 116); }

    // ---------------------------------------------------------------- drawing

    private static BlockPos lab(int u, int v, int w) { return new BlockPos(X + w, Y + v, Z - u); }

    /** The parked machine. Plain blocks until somebody starts it. */
    public static void draw(Builder b) { draw(b, true); }

    private static void draw(Builder b, boolean dressed) {
        Kit k = Kit.at(b, X, Y, Z, Direction.EAST);
        // Engines turn by where they face: on a site that looks west or north, the other way about.
        Direction faces = b.face(Direction.EAST);
        int flip = faces == Direction.WEST || faces == Direction.NORTH ? 1 : 0;
        if (dressed) body(k);
        // A body on her back: the springs stiffer by as much, or she sits down on them and cannot pull.
        parts(b, k, flip, 10);
        if (dressed && SKIN) {
            skin(b, k);
            glue(b, -8, 3, -2, -8, 5, 2);
        }
        // The recipe's own glue, then one more box for what of the body stands outside it.
        glue(b, -7, 1, -3, 9, CY + 4, 3);
        // The head's, row by row inside its round: a square box would take the hall's floor from under its corners.
        for (int v = -5; v <= 5; v++) {
            glue(b, 10, CY + v, -disc(v), 11, CY + v, disc(v));
            if (v < 5) glue(b, 10, CY + v, -Math.min(disc(v), disc(v + 1)), 11, CY + v + 1, Math.min(disc(v), disc(v + 1)));
        }
        for (int u : new int[]{-6, 8}) glue(b, u, CY, -6, u, CY, 6);
        for (int w : new int[]{-6, 6}) glue(b, -7, CY, w, 12, CY, w);
        // Row by row inside the round of the bore, so that no rock of it is ever taken along; then each row to the next.
        if (dressed) for (int v = 3; v <= CY + 4; v++) {
            glue(b, -7, v, -across(v), 9, v, across(v));
            if (v < CY + 4) glue(b, -7, v, -across(v + 1), 9, v + 1, across(v + 1));
        }
    }

    /** What makes her look the part, all of it feather light: white flanks with an orange stripe, her tail, and the ring round the head. */
    private static void skin(Builder b, Kit k) {
        // Broad white panels between the hoops, thin and set inward, a window left by the ore drawers.
        for (int u = -1; u <= 8; u++) for (int v = 3; v <= 5; v++) for (int w : new int[]{-4, 4}) {
            if (u == 4 || u == 3 && v < 5 || u == 8 && v == CY) continue;        // u 8: the beam that carries the side chains
            k.set(u, v, w, (v == CY ? STRIPE : PANEL) + (w < 0 ? "[facing=north]" : "[facing=south]"));
        }
        // The tail, as it is seen from the lift: a chevron over the counterweight, a lamp each side, her name.
        for (int v = 3; v <= 5; v++) for (int w = -2; w <= 2; w++)
            k.set(-8, v, w, (Math.floorMod(v + Math.abs(w), 4) < 2 ? STRIPE : PANEL) + "[facing=west]");
        for (int w : new int[]{-2, 2}) k.set(-8, 5, w, "allclear:light_strip_orange[facing=west,across=false]");
        Lights.sign(k.to(-8, 4, 0).turned(Rotation.CLOCKWISE_90), "/DUMPLING/No. 1");
    }

    /** Half the width of the head at a height over its middle. */
    private static int disc(int v) { return (int) Math.sqrt(5.4 * 5.4 - v * v); }

    /** Half the width of the body at a height: a whole cell inside the round of the bore (6.3), sideways and up, or it wedges. */
    private static int across(int v) { return v <= CY + 2 ? 4 : v == CY + 3 ? 3 : 2; }

    private static void glue(Builder b, int u0, int v0, int w0, int u1, int v1, int w1) {
        BlockPos p = lab(u0, v0, w0), q = lab(u1, v1, w1);
        b.glue(p.getX(), p.getY(), p.getZ(), q.getX(), q.getY(), q.getZ());
    }

    /** Every working part, exactly as the recipe has it and in the recipe's order. */
    private static void parts(Builder b, Kit k, int flip, int springs) {
        k.fill(-7, 2, -2, 8, 2, 2, "allclear:hull_plate");
        k.fill(-7, 3, -2, -4, 5, 2, "minecraft:iron_block");
        k.fill(8, 3, 0, 8, CY - 1, 0, "allclear:hull_plate");
        k.set(0, 3, 0, "simulated:physics_assembler[face=floor,facing=east]");
        var tire = Kit.item("offroad:large_tire");
        for (int u : new int[]{-5, 1, 7}) {
            k.set(u, 1, -3, "offroad:wheel_mount[facing=north]");
            k.set(u, 1, 3, "offroad:wheel_mount[facing=south]");
            for (int w = -2; w <= 2; w++) k.set(u, 1, w, w == 0 ? "create:cogwheel[axis=z]" : "create:shaft[axis=z]");
            k.set(u, 2, 0, "create:cogwheel[axis=z]");
            engine(k, u, 2, -1, flip);
            for (int w : new int[]{-3, 3}) k.data(u, 1, w, t -> {
                t.put("CurrentStack", tire.save(b.level().registryAccess()));
                t.putInt("ScrollValue", springs);
            });
        }
        k.set(9, CY, 0, "offroad:borehead_bearing[facing=east,axis_along_first=false]");
        for (int dv = -1; dv <= 4; dv++) {
            k.set(9, CY + dv, -1, "create:cogwheel[axis=z]");
            engine(k, 9, CY + dv, -2, (dv & 1) ^ flip);
        }
        k.fill(8, CY, -1, 8, CY, 1, "allclear:hull_plate");
        for (int v = -5; v <= 5; v++) for (int w = -5; w <= 5; w++) {
            if (Math.sqrt(v * v + w * w) > 5.4) continue;
            k.set(10, CY + v, w, Math.abs(v) == 2 && Math.abs(w) == 2 ? "minecraft:barrel" : Math.sqrt(v * v + w * w) <= 4.4 ? "allclear:hull_plate_dark" : (v + w & 1) == 0 ? ORANGE : "allclear:hull_plate");   // a toothed rim
            if ((v + w & 1) == 0) k.set(11, CY + v, w, "offroad:rockcutting_wheel[facing=east,axis_along_first=" + (v != 0) + "]");
        }
        k.fill(8, CY, -5, 8, CY, 5, "allclear:hull_plate");
        for (int u : new int[]{-6, 8}) k.fill(u, CY, -5, u, CY, 5, "allclear:hull_plate");
        for (int w : new int[]{-6, 6}) k.fill(-7, CY, w, 12, CY, w, "minecraft:chain[axis=x]");
    }

    /** Cold, with its first quarter hour put by for the start. */
    private static void engine(Kit k, int u, int v, int w, int turn) {
        k.set(u, v, w, "simulated:orange_portable_engine[facing=south,lit=false]");
        k.data(u, v, w, t -> {
            t.putInt("ScrollValue", turn);
            t.putInt("BurnTime", 0);
            CompoundTag own = t.getCompound("NeoForgeData");
            own.putInt(FUEL_KEY, FUEL);
            t.put("NeoForgeData", own);
        });
    }

    /** The white skin and tail. */
    private static final boolean SKIN = true;
    private static final String PANEL = "allclear:hull_panel", STRIPE = "allclear:hull_panel_orange";
    private static final String PLATE = "allclear:hull_plate", ORANGE = "allclear:hull_plate_orange",
            WHITE = "allclear:hull_plate_slab[type=bottom]", DARK = "allclear:hull_plate_dark_slab[type=bottom]",
            LAMP = "allclear:light_strip_warm_white[facing=south,across=true]",
            GLOW = "allclear:light_strip_orange[facing=south,across=true]", BARS = "minecraft:iron_bars";

    /** The hull's bands, what you see between them, and the driver's cabin on the counterweight. Alike left and right. */
    private static void body(Kit k) {
        // Four hoops over the top half, open between.
        for (int u : new int[]{-7, -2, 4, 9}) for (int v = 3; v <= CY + 4; v++) for (int w = -across(v); w <= across(v); w++) {
            // Only the rim: the ends of each row, and what the row above does not cover.
            if (v < CY + 4 && Math.abs(w) < across(v) && Math.abs(w) < across(v + 1)) continue;
            // Solid orange, so that her outline is clear.
            k.set(u, v, w, ORANGE);
        }
        // Stringers between the hoops, and the spine with its lamps.
        for (int u = -6; u <= 8; u++) {
            if (u == -2 || u == 4) continue;
            for (int w : new int[]{-2, 2}) k.set(u, CY + 4, w, WHITE);
            for (int w : new int[]{-4, 4}) k.set(u, CY + 2, w, WHITE);
            k.set(u, CY + 4, 0, u == 0 ? LAMP : WHITE);
        }
        for (int u : new int[]{-2, 4}) for (int w : new int[]{-4, 4}) k.set(u, CY + 1, w, GLOW.replace("facing=south", "facing=down"));
        // The engines' chimneys: two pairs up from the floor engines.
        for (int u : new int[]{1, 7}) for (int w : new int[]{-1, 1}) {
            k.fill(u, 3, w, u, CY + 1, w, BARS);
            k.set(u, CY + 2, w, "minecraft:iron_trapdoor[half=bottom]");
        }
        // The ore's way back from the head: a belt that stands still, lumps on it.
        for (int u = 2; u <= 6; u++) k.set(u, 3, 0, u % 2 == 0 ? "allclear:hull_plate_grimy_slab[type=bottom]" : DARK);
        // Drawers of ore amidships, fronts out.
        for (int u : new int[]{3}) {
            String what = u == 2 ? "allclear:raw_cradlium*12" : "minecraft:raw_iron*32";
            Works.drawer(k.to(u, 3, 2), 1, false, what);
            Works.drawer(k.to(u, 3, -2).turned(Rotation.CLOCKWISE_180), 1, false, what);
        }
        cabin(k);
        // Her name, on both flanks of the counterweight.
        for (int u : new int[]{-5}) {
            String text = "/DUMPLING/No. 1";
            Lights.sign(k.to(u, 5, 3), text);
            Lights.sign(k.to(u, 5, -3).turned(Rotation.CLOCKWISE_180), text);
        }
    }

    private static void cabin(Kit k) {
        k.fill(-3, 5, -2, -3, 5, 2, "allclear:hull_plate_dark_slab[type=top]");
        // The back wall and its window; the front wall, its window, and the header the ceiling's note hangs on.
        for (int w = -2; w <= 2; w++) {
            boolean pane = Math.abs(w) < 2;
            k.set(-7, 6, w, ORANGE);
            k.set(-7, 7, w, pane ? "minecraft:glass_pane" : ORANGE);
            k.set(-2, 6, w, pane ? "minecraft:glass_pane" : PLATE);
            k.set(-2, 7, w, pane ? ORANGE : PLATE);
            for (int u = -7; u <= -2; u++) k.set(u, CY + 4, w, u == -5 && w == 0 ? LAMP : u == -7 || u == -2 ? ORANGE : WHITE);
        }
        for (int u = -6; u <= -3; u++) for (int w : new int[]{-2, 2}) if (u != -4 || w != -2) k.set(u, 6, w, BARS);
        k.set(-6, 6, 0, "create:orange_seat");
        k.set(-6, 6, 1, "create:orange_seat");
        k.set(-6, 7, 1, "allclear:crew_helmet[facing=east]");
        k.set(-4, 6, -1, "minecraft:lever[face=floor,facing=east,powered=false]").works(-4, 6, -1, SWITCH, CradleControls.How.FLIP);
        k.set(-3, 6, -2, "create:speedometer[facing=west]");
        k.set(-3, 6, 2, "create:stressometer[facing=west]");
        String[] note = {"YOU ARE IN MY/SEAT. GOOD./SOMEONE SHOULD/BE.", "SHE PULLS LEFT./TALK TO HER ON/THE LONG ONES./SEFA", "COAL GOES IN/HER ENGINES./LEVER FIRST./SEFA"};
        for (int i = 0; i < 3; i++) {
            int w = i == 2 ? -1 : i;
            k.set(-3, 7, w, "farmersdelight:canvas_wall_sign[facing=west]|minecraft:birch_wall_sign[facing=west]").write(-3, 7, w, note[i], DyeColor.BLACK, false);
        }
        // Up the left flank to the gap in the rail.
        k.fill(-4, 3, -3, -4, 5, -3, "create:andesite_ladder[facing=north]|minecraft:ladder[facing=north]");
    }

    // ---------------------------------------------------------------- driving

    /**
     * When the head goes round it takes a hundred and forty blocks out of her at once, and now and then Sable then
     * believes what is left has come in two: the bearing goes off in a body of its own and she is wrecked. So for
     * those two seconds her removed blocks are only struck off Sable's map, and no parting is looked for.
     */
    private static final class Held extends it.unimi.dsi.fastutil.objects.ObjectArrayList<BlockPos> {
        private final Object map;
        private final java.lang.reflect.Field field;
        private final Object was;

        private Held(Object map) throws ReflectiveOperationException {
            this.map = map;
            field = map.getClass().getDeclaredField("removed");
            field.setAccessible(true);
            was = field.get(map);
            field.set(map, this);
        }

        @Override
        public boolean add(BlockPos p) {
            try {
                var strike = map.getClass().getDeclaredMethod("heatMapRemove", BlockPos.class);
                strike.setAccessible(true);
                strike.invoke(map, p);
            } catch (ReflectiveOperationException e) {
                AllClear.LOGGER.error("Dumpling's map", e);
            }
            return true;
        }

        void release() {
            try {
                field.set(map, was);
            } catch (ReflectiveOperationException e) {
                AllClear.LOGGER.error("Dumpling's map", e);
            }
        }
    }

    private static final class Job {
        final ServerLevel level;
        final Object sub;
        int t, spun = -1;
        Held held;

        void release() {
            if (held != null) held.release();
            held = null;
        }

        Job(ServerLevel level, Object sub) {
            this.level = level;
            this.sub = sub;
        }
    }

    private static final List<Job> JOBS = new ArrayList<>();
    private static boolean listening;

    /** What the cabin lever does. */
    public static void turned(ServerLevel level, BlockPos at, boolean on, @Nullable ServerPlayer p) {
        if (!on) {
            stop(level, at, p);
            return;
        }
        BlockPos assembler = null;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-8, -5, -8), at.offset(8, 2, 8)))
            if (id(level, q).equals("simulated:physics_assembler") && (assembler == null || q.distSqr(at) < assembler.distSqr(at))) assembler = q.immutable();
        if (assembler != null) start(level, assembler, p);
    }

    /** Lets it come away if it is still standing, lights the head's engines, and in their own time the head and the wheels. */
    public static void start(ServerLevel level, BlockPos assembler, @Nullable ServerPlayer p) {
        try {
            Object sub = holding(level, assembler);
            if (sub == null) {
                var had = new ArrayList<Object>(SkiffPilot.subLevels(level));
                BlockEntity be = level.getBlockEntity(assembler);
                if (be == null) return;
                be.getClass().getMethod("assembleOrDisassemble").invoke(be);
                sub = newest(level, had);
                if (sub == null) {
                    Object why = be.getClass().getMethod("getLastAssemblyException").invoke(be);
                    AllClear.LOGGER.warn("Dumpling did not come away: {}", why);
                    say(p, "Something is holding her. Clear the space around the machine.");
                    return;
                }
                // The lever has moved with her: it is still the switch.
                for (BlockPos q : inside(sub)) if (id(level, q).equals("minecraft:lever")) CradleControls.bind(level, q.immutable(), SWITCH, CradleControls.How.FLIP);
            }
            Object body = sub;
            JOBS.removeIf(j -> {
                if (j.sub == body) j.release();
                return j.sub == body;
            });
            BlockEntity bearing = bearing(level, sub);
            if (bearing == null) return;
            boolean any = false;
            for (BlockEntity e : engines(level, sub)) if (head(e, bearing)) {
                light(level, e);
                any |= burning(level, e) > 0 || !coal(e).isEmpty();
            }
            if (!any) say(p, "Her engines are empty. Put coal in them.");
            JOBS.add(new Job(level, sub));
            listen();
        } catch (ReflectiveOperationException e) {
            AllClear.LOGGER.error("Dumpling could not be started", e);
        }
    }

    /** Engines out, and she parks. The fuel and any coal in them are kept for the next start. {@code at} is any block of hers. */
    public static void stop(ServerLevel level, BlockPos at, @Nullable ServerPlayer p) {
        try {
            Object sub = holding(level, at);
            if (sub == null) return;
            JOBS.removeIf(j -> {
                if (j.sub == sub) j.release();
                return j.sub == sub;
            });
            for (BlockEntity e : engines(level, sub)) douse(level, e);
        } catch (ReflectiveOperationException e) {
            AllClear.LOGGER.error("Dumpling could not be stopped", e);
        }
    }

    private static void say(@Nullable ServerPlayer p, String text) {
        if (p != null) p.displayClientMessage(Component.literal(text), true);
    }

    private static void listen() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> JOBS.removeIf(Tunneler::step));
    }

    /** The head first; seventeen seconds later the wheels. True when there is no more to do. */
    private static boolean step(Job j) {
        try {
            j.t++;
            BlockEntity bearing = bearing(j.level, j.sub);
            if (bearing == null) return j.t > 2400;
            if (j.spun < 0) {
                // Her machinery sleeps until the place it now lives in has woken.
                if (j.t < 40 || CradleSpikes.speedOf(bearing) == 0) return j.t > 2400 && !CradleControls.on(j.level, SWITCH);   // empty engines: as long as it takes to bring coal
                j.spun = j.t;
                if (!bearing.saveWithoutMetadata(j.level.registryAccess()).getBoolean("Running")) {
                    j.held = new Held(SkiffPilot.call(j.sub, "getHeatMapManager"));
                    bearing.getClass().getMethod("setAssembleNextTick", boolean.class).invoke(bearing, true);
                }
                return false;
            }
            if (j.t == j.spun + 40) j.release();
            if (j.t < j.spun + 340) return false;
            for (BlockEntity e : engines(j.level, j.sub)) if (!head(e, bearing)) light(j.level, e);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            AllClear.LOGGER.error("Dumpling's start broke off", e);
            return true;
        }
    }

    private static boolean head(BlockEntity engine, BlockEntity bearing) { return engine.getBlockPos().getY() > bearing.getBlockPos().getY() - 2; }

    private static Object slot(BlockEntity engine) throws ReflectiveOperationException {
        Object inventory = engine.getClass().getField("inventory").get(engine);
        var f = inventory.getClass().getField("slot");
        f.setAccessible(true);
        return f.get(inventory);
    }

    private static ItemStack coal(BlockEntity engine) throws ReflectiveOperationException { return (ItemStack) SkiffPilot.call(slot(engine), "getStack"); }

    private static void coal(BlockEntity engine, ItemStack stack) throws ReflectiveOperationException {
        Object slot = slot(engine);
        var m = java.util.Arrays.stream(slot.getClass().getMethods()).filter(x -> x.getName().equals("setStack") && x.getParameterCount() == 1).findFirst().orElseThrow(NoSuchMethodException::new);
        m.setAccessible(true);
        m.invoke(slot, stack);
        engine.setChanged();
    }

    private static int burning(ServerLevel level, BlockEntity engine) { return engine.saveWithoutMetadata(level.registryAccess()).getInt("BurnTime"); }

    private static void burn(ServerLevel level, BlockEntity engine, int ticks) {
        var tag = engine.saveWithoutMetadata(level.registryAccess());
        tag.putInt("BurnTime", ticks);
        engine.loadWithComponents(tag, level.registryAccess());
        engine.setChanged();
    }

    private static void light(ServerLevel level, BlockEntity engine) throws ReflectiveOperationException {
        CompoundTag own = engine.getPersistentData();
        if (own.contains(COAL_KEY) && coal(engine).isEmpty()) {
            coal(engine, ItemStack.parseOptional(level.registryAccess(), own.getCompound(COAL_KEY)));
            own.remove(COAL_KEY);
        }
        int kept = own.getInt(FUEL_KEY);
        own.remove(FUEL_KEY);
        if (kept > 0) burn(level, engine, burning(level, engine) + kept);
    }

    private static void douse(ServerLevel level, BlockEntity engine) throws ReflectiveOperationException {
        CompoundTag own = engine.getPersistentData();
        int left = burning(level, engine);
        if (left > 0) own.putInt(FUEL_KEY, own.getInt(FUEL_KEY) + left);
        ItemStack in = coal(engine);
        // Coal left in an engine would light it again at once.
        if (!in.isEmpty() && !own.contains(COAL_KEY)) {
            own.put(COAL_KEY, in.save(level.registryAccess()));
            coal(engine, ItemStack.EMPTY);
        }
        burn(level, engine, 0);
    }

    // ---------------------------------------------------------------- finding her again

    private static String id(ServerLevel level, BlockPos p) { return BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).toString(); }

    private static Iterable<BlockPos> inside(Object sub) throws ReflectiveOperationException {
        Object b = SkiffPilot.call(SkiffPilot.call(sub, "getPlot"), "getBoundingBox");
        return BlockPos.betweenClosed(num(b, "minX"), num(b, "minY"), num(b, "minZ"), num(b, "maxX"), num(b, "maxY"), num(b, "maxZ"));
    }

    private static int num(Object o, String m) throws ReflectiveOperationException { return ((Number) SkiffPilot.call(o, m)).intValue(); }

    /** The body that was not there before. (The list is not in order of making.) */
    @Nullable
    private static Object newest(ServerLevel level, List<Object> had) throws ReflectiveOperationException {
        for (Object s : SkiffPilot.subLevels(level)) if (!had.contains(s)) return s;
        return null;
    }

    /** The machine's body that holds this spot, if it has come away. */
    @Nullable
    private static Object holding(ServerLevel level, BlockPos p) throws ReflectiveOperationException {
        for (Object s : SkiffPilot.subLevels(level)) {
            Object b = SkiffPilot.call(SkiffPilot.call(s, "getPlot"), "getBoundingBox");
            if (p.getX() >= num(b, "minX") && p.getX() <= num(b, "maxX") && p.getY() >= num(b, "minY") && p.getY() <= num(b, "maxY")
                    && p.getZ() >= num(b, "minZ") && p.getZ() <= num(b, "maxZ")) return s;
        }
        return null;
    }

    @Nullable
    private static BlockEntity bearing(ServerLevel level, Object sub) throws ReflectiveOperationException {
        for (BlockPos q : inside(sub)) if (id(level, q).equals("offroad:borehead_bearing")) return level.getBlockEntity(q);
        return null;
    }

    private static List<BlockEntity> engines(ServerLevel level, Object sub) throws ReflectiveOperationException {
        List<BlockEntity> out = new ArrayList<>();
        for (BlockPos q : inside(sub)) if (id(level, q).equals("simulated:orange_portable_engine") && level.getBlockEntity(q) != null) out.add(level.getBlockEntity(q));
        return out;
    }

    // ---------------------------------------------------------------- checks

    /** Lab checks, by name. */
    public static void checks(Map<String, Supplier<CradleLab.Check>> to) {
        to.put("dumpling-parked", Parked::new);
        to.put("dumpling-hall", Hall::new);
        to.put("dumpling", () -> new Drive(Rotation.NONE, 20));
        to.put("dumpling-far", () -> new Drive(Rotation.NONE, 60));
    }

    /** A stand-in for the Deep Hall: the half-pipe trench, the floor over it, and rock to the north with the bore begun. */
    private abstract static class Bay implements CradleLab.Check {
        final Rotation site;
        CradleLab lab;
        BlockPos origin;
        final List<ChunkPos> held = new ArrayList<>();

        Bay(Rotation site) { this.site = site; }

        BlockPos at(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(site)); }

        @Override
        public void start(CradleLab lab) {
            this.lab = lab;
            origin = lab.at.atY(0).offset(new BlockPos(-160, 0, -96).rotate(site));
            BlockPos a = at(110, 0, 10).subtract(lab.at), b = at(230, 0, 140).subtract(lab.at);
            int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX()), z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
            lab.hold(x0, z0, x1, z1);
            for (int cx = lab.at.getX() + x0 >> 4; cx <= lab.at.getX() + x1 >> 4; cx++)
                for (int cz = lab.at.getZ() + z0 >> 4; cz <= lab.at.getZ() + z1 >> 4; cz++) held.add(new ChunkPos(cx, cz));
        }

        Builder builder(BlockPos from) {
            return Builder.live(lab.level, BoundingBox.fromCorners(new BlockPos(from.getX() - 300, -63, from.getZ() - 300), new BlockPos(from.getX() + 300, 100, from.getZ() + 300)), from, site);
        }

        /** The hall, moved {@code dx} to the side. */
        void hall(int dx) {
            fill(156 + dx, -46, 66, 184 + dx, -24, 130, "minecraft:deepslate");
            fill(157 + dx, -40, 96, 183 + dx, -27, 128, "minecraft:air");
            for (int x = 158; x <= 182; x += 6) for (int z = 97; z <= 127; z += 6) if (x != 170) fill(x + dx, -26, z, x + dx, -26, z, "minecraft:ochre_froglight");
            for (int x = 163; x <= 177; x++) for (int y = -43; y <= -29; y++)
                if (Math.hypot(x - 170, y + 36) <= 6.3) fill(x + dx, y, 92, x + dx, y, 124, "minecraft:air");
        }

        void fill(int x0, int y0, int z0, int x1, int y1, int z1, String spec) {
            BlockState s = CradleLab.state(spec);
            for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++)
                lab.level.setBlock(at(x, y, z), s, 2 | 16 | 32);
        }

        /** A clean start: every switch off. */
        void quiet() {
            CradleControls.hears(SWITCH, Tunneler::turned);
            CradleControls.turn(lab.level, SWITCH, false, BlockPos.ZERO, null);
        }

        String done(String answer) {
            for (ChunkPos c : held) lab.level.setChunkForced(c.x, c.z, false);
            return answer;
        }

        /** A bare-handed right click, wherever in the world that block is now. */
        void click(BlockPos p) {
            BlockPos r = p.subtract(lab.at);
            lab.use(r.getX(), r.getY(), r.getZ(), Direction.UP);
        }
    }

    /** Drawn, stands, looked at; then let loose once to weigh it, beside the bare recipe. */
    private static final class Parked extends Bay {
        private static final int BARE = 40;
        private final Map<BlockPos, BlockState> drawn = new LinkedHashMap<>();
        private final List<String> bad = new ArrayList<>();

        Parked() { super(Rotation.NONE); }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 1) {
                quiet();
                hall(0);
                hall(BARE);
                Tunneler.draw(builder(origin));
                Tunneler.draw(builder(origin.offset(BARE, 0, 0)), false);
            }
            if (t == 2) for (BlockPos q : BlockPos.betweenClosed(at(163, -43, 95), at(177, -29, 118))) {
                BlockState s = lab.level.getBlockState(q);
                if (!s.isAir() && !s.is(net.minecraft.world.level.block.Blocks.DEEPSLATE)) drawn.put(q.immutable(), s);
            }
            if (t < 202) return null;
            int gone = 0, off = 0;
            for (var e : drawn.entrySet()) {
                BlockState s = lab.level.getBlockState(e.getKey());
                if (s.getBlock() != e.getValue().getBlock() && gone++ < 10) CradleLab.say("NOTE gone from " + e.getKey().subtract(origin).toShortString() + ": " + e.getValue());
                if (!s.isAir() && !s.canSurvive(lab.level, e.getKey()) && off++ < 10) CradleLab.say("NOTE will fall off at " + e.getKey().subtract(origin).toShortString() + ": " + s);
            }
            int loose = lab.level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(at(156, -46, 90), at(184, -24, 130))).size();
            if (gone > 0) bad.add(gone + " blocks gone");
            if (off > 0) bad.add(off + " blocks will fall off");
            if (loose > 0) bad.add(loose + " items lying about");
            if (!Kit.MISSING.isEmpty()) bad.add("missing " + Kit.MISSING);
            if (!Kit.WRONG.isEmpty()) bad.add("wrong " + Kit.WRONG);
            CradleViews.draw(lab.level, "dumpling", at(160, -42, 94), at(180, -28, 119), Path.of("views"));
            CradleViews.eyes(lab.level, "dumpling", at(157, -40, 96), at(183, -27, 128), List.of(
                    new CradleViews.Eye("1-front-left", at(159, -40, 96), at(170, -36, 108)),
                    new CradleViews.Eye("2-side", at(182, -40, 108), at(170, -36, 107)),
                    new CradleViews.Eye("3-cabin", at(170, -34, 113), at(170, -33, 109)),
                    new CradleViews.Eye("4-back-left", at(160, -40, 125), at(170, -36, 110))), Path.of("views"));
            String full = weigh(0), bare = weigh(BARE);
            return done((bad.isEmpty() ? "PASS " : "FAIL " + bad + "; ") + drawn.size() + " blocks drawn; dressed " + full + "; bare recipe " + bare);
        }

        /** Assembles it, says its mass and where its weight lies, and what stayed behind. */
        private String weigh(int dx) throws Exception {
            var be = lab.level.getBlockEntity(at(170 + dx, -37, 108));
            var had = new ArrayList<Object>(SkiffPilot.subLevels(lab.level));
            be.getClass().getMethod("assembleOrDisassemble").invoke(be);
            Object sub = newest(lab.level, had);
            if (sub == null) {
                bad.add("did not come away: " + be.getClass().getMethod("getLastAssemblyException").invoke(be));
                return "nothing";
            }
            Object tracker = SkiffPilot.call(sub, "getMassTracker");
            double mass = ((Number) SkiffPilot.call(tracker, "getMass")).doubleValue();
            Object com = SkiffPilot.call(tracker, "getCenterOfMass");
            BlockPos inPlot = null;
            for (BlockPos q : inside(sub)) if (id(lab.level, q).equals("simulated:physics_assembler")) inPlot = q.immutable();
            double side = coord(com, "x") - inPlot.getX() - 0.5, up = coord(com, "y") - inPlot.getY() + 3, ahead = inPlot.getZ() + 0.5 - coord(com, "z");
            int left = 0;
            for (BlockPos q : BlockPos.betweenClosed(at(163 + dx, -43, 96), at(177 + dx, -29, 118))) {
                BlockState s = lab.level.getBlockState(q);
                if (!s.isAir() && !s.is(net.minecraft.world.level.block.Blocks.DEEPSLATE) && left++ < 10)
                    CradleLab.say("NOTE left behind at " + q.subtract(origin).toShortString() + ": " + s);
            }
            if (left > 0) bad.add(left + " blocks left behind");
            var kinds = new java.util.TreeMap<String, Integer>();
            for (BlockPos q : inside(sub)) {
                String n = id(lab.level, q);
                if (n.contains("framed") || n.contains("meter") || n.contains("sign") || n.contains("seat") || n.contains("helmet") || n.contains("lever") || n.contains("ladder")) kinds.merge(n.substring(n.indexOf(':') + 1), 1, Integer::sum);
            }
            if (dx == 0) CradleLab.say("NOTE came along: " + kinds);
            return String.format("mass %.1f, weight %.2f to the side, %.2f ahead of the assembler, %.2f over the floor", mass, side, ahead, up);
        }

        private static double coord(Object v, String axis) throws ReflectiveOperationException { return ((Number) v.getClass().getMethod(axis).invoke(v)).doubleValue(); }
    }

    /** One click: it comes away and digs. A second: it stops and stays. */
    private static final class Drive extends Bay {
        private final int want;
        private Object sub;
        private Vec3 from;
        private double last = -99, stopped, far;
        private int parked, began;

        Drive(Rotation site, int want) {
            super(site);
            this.want = want;
        }

        private Vec3 head() throws ReflectiveOperationException {
            Object pose = SkiffPilot.call(sub, "logicalPose");
            return (Vec3) pose.getClass().getMethod("transformPosition", Vec3.class).invoke(pose, bearing(lab.level, sub).getBlockPos().getCenter());
        }

        @Nullable
        private BlockPos lever() throws ReflectiveOperationException {
            for (BlockPos q : inside(sub)) if (id(lab.level, q).equals("minecraft:lever")) return q.immutable();
            return null;
        }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 1) {
                quiet();
                hall(0);
                if (want > 20) fill(156, -46, 26, 184, -24, 65, "minecraft:deepslate");
                Tunneler.draw(builder(origin));
            }
            if (t == 100) {
                var had = new ArrayList<Object>(SkiffPilot.subLevels(lab.level));
                click(at(169, -34, 112));
                sub = newest(lab.level, had);
                if (sub == null) return done("FAIL one click did not let it come away; switch on " + CradleControls.on(lab.level, SWITCH));
                if (bearing(lab.level, sub) == null) return done("FAIL the head was left behind");
                from = head();
                int stay = 0;
                for (BlockPos q : BlockPos.betweenClosed(at(163, -40, 96), at(177, -29, 118))) if (!lab.level.getBlockState(q).isAir() && stay++ < 12) CradleLab.say("NOTE stayed " + q.subtract(origin).toShortString() + " " + lab.level.getBlockState(q));
                if (stay > 0) return done("FAIL " + stay + " blocks left behind");
                CradleLab.say("NOTE mass " + SkiffPilot.call(SkiffPilot.call(sub, "getMassTracker"), "getMass"));
            }
            if (t <= 100) return null;
            if (bearing(lab.level, sub) == null) return done("FAIL bearing lost at " + t);
            Direction ahead = site.rotate(Direction.NORTH), right = site.rotate(Direction.EAST);
            Vec3 d = head().subtract(from);
            far = d.x * ahead.getStepX() + d.z * ahead.getStepZ();
            double aside = d.x * right.getStepX() + d.z * right.getStepZ();
            boolean lit = false;
            for (BlockEntity e : engines(lab.level, sub)) lit |= !Tunneler.head(e, bearing(lab.level, sub)) && e.getBlockState().toString().contains("lit=true");
            if (lit && began == 0) {
                began = t;
                if (want > 20) for (BlockEntity e : engines(lab.level, sub)) coal(e, CradleLab.item("minecraft:coal", 32));
            }
            if (t % 1200 == 0) CradleLab.say(String.format("NOTE dumpling at %d s: ahead %.1f, aside %+.1f, height %+.1f", t / 20, far, aside, d.y));
            if (want > 20 && parked == 0 && t % 2400 == 0) CradleLab.say(String.format("NOTE unloaded at %.1f blocks: ", far) + unload());
            if (parked == 0) {
                if (far >= want) {
                    // Coal a player left in an engine must not drive it on.
                    for (BlockEntity e : engines(lab.level, sub)) coal(e, CradleLab.item("minecraft:coal", 5));
                    click(lever());
                    if (CradleControls.on(lab.level, SWITCH)) return done("FAIL the second click did nothing");
                    parked = t;
                    return null;
                }
                if (began != 0 && t > began && (t - began) % 1200 == 0) {
                    if (far - last < 0.2) return done(String.format("FAIL jammed after %.1f blocks, aside %+.1f, height %+.1f", far, aside, d.y) + dump());
                    last = far;
                }
                if (t > 90_000 || Math.abs(d.y) > 4 || far < -3 || began == 0 && t > 4_000)
                    return done(String.format("FAIL %.1f ahead, %+.1f aside, height %+.1f after %d s, wheels lit %s", far, aside, d.y, t / 20, began != 0) + dump());
                return null;
            }
            if (t == parked + 200) stopped = far;
            if (t < parked + 800) return null;
            int burning = 0, kept = 0, coal = 0;
            for (BlockEntity e : engines(lab.level, sub)) {
                if (e.getBlockState().toString().contains("lit=true")) burning++;
                if (e.getPersistentData().getInt(FUEL_KEY) > 0) kept++;
                if (e.getPersistentData().contains(COAL_KEY)) coal++;
            }
            String s = String.format("dug %.1f blocks in %d s, aside %+.1f, height %+.1f; parked, moved %.2f in 30 s; %d engines burning, %d with fuel kept, %d with coal kept", far, (parked - began) / 20, aside, d.y, far - stopped, burning, kept, coal);
            if (Math.abs(far - stopped) >= 0.3 || burning > 0) return done("FAIL " + s);
            // A third click: the kept coal goes back.
            click(lever());
            int back = 0;
            for (BlockEntity e : engines(lab.level, sub)) if (!coal(e).isEmpty()) back++;
            click(lever());
            return done("PASS " + s + "; started again, " + back + " engines had their coal back");
        }

        /** A player emptying her face-plate barrels, which otherwise fill and stop the head. Says how full they were. */
        private String unload() throws ReflectiveOperationException {
            Object bearing = bearing(lab.level, sub), entity = null;
            for (Class<?> c = bearing.getClass(); c != null && entity == null; c = c.getSuperclass())
                for (var field : c.getDeclaredFields()) if (field.getName().equals("movedContraption")) {
                    field.setAccessible(true);
                    entity = field.get(bearing);
                }
            if (entity == null) return "no head";
            var all = (net.neoforged.neoforge.items.IItemHandlerModifiable) SkiffPilot.call(SkiffPilot.call(SkiffPilot.call(entity, "getContraption"), "getStorage"), "getAllItems");
            int full = 0;
            for (int i = 0; i < all.getSlots(); i++) if (!all.getStackInSlot(i).isEmpty()) {
                full++;
                all.setStackInSlot(i, ItemStack.EMPTY);
            }
            return full + " of " + all.getSlots() + " slots full";
        }

        /** What the head says, and how she stands, when something is wrong. */
        private String dump() throws ReflectiveOperationException {
            var b = bearing(lab.level, sub);
            var tag = b.saveWithoutMetadata(lab.level.registryAccess());
            return "; head at " + head().subtract(Vec3.atLowerCornerOf(origin)) + " running " + tag.getBoolean("Running") + " at " + tag.getFloat("Speed") + ", stalled " + tag.getBoolean("Stalled");
        }
    }

    /** In the real Deep Hall, as the lab draws it: she comes away from it cleanly, bores out through the face, and parks. */
    private static final class Hall implements CradleLab.Check {
        private static final int FAR = 30;
        private final List<ChunkPos> held = new ArrayList<>();
        private final Map<BlockPos, BlockState> before = new LinkedHashMap<>(), machine = new LinkedHashMap<>();
        private final List<String> bad = new ArrayList<>();
        private CradleLab lab;
        private BlockPos origin;
        private CradlePlan.Box box;
        private Object sub;
        private Vec3 from;
        private double far, last = -99, stopped;
        private int parked, began;

        @Override
        public void start(CradleLab lab) {
            this.lab = lab;
            box = CradlePlan.CARDS.get("D1").box();
            origin = lab.at.atY(0).offset(-(box.x0() & ~15), 0, -(box.z0() & ~15));
            BlockPos a = at(box.x0() - FAR, 0, box.z0() - FAR).subtract(lab.at), b = at(box.x1() + FAR, 0, box.z1() + FAR).subtract(lab.at);
            lab.hold(a.getX(), a.getZ(), b.getX(), b.getZ());
            for (ChunkPos c : chunks(FAR)) held.add(c);
        }

        private BlockPos at(int x, int y, int z) { return origin.offset(x, y, z); }

        private List<ChunkPos> chunks(int by) {
            BlockPos a = at(box.x0() - by, 0, box.z0() - by), b = at(box.x1() + by, 0, box.z1() + by);
            List<ChunkPos> out = new ArrayList<>();
            for (int x = a.getX() >> 4; x <= b.getX() >> 4; x++) for (int z = a.getZ() >> 4; z <= b.getZ() >> 4; z++) out.add(new ChunkPos(x, z));
            return out;
        }

        private Builder over(int x0, int z0, int x1, int z1) {
            return Builder.live(lab.level, new BoundingBox(x0, lab.level.getMinBuildHeight(), z0, x1, lab.level.getMaxBuildHeight() - 1, z1), origin, Rotation.NONE);
        }

        private Builder all() {
            BlockPos a = at(box.x0() - FAR, 0, box.z0() - FAR), b = at(box.x1() + FAR, 0, box.z1() + FAR);
            return over(a.getX(), a.getZ(), b.getX(), b.getZ());
        }

        private Builder chunk(ChunkPos c) { return over(c.getMinBlockX(), c.getMinBlockZ(), c.getMaxBlockX(), c.getMaxBlockZ()); }

        /** All of the hall that she could be taking, or meeting. */
        private Iterable<BlockPos> region() { return BlockPos.betweenClosed(at(158, -44, 90), at(182, -26, 128)); }

        private String done(String answer) {
            for (ChunkPos c : held) lab.level.setChunkForced(c.x, c.z, false);
            return answer;
        }

        private void pull() {
            BlockPos r = at(169, -34, 112).subtract(lab.at);
            if (parked == 0 && sub == null) lab.use(r.getX(), r.getY(), r.getZ(), Direction.UP);
        }

        private Vec3 world(Vec3 inPlot) throws ReflectiveOperationException {
            Object pose = SkiffPilot.call(sub, "logicalPose");
            return (Vec3) pose.getClass().getMethod("transformPosition", Vec3.class).invoke(pose, inPlot);
        }

        private BlockPos lever() throws ReflectiveOperationException {
            for (BlockPos q : inside(sub)) if (id(lab.level, q).equals("minecraft:lever")) return q.immutable();
            return null;
        }

        /** Hall blocks a hand's breadth ahead of any part of her that is not a cutter. */
        private String inTheWay() throws ReflectiveOperationException {
            var out = new java.util.LinkedHashSet<String>();
            for (BlockPos q : inside(sub)) {
                if (lab.level.getBlockState(q).isAir() || id(lab.level, q).startsWith("offroad:rockcutting")) continue;
                Vec3 c = world(q.getCenter());
                for (int sx = -1; sx <= 1; sx++) for (int sy = -1; sy <= 1; sy++) {
                    BlockPos w = BlockPos.containing(c.x + sx * 0.6, c.y + sy * 0.3, c.z - 0.7);
                    BlockState s = lab.level.getBlockState(w);
                    if (!s.getCollisionShape(lab.level, w).isEmpty() && w.getY() - origin.getY() > -41)
                        out.add(w.subtract(origin).toShortString() + " " + id(lab.level, w));
                }
            }
            return out.stream().limit(16).toList().toString();
        }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 1) {
                for (String s : CradleControls.allOn(lab.level, "")) CradleControls.turn(lab.level, s, false, BlockPos.ZERO, null);
                var spec = com.tmac2k.allclear.cradle.CradleRooms.SPECS.get("D1");
                spec.then.forEach(CradleControls::hears);
                for (ChunkPos c : chunks(FAR)) com.tmac2k.allclear.cradle.CradleRooms.box(chunk(c), box.x0() - FAR, box.y0() - 6, box.z0() - FAR, box.x1() + FAR, box.y1() + 5, box.z1() + FAR, Kit.state("minecraft:deepslate"));
                List<ChunkPos> todo = chunks(3);
                java.util.Collections.shuffle(todo, new java.util.Random(7));
                for (ChunkPos c : todo) com.tmac2k.allclear.cradle.CradleRooms.room(chunk(c), "D1");
                for (var l : CradlePlan.LIFTS) if (l.people() && l.stops().contains("D1")) Lifts.whole(all(), l);
                for (var w : spec.whole) if (!w.id().equals("dumpling")) w.draw().accept(all());
                for (BlockPos q : region()) before.put(q.immutable(), lab.level.getBlockState(q));
                for (var w : spec.whole) if (w.id().equals("dumpling")) w.draw().accept(all());
                for (var e : before.entrySet()) {
                    BlockState s = lab.level.getBlockState(e.getKey());
                    if (s.getBlock() == e.getValue().getBlock()) continue;
                    machine.put(e.getKey(), s);
                    if (!e.getValue().isAir()) bad.add("drawn over " + e.getKey().subtract(origin).toShortString() + " " + e.getValue().getBlock());
                }
            }
            if (t == 100) {
                var view = com.tmac2k.allclear.cradle.CradleRooms.SPECS.get("D1").views.stream().filter(v -> v.name().equals("from-lift")).findFirst().orElseThrow();
                CradleViews.eyes(lab.level, "dumpling-hall", at(box.x0() - 1, box.y0() - 4, box.z0() - 1), at(box.x1() + 1, box.y1() + 1, box.z1() + 1),
                        List.of(new CradleViews.Eye("from-lift", origin.offset(view.from()), origin.offset(view.to())), new CradleViews.Eye("side", at(184, -38, 104), at(170, -37, 106))), Path.of("views"));
                var had = new ArrayList<Object>(SkiffPilot.subLevels(lab.level));
                pull();
                sub = newest(lab.level, had);
                if (sub == null) return done("FAIL one click did not let her come away; switch on " + CradleControls.on(lab.level, SWITCH));
                if (bearing(lab.level, sub) == null) return done("FAIL the head was left behind");
                from = world(bearing(lab.level, sub).getBlockPos().getCenter());
                for (var e : before.entrySet()) {
                    BlockState now = lab.level.getBlockState(e.getKey());
                    if (machine.containsKey(e.getKey())) {
                        if (!now.isAir()) bad.add("left behind " + e.getKey().subtract(origin).toShortString() + " " + now.getBlock());
                    } else if (now.getBlock() != e.getValue().getBlock() && !e.getValue().isAir())
                        bad.add("taken from the hall " + e.getKey().subtract(origin).toShortString() + " " + e.getValue().getBlock());
                }
                CradleLab.say("NOTE mass " + SkiffPilot.call(SkiffPilot.call(sub, "getMassTracker"), "getMass") + ", " + machine.size() + " blocks of hers");
                if (!bad.isEmpty()) return done("FAIL " + bad.stream().limit(16).toList() + " (" + bad.size() + ")");
            }
            if (t <= 100) return null;
            if (bearing(lab.level, sub) == null) return done("FAIL bearing lost at " + t);
            Vec3 d = world(bearing(lab.level, sub).getBlockPos().getCenter()).subtract(from);
            far = -d.z;
            boolean lit = false;
            for (BlockEntity e : engines(lab.level, sub)) lit |= !Tunneler.head(e, bearing(lab.level, sub)) && e.getBlockState().toString().contains("lit=true");
            if (lit && began == 0) {
                began = t;
            }
            if (parked == 0) {
                if (far >= 20) {
                    var r = lever().subtract(lab.at);
                    lab.use(r.getX(), r.getY(), r.getZ(), Direction.UP);
                    if (CradleControls.on(lab.level, SWITCH)) return done("FAIL the second click did nothing");
                    parked = t;
                } else if (began != 0 && t > began && (t - began) % 1200 == 0) {
                    if (far - last < 0.2) return done(String.format("FAIL jammed after %.1f blocks, aside %+.1f, height %+.1f; in the way: ", far, d.x, d.y) + inTheWay());
                    last = far;
                }
                if (t > 90_000 || Math.abs(d.y) > 4 || far < -3 || began == 0 && t > 4_000)
                    return done(String.format("FAIL %.1f ahead, %+.1f aside, height %+.1f after %d s; in the way: ", far, d.x, d.y, t / 20) + inTheWay());
                return null;
            }
            if (t == parked + 200) stopped = far;
            if (t < parked + 800) return null;
            int burning = 0;
            for (BlockEntity e : engines(lab.level, sub)) if (e.getBlockState().toString().contains("lit=true")) burning++;
            String s = String.format("through the face, %.1f blocks, aside %+.1f, height %+.1f; parked, moved %.2f in 30 s, %d engines burning; nothing of the hall came with her", far, d.x, d.y, far - stopped, burning);
            return done((Math.abs(far - stopped) < 0.3 && burning == 0 ? "PASS " : "FAIL ") + s);
        }
    }
}

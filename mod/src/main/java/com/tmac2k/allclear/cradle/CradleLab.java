package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Dev only: the CRADLE-01 checks that need the pack's other mods. {@code tools/cradle-check.sh} starts a server with
 * all of them and names the checks to run; each runs in turn, says PASS or FAIL in the log, and the server stops.
 * Without the {@code allclear.cradle} property nothing here is ever registered.
 */
public final class CradleLab {
    /** One question. {@link #tick} answers null while it is still finding out, else a line starting PASS, FAIL or NOTE. */
    public interface Check {
        void start(CradleLab lab);

        @Nullable String tick(CradleLab lab, int t) throws Exception;
    }

    static final Map<String, Supplier<Check>> CHECKS = new LinkedHashMap<>();
    /** Checks stand this high over a flat world, out of the way of anything. */
    public static final int Y = 100;

    public static void register(IEventBus bus) {
        String names = System.getProperty("allclear.cradle", "");
        if (names.isEmpty()) return;
        CradleSpikes.add(CHECKS);
        // Names joined by commas run side by side; a + starts the next lot once those are done.
        var lots = new ArrayDeque<>(java.util.List.of(names.split("\\+")));
        var running = new java.util.ArrayList<CradleLab>();
        int[] wait = {100};
        bus.addListener((ServerTickEvent.Post e) -> {
            if (ASKED_TO_STOP) {
                ASKED_TO_STOP = false;
                e.getServer().halt(false);
            }
            if (wait[0]-- > 0) return;
            wait[0] = 0;
            running.removeIf(CradleLab::step);
            if (!running.isEmpty()) return;
            if (busy) {
                busy = false;
                say("LOT");
            }
            String lot = lots.poll();
            if ("serve".equals(lot)) {
                lots.add("serve");
                lot = asked();
                if (lot == null) return;
            }
            if (lot == null) {
                say("DONE");
                wait[0] = Integer.MAX_VALUE;
                e.getServer().halt(false);
                return;
            }
            boolean real = lot.startsWith("real:");
            for (String n : lot.replace("real:", "").split(",")) running.add(new CradleLab(e.getServer().overworld(), n));
            busy = true;
            // As fast as the machine can, unless the clock is what is being asked about.
            if (!real) e.getServer().tickRateManager().requestGameToSprint(10_000_000);
            else e.getServer().tickRateManager().stopSprinting();
        });
        // The world is saved by now; what is left is other mods waiting on the internet.
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> Runtime.getRuntime().halt(0));
    }

    /**
     * "serve" keeps the server up and runs whatever is written to ask.txt, with the checks read afresh from the
     * compiled classes each time: starting the pack takes over a minute, trying a changed check takes seconds.
     */
    @Nullable
    private static String asked() {
        var file = java.nio.file.Path.of("ask.txt");
        if (System.nanoTime() - lastLook < 250_000_000L) return null;
        lastLook = System.nanoTime();
        if (!java.nio.file.Files.exists(file)) return null;
        try {
            String lot = java.nio.file.Files.readString(file).trim();
            java.nio.file.Files.delete(file);
            if (lot.equals("stop")) {
                say("DONE");
                ASKED_TO_STOP = true;
                return null;
            }
            var classes = java.nio.file.Path.of("../classes/java/main");
            var fresh = new ClassLoader(CradleLab.class.getClassLoader()) {
                @Override
                protected Class<?> loadClass(String n, boolean resolve) throws ClassNotFoundException {
                    synchronized (getClassLoadingLock(n)) {
                        String own = CradleLab.class.getPackageName();
                        if (!n.startsWith(own + ".CradleSpikes") && !n.startsWith(own + ".CradlePlant") && !n.startsWith(own + ".CradleKit") && !n.startsWith(own + ".kit.") && !n.startsWith(own + ".rooms.") && !n.startsWith(own + ".CradleRoom") && !n.contains(".test.CradleViews") && !n.contains(".test.CradleReport")) return super.loadClass(n, resolve);
                        Class<?> c = findLoadedClass(n);
                        if (c != null) return c;
                        try {
                            byte[] b = java.nio.file.Files.readAllBytes(classes.resolve(n.replace('.', '/') + ".class"));
                            return defineClass(n, b, 0, b.length);
                        } catch (java.io.IOException e) {
                            throw new ClassNotFoundException(n, e);
                        }
                    }
                }
            };
            asks++;   // fresh ground each time, so nothing left from the last try can pass or fail this one
            CHECKS.clear();
            var add = fresh.loadClass(CradleLab.class.getPackageName() + ".CradleSpikes").getMethod("add", Map.class);
            add.invoke(null, CHECKS);
            return lot;
        } catch (Exception e) {
            AllClear.LOGGER.error("Could not take what was asked", e);
            say("FAIL asking: " + e);
            return null;
        }
    }

    private static boolean busy;
    private static int asks;
    private static long lastLook;
    private static volatile boolean ASKED_TO_STOP;

    public final ServerLevel level;
    private final String name;
    /** A place of its own for each check, the same one on every run. */
    public final BlockPos at;
    private final long began = System.nanoTime();
    private Check now;
    private int t, loading;
    private final java.util.Set<ChunkPos> held = new java.util.HashSet<>();

    private CradleLab(ServerLevel level, String name) {
        this.level = level;
        this.name = name;
        at = new BlockPos(asks * 2048, Y, new java.util.ArrayList<>(CHECKS.keySet()).indexOf(name.replaceAll("-again$", "")) * 512);
    }

    /** The same lab with its middle moved, for a check made of other checks. */
    public CradleLab beside(int dx, int dz) {
        return new CradleLab(this, dx, dz);
    }

    private CradleLab(CradleLab of, int dx, int dz) {
        level = of.level;
        name = of.name;
        at = of.at.offset(dx, 0, dz);
        of.also.add(this);
    }

    private final java.util.List<CradleLab> also = new java.util.ArrayList<>();

    /** A chunk only ticks its machines once its own load and its entities' are both done; sprinting, that is hundreds of ticks later. */
    private boolean running(ChunkPos c) {
        var chunk = level.getChunkSource().getChunkNow(c.x, c.z);
        return chunk != null && chunk.getFullStatus().isOrAfter(net.minecraft.server.level.FullChunkStatus.ENTITY_TICKING) && level.areEntitiesLoaded(c.toLong());
    }

    /** True once it has answered. */
    private boolean step() {
        String answer;
        try {
            if (now == null) {
                var made = CHECKS.get(name);
                if (made == null) {
                    say("FAIL " + name + ": no such check. There are " + CHECKS.keySet());
                    return true;
                }
                (now = made.get()).start(this);
                return false;
            }
            // The clock starts once the land round the check is really running, not merely there.
            if (t == 0 && !(held.stream().allMatch(this::running) && also.stream().allMatch(o -> o.held.stream().allMatch(this::running)))) {
                if (++loading > 100_000) {
                    say("FAIL " + name + ": its land never loaded");
                    return true;
                }
                return false;
            }
            answer = now.tick(this, ++t);
        } catch (Throwable x) {
            AllClear.LOGGER.error("Lab check {} broke", name, x);
            answer = "FAIL it broke: " + x;
        }
        if (answer == null) return false;
        int sp = answer.indexOf(' ');
        say(answer.substring(0, sp) + " " + name + ":" + answer.substring(sp) + String.format(" (%d ticks, %.1f s)", t, (System.nanoTime() - began) / 1e9));
        return true;
    }

    public static void say(String line) {
        AllClear.LOGGER.info("[CRADLE] {}", line);
    }

    // ---------------------------------------------------------------- hands

    /** Keeps the chunks from (x0, z0) to (x1, z1) off {@link #at} loaded and running. */
    public void hold(int x0, int z0, int x1, int z1) {
        for (int cx = at.getX() + x0 >> 4; cx <= at.getX() + x1 >> 4; cx++)
            for (int cz = at.getZ() + z0 >> 4; cz <= at.getZ() + z1 >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                held.add(new ChunkPos(cx, cz));
            }
    }

    public BlockPos p(int x, int y, int z) { return at.offset(x, y, z); }

    /** A block by id with its properties, as {@link Builder#foreign}; a missing one is an error here, never a stand-in. */
    public static BlockState state(String spec) {
        int i = spec.indexOf('[');
        String id = i < 0 ? spec : spec.substring(0, i);
        BlockState s = Builder.foreign(id, i < 0 ? null : spec.substring(i + 1, spec.length() - 1));
        if (s == null) throw new IllegalStateException("no block " + id);
        return s;
    }

    /** Sets a block the way world generation does: no neighbour updates, nothing told. */
    public void gen(int x, int y, int z, String spec) {
        level.setBlock(p(x, y, z), state(spec), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, String spec) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) gen(x, y, z, spec);
    }

    /** Sets a block as a player's hand would, neighbours told. */
    public void put(int x, int y, int z, String spec) { level.setBlock(p(x, y, z), state(spec), Block.UPDATE_ALL); }

    public String id(int x, int y, int z) { return BuiltInRegistries.BLOCK.getKey(level.getBlockState(p(x, y, z)).getBlock()).toString(); }

    public static ItemStack item(String id, int n) {
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("no item " + id));
        return new ItemStack(item, n);
    }

    @Nullable public BlockEntity be(int x, int y, int z) { return level.getBlockEntity(p(x, y, z)); }

    public CompoundTag tag(int x, int y, int z) {
        BlockEntity be = be(x, y, z);
        return be == null ? new CompoundTag() : be.saveWithoutMetadata(level.registryAccess());
    }

    /** Turning speed of a Create block, in RPM. */
    public float speed(int x, int y, int z) { return tag(x, y, z).getFloat("Speed"); }

    @Nullable public IItemHandler items(int x, int y, int z, @Nullable Direction side) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, p(x, y, z), side);
    }

    /** Puts a stack in; what did not fit comes back. */
    public ItemStack insert(int x, int y, int z, @Nullable Direction side, ItemStack stack) {
        IItemHandler h = items(x, y, z, side);
        if (h == null) return stack;
        for (int i = 0; i < h.getSlots() && !stack.isEmpty(); i++) stack = h.insertItem(i, stack, false);
        return stack;
    }

    public int count(int x, int y, int z, @Nullable String item) {
        IItemHandler h = items(x, y, z, null);
        if (h == null) h = items(x, y, z, Direction.UP);
        if (h == null) return 0;
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (item == null || BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(item)) n += s.getCount();
        }
        return n;
    }

    /** Items lying about in a box: what a machine has spilt. */
    public int loose(int x0, int y0, int z0, int x1, int y1, int z1) {
        return level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, AABB.encapsulatingFullBlocks(p(x0, y0, z0), p(x1, y1, z1)))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    public FakePlayer hand() { return FakePlayerFactory.getMinecraft(level); }

    /** A right click with an empty hand on the given side. */
    public String use(int x, int y, int z, Direction side) {
        BlockPos p = p(x, y, z);
        FakePlayer hand = hand();
        hand.setPos(p.getX() + 0.5 + side.getStepX() * 2, p.getY() + 0.5, p.getZ() + 0.5 + side.getStepZ() * 2);
        hand.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var hit = new BlockHitResult(Vec3.atCenterOf(p).relative(side, 0.5), side, p, false);
        return hand.gameMode.useItemOn(hand, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit).toString();
    }

    public BoundingBox box(int x0, int y0, int z0, int x1, int y1, int z1) { return BoundingBox.fromCorners(p(x0, y0, z0), p(x1, y1, z1)); }

    /** How long a server tick has been taking, in ms. */
    public double mspt() { return level.getServer().getAverageTickTimeNanos() / 1e6; }
}

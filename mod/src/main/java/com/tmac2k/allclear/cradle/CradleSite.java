package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleSpec.Whole;
import com.tmac2k.allclear.story.Horizon;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Designs;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Where CRADLE-01 stands, and drawing it there a chunk at a time as the land loads, the way Horizon-01 is. The lab is some
 * 370 blocks long, far more than a structure of the game's own may be, and this way worlds people already play get it too.
 *
 * <p>The place wants level ground near height 100 for the terrace, and a mountain behind it over the tunnel.
 */
public final class CradleSite {
    private CradleSite() {}

    /** Every world gets one. Off only for the lab checks, which switch it themselves, and for the game tests, whose flat world has no place for it. */
    public static boolean on = System.getProperty("allclear.cradle", "").isEmpty();
    static final int NEAR = 600, WANTED = 1000, STEP = 64;
    /** How far out it looks, and farther only when there is nothing nearer: some worlds have no mountain close by. */
    static final int[] FAR = {1700, 2600, 3600};
    /** Past those, rings this wide, until this many have been looked at: crowded and flat worlds have a place too, only farther off. */
    static final int WIDER = 1200, RINGS = 9;

    /** How far out a ring reaches. */
    static int reach(int ring) { return ring < FAR.length ? FAR[ring] : FAR[FAR.length - 1] + (ring - FAR.length + 1) * WIDER; }
    static final int DRAWS_PER_PASS = 6;

    public static void register(IEventBus bus) {
        // Not before: the blocks it draws with are not there yet when the mod is first read.
        bus.addListener((net.neoforged.neoforge.event.server.ServerAboutToStartEvent e) -> {
            if (e.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) on = false;
            Designs.register(CradleRooms.NAME, new CradleRooms());
            for (CradleSpec s : CradleRooms.SPECS.values()) s.then.forEach(CradleControls::hears);
        });
        bus.addListener((ServerTickEvent.Post e) -> {
            if (on) tick(e.getServer());
        });
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, CradleSite::placed);
    }

    /** Whether this world has no lab and will not get one: the search is over, or the lab is switched off. */
    public static boolean none(MinecraftServer server) {
        Data d = Data.get(server);
        return d.origin == null && (!on || d.stage >= STAGES);
    }

    /** Whether there is no Tunneler left to start: somebody drove her off or took her apart, or she was never drawn because something of a player's stood there. */
    public static boolean tunnelerGone(ServerLevel level) {
        Data d = Data.get(level.getServer());
        if (d.origin == null || !d.whole.contains("dumpling") && d.skipped.isEmpty()) return false;
        BlockPos lever = d.origin.offset(com.tmac2k.allclear.cradle.rooms.Tunneler.LEVER.rotate(d.rotation));
        return level.isLoaded(lever) && !level.getBlockState(lever).is(net.minecraft.world.level.block.Blocks.LEVER);
    }

    /** Whether a column is within {@code r} blocks of the lab, for whatever looks for a place after it has one. */
    public static boolean near(ServerLevel level, int x, int z, int r) {
        Data d = Data.get(level.getServer());
        if (d.origin == null) return false;
        BlockPos a = d.origin.offset(new BlockPos(CradlePlan.X0, 0, CradlePlan.Z0).rotate(d.rotation)), b = d.origin.offset(new BlockPos(CradlePlan.X1, 0, CradlePlan.Z1).rotate(d.rotation));
        int dx = Math.max(0, Math.max(Math.min(a.getX(), b.getX()) - x, x - Math.max(a.getX(), b.getX())));
        int dz = Math.max(0, Math.max(Math.min(a.getZ(), b.getZ()) - z, z - Math.max(a.getZ(), b.getZ())));
        return Math.hypot(dx, dz) < r;
    }

    // ---------------------------------------------------------------- saved

    public static final class Data extends SavedData {
        /** When everything the dam drives was standing; only for this run of the game. */
        long settled;
        @Nullable BlockPos origin;
        Rotation rotation = Rotation.NONE;

        @Nullable public BlockPos origin() { return origin; }
        public Rotation rotation() { return rotation; }
        final LongOpenHashSet drawn = new LongOpenHashSet(), skipped = new LongOpenHashSet();
        /** Belts and the like, put in whole: see {@link #WHOLE}. */
        final Set<String> whole = new HashSet<>();
        /** The search, away from the game's own thread: reading land takes a millisecond a column, and there are thousands. */
        @Nullable transient java.util.concurrent.CompletableFuture<List<Spot>> search;
        transient int next, stage;

        public static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "allclear_cradle");
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.origin = NbtUtils.readBlockPos(tag, "Origin").orElse(null);
            // All of it looked through before, by the same rules: it is not done again at every start.
            if (tag.getInt("Searched") == STAGES) d.stage = STAGES;
            d.rotation = Rotation.values()[tag.getInt("Rotation") & 3];
            for (long c : tag.getLongArray("Drawn")) d.drawn.add(c);
            for (long c : tag.getLongArray("Skipped")) d.skipped.add(c);
            for (Tag t : tag.getList("Whole", Tag.TAG_STRING)) d.whole.add(t.getAsString());
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (origin != null) tag.put("Origin", NbtUtils.writeBlockPos(origin));
            if (origin == null && stage >= STAGES) tag.putInt("Searched", STAGES);
            tag.putInt("Rotation", rotation.ordinal());
            tag.putLongArray("Drawn", drawn.toLongArray());
            tag.putLongArray("Skipped", skipped.toLongArray());
            ListTag w = new ListTag();
            for (String s : whole) w.add(StringTag.valueOf(s));
            tag.put("Whole", w);
            return tag;
        }
    }

    // ---------------------------------------------------------------- the land

    /** The land round the lander from the terrain generator, a height every {@link #STEP} blocks. Nothing is generated. */
    static final class Field {
        final int N;
        final ServerLevel level;
        final RandomState state;
        final int x0, z0;
        final short[] floor;

        Field(ServerLevel level, RandomState state, int cx, int cz, int far) {
            N = 2 * (far + 400) / STEP + 1;
            floor = new short[N * N];
            this.level = level;
            this.state = state;
            x0 = cx - (N / 2) * STEP;
            z0 = cz - (N / 2) * STEP;
        }

        /** Reads all of it from {@code inside} blocks out, on as many threads as the caller's pool gives. */
        void read(int inside) {
            double mid = N / 2;
            java.util.stream.IntStream.range(0, floor.length).parallel().filter(i -> Math.hypot(i % N - mid, i / N - mid) * STEP >= inside).forEach(i -> floor[i] = (short) floor(level, state, x0 + i % N * STEP, z0 + i / N * STEP));
        }

        double height(int x, int z) {
            double fx = (x - x0) / (double) STEP, fz = (z - z0) / (double) STEP;
            int i = Math.max(0, Math.min(N - 2, (int) fx)), k = Math.max(0, Math.min(N - 2, (int) fz));
            fx = Math.max(0, Math.min(1, fx - i));
            fz = Math.max(0, Math.min(1, fz - k));
            return (floor[k * N + i] * (1 - fx) + floor[k * N + i + 1] * fx) * (1 - fz) + (floor[(k + 1) * N + i] * (1 - fx) + floor[(k + 1) * N + i + 1] * fx) * fz;
        }

        boolean wet(int x, int z) { return height(x, z) < level.getSeaLevel() - 2; }
    }

    /** The height of the ground itself, under any water. Below the sea's level it is as good as wet. */
    static int floor(ServerLevel level, RandomState state, int x, int z) {
        return level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
    }

    /** A possible place: the lab's corner, which way it is turned, how good it is (lower is better). */
    record Spot(int x, int z, Rotation rotation, double cost) {
        BlockPos at(int lx, int lz) { return new BlockPos(x, 0, z).offset(new BlockPos(lx, 0, lz).rotate(rotation)); }
    }

    /** The terrace: where the ground is made level. It may be cut or filled by this much, and no more. */
    static final int CUT = 30, FILL = 18;
    /** What must have rock over it: x, z and the lowest the ground may be there (four over the room's ceiling). */
    static final int[][] COVER = new int[][]{{158, 98, 98}, {182, 98, 98}, {158, 135, 98}, {182, 135, 98}, {202, 86, 92}, {226, 86, 92}, {226, 106, 92}, {208, 156, 94}, {244, 156, 94}, {244, 128, 94},
            {246, 90, 85}, {266, 90, 85}, {215, 116, 85}, {245, 116, 85}, {275, 116, 85}, {300, 116, 85}, {309, 94, 104}, {352, 94, 104}, {309, 137, 104}, {352, 137, 104}, {330, 116, 104}};

    /** What a place would cost in earth moved and beauty lost, or a negative number if the lab cannot stand there. */
    static double cost(java.util.function.IntBinaryOperator ground, java.util.function.BiPredicate<Integer, Integer> wet, Spot s, int slack) {
        double cost = 0;
        for (int lx = -4; lx <= 148; lx += 19) for (int lz = 74; lz <= 146; lz += 18) {
            BlockPos p = s.at(lx, lz);
            int h = ground.applyAsInt(p.getX(), p.getZ()) - CradlePlan.TERRACE;
            if (h > CUT + slack || h < -FILL - slack || wet.test(p.getX(), p.getZ())) return -1;
            cost += Math.abs(h) * (h < 0 ? 0.35 : 0.2);
        }
        for (int[] c : COVER) {
            BlockPos p = s.at(c[0], c[1]);
            int over = ground.applyAsInt(p.getX(), p.getZ()) - c[2];
            if (over < 0) return -1;
            cost += Math.max(0, over - 40) * 0.1;
        }
        // The land should fall away beyond the dam, for the view and the water.
        BlockPos p = s.at(-60, 130);
        cost += Math.max(0, ground.applyAsInt(p.getX(), p.getZ()) - 96) * 0.6;
        return cost;
    }

    /** Every place within reach the lab could stand, best first. */
    static List<Spot> spots(Field f, BlockPos lander, int near, int reach, int slack) {
        List<Spot> out = new ArrayList<>();
        for (int x = lander.getX() - reach; x <= lander.getX() + reach; x += 16) for (int z = lander.getZ() - reach; z <= lander.getZ() + reach; z += 16)
            // Never turned: the Tunneler drives true only the way it was drawn. Four times the corners make up for the three ways lost.
            for (Rotation r : new Rotation[]{Rotation.NONE}) {
                Spot s = new Spot(x & ~15, z & ~15, r, 0);
                BlockPos mid = s.at(170, 116);
                double far = Math.sqrt(Math.pow(mid.getX() - lander.getX(), 2) + Math.pow(mid.getZ() - lander.getZ(), 2));
                if (far < near || far > reach) continue;
                double c = cost((a, b) -> (int) f.height(a, b), f::wet, s, slack);
                if (c >= 0) out.add(new Spot(s.x, s.z, r, c + Math.abs(far - WANTED) * 0.06));
            }
        out.sort(Comparator.comparingDouble(Spot::cost));
        return out;
    }

    /** The same question of the true columns, not the coarse map. */
    static boolean truly(ServerLevel level, RandomState state, Spot s, int slack) {
        return cost((a, b) -> floor(level, state, a, b), (a, b) -> false, s, slack + 4) >= 0;
    }

    /** Each step of the search looks at one ring with one set of rules: nearest and strictest first. */
    static final int STAGES = RINGS * 3;

    /** The places one step finds that hold up when their true ground is read, best first, and none within 96 blocks of a better one. */
    static List<Spot> find(ServerLevel level, RandomState state, BlockPos lander, int stage) {
        int k = stage / 3, slack = stage % 3 * 8, near = k == 0 ? NEAR : reach(k - 1), far = reach(k);
        Field f = new Field(level, state, lander.getX(), lander.getZ(), far);
        // The far rings are wide: the land inside them, which no lab there can touch, is not read again.
        f.read(k < FAR.length ? 0 : near - 600);
        List<Spot> out = new ArrayList<>();
        for (Spot s : spots(f, lander, near, far, slack).stream().limit(1500).parallel().filter(s -> truly(level, state, s, slack)).toList()) {
            BlockPos mid = s.at(170, 116);
            if (out.stream().allMatch(o -> o.at(170, 116).distManhattan(mid) >= 96)) out.add(s);
        }
        return out;
    }

    // ---------------------------------------------------------------- choosing

    static List<ChunkPos> footprint(BlockPos origin, Rotation r) {
        BlockPos a = origin.offset(new BlockPos(CradlePlan.X0 - 30, 0, CradlePlan.Z0 - 30).rotate(r)), b = origin.offset(new BlockPos(CradlePlan.X1 + 2, 0, CradlePlan.Z1 + 2).rotate(r));
        List<ChunkPos> out = new ArrayList<>();
        for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++)
            for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) out.add(new ChunkPos(cx, cz));
        return out;
    }

    /** Anything of this mod's own that must not be built over. */
    static boolean clear(ServerLevel level, Spot s) {
        for (int lx : new int[]{CradlePlan.X0 - 30, CradlePlan.X1 + 2}) for (int lz : new int[]{CradlePlan.Z0 - 30, CradlePlan.Z1 + 30})
            if (!level.getWorldBorder().isWithinBounds(s.at(lx, lz))) return false;
        BlockPos mid = s.at(170, 116);
        for (String anchor : new String[]{Anchors.SETTLEMENT, Anchors.FACILITY, Anchors.NEAR_BUNKER, Horizon.ANCHOR}) {
            BlockPos p = Anchors.block(level.getSeed(), anchor).orElse(null);
            if (p != null && Math.hypot(p.getX() - mid.getX(), p.getZ() - mid.getZ()) < 400) return false;
        }
        // Where the stations were meant to go, and where they went.
        return !com.tmac2k.allclear.world.Net.near(level.getSeed(), mid.getX(), mid.getZ(), 240) && !com.tmac2k.allclear.world.Net.nearStation(level, mid.getX(), mid.getZ(), 240);
    }

    private static void search(ServerLevel level, Data d) {
        BlockPos lander = Anchors.block(level.getSeed(), Anchors.CRASH_SITE).orElse(null);
        if (lander == null) lander = level.getSharedSpawnPos();
        var state = level.getChunkSource().randomState();
        BlockPos from = lander;
        if (d.stage >= STAGES) return;
        if (d.search == null) {
            int stage = d.stage;
            d.next = 0;
            d.search = java.util.concurrent.CompletableFuture.supplyAsync(() -> find(level, state, from, stage), net.minecraft.Util.backgroundExecutor());
        }
        if (!d.search.isDone()) return;
        List<Spot> spots = d.search.join();
        if (d.next >= spots.size()) {
            d.search = null;
            if (++d.stage < STAGES) return;
            AllClear.LOGGER.warn("CRADLE-01: nowhere to stand within {} blocks of the lander", reach(RINGS - 1));
            d.setDirty();
            return;
        }
        Spot s = spots.get(d.next++);
        if (!clear(level, s)) return;
        // Every chunk there is already, loaded or on disk: is any of it somebody's?
        for (ChunkPos c : footprint(new BlockPos(s.x, 0, s.z), s.rotation)) {
            var loaded = level.getChunkSource().getChunkNow(c.x, c.z);
            if (loaded != null ? Horizon.somebodys(level, c.x, c.z, false) : level.getChunkSource().chunkMap.read(c).join().map(Horizon::somebodys).orElse(false)) {
                AllClear.LOGGER.info("CRADLE-01: {}, {} is somebody's; looking further", s.x, s.z);
                return;
            }
        }
        d.origin = new BlockPos(s.x, 0, s.z);
        d.rotation = s.rotation;
        d.search = null;
        d.setDirty();
        AllClear.LOGGER.info("CRADLE-01: sited at {} turned {} (cost {})", d.origin, d.rotation, s.cost);
    }

    // ---------------------------------------------------------------- drawing

    static final List<Whole> WHOLE = new ArrayList<>();

    static {
        for (CradleSpec s : CradleRooms.SPECS.values()) WHOLE.addAll(s.whole);
        WHOLE.addAll(com.tmac2k.allclear.cradle.rooms.Trunk.wholes());
        WHOLE.addAll(com.tmac2k.allclear.cradle.rooms.DamFeed.wholes());
        WHOLE.addAll(com.tmac2k.allclear.cradle.rooms.Joins.wholes());
        WHOLE.addAll(com.tmac2k.allclear.cradle.rooms.Plant.wholes());
        for (var l : CradlePlan.LIFTS) if (l.people()) WHOLE.add(new Whole("lift_" + l.id(), com.tmac2k.allclear.cradle.rooms.Lifts.area(l), b -> com.tmac2k.allclear.cradle.rooms.Lifts.whole(b, l)));
    }

    /** A lift's cabin comes to life once its wheel turns; after that it is saved with the world like any other. */
    private static void wake(ServerLevel level, Data d) {
        for (var l : CradlePlan.LIFTS) {
            if (!l.people() || !d.whole.contains("lift_" + l.id()) || d.whole.contains("awake_" + l.id())) continue;
            BlockPos p = d.origin.offset(com.tmac2k.allclear.cradle.rooms.Lifts.pulley(l).rotate(d.rotation));
            if (!level.isPositionEntityTicking(p) || level.getBlockEntity(p) == null) continue;
            if (level.getBlockEntity(p).saveWithoutMetadata(level.registryAccess()).getBoolean("Running")) {
                com.tmac2k.allclear.cradle.rooms.Lifts.name(level, d.origin, d.rotation, l);
                d.whole.add("awake_" + l.id());
                d.setDirty();
            } else com.tmac2k.allclear.cradle.rooms.Lifts.wake(level, p);
        }
    }

    /** Each room's port is told what to take off the trunk, once; after that it is the player's. */
    private static void ask(ServerLevel level, Data d) {
        for (var p : CradlePlan.PORTS) {
            if (p.kind() != CradlePlan.Kind.ITEMS_IN || !d.whole.contains("port_" + p.room() + "_in") || d.whole.contains("asks_" + p.room())) continue;
            if (!level.isPositionEntityTicking(d.origin.offset(com.tmac2k.allclear.cradle.rooms.Trunk.tunnel(p).rotate(d.rotation)))) continue;
            if (com.tmac2k.allclear.cradle.rooms.Trunk.ask(level, d.origin, d.rotation, p)) {
                d.whole.add("asks_" + p.room());
                d.setDirty();
            }
        }
    }

    private static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Data d = Data.get(server);
        if (d.origin == null) search(level, d);
        else if (server.getTickCount() % 5 == 0) {
            draw(level, d);
            CradlePlant.tick(level, d);
            if (server.getTickCount() % 20 == 0) {
                wake(level, d);
                ask(level, d);
            }
        }
    }

    /**
     * Whether a chunk of the site has become somebody's since it was chosen: lived in, or with a chest or a bed in it
     * that no ruin of the world's own accounts for. It is left exactly as it is.
     */
    static boolean theirs(ServerLevel level, int cx, int cz) {
        var chunk = level.getChunkSource().getChunkNow(cx, cz);
        if (Horizon.somebodys(level, cx, cz, true)) return true;
        if (chunk == null) return false;
        int machines = 0;
        for (var be : chunk.getBlockEntities().values()) {
            var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
            int hand = id == null ? 0 : Horizon.hand(id.toString(), be instanceof net.minecraft.world.RandomizableContainer c && c.getLootTable() != null);
            if (hand > 0 && !ruin(level, be.getBlockPos()) && (hand == 2 || ++machines >= 3)) return true;
        }
        return false;
    }

    /** A chest, a bed or a machine, any mod's, set down by hand where the lab is still to be drawn: that chunk is theirs from then on, in a ruin or not. */
    private static void placed(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof net.minecraft.world.entity.player.Player) || !(e.getLevel() instanceof ServerLevel level) || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        var be = level.getBlockEntity(e.getPos());
        var id = be == null ? null : net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
        if (id == null) return;
        Data d = Data.get(level.getServer());
        ChunkPos c = new ChunkPos(e.getPos());
        if (d.origin == null || d.drawn.contains(c.toLong()) || !footprint(d.origin, d.rotation).contains(c) || !d.skipped.add(c.toLong())) return;
        d.setDirty();
        AllClear.LOGGER.info("CRADLE-01: {} set down in chunk {}; left as it is", id, c);
    }

    /** Whether a machine laid across several chunks was left out, because one of them is somebody's. */
    static boolean spoilt(Data d, Whole w) {
        BlockPos a = d.origin.offset(new BlockPos(w.area().x0(), 0, w.area().z0()).rotate(d.rotation)), b = d.origin.offset(new BlockPos(w.area().x1(), 0, w.area().z1()).rotate(d.rotation));
        return ChunkPos.rangeClosed(new ChunkPos(a), new ChunkPos(b)).anyMatch(c -> d.skipped.contains(c.toLong()));
    }

    /** Whether a block stands inside a structure the world made. Lying over a mineshaft does not count. */
    private static boolean ruin(ServerLevel level, BlockPos p) {
        for (var e : level.structureManager().getAllStructuresAt(p).entrySet()) {
            boolean[] in = {false};
            level.structureManager().fillStartsForStructure(e.getKey(), e.getValue(), start -> in[0] |= start.getPieces().stream().anyMatch(q -> q.getBoundingBox().isInside(p)));
            if (in[0]) return true;
        }
        return false;

    }

    /** Whether every stretch of the trunk has become one belt, which it does on its first turn of the clock, wherever the player stands. */
    private static boolean settled(ServerLevel level, Data d) {
        for (int z : new int[]{114, 118}) for (int x = 10; x <= 148; x++) {
            BlockPos p = d.origin.offset(new BlockPos(x, 68, z).rotate(d.rotation));
            if (!level.isLoaded(p)) return false;
            var be = level.getBlockEntity(p);
            if (be != null && level.getBlockState(p).getBlock().getDescriptionId().equals("block.create.belt") && be.saveWithoutMetadata(level.registryAccess()).getInt("Length") == 0) return false;
        }
        return true;
    }

    /** For the checks: the trunk's pieces the dam is still waiting for, and why. */
    static String unsettled(ServerLevel level, Data d) {
        StringBuilder out = new StringBuilder();
        int n = 0;
        for (int z : new int[]{114, 118}) for (int x = 10; x <= 148; x++) {
            BlockPos p = d.origin.offset(new BlockPos(x, 68, z).rotate(d.rotation));
            var be = level.isLoaded(p) ? level.getBlockEntity(p) : null;
            boolean belt = level.isLoaded(p) && level.getBlockState(p).getBlock().getDescriptionId().equals("block.create.belt");
            if (level.isLoaded(p) && !(belt && be != null && be.saveWithoutMetadata(level.registryAccess()).getInt("Length") == 0)) continue;
            if (n++ < 6) out.append("; waits for x ").append(x).append(" z ").append(z).append(" loaded ").append(level.isLoaded(p)).append(" ticks ").append(level.isPositionEntityTicking(p)).append(' ').append(level.getBlockState(p));
        }
        return out.append("; ").append(n).append(" unsettled").toString();
    }

    static void draw(ServerLevel level, Data d) {
        List<ChunkPos> todo = new ArrayList<>();
        for (ChunkPos c : footprint(d.origin, d.rotation)) {
            long key = c.toLong();
            if (d.drawn.contains(key) || d.skipped.contains(key) || !Builder.canDraw(level, c.x, c.z)) continue;
            if (theirs(level, c.x, c.z)) {
                AllClear.LOGGER.info("CRADLE-01: chunk {} is somebody's; left as it is", c);
                d.skipped.add(key);
                d.setDirty();
            } else todo.add(c);
        }
        var players = level.players();
        todo.sort(Comparator.comparingDouble(c -> players.stream().mapToDouble(p -> p.distanceToSqr(c.getMiddleBlockX(), p.getY(), c.getMiddleBlockZ())).min().orElse(0)));
        long since = System.nanoTime();
        for (int i = 0; i < Math.min(DRAWS_PER_PASS, todo.size()) && (i == 0 || !Builder.passSpent(since)); i++) {
            ChunkPos c = todo.get(i);
            Builder.buildChunk(level, CradleRooms.NAME, d.origin, d.rotation, level.getSeed(), 0, c.x, c.z);
            d.drawn.add(c.toLong());
            d.setDirty();
        }
        for (Whole w : WHOLE) {
            if (d.whole.contains(w.id())) continue;
            if (w.id().equals("X2:dam_feed")) {
                // The dam's turning comes last, and ten seconds after the rest: a belt just laid is not one belt yet, and breaks if it is turned.
                if (WHOLE.stream().anyMatch(o -> o != w && o.area().x1() <= 150 && !d.whole.contains(o.id()))) continue;
                if (d.settled == 0) d.settled = level.getGameTime();
                long waited = level.getGameTime() - d.settled;
                if (waited < 200 || level.getGameTime() % 20 >= 5) continue;
                if (!settled(level, d)) {
                    if (waited % 600 < 20) AllClear.LOGGER.info("CRADLE-01: the dam still waits after {} ticks{}", waited, unsettled(level, d));
                    continue;
                }
            }
            BlockPos a = d.origin.offset(new BlockPos(w.area().x0(), 0, w.area().z0()).rotate(d.rotation)), b = d.origin.offset(new BlockPos(w.area().x1(), 0, w.area().z1()).rotate(d.rotation));
            boolean ready = true, spoilt = false;
            for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++)
                for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) {
                    ready &= d.drawn.contains(ChunkPos.asLong(cx, cz)) && Builder.canDraw(level, cx, cz);
                    spoilt |= d.skipped.contains(ChunkPos.asLong(cx, cz));
                }
            if (!ready && !spoilt) {
                if (w.id().equals("X2:dam_feed") && (level.getGameTime() - d.settled) % 600 < 20) AllClear.LOGGER.info("CRADLE-01: the dam waits for its own land");
                continue;
            }
            if (!spoilt) {
                var box = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(a.atY(level.getMinBuildHeight()), b.atY(level.getMaxBuildHeight()));
                w.draw().accept(Builder.live(level, box, d.origin, d.rotation));
            }
            if (w.id().equals("X2:dam_feed")) AllClear.LOGGER.info("CRADLE-01: the dam turns the hall, {} ticks after the rest", level.getGameTime() - d.settled);
            d.whole.add(w.id());
            d.setDirty();
        }
    }

    /** The land: level under the terrace, and eased into what was there over the blocks round it. The rooms are cut afterwards. */
    static void ground(Builder b) {
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState(), dirt = Blocks.DIRT.defaultBlockState(), stone = Blocks.STONE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int x = CradlePlan.X0 - 28; x <= 164; x++) for (int z = CradlePlan.Z0 - 28; z <= Math.min(CradlePlan.Z1, 152 + 28); z++) {
            if (!b.columnInChunk(x, z)) continue;
            // The mountain side is a cut face; the other three are slopes.
            double out = Math.max(Math.max(-6 - x, (x - 150) * 2.2), Math.max(72 - z, z - 150));
            if (out > 28) continue;
            int was = b.ground(x, z);
            double k = Math.max(0, out) / 28;
            k = k * k * (3 - 2 * k);
            int want = (int) Math.round(CradlePlan.TERRACE + (was - CradlePlan.TERRACE) * k + (out > 0 ? (b.noise(x >> 2, 0, z >> 2, 7) - 0.5) * 3 * (1 - Math.abs(2 * k - 1)) : 0));
            for (int y = was; y < want; y++) b.set(x, y, z, stone);
            for (int y = want; y < Math.max(was, want) + 26; y++) b.set(x, y, z, air);
            // What is left of a tall tree that stood here would hang in the sky.
            for (int y = Math.max(was, want) + 26; y < Math.max(was, want) + 70; y++) {
                var s = b.level().getBlockState(b.world(x, y, z));
                if (s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(Blocks.SNOW) || s.is(Blocks.VINE)) b.set(x, y, z, air);
            }
            for (int y = want - 4; y < want - 1; y++) b.set(x, y, z, dirt);
            b.set(x, want - 1, z, grass);
        }
    }
}

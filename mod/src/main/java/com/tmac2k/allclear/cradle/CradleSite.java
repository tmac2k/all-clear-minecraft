package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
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
import java.util.function.Consumer;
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

    /** Until the rooms are more than grey boxes no player's world gets one: only the lab server turns this on. */
    public static boolean on;
    static final int NEAR = 600, FAR = 1700, WANTED = 1000, STEP = 32;
    static final int DRAWS_PER_PASS = 6;

    public static void register(IEventBus bus) {
        // Not before: the blocks it draws with are not there yet when the mod is first read.
        bus.addListener((net.neoforged.neoforge.event.server.ServerAboutToStartEvent e) -> Designs.register(CradleRooms.NAME, new CradleRooms()));
        bus.addListener((ServerTickEvent.Post e) -> {
            if (on) tick(e.getServer());
        });
    }

    // ---------------------------------------------------------------- saved

    public static final class Data extends SavedData {
        @Nullable BlockPos origin;
        Rotation rotation = Rotation.NONE;
        final LongOpenHashSet drawn = new LongOpenHashSet(), skipped = new LongOpenHashSet();
        /** Belts and the like, put in whole: see {@link #WHOLE}. */
        final Set<String> whole = new HashSet<>();
        transient Field field;
        transient List<Spot> spots;
        transient int next;

        public static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "allclear_cradle");
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.origin = NbtUtils.readBlockPos(tag, "Origin").orElse(null);
            d.rotation = Rotation.values()[tag.getInt("Rotation") & 3];
            for (long c : tag.getLongArray("Drawn")) d.drawn.add(c);
            for (long c : tag.getLongArray("Skipped")) d.skipped.add(c);
            for (Tag t : tag.getList("Whole", Tag.TAG_STRING)) d.whole.add(t.getAsString());
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (origin != null) tag.put("Origin", NbtUtils.writeBlockPos(origin));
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
        static final int N = 2 * (FAR + 400) / STEP + 1;
        final ServerLevel level;
        final RandomState state;
        final int x0, z0;
        final short[] floor = new short[N * N];
        final boolean[] wet = new boolean[N * N];
        int done;

        Field(ServerLevel level, RandomState state, int cx, int cz) {
            this.level = level;
            this.state = state;
            x0 = cx - (N / 2) * STEP;
            z0 = cz - (N / 2) * STEP;
        }

        /** Reads up to {@code n} more columns. True once all are read. */
        boolean read(int n) {
            for (; n > 0 && done < floor.length; n--, done++) {
                int[] c = column(level, state, x0 + done % N * STEP, z0 + done / N * STEP);
                floor[done] = (short) c[0];
                wet[done] = c[1] != 0;
            }
            return done == floor.length;
        }

        double height(int x, int z) {
            double fx = (x - x0) / (double) STEP, fz = (z - z0) / (double) STEP;
            int i = Math.max(0, Math.min(N - 2, (int) fx)), k = Math.max(0, Math.min(N - 2, (int) fz));
            fx = Math.max(0, Math.min(1, fx - i));
            fz = Math.max(0, Math.min(1, fz - k));
            return (floor[k * N + i] * (1 - fx) + floor[k * N + i + 1] * fx) * (1 - fz) + (floor[(k + 1) * N + i] * (1 - fx) + floor[(k + 1) * N + i + 1] * fx) * fz;
        }

        boolean wet(int x, int z) {
            int i = Math.max(0, Math.min(N - 1, Math.round((x - x0) / (float) STEP))), k = Math.max(0, Math.min(N - 1, Math.round((z - z0) / (float) STEP)));
            return wet[k * N + i];
        }
    }

    static int[] column(ServerLevel level, RandomState state, int x, int z) {
        var gen = level.getChunkSource().getGenerator();
        int floor = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
        return new int[]{floor, gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state) > floor ? 1 : 0};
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
    static List<Spot> spots(Field f, BlockPos lander, int slack) {
        List<Spot> out = new ArrayList<>();
        for (int x = lander.getX() - FAR; x <= lander.getX() + FAR; x += STEP / 2) for (int z = lander.getZ() - FAR; z <= lander.getZ() + FAR; z += STEP / 2)
            for (Rotation r : Rotation.values()) {
                Spot s = new Spot(x & ~15, z & ~15, r, 0);
                BlockPos mid = s.at(170, 116);
                double far = Math.sqrt(Math.pow(mid.getX() - lander.getX(), 2) + Math.pow(mid.getZ() - lander.getZ(), 2));
                if (far < NEAR || far > FAR) continue;
                double c = cost((a, b) -> (int) f.height(a, b), f::wet, s, slack);
                if (c >= 0) out.add(new Spot(s.x, s.z, r, c + Math.abs(far - WANTED) * 0.03));
            }
        out.sort(Comparator.comparingDouble(Spot::cost));
        return out;
    }

    /** The same question of the true columns, not the coarse map. */
    static boolean truly(ServerLevel level, RandomState state, Spot s, int slack) {
        return cost((a, b) -> column(level, state, a, b)[0], (a, b) -> column(level, state, a, b)[1] != 0, s, slack + 4) >= 0;
    }

    /** Test: the first place that holds up on another seed, with no world made for it. Null if there is none. */
    @Nullable
    static Spot find(ServerLevel level, RandomState state, BlockPos lander) {
        Field f = new Field(level, state, lander.getX(), lander.getZ());
        f.read(Integer.MAX_VALUE);
        for (int slack : new int[]{0, 8, 16}) {
            var all = spots(f, lander, slack);
            for (int i = 0; i < Math.min(60, all.size()); i++) if (truly(level, state, all.get(i), slack)) return all.get(i);
        }
        return null;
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
        BlockPos mid = s.at(170, 116);
        for (String anchor : new String[]{Anchors.SETTLEMENT, Anchors.FACILITY, Anchors.NEAR_BUNKER, Horizon.ANCHOR}) {
            BlockPos p = Anchors.block(level.getSeed(), anchor).orElse(null);
            if (p != null && Math.hypot(p.getX() - mid.getX(), p.getZ() - mid.getZ()) < 400) return false;
        }
        return !com.tmac2k.allclear.world.Net.near(level.getSeed(), mid.getX(), mid.getZ(), 240);
    }

    private static void search(ServerLevel level, Data d) {
        BlockPos lander = Anchors.block(level.getSeed(), Anchors.CRASH_SITE).orElse(null);
        if (lander == null) lander = level.getSharedSpawnPos();
        var state = level.getChunkSource().randomState();
        if (d.field == null) d.field = new Field(level, state, lander.getX(), lander.getZ());
        if (!d.field.read(24)) return;
        int slack = 16;
        if (d.spots == null) d.spots = spots(d.field, lander, slack);
        if (d.next >= d.spots.size()) {
            if (d.next == d.spots.size()) AllClear.LOGGER.warn("CRADLE-01: nowhere to stand within {} blocks of the lander", FAR);
            d.next++;
            return;
        }
        Spot s = d.spots.get(d.next++);
        if (!clear(level, s) || !truly(level, state, s, slack)) return;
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
        d.field = null;
        d.spots = null;
        d.setDirty();
        AllClear.LOGGER.info("CRADLE-01: sited at {} turned {} (cost {})", d.origin, d.rotation, s.cost);
    }

    // ---------------------------------------------------------------- drawing

    /** Something that must be put in whole or not at all: a belt drawn a chunk at a time breaks itself. */
    record Whole(String id, Box area, Consumer<Builder> draw) {}

    static final List<Whole> WHOLE = new ArrayList<>();

    static {
        for (int lane = 0; lane < 2; lane++) for (int i = 0; i < 7; i++) {
            int z = lane == 0 ? 114 : 118, x0 = 10 + i * 20, x1 = Math.min(148, x0 + 19);
            WHOLE.add(new Whole("trunk" + lane + "_" + i, new Box(x0, 68, z, x1, 70, z + 1), b -> {
                for (int x = x0; x <= x1; x++) {
                    BlockState s = Builder.foreign("create:belt", "facing=" + "east" + ",slope=horizontal,casing=false,part=" + (x == x0 ? "start" : x == x1 ? "end" : "middle"));
                    if (s != null) b.set(x, 69, z, s);
                }
                BlockState start = Builder.foreign("create:encased_chain_drive", "axis=z,axis_along_first=true,part=start"), end = Builder.foreign("create:encased_chain_drive", "axis=z,axis_along_first=true,part=end");
                if (start == null) return;
                if (x1 < 148) b.set(x1, 69, z + 1, start);
                if (x0 > 10) b.set(x0, 69, z + 1, end);
            }));
        }
    }

    private static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Data d = Data.get(server);
        if (d.origin == null) search(level, d);
        else if (server.getTickCount() % 5 == 0) draw(level, d);
    }

    /**
     * Whether a chunk of the site has become somebody's since it was chosen: lived in, or with a chest or a bed in it
     * that no ruin of the world's own accounts for. It is left exactly as it is.
     */
    static boolean theirs(ServerLevel level, int cx, int cz) {
        var chunk = level.getChunkSource().getChunkNow(cx, cz);
        if (Horizon.somebodys(level, cx, cz, true)) return true;
        return chunk != null && chunk.getAllReferences().values().stream().allMatch(java.util.Collection::isEmpty) && Horizon.somebodys(level, cx, cz, false);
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
            if (d.whole.contains(w.id)) continue;
            BlockPos a = d.origin.offset(new BlockPos(w.area.x0(), 0, w.area.z0()).rotate(d.rotation)), b = d.origin.offset(new BlockPos(w.area.x1(), 0, w.area.z1()).rotate(d.rotation));
            boolean ready = true, spoilt = false;
            for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++)
                for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) {
                    ready &= d.drawn.contains(ChunkPos.asLong(cx, cz)) && Builder.canDraw(level, cx, cz);
                    spoilt |= d.skipped.contains(ChunkPos.asLong(cx, cz));
                }
            if (!ready && !spoilt) continue;
            if (!spoilt) {
                var box = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(a.atY(level.getMinBuildHeight()), b.atY(level.getMaxBuildHeight()));
                w.draw.accept(Builder.live(level, box, d.origin, d.rotation));
            }
            d.whole.add(w.id);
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
            for (int y = want - 4; y < want - 1; y++) b.set(x, y, z, dirt);
            b.set(x, want - 1, z, grass);
        }
    }
}

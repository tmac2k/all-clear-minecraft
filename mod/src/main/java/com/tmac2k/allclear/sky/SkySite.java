package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.AllClear;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Whether a piece of sky is free. The Porchlight and CANOPY are given their places the first time a world is opened
 * with them in it, and that world may be years old: a base in the sky, or one on the sea under them, was there first.
 * Every chunk of the footprint that exists, loaded or on disk, is looked at once, when the place is chosen.
 */
public final class SkySite {
    private SkySite() {}

    /** Ticks somebody has spent near a chunk before it counts as lived in: five minutes. */
    static final long LIVED_IN = 20L * 60 * 5;

    /** A footprint round an origin, in blocks: sideways bounds, and the heights the hull takes. */
    record Box(int x0, int z0, int x1, int z1, int y0, int y1) {}

    /**
     * The search for a place, a little each tick: how wet every spot is, then who is under the best of them. Both
     * stations are given their places in the first minute of a new world, and doing it in one go stopped the game for
     * half a second or more just as the player got up.
     */
    static final class Search {
        /** The most one tick may spend on it (nanoseconds). */
        private static final long SLICE = 4_000_000L;

        private final ServerLevel level;
        private final String name;
        private final int[][] spots, around;
        private final int y;
        private final Box box;
        private final BlockPos otherwise;
        private final List<int[]> seen = new ArrayList<>();
        @org.jetbrains.annotations.Nullable private List<BlockPos> ranked;
        private int next, chunk, found, ticks;
        private long slowest;
        private final List<CompletableFuture<Optional<CompoundTag>>> reads = new ArrayList<>();
        @org.jetbrains.annotations.Nullable private BlockPos over;

        /** Spots {x, z}, nearest first; where round each to ask for sea, {dx, dz}; the height and hull; and the place taken if there are no spots. */
        Search(ServerLevel level, String name, List<int[]> spots, List<int[]> around, int y, Box box, BlockPos otherwise) {
            this.level = level;
            this.name = name;
            this.spots = spots.toArray(int[][]::new);
            this.around = around.toArray(int[][]::new);
            this.y = y;
            this.box = box;
            this.otherwise = otherwise;
        }

        /** One tick of it: the place once it is chosen, else null. */
        @org.jetbrains.annotations.Nullable
        BlockPos step() {
            long from = System.nanoTime();
            ticks++;
            BlockPos done = ranked == null ? rank(from) : choose(from);
            slowest = Math.max(slowest, System.nanoTime() - from);
            if (done != null) AllClear.LOGGER.info("{}: holding at {} (choice {} of {}; {} ticks, the slowest {} ms)", name, done, ranked.indexOf(done) + 1, ranked.size(), ticks, slowest / 1_000_000);
            return done;
        }

        @org.jetbrains.annotations.Nullable
        private BlockPos rank(long from) {
            var source = level.getChunkSource();
            var sampler = source.randomState().sampler();
            var biomes = source.getGenerator().getBiomeSource();
            while (seen.size() < spots.length) {
                int[] s = spots[seen.size()];
                int wet = 0;
                for (int[] a : around) {
                    var biome = biomes.getNoiseBiome(QuartPos.fromBlock(s[0] + a[0]), QuartPos.fromBlock(64), QuartPos.fromBlock(s[1] + a[1]), sampler);
                    if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN)) wet++;
                }
                seen.add(new int[]{wet, s[0], s[1]});
                if (System.nanoTime() - from > SLICE) return null;
            }
            seen.sort((a, b) -> b[0] - a[0]);                                    // stable: nearest first among equals
            ranked = seen.stream().map(s -> new BlockPos(s[1], y, s[2])).toList();
            return ranked.isEmpty() ? otherwise : null;
        }

        /** As {@link SkySite#choose}, with the chunks on disk waited for between ticks. */
        @org.jetbrains.annotations.Nullable
        private BlockPos choose(long from) {
            while (next < ranked.size()) {
                BlockPos p = ranked.get(next);
                int x0 = p.getX() + box.x0 >> 4, z0 = p.getZ() + box.z0 >> 4, x1 = p.getX() + box.x1 >> 4, z1 = p.getZ() + box.z1 >> 4;
                int wide = z1 - z0 + 1, total = (x1 - x0 + 1) * wide;
                if (chunk == 0 && !inBorder(level, p, box)) found = BUILT;
                for (; found != BUILT && chunk < total; chunk++) {
                    if (System.nanoTime() - from > SLICE) return null;
                    int cx = x0 + chunk / wide, cz = z0 + chunk % wide;
                    LevelChunk c = level.getChunkSource().getChunkNow(cx, cz);
                    if (c == null) reads.add(level.getChunkSource().chunkMap.read(new ChunkPos(cx, cz)));
                    else found = Math.max(found, look(c, box));
                }
                while (found != BUILT && !reads.isEmpty()) {
                    var read = reads.get(reads.size() - 1);
                    if (!read.isDone() || System.nanoTime() - from > SLICE) return null;
                    reads.remove(reads.size() - 1);
                    try {
                        found = Math.max(found, read.join().map(tag -> look(tag, box)).orElse(FREE));
                    } catch (java.util.concurrent.CompletionException | java.util.concurrent.CancellationException e) {
                        AllClear.LOGGER.warn("Could not read a chunk under {}: nobody can say it is free", p, e);
                        found = BUILT;
                    }
                }
                int was = found;
                next++;
                chunk = found = 0;
                reads.clear();
                if (was == FREE) return p;
                if (was == LIVED_UNDER && over == null) over = p;
            }
            return over != null ? over : ranked.get(0);
        }
    }

    private static boolean inBorder(ServerLevel level, BlockPos p, Box box) {
        var border = level.getWorldBorder();
        return border.isWithinBounds(p.getX() + box.x0, p.getZ() + box.z0) && border.isWithinBounds(p.getX() + box.x1, p.getZ() + box.z1);   // or nobody could reach it
    }

    /**
     * The best place of {@code ranked} (best first): the first that is free and lies over nobody's home, else the
     * first with nothing built where the hull goes, else null.
     */
    @org.jetbrains.annotations.Nullable
    static BlockPos choose(ServerLevel level, List<BlockPos> ranked, Box box) {
        BlockPos over = null;
        for (BlockPos p : ranked) {
            int found = look(level, p, box);
            if (found == FREE) return p;
            if (found == LIVED_UNDER && over == null) over = p;
        }
        return over;
    }

    public static final int FREE = 0, LIVED_UNDER = 1, BUILT = 2;

    /** What stands in or under a footprint: nothing, somebody's home below it, or something built where the hull goes. */
    static int look(ServerLevel level, BlockPos p, Box box) {
        int x0 = p.getX() + box.x0, z0 = p.getZ() + box.z0, x1 = p.getX() + box.x1, z1 = p.getZ() + box.z1;
        if (!inBorder(level, p, box)) return BUILT;
        int found = FREE;
        List<CompletableFuture<Optional<CompoundTag>>> reads = new ArrayList<>();
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++)
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) reads.add(level.getChunkSource().chunkMap.read(new ChunkPos(cx, cz)));
                else found = Math.max(found, look(chunk, box));
                if (found == BUILT) return BUILT;
            }
        for (var read : reads) {
            try {
                found = Math.max(found, read.get(20, TimeUnit.SECONDS).map(tag -> look(tag, box)).orElse(FREE));
            } catch (Exception e) {
                AllClear.LOGGER.warn("Could not read a chunk under {}: nobody can say it is free", p, e);
                return BUILT;
            }
            if (found == BUILT) return BUILT;
        }
        return found;
    }

    private static int look(LevelChunk chunk, Box box) {
        for (int y = SectionPos.blockToSectionCoord(box.y0); y <= SectionPos.blockToSectionCoord(box.y1); y++) {
            int i = chunk.getSectionIndexFromSectionY(y);
            if (i >= 0 && i < chunk.getSectionsCount() && !chunk.getSection(i).hasOnlyAir()) return BUILT;
        }
        return chunk.getInhabitedTime() > LIVED_IN ? LIVED_UNDER : FREE;
    }

    /** The same of a chunk as saved on disk. */
    static int look(CompoundTag chunk, Box box) {
        int from = SectionPos.blockToSectionCoord(box.y0), to = SectionPos.blockToSectionCoord(box.y1);
        if (anyBlock(chunk, from, to, name -> !name.equals("minecraft:air") && !name.equals("minecraft:cave_air") && !name.equals("minecraft:void_air"))) return BUILT;
        return chunk.getLong("InhabitedTime") > LIVED_IN ? LIVED_UNDER : FREE;
    }

    /** Whether a saved chunk holds a block with a name like this in its sections {@code from} to {@code to}. */
    public static boolean anyBlock(CompoundTag chunk, int from, int to, Predicate<String> name) {
        for (Tag t : chunk.getList("sections", Tag.TAG_COMPOUND)) {
            CompoundTag section = (CompoundTag) t;
            int y = section.getByte("Y");
            if (y < from || y > to) continue;
            ListTag palette = section.getCompound("block_states").getList("palette", Tag.TAG_COMPOUND);
            for (Tag b : palette) if (name.test(((CompoundTag) b).getString("Name"))) return true;
        }
        return false;
    }

    /** Tests: what a saved chunk says about a hull between two heights. */
    public static int lookSaved(CompoundTag chunk, int y0, int y1) {
        return look(chunk, new Box(0, 0, 15, 15, y0, y1));
    }

    /** Tests: the same places, looked at a tick at a time as a new world does it; the first of them if none will do. */
    public static BlockPos searchFor(ServerLevel level, List<BlockPos> ranked, int r, int y0, int y1) {
        var spots = ranked.stream().map(p -> new int[]{p.getX(), p.getZ()}).toList();
        var search = new Search(level, "Test", spots, List.of(new int[]{0, 0}), ranked.get(0).getY(), new Box(-r, -r, r, r, y0, y1), BlockPos.ZERO);
        BlockPos at = null;
        for (int n = 0; at == null && n < 100000; n++) at = search.step();
        return at;
    }

    /** Tests: the first of these places that will do, for a hull reaching {@code r} each way between two heights. */
    @org.jetbrains.annotations.Nullable
    public static BlockPos chooseFor(ServerLevel level, List<BlockPos> ranked, int r, int y0, int y1) {
        return choose(level, ranked, new Box(-r, -r, r, r, y0, y1));
    }
}

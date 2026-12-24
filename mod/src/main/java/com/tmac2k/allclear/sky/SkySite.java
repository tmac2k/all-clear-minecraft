package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.AllClear;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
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
        var border = level.getWorldBorder();
        if (!border.isWithinBounds(x0, z0) || !border.isWithinBounds(x1, z1)) return BUILT;       // nobody could reach it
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

    /** Tests: the first of these places that will do, for a hull reaching {@code r} each way between two heights. */
    @org.jetbrains.annotations.Nullable
    public static BlockPos chooseFor(ServerLevel level, List<BlockPos> ranked, int r, int y0, int y1) {
        return choose(level, ranked, new Box(-r, -r, r, r, y0, y1));
    }
}

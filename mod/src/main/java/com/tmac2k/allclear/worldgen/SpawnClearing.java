package com.tmac2k.allclear.worldgen;

import com.tmac2k.allclear.AllClear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Nobody lives where the lander came down. Other mods' structures are kept away from the crash site:
 * <ul>
 *   <li>nothing of theirs on the surface within {@link #SURFACE_RADIUS} blocks (a tavern once generated on the
 *       lander's own chunk);</li>
 *   <li>no village, or lone house with a villager or trader in it (structure tag {@link #VILLAGER_PLACES}),
 *       within {@link #VILLAGER_RADIUS} blocks, so the settlement is the first place with people in it.</li>
 * </ul>
 * Distances are from the crash site's chunk to the structure's starting chunk. Dungeons, mineshafts and the like
 * stay, and so does everything of ours. Checked as each structure is about to start
 * ({@code ChunkGeneratorMixin}) rather than with biome tags, which any mod loaded after us can add to.
 */
public final class SpawnClearing {
    public static final int SURFACE_RADIUS = 192, VILLAGER_RADIUS = 1000;
    public static final TagKey<Structure> VILLAGER_PLACES = TagKey.create(Registries.STRUCTURE, AllClear.id("villager_places"));

    /** The running world's overworld generator: every dimension shares the seed, so the seed can't tell them apart. */
    private static volatile ChunkGenerator overworld;

    private SpawnClearing() {}

    /** Called when the overworld loads, before any of its chunks generate. */
    public static void watch(ServerLevel level) {
        overworld = level.getChunkSource().getGenerator();
    }

    /** Whether {@code structure} must not start in this chunk. Called from the world generation threads. */
    public static boolean refuses(ChunkGenerator generator, Holder<Structure> structure, long seed, ChunkPos chunk) {
        if (generator != overworld) return false;
        return Anchors.block(seed, Anchors.CRASH_SITE).filter(crash -> refuses(structure, crash, chunk)).isPresent();
    }

    /** The rule itself, for a crash site at {@code crash}. */
    public static boolean refuses(Holder<Structure> structure, BlockPos crash, ChunkPos chunk) {
        long dx = chunk.getMiddleBlockX() - crash.getX(), dz = chunk.getMiddleBlockZ() - crash.getZ(), d2 = dx * dx + dz * dz;
        if (d2 >= (long) VILLAGER_RADIUS * VILLAGER_RADIUS) return false;
        if (structure.unwrapKey().map(k -> k.location().getNamespace().equals(AllClear.MODID)).orElse(true)) return false;
        if (structure.is(VILLAGER_PLACES)) return true;
        return d2 < (long) SURFACE_RADIUS * SURFACE_RADIUS && !underground(structure.value().step());
    }

    private static boolean underground(GenerationStep.Decoration step) {
        return step == GenerationStep.Decoration.UNDERGROUND_STRUCTURES || step == GenerationStep.Decoration.UNDERGROUND_DECORATION
                || step == GenerationStep.Decoration.STRONGHOLDS;
    }
}

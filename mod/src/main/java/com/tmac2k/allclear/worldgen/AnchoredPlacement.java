package com.tmac2k.allclear.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * Places a structure set exactly once per world, at one of the {@link Anchors}. It extends random
 * spread only so that {@code /locate} (which understands random spread) finds the one spot: its single
 * "cell" is huge and always points at the anchor.
 */
public class AnchoredPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<AnchoredPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> placementCodec(i)
            .and(Codec.STRING.fieldOf("anchor").forGetter(AnchoredPlacement::anchor))
            .apply(i, AnchoredPlacement::new));

    private static final ChunkPos NOWHERE = new ChunkPos(1_800_000, 1_800_000);
    private final String anchor;

    public AnchoredPlacement(Vec3i locateOffset, FrequencyReductionMethod reduction, float frequency, int salt,
                             Optional<ExclusionZone> exclusion, String anchor) {
        super(locateOffset, reduction, frequency, salt, exclusion, 4096, 1, RandomSpreadType.LINEAR);
        this.anchor = anchor;
    }

    public String anchor() {
        return anchor;
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int regionX, int regionZ) {
        return Anchors.get(seed, anchor).orElse(NOWHERE);
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
        return Anchors.get(state.getLevelSeed(), anchor).map(c -> c.x == x && c.z == z).orElse(false);
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModWorldgen.ANCHORED.get();
    }
}

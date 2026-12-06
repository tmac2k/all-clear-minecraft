package com.tmac2k.allclear.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Every All Clear structure: a {@link Layouts layout} (named in the structure JSON) lays out
 * {@link BuildPiece}s around the chunk the placement picked.
 */
public class SetPieceStructure extends Structure {
    public static final MapCodec<SetPieceStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("layout").forGetter(s -> s.layout)
    ).apply(i, SetPieceStructure::new));

    private final String layout;

    public SetPieceStructure(StructureSettings settings, String layout) {
        super(settings);
        this.layout = layout;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        Layouts.Layout l = Layouts.get(layout);
        return l == null ? Optional.empty() : l.place(ctx);
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.SET_PIECE.get();
    }
}

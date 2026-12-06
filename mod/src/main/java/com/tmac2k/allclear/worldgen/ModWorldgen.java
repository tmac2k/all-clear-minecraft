package com.tmac2k.allclear.worldgen;

import com.tmac2k.allclear.AllClear;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers the structure type, piece type and placement type every All Clear structure uses. */
public final class ModWorldgen {
    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, AllClear.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, AllClear.MODID);
    private static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, AllClear.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<SetPieceStructure>> SET_PIECE =
            TYPES.register("set_piece", () -> () -> SetPieceStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> BUILD_PIECE =
            PIECES.register("build", () -> (StructurePieceType.ContextlessType) tag -> new BuildPiece(null, tag));
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<AnchoredPlacement>> ANCHORED =
            PLACEMENTS.register("anchored", () -> () -> AnchoredPlacement.CODEC);

    private static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, AllClear.MODID);
    /** The crew trail from the crash site to the settlement. */
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, CrewTrailFeature> CREW_TRAIL =
            FEATURES.register("crew_trail", () -> new CrewTrailFeature(
                    net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.CODEC));

    private ModWorldgen() {}

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        TYPES.register(modBus);
        PIECES.register(modBus);
        PLACEMENTS.register(modBus);
    }
}

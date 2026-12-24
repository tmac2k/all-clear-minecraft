package com.tmac2k.allclear.mixin;

import com.tmac2k.allclear.worldgen.SpawnClearing;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps other mods' villages and buildings away from the crash site ({@link SpawnClearing}). */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void allclear$spawnClearing(StructureSet.StructureSelectionEntry entry, StructureManager manager, RegistryAccess registries,
                                        RandomState random, StructureTemplateManager templates, long seed, ChunkAccess chunk,
                                        ChunkPos pos, SectionPos section, CallbackInfoReturnable<Boolean> cir) {
        if (SpawnClearing.refuses((ChunkGenerator) (Object) this, entry.structure(), seed, pos)) cir.setReturnValue(false);
    }
}

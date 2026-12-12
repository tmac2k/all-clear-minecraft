package com.tmac2k.allclear.mixin.client;

import com.tmac2k.allclear.client.ShaderGlow;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Adds our lights to the block ID map Iris builds from the shader pack's block.properties (ShaderGlow). Iris is
 * optional: this lives in its own mixin config (allclear.iris.mixins.json, not required), so without Iris it is
 * skipped.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings", remap = false)
public class IrisBlockIdsMixin {
    @ModifyVariable(method = "setBlockStateIds", at = @At("HEAD"), argsOnly = true, remap = false)
    private Object2IntMap<BlockState> allclear$addGlow(Object2IntMap<BlockState> ids) {
        return ShaderGlow.extend(ids);
    }
}

package com.tmac2k.allclear.mixin.client;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tmac2k.allclear.AllClear;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.internal.BrandingControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Title screen, bottom left: "All Clear 0.Y.X" above the Minecraft and NeoForge lines. The version is the
 * installed mod's own (mod_version in gradle.properties), so a release needs no change here. Cosmetic, so
 * a NeoForge change that breaks the hook must not stop the game (require = 0).
 */
@Mixin(value = BrandingControl.class, remap = false)
public abstract class BrandingControlMixin {
    @ModifyExpressionValue(
            method = "computeBranding",
            at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableList;builder()Lcom/google/common/collect/ImmutableList$Builder;"),
            require = 0)
    private static ImmutableList.Builder<String> allclear$addVersion(ImmutableList.Builder<String> lines) {
        ModList.get().getModContainerById(AllClear.MODID)
                .ifPresent(mod -> lines.add("All Clear " + mod.getModInfo().getVersion()));
        return lines;
    }
}

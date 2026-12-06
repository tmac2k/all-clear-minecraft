package com.tmac2k.allclear.mixin.client;

import com.tmac2k.allclear.client.menu.MenuArt;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ALL CLEAR artwork instead of the spinning vanilla panorama behind every menu. */
@Mixin(PanoramaRenderer.class)
public abstract class PanoramaRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void allclear$drawMenuArt(GuiGraphics guiGraphics, int width, int height, float fade, float partialTick, CallbackInfo ci) {
        MenuArt.drawBackground(guiGraphics, width, height);
        ci.cancel();
    }
}

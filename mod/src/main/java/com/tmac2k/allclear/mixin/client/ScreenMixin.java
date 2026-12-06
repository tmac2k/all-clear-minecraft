package com.tmac2k.allclear.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Outside a world the menu artwork stays sharp: no blur pass over it (the darkened menu background
 * keeps text readable). In a world the vanilla blur of the game behind the pause menu is unchanged.
 */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Inject(method = "renderBlurredBackground", at = @At("HEAD"), cancellable = true)
    private void allclear$noBlurOverMenuArt(float partialTick, CallbackInfo ci) {
        if (Minecraft.getInstance().level == null) ci.cancel();
    }
}

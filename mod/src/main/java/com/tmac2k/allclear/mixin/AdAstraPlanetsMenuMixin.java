package com.tmac2k.allclear.mixin;

import com.tmac2k.allclear.story.FlightHome;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stage 16, the flight home: once the last night is over, the player's rocket counts as tier 2 on Ad Astra's planet
 * screen (Mars and nothing past it), for the one flight home. Ad Astra isn't in the dev run, hence {@link Pseudo}.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.menus.PlanetsMenu", remap = false)
public abstract class AdAstraPlanetsMenuMixin {
    @Shadow(remap = false) @Final protected Player player;

    @Inject(method = "tier", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void allclear$homeTier(CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValue() < 2 && FlightHome.marsCleared(player)) cir.setReturnValue(2);
    }
}

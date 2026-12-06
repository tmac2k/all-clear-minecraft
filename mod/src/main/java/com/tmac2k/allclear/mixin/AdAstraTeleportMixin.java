package com.tmac2k.allclear.mixin;

import com.tmac2k.allclear.story.FlightHome;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stage 16, the flight home: Ad Astra's server check on a landing ({@code ModUtils.canTeleportToPlanet}) compares the
 * rocket's tier with the planet's. A player cleared for the flight home may land on Mars from a rocket of any tier.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.utils.ModUtils", remap = false)
public abstract class AdAstraTeleportMixin {
    @Inject(method = "canTeleportToPlanet", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void allclear$homeToMars(Player player, @Coerce Object planet, CallbackInfoReturnable<Boolean> cir) {
        if (player != null && player.containerMenu != null
                && player.containerMenu.getClass().getSimpleName().equals("PlanetsMenu")
                && FlightHome.marsClearedFor(player, planet)) cir.setReturnValue(true);
    }
}

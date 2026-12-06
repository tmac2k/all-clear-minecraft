package com.tmac2k.allclear.mixin;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.cobalt.network.NetworkHandler;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Immersive Aircraft sends its upgrade table to every player who joins. A GameTest mock player's connection
 * never negotiated that channel, so NeoForge throws and the test fails. Real clients always have the channel
 * (the mod is required on both sides), so skipping the send when it is missing changes nothing in play.
 */
@Mixin(value = NetworkHandler.class, remap = false)
public abstract class ImmersiveAircraftNetworkMixin {
    @Inject(method = "sendToPlayer", at = @At("HEAD"), cancellable = true, require = 0)
    private static void allclear$skipUnnegotiated(Message message, ServerPlayer player, CallbackInfo ci) {
        if (player.connection == null || !player.connection.hasChannel(message.type())) ci.cancel();
    }
}

package com.tmac2k.allclear.mixin;

import com.tmac2k.allclear.story.FlightHome;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stage 16, the last night: Marian's launch window opens at first light. Until then a rocket with that player aboard
 * won't start its countdown, so the night can't be skipped by leaving.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.entities.vehicles.Rocket", remap = false)
public abstract class AdAstraRocketMixin {
    @Inject(method = "initiateLaunchSequence", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void allclear$holdForFirstLight(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide) return;
        for (Entity e : self.getPassengers()) {
            if (e instanceof ServerPlayer p && FlightHome.holdLaunch(p)) {
                p.displayClientMessage(Component.translatable("message.allclear.flight.hold").withStyle(ChatFormatting.GOLD), true);
                ci.cancel();
                return;
            }
        }
        // The countdown starts: Burn, for the flight home and each kind of rocket's first launch.
        String rocket = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(self.getType()).getPath();
        for (Entity e : self.getPassengers()) {
            if (e instanceof ServerPlayer p) com.tmac2k.allclear.story.MusicCues.launch(p, rocket);
        }
    }
}

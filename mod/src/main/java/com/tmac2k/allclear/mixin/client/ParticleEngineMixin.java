package com.tmac2k.allclear.mixin.client;

import com.tmac2k.allclear.client.StorySettings;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** E S9: Reduce flashes drops white flash particles on this client (the perimeter shot, STEWARD's bolt, fireworks). */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void allclear$noFlash(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
        if (options.getType() == ParticleTypes.FLASH && StorySettings.reduceFlashes()) cir.setReturnValue(null);
    }
}

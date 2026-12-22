package com.tmac2k.allclear.mixin.client;

import com.tmac2k.allclear.client.cinematic.ClientCinematics;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The world is inaudible under the opening cinematic and fades in with the picture afterwards. Music (the
 * cinematic's own sound) and Master (button clicks) are left alone, and so are the player's volume settings.
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    /** Never exactly 0: the engine refuses to start a silent sound, so a loop begun under the cinematic would stay lost. */
    @Unique private static final float ALLCLEAR$INAUDIBLE = 0.0001F;

    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Shadow
    private float calculateVolume(SoundInstance sound) {
        throw new AssertionError();
    }

    @Unique private float allclear$appliedGain = 1F;

    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true)
    private void allclear$underCinematic(float volume, SoundSource source, CallbackInfoReturnable<Float> cir) {
        if (source == SoundSource.MUSIC || source == SoundSource.MASTER) return;
        float gain = ClientCinematics.worldSoundGain();
        float v = cir.getReturnValueF();
        if (gain < 1F && v > 0F) cir.setReturnValue(Math.min(v, Math.max(ALLCLEAR$INAUDIBLE, v * gain)));
    }

    /**
     * Only ticking sounds have their volume refreshed by the engine, so sounds already playing are brought to
     * the new level here. Not updateCategoryVolume: that stops every sound that happens to be at 0.
     */
    @Inject(method = "tickNonPaused", at = @At("HEAD"))
    private void allclear$applyGain(CallbackInfo ci) {
        float gain = ClientCinematics.worldSoundGain();
        if (gain == allclear$appliedGain) return;
        allclear$appliedGain = gain;
        instanceToChannel.forEach((sound, handle) -> {
            if (sound.getSource() == SoundSource.MUSIC || sound.getSource() == SoundSource.MASTER) return;
            float v = calculateVolume(sound);
            handle.execute(channel -> channel.setVolume(v));
        });
    }
}

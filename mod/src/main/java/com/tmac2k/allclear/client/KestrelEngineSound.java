package com.tmac2k.allclear.client;

import com.tmac2k.allclear.flyer.KestrelEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * The Kestrel's engine: Create Propulsion's thruster loop (the same rockets as the scout lander), following
 * the aircraft, louder and higher with engine power and swelling when the landing thrusters fire. It starts
 * when the engine (or the landing thrusters) comes up and ends with the thruster cut-off sound. The pilot
 * also hears the thruster start-up, which Immersive Aircraft plays as the engine-start sound.
 */
public final class KestrelEngineSound extends AbstractTickableSoundInstance {
    private static final float START = 0.05F;
    private static final float STOP = 0.03F;

    private final KestrelEntity kestrel;

    private KestrelEngineSound(KestrelEntity kestrel, SoundEvent loop) {
        super(loop, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.kestrel = kestrel;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0001F;
        follow();
    }

    /** Called every client tick from {@link KestrelEntity#tick()}. */
    public static void tick(KestrelEntity kestrel) {
        KestrelEngineSound sound = kestrel.engineSoundInstance() instanceof KestrelEngineSound s ? s : null;
        float drive = drive(kestrel);
        boolean running = sound != null && !sound.isStopped();
        if (!running && drive > START && !kestrel.isRemoved()) {
            sound = new KestrelEngineSound(kestrel, kestrel.thrusterLoop());
            kestrel.setEngineSoundInstance(sound);
            Minecraft.getInstance().getSoundManager().play(sound);
        } else if (running && (drive < STOP || kestrel.isRemoved())) {
            sound.stop();
            kestrel.setEngineSoundInstance(null);
            kestrel.level().playLocalSound(kestrel.getX(), kestrel.getY() + 0.7, kestrel.getZ(),
                    kestrel.thrusterOff(), SoundSource.NEUTRAL, 0.8F, 1.0F, false);
        }
    }

    private static float drive(KestrelEntity kestrel) {
        return Math.max(kestrel.getEnginePower(), kestrel.cushion() * 0.8F);
    }

    private void follow() {
        this.x = kestrel.getX();
        this.y = kestrel.getY() + 0.7;
        this.z = kestrel.getZ();
    }

    @Override
    public void tick() {
        if (kestrel.isRemoved()) {
            stop();
            return;
        }
        follow();
        float power = kestrel.getEnginePower();
        float boost = kestrel.cushion();
        float drive = Math.max(power, boost);
        // Over 1 only widens the range (loudness caps at 1): at full power it carries ~40 blocks, not 16.
        this.volume = Math.max(0.0001F, 0.3F + 2.2F * drive);
        this.pitch = 0.8F + 0.3F * power + 0.15F * boost;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}

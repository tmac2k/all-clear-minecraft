package com.tmac2k.allclear.client.cinematic;

import com.tmac2k.allclear.cinematic.CinematicDefinition;
import com.tmac2k.allclear.client.StorySettings;
import com.tmac2k.allclear.story.MusicContext;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * The cinematic's optional sound: a looping bed and a one-shot signal cue on the scenes the JSON lists.
 * The bed is the score track the JSON names (The Recall for Act 0), or the plain ambient bed when our
 * music is off or the track is missing. Both play in the Music category (so Minecraft's Music slider applies) times the
 * cinematic's own volume. Only the instances started here are ever stopped; nothing else is touched.
 * If the sounds are missing the cinematic simply runs silent.
 *
 * <p>Pausing fades the bed down and back up rather than stopping it (a stopped stream would restart
 * from the top). There is no voiceover; {@link #onScene} is where per-scene localized voice lines would
 * be started later.
 */
final class CinematicAudio {
    private static final float AMBIENT_LEVEL = 0.55F;
    /** A score track as the bed: its own mix level (the music jar sets 0.4), so it is as loud as on the title screen. */
    private static final float SCORE_LEVEL = 1.0F;
    private static final float SIGNAL_LEVEL = 0.7F;
    /** Volume change per sound tick (20 per second): a full fade takes about a second. */
    private static final float FADE_STEP = 0.05F;

    private final Minecraft mc;
    @Nullable private final SoundEvent ambientEvent;
    private final float ambientLevel;
    @Nullable private final SoundEvent signalEvent;
    private final Set<String> signalScenes;
    @Nullable private Ambient ambient;
    @Nullable private SoundInstance signal;
    /** Scene visits that already played the cue (index * 1000 + visit), so a cue never doubles up. */
    private final Set<Integer> cued = new HashSet<>();
    private int visit;
    private boolean paused;
    private boolean stopped;

    CinematicAudio(Minecraft mc, CinematicDefinition.Audio audio) {
        this.mc = mc;
        // The score's track (The Recall) is the bed, unless our music is off or the track isn't there.
        SoundEvent score = StorySettings.music() == MusicContext.Mode.OFF ? null : event(audio.score());
        this.ambientEvent = score != null ? score : event(audio.music());
        this.ambientLevel = score != null ? SCORE_LEVEL : AMBIENT_LEVEL;
        this.signalEvent = event(audio.signal());
        this.signalScenes = audio.signalSceneIds();
    }

    @Nullable
    private SoundEvent event(@Nullable String id) {
        if (id == null) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || mc.getSoundManager().getSoundEvent(rl) == null) return null;
        return SoundEvent.createVariableRangeEvent(rl);
    }

    /** The cinematic's own volume, 0–1 (0 when its audio is turned off). */
    private static float userGain() {
        return CinematicSettings.audio() ? CinematicSettings.volume() / 100F : 0F;
    }

    void start() {
        if (stopped || ambientEvent == null || ambient != null) return;
        ambient = new Ambient(ambientEvent, ambientLevel);
        mc.getSoundManager().play(ambient);
    }

    /** A new scene began (also after Back). Plays the signal cue once per visit to a cue scene. */
    void onScene(int index, String sceneId) {
        visit++;
        if (stopped || signalEvent == null || !signalScenes.contains(sceneId) || userGain() <= 0F) return;
        if (!cued.add(index * 1000 + visit)) return;
        SoundManager sm = mc.getSoundManager();
        if (signal != null) sm.stop(signal);
        signal = new SimpleSoundInstance(signalEvent.getLocation(), SoundSource.MUSIC, SIGNAL_LEVEL * userGain(), 1.0F,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true);
        sm.play(signal);
    }

    /** Fade the bed toward {@code level} (0–1) of its normal volume, e.g. down for the final fade. */
    void setLevel(float level) {
        if (ambient != null) ambient.target = paused ? 0F : Math.max(0F, Math.min(1F, level));
    }

    void pause() {
        paused = true;
        if (ambient != null) ambient.target = 0F;
        if (signal != null) {
            mc.getSoundManager().stop(signal);
            signal = null;
        }
    }

    void resume() {
        paused = false;
        if (ambient != null) ambient.target = 1F;
    }

    /** Stop everything this cinematic started. Safe to call more than once. */
    void stop() {
        stopped = true;
        SoundManager sm = mc.getSoundManager();
        if (ambient != null) {
            ambient.finish();
            sm.stop(ambient);
            ambient = null;
        }
        if (signal != null) {
            sm.stop(signal);
            signal = null;
        }
    }

    /** The looping bed: follows {@link #target} and the user volume smoothly, every sound tick. */
    private static final class Ambient extends AbstractTickableSoundInstance {
        float target = 1F;
        float level = 0F;
        private final float full;

        Ambient(SoundEvent event, float full) {
            super(event, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.full = full;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.0001F;
        }

        @Override
        public void tick() {
            if (level < target) level = Math.min(target, level + FADE_STEP);
            else if (level > target) level = Math.max(target, level - FADE_STEP);
            this.volume = Math.max(0.0001F, full * level * userGain());
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        void finish() {
            stop();
        }
    }
}

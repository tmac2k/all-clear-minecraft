package com.tmac2k.allclear.story;

import com.tmac2k.allclear.cinematic.Act0Server;
import com.tmac2k.allclear.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;

/**
 * The recall tone (game plan 11.1): the four-note signal that called the Pilgrim home, played at the
 * story's key moments so the player learns it and hears it change. Built from vanilla note-block bells
 * (sounds.json, {@code story.recall.*}), one note at a time through {@link Scenes}, heard only by the
 * player it is for.
 *
 * <ul>
 *   <li>{@link Variant#WAKE}: soft and slow, a memory of the signal, when the player wakes.</li>
 *   <li>{@link Variant#RECALL}: the signal itself, when the radio answers the first report.</li>
 *   <li>{@link Variant#WRONG}: the same notes with the last one flat, at the reveal.</li>
 *   <li>{@link Variant#WARM}: doubled by chimes and resolved upward, at first real contact with Marian.</li>
 *   <li>{@link Variant#END} / {@link Variant#END_DARK}: slowed down, at the endings (too late gets the flat one),
 *   played by {@link Endings} with the ending's title.</li>
 * </ul>
 */
public final class Motif {
    private Motif() {}

    /** A in the bell's range: the note-block bell sample is F#, so 2^(-9/12). Every interval is from here. */
    static final float BASE = 0.5946F;

    public enum Variant {
        WAKE(0.45F, new int[] {0, 7, 5, 12}, new int[] {0, 9, 18, 30}, false, false),
        RECALL(0.7F, new int[] {0, 7, 5, 12}, new int[] {0, 5, 10, 16}, false, true),
        WRONG(0.7F, new int[] {0, 7, 5, 11},new int[] {0, 5, 10, 18}, false, false),
        WARM(0.7F, new int[] {0, 7, 5, 12, 19}, new int[] {0, 5, 10, 16, 26}, true, true),
        END(0.6F, new int[] {0, 7, 5, 12}, new int[] {0, 8, 16, 28}, true, true),
        END_DARK(0.6F, new int[] {-1, 6, 4, 10}, new int[] {0, 8, 16, 30}, false, false);

        final float volume;
        final int[] semitones;
        final int[] ticks;
        /** Every note doubled an octave up by the ice chime (otherwise only the last note is). */
        final boolean chimes;
        /** Opens on a soft beacon swell. */
        final boolean swell;

        Variant(float volume, int[] semitones, int[] ticks, boolean chimes, boolean swell) {
            this.volume = volume;
            this.semitones = semitones;
            this.ticks = ticks;
            this.chimes = chimes;
            this.swell = swell;
        }

        public int notes() {
            return semitones.length;
        }

        /** Ticks from the first note to the last. */
        public int length() {
            return ticks[ticks.length - 1];
        }

        float pitch(int note) {
            return clampPitch(BASE * (float) Math.pow(2.0, semitones[note] / 12.0));
        }
    }

    /**
     * The story events that sound the motif instead of {@link Story#sting}'s bell. Endings return null: their
     * motif ({@link Variant#END} / {@link Variant#END_DARK}) is played by {@link Endings} with the ending's title.
     */
    public static Variant forEvent(String event) {
        return switch (event) {
            case "the_reveal" -> Variant.WRONG;
            case "marian_contact" -> Variant.WARM;
            default -> null;
        };
    }

    /** Where the motif is heard: the Jukebox/Note Blocks slider (it is music made of note-block bells). */
    static final SoundSource SOURCE = SoundSource.RECORDS;

    /** Server tick when each player's current motif ends, so two never play over each other. */
    private static final Map<UUID, Long> BUSY_UNTIL = new HashMap<>();
    /** Notes each player has been played (for the game test; cleared with the scenes). */
    private static final Map<UUID, Integer> HEARD = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(Motif::onHandoff);
    }

    /**
     * Plays a variant to one player. Returns false (and plays nothing) while another motif is still
     * sounding for them.
     */
    public static boolean play(ServerPlayer player, Variant v) {
        long now = player.server.getTickCount();
        Long busy = BUSY_UNTIL.get(player.getUUID());
        if (busy != null && busy > now) return false;
        BUSY_UNTIL.put(player.getUUID(), now + v.length() + 10);
        if (v.swell) player.playNotifySound(ModSounds.RECALL_SWELL.get(), SOURCE, v.volume * 0.5F, 1.0F);
        for (int i = 0; i < v.notes(); i++) {
            int note = i;
            boolean last = i == v.notes() - 1;
            Runnable sound = () -> {
                player.playNotifySound(ModSounds.RECALL_TONE.get(), SOURCE, v.volume, v.pitch(note));
                if (v.chimes || last)
                    player.playNotifySound(ModSounds.RECALL_SHIMMER.get(), SOURCE,v.volume * 0.45F, clampPitch(v.pitch(note) * 2F));
                HEARD.merge(player.getUUID(), 1, Integer::sum);
            };
            if (v.ticks[i] == 0) sound.run();
            else Scenes.after(player, v.ticks[i], sound);
        }
        return true;
    }

    /**
     * Waking: a new player is usually under the opening cinematic when "wake" is awarded, so the motif
     * waits for the handoff ({@link #onHandoff}). Without the cinematic it plays once the world is up.
     */
    static void onWake(ServerPlayer player) {
        Scenes.after(player, 60, () -> {
            if (!Act0Server.isWatching(player)) play(player, Variant.WAKE);
        });
    }

    private static void onHandoff(Act0Server.Act0HandoffEvent event) {
        ServerPlayer player = event.getPlayer();
        if (player != null) Scenes.after(player, 50, () -> play(player, Variant.WAKE));
    }

    /** True while a motif is still sounding for this player. */
    public static boolean busy(ServerPlayer player) {
        Long busy = BUSY_UNTIL.get(player.getUUID());
        return busy != null && busy > player.server.getTickCount();
    }

    /** Notes this player has been played since the scenes were last cleared (game tests). */
    public static int heard(ServerPlayer player) {
        return HEARD.getOrDefault(player.getUUID(), 0);
    }

    static void forget(UUID id) {
        BUSY_UNTIL.remove(id);
    }

    static void clearAll() {
        BUSY_UNTIL.clear();
        HEARD.clear();
    }

    private static float clampPitch(float p) {
        return Math.max(0.5F, Math.min(2.0F, p));
    }
}

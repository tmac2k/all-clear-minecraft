package com.tmac2k.allclear.cinematic;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * One still-image scene of a {@link CinematicDefinition}. All times are milliseconds from the start
 * of the scene, and every fade, caption and end card happens inside {@link #durationMs()}.
 *
 * @param texture fully qualified texture id, e.g. {@code allclear:textures/cinematic/act0/01.png}
 * @param overlayKeys lines of the terminal / mission / bulletin panel (scenes with a panel overlay only)
 * @param overlayTitleKey heading of that panel, or null
 * @param overlayAnchor which side the panel sits on when the screen is wide enough
 * @param titleCardKey large title shown over the scene (the final ALL CLEAR), or null
 * @param endCard full-screen text card at the end of the scene (FORTY YEARS LATER), or null
 * @param blackHoldMs the scene opens on black and holds it this long before {@code fadeInMs} begins
 *     (the pause between Welcome Home and The Aftermath); 0 for none
 * @param captions the narration shown as separate lines, one after another, each in its own window
 *     (The Aftermath); empty to show {@code narrationKey} as one caption. With captions,
 *     {@code narrationKey} is still what screen readers say for the scene.
 * @param ambientLevel how loud the ambient bed plays under this scene, 0–1 of its normal level; it
 *     eases to the next scene's level during this scene's closing fade
 */
public record CinematicScene(
        String id,
        String texture,
        int durationMs,
        int fadeInMs,
        int fadeOutMs,
        String titleKey,
        String locationKey,
        String narrationKey,
        Overlay overlay,
        Planet planet,
        Motion motion,
        int narrationStartMs,
        int narrationEndMs,
        List<String> overlayKeys,
        @Nullable String overlayTitleKey,
        Anchor overlayAnchor,
        @Nullable String titleCardKey,
        @Nullable EndCard endCard,
        int blackHoldMs,
        List<Caption> captions,
        float ambientLevel) {

    /** How long captions take to fade in or out. */
    public static final int CAPTION_FADE_MS = 400;

    /**
     * The opening title (ACT 0, THE RECALL) is gone by this point in the first scene. That scene's
     * caption must not start before it, or the history narration is drawn under the title (fun review 22).
     */
    public static final int OPENING_TITLE_END_MS = 3600;
    /** How long the opening title takes to fade out, ending at {@link #OPENING_TITLE_END_MS}. */
    public static final int OPENING_TITLE_FADE_MS = 600;

    public enum Overlay {
        ARCHIVE("archive"), ARCHIVE_BULLETIN("archive_bulletin"), NARRATIVE("narrative"), TRANSMISSION("transmission"),
        MISSION("mission"), FINAL_TRANSMISSION("final_transmission");

        public final String json;

        Overlay(String json) {
            this.json = json;
        }

        /** The Earth history scenes: light scanlines and vignette (none with reduced motion), ARCHIVE tag. */
        public boolean archival() {
            return this == ARCHIVE || this == ARCHIVE_BULLETIN;
        }

        /** Scenes with a side panel of {@code overlayKeys}: terminal, mission or archive bulletin. */
        public boolean hasPanel() {
            return this == TRANSMISSION || this == MISSION || this == FINAL_TRANSMISSION || this == ARCHIVE_BULLETIN;
        }

        /**
         * An archive bulletin: quoted, incomplete reports rather than terminal output, so the lines are
         * bulleted, read in caption colour and fade in gently instead of typing out.
         */
        public boolean bulletin() {
            return this == ARCHIVE_BULLETIN;
        }

        @Nullable
        public static Overlay byJson(String s) {
            for (Overlay o : values()) if (o.json.equals(s)) return o;
            return null;
        }
    }

    public enum Planet {
        EARTH("earth"), MARS("mars"), NONE("none");

        public final String json;

        Planet(String json) {
            this.json = json;
        }

        @Nullable
        public static Planet byJson(String s) {
            for (Planet p : values()) if (p.json.equals(s)) return p;
            return null;
        }
    }

    public enum Anchor {
        LEFT("left"), RIGHT("right");

        public final String json;

        Anchor(String json) {
            this.json = json;
        }

        @Nullable
        public static Anchor byJson(String s) {
            for (Anchor a : values()) if (a.json.equals(s)) return a;
            return null;
        }
    }

    public enum MotionPreset {
        STATIC("static"), SLOW_PUSH("slow_push"), SLOW_PULL("slow_pull"), SLOW_PAN("slow_pan");

        public final String json;

        MotionPreset(String json) {
            this.json = json;
        }

        @Nullable
        public static MotionPreset byJson(String s) {
            for (MotionPreset m : values()) if (m.json.equals(s)) return m;
            return null;
        }
    }

    /** Ken Burns motion: scale from 1.0 up to {@code maxScale}, pan at most {@code maxPanFraction} of the frame. */
    public record Motion(MotionPreset preset, double maxScale, double maxPanFraction) {
        public static final Motion NONE = new Motion(MotionPreset.STATIC, 1.0, 0.0);
    }

    /** One line of sequential narration, on screen from {@code startMs} to {@code endMs} (scene time). */
    public record Caption(String key, int startMs, int endMs) {}

    /** The caption windows to draw: the {@link #captions()}, or the single narration caption. */
    public List<Caption> captionBeats() {
        return captions.isEmpty() ? List.of(new Caption(narrationKey, narrationStartMs, narrationEndMs)) : captions;
    }

    /** When the opening fade from black starts (after any {@link #blackHoldMs()}). */
    public int fadeInStartMs() {
        return blackHoldMs;
    }

    /** A text card that takes the last {@code durationMs} of its scene. */
    public record EndCard(String textKey, int durationMs) {}

    /** When the end card starts, or the scene length when there is none (scene 03_last_goodbye: 13200). */
    public int endCardStartMs() {
        return endCard == null ? durationMs : durationMs - endCard.durationMs();
    }

    /** When the closing fade starts. */
    public int fadeOutStartMs() {
        return durationMs - fadeOutMs;
    }

    /**
     * Where Continue jumps to: the end card if there is one, otherwise the closing fade. The scene
     * then plays out from there, so a skipped-ahead scene still fades properly.
     */
    public int advanceTargetMs() {
        return Math.min(endCardStartMs(), fadeOutStartMs());
    }

    /**
     * On screens too small to show a panel and the caption together, the panel shows first and the
     * caption takes over at this time. The narration window is shared by how much text each has
     * (characters), never less than a quarter of it for either, so a long panel over a short caption
     * (the final transmission) gets the reading time it needs.
     */
    public long splitAtMs(int panelChars, int captionChars) {
        int window = narrationEndMs - narrationStartMs;
        double share = panelChars + captionChars <= 0 ? 0.5 : panelChars / (double) (panelChars + captionChars);
        share = Math.max(0.25, Math.min(0.75, share));
        return narrationStartMs + Math.round(window * share);
    }

    /**
     * Manual advance holds the scene here, with the caption fully visible, until the player
     * continues. Never later than {@link #advanceTargetMs()}.
     */
    public int manualHoldMs() {
        int hold = Math.max(narrationStartMs + CAPTION_FADE_MS, narrationEndMs - CAPTION_FADE_MS);
        return Math.min(hold, advanceTargetMs());
    }
}

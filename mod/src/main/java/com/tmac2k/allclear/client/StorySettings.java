package com.tmac2k.allclear.client;

import com.tmac2k.allclear.story.MusicContext;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Story settings for this player, saved in {@code config/allclear-story-client.toml}. */
public final class StorySettings {
    private StorySettings() {}

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue THOUGHTS, CHAT_ECHO, SUIT_GLOW, ENDING_HEARD, CARD_PINNED;
    private static final ModConfigSpec.EnumValue<MusicContext.Mode> MUSIC;
    private static final ModConfigSpec.EnumValue<Guidance> GUIDANCE;
    // E S9: comfort
    private static final ModConfigSpec.EnumValue<CaptionSize> CAPTION_SIZE;
    private static final ModConfigSpec.EnumValue<CaptionTime> CAPTION_TIME;
    private static final ModConfigSpec.EnumValue<SpeakerCue> SPEAKER_CUE;
    private static final ModConfigSpec.BooleanValue REDUCE_FLASHES, REDUCE_MOTION, READINESS_LINE;
    private static final ModConfigSpec.EnumValue<RingMode> SOUND_RING;
    private static final ModConfigSpec.BooleanValue GRAPHICS_CHOSEN;   // E S7 part 2

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        THOUGHTS = b.comment("Show your character's thoughts above the hotbar.").define("thoughts", true);
        CHAT_ECHO = b.comment("Also put each thought in chat, so it can be scrolled back.").define("thoughtsInChat", true);
        SUIT_GLOW = b.comment("Ore armour: visors, glow lines and lights render at full brightness. Turn off if a shader pack overblooms them.").define("suitArmourGlow", true);
        MUSIC = b.comment("All Clear's music: ALL (the score everywhere it belongs), STORY_ONLY (the fights and endings; vanilla music elsewhere),",
                        "OFF (vanilla music only). Minecraft's Music slider applies to all of it.")
                .defineEnum("music", MusicContext.Mode.ALL);
        ENDING_HEARD = b.comment("Set once you have heard an ending: the title screen's music changes. Set false to hear the start again.")
                .define("endingHeard", false);
        GUIDANCE = b.comment("Visor guidance: ALL (the objective card and the distance marker), MARKERS (the marker only), OFF.")
                .defineEnum("guidance", Guidance.ALL);
        CARD_PINNED = b.comment("Keep the objective card on screen instead of fading it after a few seconds. The objective key (O) toggles this.")
                .define("objectiveCardPinned", true);
        b.push("comfort");
        CAPTION_SIZE = b.comment("Size of the thought and line captions: SMALL, MEDIUM or LARGE.").defineEnum("captionSize", CaptionSize.MEDIUM);
        CAPTION_TIME = b.comment("How long a caption stays: NORMAL, LONG or LONGER (never less than enough to read it).").defineEnum("captionTime", CaptionTime.NORMAL);
        SPEAKER_CUE = b.comment("A mark before each spoken line, so voices don't rely on colour: OFF, MARK (shapes) or NAME.").defineEnum("speakerCue", SpeakerCue.MARK);
        REDUCE_FLASHES = b.comment("No white flashes: no flash particles, a steady perimeter beam and a slow STEWARD core instead of a strobe.").define("reduceFlashes", false);
        REDUCE_MOTION = b.comment("Reduce motion: the cinematic's reduced motion, and no camera shake anywhere.").define("reduceMotion", false);
        READINESS_LINE = b.comment("The dim launch-readiness line under the objective card.").define("readinessLine", true);
        SOUND_RING = b.comment("The visor sound ring: pips round the crosshair toward story sounds. OFF, STORY (the Restless, the Forgotten, the Custodian, the perimeter) or ALL (every hostile sound).").defineEnum("soundRing", RingMode.OFF);
        GRAPHICS_CHOSEN = b.comment("Whether the first-launch graphics picker has been answered.").define("graphicsChosen", false);
        b.pop();
        SPEC = b.build();
    }

    public enum CaptionSize { SMALL, MEDIUM, LARGE }
    public enum CaptionTime { NORMAL, LONG, LONGER }
    public enum SpeakerCue { OFF, MARK, NAME }
    public enum RingMode { OFF, STORY, ALL }

    static float captionScale() {
        CaptionSize s = SPEC.isLoaded() ? CAPTION_SIZE.get() : CaptionSize.MEDIUM;
        return s == CaptionSize.SMALL ? 0.85F : s == CaptionSize.LARGE ? 1.35F : 1F;
    }

    /** Caption ticks: 130, 195 or 260, and never less than 60 + 2 per character. */
    public static int captionTicks(CaptionTime t, int chars) {
        int base = t == CaptionTime.LONGER ? 260 : t == CaptionTime.LONG ? 195 : 130;
        return Math.max(base, 60 + 2 * chars);
    }

    static int captionTicks(int chars) {
        return captionTicks(SPEC.isLoaded() ? CAPTION_TIME.get() : CaptionTime.NORMAL, chars);
    }

    static SpeakerCue speakerCue() {
        return SPEC.isLoaded() ? SPEAKER_CUE.get() : SpeakerCue.MARK;
    }

    /** The mark before a spoken line, by voice (0 your own thoughts: none). */
    public static String cue(SpeakerCue mode, int voice) {
        if (mode == SpeakerCue.OFF || voice == 0) return "";
        if (mode == SpeakerCue.NAME) return "";   // spoken lines already open with the speaker's name
        return voice == 1 ? "\u25C6 " : voice == 2 ? "\u2248 " : voice == 4 ? "\u25CB " : voice == 5 ? "~ " : voice == 6 ? "\u25B2 " : voice == 3 || voice > 10 ? "+ " : "";
    }

    public static boolean reduceFlashes() {
        return SPEC.isLoaded() && REDUCE_FLASHES.get();
    }

    public static boolean reduceMotion() {
        return SPEC.isLoaded() && REDUCE_MOTION.get();
    }

    static boolean readinessLine() {
        return !SPEC.isLoaded() || READINESS_LINE.get();
    }

    static boolean graphicsChosen() {
        return !SPEC.isLoaded() || GRAPHICS_CHOSEN.get();
    }

    static void setGraphicsChosen() {
        if (SPEC.isLoaded()) GRAPHICS_CHOSEN.set(true);
    }

    static RingMode soundRing() {
        return SPEC.isLoaded() ? SOUND_RING.get() : RingMode.OFF;
    }

    /** What the visor's guidance shows (game plan stage 13). */
    public enum Guidance { ALL, MARKERS, OFF }

    static Guidance guidance() {
        return SPEC.isLoaded() ? GUIDANCE.get() : Guidance.ALL;
    }

    static boolean cardPinned() {
        return !SPEC.isLoaded() || CARD_PINNED.get();
    }

    static void setCardPinned(boolean pinned) {
        if (!SPEC.isLoaded()) return;
        CARD_PINNED.set(pinned);
        CARD_PINNED.save();
    }

    static boolean thoughts() {
        return !SPEC.isLoaded() || THOUGHTS.get();
    }

    static boolean chatEcho() {
        return !SPEC.isLoaded() || CHAT_ECHO.get();
    }

    public static boolean suitGlow() {
        return !SPEC.isLoaded() || SUIT_GLOW.get();
    }

    public static MusicContext.Mode music() {
        return SPEC.isLoaded() ? MUSIC.get() : MusicContext.Mode.ALL;
    }

    static boolean endingHeard() {
        return SPEC.isLoaded() && ENDING_HEARD.get();
    }

    /** An ending's score has started on this client: from now on the title screen plays All Clear too. */
    static void markEndingHeard() {
        if (!SPEC.isLoaded() || ENDING_HEARD.get()) return;
        ENDING_HEARD.set(true);
        ENDING_HEARD.save();
    }
}

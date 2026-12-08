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
                .define("objectiveCardPinned", false);
        SPEC = b.build();
    }

    /** What the visor's guidance shows (game plan stage 13). */
    public enum Guidance { ALL, MARKERS, OFF }

    static Guidance guidance() {
        return SPEC.isLoaded() ? GUIDANCE.get() : Guidance.ALL;
    }

    static boolean cardPinned() {
        return SPEC.isLoaded() && CARD_PINNED.get();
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

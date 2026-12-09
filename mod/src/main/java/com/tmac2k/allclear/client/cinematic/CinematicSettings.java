package com.tmac2k.allclear.client.cinematic;

import com.tmac2k.allclear.AllClear;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The viewer's cinematic preferences ({@code config/allclear-client.toml}), changed from the
 * cinematic's pause menu. These are personal accessibility settings, so they are per client; whether
 * a player has <i>seen</i> the opening is campaign state and lives in the world save instead.
 */
public final class CinematicSettings {
    private CinematicSettings() {}

    public enum TextSize {
        SMALL(0.85F, "small"), MEDIUM(1.0F, "medium"), LARGE(1.3F, "large");

        public final float scale;
        public final String key;

        TextSize(float scale, String key) {
            this.scale = scale;
            this.key = key;
        }

        public TextSize next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue MANUAL_ADVANCE;
    private static final ModConfigSpec.BooleanValue REDUCED_MOTION;
    private static final ModConfigSpec.EnumValue<TextSize> TEXT_SIZE;
    private static final ModConfigSpec.IntValue VOLUME;
    private static final ModConfigSpec.BooleanValue AUDIO;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("All Clear opening cinematic (Act 0). Also changeable from the cinematic's pause menu (Esc or P).")
                .push("cinematic");
        MANUAL_ADVANCE = b.comment("Hold each scene until you press Space or Continue, instead of advancing on a timer.")
                .define("manualAdvance", false);
        REDUCED_MOTION = b.comment("No slow zoom or pan, no scanlines, and terminal text appears at once.")
                .define("reducedMotion", false);
        TEXT_SIZE = b.comment("Size of the story text.").defineEnum("textSize", TextSize.MEDIUM);
        VOLUME = b.comment("Cinematic audio volume, 0–100 (on top of Minecraft's Music volume).")
                .defineInRange("volume", 100, 0, 100);
        AUDIO = b.comment("Play the cinematic's ambient bed and signal cue. All story text shows either way.")
                .define("audio", true);
        b.pop();
        SPEC = b.build();
    }

    public static boolean manualAdvance() {
        return get(MANUAL_ADVANCE, false);
    }

    public static boolean reducedMotion() {
        return get(REDUCED_MOTION, false) || com.tmac2k.allclear.client.StorySettings.reduceMotion();   // E S9: either switch
    }

    public static TextSize textSize() {
        return get(TEXT_SIZE, TextSize.MEDIUM);
    }

    public static int volume() {
        return get(VOLUME, 100);
    }

    public static boolean audio() {
        return get(AUDIO, true);
    }

    public static void setManualAdvance(boolean v) {
        set(MANUAL_ADVANCE, v);
    }

    public static void setReducedMotion(boolean v) {
        set(REDUCED_MOTION, v);
    }

    public static void setTextSize(TextSize v) {
        set(TEXT_SIZE, v);
    }

    public static void setVolume(int v) {
        set(VOLUME, Math.max(0, Math.min(100, v)));
    }

    public static void setAudio(boolean v) {
        set(AUDIO, v);
    }

    /** Reading before the config has loaded (or after a broken file) falls back to the default. */
    private static <T> T get(ModConfigSpec.ConfigValue<T> value, T fallback) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    private static <T> void set(ModConfigSpec.ConfigValue<T> value, T v) {
        try {
            value.set(v);
            value.save();
        } catch (IllegalStateException e) {
            AllClear.LOGGER.warn("Couldn't save cinematic setting {}: {}", value.getPath(), e.getMessage());
        }
    }
}

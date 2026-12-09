package com.tmac2k.allclear.story;

import net.neoforged.neoforge.common.ModConfigSpec;

/** E S1: the black box's settings, in their own file (allclear-blackbox.toml). */
public final class BlackBoxConfig {
    private BlackBoxConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.BooleanValue ANONYMISE;
    public static final ModConfigSpec.IntValue STUCK_MINUTES;
    public static final ModConfigSpec.IntValue PERF_MINUTES;

    static {
        var b = new ModConfigSpec.Builder();
        b.comment("The black box: a local play log for testing. Nothing leaves your computer.",
                "Files go to <game folder>/allclear-blackbox/<world>/. /allclear blackbox shows a summary.");
        ENABLED = b.comment("Keep the local play log (on while All Clear is in 0.x testing).").define("enabled", true);
        ANONYMISE = b.comment("Write P1, P2... instead of player names.").define("anonymise", false);
        STUCK_MINUTES = b.comment("Active minutes with no story progress before a 'stuck' line.").defineInRange("stuckMinutes", 25, 5, 120);
        PERF_MINUTES = b.comment("Minutes between performance lines.").defineInRange("perfMinutes", 5, 1, 60);
        SPEC = b.build();
    }

    static boolean get(ModConfigSpec.BooleanValue v, boolean fallback) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return fallback;   // not loaded yet (tests, early startup)
        }
    }

    static int get(ModConfigSpec.IntValue v, int fallback) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return fallback;
        }
    }
}

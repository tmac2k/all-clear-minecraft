package com.tmac2k.allclear.story;

import net.neoforged.neoforge.common.ModConfigSpec;

/** E S2: a dedicated server's defaults for new worlds (allclear-mission.toml). */
public final class MissionConfig {
    private MissionConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> DEFAULT_PROFILE;
    public static final ModConfigSpec.BooleanValue TOOLBOX;
    public static final ModConfigSpec.BooleanValue WHISPERS;
    public static final ModConfigSpec.ConfigValue<String> LANDING, LANDING_REPORT;

    static {
        var b = new ModConfigSpec.Builder();
        b.comment("Mission settings for new worlds. Ops can change a running world with /allclear_mission.");
        DEFAULT_PROFILE = b.comment("How the nights go: STORY (fewer teeth), SURVIVOR (as made) or HUNTED (bigger packs, no sleeping through hunts).",
                "STEWARD's perimeter is the same on every profile.").define("defaultProfile", "SURVIVOR");
        WHISPERS = b.comment("STEWARD sometimes speaks to one player at a time about another (co-op only).").define("whispers", true);
        TOOLBOX = b.comment("Open toolbox: every mod works from day one (places and the MekaSuit still wait for the story).").define("toolbox", false);
        LANDING = b.comment("Where a new world picks up the story: WAKE (the whole story), DIG_IN (chapter 3) or FACILITY (chapter 7). No opening for the last two.").define("landing", "WAKE");
        LANDING_REPORT = b.comment("From the Facility only: what you told Marian, WELL or TRUTH. The truth opens the Leave and Amend endings.").define("landingReport", "WELL");
        SPEC = b.build();
    }
}

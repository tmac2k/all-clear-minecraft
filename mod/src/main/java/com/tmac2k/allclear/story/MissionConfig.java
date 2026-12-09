package com.tmac2k.allclear.story;

import net.neoforged.neoforge.common.ModConfigSpec;

/** E S2: a dedicated server's defaults for new worlds (allclear-mission.toml). */
public final class MissionConfig {
    private MissionConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> DEFAULT_PROFILE;
    public static final ModConfigSpec.BooleanValue TOOLBOX;

    static {
        var b = new ModConfigSpec.Builder();
        b.comment("Mission settings for new worlds. Ops can change a running world with /allclear_mission.");
        DEFAULT_PROFILE = b.comment("How the nights go: STORY (fewer teeth), SURVIVOR (as made) or HUNTED (bigger packs, no sleeping through hunts).",
                "STEWARD's perimeter is the same on every profile.").define("defaultProfile", "SURVIVOR");
        TOOLBOX = b.comment("Open toolbox: every mod works from day one (places and the MekaSuit still wait for the story).").define("toolbox", false);
        SPEC = b.build();
    }
}

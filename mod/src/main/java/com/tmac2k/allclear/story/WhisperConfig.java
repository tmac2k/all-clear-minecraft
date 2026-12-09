package com.tmac2k.allclear.story;

/** E S3: the world option for whispers, read safely before the config loads (tests, early startup). */
final class WhisperConfig {
    private WhisperConfig() {}

    static boolean on() {
        try {
            return MissionConfig.WHISPERS.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }
}

package com.tmac2k.allclear.client;

/**
 * After a death, two minutes without situational music: silence instead of a sting. Pure, so it can be tested
 * without a game. {@link #until} starts at 0, not MIN_VALUE: {@code now - MIN_VALUE} overflows below zero, which
 * kept all music off until a death (0.0.149-0.0.180).
 */
final class RespawnQuiet {
    static final int TICKS = 2 * 60 * 20;
    private int until;

    void died(int now) {
        until = now + TICKS;
    }

    boolean on(int now) {
        return now - until < 0;
    }
}

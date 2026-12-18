package com.tmac2k.allclear.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Two minutes' quiet after a death, and only after a death. */
class RespawnQuietTest {
    @Test
    void musicIsNotHeldBeforeAnyDeath() {
        RespawnQuiet q = new RespawnQuiet();
        for (int t : new int[] {0, 1, 1200, 72000, 10_000_000}) assertFalse(q.on(t), "tick " + t);
    }

    @Test
    void twoMinutesAfterADeath() {
        RespawnQuiet q = new RespawnQuiet();
        q.died(5000);
        assertTrue(q.on(5001));
        assertTrue(q.on(5000 + RespawnQuiet.TICKS - 1));
        assertFalse(q.on(5000 + RespawnQuiet.TICKS));
    }
}

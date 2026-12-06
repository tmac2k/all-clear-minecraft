package com.tmac2k.allclear.cinematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tmac2k.allclear.cinematic.CinematicController.Outcome;
import com.tmac2k.allclear.cinematic.CinematicController.State;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CinematicControllerTest {
    private long now;
    private final List<Integer> scenes = new ArrayList<>();
    private final List<Outcome> outcomes = new ArrayList<>();
    private CinematicDefinition def;
    private CinematicController c;

    @BeforeEach
    void setUp() {
        now = 1_000_000;
        def = ShippedResources.act0();
        c = new CinematicController(def, () -> now, new CinematicController.Listener() {
            @Override
            public void onSceneChanged(int index) {
                scenes.add(index);
            }

            @Override
            public void onFinished(Outcome outcome) {
                outcomes.add(outcome);
            }
        });
    }

    private void step(long ms) {
        now += ms;
        c.update();
    }

    /** Runs frames of {@code frameMs} for {@code totalMs}. */
    private void run(long totalMs, long frameMs) {
        for (long t = 0; t < totalMs; t += frameMs) step(Math.min(frameMs, totalMs - t));
    }

    private void play() {
        c.start(0);
        assertEquals(State.PRELOADING, c.state());
        c.ready();
        assertEquals(State.PLAYING, c.state());
    }

    @Test
    void automaticPlayFinishesAtExactly218Seconds() {
        play();
        run(217_990, 16);
        assertEquals(State.PLAYING, c.state());
        assertEquals(16, c.sceneIndex());
        run(10, 16);
        assertEquals(State.FINISHED, c.state());
        assertEquals(List.of(Outcome.COMPLETED), outcomes, "one completion, after the last scene");
        assertEquals(218_000, c.timelineMs());
        List<Integer> expected = new ArrayList<>();
        for (int i = 0; i < 17; i++) expected.add(i);
        assertEquals(expected, scenes, "every scene once, in order, with no gaps");
        run(30_000, 16);
        assertEquals(List.of(Outcome.COMPLETED), outcomes, "no second handoff");
    }

    @Test
    void sceneBoundariesFollowTheTimeline() {
        play();
        run(12_999, 1);
        assertEquals(0, c.sceneIndex());
        step(1);
        assertEquals(1, c.sceneIndex());
        assertEquals(0, c.sceneTimeMs(), "no blank delay between scenes");
        int goodbye = def.indexOf("03_last_goodbye");
        run(def.sceneStartMs(goodbye) - 13_000 + 13_200, 50);
        assertEquals(goodbye, c.sceneIndex());
        assertEquals(13_200, c.sceneTimeMs(), "03_last_goodbye's end card starts 13.2 s into the scene");
    }

    @Test
    void droppedFramesAreCaughtUp() {
        play();
        run(218_000, 200);   // 5 fps, every frame under the step cap
        assertEquals(List.of(Outcome.COMPLETED), outcomes);
    }

    @Test
    void longStallDoesNotJumpTheClock() {
        play();
        step(10_000);   // a 10 s hitch (window dragged, debugger, ...)
        assertEquals(CinematicController.MAX_STEP_MS, c.timelineMs());
    }

    @Test
    void pauseFreezesTime() {
        play();
        run(3_000, 16);
        c.pause();
        assertEquals(State.PAUSED, c.state());
        run(60_000, 16);
        assertEquals(3_000, c.timelineMs());
        c.resume();
        step(16);
        assertEquals(3_016, c.timelineMs());
    }

    @Test
    void unfocusedWindowFreezesTime() {
        play();
        run(2_000, 16);
        c.setSuspended(true);
        run(30_000, 16);
        now += 5_000;   // and no catch-up jump when focus returns
        c.setSuspended(false);
        step(16);
        assertEquals(2_016, c.timelineMs());
    }

    @Test
    void continueJumpsToTheClosingFadeAndPlaysIntoTheNextScene() {
        play();
        step(1_000);
        assertTrue(c.requestAdvance());
        CinematicScene s = def.scene(0);
        assertEquals(s.fadeOutStartMs(), c.sceneTimeMs());
        run(s.fadeOutMs(), 16);
        assertEquals(1, c.sceneIndex());
        assertEquals(0, c.sceneTimeMs(), 16);
    }

    @Test
    void continueIsDebouncedAndIgnoredWhileLeaving() {
        play();
        step(1_000);
        assertTrue(c.requestAdvance());
        assertFalse(c.requestAdvance(), "second press in the same fade does nothing");
        step(100);
        assertFalse(c.requestAdvance());
    }

    @Test
    void manualModeHoldsOnTheCaptionUntilContinue() {
        c.setManual(true);
        play();
        run(60_000, 16);
        CinematicScene s = def.scene(0);
        assertEquals(0, c.sceneIndex());
        assertEquals(s.manualHoldMs(), c.sceneTimeMs());
        assertTrue(c.isHeld());
        assertTrue(s.manualHoldMs() >= s.narrationStartMs() + CinematicScene.CAPTION_FADE_MS, "caption fully shown");
        now += CinematicController.ADVANCE_DEBOUNCE_MS;
        assertTrue(c.requestAdvance());
        run(s.fadeOutMs() + 32, 16);
        assertEquals(1, c.sceneIndex());
    }

    @Test
    void manualModeShowsScene03CardAfterContinue() {
        int goodbye = def.indexOf("03_last_goodbye");
        c.setManual(true);
        c.start(goodbye);
        c.ready();
        run(30_000, 16);
        CinematicScene s = def.scene(goodbye);
        assertTrue(c.sceneTimeMs() < s.endCardStartMs());
        assertTrue(c.requestAdvance());
        assertEquals(13_200, c.sceneTimeMs());
        run(1_799, 1);
        assertEquals(goodbye, c.sceneIndex(), "the card plays out");
        step(1);
        assertEquals(goodbye + 1, c.sceneIndex());
    }

    @Test
    void backGoesToThePreviousSceneStart() {
        play();
        run(15_000, 16);
        assertEquals(1, c.sceneIndex());
        c.pause();
        assertTrue(c.back());
        assertEquals(0, c.sceneIndex());
        assertEquals(0, c.sceneTimeMs());
        assertTrue(c.back());
        assertEquals(0, c.sceneIndex(), "back from the first scene restarts it");
    }

    @Test
    void skipFadesOutThenFinishesOnce() {
        play();
        run(5_000, 16);
        c.pause();
        c.skip();
        assertEquals(State.FADING_OUT, c.state());
        c.skip();
        run(CinematicController.EXIT_FADE_MS - 16, 16);
        assertTrue(outcomes.isEmpty());
        run(32, 16);
        assertEquals(List.of(Outcome.SKIPPED), outcomes);
        c.skip();
        c.cancel();
        c.continueAfterError();
        run(1_000, 16);
        assertEquals(List.of(Outcome.SKIPPED), outcomes, "finish is reported exactly once");
    }

    @Test
    void errorContinuesOnce() {
        play();
        c.fail();
        assertEquals(State.ERROR, c.state());
        run(10_000, 16);
        assertTrue(outcomes.isEmpty(), "the error screen waits for the player");
        c.continueAfterError();
        c.continueAfterError();
        c.cancel();
        assertEquals(List.of(Outcome.ERROR), outcomes);
    }

    @Test
    void cancelReportsCancelledOnceAndStopsTime() {
        play();
        run(1_000, 16);
        c.cancel();
        c.cancel();
        run(200_000, 16);
        assertEquals(List.of(Outcome.CANCELLED), outcomes);
        assertFalse(Outcome.CANCELLED.handsOff());
    }

    @Test
    void resumeStartsAtTheGivenScene() {
        c.start(5);
        c.ready();
        assertEquals(List.of(5), scenes);
        run(def.totalDurationMs() - def.sceneStartMs(5), 16);
        assertEquals(List.of(Outcome.COMPLETED), outcomes);
    }

    @Test
    void timeDoesNotRunBeforeReady() {
        c.start(0);
        run(5_000, 16);
        assertEquals(0, c.timelineMs());
        assertTrue(scenes.isEmpty());
    }
}

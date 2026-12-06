package com.tmac2k.allclear.cinematic;

import java.util.function.LongSupplier;

/**
 * The cinematic's clock and state machine. No rendering and no Minecraft types: the screen calls
 * {@link #update()} once per frame and draws whatever {@link #sceneIndex()} and {@link #sceneTimeMs()}
 * say. Time comes from an injected monotonic millisecond clock, so it is independent of frame rate
 * and server ticks, and tests can drive it by hand.
 *
 * <pre>
 * IDLE → PRELOADING → PLAYING ⇄ PAUSED
 *                        │  └──────────── skip ──→ FADING_OUT ─→ FINISHED (SKIPPED)
 *                        └─ last scene ends ─────────────────→ FINISHED (COMPLETED)
 * any state → ERROR (fail) → FINISHED (ERROR) on continue;  any state → CANCELLED (cancel)
 * </pre>
 *
 * <p>The finish listener is called exactly once, whatever happens. Time does not run while paused
 * or {@linkplain #setSuspended suspended} (window unfocused, resources reloading), and one frame
 * never moves the clock more than {@link #MAX_STEP_MS}: short frame drops are caught up, long stalls
 * are treated as a freeze instead of a jump.
 */
public final class CinematicController {
    public enum State { IDLE, PRELOADING, PLAYING, PAUSED, FADING_OUT, FINISHED, CANCELLED, ERROR }

    public enum Outcome {
        /** Played to the end. */
        COMPLETED,
        /** The player confirmed Skip. Same story handoff as COMPLETED. */
        SKIPPED,
        /** The cinematic could not run; the player continued from the error screen. Same handoff. */
        ERROR,
        /** Torn down without finishing (disconnect, screen replaced). No handoff; it can resume later. */
        CANCELLED;

        public boolean handsOff() {
            return this != CANCELLED;
        }
    }

    public interface Listener {
        default void onSceneChanged(int index) {}

        void onFinished(Outcome outcome);
    }

    /** The most one update may move the clock. */
    public static final long MAX_STEP_MS = 250;
    /** Fade to black after a confirmed skip. */
    public static final long EXIT_FADE_MS = 600;
    /** Minimum gap between two accepted Continue presses. */
    public static final long ADVANCE_DEBOUNCE_MS = 300;

    private final CinematicDefinition def;
    private final LongSupplier clock;
    private final Listener listener;

    private State state = State.IDLE;
    private int sceneIndex;
    private long sceneTime;
    private long lastUpdate;
    private boolean suspended;
    private boolean manual;
    private boolean advanceRequested;
    private long lastAdvanceAt = Long.MIN_VALUE / 2;
    private long exitElapsed;
    private Outcome exitOutcome = Outcome.SKIPPED;
    private boolean finished;
    private Outcome outcome;

    public CinematicController(CinematicDefinition def, LongSupplier clockMs, Listener listener) {
        this.def = def;
        this.clock = clockMs;
        this.listener = listener;
    }

    // ---------------------------------------------------------------- lifecycle

    /** IDLE → PRELOADING at {@code startScene} (clamped; used to resume). */
    public void start(int startScene) {
        if (state != State.IDLE) return;
        sceneIndex = Math.max(0, Math.min(def.sceneCount() - 1, startScene));
        sceneTime = 0;
        state = State.PRELOADING;
    }

    /** PRELOADING → PLAYING: the first image is ready, start the clock. */
    public void ready() {
        if (state != State.PRELOADING) return;
        state = State.PLAYING;
        lastUpdate = clock.getAsLong();
        listener.onSceneChanged(sceneIndex);
    }

    /** Advances the clock. Call once per frame. */
    public void update() {
        long now = clock.getAsLong();
        long delta = Math.max(0, Math.min(MAX_STEP_MS, now - lastUpdate));
        lastUpdate = now;
        if (suspended) return;
        switch (state) {
            case PLAYING -> advance(delta);
            case FADING_OUT -> {
                exitElapsed += delta;
                if (exitElapsed >= EXIT_FADE_MS) finish(exitOutcome);
            }
            default -> {}
        }
    }

    private void advance(long delta) {
        sceneTime += delta;
        while (true) {
            CinematicScene scene = def.scene(sceneIndex);
            if (manual && !advanceRequested && sceneTime > scene.manualHoldMs()) {
                sceneTime = scene.manualHoldMs();
                return;
            }
            if (sceneTime < scene.durationMs()) return;
            if (sceneIndex >= def.sceneCount() - 1) {
                sceneTime = scene.durationMs();
                finish(Outcome.COMPLETED);
                return;
            }
            sceneTime -= scene.durationMs();
            sceneIndex++;
            advanceRequested = false;
            listener.onSceneChanged(sceneIndex);
        }
    }

    // ---------------------------------------------------------------- player input

    /**
     * Continue: jump to this scene's end card or closing fade and let it play out into the next
     * scene. Ignored while already past that point, within {@link #ADVANCE_DEBOUNCE_MS} of the last
     * accepted press, or when not playing.
     *
     * @return whether the press did anything
     */
    public boolean requestAdvance() {
        if (state != State.PLAYING) return false;
        long now = clock.getAsLong();
        if (now - lastAdvanceAt < ADVANCE_DEBOUNCE_MS) return false;
        CinematicScene scene = def.scene(sceneIndex);
        int target = scene.advanceTargetMs();
        if (advanceRequested || sceneTime >= target) {
            // Already heading out. In manual mode a held end card or fade still needs releasing.
            if (!manual || advanceRequested) return false;
        }
        advanceRequested = true;
        lastAdvanceAt = now;
        if (sceneTime < target) sceneTime = target;
        return true;
    }

    /** Back: the start of the previous scene (or of the first one). Works playing or paused. */
    public boolean back() {
        if (state != State.PLAYING && state != State.PAUSED) return false;
        sceneIndex = Math.max(0, sceneIndex - 1);
        sceneTime = 0;
        advanceRequested = false;
        listener.onSceneChanged(sceneIndex);
        return true;
    }

    public void pause() {
        if (state == State.PLAYING) state = State.PAUSED;
    }

    public void resume() {
        if (state != State.PAUSED) return;
        state = State.PLAYING;
        lastUpdate = clock.getAsLong();
    }

    /** Confirmed skip: a short fade to black, then FINISHED with {@link Outcome#SKIPPED}. */
    public void skip() {
        exitTo(Outcome.SKIPPED);
    }

    private void exitTo(Outcome o) {
        if (state != State.PLAYING && state != State.PAUSED && state != State.PRELOADING) return;
        exitOutcome = o;
        exitElapsed = 0;
        state = State.FADING_OUT;
        lastUpdate = clock.getAsLong();
    }

    /** Something went wrong; the screen shows its error message and a Continue button. */
    public void fail() {
        if (finished) return;
        state = State.ERROR;
    }

    /** Continue from the error screen: FINISHED with {@link Outcome#ERROR}. */
    public void continueAfterError() {
        if (state == State.ERROR) finish(Outcome.ERROR);
    }

    /** Teardown without finishing. Calls the listener with {@link Outcome#CANCELLED} if nothing else did. */
    public void cancel() {
        if (finished) return;
        finished = true;
        outcome = Outcome.CANCELLED;
        state = State.CANCELLED;
        listener.onFinished(Outcome.CANCELLED);
    }

    private void finish(Outcome o) {
        if (finished) return;
        finished = true;
        outcome = o;
        state = State.FINISHED;
        listener.onFinished(o);
    }

    // ---------------------------------------------------------------- settings

    /** Freeze the clock without changing state (unfocused window, resource reload). */
    public void setSuspended(boolean suspended) {
        if (this.suspended && !suspended) lastUpdate = clock.getAsLong();
        this.suspended = suspended;
    }

    /** Manual advance holds every scene at {@link CinematicScene#manualHoldMs()} until Continue. */
    public void setManual(boolean manual) {
        this.manual = manual;
    }

    // ---------------------------------------------------------------- reading

    public State state() {
        return state;
    }

    public int sceneIndex() {
        return sceneIndex;
    }

    public CinematicScene scene() {
        return def.scene(sceneIndex);
    }

    public long sceneTimeMs() {
        return sceneTime;
    }

    /** Position on the automatic timeline (start of this scene plus time into it). */
    public long timelineMs() {
        return def.sceneStartMs(sceneIndex) + sceneTime;
    }

    public boolean isManual() {
        return manual;
    }

    public boolean isSuspended() {
        return suspended;
    }

    /** True while manual mode is holding the scene for Continue. */
    public boolean isHeld() {
        return state == State.PLAYING && manual && !advanceRequested && sceneTime >= def.scene(sceneIndex).manualHoldMs();
    }

    /** 0→1 during the post-skip fade. */
    public float exitFade() {
        return state == State.FADING_OUT ? Math.min(1F, exitElapsed / (float) EXIT_FADE_MS) : state == State.FINISHED ? 1F : 0F;
    }

    public boolean isFinished() {
        return finished;
    }

    public Outcome outcome() {
        return outcome;
    }

    public CinematicDefinition definition() {
        return def;
    }
}

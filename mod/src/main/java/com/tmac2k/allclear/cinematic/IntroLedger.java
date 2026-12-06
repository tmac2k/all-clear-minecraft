package com.tmac2k.allclear.cinematic;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who has seen the Act 0 opening in this world. Plain data, saved inside
 * {@link com.tmac2k.allclear.world.AllClearState} (so per world, on the server, never a client
 * setting).
 *
 * <ul>
 *   <li><b>worldEligible</b>: only worlds created with this version of the mod (or opted in with
 *       {@code /allclear intro world on}) play the opening. Older saves load with it off, so nobody
 *       gets a surprise cinematic in a world they were already playing.</li>
 *   <li><b>records</b>: one per player. NOT_STARTED → IN_PROGRESS (the server started it) →
 *       COMPLETE (finished, skipped or failed). A player who disconnects partway stays IN_PROGRESS
 *       and is offered resume or restart on their next join.</li>
 * </ul>
 * Replaying from the title screen never reaches the server, so it never changes anything here.
 */
public final class IntroLedger {
    public enum Status { NOT_STARTED, IN_PROGRESS, COMPLETE }

    public static final class Record {
        public Status status = Status.NOT_STARTED;
        /** {@code completionVersion} of the cut that was completed. */
        public int completionVersion;
        /** Last scene the client reported (0-based position in the cut it was playing), for status only. */
        public int lastScene;
        /**
         * Stable id of that scene ({@code ""} when unknown); resume uses this, never the position,
         * because a revised cut can insert scenes before it.
         */
        public String lastSceneId = "";
        public boolean skipped;
        /** Completed through the error fallback rather than by watching or skipping. */
        public boolean failed;
        /** How many times the server has started it for this player. */
        public int starts;

        public Record copy() {
            Record r = new Record();
            r.status = status;
            r.completionVersion = completionVersion;
            r.lastScene = lastScene;
            r.lastSceneId = lastSceneId;
            r.skipped = skipped;
            r.failed = failed;
            r.starts = starts;
            return r;
        }
    }

    /** Highest scene index the server will store (matches {@link CinematicLoader#MAX_SCENES}). */
    public static final int MAX_SCENE_INDEX = CinematicLoader.MAX_SCENES - 1;

    /**
     * Scene order of the first, 13-scene cut. Saves from then kept only the position, so an
     * unfinished playback is mapped through this to its scene id on load.
     */
    public static final List<String> V1_SCENE_ORDER = List.of("01_world_divided", "02_project_lifeboat",
            "03_last_goodbye", "04_marian_colony", "05_the_signal", "06_the_recall", "07_the_mission", "08_the_pilgrim",
            "09_the_explorer", "10_farewell", "11_departure", "12_earth", "13_all_clear");

    /** The scene id a position-only save meant ({@code ""} when out of range). */
    public static String legacySceneId(int v1Index) {
        return v1Index >= 0 && v1Index < V1_SCENE_ORDER.size() ? V1_SCENE_ORDER.get(v1Index) : "";
    }

    /**
     * Scenes cut from the opening, mapped to the scene that now plays in their place. A save that
     * stopped on one resumes there instead of restarting (09_the_explorer was cut later).
     */
    public static final Map<String, String> RETIRED_SCENES = Map.of("09_the_explorer", "10_farewell");

    /** The scene id to resume at for a saved id, following {@link #RETIRED_SCENES}. */
    public static String currentSceneId(String sceneId) {
        return RETIRED_SCENES.getOrDefault(sceneId, sceneId);
    }

    /** True for a string the server will store as a scene id (the loader's scene id rule, or empty). */
    public static boolean validSceneId(String id) {
        return id != null && id.matches("[a-z0-9_]{0,64}");
    }

    private boolean worldEligible;
    private final Map<UUID, Record> records = new HashMap<>();

    public boolean isWorldEligible() {
        return worldEligible;
    }

    public void setWorldEligible(boolean eligible) {
        this.worldEligible = eligible;
    }

    public Status status(UUID player) {
        Record r = records.get(player);
        return r == null ? Status.NOT_STARTED : r.status;
    }

    /** A copy of the player's record (a fresh NOT_STARTED one if there is none). */
    public Record record(UUID player) {
        Record r = records.get(player);
        return r == null ? new Record() : r.copy();
    }

    /** Should the opening start automatically when this player joins? */
    public boolean shouldAutoPlay(UUID player) {
        return worldEligible && status(player) != Status.COMPLETE;
    }

    /** The position last reported (status and logs; resume by {@link #resumeSceneId}). */
    public int resumeScene(UUID player) {
        Record r = records.get(player);
        return r != null && r.status == Status.IN_PROGRESS ? r.lastScene : 0;
    }

    /** The scene id to offer resuming from, or {@code ""} to start at the beginning. */
    public String resumeSceneId(UUID player) {
        Record r = records.get(player);
        return r != null && r.status == Status.IN_PROGRESS ? currentSceneId(r.lastSceneId) : "";
    }

    /** The server is starting the opening for this player. */
    public void begin(UUID player) {
        Record r = records.computeIfAbsent(player, k -> new Record());
        r.status = Status.IN_PROGRESS;
        r.starts++;
    }

    /**
     * The client reached {@code scene} (position) / {@code sceneId}. Only while IN_PROGRESS;
     * out-of-range positions and malformed ids are ignored.
     */
    public boolean progress(UUID player, int scene, String sceneId) {
        Record r = records.get(player);
        if (r == null || r.status != Status.IN_PROGRESS || scene < 0 || scene > MAX_SCENE_INDEX) return false;
        if (!validSceneId(sceneId)) return false;
        r.lastScene = scene;
        r.lastSceneId = sceneId;
        return true;
    }

    /**
     * The opening ended with a handoff (completed, skipped or failed). Only an IN_PROGRESS record
     * can finish, so a duplicate or stale finish does nothing.
     *
     * @return whether this call completed it
     */
    public boolean finish(UUID player, CinematicController.Outcome outcome, int completionVersion) {
        if (!outcome.handsOff()) return false;
        Record r = records.get(player);
        if (r == null || r.status != Status.IN_PROGRESS) return false;
        r.status = Status.COMPLETE;
        r.completionVersion = Math.max(1, completionVersion);
        r.skipped = outcome == CinematicController.Outcome.SKIPPED;
        r.failed = outcome == CinematicController.Outcome.ERROR;
        r.lastScene = 0;
        r.lastSceneId = "";
        return true;
    }

    /** Forget the player's record, so the opening plays on their next join (if the world is eligible). */
    public void reset(UUID player) {
        records.remove(player);
    }

    public Map<UUID, Record> records() {
        return Collections.unmodifiableMap(records);
    }

    /** For loading from the save. */
    public void put(UUID player, Record record) {
        records.put(player, record);
    }
}

package com.tmac2k.allclear.cinematic;

import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * A data-driven still-image cinematic, loaded from {@code assets/<ns>/cinematics/<name>.json} by
 * {@link CinematicLoader}. Plain data with no Minecraft types, so it can be tested without a game.
 *
 * @param titleKey translation key of the opening title overlay (ACT 0 — THE RECALL), or null
 * @param titleFallback the JSON's literal {@code title}, used when there is no key
 * @param completionVersion bump to tell the server this is a materially different cut
 */
public record CinematicDefinition(
        int schemaVersion,
        String id,
        @Nullable String titleKey,
        String titleFallback,
        int totalDurationMs,
        int completionVersion,
        Audio audio,
        List<CinematicScene> scenes) {

    /**
     * Sound event ids (namespace:path), or null for none. {@code score} is a track of the game's score played
     * as the bed; {@code music} is the plain ambient bed used when the score is missing or turned off.
     */
    public record Audio(@Nullable String score, @Nullable String music, @Nullable String signal, Set<String> signalSceneIds) {
        public static final Audio NONE = new Audio(null, null, null, Set.of());
    }

    public int sceneCount() {
        return scenes.size();
    }

    public CinematicScene scene(int index) {
        return scenes.get(index);
    }

    /** Start of scene {@code index} on the automatic timeline. */
    public int sceneStartMs(int index) {
        int t = 0;
        for (int i = 0; i < index && i < scenes.size(); i++) t += scenes.get(i).durationMs();
        return t;
    }

    public int indexOf(String sceneId) {
        for (int i = 0; i < scenes.size(); i++) if (scenes.get(i).id().equals(sceneId)) return i;
        return -1;
    }

    /**
     * Where to resume a player who left partway, from the scene id the server saved. Ids are stable
     * across cuts (positions are not: scenes get inserted), so an unknown or empty id restarts the
     * playback from the beginning rather than guessing.
     */
    public int resumeIndex(@Nullable String sceneId) {
        if (sceneId == null || sceneId.isEmpty()) return 0;
        return Math.max(0, indexOf(sceneId));
    }
}

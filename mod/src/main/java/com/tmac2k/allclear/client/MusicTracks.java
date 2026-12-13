package com.tmac2k.allclear.client;

import com.tmac2k.allclear.story.MusicContext;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Each music context's sound event in the music jar (namespace {@value #NAMESPACE}), its delays between
 * tracks and whether it cuts the current track on entry ("replace") or joins vanilla's pool. Pure data, so
 * the JUnit test can check it against the jar's sounds.json.
 */
public final class MusicTracks {
    private MusicTracks() {}

    public static final String NAMESPACE = "allclear_music";

    /** @param event path in {@link #NAMESPACE} @param minDelay ticks @param maxDelay ticks */
    public record Track(String event, int minDelay, int maxDelay, boolean replace) {}

    private static final int MIN = 20 * 60;
    private static final Map<MusicContext, Track> TRACKS = new EnumMap<>(MusicContext.class);

    static {
        put(MusicContext.TITLE, "music.title", 30 * 20, 2 * MIN, true);
        put(MusicContext.TITLE_AFTER, "music.title_after", 30 * 20, 2 * MIN, true);
        put(MusicContext.OVERWORLD_EARLY, "music.overworld_early", 5 * MIN, 12 * MIN, false);
        put(MusicContext.NIGHT, "music.night", 8 * MIN, 15 * MIN, true);
        put(MusicContext.SETTLEMENT, "music.settlement", 3 * MIN, 6 * MIN, true);
        put(MusicContext.SETTLEMENT_AFTER, "music.settlement_after", 4 * MIN, 8 * MIN, true);
        put(MusicContext.HOLD, "music.hold", 6 * MIN, 10 * MIN, true);
        put(MusicContext.HUNT, "music.hunt", MIN, 3 * MIN, true);
        put(MusicContext.OVERWORLD_LATE, "music.overworld_late", 5 * MIN, 12 * MIN, false);
        put(MusicContext.OVERWORLD_ACCORD, "music.overworld_accord", 5 * MIN, 12 * MIN, false);
        // The Facility can take hours: Clean Rooms waits longer between plays, and the alarm gives it a second face.
        put(MusicContext.FACILITY, "music.facility", 4 * MIN, 7 * MIN, true);
        put(MusicContext.FACILITY_ALARM, "music.facility_alarm", 4 * MIN, 7 * MIN, true);
        put(MusicContext.DEEP, "music.deep", 5 * MIN, 12 * MIN, false);
        put(MusicContext.SCORCH, "music.scorch", 6 * MIN, 12 * MIN, false);
        put(MusicContext.STEWARD_1, "music.steward_1", 0, 0, true);
        put(MusicContext.STEWARD_2, "music.steward_2", 0, 0, true);
        put(MusicContext.STEWARD_3, "music.steward_3", 0, 0, true);
        put(MusicContext.SEVENTH, "music.seventh", 0, 0, true);
        put(MusicContext.ARGUS, "music.argus_1", 0, 0, true);
        put(MusicContext.LIKENESS, "music.likeness", 0, 0, true);
        put(MusicContext.PACK, "music.pack", 0, 0, true);
        put(MusicContext.LAST_NIGHT, "music.last_night", 0, 0, true);
        put(MusicContext.FIRST_LIGHT, "music.first_light", 0, 0, true);
        put(MusicContext.BURN, "music.burn", 0, 0, true);
        put(MusicContext.FIRST_CONTACT, "music.first_contact", 0, 0, true);
        put(MusicContext.DEBRIS, "music.debris", 4 * MIN, 8 * MIN, true);
        put(MusicContext.LOW_ORBIT, "music.orbit", 6 * MIN, 12 * MIN, true);
        put(MusicContext.MOON, "music.moon", 6 * MIN, 12 * MIN, true);
        put(MusicContext.MARS, "music.mars", 4 * MIN, 8 * MIN, true);
        put(MusicContext.ENDING, "music.ending", 0, 0, true);
        put(MusicContext.ENDING_DARK, "music.ending_dark", 0, 0, true);
        put(MusicContext.POSTGAME, "music.postgame", 5 * MIN, 12 * MIN, false);
    }

    private static void put(MusicContext c, String event, int min, int max, boolean replace) {
        TRACKS.put(c, new Track(event, min, max, replace));
    }

    /** STEWARD's fight is one score in three stems, started together and faded in per phase. */
    public static final MusicContext[] STEWARD_STEMS = {MusicContext.STEWARD_1, MusicContext.STEWARD_2, MusicContext.STEWARD_3};

    /**
     * Extra layers a score starts with, by event, besides its own: ARGUS is two of Directive's stems slowed down;
     * the last night runs Pack under Window (same tempo and length), faded up during the waves.
     */
    public static List<String> extraLayers(MusicContext c) {
        return switch (c) {
            case ARGUS -> List.of("music.argus_2");
            case LAST_NIGHT -> List.of("music.pack");
            default -> List.of();
        };
    }

    /** Every event the mod names: the tracks' own and the extra layers. */
    public static java.util.Set<String> events() {
        java.util.Set<String> s = new java.util.HashSet<>();
        for (var e : TRACKS.entrySet()) {
            s.add(e.getValue().event());
            s.addAll(extraLayers(e.getKey()));
        }
        return s;
    }

    /**
     * For the pools that share the world with vanilla: the chance that a track slot goes to ours. The rest
     * are left to Minecraft's own choice (biome, cave and Nether music included). 1 elsewhere.
     *
     * <p>None, since Dec 13 (owner: ours didn't sound like Minecraft music): ordinary days, caves, the Nether and
     * the post-game are Minecraft's own tracks, and the score keeps to the story's places and moments.
     */
    public static float ourShare(MusicContext c) {
        return switch (c) {
            case OVERWORLD_EARLY, OVERWORLD_LATE, OVERWORLD_ACCORD, DEEP, SCORCH, POSTGAME -> 0F;
            default -> 1F;
        };
    }

    /** The track for a context, or null for contexts with no track of their own (silence, vanilla). */
    public static Track get(MusicContext c) {
        return TRACKS.get(c);
    }

    public static Map<MusicContext, Track> all() {
        return java.util.Collections.unmodifiableMap(TRACKS);
    }
}

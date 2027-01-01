package com.tmac2k.allclear.story;

/**
 * Where the player is, musically (docs/music-design.md, the music map; docs/music-critique.md, its second pass).
 * {@link #pick} is a pure function of {@link Inputs}: the client fills them from what it knows (screen, dimension,
 * time, chapter, depth) and the server's {@code MusicCue} (place, STEWARD phase, flags), so the whole map can be
 * tested without a game. The stingers (First Light, Burn, First Contact) are never picked: the server sends them
 * as one-off {@code MusicStinger}s.
 */
public enum MusicContext {
    TITLE, OVERWORLD_EARLY, NIGHT, SETTLEMENT, SETTLEMENT_AFTER, HOLD, HUNT, OVERWORLD_LATE, FACILITY, HEX_HALL,
    STEWARD_1, STEWARD_2, STEWARD_3, SEVENTH, SEVENTH_MOURNING, DEBRIS, MOON, MARS, ENDING, ENDING_DARK, POSTGAME,
    /** The title screen once an ending has been heard: The Recall and All Clear by turns. */
    TITLE_AFTER,
    /** Chapters 5 and on by day: Carrier joins Dig In and Cradle. */
    OVERWORLD_ACCORD,
    /** The Facility once the first pod has broken and the Likeness is sent: Clean Rooms a fourth up. */
    FACILITY_ALARM,
    /** Underground from chapter 3 (below y 0, no sky light): Dig In a fourth down. */
    DEEP,
    /** The Nether: Hold a fourth down, shared with vanilla's Nether music. */
    SCORCH,
    /** Ad Astra's orbits: Low Gravity a fourth down. */
    LOW_ORBIT,
    /** The ARGUS fight: Directive I and II a fourth down and slower. */
    ARGUS,
    /** The Likeness in the Facility: Directive I alone. */
    LIKENESS,
    /** A pack of Restless hunting the player. */
    PACK,
    /** The last night (Destroy, Fight, Leave): Window, with Pack under it during the waves. */
    LAST_NIGHT,
    /** Stingers, one-shot. */
    FIRST_LIGHT, BURN, FIRST_CONTACT,
    /** Nothing at all (a hold by day, the cinematic, night one, the Custodian awake). */
    SILENCE,
    /** Minecraft's Ender Dragon music: STEWARD's fight with our music off (or without the music jar). */
    DRAGON,
    /** Leave Minecraft's own choice alone. */
    VANILLA;

    /** Minecraft's own music, not the jar's: no track of ours. */
    public boolean vanillaMusic() {
        return this == VANILLA || this == DRAGON;
    }

    /** Played by the director itself (loops, layers, one-shots), not through Minecraft's music manager. */
    public boolean score() {
        return switch (this) {
            case STEWARD_1, STEWARD_2, STEWARD_3, SEVENTH, ENDING, ENDING_DARK, ARGUS, LIKENESS, PACK, LAST_NIGHT, FIRST_LIGHT, BURN,
                 FIRST_CONTACT -> true;
            default -> false;
        };
    }

    public boolean loops() {
        return switch (this) {
            case STEWARD_1, STEWARD_2, STEWARD_3, SEVENTH, ARGUS, LIKENESS, PACK, LAST_NIGHT -> true;
            default -> false;
        };
    }

    /** A one-shot the server sends at a story beat. */
    public boolean stinger() {
        return this == FIRST_LIGHT || this == BURN || this == FIRST_CONTACT;
    }

    /** No music at all here. */
    public boolean silent() {
        return this == HEX_HALL || this == SEVENTH_MOURNING || this == SILENCE;
    }

    /** The {@code music} client setting. */
    public enum Mode { ALL, STORY_ONLY, OFF }

    /** Places only the server can see; sent in {@code MusicCue.place}. */
    public enum Place { NONE, SETTLEMENT, HOLD, BUNKER, FACILITY, HEX_HALL, SEVENTH, SEVENTH_AFTER,
        /** CRADLE-01 below its terrace: the Facility's music. */
        CRADLE;
        public static Place of(int ordinal) {
            Place[] all = values();
            return ordinal >= 0 && ordinal < all.length ? all[ordinal] : NONE;
        }
    }

    public enum Dimension { OVERWORLD, NETHER, END, MOON, MARS, ORBIT, OTHER }

    /** {@code MusicCue.flags} bits. */
    public static final int REVEALED = 1, HUNT_NIGHT = 2, POST_GAME = 4, ENDING_CUE = 8, ENDING_DARK_CUE = 16,
            /** Three or more Restless have been hunting this player for a few seconds (held ten seconds after). */
            PACK_ON = 32,
            /** The last night is under way for this player. */
            LAST_NIGHT_ON = 64,
            /** ...and it is the Cure's or the Amend's, which stay silent until First Light. */
            LAST_NIGHT_QUIET = 128,
            /** The Facility's alarm: the first pod has broken. */
            ALARM = 256,
            /** The Likeness is alive near this player. */
            LIKENESS_NEAR = 512,
            /** A Custodian is awake and hunting near this player: it hunts by sound, so the music drops out. */
            CUSTODIAN_AWAKE = 1024,
            /** This player's night one: the far calls are the score. */
            NIGHT_ONE = 2048;

    /** Share of nights that get "What the Dark Keeps" (the rest get vanilla's music). */
    public static final int NIGHT_PERCENT = 40;
    /** Carrier joins the day pool from this chapter (the Accord). */
    public static final int ACCORD_CHAPTER = 5;

    /**
     * @param title on the title screen (no world)
     * @param night overworld night (or a thunderstorm by day, which follows the night's rules)
     * @param nightRoll 0-99, fixed for the whole night (see {@link #nightRoll})
     * @param chapter the world's story milestone (0-9, as {@code StoryGates.clientChapter}); 3 and on is "chapters 3-6"
     * @param stewardPhase 1-3 while STEWARD's fight is on for this player, else 0
     * @param vanillaBoss Minecraft wants its boss music (the Ender Dragon: ARGUS)
     * @param deep underground in the overworld: below y 0 with no sky light
     * @param endingHeard this client has heard an ending (the title screen changes)
     */
    public record Inputs(Mode mode, boolean cinematic, boolean credits, boolean title, Dimension dimension, boolean night,
                         int nightRoll, int chapter, Place place, int stewardPhase, int flags, boolean vanillaBoss,
                         boolean underwater, boolean creative, boolean deep, boolean endingHeard) {
        public boolean has(int flag) {
            return (flags & flag) != 0;
        }
    }

    public static MusicContext pick(Inputs in) {
        // Off means none of ours: vanilla everywhere, and STEWARD keeps the dragon's music it had before the score.
        if (in.mode() == Mode.OFF) return in.stewardPhase() > 0 ? DRAGON : VANILLA;
        if (in.cinematic()) return SILENCE;
        if (in.credits()) return VANILLA;
        if (in.title()) return in.mode() == Mode.STORY_ONLY ? VANILLA : in.endingHeard() ? TITLE_AFTER : TITLE;
        // Score beats place: the fights.
        if (in.stewardPhase() > 0) return in.stewardPhase() == 1 ? STEWARD_1 : in.stewardPhase() == 2 ? STEWARD_2 : STEWARD_3;
        if (in.place() == Place.SEVENTH) return SEVENTH;
        // The story's silences hold in story-only mode too.
        if (in.place() == Place.HEX_HALL) return HEX_HALL;
        if (in.place() == Place.SEVENTH_AFTER) return SEVENTH_MOURNING;
        if (in.has(LIKENESS_NEAR)) return LIKENESS;
        if (in.vanillaBoss() && in.dimension() == Dimension.END) return ARGUS;
        // The last night is the story's climax: scored (or deliberately silent) in story-only mode too.
        if (in.has(LAST_NIGHT_ON)) return in.has(LAST_NIGHT_QUIET) ? SILENCE : LAST_NIGHT;
        if (in.mode() == Mode.STORY_ONLY) return VANILLA;
        if (in.vanillaBoss() || in.underwater() || in.creative()) return VANILLA;
        if (in.has(CUSTODIAN_AWAKE)) return SILENCE;
        // Silence before the fight, music in it; but never on night one, and not in a hold by day.
        if (in.has(PACK_ON) && !in.has(NIGHT_ONE) && !(in.place() == Place.HOLD && !in.night())) return PACK;
        // Place beats time of day.
        switch (in.place()) {
            case FACILITY: return in.has(ALARM) ? FACILITY_ALARM : FACILITY;
            case CRADLE: return FACILITY;
            case BUNKER: return HOLD;
            case HOLD: return in.night() ? HOLD : SILENCE;
            case SETTLEMENT: return in.has(REVEALED) ? SETTLEMENT_AFTER : SETTLEMENT;
            default: break;
        }
        switch (in.dimension()) {
            case NETHER: return SCORCH;
            case OTHER: return VANILLA;
            case END: return DEBRIS;
            case ORBIT: return LOW_ORBIT;
            case MOON: return MOON;
            case MARS: return MARS;
            default: break;
        }
        if (in.has(HUNT_NIGHT) && in.night()) return HUNT;
        if (in.deep() && in.chapter() >= 3) return DEEP;
        // Night one is the far calls alone; the other nights without their track get Minecraft's own music (owner, Dec 18).
        if (in.night()) return in.has(NIGHT_ONE) ? SILENCE : in.nightRoll() >= NIGHT_PERCENT ? VANILLA : NIGHT;
        if (in.has(POST_GAME)) return POSTGAME;
        return in.chapter() >= ACCORD_CHAPTER ? OVERWORLD_ACCORD : in.chapter() >= 3 ? OVERWORLD_LATE : OVERWORLD_EARLY;
    }

    /** A stable 0-99 roll for one night (the day count), so a night's music doesn't flicker on and off. */
    public static int nightRoll(long dayTime) {
        long day = Math.floorDiv(dayTime, 24000L);
        long h = day * 0x9E3779B97F4A7C15L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (int) Math.floorMod(h, 100L);
    }

    /** The ending's score, from a cue's flags, or null. */
    public static MusicContext ending(int flags) {
        if ((flags & ENDING_DARK_CUE) != 0) return ENDING_DARK;
        if ((flags & ENDING_CUE) != 0) return ENDING;
        return null;
    }
}

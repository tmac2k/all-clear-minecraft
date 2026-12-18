package com.tmac2k.allclear.music;

import static com.tmac2k.allclear.story.MusicContext.Dimension.END;
import static com.tmac2k.allclear.story.MusicContext.Dimension.MARS;
import static com.tmac2k.allclear.story.MusicContext.Dimension.MOON;
import static com.tmac2k.allclear.story.MusicContext.Dimension.NETHER;
import static com.tmac2k.allclear.story.MusicContext.Dimension.ORBIT;
import static com.tmac2k.allclear.story.MusicContext.Dimension.OTHER;
import static com.tmac2k.allclear.story.MusicContext.Dimension.OVERWORLD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tmac2k.allclear.story.MusicContext;
import com.tmac2k.allclear.story.MusicContext.Dimension;
import com.tmac2k.allclear.story.MusicContext.Mode;
import com.tmac2k.allclear.story.MusicContext.Place;
import org.junit.jupiter.api.Test;

/** The music map (docs/music-design.md section 1), one case per row, plus the priorities. */
class MusicContextTest {
    /** A day in the overworld, chapter 1, nothing special. */
    private static final class In {
        Mode mode = Mode.ALL;
        boolean cinematic, credits, title, night, boss, underwater, creative, deep, endingHeard;
        Dimension dim = OVERWORLD;
        int roll = 0, chapter = 1, phase = 0, flags = 0;
        Place place = Place.NONE;

        MusicContext pick() {
            return MusicContext.pick(new MusicContext.Inputs(mode, cinematic, credits, title, dim, night, roll, chapter, place, phase, flags,
                    boss, underwater, creative, deep, endingHeard));
        }

        In mode(Mode m) { mode = m; return this; }
        In night() { night = true; return this; }
        In roll(int r) { roll = r; return this; }
        In chapter(int c) { chapter = c; return this; }
        In place(Place p) { place = p; return this; }
        In phase(int p) { phase = p; return this; }
        In flag(int f) { flags |= f; return this; }
        In dim(Dimension d) { dim = d; return this; }
    }

    private static In in() {
        return new In();
    }

    @Test
    void titleScreen() {
        In i = in();
        i.title = true;
        assertEquals(MusicContext.TITLE, i.pick());
    }

    @Test
    void overworldDaysByChapter() {
        assertEquals(MusicContext.OVERWORLD_EARLY, in().chapter(0).pick());
        assertEquals(MusicContext.OVERWORLD_EARLY, in().chapter(2).pick());
        assertEquals(MusicContext.OVERWORLD_LATE, in().chapter(3).pick());
        assertEquals(MusicContext.OVERWORLD_LATE, in().chapter(4).pick());
        assertEquals(MusicContext.OVERWORLD_ACCORD, in().chapter(5).pick(), "Carrier joins from the Accord");
        assertEquals(MusicContext.OVERWORLD_ACCORD, in().chapter(6).pick());
    }

    // ---------------------------------------------------------------- docs/music-critique.md

    @Test
    void aPackOnYou() {
        assertEquals(MusicContext.PACK, in().night().roll(99).flag(MusicContext.PACK_ON).pick(), "a silent night still scores the fight");
        assertEquals(MusicContext.PACK, in().flag(MusicContext.PACK_ON).pick());
        assertEquals(MusicContext.PACK, in().place(Place.HOLD).night().flag(MusicContext.PACK_ON).pick());
        assertEquals(MusicContext.SILENCE, in().place(Place.HOLD).flag(MusicContext.PACK_ON).pick(), "never in a hold by day");
        assertEquals(MusicContext.SILENCE, in().night().flag(MusicContext.PACK_ON | MusicContext.NIGHT_ONE).pick(), "night one stays silent");
        assertEquals(MusicContext.STEWARD_1, in().phase(1).flag(MusicContext.PACK_ON).pick(), "never over STEWARD");
        assertEquals(MusicContext.SEVENTH, in().place(Place.SEVENTH).flag(MusicContext.PACK_ON).pick(), "nor the Seventh");
        assertEquals(MusicContext.VANILLA, in().mode(Mode.STORY_ONLY).flag(MusicContext.PACK_ON).pick());
        assertTrue(MusicContext.PACK.score() && MusicContext.PACK.loops());
    }

    @Test
    void theLastNight() {
        assertEquals(MusicContext.LAST_NIGHT, in().night().roll(99).flag(MusicContext.LAST_NIGHT_ON).pick());
        assertEquals(MusicContext.LAST_NIGHT, in().night().flag(MusicContext.LAST_NIGHT_ON | MusicContext.PACK_ON).pick(),
                "the waves layer Pack under Window; it stays Window");
        assertEquals(MusicContext.SILENCE, in().night().flag(MusicContext.LAST_NIGHT_ON | MusicContext.LAST_NIGHT_QUIET | MusicContext.PACK_ON).pick(),
                "the Cure and the Amend: they watch");
        assertEquals(MusicContext.LAST_NIGHT, in().mode(Mode.STORY_ONLY).night().flag(MusicContext.LAST_NIGHT_ON).pick(), "story-only keeps the climax");
    }

    @Test
    void nightOneIsSilent() {
        assertEquals(MusicContext.SILENCE, in().night().roll(0).flag(MusicContext.NIGHT_ONE).pick());
        assertEquals(MusicContext.NIGHT, in().night().roll(0).pick());
    }

    @Test
    void theFacilityChangesWithTheAlarm() {
        assertEquals(MusicContext.FACILITY_ALARM, in().place(Place.FACILITY).flag(MusicContext.ALARM).pick());
        assertEquals(MusicContext.LIKENESS, in().place(Place.FACILITY).flag(MusicContext.ALARM | MusicContext.LIKENESS_NEAR).pick());
        assertEquals(MusicContext.STEWARD_2, in().place(Place.FACILITY).phase(2).flag(MusicContext.LIKENESS_NEAR).pick());
        assertTrue(MusicContext.LIKENESS.score() && MusicContext.LIKENESS.loops());
    }

    @Test
    void theCustodianHuntsBySound() {
        assertEquals(MusicContext.SILENCE, in().place(Place.BUNKER).flag(MusicContext.CUSTODIAN_AWAKE).pick());
        assertEquals(MusicContext.SILENCE, in().place(Place.BUNKER).flag(MusicContext.CUSTODIAN_AWAKE | MusicContext.PACK_ON).pick());
    }

    @Test
    void underground() {
        In d = in().chapter(3);
        d.deep = true;
        assertEquals(MusicContext.DEEP, d.pick());
        In early = in().chapter(2);
        early.deep = true;
        assertEquals(MusicContext.OVERWORLD_EARLY, early.pick(), "chapters 1-2 stay vanilla's");
        In hunt = in().chapter(4).night().flag(MusicContext.HUNT_NIGHT);
        hunt.deep = true;
        assertEquals(MusicContext.HUNT, hunt.pick());
    }

    @Test
    void theTitleAfterAnEnding() {
        In t = in();
        t.title = true;
        t.endingHeard = true;
        assertEquals(MusicContext.TITLE_AFTER, t.pick());
    }

    @Test
    void stingersAreOneShotScores() {
        for (MusicContext s : new MusicContext[] {MusicContext.FIRST_LIGHT, MusicContext.BURN, MusicContext.FIRST_CONTACT}) {
            assertTrue(s.stinger() && s.score() && !s.loops(), s.name());
        }
    }

    @Test
    void nightsGetTheirTrackFortyPercentOfTheTime() {
        assertEquals(MusicContext.NIGHT, in().night().roll(10).pick());
        assertEquals(MusicContext.VANILLA, in().night().roll(MusicContext.NIGHT_PERCENT).pick(), "the other nights play vanilla's music");
        int withMusic = 0;
        for (long day = 0; day < 1000; day++) if (MusicContext.nightRoll(day * 24000 + 15000) < MusicContext.NIGHT_PERCENT) withMusic++;
        assertTrue(withMusic > 330 && withMusic < 470, "nights with music: " + withMusic);
        assertEquals(MusicContext.nightRoll(5 * 24000 + 13000), MusicContext.nightRoll(5 * 24000 + 22999), "one roll per night");
    }

    @Test
    void settlementBeforeAndAfterTheReveal() {
        assertEquals(MusicContext.SETTLEMENT, in().place(Place.SETTLEMENT).pick());
        assertEquals(MusicContext.SETTLEMENT_AFTER, in().place(Place.SETTLEMENT).flag(MusicContext.REVEALED).pick());
        assertEquals(MusicContext.SETTLEMENT, in().place(Place.SETTLEMENT).night().pick(), "place beats time of day");
    }

    @Test
    void holdsAndTheBunker() {
        assertEquals(MusicContext.HOLD, in().place(Place.HOLD).night().pick());
        assertEquals(MusicContext.SILENCE, in().place(Place.HOLD).pick(), "silence in a hold by day");
        assertEquals(MusicContext.HOLD, in().place(Place.BUNKER).pick());
    }

    @Test
    void huntNight() {
        assertEquals(MusicContext.HUNT, in().night().flag(MusicContext.HUNT_NIGHT).pick());
        assertEquals(MusicContext.OVERWORLD_EARLY, in().flag(MusicContext.HUNT_NIGHT).pick(), "only once it's dark");
    }

    @Test
    void facilityAndTheHexHall() {
        assertEquals(MusicContext.FACILITY, in().place(Place.FACILITY).pick());
        assertEquals(MusicContext.HEX_HALL, in().place(Place.HEX_HALL).pick());
        assertTrue(MusicContext.HEX_HALL.silent());
    }

    @Test
    void stewardPhasesAreScore() {
        assertEquals(MusicContext.STEWARD_1, in().place(Place.HEX_HALL).phase(1).pick(), "score beats place");
        assertEquals(MusicContext.STEWARD_2, in().place(Place.HEX_HALL).phase(2).pick());
        assertEquals(MusicContext.STEWARD_3, in().place(Place.FACILITY).phase(3).night().pick());
        assertTrue(MusicContext.STEWARD_2.score() && MusicContext.STEWARD_2.loops());
    }

    @Test
    void theSeventh() {
        assertEquals(MusicContext.SEVENTH, in().place(Place.SEVENTH).night().pick());
        assertEquals(MusicContext.SEVENTH_MOURNING, in().place(Place.SEVENTH_AFTER).pick());
        assertTrue(MusicContext.SEVENTH_MOURNING.silent());
    }

    @Test
    void otherWorlds() {
        assertEquals(MusicContext.DEBRIS, in().dim(END).pick());
        assertEquals(MusicContext.LOW_ORBIT, in().dim(ORBIT).pick());
        assertEquals(MusicContext.MOON, in().dim(MOON).pick());
        assertEquals(MusicContext.MARS, in().dim(MARS).pick());
        assertEquals(MusicContext.SCORCH, in().dim(NETHER).pick());
        assertEquals(MusicContext.VANILLA, in().dim(OTHER).pick());
        In argus = in().dim(END);
        argus.boss = true;
        assertEquals(MusicContext.ARGUS, argus.pick(), "ARGUS sounds like its maker");
        assertEquals(MusicContext.VANILLA, argus.mode(Mode.OFF).pick(), "off: the vanilla dragon fight");
    }

    @Test
    void postGame() {
        assertEquals(MusicContext.POSTGAME, in().chapter(9).flag(MusicContext.POST_GAME).pick());
        assertEquals(MusicContext.NIGHT, in().flag(MusicContext.POST_GAME).night().roll(0).pick());
    }

    @Test
    void vanillaWhereMinecraftKnowsBetter() {
        In u = in();
        u.underwater = true;
        assertEquals(MusicContext.VANILLA, u.pick());
        In c = in();
        c.creative = true;
        assertEquals(MusicContext.VANILLA, c.pick());
        In w = in();
        w.credits = true;
        assertEquals(MusicContext.VANILLA, w.pick());
    }

    @Test
    void theCinematicBeatsEverything() {
        In c = in().phase(2).place(Place.SEVENTH);
        c.cinematic = true;
        assertEquals(MusicContext.SILENCE, c.pick());
        In t = in();
        t.title = true;
        t.cinematic = true;
        assertEquals(MusicContext.SILENCE, t.pick());
    }

    @Test
    void settings() {
        assertEquals(MusicContext.VANILLA, in().mode(Mode.OFF).place(Place.FACILITY).pick(), "off is vanilla only");
        assertEquals(MusicContext.DRAGON, in().mode(Mode.OFF).phase(1).pick(), "off: STEWARD keeps the dragon's music");
        assertTrue(MusicContext.DRAGON.vanillaMusic() && !MusicContext.DRAGON.score());
        assertEquals(MusicContext.HEX_HALL, in().mode(Mode.STORY_ONLY).place(Place.HEX_HALL).pick(), "story-only keeps the story's silences");
        assertEquals(MusicContext.SEVENTH_MOURNING, in().mode(Mode.STORY_ONLY).place(Place.SEVENTH_AFTER).pick());
        assertEquals(MusicContext.STEWARD_1, in().mode(Mode.STORY_ONLY).phase(1).pick(), "story-only keeps the fights");
        assertEquals(MusicContext.SEVENTH, in().mode(Mode.STORY_ONLY).place(Place.SEVENTH).pick());
        assertEquals(MusicContext.VANILLA, in().mode(Mode.STORY_ONLY).place(Place.FACILITY).pick(), "and vanilla elsewhere");
        In t = in().mode(Mode.STORY_ONLY);
        t.title = true;
        assertEquals(MusicContext.VANILLA, t.pick());
    }

    @Test
    void endingCues() {
        assertEquals(MusicContext.ENDING, MusicContext.ending(MusicContext.ENDING_CUE));
        assertEquals(MusicContext.ENDING_DARK, MusicContext.ending(MusicContext.ENDING_DARK_CUE | MusicContext.POST_GAME));
        assertEquals(null, MusicContext.ending(MusicContext.REVEALED));
        assertTrue(MusicContext.ENDING.score() && !MusicContext.ENDING.loops());
    }

    @Test
    void placesRoundTripThroughTheCue() {
        for (Place p : Place.values()) assertEquals(p, Place.of(p.ordinal()));
        assertEquals(Place.NONE, Place.of(99));
    }
}

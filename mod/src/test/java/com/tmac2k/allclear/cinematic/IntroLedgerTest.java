package com.tmac2k.allclear.cinematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tmac2k.allclear.cinematic.CinematicController.Outcome;
import com.tmac2k.allclear.cinematic.IntroLedger.Status;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class IntroLedgerTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();

    private IntroLedger eligible() {
        IntroLedger l = new IntroLedger();
        l.setWorldEligible(true);
        return l;
    }

    @Test
    void existingSavesDoNotPlayIt() {
        IntroLedger l = new IntroLedger();   // what an old save loads as
        assertFalse(l.isWorldEligible());
        assertFalse(l.shouldAutoPlay(alice));
    }

    @Test
    void newWorldPlaysItOncePerPlayer() {
        IntroLedger l = eligible();
        assertTrue(l.shouldAutoPlay(alice));
        l.begin(alice);
        assertEquals(Status.IN_PROGRESS, l.status(alice));
        assertTrue(l.shouldAutoPlay(alice), "unfinished: offered again next join");
        assertTrue(l.finish(alice, Outcome.COMPLETED, 1));
        assertEquals(Status.COMPLETE, l.status(alice));
        assertFalse(l.shouldAutoPlay(alice), "rejoining a completed save: no intro");
        assertTrue(l.shouldAutoPlay(bob), "another new player still gets it");
    }

    @Test
    void finishCountsOnce() {
        IntroLedger l = eligible();
        l.begin(alice);
        assertTrue(l.finish(alice, Outcome.SKIPPED, 1));
        assertFalse(l.finish(alice, Outcome.COMPLETED, 1), "duplicate finish ignored");
        IntroLedger.Record r = l.record(alice);
        assertTrue(r.skipped, "the first result stands");
        assertFalse(r.failed);
    }

    @Test
    void finishNeedsAStartedIntro() {
        IntroLedger l = eligible();
        assertFalse(l.finish(alice, Outcome.COMPLETED, 1));
        assertEquals(Status.NOT_STARTED, l.status(alice));
    }

    @Test
    void cancelledIsNotAFinish() {
        IntroLedger l = eligible();
        l.begin(alice);
        assertFalse(l.finish(alice, Outcome.CANCELLED, 1));
        assertEquals(Status.IN_PROGRESS, l.status(alice));
    }

    @Test
    void errorFallbackCompletesAndIsMarked() {
        IntroLedger l = eligible();
        l.begin(alice);
        assertTrue(l.finish(alice, Outcome.ERROR, 1));
        assertTrue(l.record(alice).failed);
        assertFalse(l.shouldAutoPlay(alice));
    }

    @Test
    void disconnectPartwayOffersResume() {
        IntroLedger l = eligible();
        l.begin(alice);
        assertTrue(l.progress(alice, 6, "03_last_goodbye"));
        assertEquals(6, l.resumeScene(alice));
        assertEquals("03_last_goodbye", l.resumeSceneId(alice));
        assertFalse(l.progress(alice, -1, "history_steward"));
        assertFalse(l.progress(alice, IntroLedger.MAX_SCENE_INDEX + 1, "history_steward"));
        assertFalse(l.progress(alice, 2, "Not An Id!"), "malformed ids are refused");
        assertEquals("03_last_goodbye", l.resumeSceneId(alice));
        l.finish(alice, Outcome.COMPLETED, 1);
        assertEquals(0, l.resumeScene(alice));
        assertEquals("", l.resumeSceneId(alice));
        assertFalse(l.progress(alice, 3, "02_project_lifeboat"), "no progress after completion");
    }

    @Test
    void positionOnlySavesFromTheFirstCutMapToStableIds() {
        // Older builds saved "LastScene" only, as a position in the 13-scene cut.
        assertEquals(13, IntroLedger.V1_SCENE_ORDER.size());
        assertEquals("01_world_divided", IntroLedger.legacySceneId(0));
        assertEquals("06_the_recall", IntroLedger.legacySceneId(5));
        assertEquals("13_all_clear", IntroLedger.legacySceneId(12));
        assertEquals("", IntroLedger.legacySceneId(13));
        assertEquals("", IntroLedger.legacySceneId(-1));
        // Every scene of the first cut still exists in the revised one (or was cut and maps to the
        // scene that replaced it), so resume lands on the same picture or the one after it.
        CinematicDefinition def = ShippedResources.act0();
        for (int i = 0; i < 13; i++) {
            String id = IntroLedger.currentSceneId(IntroLedger.legacySceneId(i));
            int now = def.resumeIndex(id);
            assertEquals(id, def.scene(now).id(), "old position " + i);
            assertTrue(now >= i, "old position " + i + " never resumes earlier than it was");
        }
        assertEquals(def.indexOf("06_the_recall"), def.resumeIndex(IntroLedger.legacySceneId(5)),
                "old position 5 resumes at the recall, not at whatever is 6th now");
    }

    @Test
    void aSaveOnTheCutExplorerSceneResumesAtFarewell() {
        IntroLedger l = eligible();
        l.begin(alice);
        assertTrue(l.progress(alice, 12, "09_the_explorer"));
        assertEquals("10_farewell", l.resumeSceneId(alice));
        CinematicDefinition def = ShippedResources.act0();
        assertEquals(-1, def.indexOf("09_the_explorer"));
        for (String retired : IntroLedger.RETIRED_SCENES.keySet()) {
            assertEquals(-1, def.indexOf(retired), retired + " is not in the cut");
            assertTrue(def.indexOf(IntroLedger.currentSceneId(retired)) >= 0, retired + " maps to a live scene");
        }
        assertEquals("05_the_signal", IntroLedger.currentSceneId("05_the_signal"), "live ids pass through");
    }

    @Test
    void unknownSceneIdRestartsOnlyThePlayback() {
        CinematicDefinition def = ShippedResources.act0();
        assertEquals(0, def.resumeIndex(""));
        assertEquals(0, def.resumeIndex(null));
        assertEquals(0, def.resumeIndex("scene_from_a_future_cut"));
        assertEquals(4, def.resumeIndex("history_breaking_point"));
    }

    @Test
    void completedPlayersStayCompleteAcrossTheRevision() {
        IntroLedger l = eligible();
        l.begin(alice);
        l.finish(alice, Outcome.COMPLETED, 1);
        // The revised cut keeps completionVersion 1 and never re-offers a finished opening.
        assertEquals(1, ShippedResources.act0().completionVersion());
        assertFalse(l.shouldAutoPlay(alice));
    }

    @Test
    void resetReplaysOnNextJoin() {
        IntroLedger l = eligible();
        l.begin(alice);
        l.finish(alice, Outcome.COMPLETED, 1);
        l.reset(alice);
        assertTrue(l.shouldAutoPlay(alice));
        assertEquals(Status.NOT_STARTED, l.status(alice));
    }

    @Test
    void recordIsACopy() {
        IntroLedger l = eligible();
        l.begin(alice);
        l.record(alice).status = Status.COMPLETE;
        assertEquals(Status.IN_PROGRESS, l.status(alice));
    }

    @Test
    void completionVersionIsKept() {
        IntroLedger l = eligible();
        l.begin(alice);
        l.finish(alice, Outcome.COMPLETED, 3);
        assertEquals(3, l.record(alice).completionVersion);
        assertEquals(1, l.record(alice).starts);
    }
}

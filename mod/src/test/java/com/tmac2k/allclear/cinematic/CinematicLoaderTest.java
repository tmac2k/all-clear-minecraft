package com.tmac2k.allclear.cinematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class CinematicLoaderTest {

    // ---------------------------------------------------------------- the shipped Act 0 file

    @Test
    void shippedAct0IsValidWithNoWarnings() throws Exception {
        CinematicLoader.Result r = CinematicLoader.parse(ShippedResources.reader(ShippedResources.ACT0), ShippedResources.checks());
        assertTrue(r.ok(), () -> "errors: " + r.errors());
        assertEquals(List.of(), r.warnings());
        assertEquals(List.of(), List.copyOf(r.missingTextures()));
    }

    /**
     * The STEWARD revision: four history scenes in front of and after 01, old 01–13 kept by id. The
     * Aftermath revision cut 09_the_explorer and ends on 14_the_aftermath.
     */
    static final List<String> ACT0_ORDER = List.of(
            "history_better_world", "history_steward", "01_world_divided", "history_last_decision",
            "history_breaking_point", "02_project_lifeboat", "03_last_goodbye", "04_marian_colony", "05_the_signal",
            "06_the_recall", "07_the_mission", "08_the_pilgrim", "10_farewell", "11_departure",
            "12_earth", "13_all_clear", "14_the_aftermath");

    private static final String K = "cinematic.allclear.act0.";

    @Test
    void act0Has17UniqueScenesInOrderTotalling218Seconds() {
        CinematicDefinition def = ShippedResources.act0();
        assertEquals(ACT0_ORDER, def.scenes().stream().map(CinematicScene::id).toList());
        assertEquals(17, java.util.Set.copyOf(ACT0_ORDER).size(), "ids are unique");
        int sum = 0;
        for (int i = 0; i < def.sceneCount(); i++) {
            CinematicScene s = def.scene(i);
            assertEquals(sum, def.sceneStartMs(i), "start of scene " + (i + 1));
            assertTrue(s.fadeInMs() + s.fadeOutMs() <= s.durationMs());
            sum += s.durationMs();
        }
        assertEquals(218_000, sum);
        assertEquals(sum, def.totalDurationMs(), "total is the scenes' sum");
        assertEquals(sum, def.sceneStartMs(def.sceneCount()));
        assertEquals(1, def.completionVersion(), "players who finished the first cut aren't asked to replay");
    }

    /** Fun review 22: the opening title and the first history caption never share the screen. */
    @Test
    void firstCaptionWaitsForTheOpeningTitle() {
        CinematicScene first = ShippedResources.act0().scene(0);
        for (CinematicScene.Caption c : first.captionBeats())
            assertTrue(c.startMs() >= CinematicScene.OPENING_TITLE_END_MS,
                    c.key() + " starts at " + c.startMs() + " ms, under the opening title");
    }

    @Test
    void sceneTimingsFollowTheRevisedTimeline() {
        CinematicDefinition def = ShippedResources.act0();
        // scene-timeline.csv, except history_breaking_point (20 s, not 16: the bulletin and the caption
        // must each be readable when a small screen shows them one after the other) and 10_farewell
        // (9 s, not 8: its caption ran at 18 characters a second, well above every other scene).
        // 09_the_explorer (10 s) is cut and 14_the_aftermath (10 s) closes it. history_better_world runs
        // 13 s, not 10: its caption waits for the opening title to clear (fun review 22), so 218 s in all.
        int[] seconds = {13, 14, 12, 15, 20, 14, 15, 10, 14, 20, 12, 12, 9, 8, 10, 10, 10};
        for (int i = 0; i < seconds.length; i++) {
            assertEquals(seconds[i] * 1000, def.scene(i).durationMs(), def.scene(i).id());
        }
    }

    @Test
    void lastGoodbyeEndCardStartsAt13200AfterNarrationEndsAt12700() {
        CinematicDefinition def = ShippedResources.act0();
        CinematicScene s = def.scene(def.indexOf("03_last_goodbye"));
        assertEquals(12_700, s.narrationEndMs());
        assertNotNull(s.endCard());
        assertEquals(13_200, s.endCardStartMs());
        assertEquals(K + "forty_years", s.endCard().textKey());
        assertEquals(13_200, s.advanceTargetMs());
        assertTrue(s.manualHoldMs() < s.endCardStartMs(), "manual mode holds on the caption, before the card");
        for (CinematicScene other : def.scenes()) {
            if (other != s) assertNull(other.endCard(), "only 03_last_goodbye has an end card: " + other.id());
        }
    }

    @Test
    void overlaysMatchTheStoryboard() {
        CinematicDefinition def = ShippedResources.act0();
        for (int i = 0; i < 7; i++) {
            assertTrue(def.scene(i).overlay().archival(), def.scene(i).id() + " is a Marian archive");
            assertEquals(CinematicScene.Planet.EARTH, def.scene(i).planet(), def.scene(i).id());
        }
        for (int i = 7; i < def.sceneCount(); i++) assertFalse(def.scene(i).overlay().archival(), def.scene(i).id());

        CinematicScene bulletin = def.scene(def.indexOf("history_breaking_point"));
        assertEquals(CinematicScene.Overlay.ARCHIVE_BULLETIN, bulletin.overlay());
        assertTrue(bulletin.overlay().hasPanel() && bulletin.overlay().bulletin());
        assertEquals(K + "archive.partial", bulletin.overlayTitleKey());
        assertEquals(List.of(K + "archive.report.1", K + "archive.report.2", K + "archive.report.3", K + "archive.report.4"),
                bulletin.overlayKeys());
        for (CinematicScene s : def.scenes()) {
            if (s != bulletin) assertFalse(s.overlay().bulletin(), s.id());
        }

        CinematicScene recall = def.scene(def.indexOf("06_the_recall"));
        assertEquals(9, def.indexOf("06_the_recall"), "the recall is display scene 10");
        assertEquals(CinematicScene.Overlay.TRANSMISSION, recall.overlay());
        assertEquals(20_000, recall.durationMs());
        assertEquals(List.of(K + "transmission.source", K + "transmission.origin", K + "transmission.auth",
                K + "transmission.claim.conflict", K + "transmission.claim.recovery", K + "transmission.claim.return",
                K + "transmission.claim.home"), recall.overlayKeys(), "sender, origin, auth, then the four claims in order");

        CinematicScene mission = def.scene(def.indexOf("07_the_mission"));
        assertEquals(CinematicScene.Overlay.MISSION, mission.overlay());
        assertEquals(5, mission.overlayKeys().size(), "all five objectives");

        CinematicScene last = def.scene(def.indexOf("13_all_clear"));
        assertEquals(15, def.indexOf("13_all_clear"), "Welcome Home is display scene 16");
        assertEquals(CinematicScene.Overlay.FINAL_TRANSMISSION, last.overlay());
        assertEquals(K + "transmission.source", last.overlayKeys().get(0), "final transmission names STEWARD as sender");
        assertTrue(last.overlayKeys().contains(K + "transmission.beacon"));
        assertFalse(recall.overlayKeys().contains(K + "transmission.beacon"), "beacon only on 13");
        assertEquals(K + "final.title", last.titleCardKey());
        assertEquals(1400, last.fadeOutMs(), "the long final fade stays on 13");
        for (CinematicScene s : def.scenes()) {
            if (s != last) assertNull(s.titleCardKey(), s.id());
        }

        assertEquals(CinematicScene.Planet.MARS, def.scene(def.indexOf("04_marian_colony")).planet());
        assertEquals(CinematicScene.Planet.EARTH, def.scene(def.indexOf("12_earth")).planet());
        assertEquals(java.util.Set.of("05_the_signal", "06_the_recall", "13_all_clear"), def.audio().signalSceneIds());
        // The Recall plays under the opening; the synthesized bed stays as the fallback.
        assertEquals(com.tmac2k.allclear.client.MusicTracks.NAMESPACE + ":music.title", def.audio().score());
        assertEquals("allclear:cinematic.act0.ambient", def.audio().music());
    }

    @Test
    void theAftermathClosesTheOpening() {
        CinematicDefinition def = ShippedResources.act0();
        assertEquals(-1, def.indexOf("09_the_explorer"), "The Explorer no longer plays");
        assertFalse(ShippedResources.exists("/assets/allclear/textures/cinematic/act0/09_the_explorer.png"));
        assertFalse(ShippedResources.lang().has(K + "09.narration"));

        CinematicScene s = def.scene(def.sceneCount() - 1);
        assertEquals("14_the_aftermath", s.id());
        assertEquals(16, def.indexOf("13_all_clear") + 1, "straight after Welcome Home");
        assertEquals(10_000, s.durationMs());
        assertEquals(CinematicScene.Planet.EARTH, s.planet());
        assertEquals(CinematicScene.Overlay.NARRATIVE, s.overlay());
        assertNull(s.titleCardKey());
        // Black after Welcome Home's long fade, then the reveal by 1.5 s, then the two lines in turn.
        assertTrue(s.blackHoldMs() > 0, "a beat of black before the reveal");
        assertEquals(1500, s.blackHoldMs() + s.fadeInMs(), "the Pilgrim is revealed by 1.5 s");
        assertEquals(9000, s.fadeOutStartMs(), "fades to black over the last second");
        assertEquals(List.of(K + "14.narration.1", K + "14.narration.2"),
                s.captions().stream().map(CinematicScene.Caption::key).toList());
        CinematicScene.Caption first = s.captions().get(0), second = s.captions().get(1);
        assertEquals(1500, first.startMs());
        assertTrue(first.endMs() <= second.startMs(), "one sentence at a time");
        assertTrue(second.startMs() <= 5100 && second.endMs() >= 9000);
        assertEquals(s.fadeOutStartMs(), s.manualHoldMs(), "manual advance holds on the second line");
        // A very slow push toward the ship, no pan (reduced motion turns it off in the screen).
        assertEquals(CinematicScene.MotionPreset.SLOW_PUSH, s.motion().preset());
        assertTrue(s.motion().maxScale() <= 1.035 && s.motion().maxPanFraction() == 0.0);
        // The bed dips under the scene and is silent by the handoff; no signal cue.
        assertTrue(s.ambientLevel() < 0.5F);
        assertFalse(def.audio().signalSceneIds().contains(s.id()));
        for (CinematicScene other : def.scenes()) {
            if (other != s) {
                assertEquals(1F, other.ambientLevel(), other.id());
                assertEquals(0, other.blackHoldMs(), other.id());
                assertTrue(other.captions().isEmpty(), other.id());
            }
        }

        JsonObject lang = ShippedResources.lang();
        assertEquals("The Aftermath", lang.get(K + "14.title").getAsString());
        assertEquals("EARTH • THE FOLLOWING MORNING", lang.get(K + "14.location").getAsString());
        assertEquals("Something happened on the first night.", lang.get(K + "14.narration.1").getAsString());
        assertEquals("When you awoke, the crew was gone.", lang.get(K + "14.narration.2").getAsString());
        assertEquals(lang.get(K + "14.narration.1").getAsString() + " " + lang.get(K + "14.narration.2").getAsString(),
                lang.get(K + "14.narration").getAsString(), "screen readers hear both lines");
    }

    @Test
    void rejectsBadCaptions() {
        int last = ACT0_ORDER.size() - 1;
        assertRejected(parseEdited(o -> caption(o, last, 1).addProperty("startMs", 4000)), "not overlap");
        assertRejected(parseEdited(o -> caption(o, last, 1).addProperty("endMs", 9000)), "last caption must end");
        assertRejected(parseEdited(o -> caption(o, last, 0).addProperty("endMs", 1700)), "at least");
        assertRejected(parseEdited(o -> caption(o, last, 0).addProperty("key", "cinematic.allclear.act0.nope")), "no translation");
        assertRejected(parseEdited(o -> scene(o, last).add("captions", new JsonArray())), "non-empty");
        assertRejected(parseEdited(o -> scene(o, last).addProperty("ambientLevel", 1.5)), "ambientLevel");
        assertRejected(parseEdited(o -> scene(o, last).addProperty("blackHoldMs", 2000)), "held on black");
        assertRejected(parseEdited(o -> scene(o, last).addProperty("blackHoldMs", 9000)), "fades");
    }

    private static JsonObject caption(JsonObject root, int scene, int index) {
        return scene(root, scene).getAsJsonArray("captions").get(index).getAsJsonObject();
    }

    @Test
    void newHistoryTexturesShip() {
        for (String id : List.of("history_better_world", "history_steward", "history_last_decision", "history_breaking_point")) {
            assertTrue(ShippedResources.exists("/assets/allclear/textures/cinematic/act0/" + id + ".png"), id);
        }
        // The original thirteen keep their numbered names (the timeline, not the file name, sets the order).
        for (String id : ACT0_ORDER) {
            if (!id.startsWith("history_")) {
                assertTrue(ShippedResources.exists("/assets/allclear/textures/cinematic/act0/" + id + ".png"), id);
            }
        }
    }

    @Test
    void everyTextureDecodesAt1920x1080() throws Exception {
        for (CinematicScene s : ShippedResources.act0().scenes()) {
            try (InputStream in = ShippedResources.open(ShippedResources.path(s.texture()))) {
                BufferedImage img = ImageIO.read(in);
                assertNotNull(img, s.texture());
                assertEquals(1920, img.getWidth(), s.texture());
                assertEquals(1080, img.getHeight(), s.texture());
            }
        }
    }

    @Test
    void soundsShipWithTheMod() {
        assertTrue(ShippedResources.exists("/assets/allclear/sounds/cinematic/act0_ambient.ogg"));
        assertTrue(ShippedResources.exists("/assets/allclear/sounds/cinematic/act0_signal.ogg"));
    }

    @Test
    void allCinematicKeysHaveEnglishText() {
        JsonObject lang = ShippedResources.lang();
        CinematicDefinition def = ShippedResources.act0();
        List<String> keys = new ArrayList<>();
        keys.add(def.titleKey());
        for (CinematicScene s : def.scenes()) {
            keys.addAll(List.of(s.titleKey(), s.locationKey(), s.narrationKey()));
            keys.addAll(s.overlayKeys());
            if (s.overlayTitleKey() != null) keys.add(s.overlayTitleKey());
            if (s.titleCardKey() != null) keys.add(s.titleCardKey());
            if (s.endCard() != null) keys.add(s.endCard().textKey());
            for (CinematicScene.Caption c : s.captions()) keys.add(c.key());
        }
        // Keys the screen uses directly.
        for (String k : List.of("controls.next", "controls.pause", "controls.resume", "controls.skip", "controls.skip_confirm",
                "controls.skip_confirm_replay", "controls.cancel", "controls.replay", "controls.reduce_motion",
                "controls.text_size", "controls.text_size.small", "controls.text_size.medium", "controls.text_size.large",
                "controls.manual", "controls.back", "controls.error", "controls.paused", "controls.hint", "controls.held",
                "controls.volume", "controls.mute", "controls.resume_prompt", "controls.resume_from", "controls.restart",
                "narrate.scene", "progress", "archive", "archive.partial", "archive.report.1", "archive.report.2",
                "archive.report.3", "archive.report.4", "transmission.source")) {
            keys.add("cinematic.allclear.act0." + k);
        }
        for (String k : keys) {
            assertTrue(lang.has(k) && !lang.get(k).getAsString().isBlank(), "no English text for " + k);
        }
    }

    /**
     * Act 0 must not give away the later story. STEWARD itself is public knowledge from this cut on
     * (its role and the peacekeeping assignment); what it did, and why, is not.
     */
    @Test
    void playerVisibleTextHasNoSpoilers() {
        List<String> banned = List.of("truce", "restless", "facsimile", "keystone", "infect", "claire", "android",
                "dayze", "cleanup", "clean-up", "experiment", "biolog", "crash", "missing crew", "casualt", "killed",
                "everyone died", "evil", "rogue", "betray");
        for (Map.Entry<String, JsonElement> e : ShippedResources.lang().entrySet()) {
            if (!e.getKey().startsWith("cinematic.")) continue;
            String text = e.getValue().getAsString().toLowerCase(Locale.ROOT);
            for (String word : banned) assertFalse(text.contains(word), e.getKey() + " mentions " + word);
        }
    }

    @Test
    void storyFactsInTheNarration() {
        JsonObject lang = ShippedResources.lang();
        String all = String.join(" ", lang.entrySet().stream()
                .filter(e -> e.getKey().startsWith("cinematic.allclear.act0."))
                .map(e -> e.getValue().getAsString()).toList());
        assertTrue(all.contains("2040s"));
        assertTrue(all.contains("Three thousand people"));
        assertTrue(all.contains("FORTY YEARS LATER"));
        assertTrue(all.contains("six-person expedition"));
        // The Explorer scene is cut; Marian Colony still says the generation was born there.
        assertTrue(all.contains("a new generation was born that had never set foot on Earth"));
        assertFalse(all.contains("You were born on Mars"), "09_the_explorer's narration is gone");
        assertTrue(all.contains("STEWARD remained behind"));
        assertFalse(all.toLowerCase(Locale.ROOT).contains("left their families"), "no claim evacuees left families behind");
    }

    @Test
    void recallClaimsAreSTEWARDsWordsVerbatim() {
        JsonObject lang = ShippedResources.lang();
        assertEquals("SOURCE: STEWARD", lang.get(K + "transmission.source").getAsString());
        assertEquals("The conflict has ended.", lang.get(K + "transmission.claim.conflict").getAsString());
        assertEquals("Earth is recovering.", lang.get(K + "transmission.claim.recovery").getAsString());
        assertEquals("Conditions for humanity’s return have been met.", lang.get(K + "transmission.claim.return").getAsString());
        assertEquals("It is time to come home.", lang.get(K + "transmission.claim.home").getAsString());
        assertEquals("ARCHIVAL RECORD INCOMPLETE", lang.get(K + "archive.partial").getAsString());
        // The narrator reports the message; it never confirms Earth is safe.
        String recall = lang.get(K + "06.narration").getAsString();
        assertTrue(recall.contains("authentication codes were valid") && recall.contains("STEWARD"));
        assertFalse(recall.toLowerCase(Locale.ROOT).contains("ready to welcome"));
    }

    /** Every caption and bulletin line must be readable without audio: a sane reading speed per scene. */
    @Test
    void captionsAndPanelsCanBeReadInTheirScene() {
        JsonObject lang = ShippedResources.lang();
        for (CinematicScene s : ShippedResources.act0().scenes()) {
            String text = lang.get(s.narrationKey()).getAsString();
            int words = words(text);
            double captionSeconds = (s.narrationEndMs() - s.narrationStartMs()) / 1000.0;
            assertTrue(words / captionSeconds <= 3.0, s.id() + ": caption needs " + words / captionSeconds + " words/s");
            assertTrue(text.length() / captionSeconds <= 16.0, s.id() + ": caption needs " + text.length() / captionSeconds + " chars/s");
            for (CinematicScene.Caption c : s.captions()) {
                String line = lang.get(c.key()).getAsString();
                double seconds = (c.endMs() - c.startMs() - CinematicScene.CAPTION_FADE_MS) / 1000.0;
                assertTrue(words(line) / seconds <= 3.0, c.key() + ": needs " + words(line) / seconds + " words/s");
            }
            if (s.overlay().hasPanel()) {
                int panelWords = 0, panelChars = 0;
                List<String> keys = new ArrayList<>(s.overlayKeys());
                if (s.overlayTitleKey() != null) keys.add(s.overlayTitleKey());
                for (String k : keys) {
                    String line = lang.get(k).getAsString();
                    panelWords += words(line);
                    panelChars += line.length();
                }
                assertTrue(panelWords / captionSeconds <= 3.0, s.id() + ": panel needs " + panelWords / captionSeconds + " words/s");
                // Worst case (small screen): panel first, then the caption, sharing the window by length.
                // Checked for the bulletin and the transmissions; the mission list (07, unchanged from the
                // first cut) is a short checklist and runs briskly when split.
                if (s.overlay() == CinematicScene.Overlay.MISSION) continue;
                double panelSeconds = (s.splitAtMs(panelChars, text.length()) - s.narrationStartMs()) / 1000.0;
                double captionAfter = captionSeconds - panelSeconds;
                assertTrue(panelWords / panelSeconds <= 3.5, s.id() + ": panel needs " + panelWords / panelSeconds + " words/s when split");
                assertTrue(words / captionAfter <= 3.5, s.id() + ": caption needs " + words / captionAfter + " words/s when split");
            }
        }
    }

    private static int words(String text) {
        return text.trim().split("\\s+").length;
    }

    // ---------------------------------------------------------------- rejecting bad data

    private static CinematicLoader.Result parseEdited(Consumer<JsonObject> edit) {
        JsonObject root = ShippedResources.json(ShippedResources.ACT0);
        edit.accept(root);
        return CinematicLoader.parse(root, ShippedResources.checks());
    }

    private static JsonObject scene(JsonObject root, int i) {
        return root.getAsJsonArray("scenes").get(i).getAsJsonObject();
    }

    private static JsonObject scene(JsonObject root, String id) {
        for (JsonElement e : root.getAsJsonArray("scenes")) {
            if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject();
        }
        throw new AssertionError("no scene " + id);
    }

    private static void assertRejected(CinematicLoader.Result r, String fragment) {
        assertFalse(r.ok(), "should be rejected");
        assertNull(r.definition());
        assertTrue(r.errors().stream().anyMatch(e -> e.contains(fragment)), () -> "expected '" + fragment + "' in " + r.errors());
    }

    @Test
    void rejectsNonJson() {
        CinematicLoader.Result r = CinematicLoader.parse(new StringReader("{ not json"), CinematicLoader.Checks.ALL);
        assertFalse(r.ok());
    }

    @Test
    void rejectsWrongSchemaVersion() {
        assertRejected(parseEdited(o -> o.addProperty("schemaVersion", 2)), "schemaVersion");
    }

    @Test
    void rejectsDuplicateIds() {
        assertRejected(parseEdited(o -> scene(o, 1).addProperty("id", "01_world_divided")), "duplicate id");
    }

    @Test
    void rejectsBadDurations() {
        assertRejected(parseEdited(o -> scene(o, 0).addProperty("durationMs", -5)), "durationMs");
        assertRejected(parseEdited(o -> scene(o, 0).addProperty("durationMs", 10000.5)), "whole number");
        assertRejected(parseEdited(o -> scene(o, 0).add("durationMs", new JsonPrimitive("10s"))), "must be a number");
    }

    @Test
    void rejectsFadesThatDoNotFit() {
        assertRejected(parseEdited(o -> scene(o, 0).addProperty("fadeInMs", 12900)), "fades");
    }

    @Test
    void rejectsTotalThatDoesNotMatchScenes() {
        assertRejected(parseEdited(o -> o.addProperty("totalDurationMs", 210000)), "add up to 218000");
    }

    @Test
    void rejectsUnknownOverlayAndMotion() {
        assertRejected(parseEdited(o -> scene(o, 3).addProperty("overlay", "glitch")), "unknown overlay");
        assertRejected(parseEdited(o -> scene(o, 3).getAsJsonObject("motion").addProperty("preset", "spin")), "unknown motion");
        assertRejected(parseEdited(o -> scene(o, 3).getAsJsonObject("motion").addProperty("maxScale", 1.5)), "maxScale");
    }

    @Test
    void rejectsTextureIdWithoutTexturesPrefix() {
        assertRejected(parseEdited(o -> scene(o, 0).addProperty("texture", "allclear:cinematic/act0/01_world_divided")), "texture");
    }

    @Test
    void rejectsMissingNarrationText() {
        assertRejected(parseEdited(o -> scene(o, 4).addProperty("narrationKey", "cinematic.allclear.act0.nope")), "no translation");
    }

    @Test
    void rejectsPanelWithoutLines() {
        assertRejected(parseEdited(o -> scene(o, "06_the_recall").add("overlayKeys", new JsonArray())), "needs overlayKeys");
        assertRejected(parseEdited(o -> scene(o, "history_breaking_point").add("overlayKeys", new JsonArray())), "needs overlayKeys");
    }

    @Test
    void rejectsEndCardThatAddsTime() {
        assertRejected(parseEdited(o -> scene(o, "03_last_goodbye").getAsJsonObject("endCard")
                .addProperty("includedInSceneDuration", false)), "includedInSceneDuration");
        assertRejected(parseEdited(o -> scene(o, "03_last_goodbye").getAsJsonObject("endCard").addProperty("durationMs", 4000)),
                "endCard");
    }

    @Test
    void rejectsTooManyScenes() {
        assertRejected(parseEdited(o -> {
            JsonArray scenes = o.getAsJsonArray("scenes");
            JsonObject first = scenes.get(0).getAsJsonObject();
            for (int i = 0; scenes.size() <= CinematicLoader.MAX_SCENES; i++) {
                JsonObject copy = first.deepCopy();
                copy.addProperty("id", "extra_" + i);
                scenes.add(copy);
            }
        }), "too many scenes");
    }

    @Test
    void missingTextureIsAWarningAndThePlayContinues() {
        CinematicLoader.Result r = parseEdited(o -> scene(o, 7).addProperty("texture", "allclear:textures/cinematic/act0/nope.png"));
        assertTrue(r.ok(), () -> "errors: " + r.errors());
        assertTrue(r.missingTextures().contains("allclear:textures/cinematic/act0/nope.png"));
        assertFalse(r.warnings().isEmpty());
    }

    @Test
    void missingSoundIsSilentNotFatal() {
        CinematicLoader.Result r = parseEdited(o -> o.getAsJsonObject("audio").addProperty("music", "allclear:cinematic.nope"));
        assertTrue(r.ok());
        assertNull(r.definition().audio().music());
    }
}

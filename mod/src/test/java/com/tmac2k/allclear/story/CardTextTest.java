package com.tmac2k.allclear.story;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * What the objective cards say (docs/clarity-audit.md): a card has the title of its quest, its hint fits, and no
 * player-facing text brings back a name that was dropped for another. Whether a card has an arrow is checked where the
 * steps are, in {@code StoryGameTests.everyCardShowsTheWay}.
 */
class CardTextTest {
    /** What fits the card without covering the view: about five lines at its widest. */
    static final int MAX_WORDS = 26, MAX_CHARS = 132;

    /** Each card and the quest it stands for. */
    static final Map<String, String> QUEST = new LinkedHashMap<>();
    static {
        String[] same = {"ch1: seats log cut_free shelter dawn trail pages radio anyone", "ch2: follow gate gift report porchlight",
                "ch3: edge deep ingot beacon suit landing", "ch4: choir pick shards lens pattern used_to_be", "ch5: seven protocol field_log signed",
                "ch6: fluix armistice relay site contact", "ch7: pods likeness blanks map hexium mandate built_it", "ch8: silo argus sovereign rocket", "ch9: keystone order", "ch10: berth"};
        for (String line : same) for (String id : line.substring(line.indexOf(' ') + 1).split(" ")) QUEST.put(id, line.substring(0, line.indexOf(':')) + "." + id);
        String[][] named = {{"holds", "ch4.hold"}, {"vigil_ingots", "ch4.vigil_ingot"}, {"vigil_suit", "ch4.suit"}, {"bunker", "ch5.bunkers"}, {"first_listener", "ch5.listener"},
                {"ear", "ch6.bowl"}, {"ear_turn", "ch6.lock"}, {"ring_aboard", "ch6.climb"}, {"ring_door", "ch6.climb"}, {"ring_offer", "ch6.hold"}, {"first_word", "ch6.report"}, {"first_word_ring", "ch6.report"},
                {"enter", "ch7.why"}, {"perimeter", "ch7.feed"}, {"inside", "ch7.enter"}, {"lift_off", "ch8.leave"}, {"last_report", "ch8.onward"}, {"last_night", "ch9.night"}, {"home", "ch9.home"},
                {"station_1", "ch1.repeater"}, {"station_2", "ch3.rooftop"}, {"station_3", "ch3.tower"}, {"station_4", "ch4.hop"}, {"station_5", "ch5.exchange"}, {"cradle", "ch5.lab_found"}, {"cradle_deep", "ch5.lab_deep"}, {"cradle_drive", "ch5.lab_drive"}, {"cradle_reactor", "ch5.lab_reactor"}};
        for (String[] n : named) QUEST.put(n[0], n[1]);
    }

    /** Cards that have no quest title to share, and why. */
    static final Map<String, String> ALONE = Map.ofEntries(
            Map.entry("ship_bunk", "the second half of Someone Left a Light On, once aboard"),
            Map.entry("base", "one card for two quests: A Working Mine, and Smelters and Power"),
            Map.entry("ear_start", "the first of The Big Dish's three beats"),
            Map.entry("ear_clear", "the second of them"),
            Map.entry("ring_visor", "a need of The Climb, only for players without a visor"),
            Map.entry("ring_relay", "only for players who fly up before they have a relay"),
            Map.entry("ring_cut", "the fight that ends The Switching Core"),
            Map.entry("heard", "names whichever quests are left"),
            Map.entry("launch", "the flight in All Clear, before the last step has its name"),
            Map.entry("jam_ring", "STEWARD's answer to a report: not in the book"),
            Map.entry("jam_mast", "the same, on the ground"));

    /** Names that were dropped, and what to say instead. */
    static final Map<Pattern, String> RETIRED = new LinkedHashMap<>();
    static {
        String[][] r = {{"(?<!hold: )Dungeons Arise (ruin|structure|chest)", "hold"}, {"relay substation", "shield relay"}, {"perimeter relay", "shield relay"},
                {"Vigil Upgrade Template", "Vigil Suit Upgrade"}, {"full Vigilite armou?r", "full Vigil suit"}, {"STEWARD's mast", "STEWARD's jammer"},
                {"Facility Bearing", "Facility Compass"}, {"[Ff]ollow the masts", "follow the pylons"}, {"Click the checkmark below", "click the checkmark under Tasks"},
                {"tick it off", "click the checkmark under Tasks"}, {"Find a Hold", "The Holds"}};
        for (String[] x : r) RETIRED.put(Pattern.compile(x[0]), x[1]);
    }

    static final Path ASSETS = Path.of("src/main/resources/assets"), BOOK = Path.of("../pack/config/ftbquests/quests"), TITLES = Path.of("../quests/titles.json");

    static Map<String, String> lang() throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        try (var dirs = Files.list(ASSETS)) {
            for (Path d : dirs.filter(x -> x.getFileName().toString().startsWith("allclear")).sorted().toList()) {
                Path f = d.resolve("lang/en_us.json");
                if (!Files.exists(f)) continue;
                JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
                for (var e : o.entrySet()) if (e.getValue().isJsonPrimitive()) out.put(e.getKey(), e.getValue().getAsString());
            }
        }
        return out;
    }

    static List<String> cards(Map<String, String> lang) {
        return lang.keySet().stream().filter(k -> k.matches("guidance\\.allclear\\.[a-z_0-9]+\\.hint")).map(k -> k.split("\\.")[2]).toList();
    }

    @Test
    void aCardAndItsQuestShareATitle() throws IOException {
        var lang = lang();
        JsonObject titles = JsonParser.parseString(Files.readString(TITLES)).getAsJsonObject();
        List<String> wrong = new ArrayList<>();
        for (String id : cards(lang)) {
            String title = lang.get("guidance.allclear." + id), quest = QUEST.get(id);
            if (ALONE.containsKey(id)) continue;
            if (quest == null) wrong.add(id + ": no quest and no reason (add it to QUEST or ALONE)");
            else if (!titles.has(quest)) wrong.add(id + ": there is no quest " + quest);
            else if (!titles.get(quest).getAsString().equals(title)) wrong.add(id + ": the card says \"" + title + "\", its quest " + quest + " says \"" + titles.get(quest).getAsString() + "\"");
        }
        assertTrue(cards(lang).size() > 80, "the cards were not found: " + cards(lang).size());
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void everyHintFitsTheCard() throws IOException {
        var lang = lang();
        List<String> wrong = new ArrayList<>();
        for (String id : cards(lang)) {
            String hint = lang.get("guidance.allclear." + id + ".hint");
            int words = hint.trim().split(" +").length;
            if (words > MAX_WORDS || hint.length() > MAX_CHARS) wrong.add(id + ": " + words + " words, " + hint.length() + " characters");
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    /** The narrowest screen a chapter title must fit, in interface pixels: the default 854x480 window, less a margin. */
    static final int SCREEN = 427 - 16;

    /** How wide the default font draws a line at normal size, in interface pixels. */
    static int width(String text) {
        int n = 0;
        for (char c : text.toCharArray()) {
            n += "i!,.:;|'".indexOf(c) >= 0 ? 2 : "l`".indexOf(c) >= 0 ? 3 : "It[] \"".indexOf(c) >= 0 ? 4 : "fk<>(){}*".indexOf(c) >= 0 ? 5 : 6;
        }
        return n;
    }

    /** Titles are drawn at four times normal size and subtitles at twice, and neither one wraps. */
    @Test
    void everyChapterTitleFitsTheScreen() throws IOException {
        var lang = lang();
        List<String> wrong = new ArrayList<>();
        for (int n = 0; n <= 9; n++) {
            String full = lang.get("story.allclear.chapter." + n), title = lang.get("story.allclear.chapter.title." + n), sub = lang.get("story.allclear.chapter.subtitle." + n);
            if (full == null || title == null || sub == null) {
                wrong.add(n + ": its name, title or subtitle is missing");
                continue;
            }
            if (!full.endsWith(title)) wrong.add(n + ": the title \"" + title + "\" is not the end of \"" + full + "\"");
            if (width(title) * 4 > SCREEN) wrong.add(n + ": the title is " + width(title) * 4 + " wide and " + SCREEN + " fits: " + title);
            if (width(sub) * 2 > SCREEN) wrong.add(n + ": the subtitle is " + width(sub) * 2 + " wide and " + SCREEN + " fits: " + sub);
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void noRetiredNameComesBack() throws IOException {
        List<String> wrong = new ArrayList<>();
        lang().forEach((k, v) -> look(k, v, wrong));
        try (var files = Files.walk(BOOK)) {
            var all = files.filter(f -> f.toString().endsWith(".snbt")).toList();
            assertTrue(all.size() > 10, "the quest book was not found");
            for (Path f : all) for (String line : Files.readAllLines(f)) look(f.getFileName().toString(), line, wrong);
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    private static void look(String where, String text, List<String> wrong) {
        RETIRED.forEach((p, instead) -> {
            var m = p.matcher(text);
            if (m.find()) wrong.add(where + ": \"" + m.group() + "\" is retired, say \"" + instead + "\"");
        });
    }
}

package com.tmac2k.allclear.music;

import com.tmac2k.allclear.music.tracks.AllClear;
import com.tmac2k.allclear.music.tracks.Burn;
import com.tmac2k.allclear.music.tracks.Carrier;
import com.tmac2k.allclear.music.tracks.FirstContact;
import com.tmac2k.allclear.music.tracks.FirstLight;
import com.tmac2k.allclear.music.tracks.Pack;
import com.tmac2k.allclear.music.tracks.Window;
import com.tmac2k.allclear.music.tracks.AsIfTheydKnown;
import com.tmac2k.allclear.music.tracks.CleanRooms;
import com.tmac2k.allclear.music.tracks.Cradle;
import com.tmac2k.allclear.music.tracks.DebrisRing;
import com.tmac2k.allclear.music.tracks.DigIn;
import com.tmac2k.allclear.music.tracks.Directive;
import com.tmac2k.allclear.music.tracks.HuntNight;
import com.tmac2k.allclear.music.tracks.Hold;
import com.tmac2k.allclear.music.tracks.LowGravity;
import com.tmac2k.allclear.music.tracks.Marian;
import com.tmac2k.allclear.music.tracks.Piece;
import com.tmac2k.allclear.music.tracks.Seventh;
import com.tmac2k.allclear.music.tracks.TheRecall;
import com.tmac2k.allclear.music.tracks.WhatTheDarkKeeps;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every piece, and the sound events of the music jar (namespace {@value #NAMESPACE}): one event per music
 * context, as weighted pools. An entry starting with {@code event:} points at another event, which is how
 * vanilla's own music joins a pool. The mod's {@code MusicTracks} names these events.
 */
public final class MusicCatalog {
    private MusicCatalog() {}

    public static final String NAMESPACE = "allclear_music";
    public static final String MOD_VERSION = "1.0.0";

    public static List<Piece> pieces() {
        return List.of(new TheRecall(), new Cradle(), new WhatTheDarkKeeps(), new AsIfTheydKnown(false), new AsIfTheydKnown(true),
                new Hold(), new HuntNight(), new DigIn(), new CleanRooms(), new Directive(1), new Directive(2), new Directive(3),
                new Seventh(), new DebrisRing(), new LowGravity(), new Marian(), new AllClear(false), new AllClear(true),
                new Pack(), new Window(), new FirstLight(), new Burn(), new Carrier(), new FirstContact());
    }

    /** A fourth down (E from A): resampling slows the piece by the same 25%. Every mode it lands in keeps A, D and E. */
    public static final String FOURTH_DOWN = "0.749";
    /** A fourth up. */
    public static final String FOURTH_UP = "1.335";

    /** Event name (without namespace) to its entries: "file:weight" or "event:minecraft:music.game:weight". */
    public static Map<String, List<String>> events() {
        Map<String, List<String>> e = new LinkedHashMap<>();
        e.put("music.title", List.of("the_recall:1"));
        // The overworld pools hold only ours: the director rolls a share of the track slots for them and leaves
        // the rest to Minecraft's own choice (MusicTracks.ourShare), biome music included.
        e.put("music.overworld_early", List.of("cradle:1"));
        // Night II: the same piece a fourth down (A aeolian to E aeolian), so the most-played track has two faces.
        e.put("music.night", List.of("what_the_dark_keeps:1", "what_the_dark_keeps@" + FOURTH_DOWN + ":1"));
        e.put("music.settlement", List.of("as_if_theyd_known:1"));
        e.put("music.settlement_after", List.of("as_if_theyd_known_after:1"));
        e.put("music.hold", List.of("hold:1"));
        e.put("music.hunt", List.of("hunt_night:1"));
        e.put("music.overworld_late", List.of("dig_in:1", "cradle:1"));
        e.put("music.facility", List.of("clean_rooms:1"));
        e.put("music.steward_1", List.of("directive_1:1"));
        e.put("music.steward_2", List.of("directive_2:1"));
        e.put("music.steward_3", List.of("directive_3:1"));
        e.put("music.seventh", List.of("seventh:1"));
        e.put("music.debris", List.of("debris_ring:1"));
        e.put("music.moon", List.of("low_gravity:1"));
        e.put("music.mars", List.of("marian:2", "low_gravity:1"));
        e.put("music.ending", List.of("all_clear:1"));
        e.put("music.ending_dark", List.of("too_late:1"));
        // All Clear left the post-game pool: it belongs to the ending, and to the title screen once one is reached.
        e.put("music.postgame", List.of("cradle:1", "dig_in:1", "marian:1"));
        // --- docs/music-critique.md
        e.put("music.title_after", List.of("the_recall:1", "all_clear:1"));
        e.put("music.overworld_accord", List.of("dig_in:1", "cradle:1", "carrier:2"));
        e.put("music.facility_alarm", List.of("clean_rooms@" + FOURTH_UP + ":1"));   // D lydian to G lydian
        e.put("music.deep", List.of("dig_in@" + FOURTH_DOWN + ":1"));                // A minor pent. to E minor pent.
        e.put("music.scorch", List.of("hold@" + FOURTH_DOWN + ":1"));                // E phrygian to B phrygian
        e.put("music.orbit", List.of("low_gravity@" + FOURTH_DOWN + ":1"));          // E dorian to B dorian
        e.put("music.argus_1", List.of("directive_1@" + FOURTH_DOWN + ":1"));        // A phrygian to E phrygian, 90 bpm
        e.put("music.argus_2", List.of("directive_2@" + FOURTH_DOWN + ":1"));
        e.put("music.likeness", List.of("directive_1:1"));
        e.put("music.pack", List.of("pack:1"));
        e.put("music.last_night", List.of("window:1"));
        e.put("music.first_light", List.of("first_light:1"));
        e.put("music.burn", List.of("burn:1"));
        e.put("music.first_contact", List.of("first_contact:1"));
        return e;
    }

    /**
     * The in-game volume of an event's files. Pieces are mastered to {@code targetDb} with the limiter left alone;
     * this sets where they sit against vanilla's music and the game. The scores the director plays itself (the
     * STEWARD stems, the Seventh, the endings) sit higher than the situational music.
     */
    public static double volume(String event) {
        return switch (event) {
            case "music.seventh", "music.argus_1", "music.argus_2", "music.likeness", "music.pack", "music.burn" -> 0.6;
            case "music.last_night", "music.first_light", "music.first_contact" -> 0.5;
            default -> event.startsWith("music.steward") || event.startsWith("music.ending") ? 0.6 : 0.4;
        };
    }

    public static String soundsJson() {
        StringBuilder sb = new StringBuilder("{\n");
        int i = 0;
        Map<String, List<String>> events = events();
        for (var entry : events.entrySet()) {
            sb.append("  \"").append(entry.getKey()).append("\": {\"sounds\": [");
            int j = 0;
            for (String s : entry.getValue()) {
                int colon = s.lastIndexOf(':');
                String weight = s.substring(colon + 1);
                String name = s.substring(0, colon);
                if (j++ > 0) sb.append(", ");
                if (name.startsWith("event:")) {
                    sb.append("{\"name\": \"").append(name.substring(6)).append("\", \"type\": \"event\", \"weight\": ").append(weight).append('}');
                } else {
                    // "file@pitch": the same file replayed at another pitch (and speed), at no cost in bytes.
                    int at = name.indexOf('@');
                    String pitch = at < 0 ? null : name.substring(at + 1);
                    if (at >= 0) name = name.substring(0, at);
                    sb.append("{\"name\": \"").append(NAMESPACE).append(":music/").append(name)
                            .append("\", \"stream\": true, \"volume\": ").append(volume(entry.getKey()));
                    if (pitch != null) sb.append(", \"pitch\": ").append(pitch);
                    sb.append(", \"weight\": ").append(weight).append('}');
                }
            }
            sb.append("]}").append(++i < events.size() ? ",\n" : "\n");
        }
        return sb.append("}\n").toString();
    }

    public static String modsToml() {
        return """
                modLoader="lowcodefml"
                loaderVersion="[1,)"
                license="All Rights Reserved"

                [[mods]]
                modId="%s"
                version="%s"
                displayName="All Clear Music"
                authors="tmac2k"
                description='''The All Clear score: twenty pieces composed as code and rendered offline (mod/tools/music). Resources only.'''
                """.formatted(NAMESPACE, MOD_VERSION);
    }
}

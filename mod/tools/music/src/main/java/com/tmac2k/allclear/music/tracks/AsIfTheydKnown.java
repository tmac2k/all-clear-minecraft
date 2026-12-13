package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Score;
import java.util.List;

/**
 * 4 / 4b. The settlement. F lydian, a 92 bpm music-box waltz, AABA, mechanically even, the motif
 * harmonised in thirds, too sweet. The "after" render is the same score gone wrong: tape wow, G# in the
 * bass, the B section dropping out for two bars, and the motif's last note a G#.
 */
public final class AsIfTheydKnown extends Piece {
    private final boolean after;

    public AsIfTheydKnown(boolean after) {
        this.after = after;
    }

    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return after ? "as_if_theyd_known_after" : "as_if_theyd_known"; }
    @Override public double seconds() { return 140; }
    @Override protected double bpm() { return 92; }
    @Override protected long seed() { return 0x5E771EL; }
    @Override protected double wet() { return 0.22; }
    @Override public double wobble() { return after ? 0.006 : 0; }

    // Eight bars of 3/4 each. Melody and a third below.
    private static final String A_TOP = "A5:1 E6:1 D6:1 A6:2 G6:1 F6:1 E6:1 D6:1 C6:3 A5:1 B5:1 C6:1 D6:2 E6:1 C6:1 B5:1 G5:1 A5:3";
    private static final String A_LOW = "F5:1 C6:1 B5:1 F6:2 E6:1 D6:1 C6:1 B5:1 A5:3 F5:1 G5:1 A5:1 B5:2 C6:1 A5:1 G5:1 E5:1 F5:3";
    private static final String B_TOP = "B5:1 D6:1 B5:1 G5:3 A5:1 C6:1 A5:1 E5:3 B5:1 D6:1 G6:1 E6:2 D6:1 C6:3 B5:3";
    private static final String B_LOW = "G5:1 B5:1 G5:1 E5:3 F5:1 A5:1 F5:1 C5:3 G5:1 B5:1 E6:1 C6:2 B5:1 A5:3 G5:3";
    private static final String[] A_CHORDS = {"F", "F", "G", "C", "F", "G", "C", "F"};
    private static final String[] B_CHORDS = {"G", "G", "A", "A", "G", "E", "C", "G"};

    @Override
    protected void compose() {
        score.exact();
        int bar = 2;
        bassBars(0, new String[] {"F", "F"}, false);
        String[] form = {"A", "A", "B", "A", "A", "A", "B", "A"};
        for (int i = 0; i < form.length; i++) {
            boolean b = form[i].equals("B");
            boolean finalA = i == form.length - 1;
            int start = bar * 3;
            String top = b ? B_TOP : finalA ? A_TOP.replace("C6:1 B5:1 G5:1 A5:3", "A5:1 E6:1 D6:1 " + (after ? "G#6:3" : "A6:3")) : A_TOP;
            String low = b ? B_LOW : finalA ? A_LOW.replace("A5:1 G5:1 E5:1 F5:3", "F5:1 C6:1 B5:1 " + (after ? "E6:3" : "F6:3")) : A_LOW;
            double oct = i >= 4 && !b ? -12 : 0;   // second time round, an octave lower and softer
            box(Score.seq(start, top), 0.8, oct, b, start);
            box(Score.seq(start, low), 0.5, oct, b, start);
            bassBars(bar, b ? B_CHORDS : A_CHORDS, b);
            bar += 8;
        }
        // The last chord rings.
        box(Score.seq(bar * 3, after ? "F4+G#4+C5:3" : "F4+A4+C5:3"), 0.55, 0, false, bar * 3);
    }

    private void box(List<Score.Note> notes, double vel, double oct, boolean bSection, int sectionStart) {
        for (Score.Note n : notes) {
            if (after && bSection && n.beat() >= sectionStart + 12 && n.beat() < sectionStart + 18) continue;
            for (int m : n.midi()) mix.add(Instruments.musicBox(hz(m + oct), vel), score.at(n.beat()), 1, 0.15, 0.3);
        }
    }

    /** Oom-pah-pah: root low on 1, third and fifth on 2 and 3. After the reveal, G# creeps into the bass. */
    private void bassBars(int firstBar, String[] chords, boolean bSection) {
        for (int i = 0; i < chords.length; i++) {
            int beat = (firstBar + i) * 3;
            if (after && bSection && i >= 4 && i < 6) continue;
            int root = switch (chords[i]) {
                case "F" -> m("F3");
                case "G" -> m("G3");
                case "C" -> m("C4");
                case "A" -> m("A3");
                case "E" -> m("E3");
                default -> m("F3");
            };
            boolean minor = chords[i].equals("A") || chords[i].equals("E");
            if (after && (i == 3 || i == 7)) root = m("G#3");
            mix.add(Instruments.musicBox(hz(root - 12), 0.55), score.at(beat), 1, -0.2, 0.25);
            int third = root + (minor ? 3 : 4), fifth = root + 7;
            for (int k = 1; k <= 2; k++) {
                mix.add(Instruments.musicBox(hz(third), 0.3), score.at(beat + k), 1, -0.1, 0.25);
                mix.add(Instruments.musicBox(hz(fifth), 0.3), score.at(beat + k), 1, -0.1, 0.25);
            }
        }
    }
}

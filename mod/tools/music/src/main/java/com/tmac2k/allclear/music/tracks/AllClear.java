package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Score;

/**
 * 14. The endings. All Clear: A major, 60 bpm, the motif harmonised and then doubled, one rising phrase,
 * the final chord. Too Late: the same score a semitone down and in the minor, the motif's last note flat
 * (END_DARK), and the last chord withheld.
 */
public final class AllClear extends Piece {
    private final boolean dark;

    public AllClear(boolean dark) {
        this.dark = dark;
        this.transpose = dark ? -1 : 0;
    }

    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return dark ? "too_late" : "all_clear"; }
    @Override public double seconds() { return 76; }
    @Override protected double bpm() { return 60; }
    @Override protected long seed() { return 0xA11C1EA4L; }
    @Override public double fadeOutSeconds() { return 10; }

    /** Major third in All Clear, minor in Too Late. */
    private int third(int majorThird) {
        return dark ? majorThird - 1 : majorThird;
    }

    @Override
    protected void compose() {
        int[] motif = Score.MOTIF;
        int last = dark ? 11 : 12;
        // The motif, harmonised: A, E over C#m, D over D, A' over A.
        String[][] harmony = {{"A2", "E3"}, {"C#3", "G#3"}, {"D3", "F#3"}, {"A2", "E3"}};
        for (int i = 0; i < 4; i++) {
            double b = 4 + i * 4;
            int note = 69 + (i == 3 ? last : motif[i]);
            piano(note, b, 3.8, 0.5, 0.15);
            bell(note, b, 0.45, -0.2, 4, 0.45);
            for (String h : harmony[i]) piano(adjust(m(h)), b, 3.8, 0.3, -0.2);
        }
        pad(new int[] {57, third(61), 64}, 4, 14, 0.4, 700, false);
        // Doubled: again, an octave above as well.
        for (int i = 0; i < 4; i++) {
            double b = 22 + i * 3;
            int note = 69 + (i == 3 ? last : motif[i]);
            piano(note, b, 2.8, 0.5, 0.1);
            piano(note + 12, b, 2.8, 0.35, 0.3);
            bell(note + 12, b, 0.35, 0.35, 4, 0.5);
        }
        pad(new int[] {50, 57, third(66)}, 22, 8, 0.4, 750, false);
        // The E chord stays major in both: the dominant of A minor wants its G sharp.
        pad(new int[] {52, 59, 68}, 30, 6, 0.4, 750, false);
        // One rising phrase.
        var rise = Score.seq(36, "C#5:1 D5:1 E5:1 F#5:1 G#5:2 A5:2 B5:1 C#6:1 E6:4");
        for (Score.Note n : rise) piano(adjust(n.midi()[0]), n.beat(), n.beats(), 0.45, 0.15);
        pad(new int[] {50, 57, third(66)}, 36, 4, 0.38, 800, false);
        pad(new int[] {52, 59, 68}, 40, 6, 0.4, 800, false);
        if (!dark) {
            // The final chord, with bells.
            piano(Score.seq(48, "A1+E2+A2:10 C#4+E4+A4:10"), 0.42, 0);
            pad("A2+E3+C#4+E4", 48, 14, 0.45, 750, false);
            bell(81, 48, 0.45, -0.3, 6, 0.55);
            bell(88, 49.5, 0.38, 0.3, 6, 0.55);
        } else {
            // Withheld: the dominant hangs, and the bass alone where the chord should be.
            piano(Score.seq(48, "E2+B2:8"), 0.3, 0);
        }
    }

    /** In Too Late the tune turns minor: C sharp to C, and F sharp to F (A harmonic minor keeps its G sharp). */
    private int adjust(int midi) {
        int pc = ((midi % 12) + 12) % 12;
        return dark && (pc == 1 || pc == 6) ? midi - 1 : midi;   // then the whole score goes down a semitone
    }
}

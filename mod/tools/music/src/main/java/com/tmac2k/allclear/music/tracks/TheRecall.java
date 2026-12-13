package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Score;

/** 1. Title screen. A dorian, 60 bpm (a beat is a second). Hiss in; the motif on a bell; the pad answers; motif again with piano; out on the fifth. */
public final class TheRecall extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "the_recall"; }
    @Override public double seconds() { return 160; }
    @Override protected double bpm() { return 60; }
    @Override protected long seed() { return 0xA11C1EA1L; }
    @Override public double fadeOutSeconds() { return 14; }

    @Override
    protected void compose() {
        // Radio hiss: in under the signal, gone by the time the pad answers, back faintly at the end.
        mix.add(Instruments.hiss(0.035, 34, 10, score.nextSeed()), 0, 1, 0.1);
        mix.add(Instruments.hiss(0.02, 30, 12, score.nextSeed()), 128, 1, 0.1);
        // The signal, slowly, alone.
        int[] t = {10, 14, 17, 22};
        for (int i = 0; i < 4; i++) bell(69 + Score.MOTIF[i], t[i], i == 3 ? 0.7 : 0.8, -0.15 + 0.1 * i, 4.5, 0.5);
        // The pad answers.
        pad("A2+E3+B3", 26, 11, 0.55, 700, false);
        pad("D3+F#3+A3", 36, 9, 0.5, 750, false);
        pad("G2+D3+B3", 44, 9, 0.5, 700, false);
        pad("A2+E3+C4", 52, 14, 0.5, 650, false);
        piano(Score.seq(40, "E5:2 F#5:1 E5:1 D5:3 r:1 C5:2 B4:2 A4:5"), 0.42, 0.2);
        // The motif again, on the piano, harmonised underneath.
        int[] p = {72, 74, 76, 79};
        for (int i = 0; i < 4; i++) piano(69 + Score.MOTIF[i], p[i], i == 3 ? 5 : 2, 0.5, 0.15);
        piano(Score.seq(72, "A2+E3:8"), 0.35, -0.2);
        bell(81, 79.05, 0.35, 0.3, 4, 0.5);
        pad("A2+E3+C4", 72, 15, 0.45, 650, false);
        pad("D3+F#3+A3", 88, 11, 0.45, 700, false);
        pad("E3+B3+G4", 100, 11, 0.42, 700, false);
        pad("A2+E3+C4", 112, 12, 0.42, 600, false);
        piano(Score.seq(88, "D2+A2:8 E2+B2:8 A1+E2:12"), 0.33, -0.25);
        piano(Score.seq(89, "F#5:2 E5:2 D5:4 B4:2 C5:1 D5:1 E5:6 r:2 D5:1 C5:1 B4:2 A4:6"), 0.4, 0.2);
        // Out on the fifth.
        bell(76, 128, 0.5, 0, 6, 0.6);
        pad("E3+B3", 127, 14, 0.4, 550, false);
    }
}

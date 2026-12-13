package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Score;

/** 13. Mars and the port. D mixolydian, 76 bpm, dusty tape wobble. Piano A; pad and bell B; the WARM motif as the last phrase. */
public final class Marian extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "marian"; }
    @Override public double seconds() { return 145; }
    @Override protected double bpm() { return 76; }
    @Override protected long seed() { return 0x3A41A7L; }
    @Override public double wobble() { return 0.003; }
    @Override public double fadeOutSeconds() { return 10; }

    private static final String LEFT = "D2+A2:4 C3+G3:4 G2+D3:4 D2+A2:4";
    private static final String TUNE = "F#4:1 A4:1 D5:2 C5:1.5 B4:0.5 A4:2 G4:1 A4:1 B4:1 D5:1 A4:4 "
            + "r:4 E5:1 D5:1 C5:2 B4:1 G4:1 A4:2 F#4:4";

    @Override
    protected void compose() {
        for (int bar = 0; bar < 16; bar += 4) piano(Score.seq(bar * 4, LEFT), 0.3, -0.25);
        piano(Score.seq(0, TUNE), 0.45, 0.15);
        piano(Score.seq(36, "A4:1 B4:1 C5:1 D5:1 E5:3 D5:1 C5:2 A4:2 B4:4"), 0.42, 0.15);
        // B: pad and bells.
        // Open voicings: root, fifth, then the third an octave up, so the low end stays clear.
        String[] chords = {"D3+A3+F#4", "C3+G3+E4", "G2+D3+B3", "A2+E3+C4"};
        for (int i = 0; i < 4; i++) pad(chords[i], 64 + i * 8, 7.5, 0.48, 800, false);
        double[] bellAt = {66, 70, 74, 82, 86, 90};
        int[] bellNote = {78, 76, 74, 79, 76, 81};
        for (int i = 0; i < bellAt.length; i++) bell(bellNote[i], bellAt[i], 0.42, i % 2 == 0 ? -0.3 : 0.3, 3, 0.45);
        // A' and the warm motif.
        for (int bar = 24; bar < 36; bar += 4) piano(Score.seq(bar * 4, LEFT), 0.28, -0.25);
        piano(Score.seq(96, TUNE), 0.42, 0.15);
        int[] warm = Score.MOTIF_WARM;
        for (int i = 0; i < warm.length; i++) {
            double b = 136 + i * 3;
            piano(69 + warm[i], b, 3, 0.45, 0.1);
            bell(69 + warm[i] + 12, b, 0.3, 0.3, 3.5, 0.5);
        }
        pad("D3+F#3+A3+E4", 136, 22, 0.4, 750, false);
        piano(Score.seq(148, "D2+A2+F#3:12"), 0.3, -0.2);
    }
}

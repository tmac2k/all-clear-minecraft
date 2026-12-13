package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Score;

/**
 * 16. The last night. A dorian, 72 bpm, 24 bars looping (80 s), the same grid as Pack, which the director runs
 * under it at half level during the waves. A warm pad, slow piano in tenths, a bell every eight bars, and the
 * motif's first three notes, again and again: the fourth never comes. It arrives with First Light and is only
 * completed on Mars. No pulse of its own.
 */
public final class Window extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "window"; }
    @Override public double seconds() { return Pack.LOOP + 12; }
    @Override protected double bpm() { return 72; }
    @Override protected long seed() { return 0x3170L; }
    @Override protected double wet() { return 0.35; }
    @Override public double loopSeconds() { return Pack.LOOP; }
    @Override public double fadeOutSeconds() { return 0; }

    /** Four-bar chords, A dorian (A B C D E F# G): Am, D, G, Em, Am, D. */
    private static final String[] PADS = {"A2+E3+C4", "D3+A3+F#4", "G2+D3+B3", "E3+B3+G4", "A2+E3+C4", "D3+A3+F#4"};
    /** Left hand: root and the tenth above. */
    private static final String[] TENTHS = {"A2+C4", "D3+F#4", "G2+B3", "E3+G4", "A2+C4", "D3+F#4"};

    @Override
    protected void compose() {
        for (int i = 0; i < 6; i++) {
            double b = i * 16;
            pad(PADS[i], b, 15.5, 0.45, 720, false);
            piano(Score.seq(b, TENTHS[i] + ":8"), 0.26, -0.25);
            piano(Score.seq(b + 8, TENTHS[i] + ":8"), 0.22, -0.25);
        }
        // The first three notes of the motif, three times a loop, a little higher each time. Then rest where the
        // fourth note belongs.
        int[] base = {57, 69, 69};
        double[] at = {8, 40, 72};
        for (int k = 0; k < 3; k++) {
            for (int i = 0; i < 3; i++) piano(base[k] + Score.MOTIF[i], at[k] + i * 3, 2.8, 0.42, 0.15);
        }
        // A bell every eight bars, on the fifth.
        for (int bar = 4; bar < Pack.BARS; bar += 8) bell(76, bar * 4, 0.34, bar % 16 == 4 ? -0.3 : 0.3, 4.5, 0.5);
    }
}

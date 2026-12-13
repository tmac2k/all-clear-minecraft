package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Score;

/**
 * 2. Early overworld days. D dorian, 66 bpm. A (piano alone), B (the pad enters), A' (a bell doubles the
 * tune, and the phrase is left unfinished). The motif's first three notes only: the fourth never arrives.
 */
public final class Cradle extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "cradle"; }
    @Override public double seconds() { return 190; }
    @Override protected double bpm() { return 66; }
    @Override protected long seed() { return 0xC4AD1EL; }
    @Override public double fadeOutSeconds() { return 10; }

    private static final String PHRASE_1 = "A4:1.5 G4:0.5 F4:1 E4:1 D4:3 r:1 F4:1 G4:1 A4:1 C5:1 B4:4";
    private static final String PHRASE_2 = "A4:2 E5:2 D5:4 r:4 C5:1 B4:1 A4:2 G4:4";
    private static final String LEFT = "D2+A2:4 D2+A2:4 G2+D3:4 A2+E3:4";

    @Override
    protected void compose() {
        // A: piano alone. Phrases of four bars, then as much rest.
        for (int bar = 0; bar < 16; bar += 4) piano(Score.seq(bar * 4, LEFT), 0.26, -0.25);
        piano(Score.seq(4, PHRASE_1), 0.45, 0.15);
        piano(Score.seq(36, PHRASE_2), 0.42, 0.15);
        // B: the pad comes in under a higher, sparser line.
        String[] chords = {"D3+F3+A3+E4", "G2+B3+D4", "C3+E3+G3", "A2+C4+E4"};
        for (int i = 0; i < 8; i++) pad(chords[i % 4], 64 + i * 8, 7.5, 0.5, 750, false);
        for (int bar = 16; bar < 32; bar += 8) piano(Score.seq(bar * 4, "D2+A2:8 G2+D3:8 C3+G3:8 A2+E3:8"), 0.26, -0.25);
        piano(Score.seq(72, "E5:2 D5:1 C5:1 B4:4 r:8 A4:1 B4:1 C5:1 D5:1 E5:4"), 0.38, 0.25);
        piano(Score.seq(104, "G5:2 F5:1 E5:1 D5:6 r:2 C5:2 A4:4"), 0.36, 0.25);
        // A': the tune again with a bell an octave above, stopping before it resolves.
        for (int bar = 32; bar < 50; bar += 4) piano(Score.seq(bar * 4, LEFT), 0.25, -0.25);
        var tune = Score.seq(132, PHRASE_1);
        piano(tune, 0.42, 0.15);
        for (Score.Note n : tune) bell(n.midi()[0] + 12, n.beat(), 0.28, 0.35, 2.5, 0.45);
        var last = Score.seq(164, "A4:2 E5:2 D5:4 r:4 C5:1 B4:1 A4:2");
        piano(last, 0.4, 0.15);
        for (Score.Note n : last) bell(n.midi()[0] + 12, n.beat(), 0.25, 0.35, 2.5, 0.45);
        pad("D3+A3+E4", 176, 14, 0.38, 600, false);
    }
}

package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;

/**
 * 17. First light on the last night: the window opens. A major, 60 bpm, 22 s, once. A noise riser into a held
 * A-major pad, and the motif's first three notes rising on bells. The fourth is held back again, for the
 * helmet coming off on Mars, where All Clear completes it.
 */
public final class FirstLight extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "first_light"; }
    @Override public double seconds() { return 22; }
    @Override protected double bpm() { return 60; }
    @Override protected long seed() { return 0xF1257L; }
    @Override protected double wet() { return 0.38; }
    @Override public double fadeOutSeconds() { return 6; }

    @Override
    protected void compose() {
        mix.add(Instruments.wind(300, 4200, 3, 0.12, 7, 6, score.nextSeed()), 0, 1, 0.3);
        pad("A2+E3+C#4+E4", 5.5, 11, 0.5, 900, false);
        pad("A3+E4", 6, 10, 0.25, 1400, false);
        // A, E, D: rising through the octaves.
        int[] notes = {69, 76, 86};
        for (int i = 0; i < 3; i++) bell(notes[i], 6.5 + i * 2.5, 0.55, -0.3 + 0.3 * i, 5, 0.55);
        glass(81, 14, 4, 0.18, 0, 0.5);
    }
}

package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Score;

/**
 * 20. First contact: Marian Control answers. A mixolydian, 60 bpm, 16 s, once. A static riser that tunes in,
 * then the WARM motif on felt piano, not bell: the first time the motif is played by a human instrument.
 */
public final class FirstContact extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "first_contact"; }
    @Override public double seconds() { return 17; }
    @Override protected double bpm() { return 60; }
    @Override protected long seed() { return 0xC0274C7L; }
    @Override public double fadeOutSeconds() { return 5; }

    @Override
    protected void compose() {
        mix.add(Instruments.hiss(0.07, 6, 3, score.nextSeed()), 0, 1, 0.1);
        mix.add(Instruments.wind(3200, 900, 6, 0.08, 5, 1, score.nextSeed()), 0, 1, 0.2);
        int[] warm = Score.MOTIF_WARM;
        for (int i = 0; i < warm.length; i++) piano(69 + warm[i], 4.5 + i * 1.5, i == warm.length - 1 ? 5 : 1.6, 0.48, 0.1);
        piano(Score.seq(4.5, "A2+E3:10"), 0.3, -0.2);
        pad("A2+E3+C#4", 4.5, 10, 0.4, 800, false);
    }
}

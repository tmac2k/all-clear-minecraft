package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;

/** 5. Holds and the bunker. E phrygian, no pulse. A noise bed; a low E; F-E sighs; one far metallic hit; a long fade. No motif: the Restless have no signal. */
public final class Hold extends Piece {
    @Override public String id() { return "hold"; }
    @Override public double seconds() { return 140; }
    @Override protected double bpm() { return 60; }
    @Override protected long seed() { return 0x401DL; }
    @Override protected double wet() { return 0.38; }
    @Override public double fadeOutSeconds() { return 20; }

    @Override
    protected void compose() {
        mix.add(Instruments.wind(140, 320, 1.2, 0.18, 138, 14, score.nextSeed()), 0, 1, 0.25);
        mix.add(Instruments.drone(hz(28), 0.75, 132, 16, score.nextSeed()), 2, 1, 0, 0.15);
        sigh(65, 64, 18, 0.5);
        sigh(77, 76, 46, 0.32);
        mix.add(Instruments.metal(hz(52) * 1.5, 0.8, score.nextSeed()), 70, 1, 0.45, 0.7);
        sigh(65, 64, 92, 0.42);
        pad("E2+B2", 96, 26, 0.32, 380, true);
    }

    /** A half-step falling sigh on glass: F to E. */
    private void sigh(int from, int to, double beat, double vel) {
        glass(from, beat, 4, vel, -0.2, 0.5);
        glass(to, beat + 4.5, 7, vel * 0.9, 0.2, 0.5);
    }
}

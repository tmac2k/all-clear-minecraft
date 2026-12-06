package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;

/**
 * 15. A pack is on you. A phrygian, 72 bpm, 24 bars looping (80 s), mono. Hunt Night's world, closer: a
 * heartbeat pulse, a detuned swell every four bars, filtered breath, one glass stab on the bar, and the motif
 * inverted in the bass once a loop. No melody. Same grid and length as Window, which it runs under on the last
 * night.
 */
public final class Pack extends Piece {
    @Override public String id() { return "pack"; }
    @Override public double seconds() { return LOOP + 8; }
    @Override protected double bpm() { return 72; }
    @Override protected long seed() { return 0x9AC4L; }
    @Override protected double wet() { return 0.22; }
    @Override public double targetDb() { return -20; }
    @Override public double loopSeconds() { return LOOP; }
    @Override public double fadeOutSeconds() { return 0; }
    @Override public boolean mono() { return true; }

    static final int BARS = 24;
    static final double LOOP = BARS * 4 * 60.0 / 72;

    @Override
    protected void compose() {
        for (int bar = 0; bar < BARS; bar++) {
            double b = bar * 4;
            // Lub-dub on every beat: the heart is already racing.
            for (int s = 0; s < 4; s++) {
                mix.add(Instruments.pulse(score.vel(s % 2 == 0 ? 0.95 : 0.7)), score.at(b + s), 1, 0, 0.04);
                mix.add(Instruments.pulse(score.vel(0.5)), score.at(b + s + 0.33), 1, 0, 0.04);
            }
            // One glass stab on the bar: A, then the semitone above, rubbing.
            glass(bar % 2 == 0 ? 81 : 82, b, 0.6, 0.22, bar % 2 == 0 ? -0.2 : 0.2, 0.35);
        }
        // A detuned swell every four bars, root moving A, Bb, A, G.
        String[] swell = {"A2+E3", "Bb2+F3", "A2+E3", "G2+D3", "A2+Bb2+E3", "A2+E3"};
        for (int i = 0; i < 6; i++) pad(swell[i], i * 16, 15, 0.42, 480, true);
        // Breath: band-passed noise rising every eight bars.
        for (int bar = 4; bar < BARS; bar += 8)
            mix.add(Instruments.wind(250, 1800, 3.5, 0.09, score.sec(10), score.sec(7), score.nextSeed()), score.sec(bar * 4), 1, 0.25);
        // The motif upside down, low (A, D, E, A), bars 16-19.
        int[] inverted = {45, 38, 40, 33};
        for (int i = 0; i < 4; i++) bass(inverted[i], 64 + i * 4, 3.6, 0.8);
    }
}

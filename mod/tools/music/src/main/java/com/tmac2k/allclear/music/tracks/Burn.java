package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;

/**
 * 18. The launch. A mixolydian (Marian's colour, the way home), 60 bpm, 50 s, once. The countdown: a low drone,
 * a sine tick on the beat, the motif's first three notes on glass. Ignition: a noise riser, the pulse speeding
 * up, a glass chord opening out; the engines drown the fourth note. Then everything thins to one high glass tone
 * as the sky goes black, and silence into orbit.
 */
public final class Burn extends Piece {
    @Override public String id() { return "burn"; }
    @Override public double seconds() { return 50; }
    @Override protected double bpm() { return 60; }
    @Override protected long seed() { return 0xB024L; }
    @Override protected double wet() { return 0.32; }
    @Override public double targetDb() { return -20; }
    @Override public double fadeOutSeconds() { return 8; }

    @Override
    protected void compose() {
        // Countdown, 0-12 s.
        mix.add(Instruments.drone(hz(33), 0.6, 26, 6, score.nextSeed()), 0, 1, 0, 0.15);
        for (int s = 1; s < 12; s++) mix.add(Instruments.sineArp(hz(93), score.vel(s % 2 == 0 ? 0.22 : 0.16), 0.05), s, 1, 0.1, 0.1);
        int[] motif = {81, 88, 86};
        for (int i = 0; i < 3; i++) glass(motif[i], 2 + i * 3, 2.5, 0.3, -0.25 + 0.25 * i, 0.45);
        // Ignition, 12-26 s: the riser, the pulse quickening.
        mix.add(Instruments.wind(120, 5200, 2.5, 0.2, 16, 12, score.nextSeed()), 11, 1, 0.2);
        mix.add(Instruments.hiss(0.04, 8, 3, score.nextSeed()), 12, 1, 0.1);
        double t = 12;
        double gap = 1.0;
        while (t < 25) {
            mix.add(Instruments.pulse(score.vel(0.85)), t, 1, 0, 0.05);
            t += gap;
            gap = Math.max(0.25, gap * 0.88);
        }
        // The fourth note, buried under the engines.
        bell(81 + 12, 22, 0.2, 0, 4, 0.5);
        // The chord opens: A, E, G, C#, then the ninth.
        double[] chordAt = {18, 19, 20, 21, 23};
        int[] chord = {57, 64, 67, 73, 83};
        for (int i = 0; i < chord.length; i++) glass(chord[i], chordAt[i], 26 - chordAt[i], 0.22, -0.4 + 0.2 * i, 0.5);
        pad("A2+E3+C#4+G4", 22, 14, 0.5, 1100, false);
        bass(33, 24, 10, 0.6);
        // Thinning out: one high tone as the sky goes black.
        glass(88, 34, 10, 0.2, 0, 0.6);
    }
}

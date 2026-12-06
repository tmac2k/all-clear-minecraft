package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;

/** 6. Hunt night. A phrygian, 72 bpm. A heartbeat alone (every two beats, every beat from bar 24); bowed-glass swells every four bars; the motif inverted in the bass at 1:20; cut dead. */
public final class HuntNight extends Piece {
    @Override public String id() { return "hunt_night"; }
    @Override public double seconds() { return 150; }
    @Override protected double bpm() { return 72; }
    @Override protected long seed() { return 0x4C47L; }
    @Override public double fadeOutSeconds() { return 0.04; }

    private static final int BARS = 45;

    @Override
    protected void compose() {
        for (int bar = 0; bar < BARS; bar++) {
            double b = bar * 4;
            double grow = Math.min(1, 0.55 + bar / 40.0);
            // Lub-dub every two beats; from bar 24 the heart races, every beat.
            double step = bar >= 24 ? 1 : 2;
            for (double s = 0; s < 4; s += step) {
                mix.add(Instruments.pulse(score.vel(0.9 * grow)), score.at(b + s), 1, 0, 0.05);
                mix.add(Instruments.pulse(score.vel(0.6 * grow)), score.at(b + s + (step == 1 ? 0.33 : 0.4)), 1, 0, 0.05);
            }
        }
        // Bowed glass: a semitone rub, A against B flat, swelling every four bars.
        for (int bar = 2; bar < BARS - 2; bar += 4) {
            double b = bar * 4;
            boolean high = (bar / 4) % 2 == 1;
            glass(high ? 81 : 69, b, 5, 0.42, -0.35, 0.55);
            glass(high ? 82 : 70, b + 0.5, 4.5, 0.32, 0.35, 0.55);
            if (bar % 8 == 6) mix.add(Instruments.wind(300, 2200, 4, 0.1, score.sec(8), score.sec(6), score.nextSeed()), score.sec(b - 4), 1, 0.3);
        }
        // 1:20: the motif upside down, low (A, D, E, A).
        double b = 96;
        int[] inverted = {45, 38, 40, 33};
        for (int i = 0; i < 4; i++) {
            bass(inverted[i], b + i * 4, 3.6, 0.85);
            pad(new int[] {inverted[i] + 12}, b + i * 4, 3.5, 0.3, 500, true);
        }
        pad("A2+Bb2+E3", 128, 40, 0.4, 450, true);
    }
}

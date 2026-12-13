package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Score;

/**
 * 19. Chapters 5-6 by day: the Accord, your own voice, someone listening. A mixolydian, 80 bpm, 2:30. Dig In's
 * sine arpeggio and felt piano, heard through a radio bed that comes and goes; the piano answers itself as if
 * over a delay. The WARM motif half-heard through the static near the end seeds Marian.
 */
public final class Carrier extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "carrier"; }
    @Override public double seconds() { return 150; }
    @Override protected double bpm() { return 80; }
    @Override protected long seed() { return 0xCA221E2L; }
    @Override public double fadeOutSeconds() { return 10; }

    private static final int BARS = 50;
    /** A mixolydian (A B C# D E F# G): A, G, D, A. */
    private static final String[] ROOTS = {"A1", "A1", "G1", "G1", "D2", "D2", "A1", "A1"};
    private static final int[][] ARP = {
            {57, 64, 69, 73, 76, 73, 69, 64}, {57, 64, 69, 73, 76, 73, 69, 64},
            {55, 62, 67, 71, 74, 71, 67, 62}, {55, 62, 67, 71, 74, 71, 67, 62},
            {50, 57, 62, 66, 69, 66, 62, 57}, {50, 57, 62, 66, 69, 66, 62, 57},
            {57, 64, 69, 73, 76, 73, 69, 64}, {57, 64, 67, 73, 76, 73, 67, 64}};

    @Override
    protected void compose() {
        // The radio: comes and goes.
        // Noise is expensive to encode: the radio is short bursts, not a bed.
        for (double s : new double[] {0, 96}) mix.add(Instruments.hiss(0.02, 12, 5, score.nextSeed()), s, 1, 0.1);
        Mix.Bus arp = new Mix.Bus(mix.length);
        for (int bar = 0; bar < BARS; bar++) {
            boolean rest = bar % 8 >= 6 || bar >= 46;
            double under = bar >= 12 && bar < 36 ? 0.6 : 1;
            int[] a = ARP[bar % 8];
            if (!rest) {
                for (int i = 0; i < 8; i++) {
                    double vel = (i == 0 ? 0.5 : 0.38) * under * (bar < 4 ? 0.5 + bar / 8.0 : 1);
                    arp.add(Instruments.sineArp(hz(a[i] + 12), score.vel(vel), 0.2), score.at(bar * 4 + i * 0.5), 1, i % 2 == 0 ? -0.25 : 0.25);
                }
            }
            if (bar >= 4 && bar < 46) bass(m(ROOTS[bar % 8]), bar * 4, 3.6, 0.55);
        }
        arp.delay(score.sec(0.75), 0.35, 0.45);
        mix.add(arp, 1, 0.3);
        // The tune, and its answer two beats behind, quieter and across the stereo field.
        String call = "E5:1.5 C#5:0.5 D5:1 E5:1 F#5:2 E5:2 D5:1 C#5:1 B4:2 A4:4";
        String call2 = "G5:1.5 F#5:0.5 E5:1 D5:1 C#5:2 D5:2 E5:1 G5:1 F#5:2 E5:4";
        piano(Score.seq(12 * 4, call), 0.46, 0.2);
        piano(Score.seq(12 * 4 + 2, call), 0.24, -0.4);
        piano(Score.seq(20 * 4, call2), 0.44, 0.2);
        piano(Score.seq(20 * 4 + 2, call2), 0.22, -0.4);
        for (int bar = 12; bar < 30; bar += 2) piano(Score.seq(bar * 4, (bar / 2) % 2 == 0 ? "A2+E3:8" : "G2+D3:8"), 0.22, -0.2);
        pad("A2+E3+C#4", 28 * 4, 24, 0.35, 700, false);
        // The WARM motif, half-heard through the static: A, E, D, A', E'.
        mix.add(Instruments.hiss(0.03, 10, 4, score.nextSeed()), score.sec(36 * 4) - 2, 1, 0.1);
        int[] warm = Score.MOTIF_WARM;
        for (int i = 0; i < warm.length; i++) {
            double b = 36 * 4 + i * 3;
            piano(69 + warm[i], b, 2.8, 0.34, 0.1);
            bell(69 + warm[i] + 12, b, 0.18, 0.3, 3, 0.55);
        }
        pad("D3+A3+F#4", 40 * 4, 16, 0.35, 750, false);
        pad("A2+E3+C#4+E4", 44 * 4, 22, 0.35, 700, false);
    }
}

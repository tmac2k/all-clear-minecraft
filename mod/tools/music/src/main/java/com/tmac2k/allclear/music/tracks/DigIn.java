package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Score;

/**
 * 7. Chapters 3-6, the base and the mines. A minor pentatonic over C, 84 bpm. The arpeggio is the motif
 * spread across octaves; it builds one voice at a time, the piano takes a tune, then it thins out.
 */
public final class DigIn extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "dig_in"; }
    @Override public double seconds() { return 180; }
    @Override protected double bpm() { return 84; }
    @Override protected long seed() { return 0xD161L; }
    @Override public double fadeOutSeconds() { return 8; }

    private static final int BARS = 60;
    /** The motif (A E D A') across three octaves, then back down. */
    private static final int[] ARP_1 = {57, 64, 74, 81, 64, 74, 81, 76};
    private static final int[] ARP_2 = {60, 67, 72, 67, 62, 69, 72, 69};
    private static final String[] ROOTS = {"C2", "C2", "A1", "A1", "D2", "D2", "G1", "G1"};

    @Override
    protected void compose() {
        Mix.Bus arp = new Mix.Bus(mix.length);
        for (int bar = 0; bar < BARS; bar++) {
            // The arpeggios breathe: two bars' rest in every eight, and they step back under the piano's tunes.
            boolean rest = bar % 8 >= 6;
            double under = (bar >= 16 && bar < 24) || (bar >= 32 && bar < 40) ? 0.55 : 1;
            for (int i = 0; i < 8; i++) {
                double b = bar * 4 + i * 0.5;
                // Thins out at the end: notes drop away, the last four bars are bare.
                boolean thin = bar >= 48 && score.random() < (bar - 47) / 10.0;
                if (rest) continue;
                if (bar < 56 && !thin) arp.add(Instruments.sineArp(hz(ARP_1[i]), score.vel((i == 0 ? 0.55 : 0.42) * under), 0.18), score.at(b), 1, -0.3);
                if (bar >= 4 && bar < 46) arp.add(Instruments.sineArp(hz(ARP_2[i] - 12), score.vel(0.3 * under), 0.22), score.at(b + 0.25), 1, 0.35);
            }
            if (bar >= 8 && bar < 52) bass(m(ROOTS[bar % 8]), bar * 4, 3.6, 0.6);
        }
        arp.delay(score.sec(0.75), 0.35, 0.45);
        mix.add(arp, 1, 0.3);
        String tune = "E5:1.5 D5:0.5 C5:1 A4:1 G4:2 A4:2 C5:1 D5:1 E5:1 G5:1 E5:4 D5:1.5 C5:0.5 A4:2 G4:1 A4:1 C5:2 A4:4";
        piano(Score.seq(16 * 4, tune), 0.48, 0.1);
        piano(Score.seq(32 * 4, "A5:2 G5:1 E5:1 D5:4 C5:1 D5:1 E5:2 A4:4 G4:1.5 A4:0.5 C5:2 D5:2 E5:2 A4:8"), 0.45, 0.1);
        for (int bar = 16; bar < 44; bar += 2) piano(Score.seq(bar * 4, (bar / 2) % 2 == 0 ? "C3+G3:8" : "A2+E3:8"), 0.24, -0.2);
        pad("C3+G3+E4", 40 * 4, 30, 0.35, 650, false);
    }
}

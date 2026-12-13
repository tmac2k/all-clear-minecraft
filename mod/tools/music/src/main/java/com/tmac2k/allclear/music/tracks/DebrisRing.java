package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Reverb;

/** 11. The debris ring and orbit. A, open fifths with no third, 50 bpm. Pad swells, a sonar ping, two motif notes 40 s apart. */
public final class DebrisRing extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "debris_ring"; }
    @Override public double seconds() { return 210; }
    @Override protected double bpm() { return 50; }
    @Override protected long seed() { return 0xDEB415L; }
    @Override protected Reverb reverb() { return Reverb.space(); }
    @Override protected double wet() { return 0.45; }
    @Override public double fadeOutSeconds() { return 14; }

    @Override
    protected void compose() {
        String[] fifths = {"A2+E3+A3", "D3+A3", "E3+B3", "A2+E3"};
        double[] at = {0, 30, 62, 96, 124, 140};
        double[] len = {24, 26, 26, 22, 14, 20};
        for (int i = 0; i < at.length; i++) pad(fifths[i % 4], at[i], len[i], 0.5, 520, false);
        Mix.Bus ping = new Mix.Bus(mix.length);
        for (double b = 6; b < 160; b += 10) {
            ping.add(Instruments.sineArp(hz(93), 0.32, 0.5), score.sec(b), 1, score.random() * 1.2 - 0.6);
        }
        ping.delay(score.sec(1.5), 0.45, 0.6);
        mix.add(ping, 0.7, 0.7);
        // Two notes of the motif, far apart.
        bell(81, 50 / 1.2, 0.6, -0.3, 7, 0.7);
        bell(88, 90 / 1.2, 0.5, 0.3, 7, 0.7);
    }
}

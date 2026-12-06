package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;

/** 3. Overworld night. A aeolian, free time. A drone; three bells 20-30 s apart, the last a quarter-tone flat; a detuned swell; the drone out. */
public final class WhatTheDarkKeeps extends Piece {
    @Override public String id() { return "what_the_dark_keeps"; }
    @Override public double seconds() { return 150; }
    @Override protected double bpm() { return 60; }
    @Override protected long seed() { return 0xDA4CL; }
    @Override protected double wet() { return 0.4; }
    @Override public double fadeOutSeconds() { return 12; }

    @Override
    protected void compose() {
        mix.add(Instruments.drone(hz(33), 0.7, 148, 14, score.nextSeed()), 0, 1, 0, 0.2);
        bell(69, 22, 0.75, -0.2, 6, 0.6);
        bell(76, 47, 0.7, 0.25, 6, 0.6);
        pad("A2+E3+C4", 58, 38, 0.55, 600, true);
        bell(74 - 0.5, 78, 0.7, 0, 7, 0.65);
        mix.add(Instruments.wind(180, 420, 3, 0.05, 60, 20, score.nextSeed()), 70, 1, 0.3);
    }
}

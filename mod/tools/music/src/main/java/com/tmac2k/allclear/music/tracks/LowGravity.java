package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Reverb;

/** 12. The Moon. E dorian, free time. Pad chords of about 20 s; single bells (the motif's first note alone); 25 s of near-silence in the middle. */
public final class LowGravity extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "low_gravity"; }
    @Override public double seconds() { return 180; }
    @Override protected double bpm() { return 60; }
    @Override protected long seed() { return 0x10C4AL; }
    @Override protected Reverb reverb() { return Reverb.space(); }
    @Override protected double wet() { return 0.42; }
    @Override public double fadeOutSeconds() { return 12; }

    @Override
    protected void compose() {
        pad("E3+B3+F#4", 0, 17, 0.5, 600, false);
        pad("E3+A3+C#4", 20, 17, 0.45, 620, false);
        pad("E3+D4+F#4", 40, 17, 0.45, 600, false);
        pad("B2+F#3+D4", 60, 14, 0.42, 560, false);
        // Near-silence: one glass tone, very low.
        glass(m("B5"), 84, 12, 0.12, 0.4, 0.8);
        pad("E3+B3+G4", 106, 17, 0.45, 580, false);
        pad("A2+E3+C#4", 126, 17, 0.42, 600, false);
        pad("E3+B3+F#4", 146, 18, 0.45, 560, false);
        bell(81, 14, 0.5, -0.3, 6, 0.7);
        bell(69, 52, 0.45, 0.3, 6, 0.7);
        bell(81, 118, 0.42, 0.2, 6, 0.7);
        bell(69, 152, 0.4, -0.2, 7, 0.7);
    }
}

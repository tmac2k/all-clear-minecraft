package com.tmac2k.allclear.music.tracks;

/** 10. The Seventh. D aeolian, 66 bpm, 30 bars looping. A grave bell tolls the motif an octave down every two bars over a low vocal pad; the second half adds a low line. */
public final class Seventh extends Piece {
    @Override protected double lowShelfDb() { return WARM; }
    @Override public String id() { return "seventh"; }
    @Override public double seconds() { return LOOP + 16; }
    @Override protected double bpm() { return 66; }
    @Override protected long seed() { return 0x5E7E17L; }
    @Override protected double wet() { return 0.4; }
    @Override public double loopSeconds() { return LOOP; }
    @Override public boolean mono() { return true; }
    @Override public double fadeOutSeconds() { return 0; }

    private static final int BEATS = 120;
    private static final double LOOP = BEATS * 60.0 / 66;

    @Override
    protected void compose() {
        int[] toll = {57, 64, 62, 69};
        for (int i = 0; i < BEATS / 8; i++) {
            int note = toll[i % 4];
            bell(note, i * 8, 0.75, -0.1, 7, 0.55);
            bell(note - 12, i * 8 + 0.01, 0.35, 0.1, 8, 0.5);
        }
        String[] chords = {"D3+F3+A3", "Bb2+D3+F3", "G2+Bb2+D3", "A2+C3+E3"};
        for (int i = 0; i < 8; i++) {
            int[] c = chord(chords[i % 4]);
            for (int m : c) {
                mix.add(com.tmac2k.allclear.music.synth.Instruments.voicePad(hz(m), 0.5 / Math.sqrt(c.length), score.sec(15), score.nextSeed()),
                        score.sec(i * 16), 1, 0.4);
            }
        }
        String[] line = {"D2", "C2", "Bb1", "A1"};
        for (int i = 0; i < 4; i++) bass(m(line[i]), 60 + i * 15, 14, 0.55);
    }
}

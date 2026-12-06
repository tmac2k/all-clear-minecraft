package com.tmac2k.allclear.music.tracks;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Mix;

/**
 * 9. The STEWARD fight: one 48-bar score at 120 bpm in A phrygian, shipped as three stems that the director
 * starts together and fades in per phase (so a phase change never restarts the loop). Stem 1 (phase I): pulse,
 * bass and pad. Stem 2 (phase II): an off-beat pulse and a sine arpeggio. Stem 3 (phase III): the lead (the motif
 * with its flat last note, repeating) and noise risers. The stems are mastered together with one gain and one
 * limiter curve, so they sum to the full mix. Bar-exact loops with the reverb tail folded into the first bar.
 */
public final class Directive extends Piece {
    /** 1-3: the stem this file is. */
    private final int stem;

    public Directive(int stem) {
        this.stem = stem;
    }

    @Override public String id() { return "directive_" + stem; }
    @Override public double seconds() { return LOOP + 6; }
    @Override protected double bpm() { return 120; }
    @Override protected long seed() { return 0xD14EC7L; }   // the same for all three: one score
    @Override protected double wet() { return 0.2; }
    @Override public double targetDb() { return -19; }
    @Override public double loopSeconds() { return LOOP; }
    @Override public double fadeOutSeconds() { return 0; }
    @Override public String stemGroup() { return "directive"; }
    @Override public int stemIndex() { return stem - 1; }
    @Override public boolean mono() { return true; }

    private static final int BARS = 48;
    private static final double LOOP = BARS * 4 * 0.5;
    /** Eight-bar groups: root of each (A, F, A, Bb, A, E). */
    private static final int[] ROOTS = {33, 29, 33, 34, 33, 28};

    /**
     * Each root's chord tones, all inside A phrygian (A Bb C D E F G): root, third, fifth, octave, tenth and two
     * colours. A and E keep the mode's own minor and diminished shapes; F and Bb are the mode's major chords.
     */
    private static int[] tones(int root) {
        return switch (root % 12) {
            case 9 -> new int[] {0, 3, 7, 12, 15, 13, 8};   // A: A C E, Bb, F
            case 5 -> new int[] {0, 4, 7, 12, 16, 14, 9};   // F: F A C, G, D
            case 10 -> new int[] {0, 4, 7, 12, 16, 14, 9};  // Bb: Bb D F, C, G
            case 4 -> new int[] {0, 3, 6, 12, 15, 13, 8};   // E: E G Bb, F, C
            default -> throw new IllegalArgumentException("root " + root);
        };
    }

    /** The bar's bass line: root, octave, and a step either side that stays in the mode. */
    private static int[] bassLine(int root) {
        boolean major = root % 12 == 5 || root % 12 == 10;
        return major ? new int[] {0, 0, 12, 0, 0, 2, 0, -1} : new int[] {0, 0, 12, 0, 0, 1, 0, -2};
    }

    /** The arpeggio as indices into {@link #tones}. */
    private static final int[] ARP = {0, 2, 3, 2, 1, 2, 3, 4, 0, 2, 5, 2, 1, 6, 3, 4};

    @Override
    protected void compose() {
        // Every note of every stem is generated (so the random humanising is the same in all three renders);
        // only this stem's notes are mixed.
        Mix.Bus arp = new Mix.Bus(mix.length);
        for (int bar = 0; bar < BARS; bar++) {
            int root = ROOTS[bar / 8];
            int[] t = tones(root);
            int[] line = bassLine(root);
            double b = bar * 4;
            add(1, Instruments.pulse(score.vel(1.0)), score.at(b), 0, 0.03);
            add(1, Instruments.pulse(score.vel(0.75)), score.at(b + 2), 0, 0.03);
            add(2, Instruments.pulse(score.vel(0.5)), score.at(b + 3.5), 0, 0.03);
            for (int i = 0; i < 8; i++) {
                float[] note = Instruments.bass(hz(root + 12 + line[i]), score.vel(i % 4 == 0 ? 0.7 : 0.5), score.sec(0.42));
                add(1, note, score.at(b + i * 0.5), 0, 0.1);
            }
            if (bar % 8 == 0) {
                for (int m : new int[] {root + 12, root + 12 + t[2]}) {
                    float[][] p = Instruments.pad(hz(m), 0.32 / Math.sqrt(2), score.sec(31), 520, true, score.nextSeed());
                    if (stem == 1) mix.add(p, score.sec(b), 1, 0.35);
                }
            }
            for (int i = 0; i < 16; i++) {
                float[] note = Instruments.sineArp(hz(root + 36 + t[ARP[i]]), score.vel(i % 4 == 0 ? 0.4 : 0.3), 0.12);
                double at = score.at(b + i * 0.25);
                if (stem == 2) arp.add(note, at, 1, i % 2 == 0 ? -0.3 : 0.3);
            }
            // The motif with the flat last note, two bars on, two bars off.
            if (bar % 4 == 0) {
                int[] lead = {69, 76, 74, 80};
                for (int i = 0; i < 4; i++) add(3, Instruments.lead(hz(lead[i]), score.vel(0.6), score.sec(1.8), 2200), score.at(b + i * 2), 0.1, 0.25);
            }
            if (bar % 8 == 6) {
                float[][] riser = Instruments.wind(400, 5000, 3, 0.16, score.sec(8), score.sec(7), score.nextSeed());
                if (stem == 3) mix.add(riser, score.sec(b), 1, 0.2);
            }
        }
        if (stem == 2) {
            arp.delay(score.sec(0.75), 0.25, 0.3);
            mix.add(arp, 0.8, 0.2);
        }
    }

    private void add(int layer, float[] mono, double at, double pan, double send) {
        if (layer == stem) mix.add(mono, at, 1, pan, send);
    }
}

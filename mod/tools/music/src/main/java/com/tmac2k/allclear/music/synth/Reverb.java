package com.tmac2k.allclear.music.synth;

/**
 * Freeverb (Jezar's public-domain design): eight damped combs and four allpasses per side, the right side
 * offset for width, with a pre-delay. Presets: {@link #hall()}, {@link #room()}, {@link #space()}.
 */
public final class Reverb {
    private static final int[] COMBS = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
    private static final int[] ALLPASSES = {556, 441, 341, 225};
    private static final int STEREO_SPREAD = 23;

    final double roomSize, damp, preDelay;

    public Reverb(double roomSize, double damp, double preDelaySeconds) {
        this.roomSize = roomSize;
        this.damp = damp;
        this.preDelay = preDelaySeconds;
    }

    public static Reverb hall() {
        return new Reverb(0.86, 0.45, 0.03);
    }

    public static Reverb room() {
        return new Reverb(0.6, 0.6, 0.012);
    }

    /** A very long, dark tail for the orbit pieces. */
    public static Reverb space() {
        return new Reverb(0.94, 0.55, 0.06);
    }

    /** Processes a stereo send bus, returning the wet signal (same length). */
    public float[][] process(float[][] in) {
        int n = in[0].length;
        float[][] out = new float[2][n];
        int pre = Synth.samples(preDelay);
        double feedback = roomSize * 0.28 + 0.7;
        for (int c = 0; c < 2; c++) {
            int spread = c == 0 ? 0 : STEREO_SPREAD;
            float[][] comb = new float[COMBS.length][];
            int[] combPos = new int[COMBS.length];
            double[] combStore = new double[COMBS.length];
            for (int i = 0; i < COMBS.length; i++) comb[i] = new float[COMBS[i] + spread];
            float[][] ap = new float[ALLPASSES.length][];
            int[] apPos = new int[ALLPASSES.length];
            for (int i = 0; i < ALLPASSES.length; i++) ap[i] = new float[ALLPASSES[i] + spread];
            for (int s = 0; s < n; s++) {
                int src = s - pre;
                double x = src >= 0 ? (in[0][src] + in[1][src]) * 0.015 : 0;
                double acc = 0;
                for (int i = 0; i < COMBS.length; i++) {
                    float[] buf = comb[i];
                    double y = buf[combPos[i]];
                    combStore[i] = y * (1 - damp) + combStore[i] * damp;
                    buf[combPos[i]] = (float) (x + combStore[i] * feedback);
                    if (++combPos[i] == buf.length) combPos[i] = 0;
                    acc += y;
                }
                for (int i = 0; i < ALLPASSES.length; i++) {
                    float[] buf = ap[i];
                    double b = buf[apPos[i]];
                    buf[apPos[i]] = (float) (acc + b * 0.5);
                    acc = b - acc;
                    if (++apPos[i] == buf.length) apPos[i] = 0;
                }
                out[c][s] = (float) acc;
            }
        }
        return out;
    }
}

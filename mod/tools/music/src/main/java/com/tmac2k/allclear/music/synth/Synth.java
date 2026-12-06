package com.tmac2k.allclear.music.synth;

import java.util.SplittableRandom;

/** Building blocks: band-limited oscillators, envelopes, filters, noise. Everything at {@link #RATE}. */
public final class Synth {
    private Synth() {}

    public static final int RATE = 44100;
    public static final double TAU = Math.PI * 2;

    public static int samples(double seconds) {
        return (int) Math.round(seconds * RATE);
    }

    // ------------------------------------------------------------------ band-limited saw (mip-mapped tables)

    private static final int TABLE = 2048;
    /** One table per octave; table i holds harmonics that stay under Nyquist up to 2^i * 20 Hz. */
    private static final float[][] SAW = new float[11][];

    static {
        for (int t = 0; t < SAW.length; t++) {
            double topFreq = 20 * Math.pow(2, t + 1);
            int harmonics = Math.max(1, (int) Math.min(TABLE / 2 - 1, (RATE * 0.45) / topFreq));
            float[] tab = new float[TABLE + 1];
            for (int i = 0; i < TABLE; i++) {
                double ph = TAU * i / TABLE, s = 0;
                for (int h = 1; h <= harmonics; h++) {
                    // Gentle roll-off near the top so the table edge never rings.
                    double fade = h > harmonics * 0.7 ? 0.5 + 0.5 * Math.cos(Math.PI * (h - harmonics * 0.7) / (harmonics * 0.3)) : 1;
                    s += Math.sin(ph * h) / h * fade;
                }
                tab[i] = (float) (s * 0.6);
            }
            tab[TABLE] = tab[0];
            SAW[t] = tab;
        }
    }

    /** A band-limited sawtooth: call {@link #next} once per sample. */
    public static final class Saw {
        private double phase;
        private final float[] table;
        private final double inc;

        public Saw(double freq, double startPhase) {
            int t = 0;
            while (t < SAW.length - 1 && 20 * Math.pow(2, t + 1) < freq) t++;
            table = SAW[t];
            inc = freq / RATE;
            phase = startPhase;
        }

        /** @param ratio pitch multiplier for this sample (vibrato, drift) */
        public double next(double ratio) {
            double p = phase * TABLE;
            int i = (int) p;
            double f = p - i;
            double v = table[i] + (table[i + 1] - table[i]) * f;
            phase += inc * ratio;
            phase -= Math.floor(phase);
            return v;
        }
    }

    // ------------------------------------------------------------------ envelopes

    /** Attack-decay-sustain-release level at time t (seconds) for a note held {@code hold} seconds. */
    public static double adsr(double t, double a, double d, double s, double r, double hold) {
        double level;
        if (t < a) level = smooth(t / a);
        else if (t < a + d) level = 1 - (1 - s) * smooth((t - a) / d);
        else level = s;
        if (t > hold) {
            double held = hold < a ? smooth(hold / a) : hold < a + d ? 1 - (1 - s) * smooth((hold - a) / d) : s;
            double rt = (t - hold) / r;
            level = rt >= 1 ? 0 : held * (1 - smooth(rt));
        }
        return level;
    }

    /** Smoothstep, for click-free ramps. */
    public static double smooth(double x) {
        if (x <= 0) return 0;
        if (x >= 1) return 1;
        return x * x * (3 - 2 * x);
    }

    /** Exponential decay reaching -60 dB at {@code t60} seconds, with a short click-free attack. */
    public static double pluck(double t, double attack, double t60) {
        if (t < 0) return 0;
        double a = t < attack ? smooth(t / attack) : 1;
        return a * Math.exp(-6.9078 * t / t60);
    }

    // ------------------------------------------------------------------ filters

    /** RBJ biquad. */
    public static final class Biquad {
        private double b0, b1, b2, a1, a2, x1, x2, y1, y2;

        public static Biquad lowpass(double hz, double q) {
            Biquad f = new Biquad();
            f.setLowpass(hz, q);
            return f;
        }

        public static Biquad bandpass(double hz, double q) {
            Biquad f = new Biquad();
            f.setBandpass(hz, q);
            return f;
        }

        public static Biquad highpass(double hz, double q) {
            Biquad f = new Biquad();
            f.setHighpass(hz, q);
            return f;
        }

        public void setLowpass(double hz, double q) {
            double w = TAU * Math.min(hz, RATE * 0.45) / RATE, c = Math.cos(w), al = Math.sin(w) / (2 * q);
            set((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + al, -2 * c, 1 - al);
        }

        public void setHighpass(double hz, double q) {
            double w = TAU * Math.min(hz, RATE * 0.45) / RATE, c = Math.cos(w), al = Math.sin(w) / (2 * q);
            set((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + al, -2 * c, 1 - al);
        }

        /** Constant 0 dB peak gain. */
        public void setBandpass(double hz, double q) {
            double w = TAU * Math.min(hz, RATE * 0.45) / RATE, c = Math.cos(w), al = Math.sin(w) / (2 * q);
            set(al, 0, -al, 1 + al, -2 * c, 1 - al);
        }

        private void set(double nb0, double nb1, double nb2, double na0, double na1, double na2) {
            b0 = nb0 / na0;
            b1 = nb1 / na0;
            b2 = nb2 / na0;
            a1 = na1 / na0;
            a2 = na2 / na0;
        }

        public double process(double x) {
            double y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
            x2 = x1;
            x1 = x;
            y2 = y1;
            y1 = y;
            return y;
        }
    }

    /** One-pole low-pass. */
    public static final class OnePole {
        private double a, z;

        public OnePole(double hz) {
            set(hz);
        }

        public void set(double hz) {
            a = Math.exp(-TAU * hz / RATE);
        }

        public double process(double x) {
            z = x * (1 - a) + z * a;
            return z;
        }
    }

    // ------------------------------------------------------------------ noise

    /** White and pink noise from a seeded generator. */
    public static final class Noise {
        private final SplittableRandom rng;
        private double b0, b1, b2, b3, b4, b5, b6;

        public Noise(long seed) {
            rng = new SplittableRandom(seed);
        }

        public double white() {
            return rng.nextDouble() * 2 - 1;
        }

        /** Paul Kellet's pink filter, roughly unit peak. */
        public double pink() {
            double w = white();
            b0 = 0.99886 * b0 + w * 0.0555179;
            b1 = 0.99332 * b1 + w * 0.0750759;
            b2 = 0.96900 * b2 + w * 0.1538520;
            b3 = 0.86650 * b3 + w * 0.3104856;
            b4 = 0.55000 * b4 + w * 0.5329522;
            b5 = -0.7616 * b5 - w * 0.0168980;
            double p = b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362;
            b6 = w * 0.115926;
            return p * 0.11;
        }
    }

    /** Equal temperament, A4 = 440 Hz; {@code midi} 69 is A4. */
    public static double hz(double midi) {
        return 440 * Math.pow(2, (midi - 69) / 12.0);
    }
}

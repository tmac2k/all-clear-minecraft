package com.tmac2k.allclear.music.synth;

import static com.tmac2k.allclear.music.synth.Synth.RATE;
import static com.tmac2k.allclear.music.synth.Synth.TAU;

/**
 * The instrument recipes from docs/music-design.md. Each returns a mono (or stereo, for the wide
 * instruments) buffer starting at the note's onset; amplitudes are roughly unit at full velocity.
 * All attacks are ramped, all partials stay below Nyquist.
 */
public final class Instruments {
    private Instruments() {}

    private static final double NYQ = RATE * 0.45;

    /** Seconds the felt damper takes to close after a piano key is let go. */
    public static final double PIANO_RELEASE = 0.8;

    /**
     * A soft upright, modelled rather than sampled, after the close, warm felt piano of Minecraft's own score
     * (Dec 13 rework: the old six sine partials sounded like an electric organ). Per note:
     * <ul>
     *   <li>up to 24 partials of a stiff string (inharmonicity rising up the keyboard), so the tone has a real
     *       piano's slightly sharp, glassy upper partials;</li>
     *   <li>a felt hammer: soft notes roll off steeply, loud ones are brighter, and striking an eighth of the way
     *       along the string thins out partials 8 and 16; bass notes have the weak fundamental of a real bass
     *       string;</li>
     *   <li>three strings per note (two in the bass) a cent or so apart, so a held note shimmers and beats;</li>
     *   <li>the two-stage decay that makes a piano sound like one: a quick fall after the strike, then a long,
     *       quiet aftersound; higher partials die first;</li>
     *   <li>a hammer knock and a soundboard thump at the onset, and a felt damper when the key comes up.</li>
     * </ul>
     * Oscillators run as recursive sine rotations, so a note costs a few multiply-adds per partial and sample.
     */
    public static float[] piano(double freq, double vel, double hold, long seed) {
        java.util.SplittableRandom rng = new java.util.SplittableRandom(seed);
        vel = Math.max(0.05, Math.min(1.2, vel));
        double fromA4 = Math.log(freq / 440) / Math.log(2);
        double fromA1 = Math.log(freq / 55) / Math.log(2);
        // Stiffness: about 1e-4 in the middle, rising towards the treble.
        double b = Math.max(4e-5, Math.min(2e-3, 1.6e-4 * Math.pow(2, 1.1 * fromA4)));
        // Decay: the aftersound's T60 runs from about 12 s at A1 to 2 s at A6; the prompt decay is a third of it.
        double after60 = Math.max(1.6, Math.min(12, 12 * Math.pow(2, -0.52 * fromA1)));
        double prompt60 = after60 / 3.2;
        double damper60 = freq < 110 ? 0.6 : 0.32;
        double length = Math.min(after60, hold) + damper60 + 0.05;
        int n = Synth.samples(length);
        int holdN = Synth.samples(hold);
        double[] out = new double[n];

        int strings = freq < 70 ? 2 : 3;
        double[] cents = new double[strings];
        for (int s = 0; s < strings; s++) cents[s] = (s - (strings - 1) / 2.0) * (0.7 + rng.nextDouble() * 0.8);
        // Felt hardness: soft notes roll off as 1/h^2.1, loud ones as 1/h^1.25.
        double roll = 2.1 - 0.85 * Math.min(1, vel);
        double limit = Math.min(NYQ, 9000);
        double norm = 0;
        int partials = 0;
        double[] amp = new double[24], hz = new double[24];
        for (int h = 1; h <= 24; h++) {
            double f = freq * h * Math.sqrt(1 + b * h * h);
            if (f > limit) break;
            double a = Math.pow(h, -roll) * (0.12 + Math.abs(Math.sin(Math.PI * h / 8.0)));
            if (h == 1 && freq < 130) a *= 0.35 + 0.65 * freq / 130;
            // Above 4 kHz partials fade out, so nothing fizzes.
            if (f > 4000) a *= Math.exp(-(f - 4000) / 1800);
            amp[h - 1] = a;
            hz[h - 1] = f;
            norm += a;
            partials = h;
        }
        double gain = 1.05 / norm / strings;
        double attack = Synth.samples(0.0025);
        for (int h = 1; h <= partials; h++) {
            double a = amp[h - 1] * gain;
            // Higher partials die sooner, in both stages.
            double speed = 1 + 0.32 * (h - 1);
            double d1 = Math.exp(-6.9078 * speed / (prompt60 * RATE));
            double d2 = Math.exp(-6.9078 * (1 + 0.18 * (h - 1)) / (after60 * RATE));
            double mixAfter = 0.14 / (1 + 0.15 * (h - 1));
            for (int s = 0; s < strings; s++) {
                double f = hz[h - 1] * Math.pow(2, cents[s] * (1 + 0.04 * h) / 1200);
                if (f > limit) continue;
                double w = TAU * f / RATE;
                double c = 2 * Math.cos(w);
                double phase = rng.nextDouble() * TAU;
                double y1 = Math.sin(phase - w), y2 = Math.sin(phase - 2 * w);
                double e1 = 1 - mixAfter, e2 = mixAfter;
                for (int i = 0; i < n; i++) {
                    double y = c * y1 - y2;
                    y2 = y1;
                    y1 = y;
                    double env = e1 + e2;
                    e1 *= d1;
                    e2 *= d2;
                    if (i < attack) env *= Synth.smooth(i / attack);
                    out[i] += a * env * y;
                }
            }
        }
        // Hammer knock: 6 ms of noise, band-passed round the string's body; and a low soundboard thump.
        Synth.Noise noise = new Synth.Noise(seed ^ 0x5EEDL);
        Synth.Biquad knock = Synth.Biquad.bandpass(Math.max(250, Math.min(2200, freq * 2.5)), 0.9);
        Synth.Biquad board = Synth.Biquad.bandpass(110, 2.5);
        int knockN = Synth.samples(0.006), boardN = Synth.samples(0.12);
        for (int i = 0; i < Math.min(n, boardN); i++) {
            double ek = i < knockN ? 1 - i / (double) knockN : 0;
            double x = noise.white();
            out[i] += knock.process(x * ek) * 0.05 * vel + board.process(x * Math.exp(-i / (0.02 * RATE))) * 0.05 * vel;
        }
        // Felt: velocity sets the brightness of the whole note.
        Synth.OnePole felt = new Synth.OnePole(1400 + 4200 * Math.pow(Math.min(1, vel), 1.4));
        double damp = Math.exp(-6.9078 / (damper60 * RATE));
        double g = 1;
        float[] res = new float[n];
        for (int i = 0; i < n; i++) {
            if (i >= holdN) g *= damp;
            res[i] = (float) (felt.process(out[i]) * g * vel * 0.6);
        }
        int tail = Math.min(n, Synth.samples(0.03));
        for (int i = 0; i < tail; i++) res[n - 1 - i] *= (float) (i / (double) tail);
        return res;
    }

    /**
     * Bell, voiced like the note-block bell the Motif uses: partials 1, 2.76, 5.4, 8.9, struck, about a
     * 3 s ring. {@code detuneLast} lowers the last strike's pitch (quarter-tone flat endings).
     */
    public static float[] bell(double freq, double vel, double t60) {
        double[] ratios = {1, 2.76, 5.4, 8.9};
        double[] amps = {1, 0.45, 0.22, 0.1};
        int n = Synth.samples(t60 + 0.1);
        float[] out = new float[n];
        for (int p = 0; p < ratios.length; p++) {
            double f = freq * ratios[p];
            if (f > NYQ) break;
            double pt60 = t60 / (1 + 1.2 * p);
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                out[i] += (float) (amps[p] * Synth.pluck(t, 0.002, pt60) * Math.sin(TAU * f * t));
            }
        }
        scale(out, vel * 0.5);
        return out;
    }

    /** Music box: sine plus a little 4th partial, one second of ring, no humanising. */
    public static float[] musicBox(double freq, double vel) {
        int n = Synth.samples(1.2);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double e = Synth.pluck(t, 0.002, 1.0);
            double v = Math.sin(TAU * freq * t) + (freq * 4 < NYQ ? 0.28 * Math.sin(TAU * freq * 4 * t) * Math.exp(-t * 6) : 0);
            out[i] = (float) (v * e * vel * 0.45);
        }
        return out;
    }

    /**
     * Pad: four saws detuned about the note, low-passed around 800 Hz with a slow sweep, 3 s attack and
     * 5 s release. {@code spooky} widens the detune and lets the pitch drift. Stereo.
     */
    public static float[][] pad(double freq, double vel, double hold, double cutoff, boolean spooky, long seed) {
        double attack = 3, release = 5;
        int n = Synth.samples(hold + release + 0.1);
        float[][] out = new float[2][n];
        double spread = spooky ? 25 : 7;
        double[][] cents = {{-spread, spread * 0.35}, {spread, -spread * 0.35}};
        java.util.SplittableRandom rng = new java.util.SplittableRandom(seed);
        for (int c = 0; c < 2; c++) {
            Synth.Saw s1 = new Synth.Saw(freq * Math.pow(2, cents[c][0] / 1200), rng.nextDouble());
            Synth.Saw s2 = new Synth.Saw(freq * Math.pow(2, cents[c][1] / 1200), rng.nextDouble());
            Synth.Biquad lp1 = Synth.Biquad.lowpass(cutoff, 0.6), lp2 = Synth.Biquad.lowpass(cutoff, 0.6);
            double lfoPhase = rng.nextDouble() * TAU;
            double driftPhase = rng.nextDouble() * TAU;
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                if ((i & 31) == 0) {
                    double fc = cutoff * (1 + 0.25 * Math.sin(TAU * 0.05 * t + lfoPhase));
                    lp1.setLowpass(fc, 0.6);
                    lp2.setLowpass(fc, 0.6);
                }
                double ratio = spooky ? Math.pow(2, 18 * Math.sin(TAU * 0.07 * t + driftPhase) / 1200) : 1;
                double v = s1.next(ratio) + s2.next(1 / ratio);
                v = lp2.process(lp1.process(v));
                out[c][i] = (float) (v * Synth.adsr(t, attack, 1, 0.85, release, hold) * vel * 0.32);
            }
        }
        return out;
    }

    /** A soft, darker pad with two formant band-passes: the Seventh's "voice". Stereo. */
    public static float[][] voicePad(double freq, double vel, double hold, long seed) {
        float[][] raw = pad(freq, 1, hold, 1600, false, seed);
        float[][] out = new float[2][raw[0].length];
        for (int c = 0; c < 2; c++) {
            Synth.Biquad f1 = Synth.Biquad.bandpass(520, 4), f2 = Synth.Biquad.bandpass(880, 5);
            for (int i = 0; i < raw[c].length; i++) {
                double x = raw[c][i];
                out[c][i] = (float) ((f1.process(x) * 1.6 + f2.process(x) * 0.9 + x * 0.15) * vel);
            }
        }
        return out;
    }

    /** Glass: a sine with a sine an octave and a fifth up, slow attack, slight vibrato. */
    public static float[] glass(double freq, double vel, double hold) {
        double release = 2.5;
        int n = Synth.samples(hold + release);
        float[] out = new float[n];
        double ph1 = 0, ph2 = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double vib = 1 + 0.003 * Math.sin(TAU * 4.8 * t) * Synth.smooth(t / 2);
            ph1 += TAU * freq * vib / RATE;
            ph2 += TAU * freq * 3 * vib / RATE;
            double v = Math.sin(ph1) + (freq * 3 < NYQ ? 0.3 * Math.sin(ph2) : 0);
            out[i] = (float) (v * Synth.adsr(t, 1.5, 0.5, 0.8, release, hold) * vel * 0.35);
        }
        return out;
    }

    /** Clean sine pluck for the arpeggios: 5 ms attack, about 180 ms decay. */
    public static float[] sineArp(double freq, double vel, double decay) {
        int n = Synth.samples(decay * 3.5);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double e = (t < 0.005 ? Synth.smooth(t / 0.005) : 1) * Math.exp(-t / (decay / 2.3));
            out[i] = (float) (Math.sin(TAU * freq * t) * e * vel * 0.4);
        }
        fadeTail(out, 0.02);
        return out;
    }

    /**
     * Drone: two sines a fifth apart, slow swell, with pink noise low-passed at 200 Hz. Partials 2-4 (-10, -16,
     * -20 dB) let the ear find the pitch on speakers that can't play the fundamental.
     */
    public static float[] drone(double freq, double vel, double hold, double fade, long seed) {
        int n = Synth.samples(hold);
        float[] out = new float[n];
        Synth.Noise noise = new Synth.Noise(seed);
        Synth.Biquad lp = Synth.Biquad.lowpass(200, 0.7), lp2 = Synth.Biquad.lowpass(200, 0.7);
        double[] upper = {0.316, 0.158, 0.1};
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double env = Synth.smooth(t / fade) * Synth.smooth((hold - t) / fade);
            double beat = 1 + 0.15 * Math.sin(TAU * 0.11 * t);
            double partials = 0;
            for (int h = 2; h <= 4; h++) if (freq * h < NYQ) partials += upper[h - 2] * Math.sin(TAU * freq * h * t + 0.7 * h);
            double v = (Math.sin(TAU * freq * t) + partials) * 0.6 + Math.sin(TAU * freq * 1.5 * t + 0.4) * 0.3 * beat
                    + lp2.process(lp.process(noise.pink())) * 2.2;
            out[i] = (float) (v * env * vel * 0.5);
        }
        return out;
    }

    /**
     * Low pulse: a sine swept from 60 to 40 Hz in 120 ms, with a 3 ms click and a short 120 Hz body on top so it
     * still reads as a beat on small speakers.
     */
    public static float[] pulse(double vel) {
        int n = Synth.samples(0.45);
        float[] out = new float[n];
        double ph = 0;
        Synth.Noise noise = new Synth.Noise(0x9E1L);
        Synth.Biquad bp = Synth.Biquad.bandpass(2500, 1.2);
        int click = Synth.samples(0.003);
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double f = t < 0.12 ? 60 - 20 * t / 0.12 : 40;
            ph += TAU * f / RATE;
            double e = (t < 0.004 ? Synth.smooth(t / 0.004) : 1) * Math.exp(-t * 9);
            double body = Math.sin(TAU * 120 * t) * (t < 0.002 ? Synth.smooth(t / 0.002) : 1) * Math.exp(-t / 0.04) * 0.3;
            double c = bp.process(i < click ? noise.white() * (1 - i / (double) click) : 0) * 0.5;
            out[i] = (float) ((Math.sin(ph) * e + body + c) * vel * 0.9);
        }
        fadeTail(out, 0.03);
        return out;
    }

    /** Band-passed noise whose centre moves from {@code fromHz} to {@code toHz}: risers and wind. Stereo. */
    public static float[][] wind(double fromHz, double toHz, double q, double vel, double seconds, double attack, long seed) {
        int n = Synth.samples(seconds);
        float[][] out = new float[2][n];
        for (int c = 0; c < 2; c++) {
            Synth.Noise noise = new Synth.Noise(seed * 31 + c);
            Synth.Biquad bp = Synth.Biquad.bandpass(fromHz, q), bp2 = Synth.Biquad.bandpass(fromHz, q);
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                if ((i & 31) == 0) {
                    double hz = fromHz * Math.pow(toHz / fromHz, t / seconds);
                    bp.setBandpass(hz, q);
                    bp2.setBandpass(hz, q);
                }
                double env = Synth.smooth(t / attack) * Synth.smooth((seconds - t) / Math.min(attack, seconds * 0.3));
                out[c][i] = (float) (bp2.process(bp.process(noise.white())) * env * vel * 1.2);
            }
        }
        return out;
    }

    /** Radio hiss: pink noise band-passed around 3 kHz, with the odd soft crackle. Stereo. */
    public static float[][] hiss(double vel, double seconds, double fade, long seed) {
        int n = Synth.samples(seconds);
        float[][] out = new float[2][n];
        for (int c = 0; c < 2; c++) {
            Synth.Noise noise = new Synth.Noise(seed + c * 977);
            Synth.Biquad hp = Synth.Biquad.highpass(1200, 0.7), lp = Synth.Biquad.lowpass(5000, 0.7);
            double crackle = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                double env = Synth.smooth(t / fade) * Synth.smooth((seconds - t) / fade);
                if (noise.white() > 0.99985) crackle = 0.5 + 0.5 * Math.abs(noise.white());
                crackle *= 0.993;
                double v = lp.process(hp.process(noise.pink() * (1 + crackle * 3)));
                out[c][i] = (float) (v * env * vel * 2.5);
            }
        }
        return out;
    }

    /** A far, metallic hit: inharmonic partials with a long ring and a breath of noise. */
    public static float[] metal(double freq, double vel, long seed) {
        double[] ratios = {1, 1.48, 2.13, 2.92, 3.71, 4.6};
        double[] amps = {1, 0.7, 0.5, 0.35, 0.22, 0.15};
        int n = Synth.samples(5);
        float[] out = new float[n];
        for (int p = 0; p < ratios.length; p++) {
            double f = freq * ratios[p];
            if (f > NYQ) break;
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                out[i] += (float) (amps[p] * Synth.pluck(t, 0.003, 4.5 / (1 + p * 0.5)) * Math.sin(TAU * f * t + p));
            }
        }
        Synth.Noise noise = new Synth.Noise(seed);
        Synth.Biquad bp = Synth.Biquad.bandpass(freq * 2, 2);
        for (int i = 0; i < Synth.samples(0.25); i++) out[i] += (float) (bp.process(noise.white()) * Math.exp(-i / (RATE * 0.05)) * 0.8);
        scale(out, vel * 0.3);
        return out;
    }

    /** Soft sine bass with a rounded attack. */
    public static float[] bass(double freq, double vel, double hold) {
        int n = Synth.samples(hold + 0.4);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double e = Synth.adsr(t, 0.03, 0.4, 0.7, 0.35, hold);
            double v = Math.sin(TAU * freq * t) + 0.18 * Math.sin(TAU * freq * 2 * t);
            out[i] = (float) (v * e * vel * 0.5);
        }
        return out;
    }

    /** A plucked lead (saw, filtered), for the fight's top line. */
    public static float[] lead(double freq, double vel, double hold, double cutoff) {
        int n = Synth.samples(hold + 0.5);
        float[] out = new float[n];
        Synth.Saw a = new Synth.Saw(freq, 0), b = new Synth.Saw(freq * 1.004, 0.5);
        Synth.Biquad lp = Synth.Biquad.lowpass(cutoff, 0.9);
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            if ((i & 31) == 0) lp.setLowpass(cutoff * (0.5 + 1.5 * Math.exp(-t * 6)), 0.9);
            double vib = 1 + 0.004 * Math.sin(TAU * 5.5 * t) * Synth.smooth((t - 0.2) / 0.4);
            double v = lp.process(a.next(vib) + b.next(vib));
            out[i] = (float) (v * Synth.adsr(t, 0.012, 0.3, 0.6, 0.4, hold) * vel * 0.35);
        }
        return out;
    }

    // ------------------------------------------------------------------ the trailer's orchestra (no shipped piece uses these)

    /**
     * Choir: six slightly detuned pulse voices per side, each with its own slow vibrato, through three vowel formants
     * ({@code open}: "ah", else "oo"), breathy noise on top. {@code attack} seconds to swell in. Stereo.
     */
    public static float[][] choir(double freq, double vel, double hold, double attack, boolean open, long seed) {
        double release = 2.2;
        int n = Synth.samples(hold + release + 0.1);
        float[][] out = new float[2][n];
        java.util.SplittableRandom rng = new java.util.SplittableRandom(seed);
        double[] f = open ? new double[] {760, 1150, 2850} : new double[] {420, 800, 2600};
        double[] g = open ? new double[] {1.0, 0.55, 0.18} : new double[] {1.0, 0.35, 0.08};
        for (int c = 0; c < 2; c++) {
            int voices = 6;
            double[] ph = new double[voices], det = new double[voices], vr = new double[voices], vp = new double[voices];
            for (int v = 0; v < voices; v++) {
                ph[v] = rng.nextDouble();
                det[v] = Math.pow(2, (rng.nextDouble() * 18 - 9) / 1200);
                vr[v] = 4.6 + rng.nextDouble() * 1.2;
                vp[v] = rng.nextDouble() * TAU;
            }
            Synth.Noise noise = new Synth.Noise(seed * 31 + c);
            Synth.Biquad[] fm = new Synth.Biquad[3];
            for (int k = 0; k < 3; k++) fm[k] = Synth.Biquad.bandpass(f[k] * (c == 0 ? 1 : 1.02), 6 + k * 2);
            Synth.Biquad lp = Synth.Biquad.lowpass(4200, 0.7);
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                double x = 0;
                for (int v = 0; v < voices; v++) {
                    double vib = 1 + 0.006 * Math.sin(TAU * vr[v] * t + vp[v]) * Synth.smooth((t - 0.3) / 0.8);
                    ph[v] += freq * det[v] * vib / RATE;
                    ph[v] -= Math.floor(ph[v]);
                    x += (ph[v] < 0.35 ? 1 : -0.54);   // a narrow pulse: reedy, rich in the formant range
                }
                x = x / voices + noise.white() * 0.06;
                double y = 0;
                for (int k = 0; k < 3; k++) y += fm[k].process(x) * g[k];
                y = lp.process(y * 2.4 + x * 0.05);
                out[c][i] = (float) (y * Synth.adsr(t, attack, 0.5, 0.9, release, hold) * vel * 0.55);
            }
        }
        return out;
    }

    /** Strings, spiccato: a section of five saws a few cents apart, bowed short and bright. Mono. */
    public static float[] strings(double freq, double vel, double hold, long seed) {
        int n = Synth.samples(hold + 0.35);
        float[] out = new float[n];
        java.util.SplittableRandom rng = new java.util.SplittableRandom(seed);
        Synth.Saw[] s = new Synth.Saw[5];
        for (int k = 0; k < s.length; k++) s[k] = new Synth.Saw(freq * Math.pow(2, (k - 2) * 4.5 / 1200), rng.nextDouble());
        Synth.Biquad lp = Synth.Biquad.lowpass(3000, 0.8), hp = Synth.Biquad.highpass(140, 0.7);
        Synth.Noise bow = new Synth.Noise(seed);
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            if ((i & 31) == 0) lp.setLowpass(1800 + 3400 * Math.exp(-t / 0.06), 0.8);
            double v = 0;
            for (Synth.Saw x : s) v += x.next(1);
            v = hp.process(lp.process(v / s.length + bow.white() * 0.08 * Math.exp(-t / 0.03)));
            out[i] = (float) (v * Synth.adsr(t, 0.006, 0.12, 0.55, 0.18, hold) * vel * 0.6);
        }
        return out;
    }

    /**
     * Low brass: horns and trombones in unison, three saws with the filter opening as the note swells in (a slow
     * {@code attack} blares, a short one barks), a little drive. Stereo.
     */
    public static float[][] brass(double freq, double vel, double hold, double attack, long seed) {
        double release = 0.6;
        int n = Synth.samples(hold + release + 0.1);
        float[][] out = new float[2][n];
        java.util.SplittableRandom rng = new java.util.SplittableRandom(seed);
        for (int c = 0; c < 2; c++) {
            Synth.Saw a = new Synth.Saw(freq * Math.pow(2, (c == 0 ? -6 : 6) / 1200.0), rng.nextDouble());
            Synth.Saw b = new Synth.Saw(freq * Math.pow(2, (c == 0 ? 4 : -4) / 1200.0), rng.nextDouble());
            Synth.Saw o = new Synth.Saw(freq / 2, rng.nextDouble());
            Synth.Biquad lp1 = Synth.Biquad.lowpass(400, 0.9), lp2 = Synth.Biquad.lowpass(400, 0.9);
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                double env = Synth.adsr(t, attack, 0.4, 0.8, release, hold);
                if ((i & 31) == 0) {
                    double fc = 280 + 2400 * env * env + 600 * Math.exp(-t / 0.05);
                    lp1.setLowpass(fc, 0.9);
                    lp2.setLowpass(fc, 0.9);
                }
                double vib = 1 + 0.003 * Math.sin(TAU * 5 * t) * Synth.smooth((t - 0.4) / 0.6);
                double v = lp2.process(lp1.process(a.next(vib) + b.next(vib) + 0.6 * o.next(vib)));
                out[c][i] = (float) (Math.tanh(v * 1.4) * env * vel * 0.5);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ percussion (the trailer cue; no shipped piece uses these)

    /** Kick: a sine falling from about 150 to 45 Hz in 35 ms, a 3 ms click, soft-clipped so it reads on small speakers. */
    public static float[] kick(double vel) {
        int n = Synth.samples(0.6);
        float[] out = new float[n];
        Synth.Noise noise = new Synth.Noise(0x41C4L);
        Synth.Biquad bp = Synth.Biquad.bandpass(3500, 1.0);
        int click = Synth.samples(0.003);
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            ph += TAU * (45 + 105 * Math.exp(-t / 0.035)) / RATE;
            double e = (t < 0.002 ? Synth.smooth(t / 0.002) : 1) * Math.exp(-t / 0.22);
            double c = bp.process(i < click ? noise.white() * (1 - i / (double) click) : 0) * 0.6;
            out[i] = (float) ((Math.tanh(Math.sin(ph) * e * 1.8) * 0.8 + c) * vel);
        }
        fadeTail(out, 0.03);
        return out;
    }

    /** Snare: two damped body tones and a band of noise, the noise ringing longer than the shell. */
    public static float[] snare(double vel, long seed) {
        int n = Synth.samples(0.5);
        float[] out = new float[n];
        Synth.Noise noise = new Synth.Noise(seed);
        Synth.Biquad hp = Synth.Biquad.highpass(1200, 0.7), lp = Synth.Biquad.lowpass(9000, 0.7);
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double a = t < 0.001 ? Synth.smooth(t / 0.001) : 1;
            double body = Math.sin(TAU * 185 * t) * Math.exp(-t / 0.06) * 0.6 + Math.sin(TAU * 330 * t) * Math.exp(-t / 0.035) * 0.3;
            double wires = lp.process(hp.process(noise.white())) * Math.exp(-t / 0.13) * 0.9;
            out[i] = (float) (Math.tanh((body + wires) * a * 1.4) * vel * 0.8);
        }
        fadeTail(out, 0.03);
        return out;
    }

    /** Hi-hat: high-passed noise, closed (40 ms) or open (350 ms). */
    public static float[] hat(double vel, boolean open, long seed) {
        double decay = open ? 0.35 : 0.04;
        int n = Synth.samples(decay * 5);
        float[] out = new float[n];
        Synth.Noise noise = new Synth.Noise(seed);
        Synth.Biquad hp = Synth.Biquad.highpass(7000, 0.8), bp = Synth.Biquad.bandpass(10000, 1.5);
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double x = noise.white();
            double e = (t < 0.0005 ? Synth.smooth(t / 0.0005) : 1) * Math.exp(-t / decay);
            out[i] = (float) ((hp.process(x) * 0.7 + bp.process(x) * 0.6) * e * vel * 0.6);
        }
        fadeTail(out, 0.01);
        return out;
    }

    /** Tom or taiko: a sine bending down onto {@code freq} with a felt thump. Low freq and long decay for taiko. */
    public static float[] tom(double freq, double vel, double decay, long seed) {
        int n = Synth.samples(decay * 4);
        float[] out = new float[n];
        Synth.Noise noise = new Synth.Noise(seed);
        Synth.Biquad lp = Synth.Biquad.lowpass(1400, 0.7);
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            ph += TAU * freq * (1 + 0.6 * Math.exp(-t / 0.04)) / RATE;
            double e = (t < 0.002 ? Synth.smooth(t / 0.002) : 1) * Math.exp(-t / decay);
            double skin = lp.process(noise.white()) * Math.exp(-t / 0.02) * 0.5;
            out[i] = (float) (Math.tanh((Math.sin(ph) * e + skin) * 1.6) * vel * 0.8);
        }
        fadeTail(out, 0.03);
        return out;
    }

    /** Cinematic boom: a sub sine falling from 80 to 30 Hz under a burst of low noise, ringing about four seconds. */
    public static float[] boom(double vel, long seed) {
        int n = Synth.samples(4.5);
        float[] out = new float[n];
        Synth.Noise noise = new Synth.Noise(seed);
        Synth.Biquad lp = Synth.Biquad.lowpass(380, 0.7), lp2 = Synth.Biquad.lowpass(380, 0.7);
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            ph += TAU * (30 + 50 * Math.exp(-t / 0.25)) / RATE;
            double a = t < 0.003 ? Synth.smooth(t / 0.003) : 1;
            double sub = Math.sin(ph) * Math.exp(-t / 1.1);
            double body = Math.sin(TAU * 90 * t) * Math.exp(-t / 0.12) * 0.35;
            double grit = lp2.process(lp.process(noise.white())) * Math.exp(-t / 0.18) * 3.0;
            out[i] = (float) (Math.tanh((sub + body + grit) * a * 1.5) * vel * 0.9);
        }
        fadeTail(out, 0.3);
        return out;
    }

    /**
     * Braam: three detuned saws on each pitch, the filter blown open at the hit and closing over half a second,
     * soft-clipped. Stereo: each side detunes the other way.
     */
    public static float[][] braam(double[] freqs, double vel, double hold, long seed) {
        double release = 2.0;
        int n = Synth.samples(hold + release + 0.1);
        float[][] out = new float[2][n];
        java.util.SplittableRandom rng = new java.util.SplittableRandom(seed);
        double[] cents = {-11, 0, 13};
        for (int c = 0; c < 2; c++) {
            Synth.Saw[] saws = new Synth.Saw[freqs.length * cents.length];
            for (int f = 0; f < freqs.length; f++)
                for (int k = 0; k < cents.length; k++)
                    saws[f * cents.length + k] = new Synth.Saw(freqs[f] * Math.pow(2, (c == 0 ? cents[k] : -cents[k]) / 1200), rng.nextDouble());
            Synth.Biquad lp1 = Synth.Biquad.lowpass(3000, 0.8), lp2 = Synth.Biquad.lowpass(3000, 0.8);
            double norm = 1 / Math.sqrt(saws.length);
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                if ((i & 31) == 0) {
                    double fc = 420 + 3200 * Math.exp(-t / 0.35);
                    lp1.setLowpass(fc, 0.8);
                    lp2.setLowpass(fc, 0.8);
                }
                double v = 0;
                for (Synth.Saw s : saws) v += s.next(1);
                v = lp2.process(lp1.process(v * norm));
                out[c][i] = (float) (Math.tanh(v * 2.2) * Synth.adsr(t, 0.008, 0.7, 0.5, release, hold) * vel * 0.7);
            }
        }
        return out;
    }

    /** Crash: wide high noise ringing about three seconds. Stereo. */
    public static float[][] crash(double vel, long seed) {
        int n = Synth.samples(3.5);
        float[][] out = new float[2][n];
        for (int c = 0; c < 2; c++) {
            Synth.Noise noise = new Synth.Noise(seed * 13 + c);
            Synth.Biquad hp = Synth.Biquad.highpass(3800, 0.7), bp = Synth.Biquad.bandpass(6500, 0.9);
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE;
                double x = noise.white();
                double e = (t < 0.001 ? Synth.smooth(t / 0.001) : 1) * Math.exp(-t / 0.8);
                out[c][i] = (float) ((hp.process(x) * 0.6 + bp.process(x) * 0.5) * e * vel * 0.5);
            }
        }
        return out;
    }

    /**
     * Reverse swell: high noise rising on a cubic curve and cut off at the very end, so it lands exactly on the
     * downbeat it leads into. Place it {@code seconds} before the hit. Stereo.
     */
    public static float[][] swell(double vel, double seconds, long seed) {
        int n = Synth.samples(seconds);
        float[][] out = new float[2][n];
        int cut = Synth.samples(0.006);
        for (int c = 0; c < 2; c++) {
            Synth.Noise noise = new Synth.Noise(seed * 7 + c);
            Synth.Biquad hp = Synth.Biquad.highpass(2500, 0.7);
            for (int i = 0; i < n; i++) {
                double x = i / (double) n;
                double e = x * x * x * (i > n - cut ? (n - i) / (double) cut : 1);
                out[c][i] = (float) (hp.process(noise.white()) * e * vel * 0.8);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ helpers

    static void scale(float[] x, double g) {
        for (int i = 0; i < x.length; i++) x[i] *= (float) g;
    }

    static void applyRelease(float[] x, double hold, double release) {
        int start = Synth.samples(hold), len = Synth.samples(release);
        for (int i = Math.max(0, start); i < x.length; i++) {
            double r = (i - start) / (double) len;
            x[i] *= (float) (r >= 1 ? 0 : 1 - Synth.smooth(r));
        }
    }

    static void fadeTail(float[] x, double seconds) {
        int len = Math.min(x.length, Synth.samples(seconds));
        for (int i = 0; i < len; i++) x[x.length - 1 - i] *= (float) Synth.smooth(i / (double) len);
    }
}

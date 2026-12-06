package com.tmac2k.allclear.music.synth;

import java.io.ByteArrayOutputStream;

/**
 * A stereo mix: a dry bus and a reverb send, mastering (DC block, tape wobble, gated-RMS normalisation,
 * a look-ahead peak limiter, fades, loop folding) and a 16-bit WAV writer.
 */
public final class Mix {
    public final Bus dry, send;
    public final int length;

    public Mix(double seconds) {
        length = Synth.samples(seconds);
        dry = new Bus(length);
        send = new Bus(length);
    }

    /** Places a mono note: {@code pan} -1 (left) to 1 (right), {@code sendLevel} into the reverb. */
    public void add(float[] mono, double at, double gain, double pan, double sendLevel) {
        dry.add(mono, at, gain, pan);
        if (sendLevel > 0) send.add(mono, at, gain * sendLevel, pan);
    }

    public void add(float[][] stereo, double at, double gain, double sendLevel) {
        dry.add(stereo, at, gain);
        if (sendLevel > 0) send.add(stereo, at, gain * sendLevel);
    }

    /** Mixes a sub-bus (e.g. an arpeggio through its delay) in. */
    public void add(Bus bus, double gain, double sendLevel) {
        dry.add(bus.buf, 0, gain);
        if (sendLevel > 0) send.add(bus.buf, 0, gain * sendLevel);
    }

    /** Dry plus the reverberated send. */
    public float[][] render(Reverb reverb, double wet) {
        float[][] out = new float[2][length];
        float[][] w = reverb.process(send.buf);
        for (int c = 0; c < 2; c++) for (int i = 0; i < length; i++) out[c][i] = dry.buf[c][i] + (float) (w[c][i] * wet * 3);
        return out;
    }

    // ------------------------------------------------------------------ buses

    public static final class Bus {
        public final float[][] buf;

        public Bus(int length) {
            buf = new float[2][length];
        }

        public static Bus seconds(double s) {
            return new Bus(Synth.samples(s));
        }

        public void add(float[] mono, double at, double gain, double pan) {
            double a = (pan + 1) * Math.PI / 4;
            double l = Math.cos(a) * gain * Math.sqrt(2), r = Math.sin(a) * gain * Math.sqrt(2);
            int start = Synth.samples(at);
            for (int i = 0; i < mono.length; i++) {
                int j = start + i;
                if (j < 0) continue;
                if (j >= buf[0].length) break;
                buf[0][j] += (float) (mono[i] * l);
                buf[1][j] += (float) (mono[i] * r);
            }
        }

        public void add(float[][] st, double at, double gain) {
            int start = Synth.samples(at);
            for (int c = 0; c < 2; c++) {
                for (int i = 0; i < st[c].length; i++) {
                    int j = start + i;
                    if (j < 0) continue;
                    if (j >= buf[0].length) break;
                    buf[c][j] += (float) (st[c][i] * gain);
                }
            }
        }

        /** A ping-pong echo, e.g. the dotted-eighth delay on the arpeggios. */
        public void delay(double seconds, double feedback, double wet) {
            int d = Synth.samples(seconds);
            int n = buf[0].length;
            float[] l = new float[n], r = new float[n];
            Synth.OnePole dampL = new Synth.OnePole(4000), dampR = new Synth.OnePole(4000);
            for (int i = 0; i < n; i++) {
                double inL = buf[0][i], inR = buf[1][i];
                double fbL = i >= d ? r[i - d] : 0, fbR = i >= d ? l[i - d] : 0;
                l[i] = (float) dampL.process(inR * 0.5 + inL * 0.2 + fbL * feedback);
                r[i] = (float) dampR.process(inL * 0.5 + inR * 0.2 + fbR * feedback);
            }
            for (int i = 0; i < n; i++) {
                buf[0][i] += (float) (l[i] * wet);
                buf[1][i] += (float) (r[i] * wet);
            }
        }
    }

    // ------------------------------------------------------------------ mastering

    /** Removes DC and sub-sonic rumble (one-pole high-pass at 18 Hz). */
    public static void dcBlock(float[][] x) {
        double a = Math.exp(-Synth.TAU * 18 / Synth.RATE);
        for (float[] ch : x) {
            double px = 0, py = 0;
            for (int i = 0; i < ch.length; i++) {
                double y = ch[i] - px + a * py;
                px = ch[i];
                py = y;
                ch[i] = (float) y;
            }
        }
    }

    /** Tape wobble: the whole mix read at a rate wobbling by {@code depth} (0.003 = 0.3%) at {@code hz}. */
    public static float[][] wobble(float[][] x, double hz, double depth) {
        int n = x[0].length;
        float[][] out = new float[2][n];
        double pos = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) Synth.RATE;
            int p = (int) pos;
            double f = pos - p;
            for (int c = 0; c < 2; c++) {
                double a = p < n ? x[c][p] : 0, b = p + 1 < n ? x[c][p + 1] : 0;
                out[c][i] = (float) (a + (b - a) * f);
            }
            pos += 1 + depth * Math.sin(Synth.TAU * hz * t) + depth * 0.4 * Math.sin(Synth.TAU * hz * 2.7 * t + 1);
        }
        return out;
    }

    /** Gated RMS in dBFS over 400 ms windows (absolute gate -70 dB, relative gate -20 dB), both channels. */
    public static double gatedRmsDb(float[][] x) {
        int win = Synth.samples(0.4);
        int n = x[0].length;
        java.util.List<Double> powers = new java.util.ArrayList<>();
        for (int s = 0; s + win <= n; s += win / 2) {
            double p = 0;
            for (int c = 0; c < 2; c++) for (int i = s; i < s + win; i++) p += x[c][i] * (double) x[c][i];
            p /= 2.0 * win;
            if (p > 1e-7) powers.add(p);
        }
        if (powers.isEmpty()) return -120;
        double mean = powers.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double gate = mean * 0.01;
        double sum = 0;
        int count = 0;
        for (double p : powers) {
            if (p >= gate) {
                sum += p;
                count++;
            }
        }
        return 10 * Math.log10(sum / Math.max(1, count));
    }

    /**
     * A copy through the BS.1770 K-weighting: a +4 dB shelf above about 1.7 kHz (the head) and a high-pass
     * at 38 Hz (the ear's low-frequency roll-off), so sub-bass weighs what it sounds like.
     */
    public static float[][] kWeight(float[][] x) {
        float[][] out = new float[x.length][];
        double fs = Synth.RATE;
        // Stage 1: high shelf.
        double g = 3.99984385397, q1 = 0.7071752369554193, fc1 = 1681.9744509555319;
        double a = Math.pow(10, g / 40), w = Synth.TAU * fc1 / fs, cw = Math.cos(w), al = Math.sin(w) / (2 * q1), sa = 2 * Math.sqrt(a) * al;
        double[] s1 = norm(a * ((a + 1) + (a - 1) * cw + sa), -2 * a * ((a - 1) + (a + 1) * cw), a * ((a + 1) + (a - 1) * cw - sa),
                (a + 1) - (a - 1) * cw + sa, 2 * ((a - 1) - (a + 1) * cw), (a + 1) - (a - 1) * cw - sa);
        // Stage 2: high-pass.
        double q2 = 0.5003270373253953, fc2 = 38.13547087613982;
        w = Synth.TAU * fc2 / fs;
        cw = Math.cos(w);
        al = Math.sin(w) / (2 * q2);
        double[] s2 = norm((1 + cw) / 2, -(1 + cw), (1 + cw) / 2, 1 + al, -2 * cw, 1 - al);
        for (int c = 0; c < x.length; c++) out[c] = biquad(biquad(x[c], s1), s2);
        return out;
    }

    private static double[] norm(double b0, double b1, double b2, double a0, double a1, double a2) {
        return new double[] {b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0};
    }

    private static float[] biquad(float[] x, double[] k) {
        float[] y = new float[x.length];
        double x1 = 0, x2 = 0, y1 = 0, y2 = 0;
        for (int i = 0; i < x.length; i++) {
            double v = k[0] * x[i] + k[1] * x1 + k[2] * x2 - k[3] * y1 - k[4] * y2;
            x2 = x1;
            x1 = x[i];
            y2 = y1;
            y1 = v;
            y[i] = (float) v;
        }
        return y;
    }

    /** Gated RMS of the K-weighted signal, dB: the loudness every piece is normalised to (close to LUFS). */
    public static double loudnessDb(float[][] x) {
        float[][] st = x.length == 2 ? x : new float[][] {x[0], x[0]};
        return gatedRmsDb(kWeight(st));
    }

    public static double peakDb(float[][] x) {
        double peak = 0;
        for (float[] ch : x) for (float v : ch) peak = Math.max(peak, Math.abs(v));
        return 20 * Math.log10(Math.max(peak, 1e-12));
    }

    public static void gain(float[][] x, double db) {
        float g = (float) Math.pow(10, db / 20);
        for (float[] ch : x) for (int i = 0; i < ch.length; i++) ch[i] *= g;
    }

    /** Look-ahead peak limiter to {@code ceilingDb}: 5 ms attack (look-ahead), 150 ms release. */
    public static void limit(float[][] x, double ceilingDb) {
        applyGain(x, limitGain(x, ceilingDb));
    }

    /** Applies a per-sample gain curve (the limiter's), e.g. one worked out on a full mix to each of its stems. */
    public static void applyGain(float[][] x, double[] g) {
        for (float[] ch : x) for (int i = 0; i < ch.length; i++) ch[i] *= (float) g[i];
    }

    /** The limiter's gain curve for {@code x}, without applying it. */
    public static double[] limitGain(float[][] x, double ceilingDb) {
        double ceiling = Math.pow(10, ceilingDb / 20);
        int n = x[0].length;
        int look = Synth.samples(0.005);
        double[] need = new double[n];
        for (int i = 0; i < n; i++) {
            double p = Math.max(Math.abs(x[0][i]), Math.abs(x[1][i]));
            need[i] = p > ceiling ? ceiling / p : 1;
        }
        // Running minimum over the look-ahead window, then smooth.
        double[] g = new double[n];
        java.util.ArrayDeque<Integer> dq = new java.util.ArrayDeque<>();
        for (int i = n - 1; i >= 0; i--) {
            while (!dq.isEmpty() && need[dq.peekLast()] >= need[i]) dq.pollLast();
            dq.addLast(i);
            while (dq.peekFirst() > i + look) dq.pollFirst();
            g[i] = need[dq.peekFirst()];
        }
        double rel = Math.exp(-1 / (Synth.RATE * 0.15)), att = Math.exp(-1 / (Synth.RATE * 0.0015));
        double env = 1;
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            env = g[i] < env ? g[i] + (env - g[i]) * att : g[i] + (env - g[i]) * rel;
            out[i] = Math.min(env, g[i]);
        }
        return out;
    }

    public static void fadeIn(float[][] x, double seconds) {
        int len = Math.min(x[0].length, Synth.samples(seconds));
        for (float[] ch : x) for (int i = 0; i < len; i++) ch[i] *= (float) Synth.smooth(i / (double) len);
    }

    public static void fadeOut(float[][] x, double seconds) {
        int n = x[0].length, len = Math.min(n, Synth.samples(seconds));
        for (float[] ch : x) for (int i = 0; i < len; i++) ch[n - 1 - i] *= (float) Synth.smooth(i / (double) len);
    }

    /** For loops: folds everything after {@code loopSeconds} back onto the start, then cuts there. */
    public static float[][] foldLoop(float[][] x, double loopSeconds) {
        int loop = Synth.samples(loopSeconds);
        float[][] out = new float[2][loop];
        for (int c = 0; c < 2; c++) {
            System.arraycopy(x[c], 0, out[c], 0, Math.min(loop, x[c].length));
            for (int i = loop; i < x[c].length; i++) out[c][(i - loop) % loop] += x[c][i];
        }
        return out;
    }

    /** Mono fold-down (for files shipped mono). */
    public static float[][] mono(float[][] x) {
        float[] m = new float[x[0].length];
        for (int i = 0; i < m.length; i++) m[i] = (x[0][i] + x[1][i]) * 0.5f;
        return new float[][] {m};
    }

    public static byte[] wav(float[][] x) {
        int ch = x.length, n = x[0].length;
        ByteArrayOutputStream o = new ByteArrayOutputStream(44 + n * ch * 2);
        int data = n * ch * 2;
        o.writeBytes("RIFF".getBytes());
        le32(o, 36 + data);
        o.writeBytes("WAVEfmt ".getBytes());
        le32(o, 16);
        le16(o, 1);
        le16(o, ch);
        le32(o, Synth.RATE);
        le32(o, Synth.RATE * ch * 2);
        le16(o, ch * 2);
        le16(o, 16);
        o.writeBytes("data".getBytes());
        le32(o, data);
        for (int i = 0; i < n; i++) {
            for (int c = 0; c < ch; c++) {
                int v = (int) Math.round(Math.max(-1, Math.min(1, x[c][i])) * 32767);
                le16(o, v);
            }
        }
        return o.toByteArray();
    }

    private static void le32(ByteArrayOutputStream o, int v) {
        for (int i = 0; i < 4; i++) o.write((v >>> (8 * i)) & 0xFF);
    }

    private static void le16(ByteArrayOutputStream o, int v) {
        o.write(v & 0xFF);
        o.write((v >>> 8) & 0xFF);
    }
}

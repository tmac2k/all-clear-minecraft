package com.tmac2k.allclear.music;

import com.tmac2k.allclear.music.synth.Instruments;
import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Reverb;
import com.tmac2k.allclear.music.synth.Synth;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * E S6: the story's signature voice sounds, rendered with the score's synth (deterministic, mono, peak at -6 dBFS so
 * they sit under Minecraft's toast). STEWARD speaks in the Recall motif (A, E, D, A'), two to four glass-bell tones by
 * line length, the last landing a hair too exactly; Marian's comms are a warm click and a breath of band-limited hiss;
 * the crew's helmet radios a double click. {@code ./gradlew renderSfx} writes assets/allclear/sounds/story/*.ogg.
 */
public final class RenderSfx {
    private RenderSfx() {}

    static final double PEAK = Math.pow(10, -6 / 20.0);

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        Map<String, float[]> sfx = new LinkedHashMap<>();
        for (int tones = 2; tones <= 4; tones++) sfx.put("steward_voice_" + tones, steward(tones));
        for (int v = 1; v <= 2; v++) sfx.put("marian_radio_" + v, marian(v));
        for (int v = 1; v <= 2; v++) sfx.put("crew_radio_" + v, crew(v));
        long total = 0;
        for (var e : sfx.entrySet()) {
            byte[] ogg = RenderMusic.encode(new float[][] {e.getValue()});
            Files.write(out.resolve(e.getKey() + ".ogg"), ogg);
            total += ogg.length;
            System.out.printf("%-18s %5.2f s %6d bytes%n", e.getKey(), e.getValue().length / (double) Synth.RATE, ogg.length);
        }
        System.out.printf("total %d kB%n", total / 1024);
    }

    /** The Recall motif on glass bells: A5 E6 D6 A6, 170 ms apart; the last tone a pure, unvibrating sine. */
    static float[] steward(int tones) {
        int[] motif = {81, 88, 86, 93};
        int[] pick = tones == 2 ? new int[] {0, 3} : tones == 3 ? new int[] {0, 1, 3} : new int[] {0, 1, 2, 3};
        double gap = 0.17, len = gap * (pick.length - 1) + 0.9;
        Mix mix = new Mix(len);
        for (int i = 0; i < pick.length; i++) {
            double f = Synth.hz(motif[pick[i]]);
            boolean last = i == pick.length - 1;
            mix.add(Instruments.bell(f, last ? 0.75 : 0.6, last ? 0.9 : 0.6), i * gap, 1, 0, 0.25);
            if (last) mix.add(sine(f * 2, 0.6, 0.08), i * gap, 0.18, 0, 0.1);   // the "too exact" overtone
        }
        return finish(mix.render(Reverb.room(), 0.18), len);
    }

    /** A warm radio click, then 0.3 s of 1-3 kHz hiss with a slight crackle. */
    static float[] marian(int variant) {
        double len = 0.45;
        Mix mix = new Mix(len);
        mix.add(click(1400 + variant * 200, 0.004), 0, 1, 0, 0);
        float[][] hiss = Instruments.hiss(0.5, 0.32, 0.05, 41 + variant);
        float[] band = new float[hiss[0].length];
        Synth.Biquad bp = Synth.Biquad.bandpass(1800, 0.9);
        for (int i = 0; i < band.length; i++) band[i] = (float) bp.process(hiss[0][i]);
        mix.add(band, 0.02, 0.8, 0, 0);
        return finish(mix.render(Reverb.room(), 0), len);
    }

    /** The helmet radio: two filtered clicks 70 ms apart. */
    static float[] crew(int variant) {
        double len = 0.25;
        Mix mix = new Mix(len);
        mix.add(click(2200 + variant * 150, 0.003), 0, 1, 0, 0);
        mix.add(click(1900 + variant * 150, 0.003), 0.07, 0.8, 0, 0);
        return finish(mix.render(Reverb.room(), 0.05), len);
    }

    static float[] click(double hz, double decay) {
        int n = Synth.samples(decay * 8);
        float[] out = new float[n];
        Synth.Biquad bp = Synth.Biquad.bandpass(hz, 1.2);
        for (int i = 0; i < n; i++) {
            double t = i / (double) Synth.RATE;
            out[i] = (float) bp.process((i < 6 ? 1 : 0) + Math.exp(-t / decay) * Math.sin(Synth.TAU * hz * t) * 0.6);
        }
        return out;
    }

    static float[] sine(double hz, double seconds, double attack) {
        int n = Synth.samples(seconds);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) Synth.RATE;
            out[i] = (float) (Math.sin(Synth.TAU * hz * t) * Synth.smooth(t / attack) * Synth.smooth((seconds - t) / 0.25));
        }
        return out;
    }

    /** Down to mono, trimmed to length with a short fade, peak at -6 dBFS. */
    static float[] finish(float[][] st, double len) {
        int n = Math.min(st[0].length, Synth.samples(len));
        float[] m = new float[n];
        double peak = 1e-9;
        for (int i = 0; i < n; i++) {
            m[i] = (st[0][i] + st[st.length - 1][i]) * 0.5F;
            peak = Math.max(peak, Math.abs(m[i]));
        }
        int fade = Synth.samples(0.03);
        for (int i = 0; i < n; i++) {
            double g = PEAK / peak * Math.min(1, (n - 1 - i) / (double) fade);
            m[i] = (float) (m[i] * g);
        }
        return m;
    }
}

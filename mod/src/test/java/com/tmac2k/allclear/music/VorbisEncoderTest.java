package com.tmac2k.allclear.music;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tmac2k.allclear.music.vorbis.VorbisEncoder;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** The offline Vorbis encoder against stb_vorbis: valid streams that decode close to their source. */
class VorbisEncoderTest {
    private static final int RATE = 44100;

    /** A decaying tone, a chirp and a little noise: tonal and noisy content, an odd length. */
    private static float[][] signal(int channels, int samples) {
        float[][] pcm = new float[channels][samples];
        SplittableRandom r = new SplittableRandom(7);
        for (int i = 0; i < samples; i++) {
            double t = i / (double) RATE;
            double s = 0.3 * Math.sin(2 * Math.PI * 440 * t) * Math.exp(-(t % 1.0) * 2)
                    + 0.15 * Math.sin(2 * Math.PI * (200 + 800 * t) * t) + 0.004 * (r.nextDouble() - 0.5);
            pcm[0][i] = (float) s;
            if (channels > 1) pcm[1][i] = (float) (0.7 * s + 0.12 * Math.sin(2 * Math.PI * 659.26 * t));
        }
        return pcm;
    }

    private static void roundTrip(int channels) {
        int samples = RATE * 4 + 777;
        float[][] src = signal(channels, samples);
        byte[] ogg = new VorbisEncoder(channels, RATE, VorbisEncoder.Settings.DEFAULT).encode(src);
        assertEquals('O', ogg[0]);
        assertEquals('S', ogg[3]);
        StbDecode.Decoded d = StbDecode.decode(ogg);
        assertEquals(channels, d.channels(), "channels");
        assertEquals(RATE, d.rate(), "sample rate");
        assertEquals(samples, d.lengthInSamples(), "length from the last granule");
        assertEquals(samples, d.pcm()[0].length, "decoded length");
        for (int c = 0; c < channels; c++) {
            double snr = StbDecode.snrDb(src[c], d.pcm()[c]);
            assertTrue(snr > 25, "channel " + c + " SNR " + snr + " dB");
        }
        StbDecode.Decoded j = JOrbisDecode.decode(ogg);
        assertEquals(samples, j.pcm()[0].length, "JOrbis decoded length");
        for (int c = 0; c < channels; c++) {
            double snr = StbDecode.snrDb(src[c], j.pcm()[c]);
            assertTrue(snr > 25, "JOrbis channel " + c + " SNR " + snr + " dB");
            assertTrue(StbDecode.snrDb(d.pcm()[c], j.pcm()[c]) > 60, "the two decoders agree");
        }
        double kbps = ogg.length * 8.0 / (samples / (double) RATE) / 1000;
        assertTrue(kbps < 160, "bitrate " + kbps);
    }

    @Test
    void monoRoundTrip() {
        roundTrip(1);
    }

    @Test
    void stereoRoundTrip() {
        roundTrip(2);
    }

    /**
     * JOrbis starts as if the previous window were short. A stream that opened on a long block came out 448
     * samples late there, quiet in front and its tail cut: a gap at every loop seam. Sound from sample 0 must
     * decode from sample 0, and a hard onset must not smear ahead of itself.
     */
    @Test
    void jorbisDecodesFromTheFirstSample() {
        int samples = RATE * 2;
        float[][] src = new float[1][samples];
        for (int i = 0; i < samples; i++) {
            double t = i / (double) RATE;
            src[0][i] = (float) (0.4 * Math.sin(2 * Math.PI * 330 * t) + (i >= RATE ? 0.5 * Math.sin(2 * Math.PI * 1760 * t) * Math.exp(-(t - 1) * 8) : 0));
        }
        byte[] ogg = new VorbisEncoder(1, RATE, VorbisEncoder.Settings.DEFAULT).encode(src);
        StbDecode.Decoded j = JOrbisDecode.decode(ogg);
        assertEquals(samples, j.pcm()[0].length);
        int edge = RATE / 20;
        double head = StbDecode.snrDb(java.util.Arrays.copyOf(src[0], edge), java.util.Arrays.copyOf(j.pcm()[0], edge));
        assertTrue(head > 20, "first 50 ms through JOrbis: SNR " + head);
        // 20 ms before the onset at 1 s: the noise stays well under what is already playing.
        double err = 0, sig = 0;
        for (int i = RATE - RATE / 50; i < RATE; i++) {
            double e = j.pcm()[0][i] - src[0][i];
            err += e * e;
            sig += src[0][i] * (double) src[0][i];
        }
        assertTrue(10 * Math.log10(err / sig) < -20, "pre-echo " + 10 * Math.log10(err / sig) + " dB");
    }

    @Test
    void silenceIsTinyAndExact() {
        float[][] src = new float[2][RATE * 3];
        byte[] ogg = new VorbisEncoder(2, RATE, VorbisEncoder.Settings.DEFAULT).encode(src);
        StbDecode.Decoded d = StbDecode.decode(ogg);
        assertEquals(RATE * 3, d.lengthInSamples());
        for (float[] ch : d.pcm()) for (float v : ch) assertEquals(0F, v);
        assertTrue(ogg.length < 8000, "three seconds of silence take " + ogg.length + " bytes");
    }

    @Test
    void deterministic() {
        float[][] src = signal(2, RATE);
        VorbisEncoder enc = new VorbisEncoder(2, RATE, VorbisEncoder.Settings.DEFAULT);
        assertArrayEquals(enc.encode(src), new VorbisEncoder(2, RATE, VorbisEncoder.Settings.DEFAULT).encode(src));
    }
}

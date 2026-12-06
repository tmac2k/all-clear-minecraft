package com.tmac2k.allclear.music;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryUtil;

/** Decodes an Ogg Vorbis file with stb_vorbis, the decoder Minecraft itself uses (through LWJGL). */
final class StbDecode {
    private StbDecode() {}

    /** @param pcm planar, -1..1 @param lengthInSamples what the stream header and last granule say */
    record Decoded(int channels, int rate, int lengthInSamples, float[][] pcm) {}

    static Decoded decode(byte[] ogg) {
        ByteBuffer buf = MemoryUtil.memAlloc(ogg.length);
        IntBuffer ch = MemoryUtil.memAllocInt(1), rate = MemoryUtil.memAllocInt(1), err = MemoryUtil.memAllocInt(1);
        try {
            buf.put(ogg).flip();
            long handle = STBVorbis.stb_vorbis_open_memory(buf, err, null);
            if (handle == 0) throw new IllegalStateException("stb_vorbis can't open the file (error " + err.get(0) + ")");
            int length = STBVorbis.stb_vorbis_stream_length_in_samples(handle);
            STBVorbis.stb_vorbis_close(handle);
            ShortBuffer out = STBVorbis.stb_vorbis_decode_memory(buf, ch, rate);
            if (out == null) throw new IllegalStateException("stb_vorbis can't decode the file");
            int c = ch.get(0), frames = out.remaining() / c;
            float[][] pcm = new float[c][frames];
            for (int i = 0; i < frames; i++) for (int k = 0; k < c; k++) pcm[k][i] = out.get(i * c + k) / 32768F;
            MemoryUtil.memFree(out);
            return new Decoded(c, rate.get(0), length, pcm);
        } finally {
            MemoryUtil.memFree(buf);
            MemoryUtil.memFree(ch);
            MemoryUtil.memFree(rate);
            MemoryUtil.memFree(err);
        }
    }

    /** Signal-to-noise ratio of a decode against its source, in dB, over the shorter length. */
    static double snrDb(float[] source, float[] decoded) {
        int n = Math.min(source.length, decoded.length);
        double s = 0, e = 0;
        for (int i = 0; i < n; i++) {
            double d = source[i] - decoded[i];
            s += source[i] * (double) source[i];
            e += d * d;
        }
        return 10 * Math.log10(s / Math.max(e, 1e-30));
    }
}

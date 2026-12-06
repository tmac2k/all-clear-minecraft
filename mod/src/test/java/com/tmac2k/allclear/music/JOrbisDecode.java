package com.tmac2k.allclear.music;

import com.jcraft.jogg.Packet;
import com.jcraft.jogg.Page;
import com.jcraft.jogg.StreamState;
import com.jcraft.jogg.SyncState;
import com.jcraft.jorbis.Block;
import com.jcraft.jorbis.Comment;
import com.jcraft.jorbis.DspState;
import com.jcraft.jorbis.Info;
import java.util.ArrayList;
import java.util.List;

/**
 * Decodes an Ogg Vorbis file with JOrbis, the way Minecraft 1.21.1's {@code JOrbisAudioStream} does: pages
 * through {@link SyncState}, three header packets through {@link Info#synthesis_headerin}, then every audio
 * packet through {@link Block#synthesis} and {@link DspState#synthesis_blockin}. Any refusal throws, as the game
 * does (it then plays nothing). Output stops at the last page's granule position, as the game's stream does.
 */
final class JOrbisDecode {
    private JOrbisDecode() {}

    static StbDecode.Decoded decode(byte[] ogg) {
        SyncState sync = new SyncState();
        StreamState stream = new StreamState();
        Page page = new Page();
        Packet packet = new Packet();
        Info info = new Info();
        Comment comment = new Comment();
        DspState dsp = new DspState();
        Block block = null;
        info.init();
        comment.init();
        int offset = 0, headers = 0;
        boolean streamInit = false;
        long lastGranule = -1;
        List<float[]>[] out = null;
        long written = 0;
        boolean eos = false;
        while (!eos) {
            int r = sync.pageout(page);
            if (r < 0) throw new IllegalStateException("JOrbis: lost page sync at byte " + offset);
            if (r == 0) {
                if (offset >= ogg.length) break;
                int n = Math.min(4096, ogg.length - offset);
                int idx = sync.buffer(n);
                System.arraycopy(ogg, offset, sync.data, idx, n);
                sync.wrote(n);
                offset += n;
                continue;
            }
            if (!streamInit) {
                stream.init(page.serialno());
                streamInit = true;
            }
            if (stream.pagein(page) < 0) throw new IllegalStateException("JOrbis: page rejected");
            if (page.eos() != 0) eos = true;
            while (true) {
                int p = stream.packetout(packet);
                if (p == 0) break;
                if (p < 0) throw new IllegalStateException("JOrbis: failed to parse packet");
                if (headers < 3) {
                    if (info.synthesis_headerin(comment, packet) < 0)
                        throw new IllegalStateException("JOrbis: invalid Vorbis header " + headers);
                    if (++headers == 3) {
                        dsp.synthesis_init(info);
                        block = new Block(dsp);
                        @SuppressWarnings("unchecked")
                        List<float[]>[] o = new List[info.channels];
                        out = o;
                        for (int c = 0; c < info.channels; c++) out[c] = new ArrayList<>();
                    }
                    continue;
                }
                if (block.synthesis(packet) != 0) throw new IllegalStateException("JOrbis: can't decode audio packet " + packet.packetno);
                if (dsp.synthesis_blockin(block) != 0) throw new IllegalStateException("JOrbis: blockin failed");
                if (packet.granulepos != -1) lastGranule = packet.granulepos;
                float[][][] pcmRef = new float[1][][];
                int[] index = new int[info.channels];
                int samples;
                while ((samples = dsp.synthesis_pcmout(pcmRef, index)) > 0) {
                    int take = samples;
                    // Minecraft trims the stream to the granule position of the packet that ends it.
                    if (packet.granulepos != -1 && written + take > packet.granulepos) take = (int) Math.max(0, packet.granulepos - written);
                    for (int c = 0; c < info.channels; c++) {
                        float[] chunk = new float[take];
                        System.arraycopy(pcmRef[0][c], index[c], chunk, 0, take);
                        out[c].add(chunk);
                    }
                    written += take;
                    dsp.synthesis_read(samples);
                }
            }
        }
        if (headers < 3) throw new IllegalStateException("JOrbis: missing headers");
        float[][] pcm = new float[info.channels][(int) written];
        for (int c = 0; c < info.channels; c++) {
            int pos = 0;
            for (float[] chunk : out[c]) {
                System.arraycopy(chunk, 0, pcm[c], pos, chunk.length);
                pos += chunk.length;
            }
        }
        return new StbDecode.Decoded(info.channels, info.rate, (int) lastGranule, pcm);
    }
}

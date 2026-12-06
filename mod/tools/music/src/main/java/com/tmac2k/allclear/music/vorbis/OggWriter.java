package com.tmac2k.allclear.music.vorbis;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Ogg page framing (RFC 3533) for one logical stream. Packets never span pages here. */
final class OggWriter {
    private static final int[] CRC = new int[256];

    static {
        for (int i = 0; i < 256; i++) {
            int r = i << 24;
            for (int j = 0; j < 8; j++) r = (r & 0x80000000) != 0 ? (r << 1) ^ 0x04C11DB7 : r << 1;
            CRC[i] = r;
        }
    }

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final int serial;
    private int sequence;
    private final List<byte[]> pending = new ArrayList<>();
    private int pendingSegments;
    private int pendingBytes;
    private long pendingGranule;
    private boolean first = true;

    OggWriter(int serial) {
        this.serial = serial;
    }

    /** Puts a packet on the current page; flushes first if it would not fit. */
    void packet(byte[] data, long granule) {
        int segs = data.length / 255 + 1;
        if (segs > 255) throw new IllegalArgumentException("packet too large for one page");
        if (pendingSegments + segs > 255) flush(false);
        pending.add(data);
        pendingSegments += segs;
        pendingBytes += data.length;
        pendingGranule = granule;
    }

    /** Flushes when the page is reasonably full. */
    void maybeFlush() {
        if (pendingBytes >= 4096) flush(false);
    }

    void flush(boolean last) {
        if (pending.isEmpty() && !last) return;
        ByteArrayOutputStream page = new ByteArrayOutputStream();
        page.writeBytes(new byte[] {'O', 'g', 'g', 'S', 0});
        int flags = (first ? 0x02 : 0) | (last ? 0x04 : 0);
        page.write(flags);
        for (int i = 0; i < 8; i++) page.write((int) (pendingGranule >>> (8 * i)) & 0xFF);
        writeInt(page, serial);
        writeInt(page, sequence++);
        writeInt(page, 0); // CRC placeholder
        page.write(pendingSegments);
        for (byte[] p : pending) {
            int len = p.length;
            while (len >= 255) {
                page.write(255);
                len -= 255;
            }
            page.write(len);
        }
        for (byte[] p : pending) page.writeBytes(p);
        byte[] bytes = page.toByteArray();
        int crc = 0;
        for (byte b : bytes) crc = (crc << 8) ^ CRC[((crc >>> 24) ^ b) & 0xFF];
        bytes[22] = (byte) crc;
        bytes[23] = (byte) (crc >>> 8);
        bytes[24] = (byte) (crc >>> 16);
        bytes[25] = (byte) (crc >>> 24);
        out.writeBytes(bytes);
        pending.clear();
        pendingSegments = 0;
        pendingBytes = 0;
        first = false;
    }

    private static void writeInt(ByteArrayOutputStream o, int v) {
        for (int i = 0; i < 4; i++) o.write((v >>> (8 * i)) & 0xFF);
    }

    byte[] bytes() {
        return out.toByteArray();
    }
}

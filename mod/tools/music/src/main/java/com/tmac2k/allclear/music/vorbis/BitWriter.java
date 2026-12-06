package com.tmac2k.allclear.music.vorbis;

import java.util.Arrays;

/** Vorbis bit packing: values are written least significant bit first, bytes filled from bit 0 up. */
final class BitWriter {
    private byte[] buf = new byte[256];
    private int bytePos;
    private int bitPos;
    /** When false, only the length is tracked (the counting pass). */
    private final boolean store;
    private long bits;

    BitWriter(boolean store) {
        this.store = store;
    }

    void write(long value, int count) {
        bits += count;
        if (!store) return;
        for (int i = 0; i < count; i++) {
            if (((value >>> i) & 1L) != 0) buf[bytePos] |= (byte) (1 << bitPos);
            if (++bitPos == 8) {
                bitPos = 0;
                if (++bytePos == buf.length) buf = Arrays.copyOf(buf, buf.length * 2);
            }
        }
    }

    void writeBytes(byte[] bytes) {
        for (byte b : bytes) write(b & 0xFF, 8);
    }

    long bitCount() {
        return bits;
    }

    byte[] toBytes() {
        return Arrays.copyOf(buf, bytePos + (bitPos > 0 ? 1 : 0));
    }
}

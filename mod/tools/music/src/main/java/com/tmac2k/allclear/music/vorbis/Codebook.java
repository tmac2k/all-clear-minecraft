package com.tmac2k.allclear.music.vorbis;

import java.util.PriorityQueue;

/**
 * One Vorbis codebook. The shape (dimensions, entries, value lookup) is fixed; the codeword lengths are
 * trained per file from the symbol counts of a first encoding pass (a Huffman code), so the books are
 * small and still efficient for each piece.
 */
final class Codebook {
    private static final int MAX_LENGTH = 24;

    final int dimensions;
    final int entries;
    /** Lookup type 1 values: value[j] = minimum + delta * digit_j, digit_j in [0, lookupValues). 0 = scalar book. */
    final int lookupType;
    final int minimum;
    final int delta;
    final int lookupValues;

    final long[] counts;
    private int[] lengths;
    private long[] codes;

    /** A scalar book: the entry number is the value (floor, classification). */
    static Codebook scalar(int dimensions, int entries) {
        return new Codebook(dimensions, entries, 0, 0, 0, 0);
    }

    /** A vector book whose dimensions each take {@code values} levels: minimum, minimum + delta, ... */
    static Codebook vector(int dimensions, int values, int minimum, int delta) {
        int entries = 1;
        for (int i = 0; i < dimensions; i++) entries *= values;
        return new Codebook(dimensions, entries, 1, minimum, delta, values);
    }

    private Codebook(int dimensions, int entries, int lookupType, int minimum, int delta, int lookupValues) {
        this.dimensions = dimensions;
        this.entries = entries;
        this.lookupType = lookupType;
        this.minimum = minimum;
        this.delta = delta;
        this.lookupValues = lookupValues;
        this.counts = new long[entries];
    }

    /** Entry for a vector of level digits (first dimension least significant, as the decoder reads it). */
    int entryForDigits(int[] digits, int offset) {
        int e = 0;
        for (int j = dimensions - 1; j >= 0; j--) e = e * lookupValues + digits[offset + j];
        return e;
    }

    void count(int entry) {
        counts[entry]++;
    }

    /** Builds a length-limited Huffman code from the counts. Every entry gets a codeword. */
    void train() {
        long[] c = new long[entries];
        for (int i = 0; i < entries; i++) c[i] = counts[i] * 4 + 1;
        while (true) {
            int[] l = huffmanLengths(c);
            int max = 0;
            for (int v : l) max = Math.max(max, v);
            if (max <= MAX_LENGTH) {
                lengths = l;
                break;
            }
            for (int i = 0; i < entries; i++) c[i] = c[i] / 2 + 1;
        }
        codes = makeWords(lengths);
        if (codes == null) throw new IllegalStateException("bad codeword lengths");
    }

    private static int[] huffmanLengths(long[] c) {
        int n = c.length;
        int[] parent = new int[2 * n];
        long[] weight = new long[2 * n];
        PriorityQueue<long[]> pq = new PriorityQueue<>((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        for (int i = 0; i < n; i++) {
            weight[i] = c[i];
            pq.add(new long[] {c[i], i});
        }
        int next = n;
        while (pq.size() > 1) {
            long[] a = pq.poll(), b = pq.poll();
            weight[next] = a[0] + b[0];
            parent[(int) a[1]] = next;
            parent[(int) b[1]] = next;
            pq.add(new long[] {weight[next], next});
            next++;
        }
        int root = next - 1;
        int[] depth = new int[2 * n];
        for (int i = root - 1; i >= 0; i--) depth[i] = depth[parent[i]] + 1;
        int[] l = new int[n];
        System.arraycopy(depth, 0, l, 0, n);
        return l;
    }

    /** libvorbis' codeword assignment (sharedbook.c _make_words), returning bit-reversed words for LSb packing. */
    private static long[] makeWords(int[] l) {
        int n = l.length;
        long[] marker = new long[33];
        long[] r = new long[n];
        for (int i = 0; i < n; i++) {
            int length = l[i];
            long entry = marker[length];
            if (length < 32 && (entry >>> length) != 0) return null;
            r[i] = entry;
            for (int j = length; j > 0; j--) {
                if ((marker[j] & 1) != 0) {
                    if (j == 1) marker[1]++;
                    else marker[j] = marker[j - 1] << 1;
                    break;
                }
                marker[j]++;
            }
            for (int j = length + 1; j < 33; j++) {
                if ((marker[j] >>> 1) == entry) {
                    entry = marker[j];
                    marker[j] = marker[j - 1] << 1;
                } else break;
            }
        }
        for (int i = 0; i < n; i++) {
            long temp = 0;
            for (int j = 0; j < l[i]; j++) {
                temp <<= 1;
                temp |= (r[i] >>> j) & 1;
            }
            r[i] = temp;
        }
        return r;
    }

    void write(BitWriter w, int entry) {
        if (codes == null) {
            count(entry);
            return;
        }
        w.write(codes[entry], lengths[entry]);
    }

    void writeHeader(BitWriter w) {
        w.write(0x564342, 24);
        w.write(dimensions, 16);
        w.write(entries, 24);
        w.write(0, 1); // not ordered
        w.write(0, 1); // not sparse
        for (int i = 0; i < entries; i++) w.write(lengths[i] - 1, 5);
        w.write(lookupType, 4);
        if (lookupType == 1) {
            w.write(packFloat(minimum), 32);
            w.write(packFloat(delta), 32);
            int bits = Math.max(1, 32 - Integer.numberOfLeadingZeros(lookupValues - 1));
            w.write(bits - 1, 4);
            w.write(0, 1); // sequence_p
            for (int i = 0; i < lookupValues; i++) w.write(i, bits);
        }
    }

    /** Vorbis float32 for an integer: mantissa * 2^(exponent - 788). */
    static long packFloat(int v) {
        if (v == 0) return 0;
        long sign = v < 0 ? 0x80000000L : 0;
        long m = Math.abs(v);
        return sign | (788L << 21) | m;
    }
}

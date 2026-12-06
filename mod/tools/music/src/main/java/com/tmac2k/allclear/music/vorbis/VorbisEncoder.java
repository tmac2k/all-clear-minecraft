package com.tmac2k.allclear.music.vorbis;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A small Vorbis I encoder, enough for this pack's music: long (2048) and short (256) blocks, floor type 1,
 * residue type 2 with square-polar stereo coupling, and codebooks whose shapes are fixed but whose Huffman
 * lengths are trained per file in a first pass. The psychoacoustics are simple: a smoothed spectral envelope
 * minus a signal-to-mask ratio, an absolute threshold, and the floor as the quantiser step. Good enough for
 * sparse synthesized music at 80-130 kbps; not a libvorbis.
 *
 * <p>Every stream starts with a short block. The Vorbis spec allows either and stb_vorbis copes with both, but
 * JOrbis (Minecraft 1.21.1's {@code JOrbisAudioStream}) starts its decoder state as if the previous window were
 * short: a long first block there comes out 448 samples late, with near-silence in front and the stream's last
 * 448 samples cut off, which is a dropout at every loop seam. Short blocks are also used around sharp onsets
 * (bells, plucks), so a block's quantisation noise does not spread ahead of the attack (pre-echo).
 *
 * <p>Format references: the Vorbis I specification (Xiph.Org) and RFC 3533 for Ogg.
 */
public final class VorbisEncoder {
    static final int LONG = 2048, SHORT = 256;
    private static final int MULTIPLIER = 2, RANGE = 128;
    /** Floor posts, ascending; X=0 and X=n/2 are the two implicit end posts. */
    private static final int[] LONG_POSTS = {2, 4, 6, 8, 11, 14, 18, 23, 28, 34, 41, 49, 58, 69, 82, 97, 115, 136,
            160, 190, 225, 265, 315, 375, 445, 530, 630, 750, 890};
    private static final int[] SHORT_POSTS = {1, 2, 3, 4, 6, 8, 10, 13, 17, 22, 28, 35, 44, 55, 68, 84, 104};
    /** Residue classes by the largest magnitude in a partition. */
    private static final int CLASSES = 6, CLASSWORDS = 2;
    private static final int COARSE_STEP = 17, COARSE_LEVELS = 31, MAX_VALUE = 15 * COARSE_STEP + 8;
    private static final double LN_DB0 = Math.log(1.0649863e-07);
    private static final double SPREAD_UP_DB = 12, SPREAD_DOWN_DB = 27, SPREAD_OFFSET_DB = 6;

    /**
     * Quality settings.
     *
     * @param smrDb signal-to-mask ratio for tonal content (higher = finer, bigger)
     * @param noiseSmrDb the same for noise-like content
     * @param athDb level of the absolute threshold at its most sensitive (relative to full scale)
     * @param lowpassHz nothing above this is coded
     * @param shortBlocksAtOnsets switch to short blocks around sharp onsets (the first block is short regardless)
     */
    public record Settings(double smrDb, double noiseSmrDb, double athDb, double lowpassHz, boolean shortBlocksAtOnsets) {
        public static final Settings DEFAULT = new Settings(28, 12, -100, 15500, true);
    }

    /** One block size's fixed setup: its floor posts, residue range, transform and masking spread. */
    private final class Shape {
        final int n, half, rangeBits;
        final int[] postX, lowNeighbor, highNeighbor, sortedPosts;
        final int residueEnd, partitionSize;
        final double mdctScale;
        final double[] spreadUp, spreadDown;
        final Mdct mdct;

        Shape(int n, int[] interior) {
            this.n = n;
            half = n / 2;
            rangeBits = Integer.numberOfTrailingZeros(half);
            postX = codedPostOrder(interior, half);
            int posts = postX.length;
            lowNeighbor = new int[posts];
            highNeighbor = new int[posts];
            for (int i = 2; i < posts; i++) {
                int lo = 0, hi = 1;
                for (int j = 0; j < i; j++) {
                    if (postX[j] < postX[i] && postX[j] > postX[lo]) lo = j;
                    if (postX[j] > postX[i] && postX[j] < postX[hi]) hi = j;
                }
                lowNeighbor[i] = lo;
                highNeighbor[i] = hi;
            }
            Integer[] idx = new Integer[posts];
            for (int i = 0; i < posts; i++) idx[i] = i;
            Arrays.sort(idx, (a, b) -> Integer.compare(postX[a], postX[b]));
            sortedPosts = new int[posts];
            for (int i = 0; i < posts; i++) sortedPosts[i] = idx[i];

            partitionSize = 16 * channels;
            int bins = (int) Math.min(half, Math.round(settings.lowpassHz() / (rate / 2.0) * half));
            int partitions = (bins * channels + partitionSize - 1) / partitionSize;
            partitions = (partitions + CLASSWORDS - 1) / CLASSWORDS * CLASSWORDS;
            residueEnd = Math.min(partitions * partitionSize, half * channels / (partitionSize * CLASSWORDS) * partitionSize * CLASSWORDS);
            // Encoder MDCT gain that matches the Vorbis inverse transform (checked against stb_vorbis and JOrbis).
            mdctScale = 2.0 / half;
            mdct = new Mdct(half);
            spreadUp = new double[half];
            spreadDown = new double[half];
            double binHz = rate / 2.0 / half;
            for (int k = 0; k < half; k++) {
                double dBark = bark((k + 1) * binHz) - bark(k * binHz);
                spreadUp[k] = Math.pow(10, -SPREAD_UP_DB * dBark / 10);
                spreadDown[k] = Math.pow(10, -SPREAD_DOWN_DB * dBark / 10);
            }
        }
    }

    private final int channels;
    private final int rate;
    private final Settings settings;
    private final Shape longShape, shortShape;
    /** Fresh for every file: their Huffman lengths are trained on it. */
    private Codebook floorBook, classBook, book1, book2, book4, book8, bookCoarse;

    private void newBooks() {
        floorBook = Codebook.scalar(1, RANGE);
        int classEntries = 1;
        for (int i = 0; i < CLASSWORDS; i++) classEntries *= CLASSES;
        classBook = Codebook.scalar(CLASSWORDS, classEntries);
        book1 = Codebook.vector(4, 3, -1, 1);
        book2 = Codebook.vector(2, 5, -2, 1);
        book4 = Codebook.vector(2, 9, -4, 1);
        book8 = Codebook.vector(2, 17, -8, 1);
        bookCoarse = Codebook.vector(2, COARSE_LEVELS, -15 * COARSE_STEP, COARSE_STEP);
    }

    public VorbisEncoder(int channels, int rate, Settings settings) {
        if (channels < 1 || channels > 2) throw new IllegalArgumentException("mono or stereo only");
        this.channels = channels;
        this.rate = rate;
        this.settings = settings;
        longShape = new Shape(LONG, LONG_POSTS);
        shortShape = new Shape(SHORT, SHORT_POSTS);
    }

    private static double bark(double hz) {
        return 13 * Math.atan(0.00076 * hz) + 3.5 * Math.atan((hz / 7500) * (hz / 7500));
    }

    private static int[] codedPostOrder(int[] interior, int half) {
        int[] sorted = new int[interior.length + 2];
        sorted[0] = 0;
        System.arraycopy(interior, 0, sorted, 1, interior.length);
        sorted[sorted.length - 1] = half;
        List<Integer> order = new ArrayList<>(List.of(0, half));
        // Breadth-first midpoints, so each post is predicted from close neighbours.
        List<int[]> spans = new ArrayList<>(List.of(new int[] {0, sorted.length - 1}));
        while (!spans.isEmpty()) {
            List<int[]> next = new ArrayList<>();
            for (int[] s : spans) {
                if (s[1] - s[0] < 2) continue;
                int mid = (s[0] + s[1]) / 2;
                order.add(sorted[mid]);
                next.add(new int[] {s[0], mid});
                next.add(new int[] {mid, s[1]});
            }
            spans = next;
        }
        return order.stream().mapToInt(Integer::intValue).toArray();
    }

    /** The Vorbis window of a block, given the sizes of its neighbours (spec section 4.3.1). */
    static double[] window(int n, boolean prevLong, boolean nextLong) {
        double[] w = new double[n];
        boolean isLong = n == LONG;
        int center = n / 2;
        int ls, le, rs, re;
        if (isLong && !prevLong) {
            ls = n / 4 - SHORT / 4;
            le = n / 4 + SHORT / 4;
        } else {
            ls = 0;
            le = center;
        }
        if (isLong && !nextLong) {
            rs = n * 3 / 4 - SHORT / 4;
            re = n * 3 / 4 + SHORT / 4;
        } else {
            rs = center;
            re = n;
        }
        int ln = le - ls, rn = re - rs;
        for (int i = 0; i < n; i++) {
            if (i < ls) w[i] = 0;
            else if (i < le) {
                double s = Math.sin((i - ls + 0.5) / ln * Math.PI / 2);
                w[i] = Math.sin(Math.PI / 2 * s * s);
            } else if (i < rs) w[i] = 1;
            else if (i < re) {
                double s = Math.sin((i - rs + 0.5) / rn * Math.PI / 2 + Math.PI / 2);
                w[i] = Math.sin(Math.PI / 2 * s * s);
            } else w[i] = 0;
        }
        return w;
    }

    // ------------------------------------------------------------------ public entry

    /** Encodes planar PCM ({@code pcm[channel][sample]}, -1..1) to an Ogg Vorbis file. */
    public synchronized byte[] encode(float[][] pcm) {
        if (pcm.length != channels) throw new IllegalArgumentException("expected " + channels + " channels");
        newBooks();
        int length = pcm[0].length;
        List<int[]> plan = planBlocks(pcm);   // {size, center}
        List<Block> analysed = new ArrayList<>(plan.size());
        for (int b = 0; b < plan.size(); b++) {
            int n = plan.get(b)[0], center = plan.get(b)[1];
            boolean prevLong = b > 0 && plan.get(b - 1)[0] == LONG;
            boolean nextLong = b < plan.size() - 1 && plan.get(b + 1)[0] == LONG;
            Shape sh = n == LONG ? longShape : shortShape;
            double[] win = window(n, prevLong, nextLong);
            double[] frame = new double[n];
            double[][] coeffs = new double[channels][sh.half];
            int start = center - n / 2;
            for (int c = 0; c < channels; c++) {
                for (int i = 0; i < n; i++) {
                    int s = start + i;
                    frame[i] = (s >= 0 && s < length ? pcm[c][s] : 0) * win[i];
                }
                sh.mdct.forward(frame, coeffs[c]);
                for (int k = 0; k < sh.half; k++) coeffs[c][k] *= sh.mdctScale;
            }
            analysed.add(analyse(sh, prevLong, nextLong, coeffs));
        }
        // Pass 1 counts symbols, then the books are trained, then pass 2 writes.
        for (Block blk : analysed) writeAudio(new BitWriter(false), blk);
        for (Codebook book : books()) book.train();

        OggWriter ogg = new OggWriter(0x41430001);
        ogg.packet(identificationHeader(), 0);
        ogg.flush(false);
        ogg.packet(commentHeader(), 0);
        ogg.packet(setupHeader(), 0);
        ogg.flush(false);
        for (int b = 0; b < plan.size(); b++) {
            BitWriter w = new BitWriter(true);
            writeAudio(w, analysed.get(b));
            // Decoded output runs from the first block's centre (sample 0) to this block's centre.
            long granule = b == plan.size() - 1 ? length : Math.min(length, plan.get(b)[1]);
            ogg.packet(w.toBytes(), granule);
            if (b < plan.size() - 1) ogg.maybeFlush();
        }
        ogg.flush(true);
        return ogg.bytes();
    }

    /**
     * Block sizes and centres: a short block centred on sample 0, then long blocks, with runs of short ones
     * wherever a long block would reach over a sharp onset. Ends with the first block centred at or past the end.
     */
    List<int[]> planBlocks(float[][] pcm) {
        int length = pcm[0].length;
        int[] onsets = settings.shortBlocksAtOnsets() ? onsets(pcm) : new int[0];
        List<int[]> plan = new ArrayList<>();
        int c = 0, prev = SHORT;
        plan.add(new int[] {SHORT, 0});
        int oi = 0;
        while (c < length) {
            while (oi < onsets.length && onsets[oi] < c) oi++;
            // A long block next would be centred at c + prev/4 + 512 and, if a short block followed it, still
            // reach 576 samples past that. An onset inside that span would smear back across the whole block.
            int reach = c + prev / 4 + LONG / 4 + LONG / 4 + SHORT / 4;
            boolean shortNext = oi < onsets.length && onsets[oi] < reach;
            int n = shortNext ? SHORT : LONG;
            c += prev / 4 + n / 4;
            plan.add(new int[] {n, c});
            prev = n;
        }
        return plan;
    }

    /** Sample positions of sharp onsets: a 128-sample segment whose high-passed energy jumps 8 dB over the 512 before. */
    public static int[] onsets(float[][] pcm) {
        int seg = 128, length = pcm[0].length;
        int segs = length / seg;
        double[] e = new double[segs];
        for (float[] ch : pcm) {
            for (int s = 0; s < segs; s++) {
                double sum = 0;
                for (int i = s * seg; i < (s + 1) * seg; i++) {
                    double d = ch[i] - (i > 0 ? ch[i - 1] : 0);
                    sum += d * d;
                }
                e[s] += sum / seg;
            }
        }
        List<Integer> out = new ArrayList<>();
        for (int s = 1; s < segs; s++) {
            double before = 0;
            for (int j = Math.max(0, s - 4); j < s; j++) before = Math.max(before, e[j]);
            // Loud enough to matter and a clear jump.
            if (e[s] > 3e-6 && e[s] > 6 * before) out.add(s * seg);
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    private Codebook[] books() {
        return new Codebook[] {floorBook, classBook, book1, book2, book4, book8, bookCoarse};
    }

    // ------------------------------------------------------------------ analysis

    /** One block, ready to write: its shape, window flags, shared floor posts (null = silent) and the coupled, interleaved residue. */
    private record Block(Shape shape, boolean prevLong, boolean nextLong, int[] posts, int[] residue) {}

    private Block analyse(Shape sh, boolean prevLong, boolean nextLong, double[][] x) {
        int half = sh.half;
        double binHz = rate / 2.0 / half;
        // Masking estimate from the loudest channel's power, smoothed over a width that grows with frequency.
        double[] power = new double[half];
        for (int k = 0; k < half; k++) {
            double p = 0;
            for (int c = 0; c < channels; c++) p = Math.max(p, x[c][k] * x[c][k]);
            power[k] = p;
        }
        double[] prefix = new double[half + 1];
        double[] logPrefix = new double[half + 1];
        for (int k = 0; k < half; k++) {
            prefix[k + 1] = prefix[k] + power[k];
            logPrefix[k + 1] = logPrefix[k] + Math.log(power[k] + 1e-20);
        }
        // Spreading across critical bands: a loud partial hides quieter content near it, more so above it.
        double[] spread = new double[half];
        double run = 0;
        for (int k = 0; k < half; k++) {
            run = Math.max(power[k], run * sh.spreadUp[k]);
            spread[k] = run;
        }
        run = 0;
        for (int k = half - 1; k >= 0; k--) {
            run = Math.max(power[k], run * sh.spreadDown[k]);
            spread[k] = Math.max(spread[k], run);
        }
        double[] maskY = new double[half];
        double[] peakY = new double[half];
        int widthDiv = sh == longShape ? 12 : 4;
        for (int k = 0; k < half; k++) {
            int w = 1 + k / widthDiv;
            int lo = Math.max(0, k - w), hi = Math.min(half, k + w + 1);
            double env = (prefix[hi] - prefix[lo]) / (hi - lo);
            // Spectral flatness over the same window: noise masks better than a tone does.
            double geo = Math.exp((logPrefix[hi] - logPrefix[lo]) / (hi - lo));
            double flat = Math.min(1, geo / (env + 1e-20));
            // Gaussian noise gives a flatness near 0.28 for real MDCT coefficients; a lone partial near 0.
            double tonality = Math.max(0, Math.min(1, (0.25 - flat) / 0.2));
            double smr = settings.smrDb() * tonality + settings.noiseSmrDb() * (1 - tonality);
            double hz = (k + 0.5) * binHz;
            double maskDb = 10 * Math.log10(env + 1e-30) - smr + highShelf(hz);
            maskDb = Math.max(maskDb, 10 * Math.log10(spread[k] + 1e-30) - SPREAD_OFFSET_DB - settings.smrDb() + highShelf(hz));
            maskDb = Math.max(maskDb, settings.athDb() + ath(hz));
            maskY[k] = dbToY(maskDb);
            // The quantiser must reach the peak: |x| / floor <= MAX_VALUE.
            peakY[k] = dbToY(10 * Math.log10(power[k] + 1e-30) - 20 * Math.log10(MAX_VALUE - 8));
        }
        int posts = sh.postX.length;
        int[] y = new int[posts];
        for (int i = 0; i < posts; i++) {
            int xi = sh.postX[i];
            int left = xi, right = xi;
            for (int s = 0; s < posts; s++) {
                int p = sh.sortedPosts[s];
                if (sh.postX[p] == xi) {
                    left = s > 0 ? (sh.postX[sh.sortedPosts[s - 1]] + xi) / 2 : 0;
                    right = s < posts - 1 ? (sh.postX[sh.sortedPosts[s + 1]] + xi + 1) / 2 : half;
                    break;
                }
            }
            left = Math.max(0, Math.min(half - 1, left));
            right = Math.max(left + 1, Math.min(half, right));
            double min = Double.MAX_VALUE, peak = -Double.MAX_VALUE;
            for (int k = left; k < right; k++) {
                min = Math.min(min, maskY[k]);
                peak = Math.max(peak, peakY[k]);
            }
            y[i] = (int) Math.max(0, Math.min(RANGE - 1, Math.max(Math.floor(min), Math.ceil(peak))));
        }
        // The floor between posts is a line; where it dips under a loud bin the value would clip. Raise the
        // posts either side of any such bin and render again.
        double[] floor = renderFloor(sh, y);
        for (int iter = 0; iter < 6; iter++) {
            boolean raised = false;
            for (int k = 0; k < half; k++) {
                double need = peakY[k];
                double have = (Math.log(floor[k]) / -LN_DB0 * 255 + 255) / MULTIPLIER;
                if (have >= need - 0.01) continue;
                int s = 1;
                while (s < posts - 1 && sh.postX[sh.sortedPosts[s]] <= k) s++;
                int ceil = (int) Math.min(RANGE - 1, Math.ceil(need) + iter);
                int left = sh.sortedPosts[s - 1], right = sh.sortedPosts[s];
                if (y[left] < ceil) { y[left] = ceil; raised = true; }
                if (y[right] < ceil) { y[right] = ceil; raised = true; }
            }
            if (!raised) break;
            floor = renderFloor(sh, y);
        }
        int[][] q = new int[channels][half];
        boolean any = false;
        int bins = sh.residueEnd / channels;
        for (int c = 0; c < channels; c++) {
            for (int k = 0; k < bins; k++) {
                long v = Math.round(x[c][k] / floor[k]);
                int iv = (int) Math.max(-MAX_VALUE, Math.min(MAX_VALUE, v));
                q[c][k] = iv;
                if (iv != 0) any = true;
            }
        }
        if (!any) return new Block(sh, prevLong, nextLong, null, null);
        int[] residue = new int[sh.residueEnd];
        if (channels == 1) {
            System.arraycopy(q[0], 0, residue, 0, sh.residueEnd);
        } else {
            for (int k = 0; k < bins; k++) {
                int a = q[0][k], b = q[1][k];
                int mag, ang;
                if (Math.abs(a) > Math.abs(b)) {
                    mag = a;
                    ang = a > 0 ? a - b : b - a;
                } else {
                    mag = b;
                    ang = b > 0 ? a - b : b - a;
                }
                // The angle can exceed the books' range; then fall back to an uncoupled-safe clamp.
                if (Math.abs(ang) > MAX_VALUE) {
                    ang = Integer.signum(ang) * MAX_VALUE;
                }
                residue[2 * k] = mag;
                residue[2 * k + 1] = ang;
            }
        }
        return new Block(sh, prevLong, nextLong, y, residue);
    }

    /** Extra mask allowance above 8 kHz, where the ear is less sensitive to the noise. */
    private static double highShelf(double hz) {
        return hz > 8000 ? Math.min(8, (hz - 8000) / 1000) : 0;
    }

    /** A rough absolute threshold of hearing, relative to its 3 kHz minimum, in dB. */
    private static double ath(double hz) {
        double f = Math.max(hz, 20) / 1000;
        double t = 3.64 * Math.pow(f, -0.8) - 6.5 * Math.exp(-0.6 * (f - 3.3) * (f - 3.3)) + 1e-3 * Math.pow(f, 4);
        return Math.min(t + 5, 60);
    }

    private static double dbToY(double db) {
        double amp = Math.pow(10, db / 20);
        double index = 255 + Math.log(amp) * 255 / -LN_DB0;
        return index / MULTIPLIER;
    }

    /** floor1_inverse_dB_table, as a formula (the table is geometric to within its printed precision). */
    private static double inverseDb(int i) {
        return Math.exp(LN_DB0 * (255 - i) / 255.0);
    }

    // ------------------------------------------------------------------ floor 1

    /** The coded floor values for target posts; fills {@code step2} (vertex flags) if given. */
    private static int[] codeFloor(Shape sh, int[] y, boolean[] step2Out) {
        int posts = sh.postX.length;
        int[] val = new int[posts];
        boolean[] step2 = step2Out != null ? step2Out : new boolean[posts];
        step2[0] = step2[1] = true;
        for (int i = 2; i < posts; i++) {
            int lo = sh.lowNeighbor[i], hi = sh.highNeighbor[i];
            int predicted = renderPoint(sh.postX[lo], y[lo], sh.postX[hi], y[hi], sh.postX[i]);
            if (predicted == y[i]) {
                val[i] = 0;
                continue;
            }
            int headroom = Math.min(RANGE - predicted, predicted);
            int d = y[i] - predicted;
            int v;
            if (d < 0) v = d < -headroom ? headroom - d - 1 : -1 - (d << 1);
            else v = d >= headroom ? d + headroom : d << 1;
            val[i] = v;
            step2[i] = step2[lo] = step2[hi] = true;
        }
        return val;
    }

    private static double[] renderFloor(Shape sh, int[] y) {
        boolean[] step2 = new boolean[sh.postX.length];
        codeFloor(sh, y, step2);
        int[] line = new int[sh.half];
        int lx = 0, ly = y[0] * MULTIPLIER, hx = 0, hy = 0;
        for (int s = 1; s < sh.postX.length; s++) {
            int p = sh.sortedPosts[s];
            if (!step2[p]) continue;
            hy = y[p] * MULTIPLIER;
            hx = sh.postX[p];
            renderLine(lx, ly, hx, hy, line);
            lx = hx;
            ly = hy;
        }
        if (hx < sh.half) renderLine(hx, hy, sh.half, hy, line);
        double[] floor = new double[sh.half];
        for (int k = 0; k < sh.half; k++) floor[k] = inverseDb(line[k]);
        return floor;
    }

    private static int renderPoint(int x0, int y0, int x1, int y1, int x) {
        int dy = y1 - y0, adx = x1 - x0, ady = Math.abs(dy);
        int off = ady * (x - x0) / adx;
        return dy < 0 ? y0 - off : y0 + off;
    }

    private static void renderLine(int x0, int y0, int x1, int y1, int[] v) {
        int dy = y1 - y0, adx = x1 - x0, ady = Math.abs(dy);
        int base = dy / adx;
        int sy = dy < 0 ? base - 1 : base + 1;
        int x = x0, y = y0, err = 0;
        ady -= Math.abs(base) * adx;
        if (x < v.length) v[x] = y;
        for (x = x0 + 1; x < x1 && x < v.length; x++) {
            err += ady;
            if (err >= adx) {
                err -= adx;
                y += sy;
            } else y += base;
            v[x] = y;
        }
    }

    // ------------------------------------------------------------------ packets

    private void writeAudio(BitWriter w, Block blk) {
        Shape sh = blk.shape();
        boolean isLong = sh == longShape;
        w.write(0, 1);                   // audio packet
        w.write(isLong ? 1 : 0, 1);      // mode: 0 = short, 1 = long
        if (isLong) {
            w.write(blk.prevLong() ? 1 : 0, 1);
            w.write(blk.nextLong() ? 1 : 0, 1);
        }
        int[] vals = blk.posts() == null ? null : codeFloor(sh, blk.posts(), null);
        for (int c = 0; c < channels; c++) {
            if (vals == null) {
                w.write(0, 1);
                continue;
            }
            w.write(1, 1);
            w.write(blk.posts()[0], 7);
            w.write(blk.posts()[1], 7);
            for (int i = 2; i < vals.length; i++) floorBook.write(w, vals[i]);
        }
        if (vals == null) return;
        writeResidue(w, sh, blk.residue());
    }

    private void writeResidue(BitWriter w, Shape sh, int[] v) {
        int partitionSize = sh.partitionSize;
        int partitions = sh.residueEnd / partitionSize;
        int[] cls = new int[partitions];
        for (int p = 0; p < partitions; p++) {
            int max = 0;
            for (int i = p * partitionSize; i < (p + 1) * partitionSize; i++) max = Math.max(max, Math.abs(v[i]));
            cls[p] = max == 0 ? 0 : max <= 1 ? 1 : max <= 2 ? 2 : max <= 4 ? 3 : max <= 8 ? 4 : 5;
        }
        int[] digits = new int[4];
        for (int pass = 0; pass < 2; pass++) {
            for (int p = 0; p < partitions; p += CLASSWORDS) {
                if (pass == 0) {
                    int entry = 0;
                    for (int i = 0; i < CLASSWORDS; i++) entry = entry * CLASSES + cls[p + i];
                    classBook.write(w, entry);
                }
                for (int i = 0; i < CLASSWORDS; i++) {
                    int part = p + i;
                    int base = part * partitionSize;
                    Codebook book = bookFor(cls[part], pass);
                    if (book == null) continue;
                    for (int off = 0; off < partitionSize; off += book.dimensions) {
                        for (int j = 0; j < book.dimensions; j++) {
                            int value = v[base + off + j];
                            int digit;
                            if (book == bookCoarse) {
                                digit = coarse(value) + 15;
                            } else if (cls[part] == 5) {
                                digit = value - COARSE_STEP * coarse(value) - book.minimum;
                            } else {
                                digit = value - book.minimum;
                            }
                            digits[j] = digit;
                        }
                        book.write(w, book.entryForDigits(digits, 0));
                    }
                }
            }
        }
    }

    private static int coarse(int value) {
        return Math.max(-15, Math.min(15, Math.round(value / (float) COARSE_STEP)));
    }

    private Codebook bookFor(int cls, int pass) {
        return switch (cls) {
            case 1 -> pass == 0 ? book1 : null;
            case 2 -> pass == 0 ? book2 : null;
            case 3 -> pass == 0 ? book4 : null;
            case 4 -> pass == 0 ? book8 : null;
            case 5 -> pass == 0 ? bookCoarse : book8;
            default -> null;
        };
    }

    // ------------------------------------------------------------------ headers

    private byte[] identificationHeader() {
        BitWriter w = new BitWriter(true);
        w.write(1, 8);
        w.writeBytes("vorbis".getBytes(StandardCharsets.US_ASCII));
        w.write(0, 32);
        w.write(channels, 8);
        w.write(rate, 32);
        w.write(0, 32);
        w.write(channels * 64000L, 32);
        w.write(0, 32);
        w.write(Integer.numberOfTrailingZeros(SHORT), 4);
        w.write(Integer.numberOfTrailingZeros(LONG), 4);
        w.write(1, 1);
        return w.toBytes();
    }

    private static byte[] commentHeader() {
        BitWriter w = new BitWriter(true);
        w.write(3, 8);
        w.writeBytes("vorbis".getBytes(StandardCharsets.US_ASCII));
        byte[] vendor = "All Clear music tool".getBytes(StandardCharsets.UTF_8);
        w.write(vendor.length, 32);
        w.writeBytes(vendor);
        w.write(0, 32);
        w.write(1, 1);
        return w.toBytes();
    }

    private byte[] setupHeader() {
        BitWriter w = new BitWriter(true);
        w.write(5, 8);
        w.writeBytes("vorbis".getBytes(StandardCharsets.US_ASCII));
        Codebook[] books = books();
        w.write(books.length - 1, 8);
        for (Codebook b : books) b.writeHeader(w);
        w.write(0, 6);      // time count - 1
        w.write(0, 16);     // time placeholder
        Shape[] shapes = {longShape, shortShape};
        // Floors: 0 for long blocks, 1 for short (book 0 codes every post)
        w.write(shapes.length - 1, 6);
        for (Shape sh : shapes) {
            w.write(1, 16);
            int partitions = sh.postX.length - 2;
            w.write(partitions, 5);
            for (int i = 0; i < partitions; i++) w.write(0, 4);
            w.write(0, 3);      // class 0: dimension 1
            w.write(0, 2);      // no subclasses
            w.write(0 + 1, 8);  // subclass book = book 0
            w.write(MULTIPLIER - 1, 2);
            w.write(sh.rangeBits, 4);
            for (int i = 2; i < sh.postX.length; i++) w.write(sh.postX[i], sh.rangeBits);
        }
        // Residues (type 2): 0 for long blocks, 1 for short
        w.write(shapes.length - 1, 6);
        for (Shape sh : shapes) {
            w.write(2, 16);
            w.write(0, 24);
            w.write(sh.residueEnd, 24);
            w.write(sh.partitionSize - 1, 24);
            w.write(CLASSES - 1, 6);
            w.write(1, 8);      // classbook = book 1
            int[] cascade = {0, 1, 1, 1, 1, 3};
            for (int c : cascade) {
                w.write(c & 7, 3);
                w.write(0, 1);
            }
            int[][] classBooks = {{}, {2}, {3}, {4}, {5}, {6, 5}};
            for (int[] cb : classBooks) for (int b : cb) w.write(b, 8);
        }
        // Mappings: 0 = floor 0 + residue 0 (long), 1 = floor 1 + residue 1 (short)
        w.write(shapes.length - 1, 6);
        for (int m = 0; m < shapes.length; m++) {
            w.write(0, 16);
            w.write(0, 1);      // one submap
            if (channels == 2) {
                w.write(1, 1);
                w.write(0, 8);  // one coupling step
                w.write(0, 1);  // magnitude = channel 0
                w.write(1, 1);  // angle = channel 1
            } else {
                w.write(0, 1);
            }
            w.write(0, 2);
            w.write(0, 8);      // time
            w.write(m, 8);      // floor
            w.write(m, 8);      // residue
        }
        // Modes: 0 = short blocks (mapping 1), 1 = long blocks (mapping 0)
        w.write(2 - 1, 6);
        w.write(0, 1);
        w.write(0, 16);
        w.write(0, 16);
        w.write(1, 8);
        w.write(1, 1);
        w.write(0, 16);
        w.write(0, 16);
        w.write(0, 8);
        w.write(1, 1);      // framing
        return w.toBytes();
    }
}

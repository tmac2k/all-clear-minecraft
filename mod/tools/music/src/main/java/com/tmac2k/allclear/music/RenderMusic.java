package com.tmac2k.allclear.music;

import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Synth;
import com.tmac2k.allclear.music.tracks.Piece;
import com.tmac2k.allclear.music.vorbis.VorbisEncoder;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Renders the score: every piece to {@code <out>/<id>.wav} and {@code <out>/<id>.ogg}, prints level stats,
 * and packs the OGGs into the resource-only music jar.
 *
 * <pre>RenderMusic &lt;outDir&gt; &lt;jarPath&gt; [pieceId ...]</pre>
 */
public final class RenderMusic {
    private RenderMusic() {}

    /** Level and size numbers for one rendered file. */
    public record Stats(String id, double seconds, int channels, double peakDb, double gatedRmsDb, double loudnessDb, double dcOffset,
                        int clipped, double silentShare, int oggBytes) {
        double kbps() {
            return oggBytes * 8 / seconds / 1000;
        }
    }

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[0]);
        Path jar = Path.of(args[1]);
        List<String> only = List.of(args).subList(2, args.length);
        Files.createDirectories(out);
        List<Piece> pieces = new ArrayList<>(MusicCatalog.pieces());
        if (!only.isEmpty()) pieces.removeIf(p -> !only.contains(p.id()));
        Map<String, Stats> stats = new ConcurrentHashMap<>();
        Map<String, byte[]> oggs = new ConcurrentHashMap<>();
        new ForkJoinPool(Math.max(1, Math.min(6, Runtime.getRuntime().availableProcessors() / 2))).submit(() ->
                pieces.parallelStream().forEach(p -> {
                    try {
                        float[][] pcm = master(p);
                        Files.write(out.resolve(p.id() + ".wav"), Mix.wav(pcm));
                        byte[] ogg = encode(pcm);
                        Files.write(out.resolve(p.id() + ".ogg"), ogg);
                        oggs.put(p.id(), ogg);
                        stats.put(p.id(), stats(p.id(), pcm, ogg.length));
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                })).get();
        long total = 0;
        System.out.printf("%-26s %7s %3s %8s %8s %8s %8s %5s %7s %8s %6s%n", "piece", "seconds", "ch", "peak dB", "rms dB", "K dB", "dc", "clip", "silent", "kB", "kbps");
        for (Piece p : pieces) {
            Stats s = stats.get(p.id());
            total += s.oggBytes();
            System.out.printf("%-26s %7.1f %3d %8.2f %8.2f %8.2f %8.5f %5d %6.0f%% %8d %6.1f%n", s.id(), s.seconds(), s.channels(), s.peakDb(),
                    s.gatedRmsDb(), s.loudnessDb(), s.dcOffset(), s.clipped(), s.silentShare() * 100, s.oggBytes() / 1024, s.kbps());
        }
        System.out.printf("total %.2f MB%n", total / 1048576.0);
        for (Piece p : pieces) {
            double[] l = LIMITING.get(p.id());
            if (l != null) System.out.printf("limiter %-26s deepest %6.2f dB, %5.2f%% of samples past 1 dB%n", p.id(), l[0], l[1] * 100);
        }
        if (only.isEmpty()) {
            writeJar(jar, oggs);
            System.out.println("wrote " + jar + " (" + Files.size(jar) / 1024 + " kB)");
        }
    }

    /** Mastered stem groups, by group name: stems are rendered and mastered together, once. */
    private static final Map<String, float[][][]> GROUPS = new ConcurrentHashMap<>();

    /**
     * Renders and masters a piece: DC block, wobble, loop fold or fade, K-weighted loudness, limiter. A stem is
     * mastered with the rest of its group: one gain and one limiter curve worked out on their sum.
     */
    public static float[][] master(Piece p) {
        if (p.stemGroup() != null) {
            float[][][] group = GROUPS.computeIfAbsent(p.stemGroup(), RenderMusic::masterGroup);
            float[][] stem = group[p.stemIndex()];
            float[][] copy = new float[stem.length][];
            for (int c = 0; c < stem.length; c++) copy[c] = stem[c].clone();
            return p.mono() ? Mix.mono(copy) : copy;
        }
        float[][] x = prepare(p);
        Mix.gain(x, p.targetDb() - Mix.loudnessDb(x));
        double[] g = Mix.limitGain(x, -1.0);
        LIMITING.put(p.id(), share(g));
        Mix.applyGain(x, g);
        if (p.mono()) x = Mix.mono(x);
        return x;
    }

    /** Per piece: {deepest limiter gain reduction in dB, share of samples reduced by more than 1 dB}. */
    public static final Map<String, double[]> LIMITING = new ConcurrentHashMap<>();

    private static double[] share(double[] g) {
        double min = 1;
        long over = 0;
        for (double v : g) {
            min = Math.min(min, v);
            if (v < 0.891) over++;
        }
        return new double[] {20 * Math.log10(min), over / (double) g.length};
    }

    private static float[][] prepare(Piece p) {
        float[][] x = p.render();
        Mix.dcBlock(x);
        if (p.wobble() > 0) x = Mix.wobble(x, 0.3, p.wobble());
        if (p.loopSeconds() > 0) {
            x = Mix.foldLoop(x, p.loopSeconds());
        } else {
            Mix.fadeIn(x, 0.01);
            if (p.fadeOutSeconds() > 0) Mix.fadeOut(x, p.fadeOutSeconds());
        }
        return x;
    }

    private static float[][][] masterGroup(String group) {
        List<Piece> stems = new ArrayList<>(MusicCatalog.pieces().stream().filter(q -> group.equals(q.stemGroup())).toList());
        stems.sort(java.util.Comparator.comparingInt(Piece::stemIndex));
        float[][][] out = new float[stems.size()][][];
        for (int i = 0; i < stems.size(); i++) out[i] = prepare(stems.get(i));
        float[][] sum = sum(out);
        double gain = stems.get(0).targetDb() - Mix.loudnessDb(sum);
        Mix.gain(sum, gain);
        double[] g = Mix.limitGain(sum, -1.0);
        for (Piece s : stems) LIMITING.put(s.id(), share(g));
        for (float[][] s : out) {
            Mix.gain(s, gain);
            Mix.applyGain(s, g);
        }
        return out;
    }

    /** The sum of a group's stems (their full mix), in stereo; a mono stem sounds in both channels. */
    public static float[][] sum(float[][][] stems) {
        float[][] sum = new float[2][stems[0][0].length];
        for (float[][] s : stems) for (int c = 0; c < 2; c++) {
            float[] ch = s[Math.min(c, s.length - 1)];
            for (int i = 0; i < sum[c].length; i++) sum[c][i] += ch[i];
        }
        return sum;
    }

    public static byte[] encode(float[][] pcm) {
        return new VorbisEncoder(pcm.length, Synth.RATE, VorbisEncoder.Settings.DEFAULT).encode(pcm);
    }

    public static Stats stats(String id, float[][] x, int oggBytes) {
        int n = x[0].length;
        double peak = 0, sum = 0;
        int clipped = 0;
        for (float[] ch : x) {
            for (float v : ch) {
                peak = Math.max(peak, Math.abs(v));
                sum += v;
                if (Math.abs(v) >= 0.999f) clipped++;
            }
        }
        int win = Synth.samples(0.5), windows = 0, silent = 0;
        for (int s = 0; s + win <= n; s += win) {
            double p = 0;
            for (float[] ch : x) for (int i = s; i < s + win; i++) p += ch[i] * (double) ch[i];
            p /= (double) win * x.length;
            windows++;
            if (p < 1e-6) silent++;
        }
        float[][] st = x.length == 2 ? x : new float[][] {x[0], x[0]};
        return new Stats(id, n / (double) Synth.RATE, x.length, 20 * Math.log10(Math.max(peak, 1e-12)), Mix.gatedRmsDb(st), Mix.loudnessDb(st),
                sum / ((double) n * x.length), clipped, windows == 0 ? 0 : silent / (double) windows, oggBytes);
    }

    /** The resource-only mod jar: mods.toml, pack.mcmeta, sounds.json and the OGGs, with fixed timestamps. */
    public static void writeJar(Path jar, Map<String, byte[]> oggs) throws IOException {
        Files.createDirectories(jar.toAbsolutePath().getParent());
        Map<String, byte[]> files = new TreeMap<>();
        files.put("META-INF/neoforge.mods.toml", MusicCatalog.modsToml().getBytes(StandardCharsets.UTF_8));
        files.put("pack.mcmeta", "{\"pack\": {\"description\": \"All Clear music\", \"pack_format\": 34}}\n".getBytes(StandardCharsets.UTF_8));
        String ns = "assets/" + MusicCatalog.NAMESPACE + "/";
        files.put(ns + "sounds.json", MusicCatalog.soundsJson().getBytes(StandardCharsets.UTF_8));
        for (var e : oggs.entrySet()) files.put(ns + "sounds/music/" + e.getKey() + ".ogg", e.getValue());
        try (OutputStream os = Files.newOutputStream(jar); ZipOutputStream zip = new ZipOutputStream(os)) {
            for (var e : files.entrySet()) {
                ZipEntry entry = new ZipEntry(e.getKey());
                entry.setTime(1_764_806_400_000L);   // 2025-12-04: fixed, so the jar is reproducible
                if (e.getKey().endsWith(".ogg")) {
                    entry.setMethod(ZipEntry.STORED);
                    entry.setSize(e.getValue().length);
                    java.util.zip.CRC32 crc = new java.util.zip.CRC32();
                    crc.update(e.getValue());
                    entry.setCrc(crc.getValue());
                }
                zip.putNextEntry(entry);
                zip.write(e.getValue());
                zip.closeEntry();
            }
        }
    }
}

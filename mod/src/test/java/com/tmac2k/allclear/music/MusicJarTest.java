package com.tmac2k.allclear.music;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tmac2k.allclear.client.MusicTracks;
import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Synth;
import com.tmac2k.allclear.music.tracks.Piece;
import com.tmac2k.allclear.story.MusicContext;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The rendered music jar (mod/music/allclear_music-1.0.0.jar, copied into the mod jar): its sounds.json covers every music context, every
 * file it names is there and streamed, and every OGG opens in stb_vorbis and in JOrbis (the decoder the game streams
 * music through) with the right shape and decodes close
 * to a fresh render of its piece (so the jar is in step with the tool, and the encoder's output is sound).
 */
class MusicJarTest {
    static final Path JAR = Path.of("music/allclear_music-" + MusicCatalog.MOD_VERSION + ".jar");
    static final String NS = "assets/" + MusicCatalog.NAMESPACE + "/";
    static final long BUDGET = 25L * 1024 * 1024;

    static Map<String, byte[]> files = new HashMap<>();
    static JsonObject sounds;

    @BeforeAll
    static void readJar() throws IOException {
        assertTrue(Files.exists(JAR), "music jar missing: run ./gradlew renderMusic");
        try (ZipFile zip = new ZipFile(JAR.toFile())) {
            zip.stream().forEach(e -> {
                try {
                    files.put(e.getName(), zip.getInputStream(e).readAllBytes());
                } catch (IOException ex) {
                    throw new RuntimeException(ex);
                }
            });
        }
        sounds = JsonParser.parseString(new String(files.get(NS + "sounds.json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void jarIsAResourceOnlyMod() {
        String toml = new String(files.get("META-INF/neoforge.mods.toml"), StandardCharsets.UTF_8);
        assertTrue(toml.contains("lowcodefml") && toml.contains("modId=\"" + MusicCatalog.NAMESPACE + "\""), toml);
        assertTrue(files.keySet().stream().noneMatch(n -> n.endsWith(".class")), "no code in the music jar");
        assertTrue(files.containsKey("pack.mcmeta"));
    }

    @Test
    void everyContextHasAnEventInTheJar() {
        for (MusicContext c : MusicContext.values()) {
            MusicTracks.Track t = MusicTracks.get(c);
            if (c.vanillaMusic() || c.silent()) {
                assertTrue(t == null, c + " is vanilla or silence and has no track");
                continue;
            }
            assertNotNull(t, c + " has no track");
            assertTrue(sounds.has(t.event()), c + ": " + t.event() + " is not in the jar's sounds.json");
            if (c.score()) assertEquals(0, t.minDelay(), c + " is a score: no delay");
            else assertTrue(t.minDelay() > 0 && t.maxDelay() >= t.minDelay(), c + " delays");
        }
        assertEquals(MusicCatalog.events().keySet(), MusicTracks.events(), "the tool's events and the mod's are the same set");
        for (MusicContext c : MusicContext.values()) for (String layer : MusicTracks.extraLayers(c)) assertTrue(sounds.has(layer), layer);
    }

    @Test
    void everyNamedFileExistsAndStreams() {
        Set<String> named = new HashSet<>();
        for (var e : sounds.entrySet()) {
            for (JsonElement s : e.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                JsonObject o = s.getAsJsonObject();
                String name = o.get("name").getAsString();
                if (o.has("type") && o.get("type").getAsString().equals("event")) {
                    assertEquals("minecraft:music.game", name, "only vanilla's game music joins our pools");
                    continue;
                }
                assertTrue(o.has("stream") && o.get("stream").getAsBoolean(), name + " must stream");
                double volume = o.get("volume").getAsDouble();
                assertEquals(MusicCatalog.volume(e.getKey()), volume, 1e-9, e.getKey() + " volume");
                if (o.has("pitch")) {
                    double pitch = o.get("pitch").getAsDouble();
                    // OpenAL clamps pitch to 0.5-2; a fourth either way keeps every mode on A, D and E.
                    assertTrue(Math.abs(pitch - 0.749) < 1e-9 || Math.abs(pitch - 1.335) < 1e-9, e.getKey() + " pitch " + pitch);
                }
                assertTrue(name.startsWith(MusicCatalog.NAMESPACE + ":music/"), name);
                String path = NS + "sounds/" + name.substring(name.indexOf(':') + 1) + ".ogg";
                assertTrue(files.containsKey(path), "missing " + path);
                named.add(path);
            }
        }
        long oggs = files.keySet().stream().filter(n -> n.endsWith(".ogg")).count();
        assertEquals(oggs, named.size(), "every OGG in the jar is used");
        long size = files.values().stream().mapToLong(b -> b.length).sum();
        assertTrue(size < BUDGET, "music is " + size / 1048576 + " MB, over budget");
    }

    /** Renders every piece (in parallel), checks its levels, and compares it with the jar's decoded OGG. */
    @Test
    void everyFileDecodesCloseToItsSource() throws Exception {
        List<Piece> pieces = MusicCatalog.pieces();
        Map<String, String> problems = new ConcurrentHashMap<>();
        new java.util.concurrent.ForkJoinPool(4).submit(() -> pieces.parallelStream().forEach(p -> {
            try {
                check(p);
            } catch (Throwable t) {
                problems.put(p.id(), String.valueOf(t.getMessage()));
            }
        })).get();
        assertTrue(problems.isEmpty(), problems.toString());
    }

    private static void check(Piece p) {
        float[][] src = RenderMusic.master(p);
        byte[] ogg = files.get(NS + "sounds/music/" + p.id() + ".ogg");
        assertNotNull(ogg, p.id() + " not in the jar");
        StbDecode.Decoded d = StbDecode.decode(ogg);
        assertEquals(src.length, d.channels(), p.id() + " channels");
        assertEquals(Synth.RATE, d.rate(), p.id() + " rate");
        assertEquals(src[0].length, d.lengthInSamples(), p.id() + " length");
        if (p.loopSeconds() > 0) assertEquals(Synth.samples(p.loopSeconds()), src[0].length, p.id() + " loops on whole bars");
        for (int c = 0; c < src.length; c++) {
            double snr = StbDecode.snrDb(src[c], d.pcm()[c]);
            System.out.printf("%s channel %d: SNR %.1f dB%n", p.id(), c, snr);
            assertTrue(snr > 15, p.id() + " channel " + c + " SNR " + snr);
        }
        jorbis(p, src, ogg);
        float[][] st = src.length == 2 ? src : new float[][] {src[0], src[0]};
        assertTrue(Mix.peakDb(st) <= -0.99, p.id() + " peak " + Mix.peakDb(st));
        // Stems are normalised as a group (see stemsSumToTheFullMix); everything else on its own.
        if (p.stemGroup() == null) assertTrue(Math.abs(Mix.loudnessDb(st) - p.targetDb()) < 1, p.id() + " loudness " + Mix.loudnessDb(st));
        double dc = 0;
        for (float v : st[0]) dc += v;
        assertTrue(Math.abs(dc / st[0].length) < 1e-3, p.id() + " DC offset");
    }

    /**
     * The game's decoder: Minecraft 1.21.1 streams music through JOrbis, not stb_vorbis. Every file must open, decode
     * to exactly its length (trimmed by the last page's granule, as JOrbisAudioStream does) and match its source;
     * a loop must also meet itself cleanly: its first and last 50 ms decode as well as the rest, and the jump
     * from the last sample back to the first is no bigger than in the source.
     */
    private static void jorbis(Piece p, float[][] src, byte[] ogg) {
        StbDecode.Decoded j = JOrbisDecode.decode(ogg);
        assertEquals(src.length, j.channels(), p.id() + " JOrbis channels");
        assertEquals(Synth.RATE, j.rate(), p.id() + " JOrbis rate");
        assertEquals(src[0].length, j.pcm()[0].length, p.id() + " JOrbis length");
        for (int c = 0; c < src.length; c++) {
            double snr = StbDecode.snrDb(src[c], j.pcm()[c]);
            System.out.printf("%s channel %d: JOrbis SNR %.1f dB%n", p.id(), c, snr);
            assertTrue(snr > 15, p.id() + " channel " + c + " JOrbis SNR " + snr);
        }
        if (p.loopSeconds() <= 0) return;
        int n = src[0].length, edge = Synth.samples(0.05);
        for (int c = 0; c < src.length; c++) {
            float[] s = src[c], d = j.pcm()[c];
            // Error at each end against the file's own level (a stem can be near-silent at a seam).
            double level = 0;
            for (float v : s) level += v * (double) v;
            level /= n;
            double head = seamDb(s, d, 0, edge, level), tail = seamDb(s, d, n - edge, n, level);
            double jump = Math.abs(d[n - 1] - d[0]), srcJump = Math.abs(s[n - 1] - s[0]);
            System.out.printf("%s channel %d: loop seam head %.1f dB, tail %.1f dB, jump %.4f (source %.4f)%n", p.id(), c, head, tail, jump, srcJump);
            assertTrue(head > 20 && tail > 20, p.id() + " seam decodes badly: head " + head + " tail " + tail);
            assertTrue(jump <= srcJump + 0.02, p.id() + " seam jump " + jump + " vs source " + srcJump);
        }
    }

    private static double seamDb(float[] s, float[] d, int from, int to, double level) {
        double e = 0;
        for (int i = from; i < to; i++) {
            double x = d[i] - s[i];
            e += x * x;
        }
        return 10 * Math.log10(level / Math.max(e / (to - from), 1e-30));
    }

    /** The STEWARD stems are one score: the same length, and together at the fight's loudness. */
    @Test
    void stemsSumToTheFullMix() {
        List<Piece> stems = MusicCatalog.pieces().stream().filter(p -> "directive".equals(p.stemGroup()))
                .sorted(java.util.Comparator.comparingInt(Piece::stemIndex)).toList();
        assertEquals(3, stems.size());
        float[][][] x = new float[3][][];
        for (int i = 0; i < 3; i++) x[i] = RenderMusic.master(stems.get(i));
        for (float[][] s : x) assertEquals(x[0][0].length, s[0].length, "stems loop together");
        float[][] sum = RenderMusic.sum(x);
        assertTrue(Math.abs(Mix.loudnessDb(sum) - stems.get(0).targetDb()) < 1, "full mix loudness " + Mix.loudnessDb(sum));
        assertTrue(Mix.peakDb(sum) <= -0.99, "full mix peak " + Mix.peakDb(sum));
        // Phase I alone is not lost under the rest.
        assertTrue(Mix.loudnessDb(x[0]) > Mix.loudnessDb(sum) - 6, "stem 1 " + Mix.loudnessDb(x[0]));
    }

    @Test
    void renderIsDeterministic() {
        Piece a = MusicCatalog.pieces().stream().filter(p -> p.id().equals("too_late")).findFirst().orElseThrow();
        Piece b = MusicCatalog.pieces().stream().filter(p -> p.id().equals("too_late")).findFirst().orElseThrow();
        float[][] x = RenderMusic.master(a), y = RenderMusic.master(b);
        for (int c = 0; c < x.length; c++) assertArrayEquals(x[c], y[c]);
    }
}

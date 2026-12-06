package com.tmac2k.allclear.music;

import com.tmac2k.allclear.music.synth.Mix;
import com.tmac2k.allclear.music.synth.Synth;
import com.tmac2k.allclear.music.tracks.Trailer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Renders the trailer cue, which is not part of the game's score and never goes in the mod jar:
 * {@code <out>/trailer.wav}, {@code <out>/trailer_cues.txt} (the sync points for the edit) and
 * {@code <out>/trailer_loudness.png} (loudness over time with the cues marked, to check the arc at a glance).
 *
 * <pre>RenderTrailer &lt;outDir&gt;</pre>
 */
public final class RenderTrailer {
    private RenderTrailer() {}

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        Trailer piece = new Trailer();
        float[][] pcm = RenderMusic.master(piece);
        Files.write(out.resolve("trailer.wav"), Mix.wav(pcm));

        StringBuilder cues = new StringBuilder("# All Clear trailer cue: 120 bpm, 4/4, a bar = 2.000 s, a beat = 0.500 s\n# seconds  bar.beat  what\n");
        for (Trailer.Cue c : Trailer.cues()) {
            double beats = c.seconds() * 2;
            int bar = (int) Math.floor(beats / 4 + 1e-9);
            cues.append(String.format("%8.3f  %3d.%-4s  %s%n", c.seconds(), bar + 1, fmtBeat(beats - bar * 4 + 1), c.label()));
        }
        Files.writeString(out.resolve("trailer_cues.txt"), cues, StandardCharsets.UTF_8);

        RenderMusic.Stats s = RenderMusic.stats(piece.id(), pcm, 0);
        double[] lim = RenderMusic.LIMITING.get(piece.id());
        System.out.printf("trailer: %.1f s, peak %.2f dB, K-loudness %.2f dB, clipped %d, limiter deepest %.2f dB (%.2f%% of samples past 1 dB)%n",
                s.seconds(), s.peakDb(), s.loudnessDb(), s.clipped(), lim[0], lim[1] * 100);
        double[] perSecond = loudnessPerSecond(pcm);
        StringBuilder line = new StringBuilder("loudness per 2 s (bar):");
        for (int i = 0; i + 1 < perSecond.length; i += 2) line.append(String.format(" %d:%.0f", i, Math.max(perSecond[i], perSecond[i + 1])));
        System.out.println(line);
        graph(perSecond, out.resolve("trailer_loudness.png"));
        System.out.println("wrote " + out.resolve("trailer.wav"));
    }

    private static String fmtBeat(double b) {
        return Math.abs(b - Math.rint(b)) < 1e-9 ? String.valueOf((long) Math.rint(b)) : String.format("%.2f", b);
    }

    /** K-weighted RMS in dB over each second (a 400 ms window centred on it, like the meters). */
    private static double[] loudnessPerSecond(float[][] pcm) {
        float[][] k = Mix.kWeight(pcm.length == 2 ? pcm : new float[][] {pcm[0], pcm[0]});
        int n = k[0].length, secs = n / Synth.RATE, win = Synth.samples(0.4);
        double[] out = new double[secs];
        for (int s = 0; s < secs; s++) {
            double best = 0;
            for (int start = s * Synth.RATE; start + win <= Math.min(n, (s + 1) * Synth.RATE + win / 2); start += win / 4) {
                double p = 0;
                for (int c = 0; c < 2; c++) for (int i = start; i < start + win; i++) p += k[c][i] * (double) k[c][i];
                best = Math.max(best, p / (2.0 * win));
            }
            out[s] = 10 * Math.log10(Math.max(best, 1e-12));
        }
        return out;
    }

    private static void graph(double[] db, Path png) throws Exception {
        int w = 1400, h = 420, left = 50, right = 20, top = 20, bottom = 40;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(18, 20, 26));
        g.fillRect(0, 0, w, h);
        double total = db.length, lo = -50, hi = 0;
        java.util.function.DoubleUnaryOperator x = t -> left + t / total * (w - left - right);
        java.util.function.DoubleUnaryOperator y = d -> top + (hi - Math.max(lo, Math.min(hi, d))) / (hi - lo) * (h - top - bottom);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        g.setColor(new Color(60, 64, 76));
        for (int d = -50; d <= 0; d += 10) {
            g.drawLine(left, (int) y.applyAsDouble(d), w - right, (int) y.applyAsDouble(d));
            g.drawString(d + " dB", 5, (int) y.applyAsDouble(d) + 4);
        }
        for (int t = 0; t <= total; t += 10) g.drawString(t + "s", (int) x.applyAsDouble(t) - 8, h - 22);
        g.setColor(new Color(230, 170, 60));
        for (Trailer.Cue c : Trailer.cues()) g.drawLine((int) x.applyAsDouble(c.seconds()), top, (int) x.applyAsDouble(c.seconds()), h - bottom);
        g.setColor(new Color(110, 200, 255));
        g.setStroke(new BasicStroke(2f));
        for (int i = 1; i < db.length; i++)
            g.drawLine((int) x.applyAsDouble(i - 0.5), (int) y.applyAsDouble(db[i - 1]), (int) x.applyAsDouble(i + 0.5), (int) y.applyAsDouble(db[i]));
        g.setColor(Color.WHITE);
        g.drawString("All Clear trailer cue: K-weighted loudness per second; orange = sync points (trailer_cues.txt)", left, h - 6);
        g.dispose();
        ImageIO.write(img, "png", png.toFile());
    }
}

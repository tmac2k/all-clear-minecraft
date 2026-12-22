// All Clear loading screen builder.
//
// Builds every runtime file of the custom loading screens from loading-screen/source/ and
// loading-screen/shaders/: the layer images, the early-window radar animation (APNG), the progress
// bar textures, the status and indicator images, the Drippy options and the FancyMenu layout.
// Run from the repository root with Java 21 (no other tools):
//
//     java loading-screen/BuildLoadingScreen.java
//
// Everything it writes is generated. Change the constants below and re-run instead of editing the
// outputs by hand. See loading-screen/README.md.

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

public class BuildLoadingScreen {

    // ------------------------------------------------------------------------------------------
    // Artwork geometry, in pixels of the 1672x941 source image (y down). Measured on the artwork.
    // ------------------------------------------------------------------------------------------
    static final int SW = 1672, SH = 941;
    static final double GX = 832, GY = 417, GR = 175;          // globe centre and radius
    static final double RING_INNER = 186, RING_OUTER = 272;    // radar ring zone around the globe
    static final int TX = 380, TY = 25, TW = 940, TH = 180;    // title box (incl. its glitch streaks)
    static final int WX = 268, WY = 334, WW = 1136, WH = 152;  // waveform element box
    static final int WAVE_Y0 = 342, WAVE_Y1 = 480;             // waveform rows in the artwork
    static final int[][] WAVE_X = {{285, 656}, {1008, 1398}};  // waveform columns (left, right)

    // ------------------------------------------------------------------------------------------
    // Loading-information layout, in fractions of the artwork rectangle (0..1).
    // ------------------------------------------------------------------------------------------
    static final double STATUS_Y = 0.688;   // fictional status line (top)
    static final double LAMPS_Y  = 0.727;   // signal/authentication indicators (top)
    static final double BAR_X    = 0.130;   // progress bar left
    static final double BAR_W    = 0.740;   // progress bar width
    static final double BAR_Y    = 0.770;   // progress bar top
    static final double BAR_H    = 0.0204;  // progress bar height (22 px at 1080p)
    static final double PCT_Y    = 0.740;   // percentage readout (top), right-aligned to the bar
    static final double LOG_Y    = 0.812;   // genuine NeoForge messages (top)
    static final double LOG_H    = 0.115;
    static final double FOOT_Y   = 0.945;   // Minecraft / NeoForge / mod count line
    static final int DESIGN_W = 1920;       // images below are drawn for an artwork 1920 px wide

    // Stage B progress thresholds (percent of Minecraft's resource load, as Drippy reports it).
    // Stage A (the NeoForge early window) is INITIALIZING PILGRIM SYSTEMS.
    static final String[] STATUS = {
            "INITIALIZING PILGRIM SYSTEMS",      // 0: below PHASE_AT[1]
            "SEARCHING FOR EARTH",               // 1
            "ACQUIRING SIGNAL",                  // 2
            "DECODING KEYSTONE TRANSMISSION",    // 3
            "AUTHENTICATING RECALL",             // 4
            "ESTABLISHING CONNECTION",           // 5: from PHASE_AT[5] until the load has finished
            "ALL CLEAR — SIGNAL CONFIRMED", // 6: the load has finished (bridge mod)
    };
    static final int[] PHASE_AT = {0, 8, 25, 50, 75, 95};
    // Indicator lamps: label and the phase from which each is lit (6 = load finished).
    static final String[] LAMPS = {"SYS", "EARTH", "SIGNAL", "KEYSTONE", "AUTH", "LINK"};
    static final int[] LAMP_PHASE = {0, 1, 2, 3, 4, 6};

    // ------------------------------------------------------------------------------------------
    // Palette (ARGB). Same identity as the title screen.
    // ------------------------------------------------------------------------------------------
    static final int ORANGE    = 0xFFE87524; // Pilgrim orange
    static final int SIGNAL    = 0xFFFF9B35; // signal orange
    static final int AMBER     = 0xFFFFBB65; // bright amber
    static final int EMISSIVE  = 0xFFFFD18A; // emissive highlight
    static final int IND_BLACK = 0xFF101315; // industrial black
    static final int CHARCOAL  = 0xFF1C2022; // dark charcoal
    static final int GREY      = 0xFF53595D; // secondary grey
    static final int TEXT      = 0xFFE8E2D8; // primary text
    static final int MUTED     = 0xFF8D9497; // muted text
    static final int BG_FILL   = 0xFF0A0B0C; // behind everything (title screen uses the same)

    // ------------------------------------------------------------------------------------------
    // NeoForge early window (Drippy Early Loading Module). Its layout works in pixels of the early
    // window's starting size (fml.toml earlyWindowWidth/Height, 854x480 by default) and scales them
    // with min(width/854, height/480). The background is drawn to cover the window.
    // ------------------------------------------------------------------------------------------
    static final int EW = 854, EH = 480;
    static final int RADAR_PX = 400;           // radar animation frame size (square)
    static final double RADAR_ART = 540;       // ...covering this many artwork pixels
    static final int RADAR_FRAMES = 40;        // 4 s loop at 10 fps
    static final int RADAR_FPS = 10;

    static final String ASSET_DIR = "pack/config/fancymenu/assets/allclear/loading";
    static final String LOCAL = "[source:local]/config/fancymenu/assets/allclear/loading/";
    static final String EARLY = "/config/fancymenu/assets/allclear/loading/early/";
    static final String STATIC_SWITCH = "config/allclear-loading-static";   // see README: reduced motion

    static Path root;

    public static void main(String[] args) throws Exception {
        root = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path source = root.resolve("loading-screen/source/ALL-CLEAR-loading-screen.png");
        if (!Files.exists(source)) throw new IllegalStateException("Run from the repository root. Missing " + source);
        Path out = root.resolve(ASSET_DIR);
        Files.createDirectories(out.resolve("early"));

        BufferedImage original = ImageIO.read(source.toFile());
        if (original.getWidth() != SW || original.getHeight() != SH)
            throw new IllegalStateException("Expected a " + SW + "x" + SH + " source, got " + original.getWidth() + "x" + original.getHeight());
        float[][] src = toFloat(original);
        System.out.println("Source " + SW + "x" + SH);

        // ---- Layer separation ---------------------------------------------------------------
        float[] mTitle = feather(dilate(emissive(src, TX, TY, TX + TW, TY + TH, 60, 28), 6), 3);
        float[] mWave = new float[SW * SH];
        for (int[] xr : WAVE_X) max(mWave, emissive(src, xr[0], WAVE_Y0, xr[1], WAVE_Y1, 50, 20));
        mWave = feather(dilate(mWave, 5), 3);
        float[] mGlobe = disc(GX, GY, 0, RING_OUTER, 4);
        float[] mRings = disc(GX, GY, RING_INNER, RING_OUTER, 4);

        float[] mClean = mGlobe.clone(); max(mClean, mTitle); max(mClean, mWave);
        float[][] clean = grain(inpaint(src, mClean), mClean, 2.5f, 11);
        float[][] early = grain(inpaint(src, mRings), mRings, 2.5f, 12);
        float[][] noWave = grain(inpaint(src, mWave), mWave, 2.5f, 13);

        // Title as light: what the title adds to the clean background. Drawn back additively.
        float[][] title = new float[3][TW * TH];
        for (int y = 0; y < TH; y++) for (int x = 0; x < TW; x++)
            for (int c = 0; c < 3; c++) {
                int i = (TY + y) * SW + TX + x;
                title[c][y * TW + x] = Math.max(0, src[c][i] - clean[c][i]);
            }

        writeJpeg(fromFloat(artAt(src, 1920), 1920, 1080), out.resolve("art-1920.jpg"), 0.93f);
        writeJpeg(fromFloat(artAt(noWave, 1920), 1920, 1080), out.resolve("art-nowave-1920.jpg"), 0.93f);
        writeJpeg(fromFloat(artAt(clean, 2560), 2560, 1440), out.resolve("clean-2560.jpg"), 0.92f);
        writePng(fromFloat(title, TW, TH), out.resolve("title-emissive.png"));
        writeJpeg(buildBackdrop(artAt(src, 1280), 1280, 720), out.resolve("backdrop.jpg"), 0.90f);
        // 32:9 with dark edge extensions: the early window cover-fits its background but fits the radar, so on
        // wide windows a plain 16:9 image would crop the title and outgrow the radar. 16:9 windows are unchanged.
        writePng(buildBackdrop(artAt(early, 1920), 1920, 1080, 960, 0), out.resolve("early/background.png"));
        writePng(landMask(root.resolve("loading-screen/source/ne_110m_land.geojson"), 96, 48), out.resolve("landmask-96x48.png"));

        // ---- Early window: radar animation and bar --------------------------------------------
        writeRadarApng(out.resolve("early/radar.png"));
        BufferedImage[] earlyBar = earlyBar();
        writePng(earlyBar[0], out.resolve("early/bar-background.png"));
        writePng(earlyBar[1], out.resolve("early/bar-progress.png"));
        writePng(text("PILGRIM COMMS // KEYSTONE UPLINK", 2, 0xFFB86A2C, 0, 0, 2), out.resolve("early/watermark.png"));

        // ---- Stage B: bar, status lines, indicator lamps ---------------------------------------
        int barW = (int) Math.round(DESIGN_W * BAR_W), barH = (int) Math.round(DESIGN_W * 9 / 16.0 * BAR_H);
        writePng(barFrame(barW, barH, 1), out.resolve("bar-frame.png"));
        writePng(barFill(barW, barH, 1, 60), out.resolve("bar-fill.png"));
        for (int i = 0; i < STATUS.length; i++)
            writePng(status(STATUS[i], i == STATUS.length - 1), out.resolve("status-" + i + ".png"));
        for (String l : LAMPS) {
            writePng(lamp(l, true), out.resolve("lamp-" + l.toLowerCase(Locale.ROOT) + "-on.png"));
            writePng(lamp(l, false), out.resolve("lamp-" + l.toLowerCase(Locale.ROOT) + "-off.png"));
        }

        // ---- Configuration -------------------------------------------------------------------
        writeText(root.resolve("pack/config/fancymenu/customization/allclear_loading_screen.txt"), layout(out));
        writeText(root.resolve("pack/config/drippyloadingscreen/options.txt"), drippyOptions(earlyBar[0]));
        System.out.println("Done.");
    }

    // ==========================================================================================
    // Image helpers (shared approach with title-screen/BuildTitleScreen.java)
    // ==========================================================================================

    static float[][] toFloat(BufferedImage im) {
        int w = im.getWidth(), h = im.getHeight();
        float[][] c = new float[3][w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = im.getRGB(x, y);
            c[0][y * w + x] = (p >> 16) & 255; c[1][y * w + x] = (p >> 8) & 255; c[2][y * w + x] = p & 255;
        }
        return c;
    }

    static BufferedImage fromFloat(float[][] c, int w, int h) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x;
            im.setRGB(x, y, (clamp(c[0][i]) << 16) | (clamp(c[1][i]) << 8) | clamp(c[2][i]));
        }
        return im;
    }

    static int clamp(float v) { return Math.max(0, Math.min(255, Math.round(v))); }
    static int clamp(double v) { return Math.max(0, Math.min(255, (int) Math.round(v))); }

    /** The artwork resampled to exactly targetW x targetW*9/16, keeping its proportions (centre crop under 1px). */
    static float[][] artAt(float[][] src, int targetW) {
        int targetH = targetW * 9 / 16;
        int scaledH = (int) Math.round((double) SH * targetW / SW);
        float[][] scaled = lanczos(src, SW, SH, targetW, scaledH);
        int top = (scaledH - targetH) / 2;
        float[][] out = new float[3][targetW * targetH];
        for (int ch = 0; ch < 3; ch++) System.arraycopy(scaled[ch], top * targetW, out[ch], 0, targetW * targetH);
        return out;
    }

    static float[][] lanczos(float[][] src, int sw, int sh, int dw, int dh) {
        float[][] tmp = new float[src.length][dw * sh];
        resample1d(src, sw, sh, dw, true, tmp);
        float[][] out = new float[src.length][dw * dh];
        resample1d(tmp, dw, sh, dh, false, out);
        return out;
    }

    static void resample1d(float[][] in, int w, int h, int newLen, boolean horizontal, float[][] out) {
        int oldLen = horizontal ? w : h;
        double scale = (double) newLen / oldLen;
        double support = 3.0 * Math.max(1.0, 1.0 / scale);
        double filterScale = Math.min(1.0, scale);
        int lines = horizontal ? h : w;
        int outW = horizontal ? newLen : w;
        for (int o = 0; o < newLen; o++) {
            double center = (o + 0.5) / scale - 0.5;
            int lo = (int) Math.floor(center - support), hi = (int) Math.ceil(center + support);
            double[] wts = new double[hi - lo + 1];
            double sum = 0;
            for (int i = lo; i <= hi; i++) { double v = lanczos3((i - center) * filterScale); wts[i - lo] = v; sum += v; }
            for (int k = 0; k < wts.length; k++) wts[k] /= sum;
            for (int line = 0; line < lines; line++) {
                for (int ch = 0; ch < in.length; ch++) {
                    double acc = 0;
                    for (int i = lo; i <= hi; i++) {
                        int ii = Math.max(0, Math.min(oldLen - 1, i));
                        acc += in[ch][horizontal ? line * w + ii : ii * w + line] * wts[i - lo];
                    }
                    out[ch][horizontal ? line * outW + o : o * outW + line] = (float) acc;
                }
            }
        }
    }

    static double lanczos3(double x) {
        x = Math.abs(x);
        if (x < 1e-8) return 1;
        if (x >= 3) return 0;
        double px = Math.PI * x;
        return 3 * Math.sin(px) * Math.sin(px / 3) / (px * px);
    }

    /** Backdrop for screens that are not 16:9: edge pixels stretched outward, blurred, faded to BG_FILL. */
    static BufferedImage buildBackdrop(float[][] art, int aw, int ah) { return buildBackdrop(art, aw, ah, aw / 2, ah / 4); }

    static BufferedImage buildBackdrop(float[][] art, int aw, int ah, int mx, int my) {
        int cw = aw + 2 * mx, chh = ah + 2 * my;
        float[][] mirror = new float[3][cw * chh];
        for (int y = 0; y < chh; y++) for (int x = 0; x < cw; x++) {
            int ax = Math.max(0, Math.min(aw - 1, x - mx)), ay = Math.max(0, Math.min(ah - 1, y - my));
            for (int c = 0; c < 3; c++) mirror[c][y * cw + x] = art[c][ay * aw + ax];
        }
        float[][] soft = boxBlur(mirror, cw, chh, 4, 3);
        float[][] heavy = boxBlur(mirror, cw, chh, 18, 3);
        float[] bg = {(BG_FILL >> 16) & 255, (BG_FILL >> 8) & 255, BG_FILL & 255};
        float[][] out = new float[3][cw * chh];
        for (int y = 0; y < chh; y++) for (int x = 0; x < cw; x++) {
            int i = y * cw + x;
            double dx = mx == 0 ? 0 : Math.max(0, Math.max(mx - x, x - (mx + aw - 1))) / (double) mx;
            double dy = my == 0 ? 0 : Math.max(0, Math.max(my - y, y - (my + ah - 1))) / (double) my;
            double n = Math.max(dx, dy);
            double tSoft = smooth(0.0, 0.03, n), tHeavy = smooth(0.02, 0.25, n);
            double dark = 1.0 - 0.35 * smooth(0.0, 0.20, n), fade = smooth(0.15, 0.95, n);
            for (int c = 0; c < 3; c++) {
                double v = mirror[c][i];
                v = v + (soft[c][i] - v) * tSoft;
                v = v + (heavy[c][i] - v) * tHeavy;
                v *= dark;
                out[c][i] = (float) (v + (bg[c] - v) * fade);
            }
        }
        return fromFloat(out, cw, chh);
    }

    static int reflect(int i, int n) {
        while (i < 0 || i >= n) i = i < 0 ? -i - 1 : 2 * n - i - 1;
        return i;
    }

    static double smooth(double e0, double e1, double x) {
        double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

    static float[][] boxBlur(float[][] in, int w, int h, int r, int passes) {
        float[][] a = new float[in.length][];
        for (int c = 0; c < in.length; c++) a[c] = in[c].clone();
        float[] line = new float[Math.max(w, h)];
        for (int p = 0; p < passes; p++) for (float[] d : a) {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) line[x] = d[y * w + x];
                double s = 0;
                for (int k = -r; k <= r; k++) s += line[reflect(k, w)];
                for (int x = 0; x < w; x++) {
                    d[y * w + x] = (float) (s / (2 * r + 1));
                    s += line[reflect(x + r + 1, w)] - line[reflect(x - r, w)];
                }
            }
            for (int x = 0; x < w; x++) {
                for (int y = 0; y < h; y++) line[y] = d[y * w + x];
                double s = 0;
                for (int k = -r; k <= r; k++) s += line[reflect(k, h)];
                for (int y = 0; y < h; y++) {
                    d[y * w + x] = (float) (s / (2 * r + 1));
                    s += line[reflect(y + r + 1, h)] - line[reflect(y - r, h)];
                }
            }
        }
        return a;
    }

    static void writeJpeg(BufferedImage im, Path out, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ImageWriteParam p = writer.getDefaultWriteParam();
        p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        p.setCompressionQuality(quality);
        Files.createDirectories(out.getParent());
        Files.deleteIfExists(out);
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out.toFile())) {
            writer.setOutput(ios);
            writer.write(null, new IIOImage(im, null, null), p);
        } finally { writer.dispose(); }
        report(out, im.getWidth() + "x" + im.getHeight());
    }

    static void writePng(BufferedImage im, Path out) throws IOException {
        Files.createDirectories(out.getParent());
        ImageIO.write(im, "png", out.toFile());
        report(out, im.getWidth() + "x" + im.getHeight());
    }

    static void writeText(Path p, String s) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, s.replace("\r\n", "\n"), StandardCharsets.UTF_8);
        report(p, "");
    }

    static void report(Path p, String info) throws IOException {
        System.out.printf("  %-78s %10s %6d KB%n", root.relativize(p).toString().replace('\\', '/'), info, Files.size(p) / 1024);
    }

    // ==========================================================================================
    // Layer separation: masks and inpainting
    // ==========================================================================================

    /** 1 where a pixel inside the box is lit orange/amber (title, waveform), else 0. */
    static float[] emissive(float[][] s, int x0, int y0, int x1, int y1, int minRed, int minRedOverBlue) {
        float[] m = new float[SW * SH];
        for (int y = Math.max(0, y0); y < Math.min(SH, y1); y++)
            for (int x = Math.max(0, x0); x < Math.min(SW, x1); x++) {
                int i = y * SW + x;
                if (s[0][i] > minRed && s[0][i] - s[2][i] > minRedOverBlue) m[i] = 1;
            }
        return m;
    }

    static float[] dilate(float[] m, int r) {
        float[] tmp = new float[m.length], out = new float[m.length];
        for (int y = 0; y < SH; y++) for (int x = 0; x < SW; x++) {
            float v = 0;
            for (int k = -r; k <= r && v < 1; k++) { int xx = x + k; if (xx >= 0 && xx < SW) v = Math.max(v, m[y * SW + xx]); }
            tmp[y * SW + x] = v;
        }
        for (int y = 0; y < SH; y++) for (int x = 0; x < SW; x++) {
            float v = 0;
            for (int k = -r; k <= r && v < 1; k++) { int yy = y + k; if (yy >= 0 && yy < SH) v = Math.max(v, tmp[yy * SW + x]); }
            out[y * SW + x] = v;
        }
        return out;
    }

    static float[] feather(float[] m, int r) {
        float[] f = boxBlur(new float[][]{m}, SW, SH, r, 2)[0];
        for (int i = 0; i < f.length; i++) f[i] = Math.max(m[i], f[i]); // full inside, soft edge outside
        return f;
    }

    /** Annulus mask rIn..rOut around (cx, cy) with soft edges (rIn 0 = disc). */
    static float[] disc(double cx, double cy, double rIn, double rOut, double soft) {
        float[] m = new float[SW * SH];
        for (int y = 0; y < SH; y++) for (int x = 0; x < SW; x++) {
            double r = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
            double v = 1 - smooth(rOut - soft, rOut + soft, r);
            if (rIn > 0) v *= smooth(rIn - soft, rIn + soft, r);
            m[y * SW + x] = (float) v;
        }
        return m;
    }

    static void max(float[] into, float[] other) { for (int i = 0; i < into.length; i++) into[i] = Math.max(into[i], other[i]); }

    /**
     * Push-pull inpainting: masked pixels (mask 1) are rebuilt from a pyramid of their surroundings,
     * which gives a smooth fill continuous with the edges. Partially masked pixels blend.
     */
    static float[][] inpaint(float[][] src, float[] mask) {
        List<float[][]> colours = new ArrayList<>();
        List<float[]> weights = new ArrayList<>();
        List<int[]> sizes = new ArrayList<>();
        float[] w0 = new float[SW * SH];
        for (int i = 0; i < w0.length; i++) w0[i] = 1 - mask[i];
        colours.add(src); weights.add(w0); sizes.add(new int[]{SW, SH});
        while (sizes.get(sizes.size() - 1)[0] > 1 || sizes.get(sizes.size() - 1)[1] > 1) {
            int[] s = sizes.get(sizes.size() - 1);
            int nw = Math.max(1, (s[0] + 1) / 2), nh = Math.max(1, (s[1] + 1) / 2);
            float[][] c = colours.get(colours.size() - 1);
            float[] w = weights.get(weights.size() - 1);
            float[][] nc = new float[3][nw * nh];
            float[] nwt = new float[nw * nh];
            for (int y = 0; y < nh; y++) for (int x = 0; x < nw; x++) {
                double sw = 0, r = 0, g = 0, b = 0;
                for (int dy = 0; dy < 2; dy++) for (int dx = 0; dx < 2; dx++) {
                    int xx = Math.min(s[0] - 1, 2 * x + dx), yy = Math.min(s[1] - 1, 2 * y + dy);
                    int i = yy * s[0] + xx;
                    sw += w[i]; r += c[0][i] * w[i]; g += c[1][i] * w[i]; b += c[2][i] * w[i];
                }
                int o = y * nw + x;
                if (sw > 0) { nc[0][o] = (float) (r / sw); nc[1][o] = (float) (g / sw); nc[2][o] = (float) (b / sw); }
                nwt[o] = (float) Math.min(1, sw);
            }
            colours.add(nc); weights.add(nwt); sizes.add(new int[]{nw, nh});
        }
        float[][] filled = colours.get(colours.size() - 1);
        for (int lvl = colours.size() - 2; lvl >= 0; lvl--) {
            int[] s = sizes.get(lvl), cs = sizes.get(lvl + 1);
            float[][] c = colours.get(lvl);
            float[] w = weights.get(lvl);
            float[][] next = new float[3][s[0] * s[1]];
            for (int y = 0; y < s[1]; y++) for (int x = 0; x < s[0]; x++) {
                double fx = (x + 0.5) / 2 - 0.5, fy = (y + 0.5) / 2 - 0.5;
                int x0 = (int) Math.floor(fx), y0 = (int) Math.floor(fy);
                double tx = fx - x0, ty = fy - y0;
                int i = y * s[0] + x;
                for (int ch = 0; ch < 3; ch++) {
                    double v00 = at(filled[ch], cs, x0, y0), v10 = at(filled[ch], cs, x0 + 1, y0);
                    double v01 = at(filled[ch], cs, x0, y0 + 1), v11 = at(filled[ch], cs, x0 + 1, y0 + 1);
                    double up = (v00 * (1 - tx) + v10 * tx) * (1 - ty) + (v01 * (1 - tx) + v11 * tx) * ty;
                    double wt = Math.min(1, w[i]);
                    next[ch][i] = (float) (c[ch][i] * wt + up * (1 - wt));
                }
            }
            filled = next;
        }
        return filled;
    }

    static double at(float[] a, int[] s, int x, int y) {
        return a[Math.max(0, Math.min(s[1] - 1, y)) * s[0] + Math.max(0, Math.min(s[0] - 1, x))];
    }

    /** Film grain inside the filled area so it does not look flatter than the painting around it. */
    static float[][] grain(float[][] img, float[] mask, float amount, long seed) {
        java.util.Random rnd = new java.util.Random(seed);
        float[][] out = new float[3][];
        for (int c = 0; c < 3; c++) out[c] = img[c].clone();
        for (int i = 0; i < mask.length; i++) {
            if (mask[i] <= 0) continue;
            float n = (float) (rnd.nextGaussian() * amount * mask[i]);
            for (int c = 0; c < 3; c++) out[c][i] += n;
        }
        return out;
    }

    // ==========================================================================================
    // Land mask: Natural Earth 1:110m land polygons (public domain) rasterised to voxel columns.
    // ==========================================================================================

    static BufferedImage landMask(Path geojson, int w, int h) throws IOException {
        String json = Files.readString(geojson);
        List<double[][]> rings = new ArrayList<>();
        int at = 0;
        while ((at = json.indexOf("\"coordinates\"", at)) >= 0) {
            int start = json.indexOf('[', at);
            int[] pos = {start};
            collectRings(parseArray(json, pos), rings);
            at = pos[0];
        }
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int ss = 4, land = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int hits = 0;
            for (int sy = 0; sy < ss; sy++) for (int sx = 0; sx < ss; sx++) {
                double lon = -180 + (x + (sx + 0.5) / ss) * 360.0 / w;
                double lat = 90 - (y + (sy + 0.5) / ss) * 180.0 / h;
                if (inside(rings, lon, lat)) hits++;
            }
            boolean isLand = hits >= ss * ss * 0.30;
            if (isLand) land++;
            im.setRGB(x, y, isLand ? 0xFFFFFF : 0x000000);
        }
        System.out.printf("  land mask: %d polygon rings, %d of %d cells are land%n", rings.size(), land, w * h);
        return im;
    }

    static Object parseArray(String s, int[] pos) {
        while (Character.isWhitespace(s.charAt(pos[0]))) pos[0]++;
        if (s.charAt(pos[0]) == '[') {
            pos[0]++;
            List<Object> list = new ArrayList<>();
            while (true) {
                while (Character.isWhitespace(s.charAt(pos[0])) || s.charAt(pos[0]) == ',') pos[0]++;
                if (s.charAt(pos[0]) == ']') { pos[0]++; return list; }
                list.add(parseArray(s, pos));
            }
        }
        int st = pos[0];
        while ("+-.0123456789eE".indexOf(s.charAt(pos[0])) >= 0) pos[0]++;
        return Double.parseDouble(s.substring(st, pos[0]));
    }

    @SuppressWarnings("unchecked")
    static void collectRings(Object o, List<double[][]> rings) {
        if (!(o instanceof List<?> l) || l.isEmpty()) return;
        if (l.get(0) instanceof List<?> first && !first.isEmpty() && first.get(0) instanceof Double) {
            double[][] ring = new double[l.size()][];
            for (int i = 0; i < l.size(); i++) {
                List<Double> p = (List<Double>) l.get(i);
                ring[i] = new double[]{p.get(0), p.get(1)};
            }
            rings.add(ring);
            return;
        }
        for (Object c : l) collectRings(c, rings);
    }

    /** Even-odd test over every ring, so holes (lakes) come out right. */
    static boolean inside(List<double[][]> rings, double x, double y) {
        boolean in = false;
        for (double[][] r : rings)
            for (int i = 0, j = r.length - 1; i < r.length; j = i++)
                if ((r[i][1] > y) != (r[j][1] > y) && x < (r[j][0] - r[i][0]) * (y - r[i][1]) / (r[j][1] - r[i][1]) + r[i][0]) in = !in;
        return in;
    }

    // ==========================================================================================
    // Early window radar animation (APNG). The early window cannot run shaders, so the radar rings
    // are drawn here, frame by frame, with the same design as keystone-scene.glsl. Rotation speeds
    // are chosen so the 4 s loop has no seam: the outer ring has six-fold symmetry and turns 60
    // degrees per loop (24 s per turn), the inner dotted ring turns 120 degrees per loop the other
    // way (12 s per turn) and the sweep makes one turn per loop (4 s).
    // ==========================================================================================

    static void writeRadarApng(Path out) throws IOException {
        int n = RADAR_PX;
        double unit = RADAR_ART / n; // artwork pixels per frame pixel
        List<int[]> frames = new ArrayList<>();
        double loop = (double) RADAR_FRAMES / RADAR_FPS;
        for (int f = 0; f < RADAR_FRAMES; f++) {
            double t = f / (double) RADAR_FPS;
            int[] px = new int[n * n];
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                double ss = 0, er = 0, eg = 0, eb = 0;
                // 2x2 supersampling
                for (int sy = 0; sy < 2; sy++) for (int sx = 0; sx < 2; sx++) {
                    double ax = (x + (sx + 0.5) / 2 - n / 2.0) * unit, ay = (y + (sy + 0.5) / 2 - n / 2.0) * unit;
                    double[] e = radar(ax, ay, t, loop, unit);
                    er += e[0]; eg += e[1]; eb += e[2]; ss++;
                }
                er /= ss; eg /= ss; eb /= ss;
                double a = Math.min(1, Math.max(er, Math.max(eg, eb)));
                if (a < 1.0 / 255) { px[y * n + x] = 0; continue; }
                int r = clamp(er / a * 255), g = clamp(eg / a * 255), b = clamp(eb / a * 255);
                px[y * n + x] = (clamp(a * 255) << 24) | (r << 16) | (g << 8) | b;
            }
            frames.add(px);
        }
        writeApng(out, n, n, frames, 1, RADAR_FPS);
    }

    /** Emitted light (0..1 per channel) of the radar rings at artwork offset (ax, ay) from the globe centre. */
    static double[] radar(double ax, double ay, double t, double loop, double unit) {
        double rp = Math.hypot(ax, ay);
        double ang = Math.atan2(ay, ax);
        double[] ring = rgb(ORANGE), hi = rgb(AMBER), head = rgb(EMISSIVE);
        double[] e = new double[3];
        double aa = unit * 0.9;
        // inner dotted ring r 210, 72 dots, larger every 30 degrees, -120 degrees per loop
        double aIn = ang - t * (2 * Math.PI / 3) / loop;
        double fIn = aIn / (2 * Math.PI) * 72;
        double iIdx = Math.floor(fIn);
        double big = (((iIdx % 6) + 6) % 6) < 0.5 ? 1 : 0;
        double dotR = 1.0 + 0.9 * big;
        double along = Math.abs(fIn - iIdx - 0.5) * (2 * Math.PI / 72) * 210;
        add(e, ring, (1 - smooth(dotR, dotR + aa, Math.hypot(along, rp - 210))) * 0.9);
        // outer segmented ring r 241, six-fold, +60 degrees per loop
        double aOut = ang + t * (Math.PI / 3) / loop;
        double sct = frac(aOut / (2 * Math.PI) * 6);
        double arcOn = (sct >= 0.06 && sct <= 0.62 ? 1 : 0) + (sct >= 0.72 && sct <= 0.85 ? 0.55 : 0);
        add(e, mix(ring, hi, 0.35), arcOn * (1 - smooth(2.0, 2.0 + aa, Math.abs(rp - 241))) * 0.95);
        // static scale r 256
        double fT = ang / (2 * Math.PI) * 72;
        double tIdx = Math.floor(fT + 0.5);
        double tAlong = Math.abs(fT - tIdx) * (2 * Math.PI / 72) * 256;
        double tLen = (((tIdx % 6) + 6) % 6) < 0.5 ? 9 : 4;
        add(e, ring, (1 - smooth(0.6, 0.6 + aa, tAlong)) * (rp >= 256 && rp <= 256 + tLen ? 1 : 0) * 0.45);
        add(e, ring, (1 - smooth(0.5, 0.5 + aa, Math.abs(rp - 256))) * 0.20);
        // radar sweep r 224, one turn per loop
        double sa = t * 2 * Math.PI / loop;
        double behind = ((sa - ang) % (2 * Math.PI) + 2 * Math.PI) % (2 * Math.PI);
        double comet = Math.exp(-behind * 2.2) * (1 - smooth(1.6, 1.6 + aa * 1.2, Math.abs(rp - 224)));
        add(e, mix(ring, head, Math.exp(-behind * 8)), comet * 1.1);
        add(e, ring, Math.exp(-behind * 4) * 0.07 * (rp >= 186 && rp <= 250 ? 1 : 0));
        // signal markers on the outer ring
        for (int i = 0; i < 5; i++) {
            double am = -2.6 + i * 1.2566 + 0.25 * Math.sin(i * 3.0);
            double qx = Math.abs(ax - Math.cos(am) * 241), qy = Math.abs(ay - Math.sin(am) * 241);
            double since = ((sa - am) % (2 * Math.PI) + 2 * Math.PI) % (2 * Math.PI);
            double mv = 1 - smooth(3.4, 3.4 + aa * 1.2, qx + qy);
            add(e, mix(scale(ring, 0.45), head, Math.exp(-since * 1.6)), mv);
        }
        return e;
    }

    static double frac(double v) { return v - Math.floor(v); }
    static double[] rgb(int argb) { return new double[]{((argb >> 16) & 255) / 255.0, ((argb >> 8) & 255) / 255.0, (argb & 255) / 255.0}; }
    static double[] mix(double[] a, double[] b, double t) { return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t}; }
    static double[] scale(double[] a, double s) { return new double[]{a[0] * s, a[1] * s, a[2] * s}; }
    static void add(double[] into, double[] c, double k) { for (int i = 0; i < 3; i++) into[i] += c[i] * k; }

    /** Minimal APNG writer: RGBA, every frame full size, dispose none, blend source, loops forever. */
    static void writeApng(Path out, int w, int h, List<int[]> frames, int delayNum, int delayDen) throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
        ByteArrayOutputStream ihdr = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(ihdr);
        d.writeInt(w); d.writeInt(h); d.writeByte(8); d.writeByte(6); d.writeByte(0); d.writeByte(0); d.writeByte(0);
        chunk(file, "IHDR", ihdr.toByteArray());
        ByteArrayOutputStream actl = new ByteArrayOutputStream();
        d = new DataOutputStream(actl);
        d.writeInt(frames.size()); d.writeInt(0);
        chunk(file, "acTL", actl.toByteArray());
        int seq = 0;
        for (int f = 0; f < frames.size(); f++) {
            ByteArrayOutputStream fctl = new ByteArrayOutputStream();
            d = new DataOutputStream(fctl);
            d.writeInt(seq++); d.writeInt(w); d.writeInt(h); d.writeInt(0); d.writeInt(0);
            d.writeShort(delayNum); d.writeShort(delayDen); d.writeByte(0); d.writeByte(0);
            chunk(file, "fcTL", fctl.toByteArray());
            byte[] data = deflateRgba(frames.get(f), w, h);
            if (f == 0) chunk(file, "IDAT", data);
            else {
                ByteArrayOutputStream fdat = new ByteArrayOutputStream();
                d = new DataOutputStream(fdat);
                d.writeInt(seq++); d.write(data);
                chunk(file, "fdAT", fdat.toByteArray());
            }
        }
        chunk(file, "IEND", new byte[0]);
        Files.createDirectories(out.getParent());
        Files.write(out, file.toByteArray());
        report(out, w + "x" + h + "x" + frames.size());
    }

    static byte[] deflateRgba(int[] px, int w, int h) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        byte[] prev = new byte[w * 4], cur = new byte[w * 4];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = px[y * w + x];
                cur[x * 4] = (byte) (p >> 16); cur[x * 4 + 1] = (byte) (p >> 8); cur[x * 4 + 2] = (byte) p; cur[x * 4 + 3] = (byte) (p >>> 24);
            }
            raw.write(4); // Paeth filter
            for (int i = 0; i < cur.length; i++) {
                int a = i >= 4 ? cur[i - 4] & 255 : 0, b = prev[i] & 255, c = i >= 4 ? prev[i - 4] & 255 : 0;
                int pp = a + b - c, pa = Math.abs(pp - a), pb = Math.abs(pp - b), pc = Math.abs(pp - c);
                int pred = (pa <= pb && pa <= pc) ? a : (pb <= pc ? b : c);
                raw.write((cur[i] - pred) & 255);
            }
            byte[] t = prev; prev = cur; cur = t;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (DeflaterOutputStream z = new DeflaterOutputStream(out, new Deflater(9))) { raw.writeTo(z); }
        return out.toByteArray();
    }

    static void chunk(ByteArrayOutputStream file, String type, byte[] data) throws IOException {
        DataOutputStream d = new DataOutputStream(file);
        byte[] t = type.getBytes(StandardCharsets.US_ASCII);
        d.writeInt(data.length); d.write(t); d.write(data);
        CRC32 crc = new CRC32(); crc.update(t); crc.update(data);
        d.writeInt((int) crc.getValue());
    }

    // ==========================================================================================
    // Pixel font (the title screen's 5x7 terminal face, plus a long dash and a diamond)
    // ==========================================================================================

    static final Map<Character, String[]> GLYPHS = new LinkedHashMap<>();
    static void g(char c, String... rows) { GLYPHS.put(c, rows); }
    static {
        g('A', ".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        g('B', "####.", "#...#", "#...#", "####.", "#...#", "#...#", "####.");
        g('C', ".####", "#....", "#....", "#....", "#....", "#....", ".####");
        g('D', "####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####.");
        g('E', "#####", "#....", "#....", "####.", "#....", "#....", "#####");
        g('F', "#####", "#....", "#....", "####.", "#....", "#....", "#....");
        g('G', ".####", "#....", "#....", "#.###", "#...#", "#...#", ".####");
        g('H', "#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        g('I', "###", ".#.", ".#.", ".#.", ".#.", ".#.", "###");
        g('J', "....#", "....#", "....#", "....#", "....#", "#...#", ".###.");
        g('K', "#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#");
        g('L', "#....", "#....", "#....", "#....", "#....", "#....", "#####");
        g('M', "#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#");
        g('N', "#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#");
        g('O', ".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        g('P', "####.", "#...#", "#...#", "####.", "#....", "#....", "#....");
        g('Q', ".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#");
        g('R', "####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#");
        g('S', ".####", "#....", "#....", ".###.", "....#", "....#", "####.");
        g('T', "#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#..");
        g('U', "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        g('V', "#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#..");
        g('W', "#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#");
        g('X', "#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#");
        g('Y', "#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#..");
        g('Z', "#####", "....#", "...#.", "..#..", ".#...", "#....", "#####");
        g('/', "....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#....");
        g('-', "...", "...", "...", "###", "...", "...", "...");
        g('—', ".....", ".....", ".....", "#####", ".....", ".....", ".....");
        g('^', ".....", "..#..", ".###.", "#####", ".###.", "..#..", ".....");
    }

    /**
     * Text in the pixel font: each font pixel is p x p image pixels. Optional glow (colour, radius in
     * image pixels). pad = transparent margin around the text, in image pixels.
     */
    static BufferedImage text(String s, int p, int colour, int glowColour, int glowRadius, int pad) {
        int advance = 0;
        for (char ch : s.toCharArray()) advance += (ch == ' ' ? 4 : GLYPHS.get(ch)[0].length() + 1);
        advance -= 1;
        int w = advance * p + 2 * pad, h = 7 * p + 2 * pad;
        float[] mask = new float[w * h];
        int cx = pad;
        for (char ch : s.toCharArray()) {
            if (ch == ' ') { cx += 4 * p; continue; }
            String[] gl = GLYPHS.get(ch);
            if (gl == null) throw new IllegalArgumentException("No glyph for '" + ch + "'");
            for (int y = 0; y < 7; y++) for (int x = 0; x < gl[y].length(); x++)
                if (gl[y].charAt(x) == '#')
                    for (int yy = 0; yy < p; yy++) for (int xx = 0; xx < p; xx++)
                        mask[(pad + y * p + yy) * w + cx + x * p + xx] = 1;
            cx += (gl[0].length() + 1) * p;
        }
        return compose(mask, w, h, colour, glowColour, glowRadius);
    }

    /** Text pixels in colour over a soft glow. Output is straight (non-premultiplied) ARGB. */
    static BufferedImage compose(float[] mask, int w, int h, int colour, int glowColour, int glowRadius) {
        float[] glow = glowRadius > 0 ? boxBlur(new float[][]{mask}, w, h, Math.max(1, glowRadius / 2), 3)[0] : new float[w * h];
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        double[] tc = rgb(colour), gc = rgb(glowColour);
        for (int i = 0; i < w * h; i++) {
            double ta = mask[i], ga = Math.min(1, glow[i] * 1.6) * 0.75;
            double a = ta + ga * (1 - ta);
            if (a <= 0) continue;
            double r = (tc[0] * ta + gc[0] * ga * (1 - ta)) / a, gg = (tc[1] * ta + gc[1] * ga * (1 - ta)) / a, b = (tc[2] * ta + gc[2] * ga * (1 - ta)) / a;
            im.setRGB(i % w, i / w, (clamp(a * 255) << 24) | (clamp(r * 255) << 16) | (clamp(gg * 255) << 8) | clamp(b * 255));
        }
        return im;
    }

    /** Status line: amber text with an orange glow, a diamond either side. */
    static BufferedImage status(String s, boolean confirmed) {
        String line = "^   " + s + "   ^";
        return text(line, 3, confirmed ? EMISSIVE : AMBER, ORANGE, confirmed ? 10 : 7, 8);
    }

    /** Indicator lamp: a small square LED and its label. Lit = amber LED with glow, light label. */
    static BufferedImage lamp(String label, boolean on) {
        int p = 2, pad = 6, led = 4 * p, gap = 3 * p;
        BufferedImage txt = text(label, p, on ? TEXT : MUTED, 0, 0, 0);
        int w = pad + led + gap + txt.getWidth() + pad, h = 7 * p + 2 * pad;
        float[] ledMask = new float[w * h];
        int ly = pad + (7 * p - led) / 2;
        for (int y = ly; y < ly + led; y++) for (int x = pad; x < pad + led; x++) ledMask[y * w + x] = 1;
        BufferedImage im = on ? compose(ledMask, w, h, AMBER, ORANGE, 8) : new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        if (!on) {
            for (int y = ly; y < ly + led; y++) for (int x = pad; x < pad + led; x++) {
                boolean edge = y == ly || y == ly + led - 1 || x == pad || x == pad + led - 1;
                im.setRGB(x, y, edge ? GREY : CHARCOAL);
            }
        }
        for (int y = 0; y < txt.getHeight(); y++) for (int x = 0; x < txt.getWidth(); x++) {
            int c = txt.getRGB(x, y);
            if ((c >>> 24) > 0) im.setRGB(pad + led + gap + x, pad + y, c);
        }
        return im;
    }

    // ==========================================================================================
    // Progress bars
    // ==========================================================================================

    /** Angular frame: chamfered top-left and bottom-right corners, thin orange outline, near-black fill, dim empty slots. */
    static BufferedImage barFrame(int w, int h, int s) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int ch = Math.max(3, h / 3);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (!inBar(x, y, w, h, ch)) continue;
            boolean edge = !inBar(x - s, y, w, h, ch) || !inBar(x + s, y, w, h, ch) || !inBar(x, y - s, w, h, ch) || !inBar(x, y + s, w, h, ch);
            im.setRGB(x, y, edge ? withAlpha(ORANGE, 0xD0) : withAlpha(IND_BLACK, 0xE0));
        }
        // empty segment slots
        int[][] slots = slots(w, h, s, 60);
        for (int[] sl : slots) for (int y = sl[1]; y < sl[3]; y++) for (int x = sl[0]; x < sl[2]; x++) im.setRGB(x, y, 0xF01A1E20);
        // end caps
        for (int y = 3 * s; y < h - 3 * s; y++) for (int k = 0; k < s; k++) { im.setRGB(2 * s + k, y, AMBER); im.setRGB(w - 3 * s + k, y, AMBER); }
        return im;
    }

    /** Lit segments, same size as the frame; FancyMenu reveals it from the left up to the real progress. */
    static BufferedImage barFill(int w, int h, int s, int n) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[][] slots = slots(w, h, s, n);
        double[] top = rgb(EMISSIVE), mid = rgb(AMBER), bot = rgb(ORANGE);
        for (int[] sl : slots) {
            int hh = sl[3] - sl[1];
            for (int y = sl[1]; y < sl[3]; y++) {
                double v = (y - sl[1]) / (double) Math.max(1, hh - 1);
                double[] c = y == sl[1] ? top : mix(mid, bot, v);
                for (int x = sl[0]; x < sl[2]; x++)
                    im.setRGB(x, y, 0xFF000000 | (clamp(c[0] * 255) << 16) | (clamp(c[1] * 255) << 8) | clamp(c[2] * 255));
            }
            // soft glow one pixel above and below each lit segment
            for (int x = sl[0]; x < sl[2]; x++) {
                if (sl[1] - s >= 0) for (int k = 1; k <= s; k++) im.setRGB(x, sl[1] - k, withAlpha(SIGNAL, 0x50));
                if (sl[3] + s <= h) for (int k = 0; k < s; k++) im.setRGB(x, sl[3] + k, withAlpha(SIGNAL, 0x50));
            }
        }
        return im;
    }

    static int[][] slots(int w, int h, int s, int n) {
        int x0 = 5 * s, x1 = w - 5 * s, y0 = 4 * s, y1 = h - 4 * s, gap = 2 * s;
        double sw = (x1 - x0 - (n - 1) * gap) / (double) n;
        int[][] out = new int[n][];
        for (int i = 0; i < n; i++) {
            int a = x0 + (int) Math.round(i * (sw + gap)), b = x0 + (int) Math.round(i * (sw + gap) + sw);
            out[i] = new int[]{a, y0, b, y1};
        }
        return out;
    }

    static boolean inBar(int x, int y, int w, int h, int ch) {
        if (x < 0 || y < 0 || x >= w || y >= h) return false;
        if (x + y < ch) return false;                          // top-left chamfer
        if ((w - 1 - x) + (h - 1 - y) < ch) return false;      // bottom-right chamfer
        return true;
    }

    static int withAlpha(int argb, int a) { return (a << 24) | (argb & 0xFFFFFF); }

    /**
     * Early window bar textures. The module draws the bar background and the progress texture into the
     * same box and crops the progress texture horizontally to the progress, so the box holds the status
     * label above the bar and the progress texture is transparent there. 2 texture px per layout px.
     */
    static BufferedImage[] earlyBar() {
        int w = EARLY_BAR_W * 2, h = EARLY_BAR_H * 2, barTop = h - 26, barH = 24;
        BufferedImage label = text(STATUS[0], 3, AMBER, ORANGE, 6, 2);
        BufferedImage bg = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        BufferedImage fg = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        BufferedImage frame = barFrame(w, barH, 2), fill = barFill(w, barH, 2, 48);
        int lx = (w - label.getWidth()) / 2;
        for (int y = 0; y < label.getHeight(); y++) for (int x = 0; x < label.getWidth(); x++) bg.setRGB(lx + x, y, label.getRGB(x, y));
        for (int y = 0; y < barH; y++) for (int x = 0; x < w; x++) { bg.setRGB(x, barTop + y, frame.getRGB(x, y)); fg.setRGB(x, barTop + y, fill.getRGB(x, y)); }
        return new BufferedImage[]{bg, fg};
    }

    // Early layout (pixels of the 854x480 starting window). The radar animation's box is centred on
    // the globe: at 16:9 the cover-fitted background puts the globe at (832, 417) * 854/1672.
    static final double EK = Math.max((double) EW / SW, (double) EH / SH);
    static final int EARLY_RADAR = (int) Math.round(RADAR_ART * EK);
    static final int EARLY_RADAR_X = (int) Math.round(GX * EK - (SW * EK - EW) / 2 - EW / 2.0);
    static final int EARLY_RADAR_TOP = (int) Math.round(GY * EK - (SH * EK - EH) / 2 - EARLY_RADAR / 2.0);
    static final int EARLY_RADAR_Y = EARLY_RADAR_TOP - (int) Math.round(EH * 0.35);     // module anchors the logo at 35 % height
    static final int EARLY_BAR_W = 632, EARLY_BAR_H = 34;
    static final int EARLY_BAR_TOP = EARLY_RADAR_TOP + EARLY_RADAR;
    static final int EARLY_BAR_Y = EARLY_BAR_TOP - (EARLY_RADAR_TOP + EARLY_RADAR + 32); // module adds 32 below the logo

    static String drippyOptions(BufferedImage earlyBarBg) {
        Map<String, String> o = new LinkedHashMap<>();
        StringBuilder s = new StringBuilder();
        s.append("##[general]\n\n");
        s.append("B:early_fade_out_elements = 'false';\n");
        s.append("B:allow_universal_layouts = 'false';\n");
        s.append("B:fade_out_loading_screen = 'true';\n");
        s.append("B:wait_for_textures_in_loading = 'true';\n\n\n");
        s.append("##[early_loading]\n\n");
        o.put("S:early_loading_window_title", "ALL CLEAR");
        o.put("I:early_loading_window_width", "" + EW);   // pin the base size the layout below is designed for
        o.put("I:early_loading_window_height", "" + EH);
        o.put("S:early_loading_background_texture_path", EARLY + "background.png");
        o.put("B:early_loading_background_preserve_aspect_ratio", "true");
        o.put("S:early_loading_logo_texture_path", EARLY + "radar.png");
        o.put("B:early_loading_hide_logo", "false");
        o.put("I:early_loading_logo_width", "" + EARLY_RADAR);
        o.put("I:early_loading_logo_height", "" + EARLY_RADAR);
        o.put("I:early_loading_logo_position_offset_x", "" + EARLY_RADAR_X);
        o.put("I:early_loading_logo_position_offset_y", "" + EARLY_RADAR_Y);
        o.put("S:early_loading_bar_background_texture_path", EARLY + "bar-background.png");
        o.put("S:early_loading_bar_progress_texture_path", EARLY + "bar-progress.png");
        o.put("B:early_loading_hide_bar", "false");
        o.put("I:early_loading_bar_width", "" + EARLY_BAR_W);
        o.put("I:early_loading_bar_height", "" + EARLY_BAR_H);
        o.put("I:early_loading_bar_position_offset_x", "0");
        o.put("I:early_loading_bar_position_offset_y", "" + EARLY_BAR_Y);
        o.put("B:early_loading_hide_logger", "false");
        o.put("S:early_loading_bottom_right_watermark_texture_path", EARLY + "watermark.png");
        o.put("I:early_loading_bottom_right_watermark_width", "" + WATERMARK_W);
        o.put("I:early_loading_bottom_right_watermark_height", "" + WATERMARK_H);
        o.put("I:early_loading_bottom_right_watermark_position_offset_x", "-12");
        o.put("I:early_loading_bottom_right_watermark_position_offset_y", "-10");
        for (String corner : new String[]{"top_left", "top_right", "bottom_left"}) {
            o.put("S:early_loading_" + corner + "_watermark_texture_path", "/config/fancymenu/assets/some_image.png");
            o.put("I:early_loading_" + corner + "_watermark_width", "100");
            o.put("I:early_loading_" + corner + "_watermark_height", "100");
            o.put("I:early_loading_" + corner + "_watermark_position_offset_x", "0");
            o.put("I:early_loading_" + corner + "_watermark_position_offset_y", "0");
        }
        for (Map.Entry<String, String> e : o.entrySet()) s.append(e.getKey()).append(" = '").append(e.getValue()).append("';\n");
        return s.toString();
    }

    // watermark.png is p=2 text with 2px padding, shown at half size
    static final int WATERMARK_W = (textWidth("PILGRIM COMMS // KEYSTONE UPLINK") * 2 + 4) / 2;
    static final int WATERMARK_H = (7 * 2 + 4) / 2;

    static int textWidth(String s) {
        int a = 0;
        for (char ch : s.toCharArray()) a += (ch == ' ' ? 4 : GLYPHS.get(ch)[0].length() + 1);
        return a - 1;
    }

    // ==========================================================================================
    // FancyMenu / Drippy layout (format of FancyMenu 3.9.x, as written by its layout editor)
    // ==========================================================================================

    static final String W = "{\"placeholder\":\"guiwidth\"}";
    static final String H = "{\"placeholder\":\"guiheight\"}";
    static final String GS = "{\"placeholder\":\"guiscale\"}";
    static final String PROGRESS = "{\"placeholder\":\"game_loading_progress\"}";
    static final String DONE = "{\"placeholder\":\"allclear_loading_done\"}";
    // Artwork rectangle, fitted inside the screen at 16:9 (same as the title screen).
    static final String ART_W = "((" + W + "+" + H + "*16/9-abs(" + W + "-" + H + "*16/9))/2)";
    static final String ART_H = "(" + ART_W + "*9/16)";
    static final String ART_X = "((" + W + "-" + ART_W + ")/2)";
    static final String ART_Y = "((" + H + "-" + ART_H + ")/2)";

    static String maxE(String a, String b) { return "((" + a + "+" + b + "+abs(" + a + "-" + b + "))/2)"; }
    static String minE(String a, String b) { return "((" + a + "+" + b + "-abs(" + a + "-" + b + "))/2)"; }
    static String round(String e) { return "floor(" + e + "+0.5)"; }
    static String calc(String expr, boolean decimal) {
        return "{\"placeholder\":\"calc\",\"values\":{\"expression\":\"" + expr + "\",\"decimal\":\"" + decimal + "\"}}";
    }
    static String calc(String expr) { return calc(expr, false); }
    static String ax(double f) { return round(ART_X + "+" + ART_W + "*" + f); }
    static String ay(double f) { return round(ART_Y + "+" + ART_H + "*" + f); }
    static String aw(double f) { return round(ART_W + "*" + f); }
    static String ah(double f) { return round(ART_H + "*" + f); }
    // Minecraft font scale: a whole number of screen pixels per font pixel, about 1 per 540 px of art height.
    static final String TEXT_SCALE = maxE("1", "floor(" + ART_H + "*" + GS + "/540+0.5)") + "/" + GS;

    static String layout(Path assets) throws IOException {
        StringBuilder s = new StringBuilder();
        s.append("type = fancymenu_layout\n\n");
        s.append("layout-meta {\n");
        s.append("  identifier = drippy_loading_overlay\n");
        s.append("  render_custom_elements_behind_vanilla = false\n");
        s.append("  last_edited_time = 1795900000000\n");
        s.append("  is_enabled = true\n");
        s.append("  randommode = false\n");
        s.append("  randomgroup = 1\n");
        s.append("  randomonlyfirsttime = false\n");
        s.append("  layout_index = 0\n");
        s.append("  [loading_requirement_container_meta:allclear_loading_layout_reqs] = [groups:][instances:]\n");
        s.append("}\n\n");
        s.append("menu_background {\n");
        s.append("  instance_identifier = allclear_loading_background_fill\n");
        s.append("  background_type = color_fancymenu\n");
        s.append("  show_background = true\n");
        s.append("  color = ").append(hex(BG_FILL)).append("\n");
        s.append("}\n\n");
        s.append("layout_action_executable_blocks {\n}\n\n");

        // Backdrop for screens that are not 16:9 (its middle coincides with the artwork).
        s.append(image("allclear_loading_backdrop", LOCAL + "backdrop.jpg",
                round(ART_X + "-" + ART_W + "*0.5"), round(ART_Y + "-" + ART_H + "*0.25"), aw(2.0), ah(1.5), null));
        // Static mode (reduced motion / animations off): the original artwork, nothing animated.
        s.append(image("allclear_loading_art_static", LOCAL + "art-1920.jpg", ax(0), ay(0), aw(1), ah(1),
                new Reqs("allclear_loading_art_static_reqs").fileExists(true)));
        // Animated mode: static artwork without waveforms underneath, in case a shader cannot run here.
        s.append(image("allclear_loading_art_fallback", LOCAL + "art-nowave-1920.jpg", ax(0), ay(0), aw(1), ah(1),
                new Reqs("allclear_loading_art_fallback_reqs").fileExists(false)));
        s.append(glsl("allclear_loading_scene", shader("keystone-scene.glsl"), ax(0), ay(0), aw(1), ah(1),
                new String[]{"clean-2560.jpg", "title-emissive.png", "landmask-96x48.png"}, "1.0", "1.0",
                new Reqs("allclear_loading_scene_reqs").fileExists(false)));
        String strength = calc("0.45+0.55*" + minE("1", PROGRESS + "/60"), true);
        String settle = calc("1-0.6*floor(" + PROGRESS + "/95)", true);
        s.append(glsl("allclear_loading_waveform", shader("keystone-waveform.glsl"),
                ax(WX / (double) SW), ay(WY / (double) SH), aw(WW / (double) SW), ah(WH / (double) SH),
                new String[0], settle, strength, new Reqs("allclear_loading_waveform_reqs").fileExists(false)));

        // Fictional status line, one image per phase, centred.
        for (int i = 0; i < STATUS.length; i++) {
            BufferedImage im = ImageIO.read(assets.resolve("status-" + i + ".png").toFile());
            double w = im.getWidth() / (double) DESIGN_W, h = im.getHeight() / (DESIGN_W * 9 / 16.0);
            Reqs r = new Reqs("allclear_loading_status_" + i + "_reqs");
            phase(r, i);
            s.append(image("allclear_loading_status_" + i, LOCAL + "status-" + i + ".png",
                    ax(0.5 - w / 2), ay(STATUS_Y), aw(w), ah(h), r));
        }

        // Indicator lamps, centred as a row.
        int gap = 18, total = -gap;
        int[] widths = new int[LAMPS.length], heights = new int[LAMPS.length];
        for (int i = 0; i < LAMPS.length; i++) {
            BufferedImage im = ImageIO.read(assets.resolve("lamp-" + LAMPS[i].toLowerCase(Locale.ROOT) + "-on.png").toFile());
            widths[i] = im.getWidth(); heights[i] = im.getHeight(); total += widths[i] + gap;
        }
        double lx = (DESIGN_W - total) / 2.0;
        for (int i = 0; i < LAMPS.length; i++) {
            String name = LAMPS[i].toLowerCase(Locale.ROOT);
            double x = lx / DESIGN_W, w = widths[i] / (double) DESIGN_W, h = heights[i] / (DESIGN_W * 9 / 16.0);
            Reqs on = new Reqs("allclear_loading_lamp_" + name + "_on_reqs"), off = new Reqs("allclear_loading_lamp_" + name + "_off_reqs");
            lit(on, LAMP_PHASE[i], true);
            lit(off, LAMP_PHASE[i], false);
            s.append(image("allclear_loading_lamp_" + name + "_on", LOCAL + "lamp-" + name + "-on.png", ax(x), ay(LAMPS_Y), aw(w), ah(h), on));
            s.append(image("allclear_loading_lamp_" + name + "_off", LOCAL + "lamp-" + name + "-off.png", ax(x), ay(LAMPS_Y), aw(w), ah(h), off));
            lx += widths[i] + gap;
        }

        // Progress bar: frame, then the segments revealed up to Minecraft's real load progress.
        s.append(image("allclear_loading_bar_frame", LOCAL + "bar-frame.png", ax(BAR_X), ay(BAR_Y), aw(BAR_W), ah(BAR_H), null));
        s.append(progressBar("allclear_loading_bar", LOCAL + "bar-fill.png", ax(BAR_X), ay(BAR_Y), aw(BAR_W), ah(BAR_H)));

        // Percentage: Minecraft's own load progress; shows 100 only once the load has finished.
        String scale = calc(TEXT_SCALE, true);
        s.append(text("allclear_loading_percent", PROGRESS + "%", ax(BAR_X + BAR_W - 0.034), ay(PCT_Y), aw(0.05), ah(0.05), scale, AMBER,
                new Reqs("allclear_loading_percent_reqs").done(false)));
        s.append(text("allclear_loading_percent_done", "100%", ax(BAR_X + BAR_W - 0.034), ay(PCT_Y), aw(0.05), ah(0.05), scale, EMISSIVE,
                new Reqs("allclear_loading_percent_done_reqs").done(true)));
        // Genuine loading messages from NeoForge (All Clear Loading Bridge placeholders).
        s.append(text("allclear_loading_messages", "{\"placeholder\":\"allclear_loading_messages\",\"values\":{\"lines\":\"3\"}}",
                ax(BAR_X), ay(LOG_Y), aw(BAR_W), ah(LOG_H), scale, MUTED, 
                new Reqs("allclear_loading_messages_reqs").inst("fancymenu_loading_requirement_is_mod_loaded", "if", "allclear")));
        // Versions are read live from the installed mods, so a release needs no change here.
        s.append(text("allclear_loading_footer",
                "ALL CLEAR {\"placeholder\":\"modversion\",\"values\":{\"modid\":\"allclear\"}}  /  MINECRAFT {\"placeholder\":\"mcversion\"}  /  NEOFORGE {\"placeholder\":\"loaderver\"}  /  {\"placeholder\":\"totalmods\"} MODS",
                ax(BAR_X), ay(FOOT_Y), aw(BAR_W), ah(0.05), scale, 0xFF5E6568, null));

        // Drippy's vanilla logo and bar are replaced by the elements above.
        for (String id : new String[]{"mojang_logo", "progress_bar"}) s.append(hiddenVanilla(id));
        return s.toString();
    }

    /** Requirements for status line i (exactly one is visible at a time). */
    static void phase(Reqs r, int i) {
        if (i == STATUS.length - 1) { r.done(true); return; }
        r.done(false);
        if (i > 0) r.progress("bigger-than-or-equals", PHASE_AT[i]);
        if (i < STATUS.length - 2) r.progress("smaller-than", PHASE_AT[i + 1]);
    }

    /** Lamp lit from phase p (6 = load finished), or the opposite for the unlit image. */
    static void lit(Reqs r, int p, boolean on) {
        if (p == 0) { if (!on) r.never(); return; }
        if (p == STATUS.length - 1) { r.done(on); return; }
        if (on) r.progress("bigger-than-or-equals", PHASE_AT[p]);
        else r.progress("smaller-than", PHASE_AT[p]);
    }

    static String shader(String name) throws IOException {
        StringBuilder b = new StringBuilder();
        for (String line : Files.readAllLines(root.resolve("loading-screen/shaders/" + name))) {
            int c = line.indexOf("//");
            if (c >= 0) line = line.substring(0, c);
            b.append(line.trim()).append(' ');
        }
        String src = b.toString().replaceAll("/\\*.*?\\*/", " ").replaceAll("\\s+", " ").trim();
        src = src.replaceAll(" ?([{}();,=<>+\\-*/]) ?", "$1");
        if (!src.startsWith("void mainImage(")) throw new IllegalStateException(name + " must start with void mainImage(");
        if (src.contains("#") || src.contains("{\"") || src.endsWith("{"))
            throw new IllegalStateException(name + " contains characters a FancyMenu layout line cannot hold");
        System.out.println("  shader " + name + ": " + src.length() + " chars");
        return src;
    }

    static String hex(int argb) { return String.format("#%06X%02X", argb & 0xFFFFFF, argb >>> 24); }

    /** Requirement container builder (serialised exactly like FancyMenu's RequirementContainer). */
    static class Reqs {
        final String id;
        final List<String> groups = new ArrayList<>(), instances = new ArrayList<>(), lines = new ArrayList<>();
        int n = 0;
        Reqs(String id) { this.id = id; }

        String next() { return id + "_" + (n++); }

        Reqs inst(String type, String mode, String value) {
            String rid = next();
            lines.add("  [loading_requirement:" + type + "][requirement_mode:" + mode + "][req_id:" + rid + "] = " + value);
            instances.add(rid);
            return this;
        }

        Reqs progress(String compare, int value) {
            return inst("fancymenu_visibility_requirement_is_number", "if",
                    "[\"mode\":\"" + compare + "\",\"number\":\"" + PROGRESS + "\",\"compare_with\":\"" + value + "\"]$");
        }

        /** The bridge reports "true" once Minecraft's resource load has finished. Without the bridge this is never true. */
        Reqs done(boolean isDone) {
            return inst("fancymenu_visibility_requirement_is_text", isDone ? "if" : "if_not",
                    "[\"mode\":\"equals\",\"text\":\"" + DONE + "\",\"compare_with\":\"true\"]$");
        }

        Reqs fileExists(boolean exists) {
            return inst("fancymenu_loading_requirement_file_exists", exists ? "if" : "if_not", STATIC_SWITCH);
        }

        Reqs never() { return progress("smaller-than", -1); }

        String meta() {
            return "  [loading_requirement_container_meta:" + id + "] = [groups:" + join(groups) + "][instances:" + join(instances) + "]\n";
        }

        static String join(List<String> l) { StringBuilder b = new StringBuilder(); for (String s : l) b.append(s).append(';'); return b.toString(); }
    }

    static String commonElementProps(String type, String id, String x, String y, String w, String h, Reqs reqs) {
        StringBuilder s = new StringBuilder();
        String reqId = reqs != null ? reqs.id : id + "_reqs";
        s.append("  element_type = ").append(type).append("\n");
        s.append("  instance_identifier = ").append(id).append("\n");
        s.append("  appearance_delay = no_delay\n");
        s.append("  disappearance_delay = no_delay\n");
        s.append("  fade_in_v2 = no_fading\n");
        s.append("  fade_out = no_fading\n");
        s.append("  auto_sizing = false\n");
        s.append("  auto_sizing_base_screen_width = 0\n");
        s.append("  auto_sizing_base_screen_height = 0\n");
        s.append("  auto_sizing_base_gui_scale = 0\n");
        s.append("  auto_sizing_base_gui_width = 0\n");
        s.append("  auto_sizing_base_gui_height = 0\n");
        s.append("  sticky_anchor = false\n");
        s.append("  anchor_point = ").append(x == null ? "vanilla" : "top-left").append("\n");
        s.append("  x = 0\n  y = 0\n  width = 20\n  height = 20\n");
        s.append("  stay_on_screen = false\n");
        s.append("  element_loading_requirement_container_identifier = ").append(reqId).append("\n");
        if (reqs != null) { s.append(reqs.meta()); for (String l : reqs.lines) s.append(l).append("\n"); }
        else s.append("  [loading_requirement_container_meta:").append(reqId).append("] = [groups:][instances:]\n");
        s.append("  enable_parallax = false\n");
        s.append("  invert_parallax = false\n");
        s.append("  animated_offset_x = 0\n");
        s.append("  animated_offset_y = 0\n");
        s.append("  load_once_per_session = false\n");
        s.append("  layer_hidden_in_editor = false\n");
        s.append("  advanced_rotation_mode = false\n");
        s.append("  advanced_vertical_tilt_mode = false\n");
        s.append("  advanced_horizontal_tilt_mode = false\n");
        s.append("  should_be_affected_by_decoration_overlays = false\n");
        s.append("  in_editor_color = #E87524FF\n");
        s.append("  advanced_posx = ").append(x == null ? "-2147483648" : calc(x)).append("\n");
        s.append("  advanced_posy = ").append(y == null ? "-2147483648" : calc(y)).append("\n");
        s.append("  advanced_width = ").append(w == null ? "-2147483648" : calc(w)).append("\n");
        s.append("  advanced_height = ").append(h == null ? "-2147483648" : calc(h)).append("\n");
        s.append("  stretch_x = false\n");
        s.append("  stretch_y = false\n");
        s.append("  appearance_delay_seconds = 1.0\n");
        s.append("  disappearance_delay_seconds = 1.0\n");
        s.append("  fade_in_speed = 1.0\n");
        s.append("  fade_out_speed = 1.0\n");
        s.append("  base_opacity = 1.0\n");
        s.append("  parallax_intensity_x = 0.5\n");
        s.append("  parallax_intensity_y = 0.5\n");
        s.append("  rotation_degrees = 0.0\n");
        s.append("  advanced_rotation_degrees = 0.0\n");
        s.append("  vertical_tilt_degrees = 0.0\n");
        s.append("  advanced_vertical_tilt_degrees = 0.0\n");
        s.append("  horizontal_tilt_degrees = 0.0\n");
        s.append("  advanced_horizontal_tilt_degrees = 0.0\n");
        return s.toString();
    }

    static String image(String id, String src, String x, String y, String w, String h, Reqs reqs) {
        StringBuilder s = new StringBuilder("element {\n");
        s.append(commonElementProps("image", id, x, y, w, h, reqs));
        s.append("  source = ").append(src).append("\n");
        s.append("  repeat_texture = false\n");
        s.append("  nine_slice_texture = false\n");
        s.append("  nine_slice_texture_border_x = 5\n");
        s.append("  nine_slice_texture_border_y = 5\n");
        s.append("  restart_animated_on_menu_load = false\n");
        s.append("  image_tint = #FFFFFF\n");
        s.append("  rounding_radius_top_left = 0.0\n");
        s.append("  rounding_radius_top_right = 0.0\n");
        s.append("  rounding_radius_bottom_right = 0.0\n");
        s.append("  rounding_radius_bottom_left = 0.0\n");
        s.append("}\n\n");
        return s.toString();
    }

    static String glsl(String id, String source, String x, String y, String w, String h, String[] channels,
                       String timeScale, String opacity, Reqs reqs) {
        StringBuilder s = new StringBuilder("element {\n");
        s.append(commonElementProps("glsl_shader", id, x, y, w, h, reqs));
        s.append("  inline_shader_source = ").append(source).append("\n");
        for (int i = 0; i < 4; i++) {
            s.append("  image_ichannel").append(i).append("_input = ").append(i < channels.length ? "resource" + i : "none").append("\n");
            if (i < channels.length) s.append("  ichannel_").append(i).append("_source = ").append(LOCAL).append(channels[i]).append("\n");
        }
        s.append("  compile_mode = shadertoy\n");
        s.append("  force_shadertoy_compatibility = true\n");
        s.append("  freeze_time = false\n");
        s.append("  time_scale = ").append(timeScale).append("\n");
        s.append("  enable_blending = true\n");
        s.append("  use_input = false\n");
        s.append("  mouse_position_requires_hold = false\n");
        s.append("  opacity_multiplier = ").append(opacity).append("\n");
        s.append("  show_compile_errors = false\n");
        s.append("}\n\n");
        return s.toString();
    }

    static String progressBar(String id, String barTexture, String x, String y, String w, String h) {
        StringBuilder s = new StringBuilder("element {\n");
        s.append("  bar_color = #FFFFFF00\n");
        s.append("  bar_texture = ").append(barTexture).append("\n");
        s.append("  bar_nine_slice = false\n");
        s.append("  background_color = #00000000\n");
        s.append("  background_nine_slice = false\n");
        s.append("  direction = right\n");
        s.append("  progress_for_element_anchor = false\n");
        s.append("  progress_source = ").append(PROGRESS).append("\n");
        s.append("  value_mode = percentage\n");
        s.append("  smooth_filling_animation = true\n");
        s.append(commonElementProps("progress_bar", id, x, y, w, h, null));
        s.append("}\n\n");
        return s.toString();
    }

    static String text(String id, String source, String x, String y, String w, String h, String scale, int colour, Reqs reqs) {
        StringBuilder s = new StringBuilder("element {\n");
        s.append("  interactable = false\n");
        s.append("  source = ").append(source).append("\n");
        s.append("  source_mode = direct\n");
        s.append("  shadow = true\n");
        s.append("  enable_scrolling = false\n");
        s.append("  auto_line_wrapping = false\n");
        s.append("  remove_html_breaks = true\n");
        s.append("  parse_markdown = false\n");
        s.append(commonElementProps("text_v2", id, x, y, w, h, reqs));
        s.append("  base_color = ").append(hex(colour)).append("\n");
        s.append("  scale = ").append(scale).append("\n");
        s.append("  text_border = 0\n");
        s.append("  line_spacing = 2\n");
        s.append("}\n\n");
        return s.toString();
    }

    static String hiddenVanilla(String id) {
        StringBuilder s = new StringBuilder("vanilla_button {\n");
        s.append("  button_element_executable_block_identifier = ").append(id).append("_actions\n");
        s.append("  [executable_block:").append(id).append("_actions][type:generic] = [executables:]\n");
        s.append("  restartbackgroundanimations = true\n");
        s.append("  nine_slice_custom_background = false\n");
        s.append("  navigatable = true\n");
        s.append("  widget_active_state_requirement_container_identifier = ").append(id).append("_active_reqs\n");
        s.append("  [loading_requirement_container_meta:").append(id).append("_active_reqs] = [groups:][instances:]\n");
        s.append("  is_template = false\n");
        s.append(commonElementProps("vanilla_button", id, null, null, null, null, null));
        s.append("  automated_button_clicks = 0\n");
        s.append("  is_hidden = true\n");
        s.append("}\n\n");
        return s.toString();
    }
}

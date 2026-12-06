// All Clear title screen builder.
//
// Builds every runtime asset of the custom title screen from the files in title-screen/source/
// and writes the FancyMenu layout. Run from the repository root with Java 21:
//
//     java title-screen/BuildTitleScreen.java
//
// Everything it writes is generated. Change the constants below and re-run instead of editing
// the outputs by hand. See title-screen/README.md.

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BuildTitleScreen {

    // ------------------------------------------------------------------------------------------
    // Layout, in fractions of the artwork rectangle (0..1). The artwork is always shown whole at
    // 16:9, so these fractions land on the same spot of the picture on every screen.
    // ------------------------------------------------------------------------------------------
    static final double MENU_CENTER_X = 0.750;  // horizontal centre of the button stack
    static final double MENU_TOP      = 0.320;  // top of the first button (title ends near 0.25)
    static final double BUTTON_WIDTH  = 0.320;  // of artwork width
    static final double BUTTON_HEIGHT = 0.075;  // of artwork height
    static final double BUTTON_GAP    = 0.015;  // of artwork height
    static final int    MIN_BUTTON_HEIGHT = 12; // GUI units
    static final int    MIN_BUTTON_GAP    = 2;  // GUI units
    static final int    FONT_SIZE_STEP    = 14; // label scale = max(1, floor(buttonHeight / this))
    static final int    MAX_ICON          = 20; // GUI units; icon buttons never grow past this

    // ------------------------------------------------------------------------------------------
    // Palette (ARGB). Adjusted against the artwork. See README "Colour palette".
    // ------------------------------------------------------------------------------------------
    static final int BG_FILL          = 0xFF0A0B0C; // behind everything; extensions fade to it
    static final int BTN_FILL         = 0xEB15191B; // near-black charcoal, minimal transparency
    static final int BTN_FILL_HOVER   = 0xF0232729; // industrial charcoal
    static final int BTN_FILL_OFF     = 0xC8141719;
    static final int BTN_BORDER       = 0xFF935323; // subdued Pilgrim orange
    static final int BTN_BORDER_HOVER = 0xFFFF9B35; // illuminated amber
    static final int BTN_BORDER_OFF   = 0xFF3A3F42;
    static final int ACCENT           = 0xFFE87524; // Pilgrim suit orange
    static final int ACCENT_HOVER     = 0xFFFFBB65; // warm amber
    static final int ACCENT_OFF       = 0xFF53595D;
    static final int CHEVRON          = 0xFF807365;
    static final int FOCUS            = 0xFFFFBB65;
    static final String LABEL_COLOR       = "#E8E2D8"; // warm off-white
    static final String LABEL_HOVER_COLOR = "#FFBB65"; // warm amber

    // Background variants: each is picked when the artwork is drawn at roughly that many pixels
    // wide, so Minecraft's nearest-neighbour sampling stays close to 1:1.
    static final int[] ART_WIDTHS = {1280, 1920, 2560, 3840};
    // Backdrop: edge-stretched, blurred extension of the art for screens that are not 16:9.
    static final int BACKDROP_ART_WIDTH = 1280;
    static final double BACKDROP_MARGIN_X = 0.50; // per side, of art width  (covers up to 32:9)
    static final double BACKDROP_MARGIN_Y = 0.25; // per side, of art height (covers down to 5:4)

    static final String FONT = "allclear:terminal";

    static Path root;

    public static void main(String[] args) throws Exception {
        root = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path source = root.resolve("title-screen/source/all-clear-original.png");
        if (!Files.exists(source)) throw new IllegalStateException("Run from the repository root. Missing " + source);

        Path fm = root.resolve("pack/config/fancymenu");
        // Images are served as Minecraft resources (KubeJS loads pack/kubejs/assets as a resource pack),
        // not as FancyMenu "local" files: FancyMenu 3.9.14 refuses local files whose real path leaves
        // the game folder, and the dev instance's config/ folder is a junction into this repository.
        Path assets = root.resolve("pack/kubejs/assets/allclear/textures/gui/title_screen");
        Files.createDirectories(assets.resolve("backgrounds"));
        Files.createDirectories(assets.resolve("buttons"));
        Files.createDirectories(fm.resolve("customization"));

        BufferedImage original = ImageIO.read(source.toFile());
        float[][] src = toFloat(original);
        int sw = original.getWidth(), sh = original.getHeight();
        System.out.println("Source " + sw + "x" + sh);

        for (int w : ART_WIDTHS) {
            float[][] art = artAt(src, sw, sh, w);
            writeJpeg(fromFloat(art, w, w * 9 / 16), assets.resolve("backgrounds/art-" + w + ".jpg"), 0.94f);
        }
        float[][] small = artAt(src, sw, sh, BACKDROP_ART_WIDTH);
        writeJpeg(buildBackdrop(small, BACKDROP_ART_WIDTH, BACKDROP_ART_WIDTH * 9 / 16),
                assets.resolve("backgrounds/backdrop.jpg"), 0.90f);

        writePng(button(BTN_FILL, BTN_BORDER, ACCENT, ACCENT, 0x99, CHEVRON, false), assets.resolve("buttons/button.png"));
        writePng(button(BTN_FILL_HOVER, BTN_BORDER_HOVER, ACCENT_HOVER, BTN_BORDER_HOVER, 0xD9, ACCENT_HOVER, true), assets.resolve("buttons/button-hover.png"));
        writePng(button(BTN_FILL_OFF, BTN_BORDER_OFF, ACCENT_OFF, ACCENT_OFF, 0x80, BTN_BORDER_OFF, false), assets.resolve("buttons/button-disabled.png"));
        writePng(iconButton(BTN_FILL, BTN_BORDER, ACCENT, false), assets.resolve("buttons/icon-button.png"));
        writePng(iconButton(BTN_FILL_HOVER, BTN_BORDER_HOVER, ACCENT_HOVER, true), assets.resolve("buttons/icon-button-hover.png"));
        writePng(iconButton(BTN_FILL_OFF, BTN_BORDER_OFF, ACCENT_OFF, false), assets.resolve("buttons/icon-button-disabled.png"));
        writePng(focusBracket(false), assets.resolve("buttons/focus-left.png"));
        writePng(focusBracket(true), assets.resolve("buttons/focus-right.png"));

        writeFont();
        writeText(fm.resolve("customization/allclear_title_screen.txt"), layout());
        System.out.println("Done.");
    }

    // ==========================================================================================
    // Image helpers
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

    /** The artwork resampled to exactly targetW x targetW*9/16, keeping its proportions (centre crop of under 1px). */
    static float[][] artAt(float[][] src, int sw, int sh, int targetW) {
        int targetH = targetW * 9 / 16;
        int scaledH = (int) Math.round((double) sh * targetW / sw);
        float[][] scaled = lanczos(src, sw, sh, targetW, scaledH);
        int top = (scaledH - targetH) / 2;
        float[][] out = new float[3][targetW * targetH];
        for (int ch = 0; ch < 3; ch++)
            System.arraycopy(scaled[ch], top * targetW, out[ch], 0, targetW * targetH);
        return out;
    }

    /** Separable Lanczos-3 resampler. Widens the kernel when downscaling, so it does not alias. */
    static float[][] lanczos(float[][] src, int sw, int sh, int dw, int dh) {
        float[][] tmp = new float[3][dw * sh];
        resample1d(src, sw, sh, dw, true, tmp);
        float[][] out = new float[3][dw * dh];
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
                for (int ch = 0; ch < 3; ch++) {
                    double acc = 0;
                    for (int i = lo; i <= hi; i++) {
                        int ii = Math.max(0, Math.min(oldLen - 1, i));
                        int idx = horizontal ? line * w + ii : ii * w + line;
                        acc += in[ch][idx] * wts[i - lo];
                    }
                    int oidx = horizontal ? line * outW + o : o * outW + line;
                    out[ch][oidx] = (float) acc;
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

    /**
     * Extended canvas for screens that are not 16:9: the art in the middle (pixel-identical at the
     * seam), edge pixels stretched outward, blurred more with distance and faded into BG_FILL.
     */
    static BufferedImage buildBackdrop(float[][] art, int aw, int ah) {
        int mx = (int) Math.round(aw * BACKDROP_MARGIN_X), my = (int) Math.round(ah * BACKDROP_MARGIN_Y);
        int cw = aw + 2 * mx, chh = ah + 2 * my;
        float[][] mirror = new float[3][cw * chh];
        for (int y = 0; y < chh; y++) for (int x = 0; x < cw; x++) {
            int ax = Math.max(0, Math.min(aw - 1, x - mx)), ay = Math.max(0, Math.min(ah - 1, y - my)); // clamp: never repeats picture content (no ghost title)
            for (int c = 0; c < 3; c++) mirror[c][y * cw + x] = art[c][ay * aw + ax];
        }
        float[][] soft = boxBlur(mirror, cw, chh, 4, 3);
        float[][] heavy = boxBlur(mirror, cw, chh, 18, 3);
        float bgR = (BG_FILL >> 16) & 255, bgG = (BG_FILL >> 8) & 255, bgB = BG_FILL & 255;
        float[] bg = {bgR, bgG, bgB};
        float[][] out = new float[3][cw * chh];
        for (int y = 0; y < chh; y++) for (int x = 0; x < cw; x++) {
            int i = y * cw + x;
            double dx = Math.max(0, Math.max(mx - x, x - (mx + aw - 1))) / (double) mx;
            double dy = Math.max(0, Math.max(my - y, y - (my + ah - 1))) / (double) my;
            double n = Math.max(dx, dy);
            double tSoft = smooth(0.0, 0.03, n), tHeavy = smooth(0.02, 0.25, n);
            double dark = 1.0 - 0.35 * smooth(0.0, 0.20, n);
            double fade = smooth(0.15, 0.95, n);
            for (int c = 0; c < 3; c++) {
                double v = mirror[c][i];
                v = v + (soft[c][i] - v) * tSoft;
                v = v + (heavy[c][i] - v) * tHeavy;
                v *= dark;
                v = v + (bg[c] - v) * fade;
                out[c][i] = (float) v;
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
        float[][] a = new float[3][];
        for (int c = 0; c < 3; c++) a[c] = in[c].clone();
        float[] line = new float[Math.max(w, h)];
        for (int p = 0; p < passes; p++) for (int c = 0; c < 3; c++) {
            float[] d = a[c];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) line[x] = d[y * w + x];
                for (int x = 0; x < w; x++) {
                    double s = 0; int cnt = 0;
                    for (int k = -r; k <= r; k++) { s += line[reflect(x + k, w)]; cnt++; }
                    d[y * w + x] = (float) (s / cnt);
                }
            }
            for (int x = 0; x < w; x++) {
                for (int y = 0; y < h; y++) line[y] = d[y * w + x];
                for (int y = 0; y < h; y++) {
                    double s = 0; int cnt = 0;
                    for (int k = -r; k <= r; k++) { s += line[reflect(y + k, h)]; cnt++; }
                    d[y * w + x] = (float) (s / cnt);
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
        Files.deleteIfExists(out);
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out.toFile())) {
            writer.setOutput(ios);
            writer.write(null, new IIOImage(im, null, null), p);
        } finally { writer.dispose(); }
        System.out.println("  " + root.relativize(out) + "  " + im.getWidth() + "x" + im.getHeight() + "  " + Files.size(out) / 1024 + " KB");
    }

    static void writePng(BufferedImage im, Path out) throws IOException {
        Files.createDirectories(out.getParent());
        ImageIO.write(im, "png", out.toFile());
        System.out.println("  " + root.relativize(out) + "  " + im.getWidth() + "x" + im.getHeight());
    }

    // ==========================================================================================
    // Button textures (pixel art, drawn 1 texel = 1 GUI unit through FancyMenu's nine-slice)
    // ==========================================================================================

    // Main button: 40x14, nine-slice border 16 (x) / 6 (y). Columns 16..23 and rows 6..7 are the
    // stretch region, so they are uniform. Shape follows title-screen/source/button-concept.svg:
    // asymmetric chamfers, orange accent strokes in two corners, status bars left, chevron right.
    static final int TEX_W = 40, TEX_H = 14, BTN_BORDER_X = 16, BTN_BORDER_Y = 6;

    static int btnLeft(int y)  { return y < 3 ? 3 - y : (y > 8 ? y - 8 : 0); }    // TL chamfer 3, BL chamfer 5
    static int btnRight(int y) { return y < 5 ? 34 + y : (y > 10 ? 49 - y : 39); } // TR chamfer 5, BR chamfer 3

    static BufferedImage button(int fill, int border, int accent, int bars, int barsAlpha, int chevron, boolean glow) {
        BufferedImage im = new BufferedImage(TEX_W, TEX_H, BufferedImage.TYPE_INT_ARGB);
        shape(im, TEX_W, TEX_H, BesideFn.of(BuildTitleScreen::btnLeft), BesideFn.of(BuildTitleScreen::btnRight), fill, border, glow);
        for (int x = 5; x <= 13; x++) im.setRGB(x, 2, accent);           // top-left accent stroke
        for (int x = 26; x <= 34; x++) im.setRGB(x, 11, accent);         // bottom-right accent stroke
        for (int y = 4; y <= 9; y++) {                                   // status bars (grow with height)
            blend(im, 3, y, bars, barsAlpha); blend(im, 4, y, bars, barsAlpha); blend(im, 6, y, bars, barsAlpha);
        }
        int[][] chev = {{33, 4}, {34, 5}, {35, 6}, {35, 7}, {34, 8}, {33, 9}};
        for (int[] p : chev) im.setRGB(p[0], p[1], chevron);
        return im;
    }

    // Square icon button (language, accessibility): 14x14, nine-slice border 6.
    static int icoLeft(int y)  { return y < 3 ? 3 - y : 0; }
    static int icoRight(int y) { return y > 10 ? 23 - y : 13; }

    static BufferedImage iconButton(int fill, int border, int accent, boolean glow) {
        BufferedImage im = new BufferedImage(14, 14, BufferedImage.TYPE_INT_ARGB);
        shape(im, 14, 14, BesideFn.of(BuildTitleScreen::icoLeft), BesideFn.of(BuildTitleScreen::icoRight), fill, border, glow);
        for (int x = 4; x <= 5; x++) im.setRGB(x, 2, accent);
        for (int x = 8; x <= 9; x++) im.setRGB(x, 11, accent);
        return im;
    }

    interface BesideFn { int at(int y); static BesideFn of(BesideFn f) { return f; } }

    static void shape(BufferedImage im, int w, int h, BesideFn left, BesideFn right, int fill, int border, boolean glow) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (!inside(x, y, w, h, left, right)) continue;
            boolean edge = !inside(x - 1, y, w, h, left, right) || !inside(x + 1, y, w, h, left, right)
                    || !inside(x, y - 1, w, h, left, right) || !inside(x, y + 1, w, h, left, right);
            if (edge) { im.setRGB(x, y, border); continue; }
            int c = (y % 2 == 1) ? shade(fill, 0.965) : fill;            // faint scanlines
            im.setRGB(x, y, c);
        }
        if (glow) {                                                       // 1px inner glow on hover
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                if (!inside(x, y, w, h, left, right) || isEdge(x, y, w, h, left, right)) continue;
                boolean nearEdge = isEdge(x - 1, y, w, h, left, right) || isEdge(x + 1, y, w, h, left, right)
                        || isEdge(x, y - 1, w, h, left, right) || isEdge(x, y + 1, w, h, left, right);
                if (nearEdge) blend(im, x, y, ACCENT, 0x40);
            }
        }
    }

    static boolean inside(int x, int y, int w, int h, BesideFn l, BesideFn r) {
        return y >= 0 && y < h && x >= l.at(y) && x <= r.at(y) && x < w;
    }

    static boolean isEdge(int x, int y, int w, int h, BesideFn l, BesideFn r) {
        if (!inside(x, y, w, h, l, r)) return false;
        return !inside(x - 1, y, w, h, l, r) || !inside(x + 1, y, w, h, l, r) || !inside(x, y - 1, w, h, l, r) || !inside(x, y + 1, w, h, l, r);
    }

    static int shade(int argb, double f) {
        int a = argb >>> 24, r = (int) (((argb >> 16) & 255) * f), g = (int) (((argb >> 8) & 255) * f), b = (int) ((argb & 255) * f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static void blend(BufferedImage im, int x, int y, int rgb, int alpha) {
        int d = im.getRGB(x, y);
        double t = alpha / 255.0;
        int r = (int) Math.round(((d >> 16) & 255) * (1 - t) + ((rgb >> 16) & 255) * t);
        int g = (int) Math.round(((d >> 8) & 255) * (1 - t) + ((rgb >> 8) & 255) * t);
        int b = (int) Math.round((d & 255) * (1 - t) + (rgb & 255) * t);
        im.setRGB(x, y, (d & 0xFF000000) | (r << 16) | (g << 8) | b);
    }

    // Keyboard-focus brackets drawn either side of the focused button. 5x6, nine-slice border 2.
    static BufferedImage focusBracket(boolean right) {
        String[] rows = {"#####", "##...", "##...", "##...", "##...", "#####"};
        BufferedImage im = new BufferedImage(5, 6, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 6; y++) for (int x = 0; x < 5; x++) {
            int sx = right ? 4 - x : x;
            if (rows[y].charAt(sx) == '#') im.setRGB(x, y, FOCUS);
        }
        return im;
    }

    // ==========================================================================================
    // Menu font: original 5x7 bitmap face with chamfered corners and 2px tracking.
    // Loaded by Minecraft from pack/kubejs/assets (KubeJS adds that folder as a resource pack).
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
        g('0', ".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###.");
        g('1', ".#.", "##.", ".#.", ".#.", ".#.", ".#.", "###");
        g('2', ".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####");
        g('3', "####.", "....#", "....#", ".###.", "....#", "....#", "####.");
        g('4', "#...#", "#...#", "#...#", "#####", "....#", "....#", "....#");
        g('5', "#####", "#....", "#....", "####.", "....#", "....#", "####.");
        g('6', ".###.", "#....", "#....", "####.", "#...#", "#...#", ".###.");
        g('7', "#####", "....#", "...#.", "..#..", "..#..", "..#..", "..#..");
        g('8', ".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###.");
        g('9', ".###.", "#...#", "#...#", ".####", "....#", "....#", ".###.");
        g('-', "...", "...", "...", "###", "...", "...", "...");
        g('.', ".", ".", ".", ".", ".", ".", "#");
        g(',', ".", ".", ".", ".", ".", "#", "#");
        g(':', ".", ".", "#", ".", ".", "#", ".");
        g('/', "....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#....");
        g('\'', "#", "#", ".", ".", ".", ".", ".");
        g('(', ".#", "#.", "#.", "#.", "#.", "#.", ".#");
        g(')', "#.", ".#", ".#", ".#", ".#", ".#", "#.");
        g('!', "#", "#", "#", "#", "#", ".", "#");
        g('?', ".###.", "#...#", "....#", "..##.", "..#..", ".....", "..#..");
        g('&', ".##..", "#..#.", ".##..", ".#...", "#.#.#", "#..#.", ".##.#");
        g('+', ".....", "..#..", "..#..", "#####", "..#..", "..#..", ".....");
    }

    static void writeFont() throws IOException {
        Path base = root.resolve("pack/kubejs/assets/allclear");
        List<Character> chars = new ArrayList<>(GLYPHS.keySet());
        for (char c = 'a'; c <= 'z'; c++) chars.add(c);                  // lowercase reuses capitals
        int cols = 16, cell = 8, rows = (chars.size() + cols - 1) / cols;
        BufferedImage im = new BufferedImage(cols * cell, rows * cell, BufferedImage.TYPE_INT_ARGB);
        StringBuilder json = new StringBuilder();
        json.append("{\n  \"providers\": [\n    {\"type\": \"space\", \"advances\": {\" \": 5}},\n");
        json.append("    {\n      \"type\": \"bitmap\",\n      \"file\": \"allclear:font/terminal.png\",\n");
        json.append("      \"height\": 8,\n      \"ascent\": 7,\n      \"chars\": [\n");
        for (int r = 0; r < rows; r++) {
            StringBuilder line = new StringBuilder();
            for (int cIdx = 0; cIdx < cols; cIdx++) {
                int i = r * cols + cIdx;
                if (i >= chars.size()) { line.append("\\u0000"); continue; }
                char ch = chars.get(i);
                String[] glyph = GLYPHS.get(Character.toUpperCase(ch));
                int gw = glyph[0].length();
                for (int y = 0; y < 7; y++) for (int x = 0; x < gw; x++)
                    if (glyph[y].charAt(x) == '#') im.setRGB(cIdx * cell + x, r * cell + y, 0xFFFFFFFF);
                // Alpha-1 pixel after the glyph: invisible, but widens the advance for 2px tracking.
                im.setRGB(cIdx * cell + gw, r * cell + 7, 0x01FFFFFF);
                line.append(ch == '"' || ch == '\\' ? "\\" + ch : (ch == '\'' ? "'" : String.valueOf(ch)));
            }
            json.append("        \"").append(line).append("\"").append(r < rows - 1 ? "," : "").append("\n");
        }
        json.append("      ]\n    }\n  ]\n}\n");
        writePng(im, base.resolve("textures/font/terminal.png"));
        writeText(base.resolve("font/terminal.json"), json.toString());
    }

    static void writeText(Path p, String s) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, s.replace("\r\n", "\n"), StandardCharsets.UTF_8);
        System.out.println("  " + root.relativize(p));
    }

    // ==========================================================================================
    // FancyMenu layout (format of FancyMenu 3.9.x, as written by its layout editor)
    // ==========================================================================================

    static final String W = "{\"placeholder\":\"guiwidth\"}";
    static final String H = "{\"placeholder\":\"guiheight\"}";
    // Artwork rectangle, fitted inside the screen at 16:9 (min of width and height*16/9).
    static final String ART_W = "((" + W + "+" + H + "*16/9-abs(" + W + "-" + H + "*16/9))/2)";
    static final String ART_H = "(" + ART_W + "*9/16)";
    static final String ART_X = "((" + W + "-" + ART_W + ")/2)";
    static final String ART_Y = "((" + H + "-" + ART_H + ")/2)";

    static String max(String a, String b) { return "((" + a + "+" + b + "+abs(" + a + "-" + b + "))/2)"; }
    static String round(String e) { return "floor(" + e + "+0.5)"; }
    static String calc(String expr) {
        return "{\"placeholder\":\"calc\",\"values\":{\"expression\":\"" + expr + "\",\"decimal\":\"false\"}}";
    }

    static final String BTN_H = max(round(ART_H + "*" + BUTTON_HEIGHT), String.valueOf(MIN_BUTTON_HEIGHT));
    static final String GAP   = max(round(ART_H + "*" + BUTTON_GAP), String.valueOf(MIN_BUTTON_GAP));
    static final String BTN_W = round(ART_W + "*" + BUTTON_WIDTH);
    static final String BTN_X = round(ART_X + "+" + ART_W + "*" + MENU_CENTER_X + "-" + BTN_W + "/2");
    static final String BTN_Y0 = round(ART_Y + "+" + ART_H + "*" + MENU_TOP);
    static String btnY(int row) { return "(" + BTN_Y0 + "+" + row + "*(" + BTN_H + "+" + GAP + "))"; }
    static final String LABEL_SCALE = max("1", "floor(" + BTN_H + "/" + FONT_SIZE_STEP + ")");
    static final String FOCUS_W = max("3", "floor(" + BTN_H + "/5)");
    // Icon buttons (language, accessibility) follow the button height but stop at 20 GUI units,
    // vanilla's size, because the icons inside them do not scale.
    static final String ICON = "((" + BTN_H + "+" + MAX_ICON + "-abs(" + BTN_H + "-" + MAX_ICON + "))/2)";

    static final String ASSET = "[source:location]allclear:textures/gui/title_screen/";

    // On 1.21.1 the language and accessibility icon buttons use translation keys FancyMenu 3.9.14
    // does not map to names, so it identifies them by position: x and y concatenated, measured on a
    // virtual 1000x1000 screen (language at 376, accessibility at 604). y is 388 (height/4 + 32 + 22 + 84) with NeoForge's
    // Mods button in the menu; 394 is the id Craftoria's layout uses for the same buttons. The named
    // ids are kept for FancyMenu versions that recognise these buttons. Unmatched ids are ignored.
    static final String[] LANGUAGE_IDS = {"mc_titlescreen_language_button", "376388", "376394"};
    static final String[] ACCESSIBILITY_IDS = {"mc_titlescreen_accessibility_button", "604388", "604394"};
    // All Clear Core adds a "replay opening cinematic" icon button 4 units right of accessibility
    // (ClientCinematics.onScreenInit), so FancyMenu knows it by position too: 604 + 20 + 4 = 628.
    static final String[] REPLAY_IDS = {"628388", "628394"};

    // Each slot lists every id its button can have. Mods: NeoForge's own button, or Better ModList's
    // (a Mod Menu port, which replaces it in the full pack). Ids that are not on screen are ignored.
    record MenuButton(String label, String... ids) {}
    static final MenuButton[] MENU = {
            new MenuButton("SINGLEPLAYER", "mc_titlescreen_singleplayer_button"),
            new MenuButton("MULTIPLAYER", "mc_titlescreen_multiplayer_button"),
            new MenuButton("MODS", "forge_titlescreen_mods_button", "modmenu_titlescreen_mods_button"),
            new MenuButton("OPTIONS", "mc_titlescreen_options_button"),
            new MenuButton("QUIT GAME", "mc_titlescreen_quit_button"),
    };

    static String layout() {
        StringBuilder s = new StringBuilder();
        s.append("type = fancymenu_layout\n\n");
        s.append("layout-meta {\n");
        s.append("  identifier = title_screen\n");
        s.append("  render_custom_elements_behind_vanilla = true\n");
        s.append("  last_edited_time = 1795900000000\n");
        s.append("  is_enabled = true\n");
        s.append("  randommode = false\n");
        s.append("  randomgroup = 1\n");
        s.append("  randomonlyfirsttime = false\n");
        s.append("  layout_index = 0\n");
        s.append("  custom_menu_title = All Clear\n");
        s.append("  [loading_requirement_container_meta:allclear_layout_reqs] = [groups:][instances:]\n");
        s.append("}\n\n");

        s.append("menu_background {\n");
        s.append("  instance_identifier = allclear_background_fill\n");
        s.append("  background_type = color_fancymenu\n");
        s.append("  show_background = true\n");
        s.append("  color = ").append(hex(BG_FILL)).append("\n");
        s.append("}\n\n");

        s.append("layout_action_executable_blocks {\n}\n\n");

        // Backdrop (art extended for non-16:9 screens). Its middle region coincides with the art.
        String bx = round(ART_X + "-" + ART_W + "*" + BACKDROP_MARGIN_X);
        String by = round(ART_Y + "-" + ART_H + "*" + BACKDROP_MARGIN_Y);
        String bw = round(ART_W + "*" + (1 + 2 * BACKDROP_MARGIN_X));
        String bh = round(ART_H + "*" + (1 + 2 * BACKDROP_MARGIN_Y));
        s.append(image("allclear_backdrop", ASSET + "backgrounds/backdrop.jpg", bx, by, bw, bh, null, Reqs.none()));

        // Artwork, one variant per size class. Exactly one is visible at a time.
        int[] t = {1600, 2240, 3200}; // art width thresholds between the 1280/1920/2560/3840 variants
        for (int i = 0; i < ART_WIDTHS.length; i++) {
            Reqs r = new Reqs("allclear_art_" + ART_WIDTHS[i] + "_reqs");
            if (i > 0) r.artWiderThan(t[i - 1]);
            if (i < t.length) r.artNotWiderThan(t[i]);
            s.append(image("allclear_art_" + ART_WIDTHS[i], ASSET + "backgrounds/art-" + ART_WIDTHS[i] + ".jpg",
                    round(ART_X), round(ART_Y), round(ART_W), round(ART_H), null, r));
        }

        // Keyboard focus brackets (one pair per button, shown while that button has focus).
        List<String[]> focusables = new ArrayList<>();
        for (int i = 0; i < MENU.length; i++)
            for (String id : MENU[i].ids())
                focusables.add(new String[]{id, BTN_X, btnY(i), BTN_W, BTN_H});
        String[] sec = secondaryRow();
        for (String id : LANGUAGE_IDS) focusables.add(new String[]{id, sec[0], sec[2], ICON, ICON});
        for (String id : ACCESSIBILITY_IDS) focusables.add(new String[]{id, sec[1], sec[2], ICON, ICON});
        for (String id : REPLAY_IDS) focusables.add(new String[]{id, sec[3], sec[2], ICON, ICON});
        for (String[] f : focusables) {
            String gap = "2";
            String y = f[2], h = f[4];
            String lx = "(" + f[1] + "-" + gap + "-" + FOCUS_W + ")";
            String rx = "(" + f[1] + "+" + f[3] + "+" + gap + ")";
            Reqs rl = new Reqs(f[0] + "_focus_l_reqs").focused(f[0]);
            Reqs rr = new Reqs(f[0] + "_focus_r_reqs").focused(f[0]);
            s.append(image(f[0] + "_focus_l", ASSET + "buttons/focus-left.png", lx, y, FOCUS_W, h, 2, rl));
            s.append(image(f[0] + "_focus_r", ASSET + "buttons/focus-right.png", rx, y, FOCUS_W, h, 2, rr));
        }

        // Primary menu: the native buttons, moved and restyled (their behaviour is untouched).
        for (int i = 0; i < MENU.length; i++) {
            String label = "{\"text\":\"" + MENU[i].label() + "\",\"font\":\"" + FONT + "\"}";
            for (String id : MENU[i].ids())
                s.append(vanillaButton(id, label, BTN_X, btnY(i), BTN_W, BTN_H,
                        "buttons/button.png", "buttons/button-hover.png", "buttons/button-disabled.png",
                        BTN_BORDER_X, BTN_BORDER_Y, false));
        }
        // Secondary controls: language and accessibility as small icon buttons under the menu.
        for (String id : LANGUAGE_IDS)
            s.append(vanillaButton(id, null, sec[0], sec[2], ICON, ICON,
                    "buttons/icon-button.png", "buttons/icon-button-hover.png", "buttons/icon-button-disabled.png", 6, 6, false));
        for (String id : ACCESSIBILITY_IDS)
            s.append(vanillaButton(id, null, sec[1], sec[2], ICON, ICON,
                    "buttons/icon-button.png", "buttons/icon-button-hover.png", "buttons/icon-button-disabled.png", 6, 6, false));
        for (String id : REPLAY_IDS)
            s.append(vanillaButton(id, null, sec[3], sec[2], ICON, ICON,
                    "buttons/icon-button.png", "buttons/icon-button-hover.png", "buttons/icon-button-disabled.png", 6, 6, false));

        // Vanilla visuals that conflict with the artwork: logo + edition subtitle, splash, Realms.
        for (String id : new String[]{"minecraft_logo_widget", "minecraft_splash_widget",
                "mc_titlescreen_realms_button", "minecraft_realms_notification_icons_widget"}) {
            s.append(vanillaButton(id, null, null, null, null, null, null, null, null, 5, 5, true));
        }
        // minecraft_branding_widget (version/loader text) and title_screen_copyright_button stay
        // where vanilla puts them, at the bottom corners.
        return s.toString();
    }

    /** x of language button, x of accessibility button, shared y, x of replay button. Centred under the menu. */
    static String[] secondaryRow() {
        String y = "(" + btnY(MENU.length) + "+" + GAP + ")";
        String total = "(3*" + ICON + "+2*" + GAP + ")";
        String x0 = "(" + BTN_X + "+" + BTN_W + "/2-" + total + "/2)";
        return new String[]{round(x0), round(x0 + "+" + ICON + "+" + GAP), y, round(x0 + "+2*(" + ICON + "+" + GAP + ")")};
    }

    static String hex(int argb) {
        return String.format("#%06X%02X", argb & 0xFFFFFF, argb >>> 24);
    }

    /** Requirement container builder (serialised exactly like FancyMenu's RequirementContainer). */
    static class Reqs {
        final String id;
        final List<String> groups = new ArrayList<>(), instances = new ArrayList<>(), lines = new ArrayList<>();
        int n = 0;
        Reqs(String id) { this.id = id; }
        static Reqs none() { return null; }

        String next() { return id + "_" + (n++); }

        void inst(String type, String mode, String group, String value) {
            String rid = next();
            String key = "[loading_requirement:" + type + "][requirement_mode:" + mode + "]"
                    + (group != null ? "[group:" + group + "]" : "") + "[req_id:" + rid + "]";
            lines.add("  " + key + " = " + value);
            if (group == null) instances.add(rid);
        }

        /** Window is big enough to show the art wider than px (art is width- or height-limited). */
        Reqs artWiderThan(int px) {
            inst("fancymenu_loading_requirement_is_window_width_bigger_than", "if", null, String.valueOf(px));
            inst("fancymenu_loading_requirement_is_window_height_bigger_than", "if", null, String.valueOf(px * 9 / 16));
            return this;
        }

        Reqs artNotWiderThan(int px) {
            String gid = next();
            groups.add(gid);
            lines.add("  [loading_requirement_group:" + gid + "] = [group_mode:or]");
            inst("fancymenu_loading_requirement_is_window_width_bigger_than", "if_not", gid, String.valueOf(px));
            inst("fancymenu_loading_requirement_is_window_height_bigger_than", "if_not", gid, String.valueOf(px * 9 / 16));
            return this;
        }

        Reqs focused(String elementId) {
            inst("is_element_focused", "if", null, elementId);
            return this;
        }

        String meta() {
            return "  [loading_requirement_container_meta:" + id + "] = [groups:" + join(groups) + "][instances:" + join(instances) + "]\n";
        }

        static String join(List<String> l) { StringBuilder b = new StringBuilder(); for (String s : l) b.append(s).append(';'); return b.toString(); }
    }

    static String commonElementProps(String type, String id, String x, String y, String w, String h, Reqs reqs, String fade) {
        StringBuilder s = new StringBuilder();
        String reqId = reqs != null ? reqs.id : id + "_reqs";
        s.append("  element_type = ").append(type).append("\n");
        s.append("  instance_identifier = ").append(id).append("\n");
        s.append("  appearance_delay = no_delay\n");
        s.append("  disappearance_delay = no_delay\n");
        s.append("  fade_in_v2 = ").append(fade).append("\n");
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

    static String image(String id, String src, String x, String y, String w, String h, Integer nineSlice, Reqs reqs) {
        StringBuilder s = new StringBuilder("element {\n");
        s.append(commonElementProps("image", id, x, y, w, h, reqs, "no_fading"));
        s.append("  source = ").append(src).append("\n");
        s.append("  repeat_texture = false\n");
        s.append("  nine_slice_texture = ").append(nineSlice != null).append("\n");
        s.append("  nine_slice_texture_border_x = ").append(nineSlice != null ? nineSlice : 5).append("\n");
        s.append("  nine_slice_texture_border_y = ").append(nineSlice != null ? nineSlice : 5).append("\n");
        s.append("  restart_animated_on_menu_load = false\n");
        s.append("  image_tint = #FFFFFF\n");
        s.append("  rounding_radius_top_left = 0.0\n");
        s.append("  rounding_radius_top_right = 0.0\n");
        s.append("  rounding_radius_bottom_right = 0.0\n");
        s.append("  rounding_radius_bottom_left = 0.0\n");
        s.append("}\n\n");
        return s.toString();
    }

    static String vanillaButton(String id, String label, String x, String y, String w, String h,
                                String tex, String texHover, String texOff, int borderX, int borderY, boolean hidden) {
        StringBuilder s = new StringBuilder("vanilla_button {\n");
        s.append("  button_element_executable_block_identifier = ").append(id).append("_actions\n");
        s.append("  [executable_block:").append(id).append("_actions][type:generic] = [executables:]\n");
        if (tex != null) {
            s.append("  backgroundnormal = ").append(ASSET).append(tex).append("\n");
            s.append("  backgroundhovered = ").append(ASSET).append(texHover).append("\n");
            s.append("  background_texture_inactive = ").append(ASSET).append(texOff).append("\n");
        }
        s.append("  underline_label_on_hover = false\n");
        s.append("  transparent_background = false\n");
        s.append("  restartbackgroundanimations = true\n");
        s.append("  nine_slice_custom_background = ").append(tex != null).append("\n");
        if (label != null) s.append("  label = ").append(label).append("\n");
        s.append("  navigatable = true\n");
        s.append("  widget_active_state_requirement_container_identifier = ").append(id).append("_active_reqs\n");
        s.append("  [loading_requirement_container_meta:").append(id).append("_active_reqs] = [groups:][instances:]\n");
        s.append("  is_template = false\n");
        s.append("  template_apply_width = false\n");
        s.append("  template_apply_height = false\n");
        s.append("  template_apply_posx = false\n");
        s.append("  template_apply_posy = false\n");
        s.append("  template_apply_opacity = false\n");
        s.append("  template_apply_visibility = false\n");
        s.append("  template_apply_label = false\n");
        s.append("  template_share_with = buttons\n");
        s.append("  nine_slice_slider_handle = false\n");
        s.append(commonElementProps("vanilla_button", id, x, y, w, h, null, "no_fading"));
        if (label != null) {
            s.append("  label_base_color = ").append(LABEL_COLOR).append("\n");
            s.append("  label_hover_color = ").append(LABEL_HOVER_COLOR).append("\n");
            s.append("  label_scale = ").append(calc(LABEL_SCALE)).append("\n");
            s.append("  label_shadow = false\n");
        } else {
            s.append("  label_scale = 1.0\n");
            s.append("  label_shadow = true\n");
        }
        s.append("  nine_slice_border_x = ").append(borderX).append("\n");
        s.append("  nine_slice_border_y = ").append(borderY).append("\n");
        s.append("  nine_slice_slider_handle_border_x = 5\n");
        s.append("  nine_slice_slider_handle_border_y = 5\n");
        s.append("  automated_button_clicks = 0\n");
        s.append("  is_hidden = ").append(hidden).append("\n");
        s.append("}\n\n");
        return s.toString();
    }
}

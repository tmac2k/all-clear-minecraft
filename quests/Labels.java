import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Text pictures for the quest book: a title tab over each section plate, and a banner over each story page.
 * FTB Quests has no text on the page itself, so the build paints these as PNGs into the mod's textures
 * (design feedback, Dec 4: every grouping says what it's about). Our own 5x7 pixel font, drawn at 3x so it
 * stays crisp when the book scales it.
 */
final class Labels {
    private Labels() {}

    /** Texture folder (inside the mod) and its resource path. */
    static final String DIR = "textures/gui/quests/labels/";
    static final String RES = "allclear:" + DIR;
    /** Pixels per font pixel in the PNG. */
    private static final int S = 3;

    /** A picture to paint: its file name, text, colour, and whether it's a big banner or a section tab. */
    record Label(String name, String text, int rgb, boolean banner) {
        /** Width over height of the painted picture, so the page can size it without stretching. */
        double aspect() { return (double) width(text, banner) / height(banner); }
    }

    /** Section colours, by band texture (tools/textures/PaintBookArt.java). */
    static int colourFor(String texture) {
        if (texture.contains("amber")) return 0xF0A060;
        if (texture.contains("cradle")) return 0xFFA766;
        if (texture.contains("vigil")) return 0x8FE39A;
        if (texture.contains("slate")) return 0xC3CED8;
        return 0xBFE3FF;   // cyan, and anything new
    }

    // ------------------------------------------------------------------ font

    private static final Map<Character, String[]> FONT = new HashMap<>();
    private static void g(char c, String... rows) { FONT.put(c, rows); }
    static {
        g('A', ".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        g('B', "####.", "#...#", "#...#", "####.", "#...#", "#...#", "####.");
        g('C', ".###.", "#...#", "#....", "#....", "#....", "#...#", ".###.");
        g('D', "####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####.");
        g('E', "#####", "#....", "#....", "####.", "#....", "#....", "#####");
        g('F', "#####", "#....", "#....", "####.", "#....", "#....", "#....");
        g('G', ".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".####");
        g('H', "#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        g('I', "###", ".#.", ".#.", ".#.", ".#.", ".#.", "###");
        g('J', "..###", "...#.", "...#.", "...#.", "#..#.", "#..#.", ".##..");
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
        g('W', "#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#.");
        g('X', "#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#");
        g('Y', "#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#..");
        g('Z', "#####", "....#", "...#.", "..#..", ".#...", "#....", "#####");
        g('0', ".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###.");
        g('1', ".#.", "##.", ".#.", ".#.", ".#.", ".#.", "###");
        g('2', ".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####");
        g('3', "####.", "....#", "....#", ".###.", "....#", "....#", "####.");
        g('4', "...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#.");
        g('5', "#####", "#....", "####.", "....#", "....#", "#...#", ".###.");
        g('6', ".###.", "#....", "#....", "####.", "#...#", "#...#", ".###.");
        g('7', "#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#...");
        g('8', ".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###.");
        g('9', ".###.", "#...#", "#...#", ".####", "....#", "....#", ".###.");
        g(' ', "..", "..", "..", "..", "..", "..", "..");
        g(':', ".", "#", ".", ".", ".", "#", ".");
        g('.', ".", ".", ".", ".", ".", ".", "#");
        g(',', "..", "..", "..", "..", "..", ".#", "#.");
        g('\'', "#", "#", ".", ".", ".", ".", ".");
        g('-', "...", "...", "...", "###", "...", "...", "...");
        g('!', "#", "#", "#", "#", "#", ".", "#");
        g('?', ".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#..");
        g('&', ".##..", "#..#.", "#.#..", ".#...", "#.#.#", "#..#.", ".##.#");
    }

    private static String[] glyph(char c) {
        String[] r = FONT.get(Character.toUpperCase(c));
        if (r == null) throw new IllegalArgumentException("no glyph for '" + c + "'");
        return r;
    }

    /** Font pixels per glyph pixel: banners are drawn twice the size of tabs. */
    private static int scale(boolean banner) { return banner ? 2 : 1; }
    private static int pad(boolean banner) { return banner ? 6 : 4; }

    private static int textWidth(String text) {
        int w = 0;
        for (char c : text.toCharArray()) w += glyph(c)[0].length() + 1;
        return w - 1;
    }
    /** In font pixels, before the 3x. */
    static int width(String text, boolean banner) { return textWidth(text) * scale(banner) + 2 * pad(banner); }
    static int height(boolean banner) { return 7 * scale(banner) + 2 * pad(banner) - (banner ? 0 : 1); }

    // ------------------------------------------------------------------ painting

    static void paint(Label l, Path dir) throws IOException {
        boolean big = l.banner();
        int k = scale(big), w = width(l.text(), big), h = height(big);
        int[][] px = new int[h][w];   // ARGB in font pixels
        Color c = new Color(l.rgb());
        int edge = argb(150, c), fill = argb(big ? 0 : 200, new Color(0x10151C)), shadow = argb(230, new Color(0x05070A));
        int text = argb(255, c), light = argb(255, c.brighter());

        if (!big) {
            // A dark tab with a thin edge in the section's colour, corners cut so it reads as a label, not a block.
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                boolean corner = (x == 0 || x == w - 1) && (y == 0 || y == h - 1);
                if (corner) continue;
                boolean border = x == 0 || y == 0 || x == w - 1 || y == h - 1;
                px[y][x] = border ? edge : fill;
            }
        }
        // Text: banners get a two-tone face and a hard drop shadow; tabs a one-pixel shadow.
        int ox = pad(big), oy = pad(big) - (big ? 0 : 0);
        for (int pass = 0; pass < 2; pass++) {
            int cx = ox;
            for (char ch : l.text().toCharArray()) {
                String[] gl = glyph(ch);
                for (int gy = 0; gy < 7; gy++) for (int gx = 0; gx < gl[gy].length(); gx++) {
                    if (gl[gy].charAt(gx) != '#') continue;
                    for (int sy = 0; sy < k; sy++) for (int sx = 0; sx < k; sx++) {
                        int x = cx + gx * k + sx, y = oy + gy * k + sy;
                        if (pass == 0) {
                            int d = big ? 2 : 1;
                            if (y + d < h && x + d < w) px[y + d][x + d] = shadow;
                        } else {
                            px[y][x] = big && gy < 3 ? light : text;
                        }
                    }
                }
                cx += (gl[0].length() + 1) * k;
            }
        }

        BufferedImage img = new BufferedImage(w * S, h * S, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h * S; y++) for (int x = 0; x < w * S; x++) img.setRGB(x, y, px[y / S][x / S]);
        Files.createDirectories(dir);
        ImageIO.write(img, "png", dir.resolve(l.name() + ".png").toFile());
    }

    private static int argb(int a, Color c) { return (a << 24) | (c.getRGB() & 0xFFFFFF); }
}

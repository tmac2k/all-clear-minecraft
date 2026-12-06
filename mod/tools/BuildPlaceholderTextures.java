// Builds the placeholder textures for the mobs, items and blocks added after v0.1 (Facsimile face
// light, the five crew, the blank, the wound seam, scent mask, crew patches, STEWARD bolt,
// crew pod, the "masked" effect icon). Every one of them is a stand-in until its "Looks" step.
//
// Run from the repo root:   java mod/tools/BuildPlaceholderTextures.java
// Optional arg: a folder for enlarged previews (default: none).
//
// Inputs it reads: the existing Facsimile settler/android textures (to add the face light) and
// skins/all-clear-player.png (the crew wear the player's suit).

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

public class BuildPlaceholderTextures {
    static final String ASSETS = "mod/src/main/resources/assets/allclear/textures/";
    static File previews;

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            previews = new File(args[0]);
            previews.mkdirs();
        }
        // The Facsimile skins are final now (BuildMobModels.java, F8).
        crew();
        blank();
        seam();
        scentMask();
        patches();
        bolt();
        pod();
        maskedIcon();
        System.out.println("Done.");
    }

    // ---------------------------------------------------------------- helpers

    static BufferedImage read(String path) throws Exception {
        BufferedImage src = ImageIO.read(new File(path));
        BufferedImage img = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        img.getGraphics().drawImage(src, 0, 0, null);
        return img;
    }

    static BufferedImage blankImage(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    static void write(BufferedImage img, String rel) throws Exception {
        File out = new File(ASSETS + rel);
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        if (previews != null) {
            int s = Math.max(1, 512 / img.getWidth());
            BufferedImage big = new BufferedImage(img.getWidth() * s, img.getHeight() * s, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < big.getHeight(); y++)
                for (int x = 0; x < big.getWidth(); x++) {
                    int c = img.getRGB(x / s, y / s);
                    // checkerboard behind transparency
                    int bg = ((x / 8 + y / 8) % 2 == 0) ? 0xFF3A3A40 : 0xFF2C2C32;
                    big.setRGB(x, y, blend(bg, c));
                }
            ImageIO.write(big, "png", new File(previews, rel.replace('/', '_')));
        }
        System.out.println("Wrote " + out);
    }

    static int blend(int bg, int fg) {
        int a = fg >>> 24;
        if (a == 255) return fg;
        int r = ((fg >> 16 & 255) * a + (bg >> 16 & 255) * (255 - a)) / 255;
        int g = ((fg >> 8 & 255) * a + (bg >> 8 & 255) * (255 - a)) / 255;
        int b = ((fg & 255) * a + (bg & 255) * (255 - a)) / 255;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    static int rgb(int hex) {
        return 0xFF000000 | hex;
    }

    static int argb(int a, int hex) {
        return a << 24 | hex;
    }

    static int shade(int c, float f) {
        int r = Math.min(255, Math.round((c >> 16 & 255) * f));
        int g = Math.min(255, Math.round((c >> 8 & 255) * f));
        int b = Math.min(255, Math.round((c & 255) * f));
        return (c & 0xFF000000) | r << 16 | g << 8 | b;
    }

    static void fill(BufferedImage img, int x0, int y0, int w, int h, int c) {
        for (int y = y0; y < y0 + h; y++)
            for (int x = x0; x < x0 + w; x++) img.setRGB(x, y, c);
    }

    static float luma(int c) {
        return 0.299F * (c >> 16 & 255) + 0.587F * (c >> 8 & 255) + 0.114F * (c & 255);
    }

    // ---------------------------------------------------------------- Facsimile face light (F4)

    /** White hex light, painted in the unused 8×8 at (56,0). The face panels open to show it. */
    static void paintHexLight(BufferedImage img, boolean glow) {
        int[] hex = {
                0b00111100,
                0b01100110,
                0b11011011,
                0b10111101,
                0b10111101,
                0b11011011,
                0b01100110,
                0b00111100};
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) {
                boolean line = (hex[y] >> (7 - x) & 1) == 1;
                int c = line ? rgb(0xFFFFFF) : rgb(0xBFF4FF);
                img.setRGB(56 + x, y, glow ? c : c);
            }
    }

    static void faceLight(String name) throws Exception {
        BufferedImage tex = read(ASSETS + "entity/" + name + ".png");
        paintHexLight(tex, false);
        write(tex, "entity/" + name + ".png");
        BufferedImage glow = read(ASSETS + "entity/" + name + "_glowmask.png");
        paintHexLight(glow, true);
        write(glow, "entity/" + name + "_glowmask.png");
    }

    static void fillHair(BufferedImage img, int x0, int y0, int w, int h, int[] pal, Random rnd, int rows) {
        for (int y = 0; y < Math.min(h, rows); y++)
            for (int x = 0; x < w; x++) img.setRGB(x0 + x, y0 + y, wave(pal, x, y, rnd));
    }

    /** Diagonal light/dark bands so the hair reads as wavy. */
    static int wave(int[] pal, int x, int y, Random rnd) {
        int band = ((x + y * 2) / 2 + (y % 3 == 0 ? 1 : 0)) % pal.length;
        if (rnd.nextInt(6) == 0) band = Math.max(0, band - 1);
        return pal[band];
    }

    // ---------------------------------------------------------------- crew (W1)

    /** The player suit without the helmet; five different hair colours and skin tones. */
    static void crew() throws Exception {
        int[][] hairs = {
                {0x1E1612, 0x2B201A, 0x3A2C24},   // 1 dark
                {0xC9A35A, 0xDDB96C, 0xEBCC85},   // 2 blond
                {0x5B3A22, 0x6E4A2E, 0x84593A},   // 3 brown
                {0x8C3A1E, 0xA44A28, 0xB95E36},   // 4 auburn
                {0x2A2A2E, 0x3A3A40, 0x55555C},   // 5 black, graying
        };
        int[] skins = {0xC68C64, 0xF0C8A8, 0xA8744E, 0xE8B894, 0x7A5038};
        BufferedImage player = read("skins/all-clear-player.png");
        for (int i = 0; i < 5; i++) {
            BufferedImage tex = read("skins/all-clear-player.png");
            // No helmet: clear the whole hat layer.
            fill(tex, 32, 0, 32, 16, 0);
            for (int y = 0; y < 16; y++)
                for (int x = 0; x < 32; x++) {
                    int c = player.getRGB(x, y);
                    if ((c >>> 24) == 0) continue;
                    int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
                    float l = luma(c);
                    boolean hairLike = l < 95 && r >= b && r - b < 70;
                    boolean skinLike = l >= 95 && r > g && g > b && r - b > 40 && r > 150;
                    if (hairLike) {
                        int[] pal = hairs[i];
                        int idx = l < 55 ? 0 : (l < 75 ? 1 : 2);
                        tex.setRGB(x, y, rgb(pal[idx]));
                    } else if (skinLike) {
                        float f = l / 175F;
                        tex.setRGB(x, y, shade(rgb(skins[i]), Math.max(0.75F, Math.min(1.15F, f))));
                    }
                }
            crewHair(tex, i, hairs[i]);
            crewEyelids(tex);
            // Keep the space at (56,0) clear (shared model has the Facsimile face-light plane there).
            write(tex, "entity/crew_" + (i + 1) + ".png");
        }
    }

    /**
     * Hair that stands off the head on the hat layer (the model draws it 0.5px out), one cut per
     * crew member: 1 short crop, 2 side-swept fringe, 3 tousled, 4 long to the collar, 5 receding.
     * Hat box at (32,0): top (40,0), right side (32,8, back at column 0), front (40,8),
     * left side (48,8, back at column 7), back (56,8). Each face is 8x8.
     */
    static void crewHair(BufferedImage tex, int crew, int[] pal) {
        Random rnd = new Random(4100 + crew);
        // Rows of hair, per face. side[r] = how many columns from the back are hair on row r.
        int[][] sides = {
                {8, 8, 8, 3, 2, 0, 0, 0},
                {8, 8, 8, 4, 3, 2, 0, 0},
                {8, 8, 5, 4, 2, 1, 0, 0},
                {8, 8, 8, 5, 5, 4, 4, 3},
                {5, 4, 3, 3, 2, 0, 0, 0},
        };
        int[] backRows = {5, 6, 5, 8, 4};
        // Front fringe, one string per row: '#' hair, '.' none (column 0 is the crew member's right).
        String[][] fringes = {
                {"########", "##....##"},
                {"########", "#####..#", "###....."},
                {"###.##.#", "#.....#."},
                {"########", "##....##", "#......#", "#......#"},
                {"#......#"},
        };
        // Top: all hair (crew 5 thins out at the front).
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) {
                if (crew == 4 && y >= 6 && x >= 2 && x <= 5 && (x + y) % 2 == 0) continue;
                tex.setRGB(40 + x, y, hairPix(pal, rnd, crew, 0));
            }
        for (int r = 0; r < 8; r++) {
            int n = sides[crew][r];
            for (int c = 0; c < n; c++) {
                tex.setRGB(32 + c, 8 + r, hairPix(pal, rnd, crew, r));       // right: back is column 0
                tex.setRGB(48 + 7 - c, 8 + r, hairPix(pal, rnd, crew, r));   // left: back is column 7
            }
        }
        for (int r = 0; r < backRows[crew]; r++)
            for (int x = 0; x < 8; x++) {
                // Ragged bottom edge on the last row.
                if (r == backRows[crew] - 1 && r < 7 && (x + crew) % 3 == 0) continue;
                tex.setRGB(56 + x, 8 + r, hairPix(pal, rnd, crew, r));
            }
        String[] fr = fringes[crew];
        for (int r = 0; r < fr.length; r++)
            for (int x = 0; x < 8; x++)
                if (fr[r].charAt(x) == '#') tex.setRGB(40 + x, 8 + r, hairPix(pal, rnd, crew, r));
    }

    /** A hair pixel: palette with noise, darker further down the head; crew 5 has gray strands. */
    static int hairPix(int[] pal, Random rnd, int crew, int row) {
        int c = rgb(pal[Math.min(2, rnd.nextInt(3))]);
        if (crew == 4 && rnd.nextInt(3) == 0) c = rgb(0x8A8A90);
        return shade(c, 1.08F - row * 0.04F);
    }

    /**
     * Closed eyelids at (0,0), 6x1, for the model's "eyelids" plane over the eye row (face row 4,
     * columns 1-6). Skin from between the eyes, lash corners darker.
     */
    static void crewEyelids(BufferedImage tex) {
        int skin = tex.getRGB(11, 11);
        float[] f = {0.6F, 0.86F, 1.0F, 1.0F, 0.86F, 0.6F};
        for (int k = 0; k < 6; k++) tex.setRGB(k, 0, shade(skin, f[k]));
    }

    // ---------------------------------------------------------------- blank (B1)

    static void blank() throws Exception {
        BufferedImage tex = blankImage(64, 64);
        Random rnd = new Random(7);
        // Paint every used area of the player layout a soft white, faces slightly shaded by side.
        int[][] boxes = {{0, 0, 8, 8, 8}, {16, 16, 8, 12, 4}, {40, 16, 4, 12, 4}, {32, 48, 4, 12, 4},
                {0, 16, 4, 12, 4}, {16, 48, 4, 12, 4}};
        for (int[] b : boxes) {
            int u = b[0], v = b[1], w = b[2], h = b[3], d = b[4];
            fill(tex, u + d, v, w, d, rgb(0xFBFBFA));             // top
            fill(tex, u + d + w, v, w, d, rgb(0xD8DBDE));         // bottom
            fill(tex, u, v + d, d, h, rgb(0xE6E8EA));             // right
            fill(tex, u + d, v + d, w, h, rgb(0xF4F5F6));         // front
            fill(tex, u + d + w, v + d, d, h, rgb(0xE6E8EA));     // left
            fill(tex, u + d + w + d, v + d, w, h, rgb(0xEDEEEF)); // back
        }
        for (int i = 0; i < 120; i++) {
            int x = rnd.nextInt(64), y = rnd.nextInt(64);
            int c = tex.getRGB(x, y);
            if ((c >>> 24) != 0) tex.setRGB(x, y, shade(c, 0.97F));
        }
        write(tex, "entity/blank.png");
    }

    // ---------------------------------------------------------------- wound seam (F3)

    /** A clean seam across the back of the right hand: a dark line with a metal glint, no blood. */
    static void seam() throws Exception {
        BufferedImage tex = blankImage(64, 64);
        // Right arm box at (40,16), 4x12x4. Front face (44,20)-(47,31); outer side (40,20)-(43,31).
        int y = 29;
        for (int x = 44; x < 48; x++) {
            tex.setRGB(x, y, rgb(0x3C4045));
            tex.setRGB(x, y + 1, rgb(0xB8C4CC));
        }
        for (int x = 40; x < 44; x++) {
            tex.setRGB(x, y, rgb(0x3C4045));
            tex.setRGB(x, y + 1, rgb(0xB8C4CC));
        }
        tex.setRGB(46, y - 1, rgb(0x3C4045)); // a small jog in the line
        write(tex, "entity/facsimile_seam.png");
    }

    // ---------------------------------------------------------------- items

    static void scentMask() throws Exception {
        BufferedImage tex = blankImage(16, 16);
        Random rnd = new Random(3);
        int[] mud = {rgb(0x4A3626), rgb(0x5C4430), rgb(0x6E533B), rgb(0x7F6248)};
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double dx = (x - 7.5) / 6.5, dy = (y - 8.5) / 5.5;
                if (dx * dx + dy * dy <= 1.0) {
                    int i = Math.min(3, Math.max(0, (int) ((1 - dy) * 1.6) + rnd.nextInt(2) - 1));
                    tex.setRGB(x, y, mud[i]);
                }
            }
        // Leaf bits.
        int[][] leaves = {{4, 6}, {5, 6}, {9, 5}, {10, 5}, {10, 6}, {7, 10}, {12, 9}, {3, 10}};
        for (int[] p : leaves) tex.setRGB(p[0], p[1], rnd.nextBoolean() ? rgb(0x4F7A2E) : rgb(0x6A9A3A));
        tex.setRGB(6, 4, rgb(0x8E7458));
        write(tex, "item/scent_mask.png");
    }

    static final int[][] DIGITS = {
            {0b010, 0b110, 0b010, 0b010, 0b111},
            {0b110, 0b001, 0b010, 0b100, 0b111},
            {0b110, 0b001, 0b010, 0b001, 0b110},
            {0b101, 0b101, 0b111, 0b001, 0b001},
            {0b111, 0b100, 0b110, 0b001, 0b110}};

    /** Round orange-trimmed PILGRIM patch with the crew number, scorched at one edge. */
    static void patches() throws Exception {
        for (int n = 1; n <= 5; n++) {
            BufferedImage tex = blankImage(16, 16);
            for (int y = 0; y < 16; y++)
                for (int x = 0; x < 16; x++) {
                    double d = Math.hypot(x - 7.5, y - 7.5);
                    if (d <= 7.2) tex.setRGB(x, y, rgb(0xE8742A));
                    if (d <= 5.9) tex.setRGB(x, y, rgb(0xEDEBE6));
                }
            int[] g = DIGITS[n - 1];
            for (int y = 0; y < 5; y++)
                for (int x = 0; x < 3; x++)
                    if ((g[y] >> (2 - x) & 1) == 1) tex.setRGB(6 + x, 5 + y, rgb(0x2E3440));
            // A little star over the number, and scorch marks.
            tex.setRGB(7, 3, rgb(0xE8742A));
            int[][] scorch = {{12, 11}, {13, 10}, {11, 12}, {12, 12}, {13, 11}, {10, 13}};
            for (int[] p : scorch) tex.setRGB(p[0], p[1], rgb(0x3A2A20));
            write(tex, "item/crew_patch_" + n + ".png");
        }
    }

    static void bolt() throws Exception {
        BufferedImage tex = blankImage(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (d <= 2.0) tex.setRGB(x, y, rgb(0xFFFFFF));
                else if (d <= 3.5) tex.setRGB(x, y, rgb(0x9FF0FF));
                else if (d <= 5.0) tex.setRGB(x, y, argb(120, 0x4FD8F0));
            }
        write(tex, "item/steward_bolt.png");
    }

    // ---------------------------------------------------------------- crew pod block (W2)

    static void pod() throws Exception {
        BufferedImage frame = blankImage(16, 16);
        fill(frame, 0, 0, 16, 16, rgb(0xDADFE3));
        for (int i = 0; i < 16; i++) {
            frame.setRGB(i, 0, rgb(0xF4F6F7));
            frame.setRGB(i, 15, rgb(0xA9B1B8));
            frame.setRGB(0, i, rgb(0xF4F6F7));
            frame.setRGB(15, i, rgb(0xA9B1B8));
        }
        // Cyan light strip and a hex.
        fill(frame, 3, 7, 10, 2, rgb(0x8FF0FF));
        frame.setRGB(7, 4, rgb(0x6FC8D8));
        frame.setRGB(8, 4, rgb(0x6FC8D8));
        frame.setRGB(6, 5, rgb(0x6FC8D8));
        frame.setRGB(9, 5, rgb(0x6FC8D8));
        write(frame, "block/crew_pod_frame.png");

        BufferedImage glass = blankImage(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) glass.setRGB(x, y, argb(70, 0xCFF6FF));
        for (int i = 2; i < 7; i++) glass.setRGB(i, 9 - i, argb(150, 0xFFFFFF)); // glint
        for (int i = 0; i < 16; i++) {
            glass.setRGB(i, 0, argb(200, 0xBFEFFF));
            glass.setRGB(i, 15, argb(200, 0xBFEFFF));
        }
        write(glass, "block/crew_pod_glass.png");
    }

    static void maskedIcon() throws Exception {
        BufferedImage tex = blankImage(18, 18);
        // A smear of mud with a leaf.
        for (int y = 0; y < 18; y++)
            for (int x = 0; x < 18; x++) {
                double dx = (x - 8.5) / 7.0, dy = (y - 9.5) / 5.0;
                if (dx * dx + dy * dy <= 1.0) tex.setRGB(x, y, (x + y) % 3 == 0 ? rgb(0x5C4430) : rgb(0x6E533B));
            }
        int[][] leaf = {{11, 5}, {12, 5}, {12, 4}, {13, 4}, {13, 3}, {11, 6}};
        for (int[] p : leaf) tex.setRGB(p[0], p[1], rgb(0x5E8C34));
        write(tex, "mob_effect/masked.png");
    }
}

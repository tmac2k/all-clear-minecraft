import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Paints the First Settlers (docs/first-settlers-spec.md section 2): the settlement settlers' white robe and
 * powder-blue apron, gone old, on the vanilla villager layout. One face for all of them, with a villager's large
 * nose or without; the three skins differ in stains, patches and mends only. Skin, hair, robe and apron colours are taken from facsimile_settler_1.png.
 *
 * Each skin comes with the nose and as _flat, with the nose's pixels left clear so the model's nose isn't drawn.
 * Each of those is written twice. first_settler_N.png is for Fresh Animations: a bare face, with the eyes, brows and
 * mouth in the spot it draws its moving pieces from (13-21, 19-24). first_settler_N_still.png has the same face
 * painted on the head, for the plain villager model.
 *
 * _asleep has the eyes shut, for both models: worn only in bed.
 *
 * No orange (the crew's), no green glow, no cyan. Fixed seeds, so every run gives the same pixels.
 *
 *   java tools/textures/PaintFirstSettler.java mod/src/main/resources/assets/allclear
 */
public class PaintFirstSettler {
    static final int SKIN = 0xEAC8A4, HAIR = 0x6B4A30, HAIR_DARK = 0x54391F, ROBE = 0xE6DEC9, HEM = 0x9B8768,
            APRON = 0x9DB5CB, SEAM = 0x74899E, VEIN = 0x9A9088, BROW = 0x5B3F29, PUPIL = 0x2A1E16, MOUTH = 0x9A5C4C, NAIL = 0xD9AE90;

    static BufferedImage img;
    static Random rnd;

    public static void main(String[] args) throws IOException {
        File dir = new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear", "textures/entity");
        for (int v = 0; v < 3; v++) {
            img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            rnd = new Random(4100);          // the person: the same pixels every time
            head();
            limbs();
            rnd = new Random(4200 + v);      // the clothes
            clothes(v);
            movingFace();
            save(dir, v, "");
            asleep(false);
            save(dir, v, "_asleep");
            movingFace();
            stillFace();
            save(dir, v, "_still");
            asleep(true);
            save(dir, v, "_asleep_still");
        }
    }

/** Writes the skin with its nose, then without. */
static void save(File dir, int v, String kind) throws IOException {
    ImageIO.write(img, "png", new File(dir, "first_settler_" + (v + 1) + kind + ".png"));
    int[] nose = img.getRGB(24, 0, 8, 6, null, 0, 8);
    img.setRGB(24, 0, 8, 6, new int[48], 0, 8);
    ImageIO.write(img, "png", new File(dir, "first_settler_" + (v + 1) + "_flat" + kind + ".png"));
    img.setRGB(24, 0, 8, 6, nose, 0, 8);
}

/** Head box: 8 wide, 10 tall, 8 deep at (0,0); nose at (24,0); hair relief on the hat box at (32,0). */
    static void head() {
        fill(8, 0, 8, 8, HAIR, 6);
        fill(16, 0, 8, 8, SKIN, 4);
        fill(0, 8, 32, 10, SKIN, 5);
        // Hair cut at home: a different length in every column.
        int[] right = {8, 8, 7, 8, 6, 5, 6, 4}, front = {3, 2, 2, 1, 2, 2, 1, 3}, left = {4, 5, 5, 7, 6, 8, 7, 8}, back = {8, 9, 8, 8, 9, 7, 8, 9};
        for (int x = 0; x < 8; x++) {
            hair(x, right[x], 0);
            hair(8 + x, front[x], 0);
            hair(16 + x, left[x], 0);
            hair(24 + x, back[x], 0);
            // The raised layer is shorter, so the ends look ragged.
            hair(32 + x, right[x] - 2 - x % 2, 0);
            hair(40 + x, Math.max(0, front[x] - 1), 0);
            hair(48 + x, left[x] - 2 - x % 2, 0);
            hair(56 + x, back[x] - 2 - x % 3, 0);
        }
        fill(40, 0, 8, 8, HAIR, 8);
        // Grey veins up from the neck: what's left of the Restless they were grown from.
        for (int[] p : new int[][]{{8, 17}, {8, 16}, {9, 17}, {15, 17}, {15, 16}, {15, 15}, {6, 17}, {6, 16}, {5, 15}, {17, 17}, {18, 16}, {18, 15}})
            px(p[0], p[1], mix(SKIN, VEIN, 0.55));
        fill(24, 0, 8, 6, darker(SKIN, 0.96), 4);   // nose
    }

    static void hair(int x, int len, int from) {
        for (int y = from; y < len; y++) px(x, 8 + y, jitter((x + y) % 3 == 0 ? HAIR_DARK : HAIR, 6));
    }

    /** Bare feet and shins on the legs at (0,22). */
    static void limbs() {
        fill(4, 22, 4, 4, ROBE, 4);
        fill(8, 22, 4, 4, darker(SKIN, 0.82), 6);
        fill(0, 26, 16, 12, SKIN, 6);
        for (int x = 4; x < 8; x++) if (x % 2 == 0) px(x, 37, NAIL);
        for (int x = 0; x < 16; x++) if (rnd.nextInt(3) > 0) px(x, 37, mix(SKIN, HEM, 0.5));   // dust
        px(5, 34, mix(SKIN, VEIN, 0.5)); px(6, 35, mix(SKIN, VEIN, 0.4));
    }

    static void clothes(int v) {
        // Undershirt (body box at 16,20), open at the neck.
        fill(22, 20, 16, 6, ROBE, 5);
        fill(16, 26, 28, 12, ROBE, 5);
        fill(24, 21, 4, 5, SKIN, 4);
        px(25, 26, SKIN); px(26, 26, SKIN);
        px(24, 25, mix(SKIN, VEIN, 0.5)); px(27, 24, mix(SKIN, VEIN, 0.5));

        // Robe (coat box at 0,38: sides 6, front 8, back 8 wide, 20 tall), worn thin and yellow toward the hem.
        fill(6, 38, 8, 6, ROBE, 5);
        fill(14, 38, 8, 6, darker(ROBE, 0.8), 5);
        fill(7, 38, 6, 6, ROBE, 4);
        for (int y = 44; y < 64; y++)
            for (int x = 0; x < 28; x++) {
                double low = Math.max(0, (y - 55) / 9.0);
                int c = mix(ROBE, HEM, low * low * 0.75);
                if (x % 7 == 3) c = darker(c, 0.94);       // folds
                px(x, y, jitter(c, 6));
            }
        for (int x = 0; x < 28; x++) if (rnd.nextInt(3) == 0) px(x, 63, 0, 0);   // frayed

        // Sleeves (arms at 44,22) and forearms (40,38).
        fill(48, 22, 8, 4, ROBE, 5);
        fill(44, 26, 16, 8, ROBE, 6);
        for (int x = 44; x < 60; x++) px(x, 33, darker(ROBE, 0.86));
        fill(44, 38, 16, 4, ROBE, 5);
        fill(40, 42, 24, 4, ROBE, 6);
        // Hands tucked up the sleeves: the two cuffs meet, one over the other.
        for (int y = 38; y < 46; y++) { px(48, y, darker(ROBE, 0.7)); px(47, y, darker(ROBE, 0.88)); }

        // The apron: the settlers', same place, washed out. Bib, waist seam, skirt; ties round the back.
        for (int y = 46; y < 60; y++)
            for (int x = 7; x < 13; x++) px(x, y, jitter(mix(APRON, ROBE, y > 56 ? 0.25 : 0.1), 6));
        for (int x = 0; x < 28; x++) px(x, 51, jitter(x >= 7 && x < 13 ? SEAM : mix(APRON, SEAM, 0.3), 5));
        px(7, 45, APRON); px(12, 45, APRON); px(7, 44, APRON); px(12, 44, APRON);
        px(23, 52, APRON); px(24, 53, APRON); px(25, 52, APRON);

        // What tells one skin from another.
        switch (v) {
            case 0 -> { mend(8, 53, 4); patch(16, 55, 3, 3, 0xCDBE9C); stain(2, 58); }
            case 1 -> { patch(9, 53, 3, 4, 0x8398AE); patch(21, 57, 4, 3, 0xD2C6A8); stain(17, 60); }
            default -> { patch(7, 56, 3, 3, 0xC6B795); patch(1, 53, 3, 4, 0xC6B795); stain(9, 53); stain(24, 59); }
        }
    }

    /** A tear sewn shut: one dark line, a stitch across every other pixel of it. */
    static void mend(int x, int y, int len) {
        for (int i = 0; i < len; i++) px(x + i, y + i / 2, SEAM);
        for (int i = 0; i < len; i += 2) px(x + i, y + i / 2 + 1, mix(APRON, SEAM, 0.45));
    }

    static void patch(int x, int y, int w, int h, int c) {
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++) px(x + i, y + j, jitter(i == 0 || j == 0 ? darker(c, 0.86) : c, 4));
    }

    static void stain(int x, int y) {
        for (int j = 0; j < 3; j++)
            for (int i = 0; i < 4; i++) if (rnd.nextInt(4) > 0) px(x + i, y + j, mix(img.getRGB(x + i, y + j), 0x7E6A4C, 0.35));
    }

    /** Brows (14-20, 20), pupils (15 and 18, 21), whites (14 and 18, 22), mouth (15, 23): the moving pieces. */
    static void movingFace() {
        for (int x = 14; x < 20; x++) if (x != 16 && x != 17) px(x, 20, BROW);
        px(15, 21, PUPIL); px(18, 21, PUPIL);
        for (int x : new int[]{14, 15, 18, 19}) px(x, 22, 0xF6F3EC);
        px(16, 23, MOUTH); px(17, 23, MOUTH);
    }

    static void stillFace() {
        for (int x : new int[]{9, 10, 13, 14}) px(x, 13, BROW);
        px(9, 14, 0xF6F3EC); px(10, 14, PUPIL); px(13, 14, PUPIL); px(14, 14, 0xF6F3EC);
        px(11, 17, MOUTH); px(12, 17, MOUTH);
    }

    /** Eyes shut, on the moving pieces and on the painted face: skin, with the lashes a darker line. */
    static void asleep(boolean still) {
        px(15, 21, SKIN); px(18, 21, SKIN);
        for (int x : new int[]{14, 15, 18, 19}) px(x, 22, darker(SKIN, 0.62));
        if (still) for (int x : new int[]{9, 10, 13, 14}) px(x, 14, darker(SKIN, 0.62));
    }

    // ---- pixels

    static void fill(int x, int y, int w, int h, int c, int noise) {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) px(x + i, y + j, jitter(c, noise));
    }

    static void px(int x, int y, int rgb) { img.setRGB(x, y, 0xFF000000 | rgb); }

    static void px(int x, int y, int rgb, int alpha) { img.setRGB(x, y, alpha << 24 | rgb); }

    static int jitter(int c, int n) {
        int d = rnd.nextInt(2 * n + 1) - n;
        return rgb((c >> 16 & 255) + d, (c >> 8 & 255) + d, (c & 255) + d);
    }

    static int darker(int c, double f) { return rgb((int) ((c >> 16 & 255) * f), (int) ((c >> 8 & 255) * f), (int) ((c & 255) * f)); }

    static int mix(int a, int b, double t) {
        return rgb((int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t), (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t),
                (int) ((a & 255) * (1 - t) + (b & 255) * t));
    }

    static int rgb(int r, int g, int b) {
        return Math.clamp(r, 0, 255) << 16 | Math.clamp(g, 0, 255) << 8 | Math.clamp(b, 0, 255);
    }
}

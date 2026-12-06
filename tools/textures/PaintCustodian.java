import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Paints the Custodian (client/renderer/CustodianRenderer.java): a grey civil-defence guard automaton,
 * forty years in a sealed bunker. Design picked from the concept sheets
 * (option B): taped-over X visor because it is blind, listening dishes because it hunts by sound,
 * hazard bands on the forearms and shins it slams with, the bunker-door arch stencil on the chest, one
 * amber lamp, rust run-off under every seam. Writes the 128x128 skin and two glow masks (idle amber,
 * hunting red) that the renderer swaps on {@code isAggressive()}.
 *
 *   java tools/textures/PaintCustodian.java mod/src/main/resources/assets/allclear/textures
 */
public class PaintCustodian {
    static final int BASE = 0xFF8C887C, LIGHT = 0xFFA4A092, HI = 0xFFBDB8A8, DARK = 0xFF6C685E, SEAM = 0xFF4B4842,
            DEEP = 0xFF2B2927, RUST = 0xFF8E5C3A, RUST_D = 0xFF6A4128, YEL = 0xFFD9A92A, YEL_D = 0xFFAE8520,
            BLK = 0xFF2A2622, TAPE = 0xFFD2C7A2, TAPE_D = 0xFFA99F80, METAL = 0xFF5E5C58, METAL_D = 0xFF46443F,
            LAMP = 0xFFFFB437, LAMP_D = 0xFFB86A1C;
    static final int GLOW_IDLE = 0xFFFFB030, GLOW_HUNT = 0xFFFF2A18;

    static BufferedImage img, glowIdle, glowHunt;
    static final Random rnd = new Random(1946);

    /** A cube's six faces in the vanilla box-UV layout (as player skins). x grows to the viewer's right on the front. */
    record Box(int u, int v, int w, int h, int d) {
        int[] top() { return new int[] {u + d, v, w, d}; }
        int[] bottom() { return new int[] {u + d + w, v, w, d}; }
        int[] west() { return new int[] {u, v + d, d, h}; }     // entity's right side; right edge meets the front
        int[] front() { return new int[] {u + d, v + d, w, h}; }
        int[] east() { return new int[] {u + d + w, v + d, d, h}; }
        int[] back() { return new int[] {u + d + w + d, v + d, w, h}; }
        /** The four sides unwrapped as one strip (west, front, east, back). */
        int[] strip() { return new int[] {u, v + d, 2 * (w + d), h}; }
    }

    public static void main(String[] args) throws IOException {
        File root = new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear/textures");
        img = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        glowIdle = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        glowHunt = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);

        head(new Box(0, 0, 8, 10, 8));
        snout(new Box(24, 0, 2, 4, 2));
        body(new Box(0, 40, 18, 12, 11));
        waist(new Box(0, 70, 9, 5, 6));
        arm(new Box(60, 21, 4, 30, 6));
        arm(new Box(60, 58, 4, 30, 6));
        leg(new Box(37, 0, 6, 16, 5));
        leg(new Box(60, 0, 6, 16, 5));
        dish(new Box(84, 0, 2, 2, 2), new Box(84, 8, 1, 6, 6), new Box(100, 0, 1, 8, 8));
        pack(new Box(84, 24, 10, 8, 3));

        File dir = new File(root, "entity");
        ImageIO.write(img, "png", new File(dir, "custodian.png"));
        ImageIO.write(glowIdle, "png", new File(dir, "custodian_glow_idle.png"));
        ImageIO.write(glowHunt, "png", new File(dir, "custodian_glow_hunt.png"));
    }

    // ---- primitives ----

    static void px(int x, int y, int c) { if (x >= 0 && y >= 0 && x < 128 && y < 128) img.setRGB(x, y, c); }
    static int get(int x, int y) { return img.getRGB(x, y); }

    static int shade(int c, double f) {
        int r = (int) Math.max(0, Math.min(255, ((c >> 16) & 255) * f));
        int g = (int) Math.max(0, Math.min(255, ((c >> 8) & 255) * f));
        int b = (int) Math.max(0, Math.min(255, (c & 255) * f));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static int mix(int a, int b, double t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** Flat paint with a little per-pixel grain. */
    static void fill(int x0, int y0, int w, int h, int c) {
        for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) px(x, y, shade(c, 0.95 + rnd.nextDouble() * 0.09));
    }

    static void fill(int[] f, int c) { fill(f[0], f[1], f[2], f[3], c); }

    /** A raised plate: lit top/left edge, shaded bottom/right edge. */
    static void plate(int x0, int y0, int w, int h) {
        for (int x = x0; x < x0 + w; x++) { px(x, y0, shade(LIGHT, 1.0 + rnd.nextDouble() * 0.05)); px(x, y0 + h - 1, SEAM); }
        for (int y = y0; y < y0 + h - 1; y++) { px(x0, y, LIGHT); px(x0 + w - 1, y, DARK); }
        px(x0 + w - 1, y0 + h - 1, SEAM);
    }

    static void rivet(int x, int y) { px(x, y, HI); px(x, y + 1, mix(get(x, y + 1), SEAM, 0.5)); }

    /** Diagonal yellow-black hazard stripes, period 4, running across x0..x0+w on rows y0..y0+h. */
    static void hazard(int x0, int y0, int w, int h) {
        for (int y = y0; y < y0 + h; y++)
            for (int x = x0; x < x0 + w; x++) {
                boolean yellow = Math.floorMod(x + y, 6) < 3;
                int c = yellow ? YEL : BLK;
                if (rnd.nextDouble() < 0.05) c = yellow ? YEL_D : shade(BLK, 1.3);   // a little chipped paint
                px(x, y, c);
            }
    }

    /** Rust running down from (x, y) for a few pixels, fading. */
    static void streak(int x, int y, int len) {
        for (int i = 0; i < len; i++) {
            int yy = y + i;
            if (yy >= 128) break;
            int c = get(x, yy);
            if ((c >>> 24) == 0) break;
            px(x, yy, mix(c, i == 0 ? RUST_D : RUST, 0.55 - i * 0.12));
        }
    }

    /** A few random rust streaks under row y across x0..x0+w. */
    static void runoff(int x0, int y, int w, int count, int maxLen) {
        for (int i = 0; i < count; i++) streak(x0 + rnd.nextInt(w), y, 1 + rnd.nextInt(maxLen));
    }

    /** Horizontal vent slats. */
    static void vent(int x0, int y0, int w, int rows) {
        for (int r = 0; r < rows; r++) {
            for (int x = x0; x < x0 + w; x++) { px(x, y0 + r * 2, DEEP); px(x, y0 + r * 2 + 1, DARK); }
        }
        for (int y = y0 - 1; y <= y0 + rows * 2 - 1; y++) { px(x0 - 1, y, SEAM); px(x0 + w, y, LIGHT); }
    }

    static void glow(int x, int y, double strength) {
        glowIdle.setRGB(x, y, shade(GLOW_IDLE, strength));
        glowHunt.setRGB(x, y, shade(GLOW_HUNT, strength));
    }

    // ---- parts ----

    static void head(Box b) {
        for (int[] f : new int[][] {b.top(), b.bottom(), b.west(), b.east(), b.back()}) fill(f, BASE);
        int[] t = b.top();
        plate(t[0], t[1], t[2], t[3]);
        rivet(t[0] + 1, t[1] + 1); rivet(t[0] + 6, t[1] + 1); rivet(t[0] + 1, t[1] + 5); rivet(t[0] + 6, t[1] + 5);
        fill(b.bottom(), DARK);

        // face: brow, taped visor, jaw grille
        int[] f = b.front();
        int x0 = f[0], y0 = f[1];
        fill(f, BASE);
        for (int x = 0; x < 8; x++) { px(x0 + x, y0, HI); px(x0 + x, y0 + 1, LIGHT); }      // brow ridge
        fill(x0, y0 + 2, 8, 4, DEEP);                                                       // visor slot
                // two strips of tape in a clean X, two pixels wide, corner to corner
        for (int i = 0; i < 4; i++) {
            for (int dx = 0; dx < 2; dx++) {
                px(x0 + i * 2 + dx, y0 + 2 + i, (dx == 0) ? TAPE : TAPE_D);
                px(x0 + 7 - i * 2 - dx, y0 + 2 + i, (dx == 0) ? TAPE : TAPE_D);
            }
        }
        for (int x = 0; x < 8; x++) px(x0 + x, y0 + 6, SEAM);
        for (int r = 7; r < 10; r++) for (int x = 1; x < 7; x++) px(x0 + x, y0 + r, (r % 2 == 1) ? METAL_D : METAL);   // jaw grille
        px(x0, y0 + 7, LIGHT); px(x0 + 7, y0 + 7, DARK);
        runoff(x0 + 1, y0 + 7, 6, 2, 2);                                     // under the visor, never across the tape

        // sides: a dish mount, a bolt ring round the stalk
        for (int[] s : new int[][] {b.west(), b.east()}) {
            plate(s[0], s[1], s[2], s[3]);
            fill(s[0] + 2, s[1] + 2, 4, 4, DARK);
            for (int i = 2; i < 6; i++) { px(s[0] + i, s[1] + 2, SEAM); }
            rivet(s[0] + 2, s[1] + 2); rivet(s[0] + 5, s[1] + 2); rivet(s[0] + 2, s[1] + 5); rivet(s[0] + 5, s[1] + 5);
            runoff(s[0] + 1, s[1] + 7, 6, 2, 3);
        }

        // back: a vent and a cable port
        int[] k = b.back();
        plate(k[0], k[1], k[2], k[3]);
        vent(k[0] + 2, k[1] + 2, 4, 3);
        px(k[0] + 3, k[1] + 8, DEEP); px(k[0] + 4, k[1] + 8, DEEP);
        runoff(k[0] + 1, k[1] + 7, 6, 2, 2);
    }

    /** The old snout is a speaker: a dark mesh it barks orders through. */
    static void snout(Box b) {
        for (int[] f : new int[][] {b.top(), b.bottom(), b.west(), b.east(), b.back()}) fill(f, DARK);
        int[] f = b.front();
        for (int y = 0; y < 4; y++) for (int x = 0; x < 2; x++) px(f[0] + x, f[1] + y, ((x + y) % 2 == 0) ? DEEP : METAL);
    }

    static void body(Box b) {
        // top: two shoulder plates and the neck ring
        int[] t = b.top();
        fill(t, BASE);
        plate(t[0], t[1], 7, t[3]);
        plate(t[0] + 11, t[1], 7, t[3]);
        fill(t[0] + 7, t[1], 4, t[3], DARK);
        for (int y = 0; y < t[3]; y += 2) { px(t[0] + 8, t[1] + y, SEAM); px(t[0] + 9, t[1] + y, SEAM); }
        for (int i = 0; i < 4; i++) { px(t[0] + 2 + rnd.nextInt(4), t[1] + 2 + rnd.nextInt(7), HI); px(t[0] + 12 + rnd.nextInt(4), t[1] + 2 + rnd.nextInt(7), HI); }   // dust on the shoulders
        rivet(t[0] + 1, t[1] + 1); rivet(t[0] + 16, t[1] + 1); rivet(t[0] + 1, t[1] + 8); rivet(t[0] + 16, t[1] + 8);
        fill(b.bottom(), DARK);

        // front: hazard band, the bunker-door arch stencil, the amber lamp, the speaker grille
        int[] f = b.front();
        int x0 = f[0], y0 = f[1];
        fill(f, BASE);
        plate(x0, y0, 18, 12);
        plate(x0 + 2, y0 + 3, 14, 6);                                        // the breastplate
        hazard(x0 + 3, y0 + 1, 12, 2);
        for (int x = 3; x < 15; x++) px(x0 + x, y0 + 3, SEAM);
        // arch: a door shape, stencilled dark
        fill(x0 + 3, y0 + 4, 12, 4, LIGHT);                                  // a pale stencil field
        int[][] arch = {{7, 4}, {8, 4}, {9, 4}, {10, 4}, {6, 5}, {7, 5}, {10, 5}, {11, 5}, {6, 6}, {7, 6}, {10, 6}, {11, 6}, {6, 7}, {7, 7}, {10, 7}, {11, 7}};
        for (int[] p : arch) px(x0 + p[0], y0 + p[1], rnd.nextDouble() < 0.1 ? DARK : DEEP);
        // lamp, on the wearer's left (viewer's right), with a guard
        px(x0 + 14, y0 + 5, LAMP); px(x0 + 14, y0 + 6, LAMP_D);
        px(x0 + 13, y0 + 5, METAL_D); px(x0 + 15, y0 + 5, METAL_D); px(x0 + 14, y0 + 4, METAL_D);
        glow(x0 + 14, y0 + 5, 1.0); glow(x0 + 14, y0 + 6, 0.6);
        // speaker grille below
        for (int r = 0; r < 2; r++) for (int x = 5; x < 13; x++) px(x0 + x, y0 + 9 + r, (x % 2 == 0) ? DEEP : METAL_D);
        for (int x = 5; x < 13; x++) px(x0 + x, y0 + 11, SEAM);
        rivet(x0 + 1, y0 + 1); rivet(x0 + 16, y0 + 1); rivet(x0 + 1, y0 + 9); rivet(x0 + 16, y0 + 9);
        rivet(x0 + 3, y0 + 4); rivet(x0 + 14, y0 + 7);
        runoff(x0 + 2, y0 + 9, 14, 5, 3);
        runoff(x0 + 3, y0 + 3, 12, 3, 3);

        // sides: armour plates stacked like pauldrons
        for (int[] s : new int[][] {b.west(), b.east()}) {
            fill(s, BASE);
            plate(s[0], s[1], s[2], 5);
            plate(s[0], s[1] + 5, s[2], 7);
            hazard(s[0] + 1, s[1] + 2, s[2] - 2, 1);
            rivet(s[0] + 1, s[1] + 7); rivet(s[0] + s[2] - 2, s[1] + 7);
            vent(s[0] + 3, s[1] + 8, 5, 1);
            runoff(s[0] + 1, s[1] + 5, s[2] - 2, 3, 4);
        }

        // back: mostly hidden by the power pack; the frame round it
        int[] k = b.back();
        fill(k, DARK);
        plate(k[0], k[1], k[2], k[3]);
        vent(k[0] + 2, k[1] + 10, 3, 1);
        vent(k[0] + 13, k[1] + 10, 3, 1);
        runoff(k[0] + 1, k[1] + 1, 16, 4, 4);
    }

    /** The waist: a dark hydraulic joint with piston rods. */
    static void waist(Box b) {
        for (int[] f : new int[][] {b.top(), b.bottom()}) fill(f, METAL_D);
        int[] s = b.strip();
        fill(s, METAL);
        for (int x = s[0]; x < s[0] + s[2]; x++) { px(x, s[1], SEAM); px(x, s[1] + s[3] - 1, METAL_D); }
        for (int x = s[0] + 1; x < s[0] + s[2]; x += 3) for (int y = s[1] + 1; y < s[1] + 4; y++) px(x, y, (y == s[1] + 1) ? HI : LIGHT);
    }

    static void arm(Box b) {
        int[] s = b.strip();
        int x0 = s[0], y0 = s[1], w = s[2];
        fill(s, BASE);
        // upper arm plate 0-8, elbow 9-12, forearm 13-17, hazard band 18-22, gauntlet 23-29
        plate(x0, y0, w, 9);
        fill(x0, y0 + 9, w, 4, METAL);
        for (int x = x0; x < x0 + w; x++) { px(x, y0 + 9, SEAM); px(x, y0 + 12, METAL_D); if (x % 3 == 0) px(x, y0 + 10, LIGHT); }
        plate(x0, y0 + 13, w, 5);
        for (int x = x0; x < x0 + w; x++) px(x, y0 + 18, BLK);
        hazard(x0, y0 + 19, w, 3);
        for (int x = x0; x < x0 + w; x++) px(x, y0 + 22, BLK);
        fill(x0, y0 + 23, w, 7, DARK);
        for (int x = x0; x < x0 + w; x++) { px(x, y0 + 23, LIGHT); px(x, y0 + 29, SEAM); }
        // knuckles on the front face, a plate seam on each corner
        int[] f = b.front();
        for (int x = 0; x < 4; x++) { px(f[0] + x, y0 + 26, (x % 2 == 0) ? HI : LIGHT); px(f[0] + x, y0 + 27, SEAM); }
        for (int[] e : new int[][] {b.west(), b.front(), b.east(), b.back()}) {
            for (int y = y0; y < y0 + 30; y++) px(e[0] + e[2] - 1, y, shade(get(e[0] + e[2] - 1, y), 0.82));
            rivet(e[0] + 1, y0 + 2); rivet(e[0] + 1, y0 + 15);
        }
        // shoulder: a bolted cap
        int[] t = b.top();
        fill(t, LIGHT);
        rivet(t[0] + 1, t[1] + 1); rivet(t[0] + 2, t[1] + 4);
        fill(b.bottom(), METAL_D);
        runoff(x0, y0 + 9, w, 6, 4);
        runoff(x0, y0 + 18, w, 4, 3);
        runoff(x0, y0 + 2, w, 4, 5);
    }

    static void leg(Box b) {
        int[] s = b.strip();
        int x0 = s[0], y0 = s[1], w = s[2];
        fill(s, BASE);
        // thigh 0-6, knee 7-9, shin band 10-11, boot 12-15
        plate(x0, y0, w, 7);
        fill(x0, y0 + 7, w, 3, METAL);
        int[] f = b.front();
        plate(f[0] + 1, y0 + 7, 4, 3);                                       // knee pad
        fill(f[0] + 2, y0 + 8, 2, 1, LIGHT);
        hazard(x0, y0 + 10, w, 2);
        fill(x0, y0 + 12, w, 4, DARK);
        for (int x = x0; x < x0 + w; x++) { px(x, y0 + 12, LIGHT); px(x, y0 + 15, DEEP); }
        for (int x = 0; x < 6; x++) px(f[0] + x, y0 + 13, (x % 2 == 0) ? METAL : DARK);   // toe treads
        for (int[] e : new int[][] {b.west(), b.front(), b.east(), b.back()}) {
            for (int y = y0; y < y0 + 16; y++) px(e[0] + e[2] - 1, y, shade(get(e[0] + e[2] - 1, y), 0.82));
            rivet(e[0] + 1, y0 + 1);
        }
        fill(b.top(), METAL_D);
        fill(b.bottom(), DEEP);
        runoff(x0, y0 + 7, w, 5, 3);
    }

    /** The listening dishes: a stalk, a cup, and a rim whose outward face is the dish itself. */
    static void dish(Box stalk, Box cup, Box rim) {
        for (int[] f : new int[][] {stalk.top(), stalk.bottom(), stalk.west(), stalk.front(), stalk.east(), stalk.back()}) {
            fill(f, METAL);
            px(f[0], f[1], LIGHT);
        }
        for (int[] f : new int[][] {cup.top(), cup.bottom(), cup.front(), cup.back()}) fill(f, DARK);
        int[] cw = cup.west();
        fill(cw, DARK);
        plate(cw[0], cw[1], cw[2], cw[3]);
        rivet(cw[0] + 2, cw[1] + 2);
        fill(cup.east(), DEEP);

        // edges of the rim
        for (int[] f : new int[][] {rim.top(), rim.bottom(), rim.front(), rim.back()}) {
            fill(f, LIGHT);
            for (int i = 0; i < f[2] * f[3]; i += 3) px(f[0] + i % f[2], f[1] + i / f[2], HI);
        }
        // back of the dish: ribs out from the hub
        int[] bk = rim.west();
        fill(bk, BASE);
        for (int i = 0; i < 8; i++) { px(bk[0] + i, bk[1] + 3, DARK); px(bk[0] + 3, bk[1] + i, DARK); }
        for (int i = 0; i < 8; i++) { px(bk[0] + i, bk[1], LIGHT); px(bk[0], bk[1] + i, LIGHT); px(bk[0] + i, bk[1] + 7, SEAM); px(bk[0] + 7, bk[1] + i, SEAM); }
        rivet(bk[0] + 3, bk[1] + 3);
        runoff(bk[0] + 1, bk[1] + 4, 6, 2, 3);
        // the dish face: a bright rim, a dark bowl, a feed horn in the middle with a listening light
        int[] m = rim.east();
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) {
                int ring = Math.min(Math.min(x, 7 - x), Math.min(y, 7 - y));
                int c = switch (ring) { case 0 -> HI; case 1 -> DARK; case 2 -> SEAM; default -> DEEP; };
                if (ring == 1 && (x + y) % 3 == 0) c = METAL;
                if (ring == 0 && rnd.nextDouble() < 0.2) c = LIGHT;
                px(m[0] + x, m[1] + y, c);
            }
        px(m[0] + 3, m[1] + 3, LAMP); px(m[0] + 4, m[1] + 4, LAMP_D); px(m[0] + 4, m[1] + 3, METAL); px(m[0] + 3, m[1] + 4, METAL);
        glow(m[0] + 3, m[1] + 3, 0.85); glow(m[0] + 4, m[1] + 4, 0.45);
        runoff(m[0] + 1, m[1] + 1, 6, 2, 3);
    }

    /** The power pack on its back: vents, a hazard corner, stencilled unit marks. */
    static void pack(Box b) {
        for (int[] f : new int[][] {b.bottom(), b.front()}) fill(f, DARK);
        int[] t = b.top();
        fill(t, LIGHT);
        for (int x = 0; x < t[2]; x += 2) px(t[0] + x, t[1] + 1, SEAM);
        for (int[] s : new int[][] {b.west(), b.east()}) { fill(s, BASE); plate(s[0], s[1], s[2], s[3]); }
        int[] k = b.back();
        int x0 = k[0], y0 = k[1];
        fill(k, BASE);
        plate(x0, y0, 10, 8);
        vent(x0 + 2, y0 + 1, 6, 2);
        hazard(x0 + 1, y0 + 6, 3, 1);
        // unit marks: three stencil blocks, unreadable at this size on purpose
        px(x0 + 5, y0 + 6, SEAM); px(x0 + 6, y0 + 6, SEAM); px(x0 + 8, y0 + 6, SEAM);
        px(x0 + 5, y0 + 5, DARK); px(x0 + 8, y0 + 5, DARK);
        rivet(x0 + 1, y0 + 1); rivet(x0 + 8, y0 + 1);
        runoff(x0 + 1, y0 + 5, 8, 4, 3);
    }
}

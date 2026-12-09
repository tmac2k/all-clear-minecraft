import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Paints the six Forgotten skins (docs/forgotten-spec.md section 2): scavengers in layered, sun-faded clothes
 * with the lower face covered (bandanna, scarf, respirator, wrap), so only the eyes show. 64x64 player-skin
 * layout with wide (4px) arms, drawn by the vanilla player model. The hat layer carries the mask and hood, the
 * jacket layer the coat, straps and pack. No orange: that colour belongs to the player and the crew.
 *
 * Fixed seeds, so every run gives the same pixels.
 *
 *   java tools/textures/PaintForgotten.java mod/src/main/resources/assets/allclear [preview.png]
 */
public class PaintForgotten {
    enum Mask { BANDANNA, SCARF, RESPIRATOR, WRAP }

    /** One look. hood/goggles/duster/pack are on or off; colours are RGB. */
    record Look(String name, int skin, int hair, int iris, Mask mask, int maskCol, int hood, boolean goggles,
                int coat, int shirt, int pants, int boots, int accent, int strap, boolean duster, boolean pack,
                boolean gloves) {}

    static final Look[] LOOKS = {
            // 1. Grey hood, faded blue bandanna, tan coat (the WDA blue-bandanna head, redrawn).
            new Look("forgotten_1", 0xC99A78, 0x3B2A20, 0x4A6A50, Mask.BANDANNA, 0x5D7590, 0x6B6A66, false,
                    0xA08660, 0xB3A78E, 0x5B4A3A, 0x3A2F26, 0x8A3F35, 0x4A3A2C, false, true, false),
            // 2. Black hair, brick-red bandanna, long dusty duster with belts (the red-bandanna head, redrawn).
            new Look("forgotten_2", 0xB5886A, 0x1E1A18, 0x3D2B1E, Mask.BANDANNA, 0x8A3F35, -1, false,
                    0x8F7A5A, 0x6E6250, 0x4E4438, 0x2E2620, 0x6B5A3A, 0x3E2E22, true, false, true),
            // 3. Respirator, goggles pushed up, olive jacket.
            new Look("forgotten_3", 0xD2A98A, 0x5A3E2A, 0x5A7A8A, Mask.RESPIRATOR, 0x4C4E50, -1, true,
                    0x4F5537, 0x8C8676, 0x4F5866, 0x2E2C2A, 0x9A8A4A, 0x3A3328, false, true, true),
            // 4. Sand shemagh wrapped over head and face, olive-brown coat.
            new Look("forgotten_4", 0x7A5340, 0x221A16, 0x2E1F16, Mask.WRAP, 0xB8A37E, 0xB8A37E, false,
                    0x6A5A3C, 0x9C8E74, 0x5A4E3C, 0x33291F, 0xA8924A, 0x4A3A28, false, false, false),
            // 5. Shadow hood and black scarf, grey poncho: the quiet one.
            new Look("forgotten_5", 0xC9A68C, 0x2A2420, 0x6A7A6A, Mask.SCARF, 0x2A2729, 0x302E31, false,
                    0x55504A, 0x45403A, 0x3A3836, 0x24211F, 0x6A4A52, 0x2A2522, true, false, true),
            // 6. Striped grey-green scarf, goggles, red-brown hair, faded rust jacket.
            new Look("forgotten_6", 0xD8B294, 0x7A4A2C, 0x5A6E3A, Mask.SCARF, 0x6E7A62, -1, true,
                    0x765A48, 0xA89C84, 0x6F6447, 0x342A22, 0x5D7590, 0x403226, false, true, false),
    };

    static BufferedImage img;
    static Random rnd;

    public static void main(String[] args) throws IOException {
        File assets = new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear");
        File dir = new File(assets, "textures/entity");
        BufferedImage[] made = new BufferedImage[LOOKS.length];
        for (int i = 0; i < LOOKS.length; i++) {
            Look l = LOOKS[i];
            img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            rnd = new Random(7700 + i);
            paint(l);
            File out = new File(dir, l.name + ".png");
            ImageIO.write(img, "png", out);
            made[i] = img;
            System.out.println("wrote " + out);
        }
        paintKey(new File(assets, "textures/item/aircraft_key.png"));
        paintCloth(new File(assets, "textures/item/torn_cloth.png"));
        if (args.length > 1) preview(made, new File(args[1]));
    }

    /** Torn cloth: a ragged strip of faded red bandanna, frayed at the ends, left in a robbed chest. 16x16. */
    static void paintCloth(File out) throws IOException {
        String[] rows = {
                "................",
                "................",
                "..........#.....",
                "...#.....#r#....",
                "..#r##..#rRr#...",
                "..#rRr##rRrr#...",
                "...#rrRrRrrd#...",
                "...#drrRrrd#....",
                "....#rdrRrr#....",
                "....#rrdrRr#....",
                "...#rRrrdrr#....",
                "...#rrRr#drd#...",
                "....#rr#.#rr#...",
                ".....##...#d#...",
                "...........#....",
                "................",
        };
        BufferedImage k = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int c = switch (rows[y].charAt(x)) {
                    case '#' -> 0xFF3A2422;
                    case 'r' -> 0xFF8E4A3E;
                    case 'R' -> 0xFFB46A58;
                    case 'd' -> 0xFF6A3A31;
                    default -> 0;
                };
                k.setRGB(x, y, c);
            }
        ImageIO.write(k, "png", out);
        System.out.println("wrote " + out);
    }

    /** The aircraft key: a worn steel key with a powder-grey tag on a ring. 16x16. */
    static void paintKey(File out) throws IOException {
        String[] rows = {
                "................",
                "..........##....",
                ".........#tt#...",
                "........#tTTt#..",
                "........#tTTt#..",
                ".........#tt#...",
                "......oo..##....",
                ".....o..o.......",
                ".....o..o.......",
                "......oo........",
                ".....#s.........",
                "....#sS.........",
                "...#sS..........",
                "..#sSs#.........",
                ".#sS#s#.........",
                "..#.............",
        };
        BufferedImage k = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int c = switch (rows[y].charAt(x)) {
                    case '#' -> 0xFF2A2A2E;
                    case 's' -> 0xFF9EA3A8;
                    case 'S' -> 0xFFD6DADD;
                    case 'o' -> 0xFF7C7F84;
                    case 't' -> 0xFF6F8296;
                    case 'T' -> 0xFF9FB2C4;
                    default -> 0;
                };
                k.setRGB(x, y, c);
            }
        ImageIO.write(k, "png", out);
        System.out.println("wrote " + out);
    }

    // ---- painting -------------------------------------------------------------------------------------

    interface Paint { int at(String face, int x, int y, int w, int h); }

    /** Paints every face of a box in the skin layout; 0 leaves a pixel clear. */
    static void box(int u, int v, int w, int h, int d, Paint p) {
        face(u + d, v, w, d, "top", p);
        face(u + d + w, v, w, d, "bottom", p);
        face(u, v + d, d, h, "right", p);
        face(u + d, v + d, w, h, "front", p);
        face(u + d + w, v + d, d, h, "left", p);
        face(u + d + w + d, v + d, w, h, "back", p);
    }

    static void face(int x0, int y0, int w, int h, String f, Paint p) {
        double k = switch (f) { case "top" -> 1.08; case "bottom" -> 0.72; case "right", "left" -> 0.9; case "back" -> 0.86; default -> 1.0; };
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int c = p.at(f, x, y, w, h);
                if (c != 0) img.setRGB(x0 + x, y0 + y, 0xFF000000 | shade(c & 0xFFFFFF, k));
            }
    }

    static int shade(int rgb, double k) {
        int r = clamp((int) (((rgb >> 16) & 255) * k)), g = clamp((int) (((rgb >> 8) & 255) * k)), b = clamp((int) ((rgb & 255) * k));
        return (r << 16) | (g << 8) | b;
    }

    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    /** Fabric: a colour with a little per-pixel grain. Never 0 (0 means clear). */
    static int cloth(int rgb, int grain) {
        int n = rnd.nextInt(grain * 2 + 1) - grain;
        int r = clamp(((rgb >> 16) & 255) + n), g = clamp(((rgb >> 8) & 255) + n), b = clamp((rgb & 255) + n);
        return ((r << 16) | (g << 8) | b) | 0x010101;
    }

    static int c(int rgb) { return cloth(rgb, 7); }

    static void paint(Look l) {
        int skinD = shade(l.skin, 0.82), hairD = shade(l.hair, 0.75), maskD = shade(l.maskCol, 0.75);

        // Head, base layer: hair on top and back, face with brows and eyes, the mask's base on rows 5-7.
        box(0, 0, 8, 8, 8, (f, x, y, w, h) -> {
            if (f.equals("top")) return c(l.hair);
            if (f.equals("bottom")) return c(skinD);
            if (y >= 5) return y == 5 && f.equals("front") ? c(l.maskCol) : c(x % 3 == 1 ? maskD : l.maskCol);
            if (f.equals("front")) {
                if (y == 0 || (y == 1 && (x < 2 || x > 5))) return c(l.hair);
                if (y == 3 && (x == 1 || x == 2 || x == 5 || x == 6)) return c(hairD);
                if (y == 4) {
                    if (x == 1 || x == 6) return 0xE6E0D2;
                    if (x == 2 || x == 5) return l.iris;
                }
                return c(l.skin);
            }
            if (f.equals("back")) return c(l.hair);
            return y < 3 ? c(l.hair) : (y == 3 && (x == 3 || x == 4) ? c(skinD) : c(l.skin));
        });

        // Head, hat layer: hood, goggles, then the mask standing off the face, with a knot at the back.
        int[] hood = {l.hood};
        box(32, 0, 8, 8, 8, (f, x, y, w, h) -> {
            int px = 0;
            if (hood[0] >= 0) {
                int hd = shade(hood[0], 0.8);
                if (f.equals("top") || f.equals("back") || f.equals("left") || f.equals("right")) px = c((x + y) % 5 == 0 ? hd : hood[0]);
                else if (f.equals("front") && (y <= 1 || x == 0 || x == 7)) px = c(y == 1 && x > 0 && x < 7 ? hd : hood[0]);
                if (f.equals("bottom")) px = 0;
            }
            if (l.goggles && y == 2 && !f.equals("top") && !f.equals("bottom")) {
                px = 0x2B2622;
                if (f.equals("front") && (x == 1 || x == 2 || x == 5 || x == 6)) px = x == 1 || x == 6 ? 0x6E8C8A : 0x9FB8B0;
                if (f.equals("front") && (x == 3 || x == 4)) px = 0x5A5048;
            }
            if (y >= 5 && !f.equals("top") && !f.equals("bottom")) px = maskPixel(l, f, x, y);
            if (f.equals("bottom") && l.mask == Mask.WRAP) px = c(l.maskCol);
            return px;
        });

        int coatD = shade(l.coat, 0.78), shirtD = shade(l.shirt, 0.8);
        // Body, base: shirt with a belt line.
        box(16, 16, 8, 12, 4, (f, x, y, w, h) -> y == 7 ? c(l.strap) : c(y > 7 ? l.pants : (x % 4 == 0 && f.equals("front") ? shirtD : l.shirt)));
        // Body, jacket layer: open coat, collar, belt with buckle, a bandolier, a patch, the pack on the back.
        int patchX = 1 + rnd.nextInt(2), patchY = 3 + rnd.nextInt(2);
        box(16, 32, 8, 12, 4, (f, x, y, w, h) -> {
            if (f.equals("top") || f.equals("bottom")) return f.equals("top") ? c(coatD) : 0;
            if (f.equals("front")) {
                if (y == 7) return x == 3 || x == 4 ? 0x8A8070 : c(l.strap);
                int strapX = 6 - y * 5 / 7;   // the bandolier, right shoulder down to left hip
                if (y < 7 && (x == strapX || x == strapX + 1)) return c(y == 3 ? shade(l.strap, 1.3) : l.strap);
                if ((x == 3 || x == 4) && y > 0) return 0;   // open front
                if (y == 0) return c(coatD);
                if (x >= patchX && x < patchX + 2 && y >= patchY && y < patchY + 2) return c(shade(l.coat, 1.18));
                if (y >= 8 && y <= 9 && (x == 1 || x == 6)) return c(coatD);   // pockets
                return c(l.coat);
            }
            if (f.equals("back") && l.pack) {
                if (y <= 2) return c(y == 1 ? shade(l.accent, 0.7) : 0x5E5444);   // bedroll
                if (y >= 3 && y <= 9 && x >= 1 && x <= 6) return c(x == 2 || x == 5 ? l.strap : 0x5A5238);
            }
            if (y == 7) return c(l.strap);
            return c(l.coat);
        });

        // Arms (wide): coat sleeves, hands or gloves; the left arm wears the accent rag.
        Paint arm = (f, x, y, w, h) -> {
            if (f.equals("bottom")) return c(l.gloves ? 0x3A3430 : l.skin);
            if (y >= 10) return c(l.gloves ? 0x3A3430 : (f.equals("front") || f.equals("top") ? l.skin : skinD));
            return c(y == 9 ? coatD : l.coat);
        };
        box(40, 16, 4, 12, 4, arm);
        box(32, 48, 4, 12, 4, arm);
        box(40, 32, 4, 12, 4, (f, x, y, w, h) -> y == 8 && !f.equals("top") && !f.equals("bottom") ? c(coatD) : 0);
        box(48, 48, 4, 12, 4, (f, x, y, w, h) -> {
            if (f.equals("top") || f.equals("bottom")) return 0;
            if (y == 3 || (y == 4 && f.equals("left") && x == 1)) return c(l.accent);   // the rag tied round the arm
            return y == 8 ? c(coatD) : 0;
        });

        // Legs: trousers, a knee patch, boots; the duster's skirt and boot wraps on the outer layer.
        Paint leg = (f, x, y, w, h) -> {
            if (f.equals("bottom")) return c(shade(l.boots, 0.8));
            if (y >= 9) return c(y == 9 ? shade(l.boots, 1.2) : l.boots);
            if (f.equals("front") && (y == 5 || y == 6) && x >= 1 && x <= 2) return c(shade(l.pants, 1.2));
            return c(l.pants);
        };
        box(0, 16, 4, 12, 4, leg);
        box(16, 48, 4, 12, 4, leg);
        Paint skirt = (f, x, y, w, h) -> {
            if (f.equals("top") || f.equals("bottom")) return 0;
            if (l.duster && y <= 4) return c(y == 4 ? coatD : l.coat);
            if (y == 9) return c(shade(l.strap, 1.1));   // boot wrap
            return 0;
        };
        box(0, 32, 4, 12, 4, skirt);
        box(0, 48, 4, 12, 4, skirt);
    }

    /** The mask on the hat layer, rows 5-7. */
    static int maskPixel(Look l, String f, int x, int y) {
        int m = l.maskCol, d = shade(m, 0.72), lt = shade(m, 1.15);
        switch (l.mask) {
            case BANDANNA -> {
                if (f.equals("front")) {
                    if (y == 7 && (x == 0 || x == 7)) return 0;   // the point
                    return c(y == 6 && x % 2 == 0 ? d : (y == 5 ? lt : m));
                }
                if (f.equals("back")) {
                    if (y == 5 && (x == 3 || x == 4)) return c(d);   // knot
                    if (y >= 6 && (x == 3 || x == 4)) return c(m);   // tails
                    return y == 5 ? c(m) : 0;
                }
                return y <= 6 ? c(m) : 0;
            }
            case SCARF -> {
                boolean stripe = l.goggles && y == 6;
                return c(stripe ? lt : ((x + y) % 3 == 0 ? d : m));
            }
            case RESPIRATOR -> {
                if (f.equals("front")) {
                    if ((x == 3 || x == 4) && y >= 5) return y == 6 ? 0x1E1E1E : 0x77797B;   // filter
                    if (y == 7 && (x == 0 || x == 7)) return 0;
                    return c(m);
                }
                return y == 5 ? 0x3A3026 : 0;   // straps
            }
            case WRAP -> {
                return c((x + 2 * y) % 4 == 0 ? d : m);
            }
        }
        return 0;
    }

    // ---- preview: front and back of each look -------------------------------------------------------

    static void preview(BufferedImage[] skins, File out) throws IOException {
        int s = 6, fw = 16 * s, fh = 32 * s, gap = 10;
        BufferedImage p = new BufferedImage(skins.length * (2 * fw + gap * 2), fh + 2 * gap, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < p.getHeight(); y++) for (int x = 0; x < p.getWidth(); x++) p.setRGB(x, y, 0x7A8A7A);
        for (int i = 0; i < skins.length; i++) {
            int ox = i * (2 * fw + gap * 2) + gap;
            figure(p, skins[i], ox, gap, s, false);
            figure(p, skins[i], ox + fw + gap / 2, gap, s, true);
        }
        ImageIO.write(p, "png", out);
        System.out.println("wrote " + out);
    }

    /** Front (or back) of the figure: base layer, then the outer layer on top. */
    static void figure(BufferedImage p, BufferedImage sk, int ox, int oy, int s, boolean back) {
        // {u, v, w, h, dx, dy} of each part's front face (back face is +w+d along u), base then outer.
        int[][] base = back
                ? new int[][]{{24, 8, 8, 8, 4, 0}, {32, 20, 8, 12, 4, 8}, {44, 52, 4, 12, 0, 8}, {52, 20, 4, 12, 12, 8}, {28, 52, 4, 12, 4, 20}, {12, 20, 4, 12, 8, 20}}
                : new int[][]{{8, 8, 8, 8, 4, 0}, {20, 20, 8, 12, 4, 8}, {44, 20, 4, 12, 0, 8}, {36, 52, 4, 12, 12, 8}, {4, 20, 4, 12, 4, 20}, {20, 52, 4, 12, 8, 20}};
        for (int[] b : base) blit(p, sk, b, ox, oy, s, 0, 0);
        for (int[] b : base) blit(p, sk, b, ox, oy, s, 1, 0);
    }

    static void blit(BufferedImage p, BufferedImage sk, int[] b, int ox, int oy, int s, int layer, int unused) {
        int u = b[0], v = b[1];
        if (layer == 1) {
            if (v < 16) u += 32;                        // hat
            else if (v < 32 && u >= 16 && u < 40) v += 16;   // jacket
            else if (v < 32 && u >= 40) v += 16;        // right sleeve
            else if (v < 32) v += 16;                   // right pants
            else if (u >= 32 && u < 48) u += 16;        // left sleeve
            else if (u >= 16 && u < 32) u -= 16;        // left pants
        }
        for (int y = 0; y < b[3]; y++)
            for (int x = 0; x < b[2]; x++) {
                int c = sk.getRGB(u + x, v + y);
                if ((c >>> 24) == 0) continue;
                for (int yy = 0; yy < s; yy++)
                    for (int xx = 0; xx < s; xx++) p.setRGB(ox + (b[4] + x) * s + xx, oy + (b[5] + y) * s + yy, c & 0xFFFFFF);
            }
    }
}

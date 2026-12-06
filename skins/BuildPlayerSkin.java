// Builds the All Clear player skin (classic 4px arms, 64x64) and a front/back preview.
// Run from the repo root:  java skins/BuildPlayerSkin.java   (optional arg: output folder, default skins)
//
// The look comes from the key art (title-screen/source/all-clear-original.png) and the player notes
// in docs/characters-and-mobs.md: a white survey suit with rust stains and orange trim, dark gray
// gloves and boots. No helmet: the helmet and backpack belong to the survey suit armor.

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.Random;

public class BuildPlayerSkin {

    enum Face { TOP, BOTTOM, RIGHT, FRONT, LEFT, BACK }

    enum Mat {
        NONE, WHITE, SEAM, ORANGE, ORANGE_LIGHT, GRAY, GRAY_DARK, PANEL, AMBER,
        SKIN, SKIN_SHADE, MOUTH, HAIR, EYE_WHITE, IRIS,
        GLASS_LIGHT, GLASS, GLASS_DARK, GLINT, CRACK
    }

    interface Painter { Mat paint(Face f, int x, int y, int w, int h); }

    static final int SIZE = 64;
    static final Mat[][] mats = new Mat[SIZE][SIZE];
    static final BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
    static final Random rnd = new Random(20261128L);

    public static void main(String[] args) throws Exception {
        File here = Path.of(args.length > 0 ? args[0] : "skins").toFile();
        here.mkdirs();

        for (Mat[] row : mats) java.util.Arrays.fill(row, Mat.NONE);

        // Base layer
        box(0, 0, 8, 8, 8, BuildPlayerSkin::head);
        box(16, 16, 8, 12, 4, BuildPlayerSkin::body);
        box(40, 16, 4, 12, 4, (f, x, y, w, h) -> arm(f, x, y, w, h, false));
        box(32, 48, 4, 12, 4, (f, x, y, w, h) -> arm(f, x, y, w, h, true));
        box(0, 16, 4, 12, 4, (f, x, y, w, h) -> leg(f, x, y, w, h, false));
        box(16, 48, 4, 12, 4, (f, x, y, w, h) -> leg(f, x, y, w, h, true));

        // Overlay layer: helmet, neck seal, shoulder pads, knee pads.
        // The helmet is the hat layer, so players can take it off with Skin Customization → Hat.
        box(32, 0, 8, 8, 8, BuildPlayerSkin::helmet);
        box(16, 32, 8, 12, 4, BuildPlayerSkin::bodyOverlay);
        box(40, 32, 4, 12, 4, BuildPlayerSkin::armOverlay);
        box(48, 48, 4, 12, 4, BuildPlayerSkin::armOverlay);
        box(0, 32, 4, 12, 4, BuildPlayerSkin::legOverlay);
        box(0, 48, 4, 12, 4, BuildPlayerSkin::legOverlay);

        rust();
        colorize();

        File out = new File(here, "all-clear-player.png");
        ImageIO.write(img, "png", out);
        ImageIO.write(preview(), "png", new File(here, "all-clear-player-preview.png"));
        System.out.println("Wrote " + out);
    }

    // ---- UV layout -------------------------------------------------------------------------

    static void box(int u, int v, int w, int h, int d, Painter p) {
        face(p, Face.TOP, u + d, v, w, d);
        face(p, Face.BOTTOM, u + d + w, v, w, d);
        face(p, Face.RIGHT, u, v + d, d, h);
        face(p, Face.FRONT, u + d, v + d, w, h);
        face(p, Face.LEFT, u + d + w, v + d, d, h);
        face(p, Face.BACK, u + d + w + d, v + d, w, h);
    }

    static void face(Painter p, Face f, int ox, int oy, int w, int h) {
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                mats[ox + x][oy + y] = p.paint(f, x, y, w, h);
    }

    // ---- Parts -----------------------------------------------------------------------------

    static Mat head(Face f, int x, int y, int w, int h) {
        switch (f) {
            case TOP: return Mat.HAIR;
            case BOTTOM: return Mat.SKIN_SHADE;
            case BACK: return y <= 6 ? Mat.HAIR : Mat.SKIN_SHADE;
            case RIGHT: case LEFT: {
                int fromFront = f == Face.RIGHT ? 7 - x : x;   // 0 = column touching the face
                if (y <= 2) return Mat.HAIR;
                if (y <= 5 && fromFront >= 4) return Mat.HAIR;
                if (y <= 6 && fromFront >= 6) return Mat.HAIR;
                if ((y == 4 || y == 5) && fromFront == 3) return Mat.SKIN_SHADE; // ear
                return y == 7 ? Mat.SKIN_SHADE : Mat.SKIN;
            }
            default: { // FRONT
                if (y == 0) return Mat.HAIR;
                if (y == 1) return (x == 3 || x == 4) ? Mat.SKIN : Mat.HAIR;
                if (y == 2) return (x == 0 || x == 7) ? Mat.HAIR : Mat.SKIN;
                if (y == 3) return (x == 0 || x == 7 || x == 1 || x == 2 || x == 5 || x == 6) ? Mat.HAIR : Mat.SKIN;
                if (y == 4) {
                    if (x == 1 || x == 6) return Mat.EYE_WHITE;
                    if (x == 2 || x == 5) return Mat.IRIS;
                    return Mat.SKIN;
                }
                if (y == 5) return (x == 3 || x == 4) ? Mat.SKIN_SHADE : Mat.SKIN;
                if (y == 6) return (x == 3 || x == 4) ? Mat.MOUTH : Mat.SKIN;
                return (x == 0 || x == 7) ? Mat.SKIN_SHADE : Mat.SKIN;
            }
        }
    }

    static Mat body(Face f, int x, int y, int w, int h) {
        if (f == Face.TOP) return (x == 0 || x == w - 1) ? Mat.ORANGE : Mat.WHITE;
        if (f == Face.BOTTOM) return Mat.WHITE;
        if (y == 0) return Mat.GRAY;          // neck seal ring
        if (y == 1) return Mat.ORANGE;        // collar trim
        if (y == 8) {                         // belt
            if (f == Face.FRONT && (x == 3 || x == 4)) return Mat.ORANGE_LIGHT;
            return Mat.GRAY;
        }
        switch (f) {
            case RIGHT: case LEFT:
                return (x == 1 || x == 2) ? Mat.ORANGE : Mat.WHITE;   // orange side panels
            case BACK:
                if (y >= 2 && y <= 6 && x >= 2 && x <= 5) {                       // backpack mount plate
                    boolean edge = y == 2 || y == 6 || x == 2 || x == 5;
                    return edge ? Mat.GRAY_DARK : Mat.GRAY;
                }
                return Mat.WHITE;
            default: // FRONT
                if (y >= 3 && y <= 5 && x >= 2 && x <= 3) {                       // chest control unit
                    if (y == 4 && x == 3) return Mat.AMBER;
                    return Mat.PANEL;
                }
                if (y >= 2 && y <= 3 && x == 5) return Mat.ORANGE;                // mission patch
                if (y >= 9 && x == 4) return Mat.SEAM;
                if (y >= 2 && y <= 7 && x == 4) return Mat.SEAM;                  // front seam
                return Mat.WHITE;
        }
    }

    static Mat arm(Face f, int x, int y, int w, int h, boolean left) {
        if (f == Face.TOP) return Mat.ORANGE;
        if (f == Face.BOTTOM) return Mat.GRAY;
        if (y == 0) return Mat.ORANGE_LIGHT;
        if (y <= 2) return Mat.ORANGE;        // shoulder band
        if (y == 6 || y == 7) return Mat.ORANGE; // forearm band
        if (y == 9) return Mat.ORANGE;        // cuff
        if (y >= 10) {
            if (y == 11 && f == Face.FRONT) return Mat.GRAY_DARK; // knuckles
            return Mat.GRAY;
        }
        if (left && f == Face.FRONT && y == 8) return x == 1 ? Mat.PANEL : x == 2 ? Mat.AMBER : Mat.WHITE; // wrist unit
        return Mat.WHITE;
    }

    static Mat leg(Face f, int x, int y, int w, int h, boolean left) {
        if (f == Face.TOP) return Mat.WHITE;
        if (f == Face.BOTTOM) return Mat.GRAY_DARK;
        if (y >= 10) return y == 11 ? Mat.GRAY_DARK : Mat.GRAY;  // boots
        if (y == 9) return Mat.ORANGE;                           // boot trim
        if (y == 5 || y == 6) return Mat.ORANGE;                 // knee band
        boolean outer = left ? f == Face.LEFT : f == Face.RIGHT;
        if (outer && y <= 4 && (x == 1 || x == 2)) return Mat.ORANGE; // side panel carries on from the torso
        return Mat.WHITE;
    }

    // Overlays: NONE = transparent

    // White shell, orange-rimmed amber visor with a crack (as in the key art), side comms pods.
    static Mat helmet(Face f, int x, int y, int w, int h) {
        switch (f) {
            case TOP: return Mat.WHITE;
            case BOTTOM: return (x == 0 || y == 0 || x == 7 || y == 7) ? Mat.GRAY : Mat.NONE; // neck ring
            case RIGHT: case LEFT:
                if (y == 7) return Mat.GRAY;
                if ((y == 3 || y == 4) && (x == 3 || x == 4)) return (y == 4 && x == 4) ? Mat.GRAY : Mat.ORANGE; // comms pod
                return Mat.WHITE;
            case BACK:
                if (y == 7) return Mat.GRAY;
                if ((y == 4 || y == 5) && (x == 3 || x == 4)) return Mat.GRAY_DARK; // air valve
                return Mat.WHITE;
            default: { // FRONT
                if (y == 0) return Mat.WHITE;
                if (y == 7) return (x == 3 || x == 4) ? Mat.GRAY_DARK : Mat.WHITE; // chin vent
                if (y == 1) return (x == 0 || x == 7) ? Mat.WHITE : Mat.ORANGE_LIGHT;
                if (x == 0 || x == 7) return Mat.ORANGE_LIGHT;                     // rim
                // glass x 1..6, rows 2..6
                if ((x == 6 && y == 3) || (x == 5 && y == 4) || (x == 4 && y == 5)) return Mat.CRACK; // one thin crack
                if ((x == 1 && y == 2) || (x == 2 && y == 2) || (x == 1 && y == 3)) return Mat.GLINT;
                if (y == 2) return Mat.GLASS_LIGHT;
                if (y <= 4) return Mat.GLASS;
                return Mat.GLASS_DARK;
            }
        }
    }

    static Mat bodyOverlay(Face f, int x, int y, int w, int h) {
        if (f == Face.TOP || f == Face.BOTTOM) return Mat.NONE;
        if (y == 0) return Mat.GRAY;                 // raised neck seal
        if (f == Face.FRONT && y >= 3 && y <= 5 && x >= 2 && x <= 3)
            return (y == 4 && x == 3) ? Mat.AMBER : Mat.PANEL; // raised chest unit
        return Mat.NONE;
    }

    static Mat armOverlay(Face f, int x, int y, int w, int h) {
        if (f == Face.BOTTOM) return Mat.NONE;
        if (f == Face.TOP) return Mat.ORANGE_LIGHT;
        if (y <= 1) return Mat.ORANGE;
        if (y == 2) return Mat.SEAM;                 // pad's lower edge
        return Mat.NONE;
    }

    static Mat legOverlay(Face f, int x, int y, int w, int h) {
        if (f == Face.FRONT && (y == 5 || y == 6)) return y == 5 ? Mat.ORANGE_LIGHT : Mat.ORANGE;
        return Mat.NONE;
    }

    // ---- Wear and color --------------------------------------------------------------------

    static boolean rustable(int x, int y) {
        if (x >= 40 && x < 48 && y >= 8 && y < 16) return false;      // keep the visor frame clean
        return inBaseLayer(x, y) ? y >= 16 : (y < 16 && x >= 32);   // suit, or the helmet shell
    }

    static boolean inBaseLayer(int x, int y) {
        if (y < 16) return x < 32;              // head base
        if (y < 32) return x < 56;              // legs, body, right arm base
        if (y < 48) return false;               // overlays
        return x >= 16 && x < 48;               // left leg, left arm base
    }

    static void rust() {
        int seeds = 0, tries = 0;
        while (seeds < 18 && tries++ < 10000) {
            int x = rnd.nextInt(SIZE), y = rnd.nextInt(SIZE);
            if (!inBaseLayer(x, y) || mats[x][y] != Mat.WHITE || y < 16) continue;
            stain(x, y, 2);
            seeds++;
        }
        seeds = 0;
        while (seeds < 7 && tries++ < 20000) {   // helmet shell
            int x = 32 + rnd.nextInt(32), y = rnd.nextInt(16);
            if (mats[x][y] != Mat.WHITE || !rustable(x, y)) continue;
            stain(x, y, 1);
            seeds++;
        }
    }

    static final boolean[][] rusty = new boolean[SIZE][SIZE];
    static final boolean[][] rustDark = new boolean[SIZE][SIZE];

    static void stain(int x, int y, int spread) {
        rusty[x][y] = true;
        rustDark[x][y] = rnd.nextInt(3) == 0;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int nx = x + d[0], ny = y + d[1];
            if (nx < 0 || ny < 0 || nx >= SIZE || ny >= SIZE) continue;
            if (mats[nx][ny] != Mat.WHITE || !rustable(nx, ny)) continue;
            if (spread > 0 && rnd.nextInt(100) < 38) stain(nx, ny, spread - 1);
        }
    }

    static int rgb(int r, int g, int b) {
        return 0xFF000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    static int vary(int r, int g, int b, int amount) {
        int n = rnd.nextInt(amount * 2 + 1) - amount;
        return rgb(r + n, g + n, b + n);
    }

    static void colorize() {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                Mat m = mats[x][y];
                int c;
                switch (m) {
                    case NONE: c = 0; break;
                    case WHITE:
                        if (rusty[x][y]) c = rustDark[x][y] ? vary(104, 56, 28, 6) : vary(146, 84, 40, 8);
                        else if (rnd.nextInt(9) == 0) c = vary(206, 198, 184, 5);   // grime
                        else c = vary(232, 228, 218, 7);
                        break;
                    case SEAM: c = vary(196, 190, 178, 4); break;
                    case ORANGE:
                        c = rnd.nextInt(8) == 0 ? vary(176, 76, 26, 6) : vary(222, 102, 34, 6); break;
                    case ORANGE_LIGHT: c = vary(240, 128, 50, 5); break;
                    case GRAY: c = vary(74, 74, 76, 5); break;
                    case GRAY_DARK: c = vary(52, 52, 55, 4); break;
                    case PANEL: c = vary(40, 42, 46, 3); break;
                    case AMBER: c = rgb(255, 176, 64); break;
                    case SKIN: c = vary(198, 150, 118, 3); break;
                    case SKIN_SHADE: c = vary(176, 128, 98, 3); break;
                    case MOUTH: c = rgb(146, 96, 80); break;
                    case HAIR: c = rnd.nextInt(4) == 0 ? vary(46, 31, 23, 3) : vary(66, 45, 32, 3); break;
                    case EYE_WHITE: c = rgb(236, 236, 232); break;
                    case IRIS: c = rgb(58, 74, 96); break;
                    case GLASS_LIGHT: c = vary(206, 120, 44, 4); break;
                    case GLASS: c = vary(150, 78, 28, 4); break;
                    case GLASS_DARK: c = vary(88, 44, 18, 3); break;
                    case GLINT: c = rgb(255, 214, 150); break;
                    case CRACK: c = rgb(240, 228, 206); break;
                    default: c = 0;
                }
                img.setRGB(x, y, c);
            }
        }
    }

    // ---- Preview ---------------------------------------------------------------------------

    static final int S = 12;

    static BufferedImage preview() {
        int vw = 16 * S, vh = 32 * S, pad = 24;
        int texScale = 6, tex = SIZE * texScale;
        BufferedImage p = new BufferedImage(pad + 3 * (vw + pad) + tex + pad, pad + Math.max(vh, tex) + pad,
                BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = p.createGraphics();
        g.setColor(new java.awt.Color(38, 40, 44));
        g.fillRect(0, 0, p.getWidth(), p.getHeight());
        int fx = pad, bx = fx + vw + pad, nx = bx + vw + pad, tx = nx + vw + pad;

        // Front view: the player's right side is on the viewer's left.
        int[][] front = {
                {8, 8, 4, 0, 8, 8, 40, 8},       // head front, hat front
                {20, 20, 4, 8, 8, 12, 20, 36},   // body front, jacket front
                {44, 20, 0, 8, 4, 12, 44, 36},   // right arm front, sleeve
                {36, 52, 12, 8, 4, 12, 52, 52},  // left arm front, sleeve
                {4, 20, 4, 20, 4, 12, 4, 36},    // right leg front, pants
                {20, 52, 8, 20, 4, 12, 4, 52},   // left leg front, pants
        };
        view(g, nx, pad, front, true);           // helmet off (Hat layer hidden)
        view(g, fx, pad, front, false);
        // Back view: mirrored placement.
        view(g, bx, pad, new int[][]{
                {24, 8, 4, 0, 8, 8, 56, 8},
                {32, 20, 4, 8, 8, 12, 32, 36},
                {44, 52, 0, 8, 4, 12, 60, 52},   // left arm back
                {52, 20, 12, 8, 4, 12, 52, 36},  // right arm back
                {28, 52, 4, 20, 4, 12, 12, 52},  // left leg back
                {12, 20, 8, 20, 4, 12, 12, 36},  // right leg back
        }, false);

        g.setColor(new java.awt.Color(60, 62, 68));
        g.fillRect(tx, pad, tex, tex);
        g.drawImage(img, tx, pad, tex, tex, null);
        g.dispose();
        return p;
    }

    // each entry: srcX, srcY, dstX, dstY (in skin pixels), w, h, overlaySrcX, overlaySrcY
    // The first entry is the head; hideHat leaves out its overlay (the helmet).
    static void view(java.awt.Graphics2D g, int ox, int oy, int[][] parts, boolean hideHat) {
        for (int i = 0; i < parts.length; i++) {
            int[] q = parts[i];
            blit(g, q[0], q[1], ox + q[2] * S, oy + q[3] * S, q[4], q[5]);
            if (!(hideHat && i == 0)) blit(g, q[6], q[7], ox + q[2] * S, oy + q[3] * S, q[4], q[5]);
        }
    }

    static void blit(java.awt.Graphics2D g, int sx, int sy, int dx, int dy, int w, int h) {
        g.drawImage(img, dx, dy, dx + w * S, dy + h * S, sx, sy, sx + w, sy + h, null);
    }
}

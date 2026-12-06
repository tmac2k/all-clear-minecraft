// Paints the looks of the re-cast vanilla mobs (game plan 4.5, docs/game-design-review.md section 8):
//   Shell / Frost Shell (skeleton, stray): stripped early-model Facsimile frames still following old orders.
//   Bloom (creeper): a Truce-edited fungus that bursts.
//   Observer (enderman): a tall, still STEWARD watcher whose lens eyes light when stared at.
//
// Run from the repo root:   java mod/tools/BuildRecastMobs.java <client-extra jar> [preview-folder]
//   (the jar is neoforge-<ver>-client-extra-aka-minecraft-resources.jar under mod/build/moddev/artifacts
//   after any Gradle build). Writes assets/allclear/textures/entity/recast/*.png.
//
// The textures keep the vanilla 64x32 UV layouts (the renderers in client/renderer/RecastRenderers.java
// bake the vanilla geometry under our own layer names). Only the vanilla textures' alpha masks are read
// (the skeleton's open ribcage, the stray's torn wrap, the enderman's jaw); every pixel is repainted.

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.zip.ZipFile;

public class BuildRecastMobs {
    static final String OUT = "mod/src/main/resources/assets/allclear/textures/entity/recast/";
    static ZipFile vanilla;
    static File previews;

    public static void main(String[] args) throws Exception {
        if (args.length < 1) throw new IllegalArgumentException("usage: java mod/tools/BuildRecastMobs.java <client-extra jar> [preview-folder]");
        vanilla = new ZipFile(args[0]);
        if (args.length > 1) { previews = new File(args[1]); previews.mkdirs(); }
        new File(OUT).mkdirs();

        BufferedImage shell = shell(false), frost = shell(true), frostWrap = frostWrap();
        BufferedImage bloom = bloom(), observer = observer();
        BufferedImage shellGlow = shellGlow(false), frostGlow = shellGlow(true);
        BufferedImage eyes = observerEyes(false), eyesStared = observerEyes(true);
        write(shell, "shell");
        write(shellGlow, "shell_glow");
        write(frost, "frost_shell");
        write(frostWrap, "frost_shell_overlay");
        write(frostGlow, "frost_shell_glow");
        write(bloom, "bloom");
        write(observer, "observer");
        write(eyes, "observer_eyes");
        write(eyesStared, "observer_eyes_stared");
        if (previews != null) preview(shell, shellGlow, frost, frostWrap, frostGlow, bloom, observer, eyes, eyesStared);
        System.out.println("Done.");
    }

    // ================================================================ helpers

    static BufferedImage vanilla(String path) throws Exception {
        try (InputStream in = vanilla.getInputStream(vanilla.getEntry("assets/minecraft/textures/entity/" + path))) {
            BufferedImage src = ImageIO.read(in), img = image(src.getWidth(), src.getHeight());
            for (int y = 0; y < src.getHeight(); y++) for (int x = 0; x < src.getWidth(); x++) img.setRGB(x, y, src.getRGB(x, y));
            return img;
        }
    }

    static BufferedImage image(int w, int h) { return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); }

    static int rgb(String hex) { return Integer.parseInt(hex, 16); }

    static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    static int shade(int c, double f) {
        int r = Math.min(255, Math.max(0, (int) Math.round(((c >> 16) & 255) * f)));
        int g = Math.min(255, Math.max(0, (int) Math.round(((c >> 8) & 255) * f)));
        int b = Math.min(255, Math.max(0, (int) Math.round((c & 255) * f)));
        return (r << 16) | (g << 8) | b;
    }

    /** Deterministic per-pixel noise in [0, 1). */
    static double noise(int x, int y, int seed) {
        long h = x * 374761393L + y * 668265263L + seed * 2147483647L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    /** Blobby noise: the same value over 2x2 cells, softly blended with the pixel noise. */
    static double blob(int x, int y, int seed) {
        return 0.7 * noise(x / 2, y / 2, seed) + 0.3 * noise(x, y, seed + 7);
    }

    /** What part of a box a texture pixel falls on: side 0 up, 1 down, 2 east, 3 north (front), 4 west, 5 south; fx, fy within the face. */
    record Hit(int side, int fx, int fy, int fw, int fh) {}

    /** Box-UV faces of a cube at (u, v), size w x h x d: {x, y, w, h} per side. */
    static int[][] faces(int u, int v, int w, int h, int d) {
        return new int[][]{
                {u + d, v, w, d}, {u + d + w, v, w, d},
                {u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h}, {u + 2 * d + w, v + d, w, h}};
    }

    interface Painter { int paint(Hit hit, int x, int y); }

    /** Paints every face of a box with {@code p}; returns nothing, pixels outside the mask are cleared later. */
    static void box(BufferedImage img, int u, int v, int w, int h, int d, Painter p) {
        int[][] fs = faces(u, v, w, h, d);
        for (int s = 0; s < 6; s++) {
            int[] f = fs[s];
            for (int y = 0; y < f[3]; y++)
                for (int x = 0; x < f[2]; x++) {
                    int c = p.paint(new Hit(s, x, y, f[2], f[3]), f[0] + x, f[1] + y);
                    if (c >= 0) img.setRGB(f[0] + x, f[1] + y, 0xFF000000 | c);
                }
        }
    }

    /** Clears every pixel the vanilla texture leaves transparent (keeps the silhouette and cut-outs). */
    static void mask(BufferedImage img, BufferedImage van) {
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if ((van.getRGB(x, y) >>> 24) < 128) img.setRGB(x, y, 0);
    }

    static boolean opaque(BufferedImage van, int x, int y) {
        return x >= 0 && y >= 0 && x < van.getWidth() && y < van.getHeight() && (van.getRGB(x, y) >>> 24) >= 128;
    }

    /** A pointy-topped hex outline, 6x6 (the STEWARD stencil). */
    static final String[] HEX = {"..##..", ".#..#.", "#....#", "#....#", ".#..#.", "..##.."};

    static boolean hex(int fx, int fy, int ox, int oy) {
        int hx = fx - ox, hy = fy - oy;
        return hx >= 0 && hy >= 0 && hx < 6 && hy < 6 && HEX[hy].charAt(hx) == '#';
    }

    static void write(BufferedImage img, String name) throws Exception {
        ImageIO.write(img, "png", new File(OUT + name + ".png"));
    }

    // ================================================================ Shell / Frost Shell (skeleton, stray)

    static final int STEWARD = rgb("3F79A6"), CYAN = rgb("5FF4FF"), AMBER = rgb("D9963A");

    /**
     * A stripped early-model Facsimile frame: grey-white plates on the vanilla skeleton's open ribcage,
     * dark exposed joints at the neck, elbows, knees and spine, a dark visor with a single eye slit, and
     * a faded STEWARD hex stencilled on the back of the head. The Frost Shell is colder, rimed, amber-eyed.
     */
    static BufferedImage shell(boolean frost) throws Exception {
        BufferedImage van = vanilla(frost ? "skeleton/stray.png" : "skeleton/skeleton.png");
        BufferedImage img = image(64, 32);
        int plate = frost ? rgb("D3DDE4") : rgb("D2D0C8");
        int seam = frost ? rgb("7E8C97") : rgb("7A7872");
        int joint = frost ? rgb("2C3640") : rgb("34363A");
        int jointHi = frost ? rgb("566676") : rgb("5E6166");
        int visor = rgb("1C1F22");
        int eye = frost ? AMBER : CYAN;
        int seed = frost ? 31 : 17;

        // ---- head (0, 0, 8x8x8)
        box(img, 0, 0, 8, 8, 8, (h, x, y) -> {
            int c = shade(plate, 1.04 - 0.12 * h.fy() / 7.0 + (noise(x, y, seed) - 0.5) * 0.08);
            switch (h.side()) {
                case 0 -> { if (h.fx() == 3 || h.fx() == 4) c = shade(c, 0.9); }                      // crown seam
                case 1 -> c = (h.fx() >= 3 && h.fx() <= 4 && h.fy() >= 3 && h.fy() <= 4) ? jointHi : joint;   // neck socket
                case 3 -> {
                    int fx = h.fx(), fy = h.fy();
                    if (fy == 2) c = shade(c, 0.82);                                                    // brow shadow
                    if (fy == 3 || fy == 4) c = visor;                                                  // visor band
                    if (fy == 3 && fx >= 2 && fx <= 5) c = mix(eye, visor, 0.25);                       // the eye slit
                    if (fy == 4 && fx >= 2 && fx <= 5) c = mix(eye, visor, 0.8);                        // its spill
                    if (fy >= 5 && fy <= 6 && (fx == 2 || fx == 4)) c = joint;                          // jaw vents
                    if (fy == 7) c = shade(c, 0.86);
                    if ((fx == 0 || fx == 7) && fy >= 3) c = shade(c, 0.88);                            // cheek contour
                }
                case 2 -> {   // right side: a panel stripped away, the works showing (front edge is fx 7)
                    if (h.fy() == 2) c = seam;
                    if (h.fy() >= 4 && h.fy() <= 6 && h.fx() >= 2 && h.fx() <= 5)
                        c = (h.fx() + h.fy()) % 3 == 0 ? jointHi : joint;
                }
                case 4 -> {   // left side: serial ticks under the brow seam
                    if (h.fy() == 2) c = seam;
                    if (h.fy() == 5 && (h.fx() == 2 || h.fx() == 3 || h.fx() == 5)) c = shade(seam, 0.9);
                }
                case 5 -> {   // back: the faded STEWARD hex stencil
                    if (h.fy() == 0) c = shade(c, 0.94);
                    if (hex(h.fx(), h.fy(), 1, 1) && noise(x, y, seed + 3) > 0.22)
                        c = mix(c, STEWARD, frost ? 0.5 : 0.55);
                }
                default -> {}
            }
            return c;
        });
        // ---- body (16, 16, 8x12x4): the open ribcage. Spine dark, ribs plated, hip block.
        box(img, 16, 16, 8, 12, 4, (h, x, y) -> {
            boolean spine = (h.side() == 3 || h.side() == 5) && (h.fx() == 3 || h.fx() == 4) && h.fy() < 10;
            if (spine) return h.fy() % 2 == 0 ? jointHi : joint;
            int c = shade(plate, 1.02 - 0.1 * h.fy() / 11.0 + (noise(x, y, seed + 1) - 0.5) * 0.08);
            if (!opaque(van, x, y - 1)) c = shade(c, 1.06);   // lit upper edge of a rib
            if (!opaque(van, x, y + 1)) c = shade(c, 0.78);   // shadowed underside
            if (h.side() <= 1) c = h.side() == 1 ? joint : c;
            if (h.fy() >= 10 && h.side() >= 2) c = h.fy() == 10 ? seam : shade(plate, 0.86);   // hip block
            return c;
        });
        // ---- arms (40, 16) and legs (0, 16), 2x12x2: plated struts, dark joints
        Painter strut = (h, x, y) -> {
            if (h.side() <= 1) return joint;
            int fy = h.fy();
            boolean arm = x >= 40;
            if (fy == 5 || fy == 6) return fy == 5 ? jointHi : joint;                       // elbow / knee
            if (arm && fy >= 10) return h.fx() == 0 ? jointHi : joint;                      // grip
            if (!arm && fy == 11) return shade(plate, 0.72);                                 // foot plate
            int c = shade(plate, 1.03 - 0.14 * (fy % 6) / 5.0 + (noise(x, y, seed + 2) - 0.5) * 0.08);
            if (h.side() == 2 || h.side() == 4) c = shade(c, 0.9);
            if (h.side() == 5 && h.fx() == 0) c = mix(c, seam, 0.5);                        // actuator line
            return c;
        };
        box(img, 40, 16, 2, 12, 2, strut);
        box(img, 0, 16, 2, 12, 2, strut);

        if (frost) rime(img, seed, 1.0);
        mask(img, van);
        return img;
    }

    /** Frost on the Frost Shell: speckled rime, heavier on top faces and along upper edges. */
    static void rime(BufferedImage img, int seed, double strength) {
        int rime = rgb("F4FBFF"), ice = rgb("BFE6F2");
        for (int y = 0; y < 32; y++)
            for (int x = 0; x < 64; x++) {
                if ((img.getRGB(x, y) >>> 24) == 0) continue;
                boolean top = (y < 8 && x >= 8 && x < 16) || (y >= 16 && y < 20 && x >= 20 && x < 28)
                        || (y >= 16 && y < 18);
                boolean upper = (y >= 8 && y <= 9) || (y >= 18 && y <= 21 && x < 48);
                double n = noise(x, y, seed + 11);
                if ((top && n > 1 - 0.4 * strength) || (upper && n > 1 - 0.18 * strength) || n > 1 - 0.03 * strength)
                    img.setRGB(x, y, 0xFF000000 | (n > 0.8 ? rime : mix(img.getRGB(x, y) & 0xFFFFFF, ice, 0.6)));
            }
    }

    /** The Frost Shell's outer layer: a torn, frozen thermal wrap with the STEWARD hex on the chest. */
    static BufferedImage frostWrap() throws Exception {
        BufferedImage van = vanilla("skeleton/stray_overlay.png");
        BufferedImage img = image(64, 32);
        int cloth = rgb("6E7E8B"), band = rgb("56636E"), fray = rgb("434D56");
        Painter wrap = (h, x, y) -> {
            int c = shade(cloth, 1.06 - 0.16 * h.fy() / Math.max(1, h.fh() - 1) + (noise(x, y, 41) - 0.5) * 0.1);
            if (h.side() >= 2 && h.fy() % 4 == 3) c = band;                                  // wrap turns
            if (!opaque(van, x, y + 1) && h.side() >= 2) c = fray;                         // torn edge
            return c;
        };
        box(img, 0, 0, 8, 8, 8, wrap);                  // hood
        box(img, 16, 16, 8, 12, 4, (h, x, y) -> {        // body, with the stencil on the chest
            int c = wrap.paint(h, x, y);
            if (h.side() == 3 && hex(h.fx(), h.fy(), 1, 1) && noise(x, y, 43) > 0.2) c = mix(c, rgb("8FB4D2"), 0.6);
            return c;
        });
        box(img, 40, 16, 4, 12, 4, wrap);               // sleeves
        box(img, 0, 16, 4, 12, 4, wrap);                // leg wraps
        rime(img, 47, 0.5);
        mask(img, van);
        return img;
    }

    /** The eye slit alone, for the emissive layer. The Frost Shell's amber is dimmer. */
    static BufferedImage shellGlow(boolean frost) {
        BufferedImage img = image(64, 32);
        int edge = frost ? rgb("6E4818") : rgb("2FB8C8"), core = frost ? rgb("B07428") : rgb("9FFBFF");
        int[] row = {edge, core, core, edge};
        for (int i = 0; i < 4; i++) img.setRGB(8 + 2 + i, 8 + 3, 0xFF000000 | row[i]);
        return img;
    }

    // ================================================================ Bloom (creeper)

    /**
     * A Truce-edited fungus: a mottled pale-green cap with spore spots, gills under the rim, the creeper's
     * face as dark spore pits, a fibrous stalk with blisters, and root feet. The vanilla layout is opaque.
     */
    static BufferedImage bloom() throws Exception {
        BufferedImage van = vanilla("creeper/creeper.png");
        BufferedImage img = image(64, 32);
        int capLight = rgb("EAF0CF"), capMid = rgb("B5D8A6"), cyan = rgb("7FCFC3"), deep = rgb("4F7D6E");
        int gillLight = rgb("E2DDBC"), gillDark = rgb("A39F7E"), spore = rgb("FBFDF0"), pit = rgb("1E3431");
        int pock = rgb("5C7F67"), stalk = rgb("CFE3CB"), vein = rgb("86B3A2");
        int pitRim = rgb("6FB6AD");
        // Mottled cap flesh.
        Painter capFlesh = (h, x, y) -> {
            double b = blob(x, y, 5);
            int c = b < 0.33 ? capLight : b < 0.75 ? capMid : cyan;
            c = shade(c, 0.96 + noise(x, y, 6) * 0.08);
            double n = noise(x, y, 9);
            if (n > 0.95) c = spore;
            else if (n > 0.89) c = pock;                                            // spore pocks
            return c;
        };
        // ---- head: the cap.
        boolean[][] face = new boolean[8][8];
        for (int[] p : new int[][]{{1, 2}, {2, 2}, {1, 3}, {2, 3}, {5, 2}, {6, 2}, {5, 3}, {6, 3},
                {3, 4}, {4, 4}, {2, 5}, {3, 5}, {4, 5}, {5, 5}, {2, 6}, {3, 6}, {4, 6}, {5, 6}, {2, 7}, {5, 7}})
            face[p[1]][p[0]] = true;
        box(img, 0, 0, 8, 8, 8, (h, x, y) -> {
            int fx = h.fx(), fy = h.fy();
            switch (h.side()) {
                case 0: return capFlesh.paint(h, x, y);
                case 1: {   // underside: gills radiating from the stalk
                    double ang = Math.atan2(fy - 3.5, fx - 3.5);
                    boolean ridge = ((int) Math.floor((ang + Math.PI) / (Math.PI / 6))) % 2 == 0;
                    return shade(ridge ? gillLight : gillDark, 0.85);
                }
                case 3:
                    // Spore pits in the creeper's face: dark, with a sickly cyan lip under each opening.
                    if (face[fy][fx]) return pit;
                    if (fy > 0 && face[fy - 1][fx]) return pitRim;
                    // fall through: the rest of the front is cap and gills like the sides
                default: {
                    if (fy <= 2) return capFlesh.paint(h, x, y);                       // cap rim
                    if (fy == 3) return shade(gillDark, 0.62);                        // shadow under the rim
                    int g = (fx % 2 == 0) ? gillLight : gillDark;                     // gills
                                        if (noise(x, y, 13) > 0.85) g = mix(g, cyan, 0.5);
                    return shade(g, 1.0 - 0.04 * (fy - 3));
                }
            }
        });
        // ---- body: the stalk, fibrous, with spore spots and blisters, darker toward the root.
        box(img, 16, 16, 8, 12, 4, (h, x, y) -> {
            double b = blob(x, y, 21);
            int c = b < 0.45 ? stalk : b < 0.8 ? mix(stalk, cyan, 0.45) : mix(stalk, capMid, 0.6);
            if (h.side() >= 2 && noise(x, 0, 22) > 0.6 && noise(x, y, 23) > 0.3) c = mix(c, vein, 0.55);   // fibres
            if (h.side() >= 2) c = mix(c, deep, Math.max(0, (h.fy() - 7) / 7.0));
            double n = noise(x, y, 24);
            if (n > 0.965) c = spore;
            else if (n > 0.945) c = rgb("BFE9E0");                                         // a blister ready to burst
            if (h.side() == 1) c = deep;
            return c;
        });
        // ---- legs: root feet.
        box(img, 0, 16, 4, 6, 4, (h, x, y) -> {
            int c = mix(deep, capMid, 0.35 + noise(x, y, 31) * 0.2);
            if (h.side() >= 2 && h.fy() >= 4) c = (h.fx() + h.fy()) % 3 == 0 ? rgb("4E5442") : rgb("6B6E56");   // root
            if (h.side() == 1) c = rgb("3E4235");
            return c;
        });
        mask(img, van);
        return img;
    }

    // ================================================================ Observer (enderman)

    static final int OBS_BASE = rgb("141A25"), OBS_PANEL = rgb("1A2232"), OBS_EDGE = rgb("2A3C55"),
            OBS_SEAM = rgb("0A0E15"), OBS_ACCENT = rgb("22466A");

    /**
     * A STEWARD watcher: blue-black plates with bevelled edges, a lens housing for each eye, a vented
     * jaw, a dim blue strip down the chest, and telescoping struts for limbs.
     */
    static BufferedImage observer() throws Exception {
        BufferedImage van = vanilla("enderman/enderman.png");
        BufferedImage img = image(64, 32);
        Painter plate = (h, x, y) -> {
            int c = shade(noise(x / 2, y / 3, 51) > 0.5 ? OBS_PANEL : OBS_BASE, 0.95 + noise(x, y, 52) * 0.1);
            if (h.side() >= 2 && h.fy() == 0) c = OBS_EDGE;                                  // bevel catch-light
            if (h.side() >= 2 && h.fy() == h.fh() - 1) c = OBS_SEAM;
            return c;
        };
        // ---- head (0, 0)
        box(img, 0, 0, 8, 8, 8, (h, x, y) -> {
            int c = plate.paint(h, x, y);
            if (h.side() == 3) {
                int fx = h.fx(), fy = h.fy();
                boolean eyeCol = fx <= 2 || fx >= 5;
                if (eyeCol && (fy == 3 || fy == 5)) c = rgb("202C3C");                      // housing rim
                if (eyeCol && fy == 4) c = (fx == 1 || fx == 6) ? rgb("1F3A55") : rgb("0A0D13");   // lens
                if ((fx == 3 || fx == 4) && fy >= 2) c = fx == 3 ? OBS_SEAM : c;            // centre seam
            }
            if (h.side() == 0 && (h.fx() == 0 || h.fx() == 7 || h.fy() == 0 || h.fy() == 7)) c = OBS_EDGE;
            return c;
        });
        // ---- the jaw ("hat", 0, 16): only its lower rows are opaque.
        box(img, 0, 16, 8, 8, 8, (h, x, y) -> {
            int c = plate.paint(h, x, y);
            if (h.side() >= 2 && h.fx() % 2 == 1 && h.fy() >= 5 && h.fy() < 7) c = OBS_SEAM;   // vents
            if (h.side() == 1) c = OBS_SEAM;
            return c;
        });
        // ---- body (32, 16)
        box(img, 32, 16, 8, 12, 4, (h, x, y) -> {
            int c = plate.paint(h, x, y);
            if (h.side() >= 2 && h.fy() % 4 == 3) c = OBS_SEAM;                              // plate rows
            if (h.side() == 3 && (h.fx() == 3 || h.fx() == 4) && h.fy() >= 1 && h.fy() <= 6) c = OBS_ACCENT;
            if (h.side() == 5 && hex(h.fx(), h.fy(), 1, 2)) c = mix(c, OBS_ACCENT, 0.7);   // STEWARD hex on the back
            return c;
        });
        // ---- limbs (56, 0, 2x30x2): telescoping struts
        box(img, 56, 0, 2, 30, 2, (h, x, y) -> {
            if (h.side() <= 1) return OBS_SEAM;
            int seg = h.fy() % 7;
            int c = shade(OBS_BASE, 0.95 + noise(x, y, 53) * 0.1);
            if (seg == 0) c = OBS_EDGE;
            if (seg == 6) c = OBS_SEAM;
            if (h.side() == 3 && h.fx() == 0 && seg > 0 && seg < 6) c = mix(c, OBS_EDGE, 0.4);
            return c;
        });
        mask(img, van);
        return img;
    }

    /** The lens apertures: barely lit when the Observer is calm, bright when stared at. */
    static BufferedImage observerEyes(boolean stared) {
        BufferedImage img = image(64, 32);
        for (int cx : new int[]{9, 14}) {
            if (stared) {
                img.setRGB(cx, 12, 0xFFE8FFFF);
                img.setRGB(cx - 1, 12, 0xFF5FF4FF);
                img.setRGB(cx + 1, 12, 0xFF5FF4FF);
                img.setRGB(cx, 11, 0xFF2A8FB0);
                img.setRGB(cx, 13, 0xFF2A8FB0);
            } else {
                img.setRGB(cx, 12, 0xFF2E5E86);
                img.setRGB(cx - 1, 12, 0xFF0E1C2A);
                img.setRGB(cx + 1, 12, 0xFF0E1C2A);
            }
        }
        return img;
    }

    // ================================================================ preview sheet

    /** Every texture at 8x, plus a rough front view of each mob (front faces stacked), on a mid-grey ground. */
    static void preview(BufferedImage... imgs) throws Exception {
        int s = 4, pad = 8, top = 400;
        int w = 2 * (64 * s + pad) + pad, h = top + 4 * (32 * s + pad) + pad;
        BufferedImage sheet = image(w, h);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) sheet.setRGB(x, y, ((x / 12 + y / 12) % 2 == 0) ? 0xFF6A6A6A : 0xFF606060);
        // Front views, scale 8: shell, frost shell (+wrap), bloom, observer (calm and stared).
        humanoidFront(sheet, imgs[0], null, imgs[1], pad, pad, 8);
        humanoidFront(sheet, imgs[2], imgs[3], imgs[4], pad + 140, pad, 8);
        creeperFront(sheet, imgs[5], pad + 280, pad + 60, 8);
        observerFront(sheet, imgs[6], imgs[7], pad + 360, pad, 7);
        observerFront(sheet, imgs[6], imgs[8], pad + 440, pad, 7);
        // The raw textures (glow layers skipped), two columns at 4x.
        int[] raw = {0, 2, 3, 5, 6};
        for (int i = 0; i < raw.length; i++)
            blit(sheet, imgs[raw[i]], 0, 0, 64, 32, pad + (i % 2) * (64 * s + pad), top + (i / 2) * (32 * s + pad), s);
        ImageIO.write(sheet, "png", new File(previews, "recast_sheet.png"));
    }

    static void blit(BufferedImage dst, BufferedImage src, int sx, int sy, int sw, int sh, int dx, int dy, int s) {
        for (int y = 0; y < sh * s; y++)
            for (int x = 0; x < sw * s; x++) {
                int c = src.getRGB(sx + x / s, sy + y / s);
                if ((c >>> 24) != 0 && dx + x < dst.getWidth() && dy + y < dst.getHeight()) dst.setRGB(dx + x, dy + y, c);
            }
    }

    static void glowBlit(BufferedImage dst, BufferedImage src, int sx, int sy, int sw, int sh, int dx, int dy, int s) {
        for (int y = 0; y < sh * s; y++)
            for (int x = 0; x < sw * s; x++) {
                int c = src.getRGB(sx + x / s, sy + y / s);
                if ((c >>> 24) == 0) continue;
                int d = dst.getRGB(dx + x, dy + y);
                int r = Math.min(255, ((c >> 16) & 255) + ((d >> 16) & 255)), g = Math.min(255, ((c >> 8) & 255) + ((d >> 8) & 255)),
                        b = Math.min(255, (c & 255) + (d & 255));
                dst.setRGB(dx + x, dy + y, 0xFF000000 | (r << 16) | (g << 8) | b);
            }
    }

    static void humanoidFront(BufferedImage dst, BufferedImage t, BufferedImage over, BufferedImage glow, int x, int y, int s) {
        for (BufferedImage img : over == null ? new BufferedImage[]{t} : new BufferedImage[]{t, over}) {
            boolean wide = img == over;
            int aw = wide ? 4 : 2;
            blit(dst, img, 8, 8, 8, 8, x + 4 * s, y, s);                          // head front
            blit(dst, img, 20, 20, 8, 12, x + 4 * s, y + 8 * s, s);               // body front
            blit(dst, img, 40 + aw, 16 + aw, aw, 12, x + (4 - aw) * s, y + 8 * s, s);   // right arm
            blit(dst, img, 40 + aw, 16 + aw, aw, 12, x + 12 * s, y + 8 * s, s);   // left arm
            blit(dst, img, aw, 16 + aw, aw, 12, x + (8 - aw) * s, y + 20 * s, s); // legs
            blit(dst, img, aw, 16 + aw, aw, 12, x + 8 * s, y + 20 * s, s);
        }
        glowBlit(dst, glow, 8, 8, 8, 8, x + 4 * s, y, s);
    }

    static void creeperFront(BufferedImage dst, BufferedImage t, int x, int y, int s) {
        blit(dst, t, 8, 8, 8, 8, x, y, s);
        blit(dst, t, 20, 20, 8, 12, x, y + 8 * s, s);
        blit(dst, t, 4, 20, 4, 6, x, y + 20 * s, s);
        blit(dst, t, 4, 20, 4, 6, x + 4 * s, y + 20 * s, s);
    }

    static void observerFront(BufferedImage dst, BufferedImage t, BufferedImage eyes, int x, int y, int s) {
        blit(dst, t, 8, 8, 8, 8, x + 2 * s, y, s);
        blit(dst, t, 8, 24, 8, 8, x + 2 * s, y, s);                               // jaw over the head
        glowBlit(dst, eyes, 8, 8, 8, 8, x + 2 * s, y, s);
        blit(dst, t, 40, 20, 8, 12, x + 2 * s, y + 8 * s, s);
        blit(dst, t, 58, 2, 2, 30, x, y + 8 * s, s);
        blit(dst, t, 58, 2, 2, 30, x + 10 * s, y + 8 * s, s);
        blit(dst, t, 58, 2, 2, 30, x + 3 * s, y + 20 * s, s);
        blit(dst, t, 58, 2, 2, 30, x + 7 * s, y + 20 * s, s);
    }
}

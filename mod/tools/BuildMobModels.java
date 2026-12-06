// Builds the final models, textures and animations for All Clear's mobs (the mob plan's Looks steps:
// R5 Restless, F8 Facsimile, W6 crew). GeckoLib / Bedrock geometry 1.12.0.
//
// Run from the repo root:   java mod/tools/BuildMobModels.java [preview-folder]
//
// Bone names are a contract with the Java side (see mod/README.md): head, body, right_arm, left_arm,
// right_leg, left_leg, plus any extra bones a model's animations use.

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class BuildMobModels {
    static final String ASSETS = "mod/src/main/resources/assets/allclear/";
    static File previews;

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        if (args.length > 0) {
            previews = new File(args[0]);
            previews.mkdirs();
        }
        restless();
        facsimile();
        crewFaces();
        System.out.println("Done.");
    }

    // ================================================================ geometry helpers

    /** A bone with cubes. Cube = origin xyz, size xyz, uv u v (box UV). */
    record Cube(double x, double y, double z, double w, double h, double d, int u, int v, double inflate) {
        Cube(double x, double y, double z, double w, double h, double d, int u, int v) {
            this(x, y, z, w, h, d, u, v, 0);
        }
    }

    record Bone(String name, String parent, double px, double py, double pz, double rx, double ry, double rz, List<Cube> cubes) {}

    static Bone bone(String name, String parent, double px, double py, double pz, Cube... cubes) {
        return new Bone(name, parent, px, py, pz, 0, 0, 0, List.of(cubes));
    }

    static Bone bone(String name, String parent, double px, double py, double pz, double rx, double ry, double rz, Cube... cubes) {
        return new Bone(name, parent, px, py, pz, rx, ry, rz, List.of(cubes));
    }

    static String geo(String id, int tw, int th, double boundsW, double boundsH, List<Bone> bones) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"format_version\": \"1.12.0\",\n  \"minecraft:geometry\": [\n    {\n");
        sb.append("      \"description\": {\"identifier\": \"geometry.").append(id).append("\", \"texture_width\": ").append(tw)
                .append(", \"texture_height\": ").append(th).append(", \"visible_bounds_width\": ").append(n(boundsW))
                .append(", \"visible_bounds_height\": ").append(n(boundsH)).append(", \"visible_bounds_offset\": [0, ")
                .append(n(boundsH / 2)).append(", 0]},\n      \"bones\": [\n");
        List<String> bs = new ArrayList<>();
        for (Bone b : bones) {
            StringBuilder o = new StringBuilder("        {\"name\": \"" + b.name() + "\"");
            if (b.parent() != null) o.append(", \"parent\": \"").append(b.parent()).append("\"");
            o.append(", \"pivot\": [").append(n(b.px())).append(", ").append(n(b.py())).append(", ").append(n(b.pz())).append("]");
            if (b.rx() != 0 || b.ry() != 0 || b.rz() != 0)
                o.append(", \"rotation\": [").append(n(b.rx())).append(", ").append(n(b.ry())).append(", ").append(n(b.rz())).append("]");
            if (!b.cubes().isEmpty()) {
                List<String> cs = new ArrayList<>();
                for (Cube c : b.cubes())
                    cs.add("{\"origin\": [" + n(c.x()) + ", " + n(c.y()) + ", " + n(c.z()) + "], \"size\": [" + n(c.w()) + ", "
                            + n(c.h()) + ", " + n(c.d()) + "], \"uv\": [" + c.u() + ", " + c.v() + "]"
                            + (c.inflate() != 0 ? ", \"inflate\": " + n(c.inflate()) : "") + "}");
                o.append(",\n          \"cubes\": [\n            ").append(String.join(",\n            ", cs)).append("\n          ]");
            }
            bs.add(o.append("}").toString());
        }
        sb.append(String.join(",\n", bs)).append("\n      ]\n    }\n  ]\n}\n");
        return sb.toString();
    }

    static String n(double v) {
        if (v == Math.rint(v)) return Long.toString((long) v);
        return String.format("%.3f", v).replaceAll("0+$", "");
    }

    // ================================================================ animation helpers

    /** One bone channel: keyframes as time -> [x, y, z]. */
    static String channel(String kind, double[][] keys) {
        List<String> ks = new ArrayList<>();
        for (double[] k : keys) ks.add("\"" + n(k[0]) + "\": [" + n(k[1]) + ", " + n(k[2]) + ", " + n(k[3]) + "]");
        return "\"" + kind + "\": {" + String.join(", ", ks) + "}";
    }

    record Track(String bone, String rotation, String position) {}

    static Track rot(String bone, double[][] keys) {
        return new Track(bone, channel("rotation", keys), null);
    }

    static Track pos(String bone, double[][] keys) {
        return new Track(bone, null, channel("position", keys));
    }

    static String animation(String name, double length, boolean loop, Track... tracks) {
        // Merge tracks per bone.
        java.util.LinkedHashMap<String, List<String>> perBone = new java.util.LinkedHashMap<>();
        for (Track t : tracks) {
            perBone.computeIfAbsent(t.bone(), k -> new ArrayList<>());
            if (t.rotation() != null) perBone.get(t.bone()).add(t.rotation());
            if (t.position() != null) perBone.get(t.bone()).add(t.position());
        }
        List<String> bones = new ArrayList<>();
        perBone.forEach((b, ch) -> bones.add("        \"" + b + "\": {" + String.join(", ", ch) + "}"));
        return "    \"" + name + "\": {\n      \"loop\": " + loop + ",\n      \"animation_length\": " + n(length)
                + ",\n      \"bones\": {\n" + String.join(",\n", bones) + "\n      }\n    }";
    }

    static String animations(String... anims) {
        return "{\n  \"format_version\": \"1.8.0\",\n  \"animations\": {\n" + String.join(",\n", anims) + "\n  },\n  \"geckolib_format_version\": 2\n}\n";
    }

    /** A smooth loop: value goes a -> b -> a over the length. */
    static double[][] swing(double len, double ax, double ay, double az, double bx, double by, double bz) {
        return new double[][]{{0, ax, ay, az}, {len / 2, bx, by, bz}, {len, ax, ay, az}};
    }

    // ================================================================ painting helpers

    static int rgb(String hex) {
        return Integer.parseInt(hex, 16);
    }

    static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    static int shade(int c, double f) {
        int r = Math.min(255, (int) Math.round(((c >> 16) & 255) * f));
        int g = Math.min(255, (int) Math.round(((c >> 8) & 255) * f));
        int b = Math.min(255, (int) Math.round((c & 255) * f));
        return (r << 16) | (g << 8) | b;
    }

    /** Box-UV faces of a cube at (u, v), size w x h x d: each face's rectangle {x, y, w, h}. */
    static int[][] faces(int u, int v, int w, int h, int d) {
        return new int[][]{
                {u + d, v, w, d},              // 0 up
                {u + d + w, v, w, d},          // 1 down
                {u, v + d, d, h},              // 2 east (right side of the model)
                {u + d, v + d, w, h},          // 3 north (front)
                {u + d + w, v + d, d, h},      // 4 west
                {u + 2 * d + w, v + d, w, h},  // 5 south (back)
        };
    }

    /** Fills every face of a cube with a base colour, with grain and a light-to-dark top-to-bottom gradient. */
    static void paintCube(BufferedImage img, int u, int v, int w, int h, int d, int base, Random r) {
        for (int[] f : faces(u, v, w, h, d))
            for (int y = f[1]; y < f[1] + f[3]; y++)
                for (int x = f[0]; x < f[0] + f[2]; x++) {
                    double t = f[3] <= 1 ? 0 : (y - f[1]) / (double) (f[3] - 1);
                    int c = shade(base, 1.06 - 0.16 * t + (r.nextDouble() - 0.5) * 0.08);
                    img.setRGB(x, y, 0xFF000000 | c);
                }
    }

    /** A thin branching vein: a random walk of a darker colour over a rectangle. */
    static void vein(BufferedImage img, int x0, int y0, int w, int h, int color, Random r, int steps) {
        int x = x0 + r.nextInt(Math.max(1, w)), y = y0 + r.nextInt(Math.max(1, h));
        for (int i = 0; i < steps; i++) {
            if (x >= x0 && x < x0 + w && y >= y0 && y < y0 + h && (img.getRGB(x, y) >>> 24) != 0) {
                int old = img.getRGB(x, y) & 0xFFFFFF;
                img.setRGB(x, y, 0xFF000000 | mix(old, color, 0.55));
            }
            y += r.nextInt(3) == 0 ? 0 : 1;
            x += r.nextInt(3) - 1;
            if (r.nextInt(7) == 0) vein(img, x0, y0, w, h, color, r, steps / 3);
        }
    }

    static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    static void write(BufferedImage img, String rel) throws Exception {
        File out = new File(ASSETS + rel + ".png");
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        if (previews != null) {
            int s = 8;
            BufferedImage big = image(img.getWidth() * s, img.getHeight() * s);
            for (int y = 0; y < big.getHeight(); y++)
                for (int x = 0; x < big.getWidth(); x++) big.setRGB(x, y, img.getRGB(x / s, y / s));
            ImageIO.write(big, "png", new File(previews, rel.replace('/', '_') + ".png"));
        }
    }

    static void text(String path, String content) throws Exception {
        File f = new File(path);
        f.getParentFile().mkdirs();
        Files.writeString(f.toPath(), content, StandardCharsets.UTF_8);
    }

    // ================================================================ player-layout humanoids (F8, C7)

    /** The standard 64x64 player-skin parts: {u, v, w, h, d}. */
    static final int[] HEAD = {0, 0, 8, 8, 8}, HAT = {32, 0, 8, 8, 8}, BODY = {16, 16, 8, 12, 4}, JACKET = {16, 32, 8, 12, 4},
            R_ARM = {40, 16, 4, 12, 4}, R_SLEEVE = {40, 32, 4, 12, 4}, L_ARM = {32, 48, 4, 12, 4}, L_SLEEVE = {48, 48, 4, 12, 4},
            R_LEG = {0, 16, 4, 12, 4}, R_PANT = {0, 32, 4, 12, 4}, L_LEG = {16, 48, 4, 12, 4}, L_PANT = {0, 48, 4, 12, 4};

    static int[] face(int[] part, int side) {
        return faces(part[0], part[1], part[2], part[3], part[4])[side];
    }

    static void fill(BufferedImage img, int[] part, int color, Random r) {
        paintCube(img, part[0], part[1], part[2], part[3], part[4], color, r);
    }

    /** Fills the rows {@code y0..y1} (0 = top of the face) of one face of a part. */
    static void band(BufferedImage img, int[] part, int side, int y0, int y1, int color) {
        int[] f = face(part, side);
        for (int y = f[1] + Math.max(0, y0); y <= f[1] + Math.min(f[3] - 1, y1); y++)
            for (int x = f[0]; x < f[0] + f[2]; x++) img.setRGB(x, y, 0xFF000000 | color);
    }

    static void bandAll(BufferedImage img, int[] part, int y0, int y1, int color) {
        for (int side = 2; side <= 5; side++) band(img, part, side, y0, y1, color);
    }

    static void px(BufferedImage img, int x, int y, int color) {
        img.setRGB(x, y, 0xFF000000 | color);
    }

    /** The white hex light behind the face (A2.9), at (56, 0). Drawn into the texture and the glowmask. */
    static void faceLight(BufferedImage img) {
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) {
                // A tiny hex net: a pixel-art honeycomb that reads at 8x8.
                boolean line = (y == 0 || y == 4) ? (x % 4 != 3) : ((x + (y < 4 ? 0 : 2)) % 4 == 3);
                img.setRGB(56 + x, y, 0xFF000000 | (line ? rgb("FFFFFF") : rgb("A6F2FF")));
            }
    }

    // ================================================================ F8 Facsimile

    /**
     * The Facsimile body: the player-skin layout so skins can be painted anywhere, its face split
     * into two panels (face_right / face_left) over the hex light (face_light), plus an outer layer
     * (hair, apron, robe) like a player skin's second layer. Variants: four disguised settlers and the
     * bare android.
     */
    static void facsimile() throws Exception {
        List<Bone> bones = List.of(
                bone("root", null, 0, 0, 0),
                bone("body", "root", 0, 24, 0,
                        new Cube(-4, 12, -2, 8, 12, 4, 16, 16),
                        new Cube(-4, 12, -2, 8, 12, 4, 16, 32, 0.25)),
                bone("head", "body", 0, 24, 0,
                        new Cube(-4, 24, -4, 8, 8, 8, 0, 0),
                        new Cube(-4, 24, -4, 8, 8, 8, 32, 0, 0.5)),
                bone("face_light", "head", 0, 28, -4.1, new Cube(-4, 24, -4.1, 8, 8, 0, 56, 0)),
                bone("face_right", "head", -4, 28, -4.25, new Cube(-4, 24, -4.25, 4, 8, 0, 8, 8)),
                bone("face_left", "head", 4, 28, -4.25, new Cube(0, 24, -4.25, 4, 8, 0, 12, 8)),
                bone("right_arm", "body", -5, 22, 0,
                        new Cube(-8, 12, -2, 4, 12, 4, 40, 16),
                        new Cube(-8, 12, -2, 4, 12, 4, 40, 32, 0.25)),
                bone("left_arm", "body", 5, 22, 0,
                        new Cube(4, 12, -2, 4, 12, 4, 32, 48),
                        new Cube(4, 12, -2, 4, 12, 4, 48, 48, 0.25)),
                bone("right_leg", "root", -1.9, 12, 0,
                        new Cube(-3.9, 0, -2, 4, 12, 4, 0, 16),
                        new Cube(-3.9, 0, -2, 4, 12, 4, 0, 32, 0.25)),
                bone("left_leg", "root", 1.9, 12, 0,
                        new Cube(-0.1, 0, -2, 4, 12, 4, 16, 48),
                        new Cube(-0.1, 0, -2, 4, 12, 4, 0, 48, 0.25)));
        text(ASSETS + "geo/entity/facsimile.geo.json", geo("facsimile", 64, 64, 2, 3, bones));

        String[] skins = {"E9C7A3", "D9AE86", "C9956B", "F0D2B5"};
        String[] hairs = {"6B4A30", "4A3020", "8A5A36", "5A3C26"};
        for (int i = 0; i < 4; i++) {
            BufferedImage img = settler(rgb(skins[i]), rgb(hairs[i]), i, 100 + i, rgb("F2EEE6"), rgb("A8C5E2"));
            write(img, "textures/entity/facsimile_settler_" + (i + 1));
            write(glowOnlyFaceLight(), "textures/entity/facsimile_settler_" + (i + 1) + "_glowmask");
        }
        BufferedImage android = android();
        write(android, "textures/entity/facsimile_android");
        BufferedImage glow = glowOnlyFaceLight();
        int[] f = face(HEAD, 3);
        for (int x : new int[]{1, 2, 5, 6}) px(glow, f[0] + x, f[1] + 4, rgb("FFFFFF"));       // eyes
        int[] chest = face(BODY, 3);
        for (int y = 2; y <= 8; y++) { px(glow, chest[0] + 3, chest[1] + y, rgb("5FF4FF")); px(glow, chest[0] + 4, chest[1] + y, rgb("5FF4FF")); }
        write(glow, "textures/entity/facsimile_android_glowmask");
    }

    static BufferedImage glowOnlyFaceLight() {
        BufferedImage g = image(64, 64);
        faceLight(g);
        return g;
    }

    /**
     * A disguised settler (A2.2, A2.3): a kind human face, brown hair in one of four styles, a long
     * white robe and a faded powder-blue apron.
     */
    static BufferedImage settler(int skin, int hair, int style, long seed, int robe, int apron) {
        Random r = new Random(seed);
        BufferedImage img = image(64, 64);
        fill(img, HEAD, skin, r);
        fill(img, BODY, robe, r);
        fill(img, R_ARM, robe, r);
        fill(img, L_ARM, robe, r);
        fill(img, R_LEG, robe, r);
        fill(img, L_LEG, robe, r);
        // Hands and shoes.
        bandAll(img, R_ARM, 9, 11, skin);
        bandAll(img, L_ARM, 9, 11, skin);
        bandAll(img, R_LEG, 10, 11, rgb("7A5A44"));
        bandAll(img, L_LEG, 10, 11, rgb("7A5A44"));
        // Hair on the head itself: top, back, and the sides down to the ears.
        band(img, HEAD, 0, 0, 7, hair);
        band(img, HEAD, 5, 0, style == 0 ? 3 : 7, hair);
        band(img, HEAD, 2, 0, style == 0 ? 1 : 3, hair);
        band(img, HEAD, 4, 0, style == 0 ? 1 : 3, hair);
        band(img, HEAD, 3, 0, 0, hair);                        // fringe
        // Face (the north face of the head, split down the middle by the panels).
        int[] f = face(HEAD, 3);
        int fx = f[0], fy = f[1];
        int brow = shade(hair, 0.85), eye = rgb("2A1E16"), mouth = rgb("6E3A30");
        px(img, fx + 1, fy + 3, brow); px(img, fx + 2, fy + 3, brow); px(img, fx + 5, fy + 3, brow); px(img, fx + 6, fy + 3, brow);
        px(img, fx + 1, fy + 4, rgb("FFFFFF")); px(img, fx + 2, fy + 4, eye);
        px(img, fx + 5, fy + 4, eye); px(img, fx + 6, fy + 4, rgb("FFFFFF"));
        px(img, fx + 3, fy + 5, shade(skin, 0.9)); px(img, fx + 4, fy + 5, shade(skin, 0.9));
        px(img, fx + 2, fy + 6, mouth); px(img, fx + 3, fy + 7, mouth); px(img, fx + 4, fy + 7, mouth); px(img, fx + 5, fy + 6, mouth);
        faceLight(img);
        // Outer layer: hair volume by style, the apron, the robe's hem.
        hairLayer(img, hair, style, r);
        int[] jf = face(JACKET, 3);
        for (int y = jf[1] + 1; y < jf[1] + jf[3]; y++)
            for (int x = jf[0] + 1; x < jf[0] + jf[2] - 1; x++)
                img.setRGB(x, y, 0xFF000000 | shade(y == jf[1] + 5 ? shade(apron, 0.82) : apron, 0.97 + r.nextDouble() * 0.06));
        for (int[] pant : new int[][]{R_PANT, L_PANT}) {
            int[] pf = face(pant, 3);
            for (int y = pf[1]; y < pf[1] + 6; y++)
                for (int x = pf[0]; x < pf[0] + pf[2]; x++)
                    if (!(pant == R_PANT && x == pf[0]) && !(pant == L_PANT && x == pf[0] + pf[2] - 1))
                        img.setRGB(x, y, 0xFF000000 | shade(apron, 0.97 + r.nextDouble() * 0.06));
        }
        return img;
    }

    /** Hair on the hat layer: 0 short, 1 bob, 2 long (to the shoulders), 3 bun. Front stays clear but for a fringe. */
    static void hairLayer(BufferedImage img, int hair, int style, Random r) {
        int dark = shade(hair, 0.82);
        java.util.function.IntBinaryOperator tone = (x, y) -> ((x + y) % 3 == 0) ? dark : hair;
        int[][] f = faces(HAT[0], HAT[1], HAT[2], HAT[3], HAT[4]);
        // Top: always.
        for (int y = f[0][1]; y < f[0][1] + f[0][3]; y++) for (int x = f[0][0]; x < f[0][0] + f[0][2]; x++) px(img, x, y, tone.applyAsInt(x, y));
        int depth = switch (style) { case 0 -> 2; case 1 -> 6; case 2 -> 8; default -> 3; };
        for (int side : new int[]{2, 4, 5}) {
            int[] s = f[side];
            int rows = side == 5 ? Math.max(depth, 4) : depth;
            for (int y = s[1]; y < s[1] + Math.min(s[3], rows); y++)
                for (int x = s[0]; x < s[0] + s[2]; x++) {
                    if (style == 1 && side != 5 && y == s[1] + rows - 1 && r.nextBoolean()) continue;   // ragged bob ends
                    px(img, x, y, tone.applyAsInt(x, y));
                }
        }
        // Fringe across the forehead.
        int[] front = f[3];
        for (int x = front[0]; x < front[0] + front[2]; x++) {
            px(img, x, front[1], tone.applyAsInt(x, front[1]));
            if (style != 0 && (x == front[0] || x == front[0] + front[2] - 1))
                for (int y = front[1]; y < front[1] + depth - 1; y++) px(img, x, y, tone.applyAsInt(x, y));
        }
        if (style == 2) {   // long hair falls down the back of the robe
            int[] back = face(JACKET, 5);
            for (int y = back[1]; y < back[1] + 5; y++) for (int x = back[0] + 1; x < back[0] + back[2] - 1; x++) px(img, x, y, tone.applyAsInt(x, y));
        }
        if (style == 3) {   // a bun on top, at the back
            int[] back = f[5];
            for (int x = back[0] + 2; x < back[0] + 6; x++) px(img, x, back[1], dark);
        }
    }

    /**
     * The bare android (A1.3, A4.2, A5.4): gray plated body, a smooth pale faceplate with a painted
     * smile and glowing white eyes, and a cyan strip down the chest.
     */
    static BufferedImage android() {
        Random r = new Random(77);
        int gray = rgb("9A9C9E"), plate = rgb("C9CBCD"), seam = rgb("6E7072"), joint = rgb("5A5C5E");
        BufferedImage img = image(64, 64);
        for (int[] part : new int[][]{HEAD, BODY, R_ARM, L_ARM, R_LEG, L_LEG}) fill(img, part, gray, r);
        // Panel seams every few rows, darker joints at the elbows and knees.
        for (int[] part : new int[][]{BODY, R_ARM, L_ARM, R_LEG, L_LEG}) {
            band(img, part, 2, 5, 5, seam); band(img, part, 3, 5, 5, seam); band(img, part, 4, 5, 5, seam); band(img, part, 5, 5, 5, seam);
        }
        for (int[] part : new int[][]{R_ARM, L_ARM, R_LEG, L_LEG}) bandAll(img, part, 6, 6, joint);
        // The faceplate.
        int[] f = face(HEAD, 3);
        for (int y = f[1] + 1; y < f[1] + 8; y++) for (int x = f[0]; x < f[0] + 8; x++) px(img, x, y, shade(plate, 0.98 + r.nextDouble() * 0.04));
        for (int x : new int[]{1, 2, 5, 6}) px(img, f[0] + x, f[1] + 4, rgb("F4FBFF"));
        int smile = rgb("6E7072");
        px(img, f[0] + 2, f[1] + 6, smile); px(img, f[0] + 3, f[1] + 7, smile); px(img, f[0] + 4, f[1] + 7, smile); px(img, f[0] + 5, f[1] + 6, smile);
        // The chest strip.
        int[] chest = face(BODY, 3);
        for (int y = 2; y <= 8; y++) { px(img, chest[0] + 3, chest[1] + y, rgb("5FF4FF")); px(img, chest[0] + 4, chest[1] + y, rgb("5FF4FF")); }
        faceLight(img);
        return img;
    }


    // ================================================================ W6 the five crew

    /**
     * The five missing Pilgrim crew (A1.3, A4.4, A4.5, A5.3): the player's white-and-orange survey suit
     * without the helmet, each with their own face. The suit, hair cut and eyelids come from the
     * existing crew textures (made from skins/all-clear-player.png); this repaints the faces so each
     * crew member is recognisable: eyes, brows, nose, mouth, freckles, stubble or beard.
     */
    static void crewFaces() throws Exception {
        int[] skins = {rgb("C68C64"), rgb("F0C8A8"), rgb("A8744E"), rgb("E8B894"), rgb("7A5038")};
        int[] irises = {rgb("4A2E1C"), rgb("3E6A9A"), rgb("4E7A42"), rgb("7A6234"), rgb("2A1C14")};
        int[] brows = {rgb("1E1612"), rgb("B08A4A"), rgb("4A2E1A"), rgb("7A3218"), rgb("55555C")};
        for (int i = 0; i < 5; i++) {
            String path = ASSETS + "textures/entity/crew_" + (i + 1) + ".png";
            BufferedImage src = ImageIO.read(new File(path));
            BufferedImage img = image(64, 64);
            img.getGraphics().drawImage(src, 0, 0, null);
            int skin = skins[i], fx = 8, fy = 8;
            Random r = new Random(600 + i);
            // Clear the face below the hairline back to skin, lightly shaded toward the jaw.
            for (int y = fy + 2; y < fy + 8; y++)
                for (int x = fx; x < fx + 8; x++) px(img, x, y, shade(skin, 1.03 - (y - fy - 2) * 0.03 + (r.nextDouble() - 0.5) * 0.03));
            // Brows (row 3), eyes (row 4: white, iris), nose (row 5), mouth (row 6).
            px(img, fx + 1, fy + 3, brows[i]); px(img, fx + 2, fy + 3, brows[i]);
            px(img, fx + 5, fy + 3, brows[i]); px(img, fx + 6, fy + 3, brows[i]);
            if (i == 2) { px(img, fx + 3, fy + 3, brows[i]); px(img, fx + 4, fy + 3, shade(skin, 0.9)); }      // thick brows
            px(img, fx + 1, fy + 4, rgb("F2F0EA")); px(img, fx + 2, fy + 4, irises[i]);
            px(img, fx + 5, fy + 4, irises[i]); px(img, fx + 6, fy + 4, rgb("F2F0EA"));
            px(img, fx + 3, fy + 5, shade(skin, 0.86)); px(img, fx + 4, fy + 5, shade(skin, 0.92));
            int mouth = mix(skin, rgb("6E2E26"), 0.6);
            switch (i) {
                case 0 -> { for (int x = 2; x <= 5; x++) px(img, fx + x, fy + 6, mouth); }                       // straight
                case 1 -> { px(img, fx + 2, fy + 6, mouth); px(img, fx + 3, fy + 7, mouth); px(img, fx + 4, fy + 7, mouth); px(img, fx + 5, fy + 6, mouth); }
                case 2 -> { for (int x = 2; x <= 5; x++) px(img, fx + x, fy + 6, x == 2 || x == 5 ? mouth : rgb("F2F0EA")); }   // grin
                case 3 -> { px(img, fx + 3, fy + 6, mouth); px(img, fx + 4, fy + 6, mouth); }
                default -> { for (int x = 3; x <= 4; x++) px(img, fx + x, fy + 6, mouth); }
            }
            if (i == 0) for (int x = 1; x <= 6; x++) if ((x + i) % 2 == 0) px(img, fx + x, fy + 7, shade(skin, 0.78));   // stubble
            if (i == 1 || i == 3) { px(img, fx + 1, fy + 5, mix(skin, rgb("B0744A"), 0.5)); px(img, fx + 6, fy + 5, mix(skin, rgb("B0744A"), 0.5)); px(img, fx + 2, fy + 5, mix(skin, rgb("B0744A"), 0.35)); }
            if (i == 4) {                                                                                        // short graying beard
                int gray = rgb("8A8A90"), dk = rgb("55555C");
                for (int x = 0; x < 8; x++) px(img, fx + x, fy + 7, (x % 2 == 0) ? gray : dk);
                px(img, fx, fy + 6, dk); px(img, fx + 7, fy + 6, dk); px(img, fx + 1, fy + 6, gray); px(img, fx + 6, fy + 6, gray);
            }
            // The eyelids (blinking) take the new skin tone.
            float[] lid = {0.6F, 0.86F, 1.0F, 1.0F, 0.86F, 0.6F};
            for (int k = 0; k < 6; k++) px(img, k, 0, shade(skin, lid[k]));
            write(img, "textures/entity/crew_" + (i + 1));
        }
    }

    // ================================================================ R5 the Restless

    /**
     * A1.2 / A2.7: gaunt, crawling on long arms like a quadruped, beige skin with gray veins, pale
     * sickly-green glowing eyes, the head hanging low and forward. The model faces -z.
     */
    static void restless() throws Exception {
        List<Bone> bones = List.of(
                bone("root", null, 0, 0, 0),
                // Torso, roughly level, chest slightly raised; a ridge of spine along the top.
                bone("body", "root", 0, 13, 5, -8, 0, 0,
                        new Cube(-4, 11, -9, 8, 5, 14, 0, 0),
                        new Cube(-1, 16, -8, 2, 1, 12, 24, 19)),
                // Thin neck and the head hung low in front of the chest.
                bone("head", "body", 0, 14, -9, 18, 0, 0,
                        new Cube(-3, 9.5, -15, 6, 6, 6, 0, 19),
                        new Cube(-2, 9, -15.5, 4, 2, 3, 44, 0)),           // jaw, jutting
                bone("right_arm", "body", -4.5, 14.5, -7, 0, 0, 8,
                        new Cube(-6.5, 5.5, -8.5, 3, 9, 3, 0, 32)),
                bone("right_forearm", "right_arm", -5, 6, -7, -25, 0, 0,
                        new Cube(-6.5, -2, -8.5, 3, 8, 3, 24, 32),
                        new Cube(-7, -3, -10, 4, 1, 4, 48, 32)),             // clawed hand
                bone("left_arm", "body", 4.5, 14.5, -7, 0, 0, -8,
                        new Cube(3.5, 5.5, -8.5, 3, 9, 3, 12, 32)),
                bone("left_forearm", "left_arm", 5, 6, -7, -25, 0, 0,
                        new Cube(3.5, -2, -8.5, 3, 8, 3, 36, 32),
                        new Cube(3, -3, -10, 4, 1, 4, 48, 37)),
                bone("right_leg", "root", -2.5, 11, 4.5, -35, 0, 0,
                        new Cube(-4, 4, 3, 3, 7, 3, 0, 44)),
                bone("right_shin", "right_leg", -2.5, 4.5, 4.5, 55, 0, 0,
                        new Cube(-4, -2.5, 3, 3, 7, 3, 24, 44)),
                bone("left_leg", "root", 2.5, 11, 4.5, -35, 0, 0,
                        new Cube(1, 4, 3, 3, 7, 3, 12, 44)),
                bone("left_shin", "left_leg", 2.5, 4.5, 4.5, 55, 0, 0,
                        new Cube(1, -2.5, 3, 3, 7, 3, 36, 44)));
        text(ASSETS + "geo/entity/restless.geo.json", geo("restless", 64, 64, 3, 2.5, bones));

        // Texture: beige skin, gray veins, ribs, darker joints and claws, glowing green eyes.
        Random r = new Random(1999);
        int skin = rgb("C8B597"), dark = rgb("9C8B70"), veinC = rgb("6F6C66"), claw = rgb("5B544B");
        BufferedImage img = image(64, 64);
        paintCube(img, 0, 0, 8, 5, 14, skin, r);            // torso
        paintCube(img, 24, 19, 2, 1, 12, dark, r);          // spine
        paintCube(img, 0, 19, 6, 6, 6, skin, r);            // head
        paintCube(img, 44, 0, 4, 2, 3, dark, r);            // jaw
        paintCube(img, 0, 32, 3, 9, 3, skin, r);
        paintCube(img, 12, 32, 3, 9, 3, skin, r);
        paintCube(img, 24, 32, 3, 8, 3, dark, r);
        paintCube(img, 36, 32, 3, 8, 3, dark, r);
        paintCube(img, 48, 32, 4, 1, 4, claw, r);
        paintCube(img, 48, 37, 4, 1, 4, claw, r);
        paintCube(img, 0, 44, 3, 7, 3, skin, r);
        paintCube(img, 12, 44, 3, 7, 3, skin, r);
        paintCube(img, 24, 44, 3, 7, 3, dark, r);
        paintCube(img, 36, 44, 3, 7, 3, dark, r);
        // Ribs: dark bars down the torso's sides (east and west faces).
        int[][] torso = faces(0, 0, 8, 5, 14);
        for (int side : new int[]{2, 4}) {
            int[] f = torso[side];
            for (int x = f[0] + 2; x < f[0] + f[2] - 4; x += 2)
                for (int y = f[1] + 1; y < f[1] + f[3] - 1; y++) img.setRGB(x, y, 0xFF000000 | shade(skin, 0.78));
        }
        // Gray veins everywhere skin shows.
        for (int i = 0; i < 12; i++) vein(img, 0, 0, 44, 19, veinC, r, 7);
        for (int i = 0; i < 4; i++) vein(img, 0, 19, 24, 12, veinC, r, 5);
        for (int i = 0; i < 10; i++) vein(img, 0, 32, 48, 22, veinC, r, 5);
        // The face: sunken eye sockets with pale green eyes, a dark mouth line.
        int[] face = faces(0, 19, 6, 6, 6)[3];
        int fx = face[0], fy = face[1];
        for (int x = fx; x < fx + 6; x++) img.setRGB(x, fy + 1, 0xFF000000 | shade(skin, 0.7));      // brow shadow
        int eye = rgb("B6FF8A");
        img.setRGB(fx + 1, fy + 2, 0xFF000000 | eye);
        img.setRGB(fx + 4, fy + 2, 0xFF000000 | eye);
        img.setRGB(fx + 1, fy + 3, 0xFF000000 | shade(skin, 0.6));
        img.setRGB(fx + 4, fy + 3, 0xFF000000 | shade(skin, 0.6));
        for (int x = fx + 1; x <= fx + 4; x++) img.setRGB(x, fy + 5, 0xFF000000 | rgb("3A2E26"));
        write(img, "textures/entity/restless");
        BufferedImage glow = image(64, 64);
        glow.setRGB(fx + 1, fy + 2, 0xFF000000 | eye);
        glow.setRGB(fx + 4, fy + 2, 0xFF000000 | eye);
        write(glow, "textures/entity/restless_glowmask");

        // Animations: idle, crawl (walk), lunge (attack), sniff, climb.
        String idle = animation("animation.restless.idle", 3.0, true,
                rot("body", swing(3, -8, 0, 0, -11, 0, 0)),
                rot("head", new double[][]{{0, 18, 0, 0}, {1, 22, 6, 0}, {2, 16, -5, 0}, {3, 18, 0, 0}}),
                rot("right_arm", swing(3, 0, 0, 8, -3, 0, 9)),
                rot("left_arm", swing(3, 0, 0, -8, -3, 0, -9)));
        double w = 0.8;
        String crawl = animation("animation.restless.walk", w, true,
                rot("body", new double[][]{{0, -8, 0, -2}, {w / 2, -8, 0, 2}, {w, -8, 0, -2}}),
                pos("body", new double[][]{{0, 0, 0, 0}, {w / 4, 0, 0.6, 0}, {w / 2, 0, 0, 0}, {3 * w / 4, 0, 0.6, 0}, {w, 0, 0, 0}}),
                rot("head", new double[][]{{0, 20, -4, 0}, {w / 2, 16, 4, 0}, {w, 20, -4, 0}}),
                rot("right_arm", swing(w, 30, 0, 8, -30, 0, 8)),
                rot("left_arm", swing(w, -30, 0, -8, 30, 0, -8)),
                rot("right_forearm", swing(w, -40, 0, 0, -10, 0, 0)),
                rot("left_forearm", swing(w, -10, 0, 0, -40, 0, 0)),
                rot("right_leg", swing(w, -55, 0, 0, -15, 0, 0)),
                rot("left_leg", swing(w, -15, 0, 0, -55, 0, 0)),
                rot("right_shin", swing(w, 70, 0, 0, 40, 0, 0)),
                rot("left_shin", swing(w, 40, 0, 0, 70, 0, 0)));
        String lunge = animation("animation.restless.attack", 0.6, false,
                rot("body", new double[][]{{0, -8, 0, 0}, {0.15, -28, 0, 0}, {0.3, 8, 0, 0}, {0.6, -8, 0, 0}}),
                pos("body", new double[][]{{0, 0, 0, 0}, {0.15, 0, 1, 2}, {0.3, 0, 0, -4}, {0.6, 0, 0, 0}}),
                rot("head", new double[][]{{0, 18, 0, 0}, {0.15, -10, 0, 0}, {0.3, 25, 0, 0}, {0.6, 18, 0, 0}}),
                rot("right_arm", new double[][]{{0, 0, 0, 8}, {0.15, -95, 0, 20}, {0.3, -60, 0, 10}, {0.6, 0, 0, 8}}),
                rot("left_arm", new double[][]{{0, 0, 0, -8}, {0.15, -95, 0, -20}, {0.3, -60, 0, -10}, {0.6, 0, 0, -8}}),
                rot("right_forearm", new double[][]{{0, -25, 0, 0}, {0.15, -5, 0, 0}, {0.3, -45, 0, 0}, {0.6, -25, 0, 0}}),
                rot("left_forearm", new double[][]{{0, -25, 0, 0}, {0.15, -5, 0, 0}, {0.3, -45, 0, 0}, {0.6, -25, 0, 0}}));
        String sniff = animation("animation.restless.sniff", 1.2, true,
                rot("body", new double[][]{{0, -14, 0, 0}, {1.2, -14, 0, 0}}),
                rot("head", new double[][]{{0, -15, 0, 0}, {0.15, -20, 0, 0}, {0.3, -14, 0, 0}, {0.45, -20, 0, 0},
                        {0.6, -12, 8, 0}, {0.9, -18, -8, 0}, {1.2, -15, 0, 0}}),
                pos("head", new double[][]{{0, 0, 0, 0}, {0.15, 0, 0.4, -0.3}, {0.3, 0, 0, 0}, {0.45, 0, 0.4, -0.3}, {1.2, 0, 0, 0}}));
        double c = 0.8;
        String climb = animation("animation.restless.climb", c, true,
                rot("body", new double[][]{{0, -75, 0, 0}, {c, -75, 0, 0}}),
                pos("body", new double[][]{{0, 0, 2, -3}, {c, 0, 2, -3}}),
                rot("head", new double[][]{{0, 60, 0, 0}, {c, 60, 0, 0}}),
                rot("right_arm", swing(c, -20, 0, 15, 20, 0, 15)),
                rot("left_arm", swing(c, 20, 0, -15, -20, 0, -15)),
                rot("right_leg", swing(c, -80, 0, 0, -40, 0, 0)),
                rot("left_leg", swing(c, -40, 0, 0, -80, 0, 0)));
        text(ASSETS + "animations/entity/restless.animation.json", animations(idle, crawl, lunge, sniff, climb));
    }
}

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;

/**
 * Builds the crew's 3D models from their skins: one geo per face (crew_1..crew_5, noor), all on the
 * player-skin layout.
 *
 * <ul>
 *   <li><b>A face that moves.</b> Eye whites with pupils that slide, brows that lift and tilt, a small
 *       nose, eyelids that close from the top, and a mouth that can drop open. The parts read their colours
 *       from a spare 8x2 patch at (24,0) of each skin, which this tool fills from the painted face the first
 *       time it runs (eyes, iris colours, brows, a mouth-dark), and paints skin where the brows were so a
 *       raised brow doesn't uncover the painted one. Run it again and the skins are left alone.</li>
 *   <li><b>An outer layer with depth.</b> The second skin layer (hair, jacket, sleeves, trousers) becomes
 *       real blocks standing off the body instead of a flat shell: every face of each outer box turns into
 *       one slab where it's fully painted, or a run of little blocks along each row where it isn't (hair
 *       fringes, collars, cuffs). Edge blocks on the front and back reach round the corners so the shell
 *       closes up. Faces that can never be seen (under the head, the tops of the legs) are left out.</li>
 * </ul>
 *
 * Model x follows the skin: the front face's left column is model x = -4 (the entity's right), as in
 * facsimile.geo.json's face panels.
 *
 *   java tools/textures/BuildCrew.java mod/src/main/resources/assets/allclear
 */
public class BuildCrew {
    /** How far the outer layer stands off the body: hair, and everything else. */
    static final double HAT_T = 0.6, BODY_T = 0.4;

    /** One skin: its file, its geo, and the top row of its mouth (row 7 for the small low mouths). */
    record Skin(String texture, String geo, int mouthRow, int mouthRows) {}

    static final Skin[] SKINS = {
            new Skin("crew_1", "crew_1", 6, 2),
            new Skin("crew_2", "crew_2", 7, 1),
            new Skin("crew_3", "crew_3", 6, 2),
            new Skin("crew_4", "crew_4", 6, 2),
            new Skin("crew_5", "crew_5", 6, 2),
            new Skin("noor", "noor", 7, 1),
    };

    public static void main(String[] args) throws IOException {
        File assets = new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear");
        for (Skin s : SKINS) {
            File png = new File(assets, "textures/entity/" + s.texture + ".png");
            BufferedImage img = ImageIO.read(png);
            if (paintFace(img)) {
                ImageIO.write(img, "png", png);
                System.out.println("painted face parts into " + png);
            }
            String json = geo(s, img);
            File out = new File(assets, "geo/entity/" + s.geo + ".geo.json");
            Files.writeString(out.toPath(), json);
            System.out.println("wrote " + out + " (" + cubes + " cubes)");
        }
    }

    // ------------------------------------------------------------------ the face patch

    /** Face pixel (px, row) of the head's front, 0..7 from the top left. */
    static int face(BufferedImage img, int px, int row) {
        return img.getRGB(8 + px, 8 + row);
    }

    /** Fills the spare patch at (24,0) once. Returns false if it was already there. */
    static boolean paintFace(BufferedImage img) {
        if ((img.getRGB(24, 0) >>> 24) != 0) return false;
        // Row 0: eye white x2, the two iris colours, the mouth-dark x2.
        int white = face(img, 1, 4);
        img.setRGB(24, 0, white);
        img.setRGB(25, 0, white);
        img.setRGB(26, 0, face(img, 2, 4));
        img.setRGB(27, 0, face(img, 5, 4));
        int dark = 0xFF3A1C17;
        img.setRGB(28, 0, dark);
        img.setRGB(29, 0, dark);
        // Row 1: the two brows as painted.
        img.setRGB(24, 1, face(img, 1, 3));
        img.setRGB(25, 1, face(img, 2, 3));
        img.setRGB(26, 1, face(img, 5, 3));
        img.setRGB(27, 1, face(img, 6, 3));
        // Skin under the brows: the forehead just above, a shade darker.
        for (int px : new int[] {1, 2, 5, 6}) img.setRGB(8 + px, 8 + 3, shade(face(img, px, 2), 0.96));
        return true;
    }

    static int shade(int argb, double k) {
        int r = (int) Math.round(((argb >> 16) & 0xFF) * k), g = (int) Math.round(((argb >> 8) & 0xFF) * k),
                b = (int) Math.round((argb & 0xFF) * k);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    // ------------------------------------------------------------------ geo

    static int cubes;

    static String geo(Skin s, BufferedImage img) {
        cubes = 0;
        StringBuilder b = new StringBuilder();
        b.append("{\n  \"format_version\": \"1.12.0\",\n  \"minecraft:geometry\": [\n    {\n");
        b.append("      \"description\": {\n        \"identifier\": \"geometry.").append(s.geo).append("\",\n");
        b.append("        \"texture_width\": 64,\n        \"texture_height\": 64,\n");
        b.append("        \"visible_bounds_width\": 2,\n        \"visible_bounds_height\": 3,\n");
        b.append("        \"visible_bounds_offset\": [0, 1.5, 0]\n      },\n");
        b.append("      \"_comment\": \"Generated by tools/textures/BuildCrew.java from textures/entity/").append(s.texture)
                .append(".png. Do not edit by hand.\",\n");
        b.append("      \"bones\": [\n");

        List<String> bones = new ArrayList<>();
        bones.add(bone("root", null, 0, 0, 0, List.of()));

        // Base boxes, then the outer layer as blocks.
        List<String> body = new ArrayList<>(List.of(boxUv(-4, 12, -2, 8, 12, 4, 16, 16)));
        outer(body, img, -4, 12, -2, 8, 12, 4, 16, 32, BODY_T, Skip.TOP_BOTTOM);
        bones.add(bone("body", "root", 0, 24, 0, body));

        List<String> head = new ArrayList<>(List.of(boxUv(-4, 24, -4, 8, 8, 8, 0, 0)));
        outer(head, img, -4, 24, -4, 8, 8, 8, 32, 0, HAT_T, Skip.BOTTOM);
        bones.add(bone("head", "body", 0, 24, 0, head));

        // The face. Eyes on row 4, brows on row 3, nose on row 5 (model y = 31 - row for the row's bottom).
        bones.add(bone("right_eye", "head", -2, 27.5, -4, List.of(plane(-3, 27, -4.05, 2, 1, 24, 0, 2, 1))));
        bones.add(bone("right_pupil", "right_eye", -1.5, 27.5, -4, List.of(plane(-2, 27, -4.1, 1, 1, 26, 0, 1, 1))));
        bones.add(bone("left_eye", "head", 2, 27.5, -4, List.of(plane(1, 27, -4.05, 2, 1, 24, 0, 2, 1))));
        bones.add(bone("left_pupil", "left_eye", 1.5, 27.5, -4, List.of(plane(1, 27, -4.1, 1, 1, 27, 0, 1, 1))));
        bones.add(bone("right_brow", "head", -2, 28.5, -4, List.of(brow(-3, 24))));
        bones.add(bone("left_brow", "head", 2, 28.5, -4, List.of(brow(1, 26))));
        bones.add(bone("nose", "head", 0, 26.5, -4, List.of(nose())));
        double mouthTop = 32 - s.mouthRow;
        bones.add(bone("mouth_open", "head", 0, mouthTop, -4,
                List.of(plane(-1, mouthTop - s.mouthRows, -4.05, 2, s.mouthRows, 28, 0, 2, 1))));
        bones.add(bone("eyelids", "head", 0, 28, -4, List.of()));
        bones.add(bone("right_lid", "eyelids", -2, 28, -4, List.of(plane(-3, 27, -4.15, 2, 1, 0, 0, 2, 1))));
        bones.add(bone("left_lid", "eyelids", 2, 28, -4, List.of(plane(1, 27, -4.15, 2, 1, 4, 0, 2, 1))));

        List<String> rArm = new ArrayList<>(List.of(boxUv(-8, 12, -2, 4, 12, 4, 40, 16)));
        outer(rArm, img, -8, 12, -2, 4, 12, 4, 40, 32, BODY_T, Skip.NONE);
        bones.add(bone("right_arm", "body", -5, 22, 0, rArm));
        List<String> lArm = new ArrayList<>(List.of(boxUv(4, 12, -2, 4, 12, 4, 32, 48)));
        outer(lArm, img, 4, 12, -2, 4, 12, 4, 48, 48, BODY_T, Skip.NONE);
        bones.add(bone("left_arm", "body", 5, 22, 0, lArm));
        List<String> rLeg = new ArrayList<>(List.of(boxUv(-3.9, 0, -2, 4, 12, 4, 0, 16)));
        outer(rLeg, img, -3.9, 0, -2, 4, 12, 4, 0, 32, BODY_T, Skip.TOP_AND_EAST);
        bones.add(bone("right_leg", "root", -1.9, 12, 0, rLeg));
        List<String> lLeg = new ArrayList<>(List.of(boxUv(-0.1, 0, -2, 4, 12, 4, 16, 48)));
        outer(lLeg, img, -0.1, 0, -2, 4, 12, 4, 0, 48, BODY_T, Skip.TOP_AND_WEST);
        bones.add(bone("left_leg", "root", 1.9, 12, 0, lLeg));

        b.append(String.join(",\n", bones));
        b.append("\n      ]\n    }\n  ]\n}\n");
        return b.toString();
    }

    static String bone(String name, String parent, double px, double py, double pz, List<String> cubeList) {
        StringBuilder b = new StringBuilder("        {\"name\": \"").append(name).append('"');
        if (parent != null) b.append(", \"parent\": \"").append(parent).append('"');
        b.append(", \"pivot\": [").append(n(px)).append(", ").append(n(py)).append(", ").append(n(pz)).append(']');
        if (!cubeList.isEmpty()) {
            b.append(", \"cubes\": [\n            ").append(String.join(",\n            ", cubeList)).append("\n          ]");
            cubes += cubeList.size();
        }
        return b.append('}').toString();
    }

    static String boxUv(double x, double y, double z, double w, double h, double d, int u, int v) {
        return "{\"origin\": [" + n(x) + ", " + n(y) + ", " + n(z) + "], \"size\": [" + n(w) + ", " + n(h) + ", " + n(d)
                + "], \"uv\": [" + u + ", " + v + "]}";
    }

    /** A flat panel facing forward (north), its colours from one texture rectangle. */
    static String plane(double x, double y, double z, double w, double h, int u, int v, int uw, int uh) {
        return cube(x, y, z, x + w, y + h, z, new String[] {face("north", u, v, uw, uh)});
    }

    static String brow(double x, int u) {
        return cube(x, 28, -4.4, x + 2, 29, -4.0, new String[] {
                face("north", u, 1, 2, 1), face("up", u, 1, 2, 1), face("down", u, 1, 2, 1),
                face("west", u, 1, 1, 1), face("east", u + 1, 1, 1, 1)});
    }

    /** The nose: a small block on row 5, coloured from the painted nose (face pixels 3-4 of rows 4-5). */
    static String nose() {
        return cube(-1, 26, -4.6, 1, 27, -4.0, new String[] {
                face("north", 11, 13, 2, 1), face("up", 11, 12, 2, 1), face("down", 11, 13, 2, 1),
                face("west", 11, 13, 1, 1), face("east", 12, 13, 1, 1)});
    }

    static String face(String dir, double u, double v, double w, double h) {
        return "\"" + dir + "\": {\"uv\": [" + n(u) + ", " + n(v) + "], \"uv_size\": [" + n(w) + ", " + n(h) + "]}";
    }

    static String cube(double x0, double y0, double z0, double x1, double y1, double z1, String[] faces) {
        return "{\"origin\": [" + n(x0) + ", " + n(y0) + ", " + n(z0) + "], \"size\": [" + n(x1 - x0) + ", " + n(y1 - y0)
                + ", " + n(z1 - z0) + "], \"uv\": {" + String.join(", ", faces) + "}}";
    }

    static String n(double d) {
        if (Math.abs(d - Math.rint(d)) < 1e-9) return Long.toString(Math.round(d));
        String s = String.format(Locale.ROOT, "%.4f", d);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    // ------------------------------------------------------------------ the outer layer as blocks

    enum Skip { NONE, BOTTOM, TOP_BOTTOM, TOP_AND_EAST, TOP_AND_WEST }

    enum Dir { NORTH, SOUTH, WEST, EAST, UP, DOWN }

    /**
     * One outer box (box UV at u,v over a base box at x,y,z of w,h,d) as blocks standing t off the base.
     * Per face: one slab if every pixel is painted, else a block per run of painted pixels along each row.
     */
    static void outer(List<String> out, BufferedImage img, double x, double y, double z, int w, int h, int d,
                      int u, int v, double t, Skip skip) {
        for (Dir dir : Dir.values()) {
            if (skip == Skip.BOTTOM && dir == Dir.DOWN) continue;
            if (skip == Skip.TOP_BOTTOM && (dir == Dir.UP || dir == Dir.DOWN)) continue;
            if (skip == Skip.TOP_AND_EAST && (dir == Dir.UP || dir == Dir.EAST)) continue;
            if (skip == Skip.TOP_AND_WEST && (dir == Dir.UP || dir == Dir.WEST)) continue;
            Face f = new Face(dir, x, y, z, w, h, d, u, v, t);
            boolean full = true;
            for (int j = 0; j < f.rows && full; j++)
                for (int i = 0; i < f.cols; i++)
                    if (!painted(img, f.u0 + i, f.v0 + j)) { full = false; break; }
            if (full) {
                out.add(f.block(0, f.cols - 1, 0, f.rows - 1));
                continue;
            }
            for (int j = 0; j < f.rows; j++) {
                int i = 0;
                while (i < f.cols) {
                    if (!painted(img, f.u0 + i, f.v0 + j)) { i++; continue; }
                    int start = i;
                    while (i < f.cols && painted(img, f.u0 + i, f.v0 + j)) i++;
                    out.add(f.block(start, i - 1, j, j));
                }
            }
        }
    }

    static boolean painted(BufferedImage img, int px, int py) {
        return (img.getRGB(px, py) >>> 24) != 0;
    }

    /** One face of an outer box: where its pixels sit on the texture, and where each lands in the model. */
    static final class Face {
        final Dir dir;
        final double x, y, z, t;
        final int w, h, d, u0, v0, cols, rows;

        Face(Dir dir, double x, double y, double z, int w, int h, int d, int u, int v, double t) {
            this.dir = dir; this.x = x; this.y = y; this.z = z; this.w = w; this.h = h; this.d = d; this.t = t;
            switch (dir) {
                case WEST -> { u0 = u; v0 = v + d; cols = d; rows = h; }
                case NORTH -> { u0 = u + d; v0 = v + d; cols = w; rows = h; }
                case EAST -> { u0 = u + d + w; v0 = v + d; cols = d; rows = h; }
                case SOUTH -> { u0 = u + 2 * d + w; v0 = v + d; cols = w; rows = h; }
                case UP -> { u0 = u + d; v0 = v; cols = w; rows = d; }
                default -> { u0 = u + d + w; v0 = v; cols = w; rows = d; }   // DOWN
            }
        }

        /** The model box of pixel (i, j), before any reach round the corners: {x0,y0,z0,x1,y1,z1}. */
        double[] cell(int i, int j) {
            return switch (dir) {
                case NORTH -> new double[] {x + i, y + h - 1 - j, z - t, x + i + 1, y + h - j, z};
                case SOUTH -> new double[] {x + w - 1 - i, y + h - 1 - j, z + d, x + w - i, y + h - j, z + d + t};
                case WEST -> new double[] {x - t, y + h - 1 - j, z + d - 1 - i, x, y + h - j, z + d - i};
                case EAST -> new double[] {x + w, y + h - 1 - j, z + i, x + w + t, y + h - j, z + i + 1};
                case UP -> new double[] {x + i, y + h, z + d - 1 - j, x + i + 1, y + h + t, z + d - j};
                case DOWN -> new double[] {x + i, y - t, z + d - 1 - j, x + i + 1, y, z + d - j};
            };
        }

        /** Model axis the columns run along (0 x, 2 z) and the rows (1 y, 2 z). */
        int colAxis() { return dir == Dir.WEST || dir == Dir.EAST ? 2 : 0; }
        int rowAxis() { return dir == Dir.UP || dir == Dir.DOWN ? 2 : 1; }

        /** One block covering columns i0..i1 of rows j0..j1, with its faces' colours. */
        String block(int i0, int i1, int j0, int j1) {
            double[] a = cell(i0, j0), c = cell(i1, j1);
            double[] box = new double[6];
            for (int k = 0; k < 3; k++) { box[k] = Math.min(a[k], c[k]); box[k + 3] = Math.max(a[k + 3], c[k + 3]); }
            // Front and back reach round the side and top corners; the sides reach over the top and bottom.
            boolean frontBack = dir == Dir.NORTH || dir == Dir.SOUTH, side = dir == Dir.WEST || dir == Dir.EAST;
            if (frontBack) {
                if (i0 == 0 || i1 == cols - 1) {
                    // Which end of the x range is column 0 depends on the face.
                    boolean startAtMin = dir == Dir.NORTH;
                    if (i0 == 0) { if (startAtMin) box[0] -= t; else box[3] += t; }
                    if (i1 == cols - 1) { if (startAtMin) box[3] += t; else box[0] -= t; }
                }
            }
            if (frontBack || side) {
                if (j0 == 0) box[4] += t;
                if (j1 == rows - 1) box[1] -= t;
            }

            int cw = i1 - i0 + 1, rh = j1 - j0 + 1;
            List<String> faces = new ArrayList<>();
            String outward = name(dir);
            faces.add(BuildCrew.face(outward, u0 + i0, v0 + j0, cw, rh));
            // The block's ends across the columns: each end shows its own edge column.
            int ca = colAxis();
            boolean firstAtMin = cell(0, j0)[ca] < cell(cols - 1, j0)[ca];
            String minName = ca == 0 ? "west" : "north", maxName = ca == 0 ? "east" : "south";
            faces.add(BuildCrew.face(firstAtMin ? minName : maxName, u0 + i0, v0 + j0, 1, rh));
            faces.add(BuildCrew.face(firstAtMin ? maxName : minName, u0 + i1, v0 + j0, 1, rh));
            // The block's ends across the rows: each shows its own edge row.
            int ra = rowAxis();
            boolean topRowAtMin = cell(i0, 0)[ra] < cell(i0, rows - 1)[ra];
            String rMin = ra == 1 ? "down" : "north", rMax = ra == 1 ? "up" : "south";
            faces.add(BuildCrew.face(topRowAtMin ? rMin : rMax, u0 + i0, v0 + j0, cw, 1));
            faces.add(BuildCrew.face(topRowAtMin ? rMax : rMin, u0 + i0, v0 + j1, cw, 1));
            return cube(box[0], box[1], box[2], box[3], box[4], box[5], faces.toArray(new String[0]));
        }

        static String name(Dir d) {
            return d.name().toLowerCase(Locale.ROOT);
        }
    }
}

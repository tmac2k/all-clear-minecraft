// Builds the textures and JSON (blockstates, block and item models, loot tables, mineable tags) for
// All Clear's building blocks: the world plan's custom blocks (K1-K8).
//
// Run from the repo root:   java mod/tools/BuildBlocks.java [preview-folder]
//
// Everything here is generated, so change this file and re-run it rather than editing the output.
// Block classes and registration live in the mod (registry/ModBlocks.java); names must match.

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

public class BuildBlocks {
    static final String RES = "mod/src/main/resources/";
    static final String ASSETS = RES + "assets/allclear/";
    static final String DATA = RES + "data/allclear/";
    static File previews;

    /** Blocks mined with a pickaxe / needing an iron tool (written to the minecraft tags at the end). */
    static final TreeSet<String> PICKAXE = new TreeSet<>(), NEEDS_IRON = new TreeSet<>();

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            previews = new File(args[0]);
            previews.mkdirs();
        }
        lightStrips();
        flickeringStrip();
        stewardPanels();
        hullPlates();
        monitor();
        stillBanner();
        posters();
        plaster();
        radio();
        hexNodeAndHologram();
        speculars();
        tags();
        System.out.println("Done.");
    }

    // ================================================================ K1 light strips

    static final String[][] STRIPS = {
            // name, core color, edge color
            {"orange", "FFD2A0", "FF7A1A"},
            {"warm_white", "FFFBF0", "FFDDA8"},
            {"white", "D6EFFF", "B9DDFF"},   // cooled (tools/RetuneSteward.java)
            {"cyan", "D8FFFF", "2EE6F2"},
    };

    static void lightStrips() throws Exception {
        for (String[] s : STRIPS) {
            String name = "light_strip_" + s[0];
            stripTexture("block/" + name, rgb(s[1]), rgb(s[2]));
            stripItemTexture("item/" + name, rgb(s[1]), rgb(s[2]));
            stripModels(name, "allclear:block/" + name);
            stripBlockstate(name, name, null);
            itemGenerated(name, "allclear:item/" + name);
            dropSelf(name);
        }
    }

    // ================================================================ K2 flickering teal strip

    static void flickeringStrip() throws Exception {
        String name = "flickering_light_strip_teal";
        stripTexture("block/" + name, rgb("D0FFF6"), rgb("2FC9B4"));
        stripTexture("block/" + name + "_off", rgb("1E4A46"), rgb("123230"));
        stripItemTexture("item/" + name, rgb("D0FFF6"), rgb("2FC9B4"));
        stripModels(name, "allclear:block/" + name, true);
        stripModels(name + "_off", "allclear:block/" + name + "_off", false);
        stripBlockstate(name, name, "lit");
        itemGenerated(name, "allclear:item/" + name);
        dropSelf(name);
    }

    /** 16x16: a bright core down the middle two columns, the color either side. */
    static void stripTexture(String rel, int core, int edge) throws Exception {
        BufferedImage img = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double d = Math.abs(x - 7.5) / 7.5;          // 0 at the center line, 1 at the edge
                int c = mix(core, edge, Math.min(1, d * 4));
                img.setRGB(x, y, 0xFF000000 | c);
            }
        write(img, "textures/" + rel);
    }

    /** Inventory icon: a diagonal glowing bar with a soft halo. */
    static void stripItemTexture(String rel, int core, int edge) throws Exception {
        BufferedImage img = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double d = Math.abs((x - (15 - y))) / Math.sqrt(2);
                if (x < 2 || x > 13 || y < 2 || y > 13) continue;
                if (d < 0.8) img.setRGB(x, y, 0xFF000000 | core);
                else if (d < 1.6) img.setRGB(x, y, 0xFF000000 | edge);
                else if (d < 2.4) img.setRGB(x, y, 0x70000000 | edge);
            }
        write(img, "textures/" + rel);
    }

    /** Two models per strip: running north-south on the floor ("along") and east-west ("across"). */
    static void stripModels(String name, String texture) throws Exception {
        stripModels(name, texture, true);
    }

    static void stripModels(String name, String texture, boolean glow) throws Exception {
        String light = glow
                ? "\"neoforge_data\": {\"block_light\": 15, \"sky_light\": 15, \"ambient_occlusion\": false}"
                : "\"neoforge_data\": {\"ambient_occlusion\": false}";
        String along = """
                {
                  "parent": "minecraft:block/block",
                  "ambientocclusion": false,
                  "textures": {"particle": "%1$s", "strip": "%1$s"},
                  "elements": [
                    {"from": [7, 0, 0], "to": [9, 1, 16], %2$s,
                     "faces": {
                       "up": {"uv": [7, 0, 9, 16], "texture": "#strip"},
                       "down": {"uv": [7, 0, 9, 16], "texture": "#strip", "cullface": "down"},
                       "north": {"uv": [7, 0, 9, 1], "texture": "#strip"},
                       "south": {"uv": [7, 0, 9, 1], "texture": "#strip"},
                       "east": {"uv": [0, 7, 16, 8], "texture": "#strip"},
                       "west": {"uv": [0, 7, 16, 8], "texture": "#strip"}}}
                  ]
                }
                """.formatted(texture, light);
        String across = """
                {
                  "parent": "minecraft:block/block",
                  "ambientocclusion": false,
                  "textures": {"particle": "%1$s", "strip": "%1$s"},
                  "elements": [
                    {"from": [0, 0, 7], "to": [16, 1, 9], %2$s,
                     "faces": {
                       "up": {"uv": [7, 0, 9, 16], "rotation": 90, "texture": "#strip"},
                       "down": {"uv": [7, 0, 9, 16], "rotation": 90, "texture": "#strip", "cullface": "down"},
                       "north": {"uv": [0, 7, 16, 8], "texture": "#strip"},
                       "south": {"uv": [0, 7, 16, 8], "texture": "#strip"},
                       "east": {"uv": [7, 0, 9, 1], "texture": "#strip"},
                       "west": {"uv": [7, 0, 9, 1], "texture": "#strip"}}}
                  ]
                }
                """.formatted(texture, light);
        text(ASSETS + "models/block/" + name + ".json", along);
        text(ASSETS + "models/block/" + name + "_across.json", across);
    }

    /**
     * FACING x ACROSS (x WATERLOGGED, ignored) variants, rotating the floor models like vanilla
     * buttons. {@code extraProp} (e.g. "lit") adds a property whose "false" value uses the
     * {@code <model>_off} models.
     */
    static void stripBlockstate(String block, String model, String extraProp) throws Exception {
        String[][] faces = {
                {"up", "0", "0"}, {"down", "180", "0"},
                {"north", "90", "0"}, {"east", "90", "90"}, {"south", "90", "180"}, {"west", "90", "270"}};
        StringBuilder sb = new StringBuilder("{\n  \"variants\": {\n");
        List<String> lines = new ArrayList<>();
        String[] extraValues = extraProp == null ? new String[]{null} : new String[]{"true", "false"};
        for (String[] f : faces)
            for (boolean across : new boolean[]{false, true})
                for (String ev : extraValues) {
                    String key = "across=" + across + ",facing=" + f[0] + (ev == null ? "" : "," + extraProp + "=" + ev);
                    String m = "allclear:block/" + model + ("false".equals(ev) ? "_off" : "") + (across ? "_across" : "");
                    StringBuilder v = new StringBuilder("    \"" + key + "\": {\"model\": \"" + m + "\"");
                    if (!f[1].equals("0")) v.append(", \"x\": ").append(f[1]);
                    if (!f[2].equals("0")) v.append(", \"y\": ").append(f[2]);
                    lines.add(v.append("}").toString());
                }
        sb.append(String.join(",\n", lines)).append("\n  }\n}\n");
        text(ASSETS + "blockstates/" + block + ".json", sb.toString());
    }

    // ================================================================ K3 STEWARD panels

    static final int HEX_TILES = 12, HEX_PX = HEX_TILES * 16;   // 8x7 hexes, see tools/RetuneSteward.java

    static void stewardPanels() throws Exception {
        // The hex wall: one 6x6-block pattern (CTM "pattern" type), so the hexes run on across blocks
        // with no seams. Without CTM the base texture (the pattern's top-left block) is used.
        BufferedImage pattern = hexPattern(HEX_PX, 8, 7);
        write(pattern, "textures/block/steward_hex_panel_pattern");
        write(hexPattern(16, 2, 1), "textures/block/steward_hex_panel");   // tiles on its own when CTM is missing
        text(ASSETS + "textures/block/steward_hex_panel.png.mcmeta", """
                {
                  "ctm": {
                    "ctm_version": 1,
                    "type": "pattern",
                    "textures": ["allclear:block/steward_hex_panel_pattern"],
                    "extra": {"size": %d}
                  }
                }
                """.formatted(HEX_TILES));
        cubeAll("steward_hex_panel");
        write(glossyBlack(), "textures/block/black_glossy_panel");
        cubeAll("black_glossy_panel");
        for (String b : new String[]{"steward_hex_panel", "black_glossy_panel"}) {
            dropSelf(b);
            PICKAXE.add(b);
            NEEDS_IRON.add(b);
        }
    }

    /** Flat-topped hexes on a lattice that repeats exactly every 96 px: white lines, cyan glow, dark cells. */
    static BufferedImage hexPattern(int size, int cols, int rows) {
        double colStep = size / (double) cols, rowStep = size / (double) rows;
        List<double[]> centers = new ArrayList<>();
        for (int i = -1; i <= cols; i++)
            for (int j = -1; j <= rows; j++)
                centers.add(new double[]{i * colStep, j * rowStep + ((i & 1) == 1 ? rowStep / 2 : 0)});
        int core = rgb("F4FDFF"), glow = rgb("3BE6F0"), cell = rgb("071116"), cellMid = rgb("0D2129");
        BufferedImage img = image(size, size);
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                double px = x + 0.5, py = y + 0.5;
                double[] near = null;
                double best = Double.MAX_VALUE;
                for (double[] c : centers) {
                    double d = sq(px - c[0]) + sq(py - c[1]);
                    if (d < best) { best = d; near = c; }
                }
                double edge = Double.MAX_VALUE;   // distance to the nearest Voronoi edge
                for (double[] c : centers) {
                    if (c == near) continue;
                    double len = Math.sqrt(sq(c[0] - near[0]) + sq(c[1] - near[1]));
                    double e = (sq(px - c[0]) + sq(py - c[1]) - best) / (2 * len);
                    edge = Math.min(edge, e);
                }
                double radial = Math.sqrt(best) / rowStep;   // 0 at the cell's center
                int c;
                double k = size < 32 ? 0.5 : 1.0;                  // thinner lines on the small fallback
                if (edge < 0.75 * k) c = core;
                else if (edge < 1.75 * k) c = mix(core, glow, 0.85);
                else if (edge < 3.5 * k) c = mix(glow, cell, (edge - 1.75 * k) / (1.75 * k) * 0.6 + 0.4);
                else c = mix(cellMid, cell, Math.min(1, radial * 1.6));
                img.setRGB(x, y, 0xFF000000 | c);
            }
        return img;
    }

    /** Near-black, faintly blue polished panel with a soft diagonal sheen and very fine grain. */
    static BufferedImage glossyBlack() {
        BufferedImage img = image(16, 16);
        Random r = new Random(7);
        int base = rgb("0A0C10"), sheen = rgb("1B2028");
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double t = 1 - Math.min(1, Math.abs((x + y) - 9) / 6.0);
                int c = mix(base, sheen, t * 0.55);
                c = shade(c, 0.94 + r.nextDouble() * 0.12);
                img.setRGB(x, y, 0xFF000000 | c);
            }
        return img;
    }

    // ================================================================ K4 Pilgrim hull plates

    static void hullPlates() throws Exception {
        String[][] kinds = {{"hull_plate", "E9E5DC"}, {"hull_plate_orange", "E8742A"}};
        for (String[] k : kinds) {
            BufferedImage plain = hullTexture(rgb(k[1]), k[0].hashCode());
            write(plain, "textures/block/" + k[0]);
            cubeAll(k[0]);
            String torn = "torn_" + k[0];
            write(tear(plain, torn.hashCode()), "textures/block/" + torn);
            text(ASSETS + "models/block/" + torn + ".json", """
                    {
                      "parent": "minecraft:block/cube_all",
                      "render_type": "minecraft:cutout",
                      "textures": {"all": "allclear:block/%s"}
                    }
                    """.formatted(torn));
            simpleBlockstate(torn, "allclear:block/" + torn);
            itemFromBlock(torn, "allclear:block/" + torn);
            for (String b : new String[]{k[0], torn}) {
                dropSelf(b);
                PICKAXE.add(b);
            }
        }
    }

    /**
     * A scuffed hull panel like the lander in A1.5: flat paint, a darker seam round the edge, a
     * horizontal seam across the middle, four rivets and rust specks.
     */
    static BufferedImage hullTexture(int paint, long seed) {
        Random r = new Random(seed);
        BufferedImage img = image(16, 16);
        int rust = rgb("9C5A30"), rustDark = rgb("6E3A1E");
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int c = shade(paint, 0.95 + r.nextDouble() * 0.08);
                if (x == 0 || y == 0) c = shade(paint, 1.06);              // lit bevel
                if (x == 15 || y == 15) c = shade(paint, 0.72);            // shadowed seam
                if (y == 8) c = shade(paint, 0.82);                        // middle seam
                if (y == 9) c = shade(paint, 1.04);
                img.setRGB(x, y, 0xFF000000 | c);
            }
        for (int[] p : new int[][]{{2, 2}, {13, 2}, {2, 12}, {13, 12}})
            img.setRGB(p[0], p[1], 0xFF000000 | shade(paint, 0.6));
        for (int i = 0; i < 9; i++) {                                         // rust specks
            int x = 1 + r.nextInt(14), y = 1 + r.nextInt(14);
            img.setRGB(x, y, 0xFF000000 | (r.nextBoolean() ? rust : rustDark));
            if (r.nextInt(3) == 0 && x < 14) img.setRGB(x + 1, y, 0xFF000000 | rust);
        }
        for (int y = 9; y < 15; y++)                                          // a rust streak running down
            if (r.nextInt(3) > 0) img.setRGB(10, y, 0xFF000000 | mix(rust, paint, 0.4));
        return img;
    }

    /** Punches a jagged hole through a plate, with a dark bent rim round it. */
    static BufferedImage tear(BufferedImage plate, long seed) {
        Random r = new Random(seed);
        BufferedImage img = image(16, 16);
        double cx = 7 + r.nextDouble() * 3, cy = 6 + r.nextDouble() * 4;
        double[] radius = new double[16];
        for (int i = 0; i < 16; i++) radius[i] = 3.5 + r.nextDouble() * 4.5;
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double a = Math.atan2(y + 0.5 - cy, x + 0.5 - cx);
                int seg = (int) Math.floor((a + Math.PI) / (2 * Math.PI) * 16) % 16;
                double d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
                int c = plate.getRGB(x, y);
                if (d < radius[seg]) img.setRGB(x, y, 0);                        // hole
                else if (d < radius[seg] + 1.2) img.setRGB(x, y, 0xFF000000 | shade(c & 0xFFFFFF, 0.45));
                else img.setRGB(x, y, c);
            }
        return img;
    }

    // ================================================================ K5 monitor wall

    static void monitor() throws Exception {
        int metal = rgb("1F2E30"), metalDark = rgb("142022"), rust = rgb("6B4A2E");
        Random r = new Random(5);
        // Sides and back: dark teal-gray metal, scuffed, with a little rust (A3.4).
        BufferedImage side = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int c = shade(metal, 0.9 + r.nextDouble() * 0.2);
                if (x == 0 || y == 0 || x == 15 || y == 15) c = metalDark;
                if (r.nextInt(30) == 0) c = rust;
                side.setRGB(x, y, 0xFF000000 | c);
            }
        write(side, "textures/block/monitor_side");
        // Front: the bezel round a black screen, with two small indicator lights under it.
        BufferedImage front = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int c = side.getRGB(x, y) & 0xFFFFFF;
                if (x >= 2 && x <= 13 && y >= 3 && y <= 12) c = rgb("050808");          // dead screen
                if ((x == 1 || x == 14) && y >= 2 && y <= 13) c = metalDark;
                if ((y == 2 || y == 13) && x >= 1 && x <= 14) c = metalDark;
                front.setRGB(x, y, 0xFF000000 | c);
            }
        front.setRGB(3, 14, 0xFF000000 | rgb("7FE8DA"));
        front.setRGB(5, 14, 0xFF000000 | rgb("E8A54A"));
        write(front, "textures/block/monitor_front");
        // The lit screen: pale teal glow, brighter in the middle, with a fine grid.
        BufferedImage screen = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5) / 10.6;
                int c = mix(rgb("E6FFFB"), rgb("5FD8CC"), d);
                if (x % 3 == 0 || y % 3 == 0) c = shade(c, 0.9);
                screen.setRGB(x, y, 0xFF000000 | c);
            }
        write(screen, "textures/block/monitor_screen");

        String body = """
                    {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
                      "north": {"texture": "#front", "cullface": "north"},
                      "south": {"texture": "#side", "cullface": "south"},
                      "east": {"texture": "#side", "cullface": "east"},
                      "west": {"texture": "#side", "cullface": "west"},
                      "up": {"texture": "#side", "cullface": "up"},
                      "down": {"texture": "#side", "cullface": "down"}}}""";
        String screenEl = """
                    {"from": [2, 3, -0.05], "to": [14, 13, 0],
                     "neoforge_data": {"block_light": 15, "sky_light": 15, "ambient_occlusion": false},
                     "faces": {"north": {"uv": [2, 3, 14, 13], "texture": "#screen"}}}""";
        String head = """
                {
                  "parent": "minecraft:block/block",
                  "textures": {"particle": "allclear:block/monitor_side", "side": "allclear:block/monitor_side",
                               "front": "allclear:block/monitor_front", "screen": "allclear:block/monitor_screen"},
                  "elements": [
                """;
        text(ASSETS + "models/block/monitor.json", head + body + ",\n" + screenEl + "\n  ]\n}\n");
        text(ASSETS + "models/block/monitor_off.json", head + body + "\n  ]\n}\n");
        String[][] facings = {{"north", "0"}, {"east", "90"}, {"south", "180"}, {"west", "270"}};
        List<String> lines = new ArrayList<>();
        for (int day = 1; day <= 7; day++)
            for (String[] f : facings)
                lines.add("    \"day=" + day + ",facing=" + f[0] + "\": {\"model\": \"allclear:block/monitor"
                        + (day == 7 ? "_off" : "") + "\"" + (f[1].equals("0") ? "" : ", \"y\": " + f[1]) + "}");
        text(ASSETS + "blockstates/monitor.json", "{\n  \"variants\": {\n" + String.join(",\n", lines) + "\n  }\n}\n");
        itemFromBlock("monitor", "allclear:block/monitor");
        dropSelf("monitor");
        PICKAXE.add("monitor");
    }

    // ================================================================ K6 still banner

    static void stillBanner() throws Exception {
        int blue = rgb("A6C6E6"), blueDark = rgb("8DB0D4"), white = rgb("F4F1EA");
        Random r = new Random(6);
        // Two 16x16 halves of a 14-pixel-wide cloth (columns 1-14): the upper block and the one below.
        BufferedImage top = image(16, 16), bottom = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 1; x <= 14; x++) {
                int c = shade(blue, 0.97 + r.nextDouble() * 0.05);
                if (x == 1 || x == 14) c = blueDark;
                if (x == 3 || x == 12) c = white;                        // white edge bands
                if (y <= 1) c = white;                                    // top hem
                if (y == 2) c = blueDark;
                top.setRGB(x, y, 0xFF000000 | c);
            }
        for (int y = 0; y < 16; y++)
            for (int x = 1; x <= 14; x++) {
                double half = y < 8 ? 7 : 7 - (y - 7) * 0.85;             // tapers to a point (A2.2)
                if (Math.abs(x - 7.5) > half) continue;
                int c = shade(blue, 0.97 + r.nextDouble() * 0.05);
                if (x == 1 || x == 14) c = blueDark;
                if (x == 3 || x == 12) c = white;
                if (y >= 5 && Math.abs(x - 7.5) <= half && Math.abs(x - 7.5) > half - 2.2 && y >= 8) c = white;  // white pennant edge
                if (y == 5 || y == 6) c = white;                          // band above the point
                bottom.setRGB(x, y, 0xFF000000 | c);
            }
        write(top, "textures/block/still_banner_top");
        write(bottom, "textures/block/still_banner_bottom");
        BufferedImage icon = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 4; x < 12; x++) {
                int sy = y, sx = 1 + (x - 4) * 14 / 8;
                int c = sy < 8 ? top.getRGB(sx, sy * 2) : bottom.getRGB(sx, (sy - 8) * 2);
                icon.setRGB(x, y, c);
            }
        for (int x = 3; x < 13; x++) icon.setRGB(x, 0, 0xFF000000 | rgb("CFC8B8"));
        write(icon, "textures/item/still_banner");
        text(ASSETS + "models/block/still_banner.json", """
                {
                  "parent": "minecraft:block/block",
                  "render_type": "minecraft:cutout",
                  "textures": {"particle": "allclear:block/still_banner_top", "top": "allclear:block/still_banner_top",
                               "bottom": "allclear:block/still_banner_bottom", "rod": "minecraft:block/calcite"},
                  "elements": [
                    {"from": [0, 15, 13.5], "to": [16, 16, 15], "faces": {
                      "north": {"uv": [0, 0, 16, 1], "texture": "#rod"}, "up": {"uv": [0, 0, 16, 1.5], "texture": "#rod"},
                      "down": {"uv": [0, 0, 16, 1.5], "texture": "#rod"}, "east": {"uv": [0, 0, 1.5, 1], "texture": "#rod"},
                      "west": {"uv": [0, 0, 1.5, 1], "texture": "#rod"}}},
                    {"from": [1, 0, 15], "to": [15, 15, 15.5], "faces": {
                      "north": {"uv": [1, 1, 15, 16], "texture": "#top"}, "south": {"uv": [15, 1, 1, 16], "texture": "#top"},
                      "east": {"uv": [14, 1, 14.5, 16], "texture": "#top"}, "west": {"uv": [1, 1, 1.5, 16], "texture": "#top"}}},
                    {"from": [1, -16, 15], "to": [15, 0, 15.5], "faces": {
                      "north": {"uv": [1, 0, 15, 16], "texture": "#bottom"}, "south": {"uv": [15, 0, 1, 16], "texture": "#bottom"}}}
                  ]
                }
                """);
        String[][] facings = {{"north", "0"}, {"east", "90"}, {"south", "180"}, {"west", "270"}};
        List<String> lines = new ArrayList<>();
        for (String[] f : facings)
            lines.add("    \"facing=" + f[0] + "\": {\"model\": \"allclear:block/still_banner\"" + (f[1].equals("0") ? "" : ", \"y\": " + f[1]) + "}");
        text(ASSETS + "blockstates/still_banner.json", "{\n  \"variants\": {\n" + String.join(",\n", lines) + "\n  }\n}\n");
        itemGenerated("still_banner", "allclear:item/still_banner");
        dropSelf("still_banner");
    }

    // ================================================================ K7 Truce posters

    static final int PPB = 32;   // poster pixels per block
    static final int CREAM = rgb("F1E6CC"), PALE = rgb("BCD3E6"), SKY = rgb("9EC0DE"), INK = rgb("2C3A4A"),
            GRASS = rgb("9FBF6A"), SKIN = rgb("F0C9A0"), SKIN2 = rgb("E2B48A");

    /** name, width, height (blocks), title. */
    static final String[][] POSTERS = {
            {"truce_family", "4", "3", "A World That Works Together"},
            {"truce_family_faded", "4", "3", "A World That Works Together"},
            {"truce_together", "2", "3", "Together"},
            {"truce_seven_days", "3", "2", "In Seven Days"},
            {"truce_breathe", "2", "2", "Breathe Easy"},
    };

    static void posters() throws Exception {
        for (String[] p : POSTERS) {
            int w = Integer.parseInt(p[1]), h = Integer.parseInt(p[2]);
            BufferedImage img = switch (p[0]) {
                case "truce_family" -> familyPoster(false);
                case "truce_family_faded" -> familyPoster(true);
                case "truce_together" -> togetherPoster();
                case "truce_seven_days" -> sevenDaysPoster();
                default -> breathePoster();
            };
            write(img, "textures/painting/" + p[0]);
            text(DATA + "painting_variant/" + p[0] + ".json", """
                    {
                      "asset_id": "allclear:%s",
                      "width": %d,
                      "height": %d
                    }
                    """.formatted(p[0], w, h));
        }
    }

    /** A1.7 / A3.3: the smiling family in front of a sunburst and a clean city, a green field below. */
    static BufferedImage familyPoster(boolean faded) {
        int W = 4 * PPB, H = 3 * PPB;
        BufferedImage img = image(W, H);
        sunburst(img, W * 0.72, H * 0.42);
        skyline(img, (int) (W * 0.55), W - 6, (int) (H * 0.78), new Random(3));
        fill(img, 0, (int) (H * 0.78), W, H, GRASS);
        for (int x = 0; x < W; x += 6) fill(img, x, (int) (H * 0.78), x + 3, (int) (H * 0.78) + 1, shade(GRASS, 1.1));
        person(img, 10, 18, 22, rgb("6B4A30"), SKY, false);        // father
        person(img, 36, 24, 20, rgb("8A5A36"), PALE, true);        // mother
        person(img, 26, 48, 16, rgb("A07040"), CREAM, false);      // child, in front
        text3x5(img, "A WORLD THAT WORKS TOGETHER", W / 2, H - 9, INK, true);
        border(img, CREAM);
        if (faded) fade(img, new Random(9));
        return img;
    }

    static BufferedImage togetherPoster() {
        int W = 2 * PPB, H = 3 * PPB;
        BufferedImage img = image(W, H);
        sunburst(img, W / 2.0, H * 0.3);
        // Two hands clasped: two blocky forearms meeting in the middle.
        fill(img, 4, 34, 30, 44, SKIN);
        fill(img, 34, 34, 60, 44, SKIN2);
        fill(img, 26, 31, 38, 47, SKIN);
        fill(img, 30, 31, 34, 47, SKIN2);
        fill(img, 0, 34, 6, 44, SKY);                                // sleeves
        fill(img, 58, 34, 64, 44, PALE);
        person(img, 8, 52, 14, rgb("6B4A30"), SKY, false);
        person(img, 25, 54, 13, rgb("8A5A36"), PALE, true);
        person(img, 41, 56, 11, rgb("A07040"), CREAM, false);
        fill(img, 0, 78, W, H, GRASS);
        text3x5(img, "TOGETHER", W / 2, 84, INK, true);
        text3x5(img, "TRUCE", W / 2, 8, INK, true);
        border(img, CREAM);
        return img;
    }

    /** Seven suns in a row, all bright: propaganda for the seven days. A fair-play clue for Twist 2. */
    static BufferedImage sevenDaysPoster() {
        int W = 3 * PPB, H = 2 * PPB;
        BufferedImage img = image(W, H);
        fill(img, 0, 0, W, H, CREAM);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++)
            if (((x + y) / 4) % 2 == 0) img.setRGB(x, y, 0xFF000000 | mix(CREAM, PALE, 0.35));
        text3x5(img, "IN SEVEN DAYS", W / 2, 8, INK, true);
        for (int i = 0; i < 7; i++) {
            int cx = 9 + i * 13, cy = 30;
            disc(img, cx, cy, 5, rgb("F2C14E"));
            disc(img, cx, cy, 3, rgb("FFE08A"));
        }
        text3x5(img, "A WORLD THAT", W / 2, 43, INK, true);
        text3x5(img, "WORKS TOGETHER", W / 2, 51, INK, true);
        border(img, PALE);
        return img;
    }

    /** A3.6: an aircraft trailing fine mist over the water towers. "Breathe easy." */
    static BufferedImage breathePoster() {
        int W = 2 * PPB, H = 2 * PPB;
        BufferedImage img = image(W, H);
        for (int y = 0; y < H; y++) fill(img, 0, y, W, y + 1, mix(PALE, CREAM, y / (double) H));
        fill(img, 20, 12, 44, 16, INK);                               // fuselage
        fill(img, 14, 13, 50, 14, INK);                               // wings
        Random r = new Random(4);
        for (int i = 0; i < 160; i++) {                               // mist falling from the wings
            int x = 16 + r.nextInt(32), y = 16 + r.nextInt(26);
            img.setRGB(x, y, 0xFF000000 | rgb("FFFFFF"));
        }
        fill(img, 6, 36, 14, 44, rgb("D8D0C0")); fill(img, 8, 44, 12, 54, rgb("8A7A66"));   // water towers
        fill(img, 48, 34, 58, 42, rgb("D8D0C0")); fill(img, 51, 42, 55, 54, rgb("8A7A66"));
        fill(img, 0, 54, W, H, GRASS);
        text3x5(img, "BREATHE EASY", W / 2, 3, INK, true);
        border(img, CREAM);
        return img;
    }

    static void sunburst(BufferedImage img, double cx, double cy) {
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                double a = Math.atan2(y - cy, x - cx);
                boolean ray = ((int) Math.floor((a + Math.PI) / (Math.PI / 10))) % 2 == 0;
                img.setRGB(x, y, 0xFF000000 | (ray ? CREAM : PALE));
            }
    }

    static void skyline(BufferedImage img, int x0, int x1, int ground, Random r) {
        int x = x0;
        while (x < x1) {
            int w = 4 + r.nextInt(6), h = 10 + r.nextInt(26);
            fill(img, x, ground - h, Math.min(x1, x + w), ground, SKY);
            for (int wy = ground - h + 2; wy < ground - 2; wy += 3)
                for (int wx = x + 1; wx < Math.min(x1, x + w) - 1; wx += 2) img.setRGB(wx, wy, 0xFF000000 | CREAM);
            x += w + 1;
        }
    }

    /** A blocky smiling figure: square head with hair, dot eyes, a smile, shoulders in a shirt. */
    static void person(BufferedImage img, int x, int y, int s, int hair, int shirt, boolean longHair) {
        fill(img, x - s / 4, y + s, x + s + s / 4, img.getHeight(), shirt);           // shoulders and body
        fill(img, x - s / 4, y + s, x + s + s / 4, y + s + 1, shade(shirt, 0.85));
        fill(img, x, y, x + s, y + s, SKIN);                                          // head
        fill(img, x, y, x + s, y + s / 4, hair);                                      // hair on top
        fill(img, x, y, x + s / 8 + 1, y + s / 2, hair);
        fill(img, x + s - s / 8 - 1, y, x + s, y + s / 2, hair);
        if (longHair) {
            fill(img, x - 2, y + s / 4, x + 1, y + s + 2, hair);
            fill(img, x + s - 1, y + s / 4, x + s + 2, y + s + 2, hair);
        }
        int ey = y + s * 9 / 20, e = Math.max(1, s / 10);
        fill(img, x + s * 3 / 10, ey, x + s * 3 / 10 + e, ey + e, INK);                // eyes
        fill(img, x + s * 7 / 10 - e, ey, x + s * 7 / 10, ey + e, INK);
        int my = y + s * 7 / 10;                                                      // smile
        fill(img, x + s * 3 / 10, my, x + s * 3 / 10 + e, my + e, INK);
        fill(img, x + s * 7 / 10 - e, my, x + s * 7 / 10, my + e, INK);
        fill(img, x + s * 3 / 10 + e, my + e, x + s * 7 / 10 - e, my + 2 * e, INK);
    }

    static void border(BufferedImage img, int c) {
        int W = img.getWidth(), H = img.getHeight();
        fill(img, 0, 0, W, 2, c); fill(img, 0, H - 2, W, H, c);
        fill(img, 0, 0, 2, H, c); fill(img, W - 2, 0, W, H, c);
    }

    /** Sun-bleached, water-stained and torn at one corner (showing the wall behind). */
    static void fade(BufferedImage img, Random r) {
        int W = img.getWidth(), H = img.getHeight();
        int paper = rgb("D9D2C2"), wall = rgb("8E8C86");
        for (int y = 0; y < H; y++)
            for (int x = 0; x < W; x++) {
                int c = mix(img.getRGB(x, y) & 0xFFFFFF, paper, 0.45 + r.nextDouble() * 0.1);
                img.setRGB(x, y, 0xFF000000 | c);
            }
        for (int i = 0; i < 4; i++) {                                 // stains running down
            int x = r.nextInt(W), len = 10 + r.nextInt(30);
            for (int y = 0; y < len; y++) {
                int c = img.getRGB(x, y) & 0xFFFFFF;
                img.setRGB(x, y, 0xFF000000 | shade(c, 0.85));
            }
        }
        for (int y = 0; y < 26; y++)                                  // torn top-right corner
            for (int x = W - 34; x < W; x++)
                if ((x - (W - 34)) + (25 - y) * 1.2 + r.nextInt(4) > 30) img.setRGB(x, y, 0xFF000000 | wall);
    }

    static void fill(BufferedImage img, int x0, int y0, int x1, int y1, int c) {
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y1); y++)
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x1); x++) img.setRGB(x, y, 0xFF000000 | c);
    }

    static void disc(BufferedImage img, int cx, int cy, int r, int c) {
        for (int y = -r; y <= r; y++)
            for (int x = -r; x <= r; x++)
                if (x * x + y * y <= r * r + r) img.setRGB(cx + x, cy + y, 0xFF000000 | c);
    }

    /** A tiny 3x5 pixel font, enough for the poster slogans. */
    static final String GLYPHS = "ABCDEGHIKLNORSTVWYU";
    static final String[] FONT = {
            "010101111101101", "110101110101110", "011100100100011", "110101101101110", "111100110100111",
            "011100101101011", "101101111101101", "111010010010111", "101101110101101", "100100100100111",
            "101111111101101", "010101101101010", "110101110101101", "011100010001110", "111010010010010",
            "101101101101010", "101101111111101", "101101010010010", "101101101101111"};

    static void text3x5(BufferedImage img, String s, int centerX, int y, int c, boolean centered) {
        int x = centered ? centerX - (s.length() * 4 - 1) / 2 : centerX;
        for (char ch : s.toCharArray()) {
            int gi = GLYPHS.indexOf(ch);
            if (gi >= 0)
                for (int i = 0; i < 15; i++)
                    if (FONT[gi].charAt(i) == '1') {
                        int px = x + i % 3, py = y + i / 3;
                        if (px >= 0 && py >= 0 && px < img.getWidth() && py < img.getHeight()) img.setRGB(px, py, 0xFF000000 | c);
                    }
            x += 4;
        }
    }

    // ================================================================ S2 powder-blue plaster

    static void plaster() throws Exception {
        BufferedImage img = image(16, 16);
        Random r = new Random(22);
        int base = rgb("A8C5E2");
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++)
                img.setRGB(x, y, 0xFF000000 | shade(base, 0.96 + r.nextDouble() * 0.06));
        write(img, "textures/block/powder_blue_plaster");
        cubeAll("powder_blue_plaster");
        dropSelf("powder_blue_plaster");
        PICKAXE.add("powder_blue_plaster");
    }

    // ================================================================ S3 short-range radio

    static void radio() throws Exception {
        Random r = new Random(33);
        int metal = rgb("3A3632"), dark = rgb("24211E"), rust = rgb("7A4A2A");
        BufferedImage side = image(16, 16), front = image(16, 16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int c = shade(metal, 0.9 + r.nextDouble() * 0.2);
                if (r.nextInt(25) == 0) c = rust;
                if (x == 0 || y == 0 || x == 15 || y == 15) c = dark;
                side.setRGB(x, y, 0xFF000000 | c);
                front.setRGB(x, y, 0xFF000000 | c);
            }
        // The front: a dark display window with an orange waveform (A1.9), two knobs below.
        for (int y = 3; y <= 9; y++) for (int x = 2; x <= 13; x++) front.setRGB(x, y, 0xFF000000 | rgb("1A0E06"));
        int[] wave = {6, 6, 5, 4, 6, 8, 7, 4, 3, 6, 7, 6};
        for (int i = 0; i < wave.length; i++) {
            int x = 2 + i, h = Math.abs(wave[i] - 6) + 1;
            for (int y = 6 - h / 2; y <= 6 + h / 2; y++) front.setRGB(x, y, 0xFF000000 | rgb("FF9A3A"));
        }
        for (int x : new int[]{4, 11}) { front.setRGB(x, 12, 0xFF000000 | rgb("9A948A")); front.setRGB(x + 1, 12, 0xFF000000 | rgb("9A948A")); }
        write(side, "textures/block/radio_side");
        write(front, "textures/block/radio_front");
        BufferedImage on = image(16, 16), off = image(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            on.setRGB(x, y, 0xFF000000 | mix(rgb("EAF6FF"), rgb("A8C5E2"), Math.hypot(x - 7.5, y - 7.5) / 10));
            off.setRGB(x, y, 0xFF000000 | rgb("2C3A44"));
        }
        write(on, "textures/block/radio_light_on");
        write(off, "textures/block/radio_light_off");
        for (boolean lit : new boolean[]{false, true}) {
            String light = lit ? "\"neoforge_data\": {\"block_light\": 15, \"sky_light\": 15}," : "";
            text(ASSETS + "models/block/short_range_radio" + (lit ? "_reply" : "") + ".json", """
                    {
                      "parent": "minecraft:block/block",
                      "textures": {"particle": "allclear:block/radio_side", "side": "allclear:block/radio_side",
                                   "front": "allclear:block/radio_front", "light": "allclear:block/radio_light_%s",
                                   "antenna": "minecraft:block/iron_block"},
                      "elements": [
                        {"from": [2, 0, 4], "to": [14, 8, 12], "faces": {
                          "north": {"uv": [2, 4, 14, 12], "texture": "#front"}, "south": {"uv": [2, 4, 14, 12], "texture": "#side"},
                          "east": {"uv": [4, 4, 12, 12], "texture": "#side"}, "west": {"uv": [4, 4, 12, 12], "texture": "#side"},
                          "up": {"uv": [2, 4, 14, 12], "texture": "#side"}, "down": {"uv": [2, 4, 14, 12], "texture": "#side", "cullface": "down"}}},
                        {"from": [11, 8, 9], "to": [12, 15, 10], "faces": {
                          "north": {"uv": [0, 0, 1, 7], "texture": "#antenna"}, "south": {"uv": [0, 0, 1, 7], "texture": "#antenna"},
                          "east": {"uv": [0, 0, 1, 7], "texture": "#antenna"}, "west": {"uv": [0, 0, 1, 7], "texture": "#antenna"},
                          "up": {"uv": [0, 0, 1, 1], "texture": "#antenna"}}},
                        {"from": [4, 8, 6], "to": [6, 9.5, 8], %s "faces": {
                          "north": {"uv": [0, 0, 2, 1.5], "texture": "#light"}, "south": {"uv": [0, 0, 2, 1.5], "texture": "#light"},
                          "east": {"uv": [0, 0, 2, 1.5], "texture": "#light"}, "west": {"uv": [0, 0, 2, 1.5], "texture": "#light"},
                          "up": {"uv": [0, 0, 2, 2], "texture": "#light"}}}
                      ]
                    }
                    """.formatted(lit ? "on" : "off", light));
        }
        String[][] facings = {{"north", "0"}, {"east", "90"}, {"south", "180"}, {"west", "270"}};
        List<String> lines = new ArrayList<>();
        for (String[] f : facings)
            for (boolean lit : new boolean[]{false, true})
                lines.add("    \"facing=" + f[0] + ",reply=" + lit + "\": {\"model\": \"allclear:block/short_range_radio"
                        + (lit ? "_reply" : "") + "\"" + (f[1].equals("0") ? "" : ", \"y\": " + f[1]) + "}");
        text(ASSETS + "blockstates/short_range_radio.json", "{\n  \"variants\": {\n" + String.join(",\n", lines) + "\n  }\n}\n");
        itemFromBlock("short_range_radio", "allclear:block/short_range_radio");
        dropSelf("short_range_radio");
        PICKAXE.add("short_range_radio");
    }

    // ================================================================ T5 hex node and hologram

    static void hexNodeAndHologram() throws Exception {
        // The node, dark: the same hexes with the light turned almost all the way down.
        BufferedImage pattern = darken(hexPattern(HEX_PX, 4, 3)), fallback = darken(hexPattern(16, 2, 1));
        write(pattern, "textures/block/steward_hex_node_off_pattern");
        write(fallback, "textures/block/steward_hex_node_off");
        text(ASSETS + "textures/block/steward_hex_node_off.png.mcmeta", """
                {
                  "ctm": {"ctm_version": 1, "type": "pattern", "textures": ["allclear:block/steward_hex_node_off_pattern"], "extra": {"size": %d}}
                }
                """.formatted(HEX_TILES));
        text(ASSETS + "models/block/steward_hex_node_off.json", """
                {"parent": "minecraft:block/cube_all", "textures": {"all": "allclear:block/steward_hex_node_off"}}
                """);
        text(ASSETS + "models/block/steward_hex_node_on.json", """
                {"parent": "minecraft:block/cube_all", "textures": {"all": "allclear:block/steward_hex_panel"}}
                """);
        text(ASSETS + "blockstates/steward_hex_node.json", """
                {
                  "variants": {
                    "lit=false": {"model": "allclear:block/steward_hex_node_off"},
                    "lit=true": {"model": "allclear:block/steward_hex_node_on"}
                  }
                }
                """);
        itemFromBlock("steward_hex_node", "allclear:block/steward_hex_node_off");
        dropSelf("steward_hex_node");
        PICKAXE.add("steward_hex_node");
        NEEDS_IRON.add("steward_hex_node");
        // Hologram: translucent cyan with a fine grid of brighter pixels (A4.8).
        for (boolean land : new boolean[]{true, false}) {
            BufferedImage img = image(16, 16);
            for (int y = 0; y < 16; y++)
                for (int x = 0; x < 16; x++) {
                    boolean grid = x % 4 == 0 || y % 4 == 0;
                    int c = land ? (grid ? rgb("E6FFFF") : rgb("4FF0FF")) : (grid ? rgb("7FE8FF") : rgb("1A6E8A"));
                    int a = land ? (grid ? 235 : 190) : (grid ? 120 : 45);
                    img.setRGB(x, y, (a << 24) | c);
                }
            String name = land ? "hologram_land" : "hologram_sea";
            write(img, "textures/block/" + name);
            text(ASSETS + "models/block/" + name + ".json", """
                    {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                     "textures": {"all": "allclear:block/%s"}}
                    """.formatted(name));
            simpleBlockstate(name, "allclear:block/" + name);
            itemFromBlock(name, "allclear:block/" + name);
            dropSelf(name);
        }
    }

    static BufferedImage darken(BufferedImage src) {
        BufferedImage out = image(src.getWidth(), src.getHeight());
        for (int y = 0; y < src.getHeight(); y++)
            for (int x = 0; x < src.getWidth(); x++) {
                int c = src.getRGB(x, y) & 0xFFFFFF;
                double l = luminance(c);
                out.setRGB(x, y, 0xFF000000 | mix(rgb("060B0E"), rgb("2A4A52"), Math.min(1, l * 0.9)));
            }
        return out;
    }

    // ================================================================ K8 gloss for shaders

    /**
     * labPBR specular maps ({@code <texture>_s.png}) for shaders such as Complementary with RP Support
     * set to labPBR. Channels: R = smoothness (255 mirror), G = reflectance F0 (below 230: non-metal),
     * B = porosity/subsurface (unused here), A = emission (0-254; 255 means none).
     */
    static void speculars() throws Exception {
        // Mirror-like black floors and walls (A4.1, A4.3).
        specular("black_glossy_panel", c -> new int[]{245, 18, 0, 255});
        // Hex panel: glossy dark cells, glowing lines.
        for (String t : new String[]{"steward_hex_panel", "steward_hex_panel_pattern"})
            specular(t, c -> {
                double lum = luminance(c);
                return new int[]{lum > 0.35 ? 200 : 235, 18, 0, lum > 0.35 ? (int) Math.min(254, lum * 254) : 255};
            });
        // Light strips and the lit screens glow; the unlit teal strip doesn't.
        for (String[] s : STRIPS)
            specular("light_strip_" + s[0], c -> new int[]{200, 20, 0, 254});
        specular("flickering_light_strip_teal", c -> new int[]{200, 20, 0, 230});
        specular("flickering_light_strip_teal_off", c -> new int[]{180, 20, 0, 255});
        specular("monitor_screen", c -> new int[]{230, 20, 0, 200});
        specular("monitor_front", c -> new int[]{luminance(c) < 0.05 ? 235 : 120, 15, 0, 255});
        specular("monitor_side", c -> new int[]{110, 15, 0, 255});
        // Painted metal hull: satin, rust is rough.
        for (String t : new String[]{"hull_plate", "hull_plate_orange", "torn_hull_plate", "torn_hull_plate_orange"})
            specular(t, c -> new int[]{isRust(c) ? 40 : 140, 25, 0, 255});
    }

    interface Spec { int[] of(int rgb); }

    static void specular(String texture, Spec spec) throws Exception {
        BufferedImage base = ImageIO.read(new File(ASSETS + "textures/block/" + texture + ".png"));
        BufferedImage out = image(base.getWidth(), base.getHeight());
        for (int y = 0; y < base.getHeight(); y++)
            for (int x = 0; x < base.getWidth(); x++) {
                int[] v = spec.of(base.getRGB(x, y) & 0xFFFFFF);
                out.setRGB(x, y, (v[3] << 24) | (v[0] << 16) | (v[1] << 8) | v[2]);
            }
        write(out, "textures/block/" + texture + "_s");
    }

    static double luminance(int c) {
        return (0.2126 * ((c >> 16) & 255) + 0.7152 * ((c >> 8) & 255) + 0.0722 * (c & 255)) / 255.0;
    }

    static boolean isRust(int c) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        return r > g + 25 && g > b && r < 180;
    }

    static double sq(double v) {
        return v * v;
    }

    // ================================================================ shared JSON

    static void cubeAll(String block) throws Exception {
        text(ASSETS + "models/block/" + block + ".json", """
                {
                  "parent": "minecraft:block/cube_all",
                  "textures": {"all": "allclear:block/%s"}
                }
                """.formatted(block));
        simpleBlockstate(block, "allclear:block/" + block);
        itemFromBlock(block, "allclear:block/" + block);
    }

    static void simpleBlockstate(String block, String model) throws Exception {
        text(ASSETS + "blockstates/" + block + ".json", """
                {
                  "variants": {
                    "": {"model": "%s"}
                  }
                }
                """.formatted(model));
    }

    static void itemGenerated(String item, String texture) throws Exception {
        text(ASSETS + "models/item/" + item + ".json",
                "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {\"layer0\": \"" + texture + "\"}\n}\n");
    }

    static void itemFromBlock(String item, String blockModel) throws Exception {
        text(ASSETS + "models/item/" + item + ".json", "{\n  \"parent\": \"" + blockModel + "\"\n}\n");
    }

    static void dropSelf(String block) throws Exception {
        text(DATA + "loot_table/blocks/" + block + ".json", """
                {
                  "type": "minecraft:block",
                  "pools": [
                    {
                      "rolls": 1,
                      "entries": [{"type": "minecraft:item", "name": "allclear:%s"}],
                      "conditions": [{"condition": "minecraft:survives_explosion"}]
                    }
                  ],
                  "random_sequence": "allclear:blocks/%s"
                }
                """.formatted(block, block));
    }

    static void tags() throws Exception {
        writeTag("mineable/pickaxe", PICKAXE);
        writeTag("needs_iron_tool", NEEDS_IRON);
    }

    static void writeTag(String name, TreeSet<String> blocks) throws Exception {
        if (blocks.isEmpty()) return;
        List<String> values = new ArrayList<>();
        for (String b : blocks) values.add("    \"allclear:" + b + "\"");
        text(RES + "data/minecraft/tags/block/" + name + ".json",
                "{\n  \"replace\": false,\n  \"values\": [\n" + String.join(",\n", values) + "\n  ]\n}\n");
    }

    // ================================================================ image helpers

    static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    static int rgb(String hex) {
        return Integer.parseInt(hex, 16);
    }

    /** Mixes two RGB colors: t = 0 gives a, t = 1 gives b. */
    static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** Scales an RGB color's brightness by f. */
    static int shade(int c, double f) {
        int r = clamp((int) Math.round(((c >> 16) & 255) * f));
        int g = clamp((int) Math.round(((c >> 8) & 255) * f));
        int b = clamp((int) Math.round((c & 255) * f));
        return (r << 16) | (g << 8) | b;
    }

    static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    static void write(BufferedImage img, String rel) throws Exception {
        File out = new File(ASSETS + rel + ".png");
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        if (previews != null) {
            int s = Math.max(1, 256 / Math.max(img.getWidth(), img.getHeight()));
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
}

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Facility review: redraws the STEWARD hex wall as true flat-topped hexagons over a 12-block
 * CTM pattern (8 columns x 7 rows, so cells are hexes, not the near-diamonds of the old 4x3 lattice),
 * and cools the white strip toward blue-white so it doesn't read peach under Complementary.
 * Run from mod/: java tools/RetuneSteward.java
 */
public class RetuneSteward {
    static final String TEX = "src/main/resources/assets/allclear/textures/block/";

    public static void main(String[] args) throws Exception {
        int tiles = 12, size = tiles * 16;
        ImageIO.write(hexPattern(size, 8, 7), "png", new File(TEX + "steward_hex_panel_pattern.png"));
        java.nio.file.Files.writeString(java.nio.file.Path.of(TEX + "steward_hex_panel.png.mcmeta"), """
                {
                  "ctm": {
                    "ctm_version": 1,
                    "type": "pattern",
                    "textures": ["allclear:block/steward_hex_panel_pattern"],
                    "extra": {"size": %d}
                  }
                }
                """.formatted(tiles));
        ImageIO.write(singleHex(), "png", new File(TEX + "steward_hex_panel.png"));
        // Cool the white strip: blue-white core, pale blue edge.
        for (String n : args.length > 0 && args[0].equals("hex-only") ? new String[0] : new String[]{"light_strip_white"}) {
            File f = new File(TEX + n + ".png");
            BufferedImage img = ImageIO.read(f);
            for (int y = 0; y < img.getHeight(); y++)
                for (int x = 0; x < img.getWidth(); x++) {
                    int argb = img.getRGB(x, y), a = argb >>> 24;
                    if (a == 0) continue;
                    int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
                    r = (int) (r * 0.84); g = (int) (g * 0.94);
                    img.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
                }
            ImageIO.write(img, "png", f);
        }
    }

    static BufferedImage hexPattern(int size, int cols, int rows) {
        double colStep = size / (double) cols, rowStep = size / (double) rows;
        List<double[]> centers = new ArrayList<>();
        for (int i = -1; i <= cols; i++)
            for (int j = -1; j <= rows; j++)
                centers.add(new double[]{i * colStep, j * rowStep + ((i & 1) == 1 ? rowStep / 2 : 0)});
        int core = rgb(0xF4FDFF), glow = rgb(0x3BE6F0), cell = rgb(0x071116), cellMid = rgb(0x0D2129);
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                double px = x + 0.5, py = y + 0.5;
                double[] near = null;
                double best = Double.MAX_VALUE;
                for (double[] c : centers) {
                    double d = sq(px - c[0]) + sq(py - c[1]);
                    if (d < best) { best = d; near = c; }
                }
                double edge = Double.MAX_VALUE;
                for (double[] c : centers) {
                    if (c == near) continue;
                    double len = Math.sqrt(sq(c[0] - near[0]) + sq(c[1] - near[1]));
                    edge = Math.min(edge, (sq(px - c[0]) + sq(py - c[1]) - best) / (2 * len));
                }
                double radial = Math.sqrt(best) / rowStep;
                int c;
                if (edge < 1.0) c = core;
                else if (edge < 2.2) c = mix(core, glow, 0.85);
                else if (edge < 4.2) c = mix(glow, cell, (edge - 2.2) / 2.0 * 0.6 + 0.4);
                else c = mix(cellMid, cell, Math.min(1, radial * 1.6));
                img.setRGB(x, y, 0xFF000000 | c);
            }
        return img;
    }

    /** One flat-topped hexagon per block (the fallback when CTM is off): reads as a hex grid on a wall. */
    static BufferedImage singleHex() {
        int core = 0xF4FDFF, glow = 0x3BE6F0, cell = 0x071116, cellMid = 0x0D2129;
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        double r = 7.4;
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double px = Math.abs(x + 0.5 - 8), py = Math.abs(y + 0.5 - 8);
                // Distance inside a flat-topped hexagon of circumradius r (negative outside).
                double h = Math.sqrt(3) / 2 * r;
                double d = Math.min(h - py, (Math.sqrt(3) * (r - px) - py) / 2);
                int c;
                if (d < -0.6) c = mix(cell, glow, 0.25);            // the little gaps between hexes
                else if (d < 0.7) c = core;
                else if (d < 1.7) c = mix(core, glow, 0.8);
                else if (d < 3.0) c = mix(glow, cell, 0.6);
                else c = mix(cellMid, cell, 0.5);
                img.setRGB(x, y, 0xFF000000 | c);
            }
        return img;
    }

    static double sq(double v) { return v * v; }
    static int rgb(int v) { return v; }
    static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }
}

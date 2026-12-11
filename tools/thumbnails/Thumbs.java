import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

/**
 * YouTube thumbnails (1280x720) from trailer frames: blocky pixel-font titles built from the mod's own block
 * textures, extruded like a block logo, with a tooltip-style caption. Run: java tools/thumbnails/Thumbs.java <spec> <outdir>
 *
 * Spec lines (| separated): name | frame png | crop x,y,w | title lines (/ between lines) | title cell px | title texture |
 *   title anchor (tl,tr,bl,br,tc,bc) | caption | badge (y/n) | grade (contrast,saturation,lift)
 */
public class Thumbs {
    static final int W = 1280, H = 720;
    static final Map<Character, String[]> FONT = new HashMap<>();
    /** Wider forms for bold, where a doubled stroke would close the gaps of M, N and W. */
    static final Map<Character, String[]> BOLD = new HashMap<>();

    static void g(char c, String... rows) { FONT.put(c, rows); }

    static {
        g('A', ".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        g('B', "####.", "#...#", "#...#", "####.", "#...#", "#...#", "####.");
        g('C', ".###.", "#...#", "#....", "#....", "#....", "#...#", ".###.");
        g('D', "####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####.");
        g('E', "#####", "#....", "#....", "####.", "#....", "#....", "#####");
        g('F', "#####", "#....", "#....", "####.", "#....", "#....", "#....");
        g('G', ".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".###.");
        g('H', "#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        g('I', "###", ".#.", ".#.", ".#.", ".#.", ".#.", "###");
        g('J', "....#", "....#", "....#", "....#", "#...#", "#...#", ".###.");
        g('K', "#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#");
        g('L', "#....", "#....", "#....", "#....", "#....", "#....", "#####");
        g('M', "#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#");
        g('N', "#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#");
        g('O', ".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        g('P', "####.", "#...#", "#...#", "####.", "#....", "#....", "#....");
        g('Q', ".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#");
        g('R', "####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#");
        g('S', ".####", "#....", "#....", ".###.", "....#", "....#", "####.");
        g('T', "#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#..");
        g('U', "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        g('V', "#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#..");
        g('W', "#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#");
        g('X', "#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#");
        g('Y', "#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#..");
        g('Z', "#####", "....#", "...#.", "..#..", ".#...", "#....", "#####");
        g('0', ".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###.");
        g('1', "..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###.");
        g('2', ".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####");
        g('3', "####.", "....#", "....#", ".###.", "....#", "....#", "####.");
        g('4', "...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#.");
        g('5', "#####", "#....", "####.", "....#", "....#", "#...#", ".###.");
        g('6', "..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###.");
        g('7', "#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#...");
        g('8', ".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###.");
        g('9', ".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##..");
        g('?', ".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#..");
        g('!', "#", "#", "#", "#", "#", ".", "#");
        g('.', ".", ".", ".", ".", ".", ".", "#");
        g(',', "..", "..", "..", "..", "..", ".#", "#.");
        g('\'', "#", "#", ".", ".", ".", ".", ".");
        g('-', "....", "....", "....", "####", "....", "....", "....");
        g(':', ".", "#", ".", ".", ".", "#", ".");
        g(' ', "...", "...", "...", "...", "...", "...", "...");
        BOLD.put('M', new String[]{"#.....#", "##...##", "#..#..#", "#..#..#", "#.....#", "#.....#", "#.....#"});
        BOLD.put('N', new String[]{"#.....#", "##....#", "#.#...#", "#..#..#", "#...#.#", "#....##", "#.....#"});
        BOLD.put('W', new String[]{"#.....#", "#.....#", "#.....#", "#..#..#", "#..#..#", "#..#..#", ".##.##."});
    }

    static String[] glyph(char c, boolean bold) {
        if (bold && BOLD.containsKey(c)) return BOLD.get(c);
        return FONT.get(c);
    }

    static int textCells(String s) { return textCells(s, false); }

    static int textCells(String s, boolean bold) {
        int w = 0;
        for (char c : s.toCharArray()) w += glyph(c, bold)[0].length() + (bold ? 2 : 1);
        return w - 1;
    }

    /** Cells of a line of text, as rectangles in cell units. */
    static List<int[]> cells(String s) { return cells(s, false); }

    /** Bold doubles every stroke sideways, so 1-cell stems become 2 cells. */
    static List<int[]> cells(String s, boolean bold) {
        Set<Long> seen = new HashSet<>();
        List<int[]> out = new ArrayList<>();
        int x = 0;
        for (char c : s.toCharArray()) {
            String[] rows = glyph(c, bold);
            if (rows == null) throw new IllegalArgumentException("no glyph " + c);
            for (int r = 0; r < 7; r++)
                for (int k = 0; k < rows[r].length(); k++)
                    if (rows[r].charAt(k) == '#')
                        for (int d = 0; d <= (bold ? 1 : 0); d++)
                            if (seen.add(((long) (x + k + d) << 16) | r)) out.add(new int[]{x + k + d, r});
            x += rows[0].length() + (bold ? 2 : 1);
        }
        return out;
    }

    static BufferedImage nearest(BufferedImage src, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    static BufferedImage tint(BufferedImage src, float k) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < src.getHeight(); y++)
            for (int x = 0; x < src.getWidth(); x++) {
                int p = src.getRGB(x, y);
                int r = (int) (((p >> 16) & 255) * k), gg = (int) (((p >> 8) & 255) * k), b = (int) ((p & 255) * k);
                out.setRGB(x, y, 0xFF000000 | r << 16 | gg << 8 | b);
            }
        return out;
    }

    /** Draws a block-built title; returns its pixel size. (x,y) is the top-left of the face. */
    static void blockText(Graphics2D g, String line, int x, int y, int s, BufferedImage tex, boolean bevel) {
        List<int[]> cs = cells(line, true);
        int depth = Math.max(3, Math.round(s * 0.55f));
        int texel = Math.max(2, s / 3);
        BufferedImage face = nearest(tex, 16 * texel, 16 * texel);
        BufferedImage side = tint(face, 0.42f);
        Area face0 = new Area(), all = new Area();
        for (int[] c : cs) {
            Rectangle2D r = new Rectangle2D.Float(x + c[0] * s, y + c[1] * s, s, s);
            face0.add(new Area(r));
            all.add(new Area(new Rectangle2D.Float(x + c[0] * s, y + c[1] * s, s, s + depth)));
        }
        // drop shadow, outline, extrusion, face
        g.setColor(new Color(0, 0, 0, 120));
        Graphics2D sg = (Graphics2D) g.create();
        sg.translate(s * 0.35, s * 0.45);
        sg.setStroke(new BasicStroke(s * 0.5f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
        sg.fill(all);
        sg.draw(all);
        sg.dispose();
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(Math.max(4, s * 0.36f), BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
        g.draw(all);
        g.fill(all);
        g.setPaint(new TexturePaint(side, new Rectangle(x, y, side.getWidth(), side.getHeight())));
        Area ext = new Area(all);
        ext.subtract(face0);
        g.fill(ext);
        // a thin dark line where face meets side
        g.setPaint(new TexturePaint(face, new Rectangle(x, y, face.getWidth(), face.getHeight())));
        g.fill(face0);
        // vertical light: top of the face brighter, bottom darker
        Rectangle b = face0.getBounds();
        Graphics2D cg = (Graphics2D) g.create();
        cg.clip(face0);
        cg.setPaint(new GradientPaint(0, b.y, new Color(255, 255, 255, 70), 0, b.y + b.height, new Color(0, 0, 0, 90)));
        cg.fill(b);
        // edge light: lit top and left edges, shaded bottom and right, only where the letter ends
        Set<Long> on = new HashSet<>();
        for (int[] c : cs) on.add(((long) c[0] << 16) | c[1]);
        int e = Math.max(2, s / 6);
        for (int[] c : cs) {
            int px = x + c[0] * s, py = y + c[1] * s;
            boolean up = on.contains(((long) c[0] << 16) | (c[1] - 1)), dn = on.contains(((long) c[0] << 16) | (c[1] + 1));
            boolean lf = on.contains(((long) (c[0] - 1) << 16) | c[1]), rt = on.contains(((long) (c[0] + 1) << 16) | c[1]);
            cg.setColor(new Color(255, 255, 255, bevel ? 120 : 90));
            if (!up) cg.fillRect(px, py, s, e);
            if (!lf) cg.fillRect(px, py, e, s);
            cg.setColor(new Color(0, 0, 0, 110));
            if (!dn) cg.fillRect(px, py + s - e, s, e);
            if (!rt) cg.fillRect(px + s - e, py, e, s);
        }
        cg.dispose();
    }

    /** Pixel text in the game's chat style: flat colour with a hard shadow one cell down-right. */
    static void chatText(Graphics2D g, String line, int x, int y, int s, Color col) {
        Color shade = new Color(col.getRed() / 4, col.getGreen() / 4, col.getBlue() / 4);
        for (int pass = 0; pass < 2; pass++) {
            g.setColor(pass == 0 ? shade : col);
            int o = pass == 0 ? s : 0;
            for (int[] c : cells(line)) g.fillRect(x + c[0] * s + o, y + c[1] * s + o, s, s);
        }
    }

    /** A tooltip box: near-black fill, two-tone border, chat text inside. */
    static Rectangle tooltip(Graphics2D g, String text, int x, int y, int s, Color top, Color bottom, String anchor) {
        int pad = s * 3;
        int w = textCells(text) * s + pad * 2 + s, h = 7 * s + pad * 2 + s;
        if (anchor.contains("r")) x -= w;
        if (anchor.contains("c")) x -= w / 2;
        if (anchor.startsWith("b")) y -= h;
        g.setColor(new Color(16, 6, 10, 235));
        g.fillRect(x + s, y, w - 2 * s, h);
        g.fillRect(x, y + s, w, h - 2 * s);
        g.setPaint(new GradientPaint(0, y, top, 0, y + h, bottom));
        int b = s;
        g.fillRect(x + s, y + s, w - 2 * s, b);
        g.fillRect(x + s, y + h - 2 * s, w - 2 * s, b);
        g.fillRect(x + s, y + s, b, h - 2 * s);
        g.fillRect(x + w - 2 * s, y + s, b, h - 2 * s);
        chatText(g, text, x + pad + s / 2, y + pad + s / 2, s, new Color(255, 255, 255));
        return new Rectangle(x, y, w, h);
    }

    static BufferedImage grade(BufferedImage src, int cx, int cy, int cw, float contrast, float sat, float lift) {
        int ch = cw * 9 / 16;
        BufferedImage crop = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = crop.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, W, H, cx, cy, cx + cw, cy + ch, null);
        g.dispose();
        for (int y = 0; y < H; y++)
            for (int x = 0; x < W; x++) {
                int p = crop.getRGB(x, y);
                float r = ((p >> 16) & 255) / 255f, gg = ((p >> 8) & 255) / 255f, b = (p & 255) / 255f;
                float l = 0.299f * r + 0.587f * gg + 0.114f * b;
                r = l + (r - l) * sat; gg = l + (gg - l) * sat; b = l + (b - l) * sat;
                r = (r - 0.5f) * contrast + 0.5f + lift; gg = (gg - 0.5f) * contrast + 0.5f + lift; b = (b - 0.5f) * contrast + 0.5f + lift;
                float dx = (x - W / 2f) / (W / 2f), dy = (y - H / 2f) / (H / 2f);
                float v = 1f - 0.38f * (float) Math.pow(Math.min(1, (dx * dx + dy * dy) / 2f), 1.1) * 1.6f;
                v = Math.max(0.45f, v);
                crop.setRGB(x, y, rgb(r * v, gg * v, b * v));
            }
        return crop;
    }

    static BufferedImage mult(BufferedImage src, float[] m) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < src.getHeight(); y++)
            for (int x = 0; x < src.getWidth(); x++) {
                int p = src.getRGB(x, y);
                out.setRGB(x, y, (p & 0xFF000000) | rgb(((p >> 16) & 255) / 255f * m[0], ((p >> 8) & 255) / 255f * m[1], (p & 255) / 255f * m[2]));
            }
        return out;
    }

    static int rgb(float r, float g, float b) {
        return (c(r) << 16) | (c(g) << 8) | c(b);
    }

    static int c(float v) {
        return Math.max(0, Math.min(255, Math.round(v * 255)));
    }

    public static void main(String[] a) throws Exception {
        File spec = new File(a[0]), outDir = new File(a[1]);
        outDir.mkdirs();
        File root = new File(".");
        File texDir = new File(root, "mod/src/main/resources/assets/allclear/textures/block");
        BufferedImage icon = ImageIO.read(new File(root, "branding/store/icon-64-front.png"));
        BufferedImage orange = ImageIO.read(new File(texDir, "hull_plate_orange.png"));
        for (String raw : Files.readAllLines(spec.toPath())) {
            if (raw.isBlank() || raw.startsWith("#")) continue;
            String[] f = raw.split("\\|");
            for (int i = 0; i < f.length; i++) f[i] = f[i].trim();
            String name = f[0];
            BufferedImage frame = ImageIO.read(new File(root, f[1]));
            String[] crop = f[2].split(",");
            String[] gr = f[9].split(",");
            BufferedImage img = grade(frame, Integer.parseInt(crop[0]), Integer.parseInt(crop[1]), Integer.parseInt(crop[2]),
                    Float.parseFloat(gr[0]), Float.parseFloat(gr[1]), Float.parseFloat(gr[2]));
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            String[] lines = f[3].split("/");
            int s = Integer.parseInt(f[4]);
            String texName = f[5]; float[] mul = {1, 1, 1};
            if (texName.contains("*")) { String[] m = texName.substring(texName.indexOf('*') + 1).split(";"); texName = texName.substring(0, texName.indexOf('*')); for (int k = 0; k < 3; k++) mul[k] = Float.parseFloat(m[k]); }
            BufferedImage tex = mult(ImageIO.read(new File(texDir, texName + ".png")), mul);
            String anchor = f[6];
            int margin = 44, lineGap = s * 3;
            int blockH = lines.length * 7 * s + (lines.length - 1) * lineGap;
            int y0 = anchor.startsWith("b") ? H - margin - blockH - Math.round(s * 0.55f) - 70 : margin;
            for (int i = 0; i < lines.length; i++) {
                int w = textCells(lines[i], true) * s;
                int x0 = anchor.endsWith("l") ? margin : anchor.endsWith("r") ? W - margin - w : (W - w) / 2;
                blockText(g, lines[i], x0, y0 + i * (7 * s + lineGap), s, tex, true);
            }
            int capY = y0 + blockH + Math.round(s * 0.55f) + 22;
            if (!f[7].isEmpty()) {
                String cap = f[7], at = null;
                int cs = 6;
                if (cap.contains(" @")) { at = cap.substring(cap.indexOf(" @") + 2); cap = cap.substring(0, cap.indexOf(" @")); }
                int capX = anchor.endsWith("l") ? margin : anchor.endsWith("r") ? W - margin : W / 2;
                String capAnchor = "t" + (anchor.endsWith("l") ? "l" : anchor.endsWith("r") ? "r" : "c");
                if (at != null) {
                    capAnchor = at;
                    capX = at.endsWith("l") ? margin : at.endsWith("r") ? W - margin : W / 2;
                    capY = at.startsWith("b") ? H - margin : margin;
                }
                tooltip(g, cap, capX, capY, cs, new Color(255, 150, 40), new Color(140, 50, 10), capAnchor);
            }
            if (!f[8].equals("n")) {
                // brand badge: icon plus a small orange block wordmark, in the corner away from the title
                boolean right = anchor.endsWith("l") || anchor.endsWith("c");
                boolean bottom = anchor.startsWith("t");
                if (f[8].length() == 2) { right = f[8].endsWith("r"); bottom = f[8].startsWith("b"); }
                int bs = 7, iw = 64;
                int ww = textCells("ALL CLEAR", true) * bs;
                int bw = iw + 12 + ww;
                int bx = right ? W - 30 - bw : 30;
                int by = bottom ? H - 30 - iw : 30;
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.drawImage(icon, bx, by, iw, iw, null);
                blockText(g, "ALL CLEAR", bx + iw + 12, by + (iw - 7 * bs) / 2 - 3, bs, orange, false);
            }
            g.dispose();
            ImageIO.write(img, "png", new File(outDir, name + ".png"));
            System.out.println("wrote " + name);
        }
    }
}

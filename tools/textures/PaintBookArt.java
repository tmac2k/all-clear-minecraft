import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Backdrops for the quest book (docs/questline-review.md, look of the book): a tinted plate per story section,
 * the lattice ring behind chapter 3's hub, and the glow that lights the Keystone once it's made.
 * Mostly transparent: they sit behind the quests and only colour the page.
 *
 *   java tools/textures/PaintBookArt.java mod/src/main/resources/assets/allclear/textures/gui/quests
 */
public class PaintBookArt {
    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        band(dir, "band_amber", new Color(0xE8742A));   // chapter 1: stranded, the orange of the lander
        band(dir, "band_cradle", new Color(0xFF8A3D));  // chapter 2: the Cradle rung
        band(dir, "band_vigil", new Color(0x6FD27A));   // chapter 2: the Vigil rung
        band(dir, "band_slate", new Color(0x9AA9B6));   // chapter 2: the bunker
        band(dir, "band_slate_wide", new Color(0x9AA9B6), 920);   // chapter 2: CRADLE-01, one long plate under the page
        band(dir, "band_cyan", new Color(0x9FD3FF));    // chapter 3: STEWARD's white-cyan
        ring(dir);
        glow(dir);
    }

    /** A soft plate: faint fill, a thin edge, brighter corner brackets. Stretches to any section's size. */
    static void band(File dir, String name, Color c) throws Exception { band(dir, name, c, 256); }

    static void band(File dir, String name, Color c, int w) throws Exception {
        int h = 128;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(alpha(c, 26));
        g.fill(new RoundRectangle2D.Double(4, 4, w - 8, h - 8, 28, 28));
        g.setStroke(new BasicStroke(2f));
        g.setColor(alpha(c, 70));
        g.draw(new RoundRectangle2D.Double(4, 4, w - 8, h - 8, 28, 28));
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(alpha(c, 150));
        int L = 26, m = 6;
        int[][] corners = {{m, m, 1, 1}, {w - m, m, -1, 1}, {m, h - m, 1, -1}, {w - m, h - m, -1, -1}};
        for (int[] k : corners) {
            g.drawLine(k[0], k[1] + k[3] * 14, k[0], k[1] + k[3] * L);
            g.drawLine(k[0] + k[2] * 14, k[1], k[0] + k[2] * L, k[1]);
        }
        g.dispose();
        write(dir, name, img);
    }

    /** Chapter 3's hub: a hex ring through the six parts and spokes out to their ingredients. */
    static void ring(File dir) throws Exception {
        int s = 512;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color c = new Color(0x9FD3FF);
        double cx = s / 2.0, r1 = s * 0.385, r0 = s * 0.18, r2 = s * 0.49;
        g.setColor(alpha(c, 18));
        g.fill(hex(cx, r1 + 10, 0));
        g.setStroke(new BasicStroke(3f));
        g.setColor(alpha(c, 90));
        g.draw(hex(cx, r1, 0));
        g.setColor(alpha(c, 55));
        g.draw(hex(cx, r0, 0));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{10f, 8f}, 0f));
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 * i + 30);
            g.draw(new Line2D.Double(cx + Math.cos(a) * r0, cx + Math.sin(a) * r0, cx + Math.cos(a) * r2, cx + Math.sin(a) * r2));
        }
        g.dispose();
        write(dir, "hub_ring", img);
    }

    /** The Keystone made: a white-cyan halo behind it. */
    static void glow(File dir) throws Exception {
        int s = 256;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
            double d = Math.hypot(x - s / 2.0 + 0.5, y - s / 2.0 + 0.5) / (s / 2.0);
            if (d >= 1) continue;
            int a = (int) (200 * Math.pow(1 - d, 2.2));
            int rgb = d < 0.35 ? 0xEAF6FF : 0x9FD3FF;
            img.setRGB(x, y, (a << 24) | rgb);
        }
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(3f));
        g.setColor(new Color(0xEA, 0xF6, 0xFF, 170));
        g.draw(hex(s / 2.0, s * 0.36, 0));
        g.dispose();
        write(dir, "keystone_glow", img);
    }

    static Path2D hex(double c, double r, double rot) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 * i + rot);
            if (i == 0) p.moveTo(c + Math.cos(a) * r, c + Math.sin(a) * r); else p.lineTo(c + Math.cos(a) * r, c + Math.sin(a) * r);
        }
        p.closePath();
        return p;
    }

    static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), a); }

    static void write(File dir, String name, BufferedImage img) throws Exception {
        ImageIO.write(img, "png", new File(dir, name + ".png"));
        System.out.println("wrote " + name);
    }
}

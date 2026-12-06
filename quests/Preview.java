import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * A quick picture of every quest page, and a layout lint, without starting the game: plates, title tabs,
 * quests and the dependency lines FTB Quests would draw. Run with tools/quest-preview.sh; it prints the
 * problems it sees (a line through a title, a line running under a quest it doesn't belong to, quests or
 * tabs on top of each other) and writes one PNG per chapter.
 */
final class Preview {
    private Preview() {}

    static final int PX = 48;   // pixels per page unit

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args.length > 0 ? args[0] : "preview");
        Files.createDirectories(out);
        List<BuildQuests.Chapter> chapters = Chapters.all();
        int total = 0;
        for (BuildQuests.Chapter c : chapters) {
            List<String> problems = lint(c);
            total += problems.size();
            for (String p : problems) System.out.println(c.key + ": " + p);
            render(c, out.resolve(c.key + ".png"));
        }
        System.out.println(total + " layout problem(s)");
    }

    // ------------------------------------------------------------------ geometry

    /** The title tabs on a page: their rectangles, in page units. */
    static List<Rectangle2D> tabs(BuildQuests.Chapter c) {
        List<Rectangle2D> r = new ArrayList<>();
        for (BuildQuests.Image im : c.images) {
            if (!im.key().contains(".title_")) continue;
            r.add(new Rectangle2D.Double(im.x() - im.w() / 2, im.y() - im.h() / 2, im.w(), im.h()));
        }
        return r;
    }

    static List<Rectangle2D> plates(BuildQuests.Chapter c) {
        List<Rectangle2D> r = new ArrayList<>();
        for (BuildQuests.Image im : c.images) {
            if (!im.key().contains(".band_")) continue;
            r.add(new Rectangle2D.Double(im.x() - im.w() / 2, im.y() - im.h() / 2, im.w(), im.h()));
        }
        return r;
    }

    /** Every line FTB draws on this page: dependency to dependent, both on the page. */
    static List<BuildQuests.Quest[]> lines(BuildQuests.Chapter c) {
        Map<String, BuildQuests.Quest> on = new HashMap<>();
        for (BuildQuests.Quest q : c.quests) on.put(q.key, q);
        List<BuildQuests.Quest[]> r = new ArrayList<>();
        for (BuildQuests.Quest q : c.quests) {
            if (q.hideLines) continue;
            for (String d : q.deps) {
                String k = d.contains(".") ? d : c.key + "." + d;
                BuildQuests.Quest from = on.get(k);
                if (from != null) r.add(new BuildQuests.Quest[] {from, q});
            }
        }
        return r;
    }

    static String name(BuildQuests.Quest q) { return q.key; }

    static List<String> lint(BuildQuests.Chapter c) {
        List<String> p = new ArrayList<>();
        List<Rectangle2D> tabs = tabs(c);
        List<String> tabNames = new ArrayList<>();
        for (BuildQuests.Image im : c.images) if (im.key().contains(".title_")) tabNames.add(im.key().substring(im.key().indexOf(".title_") + 7));
        for (BuildQuests.Quest[] l : lines(c)) {
            Line2D seg = new Line2D.Double(l[0].x, l[0].y, l[1].x, l[1].y);
            for (int i = 0; i < tabs.size(); i++) {
                Rectangle2D t = tabs.get(i);
                Rectangle2D inner = new Rectangle2D.Double(t.getX() + 0.05, t.getY() + 0.05, t.getWidth() - 0.1, t.getHeight() - 0.1);
                if (seg.intersects(inner)) p.add("line " + name(l[0]) + " -> " + name(l[1]) + " crosses title " + tabNames.get(i));
            }
            for (BuildQuests.Quest q : c.quests) {
                if (q == l[0] || q == l[1]) continue;
                double d = seg.ptSegDist(q.x, q.y);
                if (d < q.size * 0.5) p.add("line " + name(l[0]) + " -> " + name(l[1]) + " runs under " + name(q));
            }
        }
        for (int i = 0; i < c.quests.size(); i++) for (int j = i + 1; j < c.quests.size(); j++) {
            BuildQuests.Quest a = c.quests.get(i), b = c.quests.get(j);
            if (Math.hypot(a.x - b.x, a.y - b.y) < (a.size + b.size) / 2 * 0.95) p.add(name(a) + " overlaps " + name(b));
        }
        for (int i = 0; i < tabs.size(); i++) {
            for (BuildQuests.Quest q : c.quests) {
                double r = q.size / 2;
                if (tabs.get(i).intersects(q.x - r, q.y - r, 2 * r, 2 * r)) p.add("title " + tabNames.get(i) + " covers " + name(q));
            }
            for (int j = i + 1; j < tabs.size(); j++) if (tabs.get(i).intersects(tabs.get(j))) p.add("titles " + tabNames.get(i) + " and " + tabNames.get(j) + " overlap");
        }
        List<Rectangle2D> plates = plates(c);
        for (int i = 0; i < plates.size(); i++) for (int j = i + 1; j < plates.size(); j++) {
            if (plates.get(i).intersects(plates.get(j))) p.add("plates " + i + " and " + j + " overlap");
        }
        return p;
    }

    // ------------------------------------------------------------------ picture

    static void render(BuildQuests.Chapter c, Path file) throws IOException {
        double x0 = Double.MAX_VALUE, y0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (BuildQuests.Quest q : c.quests) {
            x0 = Math.min(x0, q.x - q.size); x1 = Math.max(x1, q.x + q.size);
            y0 = Math.min(y0, q.y - q.size); y1 = Math.max(y1, q.y + q.size);
        }
        for (BuildQuests.Image im : c.images) {
            x0 = Math.min(x0, im.x() - im.w() / 2); x1 = Math.max(x1, im.x() + im.w() / 2);
            y0 = Math.min(y0, im.y() - im.h() / 2); y1 = Math.max(y1, im.y() + im.h() / 2);
        }
        if (x0 == Double.MAX_VALUE) return;
        x0 -= 1; y0 -= 1; x1 += 1; y1 += 1;
        int w = (int) ((x1 - x0) * PX), h = (int) ((y1 - y0) * PX);
        if ((long) w * h > 60_000_000L) return;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x2B323C));
        g.fillRect(0, 0, w, h);
        final double ox = x0, oy = y0;
        java.util.function.DoubleUnaryOperator X = v -> (v - ox) * PX, Y = v -> (v - oy) * PX;

        for (Rectangle2D r : plates(c)) {
            g.setColor(new Color(0x5A4636));
            g.fill(new Rectangle2D.Double(X.applyAsDouble(r.getX()), Y.applyAsDouble(r.getY()), r.getWidth() * PX, r.getHeight() * PX));
            g.setColor(new Color(0xC07040));
            g.draw(new Rectangle2D.Double(X.applyAsDouble(r.getX()), Y.applyAsDouble(r.getY()), r.getWidth() * PX, r.getHeight() * PX));
        }
        g.setStroke(new BasicStroke(3));
        g.setColor(new Color(0xB08888));
        for (BuildQuests.Quest[] l : lines(c)) {
            g.draw(new Line2D.Double(X.applyAsDouble(l[0].x), Y.applyAsDouble(l[0].y), X.applyAsDouble(l[1].x), Y.applyAsDouble(l[1].y)));
        }
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        for (BuildQuests.Quest q : c.quests) {
            double r = q.size / 2 * PX * 0.9;
            Ellipse2D e = new Ellipse2D.Double(X.applyAsDouble(q.x) - r, Y.applyAsDouble(q.y) - r, 2 * r, 2 * r);
            g.setColor(q.optional ? new Color(0x50565E) : new Color(0x707A86));
            g.fill(e);
            g.setColor(Color.BLACK);
            g.draw(e);
            String s = q.key.substring(q.key.indexOf('.') + 1);
            g.setColor(Color.WHITE);
            g.drawString(s, (float) (X.applyAsDouble(q.x) - g.getFontMetrics().stringWidth(s) / 2.0), (float) (Y.applyAsDouble(q.y) + 4));
        }
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        for (BuildQuests.Image im : c.images) {
            boolean tab = im.key().contains(".title_"), banner = im.key().endsWith(".banner");
            if (!tab && !banner) continue;
            Rectangle2D r = new Rectangle2D.Double(X.applyAsDouble(im.x() - im.w() / 2), Y.applyAsDouble(im.y() - im.h() / 2), im.w() * PX, im.h() * PX);
            g.setColor(new Color(0x10151C));
            if (tab) g.fill(r);
            g.setColor(new Color(0xF0A060));
            g.draw(r);
            String label = banner ? "BANNER" : im.key().substring(im.key().indexOf(".title_") + 7);
            for (Labels.Label l : BuildQuests.LABELS) if (im.texture().endsWith(l.name() + ".png")) label = l.text();
            g.drawString(label.toUpperCase(), (float) r.getX() + 4, (float) (r.getCenterY() + 5));
        }
        g.dispose();
        ImageIO.write(img, "png", file.toFile());
    }
}

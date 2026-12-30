import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * QA for the suit-upgrade armour (docs/suit-armor-spec.md). For each set it renders the two armour
 * layers flat, as worn (front, right side, back), next to the set's concept art, and runs the
 * spec's automatic checks. Prints PASS/FAIL per check; exits 1 if any check fails.
 *
 *   java tools/textures/ArmorSheet.java [textures dir] [concept dir] [out png]
 *   defaults: mod/src/main/resources/assets/allclear/textures  docs/img/suit-upgrades  build/armor-sheet.png
 */
public class ArmorSheet {
    static final String[] SETS = {"cradlium", "vigilite", "hexium"};
    static final String[] CONCEPTS = {"02-cradlium.png", "03-vigilite.png", "04-hexium.png"};
    /** Band colours per set (spec section 4): a band row passes when at least half its pixels are one of these. */
    static final int[][] BAND = {
            {0x7A2608, 0xB8400C, 0xE85E14, 0xFF7A1A, 0xFFA347, 0xFFCF7A, 0xFFF1CC},
            {0xB8FF9A, 0x74B868},
            {0x00F5FF, 0xE0FFFF, 0x007DDF}};
    static final int SCALE = 14;
    static int failures = 0;

    public static void main(String[] args) throws Exception {
        File tex = new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear/textures");
        File concepts = new File(args.length > 1 ? args[1] : "docs/img/suit-upgrades");
        File out = new File(args.length > 2 ? args[2] : "build/armor-sheet.png");

        int rowH = 32 * SCALE + 40, conceptW = rowH * 16 / 9;
        int viewsW = (16 + 8 + 16) * SCALE + 4 * 30;
        BufferedImage sheet = new BufferedImage(viewsW + conceptW + 30, rowH * SETS.length + 20, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(new Color(0x5A5A5E));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());

        for (int s = 0; s < SETS.length; s++) {
            String set = SETS[s];
            BufferedImage l1 = read(new File(tex, "models/armor/" + set + "_layer_1.png"), set + " layer 1");
            BufferedImage l2 = read(new File(tex, "models/armor/" + set + "_layer_2.png"), set + " layer 2");
            if (l1 == null || l2 == null) continue;
            check(set, l1, l2, BAND[s]);
            int y0 = 20 + s * rowH;
            g.setColor(Color.WHITE);
            g.drawString(set + ": front, right side, back  |  concept", 30, y0 - 4);
            int x = 30;
            g.drawImage(front(l1, l2), x, y0, 16 * SCALE, 32 * SCALE, null);
            x += 16 * SCALE + 30;
            g.drawImage(side(l1, l2), x, y0, 8 * SCALE, 32 * SCALE, null);
            x += 8 * SCALE + 30;
            g.drawImage(back(l1, l2), x, y0, 16 * SCALE, 32 * SCALE, null);
            File c = new File(concepts, CONCEPTS[s]);
            if (c.exists()) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(ImageIO.read(c), viewsW, y0, conceptW, rowH - 40, null);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            }
        }
        out.getParentFile().mkdirs();
        ImageIO.write(sheet, "png", out);
        System.out.println("Sheet: " + out.getPath());
        System.out.println(failures == 0 ? "ALL CHECKS PASS" : failures + " CHECK(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    static BufferedImage read(File f, String what) throws Exception {
        if (!f.exists()) { fail(what + ": missing " + f.getPath()); return null; }
        return ImageIO.read(f);
    }

    // ------------------------------------------------------------------ flat views (skin pixel units)
    // Armour arms and legs use one box each; the left limb is the right limb mirrored.

    static BufferedImage front(BufferedImage l1, BufferedImage l2) {
        BufferedImage v = new BufferedImage(16, 32, BufferedImage.TYPE_INT_ARGB);
        for (BufferedImage l : new BufferedImage[] {l2, l1}) {        // leggings under, then helmet/chest/boots
            blit(l, v, 4, 20, 4, 20, 4, 12, false);    // right leg front (viewer's left)
            blit(l, v, 4, 20, 8, 20, 4, 12, true);     // left leg = mirror
            blit(l, v, 20, 20, 4, 8, 8, 12, false);    // body front
            if (l == l1) {
                blit(l, v, 44, 20, 0, 8, 4, 12, false);  // right arm front
                blit(l, v, 44, 20, 12, 8, 4, 12, true);  // left arm = mirror
                blit(l, v, 8, 8, 4, 0, 8, 8, false);     // helmet front
            }
        }
        return v;
    }

    static BufferedImage side(BufferedImage l1, BufferedImage l2) {
        BufferedImage v = new BufferedImage(8, 32, BufferedImage.TYPE_INT_ARGB);
        for (BufferedImage l : new BufferedImage[] {l2, l1}) {
            blit(l, v, 0, 20, 2, 20, 4, 12, false);    // leg outer side
            blit(l, v, 16, 20, 2, 8, 4, 12, false);    // body side
            if (l == l1) {
                blit(l, v, 40, 20, 2, 8, 4, 12, false);  // arm outer side (in front of the body)
                blit(l, v, 0, 8, 0, 0, 8, 8, false);     // helmet side
            }
        }
        return v;
    }

    static BufferedImage back(BufferedImage l1, BufferedImage l2) {
        BufferedImage v = new BufferedImage(16, 32, BufferedImage.TYPE_INT_ARGB);
        for (BufferedImage l : new BufferedImage[] {l2, l1}) {
            blit(l, v, 12, 20, 8, 20, 4, 12, false);   // right leg back (viewer's right)
            blit(l, v, 12, 20, 4, 20, 4, 12, true);
            blit(l, v, 32, 20, 4, 8, 8, 12, false);    // body back
            if (l == l1) {
                blit(l, v, 52, 20, 12, 8, 4, 12, false);
                blit(l, v, 52, 20, 0, 8, 4, 12, true);
                blit(l, v, 24, 8, 4, 0, 8, 8, false);    // helmet back
            }
        }
        return v;
    }

    static void blit(BufferedImage src, BufferedImage dst, int sx, int sy, int dx, int dy, int w, int h, boolean mirror) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = src.getRGB(sx + (mirror ? w - 1 - x : x), sy + y);
            if ((c >>> 24) != 0) dst.setRGB(dx + x, dy + y, c);
        }
    }

    // ------------------------------------------------------------------ automatic checks (spec section 7)

    static void check(String set, BufferedImage l1, BufferedImage l2, int[] band) {
        size(set + " layer 1", l1);
        size(set + " layer 2", l2);
        if (l1.getWidth() != 128 || l2.getWidth() != 128) return;
        alpha(set + " layer 1", l1);
        alpha(set + " layer 2", l2);
        bounds(set + " layer 1", l1, false);
        bounds(set + " layer 2", l2, true);
        // every outward face the player sees must be fully painted
        full(set + " helmet front", l1, 8, 8, 8, 8);
        full(set + " helmet sides/back", l1, 0, 8, 32, 8);
        full(set + " chest front", l1, 20, 20, 8, 12);
        full(set + " chest back", l1, 32, 20, 8, 12);
        full(set + " arm faces", l1, 40, 20, 16, 12);
        full(set + " boots (rows 9-11)", l1, 0, 29, 16, 3);
        full(set + " leggings legs (rows 0-8)", l2, 0, 20, 16, 9);
        full(set + " leggings waist (rows 8-11)", l2, 20, 28, 8, 4);
        // the suit's bands stay where they are on the skin, in the set's band colour
        int minHit = set.equals("vigilite") ? 0 : 2;   // Vigilite's glow runs on facet edges, not band rows (review r10)
        bandRow(set + " shoulder band (arm row 1)", l1, 44, 21, 4, band, minHit);
        bandRow(set + " forearm band (arm row 6)", l1, 44, 26, 4, band, minHit);
        bandRow(set + " knee band (leg row 5)", l2, 4, 25, 4, band, minHit);
        bandRow(set + " boot trim (leg row 9)", l1, 4, 29, 4, band, minHit);
        colours(set + " layer 1", l1);
        brightness(set, l1);
        colours(set + " layer 2", l2);
    }

    static void size(String what, BufferedImage img) {
        if (img.getWidth() == 128 && img.getHeight() == 64) pass(what + " is 128x64");
        else fail(what + " is " + img.getWidth() + "x" + img.getHeight() + ", must be 128x64 (vanilla layout top-left, 3D parts in the rest)");
    }

    static void alpha(String what, BufferedImage img) {
        int bad = 0;
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) { int a = img.getRGB(x, y) >>> 24; if (a != 0 && a != 255) bad++; }
        if (bad == 0) pass(what + " alpha is 0 or 255");
        else fail(what + ": " + bad + " semi-transparent pixels");
    }

    /** Layer 1 may paint head, body, arm and leg boxes; layer 2 only body and legs. Nothing in the hat box. */
    static void bounds(String what, BufferedImage img, boolean leggings) {
        int bad = 0;
        for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) {
            if ((img.getRGB(x, y) >>> 24) == 0) continue;
            boolean head = y < 16 && x < 32, body = y >= 16 && x >= 16 && x < 40, arm = y >= 16 && x >= 40 && x < 56, leg = y >= 16 && x < 16;
            boolean ok = leggings ? (body || leg) : (head || body || arm || leg);
            if (!ok) bad++;
        }
        if (bad == 0) pass(what + " paints only its UV boxes");
        else fail(what + ": " + bad + " pixels outside its UV boxes");
    }

    static void full(String what, BufferedImage img, int x0, int y0, int w, int h) {
        int empty = 0;
        for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) if ((img.getRGB(x, y) >>> 24) == 0) empty++;
        if (empty == 0) pass(what + " fully painted");
        else fail(what + ": " + empty + " empty pixels");
    }

    static void bandRow(String what, BufferedImage img, int x0, int y, int w, int[] band, int minHit) {
        int hit = 0;
        for (int x = x0; x < x0 + w; x++) {
            int c = img.getRGB(x, y) & 0xFFFFFF;
            for (int b : band) if (c == b) { hit++; break; }
        }
        if (hit >= minHit) pass(what + " in band colour (" + hit + "/" + w + ")");
        else fail(what + ": only " + hit + "/" + w + " pixels in the band colours");
    }

    /** Hard pixel art: at most 32 distinct colours per layer, 3D parts included. */
    static void colours(String what, BufferedImage img) {
        List<Integer> seen = new ArrayList<>();
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
            int c = img.getRGB(x, y);
            if ((c >>> 24) != 0 && !seen.contains(c)) seen.add(c);
        }
        if (seen.size() <= 32) pass(what + " uses " + seen.size() + " colours");
        else fail(what + " uses " + seen.size() + " colours (max 32)");
    }

    /**
     * Colour targets (docs/armor-brightness-plan.md section 2), measured on the vanilla layout of layer 1.
     * Plates are the coloured pixels (saturation 0.3 or more, so the suit cream is left out); Hexium's plates are its white pixels.
     * Hot = brightness over 0.9 and saturation over 0.3, or near-white for Hexium.
     */
    static void brightness(String set, BufferedImage img) {
        double s = 0, v = 0; int plates = 0, hot = 0, all = 0;
        boolean hex = set.equals("hexium");
        for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) {
            int c = img.getRGB(x, y);
            if ((c >>> 24) == 0) continue;
            all++;
            float[] hsv = Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, null);
            boolean plate = hex ? (hsv[1] < 0.15f && hsv[2] > 0.6f) : hsv[1] >= 0.3f;   // the warm suit cream sits near 0.2
            if (plate) { plates++; s += hsv[1]; v += hsv[2]; }
            if (hsv[2] > 0.9f && (hsv[1] > 0.3f || (hex && hsv[2] > 0.97f))) hot++;
        }
        double sat = s / Math.max(1, plates), val = v / Math.max(1, plates), hotPct = 100.0 * hot / Math.max(1, all);
        double[] t = switch (set) { case "cradlium" -> new double[] {0.75, 0.80, 12};   /* the survey suit: mostly white, orange only on the bands (2026-12-02) */ case "vigilite" -> new double[] {0.40, 0.55, 0};   /* pastel green, softer on purpose (2026-12-30) */ default -> new double[] {0, 0.85, 10}; };
        String m = String.format("%s plates: saturation %.2f (target %.2f), brightness %.2f (target %.2f), hot pixels %.0f%% (target %.0f%%)",
                set, sat, t[0], val, t[1], hotPct, t[2]);
        if (sat >= t[0] && val >= t[1] && hotPct >= t[2]) pass(m); else fail(m);
    }

    static void pass(String m) { System.out.println("PASS  " + m); }
    static void fail(String m) { System.out.println("FAIL  " + m); failures++; }
}

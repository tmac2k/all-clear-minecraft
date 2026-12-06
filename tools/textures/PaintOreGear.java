import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.function.BiPredicate;
import javax.imageio.ImageIO;

/**
 * Paints the three ore gear sets (docs/gear-sets.md): item icons, worn armour layers, the two new ingots
 * and their refining items, and the three ores in a traditional ore-spot style. Palettes from the
 * design pass. Shapes are built from simple geometry, then outlined and lit from the upper left.
 *
 *   java -cp mod/build/classes/java/main tools/textures/PaintOreGear.java mod/src/main/resources/assets/allclear/textures
 *   (compile the mod first: the armour reads its 3D parts from com.tmac2k.allclear.armor.SuitParts)
 */
public class PaintOreGear {
    /** outline, shadow, mid, light, highlight, accent, handle dark, handle light, visor, undersuit */
    record Pal(String name, int o, int s, int m, int l, int h, int a, int hd, int hl, int visor, int under) {}

    static final Pal CRADLE = new Pal("cradlium", 0xFF3A1206, 0xFFB8400C, 0xFFFF7A1A, 0xFFFFA347, 0xFFFFCF7A, 0xFF51433A,   // molten orange (back from cobalt, 2026-12-02)
            0xFF2B2523, 0xFF51433A, 0xFF1A1210, 0xFF3A302B);
    static final Pal VIGIL = new Pal("vigilite", 0xFF252E03, 0xFF779508, 0xFFA9D40A, 0xFFC6F510, 0xFFEEFF65, 0xFF82918A,   // caustic chartreuse
            0xFF2F3532, 0xFF5E6A64, 0xFFD4FF00, 0xFF1F2A24);
    static final Pal SOVEREIGN = new Pal("hexium", 0xFF202D38, 0xFF718B9C, 0xFFCDD8DF, 0xFFF2F2EE, 0xFF9FD3FF, 0xFF3A86C8,
            0xFF1B2026, 0xFF454B51, 0xFF3A86C8, 0xFF141618);

    static File root;

    public static void main(String[] args) throws IOException {
        root = new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear/textures");
        for (Pal p : new Pal[] {CRADLE, VIGIL, SOVEREIGN}) {
            save("item/" + p.name + "_sword", sword(p));
            save("item/" + p.name + "_pickaxe", pickaxe(p));
            save("item/" + p.name + "_axe", axe(p));
            save("item/" + p.name + "_shovel", shovel(p));
            save("item/" + p.name + "_helmet", suitIcon(p, ICON_HELMET));
            save("item/" + p.name + "_chestplate", suitIcon(p, ICON_CHEST));
            save("item/" + p.name + "_leggings", suitIcon(p, ICON_LEGS));
            save("item/" + p.name + "_boots", suitIcon(p, ICON_BOOTS));
            save("models/armor/" + p.name + "_layer_1", suitLayer(p, false));
            save("models/armor/" + p.name + "_layer_2", suitLayer(p, true));
            save("models/armor/" + p.name + "_layer_1_glow", glowMask(p, ImageIO.read(new File(root, "models/armor/" + p.name + "_layer_1.png"))));
            save("models/armor/" + p.name + "_layer_2_glow", glowMask(p, ImageIO.read(new File(root, "models/armor/" + p.name + "_layer_2.png"))));
        }
        save("item/vigilite_ingot", icon(VIGIL, INGOT));
        save("item/hexium_ingot", icon(SOVEREIGN, INGOT));
        save("item/unrefined_vigilite", icon(VIGIL, LUMP));
        save("item/hexium_lattice", icon(SOVEREIGN, LATTICE));
        save("block/cradlite_veins", ore(CRADLE, CRADLITE_SPOTS));
        save("block/vigilite_veins", ore(VIGIL, VIGILITE_SPOTS));
        save("block/hexium_veins", ore(SOVEREIGN, HEXIUM_SPOTS));
        System.out.println("Painted ore gear into " + root);
    }

    static void save(String path, BufferedImage img) throws IOException {
        File out = new File(root, path + ".png");
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
    }

    // ------------------------------------------------------------------ shading

    /**
     * Fills a mask with the mid colour, outlines its edge, then lights it from the upper left: a pixel
     * whose upper or left neighbour is outside gets the light colour, lower or right gets the shadow.
     */
    static void shade(int[][] px, boolean[][] mask, Pal p) {
        int n = mask.length;
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            if (!mask[y][x]) continue;
            boolean up = in(mask, x, y - 1), dn = in(mask, x, y + 1), lf = in(mask, x - 1, y), rt = in(mask, x + 1, y);
            if (!up || !dn || !lf || !rt) px[y][x] = p.o;
            else if (!in(mask, x - 1, y - 1) || !in(mask, x, y - 2) || !in(mask, x - 2, y)) px[y][x] = p.l;
            else if (!in(mask, x + 1, y + 1) || !in(mask, x, y + 2) || !in(mask, x + 2, y)) px[y][x] = p.s;
            else px[y][x] = p.m;
        }
    }

    static boolean in(boolean[][] m, int x, int y) {
        return y >= 0 && y < m.length && x >= 0 && x < m[0].length && m[y][x];
    }

    static boolean[][] mask(BiPredicate<Integer, Integer> f) {
        boolean[][] m = new boolean[16][16];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) m[y][x] = f.test(x, y);
        return m;
    }

    static BufferedImage image(int[][] px) {
        BufferedImage img = new BufferedImage(px[0].length, px.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < px.length; y++) for (int x = 0; x < px[0].length; x++) img.setRGB(x, y, px[y][x]);
        return img;
    }

    /** A one-pixel diagonal handle from (x0,y0) up to (x1,y1), dark on its lower-right side. */
    static void handle(int[][] px, Pal p, int x0, int y0, int len) {
        for (int i = 0; i < len; i++) {
            int x = x0 + i, y = y0 - i;
            px[y][x] = p.hl;
            if (x + 1 < 16) px[y][x + 1] = p.hd;
            if (y + 1 < 16 && px[y + 1][x] == 0) px[y + 1][x] = p.hd;
        }
    }

    /** Set-specific detail on a tool head: Cradle hot spots, Vigil facets, Sovereign circuit dots. */
    static void detail(int[][] px, boolean[][] head, Pal p) {
        int k = 0;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (!head[y][x] || px[y][x] == p.o) continue;
            k++;
            if (p == CRADLE && px[y][x] == p.l && k % 5 == 0) px[y][x] = p.h;
            if (p == VIGIL) {
                if (px[y][x] == p.m && (x + 2 * y) % 5 == 0) px[y][x] = p.s;       // facet seams
                else if (px[y][x] == p.l && k % 4 == 0) px[y][x] = p.h;            // pale glints
            }
            if (p == SOVEREIGN && px[y][x] == p.m && (x + y) % 2 == 0 && k % 3 != 0) px[y][x] = p.a;  // broken circuit
        }
    }

    /** The collar: the handle pixels just under the head take the set's collar colour. */
    static void collar(int[][] px, Pal p, int x, int y) {
        int c = p == CRADLE ? p.m : p == VIGIL ? p.h : p.a;
        px[y][x] = c;
        if (x + 1 < 16) px[y][x + 1] = p.o;
    }

    static void overlay(int[][] px, int[][] top) {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (top[y][x] != 0) px[y][x] = top[y][x];
    }

    // ------------------------------------------------------------------ tools

    static BufferedImage sword(Pal p) {
        int[][] px = new int[16][16];
        handle(px, p, 1, 14, 3);
        px[15][0] = p.o; px[15][1] = p.o; px[14][0] = p.o;                     // pommel
        boolean[][] blade = mask((x, y) -> x + y >= 13 && x + y <= 17 && x >= 5 && x - y >= -4 && x - y <= 14 && !(x == 15 && y <= 1) && !(x == 14 && y == 0));
        int[][] b = new int[16][16];
        shade(b, blade, p);
        // the blade's spine: light on the upper-left line, shadow on the lower-right line
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (blade[y][x] && b[y][x] != p.o) b[y][x] = (x + y == 14) ? p.l : (x + y == 15) ? p.m : p.s;
        detail(b, blade, p);
        overlay(px, b);
        boolean[][] guard = mask((x, y) -> (x - y == -5 || x - y == -6) && x >= 1 && x <= 7 && y >= 6 && y <= 13);
        int[][] g = new int[16][16];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (guard[y][x]) g[y][x] = (x - y == -5) ? (p == SOVEREIGN ? p.a : p.s) : p.o;
        overlay(px, g);
        return image(px);
    }

    static BufferedImage pickaxe(Pal p) {
        int[][] px = new int[16][16];
        handle(px, p, 1, 14, 10);
        // the head: a band of a circle centred low-left, from the top edge round to the right edge
        boolean[][] head = mask((x, y) -> {
            double d = Math.hypot(x - 3.5, y - 12.5);
            return d >= 8.6 && d <= 12.4 && y <= 13 && x >= 3 && y >= 1 && x <= 14;
        });
        int[][] h = new int[16][16];
        shade(h, head, p);
        detail(h, head, p);
        overlay(px, h);
        collar(px, p, 9, 6);
        return image(px);
    }

    static BufferedImage axe(Pal p) {
        int[][] px = new int[16][16];
        handle(px, p, 1, 14, 12);
        // the bit: on the upper-left side of the handle, widening to a cutting edge
        boolean[][] head = mask((x, y) -> AXE_HEAD[y].charAt(x) == '#');
        int[][] h = new int[16][16];
        shade(h, head, p);
        // the cutting edge (the side furthest from the handle) is the brightest
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
            if (head[y][x] && h[y][x] != p.o && !in(head, x - 2, y) && x <= 5) h[y][x] = p.h;
        detail(h, head, p);
        overlay(px, h);
        collar(px, p, 8, 7);
        return image(px);
    }

    static final String[] AXE_HEAD = {
            "................",
            ".......####.....",
            ".....#######....",
            "....########....",
            "...#########....",
            "...########.....",
            "....######......",
            ".....###........",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................"};

    static BufferedImage shovel(Pal p) {
        int[][] px = new int[16][16];
        handle(px, p, 1, 14, 8);
        boolean[][] head = mask((x, y) -> {
            int u = x - y, v = x + y;
            return Math.abs(v - 15) <= 4 && u >= 3 && u <= 12 && !(u == 12 && Math.abs(v - 15) >= 2) && !(u == 11 && Math.abs(v - 15) >= 4) && !(u == 3 && Math.abs(v - 15) >= 3);
        });
        int[][] h = new int[16][16];
        shade(h, head, p);
        detail(h, head, p);
        overlay(px, h);
        collar(px, p, 7, 8);
        return image(px);
    }

    // ------------------------------------------------------------------ armour icons and ingots (masks)
    // '#' metal, 'v' visor or set accent, 'u' undersuit (dark), '.' empty

    static final String[] INGOT = {
            "................",
            "................",
            "................",
            "................",
            "................",
            "......######....",
            ".....########...",
            "....#####v###...",
            "...####vv###....",
            "...#########....",
            "....#######.....",
            "................",
            "................",
            "................",
            "................",
            "................"};
    static final String[] LUMP = {
            "................",
            "................",
            "................",
            "........##......",
            "......#####.....",
            "....########....",
            "...####v#####...",
            "...###vv######..",
            "..#############.",
            "..####v######...",
            "...#########....",
            "....######......",
            "................",
            "................",
            "................",
            "................"};
    static final String[] LATTICE = {
            "................",
            "................",
            "......####......",
            ".....######.....",
            "....##v##v##....",
            "...###v##v###...",
            "...#vvvvvvvv#...",
            "...###v##v###...",
            "...###v##v###...",
            "...#vvvvvvvv#...",
            "...###v##v###...",
            "....##v##v##....",
            ".....######.....",
            "......####......",
            "................",
            "................"};

    static BufferedImage icon(Pal p, String[] rows) {
        boolean[][] m = mask((x, y) -> rows[y].charAt(x) == '#' || rows[y].charAt(x) == 'v');
        int[][] px = new int[16][16];
        shade(px, m, p);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char c = rows[y].charAt(x);
            if (c == 'v') px[y][x] = p == CRADLE ? p.h : p == VIGIL ? p.h : p.a;
            if (c == 'u') px[y][x] = p.under;
        }
        if (rows != INGOT && rows != LUMP && rows != LATTICE) detail(px, m, p);
        return image(px);
    }

    // ------------------------------------------------------------------ suit-upgrade armour (docs/suit-armor-spec.md)
    // Worn layers are 128x64: the vanilla 64x32 shell layout top-left (the survey suit's landmarks, re-painted
    // in the set's materials) and the 3D parts from SuitParts packed into the rest.

    static final int SUIT_W = 0xFFEFE6D2, SUIT_S = 0xFFD6CBB4, SUIT_O = 0xFF9A8F7A, RUST_A = 0xFFC9A27E, RUST_B = 0xFF9C6B45;
    static final int GREY = 0xFF4A4C50, GREY_D = 0xFF2E3034, PANEL_M = 0xFF5F6368, PANEL_D = 0xFF3C3F43;
    static final int AMBER = 0xFFFFB347, AMBER_L = 0xFFFFE08A, PATCH = 0xFFE8742A;

    /** Material roles on the shell. */
    static final char WHITE = 'w', PLATE = 'p', CRYSTAL = 'c', BAND = 'b', SEAL = 'g', DARK = 'k', UNDER = 'u',
            PANEL = 'n', LIGHT = 'l', VISOR = 'v', SLIT = 'x', ORANGE = 'o', RIM = 'r';

    /** A role's colour at a tone: 0 mid, 1 light (upper-left edge), 2 shadow (lower-right edge), 3 outline. */
    static int tone(Pal p, char role, int t) {
        switch (role) {
            case WHITE: return t == 1 ? 0xFFF8F2E4 : t == 2 ? SUIT_S : t == 3 ? SUIT_O : SUIT_W;
            case PLATE:   // Cradlium: burnt orange (round 1 review: the first orange read as cartoon yellow)
                if (p == CRADLE) return t == 1 ? 0xFFCB6C2C : t == 2 ? 0xFF763411 : t == 3 ? 0xFF3A2216 : t == 5 ? 0xFF683014 : t == 6 ? 0xFF8A4018 : 0xFFAE521B;
                if (p == VIGIL) return tone(p, CRYSTAL, t);
                return t == 1 ? 0xFFFFFFFF : t == 2 ? 0xFFCDD8DF : t == 3 ? 0xFF6E8496 : t == 7 ? 0xFFE3E9ED : 0xFFF2F2EE;
            case CRYSTAL: // Vigilite: olive to moss, with a darker facet half and a highlight
                return t == 1 ? 0xFF688A47 : t == 2 ? 0xFF2E3F20 : t == 3 ? 0xFF1A2412 : t == 4 ? 0xFF8FB061 : t == 5 ? 0xFF42592B : 0xFF4F6B34;
            case BAND:
                if (p == CRADLE) return t == 1 ? RAMP_METAL[5] : t == 2 || t == 3 ? RAMP_METAL[2] : RAMP_METAL[4];   // the suit's orange bands
                if (p == VIGIL) return t == 1 || t == 0 ? 0xFFD4FF00 : 0xFF8CB500;
                return t == 1 ? 0xFFE0FFFF : t == 0 ? 0xFF00F5FF : 0xFF007DDF;
            case SEAL: return t == 1 ? 0xFF5E6064 : t == 2 || t == 3 ? GREY_D : GREY;
            case DARK: return t == 1 ? 0xFF3A3F44 : (p == CRADLE ? 0xFF2A2C30 : p == VIGIL ? 0xFF2F3532 : 0xFF1B2026);   // Cradlium: the suit's dark grey gloves and boots
            case UNDER: return p == SOVEREIGN ? (t == 1 ? 0xFF395975 : 0xFF2A4058) : (t == 1 ? 0xFF26292E : 0xFF1A1C20);   // Hexium: slate seams, not black bands
            case PANEL: return t == 1 ? 0xFF74787D : t == 2 || t == 3 ? PANEL_D : PANEL_M;
            case LIGHT: return p == SOVEREIGN ? (t == 1 ? 0xFFE0FFFF : 0xFF5FD8E0) : (t == 1 ? 0xFFFFE85C : 0xFFFFB000);
            case VISOR: return glass(p, t);
            case SLIT: return t == 1 ? 0xFF5A2A14 : 0xFF2A1408;   // unused since Cradlium became the survey suit
            case ORANGE: return PATCH;
            case RIM: return p == CRADLE ? RAMP_METAL[4] : p == VIGIL ? 0xFF2F3532 : 0xFF1B2026;   // Cradlium: the visor's orange rim
            default: return 0;
        }
    }

    /** Roles painted with the per-pixel material surface. */
    static boolean lit(char r) { return r == WHITE || r == PLATE || r == CRYSTAL || r == RIDGE; }
    /** A ridge line on a plate (the chest chevrons): the material's brightest tone. */
    static final char RIDGE = 'h';

    static boolean partMode = false;
    /** Plain bevelled plate, no rivets, glint or rust (helmet face plates, where marks read as a face). */
    static boolean plainPart = false;
    /** Leg plates: no sparkles (left and right legs side by side make pairs that read as eyes). */
    static boolean legPart = false;
    static final String[] HEX_TILE = {"..LL..", ".L..L.", "L....L", "L....L", ".L..L.", "..LL.."};

    // Hand-drawn pass (after review r6): few colours in deliberate shapes, the way ATM10's armour is drawn.
    // Each material is a 6-tone hue-shifted ramp: 0 outline, 1 dark, 2 shade, 3 body, 4 light, 5 bright,
    // plus one highlight stroke colour. Plates are drawn, not noised: a bevelled edge, a diagonal highlight
    // stroke and a bright core, then the set's mark (rivets and edge rust, crystal shards, a hex cell).
    static final int[] RAMP_METAL = {0xFF3A1206, 0xFF7A2608, 0xFFB8400C, 0xFFE85E14, 0xFFFF7A1A, 0xFFFFA347, 0xFFFFCF7A};   // the suit's orange, brightened (2026-12-02)
    static final int METAL_STROKE = 0xFFFFF1CC, RUST_DARK = 0xFF7A2608, RUST_MID = 0xFFB8400C;   // sparkle; forge pits
    /** Cradlium's visor crack (a pale line on the dark glass, as in the key art) and rust stains on the white. */
    static final int VISOR_GLINT = 0xFFFFE0A0,
            STAIN = 0xFFD8B48A, STAIN_DARK = 0xFFA8683A;
    static final int[] RAMP_CRYSTAL = {0xFF252E03, 0xFF495C04, 0xFF779508, 0xFFA9D40A, 0xFFC6F510, 0xFFDEFF24, 0xFFEEFF65};   // Caustic Chartreuse
    static final int CRYSTAL_GLINT = 0xFFFAFFD9, VIGIL_GLOW = 0xFFD4FF00, HEX_GLOW = 0xFF00F5FF, HEX_SPARKLE = 0xFFE0FFFF;
    static final int[] RAMP_HEX = {0xFF172B40, 0xFF395975, 0xFF739BB9, 0xFFADCADD, 0xFFD5E9F5, 0xFFEDF8FF, 0xFFFFFFFF};
    static final int SUIT_BODY = 0xFFF5E8CC, SUIT_SHADE = 0xFFE4D6B8, SUIT_LIGHT = 0xFFFFF5DF, SUIT_SEAM = 0xFFBAA78A;

    /**
     * Visor glass: shaded dark glass, as in the key art (2026-12-02), tinted per set. Tones: 0 the dark body,
     * 1 the top row (a faint sky reflection), 2 the bottom row (the set's colour reflected low in the glass),
     * 3 a pale diagonal reflection streak, 4 Cradlium's crack. None of it glows.
     */
    static int glass(Pal p, int t) {
        int[] g = p == CRADLE ? new int[] {0xFF15100D, 0xFF2E2622, 0xFF5C2C12, 0xFF6A5A4E, VISOR_GLINT}
                : p == VIGIL ? new int[] {0xFF0D120B, 0xFF262E22, 0xFF3A4E0C, 0xFF5E6A52, CRYSTAL_GLINT}
                : new int[] {0xFF0B1117, 0xFF26323E, 0xFF0F4558, 0xFF56687A, HEX_SPARKLE};
        return g[Math.max(0, Math.min(4, t))];
    }

    static int[] mainRamp(Pal p) { return p == CRADLE ? RAMP_METAL : p == VIGIL ? RAMP_CRYSTAL : RAMP_HEX; }

    /** The face's resting tone: lit top, body front and left, a step darker right and back, shaded bottom. */
    static int faceTone(String face) {
        return switch (face) { case "top" -> 5; case "bottom" -> 2; case "right", "back" -> 3; default -> 4; };   // bodies sit in the bright half
    }

    /**
     * One pixel of a drawn plate. (x,y) are face coordinates; w,h the face size; up/dn/lf/rt say whether
     * the plate region ends on that side of the pixel (its bevel).
     */
    static int surface(Pal p, char c, String face, int x, int y, int w, int h,
                       boolean up, boolean dn, boolean lf, boolean rt, int run, int seed) {
        if (c == WHITE) {
            // the survey suit: flat cloth, a lit top edge, a shaded bottom edge, a seam across tall faces
            if (up && run >= 2) return SUIT_LIGHT;
            if (dn && run >= 2) return SUIT_SHADE;
            if (h >= 10 && y == h / 2 && !lf && !rt) return SUIT_SEAM;
            if (p == CRADLE && !face.equals("top") && !face.equals("bottom")) {
                // the survey suit's weathering: pale rust stains running down from a few spots, the odd darker pixel
                int k = Math.floorMod(x * 7 + (y / 3) * 11 + seed * 13, 31);           // short streaks, up to three rows tall
                if (k == 0 && !up && !dn) return (y % 3 == 1 && !plainPart) ? STAIN_DARK : STAIN;
            }
            return SUIT_BODY;
        }
        boolean crystal = c == CRYSTAL || (p == VIGIL && (c == PLATE || c == RIDGE));
        int[] rp = crystal ? RAMP_CRYSTAL : p == CRADLE ? RAMP_METAL : RAMP_HEX;
        if (c == RIDGE) return crystal ? CRYSTAL_GLINT : p == SOVEREIGN ? RAMP_HEX[4] : RAMP_METAL[6];   // Hexium's chevron in icy white, not glowing (it read as angry eyebrows at night)
        int t = faceTone(face);
        boolean big = w >= 4 && h >= 4, bevel = run >= 2 || h <= 2;
        // bevel: bright top edge, light left edge, dark bottom edge, shade right edge
        if (bevel && up) t = (p == CRADLE && !crystal) ? 5 : 6;      // the top edge is the hot tone (on cobalt the next one down, the palest blue is for highlights)
        else if (lf) t = Math.min(6, t + 1);
        if (bevel && dn) t = 2;
        else if (bevel && h >= 5 && y == 1 && !up) t = Math.min(6, t + 1);   // a second lit row on tall plates
        else if (rt && !up) t = Math.max(1, t - 1);
        boolean edge = up || dn || lf || rt;
        // sparkle: isolated near-white pixels, one at the top-left corner and (on wide plates) one more lower
        // down, never two at the same height (that reads as eyes) and never on the plain helmet plates
        if (!plainPart && !legPart && big && !face.equals("bottom") && ((x == 0 && y == 0) || (w >= 6 && y == 1 && x == (2 * w) / 3)))
            return crystal ? CRYSTAL_GLINT : p == CRADLE ? METAL_STROKE : HEX_SPARKLE;
        if (crystal && partMode && face.equals("top") && x == 0 && y == 0) return CRYSTAL_GLINT;
        if (crystal) {
            // shards: a dark diagonal splits the face; the upper-left shard a step lighter, one glint on it
            if (w >= 3 && h >= 3) {
                int d = x * h - (h - 1 - y) * w;              // which side of the top-right to bottom-left diagonal
                if (!edge && Math.abs(d) < Math.max(w, h) / 2 + 1) return (x + y) % 2 == 0 && c != PLATE && !legPart ? VIGIL_GLOW : rp[2];   // the facet edge glows in spots
                if (!edge) t = d < 0 ? Math.min(6, t + 1) : Math.max(3, t - 1);
                if (!edge && x == 1 && y == 1 + (w > 5 ? 1 : 0)) return CRYSTAL_GLINT;
            }
            return rp[t];
        }
        if (p == CRADLE) {
            if (big && !edge && !plainPart) {
                if (y == 1 && (x == 1 || x == w - 2) && w >= 6 && h >= 5) return RAMP_METAL[1];      // rivet (not on short plates, where a pair reads as eyes)
                if (y == h - 2 && w >= 6 && h >= 5 && (x == w - 2 || x == w - 3)) return x == w - 2 ? RUST_DARK : RUST_MID;   // rust at the edge
                if (x == y + 1 && x <= 3 && x < Math.min(w, h) - 1) return METAL_STROKE;          // short specular glint near the top-left
                if (Math.abs(2 * x - (w - 1)) <= 1 && Math.abs(2 * y - (h - 1)) <= 1) t = Math.min(6, t + 1);   // core
            }
            return rp[t];
        }
        // Hexium: a tessellated grid of small hex cells (review r7): 4x3 cells in 5x4 tiles, every other row of
        // tiles offset by 2, 1px slate seams, each cell lit on its top row and shaded on its bottom row, its
        // corners cut into the seam so the cells read as hexagons; the odd seam pixel glows cyan
        // Hexium: clean panel seams (a long seam every 5 rows and one down the middle) over a 2-tone icy
        // gradient; the small hex-cell grid read as dirt or a checkerboard (review r10)
        if (w >= 5 && h >= 5 && !plainPart && (!partMode || (w >= 6 && h >= 6))) {
            if (!edge && (y % 5 == 4 || x == w / 2)) return rp[3];
            if (!edge) return rp[y <= h / 2 ? 6 : 5];
        }
        if ((up || dn) && (lf || rt) && w >= 3 && h >= 3) return rp[1];                          // cut corner
        if (partMode && h >= 4 && y == h / 2 && !lf && !rt) return rp[2];                        // panel seam
        return rp[Math.min(6, t + 1)];
    }

    interface Shell { char at(String face, int x, int y, int w, int h); }

    /**
     * Paints one face from a role function. Materials go through {@link #surface}; Vigilite's glow lines get
     * a dark crystal halo above and below; visors get a top-to-bottom ramp and a glass glint.
     */
    static void paintFace(int[][] px, Pal p, String face, int x0, int y0, int w, int h, int rowFrom, int rowTo, Shell s, int seed) {
        char[][] r = new char[h][w];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) r[y][x] = s.at(face, x, y, w, h);
        for (int y = Math.max(0, rowFrom); y <= Math.min(h - 1, rowTo); y++) for (int x = 0; x < w; x++) {
            char c = r[y][x];
            if (c == 0) continue;
            if (lit(c)) {
                boolean up = y == 0 || (r[y - 1][x] != c && r[y - 1][x] != RIDGE), lf = x == 0 || r[y][x - 1] != c;
                boolean dn = y == h - 1 || r[y + 1][x] != c, rt = x == w - 1 || r[y][x + 1] != c;
                int run = 1;
                for (int k = y - 1; k >= 0 && r[k][x] == c; k--) run++;
                for (int k = y + 1; k < h && r[k][x] == c; k++) run++;
                if (p == VIGIL && c != WHITE && ((y > 0 && r[y - 1][x] == BAND) || (y < h - 1 && r[y + 1][x] == BAND))) {
                    px[y0 + y][x0 + x] = RAMP_CRYSTAL[2];                                   // dark halo round the glow
                    continue;
                }
                px[y0 + y][x0 + x] = surface(p, c, face, x, y, w, h, up, dn, lf, rt, run, seed);
                continue;
            }
            if (c == BAND && p == VIGIL) { px[y0 + y][x0 + x] = RAMP_CRYSTAL[2]; continue; }   // no band sparks: across two limbs they pair up and read as eyes; Vigilite's glow runs on facet edges
            int t = 0;
            if (c == VISOR) {
                boolean top = y == 0 || r[y - 1][x] != VISOR, bottom = y == h - 1 || r[y + 1][x] != VISOR;
                t = top ? 1 : bottom ? 2 : 0;
                int vy = y; while (vy > 0 && r[vy - 1][x] == VISOR) vy--;
                int vx = x; while (vx > 0 && r[y][vx - 1] == VISOR) vx--;
                if (w >= 6 && p != CRADLE && (x - vx) - (y - vy) == 1) t = 3;   // one pale reflection streak running down-right
                if (p == CRADLE && face.equals("front") && w == 8 && ((x == 5 && y == 3) || (x == 4 && y == 4) || (x == 6 && y == 2))) t = 4;   // the visor's one crack, as in the key art
            }
            px[y0 + y][x0 + x] = tone(p, c, t);
        }
    }

    /** A vanilla-layout box at (u,v), size w,h,d, painted face by face. Rows limit the side faces (and decide top/bottom). */
    static void paintBox(int[][] px, Pal p, int u, int v, int w, int h, int d, int rowFrom, int rowTo, Shell s, int seed) {
        if (rowFrom == 0) paintFace(px, p, "top", u + d, v, w, d, 0, d - 1, s, seed);
        if (rowTo == h - 1) paintFace(px, p, "bottom", u + d + w, v, w, d, 0, d - 1, s, seed + 1);
        paintFace(px, p, "right", u, v + d, d, h, rowFrom, rowTo, s, seed + 2);
        paintFace(px, p, "front", u + d, v + d, w, h, rowFrom, rowTo, s, seed + 3);
        paintFace(px, p, "left", u + d + w, v + d, d, h, rowFrom, rowTo, s, seed + 4);
        paintFace(px, p, "back", u + d + w + d, v + d, w, h, rowFrom, rowTo, s, seed + 5);
    }

    // ---- the shell, per spec section 5 (face rows: 0 is the top of the face)

    // ---- Cradlium: the survey suit as the key art shows it (2026-12-02). Scuffed white everywhere, orange at the
    // shoulders, collar, side panels, forearms, knees and ankles, grey belt and gloves, dark boots, and a boxy
    // helmet whose big amber visor sits in an orange rim.

    static char suitHelmet(String f, int x, int y) {
        if (f.equals("bottom")) return SEAL;                                         // grey neck ring
        if (!f.equals("front")) return WHITE;
        if (y >= 2 && y <= 5 && x >= 1 && x <= 6) return VISOR;
        if (y >= 1 && y <= 6) return RIM;
        return WHITE;
    }

    static char suitChest(String f, int x, int y) {
        if (f.equals("top")) return SEAL;
        if (f.equals("bottom")) return WHITE;
        boolean front = f.equals("front"), side = f.equals("right") || f.equals("left");
        if (y == 0) return SEAL;                                                     // neck seal
        if (y == 1) return side ? WHITE : BAND;                                      // orange collar
        if (y == 8) return front && (x == 3 || x == 4) ? PANEL : SEAL;               // grey belt and buckle
        if (side && (x == 1 || x == 2) && y <= 7) return PLATE;                      // orange side panels
        return WHITE;
    }

    static char suitArm(String f, int x, int y) {
        if (f.equals("top")) return PLATE;
        if (f.equals("bottom")) return DARK;
        if (y <= 2) return PLATE;                                                    // orange shoulder
        if (y == 6 || y == 7) return PLATE;                                          // orange forearm band
        if (y >= 10) return y == 11 ? DARK : SEAL;                                   // grey gloves
        return WHITE;
    }

    static char suitLeg(String f, int x, int y) {
        if (f.equals("top")) return WHITE;
        if (f.equals("bottom")) return DARK;
        if (y == 5) return PLATE;                                                    // orange knee band
        if (y == 9) return PLATE;                                                    // orange ankle band
        if (y >= 10) return DARK;                                                    // dark boots
        return WHITE;
    }

    static char suitWaist(String f, int x, int y) {
        if (f.equals("top")) return 0;
        if (f.equals("bottom")) return WHITE;
        if (y == 8) return f.equals("front") && (x == 3 || x == 4) ? PANEL : SEAL;
        return WHITE;
    }

    static char helmet(Pal p, String f, int x, int y, int w, int h) {
        if (p == CRADLE) return suitHelmet(f, x, y);
        char shell = PLATE;   // Vigilite's plate is crystal; Hexium's shell gets the drawn hex cells   // Hexium's shell is plate, so it gets the honeycomb seams
        if (f.equals("bottom")) return (x == 0 || y == 0 || x == w - 1 || y == h - 1) ? SEAL : 0;
        if (f.equals("top")) return p == VIGIL ? CRYSTAL : shell;
        if (p == VIGIL && y <= 1) return CRYSTAL;                       // crystal over the crown
        switch (f) {
            case "front":
                if (y == 7) return (p != CRADLE && (x == 3 || x == 4)) ? DARK : shell;     // chin vent (not under the Cradlium face plate)
                if (p == CRADLE) {
                    if ((y == 2 || y == 3) && x >= 1 && x <= 6) return SLIT;   // a 2px glowing slit at eye level
                    if (y == 4 && x >= 1 && x <= 6) return BAND;   // lit lower lip
                    return shell;
                }
                if (p == SOVEREIGN) {
                    // one continuous cyan band at eye level, framed dark; the 3D brow and chin plates sit above and below
                    if (y >= 3 && y <= 4) return (x == 0 || x == 7) ? RIM : VISOR;   // a 2px band (a tall visor read as an Among Us crewmate)
                    if (y == 2 || y == 5) return RIM;
                    return shell;
                }
                // Vigilite: an angled 2px visor slit (wide top row, narrower bottom row) in a dark bevelled frame
                if ((y == 3 || y == 4) && x >= 1 && x <= 6) return VISOR;   // a clean 2px band (notches beside it read as eyes)
                if (y == 2 || y == 5) return RIM;   // full-width dark lines above and below frame it
                return shell;
            default:   // sides and back: plain shell (the comms pods and valve are 3D parts; flat ones read as holes)
                return shell;
        }
    }

    static char chest(Pal p, String f, int x, int y, int w, int h) {
        if (p == CRADLE) return suitChest(f, x, y);
        if (f.equals("top") || f.equals("bottom")) return f.equals("top") ? SEAL : (p == SOVEREIGN ? UNDER : WHITE);
        if (y == 0) return SEAL;                                       // neck seal
        if (y == 1) return (p == VIGIL && !(f.equals("front") || f.equals("back"))) ? WHITE : BAND;   // collar
        if (y == 8) {                                                  // belt
            if (f.equals("front") && (x == 3 || x == 4)) return p == SOVEREIGN ? SEAL : BAND;
            return p == SOVEREIGN ? UNDER : SEAL;
        }
        if (y >= 9) return p == SOVEREIGN ? (y == 9 ? UNDER : PLATE) : (p == CRADLE && f.equals("back") ? PLATE : (p == VIGIL && f.equals("back") && x >= 1 && x <= 6) ? CRYSTAL : WHITE);
        boolean front = f.equals("front"), side = f.equals("right") || f.equals("left");
        if (front && y >= 3 && y <= 5 && x >= 2 && x <= 4) return (x == 4 && y >= 3 && y <= 4) ? LIGHT : PANEL;   // chest unit, a 2px status strip (a single dot read as a winking eye)
        if (side) {
            if (x == 1 || x == 2) return p == SOVEREIGN ? UNDER : p == CRADLE ? PLATE : WHITE;          // side panels
            return WHITE;
        }
        switch (p.name) {
            case "cradlium": return (front && (x == 0 || x == 7 || y >= 6)) ? WHITE : PLATE;   // white suit below the breastplate
            case "vigilite": return front ? ((x <= 1 || x >= 5) ? CRYSTAL : WHITE) : (x >= 1 && x <= 6 ? CRYSTAL : WHITE);
            default: return PLATE;
        }
    }

    static char arm(Pal p, String f, int x, int y, int w, int h) {
        if (p == CRADLE) return suitArm(f, x, y);
        if (f.equals("top")) return p == VIGIL ? CRYSTAL : p == CRADLE ? PLATE : PLATE;
        if (f.equals("bottom")) return DARK;
        boolean outer = f.equals("right");
        if (outer && p != VIGIL && (y == 3 || y == 4) && (x == 1 || x == 2)) return ORANGE;   // a solid patch (a checker read as a racing flag)   // MARIAN patch
        if (y >= 10) return y == 11 ? DARK : (p == SOVEREIGN ? UNDER : GREY_ROLE(p));                       // gloves
        switch (p.name) {
            case "cradlium": return y == 4 ? BAND : PLATE;   // two cobalt plates, the suit's orange band in the elbow gap
            case "vigilite":
                if (y == 1 || y == 6 || y == 9) return BAND;
                return (y <= 3 || y == 7 || y == 8) ? CRYSTAL : WHITE;
            default:
                if (y == 1 || y == 6) return BAND;
                if (f.equals("left")) return UNDER;   // black undersuit on the inner arm
                return y == 5 ? UNDER : PLATE;   // two cyan lines; black undersuit at the elbow
        }
    }

    static char GREY_ROLE(Pal p) { return SEAL; }

    static char leg(Pal p, String f, int x, int y, int w, int h) {
        if (p == CRADLE) return suitLeg(f, x, y);
        if (f.equals("top")) return p == SOVEREIGN ? UNDER : WHITE;
        if (f.equals("bottom")) return DARK;
        boolean frontish = f.equals("front") || f.equals("right");
        if (y >= 9) return y == 9 ? BAND : y == 11 ? DARK : (p == SOVEREIGN ? PLATE : p == VIGIL ? CRYSTAL : SEAL);   // boots
        if (y == 5) return BAND;                                                         // knee band
        switch (p.name) {
            case "cradlium": return (y == 4 || !frontish) ? WHITE : PLATE;   // thigh and shin plates, white only in the knee gap
            case "vigilite": return (y == 0 || y == 4 || y == 8 || !frontish) ? WHITE : CRYSTAL;
            default:
                if (f.equals("left") || y == 0 || y == 6 || (f.equals("back") && y >= 5 && y <= 6)) return UNDER;   // inner leg, hip, behind the knee
                return PLATE;
        }
    }

    static char waist(Pal p, String f, int x, int y, int w, int h) {
        if (p == CRADLE) return suitWaist(f, x, y);
        if (f.equals("bottom")) return p == SOVEREIGN ? UNDER : WHITE;
        if (f.equals("top")) return 0;
        if (y == 8) return (f.equals("front") && (x == 3 || x == 4)) ? (p == SOVEREIGN ? SEAL : BAND) : (p == SOVEREIGN ? UNDER : SEAL);
        return p == SOVEREIGN ? PLATE : (p == CRADLE && f.equals("front") && y >= 10 ? PLATE : WHITE);
    }


    /**
     * The glow mask for a worn layer (rendered at full brightness by SuitGlowLayer): the layer's own pixels
     * where they are a glow colour (visors, glow lines, lights, sparkles), transparent everywhere else.
     */
    static BufferedImage glowMask(Pal p, BufferedImage layer) {
        java.util.Set<Integer> glow = new java.util.HashSet<>();   // chest lights don't glow: at night one lit bar under the visor read as a glaring eye
        // visors are dark glass and don't glow (2026-12-02); glow on lines and lights only: glowing sparkles in pairs read as eyes
        if (p == VIGIL) glow.addAll(java.util.List.of(VIGIL_GLOW, 0xFF8CB500));
        if (p == SOVEREIGN) glow.addAll(java.util.List.of(HEX_GLOW, 0xFF007DDF));
        BufferedImage out = new BufferedImage(layer.getWidth(), layer.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < layer.getHeight(); y++) for (int x = 0; x < layer.getWidth(); x++) {
            int c = layer.getRGB(x, y);
            if ((c >>> 24) != 0 && glow.contains(c)) out.setRGB(x, y, c);
        }
        return out;
    }

    static boolean d5(com.tmac2k.allclear.armor.SuitParts.Part part) { return part.d >= 5; }

    static BufferedImage suitLayer(Pal p, boolean inner) {
        int[][] px = new int[64][128];
        if (!inner) {
            plainPart = true;    // helmet shell: plain plates, no rivets or cells (marks on it read as faces)
            paintBox(px, p, 0, 0, 8, 8, 8, 0, 7, (f, x, y, w, h) -> helmet(p, f, x, y, w, h), 1);
            plainPart = false;
            paintBox(px, p, 16, 16, 8, 12, 4, 0, 11, (f, x, y, w, h) -> chest(p, f, x, y, w, h), 11);
            paintBox(px, p, 40, 16, 4, 12, 4, 0, 11, (f, x, y, w, h) -> arm(p, f, x, y, w, h), 21);
            legPart = true;
            paintBox(px, p, 0, 16, 4, 12, 4, 9, 11, (f, x, y, w, h) -> leg(p, f, x, y, w, h), 31);
            legPart = false;
        } else {
            paintBox(px, p, 16, 16, 8, 12, 4, 8, 11, (f, x, y, w, h) -> waist(p, f, x, y, w, h), 41);
            legPart = true;
            paintBox(px, p, 0, 16, 4, 12, 4, 0, 8, (f, x, y, w, h) -> leg(p, f, x, y, w, h), 51);
            legPart = false;
        }
        int seed = 61;
        partMode = true;
        for (com.tmac2k.allclear.armor.SuitParts.Part part : com.tmac2k.allclear.armor.SuitParts.forSet(p.name)) {
            if (part.inner() != inner) continue;
            char role = switch (part.role) {
                case PLATE -> PLATE;
                case DARK -> DARK;
                case WHITE -> WHITE;
                case PANEL -> PANEL;
                case BAND -> BAND;
                case GLOW -> BAND;
                case VISOR -> VISOR;
                case CRYSTAL -> CRYSTAL;
            };
            boolean unit = part.name.equals("chest_unit");
            String nm = part.name;
            legPart = part.parent == com.tmac2k.allclear.armor.SuitParts.Parent.LEG;
            plainPart = (p == CRADLE && !(nm.equals("breastplate") || nm.equals("pack")))
                    || (p == SOVEREIGN && part.slot == com.tmac2k.allclear.armor.SuitParts.Slot.HEAD);   // marks on small plates read as faces
            paintBox(px, p, part.u, part.v, part.w, part.h, part.d, 0, part.h - 1, (f, x, y, w, h) -> {
                if (unit && f.equals("front") && x == w - 1 && y <= h / 2) return LIGHT;   // the chest unit's status strip
                // chest chevrons: bright ridge lines running down into a V, as on the concepts' breastplates
                if (f.equals("front") && y < h - 1) {
                    if (nm.equals("breastplate") && (y == x || y == w - 1 - x)) return RIDGE;
                    if (nm.equals("plate_r") && y == x + 1) return RIDGE;
                    if (nm.equals("plate_l") && y == w - x) return RIDGE;
                }
                if (f.equals("top") && (nm.startsWith("pauldron") || nm.equals("shoulder")) && (x == 0 || y == 0)) return RIDGE;   // lit rim
                if (role == BAND && f.equals("front") && w >= 3 && h >= 3 && x == w / 2 && y == h / 2) return LIGHT;
                if (role == BAND && w >= 5 && d5(part) && (f.equals("top") || f.equals("bottom"))) return p == SOVEREIGN ? UNDER : DARK;   // rings glow only round their edge
                return role;
            }, seed++);
        }
        legPart = false;
        plainPart = false;
        partMode = false;
        BufferedImage img = new BufferedImage(128, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 128; x++) img.setRGB(x, y, px[y][x]);
        return img;
    }

    // ---- icons, hand-drawn. Shared shapes with their shading drawn in: 'o' outline, '1'-'5' the set's ramp
    // (dark to bright), 'h' highlight stroke, 'w' suit cloth, 'b' band, 'g' belt, 'v'/'V' visor and its
    // glint, 'n' panel, 'l' the chest unit's light, 'k' sole. Each set then adds its mark (see setMarks).

    static final String[] ICON_HELMET = {
            "................",
            "....oooooooo....",
            "...o54444443o...",
            "..o5h44444433o..",
            "..o4h44444433o..",
            ".o44oooooooo32o.",
            ".o4ovVVvvvvvo2o.",
            ".o3ovvVvvvvvo2o.",
            ".o3ovvvvvvvvo2o.",
            ".o33oooooooo21o.",
            ".o332o....o221o.",
            ".o32o......o21o.",
            "..oo........oo..",
            "................",
            "................",
            "................"};
    static final String[] ICON_CHEST = {
            "................",
            ".oooo......oooo.",
            "o5443o....o4432o",
            "o44443oooo34432o",
            "o4h4443333444h2o",
            "o44h443nl344h43o",
            "oo44h43nn34h44oo",
            ".o344h4334h443o.",
            "..o3444hh44432o.",
            "..o33444444322o.",
            "..ogggggggggggo.",
            "..o33444444322o.",
            "..o23333333221o.",
            "..ooooooooooooo.",
            "................",
            "................"};
    static final String[] ICON_LEGS = {
            "................",
            "..oooooooooooo..",
            "..oggggggggggo..",
            "..o5444444432o..",
            "..o4h444444h3o..",
            "..o44h4oo4h32o..",
            "..o444o..o432o..",
            "..owwwo..owwwo..",
            "..obbbo..obbbo..",
            "..o4h3o..o4h3o..",
            "..o443o..o432o..",
            "..o4h3o..o4h3o..",
            "..o332o..o321o..",
            "..ooooo..ooooo..",
            "................",
            "................"};
    static final String[] ICON_BOOTS = {
            "................",
            "................",
            "................",
            "................",
            "................",
            "..ooooo..ooooo..",
            "..owwwo..owwwo..",
            "..obbbo..obbbo..",
            "..o5h3o..o5h3o..",
            "..o443o..o432o..",
            ".o5443o..o4432o.",
            "o54443o..o44432o",
            "o33332o..o33321o",
            "okkkkko..okkkkko",
            "ooooooo..ooooooo",
            "................"};

    /**
     * The set's mark on an icon, as overrides at fixed pixels: Cradlium rivets (dark with a lit pixel above)
     * and a rust fleck; Vigilite a dark shard line and glints; Hexium a small hex cell with a cyan core.
     */
    static int setMark(Pal p, String[] rows, int x, int y, int col) {
        if (p == CRADLE) {
            // the survey suit: orange visor rim and amber glass with a crack, orange shoulders, rust flecks
            if (rows == ICON_HELMET) {
                if (((y == 5 || y == 9) && x >= 4 && x <= 11) || (y >= 6 && y <= 8 && (x == 3 || x == 12))) return RAMP_METAL[y == 5 ? 5 : 4];
                if ((x == 10 && y == 6) || (x == 9 && y == 7)) return VISOR_GLINT;
                if (y == 3 && x == 11) return STAIN;
            }
            if (rows == ICON_CHEST && (y == 2 || y == 3) && (x <= 4 || x >= 11) && rows[y].charAt(x) != 'o') return RAMP_METAL[y == 2 ? 5 : 4];
            if (rows == ICON_CHEST && y == 11 && x == 12) return STAIN_DARK;
            if (rows == ICON_CHEST && y == 7 && x == 4) return STAIN;
            if (rows == ICON_LEGS && y == 10 && x == 11) return STAIN;
        } else if (p == VIGIL) {
            // a dark diagonal shard line across the big plates, glints on the upper shard
            if (rows == ICON_CHEST && ((y == 9 && x == 9) || (y == 10 && x == 8) || (y == 11 && x == 7) || (y == 12 && x == 6))) return RAMP_CRYSTAL[1];
            if (rows == ICON_CHEST && y == 2 && (x == 2 || x == 12)) return CRYSTAL_GLINT;
            if (rows == ICON_HELMET && ((y == 2 && x == 9) || (y == 3 && x == 8) || (y == 4 && x == 7))) return RAMP_CRYSTAL[2];
            if (rows == ICON_HELMET && y == 2 && x == 5) return CRYSTAL_GLINT;
            if (rows == ICON_LEGS && ((y == 3 && x == 8) || (y == 4 && x == 7))) return RAMP_CRYSTAL[2];
            if (rows == ICON_BOOTS && y == 10 && (x == 3 || x == 12)) return CRYSTAL_GLINT;
        } else {
            // a small hex cell with a cyan core on the chest and helmet crown
            String[] hex = {".LL.", "L..L", "L..L", ".LL."};
            int[][] at = rows == ICON_CHEST ? new int[][] {{6, 9}} : rows == ICON_HELMET ? new int[][] {{6, 1}} : new int[0][];
            for (int[] a : at) {
                int tx = x - a[0], ty = y - a[1];
                if (tx >= 0 && tx < 4 && ty >= 0 && ty < 4) {
                    if (hex[ty].charAt(tx) == 'L') return RAMP_HEX[1];
                    if (ty >= 1 && ty <= 2 && tx >= 1 && tx <= 2) return (rows == ICON_CHEST && ty == 1 && tx == 1) ? 0xFF3FE6F0 : RAMP_HEX[5];
                }
            }
            if ((rows == ICON_LEGS || rows == ICON_BOOTS) && (col == RAMP_HEX[3] || col == RAMP_HEX[4]) && y == (rows == ICON_LEGS ? 10 : 9)) return 0xFF3FE6F0;
        }
        return col;
    }

    static final int[] ICON_SUIT = {0xFF4A3F33, 0xFF8C7C66, 0xFFBAA78A, 0xFFD9CBAE, 0xFFEFE3C6, 0xFFF8EFDA, 0xFFFFFFFF};
    static final int[] ICON_GREY = {0xFF141518, 0xFF26282C, 0xFF303236, 0xFF3C3E43, 0xFF4A4D52, 0xFF5C5F65, 0xFF777A80};

    static BufferedImage suitIcon(Pal p, String[] rows) {
        int[] rp = p == CRADLE ? (rows == ICON_BOOTS ? ICON_GREY : ICON_SUIT) : mainRamp(p);   // Cradlium: the white suit, dark boots
        int[][] px = new int[16][16];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char c = rows[y].charAt(x);
            int col = switch (c) {
                case 'o' -> {
                    // hue-shifted outline: lighter where the body lies below or right of it (top and left edges)
                    boolean tl = (y + 1 < 16 && ".o".indexOf(rows[y + 1].charAt(x)) < 0) || (x + 1 < 16 && ".o".indexOf(rows[y].charAt(x + 1)) < 0);
                    yield tl ? (p == SOVEREIGN ? 0xFF5A6A7C : rp[1]) : rp[0];
                }
                case '1', '2', '3', '4', '5' -> rp[c - '0' + 1];   // shifted up a step into the bright half
                case 'h' -> p == CRADLE ? rp[6] : p == VIGIL ? CRYSTAL_GLINT : HEX_GLOW;
                case 'w' -> p == SOVEREIGN ? 0xFF2E3A48 : SUIT_BODY;
                case 'b' -> p == CRADLE ? RAMP_METAL[4] : p == VIGIL ? VIGIL_GLOW : HEX_GLOW;
                case 'g' -> p == SOVEREIGN ? 0xFF2E3A48 : 0xFF4A4C50;
                case 'v' -> glass(p, y == 6 ? 1 : y == 8 ? 2 : 0);
                case 'V' -> glass(p, p == CRADLE ? (y == 6 ? 1 : 0) : 3);   // Cradlium's glint is its crack (setMark); a streak too made two pale pairs, eyes
                case 'n' -> 0xFF5F6368;
                case 'l' -> p == SOVEREIGN ? HEX_GLOW : 0xFFFFB000;
                case 'k' -> p == CRADLE ? 0xFF1E1F22 : p == VIGIL ? 0xFF1E2A1A : 0xFF1B2026;
                default -> 0;
            };
            if (col != 0) col = setMark(p, rows, x, y, col);
            px[y][x] = col;
        }
        return image(px);
    }

    // ------------------------------------------------------------------ ores: traditional spots over the base stone
    // 'o' rim (outline), 's' shadow, 'm' mid, 'l' light, 'h' highlight

    static final String[] CRADLITE_SPOTS = {
            "................",
            ".oo.........o...",
            "omlo.......oml..",
            ".ohms.....omhso.",
            "..oso......oso..",
            "...o............",
            "......oo........",
            ".....omlo..o....",
            "....omhmso.ml...",
            ".....osso..so...",
            "......o.........",
            "..o.........oo..",
            ".oml.......omlo.",
            ".ohso.....omhms.",
            "..oo.......oso..",
            "................"};
    static final String[] VIGILITE_SPOTS = {
            "................",
            "...h........h...",
            "..hl.......hl...",
            ".olm......olm.h.",
            ".oms.....omms.l.",
            "..o.......oso.m.",
            "..............o.",
            "......h.........",
            ".....hl.h.......",
            "....olmol.......",
            "....omsms.......",
            ".....oo.o...h...",
            "...........hl...",
            ".h........olm...",
            ".lm.......oms...",
            ".oo........o...."};
    static final String[] HEXIUM_SPOTS = {
            "................",
            "..ollo..........",
            ".ol..lo....oll..",
            ".la..al...ol..a.",
            ".ol..lo...la....",
            "..olao....ol....",
            "...........l....",
            "......ollo......",
            ".....ol..lo.....",
            ".....la..al.....",
            ".....ol..lo...o.",
            "......olao...ol.",
            "..o..........la.",
            ".ola.........ol.",
            ".l..........oo..",
            "................"};

    static BufferedImage ore(Pal p, String[] rows) {
        int[][] px = new int[16][16];
        int rim = p == CRADLE ? 0xFF4A1F12 : p == VIGIL ? p.o : p.s;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            px[y][x] = switch (rows[y].charAt(x)) {
                case 'o' -> rim;
                case 's' -> p.s;
                case 'm' -> p.m;
                case 'l' -> p.l;
                case 'h' -> p.h;
                case 'a' -> p.a;
                default -> 0;
            };
        }
        return image(px);
    }
}

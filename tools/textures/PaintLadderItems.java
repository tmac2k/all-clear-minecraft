import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Item icons for the suit ladder (docs/questline-review.md): a plating and an upgrade template per ore,
 * in the gear-sets.md palettes (outline, shadow, mid, light, highlight, accent).
 *
 *   java tools/textures/PaintLadderItems.java mod/src/main/resources/assets/allclear/textures/item
 */
public class PaintLadderItems {
    static final int[][] PAL = {
            {0x321E16, 0x9A4515, 0xE8742A, 0xFFA24C, 0xFFD09A, 0x51433A},
            {0x172B20, 0x2E5A38, 0x5FA868, 0x88CE80, 0xB8FF9A, 0x82918A},
            {0x202D38, 0x718B9C, 0xCDD8DF, 0xF2F2EE, 0x9FD3FF, 0x3A86C8}};
    static final String[] PLATING = {"cradlium_plating", "vigilite_plating", "hexium_plating"};
    static final String[] TEMPLATE = {"cradle_upgrade_template", "vigil_upgrade_template", "sovereign_upgrade_template"};

    // o outline, s shadow, m mid, l light, h highlight, a accent, . clear
    static final String[] PLATE = {
            "................",
            "................",
            "....oooooooo....",
            "...ohhhhllllo...",
            "..ohllllllmmmo..",
            "..ohlallllamso..",
            "..olllllmmmmso..",
            "..ollllmmmmmso..",
            "..olllmmmmmsso..",
            "..ollmmmmmssso..",
            "..olmammmsasso..",
            "..ommmmmssssso..",
            "...osssssssso...",
            "....oooooooo....",
            "................",
            "................"};
    // a slate tablet (accent) with the set's mark: a chevron over a bar
    static final String[] TABLET = {
            "................",
            "...oooooooooo...",
            "..oaaaaaaaaaao..",
            "..oa........ao..",
            "..oa...hh...ao..",
            "..oa..hllm..ao..",
            "..oa.hl..ms.ao..",
            "..oa.l....s.ao..",
            "..oa........ao..",
            "..oa.lmmmms.ao..",
            "..oa.mssss..ao..",
            "..oa........ao..",
            "..oaaaaaaaaaao..",
            "..oossssssssoo..",
            "...oooooooooo...",
            "................"};

    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        for (int i = 0; i < 3; i++) {
            paint(new File(dir, PLATING[i] + ".png"), PLATE, PAL[i], 0);
            paint(new File(dir, TEMPLATE[i] + ".png"), TABLET, PAL[i], 0x2A2E33);
        }
    }

    static void paint(File out, String[] rows, int[] p, int fill) throws Exception {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char c = rows[y].charAt(x);
            int rgb = switch (c) {
                case 'o' -> p[0]; case 's' -> p[1]; case 'm' -> p[2]; case 'l' -> p[3]; case 'h' -> p[4]; case 'a' -> p[5];
                default -> -1;
            };
            if (rgb < 0 && fill != 0 && inside(rows, x, y)) rgb = fill;
            if (rgb >= 0) img.setRGB(x, y, 0xFF000000 | rgb);
        }
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out);
    }

    /** A clear pixel inside the tablet's frame. */
    static boolean inside(String[] rows, int x, int y) {
        return y >= 3 && y <= 11 && x >= 4 && x <= 11 && rows[y].charAt(x) == '.';
    }
}

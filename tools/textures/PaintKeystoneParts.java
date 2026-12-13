import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Item icons for the six Keystone parts (registry/KeystoneParts.java). Each takes its five tones from
 * the metal it is made of (TONES), so a seal reads as its alloy.
 *
 *   java tools/textures/PaintKeystoneParts.java mod/src/main/resources/assets/allclear/textures/item
 */
public class PaintKeystoneParts {
    // o outline, s shadow, m mid, l light, h highlight, a accent (dark slate), w white, . clear
    static final String[] SEAL_TOP = {
            "................",
            ".....oooooo.....",
            "...oohhhhllo o..".replace(' ', 'o'),
            "..ohhllllllmmo..",
            "..ohllllllmmmo..",
            ".ohll......mmso.",
            ".ohll......mmso.",
            ".olll......mmso.",
            ".olll......msso.",
            ".ollm......msso.",
            ".ollm......msso.",
            "..ommmmmmmssso..",
            "..ommmmmssssso..",
            "...oosssssssoo..".replace("oo..", "o..."),
            ".....oooooo.....",
            "................"};
    // the 6x6 mark stamped into the seal's face
    static final String[] CONCORD = {"aa..aa", "a.aa.a", ".a..a.", ".a..a.", "a.aa.a", "aa..aa"};   // two rings, linked
    static final String[] MANDATE = {"..aa..", ".aaaa.", "aaaaaa", "..aa..", "..aa..", "aaaaaa"};   // an arrow on a bar
    static final String[] VESPER  = {"...aa.", "..aa..", ".aa...", ".aa...", "..aa..", "...aa."};   // a waning moon
    static final String[] UPLINK = {
            "................",
            "..........ww....",
            ".........w..w...",
            "....oooo..ww.w..",
            "...ohhllo...w...",
            "..ohllllmo.w....",
            "..ohlllmmso.....",
            "..ollllammo.....",
            "..ollmmmaso.....",
            "...ommmssao.....",
            "....osssso.a....",
            ".....oooo...a...",
            "......oao.......",
            ".....oaaao......",
            "....oaaaaao.....",
            "....ooooooo....."};
    static final String[] CELL = {
            "................",
            "......oooo......",
            "......oaao......",
            "....oooooooo....",
            "....ohhllmso....",
            "....ohllmmso....",
            "....oaaaaaao....",
            "....ohwwlmso....",
            "....olwwmmso....",
            "....ollwwmso....",
            "....olmwwsso....",
            "....oaaaaaao....",
            "....olmmssso....",
            "....ommsssso....",
            "....oooooooo....",
            "................"};
    static final String[] VANE = {
            "................",
            ".......oo.......",
            "......ohho......",
            "......ohlo......",
            ".....ohllmo.....",
            ".....ohlmmo.....",
            "....ohllmmso....",
            "....ohlammso....",
            "...ohllaammso...",
            "...ohlmaamsso...",
            "..ohllmmmmssso..",
            "..oollo..osssoo.".replace("oo.", "o.."),
            ".....oaaaao.....",
            "......oaao......",
            ".......oo.......",
            "................"};

    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        paint(dir, "concord_seal", stamp(CONCORD), "concord_ingot");
        paint(dir, "mandate_seal", stamp(MANDATE), "mandate_ingot");
        paint(dir, "vesper_seal", stamp(VESPER), "vesper_ingot");
        paint(dir, "marian_uplink", UPLINK, "cradlium_ingot");
        paint(dir, "keystone_cell", CELL, "vigilite_ingot");
        paint(dir, "sky_vane", VANE, "hexium_ingot");
    }

    static String[] stamp(String[] mark) {
        String[] rows = SEAL_TOP.clone();
        for (int y = 0; y < 6; y++) {
            StringBuilder r = new StringBuilder(rows[5 + y]);
            for (int x = 0; x < 6; x++) r.setCharAt(5 + x, mark[y].charAt(x) == 'a' ? 'a' : 'l');
            rows[5 + y] = r.toString();
        }
        return rows;
    }

    /**
     * Five tones, dark to light, for each part's metal. These were once sampled from the ingot icons;
     * they are fixed here since the ingots became bars (Dec 13), whose new shading would have recoloured
     * the parts (the Concord seal went green, the sky vane lost its blue).
     */
    static final Map<String, int[]> TONES = Map.of(
            "concord_ingot",  new int[] {0x141618, 0x495C04, 0xA9D40A, 0xFFA347, 0xFFF1CC},
            "mandate_ingot",  new int[] {0x141618, 0xFF7A1A, 0xB4BCC2, 0x9FD3FF, 0xF2F2EE},
            "vesper_ingot",   new int[] {0x141618, 0xA9D40A, 0xB4BCC2, 0xEEFF65, 0xF2F2EE},
            "cradlium_ingot", new int[] {0x141618, 0x8A2E08, 0xFF7A1A, 0xFFA347, 0xFFF1CC},
            "vigilite_ingot", new int[] {0x252E03, 0x779508, 0xA9D40A, 0xC6F510, 0xEEFF65},
            "hexium_ingot",   new int[] {0x202D38, 0x3A86C8, 0x718B9C, 0xCDD8DF, 0xF2F2EE});

    static void paint(File dir, String name, String[] rows, String ingot) throws Exception {
        int[] p = TONES.get(ingot);
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            if (rows[y].length() != 16) throw new IllegalStateException(name + " row " + y + ": " + rows[y].length());
            for (int x = 0; x < 16; x++) {
                int rgb = switch (rows[y].charAt(x)) {
                    case 'o' -> p[0]; case 's' -> p[1]; case 'm' -> p[2]; case 'l' -> p[3]; case 'h' -> p[4];
                    case 'a' -> 0x23272E; case 'w' -> 0xEAF6FF;
                    default -> -1;
                };
                if (rgb >= 0) img.setRGB(x, y, 0xFF000000 | rgb);
            }
        }
        ImageIO.write(img, "png", new File(dir, name + ".png"));
        System.out.println("wrote " + name);
    }
}

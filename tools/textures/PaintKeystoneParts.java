import java.awt.image.BufferedImage;
import java.io.File;
import java.util.TreeMap;
import javax.imageio.ImageIO;

/**
 * Item icons for the six Keystone parts (registry/KeystoneParts.java). Each takes its five tones from
 * the ingot it is made of, so a seal reads as its alloy.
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

    /** Five tones, dark to light, from the opaque pixels of an ingot's icon. */
    static int[] tones(File ingot) throws Exception {
        BufferedImage img = ImageIO.read(ingot);
        TreeMap<Integer, Integer> byLight = new TreeMap<>();
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
            int c = img.getRGB(x, y);
            if ((c >>> 24) < 200) continue;
            int lum = ((c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255)) ;
            byLight.put(lum, c & 0xFFFFFF);
        }
        Integer[] all = byLight.values().toArray(new Integer[0]);
        int[] p = new int[5];
        for (int i = 0; i < 5; i++) p[i] = all[Math.round(i * (all.length - 1) / 4f)];
        return p;
    }

    static void paint(File dir, String name, String[] rows, String ingot) throws Exception {
        int[] p = tones(new File(dir, ingot + ".png"));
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

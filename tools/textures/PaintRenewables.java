import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Textures for docs/renewable-ores-plan.md: the three story-ore nuggets, Vigilite and Hexium storage blocks (the
 * Cradlium block's layout in each set's palette), Create's carbon and debris intermediates, and Magical Soil.
 * Palettes are gear-sets.md's (outline, shadow, mid, light, highlight, accent).
 *
 *   java tools/textures/PaintRenewables.java mod/src/main/resources/assets/allclear/textures
 */
public class PaintRenewables {
    static final int[] CRADLE = {0x321E16, 0x9A4515, 0xE8742A, 0xFFA24C, 0xFFD09A, 0x51433A};
    static final int[] VIGIL = {0x172B20, 0x2E5A38, 0x5FA868, 0x88CE80, 0xB8FF9A, 0x82918A};
    static final int[] SOVEREIGN = {0x202D38, 0x718B9C, 0xCDD8DF, 0xF2F2EE, 0x9FD3FF, 0x3A86C8};
    /** Pressed coal: near black to graphite, with a lava-orange accent. */
    static final int[] CARBON = {0x0E0F11, 0x1E2124, 0x2F3438, 0x464C52, 0x6A737B, 0xE8742A};
    /** Ancient debris browns with a soul-fire cyan accent. */
    static final int[] DEBRIS = {0x2A1D1A, 0x4A332D, 0x654740, 0x7D5E55, 0x9C7E73, 0x5FD8E0};
    /** Dark loam with the magical tier's cyan. */
    static final int[] SOIL = {0x2A1C12, 0x3F2A1B, 0x5A3D27, 0x2E8C8C, 0x7FF0F0, 0x1B5E66};

    // o outline, s shadow, m mid, l light, h highlight, a accent, . clear
    static final String[] NUGGET = {
            "................",
            "................",
            "................",
            "................",
            "................",
            "......ooo.......",
            ".....ohlmo......",
            "....ohlmmso.....",
            "....olmmsso.....",
            ".....osssoo.....",
            "......ooo.......",
            "................",
            "................",
            "................",
            "................",
            "................"};
    static final String[] BLOCK = {
            "ssssssssssssssss",
            "slllllllllllllls",
            "slhhllmmmmmmmmms",
            "slhllmmmmmmmmmls",
            "sllmmmmssmmmmmms",
            "slmmmmsoosmmmmms",
            "slmmmmssssmmmmms",
            "slmmmmmmmmmmmmms",
            "slmmmmmmmmmllmms",
            "slmmmmmmmmlhhmms",
            "slmmmssmmmmllmms",
            "slmmsoosmmmmmmls",
            "slmmssssmmmmmmls",
            "slmmmmmmmmmmmmms",
            "smmmmmmmmmmmmmls",
            "ssssssssssssssss"};
    static final String[] BRICK = {
            "................",
            "................",
            "................",
            "................",
            "..oooooooooooo..",
            "..ohhlllllmmmo..",
            "..ohlllmmmmsso..",
            "..olmmmmmmssso..",
            "..olmmmmmsssso..",
            "..ommmmmssssso..",
            "..oooooooooooo..",
            "................",
            "................",
            "................",
            "................",
            "................"};
    static final String[] CORE = {
            "................",
            "................",
            "................",
            "......oooo......",
            ".....ohllmo.....",
            "....ohlmmmso....",
            "...ohlmaamsso...",
            "...olmaaaasso...",
            "...olmmaamsso...",
            "...ommmmmssso...",
            "....osssssso....",
            ".....osssso.....",
            "......oooo......",
            "................",
            "................",
            "................"};
    static final String[] CORE_PART = {
            "................",
            "................",
            "................",
            "......oooo......",
            ".....ohllmo.....",
            "....ohlmmmso....",
            "...ohlm..msso...",
            "...olm....sso...",
            "...olmm..msso...",
            "...ommmmmssso...",
            "....osssssso....",
            ".....osssso.....",
            "......oooo......",
            "................",
            "................",
            "................"};
    static final String[] COMPOUND = {
            "................",
            "................",
            "................",
            ".....ooooo......",
            "....ohllmmoo....",
            "...ohlmmmsmso...",
            "..ohlmamsmssao..",
            "..olmmmmmssso...",
            "..olmsmamssso...",
            "..ommmmsssaso...",
            "...osssssssso...",
            "....ooooooooo...",
            "................",
            "................",
            "................",
            "................"};
    static final String[] SOIL_TOP = {
            "mmsmmlmmmsmmmmsm",
            "msmmmhlmmmmsmmmm",
            "mmmmmlmmsmmmlmsm",
            "smmmmmmmmmmlhlmm",
            "mmlmmmsmmmmmlmmm",
            "mlhlmmmmmsmmmmms",
            "mmlmmsmmmmmmmmmm",
            "mmmmmmmmlmmmsmmm",
            "msmmmmmlhlmmmmlm",
            "mmmmsmmmlmmmmlhl",
            "mmmmmmmmmmsmmmlm",
            "smmlmmmmmmmmmmmm",
            "mmlhlmmsmmmmlmms",
            "mmmlmmmmmmmlhlmm",
            "msmmmmmmsmmmlmmm",
            "mmmmmsmmmmmmmmsm"};
    static final String[] SOIL_SIDE = {
            "llallllallllalll",
            "lahallaaallahall",
            "mmammmmmmmmmammm",
            "mmmmsmmmmmsmmmmm",
            "msmmmmmlmmmmmmsm",
            "mmmmmmlhlmmmmmmm",
            "mmsmmmmlmmmmsmmm",
            "mmmmmmmmmmmmmmmm",
            "smmmmsmmmmmlmmms",
            "mmmmmmmmmmlhlmmm",
            "mmlmmmmsmmmlmmmm",
            "mlhlmmmmmmmmmsmm",
            "mmlmmmsmmmmmmmmm",
            "msmmmmmmmmsmmmmm",
            "mmmmmmmmmmmmmmsm",
            "smmmsmmmmmmmmmmm"};

    /** The Accord Comb: honey hexes, one cell each in Cradle orange (c), Vigil green (v) and Sovereign cyan (x). */
    static final String[] ACCORD = {
            "................",
            "................",
            "....oooooooo....",
            "...ohhllllmmo...",
            "..ohlccloxxmso..",
            "..olcCcmxXxmso..",
            "..ollccmmxxsso..",
            "..olllmvvmmsso..",
            "..olmmvVvmssso..",
            "..ommmmvvsssso..",
            "..ommmmmssssso..",
            "...ossssssssso..",
            "....ooooooooo...",
            "................",
            "................",
            "................"};
    static final int[] HONEY = {0x4A2A0A, 0xA8650F, 0xE09A1E, 0xF5C04A, 0xFFE59A, 0};

    public static void main(String[] args) throws Exception {
        paintAccord(new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear/textures"));
        File root = new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear/textures");
        paint(root, "item/cradlium_nugget", NUGGET, CRADLE);
        paint(root, "item/vigilite_nugget", NUGGET, VIGIL);
        paint(root, "item/hexium_nugget", NUGGET, SOVEREIGN);
        paint(root, "block/vigilite_block", BLOCK, VIGIL);
        paint(root, "block/hexium_block", BLOCK, SOVEREIGN);
        paint(root, "item/pressed_carbon", BRICK, CARBON);
        paint(root, "item/incomplete_carbon_core", CORE_PART, CARBON);
        paint(root, "item/carbon_core", CORE, CARBON);
        paint(root, "item/debris_compound", COMPOUND, DEBRIS);
        paint(root, "block/magical_soil_top", SOIL_TOP, SOIL);
        paint(root, "block/magical_soil_side", SOIL_SIDE, SOIL);
        paint(root, "block/magical_soil_bottom", SOIL_TOP, new int[] {0, SOIL[0], SOIL[1], SOIL[2], SOIL[2], SOIL[1]});
    }

    static void paintAccord(File root) throws Exception {
        String[] rows = ACCORD.clone();
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int rgb = switch (rows[y].charAt(x)) {
                case 'o' -> HONEY[0]; case 's' -> HONEY[1]; case 'm' -> HONEY[2]; case 'l' -> HONEY[3]; case 'h' -> HONEY[4];
                case 'c' -> CRADLE[2]; case 'C' -> CRADLE[4]; case 'v' -> VIGIL[2]; case 'V' -> VIGIL[4];
                case 'x' -> SOVEREIGN[5]; case 'X' -> SOVEREIGN[4];
                case '.' -> -1;
                default -> throw new IllegalStateException("accord_comb: unknown colour '" + rows[y].charAt(x) + "'");
            };
            if (rgb >= 0) img.setRGB(x, y, 0xFF000000 | rgb);
        }
        File out = new File(root, "item/accord_comb.png");
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out);
    }

    static void paint(File root, String name, String[] rows, int[] p) throws Exception {
        if (rows.length != 16) throw new IllegalStateException(name + " has " + rows.length + " rows");
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            if (rows[y].length() != 16) throw new IllegalStateException(name + " row " + y + " is " + rows[y].length() + " wide");
            for (int x = 0; x < 16; x++) {
                int rgb = switch (rows[y].charAt(x)) {
                    case 'o' -> p[0]; case 's' -> p[1]; case 'm' -> p[2]; case 'l' -> p[3]; case 'h' -> p[4]; case 'a' -> p[5];
                    case '.' -> -1;
                    default -> throw new IllegalStateException(name + ": unknown colour '" + rows[y].charAt(x) + "'");
                };
                if (rgb >= 0) img.setRGB(x, y, 0xFF000000 | rgb);
            }
        }
        File out = new File(root, name + ".png");
        out.getParentFile().mkdirs();
        ImageIO.write(img, "png", out);
        System.out.println("wrote " + out);
    }
}

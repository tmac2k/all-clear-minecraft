import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Paints the thin survey suit the player wakes up in (registry/SurveySuit.java) from the Cradlium suit,
 * so the two always match the key art together: the Cradlium layers' vanilla 64x32 corner (the shell
 * paint, without the 3D parts packed beside it) and its icons, with the helmet's visor cut open so the
 * wearer's face shows. Armour renders as alpha cutout, so the cut pixels are simply transparent.
 *
 *   java tools/textures/PaintSurveySuit.java mod/src/main/resources/assets/allclear/textures
 *   (run PaintOreGear first when the Cradlium suit changes)
 */
public class PaintSurveySuit {
    static final int RIM = 0xFFFF7A1A;          // Cradlium's orange visor rim
    static final int GLINT = 0xFFE8F4FF;        // one pale reflection on the glass edge
    static final int SKIN = 0xFFC8A07E, SKIN_SHADE = 0xFFA47A5A, EYE = 0xFF2E2622;   // the icon's face

    public static void main(String[] args) throws IOException {
        File root = new File(args.length > 0 ? args[0] : "mod/src/main/resources/assets/allclear/textures");
        for (int layer = 1; layer <= 2; layer++) {
            BufferedImage src = ImageIO.read(new File(root, "models/armor/cradlium_layer_" + layer + ".png"));
            BufferedImage out = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) out.setRGB(x, y, src.getRGB(x, y));
            if (layer == 1) { openVisor(out); flatParts(out); }
            ImageIO.write(out, "png", new File(root, "models/armor/survey_suit_layer_" + layer + ".png"));
        }
        for (String piece : new String[] {"helmet", "chestplate", "leggings", "boots"}) {
            BufferedImage icon = ImageIO.read(new File(root, "item/cradlium_" + piece + ".png"));
            BufferedImage out = new BufferedImage(icon.getWidth(), icon.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < icon.getHeight(); y++) for (int x = 0; x < icon.getWidth(); x++) out.setRGB(x, y, icon.getRGB(x, y));
            if (piece.equals("helmet")) iconFace(out);
            ImageIO.write(out, "png", new File(root, "item/survey_suit_" + piece + ".png"));
        }
    }

    /**
     * The helmet's front face is x 8-15, y 8-15. Row 0 stays the white brow and row 1 the orange rim; rows 2-6
     * open between orange side rims (eyes, nose and mouth show), row 7 becomes an orange chin rim.
     */
    static void openVisor(BufferedImage img) {
        for (int r = 2; r <= 6; r++) {
            img.setRGB(8, 8 + r, RIM);
            img.setRGB(15, 8 + r, RIM);
            for (int x = 9; x <= 14; x++) img.setRGB(x, 8 + r, 0);
        }
        for (int x = 8; x <= 15; x++) img.setRGB(x, 15, RIM);
        img.setRGB(14, 10, GLINT);
    }

    static final int PANEL = 0xFF5F6368, PANEL_DARK = 0xFF3E4145, AMBER = 0xFFFFB43A;

    /**
     * Cradlium's chest unit and pack are 3D boxes; this suit has none, so they're painted flat: the grey chest
     * unit with its amber light on the body front (x 20-27, y 20-31), a grey pack vent on the back (x 32-39).
     */
    static void flatParts(BufferedImage img) {
        for (int y = 22; y <= 24; y++) for (int x = 21; x <= 24; x++) img.setRGB(x, y, y == 24 ? PANEL_DARK : PANEL);
        img.setRGB(22, 23, AMBER);
        for (int y = 22; y <= 25; y++) for (int x = 34; x <= 37; x++) img.setRGB(x, y, (y == 22 || y == 25) ? PANEL_DARK : PANEL);
    }

    /** The icon's dark visor (rows 6-8, x 4-11) becomes a face behind clear glass. */
    static void iconFace(BufferedImage img) {
        for (int x = 4; x <= 11; x++) {
            img.setRGB(x, 6, SKIN);
            img.setRGB(x, 7, x == 6 || x == 9 ? EYE : SKIN);
            img.setRGB(x, 8, SKIN_SHADE);
        }
        img.setRGB(11, 6, GLINT);
    }
}

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Draws the title screen's "replay opening cinematic" icon: a 15x15 GUI sprite (a play triangle in a
 * thin frame), in the same off-white as vanilla's language and accessibility icons.
 *
 * <pre>java mod/tools/BuildCinematicIcon.java</pre> (from the repository root) writes
 * {@code mod/src/main/resources/assets/allclear/textures/gui/sprites/icon/replay.png}.
 */
public class BuildCinematicIcon {
    static final int SIZE = 15;
    static final int INK = 0xFFF0EDE5;
    static final int SHADE = 0xFF3F3F3F;

    public static void main(String[] args) throws Exception {
        Path out = Path.of("mod/src/main/resources/assets/allclear/textures/gui/sprites/icon/replay.png");
        Files.createDirectories(out.getParent());
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        // Frame (a film still), 1 px, with a drop shadow one pixel down-right like vanilla's icons.
        for (int pass = 0; pass < 2; pass++) {
            int c = pass == 0 ? SHADE : INK, o = pass == 0 ? 1 : 0;
            for (int x = 1; x <= 12; x++) {
                set(img, x + o, 2 + o, c);
                set(img, x + o, 12 + o, c);
            }
            for (int y = 2; y <= 12; y++) {
                set(img, 1 + o, y + o, c);
                set(img, 12 + o, y + o, c);
            }
            // Play triangle, pointing right.
            for (int col = 0; col <= 4; col++) {
                int half = 4 - col;
                for (int y = 7 - half; y <= 7 + half; y++) set(img, 5 + col + o, y + o, c);
            }
        }
        ImageIO.write(img, "png", out.toFile());
        System.out.println("Wrote " + out);
    }

    static void set(BufferedImage img, int x, int y, int argb) {
        if (x >= 0 && y >= 0 && x < SIZE && y < SIZE) img.setRGB(x, y, argb);
    }
}

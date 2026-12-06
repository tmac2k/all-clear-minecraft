import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Builds the menu-screen assets that replace Minecraft's default menu look (see menu-screens/README.md):
 *
 *  - copies the artwork in menu-screens/source/ into the mod as allclear:textures/gui/menu/*.png
 *    (drawn by com.tmac2k.allclear.client.menu.MenuArt in place of the vanilla panorama);
 *  - paints the vanilla menu chrome overrides (menu backgrounds, header/footer separators) in the
 *    title screen's charcoal-and-orange palette;
 *  - scales the ALL CLEAR icon down for the "no icon" world and resource-pack placeholders.
 *
 * From the repository root (Java 21, nothing else):
 *   java menu-screens/BuildMenuScreens.java
 */
public class BuildMenuScreens {
    static final File RES = new File("mod/src/main/resources/assets");
    static final File SRC = new File("menu-screens/source");

    /** source file -> texture name under allclear:textures/gui/menu/ */
    static final String[][] ART = {
            {"loading-descent.png", "descent.png"},
            {"menu-lander-day.png", "lander_day.png"},
            {"menu-shelter-night.png", "shelter_night.png"},
            {"menu-marian-dusk.png", "marian_dusk.png"},
    };

    // Palette, shared with title-screen/BuildTitleScreen.java
    static final int CHARCOAL = 0x0A0B0C;
    static final int ORANGE = 0xE0702A;

    public static void main(String[] args) throws IOException {
        File menu = new File(RES, "allclear/textures/gui/menu");
        menu.mkdirs();
        for (String[] a : ART) {
            Files.copy(new File(SRC, a[0]).toPath(), new File(menu, a[1]).toPath(), StandardCopyOption.REPLACE_EXISTING);
        }

        File gui = new File(RES, "minecraft/textures/gui");
        gui.mkdirs();
        // Out of a world the artwork sits under these; in a world they sit over the blurred game.
        write(tile(CHARCOAL, 0x60, false), new File(gui, "menu_background.png"));
        write(tile(CHARCOAL, 0x78, true), new File(gui, "menu_list_background.png"));
        write(tile(CHARCOAL, 0x70, false), new File(gui, "inworld_menu_background.png"));
        write(tile(CHARCOAL, 0xA8, true), new File(gui, "inworld_menu_list_background.png"));
        write(separator(true), new File(gui, "header_separator.png"));
        write(separator(false), new File(gui, "footer_separator.png"));
        write(separator(true), new File(gui, "inworld_header_separator.png"));
        write(separator(false), new File(gui, "inworld_footer_separator.png"));

        File misc = new File(RES, "minecraft/textures/misc");
        misc.mkdirs();
        BufferedImage icon = ImageIO.read(new File("branding/all-clear-icon-512.png"));
        write(scale(icon, 64), new File(misc, "unknown_server.png"));
        write(scale(icon, 128), new File(misc, "unknown_pack.png"));

        widgets(new File(gui, "sprites/widget"));
        System.out.println("menu screens built");
    }

    // ---------------------------------------------------------------- widgets
    // Vanilla widget sprites (every screen, in and out of a world) restyled as the title screen's
    // industrial terminal controls. Each nine-slice sprite ships its own .mcmeta, because Minecraft reads
    // the scaling from the pack that supplies the PNG. Palette from title-screen/BuildTitleScreen.java.
    static final int BTN_FILL = 0xEB15191B, BTN_FILL_HOVER = 0xF0232729, BTN_FILL_OFF = 0xC8141719;
    static final int BTN_BORDER = 0xFF935323, BTN_BORDER_HOVER = 0xFFFF9B35, BTN_BORDER_OFF = 0xFF3A3F42;
    static final int ACCENT = 0xFFE87524, ACCENT_HOVER = 0xFFFFBB65, ACCENT_OFF = 0xFF53595D;
    static final int FIELD_FILL = 0xF00A0B0C, TRACK_FILL = 0xE00E1113;

    static void widgets(File dir) throws IOException {
        dir.mkdirs();
        // Buttons: 200x20, chamfered top-left and bottom-right, accent ticks in the corners (border 6).
        sprite(dir, "button", button(BTN_FILL, BTN_BORDER, ACCENT, false), nine(200, 20, "6"));
        sprite(dir, "button_highlighted", button(BTN_FILL_HOVER, BTN_BORDER_HOVER, ACCENT_HOVER, true), nine(200, 20, "6"));
        sprite(dir, "button_disabled", button(BTN_FILL_OFF, BTN_BORDER_OFF, ACCENT_OFF, false), nine(200, 20, "6"));

        // Slider track and handle.
        sprite(dir, "slider", box(200, 20, TRACK_FILL, BTN_BORDER_OFF, false), nine(200, 20, "2"));
        sprite(dir, "slider_highlighted", box(200, 20, TRACK_FILL, BTN_BORDER, false), nine(200, 20, "2"));
        sprite(dir, "slider_handle", handle(BTN_FILL, BTN_BORDER, ACCENT), nine(8, 20, "{\"left\":2,\"top\":2,\"right\":2,\"bottom\":3}"));
        sprite(dir, "slider_handle_highlighted", handle(BTN_FILL_HOVER, BTN_BORDER_HOVER, ACCENT_HOVER),
                nine(8, 20, "{\"left\":2,\"top\":2,\"right\":2,\"bottom\":3}"));

        // Text fields: a recessed near-black screen; amber edge when focused.
        sprite(dir, "text_field", box(200, 20, FIELD_FILL, BTN_BORDER_OFF, false), nine(200, 20, "1"));
        sprite(dir, "text_field_highlighted", box(200, 20, FIELD_FILL, BTN_BORDER_HOVER, false), nine(200, 20, "1"));

        // Tabs (create world): open at the bottom; the selected tab gets an orange top rule.
        String tabMeta = nine(130, 24, "{\"left\":2,\"top\":2,\"right\":2,\"bottom\":0}");
        sprite(dir, "tab", tab(BTN_FILL_OFF, BTN_BORDER_OFF, false), tabMeta);
        sprite(dir, "tab_highlighted", tab(BTN_FILL_HOVER, BTN_BORDER, false), tabMeta);
        sprite(dir, "tab_selected", tab(BTN_FILL, BTN_BORDER, true), tabMeta);
        sprite(dir, "tab_selected_highlighted", tab(BTN_FILL_HOVER, BTN_BORDER_HOVER, true), tabMeta);

        // List scrollbar.
        sprite(dir, "scroller", box(6, 32, 0xFF5A3218, BTN_BORDER, false), nine(6, 32, "1"));
        sprite(dir, "scroller_background", box(6, 32, 0xC00A0B0C, 0xFF1E2224, false), nine(6, 32, "1"));

        // Checkboxes (20x20, drawn unscaled).
        sprite(dir, "checkbox", checkbox(BTN_FILL, BTN_BORDER, 0), null);
        sprite(dir, "checkbox_highlighted", checkbox(BTN_FILL_HOVER, BTN_BORDER_HOVER, 0), null);
        sprite(dir, "checkbox_selected", checkbox(BTN_FILL, BTN_BORDER, ACCENT), null);
        sprite(dir, "checkbox_selected_highlighted", checkbox(BTN_FILL_HOVER, BTN_BORDER_HOVER, ACCENT_HOVER), null);
    }

    static String nine(int w, int h, String border) {
        return "{\n  \"gui\": {\n    \"scaling\": {\n      \"type\": \"nine_slice\",\n      \"width\": " + w + ",\n      \"height\": " + h
                + ",\n      \"border\": " + border + "\n    }\n  }\n}\n";
    }

    static void sprite(File dir, String name, BufferedImage img, String mcmeta) throws IOException {
        write(img, new File(dir, name + ".png"));
        File meta = new File(dir, name + ".png.mcmeta");
        if (mcmeta != null) Files.writeString(meta.toPath(), mcmeta);
        else Files.deleteIfExists(meta.toPath());
    }

    /** Inside the button outline: the corners at top-left and bottom-right are cut by 3 texels. */
    static boolean inButton(int x, int y, int w, int h) {
        if (x < 0 || y < 0 || x >= w || y >= h) return false;
        if (x + y < 3) return false;                                  // top-left chamfer
        if ((w - 1 - x) + (h - 1 - y) < 3) return false;               // bottom-right chamfer
        return true;
    }

    static BufferedImage button(int fill, int border, int accent, boolean glow) {
        int w = 200, h = 20;
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (!inButton(x, y, w, h)) continue;
            boolean edge = !inButton(x - 1, y, w, h) || !inButton(x + 1, y, w, h) || !inButton(x, y - 1, w, h) || !inButton(x, y + 1, w, h);
            if (edge) { im.setRGB(x, y, border); continue; }
            boolean nearEdge = !inButton(x - 2, y, w, h) || !inButton(x + 2, y, w, h) || !inButton(x, y - 2, w, h) || !inButton(x, y + 2, w, h);
            int c = y % 2 == 1 ? shade(fill, 0.965) : fill;              // faint scanlines
            im.setRGB(x, y, glow && nearEdge ? mix(c, ACCENT, 0x40) : c);
        }
        for (int x = 3; x <= 5; x++) im.setRGB(x, 2, accent);               // top-left tick (inside the corner slice)
        for (int y = 3; y <= 5; y++) im.setRGB(2, y, accent);
        for (int x = w - 6; x <= w - 4; x++) im.setRGB(x, h - 3, accent);   // bottom-right tick
        for (int y = h - 6; y <= h - 4; y++) im.setRGB(w - 3, y, accent);
        return im;
    }

    static BufferedImage box(int w, int h, int fill, int border, boolean unused) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            boolean edge = x == 0 || y == 0 || x == w - 1 || y == h - 1;
            im.setRGB(x, y, edge ? border : (y % 2 == 1 ? shade(fill, 0.965) : fill));
        }
        return im;
    }

    static BufferedImage handle(int fill, int border, int accent) {
        BufferedImage im = box(8, 20, fill, border, false);
        for (int y = 5; y <= 14; y++) { im.setRGB(3, y, accent); im.setRGB(4, y, accent); }   // grip line
        for (int x = 1; x <= 6; x++) im.setRGB(x, 18, shade(border, 0.6));                     // bottom shadow
        return im;
    }

    static BufferedImage tab(int fill, int border, boolean selected) {
        int w = 130, h = 24;
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            boolean edge = x == 0 || y == 0 || x == w - 1;
            im.setRGB(x, y, edge ? border : (y % 2 == 1 ? shade(fill, 0.965) : fill));
        }
        if (selected) for (int x = 1; x < w - 1; x++) im.setRGB(x, 1, ACCENT);
        return im;
    }

    static BufferedImage checkbox(int fill, int border, int check) {
        BufferedImage im = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 20; y++) for (int x = 0; x < 20; x++) {
            if (!inButton(x, y, 20, 20)) continue;
            boolean edge = !inButton(x - 1, y, 20, 20) || !inButton(x + 1, y, 20, 20) || !inButton(x, y - 1, 20, 20) || !inButton(x, y + 1, 20, 20);
            im.setRGB(x, y, edge ? border : (y % 2 == 1 ? shade(fill, 0.965) : fill));
        }
        if (check != 0) for (int y = 6; y <= 13; y++) for (int x = 6; x <= 13; x++) im.setRGB(x, y, check);   // lit square
        return im;
    }

    static int shade(int argb, double f) {
        int a = argb >>> 24, r = (int) (((argb >> 16) & 255) * f), g = (int) (((argb >> 8) & 255) * f), b = (int) ((argb & 255) * f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int mix(int base, int over, int alpha) {
        int a = base >>> 24;
        int r = ((base >> 16 & 255) * (255 - alpha) + (over >> 16 & 255) * alpha) / 255;
        int g = ((base >> 8 & 255) * (255 - alpha) + (over >> 8 & 255) * alpha) / 255;
        int b = ((base & 255) * (255 - alpha) + (over & 255) * alpha) / 255;
        return a << 24 | r << 16 | g << 8 | b;
    }

    /** 32x32 charcoal tile with faint grain and, for lists, a 1-texel scanline every 4 rows. */
    static BufferedImage tile(int rgb, int alpha, boolean scanlines) {
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Random r = new Random(7);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                int a = alpha + r.nextInt(9) - 4;
                if (scanlines && y % 4 == 0) a = Math.min(255, a + 14);
                img.setRGB(x, y, (clamp(a) << 24) | rgb);
            }
        }
        return img;
    }

    /** 32x2: an orange rule with a dark shadow line, under (header) or over (footer) it. */
    static BufferedImage separator(boolean header) {
        BufferedImage img = new BufferedImage(32, 2, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 32; x++) {
            int lit = (x % 8 == 7 ? 0x90 : 0xD0) << 24 | ORANGE;   // a faint segment break every 8 texels
            int dark = 0xA0 << 24 | CHARCOAL;
            img.setRGB(x, header ? 0 : 1, lit);
            img.setRGB(x, header ? 1 : 0, dark);
        }
        return img;
    }

    static BufferedImage scale(BufferedImage src, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        // Step down by halves for a clean downscale from 512.
        BufferedImage cur = src;
        while (cur.getWidth() / 2 >= size) {
            BufferedImage half = new BufferedImage(cur.getWidth() / 2, cur.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
            Graphics2D h = half.createGraphics();
            h.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            h.drawImage(cur, 0, 0, half.getWidth(), half.getHeight(), null);
            h.dispose();
            cur = half;
        }
        g.drawImage(cur, 0, 0, size, size, null);
        g.dispose();
        return out;
    }

    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    static void write(BufferedImage img, File f) throws IOException {
        ImageIO.write(img, "png", f);
    }
}

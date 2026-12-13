// Bakes each All Clear ore into one texture: the host stone from the Minecraft client jar with the ore's veins
// drawn over it, and points the ore's block model at it as a plain cube_all.
//
// Run from the repo root:   java mod/tools/BakeOreTextures.java [path/to/minecraft-client.jar]
// (default jar: ~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar)
//
// Why one texture: shader packs (Complementary, Euphoria Patches) find an ore's glowing pixels by comparing each
// pixel with the average of the same texture's border, and skip any quad whose texture is not fully opaque when
// connected textures are on. A stone cube with a see-through vein overlay on a second quad gave them nothing to
// work with, so our ores stayed dark while every other ore glowed. The *_veins.png files stay the source art.

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipFile;

public class BakeOreTextures {
    static final String TEX = "mod/src/main/resources/assets/allclear/textures/block/";
    static final String MODELS = "mod/src/main/resources/assets/allclear/models/block/";

    /** ore name, host stone texture in the client jar */
    static final String[][] ORES = {
            {"cradlite", "deepslate"},
            {"vigilite", "netherrack"},
            {"hexium", "end_stone"},
    };

    public static void main(String[] args) throws Exception {
        String jar = args.length > 0 ? args[0]
                : System.getProperty("user.home") + "/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar";
        try (ZipFile zip = new ZipFile(jar)) {
            for (String[] ore : ORES) {
                BufferedImage base;
                try (InputStream in = zip.getInputStream(zip.getEntry("assets/minecraft/textures/block/" + ore[1] + ".png"))) {
                    base = ImageIO.read(in);
                }
                BufferedImage veins = ImageIO.read(new File(TEX + ore[0] + "_veins.png"));
                if (veins.getWidth() != base.getWidth() || veins.getHeight() != base.getHeight())
                    throw new IllegalStateException(ore[0] + ": veins and " + ore[1] + " differ in size");
                BufferedImage out = new BufferedImage(base.getWidth(), base.getHeight(), BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < base.getHeight(); y++) {
                    for (int x = 0; x < base.getWidth(); x++) {
                        int b = base.getRGB(x, y), v = veins.getRGB(x, y);
                        int a = v >>> 24;
                        // The model was cutout: any vein pixel at alpha >= 0.1 covered the stone completely.
                        out.setRGB(x, y, a >= 26 ? (0xFF000000 | (v & 0xFFFFFF)) : (0xFF000000 | (b & 0xFFFFFF)));
                    }
                }
                ImageIO.write(out, "png", new File(TEX + ore[0] + "_ore.png"));
                String model = "{\n  \"parent\": \"minecraft:block/cube_all\",\n  \"textures\": { \"all\": \"allclear:block/"
                        + ore[0] + "_ore\" }\n}\n";
                Files.writeString(new File(MODELS + ore[0] + "_ore.json").toPath(), model, StandardCharsets.UTF_8);
                System.out.println(ore[0] + "_ore: " + ore[1] + " + " + ore[0] + "_veins");
            }
        }
    }
}

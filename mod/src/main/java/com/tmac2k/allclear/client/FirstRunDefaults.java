package com.tmac2k.allclear.client;

import com.tmac2k.allclear.AllClear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * Client defaults the pack wants on, applied once (not every launch, and never over a player's own choice): shaders on
 * with the bundled Complementary pack, and subtitles on, since the horror runs on sound. A modpack update rewrites
 * shipped config files, so shipping {@code iris.properties} or {@code options.txt} would undo a player turning these off
 * on every update; this runs at the first title screen of each defaults {@link #VERSION} and leaves a marker.
 */
public final class FirstRunDefaults {
    private FirstRunDefaults() {}

    /** Raise to apply a new set of defaults once more. */
    static final int VERSION = 1;
    static final Path MARKER = Path.of("config", "allclear-client-defaults.json");
    private static boolean done;

    public static void register(IEventBus forgeBus) {
        forgeBus.addListener(FirstRunDefaults::onScreen);
    }

    private static void onScreen(ScreenEvent.Opening event) {
        if (done || !(event.getNewScreen() instanceof TitleScreen)) return;
        done = true;
        try {
            if (Files.exists(MARKER) && Files.readString(MARKER).contains("\"version\": " + VERSION)) return;
            // The dev instance's scripted shots shouldn't change look between runs.
            boolean shots = !System.getProperty("allclear.shots", "").isEmpty()
                    || Files.exists(Path.of("allclear-shots.txt")) || Files.exists(Path.of("allclear-shots.done"));
            if (!shots) {
                shaders();
                subtitles();
            }
            Files.createDirectories(MARKER.getParent());
            Files.writeString(MARKER, "{\n  \"version\": " + VERSION + "\n}\n");
        } catch (Exception e) {
            AllClear.LOGGER.warn("[DEFAULTS] couldn't apply the first-run client defaults", e);
        }
    }

    /** Subtitles on: the Restless hunt by sound, and so does the player. */
    static void subtitles() {
        var options = Minecraft.getInstance().options;
        if (Boolean.TRUE.equals(options.showSubtitles().get())) return;
        options.showSubtitles().set(true);
        options.save();
        AllClear.LOGGER.info("[DEFAULTS] subtitles on");
    }

    /**
     * Shaders on with the bundled pack, through Iris's own config (by reflection: Iris is in the pack, not a dependency),
     * only if no shader pack has been chosen yet. The Euphoria-patched folder if it's there, else the plain zip.
     */
    static void shaders() throws Exception {
        Class<?> iris;
        try {
            iris = Class.forName("net.irisshaders.iris.Iris");
        } catch (ClassNotFoundException e) {
            return;   // no Iris (dev): nothing to do
        }
        Object config = iris.getMethod("getIrisConfig").invoke(null);
        java.util.Optional<?> current = (java.util.Optional<?>) config.getClass().getMethod("getShaderPackName").invoke(config);
        if (current.isPresent()) return;   // the player (or an earlier version) already chose
        String pack = bundledPack();
        if (pack == null) return;
        config.getClass().getMethod("setShaderPackName", String.class).invoke(config, pack);
        config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, true);
        config.getClass().getMethod("save").invoke(config);
        iris.getMethod("reload").invoke(null);
        AllClear.LOGGER.info("[DEFAULTS] shaders on: {}", pack);
    }

    static String bundledPack() throws java.io.IOException {
        Path dir = Path.of("shaderpacks");
        if (!Files.isDirectory(dir)) return null;
        try (Stream<Path> s = Files.list(dir)) {
            var names = s.map(p -> p.getFileName().toString()).filter(n -> n.startsWith("ComplementaryUnbound")).sorted().toList();
            for (String n : names) if (n.contains("Euphoria")) return n;
            for (String n : names) if (n.endsWith(".zip")) return n;
            return names.isEmpty() ? null : names.get(0);
        }
    }
}

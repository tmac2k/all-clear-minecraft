package com.tmac2k.allclear.cinematic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Reads the mod's real resources from the test classpath, standing in for Minecraft's resource manager. */
final class ShippedResources {
    private ShippedResources() {}

    static final String ACT0 = "/assets/allclear/cinematics/act0.json";

    static InputStream open(String path) {
        InputStream in = ShippedResources.class.getResourceAsStream(path);
        if (in == null) throw new IllegalStateException("missing resource " + path);
        return in;
    }

    static Reader reader(String path) {
        return new InputStreamReader(open(path), StandardCharsets.UTF_8);
    }

    static boolean exists(String path) {
        try (InputStream in = ShippedResources.class.getResourceAsStream(path)) {
            return in != null;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static JsonObject json(String path) {
        try (Reader r = reader(path)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static JsonObject lang() {
        return json("/assets/allclear/lang/en_us.json");
    }

    /** {@code ns:path} → classpath path of the resource. */
    static String path(String id) {
        int c = id.indexOf(':');
        return "/assets/" + id.substring(0, c) + "/" + id.substring(c + 1);
    }

    /** Checks backed by the shipped textures, en_us.json and sounds.json. */
    static CinematicLoader.Checks checks() {
        JsonObject lang = lang();
        JsonObject sounds = json("/assets/allclear/sounds.json");
        return new CinematicLoader.Checks() {
            @Override
            public boolean textureExists(String id) {
                return exists(path(id));
            }

            @Override
            public boolean translationExists(String key) {
                return lang.has(key);
            }

            @Override
            public boolean soundExists(String id) {
                // The score's events live in the music jar; MusicJarTest holds MusicTracks to that jar's sounds.json.
                String score = com.tmac2k.allclear.client.MusicTracks.NAMESPACE + ":";
                if (id.startsWith(score)) return com.tmac2k.allclear.client.MusicTracks.events().contains(id.substring(score.length()));
                return id.startsWith("allclear:") && sounds.has(id.substring("allclear:".length()));
            }
        };
    }

    static CinematicDefinition act0() {
        try (Reader r = reader(ACT0)) {
            CinematicLoader.Result result = CinematicLoader.parse(r, checks());
            if (!result.ok()) throw new AssertionError("act0.json invalid: " + result.errors());
            return result.definition();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

package com.tmac2k.allclear.cinematic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.jetbrains.annotations.Nullable;

/**
 * Reads and validates a cinematic JSON file (schema version 1, see
 * {@code assets/allclear/cinematics/act0.json}). Nothing here touches Minecraft: the caller passes
 * {@link Checks} that know which textures, translation keys and sounds exist, so the same code runs
 * in the client (against the resource manager) and in unit tests.
 *
 * <p>Errors make the file unusable (the cinematic shows its error screen and the story carries on).
 * Warnings are logged and the scene still plays: a missing texture draws a plain backdrop, a missing
 * sound plays nothing.
 */
public final class CinematicLoader {
    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_SCENES = 64;
    public static final int MIN_SCENE_MS = 1000;
    public static final int MAX_SCENE_MS = 120_000;
    public static final int MAX_TOTAL_MS = 15 * 60_000;
    public static final double MAX_SCALE = 1.10;
    public static final double MAX_PAN = 0.05;
    public static final int MAX_OVERLAY_LINES = 12;

    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern SCENE_ID = Pattern.compile("[a-z0-9_]{1,64}");
    private static final Pattern TEXTURE = Pattern.compile("[a-z0-9_.-]+:textures/[a-z0-9_./-]+\\.png");
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_.-]{1,128}");

    private CinematicLoader() {}

    /** What exists in the loaded resources. */
    public interface Checks {
        boolean textureExists(String id);

        boolean translationExists(String key);

        boolean soundExists(String id);

        Checks ALL = new Checks() {
            @Override public boolean textureExists(String id) { return true; }
            @Override public boolean translationExists(String key) { return true; }
            @Override public boolean soundExists(String id) { return true; }
        };
    }

    /** The parsed definition (null when there are errors) plus everything worth logging. */
    public record Result(@Nullable CinematicDefinition definition, List<String> errors, List<String> warnings,
                         Set<String> missingTextures) {
        public boolean ok() {
            return definition != null;
        }
    }

    public static Result parse(Reader reader, Checks checks) {
        JsonElement root;
        try {
            root = JsonParser.parseReader(reader);
        } catch (JsonParseException | IllegalStateException e) {
            return new Result(null, List.of("not valid JSON: " + e.getMessage()), List.of(), Set.of());
        }
        return parse(root, checks);
    }

    public static Result parse(JsonElement root, Checks checks) {
        Ctx c = new Ctx(checks);
        CinematicDefinition def = null;
        try {
            def = read(root, c);
        } catch (RuntimeException e) {
            // Wrong types and the like: reported as one error rather than thrown at the caller.
            c.error("unreadable: " + e);
        }
        return new Result(c.errors.isEmpty() ? def : null, List.copyOf(c.errors), List.copyOf(c.warnings),
                Set.copyOf(c.missingTextures));
    }

    private static final class Ctx {
        final Checks checks;
        final List<String> errors = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        final Set<String> missingTextures = new LinkedHashSet<>();

        Ctx(Checks checks) {
            this.checks = checks;
        }

        void error(String msg) {
            errors.add(msg);
        }

        void warn(String msg) {
            warnings.add(msg);
        }
    }

    @Nullable
    private static CinematicDefinition read(JsonElement rootEl, Ctx c) {
        if (!rootEl.isJsonObject()) {
            c.error("top level must be an object");
            return null;
        }
        JsonObject root = rootEl.getAsJsonObject();

        int schema = intField(root, "schemaVersion", -1, c, "");
        if (schema != SCHEMA_VERSION) {
            c.error("schemaVersion must be " + SCHEMA_VERSION + " (was " + schema + ")");
            return null;
        }
        String id = string(root, "id", null, c, "");
        if (id != null && !ID.matcher(id).matches()) c.error("id '" + id + "' is not namespace:path");
        String titleKey = optionalKey(root, "titleKey", c, "");
        String title = string(root, "title", "", c, "");
        int total = intField(root, "totalDurationMs", -1, c, "");
        int completionVersion = intField(root, "completionVersion", 1, c, "");
        if (completionVersion < 1) c.error("completionVersion must be at least 1");

        CinematicDefinition.Audio audio = readAudio(root, c);

        JsonElement scenesEl = root.get("scenes");
        if (scenesEl == null || !scenesEl.isJsonArray() || scenesEl.getAsJsonArray().isEmpty()) {
            c.error("scenes must be a non-empty array");
            return null;
        }
        JsonArray arr = scenesEl.getAsJsonArray();
        if (arr.size() > MAX_SCENES) {
            c.error("too many scenes (" + arr.size() + " > " + MAX_SCENES + ")");
            return null;
        }
        List<CinematicScene> scenes = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        long sum = 0;
        for (int i = 0; i < arr.size(); i++) {
            String where = "scene " + (i + 1);
            if (!arr.get(i).isJsonObject()) {
                c.error(where + ": must be an object");
                continue;
            }
            CinematicScene s = readScene(arr.get(i).getAsJsonObject(), where, c);
            if (s == null) continue;
            if (!ids.add(s.id())) c.error(where + ": duplicate id '" + s.id() + "'");
            sum += s.durationMs();
            scenes.add(s);
        }
        if (sum > MAX_TOTAL_MS) c.error("total length " + sum + " ms is over the limit of " + MAX_TOTAL_MS);
        if (total >= 0 && c.errors.isEmpty() && total != sum) {
            c.error("totalDurationMs is " + total + " but the scenes add up to " + sum);
        }
        for (String sid : audio.signalSceneIds()) {
            if (!ids.contains(sid)) c.warn("audio.signalSceneIds names unknown scene '" + sid + "'");
        }
        if (!c.errors.isEmpty()) return null;
        return new CinematicDefinition(schema, id, titleKey, title, (int) sum, completionVersion, audio, List.copyOf(scenes));
    }

    private static CinematicDefinition.Audio readAudio(JsonObject root, Ctx c) {
        JsonElement el = root.get("audio");
        if (el == null || el.isJsonNull()) return CinematicDefinition.Audio.NONE;
        if (!el.isJsonObject()) {
            c.error("audio must be an object");
            return CinematicDefinition.Audio.NONE;
        }
        JsonObject a = el.getAsJsonObject();
        String score = soundId(a, "score", c);
        String music = soundId(a, "music", c);
        String signal = soundId(a, "signal", c);
        Set<String> signalScenes = new LinkedHashSet<>();
        JsonElement list = a.get("signalSceneIds");
        if (list != null && list.isJsonArray()) {
            for (JsonElement e : list.getAsJsonArray()) {
                if (isString(e)) signalScenes.add(e.getAsString());
                else c.error("audio.signalSceneIds must hold strings");
            }
        }
        return new CinematicDefinition.Audio(score, music, signal, Set.copyOf(signalScenes));
    }

    @Nullable
    private static String soundId(JsonObject a, String field, Ctx c) {
        String s = string(a, field, "", c, "audio.");
        if (s == null || s.isEmpty()) return null;
        if (!ID.matcher(s).matches()) {
            c.error("audio." + field + " '" + s + "' is not namespace:path");
            return null;
        }
        if (!c.checks.soundExists(s)) {
            c.warn("audio." + field + ": no sound event '" + s + "'; it will be silent");
            return null;
        }
        return s;
    }

    @Nullable
    private static CinematicScene readScene(JsonObject o, String where, Ctx c) {
        int errorsBefore = c.errors.size();
        String id = string(o, "id", null, c, where + ".");
        if (id != null && !SCENE_ID.matcher(id).matches()) c.error(where + ": id '" + id + "' must be [a-z0-9_]");
        if (id != null) where = where + " (" + id + ")";

        String texture = string(o, "texture", null, c, where + ".");
        if (texture != null && !TEXTURE.matcher(texture).matches()) {
            c.error(where + ": texture '" + texture + "' must be a full id like ns:textures/.../name.png");
        } else if (texture != null && !c.checks.textureExists(texture)) {
            c.warn(where + ": texture " + texture + " is missing; a plain backdrop is drawn instead");
            c.missingTextures.add(texture);
        }

        int duration = intField(o, "durationMs", -1, c, where + ".");
        int fadeIn = intField(o, "fadeInMs", 0, c, where + ".");
        int fadeOut = intField(o, "fadeOutMs", 0, c, where + ".");
        if (duration < MIN_SCENE_MS || duration > MAX_SCENE_MS) {
            c.error(where + ": durationMs must be " + MIN_SCENE_MS + "–" + MAX_SCENE_MS + " (was " + duration + ")");
        }
        int blackHold = intField(o, "blackHoldMs", 0, c, where + ".");
        if (fadeIn < 0 || fadeOut < 0 || blackHold < 0 || blackHold + fadeIn + fadeOut > duration) {
            c.error(where + ": fades (and blackHoldMs) must be positive and fit inside the scene");
        }

        String titleKey = requiredKey(o, "titleKey", c, where);
        String locationKey = requiredKey(o, "locationKey", c, where);
        String narrationKey = requiredKey(o, "narrationKey", c, where);

        CinematicScene.Overlay overlay = CinematicScene.Overlay.NARRATIVE;
        String overlayName = string(o, "overlay", "narrative", c, where + ".");
        if (overlayName != null) {
            overlay = CinematicScene.Overlay.byJson(overlayName);
            if (overlay == null) c.error(where + ": unknown overlay '" + overlayName + "'");
        }
        CinematicScene.Planet planet = CinematicScene.Planet.NONE;
        String planetName = string(o, "planet", "none", c, where + ".");
        if (planetName != null) {
            planet = CinematicScene.Planet.byJson(planetName);
            if (planet == null) c.error(where + ": unknown planet '" + planetName + "'");
        }
        CinematicScene.Anchor anchor = CinematicScene.Anchor.RIGHT;
        String anchorName = string(o, "overlayAnchor", "right", c, where + ".");
        if (anchorName != null) {
            anchor = CinematicScene.Anchor.byJson(anchorName);
            if (anchor == null) c.error(where + ": overlayAnchor must be left or right");
        }

        CinematicScene.Motion motion = readMotion(o, where, c);

        int narrStart = intField(o, "narrationStartMs", 0, c, where + ".");
        int narrEnd = intField(o, "narrationEndMs", duration, c, where + ".");
        if (narrStart < 0 || narrEnd <= narrStart || narrEnd > duration) {
            c.error(where + ": narration must start before it ends, inside the scene");
        } else if (narrEnd - narrStart < 2 * CinematicScene.CAPTION_FADE_MS) {
            c.error(where + ": narration needs at least " + 2 * CinematicScene.CAPTION_FADE_MS + " ms on screen");
        }
        if (narrStart < blackHold) c.error(where + ": narration must not start while the scene is held on black");

        List<CinematicScene.Caption> captions = readCaptions(o, where, narrStart, narrEnd, c);

        double ambient = doubleField(o, "ambientLevel", 1.0, c, where + ".");
        if (!(ambient >= 0.0 && ambient <= 1.0)) c.error(where + ": ambientLevel must be 0–1");

        List<String> overlayKeys = new ArrayList<>();
        JsonElement keysEl = o.get("overlayKeys");
        if (keysEl != null && !keysEl.isJsonNull()) {
            if (!keysEl.isJsonArray()) {
                c.error(where + ": overlayKeys must be an array");
            } else {
                for (JsonElement e : keysEl.getAsJsonArray()) {
                    if (!isString(e) || !KEY.matcher(e.getAsString()).matches()) {
                        c.error(where + ": overlayKeys must hold translation keys");
                    } else {
                        checkKey(e.getAsString(), c, where);
                        overlayKeys.add(e.getAsString());
                    }
                }
            }
        }
        if (overlayKeys.size() > MAX_OVERLAY_LINES) c.error(where + ": more than " + MAX_OVERLAY_LINES + " overlay lines");
        if (overlay != null && overlay.hasPanel() && overlayKeys.isEmpty()) {
            c.error(where + ": overlay '" + overlay.json + "' needs overlayKeys");
        }
        String overlayTitleKey = optionalKey(o, "overlayTitleKey", c, where);
        String titleCardKey = optionalKey(o, "titleCardKey", c, where);

        CinematicScene.EndCard endCard = null;
        JsonElement cardEl = o.get("endCard");
        if (cardEl != null && !cardEl.isJsonNull()) {
            if (!cardEl.isJsonObject()) {
                c.error(where + ": endCard must be an object");
            } else {
                JsonObject card = cardEl.getAsJsonObject();
                String textKey = requiredKey(card, "textKey", c, where + " endCard");
                int cardMs = intField(card, "durationMs", -1, c, where + ".endCard.");
                JsonElement inc = card.get("includedInSceneDuration");
                if (inc != null && !(inc.isJsonPrimitive() && inc.getAsJsonPrimitive().isBoolean() && inc.getAsBoolean())) {
                    c.error(where + ": endCard.includedInSceneDuration must be true (cards never add time)");
                }
                if (cardMs <= 0 || duration - cardMs < narrEnd) {
                    c.error(where + ": endCard must fit between the end of the narration and the end of the scene");
                }
                endCard = new CinematicScene.EndCard(textKey, cardMs);
            }
        }

        if (c.errors.size() != errorsBefore) return null;
        return new CinematicScene(id, texture, duration, fadeIn, fadeOut, titleKey, locationKey, narrationKey,
                overlay, planet, motion, narrStart, narrEnd, List.copyOf(overlayKeys), overlayTitleKey, anchor,
                titleCardKey, endCard, blackHold, captions, (float) ambient);
    }

    /**
     * Optional sequential captions: in order, never overlapping, each long enough to fade in and out,
     * inside the narration window and ending with it (so manual advance holds on the last line).
     */
    private static List<CinematicScene.Caption> readCaptions(JsonObject o, String where, int narrStart, int narrEnd, Ctx c) {
        JsonElement el = o.get("captions");
        if (el == null || el.isJsonNull()) return List.of();
        if (!el.isJsonArray() || el.getAsJsonArray().isEmpty()) {
            c.error(where + ": captions must be a non-empty array");
            return List.of();
        }
        List<CinematicScene.Caption> out = new ArrayList<>();
        int prevEnd = narrStart;
        for (JsonElement e : el.getAsJsonArray()) {
            if (!e.isJsonObject()) {
                c.error(where + ": each caption must be an object");
                continue;
            }
            JsonObject cap = e.getAsJsonObject();
            String key = requiredKey(cap, "key", c, where + " caption");
            int start = intField(cap, "startMs", -1, c, where + ".captions.");
            int end = intField(cap, "endMs", -1, c, where + ".captions.");
            if (start < prevEnd || end > narrEnd) {
                c.error(where + ": captions must be in order, not overlap, and sit inside the narration window");
            } else if (end - start < 2 * CinematicScene.CAPTION_FADE_MS) {
                c.error(where + ": each caption needs at least " + 2 * CinematicScene.CAPTION_FADE_MS + " ms on screen");
            }
            prevEnd = Math.max(prevEnd, end);
            if (key != null) out.add(new CinematicScene.Caption(key, start, end));
        }
        if (!out.isEmpty() && out.get(out.size() - 1).endMs() != narrEnd) {
            c.error(where + ": the last caption must end at narrationEndMs");
        }
        if (out.size() > MAX_OVERLAY_LINES) c.error(where + ": more than " + MAX_OVERLAY_LINES + " captions");
        return List.copyOf(out);
    }

    private static CinematicScene.Motion readMotion(JsonObject o, String where, Ctx c) {
        JsonElement el = o.get("motion");
        if (el == null || el.isJsonNull()) return CinematicScene.Motion.NONE;
        if (!el.isJsonObject()) {
            c.error(where + ": motion must be an object");
            return CinematicScene.Motion.NONE;
        }
        JsonObject m = el.getAsJsonObject();
        String presetName = string(m, "preset", "static", c, where + ".motion.");
        CinematicScene.MotionPreset preset = presetName == null ? null : CinematicScene.MotionPreset.byJson(presetName);
        if (preset == null) {
            c.error(where + ": unknown motion preset '" + presetName + "'");
            return CinematicScene.Motion.NONE;
        }
        double scale = doubleField(m, "maxScale", 1.0, c, where + ".motion.");
        double pan = doubleField(m, "maxPanFraction", 0.0, c, where + ".motion.");
        if (!(scale >= 1.0 && scale <= MAX_SCALE)) c.error(where + ": motion.maxScale must be 1.0–" + MAX_SCALE);
        if (!(pan >= 0.0 && pan <= MAX_PAN)) c.error(where + ": motion.maxPanFraction must be 0–" + MAX_PAN);
        return new CinematicScene.Motion(preset, scale, pan);
    }

    // ---------------------------------------------------------------- field helpers

    private static boolean isString(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString();
    }

    /** A string field; {@code def == null} makes it required. Returns null after reporting an error. */
    @Nullable
    private static String string(JsonObject o, String field, @Nullable String def, Ctx c, String prefix) {
        JsonElement e = o.get(field);
        if (e == null || e.isJsonNull()) {
            if (def == null) c.error(prefix + field + " is required");
            return def;
        }
        if (!isString(e)) {
            c.error(prefix + field + " must be a string");
            return null;
        }
        return e.getAsString();
    }

    private static int intField(JsonObject o, String field, int def, Ctx c, String prefix) {
        JsonElement e = o.get(field);
        if (e == null || e.isJsonNull()) {
            if (def < 0) c.error(prefix + field + " is required");
            return def;
        }
        if (!(e.isJsonPrimitive() && ((JsonPrimitive) e).isNumber())) {
            c.error(prefix + field + " must be a number");
            return def;
        }
        double d = e.getAsDouble();
        if (!Double.isFinite(d) || d != Math.rint(d) || d < Integer.MIN_VALUE || d > Integer.MAX_VALUE) {
            c.error(prefix + field + " must be a whole number");
            return def;
        }
        return (int) d;
    }

    private static double doubleField(JsonObject o, String field, double def, Ctx c, String prefix) {
        JsonElement e = o.get(field);
        if (e == null || e.isJsonNull()) return def;
        if (!(e.isJsonPrimitive() && ((JsonPrimitive) e).isNumber()) || !Double.isFinite(e.getAsDouble())) {
            c.error(prefix + field + " must be a finite number");
            return def;
        }
        return e.getAsDouble();
    }

    @Nullable
    private static String requiredKey(JsonObject o, String field, Ctx c, String where) {
        String key = string(o, field, null, c, where + ": ");
        if (key == null) return null;
        if (!KEY.matcher(key).matches()) {
            c.error(where + ": " + field + " '" + key + "' is not a translation key");
            return null;
        }
        checkKey(key, c, where);
        return key;
    }

    @Nullable
    private static String optionalKey(JsonObject o, String field, Ctx c, String where) {
        JsonElement e = o.get(field);
        if (e == null || e.isJsonNull()) return null;
        return requiredKey(o, field, c, where);
    }

    /** Story text must be readable with sound off, so a missing translation is an error. */
    private static void checkKey(String key, Ctx c, String where) {
        if (!c.checks.translationExists(key)) c.error(where + ": no translation for '" + key + "'");
    }
}

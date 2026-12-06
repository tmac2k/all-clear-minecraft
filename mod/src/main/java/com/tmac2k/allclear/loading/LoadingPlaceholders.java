package com.tmac2k.allclear.loading;

import de.keksuccino.fancymenu.customization.placeholder.DeserializedPlaceholderString;
import de.keksuccino.fancymenu.customization.placeholder.Placeholder;
import de.keksuccino.fancymenu.customization.placeholder.PlaceholderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Overlay;
import net.neoforged.fml.loading.progress.ProgressMeter;
import net.neoforged.fml.loading.progress.StartupNotificationManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The FancyMenu placeholders. Only loaded when FancyMenu is present. */
final class LoadingPlaceholders {
    private static final int MAX_LINE = 110;
    private static final String CATEGORY = "All Clear";

    private LoadingPlaceholders() {}

    static void register() {
        PlaceholderRegistry.register(new Messages());
        PlaceholderRegistry.register(new Done());
    }

    /**
     * {@code {"placeholder":"allclear_loading_messages","values":{"lines":"3"}}}: the newest genuine
     * NeoForge startup messages, oldest first, one per line. When NeoForge reports a progress meter
     * with steps, the first line is that meter ("Loading mods  132/271"). Text exactly as NeoForge
     * reports it; only control characters are removed and very long lines are shortened.
     */
    static final class Messages extends Placeholder {
        Messages() { super("allclear_loading_messages"); }

        @Override
        public String getReplacementFor(DeserializedPlaceholderString dps) {
            int lines = 3;
            try {
                String v = dps.values.get("lines");
                if (v != null) lines = Math.max(1, Math.min(8, Integer.parseInt(v.trim())));
            } catch (NumberFormatException ignored) {
            }
            List<String> out = new ArrayList<>(lines);
            try {
                for (ProgressMeter meter : StartupNotificationManager.getCurrentProgress()) {
                    if (meter.steps() > 0) {
                        String label = meter.label() != null ? meter.label().getText() : meter.name();
                        out.add(clean(label) + "  " + Math.min(meter.current(), meter.steps()) + "/" + meter.steps());
                        break;
                    }
                }
                List<StartupNotificationManager.AgeMessage> messages = new ArrayList<>(StartupNotificationManager.getMessages());
                messages.sort(Comparator.comparingInt(StartupNotificationManager.AgeMessage::age)); // newest first
                List<String> newest = new ArrayList<>();
                for (StartupNotificationManager.AgeMessage m : messages) {
                    if (newest.size() >= lines - out.size()) break;
                    String text = clean(m.message().getText());
                    if (!text.isEmpty() && !newest.contains(text)) newest.add(text);
                }
                for (int i = newest.size() - 1; i >= 0; i--) out.add(newest.get(i));
            } catch (Throwable t) {
                return "";
            }
            return String.join("\n", out);
        }

        @Override public List<String> getValueNames() { return List.of("lines"); }
        @Override public String getDisplayName() { return "All Clear: loading messages"; }
        @Override public List<String> getDescription() { return List.of("Newest NeoForge startup messages, one per line."); }
        @Override public String getCategory() { return CATEGORY; }
        @Override public DeserializedPlaceholderString getDefaultPlaceholderString() {
            return new DeserializedPlaceholderString(getIdentifier(), new HashMap<>(Map.of("lines", "3")), "");
        }
    }

    /**
     * {@code {"placeholder":"allclear_loading_done"}}: "true" once the resource load shown by the
     * loading overlay has finished (the moment the overlay starts fading out), "false" while it runs.
     */
    static final class Done extends Placeholder {
        Done() { super("allclear_loading_done"); }

        @Override
        public String getReplacementFor(DeserializedPlaceholderString dps) {
            try {
                Overlay overlay = Minecraft.getInstance().getOverlay();
                if (overlay instanceof LoadingOverlay loading) return loading.reload.isDone() ? "true" : "false";
                return "true"; // no loading overlay: nothing is loading
            } catch (Throwable t) {
                return "false";
            }
        }

        @Override public List<String> getValueNames() { return null; }
        @Override public String getDisplayName() { return "All Clear: resource load finished"; }
        @Override public List<String> getDescription() { return List.of("true once Minecraft's resource load has finished, else false."); }
        @Override public String getCategory() { return CATEGORY; }
        @Override public DeserializedPlaceholderString getDefaultPlaceholderString() {
            return new DeserializedPlaceholderString(getIdentifier(), new HashMap<>(), "");
        }
    }

    static String clean(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(Math.min(s.length(), MAX_LINE + 3));
        for (int i = 0; i < s.length() && b.length() < MAX_LINE; i++) {
            char c = s.charAt(i);
            if (c == '\n' || c == '\r' || c == '\t') c = ' ';
            if (c < 32 || c == '§' || c == '{' || c == '}') continue; // control, formatting codes, placeholder syntax
            b.append(c);
        }
        if (s.length() > MAX_LINE) b.append("...");
        return b.toString().strip();
    }
}

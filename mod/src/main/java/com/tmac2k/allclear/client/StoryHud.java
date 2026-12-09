package com.tmac2k.allclear.client;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.network.StoryNetwork;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * The story's two HUD pieces:
 * <ul>
 *   <li><b>Thoughts</b>: a caption above the hotbar, orange for the player's own voice and cyan for
 *       STEWARD, fading in and out over about six seconds. The line also goes to chat.</li>
 *   <li><b>The visor timer</b>: on day one only, "SUNSET IN 6:40" at the top of the screen, turning
 *       orange for the last three minutes.</li>
 * </ul>
 */
public final class StoryHud {
    private StoryHud() {}

    /** The player's orange (the suit, flares, lander lights) and STEWARD's cyan, from the color language. */
    static final int ORANGE = 0xFFB25A, CYAN = 0x8FF4FF, VISOR = 0xD8E6EE, MARIAN = 0xF6D9B8;   // Marian: warm, dusty, human
    /** The freed Pilgrim crew: suit white with a touch of green, so they never read as Marian. */
    static final int CREW = 0xC9F2C7;
    /** C0: each of the five crew in their own colour and chime (Adeyemi, Voss, Castillo, Mori, Haddad); the name leads every line too. */
    static final int[] CREW_COLOR = {0xF5E27A, 0xA9C4F5, 0xF2A9B9, 0xA8D98C, 0xC9F2C7};
    static final float[] CREW_PITCH = {1.25F, 0.95F, 1.15F, 0.85F, 1.0F, 1.0F};
    private static final int THOUGHT_TICKS = 130, FADE = 15;

    private static Component thought;
    private static int thoughtColor;
    private static int thoughtAge = -1;
    private static int sunsetTick = -1;

    public static void register(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener(StoryHud::onRegisterLayers);
        gameBus.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post e) -> {
            if (thoughtAge >= 0 && ++thoughtAge > THOUGHT_TICKS) {
                thoughtAge = -1;
                // Into chat once the caption has faded, so it can be scrolled back without showing twice at once.
                Minecraft mc = Minecraft.getInstance();
                if (thought != null && StorySettings.chatEcho() && mc.gui != null) mc.gui.getChat().addMessage(thought);
            }
        });
        StoryNetwork.setClientHandlers(StoryHud::onThought, v -> sunsetTick = v.sunsetTick());
        StoryNetwork.setClientObjectiveHandler(StoryHud::onObjective);
        StoryNetwork.setClientReadinessHandler(StoryHud::onReadiness);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent e) -> e.register(RECALL));
        gameBus.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post e) -> {
            while (RECALL.consumeClick()) toggleCard();
            // A pinned card holds once it has faded in; otherwise it shows for CARD_TICKS and fades.
            if (cardAge >= 0 && !(StorySettings.cardPinned() && cardAge >= CARD_FADE) && ++cardAge > CARD_TICKS) cardAge = -1;
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> {
            objective = null;
            readiness = null;
            cardAge = -1;
        });
    }

    private static void onThought(StoryNetwork.Thought t) {
        if (!StorySettings.thoughts()) return;
        // A line cut short by the next one still goes to chat, so nothing the story says is lost.
        Minecraft mc = Minecraft.getInstance();
        if (thoughtAge >= 0 && thought != null && StorySettings.chatEcho() && mc.gui != null) mc.gui.getChat().addMessage(thought);
        // Someone speaking (STEWARD, Marian, the crew) chimes, so the line isn't missed while looking away.
        // Your own thoughts stay quiet.
        if (t.voice() != 0) mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                t.voice() == 1 ? net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME : net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT.value(),
                t.voice() == 1 ? 1.5F : t.voice() == 2 ? 0.7F : t.voice() > 10 ? CREW_PITCH[Math.min(5, t.voice() - 11)] : 1.1F, 0.5F));
        thoughtColor = t.voice() == 1 ? CYAN : t.voice() == 2 ? MARIAN : t.voice() == 3 ? CREW : t.voice() == 4 ? 0xE6E2F2   // 4: Adam, pale
                : t.voice() > 10 ? CREW_COLOR[Math.min(4, t.voice() - 11)] : ORANGE;
        thought = Component.translatable(t.key(), t.args().toArray()).withStyle(Style.EMPTY.withItalic(true).withColor(TextColor.fromRgb(thoughtColor)));
        thoughtAge = 0;
        AllClear.LOGGER.info("[STORY] thought {}", t.key());
    }

    private static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.OVERLAY_MESSAGE, AllClear.id("thought"), StoryHud::renderThought);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, AllClear.id("visor"), StoryHud::renderVisor);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, AllClear.id("lens"), StoryHud::renderLens);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, AllClear.id("objective"), StoryHud::renderObjective);
    }

    // ---- Visor guidance (game plan stage 13): the objective card and the distance marker ----

    /**
     * The objective key: pins the card on screen, or hides a pinned card. The choice is saved, so a pinned
     * card stays pinned across objectives and sessions.
     */
    private static void toggleCard() {
        Minecraft mc = Minecraft.getInstance();
        boolean pin = !StorySettings.cardPinned();
        StorySettings.setCardPinned(pin);
        if (pin) {
            if (cardAge < 0 || cardAge > CARD_FADE) cardAge = 0;   // fade in (or stay, if it was fading in)
        } else if (cardAge >= 0) {
            cardAge = CARD_TICKS - CARD_FADE;   // fade out now
        }
        if (mc.gui != null) mc.gui.setOverlayMessage(Component.translatable(
                pin ? "hud.allclear.objective.pinned" : "hud.allclear.objective.unpinned", RECALL.getTranslatedKeyMessage()), false);
    }

    /** Pins or hides the card. Rebindable under All Clear in Controls. */
    static final net.minecraft.client.KeyMapping RECALL = new net.minecraft.client.KeyMapping(
            "key.allclear.objective", org.lwjgl.glfw.GLFW.GLFW_KEY_O, "key.categories.allclear");
    /** How long the card stays up after it changes or is recalled, and its fade, in ticks. */
    private static final int CARD_TICKS = 160, CARD_FADE = 10;
    private static final int HINT = 0xA9B4BC, MET = 0x9CFF7A, NOTE = 0x6F7A82;
    /** Within this many blocks of a target you're there: the marker steps aside. */
    private static final int MARKER_HIDE = 8;

    private static StoryNetwork.Objective objective;
    private static int cardAge = -1;

    /** Proposal D3: the last readiness the server sent, and when its last move landed (ms) for the +/- tag. */
    private static StoryNetwork.Readiness readiness;
    private static long readinessMovedAt;
    private static final long DELTA_MS = 3000;
    private static final int LAUNCHED = 0xC05050;

    private static void onReadiness(StoryNetwork.Readiness r) {
        readiness = r;
        if (r.delta() == 0) return;
        readinessMovedAt = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        if (r.delta() > 0) mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 0.6F));
    }

    /** One dim line under the card and marker: never on a clock, only redrawn when it moves. */
    private static void drawReadiness(GuiGraphics g, Font font, int x, int y) {
        StoryNetwork.Readiness r = readiness;
        if (r == null || r.mode() == 3) return;
        int alpha = 0x99 << 24;
        if (r.mode() == 2) {
            g.drawString(font, Component.translatable("hud.allclear.readiness.launched"), x, y, alpha | LAUNCHED, true);
            return;
        }
        int color = r.mode() == 1 ? MARIAN : CYAN;
        Component line = Component.translatable("hud.allclear.readiness", r.value());
        g.drawString(font, line, x, y, alpha | color, true);
        if (r.delta() != 0 && System.currentTimeMillis() - readinessMovedAt < DELTA_MS) {
            String tag = (r.delta() > 0 ? "+" : "") + r.delta();
            g.drawString(font, tag, x + font.width(line) + 4, y, 0xFF000000 | (r.delta() > 0 ? color : MARIAN), true);
        }
    }

    private static void onObjective(StoryNetwork.Objective o) {
        if (o.id().isEmpty()) {
            objective = null;
            cardAge = -1;
            return;
        }
        // A new objective, or progress on it (a counter or a check), brings the card up.
        boolean changed = objective == null || !objective.id().equals(o.id()) || objective.have() != o.have() || objective.ticked() != o.ticked()
                || objective.relay() != o.relay();
        objective = o;
        // A pinned card already on screen just updates in place, without fading in again.
        if (changed && !(StorySettings.cardPinned() && cardAge >= 0)) cardAge = 0;
        AllClear.LOGGER.info("[STORY] objective {} {}/{} marker={}", o.id(), o.have(), o.need(), o.hasTarget() ? net.minecraft.core.BlockPos.of(o.target()).toShortString() : "none");
    }

    /** True while the day-one sunset line is on screen (the card sits under it). */
    private static boolean visorShowing(Minecraft mc) {
        return sunsetTick >= 0 && mc.level != null && sunsetTick - mc.level.getDayTime() % 24000L > 0;
    }

    private static void renderObjective(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        StoryNetwork.Objective o = objective;
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        StorySettings.Guidance mode = StorySettings.guidance();
        if (mode == StorySettings.Guidance.OFF) return;
        Font font = mc.font;
        int x = 8, y = visorShowing(mc) ? 26 : 8;
        int below = y;   // where the marker goes: under the card, or in its place
        if (o != null && mode == StorySettings.Guidance.ALL && cardAge >= 0) {
            float t = cardAge + delta.getGameTimeDeltaPartialTick(false);
            float fadeOut = StorySettings.cardPinned() ? 1F : (CARD_TICKS - t) / CARD_FADE;
            float alpha = Mth.clamp(Math.min(t / CARD_FADE, fadeOut), 0F, 1F);
            if (alpha > 0.02F) below = drawCard(g, font, o, x, y, alpha, cardWidth(g)) + 3;
        }
        if (o != null && o.hasTarget()) {
            drawMarker(g, font, mc, o, x, below);
            below += 18;
        }
        drawReadiness(g, font, x, below);
    }

    /**
     * The widest the card's text may run: clear of the top centre, where FTB Quests' "Quest completed!"
     * toast and boss bars sit (seen over the card's right side in the 13.9 shots).
     */
    private static int cardWidth(GuiGraphics g) {
        return Mth.clamp(g.guiWidth() / 2 - 110, 110, 160);
    }

    /** Draws the card; returns its bottom edge. */
    private static int drawCard(GuiGraphics g, Font font, StoryNetwork.Objective o, int x, int y, float alpha, int maxW) {
        Component title = Component.translatable("guidance.allclear." + o.id());
        Component hint = Component.translatable("guidance.allclear." + o.id() + ".hint");
        String counter = o.need() > 0 ? o.have() + "/" + o.need() : "";
        int pad = 5;
        var hintLines = font.split(hint, maxW);
        int inner = font.width(title) + (counter.isEmpty() ? 0 : 14 + font.width(counter));
        for (FormattedCharSequence line : hintLines) inner = Math.max(inner, font.width(line));
        // A checklist, each check ticked green or crossed grey, wrapped to the card's width.
        String[] checks = new String[o.checks().size()];
        int[] cxs = new int[checks.length], rows = new int[checks.length];
        int cx = 0, row = 0;
        for (int i = 0; i < checks.length; i++) {
            boolean met = (o.ticked() & (1 << i)) != 0;
            // "name:value" puts the value into the line ("high:64" -> "Height 64/100").
            String[] part = o.checks().get(i).split(":", 2);
            String key = "guidance.allclear." + o.id() + "." + part[0];
            checks[i] = (met ? "✔ " : "✗ ") + (part.length > 1 ? Component.translatable(key, part[1]) : Component.translatable(key)).getString();
            int cw = font.width(checks[i]);
            if (cx > 0 && cx + 8 + cw > maxW) {
                cx = 0;
                row++;
            }
            if (cx > 0) cx += 8;
            cxs[i] = cx;
            rows[i] = row;
            cx += cw;
            inner = Math.max(inner, cx);
        }
        int checkRows = checks.length == 0 ? 0 : row + 1;
        // A pinned card says how to put it away, small and dim under everything else.
        String note = StorySettings.cardPinned()
                ? Component.translatable("hud.allclear.objective.hide_note", RECALL.getTranslatedKeyMessage()).getString() : "";
        if (!note.isEmpty()) inner = Math.max(inner, font.width(note));
        // D2: the relay parts line, one row: "Relay: ✔ mast ✗ crystal ✗ core".
        String relay = relayLine(o.relay());
        if (!relay.isEmpty()) inner = Math.max(inner, font.width(relay));
        int w = inner + pad * 2 + 2, h = pad * 2 + 10 + hintLines.size() * 10 + (checkRows > 0 ? 2 + checkRows * 10 : 0)
                + (relay.isEmpty() ? 0 : 12) + (note.isEmpty() ? 0 : 13);
        int a = (int) (alpha * 255) << 24;
        g.fill(x, y, x + w, y + h, ((int) (alpha * 0x88)) << 24);
        g.fill(x, y, x + 2, y + h, ORANGE | a);   // the suit's orange down the left edge
        int tx = x + 2 + pad, ty = y + pad;
        g.drawString(font, title, tx, ty, VISOR | a, false);
        if (!counter.isEmpty()) g.drawString(font, counter, x + w - pad - font.width(counter), ty, ORANGE | a, false);
        ty += 12;
        for (FormattedCharSequence line : hintLines) {
            g.drawString(font, line, tx, ty, HINT | a, false);
            ty += 10;
        }
        ty += 2;
        for (int i = 0; i < checks.length; i++) {
            boolean met = (o.ticked() & (1 << i)) != 0;
            g.drawString(font, checks[i], tx + cxs[i], ty + rows[i] * 10, (met ? MET : HINT) | a, false);
        }
        if (!relay.isEmpty()) g.drawString(font, relay, tx, ty + checkRows * 10 + (checkRows > 0 ? 2 : 0), (o.relay() == 7 ? MET : HINT) | a, false);
        if (!note.isEmpty()) g.drawString(font, note, tx, y + h - pad - 9, NOTE | a, false);
        return y + h;
    }

    static String relayLine(int bits) {
        if (bits < 0) return "";
        StringBuilder s = new StringBuilder(Component.translatable("guidance.allclear.relay_parts").getString());
        String[] parts = {"mast", "crystal", "core"};
        for (int i = 0; i < 3; i++) s.append((bits & (1 << i)) != 0 ? " ✔ " : " ✗ ").append(Component.translatable("guidance.allclear.relay_parts." + parts[i]).getString());
        return s.toString();
    }

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** The distance marker: an arrow toward the target (straight up = ahead) and how far it is. */
    private static void drawMarker(GuiGraphics g, Font font, Minecraft mc, StoryNetwork.Objective o, int x, int y) {
        if (!mc.level.dimension().location().toString().equals(o.dimension())) return;
        var pos = net.minecraft.core.BlockPos.of(o.target());
        double dx = pos.getX() + 0.5 - mc.player.getX(), dz = pos.getZ() + 0.5 - mc.player.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < MARKER_HIDE) return;
        double rel = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot());
        String arrow = ARROWS[Math.floorMod((int) Math.round(rel / 45.0), 8)];
        String far = dist >= 1000 ? String.format("%.1f km", dist / 1000) : (int) dist + " m";
        int w = 12 + 4 + font.width(far) + 10;
        g.fill(x, y, x + w, y + 14, 0x88000000);
        g.fill(x, y + 14, x + w, y + 15, ORANGE | 0xAA000000);
        g.drawString(font, arrow, x + 5, y + 3, ORANGE | 0xFF000000, false);
        g.drawString(font, far, x + 5 + 12, y + 3, VISOR | 0xFF000000, false);
    }

    /**
     * The Vigilite lens (game plan 4.6): green markers round the crosshair pointing at every Restless
     * within 24 blocks, brighter the closer they are. (The server also makes them glow, but shader packs
     * often don't draw glowing outlines, so this is what you can always rely on.)
     */
    private static void renderLens(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        var lens = com.tmac2k.allclear.registry.StoryItems.VIGILITE_LENS.get();
        if (!mc.player.getMainHandItem().is(lens) && !mc.player.getOffhandItem().is(lens)) return;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        float yaw = mc.player.getYRot();
        for (var e : mc.level.entitiesForRendering()) {
            if (!(e instanceof com.tmac2k.allclear.entity.RestlessEntity r)) continue;
            double dx = r.getX() - mc.player.getX(), dz = r.getZ() - mc.player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz + Math.pow(r.getY() - mc.player.getY(), 2));
            if (dist > 24) continue;
            // Angle of the Restless relative to where the player faces: 0 = straight ahead (up on screen).
            double angle = Math.toRadians(Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
            int radius = 34;
            int x = cx + (int) Math.round(Math.sin(angle) * radius), y = cy - (int) Math.round(Math.cos(angle) * radius);
            int alpha = (int) Mth.clamp(255 - dist * 8, 70, 255);
            int size = dist < 8 ? 3 : 2;
            g.fill(x - size, y - size, x + size + 1, y + size + 1, (alpha << 24) | 0x9CFF7A);
        }
    }

    private static void renderThought(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (thoughtAge < 0 || thought == null || mc.options.hideGui) return;
        float t = thoughtAge + delta.getGameTimeDeltaPartialTick(false);
        float alpha = Mth.clamp(Math.min(t / FADE, (THOUGHT_TICKS - t) / FADE), 0F, 1F);
        if (alpha <= 0.02F) return;
        Font font = mc.font;
        int width = g.guiWidth(), maxLine = Math.min(320, width - 40);
        var lines = font.split(thought, maxLine);
        // Above the chat area, so a two-line caption never runs into chat.
        int y = (int) (g.guiHeight() * 0.62) - (lines.size() - 1) * 10;
        int a = (int) (alpha * 255) << 24;
        for (FormattedCharSequence line : lines) {
            int w = font.width(line);
            g.fill(width / 2 - w / 2 - 4, y - 2, width / 2 + w / 2 + 4, y + 10, ((int) (alpha * 0x70)) << 24);
            g.drawString(font, line, width / 2 - w / 2, y, thoughtColor | a, true);
            y += 10;
        }
    }

    private static void renderVisor(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (sunsetTick < 0 || mc.level == null || mc.options.hideGui) return;
        long day = mc.level.getDayTime() % 24000L;
        long left = sunsetTick - day;
        if (left <= 0) return;
        long seconds = left / 20;
        boolean late = left <= 3 * 60 * 20;
        String text = Component.translatable("hud.allclear.visor.sunset", String.format("%d:%02d", seconds / 60, seconds % 60)).getString();
        int w = mc.font.width(text);
        // Top left: the top centre belongs to boss bars and quest toasts.
        int x = 8, y = 8;
        g.fill(x - 5, y - 3, x + w + 5, y + 11, 0x66000000);
        g.fill(x - 5, y + 11, x + w + 5, y + 12, (late ? ORANGE : VISOR) | 0xAA000000);
        g.drawString(mc.font, text, x, y, (late ? ORANGE : VISOR) | 0xFF000000, false);
    }
}

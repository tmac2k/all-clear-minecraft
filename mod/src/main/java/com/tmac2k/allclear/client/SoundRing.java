package com.tmac2k.allclear.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * E S5 part 2: the visor sound ring. Pips round the crosshair at the bearing of story sounds, nearer and brighter for
 * nearer sounds, fading over 2 s. Each kind has its own shape and colour, so neither carries the meaning alone. No
 * numbers, no words. Client only: each player sees what their own client hears.
 */
public final class SoundRing {
    private SoundRing() {}

    static final int FADE_MS = 2000, MAX = 8, RADIUS = 44;
    static final double MERGE_DEG = 12, RANGE = 48;

    /** A sound kind on the ring: its mark and colour. */
    public enum Kind {
        CALL("▲", 0xE04040), SNIFF("≈", 0xE0A030), LUNGE("!", 0xE04040), RUMMAGE("■", 0xF0F0F0),
        WINDUP("◎", 0xF0F0F0), PERIMETER("◆", 0x40E0F0), HOSTILE("•", 0xC08080);

        final String mark;
        final int color;

        Kind(String mark, int color) {
            this.mark = mark;
            this.color = color;
        }
    }

    record Pip(Kind kind, double x, double z, long at) {}

    private static final List<Pip> PIPS = new ArrayList<>();
    private static boolean hinted;

    public static void register(IEventBus gameBus) {
        gameBus.addListener(SoundRing::onSound);
    }

    /** What a sound id is on the ring, or null (STORY mode: our sounds; ALL: any hostile sound too). */
    public static Kind kindOf(String id, boolean hostile, StorySettings.RingMode mode) {
        if (mode == StorySettings.RingMode.OFF) return null;
        if (id.startsWith("allclear:")) {
            String p = id.substring(9);
            if (p.equals("entity.restless.call") || p.equals("entity.restless.ambient") || p.equals("ambient.chapter.restless_far")) return Kind.CALL;
            if (p.equals("entity.restless.sniff")) return Kind.SNIFF;
            if (p.equals("entity.restless.lunge")) return Kind.LUNGE;
            if (p.startsWith("entity.forgotten.rummage")) return Kind.RUMMAGE;
            if (p.equals("entity.custodian.windup")) return Kind.WINDUP;
            if (p.equals("perimeter.tell")) return Kind.PERIMETER;
        }
        return mode == StorySettings.RingMode.ALL && hostile ? Kind.HOSTILE : null;
    }

    private static void onSound(PlaySoundEvent event) {
        SoundInstance s = event.getOriginalSound();
        if (s == null || s.isRelative() || s.getAttenuation() == SoundInstance.Attenuation.NONE) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        StorySettings.RingMode mode = StorySettings.soundRing();
        if (mode == StorySettings.RingMode.OFF) {
            hint(mc);
            return;
        }
        Kind k = kindOf(s.getLocation().toString(), s.getSource() == SoundSource.HOSTILE, mode);
        if (k == null) return;
        double dx = s.getX() - mc.player.getX(), dz = s.getZ() - mc.player.getZ();
        if (dx * dx + dz * dz > RANGE * RANGE || dx * dx + dz * dz < 1) return;
        long now = System.currentTimeMillis();
        synchronized (PIPS) {
            PIPS.removeIf(p -> now - p.at() > FADE_MS);
            // Two pips of the same kind within 12 degrees merge (the newer replaces the older).
            double a = Math.atan2(-dx, dz);
            PIPS.removeIf(p -> p.kind() == k && angleGap(Math.atan2(-p.x(), p.z()), a) < Math.toRadians(MERGE_DEG));
            PIPS.add(new Pip(k, dx, dz, now));
            while (PIPS.size() > MAX) PIPS.remove(0);
        }
    }

    /** With subtitles off, one grey line that the suit can show where sounds come from. */
    private static void hint(Minecraft mc) {
        if (hinted || mc.options.showSubtitles().get() || mc.gui == null) return;
        hinted = true;
        mc.gui.getChat().addMessage(Component.translatable("message.allclear.sound_ring_hint").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    static double angleGap(double a, double b) {
        double d = Math.abs(a - b) % (Math.PI * 2);
        return d > Math.PI ? Math.PI * 2 - d : d;
    }

    /** Screen offset of a sound at (dx, dz) from the player facing {@code yawDeg}: up is ahead, down is behind. */
    public static int[] offset(double dx, double dz, float yawDeg, int radius) {
        double angle = Math.toRadians(Math.toDegrees(Math.atan2(-dx, dz)) - yawDeg);
        return new int[] {(int) Math.round(Math.sin(angle) * radius), -(int) Math.round(Math.cos(angle) * radius)};
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || PIPS.isEmpty()) return;
        long now = System.currentTimeMillis();
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        float yaw = mc.player.getYRot();
        List<Pip> pips;
        synchronized (PIPS) {
            PIPS.removeIf(p -> now - p.at() > FADE_MS);
            pips = List.copyOf(PIPS);
        }
        for (Pip p : pips) {
            double dist = Math.sqrt(p.x() * p.x() + p.z() * p.z());
            float life = 1F - (now - p.at()) / (float) FADE_MS;
            float near = (float) Math.max(0.35, 1 - dist / RANGE);
            int r = (int) (RADIUS * (0.75 + 0.25 * (1 - near)));   // nearer sounds sit closer in
            int[] o = offset(p.x(), p.z(), yaw, r);
            int alpha = (int) (255 * life * near) << 24;
            String m = p.kind().mark;
            g.drawString(mc.font, m, cx + o[0] - mc.font.width(m) / 2, cy + o[1] - 4, p.kind().color | alpha, true);
        }
    }
}

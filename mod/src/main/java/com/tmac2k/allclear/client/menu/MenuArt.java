package com.tmac2k.allclear.client.menu;

import com.tmac2k.allclear.AllClear;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * ALL CLEAR artwork in place of Minecraft's spinning panorama on every menu screen outside a world
 * (world list, options, multiplayer, create world, loading and saving screens). The art is drawn
 * cover-fit with a slow drift; loading screens always show the Pilgrim's descent, other menus show one
 * of three backdrops, changing each time the player returns to the title screen.
 * Hooked in by {@code PanoramaRendererMixin}; the art itself is built by menu-screens/BuildMenuScreens.java.
 */
public final class MenuArt {
    private static final int TEX_W = 1672, TEX_H = 941;
    private static final ResourceLocation DESCENT = tex("descent");
    private static final ResourceLocation[] BACKDROPS = {tex("lander_day"), tex("shelter_night"), tex("marian_dusk")};
    private static final Set<ResourceLocation> FILTERED = new HashSet<>();
    private static int backdrop = (int) (System.nanoTime() % BACKDROPS.length);
    private static boolean titleWasOpen;

    private static final int ORANGE = 0xFFE0702A, ORANGE_DIM = 0xFF5A2E14, FRAME = 0xFF2A2C2E, PANEL = 0xC00A0B0C;
    private static final int LABEL = 0xFFE8E2D6, MUTED = 0xFF9A948A;

    private MenuArt() {}

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(AllClear.MODID, "textures/gui/menu/" + name + ".png");
    }

    public static void register(IEventBus forgeBus) {
        forgeBus.addListener(MenuArt::onOpening);
    }

    /** A new backdrop each time the player comes back to the title screen (not on every sub-menu). */
    private static void onOpening(ScreenEvent.Opening event) {
        boolean title = event.getNewScreen() instanceof TitleScreen;
        if (title && !titleWasOpen) backdrop = (backdrop + 1) % BACKDROPS.length;
        titleWasOpen = title;
    }

    static boolean isLoadingScreen(Screen s) {
        return s instanceof LevelLoadingScreen || s instanceof ReceivingLevelScreen || s instanceof GenericMessageScreen
                || s instanceof ProgressScreen || s instanceof ConnectScreen;
    }

    /** Draws the artwork over the whole screen. Called instead of the vanilla panorama. */
    public static void drawBackground(GuiGraphics g, int width, int height) {
        Screen screen = Minecraft.getInstance().screen;
        boolean loading = isLoadingScreen(screen);
        ResourceLocation art = loading ? DESCENT : BACKDROPS[backdrop];
        if (FILTERED.add(art)) {
            // Smooth scaling: the art is drawn at a fractional scale and slowly drifts.
            Minecraft.getInstance().getTextureManager().getTexture(art).setFilter(true, false);
        }

        // Cover-fit, 6 % larger than needed so the drift never shows an edge.
        float scale = Math.max(width / (float) TEX_W, height / (float) TEX_H) * 1.06F;
        float drawW = TEX_W * scale, drawH = TEX_H * scale;
        double t = Util.getMillis() / 1000.0;
        float driftX = (float) Math.sin(t * Math.PI * 2 / 140.0) * 0.5F + 0.5F;   // one sway every 140 s
        float driftY = (float) Math.sin(t * Math.PI * 2 / 97.0 + 1.3) * 0.5F + 0.5F;
        float x = -(drawW - width) * driftX, y = -(drawH - height) * driftY;

        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.blit(art, 0, 0, 0, 0, TEX_W, TEX_H, TEX_W, TEX_H);
        g.pose().popPose();

        if (!loading) {
            // Menus put lists and text over the middle: darken it, keep the edges of the art alive.
            g.fillGradient(0, 0, width, height / 2, 0x30000000, 0x60000000);
            g.fillGradient(0, height / 2, width, height, 0x60000000, 0x90000000);
        } else {
            g.fillGradient(0, height / 2, width, height, 0x00000000, 0x80000000);
        }
    }

    /** World generation progress, replacing the vanilla chunk map: a segmented bar under the lander. */
    public static void drawLevelProgress(GuiGraphics g, Font font, int width, int height, int progress) {
        progress = Mth.clamp(progress, 0, 100);
        int barW = Math.min(260, width - 40);
        int segs = 26, gap = 2;
        int segW = (barW - gap * (segs - 1)) / segs;
        barW = segW * segs + gap * (segs - 1);
        int barH = 6;
        int x0 = (width - barW) / 2;
        int y0 = height / 2 + 6;

        Component label = Component.translatableWithFallback("allclear.menu.descent", "PILGRIM DESCENT");
        Component status = Component.translatableWithFallback(stage(progress), stageFallback(progress));
        String pct = progress + "%";

        // Panel behind label, bar and status so the text reads on any part of the art.
        g.fill(x0 - 10, y0 - 22, x0 + barW + 10, y0 + barH + 18, PANEL);
        g.fill(x0 - 10, y0 - 22, x0 + barW + 10, y0 - 21, ORANGE_DIM);
        g.fill(x0 - 10, y0 + barH + 17, x0 + barW + 10, y0 + barH + 18, ORANGE_DIM);

        g.drawString(font, label, x0, y0 - 14, LABEL, false);
        g.drawString(font, pct, x0 + barW - font.width(pct), y0 - 14, ORANGE, false);

        g.fill(x0 - 2, y0 - 2, x0 + barW + 2, y0 + barH + 2, FRAME);
        int lit = Math.round(segs * progress / 100F);
        long blink = Util.getMillis() / 400 % 2;
        for (int i = 0; i < segs; i++) {
            int sx = x0 + i * (segW + gap);
            int col = i < lit ? ORANGE : (i == lit && blink == 0 ? ORANGE_DIM : 0xFF15171A);
            g.fill(sx, y0, sx + segW, y0 + barH, col);
        }
        g.drawString(font, status, x0, y0 + barH + 6, MUTED, false);
    }

    private static String stage(int p) {
        return p < 25 ? "allclear.menu.descent.0" : p < 60 ? "allclear.menu.descent.1" : p < 95 ? "allclear.menu.descent.2" : "allclear.menu.descent.3";
    }

    private static String stageFallback(int p) {
        return p < 25 ? "Locking onto the recall beacon" : p < 60 ? "Mapping the landing zone"
                : p < 95 ? "Firing descent thrusters" : "Touchdown";
    }
}

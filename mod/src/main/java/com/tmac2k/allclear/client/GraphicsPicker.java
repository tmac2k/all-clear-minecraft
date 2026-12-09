package com.tmac2k.allclear.client;

import com.tmac2k.allclear.AllClear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * E S7 part 2: the first-launch graphics picker. Cinematic (shaders, far terrain) or Performance (neither, lighter
 * settings), with "recommended" on Performance for a small heap or an integrated GPU. Shown once; a Graphics button
 * on the title screen reopens it. Iris and Distant Horizons are driven through their public APIs by reflection, so
 * the mod has no compile dependency on either and simply skips one that's missing.
 */
public final class GraphicsPicker extends Screen {
    public enum Look { CINEMATIC, PERFORMANCE }

    private final Screen parent;

    GraphicsPicker(Screen parent) {
        super(Component.translatable("screen.allclear.graphics.title"));
        this.parent = parent;
    }

    public static void register(IEventBus bus) {
        bus.addListener(GraphicsPicker::onTitle);
    }

    private static boolean shownThisLaunch;

    private static void onTitle(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen title)) return;
        Button b = Button.builder(Component.translatable("screen.allclear.graphics.button"), btn -> Minecraft.getInstance().setScreen(new GraphicsPicker(title)))
                .bounds(4, 4, 70, 16).build();
        event.addListener(b);
        if (!shownThisLaunch && !StorySettings.graphicsChosen()) {
            shownThisLaunch = true;
            Minecraft.getInstance().tell(() -> Minecraft.getInstance().setScreen(new GraphicsPicker(title)));
        }
    }

    /** Performance for under 7 GB of heap or an integrated GPU; else Cinematic. */
    public static Look recommended(long maxHeap, String gpu) {
        String g = gpu == null ? "" : gpu.toLowerCase();
        boolean integrated = g.contains("intel") && (g.contains("uhd") || g.contains("iris xe") || g.contains("hd graphics"))
                || g.contains("radeon(tm) graphics") || g.contains("radeon graphics");
        return maxHeap < 7L * 1024 * 1024 * 1024 || integrated ? Look.PERFORMANCE : Look.CINEMATIC;
    }

    static Look recommended() {
        String gpu = "";
        try {
            gpu = com.mojang.blaze3d.platform.GlUtil.getRenderer();
        } catch (Throwable ignored) {
        }
        return recommended(Runtime.getRuntime().maxMemory(), gpu);
    }

    @Override
    protected void init() {
        Look rec = recommended();
        int cx = width / 2, y = height / 2 - 40;
        for (Look l : Look.values()) {
            String k = l.name().toLowerCase();
            Component label = Component.translatable("screen.allclear.graphics." + k);
            if (l == rec) label = label.copy().append(Component.translatable("screen.allclear.graphics.recommended"));
            addRenderableWidget(Button.builder(label, b -> { apply(l); onClose(); })
                    .tooltip(Tooltip.create(Component.translatable("screen.allclear.graphics." + k + ".desc")))
                    .bounds(cx - 110, y, 220, 20).build());
            y += 26;
        }
        addRenderableWidget(new MultiLineTextWidget(cx - 150, y + 8, Component.translatable("screen.allclear.graphics.later"), font).setMaxWidth(300).setCentered(true));
        addRenderableWidget(Button.builder(Component.translatable("screen.allclear.graphics.keep"), b -> { StorySettings.setGraphicsChosen(); onClose(); })
                .bounds(cx - 75, height - 40, 150, 20).build());
    }

    /** Sets the look: shaders, far terrain, then vanilla's own options. */
    public static void apply(Look look) {
        boolean cine = look == Look.CINEMATIC;
        Minecraft mc = Minecraft.getInstance();
        mc.options.renderDistance().set(cine ? 12 : 8);
        mc.options.simulationDistance().set(cine ? 8 : 6);
        mc.options.particles().set(cine ? ParticleStatus.ALL : ParticleStatus.DECREASED);
        mc.options.save();
        iris(cine);
        distantHorizons(cine);
        StorySettings.setGraphicsChosen();
        AllClear.LOGGER.info("[GRAPHICS] look set to {}", look);
    }

    static void iris(boolean on) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            Object cfg = api.getMethod("getConfig").invoke(inst);
            cfg.getClass().getMethod("setShadersEnabledAndApply", boolean.class).invoke(cfg, on);
        } catch (Throwable t) {
            AllClear.LOGGER.info("[GRAPHICS] Iris not driven: {}", t.toString());
        }
    }

    static void distantHorizons(boolean on) {
        try {
            Class<?> delayed = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
            Object configs = delayed.getField("configs").get(null);
            if (configs == null) return;
            Object graphics = configs.getClass().getMethod("graphics").invoke(configs);
            set(graphics.getClass().getMethod("renderingEnabled").invoke(graphics), on);
            if (on) set(graphics.getClass().getMethod("chunkRenderDistance").invoke(graphics), 64);
        } catch (Throwable t) {
            AllClear.LOGGER.info("[GRAPHICS] Distant Horizons not driven: {}", t.toString());
        }
    }

    private static void set(Object configValue, Object v) throws Exception {
        for (var m : configValue.getClass().getMethods())
            if (m.getName().equals("setValue") && m.getParameterCount() == 1) { m.invoke(configValue, v); return; }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, height / 2 - 70, 0xFFFFFF);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}

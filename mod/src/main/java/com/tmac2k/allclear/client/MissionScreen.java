package com.tmac2k.allclear.client;

import com.tmac2k.allclear.story.MissionProfile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * E S2: "All Clear options..." on the Create World screen: how the nights go (Story, Survivor, Hunted) and the open
 * toolbox. The choice waits in {@link MissionProfile#pendingNew} until the integrated server makes the world.
 * A running world's host uses /allclear_mission instead.
 */
public final class MissionScreen extends Screen {
    private final Screen parent;

    MissionScreen(Screen parent) {
        super(Component.translatable("screen.allclear.mission.title"));
        this.parent = parent;
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(MissionScreen::onInit);
    }

    private static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof CreateWorldScreen s)) return;
        int w = Math.min(120, (s.width - 316) / 2 - 8);
        int x = 8, y = s.height - 28;
        if (w < 70) { w = 120; y = 30; }
        Button b = Button.builder(Component.translatable("screen.allclear.mission.open"), btn -> s.getMinecraft().setScreen(new MissionScreen(s)))
                .bounds(x, y, w, 20).build();
        b.setTooltip(Tooltip.create(Component.translatable("screen.allclear.mission.open.tip")));
        event.addListener(b);
    }

    private CycleButton<String> told;

    static MissionProfile chosen() {
        MissionProfile p = MissionProfile.pendingNew;
        return p == null ? MissionProfile.SURVIVOR : p;
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 70;
        addRenderableWidget(CycleButton.<MissionProfile>builder(p -> Component.translatable("screen.allclear.mission." + p.name().toLowerCase()))
                .withValues(MissionProfile.values()).withInitialValue(chosen())
                .withTooltip(p -> Tooltip.create(Component.translatable("screen.allclear.mission." + p.name().toLowerCase() + ".desc")))
                .create(cx - 110, y, 220, 20, Component.translatable("screen.allclear.mission.profile"), (btn, p) -> MissionProfile.pendingNew = p));
        var desc = new MultiLineTextWidget(cx - 150, y + 28, Component.translatable("screen.allclear.mission.perimeter"), font).setMaxWidth(300).setCentered(true);
        addRenderableWidget(desc);
        addRenderableWidget(CycleButton.onOffBuilder(Boolean.TRUE.equals(MissionProfile.pendingToolbox))
                .withTooltip(v -> Tooltip.create(Component.translatable("screen.allclear.mission.toolbox.tip")))
                .create(cx - 110, y + 64, 220, 20, Component.translatable("screen.allclear.mission.toolbox"), (btn, v) -> MissionProfile.pendingToolbox = v));
        addRenderableWidget(CycleButton.<String>builder(l -> Component.translatable("screen.allclear.mission.landing." + l.toLowerCase()))   // E S8
                .withValues("WAKE", "DIG_IN", "FACILITY").withInitialValue(MissionProfile.pendingLanding == null ? "WAKE" : MissionProfile.pendingLanding)
                .withTooltip(l -> Tooltip.create(Component.translatable("screen.allclear.mission.landing." + l.toLowerCase() + ".desc")))
                .create(cx - 110, y + 92, 220, 20, Component.translatable("screen.allclear.mission.landing"), (btn, l) -> { MissionProfile.pendingLanding = l; told.visible = l.equals("FACILITY"); }));
        told = CycleButton.<String>builder(t -> Component.translatable("screen.allclear.mission.told." + t.toLowerCase()))   // E S8: From the Facility
                .withValues("WELL", "TRUTH").withInitialValue(MissionProfile.pendingReport == null ? "WELL" : MissionProfile.pendingReport)
                .withTooltip(t -> Tooltip.create(Component.translatable("screen.allclear.mission.told.tip")))
                .create(cx - 110, y + 116, 220, 20, Component.translatable("screen.allclear.mission.told"), (btn, t) -> MissionProfile.pendingReport = t);
        told.visible = "FACILITY".equals(MissionProfile.pendingLanding);
        addRenderableWidget(told);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), btn -> onClose()).bounds(cx - 75, height - 40, 150, 20).build());
        if (MissionProfile.pendingNew == null) MissionProfile.pendingNew = MissionProfile.SURVIVOR;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, height / 2 - 100, 0xFFFFFF);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}

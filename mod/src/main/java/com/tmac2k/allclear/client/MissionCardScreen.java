package com.tmac2k.allclear.client;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.network.StoryNetwork;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * E S4: the mission card at the homecoming, laid out for a screenshot: ALL CLEAR in the ending's gold over Marian at
 * dusk, the run in six lines. Done closes it; the flight log's last page reopens it.
 */
public final class MissionCardScreen extends Screen {
    static final ResourceLocation ART = AllClear.id("textures/gui/menu/marian_dusk.png");
    static final int GOLD = 0xFFAA00;
    private final List<String> lines;

    MissionCardScreen(List<String> lines) {
        super(Component.translatable("card.allclear.title"));
        this.lines = lines;
    }

    public static void register() {
        StoryNetwork.setClientCardHandler(c -> Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(new MissionCardScreen(c.lines()))));
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 - 50, height - 34, 100, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.blit(ART, 0, 0, 0, 0, width, height, width, height);
        g.fill(0, 0, width, height, 0xA0000000);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int cx = width / 2, y = height / 2 - 70;
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(3F, 3F, 1F);
        g.drawCenteredString(font, title, 0, 0, GOLD);
        g.pose().popPose();
        y += 38;
        for (int i = 0; i < lines.size(); i++) {
            boolean foot = i == lines.size() - 1;
            g.drawCenteredString(font, lines.get(i), cx, y, foot ? 0x909090 : i == 0 ? 0xE0E0E0 : 0xFFFFFF);
            y += i == 0 ? 20 : foot ? 0 : 14;
            if (i == lines.size() - 2) y += 10;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

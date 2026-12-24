package com.tmac2k.allclear.client;

import com.tmac2k.allclear.network.StoryNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * A question with a button for each answer, and under each what it does. Nothing is timed: Escape puts it away, and
 * using the thing that asked brings it back. A press runs the answer's command, which the server checks for itself.
 */
public final class ChoiceScreen extends Screen {
    private static final int ROW = 54, WIDE = 260;
    private final StoryNetwork.Choice choice;

    private ChoiceScreen(StoryNetwork.Choice choice) {
        super(Component.translatable(choice.title()));
        this.choice = choice;
    }

    public static void register() {
        StoryNetwork.setClientChoiceHandler(c -> Minecraft.getInstance().execute(() -> {
            // Never over something the player already has open: the thing that asked will ask again.
            if (Minecraft.getInstance().screen == null) Minecraft.getInstance().setScreen(new ChoiceScreen(c));
        }));
    }

    private int top() {
        return Math.max(26, height / 2 - (choice.commands().size() * ROW) / 2);
    }

    @Override
    protected void init() {
        for (int i = 0; i < choice.commands().size(); i++) {
            String command = choice.commands().get(i);
            addRenderableWidget(Button.builder(Component.translatable(choice.labels().get(i)), b -> {
                onClose();
                if (minecraft != null && minecraft.player != null) minecraft.player.connection.sendCommand(command);
            }).bounds(width / 2 - WIDE / 2, top() + i * ROW, WIDE, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, top() - 18, 0xFFAA00);
        for (int i = 0; i < choice.details().size(); i++) {
            int y = top() + i * ROW + 23;
            for (FormattedCharSequence line : font.split(Component.translatable(choice.details().get(i)), Math.min(width - 20, 380))) {
                g.drawCenteredString(font, line, width / 2, y, 0xB0B0B0);
                y += 10;
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

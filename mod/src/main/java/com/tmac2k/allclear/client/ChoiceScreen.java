package com.tmac2k.allclear.client;

import com.tmac2k.allclear.network.StoryNetwork;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A question with a button for each answer, and under each what it does. Nothing is timed: Escape puts it away, and
 * using the thing that asked brings it back. A press runs the answer's command, which the server checks for itself;
 * an answer with no command is grey, and its line says what it needs.
 */
public final class ChoiceScreen extends Screen {
    private static final int WIDE = 260, LINE = 10, GAP = 8;
    /** Asked while something else was open (a chest, the book): shown when that closes. */
    @Nullable private static StoryNetwork.Choice waiting;

    private final StoryNetwork.Choice choice;
    private final List<List<FormattedCharSequence>> lines = new ArrayList<>();
    private int top;
    /** The lines fit under the buttons; on a very small screen they are tooltips instead. */
    private boolean roomy;

    private ChoiceScreen(StoryNetwork.Choice choice) {
        super(Component.translatable(choice.title()));
        this.choice = choice;
    }

    public static void register() {
        StoryNetwork.setClientChoiceHandler(c -> Minecraft.getInstance().execute(() -> waiting = c));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) waiting = null;
            if (waiting == null || mc.screen != null && !(mc.screen instanceof ChoiceScreen)) return;
            StoryNetwork.Choice c = waiting;
            waiting = null;
            mc.setScreen(new ChoiceScreen(c));
        });
    }

    @Override
    protected void init() {
        lines.clear();
        int tall = 0, n = choice.commands().size();
        for (String d : choice.details()) {
            lines.add(font.split(Component.translatable(d), Math.min(width - 20, 400)));
            tall += 23 + lines.getLast().size() * LINE + GAP;
        }
        roomy = tall + 40 <= height;
        if (!roomy) tall = n * 24;
        top = Math.max(28, (height - tall) / 2 + 8);
        int y = top;
        for (int i = 0; i < n; i++) {
            String command = choice.commands().get(i);
            Button b = Button.builder(Component.translatable(choice.labels().get(i)), x -> {
                onClose();
                if (minecraft != null && minecraft.player != null) minecraft.player.connection.sendCommand(command);
            }).bounds(width / 2 - WIDE / 2, y, WIDE, 20).build();
            b.active = !command.isEmpty();
            if (!roomy) b.setTooltip(Tooltip.create(Component.translatable(choice.details().get(i))));
            addRenderableWidget(b);
            y += roomy ? 23 + lines.get(i).size() * LINE + GAP : 24;
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, top - 18, 0xFFAA00);
        if (!roomy) return;
        int y = top;
        for (int i = 0; i < lines.size(); i++) {
            int at = y + 23;
            for (FormattedCharSequence line : lines.get(i)) {
                g.drawCenteredString(font, line, width / 2, at, choice.commands().get(i).isEmpty() ? 0x808080 : 0xC0C0C0);
                at += LINE;
            }
            y = at + GAP;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

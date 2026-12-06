package com.tmac2k.allclear.client.cinematic;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cinematic.CinematicController;
import com.tmac2k.allclear.cinematic.CinematicController.Outcome;
import com.tmac2k.allclear.cinematic.CinematicDefinition;
import com.tmac2k.allclear.cinematic.CinematicScene;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Plays a {@link CinematicDefinition} full screen: still images with gentle motion, captions,
 * location markers, the terminal / mission / archive bulletin panel and title cards, all drawn with
 * {@link GuiGraphics} in GUI units (so GUI scale and window shape are handled the same way as any
 * menu). The story text is always on screen, so it reads the same with the sound off.
 *
 * <p>Controls, top right: Back (Left or Backspace) to the previous scene, Pause / Resume (P), which
 * freezes the scene where it is, Continue (Space or Right) to the next scene, and a gear (Esc) for the
 * settings panel: Close, Skip (with confirmation) and the accessibility settings. Esc in the settings
 * panel goes back to the cinematic, never to the game. Bottom right: Skip all (S), which asks the same
 * skip confirmation; its Cancel returns to the cinematic. Clicking anywhere else does nothing.
 *
 * <p>The screen never pauses the game ({@link #isPauseScreen()} is false): the server protects the
 * player instead (see {@code Act0Server}). Time is frozen while paused, while the window is not
 * focused and while resources reload.
 */
public final class CinematicScreen extends Screen {
    public enum Mode {
        /** The campaign opening: the result goes to the server. */
        CAMPAIGN,
        /** From the title screen: read-only, returns to the menu. */
        REPLAY
    }

    /** What the screen is doing; also decides which buttons exist. */
    private enum Ui { PRELOAD, RESUME_CHOICE, PLAYING, SETTINGS, CONFIRM_SKIP, EXITING, ERROR }

    public interface Callbacks {
        /** A scene began (campaign: tell the server, for resume). */
        default void onSceneChanged(int index) {}

        /**
         * The cinematic ended. Called once. For a handoff outcome it runs on the next main-thread task
         * (never from inside rendering) and must change the screen; for CANCELLED (torn down) it runs
         * immediately and must not.
         */
        void onDone(Outcome outcome, int scene);
    }

    // Theme (ARGB without alpha; see argb()).
    static final int NAVY = 0x10171C;
    static final int TEXT = 0xF0EDE5;
    static final int CYAN = 0xBDE4E8;
    static final int ORANGE = 0xE58C39;
    static final int MARS = 0xA34E32;
    static final int EARTH = 0x2C5A78;

    /** Dev only: set by ShotDirector so scripted runs don't freeze when the window loses focus. */
    public static boolean keepPlayingUnfocused;

    private static final long PRELOAD_TIMEOUT_MS = 8000;
    private static final long ERROR_AUTO_CONTINUE_MS = 20_000;
    private static final long IDLE_DIM_MS = 3000;
    private static final int LINE_H = 10;

    private final Mode mode;
    @Nullable private final CinematicDefinition def;
    private final Set<ResourceLocation> missingTextures;
    private final int startScene;
    private final boolean offerResume;
    private final Callbacks callbacks;

    @Nullable private CinematicController controller;
    @Nullable private CinematicTextures textures;
    @Nullable private CinematicAudio audio;
    private Ui ui = Ui.PRELOAD;
    private boolean setUp;
    private boolean done;
    private boolean renderFailed;
    private long preloadStartedAt;
    private long errorShownAt;
    private long lastActivity;
    private boolean spaceArmed = true;
    /** The player pressed Pause: the scene stays on screen, frozen, until Resume, Continue or Back. */
    private boolean userPaused;
    /** The skip confirmation came from the Skip all button (Cancel returns to the cinematic, not the settings). */
    private boolean confirmFromPlaying;
    private int reloadGeneration;

    /**
     * @param def the cinematic, or null to show the error screen straight away
     * @param missingTextures images the loader found missing (drawn as plain backdrops)
     * @param startScene scene to start (or offer to resume) from
     * @param offerResume ask "resume or restart?" first when {@code startScene > 0}
     */
    public CinematicScreen(Mode mode, @Nullable CinematicDefinition def, Set<ResourceLocation> missingTextures,
                           int startScene, boolean offerResume, Callbacks callbacks) {
        super(def != null ? Component.translatable(def.titleKey() != null ? def.titleKey() : "cinematic.allclear.act0.title")
                : Component.translatable("cinematic.allclear.act0.title"));
        this.mode = mode;
        this.def = def;
        this.missingTextures = new HashSet<>(missingTextures);
        this.startScene = def == null ? 0 : Mth.clamp(startScene, 0, def.sceneCount() - 1);
        this.offerResume = offerResume;
        this.callbacks = callbacks;
    }

    public Mode mode() {
        return mode;
    }

    /** For logs and dev scripts: what the cinematic is doing right now. */
    public String debugState() {
        if (controller == null) return "mode=" + mode + " ui=" + ui + " (no cinematic: " + (def == null ? "load error" : "not started") + ")";
        return "mode=" + mode + " ui=" + ui + (userPaused ? " (paused)" : "") + " state="+ controller.state() + " scene=" + (controller.sceneIndex() + 1)
                + " sceneMs=" + controller.sceneTimeMs() + " timelineMs=" + controller.timelineMs()
                + " held=" + controller.isHeld() + " textures=" + (textures == null ? 0 : textures.liveCount());
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void init() {
        if (!setUp) {
            setUp = true;
            lastActivity = Util.getMillis();
            reloadGeneration = ClientCinematics.reloadGeneration();
            if (def == null) {
                showError();
            } else {
                controller = new CinematicController(def, () -> Util.getNanos() / 1_000_000L, new CinematicController.Listener() {
                    @Override
                    public void onSceneChanged(int index) {
                        sceneChanged(index);
                    }

                    @Override
                    public void onFinished(Outcome outcome) {
                        complete(outcome);
                    }
                });
                textures = new CinematicTextures(minecraft, toIds(missingTextures));
                audio = new CinematicAudio(minecraft, def.audio());
                if (offerResume && startScene > 0) ui = Ui.RESUME_CHOICE;
                else begin(startScene);
            }
        }
        buildWidgets();
    }

    private static Set<ResourceLocation> toIds(Set<ResourceLocation> ids) {
        return new HashSet<>(ids);
    }

    private void begin(int scene) {
        if (controller == null || def == null) return;
        controller.start(scene);
        requestTextures(scene);
        preloadStartedAt = Util.getMillis();
        setUi(Ui.PRELOAD);
    }

    @Override
    public void removed() {
        // Replaced by another screen, disconnected, or closed after finishing: always clean up.
        tearDown();
    }

    private void tearDown() {
        if (controller != null && !controller.isFinished()) controller.cancel();
        else if (controller == null && !done) complete(Outcome.CANCELLED);
        if (audio != null) audio.stop();
        if (textures != null) textures.close();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void onClose() {
        // Esc is handled in keyPressed; nothing closes this screen except finishing.
    }

    /** Dev (ShotDirector structure captures): skip the opening the normal way, as if confirmed by the player. */
    public void skipForShots() {
        complete(Outcome.SKIPPED);
    }

    private void complete(Outcome outcome) {
        if (done) return;
        done = true;
        if (audio != null) audio.stop();
        int scene = controller != null ? controller.sceneIndex() : 0;
        if (outcome.handsOff()) {
            ui = Ui.EXITING;
            clearWidgets();
            // Never change screens from inside render(): queue it for the main thread.
            minecraft.execute(() -> callbacks.onDone(outcome, scene));
        } else {
            callbacks.onDone(outcome, scene);
        }
    }

    // ---------------------------------------------------------------- scene changes

    private void sceneChanged(int index) {
        if (def == null) return;
        CinematicScene scene = def.scene(index);
        requestTextures(index);
        if (audio != null) audio.onScene(index, scene.id());
        callbacks.onSceneChanged(index);
        // Screen readers: say the scene's text (the narrator only speaks when it is turned on).
        Component said = Component.translatable("cinematic.allclear.act0.narrate.scene",
                Component.translatable(scene.locationKey()), Component.translatable(scene.titleKey()),
                Component.translatable(scene.narrationKey()));
        minecraft.getNarrator().say(said);
        if (scene.overlay().hasPanel()) {
            List<Component> parts = new ArrayList<>();
            if (scene.overlayTitleKey() != null) parts.add(Component.translatable(scene.overlayTitleKey()));
            for (String k : scene.overlayKeys()) parts.add(Component.translatable(k));
            minecraft.getNarrator().say(CommonComponents.joinForNarration(parts.toArray(Component[]::new)));
        }
    }

    /** Keep the current and next images loaded and release the rest (at most two or three live). */
    private void requestTextures(int index) {
        if (textures == null || def == null) return;
        Set<ResourceLocation> keep = new HashSet<>();
        for (int i = index; i <= Math.min(def.sceneCount() - 1, index + 1); i++) {
            ResourceLocation id = ResourceLocation.tryParse(def.scene(i).texture());
            if (id == null) continue;
            keep.add(id);
            textures.request(id);
        }
        textures.retainOnly(keep);
    }

    // ---------------------------------------------------------------- input

    private void markActivity() {
        lastActivity = Util.getMillis();
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        markActivity();
        switch (ui) {
            case PLAYING -> {
                if (key == GLFW.GLFW_KEY_SPACE) {
                    // Only a fresh press counts (holding Space does not race through scenes).
                    if (spaceArmed) {
                        spaceArmed = false;
                        advance();
                    }
                    return true;
                }
                if (key == GLFW.GLFW_KEY_RIGHT) {
                    advance();
                    return true;
                }
                if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_BACKSPACE) {
                    goBack();
                    return true;
                }
                if (key == GLFW.GLFW_KEY_P) {
                    togglePause();
                    return true;
                }
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    openSettings();
                    return true;
                }
                if (key == GLFW.GLFW_KEY_S) {
                    openSkipAll();
                    return true;
                }
            }
            case SETTINGS -> {
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    closeSettings();
                    return true;
                }
            }
            case CONFIRM_SKIP -> {
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    cancelSkip();
                    return true;
                }
            }
            case PRELOAD -> {
                if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_P) return true;
            }
            default -> {
                if (key == GLFW.GLFW_KEY_ESCAPE) return true;
            }
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_SPACE) spaceArmed = true;
        return super.keyReleased(key, scanCode, modifiers);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        markActivity();
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        markActivity();
        // Only the buttons react to clicks; a click on the picture never advances.
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Continue: also lifts a pause (the next scene should play, not sit frozen on its fade-in). */
    private void advance() {
        if (controller == null) return;
        if (userPaused) unpause();
        controller.requestAdvance();
    }

    /** Back to the start of the previous scene, playing. */
    private void goBack() {
        if (controller == null) return;
        if (userPaused) unpause();
        controller.back();
    }

    private void togglePause() {
        if (controller == null || ui != Ui.PLAYING) return;
        if (userPaused) {
            unpause();
        } else if (controller.state() == CinematicController.State.PLAYING) {   // not during the closing fade
            userPaused = true;
            controller.pause();
            if (audio != null) audio.pause();
            buildWidgets();   // the button now reads Resume
        }
    }

    private void unpause() {
        userPaused = false;
        if (controller != null) controller.resume();
        if (audio != null) audio.resume();
        buildWidgets();
    }

    private void openSettings() {
        if (controller == null || ui != Ui.PLAYING) return;
        // The story waits while the panel is open; a pause the player set stays set afterwards.
        if (!userPaused) {
            controller.pause();
            if (audio != null) audio.pause();
        }
        setUi(Ui.SETTINGS);
    }

    /** Skip all (button or S): straight to the skip confirmation, with the story waiting behind it. */
    private void openSkipAll() {
        if (controller == null || ui != Ui.PLAYING) return;
        if (!userPaused) {
            controller.pause();
            if (audio != null) audio.pause();
        }
        confirmFromPlaying = true;
        setUi(Ui.CONFIRM_SKIP);
    }

    /** Cancel on the skip confirmation: back to wherever it was opened from. */
    private void cancelSkip() {
        if (confirmFromPlaying) closeSettings();
        else setUi(Ui.SETTINGS);
    }

    private void closeSettings() {
        if (controller == null) return;
        if (!userPaused) {
            controller.resume();
            if (audio != null) audio.resume();
        }
        setUi(Ui.PLAYING);
    }

    private void showError() {
        errorShownAt = Util.getMillis();
        if (audio != null) audio.stop();
        setUi(Ui.ERROR);
    }

    private void continueAfterError() {
        if (controller != null) controller.continueAfterError();
        if (!done) complete(Outcome.ERROR);
    }

    private void setUi(Ui next) {
        ui = next;
        buildWidgets();
    }

    // ---------------------------------------------------------------- widgets

    private int margin() {
        return Math.max(8, Math.round(Math.min(width, height) * 0.05F));
    }

    private void buildWidgets() {
        clearWidgets();
        int m = margin();
        switch (ui) {
            case PLAYING -> {
                // Right to left: settings gear, Continue, Pause / Resume, Back.
                Component next = Component.translatable("cinematic.allclear.act0.controls.next").append(" ›");
                Component pause = Component.translatable("cinematic.allclear.act0.controls.pause");
                Component resume = Component.translatable("cinematic.allclear.act0.controls.resume");
                Component back = Component.literal("‹ ").append(Component.translatable("cinematic.allclear.act0.controls.back"));
                Component settings = Component.translatable("cinematic.allclear.act0.controls.settings");
                int h = 16, gap = 4;
                int wNext = font.width(next) + 14;
                int wPause = Math.max(font.width(pause), font.width(resume)) + 14;   // same width either way
                int wBack = font.width(back) + 14;
                int wGear = GEAR.length + 6;
                int y = m + 16;
                int x = width - m - wGear;
                CinematicButton gear = new CinematicButton(x, y, wGear, h, settings, this::openSettings, true);
                gear.icon = true;
                gear.setTooltip(Tooltip.create(settings));
                addRenderableWidget(gear);
                x -= gap + wNext;
                addRenderableWidget(new CinematicButton(x, y, wNext, h, next, this::advance, true));
                x -= gap + wPause;
                addRenderableWidget(new CinematicButton(x, y, wPause, h, userPaused ? resume : pause, this::togglePause, true));
                x -= gap + wBack;
                addRenderableWidget(new CinematicButton(x, y, wBack, h, back, this::goBack, true));
                // Skip all sits alone in the bottom-right corner, apart from scene navigation and clear of
                // the captions (at most 70% of the width, centred) and the terminal panel.
                Component skipAll = Component.translatable("cinematic.allclear.act0.controls.skip_all").append(" ››");
                int wSkip = font.width(skipAll) + 14;
                addRenderableWidget(new CinematicButton(width - m - wSkip, height - m - h, wSkip, h, skipAll, this::openSkipAll, true));
            }
            case SETTINGS -> {
                List<CinematicButton> col = new ArrayList<>();
                col.add(button(Component.translatable("cinematic.allclear.act0.controls.close"), this::closeSettings));
                col.add(button(Component.translatable("cinematic.allclear.act0.controls.skip"), () -> {
                    confirmFromPlaying = false;
                    setUi(Ui.CONFIRM_SKIP);
                }));
                col.add(button(CommonComponents.optionNameValue(Component.translatable("cinematic.allclear.act0.controls.manual"),
                        CommonComponents.optionStatus(CinematicSettings.manualAdvance())), () -> {
                    CinematicSettings.setManualAdvance(!CinematicSettings.manualAdvance());
                    buildWidgets();
                }));
                col.add(button(CommonComponents.optionNameValue(Component.translatable("cinematic.allclear.act0.controls.reduce_motion"),
                        CommonComponents.optionStatus(CinematicSettings.reducedMotion())), () -> {
                    CinematicSettings.setReducedMotion(!CinematicSettings.reducedMotion());
                    buildWidgets();
                }));
                col.add(button(CommonComponents.optionNameValue(Component.translatable("cinematic.allclear.act0.controls.text_size"),
                        Component.translatable("cinematic.allclear.act0.controls.text_size." + CinematicSettings.textSize().key)), () -> {
                    CinematicSettings.setTextSize(CinematicSettings.textSize().next());
                    buildWidgets();
                }));
                col.add(button(CommonComponents.optionNameValue(Component.translatable("cinematic.allclear.act0.controls.volume"),
                        Component.literal(CinematicSettings.volume() + "%")), () -> {
                    int v = CinematicSettings.volume();
                    CinematicSettings.setVolume(v <= 0 ? 100 : v - 25);
                    buildWidgets();
                }));
                col.add(button(CommonComponents.optionNameValue(Component.translatable("cinematic.allclear.act0.controls.mute"),
                        CommonComponents.optionStatus(CinematicSettings.audio())), () -> {
                    CinematicSettings.setAudio(!CinematicSettings.audio());
                    buildWidgets();
                }));
                layoutColumn(col, 0);
            }
            case CONFIRM_SKIP -> {
                List<CinematicButton> col = new ArrayList<>();
                col.add(button(Component.translatable("cinematic.allclear.act0.controls.skip"), () -> {
                    if (controller != null) controller.skip();
                    if (audio != null) audio.setLevel(0F);
                    setUi(Ui.EXITING);
                }));
                col.add(button(Component.translatable("cinematic.allclear.act0.controls.cancel"), this::cancelSkip));
                layoutColumn(col, messageHeight(confirmText()) + 8);
            }
            case ERROR -> {
                List<CinematicButton> col = new ArrayList<>();
                col.add(button(Component.translatable("cinematic.allclear.act0.controls.next"), this::continueAfterError));
                layoutColumn(col, messageHeight(errorText()) + 8);
            }
            case RESUME_CHOICE -> {
                List<CinematicButton> col = new ArrayList<>();
                Component sceneTitle = def != null ? Component.translatable(def.scene(startScene).titleKey()) : Component.empty();
                col.add(button(Component.translatable("cinematic.allclear.act0.controls.resume_from", sceneTitle), () -> begin(startScene)));
                col.add(button(Component.translatable("cinematic.allclear.act0.controls.restart"), () -> begin(0)));
                layoutColumn(col, messageHeight(resumeText()) + 8);
            }
            default -> {}
        }
    }

    private CinematicButton button(Component label, Runnable action) {
        return new CinematicButton(0, 0, 0, 20, label, action, false);
    }

    /** Stacks buttons in a centred column, below {@code headerHeight} of text. */
    private void layoutColumn(List<CinematicButton> buttons, int headerHeight) {
        int w = 0;
        for (CinematicButton b : buttons) w = Math.max(w, font.width(b.getMessage()) + 24);
        w = Math.min(Math.max(w, 160), width - 2 * margin());
        int gap = 4, h = 20;
        int total = headerHeight + buttons.size() * (h + gap) - gap;
        int y = Math.max(margin(), (height - total) / 2) + headerHeight;
        for (CinematicButton b : buttons) {
            b.setX((width - w) / 2);
            b.setY(y);
            b.setWidth(w);
            addRenderableWidget(b);
            y += h + gap;
        }
        if (!buttons.isEmpty() && ui != Ui.PLAYING) setInitialFocus(buttons.get(0));
    }

    private Component confirmText() {
        return Component.translatable(mode == Mode.REPLAY ? "cinematic.allclear.act0.controls.skip_confirm_replay"
                : "cinematic.allclear.act0.controls.skip_confirm");
    }

    private Component errorText() {
        return Component.translatable("cinematic.allclear.act0.controls.error");
    }

    private Component resumeText() {
        return Component.translatable("cinematic.allclear.act0.controls.resume_prompt");
    }

    private int messageHeight(Component text) {
        return font.split(text, messageWidth()).size() * LINE_H;
    }

    private int messageWidth() {
        return Math.min(width - 2 * margin(), 300);
    }

    // ---------------------------------------------------------------- per-frame update

    private void updateClock() {
        if (controller == null || textures == null || def == null) return;
        int gen = ClientCinematics.reloadGeneration();
        if (gen != reloadGeneration) {
            reloadGeneration = gen;
            textures.onResourceReload();
        }
        controller.setSuspended((!minecraft.isWindowActive() && !keepPlayingUnfocused) || minecraft.getOverlay() != null);
        controller.setManual(CinematicSettings.manualAdvance());

        if (controller.state() == CinematicController.State.PRELOADING && (ui == Ui.PRELOAD || ui == Ui.EXITING)) {
            ResourceLocation first = ResourceLocation.tryParse(controller.scene().texture());
            boolean ready = first == null || textures.isMissing(first) || textures.ready(first) != null;
            if (ready || Util.getMillis() - preloadStartedAt > PRELOAD_TIMEOUT_MS) {
                if (ui == Ui.PRELOAD) setUi(Ui.PLAYING);
                controller.ready();
                if (audio != null) audio.start();
            }
        }
        controller.update();

        if (audio != null && controller.state() != CinematicController.State.PAUSED) {
            // Each scene sets its own bed level; during its closing fade the bed eases toward the next
            // scene's level, and the last scene fades it to silence before gameplay.
            CinematicScene s = controller.scene();
            int index = controller.sceneIndex();
            float level = s.ambientLevel();
            if (controller.sceneTimeMs() > s.fadeOutStartMs()) {
                float f = Mth.clamp((controller.sceneTimeMs() - s.fadeOutStartMs()) / (float) Math.max(1, s.fadeOutMs()), 0F, 1F);
                float next = index + 1 < def.sceneCount() ? def.scene(index + 1).ambientLevel() : 0F;
                level = Mth.lerp(f, s.ambientLevel(), next);
            }
            level = Math.min(level, 1F - controller.exitFade());
            audio.setLevel(level);
        }
    }

    // ---------------------------------------------------------------- rendering

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Everything is drawn in render(); no vanilla blur or menu background.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // No toasts over the story. ClientCinematics cancels vanilla toasts as they arrive, but Fancy Toasts
        // takes advancement and quest toasts into its own queue before that event fires; clearing the toast
        // component clears its queue too. Toasts draw after the screen, so none shows for even a frame.
        minecraft.getToasts().clear();
        g.fill(0, 0, width, height, argb(1F, 0x000000));
        if (!renderFailed) {
            g.pose().pushPose();
            try {
                updateClock();
                drawFrame(g);
            } catch (RuntimeException e) {
                // Never strand the player on a broken screen: log it and offer Continue.
                renderFailed = true;
                AllClear.LOGGER.error("Cinematic: rendering failed; showing the continue screen", e);
                if (controller != null) controller.fail();
                minecraft.execute(this::showError);
            } finally {
                // Leave the render state as we found it, even after an error.
                g.pose().popPose();
                g.setColor(1F, 1F, 1F, 1F);
            }
        } else {
            drawPanelBackdrop(g);
            drawMessage(g, errorText(), messageTop(errorText()));
            if (ui == Ui.ERROR && Util.getMillis() - errorShownAt > ERROR_AUTO_CONTINUE_MS) continueAfterError();
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawFrame(GuiGraphics g) {
        switch (ui) {
            case ERROR -> {
                drawPanelBackdrop(g);
                drawMessage(g, errorText(), messageTop(errorText()));
                if (Util.getMillis() - errorShownAt > ERROR_AUTO_CONTINUE_MS) continueAfterError();
                return;
            }
            case RESUME_CHOICE -> {
                drawPanelBackdrop(g);
                drawMessage(g, resumeText(), messageTop(resumeText()));
                return;
            }
            case PRELOAD -> {
                return;   // black until the first image is ready (the scene then fades in from black)
            }
            default -> {}
        }
        if (controller == null || def == null) return;
        if (controller.state() == CinematicController.State.FINISHED || controller.state() == CinematicController.State.CANCELLED) return;

        boolean panelOpen = ui == Ui.SETTINGS || ui == Ui.CONFIRM_SKIP;
        drawScene(g, controller.sceneIndex(), controller.sceneTimeMs(), !panelOpen);

        float exit = controller.exitFade();
        if (exit > 0F) g.fill(0, 0, width, height, argb(exit, 0x000000));

        if (ui == Ui.SETTINGS || ui == Ui.CONFIRM_SKIP) {
            g.fill(0, 0, width, height, argb(0.82F, 0x000000));
            if (ui == Ui.SETTINGS) {
                Component title = Component.translatable("cinematic.allclear.act0.controls.settings");
                int y = children().isEmpty() ? height / 2 : ((CinematicButton) children().get(0)).getY() - 16;
                drawCentered(g, title, width / 2F, y, 1F, argb(1F, ORANGE), false);
            } else {
                drawMessage(g, confirmText(), messageTop(confirmText()));
            }
        }
    }

    // ---------------------------------------------------------------- the scene

    /** @param withText false behind the pause / skip panels: just the picture, so nothing collides with the buttons */
    private void drawScene(GuiGraphics g, int index, long t, boolean withText) {
        CinematicScene s = def.scene(index);
        boolean reduced = CinematicSettings.reducedMotion();
        float ts = textScale();
        int m = margin();

        // Letterbox: the art is always 16:9, contained, never stretched.
        float fw = Math.min(width, height * 16F / 9F), fh = fw * 9F / 16F;
        float fx = (width - fw) / 2F, fy = (height - fh) / 2F;
        g.fill(0, 0, width, height, argb(1F, NAVY));
        drawArt(g, s, t, fx, fy, fw, fh, reduced);

        if (s.overlay().archival() && !reduced) drawArchive(g, fx, fy, fw, fh);

        float black = sceneFade(s, t);

        // Readability gradients behind the marker (top) and captions (bottom).
        int bottomH = (int) (height * 0.40F);
        g.fillGradient(0, height - bottomH, width, height, argb(0F, NAVY), argb(0.88F, NAVY));
        g.fillGradient(0, 0, width, (int) (height * 0.22F), argb(0.62F, NAVY), argb(0F, NAVY));

        if (black > 0F) g.fill(0, 0, width, height, argb(black, 0x000000));
        float vis = 1F - black;
        if (!withText) return;

        // Caption layout first: the panel and title card fit around it. Sequential captions each sit on
        // the bottom margin; the tallest one sets where the rest of the layout stops.
        List<CinematicScene.Caption> beats = s.captionBeats();
        List<List<FormattedCharSequence>> captions = new ArrayList<>();
        int captionLines = 0;
        for (CinematicScene.Caption beat : beats) {
            List<FormattedCharSequence> lines = font.split(Component.translatable(beat.key()), captionWrap(ts));
            captions.add(lines);
            captionLines = Math.max(captionLines, lines.size());
        }
        float captionTop = height - m - captionLines * LINE_H * ts;

        // Terminal / mission panel, possibly a separate timed block on small screens.
        PanelLayout panel = s.overlay().hasPanel() ? layoutPanel(s, ts, captionTop) : null;

        drawMarker(g, s, t, ts, m, vis);
        if (index == 0 && def.titleKey() != null) drawOpeningTitle(g, t, ts, vis);
        if (panel != null) drawPanel(g, s, t, ts, panel, vis, reduced);
        if (s.titleCardKey() != null) drawTitleCard(g, s, t, ts, panel, captionTop, vis);

        for (int i = 0; i < beats.size(); i++) {
            float captionAlpha = captionAlpha(beats.get(i), t, panel);
            if (captionAlpha * vis <= 0.02F) continue;
            List<FormattedCharSequence> lines = captions.get(i);
            float y = height - m - lines.size() * LINE_H * ts;
            for (FormattedCharSequence line : lines) {
                drawCentered(g, line, width / 2F, y, ts, argb(captionAlpha * vis, TEXT), true);
                y += LINE_H * ts;
            }
        }
        if (controller != null && controller.isHeld() && ui == Ui.PLAYING && !userPaused) {
            Component hint = Component.translatable("cinematic.allclear.act0.controls.held");
            drawCentered(g, hint, width / 2F, height - m * 0.5F - 4, 1F, argb(0.75F, CYAN), false);
        }

        if (s.endCard() != null) drawEndCard(g, s, t, ts);
        drawChrome(g, index, m);
    }

    /** Black over the picture from the scene's own fade in / fade out (0 = clear). */
    private static float sceneFade(CinematicScene s, long t) {
        long fadeT = t - s.fadeInStartMs();
        float in = t < s.fadeInStartMs() ? 1F
                : s.fadeInMs() > 0 && fadeT < s.fadeInMs() ? 1F - ease(fadeT / (float) s.fadeInMs()) : 0F;
        float out = s.fadeOutMs() > 0 && t > s.fadeOutStartMs() ? ease((t - s.fadeOutStartMs()) / (float) s.fadeOutMs()) : 0F;
        return Mth.clamp(Math.max(in, out), 0F, 1F);
    }

    private void drawArt(GuiGraphics g, CinematicScene s, long t, float fx, float fy, float fw, float fh, boolean reduced) {
        ResourceLocation id = ResourceLocation.tryParse(s.texture());
        ResourceLocation tex = id == null || textures == null ? null : textures.ready(id);
        int x0 = Mth.floor(fx), y0 = Mth.floor(fy), x1 = Mth.ceil(fx + fw), y1 = Mth.ceil(fy + fh);
        if (tex == null) {
            // Missing or still loading: a quiet backdrop in the scene's palette, never a checkerboard.
            int tint = s.planet() == CinematicScene.Planet.MARS ? MARS : s.planet() == CinematicScene.Planet.EARTH ? EARTH : NAVY;
            g.fillGradient(x0, y0, x1, y1, argb(1F, NAVY), argb(1F, mix(NAVY, tint, 0.55F)));
            return;
        }
        float p = ease(Mth.clamp(t / (float) s.durationMs(), 0F, 1F));
        CinematicScene.Motion mo = s.motion();
        double scale = 1.0, pan = 0.0;
        if (!reduced) {
            switch (mo.preset()) {
                case SLOW_PUSH -> scale = 1.0 + (mo.maxScale() - 1.0) * p;
                case SLOW_PULL -> scale = mo.maxScale() - (mo.maxScale() - 1.0) * p;
                case SLOW_PAN -> {
                    scale = Math.min(mo.maxScale(), 1.0 + 2.0 * mo.maxPanFraction() + 0.004);
                    pan = (p * 2.0 - 1.0) * mo.maxPanFraction();
                }
                default -> {}
            }
        }
        // Never pan past the zoomed picture's edge.
        double maxPan = (scale - 1.0) / 2.0;
        pan = Mth.clamp(pan, -maxPan, maxPan);

        g.enableScissor(x0, y0, x1, y1);
        try {
            g.pose().pushPose();
            g.pose().translate(fx + fw / 2F + (float) (pan * fw), fy + fh / 2F, 0F);
            g.pose().scale((float) (fw * scale / 1920.0), (float) (fh * scale / 1080.0), 1F);
            g.pose().translate(-960F, -540F, 0F);
            g.blit(tex, 0, 0, 1920, 1080, 0F, 0F, 1920, 1080, 1920, 1080);
            g.pose().popPose();
        } finally {
            g.disableScissor();
        }
    }

    /** The Earth history scenes: faint static scanlines, a cool cast and a vignette. Nothing flickers. */
    private void drawArchive(GuiGraphics g, float fx, float fy, float fw, float fh) {
        int x0 = Mth.floor(fx), x1 = Mth.ceil(fx + fw), y0 = Mth.floor(fy), y1 = Mth.ceil(fy + fh);
        g.fill(x0, y0, x1, y1, argb(0.10F, NAVY));
        int line = argb(0.09F, 0x000000);
        for (int y = y0; y < y1; y += 3) g.fill(x0, y, x1, y + 1, line);
        int band = Math.max(4, (int) (fh * 0.12F));
        g.fillGradient(x0, y0, x1, y0 + band, argb(0.45F, NAVY), argb(0F, NAVY));
    }

    private void drawMarker(GuiGraphics g, CinematicScene s, long t, float ts, int m, float vis) {
        float a = ramp(t, 250, 500) * vis;
        if (a <= 0.02F) return;
        Component loc = Component.translatable(s.locationKey());
        if (s.overlay().archival()) {
            loc = loc.copy().append("  ·  ").append(Component.translatable("cinematic.allclear.act0.archive"));
        }
        Component title = Component.translatable(s.titleKey());
        float titleScale = ts * 1.25F;
        float h = LINE_H * ts + 2 + LINE_H * titleScale;
        g.fill(m, m, m + 2, m + Math.round(h), argb(a, ORANGE));
        drawText(g, loc, m + 7, m, ts, argb(a, CYAN), true);
        drawText(g, title, m + 7, m + LINE_H * ts + 2, titleScale, argb(a, TEXT), true);
    }

    private void drawOpeningTitle(GuiGraphics g, long t, float ts, float vis) {
        // Gone before the first scene's caption starts (fun review 22: the two used to overlap).
        int fade = CinematicScene.OPENING_TITLE_FADE_MS;
        float a = Math.min(ramp(t, 300, 600), 1F - ramp(t, CinematicScene.OPENING_TITLE_END_MS - fade, fade)) * vis;
        if (a <= 0.02F) return;
        Component title = Component.translatable(def.titleKey());
        float scale = fitScale(title, width * 0.8F, 2F * ts);
        drawCentered(g, title, width / 2F, height * 0.40F, scale, argb(a, TEXT), true);
        float lineW = font.width(title) * scale * 0.5F;
        g.fill(Math.round(width / 2F - lineW / 2F), Math.round(height * 0.40F + LINE_H * scale + 2),
                Math.round(width / 2F + lineW / 2F), Math.round(height * 0.40F + LINE_H * scale + 3), argb(a * 0.8F, ORANGE));
    }

    private void drawEndCard(GuiGraphics g, CinematicScene s, long t, float ts) {
        int start = s.endCardStartMs();
        if (t < start) return;
        float cover = ease(ramp(t, start, 400));
        g.fill(0, 0, width, height, argb(cover, 0x000000));
        float a = Math.min(ramp(t, start + 300, 400), 1F - ramp(t, s.durationMs() - 400, 400));
        if (a <= 0.02F) return;
        Component text = Component.translatable(s.endCard().textKey());
        float scale = fitScale(text, width * 0.8F, 2F * ts);
        drawCentered(g, text, width / 2F, height / 2F - LINE_H * scale / 2F, scale, argb(a, TEXT), false);
    }

    private void drawTitleCard(GuiGraphics g, CinematicScene s, long t, float ts, @Nullable PanelLayout panel,
                               float captionTop, float vis) {
        if (panel != null && panel.timedSplit && t < panel.splitAt) return;
        float a = ramp(t, 1800, 700) * vis;
        if (a <= 0.02F) return;
        Component text = Component.translatable(s.titleCardKey());
        int m = margin();
        float left = m, right = width - m;
        if (panel != null && panel.side) {
            if (s.overlayAnchor() == CinematicScene.Anchor.RIGHT) right = panel.x - m;
            else left = panel.x + panel.w + m;
        }
        float avail = right - left;
        float scale = titleCardScale(text, ts, avail);
        float pad = titleCardPad(scale);
        float cx = (left + right) / 2F;
        // cy is the top of the text; the backing plate reaches pad above it and the underline plus pad below.
        float cy = Math.min(height * 0.42F, captionTop - LINE_H * scale - TITLE_UNDERLINE - pad - 12);
        // Centred panel above: the card goes under it (layoutPanel made sure it fits).
        if (panel != null && !panel.side && !panel.timedSplit) cy = panel.y + panel.h + 8 + pad;

        // Over a bright picture the big title needs its own ground: a dark translucent plate with a thin
        // frame (the picture still shows through), the orange underline inside it, and an outlined title.
        float textW = font.width(text) * scale;
        int x0 = Math.round(cx - textW / 2F - pad), x1 = Math.round(cx + textW / 2F + pad);
        int y0 = Math.round(cy - pad), y1 = Math.round(cy + LINE_H * scale + TITLE_UNDERLINE + pad);
        g.fill(x0, y0, x1, y1, argb(0.72F * a, TITLE_PLATE));
        int frame = argb(0.30F * a, CYAN);
        g.fill(x0, y0, x1, y0 + 1, frame);
        g.fill(x0, y1 - 1, x1, y1, frame);
        g.fill(x0, y0, x0 + 1, y1, frame);
        g.fill(x1 - 1, y0, x1, y1, frame);

        drawOutlined(g, text.getVisualOrderText(), cx - textW / 2F, cy, scale, a);
        float lineW = textW * 0.8F;
        float ly = cy + LINE_H * scale + 1;
        g.fill(Math.round(cx - lineW / 2F), Math.round(ly), Math.round(cx + lineW / 2F),
                Math.round(ly + Math.max(1F, scale * 0.5F)), argb(a * 0.95F, ORANGE));
    }

    /** Near-black behind the title card. */
    private static final int TITLE_PLATE = 0x070B0F;
    /** Room under the title for the underline, in GUI units. */
    private static final int TITLE_UNDERLINE = 4;

    private float titleCardScale(Component text, float ts, float avail) {
        // Leave room inside the available width for the plate's padding.
        return fitScale(text, avail * 0.8F, 4F * ts);
    }

    private static float titleCardPad(float scale) {
        return Math.max(4F, scale * 2.5F);
    }

    /**
     * Text with a crisp dark outline (the eight neighbouring copies), so it reads on any background
     * without losing the pixel font's look. The outline is half a font pixel wide, at least one GUI unit.
     */
    private void drawOutlined(GuiGraphics g, FormattedCharSequence text, float x, float y, float scale, float alpha) {
        float o = Math.max(1F, scale * 0.5F);
        int outline = argb(alpha * 0.9F, 0x020304);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) drawText(g, text, x + dx * o, y + dy * o, scale, outline, false);
            }
        }
        drawText(g, text, x, y, scale, argb(alpha, TEXT), false);
    }

    // ---------------------------------------------------------------- the terminal / mission / bulletin panel

    /** Where the panel goes. {@code side}: beside the picture; {@code timedSplit}: panel first, then caption. */
    private record PanelLayout(int x, int y, int w, int h, boolean side, boolean timedSplit, long splitAt,
                               List<FormattedCharSequence> header, List<FormattedCharSequence> lines,
                               List<Integer> entryStarts) {
        int entryOf(int line) {
            int e = 0;
            while (e + 1 < entryStarts.size() && entryStarts.get(e + 1) <= line) e++;
            return e;
        }
    }

    private static final int PANEL_PAD = 6;
    /** Space between bulletin reports, in unscaled GUI units. */
    private static final int BULLETIN_GAP = 3;
    /** Bulletin reports fade in one after another, this far apart, each over {@link #BULLETIN_FADE_MS}. */
    private static final long BULLETIN_STAGGER_MS = 700;
    private static final long BULLETIN_FADE_MS = 500;

    private PanelLayout layoutPanel(CinematicScene s, float ts, float captionTop) {
        int m = margin();
        boolean wide = width >= 400 && width / (float) height >= 1.45F;
        // A bulletin's reports are sentences, not short terminal fields: a wider column keeps them from
        // wrapping so much that the panel no longer fits beside the caption.
        boolean bulletin = s.overlay().bulletin();
        int w = wide ? Mth.clamp(Math.round(width * (bulletin ? 0.46F : 0.32F)), bulletin ? 180 : 150, bulletin ? 360 : 300)
                : Math.min(width - 2 * m, 320);
        int wrap = Math.max(40, (int) ((w - 2 * PANEL_PAD) / ts));
        List<FormattedCharSequence> header = s.overlayTitleKey() == null ? List.of()
                : font.split(Component.translatable(s.overlayTitleKey()), wrap);
        List<FormattedCharSequence> lines = new ArrayList<>();
        // Terminal lines get a prompt; bulletin lines are quoted reports, so a bullet. Each entry stays
        // one entry when it wraps (the reveal below counts entries, not wrapped lines).
        String prefix = s.overlay().bulletin() ? "• " : "> ";
        List<Integer> entryStarts = new ArrayList<>();
        for (String k : s.overlayKeys()) {
            entryStarts.add(lines.size());
            lines.addAll(font.split(Component.literal(prefix).append(Component.translatable(k)), wrap));
        }
        int gaps = s.overlay().bulletin() ? Math.max(0, s.overlayKeys().size() - 1) : 0;
        int h = Math.round(2 * PANEL_PAD + (header.isEmpty() ? 0 : (header.size() * LINE_H + 5) * ts)
                + lines.size() * LINE_H * ts + gaps * BULLETIN_GAP * ts);

        // Below the location marker and the top-right controls (and their key hint), above the caption.
        int top = m + Math.max(Math.round(LINE_H * ts * 2.5F) + 14, 50);
        int bottom = Math.round(captionTop) - 8;
        int x = wide ? (s.overlayAnchor() == CinematicScene.Anchor.RIGHT ? width - m - w : m) : (width - w) / 2;
        int panelChars = s.overlayTitleKey() == null ? 0 : Component.translatable(s.overlayTitleKey()).getString().length();
        for (String k : s.overlayKeys()) panelChars += Component.translatable(k).getString().length();
        long splitAt = s.splitAtMs(panelChars, Component.translatable(s.narrationKey()).getString().length());
        // A centred panel shares the middle with the title card, so the card needs room under it.
        int needed = h;
        if (!wide && s.titleCardKey() != null) needed += titleCardHeight(s, ts, width - 2 * m) + 8;
        if (needed <= bottom - top) {
            int y = wide ? top + (bottom - top - h) / 3 : top;
            return new PanelLayout(x, y, w, h, wide, false, splitAt, header, lines, List.copyOf(entryStarts));
        }
        // Not enough room: show the panel, then the caption, each on its own (same spot as the caption).
        int y = Math.max(m, Math.min(top, height - m - h));
        return new PanelLayout((width - w) / 2, y, w, h, false, true, splitAt, header, lines, List.copyOf(entryStarts));
    }

    /** Height of the title card with its underline, drawn at most {@code avail} wide. */
    private int titleCardHeight(CinematicScene s, float ts, float avail) {
        if (s.titleCardKey() == null) return 0;
        float scale = titleCardScale(Component.translatable(s.titleCardKey()), ts, avail);
        return Math.round(LINE_H * scale + TITLE_UNDERLINE + 2 * titleCardPad(scale));
    }

    private float captionAlpha(CinematicScene.Caption beat, long t, @Nullable PanelLayout panel) {
        long start = beat.startMs();
        if (panel != null && panel.timedSplit) start = Math.max(start, panel.splitAt);
        float in = ramp(t, start, CinematicScene.CAPTION_FADE_MS);
        float out = 1F - ramp(t, beat.endMs() - CinematicScene.CAPTION_FADE_MS, CinematicScene.CAPTION_FADE_MS);
        return Math.min(in, out);
    }

    private void drawPanel(GuiGraphics g, CinematicScene s, long t, float ts, PanelLayout p, float vis, boolean reduced) {
        long start = s.narrationStartMs() + 300L;
        long end = p.timedSplit ? p.splitAt : s.fadeOutStartMs();
        float a = Math.min(ramp(t, start, 300), 1F - ramp(t, end - 300, 300)) * vis;
        if (a <= 0.02F) return;
        g.fill(p.x, p.y, p.x + p.w, p.y + p.h, argb(0.82F * a, NAVY));
        int border = argb(0.45F * a, CYAN);
        g.fill(p.x, p.y, p.x + p.w, p.y + 1, border);
        g.fill(p.x, p.y + p.h - 1, p.x + p.w, p.y + p.h, border);
        g.fill(p.x, p.y, p.x + 1, p.y + p.h, border);
        g.fill(p.x + p.w - 1, p.y, p.x + p.w, p.y + p.h, border);
        g.fill(p.x, p.y, p.x + 2, p.y + Math.min(p.h, 14), argb(a, ORANGE));

        float y = p.y + PANEL_PAD;
        if (!p.header.isEmpty()) {
            for (FormattedCharSequence line : p.header) {
                drawText(g, line, p.x + PANEL_PAD, y, ts, argb(a, ORANGE), false);
                y += LINE_H * ts;
            }
            y += 2;
            g.fill(p.x + PANEL_PAD, Math.round(y), p.x + p.w - PANEL_PAD, Math.round(y) + 1, argb(0.30F * a, CYAN));
            y += 3 * ts;
        }
        boolean instant = reduced || CinematicSettings.manualAdvance();
        if (s.overlay().bulletin()) {
            // Archive bulletin: whole reports fade in gently, one after another (all four are up about
            // 2.6 s in), then stay. No ticker, no typing. All at once with reduced motion or manual advance.
            int entry = -1;
            for (int i = 0; i < p.lines.size(); i++) {
                int e = p.entryOf(i);
                if (e != entry && entry >= 0) y += BULLETIN_GAP * ts;
                entry = e;
                float la = instant ? 1F : ramp(t, start + e * BULLETIN_STAGGER_MS, BULLETIN_FADE_MS);
                drawText(g, p.lines.get(i), p.x + PANEL_PAD, y, ts, argb(a * la, TEXT), false);
                y += LINE_H * ts;
            }
            return;
        }
        // Lines appear one by one over about 1.5 s; all at once with reduced motion or manual advance.
        int n = p.lines.size();
        int shown = n;
        if (!instant && n > 0) {
            long per = Math.min(300, 1500 / n);
            shown = (int) Mth.clamp((t - start) / per + 1, 0, n);
        }
        for (int i = 0; i < shown; i++) {
            drawText(g, p.lines.get(i), p.x + PANEL_PAD, y, ts, argb(a, CYAN), false);
            y += LINE_H * ts;
        }
    }

    // ---------------------------------------------------------------- controls and progress

    private void drawChrome(GuiGraphics g, int index, int m) {
        if (ui != Ui.PLAYING || def == null || controller == null) return;
        float a = chromeAlpha();
        Component progress = Component.translatable("cinematic.allclear.act0.progress",
                String.format("%02d", index + 1), String.format("%02d", def.sceneCount()));
        int pw = font.width(progress);
        drawText(g, progress, width - m - pw, m, 1F, argb(0.85F * a, CYAN), true);
        int barW = 64, barY = m + LINE_H + 1;
        float frac = Mth.clamp(controller.timelineMs() / (float) Math.max(1, def.totalDurationMs()), 0F, 1F);
        g.fill(width - m - barW, barY, width - m, barY + 1, argb(0.35F * a, TEXT));
        g.fill(width - m - barW, barY, width - m - barW + Math.round(barW * frac), barY + 1, argb(0.9F * a, ORANGE));
        if (userPaused) {
            // A plain badge at the top centre, clear of the marker and the controls; nothing blinks.
            Component badge = Component.literal("❚❚  ").append(Component.translatable("cinematic.allclear.act0.controls.paused"));
            int bw = font.width(badge) + 12, bx = (width - bw) / 2, by = Math.max(2, m - 4);
            g.fill(bx, by, bx + bw, by + 16, argb(0.82F, NAVY));
            g.fill(bx, by + 15, bx + bw, by + 16, argb(1F, ORANGE));
            drawCentered(g, badge, width / 2F, by + 4, 1F, argb(1F, ORANGE), false);
        }
        // Key hints for the first few seconds, and whenever the player moves the mouse or presses a key.
        if (Util.getMillis() - lastActivity < IDLE_DIM_MS || userPaused) {
            Component hint = Component.translatable("cinematic.allclear.act0.controls.hint");
            int hw = font.width(hint);
            drawText(g, hint, width - m - hw, m + 16 + 16 + 4, 1F, argb(0.7F * a, TEXT), true);
        }
    }

    /** Controls dim to 40% after a few seconds without input. */
    private float chromeAlpha() {
        if (userPaused) return 1F;
        long idle = Util.getMillis() - lastActivity;
        return idle < IDLE_DIM_MS ? 1F : Mth.lerp(Mth.clamp((idle - IDLE_DIM_MS) / 500F, 0F, 1F), 1F, 0.4F);
    }

    // ---------------------------------------------------------------- panels for pause / error / resume

    private void drawPanelBackdrop(GuiGraphics g) {
        g.fill(0, 0, width, height, argb(1F, NAVY));
        g.fill(margin(), height / 2, margin() + 2, height / 2 + 1, argb(1F, ORANGE));
    }

    private int messageTop(Component text) {
        int h = messageHeight(text);
        int buttons = children().size() * 24;
        return Math.max(margin(), (height - h - 8 - buttons) / 2);
    }

    private void drawMessage(GuiGraphics g, Component text, int top) {
        int y = top;
        for (FormattedCharSequence line : font.split(text, messageWidth())) {
            drawCentered(g, line, width / 2F, y, 1F, argb(1F, TEXT), false);
            y += LINE_H;
        }
    }

    // ---------------------------------------------------------------- text helpers

    private float textScale() {
        float s = CinematicSettings.textSize().scale;
        // Very small GUI widths: keep captions inside the screen.
        if (width < 360) s = Math.min(s, 1F);
        return s;
    }

    /** Caption wrap width in unscaled font units: at most 70% of the screen. */
    private int captionWrap(float ts) {
        float max = Math.min(width * 0.70F, 520F);
        return Math.max(60, (int) (max / ts));
    }

    private float fitScale(Component text, float maxWidth, float wanted) {
        float w = Math.max(1, font.width(text));
        return Math.max(1F, Math.min(wanted, maxWidth / w));
    }

    private void drawText(GuiGraphics g, Component text, float x, float y, float scale, int color, boolean shadow) {
        drawText(g, text.getVisualOrderText(), x, y, scale, color, shadow);
    }

    private void drawText(GuiGraphics g, FormattedCharSequence text, float x, float y, float scale, int color, boolean shadow) {
        // Font treats alpha below 4 as opaque, so nearly invisible text is skipped instead.
        if ((color >>> 24) < 5) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0F);
        g.pose().scale(scale, scale, 1F);
        g.drawString(font, text, 0, 0, color, shadow);
        g.pose().popPose();
    }

    private void drawCentered(GuiGraphics g, Component text, float cx, float y, float scale, int color, boolean shadow) {
        drawCentered(g, text.getVisualOrderText(), cx, y, scale, color, shadow);
    }

    private void drawCentered(GuiGraphics g, FormattedCharSequence text, float cx, float y, float scale, int color, boolean shadow) {
        drawText(g, text, cx - font.width(text) * scale / 2F, y, scale, color, shadow);
    }

    // ---------------------------------------------------------------- maths

    static int argb(float alpha, int rgb) {
        int a = Mth.clamp(Math.round(alpha * 255F), 0, 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static int mix(int c1, int c2, float f) {
        int r = Math.round(Mth.lerp(f, (c1 >> 16) & 255, (c2 >> 16) & 255));
        int gr = Math.round(Mth.lerp(f, (c1 >> 8) & 255, (c2 >> 8) & 255));
        int b = Math.round(Mth.lerp(f, c1 & 255, c2 & 255));
        return (r << 16) | (gr << 8) | b;
    }

    /** 0 before {@code start}, rising to 1 over {@code length} ms. */
    private static float ramp(long t, long start, long length) {
        if (length <= 0) return t >= start ? 1F : 0F;
        return Mth.clamp((t - start) / (float) length, 0F, 1F);
    }

    private static float ease(float x) {
        x = Mth.clamp(x, 0F, 1F);
        return x * x * (3F - 2F * x);
    }

    // ---------------------------------------------------------------- button

    /** A 9 x 9 pixel gear for the settings button (one GUI unit per pixel, like the font). */
    private static final boolean[][] GEAR = parseIcon(
            "....#....",
            ".#.###.#.",
            "..#####..",
            ".##...##.",
            "###...###",
            ".##...##.",
            "..#####..",
            ".#.###.#.",
            "....#....");

    private static boolean[][] parseIcon(String... rows) {
        boolean[][] px = new boolean[rows.length][];
        for (int r = 0; r < rows.length; r++) {
            px[r] = new boolean[rows[r].length()];
            for (int c = 0; c < rows[r].length(); c++) px[r][c] = rows[r].charAt(c) == '#';
        }
        return px;
    }

    /** A thin-bordered terminal-style button; keyboard focusable and narrated like any vanilla button. */
    private final class CinematicButton extends AbstractButton {
        private final Runnable action;
        private final boolean chrome;
        /** Draw the gear instead of the label (the label still names it for narration and the tooltip). */
        boolean icon;

        CinematicButton(int x, int y, int w, int h, Component label, Runnable action, boolean chrome) {
            super(x, y, w, h, label);
            this.action = action;
            this.chrome = chrome;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            float a = chrome ? chromeAlpha() : 1F;
            boolean hot = isHoveredOrFocused();
            if (hot) a = 1F;
            Font f = font;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            g.fill(x, y, x + w, y + h, argb((hot ? 0.92F : 0.72F) * a, NAVY));
            int border = hot ? argb(a, ORANGE) : argb(0.45F * a, TEXT);
            g.fill(x, y, x + w, y + 1, border);
            g.fill(x, y + h - 1, x + w, y + h, border);
            g.fill(x, y, x + 1, y + h, border);
            g.fill(x + w - 1, y, x + w, y + h, border);
            if (isFocused()) g.fill(x + 2, y + 2, x + 3, y + h - 2, argb(a, ORANGE));
            int color = argb(a, hot ? ORANGE : TEXT);
            if (icon) {
                int ix = x + (w - GEAR.length) / 2, iy = y + (h - GEAR.length) / 2;
                for (int r = 0; r < GEAR.length; r++) {
                    for (int c = 0; c < GEAR.length; c++) {
                        if (GEAR[r][c]) g.fill(ix + c, iy + r, ix + c + 1, iy + r + 1, color);
                    }
                }
            } else if ((color >>> 24) >= 5) {
                g.drawString(f, getMessage(), x + (w - f.width(getMessage())) / 2, y + (h - 8) / 2, color, false);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}

package com.tmac2k.allclear.client.cinematic;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cinematic.CinematicController.Outcome;
import com.tmac2k.allclear.cinematic.CinematicDefinition;
import com.tmac2k.allclear.cinematic.CinematicLoader;
import com.tmac2k.allclear.network.Act0Network;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.ToastAddEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Client glue for the Act 0 opening: waits for the server's start message and opens the cinematic
 * once the world is actually on screen, sends progress and the result back, fades the game in
 * afterwards, and adds the replay button to the title screen.
 */
public final class ClientCinematics {
    private ClientCinematics() {}

    public static final ResourceLocation ACT0 = AllClear.id("cinematics/act0.json");
    /** The replay button's icon ({@code textures/gui/sprites/icon/replay.png}). */
    private static final ResourceLocation REPLAY_ICON = AllClear.id("icon/replay");
    private static final long HANDOFF_FADE_MS = 1500;

    /**
     * A start the server asked for, waiting for the client to be ready. Tied to the connection it
     * came from, so it can never leak into another world.
     *
     * @param resumeSceneId from the server: the stable id to resume at (resolved against the loaded
     *                      cut when it opens), or null when {@code scene} is already a position in it
     */
    private record Pending(ClientPacketListener connection, int session, int scene, @Nullable String resumeSceneId,
                           boolean offerResume) {}

    @Nullable private static Pending pending;
    private static int reloadGeneration;
    private static long handoffFadeStart = -1;

    public static void register(IEventBus modBus, IEventBus gameBus) {
        Act0Network.setClientStartHandler(ClientCinematics::onStart);
        modBus.addListener(ClientCinematics::onRegisterReloadListeners);
        modBus.addListener(ClientCinematics::onRegisterGuiLayers);
        gameBus.addListener(ClientCinematics::onClientTick);
        gameBus.addListener(ClientCinematics::onLoggingOut);
        gameBus.addListener(ClientCinematics::onScreenInit);
        gameBus.addListener(ClientCinematics::onSelectMusic);
        gameBus.addListener(ClientCinematics::onToast);
    }

    static int reloadGeneration() {
        return reloadGeneration;
    }

    // ---------------------------------------------------------------- campaign start

    private static void onStart(Act0Network.Start start) {
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener connection = mc.getConnection();
        if (connection == null) return;
        if (mc.screen instanceof CinematicScreen screen && screen.mode() == CinematicScreen.Mode.CAMPAIGN) {
            return;   // already playing it
        }
        String resume = start.resumeSceneId() == null ? "" : start.resumeSceneId();
        pending = new Pending(connection, start.session(), 0, resume, !resume.isEmpty());
    }

    /**
     * Opens a waiting cinematic once the player is in the world and nothing else is on screen
     * (loading screens have closed, no menu is open). Runs at the end of the client tick, before the
     * next frame is drawn, so the world never flashes up first.
     */
    private static void onClientTick(ClientTickEvent.Post event) {
        Pending p = pending;
        if (p == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != p.connection()) {
            pending = null;
            return;
        }
        if (mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        pending = null;
        Loaded loaded = load(mc);
        CinematicDefinition def = loaded.result.definition();
        int version = def != null ? def.completionVersion() : 1;
        // Resume by stable scene id: positions shift when a revised cut inserts scenes. An id this cut
        // doesn't have restarts only the playback, from the first scene.
        int scene = p.scene();
        boolean offerResume = p.offerResume();
        if (p.resumeSceneId() != null && def != null) {
            scene = def.resumeIndex(p.resumeSceneId());
            offerResume = offerResume && scene > 0;
            if (!p.resumeSceneId().isEmpty() && def.indexOf(p.resumeSceneId()) < 0) {
                AllClear.LOGGER.info("Cinematic: saved scene '{}' isn't in this cut; starting from the beginning", p.resumeSceneId());
            }
        }
        mc.getToasts().clear();   // toasts queued while joining (recipes, tutorial) would cover the story
        mc.setScreen(new CinematicScreen(CinematicScreen.Mode.CAMPAIGN, def, loaded.missing,
                scene, offerResume, campaignCallbacks(mc, p, def, version)));
    }

    private static CinematicScreen.Callbacks campaignCallbacks(Minecraft mc, Pending p, @Nullable CinematicDefinition def,
                                                               int completionVersion) {
        return new CinematicScreen.Callbacks() {
            @Override
            public void onSceneChanged(int index) {
                if (def == null || index < 0 || index >= def.sceneCount()) return;
                if (mc.getConnection() == p.connection()) {
                    PacketDistributor.sendToServer(new Act0Network.Progress(p.session(), index, def.scene(index).id()));
                }
            }

            @Override
            public void onDone(Outcome outcome, int scene) {
                if (!outcome.handsOff()) {
                    // Torn down early. Still in the same world (another screen replaced it, or the player
                    // died): pick it up again where it was as soon as the screen is free.
                    if (mc.getConnection() == p.connection() && mc.level != null) {
                        pending = new Pending(p.connection(), p.session(), scene, null, false);
                    }
                    return;
                }
                if (mc.getConnection() == p.connection()) {
                    PacketDistributor.sendToServer(new Act0Network.Finish(p.session(), outcome.ordinal(), scene, completionVersion));
                }
                if (outcome == Outcome.ERROR) AllClear.LOGGER.warn("Cinematic: continued to Act 1 after an error");
                if (mc.screen instanceof CinematicScreen) mc.setScreen(null);
                // Act 1 opens on the player waking in the lander: fade in from the cinematic's black.
                handoffFadeStart = Util.getMillis();
            }
        };
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        pending = null;
        handoffFadeStart = -1;
    }

    // ---------------------------------------------------------------- replay from the title screen

    /** Adds a small "replay opening" icon button to the right of vanilla's accessibility button. */
    private static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen title)) return;
        int x = title.width / 2 + 128, y = title.height / 4 + 32 + 22 + 72 + 12;
        for (GuiEventListener l : event.getListenersList()) {
            if (l instanceof SpriteIconButton b && b.getMessage().getContents() instanceof TranslatableContents tc
                    && tc.getKey().equals("options.accessibility")) {
                x = b.getX() + b.getWidth() + 4;
                y = b.getY();
            }
        }
        Component label = Component.translatable("cinematic.allclear.act0.controls.replay");
        SpriteIconButton button = SpriteIconButton.builder(label, b -> openReplay(title), true)
                .width(20)
                .sprite(REPLAY_ICON, 15, 15)
                .build();
        button.setPosition(x, y);
        button.setTooltip(Tooltip.create(label));
        event.addListener(button);
    }

    /** Plays the opening from a menu. Read-only: no world, no server, no saved state; returns to {@code from}. */
    public static void openReplay(Screen from) {
        Minecraft mc = Minecraft.getInstance();
        Loaded loaded = load(mc);
        mc.getToasts().clear();
        mc.setScreen(new CinematicScreen(CinematicScreen.Mode.REPLAY, loaded.result.definition(), loaded.missing, 0, false,
                (outcome, scene) -> {
                    if (outcome.handsOff() && mc.screen instanceof CinematicScreen) mc.setScreen(from);
                }));
    }

    // ---------------------------------------------------------------- loading

    private record Loaded(CinematicLoader.Result result, Set<ResourceLocation> missing) {}

    /** Reads and validates the cinematic from the current resources (resource packs can override it). */
    private static Loaded load(Minecraft mc) {
        ResourceManager rm = mc.getResourceManager();
        Optional<Resource> res = rm.getResource(ACT0);
        CinematicLoader.Result result;
        if (res.isEmpty()) {
            result = new CinematicLoader.Result(null, java.util.List.of("missing resource " + ACT0), java.util.List.of(), Set.of());
        } else {
            try (BufferedReader reader = res.get().openAsReader()) {
                result = CinematicLoader.parse(reader, new CinematicLoader.Checks() {
                    @Override
                    public boolean textureExists(String id) {
                        ResourceLocation rl = ResourceLocation.tryParse(id);
                        return rl != null && rm.getResource(rl).isPresent();
                    }

                    @Override
                    public boolean translationExists(String key) {
                        return I18n.exists(key);
                    }

                    @Override
                    public boolean soundExists(String id) {
                        ResourceLocation rl = ResourceLocation.tryParse(id);
                        return rl != null && mc.getSoundManager().getSoundEvent(rl) != null;
                    }
                });
            } catch (IOException e) {
                result = new CinematicLoader.Result(null, java.util.List.of("couldn't read " + ACT0 + ": " + e), java.util.List.of(), Set.of());
            }
        }
        for (String w : result.warnings()) AllClear.LOGGER.warn("Cinematic {}: {}", ACT0, w);
        if (!result.ok()) {
            for (String e : result.errors()) AllClear.LOGGER.error("Cinematic {}: {}", ACT0, e);
        }
        Set<ResourceLocation> missing = new HashSet<>();
        for (String t : result.missingTextures()) {
            ResourceLocation rl = ResourceLocation.tryParse(t);
            if (rl != null) missing.add(rl);
        }
        return new Loaded(result, missing);
    }

    // ---------------------------------------------------------------- while it plays

    /**
     * How loud the world may be, 0-1 (see SoundEngineMixin): silent from the moment the server asks for the
     * opening until it hands off, then up with the picture fade. Worked out from what is on screen, never
     * stored, so no way out of the cinematic can leave the game muted.
     */
    public static float worldSoundGain() {
        if (pending != null || Minecraft.getInstance().screen instanceof CinematicScreen) return 0F;
        long start = handoffFadeStart;
        if (start < 0) return 1F;
        float t = Math.min(1F, (Util.getMillis() - start) / (float) HANDOFF_FADE_MS);
        return t * t;
    }

    /** No game or menu music under the cinematic. */
    private static void onSelectMusic(SelectMusicEvent event) {
        if (Minecraft.getInstance().screen instanceof CinematicScreen) event.setMusic(null);
    }

    /**
     * No toasts (advancements, recipes, tutorial hints) over the story text and controls. Fancy Toasts
     * takes advancement and quest toasts before this event fires, so CinematicScreen also clears the
     * toast component every frame.
     */
    private static void onToast(ToastAddEvent event) {
        if (Minecraft.getInstance().screen instanceof CinematicScreen) event.setCanceled(true);
    }

    private static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) rm -> reloadGeneration++);
    }

    private static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(AllClear.id("act0_handoff"), (g, delta) -> renderHandoff(g));
    }

    private static void renderHandoff(GuiGraphics g) {
        if (handoffFadeStart < 0) return;
        long elapsed = Util.getMillis() - handoffFadeStart;
        if (elapsed >= HANDOFF_FADE_MS) {
            handoffFadeStart = -1;
            return;
        }
        float a = 1F - elapsed / (float) HANDOFF_FADE_MS;
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), CinematicScreen.argb(a * a, 0x000000));
    }
}

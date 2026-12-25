package com.tmac2k.allclear.client;

import com.tmac2k.allclear.AllClear;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Development only: drives the client through a script of steps and saves screenshots, so structures
 * and mobs can be checked against the storyboard without anyone at the keyboard. Off unless the JVM
 * is started with {@code -Dallclear.shots=<script file>} ({@code ./gradlew runClient -Pshots=<file>}).
 *
 * <p>Script lines (# starts a comment):
 * <pre>
 * world &lt;name&gt; &lt;seed&gt;   create a fresh creative world and join it
 * wait &lt;ticks&gt;
 * run &lt;command&gt;          run a command on the server as an operator, at the player
 * gui on|off              show or hide the HUD
 * size &lt;w&gt; &lt;h&gt;          resize the window (and so the screenshots)
 * count &lt;entity type&gt;   log how many of that entity are loaded
 * shot &lt;name&gt;            save screenshots/&lt;name&gt;.png
 * find &lt;structure&gt; [design]  locate the nearest structure, anchor to its first piece (of that design) and fly there
 * cam x y z yaw pitch     put the camera at x y z in the anchored piece's local frame
 * look x y z tx ty tz     put the camera at x y z (local), looking at tx ty tz (local)
 * lookg x dy z tx ty tz   the same, with the camera dy above the ground at (x, z)
 * Trailer (ShotCamera; docs/trailer.md):
 * move &lt;ticks&gt; x y z tx ty tz [ease]   glide from the current camera to this look (local), over game ticks
 * orbit &lt;ticks&gt; cx cy cz r h a0 a1 [ease]   circle (local) cx cy cz at radius r, h above it, from a0 to a1 degrees
 * here [dist]             take the camera's current view as the start of the next move (after tp steps: wait 2 first);
 *                         the orbit target is what the view ray hits, or [dist] blocks out
 * track &lt;ticks&gt; f u r [ease]   camera and target move together, f forward, u up, r right (blocks)
 * aim &lt;ticks&gt; f u r [ease]     the camera moves, the target stays (push-in, crane, arc)
 * circle &lt;ticks&gt; degrees [ease] orbit the target, positive = counter-clockwise from above
 * craftcam f u r          put the camera by the skiff (Sable body): f along its nose, u up, r right, looking at it
 * watch [off]             keep aiming at the skiff while the camera moves or holds
 * chase [ticks f u r ease]   fly with the skiff at the present offset, drifting by f u r over ticks; unchase stops
 * hold | release          pin the camera where it is | hand it back to the player
 * record &lt;name&gt; [fps] [slow]   start trailer/&lt;name&gt;.mp4 (default 60 fps, world 4x slower while recording)
 * stop                    finish the recording
 * (ease: inout, in, out, linear; moves don't block: follow them with a wait)
 * leave                   save and quit to the title screen (then another "world" step can follow)
 * quit
 * card, await, gomarker, usemarker, breakmarker, seekchoir, has, slow, rejoin, fly   the objective cards: see {@link ShotChecks}
 *
 * Act 0 cinematic checks:
 * key space|escape|p      press and release a key on the open screen
 * press &lt;translation key&gt; press the button on the open screen whose label uses that key
 * window &lt;w&gt; &lt;h&gt;        resize the game window (aspect ratio checks)
 * guiscale &lt;n&gt;           set the GUI scale (0 = auto)
 * replay                  open the opening-cinematic replay from the title screen
 * cinematic manual|reduced|text on|off|small|medium|large   change a cinematic setting
 * state                   log the open screen and the cinematic's scene/time
 *
 * Menu screen checks:
 * open worlds|options|multiplayer|create|title   open that menu screen
 * loadshot &lt;name&gt;         screenshot the world-generation screen during the next world step
 * </pre>
 * Local frames match {@link com.tmac2k.allclear.worldgen.Builder}: x and z from the piece origin,
 * rotated with the piece; y from the origin's height; yaw 0 faces local +z.
 *
 * While a script runs, the cinematic keeps playing when the window is not focused.
 */
public final class ShotDirector {
    private static final Deque<String> STEPS = new ArrayDeque<>();
    private static int waiting;
    private static boolean worldRequested;
    private static boolean skipCinematic;
    private static String loadShot;
    private static int loadTicks;
    private static net.minecraft.core.BlockPos anchor = net.minecraft.core.BlockPos.ZERO;
    private static net.minecraft.world.level.block.Rotation anchorRot = net.minecraft.world.level.block.Rotation.NONE;

    private ShotDirector() {}

    public static void register(IEventBus gameBus) {
        String script = System.getProperty("allclear.shots", "");
        // In the full pack (Prism) there's no JVM flag: a one-shot allclear-shots.txt in the game
        // folder runs once and is renamed, so the next normal launch isn't scripted.
        Path oneShot = Path.of("allclear-shots.txt");
        boolean fromFile = script.isBlank() && Files.isRegularFile(oneShot);
        if (fromFile) script = oneShot.toString();
        if (script.isBlank()) return;
        try {
            for (String line : Files.readAllLines(Path.of(script))) {
                line = line.strip();
                if (!line.isEmpty() && !line.startsWith("#")) STEPS.add(line);
            }
            if (fromFile) Files.move(oneShot, Path.of("allclear-shots.done"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            AllClear.LOGGER.error("Shot script {} unreadable", script, e);
            return;
        }
        AllClear.LOGGER.info("[SHOTS] {} steps from {}", STEPS.size(), script);
        ShotCamera.register(gameBus);
        ShotChecks.register(gameBus);
        com.tmac2k.allclear.client.cinematic.CinematicScreen.keepPlayingUnfocused = true;
        // Structure scripts (no cinematic steps) close the Act 0 cinematic that opens in every new world.
        skipCinematic = STEPS.stream().noneMatch(s -> s.startsWith("cinematic"));
        gameBus.addListener(ShotDirector::onTick);
        // The camera is the player, and a camera skimming a wall, or knocked into one by an attack aimed at the
        // lens, would film the block's inside-a-wall overlay: never draw it in scripted runs.
        gameBus.addListener((net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent e) -> {
            if (e.getOverlayType() == net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent.OverlayType.BLOCK) e.setCanceled(true);
        });
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        // Unattended: keep running when the window isn't focused, and close the pause menu if it opens.
        mc.options.pauseOnLostFocus = false;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (mc.screen instanceof GraphicsPicker picker) picker.onClose();   // the first-launch picker would wait for a click forever
        // With the HUD off the run is filming the world: an inventory that opened (a stray key on the unfocused window) would cover it.
        if (mc.options.hideGui && mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) mc.setScreen(null);
        // Shot worlds are new worlds, so the Act 0 cinematic would play over the captures: close it.
        if (skipCinematic && mc.screen instanceof com.tmac2k.allclear.client.cinematic.CinematicScreen cs) cs.skipForShots();
        if (mc.options.hideGui && !STEPS.isEmpty()) hideTitles();   // a biome title already showing, or one started after "gui off"
        if (waiting > 0) {
            waiting--;
            return;
        }
        if (STEPS.isEmpty()) return;
        String step = STEPS.peek();
        String[] parts = step.split(" ", 2);
        String arg = parts.length > 1 ? parts[1] : "";
        switch (parts[0]) {
            case "world" -> {
                if (!worldRequested) {
                    if (!(mc.screen instanceof TitleScreen)) return;    // wait for the title screen
                    String[] a = arg.split(" ");
                    AllClear.LOGGER.info("[SHOTS] creating world {} (seed {})", a[0], a[1]);
                    createWorld(mc, a[0] + "_" + Long.toString(System.currentTimeMillis(), 36), Long.parseLong(a[1]), a.length > 2 ? a[2] : null);
                    worldRequested = true;
                    return;
                }
                if (loadShot != null && mc.screen instanceof net.minecraft.client.gui.screens.LevelLoadingScreen && ++loadTicks > 20) {
                    String n = loadShot;
                    loadShot = null;
                    Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(),
                            msg -> AllClear.LOGGER.info("[SHOTS] shot {}: {}", n, msg.getString()));
                }
                if (mc.player == null || mc.level == null || mc.screen != null) return;   // still loading
                AllClear.LOGGER.info("[SHOTS] joined world");
            }
            case "wait" -> waiting = Integer.parseInt(arg);
            case "run" -> {
                var server = mc.getSingleplayerServer();
                if (server == null || mc.player == null) return;
                String cmd = arg;
                if (cmd.contains("tp @s") || cmd.startsWith("tp ") || cmd.contains("teleport")) ShotCamera.unpin();   // let the teleport land
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
                    if (sp != null)
                        try {
                            int r = server.getCommands().getDispatcher().execute(cmd, sp.createCommandSourceStack().withPermission(4).withSuppressedOutput());
                            AllClear.LOGGER.info("[SHOTS] result {} = {}", cmd, r);
                        } catch (Exception e) {
                            AllClear.LOGGER.info("[SHOTS] failed {}: {}", cmd, e.getMessage());
                        }
                });
                AllClear.LOGGER.info("[SHOTS] run {}", cmd);
            }
            case "quests" -> {
                // Open the FTB Quests book (optionally at a quest/chapter id), by reflection: FTB Quests
                // isn't a compile dependency, and isn't present in the dev client.
                try {
                    Class<?> cqf = Class.forName("dev.ftb.mods.ftbquests.client.ClientQuestFile");
                    if (arg.isBlank()) cqf.getMethod("openGui").invoke(null);
                    else cqf.getMethod("openBookToQuestObject", long.class).invoke(null, Long.parseUnsignedLong(arg, 16));
                    AllClear.LOGGER.info("[SHOTS] quests opened {}", arg);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    AllClear.LOGGER.info("[SHOTS] quests failed: {}", e.toString());
                }
            }
            case "close" -> mc.setScreen(null);
            case "leave" -> {
                // Save and quit to the title screen, so the next "world" step can make another world (seed sweeps).
                if (mc.level != null) {
                    mc.level.disconnect();
                    mc.disconnect(new net.minecraft.client.gui.screens.GenericMessageScreen(net.minecraft.network.chat.Component.literal("Saving")));
                }
                mc.setScreen(new TitleScreen());
                worldRequested = false;
                AllClear.LOGGER.info("[SHOTS] left the world");
            }
            case "loadshot" -> {
                loadShot = arg;
                loadTicks = 0;
            }
            case "open" -> {
                if (mc.getOverlay() != null || mc.screen == null) return;   // wait for the game to finish loading
                TitleScreen title = new TitleScreen();
                switch (arg) {
                    case "worlds" -> mc.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(title));
                    case "options" -> mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(title, mc.options));
                    case "multiplayer" -> mc.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(title));
                    case "create" -> net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, title);
                    default -> mc.setScreen(title);
                }
            }
            case "gui" -> {
                mc.options.hideGui = arg.equals("off");
                if (mc.options.hideGui) hideTitles();
            }
            case "view" -> mc.options.setCameraType(switch (arg) {   // first, back or front (third person)
                case "front" -> net.minecraft.client.CameraType.THIRD_PERSON_FRONT;
                case "back" -> net.minecraft.client.CameraType.THIRD_PERSON_BACK;
                default -> net.minecraft.client.CameraType.FIRST_PERSON;
            });
            case "size" -> {
                String[] a = arg.split(" ");
                mc.getWindow().setWindowed(Integer.parseInt(a[0]), Integer.parseInt(a[1]));
            }
            case "goto" -> {
                var server = mc.getSingleplayerServer();
                if (server == null || mc.player == null) return;
                String[] a = arg.split(" ");
                double back = a.length > 1 ? Double.parseDouble(a[1]) : 6, up = a.length > 2 ? Double.parseDouble(a[2]) : 2;
                var uuid = mc.player.getUUID();
                server.execute(() -> gotoBlock(server, uuid, a[0], back, up));
            }
            case "find", "cam", "look", "lookg" -> {
                var server = mc.getSingleplayerServer();
                if (server == null || mc.player == null) return;
                ShotCamera.unpin();
                var uuid = mc.player.getUUID();
                String kind = parts[0];
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
                    if (sp == null) return;
                    if (kind.equals("find")) findStructure(sp, arg);
                    else if (kind.equals("lookg")) {
                        // lookg x dy z tx ty tz: like look, but the camera sits dy above the ground at (x, z).
                        String[] a = arg.split(" ");
                        var w = toWorld(Double.parseDouble(a[0]), 0, Double.parseDouble(a[2]));
                        int top = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                                (int) Math.floor(w.x), (int) Math.floor(w.z));
                        a[1] = Double.toString(top - anchor.getY() + Double.parseDouble(a[1]));
                        camera(sp, true, a);
                    } else camera(sp, kind.equals("look"), arg.split(" "));
                });
            }
            case "move", "orbit" -> {
                String[] a = arg.split(" ");
                double ticks = Double.parseDouble(a[0]);
                double[] v = new double[7];
                int count = parts[0].equals("move") ? 6 : 7;
                for (int i = 1; i <= count; i++) v[i - 1] = Double.parseDouble(a[i]);
                ShotCamera.Pose from = ShotCamera.current();
                if (parts[0].equals("move")) {
                    ShotCamera.Pose to = new ShotCamera.Pose(toWorld(v[0], v[1], v[2]), toWorld(v[3], v[4], v[5]));
                    ShotCamera.Pose start = from == null ? to : from;
                    ShotCamera.move(t -> start.lerp(to, t), ticks, a.length > 7 ? a[7] : null);
                } else {
                    double cx = v[0], cy = v[1], cz = v[2], r = v[3], h = v[4], a0 = v[5], a1 = v[6];
                    ShotCamera.move(t -> {
                        double ang = Math.toRadians(a0 + (a1 - a0) * t);
                        return new ShotCamera.Pose(toWorld(cx + r * Math.sin(ang), cy + h, cz + r * Math.cos(ang)), toWorld(cx, cy, cz));
                    }, ticks, a.length > 8 ? a[8] : null);
                }
                AllClear.LOGGER.info("[SHOTS] {} {}", parts[0], arg);
            }
            case "hold" -> {
                if (ShotCamera.current() != null) ShotCamera.move(t -> ShotCamera.current(), 1, "linear");
            }
            case "release" -> ShotCamera.release();
            case "here" -> {
                if (mc.player == null) return;
                ShotCamera.Pose p = ShotCamera.fromPlayer(mc);
                if (!arg.isBlank()) {   // "here <distance>": the target that far along the view, not where the ray lands
                    var dir = p.target().subtract(p.eye()).normalize();
                    p = new ShotCamera.Pose(p.eye(), p.eye().add(dir.scale(Double.parseDouble(arg.trim()))));
                }
                ShotCamera.setCurrent(p);
                AllClear.LOGGER.info("[SHOTS] here {}", ShotCamera.current());
            }
            case "track", "aim" -> {
                String[] a = arg.split(" ");
                ShotCamera.relative(parts[0].equals("aim"), Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]),
                        Double.parseDouble(a[3]), a.length > 4 ? a[4] : null);
            }
            case "craftcam" -> {
                // craftcam f u r: the camera f blocks along the skiff's nose (local +x of the anchored piece), u up, r to its right, looking at it.
                String[] a = arg.split(" ");
                var nose = toWorld(1, 0, 0).subtract(toWorld(0, 0, 0));
                ShotCamera.Pose p = ShotCamera.craftPose(mc, nose, Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]));
                if (p == null) AllClear.LOGGER.warn("[SHOTS] craftcam: no craft");
                else {
                    ShotCamera.setCurrent(p);
                    ShotCamera.move(t -> ShotCamera.current(), 1, "linear");
                    AllClear.LOGGER.info("[SHOTS] craftcam {}", p);
                }
            }
            case "watch" -> ShotCamera.watch(!arg.trim().equals("off"));
            case "follow" -> {
                // follow <entity type id>: watch / chase / craftcam aim at the nearest one of these instead of the
                // skiff; "follow off" goes back to the skiff.
                String id = arg.trim();
                ShotCamera.follow(id.equals("off") ? null : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(
                        net.minecraft.resources.ResourceLocation.parse(id)));
                AllClear.LOGGER.info("[SHOTS] follow {}", id);
            }
            case "chase" -> {
                String[] a = arg.isBlank() ? new String[0] : arg.trim().split(" ");
                double[] v = new double[4];
                for (int i = 0; i < Math.min(4, a.length); i++) v[i] = Double.parseDouble(a[i]);
                ShotCamera.chase(mc, a.length > 0 ? v[0] : 1, v[1], v[2], v[3], a.length > 4 ? a[4] : null);
            }
            case "unchase" -> ShotCamera.unchase();
            case "circle" -> {
                String[] a = arg.split(" ");
                ShotCamera.circle(Double.parseDouble(a[0]), Double.parseDouble(a[1]), a.length > 2 ? a[2] : null);
            }
            case "record" -> {
                if (mc.player == null) return;
                String[] a = arg.split(" ");
                ShotCamera.record(a[0], a.length > 1 ? Integer.parseInt(a[1]) : 60, a.length > 2 ? Double.parseDouble(a[2]) : 4);
            }
            case "stop" -> ShotCamera.stopRecording();
            case "count" -> {
                var server = mc.getSingleplayerServer();
                if (server == null) return;
                String type = arg;
                server.execute(() -> {
                    var et = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse(type));
                    int n = 0;
                    java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
                    for (var e : server.overworld().getAllEntities()) if (e.getType() == et) {
                        n++;
                        if (e instanceof net.minecraft.world.entity.item.ItemEntity ie) kinds.merge(ie.getItem().getItem().toString(), ie.getItem().getCount(), Integer::sum);
                    }
                    if (!kinds.isEmpty()) AllClear.LOGGER.info("[SHOTS] items: {}", kinds);
                    AllClear.LOGGER.info("[SHOTS] count {} = {}", type, n);
                });
            }
            case "shot" -> {
                Screenshot.grab(mc.gameDirectory, arg + ".png", mc.getMainRenderTarget(),
                        msg -> AllClear.LOGGER.info("[SHOTS] shot {}: {}", arg, msg.getString()));
                waiting = 5;
            }
            case "tap" -> {
                // A game key pressed in the world (no screen open): "tap o" clicks whatever is bound to O.
                if (mc.screen != null) return;
                com.mojang.blaze3d.platform.InputConstants.Key k = com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard." + arg.trim());
                net.minecraft.client.KeyMapping.click(k);
                AllClear.LOGGER.info("[SHOTS] tap {}", arg);
            }
            case "key" -> {
                if (mc.screen == null) return;
                int code = switch (arg) {
                    case "space" -> org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE;
                    case "escape" -> org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
                    case "p" -> org.lwjgl.glfw.GLFW.GLFW_KEY_P;
                    case "left" -> org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT;
                    case "right" -> org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT;
                    case "backspace" -> org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE;
                    default -> org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN;
                };
                mc.screen.keyPressed(code, 0, 0);
                if (mc.screen != null) mc.screen.keyReleased(code, 0, 0);
                AllClear.LOGGER.info("[SHOTS] key {}", arg);
            }
            case "press" -> {
                if (mc.screen == null) return;
                boolean found = false;
                for (var child : java.util.List.copyOf(mc.screen.children())) {
                    if (child instanceof net.minecraft.client.gui.components.AbstractButton b && mentions(b.getMessage(), arg)) {
                        b.onPress();
                        found = true;
                        break;
                    }
                }
                AllClear.LOGGER.info("[SHOTS] press {}: {}", arg, found ? "pressed" : "no such button");
            }
            case "window" -> {
                String[] a = arg.split(" ");
                org.lwjgl.glfw.GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), Integer.parseInt(a[0]), Integer.parseInt(a[1]));
                AllClear.LOGGER.info("[SHOTS] window {}", arg);
                waiting = 10;
            }
            case "click" -> {
                // Left-click the open screen at a point given as fractions of its width and height, e.g. "click 0.95 0.5".
                if (mc.screen != null) {
                    String[] a = arg.trim().split(" ");
                    double x = mc.getWindow().getGuiScaledWidth() * Double.parseDouble(a[0]);
                    double y = mc.getWindow().getGuiScaledHeight() * Double.parseDouble(a[1]);
                    mc.screen.mouseClicked(x, y, 0);
                    if (mc.screen != null) mc.screen.mouseReleased(x, y, 0);
                }
            }
            case "scroll" -> {
                // Scroll the open screen at its centre (negative zooms the quest book out), e.g. "scroll -3".
                if (mc.screen != null) {
                    double x = mc.getWindow().getGuiScaledWidth() / 2.0, y = mc.getWindow().getGuiScaledHeight() / 2.0;
                    int n = Integer.parseInt(arg.trim());
                    for (int i = 0; i < Math.abs(n); i++) mc.screen.mouseScrolled(x, y, 0, Math.signum(n));
                }
            }
            case "guiscale" -> {
                mc.options.guiScale().set(Integer.parseInt(arg));
                mc.resizeDisplay();
            }
            case "replay" -> {
                if (!(mc.screen instanceof TitleScreen)) return;
                com.tmac2k.allclear.client.cinematic.ClientCinematics.openReplay(mc.screen);
            }
            case "cinematic" -> {
                String[] a = arg.split(" ");
                switch (a[0]) {
                    case "manual" -> com.tmac2k.allclear.client.cinematic.CinematicSettings.setManualAdvance(a[1].equals("on"));
                    case "reduced" -> com.tmac2k.allclear.client.cinematic.CinematicSettings.setReducedMotion(a[1].equals("on"));
                    case "text" -> com.tmac2k.allclear.client.cinematic.CinematicSettings.setTextSize(
                            com.tmac2k.allclear.client.cinematic.CinematicSettings.TextSize.valueOf(a[1].toUpperCase(java.util.Locale.ROOT)));
                    default -> AllClear.LOGGER.warn("[SHOTS] unknown cinematic setting {}", a[0]);
                }
            }
            case "toast" -> {
                // An advancement toast, the same kind the server sends (Fancy Toasts intercepts these).
                var holder = net.minecraft.advancements.Advancement.Builder.advancement()
                        .display(net.minecraft.world.item.Items.COMPASS, net.minecraft.network.chat.Component.literal("Shot toast " + arg),
                                net.minecraft.network.chat.Component.literal("Test"), null,
                                net.minecraft.advancements.AdvancementType.TASK, true, false, false)
                        .build(AllClear.id("shot_toast_" + arg));
                mc.getToasts().addToast(new net.minecraft.client.gui.components.toasts.AdvancementToast(holder));
                AllClear.LOGGER.info("[SHOTS] toast {}", arg);
            }
            case "fps" -> AllClear.LOGGER.info("[SHOTS] fps {} ({})", mc.getFps(), arg);   // the frame rate, labelled
            // The sound channels in use, as F3 shows them: static/max + streaming/max (8 streams for the whole game).
            case "sounds" -> AllClear.LOGGER.info("[SHOTS] sounds {} world gain {} ({})", mc.getSoundManager().getDebugString(),
                    com.tmac2k.allclear.client.cinematic.ClientCinematics.worldSoundGain(), arg);
            case "state" -> AllClear.LOGGER.info("[SHOTS] state: screen={} window={}x{} gui={}x{} {}",
                    mc.screen == null ? "none" : mc.screen.getClass().getSimpleName(),
                    mc.getWindow().getWidth(), mc.getWindow().getHeight(),
                    mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(),
                    mc.screen instanceof com.tmac2k.allclear.client.cinematic.CinematicScreen cs ? cs.debugState() : "");
            case "quit" -> {
                ShotCamera.stopRecording();
                STEPS.clear();
                AllClear.LOGGER.info("[SHOTS] done");
                mc.stop();
                return;
            }
            default -> {
                Boolean checked = ShotChecks.step(mc, parts[0], arg);
                if (checked == null) AllClear.LOGGER.warn("[SHOTS] unknown step {}", step);
                else if (!checked) return;
            }
        }
        STEPS.poll();
    }


    /** Traveler's Titles draws biome names even with the HUD hidden: switch its titles off while a script runs. */
    private static void hideTitles() {
        try {
            Class<?> tt = Class.forName("com.yungnickyoung.minecraft.travelerstitles.TravelersTitlesCommon");
            Object config = tt.getField("CONFIG").get(null);
            for (String part : new String[] {"biomes", "dimensions", "waystones"}) {
                Object o = config.getClass().getField(part).get(config);
                o.getClass().getField("enabled").setBoolean(o, false);
            }
            // The renderers copy the flag when built, and one may already be on screen: switch them off and clear them.
            Object manager = tt.getField("titleManager").get(null);
            if (manager == null) return;
            for (String part : new String[] {"biomeTitleRenderer", "dimensionTitleRenderer"}) {
                Object r = manager.getClass().getField(part).get(manager);
                r.getClass().getField("enabled").setBoolean(r, false);
                r.getClass().getField("titleTimer").setInt(r, 0);
                r.getClass().getField("displayedTitle").set(r, null);
                r.getClass().getField("displayedSubTitle").set(r, null);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // not in this pack
        }
    }

    /** Runs a command on the integrated server as an operator at the player, without chat output. */
    static void serverCommand(String cmd) {
        Minecraft mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        var uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
            if (sp == null) return;
            server.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4).withSuppressedOutput(), cmd);
        });
    }

    private static boolean mentions(net.minecraft.network.chat.Component c, String key) {
        if (c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc) {
            if (tc.getKey().equals(key)) return true;
            for (Object o : tc.getArgs()) if (o instanceof net.minecraft.network.chat.Component arg && mentions(arg, key)) return true;
        }
        for (var sib : c.getSiblings()) if (mentions(sib, key)) return true;
        return false;
    }

    /** Finds the nearest block of a type within 80 blocks and puts the player {@code back} away, looking at it. */
    private static void gotoBlock(net.minecraft.server.MinecraftServer server, java.util.UUID uuid, String id, double back, double up) {
        ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
        if (sp == null) return;
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(id));
        var level = sp.serverLevel();
        net.minecraft.core.BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(sp.blockPosition().offset(-80, -60, -80), sp.blockPosition().offset(80, 60, 80))) {
            if (!level.getBlockState(p).is(block)) continue;
            double d = p.distSqr(sp.blockPosition());
            if (d < bestD) { bestD = d; best = p.immutable(); }
        }
        if (best == null) { AllClear.LOGGER.info("[SHOTS] goto: no {} found", id); return; }
        // Step back toward the open side: the horizontal direction with the most air.
        net.minecraft.core.Direction open = net.minecraft.core.Direction.NORTH;
        int most = -1;
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            int air = 0;
            for (int i = 1; i <= (int) back; i++) if (level.getBlockState(best.relative(d, i).above((int) up)).isAir()) air++;
            if (air > most) { most = air; open = d; }
        }
        var eye = net.minecraft.world.phys.Vec3.atCenterOf(best);
        var at = eye.add(open.getStepX() * back, up, open.getStepZ() * back);
        sp.teleportTo(level, at.x, at.y, at.z, 0, 0);
        sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, eye);
        AllClear.LOGGER.info("[SHOTS] goto {} at {}", id, best);
    }

    /** Locates the nearest {@code id} structure, anchors to its first {@code BuildPiece} and flies above it. */
    private static void findStructure(ServerPlayer sp, String arg) {
        String[] a = arg.split(" ");
        String id = a[0], design = a.length > 1 ? a[1] : null;
        var level = sp.serverLevel();
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                net.minecraft.resources.ResourceLocation.parse(id));
        var holder = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getHolder(key);
        if (holder.isEmpty()) { AllClear.LOGGER.info("[SHOTS] find: no structure {}", id); return; }
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                net.minecraft.core.HolderSet.direct(holder.get()), sp.blockPosition(), 100, false);
        if (found == null) { AllClear.LOGGER.info("[SHOTS] find: {} not found", id); return; }
        var pos = found.getFirst();
        var chunk = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS);
        var start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(pos), holder.get().value(), chunk);
        var bp = start == null ? null : start.getPieces().stream()
                .filter(p -> p instanceof com.tmac2k.allclear.worldgen.BuildPiece b2 && (design == null || b2.design().equals(design)))
                .map(p -> (com.tmac2k.allclear.worldgen.BuildPiece) p).findFirst().orElse(null);
        if (bp != null) {
            anchor = bp.origin();
            anchorRot = bp.rot();
        } else {
            anchor = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, pos);
            anchorRot = net.minecraft.world.level.block.Rotation.NONE;
        }
        sp.teleportTo(level, anchor.getX() + 0.5, anchor.getY() + 40, anchor.getZ() + 0.5, 0, 90);
        AllClear.LOGGER.info("[SHOTS] find {} anchor {} rot {}", id, anchor, anchorRot);
    }

    /** {@code cam x y z yaw pitch} or {@code look x y z tx ty tz}, all in the anchored piece's local frame. */
    private static void camera(ServerPlayer sp, boolean look, String[] a) {
        double[] v = new double[a.length];
        for (int i = 0; i < a.length; i++) v[i] = Double.parseDouble(a[i]);
        var at = toWorld(v[0], v[1], v[2]);
        float yaw, pitch;
        if (look) {
            var t = toWorld(v[3], v[4], v[5]);
            double dx = t.x - at.x, dy = t.y - at.y, dz = t.z - at.z;
            yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        } else {
            yaw = (float) v[3] + 90F * anchorRot.ordinal();
            pitch = (float) v[4];
        }
        // teleportTo puts the feet at y; lower it by the eye height so the camera sits where asked.
        sp.teleportTo(sp.serverLevel(), at.x, at.y - sp.getEyeHeight(), at.z, yaw, pitch);
        if (look) ShotCamera.setCurrent(new ShotCamera.Pose(at, toWorld(v[3], v[4], v[5])));
        AllClear.LOGGER.info("[SHOTS] cam {} {} {} yaw {} pitch {}", at.x, at.y, at.z, yaw, pitch);
    }

    private static net.minecraft.world.phys.Vec3 toWorld(double x, double y, double z) {
        double rx = x, rz = z;
        switch (anchorRot) {
            case CLOCKWISE_90 -> { rx = -z; rz = x; }
            case CLOCKWISE_180 -> { rx = -x; rz = -z; }
            case COUNTERCLOCKWISE_90 -> { rx = z; rz = -x; }
            default -> {}
        }
        return new net.minecraft.world.phys.Vec3(anchor.getX() + 0.5 + rx, anchor.getY() + y, anchor.getZ() + 0.5 + rz);
    }

    /** A fresh creative world; with a biome id, a single-biome overworld of it (the trailer's mesa flight: "world name seed minecraft:eroded_badlands"). */
    private static void createWorld(Minecraft mc, String name, long seed, String biome) {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        ShotChecks.madeWorld(name);
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(seed, true, false),
                regs -> {
                    var dims = WorldPresets.createNormalWorldDimensions(regs);
                    if (biome == null) return dims;
                    var b = regs.lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).getOrThrow(net.minecraft.resources.ResourceKey.create(
                            net.minecraft.core.registries.Registries.BIOME, net.minecraft.resources.ResourceLocation.parse(biome)));
                    var noise = regs.lookupOrThrow(net.minecraft.core.registries.Registries.NOISE_SETTINGS)
                            .getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD);
                    return dims.replaceOverworldGenerator(regs, new net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator(
                            new net.minecraft.world.level.biome.FixedBiomeSource(b), noise));
                }, mc.screen);
    }
}

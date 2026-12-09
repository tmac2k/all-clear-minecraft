package com.tmac2k.allclear.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.world.AllClearState;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * E S1: the black box, a local playtest recorder. One .jsonl file per server start in
 * {@code <game dir>/allclear-blackbox/<world>/}; one JSON object a line (story events, chapters, objectives, deaths,
 * the perimeter, reports, endings, stuck spells, performance, notes). Nothing leaves the computer, nothing is ever
 * rewritten. Writes go through a queue to one daemon thread, flushed every 30 s and at shutdown: the server thread
 * never touches the disk. If the folder can't be written, it warns once and turns itself off for the session.
 *
 * <p>Active time: a player is idle after 5 minutes with no movement over 2 blocks and no interaction. Idle time
 * stops the stuck clock.
 */
public final class BlackBox {
    private BlackBox() {}

    public static final long IDLE_MS = 5 * 60_000L;
    static final DateTimeFormatter FILE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm"), TIME = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    /** Tests: a folder instead of the game dir, and a clock. */
    @Nullable public static Path rootOverride;
    public static LongSupplier clock = System::currentTimeMillis;

    private static final ConcurrentLinkedQueue<String> PENDING = new ConcurrentLinkedQueue<>();
    private static final Map<UUID, Clock> CLOCKS = new HashMap<>();
    private static final Map<String, String> ANON = new HashMap<>();
    @Nullable private static Path file;
    @Nullable private static ScheduledExecutorService writer;
    private static boolean on;
    private static String version = "?";

    /** A player's clocks: where they last moved from, when they were last active, active time, time since progress. */
    static final class Clock {
        BlockPos anchor;
        long lastActive, lastSeen, activeMs, sinceProgress, joinedActive;
        int stuck;
        String obj = "";
    }

    public static void register(IEventBus bus) {
        StoryRecord.listen(BlackBox::on);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> start(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> stop(e.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) onJoin(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) onLeave(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> active(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.LeftClickBlock e) -> active(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> active(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> perf(e.getServer()));
    }

    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("allclear_blackbox")
                .executes(c -> summary(c.getSource()))
                .then(Commands.literal("on").requires(s -> s.hasPermission(2)).executes(c -> toggle(c.getSource(), true)))
                .then(Commands.literal("off").requires(s -> s.hasPermission(2)).executes(c -> toggle(c.getSource(), false))));
        dispatcher.register(Commands.literal("allclear_note")
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(c -> {
                    String text = StringArgumentType.getString(c, "text");
                    ServerPlayer p = c.getSource().getPlayer();
                    StoryRecord.emit(c.getSource().getServer(), "note", p, "text", text.length() > 500 ? text.substring(0, 500) : text);
                    c.getSource().sendSuccess(() -> Component.translatable(on ? "command.allclear.blackbox.noted" : "command.allclear.blackbox.off_note")
                            .withStyle(ChatFormatting.GRAY), false);
                    return on ? 1 : 0;
                })));
    }

    // ---------------------------------------------------------------- the file

    public static boolean isOn() {
        return on;
    }

    /** The world's folder for logs. */
    public static Path folder(MinecraftServer server) {
        Path root = rootOverride != null ? rootOverride : FMLPaths.GAMEDIR.get().resolve("allclear-blackbox");
        Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        String name = world.getFileName() == null || world.getFileName().toString().equals(".") ? world.getParent().getFileName().toString() : world.getFileName().toString();
        return root.resolve(name.replaceAll("[^A-Za-z0-9 _.()-]", "_"));
    }

    public static void start(MinecraftServer server) {
        if (on || !BlackBoxConfig.get(BlackBoxConfig.ENABLED, true)) return;
        version = net.neoforged.fml.ModList.get().getModContainerById(AllClear.MODID).map(m -> m.getModInfo().getVersion().toString()).orElse("?");
        Path dir = folder(server);
        try {
            Files.createDirectories(dir);
            String base = LocalDateTime.now().format(FILE);
            Path f = dir.resolve(base + ".jsonl");
            for (int i = 2; Files.exists(f); i++) f = dir.resolve(base + "_" + i + ".jsonl");
            file = f;
        } catch (IOException e) {
            AllClear.LOGGER.warn("[BLACKBOX] can't write {}: {}; off for this session", dir, e.toString());
            return;
        }
        loadAnon(dir);
        on = true;
        writer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "allclear-blackbox");
            t.setDaemon(true);
            return t;
        });
        writer.scheduleWithFixedDelay(BlackBox::flushNow, 30, 30, TimeUnit.SECONDS);
        StoryRecord.emit(server, "session", null, "what", "start", "mods", net.neoforged.fml.ModList.get().size(),
                "heapMaxMb", Runtime.getRuntime().maxMemory() / (1024 * 1024));
    }

    public static void stop(MinecraftServer server) {
        if (!on) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) onLeave(p);
        StoryRecord.emit(server, "session", null, "what", "stop");
        on = false;
        if (writer != null) writer.shutdown();
        writer = null;
        flushNow();
        CLOCKS.clear();
    }

    /** Writes what's queued. Called on the writer thread, at shutdown, and by the tests. */
    public static synchronized void flushNow() {
        Path f = file;
        if (f == null || PENDING.isEmpty()) return;
        StringBuilder out = new StringBuilder();
        for (String line; (line = PENDING.poll()) != null; ) out.append(line).append('\n');
        try {
            Files.writeString(f, out, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            AllClear.LOGGER.warn("[BLACKBOX] can't write {}: {}; off for this session", f, e.toString());
            on = false;
        }
    }

    /** The current file (tests). */
    @Nullable
    public static Path file() {
        return file;
    }

    // ---------------------------------------------------------------- lines

    static void on(MinecraftServer server, String type, @Nullable ServerPlayer player, Map<String, Object> fields) {
        if (!on) return;
        JsonObject o = new JsonObject();
        o.addProperty("t", LocalDateTime.now().withNano(0).format(TIME));
        o.addProperty("v", version);
        long gt = server.overworld().getGameTime();
        o.addProperty("gt", gt);
        o.addProperty("day", server.overworld().getDayTime() / 24000L);
        o.addProperty("type", type);
        if (player != null) {
            o.addProperty("p", name(player));
            o.addProperty("ch", AllClearState.get(server).getChapter());
        }
        for (var e : fields.entrySet()) o.add(e.getKey(), json(e.getValue()));
        PENDING.add(o.toString());
        if (player != null && (type.equals("story") || type.equals("objective"))) {
            Clock c = CLOCKS.get(player.getUUID());
            if (c != null) c.sinceProgress = 0;
        }
    }

    static JsonElement json(Object v) {
        if (v == null) return com.google.gson.JsonNull.INSTANCE;
        if (v instanceof Number n) return new com.google.gson.JsonPrimitive(n);
        if (v instanceof Boolean b) return new com.google.gson.JsonPrimitive(b);
        if (v instanceof BlockPos p) {
            JsonArray a = new JsonArray();
            a.add(p.getX());
            a.add(p.getY());
            a.add(p.getZ());
            return a;
        }
        return new com.google.gson.JsonPrimitive(String.valueOf(v));
    }

    static String name(ServerPlayer p) {
        String real = p.getGameProfile().getName();
        if (!BlackBoxConfig.get(BlackBoxConfig.ANONYMISE, false)) return real;
        synchronized (ANON) {
            String id = ANON.computeIfAbsent(p.getStringUUID(), k -> "P" + (ANON.size() + 1));
            saveAnon();
            return id;
        }
    }

    private static void loadAnon(Path dir) {
        ANON.clear();
        Path f = dir.resolve("anonymise.txt");
        try {
            if (Files.exists(f)) for (String line : Files.readAllLines(f)) {
                String[] kv = line.split("=", 2);
                if (kv.length == 2) ANON.put(kv[0], kv[1]);
            }
        } catch (IOException ignored) {}
    }

    private static void saveAnon() {
        Path f = file;
        if (f == null) return;
        StringBuilder s = new StringBuilder();
        ANON.forEach((k, v) -> s.append(k).append('=').append(v).append('\n'));
        try {
            Files.writeString(f.getParent().resolve("anonymise.txt"), s, StandardCharsets.UTF_8);
        } catch (IOException ignored) {}
    }

    // ---------------------------------------------------------------- players and clocks

    static void onJoin(ServerPlayer p) {
        if (!on) return;
        Clock c = clockOf(p, clock.getAsLong());
        c.joinedActive = c.activeMs;
        StoryRecord.emit(p, "join");
        var data = p.getPersistentData();
        if (!data.getBoolean("allclear_blackbox_told")) {
            data.putBoolean("allclear_blackbox_told", true);
            p.sendSystemMessage(Component.translatable("message.allclear.blackbox.first_join").withStyle(ChatFormatting.GRAY));
        }
    }

    static void onLeave(ServerPlayer p) {
        Clock c = CLOCKS.remove(p.getUUID());
        if (!on) return;
        StoryRecord.emit(p, "leave", "active", c == null ? 0 : (c.activeMs - c.joinedActive) / 60_000L);
    }

    static Clock clockOf(ServerPlayer p, long now) {
        return CLOCKS.computeIfAbsent(p.getUUID(), k -> {
            Clock c = new Clock();
            c.anchor = p.blockPosition();
            c.lastActive = now;
            c.lastSeen = now;
            return c;
        });
    }

    static void active(net.minecraft.world.entity.player.Player player) {
        if (on && player instanceof ServerPlayer p) clockOf(p, clock.getAsLong()).lastActive = clock.getAsLong();
    }

    /** Once a second from the player tick: the objective, and the idle and stuck clocks. Public for the tests. */
    public static void secondTick(ServerPlayer p, long now) {
        if (!on) return;
        Clock c = clockOf(p, now);
        long dt = Math.min(5_000L, Math.max(0L, now - c.lastSeen));
        c.lastSeen = now;
        if (!p.blockPosition().closerThan(c.anchor, 2.0)) {
            c.anchor = p.blockPosition();
            c.lastActive = now;
        }
        String obj = Guidance.current(p).id();
        if (!obj.equals(c.obj)) {
            String from = c.obj;
            c.obj = obj;
            if (!from.isEmpty() || !obj.isEmpty()) StoryRecord.emit(p, "objective", "obj", obj, "from", from);
        }
        if (now - c.lastActive >= IDLE_MS) return;   // idle: the clocks stop
        c.activeMs += dt;
        c.sinceProgress += dt;
        if (c.sinceProgress >= BlackBoxConfig.get(BlackBoxConfig.STUCK_MINUTES, 25) * 60_000L) {
            c.sinceProgress = 0;
            StoryRecord.emit(p, "stuck", "obj", obj, "pos", p.blockPosition(), "n", ++c.stuck);
        }
    }

    private static void perf(MinecraftServer server) {
        if (!on || server.getTickCount() % (BlackBoxConfig.get(BlackBoxConfig.PERF_MINUTES, 5) * 1200) != 0) return;
        int chunks = 0, entities = 0;
        for (var level : server.getAllLevels()) {
            chunks += level.getChunkSource().getLoadedChunksCount();
            for (var ignored : level.getAllEntities()) entities++;
        }
        StoryRecord.emit(server, "perf", null, "mspt", Math.round(server.getAverageTickTimeNanos() / 1e5) / 10.0,
                "players", server.getPlayerCount(), "chunks", chunks, "entities", entities);
    }

    /** A death: what killed them, where, and what they were meant to be doing. */
    public static void death(ServerPlayer p, net.minecraft.world.damagesource.DamageSource source) {
        if (!on) return;
        var level = p.serverLevel();
        long t = level.getDayTime() % 24000L;
        StoryRecord.emit(p, "death",
                "cause", source.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("?"),
                "killer", source.getEntity() == null ? null : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(source.getEntity().getType()).toString(),
                "dim", level.dimension().location().toString(), "pos", p.blockPosition(), "obj", Guidance.current(p).id(),
                "night", t >= 13000 && t <= 23000, "hunt", com.tmac2k.allclear.world.HuntNight.isActive(level));
    }

    // ---------------------------------------------------------------- the summary

    private static int toggle(CommandSourceStack src, boolean want) {
        BlackBoxConfig.ENABLED.set(want);
        if (want) start(src.getServer());
        else stop(src.getServer());
        src.sendSuccess(() -> Component.translatable(want ? "command.allclear.blackbox.now_on" : "command.allclear.blackbox.now_off"), true);
        return 1;
    }

    /** One fold of every file for this world. */
    public record Summary(int sessions, long activeMinutes, Map<Integer, long[]> chapters, Map<Integer, List<String>> stuck,
                          Map<String, Integer> causes, String ending) {}

    /** Folds .jsonl lines (damaged ones skipped). Per chapter: {world ticks, deaths, stuck}. Public for the tests. */
    public static Summary fold(List<String> lines) {
        int sessions = 0;
        long active = 0;
        Map<Integer, long[]> chapters = new java.util.TreeMap<>();
        Map<Integer, List<String>> stuck = new java.util.TreeMap<>();
        Map<String, Integer> causes = new java.util.TreeMap<>();
        String ending = "";
        long lastGt = -1;
        int chapter = 1;
        for (String line : lines) {
            JsonObject o;
            try {
                o = JsonParser.parseString(line).getAsJsonObject();
            } catch (RuntimeException e) {
                continue;
            }
            String type = o.has("type") ? o.get("type").getAsString() : "";
            long gt = o.has("gt") ? o.get("gt").getAsLong() : lastGt;
            if (o.has("ch") && !type.equals("chapter")) chapter = o.get("ch").getAsInt();
            if (lastGt >= 0 && gt >= lastGt && !(type.equals("session") && o.has("what") && o.get("what").getAsString().equals("start")))
                chapters.computeIfAbsent(chapter, k -> new long[3])[0] += gt - lastGt;
            lastGt = gt;
            switch (type) {
                case "session" -> { if (o.has("what") && o.get("what").getAsString().equals("start")) sessions++; }
                case "leave" -> active += o.has("active") ? o.get("active").getAsLong() : 0;
                case "chapter" -> chapter = o.has("to") ? o.get("to").getAsInt() : chapter;
                case "death" -> {
                    chapters.computeIfAbsent(chapter, k -> new long[3])[1]++;
                    String cause = o.has("cause") && !o.get("cause").isJsonNull() ? o.get("cause").getAsString().replace("minecraft:", "") : "?";
                    causes.merge(cause, 1, Integer::sum);
                }
                case "stuck" -> {
                    chapters.computeIfAbsent(chapter, k -> new long[3])[2]++;
                    stuck.computeIfAbsent(chapter, k -> new ArrayList<>()).add(o.has("obj") ? o.get("obj").getAsString() : "?");
                }
                case "ending" -> ending = o.has("ending") ? o.get("ending").getAsString() : ending;
                default -> {}
            }
        }
        return new Summary(sessions, active, chapters, stuck, causes, ending);
    }

    static int summary(CommandSourceStack src) {
        MinecraftServer server = src.getServer();
        Path dir = folder(server);
        flushNow();
        List<String> lines = new ArrayList<>();
        try (var files = Files.exists(dir) ? Files.list(dir) : java.util.stream.Stream.<Path>empty()) {
            for (Path f : files.filter(f -> f.toString().endsWith(".jsonl")).sorted().toList()) lines.addAll(Files.readAllLines(f, StandardCharsets.UTF_8));
        } catch (IOException e) {
            src.sendFailure(Component.literal(e.toString()));
            return 0;
        }
        Summary s = fold(lines);
        boolean owner = src.hasPermission(2) || src.getPlayer() != null && server.isSingleplayerOwner(src.getPlayer().getGameProfile());
        Component folder = Component.literal(dir.getParent().getFileName() + "/" + dir.getFileName() + "/");
        if (owner) folder = folder.copy().withStyle(Style.EMPTY.withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, dir.toString())));
        Component head = Component.translatable("command.allclear.blackbox.head", Component.translatable(on ? "options.on" : "options.off"),
                s.sessions(), s.activeMinutes() / 60, s.activeMinutes() % 60, folder);
        src.sendSuccess(() -> head, false);
        src.sendSuccess(() -> Component.translatable("command.allclear.blackbox.columns").withStyle(ChatFormatting.GRAY), false);
        for (var e : s.chapters().entrySet()) {
            long minutes = e.getValue()[0] / 1200;
            List<String> st = s.stuck().getOrDefault(e.getKey(), List.of());
            String row = String.format("%-3d %-24s %d:%02d    %-6d  %d%s", e.getKey(),
                    Component.translatable("chapter.allclear." + e.getKey()).getString(), minutes / 60, minutes % 60,
                    e.getValue()[1], e.getValue()[2], st.isEmpty() ? "" : "   (" + String.join(", ", st) + ")");
            src.sendSuccess(() -> Component.literal(row), false);
        }
        StringBuilder deaths = new StringBuilder();
        s.causes().forEach((k, v) -> deaths.append(deaths.isEmpty() ? "" : ", ").append(k).append(' ').append(v));
        src.sendSuccess(() -> Component.translatable("command.allclear.blackbox.foot", deaths.isEmpty() ? "-" : deaths.toString(),
                s.ending().isEmpty() ? Component.translatable("command.allclear.blackbox.no_ending") : Component.literal(s.ending())), false);
        return 1;
    }
}

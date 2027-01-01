package com.tmac2k.allclear.story;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.world.AllClearState;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/**
 * Keeps the quest book level with the story. Some required quests are a page to read and tick, and nothing in the
 * world waits for the tick: a player who missed one could finish a whole chapter with every later quest held open
 * behind it, and the reward that opens the next chapter never came. So a story event ticks the pages behind it, and
 * the first report, which nobody can send without having done the chapter, settles all of Line of Sight.
 *
 * <p>The lists are {@code landing/behind.json}, written with the book by the quest builder. They name tasks, not
 * quests: FTB Quests only lets a finished quest open the ones after it when it was finished through its tasks.
 */
public final class QuestBook {
    private QuestBook() {}

    /** Events that can only be earned with their chapter done: every required quest up to them is settled. */
    static final Set<String> SETTLES = Set.of("report_sent");
    /**
     * The Armistice (the Wither) is a fight, so it is never ticked for a player who hasn't won it. Its place in the
     * lists is taken by {@code ch6.armistice_passed}, which opens the relay's page just as well.
     */
    static final String LINE_OF_SIGHT = "1F5401F75CE2EB00", ARMISTICE_QUEST = "644CCC4E29F916A3", ARMISTICE_TASK = "3C4F221C9340A368", PASSED_TASK = "0AF5DBA9597AEB99";
    /** Signed, and the tasks of CRADLE-01's four required quests. */
    static final String SIGNED_QUEST = "29C6705D23310BD1";
    static final Set<String> LAB_TASKS = Set.of("3C10EB669A240378", "3C10EC669A24052B", "1C913524B1734066", "4B3963A1A42A27B0", "2C879E3C6E679D2A");
    /** Per player: the tasks already ticked for them. */
    static final String TICKED = "BookTicked";

    /** What stands behind an event in the book; {@code chapter} is the part it belongs to. */
    public record Behind(int chapter, List<String> pages, List<String> all) {}

    private static Map<String, Behind> behind;

    public static synchronized Map<String, Behind> table() {
        if (behind != null) return behind;
        Map<String, Behind> out = new LinkedHashMap<>();
        try (var in = QuestBook.class.getResourceAsStream("/data/allclear/landing/behind.json")) {
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var e : o.entrySet()) {
                JsonObject b = e.getValue().getAsJsonObject();
                out.put(e.getKey(), new Behind(b.get("chapter").getAsInt(), strings(b, "pages"), strings(b, "all")));
            }
        } catch (Exception e) {
            AllClear.LOGGER.warn("[STORY] what stands behind each event is unreadable", e);
        }
        return behind = out;
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        for (var e : o.getAsJsonArray(key)) out.add(e.getAsString());
        return out;
    }

    /** The tasks an event settles now: none while the world is still short of the event's own chapter (a place visited early). */
    public static List<String> due(ServerPlayer p, String event) {
        Behind b = table().get(event);
        if (b == null || AllClearState.get(p.server).getChapter() < b.chapter()) return List.of();
        if (!SETTLES.contains(event)) return b.pages();   // pages only: the Armistice is never one
        // The chapters before it too: a world started part way (a playtest) never had their item quests done.
        List<String> all = new ArrayList<>();
        for (int ch = 0; ch < b.chapter(); ch++) all.addAll(LandingPoint.list(ch, "tasks"));
        all.addAll(b.all());
        return honest(p, all);
    }

    /** The list with the Armistice left open for a player who hasn't destroyed it. */
    private static List<String> honest(ServerPlayer p, List<String> all) {
        // A save already past Signed when CRADLE-01 joined the main line: nothing waits for the lab, so it stays there to be found.
        boolean before = !Story.has(p, "cradle_reactor") && ModList.get().isLoaded("ftbquests") && complete(p, SIGNED_QUEST);
        List<String> tasks = before ? all.stream().filter(t -> !LAB_TASKS.contains(t)).toList() : all;
        if (Story.has(p, "armistice_down")) return List.copyOf(tasks);
        return tasks.stream().map(t -> t.equals(ARMISTICE_TASK) ? PASSED_TASK : t).toList();
    }

    /** From {@link Story#award}. */
    static void passed(ServerPlayer p, String event) {
        if (event.equals("relay_online") || event.equals("report_sent")) passArmistice(p);
        complete(p, due(p, event));
    }

    /** Everything the player's events have already settled: for saves from before this was done. */
    public static void catchUp(ServerPlayer p) {
        reopenArmistice(p);
        reopenChapter(p);
        passArmistice(p);
        Set<String> tasks = new LinkedHashSet<>();
        for (String event : table().keySet()) if (Story.has(p, event)) tasks.addAll(due(p, event));
        complete(p, List.copyOf(tasks));
    }

    /** The relay is online and the Armistice still stands: the book goes on without it. */
    private static void passArmistice(ServerPlayer p) {
        if (Story.has(p, "armistice_down") || !Story.has(p, "relay_online") && !Story.has(p, "report_sent")) return;
        Story.award(p, "armistice_passed");
    }

    /** 0.3.1 ticked the Armistice for worlds already past the relay. Where nobody fought it, it is opened again. */
    private static void reopenArmistice(ServerPlayer p) {
        CompoundTag ticked = StoryEvents.data(p).getCompound(TICKED);
        if (!ticked.getBoolean(ARMISTICE_TASK) || Story.has(p, "armistice_down") || !ModList.get().isLoaded("ftbquests")) return;
        ticked.remove(ARMISTICE_TASK);
        StoryEvents.data(p).put(TICKED, ticked);
        // The quests after it stay done: FTB Quests resets only what it is told to.
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withSuppressedOutput().withPermission(4),
                "ftbquests change_progress @s reset " + ARMISTICE_QUEST);
        AllClear.LOGGER.info("[STORY] the Armistice was ticked but never fought: opened again for {}", p.getGameProfile().getName());
    }

    /** A chapter keeps its own done mark when one of its quests is opened again, so its title stayed green. */
    private static void reopenChapter(ServerPlayer p) {
        if (!ModList.get().isLoaded("ftbquests") || Story.has(p, "armistice_down") || complete(p, ARMISTICE_QUEST) || !complete(p, LINE_OF_SIGHT)) return;
        try {
            Object data = teamData(p);
            data.getClass().getMethod("setCompleted", long.class, java.util.Date.class).invoke(data, Long.parseUnsignedLong(LINE_OF_SIGHT, 16), null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            AllClear.LOGGER.warn("[STORY] Line of Sight could not be marked unfinished", e);
        }
    }

    /** Every required quest of the event's own chapter up to it, for a playtest that starts there. */
    static void behind(ServerPlayer p, String event) {
        Behind b = table().get(event);
        if (b != null) complete(p, honest(p, b.all()));
    }

    // ---------------------------------------------------------------- what is still open

    /** A required quest behind a chapter's last page. */
    public record Page(String id, String title) {}

    private static Map<String, List<Page>> open;

    /** For each card that waits on the book: every required quest behind the page that ends it, in play order. */
    public static synchronized Map<String, List<Page>> pages() {
        if (open != null) return open;
        Map<String, List<Page>> out = new LinkedHashMap<>();
        try (var in = QuestBook.class.getResourceAsStream("/data/allclear/landing/open.json")) {
            for (var e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
                List<Page> list = new ArrayList<>();
                for (var q : e.getValue().getAsJsonArray()) list.add(new Page(q.getAsJsonObject().get("id").getAsString(), q.getAsJsonObject().get("title").getAsString()));
                out.put(e.getKey(), List.copyOf(list));
            }
        } catch (Exception e) {
            AllClear.LOGGER.warn("[STORY] the quests behind each chapter's end are unreadable", e);
        }
        return open = out;
    }

    /** The titles of the first few quests still open behind a card's page. None without FTB Quests. */
    static List<String> stillOpen(ServerPlayer p, String card, int most) {
        List<String> out = new ArrayList<>();
        if (!ModList.get().isLoaded("ftbquests")) return out;
        for (Page q : pages().getOrDefault(card, List.of())) {
            if (out.size() >= most) break;
            if (q.id().equals(ARMISTICE_QUEST) && Story.has(p, "armistice_passed")) continue;   // open, but nothing waits on it
            if (!complete(p, q.id())) out.add(q.title());
        }
        return out;
    }

    /** A listed quest's title, "" if no card waits on it. */
    public static String title(String id) {
        for (List<Page> l : pages().values()) for (Page q : l) if (q.id().equals(id)) return q.title();
        return "";
    }

    private static boolean unreadable;

    private static Object teamData(ServerPlayer p) throws ReflectiveOperationException {
        Object file = Class.forName("dev.ftb.mods.ftbquests.quest.ServerQuestFile").getField("INSTANCE").get(null);
        return file.getClass().getMethod("getOrCreateTeamData", net.minecraft.world.entity.Entity.class).invoke(file, p);
    }

    /** Whether the player's book has a quest or chapter done, asked of FTB Quests by reflection (it is not compiled against). True if it can't say. */
    static boolean complete(ServerPlayer p, String id) {
        if (unreadable) return true;
        try {
            Object file = Class.forName("dev.ftb.mods.ftbquests.quest.ServerQuestFile").getField("INSTANCE").get(null);
            if (file == null) return true;
            Object quest = file.getClass().getMethod("get", long.class).invoke(file, Long.parseUnsignedLong(id, 16));
            if (quest == null) return true;
            Object data = teamData(p);
            return (boolean) data.getClass().getMethod("isCompleted", Class.forName("dev.ftb.mods.ftbquests.quest.QuestObject")).invoke(data, quest);
        } catch (ReflectiveOperationException | RuntimeException e) {
            unreadable = true;
            AllClear.LOGGER.warn("[STORY] FTB Quests could not be asked what is open: the card names no quests", e);
            return true;
        }
    }

    /** Completes tasks in the book, each once for a player. */
    static void complete(ServerPlayer p, List<String> tasks) {
        if (tasks.isEmpty() || !ModList.get().isLoaded("ftbquests")) return;
        CompoundTag ticked = StoryEvents.data(p).getCompound(TICKED);
        var src = p.createCommandSourceStack().withSuppressedOutput().withPermission(4);   // as the player: the command takes no player id
        for (String task : tasks) {
            if (ticked.getBoolean(task)) continue;
            ticked.putBoolean(task, true);
            StoryEvents.data(p).put(TICKED, ticked);
            p.server.getCommands().performPrefixedCommand(src, "ftbquests change_progress @s complete " + task);
        }
    }
}

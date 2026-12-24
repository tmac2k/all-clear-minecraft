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
        if (!SETTLES.contains(event)) return b.pages();
        // The chapters before it too: a world started part way (a playtest) never had their item quests done.
        List<String> all = new ArrayList<>();
        for (int ch = 0; ch < b.chapter(); ch++) all.addAll(LandingPoint.list(ch, "tasks"));
        all.addAll(b.all());
        return List.copyOf(all);
    }

    /** From {@link Story#award}. */
    static void passed(ServerPlayer p, String event) {
        complete(p, due(p, event));
    }

    /** Everything the player's events have already settled: for saves from before this was done. */
    public static void catchUp(ServerPlayer p) {
        Set<String> tasks = new LinkedHashSet<>();
        for (String event : table().keySet()) if (Story.has(p, event)) tasks.addAll(due(p, event));
        complete(p, List.copyOf(tasks));
    }

    /** Every required quest of the event's own chapter up to it, for a playtest that starts there. */
    static void behind(ServerPlayer p, String event) {
        Behind b = table().get(event);
        if (b != null) complete(p, b.all());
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

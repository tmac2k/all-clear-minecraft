package com.tmac2k.allclear.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.Guidance;
import com.tmac2k.allclear.story.QuestBook;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.world.AllClearState;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The whole story line, chapter 0 to the end, through the real quest book: every required quest in order, by a player
 * who does everything the world asks and never opens the book unless the card tells them to. It proves that no chapter
 * can end with nothing left to do and the next one shut. It says nothing about how a place looks or how a fight feels.
 * Runs only with FTB Quests loaded: {@code tools/playthrough.sh}, not with the other tests.
 */
@GameTestHolder("allclear_book")
@PrefixGameTestTemplate(false)
public final class PlaythroughGameTests {
    private PlaythroughGameTests() {}

    private static final String PLATFORM = "platform", EVENT = "allclear:story/";

    record Task(String id, String type, String target) {}
    record Quest(String key, String id, int opens, List<Task> tasks) {
        /** The Keystone's parts (hub) are made for the last chapter. */
        int chapter() { return key.startsWith("ch") ? key.charAt(2) - '0' : 9; }
        boolean page() { return tasks.stream().allMatch(t -> t.type.equals("checkmark")); }
    }

    static List<Quest> spine() {
        try {
            List<Quest> out = new ArrayList<>();
            for (var e : JsonParser.parseString(Files.readString(Path.of(System.getProperty("allclear.spine")))).getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                List<Task> tasks = new ArrayList<>();
                for (var t : o.getAsJsonArray("tasks")) {
                    JsonObject j = t.getAsJsonObject();
                    tasks.add(new Task(j.get("id").getAsString(), j.get("type").getAsString(), j.get("target").getAsString()));
                }
                out.add(new Quest(o.get("key").getAsString(), o.get("id").getAsString(), o.get("opens").getAsInt(), tasks));
            }
            return out;
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Whether the book has the quest complete, asked of FTB Quests itself (by reflection: the mod is not compiled against it). */
    static boolean complete(ServerPlayer p, String id) {
        try {
            Object file = Class.forName("dev.ftb.mods.ftbquests.quest.ServerQuestFile").getField("INSTANCE").get(null);
            Object quest = file.getClass().getMethod("getQuest", long.class).invoke(file, Long.parseUnsignedLong(id, 16));
            if (quest == null) throw new IllegalStateException("no quest " + id + " in the book");
            Object data = file.getClass().getMethod("getOrCreateTeamData", net.minecraft.world.entity.Entity.class).invoke(file, p);
            Class<?> object = Class.forName("dev.ftb.mods.ftbquests.quest.QuestObject");
            return (boolean) data.getClass().getMethod("isCompleted", object).invoke(data, quest);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void tick(ServerPlayer p, String task) {
        String command = "ftbquests change_progress @s complete " + task;
        try {
            p.server.getCommands().getDispatcher().execute(command, p.createCommandSourceStack().withSuppressedOutput().withPermission(4));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(command + ": " + e.getMessage(), e);
        }
    }

    /** What the world does for a quest: its events happen, its things are gathered. Nothing is ticked. */
    static void live(ServerPlayer p, Quest q) {
        if (q.key.equals("ch9.night")) Story.award(p, "ending_leave");   // any one of the five
        for (Task t : q.tasks) {
            if (t.type.equals("checkmark")) continue;
            if (t.type.equals("advancement") && t.target.startsWith(EVENT)) Story.award(p, t.target.substring(EVENT.length()));
            else {
                // Held as well as counted: the card looks in the pack. What another mod adds isn't here to hold.
                if (t.type.startsWith("item")) net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse(t.target.split("\\|")[0]))
                        .ifPresent(i -> p.getInventory().add(new net.minecraft.world.item.ItemStack(i, i.getDefaultMaxStackSize())));
                tick(p, t.id);
            }
        }
    }

    static List<String> open(ServerPlayer p, List<Quest> quests) {
        return quests.stream().filter(q -> !complete(p, q.id)).map(Quest::key).toList();
    }

    private static ServerPlayer player(GameTestHelper h, int chapter) {
        h.assertTrue(ModList.get().isLoaded("ftbquests"), "FTB Quests has to be loaded: run tools/playthrough.sh");
        AllClearState.get(h.getLevel().getServer()).setChapter(chapter);
        return join(h);
    }

    /** A player whose connection takes every mod's messages: the usual mock one refuses FTB Quests'. */
    private static ServerPlayer join(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "playthrough"), false);
        ServerPlayer p = new ServerPlayer(server, h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setInvulnerable(true);
        p.setNoGravity(true);
        h.onEachTick(p::doTick);   // the book looks for finished tasks on the player's own tick
        return p;
    }

    /** Plays the chapters from one to another, a second and a half each, and reports everything that would stop a player. */
    private static void play(GameTestHelper h, ServerPlayer p, int from, int to, Predicate<Quest> skip, Runnable then) {
        List<String> wrong = new ArrayList<>();
        List<Quest> all = spine();
        var state = AllClearState.get(h.getLevel().getServer());
        int at = 1;
        for (int c = from; c <= to; c++) {
            final int ch = c;
            List<Quest> mine = all.stream().filter(q -> q.chapter() == ch).toList();
            h.runAfterDelay(at, () -> {
                p.getInventory().clearContent();      // room for this chapter's things
                mine.stream().filter(q -> !skip.test(q)).forEach(q -> live(p, q));
            });
            h.runAfterDelay(at + 30, () -> {
                String card = Guidance.current(p).id();
                // Whatever is still open now can only be a page to tick, and then the card has to send the player to the book.
                List<Quest> left = mine.stream().filter(q -> !complete(p, q.id)).toList();
                AllClear.LOGGER.info("[PLAYTHROUGH] chapter {}: world at {}, card '{}', still open {}", ch, state.getChapter(), card, left.stream().map(Quest::key).toList());
                for (Quest q : left) {
                    if (!q.page() || state.getChapter() > ch) continue;      // one that holds nothing up can wait
                    String hint = net.minecraft.locale.Language.getInstance().getOrDefault("guidance.allclear." + card + ".hint");
                    if (!hint.contains("quest book")) wrong.add("chapter " + ch + " waits on the page " + q.key + ", but the card '" + card + "' says: " + hint);
                    q.tasks.forEach(t -> tick(p, t.id));
                }
            });
            h.runAfterDelay(at + 50, () -> {
                // The next chapter's card names a place: the way there has to come with it.
                Guidance.directions(p);
                if (state.getChapter() == 7 && ch < 7 && com.tmac2k.allclear.worldgen.Anchors.block(h.getLevel().getSeed(), com.tmac2k.allclear.worldgen.Anchors.FACILITY).isPresent() && Guidance.current(p).target() == null)
                    wrong.add("the card '" + Guidance.current(p).id() + "' sends the player off with no arrow");
                List<String> left = open(p, mine.stream().filter(q -> !q.page() || state.getChapter() <= ch).toList());
                if (!left.isEmpty()) wrong.add("chapter " + ch + " can't be finished: " + left);
                int opens = mine.stream().mapToInt(Quest::opens).max().orElse(-1);
                if (opens > 0 && state.getChapter() < opens) wrong.add("chapter " + ch + " is over but the world is still at " + state.getChapter() + ", not " + opens);
                // Chapter 2 is moved on by the reveal's scene, not the book. After a fault, carry on and find the rest.
                if (ch < to && state.getChapter() < ch + 1) state.setChapter(ch + 1);
            });
            at += 60;
        }
        h.runAfterDelay(at, () -> {
            for (String w : wrong) AllClear.LOGGER.error("[PLAYTHROUGH] {}", w);
            h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
            then.run();
            h.succeed();
        });
    }

    @GameTest(template = PLATFORM, batch = "book_whole", timeoutTicks = 1200)
    public static void theWholeStoryNeverTickingAPageUnasked(GameTestHelper h) {
        ServerPlayer p = player(h, 0);
        play(h, p, 0, 9, q -> false, () -> h.assertTrue(open(p, spine()).isEmpty(), "the story is over but the book still has open: " + open(p, spine())));
    }

    /** Line of Sight by somebody who used a friend's relay and never climbed the dish: the report still opens the next chapter. */
    @GameTest(template = PLATFORM, batch = "book_shortcut", timeoutTicks = 1200)
    public static void lineOfSightByTheShortWay(GameTestHelper h) {
        play(h, player(h, 0), 0, 6, q -> List.of("ch6.fluix", "ch6.relay", "ch6.bowl", "ch6.lock").contains(q.key()), () -> {});
    }

    /** A save already stuck, as /allclear play left it in 0.1.7: the events happened, no item quest or page before them was done. Logging in moves it on. */
    @GameTest(template = PLATFORM, batch = "book_stuck", timeoutTicks = 1200)
    public static void aStuckSaveMovesOnAtLogin(GameTestHelper h) {
        ServerPlayer p = player(h, 0);
        var state = AllClearState.get(h.getLevel().getServer());
        // With the world short of the chapter nothing is settled, which is the old build's behaviour exactly.
        List<Quest> all = spine().stream().filter(q -> q.chapter() <= 6).toList();
        h.runAfterDelay(1, () -> all.forEach(q -> { if (q.chapter() < 6) q.tasks().stream().filter(t -> t.type().equals("advancement")).forEach(t -> Story.award(p, t.target().substring(EVENT.length()))); }));
        h.runAfterDelay(20, () -> {
            state.setChapter(5);
            all.forEach(q -> { if (q.chapter() == 6) live(p, q); });
        });
        h.runAfterDelay(50, () -> {
            state.setChapter(6);
            h.assertTrue(!complete(p, id(all, "ch6.voice")) && !complete(p, id(all, "ch6.report")), "stuck, as the save was");
            QuestBook.catchUp(p);
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(open(p, all).isEmpty(), "still open: " + open(p, all));
            h.assertTrue(state.getChapter() == 7, "the next chapter opens, got " + state.getChapter());
            h.succeed();
        });
    }

    private static String id(List<Quest> all, String key) {
        return all.stream().filter(q -> q.key().equals(key)).findFirst().orElseThrow().id();
    }
}

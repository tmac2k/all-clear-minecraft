package com.tmac2k.allclear.story;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.entity.AdamEntity;
import com.tmac2k.allclear.entity.CrewEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * C10: Amend as a three-point hearing. Before it accepts a new directive STEWARD contests three points, one at a
 * time; for each, the screen offers a button for every piece of evidence you carry, and Say nothing. Nothing is timed.
 * Points you don't win, STEWARD keeps: one line each at the end, and Noor notices later. Nothing is consumed.
 */
public final class Hearing {
    private Hearing() {}

    public static final int POINTS = 3;
    public static final String FLAWS = "AmendFlaws", TAG = "allclear_hearing";

    /** A hearing under way: which point, its flaws so far. */
    record State(int point, int flaws) {}

    static final Map<UUID, State> RUNNING = new HashMap<>();

    public static boolean running(ServerPlayer p) {
        return RUNNING.containsKey(p.getUUID());
    }

    /** Starts the hearing in place of playing Amend at once. */
    public static void begin(ServerPlayer p) {
        p.getPersistentData().putBoolean(TAG, true);
        RUNNING.put(p.getUUID(), new State(1, 0));
        Story.award(p, "hearing_begun");
        Scenes.afterThoughts(p, 20, () -> ask(p, 1));
    }

    static void ask(ServerPlayer p, int point) {
        if (!running(p)) return;
        Thoughts.speak(p, "hearing_" + point, Thoughts.STEWARD);
        List<String> ev = evidence(p, point);
        Scenes.afterThoughts(p, 10, () -> {
            if (!running(p) || RUNNING.get(p.getUUID()).point() != point) return;
            show(p, point);
            if (ev.isEmpty()) Thoughts.speak(p, "hearing_nothing", Thoughts.SELF);
        });
    }

    /** The point on the screen, with what the player carries for it now. */
    private static void show(ServerPlayer p, int point) {
        List<String> labels = new ArrayList<>(), details = new ArrayList<>(), commands = new ArrayList<>();
        for (String e : evidence(p, point)) {
            labels.add("hearing.allclear.evidence." + e);
            details.add("hearing.allclear.evidence.hint");
            commands.add("allclear_hearing " + point + " " + e);
        }
        labels.add("hearing.allclear.nothing");
        details.add("hearing.allclear.nothing.hint");
        commands.add("allclear_hearing " + point + " nothing");
        com.tmac2k.allclear.network.StoryNetwork.sendChoice(p, new com.tmac2k.allclear.network.StoryNetwork.Choice("hearing.allclear.prompt_" + point, labels, details, commands));
    }

    /** Using the Keystone while a hearing runs: the point it is at, asked again. */
    static boolean again(ServerPlayer p) {
        State s = RUNNING.get(p.getUUID());
        if (s == null) return false;
        show(p, s.point());
        return true;
    }

    /** The evidence this player carries that answers {@code point} (main inventory and off hand). */
    public static List<String> evidence(ServerPlayer p, int point) {
        List<String> out = new ArrayList<>();
        switch (point) {
            case 1 -> {
                if (carriesBook(p, "Project Truce: Field Log")) out.add("field_log");
                if (carriesBook(p, "Remembering the Seven Days")) out.add("diary");
                if (Story.has(p, "seventh_grave_seen") && carries(p, Items.WHITE_CANDLE)) out.add("candle");
                if (QuietEarth.holdKinds(p) >= 15) out.add("holds");
            }
            case 2 -> {
                if (carriesSheet(p)) out.add("sheet");
                if (Story.has(p, "haddad_log") && carriesBook(p, net.minecraft.network.chat.Component.translatable("book.allclear.captains_log.title").getString()))
                    out.add("flight_log");
            }
            case 3 -> {
                if (witness(p) != null) out.add("witness");
            }
            default -> { }
        }
        return out;
    }

    static boolean carries(ServerPlayer p, net.minecraft.world.item.Item item) {
        for (ItemStack s : p.getInventory().items) if (s.is(item)) return true;
        return p.getOffhandItem().is(item);
    }

    static boolean carriesBook(ServerPlayer p, String title) {
        List<ItemStack> all = new ArrayList<>(p.getInventory().items);
        all.add(p.getOffhandItem());
        for (ItemStack s : all) {
            var book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (book != null && book.title().raw().equals(title)) return true;
        }
        return false;
    }

    static boolean carriesSheet(ServerPlayer p) {
        List<ItemStack> all = new ArrayList<>(p.getInventory().items);
        all.add(p.getOffhandItem());
        for (ItemStack s : all) if (ForgedReports.kindOf(s) != null) return true;
        return false;
    }

    /** The nearest freed crew member or Adam within 16: the voice that answers point 3. "adam" or "crew_<n>". */
    static String witness(ServerPlayer p) {
        var box = p.getBoundingBox().inflate(16);
        CrewEntity best = null;
        for (CrewEntity c : p.serverLevel().getEntitiesOfClass(CrewEntity.class, box, c -> c.isAlive() && c.getCrewState() != CrewEntity.State.CAPTIVE))
            if (best == null || c.distanceToSqr(p) < best.distanceToSqr(p)) best = c;
        if (best != null) return "crew_" + best.getVariant();
        return p.serverLevel().getEntitiesOfClass(AdamEntity.class, box, AdamEntity::isAlive).isEmpty() ? null : "adam";
    }

    /** One answer: {@code evidence} names a carried piece, or "nothing". */
    public static boolean answer(ServerPlayer p, int point, String evidence) {
        State s = RUNNING.get(p.getUUID());
        if (s == null || s.point() != point) return false;
        boolean won = !evidence.equals("nothing") && evidence(p, point).contains(evidence);
        if (won) {
            if (evidence.equals("witness")) {
                String w = witness(p);
                int voice = w.equals("adam") ? 4 : Thoughts.crew(Integer.parseInt(w.substring(5)));
                Thoughts.speak(p, "hearing_3_" + w, voice);
            } else Thoughts.speak(p, "hearing_" + point + "_" + evidence, Thoughts.SELF);
            Thoughts.speak(p, "hearing_" + point + "_concede", Thoughts.STEWARD);
        } else Thoughts.speak(p, "hearing_" + point + "_kept", Thoughts.STEWARD);
        int flaws = s.flaws() | (won ? 0 : 1 << (point - 1));
        if (point >= POINTS) {
            finish(p, flaws);
            return true;
        }
        RUNNING.put(p.getUUID(), new State(point + 1, flaws));
        Scenes.afterThoughts(p, 20, () -> ask(p, point + 1));
        return true;
    }

    static void finish(ServerPlayer p, int flaws) {
        RUNNING.remove(p.getUUID());
        p.getPersistentData().remove(TAG);
        StoryEvents.data(p).putInt(FLAWS, flaws);
        for (int i = 1; i <= POINTS; i++) if ((flaws & 1 << (i - 1)) != 0) Story.award(p, "amend_flaw_" + i);
        if (flaws == 0) Story.award(p, "amend_clean");
        else com.tmac2k.allclear.world.AllClearState.get(p.level()).firstTime("amend_flawed");
        Scenes.afterThoughts(p, 20, () -> Endings.play(p, "amend"));
    }

    /** Extra lines after Amend's fourth: one per point STEWARD kept, or the clean line. */
    public static List<String> endingLines(ServerPlayer p) {
        int flaws = StoryEvents.data(p).getInt(FLAWS);
        List<String> out = new ArrayList<>();
        if (!Story.has(p, "hearing_begun")) return out;
        if (flaws == 0) out.add("ending_amend_clean");
        for (int i = 1; i <= POINTS; i++) if ((flaws & 1 << (i - 1)) != 0) out.add("ending_amend_flaw_" + i);
        return out;
    }

    /** Death, logout or leaving the Facility aborts it; the Keystone can be used again. */
    public static void abort(ServerPlayer p) {
        if (RUNNING.remove(p.getUUID()) != null || p.getPersistentData().contains(TAG)) {
            p.getPersistentData().remove(TAG);
            p.sendSystemMessage(Component.translatable("message.allclear.hearing.abort").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Once a second from the player tick: walking out of the Facility ends it. */
    static void tick(ServerPlayer p) {
        State s = RUNNING.get(p.getUUID());
        if (s == null) {
            if (p.getPersistentData().contains(TAG)) p.getPersistentData().remove(TAG);   // a hearing from before a restart
            return;
        }
        if (!Endings.inFacility(p)) { abort(p); return; }
    }

    public static void registerCommand(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("allclear_hearing")
                .then(Commands.argument("point", IntegerArgumentType.integer(1, POINTS))
                        .then(Commands.argument("evidence", StringArgumentType.word())
                                .executes(ctx -> answer(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "point"),
                                        StringArgumentType.getString(ctx, "evidence")) ? 1 : 0))));
    }

    public static void clearAll() {
        RUNNING.clear();
    }
}

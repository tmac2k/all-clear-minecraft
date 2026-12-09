package com.tmac2k.allclear.story;

import com.tmac2k.allclear.world.AllClearState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.network.Filterable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * E S4: the flight log writes itself. The captain's three pages stay first; after them, entries in the same terse hand
 * for the beats of the story, one per beat per world (the crew share one Pilgrim). In co-op an entry names who did it.
 * The book is refreshed whenever it's opened. After the homecoming the last page reopens the mission card.
 */
public final class FlightLog extends SavedData {
    static final String NAME = "allclear_flightlog";
    /** Story event -> beat id ({@code flightlog.allclear.<beat>}). */
    static final Map<String, String> BEATS = Map.ofEntries(
            Map.entry("wake", "wake"), Map.entry("shelter_sealed", "breach"), Map.entry("survived_night_one", "night_one"),
            Map.entry("radio_called", "radio"), Map.entry("the_reveal", "reveal"), Map.entry("cradlite_found", "cradlite"),
            Map.entry("bunker_found", "bunker"), Map.entry("custodian_woke", "custodian"), Map.entry("keystone_signed", "signed"),
            Map.entry("relay_online", "relay"), Map.entry("marian_contact", "marian"), Map.entry("map_room", "map_room"),
            Map.entry("choir_broken", "choir"), Map.entry("crew_freed", "pod"), Map.entry("crew_all", "crew_all"),
            Map.entry("perimeter_down", "perimeter"), Map.entry("likeness_down", "likeness"), Map.entry("left_earth", "left_earth"),
            Map.entry("ending_amend", "ending"), Map.entry("ending_cure", "ending"), Map.entry("ending_destroy", "ending"),
            Map.entry("ending_fight", "ending"), Map.entry("ending_leave", "ending"), Map.entry("homecoming", "home"),
            Map.entry("counter_raid", "raid"), Map.entry("amend_clean", "hearing"), Map.entry("landed", "landed"));
    public static final int MAX_REPORTS = 3, PAGE = 220;

    /** One line of the log: the day, the beat, who (empty solo), and an optional quoted argument. */
    record Entry(long day, String beat, String who, String arg) {}

    final List<Entry> entries = new ArrayList<>();
    final java.util.Set<String> once = new java.util.HashSet<>();
    int reports;
    long fromDay = -1;

    public static FlightLog get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(FlightLog::new, FlightLog::load, null), NAME);
    }

    public static void register(IEventBus bus) {
        bus.addListener(FlightLog::onUse);
    }

    /** From {@link Story#award}: a beat of the story, written once per world. */
    static void onEvent(ServerPlayer p, String event) {
        String beat = BEATS.get(event);
        if (beat == null) return;
        if ((Story.quiet || event.equals("wake")) && !event.equals("landed") && LandingPoint.of(AllClearState.get(p.level())) != LandingPoint.Point.WAKE) return;   // E S8: the log starts at the landing
        FlightLog log = get(p.server);
        String key = beat.equals("ending") ? "ending" : beat;
        if (!log.once.add(key)) return;
        if (log.fromDay < 0) log.fromDay = day(p);
        if (beat.equals("landed") && LandingPoint.of(AllClearState.get(p.level())) == LandingPoint.Point.FACILITY) beat = "landed_facility";
        log.entries.add(new Entry(day(p), beat.equals("ending") ? "ending_" + event.substring(7) : beat, who(p), ""));
        log.setDirty();
    }

    /** A report to Marian: the first three quoted, then "Told Marian again." once. */
    static void onReport(ServerPlayer p, String choice) {
        FlightLog log = get(p.server);
        if (log.reports >= MAX_REPORTS + 1) return;
        log.reports++;
        if (log.fromDay < 0) log.fromDay = day(p);
        log.entries.add(new Entry(day(p), log.reports <= MAX_REPORTS ? "report_" + choice : "report_again", who(p), ""));
        log.setDirty();
    }

    /** The day of the story: from the wake, so a /time jump shows as what it was. */
    static long day(ServerPlayer p) {
        long wake = StoryEvents.wakeDay(p);
        long now = p.level().getDayTime() / 24000L;
        return Math.max(1, wake < 0 ? 1 : now - wake + 1);
    }

    /** In co-op the entry names who did it; solo, nobody. */
    static String who(ServerPlayer p) {
        return p.server.getPlayerList().getPlayerCount() > 1 ? p.getGameProfile().getName() : "";
    }

    /** The log's text lines, oldest first. Old worlds open with "The log picks up here." */
    public List<String> lines() {
        List<String> out = new ArrayList<>();
        boolean old = !entries.isEmpty() && !once.contains("wake") && !once.contains("landed");
        if (old) out.add(Component.translatable("flightlog.allclear.day", entries.get(0).day(), Component.translatable("flightlog.allclear.picks_up")).getString());
        for (Entry e : entries) {
            Component what = Component.translatable("flightlog.allclear." + e.beat());
            out.add(e.who().isEmpty() ? Component.translatable("flightlog.allclear.day", e.day(), what).getString()
                    : Component.translatable("flightlog.allclear.day_who", e.day(), e.who(), what).getString());
        }
        return out;
    }

    /** The book's pages: the captain's three, then the entries wrapped at about {@link #PAGE} characters a page. */
    public static List<String> pages(MinecraftServer server) {
        List<String> pages = new ArrayList<>();
        for (int i = 1; i <= 3; i++) pages.add(Component.translatable("book.allclear.captains_log." + i).getString());
        StringBuilder page = new StringBuilder();
        for (String l : get(server).lines()) {
            if (page.length() > 0 && page.length() + l.length() + 2 > PAGE) {
                pages.add(page.toString());
                page.setLength(0);
            }
            if (page.length() > 0) page.append("\n\n");
            page.append(l);
        }
        if (page.length() > 0) pages.add(page.toString());
        return pages;
    }

    static boolean isFlightLog(ItemStack s) {
        var book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return book != null && book.title().raw().equals(Component.translatable("book.allclear.captains_log.title").getString());
    }

    /** Just before vanilla opens it: the log is rewritten from the world's entries (and the card line, after home). */
    private static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !isFlightLog(event.getItemStack())) return;
        refresh(p, event.getItemStack());
    }

    public static void refresh(ServerPlayer p, ItemStack s) {
        var old = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (old == null) return;
        List<Filterable<Component>> out = new ArrayList<>();
        for (String text : pages(p.server)) out.add(Filterable.passThrough(Component.literal(text)));
        if (Story.has(p, "homecoming"))
            out.add(Filterable.passThrough(Component.translatable("flightlog.allclear.card_link")
                    .withStyle(Style.EMPTY.withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/allclear_card")))));
        s.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(old.title(), old.author(), old.generation(), out, true));
    }

    // ---------------------------------------------------------------- save

    static FlightLog load(CompoundTag tag, HolderLookup.Provider lookup) {
        FlightLog log = new FlightLog();
        for (Tag t : tag.getList("Entries", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            log.entries.add(new Entry(e.getLong("Day"), e.getString("Beat"), e.getString("Who"), e.getString("Arg")));
        }
        for (Tag t : tag.getList("Once", Tag.TAG_STRING)) log.once.add(t.getAsString());
        log.reports = tag.getInt("Reports");
        log.fromDay = tag.contains("FromDay") ? tag.getLong("FromDay") : -1;
        return log;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        for (Entry e : entries) {
            CompoundTag c = new CompoundTag();
            c.putLong("Day", e.day());
            c.putString("Beat", e.beat());
            c.putString("Who", e.who());
            c.putString("Arg", e.arg());
            list.add(c);
        }
        tag.put("Entries", list);
        ListTag o = new ListTag();
        for (String s : once) o.add(net.minecraft.nbt.StringTag.valueOf(s));
        tag.put("Once", o);
        tag.putInt("Reports", reports);
        tag.putLong("FromDay", fromDay);
        return tag;
    }

    // ---------------------------------------------------------------- the mission card

    /** The card's lines for this player, already in words (the server's language, as the books are). */
    public static List<String> card(ServerPlayer p) {
        var d = StoryEvents.data(p);
        AllClearState st = AllClearState.get(p.level());
        List<String> l = new ArrayList<>();
        l.add(Component.translatable("card.allclear.subtitle", p.getGameProfile().getName()).getString());
        long nights = d.getInt("Nights");
        l.add(Component.translatable("card.allclear.row1", day(p), nights, Ledger.deaths(p)).getString());
        int crew = 0;
        for (int v = 1; v <= 5; v++) if (st.has("crew_freed:" + v)) crew++;
        l.add(Component.translatable("card.allclear.row2", crew, d.getInt("ForgottenSpared"), d.getInt("ForgottenKilled")).getString());
        String first = d.getString(Welcome.FIRST_KEY), last = d.getString("LastReport");
        l.add(Component.translatable("card.allclear.row3",
                Component.translatable(first.isEmpty() ? "card.allclear.none" : "card.allclear.first." + first),
                Component.translatable(last.isEmpty() ? "card.allclear.none" : "card.allclear.last." + last)).getString());
        String ending = "";
        for (String e : new String[] {"amend", "cure", "destroy", "fight", "leave", "too_late"}) if (Story.has(p, "ending_" + e)) { ending = e; break; }
        l.add(Component.translatable("card.allclear.row4", Component.translatable(ending.isEmpty() ? "card.allclear.none" : "card.allclear.ending." + ending),
                Component.translatable("screen.allclear.mission." + MissionProfile.of(p.level()).name().toLowerCase())).getString());
        String landing = st.getLanding();
        String foot = Component.translatable("card.allclear.foot", Math.max(1, get(p.server).fromDay < 0 ? 1 : get(p.server).fromDay),
                net.neoforged.fml.ModList.get().getModContainerById(com.tmac2k.allclear.AllClear.MODID).map(c -> c.getModInfo().getVersion().toString()).orElse("?")).getString();
        if (!landing.equals("WAKE")) foot = Component.translatable("card.allclear.landed." + landing.toLowerCase()).getString() + "  ·  " + foot;
        if (st.isToolbox()) foot = Component.translatable("screen.allclear.mission.toolbox").getString() + "  ·  " + foot;
        l.add(foot);
        return l;
    }

    public static void sendCard(ServerPlayer p) {
        com.tmac2k.allclear.network.StoryNetwork.sendCard(p, card(p));
    }

    public static void registerCommand(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> d) {
        d.register(net.minecraft.commands.Commands.literal("allclear_card").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            if (!Story.has(p, "homecoming")) return 0;
            sendCard(p);
            return 1;
        }));
    }
}

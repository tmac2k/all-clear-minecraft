package com.tmac2k.allclear.story;

import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Anchors;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Visor guidance (game plan stage 13): the objective card and the distance marker. The server works out
 * each player's current objective from their story events (the same advancements the quest book's tasks
 * complete on), so the card always names the next quest in the book without reaching into FTB Quests.
 * A changed objective, or changed progress on it, is sent to that player's client; the card shows for a
 * few seconds and comes back on a key. The card says <i>what</i> to do; thoughts keep the why.
 *
 * <p>A step once done stays done for that player (kept in their story data), so using up the items a
 * quest asked for (four ingots into a tool) never sends the card backwards.
 */
public final class Guidance {
    private Guidance() {}

    /** How often objectives are worked out again, in ticks. */
    static final int PERIOD = 10;
    /** How long a mining base scan is reused, in ticks: the scan reads a few thousand blocks. */
    static final int SCAN_TTL = 40;
    /** Story data: the steps this player has done; the last survey beacon they placed. */
    static final String DONE_KEY = "GuidanceDone", BEACON_KEY = "Beacon";
    /** Story data: the Keystone bunker the player was told about; the long-range relay they last placed or used. */
    public static final String BUNKER_KEY = "GuideBunker", RELAY_KEY = "GuideRelay", FACILITY_KEY = "GuideFacility";

    /**
     * One objective as the player sees it.
     *
     * @param id     the step's id ("" for none); keys are {@code guidance.allclear.<id>} and {@code .hint}
     * @param have   progress so far, when {@code need > 0}
     * @param need   how many are needed, or 0 for no counter
     * @param target a place to show the distance marker for, or null
     * @param checks names of a checklist's lines ({@code guidance.allclear.<id>.<name>}), or empty
     * @param ticked bit i set: check i is met
     */
    public record Objective(String id, int have, int need, @Nullable GlobalPos target, List<String> checks, int ticked) {
        public static final Objective NONE = new Objective("", 0, 0, null, List.of(), 0);
    }

    /** A checklist and which of its lines are met. */
    record Checklist(List<String> names, int ticked) {
        int count() {
            return Integer.bitCount(ticked);
        }
    }

    /**
     * One step of a chapter's main line: done when {@code done} holds (or it was done before); while it
     * isn't, it's the objective if every step before it is done. {@code progress} gives a counter toward
     * {@code need}; {@code target} a place for the marker; {@code checklist} lines to tick.
     */
    record Step(String id, Predicate<ServerPlayer> done, ToIntFunction<ServerPlayer> need, @Nullable ToIntFunction<ServerPlayer> progress,
                @Nullable Function<ServerPlayer, GlobalPos> target, @Nullable Function<ServerPlayer, Checklist> checklist) {
        static Step when(String id, Predicate<ServerPlayer> done) {
            return new Step(id, done, p -> 0, null, null, null);
        }

        static Step event(String id, String event) {
            return when(id, p -> Story.has(p, event));
        }

        /** Done once any of the events has happened (the step's own, or anything after it). */
        static Step events(String id, String... events) {
            return when(id, p -> any(p, events));
        }

        /** Done at {@code need} of an item in the inventory, or once any of {@code past} has happened. */
        static Step items(String id, Supplier<? extends ItemLike> item, int need, String... past) {
            // Looked up when checked: the step list is built before items are registered.
            return new Step(id, p -> any(p, past) || count(p, item) >= need, p -> need, p -> Math.min(need, count(p, item)), null, null);
        }

        Step at(Function<ServerPlayer, GlobalPos> where) {
            return new Step(id, done, need, progress, where, checklist);
        }

        Step ticking(Function<ServerPlayer, Checklist> list, int lines) {
            return new Step(id, done, p -> lines, p -> list.apply(p).count(), target, list);
        }

        Step counting(int need, ToIntFunction<ServerPlayer> progress) {
            return counting(p -> need, progress);
        }

        Step counting(ToIntFunction<ServerPlayer> need, ToIntFunction<ServerPlayer> progress) {
            return new Step(id, done, need, progress, target, checklist);
        }
    }

    static boolean any(ServerPlayer p, String... events) {
        for (String e : events) if (Story.has(p, e)) return true;
        return false;
    }

    static int count(ServerPlayer p, Supplier<? extends ItemLike> item) {
        return p.getInventory().countItem(item.get().asItem());
    }

    static Supplier<ItemLike> item(String id) {
        return () -> BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    /**
     * Chapter 1, Wake: the book's main line, day one to the radio. Optional quests (water, noisemaker,
     * sensor, Untouched) and the shelter upgrades stay in the book. Each step is also done once anything
     * after it in the story has happened, so a player who skips ahead never sees an old objective.
     */
    static final List<Step> WAKE = List.of(
            Step.events("seats", "seats_seen", "read_log", "shelter_sealed", "first_dawn"),
            Step.events("log", "read_log", "shelter_sealed", "first_dawn"),
            Step.items("cut_free", ModBlocks.HULL_PLATE, 12, "shelter_sealed", "first_dawn"),
            Step.events("shelter", "shelter_sealed", "first_dawn"),
            Step.event("dawn", "first_dawn"),
            Step.events("trail", "trail_found", "trail_page", "radio_called"),
            Step.events("pages", "trail_page", "radio_called"),
            Step.items("radio", ModBlocks.RADIO, 1, "radio_called"),
            Step.event("anyone", "radio_called"));

    /**
     * Chapter 2, The Welcome (13.4): the walk to the settlement, with the marker once the radio has tuned
     * the bearing compass (the voice gave a bearing and a distance; the visor keeps them). The clues stay
     * in the book: they're for noticing, not for a list. The reveal follows the report by itself.
     */
    static final List<Step> WELCOME = List.of(
            Step.events("follow", "settlement_reached", "settler_talked", "first_report").at(p -> Story.has(p, "bearing_compass") ? settlement(p) : null),
            Step.events("gate", "settler_talked", "first_report"),
            Step.events("gift", "truce_book", "first_report"),
            Step.events("report", "first_report", "the_reveal").at(Guidance::settlement));

    /** The four pieces of the Cradle suit, by id (registered by OreGear). */
    static final List<Supplier<ItemLike>> CRADLE_SUIT = List.of(
            item("allclear:cradlium_helmet"), item("allclear:cradlium_chestplate"), item("allclear:cradlium_leggings"), item("allclear:cradlium_boots"));

    /**
     * Chapter 3, Dig In (13.5): to the first mining base. The base step ticks the survey beacon's four
     * checks live (drill, storage, smelting, power) and marks the beacon. Chapter 3 is the first chapter
     * whose rewards are claimed by hand, and Marked for Landing's reward is what opens chapter 4, so the
     * last step stays up until it's claimed.
     */
    static final List<Step> DIG_IN = List.of(
            Step.items("edge", () -> net.minecraft.world.item.Items.DIAMOND_PICKAXE, 1, "cradlite_found", "beacon_placed"),
            Step.items("deep", item("allclear:raw_cradlium"), 1, "beacon_placed"),
            Step.items("ingot", item("allclear:cradlium_ingot"), 4, "beacon_placed"),
            Step.event("beacon", "beacon_placed"),
            Step.when("base", p -> Story.has(p, "landing_marked") || (Story.has(p, "base_mining") && Story.has(p, "base_power")))
                    .at(Guidance::beacon).ticking(Guidance::baseChecks, 4),
            Step.when("suit", p -> suitPieces(p) == 4).counting(4, Guidance::suitPieces),
            Step.when("landing", p -> false));

    /**
     * Chapter 5, Keystone (13.6): into the bunker and out with the two documents. The bunker is marked once
     * chapter 4's last quest has told the player where it is ({@code /allclear nearest bunker}). Signed's
     * reward opens chapter 6, so the chapter ends asking for it to be claimed.
     */
    static final List<Step> KEYSTONE = List.of(
            Step.events("bunker", "bunker_found", "seven_days_seen", "protocol_read", "field_log_read", "keystone_signed")
                    .at(p -> recall(p, BUNKER_KEY)),
            Step.events("seven", "seven_days_seen", "protocol_read", "field_log_read", "keystone_signed"),
            Step.events("protocol", "protocol_read", "keystone_signed"),
            Step.events("field_log", "field_log_read", "keystone_signed"),
            Step.when("signed", p -> false));

    /**
     * Chapter 6, Our Own Voice (13.6): build the relay and bring it online. The site step reads the relay's
     * three checks live (height, open sky, the antenna) and marks it. Marian's answer follows by itself;
     * then the first report, and What They Hear's reward, which opens chapter 7.
     */
    static final List<Step> OWN_VOICE = List.of(
            // A relay placed means the fluix went into it.
            new Step("fluix", p -> Story.has(p, "relay_online") || recall(p, RELAY_KEY) != null || count(p, item("ae2:fluix_crystal")) >= 2,
                    p -> 2, p -> Math.min(2, count(p, item("ae2:fluix_crystal"))), null, null),
            Step.when("relay", p -> Story.has(p, "relay_online") || recall(p, RELAY_KEY) != null || count(p, item("allclear:long_range_relay")) > 0),
            Step.event("site", "relay_online").at(p -> recall(p, RELAY_KEY)).ticking(Guidance::siteChecks, 3),
            Step.event("contact", "marian_contact"),
            Step.event("first_word", "report_sent"),
            Step.when("heard", p -> false));

    /**
     * Chapter 7, the Facility (13.7). The walk: once the player has been told where the facility is
     * ({@code /allclear nearest facility}, or a pylon reached), the marker follows the facility compass,
     * pylon to pylon and then the facility itself, and the card counts the pylons. Inside: the crew freed,
     * of five (world-wide, as the book counts them), marked to the nearest one still asleep in a pod,
     * until all five are out or the Likeness is down. Then the growth chambers, the map room, Hexium and
     * Mandate. Landing Lights is ticked by hand and its reward opens chapter 8: the card stays on it.
     */
    static final List<Step> FACILITY = List.of(
            // The walk ends at STEWARD's perimeter (or inside, for anyone in before it existed).
            Step.events("enter", "perimeter_seen", "perimeter_down", "facility_entered").at(Guidance::facilityLeg)
                    .counting(p -> toldFacility(p) ? pylonCount(p) : 0, Guidance::pylonsReached),
            // Then the relays, marked to the nearest one still live, counted world-wide.
            Step.events("perimeter", "perimeter_down", "facility_entered").at(Guidance::nearestRelay)
                    .counting(FacilityDefenses.RELAYS, p -> FacilityDefenses.cutCount(p.server.overworld())),
            Step.event("inside", "facility_entered").at(p -> Anchors.block(p.server.overworld().getSeed(), Anchors.FACILITY)
                    .map(f -> GlobalPos.of(Level.OVERWORLD, f.atY(64))).orElse(null)),
            Step.when("pods", p -> Story.has(p, "crew_all") || Story.has(p, "likeness_down")).at(Guidance::nearestPod).counting(5, Guidance::crewOut),
            Step.event("likeness", "likeness_down"),
            Step.event("blanks", "blanks_seen"),
            Step.event("map", "map_room"),
            Step.items("hexium", item("allclear:hexium_shard"), 6),
            Step.items("mandate", item("allclear:mandate_ingot"), 1),
            Step.when("built_it", p -> false));

    /** How far the card looks for a crew member still asleep in a pod. */
    static final int POD_RANGE = 64;

    /** True once this player has been told the facility's bearing, or has reached a pylon. */
    static boolean toldFacility(ServerPlayer p) {
        return recall(p, FACILITY_KEY) != null || p.getPersistentData().getInt(com.tmac2k.allclear.world.Waypoints.PLAYER_KEY) != 0;
    }

    /**
     * The next leg of the walk: where the facility compass points (the next pylon, then the facility).
     * Its height is dropped (the marker reads flat distance), so the target doesn't change as you climb.
     */
    @Nullable
    static GlobalPos facilityLeg(ServerPlayer p) {
        if (!toldFacility(p)) return null;
        var facility = Anchors.block(p.server.overworld().getSeed(), Anchors.FACILITY);
        if (facility.isEmpty()) return null;
        return GlobalPos.of(Level.OVERWORLD, com.tmac2k.allclear.world.Waypoints.compassTarget(p, facility.get()).atY(64));
    }

    @Nullable
    static GlobalPos nearestRelay(ServerPlayer p) {
        BlockPos r = FacilityDefenses.nearestLiveRelay(p);
        return r == null ? null : GlobalPos.of(Level.OVERWORLD, r.atY(64));
    }

    static int pylonCount(ServerPlayer p) {
        return Math.min(31, com.tmac2k.allclear.world.Waypoints.targets(p.server.overworld().getSeed()).size());
    }

    /** Pylons behind the player: the furthest reached, counted from one. */
    static int pylonsReached(ServerPlayer p) {
        int reached = p.getPersistentData().getInt(com.tmac2k.allclear.world.Waypoints.PLAYER_KEY);
        return toldFacility(p) && reached != 0 ? 32 - Integer.numberOfLeadingZeros(reached) : 0;
    }

    static int crewOut(ServerPlayer p) {
        var state = AllClearState.get(p.server);
        int out = 0;
        for (int v = 1; v <= 5; v++) if (state.has("crew_freed:" + v)) out++;
        return out;
    }

    /** The nearest crew member still asleep in a pod, within {@link #POD_RANGE}, or null. */
    @Nullable
    static GlobalPos nearestPod(ServerPlayer p) {
        var crew = p.serverLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.CrewEntity.class, p.getBoundingBox().inflate(POD_RANGE),
                c -> c.getCrewState() == com.tmac2k.allclear.entity.CrewEntity.State.CAPTIVE && !c.isPassenger());
        com.tmac2k.allclear.entity.CrewEntity best = null;
        for (var c : crew) if (best == null || c.distanceToSqr(p) < best.distanceToSqr(p)) best = c;
        return best == null ? null : GlobalPos.of(p.level().dimension(), best.blockPosition());
    }

    private static final Map<UUID, Objective> SENT = new HashMap<>();
    /** Mining base scans by beacon position: the game tick taken, and the result. */
    private static final Map<Long, Map.Entry<Long, MiningBase.Status>> SCANS = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % PERIOD != 0) return;
            for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) update(p);
        });
        // Forgotten on logout, so the card comes back on the next login.
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
        bus.addListener((ServerStoppedEvent e) -> {
            SENT.clear();
            SCANS.clear();
        });
    }

    static void update(ServerPlayer p) {
        if (!StoryNetwork.takesGuidance(p)) return;
        Objective now = current(p);
        if (now.equals(SENT.get(p.getUUID()))) return;
        SENT.put(p.getUUID(), now);
        StoryNetwork.sendObjective(p, now);
    }

    /** The player's objective right now. */
    public static Objective current(ServerPlayer p) {
        if (!Story.has(p, "wake")) return Objective.NONE;
        // The flight home (stage 16) runs from the ending to the homecoming, whatever the chapter says.
        if (FlightHome.pending(p)) {
            Objective o = first(p, FLIGHT_HOME);
            if (o != null) return o;
        }
        Objective berth = berth(p);
        if (berth != null) return berth;
        int chapter = AllClearState.get(p.server).getChapter();
        List<Step> steps = switch (chapter) {
            case 0, 1 -> WAKE;
            case 2 -> WELCOME;
            case 3 -> DIG_IN;
            case 5 -> KEYSTONE;
            case 6 -> OWN_VOICE;
            case 7 -> FACILITY;
            case 9 -> ALL_CLEAR;
            default -> null;   // chapter 4's holds are for exploring; chapter 8's sky has no card yet
        };
        if (steps == null) return Objective.NONE;
        Objective o = first(p, steps);
        return o == null ? Objective.NONE : o;
    }

    /**
     * Chapter 9, All Clear (13.8): forge the Keystone, then take it back to the facility, which is marked
     * (it may be thousands of blocks behind you by now). The endings are chosen in chat; then {@link #FLIGHT_HOME} takes over.
     */
    static final List<Step> ALL_CLEAR = List.of(
            Step.items("keystone", item("allclear:keystone"), 1, "keystone_used"),
            Step.event("order", "keystone_used").at(p -> Anchors.block(p.server.overworld().getSeed(), Anchors.FACILITY)
                    .map(b -> GlobalPos.of(Level.OVERWORLD, b)).orElse(null)));

    /**
     * The flight home (stage 16, after 13.8): from the ending chosen at the Keystone to the homecoming.
     * Hold out until first light (the waves sent so far, of the ending's night; none after Amend), take any
     * rocket to Mars (freed crew close by fly too), then go through the lock at Lifeboat Field, which is
     * marked once the port stands. Shown before the berth: Mars before the homecoming is still the flight.
     */
    static final List<Step> FLIGHT_HOME = List.of(
            Step.event("last_night", "last_night_survived").counting(Guidance::nightWaves, Guidance::wavesSent),
            Step.when("launch", p -> Story.has(p, "homecoming") || p.level().dimension().location().equals(FlightHome.MARS)
                    || com.tmac2k.allclear.port.PortData.get(p.server).isHere(p.level())),
            Step.event("home", "homecoming").at(Guidance::portLock));

    static int nightWaves(ServerPlayer p) {
        return FlightHome.night(StoryEvents.data(p).getString(FlightHome.ENDING)).waves();
    }

    static int wavesSent(ServerPlayer p) {
        return Math.min(nightWaves(p), StoryEvents.data(p).getInt(FlightHome.WAVES));
    }

    /** The port's outer door, the way into the arrivals room, once the port stands. */
    @Nullable
    static GlobalPos portLock(ServerPlayer p) {
        var d = com.tmac2k.allclear.port.PortData.get(p.server);
        if (!d.hasSite()) return null;
        return GlobalPos.of(d.dimension(), com.tmac2k.allclear.port.Port.world(d, com.tmac2k.allclear.port.PortSite.OUTER_DOOR));
    }

    /**
     * Mars, after an ending (13.8), once: your berth at the port is open, and the card marks it until it's
     * opened ({@code berth_claimed}). Shown only in the port's own dimension, whatever the chapter.
     */
    @Nullable
    static Objective berth(ServerPlayer p) {
        if (Story.has(p, "berth_claimed") || com.tmac2k.allclear.port.PortEpilogue.ending(p) == null) return null;
        var d = com.tmac2k.allclear.port.PortData.get(p.server);
        if (!d.hasSite() || !d.isHere(p.level())) return null;
        BlockPos at = com.tmac2k.allclear.port.Port.world(d, com.tmac2k.allclear.port.PortSite.BERTH);
        return new Objective("berth", 0, 0, GlobalPos.of(d.dimension(), at), List.of(), 0);
    }

    @Nullable
    static Objective first(ServerPlayer p, List<Step> steps) {
        var data = StoryEvents.data(p);
        ListTag done = data.getList(DONE_KEY, Tag.TAG_STRING);
        for (Step s : steps) {
            if (done.contains(StringTag.valueOf(s.id()))) continue;
            if (s.done().test(p)) {
                done.add(StringTag.valueOf(s.id()));
                data.put(DONE_KEY, done);
                continue;
            }
            int have = s.progress() == null ? 0 : s.progress().applyAsInt(p);
            GlobalPos target = s.target() == null ? null : s.target().apply(p);
            Checklist list = s.checklist() == null ? null : s.checklist().apply(p);
            return new Objective(s.id(), have, s.need().applyAsInt(p), target, list == null ? List.of() : list.names(), list == null ? 0 : list.ticked());
        }
        return null;
    }

    /** The settlement, in the overworld (null if this world has none). */
    @Nullable
    static GlobalPos settlement(ServerPlayer p) {
        return Anchors.block(p.server.overworld().getSeed(), Anchors.SETTLEMENT).map(b -> GlobalPos.of(Level.OVERWORLD, b)).orElse(null);
    }

    /** Remembers a place for this player (in their story data): {@code <key>} the position, {@code <key>Dim} its dimension. */
    public static void remember(ServerPlayer p, String key, GlobalPos at) {
        var data = StoryEvents.data(p);
        data.putLong(key, at.pos().asLong());
        data.putString(key + "Dim", at.dimension().location().toString());
    }

    @Nullable
    static GlobalPos recall(ServerPlayer p, String key) {
        var data = StoryEvents.data(p);
        if (!data.contains(key)) return null;
        var dim = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                ResourceLocation.parse(data.getString(key + "Dim")));
        return GlobalPos.of(dim, BlockPos.of(data.getLong(key)));
    }

    /** Remembers the survey beacon a player last placed, for the base checklist and the marker. */
    public static void onBeaconPlaced(ServerPlayer p, BlockPos at) {
        remember(p, BEACON_KEY, GlobalPos.of(p.level().dimension(), at));
    }

    @Nullable
    static GlobalPos beacon(ServerPlayer p) {
        return recall(p, BEACON_KEY);
    }

    static final List<String> SITE_CHECKS = List.of("high", "sky", "antenna");

    /**
     * The relay's three site checks, read live while its ground is loaded (a column of blocks: cheap).
     * Height and antenna carry their numbers ({@code high:64}, {@code antenna:4}) for the card to show.
     */
    static Checklist siteChecks(ServerPlayer p) {
        GlobalPos at = recall(p, RELAY_KEY);
        ServerLevel level = at == null ? null : p.server.getLevel(at.dimension());
        if (level == null || !level.isLoaded(at.pos())) return new Checklist(SITE_CHECKS, 0);
        OwnVoice.Site s = OwnVoice.check(level, at.pos());
        int ticked = (s.high() ? 1 : 0) | (s.sky() ? 2 : 0) | (s.antenna() >= OwnVoice.ANTENNA ? 4 : 0);
        return new Checklist(List.of("high:" + at.pos().getY(), "sky", "antenna:" + Math.min(s.antenna(), OwnVoice.ANTENNA)), ticked);
    }

    /** Drops cached base scans (game tests build a base and look again at once). */
    public static void forgetScans() {
        SCANS.clear();
    }

    static final List<String> BASE_CHECKS = List.of("drill", "storage", "smelting", "power");

    /** The beacon's four checks, from a recent scan while its ground is loaded; none ticked before a beacon. */
    static Checklist baseChecks(ServerPlayer p) {
        GlobalPos at = beacon(p);
        if (at == null) return new Checklist(BASE_CHECKS, 0);
        ServerLevel level = p.server.getLevel(at.dimension());
        long now = p.server.getTickCount();
        var cached = SCANS.get(at.pos().asLong());
        MiningBase.Status s;
        if (cached != null && now - cached.getKey() < SCAN_TTL) {
            s = cached.getValue();
        } else if (level != null && level.isLoaded(at.pos())) {
            s = MiningBase.scan(level, at.pos());
            SCANS.put(at.pos().asLong(), Map.entry(now, s));
        } else {
            s = cached != null ? cached.getValue() : new MiningBase.Status(false, false, false, false);
        }
        int ticked = (s.drill() ? 1 : 0) | (s.storage() ? 2 : 0) | (s.smelting() ? 4 : 0) | (s.power() ? 8 : 0);
        return new Checklist(BASE_CHECKS, ticked);
    }

    static int suitPieces(ServerPlayer p) {
        int n = 0;
        for (var piece : CRADLE_SUIT) if (count(p, piece) > 0) n++;
        return n;
    }
}

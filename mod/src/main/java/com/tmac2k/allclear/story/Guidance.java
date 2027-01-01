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
    static final String DONE_KEY = "GuidanceDone";
    /** Story data: this player has launched a rocket, so they have built one, whether or not it is still in the pack. */
    static final String FLEW_ROCKET = "FlewRocket";
    public static final String BEACON_KEY = "Beacon";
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
     * @param relay  D2: the relay parts line, bit 0 mast, 1 crystal, 2 core; -1 hides it
     */
    public record Objective(String id, int have, int need, @Nullable GlobalPos target, List<String> checks, int ticked, int relay) {
        public static final Objective NONE = new Objective("", 0, 0, null, List.of(), 0, -1);
    }

    /** A checklist and which of its lines are met. */
    public record Checklist(List<String> names, int ticked) {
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

    /** Nobody has to go up: getting on with the mine is as good an answer, and the card moves on. */
    private static boolean pastShip(ServerPlayer p) {
        if (any(p, "porchlight_bunk", "cradlite_found", "beacon_placed") || com.tmac2k.allclear.sky.Ship.Data.get(p.server).origin() == null) return true;
        // Whoever makes the diamond pickaxe instead has chosen the mine. Whoever had one already is still told about the ship.
        boolean pick = count(p, () -> net.minecraft.world.item.Items.DIAMOND_PICKAXE) > 0;
        var data = StoryEvents.data(p);
        if (!data.contains("ShipPick")) data.putBoolean("ShipPick", pick);
        return pick && !data.getBoolean("ShipPick");
    }

    /** The support ship, once the first report has been answered: that is what opens its first rooms. The marker is on its airlock. */
    static final Step PORCHLIGHT = Step.when("porchlight", p -> Story.has(p, "porchlight_aboard") || pastShip(p)).at(Guidance::porchlight);

    /** And what you go there for: your own bunk. Also the card whenever you are aboard and have not found it. */
    static final Step SHIP_BUNK = Step.when("ship_bunk", Guidance::pastShip).at(Guidance::bunk);

    /** Your bunk; from a lower deck of the ship, the top of the nearer ladder up to it. */
    @Nullable
    static GlobalPos bunk(ServerPlayer p) {
        BlockPos o = com.tmac2k.allclear.sky.Ship.Data.get(p.server).origin();
        if (o != null && com.tmac2k.allclear.sky.Ship.inside(p) && p.getBlockY() - o.getY() <= com.tmac2k.allclear.worldgen.design.Porchlight.DECK2)
            return GlobalPos.of(Level.OVERWORLD, o.offset(com.tmac2k.allclear.worldgen.design.Porchlight.LADDER_X, com.tmac2k.allclear.worldgen.design.Porchlight.DECK2 + 1,
                    p.getBlockZ() < o.getZ() ? com.tmac2k.allclear.worldgen.design.Porchlight.LADDER_ZA : com.tmac2k.allclear.worldgen.design.Porchlight.LADDER_ZB));
        return o == null ? null : GlobalPos.of(Level.OVERWORLD, o.offset(com.tmac2k.allclear.worldgen.design.Porchlight.BUNK_X0, com.tmac2k.allclear.worldgen.design.Porchlight.DECK2 + 1, com.tmac2k.allclear.worldgen.design.Porchlight.Z1 - 2));
    }

    @Nullable
    private static GlobalPos porchlight(ServerPlayer p) {
        BlockPos o = com.tmac2k.allclear.sky.Ship.Data.get(p.server).origin();
        return o == null ? null : GlobalPos.of(Level.OVERWORLD, o.offset(com.tmac2k.allclear.worldgen.design.Porchlight.OUTER_X - 3, com.tmac2k.allclear.worldgen.design.Porchlight.DECK1 + 1, 0));
    }

    /** The walk to the settlement. It closes chapter 1 too, so the card is not empty between the radio and chapter 2. */
    static final Step FOLLOW = Step.events("follow", "settlement_reached", "settler_talked", "first_report").at(Guidance::settlement);

    /**
     * Chapter 1, Wake: the book's main line, day one to the radio. Optional quests (water, noisemaker,
     * sensor, Untouched) and the shelter upgrades stay in the book. Each step is also done once anything
     * after it in the story has happened, so a player who skips ahead never sees an old objective.
     */
    static final List<Step> WAKE = List.of(
            Step.events("seats", "seats_seen", "read_log", "shelter_sealed", "first_dawn", "radio_called"),
            Step.events("log", "read_log", "shelter_sealed", "first_dawn", "radio_called").at(p -> wreck(p, com.tmac2k.allclear.worldgen.design.CrashSite.LOG_CONSOLE)),
            Step.items("cut_free", ModBlocks.HULL_PLATE, 12, "shelter_sealed", "first_dawn", "radio_called").at(p -> wreck(p, com.tmac2k.allclear.worldgen.design.CrashSite.WAKE)),
            Step.events("shelter", "shelter_sealed", "first_dawn", "radio_called").at(p -> wreck(p, com.tmac2k.allclear.worldgen.design.CrashSite.COCKPIT_SEAT)),
            Step.events("dawn", "first_dawn", "radio_called").at(p -> wreck(p, com.tmac2k.allclear.worldgen.design.CrashSite.COCKPIT_SEAT)),
            Step.events("trail", "trail_found", "trail_page", "radio_called").at(p -> flag(p, false)),
            Step.events("pages", "trail_page", "radio_called").at(p -> flag(p, true)),
            Step.items("radio", ModBlocks.RADIO, 1, "radio_called"),
            Step.event("anyone", "radio_called"), FOLLOW);

    /** A spot in the wreck (its own frame), or null in a world without one. */
    @Nullable
    static GlobalPos wreck(ServerPlayer p, BlockPos local) {
        var piece = com.tmac2k.allclear.world.WorldEvents.crashPiece(p.server.overworld());
        return piece == null ? null : GlobalPos.of(Level.OVERWORLD, piece.origin().offset(local.rotate(piece.rot())));
    }

    /** The nearest flag of the crew's trail, or the nearest with a page. Its ground is not known until it is drawn, so only the heading counts. */
    @Nullable
    static GlobalPos flag(ServerPlayer p, boolean pages) {
        var m = com.tmac2k.allclear.worldgen.CrewTrailFeature.nearest(p.server.overworld().getSeed(), p.getX(), p.getZ(), pages, StoryEvents.data(p).getInt(StoryEvents.PAGES_GONE));
        return m == null ? null : GlobalPos.of(Level.OVERWORLD, new BlockPos(m.x(), 0, m.z()));
    }

    /**
     * Chapter 2, The Welcome (13.4): the walk to the settlement, with the marker once the radio has tuned
     * the bearing compass (the voice gave a bearing and a distance; the visor keeps them). The clues stay
     * in the book: they're for noticing, not for a list. The reveal follows the report by itself; a
     * logout or a death in the middle of it means sending the report again, so the card stays until it has played.
     */
    static final List<Step> WELCOME = List.of(
            FOLLOW,
            Step.events("gate", "settler_talked", "first_report").at(Guidance::settler),
            Step.events("gift", "truce_book", "first_report").at(p -> WayFinder.settlement(p, -2, 0, -31)),   // its lectern in the Hall
            Step.event("report", "the_reveal").at(Guidance::settlement));

    /** The four pieces of the Cradle suit, by id (registered by OreGear). */
    static final List<Supplier<ItemLike>> CRADLE_SUIT = List.of(
            item("allclear:cradlium_helmet"), item("allclear:cradlium_chestplate"), item("allclear:cradlium_leggings"), item("allclear:cradlium_boots"));

    /**
     * Chapter 3, Dig In (13.5): to the first mining base. The base step ticks the survey beacon's four
     * checks live (drill, storage, smelting, power) and marks the beacon. Chapter 3 is the first chapter
     * whose rewards are claimed by hand, and Marked for Landing's reward is what opens chapter 4, so the
     * last step stays up until it's claimed.
     */
    static final List<Step> DIG_IN = withLab(List.of(
            PORCHLIGHT,
            SHIP_BUNK,
            naming(Step.items("edge", () -> net.minecraft.world.item.Items.DIAMOND_PICKAXE, 1, "cradlite_found", "beacon_placed")),
            naming(Step.items("deep", item("allclear:raw_cradlium"), 1, "beacon_placed")),
            naming(Step.items("ingot", item("allclear:cradlium_ingot"), 4, "beacon_placed")),
            naming(Step.event("beacon", "beacon_placed")),
            Step.when("base", p -> Story.has(p, "landing_marked") || (Story.has(p, "base_mining") && Story.has(p, "base_power")))
                    .at(Guidance::beacon).ticking(Guidance::baseChecks, 4),
            Step.when("suit", p -> suitPieces(p) == 4).counting(4, Guidance::suitPieces),
            page("landing")));

    /**
     * Chapter 5, Keystone (13.6): into the bunker and out with the two documents. The bunker is marked once
     * chapter 4's last quest has told the player where it is ({@code /allclear nearest bunker}). Signed's
     * reward opens chapter 6, so the chapter ends asking for it to be claimed.
     */
    static final List<Step> KEYSTONE = withLab(List.of(
            Step.events("bunker", "bunker_found", "seven_days_seen", "protocol_read", "field_log_read", "keystone_signed")
                    .at(p -> recall(p, BUNKER_KEY)),
            Step.events("seven", "seven_days_seen", "protocol_read", "field_log_read", "keystone_signed").at(p -> bunkerSpot(p, 0, 36)),
            // The book, then the relay core in the comms rack across the room: without it, chapter 6 sends them all the way back.
            Step.when("protocol", p -> Story.has(p, "keystone_signed") || Story.has(p, "protocol_read") && !rackWaits(p))
                    .at(p -> Story.has(p, "protocol_read") ? rack(p) : bunkerSpot(p, 7, 23)),
            Step.events("field_log", "field_log_read", "keystone_signed").at(p -> bunkerSpot(p, 6, com.tmac2k.allclear.worldgen.design.Bunker.DESKS)),
            // The Warden, recast: Signed waits on it (boss pass, Dec 9).
            Step.event("first_listener", "listener_down").at(p -> WayFinder.to(p, WayFinder.Place.CITY)),
            page("signed")));

    /**
     * Chapter 6, Our Own Voice (13.6): build the relay and bring it online. The site step reads the relay's
     * three checks live (height, open sky, the antenna) and marks it. Marian's answer follows by itself;
     * then the first report, and What They Hear's reward, which opens chapter 7.
     */
    static final List<Step> OWN_VOICE = Horizon.splice(List.of(
            // A relay placed means the fluix went into it.
            new Step("fluix", p -> Story.has(p, "relay_online") || recall(p, RELAY_KEY) != null || count(p, item("ae2:fluix_crystal")) >= 2,
                    p -> 2, p -> Math.min(2, count(p, item("ae2:fluix_crystal"))),
                    p -> certus(p) ? null : WayFinder.to(p, WayFinder.Place.METEORITE), Guidance::fluixChecks),
            // The Wither: the relay's page waits on it. A relay already on line (an older save) is past it.
            Step.events("armistice", "armistice_down", "relay_online", "report_sent"),
            Step.when("relay", p -> Story.has(p, "relay_online") || recall(p, RELAY_KEY) != null || count(p, item("allclear:long_range_relay")) > 0),
            Step.event("site", "relay_online").at(p -> recall(p, RELAY_KEY)).ticking(Guidance::siteChecks, 3),
            Step.event("contact", "marian_contact").at(p -> recall(p, RELAY_KEY) != null && !com.tmac2k.allclear.sky.Canopy.aboard(p) ? recall(p, RELAY_KEY) : com.tmac2k.allclear.sky.CanopyStory.step(p, "lever")),
            // Marian answered aboard CANOPY, and there is no relay of their own to go to: the lever there takes the report too.
            Step.when("first_word_ring", p -> Story.has(p, "report_sent") || !com.tmac2k.allclear.sky.CanopyStory.reportsHere(p))
                    .at(p -> com.tmac2k.allclear.sky.CanopyStory.step(p, "lever")),
            Step.event("first_word", "report_sent").at(p -> recall(p, RELAY_KEY)),
            page("heard")));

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
            // Then the relays, marked to the nearest one still live, each ticked once cut (world-wide).
            Step.events("perimeter", "perimeter_down", "facility_entered").at(Guidance::nearestRelay)
                    .ticking(Guidance::relayChecks, FacilityDefenses.RELAYS),
            Step.event("inside", "facility_entered").at(p -> Anchors.block(p.server.overworld().getSeed(), Anchors.FACILITY)
                    .map(f -> GlobalPos.of(Level.OVERWORLD, f.atY(64))).orElse(null)),
            Step.when("pods", p -> Story.has(p, "crew_all") || Story.has(p, "likeness_down")).at(p -> nearestPod(p) != null ? nearestPod(p) : room(p, com.tmac2k.allclear.worldgen.design.Facility.PODS)).counting(5, Guidance::crewOut),
            Step.event("likeness", "likeness_down").at(p -> Facility.likenessNear(p) != null ? GlobalPos.of(p.level().dimension(), Facility.likenessNear(p).blockPosition())
                    : room(p, com.tmac2k.allclear.worldgen.design.Facility.PODS)),
            Step.event("blanks", "blanks_seen").at(p -> room(p, com.tmac2k.allclear.worldgen.design.Facility.GROWTH)),
            Step.event("map", "map_room").at(p -> room(p, com.tmac2k.allclear.worldgen.design.Facility.MAP)),
            Step.items("hexium", item("allclear:hexium_shard"), 6, "keystone_used").at(p -> room(p, com.tmac2k.allclear.worldgen.design.Facility.HEX_HALL)),
            Step.items("mandate", item("allclear:mandate_ingot"), 1),
            page("built_it"));

    /** The middle of one of the facility's rooms, from anywhere. */
    @Nullable
    static GlobalPos room(ServerPlayer p, com.tmac2k.allclear.worldgen.design.Facility.Room r) {
        return WayFinder.facility(p, (r.x0() + r.x1()) / 2, 0, (r.z0() + r.z1()) / 2);
    }

    /** A spot on the floor of the bunker the player is in, or was told about. */
    @Nullable
    private static GlobalPos bunkerSpot(ServerPlayer p, int x, int z) {
        return WayFinder.bunker(p, x, com.tmac2k.allclear.worldgen.design.Bunker.FLOOR, z);
    }

    /** The comms rack in the bunker's archive. */
    @Nullable
    private static GlobalPos rack(ServerPlayer p) {
        return WayFinder.bunker(p, 10, com.tmac2k.allclear.worldgen.design.Bunker.FLOOR + 2, 18);
    }

    /** True while the core is still in the rack for this player. Never for a bunker from before it had one. */
    private static boolean rackWaits(ServerPlayer p) {
        if (Story.has(p, "core_taken") || Story.has(p, "part_core") || Story.has(p, "relay_online") || recall(p, RELAY_KEY) != null) return false;
        GlobalPos at = rack(p);
        if (at == null) return false;
        var level = p.server.getLevel(at.dimension());
        // A finished card stays finished (GuidanceDone), so a bunker without a rack only has to be seen once.
        return level != null && (!level.isLoaded(at.pos()) || level.getBlockState(at.pos()).is(com.tmac2k.allclear.registry.ModBlocks.COMMS_RACK.get()));
    }

    /** The nearest settler, or the settlement while none is close. */
    @Nullable
    static GlobalPos settler(ServerPlayer p) {
        com.tmac2k.allclear.entity.FacsimileEntity best = null;
        for (var f : p.serverLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, p.getBoundingBox().inflate(48),
                f -> f.isAlive() && f.getRole() == com.tmac2k.allclear.entity.FacsimileEntity.Role.SETTLER))
            if (best == null || f.distanceToSqr(p) < best.distanceToSqr(p)) best = f;
        return best == null ? settlement(p) : GlobalPos.of(p.level().dimension(), best.blockPosition());
    }

    static final List<String> FLUIX_CHECKS = List.of("certus", "charged", "rest");

    private static boolean certus(ServerPlayer p) {
        return holds(p, "ae2:certus_quartz_crystal") || holds(p, "ae2:charged_certus_quartz_crystal") || holds(p, "ae2:fluix_crystal");
    }

    static Checklist fluixChecks(ServerPlayer p) {
        boolean made = holds(p, "ae2:fluix_crystal"), charged = made || holds(p, "ae2:charged_certus_quartz_crystal");
        return new Checklist(FLUIX_CHECKS, (certus(p) ? 1 : 0) | (charged ? 2 : 0) | (made || holds(p, "minecraft:redstone") && holds(p, "minecraft:quartz") ? 4 : 0));
    }

    /**
     * CRADLE-01's four steps before a chapter's last page: in Dig In, where its workshops help most, and again in Keystone,
     * whose last page waits for them. The book lets a player go on past Dig In without them.
     */
    private static List<Step> withLab(List<Step> steps) {
        List<Step> out = new java.util.ArrayList<>(steps);
        out.addAll(out.size() - 1, CradleStory.steps());
        return List.copyOf(out);
    }

    /** How many of the quests still open the card names at once. */
    static final int OPEN_LINES = 3;

    /**
     * A chapter's last card: its last page opens the next chapter, and some quests behind that page never had a card
     * of their own. So the card names the first few still open, by title ({@code open:<title>}). Never done: the page is.
     */
    private static Step page(String id) {
        return new Step(id, p -> false, p -> 0, null, null, p -> new Checklist(QuestBook.stillOpen(p, id, OPEN_LINES).stream().map(t -> "open:" + t).toList(), 0));
    }

    /**
     * The world moves on to chapter 3 with the first report, but its pages in the book stay shut until Hunt Night and
     * A Pilgrim That Holds are done. The first cards of the chapter say so under their own step.
     */
    private static Step naming(Step s) {
        return new Step(s.id(), s.done(), s.need(), s.progress(), s.target(),
                p -> new Checklist(QuestBook.stillOpen(p, "edge", OPEN_LINES).stream().map(t -> "open:" + t).toList(), 0));
    }

    /** The cards that stay up until a page in the quest book is done. */
    public static final List<String> PAGES = List.of("landing", "used_to_be", "signed", "heard", "built_it");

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

    /** The three shield relays by number, ticked once cut; the one the arrow points at says so ({@code marked:3}). */
    public static Checklist relayChecks(ServerPlayer p) {
        int marked = FacilityDefenses.nearestLiveIndex(p), ticked = 0;
        List<String> names = new java.util.ArrayList<>();
        for (int i = 0; i < FacilityDefenses.RELAYS; i++) {
            names.add((i == marked ? "marked:" : "relay:") + (i + 1));
            if (FacilityDefenses.cut(p.server.overworld(), i)) ticked |= 1 << i;
        }
        return new Checklist(names, ticked);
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
        directions(p);
        Objective now = current(p);
        if (now.equals(SENT.get(p.getUUID()))) return;
        SENT.put(p.getUUID(), now);
        StoryNetwork.sendObjective(p, now);
    }

    /**
     * A card that sends the player somewhere never does it without the way there. The quest book's pages hand out the
     * bunker's and the facility's bearing too, but a page can be missed (and a friend's book may have opened the
     * chapter), so anyone in the chapter who hasn't got the bearing is given it. Each happens once.
     */
    public static void directions(ServerPlayer p) {
        if (p.level().dimension() != Level.OVERWORLD || !Story.has(p, "wake")) return;
        int chapter = AllClearState.get(p.server).getChapter();
        if (chapter == 7 && !toldFacility(p) && !any(p, "perimeter_seen", "perimeter_down", "facility_entered")) {
            Anchors.block(p.server.overworld().getSeed(), Anchors.FACILITY).ifPresent(f -> {
                remember(p, FACILITY_KEY, GlobalPos.of(Level.OVERWORLD, f));
                com.tmac2k.allclear.world.Waypoints.sendOff(p, f);
            });
        }
        var data = StoryEvents.data(p);
        // The voice hands the settlement's compass to whoever is by the radio. A friend who wasn't, or anyone who walked
        // off before it answered, gets theirs a little later.
        if (chapter == 2 && !any(p, "bearing_compass", "settlement_reached", "settler_talked", "first_report")) {
            int waited = data.getInt("BearingWait") + 1;
            data.putInt("BearingWait", waited);
            if (waited >= 20) com.tmac2k.allclear.block.RadioBlock.tuneCompass(p);
        }
        if (chapter == 5 && recall(p, BUNKER_KEY) == null && !data.getBoolean("BunkerAsked") && !Story.has(p, "bunker_found")) {
            data.putBoolean("BunkerAsked", true);
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "allclear nearest bunker");
        }
    }

    static final String JAM_RING = "jam_ring", JAM_MAST = "jam_mast";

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
        // STEWARD's jam: no report gets out until its core is broken, so that is the thing to do.
        GlobalPos core = CounterMoves.jamSpot(p);
        if (core != null) return new Objective(core.pos().getY() > com.tmac2k.allclear.sky.Canopy.THIN_AIR_Y ? JAM_RING : JAM_MAST, 0, 0, core, List.of(), 0, -1);
        // Where you stand comes before the chapter: aboard CANOPY or at HORIZON-01 with something still to do there,
        // the card is about that place, however early you came.
        if (com.tmac2k.allclear.sky.Ship.inside(p) && !Story.has(p, "porchlight_bunk")) return new Objective(SHIP_BUNK.id(), 0, 0, bunk(p), List.of(), 0, RelayKit.bits(p));
        List<Step> here = Horizon.stepsAt(p);
        Objective place = here.isEmpty() ? null : first(p, here);
        if (place != null) return place;
        // An old radio station asked for on the radio, or one the player is standing at.
        Objective station = com.tmac2k.allclear.world.Net.objective(p);
        if (station != null) return station;
        int chapter = AllClearState.get(p.server).getChapter();
        List<Step> steps = switch (chapter) {
            case 0, 1 -> WAKE;
            case 2 -> WELCOME;
            case 3 -> DIG_IN;
            case 4 -> QUIET_EARTH;
            case 5 -> KEYSTONE;
            case 6 -> OWN_VOICE;
            case 7 -> FACILITY;
            case 8 -> SKYWARD;
            case 9 -> ALL_CLEAR;
            default -> null;
        };
        if (steps == null) return Objective.NONE;
        Objective o = first(p, steps);
        return o == null ? CradleStory.idle(p, Objective.NONE) : o;
    }


    /** The four Vigil and four Sovereign pieces, by id (registered by OreGear). */
    static final List<Supplier<ItemLike>> VIGIL_SUIT = List.of(
            item("allclear:vigilite_helmet"), item("allclear:vigilite_chestplate"), item("allclear:vigilite_leggings"), item("allclear:vigilite_boots"));
    static final List<Supplier<ItemLike>> SOVEREIGN_SUIT = List.of(
            item("allclear:hexium_helmet"), item("allclear:hexium_chestplate"), item("allclear:hexium_leggings"), item("allclear:hexium_boots"));

    static int pieces(ServerPlayer p, List<Supplier<ItemLike>> suit) {
        int n = 0;
        for (var piece : suit) if (count(p, piece) > 0) n++;
        return n;
    }

    static int vigilPieces(ServerPlayer p) {
        return pieces(p, VIGIL_SUIT);
    }

    static int sovereignPieces(ServerPlayer p) {
        return pieces(p, SOVEREIGN_SUIT);
    }

    static boolean holds(ServerPlayer p, String id) {
        return count(p, item(id)) > 0;
    }

    static final List<String> PATTERN_CHECKS = List.of("template", "plating");

    static Checklist patternChecks(ServerPlayer p) {
        return new Checklist(PATTERN_CHECKS, (holds(p, "allclear:vigil_upgrade_template") ? 1 : 0) | (holds(p, "allclear:vigilite_plating") ? 2 : 0));
    }

    /**
     * Chapter 4, Quiet Earth (proposal D4): the arrow goes to the nearest hold, then to the Choir's heart in it, then to
     * holds the player has not been in, for what their chests keep ({@link WayFinder}). Each step is also done once anything made from its item exists, so using items up never stalls it. Any hold
     * grows a Choir until one is broken ({@link QuietEarth#wantsChoir}). They Used to Be People's reward opens chapter 5.
     */
    static final List<Step> QUIET_EARTH = List.of(
            Step.events("holds", "hold_entered", "choir_started").at(p -> WayFinder.to(p, WayFinder.Place.HOLD)),
            Step.event("choir", "choir_broken").at(Guidance::heart),
            Step.when("pick", p -> holds(p, "allclear:cradlium_pickaxe") || holds(p, "allclear:vigilite_ingot") || vigilPieces(p) > 0
                    || Story.has(p, "lens_used")),
            Step.when("shards", p -> count(p, item("allclear:vigilite_shard")) >= 4 || holds(p, "allclear:vigilite_lens")
                    || holds(p, "allclear:vigilite_ingot") || vigilPieces(p) > 0 || Story.has(p, "lens_used"))
                    .at(WayFinder::freshHold).counting(4, p -> Math.min(4, count(p, item("allclear:vigilite_shard")))),
            Step.when("lens", p -> holds(p, "allclear:vigilite_lens") || Story.has(p, "lens_used")),
            Step.when("vigil_ingots", p -> count(p, item("allclear:vigilite_ingot")) >= 4 || holds(p, "allclear:vigil_upgrade_template")
                    || holds(p, "allclear:vigilite_plating") || vigilPieces(p) > 0)
                    .at(WayFinder::freshHold).counting(4, p -> Math.min(4, count(p, item("allclear:vigilite_ingot")))),
            Step.when("pattern", p -> patternChecks(p).count() == 2 || vigilPieces(p) > 0)
                    .at(p -> holds(p, "allclear:vigil_upgrade_template") ? null : WayFinder.freshHold(p)).ticking(Guidance::patternChecks, 2),
            Step.when("vigil_suit", p -> vigilPieces(p) == 4).counting(4, Guidance::vigilPieces),
            page("used_to_be"));

    /** The nearest heart still standing that was grown for this player, or the hold to find one in. */
    @Nullable
    static GlobalPos heart(ServerPlayer p) {
        BlockPos best = null;
        for (long l : QuietEarth.hearts(p)) {
            BlockPos at = BlockPos.of(l);
            if (best == null || at.distSqr(p.blockPosition()) < best.distSqr(p.blockPosition())) best = at;
        }
        return best != null ? GlobalPos.of(Level.OVERWORLD, best) : WayFinder.to(p, WayFinder.Place.HOLD);
    }

    static final Step SOVEREIGN = Step.when("sovereign", p -> sovereignPieces(p) == 4 || Story.has(p, "keystone_used")).counting(4, Guidance::sovereignPieces);

    /** Chapter 8, Skyward (proposal D4): through the silo, ARGUS down, the Sovereign suit, a rocket, and the last report. */
    static final List<Step> SKYWARD = List.of(
            Step.events("silo", "debris_ring", "left_earth").at(p -> WayFinder.to(p, WayFinder.Place.SILO)),
            // In the End, its nest is the middle of the first island; anywhere else, the way back there.
            Step.when("argus", p -> AllClearState.get(p.server).has("argus_down")).at(p -> p.level().dimension() == Level.END
                    ? GlobalPos.of(Level.END, new BlockPos(0, 64, 0)) : WayFinder.to(p, WayFinder.Place.SILO)),
            SOVEREIGN,
            // Everyone has been to the End by now, which counts as leaving Earth; The Last Report still waits for a rocket.
            Step.when("rocket", p -> holds(p, "ad_astra:tier_1_rocket") || StoryEvents.data(p).getBoolean(FLEW_ROCKET)),
            Step.event("lift_off", "left_earth"),
            Step.event("last_report", "report_free").at(p -> recall(p, RELAY_KEY)));

    /**
     * Steps done where the player already stands, with what is in the pack or on the page: they send nobody anywhere, so
     * they need no arrow. Every other card has one, or names what finds the place in its hint ({@link #TOOLS}).
     */
    public static final java.util.Set<String> ON_THE_SPOT = java.util.Set.of("seats", "anyone", "ingot", "beacon", "suit", "pick", "lens", "vigil_suit", "relay", "ring_relay",
            "mandate", "sovereign", "rocket", "lift_off", "keystone", "last_night", "launch", "landing", "used_to_be", "signed", "heard", "built_it");

    /** Steps with no one place to point to, and the words in the hint that say how to find it. */
    public static final Map<String, String> TOOLS = Map.of("radio", "locker in the cockpit", "edge", "Y -59", "deep", "Y -40", "armistice", "Nether fortress");

    /** The ids of the steps that point somewhere. */
    public static java.util.Set<String> pointing() {
        java.util.Set<String> out = new java.util.TreeSet<>(List.of(JAM_RING, JAM_MAST));   // these two only exist with a place
        for (List<Step> l : List.of(WAKE, WELCOME, DIG_IN, QUIET_EARTH, KEYSTONE, OWN_VOICE, FACILITY, SKYWARD, ALL_CLEAR, FLIGHT_HOME, Horizon.RING_STEPS))
            for (Step s : l) if (s.target() != null) out.add(s.id());
        for (int n = 1; n <= com.tmac2k.allclear.world.Net.COUNT; n++) out.add("station_" + n);
        return out;
    }

    /** Every step list, for the lang check (every id has a card line, a hint and a resume thought). */
    public static List<String> allStepIds() {
        List<String> ids = new java.util.ArrayList<>();
        for (List<Step> l : List.of(WAKE, WELCOME, DIG_IN, QUIET_EARTH, KEYSTONE, OWN_VOICE, FACILITY, SKYWARD, ALL_CLEAR, FLIGHT_HOME))
            for (Step s : l) if (!ids.contains(s.id())) ids.add(s.id());
        for (Step s : Horizon.RING_STEPS) if (!ids.contains(s.id())) ids.add(s.id());
        ids.addAll(List.of(JAM_RING, JAM_MAST));
        for (int n = 1; n <= com.tmac2k.allclear.world.Net.COUNT; n++) ids.add("station_" + n);
        return ids;
    }
    /**
     * Chapter 9, All Clear (13.8): forge the Keystone, then take it back to the facility, which is marked
     * (it may be thousands of blocks behind you by now). The endings are chosen in chat; then {@link #FLIGHT_HOME} takes over.
     */
    static final List<Step> ALL_CLEAR = List.of(
            Step.when("keystone", p -> holds(p, "allclear:keystone") || Story.has(p, "keystone_used")).ticking(Guidance::keystoneChecks, 7),
            SOVEREIGN,
            Step.event("order", "keystone_used").at(p -> Anchors.block(p.server.overworld().getSeed(), Anchors.FACILITY)
                    .map(b -> GlobalPos.of(Level.OVERWORLD, b)).orElse(null)));

    static final List<String> PARTS = List.of("concord_seal", "mandate_seal", "vesper_seal", "marian_uplink", "keystone_cell", "sky_vane", "accord_comb");

    static Checklist keystoneChecks(ServerPlayer p) {
        int have = 0;
        for (int i = 0; i < PARTS.size(); i++) if (holds(p, "allclear:" + PARTS.get(i))) have |= 1 << i;
        return new Checklist(PARTS, have);
    }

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
        return new Objective("berth", 0, 0, GlobalPos.of(d.dimension(), at), List.of(), 0, -1);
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
            return new Objective(s.id(), have, s.need().applyAsInt(p), target, list == null ? List.of() : list.names(), list == null ? 0 : list.ticked(),
                    RelayKit.bits(p));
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
    public static GlobalPos recall(ServerPlayer p, String key) {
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

package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.BuildPiece;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Where the card's arrow points for the places that other people's structures hold: a card that sends a player
 * somewhere always comes with the way there (docs/clarity-audit.md). A place is looked for once, a spot at a time so
 * the server never stops for it, and then kept in the player's story data. Needs no command, item or quest page.
 */
public final class WayFinder {
    private WayFinder() {}

    /** The places a card sends players to that this mod does not build. */
    public enum Place {
        /** A hold: only the kinds that stand on dry ground. Ships, airships and buried ones make a poor first one. */
        HOLD(s -> HOLDS.contains(id(s))),
        CITY(s -> id(s).equals("minecraft:ancient_city")),
        /** A Lifeboat silo: whatever a Silo Key (the Eye of Ender) would fly to. */
        SILO(s -> s.is(StructureTags.EYE_OF_ENDER_LOCATED)),
        METEORITE(s -> id(s).equals("ae2:meteorite")),
        /** CRADLE-01, its gate: this mod's own site, so nothing is searched for ({@link CradleStory#gate}). */
        CRADLE(s -> false);

        final Predicate<Holder<Structure>> is;

        Place(Predicate<Holder<Structure>> is) {
            this.is = is;
        }

        /** Story data: where the nearest one is. */
        public String key() {
            return "Way_" + name();
        }
    }

    private static final Set<String> HOLDS = Set.copyOf(Arrays.stream(("bandit_village coliseum illager_campsite illager_fort illager_windmill "
            + "merchant_campsite monastery mushroom_house mushroom_village greenwood_pub bandit_towers thornborn_towers plague_asylum shiraz_palace "
            + "keep_kayra kisegi_sanctuary abandoned_temple lighthouse bathhouse").split(" ")).map(s -> QuietEarth.WDA + ":" + s).toList());

    private static String id(Holder<Structure> s) {
        return s.unwrapKey().map(k -> k.location().toString()).orElse("");
    }

    static final int RANGE = 10000, MOST = 1500;
    /** After a search that found nothing, how far a player goes before it is worth another. */
    private static final int AGAIN = 2000;
    /** How far from a hold counts as having left it. */
    private static final int LEFT = 100;
    /** Story data: the chunks of the holds this player has been in, and of the one the arrow is on. */
    static final String BEEN = "HoldsBeen", HOLD_CHUNK = "WayHoldChunk";

    private record Spot(ChunkPos chunk, List<Holder<Structure>> kinds, StructurePlacement placement, double distance) {}

    private static final class Search {
        final BlockPos from;
        final List<Spot> left;
        /** The spot being worked out, off the server's own thread. */
        @Nullable Spot at;
        @Nullable CompletableFuture<ChunkResult<ChunkAccess>> reading;
        int drops;

        Search(BlockPos from, List<Spot> left) {
            this.from = from;
            this.left = left;
        }
    }

    private static final Map<UUID, Map<Place, Search>> SEARCHES = new HashMap<>();
    private static final Map<UUID, Map<Place, BlockPos>> NOTHING = new HashMap<>();

    public static void register(IEventBus bus) {
        if (Boolean.getBoolean("allclear.waycheck")) wayCheck(bus);
        bus.addListener((ServerTickEvent.Post e) -> {
            for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) step(p);
        });
        bus.addListener((ServerStoppedEvent e) -> {
            SEARCHES.clear();
            PIECES.clear();
            NOTHING.clear();
        });
    }

    /** The nearest one, once it is known; null while it is being looked for, or if there is none in range. */
    @Nullable
    public static GlobalPos to(ServerPlayer p, Place place) {
        if (place == Place.CRADLE) return CradleStory.gate(p);
        GlobalPos known = Guidance.recall(p, place.key());
        if (known != null) return known;
        look(p, place);
        return null;
    }

    /** The nearest hold this player has not been in yet, for whatever its chests hold. */
    @Nullable
    static GlobalPos freshHold(ServerPlayer p) {
        var d = StoryEvents.data(p);
        // Not while they are still in it: its chests come first.
        GlobalPos last = Guidance.recall(p, Place.HOLD.key());
        if (last != null && d.contains(HOLD_CHUNK) && been(p, d.getLong(HOLD_CHUNK)) && flat(last.pos(), p.blockPosition()) > LEFT) {
            d.remove(Place.HOLD.key());
            d.remove(HOLD_CHUNK);
        }
        return to(p, Place.HOLD);
    }

    /** From {@link QuietEarth}: this player is in the hold that starts at {@code chunk}. */
    static void enteredHold(ServerPlayer p, ChunkPos chunk) {
        if (been(p, chunk.toLong())) return;
        var d = StoryEvents.data(p);
        long[] old = d.getLongArray(BEEN);
        long[] all = Arrays.copyOf(old, old.length + 1);
        all[old.length] = chunk.toLong();
        d.putLongArray(BEEN, all);
    }

    /** As if the player had been in the hold their arrow is on, and walked off (tests). */
    public static void leftHoldForTests(ServerPlayer p, BlockPos hold) {
        StoryEvents.data(p).putLong(HOLD_CHUNK, new ChunkPos(hold).toLong());
        enteredHold(p, new ChunkPos(hold));
    }

    private static boolean been(ServerPlayer p, long chunk) {
        for (long l : StoryEvents.data(p).getLongArray(BEEN)) if (l == chunk) return true;
        return false;
    }

    private static void look(ServerPlayer p, Place place) {
        if (p.level().dimension() != Level.OVERWORLD) return;
        var running = SEARCHES.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        if (running.containsKey(place)) return;
        BlockPos none = NOTHING.getOrDefault(p.getUUID(), Map.of()).get(place);
        if (none != null && flat(none, p.blockPosition()) < AGAIN) return;
        running.put(place, new Search(p.blockPosition(), spots(p.serverLevel(), p.blockPosition(), place)));
    }

    /** Everywhere one could be, nearest first: where the game would try to put it, before asking whether it is really there. */
    private static List<Spot> spots(ServerLevel level, BlockPos from, Place place) {
        var generator = level.getChunkSource().getGeneratorState();
        ChunkPos here = new ChunkPos(from);
        List<Spot> all = new ArrayList<>();
        for (var set : generator.possibleStructureSets()) {
            List<Holder<Structure>> kinds = set.value().structures().stream().map(e -> e.structure()).filter(place.is).toList();
            if (kinds.isEmpty()) continue;
            StructurePlacement placement = set.value().placement();
            if (placement instanceof RandomSpreadStructurePlacement grid) {
                int step = grid.spacing(), r = RANGE / 16 / step + 1;
                for (int i = -r; i <= r; i++)
                    for (int k = -r; k <= r; k++) {
                        ChunkPos c = grid.getPotentialStructureChunk(level.getSeed(), here.x + i * step, here.z + k * step);
                        if (grid.isStructureChunk(generator, c.x, c.z)) add(from, all, c, kinds, grid);
                    }
            } else if (placement instanceof ConcentricRingsStructurePlacement rings) {
                var at = generator.getRingPositionsFor(rings);
                if (at != null) for (ChunkPos c : at) add(from, all, c, kinds, rings);
            }
        }
        all.sort(Comparator.comparingDouble(Spot::distance));
        return new ArrayList<>(all.subList(0, Math.min(MOST, all.size())));
    }

    private static void add(BlockPos from, List<Spot> to, ChunkPos c, List<Holder<Structure>> kinds, StructurePlacement placement) {
        double d = flat(from, c.getMiddleBlockPosition(0));
        if (d <= RANGE) to.add(new Spot(c, kinds, placement, d));
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** One spot of each of this player's searches. Most fail the biome check at once. */
    private static void step(ServerPlayer p) {
        var running = SEARCHES.get(p.getUUID());
        if (running == null || running.isEmpty()) return;
        ServerLevel level = p.server.overworld();
        for (var it = running.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Search s = e.getValue();
            if (s.reading != null) {
                if (!s.reading.isDone()) continue;
                ChunkAccess chunk = s.reading.isCompletedExceptionally() ? null : s.reading.join().orElse(null);
                Spot spot = s.at;
                s.reading = null;
                hold(level, spot.chunk, false);
                if (chunk == null) {   // dropped before it was read: the nearest is not to be skipped for that
                    if (s.drops++ < 3) s.left.add(0, spot);
                    continue;
                }
                StructureStart start = start(chunk, spot);
                if (start == null) continue;
                found(p, e.getKey(), spot.chunk, middle(e.getKey(), start));
                it.remove();
                continue;
            }
            if (s.left.isEmpty()) {
                NOTHING.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(e.getKey(), s.from);
                AllClear.LOGGER.info("[STORY] no {} within {} blocks of {}", e.getKey(), RANGE, p.getGameProfile().getName());
                it.remove();
                continue;
            }
            Spot spot = s.left.remove(0);
            if (e.getKey() == Place.HOLD && been(p, spot.chunk.toLong())) continue;
            // Cities have many wrong spots and a quick answer. For the rest the question alone lays the whole place out, so it waits for the other thread.
            if (e.getKey() == Place.CITY && !maybe(level, spot)) continue;
            // Asked for from another thread: asked for on this one, the whole server waits for a big hold to be laid out.
            var chunks = level.getChunkSource();
            hold(level, spot.chunk, true);
            s.at = spot;
            s.reading = CompletableFuture.supplyAsync(() -> chunks.getChunkFuture(spot.chunk.x, spot.chunk.z, ChunkStatus.STRUCTURE_STARTS, true), net.minecraft.Util.backgroundExecutor())
                    .thenCompose(f -> f);
        }
    }

    /** The game lets go of a chunk nobody stands near after one tick, half laid out or not: this keeps it until it is read, or a minute. */
    private static final TicketType<ChunkPos> READING = TicketType.create("allclear_way", Comparator.comparingLong(ChunkPos::toLong), 1200);

    private static void hold(ServerLevel level, ChunkPos chunk, boolean on) {
        // Only as far as where its structures start: nothing is built there.
        int distance = ChunkLevel.byStatus(FullChunkStatus.FULL) - ChunkLevel.byStatus(ChunkStatus.STRUCTURE_STARTS);
        if (on) level.getChunkSource().addRegionTicket(READING, chunk, distance, chunk);
        else level.getChunkSource().removeRegionTicket(READING, chunk, distance, chunk);
    }

    /** The cheap question: could one stand here at all? */
    private static boolean maybe(ServerLevel level, Spot spot) {
        for (Holder<Structure> k : spot.kinds)
            if (level.structureManager().checkStructurePresence(spot.chunk, k.value(), spot.placement, false) != StructureCheckResult.START_NOT_PRESENT) return true;
        return false;
    }

    @Nullable
    private static StructureStart start(ChunkAccess starts, Spot spot) {
        for (Holder<Structure> k : spot.kinds) {
            StructureStart start = starts.getStartForStructure(k.value());
            if (start != null && start.isValid()) return start;
        }
        return null;
    }

    /** tools/way-check.sh: looks as a player's card does, a tick at a time, from two spots; then checks the answers against the search in one go. */
    private static void wayCheck(IEventBus bus) {
        var left = new java.util.ArrayDeque<BlockPos>();
        long[] ticks = {0, 0};
        bus.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) -> {
            BlockPos spawn = e.getServer().overworld().getSharedSpawnPos();
            left.addAll(List.of(spawn, spawn.offset(3000, 0, 2000)));
        });
        bus.addListener((ServerTickEvent.Post e) -> {
            if (left.isEmpty()) return;
            ServerLevel level = e.getServer().overworld();
            ServerPlayer p = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            BlockPos from = left.peek();
            if (ticks[0]++ == 0) p.setPos(from.getX(), from.getY(), from.getZ());
            long t = System.nanoTime();
            for (Place place : Place.values()) if (place != Place.CRADLE) to(p, place);
            step(p);
            ticks[1] = Math.max(ticks[1], System.nanoTime() - t);
            boolean searching = !SEARCHES.getOrDefault(p.getUUID(), Map.of()).isEmpty();
            if (searching && ticks[0] < 6000) return;
            for (Place place : Place.values()) {
                if (place == Place.CRADLE) continue;
                GlobalPos at = Guidance.recall(p, place.key());
                String all = check(level, from, place);
                boolean same = at != null && all.contains(" at " + at.pos().toShortString() + ",");
                AllClear.LOGGER.info("[WAYCHECK] {} from {} {}: arrow {}; {}", same ? "OK" : "WRONG", from.toShortString(), place, at == null ? "none" : at.pos().toShortString(), all);
                StoryEvents.data(p).remove(place.key());
            }
            AllClear.LOGGER.info("[WAYCHECK] took {} ticks, the slowest {} ms", ticks[0], ticks[1] / 1000000);
            SEARCHES.clear();
            ticks[0] = ticks[1] = 0;
            left.poll();
            if (left.isEmpty()) e.getServer().halt(false);
        });
    }

    /** The same search in one go, for tools/way-check.sh: what is found, what it is, and the longest one spot held the server up. */
    public static String check(ServerLevel level, BlockPos from, Place place) {
        List<Spot> all = spots(level, from, place);
        long worst = 0;
        int tried = 0;
        for (Spot spot : all) {
            long t = System.nanoTime();
            tried++;
            StructureStart start = maybe(level, spot) ? start(level.getChunk(spot.chunk.x, spot.chunk.z, ChunkStatus.STRUCTURE_STARTS), spot) : null;
            worst = Math.max(worst, System.nanoTime() - t);
            if (start == null) continue;
            BlockPos at = middle(place, start);
            if (place == Place.SILO && start.getPieces().stream().noneMatch(p -> p.toString().contains("portal_room"))) return "NONE: a silo with no portal room at " + at.toShortString();
            return "FOUND " + level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure()) + " at " + at.toShortString() + ", " + (int) flat(from, at)
                    + " blocks, spot " + tried + " of " + all.size() + ", slowest spot " + worst / 1000000 + " ms";
        }
        return "NONE in " + all.size() + " spots, slowest " + worst / 1000000 + " ms";
    }

    private static void found(ServerPlayer p, Place place, ChunkPos chunk, BlockPos at) {
        Guidance.remember(p, place.key(), GlobalPos.of(Level.OVERWORLD, at));
        if (place == Place.HOLD) StoryEvents.data(p).putLong(HOLD_CHUNK, chunk.toLong());
        AllClear.LOGGER.info("[STORY] the way to the nearest {} for {}: {}", place, p.getGameProfile().getName(), at);
    }

    /** What to point at: a silo's portal room, or the piece the rest grew from. A hold's height is left out: it stands on the ground. */
    private static BlockPos middle(Place place, StructureStart start) {
        StructurePiece best = start.getPieces().get(0);
        if (place == Place.SILO) for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces.PortalRoom
                    || piece.toString().contains("portal_room")) best = piece;
        }
        BlockPos c = best.getBoundingBox().getCenter();
        return place == Place.HOLD ? c.atY(0) : c;
    }

    // ---------------------------------------------------------------- places this mod builds

    /** A spot in one of our own buildings, given in the frame it was drawn in; null if this world has no such building there. */
    @Nullable
    static GlobalPos spot(ServerLevel level, ChunkPos chunk, String structure, int x, int y, int z) {
        BuildPiece piece = piece(level, chunk, structure);
        return piece == null ? null : GlobalPos.of(level.dimension(), piece.origin().offset(new BlockPos(x, y, z).rotate(piece.rot())));
    }

    /** Read once each: the cards ask several times a second, from anywhere. */
    private static final Map<String, java.util.Optional<BuildPiece>> PIECES = new HashMap<>();

    @Nullable
    private static BuildPiece piece(ServerLevel level, ChunkPos chunk, String structure) {
        String key = level.dimension().location() + "/" + structure + "/" + chunk;
        var known = PIECES.get(key);
        if (known == null) PIECES.put(key, known = java.util.Optional.ofNullable(read(level, chunk, structure)));   // not computeIfAbsent: loading a chunk may run other tasks
        return known.orElse(null);
    }

    @Nullable
    private static BuildPiece read(ServerLevel level, ChunkPos chunk, String structure) {
        Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceKey.create(Registries.STRUCTURE, AllClear.id(structure)));
        if (s == null) return null;
        StructureStart start = level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(s);
        return start != null && start.isValid() && start.getPieces().get(0) instanceof BuildPiece b ? b : null;
    }

    /** A spot in one of the places a world has one of: the place itself if its rooms can't be read, null if it has none. */
    @Nullable
    private static GlobalPos inside(ServerLevel level, String anchor, String structure, int x, int y, int z) {
        return Anchors.get(level.getSeed(), anchor).map(c -> {
            GlobalPos at = spot(level, c, structure, x, y, z);
            return at != null ? at : GlobalPos.of(level.dimension(), c.getMiddleBlockPosition(64));
        }).orElse(null);
    }

    /** A spot in the settlement. */
    @Nullable
    static GlobalPos settlement(ServerPlayer p, int x, int y, int z) {
        ServerLevel level = p.server.overworld();
        return inside(level, Anchors.SETTLEMENT, "settlement", x, y, z);
    }

    /** A spot in the facility, from anywhere in the world. */
    @Nullable
    static GlobalPos facility(ServerPlayer p, int x, int y, int z) {
        ServerLevel level = p.server.overworld();
        return inside(level, Anchors.FACILITY, "facility", x, y, z);
    }

    /** A spot in the bunker the player is in, or else the one they were told about; that bunker itself if its rooms are not known. */
    @Nullable
    static GlobalPos bunker(ServerPlayer p, int x, int y, int z) {
        ServerLevel level = p.server.overworld();
        if (p.level() == level) {
            var s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Keystone.BUNKER);
            var start = s == null ? StructureStart.INVALID_START : level.structureManager().getStructureWithPieceAt(p.blockPosition(), s);
            if (start.isValid()) return spot(level, start.getChunkPos(), "bunker", x, y, z);
        }
        GlobalPos told = Guidance.recall(p, Guidance.BUNKER_KEY);
        if (told == null || told.dimension() != Level.OVERWORLD) return told;
        GlobalPos at = spot(level, new ChunkPos(told.pos()), "bunker", x, y, z);
        return at == null ? told : at;
    }
}

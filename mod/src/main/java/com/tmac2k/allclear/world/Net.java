package com.tmac2k.allclear.world;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RadioBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModItems;
import com.tmac2k.allclear.registry.RelayParts;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.Scenes;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryEvents;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Designs;
import com.tmac2k.allclear.worldgen.design.NetBooks;
import com.tmac2k.allclear.worldgen.design.NetKit;
import com.tmac2k.allclear.worldgen.design.NetStations;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

/**
 * Line of Sight, slice C: the net. Five ground stations people built before the war and left forty years ago, out
 * through the middle chapters, each put right by hand and each with its own verb:
 * <ol>
 *   <li>the field repeater: fit a battery and a signal board;</li>
 *   <li>the rooftop relay: climb a ruined building and throw the breaker;</li>
 *   <li>the wilderness tower: start the generator and stay with it while the Restless come to the noise;</li>
 *   <li>the microwave station: wind one dish round until the far one lights;</li>
 *   <li>the regional exchange: a dark bunker, a set that still listens.</li>
 * </ol>
 * Restoring station n sets the world key {@code net_station_<n>} and awards the story event of the same name to
 * everyone there (and to anyone who walks up later). Its lamps and cable runs come on amber, a light shows at its
 * mast from far off, and it turns amber on the net map, which the first restored station hands over.
 *
 * <p>The stations are raised in loaded chunks, as the toppled pylons are ({@link Waypoints}), so old worlds get
 * them too. They are required, so a spot that's built on or under water is searched round wider, not skipped.
 */
public final class Net {
    private Net() {}

    public static final int COUNT = 5;
    /** World key and story event: this plus the station number, 1 to {@link #COUNT}. */
    public static final String KEY = "net_station_";
    /** Blocks from the crash site to each station. */
    public static final int[] DISTANCE = {350, 700, 1100, 1500, 1900};
    /** The chapter that sends the player after each station (hints wait for it; the station is there regardless). */
    static final int[] CHAPTER = {1, 3, 3, 4, 5};
    /** Slot 5 is the microwave hop's far dish: part of station 4, with its own anchor. */
    public static final int FAR = 5, SLOTS = 6;
    public static final String FAR_ANCHOR = "station_4_far";
    static final String[] DESIGN = {NetStations.Repeater.NAME, NetStations.Rooftop.NAME, NetStations.Tower.NAME, NetStations.Dish.NAME,
        NetStations.Exchange.NAME, NetStations.Dish.NAME};
    static final int[] RADIUS = {NetStations.Repeater.RADIUS, NetStations.Rooftop.RADIUS, NetStations.Tower.RADIUS, NetStations.Dish.RADIUS,
        NetStations.Exchange.RADIUS, NetStations.Dish.RADIUS};
    static final int[][] TOP = {NetStations.Repeater.TOP, NetStations.Rooftop.TOP, NetStations.Tower.TOP, NetStations.Dish.TOP,
        NetStations.Exchange.TOP, NetStations.Dish.TOP};
    /** How close a player comes for a station to be found, and to be counted as there when it comes back. */
    public static final int FIND = 40, PRESENT = 64;
    /** The generator: how long it runs to charge the bank, how near somebody must stay, how long it forgives. */
    public static int holdTicks = 1800;
    public static final int HOLD_REACH = 20, HOLD_AWAY = 100;
    /** World keys the net sets beside its stations': the amber bearing, the big dish's position. */
    public static final String AMBER_KEY = "net_amber_bearing", HORIZON_KEY = "horizon_known", HORIZON_ANCHOR = "horizon";
    /** Tests switch the automatic raising off, and place stations where they want them. */
    public static boolean autoRaise = true;

    public static final DeferredItem<Item> MAP = ModItems.ITEMS.register("net_map",
            () -> new com.tmac2k.allclear.item.NetMapItem(new Item.Properties().stacksTo(1)));

    public static String anchor(int n) {
        return "station_" + n;
    }

    private static String anchorOf(int slot) {
        return slot == FAR ? FAR_ANCHOR : anchor(slot + 1);
    }

    public static void register(IEventBus modBus, IEventBus bus) {
        // The designs go in once blocks exist (the other designs hold block states in their statics).
        bus.addListener((net.neoforged.neoforge.event.server.ServerAboutToStartEvent e) -> {
            Designs.register(NetStations.Repeater.NAME, new NetStations.Repeater());
            Designs.register(NetStations.Rooftop.NAME, new NetStations.Rooftop());
            Designs.register(NetStations.Tower.NAME, new NetStations.Tower());
            Designs.register(NetStations.Dish.NAME, new NetStations.Dish());
            Designs.register(NetStations.Exchange.NAME, new NetStations.Exchange());
        });
        modBus.addListener(Net::registerPayloads);
        bus.addListener(Net::onServerTick);
        bus.addListener(Net::onRightClick);
        bus.addListener(Net::onBreak);
        bus.addListener(Net::onDetonate);

        bus.addListener(Net::onPiston);
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) sync(p, false); });
        bus.addListener((ServerStoppedEvent e) -> { STEWARD_SITES.clear(); serverStopped(); });
    }

    /** The server went down: nothing is running any more. What was running is in the saved state, and is put right on the way back up. */
    public static void serverStopped() {
        stopHold();
        SPARKS.clear();          // lamps still to come on are owed (Data.unlit) and are finished on the way back up
        sparking = 0;
        bootUntil = 0;
    }

    // ---------------------------------------------------------------- public state

    /** How many stations have been restored in this world. */
    public static int restored(ServerLevel level) {
        return AllClearState.get(level).keysStarting(KEY).size();
    }

    public static boolean isRestored(ServerLevel level, int n) {
        return AllClearState.get(level).has(KEY + n);
    }

    /** Where station n stands: its origin once raised, else where it is being looked for (its anchor, or further out if that ground was taken) at y 0; null if unknown. */
    @Nullable
    public static BlockPos position(ServerLevel level, int n) {
        if (n < 1 || n > COUNT) return null;
        return slotPosition(level, n - 1);
    }

    @Nullable
    private static BlockPos slotPosition(ServerLevel level, int slot) {
        Data d = Data.get(level);
        if (d.site[slot] != null) return d.site[slot];
        if (d.moved[slot] != null) return d.moved[slot];
        return Anchors.block(level.getServer().overworld().getSeed(), anchorOf(slot)).orElse(null);
    }

    /** The painted pad beside the rooftop relay, once that relay is back: somewhere the lighter can be sent. */
    public static Optional<BlockPos> landing(ServerLevel level) {
        BlockPos site = Data.get(level).site[1];
        if (site == null || !isRestored(level, 2)) return Optional.empty();
        int[] l = NetStations.Rooftop.LANDING;
        return Optional.of(site.offset(l[0], l[1], l[2]));
    }

    /** The first free block over the ground at a column, as the stations measure it. */
    public static BlockPos ground(ServerLevel level, int x, int z) {
        return Waypoints.ground(level, x, z);
    }

    /** Every pad the net has lit for a landing: the relay office's once the relay is back, the tower's once its bank is up. */
    public static List<BlockPos> landings(ServerLevel level) {
        List<BlockPos> out = new ArrayList<>();
        Data d = Data.get(level);
        int[] roof = NetStations.Rooftop.LANDING, tower = NetStations.Tower.LANDING;
        if (d.site[1] != null && isRestored(level, 2)) out.add(d.site[1].offset(roof[0], roof[1], roof[2]));
        if (d.site[2] != null && isRestored(level, 3)) out.add(d.site[2].offset(tower[0], tower[1], tower[2]));
        return out;
    }

    /** The same pads by the name on the lighter's plate. */
    public static Map<String, BlockPos> pads(ServerLevel level) {
        Map<String, BlockPos> out = new LinkedHashMap<>();
        Data d = Data.get(level);
        int[] roof = NetStations.Rooftop.LANDING, tower = NetStations.Tower.LANDING;
        if (d.site[1] != null && isRestored(level, 2)) out.put("COUNTY RELAY", d.site[1].offset(roof[0], roof[1], roof[2]));
        if (d.site[2] != null && isRestored(level, 3)) out.put("TOWER 3", d.site[2].offset(tower[0], tower[1], tower[2]));
        return out;
    }

    private static final Map<String, BlockPos> STEWARD_SITES = new LinkedHashMap<>();

    /** Marks one of STEWARD's sites on the net map, in cyan, under {@code name} (a lang key {@code net.allclear.site.<name>}, or shown as given). */
    public static void steward(String name, BlockPos pos) {
        if (!pos.equals(STEWARD_SITES.put(name, pos.immutable()))) stewardNew = true;      // sent to the clients on the next second
    }

    /** Takes a site off STEWARD's list (it is going back on under another name). */
    public static void unsteward(String name) {
        if (STEWARD_SITES.remove(name) != null) stewardNew = true;
    }
    private static boolean stewardNew;
    /** When the changeover was last thrown in this session: its amber trail is on its way, and is not to be lit all at once as one owed since a restart is. */
    private static long feedAt = Long.MIN_VALUE / 2;

    /** Whether (x, z) is within {@code r} blocks of a station's anchor: nothing else should be put there. */
    public static boolean near(long seed, int x, int z, int r) {
        for (int slot = 0; slot < SLOTS; slot++) {
            Optional<BlockPos> a = Anchors.block(seed, anchorOf(slot));
            if (a.isPresent() && Math.hypot(a.get().getX() - x, a.get().getZ() - z) < r + RADIUS[slot]) return true;
        }
        return false;
    }

    /** Whether (x, z) is within {@code r} blocks of where a station really stands (or is being looked for): for anything that runs in a live world. */
    public static boolean nearStation(ServerLevel level, int x, int z, int r) {
        for (int slot = 0; slot < SLOTS; slot++) {
            BlockPos a = slotPosition(level.getServer().overworld(), slot);
            if (a != null && Math.hypot(a.getX() - x, a.getZ() - z) < r + RADIUS[slot]) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- where they go

    /**
     * Adds the stations' anchors to a world's anchor map where they are missing; true if any were added. Worked out
     * from the seed and the crash site alone, with a random of its own, so no older site moves and an old world gets
     * the same spots a new one would. Station 1 lies away from the settlement.
     */
    public static boolean anchors(ServerLevel overworld, Map<String, ChunkPos> m) {
        ChunkPos crashChunk = m.get(Anchors.CRASH_SITE);
        if (crashChunk == null) return false;
        BlockPos crash = mid(crashChunk);
        ChunkPos settleChunk = m.get(Anchors.SETTLEMENT);
        BlockPos settlement = settleChunk == null ? null : mid(settleChunk);
        java.util.Random r = new java.util.Random(overworld.getSeed() ^ 0x4E45545F53544EL);
        double away = settlement == null ? r.nextDouble() * Math.PI * 2
                : Math.atan2(settlement.getZ() - crash.getZ(), settlement.getX() - crash.getX()) + Math.PI;
        double base = r.nextDouble() * Math.PI * 2;
        boolean added = false;
        for (int n = 0; n < COUNT; n++) {
            double jitter = r.nextDouble() - 0.5;
            double angle = n == 0 ? away + jitter * Math.PI * 0.7 : base + n * Math.PI * 0.8 + jitter * 0.5;
            String name = anchor(n + 1);
            if (m.containsKey(name)) continue;
            BlockPos at = null;
            for (int turn = 0; turn < 8 && at == null; turn++) {
                // Station 1 swings a little either side of "away"; the rest walk on round the compass.
                double swing = n == 0 ? ((turn & 1) == 0 ? 1 : -1) * 0.3 * ((turn + 1) / 2) : turn * 0.5;
                BlockPos want = offset(crash, angle + swing, DISTANCE[n]);
                BlockPos found = n == 3 ? highGround(overworld, want, 128) : dryLand(overworld, want, 192);
                if (found == null || !clearOfSites(found, m, name)) continue;
                // Station 1 is never out toward the settlement: no nearer to it than the crash site is.
                if (n == 0 && settlement != null && flat(found, settlement) < flat(crash, settlement)) continue;
                at = found;
            }
            if (at == null) at = offset(crash, n == 0 ? away : angle, DISTANCE[n]);
            m.put(name, new ChunkPos(at));
            added = true;
        }
        if (!m.containsKey(FAR_ANCHOR)) {
            BlockPos near = mid(m.get(anchor(4)));
            BlockPos best = null;
            int bestH = Integer.MIN_VALUE;
            double start = r.nextDouble() * Math.PI * 2;
            for (int k = 0; k < 16; k++)
                for (int d : new int[] {176, 200, 224}) {
                    BlockPos c = mid(new ChunkPos(offset(near, start + k * Math.PI / 8, d)));
                    double gap = Math.hypot(c.getX() - near.getX(), c.getZ() - near.getZ());
                    if (gap < 152 || gap > 248 || !dry(overworld, c)) continue;
                    int h = height(overworld, c);
                    if (h > bestH) { bestH = h; best = c; }
                }
            if (best == null) best = mid(new ChunkPos(offset(near, start, 200)));
            m.put(FAR_ANCHOR, new ChunkPos(best));
            added = true;
        }
        if (added) AllClear.LOGGER.info("Net stations for seed {}: {}", overworld.getSeed(),
                m.entrySet().stream().filter(e -> e.getKey().startsWith("station_")).toList());
        return added;
    }

    /** How far a station keeps from the crash site, the settlement, the facility, the bunker by the crash, and another station. */
    static final int KEEP_CRASH = 240, KEEP_SETTLEMENT = 260, KEEP_FACILITY = 200, KEEP_BUNKER = 160, KEEP_STATION = 200;

    private static double flat(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** Whether {@code p} keeps its distance from every site in the anchor map {@code m} ({@code self} excepted, and the two ends of the hop from each other). */
    static boolean clearOfSites(BlockPos p, Map<String, ChunkPos> m, String self) {
        for (Map.Entry<String, ChunkPos> e : m.entrySet()) {
            String name = e.getKey();
            if (name.equals(self)) continue;
            int keep = name.equals(Anchors.CRASH_SITE) ? KEEP_CRASH : name.equals(Anchors.SETTLEMENT) ? KEEP_SETTLEMENT : name.equals(Anchors.FACILITY) ? KEEP_FACILITY
                    : name.equals(Anchors.NEAR_BUNKER) ? KEEP_BUNKER : name.startsWith("station_") ? KEEP_STATION : 0;
            if (keep == 0) continue;
            boolean hop = name.equals(FAR_ANCHOR) && self.equals(anchor(4)) || name.equals(anchor(4)) && self.equals(FAR_ANCHOR);
            if (hop) continue;
            if (flat(p, mid(e.getValue())) < keep) return false;
        }
        return true;
    }

    private static BlockPos mid(ChunkPos c) {
        return new BlockPos(c.getMiddleBlockX(), 0, c.getMiddleBlockZ());
    }

    private static BlockPos offset(BlockPos p, double angle, int distance) {
        return p.offset((int) Math.round(Math.cos(angle) * distance), 0, (int) Math.round(Math.sin(angle) * distance));
    }

    private static int height(ServerLevel level, BlockPos p) {
        return level.getChunkSource().getGenerator().getBaseHeight(p.getX(), p.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState());
    }

    /** Dry land by biome and by the terrain itself: no sea, river or beach, and no standing water over the spot. */
    private static boolean dry(ServerLevel level, BlockPos p) {
        var source = level.getChunkSource();
        var biome = source.getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(p.getX()), QuartPos.fromBlock(64), QuartPos.fromBlock(p.getZ()),
                source.randomState().sampler());
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) return false;
        return source.getGenerator().getBaseHeight(p.getX(), p.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, source.randomState()) <= height(level, p);
    }

    /** The nearest dry spot to {@code start}, out in 32-block rings; null if there is none within {@code radius}. */
    @Nullable
    private static BlockPos dryLand(ServerLevel level, BlockPos start, int radius) {
        for (int ring = 0; ring * 32 <= radius; ring++)
            for (int dx = -ring; dx <= ring; dx++)
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    BlockPos p = start.offset(dx * 32, 0, dz * 32);
                    if (dry(level, p)) return p;
                }
        return null;
    }

    /** The highest dry spot within {@code radius} of {@code start} (a dish wants a hill); null if none is dry. */
    @Nullable
    private static BlockPos highGround(ServerLevel level, BlockPos start, int radius) {
        BlockPos best = null;
        int bestH = Integer.MIN_VALUE;
        for (int dx = -radius; dx <= radius; dx += 32)
            for (int dz = -radius; dz <= radius; dz += 32) {
                BlockPos p = start.offset(dx, 0, dz);
                if (!dry(level, p)) continue;
                int h = height(level, p);
                if (h > bestH) { bestH = h; best = p; }
            }
        return best;
    }

    // ---------------------------------------------------------------- raising them

    private static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long t = event.getServer().getTickCount();
        if (autoRaise && t % 40 == 7) raiseLoaded(level);
        if (t % 20 == 11) {
            for (ServerPlayer p : level.players()) visit(p);
            catchUp(level);
            if (stewardNew || listedUntil > 0 && level.getGameTime() >= listedUntil) {
                stewardNew = false;
                if (level.getGameTime() >= listedUntil) listedUntil = 0;
                syncAll(level);
            }
            Data d = Data.get(level);
            // Left on its mark over a restart: the tone picks up again.
            if (markSince < 0 && d.site[3] != null && d.step == d.target && !isRestored(level, 4) && level.isLoaded(d.site[3])) markSince = level.getGameTime();
        }
        tickSparks(level);
        tickHold(level);
        tickHop(level);
    }

    /** Looks for ground for each station not yet placed whose search area is loaded. */
    public static void raiseLoaded(ServerLevel level) {
        Data d = Data.get(level);
        long seed = level.getSeed();
        for (int slot = 0; slot < SLOTS; slot++) {
            if (d.site[slot] != null) continue;
            Optional<BlockPos> a = Anchors.block(seed, anchorOf(slot));
            if (a.isEmpty()) continue;
            if (slot == 3 && Anchors.block(seed, FAR_ANCHOR).isEmpty()) continue;
            BlockPos centre = d.moved[slot] != null ? d.moved[slot] : a.get();
            if (slot == FAR) {
                // The far dish goes where the near one can see it: if the near end has moved off, the far end is paired with it again.
                BlockPos near = slotPosition(level, 3);
                if (near != null && (flat(centre, near) < HOP_MIN || flat(centre, near) > HOP_MAX)) {
                    relocate(level, d, FAR, a.get());
                    centre = d.moved[FAR] != null ? d.moved[FAR] : centre;
                }
            }
            tryRaise(level, slot, centre, a.get());
        }
    }

    /** Looks this many times round one centre, a little wider each time, before the search moves somewhere else. */
    static final int TRIES = 6;
    /** The search and the station together never need more than this much loaded each way, so a short view distance still raises them. */
    static final int LOADED = 72;
    /** After this many moves the search stops being particular: the best dry ground nobody lives on is taken, ruins and slopes and all. */
    public static final int MOVES = 18;
    /** How far apart the two ends of the hop may stand. */
    public static final int HOP_MIN = 130, HOP_MAX = 280;

    /**
     * One look for ground for station {@code slot} round {@code centre}; true if it was raised. A station is never
     * put on ground somebody has built on, lives on or that holds another structure, and never in water: when every
     * spot round the centre is refused {@link #TRIES} times over, the search moves ({@link #relocate}) and goes on
     * from there, for as long as it takes. {@code home} is the station's anchor, which the moves are measured from.
     */
    public static boolean tryRaise(ServerLevel level, int slot, BlockPos centre, BlockPos home) {
        Data d = Data.get(level);
        int search = Math.max(8, Math.min(16 + 16 * Math.min(3, d.tries[slot] / 2), LOADED - RADIUS[slot] - 8));
        int r = search + RADIUS[slot] + 8;
        if (!level.hasChunksAt(centre.getX() - r, centre.getZ() - r, centre.getX() + r, centre.getZ() + r)) return false;
        boolean lenient = d.shift[slot] >= MOVES;
        BlockPos site = site(level, centre, slot, search, lenient);
        if (site != null) {
            if (lenient) AllClear.LOGGER.info("Net station {}: no clear ground after {} moves; taking the best dry ground nobody lives on", anchorOf(slot), d.shift[slot]);
            place(level, slot, site);
            return true;
        }
        d.tries[slot]++;
        if (d.tries[slot] == 1) AllClear.LOGGER.info("Net station {}: no free ground within {} of {}", anchorOf(slot), search, centre);
        if (d.tries[slot] >= TRIES) relocate(level, d, slot, home);
        d.setDirty();
        return false;
    }

    /**
     * Every spot round the present centre is taken: the search for station {@code slot} moves to a new centre, a
     * different bearing from {@code home} each time and further out every sixth move, keeping clear of the other
     * sites. The two ends of the hop stay within sight of each other. Saved, so a restart goes on from here.
     */
    public static void relocate(ServerLevel level, Data d, int slot, BlockPos home) {
        long seed = level.getServer().overworld().getSeed();
        // The hop: the far dish is always sited round the near one, wherever that has got to; the near one round the far one only once that stands.
        BlockPos pin = slot == FAR ? slotPosition(level, 3) : slot == 3 ? d.site[FAR] : null;
        d.tries[slot] = 0;
        for (int attempt = 0; attempt < 48; attempt++) {
            int k = ++d.shift[slot];
            int ring = (k - 1) / 6;
            double bearing = k * 2.399963 + (seed & 1023) * 0.00614;
            // Rings out from home, further every sixth move, coming back in once the search has stopped being particular so the walk stays short.
            BlockPos c = pin != null ? offset(pin, bearing, 150 + (k * 37) % 101) : offset(home, bearing, 96 + 48 * (ring % (MOVES / 6)));
            if (!inBorder(level, c, RADIUS[slot] + LOADED) || !dryCheck.test(level, c)) continue;
            // Keep-outs hold while there is a choice; when nothing passes them, only the crash site's is kept.
            if (attempt < 24 ? !clearOfOthers(level, slot, c) : crashNear(level, c)) continue;
            d.moved[slot] = c.atY(0);
            AllClear.LOGGER.info("Net station {}: no ground there; now looking round {} (move {})", anchorOf(slot), c.toShortString(), k);
            syncAll(level);
            return;
        }
        AllClear.LOGGER.info("Net station {}: nowhere dry inside the border to move to; staying on {}", anchorOf(slot), d.moved[slot] != null ? d.moved[slot].toShortString() : home.toShortString());
    }

    /** Whether a new centre is on dry land, read from the generator (no chunks). Tests replace it: a flat test world has no such thing as a coast. */
    public static java.util.function.BiPredicate<ServerLevel, BlockPos> dryCheck = Net::dry;

    /** Whether a station centred on {@code c} and everything it needs loaded lies inside the world border. */
    static boolean inBorder(ServerLevel level, BlockPos c, int margin) {
        var border = level.getWorldBorder();
        return border.isWithinBounds(c.getX() - margin, c.getZ() - margin) && border.isWithinBounds(c.getX() + margin, c.getZ() + margin);
    }

    private static boolean crashNear(ServerLevel level, BlockPos c) {
        Optional<BlockPos> a = Anchors.block(level.getServer().overworld().getSeed(), Anchors.CRASH_SITE);
        return a.isPresent() && flat(c, a.get()) < KEEP_CRASH;
    }

    /** Whether a new centre for {@code slot} keeps clear of the crash site, STEWARD's places and the other stations, as the anchors do. */
    private static boolean clearOfOthers(ServerLevel level, int slot, BlockPos c) {
        long seed = level.getServer().overworld().getSeed();
        String[] names = {Anchors.CRASH_SITE, Anchors.SETTLEMENT, Anchors.FACILITY, Anchors.NEAR_BUNKER};
        int[] keep = {KEEP_CRASH, KEEP_SETTLEMENT, KEEP_FACILITY, KEEP_BUNKER};
        for (int i = 0; i < names.length; i++) {
            Optional<BlockPos> a = Anchors.block(seed, names[i]);
            if (a.isPresent() && flat(c, a.get()) < keep[i]) return false;
        }
        for (int o = 0; o < SLOTS; o++) {
            if (o == slot || (slot == 3 && o == FAR) || (slot == FAR && o == 3)) continue;
            BlockPos at = slotPosition(level, o);
            if (at != null && flat(c, at) < KEEP_STATION) return false;
        }
        // The big dish and its valley, wherever it was sited (or is meant to be).
        Optional<BlockPos> horizon = Anchors.block(seed, HORIZON_ANCHOR);
        if (horizon.isPresent() && flat(c, horizon.get()) < KEEP_HORIZON) return false;
        return !com.tmac2k.allclear.story.Horizon.near(level, c, KEEP_HORIZON);
    }

    static final int KEEP_HORIZON = 320;

    /**
     * The best free ground for a station within {@code search} blocks of {@code p}: dry, as level as can be found (a
     * dish likes it high), with its whole footprint {@link #free}. The first free block over the ground, or null
     * when every spot is refused. Nothing overrides a refusal.
     */
    @Nullable
    public static BlockPos site(ServerLevel level, BlockPos p, int slot, int search) {
        return site(level, p, slot, search, false);
    }

    /** With {@code lenient}, the fallback once the bounded search has run out: built-on ground, ruins and the wider clearances no longer refuse a spot; water, lived-in chunks and anybody's containers still do. */
    @Nullable
    public static BlockPos site(ServerLevel level, BlockPos p, int slot, int search, boolean lenient) {
        int reach = RADIUS[slot] * 2 / 3;
        List<BlockPos> spots = new ArrayList<>();
        Map<BlockPos, Double> scores = new java.util.HashMap<>();
        for (int dx = -search; dx <= search; dx += 8)
            for (int dz = -search; dz <= search; dz += 8) {
                BlockPos g = Waypoints.ground(level, p.getX() + dx, p.getZ() + dz);
                if (wet(level, g)) continue;
                int lo = g.getY(), hi = g.getY();
                boolean wetNear = false;
                for (int[] o : new int[][] {{reach, 0}, {-reach, 0}, {0, reach}, {0, -reach}, {reach / 2, reach / 2}, {-reach / 2, -reach / 2}, {reach / 2, -reach / 2}, {-reach / 2, reach / 2}}) {
                    BlockPos q = Waypoints.ground(level, g.getX() + o[0], g.getZ() + o[1]);
                    lo = Math.min(lo, q.getY());
                    hi = Math.max(hi, q.getY());
                    wetNear |= wet(level, q);
                }
                if (wetNear) continue;
                double score = (hi - lo) * 4 + Math.hypot(dx, dz) * 0.2;
                if (slot == 3 || slot == FAR) score -= g.getY() * 1.5;
                if (slot == 0 || slot == 4) score -= g.getY() * 0.5;          // rising open ground, so they show
                spots.add(g);
                scores.put(g, score);
            }
        spots.sort(java.util.Comparator.comparingDouble(scores::get));
        for (BlockPos g : spots) if (free(level, g, slot, lenient)) return g;
        return null;
    }

    private static boolean wet(ServerLevel level, BlockPos g) {
        return !level.getFluidState(g).isEmpty() || !level.getFluidState(g.below()).isEmpty();
    }

    /**
     * Whether station {@code slot} could stand with its origin at {@code g} and harm nothing: nobody has lived
     * there, no chest, bed, furnace or other block entity stands in its footprint (down to its cellars), no
     * structure has a piece there, the ground is the world's own and not somebody's floor, road or wall, and there
     * is no water under its working parts and next to none round them.
     */
    public static boolean free(ServerLevel level, BlockPos g, int slot) {
        return free(level, g, slot, false);
    }

    public static boolean free(ServerLevel level, BlockPos g, int slot, boolean lenient) {
        int r = RADIUS[slot], reach = r * 2 / 3;
        if (!inBorder(level, g, r + 8)) return false;
        // The repeater and the exchange are small: they keep 48 blocks from anything built, so they aren't lost at the foot of a ruin.
        int apart = lenient ? r : slot == 0 || slot == 4 ? Math.max(r, 48) : r;
        if (Waypoints.inhabited(level, g, r) || occupied(level, g, apart, slot == 4 ? 20 : 8)) return false;
        if (apart > r)
            for (int dx = -apart; dx <= apart; dx += 12)
                for (int dz = -apart; dz <= apart; dz += 12) {
                    if (!level.hasChunk((g.getX() + dx) >> 4, (g.getZ() + dz) >> 4)) continue;
                    BlockPos q = Waypoints.ground(level, g.getX() + dx, g.getZ() + dz);
                    if (built(level.getBlockState(q.below()))) return false;
                }
        if (slot == 1) {
            // The landing pad beside the relay office is never laid in water.
            int[] l = NetStations.Rooftop.LANDING;
            for (int[] o : new int[][] {{0, 0}, {3, 3}, {3, -3}, {-3, 3}, {-3, -3}})
                if (wet(level, Waypoints.ground(level, g.getX() + l[0] + o[0], g.getZ() + l[2] + o[1]))) return false;
        }
        int step = Math.max(3, r / 4), n = 0, wet = 0, built = 0;
        for (int dx = -r; dx <= r; dx += step)
            for (int dz = -r; dz <= r; dz += step) {
                BlockPos q = Waypoints.ground(level, g.getX() + dx, g.getZ() + dz);
                n++;
                if (wet(level, q)) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) <= reach) return false;
                    wet++;
                    continue;
                }
                if (lenient) continue;
                if (built(level.getBlockState(q.below())) || built(level.getBlockState(q))) built++;
                if (level.structureManager().getStructureWithPieceAt(q, (net.minecraft.core.Holder<net.minecraft.world.level.levelgen.structure.Structure> st) -> true).isValid()) return false;
                if (slot == 4 && level.structureManager().getStructureWithPieceAt(q.below(9), (net.minecraft.core.Holder<net.minecraft.world.level.levelgen.structure.Structure> st) -> true).isValid()) return false;
            }
        return built == 0 && wet * 10 <= n;
    }

    /** Whether a block entity stands within {@code r} blocks sideways of {@code p} and no more than {@code depth} below it. Bees and a pylon's cache don't count. */
    static boolean occupied(ServerLevel level, BlockPos p, int r, int depth) {
        for (int cx = (p.getX() - r) >> 4; cx <= (p.getX() + r) >> 4; cx++)
            for (int cz = (p.getZ() - r) >> 4; cz <= (p.getZ() + r) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (var e : chunk.getBlockEntities().entrySet()) {
                    BlockPos b = e.getKey();
                    if (Math.abs(b.getX() - p.getX()) > r || Math.abs(b.getZ() - p.getZ()) > r || b.getY() < p.getY() - depth) continue;
                    if (e.getValue() instanceof net.minecraft.world.level.block.entity.BeehiveBlockEntity) continue;
                    if (e.getValue().getPersistentData().getBoolean(Waypoints.CACHE_TAG)) continue;
                    return true;
                }
            }
        return false;
    }

    private static final String[] BUILT_NAMES = {"brick", "concrete", "plank", "polished", "smooth", "cut_", "tile", "glass", "dirt_path", "farmland", "cobble",
        "paving", "panel", "plating", "chiseled", "pillar", "wool", "carpet", "torch", "lantern", "rail", "bars", "door", "sign", "asphalt", "road"};

    /** Whether a block is something made and set down, by a player or a ruin, not ground the world grew. */
    public static boolean built(BlockState s) {
        if (s.isAir() || s.is(net.minecraft.tags.BlockTags.DIRT) || s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || s.is(net.minecraft.tags.BlockTags.SAND)
                || s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.TERRACOTTA)) return false;
        if (s.is(net.minecraft.tags.BlockTags.PLANKS) || s.is(net.minecraft.tags.BlockTags.STONE_BRICKS) || s.is(net.minecraft.tags.BlockTags.SLABS)
                || s.is(net.minecraft.tags.BlockTags.STAIRS) || s.is(net.minecraft.tags.BlockTags.WALLS) || s.is(net.minecraft.tags.BlockTags.FENCES)
                || s.is(net.minecraft.tags.BlockTags.WOOL) || s.is(net.minecraft.tags.BlockTags.IMPERMEABLE)) return true;
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock());
        if (id.getNamespace().equals(AllClear.MODID)) return true;
        if (id.getPath().contains("moss")) return false;                         // moss carpet, mossy boulders: the world grew those
        for (String name : BUILT_NAMES) if (id.getPath().contains(name)) return true;
        return false;
    }

    /** Builds station {@code slot} with its origin at {@code site} and remembers it. Lights it if it was already restored. */
    public static void place(ServerLevel level, int slot, BlockPos site) {
        Data d = Data.get(level);
        d.site[slot] = site.immutable();
        int variant = 0;
        if (slot == 3 || slot == FAR) {
            BlockPos near = slot == 3 ? site : slotPosition(level, 3), far = slot == FAR ? site : slotPosition(level, FAR);
            int target = near == null || far == null ? 0 : stepToward(near, far);
            if (slot == 3) {
                d.target = target;
                d.step = Math.floorMod(target + NetStations.Dish.LEFT_OFF, NetKit.DISH_STEPS);
                variant = target;
            } else {
                // The far end looks back down the hop.
                variant = NetKit.DISH_STEPS + Math.floorMod(target + NetKit.DISH_STEPS / 2, NetKit.DISH_STEPS);
                if (d.site[3] != null && d.target != target) retarget(level, d, target);
            }
        }
        d.setDirty();
        // What stood here from other mods before the build is the landscape; what is new after it is the station's plant.
        var before = foreignIn(level, site, slot);
        Builder.buildNow(level, DESIGN[slot], site, Rotation.NONE, site.asLong(), variant, RADIUS[slot]);
        for (var e : foreignIn(level, site, slot).long2ObjectEntrySet())
            if (before.get(e.getLongKey()) != e.getValue()) d.plant.put(e.getLongKey(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(e.getValue()).toString());
        d.setDirty();
        if (slot == 2 && !isRestored(level, 3)) rackMast(level, site);
        if (slot == 4 && !isRestored(level, 5)) {
            // One of them was left in the mess, where the last watch lived.
            int[] m = NetStations.Exchange.MESS;
            var r = com.tmac2k.allclear.registry.ModEntities.RESTLESS.get().create(level);
            if (r != null) {
                r.moveTo(site.getX() + m[0] + 0.5, site.getY() + m[1], site.getZ() + m[2] + 0.5, 270F, 0F);
                r.setPersistenceRequired();
                r.finalizeSpawn(level, level.getCurrentDifficultyAt(site), net.minecraft.world.entity.MobSpawnType.STRUCTURE, null);
                boolean in = level.addFreshEntity(r);
                AllClear.LOGGER.info("Net exchange: one Restless left in the mess ({})", in);
            }
        }
        AllClear.LOGGER.info("Net station {} raised at {}", anchorOf(slot), site);
        int n = slot == FAR ? 4 : slot + 1;
        if (isRestored(level, n)) light(level, slot);
        syncAll(level);
    }

    /** The far dish came up after the near one: the near end's mark moves to where the far end really stands. */
    private static void retarget(ServerLevel level, Data d, int target) {
        d.target = target;
        if (!isRestored(level, 4) && d.step == target) d.step = Math.floorMod(target + NetStations.Dish.LEFT_OFF, NetKit.DISH_STEPS);
        if (isRestored(level, 4)) d.step = target;
        drawDish(level, d.site[3], d.step, isRestored(level, 4));
        readout(level, d);
        dishLog(level, d);
    }

    /** The alignment log on the near end's lectern says the bearing the far end really stands on. */
    private static void dishLog(ServerLevel level, Data d) {
        BlockPos at = cell(d, 3, NetStations.Dish.LOG);
        if (at == null || !(level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) || !lectern.hasBook()) return;
        lectern.setBook(NetBooks.dish(d.target * 360 / NetKit.DISH_STEPS));
        lectern.setChanged();
    }

    /** The wheel step (of {@link NetKit#DISH_STEPS}) that looks from {@code from} toward {@code to}. */
    public static int stepToward(BlockPos from, BlockPos to) {
        double bearing = Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())));
        return Math.floorMod((int) Math.round(bearing / (360.0 / NetKit.DISH_STEPS)), NetKit.DISH_STEPS);
    }

    /**
     * Lights {@code slot} now if all of its ground is loaded, and if not remembers that it is owed: {@link #catchUp}
     * finishes the job when somebody comes near. Nothing is loaded to do it. The far dish turns its lit face too.
     */
    static void lightWhenLoaded(ServerLevel level, int slot) {
        Data d = Data.get(level);
        BlockPos site = d.site[slot];
        if (site == null) return;                        // place() lights a station raised after it was restored
        int r = RADIUS[slot], bit = 1 << slot;
        if (!level.hasChunksAt(site.getX() - r, site.getZ() - r, site.getX() + r, site.getZ() + r)) {
            if ((d.unlit & bit) == 0) {
                d.unlit |= bit;
                d.setDirty();
            }
            return;
        }
        light(level, slot);
        if (slot == FAR) drawDish(level, site, Math.floorMod(d.target + NetKit.DISH_STEPS / 2, NetKit.DISH_STEPS), true);
        if ((d.unlit & bit) != 0) {
            d.unlit ^= bit;
            d.setDirty();
        }
    }

    /** Tests switch the travelling of power off, so a restored station's lamps are simply lit. */
    public static boolean inOrder = true;

    /** The mast section racked in the hut: an item frame behind the bars, fixed, so the prize is seen long before it is won. */
    private static void rackMast(ServerLevel level, BlockPos site) {
        int[] f = NetStations.Tower.FRAME;
        BlockPos at = site.offset(f[0], f[1], f[2]);
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(at)).isEmpty()) return;
        var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, at, net.minecraft.core.Direction.WEST);
        frame.setItem(new ItemStack(RelayParts.MAST.get()), false);
        CompoundTag tag = frame.saveWithoutId(new CompoundTag());
        tag.putBoolean("Fixed", true);
        tag.putBoolean("Invulnerable", true);
        frame.load(tag);
        level.addFreshEntity(frame);
    }

    /** The bank is up: the bars over the mast let go and the frame is empty (the section itself comes out with {@link #eject}). */
    private static void openCage(ServerLevel level, Data d) {
        BlockPos cage = cell(d, 2, NetStations.Tower.CAGE), frameAt = cell(d, 2, NetStations.Tower.FRAME);
        for (int dy = 0; dy >= -1; dy--) if (level.getBlockState(cage.above(dy)).is(Blocks.IRON_BARS)) level.setBlock(cage.above(dy), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (var frame : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(frameAt))) frame.setItem(ItemStack.EMPTY, false);
        level.playSound(null, cage, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.5F, 0.6F);
    }

    /** One lamp or length of cable waiting its turn to come on. {@code slot} is set on the last of a station's, which clears what it is owed. */
    private record Spark(BlockPos pos, long due, int slot) {}

    private static final List<Spark> SPARKS = new ArrayList<>();
    /** Bit per slot whose lamps are coming on in order right now. */
    private static int sparking;

    /**
     * Power travels: every dead lamp and dark cable run of station {@code slot} comes on in order of its distance
     * from {@code from} (the cell somebody just worked), two blocks a tick after a second of nothing, each lamp with
     * its own soft click, and the mast's beacon last and loudest. With {@code only}, just what lies inside that box,
     * and no beacon. The station is owed its lamps until the last one is on, so a server that stops half way
     * finishes the job at once when it comes back.
     */
    static void lightInOrder(ServerLevel level, int slot, @Nullable BlockPos from, @Nullable net.minecraft.world.level.levelgen.structure.BoundingBox only) {
        Data d = Data.get(level);
        BlockPos site = d.site[slot];
        if (site == null) return;
        int r = RADIUS[slot], bit = 1 << slot;
        if (from == null || !level.hasChunksAt(site.getX() - r, site.getZ() - r, site.getX() + r, site.getZ() + r)) {
            if (only == null) lightWhenLoaded(level, slot);
            return;
        }
        long now = level.getGameTime();
        BlockPos top = site.offset(TOP[slot][0], TOP[slot][1], TOP[slot][2]);
        double furthest = 0;
        // The relay's power is watched going down the building: a block a tick there, two anywhere else. Its pad lamps come on last, one at a time.
        double pace = slot == 1 && only == null ? 1 : 0.5;
        int[] pad = NetStations.Rooftop.LANDING;
        List<BlockPos> padLamps = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = site.getX() - r; x <= site.getX() + r; x++)
            for (int z = site.getZ() - r; z <= site.getZ() + r; z++)
                for (int y = Math.max(level.getMinBuildHeight(), site.getY() - 16); y <= site.getY() + 48; y++) {
                    m.set(x, y, z);
                    if (only != null && !only.isInside(m)) continue;
                    if (!dark(level.getBlockState(m)) || m.equals(top)) continue;
                    if (slot == 1 && only == null && Math.abs(x - site.getX() - pad[0]) <= 4 && Math.abs(z - site.getZ() - pad[2]) <= 4 && y <= site.getY() + 3) {
                        padLamps.add(m.immutable());
                        continue;
                    }
                    double dist = Math.sqrt(m.distSqr(from));
                    furthest = Math.max(furthest, dist);
                    SPARKS.add(new Spark(m.immutable(), now + 20 + (long) (dist * pace), -1));
                }
        long last = now + 20 + (long) (furthest * pace);
        for (BlockPos lamp : padLamps) SPARKS.add(new Spark(lamp, last += 10, -1));
        if (only != null) return;
        d.unlit |= bit;
        d.setDirty();
        sparking |= bit;
        SPARKS.add(new Spark(top, last + 12, slot));
    }

    private static boolean dark(BlockState s) {
        return s.getBlock() instanceof CopperBulbBlock && !s.getValue(CopperBulbBlock.LIT) || s.is(ModBlocks.LIGHT_STRIP_DARK.get());
    }

    private static void tickSparks(ServerLevel level) {
        if (SPARKS.isEmpty()) return;
        long now = level.getGameTime();
        Data d = null;
        for (java.util.Iterator<Spark> it = SPARKS.iterator(); it.hasNext(); ) {
            Spark k = it.next();
            if (k.due() > now) continue;
            it.remove();
            if (level.isLoaded(k.pos())) {
                BlockState s = level.getBlockState(k.pos());
                boolean bulb = s.getBlock() instanceof CopperBulbBlock;
                turnOn(level, k.pos(), s);
                if (k.slot() >= 0) level.playSound(null, k.pos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 3F, 0.8F);
                else if (bulb) level.playSound(null, k.pos(), SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.7F, 1.1F);
            }
            if (k.slot() >= 0) {
                if (d == null) d = Data.get(level);
                sparking &= -1 ^ (1 << k.slot());
                if (k.slot() == FAR || k.slot() == 3 && isRestored(level, 4)) lightWhenLoaded(level, FAR);
                lightWhenLoaded(level, k.slot());       // anything the order missed, and what is owed is paid
                syncAll(level);
            }
        }
    }

    /** One dead lamp lit, one dark length of cable turned amber. */
    private static void turnOn(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.getBlock() instanceof CopperBulbBlock && !s.getValue(CopperBulbBlock.LIT)) level.setBlock(pos, s.setValue(CopperBulbBlock.LIT, true), Block.UPDATE_CLIENTS);
        else if (s.is(ModBlocks.LIGHT_STRIP_DARK.get())) {
            BlockState lit = ModBlocks.LIGHT_STRIPS.get("orange").get().defaultBlockState();
            for (var prop : s.getProperties()) lit = copy(s, lit, prop);
            level.setBlock(pos, lit, Block.UPDATE_CLIENTS);
        }
    }

    /** Whether station n's lamps are still coming on. */
    public static boolean lighting(int n) {
        return (sparking & (1 << (n - 1))) != 0;
    }

    /** Once a second: lamps still owed to a restored station, and a generator the server went down on. */
    public static void catchUp(ServerLevel level) {
        Data d = Data.get(level);
        if (d.unlit != 0) for (int slot = 0; slot < SLOTS; slot++) if ((d.unlit & (1 << slot)) != 0 && (sparking & (1 << slot)) == 0) lightWhenLoaded(level, slot);
        if (d.hold && !running) {
            // The engine was running when the world was last shut: it stopped with nobody by it. It stalls, as it would have.
            BlockPos engine = cell(d, 2, NetStations.Tower.ENGINE);
            if (engine == null || isRestored(level, 3)) {
                d.hold = false;
                d.setDirty();
            } else if (level.isLoaded(engine)) stall(level, d, engine);
        }
    }

    /** Lamps on, cable runs lit: every dead bulb and dark strip inside the station turns amber. */
    static void light(ServerLevel level, int slot) {
        BlockPos site = Data.get(level).site[slot];
        if (site == null) return;
        int r = RADIUS[slot];
        BlockState strip = ModBlocks.LIGHT_STRIPS.get("orange").get().defaultBlockState();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = site.getX() - r; x <= site.getX() + r; x++)
            for (int z = site.getZ() - r; z <= site.getZ() + r; z++) {
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                for (int y = Math.max(level.getMinBuildHeight(), site.getY() - 16); y <= site.getY() + 48; y++) {
                    BlockState s = level.getBlockState(m.set(x, y, z));
                    if (s.getBlock() instanceof CopperBulbBlock && !s.getValue(CopperBulbBlock.LIT)) level.setBlock(m, s.setValue(CopperBulbBlock.LIT, true), Block.UPDATE_CLIENTS);
                    else if (s.is(ModBlocks.LIGHT_STRIP_DARK.get())) {
                        BlockState lit = strip;
                        for (var prop : s.getProperties()) lit = copy(s, lit, prop);
                        level.setBlock(m, lit, Block.UPDATE_CLIENTS);
                    }
                }
            }
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, net.minecraft.world.level.block.state.properties.Property<T> p) {
        return to.hasProperty(p) ? to.setValue(p, from.getValue(p)) : to;
    }

    @Nullable
    private static BlockPos cell(Data d, int slot, int[] local) {
        return d.site[slot] == null ? null : d.site[slot].offset(local[0], local[1], local[2]);
    }

    // ---------------------------------------------------------------- finding them

    /** A player near a station: it is found, and anything knocked off it is put back; if it is already restored, they are counted in. Hints wait their turn. */
    public static void visit(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive() || p.serverLevel().dimension() != ServerLevel.OVERWORLD) return;
        ServerLevel level = p.serverLevel();
        Data d = Data.get(level);
        for (int slot = 0; slot < COUNT; slot++) {
            BlockPos site = d.site[slot];
            if (site == null || Waypoints.flatDistance(site, p.blockPosition()) > FIND || Math.abs(site.getY() - p.getY()) > 60) continue;
            int n = slot + 1;
            mend(level, d, slot);
            if (!d.found(slot)) {
                d.find(slot);
                syncAll(level);
            }
            if (isRestored(level, n)) award(p, n);
            else Thoughts.think(p, "net_found_" + n);
            // The plant floor of the relay office, where the floor went.
            if (slot == 1 && Math.abs(p.getY() - (site.getY() + NetStations.Rooftop.PLANT)) < 1.5 && Waypoints.flatDistance(site, p.blockPosition()) <= 6)
                Thoughts.think(p, "net_plank");
        }
        hintWhenDue(p);
    }

    /**
     * The dead stations this player's chapter has opened, nearest first: every one not yet restored, found or not
     * (a station somebody walked past still needs finding again by whoever has the part for it).
     */
    public static List<Integer> dead(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        int chapter = AllClearState.get(level).getChapter();
        List<Integer> out = new ArrayList<>();
        for (int slot = 0; slot < COUNT; slot++)
            if (!isRestored(level, slot + 1) && chapter >= CHAPTER[slot] && slotPosition(level, slot) != null) out.add(slot + 1);
        out.sort(java.util.Comparator.comparingDouble(n -> Waypoints.flatDistance(slotPosition(level, n - 1), p.blockPosition())));
        return out;
    }

    /** Once the short-range radio has been built and used, each dead station is pointed at once, nearest first, when the player's head is clear. */
    private static void hintWhenDue(ServerPlayer p) {
        if (!Story.has(p, "radio_called") || !Thoughts.idle(p)) return;
        int n = nextUntold(p);
        if (n == 0) return;
        CompoundTag data = StoryEvents.data(p);
        data.putInt("NetHinted", data.getInt("NetHinted") | (1 << n));
        bearingLine(p, n);
        Thoughts.think(p, "net_hint");
        sync(p, false);
    }

    /** The nearest dead station this player has not yet been pointed at, or 0. */
    static int nextUntold(ServerPlayer p) {
        int told = StoryEvents.data(p).getInt("NetHinted");
        for (int n : dead(p)) if ((told & (1 << n)) == 0) return n;
        return 0;
    }

    /** The radio's reading of every dead carrier it can hear: a bearing and a rough distance to each, nearest first. False if there is none to give. */
    public static boolean hint(ServerPlayer p) {
        List<Integer> dead = dead(p);
        if (dead.isEmpty()) return false;
        CompoundTag data = StoryEvents.data(p);
        for (int n : dead) {
            bearingLine(p, n);
            data.putInt("NetHinted", data.getInt("NetHinted") | (1 << n));       // heard: it goes on the chart, unanswered
        }
        Thoughts.think(p, "net_hint");
        sync(p, false);
        return true;
    }

    private static void bearingLine(ServerPlayer p, int n) {
        ServerLevel level = p.server.overworld();
        BlockPos at = slotPosition(level, n - 1);
        int bearing = Waypoints.bearing(p.blockPosition(), at);
        double dist = Waypoints.flatDistance(at, p.blockPosition());
        int rounded = Math.max(50, (int) Math.round(dist / 50.0) * 50);
        p.sendSystemMessage(Component.translatable("message.allclear.net.hint", Component.translatable("net.allclear.site.station_" + n),
                String.format("%03d", bearing), Component.translatable("message.allclear.radio.dir." + RadioBlock.compass(bearing)), rounded).withStyle(ChatFormatting.GOLD));
        // Close, and nothing stands there yet: say so, and say why, so nobody searches empty ground for it.
        if (Data.get(level).site[n - 1] == null && dist < 128)
            p.sendSystemMessage(Component.translatable("message.allclear.net.unplaced", Component.translatable("net.allclear.site.station_" + n)).withStyle(ChatFormatting.GOLD));
    }

    // ---------------------------------------------------------------- hands on

    private static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() != ServerLevel.OVERWORLD) return;
        BlockPos pos = event.getPos();
        // The short-range radio also reads the net's dead carriers. Its own use goes on as it was.
        if (level.getBlockState(pos).is(ModBlocks.RADIO.get())) {
            if (event.getHand() == InteractionHand.MAIN_HAND && Story.has(p, "radio_called") && cooled(p)) hint(p);
            return;
        }
        Data d = Data.get(level);
        int which = critical(d, pos);
        if (which < 0) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || p.isSpectator()) return;
        use(level, p, d, which);
    }

    private static boolean cooled(ServerPlayer p) {
        long now = p.level().getGameTime(), last = p.getPersistentData().getLong("allclear_net_asked");
        if (now - last < 100 && now >= last) return false;
        p.getPersistentData().putLong("allclear_net_asked", now);
        return true;
    }

    /** The cells a player works. */
    static final int BATTERY = 0, BOARD = 1, SPEAKER = 2, SWITCH = 3, LEVER = 4, ENGINE = 5, WHEEL = 6, READOUT = 7, RACK = 8, DOOR_LEVER = 9, CHANGEOVER = 10, DOOR = 11;
    public static final int CELLS = 12;

    /** Which working cell {@code pos} is, or -1. */
    static int critical(Data d, BlockPos pos) {
        if (pos.equals(cell(d, 0, NetStations.Repeater.BATTERY))) return BATTERY;
        if (pos.equals(cell(d, 0, NetStations.Repeater.BOARD))) return BOARD;
        if (pos.equals(cell(d, 0, NetStations.Repeater.SPEAKER))) return SPEAKER;
        if (pos.equals(cell(d, 1, NetStations.Rooftop.SWITCH))) return SWITCH;
        if (pos.equals(cell(d, 2, NetStations.Tower.LEVER))) return LEVER;
        if (pos.equals(cell(d, 2, NetStations.Tower.ENGINE))) return ENGINE;
        if (pos.equals(cell(d, 3, NetStations.Dish.WHEEL))) return WHEEL;
        if (pos.equals(cell(d, 3, NetStations.Dish.READOUT))) return READOUT;
        if (pos.equals(cell(d, 4, NetStations.Exchange.RACK))) return RACK;
        if (pos.equals(cell(d, 4, NetStations.Exchange.DOOR_LEVER))) return DOOR_LEVER;
        if (pos.equals(cell(d, 4, NetStations.Exchange.CHANGEOVER))) return CHANGEOVER;
        BlockPos door = cell(d, 4, NetStations.Exchange.DOOR);
        if (door != null && (pos.equals(door) || pos.equals(door.above()))) return DOOR;
        return -1;
    }

    /** The station each working cell belongs to. */
    static int slotOf(int which) {
        return which <= SPEAKER ? 0 : which == SWITCH ? 1 : which <= ENGINE ? 2 : which <= READOUT ? 3 : 4;
    }

    @Nullable
    static BlockPos cellPos(Data d, int which) {
        return switch (which) {
            case BATTERY -> cell(d, 0, NetStations.Repeater.BATTERY);
            case BOARD -> cell(d, 0, NetStations.Repeater.BOARD);
            case SPEAKER -> cell(d, 0, NetStations.Repeater.SPEAKER);
            case SWITCH -> cell(d, 1, NetStations.Rooftop.SWITCH);
            case LEVER -> cell(d, 2, NetStations.Tower.LEVER);
            case ENGINE -> cell(d, 2, NetStations.Tower.ENGINE);
            case WHEEL -> cell(d, 3, NetStations.Dish.WHEEL);
            case READOUT -> cell(d, 3, NetStations.Dish.READOUT);
            case DOOR_LEVER -> cell(d, 4, NetStations.Exchange.DOOR_LEVER);
            case CHANGEOVER -> cell(d, 4, NetStations.Exchange.CHANGEOVER);
            case DOOR -> cell(d, 4, NetStations.Exchange.DOOR);
            default -> cell(d, 4, NetStations.Exchange.RACK);
        };
    }

    /** The block a working cell hangs on or stands on (a lever, the wheel, the readout plate), or null. */
    @Nullable
    public static BlockPos support(Data d, int which) {
        BlockPos at = cellPos(d, which);
        if (at == null) return null;
        return switch (which) {
            case SWITCH, WHEEL, READOUT -> at.north();
            case LEVER -> at.below();
            case DOOR_LEVER, CHANGEOVER -> at.west();
            default -> null;
        };
    }

    /** The logs on their lecterns, by station: nobody needs to lose the page that says what to do. */
    static final int[][][] LECTERNS = {{{-3, 0, 1}}, {NetStations.Rooftop.LOG}, {{9, 0, -2}}, {NetStations.Dish.LOG},
        {{-2, NetStations.Exchange.LOW, -15}, {-1, NetStations.Exchange.LOW, -20}, {0, NetStations.Exchange.LOW, -20}, {1, NetStations.Exchange.LOW, -20}}};

    /** Whether {@code pos} is part of a station that must stay: a working cell, what it hangs on, or a log's lectern. */
    public static boolean guarded(Data d, BlockPos pos) {
        if (critical(d, pos) >= 0) return true;
        for (int which : new int[] {SWITCH, LEVER, WHEEL, READOUT, DOOR_LEVER, CHANGEOVER}) if (pos.equals(support(d, which))) return true;
        for (int slot = 0; slot < COUNT; slot++) {
            BlockPos site = d.site[slot];
            if (site == null || Math.abs(pos.getX() - site.getX()) > RADIUS[slot] || Math.abs(pos.getZ() - site.getZ()) > RADIUS[slot]) continue;
            for (int[] l : LECTERNS[slot]) if (pos.equals(site.offset(l[0], l[1], l[2]))) return true;
        }
        return false;
    }

    private static boolean anywhereNear(Data d, BlockPos pos, int margin) {
        for (int slot = 0; slot < SLOTS; slot++) {
            BlockPos site = d.site[slot];
            if (site != null && Math.abs(pos.getX() - site.getX()) <= RADIUS[slot] + margin && Math.abs(pos.getZ() - site.getZ()) <= RADIUS[slot] + margin) return true;
        }
        return false;
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ServerLevel.OVERWORLD) return;
        if (event.getPlayer() != null && event.getPlayer().isCreative() && event.getPlayer().hasPermissions(2)) return;   // operators building
        Data d = Data.get(level);
        boolean plant = plant(level, d, event.getPos());
        if (!plant && !guarded(d, event.getPos())) return;
        event.setCanceled(true);
        if (event.getPlayer() instanceof ServerPlayer p) tell(p, plant ? "message.allclear.net.plant" : "message.allclear.net.fixed");
    }

    /** Whether {@code pos} lies inside a raised station (its square, from its cellars to its mast top). */
    static boolean inStation(Data d, BlockPos pos) {
        for (int slot = 0; slot < SLOTS; slot++) {
            BlockPos site = d.site[slot];
            if (site != null && Math.abs(pos.getX() - site.getX()) <= RADIUS[slot] && Math.abs(pos.getZ() - site.getZ()) <= RADIUS[slot]
                    && pos.getY() >= site.getY() - 16 && pos.getY() <= site.getY() + 48) return true;
        }
        return false;
    }

    /**
     * Station plant: the pack's machines a station was built with (drives, energy cubes, solar panels, tanks). They
     * are bolted down and wired in, and stay: nobody strips a chapter-one repeater for parts the ore ladder hasn't
     * reached. They go on working where they stand; the loot is in the crates.
     *
     * <p>Exactly the cells the design put a machine in, and only while that machine is still there: the list is made
     * when the station is raised (what the build set down that came from another mod) and saved. Ore, stone and
     * trees from other mods, a player's own machines, anything a piston has moved and the halves of two-block items
     * are none of them on it, and behave as they do anywhere.
     */
    public static boolean plant(ServerLevel level, Data d, BlockPos pos) {
        String id = d.plant.get(pos.asLong());
        return id != null && id.equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString());
    }

    /** Whether a block is one a station's plant list is made from: anything from another mod. Tests widen it, having no other mods. */
    public static java.util.function.Predicate<BlockState> foreign = s -> {
        if (s.isAir()) return false;
        String ns = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace();
        return !ns.equals("minecraft") && !ns.equals(AllClear.MODID);
    };

    /** Every block from another mod in a station's box (cellars to mast top), by position. */
    private static it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<net.minecraft.world.level.block.Block> foreignIn(ServerLevel level, BlockPos site, int slot) {
        var out = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<net.minecraft.world.level.block.Block>();
        int r = RADIUS[slot];
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = site.getX() - r; x <= site.getX() + r; x++)
            for (int z = site.getZ() - r; z <= site.getZ() + r; z++) {
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                for (int y = Math.max(level.getMinBuildHeight(), site.getY() - 16); y <= site.getY() + 48; y++) {
                    BlockState s = level.getBlockState(m.set(x, y, z));
                    if (foreign.test(s)) out.put(m.asLong(), s.getBlock());
                }
            }
        return out;
    }

    /** No blast takes a working part. */
    private static void onDetonate(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ServerLevel.OVERWORLD) return;
        Data d = Data.get(level);
        if (event.getAffectedBlocks().isEmpty() || !anywhereNear(d, event.getAffectedBlocks().get(0), 16)) return;
        event.getAffectedBlocks().removeIf(pos -> guarded(d, pos) || plant(level, d, pos));
    }

    /** No piston pushes, pulls or crushes one. */
    private static void onPiston(net.neoforged.neoforge.event.level.PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ServerLevel.OVERWORLD) return;
        Data d = Data.get(level);
        if (!anywhereNear(d, event.getPos(), 16)) return;
        var helper = event.getStructureHelper();
        if (helper == null) return;
        if (guarded(d, event.getFaceOffsetPos())) { event.setCanceled(true); return; }
        if (!helper.resolve()) return;
        for (BlockPos p : helper.getToPush()) if (guarded(d, p) || plant(level, d, p)) { event.setCanceled(true); return; }
        for (BlockPos p : helper.getToDestroy()) if (guarded(d, p) || plant(level, d, p)) { event.setCanceled(true); return; }
    }

    /**
     * Puts back any working cell of station {@code slot} that is not what it should be, and what it hangs on: water
     * can wash a lever off, and things happen that no guard catches. Run when a player is at the station, so a
     * station never stays dead for want of a block.
     */
    public static void mend(ServerLevel level, Data d, int slot) {
        if (slot == 4) signBook(level, d);
        if (slot == 4 && d.feed && SPARKS.isEmpty() && d.site[4] != null && !isRestored(level, 5) && Math.abs(level.getGameTime() - feedAt) > 200) {
            // The changeover was thrown before a restart: the amber trail to Set 5 is still owed.
            int[][] box = NetStations.Exchange.FEED;
            BlockPos site = d.site[4];
            for (BlockPos at : BlockPos.betweenClosed(site.offset(box[0][0], box[0][1], box[0][2]), site.offset(box[1][0], box[1][1], box[1][2])))
                if (level.isLoaded(at) && dark(level.getBlockState(at))) turnOn(level, at, level.getBlockState(at));
        }
        for (int which = 0; which < CELLS; which++) {
            if (slotOf(which) != slot) continue;
            BlockPos at = cellPos(d, which);
            if (at == null || !level.isLoaded(at)) continue;
            if (which == DOOR) {
                for (int half = 0; half <= 1; half++) {
                    BlockState want = NetStations.Exchange.door(half == 1, d.door);
                    if (level.getBlockState(at.above(half)) != want) level.setBlock(at.above(half), want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                continue;
            }
            BlockPos prop = support(d, which);
            if (prop != null) {
                BlockState under = level.getBlockState(prop);
                if (under.isAir() || under.canBeReplaced() || !under.getFluidState().isEmpty()) level.setBlock(prop, NetKit.CONCRETE, Block.UPDATE_ALL);
            }
            BlockState now = level.getBlockState(at);
            if (which == READOUT) {
                if (level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.SignBlockEntity) continue;
                level.setBlock(at, Blocks.BIRCH_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.WallSignBlock.FACING, net.minecraft.core.Direction.SOUTH), Block.UPDATE_ALL);
                readout(level, d);
                continue;
            }
            boolean on = which == SWITCH ? isRestored(level, 2) : which == DOOR_LEVER ? d.door : which == CHANGEOVER ? d.feed : running && !coughing;
            BlockState want = switch (which) {
                case BATTERY -> d.battery ? NetStations.Repeater.batteryFitted() : NetStations.Repeater.batteryEmpty();
                case BOARD -> d.board ? NetStations.Repeater.boardFitted() : NetStations.Repeater.BOARD_EMPTY;
                case SPEAKER -> NetStations.Repeater.speaker();
                case SWITCH -> NetKit.lever(net.minecraft.core.Direction.SOUTH, on);
                case LEVER -> NetKit.floorLever(net.minecraft.core.Direction.SOUTH, on);
                case ENGINE -> NetStations.Tower.engine(on);
                case WHEEL -> NetStations.Dish.wheel();
                case DOOR_LEVER, CHANGEOVER -> NetKit.lever(net.minecraft.core.Direction.EAST, on);
                default -> NetStations.Exchange.rack();
            };
            boolean exact = which == BATTERY || which == BOARD || which == SWITCH || which == LEVER || which == ENGINE || which == DOOR_LEVER || which == CHANGEOVER;
            if (exact ? now != want : now.getBlock() != want.getBlock()) level.setBlock(at, want, Block.UPDATE_CLIENTS);
        }
    }

    private static void tell(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.GOLD), true);
    }

    /** A player works cell {@code which}. Public for tests: the same path a right-click takes. */
    public static void use(ServerLevel level, ServerPlayer p, Data d, int which) {
        // A lost chart: any station that is back on the air prints another for whoever asks at it.
        if (isRestored(level, slotOf(which) + 1) && Story.has(p, KEY + (slotOf(which) + 1)) && !p.getInventory().contains(new ItemStack(MAP.get()))) {
            give(p, new ItemStack(MAP.get()));
            p.sendSystemMessage(Component.translatable("message.allclear.net.map_again").withStyle(ChatFormatting.GOLD));
        }
        switch (which) {
            case BATTERY -> socket(level, p, d, true);
            case BOARD -> socket(level, p, d, false);
            case SPEAKER -> {
                if (!isRestored(level, 1)) tell(p, "message.allclear.net.speaker_dead");
                else if (cooled(p)) {
                    // The recording again, and the one live bearing it holds, as often as anyone wants to hear them.
                    distressLoop(p, 0);
                    Scenes.after(p, 4 * 70, () -> firstBearing(p));
                }
            }
            case SWITCH -> {
                if (isRestored(level, 2)) { tell(p, "message.allclear.net.already"); return; }
                BlockPos at = cell(d, 1, NetStations.Rooftop.SWITCH);
                level.setBlock(at, NetKit.lever(net.minecraft.core.Direction.SOUTH, true), Block.UPDATE_ALL);
                level.playSound(null, at, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1F, 0.6F);
                restore(level, 2, p);
            }
            case LEVER, ENGINE -> startGenerator(level, p, d);
            case WHEEL, READOUT -> turnWheel(level, p, d, p.isShiftKeyDown() ? -1 : 1);
            case DOOR -> {
                if (!d.door) tell(p, "message.allclear.net.door_locked");
            }
            case DOOR_LEVER -> {
                if (d.door) { tell(p, "message.allclear.net.already"); return; }
                d.door = true;
                d.setDirty();
                mend(level, d, 4);                                               // the lever goes over, the door stands open
                BlockPos door = cell(d, 4, NetStations.Exchange.DOOR);
                level.playSound(null, cell(d, 4, NetStations.Exchange.DOOR_LEVER), SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1F, 0.6F);
                level.playSound(null, door, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2.5F, 0.6F);
                tell(p, "message.allclear.net.door_open");
            }
            case CHANGEOVER -> {
                if (d.feed) { tell(p, "message.allclear.net.already"); return; }
                d.feed = true;
                feedAt = level.getGameTime();
                d.setDirty();
                mend(level, d, 4);
                BlockPos lever = cell(d, 4, NetStations.Exchange.CHANGEOVER), site = d.site[4];
                level.playSound(null, lever, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1F, 0.6F);
                level.playSound(null, lever, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5F, 0.5F);
                // What is left in the bank goes to Set 5 and nowhere else: one amber trail along the ceiling to follow, and the lamp over the set.
                int[][] box = NetStations.Exchange.FEED;
                lightInOrder(level, 4, lever, net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(site.offset(box[0][0], box[0][1], box[0][2]), site.offset(box[1][0], box[1][1], box[1][2])));
                tell(p, "message.allclear.net.changeover");
                // And something up top heard the relays go over.
                Scenes.after(p, 40, () -> {
                    if (p.hasDisconnected() || isRestored(level, 5)) return;
                    StoryEvents.farCall(p, 1.5F);
                    for (int i = 0; i < 2; i++) {
                        var r = com.tmac2k.allclear.registry.ModEntities.RESTLESS.get().create(level);
                        if (r == null) continue;
                        r.moveTo(site.getX() + 0.5, site.getY(), site.getZ() + 0.5 + i, 180F, 0F);
                        r.finalizeSpawn(level, level.getCurrentDifficultyAt(site), net.minecraft.world.entity.MobSpawnType.EVENT, null);
                        r.setTarget(p);
                        level.addFreshEntity(r);
                    }
                    Thoughts.think(p, "net_exchange_heard");
                });
            }
            case RACK -> {
                if (isRestored(level, 5)) { tell(p, "message.allclear.net.already"); return; }
                if (!d.feed) { tell(p, "message.allclear.net.set_dark"); return; }
                long now = level.getGameTime();
                if (now < bootUntil) return;
                bootUntil = now + BOOT + 10;
                BlockPos rack = cell(d, 4, NetStations.Exchange.RACK);
                for (int i = 0; i < 3; i++) {
                    int line = i + 1;
                    Scenes.after(p, i * BOOT / 3, () -> {
                        if (p.hasDisconnected()) return;
                        tell(p, "message.allclear.net.boot." + line);
                        level.playSound(null, rack, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.8F, 0.6F + line * 0.2F);
                    });
                }
                Scenes.after(p, BOOT, () -> {
                    if (p.hasDisconnected() || isRestored(level, 5)) return;
                    level.playSound(null, rack, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1F, 0.7F);
                    restore(level, 5, p);
                });
            }
            default -> { }
        }
    }

    /** Set 5 takes this long to come up once it has its feed; a second click meanwhile does nothing. Tests shorten it. */
    public static int BOOT = 100;
    private static long bootUntil;

    /** Cheap cells the pack is happy to see used up in the cradle: {@code data/allclear/tags/item/net_batteries.json}. */
    public static final net.minecraft.tags.TagKey<Item> BATTERIES = net.minecraft.tags.ItemTags.create(AllClear.id("net_batteries"));

    /** What the battery cradle takes: a block of redstone, or a cell the pack lists as cheap enough. Never whatever happens to be called a battery. */
    public static boolean isBattery(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.REDSTONE_BLOCK) || stack.is(BATTERIES));
    }

    private static void socket(ServerLevel level, ServerPlayer p, Data d, boolean battery) {
        if (battery ? d.battery : d.board) { tell(p, "message.allclear.net.fitted"); return; }
        ItemStack held = p.getMainHandItem();
        if (!(battery ? isBattery(held) : held.is(StoryItems.SIGNAL_BOARD.get()))) held = p.getOffhandItem();
        if (!(battery ? isBattery(held) : held.is(StoryItems.SIGNAL_BOARD.get()))) {
            tell(p, battery ? "message.allclear.net.need_battery" : "message.allclear.net.need_board");
            return;
        }
        if (!p.getAbilities().instabuild) held.shrink(1);
        BlockPos at = cell(d, 0, battery ? NetStations.Repeater.BATTERY : NetStations.Repeater.BOARD);
        level.setBlock(at, battery ? NetStations.Repeater.batteryFitted() : NetStations.Repeater.boardFitted(), Block.UPDATE_CLIENTS);
        level.playSound(null, at, battery ? SoundEvents.COPPER_BULB_TURN_ON : SoundEvents.CHISELED_BOOKSHELF_INSERT, SoundSource.BLOCKS, 1F, 0.8F);
        if (battery) d.battery = true;
        else d.board = true;
        d.setDirty();
        if (d.battery && d.board) restore(level, 1, p);
        else tell(p, battery ? "message.allclear.net.battery_in" : "message.allclear.net.board_in");
    }

    // ---------------------------------------------------------------- the dish

    /** Ticks between steps of the wheel (the head is seen to move), and how long the dish holds its mark unlooked-at before the hop comes up anyway. */
    public static int wheelGap = 8, markTicks = 160;
    private static long wheelAt = Long.MIN_VALUE / 2, markSince = -1;
    private static int looked;

    private static void turnWheel(ServerLevel level, ServerPlayer p, Data d, int by) {
        if (isRestored(level, 4)) { tell(p, "message.allclear.net.dish_locked"); return; }
        long now = level.getGameTime();
        if (Math.abs(now - wheelAt) < wheelGap) return;
        wheelAt = now;
        d.step = Math.floorMod(d.step + by, NetKit.DISH_STEPS);
        d.setDirty();
        BlockPos site = d.site[3];
        drawDish(level, site, d.step, false);
        readout(level, d);
        // Tuning by ear: the ratchet, and under it a tone that comes up as the far end does. Nothing at all when she hears nothing.
        BlockPos wheel = cell(d, 3, NetStations.Dish.WHEEL);
        level.playSound(null, wheel, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.35F, 0.7F);
        if (signal(d) > 0) level.playSound(null, wheel, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.15F + signal(d) * 0.15F, 0.5F + signal(d) * 0.25F);
        syncAll(level);                                                          // the far lamp answers as she comes round
        // On the mark nothing locks yet: the tone holds, the far lamp shows at full, and the hop comes up when somebody looks down it.
        if (d.step == d.target) {
            markSince = now;
            looked = 0;
            Thoughts.think(p, "net_dish_mark");
        } else markSince = -1;
        tell(p, "message.allclear.net.azimuth", NetStations.Dish.meter(signal(d)));
    }

    /** The dish on its mark: a held tone, and the hop carries when a player on the deck looks along it at the far lamp (or after a while regardless). */
    private static void tickHop(ServerLevel level) {
        if (markSince < 0) return;
        Data d = Data.get(level);
        if (isRestored(level, 4) || d.site[3] == null || d.step != d.target) { markSince = -1; return; }
        long held = level.getGameTime() - markSince;
        BlockPos wheel = cell(d, 3, NetStations.Dish.WHEEL);
        if (held % 20 == 0) level.playSound(null, wheel, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.9F, 1.75F);
        int[] pv = NetStations.Dish.PIVOT;
        net.minecraft.world.phys.Vec3 far = d.site[FAR] != null ? net.minecraft.world.phys.Vec3.atCenterOf(d.site[FAR].offset(pv[0], pv[1], pv[2])) : null;
        ServerPlayer looking = null, nearest = null;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.distanceToSqr(wheel.getX() + 0.5, wheel.getY(), wheel.getZ() + 0.5) > 10 * 10) continue;
            nearest = p;
            if (far == null || p.getY() < wheel.getY() - 3) continue;
            if (p.getLookAngle().dot(far.subtract(p.getEyePosition()).normalize()) > Math.cos(Math.toRadians(12))) looking = p;
        }
        looked = looking != null ? looked + 1 : 0;
        if (looked >= 10 || held >= markTicks) {
            markSince = -1;
            restore(level, 4, looking != null ? looking : nearest);
        }
    }

    /** How much of the far end the near dish hears, 0 to 5: 5 on the mark, less by the step off it. */
    static int signal(Data d) {
        int off = Math.abs(d.step - d.target);
        off = Math.min(off, NetKit.DISH_STEPS - off);
        return Math.max(0, 5 - off);
    }

    private static void readout(ServerLevel level, Data d) {
        BlockPos at = cell(d, 3, NetStations.Dish.READOUT);
        if (at == null || !(level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)) return;
        CompoundTag tag = sign.saveWithoutMetadata(level.registryAccess());
        tag.put("front_text", NetKit.signText("AZIMUTH", String.format("%03d", d.step * 360 / NetKit.DISH_STEPS), "SIGNAL", NetStations.Dish.meter(signal(d))));
        sign.loadWithComponents(tag, level.registryAccess());
        sign.setChanged();
        level.sendBlockUpdated(at, sign.getBlockState(), sign.getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Redraws the dish head at {@code site} looking along {@code step}: the old head's cells cleared, the new one set. */
    static void drawDish(ServerLevel level, BlockPos site, int step, boolean lit) {
        int[] pv = NetStations.Dish.PIVOT;
        BlockPos pivot = site.offset(pv[0], pv[1], pv[2]);
        java.util.Set<BlockPos> keep = new java.util.HashSet<>();
        List<NetKit.DishCell> cells = NetKit.dish(step);
        for (NetKit.DishCell c : cells) keep.add(pivot.offset(c.x(), c.y(), c.z()));
        for (int x = -NetKit.DISH_R; x <= NetKit.DISH_R; x++)
            for (int y = -NetKit.DISH_R; y <= NetKit.DISH_R; y++)
                for (int z = -NetKit.DISH_R; z <= NetKit.DISH_R; z++) {
                    if (x == 0 && z == 0 && (y < 0 || y == NetKit.DISH_R)) continue;   // the yoke, and the lamp on its hoop
                    BlockPos at = pivot.offset(x, y, z);
                    if (!keep.contains(at) && !level.getBlockState(at).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
        for (NetKit.DishCell c : cells) level.setBlock(pivot.offset(c.x(), c.y(), c.z()), NetKit.dishBlock(c, lit), Block.UPDATE_CLIENTS);
    }

    // ---------------------------------------------------------------- the generator

    @Nullable private static ServerBossEvent holdBar;
    private static boolean running, coughing;
    private static int away, wave, called = -1;

    /** Whether the engine has coughed and is waiting for the lever. */
    public static boolean generatorCoughing() {
        return running && coughing;
    }

    public static boolean generatorRunning() {
        return running;
    }

    private static void startGenerator(ServerLevel level, ServerPlayer p, Data d) {
        if (isRestored(level, 3)) { tell(p, "message.allclear.net.already"); return; }
        if (running && coughing) {
            // She coughed and somebody was there to throw the lever again: she catches, and goes on from the third she'd reached.
            coughing = false;
            away = 0;
            setEngine(level, d, true);
            level.playSound(null, cell(d, 2, NetStations.Tower.ENGINE), SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 2F, 0.5F);
            tell(p, "message.allclear.net.gen_restart");
            return;
        }
        if (running) { tell(p, "message.allclear.net.gen_running"); return; }
        running = true;
        coughing = false;
        called = -1;
        d.hold = true;
        d.setDirty();
        away = 0;
        wave = 0;
        while (wave < WAVE_AT.length && d.charge >= (long) WAVE_AT[wave] * holdTicks / 18) wave++;
        setEngine(level, d, true);
        BlockPos engine = cell(d, 2, NetStations.Tower.ENGINE);
        level.playSound(null, engine, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.4F, 0.5F);
        holdBar = new ServerBossEvent(Component.translatable("message.allclear.net.gen_bar"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
        holdBar.setProgress(d.charge / (float) holdTicks);
        Thoughts.think(p, "net_tower_noise");
        tell(p, d.charge > 0 ? "message.allclear.net.gen_restart" : "message.allclear.net.gen_start");
    }

    private static void setEngine(ServerLevel level, Data d, boolean on) {
        BlockPos engine = cell(d, 2, NetStations.Tower.ENGINE), lever = cell(d, 2, NetStations.Tower.LEVER);
        if (engine == null) return;
        level.setBlock(engine, NetStations.Tower.engine(on), Block.UPDATE_CLIENTS);
        level.setBlock(lever, NetKit.floorLever(net.minecraft.core.Direction.SOUTH, on), Block.UPDATE_CLIENTS);
    }

    private static void stopHold() {
        if (holdBar != null) holdBar.removeAllPlayers();
        holdBar = null;
        running = false;
        coughing = false;
    }

    /** What the bank has reached shows on the tower: two lamps on the first platform and one on the hut at a third, the upper platform's and the next at two thirds. */
    private static void bankLamps(ServerLevel level, Data d) {
        BlockPos site = d.site[2];
        if (site == null) return;
        int thirds = d.charge / Math.max(1, holdTicks / 3);
        int[][][] lamps = NetStations.Tower.BANK;
        for (int k = 0; k < Math.min(thirds, lamps.length); k++)
            for (int[] l : lamps[k]) {
                BlockPos at = site.offset(l[0], l[1], l[2]);
                BlockState s = level.getBlockState(at);
                if (level.isLoaded(at) && dark(s)) {
                    turnOn(level, at, s);
                    level.playSound(null, at, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1.5F, 0.9F);
                }
            }
    }

    /** The waves come at these eighteenths of the charge, this many strong. */
    static final int[] WAVE_AT = {1, 6, 11, 15}, WAVE_SIZE = {2, 3, 3, 4};

    private static void tickHold(ServerLevel level) {
        if (!running) return;
        Data d = Data.get(level);
        BlockPos engine = cell(d, 2, NetStations.Tower.ENGINE);
        if (engine == null) { stopHold(); return; }
        long t = level.getGameTime();
        ServerPlayer nearest = null;
        double nearestD = Double.MAX_VALUE;
        // Anyone who has left (another dimension, a respawn far off, dead) loses the bar; those still here are sorted below.
        if (holdBar != null)
            for (ServerPlayer q : List.copyOf(holdBar.getPlayers()))
                if (q.level() != level || !q.isAlive() || q.isSpectator() || q.distanceToSqr(engine.getX() + 0.5, engine.getY() + 0.5, engine.getZ() + 0.5) > PRESENT * PRESENT) holdBar.removePlayer(q);
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double dist = Math.sqrt(p.distanceToSqr(engine.getX() + 0.5, engine.getY() + 0.5, engine.getZ() + 0.5));
            if (holdBar != null) {
                if (dist <= PRESENT) holdBar.addPlayer(p);
                else holdBar.removePlayer(p);
            }
            if (dist < nearestD) { nearestD = dist; nearest = p; }
        }
        if (coughing) {
            // Out, lever off, waiting. Somebody throws it again inside five seconds or she stalls at the third she reached.
            if (++away > HOLD_AWAY) stall(level, d, engine);
            return;
        }
        if (nearest == null || nearestD > HOLD_REACH) {
            if (++away > HOLD_AWAY) stall(level, d, engine);
            return;
        }
        away = 0;
        d.charge++;
        int third = Math.max(1, holdTicks / 3);
        if (d.charge < holdTicks && d.charge % third == 0 && d.charge / third <= 2) {
            // She coughs at each third: the bank has that much for good, its lamps come on up the tower, and she wants the lever again.
            coughing = true;
            d.setDirty();
            setEngine(level, d, false);
            bankLamps(level, d);
            int[] stack = NetStations.Tower.STACK;
            level.sendParticles(ParticleTypes.LARGE_SMOKE, d.site[2].getX() + stack[0] + 0.5, d.site[2].getY() + stack[1] + 1.2, d.site[2].getZ() + stack[2] + 0.5, 12, 0.2, 0.3, 0.2, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, engine.getX() + 0.5, engine.getY() + 1.2, engine.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
            level.playSound(null, engine, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 3F, 0.6F);
            for (ServerPlayer p : level.players())
                if (p.distanceToSqr(engine.getX(), engine.getY(), engine.getZ()) < PRESENT * PRESENT) tell(p, "message.allclear.net.gen_cough");
            if (holdBar != null) holdBar.setProgress(Math.min(1F, d.charge / (float) holdTicks));
            return;
        }
        if (holdBar != null) holdBar.setProgress(Math.min(1F, d.charge / (float) holdTicks));
        // The noise: a stack that smokes, an engine that can be heard across the valley.
        int[] st = NetStations.Tower.STACK;
        if (t % 4 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, d.site[2].getX() + st[0] + 0.5, d.site[2].getY() + st[1] + 1.1, d.site[2].getZ() + st[2] + 0.5, 1, 0.05, 0.1, 0.05, 0.01);
        // An engine, not a rail: a slow heavy beat that carries across the valley (volume 4 is about 64 blocks), and the fire under it.
        if (t % 10 == 0) level.playSound(null, engine, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 4F, 0.5F);
        if (t % 10 == 5) level.playSound(null, engine, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 4F, 0.5F);
        if (t % 40 == 0) level.playSound(null, engine, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 2F, 0.7F);
        // Each wave is heard before it is seen: a call from out in the dark three seconds ahead of it.
        if (wave < WAVE_AT.length && called < wave && d.charge >= (long) WAVE_AT[wave] * holdTicks / 18 - 60) {
            called = wave;
            StoryEvents.farCall(nearest, 1F + wave * 0.5F);
        }
        if (wave < WAVE_AT.length && d.charge >= (long) WAVE_AT[wave] * holdTicks / 18) {
            // "Run her by day": one more comes to each wave at night.
            int spawned = StoryEvents.spawnPack(level, nearest, WAVE_SIZE[wave] + (level.isNight() ? 1 : 0), false);
            AllClear.LOGGER.info("[NET] tower generator wave {}: {} Restless", wave + 1, spawned);
            if (wave == 0) tell(nearest, "message.allclear.net.gen_wave");
            wave++;
        }
        if (d.charge >= holdTicks) {
            ServerPlayer by = nearest;
            // She stops, and so do they: whatever came to the noise drops the hunt, stands facing the engine, then drifts off.
            var came = level.getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, new net.minecraft.world.phys.AABB(engine).inflate(64));
            for (var r : came) {
                r.mournAt(engine, 460);
                r.getNavigation().stop();
                r.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 9, false, false));
                r.getLookControl().setLookAt(engine.getX() + 0.5, engine.getY() + 0.5, engine.getZ() + 0.5);
            }
            Scenes.after(60, () -> {
                for (var r : came) if (r.isAlive()) r.breakPack(engine, 400);
            });
            stopHold();
            d.charge = holdTicks;
            d.hold = false;
            d.setDirty();
            level.playSound(null, engine, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 0.8F);
            restore(level, 3, by);
        } else if (d.charge % 20 == 0) d.setDirty();
    }

    /** Nobody stayed: the engine stops. The bank keeps each third it reached; the lever starts her again. */
    private static void stall(ServerLevel level, Data d, BlockPos engine) {
        int third = Math.max(1, holdTicks / 3);
        d.charge = d.charge / third * third;
        d.hold = false;
        d.setDirty();
        stopHold();
        if (level.isLoaded(engine)) setEngine(level, d, false);   // else mend() puts it out when somebody comes back
        level.playSound(null, engine, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.2F, 0.6F);
        for (ServerPlayer p : level.players())
            if (p.distanceToSqr(engine.getX(), engine.getY(), engine.getZ()) < 200 * 200) {
                p.sendSystemMessage(Component.translatable("message.allclear.net.gen_stall", d.charge * 100 / holdTicks).withStyle(ChatFormatting.GOLD));
                Thoughts.think(p, "net_tower_stall");
            }
    }

    // ---------------------------------------------------------------- back on the air

    /**
     * Station n comes back: the world key, the lamps, and everyone there counted in (the event, the station's part,
     * the net map). {@code by} is counted wherever they stand. Does nothing the second time.
     */
    public static void restore(ServerLevel level, int n, @Nullable ServerPlayer by) {
        if (n < 1 || n > COUNT || !AllClearState.get(level).firstTime(KEY + n)) return;
        Data d = Data.get(level);
        int slot = n - 1;
        d.find(slot);
        if (n == 5) {
            d.door = d.feed = true;
            if (d.site[4] != null && level.isLoaded(d.site[4])) mend(level, d, 4);
        }
        int[] worked = n == 1 ? NetStations.Repeater.BOARD : n == 2 ? NetStations.Rooftop.SWITCH : n == 3 ? NetStations.Tower.ENGINE : n == 4 ? NetStations.Dish.WHEEL : NetStations.Exchange.RACK;
        if (n == 3 && d.site[2] != null && level.isLoaded(d.site[2])) openCage(level, d);
        if (n == 4 && d.site[3] != null) {
            // The oven's own lamp first: it has let go of the crystal.
            BlockPos oven = cell(d, 3, NetStations.Dish.OVEN_LAMP);
            if (level.isLoaded(oven)) turnOn(level, oven, level.getBlockState(oven));
        }
        lightInOrder(level, slot, inOrder ? cell(d, slot, worked) : null, null);
        if (n == 1) {
            // The one live bearing the repeater holds goes on the chart now, whoever is or isn't still standing here in seventeen seconds.
            if (com.tmac2k.allclear.sky.Ship.Data.get(level.getServer()).origin() != null) AllClearState.get(level).firstTime(AMBER_KEY);
            d.battery = d.board = true;
            BlockPos b = cell(d, 0, NetStations.Repeater.BATTERY), c = cell(d, 0, NetStations.Repeater.BOARD);
            if (b != null) {
                level.setBlock(b, NetStations.Repeater.batteryFitted(), Block.UPDATE_CLIENTS);
                level.setBlock(c, NetStations.Repeater.boardFitted(), Block.UPDATE_CLIENTS);
            }
        }
        if (n == 2) {                                     // the regional sweep: the two stations it used to hand traffic to
            d.find(2);
            d.find(3);
        }
        if (n == 3 && d.site[2] != null) {
            d.charge = holdTicks;
            d.hold = false;
            // The bank is up: she is shut down. After ninety seconds of that, the quiet is the reward.
            BlockPos engine = cell(d, 2, NetStations.Tower.ENGINE);
            if (level.isLoaded(engine)) {
                setEngine(level, d, false);
                bankLamps(level, d);
            }
        }
        if (n == 4) {
            d.find(4);                                    // the hop joins the next region: the exchange shows up
            d.step = d.target;
            if (d.site[3] != null) {
                drawDish(level, d.site[3], d.step, true);
                readout(level, d);
            }
            lightWhenLoaded(level, FAR);
        }
        BlockPos hatch = d.site[slot] == null || NetStations.HATCH[slot] == null ? null : cell(d, slot, NetStations.HATCH[slot]);
        if (n == 5) AllClearState.get(level).firstTime(HORIZON_KEY);
        d.setDirty();
        BlockPos site = d.site[slot];
        if (site != null) level.playSound(null, site, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2F, 0.7F);
        AllClear.LOGGER.info("[NET] station {} restored ({} of {})", n, restored(level), COUNT);
        for (ServerPlayer p : level.players()) {
            // The dead are counted when they walk back: nothing is handed to an inventory about to be dropped.
            boolean there = p == by || site != null && Waypoints.flatDistance(site, p.blockPosition()) <= PRESENT;
            if (there && p.isAlive()) award(p, n, p == by ? hatch : null);
        }
        syncAll(level);
    }

    /** Counts a player in at a restored station, once: the event, the part it kept, the map, and what it has to say. */
    static void award(ServerPlayer p, int n) {
        award(p, n, null);
    }

    /**
     * Counts a player in. The world pays first and the words come after, one line every two seconds: with
     * {@code hatch} (the player who did it, standing there) the station's part comes out of its machine at that
     * spot and lands at their feet; anyone counted in later is simply handed theirs.
     */
    static void award(ServerPlayer p, int n, @Nullable BlockPos hatch) {
        if (!Story.award(p, KEY + n)) return;
        ServerLevel level = p.serverLevel();
        List<Runnable> lines = new ArrayList<>();
        ItemStack map = new ItemStack(MAP.get());
        if (!p.getInventory().contains(map)) {
            give(p, map);
            lines.add(() -> p.sendSystemMessage(Component.translatable("message.allclear.net.map").withStyle(ChatFormatting.GOLD)));
        }
        Item part = n == 3 ? RelayParts.MAST.get() : n == 4 ? RelayParts.CRYSTAL.get() : n == 5 ? RelayParts.CORE.get() : null;
        if (part != null) {
            boolean spare = p.getInventory().contains(new ItemStack(part)) || Story.has(p, n == 3 ? "part_mast" : n == 4 ? "part_crystal" : "part_core");
            if (hatch != null) eject(level, hatch, p, new ItemStack(part));
            else give(p, new ItemStack(part));
            // Each machine gives its part up its own way, and says so.
            Component line = Component.translatable("message.allclear.net.part." + n, new ItemStack(part).getHoverName());
            lines.add(() -> p.sendSystemMessage((spare ? Component.translatable("message.allclear.net.spare", line) : line.copy()).withStyle(ChatFormatting.GOLD)));
        }
        int count = restored(level);
        lines.add(() -> p.sendSystemMessage(Component.translatable("message.allclear.net.restored", Component.translatable("net.allclear.site.station_" + n), count, COUNT)
                .withStyle(ChatFormatting.GOLD)));
        // Five of five, from whichever station was last: the net calls its own roll. Once for each player, not at every station they walk up to afterwards.
        boolean roll = count == COUNT && !StoryEvents.data(p).getBoolean("NetRoll");
        if (roll) StoryEvents.data(p).putBoolean("NetRoll", true);
        switch (n) {
            case 2 -> {
                // The sweep names what it really lists and can't raise: not a station the player has already put back.
                List<Component> dark = new ArrayList<>();
                for (int s = 3; s <= 4; s++) if (!isRestored(level, s)) dark.add(Component.translatable("net.allclear.site.station_" + s));
                Component names = dark.isEmpty() ? Component.empty() : dark.size() == 1 ? dark.get(0) : Component.translatable("message.allclear.net.and", dark.get(0), dark.get(1));
                lines.add(() -> p.sendSystemMessage(Component.translatable(dark.isEmpty() ? "message.allclear.net.sweep_none" : "message.allclear.net.sweep", names).withStyle(ChatFormatting.GOLD)));
                // What the roof is for: the county, and on it the light lit two chapters ago and the two that only blink.
                String seen = dark.size() < 2 ? "net_restored_2_few" : isRestored(level, 1) ? "net_restored_2" : "net_restored_2_alone";
                lines.add(() -> Thoughts.think(p, seen));
                listedUntil = level.getGameTime() + 1200;
            }
            case 4 -> lines.add(() -> p.sendSystemMessage(Component.translatable("message.allclear.net.joined").withStyle(ChatFormatting.GOLD)));
            case 5 -> lines.add(() -> horizon(p));
            default -> { }
        }
        if (n != 2 && n != 5) lines.add(() -> Thoughts.think(p, "net_restored_" + n));
        if (roll) {
            for (int i = 1; i <= 3; i++) {
                int line = i;
                lines.add(() -> p.sendSystemMessage(Component.translatable("message.allclear.net.roll." + line, Component.translatable("net.allclear.map.title")).withStyle(ChatFormatting.GOLD)));
            }
            // At the exchange STEWARD is about to be polite on one of them.
            if (n != 5) lines.add(() -> Thoughts.think(p, "net_all"));
        }
        // The relay's sweep and the last roll call are things to look at: the chart opens on them. (Not at the tower: there is company.)
        if (n == 2 || roll) lines.add(() -> sync(p, true));
        // At the tower the first line waits for the quiet to be heard.
        int at = n == 3 ? 100 : 30;
        for (Runnable line : lines) {
            Scenes.after(p, at, () -> { if (!p.hasDisconnected()) line.run(); });
            at += 40;
        }
        if (n == 1) {
            Scenes.after(p, at + 20, () -> distressLoop(p, 0));
            Scenes.after(p, at + 20 + 4 * 80 + 20, () -> firstBearing(p));
        }
        if (n == 5) {
            // STEWARD has the last word, alone: the chart has been read and put away, three seconds of nothing, then the one line.
            int steward = at + (roll ? 190 : 90);
            int wait = steward - at;
            Scenes.after(p, at, () -> Thoughts.hold(p, wait));
            Scenes.after(p, steward, () -> {
                if (p.hasDisconnected()) return;
                long t = level.getDayTime() % 24000;
                Thoughts.speak(p, "net_steward_signed", Thoughts.STEWARD, t < 6000 ? "morning" : t < 12000 ? "afternoon" : "evening");
                signIn(level, p);
            });
            Scenes.after(p, steward + 140, () -> { if (!p.hasDisconnected()) Thoughts.think(p, "net_restored_5"); });
        }
    }

    /** "I've signed you in" is done as well as said: the book on the guard desk gains a page in STEWARD's hand, a line for each player counted in. */
    static void signIn(ServerLevel level, ServerPlayer p) {
        Data d = Data.get(level);
        long t = level.getDayTime();
        String line = String.format("Day %d  %s   in %02d%02d", t / 24000 + 1, p.getGameProfile().getName(), (t / 1000 + 6) % 24, t % 1000 * 60 / 1000);
        if (d.signed.stream().noneMatch(s -> s.contains("  " + p.getGameProfile().getName() + "   "))) d.signed.add(line);
        d.setDirty();
        signBook(level, d);
    }

    private static void signBook(ServerLevel level, Data d) {
        if (d.signed.isEmpty() || d.site[4] == null) return;
        int[] l = LECTERNS[4][0];
        BlockPos at = d.site[4].offset(l[0], l[1], l[2]);
        if (level.isLoaded(at) && level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern)
            lectern.setBook(NetBooks.signIn(d.signed));
    }


    /** A part comes out of its machine: a hatch, a pop, and it lands toward whoever is standing there. */
    private static void eject(ServerLevel level, BlockPos hatch, ServerPlayer to, ItemStack stack) {
        var item = new net.minecraft.world.entity.item.ItemEntity(level, hatch.getX() + 0.5, hatch.getY() + 0.4, hatch.getZ() + 0.5, stack);
        net.minecraft.world.phys.Vec3 toward = to.position().subtract(item.position());
        double len = Math.max(0.5, toward.horizontalDistance());
        item.setDeltaMovement(toward.x / len * 0.18, 0.28, toward.z / len * 0.18);
        item.setPickUpDelay(8);
        item.setTarget(to.getUUID());
        item.setUnlimitedLifetime();
        level.addFreshEntity(item);
        level.playSound(null, hatch, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.5F, 0.7F);
        level.playSound(null, hatch, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1F, 0.8F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hatch.getX() + 0.5, hatch.getY() + 0.5, hatch.getZ() + 0.5, 10, 0.2, 0.2, 0.2, 0.05);
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    /** The recording the repeater has been holding for forty years, a line at a time on its speaker. */
    private static void distressLoop(ServerPlayer p, int line) {
        if (line >= 4 || p.hasDisconnected()) return;
        // It plays from the speaker and nowhere else: walk off and it is cut short.
        ServerLevel level = p.serverLevel();
        BlockPos speaker = cell(Data.get(level), 0, NetStations.Repeater.SPEAKER);
        if (speaker != null) {
            if (p.distanceToSqr(speaker.getX() + 0.5, speaker.getY() + 0.5, speaker.getZ() + 0.5) > 16 * 16) return;
            level.playSound(null, speaker, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.RECORDS, 1F, 0.5F + line * 0.05F);
            level.sendParticles(ParticleTypes.NOTE, speaker.getX() + 0.5, speaker.getY() + 0.7, speaker.getZ() + 1.1, 1, 0, 0, 0, 0);
        }
        // A voice, not a line of chat: it is said the way the crew's recordings are, and nothing of the player's own talks over it.
        Thoughts.hold(p, 90);
        com.tmac2k.allclear.network.StoryNetwork.sendThought(p, "message.allclear.net.loop." + (line + 1), Thoughts.CREW, java.util.List.of());
        Scenes.after(p, 80, () -> distressLoop(p, line + 1));
    }

    /** The repeater's one live bearing: the amber light, if the player hasn't been up to it; else the next dead carrier. */
    private static void firstBearing(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos ship = com.tmac2k.allclear.sky.Ship.Data.get(level.getServer()).origin();
        BlockPos here = Data.get(level).site[0] != null ? Data.get(level).site[0] : p.blockPosition();
        if (p.hasDisconnected()) return;
        if (ship != null && !Story.has(p, "porchlight_aboard")) {
            int bearing = Waypoints.bearing(here, ship);
            p.sendSystemMessage(Component.translatable("message.allclear.net.amber", String.format("%03d", bearing),
                    Component.translatable("message.allclear.radio.dir." + RadioBlock.compass(bearing))).withStyle(ChatFormatting.GOLD));
            Thoughts.think(p, "net_amber");
            syncAll(level);
            // Then the chart, open on the one bearing that points off it and up.
            Scenes.after(p, 150, () -> { if (!p.hasDisconnected()) sync(p, true); });
        } else hint(p);
    }

    /** The exchange gives up HORIZON-01: the world knows where the big dish is, and the player hears its bearing if it's been sited. */
    private static void horizon(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Optional<BlockPos> dish = Anchors.block(level.getServer().overworld().getSeed(), HORIZON_ANCHOR);
        if (dish.isPresent()) {
            int bearing = Waypoints.bearing(p.blockPosition(), dish.get());
            int rounded = (int) Math.round(Waypoints.flatDistance(dish.get(), p.blockPosition()) / 100.0) * 100;
            p.sendSystemMessage(Component.translatable("message.allclear.net.horizon", String.format("%03d", bearing),
                    Component.translatable("message.allclear.radio.dir." + RadioBlock.compass(bearing)), rounded).withStyle(ChatFormatting.GOLD));
        } else p.sendSystemMessage(Component.translatable("message.allclear.net.horizon_logged").withStyle(ChatFormatting.GOLD));
        Thoughts.think(p, "net_horizon");
    }

    // ---------------------------------------------------------------- the net map

    /** What the map shows of one place. Kinds: see the constants. */
    public record Entry(String name, int x, int y, int z, int kind) {}

    public static final int CRASH = 0, FOUND = 1, RESTORED = 2, STEWARD = 3, AMBER = 4, HORIZON = 5, LANDING = 6, FAR_END = 7;
    /** The far dish before the hop is up, its name ending in the signal the near dish has of it (0 to 5); a station heard on the radio and not yet seen; one not heard at all (no position sent). */
    public static final int FAR_FAINT = 8, HEARD = 9, UNHEARD = 10;
    /** A station the relay's sweep has just listed and that doesn't answer: for a minute its mast blinks grey on the horizon. Not drawn on the chart. */
    public static final int LISTED = 11;
    private static long listedUntil;

    /** The net as one player knows it. {@code open}: show the map now. */
    public record NetMap(boolean open, List<Entry> entries) implements CustomPacketPayload {
        public static final Type<NetMap> TYPE = new Type<>(AllClear.id("net_map"));
        public static final StreamCodec<ByteBuf, NetMap> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBoolean(m.open());
                    ByteBufCodecs.VAR_INT.encode(buf, m.entries().size());
                    for (Entry e : m.entries()) {
                        ByteBufCodecs.STRING_UTF8.encode(buf, e.name());
                        buf.writeInt(e.x());
                        buf.writeInt(e.y());
                        buf.writeInt(e.z());
                        buf.writeByte(e.kind());
                    }
                },
                buf -> {
                    boolean open = buf.readBoolean();
                    int n = ByteBufCodecs.VAR_INT.decode(buf);
                    List<Entry> out = new ArrayList<>();
                    for (int i = 0; i < n; i++) out.add(new Entry(ByteBufCodecs.STRING_UTF8.decode(buf), buf.readInt(), buf.readInt(), buf.readInt(), buf.readByte()));
                    return new NetMap(open, out);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client side: the last net received, and what to do when the map is to be shown. */
    public static volatile List<Entry> clientEntries = List.of();
    public static Runnable clientOpen = () -> {};

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(NetMap.TYPE, NetMap.CODEC, (m, ctx) -> {
            clientEntries = List.copyOf(m.entries());
            if (m.open()) clientOpen.run();
        });
    }

    /** Everything the net map shows this player, as of now. */
    public static List<Entry> entries(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        long seed = level.getSeed();
        Data d = Data.get(level);
        AllClearState state = AllClearState.get(level);
        List<Entry> out = new ArrayList<>();
        Anchors.block(seed, Anchors.CRASH_SITE).ifPresent(c -> out.add(new Entry("crash", c.getX(), 64, c.getZ(), CRASH)));
        for (int slot = 0; slot < COUNT; slot++) {
            boolean back = isRestored(level, slot + 1);
            BlockPos at = slotPosition(level, slot);
            if (!back && !d.found(slot) || at == null) {
                // The roll lists all five. One the radio has given a bearing to is on the chart where the bearing put it; the rest are names only.
                boolean heard = at != null && (StoryEvents.data(p).getInt("NetHinted") & (1 << (slot + 1))) != 0;
                out.add(heard ? new Entry("station_" + (slot + 1), at.getX(), 80, at.getZ(), HEARD) : new Entry("station_" + (slot + 1), 0, 0, 0, UNHEARD));
                continue;
            }
            int[] top = TOP[slot];
            BlockPos light = d.site[slot] == null ? at.atY(80) : at.offset(top[0], top[1], top[2]);
            out.add(new Entry("station_" + (slot + 1), light.getX(), light.getY(), light.getZ(), back ? RESTORED : FOUND));
        }
        if (isRestored(level, 4) && d.site[FAR] != null) {
            int[] top = TOP[FAR];
            BlockPos light = d.site[FAR].offset(top[0], top[1], top[2]);
            out.add(new Entry("station_4_far", light.getX(), light.getY(), light.getZ(), FAR_END));
        } else if (d.found(3) && d.site[3] != null && d.site[FAR] != null) {
            int[] top = TOP[FAR];
            BlockPos light = d.site[FAR].offset(top[0], top[1], top[2]);
            out.add(new Entry("far_" + signal(d), light.getX(), light.getY(), light.getZ(), FAR_FAINT));
        }
        if (listedUntil > level.getGameTime())
            for (int slot = 2; slot <= 3; slot++) {
                BlockPos at = slotPosition(level, slot);
                if (at == null || isRestored(level, slot + 1)) continue;
                BlockPos light = d.site[slot] == null ? at.atY(96) : at.offset(TOP[slot][0], TOP[slot][1], TOP[slot][2]);
                out.add(new Entry("listed_" + (slot + 1), light.getX(), light.getY(), light.getZ(), LISTED));
            }
        for (BlockPos l : landings(level)) out.add(new Entry("landing", l.getX(), l.getY(), l.getZ(), LANDING));
        if (Story.has(p, "settlement_reached"))
            Anchors.block(seed, Anchors.SETTLEMENT).ifPresent(c -> out.add(new Entry("settlement", c.getX(), 64, c.getZ(), STEWARD)));
        if (Waypoints.opened(p) || Story.has(p, "facility_entered"))
            Anchors.block(seed, Anchors.FACILITY).ifPresent(c -> out.add(new Entry("facility", c.getX(), 64, c.getZ(), STEWARD)));
        STEWARD_SITES.forEach((name, pos) -> out.add(new Entry(name, pos.getX(), pos.getY(), pos.getZ(), STEWARD)));
        BlockPos ship = com.tmac2k.allclear.sky.Ship.Data.get(p.server).origin();
        if (ship != null && (state.has(AMBER_KEY) || Story.has(p, "porchlight_aboard"))) out.add(new Entry("amber", ship.getX() + 120, ship.getY() + 30, ship.getZ(), AMBER));
        if (state.has(HORIZON_KEY))
            Anchors.block(seed, HORIZON_ANCHOR).ifPresent(c -> out.add(new Entry("horizon", c.getX(), 64, c.getZ(), HORIZON)));
        return out;
    }

    /** Sends a player the net; {@code open} also shows them the map. */
    public static void sync(ServerPlayer p, boolean open) {
        if (p.connection == null || !p.connection.hasChannel(NetMap.TYPE)) return;
        PacketDistributor.sendToPlayer(p, new NetMap(open, entries(p)));
    }

    static void syncAll(ServerLevel level) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) sync(p, false);
    }

    // ---------------------------------------------------------------- dev

    /** {@code /allclear net <n>} restores a station; {@code net view <n> dx dy dz yaw pitch} stands you by one; {@code net status}. */
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> command() {
        var integer = com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, COUNT);
        return net.minecraft.commands.Commands.literal("net")
                .then(net.minecraft.commands.Commands.literal("status").executes(ctx -> {
                    ServerLevel level = ctx.getSource().getServer().overworld();
                    Data d = Data.get(level);
                    for (int slot = 0; slot < SLOTS; slot++) {
                        int s = slot;
                        ctx.getSource().sendSuccess(() -> Component.literal(anchorOf(s) + ": " + (d.site[s] != null ? "raised at " + d.site[s].toShortString()
                                : "anchor " + Anchors.block(level.getSeed(), anchorOf(s)).map(BlockPos::toShortString).orElse("none")
                                + (d.moved[s] != null ? ", looking round " + d.moved[s].toShortString() + " (move " + d.shift[s] + ")" : "") + ", try " + d.tries[s])
                                + (s < COUNT ? (d.found(s) ? ", found" : "") + (isRestored(level, s + 1) ? ", restored" : "") : "")), false);
                    }
                    return 1;
                }))
                .then(net.minecraft.commands.Commands.literal("view")
                        .then(net.minecraft.commands.Commands.argument("slot", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, SLOTS))
                                .then(net.minecraft.commands.Commands.argument("dx", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg())
                                        .then(net.minecraft.commands.Commands.argument("dy", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg())
                                                .then(net.minecraft.commands.Commands.argument("dz", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg())
                                                        .then(net.minecraft.commands.Commands.argument("yaw", com.mojang.brigadier.arguments.FloatArgumentType.floatArg())
                                                                .then(net.minecraft.commands.Commands.argument("pitch", com.mojang.brigadier.arguments.FloatArgumentType.floatArg())
                                                                        .executes(ctx -> {
                                                                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                                                                            ServerLevel level = p.server.overworld();
                                                                            int slot = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "slot") - 1;
                                                                            BlockPos at = slotPosition(level, slot);
                                                                            if (at == null) return 0;
                                                                            if (Data.get(level).site[slot] == null) {
                                                                                // Not raised yet: stand over the anchor so its ground loads, and say so.
                                                                                level.getChunk(at.getX() >> 4, at.getZ() >> 4);
                                                                                at = at.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()));
                                                                                ctx.getSource().sendSuccess(() -> Component.literal("not raised yet: wait for its ground to load, then run this again"), false);
                                                                            }
                                                                            float yaw = com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "yaw");
                                                                            BlockPos other = Data.get(level).site[slot == 3 ? FAR : 3];
                                                                            // A yaw over 900 at either dish looks down the hop at the other one.
                                                                            if (yaw > 900 && (slot == 3 || slot == FAR) && other != null)
                                                                                yaw = (float) Math.toDegrees(Math.atan2(-(other.getX() - at.getX()), other.getZ() - at.getZ()));
                                                                            p.teleportTo(level, at.getX() + 0.5 + com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "dx"),
                                                                                    at.getY() + com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "dy"),
                                                                                    at.getZ() + 0.5 + com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "dz"),
                                                                                    yaw,
                                                                                    com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "pitch"));
                                                                            return 1;
                                                                        }))))))))
                .then(net.minecraft.commands.Commands.literal("map").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    give(p, new ItemStack(MAP.get()));
                    sync(p, true);
                    return 1;
                }))
                .then(net.minecraft.commands.Commands.argument("n", integer).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "n");
                    ServerLevel level = p.server.overworld();
                    boolean was = isRestored(level, n);
                    restore(level, n, p);
                    ctx.getSource().sendSuccess(() -> Component.literal(was ? "station " + n + " was already restored" : "station " + n + " restored"), false);
                    return 1;
                }));
    }

    // ---------------------------------------------------------------- saved state

    /** Where each station stands and how far along its repair is: {@code allclear_net.dat}. */
    public static final class Data extends SavedData {
        private static final String NAME = "allclear_net";
        /** Origins by slot (0-4 the stations, 5 the far dish); null until raised. */
        public final BlockPos[] site = new BlockPos[SLOTS];
        final int[] tries = new int[SLOTS];
        /** Where each station is being looked for when its anchor's ground was taken (null: at its anchor), and how many times the search has moved. */
        public final BlockPos[] moved = new BlockPos[SLOTS];
        public final int[] shift = new int[SLOTS];
        /** Bit per slot restored while its ground was not loaded: its lamps are still owed. */
        int unlit;
        /** The exchange: the door release thrown at the guard desk, the changeover thrown in the power room. */
        public boolean door, feed;
        /** Machines players have set down inside a station: theirs, so not station plant. */
        public final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<String> plant = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
        /** The lines STEWARD has written in the exchange's sign-in book, one for each player counted in. */
        public final List<String> signed = new ArrayList<>();
        /** The generator is running. Saved, so a server that goes down on it comes back to an engine that has stalled, not one that only looks alive. */
        public boolean hold;
        /** Bit per station somebody has come across. */
        int found;
        /** The repeater's cradles; the generator's charge in ticks; the near dish's step and its mark. */
        public boolean battery, board;
        public int charge, step, target;

        public static Data get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), NAME);
        }

        public boolean found(int slot) {
            return (found & (1 << slot)) != 0;
        }

        public void find(int slot) {
            if (!found(slot)) {
                found |= 1 << slot;
                setDirty();
            }
        }

        /** Forgets every station (tests). The blocks stay where they are. */
        public void clear() {
            java.util.Arrays.fill(site, null);
            java.util.Arrays.fill(tries, 0);
            java.util.Arrays.fill(moved, null);
            java.util.Arrays.fill(shift, 0);
            unlit = 0;
            hold = false;
            door = feed = false;
            plant.clear();
            signed.clear();
            found = 0;
            battery = board = false;
            charge = step = target = 0;
            setDirty();
        }

        public static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            for (int i = 0; i < SLOTS; i++) {
                d.site[i] = NbtUtils.readBlockPos(tag, "Site" + i).orElse(null);
                d.tries[i] = tag.getInt("Tries" + i);
                d.moved[i] = NbtUtils.readBlockPos(tag, "Moved" + i).orElse(null);
                d.shift[i] = tag.getInt("Shift" + i);
            }
            d.unlit = tag.getInt("Unlit");
            d.hold = tag.getBoolean("Hold");
            d.door = tag.getBoolean("Door");
            d.feed = tag.getBoolean("Feed");
            for (net.minecraft.nbt.Tag s : tag.getList("Signed", net.minecraft.nbt.Tag.TAG_STRING)) d.signed.add(s.getAsString());
            long[] cells = tag.getLongArray("PlantAt");
            net.minecraft.nbt.ListTag ids = tag.getList("PlantId", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < cells.length && i < ids.size(); i++) d.plant.put(cells[i], ids.getString(i));
            d.found = tag.getInt("Found");
            d.battery = tag.getBoolean("Battery");
            d.board = tag.getBoolean("Board");
            d.charge = tag.getInt("Charge");
            d.step = tag.getInt("Step");
            d.target = tag.getInt("Target");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            for (int i = 0; i < SLOTS; i++) {
                if (site[i] != null) tag.put("Site" + i, NbtUtils.writeBlockPos(site[i]));
                tag.putInt("Tries" + i, tries[i]);
                if (moved[i] != null) tag.put("Moved" + i, NbtUtils.writeBlockPos(moved[i]));
                tag.putInt("Shift" + i, shift[i]);
            }
            tag.putInt("Unlit", unlit);
            tag.putBoolean("Hold", hold);
            tag.putBoolean("Door", door);
            tag.putBoolean("Feed", feed);
            net.minecraft.nbt.ListTag book = new net.minecraft.nbt.ListTag();
            for (String s : signed) book.add(net.minecraft.nbt.StringTag.valueOf(s));
            tag.put("Signed", book);
            long[] cells = plant.keySet().toLongArray();
            net.minecraft.nbt.ListTag ids = new net.minecraft.nbt.ListTag();
            for (long at : cells) ids.add(net.minecraft.nbt.StringTag.valueOf(plant.get(at)));
            tag.putLongArray("PlantAt", cells);
            tag.put("PlantId", ids);
            tag.putInt("Found", found);
            tag.putBoolean("Battery", battery);
            tag.putBoolean("Board", board);
            tag.putInt("Charge", charge);
            tag.putInt("Step", step);
            tag.putInt("Target", target);
            return tag;
        }
    }

    /** Tests: forget the stations and their world keys, and stop anything running. */
    public static void reset(ServerLevel level) {
        serverStopped();
        Data.get(level).clear();
        AllClearState state = AllClearState.get(level);
        for (int n = 1; n <= COUNT; n++) state.forgetOnce(KEY + n);
        state.forgetOnce(AMBER_KEY);
        state.forgetOnce(HORIZON_KEY);
    }
}

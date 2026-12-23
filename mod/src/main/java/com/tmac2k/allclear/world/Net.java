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
    static final int FAR = 5, SLOTS = 6;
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
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) sync(p, false); });
        bus.addListener((ServerStoppedEvent e) -> { STEWARD_SITES.clear(); stopHold(); });
    }

    // ---------------------------------------------------------------- public state

    /** How many stations have been restored in this world. */
    public static int restored(ServerLevel level) {
        return AllClearState.get(level).keysStarting(KEY).size();
    }

    public static boolean isRestored(ServerLevel level, int n) {
        return AllClearState.get(level).has(KEY + n);
    }

    /** Where station n stands: its origin once raised, else the middle of its anchor's chunk at y 0; null if unknown. */
    @Nullable
    public static BlockPos position(ServerLevel level, int n) {
        if (n < 1 || n > COUNT) return null;
        return slotPosition(level, n - 1);
    }

    @Nullable
    private static BlockPos slotPosition(ServerLevel level, int slot) {
        BlockPos site = Data.get(level).site[slot];
        return site != null ? site : Anchors.block(level.getServer().overworld().getSeed(), anchorOf(slot)).orElse(null);
    }

    /** The painted pad beside the rooftop relay, once that relay is back: somewhere the lighter can be sent. */
    public static Optional<BlockPos> landing(ServerLevel level) {
        BlockPos site = Data.get(level).site[1];
        if (site == null || !isRestored(level, 2)) return Optional.empty();
        int[] l = NetStations.Rooftop.LANDING;
        return Optional.of(site.offset(l[0], l[1], l[2]));
    }

    private static final Map<String, BlockPos> STEWARD_SITES = new LinkedHashMap<>();

    /** Marks one of STEWARD's sites on the net map, in cyan, under {@code name} (a lang key {@code net.allclear.site.<name>}, or shown as given). */
    public static void steward(String name, BlockPos pos) {
        STEWARD_SITES.put(name, pos.immutable());
    }

    /** Whether (x, z) is within {@code r} blocks of a station's anchor: nothing else should be put there. */
    public static boolean near(long seed, int x, int z, int r) {
        for (int slot = 0; slot < SLOTS; slot++) {
            Optional<BlockPos> a = Anchors.block(seed, anchorOf(slot));
            if (a.isPresent() && Math.hypot(a.get().getX() - x, a.get().getZ() - z) < r + RADIUS[slot]) return true;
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
                BlockPos want = offset(crash, angle + turn * 0.5, DISTANCE[n]);
                BlockPos found = n == 3 ? highGround(overworld, want, 128) : dryLand(overworld, want, 192);
                if (found != null && (settlement == null || Math.hypot(found.getX() - settlement.getX(), found.getZ() - settlement.getZ()) > 260)) at = found;
            }
            if (at == null) at = offset(crash, angle, DISTANCE[n]);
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
        if (t % 20 == 11) for (ServerPlayer p : level.players()) visit(p);
        tickHold(level);
    }

    /** Raises each station not yet placed whose ground is loaded. */
    public static void raiseLoaded(ServerLevel level) {
        Data d = Data.get(level);
        long seed = level.getSeed();
        for (int slot = 0; slot < SLOTS; slot++) {
            if (d.site[slot] != null) continue;
            Optional<BlockPos> a = Anchors.block(seed, anchorOf(slot));
            if (a.isEmpty()) continue;
            if (slot == 3 && Anchors.block(seed, FAR_ANCHOR).isEmpty()) continue;
            int search = 16 + 16 * Math.min(3, d.tries[slot] / 2);
            int r = search + RADIUS[slot] + 8;
            BlockPos p = a.get();
            if (!level.hasChunksAt(p.getX() - r, p.getZ() - r, p.getX() + r, p.getZ() + r)) continue;
            BlockPos site = site(level, p, slot, search, d.tries[slot] >= 8);
            if (site == null) {
                d.tries[slot]++;
                d.setDirty();
                AllClear.LOGGER.info("Net station {}: no ground within {} of {}, looking wider (try {})", anchorOf(slot), search, p, d.tries[slot]);
                continue;
            }
            place(level, slot, site);
        }
    }

    /**
     * The best ground for a station within {@code search} blocks of {@code p}: dry, as level as can be found (a dish
     * likes it high), with nothing built there and nobody living there. With {@code force}, the best spot whatever
     * stands on it. The first free block over the ground, or null.
     */
    @Nullable
    static BlockPos site(ServerLevel level, BlockPos p, int slot, int search, boolean force) {
        int reach = RADIUS[slot] * 2 / 3;
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -search; dx <= search; dx += 8)
            for (int dz = -search; dz <= search; dz += 8) {
                BlockPos g = Waypoints.ground(level, p.getX() + dx, p.getZ() + dz);
                boolean wet = !level.getFluidState(g).isEmpty() || !level.getFluidState(g.below()).isEmpty();
                if (wet && !force) continue;
                int lo = g.getY(), hi = g.getY();
                int wetNear = 0;
                for (int[] o : new int[][] {{reach, 0}, {-reach, 0}, {0, reach}, {0, -reach}, {reach / 2, reach / 2}, {-reach / 2, -reach / 2}, {reach / 2, -reach / 2}, {-reach / 2, reach / 2}}) {
                    BlockPos q = Waypoints.ground(level, g.getX() + o[0], g.getZ() + o[1]);
                    lo = Math.min(lo, q.getY());
                    hi = Math.max(hi, q.getY());
                    if (!level.getFluidState(q).isEmpty()) wetNear++;
                }
                if (!force && (Waypoints.builtNear(level, g, RADIUS[slot]) || Waypoints.inhabited(level, g, RADIUS[slot]))) continue;
                double score = (hi - lo) * 4 + wetNear * 12 + (wet ? 500 : 0) + Math.hypot(dx, dz) * 0.2;
                if (slot == 3 || slot == FAR) score -= g.getY() * 1.5;
                if (score < bestScore) { bestScore = score; best = g; }
            }
        return best;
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
        Builder.buildNow(level, DESIGN[slot], site, Rotation.NONE, site.asLong(), variant, RADIUS[slot]);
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
    }

    /** The wheel step (of {@link NetKit#DISH_STEPS}) that looks from {@code from} toward {@code to}. */
    public static int stepToward(BlockPos from, BlockPos to) {
        double bearing = Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())));
        return Math.floorMod((int) Math.round(bearing / (360.0 / NetKit.DISH_STEPS)), NetKit.DISH_STEPS);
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

    /** A player near a station: it is found; if it is already restored, they are counted in. Hints wait their turn. */
    static void visit(ServerPlayer p) {
        if (p.isSpectator() || p.serverLevel().dimension() != ServerLevel.OVERWORLD) return;
        ServerLevel level = p.serverLevel();
        Data d = Data.get(level);
        for (int slot = 0; slot < COUNT; slot++) {
            BlockPos site = d.site[slot];
            if (site == null || Waypoints.flatDistance(site, p.blockPosition()) > FIND || Math.abs(site.getY() - p.getY()) > 60) continue;
            int n = slot + 1;
            if (!d.found(slot)) {
                d.find(slot);
                syncAll(level);
            }
            if (isRestored(level, n)) award(p, n);
            else Thoughts.think(p, "net_found_" + n);
        }
        hintWhenDue(p);
    }

    /** The nearest station nobody has found that this player's chapter has opened, or 0. */
    static int nextUnfound(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Data d = Data.get(level);
        int chapter = AllClearState.get(level).getChapter();
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int slot = 0; slot < COUNT; slot++) {
            if (d.found(slot) || isRestored(level, slot + 1) || chapter < CHAPTER[slot]) continue;
            BlockPos at = slotPosition(level, slot);
            if (at == null) continue;
            double dist = Waypoints.flatDistance(at, p.blockPosition());
            if (dist < bestD) { bestD = dist; best = slot + 1; }
        }
        return best;
    }

    /** Once the short-range radio has been built and used, each unfound station is pointed at once, when the player's head is clear. */
    private static void hintWhenDue(ServerPlayer p) {
        if (!Story.has(p, "radio_called") || !Thoughts.idle(p)) return;
        int n = nextUnfound(p);
        if (n == 0) return;
        CompoundTag data = StoryEvents.data(p);
        int told = data.getInt("NetHinted");
        if ((told & (1 << n)) != 0) return;
        data.putInt("NetHinted", told | (1 << n));
        hint(p);
    }

    /** The radio's reading of the nearest dead carrier: a bearing and a rough distance. False if there is none to give. */
    public static boolean hint(ServerPlayer p) {
        int n = nextUnfound(p);
        if (n == 0) return false;
        BlockPos at = slotPosition(p.serverLevel(), n - 1);
        int bearing = Waypoints.bearing(p.blockPosition(), at);
        int rounded = Math.max(50, (int) Math.round(Waypoints.flatDistance(at, p.blockPosition()) / 50.0) * 50);
        p.sendSystemMessage(Component.translatable("message.allclear.net.hint", Component.translatable("net.allclear.site.station_" + n),
                String.format("%03d", bearing), Component.translatable("message.allclear.radio.dir." + RadioBlock.compass(bearing)), rounded).withStyle(ChatFormatting.GOLD));
        Thoughts.think(p, "net_hint");
        return true;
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
    static final int BATTERY = 0, BOARD = 1, SPEAKER = 2, SWITCH = 3, LEVER = 4, ENGINE = 5, WHEEL = 6, READOUT = 7, RACK = 8;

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
        return -1;
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ServerLevel.OVERWORLD) return;
        if (critical(Data.get(level), event.getPos()) < 0) return;
        event.setCanceled(true);
        if (event.getPlayer() instanceof ServerPlayer p) tell(p, "message.allclear.net.fixed");
    }

    private static void tell(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.GOLD), true);
    }

    /** A player works cell {@code which}. Public for tests: the same path a right-click takes. */
    public static void use(ServerLevel level, ServerPlayer p, Data d, int which) {
        switch (which) {
            case BATTERY -> socket(level, p, d, true);
            case BOARD -> socket(level, p, d, false);
            case SPEAKER -> {
                if (isRestored(level, 1)) distressLoop(p, 0);
                else tell(p, "message.allclear.net.speaker_dead");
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
            case RACK -> {
                if (isRestored(level, 5)) { tell(p, "message.allclear.net.already"); return; }
                level.playSound(null, cell(d, 4, NetStations.Exchange.RACK), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1F, 0.7F);
                restore(level, 5, p);
            }
            default -> { }
        }
    }

    /** What the battery cradle takes: a block of redstone, or anything the pack calls a battery, cell or energy tablet. */
    public static boolean isBattery(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.REDSTONE_BLOCK)) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("battery") || path.contains("energy_tablet") || path.contains("energy_cell") || path.contains("energy_cube") || path.contains("accumulator");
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
        level.setBlock(at, battery ? NetStations.Repeater.BATTERY_FITTED : NetStations.Repeater.boardFitted(), Block.UPDATE_CLIENTS);
        level.playSound(null, at, battery ? SoundEvents.COPPER_BULB_TURN_ON : SoundEvents.CHISELED_BOOKSHELF_INSERT, SoundSource.BLOCKS, 1F, 0.8F);
        if (battery) d.battery = true;
        else d.board = true;
        d.setDirty();
        if (d.battery && d.board) restore(level, 1, p);
        else tell(p, battery ? "message.allclear.net.battery_in" : "message.allclear.net.board_in");
    }

    // ---------------------------------------------------------------- the dish

    private static void turnWheel(ServerLevel level, ServerPlayer p, Data d, int by) {
        if (isRestored(level, 4)) { tell(p, "message.allclear.net.dish_locked"); return; }
        d.step = Math.floorMod(d.step + by, NetKit.DISH_STEPS);
        d.setDirty();
        BlockPos site = d.site[3];
        drawDish(level, site, d.step, false);
        readout(level, d);
        level.playSound(null, cell(d, 3, NetStations.Dish.WHEEL), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6F, 0.6F + signal(d) * 0.12F);
        if (d.step == d.target) {
            restore(level, 4, p);
            return;
        }
        tell(p, "message.allclear.net.azimuth", String.format("%03d", d.step * 360 / NetKit.DISH_STEPS), NetStations.Dish.meter(signal(d)));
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
                    if (x == 0 && z == 0 && y < 0) continue;
                    BlockPos at = pivot.offset(x, y, z);
                    if (!keep.contains(at) && !level.getBlockState(at).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
        for (NetKit.DishCell c : cells) level.setBlock(pivot.offset(c.x(), c.y(), c.z()), NetKit.dishBlock(c, lit), Block.UPDATE_CLIENTS);
    }

    // ---------------------------------------------------------------- the generator

    @Nullable private static ServerBossEvent holdBar;
    private static boolean running;
    private static int away, wave;

    public static boolean generatorRunning() {
        return running;
    }

    private static void startGenerator(ServerLevel level, ServerPlayer p, Data d) {
        if (isRestored(level, 3)) { tell(p, "message.allclear.net.already"); return; }
        if (running) { tell(p, "message.allclear.net.gen_running"); return; }
        running = true;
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
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double dist = Math.sqrt(p.distanceToSqr(engine.getX() + 0.5, engine.getY() + 0.5, engine.getZ() + 0.5));
            if (holdBar != null) {
                if (dist <= PRESENT) holdBar.addPlayer(p);
                else holdBar.removePlayer(p);
            }
            if (dist < nearestD) { nearestD = dist; nearest = p; }
        }
        if (nearest == null || nearestD > HOLD_REACH) {
            if (++away > HOLD_AWAY) stall(level, d, engine);
            return;
        }
        away = 0;
        d.charge++;
        if (holdBar != null) holdBar.setProgress(Math.min(1F, d.charge / (float) holdTicks));
        // The noise: a stack that smokes, an engine that can be heard across the valley.
        int[] st = NetStations.Tower.STACK;
        if (t % 4 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, d.site[2].getX() + st[0] + 0.5, d.site[2].getY() + st[1] + 1.1, d.site[2].getZ() + st[2] + 0.5, 1, 0.05, 0.1, 0.05, 0.01);
        if (t % 12 == 0) level.playSound(null, engine, SoundEvents.MINECART_RIDING, SoundSource.BLOCKS, 1.6F, 0.5F);
        if (wave < WAVE_AT.length && d.charge >= (long) WAVE_AT[wave] * holdTicks / 18) {
            int spawned = StoryEvents.spawnPack(level, nearest, WAVE_SIZE[wave], false);
            AllClear.LOGGER.info("[NET] tower generator wave {}: {} Restless", wave + 1, spawned);
            if (wave == 0) tell(nearest, "message.allclear.net.gen_wave");
            wave++;
        }
        if (d.charge >= holdTicks) {
            ServerPlayer by = nearest;
            stopHold();
            d.charge = holdTicks;
            d.setDirty();
            level.playSound(null, engine, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 0.8F);
            restore(level, 3, by);
        } else if (d.charge % 20 == 0) d.setDirty();
    }

    /** Nobody stayed: the engine stops. The bank keeps each third it reached; the lever starts her again. */
    private static void stall(ServerLevel level, Data d, BlockPos engine) {
        int third = Math.max(1, holdTicks / 3);
        d.charge = d.charge / third * third;
        d.setDirty();
        stopHold();
        setEngine(level, d, false);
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
        light(level, slot);
        if (n == 1) {
            d.battery = d.board = true;
            BlockPos b = cell(d, 0, NetStations.Repeater.BATTERY), c = cell(d, 0, NetStations.Repeater.BOARD);
            if (b != null) {
                level.setBlock(b, NetStations.Repeater.BATTERY_FITTED, Block.UPDATE_CLIENTS);
                level.setBlock(c, NetStations.Repeater.boardFitted(), Block.UPDATE_CLIENTS);
            }
        }
        if (n == 2) {                                     // the regional sweep: the two stations it used to hand traffic to
            d.find(2);
            d.find(3);
        }
        if (n == 3 && d.site[2] != null) {
            d.charge = holdTicks;
            setEngine(level, d, true);
        }
        if (n == 4) {
            d.find(4);                                    // the hop joins the next region: the exchange shows up
            d.step = d.target;
            if (d.site[3] != null) {
                drawDish(level, d.site[3], d.step, true);
                readout(level, d);
            }
            light(level, FAR);
            if (d.site[FAR] != null) drawDish(level, d.site[FAR], Math.floorMod(d.target + NetKit.DISH_STEPS / 2, NetKit.DISH_STEPS), true);
        }
        if (n == 5) AllClearState.get(level).firstTime(HORIZON_KEY);
        d.setDirty();
        BlockPos site = d.site[slot];
        if (site != null) level.playSound(null, site, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2F, 0.7F);
        AllClear.LOGGER.info("[NET] station {} restored ({} of {})", n, restored(level), COUNT);
        for (ServerPlayer p : level.players()) {
            boolean there = p == by || site != null && Waypoints.flatDistance(site, p.blockPosition()) <= PRESENT;
            if (there) award(p, n);
        }
        syncAll(level);
    }

    /** Counts a player in at a restored station, once: the event, the part it kept, the map, and what it has to say. */
    static void award(ServerPlayer p, int n) {
        if (!Story.award(p, KEY + n)) return;
        ServerLevel level = p.serverLevel();
        ItemStack map = new ItemStack(MAP.get());
        if (!p.getInventory().contains(map)) {
            give(p, map);
            p.sendSystemMessage(Component.translatable("message.allclear.net.map").withStyle(ChatFormatting.GOLD));
        }
        Item part = n == 3 ? RelayParts.MAST.get() : n == 4 ? RelayParts.CRYSTAL.get() : n == 5 ? RelayParts.CORE.get() : null;
        if (part != null) {
            boolean spare = p.getInventory().contains(new ItemStack(part)) || Story.has(p, n == 3 ? "part_mast" : n == 4 ? "part_crystal" : "part_core");
            give(p, new ItemStack(part));
            p.sendSystemMessage(Component.translatable(spare ? "message.allclear.net.spare" : "message.allclear.net.part", new ItemStack(part).getHoverName())
                    .withStyle(ChatFormatting.GOLD));
        }
        p.sendSystemMessage(Component.translatable("message.allclear.net.restored", Component.translatable("net.allclear.site.station_" + n), restored(level), COUNT)
                .withStyle(ChatFormatting.GOLD));
        Thoughts.think(p, "net_restored_" + n);
        switch (n) {
            case 1 -> {
                Scenes.after(p, 60, () -> distressLoop(p, 0));
                Scenes.after(p, 60 + 4 * 70, () -> firstBearing(p));
            }
            case 2 -> p.sendSystemMessage(Component.translatable("message.allclear.net.sweep").withStyle(ChatFormatting.GOLD));
            case 4 -> p.sendSystemMessage(Component.translatable("message.allclear.net.joined").withStyle(ChatFormatting.GOLD));
            case 5 -> horizon(p);
            default -> { }
        }
        if (restored(level) == COUNT) Thoughts.think(p, "net_all");
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    /** The recording the repeater has been holding for forty years, a line at a time on its speaker. */
    private static void distressLoop(ServerPlayer p, int line) {
        if (line >= 4 || p.hasDisconnected()) return;
        p.sendSystemMessage(Component.translatable("message.allclear.net.loop." + (line + 1)).withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.RECORDS, 0.5F, 0.5F + line * 0.05F);
        Scenes.after(p, 70, () -> distressLoop(p, line + 1));
    }

    /** The repeater's one live bearing: the amber light, if the player hasn't been up to it; else the next dead carrier. */
    private static void firstBearing(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos ship = com.tmac2k.allclear.sky.Ship.Data.get(level.getServer()).origin();
        BlockPos here = Data.get(level).site[0] != null ? Data.get(level).site[0] : p.blockPosition();
        if (ship != null && !Story.has(p, "porchlight_aboard")) {
            AllClearState.get(level).firstTime(AMBER_KEY);
            int bearing = Waypoints.bearing(here, ship);
            p.sendSystemMessage(Component.translatable("message.allclear.net.amber", String.format("%03d", bearing),
                    Component.translatable("message.allclear.radio.dir." + RadioBlock.compass(bearing))).withStyle(ChatFormatting.GOLD));
            Thoughts.think(p, "net_amber");
            syncAll(level);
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
            if (!back && !d.found(slot)) continue;
            BlockPos at = slotPosition(level, slot);
            if (at == null) continue;
            int[] top = TOP[slot];
            BlockPos light = d.site[slot] == null ? at.atY(80) : at.offset(top[0], top[1], top[2]);
            out.add(new Entry("station_" + (slot + 1), light.getX(), light.getY(), light.getZ(), back ? RESTORED : FOUND));
        }
        if (isRestored(level, 4) && d.site[FAR] != null) {
            int[] top = TOP[FAR];
            BlockPos light = d.site[FAR].offset(top[0], top[1], top[2]);
            out.add(new Entry("station_4_far", light.getX(), light.getY(), light.getZ(), FAR_END));
        }
        landing(level).ifPresent(l -> out.add(new Entry("landing", l.getX(), l.getY(), l.getZ(), LANDING)));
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
                                : "anchor " + Anchors.block(level.getSeed(), anchorOf(s)).map(BlockPos::toShortString).orElse("none"))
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
                                                                            p.teleportTo(level, at.getX() + 0.5 + com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "dx"),
                                                                                    at.getY() + com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "dy"),
                                                                                    at.getZ() + 0.5 + com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "dz"),
                                                                                    com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "yaw"),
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

        void find(int slot) {
            if (!found(slot)) {
                found |= 1 << slot;
                setDirty();
            }
        }

        /** Forgets every station (tests). The blocks stay where they are. */
        public void clear() {
            java.util.Arrays.fill(site, null);
            java.util.Arrays.fill(tries, 0);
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
            }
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
            }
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
        stopHold();
        Data.get(level).clear();
        AllClearState state = AllClearState.get(level);
        for (int n = 1; n <= COUNT; n++) state.forgetOnce(KEY + n);
        state.forgetOnce(AMBER_KEY);
        state.forgetOnce(HORIZON_KEY);
    }
}

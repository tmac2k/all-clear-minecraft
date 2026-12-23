package com.tmac2k.allclear.story;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.design.Horizon01;
import com.tmac2k.allclear.worldgen.design.HorizonDish;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * HORIZON-01, "the ear" (Line of Sight, slice D): where the site is, raising it a chunk at a time as its chunks
 * load, and the work the player does there by hand. Clear the nests out of the bowl; start the one generator that
 * still runs, close the yard's breakers in order, bring up the station bus and the console; fit a domeglass lens
 * in the feed horn; link the net (two ground stations must answer); then turn the dish with the two hand wheels
 * until the signal locks. Each of those is a story event, each changes what the site looks like, and the last one
 * lights the valley and finds what is sitting on the channel.
 *
 * <p>The design is {@link Horizon01}; the dish's poses are {@link HorizonDish}.
 */
public final class Horizon {
    private Horizon() {}

    public static final String ANCHOR = "horizon";
    /** Story events, in order. {@code canopy_found} is the hand-over to the next slice. */
    public static final String FOUND = "horizon_found", CLEARED = "horizon_cleared", POWER = "horizon_power", LENS = "horizon_lens",
            LINKED = "horizon_linked", CANOPY_FOUND = "canopy_found";
    static final String[] EVENTS = {FOUND, CLEARED, POWER, LENS, LINKED, CANOPY_FOUND};
    /** World keys: the site is known (the net's regional bunker sets it, or a relay nobody answers); the dish has found the ring. */
    public static final String KNOWN_KEY = "horizon_known", CANOPY_KEY = "canopy_found";
    /** The net's ground stations set a world key with this prefix as each comes up; the link needs two. */
    public static final String NET_PREFIX = "net_station_";
    public static final int NET_NEEDED = 2;

    static final int NEAR = 1700, FAR = 2200, STEP = 100, WIDER = 300, MAX_ATTEMPTS = 8;
    static final int KEEP_FROM_SETTLEMENT = 600, KEEP_FROM_FACILITY = 900;
    static final int DRAWS_PER_PASS = 6;
    /** A chunk somebody has spent this long in is somebody's home: the site goes elsewhere. */
    static final long LIVED_IN = 20L * 60 * 5;
    /** How far out a player still counts as on the site. */
    static final int ON_SITE = 150;
    static final int DRIVE_TICKS = 30;
    private static final long NONE = Long.MIN_VALUE;

    public static void register(IEventBus bus) {
        bus.addListener(Horizon::onServerTick);
        bus.addListener(Horizon::onLogin);
        bus.addListener(Horizon::onUse);
        bus.addListener(Horizon::onBreak);
        bus.addListener(Horizon::onCommands);
    }

    // ---------------------------------------------------------------- saved

    public static final class Data extends SavedData {
        static final String NAME = "allclear_horizon";
        @Nullable BlockPos origin;
        /** How many times the site has been moved off somebody's home. */
        int attempt;
        /** A chunk has been drawn: the site stays where it is. */
        boolean settled;
        final LongOpenHashSet drawn = new LongOpenHashSet();
        /** What the design reported as it was drawn: lamps (cell to zone and kind), controls (cell to id, and to the block they should be), nest cells. */
        final Long2IntOpenHashMap lamps = new Long2IntOpenHashMap(), controls = new Long2IntOpenHashMap(), controlBlocks = new Long2IntOpenHashMap(),
                nest = new Long2IntOpenHashMap();
        final long[] hearts = {NONE, NONE, NONE};
        int heartsDead, woken;
        boolean fuel, gen, yard, bus, console, cleared, lens, linked, locked;
        int pulls, breakers, valley;
        int az, el, targetAz, targetEl;
        transient long busyUntil, lockAt, lastUse;
        /** The search for a site: the next candidate to weigh, and the best so far. */
        transient int cursor;
        transient double bestScore;
        @Nullable transient BlockPos best;

        public static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), NAME);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.origin = NbtUtils.readBlockPos(tag, "Origin").orElse(null);
            d.attempt = tag.getInt("Attempt");
            d.settled = tag.getBoolean("Settled");
            for (long c : tag.getLongArray("Drawn")) d.drawn.add(c);
            read(tag, "Lamps", d.lamps);
            read(tag, "Controls", d.controls);
            read(tag, "ControlBlocks", d.controlBlocks);
            read(tag, "Nest", d.nest);
            long[] hearts = tag.getLongArray("Hearts");
            for (int i = 0; i < 3 && i < hearts.length; i++) d.hearts[i] = hearts[i];
            d.heartsDead = tag.getInt("HeartsDead");
            d.woken = tag.getInt("Woken");
            int flags = tag.getInt("Flags");
            d.fuel = (flags & 1) != 0;
            d.gen = (flags & 2) != 0;
            d.yard = (flags & 4) != 0;
            d.bus = (flags & 8) != 0;
            d.console = (flags & 16) != 0;
            d.cleared = (flags & 32) != 0;
            d.lens = (flags & 64) != 0;
            d.linked = (flags & 128) != 0;
            d.locked = (flags & 256) != 0;
            d.pulls = tag.getInt("Pulls");
            d.breakers = tag.getInt("Breakers");
            d.valley = tag.getInt("Valley");
            d.az = tag.getInt("Az");
            d.el = tag.getInt("El");
            d.targetAz = tag.getInt("TargetAz");
            d.targetEl = tag.getInt("TargetEl");
            return d;
        }

        private static void read(CompoundTag tag, String name, Long2IntOpenHashMap into) {
            long[] keys = tag.getLongArray(name);
            int[] values = tag.getIntArray(name + "Values");
            for (int i = 0; i < keys.length && i < values.length; i++) into.put(keys[i], values[i]);
        }

        private static void write(CompoundTag tag, String name, Long2IntOpenHashMap from) {
            long[] keys = new long[from.size()];
            int[] values = new int[from.size()];
            int i = 0;
            for (Long2IntMap.Entry e : from.long2IntEntrySet()) {
                keys[i] = e.getLongKey();
                values[i++] = e.getIntValue();
            }
            tag.putLongArray(name, keys);
            tag.putIntArray(name + "Values", values);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (origin != null) tag.put("Origin", NbtUtils.writeBlockPos(origin));
            tag.putInt("Attempt", attempt);
            tag.putBoolean("Settled", settled);
            tag.putLongArray("Drawn", drawn.toLongArray());
            write(tag, "Lamps", lamps);
            write(tag, "Controls", controls);
            write(tag, "ControlBlocks", controlBlocks);
            write(tag, "Nest", nest);
            tag.putLongArray("Hearts", hearts);
            tag.putInt("HeartsDead", heartsDead);
            tag.putInt("Woken", woken);
            tag.putInt("Flags", (fuel ? 1 : 0) | (gen ? 2 : 0) | (yard ? 4 : 0) | (bus ? 8 : 0) | (console ? 16 : 0) | (cleared ? 32 : 0) | (lens ? 64 : 0)
                    | (linked ? 128 : 0) | (locked ? 256 : 0));
            tag.putInt("Pulls", pulls);
            tag.putInt("Breakers", breakers);
            tag.putInt("Valley", valley);
            tag.putInt("Az", az);
            tag.putInt("El", el);
            tag.putInt("TargetAz", targetAz);
            tag.putInt("TargetEl", targetEl);
            return tag;
        }

        @Nullable public BlockPos origin() { return origin; }
        public int az() { return az; }
        public int el() { return el; }
        public int targetAz() { return targetAz; }
        public int targetEl() { return targetEl; }
        public boolean cleared() { return cleared; }
        public boolean lens() { return lens; }
        public boolean linked() { return linked; }
        public boolean locked() { return locked; }
        public int nestsDown() { return Integer.bitCount(heartsDead); }
        public int valley() { return valley; }
        public long heart(int i) { return hearts[i]; }
        /** Generator running, yard closed, console up: 0 to 3. */
        public int power() { return console ? 3 : yard ? 2 : gen ? 1 : 0; }

        /** How well the dish hears what it is looking for, 0 to 100: nothing until it can listen at all. */
        public int signal() {
            if (!console || !lens || !linked) return 0;
            if (locked) return 100;
            return (int) Math.round(Math.max(0, 100 - HorizonDish.apart(az, el, targetAz, targetEl) * 1.25));
        }

        /** Lamps lit on the console's signal meter, of eight: the eighth only at lock. */
        public int meter() {
            return locked ? 8 : Math.min(7, signal() * 8 / 100);
        }

        int mask() {
            int m = (gen ? 1 << Horizon01.GEN : 0) | (yard ? 1 << Horizon01.YARD : 0) | (console ? 1 << Horizon01.CTRL : 0) | (linked ? 1 << Horizon01.LINK : 0)
                    | (locked ? 1 << Horizon01.LOCK : 0) | (cleared ? 1 << Horizon01.CLEARED : 0) | (lens ? 1 << Horizon01.LENS : 0);
            for (int i = 0; i < Math.min(4, valley); i++) m |= 1 << Horizon01.VALLEY + i;
            return m;
        }

        public int variant() {
            return Horizon01.variant(az, el, mask());
        }

        /** Whether a lamp is on. The console's status lamps need the console. */
        boolean lit(int meta) {
            int zone = Horizon01.zone(meta);
            boolean on = zone >= Horizon01.METER ? meter() > zone - Horizon01.METER : (mask() >> zone & 1) != 0;
            return on && (Horizon01.kind(meta) != Horizon01.STATUS && Horizon01.kind(meta) != Horizon01.AMBER || console);
        }
    }

    public static Data data(ServerLevel level) {
        return Data.get(level.getServer());
    }

    // ---------------------------------------------------------------- where

    /** Puts the site at {@code origin} (the first free block over the pad, under the dish's centre) as it was left forty years ago. Tests and the dev command; a world finds its own. */
    public static void place(ServerLevel level, BlockPos origin) {
        Data d = data(level);
        d.origin = origin.immutable();
        d.settled = false;
        d.drawn.clear();
        d.lamps.clear();
        d.controls.clear();
        d.controlBlocks.clear();
        d.nest.clear();
        java.util.Arrays.fill(d.hearts, NONE);
        d.heartsDead = d.woken = 0;
        d.fuel = d.gen = d.yard = d.bus = d.console = d.cleared = d.lens = d.linked = d.locked = false;
        d.pulls = d.breakers = d.valley = 0;
        d.busyUntil = d.lockAt = d.lastUse = 0;
        seedPose(level, d);
        d.setDirty();
        Anchors.put(level.getSeed(), ANCHOR, new ChunkPos(origin));
    }

    /** Where the dish must look, and where it was left: stowed, and well round from the answer. */
    private static void seedPose(ServerLevel level, Data d) {
        java.util.Random r = new java.util.Random(level.getSeed() ^ 0x484F52495A4FL ^ d.attempt * 31L);
        d.targetEl = 2 + r.nextInt(2);
        d.targetAz = r.nextInt(HorizonDish.AZ_STEPS);
        BlockPos canopy = Anchors.block(level.getSeed(), "canopy").orElse(null);
        if (canopy != null && d.origin != null) {
            double dx = canopy.getX() - d.origin.getX(), dz = canopy.getZ() - d.origin.getZ();
            if (dx * dx + dz * dz > 64 * 64) d.targetAz = (int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 22.5) & 15;
        }
        d.az = d.targetAz + 5 + r.nextInt(6) & 15;
        d.el = 0;
    }

    /** Whether a spot is within {@code r} blocks of the dish, sideways. */
    public static boolean near(ServerLevel level, BlockPos pos, int r) {
        BlockPos o = level.dimension() == Level.OVERWORLD ? data(level).origin : null;
        if (o == null) return false;
        long dx = pos.getX() - o.getX(), dz = pos.getZ() - o.getZ();
        return dx * dx + dz * dz < (long) r * r;
    }

    /** Tests: every lamp the site has (cell to zone and kind), and every cell of nest heaped round the hearts. */
    public static Long2IntOpenHashMap lamps(ServerLevel level) {
        return data(level).lamps;
    }

    public static Long2IntOpenHashMap nest(ServerLevel level) {
        return data(level).nest;
    }

    /** Tests: the drive has stopped and no lever is springing back. */
    public static void settle(ServerLevel level) {
        Data d = data(level);
        d.busyUntil = d.lastUse = 0;
    }

    /** The compass point the dish must look to, and how far up, once it has locked (the next slice reads this). */
    public static String bearing(ServerLevel level) {
        Data d = data(level);
        return COMPASS[d.targetAz & 15] + " " + (int) HorizonDish.EL[d.targetEl];
    }

    static final String[] COMPASS = {"N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"};

    /** The candidates for a site: rings round the lander, further out each time the site has had to move. */
    private static List<int[]> candidates(ServerLevel level, Data d, BlockPos crash) {
        long seed = level.getSeed();
        BlockPos settlement = Anchors.block(seed, Anchors.SETTLEMENT).orElse(null), facility = Anchors.block(seed, Anchors.FACILITY).orElse(null);
        double start = new java.util.Random(seed ^ 0x45415221L).nextDouble() * Math.PI * 2;
        List<int[]> out = new ArrayList<>();
        int wider = d.attempt * WIDER;
        for (int dist = NEAR + wider; dist <= FAR + wider; dist += STEP)
            for (int k = 0; k < 24; k++) {
                double a = start + k * Math.PI / 12 + dist * 0.0007;
                int x = (crash.getX() + (int) Math.round(Math.cos(a) * dist) & ~15) + 8, z = (crash.getZ() + (int) Math.round(Math.sin(a) * dist) & ~15) + 8;
                if (far(x, z, settlement, KEEP_FROM_SETTLEMENT) && far(x, z, facility, KEEP_FROM_FACILITY)) out.add(new int[]{x, z});
            }
        return out;
    }

    private static boolean far(int x, int z, @Nullable BlockPos p, int gap) {
        if (p == null) return true;
        long dx = x - p.getX(), dz = z - p.getZ();
        return dx * dx + dz * dz >= (long) gap * gap;
    }

    private static final int[][] PAD = {{0, 0}, {40, 0}, {-40, 0}, {0, 40}, {0, -40}, {70, 0}, {70, 40}, {70, -30}, {100, 20}};
    private static final int[][] RIM = {{160, 0}, {-160, 0}, {0, 160}, {0, -160}};

    /**
     * Weighs one candidate from what the terrain generator says: flat and dry where the dish and the compound
     * stand, and with higher ground round it if there is any (a valley hides a dish and shelters it). Returns the
     * score and the pad's level.
     */
    private static double[] weigh(ServerLevel level, int x, int z) {
        var source = level.getChunkSource();
        var gen = source.getGenerator();
        var state = source.randomState();
        int[] h = new int[PAD.length];
        int wet = 0, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int i = 0; i < PAD.length; i++) {
            int px = x + PAD[i][0], pz = z + PAD[i][1];
            h[i] = gen.getBaseHeight(px, pz, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
            if (gen.getBaseHeight(px, pz, Heightmap.Types.WORLD_SURFACE_WG, level, state) > h[i]) wet++;
            lo = Math.min(lo, h[i]);
            hi = Math.max(hi, h[i]);
        }
        var biome = gen.getBiomeSource().getNoiseBiome(x >> 2, h[0] >> 2, z >> 2, state.sampler());
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)) wet += 4;
        int[] sorted = h.clone();
        java.util.Arrays.sort(sorted);
        int pad = sorted[sorted.length / 2];
        double rim = 0;
        for (int[] p : RIM) rim += gen.getBaseHeight(x + p[0], z + p[1], Heightmap.Types.OCEAN_FLOOR_WG, level, state);
        double valley = Math.max(-10, Math.min(25, rim / RIM.length - pad));
        double score = valley - 3.0 * (hi - lo) - 40.0 * wet - (pad > 180 ? 50 : 0);
        return new double[]{score, pad};
    }

    /** One step of the search each tick, so a new world does not stall while it looks. */
    private static void search(ServerLevel level, Data d, int steps) {
        BlockPos crash = Anchors.block(level.getSeed(), Anchors.CRASH_SITE).orElse(null);
        if (crash == null) return;
        List<int[]> c = candidates(level, d, crash);
        if (d.cursor == 0) {
            d.best = null;
            d.bestScore = Double.NEGATIVE_INFINITY;
        }
        for (int n = 0; n < steps && d.cursor < c.size(); n++) {
            int[] at = c.get(d.cursor++);
            double[] w = weigh(level, at[0], at[1]);
            if (w[0] > d.bestScore) {
                d.bestScore = w[0];
                d.best = new BlockPos(at[0], (int) w[1], at[1]);
            }
        }
        if (d.cursor < c.size()) return;
        d.cursor = 0;
        BlockPos site = d.best != null ? d.best : new BlockPos((crash.getX() + NEAR & ~15) + 8, level.getSeaLevel() + 1, (crash.getZ() & ~15) + 8);
        AllClear.LOGGER.info("HORIZON-01: sited at {} (score {}, attempt {}, {} blocks from the lander)", site, d.bestScore, d.attempt,
                (int) Math.sqrt(site.distSqr(new BlockPos(crash.getX(), site.getY(), crash.getZ()))));
        int attempt = d.attempt;
        place(level, site);
        d.attempt = attempt;
    }

    // ---------------------------------------------------------------- tick

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Data d = Data.get(server);
        long t = server.getTickCount();
        if (d.origin == null) {
            search(level, d, 1);
            return;
        }
        if (t % 5 != 0) return;
        if (Anchors.get(level.getSeed(), ANCHOR).isEmpty()) Anchors.put(level.getSeed(), ANCHOR, new ChunkPos(d.origin));
        draw(level, d);
        if (d.origin == null) return;                                         // the site has just moved off somebody's home
        if (t % 10 == 0) {
            fitLens(level, d);
            hearts(level, d);
            for (ServerPlayer p : level.players()) if (!p.isSpectator() && near(level, p.blockPosition(), ON_SITE)) onSite(level, d, p, t);
        }
        if (t % 40 == 0) {
            relight(level, d);
            mend(level, d);
        }
        if (t % 100 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) offSite(level, d, p);
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) retro(p);
    }

    /**
     * Anyone who has already spoken to Marian Colony did so before there was an ear to find: they are given the
     * whole of it, quietly, so nothing later waits on a dish they never needed.
     */
    public static void retro(ServerPlayer p) {
        if (!Story.has(p, "marian_contact")) return;
        boolean was = Story.quiet;
        Story.quiet = true;
        try {
            for (String e : EVENTS) Story.award(p, e);
        } finally {
            Story.quiet = was;
        }
    }

    /** Everywhere: the retroactive award, and the moment the site becomes known. */
    private static void offSite(ServerLevel level, Data d, ServerPlayer p) {
        retro(p);
        if (Story.has(p, CANOPY_FOUND) || !Story.has(p, "relay_online")) return;
        // The relay is up and nothing has answered it: its survey table lists the one dish that could say why.
        AllClearState state = AllClearState.get(level);
        if (!state.has(KNOWN_KEY)) state.firstTime(KNOWN_KEY);
        Thoughts.think(p, "horizon_known");
    }

    private static int[] local(Data d, BlockPos pos) {
        return new int[]{pos.getX() - d.origin.getX(), pos.getY() - d.origin.getY(), pos.getZ() - d.origin.getZ()};
    }

    private static boolean in(int[] l, int x0, int z0, int x1, int z1) {
        return l[0] >= x0 && l[0] <= x1 && l[2] >= z0 && l[2] <= z1 && l[1] >= -1 && l[1] <= 8;
    }

    /** A player on the site: what they notice, the nests they wake, and what is already done here. */
    private static void onSite(ServerLevel level, Data d, ServerPlayer p, long t) {
        int[] l = local(d, p.blockPosition());
        if (Story.award(p, FOUND)) Thoughts.think(p, "horizon_arrive");
        if (in(l, 51, -11, 62, 9)) Thoughts.think(p, d.console ? "horizon_control_lit" : "horizon_control");
        else if (in(l, 41, 27, 65, 45)) Thoughts.think(p, "horizon_hall");
        else if (in(l, 55, -35, 73, -21)) Thoughts.think(p, "horizon_bunk");
        else if (in(l, 85, -7, 97, 5)) Thoughts.think(p, "horizon_workshop");
        else if (l[1] >= HorizonDish.PLATFORM_Y && l[0] * l[0] + l[2] * l[2] < 49 && !d.lens) Thoughts.think(p, "horizon_focus");
        if (!d.cleared)
            for (int i = 0; i < 3; i++) {
                if ((d.heartsDead >> i & 1) != 0 || (d.woken >> i & 1) != 0 || d.hearts[i] == NONE) continue;
                BlockPos heart = BlockPos.of(d.hearts[i]);
                if (heart.distSqr(p.blockPosition()) > 9 * 9) continue;
                d.woken |= 1 << i;
                d.setDirty();
                Thoughts.think(p, "horizon_nests");
                burst(level, heart, 2);
            }
        if (t % 100 != 0) return;
        // Work somebody else has already done here counts for everyone who comes to see it.
        if (d.cleared) Story.award(p, CLEARED);
        if (d.console) Story.award(p, POWER);
        if (d.lens) Story.award(p, LENS);
        if (d.linked) Story.award(p, LINKED);
        if (d.locked && (d.lockAt == 0 || level.getGameTime() - d.lockAt > 300)) Story.award(p, CANOPY_FOUND);
    }

    private static List<ServerPlayer> crowd(ServerLevel level) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && near(level, p.blockPosition(), ON_SITE)) out.add(p);
        return out;
    }

    // ---------------------------------------------------------------- drawing

    private static boolean inReach(BlockPos o, int cx, int cz) {
        int nx = Math.max(cx << 4, Math.min(o.getX(), (cx << 4) + 15)) - o.getX(), nz = Math.max(cz << 4, Math.min(o.getZ(), (cz << 4) + 15)) - o.getZ();
        return nx * nx + nz * nz <= (Horizon01.RADIUS + 12) * (Horizon01.RADIUS + 12);
    }

    /** Draws loaded chunks that have not been drawn, a few a pass and the nearest a player first. */
    static void draw(ServerLevel level, Data d) {
        BlockPos o = d.origin;
        int reach = Horizon01.RADIUS + 12;
        List<long[]> todo = null;
        boolean livedIn = false;
        for (int cx = o.getX() - reach >> 4; cx <= o.getX() + reach >> 4; cx++)
            for (int cz = o.getZ() - reach >> 4; cz <= o.getZ() + reach >> 4; cz++) {
                if (!inReach(o, cx, cz) || d.drawn.contains(ChunkPos.asLong(cx, cz))) continue;
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                livedIn |= chunk.getInhabitedTime() > LIVED_IN;
                double best = Double.MAX_VALUE;
                for (ServerPlayer p : level.players()) {
                    double dx = p.getX() - ((cx << 4) + 8), dz = p.getZ() - ((cz << 4) + 8);
                    best = Math.min(best, dx * dx + dz * dz);
                }
                if (todo == null) todo = new ArrayList<>();
                todo.add(new long[]{(long) best, cx, cz});
            }
        if (todo == null) return;
        if (!d.settled && livedIn && d.attempt < MAX_ATTEMPTS) {
            // Somebody lives here (an old world): look again, further out.
            AllClear.LOGGER.info("HORIZON-01: {} is lived in; looking further out", o);
            d.attempt++;
            d.origin = null;
            d.cursor = 0;
            d.setDirty();
            return;
        }
        todo.sort(java.util.Comparator.comparingLong(a -> a[0]));
        for (int i = 0; i < Math.min(DRAWS_PER_PASS, todo.size()); i++) drawChunk(level, d, (int) todo.get(i)[1], (int) todo.get(i)[2]);
        relight(level, d);
        mend(level, d);
    }

    private static void drawChunk(ServerLevel level, Data d, int cx, int cz) {
        Horizon01.Rec rec = new Horizon01.Rec();
        Horizon01.REC = rec;
        try {
            Builder.buildChunk(level, Horizon01.NAME, d.origin, Rotation.NONE, level.getSeed(), d.variant(), cx, cz);
        } finally {
            Horizon01.REC = null;
        }
        absorb(level, d, rec);
        d.drawn.add(ChunkPos.asLong(cx, cz));
        d.settled = true;
        d.setDirty();
    }

    private static void absorb(ServerLevel level, Data d, Horizon01.Rec rec) {
        for (int i = 0; i < rec.lamps.size(); i++) d.lamps.put(rec.lamps.getLong(i), rec.lampMeta.getInt(i));
        for (Long2IntMap.Entry e : rec.controls.long2IntEntrySet()) {
            d.controls.put(e.getLongKey(), e.getIntValue());
            BlockState s = level.getBlockState(BlockPos.of(e.getLongKey()));
            if (s.hasProperty(LeverBlock.POWERED)) s = s.setValue(LeverBlock.POWERED, false);
            d.controlBlocks.put(e.getLongKey(), Block.getId(s));
        }
        for (int i = 0; i < rec.nest.size(); i++) d.nest.put(rec.nest.getLong(i), rec.nestOf.getInt(i));
        for (int i = 0; i < 3; i++) if (rec.hearts[i] != NONE) d.hearts[i] = rec.hearts[i];
    }

    /** Draws the site now out to {@code radius} blocks from the dish, loading its chunks (tests and the dev command). */
    public static void drawNow(ServerLevel level, int radius) {
        Data d = data(level);
        if (d.origin == null) return;
        BlockPos o = d.origin;
        for (int cx = o.getX() - radius >> 4; cx <= o.getX() + radius >> 4; cx++)
            for (int cz = o.getZ() - radius >> 4; cz <= o.getZ() + radius >> 4; cz++) {
                if (!inReach(o, cx, cz)) continue;
                level.getChunk(cx, cz);
                drawChunk(level, d, cx, cz);
            }
        relight(level, d);
        mend(level, d);
    }

    /** Brings every lamp to what its zone says. A cell that no longer holds the lamp, lit or dark, is somebody's: left alone. */
    static void relight(ServerLevel level, Data d) {
        for (Long2IntMap.Entry e : d.lamps.long2IntEntrySet()) {
            BlockPos at = BlockPos.of(e.getLongKey());
            if (!level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) continue;
            boolean lit = d.lit(e.getIntValue());
            BlockState want = Horizon01.lamp(e.getIntValue(), lit), have = level.getBlockState(at);
            if (have != want && have == Horizon01.lamp(e.getIntValue(), !lit)) level.setBlock(at, want, 2);
        }
    }

    private static boolean thrown(Data d, int id) {
        return switch (id) {
            case Horizon01.FUEL -> d.fuel;
            case Horizon01.START -> d.gen;
            case Horizon01.BREAKER_INCOMER -> d.breakers >= 1;
            case Horizon01.BREAKER_T1 -> d.breakers >= 2;
            case Horizon01.BREAKER_FEEDER -> d.breakers >= 3;
            case Horizon01.BUS -> d.bus;
            case Horizon01.CONSOLE -> d.console;
            default -> false;
        };
    }

    /** Puts back any control that has gone, and sets each lever to what the plant is doing. */
    static void mend(ServerLevel level, Data d) {
        if (level.getGameTime() < d.lastUse + 14) return;                     // a lever springing back is left to do it
        for (Long2IntMap.Entry e : d.controls.long2IntEntrySet()) {
            BlockPos at = BlockPos.of(e.getLongKey());
            if (!level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) continue;
            BlockState want = Block.stateById(d.controlBlocks.get(e.getLongKey()));
            if (want.hasProperty(LeverBlock.POWERED)) want = want.setValue(LeverBlock.POWERED, thrown(d, e.getIntValue()));
            if (level.getBlockState(at) != want) level.setBlock(at, want, 2 | 16);
        }
    }

    @Nullable
    private static BlockPos control(Data d, int id) {
        for (Long2IntMap.Entry e : d.controls.long2IntEntrySet()) if (e.getIntValue() == id) return BlockPos.of(e.getLongKey());
        return null;
    }

    /** Where a control is (tests, the guidance marker). Null until its chunk has been drawn. */
    @Nullable
    public static BlockPos control(ServerLevel level, int id) {
        return control(data(level), id);
    }

    private static void lever(ServerLevel level, Data d, int id, boolean on) {
        BlockPos at = control(d, id);
        if (at == null || !level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) return;
        BlockState s = level.getBlockState(at);
        if (s.hasProperty(LeverBlock.POWERED)) level.setBlock(at, s.setValue(LeverBlock.POWERED, on), 2 | 16);
    }

    // ---------------------------------------------------------------- the nests

    private static void burst(ServerLevel level, BlockPos heart, int count) {
        for (int i = 0; i < count; i++) {
            BlockPos at = heart.offset(level.random.nextInt(5) - 2, 1, level.random.nextInt(5) - 2);
            for (int up = 0; up < 5 && !level.getBlockState(at).isAir(); up++) at = at.above();
            var r = ModEntities.RESTLESS.get().spawn(level, at, MobSpawnType.EVENT);
            if (r != null) r.setPersistenceRequired();
        }
        level.playSound(null, heart, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 1.2F, 0.7F);
    }

    /** A heart that is no longer there is a nest destroyed: what was heaped round it falls apart. */
    private static void hearts(ServerLevel level, Data d) {
        if (d.cleared) return;
        for (int i = 0; i < 3; i++) {
            if ((d.heartsDead >> i & 1) != 0 || d.hearts[i] == NONE) continue;
            BlockPos heart = BlockPos.of(d.hearts[i]);
            if (!level.hasChunk(heart.getX() >> 4, heart.getZ() >> 4) || level.getBlockState(heart) == Horizon01.HEART) continue;
            d.heartsDead |= 1 << i;
            d.setDirty();
            if ((d.woken >> i & 1) == 0) burst(level, heart, 2);
            d.woken |= 1 << i;
            crumble(level, d, i);
        }
        if (d.heartsDead == 7) clear(level, d);
    }

    private static void crumble(ServerLevel level, Data d, int nest) {
        for (Long2IntMap.Entry e : d.nest.long2IntEntrySet()) {
            if (e.getIntValue() != nest) continue;
            BlockPos at = BlockPos.of(e.getLongKey());
            BlockState s = level.getBlockState(at);
            if (s.isAir() || !level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) continue;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        BlockPos heart = BlockPos.of(d.hearts[nest]);
        level.playSound(null, heart, SoundEvents.MUD_BREAK, SoundSource.BLOCKS, 2F, 0.6F);
        level.playSound(null, heart, SoundEvents.BONE_BLOCK_BREAK, SoundSource.BLOCKS, 2F, 0.7F);
    }

    private static void clear(ServerLevel level, Data d) {
        d.cleared = true;
        d.setDirty();
        relight(level, d);
        for (ServerPlayer p : crowd(level)) {
            Story.award(p, FOUND);
            if (Story.award(p, CLEARED)) Thoughts.think(p, "horizon_cleared");
        }
    }

    // ---------------------------------------------------------------- the lens

    /** A domeglass block set in the feed horn's mouth is the lens. Only with the dish stowed: that is the only way up there. */
    private static void fitLens(ServerLevel level, Data d) {
        if (d.lens || d.el != 0) return;
        BlockPos socket = d.origin.offset(HorizonDish.SOCKET);
        if (!level.hasChunk(socket.getX() >> 4, socket.getZ() >> 4) || !level.getBlockState(socket).is(ModBlocks.DOMEGLASS.get())) return;
        d.lens = true;
        d.setDirty();
        relight(level, d);
        level.playSound(null, socket, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2F, 0.8F);
        level.playSound(null, socket, SoundEvents.COPPER_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.5F, 0.7F);
        for (ServerPlayer p : crowd(level)) {
            Story.award(p, FOUND);
            if (Story.award(p, LENS)) Thoughts.think(p, "horizon_lens");
        }
    }

    // ---------------------------------------------------------------- the controls

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = data(level);
        if (d.origin == null) return;
        int id = d.controls.get(event.getPos().asLong());
        if (id == 0) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)) return;
        if (level.getGameTime() < d.lastUse + 5) return;                      // a held button is one press
        use(level, p, id, p.isShiftKeyDown());
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = data(level);
        if (d.origin == null) return;
        long at = event.getPos().asLong();
        if (d.controls.containsKey(at) || d.lens && at == d.origin.offset(BlockPos.of(HorizonDish.lensCell(d.az, d.el))).asLong()) event.setCanceled(true);
    }

    private static void say(@Nullable ServerPlayer p, String key, Object... args) {
        if (p != null) p.displayClientMessage(Component.translatable("message.allclear_horizon." + key, args), true);
    }

    private static void sound(ServerLevel level, @Nullable BlockPos at, SoundEvent sound, float volume, float pitch) {
        if (at != null) level.playSound(null, at, sound, SoundSource.BLOCKS, volume, pitch);
    }

    /** A lever that will not stay: thrown, and back again half a second later. */
    private static void spring(ServerLevel level, Data d, int id) {
        lever(level, d, id, true);
        Scenes.after(10, () -> {
            if (!thrown(d, id)) lever(level, d, id, false);
        });
    }

    /** Works a control by hand, as a player's use does (tests call this too). {@code sneak} turns a wheel the other way. */
    public static void use(ServerLevel level, @Nullable ServerPlayer p, int id, boolean sneak) {
        Data d = data(level);
        if (d.origin == null) return;
        BlockPos at = control(d, id);
        d.lastUse = level.getGameTime();
        switch (id) {
            case Horizon01.FUEL -> {
                if (d.gen) {
                    say(p, "fuel_running");
                    return;
                }
                d.fuel = !d.fuel;
                lever(level, d, id, d.fuel);
                sound(level, at, SoundEvents.COPPER_TRAPDOOR_OPEN, 1F, d.fuel ? 0.7F : 0.5F);
                if (d.fuel) sound(level, at, SoundEvents.BUCKET_EMPTY, 0.8F, 0.6F);
                say(p, d.fuel ? "fuel_open" : "fuel_shut");
            }
            case Horizon01.START -> {
                if (d.gen) {
                    say(p, "gen_running");
                    return;
                }
                sound(level, at, SoundEvents.PISTON_EXTEND, 1.2F, 0.5F);
                if (!d.fuel) {
                    spring(level, d, id);
                    say(p, "gen_no_fuel");
                    return;
                }
                if (++d.pulls < 3) {
                    spring(level, d, id);
                    sound(level, at, SoundEvents.FIRE_EXTINGUISH, 0.6F, 0.5F + d.pulls * 0.15F);
                    if (at != null) level.sendParticles(ParticleTypes.LARGE_SMOKE, at.getX() - 6.5, at.getY() + 1.5, at.getZ() + 0.5, 8, 1.2, 0.3, 0.6, 0.01);
                    say(p, "gen_dies_" + d.pulls);
                    return;
                }
                d.gen = true;
                lever(level, d, id, true);
                sound(level, at, SoundEvents.BLAZE_SHOOT, 1.2F, 0.5F);
                sound(level, at, SoundEvents.BEACON_ACTIVATE, 2F, 0.5F);
                say(p, "gen_runs");
                for (ServerPlayer q : crowd(level)) Thoughts.think(q, "horizon_gen");
            }
            case Horizon01.BREAKER_INCOMER, Horizon01.BREAKER_T1, Horizon01.BREAKER_FEEDER -> {
                int order = id - Horizon01.BREAKER_INCOMER;
                if (d.breakers > order) {
                    say(p, "breaker_closed");
                    return;
                }
                sound(level, at, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.5F, 0.6F);
                if (!d.gen) {
                    spring(level, d, id);
                    say(p, "breaker_dead");
                    return;
                }
                if (order != d.breakers) {
                    // Out of order: it closes onto a fault, and everything trips.
                    d.breakers = 0;
                    spring(level, d, id);
                    for (int b = Horizon01.BREAKER_INCOMER; b <= Horizon01.BREAKER_FEEDER; b++) if (b != id) lever(level, d, b, false);
                    if (at != null) {
                        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 60, 0.5, 0.6, 0.5, 0.3);
                        level.sendParticles(ParticleTypes.FLASH, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 1, 0, 0, 0, 0);
                    }
                    sound(level, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.7F, 1.6F);
                    sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1.5F, 0.6F);
                    say(p, "breaker_trip");
                    if (p != null) Thoughts.think(p, "horizon_trip");
                    d.setDirty();
                    return;
                }
                d.breakers++;
                lever(level, d, id, true);
                sound(level, at, SoundEvents.ANVIL_LAND, 0.4F, 0.6F);
                say(p, "breaker_" + d.breakers);
                if (d.breakers == 3) {
                    d.yard = true;
                    sound(level, at, SoundEvents.BEACON_POWER_SELECT, 2F, 0.6F);
                    for (ServerPlayer q : crowd(level)) Thoughts.think(q, "horizon_yard");
                }
            }
            case Horizon01.BUS -> {
                if (d.bus) {
                    say(p, "bus_live");
                    return;
                }
                sound(level, at, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.5F, 0.5F);
                if (!d.yard) {
                    spring(level, d, id);
                    say(p, "bus_dead");
                    return;
                }
                d.bus = true;
                lever(level, d, id, true);
                sound(level, at, SoundEvents.BEACON_AMBIENT, 1.5F, 0.7F);
                say(p, "bus_live");
            }
            case Horizon01.CONSOLE -> {
                if (d.console) {
                    say(p, "console_up");
                    return;
                }
                sound(level, at, SoundEvents.LEVER_CLICK, 1F, 0.6F);
                if (!d.bus) {
                    spring(level, d, id);
                    say(p, "console_dead");
                    return;
                }
                d.console = true;
                lever(level, d, id, true);
                sound(level, at, SoundEvents.BEACON_ACTIVATE, 2F, 1.2F);
                say(p, "console_up");
                for (ServerPlayer q : crowd(level)) {
                    Story.award(q, FOUND);
                    if (Story.award(q, POWER)) Thoughts.think(q, "horizon_power");
                }
            }
            case Horizon01.NET -> {
                sound(level, at, SoundEvents.STONE_BUTTON_CLICK_ON, 1F, 0.8F);
                if (!d.console) {
                    say(p, "console_dead");
                    return;
                }
                List<String> up = AllClearState.get(level).keysStarting(NET_PREFIX);
                if (!d.linked && up.size() < NET_NEEDED) {
                    sound(level, at, SoundEvents.NOTE_BLOCK_BASS.value(), 1F, 0.6F);
                    say(p, up.isEmpty() ? "net_none" : "net_some", up.size(), NET_NEEDED, names(up));
                    if (p != null) Thoughts.think(p, "horizon_need_net");
                    return;
                }
                say(p, "net_linked", up.isEmpty() ? "-" : names(up));
                if (d.linked) return;
                d.linked = true;
                sound(level, at, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5F, 1.2F);
                sound(level, at, SoundEvents.BEACON_POWER_SELECT, 1.5F, 1.4F);
                for (ServerPlayer q : crowd(level)) {
                    Story.award(q, FOUND);
                    if (Story.award(q, LINKED)) Thoughts.think(q, "horizon_linked");
                }
            }
            case Horizon01.WHEEL_AZ -> turn(level, p, sneak ? -1 : 1, 0);
            case Horizon01.WHEEL_EL -> turn(level, p, 0, sneak ? -1 : 1);
            default -> { }
        }
        d.setDirty();
        relight(level, d);
    }

    private static String names(List<String> keys) {
        StringBuilder out = new StringBuilder();
        for (String k : keys) out.append(out.length() == 0 ? "" : ", ").append(k.substring(NET_PREFIX.length()).replace('_', ' ').toUpperCase(java.util.Locale.ROOT));
        return out.toString();
    }

    // ---------------------------------------------------------------- the dish

    private static boolean dishLoaded(ServerLevel level, Data d) {
        BlockPos o = d.origin;
        int r = HorizonDish.REACH + 1;
        for (int cx = o.getX() - r >> 4; cx <= o.getX() + r >> 4; cx++)
            for (int cz = o.getZ() - r >> 4; cz <= o.getZ() + r >> 4; cz++)
                if (!level.hasChunk(cx, cz) || !d.drawn.contains(ChunkPos.asLong(cx, cz))) return false;
        return true;
    }

    private static boolean occupied(ServerLevel level, Data d) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            int[] l = local(d, p.blockPosition());
            if (l[1] >= HorizonDish.DECK_Y - 1 && l[0] * l[0] + l[2] * l[2] <= 42 * 42) return true;
        }
        return false;
    }

    /**
     * Moves the dish from one pose to where it stands now: every cell that was dish and is not any more is cleared,
     * every cell that is dish now is set. The mount never moves and no pose reaches into it.
     */
    static void redish(ServerLevel level, Data d, int az0, int el0) {
        BlockPos o = d.origin;
        var old = HorizonDish.cells(az0, el0);
        var now = HorizonDish.cells(d.az, d.el);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        if (old != now)
            for (var e : old.long2ByteEntrySet()) {
                long c = e.getLongKey();
                if (now.containsKey(c)) continue;
                at.set(o.getX() + BlockPos.getX(c), o.getY() + BlockPos.getY(c), o.getZ() + BlockPos.getZ(c));
                if (!level.getBlockState(at).isAir()) level.setBlock(at, air, 2 | 16);
            }
        List<BlockPos> bars = new ArrayList<>();
        for (var e : now.long2ByteEntrySet()) {
            long c = e.getLongKey();
            at.set(o.getX() + BlockPos.getX(c), o.getY() + BlockPos.getY(c), o.getZ() + BlockPos.getZ(c));
            BlockState want = HorizonDish.state(e.getByteValue(), d.lens, d.locked);
            if (e.getByteValue() == HorizonDish.PARAPET) {
                bars.add(at.immutable());
                if (level.getBlockState(at).is(want.getBlock())) continue;
            }
            if (level.getBlockState(at) != want) level.setBlock(at, want, 2 | 16);
        }
        for (BlockPos b : bars) {
            BlockState s = level.getBlockState(b), joined = Block.updateFromNeighbourShapes(s, level, b);
            if (joined != s) level.setBlock(b, joined, 2 | 16);
        }
    }

    /**
     * Turns the dish one step by hand: {@code dAz} clockwise seen from above, {@code dEl} down from the zenith.
     * False, with the reason on the console, when the drive will not move.
     */
    public static boolean turn(ServerLevel level, @Nullable ServerPlayer p, int dAz, int dEl) {
        Data d = data(level);
        if (d.origin == null) return false;
        long now = level.getGameTime();
        BlockPos wheel = control(d, dAz != 0 ? Horizon01.WHEEL_AZ : Horizon01.WHEEL_EL);
        String stop = d.locked ? "tracking" : !d.console ? "dead" : !d.cleared ? "bowl" : !d.lens ? "feed" : !d.linked ? "baseline"
                : now < d.busyUntil ? "busy" : occupied(level, d) ? "occupied" : d.el + dEl < 0 || d.el + dEl >= HorizonDish.EL_STEPS ? "limit"
                : !dishLoaded(level, d) ? "busy" : null;
        if (stop != null) {
            if (!stop.equals("busy")) sound(level, wheel, SoundEvents.CHAIN_PLACE, 1F, 0.5F);
            say(p, "drive_" + stop);
            return false;
        }
        int az0 = d.az, el0 = d.el;
        d.az = d.az + dAz & 15;
        d.el += dEl;
        d.busyUntil = now + DRIVE_TICKS;
        d.setDirty();
        redish(level, d, az0, el0);
        sound(level, wheel, SoundEvents.GRINDSTONE_USE, 1F, 0.5F);
        sound(level, d.origin.above(HorizonDish.P), SoundEvents.PISTON_CONTRACT, 6F, 0.5F);
        sound(level, d.origin.above(HorizonDish.P), SoundEvents.MINECART_RIDING, 4F, 0.4F);
        relight(level, d);
        for (ServerPlayer q : crowd(level)) say(q, "readout", String.format(java.util.Locale.ROOT, "%05.1f", d.az * 22.5), (int) HorizonDish.EL[d.el], d.signal());
        if (d.az == d.targetAz && d.el == d.targetEl) lock(level, d);
        return true;
    }

    /** The dish is on it: the lock relay closes, the valley lights, and there is one thing on the channel. */
    private static void lock(ServerLevel level, Data d) {
        d.locked = true;
        d.lockAt = level.getGameTime();
        d.setDirty();
        AllClearState.get(level).firstTime(CANOPY_KEY);
        redish(level, d, d.az, d.el);                                         // the rim beacons
        relight(level, d);
        BlockPos console = control(d, Horizon01.WHEEL_AZ), dish = d.origin.above(HorizonDish.P);
        sound(level, console, SoundEvents.ANVIL_LAND, 0.7F, 0.5F);
        sound(level, dish, SoundEvents.BEACON_ACTIVATE, 8F, 0.5F);
        for (int i = 0; i < 4; i++) {
            int wave = i + 1;
            Scenes.after(30 + 14 * i, () -> {
                if (!d.locked) return;
                d.valley = wave;
                d.setDirty();
                relight(level, d);
                for (ServerPlayer q : crowd(level)) q.playNotifySound(SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1F, 0.6F + wave * 0.1F);
            });
        }
        Scenes.after(20, () -> {
            for (ServerPlayer q : crowd(level)) {
                q.sendSystemMessage(Component.translatable("message.allclear_horizon.lock_1", String.format(java.util.Locale.ROOT, "%05.1f", d.az * 22.5),
                        (int) HorizonDish.EL[d.el]));
                q.sendSystemMessage(Component.translatable("message.allclear_horizon.lock_2"));
                q.sendSystemMessage(Component.translatable("message.allclear_horizon.lock_3"));
                q.playNotifySound(SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 1.5F, 0.5F);
            }
        });
        Scenes.after(90, () -> {
            if (d.locked) found(level, d);
        });
    }

    /** What the lock finds, told to everyone on the site. */
    private static void found(ServerLevel level, Data d) {
        boolean steward = !AllClearState.get(level).isStewardDestroyed();
        for (ServerPlayer q : crowd(level)) {
            for (String e : EVENTS) if (!e.equals(CANOPY_FOUND)) Story.award(q, e);
            Thoughts.think(q, "horizon_carrier");
            Thoughts.say(q, "horizon_whisper", Thoughts.MARIAN);
            Thoughts.think(q, "horizon_bearing_" + d.az);
            if (steward) Thoughts.say(q, "steward_horizon_lock", Thoughts.STEWARD);
            Story.award(q, CANOPY_FOUND);
        }
    }

    // ---------------------------------------------------------------- guidance

    @Nullable
    private static GlobalPos spot(ServerPlayer p, int x, int y, int z) {
        Data d = Data.get(p.server);
        if (d.origin == null || !AllClearState.get(p.server).has(KNOWN_KEY) && !Story.has(p, FOUND)) return null;
        return GlobalPos.of(Level.OVERWORLD, d.origin.offset(x, y, z));
    }

    @Nullable
    private static GlobalPos powerSpot(ServerPlayer p) {
        Data d = Data.get(p.server);
        return d.gen ? d.yard ? spot(p, 60, 1, 6) : spot(p, 82, 1, 28) : spot(p, 53, 1, 28);
    }

    /** The chapter's steps at the ear, between the relay going up and whatever answers. */
    static final List<Guidance.Step> STEPS = List.of(
            Guidance.Step.event("ear", FOUND).at(p -> spot(p, 0, 1, 0)),
            Guidance.Step.event("ear_clear", CLEARED).at(p -> spot(p, 0, HorizonDish.P + HorizonDish.V0 + 2, 0)).counting(3, p -> Data.get(p.server).nestsDown()),
            Guidance.Step.event("ear_power", POWER).at(Horizon::powerSpot).counting(3, p -> Data.get(p.server).power()),
            Guidance.Step.event("ear_lens", LENS).at(p -> spot(p, 0, HorizonDish.PLATFORM_Y + 1, 0)),
            Guidance.Step.event("ear_link", LINKED).at(p -> spot(p, 54, 1, 5))
                    .counting(NET_NEEDED, p -> Math.min(NET_NEEDED, AllClearState.get(p.server).keysStarting(NET_PREFIX).size())),
            Guidance.Step.event("ear_turn", CANOPY_FOUND).at(p -> spot(p, 54, 1, 1)));

    /** The chapter's card with the ear's steps put in after the relay's site check. */
    static List<Guidance.Step> splice(List<Guidance.Step> chapter) {
        List<Guidance.Step> out = new ArrayList<>();
        for (Guidance.Step s : chapter) {
            out.add(s);
            if (s.id().equals("site")) out.addAll(STEPS);
        }
        return List.copyOf(out);
    }

    // ---------------------------------------------------------------- dev

    static final String[] STAGES = {"reset", "cleared", "power", "lens", "linked", "lock", "net", "where"};

    /** Finds the site now if the world has not yet (dev): the whole search in one go. */
    public static boolean siteNow(ServerLevel level) {
        Data d = data(level);
        if (d.origin != null) return true;
        search(level, d, Integer.MAX_VALUE);
        return d.origin != null;
    }

    /**
     * Dev: brings the site to a stage with everything before it done ({@code reset} puts it back as it was found;
     * {@code net} answers for two ground stations; {@code where} only reports). False for a name it does not know.
     */
    public static boolean stage(ServerLevel level, String name, @Nullable ServerPlayer p) {
        Data d = data(level);
        if (d.origin == null) return false;
        int to = java.util.Arrays.asList(STAGES).indexOf(name);
        if (to < 0) return false;
        if (to == 7) {
            if (p != null) p.sendSystemMessage(Component.literal("HORIZON-01 at " + d.origin.toShortString() + ", dish az " + d.az + " el " + d.el + ", target az "
                    + d.targetAz + " el " + d.targetEl + " (" + bearing(level) + "), power " + d.power() + ", nests down " + d.nestsDown()));
            return true;
        }
        if (to == 6) {
            AllClearState.get(level).firstTime(NET_PREFIX + "dev_one");
            AllClearState.get(level).firstTime(NET_PREFIX + "dev_two");
            return true;
        }
        if (to == 0) {
            BlockPos o = d.origin;
            int attempt = d.attempt;
            place(level, o);
            d.attempt = attempt;
            AllClearState.get(level).forgetOnce(CANOPY_KEY);
            drawNow(level, 64);
            return true;
        }
        int az0 = d.az, el0 = d.el;
        if (!d.cleared) {
            for (int i = 0; i < 3; i++) {
                if (d.hearts[i] != NONE) level.setBlock(BlockPos.of(d.hearts[i]), Blocks.AIR.defaultBlockState(), 2);
                crumbleQuiet(level, d, i);
            }
            d.heartsDead = d.woken = 7;
            d.cleared = true;
        }
        if (to >= 2) {
            d.fuel = d.gen = d.yard = d.bus = d.console = true;
            d.pulls = d.breakers = 3;
        }
        if (to >= 3) d.lens = true;
        if (to >= 4) d.linked = true;
        if (to >= 5 && !d.locked) {
            d.az = d.targetAz;
            d.el = d.targetEl;
        }
        d.setDirty();
        redish(level, d, az0, el0);
        if (to >= 5 && !d.locked) lock(level, d);
        relight(level, d);
        d.lastUse = 0;
        mend(level, d);
        if (p != null) {
            Story.award(p, FOUND);
            Story.award(p, CLEARED);
            if (to >= 2) Story.award(p, POWER);
            if (to >= 3) Story.award(p, LENS);
            if (to >= 4) Story.award(p, LINKED);
        }
        return true;
    }

    private static void crumbleQuiet(ServerLevel level, Data d, int nest) {
        for (Long2IntMap.Entry e : d.nest.long2IntEntrySet())
            if (e.getIntValue() == nest) level.setBlock(BlockPos.of(e.getLongKey()), Blocks.AIR.defaultBlockState(), 2);
    }

    private static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("allclear").requires(s -> s.hasPermission(2))
                .then(Commands.literal("goto").then(Commands.literal("horizon").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    ServerLevel level = p.server.overworld();
                    if (!siteNow(level)) {
                        // No lander in this world to measure from: put it down the road from here.
                        BlockPos at = new BlockPos((p.getBlockX() + 300 & ~15) + 8, 0, (p.getBlockZ() & ~15) + 8);
                        level.getChunk(at.getX() >> 4, at.getZ() >> 4);
                        place(level, at.atY(level.getHeight(Heightmap.Types.OCEAN_FLOOR, at.getX(), at.getZ())));
                    }
                    drawNow(level, Horizon01.RADIUS + 12);
                    BlockPos o = data(level).origin;
                    p.teleportTo(level, o.getX() + 45.5, o.getY(), o.getZ() + 0.5, 90F, -20F);
                    return 1;
                })))
                .then(Commands.literal("horizon").then(Commands.argument("stage", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(STAGES, b))
                        .executes(ctx -> {
                            ServerLevel level = ctx.getSource().getServer().overworld();
                            String name = StringArgumentType.getString(ctx, "stage");
                            if (!stage(level, name, ctx.getSource().getPlayer())) {
                                ctx.getSource().sendFailure(Component.literal("No such stage, or no site yet (try /allclear goto horizon): " + name));
                                return 0;
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal("HORIZON-01: " + name), false);
                            return 1;
                        }))));
    }
}

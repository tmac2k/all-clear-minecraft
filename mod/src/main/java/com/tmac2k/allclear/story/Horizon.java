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
        bus.addListener(Horizon::onExplosion);
        bus.addListener(Horizon::onPiston);
        bus.addListener(Horizon::onSpawn);
        bus.addListener(Horizon::onCommands);
    }

    // ---------------------------------------------------------------- saved

    public static final class Data extends SavedData {
        static final String NAME = "allclear_horizon";
        @Nullable BlockPos origin;
        /** How many times the site has been moved off somebody's home. */
        int attempt;
        /** Chunks drawn, and chunks left alone because somebody had built or lived in them. */
        final LongOpenHashSet drawn = new LongOpenHashSet(), skipped = new LongOpenHashSet();
        /** What the design reported as it was drawn: lamps (cell to zone and kind), controls (cell to what it does: the block is rebuilt from the design, never saved), nest cells. */
        final Long2IntOpenHashMap lamps = new Long2IntOpenHashMap(), controls = new Long2IntOpenHashMap(), nest = new Long2IntOpenHashMap();
        final long[] hearts = {NONE, NONE, NONE};
        int heartsDead, woken;
        boolean fuel, gen, yard, bus, console, cleared, lens, linked, locked;
        /** The old cracked lens is out of the socket; the target has been taken from the ring itself; the lock has played out. */
        boolean socketOpen, targetFixed, sequenceDone;
        /** The console has held the target by day long enough: the relay will close in daylight. */
        boolean integrated;
        /** After the lock: 0 nothing yet, 1 the dish is lit, 2 to 5 the four waves of the valley. */
        int pulls, breakers, glow;
        int az, el, targetAz, targetEl;
        transient long busyUntil, lockAt, lastUse, doneAt;
        transient int sequenceStep, waited;
        transient long replayed, rollAt, litAt;
        /** Ticks the console has been integrating on the target by day (0: not running). */
        transient int integration;
        transient boolean dishLit;
        transient Search search;
        /** Why the drive last refused to move, or null if it moved (tests). */
         public transient String stopped;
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
            for (long c : tag.getLongArray("Skipped")) d.skipped.add(c);
            for (long c : tag.getLongArray("Drawn")) d.drawn.add(c);
            read(tag, "Lamps", d.lamps);
            read(tag, "Controls", d.controls);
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
            d.targetFixed = (flags & 512) != 0;
            d.socketOpen = (flags & 1024) != 0;
            d.sequenceDone = (flags & 2048) != 0;
            d.integrated = (flags & 4096) != 0;
            d.pulls = tag.getInt("Pulls");
            d.breakers = tag.getInt("Breakers");
            d.glow = tag.contains("Glow") ? tag.getInt("Glow") : tag.getInt("Valley") > 0 ? tag.getInt("Valley") + 1 : 0;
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
            tag.putLongArray("Skipped", skipped.toLongArray());
            tag.putLongArray("Drawn", drawn.toLongArray());
            write(tag, "Lamps", lamps);
            write(tag, "Controls", controls);
            write(tag, "Nest", nest);
            tag.putLongArray("Hearts", hearts);
            tag.putInt("HeartsDead", heartsDead);
            tag.putInt("Woken", woken);
            tag.putInt("Flags", (fuel ? 1 : 0) | (gen ? 2 : 0) | (yard ? 4 : 0) | (bus ? 8 : 0) | (console ? 16 : 0) | (cleared ? 32 : 0) | (lens ? 64 : 0)
                    | (linked ? 128 : 0) | (locked ? 256 : 0) | (targetFixed ? 512 : 0) | (socketOpen ? 1024 : 0) | (sequenceDone ? 2048 : 0) | (integrated ? 4096 : 0));
            tag.putInt("Pulls", pulls);
            tag.putInt("Breakers", breakers);
            tag.putInt("Glow", glow);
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
        /** Waves of the valley lit, 0 to 4. */
        public int valley() { return Math.max(0, glow - 1); }
        /** The dish is looking straight at it, and can hear: seven lamps. */
        public boolean onTarget() { return console && lens && linked && az == targetAz && el == targetEl; }
        public long heart(int i) { return hearts[i]; }
        /** Generator running, yard closed, console up: 0 to 3. */
        public int power() { return console ? 3 : yard ? 2 : gen ? 1 : 0; }

        /** How well the dish hears what it is looking for, 0 to 100: nothing until it can listen at all. */
        public int signal() {
            if (!console || !lens || !linked) return 0;
            if (locked) return 100;
            return (int) Math.round(Math.max(0, 100 - HorizonDish.apart(az, el, targetAz, targetEl) * 2.4));
        }

        /** Lamps lit on the console's signal meter, of eight: the eighth only at lock. */
        public int meter() {
            if (locked) return 8;
            // Integrating by day: the lamps climb again from one as the console builds its fix.
            if (integration > 0) return Math.min(7, 1 + 6 * integration / Math.max(1, integrateTicks));
            return Math.min(7, signal() * 8 / 100);
        }

        int mask() {
            int m = (gen ? 1 << Horizon01.GEN : 0) | (yard ? 1 << Horizon01.YARD : 0) | (console ? 1 << Horizon01.CTRL : 0) | (linked ? 1 << Horizon01.LINK : 0)
                    | (locked && glow >= 1 ? 1 << Horizon01.LOCK : 0) | (cleared ? 1 << Horizon01.CLEARED : 0) | (lens ? 1 << Horizon01.LENS : 0)
                    | (socketOpen ? 1 << Horizon01.OPEN : 0);
            for (int i = 0; i < Math.min(4, glow - 1); i++) m |= 1 << Horizon01.VALLEY + i;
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
        d.drawn.clear();
        d.skipped.clear();
        d.lamps.clear();
        d.controls.clear();
        d.nest.clear();
        java.util.Arrays.fill(d.hearts, NONE);
        d.heartsDead = d.woken = 0;
        d.fuel = d.gen = d.yard = d.bus = d.console = d.cleared = d.lens = d.linked = d.locked = false;
        d.socketOpen = d.targetFixed = d.sequenceDone = d.integrated = d.dishLit = false;
        d.integration = 0;
        d.rollAt = d.litAt = d.replayed = 0;
        d.pulls = d.breakers = d.glow = 0;
        d.busyUntil = d.lockAt = d.lastUse = d.doneAt = 0;
        d.sequenceStep = d.waited = 0;
        d.search = null;
        seedPose(level, d);
        d.setDirty();
        Anchors.put(level.getSeed(), ANCHOR, new ChunkPos(origin));
    }

    /**
     * Where the ring is, for the dish to find: the centre of its floor, from the ring's own code. Null while the ring
     * has no place yet, and then the dish looks to a bearing of its own that never changes. A field so tests can
     * put the ring where they like.
     */
    public static java.util.function.Function<ServerLevel, BlockPos> RING = level -> com.tmac2k.allclear.sky.Canopy.origin(level.getServer());

    /** Where the dish must end up looking: the ring's place if it has one, else null. */
    @Nullable
    public static BlockPos target(ServerLevel level) {
        return RING.apply(level);
    }

    /** Where the dish must look, and where it was left: stowed, and well round from the answer. */
    private static void seedPose(ServerLevel level, Data d) {
        java.util.Random r = new java.util.Random(level.getSeed() ^ 0x484F52495A4FL ^ d.attempt * 31L);
        d.targetEl = 2 + r.nextInt(2);
        d.targetAz = r.nextInt(HorizonDish.AZ_STEPS);
        aim(level, d);
        d.az = d.targetAz + 5 + r.nextInt(6) & 15;
        d.el = 0;
    }

    /**
     * Takes the target from where the ring really is, the first time that is known (it may be sited long after the
     * dish). Never once the dish has locked. Asked again whenever the net links and before every turn.
     */
    static void aim(ServerLevel level, Data d) {
        if (d.locked || d.targetFixed || d.origin == null) return;
        BlockPos ring = target(level);
        if (ring == null) return;
        double dx = ring.getX() - d.origin.getX(), dz = ring.getZ() - d.origin.getZ(), flat = Math.sqrt(dx * dx + dz * dz);
        if (flat > 64) d.targetAz = (int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 22.5) & 15;
        double up = ring.getY() - (d.origin.getY() + HorizonDish.P);
        if (up > 32) {
            double el = Math.toDegrees(Math.atan2(up, Math.max(1, flat)));
            int best = 1;
            for (int i = 1; i < HorizonDish.EL_STEPS; i++) if (Math.abs(HorizonDish.EL[i] - el) < Math.abs(HorizonDish.EL[best] - el)) best = i;
            d.targetEl = best;
        }
        d.targetFixed = true;
        d.setDirty();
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

    // ---------------------------------------------------------------- the search for a site

    /**
     * The search, a little each tick. It weighs candidates on rings round the lander from what the terrain generator
     * says, throws out any that are wet, steep, or near something else that is or will be there, and then surveys the
     * best that are left: the ground under the whole compound, and every chunk of the footprint that already exists,
     * loaded or on disk, for anybody's home. Nothing is placed until a candidate passes all of it; if none does, the
     * rings move out and it looks again, for as long as it takes.
     */
    static final class Search {
        int cursor;
        final List<double[]> passed = new ArrayList<>();      // {score, x, z, pad}
        int next;
        // The survey of one candidate.
        int sample, lo, hi, wetOuter;
        @Nullable List<java.util.concurrent.CompletableFuture<java.util.Optional<CompoundTag>>> reads;
        @Nullable List<ChunkPos> pending;
    }

    /** The candidates for a site: rings round the lander, further out each time the search has come up empty. */
    private static List<int[]> candidates(ServerLevel level, Data d, BlockPos crash) {
        long seed = level.getSeed();
        double start = new java.util.Random(seed ^ 0x45415221L).nextDouble() * Math.PI * 2;
        List<int[]> out = new ArrayList<>();
        // The second pass looks over the first rings again with easier rules; after that they widen, up to the last pass, and then only turn.
        int wider = Math.max(0, Math.min(d.attempt, LAST) - 1) * WIDER;
        var border = level.getWorldBorder();
        int margin = Horizon01.RADIUS + 16;
        for (int dist = NEAR + wider; dist <= FAR + wider; dist += STEP)
            for (int k = 0; k < 24; k++) {
                double a = start + k * Math.PI / 12 + dist * 0.0007 + Math.max(0, d.attempt - LAST) * 0.13;
                // Inside the world border, whatever the rings say: pulled in toward the lander until the whole site fits.
                double reach = dist;
                int x = 0, z = 0;
                for (int n = 0; n < 24; n++, reach *= 0.85) {
                    x = (crash.getX() + (int) Math.round(Math.cos(a) * reach) & ~15) + 8;
                    z = (crash.getZ() + (int) Math.round(Math.sin(a) * reach) & ~15) + 8;
                    if (border.isWithinBounds(x - margin, z - margin) && border.isWithinBounds(x + margin, z + margin)) break;
                }
                out.add(new int[]{x, z});
            }
        return out;
    }

    private static boolean far(int x, int z, @Nullable BlockPos p, int gap) {
        if (p == null) return true;
        long dx = x - p.getX(), dz = z - p.getZ();
        return dx * dx + dz * dz >= (long) gap * gap;
    }

    /** The site's reach plus a margin: nothing else of this mod's may stand this close. */
    static final int CLEARANCE = Horizon01.RADIUS + 40;

    /**
     * Whether a spot is clear of everything else that is or will be there: the settlement, the facility, the near
     * bunker, the net's stations, the pylons on the facility line, and any village the world will raise.
     */
    static boolean clearOfOthers(ServerLevel level, int x, int z) {
        long seed = level.getSeed();
        if (!far(x, z, Anchors.block(seed, Anchors.SETTLEMENT).orElse(null), KEEP_FROM_SETTLEMENT)) return false;
        if (!far(x, z, Anchors.block(seed, Anchors.FACILITY).orElse(null), KEEP_FROM_FACILITY)) return false;
        if (!far(x, z, Anchors.block(seed, Anchors.NEAR_BUNKER).orElse(null), CLEARANCE + 100)) return false;
        if (com.tmac2k.allclear.world.Net.near(seed, x, z, CLEARANCE) || com.tmac2k.allclear.world.Net.nearStation(level, x, z, CLEARANCE)) return false;
        for (BlockPos pylon : com.tmac2k.allclear.world.Waypoints.targets(seed)) if (!far(x, z, pylon, CLEARANCE)) return false;
        try {
            var sets = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
            var villages = sets.getHolder(net.minecraft.world.level.levelgen.structure.BuiltinStructureSets.VILLAGES);
            if (villages.isPresent() && level.getChunkSource().getGeneratorState().hasStructureChunkInRange(villages.get(), x >> 4, z >> 4, (Horizon01.RADIUS >> 4) + 2))
                return false;
        } catch (RuntimeException e) {
            // A generator with no structure state: nothing to avoid.
        }
        return true;
    }

    private static final int[][] PAD = {{0, 0}, {40, 0}, {-40, 0}, {0, 40}, {0, -40}, {70, 0}, {70, 40}, {70, -30}, {100, 20}};
    private static final int[][] RIM = {{140, 0}, {-140, 0}, {0, 140}, {0, -140}, {200, 0}, {-200, 0}, {0, 200}, {0, -200}};
    /** Every 16 blocks across the graded ground (the pad and the compound), and the lamps and antennas beyond it. */
    private static final int[][] GRID, OUTER;

    static {
        List<int[]> grid = new ArrayList<>(), outer = new ArrayList<>();
        for (int x = -48; x <= 112; x += 16) for (int z = -48; z <= 64; z += 16) if (Horizon01.outside(x, z) <= 4) grid.add(new int[]{x, z});
        for (int i = 0; i < 16; i++) {
            double a = Math.toRadians(i * 22.5);
            outer.add(new int[]{(int) Math.round(Math.cos(a) * 112), (int) Math.round(Math.sin(a) * 112)});
        }
        for (int[] p : new int[][]{{-62, -44}, {-74, 22}, {-18, -80}, {-30, 76}, {40, -72}}) outer.add(p);
        GRID = grid.toArray(new int[0][]);
        OUTER = outer.toArray(new int[0][]);
    }

    /**
     * The search has an end. The first pass wants a real valley; passes after it take any dry, level ground; from pass
     * {@link #EASED} any dry ground at all is taken and graded into a pad; from pass {@link #LAST} the best ground
     * left is taken even if it is wet, raised clear of the water. The rings stop widening there.
     */
    static final int PICKY = 1, EASED = 5, LAST = 8;

    /** How uneven the ground may be under the pad. It eases a little each time the search comes up empty, and stops mattering at {@link #EASED}. */
    static int slopeLimit(int attempt) {
        return attempt >= EASED ? 4096 : 20 + 2 * Math.min(10, attempt);
    }

    /** Whether ground like this can carry the site: dry everywhere under the pad (until the last passes), and no more uneven than the limit. */
    static boolean buildable(int wet, int range, int attempt) {
        return (wet == 0 || attempt >= LAST) && range <= slopeLimit(attempt);
    }

    /** The floor's height at a column from the terrain generator, and whether water stands over it. */
    private static int[] column(ServerLevel level, int x, int z) {
        var source = level.getChunkSource();
        var gen = source.getGenerator();
        int floor = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState());
        return new int[]{floor, gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, source.randomState()) > floor ? 1 : 0};
    }

    /**
     * Weighs one candidate from what the terrain generator says: dry and level where the dish and the compound
     * stand, and with higher ground round it (a real valley hides a dish, and is what the lamps are for). Returns
     * the score and the pad's level, or null for ground the site cannot stand on.
     */
    @Nullable
    private static double[] weigh(ServerLevel level, int x, int z, int attempt) {
        var source = level.getChunkSource();
        var gen = source.getGenerator();
        var state = source.randomState();
        int[] h = new int[PAD.length];
        int wet = 0, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int i = 0; i < PAD.length; i++) {
            int[] c = column(level, x + PAD[i][0], z + PAD[i][1]);
            h[i] = c[0];
            wet += c[1];
            lo = Math.min(lo, h[i]);
            hi = Math.max(hi, h[i]);
        }
        var biome = gen.getBiomeSource().getNoiseBiome(x >> 2, h[0] >> 2, z >> 2, state.sampler());
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) wet++;
        int[] sorted = h.clone();
        java.util.Arrays.sort(sorted);
        int pad = sorted[sorted.length / 2];
        if (!buildable(wet, hi - lo, attempt) || pad > 180 && attempt < EASED) return null;
        if (wet > 0) pad = Math.max(pad, level.getSeaLevel() + 1);
        double rim = 0;
        int sides = 0, sea = 0;
        for (int i = 0; i < RIM.length; i++) {
            int y = gen.getBaseHeight(x + RIM[i][0], z + RIM[i][1], Heightmap.Types.OCEAN_FLOOR_WG, level, state);
            if (y < level.getSeaLevel() - 1) sea++;
            rim += y;
            if (i < 4 && Math.max(y, gen.getBaseHeight(x + RIM[i + 4][0], z + RIM[i + 4][1], Heightmap.Types.OCEAN_FLOOR_WG, level, state)) >= pad + 12) sides++;
        }
        // The first pass wants a valley and no shore: higher ground on two sides at least, and no open water within 200 blocks.
        if (attempt < PICKY && (sides < 2 || sea > 0)) return null;
        double valley = Math.max(-10, Math.min(40, rim / RIM.length - pad));
        return new double[]{2.5 * valley + (sides >= 3 ? 30 : 0) - 12.0 * sea - 3.0 * Math.min(40, hi - lo), pad};
    }

    /** Block entities only a person leaves: a chest somebody filled, a furnace, a bed, a sign. Bee nests, spawners, pots, sculk and loot chests are the world's own. */
    private static final java.util.Set<String> HAND = java.util.Set.of("chest", "trapped_chest", "barrel", "furnace", "blast_furnace", "smoker", "hopper", "dropper",
            "dispenser", "crafter", "shulker_box", "ender_chest", "brewing_stand", "beacon", "bed", "sign", "hanging_sign", "lectern", "banner", "jukebox",
            "enchanting_table", "campfire", "comparator", "chiseled_bookshelf", "conduit");
    /** A modded block entity may be a machine or may be a wild nest: it takes this many in one chunk to call it a base. */
    static final int MACHINES = 3;

    /**
     * What one block entity says about who put it there: 2 for a person's (a vanilla thing only people place, with no
     * loot table), 1 for a modded thing that might be a machine, 0 for the world's own.
     */
    static int hand(String id, boolean loot) {
        if (loot) return 0;
        int colon = id.indexOf(':');
        String space = colon < 0 ? "minecraft" : id.substring(0, colon), path = id.substring(colon + 1);
        if (space.equals("minecraft")) return HAND.contains(path) ? 2 : 0;
        if (space.equals(AllClear.MODID)) return 2;
        return path.contains("nest") || path.contains("hive") || path.contains("spawner") || path.contains("ore") || path.contains("geode") ? 0 : 1;
    }

    /** Structures that lie under the ground and are not cut by a pad laid on top of it. */
    private static boolean buried(String id) {
        return id.equals("minecraft:mineshaft") || id.equals("minecraft:mineshaft_mesa") || id.equals("minecraft:buried_treasure") || id.equals("minecraft:ancient_city")
                || id.equals("minecraft:stronghold") || id.equals("minecraft:trial_chambers") || id.equals("minecraft:monument");
    }

    /** Whether a chunk as saved on disk is somebody's: lived in, built in, or holding a structure that stands on the surface. */
    static boolean taken(CompoundTag chunk) {
        if (chunk.getLong("InhabitedTime") > LIVED_IN) return true;
        int machines = 0;
        for (net.minecraft.nbt.Tag t : chunk.getList("block_entities", 10)) {
            CompoundTag be = (CompoundTag) t;
            int h = hand(be.getString("id"), be.contains("LootTable"));
            if (h == 2 || h == 1 && ++machines >= MACHINES) return true;
        }
        CompoundTag starts = chunk.getCompound("structures").getCompound("starts");
        for (String key : starts.getAllKeys()) {
            String id = starts.getCompound(key).getString("id");
            if (!id.isEmpty() && !id.equals("INVALID") && !buried(id)) return true;
        }
        return false;
    }

    /**
     * The same question of a loaded chunk. Once part of the site is drawn ({@code started}) only time lived there
     * counts: whatever the world has raised or grown in a chunk since the survey (a tree with a nest in it, a ruin)
     * is built over like the rest of the ground, and nothing the site needs is ever left out for it.
     */
    static boolean taken(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk, boolean started) {
        if (chunk.getInhabitedTime() > LIVED_IN) return true;
        if (started) return false;
        var structures = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        for (var e : chunk.getAllStarts().entrySet()) {
            var key = structures.getKey(e.getKey());
            if (e.getValue().isValid() && key != null && !buried(key.toString())) return true;
        }
        int machines = 0;
        for (var be : chunk.getBlockEntities().values()) {
            var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
            boolean loot = be instanceof net.minecraft.world.RandomizableContainer c && c.getLootTable() != null;
            int h = key == null ? 0 : hand(key.toString(), loot);
            if (h == 2 || h == 1 && ++machines >= MACHINES) return true;
        }
        return false;
    }

    /** Tests: whether ground like this may carry the site, whether a saved chunk is somebody's, and whether a cell is safe from a blast. */
    public static boolean buildableGround(int wet, int range, int attempt) {
        return buildable(wet, range, attempt);
    }

    public static boolean somebodys(CompoundTag chunk) {
        return taken(chunk);
    }

    public static boolean keeps(ServerLevel level, BlockPos pos) {
        Data d = data(level);
        return d.origin != null && protectedFromBlast(d, pos);
    }

    public static boolean leftAlone(ServerLevel level, int cx, int cz) {
        return data(level).skipped.contains(ChunkPos.asLong(cx, cz));
    }

    /** Tests: a chunk marked as somebody's, as the draw would; and whether a loaded chunk reads as somebody's before or after the draw has begun. */
    public static void leaveAlone(ServerLevel level, int cx, int cz) {
        data(level).skipped.add(ChunkPos.asLong(cx, cz));
    }

    public static boolean somebodys(ServerLevel level, int cx, int cz, boolean started) {
        return taken(level, level.getChunk(cx, cz), started);
    }

    /** Tests: the target taken from the ring now, if it has a place. */
    public static void aim(ServerLevel level) {
        aim(level, data(level));
    }

    /** Tests: the world as a restart leaves it, with nothing kept that is not saved. */
    public static void restart(ServerLevel level) {
        Data d = data(level);
        d.busyUntil = d.lockAt = d.lastUse = d.doneAt = 0;
        d.sequenceStep = d.waited = 0;
    }

    /** Tests: the site's state through a save and a load. */
    public static Data reloaded(ServerLevel level, CompoundTag extra) {
        CompoundTag tag = data(level).save(new CompoundTag(), level.registryAccess());
        tag.merge(extra);
        return Data.load(tag, level.registryAccess());
    }

    /** Whether any loaded chunk of a footprint at ({@code x}, {@code z}) is somebody's. Chunks on disk are read by the search. */
    static boolean takenLoaded(ServerLevel level, int x, int z) {
        int reach = Horizon01.RADIUS + 12;
        for (int cx = x - reach >> 4; cx <= x + reach >> 4; cx++)
            for (int cz = z - reach >> 4; cz <= z + reach >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk != null && taken(level, chunk, false)) return true;
            }
        return false;
    }

    /** One step of the search. With {@code wait}, disk reads are waited for (the dev command and tests); otherwise they are polled. */
    private static void search(ServerLevel level, Data d, boolean wait) {
        BlockPos crash = Anchors.block(level.getSeed(), Anchors.CRASH_SITE).orElse(null);
        if (crash == null) return;
        if (d.search == null) d.search = new Search();
        Search s = d.search;
        List<int[]> c = candidates(level, d, crash);
        if (s.cursor < c.size()) {
            int[] at = c.get(s.cursor++);
            if (clearOfOthers(level, at[0], at[1])) {
                double[] w = weigh(level, at[0], at[1], d.attempt);
                if (w != null) s.passed.add(new double[]{w[0], at[0], at[1], w[1]});
            }
            if (s.cursor == c.size()) s.passed.sort((a, b) -> Double.compare(b[0], a[0]));
            return;
        }
        if (s.next >= s.passed.size()) {
            // Nothing on these rings will do: further out.
            d.attempt++;
            d.search = null;
            d.setDirty();
            if (d.attempt % 5 == 0) AllClear.LOGGER.info("HORIZON-01: still looking for ground, {} blocks out", NEAR + d.attempt * WIDER);
            return;
        }
        double[] cand = s.passed.get(s.next);
        int x = (int) cand[1], z = (int) cand[2];
        // The ground under the whole compound, a dozen columns a tick.
        if (s.sample == 0) {
            s.lo = Integer.MAX_VALUE;
            s.hi = Integer.MIN_VALUE;
            s.wetOuter = 0;
            s.reads = null;
            s.pending = null;
        }
        int total = GRID.length + OUTER.length;
        for (int n = 0; (wait || n < 12) && s.sample < total; n++, s.sample++) {
            boolean pad = s.sample < GRID.length;
            int[] p = pad ? GRID[s.sample] : OUTER[s.sample - GRID.length];
            int[] col = column(level, x + p[0], z + p[1]);
            if (!pad) s.wetOuter += col[1];
            else if (col[1] != 0 && d.attempt < LAST || Math.max(s.hi, col[0]) - Math.min(s.lo, col[0]) > slopeLimit(d.attempt) + 4) {
                reject(s);
                return;
            } else {
                s.lo = Math.min(s.lo, col[0]);
                s.hi = Math.max(s.hi, col[0]);
            }
        }
        if (s.sample < total) return;
        if (s.wetOuter > 4 && d.attempt < LAST || takenLoaded(level, x, z)) {
            reject(s);
            return;
        }
        // Every chunk of the footprint that exists on disk and is not loaded: is it anybody's? Read a few dozen at a time.
        if (s.pending == null) {
            s.pending = new ArrayList<>();
            s.reads = new ArrayList<>();
            int reach = Horizon01.RADIUS + 12;
            for (int cx = x - reach >> 4; cx <= x + reach >> 4; cx++)
                for (int cz = z - reach >> 4; cz <= z + reach >> 4; cz++)
                    if (level.getChunkSource().getChunkNow(cx, cz) == null) s.pending.add(new ChunkPos(cx, cz));
        }
        while (true) {
            if (!batch(level, s, wait)) return;
            if (s.pending.isEmpty()) break;
            if (!wait) return;
        }
        BlockPos site = new BlockPos(x, (int) cand[3], z);
        AllClear.LOGGER.info("HORIZON-01: sited at {} (score {}, attempt {}, {} blocks from the lander)", site, cand[0], d.attempt,
                (int) Math.sqrt(site.distSqr(new BlockPos(crash.getX(), site.getY(), crash.getZ()))));
        int attempt = d.attempt;
        place(level, site);
        d.attempt = attempt;
    }

    /**
     * One batch of the disk survey. False while reads are still out, or when the candidate has just been rejected (a
     * chunk that is somebody's, or one that could not be read: ground nobody can vouch for is not free ground).
     */
    private static boolean batch(ServerLevel level, Search s, boolean wait) {
        if (s.reads.isEmpty())
            for (int n = 0; n < 32 && !s.pending.isEmpty(); n++) s.reads.add(level.getChunkSource().chunkMap.read(s.pending.remove(s.pending.size() - 1)));
        for (var f : s.reads) {
            if (!f.isDone()) {
                if (!wait) return false;
                try {
                    f.get(20, java.util.concurrent.TimeUnit.SECONDS);
                } catch (Exception e) {
                    reject(s);
                    return false;
                }
            }
            if (f.isCompletedExceptionally() || f.getNow(java.util.Optional.empty()).map(Horizon::taken).orElse(false)) {
                reject(s);
                return false;
            }
        }
        s.reads.clear();
        return true;
    }

    private static void reject(Search s) {
        s.next++;
        s.sample = 0;
        s.reads = null;
        s.pending = null;
    }

    // ---------------------------------------------------------------- tick

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Data d = Data.get(server);
        long t = server.getTickCount();
        if (d.origin == null) {
            search(level, d, false);
            // The relay is up and the ear has no place yet: say so, and say nothing about a mark.
            if (t % 100 == 0 && d.origin == null)
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    retro(p);
                    if (Story.has(p, "relay_online") && !Story.has(p, CANOPY_FOUND)) Thoughts.think(p, "horizon_unsited");
                }
            return;
        }
        if (d.locked && !d.sequenceDone) sequence(level, d);
        if (t % 5 != 0) return;
        if (Anchors.get(level.getSeed(), ANCHOR).isEmpty()) Anchors.put(level.getSeed(), ANCHOR, new ChunkPos(d.origin));
        draw(level, d);
        if (d.origin == null) return;                                         // the site has just moved off somebody's home
        if (t % 10 == 0) {
            fitLens(level, d);
            hearts(level, d);
            valley(level, d);
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator()) continue;
                if (near(level, p.blockPosition(), ON_SITE)) onSite(level, d, p, t);
                else if (p.getY() >= d.origin.getY() + 15 && near(level, p.blockPosition(), FIRST_SIGHT) && level.canSeeSky(p.blockPosition().above())
                        && Story.award(p, FOUND)) Thoughts.think(p, "horizon_arrive");
            }
        }
        if (t % 20 == 0) integrate(level, d);
        if (t % 40 == 0) {
            lightDish(level, d);
            relight(level, d);
            mend(level, d);
        }
        if (t % 100 == 0) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) offSite(level, d, p);
            mark(level, d);
            recheck(level, d);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        retro(p);
        // Somebody who logged out up in the dish may come back to find it has turned: put them at the tower door.
        ServerLevel level = p.serverLevel();
        Data d = data(level);
        if (d.origin == null || level.dimension() != Level.OVERWORLD || p.isSpectator() || p.isPassenger() || p.isFallFlying() || p.getAbilities().flying) return;
        int[] l = local(d, p.blockPosition());
        if (l[1] < HorizonDish.DECK_Y || l[1] > HorizonDish.P + HorizonDish.REACH + 8 || l[0] * l[0] + l[2] * l[2] > (HorizonDish.REACH + 2) * (HorizonDish.REACH + 2)) return;
        for (int dy = 0; dy <= 3; dy++) if (!level.getBlockState(p.blockPosition().below(dy)).isAir()) return;
        p.teleportTo(level, d.origin.getX() + 9.5, d.origin.getY(), d.origin.getZ() + 0.5, 90F, 0F);
    }

    /**
     * Anyone who has already spoken to Marian Colony did so before there was an ear to find: they are given the
     * whole of it, quietly, so nothing later waits on a dish they never needed. No caption, no sound and no item
     * comes with it; the quest book marks the quests done and leaves their rewards to be claimed or not.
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

    /** World key: somebody has looked up and seen what the dish found. Only then is it on the net map. */
    public static final String SEEN_KEY = "horizon_ring_seen";

    /**
     * What the dish found goes on the net map, in cyan, only once somebody has looked up and found it for themselves:
     * "The ring" until someone has been aboard, then by its name. The map's list is not saved, so it is put back
     * after a restart.
     */
    private static void mark(ServerLevel level, Data d) {
        BlockPos ring = d.locked && AllClearState.get(level).has(SEEN_KEY) ? target(level) : null;
        if (ring == null) return;
        boolean aboard = false;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) aboard |= Story.has(p, "canopy_aboard");
        if (aboard) AllClearState.get(level).firstTime(SEEN_KEY + "_named");
        boolean named = AllClearState.get(level).has(SEEN_KEY + "_named");
        com.tmac2k.allclear.world.Net.unsteward(named ? "ring" : "CANOPY");
        com.tmac2k.allclear.world.Net.steward(named ? "CANOPY" : "ring", ring);
    }

    /** A chunk left alone because somebody lived in it is looked at again: if they have gone, it is drawn like the rest. */
    private static void recheck(ServerLevel level, Data d) {
        if (d.skipped.isEmpty()) return;
        for (long key : d.skipped.toLongArray()) {
            var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null || taken(level, chunk, true)) continue;
            d.skipped.remove(key);
            d.setDirty();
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
                burst(level, heart, 3);
            }
        if (d.sequenceDone) discover(level, d, p);
        if (t % 100 != 0) return;
        // Work somebody else has already done here counts for everyone who comes to see it.
        if (d.cleared) Story.award(p, CLEARED);
        if (d.console) Story.award(p, POWER);
        if (d.lens) Story.award(p, LENS);
        if (d.linked) Story.award(p, LINKED);
    }

    private static final String SEEN_TAG = "allclear_horizon_locked_seen";

    /**
     * After the lock has played out: the discovery is the player's own. Out under the sky, looking where the dish
     * looks, they see what it found, and that is the event. Somebody who was not here for the lock is told what
     * they have walked into first. Nobody waits on it for ever: a minute and a half on the site is enough.
     */
    private static void discover(ServerLevel level, Data d, ServerPlayer p) {
        if (Story.has(p, CANOPY_FOUND)) return;
        long now = level.getGameTime();
        var tag = p.getPersistentData();
        if (!tag.contains(SEEN_TAG)) {
            tag.putLong(SEEN_TAG, now);
            if (!Thoughts.had(p, "horizon_whisper")) {
                Thoughts.think(p, "horizon_late");
                Thoughts.think(p, "horizon_look");
            }
        }
        boolean waited = now - tag.getLong(SEEN_TAG) > REVEAL_AFTER;
        if (!waited) {
            // The order is always: the whisper, the walk out, the valley rolling away, and only then the look up.
            if (d.glow < 5 || now - d.litAt < 60) return;
            if (!level.canSeeSky(p.blockPosition().above())) return;
            double[] to = HorizonDish.axis(d.az, d.el);
            BlockPos ring = target(level);
            if (ring != null) {
                double dx = ring.getX() - p.getX(), dy = ring.getY() - p.getEyeY(), dz = ring.getZ() - p.getZ(), len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (len > 1 && dy > 0) to = new double[]{dx / len, dy / len, dz / len};
            }
            var look = p.getLookAngle();
            if (look.x * to[0] + look.y * to[1] + look.z * to[2] < Math.cos(Math.toRadians(20))) return;
        }
        Thoughts.think(p, "horizon_ring");
        for (String e : EVENTS) Story.award(p, e);
        Thoughts.think(p, "horizon_bearing_" + d.az);
        Thoughts.think(p, "canopy_spoken_over");                                 // the answer to a hail that nothing came back from
        // Now it is on the chart, with every station that helped find it.
        AllClearState.get(level).firstTime(SEEN_KEY);
        mark(level, d);
        Scenes.after(p, 60, () -> com.tmac2k.allclear.world.Net.sync(p, true));
        if (!AllClearState.get(level).isStewardDestroyed())
            Scenes.after(p, 200, () -> {
                if (p.serverLevel().canSeeSky(p.blockPosition().above())) Thoughts.say(p, "steward_horizon_lock", Thoughts.STEWARD);
            });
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
        for (int cx = o.getX() - reach >> 4; cx <= o.getX() + reach >> 4; cx++)
            for (int cz = o.getZ() - reach >> 4; cz <= o.getZ() + reach >> 4; cz++) {
                long key = ChunkPos.asLong(cx, cz);
                if (!inReach(o, cx, cz) || d.drawn.contains(key) || d.skipped.contains(key)) continue;
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                // The second guard, after the search's survey: a chunk that is somebody's is never drawn over.
                boolean started = !d.drawn.isEmpty() || !d.skipped.isEmpty();
                if (taken(level, chunk, started)) {
                    if (!started) {
                        AllClear.LOGGER.info("HORIZON-01: {} is somebody's; looking again, further out", o);
                        d.attempt++;
                        d.origin = null;
                        d.search = null;
                        d.setDirty();
                        return;
                    }
                    AllClear.LOGGER.info("HORIZON-01: chunk {}, {} is somebody's; left as it is", cx, cz);
                    d.skipped.add(key);
                    d.setDirty();
                    continue;
                }
                double best = Double.MAX_VALUE;
                for (ServerPlayer p : level.players()) {
                    double dx = p.getX() - ((cx << 4) + 8), dz = p.getZ() - ((cz << 4) + 8);
                    best = Math.min(best, dx * dx + dz * dz);
                }
                if (todo == null) todo = new ArrayList<>();
                todo.add(new long[]{(long) best, cx, cz});
            }
        if (todo == null) return;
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
        absorb(d, rec);
        // A lamp under leaves lights nothing: open the canopy over every lamp of the valley.
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < rec.lamps.size(); i++) {
            int zone = Horizon01.zone(rec.lampMeta.getInt(i));
            if (zone < Horizon01.VALLEY || zone > Horizon01.VALLEY + 3) continue;
            BlockPos lamp = BlockPos.of(rec.lamps.getLong(i));
            for (int dx = -3; dx <= 3; dx++)
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dz * dz > 10 || !level.hasChunk(lamp.getX() + dx >> 4, lamp.getZ() + dz >> 4)) continue;
                    for (int dy = 0; dy <= 14; dy++) {
                        at.set(lamp.getX() + dx, lamp.getY() + dy, lamp.getZ() + dz);
                        if (level.getBlockState(at).is(net.minecraft.tags.BlockTags.LEAVES)) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
                    }
                }
        }
        d.drawn.add(ChunkPos.asLong(cx, cz));
        d.setDirty();
    }

    private static void absorb(Data d, Horizon01.Rec rec) {
        for (int i = 0; i < rec.lamps.size(); i++) d.lamps.put(rec.lamps.getLong(i), rec.lampMeta.getInt(i));
        d.controls.putAll(rec.controls);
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
            case Horizon01.LOCK_RELAY -> d.locked;
            default -> false;
        };
    }

    private static int lensState(Data d) {
        return d.lens ? HorizonDish.FITTED : d.socketOpen ? HorizonDish.EMPTY : HorizonDish.CRACKED;
    }

    private static BlockPos lensAt(Data d) {
        return d.origin.offset(BlockPos.of(HorizonDish.lensCell(d.az, d.el)));
    }

    /**
     * Puts back any control that has gone, with the block under or behind it, sets each lever to what the plant is
     * doing, and puts the fitted lens back if something has knocked it out. Each control's block comes from the
     * design, by what the control does.
     */
    static void mend(ServerLevel level, Data d) {
        if (level.getGameTime() < d.lastUse + 14) return;                     // a lever springing back is left to do it
        for (Long2IntMap.Entry e : d.controls.long2IntEntrySet()) {
            BlockPos at = BlockPos.of(e.getLongKey());
            if (!level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) continue;
            BlockState want = Horizon01.controlState(e.getIntValue(), thrown(d, e.getIntValue()));
            if (level.getBlockState(at) != want) level.setBlock(at, want, 2 | 16);
        }
        if (d.lens) {
            BlockPos lens = lensAt(d);
            if (level.hasChunk(lens.getX() >> 4, lens.getZ() >> 4) && !level.getBlockState(lens).is(ModBlocks.DOMEGLASS.get()))
                level.setBlock(lens, ModBlocks.DOMEGLASS.get().defaultBlockState(), 2 | 16);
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

    /**
     * A heart that is no longer there is a nest destroyed: what was heaped round it falls apart, two more come out
     * of it, and every nest still standing wakes. The last heart brings four.
     */
    private static void hearts(ServerLevel level, Data d) {
        if (d.cleared) return;
        for (int i = 0; i < 3; i++) {
            if ((d.heartsDead >> i & 1) == 0 && d.hearts[i] == NONE && !d.skipped.isEmpty()
                    && d.skipped.contains(ChunkPos.asLong(d.origin.getX() + Horizon01.NESTS[i][0] >> 4, d.origin.getZ() + Horizon01.NESTS[i][1] >> 4))) {
                // A nest that could never be built, in a chunk left to somebody else, is not one the bowl waits on.
                d.heartsDead |= 1 << i;
                d.setDirty();
            }
            if ((d.heartsDead >> i & 1) != 0 || d.hearts[i] == NONE) continue;
            BlockPos heart = BlockPos.of(d.hearts[i]);
            if (!level.hasChunk(heart.getX() >> 4, heart.getZ() >> 4) || level.getBlockState(heart) == Horizon01.HEART) continue;
            d.heartsDead |= 1 << i;
            d.woken |= 1 << i;
            d.setDirty();
            burst(level, heart, d.heartsDead == 7 ? 4 : 2);
            for (int j = 0; j < 3; j++) {
                if ((d.heartsDead >> j & 1) != 0 || (d.woken >> j & 1) != 0 || d.hearts[j] == NONE) continue;
                d.woken |= 1 << j;
                burst(level, BlockPos.of(d.hearts[j]), 3);
            }
            crumble(level, d, i);
        }
        if (d.heartsDead == 7) clear(level, d);
    }

    private static void crumble(ServerLevel level, Data d, int nest) {
        for (Long2IntMap.Entry e : d.nest.long2IntEntrySet()) {
            if (e.getIntValue() != nest) continue;
            BlockPos at = BlockPos.of(e.getLongKey());
            if (!level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) continue;
            BlockState s = level.getBlockState(at);
            if (s.isAir()) continue;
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
        level.playSound(null, d.origin.above(HorizonDish.P + HorizonDish.V0), SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 4F, 0.5F);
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
        if (!level.hasChunk(socket.getX() >> 4, socket.getZ() >> 4)) return;
        BlockState in = level.getBlockState(socket);
        if (!d.socketOpen && in != HorizonDish.OLD_LENS) {
            // The old lens has gone, by whatever hand.
            d.socketOpen = true;
            d.setDirty();
        }
        if (!in.is(ModBlocks.DOMEGLASS.get())) return;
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

    /** Where the Porchlight's lighter can set down here, once somebody has the control room up; null until then. */
    @Nullable
    public static BlockPos pad(ServerLevel level) {
        Data d = data(level);
        if (d.origin == null || !d.console) return null;
        BlockPos pad = d.origin.offset(Horizon01.PAD[0], Horizon01.PAD[1], Horizon01.PAD[2]);
        // Ground left to whoever lives on it, or not drawn yet, is no pad of ours.
        for (int cx = pad.getX() - 3 >> 4; cx <= pad.getX() + 3 >> 4; cx++)
            for (int cz = pad.getZ() - 5 >> 4; cz <= pad.getZ() + 3 >> 4; cz++)
                if (d.skipped.contains(ChunkPos.asLong(cx, cz)) || !d.drawn.contains(ChunkPos.asLong(cx, cz))) return null;
        return pad;
    }

    /** "Sign in. Somebody will want to know you came." Whoever opens the gate's book finds their own name already in it, in their own hand. */
    static void signVisitor(ServerLevel level, ServerPlayer p, BlockPos at) {
        if (!(level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) || !lectern.hasBook()) return;
        var book = lectern.getBook().copy();
        var was = book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
        if (was == null || was.pages().size() >= 40 || !was.author().equals("Gate")) return;
        String name = p.getGameProfile().getName();
        for (var page : was.pages())
            if (page.raw().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getArgs().length == 3) {
                Object who = t.getArgs()[1];
                if ((who instanceof net.minecraft.network.chat.Component c ? c.getString() : String.valueOf(who)).equals(name)) return;
            }
        long t = level.getDayTime();
        var pages = new java.util.ArrayList<>(was.pages());
        pages.add(net.minecraft.server.network.Filterable.passThrough(net.minecraft.network.chat.Component.translatable("horizon.allclear.visitor",
                t / 24000 + 1, name, String.format("%02d%02d", (t / 1000 + 6) % 24, t % 1000 * 60 / 1000))));
        book.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT,
                new net.minecraft.world.item.component.WrittenBookContent(was.title(), was.author(), was.generation(), pages, was.resolved()));
        lectern.setBook(book);
        level.sendBlockUpdated(at, lectern.getBlockState(), lectern.getBlockState(), 3);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = data(level);
        if (d.origin == null) return;
        if (event.getPos().equals(d.origin.offset(100, 0, 25)) && event.getEntity() instanceof ServerPlayer visitor) signVisitor(level, visitor, event.getPos());
        int id = d.controls.get(event.getPos().asLong());
        if (id == 0) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)) return;
        if (level.getGameTime() < d.lastUse + 5) return;                      // a held button is one press
        use(level, p, id, p.isShiftKeyDown());
    }

    /** Whether a cell is one the site keeps: a control, the block a control hangs on, or the fitted lens. */
    static boolean kept(Data d, BlockPos pos) {
        if (d.origin == null) return false;
        if (d.controls.containsKey(pos.asLong())) return true;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) if (d.controls.containsKey(pos.relative(side).asLong())) return true;
        return d.lens && pos.equals(lensAt(d));
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = data(level);
        if (d.origin == null) return;
        if (kept(d, event.getPos())) {
            // An operator in creative may clear what stands beside a control; nobody takes the control or the lens.
            boolean own = d.controls.containsKey(event.getPos().asLong()) || d.lens && event.getPos().equals(lensAt(d));
            if (!own && event.getPlayer() != null && event.getPlayer().isCreative() && event.getPlayer().hasPermissions(2)) return;
            event.setCanceled(true);
            if (event.getPlayer() instanceof ServerPlayer sp) say(sp, "bolted");
            return;
        }
        // The cracked lens comes out of the horn in one piece, more or less: something to keep.
        if (!d.lens && !d.socketOpen && event.getPos().equals(lensAt(d)) && event.getState() == HorizonDish.OLD_LENS) {
            d.socketOpen = true;
            d.setDirty();
            net.minecraft.world.item.ItemStack kept = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ORANGE_STAINED_GLASS_PANE);
            kept.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    Component.translatable("item.allclear_horizon.cracked_lens").withStyle(s -> s.withItalic(false).withColor(net.minecraft.ChatFormatting.GOLD)));
            kept.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                    Component.translatable("item.allclear_horizon.cracked_lens.lore").withStyle(net.minecraft.ChatFormatting.GRAY))));
            Block.popResource(level, event.getPos(), kept);
        }
    }

    /** No piston moves or breaks what the site keeps, or any of the dish: a lens pushed out and put back by the keeper would be Domeglass for ever. */
    private static void onPiston(net.neoforged.neoforge.event.level.PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = data(level);
        if (d.origin == null || !near(level, event.getPos(), ON_SITE)) return;
        if (protectedFromBlast(d, event.getFaceOffsetPos())) {
            event.setCanceled(true);
            return;
        }
        var helper = event.getStructureHelper();
        if (helper == null || !helper.resolve()) return;
        for (BlockPos p : helper.getToPush()) if (protectedFromBlast(d, p) || protectedFromBlast(d, p.relative(event.getDirection()))) { event.setCanceled(true); return; }
        for (BlockPos p : helper.getToDestroy()) if (protectedFromBlast(d, p)) { event.setCanceled(true); return; }
    }

    /** Explosions take nothing the site keeps, and nothing of the dish. */
    private static void onExplosion(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = data(level);
        if (d.origin == null) return;
        event.getAffectedBlocks().removeIf(pos -> protectedFromBlast(d, pos));
    }

    static boolean protectedFromBlast(Data d, BlockPos pos) {
        if (kept(d, pos)) return true;
        int[] l = local(d, pos);
        return Math.abs(l[0]) <= HorizonDish.REACH && Math.abs(l[2]) <= HorizonDish.REACH && HorizonDish.cells(d.az, d.el).containsKey(BlockPos.asLong(l[0], l[1], l[2]));
    }

    /** Nothing wanders into the yard or the buildings: no animal is born on the pad, and nothing hostile but what the nests hold. */
    private static void onSpawn(net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL && event.getSpawnType() != MobSpawnType.CHUNK_GENERATION) return;
        if (!(event.getLevel().getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = data(level);
        if (d.origin == null) return;
        double x = event.getX() - d.origin.getX(), z = event.getZ() - d.origin.getZ();
        if (Math.abs(x) < 130 && Math.abs(z) < 130 && Horizon01.outside((int) x, (int) z) <= 6) event.setSpawnCancelled(true);
    }

    private static void say(@Nullable ServerPlayer p, String key, Object... args) {
        if (p != null) p.displayClientMessage(Component.translatable("message.allclear_horizon." + key, args), true);
    }

    private static void line(ServerLevel level, String key, Object... args) {
        for (ServerPlayer q : crowd(level)) q.sendSystemMessage(Component.translatable("message.allclear_horizon." + key, args));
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

    private static boolean up5(ServerLevel level) {
        return com.tmac2k.allclear.world.Net.restored(level) >= com.tmac2k.allclear.world.Net.COUNT;
    }

    /** The net's stations that are still dark, by name, for the console to list. */
    private static String dark(ServerLevel level) {
        StringBuilder out = new StringBuilder();
        for (int n = 1; n <= com.tmac2k.allclear.world.Net.COUNT; n++)
            if (!com.tmac2k.allclear.world.Net.isRestored(level, n)) out.append(out.length() == 0 ? "" : ", ").append(STATIONS[n - 1]);
        return out.length() == 0 ? "-" : out.toString();
    }

    /** What the dish still needs, said on the console in full as it comes up: nobody should have to guess, 2 000 blocks from home. */
    private static void needs(ServerLevel level, Data d) {
        line(level, d.cleared ? "needs_bowl_ok" : "needs_bowl");
        line(level, d.lens ? "needs_feed_ok" : "needs_feed");
        int up = AllClearState.get(level).keysStarting(NET_PREFIX).size();
        if (d.linked || up >= NET_NEEDED) line(level, "needs_net_ok", up);
        else line(level, "needs_net", up, NET_NEEDED, dark(level));
    }

    /** Works a control by hand, as a player's use does (tests call this too). {@code sneak} turns a wheel the other way. */
    public static void use(ServerLevel level, @Nullable ServerPlayer p, int id, boolean sneak) {
        Data d = data(level);
        if (d.origin == null) return;
        BlockPos at = control(d, id);
        d.lastUse = level.getGameTime();
        switch (id) {
            case Horizon01.FUEL -> {
                if (d.gen || d.fuel && d.pulls > 0) {
                    say(p, d.gen ? "fuel_running" : "fuel_leave");
                    return;
                }
                d.fuel = !d.fuel;
                lever(level, d, id, d.fuel);
                sound(level, at, SoundEvents.COPPER_TRAPDOOR_OPEN, 1F, d.fuel ? 0.7F : 0.5F);
                if (d.fuel) sound(level, at, SoundEvents.BUCKET_EMPTY, 0.8F, 0.6F);
            }
            case Horizon01.START -> {
                if (d.gen) return;
                sound(level, at, SoundEvents.PISTON_EXTEND, 1.2F, 0.5F);
                // The set has no panel to read: it says what is wrong by how it dies.
                if (!d.fuel || ++d.pulls < 3) {
                    spring(level, d, id);
                    sound(level, at, SoundEvents.FIRE_EXTINGUISH, 0.6F, d.fuel ? 0.5F + d.pulls * 0.15F : 0.4F);
                    if (at != null && d.fuel) level.sendParticles(ParticleTypes.LARGE_SMOKE, at.getX() - 6.5, at.getY() + 1.5, at.getZ() + 0.5, 8, 1.2, 0.3, 0.6, 0.01);
                    if (p != null) Thoughts.think(p, d.fuel ? "horizon_gen_cold" : "horizon_gen_dies");
                    d.setDirty();
                    return;
                }
                d.gen = true;
                lever(level, d, id, true);
                sound(level, at, SoundEvents.BLAZE_SHOOT, 1.2F, 0.5F);
                sound(level, at, SoundEvents.BEACON_ACTIVATE, 2F, 0.5F);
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
                    needs(level, d);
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
                needs(level, d);
                warm(d);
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
                if (d.locked && d.sequenceDone) {
                    // The ear keeps its job: once a night it can be made to listen again.
                    long tonight = level.getDayTime() / 24000L + 1;
                    if (!night(level) || d.replayed == tonight) {
                        say(p, night(level) ? "listen_done" : "listen_day");
                        return;
                    }
                    d.replayed = tonight;
                    say(p, "listen");
                    for (int i = 0; i < 3; i++)
                        Scenes.after(20 + i * 40, () -> {
                            for (ServerPlayer q : crowd(level)) q.playNotifySound(SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 1.5F, 0.5F);
                        });
                    Scenes.after(140, () -> {
                        var stop = new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(SoundEvents.BEACON_AMBIENT.getLocation(), SoundSource.AMBIENT);
                        for (ServerPlayer q : crowd(level)) q.connection.send(stop);
                    });
                    // With the whole net listening there is more to hear, a different scrap each night.
                    String scrap = up5(level) ? new String[]{"horizon_whisper", "horizon_whisper_2", "horizon_whisper_3"}[(int) Math.floorMod(tonight, 3L)] : "horizon_whisper";
                    Scenes.after(180, () -> {
                        for (ServerPlayer q : crowd(level)) {
                            if (scrap.equals("horizon_whisper")) q.playNotifySound(WHISPER, SoundSource.VOICE, 0.7F, 1F);   // the voice says one word; the other scraps are only read
                            Thoughts.speak(q, scrap, Thoughts.MARIAN);
                        }
                    });
                    return;
                }
                List<String> up = AllClearState.get(level).keysStarting(NET_PREFIX);
                boolean enough = d.linked || up.size() >= NET_NEEDED;
                // The poll plays out on the console a line at a time; what it decides is decided now.
                say(p, "net_polling");
                for (int i = 0; i < 3; i++) Scenes.after(4 + i * 12, () -> sound(level, at, SoundEvents.NOTE_BLOCK_HAT.value(), 0.8F, 1.2F));
                for (int i = 0; i < up.size(); i++) {
                    String name = station(up.get(i));
                    Scenes.after(40 + i * 20, () -> {
                        line(level, "net_answers", name);
                        sound(level, at, SoundEvents.NOTE_BLOCK_CHIME.value(), 1F, 1.0F);
                    });
                }
                int count = up.size();
                String dark = dark(level);
                Scenes.after(40 + count * 20, () -> {
                    if (enough) line(level, count >= 5 ? "net_whole" : count >= 3 ? "net_good" : "net_enough", count);
                    else line(level, "net_need", count, NET_NEEDED, dark);
                    sound(level, at, enough ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.NOTE_BLOCK_BASS.value(), 1.2F, enough ? 1.4F : 0.6F);
                });
                if (!enough) {
                    if (p != null) Thoughts.think(p, "horizon_need_net");
                    return;
                }
                if (d.linked) return;
                d.linked = true;
                aim(level, d);
                for (ServerPlayer q : crowd(level)) {
                    Story.award(q, FOUND);
                    if (Story.award(q, LINKED)) Thoughts.think(q, "horizon_linked");
                }
            }
            case Horizon01.LOCK_RELAY -> {
                if (d.locked) {
                    say(p, "relay_closed");
                    return;
                }
                sound(level, at, SoundEvents.LEVER_CLICK, 1F, 0.5F);
                if (!d.console) {
                    spring(level, d, id);
                    say(p, "console_dead");
                    return;
                }
                if (!d.onTarget()) {
                    spring(level, d, id);
                    say(p, "relay_drops");
                    return;
                }
                if (!night(level) && !d.integrated) {
                    // The sun is in the band. The console starts to integrate on the target; the relay holds when it has.
                    spring(level, d, id);
                    if (d.integration == 0) d.integration = 1;
                    line(level, "relay_sun");
                    if (p != null) Thoughts.think(p, "horizon_sun");
                    relight(level, d);
                    return;
                }
                lock(level, d);
            }
            case Horizon01.WHEEL_AZ -> turn(level, p, sneak ? -1 : 1, 0);
            case Horizon01.WHEEL_EL -> turn(level, p, 0, sneak ? -1 : 1);
            default -> { }
        }
        d.setDirty();
        relight(level, d);
    }

    // ---------------------------------------------------------------- the dish

    /** Works out the poses the next turn could reach, off the server thread, so no step waits on one. */
    private static void warm(Data d) {
        int az = d.az, el = d.el;
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            HorizonDish.cells(az + 1, el);
            HorizonDish.cells(az - 1, el);
            if (el + 1 < HorizonDish.EL_STEPS) HorizonDish.cells(az, el + 1);
            if (el > 0) HorizonDish.cells(az, el - 1);
        });
    }

    /** Loads and, if need be, draws every chunk the dish sweeps, so a console out of sight of the far rim can still turn it. False if one is somebody's and was left alone. */
    private static boolean dishReady(ServerLevel level, Data d) {
        BlockPos o = d.origin;
        int r = HorizonDish.REACH + 1;
        for (int cx = o.getX() - r >> 4; cx <= o.getX() + r >> 4; cx++)
            for (int cz = o.getZ() - r >> 4; cz <= o.getZ() + r >> 4; cz++) {
                long key = ChunkPos.asLong(cx, cz);
                if (d.skipped.contains(key)) continue;                        // the dish turns round what it may not touch
                level.getChunk(cx, cz);
                if (!d.drawn.contains(key)) drawChunk(level, d, cx, cz);
            }
        return true;
    }

    /** Whether a living player is standing on or in the dish as it is, or where it would be after a step. Height alone does not count. */
    private static boolean occupied(ServerLevel level, Data d, int az, int el) {
        var now = HorizonDish.cells(d.az, d.el);
        var next = HorizonDish.cells(az, el);
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            int[] l = local(d, p.blockPosition());
            if (Math.abs(l[0]) > HorizonDish.REACH + 1 || Math.abs(l[2]) > HorizonDish.REACH + 1 || l[1] < HorizonDish.DECK_Y - 2) continue;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    for (int dy = -2; dy <= 2; dy++) {
                        long c = BlockPos.asLong(l[0] + dx, l[1] + dy, l[2] + dz);
                        if (now.containsKey(c) || next.containsKey(c)) return true;
                    }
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
        int lens = lensState(d);
        boolean lit = d.locked && d.glow >= 1, holes = !d.skipped.isEmpty();
        if (old != now)
            for (var e : old.long2ByteEntrySet()) {
                long c = e.getLongKey();
                if (now.containsKey(c)) continue;
                at.set(o.getX() + BlockPos.getX(c), o.getY() + BlockPos.getY(c), o.getZ() + BlockPos.getZ(c));
                if (holes && d.skipped.contains(ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4))) continue;
                if (!level.getBlockState(at).isAir()) level.setBlock(at, air, 2 | 16);
            }
        List<BlockPos> bars = new ArrayList<>();
        for (var e : now.long2ByteEntrySet()) {
            long c = e.getLongKey();
            at.set(o.getX() + BlockPos.getX(c), o.getY() + BlockPos.getY(c), o.getZ() + BlockPos.getZ(c));
            if (holes && d.skipped.contains(ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4))) continue;
            BlockState want = HorizonDish.state(e.getByteValue(), lens, lit);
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

    /** Dust off the rim: forty years of it, every time the dish moves. */
    private static void dust(ServerLevel level, Data d, int count) {
        double[] a = HorizonDish.axis(d.az, d.el);
        var white = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.WHITE_CONCRETE_POWDER.defaultBlockState());
        for (int i = 0; i < 16; i++) {
            double th = i * Math.PI / 8, rx = Math.cos(th) * 30, rz = Math.sin(th) * 30;
            level.sendParticles(white, d.origin.getX() + 0.5 + rx + a[0] * 8, d.origin.getY() + HorizonDish.P + 4 + a[1] * 8, d.origin.getZ() + 0.5 + rz + a[2] * 8, count, 2.5, 1.5, 2.5, 0.02);
        }
    }

    /**
     * Turns the dish one step by hand: {@code dAz} clockwise seen from above, {@code dEl} down from the zenith.
     * False, with the reason on the console, when the drive will not move. Turning never locks it: on the target
     * seven lamps stand steady, and the lock relay is the player's to close.
     */
    public static boolean turn(ServerLevel level, @Nullable ServerPlayer p, int dAz, int dEl) {
        Data d = data(level);
        if (d.origin == null) return false;
        long now = level.getGameTime();
        aim(level, d);
        BlockPos wheel = control(d, dAz != 0 ? Horizon01.WHEEL_AZ : Horizon01.WHEEL_EL);
        String stop = d.locked ? "tracking" : !d.console ? "dead" : !d.cleared ? "bowl" : !d.lens ? "feed" : !d.linked ? "baseline"
                : now < d.busyUntil ? "busy" : d.el + dEl < 0 || d.el + dEl >= HorizonDish.EL_STEPS ? "limit"
                : occupied(level, d, d.az + dAz & 15, d.el + dEl) ? "occupied" : null;
        if (stop == null) dishReady(level, d);
        d.stopped = stop;
        if (stop != null) {
            if (!stop.equals("busy")) sound(level, wheel, SoundEvents.CHAIN_PLACE, 1F, 0.5F);
            if (!stop.equals("baseline")) say(p, "drive_" + stop);
            else say(p, "drive_baseline", AllClearState.get(level).keysStarting(NET_PREFIX).size(), NET_NEEDED, dark(level));
            return false;
        }
        int az0 = d.az, el0 = d.el;
        d.az = d.az + dAz & 15;
        d.el += dEl;
        d.busyUntil = now + DRIVE_TICKS;
        d.setDirty();
        redish(level, d, az0, el0);
        warm(d);
        BlockPos hub = d.origin.above(HorizonDish.P);
        sound(level, wheel, SoundEvents.GRINDSTONE_USE, 1F, 0.5F);
        sound(level, hub, SoundEvents.PISTON_CONTRACT, 6F, 0.5F);
        sound(level, hub, SoundEvents.MINECART_RIDING, 4F, 0.4F);
        relight(level, d);
        int signal = d.signal();
        boolean first = false;
        for (ServerPlayer q : crowd(level)) {
            say(q, "readout", String.format(java.util.Locale.ROOT, "%05.1f", d.az * 22.5), (int) HorizonDish.EL[d.el]);
            first |= Thoughts.think(q, "horizon_moves");
            if (signal > 0) {
                q.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.3F + signal / 150F, 0.5F + signal / 100F);
                Thoughts.think(q, "horizon_first_lamp");
            }
            if (d.onTarget()) {
                q.playNotifySound(SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.6F, 1.6F);
                Thoughts.think(q, "horizon_seven");
            }
        }
        if (first) {
            sound(level, hub, SoundEvents.ANVIL_USE, 5F, 0.4F);
            for (int i = 1; i <= 3; i++) Scenes.after(i * 12, () -> dust(level, d, 14));
        }
        dust(level, d, first ? 14 : 5);
        return true;
    }

    // ---------------------------------------------------------------- the lock

    /** The lock relay closes. Everything after it is timed from here, and plays out in {@link #sequence}. */
    private static void lock(ServerLevel level, Data d) {
        d.locked = true;
        d.glow = 0;
        d.sequenceDone = false;
        d.sequenceStep = 0;
        d.rollAt = d.litAt = 0;
        d.integration = 0;
        d.lockAt = level.getGameTime();
        d.setDirty();
        AllClearState.get(level).firstTime(CANOPY_KEY);
        lever(level, d, Horizon01.LOCK_RELAY, true);
        sound(level, control(d, Horizon01.LOCK_RELAY), SoundEvents.ANVIL_LAND, 0.7F, 0.5F);
        // Nothing already waiting to be said talks over what follows.
        for (ServerPlayer q : crowd(level)) Thoughts.hold(q, SEQUENCE_TICKS);
    }

    /** Ticks after the relay closes at which each beat of the lock falls. */
    static final int[] BEATS = {40, 80, 200, 230, 250, 270, 300, 340, 380, 420, 460, 560, 680};
    /** From when somebody may walk out and have the valley light round them; how long the whole of it runs; how long the valley waits for somebody to come out; how long a player may stand on a locked site before the discovery is simply given. */
    public static final int WHISPER_AT = 460, SEQUENCE_TICKS = 700, VALLEY_WAITS = 1200, REVEAL_AFTER = 1800;
    static final int FIRST_SIGHT = 300;
    /** The whisper: "Pilgrim?", once, in a synthetic voice (tools/make-whisper.sh says whose). */
    static final SoundEvent WHISPER = SoundEvent.createVariableRangeEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("allclear_horizon", "horizon.whisper"));

    /**
     * The lock, beat by beat: the dish lights, the pad and the compound light under the window, the net is heard
     * holding, the console reads out what it has, the carrier is heard and then stopped, and into two seconds of
     * nothing comes one whisper with nothing before or after it. Then the player is left to go and look, and the
     * rest of the valley lights when they walk out into it ({@link #valley}). Not saved: a world stopped part way
     * through comes back with the valley lit and the sequence over, and whoever is there is told as a late arrival
     * would be.
     */
    private static void sequence(ServerLevel level, Data d) {
        if (d.lockAt == 0) {
            finish(level, d);
            return;
        }
        long t = level.getGameTime() - d.lockAt;
        while (d.sequenceStep < BEATS.length && t >= BEATS[d.sequenceStep]) beat(level, d, d.sequenceStep++);
        if (t >= SEQUENCE_TICKS) {
            d.sequenceDone = true;
            d.doneAt = level.getGameTime();
            d.setDirty();
        }
    }

    /**
     * The valley's later waves wait for somebody to be outside to see them: from the whisper on, the first player
     * under open sky sets them rolling away from the dish, 40 ticks apart, the bunkhouse last. If nobody comes out
     * they go by themselves a minute after the sequence ends.
     */
    private static void valley(ServerLevel level, Data d) {
        if (!d.locked || d.glow < 2 || d.glow >= 5) return;
        long now = level.getGameTime();
        if (d.lockAt == 0) {
            if (d.sequenceDone) finish(level, d);
            return;
        }
        if (d.rollAt == 0) {
            if (now - d.lockAt < WHISPER_AT + 40) return;
            boolean out = now - d.lockAt >= SEQUENCE_TICKS + VALLEY_WAITS;
            for (ServerPlayer q : crowd(level)) out |= level.canSeeSky(q.blockPosition().above());
            if (!out) return;
            d.rollAt = now;
        }
        int want = (int) Math.min(5, 3 + (now - d.rollAt) / 40);
        while (d.glow < want) {
            d.glow++;
            relight(level, d);
            for (ServerPlayer q : crowd(level)) q.playNotifySound(SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1F, 1.1F - (d.glow - 2) * 0.1F);
            if (d.glow == 5) d.litAt = now;
        }
        d.setDirty();
    }

    private static void finish(ServerLevel level, Data d) {
        d.glow = 5;
        d.sequenceDone = true;
        d.setDirty();
        relight(level, d);
    }

    private static boolean dishDrawn(ServerLevel level, Data d) {
        BlockPos o = d.origin;
        int r = HorizonDish.REACH + 1;
        for (int cx = o.getX() - r >> 4; cx <= o.getX() + r >> 4; cx++)
            for (int cz = o.getZ() - r >> 4; cz <= o.getZ() + r >> 4; cz++) {
                long key = ChunkPos.asLong(cx, cz);
                if (d.skipped.contains(key)) continue;
                if (!level.hasChunk(cx, cz) || !d.drawn.contains(key)) return false;
            }
        return true;
    }

    /** The dish's own lamps come on as soon as its chunks are there to light, however the lock was left. */
    private static void lightDish(ServerLevel level, Data d) {
        if (!d.locked || d.glow < 1 || d.dishLit || !dishDrawn(level, d)) return;
        redish(level, d, d.az, d.el);
        d.dishLit = true;
    }

    /** The net's stations that answer, by the names the player knows them by. */
    static final String[] STATIONS = {"REPEATER 7", "COUNTY RELAY", "TOWER 3", "HOP 4", "REGIONAL EXCHANGE"};

    private static String station(String key) {
        String n = key.substring(NET_PREFIX.length());
        try {
            int i = Integer.parseInt(n);
            if (i >= 1 && i <= STATIONS.length) return STATIONS[i - 1];
        } catch (NumberFormatException e) {
            // A station with a name of its own.
        }
        return n.replace('_', ' ').toUpperCase(java.util.Locale.ROOT);
    }

    private static String answering(ServerLevel level) {
        StringBuilder out = new StringBuilder();
        for (String key : AllClearState.get(level).keysStarting(NET_PREFIX)) out.append(out.length() == 0 ? "" : ", ").append(station(key));
        return out.toString();
    }

    private static void beat(ServerLevel level, Data d, int step) {
        BlockPos hub = d.origin.above(HorizonDish.P);
        List<ServerPlayer> here = crowd(level);
        switch (step) {
            case 0 -> {
                d.glow = 1;
                d.dishLit = false;
                lightDish(level, d);
                relight(level, d);
                sound(level, hub, SoundEvents.BEACON_ACTIVATE, 8F, 0.5F);
            }
            case 1 -> {
                // The pad and the compound: what the window shows. The rest waits for somebody to walk out into it.
                d.glow = 2;
                relight(level, d);
                for (ServerPlayer q : here) q.playNotifySound(SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1F, 0.9F);
            }
            case 2 -> {
                String names = answering(level);
                if (!names.isEmpty()) line(level, "lock_net", names);
            }
            case 3 -> line(level, "lock_1", String.format(java.util.Locale.ROOT, "%05.1f", d.az * 22.5), (int) HorizonDish.EL[d.el]);
            case 4 -> line(level, "lock_2");
            case 5 -> line(level, "lock_3");
            case 6, 7, 8 -> {
                for (ServerPlayer q : here) {
                    q.playNotifySound(SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, 1.5F, 0.5F);
                    if (step == 6) said(q, "horizon_carrier", Thoughts.SELF);
                }
            }
            case 9 -> {
                var stop = new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(SoundEvents.BEACON_AMBIENT.getLocation(), SoundSource.AMBIENT);
                for (ServerPlayer q : here) q.connection.send(stop);
            }
            case 10 -> {
                for (ServerPlayer q : here) {
                    q.playNotifySound(WHISPER, SoundSource.VOICE, 0.7F, 1F);
                    said(q, "horizon_whisper", Thoughts.MARIAN);
                }
            }
            case 11 -> {
                for (ServerPlayer q : here) said(q, "horizon_after", Thoughts.SELF);
            }
            default -> {
                for (ServerPlayer q : here) said(q, "horizon_look", Thoughts.SELF);
            }
        }
        d.setDirty();
    }

    /** A line of the lock, on its beat, with the queue held behind it until the sequence is over. */
    private static void said(ServerPlayer q, String id, int voice) {
        Thoughts.now(q, id, voice);
        Thoughts.hold(q, SEQUENCE_TICKS - (int) Math.min(SEQUENCE_TICKS, q.level().getGameTime() - data(q.serverLevel()).lockAt) + 20);
    }

    // ---------------------------------------------------------------- waiting for the dark

    /** How long the console must hold the target by day before the relay will close on it (tests shorten this). */
    public static int integrateTicks = 2400;

    /** The next dusk at or after a day time: never earlier than now. */
    public static long nextDusk(long dayTime) {
        return dayTime + Math.floorMod(13000 - dayTime, 24000L);
    }

    /**
     * By day the sun is in the band and the relay drops out. Two ways through, and neither needs the night to come by
     * itself: the console integrates on the target for two minutes, lamps climbing, and then holds by day; or, if
     * every player in the world is here and sitting where the crew sat, they wait for the dark together and the clock
     * goes forward to dusk. It never goes back, and never moves for anyone who is somewhere else.
     */
    private static void integrate(ServerLevel level, Data d) {
        if (d.locked || d.integrated || d.integration == 0) return;
        if (!d.onTarget()) {
            d.integration = d.waited = 0;
            relight(level, d);
            return;
        }
        if (night(level)) {
            d.integration = d.waited = 0;
            for (ServerPlayer q : crowd(level)) say(q, "relay_dark");
            relight(level, d);
            return;
        }
        d.integration += 20;
        List<ServerPlayer> here = crowd(level);
        int online = level.getServer().getPlayerList().getPlayerCount(), seated = 0;
        boolean desk = false;
        for (ServerPlayer q : here) {
            if (!q.isPassenger()) continue;
            seated++;
            desk |= in(local(d, q.blockPosition()), 51, -11, 62, 9);
        }
        boolean together = here.size() >= online && level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT);
        int percent = Math.min(99, d.integration * 100 / Math.max(1, integrateTicks));
        for (ServerPlayer q : here) {
            if (!q.isPassenger() || !together) say(q, "integrating", percent);
            else if (online > 1) say(q, "waiting_seated", seated, online);
            else say(q, "waiting");
        }
        if (together && desk && seated >= online) {
            d.waited += 20;
            if (d.waited >= 100) {
                d.integration = d.waited = 0;
                for (ServerPlayer q : here) {
                    q.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 50, 0, false, false, false));
                    Thoughts.think(q, "horizon_waited");
                }
                level.setDayTime(nextDusk(level.getDayTime()));
                relight(level, d);
                return;
            }
        } else d.waited = 0;
        if (d.integration >= integrateTicks) {
            d.integrated = true;
            d.integration = 0;
            d.setDirty();
            line(level, "integrated");
            sound(level, control(d, Horizon01.LOCK_RELAY), SoundEvents.BEACON_POWER_SELECT, 1.5F, 1.2F);
        }
        relight(level, d);
    }

    static boolean night(ServerLevel level) {
        long time = Math.floorMod(level.getDayTime(), 24000L);
        return time >= 13000 && time <= 23000;
    }

    /** Dev and tests: the lock's sequence is over, as if it had played. */
    public static void skipSequence(ServerLevel level) {
        Data d = data(level);
        if (d.origin != null && d.locked && !d.sequenceDone) finish(level, d);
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

    /** The chapter's steps at the ear and on what it finds, between the relay going up and whatever answers. */
    static final List<Guidance.Step> STEPS = List.of(
            Guidance.Step.event("ear", FOUND).at(p -> spot(p, 0, 1, 0)),
            Guidance.Step.event("ear_clear", CLEARED).at(p -> spot(p, 0, HorizonDish.P + HorizonDish.V0 + 2, 0)).counting(3, p -> Data.get(p.server).nestsDown()),
            Guidance.Step.event("ear_power", POWER).at(Horizon::powerSpot).counting(3, p -> Data.get(p.server).power()),
            Guidance.Step.event("ear_lens", LENS).at(p -> spot(p, 0, HorizonDish.PLATFORM_Y + 1, 0)),
            Guidance.Step.event("ear_link", LINKED).at(p -> spot(p, 54, 1, 5))
                    .counting(NET_NEEDED, p -> Math.min(NET_NEEDED, AllClearState.get(p.server).keysStarting(NET_PREFIX).size())),
            Guidance.Step.event("ear_turn", CANOPY_FOUND).at(p -> spot(p, 54, 1, 1)).counting(7, p -> Math.min(7, Data.get(p.server).meter())),
            // What the dish found, beat by beat, with the marker on the station itself.
            Guidance.Step.event("ring_aboard", "canopy_aboard").at(p -> com.tmac2k.allclear.sky.CanopyStory.step(p, "aboard")),
            Guidance.Step.event("ring_staff", "canopy_staff").at(p -> com.tmac2k.allclear.sky.CanopyStory.step(p, "staff")),
            // The archive can be left for later: whoever has gone on to the carrier is past it.
            Guidance.Step.when("ring_archive", p -> Story.has(p, "canopy_archive") || Story.has(p, "canopy_route")).at(p -> com.tmac2k.allclear.sky.CanopyStory.step(p, "archive")),
            Guidance.Step.event("ring_route", "canopy_route").at(p -> com.tmac2k.allclear.sky.CanopyStory.step(p, "route")),
            Guidance.Step.event("ring_offer", "canopy_offer").at(p -> com.tmac2k.allclear.sky.CanopyStory.step(p, "offer")),
            Guidance.Step.event("ring_cut", "carrier_cut").at(p -> com.tmac2k.allclear.sky.CanopyStory.step(p, "cut")));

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

    static final String[] STAGES = {"reset", "cleared", "power", "lens", "linked", "lock", "found", "net", "where"};

    /** Finds the site now if the world has not yet (dev): the whole search in one go. */
    public static boolean siteNow(ServerLevel level) {
        Data d = data(level);
        if (d.origin != null) return true;
        if (Anchors.block(level.getSeed(), Anchors.CRASH_SITE).isEmpty()) return false;
        for (int n = 0; n < 200000 && d.origin == null; n++) search(level, d, true);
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
        if (to == 8) {
            if (p != null) p.sendSystemMessage(Component.literal("HORIZON-01 at " + d.origin.toShortString() + ", dish az " + d.az + " el " + d.el + ", target az "
                    + d.targetAz + " el " + d.targetEl + " (" + bearing(level) + "), power " + d.power() + ", nests down " + d.nestsDown()));
            return true;
        }
        if (to == 7) {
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
        if (to >= 3) d.lens = d.socketOpen = true;
        if (to >= 4) d.linked = true;
        if (to >= 5 && !d.locked) {
            d.az = d.targetAz;
            d.el = d.targetEl;
        }
        d.setDirty();
        redish(level, d, az0, el0);
        if (to >= 5 && !d.locked) lock(level, d);
        if (to >= 6) skipSequence(level);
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

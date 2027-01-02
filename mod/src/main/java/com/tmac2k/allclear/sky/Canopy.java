package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.item.DomeglassVisorItem;
import com.tmac2k.allclear.network.CanopyNetwork;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.design.CanopyStation;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * CANOPY in the world (Line of Sight, slice E): where STEWARD's ring holds, drawing it, its switched cells, its
 * airlock, its staff, the rule that the hull holds and nothing wild is aboard, and the thin air outside it.
 *
 * <p>The same pattern as the Porchlight ({@link Ship}): not a world-generation structure but drawn into chunks
 * as they load, once each; after that only the switched cells change, to follow {@link Data#bits}.
 */
public final class Canopy {
    private Canopy() {}

    /** How far from the lander it holds, and what it keeps clear of. */
    static final int NEAR = 800, FAR = 1900, STEP = 100, KEEP_FROM_SHIP = 700, KEEP_FROM_SETTLEMENT = 500, KEEP_FROM_FACILITY = 900;
    static final int FULL_DRAWS_PER_PASS = 6;
    /** Above this, outside a hull, the air is too thin for a cracked visor. */
    public static final int THIN_AIR_Y = 230;
    /** Thin air is open sky: this far above whatever ground (or roof) is under you. Over the station or the ship, any height. */
    public static final int GROUND_CLEARANCE = 24;
    /** Thin-air exposure, counted in half seconds: when the suit warns again, when you slow, when it starts to hurt. */
    public static final int WARN_AGAIN = 20, SLOW_AT = 30, HURT_AT = 60;
    public static final String EXPOSURE_TAG = "allclear_thin_air", WARNED_TAG = "allclear_thin_air_warned";
    static final int CYCLE_TICKS = 40, TURN_TICKS = 100;
    static final String POST_TAG = "allclear_canopy_post";

    /** What the client last heard: where the ring is and how it shows in the sky (see {@link #skyMode}). */
    @Nullable public static volatile BlockPos clientOrigin;
    public static volatile int clientMode;
    /** Which of the eight pylons the client was last told are transmitting. */
    public static volatile int clientPylons;
    /** What the client last heard about its own air: 0 a hull or the ground, 1 thin, 2 the breach. */
    public static volatile int clientAir;

    /** The one line in the mod's constructor: everything of CANOPY's hangs from here. */
    public static void init(IEventBus modBus, IEventBus bus) {
        modBus.addListener(CanopyNetwork::register);
        bus.addListener(Canopy::onServerTick);
        bus.addListener(Canopy::onJoin);
        bus.addListener(Canopy::onSpawn);
        bus.addListener(Canopy::onLogin);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Canopy::onBreak);
        bus.addListener(Canopy::onMobBreak);
        bus.addListener(Canopy::onStopped);
        bus.addListener(Canopy::onLogout);
        bus.addListener(Canopy::onRespawn);
        bus.addListener(Canopy::onChangeDimension);
        bus.addListener(Canopy::onDetonate);
        bus.addListener(Canopy::onPiston);
        bus.addListener(CanopyCommands::register);
        bus.addListener(CanopyCommands::registerAnswers);
        CanopyStory.init(bus);
        CanopyHold.init(bus);
    }

    /** Nothing of one world is carried into the next: the hold, the tram, who was told what about their air. */
    private static void onStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        CanopyStory.reset();
        AIR.clear();
    }

    // ---------------------------------------------------------------- saved

    public static final class Data extends SavedData {
        static final String NAME = "allclear_canopy";
        @Nullable BlockPos origin;
        /** The search for that place, while it is on. Not saved: a world closed in the middle starts it again. */
        @Nullable SkySite.Search search;
        /** Chunks drawn, and the bits each was last brought up to. */
        final Long2LongOpenHashMap applied = new Long2LongOpenHashMap();
        long bits = CanopyStation.PRISTINE;
        /** How an ending left the ring: "" until one has. */
        String ending = "";
        /** Which hatches the station itself has open. */
        boolean outerOpen, innerOpen;
        transient long cycle, opened, turnAt;
        transient boolean inward, turnOuter;
        /** Who stands at each post. */
        final java.util.UUID[] staff = new java.util.UUID[CanopyStation.POSTS.length];
        transient long[] staffGone = new long[CanopyStation.POSTS.length];
        /** The chapter aboard: the route taken, the offer, the hold (see {@link CanopyStory}). */
        CompoundTag story = new CompoundTag();

        public static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), NAME);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.origin = NbtUtils.readBlockPos(tag, "Origin").orElse(null);
            d.bits = tag.contains("Bits") ? tag.getLong("Bits") : CanopyStation.PRISTINE;
            d.ending = tag.getString("Ending");
            d.story = tag.getCompound("Story").copy();
            // Before 0.1.8 every light inside came back on after the carrier went down.
            if (d.ending.isEmpty() && d.story.getInt(CanopyStory.HOLD) == CanopyHold.DONE && d.story.getInt(CanopyStory.OFFER) != CanopyStory.ACCEPTED)
                d.bits = CanopyStation.afterCarrier(d.bits);
            d.outerOpen = tag.getBoolean("OuterOpen");
            d.innerOpen = tag.getBoolean("InnerOpen");
            long[] keys = tag.getLongArray("Chunks"), values = tag.getLongArray("Applied");
            for (int i = 0; i < keys.length && i < values.length; i++) d.applied.put(keys[i], values[i]);
            for (int i = 0; i < d.staff.length; i++) if (tag.hasUUID("Staff" + i)) d.staff[i] = tag.getUUID("Staff" + i);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (origin != null) tag.put("Origin", NbtUtils.writeBlockPos(origin));
            tag.putLong("Bits", bits);
            tag.putString("Ending", ending);
            tag.put("Story", story.copy());
            tag.putBoolean("OuterOpen", outerOpen);
            tag.putBoolean("InnerOpen", innerOpen);
            tag.putLongArray("Chunks", applied.keySet().toLongArray());
            tag.putLongArray("Applied", applied.values().toLongArray());
            for (int i = 0; i < staff.length; i++) if (staff[i] != null) tag.putUUID("Staff" + i, staff[i]);
            return tag;
        }

        @Nullable public BlockPos origin() { return origin; }
        public long bits() { return bits; }
        public void setBits(long to) { bits = to; setDirty(); }
        public String ending() { return ending; }
        public CompoundTag story() { return story; }
    }

    // ---------------------------------------------------------------- where

    /** Where the ring's centre is (its floor), or null before the world has found its place. */
    @Nullable
    public static BlockPos origin(MinecraftServer server) {
        return Data.get(server).origin;
    }

    /** A station cell in the world. */
    public static BlockPos world(Data d, BlockPos local) {
        return d.origin.offset(local);
    }

    /** The height the ring's floor takes in this world: the mast head just under the build limit. */
    public static int baseY(ServerLevel level) {
        return Math.min(300, level.getMaxBuildHeight() - 2 - CanopyStation.MAX_Y);
    }

    /** Puts the station at {@code origin} (the ring's centre, at its floor). Tests and the dev command; a world finds its own. */
    public static void place(ServerLevel level, BlockPos origin) {
        Data d = Data.get(level.getServer());
        d.origin = origin.immutable();
        d.applied.clear();
        d.bits = CanopyStation.PRISTINE;
        d.ending = "";
        d.outerOpen = d.innerOpen = false;
        d.cycle = d.opened = 0;
        java.util.Arrays.fill(d.staff, null);
        d.story = new CompoundTag();
        CanopyStory.reset();
        d.setDirty();
        tellSky(level.getServer());
    }

    /**
     * The world finds the station its place, once. Nothing of the story is reset: a save that was already past the
     * chapter before the station had a place (see {@link CanopyStory#oldSaves}) stays past it, and a world whose
     * STEWARD is already gone gets a dark ring.
     */
    public static void settle(ServerLevel level, BlockPos origin) {
        Data d = Data.get(level.getServer());
        d.origin = origin.immutable();
        d.applied.clear();
        if (d.ending.isEmpty() && AllClearState.get(level).isStewardDestroyed()) {
            d.ending = "destroy";
            d.bits &= ~(CanopyStation.SECTORS | CanopyStation.HUB_POWER | CanopyStation.EXTERIOR | CanopyStation.AMBER | CanopyStation.AMBER_ALL | CanopyStation.PYLONS | 15L << CanopyStation.RELIT_SHIFT);
        }
        d.setDirty();
        CanopyStory.oldSaves(level.getServer(), d);
        tellSky(level.getServer());
    }

    /**
     * Open water well away from the lander, the Porchlight, the settlement and the facility, so the ring's shadow
     * falls on the sea: bearings round the crash site at growing distances, the first spot that is all ocean, else
     * the wettest one seen.
     */
    static SkySite.Search findSite(ServerLevel level, BlockPos crash) {
        long seed = level.getSeed();
        BlockPos settlement = Anchors.block(seed, Anchors.SETTLEMENT).orElse(null);
        BlockPos facility = Anchors.block(seed, Anchors.FACILITY).orElse(null);
        BlockPos ship = Ship.Data.get(level.getServer()).origin();
        int y = baseY(level);
        double start = new java.util.Random(seed ^ 0x43414E4F5059L).nextDouble() * Math.PI * 2;
        // Every place it could hold, the wettest first and the nearest of those first; then the first that nobody has built in or lives under.
        java.util.List<int[]> spots = new java.util.ArrayList<>();
        for (int dist = NEAR; dist <= FAR; dist += STEP)
            for (int k = 0; k < 24; k++) {
                double a = start + k * Math.PI / 12;
                int x = crash.getX() + (int) Math.round(Math.cos(a) * dist) & ~15, z = crash.getZ() + (int) Math.round(Math.sin(a) * dist) & ~15;
                if (near(x, z, settlement, KEEP_FROM_SETTLEMENT) || near(x, z, facility, KEEP_FROM_FACILITY) || near(x, z, ship, KEEP_FROM_SHIP)) continue;
                spots.add(new int[]{x, z});
            }
        java.util.List<int[]> around = new java.util.ArrayList<>();
        for (int dx = -150; dx <= 150; dx += 50) for (int dz = -150; dz <= 150; dz += 50) around.add(new int[]{dx, dz});
        return new SkySite.Search(level, "CANOPY", spots, around, y, new SkySite.Box(CanopyStation.MIN_X, CanopyStation.MIN_Z, CanopyStation.MAX_X, CanopyStation.MAX_Z,
                y + CanopyStation.MIN_Y, y + CanopyStation.MAX_Y),
                new BlockPos(crash.getX() - 1200 & ~15, y, crash.getZ() & ~15));
    }

    private static boolean near(int x, int z, @Nullable BlockPos p, int gap) {
        if (p == null) return false;
        long dx = x - p.getX(), dz = z - p.getZ();
        return dx * dx + dz * dz < (long) gap * gap;
    }

    // ---------------------------------------------------------------- the switched cells

    /** Sets or clears state bits; the cells follow as their chunks are next looked at. */
    public static void set(ServerLevel level, long mask, boolean on) {
        Data d = Data.get(level.getServer());
        long next = on ? d.bits | mask : d.bits & ~mask;
        if (next == d.bits) return;
        d.bits = next;
        d.setDirty();
        tellSky(level.getServer());
    }

    public static boolean has(ServerLevel level, long mask) {
        return (Data.get(level.getServer()).bits & mask) == mask;
    }

    /** Sets a clock's phase (0-5) in the timing laboratory. */
    public static void phase(ServerLevel level, int clock, int phase) {
        Data d = Data.get(level.getServer());
        int shift = CanopyStation.PHASE_SHIFT + clock * 3;
        d.bits = d.bits & ~(7L << shift) | (long) (phase & 7) << shift;
        d.setDirty();
    }

    /** Relights one pylon (its core becomes a jammer core that can be cut out), or none with -1. */
    public static void relight(ServerLevel level, int pylon) {
        Data d = Data.get(level.getServer());
        d.bits = d.bits & ~(15L << CanopyStation.RELIT_SHIFT) | (long) (pylon + 1) << CanopyStation.RELIT_SHIFT;
        if (pylon >= 0) d.bits |= 1L << (CanopyStation.PYLON_BIT + pylon);
        d.setDirty();
        tellSky(level.getServer());
    }

    /**
     * How the ring shows in the sky: 0 not at all, 1 cyan (the carrier is up), 2 dark with one amber sector, 3 cyan
     * with one amber sector, 4 dark, 5 amber, 6 a steady cyan, 7 cyan over green.
     */
    public static int skyMode(MinecraftServer server) {
        Data d = Data.get(server);
        if (d.origin == null) return 0;
        switch (d.ending) {
            case "destroy": return 4;
            case "fight": case "leave": return 5;
            case "amend": return 6;
            case "cure": return 7;
            default:
        }
        boolean cyan = (d.bits & CanopyStation.EXTERIOR) != 0, amber = (d.bits & CanopyStation.AMBER) != 0;
        return amber ? cyan ? 3 : 2 : cyan ? 1 : 4;
    }

    /** The pylons that are transmitting, as eight bits: sent with the sky mode so the client can stand a beam on each. */
    static int pylons(Data d) {
        return d.ending.equals("destroy") ? 0 : (int) (d.bits >> CanopyStation.PYLON_BIT & 255);
    }

    static void tellSky(MinecraftServer server) {
        Data d = Data.get(server);
        if (d.origin == null) return;
        int mode = skyMode(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) CanopyNetwork.sendSky(p, d.origin, mode | pylons(d) << 8);
    }

    /** An ending colours the ring for everyone: dark (destroy), amber (fight, leave), steady cyan (amend), cyan over green (the cure). */
    public static void ending(ServerPlayer player, String ending) {
        if (!java.util.Set.of("destroy", "fight", "leave", "amend", "cure").contains(ending)) return;
        ServerLevel level = player.server.overworld();
        Data d = Data.get(player.server);
        d.ending = ending;
        long lights = CanopyStation.SECTORS | CanopyStation.HUB_POWER;
        switch (ending) {
            case "destroy" -> d.bits &= ~(lights | CanopyStation.EXTERIOR | CanopyStation.AMBER | CanopyStation.AMBER_ALL | CanopyStation.PYLONS | 15L << CanopyStation.RELIT_SHIFT);
            case "fight", "leave" -> d.bits = d.bits & ~CanopyStation.EXTERIOR | CanopyStation.AMBER | CanopyStation.AMBER_ALL;
            default -> d.bits = d.bits & ~(CanopyStation.AMBER | CanopyStation.AMBER_ALL | CanopyStation.QUIET) | CanopyStation.EXTERIOR | lights;
        }
        d.setDirty();
        tellSky(level.getServer());
    }

    // ---------------------------------------------------------------- tick

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long t = server.getTickCount();
        ServerLevel level = server.overworld();
        CanopyTram.tick(level);
        if (t % 10 == 0) thinAir(level);
        Data d = Data.get(server);
        if (d.origin == null) {
            if (d.search == null) {
                if (t % 20 != 0) return;
                var crash = Anchors.block(level.getSeed(), Anchors.CRASH_SITE);
                // After the Porchlight has found its place, so the two keep apart.
                if (crash.isEmpty() || Ship.Data.get(server).origin() == null) return;
                d.search = findSite(level, crash.get());
            }
            BlockPos at = d.search.step();
            if (at == null) return;
            d.search = null;
            settle(level, at);
        }
        if (t % 5 != 0) return;
        // Nobody within sight of it: nothing to draw, nobody to tell. The story still ticks (a wait, a recharge).
        BlockPos o = d.origin;
        boolean anyone = false;
        for (ServerPlayer p : level.players()) if (Math.abs(p.getX() - o.getX()) < 560 && Math.abs(p.getZ() - o.getZ()) < 560) anyone = true;
        if (!anyone) {
            CanopyStory.tick(level, d, t);
            if (t % 100 == 0) CanopyStory.oldSaves(server, d);
            return;
        }
        draw(level, d);
        long now = level.getGameTime();
        boolean atOuter = false, atInner = false;
        int chamber = 0;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            int[] l = local(d, p.blockPosition());
            if (!inBox(l, CanopyStation.MIN_X - 32, CanopyStation.MIN_Y - 16, CanopyStation.MIN_Z - 32, CanopyStation.MAX_X + 32, CanopyStation.MAX_Y + 32, CanopyStation.MAX_Z + 32)) continue;
            if (inBox(l, 24, 8, -4, 31, 13, 4)) atOuter = true;
            if (inBox(l, 19, 9, -2, 22, 12, 2)) chamber++;
            if (inBox(l, 11, 9, -4, 17, 12, 4)) atInner = true;
            CanopyStory.near(level, p, d, l, t);
        }
        airlock(level, d, now, atOuter, atInner, chamber);
        CanopyStory.tick(level, d, t);
        if (t % 20 == 0) attend(level, d);
        if (t % 100 == 0) {
            staff(level, d, now);
            spares(level, d);
            sweep(level, d);
            CanopyHold.sweep(level, d);
            CanopyStory.oldSaves(server, d);
        }
    }

    // ---------------------------------------------------------------- drawing

    /** Every switched cell, as {x, y, z, zone} runs, by local chunk. Built once: the hull never changes shape. */
    private static java.util.Map<Long, int[]> cells;

    private static synchronized java.util.Map<Long, int[]> cells() {
        if (cells != null) return cells;
        java.util.Map<Long, it.unimi.dsi.fastutil.ints.IntArrayList> lists = new java.util.HashMap<>();
        for (int x = CanopyStation.MIN_X; x <= CanopyStation.MAX_X; x++)
            for (int z = CanopyStation.MIN_Z; z <= CanopyStation.MAX_Z; z++) {
                if (!CanopyStation.column(x, z)) continue;
                for (int y = CanopyStation.MIN_Y; y <= CanopyStation.MAX_Y; y++) {
                    int zone = CanopyStation.zone(x, y, z);
                    if (zone < 0) continue;
                    var list = lists.computeIfAbsent(ChunkPos.asLong(x >> 4, z >> 4), k -> new it.unimi.dsi.fastutil.ints.IntArrayList());
                    list.add(x); list.add(y); list.add(z); list.add(zone);
                }
            }
        java.util.Map<Long, int[]> map = new java.util.HashMap<>();
        lists.forEach((k, v) -> map.put(k, v.toIntArray()));
        return cells = map;
    }

    /**
     * Draws loaded chunks that haven't been drawn, a few a pass and the ones nearest a player first, then brings
     * the switched cells of every drawn chunk up to date.
     */
    static void draw(ServerLevel level, Data d) {
        BlockPos o = d.origin;
        long bits = d.bits;
        int ox = o.getX() >> 4, oz = o.getZ() >> 4;
        java.util.List<long[]> todo = null;
        for (int cx = CanopyStation.MIN_X >> 4; cx <= CanopyStation.MAX_X >> 4; cx++)
            for (int cz = CanopyStation.MIN_Z >> 4; cz <= CanopyStation.MAX_Z >> 4; cz++) {
                long key = ChunkPos.asLong(ox + cx, oz + cz);
                boolean drawn = d.applied.containsKey(key);
                if (drawn && d.applied.get(key) == bits) continue;
                if (!com.tmac2k.allclear.worldgen.Builder.canDraw(level, ox + cx, oz + cz)) continue;
                if (drawn) {
                    // A door that could not shut on somebody is tried again next pass.
                    if (relight(level, d, cells().get(ChunkPos.asLong(cx, cz)))) d.applied.put(key, bits);
                    d.setDirty();
                    continue;
                }
                double best = Double.MAX_VALUE;
                for (ServerPlayer p : level.players()) {
                    double dx = p.getX() - ((ox + cx) * 16 + 8), dz = p.getZ() - ((oz + cz) * 16 + 8);
                    best = Math.min(best, dx * dx + dz * dz);
                }
                if (todo == null) todo = new java.util.ArrayList<>();
                todo.add(new long[]{(long) best, ox + cx, oz + cz});
            }
        if (todo == null) return;
        todo.sort(java.util.Comparator.comparingLong(a -> a[0]));
        long since = System.nanoTime();
        for (int i = 0; i < Math.min(FULL_DRAWS_PER_PASS, todo.size()) && (i == 0 || !com.tmac2k.allclear.worldgen.Builder.passSpent(since)); i++) {
            int cx = (int) todo.get(i)[1], cz = (int) todo.get(i)[2];
            CanopyStation.draw(level, o, cx, cz, bits);
            if (relight(level, d, cells().get(ChunkPos.asLong(cx - ox, cz - oz)))) d.applied.put(ChunkPos.asLong(cx, cz), bits);
            d.setDirty();
        }
    }

    /** Brings one chunk's switched cells up to date. A cell that holds none of its own states is somebody's: left alone. */
    private static boolean relight(ServerLevel level, Data d, @Nullable int[] list) {
        if (list == null) return true;
        boolean complete = true;
        for (int i = 0; i < list.length; i += 4) {
            BlockState want = CanopyStation.state(list[i + 3], d.bits);
            BlockPos at = d.origin.offset(list[i], list[i + 1], list[i + 2]);
            BlockState have = level.getBlockState(at);
            if (have == want || !CanopyStation.ours(list[i + 3], have)) continue;
            // A door never shuts on anyone standing in it.
            if (have.isAir() && !level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(0.2, 0, 0.2)).isEmpty()) {
                complete = false;
                continue;
            }
            level.setBlock(at, want, 3);
        }
        return complete;
    }

    /** Brings every loaded chunk up to date now (a switch thrown by hand should answer at once). */
    public static void refresh(ServerLevel level) {
        Data d = Data.get(level.getServer());
        if (d.origin != null) draw(level, d);
    }

    /** Draws the whole station now, loading its chunks (tests and the dev command). */
    public static void drawNow(ServerLevel level) {
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        BlockPos o = d.origin;
        for (int cx = (o.getX() + CanopyStation.MIN_X) >> 4; cx <= (o.getX() + CanopyStation.MAX_X) >> 4; cx++)
            for (int cz = (o.getZ() + CanopyStation.MIN_Z) >> 4; cz <= (o.getZ() + CanopyStation.MAX_Z) >> 4; cz++) {
                if (d.applied.containsKey(ChunkPos.asLong(cx, cz))) continue;
                level.getChunk(cx, cz);
                CanopyStation.draw(level, o, cx, cz, d.bits);
                if (relight(level, d, cells().get(ChunkPos.asLong(cx - (o.getX() >> 4), cz - (o.getZ() >> 4))))) d.applied.put(ChunkPos.asLong(cx, cz), d.bits);
            }
        d.setDirty();
    }

    /** Draws only the chunks within {@code radius} of a station cell (tests that need one room, not the whole ring). */
    public static void drawNear(ServerLevel level, BlockPos local, int radius) {
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        BlockPos o = d.origin;
        for (int cx = (o.getX() + local.getX() - radius) >> 4; cx <= (o.getX() + local.getX() + radius) >> 4; cx++)
            for (int cz = (o.getZ() + local.getZ() - radius) >> 4; cz <= (o.getZ() + local.getZ() + radius) >> 4; cz++) {
                if (d.applied.containsKey(ChunkPos.asLong(cx, cz))) continue;
                level.getChunk(cx, cz);
                CanopyStation.draw(level, o, cx, cz, d.bits);
                if (relight(level, d, cells().get(ChunkPos.asLong(cx - (o.getX() >> 4), cz - (o.getZ() >> 4))))) d.applied.put(ChunkPos.asLong(cx, cz), d.bits);
            }
        d.setDirty();
    }

    // ---------------------------------------------------------------- the airlock

    /**
     * One hatch at a time, for anyone: STEWARD is polite. Empty, the lock opens toward whoever waits. Occupied, it
     * shuts both hatches, holds two seconds, then opens the far one. With the hub's power gone both stand open.
     */
    private static void airlock(ServerLevel level, Data d, long now, boolean atOuter, boolean atInner, int chamber) {
        boolean outer, inner;
        if ((d.bits & CanopyStation.HUB_POWER) == 0) {
            d.cycle = d.opened = 0;
            d.outerOpen = hatch(level, d, CanopyStation.LOCK_OUTER_X, true, d.outerOpen);
            d.innerOpen = hatch(level, d, CanopyStation.LOCK_INNER_X, true, d.innerOpen);
            return;
        }
        if (chamber == 0) {
            d.cycle = d.opened = 0;
            if (atOuter && atInner) {
                if (now - d.turnAt > TURN_TICKS) {
                    d.turnOuter = !d.turnOuter;
                    d.turnAt = now;
                }
            } else {
                d.turnOuter = atOuter;
                d.turnAt = now;
            }
            outer = atOuter && d.turnOuter;
            inner = atInner && !outer;
        } else {
            if (d.cycle == 0) {
                d.cycle = now;
                d.opened = 0;
                d.inward = d.outerOpen || !d.innerOpen;
                sound(level, d, 20, 10, 0, SoundEvents.FIRE_EXTINGUISH, 0.5F, 0.7F);
            }
            if (d.opened == 0) {
                d.outerOpen = hatch(level, d, CanopyStation.LOCK_OUTER_X, false, d.outerOpen);
                d.innerOpen = hatch(level, d, CanopyStation.LOCK_INNER_X, false, d.innerOpen);
                if (d.outerOpen || d.innerOpen) d.cycle = now;                     // the count starts once both are shut
                if (d.outerOpen || d.innerOpen || now - d.cycle < CYCLE_TICKS) return;
                d.opened = now;
            } else if (now - d.opened > TURN_TICKS && (d.inward ? atOuter : atInner)) {
                d.inward = !d.inward;                                               // somebody waits at the hatch that stayed shut
                d.cycle = now;
                d.opened = 0;
                return;
            }
            outer = !d.inward;
            inner = d.inward;
        }
        if (!outer) d.outerOpen = hatch(level, d, CanopyStation.LOCK_OUTER_X, false, d.outerOpen);
        if (!inner) d.innerOpen = hatch(level, d, CanopyStation.LOCK_INNER_X, false, d.innerOpen);
        if (outer && !d.innerOpen) d.outerOpen = hatch(level, d, CanopyStation.LOCK_OUTER_X, true, d.outerOpen);
        if (inner && !d.outerOpen) d.innerOpen = hatch(level, d, CanopyStation.LOCK_INNER_X, true, d.innerOpen);
    }

    /** Opens or shuts one hatch and says whether it now stands open: only into empty cells, never on anyone in the doorway. */
    private static boolean hatch(ServerLevel level, Data d, int x, boolean open, boolean wasOpen) {
        if (open == wasOpen) return wasOpen;
        BlockPos lo = d.origin.offset(x, CanopyStation.LOCK_Y0, -1), hi = d.origin.offset(x, CanopyStation.LOCK_Y1, 1);
        if (!level.isLoaded(lo) || !level.isLoaded(hi)) return wasOpen;
        if (!d.applied.containsKey(ChunkPos.asLong(lo.getX() >> 4, lo.getZ() >> 4))) return wasOpen;
        if (!open && !level.getEntitiesOfClass(LivingEntity.class, AABB.encapsulatingFullBlocks(lo, hi).inflate(0.3, 0, 0.3)).isEmpty()) return true;
        for (BlockPos at : BlockPos.betweenClosed(lo, hi)) {
            BlockState now = level.getBlockState(at);
            if (open && now == CanopyStation.HATCH) level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            else if (!open && now.isAir()) level.setBlock(at, CanopyStation.HATCH, 3);
        }
        d.setDirty();
        level.playSound(null, lo, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1F, 1.2F);
        return open;
    }

    static void sound(ServerLevel level, Data d, int x, int y, int z, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, d.origin.offset(x, y, z), sound, SoundSource.BLOCKS, volume, pitch);
    }

    // ---------------------------------------------------------------- staff

    /**
     * STEWARD's people, one at each post: settlers, with the settlement's faces. A post whose chunk is loaded and
     * whose figure is gone gets another after a minute: the station is never short-handed.
     */
    private static void staff(ServerLevel level, Data d, long now) {
        if (AllClearState.get(level).isStewardDestroyed() || d.ending.equals("destroy")) return;
        for (int i = 0; i < CanopyStation.POSTS.length; i++) {
            int[] post = CanopyStation.POSTS[i];
            BlockPos at = d.origin.offset(post[0], post[1], post[2]);
            if (!level.isPositionEntityTicking(at) || !d.applied.containsKey(ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4))) continue;
            if (d.staff[i] != null && level.getEntity(d.staff[i]) != null) {
                d.staffGone[i] = 0;
                continue;
            }
            final int post1 = i;
            var found = level.getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, new AABB(at).inflate(40, 8, 40),
                    f -> f.getPersistentData().contains(POST_TAG) && f.getPersistentData().getInt(POST_TAG) == post1);
            if (!found.isEmpty()) {
                d.staff[i] = found.get(0).getUUID();                                // known again after a restart
                continue;
            }
            if (d.staff[i] != null && d.staffGone[i] == 0) {
                d.staffGone[i] = now;
                continue;
            }
            if (d.staff[i] != null && now - d.staffGone[i] < 1200) continue;
            var f = com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get().spawn(level, at, MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(com.tmac2k.allclear.entity.FacsimileEntity.Role.SETTLER);
            f.setHome(at);
            if (post[3] == 3) {
                f.setNoAi(true);                                                    // a greeter stands where it was put
                f.setInvulnerable(true);
                f.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90F, 0F);
            }
            f.setPersistenceRequired();
            f.getPersistentData().putInt(POST_TAG, i);
            d.staff[i] = f.getUUID();
            d.staffGone[i] = 0;
            d.setDirty();
        }
    }

    /** One figure to a post: somebody seated out of reach when their post was filled again does not stay on as a second. */
    private static void spares(ServerLevel level, Data d) {
        for (var f : level.getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, new AABB(d.origin).inflate(170, 60, 170), Canopy::isStaff)) {
            int post = f.getPersistentData().getInt(POST_TAG);
            if (post < 0 || post >= d.staff.length || d.staff[post] == null || d.staff[post].equals(f.getUUID())) continue;
            if (level.getEntity(d.staff[post]) != null) f.discard();
        }
    }

    /** One of the station's own staff (a settler at a post), not one of the figures a hold sends. */
    public static boolean isStaff(Entity e) {
        return e instanceof com.tmac2k.allclear.entity.FacsimileEntity f && f.getPersistentData().contains(POST_TAG);
    }

    /** CANOPY's own: its staff, and the figures of a hold. The story's turn at act five is not theirs to follow. */
    public static boolean isOurs(Entity e) {
        return isStaff(e) || e.getTags().contains(CanopyHold.SQUAD_TAG);
    }

    /** The post a member of staff stands at, or -1. */
    public static int post(Entity e) {
        if (!isStaff(e)) return -1;
        int post = e.getPersistentData().getInt(POST_TAG);
        return post >= 0 && post < CanopyStation.POSTS.length ? post : -1;
    }

    /** One of the two who stand at the door and say good morning. */
    public static boolean isGreeter(Entity e) {
        int post = post(e);
        return post >= 0 && CanopyStation.POSTS[post][3] == 3;
    }

    // ---------------------------------------------------------------- aboard

    static int[] local(Data d, BlockPos p) {
        return new int[]{p.getX() - d.origin.getX(), p.getY() - d.origin.getY(), p.getZ() - d.origin.getZ()};
    }

    static boolean inBox(int[] l, int x0, int y0, int z0, int x1, int y1, int z1) {
        return l[0] >= x0 && l[0] <= x1 && l[1] >= y0 && l[1] <= y1 && l[2] >= z0 && l[2] <= z1;
    }

    private static boolean aboard(Data d, BlockPos p) {
        return d.origin != null && CanopyStation.inside(p.getX() - d.origin.getX(), p.getY() - d.origin.getY(), p.getZ() - d.origin.getZ());
    }

    /** Inside the station's hull: the ring, the spokes, the hub, the rooms. The landing deck is outside. */
    public static boolean aboard(Entity e) {
        if (!(e.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return false;
        return aboard(Data.get(level.getServer()), e.blockPosition());
    }

    /** Aboard, and the air there is held: not the core while its outer doors stand open. */
    public static boolean inAir(Entity e) {
        if (!(e.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return false;
        Data d = Data.get(level.getServer());
        if (!aboard(d, e.blockPosition())) return false;
        return !breached(d, e.blockPosition());
    }

    /** In the Switching Core with an outer door open. */
    private static boolean breached(Data d, BlockPos p) {
        if ((d.bits & 3L << CanopyStation.OUTER_BIT) == 0) return false;
        int y = p.getY() - d.origin.getY();
        long dx = p.getX() - d.origin.getX(), dz = p.getZ() - d.origin.getZ();
        return y >= 24 && y < 32 && dx * dx + dz * dz <= 25 * 25;
    }

    /** Whether a column is under or over the station: nothing of ours treats its roof as ground. */
    public static boolean over(Level level, int x, int z) {
        if (!(level instanceof ServerLevel server) || server.dimension() != Level.OVERWORLD) return false;
        Data d = Data.get(server.getServer());
        if (d.origin == null) return false;
        int lx = x - d.origin.getX(), lz = z - d.origin.getZ();
        return lx >= CanopyStation.MIN_X && lx <= CanopyStation.MAX_X && lz >= CanopyStation.MIN_Z && lz <= CanopyStation.MAX_Z && CanopyStation.column(lx, lz);
    }

    private static boolean onStation(Data d, double x, double y, double z) {
        if (d.origin == null) return false;
        int[] l = {(int) Math.floor(x) - d.origin.getX(), (int) Math.floor(y) - d.origin.getY(), (int) Math.floor(z) - d.origin.getZ()};
        return inBox(l, CanopyStation.MIN_X - 4, CanopyStation.MIN_Y - 8, CanopyStation.MIN_Z - 4, CanopyStation.MAX_X + 4, 400, CanopyStation.MAX_Z + 4);
    }

    /** Nothing wild is made on the station: no phantoms on the ring, no Forgotten on its roof. STEWARD's own figures are not wild. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk()) return;
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Entity e = event.getEntity();
        if (!(e instanceof Enemy) && !(e instanceof com.tmac2k.allclear.entity.ForgottenEntity)) return;
        if (e.hasCustomName() || e instanceof net.minecraft.world.entity.boss.wither.WitherBoss) return;
        if (onStation(Data.get(level.getServer()), e.getX(), e.getY(), e.getZ())) event.setCanceled(true);
    }

    private static void sweep(ServerLevel level, Data d) {
        var box = new AABB(d.origin.getX() + CanopyStation.MIN_X - 4, d.origin.getY() + CanopyStation.MIN_Y - 8, d.origin.getZ() + CanopyStation.MIN_Z - 4,
                d.origin.getX() + CanopyStation.MAX_X + 5, d.origin.getY() + CanopyStation.MAX_Y + 24, d.origin.getZ() + CanopyStation.MAX_Z + 5);
        if (!level.hasChunksAt((int) box.minX, (int) box.minZ, (int) box.maxX, (int) box.maxZ) && level.players().stream().noneMatch(p -> box.contains(p.position()))) return;
        for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box, m -> m instanceof Enemy && !m.hasCustomName() && !(m instanceof net.minecraft.world.entity.boss.wither.WitherBoss))) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, mob.getX(), mob.getY() + 1, mob.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
            mob.discard();
        }
    }

    /** Its shadow rings the sea beneath it: no monster spawns in that shade because of us. */
    private static void onSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!(event.getEntity() instanceof Enemy)) return;
        ServerLevel level = event.getLevel().getLevel();
        if (level.dimension() != Level.OVERWORLD || event.getY() < level.getSeaLevel() - 3) return;
        if (over(level, (int) Math.floor(event.getX()), (int) Math.floor(event.getZ()))) {
            event.setSpawnCancelled(true);
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- the hull holds

    /** Whether the block here is the station's own: hull, a switched cell or a fitting, as the design put it. */
    public static boolean isHull(ServerLevel level, BlockPos pos) {
        return level.dimension() == Level.OVERWORLD && hull(level, Data.get(level.getServer()), pos);
    }

    /**
     * Whether a player is refused this block: the hull, the doors, the lights and the story's fixtures. The machines are
     * theirs to take, but still the station's own to a blast, a piston or the hold (which clears away what is not).
     */
    public static boolean keeps(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) return false;
        Data d = Data.get(level.getServer());
        return hull(level, d, pos) && !machine(level, d, pos);
    }

    private static boolean machine(ServerLevel level, Data d, BlockPos pos) {
        int[] l = local(d, pos);
        return CanopyStation.machine(level, l[0], l[1], l[2]) && com.tmac2k.allclear.world.Fixtures.fromAnotherMod(level.getBlockState(pos));
    }

    private static boolean hull(ServerLevel level, Data d, BlockPos pos) {
        if (d.origin == null) return false;
        int[] l = local(d, pos);
        if (!inBox(l, CanopyStation.MIN_X, CanopyStation.MIN_Y, CanopyStation.MIN_Z, CanopyStation.MAX_X, CanopyStation.MAX_Y, CanopyStation.MAX_Z)) return false;
        BlockState have = level.getBlockState(pos);
        if (have.isAir()) return false;
        int zone = CanopyStation.zone(l[0], l[1], l[2]);
        var fitting = CanopyStation.fitting(level, l[0], l[1], l[2]);
        if (zone >= 0) return have != CanopyStation.JAMMER && (CanopyStation.ours(zone, have) || fitting != null && have.is(fitting));   // a relit core is there to be cut out
        if (fitting != null) return have.is(fitting);
        BlockState design = CanopyStation.at(l[0], l[1], l[2]);
        return design != null && have.is(design.getBlock());
    }

    private static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (event.getPlayer() != null && event.getPlayer().isCreative() && event.getPlayer().hasPermissions(2)) return;   // operators building
        Data d = Data.get(level.getServer());
        if (keeps(level, event.getPos())) {
            event.setCanceled(true);
            if (event.getPlayer() != null) com.tmac2k.allclear.world.Fixtures.tell(event.getPlayer());
        }
        else if (event.isCanceled()) return;                                       // somebody else kept the block: nothing was cut
        else if (d.origin != null && event.getState() == CanopyStation.JAMMER) CanopyStory.coreCut(level, d, event.getPos());
    }

    private static void onDetonate(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        event.getAffectedBlocks().removeIf(pos -> hull(level, d, pos) || level.getBlockState(pos) == CanopyStation.JAMMER && hullCell(d, pos));
    }

    private static boolean hullCell(Data d, BlockPos pos) {
        int[] l = local(d, pos);
        return inBox(l, CanopyStation.MIN_X, CanopyStation.MIN_Y, CanopyStation.MIN_Z, CanopyStation.MAX_X, CanopyStation.MAX_Y, CanopyStation.MAX_Z);
    }

    private static void onPiston(net.neoforged.neoforge.event.level.PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        if (!inBox(local(d, event.getPos()), CanopyStation.MIN_X - 16, CanopyStation.MIN_Y - 16, CanopyStation.MIN_Z - 16, CanopyStation.MAX_X + 16, CanopyStation.MAX_Y + 16, CanopyStation.MAX_Z + 16)) return;
        var helper = event.getStructureHelper();
        if (helper == null || !helper.resolve()) return;
        for (BlockPos p : helper.getToPush()) if (hull(level, d, p)) { event.setCanceled(true); return; }
        for (BlockPos p : helper.getToDestroy()) if (hull(level, d, p)) { event.setCanceled(true); return; }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Data d = Data.get(p.server);
        if (d.origin != null) CanopyNetwork.sendSky(p, d.origin, skyMode(p.server) | pylons(d) << 8);
        AIR.remove(p.getUUID());
        CanopyStory.onLogin(p);
    }

    // ---------------------------------------------------------------- thin air

    private static final java.util.Map<java.util.UUID, Integer> AIR = new java.util.HashMap<>();

    /** Out in the thin air: above the clouds and in neither hull. The Porchlight's open hangar counts as hers. */
    public static boolean thin(ServerPlayer p) {
        if (p.level().dimension() != Level.OVERWORLD || p.getY() <= THIN_AIR_Y || !p.isAlive()) return false;
        if (Ship.aboard(p) || inAir(p)) return false;
        // A mountain is not the sky: on high ground, or in a base built up there, the air is the air of the ground.
        int x = p.getBlockX(), z = p.getBlockZ();
        if (over(p.level(), x, z) || Ship.overShip(p.level(), x, z)) return true;
        return p.getY() > p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + GROUND_CLEARANCE;
    }

    /**
     * One rule: outside a hull above the clouds the air is thin, and a domeglass visor seals the suit against it.
     * Without one the suit warns at once and again after ten seconds; at fifteen you slow; from thirty it hurts,
     * slowly. Back in a hull or below the clouds it clears twice as fast as it built.
     */
    private static void thinAir(ServerLevel level) {
        Data d = Data.get(level.getServer());
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            boolean thin = thin(p);
            int air = !thin ? 0 : d.origin != null && aboard(d, p.blockPosition()) ? 2 : 1;
            Integer told = AIR.put(p.getUUID(), air);
            if (told == null || told != air) CanopyNetwork.sendAir(p, air);
            var data = p.getPersistentData();
            int exposure = data.getInt(EXPOSURE_TAG);
            if (!thin || p.gameMode.isCreative() || p.isSpectator() || DomeglassVisorItem.sealed(p)) {
                if (exposure > 0) data.putInt(EXPOSURE_TAG, Math.max(0, exposure - 2));
                if (thin && DomeglassVisorItem.sealed(p)) Thoughts.think(p, "thin_air_sealed");
                continue;
            }
            exposure++;
            data.putInt(EXPOSURE_TAG, exposure);
            if (exposure == 1) {
                Thoughts.speak(p, "thin_air_1", Thoughts.SELF);
                data.putLong(WARNED_TAG, level.getGameTime());
            }
            if (exposure == WARN_AGAIN) Thoughts.speak(p, "thin_air_2", Thoughts.SELF);
            if (exposure == HURT_AT) Thoughts.speak(p, "thin_air_3", Thoughts.SELF);
            if (exposure >= SLOW_AT) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, exposure >= HURT_AT ? 1 : 0, false, false, true));
            if (exposure >= HURT_AT && exposure % 4 == 0) p.hurt(level.damageSources().generic(), 1F);
        }
    }

    /** Tests: the station has no place yet, and nothing has happened aboard it. */
    public static void forgetForTests(ServerLevel level) {
        place(level, BlockPos.ZERO);
        Data.get(level.getServer()).origin = null;
    }

    /** Tests: what a save and a load make of the station. */
    public static Data roundTrip(Data d, HolderLookup.Provider registries) {
        return Data.load(d.save(new CompoundTag(), registries), registries);
    }

    /** What this player was last told about their air (tests): 0 held, 1 thin, 2 the breach. */
    public static int airTold(ServerPlayer p) {
        return AIR.getOrDefault(p.getUUID(), 0);
    }

    /** Leaving the sky by any door (another world, death, the game) clears what the air was doing to the ears. */
    private static void clearAir(net.minecraft.world.entity.player.Player player) {
        if (!(player instanceof ServerPlayer p)) return;
        Integer told = AIR.put(p.getUUID(), 0);
        if (told != null && told != 0 && p.connection != null) CanopyNetwork.sendAir(p, 0);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        AIR.remove(event.getEntity().getUUID());
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        AIR.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer p) CanopyNetwork.sendAir(p, 0);
    }

    private static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        clearAir(event.getEntity());
    }

    /** Nothing that digs (a ravager, a wither, an enderman's cousin from some mod) takes a piece of the hull either. */
    private static void onMobBreak(net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (hull(level, Data.get(level.getServer()), event.getPos())) event.setCanceled(true);
    }

    /**
     * The staff attend: each turns its head to whoever is within twelve blocks and does nothing else about it. The
     * two greeters (one out on the deck, bare-headed in the thin air, one inside the hatch) never leave their mark.
     */
    public static final String SUPPER_TAG = "CanopySupper";
    static final int SUPPER_FROM = 12000, SUPPER_TO = 13500;
    /** The first four posts are at table whatever the hour. */
    static final int AT_TABLE = 4;

    public static boolean supperTime(ServerLevel level) {
        long t = level.getDayTime() % 24000;
        return t >= SUPPER_FROM && t < SUPPER_TO;
    }

    /** Where a member of staff sits: a chair at one of the two middle tables of the commons, nearest the door first (station frame). */
    static double[] seat(int post) {
        int table = post < 8 ? -3 : 3, u = 136 + 2 * (post % 8), side = u % 4 == 0 ? -1 : 1, v = table + side;
        return new double[]{-v + 0.5, 0.9, u + 0.5, side < 0 ? 90 : -90};
    }

    /** Supper is at six. All of them sit down to it, facing their plates, and nobody eats. */
    private static void supper(ServerLevel level, Data d) {
        int hold = d.story.getInt(CanopyStory.HOLD);
        boolean free = hold != CanopyHold.ACTIVE && d.story.getLong("FreezeUntil") == 0
                && level.isPositionEntityTicking(d.origin.offset(0, 1, 142));
        boolean rang = false, supper = supperTime(level);
        for (int i = 0; i < CanopyStation.POSTS.length; i++) {
            if (d.staff[i] == null || !(level.getEntity(d.staff[i]) instanceof com.tmac2k.allclear.entity.FacsimileEntity f) || !f.isAlive()) continue;
            boolean seated = f.getTags().contains(SUPPER_TAG), on = free && (supper || i < AT_TABLE);
            if (on && !seated) {
                double[] s = seat(i);
                f.addTag(SUPPER_TAG);
                f.getNavigation().stop();
                f.setNoAi(true);
                f.setPose(net.minecraft.world.entity.Pose.SITTING);
                f.moveTo(d.origin.getX() + s[0], d.origin.getY() + s[1], d.origin.getZ() + s[2], (float) s[3], 0F);
                f.setYHeadRot((float) s[3]);
                f.setYBodyRot((float) s[3]);
                rang |= supper;
            } else if (on && f.getPose() != net.minecraft.world.entity.Pose.SITTING) {
                f.setPose(net.minecraft.world.entity.Pose.SITTING);                       // a pose is not saved with them
            } else if (!on && seated) {
                int[] post = CanopyStation.POSTS[i];
                f.setPose(net.minecraft.world.entity.Pose.STANDING);
                f.removeTag(SUPPER_TAG);
                f.setNoAi(post[3] == 3);
                f.moveTo(d.origin.getX() + post[0] + 0.5, d.origin.getY() + post[1], d.origin.getZ() + post[2] + 0.5, 90F, 0F);
            }
        }
        if (!rang) return;
        level.playSound(null, d.origin.offset(0, 2, 142), net.minecraft.sounds.SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3F, 1F);
        // It is heard all over the station: everyone aboard knows when it is six.
        for (ServerPlayer p : level.players())
            if (CanopyStory.near(d, p, 200)) p.playNotifySound(net.minecraft.sounds.SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.5F, 0.9F);
    }

    private static void attend(ServerLevel level, Data d) {
        supper(level, d);
        if (d.story.getLong("FreezeUntil") > level.getGameTime()) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !CanopyStory.near(d, p, 200)) continue;
            for (var f : level.getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, p.getBoundingBox().inflate(12, 5, 12), Canopy::isStaff)) {
                if (f.getTags().contains(SUPPER_TAG)) continue;                    // at supper they look at their plates
                if (f.isNoAi()) {
                    double dx = p.getX() - f.getX(), dz = p.getZ() - f.getZ();
                    float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    f.setYRot(yaw);
                    f.setYHeadRot(yaw);
                    f.setYBodyRot(yaw);
                } else f.getLookControl().setLookAt(p, 30F, 30F);
            }
        }
    }

    static {
        // The tick loop and the story both need these; a missing one should fail at start, not mid-hold.
        java.util.Objects.requireNonNull(CanopyStation.PRISTINE);
    }
}

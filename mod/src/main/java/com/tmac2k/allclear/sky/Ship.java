package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.design.Porchlight;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Porchlight in the world (Line of Sight, slice A): where it holds, drawing it, its airlock, its wake and
 * the rule that nothing hostile is ever aboard.
 *
 * <p>It is not a world-generation structure. It is far larger than a structure piece may be, and worlds made
 * before it existed need it too, so it is drawn into chunks as they load: the air up there is empty, so nothing
 * is lost by drawing late. Each chunk is drawn once ({@link Data#applied} remembers with which lights) and after
 * that only its lights change.
 */
public final class Ship {
    private Ship() {}

    /** The keel's height: above the clouds (192), with the mast head under the build limit (320). */
    public static final int BASE_Y = 246;
    /** How far from the lander it holds: out of sight of the ground, a short flight away. */
    static final int NEAR = 480, FAR = 1280, STEP = 80;
    static final int KEEP_FROM_SETTLEMENT = 400, KEEP_FROM_FACILITY = 900;
    static final int FULL_DRAWS_PER_PASS = 6;
    static final String HAIL_TAG = "allclear_porchlight_hail", ANSWERED_TAG = "allclear_porchlight_answered";
    /** The story event that says this player has been inside. It outlives death, unlike a tag on the body. */
    static final String ABOARD = "porchlight_aboard";
    /** Ship's voice: amber, with its own chime. It reads a checklist; it has no opinions. */
    static final int VOICE = Thoughts.SHIP;
    /** The airlock holds both hatches shut this long while it cycles. */
    static final int CYCLE_TICKS = 60, TURN_TICKS = 100;
    /** The hangar's light banks come on this far apart. */
    static final int BANK_TICKS = 30;

    /** Where the ship is, as the client last heard (for the light in the sky). Null until told. */
    @Nullable public static volatile BlockPos clientOrigin;
    /** Whether the survey pilot has signed aboard, as the client last heard: the light blinks three times. */
    public static volatile boolean clientSigned;

    public static void register(IEventBus bus) {
        bus.addListener(Ship::onServerTick);
        bus.addListener(Ship::onJoin);
        bus.addListener(Ship::onSpawn);
        bus.addListener(Ship::onLogin);
        bus.addListener(Ship::onBreak);
        bus.addListener(Ship::onDetonate);
        bus.addListener(Ship::onUse);
        bus.addListener(Ship::onPiston);
    }

    // ---------------------------------------------------------------- saved

    public static final class Data extends SavedData {
        static final String NAME = "allclear_porchlight";
        @Nullable BlockPos origin;
        /** Chunks drawn, and the lights variant each was last drawn with. */
        final Long2IntOpenHashMap applied = new Long2IntOpenHashMap();
        int stage, lamps;
        long stageTick;
        /** Which hatches the ship itself has open: only those are shut again, so a mined hatch stays mined. */
        boolean outerOpen, innerOpen;
        /** The airlock's cycle: when it began (0 when idle) and whether it began from the hangar side. */
        transient long cycle;
        transient boolean cycleInward, cycleKnown, turnOuter;
        transient long openedAt, turnAt;
        transient int openedCount;
        /** When the bunk lamp will light: someone has walked up to the bunks. */
        transient long lampAt;
        /** The survey pilot has signed the crew board; their bunk lamp is switched off by hand. */
        boolean signed, lampOff;
        /** The last day whose request to board was answered, and whether one waits now; the last day supper was laid. */
        long answeredDay = -1, supperDay = -1;
        transient boolean request;
        /** The ship has had its say on this trip through the lock. */
        transient boolean cycleSaid;

        public static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), NAME);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.origin = NbtUtils.readBlockPos(tag, "Origin").orElse(null);
            d.stage = tag.getInt("Stage");
            d.lamps = tag.getInt("Lamps");
            d.outerOpen = tag.getBoolean("OuterOpen");
            d.innerOpen = tag.getBoolean("InnerOpen");
            d.signed = tag.getBoolean("Signed");
            d.lampOff = tag.getBoolean("LampOff");
            d.answeredDay = tag.contains("AnsweredDay") ? tag.getLong("AnsweredDay") : -1;
            d.supperDay = tag.contains("SupperDay") ? tag.getLong("SupperDay") : -1;
            long[] keys = tag.getLongArray("Chunks");
            int[] values = tag.getIntArray("Applied");
            for (int i = 0; i < keys.length && i < values.length; i++) d.applied.put(keys[i], values[i]);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (origin != null) tag.put("Origin", NbtUtils.writeBlockPos(origin));
            tag.putInt("Stage", stage);
            tag.putInt("Lamps", lamps);
            tag.putBoolean("OuterOpen", outerOpen);
            tag.putBoolean("InnerOpen", innerOpen);
            tag.putBoolean("Signed", signed);
            tag.putBoolean("LampOff", lampOff);
            tag.putLong("AnsweredDay", answeredDay);
            tag.putLong("SupperDay", supperDay);
            tag.putLongArray("Chunks", applied.keySet().toLongArray());
            tag.putIntArray("Applied", applied.values().toIntArray());
            return tag;
        }

        @Nullable public BlockPos origin() { return origin; }
        public int stage() { return stage; }
        public int lamps() { return lamps; }
        public boolean signed() { return signed; }
        public boolean lampOff() { return lampOff; }
        public long answeredDay() { return answeredDay; }
        public int variant() {
            return Porchlight.variant(stage, lamps) | (signed ? Porchlight.SIGNED : 0) | (lampOff ? Porchlight.LAMP_OFF : 0) | (request ? Porchlight.REQUEST : 0);
        }
    }

    // ---------------------------------------------------------------- where

    /** Puts the ship at {@code origin} (its keel, amidships). Tests and the dev command; a world finds its own. */
    public static void place(ServerLevel level, BlockPos origin) {
        Data d = Data.get(level.getServer());
        d.origin = origin.immutable();
        d.applied.clear();
        d.stage = 0;
        d.lamps = 0;
        d.outerOpen = d.innerOpen = false;
        d.cycle = d.lampAt = 0;
        d.signed = d.lampOff = d.request = d.cycleSaid = false;
        d.answeredDay = d.supperDay = -1;
        d.setDirty();
        tellSky(level, d);
    }

    private static void tellSky(ServerLevel level, Data d) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) StoryNetwork.sendSky(p, d.origin, d.signed);
    }

    /**
     * Open water near the lander, so its shadow falls on the sea: tries bearings round the crash site at growing
     * distances and takes the first spot whose whole length is ocean, else the wettest one seen.
     */
    static BlockPos findSite(ServerLevel level, BlockPos crash) {
        long seed = level.getSeed();
        var source = level.getChunkSource();
        var sampler = source.randomState().sampler();
        var biomes = source.getGenerator().getBiomeSource();
        BlockPos settlement = Anchors.block(seed, Anchors.SETTLEMENT).orElse(null);
        BlockPos facility = Anchors.block(seed, Anchors.FACILITY).orElse(null);
        double start = new java.util.Random(seed ^ 0x504F524348L).nextDouble() * Math.PI * 2;
        BlockPos best = null;
        int bestWet = -1;
        for (int dist = NEAR; dist <= FAR; dist += STEP)
            for (int k = 0; k < 24; k++) {
                double a = start + k * Math.PI / 12;
                int x = crash.getX() + (int) Math.round(Math.cos(a) * dist) & ~15, z = crash.getZ() + (int) Math.round(Math.sin(a) * dist) & ~15;
                if (near(x, z, settlement, KEEP_FROM_SETTLEMENT) || near(x, z, facility, KEEP_FROM_FACILITY)) continue;
                int wet = 0, samples = 0;
                for (int dx = Porchlight.X0; dx <= Porchlight.X1; dx += 41)
                    for (int dz = Porchlight.Z0; dz <= Porchlight.Z1; dz += 27) {
                        samples++;
                        var biome = biomes.getNoiseBiome(QuartPos.fromBlock(x + dx), QuartPos.fromBlock(64), QuartPos.fromBlock(z + dz), sampler);
                        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN)) wet++;
                    }
                if (wet > bestWet) { bestWet = wet; best = new BlockPos(x, BASE_Y, z); }
                if (wet == samples) {
                    AllClear.LOGGER.info("Porchlight: holding over open water at {} ({} blocks from the lander)", best, dist);
                    return best;
                }
            }
        if (best == null) best = new BlockPos(crash.getX() + 640 & ~15, BASE_Y, crash.getZ() & ~15);
        AllClear.LOGGER.info("Porchlight: no open water within {} blocks of the lander; holding at {} ({} of its samples over sea)", FAR, best, bestWet);
        return best;
    }

    private static boolean near(int x, int z, @Nullable BlockPos p, int gap) {
        if (p == null) return false;
        long dx = x - p.getX(), dz = z - p.getZ();
        return dx * dx + dz * dz < (long) gap * gap;
    }

    // ---------------------------------------------------------------- tick

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long t = server.getTickCount();
        if (t % 5 != 0) return;
        ServerLevel level = server.overworld();
        Data d = Data.get(server);
        if (d.origin == null) {
            if (t % 100 != 0) return;
            var crash = Anchors.block(level.getSeed(), Anchors.CRASH_SITE);
            if (crash.isEmpty()) return;
            place(level, findSite(level, crash.get()));
        }
        long day = level.getDayTime() / 24000L;
        d.request = day > d.answeredDay;
        draw(level, d);
        long now = level.getGameTime();
        // Who is where: the hangar, each side of each hatch, the chamber, the decks.
        boolean knownInHangar = false, knownAtOuter = false, atInner = false, knownInChamber = false;
        int inChamber = 0;
        boolean knownInside = false, knownPastCorridor = false, knownAtBunks = false;
        int crew = 0, within = 0;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            int[] l = local(d, p.blockPosition());
            if (!inBox(l, Porchlight.MIN_X - 128, -64, Porchlight.MIN_Z - 128, Porchlight.MAX_X + 128, Porchlight.MAX_Y + 64, Porchlight.MAX_Z + 128)) {
                ground(level, p, d, l);
                continue;
            }
            Thoughts.think(p, "porchlight_seen");
            boolean known = recognised(p);
            boolean hangar = l[0] > Porchlight.OUTER_X && l[1] >= Porchlight.DECK1 && section(l);
            boolean door = inBox(l, Porchlight.OUTER_X, Porchlight.DECK1, -4, Porchlight.OUTER_X + 6, Porchlight.DECK1 + 5, 3);
            boolean chamber = inBox(l, Porchlight.INNER_X + 1, Porchlight.DECK1, Porchlight.LOCK_Z0, Porchlight.OUTER_X - 1, Porchlight.DECK1 + 6, Porchlight.LOCK_Z1);
            boolean inside = section(l) && (l[0] < Porchlight.INNER_X || l[0] < Porchlight.OUTER_X && l[1] > Porchlight.DECK1 + 6);   // the overlook sits over the lock
            if (hangar && known) knownInHangar = true;
            if (hangar && known && stewardSpeaks(level)) Thoughts.say(p, "steward_porchlight_apron", Thoughts.STEWARD);
            if (door) {
                if (known) knownAtOuter = true;
                else hail(level, p);
            }
            if (chamber) {
                inChamber++;
                knownInChamber |= known;
            }
            if (inBox(l, Porchlight.INNER_X - 6, Porchlight.DECK1, -4, Porchlight.INNER_X, Porchlight.DECK1 + 5, 3)) atInner = true;   // nobody is ever shut in
            if (chamber || inside) crew++;
            if (inside) {
                within++;
                knownInside = true;
                if (l[0] <= Porchlight.BAYS[4] || l[1] > Porchlight.DECK2) knownPastCorridor = true;
                if (l[1] > Porchlight.DECK2 && l[2] >= 13 && l[0] <= Porchlight.BAYS[4]) knownAtBunks = true;   // the lamp at the far end draws you down the aisle
                if (Story.award(p, ABOARD)) p.getPersistentData().putLong(HAIL_TAG, now);
                rooms(level, p, d, l);
            }
        }
        airlock(level, d, now, knownAtOuter, atInner, inChamber, knownInChamber, crew, within);
        wake(level, d, now, knownInHangar, knownInChamber, knownInside, knownPastCorridor, knownAtBunks);
        if (t % 100 == 0) {
            sweep(level, d);
            if (day > d.supperDay) laySupper(level, d, day);
        }
    }

    // ---------------------------------------------------------------- drawing

    /** A drawn chunk's light cells, as local positions, by local chunk. Built once: the hull never changes shape. */
    private static java.util.Map<Long, java.util.List<int[]>> lights;

    private static java.util.Map<Long, java.util.List<int[]>> lights() {
        if (lights != null) return lights;
        java.util.Map<Long, java.util.List<int[]>> map = new java.util.HashMap<>();
        for (int x = Porchlight.MIN_X; x <= Porchlight.MAX_X; x++)
            for (int z = Porchlight.MIN_Z; z <= Porchlight.MAX_Z; z++)
                for (int y = 0; y <= Porchlight.MAX_Y; y++) {
                    int zone = Porchlight.lightZone(x, y, z);
                    if (zone >= 0) map.computeIfAbsent(ChunkPos.asLong(x >> 4, z >> 4), k -> new java.util.ArrayList<>()).add(new int[]{x, y, z, zone});
                }
        return lights = map;
    }

    /**
     * Draws loaded chunks that haven't been drawn, a few a pass and the ones nearest a player first, then brings
     * the lights of every drawn chunk up to date. The origin is chunk-aligned, so local chunks are world chunks.
     */
    static void draw(ServerLevel level, Data d) {
        BlockPos o = d.origin;
        int variant = d.variant(), ox = o.getX() >> 4, oz = o.getZ() >> 4;
        java.util.List<long[]> todo = null;
        for (int cx = Porchlight.MIN_X >> 4; cx <= Porchlight.MAX_X >> 4; cx++)
            for (int cz = Porchlight.MIN_Z >> 4; cz <= Porchlight.MAX_Z >> 4; cz++) {
                long key = ChunkPos.asLong(ox + cx, oz + cz);
                boolean drawn = d.applied.containsKey(key);
                if (drawn && d.applied.get(key) == variant) continue;
                if (level.getChunkSource().getChunkNow(ox + cx, oz + cz) == null) continue;
                if (drawn) {
                    relight(level, d, lights().get(ChunkPos.asLong(cx, cz)));
                    d.applied.put(key, variant);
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
        for (int i = 0; i < Math.min(FULL_DRAWS_PER_PASS, todo.size()); i++) {
            int cx = (int) todo.get(i)[1], cz = (int) todo.get(i)[2];
            Builder.buildChunk(level, Porchlight.NAME, o, Rotation.NONE, level.getSeed(), variant, cx, cz);
            d.applied.put(ChunkPos.asLong(cx, cz), variant);
            d.setDirty();
        }
    }

    /** Switches one chunk's lights. A cell that no longer holds one of our two light states is somebody's: left alone. */
    private static void relight(ServerLevel level, Data d, @Nullable java.util.List<int[]> cells) {
        if (cells == null) return;
        for (int[] c : cells) {
            BlockState want = Porchlight.lit(c[3], d.variant()) ? Porchlight.LIT : Porchlight.UNLIT;
            BlockPos at = d.origin.offset(c[0], c[1], c[2]);
            BlockState have = level.getBlockState(at);
            if (have != want && (have == Porchlight.LIT || have == Porchlight.UNLIT)) level.setBlock(at, want, 2);
        }
    }

    /** Draws the whole ship now, loading its chunks (tests and the dev command). */
    public static void drawNow(ServerLevel level) {
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        BlockPos o = d.origin;
        for (int cx = (o.getX() + Porchlight.MIN_X) >> 4; cx <= (o.getX() + Porchlight.MAX_X) >> 4; cx++)
            for (int cz = (o.getZ() + Porchlight.MIN_Z) >> 4; cz <= (o.getZ() + Porchlight.MAX_Z) >> 4; cz++) {
                level.getChunk(cx, cz);
                Builder.buildChunk(level, Porchlight.NAME, o, Rotation.NONE, level.getSeed(), d.variant(), cx, cz);
                d.applied.put(ChunkPos.asLong(cx, cz), d.variant());
            }
        d.setDirty();
    }

    /** Dev: the whole ship awake at once, for looking at it. */
    public static void wakeNow(ServerLevel level) {
        Data d = Data.get(level.getServer());
        d.stage = Porchlight.AWAKE;
        d.setDirty();
    }

    // ---------------------------------------------------------------- the wake

    /**
     * The ship wakes where you are. The hangar comes on by itself, a bank at a time from the mouth inward; the
     * airlock's light when you stand in it; the corridors when you step through; the rooms as you walk toward them;
     * and your own lamp two seconds after you reach the bunks.
     */
    private static void wake(ServerLevel level, Data d, long now, boolean hangar, boolean chamber, boolean inside, boolean pastCorridor, boolean atBunks) {
        int before = d.stage;
        if (d.stage == 0) {
            if (hangar || chamber || inside) step(level, d, now, 134, Porchlight.DECK1 + 6);
        } else if (d.stage < 4) {
            if (now - d.stageTick >= BANK_TICKS) step(level, d, now, 134 - d.stage * 18, Porchlight.DECK1 + 6);
        } else if (d.stage == 4) {
            if (chamber || inside) step(level, d, now, 67, Porchlight.DECK1 + 3);
        } else if (d.stage == 5) {
            if (inside) step(level, d, now, 60, Porchlight.DECK1 + 3);
        } else if (d.stage == 6) {
            if (pastCorridor && now - d.stageTick >= 10) step(level, d, now, 44, Porchlight.DECK2 + 3);
        } else if (d.stage == 7) {
            if (atBunks && d.lampAt == 0) d.lampAt = now + 40;
            if (d.lampAt != 0 && now >= d.lampAt) {
                d.stage = Porchlight.AWAKE;
                d.stageTick = now;
                d.setDirty();
                sound(level, d, Porchlight.BUNK_X0 - 2, Porchlight.DECK2 + 2, Porchlight.Z1 - 1, net.minecraft.sounds.SoundEvents.LEVER_CLICK, 0.6F, 1.6F);
            }
        }
        if (before < 4 && d.stage == 4) sound(level, d, 100, Porchlight.DECK1 + 6, 0, net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, 1.2F, 0.6F);
    }

    /** One more bank of lights, with the clunk of its breaker. */
    private static void step(ServerLevel level, Data d, long now, int x, int y) {
        d.stage++;
        d.stageTick = now;
        d.setDirty();
        sound(level, d, x, y, 0, net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN, 2.5F, 0.5F);
    }

    private static void sound(ServerLevel level, Data d, int x, int y, int z, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, d.origin.offset(x, y, z), sound, net.minecraft.sounds.SoundSource.BLOCKS, volume, pitch);
    }

    // ---------------------------------------------------------------- the airlock

    /**
     * One hatch at a time. Outside it, a suit the ship knows opens the outer hatch; step into the chamber and both
     * shut for three seconds while it cycles, then the far one opens. Nobody is shut in: from inside the ship the
     * inner hatch opens for anyone, and a chamber holding nobody the ship knows lets them back out to the hangar.
     */
    /**
     * One hatch at a time, and nobody is ever shut in. Empty, the lock opens toward whoever waits (taking turns when
     * somebody waits at each side). Occupied, it shuts both hatches, holds three seconds, then opens the far one: the
     * inner hatch only for a cycle a known suit took part in. If that leaves somebody waiting, it turns round.
     */
    private static void airlock(ServerLevel level, Data d, long now, boolean knownAtOuter, boolean atInner, int chamber, boolean knownInChamber, int crew, int within) {
        boolean outer, inner;
        if (chamber == 0) {
            d.cycle = d.openedAt = 0;
            d.cycleSaid = d.cycleKnown = false;
            if (knownAtOuter && atInner) {
                if (now - d.turnAt > TURN_TICKS) {
                    d.turnOuter = !d.turnOuter;
                    d.turnAt = now;
                }
            } else {
                d.turnOuter = knownAtOuter;
                d.turnAt = now;
            }
            outer = knownAtOuter && d.turnOuter;
            inner = atInner && !outer;
        } else {
            if (d.cycle == 0) {
                d.cycle = now;
                d.openedAt = 0;
                d.cycleKnown = false;
                d.cycleInward = d.outerOpen || !d.innerOpen;
                sound(level, d, 67, Porchlight.DECK1 + 2, 0, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, 0.5F, 0.5F);
            }
            d.cycleKnown |= knownInChamber;
            // Somebody is waiting at the hatch that stayed shut, or came in after this one opened: turn the lock round.
            if (d.openedAt != 0 && now - d.openedAt > TURN_TICKS && ((d.cycleInward && d.cycleKnown ? knownAtOuter : atInner) || chamber > d.openedCount)) {
                d.cycleInward = !(d.cycleInward && d.cycleKnown);
                if (d.cycleInward) d.cycleKnown = true;   // opened from inside: crew are letting them in
                d.cycle = now;
                d.openedAt = 0;
                d.cycleSaid = false;
                sound(level, d, 67, Porchlight.DECK1 + 2, 0, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, 0.5F, 0.5F);
            }
            boolean toShip = d.cycleInward && d.cycleKnown;
            if (d.openedAt == 0) {
                d.outerOpen = hatch(level, d, Porchlight.OUTER_X, false, d.outerOpen);
                d.innerOpen = hatch(level, d, Porchlight.INNER_X, false, d.innerOpen);
                if (d.outerOpen || d.innerOpen) d.cycle = now;   // the count starts once both are shut
                if (d.outerOpen || d.innerOpen || now - d.cycle < CYCLE_TICKS) return;
                d.openedAt = now;
                d.openedCount = chamber;
                boolean lamps = !toShip && !d.cycleInward && !d.cycleSaid && within == 0 && d.stage >= Porchlight.AWAKE;
                for (ServerPlayer p : level.players()) {
                    int[] l = local(d, p.blockPosition());
                    if (!inBox(l, Porchlight.INNER_X + 1, Porchlight.DECK1, Porchlight.LOCK_Z0, Porchlight.OUTER_X - 1, Porchlight.DECK1 + 6, Porchlight.LOCK_Z1) || !recognised(p)) continue;
                    if (toShip) Thoughts.say(p, "porchlight_welcome", VOICE, COUNT[Math.min(crew, COUNT.length - 1)]);
                    else if (lamps) Thoughts.speak(p, d.lampOff ? "porchlight_lamps_out" : "porchlight_lamp_on", VOICE);   // nobody left aboard: the ship counts its lamps
                }
                if (lamps) {
                    d.cycleSaid = true;
                    if (d.lampOff) {
                        d.lampOff = false;
                        d.setDirty();
                        sound(level, d, Porchlight.BUNK_X0 - 2, Porchlight.DECK2 + 2, Porchlight.Z1 - 1, net.minecraft.sounds.SoundEvents.LEVER_CLICK, 0.6F, 1.6F);
                    }
                }
            }
            outer = !toShip;
            inner = toShip;
        }
        // Shut first; a hatch opens only once the other one really is shut.
        if (!outer) d.outerOpen = hatch(level, d, Porchlight.OUTER_X, false, d.outerOpen);
        if (!inner) d.innerOpen = hatch(level, d, Porchlight.INNER_X, false, d.innerOpen);
        if (outer && !d.innerOpen) d.outerOpen = hatch(level, d, Porchlight.OUTER_X, true, d.outerOpen);
        if (inner && !d.outerOpen) d.innerOpen = hatch(level, d, Porchlight.INNER_X, true, d.innerOpen);
    }

    private static final String[] COUNT = {"none", "one", "two", "three", "four", "five", "six", "more than six"};

    /**
     * Opens or shuts one hatch and says whether it now stands open. It shuts only a hatch it opened itself, only
     * into empty cells, and never on anyone standing in the doorway.
     */
    private static boolean hatch(ServerLevel level, Data d, int x, boolean open, boolean wasOpen) {
        if (open == wasOpen) return wasOpen;
        BlockPos lo = d.origin.offset(x, Porchlight.HATCH_Y0, Porchlight.HATCH_Z0), hi = d.origin.offset(x, Porchlight.HATCH_Y1, Porchlight.HATCH_Z1);
        if (!level.isLoaded(lo) || !level.isLoaded(hi)) return wasOpen;
        if (!open && !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, net.minecraft.world.phys.AABB.encapsulatingFullBlocks(lo, hi).inflate(0.3, 0, 0.3)).isEmpty()) return true;
        for (BlockPos at : BlockPos.betweenClosed(lo, hi)) {
            BlockState now = level.getBlockState(at);
            if (open && now == Porchlight.HATCH) level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            else if (!open && now.isAir()) level.setBlock(at, Porchlight.HATCH, 3);
        }
        d.setDirty();
        level.playSound(null, lo, open ? net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN : net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE,
                net.minecraft.sounds.SoundSource.BLOCKS, 1F, 0.6F);
        return open;
    }

    /** A suit the ship doesn't know: it says so, now and then, and stays shut. */
    private static void hail(ServerLevel level, ServerPlayer p) {
        long now = level.getGameTime();
        if (now - p.getPersistentData().getLong(HAIL_TAG) < 600) return;
        p.getPersistentData().putLong(HAIL_TAG, now);
        Thoughts.speak(p, "porchlight_unknown", VOICE);
        Thoughts.think(p, "porchlight_locked");
    }

    // ---------------------------------------------------------------- lines

    private static void rooms(ServerLevel level, ServerPlayer p, Data d, int[] l) {
        boolean deck2 = l[1] > Porchlight.DECK2 && l[1] < Porchlight.TOP;
        if (d.stage >= 7 && deck2 && l[0] >= Porchlight.ROOM_X && l[0] < 56 && l[2] < -4) Thoughts.say(p, "porchlight_supper", VOICE);
        if (d.stage >= Porchlight.AWAKE && deck2 && l[0] > 8 && l[0] < 56 && l[2] >= 13) Thoughts.think(p, "porchlight_bunks");
        if (deck2 && l[0] > Porchlight.INNER_X && l[0] < Porchlight.OUTER_X && d.request) Thoughts.say(p, "porchlight_requests", VOICE);
        if (AllClearState.get(level).getChapter() >= 3 && p.tickCount % 200 < 5) Thoughts.think(p, "porchlight_quiet");
    }

    private static boolean stewardSpeaks(ServerLevel level) {
        AllClearState state = AllClearState.get(level);
        return state.getChapter() >= 3 && !state.isStewardDestroyed();
    }

    private static final String[] BEARINGS = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};

    /**
     * On the ground. Before you have been up: the light is noticed when you look at it on a clear night, and once the
     * radio works the ship says where it is. After: you know whose bunks those are, and STEWARD has a word about it.
     */
    private static void ground(ServerLevel level, ServerPlayer p, Data d, int[] l) {
        if (p.tickCount % 20 >= 5) return;
        if (!Story.has(p, ABOARD)) {
            double dx = d.origin.getX() + 120.5 - p.getX(), dy = d.origin.getY() + Porchlight.MAX_Y - p.getEyeY(), dz = d.origin.getZ() + 0.5 - p.getZ();
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (Story.has(p, "radio_called")) {
                int octant = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8);
                Thoughts.say(p, "porchlight_hail", VOICE, BEARINGS[octant], String.valueOf(Math.round(flat / 50) * 50));
            } else if (lookingAt(level, p, d)) Thoughts.think(p, "porchlight_star");
            return;
        }
        if (p.getY() > 200) return;
        Thoughts.think(p, "porchlight_leaving");
        if (d.signed && lookingAt(level, p, d)) Thoughts.think(p, "porchlight_three");
        if (stewardSpeaks(level)) {
            Thoughts.say(p, "steward_porchlight", Thoughts.STEWARD);
            if (p.getPersistentData().getBoolean(ANSWERED_TAG)) Thoughts.say(p, "steward_porchlight_answered", Thoughts.STEWARD);
        }
    }

    /** Out under a clear night sky, within sight of it, and looking within about twelve degrees of the light. */
    private static boolean lookingAt(ServerLevel level, ServerPlayer p, Data d) {
        double dx = d.origin.getX() + 120.5 - p.getX(), dy = d.origin.getY() + Porchlight.MAX_Y - p.getEyeY(), dz = d.origin.getZ() + 0.5 - p.getZ();
        if (dx * dx + dz * dz > 2000.0 * 2000.0 || !level.isNight() || level.isRaining() || !level.canSeeSky(p.blockPosition().above())) return false;
        return p.getLookAngle().dot(new net.minecraft.world.phys.Vec3(dx, dy, dz).normalize()) > 0.978;
    }

    /**
     * The ship answers a suit with a working Short-Range Radio: the end of Wake. Before that it stays shut. Each
     * suit answers for itself; a crewmate can still walk a stranger through the lock.
     */
    public static boolean recognised(ServerPlayer p) {
        return Story.has(p, ABOARD) || Story.has(p, "radio_called") || p.getInventory().hasAnyMatching(s -> s.is(ModBlocks.RADIO.get().asItem()));
    }

    /** Supper is held for six: each morning a place whose plate is gone is laid again. Only into empty cells. */
    private static void laySupper(ServerLevel level, Data d, long day) {
        if (!level.isLoaded(d.origin.offset(42, Porchlight.DECK2 + 2, -16))) return;   // tomorrow, or whenever somebody next comes
        for (int x : new int[]{38, 42, 46})
            for (int z = -16; z <= -15; z++) {
                BlockPos at = d.origin.offset(x, Porchlight.DECK2 + 2, z);
                BlockState have = level.getBlockState(at);
                if ((have.isAir() || have.is(Blocks.CAKE)) && !level.getBlockState(at.below()).isAir()) level.setBlock(at, Blocks.CAKE.defaultBlockState(), 3);
            }
        d.supperDay = day;
        d.setDirty();
    }

    /** A bunk is a bunk: use one and you wake there. */
    private static void onUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (!(p.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        int[] l = local(d, event.getPos());
        if (!inBox(l, Porchlight.X0, 0, Porchlight.Z0, Porchlight.X1, Porchlight.TOP, Porchlight.Z1)) return;
        boolean bunk = l[1] >= Porchlight.DECK2 + 1 && l[1] <= Porchlight.DECK2 + 2 && l[2] >= Porchlight.Z1 - 3 && l[2] <= Porchlight.Z1 - 1
                && Math.floorMod(l[0] - Porchlight.BUNK_X0, Porchlight.BUNK_STEP) <= 1 && Math.floorDiv(l[0] - Porchlight.BUNK_X0, Porchlight.BUNK_STEP) >= 0
                && Math.floorDiv(l[0] - Porchlight.BUNK_X0, Porchlight.BUNK_STEP) < Porchlight.BUNKS.length && level.getBlockEntity(event.getPos()) == null;
        boolean ours = bunk || isControl(l);
        if (!ours) return;
        // One answer a second, from one hand: a held button must not queue a page of replies.
        Long last = CLICKED.get(p.getUUID());
        long tick = level.getGameTime();
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || last != null && tick - last < 20) {
            if (bunk || !(level.getBlockState(event.getPos()).getBlock() instanceof net.minecraft.world.level.block.ButtonBlock)) {
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
            return;
        }
        CLICKED.put(p.getUUID(), tick);
        if (controls(level, p, d, l, event.getPos())) {
            // A button still clicks; a sign must not open for editing.
            if (!(level.getBlockState(event.getPos()).getBlock() instanceof net.minecraft.world.level.block.ButtonBlock)) {
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
            return;
        }
        if (!bunk) return;
        int i = Math.floorDiv(l[0] - Porchlight.BUNK_X0, Porchlight.BUNK_STEP);
        if (i > 0 && level.getServer().getPlayerCount() <= 1) {
            // Alone, the other bunks are somebody else's.
            String name = Porchlight.BUNKS[i];
            Thoughts.speak(p, "porchlight_bunk_other", VOICE, name.charAt(0) + name.substring(1).toLowerCase(java.util.Locale.ROOT));
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            return;
        }
        BlockPos wake = d.origin.offset(Porchlight.BUNK_X0 + i * Porchlight.BUNK_STEP, Porchlight.DECK2 + 1, Porchlight.Z1 - 5);
        p.setRespawnPosition(Level.OVERWORLD, wake, 0F, true, false);
        Thoughts.speak(p, "porchlight_bunk", VOICE);
        level.playSound(null, event.getPos(), net.minecraft.sounds.SoundEvents.WOOL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 0.8F);
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    /**
     * The three things aboard that answer a hand: the crew board (sign by your name), the two buttons that answer a
     * request to board, and your own bunk lamp. True when the click was one of them.
     */
    private static final java.util.Map<java.util.UUID, Long> CLICKED = new java.util.HashMap<>();

    private static boolean isControl(int[] l) {
        return l[0] == Porchlight.BOARD_X && l[2] == Porchlight.BOARD_Z0 && (l[1] == Porchlight.BOARD_Y || l[1] == Porchlight.BOARD_Y - 1)
                || l[0] == Porchlight.ANSWER_X && l[1] == Porchlight.ANSWER_Y && (l[2] == Porchlight.DECLINE_Z || l[2] == Porchlight.ADMIT_Z)
                || l[0] == Porchlight.BUNK_X0 - 2 && l[1] == Porchlight.DECK2 + 2 && l[2] == Porchlight.Z1 - 1;
    }

    private static boolean controls(ServerLevel level, ServerPlayer p, Data d, int[] l, BlockPos pos) {
        if (l[0] == Porchlight.BOARD_X && l[2] == Porchlight.BOARD_Z0 && (l[1] == Porchlight.BOARD_Y || l[1] == Porchlight.BOARD_Y - 1)) {
            sign(level, p, d);
            return true;
        }
        if (l[0] == Porchlight.ANSWER_X && l[1] == Porchlight.ANSWER_Y && (l[2] == Porchlight.DECLINE_Z || l[2] == Porchlight.ADMIT_Z)) {
            answer(level, p, d, l[2] == Porchlight.ADMIT_Z);
            return true;
        }
        if (l[0] == Porchlight.BUNK_X0 - 2 && l[1] == Porchlight.DECK2 + 2 && l[2] == Porchlight.Z1 - 1 && d.stage >= Porchlight.AWAKE) {
            d.lampOff = !d.lampOff;
            d.setDirty();
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.LEVER_CLICK, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, d.lampOff ? 1.2F : 1.6F);
            return true;
        }
        return false;
    }

    /** Signed aboard: your lamp on the crew board, and from now on the light in the sky blinks three times. */
    public static void sign(ServerLevel level, ServerPlayer p, Data d) {
        if (d.signed) return;
        d.signed = true;
        d.setDirty();
        tellSky(level, d);
        sound(level, d, Porchlight.BOARD_X, Porchlight.BOARD_Y + 1, Porchlight.BOARD_Z0, net.minecraft.sounds.SoundEvents.LEVER_CLICK, 0.8F, 1.6F);
        for (ServerPlayer each : level.players()) if (inside(each)) Thoughts.say(each, "porchlight_signed", VOICE);
    }

    /**
     * Each morning something unsigned asks to come aboard, and the ship declines. Crew may answer instead: decline
     * by hand, or try to admit it and find that one signature of six is not enough.
     */
    public static void answer(ServerLevel level, ServerPlayer p, Data d, boolean admit) {
        long day = level.getDayTime() / 24000L;
        if (day <= d.answeredDay) {
            Thoughts.speak(p, "porchlight_no_request", VOICE);
            return;
        }
        d.answeredDay = day;
        d.setDirty();
        p.getPersistentData().putBoolean(ANSWERED_TAG, true);
        if (admit) {
            Thoughts.speak(p, "porchlight_admit", VOICE);
            Thoughts.think(p, "porchlight_good");
        } else Thoughts.speak(p, "porchlight_declined", VOICE, String.valueOf(Math.max(1, day)));
    }

    // ---------------------------------------------------------------- aboard

    private static int[] local(Data d, BlockPos p) {
        return new int[]{p.getX() - d.origin.getX(), p.getY() - d.origin.getY(), p.getZ() - d.origin.getZ()};
    }

    private static boolean inBox(int[] l, int x0, int y0, int z0, int x1, int y1, int z1) {
        return l[0] >= x0 && l[0] <= x1 && l[1] >= y0 && l[1] <= y1 && l[2] >= z0 && l[2] <= z1;
    }

    /** Within the eight-sided hull itself: standing on its roof or its shoulders is not aboard. */
    private static boolean section(int[] l) {
        if (l[0] < Porchlight.X0 || l[0] > Porchlight.X1 || l[1] <= 0 || l[1] >= Porchlight.TOP) return false;
        int in = Porchlight.inset(l[1]);
        return l[2] > Porchlight.Z0 + in && l[2] < Porchlight.Z1 - in;
    }

    private static boolean aboard(Data d, BlockPos p) {
        return d.origin != null && section(local(d, p));
    }

    /** Anywhere in the hull, the open hangar included. */
    public static boolean aboard(Entity e) {
        if (!(e.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return false;
        return aboard(Data.get(level.getServer()), e.blockPosition());
    }

    /** Past the outer hatch. STEWARD has no authority here: its voice waits on the hangar deck. */
    public static boolean inside(Entity e) {
        if (!(e.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return false;
        Data d = Data.get(level.getServer());
        return aboard(d, e.blockPosition()) && e.blockPosition().getX() - d.origin.getX() < Porchlight.OUTER_X;
    }

    /** In or over the ship's footprint, from just under the keel up. */
    private static boolean onShip(Data d, double x, double y, double z) {
        if (d.origin == null) return false;
        int[] l = {(int) Math.floor(x) - d.origin.getX(), (int) Math.floor(y) - d.origin.getY(), (int) Math.floor(z) - d.origin.getZ()};
        return inBox(l, Porchlight.MIN_X - 4, -8, Porchlight.MIN_Z - 4, Porchlight.MAX_X + 4, 400, Porchlight.MAX_Z + 4);
    }

    /** Whether a column is under or over the ship: nothing of ours spawns on its roof as if it were ground. */
    public static boolean overShip(Level level, int x, int z) {
        if (!(level instanceof ServerLevel server) || server.dimension() != Level.OVERWORLD) return false;
        return onShip(Data.get(server.getServer()), x, BASE_Y, z);
    }

    /** No mobs, ever: nothing hostile is made on the ship. One that was saved there is left for the sweep. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk()) return;
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (!(event.getEntity() instanceof Enemy)) return;
        Entity e = event.getEntity();
        if (e.hasCustomName() || e instanceof net.minecraft.world.entity.boss.wither.WitherBoss) return;   // somebody's, or somebody's materials
        if (onShip(Data.get(level.getServer()), e.getX(), e.getY(), e.getZ())) event.setCanceled(true);
    }

    /** Whatever hostile got here another way (flew in, rode in) is gone in a puff. One with a name is somebody's: it stays. */
    private static void sweep(ServerLevel level, Data d) {
        var box = new net.minecraft.world.phys.AABB(d.origin.getX() + Porchlight.MIN_X - 4, d.origin.getY() - 8, d.origin.getZ() + Porchlight.MIN_Z - 4,
                d.origin.getX() + Porchlight.MAX_X + 5, d.origin.getY() + Porchlight.MAX_Y + 24, d.origin.getZ() + Porchlight.MAX_Z + 5);
        for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box, m -> m instanceof Enemy && !m.hasCustomName() && !(m instanceof net.minecraft.world.entity.boss.wither.WitherBoss))) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, mob.getX(), mob.getY() + 1, mob.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
            mob.discard();
        }
    }

    /** Its shadow darkens the sea beneath it: no monster spawns in that shade because of us. */
    private static void onSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != net.minecraft.world.entity.MobSpawnType.NATURAL) return;
        if (!(event.getEntity() instanceof Enemy)) return;
        ServerLevel level = event.getLevel().getLevel();
        if (level.dimension() != Level.OVERWORLD) return;
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        int lx = (int) Math.floor(event.getX()) - d.origin.getX(), lz = (int) Math.floor(event.getZ()) - d.origin.getZ();
        if (event.getY() < level.getSeaLevel() - 3) return;   // caves and the deep are not in its shade
        if (lx >= Porchlight.MIN_X && lx <= Porchlight.MAX_X && lz >= Porchlight.MIN_Z && lz <= Porchlight.MAX_Z) {
            event.setSpawnCancelled(true);
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- the hull holds

    /** Whether the block here is the ship's own hull, hatch or light: what the design put here and nobody has changed. */
    public static boolean isHull(ServerLevel level, BlockPos pos) {
        return hull(level, Data.get(level.getServer()), pos);
    }

    private static boolean hull(ServerLevel level, Data d, BlockPos pos) {
        if (d.origin == null) return false;
        int[] l = local(d, pos);
        if (!inBox(l, Porchlight.MIN_X, 0, Porchlight.MIN_Z, Porchlight.MAX_X, Porchlight.MAX_Y, Porchlight.MAX_Z)) return false;
        BlockState have = level.getBlockState(pos);
        if (Porchlight.lightZone(l[0], l[1], l[2]) >= 0) return have == Porchlight.LIT || have == Porchlight.UNLIT;
        BlockState design = Porchlight.at(l[0], l[1], l[2]);
        return design != null && have.is(design.getBlock());
    }

    /** The hull can't be quarried. What a player builds aboard, and the furniture, are theirs to move. */
    private static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (event.getPlayer() != null && event.getPlayer().isCreative() && event.getPlayer().hasPermissions(2)) return;   // operators building
        if (hull(level, Data.get(level.getServer()), event.getPos())) event.setCanceled(true);
    }

    private static void onDetonate(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        event.getAffectedBlocks().removeIf(pos -> hull(level, d, pos));
    }

    /** No piston pushes or pulls the hull. */
    private static void onPiston(net.neoforged.neoforge.event.level.PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = Data.get(level.getServer());
        if (d.origin == null || !inBox(local(d, event.getPos()), Porchlight.MIN_X - 16, -16, Porchlight.MIN_Z - 16, Porchlight.MAX_X + 16, Porchlight.MAX_Y + 16, Porchlight.MAX_Z + 16)) return;
        var helper = event.getStructureHelper();
        if (helper == null || !helper.resolve()) return;
        for (BlockPos p : helper.getToPush()) if (hull(level, d, p)) { event.setCanceled(true); return; }
        for (BlockPos p : helper.getToDestroy()) if (hull(level, d, p)) { event.setCanceled(true); return; }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Data d = Data.get(p.server);
        if (d.origin != null) StoryNetwork.sendSky(p, d.origin, d.signed);
    }
}

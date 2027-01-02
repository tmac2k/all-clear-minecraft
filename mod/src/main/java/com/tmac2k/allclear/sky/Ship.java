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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
        /** The search for that place, while it is on. Not saved: a world closed in the middle starts it again. */
        @Nullable SkySite.Search search;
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
        /** Slice B. The decks the mission objectives have opened (bit 0 = objective 1). */
        int decks;
        /** Where the lighter is berthed (0 the hangar, 1 the ground), and its pad on the ground once it has been down. */
        int lighterAt;
        @Nullable BlockPos ground;
        /** Every pod the lighter has stood on the ground, by where it is, and the one it uses now. */
        final java.util.Map<String, BlockPos> berths = new java.util.LinkedHashMap<>();
        String dest = WRECK;
        /** What the lock was doing when the world was shut: 0 nothing, 1 letting somebody in, 2 letting somebody out. */
        transient int lockWas;
        transient long lockUntil;
        /** A trip under way (when it ends, and from which end) or a call (when it arrives, and where). */
        transient long lighterStart, lighterArrive, lighterOpenAt;
        transient int lighterFrom, lighterCall;
        transient boolean lighterMoved;
        /** Decks whose suit has been told they are ready, and decks whose lights have come on after their doors. */
        int ready, deckLit;
        transient long[] litAt = new long[5];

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
            d.decks = tag.getInt("Decks");
            d.ready = tag.getInt("Ready");
            d.deckLit = tag.getInt("DeckLit");
            d.lighterAt = tag.getInt("LighterAt");
            d.ground = NbtUtils.readBlockPos(tag, "Ground").orElse(null);
            CompoundTag berths = tag.getCompound("Berths");
            for (String key : berths.getAllKeys()) NbtUtils.readBlockPos(berths, key).ifPresent(at -> d.berths.put(key, at));
            if (tag.contains("Dest")) d.dest = tag.getString("Dest");
            // Only a save from before there was more than one pad: a pad picked but not yet flown to has no pod.
            if (d.ground != null && !tag.contains("Berths")) d.berths.put(d.dest, d.ground);
            d.lockWas = tag.getInt("Lock");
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
            tag.putInt("Decks", decks);
            tag.putInt("Ready", ready);
            tag.putInt("DeckLit", deckLit);
            tag.putInt("LighterAt", lighterAt);
            if (ground != null) tag.put("Ground", NbtUtils.writeBlockPos(ground));
            CompoundTag pods = new CompoundTag();
            berths.forEach((key, at) -> pods.put(key, NbtUtils.writeBlockPos(at)));
            tag.put("Berths", pods);
            tag.putString("Dest", dest);
            tag.putInt("Lock", cycle == 0 ? 0 : cycleInward ? 1 : 2);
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
        public int decks() { return decks; }
        public int lighterAt() { return lighterAt; }
        @Nullable public BlockPos ground() { return ground; }
        public int variant() {
            return Porchlight.variant(stage, lamps) | (signed ? Porchlight.SIGNED : 0) | (lampOff ? Porchlight.LAMP_OFF : 0) | (request ? Porchlight.REQUEST : 0)
                    | (decks & 31) << Porchlight.DECK_SHIFT | (deckLit & 31) << Porchlight.LIT_SHIFT
                    | (lighterAt == 0 && lighterStart == 0 ? Porchlight.LIGHTER_HERE : 0) | Porchlight.STEEL_DOORS;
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
        d.decks = d.ready = d.deckLit = d.lighterAt = 0;
        d.ground = null;
        d.berths.clear();
        d.dest = WRECK;
        d.lockWas = 0;
        d.lighterStart = d.lighterArrive = d.lighterOpenAt = 0;
        d.litAt = new long[5];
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
    static SkySite.Search findSite(ServerLevel level, BlockPos crash) {
        long seed = level.getSeed();
        BlockPos settlement = Anchors.block(seed, Anchors.SETTLEMENT).orElse(null);
        BlockPos facility = Anchors.block(seed, Anchors.FACILITY).orElse(null);
        double start = new java.util.Random(seed ^ 0x504F524348L).nextDouble() * Math.PI * 2;
        // Every place it could hold, the wettest first and the nearest of those first; then the first that nobody has built in or lives under.
        java.util.List<int[]> spots = new java.util.ArrayList<>();
        for (int dist = NEAR; dist <= FAR; dist += STEP)
            for (int k = 0; k < 24; k++) {
                double a = start + k * Math.PI / 12;
                int x = crash.getX() + (int) Math.round(Math.cos(a) * dist) & ~15, z = crash.getZ() + (int) Math.round(Math.sin(a) * dist) & ~15;
                if (near(x, z, settlement, KEEP_FROM_SETTLEMENT) || near(x, z, facility, KEEP_FROM_FACILITY)) continue;
                spots.add(new int[]{x, z});
            }
        java.util.List<int[]> around = new java.util.ArrayList<>();
        for (int dx = Porchlight.X0; dx <= Porchlight.X1; dx += 41) for (int dz = Porchlight.Z0; dz <= Porchlight.Z1; dz += 27) around.add(new int[]{dx, dz});
        return new SkySite.Search(level, "Porchlight", spots, around, BASE_Y, new SkySite.Box(Porchlight.MIN_X, Porchlight.MIN_Z, Porchlight.MAX_X, Porchlight.MAX_Z, BASE_Y, BASE_Y + Porchlight.MAX_Y),
                new BlockPos(crash.getX() + 640 & ~15, BASE_Y, crash.getZ() & ~15));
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
        ServerLevel level = server.overworld();
        Data d = Data.get(server);
        if (d.origin != null) lighterTick(level, d, level.getGameTime());   // every tick: a trip is timed to the tick
        if (d.origin == null) {
            if (d.search == null) {
                if (t % 100 != 0) return;
                var crash = Anchors.block(level.getSeed(), Anchors.CRASH_SITE);
                if (crash.isEmpty()) return;
                d.search = findSite(level, crash.get());
            }
            BlockPos at = d.search.step();
            if (at == null) return;
            d.search = null;
            place(level, at);
        }
        if (t % 5 != 0) return;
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
            if (hangar && known && com.tmac2k.allclear.item.DomeglassVisorItem.sealed(p)) Thoughts.say(p, "porchlight_seal", VOICE);
            if (hangar && known && stewardSpeaks(level)) Thoughts.say(p, "steward_porchlight_apron", Thoughts.STEWARD);
            if (known && t % 20 == 0) payoffs(level, p, d, l, hangar, door || chamber);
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
                if (known && t % 20 == 0) {
                    decks(level, p, d, l);
                    if (p.getInventory().hasAnyMatching(s -> s.is(ModBlocks.DOMEGLASS.get().asItem()))) Thoughts.think(p, "domeglass");
                }
            }
        }
        airlock(level, d, now, knownAtOuter, atInner, inChamber, knownInChamber, crew, within);
        deckLights(level, d, now);
        if (t % 20 == 0) clearSeats(level, d);
        if (t % 40 == 0) crewAboard(level, d);
        if (t % 100 == 0) mendControls(level, d);
        if (t % 40 == 0) labels(level, d);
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
                if (!Builder.canDraw(level, ox + cx, oz + cz)) continue;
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
        long since = System.nanoTime();
        for (int i = 0; i < Math.min(FULL_DRAWS_PER_PASS, todo.size()) && (i == 0 || !Builder.passSpent(since)); i++) {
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
            BlockState want = Porchlight.state(c[3], c[1], d.variant());
            BlockPos at = d.origin.offset(c[0], c[1], c[2]);
            BlockState have = level.getBlockState(at);
            // A door only ever opens: once it has, whatever stands in the doorway is somebody's.
            if (have != want && Porchlight.ours(c[3], c[1], have)) level.setBlock(at, want, 2);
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

    /** Tests: a world the ship has not come to. */
    public static void forgetForTests(ServerLevel level) {
        Data.get(level.getServer()).origin = null;
    }

    /** Dev: the whole ship awake at once, for looking at it. */
    public static void wakeNow(ServerLevel level) {
        Data d = Data.get(level.getServer());
        d.stage = Porchlight.AWAKE;
        d.setDirty();
    }

    /** Dev and tests: every deck open, as if all five objectives were done. */
    public static void openNow(ServerLevel level) {
        Data d = Data.get(level.getServer());
        d.decks = d.ready = 31;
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
        // It is only for whoever was in it: five minutes after the world opens, the lock has forgotten.
        if (d.lockWas != 0) {
            if (d.lockUntil == 0) d.lockUntil = now + 6000;
            else if (now > d.lockUntil) d.lockWas = 0;
        }
        if (chamber == 0) {
            if (d.cycle != 0) d.setDirty();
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
            if (outer || inner) d.lockWas = 0;                                      // an empty lock has opened for somebody else
        } else {
            if (d.cycle == 0) {
                d.cycle = now;
                d.openedAt = 0;
                d.cycleKnown = false;
                // Somebody the world was shut on, half way through the lock, goes on the way they were going.
                d.cycleInward = d.lockWas != 0 ? d.lockWas == 1 : d.outerOpen || !d.innerOpen;
                d.lockWas = 0;
                d.setDirty();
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
    /** The late payoffs: Adam at the gate, a craft on the cradle, the flight home leaving from here. Each is said once. */
    private static void payoffs(ServerLevel level, ServerPlayer p, Data d, int[] l, boolean hangar, boolean gate) {
        if (gate && !Thoughts.had(p, "porchlight_adam")) {
            var adams = level.getEntitiesOfClass(com.tmac2k.allclear.entity.AdamEntity.class, p.getBoundingBox().inflate(10), a -> a.isAlive() && a.isFollowing(p));
            if (!adams.isEmpty()) {
                // The ship was told to keep STEWARD's people out. It reads him, and opens.
                Thoughts.say(p, "porchlight_adam", Thoughts.ADAM);
                com.tmac2k.allclear.story.Scenes.after(p, 70, () -> Thoughts.say(p, "porchlight_adam_ship", VOICE));
                level.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1.2F);
            }
        }
        if (!hangar) return;
        boolean cradle = inBox(l, Porchlight.CRADLE_X0 - 2, Porchlight.DECK1, Porchlight.CRADLE_Z0 - 2, Porchlight.CRADLE_X1 + 2, Porchlight.DECK1 + 14, Porchlight.CRADLE_Z1 + 2);
        Entity ride = p.getVehicle();
        if (cradle && ride != null && !Thoughts.had(p, "porchlight_cradle")) {
            boolean pilgrim = Story.has(p, "pilgrim_refit");
            Thoughts.say(p, "porchlight_cradle", VOICE);
            com.tmac2k.allclear.story.Scenes.after(p, 60, () -> Thoughts.say(p, pilgrim ? "porchlight_cradle_pilgrim" : "porchlight_cradle_other", VOICE));
            sound(level, d, Porchlight.CRADLE_X0 + 16, Porchlight.DECK1 + 2, 0, net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE, 1.5F, 0.5F);
            sound(level, d, Porchlight.CRADLE_X0 + 16, Porchlight.DECK1 + 2, 0, net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, 0.8F, 1.4F);
        }
        if (com.tmac2k.allclear.story.FlightHome.cleared(p)) {
            // The way home can leave from here: the ship counts who is aboard and keeps the lights on.
            Thoughts.say(p, "porchlight_window", VOICE);
            if (ride != null && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(ride.getType()).getPath().contains("rocket") && !Thoughts.had(p, "porchlight_launch")) {
                Thoughts.say(p, "porchlight_launch", VOICE, String.valueOf(Integer.bitCount(d.lamps & 63)));
                com.tmac2k.allclear.story.Scenes.after(p, 80, () -> Thoughts.say(p, "porchlight_launch_2", VOICE));
            }
        }
    }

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

    private static final String SEAT_TAG = "allclear_seat";

    /** SIT FIRST, the wall says. A chair at the supper table can be sat on: not sneaking, and not with a block in hand to put down. */
    private static boolean sit(ServerLevel level, ServerPlayer p, int[] l, net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (l[1] != Porchlight.DECK2 + 1 || l[2] != -17 && l[2] != -14 || l[0] != 38 && l[0] != 42 && l[0] != 46) return false;
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || p.isShiftKeyDown() || p.isPassenger() || p.getMainHandItem().getItem() instanceof net.minecraft.world.item.BlockItem) return false;
        BlockPos at = event.getPos();
        if (!(level.getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.StairBlock)) return false;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, new net.minecraft.world.phys.AABB(at), s -> s.getTags().contains(SEAT_TAG)).isEmpty()) return true;   // taken
        var seat = new net.minecraft.world.entity.decoration.ArmorStand(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
        CompoundTag marker = new CompoundTag();
        seat.saveWithoutId(marker);
        marker.putBoolean("Marker", true);
        marker.putBoolean("Invisible", true);
        marker.putBoolean("NoGravity", true);
        marker.putBoolean("Invulnerable", true);
        seat.load(marker);
        seat.addTag(SEAT_TAG);
        float yaw = l[2] == -17 ? 0F : 180F;
        seat.setYRot(yaw);
        level.addFreshEntity(seat);
        p.setYRot(yaw);
        p.startRiding(seat, true);
        Thoughts.think(p, "porchlight_sit");
        return true;
    }

    /** A chair nobody is in any more is only a chair. */
    private static void clearSeats(ServerLevel level, Data d) {
        var box = new net.minecraft.world.phys.AABB(d.origin.offset(42, Porchlight.DECK2 + 1, -15)).inflate(8, 3, 6);
        for (var seat : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, box, s -> s.getTags().contains(SEAT_TAG) && !s.isVehicle())) seat.discard();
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

    /** The first time, the bunk has a visor waiting: straight into the helmet you are wearing, or into your hands. */
    private static void visor(ServerPlayer p) {
        if (com.tmac2k.allclear.item.DomeglassVisorItem.fitWorn(p)) return;
        ItemStack visor = new ItemStack(com.tmac2k.allclear.registry.ModItems.DOMEGLASS_VISOR.get());
        if (!p.getInventory().add(visor)) p.drop(visor, false);
    }

    /** A bunk is a bunk: use one and you wake there. */
    private static void onUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (!(p.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        int[] l = local(d, event.getPos());
        if (d.ground != null && d.ground.getY() <= level.getMinBuildHeight()) {
            d.berths.remove(d.dest);
            d.ground = null;                                                       // a berth saved at the bottom of the world: pick again
            d.setDirty();
        }
        String pod = podButton(d, event.getPos());
        if (pod != null) {
            // The lighter's button at the ground end.
            Long before = CLICKED.get(p.getUUID());
            if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && (before == null || level.getGameTime() - before >= 20)) {
                CLICKED.put(p.getUUID(), level.getGameTime());
                if (!pod.equals(d.dest)) {
                    // Called to another of its pads: it leaves the one it is on, or changes where it was bound.
                    if (d.lighterStart != 0 || d.lighterArrive != 0) return;
                    d.lighterAt = 0;
                    steer(level, d, pod, d.berths.get(pod));
                }
                lighter(level, p, d, 1);
            }
            return;
        }
        if (!inBox(l, Porchlight.X0, 0, Porchlight.Z0, Porchlight.X1, Porchlight.TOP, Porchlight.Z1)) return;
        if (sit(level, p, l, event)) return;
        int zone = Porchlight.lightZone(l[0], l[1], l[2]);
        if (zone >= 60 && Porchlight.ours(zone, l[1], level.getBlockState(event.getPos()))) {
            // A locked door, tried by hand: it says what opens it.
            if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && !p.isShiftKeyDown())
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.porchlight_locked_" + (zone - 60)), true);
            return;
        }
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
        if (Story.award(p, "porchlight_bunk")) visor(p);
        else com.tmac2k.allclear.item.DomeglassVisorItem.fitWorn(p);   // a new helmet since: the bunk sees to that one too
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
                || l[0] == Porchlight.BUNK_X0 - 2 && l[1] == Porchlight.DECK2 + 2 && l[2] == Porchlight.Z1 - 1
                || l[0] == Porchlight.LIGHTER_X + 2 && l[1] == Porchlight.DECK1 + 2 && l[2] == Porchlight.LIGHTER_Z + 3
                || l[0] == Porchlight.LIGHTER_X + 3 && l[1] == Porchlight.DECK1 + 2 && l[2] == Porchlight.LIGHTER_Z - 1
                || l[0] == Porchlight.LIGHTER_X + 1 && l[1] == Porchlight.DECK1 + 2 && l[2] == Porchlight.LIGHTER_Z - 1
                || l[0] == Porchlight.LIGHTER_X + 2 && (l[1] == Porchlight.DECK1 + 1 || l[1] == Porchlight.DECK1 + 2) && l[2] == Porchlight.LIGHTER_Z;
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
        if (l[1] == Porchlight.DECK1 + 2 && (l[0] == Porchlight.LIGHTER_X + 2 && l[2] == Porchlight.LIGHTER_Z + 3 || l[0] == Porchlight.LIGHTER_X + 3 && l[2] == Porchlight.LIGHTER_Z - 1)) {
            lighter(level, p, d, 0);
            return true;
        }
        if (l[1] == Porchlight.DECK1 + 2 && l[0] == Porchlight.LIGHTER_X + 1 && l[2] == Porchlight.LIGHTER_Z - 1) {
            nextDestination(level, p, d);
            return true;
        }
        if (l[0] == Porchlight.LIGHTER_X + 2 && l[2] == Porchlight.LIGHTER_Z) return false;   // the pod's door: not a control, only kept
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

    // ---------------------------------------------------------------- slice B: decks, lamps, the lighter

    /** The five mission objectives, as the story awards them. Each one opens a deck. */
    static final String[] OBJECTIVES = {"mission_confirm", "base_mining", "base_power", "relay_online", "mission_landing"};
    public static final String LAMP = "porchlight_lamp", LIGHTER = "porchlight_lighter";
    static final int LIGHT_DELAY = 25;

    /** Where a section's seal stands across the spine. */
    private static int sealX(int s) {
        return s == 1 ? Porchlight.BAYS[3] : s <= 3 ? Porchlight.BAYS[2] : Porchlight.BAYS[1];
    }

    private static boolean onDeck(int s, int y) {
        boolean d1 = y > Porchlight.DECK1 && y <= Porchlight.DECK1 + 5, d2 = y > Porchlight.DECK2 && y <= Porchlight.DECK2 + 5;
        return s == 1 ? d1 || d2 : s == 2 || s == 5 ? d1 : d2;
    }

    /**
     * The ship was loaded for the mission. Aboard, a suit that has met an objective is told its deck is ready; the
     * deck opens when they walk up to its seal, so it opens in front of them. The first opens as they come along the spine to
     * the bunks, a good way short of it.
     */
    private static void decks(ServerLevel level, ServerPlayer p, Data d, int[] l) {
        for (int s = 1; s <= OBJECTIVES.length; s++) {
            int bit = 1 << (s - 1);
            if ((d.decks & bit) != 0 || !Story.has(p, OBJECTIVES[s - 1])) continue;
            // Each deck is reached through the one before it: 2 and 3 through 1, 4 through 3, 5 through 2.
            int before = s == 1 ? 0 : s <= 3 ? 1 : s == 4 ? 3 : 2;
            if (before != 0 && (d.decks >> (before - 1) & 1) == 0) continue;
            if ((d.ready & bit) == 0) {
                d.ready |= bit;
                d.setDirty();
                for (ServerPlayer each : level.players()) if (inside(each)) Thoughts.say(each, "porchlight_ready_" + s, VOICE);
            }
            int x = sealX(s);
            if (l[2] >= -3 && l[2] <= 2 && l[0] > x && l[0] <= x + (s == 1 ? 44 : 20) && onDeck(s, l[1])) {
                openDeck(level, d, s, l[1] > Porchlight.DECK2 ? Porchlight.DECK2 : Porchlight.DECK1);
                return;
            }
        }
    }

    public static void openDeck(ServerLevel level, Data d, int s) {
        openDeck(level, d, s, s == 2 || s == 5 ? Porchlight.DECK1 : Porchlight.DECK2);
    }

    /** Which section a sign cell beside a sealed spine door speaks for, or 0. */
    private static int label(int[] l) {
        if (l[2] != 1) return 0;
        for (int s = 1; s <= OBJECTIVES.length; s++)
            if (l[0] == sealX(s) + 1 && (l[1] == Porchlight.DECK1 + 2 || l[1] == Porchlight.DECK2 + 2) && onDeck(s, l[1])) return s;
        return 0;
    }

    /** A locked door says what opens it, on a sign beside it; the sign goes when the door does. Only into an empty cell. */
    static void labels(ServerLevel level, Data d) {
        for (int s = 1; s <= OBJECTIVES.length; s++)
            for (int floor : new int[]{Porchlight.DECK1, Porchlight.DECK2}) {
                if (!onDeck(s, floor + 1)) continue;
                BlockPos at = d.origin.offset(sealX(s) + 1, floor + 2, 1);
                if (!level.isLoaded(at) || !level.isLoaded(at.west()) || !d.applied.containsKey(ChunkPos.asLong(at))) continue;
                BlockState have = level.getBlockState(at);
                boolean locked = (d.decks >> (s - 1) & 1) == 0;
                if (!locked && have.is(Blocks.OAK_WALL_SIGN)) level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                if (!locked || !have.isAir() || level.getBlockState(at.west()).isAir()) continue;
                level.setBlock(at, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.WallSignBlock.FACING, net.minecraft.core.Direction.EAST), 3);
                if (level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign) {
                    var text = new net.minecraft.world.level.block.entity.SignText().setHasGlowingText(true).setColor(net.minecraft.world.item.DyeColor.ORANGE);
                    for (int i = 0; i < 4; i++) text = text.setMessage(i, net.minecraft.network.chat.Component.literal(LOCKED[s - 1][i]));
                    sign.setText(text, true);
                    sign.setWaxed(true);
                }
            }
    }

    private static final String[][] LOCKED = {
        {"LOCKED", "OPENS AFTER", "YOUR FIRST", "REPORT"},
        {"LOCKED", "OPENS WITH", "A BASE: DRILL", "AND STORAGE"},
        {"LOCKED", "OPENS WITH", "A BASE: SMELT", "AND POWER"},
        {"LOCKED", "OPENS WHEN", "YOUR RELAY", "WORKS"},
        {"LOCKED", "OPENS WITH", "THREE LANDING", "SITES MARKED"},
    };

    /** The seals go first, with a thud and a breath of air; the lights follow a second later ({@link #deckLights}). */
    private static void openDeck(ServerLevel level, Data d, int s, int floor) {
        d.decks |= 1 << (s - 1);
        d.ready |= 1 << (s - 1);
        d.setDirty();
        int x = sealX(s);
        sound(level, d, x, floor + 2, 0, net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN, 4F, 0.5F);
        sound(level, d, x, floor + 2, 0, net.minecraft.sounds.SoundEvents.ANVIL_LAND, 0.6F, 0.5F);
        BlockPos at = d.origin.offset(x, floor + 2, 0);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 0.5, at.getZ(), 24, 0.3, 0.8, 0.8, 0.02);
        for (ServerPlayer each : level.players()) if (inside(each)) Thoughts.say(each, "porchlight_deck_" + s, VOICE);
    }

    /** An open deck's lights come on a moment after its doors, with the breaker's clunk. */
    private static void deckLights(ServerLevel level, Data d, long now) {
        if ((d.decks & ~d.deckLit) == 0) return;
        for (int s = 1; s <= OBJECTIVES.length; s++) {
            int bit = 1 << (s - 1);
            if ((d.decks & bit) == 0 || (d.deckLit & bit) != 0) continue;
            if (d.litAt[s - 1] == 0) d.litAt[s - 1] = now + LIGHT_DELAY;
            else if (now >= d.litAt[s - 1]) {
                d.litAt[s - 1] = 0;
                d.deckLit |= bit;
                d.setDirty();
                sound(level, d, sealX(s) - 12, (s == 2 || s == 5 ? Porchlight.DECK1 : Porchlight.DECK2) + 4, 0, net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN, 3F, 0.5F);
                sound(level, d, sealX(s) - 12, (s == 2 || s == 5 ? Porchlight.DECK1 : Porchlight.DECK2) + 4, 0, net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, 2F, 0.7F);
            }
        }
    }

    /** Six lamps. A freed crew member who comes aboard lights their own: on the board and by their bunk. */
    private static void crewAboard(ServerLevel level, Data d) {
        var box = new net.minecraft.world.phys.AABB(d.origin.getX() + Porchlight.X0, d.origin.getY(), d.origin.getZ() + Porchlight.Z0,
                d.origin.getX() + Porchlight.INNER_X, d.origin.getY() + Porchlight.TOP, d.origin.getZ() + Porchlight.Z1 + 1);
        for (var crew : level.getEntitiesOfClass(com.tmac2k.allclear.entity.CrewEntity.class, box)) {
            int v = crew.getVariant();
            if (crew.getCrewState() == com.tmac2k.allclear.entity.CrewEntity.State.CAPTIVE || v < 1 || v >= Porchlight.BUNKS.length) continue;
            int[] l = local(d, crew.blockPosition());
            if ((d.lamps >> v & 1) != 0 || !section(l) || l[0] >= Porchlight.INNER_X) continue;
            d.lamps |= 1 << v;
            d.setDirty();
            sound(level, d, l[0], l[1], l[2], net.minecraft.sounds.SoundEvents.LEVER_CLICK, 1F, 1.6F);
            int crewLit = Integer.bitCount(d.lamps >> 1 & 31);
            int outstanding = Porchlight.BUNKS.length - (d.signed ? 1 : 0) - crewLit;
            String name = Porchlight.BUNKS[v];
            for (ServerPlayer each : level.players()) {
                if (!inside(each)) continue;
                Story.award(each, LAMP);
                Thoughts.speak(each, "porchlight_crew", VOICE, name.charAt(0) + name.substring(1).toLowerCase(java.util.Locale.ROOT), COUNT[Math.max(0, outstanding)]);
                Thoughts.say(each, "porchlight_crew_says_" + v, Thoughts.CREW_BASE + v);
                if (d.signed && crewLit == 5) Thoughts.say(each, "porchlight_all_six", VOICE);
            }
        }
    }

    /** A trip: the door shuts, three seconds on the berth, the move under one second of dark, then five more of descent before it opens. */
    static final int MOVE_TICKS = 60, TRIP_TICKS = 160, CALL_TICKS = 200;

    /** The lighter's pad at one end: the corner of its five by five. Null for the ground before it has ever been down. */
    @Nullable
    private static BlockPos berth(Data d, int end) {
        return end == 0 ? d.origin.offset(Porchlight.LIGHTER_X, Porchlight.DECK1, Porchlight.LIGHTER_Z) : d.ground;
    }

    private static boolean inPod(@Nullable BlockPos berth, Entity e) {
        if (berth == null) return false;
        BlockPos at = e.blockPosition();
        int dx = at.getX() - berth.getX(), dy = at.getY() - berth.getY(), dz = at.getZ() - berth.getZ();
        return dx >= 1 && dx <= 3 && dz >= 1 && dz <= 3 && dy >= 1 && dy <= 3;
    }

    /** The ground pod and the button outside its door. */
    private static boolean inGroundPod(Data d, BlockPos pos) {
        for (BlockPos g : d.berths.values()) {
            int dx = pos.getX() - g.getX(), dy = pos.getY() - g.getY(), dz = pos.getZ() - g.getZ();
            if (dx >= 0 && dx <= 4 && dz >= 0 && dz <= 4 && dy >= 0 && dy <= 4 || dx == 3 && dy == 2 && dz == -1) return true;
        }
        return false;
    }

    /** Which ground pod's button this is (inside or outside its door), or null. */
    @Nullable
    private static String podButton(Data d, BlockPos pos) {
        for (var e : d.berths.entrySet())
            if (pos.equals(e.getValue().offset(2, 2, 3)) || pos.equals(e.getValue().offset(3, 2, -1))) return e.getKey();
        return null;
    }

    /** The lighter's first stop, by the lander; the rest are the pads the Pilgrim has brought back up. */
    static final String WRECK = "THE WRECK";

    /** Where it can be sent: the wreck, then every pad with its lamps on. A pod stands in the middle of its pad, floor level with it. */
    public static java.util.Map<String, BlockPos> destinations(ServerLevel level, Data d) {
        java.util.Map<String, BlockPos> out = new java.util.LinkedHashMap<>();
        out.put(WRECK, d.berths.get(WRECK));
        com.tmac2k.allclear.world.Net.pads(level).forEach((name, pad) -> out.put(name, pad.offset(-2, -1, -2)));
        BlockPos dish = com.tmac2k.allclear.story.Horizon.pad(level);
        if (dish != null) out.put("HORIZON-01", dish.offset(-2, -1, -2));
        return out;
    }

    /** The plate by the lighter's door on the hangar deck: use it and the lighter is bound for the next pad. */
    private static void nextDestination(ServerLevel level, ServerPlayer p, Data d) {
        if (d.lighterAt != 0 || d.lighterStart != 0 || d.lighterArrive != 0) {
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.lighter_away"), true);
            return;
        }
        var all = destinations(level, d);
        if (all.size() < 2) {
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.lighter_one"), true);
            return;
        }
        java.util.List<String> names = new java.util.ArrayList<>(all.keySet());
        String next = names.get((names.indexOf(d.dest) + 1) % names.size());
        steer(level, d, next, all.get(next));
        level.playSound(null, d.origin.offset(Porchlight.LIGHTER_X + 1, Porchlight.DECK1 + 2, Porchlight.LIGHTER_Z - 1), net.minecraft.sounds.SoundEvents.LEVER_CLICK, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.2F);
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.lighter_to", next), true);
    }

    /** Binds the lighter for a pad. {@code at} may be null for the wreck, whose place is picked on the first trip. */
    public static void steer(ServerLevel level, Data d, String name, @Nullable BlockPos at) {
        d.dest = name;
        d.ground = at == null ? null : at.immutable();
        d.setDirty();
        plate(level, d);
    }

    /** The plate says where the lighter is bound. */
    private static void plate(ServerLevel level, Data d) {
        BlockPos at = d.origin.offset(Porchlight.LIGHTER_X + 1, Porchlight.DECK1 + 2, Porchlight.LIGHTER_Z - 1);
        if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)) return;
        boolean choice = destinations(level, d).size() > 1;
        String[] lines = {"LIGHTER TO:", d.dest, choice ? "USE TO CHANGE" : "DOOR SHUT:", choice ? "BUTTON CALLS" : "PRESS TO CALL"};
        var text = sign.getFrontText();
        boolean same = true;
        for (int i = 0; i < 4; i++) {
            same &= text.getMessage(i, false).getString().equals(lines[i]);
            text = text.setMessage(i, net.minecraft.network.chat.Component.literal(lines[i]));
        }
        if (same) return;
        sign.setText(text, true);
        level.sendBlockUpdated(at, sign.getBlockState(), sign.getBlockState(), 3);
    }

    /**
     * The lighter's buttons: one inside, one outside by the door, at either end. Where it is berthed it shuts its
     * door and goes, with whoever is in it. Where it isn't, it is called and comes in ten seconds. The first trip
     * down picks its place by the wreck; from then on it waits wherever it was left.
     */
    public static void lighter(ServerLevel level, ServerPlayer p, Data d, int end) {
        long now = level.getGameTime();
        if (d.lighterStart != 0 || d.lighterArrive != 0) return;
        BlockPos here = berth(d, end);
        if (d.lighterAt != end) {
            d.lighterArrive = now + CALL_TICKS;
            d.lighterCall = end;
            Thoughts.speak(p, "porchlight_lighter_called", VOICE);
            if (here != null) level.playSound(null, here.offset(2, 2, 2), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), net.minecraft.sounds.SoundSource.BLOCKS, 1F, 0.6F);
            return;
        }
        if (end == 0) {
            boolean first = d.ground == null || !d.berths.containsKey(d.dest);
            if (first && !d.dest.equals(WRECK) && !clear(level, d.ground)) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.lighter_blocked", d.dest), true);
                return;
            }
            if (d.ground == null) d.ground = groundSite(level);
            if (d.ground == null) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.lighter_no_ground"), true);
                return;
            }
            if (first) {
                level.getChunk(d.ground);
                d.berths.put(d.dest, d.ground);
                d.setDirty();
            }
            buildPod(level, d, first);
        }
        d.lighterStart = now;
        d.lighterFrom = end;
        d.lighterMoved = false;
        // Anyone standing in the doorway is put outside it.
        for (ServerPlayer each : level.players()) {
            BlockPos at = each.blockPosition();
            if (at.getX() == here.getX() + 2 && at.getZ() == here.getZ() && at.getY() >= here.getY() && at.getY() <= here.getY() + 2)
                each.teleportTo(here.getX() + 2.5, here.getY() + 1, here.getZ() - 0.5);
        }
        podDoor(level, here, false);
        podPorts(level, here, true);
        BlockPos other = berth(d, 1 - end);
        if (other != null && level.isLoaded(other)) podPorts(level, other, true);
        level.playSound(null, here.offset(2, 2, 2), net.minecraft.sounds.SoundEvents.PISTON_CONTRACT, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 0.5F);
        level.playSound(null, here.offset(2, 2, 2), net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 0.5F);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, here.getX() + 2.5, here.getY() + 0.6, here.getZ() + 2.5, 30, 1.6, 0.1, 1.6, 0.02);
        int riders = 0;
        for (ServerPlayer each : level.players()) if (inPod(here, each)) riders++;
        for (ServerPlayer each : level.players()) {
            if (inPod(here, each)) Thoughts.speak(each, end == 0 ? "porchlight_lighter_down" : "porchlight_lighter_up", VOICE);
            else if (each.blockPosition().closerThan(here, 32)) Thoughts.speak(each, "porchlight_lighter_left", VOICE, COUNT[Math.min(riders, COUNT.length - 1)]);
        }
    }

    private static void lighterTick(ServerLevel level, Data d, long now) {
        if (d.lighterStart != 0) {
            long t = now - d.lighterStart;
            int to = 1 - d.lighterFrom;
            BlockPos from = berth(d, d.lighterFrom), dest = berth(d, to);
            if (from == null || dest == null) {
                d.lighterStart = 0;
                return;
            }
            if (!d.lighterMoved && t == MOVE_TICKS - 10)
                for (ServerPlayer each : level.players())
                    if (inPod(from, each)) each.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 40, 0, false, false));
            if (!d.lighterMoved && t >= MOVE_TICKS) {
                d.lighterMoved = true;
                d.lighterAt = to;
                d.setDirty();
                level.getChunk(dest);
                podDoor(level, dest, false);
                podPorts(level, dest, true);
                double x = dest.getX() + 2.5, y = dest.getY() + 1, z = dest.getZ() + 2.5;
                // Crew who are following ride too: they were told to stay close.
                var near = new net.minecraft.world.phys.AABB(from).inflate(8, 4, 8).move(2, 2, 2);
                for (var crew : level.getEntitiesOfClass(com.tmac2k.allclear.entity.CrewEntity.class, near))
                    if (crew.getCrewState() == com.tmac2k.allclear.entity.CrewEntity.State.FOLLOWING || inPod(from, crew)) crew.teleportTo(x, y, z);
                for (ServerPlayer each : java.util.List.copyOf(level.players())) {
                    if (!inPod(from, each)) continue;
                    each.stopRiding();
                    each.teleportTo(level, x, y, z, 180F, 0F);
                    each.fallDistance = 0;
                    Story.award(each, LIGHTER);
                    level.playSound(null, dest.offset(2, 2, 2), net.minecraft.sounds.SoundEvents.ELYTRA_FLYING, net.minecraft.sounds.SoundSource.BLOCKS, 0.3F, 0.8F);
                }
            }
            BlockPos cur = d.lighterMoved ? dest : from;
            if (t == 20 && level.isLoaded(cur)) level.playSound(null, cur.offset(2, 2, 2), net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 0.5F);
            if (t % 4 == 0) {
                int alt = (int) Math.round(from.getY() + (dest.getY() - from.getY()) * Math.min(1.0, t / (double) TRIP_TICKS));
                for (ServerPlayer each : level.players())
                    if (inPod(cur, each)) each.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.lighter_alt", alt), true);
            }
            if (d.lighterMoved && t % 20 == 0 && t < TRIP_TICKS)
                level.playSound(null, cur.offset(2, 2, 2), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 0.6F + (t - MOVE_TICKS) / 100F);
            if (t >= TRIP_TICKS) {
                d.lighterStart = 0;
                d.lighterOpenAt = now + 12;
                level.playSound(null, dest.offset(2, 1, 2), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 0.5F);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, dest.getX() + 2.5, dest.getY() + 0.6, dest.getZ() + 2.5, 40, 2.2, 0.1, 2.2, 0.03);
                for (ServerPlayer each : level.players()) if (inPod(dest, each) && to == 1) Thoughts.think(each, d.dest.equals(WRECK) ? "porchlight_lighter_ground" : "porchlight_lighter_pad");
            }
        }
        if (d.lighterArrive != 0 && now >= d.lighterArrive) {
            d.lighterArrive = 0;
            d.lighterAt = d.lighterCall;
            d.lighterOpenAt = now + 12;
            d.setDirty();
            BlockPos here = berth(d, d.lighterAt);
            if (here != null && level.isLoaded(here)) {
                level.playSound(null, here.offset(2, 1, 2), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 0.5F);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, here.getX() + 2.5, here.getY() + 0.6, here.getZ() + 2.5, 40, 2.2, 0.1, 2.2, 0.03);
            }
        }
        // Each pod's door stands open only while the lighter is in it and at rest; the ground lamp says the same.
        if (now % 5 == 0)
            for (int end = 0; end <= d.berths.size(); end++) {
                boolean ground = end > 0;
                BlockPos b = ground ? java.util.List.copyOf(d.berths.values()).get(end - 1) : berth(d, 0);
                if (b == null || !level.isLoaded(b)) continue;
                boolean current = !ground || b.equals(d.ground), berthed = current && d.lighterAt == (ground ? 1 : 0) && d.lighterStart == 0;
                podDoor(level, b, berthed && now >= d.lighterOpenAt);
                podPorts(level, b, d.lighterStart != 0 && current);
                if (ground) {
                    BlockPos lamp = b.offset(2, 4, 2);
                    BlockState want = berthed ? Porchlight.LIT : Porchlight.UNLIT, have = level.getBlockState(lamp);
                    if (have != want && Porchlight.ours(have)) level.setBlock(lamp, want, 3);
                }
            }
    }

    /** Its two ports are shuttered for the whole trip: nobody sees the hangar stand still while the lighter falls. */
    private static void podPorts(ServerLevel level, BlockPos berth, boolean shut) {
        BlockState glass = Porchlight.lighterShell(0, 2, 2);
        for (int dx = 0; dx <= 4; dx += 4) {
            BlockPos at = berth.offset(dx, 2, 2);
            BlockState have = level.getBlockState(at);
            if (shut && have == glass) level.setBlock(at, Porchlight.SEAL, 3);
            else if (!shut && have == Porchlight.SEAL) level.setBlock(at, glass, 3);
        }
    }

    /** Opens or shuts a pod's doorway: two cells of seal. Leaves alone anything else standing there. */
    private static void podDoor(ServerLevel level, BlockPos berth, boolean open) {
        boolean changed = false;
        for (int dy = 1; dy <= 2; dy++) {
            BlockPos at = berth.offset(2, dy, 0);
            BlockState have = level.getBlockState(at);
            if (open && have == Porchlight.SEAL) changed |= level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            else if (!open && have.isAir()) changed |= level.setBlock(at, Porchlight.SEAL, 3);
        }
        if (changed) level.playSound(null, berth.offset(2, 1, 0), open ? net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN : net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE,
                net.minecraft.sounds.SoundSource.BLOCKS, 1F, 0.8F);
    }

    /** Tests: the ship as a restart would find it. */
    public static Data reload(Data d, HolderLookup.Provider registries) {
        return Data.load(d.save(new CompoundTag(), registries), registries);
    }

    /** Tests and the dev command: put the ground berth here. */
    public static void setGround(ServerLevel level, BlockPos ground) {
        Data d = Data.get(level.getServer());
        d.dest = WRECK;
        d.ground = ground.immutable();
        d.berths.put(WRECK, d.ground);
        d.setDirty();
        buildPod(level, d, true);
    }

    /**
     * Level ground by the wreck. Due south of it first, so the door (which faces north) opens on the lander; then a
     * ring of spots round it, then wider rings. The first that is dry, nearly flat and nobody's, else the first
     * tried that is nobody's, else null: it never comes down on a base somebody has built by the wreck.
     */
    @Nullable
    private static BlockPos groundSite(ServerLevel level) {
        BlockPos crash = Anchors.block(level.getSeed(), Anchors.CRASH_SITE).orElse(level.getSharedSpawnPos());
        BlockPos first = null;
        for (int k = -1; k < 15; k++) {
            double a = k < 0 ? Math.PI / 2 : Math.PI * 2 * k / 5 + 0.4;
            int far = k < 5 ? 56 : k < 10 ? 84 : 112;
            int x = crash.getX() - 2 + (int) Math.round(Math.cos(a) * far), z = crash.getZ() + (int) Math.round(Math.sin(a) * far);
            if (built(level, x, z)) continue;
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int dx = 0; dx <= 4; dx += 2) for (int dz = 0; dz <= 4; dz += 2) {
                level.getChunk(x + dx >> 4, z + dz >> 4);                    // a height read from an unloaded chunk is the bottom of the world
                int h = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
                lo = Math.min(lo, h);
                hi = Math.max(hi, h);
            }
            if (lo <= level.getMinBuildHeight() + 1) continue;
            BlockPos spot = new BlockPos(x, hi - 1, z);
            if (first == null) first = spot;
            if (hi - lo <= 2 && level.getFluidState(new BlockPos(x + 2, hi - 1, z + 2)).isEmpty()) return spot;
        }
        return first;
    }

    /** Whether a pod and its doorstep would stand in the open here: a pad somebody has built on is theirs until they clear it. */
    public static boolean clear(ServerLevel level, BlockPos g) {
        for (int dx = 0; dx <= 4; dx++) for (int dz = -2; dz <= 4; dz++) for (int dy = 1; dy <= 4; dy++) {
            if (dz < 0 && (dx < 1 || dx > 3 || dy > 2)) continue;
            BlockPos at = g.offset(dx, dy, dz);
            level.getChunkAt(at);
            BlockState s = level.getBlockState(at);
            // The doorstep is past the edge of the paving: a bank or a tree there is only the land, and is cleared for it.
            if (dz == -2 && level.getBlockEntity(at) == null && !com.tmac2k.allclear.world.Net.built(s)) continue;
            if (!s.isAir() && !s.canBeReplaced()) return false;
        }
        return true;
    }

    /** Whether leaves that grew hang by this log: a branch, not a beam. */
    private static boolean grown(ServerLevel level, int x, int y, int z) {
        for (BlockPos at : BlockPos.betweenClosed(x - 2, y - 1, z - 2, x + 2, y + 2, z + 2)) {
            BlockState s = level.getBlockState(at);
            if (s.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT) && !s.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)) return true;
        }
        return false;
    }

    /** Whether somebody has put anything down where a pod and its doorstep would stand (chests, beds, machines, or blocks nothing grows). */
    private static boolean built(ServerLevel level, int x, int z) {
        for (int cx = x - 4 >> 4; cx <= x + 8 >> 4; cx++)
            for (int cz = z - 6 >> 4; cz <= z + 8 >> 4; cz++)
                for (BlockPos at : level.getChunk(cx, cz).getBlockEntities().keySet())
                    if (at.getX() >= x - 6 && at.getX() <= x + 10 && at.getZ() >= z - 8 && at.getZ() <= z + 10) return true;
        for (int dx = -1; dx <= 5; dx++) for (int dz = -3; dz <= 5; dz++) {
            level.getChunk(x + dx >> 4, z + dz >> 4);
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz) - 1;
            BlockState s = level.getBlockState(new BlockPos(x + dx, top, z + dz)), under = level.getBlockState(new BlockPos(x + dx, top - 1, z + dz));
            if (com.tmac2k.allclear.world.Net.built(s)) return true;
            // A trunk stands on earth or on more trunk; a log lying down, or over anything else, is somebody's floor or roof.
            if (s.is(net.minecraft.tags.BlockTags.LOGS) && !grown(level, x + dx, top, z + dz) && (s.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS) && s.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS) != net.minecraft.core.Direction.Axis.Y
                    || !under.is(net.minecraft.tags.BlockTags.LOGS) && !under.is(net.minecraft.tags.BlockTags.DIRT))) return true;
            String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
            if (name.startsWith("smooth_") || name.startsWith("polished_") || name.startsWith("stripped_") || name.contains("concrete") || name.contains("bricks") || name.contains("tiles")) return true;
            if (s.is(net.minecraft.tags.BlockTags.PLANKS) || s.is(net.minecraft.tags.BlockTags.SLABS) || s.is(net.minecraft.tags.BlockTags.STAIRS) || s.is(net.minecraft.tags.BlockTags.FENCES)
                    || s.is(net.minecraft.tags.BlockTags.WOOL) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.STONE_BRICKS) || s.is(Blocks.BRICKS) || s.is(Blocks.GLASS) || s.is(Blocks.FARMLAND)) return true;
        }
        return false;
    }

    /** A button that water or anything else has taken off the ship is put back. */
    private static void mendControls(ServerLevel level, Data d) {
        var wall = Blocks.STONE_BUTTON.defaultBlockState().setValue(net.minecraft.world.level.block.ButtonBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL);
        var east = wall.setValue(net.minecraft.world.level.block.ButtonBlock.FACING, net.minecraft.core.Direction.EAST);
        var north = wall.setValue(net.minecraft.world.level.block.ButtonBlock.FACING, net.minecraft.core.Direction.NORTH);
        int[][] at = {{Porchlight.BOARD_X, Porchlight.BOARD_Y - 1, Porchlight.BOARD_Z0, 0}, {Porchlight.ANSWER_X, Porchlight.ANSWER_Y, Porchlight.DECLINE_Z, 0}, {Porchlight.ANSWER_X, Porchlight.ANSWER_Y, Porchlight.ADMIT_Z, 0},
                {Porchlight.LIGHTER_X + 2, Porchlight.DECK1 + 2, Porchlight.LIGHTER_Z + 3, 1}, {Porchlight.LIGHTER_X + 3, Porchlight.DECK1 + 2, Porchlight.LIGHTER_Z - 1, 1}};
        plate(level, d);
        for (int[] c : at) {
            BlockPos pos = d.origin.offset(c[0], c[1], c[2]);
            if (!level.isLoaded(pos) || !d.applied.containsKey(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4))) continue;
            BlockState have = level.getBlockState(pos);
            if (have.isAir() || !have.getFluidState().isEmpty()) level.setBlock(pos, c[3] == 0 ? east : north, 3);
        }
    }

    /**
     * Stands the ground pod up: shell, both buttons, lamp, a footing under it. The first time, its inside and its
     * doorstep are cleared; after that only the shell is mended, so what a player leaves in it stays.
     */
    private static void buildPod(ServerLevel level, Data d, boolean first) {
        BlockPos g = d.ground;
        if (g == null) return;
        BlockState dark = ModBlocks.HULL_PLATE_DARK.get().defaultBlockState();
        BlockState button = Blocks.STONE_BUTTON.defaultBlockState().setValue(net.minecraft.world.level.block.ButtonBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                .setValue(net.minecraft.world.level.block.ButtonBlock.FACING, net.minecraft.core.Direction.NORTH);
        for (int dx = 0; dx <= 4; dx++) for (int dz = 0; dz <= 4; dz++) {
            for (int dy = 0; dy <= 4; dy++) {
                BlockPos at = g.offset(dx, dy, dz);
                BlockState want = Porchlight.lighterShell(dx, dy, dz);
                if (dx == 2 && dy == 4 && dz == 2) want = d.lighterAt == 1 ? Porchlight.LIT : Porchlight.UNLIT;
                if (dx == 2 && dy == 2 && dz == 3) want = button;
                if (want == null) {
                    if (first && !(dx == 2 && dz == 0)) level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    else if (first) level.setBlock(at, Porchlight.SEAL, 3);          // the door: shut until it lands
                    continue;
                }
                BlockState have = level.getBlockState(at);
                if (have.getBlock() != want.getBlock()) level.setBlock(at, want, 3);
            }
            for (int dy = -1; dy >= -8; dy--) {
                BlockPos at = g.offset(dx, dy, dz);
                if (!level.getBlockState(at).canBeReplaced()) break;
                level.setBlock(at, dark, 3);
            }
        }
        if (first) for (int dz = -2; dz <= -1; dz++) for (int dx = 1; dx <= 3; dx++) for (int dy = 1; dy <= 2; dy++) {
            BlockPos at = g.offset(dx, dy, dz);
            if (!level.getBlockState(at).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
        BlockPos call = g.offset(3, 2, -1);
        if (!level.getBlockState(call).is(Blocks.STONE_BUTTON)) level.setBlock(call, button, 3);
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
        Data d = Data.get(level.getServer());
        return hull(level, d, pos) || level.dimension() == Level.OVERWORLD && inGroundPod(d, pos);
    }

    private static boolean hull(ServerLevel level, Data d, BlockPos pos) {
        if (d.origin == null) return false;
        int[] l = local(d, pos);
        if (!inBox(l, Porchlight.MIN_X, 0, Porchlight.MIN_Z, Porchlight.MAX_X, Porchlight.MAX_Y, Porchlight.MAX_Z)) return false;
        BlockState have = level.getBlockState(pos);
        if (isControl(l)) return have.getBlock() instanceof net.minecraft.world.level.block.ButtonBlock || have.getBlock() instanceof net.minecraft.world.level.block.WallSignBlock || Porchlight.ours(have);
        int zone = Porchlight.lightZone(l[0], l[1], l[2]);
        if (zone >= 60) return Porchlight.ours(zone, l[1], have);
        if (label(l) != 0) return have.getBlock() instanceof net.minecraft.world.level.block.WallSignBlock;
        if (zone >= 0) return have == Porchlight.LIT || have == Porchlight.UNLIT;
        var plant = Porchlight.plant(level, l[0], l[1], l[2]);
        if (plant != null) return have.is(plant);                                 // ship's plant: it runs where it stands
        BlockState design = Porchlight.at(l[0], l[1], l[2]);
        if (have == Porchlight.SEAL && l[1] == Porchlight.DECK1 + 2 && l[2] == Porchlight.LIGHTER_Z + 2 && (l[0] == Porchlight.LIGHTER_X || l[0] == Porchlight.LIGHTER_X + 4)) return true;   // its ports, shuttered
        if (have.is(Blocks.BARREL)) return false;                                  // stores: they can be carried off
        return design != null && have.is(design.getBlock());
    }

    /**
     * Whether a player is refused this block: the hull, the doors, the lights and the controls. The ship's machines are
     * theirs to take, but still the ship's own to a blast or a piston; one that fills a cell of the hull itself stays.
     */
    public static boolean keeps(ServerLevel level, BlockPos pos) {
        Data d = Data.get(level.getServer());
        if (level.dimension() != Level.OVERWORLD) return false;
        return hull(level, d, pos) && !machine(level, d, pos) || inGroundPod(d, pos);
    }

    private static boolean machine(ServerLevel level, Data d, BlockPos pos) {
        int[] l = local(d, pos);
        BlockState have = level.getBlockState(pos);
        if (isControl(l) || label(l) != 0 || Porchlight.lightZone(l[0], l[1], l[2]) >= 0 || Porchlight.at(l[0], l[1], l[2]) != null) return false;
        var plant = Porchlight.plant(level, l[0], l[1], l[2]);
        return plant != null && have.is(plant) && com.tmac2k.allclear.world.Fixtures.fromAnotherMod(have);
    }

    /** The hull can't be quarried. The machines, the furniture and what a player builds aboard are theirs to move. */
    private static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (event.getPlayer() != null && event.getPlayer().isCreative() && event.getPlayer().hasPermissions(2)) return;   // operators building
        if (!keeps(level, event.getPos())) return;
        event.setCanceled(true);
        if (event.getPlayer() != null) com.tmac2k.allclear.world.Fixtures.tell(event.getPlayer());
    }

    private static void onDetonate(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        event.getAffectedBlocks().removeIf(pos -> hull(level, d, pos) || inGroundPod(d, pos));
    }

    /** No piston pushes or pulls the hull. */
    private static void onPiston(net.neoforged.neoforge.event.level.PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        Data d = Data.get(level.getServer());
        if (d.origin == null) return;
        if (d.berths.values().stream().anyMatch(g -> event.getPos().closerThan(g, 20))) {
            var near = event.getStructureHelper();
            if (near != null && near.resolve())
                for (BlockPos p : near.getToPush()) if (inGroundPod(d, p)) { event.setCanceled(true); return; }
            if (near != null) for (BlockPos p : near.getToDestroy()) if (inGroundPod(d, p)) { event.setCanceled(true); return; }
            return;
        }
        if (!inBox(local(d, event.getPos()), Porchlight.MIN_X - 16, -16, Porchlight.MIN_Z - 16, Porchlight.MAX_X + 16, Porchlight.MAX_Y + 16, Porchlight.MAX_Z + 16)) return;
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

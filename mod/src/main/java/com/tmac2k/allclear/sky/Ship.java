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
    static final String ABOARD_TAG = "allclear_porchlight_aboard", HAIL_TAG = "allclear_porchlight_hail";
    /** Ship's voice: Marian's orange. It reads a checklist; it has no opinions. */
    static final int VOICE = Thoughts.MARIAN;

    /** Where the ship is, as the client last heard (for the light in the sky). Null until told. */
    @Nullable public static volatile BlockPos clientOrigin;

    public static void register(IEventBus bus) {
        bus.addListener(Ship::onServerTick);
        bus.addListener(Ship::onJoin);
        bus.addListener(Ship::onSpawn);
        bus.addListener(Ship::onLogin);
    }

    // ---------------------------------------------------------------- saved

    public static final class Data extends SavedData {
        static final String NAME = "allclear_porchlight";
        @Nullable BlockPos origin;
        /** Chunks drawn, and the lights variant each was last drawn with. */
        final Long2IntOpenHashMap applied = new Long2IntOpenHashMap();
        int stage, lamps;
        long stageTick;

        public static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), NAME);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.origin = NbtUtils.readBlockPos(tag, "Origin").orElse(null);
            d.stage = tag.getInt("Stage");
            d.lamps = tag.getInt("Lamps");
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
            tag.putLongArray("Chunks", applied.keySet().toLongArray());
            tag.putIntArray("Applied", applied.values().toIntArray());
            return tag;
        }

        @Nullable public BlockPos origin() { return origin; }
        public int stage() { return stage; }
        public int lamps() { return lamps; }
        public int variant() { return Porchlight.variant(stage, lamps); }
    }

    // ---------------------------------------------------------------- where

    /** Puts the ship at {@code origin} (its keel, amidships). Tests and the dev command; a world finds its own. */
    public static void place(ServerLevel level, BlockPos origin) {
        Data d = Data.get(level.getServer());
        d.origin = origin.immutable();
        d.applied.clear();
        d.stage = 0;
        d.lamps = 0;
        d.setDirty();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) StoryNetwork.sendSky(p, d.origin);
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
        if (t % 10 == 0) draw(level, d);
        wake(level, d);
        boolean inner = false, outer = false;
        for (ServerPlayer p : level.players()) {
            int[] l = local(d, p.blockPosition());
            if (!inBox(l, Porchlight.MIN_X - 128, -64, Porchlight.MIN_Z - 128, Porchlight.MAX_X + 128, Porchlight.MAX_Y + 64, Porchlight.MAX_Z + 128)) {
                ground(level, p, d);
                continue;
            }
            Thoughts.think(p, "porchlight_seen");
            boolean known = recognised(level, p);
            if (inBox(l, Porchlight.OUTER_X + 1, Porchlight.DECK1, -4, Porchlight.OUTER_X + 6, Porchlight.DECK1 + 5, 3)) {
                if (known) outer = true;
                else hail(level, p);
            }
            if (inBox(l, Porchlight.INNER_X + 4, Porchlight.DECK1, Porchlight.LOCK_Z0, Porchlight.OUTER_X - 1, Porchlight.DECK1 + 6, Porchlight.LOCK_Z1)) outer |= known;
            if (inBox(l, Porchlight.INNER_X + 1, Porchlight.DECK1, Porchlight.LOCK_Z0, Porchlight.INNER_X + 3, Porchlight.DECK1 + 6, Porchlight.LOCK_Z1)) inner |= known;
            if (inBox(l, Porchlight.INNER_X - 6, Porchlight.DECK1, -4, Porchlight.INNER_X - 1, Porchlight.DECK1 + 5, 3)) inner = true;   // nobody is ever shut in
            if (known && inBox(l, Porchlight.HANGAR_X, Porchlight.DECK1, Porchlight.Z0, Porchlight.X1, Porchlight.TOP, Porchlight.Z1)) arrive(level, p, d);
            if (aboard(d, p.blockPosition())) rooms(level, p, d, l);
        }
        hatch(level, d, Porchlight.OUTER_X, outer);
        hatch(level, d, Porchlight.INNER_X, inner);
    }

    /** Draws loaded chunks that haven't been drawn, a few a pass, then brings every drawn chunk's lights up to date. */
    static void draw(ServerLevel level, Data d) {
        BlockPos o = d.origin;
        int variant = d.variant(), full = 0;
        for (int cx = (o.getX() + Porchlight.MIN_X) >> 4; cx <= (o.getX() + Porchlight.MAX_X) >> 4; cx++)
            for (int cz = (o.getZ() + Porchlight.MIN_Z) >> 4; cz <= (o.getZ() + Porchlight.MAX_Z) >> 4; cz++) {
                long key = ChunkPos.asLong(cx, cz);
                boolean drawn = d.applied.containsKey(key);
                if (drawn && d.applied.get(key) == variant) continue;
                if (level.getChunkSource().getChunkNow(cx, cz) == null) continue;
                if (!drawn) {
                    if (full >= FULL_DRAWS_PER_PASS) continue;
                    full++;
                    Builder.buildChunk(level, Porchlight.NAME, o, Rotation.NONE, level.getSeed(), variant, cx, cz);
                } else {
                    Builder.buildChunk(level, Porchlight.NAME, o, Rotation.NONE, level.getSeed(), variant | Porchlight.LIGHTS_ONLY, cx, cz);
                }
                d.applied.put(key, variant);
                d.setDirty();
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

    /** Once begun, the wake runs a stage a second: the hangar from the mouth inward, the lock, the corridors, the rooms, your lamp. */
    private static void wake(ServerLevel level, Data d) {
        if (d.stage <= 0 || d.stage >= Porchlight.AWAKE) return;
        long now = level.getGameTime();
        if (now - d.stageTick < 20) return;
        d.stage++;
        d.stageTick = now;
        d.setDirty();
    }

    private static void arrive(ServerLevel level, ServerPlayer p, Data d) {
        if (d.stage == 0) {
            d.stage = 1;
            d.stageTick = level.getGameTime();
            d.setDirty();
        }
        if (p.getPersistentData().getBoolean(ABOARD_TAG)) return;
        p.getPersistentData().putBoolean(ABOARD_TAG, true);
        Thoughts.say(p, "porchlight_welcome", VOICE);
        Thoughts.say(p, "porchlight_holding", VOICE);
        Story.award(p, "porchlight_aboard");
    }

    /** A suit the ship doesn't know: it says so, now and then, and stays shut. */
    private static void hail(ServerLevel level, ServerPlayer p) {
        long now = level.getGameTime();
        if (now - p.getPersistentData().getLong(HAIL_TAG) < 600) return;
        p.getPersistentData().putLong(HAIL_TAG, now);
        Thoughts.speak(p, "porchlight_unknown", VOICE);
        Thoughts.think(p, "porchlight_locked");
    }

    private static void rooms(ServerLevel level, ServerPlayer p, Data d, int[] l) {
        if (d.stage < Porchlight.AWAKE) return;
        boolean deck2 = l[1] > Porchlight.DECK2 && l[1] < Porchlight.TOP;
        if (deck2 && l[0] > 8 && l[0] < 56 && l[2] < -4) Thoughts.say(p, "porchlight_supper", VOICE);
        if (deck2 && l[0] > 8 && l[0] < 56 && l[2] > 3) Thoughts.think(p, "porchlight_bunks");
        if (deck2 && l[0] > Porchlight.INNER_X && l[0] < Porchlight.OUTER_X)
            Thoughts.say(p, "porchlight_requests", VOICE, String.valueOf(Math.max(1, level.getDayTime() / 24000L)));
        if (AllClearState.get(level).getChapter() >= 3 && p.tickCount % 200 < 5) Thoughts.think(p, "porchlight_quiet");
    }

    /** Back on the ground, once STEWARD has a voice, it mentions the ship it has never been inside. */
    private static void ground(ServerLevel level, ServerPlayer p, Data d) {
        if (p.getY() > 200 || !p.getPersistentData().getBoolean(ABOARD_TAG) || p.tickCount % 100 >= 5) return;
        if (AllClearState.get(level).getChapter() >= 3) Thoughts.say(p, "steward_porchlight", Thoughts.STEWARD);
    }

    /** The ship answers a suit with a working Short-Range Radio: the end of Wake. Before that it stays shut. */
    public static boolean recognised(ServerLevel level, ServerPlayer p) {
        return p.getPersistentData().getBoolean(ABOARD_TAG) || AllClearState.get(level).getChapter() >= 2
                || Story.has(p, "radio_called") || p.getInventory().contains(new ItemStack(ModBlocks.RADIO.get()));
    }

    /** Opens or shuts one hatch. A cell a player has put something else in is left alone. */
    private static void hatch(ServerLevel level, Data d, int x, boolean open) {
        BlockState want = open ? Blocks.AIR.defaultBlockState() : Porchlight.HATCH;
        for (int z = Porchlight.HATCH_Z0; z <= Porchlight.HATCH_Z1; z++)
            for (int y = Porchlight.HATCH_Y0; y <= Porchlight.HATCH_Y1; y++) {
                BlockPos at = d.origin.offset(x, y, z);
                if (!level.isLoaded(at)) return;
                BlockState now = level.getBlockState(at);
                if (now == want || !(now.isAir() || now == Porchlight.HATCH)) continue;
                level.setBlock(at, want, 3);
            }
    }

    // ---------------------------------------------------------------- aboard

    private static int[] local(Data d, BlockPos p) {
        return new int[]{p.getX() - d.origin.getX(), p.getY() - d.origin.getY(), p.getZ() - d.origin.getZ()};
    }

    private static boolean inBox(int[] l, int x0, int y0, int z0, int x1, int y1, int z1) {
        return l[0] >= x0 && l[0] <= x1 && l[1] >= y0 && l[1] <= y1 && l[2] >= z0 && l[2] <= z1;
    }

    private static boolean aboard(Data d, BlockPos p) {
        return d.origin != null && inBox(local(d, p), Porchlight.X0, 0, Porchlight.Z0, Porchlight.X1, Porchlight.TOP, Porchlight.Z1);
    }

    /** Inside the hull. STEWARD has no authority here, so its voice waits at the airlock. */
    public static boolean aboard(Entity e) {
        if (!(e.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return false;
        return aboard(Data.get(level.getServer()), e.blockPosition());
    }

    /** In or over the ship's footprint, from just under the keel up. */
    private static boolean onShip(Data d, double x, double y, double z) {
        if (d.origin == null) return false;
        int[] l = {(int) Math.floor(x) - d.origin.getX(), (int) Math.floor(y) - d.origin.getY(), (int) Math.floor(z) - d.origin.getZ()};
        return inBox(l, Porchlight.MIN_X - 4, -8, Porchlight.MIN_Z - 4, Porchlight.MAX_X + 4, 400, Porchlight.MAX_Z + 4);
    }

    /** No mobs, ever: nothing hostile joins the world on the ship, however it was made. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (!(event.getEntity() instanceof Enemy)) return;
        Entity e = event.getEntity();
        if (onShip(Data.get(level.getServer()), e.getX(), e.getY(), e.getZ())) event.setCanceled(true);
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
        if (lx >= Porchlight.MIN_X && lx <= Porchlight.MAX_X && lz >= Porchlight.MIN_Z && lz <= Porchlight.MAX_Z) {
            event.setSpawnCancelled(true);
            event.setCanceled(true);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Data d = Data.get(p.server);
        if (d.origin != null) StoryNetwork.sendSky(p, d.origin);
    }
}

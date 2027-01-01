package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.world.AllClearState;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Machines make noise (proposal B4). From chapter 3, once a minute per overworld player (at most one scan a server tick),
 * the running machines in the loaded chunks round them add to that player's heat ({@link Noise}), so a loud factory
 * brings the night's pack as surely as a loud day of digging. The pack then goes for the loudest machine, not the player.
 * Cradlium baffles round a machine muffle it. A chunk counts once a minute whoever's near it (one base, one count).
 * <p>
 * Which block entities count, and how "running" is read, is the {@link #RULES} table: by block-entity type id, first
 * match wins. No compile dependency on any machine mod: Create's speed is read through one cached method handle.
 */
public final class MachineNoise {
    private MachineNoise() {}

    /** Ticks between one player's scans; chunks round the player scanned; block entities read at most. */
    public static final int PERIOD = 1200, RADIUS = 4, MAX_ENTITIES = 4096;
    /** Heat a scan adds at most. */
    public static final int CAP = 25;
    /** Story data: the loudest machine (pos), today's machine share of the heat. */
    public static final String LOUDEST_KEY = "LoudestMachine", MACHINE_HEAT_KEY = "MachineHeat";

    enum Running { NONE, KINETIC, STATE_ACTIVE, STATE_LIT, ENERGY }

    record Rule(String match, Running running, float weight) {
        boolean matches(String id) {
            if (match.endsWith(":*")) return id.startsWith(match.substring(0, match.length() - 1));
            if (match.contains("*")) {
                String[] parts = match.split("\\*", -1);
                int from = 0;
                for (String part : parts) {
                    int at = id.indexOf(part, from);
                    if (at < 0) return false;
                    from = at + part.length();
                }
                return id.startsWith(parts[0]) && (parts[parts.length - 1].isEmpty() || id.endsWith(parts[parts.length - 1]));
            }
            return id.equals(match);
        }
    }

    /** First match wins. Weight 0 means it never counts. */
    static final List<Rule> RULES = List.of(
            new Rule("ae2:*", Running.NONE, 0), new Rule("refinedstorage:*", Running.NONE, 0),
            new Rule("minecraft:*", Running.NONE, 0), new Rule(AllClear.MODID + ":*", Running.NONE, 0),
            new Rule("create:shaft", Running.KINETIC, 0.1F), new Rule("create:cogwheel", Running.KINETIC, 0.1F),
            new Rule("create:large_cogwheel", Running.KINETIC, 0.1F), new Rule("create:gearbox", Running.KINETIC, 0.1F),
            new Rule("create:encased_*", Running.KINETIC, 0.1F), new Rule("create:belt", Running.KINETIC, 0.1F),
            new Rule("create:mechanical_drill", Running.KINETIC, 2), new Rule("create:mechanical_saw", Running.KINETIC, 2),
            new Rule("create:crushing_wheel_controller", Running.KINETIC, 2), new Rule("create:millstone", Running.KINETIC, 2),
            new Rule("create:mechanical_press", Running.KINETIC, 2), new Rule("create:mechanical_mixer", Running.KINETIC, 2),
            new Rule("create:deployer", Running.KINETIC, 2), new Rule("create:steam_engine", Running.KINETIC, 4),
            new Rule("create:*", Running.KINETIC, 1), new Rule("createaddition:*", Running.KINETIC, 1),
            new Rule("mekanism:digital_miner", Running.STATE_ACTIVE, 8),
            new Rule("mekanism:*", Running.STATE_ACTIVE, 3), new Rule("mekanismgenerators:*", Running.STATE_ACTIVE, 2),
            new Rule("oritech:*drill*", Running.ENERGY, 8), new Rule("oritech:*pump*", Running.ENERGY, 8),
            new Rule("oritech:*", Running.ENERGY, 3),
            new Rule("powah:reactor*", Running.ENERGY, 10), new Rule("powah:*", Running.STATE_LIT, 2),
            new Rule("industrialforegoing:*", Running.ENERGY, 3), new Rule("rftoolsbuilder:builder", Running.ENERGY, 8),
            new Rule("xycraft*:*", Running.ENERGY, 1), new Rule("productivebees:*", Running.ENERGY, 1));

    static final Rule SILENT = new Rule("", Running.NONE, 0);
    private static final Map<BlockEntityType<?>, Rule> RESOLVED = new IdentityHashMap<>();
    /** The last energy read per machine (for the {@code energy} rule): running = it changed since the last scan. */
    private static final Map<Long, Integer> LAST_ENERGY = new HashMap<>();
    private static final Map<UUID, Long> NEXT_SCAN = new HashMap<>();
    /** Chunks counted this minute (chunk key to the game time counted), so one base counts once. */
    private static final Map<Long, Long> COUNTED = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(MachineNoise::onServerTick);
        bus.addListener((ServerStoppedEvent e) -> {
            NEXT_SCAN.clear();
            COUNTED.clear();
            LAST_ENERGY.clear();
        });
    }

    static Rule rule(BlockEntityType<?> type) {
        return RESOLVED.computeIfAbsent(type, t -> {
            var key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(t);
            if (key == null) return SILENT;
            String id = key.toString();
            for (Rule r : RULES) if (r.matches(id)) return r;
            return SILENT;
        });
    }

    /** One player's scan a tick at most: the first whose minute is up. */
    private static void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        ServerLevel level = server.overworld();
        if (AllClearState.get(level).getChapter() < 3) return;
        long now = level.getGameTime();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            long next = NEXT_SCAN.getOrDefault(p.getUUID(), now + (p.getUUID().hashCode() & 0x3FF));
            if (!NEXT_SCAN.containsKey(p.getUUID())) NEXT_SCAN.put(p.getUUID(), next);
            if (now < next) continue;
            NEXT_SCAN.put(p.getUUID(), now + PERIOD);
            scanAndHeat(p, level, now);
            return;
        }
    }

    /** What a scan found: the summed weight, the loudest machine and its weight, the block entities read. */
    public record Scan(float weight, @Nullable BlockPos loudest, float loudestWeight, int read) {
        /** Heat for this scan: {@code min(CAP, round(1.5 sqrt W))}. */
        public int heat() {
            return heatFor(weight);
        }
    }

    public static int heatFor(float weight) {
        return weight <= 0 ? 0 : Math.min(CAP, Math.round(1.5F * (float) Math.sqrt(weight)));
    }

    static void scanAndHeat(ServerPlayer p, ServerLevel level, long now) {
        Scan s = scan(level, p.blockPosition(), now, true);
        int heat = s.heat();
        if (heat <= 0 || s.loudest() == null) return;
        // The heat goes to whoever is nearest the loudest machine.
        ServerPlayer to = p;
        double best = p.distanceToSqr(s.loudest().getCenter());
        for (ServerPlayer o : level.players()) {
            double d = o.distanceToSqr(s.loudest().getCenter());
            if (d < best && !o.isSpectator()) { best = d; to = o; }
        }
        var data = StoryEvents.data(to);
        int before = Noise.heat(to);
        Noise.add(to, heat);
        data.putInt(MACHINE_HEAT_KEY, data.getInt(MACHINE_HEAT_KEY) + heat);
        data.putLong(LOUDEST_KEY, s.loudest().asLong());
        if (before < Noise.heatPack(to.level()) / 2 && Noise.heat(to) >= Noise.heatPack(to.level()) / 2) {
            Thoughts.think(to, "heat_machines");
            Story.award(to, "machine_heat_half");
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE, s.loudest().getX() + 0.5, s.loudest().getY() + 1.2,
                    s.loudest().getZ() + 0.5, 12, 0.6, 0.2, 0.6, 0.01);
        }
    }

    /**
     * Sums the running machines' weight in the loaded chunks within {@link #RADIUS} of {@code at}. With {@code count}
     * set, chunks another player's scan counted this minute are skipped, and these are marked. Public for the tests
     * and {@code /allclear noise scan}.
     */
    public static Scan scan(ServerLevel level, BlockPos at, long now, boolean count) {
        ChunkPos c = new ChunkPos(at);
        float total = 0, loudestW = 0, bestChunkW = -1;
        BlockPos loudest = null;
        int read = 0;
        outer:
        for (int dx = -RADIUS; dx <= RADIUS; dx++)
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int cx = c.x + dx, cz = c.z + dz;
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                long key = ChunkPos.asLong(cx, cz);
                if (count) {
                    Long when = COUNTED.get(key);
                    if (when != null && now - when < PERIOD) continue;
                    COUNTED.put(key, now);
                }
                float chunkW = 0, chunkTop = 0;
                BlockPos chunkLoudest = null;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (++read > MAX_ENTITIES) break outer;
                    float w = weight(level, be);
                    if (w <= 0) continue;
                    chunkW += w;
                    if (w > chunkTop) { chunkTop = w; chunkLoudest = be.getBlockPos(); }
                }
                total += chunkW;
                if (chunkW > bestChunkW && chunkLoudest != null) {
                    bestChunkW = chunkW;
                    loudest = chunkLoudest;
                    loudestW = chunkTop;
                }
            }
        return new Scan(total, loudest, loudestW, Math.min(read, MAX_ENTITIES));
    }

    /** One machine's weight right now: 0 unless it's running; muffled by baffles round it. */
    public static float weight(Level level, BlockEntity be) {
        Rule r = rule(be.getType());
        if (r.weight() <= 0) return 0;
        float w = r.weight();
        switch (r.running()) {
            case NONE -> { return 0; }
            case KINETIC -> {
                float speed = kineticSpeed(be);
                if (speed == 0) return 0;
                w *= Math.min(3F, 1F + Math.abs(speed) / 128F);
            }
            case STATE_ACTIVE -> { if (!flag(be.getBlockState(), "active")) return 0; }
            case STATE_LIT -> { if (!flag(be.getBlockState(), "lit") && !energyChanged(level, be)) return 0; }
            case ENERGY -> { if (!flag(be.getBlockState(), "active") && !energyChanged(level, be)) return 0; }
        }
        return w * muffle(level, be.getBlockPos());
    }


    /** For Jade: "loud", "quiet" or "muffled" (never a number), or null for anything that never counts. No side effects. */
    @Nullable
    public static String label(Level level, BlockEntity be) {
        Rule r = rule(be.getType());
        if (r.weight() <= 0) return null;
        if (muffle(level, be.getBlockPos()) < 1F) return "muffled";
        return r.weight() >= 2 ? "loud" : "quiet";
    }
    /** Baffle faces touching a machine: three or four halve it, five or six quarter it. */
    public static float muffle(Level level, BlockPos pos) {
        int faces = 0;
        for (Direction d : Direction.values())
            if (level.getBlockState(pos.relative(d)).is(com.tmac2k.allclear.registry.ModBlocks.CRADLIUM_BAFFLE.get())) faces++;
        return faces >= 5 ? 0.25F : faces >= 3 ? 0.5F : 1F;
    }

    static boolean flag(BlockState state, String name) {
        for (Property<?> prop : state.getProperties())
            if (prop instanceof BooleanProperty b && b.getName().equals(name)) return state.getValue(b);
        return false;
    }

    static boolean energyChanged(Level level, BlockEntity be) {
        var cap = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, be.getBlockPos(), null);
        if (cap == null) return false;
        int now = cap.getEnergyStored();
        Integer before = LAST_ENERGY.put(be.getBlockPos().asLong(), now);
        return before != null && before != now;   // the first scan of a machine counts nothing
    }

    private static MethodHandle speedHandle;
    private static boolean speedLooked;

    /** Create's {@code KineticBlockEntity.getSpeed()}, without a compile dependency: 0 when it isn't kinetic. */
    static float kineticSpeed(BlockEntity be) {
        if (!speedLooked) {
            speedLooked = true;
            try {
                Class<?> kinetic = Class.forName("com.simibubi.create.content.kinetics.base.KineticBlockEntity");
                speedHandle = MethodHandles.publicLookup().findVirtual(kinetic, "getSpeed", MethodType.methodType(float.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                speedHandle = null;
            }
        }
        if (speedHandle == null) return 0;
        try {
            return (float) speedHandle.invoke(be);
        } catch (Throwable e) {
            return 0;   // not a kinetic block entity
        }
    }

    /** The loudest machine to send tonight's pack to, or null: only when machines made at least half the heat. */
    @Nullable
    public static BlockPos packTarget(ServerPlayer p, ServerLevel level) {
        var data = StoryEvents.data(p);
        if (!data.contains(LOUDEST_KEY)) return null;
        int heat = Noise.heat(p);
        if (heat <= 0 || data.getInt(MACHINE_HEAT_KEY) * 2 < heat) return null;
        BlockPos m = BlockPos.of(data.getLong(LOUDEST_KEY));
        if (!level.isLoaded(m) || m.distSqr(p.blockPosition()) > 128 * 128) return null;
        if (StewardOffer.watched(level, m, StewardOffer.PARTY)) return null;   // D1: never a machine at a watched base
        // CRADLE-01: a machine in the lab is heard at the Ore Hall's front door.
        BlockPos door = CradleDefence.frontDoor(level, m);
        if (door != null) return door;
        return m;
    }

    /** Each morning the machines' share fades with the heat. */
    static void fade(ServerPlayer p) {
        var data = StoryEvents.data(p);
        data.putInt(MACHINE_HEAT_KEY, data.getInt(MACHINE_HEAT_KEY) * 6 / 10);
    }

    /** Lines for {@code /allclear noise scan}: each counted type with its rule and weight. */
    public static List<String> describe(ServerLevel level, BlockPos at) {
        Map<String, float[]> byType = new java.util.TreeMap<>();
        ChunkPos c = new ChunkPos(at);
        Set<Long> seen = new HashSet<>();
        for (int dx = -RADIUS; dx <= RADIUS; dx++)
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(c.x + dx, c.z + dz);
                if (chunk == null || !seen.add(chunk.getPos().toLong())) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    Rule r = rule(be.getType());
                    if (r.weight() <= 0) continue;
                    var key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
                    float[] v = byType.computeIfAbsent(key + " (" + r.running().name().toLowerCase() + ")", k -> new float[2]);
                    v[0]++;
                    v[1] += weight(level, be);
                }
            }
        List<String> out = new java.util.ArrayList<>();
        float total = 0;
        for (var e : byType.entrySet()) {
            out.add(e.getKey() + ": " + (int) e.getValue()[0] + " found, weight " + String.format("%.1f", e.getValue()[1]));
            total += e.getValue()[1];
        }
        out.add("total weight " + String.format("%.1f", total) + ", heat a minute " + heatFor(total));
        return out;
    }
}

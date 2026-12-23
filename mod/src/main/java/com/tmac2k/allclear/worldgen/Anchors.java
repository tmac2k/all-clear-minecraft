package com.tmac2k.allclear.worldgen;

import com.tmac2k.allclear.AllClear;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/**
 * Where the story set pieces go, worked out once per world from its seed (L2, S3, T6). The crash site
 * is searched for out from the point the game picks to spawn new players near (the climate spawn
 * target), and new players wake in its lander, so the other two are measured from the crash site:
 * <ul>
 *   <li><b>crash_site</b>: the best woodland site near the climate spawn target (this is the spawn).</li>
 *   <li><b>settlement</b>: about 400 blocks from the crash site, in a direction picked from the seed,
 *       and never closer than {@link #SETTLEMENT_MIN_GAP}.</li>
 *   <li><b>facility</b>: about 3,000 blocks from the crash site, roughly opposite the settlement.</li>
 *   <li><b>near_bunker</b>: a Keystone bunker 300-700 blocks from the settlement (new worlds only; see
 *       {@link #NEAR_BUNKER}).</li>
 * </ul>
 * Each spot is nudged to the nearest dry land (not ocean, river or beach). Computed when the overworld
 * loads, before any chunk is generated; {@link AnchoredPlacement} reads it.
 */
public final class Anchors {
    public static final String CRASH_SITE = "crash_site", SETTLEMENT = "settlement", FACILITY = "facility";
    public static final int SETTLEMENT_DISTANCE = 400, FACILITY_DISTANCE = 3000;
    /** The settlement's site search wanders; it must still end up at least this far from the lander. */
    public static final int SETTLEMENT_MIN_GAP = 300;

    /**
     * Game plan 6.1: one Keystone bunker within a walk of the settlement, {@link #NEAR_BUNKER_MIN} to
     * {@link #NEAR_BUNKER_MAX} blocks from it (structure_set/near_bunker.json places the ordinary bunker
     * there, on top of the bunkers' own rare spread). Only worlds made with it get it (a world older than
     * this may already have generated the ground there): {@link #setNearBunker} turns it on per world, and
     * until then {@link #get} doesn't report it.
     */
    public static final String NEAR_BUNKER = "near_bunker";
    public static final int NEAR_BUNKER_MIN = 300, NEAR_BUNKER_MAX = 700;
    /** The nearby bunker stays this far from the lander, so it isn't part of the opening view. */
    public static final int NEAR_BUNKER_CRASH_GAP = 250;

    private static final Map<Long, Map<String, ChunkPos>> BY_SEED = new ConcurrentHashMap<>();
    private static final java.util.Set<Long> NEAR_BUNKER_ON = ConcurrentHashMap.newKeySet();

    private Anchors() {}

    /** Turns the guaranteed nearby bunker on (a world made with it) or off (an older world) for a seed. */
    public static void setNearBunker(long seed, boolean on) {
        if (on) NEAR_BUNKER_ON.add(seed);
        else NEAR_BUNKER_ON.remove(seed);
    }

    public static boolean nearBunkerOn(long seed) {
        return NEAR_BUNKER_ON.contains(seed);
    }

    public static Optional<ChunkPos> get(long seed, String anchor) {
        if (NEAR_BUNKER.equals(anchor) && !NEAR_BUNKER_ON.contains(seed)) return Optional.empty();
        Map<String, ChunkPos> m = BY_SEED.get(seed);
        return m == null ? Optional.empty() : Optional.ofNullable(m.get(anchor));
    }

    /** Center block of an anchor's chunk (y = 0), if known. */
    public static Optional<BlockPos> block(long seed, String anchor) {
        return get(seed, anchor).map(c -> new BlockPos(c.getMiddleBlockX(), 0, c.getMiddleBlockZ()));
    }

    /** Sets one anchor for a world (the Mars port, found when Mars loads rather than with the overworld). */
    public static void put(long seed, String anchor, ChunkPos chunk) {
        BY_SEED.computeIfAbsent(seed, k -> new ConcurrentHashMap<>()).put(anchor, chunk);
    }

    public static void compute(ServerLevel overworld) {
        long seed = overworld.getSeed();
        if (BY_SEED.containsKey(seed) && BY_SEED.get(seed).containsKey(CRASH_SITE)) return;
        // Found on an earlier run of this world: use those (the search takes seconds, and must never move a site).
        var state = com.tmac2k.allclear.world.AllClearState.ofOverworld(overworld);
        var saved = state.getAnchors(seed);
        if (saved.containsKey(CRASH_SITE)) {
            if (com.tmac2k.allclear.world.Net.anchors(overworld, saved)) state.setAnchors(seed, saved);   // the net's stations, back-filled
            BY_SEED.computeIfAbsent(seed, k -> new ConcurrentHashMap<>()).putAll(saved);
            AllClear.LOGGER.info("All Clear anchors for seed {} (saved): {}", seed, saved);
            return;
        }
        long t0 = System.nanoTime();
        var source = overworld.getChunkSource();
        Climate.Sampler sampler = source.randomState().sampler();
        BiomeSource biomes = source.getGenerator().getBiomeSource();
        BlockPos spawn = sampler.findSpawnPosition();
        java.util.Random r = new java.util.Random(seed ^ 0x5E771E3E47L);
        double angle = r.nextDouble() * Math.PI * 2;
        double facilityAngle = angle + Math.PI + (r.nextDouble() - 0.5);
        Map<String, ChunkPos> m = new ConcurrentHashMap<>();
        // The crash site search can wander up to 768 blocks from the climate spawn target, so measure
        // the others from where the lander actually comes down, and keep the settlement clear of it.
        BlockPos crash = site(overworld, biomes, sampler, spawn, 768, "Crash site", true, null, 0);
        long t1 = System.nanoTime();
        GenTimings.record("anchors: crash site search", t1 - t0);
        BlockPos settlement = site(overworld, biomes, sampler, offset(crash, angle, SETTLEMENT_DISTANCE), 320, "Settlement", false,
                crash, SETTLEMENT_MIN_GAP);
        BlockPos facility = dryLand(biomes, sampler, offset(crash, facilityAngle, FACILITY_DISTANCE), 400);
        long t2 = System.nanoTime();
        GenTimings.record("anchors: settlement + facility search", t2 - t1);
        // Drawn after the others, so adding it moved none of them.
        BlockPos bunker = nearBunkerSite(overworld, biomes, sampler, settlement, crash, r.nextDouble() * Math.PI * 2);
        m.put(CRASH_SITE, new ChunkPos(crash));
        m.put(SETTLEMENT, new ChunkPos(settlement));
        m.put(FACILITY, new ChunkPos(facility));
        m.put(NEAR_BUNKER, new ChunkPos(bunker));
        com.tmac2k.allclear.world.Net.anchors(overworld, m);   // the net's five stations
        BY_SEED.computeIfAbsent(seed, k -> new ConcurrentHashMap<>()).putAll(m);
        state.setAnchors(seed, m);
        GenTimings.record("anchors: bunker search", System.nanoTime() - t2);
        GenTimings.record("anchors: total", System.nanoTime() - t0);
        AllClear.LOGGER.info("All Clear anchors for seed {} in {} ms: {}", seed, (System.nanoTime() - t0) / 1_000_000, m);
    }

    private static BlockPos offset(BlockPos p, double angle, int distance) {
        return p.offset((int) Math.round(Math.cos(angle) * distance), 0, (int) Math.round(Math.sin(angle) * distance));
    }

    /** Spirals out from {@code start} in 16-block steps for the first dry-land biome within {@code radius}. */
    private static BlockPos dryLand(BiomeSource biomes, Climate.Sampler sampler, BlockPos start, int radius) {
        for (int ring = 0; ring * 16 <= radius; ring++)
            for (int dx = -ring; dx <= ring; dx++)
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    BlockPos p = start.offset(dx * 16, 0, dz * 16);
                    if (isDry(biomes.getNoiseBiome(QuartPos.fromBlock(p.getX()), QuartPos.fromBlock(64),
                            QuartPos.fromBlock(p.getZ()), sampler)))
                        return p;
                }
        return start;
    }

    /**
     * L1, S3: the opening shot needs dry, gently rolling woodland with room for the ravine, and the
     * settlement needs dry, level ground (no square platform jutting into the sea). Searches out from
     * the given start in 32-block steps (up to 768 blocks) and scores each candidate on a 9x9 grid of
     * samples 12 blocks apart: any water, swamp, beach or mountain rejects it, a rough surface costs, and
     * forest earns. Takes the first excellent site, else the best one seen. A candidate closer than
     * {@code minGap} blocks to {@code avoid} (when given) is skipped.
     */
    private static BlockPos site(ServerLevel level, BiomeSource biomes, Climate.Sampler sampler, BlockPos spawn, int maxDist, String label, boolean woodland,
                                 BlockPos avoid, int minGap) {
        java.util.function.Predicate<Holder<Biome>> fits = woodland ? Anchors::isWoodland
                : b -> isDry(b) && !b.is(net.neoforged.neoforge.common.Tags.Biomes.IS_SWAMP);
        BlockPos best = null;
        double bestScore = -1e9;
        int evaluated = 0;
        long started = System.nanoTime();
        for (int ring = 0; ring * 32 <= maxDist && evaluated < MAX_CANDIDATES; ring++) {
            // The cap is checked per ring, as before. The cheap biome pass runs in order; the
            // costly terrain scoring then runs for the whole ring at once, across cores. Results are read
            // back in the same order, so the site picked is the one a one-at-a-time search would pick.
            java.util.List<BlockPos> ringCandidates = new java.util.ArrayList<>();
            for (int dx = -ring; dx <= ring; dx++)
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    BlockPos c = spawn.offset(dx * 32, 0, dz * 32);
                    if (tooClose(c, avoid, minGap)) continue;
                    // Cheap biome pass first: the middle and four corners.
                    boolean ok = true;
                    for (int[] o : woodland ? new int[][]{{0, 0}, {-48, -48}, {48, -48}, {-48, 48}, {48, 48}} : new int[][]{{0, 0}})
                        if (!fits.test(biomes.getNoiseBiome(QuartPos.fromBlock(c.getX() + o[0]), QuartPos.fromBlock(64),
                                QuartPos.fromBlock(c.getZ() + o[1]), sampler))) { ok = false; break; }
                    if (ok) ringCandidates.add(c);
                }
            final int r = ring;
            double[][] scored = ringCandidates.parallelStream()
                    .map(c -> score(level, biomes, sampler, c, woodland, fits, r))
                    .toArray(double[][]::new);
            for (int k = 0; k < scored.length; k++) {
                evaluated++;
                if (scored[k] == null) continue;
                BlockPos c = ringCandidates.get(k);
                double score = scored[k][0];
                if (score > bestScore) { bestScore = score; best = c; }
                if (score >= 60) {
                    AllClear.LOGGER.info("{}: excellent site {} (score {}, roughness {}) after {} candidates in {} ms", label,
                            c, Math.round(score), Math.round(scored[k][1] * 10) / 10.0, evaluated, (System.nanoTime() - started) / 1_000_000);
                    return c;
                }
            }
        }
        if (best == null) {
            AllClear.LOGGER.warn("{}: no dry, level site within {} blocks; falling back to the nearest dry land", label, maxDist);
            BlockPos dry = dryLand(biomes, sampler, spawn, 160);
            return tooClose(dry, avoid, minGap) ? spawn : dry;
        }
        AllClear.LOGGER.info("{}: best site {} (score {}) of {} candidates in {} ms", label, best, Math.round(bestScore), evaluated,
                (System.nanoTime() - started) / 1_000_000);
        return best;
    }

    private static final int MAX_CANDIDATES = 400;

    /** The 9x9 sample grid, the core's widely spaced corners first, so a wet core is found in a few samples. */
    private static final int[][] GRID = buildGrid();

    private static int[][] buildGrid() {
        java.util.List<int[]> order = new java.util.ArrayList<>();
        for (int i = -3; i <= 3; i += 3) for (int j = -3; j <= 3; j += 3) order.add(new int[]{i, j});
        for (int i = -4; i <= 4; i++)
            for (int j = -4; j <= 4; j++)
                if (!(Math.abs(i) % 3 == 0 && Math.abs(j) % 3 == 0 && Math.abs(i) <= 3 && Math.abs(j) <= 3)) order.add(new int[]{i, j});
        return order.toArray(int[][]::new);
    }

    /**
     * Scores one candidate on a 9x9 grid of samples 12 blocks apart; {@code {score, roughness}}, or null if
     * rejected (water in the woodland core, or too much of it in the settlement's). Safe to call from
     * several threads at once: the terrain and biome samplers are the ones chunk generation uses in parallel.
     */
    private static double[] score(ServerLevel level, BiomeSource biomes, Climate.Sampler sampler, BlockPos c, boolean woodland,
                                  java.util.function.Predicate<Holder<Biome>> fits, int ring) {
        var gen = level.getChunkSource().getGenerator();
        var rs = level.getChunkSource().randomState();
        double score = 0, sum = 0, sum2 = 0;
        int n = 0, wet = 0;
        for (int[] g : GRID) {
            int i = g[0], j = g[1];
            int x = c.getX() + i * 12, z = c.getZ() + j * 12;
            int floor = gen.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, rs);
            int surface = gen.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, rs);
            boolean core = Math.abs(i) <= 3 && Math.abs(j) <= 3;
            if (surface > floor && core && woodland) return null;   // water in the core
            if (surface > floor) { score -= core ? 8 : 3; if (core && ++wet > 6) return null; }   // the settlement levels a little
            var biome = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(floor), QuartPos.fromBlock(z), sampler);
            if (!fits.test(biome)) score -= 4;
            else if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA)) score += 1;
            sum += floor; sum2 += (double) floor * floor; n++;
        }
        double mean = sum / n, sd = Math.sqrt(Math.max(0, sum2 / n - mean * mean));
        score -= Math.max(0, sd - 2) * 6;                 // rolling is fine; cliffs are not
        if (mean < 64) score -= (64 - mean) * 2;          // low basins flood and sit under the aquifer
        score -= ring * 0.4;                              // closer to the natural spawn is better
        return new double[]{score, sd};
    }

    /**
     * 6.1: where the nearby bunker goes. Tries 16 bearings round the settlement (from {@code startAngle})
     * at each of a few distances between {@link #NEAR_BUNKER_MIN} and {@link #NEAR_BUNKER_MAX}, nearest the
     * middle of that band first, then 16 more bearings at the outer edge, and takes the first chunk the bunker layout will accept: a biome the
     * bunker structure allows (#allclear:has_structure/ruins) and no water over its footprint (the same
     * 4x4 samples as {@code Layouts.dryFootprint}). Never within {@link #NEAR_BUNKER_CRASH_GAP} of the lander.
     */
    static BlockPos nearBunkerSite(ServerLevel level, BiomeSource biomes, Climate.Sampler sampler, BlockPos settlement, BlockPos crash,
                                   double startAngle) {
        var gen = level.getChunkSource().getGenerator();
        var rs = level.getChunkSource().randomState();
        var allowed = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BIOME, AllClear.id("has_structure/ruins"));
        BlockPos fallback = null;
        int evaluated = 0;
        // The last ring: 16 more bearings, half-way between the others, at the band's outer edge (690 rather than
        // 700, so snapping to the chunk's middle can't push it out of the band).
        int[] rings = {480, 420, 540, 360, 600, 660, 320, 690};
        for (int ring = 0; ring < rings.length; ring++) {
            int d = rings[ring];
            double shift = ring == rings.length - 1 ? Math.PI / 16 : 0;
            for (int k = 0; k < 16; k++) {
                ChunkPos chunk = new ChunkPos(offset(settlement, startAngle + shift + k * Math.PI / 8, d));
                BlockPos c = new BlockPos(chunk.getMiddleBlockX(), 0, chunk.getMiddleBlockZ());
                if (tooClose(c, crash, NEAR_BUNKER_CRASH_GAP) || !withinBand(c, settlement)) continue;
                if (fallback == null) fallback = c;
                evaluated++;
                int ground = gen.getBaseHeight(c.getX(), c.getZ(), net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, rs) - 1;
                if (!biomes.getNoiseBiome(QuartPos.fromBlock(c.getX()), QuartPos.fromBlock(ground), QuartPos.fromBlock(c.getZ()), sampler).is(allowed))
                    continue;
                if (!dryFootprint(level, c, 42)) continue;
                AllClear.LOGGER.info("Nearby bunker: site {} ({} blocks from the settlement) after {} candidates", c,
                        Math.round(Math.sqrt(c.distSqr(settlement.atY(0)))), evaluated);
                return c;
            }
        }
        if (fallback == null) fallback = offset(settlement, startAngle, (NEAR_BUNKER_MIN + NEAR_BUNKER_MAX) / 2);
        AllClear.LOGGER.warn("Nearby bunker: no dry site of a bunker biome {}-{} blocks from the settlement after {} candidates; "
                + "falling back to {} (the bunker layout may refuse it, leaving no nearby bunker)", NEAR_BUNKER_MIN, NEAR_BUNKER_MAX, evaluated, fallback);
        return fallback;
    }

    private static boolean withinBand(BlockPos p, BlockPos settlement) {
        long dx = p.getX() - settlement.getX(), dz = p.getZ() - settlement.getZ(), d2 = dx * dx + dz * dz;
        return d2 >= (long) NEAR_BUNKER_MIN * NEAR_BUNKER_MIN && d2 <= (long) NEAR_BUNKER_MAX * NEAR_BUNKER_MAX;
    }

    /** No water over a 4x4 grid of samples across a square of half-width {@code r} round {@code c}. */
    private static boolean dryFootprint(ServerLevel level, BlockPos c, int r) {
        var gen = level.getChunkSource().getGenerator();
        var rs = level.getChunkSource().randomState();
        for (int i = 0; i <= 3; i++)
            for (int j = 0; j <= 3; j++) {
                int x = c.getX() - r + 2 * r * i / 3, z = c.getZ() - r + 2 * r * j / 3;
                if (gen.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, rs)
                        > gen.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, rs)) return false;
            }
        return true;
    }

    private static boolean tooClose(BlockPos p, BlockPos avoid, int minGap) {
        if (avoid == null) return false;
        long dx = p.getX() - avoid.getX(), dz = p.getZ() - avoid.getZ();
        return dx * dx + dz * dz < (long) minGap * minGap;
    }

    /** Dry land the crash site can sit on: no water, swamp, beach, mountain peak or badlands. */
    private static boolean isWoodland(Holder<Biome> biome) {
        return isDry(biome) && !biome.is(net.neoforged.neoforge.common.Tags.Biomes.IS_SWAMP)
                && !biome.is(BiomeTags.IS_MOUNTAIN) && !biome.is(BiomeTags.IS_BADLANDS)
                && !biome.is(net.neoforged.neoforge.common.Tags.Biomes.IS_DESERT)
                && !biome.is(net.neoforged.neoforge.common.Tags.Biomes.IS_SNOWY);
    }

    private static boolean isDry(Holder<Biome> biome) {
        return !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_DEEP_OCEAN) && !biome.is(BiomeTags.IS_RIVER)
                && !biome.is(BiomeTags.IS_BEACH);
    }
}

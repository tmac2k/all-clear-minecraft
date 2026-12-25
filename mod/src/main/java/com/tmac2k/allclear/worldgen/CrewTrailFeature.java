package com.tmac2k.allclear.worldgen;

import com.mojang.serialization.Codec;
import com.tmac2k.allclear.registry.ModBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The crew trail: what the five captured crew left behind as the Facsimiles carried them from the crash
 * site to the settlement. A worn dirt path, three wide, runs the whole way: it leaves the crash clearing,
 * wanders a little, swings wide around the walls if it has to, and joins the end of the settlement's pale
 * approach road, which climbs to the gate. Every {@value #STEP} blocks a marker stands at the path's edge:
 * <ul>
 *   <li><b>Liner flags</b>: strips of orange suit liner tied to a tall stake, lit orange candles on top.
 *       Every marker has one, so the next flag is always in sight, day or night.</li>
 *   <li><b>Trailhead</b>: the first marker, a tall flag either side of the path where it leaves the clearing.</li>
 *   <li><b>Drag marks</b>: two scuffed lines along the path.</li>
 *   <li><b>Dropped gear</b>: a crew helmet in the grass by the flag, its lamp still burning.</li>
 *   <li><b>Notebook pages</b>: a chest and a supply case by the flag, the chest holding a torn page from
 *       one crew member's notebook. Three pages tell the carry: friendly hands, people who never tire,
 *       white walls ahead. The first is at the second marker, a few seconds' walk past the trailhead.</li>
 * </ul>
 * Over water the path becomes a plank causeway. Runs in every overworld chunk (biome modifier
 * {@code crew_trail}) but only builds in chunks the trail crosses; the route is worked out once per seed.
 */
public class CrewTrailFeature extends Feature<NoneFeatureConfiguration> {
    /** Blocks between markers; where the path starts (out from the crash site's centre); the first marker. */
    static final int STEP = 16, PATH_START = 40, FIRST = 46;
    /** The settlement's approach road runs from the gate out to here along the settlement's local +z (Settlement.Ground.ROAD). */
    static final int ROAD_END = com.tmac2k.allclear.worldgen.design.Settlement.R + 68;
    /** Half-size of the square the route keeps out of around the settlement's centre (the walls are at R). */
    static final int KEEP_OUT = com.tmac2k.allclear.worldgen.design.Settlement.R + 12;

    public CrewTrailFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        long seed = level.getSeed();
        Trail trail = trail(seed);
        if (trail == null) return false;
        int cx = ctx.origin().getX() >> 4, cz = ctx.origin().getZ() >> 4;
        boolean placed = false;
        // The path first, so the markers' drag marks and gear sit on top of it.
        for (int[] c : trail.cells.getOrDefault(ChunkPos.asLong(cx, cz), List.of()))
            placed |= pathCell(level, c[0], c[1], c[2] == 0, seed);
        for (Marker m : trail.markers) {
            if (m.x >> 4 != cx || m.z >> 4 != cz) continue;
            BlockPos ground = onDeck(seed, m.x, m.z) ? null : ground(level, m.x, m.z);
            if (m.kind == Kind.PAGE) {
                notebook(level, seed, ground, m, new Random(seed * 31 + m.index * 0x9E3779B97F4A7C15L));
                placed = true;
                continue;
            }
            if (ground == null) continue;
            Random r = new Random(seed * 31 + m.index * 0x9E3779B97F4A7C15L);
            flag(level, ground, r, m.index == 0 ? 4 : 3);
            switch (m.kind) {
                case DRAG -> drag(level, BlockPos.containing(m.px, ground.getY(), m.pz), m.ux, m.uz);
                case HELMET -> helmet(level, ground, m, r);
                case TRAILHEAD -> {
                    // The second flag, across the path.
                    int ox = (int) Math.round(2 * m.px - m.x), oz = (int) Math.round(2 * m.pz - m.z);
                    BlockPos other = onDeck(seed, ox, oz) ? null : ground(level, ox, oz);
                    if (other != null) flag(level, other, r, 4);
                }
                default -> {}
            }
            placed = true;
        }
        return placed;
    }

    /** Whether a marker here would stand on or beside the skiff's deck, in the aircraft's way (owner, Dec 9): it's left out. */
    static boolean onDeck(long seed, int x, int z) {
        return Layouts.overDeck(seed, x, z, 3);
    }

    public enum Kind { FLAG, DRAG, HELMET, PAGE, TRAILHEAD }

    /**
     * One trail marker: where it is, what it is, the trail's heading there (toward the settlement), and
     * the point on the path's centre line it stands beside.
     */
    public record Marker(int index, int x, int z, Kind kind, int page, double ux, double uz, double px, double pz) {}

    /** A world's trail: its markers, and the path's cells (x, z, and 0 for the centre line or 1 for an edge) by chunk. */
    record Trail(List<Marker> markers, Map<Long, List<int[]>> cells) {}

    private static final Map<Long, Trail> TRAILS = new ConcurrentHashMap<>();

    /** Every marker on this world's trail, from the crash site out; empty before the anchors are known. */
    public static List<Marker> markers(long seed) {
        Trail t = trail(seed);
        return t == null ? List.of() : t.markers;
    }

    /** The nearest flag of the trail to a spot, past the one at the wreck: any of them, or only those with a page chest. Null with no trail. */
    @org.jetbrains.annotations.Nullable
    public static Marker nearest(long seed, double x, double z, boolean pages) {
        return nearest(seed, x, z, pages, 0);
    }

    /** As above, leaving out the page chests whose bit (1 << page) is in {@code gone}. */
    @org.jetbrains.annotations.Nullable
    public static Marker nearest(long seed, double x, double z, boolean pages, int gone) {
        Marker best = null;
        double bestD = 0;
        for (Marker m : markers(seed)) {
            if (m.index() == 0 || pages && (m.page() == 0 || (gone >> m.page() & 1) != 0) || m.page() == 0 && onDeck(seed, m.x(), m.z())) continue;   // a page's flag is moved off the deck, never left out
            double d = (m.x() + 0.5 - x) * (m.x() + 0.5 - x) + (m.z() + 0.5 - z) * (m.z() + 0.5 - z);
            if (best == null || d < bestD) {
                best = m;
                bestD = d;
            }
        }
        return best;
    }

    /** Whether a torn page still lies in a chest by this marker. The ground can leave no room for the chest, and somebody can have been there first. */
    public static boolean hasPage(net.minecraft.server.level.ServerLevel level, Marker m) {
        for (int cx = m.x() - 4 >> 4; cx <= m.x() + 4 >> 4; cx++)
            for (int cz = m.z() - 4 >> 4; cz <= m.z() + 4 >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) return true;   // not known yet
                for (var be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity chest) || Math.abs(be.getBlockPos().getX() - m.x()) > 4 || Math.abs(be.getBlockPos().getZ() - m.z()) > 4) continue;
                    for (int i = 0; i < chest.getContainerSize(); i++) if (isPage(chest.getItem(i))) return true;
                }
            }
        return false;
    }

    /** A torn page of the crew's notebook. */
    public static boolean isPage(net.minecraft.world.item.ItemStack s) {
        var book = s.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
        return book != null && book.title().raw().startsWith("Torn notebook page");
    }

    static Trail trail(long seed) {
        Trail t = TRAILS.get(seed);
        if (t != null) return t;
        t = build(seed);
        if (t != null) TRAILS.put(seed, t);
        return t;
    }

    /**
     * The route, in world x/z: from the crash site to the end of the settlement's approach road. The
     * settlement is turned a random quarter when it generates ({@code Layouts.settlement}, the first draw
     * from the structure's chunk random), so the turn is worked out the same way here. If the crash site
     * isn't out in front of the gate, the route swings wide around the walls to come up from the front.
     */
    static List<double[]> route(long seed) {
        var crashChunk = Anchors.get(seed, Anchors.CRASH_SITE);
        var townChunk = Anchors.get(seed, Anchors.SETTLEMENT);
        if (crashChunk.isEmpty() || townChunk.isEmpty()) return null;
        WorldgenRandom wr = new WorldgenRandom(new LegacyRandomSource(0L));
        wr.setLargeFeatureSeed(seed, townChunk.get().x, townChunk.get().z);
        Rotation rot = Rotation.getRandom(wr);
        BlockPos side = new BlockPos(1, 0, 0).rotate(rot), gate = new BlockPos(0, 0, 1).rotate(rot);
        double sx0 = townChunk.get().getMiddleBlockX(), sz0 = townChunk.get().getMiddleBlockZ();
        double cx = crashChunk.get().getMiddleBlockX(), cz = crashChunk.get().getMiddleBlockZ();
        // The crash site in the settlement's own frame: lx across the gate, lz out through it.
        double lx = (cx - sx0) * side.getX() + (cz - sz0) * side.getZ();
        double lz = (cx - sx0) * gate.getX() + (cz - sz0) * gate.getZ();
        List<double[]> local = new ArrayList<>();
        local.add(new double[]{lx, lz});
        if (lz < ROAD_END + 20) {
            double s = lx >= 0 ? 1 : -1;
            double[] corner = {s * (KEEP_OUT + 14), ROAD_END + 14};
            if (crosses(local.get(0), corner)) local.add(new double[]{s * (KEEP_OUT + 32), 0});
            local.add(corner);
        }
        local.add(new double[]{0, ROAD_END});
        List<double[]> out = new ArrayList<>();
        out.add(new double[]{cx, cz});
        for (int i = 1; i < local.size(); i++) {
            double[] p = local.get(i);
            out.add(new double[]{sx0 + p[0] * side.getX() + p[1] * gate.getX(), sz0 + p[0] * side.getZ() + p[1] * gate.getZ()});
        }
        return out;
    }

    /** Whether the straight line a-b (settlement frame) runs through the square around the walls. */
    private static boolean crosses(double[] a, double[] b) {
        double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
        for (double t = 0; t <= len; t += 2) {
            double x = a[0] + (b[0] - a[0]) * t / len, z = a[1] + (b[1] - a[1]) * t / len;
            if (Math.abs(x) <= KEEP_OUT && Math.abs(z) <= KEEP_OUT) return true;
        }
        return false;
    }

    private static Trail build(long seed) {
        List<double[]> pts = route(seed);
        if (pts == null) return null;
        int n = pts.size();
        double[] acc = new double[n];
        for (int i = 1; i < n; i++)
            acc[i] = acc[i - 1] + Math.hypot(pts.get(i)[0] - pts.get(i - 1)[0], pts.get(i)[1] - pts.get(i - 1)[1]);
        double total = acc[n - 1];
        if (total < FIRST + 3 * STEP) return new Trail(List.of(), Map.of());
        Random rr = new Random(seed ^ 0x7A11L);
        double p1 = rr.nextDouble() * 6.3, p2 = rr.nextDouble() * 6.3;

        // The path: the centre line wanders a few blocks either side of the route, settling back onto it
        // at each corner and at both ends so it leaves the clearing and meets the road end cleanly.
        Map<Long, Integer> cells = new LinkedHashMap<>();
        for (double t = PATH_START; t <= total; t += 0.5) {
            double[] c = centre(pts, acc, t, p1, p2);
            for (int k = -1; k <= 1; k++) {
                int x = (int) Math.round(c[0] - c[3] * k), z = (int) Math.round(c[1] + c[2] * k);
                cells.merge(BlockPos.asLong(x, 0, z), k == 0 ? 0 : 1, Math::min);
            }
        }
        Map<Long, List<int[]>> byChunk = new HashMap<>();
        cells.forEach((key, kind) -> {
            int x = BlockPos.getX(key), z = BlockPos.getZ(key);
            byChunk.computeIfAbsent(ChunkPos.asLong(x >> 4, z >> 4), k -> new ArrayList<>()).add(new int[]{x, z, kind});
        });

        // The markers, three blocks out from the centre line, alternating sides.
        List<Marker> markers = new ArrayList<>();
        int count = (int) ((total - 10 - FIRST) / STEP) + 1;
        for (int i = 0; i < count; i++) {
            double[] c = centre(pts, acc, FIRST + i * STEP, p1, p2);
            int s = i % 2 == 0 ? 1 : -1;
            int x = (int) Math.round(c[0] - c[3] * 3 * s), z = (int) Math.round(c[1] + c[2] * 3 * s);
            // Three pages: the second marker out, halfway, and the last marker before the road.
            int page = i == count - 1 ? 3 : i == count / 2 ? 2 : i == 1 ? 1 : 0;
            Kind kind = i == 0 ? Kind.TRAILHEAD : page > 0 ? Kind.PAGE : switch (i % 4) {
                case 1 -> Kind.DRAG;
                case 3 -> Kind.HELMET;
                default -> Kind.FLAG;
            };
            markers.add(new Marker(i, x, z, kind, page, c[2], c[3], c[0], c[1]));
        }
        com.tmac2k.allclear.AllClear.LOGGER.info("Crew trail: {} blocks, {} markers, {} path blocks, route {}", (int) total,
                markers.size(), cells.size(), pts.stream().map(p -> (int) p[0] + "," + (int) p[1]).toList());
        return new Trail(List.copyOf(markers), byChunk);
    }

    /** The path's centre at distance t along the route: x, z, and the route's heading (ux, uz) there. */
    private static double[] centre(List<double[]> pts, double[] acc, double t, double p1, double p2) {
        int i = 1;
        while (i < pts.size() - 1 && acc[i] < t) i++;
        double[] a = pts.get(i - 1), b = pts.get(i);
        double seg = acc[i] - acc[i - 1], f = seg == 0 ? 0 : (t - acc[i - 1]) / seg;
        double ux = seg == 0 ? 1 : (b[0] - a[0]) / seg, uz = seg == 0 ? 0 : (b[1] - a[1]) / seg;
        double near = Double.MAX_VALUE;
        for (double v : acc) near = Math.min(near, Math.abs(t - v));
        double taper = Math.min(1, Math.max(0, (near - 4) / 20));
        double w = taper * (2.5 * Math.sin(t / 21 + p1) + 1.5 * Math.sin(t / 8.5 + p2));
        return new double[]{a[0] + (b[0] - a[0]) * f - uz * w, a[1] + (b[1] - a[1]) * f + ux * w, ux, uz};
    }

    /** One block of path: worn earth on natural ground, planks over water. Leaves built ground alone. */
    private static boolean pathCell(WorldGenLevel level, int x, int z, boolean centre, long seed) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        BlockPos p = new BlockPos(x, y, z);
        BlockState s = level.getBlockState(p);
        if (s.is(Blocks.SNOW)) {
            put(level, p, Blocks.AIR.defaultBlockState());
            p = p.below();
            s = level.getBlockState(p);
        }
        if (s.is(Blocks.WATER)) {
            put(level, p, Blocks.SPRUCE_PLANKS.defaultBlockState());
            return true;
        }
        boolean loose = s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL);
        boolean earth = loose || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.PODZOL)
                || s.is(Blocks.MYCELIUM) || s.is(Blocks.ROOTED_DIRT);
        if (!earth) return false;
        if (loose && !level.getBlockState(p.below()).isSolid()) return false;
        int roll = (int) Math.floorMod((Mth.getSeed(x, 7, z) ^ seed) >> 8, 100L);
        BlockState to;
        if (centre || roll < 62) to = Blocks.DIRT_PATH.defaultBlockState();
        else if (roll < 85) to = loose ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
        else return false;
        put(level, p, to);
        above(level, p);
        return true;
    }

    /** The top solid block at (x, z), or null over water or on a tree. */
    private static BlockPos ground(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        BlockPos p = new BlockPos(x, y, z);
        BlockState s = level.getBlockState(p);
        if (s.is(Blocks.SNOW)) {
            p = p.below();
            s = level.getBlockState(p);
        }
        if (!s.getFluidState().isEmpty() || s.is(BlockTags.LOGS) || !s.isSolid()) return null;
        return p;
    }

    private static void put(WorldGenLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, 2);
    }

    /** Clears grass, flowers and snow from the two spots above the ground. */
    private static BlockPos above(WorldGenLevel level, BlockPos ground) {
        BlockPos up = ground.above();
        if (!level.getBlockState(up).isAir() && level.getBlockState(up).canBeReplaced())
            put(level, up, Blocks.AIR.defaultBlockState());
        if (!level.getBlockState(up.above()).isAir() && level.getBlockState(up.above()).canBeReplaced())
            put(level, up.above(), Blocks.AIR.defaultBlockState());
        return up;
    }

    /** A strip of orange suit liner tied to a stake {@code pole} fences tall, with lit candles on top. */
    private static void flag(WorldGenLevel level, BlockPos ground, Random r, int pole) {
        BlockPos p = above(level, ground);
        for (int i = 0; i < pole; i++) put(level, p.above(i), Blocks.SPRUCE_FENCE.defaultBlockState());
        put(level, p.above(pole), Blocks.ORANGE_WOOL.defaultBlockState());
        // A torn strip hanging off one side of the knot.
        Direction d = Direction.from2DDataValue(r.nextInt(4));
        if (level.getBlockState(p.above(pole - 1).relative(d)).isAir())
            put(level, p.above(pole - 1).relative(d), Blocks.ORANGE_WOOL.defaultBlockState());
        put(level, p.above(pole + 1), Blocks.ORANGE_CANDLE.defaultBlockState()
                .setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
    }

    /** Two scuffed lines in the dirt, about seven blocks long, pointing along the trail. */
    private static void drag(WorldGenLevel level, BlockPos ground, double ux, double uz) {
        for (int k = -3; k <= 3; k++)
            for (int s : new int[]{-1, 1}) {
                int x = ground.getX() + (int) Math.round(ux * k - uz * s);
                int z = ground.getZ() + (int) Math.round(uz * k + ux * s);
                BlockPos p = ground(level, x, z);
                if (p == null || Math.abs(p.getY() - ground.getY()) > 2) continue;
                BlockState at = level.getBlockState(p);
                if (!at.is(BlockTags.DIRT) && !at.is(Blocks.DIRT_PATH) && !at.is(Blocks.SAND) && !at.is(Blocks.GRAVEL)) continue;
                put(level, p, (k + s) % 2 == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.MUD.defaultBlockState());
                above(level, p);
            }
    }

    /** The ground one block along the trail from a marker (forward or back), if it's level enough to set something on. */
    private static BlockPos beside(WorldGenLevel level, BlockPos ground, Marker m, int along) {
        BlockPos p = ground(level, ground.getX() + (int) Math.round(m.ux * along * 1.5), ground.getZ() + (int) Math.round(m.uz * along * 1.5));
        return p != null && Math.abs(p.getY() - ground.getY()) <= 1 ? p : null;
    }

    /** The way from a marker to the path. */
    private static Direction towardPath(Marker m) {
        return Direction.getNearest(m.px - m.x, 0, m.pz - m.z);
    }

    /** A crew helmet lying in the grass by the flag, with a lit orange candle for its helmet lamp. */
    private static void helmet(WorldGenLevel level, BlockPos ground, Marker m, Random r) {
        BlockPos at = beside(level, ground, m, 1);
        if (at == null) return;
        BlockPos p = above(level, at);
        Direction d = Direction.from2DDataValue(r.nextInt(4));
        put(level, p, ModBlocks.CREW_HELMET.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d));
        BlockPos lamp = beside(level, at, m, 1);
        if (lamp != null)
            put(level, above(level, lamp), Blocks.ORANGE_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
    }

    /** How far from its marker a page's flag and chest may stand: {@link #hasPage} looks this far. */
    static final int PAGE_REACH = 4;

    /**
     * The best place near a page's marker to stand something on, when the usual one won't do (a slope, a pond, a tree,
     * the skiff's deck): the nearest firm ground clear of the path, the more level with {@code y} the better; failing
     * any, a plank laid on whatever is there. Never null: the story needs the page.
     */
    private static BlockPos footing(WorldGenLevel level, long seed, Marker m, int y, @org.jetbrains.annotations.Nullable BlockPos taken) {
        BlockPos best = null, lay = null;
        double bestScore = Double.MAX_VALUE, layScore = Double.MAX_VALUE;
        for (int dx = -PAGE_REACH; dx <= PAGE_REACH; dx++)
            for (int dz = -PAGE_REACH; dz <= PAGE_REACH; dz++) {
                int x = m.x + dx, z = m.z + dz;
                if (taken != null && taken.getX() == x && taken.getZ() == z) continue;
                double away = taken == null ? Math.hypot(dx, dz) : Math.hypot(x - taken.getX(), z - taken.getZ());
                if (onDeck(seed, x, z)) away += 100;   // only if there is nowhere else at all
                if (Math.abs((z - m.pz) * m.ux - (x - m.px) * m.uz) < 2) away += 20;   // on the path
                BlockPos g = ground(level, x, z);
                if (g != null) {
                    double score = away + 2 * Math.abs(g.getY() - y);
                    if (score < bestScore) { bestScore = score; best = g; }
                } else if (away < layScore) {
                    layScore = away;
                    lay = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
                }
            }
        // Firm ground a long way up or down a cliff is worse than a plank beside the flag.
        if (best != null && (lay == null || bestScore <= layScore + 12)) return best;
        put(level, lay, (level.getFluidState(lay).is(net.minecraft.tags.FluidTags.LAVA) ? Blocks.COBBLESTONE : Blocks.SPRUCE_PLANKS).defaultBlockState());
        return lay;
    }

    /** Tests: a page's flag and chest at this marker, on whatever ground is there. */
    public static void placePage(net.minecraft.server.level.ServerLevel level, Marker m) {
        notebook(level, level.getSeed(), ground(level, m.x, m.z), m, new Random(1));
    }

    /**
     * A page's flag, and just past it, facing the path, a chest holding a torn notebook page, with a dropped supply
     * case. {@code ground} is null where the marker itself can't stand; the flag and the chest are always placed.
     */
    private static void notebook(WorldGenLevel level, long seed, @org.jetbrains.annotations.Nullable BlockPos ground, Marker m, Random r) {
        int pageNo = m.page;
        if (ground == null) ground = footing(level, seed, m, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.round(m.px), (int) Math.round(m.pz)) - 1, null);
        flag(level, ground, r, 3);
        Direction face = towardPath(m);
        BlockPos at = beside(level, ground, m, 1);
        if (at == null) at = beside(level, ground, m, -1);
        if (at == null || Math.abs(at.getX() - m.x) > PAGE_REACH || Math.abs(at.getZ() - m.z) > PAGE_REACH || at.getX() == ground.getX() && at.getZ() == ground.getZ())
            at = footing(level, seed, m, ground.getY(), ground);
        BlockPos p = above(level, at);
        put(level, p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, face));
        if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) {
            chest.setItem(13, page(pageNo));
            // The first page's chest also holds a signal board torn from a console: the radio's second (game plan 1.10).
            if (pageNo == 1) chest.setItem(14, new net.minecraft.world.item.ItemStack(com.tmac2k.allclear.registry.StoryItems.SIGNAL_BOARD.get()));
        }
        BlockPos sp = beside(level, ground, m, -1);
        if (sp != null && !sp.equals(at))
            put(level, above(level, sp), ModBlocks.SUPPLY_CASE.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, Direction.getNearest(m.ux, 0, m.uz)));
    }

    static net.minecraft.world.item.ItemStack page(int n) {
        return switch (n) {
            case 1 -> Builder.book("Torn notebook page (1)", "Pilgrim crew",
                    "Can't feel my legs. Somebody's carrying me.\n\nNot the things from the trees. People. Warm hands. They keep telling me I'm safe.",
                    "The lights said they'd leave the sixth of us in the seat. 'One of yours should tell them.' If that's you reading this: follow the orange.\n\nI'm tearing up my suit liner as we go.");
            case 2 -> Builder.book("Torn notebook page (2)", "Pilgrim crew",
                    "We stopped once, by a stream. Nobody in their group sat down. Nobody drank.",
                    "The one carrying me hasn't changed arms in two hours. Not breathing hard. Not breathing at all, maybe. I'm tired, I'm imagining things.\n\nI count four of us behind me.");
            default -> Builder.book("Torn notebook page (3)", "Pilgrim crew",
                    "White walls ahead. They're singing to us. They say there's supper waiting, and beds.",
                    "Almost out of liner.\n\nIf I'm wrong to be scared, I'll come back out for this page and laugh about it.\n\nIf I don't come back for it-");
        };
    }
}

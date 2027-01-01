package com.tmac2k.allclear.test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/**
 * The room report (docs/cradle/detail-standard.md, task F7): reads the finished blocks of a room and measures it
 * against the standard's 12 limits. It only looks, and knows other mods' blocks by id, tag, shape and behaviour, so
 * it needs none of them to compile. Call it a few seconds after building: light is worked out off the main thread.
 *
 * <p>The words it uses:
 * <ul>
 * <li><b>Plain</b>: a full opaque cube that does nothing (no block entity, no light, no answer to a click).</li>
 * <li><b>Skin</b>: the one block round the box. <b>Face</b>: for each wall, the floor and the ceiling, the depth most of
 *     its plain blocks stand at (usually the skin; a lining or a raised floor moves it in).</li>
 * <li><b>Shell</b>: plain blocks at or behind their face, whatever their colour. Not dressing: a stripe isn't detail.</li>
 * <li><b>Dressing</b>: everything else that shows: any block that isn't plain, in the box or let into the skin (carpet,
 *     slabs, pipes, trapdoors, glass, lamps, water), plain blocks standing in the room (crates of hay, ore), pictures,
 *     item frames and armour stands. Buried blocks don't count, nor do the invisible light blocks.</li>
 * <li><b>Relief</b>: windows, recesses in a face, and what stands out of it: shell material inside the box, or a run of 3 or more
 *     plain blocks fixed to a wall or the ceiling (ribs, beams). It counts, but only for a third of the target, so a room
 *     can't be filled with lumps of wall. It is left out of measure 6.</li>
 * </ul>
 * Clear boxes excuse whatever part of a floor, wall or ceiling they cover from measures 2 to 4 (a safety gap, a
 * walkway, a wall-sized map). They must reach the surface they excuse: the cell in front of it is what is looked up.
 */
public final class CradleReport {
    /** Create won't let a crushing wheel be put down beside a pair that works already, so each wheel of a working pair says it can't stay. It can. */
    public static boolean crushing(net.minecraft.world.level.LevelReader level, BlockPos p, BlockState s) {
        if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals("create:crushing_wheel")) return false;
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL)
            if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p.relative(d)).getBlock()).toString().equals("create:crushing_wheel_controller")) return true;
        return false;
    }

    private CradleReport() {}

    /** A stretch excused from the empty-patch measures, and why. */
    public record Clear(BlockPos min, BlockPos max, String why) {
        boolean has(int x, int y, int z) {
            return x >= min.getX() && x <= max.getX() && y >= min.getY() && y <= max.getY() && z >= min.getZ() && z <= max.getZ();
        }
    }

    /** Somewhere a player must get to: a door (its lower half), a port, a lift, a marked square. */
    public record Target(String name, BlockPos at) {}

    /**
     * What to measure. {@code min} and {@code max} are the open space inside, both included. {@code dressing} is the room
     * card's number (0: worked out from the size). The first target is the way in. {@code allowed} are block ids that may
     * pass the share limit and cover a wall (declared racks, pots, belts, drawers). {@code fallbacks} are the missing mod
     * blocks the builder swapped for something else.
     */
    public record Room(String name, BlockPos min, BlockPos max, boolean key, int dressing, List<Clear> clear, List<Target> targets,
                       Set<String> allowed, List<String> fallbacks) {
        public static Room of(String name, BlockPos a, BlockPos b, Target... targets) {
            return new Room(name, a, b, false, 0, List.of(), List.of(targets), Set.of(), List.of());
        }

        public Room {
            BlockPos a = min, b = max;
            min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
            max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        }

        int needed() {
            return dressing > 0 ? dressing : cardNumber(max.getX() - min.getX() + 1, max.getZ() - min.getZ() + 1);
        }
    }

    public record Line(int no, String name, String value, String limit, boolean pass, String where) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%2d %-4s %-18s %s  (limit: %s)%s", no, pass ? "PASS" : "FAIL", name, value, limit, where.isEmpty() ? "" : "  " + where);
        }
    }

    public record Result(String room, List<Line> lines) {
        public boolean pass() {
            return lines.stream().allMatch(Line::pass);
        }

        /** Measure {@code no}, 1 to 12. */
        public Line line(int no) {
            return lines.get(no - 1);
        }

        @Override
        public String toString() {
            StringBuilder out = new StringBuilder(room).append(": ").append(pass() ? "PASS" : "FAIL (" + lines.stream().filter(l -> !l.pass()).count() + " of 12)");
            for (Line l : lines) out.append("\n  ").append(l);
            return out.toString();
        }
    }

    /** The room card's number: 0.6 for each block of floor and 1.5 for each block of wall length. */
    public static int cardNumber(int wide, int deep) {
        return (int) Math.round(0.6 * wide * deep + 1.5 * 2 * (wide + deep));
    }

    public static Result run(ServerLevel level, Room room) {
        return new Scan(level, room).measure();
    }

    // ---------------------------------------------------------------- limits

    static final int FLOOR_SQUARE = 4, KINDS = 25, KINDS_KEY = 40, USES = 6, USES_KEY = 12, SETS = 2;
    static final int WALL_W = 4, WALL_H = 3, CEILING = 5;
    /** The same depth in mixed blocks, or one thing repeated without a break, may run to this many times the area. */
    static final int MIXED = 2;
    static final double SHARE = 0.15;
    /** One kind of usable thing counts this often: twelve barrels aren't twelve things to do. */
    static final int SAME_USE = 4;

    /** How far past the box is read: the skin, and two blocks of recess behind it. */
    private static final int M = 3;
    private static final byte AIR = 0, PLAIN = 1, OTHER = 2, FLUID = 3;
    private static final int OPEN = Integer.MIN_VALUE;

    /** What is known of a block state wherever it stands. */
    /** {@code sides} has a bit for each side (by Direction) that is a full opaque square; {@code still}: no light, block entity or use. */
    private record Kind(byte cls, String id, boolean click, boolean fluid, int sides, boolean still) {
        boolean full(Direction d) { return (sides >> d.get3DDataValue() & 1) != 0; }
    }

    /** One face of the box: u and v along it, d into the room (0 the first cell inside, -1 the skin). */
    private record Face(String name, int o, int u, int v, int d, Direction in, int w, int h, int deep, int[] depth, int modal) {
        int at(int a, int b, int c) {
            return o + a * u + b * v + c * d;
        }
    }

    private record Patch(int w, int h, int cell) {}

    /** Somewhere to stand (or hang on a ladder): a column, a height, and whether it is a ladder. */
    private record Node(int x, int z, double t, boolean climb) {}

    private static final class Scan {
        final ServerLevel level;
        final Room room;
        final int D, x0, y0, z0, nx, ny, nz, bx, by, bz;            // the scanned box's corner and size; the room's size
        final BlockState[] st;
        final Kind[] kind;
        final boolean[] view, shell, relief, dress, run, covered, exempt;
        final Map<BlockState, Kind> kinds = new HashMap<>();
        final List<Face> faces = new ArrayList<>();
        final Set<String> shellIds = new HashSet<>();
        final Map<String, Integer> counts = new TreeMap<>();
        final Map<String, Integer> sample = new HashMap<>();
        final List<Entity> things = new ArrayList<>();
        final List<Line> lines = new ArrayList<>();
        final Map<Long, List<Node>> nodes = new HashMap<>();
        final Map<Long, List<AABB>> solids = new HashMap<>();
        final Set<Node> reached = new HashSet<>();
        int recesses;

        Scan(ServerLevel level, Room room) {
            this.level = level;
            this.room = room;
            bx = room.max().getX() - room.min().getX() + 1;
            by = room.max().getY() - room.min().getY() + 1;
            bz = room.max().getZ() - room.min().getZ() + 1;
            x0 = room.min().getX() - M;
            // As deep as the lowest door or other target: a room may be entered by a stair from under its floor.
            D = Math.max(M, room.min().getY() - room.targets().stream().mapToInt(q -> q.at().getY()).min().orElse(room.min().getY()) + 2);
            y0 = room.min().getY() - D;
            z0 = room.min().getZ() - M;
            nx = bx + 2 * M;
            ny = by + M + D;
            nz = bz + 2 * M;
            int n = nx * ny * nz;
            st = new BlockState[n];
            kind = new Kind[n];
            view = new boolean[n];
            shell = new boolean[n];
            relief = new boolean[n];
            dress = new boolean[n];
            run = new boolean[n];
            covered = new boolean[n];
            exempt = new boolean[n];
        }

        // ---- cells

        int cell(int x, int y, int z) {                          // room coordinates: 0, 0, 0 is the box's corner
            return ((y + D) * nz + z + M) * nx + x + M;
        }
        int cx(int i) { return i % nx - M; }
        int cz(int i) { return i / nx % nz - M; }
        int cy(int i) { return i / nx / nz - D; }
        BlockPos pos(int i) { return room.min().offset(cx(i), cy(i), cz(i)); }
        byte cls(int i) { return kind[i].cls; }
        boolean within(int i, int margin) {
            int x = cx(i), y = cy(i), z = cz(i);
            return x >= -margin && x < bx + margin && y >= -margin && y < by + margin && z >= -margin && z < bz + margin;
        }
        int step(Direction d) { return d.getStepX() + d.getStepZ() * nx + d.getStepY() * nx * nz; }
        boolean edge(int i) { return !within(i, M - 1); }

        String where(int i) { return where(pos(i)); }
        String where(BlockPos p) {
            BlockPos r = p.subtract(room.min());
            return "at " + p.getX() + " " + p.getY() + " " + p.getZ() + " (room +" + r.getX() + " +" + r.getY() + " +" + r.getZ() + ")";
        }

        Kind look(BlockState s, BlockPos p) {
            String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
            Block b = s.getBlock();
            if (s.isAir() || b == Blocks.LIGHT || b == Blocks.STRUCTURE_VOID || b == Blocks.BARRIER) return new Kind(AIR, id, false, false, 0, true);
            if (b instanceof LiquidBlock) return new Kind(FLUID, id, false, true, 0, true);
            boolean click = clicks(s, p), full = true;
            try {
                full = s.isCollisionShapeFullBlock(level, p);
            } catch (RuntimeException ignored) {}                // a mod's block that wants its own block entity: call it a cube
            boolean still = !s.hasBlockEntity() && s.getLightEmission(level, p) == 0 && !click && !s.hasProperty(BlockStateProperties.LIT);
            int sides = 0;
            if (s.canOcclude()) try {
                var shape = s.getShape(level, p);
                for (Direction d : Direction.values()) if (Block.isFaceFull(shape, d)) sides |= 1 << d.get3DDataValue();
            } catch (RuntimeException ignored) {}
            return new Kind(full && s.canOcclude() && still ? PLAIN : OTHER, id, click, false, sides, still);
        }

        // ---- the scan

        Result measure() {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int i = 0; i < st.length; i++) {
                p.set(x0 + i % nx, y0 + i / nx / nz, z0 + i / nx % nz);
                BlockState s = st[i] = level.getBlockState(p);
                kind[i] = kinds.computeIfAbsent(s, k -> look(k, p.immutable()));
                for (Clear c : room.clear()) exempt[i] |= c.has(p.getX(), p.getY(), p.getZ());
            }
            AABB in = AABB.encapsulatingFullBlocks(room.min(), room.max());
            for (Entity e : level.getEntities((Entity) null, in.inflate(0.1), e -> e instanceof HangingEntity || e instanceof ArmorStand)) {
                things.add(e);
                AABB b = e.getBoundingBox();
                for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(b.minX + 0.01, b.minY + 0.01, b.minZ + 0.01), BlockPos.containing(b.maxX - 0.01, b.maxY - 0.01, b.maxZ - 0.01))) {
                    int i = cell(q.getX() - room.min().getX(), q.getY() - room.min().getY(), q.getZ() - room.min().getZ());
                    if (in.contains(q.getCenter())) covered[i] = true;
                }
            }
            faces();
            look();
            dressing();
            columns();
            Walk walk = walk();
            count();
            floor();
            walls();
            ceiling();
            variety();
            uses();
            sets();
            light();
            lines.add(new Line(10, "fallbacks", room.fallbacks().size() + (room.fallbacks().isEmpty() ? "" : " " + room.fallbacks()), "0", room.fallbacks().isEmpty(), ""));
            lines.add(new Line(11, "way through", walk.value, "all reachable", walk.missed == null && !room.targets().isEmpty(), walk.missed == null ? "" : where(walk.missed)));
            floating();
            return new Result(room.name(), List.copyOf(lines));
        }

        /** Finds each face's own depth, and marks the shell and what stands out of it. */
        void faces() {
            int X = 1, Z = nx, Y = nx * nz;
            face("floor", cell(0, 0, 0), X, Z, Y, Direction.UP, bx, bz, by);
            face("ceiling", cell(0, by - 1, 0), X, Z, -Y, Direction.DOWN, bx, bz, by);
            face("north wall", cell(0, 0, 0), X, Y, Z, Direction.SOUTH, bx, by, bz);
            face("south wall", cell(0, 0, bz - 1), X, Y, -Z, Direction.NORTH, bx, by, bz);
            face("west wall", cell(0, 0, 0), Z, Y, X, Direction.EAST, bz, by, bx);
            face("east wall", cell(bx - 1, 0, 0), Z, Y, -X, Direction.WEST, bz, by, bx);
        }

        void face(String name, int o, int u, int v, int d, Direction in, int w, int h, int deep) {
            int[] depth = new int[w * h];
            Map<Integer, Integer> tally = new HashMap<>();
            Face f = new Face(name, o, u, v, d, in, w, h, deep, depth, 0);
            for (int b = 0; b < h; b++)
                for (int a = 0; a < w; a++) {
                    int c = 0;
                    if (cls(f.at(a, b, -1)) == AIR) {            // a recess, if there is a back to it
                        c = -1;
                        while (c > -M && cls(f.at(a, b, c - 1)) == AIR) c--;
                        if (c == -M) c = OPEN;
                    } else if (cls(f.at(a, b, -1)) == PLAIN) {
                        while (c < deep && cls(f.at(a, b, c)) == PLAIN) c++;
                    }
                    depth[b * w + a] = c;
                    if (c != OPEN && cls(f.at(a, b, c - 1)) == PLAIN) tally.merge(c, 1, Integer::sum);
                }
            int modal = tally.entrySet().stream().max(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(e -> -Math.abs(e.getKey()))).map(Map.Entry::getKey).orElse(0);
            f = new Face(name, o, u, v, d, in, w, h, deep, depth, modal);
            faces.add(f);
            Map<String, Integer> made = new HashMap<>();
            for (int b = 0; b < h; b++)
                for (int a = 0; a < w; a++) {
                    int c = depth[b * w + a];
                    for (int k = -M; k < modal; k++) if (cls(f.at(a, b, k)) == PLAIN) shell[f.at(a, b, k)] = true;
                    if (c == OPEN) continue;
                    if (c == modal && cls(f.at(a, b, c - 1)) == PLAIN) made.merge(kind[f.at(a, b, c - 1)].id, 1, Integer::sum);
                    if (c < modal && cls(f.at(a, b, c - 1)) == PLAIN) recesses++;
                    if (!name.equals("floor")) for (int k = Math.max(0, modal); k < c; k++) run[f.at(a, b, k)] = true;
                }
            made.forEach((id, n) -> { if (n * 20 >= w * h) shellIds.add(id); });
        }

        void dressing() {
            for (int i = 0; i < st.length; i++) {
                if (!within(i, 1) || cls(i) == AIR || shell[i] || !seen(i)) continue;
                if (glazing(i)) relief[i] = true;
                else if (cls(i) != PLAIN) dress[i] = true;
                else if (within(i, 0)) {
                    if (shellIds.contains(kind[i].id) || run[i] && line(i)) relief[i] = true;
                    else dress[i] = true;
                }
            }
            // What stands at the back of a recess, or in a pit under a grating.
            for (Face f : faces)
                for (int b = 0; b < f.h; b++)
                    for (int a = 0; a < f.w; a++) {
                        int back = 0;
                        for (int k = -1; k >= -M && back == 0; k--) if (cls(f.at(a, b, k)) == PLAIN) back = k;
                        for (int k = -2; k > back && back != 0; k--) if (cls(f.at(a, b, k)) == OTHER) dress[f.at(a, b, k)] = true;
                    }
        }

        /** What can be seen from the middle of the room: its largest pocket of air, spread round whatever doesn't block the view. */
        void look() {
            int[] pocket = new int[st.length];
            int most = 0, which = 0, n = 0;
            for (int i = 0; i < st.length; i++) {
                if (pocket[i] != 0 || !within(i, 0) || cls(i) != AIR) continue;
                int size = spread(i, ++n, pocket);
                if (size <= most) continue;
                most = size;
                which = n;
            }
            for (int i = 0; i < st.length; i++) view[i] = which > 0 && pocket[i] == which;
        }

        int spread(int from, int mark, int[] pocket) {
            ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(from));
            pocket[from] = mark;
            int size = 0;
            while (!queue.isEmpty()) {
                int c = queue.poll();
                size++;
                for (Direction d : Direction.values()) {
                    int k = c + step(d);
                    if (!within(k, 1) || pocket[k] != 0 || cls(k) == PLAIN || kind[c].full(d) || kind[k].full(d.getOpposite())) continue;
                    pocket[k] = mark;
                    queue.add(k);
                }
            }
            return size;
        }

        /** Whether any of it shows in the room, more than a flat side level with the skin (the back of an outside stair). */
        boolean seen(int i) {
            boolean skin = !within(i, 0);
            for (Direction d : Direction.values()) {
                int n = i + step(d);
                if (!within(n, 1) || !view[n] || kind[n].full(d.getOpposite()) || cls(i) == FLUID && cls(n) == FLUID) continue;
                if (!(skin && cls(i) == OTHER && kind[i].still && kind[i].full(d))) return true;
            }
            return false;
        }

        /** A window: glass let into the skin. It counts as relief, or one big window would take the whole share. */
        boolean glazing(int i) {
            return !within(i, 0) && kind[i].still && kind[i].id.contains("glass");
        }

        /** Part of a straight run of 3 or more of the same block, all standing out of a wall or the ceiling. */
        boolean line(int i) {
            for (Direction d : new Direction[]{Direction.EAST, Direction.UP, Direction.SOUTH}) {
                int n = 1, s = step(d);
                for (int j = i + s; !edge(j) && run[j] && kind[j].id.equals(kind[i].id); j += s) n++;
                for (int j = i - s; !edge(j) && run[j] && kind[j].id.equals(kind[i].id); j -= s) n++;
                if (n >= 3) return true;
            }
            return false;
        }

        // ---- 1, 5, 6: how much, how many kinds, how even

        int total, reliefs;

        void count() {
            Set<String> trim = new TreeSet<>();
            for (int i = 0; i < st.length; i++) {
                if (relief[i]) {
                    reliefs++;
                    if (!shellIds.contains(kind[i].id)) trim.add(kind[i].id);
                }
                if (!dress[i]) continue;
                total++;
                counts.merge(kind[i].id, 1, Integer::sum);
                sample.putIfAbsent(kind[i].id, i);
            }
            for (Entity e : things) {
                total++;
                counts.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), 1, Integer::sum);
            }
            reliefs += recesses;
            int need = room.needed(), sum = total + Math.min(reliefs, need / 3);
            lines.add(new Line(1, "dressing", sum + " (" + total + " things, " + reliefs + " relief" + (reliefs > need / 3 ? ", " + need / 3 + " counted" : "") + ")", "at least " + need, sum >= need, ""));
            trim.forEach(id -> counts.putIfAbsent(id, 0));       // ribs and beams are a kind, but not a share
        }

        void variety() {
            int need = room.key() ? KINDS_KEY : KINDS;
            String most = counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(6)
                    .map(e -> e.getKey().substring(e.getKey().indexOf(':') + 1) + " " + e.getValue()).collect(java.util.stream.Collectors.joining(", "));
            lines.add(new Line(5, "kinds", counts.size() + (most.isEmpty() ? "" : ", most: " + most), "at least " + need, counts.size() >= need, ""));
            String top = null;
            for (var e : counts.entrySet())
                if (!room.allowed().contains(e.getKey()) && (top == null || e.getValue() > counts.get(top))) top = e.getKey();
            double share = top == null || total == 0 ? 0 : counts.get(top) / (double) total;
            lines.add(new Line(6, "largest share", top == null ? "nothing there" : Math.round(share * 1000) / 10.0 + "% " + top + " (" + counts.get(top) + ")", "15%",
                    total > 0 && share <= SHARE, share <= SHARE || !sample.containsKey(top) ? "" : "first " + where(sample.get(top))));
        }

        // ---- 2, 3, 4: empty stretches

        void floor() {
            int best = 0, at = 0;
            Face ground = faces.get(0);
            Set<Integer> stood = new HashSet<>();
            for (Node n : reached) if (Math.abs(n.t - Math.rint(n.t)) < 0.01) stood.add(cell(n.x, (int) Math.rint(n.t), n.z));
            for (int y = 0; y < by; y++) {
                int[][] side = new int[bx + 1][bz + 1];
                for (int x = 1; x <= bx; x++)
                    for (int z = 1; z <= bz; z++) {
                        int i = cell(x - 1, y, z - 1), up = cell(x - 1, y + 1, z - 1), down = cell(x - 1, y - 1, z - 1);
                        if (cls(i) != AIR || cls(up) != AIR || cls(down) != PLAIN || exempt[i] || covered[i]) continue;
                        if (ground.depth[(z - 1) * bx + x - 1] != y && !stood.contains(i)) continue;   // the top of a cupboard isn't floor
                        side[x][z] = 1 + Math.min(side[x - 1][z - 1], Math.min(side[x - 1][z], side[x][z - 1]));
                        if (side[x][z] > best) {
                            best = side[x][z];
                            at = cell(x - best, y, z - best);
                        }
                    }
            }
            lines.add(new Line(2, "empty floor", best + " x " + best, FLOOR_SQUARE + " x " + FLOOR_SQUARE, best <= FLOOR_SQUARE, best == 0 ? "" : "from " + where(at).substring(3)));
        }

        void walls() {
            flat(3, "flat wall", faces.subList(2, 6), WALL_W, WALL_H, WALL_W + " wide x " + WALL_H + " high, twice that if mixed");
        }

        void ceiling() {
            flat(4, "flat ceiling", faces.subList(1, 2), CEILING, CEILING, CEILING + " x " + CEILING + ", twice that if mixed");
        }

        void flat(int no, String name, List<Face> on, int w, int h, String limit) {
            Patch bad = null;
            String what = "", badFace = "";
            double worst = -1;
            boolean pass = true;
            int bare = 0, all = 0;
            for (Face f : on)
                for (boolean mixed : new boolean[]{false, true}) {
                    String[] key = new String[f.w * f.h];
                    for (int i = 0; i < key.length; i++) key[i] = surface(f, i % f.w, i / f.w, mixed);
                    if (!mixed) for (String k : key) {
                        all++;
                        if (k != null) bare++;
                    }
                    int allowed = w * h * (mixed ? MIXED : 1);
                    Patch p = biggest(f, key, w, h);
                    if (p == null) continue;
                    double over = p.w * p.h / (double) allowed;
                    pass &= over <= 1;
                    if (over > worst) {
                        worst = over;
                        bad = p;
                        badFace = f.name;
                        what = key[p.cell];
                    }
                }
            String share = "; " + Math.round(100.0 * bare / Math.max(1, all)) + "% bare";   // for the reader: no limit on it yet
            if (bad == null) {
                lines.add(new Line(no, name, "none of " + w + " x " + h + share, limit, true, ""));
                return;
            }
            final String on1 = badFace;
            Face f = on.stream().filter(k -> k.name.equals(on1)).findFirst().orElseThrow();
            int a = bad.cell % f.w, b = bad.cell / f.w;
            lines.add(new Line(no, name, bad.w + " x " + bad.h + " of " + what + share, limit, pass, f.name + ", from " + where(f.at(a, b, Math.max(0, f.depth[bad.cell]))).substring(3)));
        }

        /** What shows at a spot on a face, or null where something breaks it up. */
        String surface(Face f, int a, int b, boolean mixed) {
            int c = f.depth[b * f.w + a];
            if (c == OPEN || c >= f.deep) return null;
            int front = f.at(a, b, Math.max(0, c));
            if (exempt[front] || covered[front]) return null;
            for (int k = c; k <= c + 1 && k < f.deep; k++) {
                int i = f.at(a, b, k);
                if (cls(i) == AIR) continue;
                // Something in front. The same thing all along (a wall of one trapdoor) is a flat wall again.
                return mixed && cls(i) == OTHER && !room.allowed().contains(kind[i].id) ? kind[i].id + " " + st[i].getValues().hashCode() + " @" + k : null;
            }
            int s = f.at(a, b, c - 1);
            if (kind[s].id.equals("minecraft:infested_deepslate")) return null;   // stands for the open air round a terrace building
            if (cls(s) != PLAIN && !(cls(s) == OTHER && kind[s].still && kind[s].full(f.in)) || room.allowed().contains(kind[s].id)) return null;
            return mixed ? "mixed blocks, depth " + c : kind[s].id + ", depth " + c;
        }

        /** The largest rectangle of one key at least w by h, over the limit or not. */
        Patch biggest(Face f, String[] key, int w, int h) {
            Patch best = null;
            int[] up = new int[f.w];
            for (int b = 0; b < f.h; b++) {
                for (int a = 0; a < f.w; a++) {
                    String k = key[b * f.w + a];
                    up[a] = k == null ? 0 : b > 0 && k.equals(key[(b - 1) * f.w + a]) ? up[a] + 1 : 1;
                }
                for (int a = 0; a < f.w; a++) {
                    int low = up[a];
                    for (int e = a; e < f.w && low >= h && key[b * f.w + a].equals(key[b * f.w + e]); e++) {
                        low = Math.min(low, up[e]);
                        int wide = e - a + 1;
                        if (low >= h && wide >= w && (best == null || wide * low > best.w * best.h)) best = new Patch(wide, low, (b - low + 1) * f.w + a);
                    }
                }
            }
            return best;
        }

        // ---- 7, 8: things to do, and copies

        /** Whether a bare click does something. Worked out from the block's own class, so mods' machines count. */
        boolean clicks(BlockState s, BlockPos p) {
            Block b = s.getBlock();
            if (b instanceof LeverBlock || b instanceof ButtonBlock || b instanceof DoorBlock || b instanceof BedBlock || b instanceof LecternBlock) return true;
            // These answer a click too, but nobody calls them something to use.
            if (b instanceof SignBlock || b instanceof FenceBlock || b instanceof TrapDoorBlock || b instanceof FlowerPotBlock || b instanceof AbstractCandleBlock) return false;
            String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
            for (String word : new String[]{"seat", "chair", "stool", "bench", "sofa", "couch"}) if (path.contains(word)) return true;
            for (Class<?> c = b.getClass(); c != null && c != BlockBehaviour.class && c != Block.class; c = c.getSuperclass())
                try {
                    for (var m : c.getDeclaredMethods()) if (m.getName().equals("useWithoutItem")) return true;
                } catch (LinkageError ignored) {}                // a class that mentions a mod we don't have
            return false;
        }

        boolean usable(int i) {
            BlockState s = st[i];
            if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return false;
            if (s.hasProperty(BlockStateProperties.BED_PART) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) return false;
            if (s.getBlock() instanceof ChestBlock && s.getValue(ChestBlock.TYPE) == ChestType.RIGHT) return false;
            if (kind[i].click) return true;
            if (!s.hasBlockEntity()) return false;
            var be = level.getBlockEntity(pos(i));
            if (be instanceof Container || be instanceof MenuProvider) return true;
            try {
                return level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, pos(i), null) != null;
            } catch (RuntimeException e) {
                return false;
            }
        }

        void uses() {
            Map<String, Integer> by = new TreeMap<>();
            for (int i = 0; i < st.length; i++) if (dress[i] && usable(i) && inReach(i)) by.merge(kind[i].id, 1, Integer::sum);
            for (Entity e : things) if (e instanceof ItemFrame || e instanceof ArmorStand) by.merge("frames and stands", 1, Integer::sum);
            int n = 0, all = 0, need = room.key() ? USES_KEY : USES;
            for (int c : by.values()) {
                all += c;
                n += Math.min(c, SAME_USE);
            }
            lines.add(new Line(7, "usable things", n + (all > n ? " (" + all + " before the cap of " + SAME_USE + " a kind)" : "") + " " + by, "at least " + need, n >= need, ""));
        }

        boolean inReach(int i) {
            if (reached.isEmpty()) return true;                  // measure 11 says so already
            double x = cx(i), y = cy(i) + 0.5, z = cz(i);
            for (Node n : reached) {
                double dx = n.x - x, dy = n.t + 1.6 - y, dz = n.z - z;
                if (dx * dx + dy * dy + dz * dz < 25) return true;
            }
            return false;
        }

        /**
         * Copied prop sets, roughly: round each usable thing, the 3 x 3 x 3 blocks of dressing are its fingerprint (ids only, the
         * same whichever way it is turned). Three alike, standing apart, is a stamp. Needs 5 blocks of 3 kinds, so a row of
         * bare chests is left to measure 6. A set that differs by one block near its middle is not caught.
         */
        void sets() {
            Map<String, List<Integer>> prints = new HashMap<>();
            for (int i = 0; i < st.length; i++) {
                if (!dress[i] || !within(i, 0) || room.allowed().contains(kind[i].id) || !usable(i)) continue;
                String[] turned = new String[4];
                Set<String> ids = new HashSet<>();
                int n = 0;
                for (int t = 0; t < 4; t++) {
                    StringBuilder b = new StringBuilder();
                    for (int y = -1; y <= 1; y++)
                        for (int z = -1; z <= 1; z++)
                            for (int x = -1; x <= 1; x++) {
                                int rx = t == 0 ? x : t == 1 ? z : t == 2 ? -x : -z, rz = t == 0 ? z : t == 1 ? -x : t == 2 ? -z : x;
                                int j = i + rx + rz * nx + y * nx * nz;
                                if (dress[j]) {
                                    b.append(kind[j].id);
                                    if (t == 0) {
                                        n++;
                                        ids.add(kind[j].id);
                                    }
                                }
                                b.append('|');
                            }
                    turned[t] = b.toString();
                }
                if (n < 5 || ids.size() < 3) continue;
                Arrays.sort(turned);
                List<Integer> seen = prints.computeIfAbsent(turned[0], k -> new ArrayList<>());
                int me = i;
                if (seen.stream().noneMatch(o -> Math.abs(cx(o) - cx(me)) <= 1 && Math.abs(cy(o) - cy(me)) <= 1 && Math.abs(cz(o) - cz(me)) <= 1)) seen.add(i);
            }
            var top = prints.values().stream().max((a, b) -> a.size() - b.size()).orElse(List.of());
            lines.add(new Line(8, "repeated set", top.size() < 2 ? "none" : top.size() + " times, round " + kind[top.get(0)].id, "twice (approximate)", top.size() <= SETS, top.size() <= SETS ? "" : where(top.get(SETS))));
        }

        // ---- 9: light

        void light() {
            int dark = 0, at = -1, least = 15;
            Set<Integer> spots = new HashSet<>();
            for (Node n : reached) if (within(cell(n.x, Math.max(0, Math.min(by - 1, (int) Math.floor(n.t + 0.51))), n.z), 0)) spots.add(cell(n.x, Math.min(by, (int) Math.floor(n.t + 0.51)), n.z));
            Face f = faces.get(0);
            for (int i = 0; i < f.depth.length; i++)             // the ground floor, walked on or not
                if (f.depth[i] != OPEN && f.depth[i] >= 0 && f.depth[i] < by - 1) {
                    int s = f.at(i % f.w, i / f.w, f.depth[i]);
                    if (cls(s) == AIR && cls(s + nx * nz) == AIR) spots.add(s);
                }
            for (int s : spots) {
                int b = level.getBrightness(LightLayer.BLOCK, pos(s));
                least = Math.min(least, b);
                if (b >= 1) continue;
                dark++;
                if (at < 0 || s < at) at = s;
            }
            Set<String> lamps = new TreeSet<>(), wrong = new TreeSet<>();
            int wrongAt = -1;
            for (int i = 0; i < st.length; i++) {
                if (!dress[i] || st[i].getLightEmission(level, pos(i)) == 0) continue;
                lamps.add(kind[i].id);
                String all = st[i].toString().toLowerCase(Locale.ROOT);
                for (String c : new String[]{"cyan", "teal", "green", "soul_", "sea_lantern", "verdant"})
                    if (all.contains(c)) {
                        wrong.add(kind[i].id);
                        if (wrongAt < 0) wrongAt = i;
                    }
            }
            lines.add(new Line(9, "light", dark + " dark of " + spots.size() + " spots, least " + (spots.isEmpty() ? 0 : least) + "; " + lamps.size() + " kinds " + lamps + (wrong.isEmpty() ? "" : "; wrong colour " + wrong),
                    "0 dark, 2 kinds, no cyan or green", dark == 0 && !spots.isEmpty() && lamps.size() >= 2 && wrong.isEmpty(), dark > 0 ? "dark " + where(at) : wrongAt >= 0 ? where(wrongAt) : ""));
        }

        // ---- 11: the way through

        private record Walk(String value, BlockPos missed) {}

        static boolean door(BlockState s, String id) {
            String path = id.substring(id.indexOf(':') + 1);
            return s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock || path.contains("door") && !path.contains("trapdoor") && !path.contains("frame");
        }

        static long key(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

        /** Everything solid in each column of the box and its skin, and the places in it a player can be. */
        void columns() {
            double low = D > M ? 0.99 - D : -1.01;       // no lower than the lowest door
            for (int x = -1; x <= bx; x++)
                for (int z = -1; z <= bz; z++) {
                    List<AABB> boxes = new ArrayList<>();
                    List<Integer> rungs = new ArrayList<>();
                    for (int y = -D; y < by + M; y++) {
                        int i = cell(x, y, z);
                        if (st[i].isAir() || kind[i].fluid || door(st[i], kind[i].id)) continue;
                        if (st[i].is(BlockTags.CLIMBABLE)) {
                            rungs.add(y);
                            continue;
                        }
                        try {
                            for (AABB b : st[i].getCollisionShape(level, pos(i)).toAabbs()) boxes.add(b.move(x, y, z));
                        } catch (RuntimeException e) {
                            boxes.add(new AABB(x, y, z, x + 1, y + 1, z + 1));
                        }
                    }
                    solids.put(key(x, z), boxes);
                    Set<Double> tops = new TreeSet<>();
                    for (AABB b : boxes) if (b.minX < x + 0.8 && b.maxX > x + 0.2 && b.minZ < z + 0.8 && b.maxZ > z + 0.2) tops.add(b.maxY);
                    List<Node> here = new ArrayList<>();
                    for (double t : tops) if (t > low && t < by + 1 && free(x, z, x, z, t)) here.add(new Node(x, z, t, false));
                    for (int y : rungs) for (double t : new double[]{y, y + 1}) if (t > low && t < by + 1 && free(x, z, x, z, t)) here.add(new Node(x, z, t, true));
                    nodes.put(key(x, z), here);
                }
        }

        /** Room for a player with feet at height t, crossing from the middle of one column to the next. */
        boolean free(int xa, int za, int xb, int zb, double t) {
            AABB body = new AABB(Math.min(xa, xb) + 0.2, t + 0.01, Math.min(za, zb) + 0.2, Math.max(xa, xb) + 0.8, t + 1.8, Math.max(za, zb) + 0.8);
            for (AABB b : solids.getOrDefault(key(xa, za), List.of())) if (b.intersects(body)) return false;
            if (xa != xb || za != zb) for (AABB b : solids.getOrDefault(key(xb, zb), List.of())) if (b.intersects(body)) return false;
            return true;
        }

        /** Up or down a stair by its half step, which needs less headroom than a jump. */
        boolean stairs(Node n, Node m) {
            Node low = n.t < m.t ? n : m, high = low == n ? m : n;
            int under = cell(high.x, Math.max(-D, (int) Math.ceil(high.t) - 1), high.z);
            return high.t - low.t > 0.9 && st[under].is(BlockTags.STAIRS) && free(low.x, low.z, low.x, low.z, low.t + 0.5);
        }

        /** The places that count as being at a target: in it if it can be stood in, beside it if it's solid. */
        List<Node> at(BlockPos p) {
            int x = p.getX() - room.min().getX(), y = p.getY() - room.min().getY(), z = p.getZ() - room.min().getZ();
            List<Node> out = new ArrayList<>();
            for (Node n : nodes.getOrDefault(key(x, z), List.of())) if (n.t >= y - 1.01 && n.t <= y + 1.01) out.add(n);
            boolean solid = x >= -M && y >= -D && z >= -M && x < bx + M && y < by + M && z < bz + M && cls(cell(x, y, z)) != AIR && !door(st[cell(x, y, z)], kind[cell(x, y, z)].id);
            if (solid) for (Direction d : Direction.Plane.HORIZONTAL)
                for (Node n : nodes.getOrDefault(key(x + d.getStepX(), z + d.getStepZ()), List.of())) if (n.t >= y - 2.01 && n.t <= y + 1.01) out.add(n);
            return out;
        }

        /** Walks from the first target: two blocks high, a block up or down at a time, ladders climbed, doors opened. No swimming, lifts or jumps across. */
        Walk walk() {
            if (room.targets().isEmpty()) return new Walk("no door given", null);
            Target first = room.targets().get(0);
            ArrayDeque<Node> queue = new ArrayDeque<>(at(first.at()));
            if (queue.isEmpty()) return new Walk("nowhere to stand at " + first.name(), first.at());
            reached.addAll(queue);
            while (!queue.isEmpty()) {
                Node n = queue.poll();
                for (Node m : nodes.get(key(n.x, n.z))) if ((n.climb || m.climb) && Math.abs(m.t - n.t) < 1.01 && reached.add(m)) queue.add(m);
                for (Direction d : Direction.Plane.HORIZONTAL)
                    for (Node m : nodes.getOrDefault(key(n.x + d.getStepX(), n.z + d.getStepZ()), List.of()))
                        if (Math.abs(m.t - n.t) < 1.01 && !reached.contains(m) && (free(n.x, n.z, m.x, m.z, Math.max(n.t, m.t)) || stairs(n, m))) {
                            reached.add(m);
                            queue.add(m);
                        }
            }
            List<String> lost = new ArrayList<>();
            BlockPos missed = null;
            for (Target t : room.targets())
                if (at(t.at()).stream().noneMatch(reached::contains)) {
                    lost.add(t.name());
                    if (missed == null) missed = t.at();
                }
            int all = room.targets().size();
            return new Walk(all - lost.size() + " of " + all + (lost.isEmpty() ? "" : ", not " + lost), missed);
        }

        // ---- 12: floating and cut off

        void floating() {
            boolean[] done = new boolean[st.length];
            int loose = 0, first = -1;
            for (int i = 0; i < st.length; i++) {
                if (done[i] || !within(i, 0) || cls(i) == AIR || cls(i) == FLUID) continue;
                boolean held = false;
                int n = 0;
                ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(i));
                done[i] = true;
                while (!queue.isEmpty()) {
                    int c = queue.poll();
                    if (!within(c, 0)) {                         // reached the skin: fixed to the building
                        held = true;
                        continue;
                    }
                    n++;
                    for (Direction d : Direction.values()) {
                        int k = c + step(d);
                        if (done[k] || cls(k) == AIR || cls(k) == FLUID) continue;
                        if (within(k, 0)) done[k] = true;
                        queue.add(k);
                    }
                }
                if (held) continue;
                loose += n;
                if (first < 0) first = i;
            }
            // Half a door or bed, and anything that would drop off at the next block update.
            int cut = 0;
            Set<String> which = new TreeSet<>();
            for (int i = 0; i < st.length; i++) {
                if (!dress[i] || !within(i, 1)) continue;
                BlockState s = st[i];
                boolean ok = true;
                if (s.getBlock() instanceof BedBlock) ok = st[i + step(BedBlock.getConnectedDirection(s))].is(s.getBlock());
                if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF))
                    ok &= st[i + step(s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? Direction.DOWN : Direction.UP)].is(s.getBlock());
                try {
                    ok &= (s.canSurvive(level, pos(i)) || crushing(level, pos(i), s));
                } catch (RuntimeException ignored) {}
                if (ok) continue;
                cut++;
                which.add(kind[i].id);
                if (first < 0) first = i;
            }
            lines.add(new Line(12, "floating, cut off", loose + " floating, " + cut + " cut off" + (which.isEmpty() ? "" : " " + which), "0", loose + cut == 0, first < 0 ? "" : kind[first].id + " " + where(first)));
        }
    }
}

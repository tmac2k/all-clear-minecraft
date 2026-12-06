package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Forty years of neglect, applied block by block as a ruin is drawn. A concrete frame doesn't erode, it
 * fails: a building loses one to three of its structural bays (the span between two columns), and in a
 * failed bay every floor plate from a break height up has come down. Break edges are flat slab lines that
 * step down in runs of three or more, rebar stubs stick out of them, and what fell lies in a rubble cone
 * at the bay's foot. Everything else stands: the frame and the slab edges of intact floors are whole,
 * infill walls lose the odd block, windows are empty, cracked glass or bars. Growth gathers round the
 * breaks and the foundations, and {@link #cleanup} removes anything left hanging in midair.
 */
public final class Decay {
    private final Builder b;
    private final int height;
    /** 1 for raw decay; ordinary ruins 0.45, skyline landmarks 0.25 (mostly intact mass). */
    private final double strength;
    /** Failure cuts {x0, x1, z0, z1, yBreak, bay}: inside the box, everything above yBreak has fallen. */
    private final List<int[]> cuts = new ArrayList<>();
    /** Failed bays {bx0, bx1, bz0, bz1, floorH, top}: the footprint the bay belongs to and its storey height. */
    private final List<int[]> bays = new ArrayList<>();
    /** Solid blocks each bay lost, counted as the building is drawn: what its rubble cone is made of. */
    private final List<int[]> lost = new ArrayList<>();
    /** Buckled ground-floor bays {x0, x1, z0, z1, floorH}: the walls between two columns are gone, the slab over them sags one. */
    private final List<int[]> soft = new ArrayList<>();
    /** The building's own materials, for its rubble. */
    private Block mat = Blocks.LIGHT_GRAY_CONCRETE, mat2 = Blocks.POLISHED_ANDESITE;
    /** A landmark shell: weathered in pour joints and square spalls, never streaks; vines never run over 4 high. */
    private boolean shell;
    /**
     * Everything the design drew through this Decay, by local position (true: a block, false: cleared).
     * The design runs whole in every chunk, so this is the same model everywhere: {@link #cleanup} reads
     * it beyond the chunk's edge, where the world can't be seen, so a group is kept or removed as a whole.
     */
    private final java.util.HashMap<Long, Boolean> drawn = new java.util.HashMap<>();

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }

    public Decay(Builder b, int height) {
        this(b, height, 1);
    }

    public Decay(Builder b, int height, double strength) {
        this.b = b;
        this.height = Math.max(1, height);
        this.strength = strength;
    }

    /** The wall and floor blocks rubble is made of (plus their stairs and slabs). */
    public void materials(Block wall, Block floor) {
        this.mat = wall;
        this.mat2 = floor;
    }

    /** A ground ring {cx, cz, r} kept bare by {@link #overgrow}: nothing grows or lies on it. */
    private double[] apron;

    /** Keeps the ground within {@code r} of (cx, cz) bare (a cooling tower's apron, so its legs read). */
    public void apron(double cx, double cz, double r) {
        this.apron = new double[]{cx, cz, r};
    }

    /** Marks a landmark: see {@link #weatherShell}. */
    public void shell(boolean on) {
        this.shell = on;
    }

    /**
     * A soft storey: in one or two ground-floor bays (two only with 5+ bays) of a w x dep footprint at
     * (x0, z0), columns every {@code pitch} along x, the front and back walls between the columns have
     * buckled out and the slab over them sags a block. The columns and at least 60% of the ground-floor
     * wall stand, so the box never stands on bare legs. Uses the layout random.
     */
    public void softStory(int x0, int z0, int w, int dep, int floorH, int pitch) {
        int spans = (w - 1) / pitch;
        if (spans < 3) return;
        int n = spans >= 5 ? 2 : 1, first = b.layout.nextInt(spans);
        for (int i = 0; i < n; i++) {
            int s = (first + 2 * i) % spans;
            soft.add(new int[]{x0 + s * pitch + 1, x0 + (s + 1) * pitch - 1, z0, z0 + dep - 1, floorH});
        }
    }

    /** 1: a wall block of a buckled bay (gone); 2: the slab over one on a face; 3: inside; 0: neither. */
    private int softAt(int x, int y, int z) {
        for (int[] s : soft) {
            if (x < s[0] || x > s[1] || z < s[2] || z > s[3]) continue;
            boolean face = z == s[2] || z == s[3];
            if (y == s[4]) return face ? 2 : 3;
            if (face && y >= 1 && y < s[4]) return 1;
        }
        return 0;
    }

    /** Handles a block in a buckled bay; true if it was taken care of. */
    private boolean softPlace(int x, int y, int z, BlockState state) {
        int s = softAt(x, y, z);
        if (s == 0) return false;
        if (s == 1) return true;
        place(x, y - 1, z, state);                                   // the slab, one lower
        if (s == 2) place(x, y, z, mat.defaultBlockState());          // and the wall above it come down to meet it
        return true;
    }

    // ---------------------------------------------------------------- failure bays

    /**
     * Fails {@code n} structural bays of a w x dep footprint at (x0, z0) with {@code floors} storeys of
     * {@code floorH}. Columns stand every {@code pitch} along x (and at the far end); a failed bay loses
     * every floor plate above a break floor across its whole span, through the full depth or the front or
     * back half. Neighbouring failed bays merge (no lone column between them), an end bay takes the corner
     * with it, and one side steps down again a storey higher over 3 blocks, so the top edge reads as flat
     * steps. Uses the layout random, so call it in the same order in every chunk.
     */
    public void bays(int x0, int z0, int w, int dep, int floorH, int floors, int pitch, int n, boolean landmark) {
        if (floors < 2 || n <= 0 || w < 2 * pitch) return;
        List<Integer> cols = new ArrayList<>();
        for (int c = 0; c <= w - 1; c += pitch) cols.add(c);
        int last = cols.get(cols.size() - 1);
        if (last != w - 1) {
            if (w - 1 - last < 4 && cols.size() > 1) cols.set(cols.size() - 1, w - 1);
            else cols.add(w - 1);
        }
        int spans = cols.size() - 1;
        if (spans < 2) return;
        n = Math.min(n, spans - 1);                       // at least one bay stands full height
        boolean[] fail = new boolean[spans];
        for (int i = 0; i < n; i++) {
            int s = b.layout.nextInt(spans);
            for (int t = 0; t < spans && fail[s]; t++) s = (s + 1) % spans;
            fail[s] = true;
        }
        int top = floors * floorH;
        for (int i = 0; i < spans; i++) {
            if (!fail[i]) continue;
            int j = i;
            while (j + 1 < spans && fail[j + 1]) j++;
            int cx0 = i == 0 ? x0 - 1 : x0 + cols.get(i) + 1;
            int cx1 = j == spans - 1 ? x0 + w : x0 + cols.get(j + 1) - 1;
            int mode = dep >= 9 ? b.layout.nextInt(3) : 0, dd = Math.max(4, dep / 2);
            int cz0 = mode == 2 ? z0 + dep - dd : z0 - 1, cz1 = mode == 1 ? z0 + dd - 1 : z0 + dep;
            int kMax = floors - 1, kMin = Math.min(kMax, Math.max(1, (int) Math.ceil(floors * (landmark ? 0.6 : 0.35))));
            int yb = floorH * (kMin + b.layout.nextInt(kMax - kMin + 1));
            int bay = bays.size();
            bays.add(new int[]{x0, x0 + w - 1, z0, z0 + dep - 1, floorH, top});
            lost.add(new int[1]);
            cuts.add(new int[]{cx0, cx1, cz0, cz1, yb, bay});
            // One step a storey up on a side whose neighbour stands (and isn't pinned between two breaks).
            if (yb + floorH < top) {
                boolean right = j + 1 < spans && !(j + 2 < spans && fail[j + 2]) && cols.get(j + 2) - cols.get(j + 1) >= 5;
                boolean left = i > 0 && !(i >= 2 && fail[i - 2]) && cols.get(i) - cols.get(i - 1) >= 5;
                if (right || left) {
                    boolean useRight = right && (!left || b.layout.nextBoolean());
                    int sx0 = useRight ? x0 + cols.get(j + 1) : x0 + cols.get(i) - 2;
                    cuts.add(new int[]{sx0, sx0 + 2, cz0, cz1, yb + floorH, bay});
                }
            }
            i = j;
        }
    }

    /** Whether (x, y, z) lies in a failed bay above its break (nothing is drawn there). */
    public boolean cut(int x, int y, int z) {
        return cutAt(x, y, z) >= 0;
    }

    private int cutAt(int x, int y, int z) {
        for (int[] c : cuts)
            if (y > c[4] && x >= c[0] && x <= c[1] && z >= c[2] && z <= c[3]) return c[5];
        return -1;
    }

    /** A spot on the first break plate, clear of the walls, where a tree can take root; null if none. */
    public int[] treeSpot() {
        for (int[] c : cuts) {
            int[] q = bays.get(c[5]);
            int xa = Math.max(c[0], q[0] + 1), xb = Math.min(c[1], q[1] - 1), za = Math.max(c[2], q[2] + 1), zb = Math.min(c[3], q[3] - 1);
            if (xa > xb || za > zb) continue;
            return new int[]{(xa + xb) / 2, c[4] + 1, (za + zb) / 2};
        }
        return null;
    }

    private static boolean thin(BlockState s) {
        return s.is(Blocks.IRON_BARS) || s.is(Blocks.CHAIN) || s.is(Blocks.GLASS_PANE);
    }

    // ---------------------------------------------------------------- placing

    /** Places an infill block unless its bay failed; elsewhere a wall loses the odd block, likelier higher up. */
    public void put(int x, int y, int z, BlockState state) {
        int bay = cutAt(x, y, z);
        if (bay >= 0) {
            if (!thin(state)) lost.get(bay)[0]++;
            return;
        }
        if (softPlace(x, y, z, state)) return;
        if (!thin(state)) {
            double up = Math.max(0, y) / (double) height;
            if (b.chance(x, y, z, 60, (0.04 + 0.08 * up) * strength)) return;
        }
        place(x, y, z, state);
    }

    /** The structural frame (columns, slab edges, piers): whole unless its bay failed. */
    public void frame(int x, int y, int z, BlockState state) {
        int bay = cutAt(x, y, z);
        if (bay >= 0) {
            if (!thin(state)) lost.get(bay)[0]++;
            return;
        }
        if (softPlace(x, y, z, state)) return;
        place(x, y, z, state);
    }

    /** Places a block that decay may weather but never removes (load-bearing bits, signboards). */
    public void putSolid(int x, int y, int z, BlockState state) {
        place(x, y, z, state);
    }

    /** Places a block exactly as given: no weathering, never removed by decay (steel, the tower's legs). */
    public void raw(int x, int y, int z, BlockState state) {
        state = unlit(state);
        drawn.put(key(x, y, z), !state.isAir());
        b.set(x, y, z, state);
    }

    /**
     * No power for forty years: anything that would give light (glowstone, shroomlight, sea lanterns,
     * froglights, lit lamps, lanterns) goes in dark, as the nearest dead thing: a lamp unlit, a lantern
     * as a chain, the rest as faded grey or cream terracotta.
     */
    static BlockState unlit(BlockState s) {
        if (s.getLightEmission() <= 0) return s;
        if (s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT))
            return s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false);
        if (s.is(Blocks.LANTERN) || s.is(Blocks.SOUL_LANTERN)) return Blocks.CHAIN.defaultBlockState();
        if (s.is(Blocks.GLOWSTONE) || s.is(Blocks.SHROOMLIGHT) || s.is(Blocks.OCHRE_FROGLIGHT) || s.is(Blocks.PEARLESCENT_FROGLIGHT))
            return Blocks.WHITE_TERRACOTTA.defaultBlockState();
        if (s.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO))
            return Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    /** Clears a block the design drew earlier (a doorway knocked through, a caved roof). */
    public void clear(int x, int y, int z) {
        raw(x, y, z, Blocks.AIR.defaultBlockState());
    }

    /** A3: weathers the block (cracks, moss, stains, oxidation) before it goes in. */
    private void place(int x, int y, int z, BlockState state) {
        state = unlit(state);
        drawn.put(key(x, y, z), !state.isAir());
        b.set(x, y, z, weather(x, y, z, state));
    }

    BlockState weather(int x, int y, int z, BlockState state) {
        if (shell) {
            BlockState w = weatherShell(x, y, z, state);
            if (w != null) return w;
        }
        // Weathering keeps each block's own tone: cracks and (near the ground only) moss, never a darker
        // block dropped into a pale wall, which reads as a random checker.
        double r = b.noise(x, y, z, 64);
        boolean low = y <= 2;
        if (state.is(Blocks.STONE_BRICKS)) {
            if (r < 0.22) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
            if (low && r < 0.5) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        } else if (state.is(Blocks.COBBLESTONE)) {
            if (r < 0.35) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        } else if (state.is(Blocks.LIGHT_GRAY_CONCRETE)) {
            if (low && r < 0.1) return Blocks.MOSS_BLOCK.defaultBlockState();
        } else if (state.is(Blocks.GRAY_CONCRETE)) {
            if (low && r < 0.1) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        } else if (state.is(Blocks.TUFF_BRICKS)) {
            if (r < 0.15) return Blocks.POLISHED_TUFF.defaultBlockState();
            if (low && r < 0.27) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        } else if (state.is(Blocks.POLISHED_ANDESITE) || state.is(Blocks.SMOOTH_STONE)) {
            if (low && r < 0.1) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        } else if (state.is(Blocks.WEATHERED_CUT_COPPER)) {
            if (r < 0.45) return Blocks.OXIDIZED_CUT_COPPER.defaultBlockState();
        } else if (state.is(Blocks.SPRUCE_PLANKS)) {
            if (r < 0.2) return Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState();
        }
        return state;
    }

    /**
     * A landmark's concrete weathers the way poured concrete does, with nothing that reads as a vertical
     * groove: its pour joints are already the horizontal bands (floor plates, the tower's darker courses),
     * and the cover has spalled off in square patches 2-3 across (cells of 3 x 3 x 3, every other cell
     * course only, so no patch stacks over another), about 7% of the face, showing andesite aggregate.
     * Moss only on the bottom three courses. Trim keeps its color. Null for blocks it doesn't treat.
     */
    private BlockState weatherShell(int x, int y, int z, BlockState state) {
        boolean lg = state.is(Blocks.LIGHT_GRAY_CONCRETE), gray = state.is(Blocks.GRAY_CONCRETE);
        boolean pa = state.is(Blocks.POLISHED_ANDESITE) || state.is(Blocks.SMOOTH_STONE), sb = state.is(Blocks.STONE_BRICKS);
        if (state.is(Blocks.CYAN_TERRACOTTA) || state.is(Blocks.ANDESITE)) return state;
        if (!lg && !gray && !pa && !sb) return null;
        if (spall(x, y, z))                                               // same tone, rougher face
            return (sb ? Blocks.CRACKED_STONE_BRICKS : lg ? Blocks.SMOOTH_STONE : Blocks.ANDESITE).defaultBlockState();
        if (y <= 2 && b.noise(x, y, z, 64) < 0.08) return (sb ? Blocks.MOSSY_STONE_BRICKS : Blocks.MOSSY_COBBLESTONE).defaultBlockState();
        return state;
    }

    private boolean spall(int x, int y, int z) {
        int cx = Math.floorDiv(x, 3), cy = Math.floorDiv(y, 3), cz = Math.floorDiv(z, 3);
        if ((cy & 1) != 0 || b.noise(cx, cy, cz, 57) >= 0.2) return false;
        int s = b.noise(cx, cy, cz, 58) < 0.5 ? 2 : 3, o = s == 3 ? 0 : (int) (b.noise(cx, cy, cz, 59) * 2);
        int ox = x - 3 * cx - o, oy = y - 3 * cy - o, oz = z - 3 * cz - o;
        return ox >= 0 && ox < s && oy >= 0 && oy < s && oz >= 0 && oz < s;
    }

    /**
     * A window in a wall running along {@code axis}, none in a failed bay. Windows go floor by floor, not
     * one by one: each storey (4 high) of each face has one state, the way a building is let go a floor at
     * a time: still glazed, gutted (all open), barred, or boarded up. One window in nine breaks its floor's
     * pattern (a pane gone from a glazed floor, a survivor on a gutted one).
     */
    public void window(int x, int y, int z, Direction.Axis axis) {
        if (cutAt(x, y, z) >= 0 || softAt(x, y, z) != 0) return;
        int floor = Math.floorDiv(y, 4), face = axis == Direction.Axis.X ? z : x;
        double f = b.noise(axis == Direction.Axis.X ? 0 : 1, floor, face, 62);
        int state = f < 0.34 ? 0 : f < 0.7 ? 1 : f < 0.85 ? 2 : 3;
        if (b.noise(x, y, z, 61) < 0.11) state = state == 1 ? 0 : 1;
        if (state == 1) return;
        BlockState pane = state == 3 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : (state == 0 ? Blocks.GLASS_PANE : Blocks.IRON_BARS).defaultBlockState();
        if (state != 3)
            pane = axis == Direction.Axis.X
                    ? pane.setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true)
                    : pane.setValue(IronBarsBlock.NORTH, true).setValue(IronBarsBlock.SOUTH, true);
        drawn.put(key(x, y, z), true);
        b.set(x, y, z, pane);
    }

    /**
     * The roof has caved in over one rectangle well inside its edges ({@code depth} blocks down). The
     * parapet and slab edges stay whole, so the silhouette keeps its flat line.
     */
    public void collapseTop(int w, int h, int d, int depth) {
        if (w < 8 || d < 8) return;
        int x0 = 2 + b.layout.nextInt(Math.max(1, w / 3)), z0 = 2 + b.layout.nextInt(Math.max(1, d / 3));
        int x1 = Math.min(w - 3, x0 + 2 + b.layout.nextInt(Math.max(1, w / 3))), z1 = Math.min(d - 3, z0 + 2 + b.layout.nextInt(Math.max(1, d / 3)));
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                for (int y = h - Math.max(0, depth - 1); y <= h; y++) clear(x, y, z);
    }

    // ---------------------------------------------------------------- break edges and rubble

    /**
     * Rebar where the slabs broke: stubs of bars or chain 1-3 high standing out of each break plate along
     * the building's faces, every 2-3 blocks, and short stubs reaching out of the intact neighbour's floor
     * plates into the gap. Run it after the building is drawn.
     */
    public void rebar() {
        for (int[] c : cuts) {
            int[] q = bays.get(c[5]);
            int bx0 = q[0], bx1 = q[1], bz0 = q[2], bz1 = q[3], fh = q[4], top = q[5], yb = c[4];
            int xa = Math.max(c[0], bx0), xb = Math.min(c[1], bx1), za = Math.max(c[2], bz0), zb = Math.min(c[3], bz1);
            for (int x = xa; x <= xb; x++)
                for (int z = za; z <= zb; z++) {
                    boolean longFace = z == bz0 || z == bz1;
                    if (!longFace && x != bx0 && x != bx1) continue;
                    int m = Math.floorMod(longFace ? x : z, 5);
                    if (m != 1 && m != 3) continue;                        // every 2-3 blocks
                    if (!holds(b.get(x, yb, z)) || !b.get(x, yb + 1, z).isAir()) continue;   // only out of a plate that stands
                    int n = 1 + (int) (b.noise(x, yb, z, 91) * 3);
                    BlockState bar = (b.chance(x, yb, z, 92, 0.25) ? Blocks.CHAIN : Blocks.IRON_BARS).defaultBlockState();
                    for (int k = 1; k <= n; k++) b.set(x, yb + k, z, bar);
                }
            BlockState bars = Blocks.IRON_BARS.defaultBlockState();
            for (int y = yb + fh; y <= top; y += fh) {
                for (int z = za; z <= zb; z++) {
                    if (Math.floorMod(z, 3) != 1) continue;
                    if (c[0] > bx0 && cutAt(c[0] - 1, y, z) < 0) stub(c[0], y, z, 1, 0, bars);
                    if (c[1] < bx1 && cutAt(c[1] + 1, y, z) < 0) stub(c[1], y, z, -1, 0, bars);
                }
                for (int x = xa; x <= xb; x++) {
                    if (Math.floorMod(x, 3) != 1) continue;
                    if (c[2] > bz0 && cutAt(x, y, c[2] - 1) < 0) stub(x, y, c[2], 0, 1, bars);
                    if (c[3] < bz1 && cutAt(x, y, c[3] + 1) < 0) stub(x, y, c[3], 0, -1, bars);
                }
            }
        }
    }

    /** One or two bars from (x, y, z) running in (dx, dz), out of the slab behind it. */
    private void stub(int x, int y, int z, int dx, int dz, BlockState bar) {
        if (!holds(b.get(x - dx, y, z - dz)) || !b.get(x, y, z).isAir()) return;   // the slab it comes out of must be there
        b.set(x, y, z, bar);
        if (b.chance(x, y, z, 96, 0.4)) b.set(x + dx, y, z + dz, bar);
    }

    private static boolean holds(BlockState s) {
        return !s.isAir() && !s.canBeReplaced() && !s.is(BlockTags.LEAVES) && !thin(s) && s.getFluidState().isEmpty();
    }

    /**
     * What each failed bay lost, heaped in a cone at its foot on every open face: about 45% of the removed
     * volume, of the building's own material with stairs and slabs on the slope, running out 3-5 blocks.
     */
    public void rubble() {
        // What burst out of a buckled ground floor: a low spill along both faces of the bay.
        for (int[] s : soft)
            for (int x = s[0] - 1; x <= s[1] + 1; x++) {
                double h = (x < s[0] || x > s[1] ? 0.5 : 1.2) + b.noise(x, 0, s[2], 99) * 0.6;
                pile(x, s[2] - 1, h, Direction.SOUTH);
                pile(x, s[2] - 2, h * 0.45, Direction.SOUTH);
                pile(x, s[3] + 1, h, Direction.NORTH);
            }
        for (int bay = 0; bay < bays.size(); bay++) {
            int vol = lost.get(bay)[0];
            if (vol <= 0) continue;
            int[] q = bays.get(bay);
            int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE, yb = Integer.MAX_VALUE;
            for (int[] c : cuts)
                if (c[5] == bay) {
                    x0 = Math.min(x0, c[0]); x1 = Math.max(x1, c[1]); z0 = Math.min(z0, c[2]); z1 = Math.max(z1, c[3]); yb = Math.min(yb, c[4]);
                }
            boolean front = z0 < q[2], back = z1 > q[3], left = x0 < q[0], right = x1 > q[1];
            int faces = (front ? 1 : 0) + (back ? 1 : 0) + (left ? 1 : 0) + (right ? 1 : 0);
            if (faces == 0) continue;
            int xa = Math.max(x0, q[0]), xb = Math.min(x1, q[1]), za = Math.max(z0, q[2]), zb = Math.min(z1, q[3]);
            double target = 0.45 * vol / faces;
            int len = 3 + (int) (b.noise(bay, yb, 0, 93) * 3);
            if (front) cone(xa, xb, q[2], -1, true, len, target, yb, Direction.SOUTH);
            if (back) cone(xa, xb, q[3], 1, true, len, target, yb, Direction.NORTH);
            if (left) cone(za, zb, q[0], -1, false, len, target, yb, Direction.EAST);
            if (right) cone(za, zb, q[1], 1, false, len, target, yb, Direction.WEST);
        }
    }

    /**
     * A wedge of rubble against a wall at {@code wall} (z if {@code alongX}, else x), spanning ua..ub along
     * it, sloping out {@code len} blocks on the {@code out} side; tall enough to hold {@code target} blocks.
     */
    private void cone(int ua, int ub, int wall, int out, boolean alongX, int len, double target, int yb, Direction toward) {
        double span = 0;
        for (int u = ua - 1; u <= ub + 1; u++) span += taper(u, ua, ub);
        double h = Math.max(1, Math.min(Math.min(10, yb + 1), target / (span * (len + 1) / 2.0)));
        for (int t = 1; t <= len; t++)
            for (int u = ua - 1; u <= ub + 1; u++) {
                double hgt = h * (1 - (t - 1) / (double) len) * taper(u, ua, ub) + (b.noise(u / 2, t, wall, 94) - 0.5) * 0.4;
                int x = alongX ? u : wall + out * t, z = alongX ? wall + out * t : u;
                pile(x, z, hgt, toward);
            }
    }

    private static double taper(int u, int ua, int ub) {
        return Math.min(1, (Math.min(u - (ua - 1), (ub + 1) - u) + 1) / 2.0);
    }

    /** A round heap of rubble centered at (cx, cz), {@code height} high in the middle. */
    public void heap(double cx, double cz, double radius, double height) {
        int r = (int) Math.ceil(radius);
        for (int x = (int) Math.floor(cx) - r; x <= (int) Math.ceil(cx) + r; x++)
            for (int z = (int) Math.floor(cz) - r; z <= (int) Math.ceil(cz) + r; z++) {
                double dd = Math.hypot(x - cx, z - cz) / radius;
                if (dd >= 1) continue;
                double dx = cx - x, dz = cz - z;
                Direction toward = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
                pile(x, z, height * (1 - dd) + (b.noise(x, 0, z, 95) - 0.5) * 0.4, toward);
            }
    }

    /** One column of rubble {@code hgt} high on whatever holds it, its stair cap facing {@code toward}. */
    public void pileAt(int x, int z, double hgt, Direction toward) {
        pile(x, z, hgt, toward);
    }

    /** One column of a rubble slope, {@code hgt} high on whatever ground holds it, capped by a stair or slab. */
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    /** What a rubble top is made of: rough stone only, never blackstone, deepslate or a polished run. */
    private static final Block[] RUBBLE_STAIRS = {Blocks.COBBLESTONE_STAIRS, Blocks.ANDESITE_STAIRS, Blocks.STONE_STAIRS};
    private static final Block[] RUBBLE_SLABS = {Blocks.COBBLESTONE_SLAB, Blocks.ANDESITE_SLAB, Blocks.STONE_SLAB, Blocks.SMOOTH_STONE_SLAB};

    /**
     * One column of rubble, {@code hgt} high (at most 3) on whatever ground holds it: a body of mixed
     * cobble, andesite, gravel, stone and the building's own wall block, topped by a slab or a stair of
     * rough stone at a random turn. The stair's kind steps along x and z (offset per 3 x 3 cell), so no
     * more than two of one kind ever stand in a row, and its facing is drawn on its own.
     * {@code toward} is kept for callers but no longer lines the stairs up.
     */
    private void pile(int x, int z, double hgt, Direction toward) {
        hgt = Math.min(3.2, hgt);
        if (hgt < 0.15 || !b.columnInChunk(x, z)) return;
        int full = (int) hgt;
        double frac = hgt - full;
        int y = full + 3;
        if (holds(b.get(x, y, z))) return;                     // buried in a bank: nothing shows
        while (y > -24 && !holds(b.get(x, y - 1, z))) y--;
        if (y <= -24) return;
        Block own = safe(mat);
        for (int k = 0; k <= full; k++) {
            BlockState here = b.get(x, y + k, z);
            if (!here.isAir() && !here.canBeReplaced()) return;
            BlockState s;
            if (k < full || frac >= 0.8) {
                Block m = b.pick(x, y + k, z, 97, own, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.GRAVEL, Blocks.STONE, own,
                        Blocks.MOSSY_COBBLESTONE);
                s = weather(x, y + k, z, m.defaultBlockState());
            } else if (frac >= 0.45) {
                int cell = (int) (b.noise(Math.floorDiv(x, 3), 0, Math.floorDiv(z, 3), 99) * 3);
                Block st = RUBBLE_STAIRS[Math.floorMod(x + 2 * z + cell, RUBBLE_STAIRS.length)];
                s = st.defaultBlockState().setValue(StairBlock.FACING, FACINGS[(int) (b.noise(x, y + k, z, 100) * 4) & 3]);
            } else if (frac >= 0.15) s = b.pick(x, y + k, z, 101, RUBBLE_SLABS).defaultBlockState();
            else return;
            b.set(x, y + k, z, s);
            if (k == full && frac >= 0.8 && b.chance(x, y + k, z, 98, 0.06)) b.set(x, y + k + 1, z, Blocks.IRON_BARS.defaultBlockState());
        }
    }

    /** The building's wall block as rubble, or cobble when it is a dark, polished or coloured one. */
    private static Block safe(Block m) {
        if (m == Blocks.STONE_BRICKS || m == Blocks.LIGHT_GRAY_CONCRETE || m == Blocks.SMOOTH_STONE || m == Blocks.ANDESITE
                || m == Blocks.TUFF_BRICKS || m == Blocks.TUFF || m == Blocks.GRAY_CONCRETE) return m;
        if (m == Blocks.POLISHED_ANDESITE) return Blocks.ANDESITE;
        return Blocks.COBBLESTONE;
    }

    // ---------------------------------------------------------------- growth

    /** How close (x, y, z) is to a break, 1 on it fading to 0 four blocks away: where water and soil get in. */
    private double crack(int x, int y, int z) {
        double best = 9;
        for (int[] c : cuts) {
            double dx = Math.max(0, Math.max(c[0] - x, x - c[1])), dz = Math.max(0, Math.max(c[2] - z, z - c[3])), dy = Math.max(0, c[4] - y);
            best = Math.min(best, Math.sqrt(dx * dx + dy * dy + dz * dz));
        }
        return Math.max(0, 1 - best / 4);
    }

    /**
     * A3: forty years of growth over the finished ruin, gathered where water and soil get in: round the
     * breaks and the foundations. Vines grow in clustered runs 3-10 long, up from the ground or a break
     * plate and down from roof edges, never alone mid-wall; moss and bushes take the floors and ledges,
     * cobwebs and hanging roots fill the high corners inside, and loose stone lies round the base. Nothing
     * that glows: there has been no light here for forty years.
     */
    public void overgrow(int w, int h, int d) {
        Direction[] sides = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (int y = 0; y <= h + 1; y++) {
            for (int x = -1; x <= w; x++)
                for (int z = -1; z <= d; z++) {
                    if (!b.inChunk(x, y, z) || !b.get(x, y, z).isAir()) continue;
                    BlockState below = b.get(x, y - 1, z), above = b.get(x, y + 1, z);
                    boolean floor = b.inChunk(x, y - 1, z) && below.isFaceSturdy(b.level(), b.world(x, y - 1, z), Direction.UP);
                    boolean roofed = b.inChunk(x, y + 1, z) && above.isFaceSturdy(b.level(), b.world(x, y + 1, z), Direction.DOWN);
                    boolean outside = x < 0 || z < 0 || x >= w || z >= d;
                    double crack = crack(x, y, z);
                    double foot = Math.max(0, 1 - y / 7.0) * (outside ? 1 : 0.6);
                    double grow = Math.max(crack, foot);
                    double r = b.noise(x, y, z, 66), q = b.noise(x, y, z, 69);
                    Direction wall = null;
                    for (Direction s : sides) {
                        BlockState n = b.get(x + s.getStepX(), y, z + s.getStepZ());
                        if (b.inChunk(x + s.getStepX(), y, z + s.getStepZ())
                                && n.isFaceSturdy(b.level(), b.world(x + s.getStepX(), y, z + s.getStepZ()), s.getOpposite())) { wall = s; break; }
                    }
                    boolean bare = apron != null && y <= 1 && Math.hypot(x - apron[0], z - apron[1]) <= apron[2];
                    if (floor && !bare) {
                        if (r < 0.015 + 0.22 * grow) { b.set(x, y, z, Blocks.MOSS_CARPET.defaultBlockState()); continue; }
                        if (!roofed && grow > 0.3 && r < 0.02 + 0.3 * grow) {
                            b.set(x, y, z, (r < 0.12 ? Blocks.AZALEA_LEAVES : Blocks.OAK_LEAVES).defaultBlockState()
                                    .setValue(LeavesBlock.PERSISTENT, true));
                            continue;
                        }
                        if (q < 0.07 && (y == 0 || outside)) {   // loose stone round the base
                            b.set(x, y, z, b.pick(x, y, z, 67, Blocks.GRAVEL.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(),
                                    Blocks.MOSSY_COBBLESTONE.defaultBlockState()));
                            continue;
                        }
                    }
                    // Vines climb from the ground (or a break plate) in runs: never a lone vine mid-wall.
                    if (wall != null && !roofed && vineColumn(x, z, wall, 0, crack) && sturdy(x + wall.getStepX(), y + 1, z + wall.getStepZ(), wall)
                            && sturdy(x + wall.getStepX(), y + 2, z + wall.getStepZ(), wall)
                            && (floor && (outside || crack > 0.5)) && b.inChunk(x, y + 2, z)) {
                        climb(x, y, z, wall);
                        continue;
                    }
                    if (roofed && !floor) {
                        if (r < 0.03) { b.set(x, y, z, Blocks.COBWEB.defaultBlockState()); continue; }
                        if (r < 0.03 + 0.05 * grow) { b.set(x, y, z, Blocks.HANGING_ROOTS.defaultBlockState()); continue; }
                    }
                }
        }
        // Then curtains hanging from roof edges and parapets: from the top course of a wall down.
        for (int y = h + 1; y >= 3; y--)
            for (int x = -1; x <= w; x++)
                for (int z = -1; z <= d; z++) {
                    if (!b.inChunk(x, y, z) || !b.get(x, y, z).isAir() || !b.inChunk(x, y - 2, z)) continue;
                    for (Direction s : sides) {
                        int wx = x + s.getStepX(), wz = z + s.getStepZ();
                        if (!sturdy(wx, y, wz, s) || !b.inChunk(wx, y + 3, wz)) continue;
                        boolean topCourse = true;                          // open sky over the wall, not a window
                        for (int k = 1; k <= 3 && topCourse; k++) topCourse = b.get(wx, y + k, wz).isAir();
                        if (!topCourse) continue;
                        if (!b.get(x, y + 1, z).isAir() || !vineColumn(x, z, s, 1, crack(x, y, z))) continue;
                        if (!sturdy(wx, y - 1, wz, s) || !sturdy(wx, y - 2, wz, s)) continue;
                        hang(x, y, z, s);
                        break;
                    }
                }
    }

    /** Whether the block at (x, y, z), seen from its neighbour on the -{@code s} side, shows a solid face (false outside the chunk). */
    private boolean sturdy(int x, int y, int z, Direction s) {
        if (!b.inChunk(x, y, z)) return false;
        return b.get(x, y, z).isFaceSturdy(b.level(), b.world(x, y, z), s.getOpposite());
    }

    /**
     * Whether the wall column at (x, z) facing {@code wall} carries a vine run of {@code kind} (0 from the
     * ground, 1 from the roof edge): clustered in patches 4 across, about one column in eight (more by
     * the breaks), so vines cover at most about 15% of a facade.
     */
    private boolean vineColumn(int x, int z, Direction wall, int kind, double crack) {
        int f = wall.get2DDataValue();
        if (b.noise(Math.floorDiv(x, 4), f + 4 * kind, Math.floorDiv(z, 4), 68) >= (kind == 0 ? 0.3 : 0.18) + 0.2 * crack) return false;
        return b.noise(x, f + 4 * kind, z, 69) < 0.5;
    }

    /** A run of vine 3-10 long (at most 4 on a landmark's shell) up the wall from (x, y, z). */
    private void climb(int x, int y, int z, Direction wall) {
        int len = runLength(x, z, wall, 0);
        for (int k = 0; k < len; k++) {
            int yy = y + k;
            if (!b.inChunk(x, yy, z) || !b.get(x, yy, z).isAir() || !sturdy(x + wall.getStepX(), yy, z + wall.getStepZ(), wall)) return;
            b.set(x, yy, z, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(wall), true));
        }
    }

    /** A curtain of vine 3-10 long (at most 4 on a landmark's shell) down the wall from (x, y, z). */
    private void hang(int x, int y, int z, Direction wall) {
        int len = runLength(x, z, wall, 1);
        for (int k = 0; k < len; k++) {
            int yy = y - k;
            if (!b.inChunk(x, yy, z) || !b.get(x, yy, z).isAir() || !sturdy(x + wall.getStepX(), yy, z + wall.getStepZ(), wall)) return;
            b.set(x, yy, z, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(wall), true));
        }
    }

    private int runLength(int x, int z, Direction wall, int kind) {
        int len = 3 + (int) (b.noise(x, wall.get2DDataValue() + 8 + 4 * kind, z, 69) * 8);
        return shell ? Math.min(4, len) : len;
    }

    // ---------------------------------------------------------------- cleanup

    private static boolean hangs(BlockState s) {
        return s.is(Blocks.VINE) || s.is(Blocks.GLOW_LICHEN) || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.HANGING_ROOTS);
    }

    /**
     * P1: nothing floats. Run it as the very last pass, after the posters and signs. Over the piece's box
     * (x -5..w+4, y -2..h+12, z -5..d+4), every block that cannot be traced through touching blocks to the
     * ground or the box's sides is removed, as a whole group: bar fragments, panes, chains, bushes and
     * vines left by a fallen wall, single loose blocks, cut-off canopy, a sign whose pole went. Inside the
     * chunk the trace runs over the world as it now is; beyond the chunk's edge it runs over what the
     * design drew ({@link #drawn}; a drawn block at y 0 or lower stands on the ground), so every chunk
     * comes to the same answer for a group that spans several. Then vines, lichen, moss and roots that
     * lost the face they hung on go too.
     */
    public void cleanup(int w, int h, int d) {
        int x0 = -5, y0 = -2, z0 = -5, nx = w + 10, ny = h + 15, nz = d + 10;
        boolean[] col = new boolean[nx * nz];
        boolean any = false;
        for (int i = 0; i < nx; i++)
            for (int k = 0; k < nz; k++) any |= col[i * nz + k] = b.columnInChunk(x0 + i, z0 + k);
        if (!any) return;
        int size = nx * nz * ny;
        byte[] m = new byte[size];               // 0 air, 1 block, 2 held up
        BlockState[] st = new BlockState[size];  // the world, inside the chunk only
        int[] queue = new int[size];
        int head = 0, tail = 0;
        for (int i = 0; i < nx; i++)
            for (int k = 0; k < nz; k++) {
                boolean in = col[i * nz + k];
                for (int j = 0; j < ny; j++) {
                    int idx = (i * nz + k) * ny + j, x = x0 + i, y = y0 + j, z = z0 + k;
                    boolean ground;
                    if (in) {
                        BlockState s = b.get(x, y, z);
                        st[idx] = s;
                        if (s.isAir()) continue;
                        ground = false;
                    } else {
                        Boolean v = drawn.get(key(x, y, z));
                        if (v == null || !v) continue;
                        ground = y <= 0;
                    }
                    m[idx] = 1;
                    boolean edge = j == 0 || j == ny - 1 || i == 0 || i == nx - 1 || k == 0 || k == nz - 1;
                    if (edge || ground) { m[idx] = 2; queue[tail++] = idx; }
                }
            }
        while (head < tail) {
            int idx = queue[head++];
            int j = idx % ny, k = (idx / ny) % nz, i = idx / (ny * nz);
            int[] next = {
                    j > 0 ? idx - 1 : -1, j < ny - 1 ? idx + 1 : -1,
                    k > 0 ? idx - ny : -1, k < nz - 1 ? idx + ny : -1,
                    i > 0 ? idx - ny * nz : -1, i < nx - 1 ? idx + ny * nz : -1};
            for (int n : next)
                if (n >= 0 && m[n] == 1) { m[n] = 2; queue[tail++] = n; }
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int idx = 0; idx < size; idx++) {
            if (m[idx] != 1 || st[idx] == null || !st[idx].getFluidState().isEmpty()) continue;
            int j = idx % ny, k = (idx / ny) % nz, i = idx / (ny * nz);
            b.set(x0 + i, y0 + j, z0 + k, air);
            m[idx] = 0;
        }
        // Hangers whose wall or floor went: twice, so vines hanging from removed vines go too.
        for (int pass = 0; pass < 2; pass++)
            for (int idx = 0; idx < size; idx++) {
                if (m[idx] != 2 || st[idx] == null || !hangs(st[idx])) continue;
                int j = idx % ny, k = (idx / ny) % nz, i = idx / (ny * nz);
                if (i == 0 || i == nx - 1 || k == 0 || k == nz - 1 || !col[(i - 1) * nz + k] || !col[(i + 1) * nz + k]
                        || !col[i * nz + k - 1] || !col[i * nz + k + 1]) continue;
                int x = x0 + i, y = y0 + j, z = z0 + k;
                BlockState now = b.get(x, y, z);
                if (hangs(now) && !now.canSurvive(b.level(), b.world(x, y, z))) { b.set(x, y, z, air); m[idx] = 0; }
            }
    }

    /**
     * The check behind P1, for tests over a finished world: the blocks in {@code box} (world coordinates)
     * above {@code minY} that touch nothing leading, face to face, to the box's floor or sides. Natural
     * leaves (not persistent) don't count: without a log they decay on their own. Empty when nothing floats.
     */
    public static List<net.minecraft.core.BlockPos> floaters(net.minecraft.world.level.LevelReader level,
                                                             net.minecraft.world.level.levelgen.structure.BoundingBox box, int minY) {
        int nx = box.getXSpan(), ny = box.getYSpan(), nz = box.getZSpan(), size = nx * ny * nz;
        byte[] m = new byte[size];
        int[] queue = new int[size];
        int head = 0, tail = 0;
        net.minecraft.core.BlockPos.MutableBlockPos p = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int i = 0; i < nx; i++)
            for (int k = 0; k < nz; k++)
                for (int j = 0; j < ny; j++) {
                    BlockState s = level.getBlockState(p.set(box.minX() + i, box.minY() + j, box.minZ() + k));
                    if (s.isAir() || !s.getFluidState().isEmpty()) continue;
                    if (s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT)) continue;
                    int idx = (i * nz + k) * ny + j;
                    m[idx] = 1;
                    if (j == 0 || i == 0 || i == nx - 1 || k == 0 || k == nz - 1) { m[idx] = 2; queue[tail++] = idx; }
                }
        while (head < tail) {
            int idx = queue[head++];
            int j = idx % ny, k = (idx / ny) % nz, i = idx / (ny * nz);
            int[] next = {j > 0 ? idx - 1 : -1, j < ny - 1 ? idx + 1 : -1, k > 0 ? idx - ny : -1, k < nz - 1 ? idx + ny : -1,
                    i > 0 ? idx - ny * nz : -1, i < nx - 1 ? idx + ny * nz : -1};
            for (int n : next)
                if (n >= 0 && m[n] == 1) { m[n] = 2; queue[tail++] = n; }
        }
        List<net.minecraft.core.BlockPos> out = new ArrayList<>();
        for (int idx = 0; idx < size; idx++) {
            if (m[idx] != 1) continue;
            int j = idx % ny, k = (idx / ny) % nz, i = idx / (ny * nz);
            if (box.minY() + j > minY) out.add(new net.minecraft.core.BlockPos(box.minX() + i, box.minY() + j, box.minZ() + k));
        }
        return out;
    }
}

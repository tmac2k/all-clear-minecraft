package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * A2: the ruins of Earth, overgrown and silent. Each {@link Type} is one kind of building; sizes,
 * floor counts and palettes come from the piece's seed, so the same few designs look like many.
 * Brutalist concrete frames that fail the way frames do ({@link Decay}): one to three structural bays
 * down from a break floor, flat stepped break lines with rebar, a rubble cone at the foot, growth round
 * the breaks and the foundations, and a final pass that leaves nothing floating.
 * Local coordinates: the building's footprint runs from (0, 0) to (w-1, d-1); y = 0 is the ground; the
 * front (entrance, posters) is the z = 0 face, facing local -z, which the cluster layout turns to the street.
 * The variant's low 6 bits are the type ordinal, plus {@code Type.values().length} for a landmark: the
 * cluster anchor (or the crash site's skyline), bigger and mostly intact, in concrete and andesite only.
 * Bits 6-7 carry {@link #TREE} and {@link #POSTER}; 8-10 storeys, 11-13 bays and 14 a pitch of 5 when the
 * layout sizes street infill itself. Everything that stands out of a building (rebar, posts, signs) is
 * placed only against something solid, and {@link Decay#cleanup} takes whatever is left hanging.
 */
public final class Ruins implements Design {
    /** Building kinds and their largest footprint (w x h x d); the crash site's skyline boxes use these. */
    public enum Type {
        APARTMENT(31, 50, 14), HOUSE(10, 12, 10), WATER_TOWER(9, 20, 9), SHOP_ROW(21, 26, 10),
        OFFICE(16, 42, 16), OVERPASS(6, 12, 26), BILLBOARD(8, 12, 4), PYLON(6, 24, 6),
        RUBBLE(10, 5, 10), GAS_STATION(14, 8, 12), BUS(11, 5, 5);

        public final int w, h, d;

        Type(int w, int h, int d) {
            this.w = w;
            this.h = h;
            this.d = d;
        }
    }

    /** Variant flags: a tree grows out of the building's break; one more Truce poster faces the street. */
    public static final int TREE = 1, POSTER = 2;
    /**
     * Variant bit: a low neighbour of the cooling tower, so the tower stands three times the tallest
     * thing round it (pylons 11-12, water towers 11-12 high).
     */
    public static final int LOW = 1 << 15;

    /** The variant with roof set {@code set} (0-3, see {@link #roof}) for a flat-roofed frame building. */
    public static int withRoof(int variant, int set) {
        return variant | (set & 3) << 16;
    }

    /** The piece variant for a building. */
    public static int variant(Type t, boolean landmark, int flags) {
        return t.ordinal() + (landmark ? Type.values().length : 0) + (flags << 6);
    }

    /**
     * The piece variant for street infill the layout has sized itself: {@code floors} storeys (1-7) and
     * {@code spans} column bays (1-7) of {@code pitch} (4 or 5); 0 leaves either to the building's seed.
     * A shop row is then exactly {@link #rowWidth} wide.
     */
    public static int variant(Type t, boolean landmark, int flags, int floors, int spans, int pitch) {
        return variant(t, landmark, flags) | (floors & 7) << 8 | (spans & 7) << 11 | (pitch == 5 ? 1 << 14 : 0);
    }

    /** The width of a shop row of {@code spans} bays of {@code pitch}. */
    public static int rowWidth(int spans, int pitch) {
        return spans * pitch + 1;
    }

    /**
     * A lot that closes a street's vista: the building's front wall is centered on (ex, ez), the first
     * block past the street's end, and faces back down the street, which runs out in (dx, dz); it is
     * {@code w} wide across the street.
     */
    public static Lot terminus(int ex, int ez, int dx, int dz, int w) {
        Rotation rot = dx > 0 ? Rotation.COUNTERCLOCKWISE_90 : dx < 0 ? Rotation.CLOCKWISE_90 : dz > 0 ? Rotation.NONE : Rotation.CLOCKWISE_180;
        BlockPos side = new BlockPos(1, 0, 0).rotate(rot);                       // local +x in the world
        return new Lot(new BlockPos(ex - side.getX() * (w / 2), 0, ez - side.getZ() * (w / 2)), rot);
    }

    /**
     * The largest footprint {w, h, d} a building draws: for landmarks the bigger build (apartment slab
     * 31 long, 10-12 floors; office tower 16-19 wide, 40-48 high; gas station with motel and a 12 high
     * price sign; the infrastructure anchor, a 58-62 high cooling tower with its control building, gantry
     * and fallen-shell cone; RUBBLE as a landmark is the 16 x 16 field of a collapsed block). A shop row
     * the layout sized ({@link #variant(Type, boolean, int, int, int, int)}) is {@link #rowWidth} wide.
     */
    public static int[] size(Type t, boolean landmark) {
        if (landmark) switch (t) {
            case APARTMENT -> { return new int[]{31, 50, 14}; }
            case OFFICE -> { return new int[]{20, 50, 20}; }
            case GAS_STATION -> { return new int[]{22, 16, 22}; }
            case OVERPASS -> { return new int[]{48, 64, 58}; }
            case RUBBLE -> { return new int[]{16, 10, 16}; }
            default -> { }
        }
        else switch (t) {
            case APARTMENT -> { return new int[]{26, 34, 12}; }
            case OFFICE -> { return new int[]{16, 38, 16}; }
            default -> { }
        }
        return new int[]{t.w, t.h, t.d};
    }

    /** Where a building sits on a street: its footprint corner (local origin, y unset) and turn. */
    public record Lot(BlockPos corner, Rotation rot) {}

    /**
     * A lot fronting one arm of a crossing at (cx, cz). Arm 0 runs to +x, 1 to -x, 2 to +z, 3 to -z;
     * {@code side} +1 is the street's +z (arms 0, 1) or +x (arms 2, 3) side. The lot's near end is
     * {@code along} blocks from the crossing, its front wall {@code front} blocks from the street's
     * center line, and it is {@code w} wide along the street; the front (local -z) faces the street.
     */
    public static Lot lot(int cx, int cz, int arm, int side, int along, int front, int w) {
        int lo = (arm & 1) == 0 ? along : -along - w + 1;
        if (arm < 2)
            return side > 0 ? new Lot(new BlockPos(cx + lo, 0, cz + front), Rotation.NONE)
                    : new Lot(new BlockPos(cx + lo + w - 1, 0, cz - front), Rotation.CLOCKWISE_180);
        return side > 0 ? new Lot(new BlockPos(cx + front, 0, cz + lo + w - 1), Rotation.COUNTERCLOCKWISE_90)
                : new Lot(new BlockPos(cx - front, 0, cz + lo), Rotation.CLOCKWISE_90);
    }

    /** Wall, second wall (piers), trim (plinth, parapet, accents) and floor-plate blocks for one building. */
    record Palette(Block wall, Block wall2, Block trim, Block floor) {}

    /**
     * One base and one accent per building: the wall and its piers are the base (the piers a same-tone
     * texture of it, never a darker one). Accents are stone bricks or gray concrete only, and the floor
     * plates are never a dark band: they are stone bricks (or the wall itself), a texture change at the
     * wall's own tone, so the facades don't all read as the same black-and-white layer cake. Gray concrete
     * goes only on the plinth, fascia and parapet of some palettes.
     */
    static final Palette[] PALETTES = {
            new Palette(Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_STONE, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS),
            new Palette(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.GRAY_CONCRETE, Blocks.STONE_BRICKS),
            new Palette(Blocks.TUFF_BRICKS, Blocks.POLISHED_TUFF, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS),
            new Palette(Blocks.SMOOTH_STONE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.STONE_BRICKS, Blocks.SMOOTH_STONE),
            new Palette(Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.GRAY_CONCRETE, Blocks.STONE_BRICKS),
    };

    /** Landmarks are concrete, stone and andesite only: no tuff, no brown or beige terracotta. */
    static final Palette[] LANDMARK_PALETTES = {
            new Palette(Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_STONE, Blocks.GRAY_CONCRETE, Blocks.STONE_BRICKS),
            new Palette(Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS),
            new Palette(Blocks.LIGHT_GRAY_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.STONE_BRICKS, Blocks.LIGHT_GRAY_CONCRETE),
    };

    @Override
    public void build(Builder b) {
        int kinds = Type.values().length, base = b.variant & 63, flags = b.variant >> 6;
        Type type = Type.values()[Math.floorMod(base, kinds)];
        boolean landmark = base >= kinds;
        int floors = (b.variant >> 8) & 7, spans = (b.variant >> 11) & 7, pitch = ((b.variant >> 14) & 1) != 0 ? 5 : 4;
        boolean low = (b.variant & LOW) != 0;
        int roof = (b.variant >> 16) & 3;
        int[] size = size(type, landmark);
        if (type == Type.SHOP_ROW && spans > 0) size = new int[]{rowWidth(spans, pitch), size[1], size[2]};
        Palette p = landmark ? LANDMARK_PALETTES[b.layout.nextInt(LANDMARK_PALETTES.length)] : PALETTES[b.layout.nextInt(PALETTES.length)];
        Decay d = new Decay(b, size[1], landmark ? 0.25 : 0.45);
        d.materials(p.wall, p.floor);
        d.shell(landmark);
        clearTrees(b, size[0], size[1], size[2]);
        int[] dims = {type.w, type.d};
        switch (type) {
            case APARTMENT -> dims = apartment(b, d, p, landmark, roof);
            case HOUSE -> dims = house(b, d, p);
            case WATER_TOWER -> waterTower(b, d, low);
            case SHOP_ROW -> dims = shopRow(b, d, p, floors, spans, pitch, roof);
            case OFFICE -> dims = office(b, d, p, landmark, roof);
            case OVERPASS -> { if (landmark) dims = coolingTower(b, d, p); else overpass(b, d); }
            case BILLBOARD -> billboard(b, d);
            case PYLON -> pylon(b, d, low);
            case RUBBLE -> { if (landmark) rubbleField(b, d, p); else rubble(b, d, 9, 9, 0); }
            case GAS_STATION -> gasStation(b, d, p, landmark);
            case BUS -> bus(b, d);
        }
        // Break edges and what fell, then decoration (growth, posters, signs), and last of all the pass that
        // removes whatever is left hanging, whole groups at a time. Nothing may be drawn after it.
        d.rebar();
        d.rubble();
        if ((flags & TREE) != 0) tree(b, d, p);
        d.overgrow(size[0], size[1], size[2]);
        posters(b, d, type, landmark, dims[0], dims[1], p, (flags & POSTER) != 0);
        d.cleanup(size[0], size[1], size[2]);
    }

    /**
     * Forty years of forest grows right up to a ruin, but not through its walls: trees standing on the
     * plot and 5 blocks around it are cut, and canopy left hanging from them is removed, so nothing hides
     * the building or floats. Trees that took root in a ruin (on concrete, not soil) are left standing.
     */
    static void clearTrees(Builder b, int w, int h, int d) {
        for (int x = -5; x < w + 5; x++)
            for (int z = -5; z < d + 5; z++)
                for (int y = -2; y < h + 12; y++)
                    if (b.get(x, y, z).is(BlockTags.LOGS) && wild(b, x, y, z)) b.set(x, y, z, s(Blocks.AIR));
        for (int x = -5; x < w + 5; x++)
            for (int z = -5; z < d + 5; z++)
                for (int y = 0; y < h + 14; y++)
                    if (b.get(x, y, z).is(BlockTags.LEAVES) && !CrashSite.nearLog(b, x, y, z)) b.set(x, y, z, s(Blocks.AIR));
    }

    /** Whether the log at (x, y, z) belongs to a wild tree: its trunk stands on soil, sand, air or canopy. */
    private static boolean wild(Builder b, int x, int y, int z) {
        int yy = y - 1;
        while (yy > y - 40 && b.get(x, yy, z).is(BlockTags.LOGS)) yy--;
        BlockState below = b.get(x, yy, z);
        return below.isAir() || below.canBeReplaced() || below.is(BlockTags.DIRT) || below.is(BlockTags.SAND)
                || below.is(BlockTags.LEAVES) || below.is(Blocks.MUD) || below.is(Blocks.MANGROVE_ROOTS)
                || below.is(Blocks.MUDDY_MANGROVE_ROOTS) || below.is(Blocks.SNOW_BLOCK) || below.is(Blocks.GRAVEL)
                || below.is(Blocks.STONE) || !below.getFluidState().isEmpty();
    }

    // ---------------------------------------------------------------- growth

    /** A tree that took root on a failed bay's break plate, 4-6 high with a round crown. */
    private void tree(Builder b, Decay d, Palette p) {
        int[] at = d.treeSpot();
        if (at == null) return;
        int x = at[0], y = at[1], z = at[2];
        boolean birch = b.noise(x, y, z, 99) < 0.4;
        BlockState log = s(birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG);
        BlockState leaf = s(birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
        int n = 4 + (int) (b.noise(x, y, z, 100) * 3);
        // Through the Decay, so the cleanup sees the trunk from every chunk the crown reaches into.
        d.putSolid(x, y - 1, z, s(p.floor));
        for (int k = 0; k < n; k++) d.putSolid(x, y + k, z, log);
        for (int dy = n - 2; dy <= n + 1; dy++) {
            int r = dy >= n ? 1 : 2;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (dx == 0 && dz == 0 && dy < n) continue;
                    boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
                    if (corner && (r == 1 ? dy == n + 1 : b.chance(x + dx, y + dy, z + dz, 101, 0.6))) continue;
                    if (b.get(x + dx, y + dy, z + dz).isAir()) d.putSolid(x + dx, y + dy, z + dz, leaf);
                }
        }
    }

    // ---------------------------------------------------------------- A4 posters

    /**
     * A4: Truce posters on ruin walls (A1.7), at eye level on the street front. Mostly the faded family;
     * now and then "Together", "In Seven Days" or "Breathe Easy". They promise "a world that works
     * together" and never say how. A cluster's landmark always carries one; {@code extra} adds another on
     * the street face, clear of any failed bay.
     */
    private void posters(Builder b, Decay d, Type type, boolean landmark, int w, int dep, Palette p, boolean extra) {
        double roll = landmark ? 0 : b.noise(0, 0, 0, 80);
        boolean faded = b.noise(0, 0, 0, 81) < 0.6;
        BlockState wall = s(p.wall);
        switch (type) {
            case APARTMENT -> {
                // Beside the entrance on the ground floor (front wall z = 0, facing out to -z).
                if (roll < 0.65) {
                    if (faded) b.poster(w / 2 - 3, 2, -1, Direction.NORTH, id("truce_family_faded"), 4, 3, wall);
                    else b.poster(w / 2 + 3, 2, -1, Direction.NORTH, id("truce_together"), 2, 3, wall);
                }
            }
            case OFFICE -> {
                // Beside the lobby doors.
                if (roll < 0.5) {
                    if (faded) b.poster(w / 2 - 3, 2, -1, Direction.NORTH, id("truce_family_faded"), 4, 3, wall);
                    else b.poster(w / 2 - 3, 2, -1, Direction.NORTH, id("truce_seven_days"), 3, 2, wall);
                }
            }
            case SHOP_ROW -> {
                // Pasted over the first shopfront, facing the street; now and then on the end wall too.
                if (roll < 0.75) b.poster(4, 2, -1, Direction.NORTH, id("truce_together"), 2, 3, wall);
                if (b.noise(0, 0, 0, 82) < 0.35)
                    b.poster(w, 2, 3, Direction.EAST, id(faded ? "truce_family_faded" : "truce_seven_days"), faded ? 4 : 3, faded ? 3 : 2, wall);
            }
            case HOUSE -> {
                if (roll < 0.35) b.poster(w / 2 - 1, 1, -1, Direction.NORTH, id("truce_breathe"), 2, 2, wall);
            }
            case BILLBOARD -> {
                // The billboard's face (z = 2) carries the full-size family, facing -z.
                b.poster(3, 8, 1, Direction.NORTH, id("truce_family_faded"), 4, 3, s(Blocks.LIGHT_GRAY_TERRACOTTA));
            }
            case GAS_STATION -> {
                if (roll < 0.7) b.poster(4, 2, 8, Direction.NORTH, id("truce_together"), 2, 3, wall);
            }
            case OVERPASS -> {
                if (landmark) b.poster(4, 2, -1, Direction.NORTH, id("truce_family_faded"), 4, 3, wall);
                else if (roll < 0.5) b.poster(3, 2, 3, Direction.NORTH, id("truce_breathe"), 2, 2, s(Blocks.LIGHT_GRAY_CONCRETE));
            }
            default -> { }
        }
        if (extra) streetPoster(b, d, w, wall);
    }

    /** One more poster on the street face (z = 0), first floor up if that bay stands, else at eye level. */
    private void streetPoster(Builder b, Decay d, int w, BlockState wall) {
        boolean together = b.noise(1, 0, 0, 83) < 0.5;
        int ph = together ? 3 : 2;
        for (int y : new int[]{6, 2})
            for (int x : new int[]{w - 3, 3, w / 2 + 4}) {
                if (x - 1 < 1 || x > w - 2) continue;
                boolean ok = true;
                for (int k = 0; k < 2 && ok; k++)
                    for (int v = -((ph - 1) / 2); v <= ph / 2; v++)
                        if (d.cut(x - k, y + v, 0) || d.cut(x - k, y + v, -1)) { ok = false; break; }
                if (!ok) continue;
                b.poster(x, y, -1, Direction.NORTH, id(together ? "truce_together" : "truce_breathe"), 2, ph, wall);
                return;
            }
    }

    static net.minecraft.resources.ResourceLocation id(String name) {
        return com.tmac2k.allclear.AllClear.id(name);
    }

    static BlockState s(Block block) {
        return block.defaultBlockState();
    }

    /** Clears the footprint (trees, terrain bumps) and lays a foundation so nothing floats. */
    static void site(Builder b, int w, int h, int depth, Block floor) {
        site(b, 0, 0, w, h, depth, floor);
    }

    static void site(Builder b, int x0, int z0, int w, int h, int depth, Block floor) {
        for (int x = x0; x < x0 + w; x++)
            for (int z = z0; z < z0 + depth; z++) {
                b.clearAbove(x, 0, z, h + 2);
                b.set(x, -1, z, s(floor));
                b.foundation(x, -1, z, s(Blocks.COBBLESTONE));
            }
    }

    /**
     * A lift overrun on the roof: a solid box filling one standing bay (pitch - 1 wide, 3 deep, 3 high),
     * never one cut by a failure, so the roofline steps instead of sprouting a spire.
     */
    private void roofBox(Builder b, Decay d, Palette p, int w, int dep, int h, int pitch) {
        int spans = (w - 1) / pitch, start = b.layout.nextInt(Math.max(1, spans));
        for (int t = 0; t < spans; t++) {
            int c = ((start + t) % spans) * pitch;
            boolean clear = true;
            for (int x = c - 1; x <= c + pitch + 1 && clear; x++)
                for (int z = 0; z < dep; z++) if (d.cut(x, h + 1, z)) { clear = false; break; }
            if (!clear) continue;
            for (int x = c + 1; x < c + pitch; x++)
                for (int z = dep / 2 - 1; z <= dep / 2 + 1; z++)
                    for (int y = h + 1; y <= h + 3; y++) d.frame(x, y, z, s(y == h + 3 ? p.trim : p.wall2));
            return;
        }
    }

    /**
     * The roof of a flat-roofed frame building (roof slab at y = h), one of four sets the cluster layout
     * deals out so no more than a third of a street shares one:
     * 0, a parapet and a lift overrun; 1, a parapet and a water tank on legs over a back bay;
     * 2, a cornice of upturned stairs along the front under a parapet 2 high, stepping up to 3 over the
     * middle third; 3, no parapet: the slab edge with a broken rail of bars, a plant room and a mast.
     * Every piece stands on the roof slab and none goes up over a failed bay.
     */
    private void roof(Builder b, Decay d, Palette p, int w, int dep, int h, int pitch, int set) {
        int y = h + 1;
        for (int x = 0; x < w; x++)
            for (int z = 0; z < dep; z++) {
                boolean edgeX = x == 0 || x == w - 1, edgeZ = z == 0 || z == dep - 1;
                if (!edgeX && !edgeZ) continue;
                if (set == 3) {
                    if (edgeX && edgeZ) d.frame(x, y, z, s(p.trim));
                    else if (b.noise(x, y, z, 30) > 0.3) d.put(x, y, z, s(Blocks.IRON_BARS));
                    continue;
                }
                d.frame(x, y, z, s(p.trim));
                if (set == 2 && z == 0) {
                    d.frame(x, y + 1, z, s(p.wall2));
                    if (Math.abs(x - (w - 1) / 2.0) <= w / 6.0) d.frame(x, y + 2, z, s(p.trim));
                }
            }
        switch (set) {
            case 0 -> roofBox(b, d, p, w, dep, h, pitch);
            case 1 -> roofTank(b, d, p, w, dep, h, pitch);
            case 2 -> {
                BlockState cornice = Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH)
                        .setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
                for (int x = 0; x < w; x++) d.frame(x, h, -1, cornice);
            }
            default -> roofPlant(b, d, p, w, dep, h, pitch);
        }
    }

    /** The first standing bay (in a random turn) whose roof from x0..x1, z0..z1 is clear of every failure up to y1. */
    private int clearBay(Builder b, Decay d, int w, int pitch, int z0, int z1, int y0, int y1) {
        int spans = Math.max(1, (w - 1) / pitch), start = b.layout.nextInt(spans);
        for (int t = 0; t < spans; t++) {
            int c = ((start + t) % spans) * pitch;
            boolean clear = true;
            for (int x = c; x <= c + pitch && clear; x++)
                for (int z = z0; z <= z1 && clear; z++)
                    for (int y = y0 - 1; y <= y1; y++) if (d.cut(x, y, z)) { clear = false; break; }
            if (clear) return c;
        }
        return -1;
    }

    /** A water tank 3 x 3 x 3 on four legs 2 high over a back bay, a band at its middle course. */
    private void roofTank(Builder b, Decay d, Palette p, int w, int dep, int h, int pitch) {
        int tz = dep >= 8 ? dep - 4 : dep / 2;
        int c = clearBay(b, d, w, pitch, tz - 1, tz + 1, h, h + 6);
        if (c < 0) return;
        int tx = Math.min(w - 3, c + pitch / 2 + 1);
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                boolean leg = dx != 0 && dz != 0;
                if (leg) for (int y = h + 1; y <= h + 2; y++) d.frame(tx + dx, y, tz + dz, s(p.wall2));
                for (int y = h + 3; y <= h + 5; y++) d.frame(tx + dx, y, tz + dz, s(y == h + 4 ? p.trim : Blocks.POLISHED_ANDESITE));
            }
        d.frame(tx, h + 6, tz, s(Blocks.POLISHED_ANDESITE_SLAB));
    }

    /** A plant room 2 high over the front of one bay, a mast of bars on it, and two vent units at the back. */
    private void roofPlant(Builder b, Decay d, Palette p, int w, int dep, int h, int pitch) {
        int z1 = Math.min(dep - 3, 4);
        int c = clearBay(b, d, w, pitch, 1, z1, h, h + 3);
        if (c < 0) return;
        for (int x = c + 1; x < c + pitch && x < w - 1; x++)
            for (int z = 1; z <= z1; z++)
                for (int y = h + 1; y <= h + 3; y++) d.frame(x, y, z, s(y == h + 3 ? p.trim : p.wall));
        int mx = c + 2;
        for (int y = h + 4; y <= h + 8; y++) d.putSolid(mx, y, 2, s(Blocks.IRON_BARS));
        for (int x = c + 1; x <= c + 2 && x < w - 1; x++)
            if (!d.cut(x, h + 1, dep - 3)) d.frame(x, h + 1, dep - 3, s(p.trim));
    }

    // ---------------------------------------------------------------- buildings

    /**
     * A slab block of flats, columns every 5: a landmark is 31 long, 13-14 deep and 10-12 floors (40-48
     * high), a satellite 21-26 long and 5-8 floors. Paired windows between piers, floor plates showing as
     * bands, a continuous parapet and a lift overrun on the roof.
     */
    private int[] apartment(Builder b, Decay d, Palette p, boolean landmark, int roof) {
        int pitch = 5, spans = landmark ? 6 : 4 + b.layout.nextInt(2);
        int w = spans * pitch + 1, dep = landmark ? 13 + b.layout.nextInt(2) : 12;
        int floors = landmark ? 10 + b.layout.nextInt(3) : 5 + b.layout.nextInt(4), h = floors * 4;
        d.bays(0, 0, w, dep, 4, floors, pitch, landmark ? 1 + b.layout.nextInt(2) : 1 + b.layout.nextInt(3), landmark);
        if (!landmark && b.layout.nextInt(3) == 0) d.softStory(0, 0, w, dep, 4, pitch);
        site(b, w, h + 4, dep, p.floor);
        for (int y = 0; y <= h + 1; y++)
            for (int x = 0; x < w; x++)
                for (int z = 0; z < dep; z++) {
                    boolean edgeX = x == 0 || x == w - 1, edgeZ = z == 0 || z == dep - 1, edge = edgeX || edgeZ;
                    if (y == h + 1) continue;                                              // the roof (parapet and all) comes after
                    boolean door = z == 0 && Math.abs(x - w / 2) <= 1 && y <= 2;
                    if (y % 4 == 0) {
                        if (y > 0) {                                     // floor slabs: the edge is frame
                            if (edge) d.frame(x, y, z, s(p.floor));
                            else d.put(x, y, z, s(p.floor));
                        } else if (edge && !door) d.frame(x, 0, z, s(p.trim));   // plinth course
                        continue;
                    }
                    if (!edge || door) continue;
                    boolean corner = edgeX && edgeZ;
                    boolean pier = corner || (edgeZ ? x % pitch == 0 : z % 4 == 0);
                    if (pier) { d.frame(x, y, z, s(p.wall2)); continue; }
                    int m = edgeZ ? x % pitch : z % 4;
                    boolean window = (y % 4 == 2 || y % 4 == 3) && (edgeZ ? m == 2 || m == 3 : m == 2);
                    if (window) d.window(x, y, z, edgeZ ? Direction.Axis.X : Direction.Axis.Z);
                    else d.put(x, y, z, s(p.wall));
                }
        // A stairwell in the corner: slabs, low then high, each against both corner walls (never hung in the air).
        for (int y = 1; y < h; y++)
            d.put(1, y, 1, Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, y % 2 == 0 ? SlabType.TOP : SlabType.BOTTOM));
        roof(b, d, p, w, dep, h, pitch, roof);
        return new int[]{w, dep};
    }

    private int[] house(Builder b, Decay d, Palette p) {
        int w = 7 + b.layout.nextInt(3), dep = 7 + b.layout.nextInt(3);
        int h = 7;
        // One run of the roof (3 tiles along the ridge, on one pitch) has fallen in, not tiles here and there.
        int caveSide = b.layout.nextInt(2), cave0 = 1 + b.layout.nextInt(Math.max(1, dep - 4));
        site(b, w, h + 4, dep, p.floor);
        for (int y = 0; y <= h; y++)
            for (int x = 0; x < w; x++)
                for (int z = 0; z < dep; z++) {
                    boolean edge = x == 0 || x == w - 1 || z == 0 || z == dep - 1;
                    if (y == 4 && !edge) { d.put(x, y, z, s(Blocks.SPRUCE_PLANKS)); continue; }
                    if (!edge) continue;
                    boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == dep - 1);
                    if (z == 0 && x == w / 2 && y <= 2) continue;                       // doorway
                    boolean window = !corner && (y == 2 || y == 6) && ((x + z) % 3 == 1);
                    if (window) d.window(x, y, z, (z == 0 || z == dep - 1) ? Direction.Axis.X : Direction.Axis.Z);
                    else if (corner) d.frame(x, y, z, s(p.wall2));
                    else d.put(x, y, z, s(p.wall));
                }
        // Pitched roof of tuff bricks (nothing in a ruin is darker than tuff); each course rests on tiles under it.
        for (int i = 0; i <= w / 2; i++)
            for (int z = -1; z <= dep; z++) {
                int y = h + 1 + i;
                boolean caved = i > 0 && z >= cave0 && z < cave0 + 3;
                if (i > 0) {
                    if (!(caved && caveSide == 0)) d.put(i, y - 1, z, s(Blocks.TUFF_BRICKS));
                    if (!(caved && caveSide == 1)) d.put(w - 1 - i, y - 1, z, s(Blocks.TUFF_BRICKS));
                }
                if (!(caved && caveSide == 0)) d.put(i, y, z, Blocks.TUFF_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                if (!(caved && caveSide == 1)) d.put(w - 1 - i, y, z, Blocks.TUFF_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
            }
        for (int y = 0; y <= h + 3; y++) d.frame(w - 2, y, dep - 2, s(Blocks.STONE_BRICKS));   // chimney
        dayOfRest(b, d, w, dep);
        return new int[]{w, dep};
    }

    /**
     * The house as it was left on the seventh day: the beds made up for the day of rest, a calendar
     * crossed off to day six, the front door standing open where they all went out into the night. In
     * most yards, rough graves the Restless dug for the ones who never woke, each with a pot left on it.
     * Restless come back to these at dawn ({@code MournGoal}).
     */
    private void dayOfRest(Builder b, Decay d, int w, int dep) {
        // Two beds against the back wall, heads to the wall, made up.
        Settlement.House.bed(b, 1, 0, dep - 3, Direction.SOUTH, Blocks.WHITE_BED);
        Settlement.House.bed(b, 3, 0, dep - 3, Direction.SOUTH, b.chance(3, 0, 1, 151, 0.5) ? Blocks.LIGHT_GRAY_BED : Blocks.WHITE_BED);
        // The front door, swung wide open.
        var door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, true);
        d.raw(w / 2, 0, 0, door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
        d.raw(w / 2, 1, 0, door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        // The calendar: a board propped in the front corner, facing into the room.
        d.raw(w - 2, 0, 1, Blocks.BIRCH_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.StandingSignBlock.ROTATION, 0));
        String[][] calendars = {
                {"SEVEN DAYS", "1 2 3 4 5 6 7", "x x x x x x", "day of rest!"},
                {"TRUCE WEEK", "|||| |", "", "sun: rest"},
                {"MOM: DAY 6", "calm calm calm", "tmrw = rest", "stay home x"}};
        Settlement.signText(b, w - 2, 0, 1, net.minecraft.world.item.DyeColor.BLACK, calendars[Math.floorMod(b.variant + w + dep, calendars.length)]);
        // Graves out the back, in most yards.
        if (!b.chance(0, 0, 0, 152, 0.65)) return;
        int graves = 1 + (int) (b.noise(0, 1, 0, 153) * 3);
        for (int i = 0; i < graves; i++) grave(b, 1 + i * 2, dep + 1, i);
    }

    /** A rough grave dug by hand: a mound of turned earth, a broken-stone marker, a pot and a flower left on it. */
    static void grave(Builder b, int x, int z, int i) {
        if (!b.columnInChunk(x, z) || !b.columnInChunk(x, z + 2)) return;
        int g = b.ground(x, z + 1);
        if (Math.abs(b.ground(x, z) - g) > 1 || Math.abs(b.ground(x, z + 2) - g) > 1) return;
        for (int dz = 0; dz <= 2; dz++) b.clearAbove(x, g, z + dz, 3);
        b.set(x, g - 1, z + 1, s(Blocks.COARSE_DIRT));
        b.set(x, g - 1, z + 2, s(Blocks.ROOTED_DIRT));
        b.set(x, g, z, s(i % 2 == 0 ? Blocks.MOSSY_COBBLESTONE_WALL : Blocks.COBBLESTONE_WALL));
        b.set(x, g, z + 1, s(Blocks.DECORATED_POT));
        b.set(x, g, z + 2, s(new Block[]{Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER}[i % 3]));
    }

    private void waterTower(Builder b, Decay d, boolean low) {
        // A3.6: a concrete tank on four legs round a central riser shaft, with a faded cyan band. Ring beams
        // tie the legs every 4 and struts tie them to the shaft, so it reads as a tower, not a box on legs.
        int legs = low ? 5 + b.layout.nextInt(2) : 9 + b.layout.nextInt(4);
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) b.clearAbove(x, 0, z, legs + 8);
        for (int[] c : new int[][]{{1, 1}, {7, 1}, {1, 7}, {7, 7}}) {
            b.foundation(c[0], 0, c[1], s(Blocks.COBBLESTONE));
            for (int y = 0; y < legs; y++) d.frame(c[0], y, c[1], s(Blocks.GRAY_CONCRETE));
        }
        for (int x = 3; x <= 5; x++)                                               // the riser shaft
            for (int z = 3; z <= 5; z++) {
                b.foundation(x, 0, z, s(Blocks.COBBLESTONE));
                for (int y = 0; y < legs; y++)
                    if (!(x == 4 && z == 3 && y >= 1 && y <= 2)) d.putSolid(x, y, z, s(Blocks.LIGHT_GRAY_CONCRETE));   // a hatch
            }
        for (int y = 3; y < legs; y += 4)                                          // ring beams and struts
            for (int i = 2; i <= 6; i++) {
                d.putSolid(i, y, 1, s(Blocks.POLISHED_ANDESITE));
                d.putSolid(i, y, 7, s(Blocks.POLISHED_ANDESITE));
                d.putSolid(1, y, i, s(Blocks.POLISHED_ANDESITE));
                d.putSolid(7, y, i, s(Blocks.POLISHED_ANDESITE));
                if (i == 2 || i == 6) {
                    d.putSolid(4, y, i, s(Blocks.POLISHED_ANDESITE));
                    d.putSolid(i, y, 4, s(Blocks.POLISHED_ANDESITE));
                }
            }
        for (int y = legs; y < legs + 6; y++)
            for (int x = 0; x < 9; x++)
                for (int z = 0; z < 9; z++) {
                    double r = Math.hypot(x - 4, z - 4);
                    if (r > 4.3) continue;
                    boolean shell = r > 3.3 || y == legs || y == legs + 5;
                    if (!shell) continue;
                    d.put(x, y, z, s(y == legs + 2 ? Blocks.CYAN_TERRACOTTA : Blocks.LIGHT_GRAY_CONCRETE));
                }
    }

    /**
     * Street infill: a 2-6 storey block 9-21 wide and 9-10 deep, columns every 4-5, built tight to the
     * sidewalk. Each bay has a shopfront on the ground floor (a riser, display windows, a door, a fascia
     * band), punched windows above, blank party walls at the ends and a continuous parapet. The layout
     * may fix the storeys, bays and pitch (so a street wall closes up and steps toward its landmark);
     * otherwise 2-4 storeys of 2-3 bays.
     */
    private int[] shopRow(Builder b, Decay d, Palette p, int floorsSet, int spansSet, int pitchSet, int roof) {
        int pitch = 4 + b.layout.nextInt(2), spans = 2 + b.layout.nextInt(2);
        if (spansSet > 0) { spans = spansSet; pitch = pitchSet; }
        int w = rowWidth(spans, pitch), dep = 9 + b.layout.nextInt(2), floors = 2 + b.layout.nextInt(3);
        if (floorsSet > 0) floors = floorsSet;
        int h = floors * 4;
        d.bays(0, 0, w, dep, 4, floors, pitch, 1, false);
        if (spans >= 3 && b.layout.nextInt(3) == 0) d.softStory(0, 0, w, dep, 4, pitch);
        site(b, w, h + 3, dep, p.floor);
        int door = pitch / 2;
        for (int y = 0; y <= h + 1; y++)
            for (int x = 0; x < w; x++)
                for (int z = 0; z < dep; z++) {
                    boolean edgeX = x == 0 || x == w - 1, edgeZ = z == 0 || z == dep - 1, edge = edgeX || edgeZ;
                    if (y == h + 1) continue;                                              // the roof comes after
                    if (y % 4 == 0 && y > 0) {
                        if (edge) d.frame(x, y, z, s(p.floor));
                        else d.put(x, y, z, s(p.floor));
                        continue;
                    }
                    if (!edge) continue;
                    if (edgeX) {                                                       // party walls
                        if (edgeZ) d.frame(x, y, z, s(p.wall2));
                        else d.put(x, y, z, s(p.wall));
                        continue;
                    }
                    int m = x % pitch;
                    if (m == 0) { d.frame(x, y, z, s(p.wall2)); continue; }             // columns
                    if (y < 4) {
                        if (y == 3) { d.put(x, y, z, s(p.trim)); continue; }            // fascia band
                        if (z == 0) {                                                  // the shopfront
                            if (m == door) continue;                                   // door
                            if (y == 0) d.put(x, y, z, s(p.wall2));                     // riser
                            else d.window(x, y, z, Direction.Axis.X);                   // display window
                        } else if (x == door && y <= 2) {
                            // the back door of the first shop
                        } else if (y == 2 && m == door) d.window(x, y, z, Direction.Axis.X);
                        else d.put(x, y, z, s(p.wall));
                        continue;
                    }
                    boolean window = (y % 4 == 2 || y % 4 == 3) && (pitch == 4 ? m == 1 || m == 3 : m == 2 || m == 3);
                    if (window) d.window(x, y, z, Direction.Axis.X);
                    else d.put(x, y, z, s(p.wall));
                }
        // Counters inside each shop.
        for (int x = 1; x < w - 1; x++) if (x % pitch != 0 && x % pitch != door) d.put(x, 0, dep - 3, s(Blocks.SPRUCE_SLAB));
        roof(b, d, p, w, dep, h, pitch, roof);
        return new int[]{w, dep};
    }

    /**
     * An office tower on a square plan with columns every 5 or 6: a landmark is 16 or 19 wide and 10-12
     * floors (40-48 high), a satellite 16 wide and 6-9 floors. Solid spandrels between window bands,
     * a lobby, a continuous parapet and a lift overrun.
     */
    private int[] office(Builder b, Decay d, Palette p, boolean landmark, int roof) {
        int w = landmark && b.layout.nextBoolean() ? 19 : 16, pitch = w == 19 ? 6 : 5;
        int floors = landmark ? 10 + b.layout.nextInt(3) : 6 + b.layout.nextInt(4), h = floors * 4;
        d.bays(0, 0, w, w, 4, floors, pitch, landmark ? 1 + b.layout.nextInt(2) : 1 + b.layout.nextInt(3), landmark);
        if (!landmark && b.layout.nextInt(3) == 0) d.softStory(0, 0, w, w, 4, pitch);
        site(b, w, h + 4, w, p.floor);
        for (int y = 0; y <= h + 1; y++)
            for (int x = 0; x < w; x++)
                for (int z = 0; z < w; z++) {
                    boolean colX = x % pitch == 0 || x == w - 1, colZ = z % pitch == 0 || z == w - 1;
                    boolean edge = x == 0 || x == w - 1 || z == 0 || z == w - 1;
                    if (y == h + 1) continue;                                          // the roof comes after
                    boolean lobby = z == 0 && Math.abs(x - w / 2) <= 1 && y <= 2;
                    if (y % 4 == 0) {
                        if (y > 0) {
                            if (edge || (colX && colZ)) d.frame(x, y, z, s(p.floor));
                            else d.put(x, y, z, s(p.floor));
                        } else if (edge && !lobby) d.frame(x, 0, z, s(p.trim));
                        continue;
                    }
                    if (lobby) continue;
                    if (colX && colZ && (edge || (x % (2 * pitch) == 0 && z % (2 * pitch) == 0))) { d.frame(x, y, z, s(p.wall2)); continue; }
                    if (!edge) continue;
                    if (y % 4 == 1) d.put(x, y, z, s(p.wall));                           // spandrel
                    else d.window(x, y, z, (z == 0 || z == w - 1) ? Direction.Axis.X : Direction.Axis.Z);
                }
        roof(b, d, p, w, w, h, pitch, roof);
        return new int[]{w, w};
    }

    /**
     * A plain concrete block at (x0, z0), w x dep, {@code floors} storeys of 4: window bands, piers every
     * 4, a 2-wide door in the front (z0) face at {@code doorX} (local to the block), a flat roof behind a
     * continuous parapet.
     */
    private void block(Builder b, Decay d, Palette p, int x0, int z0, int w, int dep, int floors, int doorX) {
        int h = floors * 4;
        site(b, x0, z0, w, h + 2, dep, p.floor);
        for (int y = 0; y <= h + 1; y++)
            for (int x = 0; x < w; x++)
                for (int z = 0; z < dep; z++) {
                    boolean edgeX = x == 0 || x == w - 1, edgeZ = z == 0 || z == dep - 1, edge = edgeX || edgeZ;
                    int X = x0 + x, Z = z0 + z;
                    if (y == h + 1) { if (edge) d.frame(X, y, Z, s(p.trim)); continue; }
                    if (z == 0 && (x == doorX || x == doorX + 1) && y <= 2) continue;
                    if (y % 4 == 0) {
                        if (y == 0 && !edge) continue;
                        if (edge) d.frame(X, y, Z, s(y == 0 || y == h ? p.trim : p.floor));
                        else d.put(X, y, Z, s(p.floor));
                        continue;
                    }
                    if (!edge) continue;
                    boolean corner = edgeX && edgeZ;
                    int along = edgeZ ? x : z;
                    if (!corner && y % 4 == 2 && along % 2 == 1) d.window(X, y, Z, edgeZ ? Direction.Axis.X : Direction.Axis.Z);
                    else if (corner || along % 4 == 0) d.frame(X, y, Z, s(p.wall2));
                    else d.put(X, y, Z, s(p.wall));
                }
    }

    /**
     * The infrastructure landmark: a hollow cooling tower 58-62 high, three times the tallest thing round
     * it (the cluster builds its neighbours {@link #LOW}). A true hyperboloid you can read at a glance:
     * r(y) = rw * sqrt(1 + ((y - yw) / a)^2) with the waist yw at 0.75 of the height, the foot rb 15-16,
     * the waist 0.62 rb (6 blocks in from the foot) and the rim 0.70 rb (a separate a above the waist so
     * the top flares back out to exactly that), with a one-block lip turned out at the rim.
     * Cool grey only: the shell is ONE base block (light gray concrete or smooth stone, by tower), 1-2
     * thick and closed, with andesite only in 1-high horizontal pour bands every 6 courses: no per-block
     * mixing (that read as camouflage). Nothing vertical but 4-6 short gray concrete rain streaks, 1-3
     * long, right under the lip. It stands on a 5-high band of 8-10 pairs of 2-wide diagonal stone-brick
     * legs under a stone-brick ring beam, the dark inside showing through the open gap under the shell;
     * round it a 12-block apron of stone and andesite paving in 4 x 4 slabs (no soil, so nothing grows
     * on it). One irregular collapse breach takes the rim on the side facing the town (local -z, turned a
     * little to +x so what fell clears the control building), never narrower than 3, and what fell lies in
     * low heaps outside its foot. In front, a flat brutalist control building at the street and a gantry
     * over a transformer.
     */
    private int[] coolingTower(Builder b, Decay d, Palette p) {
        int top = 58 + b.layout.nextInt(5), legs = 5, yw = (int) Math.round(top * 0.75);
        double rb = 15 + b.layout.nextInt(2), rw = 0.62 * rb, rTop = 0.70 * rb;
        double aLo = (yw - legs) / Math.sqrt((rb / rw) * (rb / rw) - 1);
        double aHi = (top - 1 - yw) / Math.sqrt((rTop / rw) * (rTop / rw) - 1);
        double ox = 24, oz = 14 + rb, rl = rb, apron = rb + 12;
        Block base = b.layout.nextBoolean() ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.SMOOTH_STONE;
        double breachA = -Math.PI / 2 + 0.35 + b.layout.nextDouble() * 0.3;
        double breachW = 9 + b.layout.nextInt(4);
        int breachY = (int) Math.round(top * 0.78);
        // Rain streaks: 4-6, 1-3 long, under the lip, at irregular angles.
        int nStreak = 4 + b.layout.nextInt(3);
        double[][] streaks = new double[nStreak][];
        for (int i = 0; i < nStreak; i++)
            streaks[i] = new double[]{b.layout.nextDouble() * 2 * Math.PI - Math.PI, 1 + b.layout.nextInt(3)};
        d.materials(base, Blocks.ANDESITE);                                      // what falls is the shell
        d.apron(ox, oz, apron);
        int xa = (int) Math.floor(ox - apron - 1), xb = (int) Math.ceil(ox + apron + 1), za = (int) Math.floor(oz - apron - 1), zb = (int) Math.ceil(oz + apron + 1);
        // The apron, before anything else stands: cleared and paved in 4 x 4 slabs of stone, smooth stone
        // and andesite, a little moss carpet in the joints; inside the ring, the dry basin's floor.
        for (int x = xa; x <= xb; x++)
            for (int z = za; z <= zb; z++) {
                double dist = Math.hypot(x - ox, z - oz);
                if (dist > apron) continue;
                b.clearAbove(x, 0, z, top + 3);
                BlockState floor;
                if (dist < rl - 1.5) floor = s(b.pick(x, -1, z, 36, Blocks.COARSE_DIRT, Blocks.TUFF, Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.MOSS_BLOCK));
                else floor = s(b.pick(Math.floorDiv(x, 4), 3, Math.floorDiv(z, 4), 35, Blocks.SMOOTH_STONE, Blocks.STONE, Blocks.ANDESITE,
                        Blocks.SMOOTH_STONE, Blocks.STONE));
                b.set(x, -1, z, floor);
                b.foundation(x, -1, z, s(Blocks.COBBLESTONE));
                boolean joint = Math.floorMod(x, 4) == 0 || Math.floorMod(z, 4) == 0;
                if (dist >= rl + 1 && joint && b.chance(x, 0, z, 37, 0.07)) b.set(x, 0, z, s(Blocks.MOSS_CARPET));
            }
        d.bays(0, 0, 13, 7, 4, 2, 4, 1, false);
        block(b, d, p, 0, 0, 13, 7, 2, 6);
        for (int x = 2; x <= 5; x++)                                              // roof plant, low and wide
            for (int z = 2; z <= 4; z++)
                for (int y = 9; y <= 10; y++) d.frame(x, y, z, s(p.wall2));
        // The legs stand on the ring beam's radius, so each course of the lattice sits on the one below;
        // diagonals 2 wide, an exact number (8-10) of leg pairs round the ring so the pattern closes on itself.
        int period = 2 * legs + 2, units = (int) Math.max(8, Math.min(10, Math.round(2 * Math.PI * rl / period)));
        for (int y = 0; y < top; y++) {
            boolean leg = y < legs, rim = y == top - 1;
            double r = leg ? rl : shellRadius(y, yw, rw, aLo, aHi);
            for (int x = xa; x <= xb; x++)
                for (int z = za; z <= zb; z++) {
                    double dist = Math.hypot(x - ox, z - oz);
                    if (dist > r + (rim ? 1.05 : 0)) continue;
                    boolean lip = dist > r;
                    boolean edge = !lip && (Math.hypot(x + 1 - ox, z - oz) > r || Math.hypot(x - 1 - ox, z - oz) > r
                            || Math.hypot(x - ox, z + 1 - oz) > r || Math.hypot(x - ox, z - 1 - oz) > r);
                    if (!lip && !edge && dist <= r - 1.5) continue;                   // hollow
                    double a = Math.atan2(z - oz, x - ox);
                    if (leg) {
                        int u = (int) Math.floor((a + Math.PI) / (2 * Math.PI) * units * period);
                        if (Math.floorMod(u - y, period) >= 2 && Math.floorMod(u + y, period) >= 2) continue;
                        if (y == 0) b.foundation(x, 0, z, s(Blocks.COBBLESTONE));
                        d.raw(x, y, z, s(Blocks.STONE_BRICKS));
                        continue;
                    }
                    if (breached(b, y, a, r, breachA, breachW, breachY, top)) continue;
                    d.raw(x, y, z, s(shellBlock(y, a, r, legs, top, lip, base, streaks)));
                }
        }
        // A few bars of rebar left standing on the breach's ragged edge.
        for (int y = breachY - 1; y < top - 1; y++) {
            double r = shellRadius(y + 1, yw, rw, aLo, aHi);
            for (int x = xa; x <= xb; x++)
                for (int z = za; z <= zb; z++) {
                    double dist = Math.hypot(x - ox, z - oz);
                    if (dist > r + 0.5 || dist < r - 2.5 || !b.chance(x, y, z, 47, 0.2)) continue;
                    if (!breached(b, y + 1, Math.atan2(z - oz, x - ox), r, breachA, breachW, breachY, top)) continue;
                    BlockState under = b.get(x, y, z);
                    if (under.isAir() || under.is(Blocks.IRON_BARS) || !b.get(x, y + 1, z).isAir()) continue;
                    b.set(x, y + 1, z, s(Blocks.IRON_BARS));
                }
        }
        // What fell out of the breach: low heaps outside its foot in the fall direction, a few blocks
        // thrown further out, and a smaller heap inside.
        double fx = Math.cos(breachA), fz = Math.sin(breachA);
        d.heap(ox + fx * (rb + 4), oz + fz * (rb + 4), 5, 3);
        d.heap(ox + fx * (rb + 9), oz + fz * (rb + 9), 2, 1.5);
        d.heap(ox + fx * (rb - 5), oz + fz * (rb - 5), 3, 2);
        // Gantry over a transformer, on a gravel pad beside the control building.
        for (int x = 15; x <= 23; x++)
            for (int z = 0; z <= 4; z++) {
                b.clearAbove(x, 0, z, 14);
                b.set(x, -1, z, s(Blocks.GRAVEL));
                b.foundation(x, -1, z, s(Blocks.COBBLESTONE));
            }
        BlockState steel = s(Blocks.POLISHED_ANDESITE);
        for (int x : new int[]{16, 21})
            for (int z : new int[]{0, 4})
                for (int y = 0; y <= 10; y++) d.frame(x, y, z, steel);
        for (int z = 0; z <= 4; z++) { d.frame(16, 11, z, steel); d.frame(21, 11, z, steel); }
        for (int x = 17; x <= 20; x++) { d.frame(x, 11, 0, steel); d.frame(x, 11, 4, steel); }
        for (int y = 9; y <= 10; y++) { d.putSolid(18, y, 0, s(Blocks.CHAIN)); d.putSolid(19, y, 4, s(Blocks.CHAIN)); }   // insulators
        for (int x = 17; x <= 20; x++)
            for (int z = 1; z <= 3; z++) {
                d.frame(x, 0, z, s(Blocks.GRAY_CONCRETE));
                d.frame(x, 1, z, s(Blocks.GRAY_CONCRETE));
                d.put(x, 2, z, s(Blocks.POLISHED_ANDESITE));
            }
        return new int[]{13, 7};
    }

    /**
     * The shell's radius at height y: one hyperboloid r = rw * sqrt(1 + ((y - yw) / a)^2), with
     * {@code aLo} below the waist (foot radius at the ring beam) and {@code aHi} above it (rim radius).
     */
    static double shellRadius(int y, int yw, double rw, double aLo, double aHi) {
        double t = (y - yw) / (y < yw ? aLo : aHi);
        return rw * Math.sqrt(1 + t * t);
    }

    /**
     * The tower's shell at height y and angle a (radius r): the ring beam over the legs in stone bricks;
     * gray concrete rain streaks (one block wide, 1-3 long) right under the lip; andesite in a 1-high pour
     * band every 6 courses; everywhere else, and the lip, the one base block.
     */
    private static Block shellBlock(int y, double a, double r, int legs, int top, boolean lip, Block base, double[][] streaks) {
        if (y == legs) return Blocks.STONE_BRICKS;
        if (lip) return base;
        int k = top - 2 - y;
        for (double[] st : streaks)
            if (k >= 0 && k < st[1] && Math.abs(Math.IEEEremainder(a - st[0], 2 * Math.PI)) * r < 0.55) return Blocks.GRAY_CONCRETE;
        if ((y - legs) % 6 == 0) return Blocks.ANDESITE;
        return base;
    }

    /**
     * Whether the collapse breach has taken the shell at height y and angle a (radius r): a rounded bite
     * out of the rim, its half-width growing as the square root of the height above {@code breachY} to
     * {@code breachW} / 2 at the rim, each side ragged by up to a block in runs of two courses, and never
     * cut narrower than 3 (no slot).
     */
    private static boolean breached(Builder b, int y, double a, double r, double breachA, double breachW, int breachY, int top) {
        if (y < breachY) return false;
        double off = Math.IEEEremainder(a - breachA, 2 * Math.PI) * r;
        double t = (y - breachY + 1) / (double) Math.max(1, top - breachY);
        double hw = breachW / 2 * Math.sqrt(Math.min(1, t)) + (b.noise(y / 2, off < 0 ? 0 : 1, 0, 33) - 0.5) * 2.0;
        return hw >= 1.5 && Math.abs(off) < hw;
    }

    private void overpass(Builder b, Decay d) {
        int deckY = 7 + b.layout.nextInt(3), len = 24, broken = 14 + b.layout.nextInt(8);
        for (int z : new int[]{4, 19}) {
            for (int x = 1; x <= 4; x++) {
                b.foundation(x, 0, z, s(Blocks.COBBLESTONE));
                for (int y = 0; y < deckY; y++) d.frame(x, y, z, s(Blocks.LIGHT_GRAY_CONCRETE));
            }
        }
        for (int z = 0; z < len; z++) {
            if (z > broken) continue;                                              // the far end has fallen
            boolean lamp = z % 8 == 2;
            for (int x = 0; x < 6; x++) {
                boolean edge = x == 0 || x == 5;
                // The parapet edge (and the lamp's footing) are frame; the deck between loses the odd block.
                if (edge) d.frame(x, deckY, z, s(Blocks.GRAY_CONCRETE));
                else d.put(x, deckY, z, s(Blocks.ANDESITE));
                if (edge && lamp && x == 0) d.putSolid(x, deckY + 1, z, s(Blocks.ANDESITE_WALL));
                else if (edge) d.put(x, deckY + 1, z, s(Blocks.ANDESITE_WALL));
            }
            if (lamp) {                                                            // dead lamp posts, on their footing
                d.putSolid(0, deckY + 2, z, s(Blocks.IRON_BARS));
                d.putSolid(0, deckY + 3, z, s(Blocks.IRON_BARS));
            }
        }
        for (int x = 1; x <= 4; x += 3)                                            // rebar out of the break, where the deck holds
            if (solid(b, x, deckY, broken)) d.putSolid(x, deckY, broken + 1, s(Blocks.IRON_BARS));
        rubble(b, d, 6, 6, broken + 1);                                           // what fell
    }

    /** Whether (x, y, z) holds something solid (false outside the chunk being drawn). */
    static boolean solid(Builder b, int x, int y, int z) {
        BlockState st = b.get(x, y, z);
        return !st.isAir() && !st.canBeReplaced() && !st.is(Blocks.IRON_BARS) && !st.is(Blocks.CHAIN);
    }

    private void billboard(Builder b, Decay d) {
        // Two solid steel posts behind the board (z = 3) on concrete footings, a knee brace between them, a
        // board 5 high (z = 2) bolted to the posts, a catwalk along its foot (z = 1). Bars would read as
        // nothing from a distance, leaving the board hanging in the air.
        BlockState steel = s(Blocks.POLISHED_ANDESITE);
        for (int x : new int[]{1, 6}) {
            b.clearAbove(x, 0, 3, 11);
            b.foundation(x, 0, 3, s(Blocks.COBBLESTONE));
            d.putSolid(x, 0, 3, s(Blocks.GRAY_CONCRETE));
            for (int y = 1; y < 10; y++) d.putSolid(x, y, 3, steel);
        }
        for (int x = 2; x <= 5; x++) d.putSolid(x, 4, 3, s(Blocks.POLISHED_ANDESITE_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
        // The board's face: sun-bleached panels of wool and terracotta in strips 2 high, unlit.
        Block[] faded = {Blocks.LIGHT_GRAY_WOOL, Blocks.WHITE_TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.WHITE_WOOL};
        for (int x = 0; x < 8; x++)
            for (int y = 5; y < 10; y++) d.putSolid(x, y, 2, s(b.pick(Math.floorDiv(x, 2), Math.floorDiv(y, 2), 2, 47, faded)));
        for (int x = 0; x < 8; x++) d.putSolid(x, 5, 1, s(Blocks.SPRUCE_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
    }

    private void pylon(Builder b, Decay d, boolean low) {
        int h = low ? 11 + b.layout.nextInt(2) : 16 + b.layout.nextInt(7);
        for (int y = 0; y < h; y++) {
            int inset = y * 2 / h;                                                 // tapers toward the top
            for (int[] c : new int[][]{{inset, inset}, {5 - inset, inset}, {inset, 5 - inset}, {5 - inset, 5 - inset}}) {
                if (y == 0) b.foundation(c[0], 0, c[1], s(Blocks.COBBLESTONE));
                d.putSolid(c[0], y, c[1], s(Blocks.IRON_BARS));   // the legs stand whole: a broken pylon still connects
            }
            if (y % 5 == 4 || y == h - 1) for (int i = inset; i <= 5 - inset; i++) {   // braces; a full ring at the top
                d.putSolid(i, y, inset, s(Blocks.IRON_BARS));
                d.putSolid(i, y, 5 - inset, s(Blocks.IRON_BARS));
                if (y == h - 1) {
                    d.putSolid(inset, y, i, s(Blocks.IRON_BARS));
                    d.putSolid(5 - inset, y, i, s(Blocks.IRON_BARS));
                }
            }
        }
        // Cross arm on the top ring, one end snapped off; insulators (chains) hang from what is left.
        int snap = b.chance(0, h, 0, 46, 0.5) ? 5 : 7;
        for (int x = -2; x <= snap; x++) d.putSolid(x, h, 2, s(Blocks.IRON_BARS));
        d.putSolid(-2, h - 1, 2, s(Blocks.CHAIN));
        d.putSolid(2, h - 1, 2, s(Blocks.CHAIN));
        if (snap == 7) d.putSolid(7, h - 1, 2, s(Blocks.CHAIN));
    }

    /**
     * A city block that came down, 16 x 16: heaps of its own concrete 1-3 high (stairs and slabs on the
     * slopes) over a low spread of broken stuff, and what still stands of it: the stub of the back wall
     * and of one side wall (gone near the street), 2-6 high and stepping down in runs of three, its columns
     * two higher with rebar out of their tops.
     */
    private void rubbleField(Builder b, Decay d, Palette p) {
        int w = 16, side = b.layout.nextBoolean() ? 0 : w - 1;
        for (int x = 0; x < w; x++)
            for (int z = 0; z < w; z++) {
                b.clearAbove(x, 0, z, 12);
                b.set(x, -1, z, s(b.pick(x, -1, z, 51, Blocks.GRAVEL, Blocks.COARSE_DIRT, p.floor, Blocks.COBBLESTONE, Blocks.COARSE_DIRT)));
                b.foundation(x, -1, z, s(Blocks.COBBLESTONE));
            }
        boolean[][] wall = new boolean[w][w];
        for (int t = 0; t < 2 * w; t++) {
            boolean back = t < w;
            int i = back ? t : t - w;
            if (!back && i < 5) continue;
            int x = back ? i : side, z = back ? w - 1 : i;
            if (wall[x][z]) continue;
            wall[x][z] = true;
            boolean column = i % 5 == 0 || i == w - 1;
            int hgt = 2 + (int) (b.noise(Math.floorDiv(i, 3), back ? 0 : 1, 0, 49) * 5) + (column ? 2 : 0);
            for (int y = 0; y < hgt; y++) d.putSolid(x, y, z, s(column ? p.wall2 : y == 0 ? p.trim : p.wall));
            if (column && b.chance(x, hgt, z, 50, 0.7)) {
                d.putSolid(x, hgt, z, s(Blocks.IRON_BARS));
                if (b.chance(x, hgt, z, 52, 0.5)) d.putSolid(x, hgt + 1, z, s(Blocks.IRON_BARS));
            }
        }
        // The heaps: the highest of them over each column (they merge; piles never stand past 3), over a low spread.
        int n = 5 + b.layout.nextInt(3);
        double[][] heaps = new double[n][];
        for (int k = 0; k < n; k++)
            heaps[k] = new double[]{2 + b.layout.nextDouble() * 12, 2 + b.layout.nextDouble() * 11, 2.5 + b.layout.nextDouble() * 2.5,
                    2 + b.layout.nextDouble() * 4};
        for (int x = 0; x < w; x++)
            for (int z = 0; z < w; z++) {
                if (wall[x][z]) continue;
                double best = b.noise(x, 0, z, 53) < 0.55 ? 0.3 + b.noise(x, 1, z, 53) * 0.6 : 0;
                double[] top = null;
                for (double[] q : heaps) {
                    double dd = Math.hypot(x - q[0], z - q[1]) / q[2];
                    if (dd >= 1) continue;
                    double hh = q[3] * (1 - dd) + (b.noise(x, 2, z, 53) - 0.5) * 0.5;
                    if (hh > best) { best = hh; top = q; }
                }
                Direction toward = Direction.SOUTH;
                if (top != null) {
                    double dx = top[0] - x, dz = top[1] - z;
                    toward = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
                }
                d.pileAt(x, z, Math.min(6, best), toward);
            }
    }

    /**
     * A loose spill of broken concrete over w x dep at (0, z0): two or three irregular piles 1-3 high
     * (mixed cobble, andesite, gravel and stone, slabs and stairs at random turns on top), never a cone.
     */
    private void rubble(Builder b, Decay d, int w, int dep, int z0) {
        int n = 2 + b.layout.nextInt(2);
        double[][] piles = new double[n][];
        for (int k = 0; k < n; k++)
            piles[k] = new double[]{1 + b.layout.nextDouble() * (w - 2), z0 + 1 + b.layout.nextDouble() * (dep - 2),
                    1.6 + b.layout.nextDouble() * 2, 1.2 + b.layout.nextDouble() * 1.8};
        for (int x = 0; x < w; x++)
            for (int z = z0; z < z0 + dep; z++) {
                double best = b.noise(x, 0, z, 42) < 0.3 ? 0.3 : 0;
                for (double[] q : piles) {
                    double dd = Math.hypot(x - q[0], z - q[1]) / q[2];
                    if (dd < 1) best = Math.max(best, q[3] * (1 - dd * dd) + (b.noise(x, 1, z, 42) - 0.5) * 0.8);
                }
                d.pileAt(x, z, Math.min(3, best), Direction.SOUTH);
            }
    }

    private void gasStation(Builder b, Decay d, Palette p, boolean landmark) {
        if (landmark) d.bays(0, 14, 14, 6, 4, 3, 4, 1, false);
        site(b, 14, 8, 12, Blocks.GRAY_CONCRETE);
        for (int[] c : new int[][]{{1, 1}, {12, 1}, {1, 7}, {12, 7}})
            for (int y = 0; y < 5; y++) d.frame(c[0], y, c[1], s(Blocks.LIGHT_GRAY_CONCRETE));
        for (int x = 0; x < 14; x++)
            for (int z = 0; z < 9; z++) d.frame(x, 5, z, s(x == 0 || x == 13 || z == 0 || z == 8 ? p.trim : Blocks.LIGHT_GRAY_CONCRETE));
        for (int x : new int[]{5, 8}) {                                            // pumps
            d.put(x, 0, 4, s(Blocks.IRON_BLOCK));
            d.put(x, 1, 4, s(Blocks.IRON_BLOCK));
            d.put(x, 1, 3, s(Blocks.STONE_BUTTON));
        }
        for (int x = 3; x <= 10; x++)                                              // the kiosk at the back
            for (int z = 9; z <= 11; z++)
                for (int y = 0; y <= 3; y++) {
                    boolean edge = x == 3 || x == 10 || z == 11 || z == 9;
                    if (y == 3) d.put(x, y, z, s(p.trim));
                    else if (edge && z == 9 && y >= 1 && y <= 2 && x > 4 && x < 9) d.window(x, y, z, Direction.Axis.X);
                    else if (edge && !(z == 9 && x == 4 && y < 2)) d.put(x, y, z, s(p.wall));
                }
        if (!landmark) return;
        // The landmark: a three-storey motel behind the kiosk with an open gallery to the forecourt...
        block(b, d, p, 0, 14, 14, 6, 3, 6);
        for (int x = 0; x < 14; x++)
            for (int z = 12; z <= 13; z++) {
                b.clearAbove(x, 0, z, 14);
                b.set(x, -1, z, s(Blocks.GRAY_CONCRETE));
                b.foundation(x, -1, z, s(Blocks.COBBLESTONE));
                for (int y = 4; y <= 12; y += 4) d.frame(x, y, z, s(p.floor));
                if (z != 12) continue;
                if (x % 4 == 0 || x == 13) {
                    for (int y = 0; y < 12; y++) if (y % 4 != 0) d.frame(x, y, z, s(p.wall2));
                } else {
                    d.put(x, 5, z, s(Blocks.ANDESITE_WALL));
                    d.put(x, 9, z, s(Blocks.ANDESITE_WALL));
                }
            }
        for (int k = 1; k <= 2; k++)                                               // room doors off the gallery
            for (int x = 2; x < 13; x += 4)
                for (int y = 4 * k + 1; y <= 4 * k + 2; y++) if (!d.cut(x, y, 14)) d.clear(x, y, 14);
        // ...and a low price sign beside the canopy (2 blocks off its edge): a concrete pole 2 wide and 9
        // high carrying a sign 3 wide and 2 high, 12 high in all with its cap. Its face is faded wool and
        // terracotta, unlit: there has been no power for forty years. Cleared first, then drawn.
        int pole = 9;
        for (int x = 14; x <= 17; x++)
            for (int z = 1; z <= 2; z++) b.clearAbove(x, 0, z, pole + 4);
        for (int x = 15; x <= 16; x++) {
            b.foundation(x, 0, 2, s(Blocks.COBBLESTONE));
            for (int y = 0; y < pole; y++) d.raw(x, y, 2, s(Blocks.GRAY_CONCRETE));
        }
        for (int x = 14; x <= 16; x++) {
            for (int y = pole; y <= pole + 1; y++) {
                d.putSolid(x, y, 2, s(Blocks.GRAY_CONCRETE));
                Block face = y == pole ? (b.chance(x, y, 1, 48, 0.3) ? Blocks.LIGHT_GRAY_TERRACOTTA : Blocks.CYAN_TERRACOTTA)
                        : (b.chance(x, y, 1, 48, 0.5) ? Blocks.WHITE_TERRACOTTA : Blocks.LIGHT_GRAY_WOOL);
                d.putSolid(x, y, 1, s(face));
            }
            for (int z = 1; z <= 2; z++) d.putSolid(x, pole + 2, z, s(Blocks.SMOOTH_STONE_SLAB));
        }
    }

    private void bus(Builder b, Decay d) {
        // A wreck on its wheels: a faded gray city bus streaked with rust, a darker stripe, empty windows.
        for (int x = 0; x < 10; x++)
            for (int z = 0; z < 4; z++) {
                b.clearAbove(x, 0, z, 5);
                b.foundation(x, 0, z, s(Blocks.COARSE_DIRT));
            }
        for (int x = 0; x < 10; x++)
            for (int y = 0; y < 4; y++)
                for (int z = 0; z < 4; z++) {
                    boolean edge = x == 0 || x == 9 || z == 0 || z == 3 || y == 0 || y == 3;
                    if (!edge) continue;
                    boolean window = y == 2 && (z == 0 || z == 3) && x % 2 == 1;
                    if (y == 0 && (x == 1 || x == 8) && (z == 0 || z == 3)) d.put(x, y, z, s(Blocks.GRAY_CONCRETE));
                    else if (window) d.window(x, y, z, Direction.Axis.X);
                    else d.put(x, y, z, s(y == 1 ? Blocks.LIGHT_GRAY_TERRACOTTA : b.chance(x, y, z, 45, 0.25) ? Blocks.TERRACOTTA : Blocks.LIGHT_GRAY_CONCRETE));
                }
    }
}

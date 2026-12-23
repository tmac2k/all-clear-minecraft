package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * HORIZON-01's dish as a function of where it points (Line of Sight, slice D). The dish is 65 blocks across on a
 * yoke: it turns in sixteen steps of azimuth and tips through four elevations, and each of those 64 poses is worked
 * out cell by cell (every cell near the pivot is turned back into the dish's own frame and tested against the
 * paraboloid, the ribs behind it, the quadripod and the feed), so a tilted dish has no holes. A pose is a map from
 * a cell (site frame, as {@link BlockPos#asLong}) to a part; {@link #state} gives the block for a part.
 *
 * <p>Stowed (pointing straight up) the dish also carries a service ladder up its axis, from the turntable through a
 * hatch at the vertex to the platform under the feed horn: the only pose in which the focus can be reached.
 */
public final class HorizonDish {
    private HorizonDish() {}

    /** The pivot's height over the pad, the dish's radius, its focal length, and how far the vertex sits out from the pivot. */
    public static final int P = 36, R = 32, F = 26, V0 = 5;
    /** No cell of any pose is further than this from the dish's centre line, sideways. */
    public static final int REACH = 38;
    public static final int AZ_STEPS = 16, EL_STEPS = 4;
    /** Elevation in degrees for each elevation step; step 0 is stowed. */
    public static final double[] EL = {90, 70, 50, 30};
    /** Where the lens goes when the dish is stowed: the socket in the feed horn's mouth. */
    public static final BlockPos SOCKET = new BlockPos(0, P + V0 + 23, 0);
    /** The platform under the feed, stowed: where the ladder comes out. */
    public static final int PLATFORM_Y = P + V0 + 20;

    public static final byte PANEL = 1, SEAM = 2, STAIN = 3, RIM = 4, RIB = 5, RUST = 6, HUB = 7, STRUT = 8, HORN = 9, CABIN = 10, LENS = 11,
            BEACON = 12, PLATFORM = 13, PARAPET = 14, MAST = 15, LADDER = 16, YOKE = 17, AXLE = 18, WEIGHT = 19, WEIGHT_STRIPE = 20, GLOW = 21, BACKGLOW = 22, FOCUS = 23;

    private static final java.util.concurrent.atomic.AtomicReferenceArray<Long2ByteOpenHashMap> CACHE = new java.util.concurrent.atomic.AtomicReferenceArray<>(AZ_STEPS * EL_STEPS);

    /** Every cell of the dish at this pose, and what part it is. Safe from any thread: a pose is worked out once and never changed. */
    public static Long2ByteOpenHashMap cells(int az, int el) {
        int key = (az & 15) * EL_STEPS + el;
        Long2ByteOpenHashMap c = CACHE.get(key);
        if (c == null) {
            CACHE.compareAndSet(key, null, compute(az & 15, el));
            c = CACHE.get(key);
        }
        return c;
    }

    /** The way the dish looks, as a unit vector (x east, y up, z south). */
    public static double[] axis(int az, int el) {
        double a = Math.toRadians((az & 15) * 22.5), e = Math.toRadians(EL[el]);
        return new double[]{Math.sin(a) * Math.cos(e), Math.sin(e), -Math.cos(a) * Math.cos(e)};
    }

    /** Degrees between where two poses look. */
    public static double apart(int az, int el, int az2, int el2) {
        double[] a = axis(az, el), b = axis(az2, el2);
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, a[0] * b[0] + a[1] * b[1] + a[2] * b[2]))));
    }

    /** The lens socket at a pose: the one cell on the axis in the horn's mouth (site frame, as a long). */
    public static long lensCell(int az, int el) {
        double[] a = axis(az, el);
        int k = V0 + 23;
        return BlockPos.asLong((int) Math.round(a[0] * k), P + (int) Math.round(a[1] * k), (int) Math.round(a[2] * k));
    }

    private static Long2ByteOpenHashMap compute(int az, int el) {
        double A = Math.toRadians(az * 22.5);
        double[] a = axis(az, el);
        double ux = Math.cos(A), uz = Math.sin(A);
        // v = a x u: with the dish stowed it lies flat, pointing along the azimuth.
        double vx = a[1] * uz, vy = a[2] * ux - a[0] * uz, vz = -a[1] * ux;
        double fx = Math.sin(A), fz = -Math.cos(A);
        Long2ByteOpenHashMap out = new Long2ByteOpenHashMap(9000);
        for (int x = -REACH; x <= REACH; x++)
            for (int z = -REACH; z <= REACH; z++)
                for (int y = P - 30; y <= P + 38; y++) {
                    byte role = role(x, y - P, z, a, ux, uz, vx, vy, vz, fx, fz);
                    if (role != 0) out.put(BlockPos.asLong(x, y, z), role);
                }
        out.put(lensCell(az, el), LENS);
        if (el == 0) {
            // Stowed: the service ladder up the axis, on the south face of the mast, whichever way the yoke stands.
            for (int y = P - 5; y <= PLATFORM_Y; y++) {
                out.put(BlockPos.asLong(0, y, 0), MAST);
                out.put(BlockPos.asLong(0, y, 1), LADDER);
            }
        }
        return out;
    }

    private static byte role(int x, int py, int z, double[] a, double ux, double uz, double vx, double vy, double vz, double fx, double fz) {
        double pa = x * a[0] + py * a[1] + z * a[2], s = x * ux + z * uz, t = x * vx + py * vy + z * vz;
        double w = pa - V0, r = Math.sqrt(s * s + t * t), par = r * r / (4.0 * F);
        double as = Math.abs(s), at = Math.abs(t), mx = Math.max(as, at);
        int qs = (int) Math.round(s), qt = (int) Math.round(t);
        byte role = 0;
        // The yoke: a turntable ring and two A-frames up to the elevation bearings. It only turns in azimuth.
        double d = x * fx + z * fz, rr = Math.sqrt((double) x * x + (double) z * z);
        if (py == -5 && rr >= 4.5 && rr <= 7.6) role = YOKE;
        if (as >= 5.5 && as <= 7.5 && py >= -5 && py <= 1 && Math.abs(d) <= 1.5 + (1 - py) * 0.3) role = YOKE;
        // The elevation axle (two stubs, so the ladder passes between them) and the counterweights on its ends.
        if (as >= 2.2 && as <= 10.5 && Math.sqrt(pa * pa + t * t) <= 1.3) role = AXLE;
        if (as >= 8.5 && as <= 10.5 && pa >= -9 && pa <= 1 && at <= 2.5) role = Math.floorMod((int) Math.floor(pa), 3) == 0 ? WEIGHT_STRIPE : WEIGHT;
        // The hub that carries the dish out from the axle: a hollow drum.
        if (r >= 2.2 && r <= 4.6 && pa >= 0.5 && w < par) role = HUB;
        if (r <= R + 0.3) {
            // The back structure: radial ribs and three ring trusses, deepest at the hub.
            double depth = 3.6 - 2.0 * r / R;
            if (r >= 3 && w >= par - depth && w < par - 0.4) {
                double step = Math.PI * 2 / (r < 10 ? 8 : 16), th = Math.atan2(t, s), dth = th - Math.round(th / step) * step;
                boolean radial = Math.abs(r * Math.sin(dth)) <= 0.55;
                boolean ring = Math.abs(r - 11) <= 0.55 || Math.abs(r - 21) <= 0.55 || Math.abs(r - 30.5) <= 0.55;
                if (Math.abs(r - 21) <= 0.55) role = BACKGLOW;
                else if (radial || ring) role = hash(qs, qt, 7) < 0.1 ? RUST : RIB;
            }
            // The reflector: panels in rings, their seams, forty years of weather, and a few panels gone.
            double slope = r / (2.0 * F);
            if (Math.abs(w - par) <= 0.55 * Math.sqrt(1 + slope * slope)) {
                boolean gone = r > 24 && hash(Math.floorDiv(qs, 3), Math.floorDiv(qt, 3), 1) < 0.03;
                if (!gone) {
                    double step = Math.PI * 2 / 16, th = Math.atan2(t, s), dth = th - Math.round(th / step) * step;
                    boolean seam = r > 5 && (Math.abs(r - 8) < 0.5 || Math.abs(r - 16) < 0.5 || Math.abs(r - 24) < 0.5
                            || r > 8 && Math.abs(r * Math.sin(dth)) < 0.5);
                    role = r > 5 && (Math.abs(r - 8) < 0.5 || Math.abs(r - 24) < 0.5) ? GLOW : seam ? SEAM : hash(qs, qt, 2) < 0.12 ? STAIN : PANEL;
                }
            }
        }
        if (r > R - 0.7 && r <= R + 0.9) {
            if (w >= par - 0.6 && w <= par + 1.6) role = RIM;
            else if (w > par + 1.6 && w <= par + 2.6) {
                double step = Math.PI / 8, th = Math.atan2(t, s), dth = th - Math.round(th / step) * step;
                if (Math.abs(r * Math.sin(dth)) <= 0.6) role = BEACON;
            }
        }
        // The feed mast up the axis, the quadripod, the platform under the horn, the horn and its cabin.
        if (mx <= 0.5 && w >= 0.5 && w < 19.5) role = MAST;
        if (w > 5 && w < 25 && r < 28) {
            for (int k = 0; k < 4; k++) {
                double th = Math.PI / 4 + k * Math.PI / 2, sx = Math.signum(Math.cos(th)), sz = Math.signum(Math.sin(th));
                if (segment(s, t, w, 26 * Math.cos(th), 26 * Math.sin(th), 6.5, 1.5 * sx, 1.5 * sz, 24) <= 0.62) role = STRUT;
            }
        }
        if (w >= 19.5 && w < 20.5 && mx <= 3.5) role = PLATFORM;
        if (w >= 20.5 && w < 21.5 && mx > 2.5 && mx <= 3.5) role = PARAPET;
        if (w >= 22.5 && w < 23.5 && mx <= 1.5) role = HORN;
        if (w >= 23.5 && w < 27.5 && mx <= 1.5) role = CABIN;
        // A band of lamps round the cabin: an amber point at the focus once the lens is in.
        if (w >= 25.5 && w < 26.5 && mx > 0.5 && mx <= 1.5) role = FOCUS;
        if (w >= 27.5 && w < 28.5 && mx <= 0.5) role = BEACON;
        return role;
    }

    /** Distance from a point to a line segment. */
    private static double segment(double px, double py, double pz, double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double k = ((px - ax) * dx + (py - ay) * dy + (pz - az) * dz) / (dx * dx + dy * dy + dz * dz);
        k = Math.max(0, Math.min(1, k));
        double qx = ax + k * dx - px, qy = ay + k * dy - py, qz = az + k * dz - pz;
        return Math.sqrt(qx * qx + qy * qy + qz * qz);
    }

    static double hash(int a, int b, int salt) {
        long h = (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL) ^ (salt * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    public static final BlockState BEACON_LIT = Blocks.SHROOMLIGHT.defaultBlockState(), BEACON_DARK = Porchlight.mod("createdeco:red_industrial_iron_lamp", Blocks.RED_TERRACOTTA.defaultBlockState());

    /** What sits in the lens socket: the cracked original, nothing, or the new lens. */
    public static final int CRACKED = 0, EMPTY = 1, FITTED = 2;
    private static final BlockState RUNG = Porchlight.turned(Porchlight.mod("createdeco:industrial_iron_ladder", Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH)), Direction.SOUTH),
            FOCUS_LIT = Porchlight.mod("createdeco:yellow_industrial_iron_lamp", Blocks.OCHRE_FROGLIGHT.defaultBlockState());
    public static final BlockState OLD_LENS = Porchlight.mod("connectedglass:scratched_glass_orange", Blocks.ORANGE_STAINED_GLASS.defaultBlockState());

    public static BlockState state(byte role, boolean lens, boolean beacons) {
        return state(role, lens ? FITTED : EMPTY, beacons);
    }

    /** The block for a part. {@code lit}: the dish has locked, and shows it. */
    public static BlockState state(byte role, int lens, boolean beacons) {
        return switch (role) {
            case GLOW -> beacons ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState() : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            case BACKGLOW -> beacons ? Blocks.OCHRE_FROGLIGHT.defaultBlockState() : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            case PANEL -> Blocks.WHITE_CONCRETE.defaultBlockState();
            case SEAM -> Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            case STAIN -> Blocks.CALCITE.defaultBlockState();
            case RIM -> Blocks.WHITE_CONCRETE.defaultBlockState();
            case HUB, CABIN, WEIGHT -> Blocks.GRAY_CONCRETE.defaultBlockState();
            case RIB -> Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            case RUST -> Blocks.TERRACOTTA.defaultBlockState();
            case STRUT, MAST, YOKE -> Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            case HORN -> Blocks.WAXED_COPPER_BLOCK.defaultBlockState();
            case LENS -> lens == FITTED ? ModBlocks.DOMEGLASS.get().defaultBlockState() : lens == CRACKED ? OLD_LENS : Blocks.AIR.defaultBlockState();
            case BEACON -> beacons ? BEACON_LIT : BEACON_DARK;
            case PLATFORM -> Blocks.SMOOTH_STONE.defaultBlockState();
            case PARAPET -> Blocks.IRON_BARS.defaultBlockState();
            case LADDER -> RUNG;
            case FOCUS -> lens == FITTED ? FOCUS_LIT : Blocks.GRAY_CONCRETE.defaultBlockState();
            case AXLE -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            case WEIGHT_STRIPE -> Blocks.YELLOW_CONCRETE.defaultBlockState();
            default -> Blocks.AIR.defaultBlockState();
        };
    }

    // ---------------------------------------------------------------- the mount, which never moves

    /** The tower's outer radius, its height, and the neck that carries the turntable deck. */
    public static final double TOWER_R = 6.5, NECK_R = 3.9, DECK_R = 6.4;
    public static final int TOWER_TOP = 23, DECK_Y = P - 6;

    /** Whether the fixed mount (tower, neck, deck) fills this cell's place: no pose may ever reach in here. */
    public static boolean mount(int x, int y, int z) {
        double rr = Math.sqrt((double) x * x + (double) z * z);
        if (y < 0) return false;
        if (y <= TOWER_TOP) return rr <= TOWER_R;
        if (y < DECK_Y) return rr <= NECK_R;
        return y == DECK_Y && rr <= DECK_R;
    }
}

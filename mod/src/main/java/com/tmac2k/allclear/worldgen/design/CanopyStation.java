package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * CANOPY: STEWARD's communications station (Line of Sight pitch, slice E). A ring 254 across at the top of the sky,
 * four spokes, a hub of five stacked levels and a mast. Eight pylons stand through the ring: the emitters that lay
 * a blanket over the Mars band. Black glossy panel, hex light, clean floors: the opposite of the Porchlight.
 *
 * <p>Local frame: the origin is the ring's centre at the ring's floor; +x is east. Everything is a pure function of
 * the cell ({@link #at}, {@link #zone}, {@link #inside}), drawn a chunk at a time by {@code sky.Canopy}. Like the
 * Porchlight the design never writes air into the sky, and only its switched cells ({@link #zone}) change after the
 * first draw.
 *
 * <p>Parts on the axes are authored in a quadrant frame: u runs outward along the axis, v across it (clockwise seen
 * from above), so one room or spoke is written once and turned to its side of the ring.
 */
public final class CanopyStation {
    private CanopyStation() {}

    public static final int MIN_X = -162, MAX_X = 162, MIN_Z = -162, MAX_Z = 162, MIN_Y = -18, MAX_Y = 64;
    /** The ring's centre line, and its bands: inner wall, tram lane, glass divider, walkway, outer wall. */
    public static final int R = 120;
    static final double RING_IN = 112.2, LANE_IN = 113.5, DIVIDER_IN = 116.5, WALK_IN = 117.5, WALK_OUT = 125.5, RING_OUT = 126.8;
    /** The hub: its outer radius and where its hull begins. Floors every eight blocks; the roof plate. */
    public static final double HUB = 24.5, HUB_WALL = 22.5;
    public static final int LEVELS = 5, ROOF = 40;
    /** The rooms outboard of the ring at the four junctions, in the quadrant frame. */
    public static final int ROOM_U0 = 128, ROOM_U1 = 157, ROOM_V = 15, ROOM_TOP = 8;
    /** The landing deck on the east spoke's roof, level with the hub airlock. */
    public static final int DECK_Y = 8, DECK_U0 = 25, DECK_U1 = 76, DECK_V = 13;

    // ---------------------------------------------------------------- the things that answer a hand

    /** The hub airlock on level 1, east: the outer hatch in the hull, the chamber, the inner hatch. */
    public static final int LOCK_OUTER_X = 23, LOCK_INNER_X = 18, LOCK_Y0 = 9, LOCK_Y1 = 11;
    /** Where somebody put back in the refuge lockers stands. */
    public static final BlockPos REFUGE = new BlockPos(11, 9, 0);
    /** The tram brake, in the concourse. */
    public static final BlockPos BRAKE = new BlockPos(0, 2, 5);
    /** The carrier console in the Switching Core, and the three splice points round it. */
    public static final BlockPos CONSOLE = new BlockPos(0, 26, -7);
    public static final BlockPos[] SPLICES = {new BlockPos(0, 26, 11), new BlockPos(-12, 26, -6), new BlockPos(13, 26, 6)};
    /** The hand wheels that seal the two outer doors of the core (east, west). */
    public static final BlockPos[] WHEELS = {new BlockPos(20, 26, 4), new BlockPos(-20, 26, -4)};
    /** The three sector breakers in Power Distribution (the east room). */
    public static final BlockPos[] BREAKERS = {new BlockPos(157, 3, -8), new BlockPos(157, 3, 0), new BlockPos(157, 3, 8)};
    /** The three clocks of the Timing Laboratory. */
    public static final BlockPos[] CLOCKS = {new BlockPos(0, 34, -13), new BlockPos(-13, 34, 0), new BlockPos(13, 34, 0)};
    /** The eight spools of the Message Archive, round the trunk on level 2. */
    public static final BlockPos[] SPOOLS = {new BlockPos(0, 18, -5), new BlockPos(4, 18, -4), new BlockPos(5, 18, 0), new BlockPos(4, 18, 4),
            new BlockPos(0, 18, 5), new BlockPos(-4, 18, 4), new BlockPos(-5, 18, 0), new BlockPos(-4, 18, -4)};
    /** Where staff stand: x, y, z and a duty (0 commons, 1 corridor, 2 console, 3 a greeter, who never moves). */
    public static final int[][] POSTS = {
            {-6, 1, 140, 0}, {6, 1, 140, 0}, {-6, 1, 148, 0}, {6, 1, 148, 0},          // the commons, at table
            {8, 1, -8, 1}, {40, 9, 4, 3},                                                // the concourse, the greeter on the deck
            {-12, 9, -4, 2}, {15, 9, 2, 3},                                             // traffic control, the greeter inside the hatch
            {-10, 17, 0, 1},                                                             // the archive
            {-6, 25, -10, 2}, {6, 25, 10, 2},                                            // the core
            {140, 1, 6, 2},                                                              // power distribution
            {-140, 1, 0, 1},                                                             // quarters
            {0, 1, -140, 1},                                                             // the garden
    };

    // ---------------------------------------------------------------- switched cells

    /** State bits: what the station's switched cells show. */
    public static final long HUB_POWER = 1L << 3, EXTERIOR = 1L << 22, AMBER = 1L << 21, ALARM = 1L << 23, TIMED = 1L << 36, BRAKED = 1L << 37;
    public static final long SECTORS = 0b111L, PYLONS = 0xFFL << 4;
    /** The whole trim amber, not only the one sector: how two of the endings leave the ring. */
    public static final long AMBER_ALL = 1L << 38;
    /** First contact: the hub dark but for one amber lamp over the console. */
    public static final long CONTACT = 1L << 39;
    /** First contact: for a few seconds every light in the Switching Core is out but the one amber lamp. */
    public static final long BLACKOUT = 1L << 57;
    /** The carrier taken down by hand: the hub's rooms stay dark afterwards. Its stairs, its trunk and the landing deck keep their light. */
    public static final long QUIET = 1L << 58;
    /** What goes dark for good with the carrier: every sector but the one behind the amber trim, and the hub's rooms. */
    public static long afterCarrier(long bits) {
        return bits & ~(SECTORS & ~1L) | QUIET;
    }
    /** The hold: the core's ceiling a third darker (two bits), a splice being mended (three), a spool off its stand (eight). */
    public static final int DIM_BIT = 44, MEND_BIT = 46, SPOOL_BIT = 49;
    public static final long DIMS = 3L << DIM_BIT, MENDS = 7L << MEND_BIT, TAKEN = 0xFFL << SPOOL_BIT;
    public static final int PYLON_BIT = 4, OUTER_BIT = 12, DOOR_BIT = 14, SPLICE_BIT = 18, BREAKER_BIT = 24, PHASE_SHIFT = 27, RELIT_SHIFT = 40;
    /** A station nobody has touched: every light on, the carrier up, every door as it should be. */
    public static final long SPLICED = 7L << 18;
    public static final long PRISTINE = SECTORS | HUB_POWER | PYLONS | EXTERIOR | SPLICED;

    private static final BlockState HULL = ModBlocks.BLACK_GLOSSY_PANEL.get().defaultBlockState();
    private static final BlockState DARK = ModBlocks.HULL_PLATE_DARK.get().defaultBlockState();
    private static final BlockState FLOOR = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState LANE = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState CYAN = Blocks.CYAN_CONCRETE.defaultBlockState();
    private static final BlockState GLASS = Porchlight.mod("connectedglass:borderless_glass", Blocks.GLASS.defaultBlockState());
    private static final BlockState TINTED = Blocks.TINTED_GLASS.defaultBlockState();
    private static final BlockState WHITE = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    public static final BlockState LIT = ModBlocks.STEWARD_HEX_PANEL.get().defaultBlockState();
    public static final BlockState UNLIT = Blocks.BLACK_CONCRETE.defaultBlockState();
    public static final BlockState AMBER_LIGHT = Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true);
    /** The working light: ceiling panels and floor tiles, bright, cool and even. */
    public static final BlockState PANEL = Porchlight.mod("simplylight:illuminant_block_on", Blocks.SEA_LANTERN.defaultBlockState());
    /** The carrier, made visible: three lit rods up the trunk of the Switching Core, one for each splice. */
    public static final BlockState ROD = Porchlight.mod("simplylight:rodlamp_cyan", Blocks.END_ROD.defaultBlockState());
    public static final BlockState ROD_OFF = Blocks.CHAIN.defaultBlockState();
    private static final BlockState PALE = ModBlocks.HULL_PLATE.get().defaultBlockState();
    private static final BlockState GLASS_CYAN = Porchlight.mod("connectedglass:borderless_glass_cyan", Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
    private static final BlockState TUBE = Porchlight.mod("ae2:quartz_glass", Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
    public static final BlockState ALARM_ON = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
    public static final BlockState ALARM_OFF = Blocks.REDSTONE_LAMP.defaultBlockState();
    /** An inner door when shut, an outer door when shut, an airlock hatch when shut. */
    public static final BlockState DOOR = Blocks.CYAN_STAINED_GLASS.defaultBlockState();
    public static final BlockState OUTER = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
    public static final BlockState HATCH = Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState();
    public static final BlockState SPLICE_IN = Blocks.WAXED_OXIDIZED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true);
    public static final BlockState SPLICE_OUT = Blocks.WAXED_OXIDIZED_COPPER_BULB.defaultBlockState();
    public static final BlockState JAMMER = ModBlocks.JAMMER_CORE.get().defaultBlockState();
    /** A spool on its stand in the Message Archive. */
    public static final BlockState SPOOL = Blocks.LODESTONE.defaultBlockState();

    private static boolean bit(long s, int b) {
        return (s >> b & 1) != 0;
    }

    public static int phase(long s, int clock) {
        return (int) (s >> (PHASE_SHIFT + clock * 3) & 7);
    }

    /** The pylon STEWARD has relit, or -1. */
    public static int relit(long s) {
        return (int) (s >> RELIT_SHIFT & 15) - 1;
    }

    /** What a switched cell should hold now. */
    public static BlockState state(int zone, long s) {
        if (zone <= 3) return bit(s, zone) ? PANEL : UNLIT;
        if (zone <= 11) return bit(s, zone) ? LIT : UNLIT;
        if (zone <= 13) return bit(s, zone) ? AIR : OUTER;
        if (zone <= 17) return bit(s, zone) ? DOOR : AIR;
        if (zone <= 20) return bit(s, zone) && !bit(s, 57) ? SPLICE_IN : SPLICE_OUT;
        if (zone == 21) return bit(s, 21) || bit(s, 38) ? AMBER_LIGHT : bit(s, 22) ? LIT : UNLIT;
        if (zone == 22) return bit(s, 38) ? AMBER_LIGHT : bit(s, 22) ? LIT : UNLIT;
        if (zone == 23) return bit(s, 23) ? ALARM_ON : ALARM_OFF;
        if (zone <= 26) return bit(s, zone) ? ALARM_ON : LIT;
        if (zone >= 30 && zone < 54) return phase(s, (zone - 30) / 8) == (zone - 30) % 8 ? (bit(s, 36) ? AMBER_LIGHT : LIT) : UNLIT;
        if (zone == 54) return bit(s, 36) ? AMBER_LIGHT : UNLIT;
        if (zone == 55) return bit(s, 37) ? ALARM_ON : ALARM_OFF;
        if (zone == 56) return (s & PYLONS) != 0 ? LIT : UNLIT;
        if (zone >= 60 && zone < 68) return relit(s) == zone - 60 ? JAMMER : bit(s, PYLON_BIT + zone - 60) ? LIT : UNLIT;
        boolean out = bit(s, 57) || bit(s, 58);
        if (zone == 89) return bit(s, 3) && !bit(s, 58) ? PANEL : UNLIT;
        if (zone == 57) return bit(s, 39) ? AMBER_LIGHT : bit(s, 3) && !out ? PANEL : UNLIT;
        if (zone == 58 || zone == 59 || zone == 78) return (s & PYLONS) != 0 && !out && bit(s, SPLICE_BIT + (zone == 78 ? 2 : zone - 58)) ? ROD : ROD_OFF;
        if (zone == 76) return bit(s, 3) && !out ? PANEL : UNLIT;
        if (zone == 77 || zone == 79 || zone == 88) return out || !bit(s, 3) || !bit(s, SPLICE_BIT + (zone == 77 ? 0 : zone == 79 ? 1 : 2)) ? UNLIT : bit(s, 23) ? AMBER_LIGHT : LIT;   // the band round the bridge: amber for as long as a hold lasts
        if (zone >= 70 && zone <= 72) return out ? UNLIT : bit(s, SPLICE_BIT + zone - 70) ? LIT : bit(s, MEND_BIT + zone - 70) ? ALARM_ON : UNLIT;
        if (zone >= 73 && zone <= 75) return bit(s, 3) && !out && !(zone < 75 && bit(s, DIM_BIT + zone - 73)) ? PANEL : UNLIT;
        if (zone >= 80 && zone < 88) return bit(s, SPOOL_BIT + zone - 80) ? AIR : SPOOL;
        return UNLIT;
    }

    /** Whether a block is one of the states this zone switches between: anything else in the cell is somebody's. */
    public static boolean ours(int zone, BlockState have) {
        if (zone == 12 || zone == 13) return have.isAir() || have == OUTER;
        if (zone >= 14 && zone <= 17) return have.isAir() || have == DOOR;
        if (zone >= 18 && zone <= 20) return have.is(SPLICE_IN.getBlock());
        if (zone == 23 || zone == 55) return have.is(Blocks.REDSTONE_LAMP);
        if (zone >= 24 && zone <= 26) return have == LIT || have.is(Blocks.REDSTONE_LAMP);
        if (zone >= 60 && zone < 68) return have == LIT || have == UNLIT || have == JAMMER;
        if (zone >= 70 && zone <= 72) return have == LIT || have == UNLIT || have.is(Blocks.REDSTONE_LAMP);
        if (zone >= 80 && zone < 88) return have.isAir() || have == SPOOL;
        if (zone == 58 || zone == 59 || zone == 78) return have == ROD || have == ROD_OFF;
        return have == LIT || have == UNLIT || have == AMBER_LIGHT || have == PANEL;
    }

    // ---------------------------------------------------------------- frames, pylons

    /** Which side of the ring a column is on (0 east, 1 south, 2 west, 3 north) and where in that side's frame: {q, u, v}. */
    public static int[] frame(int x, int z) {
        if (Math.abs(x) >= Math.abs(z)) return x >= 0 ? new int[]{0, x, z} : new int[]{2, -x, -z};
        return z > 0 ? new int[]{1, z, -x} : new int[]{3, -z, x};
    }

    public static int frameX(int q, int u, int v) {
        return switch (q) { case 0 -> u; case 1 -> -v; case 2 -> -u; default -> v; };
    }

    public static int frameZ(int q, int u, int v) {
        return switch (q) { case 0 -> v; case 1 -> u; case 2 -> -v; default -> -u; };
    }

    /** A frame direction (east is outward) in the station's own. */
    public static Direction frameFace(int q, Direction d) {
        if (d.getAxis().isVertical()) return d;
        for (int i = 0; i < q; i++) d = d.getClockWise();
        return d;
    }

    private static final Rotation[] ROT = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};

    /** The eight pylons: centre cell on the ring's centre line, and the unit vector outward. */
    public static final int[] PX = new int[8], PZ = new int[8];
    static final double[] PC = new double[8], PS = new double[8];

    static {
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(22.5 + 45 * k);
            PC[k] = Math.cos(a);
            PS[k] = Math.sin(a);
            PX[k] = (int) Math.round(R * PC[k]);
            PZ[k] = (int) Math.round(R * PS[k]);
        }
    }

    // ---------------------------------------------------------------- painted on the floor

    /** Where the ways lead, in the quadrants' order: a bolt, a table, a bed, a leaf. Then the plan of the station. */
    private static final String[][] GLYPHS = {
            {"...##..", "..##...", ".##....", ".#####.", "....##.", "...##..", "..##..."},
            {".......", "#######", ".#...#.", ".#...#.", ".#...#.", ".#...#.", "......."},
            {"#......", "#......", "#.##...", "#######", "#######", "#.....#", "#.....#"},
            {"...#...", "..###..", ".##.##.", ".#.#.#.", ".##.##.", "..###..", "...#..."},
            {"..###..", ".#.#.#.", "#..#..#", "#######", "#..#..#", ".#.#.#.", "..###.."}};
    private static final String[][] NUMERALS = {
            {".#.", "##.", ".#.", ".#.", "###"}, {"###", "..#", "###", "#..", "###"}, {"###", "..#", "###", "..#", "###"}, {"#.#", "#.#", "###", "..#", "..#"},
            {"###", "#..", "###", "..#", "###"}, {"###", "#..", "###", "#.#", "###"}, {"###", "..#", "..#", ".#.", ".#."}, {"###", "#.#", "###", "#.#", "###"}};
    /** Painted cells of the lowest floor, by {@link #cell}: true for ink, false for the plain ground round it. */
    private static final java.util.Map<Long, Boolean> ART = new java.util.HashMap<>();

    private static long cell(int x, int z) {
        return BlockPos.asLong(x, 0, z);
    }

    /** One figure on the floor, a plain border round it, to be read by somebody walking {@code up}. */
    private static void paint(int cx, int cz, Direction up, String[] rows, int border) {
        Direction right = up.getClockWise();
        int h = rows.length, w = rows[0].length();
        for (int r = -border; r < h + border; r++)
            for (int c = -border; c < w + border; c++) {
                int ahead = h / 2 - r, side = c - w / 2;
                boolean ink = r >= 0 && r < h && c >= 0 && c < w && rows[r].charAt(c) == '#';
                ART.put(cell(cx + up.getStepX() * ahead + right.getStepX() * side, cz + up.getStepZ() * ahead + right.getStepZ() * side), ink);
            }
    }

    static {
        for (int q = 0; q < 4; q++) {
            Direction out = frameFace(q, Direction.EAST);
            paint(frameX(q, 18, 0), frameZ(q, 18, 0), out, GLYPHS[q], 0);                 // inside the gate
            paint(frameX(q, 121, 0), frameZ(q, 121, 0), out, GLYPHS[q], 0);               // before the room
        }
        paint(0, 10, Direction.NORTH, GLYPHS[4], 0);
        // Each pylon's number either side of it, read by whoever is walking towards it.
        for (int k = 0; k < 8; k++)
            for (int side = -1; side <= 1; side += 2) {
                double a = Math.toRadians(22.5 + 45 * k) + side * 7.0 / 121.5, tx = Math.sin(a) * side, tz = -Math.cos(a) * side;
                Direction up = Math.abs(tx) > Math.abs(tz) ? tx > 0 ? Direction.EAST : Direction.WEST : tz > 0 ? Direction.SOUTH : Direction.NORTH;
                paint((int) Math.round(Math.cos(a) * 121.5), (int) Math.round(Math.sin(a) * 121.5), up, NUMERALS[k], 1);
            }
    }

    /** Degrees round the ring from east, turning toward south: 0 to 360. */
    public static double angle(int x, int z) {
        double t = Math.toDegrees(Math.atan2(z, x));
        return t < 0 ? t + 360 : t;
    }

    static int pylonOf(int x, int z) {
        return Math.min(7, (int) (angle(x, z) / 45));
    }

    /** Which of the three power sectors a column is in. */
    public static int sector(int x, int z) {
        return Math.min(2, (int) (angle(x, z) / 120));
    }

    /** Blocks of arc round the ring's centre line: for patterns that repeat along the ring. */
    static int arc(int x, int z) {
        return (int) Math.floor(Math.toRadians(angle(x, z)) * R);
    }

    private static final BlockPos[] CORES = new BlockPos[8];

    static {
        for (int k = 0; k < 8; k++) CORES[k] = new BlockPos(PX[k] + (int) Math.round(PC[k]), 2, PZ[k] + (int) Math.round(PS[k]));
    }

    /** The cell of a pylon's column that holds its emitter core, facing the service bay. */
    public static BlockPos core(int k) {
        return CORES[k];
    }

    /** A pylon's own cell: 0 none, 1 structure, 2 an emitter light. */
    private static int pylon(int k, int x, int y, int z) {
        int dx = Math.abs(x - PX[k]), dz = Math.abs(z - PZ[k]), m = dx + dz, c = Math.max(dx, dz);
        if (c > 2) return 0;
        if (y >= -2 && y <= 5) return c <= 1 ? 1 : 0;
        if (y >= 6 && y <= 12) return m <= 2 ? 1 : 0;
        if (y >= 13 && y <= 22) return m == 1 && (y == 14 || y == 18 || y == 22) ? 2 : m <= 1 ? 1 : 0;
        if (y >= 23 && y <= 30) return m == 0 ? 1 : 0;
        if (y == 31) return m == 0 ? 2 : 0;
        if (y <= -3 && y >= -8) return m == 1 && y == -5 ? 2 : m <= 1 ? 1 : 0;
        if (y <= -9 && y >= -14) return m == 0 ? 1 : 0;
        if (y == -15) return m == 0 ? 2 : 0;
        return 0;
    }

    /** Where a cell is in pylon k's service bay: {along the radius from the pylon, across it}. */
    private static double[] bay(int k, int x, int z) {
        double dx = x - PX[k], dz = z - PZ[k];
        return new double[]{dx * PC[k] + dz * PS[k], -dx * PS[k] + dz * PC[k]};
    }

    // ---------------------------------------------------------------- stair shafts

    /** The two stair shafts in the hub, north-east and (turned half round) south-west: {a, b, mirrored} or null. */
    @Nullable
    private static int[] shaftLocal(int x, int z) {
        int a = x - 10, b = -10 - z;
        if (a >= -1 && a <= 6 && b >= -1 && b <= 6) return new int[]{a, b, 0};
        a = -x - 10;
        b = z - 10;
        if (a >= -1 && a <= 6 && b >= -1 && b <= 6) return new int[]{a, b, 1};
        return null;
    }

    /** The step of the square spiral at a shaft cell: 0-7 up from each level's floor, and which way it climbs (0 +a, 1 +b, 2 -a, 3 -b, -1 a landing). */
    private static int[] step(int a, int b) {
        if (a <= 1 && b <= 1) return new int[]{0, -1};
        if (b <= 1) return a == 2 ? new int[]{1, 0} : a == 3 ? new int[]{2, 0} : new int[]{2, -1};
        if (a >= 4) return b == 2 ? new int[]{3, 1} : b == 3 ? new int[]{4, 1} : new int[]{4, -1};
        if (b >= 4) return a == 3 ? new int[]{5, 2} : a == 2 ? new int[]{6, 2} : new int[]{6, -1};
        return b == 3 ? new int[]{7, 3} : new int[]{0, 3};     // the last tread lands level with the next floor
    }

    @Nullable
    private static BlockState shaft(int a, int b, int y, boolean mirrored) {
        int h = y & 7;
        if (a == -1 || a == 6 || b == -1 || b == 6) return a == -1 && (b == 0 || b == 1) && h >= 1 && h <= 3 ? null : PALE;
        if (a >= 2 && a <= 3 && b >= 2 && b <= 3) return HULL;                     // the newel
        if (y == 0) return FLOOR;
        if (y > 32) return null;
        int[] s = step(a, b);
        if (h == s[0]) {
            if (s[1] < 0) return FLOOR;
            Direction up = new Direction[]{Direction.EAST, Direction.NORTH, Direction.WEST, Direction.SOUTH}[s[1]];
            if (mirrored) up = up.getOpposite();
            return ModBlocks.HULL_PLATE_DARK_STAIRS.get().defaultBlockState().setValue(StairBlock.FACING, up);
        }
        return (h + 1 & 7) == s[0] && y < 32 ? DARK : null;                        // a solid riser under each tread
    }

    // ---------------------------------------------------------------- which light is this

    /** Which switched cell this is, or -1: see {@link #state}. */
    public static int zone(int x, int y, int z) {
        double rr = Math.sqrt((double) x * x + (double) z * z);
        if (rr <= HUB) return hubZone(x, y, z, rr);
        if (y < -15 || y > 31) return -1;
        // A light tile in every third cell of every walked floor: nowhere aboard is dim while its sector has power.
        if (y == 0 && Math.floorMod(x, 3) == 0 && Math.floorMod(z, 3) == 0) {
            if (ART.containsKey(cell(x, z))) return -1;                       // painted: the numerals and glyphs stay whole
            BlockState s = at(x, 0, z);
            if (s == FLOOR) return sector(x, z);                              // the cyan lines run whole
            // The garden's lawn: only down the path and the two walks, where nothing is planted.
            if (s != null && s.is(Blocks.GRASS_BLOCK) && (x == 0 || Math.abs(x) == 3 || Math.abs(x) == 12)) return sector(x, z);
        }
        if (rr > 108 && rr < 136) {
            int k = pylonOf(x, z);
            BlockPos core = core(k);
            if (core.getX() == x && core.getY() == y && core.getZ() == z) return 60 + k;
            int p = pylon(k, x, y, z);
            if (p == 2) return PYLON_BIT + k;
            if (p == 1) return -1;
            if ((y == 7 || y == -2) && rr >= 119.5 && rr < 120.5) {
                double t = angle(x, z);
                return t < 22.5 || t >= 337.5 ? 21 : 22;
            }
            if (y == 6 && rr >= 121.5 && rr < 122.5 && Math.floorMod(arc(x, z), 3) == 0) return sector(x, z);
            int[] f = frame(x, z);
            if (y == 3 && rr >= RING_IN && rr < LANE_IN && Math.floorMod(arc(x, z), 16) == 8 && Math.abs(f[2]) > 8) return sector(x, z);
            if (y == 6 && rr >= 128.5 && rr < 129.5) {
                double[] b = bay(k, x, z);
                if (Math.abs(b[1]) < 0.71) return sector(x, z);
            }
        }
        if (y < 0 || y > 8) return -1;
        int[] f = frame(x, z);
        int q = f[0], u = f[1], v = f[2];
        if (rr >= RING_OUT && u >= ROOM_U0 && u <= ROOM_U1 + 1 && Math.abs(v) <= ROOM_V) {
            if (y == ROOM_TOP && u <= ROOM_U1 && Math.floorMod(u, 3) == 2 && Math.floorMod(v, 3) == 0) return sector(x, z);
            if (y == 4 && u >= ROOM_U0 && u <= ROOM_U1 && Math.abs(v) == ROOM_V + 1 && Math.floorMod(u, 4) == 0) return sector(x, z);
            if (q == 0 && u == ROOM_U1 + 1 && y == 5 && (v == -8 || v == 0 || v == 8)) return BREAKER_BIT + (v + 8) / 8;
            if (q == 0 && y == ROOM_TOP && u == 150 && Math.abs(v) == 9) return 23;
            return -1;
        }
        if (rr < RING_IN && u > 24 && Math.abs(v) <= 7) {
            if (y == 6 && (v == 0 || v == 2 || v == 4) && Math.floorMod(u, 4) == 0) return sector(x, z);
            return -1;
        }
        if (q == 0 && y == DECK_Y && u >= DECK_U0 && u <= DECK_U1 && (Math.abs(v) == DECK_V || u == DECK_U1) && Math.floorMod(u + v, 2) == 0) return 3;
        if (q == 0 && y == DECK_Y && v == 0 && u >= 36 && u <= 72 && Math.floorMod(u, 4) == 0) return 3;   // the centre line, in to the hatch
        return -1;
    }

    private static int hubZone(int x, int y, int z, double rr) {
        if (x == 0 && z == 0 && (y == MAX_Y || y == MIN_Y)) return 56;
        if (y < 0 || y > ROOF) return -1;
        int h = y & 7;
        if (y >= 25 && y <= 28) {
            if (Math.abs(z) <= 2 && (x == 23 || x == 24)) return OUTER_BIT;
            if (Math.abs(z) <= 2 && (x == -23 || x == -24)) return OUTER_BIT + 1;
            if (y <= 27 && x == 9 && (z == -10 || z == -11)) return DOOR_BIT;
            if (y <= 27 && x == -9 && (z == 10 || z == 11)) return DOOR_BIT + 1;
            if (z == 0 && x >= 18 && x <= 22) return DOOR_BIT + 2;
            if (z == 0 && x <= -18 && x >= -22) return DOOR_BIT + 3;
        }
        for (int i = 0; i < 3; i++) if (SPLICES[i].getX() == x && SPLICES[i].getY() == y && SPLICES[i].getZ() == z) return SPLICE_BIT + i;
        if (y >= 25 && y <= 30) {                                                         // the carrier, up the trunk
            if (x == 0 && z == 1) return 58;
            if (x == -1 && z == 0) return 59;
            if (x == 1 && z == 0) return 78;
        }
        if (z == -5 && Math.abs(x) == 2 && y >= 26 && y <= 29) return x < 0 ? 79 : 88;       // the west splice, the east
        if (z == -5 && Math.abs(x) <= 1 && y == 29) return 77;                             // the south
        if (y == 31) {
            if (x == 0 && z == -6) return 57;                                            // the one lamp over the console
            for (int i = 0; i < 3; i++) if (SPLICES[i].getX() == x && SPLICES[i].getZ() == z) return 70 + i;
        }
        if (y == 18) for (int i = 0; i < 8; i++) if (SPOOLS[i].getX() == x && SPOOLS[i].getZ() == z) return 80 + i;
        if (y == 36) {
            if (z == -14 && x >= -3 && x <= 2) return 30 + x + 3;
            if (x == -14 && z >= -3 && z <= 2) return 38 + 2 - z;
            if (x == 14 && z >= -3 && z <= 2) return 46 + z + 3;
        }
        if (x == 0 && y == 39 && z == 0) return 54;
        if (x == 0 && y == 3 && z == 4) return 55;
        if (y == 31 && Math.abs(x) == 8 && Math.abs(z) == 8) return 23;
        if (x == 20 && y == 13 && z == 0) return 3;
        if (rr > 23.5 && (y == 8 || y == 16 || y == 24 || y == 32 || y == ROOF)) return 22;   // bands of light round the hub
        int[] sh = shaftLocal(x, z);
        if (sh != null) return sh[0] >= 2 && sh[0] <= 3 && sh[1] >= 2 && sh[1] <= 3 && (h == 4 || h == 0) && y < ROOF ? 3 : -1;
        if (rr > 2.5 && rr <= 3.5 && h == 4 && y < 24) return 3;
        if (Math.floorMod(x, 3) != 0 || Math.floorMod(z, 3) != 0) return -1;
        if (y == ROOF && rr > 4.5 && rr <= 16) return 89;                   // the laboratory's, set flush in its roof
        if (h == 7 && y < 32 && rr > 4.5 && rr <= 21) return y == 31 ? 73 + Math.floorMod(Math.floorDiv(x, 3) + Math.floorDiv(z, 3), 3) : 89;
        if (h == 0 && y < ROOF && rr > 3.5 && rr <= HUB_WALL && !(y == 0 && ART.containsKey(cell(x, z)))) {
            int[] f = frame(x, z);
            if (y == 0 && f[2] <= -4 && f[2] >= -6 && f[1] >= 12) return -1;                // not in the tram's lane
            if (at(x, y, z) == CYAN) return -1;
            return y == 24 ? 76 : 89;
        }
        return -1;
    }

    // ---------------------------------------------------------------- the hull, cell by cell

    /** Inside the pressure hull: the ring, the spokes, the hub, the rooms and the bays. The landing deck is not. */
    public static boolean inside(int x, int y, int z) {
        if (y < 0 || y > ROOF) return false;
        double rr = Math.sqrt((double) x * x + (double) z * z);
        if (rr <= HUB) return true;
        if (y > ROOM_TOP) return false;
        int[] f = frame(x, z);
        if (rr >= RING_OUT) {
            if (f[1] >= 124 && f[1] <= ROOM_U1 + 1 && Math.abs(f[2]) <= ROOM_V + 1) return true;
            if (y > 6 || rr >= 133.8) return false;
            return Math.abs(bay(pylonOf(x, z), x, z)[1]) <= 7.8;
        }
        if (y > 6) return false;
        return rr >= RING_IN || Math.abs(f[2]) <= 7;
    }

    /** Whether anything of the station stands in this column: the cheap test before a column is walked. */
    public static boolean column(int x, int z) {
        double rr = Math.sqrt((double) x * x + (double) z * z);
        if (rr <= HUB || rr >= 108 && rr < 136) return true;
        int[] f = frame(x, z);
        if (rr < 108) return Math.abs(f[2]) <= (f[0] == 0 && f[1] <= DECK_U1 ? DECK_V : 8);
        return f[1] <= ROOM_U1 + 2 && Math.abs(f[2]) <= ROOM_V + 2;
    }

    /**
     * What stands in this cell, or null for nothing. Switched cells are {@link #zone}'s and are not answered here.
     * The ring, the spokes and the rooms are pale inside like the hub, and wear a black skin one block thick over every
     * pale face, so the station is still black against the sky. Windows and lights are left open in the skin.
     */
    @Nullable
    public static BlockState at(int x, int y, int z) {
        double rr = Math.sqrt((double) x * x + (double) z * z);
        BlockState s = rr <= HUB ? hub(x, y, z, rr) : frameAt(x, y, z, rr);
        if (y == 0 && (s == FLOOR || s == CYAN)) {
            Boolean ink = ART.get(cell(x, z));
            if (ink != null) return ink ? CYAN : FLOOR;
        }
        if (rr <= HUB) return s;
        if (lined(x, y, z, rr, s)) return PALE;
        if (s != null || y < 1 || y > ROOM_TOP + 1 || inside(x, y, z)) return s;
        return linedAt(x, y - 1, z) || linedAt(x + 1, y, z) || linedAt(x - 1, y, z) || linedAt(x, y, z + 1) || linedAt(x, y, z - 1) ? HULL : null;
    }

    /** A wall or a ceiling of the ring, a spoke, a bay or a room: black in the frame, pale to the people inside. */
    private static boolean lined(int x, int y, int z, double rr, @Nullable BlockState s) {
        return s == HULL && y >= 1 && inside(x, y, z) && !(rr > 108 && rr < 136 && pylon(pylonOf(x, z), x, y, z) == 1);
    }

    private static boolean linedAt(int x, int y, int z) {
        double rr = Math.sqrt((double) x * x + (double) z * z);
        return rr > HUB && lined(x, y, z, rr, frameAt(x, y, z, rr)) && zone(x, y, z) < 0;
    }

    /** The frame outside the hub, before it is lined. */
    @Nullable
    private static BlockState frameAt(int x, int y, int z, double rr) {
        if (y < -15 || y > 31) return null;
        int[] f = frame(x, z);
        int q = f[0], u = f[1], v = f[2];
        if (rr > 108 && rr < 136) {
            int k = pylonOf(x, z);
            if (pylon(k, x, y, z) == 1) return y >= 6 || y < 0 ? DARK : HULL;
            if (rr >= RING_IN && rr < RING_OUT) return ring(x, y, z, rr, k, u, v);
            if (y >= 0 && y <= 6 && rr < 133.8 && (u < 124 || Math.abs(v) > ROOM_V + 1)) {
                double[] b = bay(k, x, z);
                if (Math.abs(b[1]) <= 7.8) {
                    if (y == 0) return FLOOR;
                    if (y == 6) return HULL;
                    if (Math.abs(b[1]) > 6.5 || rr >= 132.5) return y >= 2 && y <= 4 && rr >= 132.5 && Math.abs(b[1]) <= 4.5 ? GLASS : HULL;
                    return null;
                }
            }
        }
        if (rr >= RING_OUT) {
            if (u < 124 || u > ROOM_U1 + 1 || Math.abs(v) > ROOM_V + 1 || y < 0 || y > ROOM_TOP + 1) return null;
            boolean edge = u == ROOM_U1 + 1 || Math.abs(v) == ROOM_V + 1;
            if (y == ROOM_TOP + 1) return edge || u == ROOM_U0 - 1 ? DARK : null;
            if (y == 0) return edge || u < ROOM_U0 ? HULL : q == 3 ? Blocks.GRASS_BLOCK.defaultBlockState() : FLOOR;
            if (y == ROOM_TOP) return q == 3 && !edge && u >= ROOM_U0 + 2 && Math.floorMod(u, 6) != 1 && Math.floorMod(v, 6) != 3 ? GLASS_CYAN : HULL;
            if (u < ROOM_U0) {
                // The neck between the ring's wall and the room's: solid but for the doorway.
                if (Math.abs(v) <= 1 && y <= 3) return null;
                return Math.abs(v) <= 2 && y <= 4 ? CYAN : HULL;
            }
            // Windows: the far wall of every room but Power, whose side walls look along the ring it feeds.
            if (edge && q == 0) return Math.abs(v) == ROOM_V + 1 && y >= 3 && y <= 5 && u >= 132 && u <= 152 && Math.floorMod(u, 4) != 0 ? GLASS : HULL;
            if (edge) return u == ROOM_U1 + 1 && y >= 3 && y <= 5 && Math.abs(v) <= 12 && Math.floorMod(v, 4) != 0 ? GLASS : HULL;
            return null;
        }
        if (rr >= RING_IN) return null;
        // Between hub and ring: the spokes, and over the east one the landing deck.
        if (q == 0 && u >= DECK_U0 && u <= DECK_U1 && Math.abs(v) <= DECK_V) {
            if (y == DECK_Y) {
                boolean rim = Math.abs(v) == DECK_V || u == DECK_U1;
                boolean cross = u >= 36 && u <= 66 && Math.abs(v) <= 1 || u >= 49 && u <= 53 && Math.abs(v) <= 9;
                return rim ? HULL : cross ? CYAN : Math.floorMod(u, 8) == 0 || Math.floorMod(v, 8) == 4 ? DARK : LANE;
            }
            if (y == 7) return Math.abs(v) <= 7 || Math.floorMod(u, 6) == 0 || Math.abs(v) == DECK_V ? DARK : null;
        }
        if (Math.abs(v) > 7 || u <= 22 || y < -1 || y > 7) return null;
        if (y == -1) return Math.abs(v) <= 5 ? DARK : null;
        if (y == 7) return Math.abs(v) <= 2 ? DARK : null;
        if (y == 6) return HULL;
        if (y == 0) return v <= -4 && v >= -6 ? LANE : Math.abs(v) == 7 ? HULL : v == 2 ? CYAN : FLOOR;
        if (Math.abs(v) == 7) return y >= 2 && y <= 4 && u <= 100 && Math.floorMod(u, 8) >= 2 && Math.floorMod(u, 8) <= 5 ? GLASS : HULL;
        if (v == -3 && u >= 34 && u <= 103) return y == 5 || Math.floorMod(u, 6) == 0 ? HULL : GLASS_CYAN;
        return null;
    }

    @Nullable
    private static BlockState ring(int x, int y, int z, double rr, int k, int u, int v) {
        if (y < -2 || y > 7) return null;
        if (y == -2) return rr >= 118.5 && rr < 121.5 ? HULL : null;
        if (y == -1) return rr >= 114.5 && rr < 124.5 ? DARK : null;
        if (y == 7) return rr >= 117.5 && rr < 122.5 ? HULL : null;
        if (y == 6) return HULL;
        boolean lane = rr >= LANE_IN && rr < DIVIDER_IN, walk = rr >= WALK_IN && rr < WALK_OUT;
        boolean junction = Math.abs(v) <= 6;
        if (y == 0) return walk ? (rr >= 121.5 && rr < 122.5 ? CYAN : FLOOR) : lane ? LANE
                : rr >= WALK_OUT && (Math.abs(v) <= 1 || Math.abs(bay(k, x, z)[1]) <= 6.5) || rr < WALK_IN && junction ? FLOOR : HULL;
        if (lane || walk) return null;
        int arc = arc(x, z);
        if (rr < LANE_IN) return junction ? null : HULL;
        if (rr < WALK_IN) return junction ? null : y == 5 || Math.floorMod(arc, 6) == 0 ? HULL : GLASS_CYAN;
        // The outer wall: the door of the room at each junction, the mouth of each pylon's bay, windows between.
        if (Math.abs(v) <= ROOM_V + 1) {
            if (Math.abs(v) <= 1 && y <= 3) return null;
            return Math.abs(v) <= 2 && y <= 4 ? CYAN : HULL;
        }
        double[] b = bay(k, x, z);
        if (Math.abs(b[1]) <= 6.5) return null;
        if (Math.abs(b[1]) <= 7.8) return HULL;
        return y >= 2 && y <= 4 && Math.floorMod(arc, 12) >= 4 ? GLASS : HULL;
    }

    @Nullable
    private static BlockState hub(int x, int y, int z, double rr) {
        if (y > ROOF) {
            // The cap and the mast.
            if (y == 41) return rr <= 17.5 ? HULL : null;
            if (y == 42) return rr <= 7.5 ? DARK : null;
            if (y <= 54) return Math.abs(x) <= 1 && Math.abs(z) <= 1 ? HULL
                    : y == 48 && (z == 0 && Math.abs(x) <= 6 || x == 0 && Math.abs(z) <= 6) ? DARK : null;
            if (y < MAX_Y) return x == 0 && z == 0 ? HULL : y == 58 && (z == 0 && Math.abs(x) <= 3 || x == 0 && Math.abs(z) <= 3) ? DARK : null;
            return null;
        }
        if (y < 0) {
            // The keel: a cone, and a nadir antenna under it.
            if (y >= -7) {
                double lim = HUB + y * 3.0;
                return rr <= lim && (rr > lim - 2.2 || y == -7) ? DARK : null;
            }
            return x == 0 && z == 0 && y > MIN_Y ? HULL : null;
        }
        int[] sh = shaftLocal(x, z);
        if (sh != null && y < ROOF) return shaft(sh[0], sh[1], y, sh[2] == 1);
        int h = y & 7, level = y >> 3;
        boolean wall = rr > HUB_WALL;
        if (y == ROOF) return rr > 16.5 && rr <= 21.5 && Math.floorMod(arc(x, z) / 2, 5) != 0 ? GLASS : rr <= 16.5 ? PALE : HULL;
        int[] f = frame(x, z);
        int q = f[0], u = f[1], v = f[2];
        if (h == 0) {
            if (wall) return level == 0 && Math.abs(v) <= 6 ? (v <= -4 ? LANE : FLOOR) : HULL;
            return switch (level) {
                case 0 -> v <= -4 && v >= -6 && u >= 12 ? LANE : rr >= 11.5 && rr < 12.5 ? CYAN : FLOOR;
                case 2 -> rr >= 6.5 && rr < 7.5 ? CYAN : FLOOR;
                case 3 -> rr >= 8.5 && rr < 9.5 ? CYAN : DARK;
                case 4 -> rr >= 15.5 && rr < 16.5 ? CYAN : FLOOR;
                default -> FLOOR;
            };
        }
        if (wall) {
            switch (level) {
                case 0 -> { if (Math.abs(v) <= 6 && h <= 5) return null; }
                case 1 -> {
                    if (q == 0 && Math.abs(v) <= 1 && h <= 3) return u == LOCK_OUTER_X ? HATCH : null;
                    if (q == 0 && Math.abs(v) <= 2 && h <= 4) return CYAN;
                    if (q == 2 && h >= 2 && h <= 5 && Math.abs(v) <= 14) return Math.floorMod(v, 5) == 0 ? HULL : GLASS;
                }
                case 2 -> { if (h >= 2 && h <= 4 && Math.floorMod(arc(x, z) / 2, 8) < 2) return GLASS; }
                case 3 -> { if ((q == 0 || q == 2) && Math.abs(v) <= 3 && h <= 5) return CYAN; }
                default -> { if (h >= 2 && h <= 6 && Math.floorMod(arc(x, z) / 3, 4) != 0) return GLASS; }
            }
            return rr <= 23.5 && h <= 6 ? PALE : HULL;                                 // pale inside, black to the sky
        }
        if (h == 7 && level <= 3) return PALE;                                     // a ceiling, the lights set flush in it
        if (rr <= 3.5 && level == 3) return rr > 2.5 ? TUBE : null;                // the trunk in the core is a tube: the carrier shows in it
        if (rr <= 3.5 && y < 32) return HULL;                                       // the trunk
        if (level == 1) {
            // The airlock chamber, and the refuge locker room round it.
            if (x >= LOCK_INNER_X && Math.abs(z) <= 3) {
                if (x == LOCK_INNER_X) return Math.abs(z) <= 1 && h <= 3 ? HATCH : Math.abs(z) <= 2 && h <= 4 ? CYAN : HULL;
                return Math.abs(z) == 3 || h >= 5 ? HULL : null;
            }
            if (x == 5 && Math.abs(z) <= 8) return Math.abs(z) <= 1 && h <= 3 ? null : HULL;
            if (Math.abs(z) == 8 && x >= 5) return HULL;
        }
        if (level == 3 && z == 0 && Math.abs(x) >= 4) {
            if (Math.abs(x) <= 17) return h >= 2 && h <= 4 && Math.floorMod(x, 4) == 2 ? TINTED : PALE;
            return h >= 5 ? PALE : null;
        }
        return null;
    }

    // ---------------------------------------------------------------- drawing

    /**
     * Draws one chunk: the hull into empty air, the switched cells as {@code bits} has them, then the fittings.
     * The origin is chunk-aligned, so local chunks are world chunks.
     */
    public static void draw(ServerLevel level, BlockPos o, int chunkX, int chunkZ, long bits) {
        BoundingBox box = new BoundingBox(chunkX << 4, level.getMinBuildHeight(), chunkZ << 4, (chunkX << 4) + 15, level.getMaxBuildHeight() - 1, (chunkZ << 4) + 15);
        Builder b = Builder.live(level, box, o, Rotation.NONE);
        int x0 = (chunkX << 4) - o.getX(), z0 = (chunkZ << 4) - o.getZ();
        if (x0 > MAX_X || x0 + 15 < MIN_X || z0 > MAX_Z || z0 + 15 < MIN_Z) return;
        for (int x = x0; x <= x0 + 15; x++)
            for (int z = z0; z <= z0 + 15; z++) {
                if (!column(x, z)) continue;
                for (int y = MIN_Y; y <= MAX_Y; y++) {
                    int zone = zone(x, y, z);
                    if (zone >= 0) {
                        BlockState want = state(zone, bits);
                        if (!want.isAir() && b.get(x, y, z).isAir()) b.set(x, y, z, want);
                        continue;
                    }
                    BlockState s = at(x, y, z);
                    if (s != null && b.get(x, y, z).isAir()) b.set(x, y, z, s);
                }
            }
        dress(new Ctx(b, x0, z0, false));
    }

    /** The fitting designed for this cell, or null: the hull rule keeps it where it stands. */
    @Nullable
    public static Block fitting(ServerLevel level, int x, int y, int z) {
        if (!planned) {
            synchronized (FIXED) {
                if (!planned) {
                    // A dry run of the fittings into a builder that can write nowhere fills the map.
                    dress(new Ctx(Builder.live(level, new BoundingBox(0, -4000, 0, 0, -4000, 0), BlockPos.ZERO, Rotation.NONE), 0, 0, true));
                    planned = true;
                }
            }
        }
        return FIXED.get(BlockPos.asLong(x, y, z));
    }

    /** Whether this cell was fitted with a machine that can be taken: not one laid in the floor or a wall, nor one the story is worked by. */
    public static boolean machine(ServerLevel level, int x, int y, int z) {
        Block f = fitting(level, x, y, z);
        return f != null && com.tmac2k.allclear.world.Fixtures.fromAnotherMod(f.defaultBlockState()) && zone(x, y, z) < 0 && at(x, y, z) == null
                && com.tmac2k.allclear.sky.CanopyStory.fixture(new BlockPos(x, y, z)) < 0;
    }

    private static final java.util.Map<Long, Block> FIXED = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile boolean planned;

    /** The chunk being fitted out (its low corner, station frame), or everything for the dry run. */
    private record Ctx(Builder b, int x0, int z0, boolean all) {
        boolean hits(int xa, int za, int xb, int zb) {
            return all || Math.max(xa, xb) >= x0 && Math.min(xa, xb) <= x0 + 15 && Math.max(za, zb) >= z0 && Math.min(za, zb) <= z0 + 15;
        }
    }

    /** A place to author in: a quadrant frame (u outward, v across, directions with east outward) on a floor. */
    private record Frame(Ctx c, int q, int floor) {
        int x(int u, int v) { return frameX(q, u, v); }
        int z(int u, int v) { return frameZ(q, u, v); }
        Direction face(Direction d) { return frameFace(q, d); }

        void put(int u, int dy, int v, BlockState s) {
            int x = x(u, v), y = floor + dy, z = z(u, v);
            FIXED.put(BlockPos.asLong(x, y, z), s.getBlock());
            c.b.set(x, y, z, s);
        }
        /** A vanilla state written for the east frame, turned to this one. */
        void set(int u, int dy, int v, BlockState s) { put(u, dy, v, s.rotate(ROT[q])); }
        void box(int u0, int u1, int dy0, int dy1, int v0, int v1, BlockState s) {
            for (int u = u0; u <= u1; u++) for (int dy = dy0; dy <= dy1; dy++) for (int v = v0; v <= v1; v++) set(u, dy, v, s);
        }
        /** A machine from the pack (or its stand-in), facing a frame direction. */
        void fix(int u, int dy, int v, String id, BlockState or, Direction facing) {
            put(u, dy, v, Porchlight.turned(Porchlight.mod(id, or), face(facing)));
        }
        void fixBox(int u0, int u1, int dy0, int dy1, int v0, int v1, String id, BlockState or, Direction facing) {
            for (int u = u0; u <= u1; u++) for (int dy = dy0; dy <= dy1; dy++) for (int v = v0; v <= v1; v++) fix(u, dy, v, id, or, facing);
        }
        /** A row of machines along u from here, every cell: an empty id leaves a gap. */
        void row(int u, int dy, int v, Direction facing, BlockState or, String... ids) {
            for (int i = 0; i < ids.length; i++) if (!ids[i].isEmpty()) fix(u + i, dy, v, ids[i], or, facing);
        }
        void rowV(int u, int dy, int v, Direction facing, BlockState or, String... ids) {
            for (int i = 0; i < ids.length; i++) if (!ids[i].isEmpty()) fix(u, dy, v + i, ids[i], or, facing);
        }
        /** A sign facing a frame direction: the block behind it holds it up. */
        void sign(int u, int dy, int v, Direction facing, String... lines) {
            int x = x(u, v), y = floor + dy, z = z(u, v);
            BlockState s = Blocks.WARPED_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, face(facing));
            FIXED.put(BlockPos.asLong(x, y, z), s.getBlock());
            c.b.set(x, y, z, s);
            c.b.data(x, y, z, tag -> tag.put("front_text", signText(lines)));
        }
        /** Something only the pack has: nothing stands in for it. */
        void opt(int u, int dy, int v, String id, Direction facing) {
            BlockState s = Porchlight.mod(id, AIR);
            if (!s.isAir()) put(u, dy, v, Porchlight.turned(s, face(facing)));
        }
        void lever(int u, int dy, int v, AttachFace on, Direction facing) {
            put(u, dy, v, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, on).setValue(LeverBlock.FACING, face(facing)));
        }
        void button(int u, int dy, int v, AttachFace on, Direction facing) {
            put(u, dy, v, Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, on).setValue(ButtonBlock.FACING, face(facing)));
        }
        void lectern(int u, int dy, int v, Direction facing, String title, String... pages) {
            int x = x(u, v), y = floor + dy, z = z(u, v);
            FIXED.put(BlockPos.asLong(x, y, z), Blocks.LECTERN);
            c.b.lectern(x, y, z, face(facing), Builder.book(title, "STEWARD", pages));
        }
        void stock(int u, int dy, int v, String item, int count) {
            set(u, dy, v, Blocks.BARREL.defaultBlockState());
            c.b.data(x(u, v), floor + dy, z(u, v), tag -> {
                CompoundTag stack = new CompoundTag();
                stack.putByte("Slot", (byte) 13);
                stack.putString("id", item);
                stack.putInt("count", count);
                ListTag items = new ListTag();
                items.add(stack);
                tag.put("Items", items);
            });
        }
        void chest(int u, int dy, int v, Direction facing, String table) {
            c.b.chest(x(u, v), floor + dy, z(u, v), face(facing), ResourceLocation.fromNamespaceAndPath("allclear", "chests/" + table));
        }
        BlockState chair(Direction look) {
            return ModBlocks.HULL_PLATE_DARK_STAIRS.get().defaultBlockState().setValue(StairBlock.FACING, look.getOpposite());
        }
    }

    private static CompoundTag signText(String... lines) {
        CompoundTag text = new CompoundTag();
        ListTag messages = new ListTag();
        int pad = lines.length < 3 ? 1 : 0;
        for (int i = 0; i < 4; i++) {
            int k = i - pad;
            messages.add(StringTag.valueOf("\"" + (k >= 0 && k < lines.length ? lines[k] : "") + "\""));
        }
        text.put("messages", messages);
        text.putString("color", "white");
        text.putBoolean("has_glowing_text", true);
        return text;
    }

    private static final BlockState SLAB = ModBlocks.HULL_PLATE_DARK_SLAB.get().defaultBlockState();
    private static final BlockState TOP_SLAB = SLAB.setValue(SlabBlock.TYPE, SlabType.TOP);
    private static final BlockState SCREEN = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState COPPER = Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState();
    private static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState();
    private static final Direction N = Direction.NORTH, S = Direction.SOUTH, E = Direction.EAST, W = Direction.WEST, UP = Direction.UP;

    private static void dress(Ctx c) {
        if (c.hits(-25, -25, 25, 25)) {
            concourse(new Frame(c, 0, 0));
            control(new Frame(c, 0, 8));
            archive(new Frame(c, 0, 16));
            core(new Frame(c, 0, 24));
            timing(new Frame(c, 0, 32));
        }
        if (c.hits(24, -14, 78, 14)) deck(new Frame(c, 0, DECK_Y));
        for (int q = 0; q < 4; q++) {
            Frame f = new Frame(c, q, 0);
            if (c.hits(f.x(100, -18), f.z(100, -18), f.x(160, 18), f.z(160, 18))) {
                stop(f);
                switch (q) {
                    case 0 -> power(f);
                    case 1 -> commons(f);
                    case 2 -> quarters(f);
                    default -> garden(f);
                }
            }
            if (c.hits(f.x(24, -7), f.z(24, -7), f.x(112, 7), f.z(112, 7))) spoke(f);
        }
        if (c.hits(-25, -25, 25, 25)) stairSigns(new Frame(c, 0, 0));
        for (int k = 0; k < 8; k++) if (c.hits(PX[k] - 16, PZ[k] - 16, PX[k] + 16, PZ[k] + 16)) bayFittings(c, k);
        ringSigns(c);
    }

    /** Which level this is and what is above and below it, beside both stair doors of every level; and a directory where people come in. */
    private static void stairSigns(Frame f) {
        String[] name = {"CONCOURSE", "TRAFFIC CONTROL", "ARCHIVE", "SWITCHING CORE", "TIMING"}, near = {"TRAM", "CONTROL", "ARCHIVE", "CORE", "TIMING"};
        for (int level = 0; level < LEVELS; level++) {
            String up = level + 1 < LEVELS ? "UP: " + near[level + 1] : "", down = level > 0 ? "DOWN: " + near[level - 1] : "";
            f.sign(8, level * 8 + 2, -9, W, "LEVEL " + level, name[level], up.isEmpty() ? down : up, up.isEmpty() ? "" : down);
            f.sign(-8, level * 8 + 2, 9, E, "LEVEL " + level, name[level], up.isEmpty() ? down : up, up.isEmpty() ? "" : down);
        }
        f.sign(4, 10, 3, W, "4 TIMING", "3 CORE", "2 ARCHIVE", "0 TRAM, RING");
        f.sign(4, 10, -3, W, "YOU ARE ON", "LEVEL 1", "STAIRS: N-E", "AND S-W");
    }

    // ---------------------------------------------------------------- hub level 0: the concourse

    private static void concourse(Frame f) {
        // The dispatcher's desk round the trunk: the tram's clock, its controls, and the brake.
        for (int[] p : new int[][]{{-5, -2}, {-5, 0}, {-5, 2}, {5, -2}, {5, 0}, {5, 2}, {-2, -5}, {0, -5}, {2, -5}, {-2, 5}, {2, 5}})
            f.set(p[0], 1, p[1], HULL);
        f.set(0, 1, 5, HULL);
        f.lever(0, 2, 5, AttachFace.FLOOR, S);
        f.sign(0, 1, 6, S, "TRAM BRAKE", "EMERGENCY", "USE ONLY", "THANK YOU");
        f.fix(-5, 2, 0, "create:controls", Blocks.LECTERN.defaultBlockState(), W);
        f.fix(5, 2, 0, "create:controls", Blocks.LECTERN.defaultBlockState(), E);
        for (int x : new int[]{-2, 2}) {
            f.fix(x, 2, -5, "create:cyan_nixie_tube", Blocks.SEA_LANTERN.defaultBlockState(), N);
            f.fix(x, 2, 5, "create:cyan_nixie_tube", Blocks.SEA_LANTERN.defaultBlockState(), S);
        }
        f.fix(0, 2, -5, "create:display_link", COPPER, N);
        f.fix(-5, 2, -2, "create:stock_ticker", SCREEN, W);
        f.fix(5, 2, 2, "create:track_signal", COPPER, E);
        f.sign(0, 2, -6, N, "GOOD MORNING", "CANOPY", "BAND KEEPING", "STATION");
        f.sign(-6, 1, 0, W, "LEVEL 4 TIMING", "LEVEL 3 CORE", "LEVEL 2 ARCHIVE", "LEVEL 1 CONTROL");
        f.sign(6, 1, 0, E, "STAIRS:", "NORTH-EAST", "SOUTH-WEST", "MIND THE STEP");
        // Four berths, one inside each gate: a kiosk with the call button, a bench, a board.
        for (int q = 0; q < 4; q++) {
            Frame g = new Frame(f.c, q, 0);
            g.set(19, 1, 4, HULL);
            g.button(19, 2, 4, AttachFace.FLOOR, E);
            g.sign(18, 1, 4, W, "TRAM", "TO THE RING", "PRESS ONCE", "THANK YOU");
            g.set(17, 1, 6, g.chair(N));
            g.set(16, 1, 6, g.chair(N));
            g.set(15, 1, 6, Blocks.FLOWERING_AZALEA.defaultBlockState());
            g.sign(22, 6, 2, W, new String[][]{{"EAST", "POWER", "DISTRIBUTION"}, {"SOUTH", "STAFF", "COMMONS"}, {"WEST", "STAFF", "QUARTERS"}, {"NORTH", "GARDEN"}}[q]);
            g.set(14, 1, -7, COPPER);                                               // the buffer at the end of the lane
            g.set(14, 1, -3, COPPER);
        }
        f.chest(-8, 1, -14, S, "canopy_stores");
        f.fix(5, 2, -2, "supplementaries:globe", Blocks.LODESTONE.defaultBlockState(), E);
        f.fix(-10, 1, -14, "create:item_vault", Blocks.BARREL.defaultBlockState(), S);
        f.fix(-12, 1, -14, "create:packager", COPPER, S);
        f.fix(-14, 1, -14, "create:stock_link", COPPER, S);
        f.fix(8, 1, 14, "create:rotation_speed_controller", COPPER, N);
        f.fix(10, 1, 14, "create:gearbox", COPPER, N);
        f.fix(12, 1, 14, "mekanism:chargepad", Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), N);
    }

    // ---------------------------------------------------------------- hub level 1: airlock, refuge lockers, traffic control

    private static void control(Frame f) {
        // The refuge: lockers down both walls, a bench between, the house rule.
        for (int x = 7; x <= 16; x += 1) {
            if (x == 11 || x == 12) continue;
            for (int dy = 1; dy <= 2; dy++) {
                f.fix(x, dy, -7, "mekanism:personal_chest", Blocks.BARREL.defaultBlockState(), S);
                f.fix(x, dy, 7, "mekanism:personal_chest", Blocks.BARREL.defaultBlockState(), N);
            }
            f.set(x, 3, -7, HULL);
            f.set(x, 3, 7, HULL);
        }
        for (int x = 8; x <= 14; x++) for (int z = -2; z <= 2; z++) f.set(x, 1, z, Blocks.CYAN_CARPET.defaultBlockState());
        for (int z : new int[]{-4, 4}) for (int x = 9; x <= 13; x++) f.set(x, 1, z, f.chair(z < 0 ? S : N));
        f.sign(11, 2, -7, S, "VISITOR LOCKERS", "YOUR THINGS", "ARE SAFE HERE");
        f.sign(12, 2, 7, N, "IF YOU ARE", "UNWELL YOU WILL", "BE BROUGHT", "BACK HERE");
        f.sign(17, 3, 2, W, "AIRLOCK", "ONE DOOR", "AT A TIME");
        f.fix(17, 1, 0, "supplementaries:doormat", Blocks.CYAN_CARPET.defaultBlockState(), W);
        f.opt(5, 3, 0, "supplementaries:clock_block", E);
        f.fix(6, 1, -5, "mekanism:chargepad", Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), E);
        f.fix(6, 1, 5, "mekanism:chargepad", Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), E);
        f.stock(11, 1, 7, "minecraft:golden_carrot", 8);
        f.stock(12, 1, -7, "minecraft:bread", 12);
        f.chest(16, 1, 5, W, "canopy_lockers");
        f.set(6, 1, -7, Blocks.FLOWERING_AZALEA.defaultBlockState());
        f.set(6, 1, 7, Blocks.FLOWERING_AZALEA.defaultBlockState());

        // Traffic control: two tiers of consoles facing the long west window.
        for (int z = -12; z <= 12; z++) {
            if (z == 0) continue;
            int tier = Math.floorMod(z, 3);
            f.set(-19, 1, z, HULL);
            if (tier == 0) f.fix(-19, 2, z, "create:display_board", SCREEN, E);
            else if (tier == 1) f.set(-19, 2, z, TINTED);
            else f.fix(-19, 2, z, "ae2:crafting_monitor", SCREEN, E);
            if (tier == 0) f.set(-17, 1, z, f.chair(W));
        }
        for (int z = -9; z <= 7; z++) {
            if (Math.abs(z) <= 1) continue;
            f.set(-13, 1, z, HULL);
            f.fix(-13, 2, z, Math.floorMod(z, 2) == 0 ? "create:cyan_nixie_tube" : "refinedstorage:cyan_grid", Math.floorMod(z, 2) == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : TINTED, E);
            if (Math.floorMod(z, 3) == 0) f.set(-11, 1, z, f.chair(W));
        }
        f.lectern(-15, 1, 0, W, "Traffic", "Outbound: routed ARGUS.\nThis station: suppression.\n\nMars band: occupied.\nChannel occupied since: day seven.\n\nI keep the band clear so that nothing confusing reaches them.",
                "Inbound from Mars: 14,612 messages.\nReceived: all.\nFiled: all.\nDelivered: none yet.\n\nEvery one is kept on level 2. Please ask if you would like to see the racks.",
                "Unsigned transmitters allowed on the Mars band: none.\n\nGood morning.");
        f.sign(-8, 3, -4, E, "TRAFFIC CONTROL", "OUTBOUND: ARGUS", "THIS STATION:", "SUPPRESSION");
        f.sign(-8, 3, 4, E, "MARS BAND", "OCCUPIED", "SINCE DAY 7");
        f.sign(-8, 2, 4, E, "INBOUND: FILED", "OUTBOUND:", "SIGNED ONLY");
        for (int z : new int[]{-4, 4}) for (int dy = 1; dy <= 3; dy++) f.set(-9, dy, z, HULL);
        for (int z : new int[]{-15, 15}) {
            int m = z < 0 ? -1 : 1;                                                 // clear of the stair shafts
            f.fix(10 * m, 1, z, "ae2:wireless_access_point", Blocks.END_ROD.defaultBlockState(), UP);
            f.fix(12 * m, 1, z, "mekanism:qio_dashboard", SCREEN, z < 0 ? S : N);
            f.fix(14 * m, 1, z, "refinedstorage:cyan_network_transmitter", COPPER, z < 0 ? S : N);
        }
        // Corrections: what was said goes in, what is sent comes out.
        for (int z = -12; z <= -10; z++) {
            f.set(-13, 1, z, HULL);
            f.fix(-13, 2, z, "ae2:inscriber", COPPER, E);
            f.fix(-12, 1, z, "industrialforegoing:conveyor", Blocks.GRAY_CARPET.defaultBlockState(), S);
        }
        f.fix(-13, 1, -13, "mekanism:logistical_sorter", COPPER, E);
        f.sign(-12, 2, -11, E, "CORRECTIONS", "IN: AS SPOKEN", "OUT: AS SENT");
        f.lectern(-11, 1, -11, E, "Corrections", "From the surface, day 3: \"Is anyone receiving? Please.\"\nForwarded as: \"Survey proceeding.\"\nReason filed: tone.",
                "From the surface, day 9: \"There are people here. They aren't right.\"\nForwarded as: \"Local population welcoming.\"\nReason filed: accuracy. They are welcoming.",
                "From Marian Colony, day 7: \"Pilgrim, we are not receiving you. Say again.\"\nForwarded to the surface: nothing.\nReason filed: it seemed kinder.");
        f.fix(-17, 1, 14, "mekanism:teleporter", COPPER, UP);
        f.fix(4, 1, -14, "ae2:spatial_io_port", COPPER, S);
        f.fix(-4, 1, 14, "mekanism:security_desk", HULL, N);
        f.sign(-4, 2, 13, N, "SECURITY", "NOTHING TO", "REPORT");
    }

    // ---------------------------------------------------------------- hub level 2: the Message Archive

    public static final String[] SPLICE_NAMES = {"SOUTH", "WEST", "EAST"};
    public static final String[] SPOOL_NAMES = {"ADEYEMI", "VOSS", "CASTILLO", "MORI", "HADDAD", "YOURS", "ANA", "YOUR REPORT"};

    private static void archive(Frame f) {
        // Eight spools round the trunk, each on its own stand under its own name.
        Direction[] out = {N, E, E, E, S, W, W, W};
        for (int i = 0; i < SPOOLS.length; i++) {
            BlockPos p = SPOOLS[i];
            f.set(p.getX(), 1, p.getZ(), HULL);
            f.put(p.getX(), 2, p.getZ(), Blocks.LODESTONE.defaultBlockState());                  // a reel on its stand
            f.sign(p.getX() + out[i].getStepX(), 1, p.getZ() + out[i].getStepZ(), out[i], "SPOOL " + (i + 1), SPOOL_NAMES[i], i == 6 ? "40 YEARS" : i == 7 ? "AS SPOKEN" : "FROM HOME", "UNDELIVERED");
        }
        // The racks: every message Mars has sent, in ranks radiating from the middle.
        BlockState[] rack = {COPPER, HULL, TINTED, COPPER, DARK};
        for (int k = 0; k < 16; k++) {
            double a = Math.toRadians(11.25 + 22.5 * k);
            Direction face = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? (Math.sin(a) > 0 ? S : N) : (Math.cos(a) > 0 ? E : W);
            for (int r = 11; r <= 19; r++) {
                int x = (int) Math.round(Math.cos(a) * r), z = (int) Math.round(Math.sin(a) * r);
                if (shaftLocal(x, z) != null || shaftLocal(x + 1, z) != null || shaftLocal(x - 1, z) != null || shaftLocal(x, z + 1) != null || shaftLocal(x, z - 1) != null) continue;
                for (int dy = 1; dy <= 4; dy++)
                    f.put(x, dy, z, dy == 4 ? HULL : Math.floorMod(r + dy + k, 5) == 0 ? Porchlight.turned(Porchlight.mod("megacells:mega_crafting_monitor", SCREEN), face) : Porchlight.turned(Porchlight.mod("ae2:drive", rack[Math.floorMod(r * 2 + dy * 3 + k, rack.length)]), face));
            }
        }
        f.lectern(0, 1, -9, N, "The Undelivered", "They write to you every day. I've kept every one.\n\nIt seemed kinder to wait until you were settled.",
                "A spool case holds three. The racks will copy any three you choose.\n\nThe originals stay filed. I am careful with them.",
                "Received: 14,612.\nDelivered: 0.\nLost: 0.\n\nNothing has ever been lost here.");
        f.sign(0, 3, -4, N, "MESSAGE ARCHIVE", "RECEIVED 14,612", "DELIVERED 0", "LOST 0");
        f.sign(0, 3, 4, S, "USE A SPOOL", "TO READ IT", "PLEASE LEAVE", "IT HERE");
        f.set(-2, 1, -9, f.chair(N));
        f.set(2, 1, -9, f.chair(N));
        for (int[] p : new int[][]{{-9, -3}, {-9, 3}, {9, -3}, {9, 3}}) {
            f.set(p[0], 1, p[1], HULL);
            f.fix(p[0], 2, p[1], "ae2:cell_workbench", Blocks.CARTOGRAPHY_TABLE.defaultBlockState(), p[0] < 0 ? W : E);
        }
        f.fix(-3, 1, 9, "ae2:io_port", COPPER, S);
        f.fix(3, 1, 9, "mekanism:qio_drive_array", COPPER, S);
        f.sign(-3, 2, 9, S, "COPYING", "PLEASE WAIT");
        f.fix(0, 1, 9, "ae2:molecular_assembler", TINTED, UP);
        // A dead-letter office: six boxes for six of the crew, all of them full.
        for (int x = -3; x <= 2; x++) f.fix(x, 2, 21, "create:white_postbox", Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, N), N);
        for (int x = -3; x <= 2; x++) f.set(x, 1, 21, HULL);
        f.sign(0, 3, 21, N, "MAIL TO CREW", "HELD", "6 BOXES", "SEALED");
        f.set(0, 3, 22, HULL);
    }

    private static BlockState full(BlockState shelf) {
        for (var p : net.minecraft.world.level.block.ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES) shelf = shelf.setValue(p, true);
        return shelf;
    }

    // ---------------------------------------------------------------- hub level 3: the Switching Core

    private static void core(Frame f) {
        // The heart: the trunk is a tube with the carrier showing in it (switched cells), a coil round its foot and
        // its head, and a quantum bridge facing the console (the band round the bridge is switched too).
        for (int dy = 1; dy <= 6; dy += 5)
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r <= 3.5 || r > 4.6 || z == 0) continue;
                f.fix(x, dy, z, "mekanism:supercharged_coil", COPPER, UP);
            }
        // The three runs from the trunk to the splices, in the floor, to be read from the console.
        for (int z = 5; z <= 10; z++) f.fix(0, 0, z, "factory_blocks:cables", CYAN, UP);
        for (int x = -11; x <= -5; x++) f.fix(x, 0, -6, "factory_blocks:cables", CYAN, UP);
        for (int z = -5; z <= -2; z++) f.fix(-5, 0, z, "factory_blocks:cables", CYAN, UP);
        for (int x = 5; x <= 12; x++) f.fix(x, 0, 6, "factory_blocks:cables", CYAN, UP);
        for (int z = 2; z <= 5; z++) f.fix(5, 0, z, "factory_blocks:cables", CYAN, UP);
        // The console's wings.
        for (int x : new int[]{-3, 3}) {
            f.set(x, 1, -7, HULL);
            f.fix(x, 2, -7, "ae2:crafting_monitor", TINTED, N);
        }
        f.fix(1, 2, -7, "create:controls", SLAB, N);
        // Machines that belong to a switching room, clear of the aisles.
        f.fix(-16, 1, -6, "mekanism:quantum_entangloporter", COPPER, E);
        f.fix(16, 1, 6, "mekanism:quantum_entangloporter", COPPER, W);
        f.fix(-8, 1, -12, "ae2:molecular_assembler", TINTED, UP);
        f.fix(8, 1, 12, "ae2:molecular_assembler", TINTED, UP);
        f.fix(-10, 1, -12, "ae2:crystal_resonance_generator", COPPER, UP);
        f.fix(10, 1, 12, "ae2:crystal_resonance_generator", COPPER, UP);
        for (int x = -1; x <= 1; x++) for (int dy = 2; dy <= 4; dy++)
            f.fix(x, dy, -5, x == 0 && dy == 3 ? "ae2:quantum_link" : "ae2:quantum_ring", x == 0 && dy == 3 ? TINTED : COPPER, N);
        f.set(0, 1, -5, HULL);
        f.set(-1, 1, -5, HULL);
        f.set(1, 1, -5, HULL);
        // The carrier console, in front of the bridge.
        f.set(0, 1, -7, HULL);
        f.set(-1, 1, -7, SLAB);
        f.set(1, 1, -7, HULL);
        f.lever(0, 2, -7, AttachFace.FLOOR, N);
        f.sign(0, 1, -8, N, "CARRIER", "ON SINCE DAY 7", "PULL TO", "TAKE IT DOWN");
        // The other answer: a button that leaves it on.
        f.set(-2, 1, -7, HULL);
        f.button(-2, 2, -7, AttachFace.FLOOR, N);
        f.sign(-2, 1, -8, N, "SEND", "STEWARD SENDS IT", "CARRIER STAYS", "");
        // Ranks: drives against the hull, crafting processors in the row before them, an aisle between.
        String[] cpu = {"ae2:crafting_unit", "ae2:crafting_accelerator", "ae2:64k_crafting_storage", "ae2:crafting_monitor", "megacells:mega_crafting_unit", "megacells:1m_crafting_storage", "ae2:crafting_accelerator"};
        for (int side = -1; side <= 1; side += 2) {
            Direction in = side < 0 ? S : N;
            for (int x = -12; x <= 12; x++) {
                int far = 18 * side, near = 14 * side;
                if (Math.sqrt(x * x + far * far) <= 21.5 && shaftLocal(x, far) == null && shaftLocal(x - side, far) == null)
                    for (int dy = 1; dy <= 5; dy++) f.fix(x, dy, far, dy == 5 ? "ae2:energy_acceptor" : "ae2:drive", dy == 5 ? HULL : dy % 2 == 0 ? PALE : COPPER, in);
                if (Math.abs(x) >= 2 && shaftLocal(x, near) == null && shaftLocal(x, near + side) == null && shaftLocal(x, near - side) == null && shaftLocal(x - 1, near) == null && shaftLocal(x + 1, near) == null)
                    for (int dy = 1; dy <= 3; dy++) f.fix(x, dy, near, cpu[Math.floorMod(x * 3 + dy, cpu.length)], Math.floorMod(x + dy, 3) == 0 ? PALE : HULL, in.getOpposite());
            }
        }
        // The three splice points: a stand, the socket (a switched cell), a plate.
        Direction[] plate = {S, W, E};
        for (int i = 0; i < 3; i++) {
            BlockPos p = SPLICES[i];
            f.set(p.getX(), 1, p.getZ(), HULL);
            f.sign(p.getX() + plate[i].getStepX(), 1, p.getZ() + plate[i].getStepZ(), plate[i], "LINK " + SPLICE_NAMES[i], "CARRIER TRUNK", "DO NOT REMOVE,", "PLEASE");
            f.fix(p.getX() - plate[i].getStepX(), 1, p.getZ() - plate[i].getStepZ(), "ae2:pattern_provider", COPPER, plate[i]);
            f.sign(p.getX() - 2 * plate[i].getStepX(), 1, p.getZ() - 2 * plate[i].getStepZ(), plate[i].getOpposite(), "LINK", SPLICE_NAMES[i]);
        }
        // The hand wheels by the outer doors, and what they are for.
        for (int i = 0; i < 2; i++) {
            BlockPos w = WHEELS[i];
            f.set(w.getX(), 1, w.getZ(), HULL);
            f.lever(w.getX(), 2, w.getZ(), AttachFace.FLOOR, i == 0 ? W : E);
            f.sign(w.getX() + (i == 0 ? -1 : 1), 1, w.getZ(), i == 0 ? W : E, i == 0 ? "OUTER DOOR EAST" : "OUTER DOOR WEST", "SEAL BY HAND", "IN AN", "EMERGENCY");
        }
        f.fix(16, 1, -3, "mekanism:industrial_alarm", ALARM_OFF, UP);
        f.fix(-16, 1, 3, "mekanism:industrial_alarm", ALARM_OFF, UP);
        for (int[] p : new int[][]{{7, -3}, {-7, 3}, {7, 3}, {-7, -3}}) {
            f.fix(p[0], 1, p[1], "ae2:spatial_pylon", BARS, UP);
            f.fix(p[0], 2, p[1], "ae2:spatial_pylon", BARS, UP);
            f.fix(p[0], 3, p[1], "ae2:spatial_pylon", BARS, UP);
        }
        f.lectern(4, 1, -8, N, "Switching Core", "The Mars band is held from this room.\n\nWhat leaves Earth goes by ARGUS. What would answer it stops here.",
                "The carrier holds the Mars band. While it is up, nothing unsigned is heard.\n\nIt has been up since day seven. It has never failed.",
                "If you are reading this at the console: please leave it on.\n\nI would like to explain why.");
        f.sign(-4, 1, -8, N, "SWITCHING CORE", "8 PYLONS", "1 CARRIER", "0 ERRORS");
    }

    // ---------------------------------------------------------------- hub level 4: the Precision Timing Laboratory

    private static void timing(Frame f) {
        // Three clocks, each before its panel of six phase lamps (the lamps are switched cells).
        Direction[] faces = {S, E, W};
        for (int i = 0; i < 3; i++) {
            BlockPos p = CLOCKS[i];
            Direction face = faces[i], side = face.getClockWise();
            f.set(p.getX(), 1, p.getZ(), HULL);
            f.fix(p.getX(), 2, p.getZ(), "create:cuckoo_clock", Blocks.LODESTONE.defaultBlockState(), face);
            for (int k = -3; k <= 2; k++) for (int dy = 1; dy <= 3; dy++) {
                int x = i == 0 ? k : i == 1 ? -14 : 14, z = i == 0 ? -14 : k;      // under the six lamps of its dial
                if (dy == 2 && (k == -2 || k == 1)) f.fix(x, dy, z, "create:cyan_nixie_tube", Blocks.SEA_LANTERN.defaultBlockState(), face);
                else f.set(x, dy, z, dy == 3 ? TINTED : HULL);
            }
            f.sign(p.getX() + side.getStepX(), 1, p.getZ() + side.getStepZ(), face, "CLOCK " + (char) ('A' + i), "PHASE 0", "PLEASE DO", "NOT ADJUST");
            f.set(p.getX() - side.getStepX(), 1, p.getZ() - side.getStepZ(), HULL);
            f.fix(p.getX() - side.getStepX(), 2, p.getZ() - side.getStepZ(), "justdirethings:time_crystal_cluster", Blocks.AMETHYST_CLUSTER.defaultBlockState(), UP);
        }
        // The crystal cradle in the middle, four lasers trained on it.
        f.fix(0, 1, 0, "ae2:charger", Blocks.LODESTONE.defaultBlockState(), UP);
        f.fix(0, 2, 0, "mekanismgenerators:laser_focus_matrix", Blocks.AMETHYST_CLUSTER.defaultBlockState(), UP);
        for (int[] p : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, 1}, {-1, 1}, {1, -1}}) f.set(p[0], 1, p[1], p[0] != 0 && p[1] != 0 ? HULL : SLAB);
        Direction[] aim = {W, E, N, S};
        int[][] gun = {{6, 0}, {-6, 0}, {0, 6}, {0, -6}};
        for (int i = 0; i < 4; i++) {
            f.set(gun[i][0], 1, gun[i][1], HULL);
            f.fix(gun[i][0], 2, gun[i][1], "mekanism:laser", Blocks.END_ROD.defaultBlockState().setValue(net.minecraft.world.level.block.EndRodBlock.FACING, f.face(aim[i])), aim[i]);
        }
        // Benches along the south side: the references the clocks are held to, and a spare crystal.
        f.row(-7, 1, 18, N, HULL, "powah:energizing_rod_nitro", "", "powah:energizing_orb", "", "powah:energizing_rod_nitro", "", "mekanism:laser_amplifier", "", "oritech:accelerator_sensor", "", "mekanism:resistive_heater", "create:sequenced_gearshift", "", "create:stressometer", "create:speedometer");
        f.stock(4, 1, 8, "allclear:tuning_crystal", 1);
        f.sign(4, 1, 7, N, "CRYSTAL", "SPARES", "ONE ON HAND");
        f.fix(-4, 1, 8, "justdirethings:time_crystal_block", Blocks.AMETHYST_BLOCK.defaultBlockState(), UP);
        f.fix(-4, 2, 8, "justdirethings:time_crystal_cluster_large", Blocks.AMETHYST_CLUSTER.defaultBlockState(), UP);
        f.lectern(0, 1, 9, S, "Precision Timing", "Eight pylons hold one phase. Three clocks hold the pylons.\n\nWhile the three agree, the blanket has no seam.",
                "The clocks are linked. Nudge A and B follows. Nudge B and C follows. Nudge C and A follows.\n\nSix steps make a full turn.",
                "If the three ever stood a third of a turn apart from one another, the pylons would fall out of step.\n\nThat has not happened. Please do not adjust.");
        for (int dy = 2; dy <= 3; dy++) f.set(0, dy, 3, DARK);
        f.set(0, 1, 3, DARK);
        f.sign(0, 3, 4, S, "PRECISION TIMING", "EIGHT PYLONS", "ONE PHASE", "DO NOT ADJUST");
        f.set(-2, 1, 9, f.chair(S));
        f.set(2, 1, 9, f.chair(S));
    }

    // ---------------------------------------------------------------- the landing deck

    private static void deck(Frame f) {
        f.sign(25, 2, 3, E, "CANOPY", "BAND KEEPING", "STATION", "GOOD MORNING");
        f.sign(25, 2, -3, E, "VISITORS:", "SEALED SUITS", "ONLY, PLEASE");
        for (int v : new int[]{-11, 11}) {
            f.fixBox(27, 28, 1, 3, v, v, "create:fluid_tank", Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(), E);
            f.fix(30, 1, v, "create:hose_pulley", HULL, E);
            f.fix(32, 1, v, "mekanism:chargepad", Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), E);
            f.set(34, 1, v, Blocks.BARREL.defaultBlockState());
        }
        f.sign(29, 1, 10, N, "FUEL", "HELP YOURSELF", "PLEASE LAND", "ON THE CROSS");
        // Lamps at the corners, a vane and two flags: the wind up here is thin, and it shows.
        for (int u : new int[]{38, 75}) for (int v : new int[]{-12, 12}) {
            f.set(u, 1, v, DARK);
            f.set(u, 2, v, DARK);
            f.fix(u, 3, v, "simplylight:lamp_post_cyan", PANEL, UP);
        }
        f.opt(75, 4, 12, "supplementaries:wind_vane", UP);
        f.opt(26, 3, 4, "supplementaries:flag_cyan", E);
        f.opt(26, 3, -4, "supplementaries:flag_cyan", E);
        for (int v : new int[]{-11, 11}) {
            f.fix(36, 1, v, "mekanism:elite_fluid_tank", Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(), E);
            f.fix(40, 1, v, "create:mechanical_arm", COPPER, UP);
            f.fix(42, 1, v, "create:depot", SLAB, UP);
        }
    }

    // ---------------------------------------------------------------- spokes and tram stops

    private static void spoke(Frame f) {
        for (int u = 48; u <= 96; u += 24) {
            f.set(u - 4, 1, 6, f.chair(N));
            f.set(u - 3, 1, 6, f.chair(N));
            f.set(u - 2, 1, 6, Blocks.FLOWERING_AZALEA.defaultBlockState());
            f.sign(u, 3, 6, N, "HUB " + (u - 24) + " M", "RING " + (113 - u) + " M");
            // One thing at each third of the walk.
            if (u == 48) {
                for (int k = 2; k <= 4; k++) f.fix(u + k, 2, 6, "create:display_board", SCREEN, N);
                f.fix(u + 5, 2, 6, "bits_n_bobs:cyan_nixie_board", SCREEN, N);
                f.sign(u + 3, 3, 6, N, "NEXT CAR", "ON TIME", "IT ALWAYS IS");
            } else if (u == 72) {
                f.opt(u + 2, 2, 6, "supplementaries:notice_board", N);
                f.sign(u + 3, 2, 6, N, "STAFF NOTICE", "A VISITOR IS", "EXPECTED. SAY", "GOOD MORNING.");
                f.sign(u + 4, 2, 6, N, "DO NOT MENTION", "THE LETTERS", "UNLESS ASKED.", "ALL ARE KEPT.");
            } else {
                f.fix(u + 2, 1, 6, "create:cyan_postbox", Blocks.BARREL.defaultBlockState(), N);
                f.sign(u + 2, 2, 6, N, "SUGGESTIONS", "0 RECEIVED");
            }
            f.fix(u + 6, 1, 6, "mekanism:chargepad", Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), N);
        }
    }

    /** A junction: the tram's kiosk with its three buttons, benches, and the way to the room beyond the ring. */
    private static void stop(Frame f) {
        for (int u = 106; u <= 108; u++) {
            f.set(u, 1, 6, HULL);
            f.button(u, 2, 6, AttachFace.FLOOR, E);
        }
        f.sign(106, 3, 6, N, "TRAM", "TO THE HUB");
        f.sign(107, 3, 6, N, "TRAM", "NEXT STOP", "CLOCKWISE");
        f.sign(108, 3, 6, N, "TRAM", "NEXT STOP", "ANTICLOCKWISE");
        f.set(104, 1, 6, f.chair(N));
        f.set(103, 1, 6, f.chair(N));
        String[][] names = {{"POWER", "DISTRIBUTION"}, {"STAFF", "COMMONS"}, {"STAFF", "QUARTERS"}, {"GARDEN"}};
        f.sign(125, 3, 3, W, names[f.q]);
        f.sign(125, 3, -3, W, "GOOD MORNING");
    }

    // ---------------------------------------------------------------- east: Power Distribution

    private static void power(Frame f) {
        BlockState casing = DARK, cell = Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState();
        // The induction matrix: seven by seven by six, cells and providers behind its glass.
        for (int u = 138; u <= 144; u++) for (int v = -3; v <= 3; v++) for (int dy = 1; dy <= 6; dy++) {
            boolean eu = u == 138 || u == 144, ev = Math.abs(v) == 3, ey = dy == 1 || dy == 6;
            int edges = (eu ? 1 : 0) + (ev ? 1 : 0) + (ey ? 1 : 0);
            if (edges >= 2) f.fix(u, dy, v, "mekanism:induction_casing", casing, UP);
            else if (edges == 1) {
                if (ey && dy == 1) f.fix(u, dy, v, "mekanism:induction_casing", casing, UP);
                else if (eu && dy == 3 && v == 0) f.fix(u, dy, v, "mekanism:induction_port", COPPER, u == 138 ? W : E);
                else f.put(u, dy, v, GLASS);
            } else if (dy <= 4 && Math.floorMod(u + v, 2) == 0) f.fix(u, dy, v, dy == 4 ? "mekanism:elite_induction_provider" : "mekanism:elite_induction_cell", dy == 4 ? LIT : cell, UP);
        }
        // Energy cubes down one wall, cells down the other, cable over both.
        for (int u = 130; u <= 154; u += 2) {
            f.fix(u, 1, -14, "mekanism:elite_energy_cube", cell, S);
            f.fix(u, 2, -14, "mekanism:elite_universal_cable", BARS, UP);
            f.fix(u, 1, 14, u % 4 == 0 ? "powah:energy_cell_nitro" : "powah:energy_cell_niotic", cell, N);
            f.fix(u, 2, 14, "powah:energy_cable_nitro", BARS, UP);
        }
        for (int u = 130; u <= 154; u++) {
            f.fix(u, 3, -14, "mekanism:elite_universal_cable", BARS, UP);
            f.fix(u, 3, 14, "powah:energy_cable_nitro", BARS, UP);
        }
        f.fix(132, 1, -10, "createaddition:tesla_coil", Blocks.LIGHTNING_ROD.defaultBlockState(), UP);
        f.fix(132, 1, 10, "createaddition:modular_accumulator", COPPER, UP);
        f.fix(134, 1, 10, "createaddition:modular_accumulator", COPPER, UP);
        f.fix(134, 1, -10, "mekanismgenerators:electromagnetic_coil", Blocks.WAXED_COPPER_BLOCK.defaultBlockState(), UP);
        // The breaker wall: three sectors, a lever and a plate each (the lamp above each is a switched cell).
        for (int i = 0; i < 3; i++) {
            int v = BREAKERS[i].getZ();
            f.lever(157, 3, v, AttachFace.WALL, W);
            f.sign(157, 2, v, W, "SECTOR " + (i + 1), i == 0 ? "EAST AND SOUTH" : i == 1 ? "WEST" : "NORTH", "PLEASE DO NOT", "TOUCH");
            for (int dv = -2; dv <= 2; dv += 4) {
                f.fix(157, 1, v + dv, "mekanism:elite_energy_cube", cell, W);
                f.fix(157, 2, v + dv, "mekanism:basic_universal_cable", BARS, UP);
                f.fix(157, 3, v + dv, "mekanism:basic_universal_cable", BARS, UP);
            }
            for (int u = 151; u <= 156; u++) f.fix(u, 0, v, "factory_blocks:cables", CYAN, UP);
            for (int dv = 1; dv <= 4; dv++) f.fix(151, 0, v + dv, "factory_blocks:cables", CYAN, UP);
            // The reactor that feeds it: three wide, four high, a coil on top.
            for (int u = 148; u <= 150; u++) {
                for (int dy = 1; dy <= 4; dy++) f.fix(u, dy, v + 4, "powah:reactor_nitro", dy % 2 == 0 ? COPPER : DARK, UP);
                f.fix(u, 5, v + 4, "mekanism:supercharged_coil", COPPER, UP);
            }
        }
        f.fix(150, 7, 0, "mekanism:industrial_alarm", ALARM_OFF, Direction.DOWN);
        f.lectern(130, 1, 3, W, "Power Distribution", "Three sectors feed the ring. The hub is fed by all three.\n\nThe breakers are for my staff. Please do not touch them.",
                "If all three were opened the station would go dark. The pylons would fall back on their reserve. It would hold the carrier. It would not hold the links.\n\nThe doors would stand open. The tram would stop. It would be very inconvenient.");
        f.sign(128, 3, 4, E, "POWER", "DISTRIBUTION", "THREE SECTORS", "ALL NOMINAL");
        f.set(147, 1, 6, f.chair(E));
        f.fix(148, 1, 6, "mekanism:modification_station", HULL, E);
    }

    // ---------------------------------------------------------------- south: the staff commons

    private static void commons(Frame f) {
        // Four long tables, every place laid the same, nothing touched.
        for (int v = -9; v <= 9; v += 6) {
            for (int u = 136; u <= 150; u++) {
                f.set(u, 1, v, TOP_SLAB);
                if (u % 2 == 0) {
                    f.set(u, 2, v, u % 4 == 0 ? Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState() : Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState());
                    if (u % 4 == 0) f.set(u, 1, v - 1, f.chair(S));
                    else f.set(u, 1, v + 1, f.chair(N));
                }
            }
            f.set(143, 2, v, Blocks.POTTED_AZURE_BLUET.defaultBlockState());
        }
        // The servery: a stove that has never been lit, and what is served.
        for (int v = -12; v <= 12; v++) {
            if (Math.abs(v) <= 1) continue;
            f.set(156, 1, v, HULL);
            String id = switch (Math.floorMod(v, 6)) { case 0 -> "farmersdelight:stove"; case 2 -> "farmersdelight:cooking_pot"; case 4 -> "farmersdelight:cutting_board"; default -> ""; };
            if (id.equals("farmersdelight:stove")) f.fix(156, 1, v, id, Blocks.SMOKER.defaultBlockState(), W);
            else if (!id.isEmpty()) f.fix(156, 2, v, id, Blocks.CAULDRON.defaultBlockState(), W);
        }
        f.sign(155, 2, 0, W, "MEALS", "0600 1200 1800", "ATTENDANCE", "100 PERCENT");
        for (int v = -9; v <= 9; v += 6) for (int u = 137; u <= 149; u += 2) if (u != 143) f.fix(u, 2, v, "create:white_table_cloth", Blocks.WHITE_CARPET.defaultBlockState(), UP);
        f.opt(156, 2, 3, "create:desk_bell", UP);
        f.opt(156, 3, -1, "supplementaries:clock_block", W);
        // A kitchen with everything in it, and nothing ever cooked.
        f.row(133, 1, 14, N, COPPER, "mekanism:energized_smelter", "", "create:basin", "", "mekanism:elite_fluid_tank", "", "functionalstorage:oak_1", "functionalstorage:oak_1");
        f.fix(135, 3, 14, "create:mechanical_mixer", COPPER, UP);
        f.row(144, 1, 14, N, COPPER, "create:millstone", "", "create:mechanical_press", "", "industrialforegoing:fermentation_station", "", "create:spout");
        f.sign(128, 3, 4, E, "STAFF COMMONS", "SUPPER IS", "AT SIX.", "IT ALWAYS IS.");
        f.set(131, 1, -13, Blocks.JUKEBOX.defaultBlockState());
        f.sign(131, 2, -13, S, "MUSIC", "ONE SONG", "WE LIKE IT");
        for (int u = 131; u <= 153; u += 11) {
            f.set(u, 1, 14, Blocks.FLOWERING_AZALEA.defaultBlockState());
            f.set(u, 1, -14, Blocks.FLOWERING_AZALEA.defaultBlockState());
        }
        f.fix(130, 1, 13, "industrialforegoing:water_condensator", Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3), N);
        f.lectern(130, 1, -3, W, "Menu", "Today: the same as yesterday.\n\nNobody has complained.",
                "Places laid: 32.\nStaff: 14.\nFood eaten: none.\n\nThe other eighteen are for company. We have not had company.");
    }

    // ---------------------------------------------------------------- west: staff quarters

    private static final String[] NAMES = {"MARGARET", "THOMAS", "ELLEN", "SAMUEL", "RUTH", "DANIEL", "GRACE", "HENRY", "ALICE", "PETER"};

    private static void quarters(Frame f) {
        // Ten rooms off one aisle, each the same room.
        for (int i = 0; i < 5; i++)
            for (int side = -1; side <= 1; side += 2) {
                int u0 = 128 + i * 5, wall = 5 * side;
                Direction in = side < 0 ? S : N, outward = in.getOpposite();
                for (int v = 5; v <= 14; v++) for (int dy = 1; dy <= 7; dy++) f.set(u0 + 4, dy, v * side, PALE);
                for (int u = u0; u <= u0 + 3; u++) for (int dy = 1; dy <= 7; dy++)
                    if (!(u == u0 + 1 && dy <= 2)) f.set(u, dy, wall, dy == 3 && u == u0 + 2 ? TINTED : PALE);
                f.sign(u0 + 2, 2, wall - side, in, NAMES[i * 2 + (side < 0 ? 0 : 1)]);
                // A bed made and never slept in, one shelf with one book, one flower, one picture of the same hill.
                for (int u = u0 + 2; u <= u0 + 3; u++) {
                    f.set(u, 1, 13 * side, TOP_SLAB);
                    f.set(u, 2, 13 * side, (u == u0 + 3 ? Blocks.WHITE_CARPET : Blocks.CYAN_CARPET).defaultBlockState());
                }
                f.set(u0, 1, 13 * side, Blocks.BARREL.defaultBlockState());
                f.set(u0, 2, 13 * side, Blocks.POTTED_AZURE_BLUET.defaultBlockState());
                f.set(u0 + 3, 2, 8 * side, Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, W)
                        .setValue(net.minecraft.world.level.block.ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(0), true));
                f.set(u0 + 3, 1, 8 * side, HULL);
                f.set(u0 + 1, 1, 9 * side, f.chair(outward));
                f.fix(u0 + 1, 1, 12 * side, "mekanism:chargepad", Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), in);   // a bed never slept in, a pad worn by standing
                f.sign(u0 + 3, 3, 11 * side, W, "HOME", "IS WHERE", "YOU ARE", "NEEDED");
            }
        for (int u = 130; u <= 154; u++) for (int v = -1; v <= 1; v++) if (v != 0 || u % 3 != 0) f.set(u, 0, v, CYAN);   // the light tiles show through it
        f.sign(128, 3, 4, E, "STAFF QUARTERS", "REST IS OPTIONAL", "WE KEEP THE", "BEDS MADE");
        f.lectern(156, 1, 0, E, "Roster", "Ten rooms. Fourteen staff. Fourteen names.\n\nNobody sleeps, so nobody has been short of a bed. The names were free. Nobody was using them.",
                "Rest period: none required.\nRooms cleaned: daily.\nRooms slept in: 0.\n\nThey like having a door of their own. I think they do.");
        f.fix(156, 1, -6, "industrialforegoing:washing_factory", COPPER, W);
        f.fix(156, 1, 6, "industrialforegoing:water_condensator", COPPER, W);
        f.fix(156, 1, -8, "functionalstorage:storage_controller", COPPER, W);
        f.sign(155, 1, -6, W, "LINEN", "CHANGED DAILY", "NEVER USED");
        f.set(156, 1, -3, Blocks.FLOWERING_AZALEA.defaultBlockState());
        f.set(156, 1, 3, Blocks.FLOWERING_AZALEA.defaultBlockState());
    }

    // ---------------------------------------------------------------- north: the garden that is too perfect

    private static void garden(Frame f) {
        BlockState leaves = Blocks.AZALEA_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        BlockState bloom = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        // A straight path, a straight rill, and sixteen trees that are the same tree.
        for (int u = 128; u <= 157; u++) for (int v = -1; v <= 1; v++)
            if (v != 0 || Math.floorMod(u, 3) != 0) f.set(u, 0, v, Blocks.SMOOTH_QUARTZ.defaultBlockState());   // a light tile in every third of the path
        f.set(142, 1, 0, Blocks.PINK_PETALS.defaultBlockState());                  // the one flaw
        f.fix(155, 1, -2, "bits_n_bobs:cyan_nixie_board", SCREEN, E);
        f.sign(155, 2, -2, W, "LEAVES", "4,095", "ONE IS BEING", "ATTENDED TO");
        f.fix(132, 1, -14, "industrialforegoing:fluid_collector", COPPER, S);
        f.fix(132, 1, 14, "industrialforegoing:fermentation_station", COPPER, N);
        f.fix(154, 1, 14, "mekanism:rotary_condensentrator", COPPER, N);
        f.fix(154, 1, -14, "mekanism:electrolytic_separator", COPPER, S);
        for (int u = 131; u <= 155; u++) for (int v : new int[]{-8, 8}) {
            f.set(u, -1, v, HULL);                                                  // a bed under the rill: the sky is below
            f.set(u, 0, v, Blocks.WATER.defaultBlockState());
        }
        for (int u = 130; u <= 156; u++) for (int v : new int[]{-9, -7, 7, 9}) f.set(u, 0, v, Blocks.SMOOTH_QUARTZ.defaultBlockState());
        for (int v : new int[]{-8, 8}) { f.set(130, 0, v, Blocks.SMOOTH_QUARTZ.defaultBlockState()); f.set(156, 0, v, Blocks.SMOOTH_QUARTZ.defaultBlockState()); }
        for (int u = 133; u <= 154; u += 7) for (int v : new int[]{-12, -4, 4, 12}) {
            f.set(u, 1, v, Blocks.STRIPPED_BIRCH_LOG.defaultBlockState());
            f.set(u, 2, v, Blocks.STRIPPED_BIRCH_LOG.defaultBlockState());
            for (int du = -1; du <= 1; du++) for (int dv = -1; dv <= 1; dv++) for (int dy = 3; dy <= 4; dy++)
                if (dy == 3 || du == 0 || dv == 0) f.set(u + du, dy, v + dv, du == 0 && dv == 0 && dy == 4 ? bloom : leaves);
            f.set(u, 5, v, bloom);
        }
        // Flowers in ranks: one of each, then again.
        BlockState[] row = {Blocks.AZURE_BLUET.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(), Blocks.WHITE_TULIP.defaultBlockState(), Blocks.LILY_OF_THE_VALLEY.defaultBlockState()};
        for (int u = 130; u <= 156; u++) for (int v : new int[]{-14, -10, -6, -2, 2, 6, 10, 14}) {
            if (Math.floorMod(u - 133, 7) == 0 && (Math.abs(v) == 4 || Math.abs(v) == 12)) continue;
            if (Math.abs(v) == 2 || Math.abs(v) == 6 || Math.abs(v) == 10 || Math.abs(v) == 14) f.set(u, 1, v, row[Math.floorMod(u, 4)]);
        }
        for (int u = 136; u <= 150; u += 7) {
            f.set(u, 1, -3, f.chair(S));
            f.set(u, 1, 3, f.chair(S));
        }
        f.sign(128, 3, 4, E, "GARDEN", "EVERY LEAF", "COUNTED", "4,096");
        f.sign(128, 3, -4, E, "PLEASE KEEP TO", "THE PATH");
        // The plant that keeps it so, in a tidy strip along the far wall.
        f.rowV(157, 1, -6, W, HULL, "industrialforegoing:plant_sower", "", "industrialforegoing:plant_gatherer", "", "industrialforegoing:plant_fertilizer", "", "industrialforegoing:hydroponic_bed",
                "", "industrialforegoing:water_condensator", "", "industrialforegoing:simulated_hydroponic_bed", "", "industrialforegoing:sewage_composter");
        f.lectern(156, 1, 0, E, "Garden", "4,096 leaves. I count them each morning.\n\nWhen one falls it is replaced before noon.\n\nOne fell at 11:52. It is being attended to.",
                "The staff sit here for eleven minutes a day.\n\nThey face the path. The view is behind them. I have not been able to learn why they do it.");
    }

    // ---------------------------------------------------------------- pylon service bays

    private static void bayFittings(Ctx c, int k) {
        Frame f = new Frame(c, 0, 0);
        double cr = PC[k], sr = PS[k];
        Direction in = Math.abs(cr) > Math.abs(sr) ? (cr > 0 ? W : E) : (sr > 0 ? N : S);
        java.util.function.BiFunction<Double, Double, int[]> at = (dr, dt) -> new int[]{(int) Math.round(PX[k] + dr * cr - dt * sr), (int) Math.round(PZ[k] + dr * sr + dt * cr)};
        String[] bench = {"mekanism:laser_amplifier", "ae2:wireless_access_point", "createaddition:tesla_coil", "mekanism:resistive_heater", "powah:energizing_rod_nitro"};
        BlockState[] or = {COPPER, Blocks.END_ROD.defaultBlockState(), Blocks.LIGHTNING_ROD.defaultBlockState(), COPPER, Blocks.END_ROD.defaultBlockState()};
        for (int i = -2; i <= 2; i++) {
            int[] p = at.apply(11.0, i * 2.0);
            f.set(p[0], 1, p[1], HULL);
            f.fix(p[0], 2, p[1], bench[i + 2], or[i + 2], UP);
        }
        for (double dt : new double[]{-5.5, 5.5}) {
            int[] p = at.apply(8.0, dt);
            f.set(p[0], 1, p[1], Blocks.BARREL.defaultBlockState());
            f.set(p[0], 2, p[1], Blocks.BARREL.defaultBlockState());
        }
        // Eight bays, eight rooms: one thing in each that the others have not.
        String[][] own = {{}, {"mekanism:chargepad", "mekanism:chargepad", "mekanism:chargepad", "mekanism:chargepad"}, {"supplementaries:safe", "functionalstorage:ender_drawer", "", "supplementaries:item_shelf"},
                {"supplementaries:speaker_block", "ae2:wireless_access_point", "bits_n_bobs:white_chair", "bits_n_bobs:white_chair"}, {"mekanism:laser", "mekanism:laser_amplifier", "mekanism:laser_tractor_beam", "supplementaries:hourglass"},
                {"industrialforegoing:washing_factory", "industrialforegoing:water_condensator", "mekanism:elite_fluid_tank", "supplementaries:jar"}, {"functionalstorage:storage_controller", "ae2:drive", "ae2:drive", "ae2:chest"},
                {"supplementaries:globe", "create:cyan_seat", "create:cyan_seat", ""}};
        BlockState[] stand = {Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), COPPER, SLAB, AIR};
        double[][] slot = {{10.0, -5.5}, {10.0, 5.5}, {8.0, 3.0}, {8.0, -1.0}};
        for (int i = 0; i < own[k].length; i++) {
            if (own[k][i].isEmpty()) continue;
            int[] p = at.apply(slot[i][0], slot[i][1]);
            BlockState sub = k == 1 ? stand[0] : k == 3 && i >= 2 || k == 7 && i >= 1 ? SLAB : i == 3 ? AIR : COPPER;
            if (sub.isAir()) f.opt(p[0], 1, p[1], own[k][i], in);
            else f.fix(p[0], 1, p[1], own[k][i], sub, in);
        }
        String[][] title = {{"PYLON 1", "VISITORS SEE", "THIS ONE FIRST"}, {"STAFF UNIFORMS", "SPARES: 4", "WORN: 14"}, {"LOST PROPERTY", "ITEMS: 0", "NOTHING IS", "LOST HERE"},
                {"LISTENING POST", "MARS BAND", "AS RECEIVED"}, {"CALIBRATION", "CHECKED HOURLY", "NEVER WRONG"}, {"CLEANING", "DAILY", "NOTHING WAS", "DIRTY"},
                {"SPARE CORES", "HELD: 8", "ONE FOR EACH"}, {"WINDOW", "LOOK AS LONG", "AS YOU LIKE"}};
        int[] board = at.apply(8.0, 5.5);
        f.sign(board[0] + in.getStepX(), 2, board[1] + in.getStepZ(), in, title[k]);
        String[] note = {"This is the pylon nearest the dock. Visitors see it first.", "Staff uniforms. Spares: 4. Worn: 14.\n\nThey are kept charged. So are the staff.", "Lost property. Items: 0.\n\nNothing is lost here.",
                "The Mars band, as received. The staff sit here when they are not needed. I have not asked them to.", "Calibration. The beam is checked against the hour. Neither has been wrong.", "Cleaning: daily.\n\nNothing was dirty.",
                "Emitter cores held in reserve: 8. One for each. I can relight any pylon within the hour.", "From here you can see the place you came down. It is a very small mark."};
        BlockPos core = core(k);
        f.sign(core.getX() - in.getStepX(), 3, core.getZ() - in.getStepZ(), in.getOpposite(), "PYLON " + (k + 1), "EMITTER", "IN STEP", "STAND CLEAR");
        int[] l = at.apply(7.0, -3.0);
        f.lectern(l[0], 1, l[1], in, "Pylon " + (k + 1), "Emitter " + (k + 1) + " of 8.\nBand: Mars.\nDuty: continuous.\n\nIt makes a sound a little below hearing. The staff say it is restful.",
                "Service: none due.\nFaults: none.\n\nIf the core were removed this pylon would fall silent. Please do not remove the core.", note[k]);
    }

    /** Along the ring between the junctions and the bays: which sector this is, and how far to anything. */
    private static void ringSigns(Ctx c) {
        Frame f = new Frame(c, 0, 0);
        for (int k = 0; k < 16; k++) {
            double a = Math.toRadians(11.25 + 22.5 * k + (k % 2 == 0 ? 1 : -1) * 3.0);
            int x = (int) Math.round(Math.cos(a) * 125), z = (int) Math.round(Math.sin(a) * 125);
            if (!c.hits(x - 2, z - 2, x + 2, z + 2)) continue;
            Direction in = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? (Math.cos(a) > 0 ? W : E) : (Math.sin(a) > 0 ? N : S);
            if (at(x, 3, z) != null || at(x - in.getStepX(), 3, z - in.getStepZ()) == null) continue;   // only where a wall is behind it
            f.sign(x, 3, z, in, "SECTOR " + (sector(x, z) + 1), k % 2 == 0 ? "TRAM: ANY STOP" : "ALL NOMINAL", "GOOD MORNING");
        }
    }
}

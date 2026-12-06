package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.block.LightStripBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * STEWARD's facility (A4.1-A4.9): a black glossy megastructure lit by thin white strips and cyan,
 * with STEWARD's hex patterns, standing on a mirror-floored plaza. Local frame shared by every piece:
 * centered on (0, 0) at plaza level, the entrance in the south face (local -z... see {@link #GATE_Z}).
 */
public final class Facility {
    /** Half-size of the core building and of the plaza; the entrance is in the core's -z face. */
    public static final int CORE = 36, PLAZA = 56, GATE_Z = -CORE;
    /** Interior of the ground tier: floor at 0, ceiling at {@link #TIER1}. */
    public static final int TIER1 = 30, TIER2 = 55, TIER3 = 80;

    static final BlockState GLOSS = blk("black_glossy_panel");
    static final BlockState HEX = blk("steward_hex_panel");
    static final BlockState BLACK = Blocks.BLACK_CONCRETE.defaultBlockState();
    static final BlockState TINT = Blocks.TINTED_GLASS.defaultBlockState();
    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /**
     * The three blacks of the interior: {@link #GLOSS} panels (darkest, mirror), {@link #BLACK} matte concrete
     * for the mass and the recesses, and this charcoal for the structure that carries the light: ribs, beams,
     * pedestals, frames.
     */
    static final BlockState CHAR = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    /** The exterior's retaining walls. */
    static final BlockState STONE = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    /**
     * Emissive cyan line work (hex outlines, the monolith's crown, the vault core): cyan glass laid over a
     * sea lantern, so the line glows cyan without the hex panel's warm core.
     */
    static final BlockState CYAN_GLASS = Blocks.CYAN_STAINED_GLASS.defaultBlockState();
    static final BlockState LANTERN = Blocks.SEA_LANTERN.defaultBlockState();
    /** Indoors the conduits and rails are black glass: iron bars render rust-brown under the strips. */
    static final BlockState BARS = Blocks.BLACK_STAINED_GLASS_PANE.defaultBlockState();
    /**
     * Indoors, polished deepslate reads as grey-brown brick under the strips, so every room inside or below
     * the core trims in polished blackstone instead ({@link #CHAR} is kept for the exterior only).
     */
    static final BlockState TRIM = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    /**
     * Polish plan C3 (Dec 3): the interior's value ladder. Every surface was near black, so rooms read as lines
     * floating in nothing. Now the ceiling and recesses stay black, the floor is a mid grey under the strips, and
     * the walls a cold slate a step lighter, so floor, wall and ceiling are three different values everywhere.
     */
    static final BlockState FLOOR = Blocks.GRAY_CONCRETE.defaultBlockState();
    static final BlockState WALL = Blocks.CYAN_TERRACOTTA.defaultBlockState();
    /** C4: hidden light so no walkable cell is pitch dark; STEWARD keeps its halls lit. */
    static final BlockState AMBIENT = Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 9);
    static final int AMBIENT_STEP = 5, AMBIENT_Y = 3;

    /** Hidden light every AMBIENT_STEP blocks at AMBIENT_Y wherever that cell is air, over a box. */
    static void ambient(Builder b, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                if (Math.floorMod(x, AMBIENT_STEP) != 0 || Math.floorMod(z, AMBIENT_STEP) != 0 || !b.columnInChunk(x, z)) continue;
                if (b.get(x, AMBIENT_Y, z).isAir()) b.set(x, AMBIENT_Y, z, AMBIENT);
            }
    }

    /**
     * C3 for the dressed rooms: their wall shell (matte black concrete one block outside the room, floor to
     * ceiling) becomes {@link #WALL} and their mirror floor {@link #FLOOR}. Furniture, ribs, bays and light
     * work inside the room are untouched. {@code keepFarWall} leaves the north wall alone (the hex lattice).
     */
    static void shell(Builder b, Room r, boolean keepFarWall) {
        for (int x = r.x0() - 1; x <= r.x1() + 1; x++)
            for (int z = r.z0() - 1; z <= r.z1() + 1; z++) {
                if (!b.columnInChunk(x, z)) continue;
                boolean inside = x >= r.x0() && x <= r.x1() && z >= r.z0() && z <= r.z1();
                if (inside) {
                    if (b.get(x, -1, z).equals(GLOSS)) b.set(x, -1, z, FLOOR);
                    continue;
                }
                if (keepFarWall && z == r.z1() + 1) continue;
                for (int y = 0; y < r.h(); y++) if (b.get(x, y, z).equals(BLACK)) b.set(x, y, z, WALL);
            }
    }

    static void ambient(Builder b, Room r) {
        ambient(b, r.x0(), r.z0(), r.x1(), r.z1());
    }

    private Facility() {}

    // ================================================================ hex line work

    /** The hex lattice's column pitch and row height: flat-top cells about 8 across and 6 tall. */
    static final int HEX_PITCH = 6, HEX_ROW = 6;

    /**
     * Whether wall cell (u, v) lies on an outline of STEWARD's hex lattice: flat-top hexagons in columns
     * {@link #HEX_PITCH} apart, odd columns dropped half a row, with a cell centered on (0, 0). A cell is on
     * the outline where it is nearly as close to a second cell center as to its own (in a metric scaled so
     * the hexagons come out regular), which draws symmetric, 4-connected lines one or two blocks thick.
     */
    static boolean hexLine(int u, int v) {
        return hexLine(u, v, HEX_PITCH, HEX_ROW);
    }

    /** The same lattice at another column pitch and row height. */
    static boolean hexLine(int u, int v, int pitch, int row) {
        double[] d = hexDist(u, v, pitch, row);
        return d[1] - d[0] < 1.2;
    }

    /** Whether (u, v) is the center of one of that lattice's cells. */
    static boolean hexCenter(int u, int v, int pitch, int row) {
        return hexDist(u, v, pitch, row)[0] < 0.01;
    }

    /** The distances from (u, v) to the nearest and second-nearest cell centers, in the lattice's metric. */
    private static double[] hexDist(int u, int v, int pitch, int row) {
        double k = pitch / (row * Math.sqrt(0.75));
        int c = Math.floorDiv(2 * u + pitch, 2 * pitch);
        double b1 = Double.MAX_VALUE, b2 = Double.MAX_VALUE;
        for (int cc = c - 2; cc <= c + 2; cc++) {
            double off = Math.floorMod(cc, 2) == 1 ? row / 2.0 : 0;
            int r = (int) Math.floor((v - off) / row + 0.5);
            for (int rr = r - 2; rr <= r + 2; rr++) {
                double dx = u - cc * pitch, dy = (v - (rr * row + off)) * k, d = Math.sqrt(dx * dx + dy * dy);
                if (d < b1) { b2 = b1; b1 = d; } else if (d < b2) b2 = d;
            }
        }
        return new double[]{b1, b2};
    }

    /** Inside one flat-top hexagon, points {@code a} either side of its center and {@code h} above and below. */
    static boolean hexIn(int u, int v, double a, double h) {
        return Math.abs(v) <= h && Math.abs(u) <= a - Math.abs(v) * (a / 2) / h + 1e-9;
    }

    /** On that hexagon's outline. */
    static boolean hexEdge(int u, int v, double a, double h) {
        return hexIn(u, v, a, h) && (!hexIn(u + 1, v, a, h) || !hexIn(u - 1, v, a, h) || !hexIn(u, v + 1, a, h) || !hexIn(u, v - 1, a, h));
    }

    // ================================================================ site hygiene

    /** Anything that grows: nothing does inside STEWARD's site. */
    static boolean organic(BlockState s) {
        if (s.isAir()) return false;
        return s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.LEAVES)
                || s.is(net.minecraft.tags.BlockTags.FLOWERS) || s.is(net.minecraft.tags.BlockTags.SAPLINGS)
                || s.is(Blocks.VINE) || s.is(Blocks.CAVE_VINES) || s.is(Blocks.CAVE_VINES_PLANT) || s.is(Blocks.GLOW_LICHEN)
                || s.is(Blocks.BAMBOO) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.MOSS_CARPET)
                || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK)
                || (s.is(net.minecraft.tags.BlockTags.REPLACEABLE_BY_TREES) || s.canBeReplaced()) && s.getFluidState().isEmpty();
    }

    /** Clears anything that grows out of a box. */
    static void weed(Builder b, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                if (!b.columnInChunk(x, z)) continue;
                for (int y = y0; y <= y1; y++) if (organic(b.get(x, y, z))) b.set(x, y, z, AIR);
            }
    }

    /**
     * After a room is dressed: clears only leaves, logs and vines out of it (not everything replaceable, which
     * would take the light strips and light blocks with it).
     */
    static void deleaf(Builder b, Room r) {
        deleaf(b, r.x0() - 1, -1, r.z0() - 1, r.x1() + 1, r.h() + 2, r.z1() + 1);
    }

    /**
     * Clears leaves, logs and vines out of a box. The facility is placed at top_layer_modification, after this
     * chunk's own trees but possibly before a neighbor's: a tree grown later on the still-natural ground of a
     * neighboring chunk spills its leaves into rooms already built here. So during worldgen this also sweeps
     * the box's cells in the eight neighboring chunks (the region the generator lets this step write to),
     * which catches every leaf a neighbor's trees threw in before that neighbor's own facility step ran.
     */
    static void deleaf(Builder b, int x0, int y0, int z0, int x1, int y1, int z1) {
        var level = b.level();
        net.minecraft.world.level.ChunkPos center = level instanceof net.minecraft.server.level.WorldGenRegion region ? region.getCenter() : null;
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                boolean here = b.columnInChunk(x, z);
                if (!here) {
                    if (center == null) continue;
                    net.minecraft.core.BlockPos p = b.world(x, 0, z);
                    if (Math.abs((p.getX() >> 4) - center.x) > 1 || Math.abs((p.getZ() >> 4) - center.z) > 1) continue;
                }
                for (int y = y0; y <= y1; y++) {
                    net.minecraft.core.BlockPos p = b.world(x, y, z);
                    BlockState s = here ? b.get(x, y, z) : level.getBlockState(p);
                    if (s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(Blocks.VINE)
                            || s.is(Blocks.CAVE_VINES) || s.is(Blocks.CAVE_VINES_PLANT) || s.is(Blocks.GLOW_LICHEN) || s.is(Blocks.MOSS_CARPET)) {
                        if (here) b.set(x, y, z, AIR);
                        else level.setBlock(p, AIR, net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
    }

    /** Clears anything that grows out of a room. */
    static void weed(Builder b, Room r) {
        weed(b, r.x0(), 0, r.z0(), r.x1(), r.h() + 1, r.z1());
    }

    /**
     * A structural rib: a charcoal pilaster one block proud of a wall, from the floor to {@code top}, at the
     * room cell (x, z) against the wall, {@code into} pointing from the wall into the room. A white strip runs
     * up each flank facing along the wall, so the light is hidden behind the rib and washes the wall panels
     * either side of it. A doorway behind the cell (an open wall) leaves the rib out.
     */
    static void rib(Builder b, int x, int z, Direction into, int top) {
        rib(b, x, z, into, top, TRIM, false);
    }

    /** A rib in another material, its concealed flank light cyan instead of white if {@code cyanLight}. */
    static void rib(Builder b, int x, int z, Direction into, int top, BlockState body, boolean cyanLight) {
        if (Corridors.open(x - into.getStepX(), 1, z - into.getStepZ())) return;
        Direction side = into.getClockWise();
        for (int y = 0; y <= top; y++) b.set(x, y, z, body);
        for (int y = 1; y < top; y++) {
            b.set(x + side.getStepX(), y, z + side.getStepZ(), cyanLight ? cyan(side, false) : white(side, false));
            b.set(x - side.getStepX(), y, z - side.getStepZ(), cyanLight ? cyan(side.getOpposite(), false) : white(side.getOpposite(), false));
        }
    }

    /** Ribs along one wall of a room: {@code into} names the wall (SOUTH is the z0 wall, EAST the x0 wall...). */
    static void ribs(Builder b, Room r, Direction into, int top, int... at) {
        for (int a : at)
            switch (into) {
                case SOUTH -> rib(b, a, r.z0(), into, top);
                case NORTH -> rib(b, a, r.z1(), into, top);
                case EAST -> rib(b, r.x0(), a, into, top);
                default -> rib(b, r.x1(), a, into, top);
            }
    }

    /**
     * A recessed service bay cut one block into a wall: three wide and four high, framed in blackstone, a matte
     * black back with two black-glass conduits down it and, if {@code lit}, one cyan status line. (x, z) is the wall cell at
     * its middle; {@code into} points into the room. The cell behind must be inside the piece's box.
     */
    static void bay(Builder b, int x, int z, Direction into, boolean lit) {
        bay(b, x, z, into, lit, TRIM);
    }

    /** The same bay framed in another material. */
    static void bay(Builder b, int x, int z, Direction into, boolean lit, BlockState frameBlock) {
        Direction side = into.getClockWise();
        int bx = -into.getStepX(), bz = -into.getStepZ();
        for (int k = -2; k <= 2; k++)
            for (int y = 0; y <= 5; y++) {
                int cx = x + side.getStepX() * k, cz = z + side.getStepZ() * k;
                boolean frame = Math.abs(k) == 2 || y == 0 || y == 5;
                b.set(cx, y, cz, frame ? frameBlock : Math.abs(k) == 1 ? BARS : AIR);
                if (!frame) b.set(cx + bx, y, cz + bz, BLACK);
            }
        if (lit) b.set(x, 3, z, cyan(into, true));
    }

    /**
     * A still white figure built of blocks, so no entity skin or bone texture reads tan: two courses of white
     * concrete (legs and torso) under a white stained glass head, feet at (x, y, z); {@code facing} is unused.
     */
    static void whiteFigure(Builder b, int x, int y, int z, int facing) {
        b.set(x, y, z, Blocks.WHITE_CONCRETE.defaultBlockState());
        b.set(x, y + 1, z, Blocks.WHITE_CONCRETE.defaultBlockState());
        b.set(x, y + 2, z, Blocks.WHITE_STAINED_GLASS.defaultBlockState());
    }

    static BlockState blk(String name) {
        return switch (name) {
            case "black_glossy_panel" -> ModBlocks.BLACK_GLOSSY_PANEL.get().defaultBlockState();
            default -> ModBlocks.STEWARD_HEX_PANEL.get().defaultBlockState();
        };
    }

    static BlockState white(Direction facing, boolean across) {
        return ModBlocks.LIGHT_STRIPS.get("white").get().defaultBlockState()
                .setValue(LightStripBlock.FACING, facing).setValue(LightStripBlock.ACROSS, across);
    }

    static BlockState cyan(Direction facing, boolean across) {
        return ModBlocks.LIGHT_STRIPS.get("cyan").get().defaultBlockState()
                .setValue(LightStripBlock.FACING, facing).setValue(LightStripBlock.ACROSS, across);
    }

    // ================================================================ C5 zone door frames

    /** A strip of the named colour ("red" is STEWARD's own red strip). */
    static BlockState strip(String colour, Direction facing, boolean across) {
        var block = colour.equals("red") ? ModBlocks.LIGHT_STRIP_RED : ModBlocks.LIGHT_STRIPS.get(colour);
        return block.get().defaultBlockState()
                .setValue(LightStripBlock.FACING, facing).setValue(LightStripBlock.ACROSS, across);
    }

    /**
     * A doorway frame (polish plan C5) where a corridor meets a room: (x, z) is the corridor cell at the middle of
     * the frame, {@code along} the corridor's axis, {@code half} the corridor's half-width. Lit jambs run up both
     * walls and a lintel across under the ceiling, in the colour of the room beyond, so you can tell where a door
     * leads before you go through it. Strips go only into open cells against a solid wall.
     */
    static void doorFrame(Builder b, int x, int z, Direction.Axis along, int half, int h, String colour) {
        boolean alongZ = along == Direction.Axis.Z;
        for (int s : new int[] {-1, 1}) {
            int jx = alongZ ? x + s * half : x, jz = alongZ ? z : z + s * half;   // the corridor's edge cell
            int wx = alongZ ? jx + s : jx, wz = alongZ ? jz : jz + s;             // the wall behind it
            Direction out = alongZ ? (s < 0 ? Direction.EAST : Direction.WEST) : (s < 0 ? Direction.SOUTH : Direction.NORTH);
            if (b.get(wx, 1, wz).isAir()) continue;
            for (int y = 1; y < h - 1; y++) if (b.get(jx, y, jz).isAir()) b.set(jx, y, jz, strip(colour, out, false));
        }
        for (int k = -half; k <= half; k++) {
            int lx = alongZ ? x + k : x, lz = alongZ ? z : z + k;
            if (b.get(lx, h - 1, lz).isAir() && !b.get(lx, h, lz).isAir()) b.set(lx, h - 1, lz, strip(colour, Direction.DOWN, alongZ));
        }
    }

    /** Every room's door, in its zone's colour: pods warm white, vaults cyan, map room blue, growth pale green, hex hall STEWARD red. */
    static void doorFrames(Builder b) {
        doorFrame(b, 6, -20, Direction.Axis.X, 2, CORRIDOR_H, "warm_white");   // the south branch into the pods
        doorFrame(b, -6, -20, Direction.Axis.X, 2, CORRIDOR_H, "cyan");        // ...and to the vault stair
        doorFrame(b, -4, 0, Direction.Axis.X, 2, CORRIDOR_H, "blue");          // the cross corridor into the map room
        doorFrame(b, 6, 15, Direction.Axis.X, 2, CORRIDOR_H, "green");         // off the figure hall into the growth chambers
        doorFrame(b, 0, HEX_HALL.z0() - 1, Direction.Axis.Z, 3, CORRIDOR_H, "red");   // into the hex hall (the growth door leaves its east jamb out)
        // The growth door's north jamb stands in the hex hall's doorway row, just east of the hall's door, so from the
        // figure hall the hall's door read green on one side and red on the other (shot review 0121). It comes off: the
        // growth door keeps its south jamb and lintel, the hall door reads red alone.
        for (int y = 1; y < CORRIDOR_H - 1; y++)
            if (b.get(6, y, HEX_HALL.z0() - 1).getBlock() instanceof LightStripBlock) b.set(6, y, HEX_HALL.z0() - 1, AIR);
        // ...and a red threshold line across the hall's floor, where the hex begins.
        for (int x = -3; x <= 3; x++)
            if (b.get(x, 0, HEX_HALL.z0()).isAir() && !b.get(x, -1, HEX_HALL.z0()).isAir()) b.set(x, 0, HEX_HALL.z0(), strip("red", Direction.UP, true));
    }

    // ================================================================ floor plan (ground tier)

    /** A room carved out of the ground tier: x0..x1, z0..z1, floor 0 up to {@code h}. */
    public record Room(String name, int x0, int x1, int z0, int z1, int h) {}

    public static final Room ENTRY = new Room("entry", -10, 10, -35, -26, 12);
    public static final Room PODS = new Room("pods", 8, 34, -24, -6, 10);
    public static final Room GROWTH = new Room("growth", 8, 34, 6, 34, 12);
    /**
     * The globe's room, run east up to the figure hall's wall (x -4) and north up to the hex hall's (z 17), so
     * the camera can stand far enough back from the globe in its north-east corner.
     */
    public static final Room MAP = new Room("map", -34, -5, -14, 16, 21);
    /**
     * The hex hall: the full width the halls piece allows, so the far wall (z 34) carries five columns of the
     * lattice; its last row (z 33) holds the lattice's proud glass, and z 35 the hidden node network.
     */
    public static final Room HEX_HALL = new Room("hex_hall", -34, 5, 18, 33, 28);
    public static final Room VAULT_STAIR = new Room("vault_stair", -24, -8, -34, -18, 10);
    public static final Room[] ROOMS = {ENTRY, PODS, GROWTH, MAP, HEX_HALL, VAULT_STAIR};

    /** Corridors, 5 wide and 6 high: x0..x1, z0..z1. */
    static final int[][] CORRIDORS = {
            {-2, 2, -26, 18},       // main, from the entry hall north to the hex hall
            {-3, 3, 3, 17},         // its last stretch, the figure hall: 7 wide, walls at +-4
            {-8, 8, -2, 2},         // cross: map room to the east wing
            {-8, 8, -22, -18},      // south branch: vault stair to the pod hall
            {4, 8, 13, 17},         // to the growth chambers, off the figure hall behind the figure
    };

    /** The figure hall's stretch (and the growth door off it): no floor lines, the figure's tile alone lights its floor. */
    static boolean figureZone(int x, int z) {
        return x >= -4 && x <= 8 && z >= 3 && z <= 17;
    }
    static final int CORRIDOR_H = 6;

    // ================================================================ T1 exterior

    /** The central monolith: 21 x 21, rising from the second tier's roof to well above everything else. */
    public static final int MONOLITH_HALF = 10, MONOLITH_TOP = TIER3 + 30;
    /** The four corner towers, set back onto the second tier's corners and kept low under the monolith. */
    public static final int TOWER_TOP = TIER2 + 10;
    /** The top of everything the exterior draws (the monolith's roof), for the exterior piece's box. */
    public static final int EXTERIOR_TOP = MONOLITH_TOP + 2;

    /**
     * T1 (A4.1): the plaza and the building's shell. Two stepped black tiers under one dominant 21 x 21
     * monolith crowned in cyan, low towers on the second tier's corners, a slab cantilevered out over the
     * entrance, three stacked cyan hex outlines over a cyan-framed entrance slit, and four low black vents
     * on a plaza of mirror-black panels gridded with light, stepping down in cyan-lined terraces.
     */
    public static final class Exterior implements Design {
        @Override
        public void build(Builder b) {
            // A clean site: nothing that grows, at any height, over the plaza and the land around it.
            int clear = PLAZA + 14;
            weed(b, -clear, -29, -clear, clear, EXTERIOR_TOP, clear);
            // Before the plaza, so the terraces see the land as it was.
            terraces(b);
            approach(b);
            plaza(b);
            tier(b, CORE, 0, TIER1, 6);
            tier(b, CORE - 10, TIER1, TIER2, 5);
            for (int sx : new int[]{-1, 1})
                for (int sz : new int[]{-1, 1}) tower(b, sx * (CORE - 10), sz * (CORE - 10), 5, TOWER_TOP);
            monolith(b);
            for (int sx : new int[]{-1, 1})
                for (int sz : new int[]{-1, 1}) vent(b, sx * 46, sz * 46);
            entrance(b);
            canopy(b);
            // For scale: one small white figure at the foot of the approach, facing the building.
            if (b.columnInChunk(0, -70)) whiteFigure(b, 0, b.ground(0, -70), -70, 0);
        }

        /** Levels the site and lays the mirror floor with a grid of white strips set into it. */
        private void plaza(Builder b) {
            // Nothing grows against STEWARD's walls (cleared in build()); the turf round the plaza is worn thin.
            for (int x = -PLAZA - 14; x <= PLAZA + 14; x++)
                for (int z = -PLAZA - 14; z <= PLAZA + 14; z++) {
                    if (!b.columnInChunk(x, z) || Math.max(Math.abs(x), Math.abs(z)) <= PLAZA) continue;
                    int g = b.ground(x, z);
                    if (b.get(x, g - 1, z).is(Blocks.GRASS_BLOCK) && b.chance(x, 0, z, 120, 0.3)) b.set(x, g - 1, z, Blocks.COARSE_DIRT.defaultBlockState());
                }
            for (int x = -PLAZA; x <= PLAZA; x++)
                for (int z = -PLAZA; z <= PLAZA; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    b.clearAbove(x, 0, z, 30);
                    boolean line = (Math.floorMod(x, 12) == 0 || Math.floorMod(z, 12) == 0) && Math.max(Math.abs(x), Math.abs(z)) > CORE;
                    b.set(x, -1, z, line ? BLACK : GLOSS);
                    if (line && Math.floorMod(x + z, 2) == 0) b.set(x, 0, z, white(Direction.UP, Math.floorMod(z, 12) == 0));
                    b.foundation(x, -1, z, BLACK);
                }
            // The approach: a cyan-lined causeway to the entrance.
            for (int z = -PLAZA; z < GATE_Z; z++) {
                b.set(-4, 0, z, cyan(Direction.UP, false));
                b.set(4, 0, z, cyan(Direction.UP, false));
            }
        }

        /** Each terrace ring round the plaza is this wide and steps down this far. */
        static final int TERRACE = 6, TERRACE_DROP = 4, TERRACES = 2;

        /**
         * The plaza steps down to the land in engineered terraces instead of standing on a sheer black
         * block: two rings, each {@link #TERRACE_DROP} lower, wherever the land falls away. Each retaining
         * wall has a shadow gap under a charcoal lip, lit from inside by a concealed downlight, between
         * pilasters every six blocks. Where the land is higher than a terrace it is left alone.
         */
        private void terraces(Builder b) {
            int outer = PLAZA + TERRACES * TERRACE;
            for (int x = -outer; x <= outer; x++)
                for (int z = -outer; z <= outer; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    int d = Math.max(Math.abs(x), Math.abs(z));
                    if (d < PLAZA) continue;
                    if (Math.abs(x) <= 6 && z <= -PLAZA) continue;                        // the approach
                    int ring = d == PLAZA ? 0 : (d - PLAZA - 1) / TERRACE + 1;
                    int top = -1 - TERRACE_DROP * ring, next = top - TERRACE_DROP;
                    boolean edge = d == PLAZA + TERRACE * ring;
                    int g = b.ground(x, z) - 1;                                          // the surface block
                    boolean across = Math.abs(z) == d;                                   // the edge runs along x
                    int along = across ? x : z;
                    if (edge && ring < TERRACES && g < next) {
                        // A retaining wall down to the next terrace: lip, lit shadow gap, footing.
                        boolean corner = Math.abs(x) == Math.abs(z);
                        boolean pilaster = Math.floorMod(along, 6) == 0 || corner;
                        if (ring > 0) b.set(x, top, z, CHAR);
                        for (int y = next + 1; y <= top - 1; y++) b.set(x, y, z, pilaster ? CHAR : STONE);
                        if (!corner) {
                            // Two continuous cyan lines recessed into the face at a third and two thirds of its
                            // height, run straight through the pilasters.
                            Direction out = across ? (z > 0 ? Direction.SOUTH : Direction.NORTH) : (x > 0 ? Direction.EAST : Direction.WEST);
                            b.set(x, top - 3, z, cyan(out, true));
                            b.set(x, top - 1, z, cyan(out, true));
                        }
                        b.set(x, next, z, STONE);
                        b.foundation(x, next, z, STONE);
                    } else if (ring > 0 && g < top) {
                        b.set(x, top, z, edge ? CHAR : BLACK);
                        b.foundation(x, top, z, STONE);
                    }
                }
        }

        /**
         * The graded approach: the causeway carried on down the terraces as a broad stair, eleven wide,
         * between low parapets with a cyan line along their tops. Built only where the land is lower.
         */
        private void approach(Builder b) {
            int steps = TERRACES * TERRACE;
            int prev = -1;
            for (int i = 1; i <= steps; i++) {
                int z = -PLAZA - i, t = -1 - i * (TERRACES * TERRACE_DROP) / steps;
                boolean stepped = t < prev;
                prev = t;
                for (int x = -6; x <= 6; x++) {
                    if (!b.columnInChunk(x, z) || b.ground(x, z) - 1 >= t) continue;
                    b.set(x, t, z, Math.abs(x) == 4 ? BLACK : STONE);
                    b.foundation(x, t, z, STONE);
                    if (Math.abs(x) == 6) {
                        b.set(x, t + 1, z, CHAR);
                        if (Math.floorMod(i, 2) == 0) b.set(x, t + 2, z, cyan(Direction.UP, false));
                    } else if (stepped) {
                        b.set(x, t + 1, z, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.SOUTH));
                    }
                }
            }
        }

        /** One tier: a hollow black box from y0 to y1 with vertical white strips every {@code step}. */
        private void tier(Builder b, int half, int y0, int y1, int step) {
            for (int x = -half; x <= half; x++)
                for (int z = -half; z <= half; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    boolean edge = Math.abs(x) == half || Math.abs(z) == half;
                    for (int y = y0; y <= y1; y++) {
                        if (y == y1) { b.set(x, y, z, GLOSS); continue; }               // roof
                        if (!edge) { if (y0 == 0) b.set(x, y, z, AIR); continue; }      // the ground tier is hollow
                        b.set(x, y, z, Math.floorMod(y, 10) == 9 ? BLACK : GLOSS);
                    }
                    if (edge) {
                        int along = Math.abs(x) == half ? z : x;
                        Direction out = Math.abs(x) == half ? (x > 0 ? Direction.EAST : Direction.WEST) : (z > 0 ? Direction.SOUTH : Direction.NORTH);
                        // Light hierarchy: big dark planes cut by a few precise lines, at the corners and every
                        // twelfth column, rather than pinstripes on every face.
                        if ((Math.floorMod(along, 12) == 0 || Math.abs(along) == half - 2) && Math.abs(along) < half - 1)
                            for (int y = y0 + 2; y < y1 - 1; y++)
                                b.set(x + out.getStepX(), y, z + out.getStepZ(), white(out, false));
                        // A horizontal band of light along the top edge of each tier.
                        b.set(x + out.getStepX(), y1 - 1, z + out.getStepZ(), white(out, true));
                    }
                }
            if (y0 == 0) for (int x = -half + 1; x < half; x++) for (int z = -half + 1; z < half; z++)
                if (b.columnInChunk(x, z)) b.set(x, -1, z, GLOSS);
        }

        /** A square tower: plain black, lines of light at its corners and one band under the roof. */
        private void tower(Builder b, int cx, int cz, int half, int top) {
            for (int x = cx - half; x <= cx + half; x++)
                for (int z = cz - half; z <= cz + half; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    boolean onX = Math.abs(x - cx) == half, onZ = Math.abs(z - cz) == half, edge = onX || onZ;
                    for (int y = TIER1; y <= top; y++)
                        if (edge || y == top) b.set(x, y, z, Math.floorMod(y, 10) == 9 && y != top ? BLACK : GLOSS);
                    if (!edge) continue;
                    Direction out = onX ? (x > cx ? Direction.EAST : Direction.WEST) : (z > cz ? Direction.SOUTH : Direction.NORTH);
                    int ox = x + out.getStepX(), oz = z + out.getStepZ();
                    if (onX != onZ && (Math.abs(x - cx) == half - 1 || Math.abs(z - cz) == half - 1))     // corner lines only
                        for (int y = TIER1 + 2; y < top - 3; y++) b.set(ox, y, oz, white(out, false));
                    b.set(ox, top - 2, oz, white(out, true));
                }
        }

        /** The monolith: one sheer black column, a precise white line down each corner, one band near the top. */
        private void monolith(Builder b) {
            int h = MONOLITH_HALF, top = MONOLITH_TOP;
            for (int x = -h; x <= h; x++)
                for (int z = -h; z <= h; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    boolean onX = Math.abs(x) == h, onZ = Math.abs(z) == h, edge = onX || onZ;
                    for (int y = TIER2; y <= top; y++)
                        if (edge || y == top) b.set(x, y, z, Math.floorMod(y, 10) == 9 && y != top ? BLACK : GLOSS);
                    if (!edge) continue;
                    int along = onX ? z : x;
                    Direction out = onX ? (x > 0 ? Direction.EAST : Direction.WEST) : (z > 0 ? Direction.SOUTH : Direction.NORTH);
                    int ox = x + out.getStepX(), oz = z + out.getStepZ();
                    if (Math.abs(along) == h - 1 && !(onX && onZ))
                        for (int y = TIER2 + 1; y < top - 6; y++) b.set(ox, y, oz, white(out, false));
                    b.set(ox, top - 4, oz, white(out, true));
                }
            // The crown: the top two courses glow cyan all the way round, lanterns under a cyan glass skin.
            for (int x = -h - 1; x <= h + 1; x++)
                for (int z = -h - 1; z <= h + 1; z++) {
                    int r = Math.max(Math.abs(x), Math.abs(z));
                    if (r < h || !b.columnInChunk(x, z)) continue;
                    for (int y = top - 1; y <= top; y++) b.set(x, y, z, r == h ? LANTERN : CYAN_GLASS);
                }
        }

        /** A low black plinth vent on the plaza: a grille in its roof over a faint cyan glow. */
        private void vent(Builder b, int cx, int cz) {
            BlockState grille = Blocks.IRON_BARS.defaultBlockState();
            for (int x = cx - 5; x <= cx + 5; x++)
                for (int z = cz - 5; z <= cz + 5; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    int dx = x - cx, dz = z - cz, r = Math.max(Math.abs(dx), Math.abs(dz));
                    for (int y = 0; y <= 5; y++) {
                        if (y == 0) b.set(x, y, z, BLACK);
                        else if (r == 5) b.set(x, y, z, GLOSS);
                        else if (y == 5) b.set(x, y, z, r <= 2 ? grille : GLOSS);
                        else b.set(x, y, z, AIR);
                    }
                    if (r <= 2 && Math.floorMod(dx + dz, 2) == 0) b.set(x, 1, z, cyan(Direction.UP, false));
                }
        }

        /**
         * A slab three thick cantilevered twelve blocks out past the facade at the second tier, over the
         * entrance: a white edge on its lip, and lines of downlight on its underside over the causeway.
         */
        private void canopy(Builder b) {
            int x0 = -12, x1 = 12, back = -(CORE - 10) - 1, front = GATE_Z - 12, y1 = TIER2, y0 = TIER2 - 2;
            b.fill(x0, y0, front, x1, y1, back, GLOSS);
            b.fill(x0, y0, front, x1, y0, front, BLACK);
            for (int x = x0; x <= x1; x++) b.set(x, y1 - 1, front - 1, white(Direction.NORTH, true));
            for (int x = x0 + 1; x <= x1 - 1; x++) b.set(x, y0 - 1, front + 1, white(Direction.DOWN, true));
            for (int z = front + 2; z <= back; z++) {
                b.set(-4, y0 - 1, z, white(Direction.DOWN, false));
                b.set(4, y0 - 1, z, white(Direction.DOWN, false));
            }
        }

        /**
         * The entrance: a tall slit framed in cyan, under three large hex outlines stacked up the face in
         * emissive cyan, one on the ground tier and two on the second tier under the canopy.
         */
        private void entrance(Builder b) {
            int z = GATE_Z, z2 = -(CORE - 10);
            // Clear the tiers' pinstripes off the middle of the face, so the slit and the hexes stand alone.
            for (int x = -7; x <= 7; x++) {
                for (int y = 0; y < TIER1 - 1; y++) b.set(x, y, z - 1, AIR);
                for (int y = TIER1 + 1; y <= TIER2 - 3; y++) b.set(x, y, z2 - 1, AIR);
            }
            for (int x = -2; x <= 2; x++) for (int y = 0; y <= 9; y++) b.set(x, y, z, AIR);
            for (int y = 0; y <= 10; y++) {
                b.set(-3, y, z - 1, cyan(Direction.NORTH, false));
                b.set(3, y, z - 1, cyan(Direction.NORTH, false));
            }
            for (int x = -3; x <= 3; x++) b.set(x, 10, z - 1, cyan(Direction.NORTH, true));
            hexPanel(b, GATE_HEX_Y, z);
            hexPanel(b, TIER1 + 7, z2);
            hexPanel(b, TIER1 + 17, z2);
        }

        /**
         * One large flat-top hex outline, 13 wide and 9 tall, centered on x = 0 at height cy on the face at
         * {@code wallZ}: a lantern line in the wall under cyan glass standing one proud of it, the hexagon's
         * interior matte black.
         */
        private void hexPanel(Builder b, int cy, int wallZ) {
            // So the outline reads cyan (not pale) from the night wide: two courses of cyan glass over the
            // lantern, the outer one standing proud, and a cyan strip on its face along the line.
            for (int u = -6; u <= 6; u++)
                for (int v = -4; v <= 4; v++) {
                    b.set(u, cy + v, wallZ - 2, AIR);
                    b.set(u, cy + v, wallZ - 1, AIR);
                    if (hexLineEdge(u, v)) {
                        b.set(u, cy + v, wallZ - 1, CYAN_GLASS);
                        b.set(u, cy + v, wallZ, CYAN_GLASS);
                        b.set(u, cy + v, wallZ + 1, LANTERN);
                        boolean across = hexLineEdge(u - 1, v) && hexLineEdge(u + 1, v);
                        b.set(u, cy + v, wallZ - 2, cyan(Direction.NORTH, across));
                    } else if (hexIn(u, v, 6, 4)) b.set(u, cy + v, wallZ, BLACK);
                }
        }

        /**
         * The facade hexagon's outline, taken against all eight neighbors so the slanted sides step as
         * continuous 4-connected lines instead of a string of diagonal beads.
         */
        static boolean hexLineEdge(int u, int v) {
            if (!hexIn(u, v, 6, 4)) return false;
            for (int du = -1; du <= 1; du++)
                for (int dv = -1; dv <= 1; dv++) if (!hexIn(u + du, v + dv, 6, 4)) return true;
            return false;
        }

        /** The ground-tier hex's height on the facade; the corridors piece re-lays its lanterns behind the wall. */
        static final int GATE_HEX_Y = 20;

        /** The lantern line behind the ground-tier hex, in the wall cells the corridors piece fills. */
        static void gateHexBacking(Builder b) {
            for (int u = -6; u <= 6; u++)
                for (int v = -4; v <= 4; v++) if (hexLineEdge(u, v)) b.set(u, GATE_HEX_Y + v, GATE_Z + 1, LANTERN);
        }
    }

    // ================================================================ T3 server vaults

    /**
     * T3 (A4.3): STEWARD's server vaults under the core. Walls of racks dotted with cyan lights from
     * the floor to the ceiling, catwalk rings every ten blocks with bridges across the void, a towering
     * hex wall to the north, and switchback stairs down from the vault stair room.
     */
    public static final class Vaults implements Design {
        public static final int HALF = 28, BOTTOM = -48;
        static final int[] LEVELS = {-10, -20, -30, -40};

        @Override
        public void build(Builder b) {
            for (int x = -HALF - 2; x <= HALF + 2; x++)
                for (int z = -HALF - 2; z <= HALF + 2; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    boolean shell = Math.abs(x) > HALF || Math.abs(z) > HALF;
                    for (int y = BOTTOM - 2; y <= -2; y++) {
                        if (shell || y < BOTTOM) { b.set(x, y, z, BLACK); continue; }
                        b.set(x, y, z, y == BOTTOM ? GLOSS : AIR);
                    }
                }
            // Racks after the hall is cleared: their lights sit in the next column in.
            for (int x = -HALF; x <= HALF; x++)
                for (int z = -HALF; z <= HALF; z++)
                    if (b.columnInChunk(x, z)) rack(b, x, z);
            hexWall(b);
            for (int i = 0; i < LEVELS.length; i++) catwalk(b, LEVELS[i], i);
            stairs(b);
            // Light from the floor up: a cross of white strips on the mirror floor, dotted every third block.
            for (int i = -HALF + 1; i <= HALF - 1; i += 3) {
                b.set(i, BOTTOM + 1, 0, white(Direction.UP, true));
                b.set(0, BOTTOM + 1, i, white(Direction.UP, false));
            }
        }

        /** Racks three deep against the walls: black panels faced with rows of tiny cyan lights. */
        private void rack(Builder b, int x, int z) {
            int dx = HALF - Math.abs(x), dz = HALF - Math.abs(z);
            int depth = Math.min(dx, dz);
            if (depth > 2) return;
            boolean north = z == HALF - depth && dz <= dx;
            if (north && Math.abs(x) <= 9) return;                              // the hex wall goes there
            int along = dz <= dx ? x : z;
            Direction face = dz <= dx ? (z > 0 ? Direction.NORTH : Direction.SOUTH) : (x > 0 ? Direction.WEST : Direction.EAST);
            // Racks come in bays four wide between dark gaps. About a third of the bays are dark from floor to
            // ceiling, so the light falls in vertical bands; in the rest each row's line runs a different length.
            int band = Math.floorDiv(along, 5), pos = Math.floorMod(along, 5) - 1;
            boolean gap = pos < 0, dark = b.noise(band, 0, face.ordinal(), 131) < 0.35;
            for (int y = BOTTOM + 1; y <= -3; y++) {
                if (depth < 2) { b.set(x, y, z, GLOSS); continue; }
                b.set(x, y, z, gap ? BLACK : GLOSS);
                if (gap || dark || Math.floorMod(y, 3) == 0) continue;
                int len = 1 + (int) (b.noise(band, y, face.ordinal(), 132) * 4);
                int start = (int) (b.noise(band, y, face.ordinal(), 133) * (5 - len));
                if (pos >= start && pos < start + len)
                    b.set(x + face.getStepX(), y, z + face.getStepZ(), cyan(face, true));
            }
        }

        /**
         * The far wall: a towering hex lattice drawn in emissive cyan (glass flush in the wall over lanterns
         * set into the shell), black cells, white grazing lines at its edges, and in front of it the focal
         * point of the whole vault, one bright cyan core column from the floor to the ceiling.
         */
        private void hexWall(Builder b) {
            for (int x = -9; x <= 9; x++)
                for (int y = BOTTOM + 1; y <= -3; y++) {
                    boolean line = Math.abs(x) == 9 || y == BOTTOM + 1 || y == -3 || hexLine(x, y - BOTTOM - 4);
                    b.set(x, y, HALF, line ? CYAN_GLASS : BLACK);
                    if (line) b.set(x, y, HALF + 1, LANTERN);
                }
            for (int y = BOTTOM + 1; y <= -3; y++) {
                b.set(-10, y, HALF - 1, white(Direction.NORTH, false));
                b.set(10, y, HALF - 1, white(Direction.NORTH, false));
                // The core: lanterns three wide, sheathed in cyan glass, standing in the racks' gap at the wall.
                for (int x = -2; x <= 2; x++) {
                    b.set(x, y, HALF - 2, CYAN_GLASS);
                    b.set(x, y, HALF - 1, Math.abs(x) <= 1 ? LANTERN : CYAN_GLASS);
                }
            }
        }

        /** A ring walkway three wide inside the racks, with railings, and a bridge across. */
        private void catwalk(Builder b, int y, int i) {
            int in = HALF - 3;
            BlockState walk = Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP);
            for (int x = -in; x <= in; x++)
                for (int z = -in; z <= in; z++) {
                    int ring = in - Math.max(Math.abs(x), Math.abs(z));
                    boolean bridge = (i % 2 == 0 ? Math.abs(x) <= 1 : Math.abs(z) <= 1);
                    if (ring <= 2 || bridge) {
                        b.set(x, y, z, walk);
                        boolean rail = (ring == 2 && !bridge) || (bridge && ring > 2 && (i % 2 == 0 ? Math.abs(x) == 1 : Math.abs(z) == 1));
                        if (rail) b.set(x, y + 1, z, BARS);
                        if (ring == 2 && Math.floorMod(x + z, 9) == 0) b.set(x, y - 1, z, white(Direction.DOWN, true));
                    }
                }
        }

        /**
         * Switchback stairs. From the vault stair room's floor opening (x -22..-18, z -26..-22) down to
         * the first catwalk, then flight by flight along the south walkway between the levels.
         */
        private void stairs(Builder b) {
            for (int x = -22; x <= -18; x++)
                for (int z = -26; z <= -22; z++) b.set(x, -1, z, AIR);                  // the hole in the floor
            flight(b, -22, -1, LEVELS[0] + 1, true);
            for (int i = 0; i + 1 < LEVELS.length; i++) flight(b, i % 2 == 0 ? 12 : -22, LEVELS[i], LEVELS[i + 1] + 1, i % 2 == 0);
            flight(b, 12, LEVELS[3], BOTTOM + 1, false);
        }

        /** Stairs going down one block per block along z = -24..-22, starting at x0. */
        private void flight(Builder b, int x0, int yTop, int yBottom, boolean east) {
            int steps = yTop - yBottom;
            for (int s = 0; s <= steps; s++) {
                int x = east ? x0 + s : x0 - s, y = yTop - s;
                for (int z = -24; z <= -22; z++) {
                    for (int yy = y; yy <= y + 3; yy++) b.set(x, yy, z, AIR);
                    b.set(x, y - 1, z, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.StairBlock.FACING, east ? Direction.WEST : Direction.EAST));
                }
            }
        }
    }

    // ================================================================ T4 pod hall and growth chambers

    /**
     * T4: the east wing. The pod hall (A4.4, A4.5): the five missing crew asleep in glowing pods in an
     * arc in the dark. The growth chambers (A4.7): two rows of glass cylinders receding down an aisle,
     * each holding a featureless white blank, the "new humanity".
     */
    public static final class Wing implements Design {
        @Override
        public void build(Builder b) {
            weed(b, PODS);
            weed(b, GROWTH);
            podHall(b);
            growth(b);
            // And once more after, so no leaf or vine the rooms were cut through survives in them.
            deleaf(b, PODS);
            deleaf(b, GROWTH);
            shell(b, PODS, false);
            shell(b, GROWTH, false);
            ambient(b, PODS);
            ambient(b, GROWTH);
        }

        /** The five pods, in an arc opening west toward the door from the south branch corridor. */
        static final int[][] POD_SPOTS = {{20, -22}, {24, -19}, {26, -15}, {24, -11}, {20, -8}};

        /** The preservation spine against the east wall, x 31..34, z -17..-13: the machine every pod feeds. */
        static final int SPINE_X = 31, SPINE_Z = -15;
        /** Portal ribs and ceiling beams across the pod hall. */
        static final int[] POD_BEAMS = {11, 17, 23, 29};
        /**
         * The capsule's lower lantern cap, three clear blocks above the floor; its glass runs 5 up from there
         * and the upper cap sits just under the ceiling. The crew pod's lower half is in the glass's second course.
         */
        static final int POD_BASE = 3, POD_Y = POD_BASE + 2;

        /**
         * A4.4: the crew preservation hall. Five glowing capsules in an arc, each on a charcoal pedestal
         * with a cyan status line on its face, the crew asleep inside (their orange suits the only warm
         * thing in the room). Coolant ducts and lit cable channels run across the floor from every
         * pedestal to the preservation spine on the east wall, and cable trays overhead from every cap.
         * Portal ribs with concealed strips frame the hall; between them the ceiling is coffered with
         * cove light, and the walls are cut with recessed service bays.
         */
        private void podHall(Builder b) {
            Room r = PODS;
            int top = r.h() - 1;
            for (int x = r.x0(); x <= r.x1(); x++)
                for (int z = r.z0(); z <= r.z1(); z++) b.set(x, -1, z, FLOOR);
            // The ceiling: coffers one block up between the beams, a cove strip either side of each beam.
            for (int x = r.x0() + 1; x <= r.x1() - 1; x++) {
                boolean beam = false;
                for (int bx : POD_BEAMS) beam |= x == bx;
                if (beam) continue;
                for (int z = r.z0() + 1; z <= r.z1() - 1; z++) {
                    b.set(x, r.h(), z, AIR);
                    b.set(x, r.h() + 1, z, GLOSS);
                }
            }
            // The coves are cyan, not white: nothing in this hall may outshine the pods.
            for (int bx : POD_BEAMS)
                for (int z = r.z0() + 1; z <= r.z1() - 1; z++) {
                    b.set(bx - 1, r.h(), z, cyan(Direction.WEST, true));
                    b.set(bx + 1, r.h(), z, cyan(Direction.EAST, true));
                }
            // Walls: the hall's black concrete shell, re-laid so no grainy stone shows; portal ribs of glossy
            // panel with cyan flank light, north and south and one on the west wall; service bays framed in
            // matte black cut into the north and east.
            for (int x = r.x0() - 1; x <= r.x1() + 1; x++)
                for (int y = 0; y <= r.h(); y++) {
                    b.set(x, y, r.z0() - 1, BLACK);
                    b.set(x, y, r.z1() + 1, BLACK);
                }
            for (int z = r.z0(); z <= r.z1(); z++)
                for (int y = 0; y <= r.h(); y++) {
                    if (!Corridors.open(r.x0() - 1, y, z)) b.set(r.x0() - 1, y, z, BLACK);
                    b.set(r.x1() + 1, y, z, BLACK);
                }
            for (int bx : POD_BEAMS) {
                rib(b, bx, r.z0(), Direction.SOUTH, top, GLOSS, true);
                rib(b, bx, r.z1(), Direction.NORTH, top, GLOSS, true);
            }
            rib(b, r.x0(), -12, Direction.EAST, top, GLOSS, true);
            for (int x : new int[]{14, 26}) bay(b, x, r.z1() + 1, Direction.NORTH, true, BLACK);
            for (int z : new int[]{-21, -9}) bay(b, r.x1() + 1, z, Direction.WEST, true, BLACK);

            // Floor ducts from each pedestal's back to the spine, and trays overhead from each cap.
            for (int i = 0; i < POD_SPOTS.length; i++) {
                int x = POD_SPOTS[i][0], z = POD_SPOTS[i][1], out = z < SPINE_Z ? -1 : 1;
                if (Math.abs(z - SPINE_Z) <= SPINE_REACH) {
                    // Straight east into the spine's plinth; the cable channel on the side away from the middle.
                    ductX(b, x + 2, SPINE_X - 2, z, out);
                    for (int xx = x; xx <= SPINE_X - 2; xx++) b.set(xx, top, z, TRAY);
                } else {
                    // The outer pods: east past the plinth's corner, then in to its end.
                    int ex = SPINE_X + 1, ez = SPINE_Z + out * (SPINE_REACH + 1);
                    ductX(b, x + 2, ex, z, out);
                    ductZ(b, ex, z - out, ez, 1);
                    for (int xx = x; xx <= ex; xx++) b.set(xx, top, z, TRAY);
                    for (int zz = Math.min(z, ez); zz <= Math.max(z, ez); zz++) b.set(ex, top, zz, TRAY);
                }
            }
            for (int bx : POD_BEAMS) for (int z = r.z0() + 1; z <= r.z1() - 1; z++) b.set(bx, top, z, BLACK);
            spine(b, r);

            BlockState lower = ModBlocks.CREW_POD.get().defaultBlockState()
                    .setValue(com.tmac2k.allclear.block.CrewPodBlock.FACING, Direction.WEST);
            for (int i = 0; i < POD_SPOTS.length; i++) {
                int x = POD_SPOTS[i][0], z = POD_SPOTS[i][1];
                // No pedestal: clear air under the capsule, a matte black inlay in the mirror floor and a
                // round cyan halo on it under the capsule's footprint, so it reads as floating.
                for (int dx = -2; dx <= 2; dx++)
                    for (int dz = -2; dz <= 2; dz++) {
                        b.set(x + dx, -1, z + dz, BLACK);
                        for (int y = 0; y < POD_BASE; y++) b.set(x + dx, y, z + dz, AIR);
                        if (Math.max(Math.abs(dx), Math.abs(dz)) == 2 && Math.abs(dx) + Math.abs(dz) < 4)
                            b.set(x + dx, 0, z + dz, cyan(Direction.UP, Math.abs(dz) == 2));
                    }
                // The capsule: a hollow 3 x 5 x 3 column of cyan glass between two matte black caps, each
                // with one sea lantern at its middle seen only through the glass, hung from the ceiling by one
                // thin black duct. The pod (and the crew member) stands in the column's hollow core.
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++) {
                        boolean mid = dx == 0 && dz == 0;
                        b.set(x + dx, POD_BASE, z + dz, mid ? LANTERN : BLACK);
                        b.set(x + dx, POD_BASE + 6, z + dz, mid ? LANTERN : BLACK);
                        for (int y = POD_BASE + 1; y <= POD_BASE + 5; y++)
                            b.set(x + dx, y, z + dz, !mid || y == POD_BASE + 1 || y == POD_BASE + 5 ? CYAN_GLASS : AIR);
                    }
                // A black nub under the lower lantern, so its bare face never shows from below.
                b.set(x, POD_BASE - 1, z, BLACK);
                b.set(x, POD_Y, z, lower);
                b.set(x, POD_Y + 1, z, lower.setValue(com.tmac2k.allclear.block.CrewPodBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
                for (int y = POD_BASE + 7; y <= r.h() + 1; y++) b.set(x, y, z, BLACK);
                int variant = i + 1;
                b.entity(x + 0.5, POD_Y, z + 0.5, lvl -> ModEntities.CREW.get().create(lvl), c -> {
                    c.setVariant(variant);
                    c.setCrewState(com.tmac2k.allclear.entity.CrewEntity.State.CAPTIVE);
                });
            }
        }

        /** Overhead cable trays: matte black, no grainy stone slabs. */
        static final BlockState TRAY = BLACK;

        /** How far either side of the spine's middle its plinth and crown reach, so the inner pods' runs meet it. */
        static final int SPINE_REACH = 4;

        /**
         * A floor run along x at z, from xa to xb: a flush matte black coolant inlay in the mirror floor, and
         * beside it ({@code dz} across) a cable channel, one continuous cyan line in a matte groove.
         */
        private void ductX(Builder b, int xa, int xb, int z, int dz) {
            for (int x = Math.min(xa, xb); x <= Math.max(xa, xb); x++) {
                b.set(x, -1, z, BLACK);
                b.set(x, -1, z + dz, BLACK);
                b.set(x, 0, z + dz, cyan(Direction.UP, true));
            }
        }

        /** The same along z at x, from za to zb, the channel {@code dx} across. */
        private void ductZ(Builder b, int x, int za, int zb, int dx) {
            for (int z = Math.min(za, zb); z <= Math.max(za, zb); z++) {
                b.set(x, -1, z, BLACK);
                b.set(x + dx, -1, z, BLACK);
                b.set(x + dx, 0, z, cyan(Direction.UP, false));
            }
        }

        /**
         * The preservation spine: a charcoal-framed machine from floor to coffer, a glowing cyan core down its face
         * between two cyan lines, status lines down its flanks, a plinth and a crown that the ducts and
         * trays run into. The one focal point the pods all answer to.
         */
        private void spine(Builder b, Room r) {
            int x0 = SPINE_X, x1 = r.x1(), z0 = SPINE_Z - 2, z1 = SPINE_Z + 2, top = r.h() - 1;
            // Plinth and crown in glossy panel, the frame matte black: no grainy stone anywhere on the machine.
            b.fill(x0 - 1, 0, SPINE_Z - SPINE_REACH, x1, 0, SPINE_Z + SPINE_REACH, GLOSS);
            b.fill(x0 - 1, top, SPINE_Z - SPINE_REACH, x1, top, SPINE_Z + SPINE_REACH, GLOSS);
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++)
                    for (int y = 1; y <= r.h(); y++) {
                        if (y == top) continue;
                        boolean frame = z == z0 || z == z1;
                        boolean core = z == SPINE_Z && y < top && (x == x0 || x == x0 + 1);
                        b.set(x, y, z, core ? (x == x0 ? CYAN_GLASS : LANTERN) : x == x0 && !frame && y < top ? BLACK : frame ? BLACK : GLOSS);
                    }
            for (int y = 1; y < top; y++) {
                b.set(x0 - 1, y, SPINE_Z - 1, cyan(Direction.WEST, false));
                b.set(x0 - 1, y, SPINE_Z + 1, cyan(Direction.WEST, false));
                if (y >= 2 && y <= top - 2) {
                    b.set(x0 + 1, y, z0 - 1, cyan(Direction.NORTH, false));
                    b.set(x0 + 1, y, z1 + 1, cyan(Direction.SOUTH, false));
                }
            }
        }

        /** The aisle the growth chambers line, straight east from the door to a slit of light on the far wall. */
        static final int GROWTH_AISLE_Z = 20;

        /**
         * A4.7: two rows of chambers, stacked two high, either side of an aisle that runs to a single
         * vertical slit of white light on the far wall: the vanishing point. Each chamber holds a blank
         * on a cyan base light. A gantry caps each row; a dotted line of downlights runs down the aisle.
         */
        private void growth(Builder b) {
            Room r = GROWTH;
            int aisle = GROWTH_AISLE_Z;
            for (int side : new int[]{-5, 5}) {
                int cz = aisle + side;
                for (int x = r.x0() + 1; x <= r.x1() - 1; x++)
                    for (int dz = -1; dz <= 1; dz++)
                        for (int y = 10; y < r.h(); y++) b.set(x, y, cz + dz, GLOSS);
                for (int x = r.x0() + 3; x <= r.x1() - 3; x += 4) {
                    chamber(b, x, 0, cz, side < 0 ? 0 : 8);
                    chamber(b, x, 5, cz, side < 0 ? 0 : 8);
                }
            }
            for (int x = r.x0(); x <= r.x1(); x += 3) b.set(x, r.h() - 1, aisle, white(Direction.DOWN, true));
            for (int y = 1; y < r.h() - 1; y++) b.set(r.x1(), y, aisle, white(Direction.WEST, false));
            // Ribs down the long walls behind the rows, their light hidden on their flanks.
            for (int x : new int[]{11, 17, 23, 29}) {
                rib(b, x, r.z0(), Direction.SOUTH, r.h() - 1, BLACK, false);
                rib(b, x, r.z1(), Direction.NORTH, r.h() - 1, BLACK, false);
            }
        }

        /** One glass cylinder, three across, with a blank standing inside on a cyan base light. */
        private void chamber(Builder b, int cx, int y0, int cz, int facing) {
            BlockState glass = Blocks.CYAN_STAINED_GLASS_PANE.defaultBlockState();
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    b.set(cx + dx, y0, cz + dz, GLOSS);
                    b.set(cx + dx, y0 + 4, cz + dz, GLOSS);
                    if (dx == 0 && dz == 0) continue;
                    BlockState pane = glass;
                    if (dx == 0) pane = pane.setValue(net.minecraft.world.level.block.IronBarsBlock.EAST, true).setValue(net.minecraft.world.level.block.IronBarsBlock.WEST, true);
                    else if (dz == 0) pane = pane.setValue(net.minecraft.world.level.block.IronBarsBlock.NORTH, true).setValue(net.minecraft.world.level.block.IronBarsBlock.SOUTH, true);
                    else pane = pane.setValue(dx < 0 ? net.minecraft.world.level.block.IronBarsBlock.EAST : net.minecraft.world.level.block.IronBarsBlock.WEST, true)
                                .setValue(dz < 0 ? net.minecraft.world.level.block.IronBarsBlock.SOUTH : net.minecraft.world.level.block.IronBarsBlock.NORTH, true);
                    for (int y = y0 + 1; y <= y0 + 3; y++) b.set(cx + dx, y, cz + dz, pane);
                }
            // The blank (a gameplay entity, white by its texture) on a cyan base light, on a matte black plinth.
            b.set(cx, y0, cz, BLACK);
            b.set(cx, y0 + 1, cz, cyan(Direction.UP, false));
            b.set(cx, y0 + 2, cz, AIR);
            b.set(cx, y0 + 3, cz, AIR);
            float yaw = b.rotation().rotate(facing == 0 ? Direction.SOUTH : Direction.NORTH).toYRot();
            b.entity(cx + 0.5, y0 + 1, cz + 0.5, lvl -> ModEntities.BLANK.get().create(lvl), e -> {
                e.setYRot(yaw);
                e.setYHeadRot(yaw);
                e.yBodyRot = yaw;
            });
        }
    }

    // ================================================================ T5 hex hall and map room

    /**
     * T5: the hex hall (A4.6), where a vast wall of hex nodes lights up in a wave when the player steps
     * onto the plates before it, STEWARD's presence facing one small figure; and the map room (A4.8),
     * where a holographic Earth turns above a hex pedestal, ringed by screens.
     */
    public static final class Halls implements Design {
        @Override
        public void build(Builder b) {
            weed(b, HEX_HALL);
            weed(b, MAP);
            hexHall(b);
            mapRoom(b);
            deleaf(b, HEX_HALL);
            deleaf(b, MAP);
            shell(b, HEX_HALL, true);
            shell(b, MAP, false);
            ambient(b, HEX_HALL);
            ambient(b, MAP);
            doorFrames(b);
        }

        /** The one standing pad: on the main corridor's axis (x 0), at the foot of the hex wall. */
        static final int PAD_X = 0, PAD_Z = HEX_HALL.z1() - 1;
        /** The far wall's plane (matte black cells, the lantern line), and the hidden node network behind it. */
        static final int WALL_Z = HEX_HALL.z1() + 1, NET_Z = WALL_Z + 1;

        /**
         * A4.6: a dark mirror floor, and the whole far wall one true hex lattice ({@link #wallLine}): flat-top cells
         * in offset columns with 1:1 stepped slants, cropped at the wall's edges, matte black, every cell of every
         * edge lit (a lantern flush in the wall, no casing), so the outlines read as continuous lines. Behind the
         * lantern line a hidden network of STEWARD's hex nodes follows every edge (and the wall's border), and
         * at each of the hexagons' six vertices a node sits flush in the wall's plane, joined to the network,
         * so when the plate at the pad touches the wall's foot the wave of white light runs out vertex by
         * vertex. A single small pad under a single downlight, bare side walls with light only at their
         * floor and ceiling seams.
         */
        private void hexHall(Builder b) {
            Room r = HEX_HALL;
            int top = r.h() - 1;
            for (int x = r.x0(); x <= r.x1(); x++)
                for (int z = r.z0(); z <= r.z1(); z++) b.set(x, -1, z, BLACK);
            BlockState node = ModBlocks.STEWARD_HEX_NODE.get().defaultBlockState();
            for (int x = r.x0(); x <= r.x1(); x++)
                for (int y = 0; y <= top; y++) {
                    boolean line = wallLine(x, y), border = x == r.x0() || x == r.x1() || y == 0 || y == top;
                    b.set(x, y, r.z1(), AIR);
                    b.set(x, y, r.z1() - 1, AIR);
                    b.set(x, y, WALL_Z, line ? LANTERN : BLACK);
                    // The network: every edge cell, the corner cells that join its diagonal steps, and the border.
                    b.set(x, y, NET_Z, wallNet(x, y) || border ? node : BLACK);
                    // Every lamp sits flush in the black wall, no casing: a vertex is a node in the wall's plane,
                    // joined straight back to the network, so the wave still shows on the wall's face.
                    if (line && wallVertex(x, y)) b.set(x, y, WALL_Z, node);
                }
            // The pad: hex underfoot, ringed in cyan on the floor, the plate against a node in the wall's foot.
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 1; dz++) {
                    int x = PAD_X + dx, z = PAD_Z + dz;
                    if (Math.abs(dx) <= 1 && dz >= -1) b.set(x, -1, z, HEX);
                    else b.set(x, 0, z, cyan(Direction.UP, Math.abs(dx) <= 1));
                }
            b.set(PAD_X, 0, WALL_Z, node);
            b.set(PAD_X, 0, PAD_Z + 1, Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE.defaultBlockState());
            b.set(PAD_X, top, PAD_Z, white(Direction.DOWN, false));
            // The side walls stay bare: one white line along each floor seam and each ceiling seam.
            for (int z = r.z0(); z <= r.z1() - 2; z++)
                for (int x : new int[]{r.x0(), r.x1()}) {
                    b.set(x, 0, z, white(Direction.UP, false));
                    b.set(x, top, z, white(Direction.DOWN, false));
                }
            // A processional: two lines on the floor up to the pad, starting well clear of the figure's dark.
            for (int z = FIGURE_Z + 11; z < PAD_Z - 2; z++) {
                b.set(PAD_X - 3, 0, z, white(Direction.UP, false));
                b.set(PAD_X + 3, 0, z, white(Direction.UP, false));
            }
            figure(b);
        }

        /** Where the scale figure stands: on the main corridor's axis in the figure hall, 24 blocks back from the wall. */
        static final int FIGURE_X = 0, FIGURE_Z = 10;

        /**
         * For scale: one still, white, person-sized figure on the main corridor's axis in the figure hall, its
         * back to the camera, facing the hex wall. It stands on its own lit tile, a 3 x 3 of sea lanterns
         * flush in the floor in a white concrete frame, the only light on the floor for ten blocks around it.
         */
        private void figure(Builder b) {
            int fx = FIGURE_X, fz = FIGURE_Z;
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    boolean frame = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    b.set(fx + dx, -1, fz + dz, frame ? Blocks.WHITE_CONCRETE.defaultBlockState() : LANTERN);
                    b.set(fx + dx, 0, fz + dz, AIR);
                }
            whiteFigure(b, fx, 0, fz, 0);
        }

        // ---------------------------------------------------------------- the hex wall's lattice

        /**
         * The hex hall's lattice: flat-top hexagons with vertices at (+-8, 0) and (+-3, +-5) from each center, so
         * every slanted edge runs exactly 1 across per 1 up: a clean staircase of single blocks, one per row, no
         * paired steps. Columns {@link #HEX_COL} (11) apart, odd columns raised half a cell (5), so neighboring
         * cells share their edges exactly; a cell is centered on (0, 14), behind the figure. Each edge is
         * rasterized from its lower endpoint, so a shared edge comes out identical from both of its cells. The
         * node network adds the corner cell under every diagonal step, so it stays face-connected for the wave.
         * The wall (x -34..5, y 0..27), with O a vertex, # a lit edge cell and . a hidden network corner:
         *
         * <pre>
         * 27        #.       .#           #.       .#
         * 26       #.         .#         #.         .
         * 25      #.           .#       #.
         * 24 ####O.             .O#####O.
         * 23     .#             #.     .#
         * 22      .#           #.       .#
         * 21       .#         #.         .#         #
         * 20        .#       #.           .#       #.
         * 19         .O#####O.             .O#####O.
         * 18         #.     .#             #.     .#
         * 17        #.       .#           #.       .#
         * 16       #.         .#         #.         .
         * 15      #.           .#       #.
         * 14 ####O.             .O#####O.
         * 13     .#             #.     .#
         * 12      .#           #.       .#
         * 11       .#         #.         .#         #
         * 10        .#       #.           .#       #.
         *  9         .O#####O.             .O#####O.
         *  8         #.     .#             #.     .#
         *  7        #.       .#           #.       .#
         *  6       #.         .#         #.         .
         *  5      #.           .#       #.
         *  4 ####O.             .O#####O.
         *  3     .#             #.     .#
         *  2      .#           #.       .#
         *  1       .#         #.         .#         #
         *  0        .#       #.           .#       #.
         * </pre>
         */
        static final int HEX_EDGE = 8, HEX_TOP = 3, HEX_HALF_H = 5, HEX_COL = 11, HEX_CELL_H = 10, HEX_Y0 = 14;
        private static final int GU = 48, GV0 = -24, GV = 96;
        private static final boolean[][] LINE = new boolean[2 * GU + 1][GV], NET = new boolean[2 * GU + 1][GV],
                VERT = new boolean[2 * GU + 1][GV];

        static {
            for (int c = -4; c <= 4; c++)
                for (int row = -2; row <= 3; row++) {
                    int cx = c * HEX_COL, cy = HEX_Y0 + row * HEX_CELL_H + (Math.floorMod(c, 2) == 1 ? HEX_HALF_H : 0);
                    int a = HEX_EDGE, s = HEX_TOP, h = HEX_HALF_H;
                    int[][] v = {{cx + a, cy}, {cx + s, cy + h}, {cx - s, cy + h}, {cx - a, cy}, {cx - s, cy - h}, {cx + s, cy - h}};
                    for (int i = 0; i < 6; i++) {
                        mark(VERT, v[i][0], v[i][1]);
                        int[] p = v[i], q = v[(i + 1) % 6];
                        if (p[1] > q[1] || p[1] == q[1] && p[0] > q[0]) { int[] t = p; p = q; q = t; }
                        line8(p[0], p[1], q[0], q[1]);
                    }
                }
        }

        private static void mark(boolean[][] g, int u, int v) {
            int i = u + GU, j = v - GV0;
            if (i >= 0 && i < g.length && j >= 0 && j < GV) g[i][j] = true;
        }

        private static boolean at(boolean[][] g, int u, int v) {
            int i = u + GU, j = v - GV0;
            return i >= 0 && i < g.length && j >= 0 && j < GV && g[i][j];
        }

        /**
         * One edge, y0 <= y1: a horizontal run, or one cell per row at the rounded true x (on the 1:1 slants
         * exact, no rounding), plus the network's corner cell under each diagonal step.
         */
        private static void line8(int x0, int y0, int x1, int y1) {
            if (y0 == y1) {
                for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) { mark(LINE, x, y0); mark(NET, x, y0); }
                return;
            }
            int px = x0;
            for (int y = y0; y <= y1; y++) {
                int x = x0 + (int) Math.round((y - y0) * (double) (x1 - x0) / (y1 - y0));
                mark(LINE, x, y);
                mark(NET, x, y);
                if (y > y0 && x != px) mark(NET, x, y - 1);
                px = x;
            }
        }

        /** Whether the hex hall's far wall cell at (x, y) is on an edge of the lattice (lit). */
        static boolean wallLine(int x, int y) {
            Room r = HEX_HALL;
            if (x < r.x0() || x > r.x1() || y < 0 || y >= r.h()) return false;
            return at(LINE, x - PAD_X, y);
        }

        /** Whether the wall cell at (x, y) carries the hidden node network: an edge cell or a step's corner. */
        static boolean wallNet(int x, int y) {
            return at(NET, x - PAD_X, y);
        }

        /** Whether the wall cell at (x, y) is one of the hexagons' vertices. */
        static boolean wallVertex(int x, int y) {
            return at(VERT, x - PAD_X, y);
        }

        /** The holographic Earth: radius, center (9 above the floor), and the floor ring round it. */
        static final int GLOBE_R = 8, GLOBE_X = -23, GLOBE_Y = 9, GLOBE_Z = -3;

        /**
         * A4.8: a holographic Earth, a hollow voxel sphere one block thick and nothing inside it: a wireframe of
         * light-blue glass on the latitude and longitude lines every 30 degrees, the continents in cyan concrete
         * (from the fixed world map) on the shell, the sea open air. Hidden lights round it (none inside) light the
         * shell, and four floor uplights wash it from below. Under it
         * a mirror disc in a black concrete ring (r 9-10), its inner edge (r 9) a line of sea lanterns. The
         * globe sits off the room's middle (south-west), so the camera stands far back in the north-east corner.
         */
        private void mapRoom(Builder b) {
            Room r = MAP;
            int cx = GLOBE_X, cy = GLOBE_Y, cz = GLOBE_Z, radius = GLOBE_R;
            BlockState sea = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(), land = Blocks.CYAN_CONCRETE.defaultBlockState();
            BlockState light = Blocks.LIGHT.defaultBlockState();
            // The floor: mirror panels, and round the globe a black concrete annulus (r 9-10) whose inner edge is
            // a glowing lip of light-blue glass over lanterns.
            for (int x = r.x0(); x <= r.x1(); x++)
                for (int z = r.z0(); z <= r.z1(); z++) {
                    double d = Math.hypot(x - cx, z - cz);
                    boolean edge = d > radius + 0.5 && d <= radius + 1.5, ring = d > radius + 1.5 && d <= radius + 2.5;
                    b.set(x, -1, z, edge ? LANTERN : ring ? BLACK : GLOSS);
                    b.set(x, 0, z, AIR);
                }
            // Four uplights on the diagonals just outside the ring, each a lantern flush in the floor with a
            // hidden light over it, washing the shell's underside.
            for (int sx : new int[]{-1, 1})
                for (int sz : new int[]{-1, 1}) {
                    int ux = cx + sx * 8, uz = cz + sz * 8;
                    b.set(ux, -1, uz, LANTERN);
                    b.set(ux, 0, uz, white(Direction.UP, false));
                    b.set(ux - sx, 1, uz - sz, light);
                }
            // The shell: exactly the cells whose centers lie within half a block of the sphere (|d - r| < 0.5), a
            // true one-block skin of about 4 pi r^2 (~800) cells; everything inside it is cleared to air.
            double step = Math.PI / 6;
            for (int x = cx - radius - 1; x <= cx + radius + 1; x++)
                for (int y = cy - radius - 1; y <= cy + radius + 1; y++)
                    for (int z = cz - radius - 1; z <= cz + radius + 1; z++) {
                        double dx = x - cx, dy = y - cy, dz = z - cz, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (d <= radius - 0.5) { b.set(x, y, z, AIR); continue; }
                        if (Math.abs(d - radius) >= 0.5) continue;
                        double lat = Math.asin(dy / d), lon = Math.atan2(dz, dx);
                        boolean latLine = Math.abs(lat - Math.round(lat / step) * step) * radius < 0.5;
                        boolean lonLine = Math.abs(lat) < Math.toRadians(75)
                                && Math.abs(lon - Math.round(lon / step) * step) * radius * Math.cos(lat) < 0.5;
                        if (LandMask.isLand(lat, lon)) b.set(x, y, z, land);
                        else if (latLine || lonLine) b.set(x, y, z, sea);
                        else b.set(x, y, z, AIR);
                    }
            // Hidden lights just off the shell round it (none inside), so the land's faces are lit.
            for (Direction dir : Direction.values())
                if (dir != Direction.DOWN) b.set(cx + dir.getStepX() * (radius + 2), cy + dir.getStepY() * (radius + 2), cz + dir.getStepZ() * (radius + 2), light);
            // The walls: matte black ribs with concealed light, kept off the corner the camera stands in.
            int top = r.h() - 1;
            for (int z : new int[]{-12, -6, 0, 6, 12}) {
                rib(b, r.x0(), z, Direction.EAST, top, BLACK, false);
                if (z < 6) rib(b, r.x1(), z, Direction.WEST, top, BLACK, false);
            }
            for (int x : new int[]{-31, -15, -9}) rib(b, x, r.z0(), Direction.SOUTH, top, BLACK, false);
            for (int x : new int[]{-29, -23, -17}) rib(b, x, r.z1(), Direction.NORTH, top, BLACK, false);
            // Screens on the south and west walls behind the globe, well outside its ring.
            int[][] screens = {{-27, r.z0(), 2}, {-19, r.z0(), 2}, {-11, r.z0(), 2}, {r.x0(), 9, 3}, {r.x0(), 14, 3}, {-33, r.z0(), 2}};
            for (int i = 0; i < screens.length; i++) {
                Direction face = screens[i][2] == 2 ? Direction.SOUTH : Direction.EAST;
                b.set(screens[i][0], 4, screens[i][1], ModBlocks.MONITOR.get().defaultBlockState()
                        .setValue(com.tmac2k.allclear.block.MonitorBlock.FACING, face)
                        .setValue(com.tmac2k.allclear.block.MonitorBlock.DAY, 1 + i));
            }
            for (int x = r.x0(); x <= r.x1(); x += 4) {
                b.set(x, r.h() - 1, r.z0(), white(Direction.DOWN, true));
                b.set(x, r.h() - 1, r.z1(), white(Direction.DOWN, true));
            }
        }

        private static double sq(double v) {
            return v * v;
        }
    }

    /** The world map behind the hologram: data/allclear/map/landmask.png (96 x 48, white = land). */
    static final class LandMask {
        private static boolean[][] land;

        static synchronized boolean isLand(double lat, double lon) {
            if (land == null) load();
            int w = land.length, h = land[0].length;
            int u = Math.floorMod((int) ((lon + Math.PI) / (2 * Math.PI) * w), w);
            int v = Math.max(0, Math.min(h - 1, (int) ((Math.PI / 2 - lat) / Math.PI * h)));
            return land[u][v];
        }

        private static void load() {
            try (var in = Facility.class.getResourceAsStream("/data/allclear/map/landmask.png")) {
                var img = javax.imageio.ImageIO.read(in);
                land = new boolean[img.getWidth()][img.getHeight()];
                for (int x = 0; x < img.getWidth(); x++)
                    for (int y = 0; y < img.getHeight(); y++) {
                        int c = img.getRGB(x, y);
                        land[x][y] = ((c >>> 24) > 128) && (((c >> 16) & 255) + ((c >> 8) & 255) + (c & 255)) > 384;
                    }
            } catch (Exception e) {
                land = new boolean[][]{{false}};
            }
        }
    }

    // ================================================================ T2 corridors and sentries

    /**
     * T2 (A4.2): the ground tier is solid black but for the rooms and the corridors between them.
     * Corridors are mirror-floored and walled in matte black, drawn in continuous white lines along the
     * floor seams and the ceiling's centerline, and watched by still android sentries standing in alcoves.
     */
    public static final class Corridors implements Design {
        @Override
        public void build(Builder b) {
            int in = CORE - 1;
            for (int x = -in; x <= in; x++)
                for (int z = -in; z <= in; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    for (int y = 0; y < TIER1; y++) {
                        boolean face = !open(x, y, z) && (open(x + 1, y, z) || open(x - 1, y, z) || open(x, y, z + 1) || open(x, y, z - 1));
                        b.set(x, y, z, open(x, y, z) ? AIR : face ? WALL : BLACK);
                    }
                    // C3: a grey floor everywhere inside, so the floor reads under the strips.
                    if (open(x, 0, z)) b.set(x, -1, z, FLOOR);
                }
            Exterior.gateHexBacking(b);
            for (Alcove a : ALCOVES) alcove(b, a);
            ambient(b, -in, -in, in, in);
            // Dress each corridor: clean black walls, a continuous white line along both floor seams and one
            // down the middle of the ceiling. The main (north-south) corridor's floor lines run unbroken past
            // the alcoves and straight across every junction; a side corridor's lines run up to the main
            // corridor's and stop there, so no floor line is ever cut short. All stop inside the taller rooms.
            for (int[] c : CORRIDORS) {
                boolean alongZ = (c[3] - c[2]) > (c[1] - c[0]);
                if (alongZ) {
                    int mid = (c[0] + c[1]) / 2;
                    for (int z = c[2]; z <= c[3]; z++) {
                        if (open(mid, CORRIDOR_H, z) || figureZone(mid, z)) continue;   // a taller room, or the figure hall
                        if (z < 0) {                                                     // the floor seams stop at the cross
                            b.set(c[0], 0, z, white(Direction.UP, false));
                            b.set(c[1], 0, z, white(Direction.UP, false));
                        }
                        b.set(mid, CORRIDOR_H - 1, z, white(Direction.DOWN, false));
                    }
                } else {
                    int mid = (c[2] + c[3]) / 2;
                    for (int x = c[0]; x <= c[1]; x++) {
                        if (open(x, CORRIDOR_H, mid) || figureZone(x, mid)) continue;
                        b.set(x, CORRIDOR_H - 1, mid, white(Direction.DOWN, true));
                        if (inMainCorridor(x, c[2]) || inMainCorridor(x, c[3])) continue;
                        b.set(x, 0, c[2], white(Direction.UP, true));
                        b.set(x, 0, c[3], white(Direction.UP, true));
                    }
                }
            }
            // The figure hall (x -3..3, z 3..17): matte black walls at +-4 and ceiling at 6 (the fill), its only
            // light one white line mounted along the top of each wall, broken where the growth door opens.
            for (int z = 3; z <= 17; z++) {
                b.set(-3, CORRIDOR_H - 1, z, white(Direction.EAST, true));
                if (!open(4, 1, z)) b.set(3, CORRIDOR_H - 1, z, white(Direction.WEST, true));
            }
            // The entry hall: tall, white lines under its ceiling, a cyan line along the far wall either side
            // of the corridor's mouth.
            Room e = ENTRY;
            for (int x = e.x0(); x <= e.x1(); x++) {
                b.set(x, e.h() - 1, e.z0(), white(Direction.DOWN, true));
                b.set(x, e.h() - 1, e.z1(), white(Direction.DOWN, true));
                if (Math.abs(x) > 2) b.set(x, CORRIDOR_H - 1, e.z1(), cyan(Direction.NORTH, true));
            }
            // Two more flank the inside of the entrance, each under a light from the hall's ceiling.
            for (int sx : new int[]{-1, 1}) {
                int x = sx * 5, z = -33;
                b.set(x, -1, z, TRIM);
                b.set(x, e.h() - 1, z, white(Direction.DOWN, false));
                sentry(b, x, z, sx < 0 ? Direction.EAST : Direction.WEST);
                // An honor guard down each side wall of the entry hall, out of every corridor camera's frame.
                for (int gz = -34; gz <= -28; gz += 2) {
                    int gx = sx * (e.x1() - 1);
                    b.set(gx, -1, gz, TRIM);
                    b.set(gx, e.h() - 1, gz, white(Direction.DOWN, false));
                    sentry(b, gx, gz, sx < 0 ? Direction.EAST : Direction.WEST);
                }
            }
            // Leaves a neighbor's trees threw into the corridors before its own facility step ran.
            for (int[] c : CORRIDORS) deleaf(b, c[0] - 1, -1, c[2] - 1, c[1] + 1, CORRIDOR_H, c[3] + 1);
            deleaf(b, ENTRY);
            doorFrames(b);
        }

        /** A shallow alcove three wide in a corridor wall: (x, z) is its middle cell, facing into the corridor. */
        record Alcove(int x, int z, Direction facing) {}

        /** Sentry alcoves (A4.2), about every twelve blocks along the corridors, kept clear of junctions. */
        static final Alcove[] ALCOVES = {
                // Only where no camera down the main corridor or the figure hall can see them: the cross
                // corridor's south wall (behind the figure-hall camera, hidden from the main corridor by its
                // walls) and the south branch's south wall (beside the corridor camera, out of its frame).
                // The main corridor, the cross corridor's north wall and the figure hall stay empty.
                new Alcove(6, -3, Direction.SOUTH),
                new Alcove(-5, -23, Direction.SOUTH), new Alcove(5, -23, Direction.SOUTH),
        };
        static final int ALCOVE_H = 4;

        /** Whether this wall cell is cut away by an alcove. */
        static boolean inAlcove(int x, int z) {
            for (Alcove a : ALCOVES) {
                Direction side = a.facing().getClockWise();
                for (int k = -1; k <= 1; k++)
                    if (x == a.x() + side.getStepX() * k && z == a.z() + side.getStepZ() * k) return true;
            }
            return false;
        }

        /** Carves an alcove: black gloss behind, mirror underfoot, one downlight, one still sentry. */
        private void alcove(Builder b, Alcove a) {
            Direction side = a.facing().getClockWise();
            int bx = -a.facing().getStepX(), bz = -a.facing().getStepZ();
            for (int k = -1; k <= 1; k++) {
                int x = a.x() + side.getStepX() * k, z = a.z() + side.getStepZ() * k;
                b.set(x, -1, z, GLOSS);
                for (int y = 0; y < ALCOVE_H; y++) {
                    b.set(x, y, z, AIR);
                    b.set(x + bx, y, z + bz, GLOSS);
                }
            }
            b.set(a.x(), ALCOVE_H - 1, a.z(), white(Direction.DOWN, side.getAxis() == Direction.Axis.X));
            // A backlight: a cyan strip up the alcove's back wall either side of the sentry, so the white
            // android stands out as a silhouette against a cyan glow.
            for (int k : new int[]{-1, 1})
                for (int y = 0; y < ALCOVE_H; y++)
                    b.set(a.x() + side.getStepX() * k, y, a.z() + side.getStepZ() * k, cyan(a.facing(), false));
            sentry(b, a.x(), a.z(), a.facing());
        }

        /** Whether (x, z) is on the floor of a north-south corridor, whose seam lines run through junctions. */
        static boolean inMainCorridor(int x, int z) {
            for (int[] c : CORRIDORS)
                if ((c[3] - c[2]) > (c[1] - c[0]) && x >= c[0] && x <= c[1] && z >= c[2] && z <= c[3]) return true;
            return false;
        }

        /** Air inside a room or corridor. */
        static boolean open(int x, int y, int z) {
            for (Room r : ROOMS)
                if (x >= r.x0() && x <= r.x1() && z >= r.z0() && z <= r.z1() && y < r.h()) return true;
            for (int[] c : CORRIDORS)
                if (x >= c[0] && x <= c[1] && z >= c[2] && z <= c[3] && y < CORRIDOR_H) return true;
            return false;
        }

        /** A still android sentry, watching the way it faces. */
        private void sentry(Builder b, int x, int z, Direction facing) {
            float yaw = b.rotation().rotate(facing).toYRot();
            b.entity(x + 0.5, 0, z + 0.5, lvl -> ModEntities.FACSIMILE.get().create(lvl), f -> {
                f.setVariant(com.tmac2k.allclear.entity.FacsimileEntity.Variant.ANDROID);
                f.setYRot(yaw);
                f.setYHeadRot(yaw);
                f.yBodyRot = yaw;
                f.setHome(b.world(x, 0, z));
                f.setRole(com.tmac2k.allclear.entity.FacsimileEntity.Role.SENTRY);
            });
        }
    }
}

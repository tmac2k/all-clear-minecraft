package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.block.LightStripBlock;
import com.tmac2k.allclear.block.PortFixtureBlock;
import com.tmac2k.allclear.port.PortSite;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Lifeboat Field, Marian's surface port on Mars. {@link Field} draws everything that never changes (the
 * dust and its hardstands, the pads, the launch mesa and gantry, the arrivals wing, the habitat row and
 * its domes, the tower) and ends by drawing the default
 * state; {@link State} draws only what changes with the port's state number (lights, the ship, crates,
 * the ledger's additions) and draws all of it for every number, so it can be re-run in any order.
 * Every position the runtime uses comes from {@link PortSite}.
 */
public final class LifeboatField {
    private LifeboatField() {}

    // ================================================================ palette (resolved on first build)

    /** Blocks, looked up the first time a design runs (other mods' registries are ready by then). */
    private static final class P {
        static final BlockState AIR = Blocks.AIR.defaultBlockState();
        static final BlockState WHITE = ModBlocks.HULL_PLATE.get().defaultBlockState();
        static final BlockState DARK = ModBlocks.HULL_PLATE_DARK.get().defaultBlockState();
        static final BlockState ORANGE = ModBlocks.HULL_PLATE_ORANGE.get().defaultBlockState();
        static final BlockState GRIMY = ModBlocks.HULL_PLATE_GRIMY.get().defaultBlockState();
        static final BlockState SCORCHED = ModBlocks.HULL_PLATE_SCORCHED.get().defaultBlockState();
        static final BlockState WHITE_SLAB = ModBlocks.HULL_PLATE_SLAB.get().defaultBlockState();
        static final BlockState DARK_SLAB = ModBlocks.HULL_PLATE_DARK_SLAB.get().defaultBlockState();
        static final BlockState DARK_STAIRS_WEST = ModBlocks.HULL_PLATE_DARK_STAIRS.get().defaultBlockState()
                .setValue(StairBlock.FACING, Direction.WEST);
        static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState();
        static final BlockState GLASS = Blocks.GLASS.defaultBlockState();
        static final BlockState BARREL = Blocks.BARREL.defaultBlockState();
        static final BlockState CASE = ModBlocks.SUPPLY_CASE.get().defaultBlockState();

        /** The apron: a calm grey. */
        static final BlockState FLOOR = or("ad_astra:steel_plating", Blocks.SMOOTH_STONE.defaultBlockState());
        /** The build lot's floor: levelled regolith laid as brick inside its painted frame, so the player sees where their ground starts. */
        static final BlockState LOT = or("ad_astra:mars_stone_bricks", Blocks.POLISHED_ANDESITE.defaultBlockState());
        /** A cracked brick here and there in the lot. */
        static final BlockState LOT_WORN = or("ad_astra:cracked_mars_stone_bricks", LOT);
        static final BlockState SAND = or("ad_astra:mars_sand", Blocks.RED_SAND.defaultBlockState());
        static final BlockState STONE = or("ad_astra:mars_stone", Blocks.TERRACOTTA.defaultBlockState());
        static final BlockState STEEL = or("ad_astra:steel_block", Blocks.IRON_BLOCK.defaultBlockState());
        static final BlockState VENT = or("ad_astra:vent", DARK_SLAB);
        /** Broken regolith: the heaps on the dust and the mesa's banks, beside Mars stone. */
        static final BlockState COBBLE = or("ad_astra:mars_cobblestone", Blocks.TERRACOTTA.defaultBlockState());
        /** Rust: the weathered panels of the habitat blocks. */
        static final BlockState RUST = Blocks.ORANGE_TERRACOTTA.defaultBlockState();
        static final BlockState RUST2 = Blocks.TERRACOTTA.defaultBlockState();
        /** A lamp behind a window or in a dome's floor (the state swaps it for dark plate). */
        static final BlockState LAMP = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
        /** The glass of the lit windows and of the light bars over the doors: amber with the lamp behind it. */
        static final BlockState AMBER = Blocks.ORANGE_STAINED_GLASS.defaultBlockState();
        static final BlockState PIPE_Z;
        /** The launch pad's nine parts, north-west first, or null without Ad Astra. */
        static final BlockState[] PAD;

        static {
            BlockState pipe = Builder.foreign("ad_astra:steel_pillar", "axis=z");
            PIPE_Z = pipe != null ? pipe : DARK;
            String[] parts = {"north_west", "north", "north_east", "west", "center", "east", "south_west", "south", "south_east"};
            BlockState[] pad = new BlockState[9];
            for (int i = 0; i < 9; i++) pad[i] = Builder.foreign("ad_astra:launch_pad", "part=" + parts[i]);
            PAD = pad[4] == null ? null : pad;
        }

        private static BlockState or(String id, BlockState fallback) {
            BlockState s = Builder.foreign(id, null);
            return s != null ? s : fallback;
        }
    }

    // ================================================================ small helpers

    private static final int DARK_LOOK = 0, LIT = 1, RED = 2;

    /** A strip in one of the three looks; {@code warm} picks warm white (Noor's side, the colony) over orange. */
    private static BlockState strip(int look, boolean warm, Direction facing, boolean across) {
        Block block = look == LIT ? ModBlocks.LIGHT_STRIPS.get(warm ? "warm_white" : "orange").get()
                : look == RED ? ModBlocks.LIGHT_STRIP_RED.get() : ModBlocks.LIGHT_STRIP_DARK.get();
        return block.defaultBlockState().setValue(LightStripBlock.FACING, facing).setValue(LightStripBlock.ACROSS, across);
    }

    /** Whether the chunk being drawn overlaps the box of columns (any chunk that does holds one of these points). */
    private static boolean touches(Builder b, int x0, int z0, int x1, int z1) {
        for (int x = x0; ; x = Math.min(x + 16, x1)) {
            for (int z = z0; ; z = Math.min(z + 16, z1)) {
                if (b.columnInChunk(x, z)) return true;
                if (z == z1) break;
            }
            if (x == x1) break;
        }
        return false;
    }

    private static BlockState door(Block door, Direction facing, boolean upper) {
        return door.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
                .setValue(DoorBlock.HALF, upper ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
    }

    private static void door(Builder b, BlockPos at, Block door, Direction facing) {
        b.set(at.getX(), at.getY(), at.getZ(), door(door, facing, false));
        b.set(at.getX(), at.getY() + 1, at.getZ(), door(door, facing, true));
    }

    private static BlockState facing(Block block, Direction facing) {
        return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
    }

    // ================================================================ light positions

    /** One strip position: where, which face it sits on, and which way it runs. */
    private interface Spot {
        void at(int x, int y, int z, Direction facing, boolean across);
    }

    private static final Direction UP = Direction.UP, DOWN = Direction.DOWN;

    /** The ring round a pad's plinth, flush in the apron; open where the ramp comes down on the east. */
    private static void ring(PortSite.Stand s, Spot f) {
        int r = PortSite.PLINTH_HALF + 1;
        for (int d = -PortSite.PLINTH_HALF; d <= PortSite.PLINTH_HALF; d++) {
            f.at(s.x() + d, 0, s.z() - r, UP, true);
            f.at(s.x() + d, 0, s.z() + r, UP, true);
            f.at(s.x() - r, 0, s.z() + d, UP, false);
            if (Math.abs(d) > 1) f.at(s.x() + r, 0, s.z() + d, UP, false);
        }
    }

    /** Pad 2's second, wider ring, outside the white kerb: red whenever the launch is off. Open where the main line leaves. */
    private static void ringWide(Spot f) {
        PortSite.Stand s = PortSite.stand(2);
        int r = PortSite.PLINTH_HALF + 3;
        for (int d = -r + 2; d <= r - 2; d++) {
            f.at(s.x() + d, 0, s.z() - r, UP, true);
            f.at(s.x() + d, 0, s.z() + r, UP, true);
            f.at(s.x() - r, 0, s.z() + d, UP, false);
            if (Math.abs(d) > 1) f.at(s.x() + r, 0, s.z() + d, UP, false);
        }
    }

    /** The main line: two rails either side of z = 0 from pad 2's ramp to the lock's porch. */
    private static void mainLine(Spot f) {
        for (int x = 9; x <= 31; x++) {
            f.at(x, 0, -1, UP, true);
            f.at(x, 0, 1, UP, true);
        }
    }

    /** The spine along x = 12 joining the three pads, with a short link to pad 1's and pad 3's ramps. */
    private static void spine(Spot f) {
        for (int z = -32; z <= 32; z++) if (Math.abs(z) != 1) f.at(12, 0, z, UP, false);
        for (int x = 9; x <= 11; x++) {
            f.at(x, 0, -32, UP, true);
            f.at(x, 0, 32, UP, true);
        }
    }

    /** The stubs from the two overflow stands: three blocks toward the middle, then east along z = +-16 to the spine. */
    private static void stubs(Spot f) {
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 17; k <= 19; k++) f.at(-24, 0, s * k, UP, false);
            for (int x = -24; x <= 11; x++) f.at(x, 0, s * 16, UP, true);
        }
    }

    /** The launch mesa west of the pads: its deck (x range, half depth, the deck's own y) and the flame trench under the ship. */
    private static final int MESA_X0 = -58, MESA_X1 = -32, MESA_Z = 13, DECK_Y = 6;
    private static final int TRENCH_X0 = -44, TRENCH_X1 = -36, TRENCH_Z0 = -6, TABLE_Z1 = 6;
    /** The gantry on the mesa (drawn a little west of PortSite's mark, to clear the bigger ship): centre, half width, heights. */
    private static final int GX = -52, GZ = 0, GH = 4, GANTRY_Y0 = DECK_Y + 1, GANTRY_TOP = 48, BOOM_Y = 50;
    private static final int FLOOD_X = -33, FLOOD_Z = 11, FLOOD_H = DECK_Y + 12;
    /** The four light masts beside the spine: their x, their z, and the height of the head. */
    private static final int MAST_X = 14, MAST_H = 5;
    private static final int[] MAST_Z = {-24, -8, 8, 24};

    /** The ship's floods: the two masts on the mesa's east corners, a bank under each of the gantry's decks, the boom. */
    private static void floods(Spot f) {
        for (int s = -1; s <= 1; s += 2) {
            for (int dz = -1; dz <= 1; dz++)
                for (int y = FLOOD_H; y <= FLOOD_H + 1; y++) f.at(FLOOD_X - 1, y, s * FLOOD_Z + dz, Direction.WEST, false);
            f.at(FLOOD_X, FLOOD_H + 2, s * FLOOD_Z, UP, false);
        }
        for (int y = GANTRY_Y0 + 8; y <= GANTRY_TOP - 3; y += 8)
            for (int d = -3; d <= 3; d++) {
                f.at(GX + GH + 1, y - 1, GZ + d, DOWN, false);
                if ((d & 1) != 0) continue;
                f.at(GX + d, y - 1, GZ - GH - 1, DOWN, true);
                f.at(GX + d, y - 1, GZ + GH + 1, DOWN, true);
            }
        for (int x = GX + 6; x <= GX + 9; x++) f.at(x, BOOM_Y - 1, GZ, DOWN, true);
    }

    /** The lamps on the four masts beside the spine: the pads' own floods, off whenever the launch is. */
    private static void mastLamps(Spot f) {
        for (int z : MAST_Z) {
            f.at(MAST_X, MAST_H + 1, z, UP, false);
            f.at(MAST_X - 1, MAST_H, z, Direction.WEST, true);
            f.at(MAST_X + 1, MAST_H, z, Direction.EAST, true);
        }
    }

    /** The wing from outside: the porch round the outer door, and a bar on each wall under the eaves. */
    private static void wingOutside(Spot f) {
        for (int s = -1; s <= 1; s += 2) {
            f.at(32, 1, s, Direction.WEST, false);
            f.at(32, 2, s, Direction.WEST, false);
            for (int z = 3; z <= 5; z++) f.at(35, 3, s * z, Direction.WEST, true);
        }
        f.at(32, 2, 0, Direction.WEST, true);
        for (int x = 38; x <= 58; x++) {
            if (x <= 48 || x >= 52) f.at(x, 3, PortSite.WING_Z0 - 1, Direction.NORTH, true);
            if (x <= 42 || x >= 50) f.at(x, 3, PortSite.WING_Z1 + 1, Direction.SOUTH, true);
        }
        for (int z = -4; z <= 4; z++) f.at(PortSite.WING_X1 + 1, 3, z, Direction.EAST, true);
    }

    // ---------------------------------------------------------------- the habitat row

    /**
     * The habitat blocks: {x0, z0, x1, z1, first y, roof y, style}. The first is the storey over the arrivals
     * wing (it starts above the wing's roof and overhangs it), then the tower block, the colony-door block and
     * the block under the colony dome. Style 0 is white and orange, 1 dark framed, 2 rust footed.
     */
    private static final int[][] HAB = {
            {36, -8, 60, 8, 5, 12, 0},
            {70, -15, 98, -1, 0, 14, 0},
            {34, -44, 62, -26, 0, 13, 1},
            {66, -41, 90, -21, 0, 10, 2},
    };
    /** The heights of each block's rows of windows. */
    private static final int[][] HAB_ROWS = {{8}, {7, 12}, {8, 9}, {7}};
    private static final int BAY_H = 4;
    /** The tower block's entrance: a low annex out on the street. The middle of its front, the front's z, its half width. */
    private static final int ANNEX_X = 78, ANNEX_Z = 3, ANNEX_HALF = 4;
    /** Door bays in south faces: {x of the middle, z of the face, half width of the opening, 1 for a door on a sill}. */
    private static final int[][] BAYS = {{ANNEX_X, ANNEX_Z, 1, 1}, {90, -1, 2, 0}, {57, -26, 2, 0}, {72, -21, 1, 1}, {82, -21, 2, 0}};
    /** The enclosed bridge from the wing's upper storey to the tower block. */
    private static final int BRIDGE_X0 = 61, BRIDGE_X1 = 69, BRIDGE_Z0 = -3, BRIDGE_Z1 = -1, BRIDGE_Y0 = 6, BRIDGE_Y1 = 9;
    /** The glass domes on roofs (the colony's own is PortSite's): {x, z, radius, y of the foot}. */
    private static final int[][] DOMES = {{48, 0, 6, 13}, {48, -35, 8, 14}};
    /** The comms tower stands on the tower block's roof: its decks {y, half width}, and where the light is. */
    private static final int[][] TOWER_DECKS = {{31, 4}, {41, 3}, {49, 2}};
    private static final int TOWER_BEACON = 54, DISH_Y = 24;

    /** 0 outside a block (or in a cut corner), 1 in its wall, 2 inside. */
    private static int habKind(int[] h, int x, int z) {
        if (x < h[0] || x > h[2] || z < h[1] || z > h[3]) return 0;
        int cx = Math.min(x - h[0], h[2] - x), cz = Math.min(z - h[1], h[3] - z);
        if (cx + cz < 2) return 0;
        return cx == 0 || cz == 0 || cx + cz == 2 ? 1 : 2;
    }

    private interface Cell {
        void at(int x, int y, int z);
    }

    /** A window: its glass in the wall, and the cell behind it (where its lamp is). */
    private interface Win {
        void at(int x, int y, int z, int ix, int iz);
    }

    private static boolean bridged(int x, int y, int z) {
        return x >= BRIDGE_X0 - 1 && x <= BRIDGE_X1 + 1 && z >= BRIDGE_Z0 && z <= BRIDGE_Z1 && y >= BRIDGE_Y0 && y <= BRIDGE_Y1;
    }

    /** Every window of every block (slits three or four wide, clear of the corners), and the light bars over the doors. */
    private static void windows(Win f) {
        for (int i = 0; i < HAB.length; i++) {
            int[] h = HAB[i];
            int mod = h[6] == 1 ? 7 : 6;
            for (int y : HAB_ROWS[i]) {
                for (int x = h[0] + 3; x <= h[2] - 3; x++) {
                    int k = Math.floorMod(x, mod);
                    if (k < 2 || k > mod - 2) continue;
                    f.at(x, y, h[1], x, h[1] + 1);
                    f.at(x, y, h[3], x, h[3] - 1);
                }
                for (int z = h[1] + 3; z <= h[3] - 3; z++) {
                    int k = Math.floorMod(z, mod);
                    if (k < 2 || k > mod - 2) continue;
                    if (!bridged(h[0], y, z)) f.at(h[0], y, z, h[0] + 1, z);
                    if (!bridged(h[2], y, z)) f.at(h[2], y, z, h[2] - 1, z);
                }
            }
        }
        // The light bars: a run of the same glass over every door bay and over the colony door.
        for (int[] bay : BAYS)
            for (int dx = -bay[2] - 1; dx <= bay[2] + 1; dx++) f.at(bay[0] + dx, BAY_H + 1, bay[1], bay[0] + dx, bay[1] - 1);
        int door = PortSite.COLONY_DOOR.getX(), front = PortSite.COLONY_DOOR.getZ();
        for (int dx = -3; dx <= 3; dx++) f.at(door + dx, 6, front, door + dx, front - 1);
    }

    private static boolean ball(int dx, int y, int dz, int r) {
        return y >= 0 && dx * dx + y * y + dz * dz <= r * r + r;
    }

    /**
     * The lamps just inside a faceted dome's amber panes: every row under its dark ring, all the way
     * round, so the glass glows from behind. (They stand where the hedge was; the state swaps them for dark plate.)
     */
    private static void domeBand(int cx, int cz, int r, int base, Cell f) {
        int ring = (r + 1) / 2;
        for (int y = 1; y < ring; y++)
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (ball(dx, y, dz, r) && !(ball(dx - 1, y, dz, r) && ball(dx + 1, y, dz, r) && ball(dx, y, dz - 1, r) && ball(dx, y, dz + 1, r)))
                        f.at(cx + dx, base + y, cz + dz);
    }

    private static void domeBands(Cell f) {
        for (int[] d : DOMES) domeBand(d[0], d[1], d[2], d[3], f);
        domeBand(PortSite.COLONY_X, PortSite.COLONY_Z, PortSite.COLONY_R, COLONY_BASE, f);
    }

    /** The amber strips: under every block's eaves, in and over every door bay, over the colony door, under the bridge. */
    private static void eaves(Spot f) {
        for (int[] h : HAB) {
            int y = h[5] - 1;
            for (int x = h[0] + 2; x <= h[2] - 2; x++) {
                f.at(x, y, h[1] - 1, Direction.NORTH, true);
                f.at(x, y, h[3] + 1, Direction.SOUTH, true);
            }
            for (int z = h[1] + 2; z <= h[3] - 2; z++) {
                f.at(h[0] - 1, y, z, Direction.WEST, true);
                f.at(h[2] + 1, y, z, Direction.EAST, true);
            }
        }
        for (int[] bay : BAYS) {
            int hw = bay[2];
            for (int dx = -hw - 1; dx <= hw + 1; dx++) {
                if (Math.abs(dx) <= hw) f.at(bay[0] + dx, BAY_H - 1, bay[1], DOWN, true);
            }
            if (bay[3] == 1)
                for (int y = 1; y < BAY_H; y++) {
                    f.at(bay[0] - hw - 1, y, bay[1] + 1, Direction.SOUTH, false);
                    f.at(bay[0] + hw + 1, y, bay[1] + 1, Direction.SOUTH, false);
                }
        }
        int door = PortSite.COLONY_DOOR.getX(), front = PortSite.COLONY_DOOR.getZ();
        for (int dx = -2; dx <= 2; dx++) f.at(door + dx, 4, front + 1, Direction.SOUTH, true);
        for (int y = 1; y <= 4; y++) {
            f.at(door - 3, y, front + 1, Direction.SOUTH, false);
            f.at(door + 3, y, front + 1, Direction.SOUTH, false);
        }
        for (int x = BRIDGE_X0 + 1; x < BRIDGE_X1; x++) if (x != 65) f.at(x, BRIDGE_Y0 - 1, -2, DOWN, true);
        for (int s = -1; s <= 1; s += 2) {                                               // round the annex, under its lip
            for (int z = ANNEX_Z - 2; z < ANNEX_Z; z++) f.at(ANNEX_X + s * (ANNEX_HALF + 1), BAY_H, z, s < 0 ? Direction.WEST : Direction.EAST, true);
            f.at(ANNEX_X + s * (ANNEX_HALF - 1), BAY_H, ANNEX_Z + 1, Direction.SOUTH, true);
        }
    }

    /**
     * The tower's working lights: an unbroken line round each deck's edge, a second under its walkway (what
     * lights the lattice from below), and a few points on the antenna panels out on their outriggers.
     */
    private static void towerLights(Spot f) {
        int tx = PortSite.TOWER_X, tz = PortSite.TOWER_Z;
        for (int[] d : TOWER_DECKS) {
            int r = d[1] + 2;
            for (int i = -r + 1; i <= r - 1; i++) {
                f.at(tx + i, d[0], tz - r, Direction.NORTH, true);
                f.at(tx + i, d[0], tz + r, Direction.SOUTH, true);
                f.at(tx - r, d[0], tz + i, Direction.WEST, true);
                f.at(tx + r, d[0], tz + i, Direction.EAST, true);
            }
            if (d == TOWER_DECKS[TOWER_DECKS.length - 1]) continue;      // the lantern's glass is there
            for (int i = -r + 1; i <= r - 1; i++) {
                f.at(tx + i, d[0] - 1, tz - r + 1, DOWN, true);
                f.at(tx + i, d[0] - 1, tz + r - 1, DOWN, true);
                if (Math.abs(i) == r - 1) continue;
                f.at(tx - r + 1, d[0] - 1, tz + i, DOWN, false);
                f.at(tx + r - 1, d[0] - 1, tz + i, DOWN, false);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            Direction ns = s < 0 ? Direction.NORTH : Direction.SOUTH, ew = s < 0 ? Direction.WEST : Direction.EAST;
            f.at(tx, 39, tz + 6 * s, UP, true);                    // the panels north and south of the middle stage
            f.at(tx, 36, tz + 7 * s, ns, true);
            f.at(tx, 33, tz + 6 * s, DOWN, true);
            f.at(tx + 5 * s, 48, tz, UP, false);                   // and the two higher up, east and west
            f.at(tx + 6 * s, 45, tz, ew, true);
            f.at(tx + 5 * s, 42, tz, DOWN, false);
        }
    }

    /** The lantern under the tower's top deck: a ring of lamps in the lattice's last course, behind a ring of amber glass. */
    private static void towerLantern(Cell f) {
        int tx = PortSite.TOWER_X, tz = PortSite.TOWER_Z;
        int[] d = TOWER_DECKS[TOWER_DECKS.length - 1];
        for (int dx = -d[1]; dx <= d[1]; dx++)
            for (int dz = -d[1]; dz <= d[1]; dz++)
                if (Math.max(Math.abs(dx), Math.abs(dz)) == d[1]) f.at(tx + dx, d[0] - 1, tz + dz);
    }

    /** The lamp cluster at the mast's top, round the beacon's base: amber while anybody is here, red once they have gone. */
    private static void towerTop(Spot f) {
        int tx = PortSite.TOWER_X, tz = PortSite.TOWER_Z;
        for (int y = TOWER_BEACON - 3; y <= TOWER_BEACON - 1; y++)
            for (int i = -1; i <= 1; i++) {
                f.at(tx + i, y, tz - 2, Direction.NORTH, y != TOWER_BEACON - 2);
                f.at(tx + i, y, tz + 2, Direction.SOUTH, y != TOWER_BEACON - 2);
                f.at(tx - 2, y, tz + i, Direction.WEST, y != TOWER_BEACON - 2);
                f.at(tx + 2, y, tz + i, Direction.EAST, y != TOWER_BEACON - 2);
            }
    }

    /** Lamps on the inside of a dome's four ribs, at two heights above its floor. */
    private static void domeLamps(int cx, int cz, int r, int base, int y0, int y1, Spot f) {
        for (int y = y0; y <= y1; y += y1 - y0) {
            int k = 0;
            while ((k + 1) * (k + 1) + y * y <= r * r + r) k++;   // the last cell of air along the rib
            f.at(cx, base + y, cz - k, Direction.SOUTH, true);
            f.at(cx, base + y, cz + k, Direction.NORTH, true);
            f.at(cx - k, base + y, cz, Direction.EAST, true);
            f.at(cx + k, base + y, cz, Direction.WEST, true);
        }
    }

    /** Every dome's warm strips: they glow from inside while anybody is here. Well above the garden's soil. */
    private static void domeGlow(Spot f) {
        domeLamps(PortSite.GARDEN_X, PortSite.GARDEN_Z, PortSite.GARDEN_R, 0, 3, 4, f);
        domeLamps(PortSite.COLONY_X, PortSite.COLONY_Z, PortSite.COLONY_R, COLONY_BASE, 4, 6, f);
        for (int[] d : DOMES) domeLamps(d[0], d[1], d[2], d[3], 3, d[2] - 2, f);
    }

    /** Whether a cell of a roof dome's floor (an offset from its centre) is one of its lamps. */
    private static boolean floorLamp(int dx, int dz, int r, boolean centre) {
        int ax = Math.abs(dx), az = Math.abs(dz), k = r - 2, q = (int) Math.round(k * 0.7);
        return ax == k && az == 0 || ax == 0 && az == k || ax == q && az == q || centre && ax == 0 && az == 0;
    }

    /** The lamps set in the floors of the roof domes and standing in their middles (what makes the glass glow), and the bridge's. */
    private static void domeFloor(Cell f) {
        for (int[] d : DOMES) {
            for (int dx = -d[2]; dx <= d[2]; dx++)
                for (int dz = -d[2]; dz <= d[2]; dz++)
                    if (floorLamp(dx, dz, d[2], true)) f.at(d[0] + dx, d[3] - 1, d[1] + dz);
            for (int y = 0; y <= d[2] - 3; y++) f.at(d[0], d[3] + y, d[1]);                        // a pillar of light in the middle
        }
        for (int x = BRIDGE_X0; x <= BRIDGE_X1; x += 2) f.at(x, BRIDGE_Y1 - 1, -2);               // and the bridge's own lamps
        for (int dx = -PortSite.COLONY_R; dx <= PortSite.COLONY_R; dx++)
            for (int dz = -PortSite.COLONY_R; dz <= PortSite.COLONY_R; dz++)
                if (floorLamp(dx, dz, PortSite.COLONY_R, false)) f.at(PortSite.COLONY_X + dx, COLONY_BASE - 1, PortSite.COLONY_Z + dz);
    }

    /** Where the lot's marker lamps stand along each edge of its frame (blocks from the edge's start): mirrored, a pair at the middle. */
    private static final int[] LOT_MARKS = {3, 9, 15, 16, 22, 28};

    /** The marker lamps on the lot's frame, just outside its line: every column that holds one. */
    private static void lotMarks(Cell f) {
        for (int k : LOT_MARKS) {
            f.at(PortSite.LOT_X0 + k, 0, PortSite.LOT_Z0 - 1);
            f.at(PortSite.LOT_X0 + k, 0, PortSite.LOT_Z1 + 1);
            f.at(PortSite.LOT_X0 - 1, 0, PortSite.LOT_Z0 + k);
            f.at(PortSite.LOT_X1 + 1, 0, PortSite.LOT_Z0 + k);
        }
    }

    /** A small lamp on each of the build lot's corner posts. */
    private static void lotLamps(Spot f) {
        for (int x = PortSite.LOT_X0 - 1; x <= PortSite.LOT_X1 + 1; x += PortSite.LOT_X1 - PortSite.LOT_X0 + 2)
            for (int z = PortSite.LOT_Z0 - 1; z <= PortSite.LOT_Z1 + 1; z += PortSite.LOT_Z1 - PortSite.LOT_Z0 + 2)
                f.at(x, LOT_POST + 1, z, UP, false);
    }

    private static final int LOT_POST = 2;

    /** The player's side, indoors: the room's ceiling, the lock, the connector and the garden's lamp. */
    private static void room(Spot f) {
        for (int x = 39; x <= 47; x += 2) {
            f.at(x, 3, -2, DOWN, true);
            f.at(x, 3, 2, DOWN, true);
        }
        f.at(34, 2, 0, DOWN, true);
        f.at(35, 2, 0, DOWN, true);
        f.at(PortSite.INTERCOM.getX(), 3, PortSite.INTERCOM.getZ(), DOWN, false);
        f.at(PortSite.MANIFEST.getX(), 3, PortSite.MANIFEST.getZ(), DOWN, true);
        f.at(46, 2, 8, DOWN, false);
        f.at(PortSite.GARDEN_X, PortSite.GARDEN_R, PortSite.GARDEN_Z, DOWN, false);
    }

    /** The two strips that never go out: over the board and over the hatch. */
    private static void roomKept(Spot f) {
        f.at(PortSite.BOARD.getX(), 3, PortSite.BOARD.getZ(), DOWN, true);
        f.at(PortSite.HATCH.getX(), 3, PortSite.HATCH.getZ(), DOWN, false);
    }

    private static void noorRoom(Spot f) {
        for (int x = 53; x <= 57; x += 2) {
            f.at(x, 3, -2, DOWN, true);
            f.at(x, 3, 2, DOWN, true);
        }
    }

    /** {x0, z0, x1, z1} of the colony dome's low buildings, as offsets from its centre. */
    private static final int[][] COLONY_HOUSES = {{4, -4, 5, -2}, {-5, 2, -4, 4}, {-2, 4, 0, 5}, {0, -5, 2, -4}};

    /** The colony dome's first lights: a ring in the floor just inside the glass, and a strip on each roof. */
    private static void colonyLamps(Spot f) {
        for (int dx = -8; dx <= 8; dx++)
            for (int dz = -8; dz <= 8; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 >= 45 && d2 <= 56) f.at(PortSite.COLONY_X + dx, COLONY_BASE, PortSite.COLONY_Z + dz, UP, Math.abs(dz) >= Math.abs(dx));
            }
        for (int[] h : COLONY_HOUSES) {
            boolean alongX = h[2] - h[0] > h[3] - h[1];
            int mx = (h[0] + h[2]) / 2, mz = (h[1] + h[3]) / 2;
            for (int k = 0; k <= 1; k++)
                f.at(PortSite.COLONY_X + (alongX ? mx : h[0] + k), COLONY_BASE + 2, PortSite.COLONY_Z + (alongX ? h[1] + k : mz), UP, !alongX);
        }
    }

    /** The colony dome stands on the roof of its habitat block: the y of its foot. */
    private static final int COLONY_BASE = HAB[3][5] + 1;

    /** Ledger stage 1: the colony dome's second, inner ring. */
    private static void colonyRing2(Spot f) {
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 >= 8 && d2 <= 12) f.at(PortSite.COLONY_X + dx, COLONY_BASE, PortSite.COLONY_Z + dz, UP, Math.abs(dz) >= Math.abs(dx));
            }
    }

    // ================================================================ the ship

    /** The ship stands on the mesa's launch table: the y of its engine bells, and how many blocks tall it is above that. */
    private static final int SHIP_Y = DECK_Y + 1, SHIP_H = 49;

    /**
     * The lifeboat's block at an offset from the ship stand ({@code rel} is the height above the launch
     * table), or null where the ship has nothing. The shape doesn't depend on the flags, so the same cells
     * are cleared when the ship is gone. A nine-wide round hull, four strap-on boosters on the diagonals,
     * a narrower upper stage and a long nose.
     */
    private static BlockState ship(int dx, int rel, int dz, boolean lit, boolean named) {
        int ax = Math.abs(dx), az = Math.abs(dz), m = Math.max(ax, az), n = Math.min(ax, az), d2 = dx * dx + dz * dz;
        if (rel < 0 || rel > SHIP_H || m > 5) return null;
        if (ax >= 3 && az >= 3 && rel <= 20) {                                // a booster: three across, its far corner cut
            int bx = ax - 4, bz = az - 4, bd = bx * bx + bz * bz;
            if (rel <= 1) {
                if (bd <= 1) return P.DARK;
            } else if (rel <= 16) {
                if (bx != 1 || bz != 1) return rel <= 4 ? P.DARK : rel >= 15 ? P.ORANGE : P.WHITE;
            } else if (rel <= 18) {
                if (bd <= 1) return P.WHITE;
            } else if (bd == 0) return rel == 20 ? P.DARK : P.WHITE;
        }
        if (n == 0 && (m == 5 && (rel == 20 || rel == 21 || rel == 26 || rel == 27) || m == 4 && (rel == 38 || rel == 39))) {
            Direction out = dx > 0 ? Direction.EAST : dx < 0 ? Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
            return strip(lit ? LIT : DARK_LOOK, false, out, false);          // ports: a slit of light on each side
        }
        if (rel <= 1) return d2 <= 5 ? P.DARK : null;                         // the engine bells
        if (rel == 2) return d2 <= 10 ? P.DARK : null;
        if (rel <= 30) {                                                      // the hull
            if (d2 > 20) return null;
            if (rel <= 5 || rel == 30) return P.DARK;                         // dark belly, dark ring under the upper stage
            if (rel == 12 || rel == 13) return P.ORANGE;                      // the band
            boolean skin = (ax + 1) * (ax + 1) + az * az > 20 || ax * ax + (az + 1) * (az + 1) > 20;
            if (named && skin && (rel == 28 || rel == 27 && ((dx + dz) & 1) == 0)) return P.ORANGE;   // the repainted name
            return P.WHITE;
        }
        if (rel <= 33) return d2 <= 13 ? P.WHITE : null;
        if (rel <= 39) return d2 <= 10 ? (rel == 35 ? P.ORANGE : P.WHITE) : null;
        if (rel <= 42) return d2 <= 5 ? P.WHITE : null;
        if (rel <= 45) return d2 <= 2 ? P.WHITE : null;
        if (rel <= 47) return d2 <= 1 ? P.WHITE : null;
        return d2 == 0 ? (rel == SHIP_H ? P.DARK : P.WHITE) : null;
    }

    /** Loading crates: {x, y, z, kind (0 grimy, 1 dark, 2 supply case), last state they stand in}. */
    private static final int[][] CRATES = {
            {-33, DECK_Y + 1, 3, 1, 1}, {-33, DECK_Y + 1, 4, 0, 1}, {-33, DECK_Y + 1, -3, 0, 1},
            {-33, DECK_Y + 2, 4, 0, 0}, {-34, DECK_Y + 1, 4, 1, 0}, {-33, DECK_Y + 1, -4, 1, 0}, {-33, DECK_Y + 2, -3, 2, 0}, {-34, DECK_Y + 1, -3, 0, 0},
            {-34, DECK_Y + 1, 5, 2, 0},
            {16, 0, 4, 0, 0}, {17, 0, 4, 1, 0}, {16, 1, 4, 2, 0}, {22, 0, -4, 1, 0}, {23, 0, -4, 0, 0}, {23, 1, -4, 2, 0},
            {26, 0, 4, 0, 0}, {26, 0, 5, 1, 0},
    };

    // ================================================================ the changing parts

    /** Draws every state-dependent block for the state number: lights, ship, crates and the ledger's additions. */
    private static void drawState(Builder b, int number) {
        int state = PortSite.stateOf(number), stage = PortSite.stageOf(number);
        boolean prep = state == PortSite.PREP, launched = state == PortSite.LAUNCHED;
        int prepOnly = prep ? LIT : DARK_LOOK;            // all lit / off
        int wing = launched ? DARK_LOOK : LIT;            // on while anybody is here
        int line = launched ? RED : LIT;                  // the line to the lock: always findable, dim red once they've gone
        int pad2 = prep ? LIT : RED;                      // pad 2's ring: red whenever the launch is off

        for (PortSite.Stand s : PortSite.STANDS)
            if (s.pad()) lights(b, f -> ring(s, f), s.id() == 2 ? pad2 : prepOnly);
        lights(b, LifeboatField::mainLine, line);
        lights(b, LifeboatField::spine, prepOnly);
        lights(b, LifeboatField::stubs, prepOnly);
        int alarm = prep || launched ? DARK_LOOK : RED;   // the hold: red, and only while somebody is here to hold
        lights(b, LifeboatField::ringWide, alarm);
        holdKerb(b, alarm == RED);
        lights(b, LifeboatField::floods, prep ? LIT : alarm);   // dark once they have gone: only the floor markers stay
        lights(b, LifeboatField::mastLamps, prepOnly);          // no white light on the pads while the launch is held
        amber(b, LifeboatField::wingOutside, wing);
        amber(b, LifeboatField::eaves, wing);
        amber(b, LifeboatField::domeGlow, wing);
        amber(b, LifeboatField::towerLights, wing);
        amber(b, LifeboatField::towerTop, launched ? RED : LIT);                       // the one light left on the tower
        BlockState lamp = wing == LIT ? P.LAMP : P.DARK;                              // lit windows, and the domes' floor lamps
        windows((x, y, z, ix, iz) -> b.set(ix, y, iz, lamp));
        domeFloor((x, y, z) -> b.set(x, y, z, lamp));
        domeBands((x, y, z) -> b.set(x, y, z, lamp));
        towerLantern((x, y, z) -> b.set(x, y, z, lamp));
        for (int dz = -1; dz <= 1; dz++)                                              // over the locker, on the trench wall under the launch table
            b.set(PortSite.LOCKER.getX() + 1, PortSite.LOCKER.getY() + 2, PortSite.LOCKER.getZ() + dz, strip(wing, false, Direction.EAST, true));
        amber(b, LifeboatField::lotLamps, wing);
        // The lot's markers: amber glass standing on the frame, a lamp in the frame under each (hazard plate again once they have gone).
        lotMarks((x, y, z) -> b.set(x, PortSite.FLOOR_Y, z, wing == LIT ? P.LAMP : P.DARK));
        lights(b, LifeboatField::room, wing);
        b.set(43, PortSite.ROOM_Y1, 0, strip(wing, true, DOWN, false));               // the room's one warm lamp
        lights(b, LifeboatField::roomKept, LIT);
        lights(b, LifeboatField::noorRoom, wing);
        lights(b, LifeboatField::colonyLamps, wing);
        lights(b, LifeboatField::colonyRing2, stage >= 1 ? wing : DARK_LOOK);          // ledger 1

        shipAndStand(b, state, stage >= 4);                                           // ledger 4: the name band
        for (int[] c : CRATES)
            b.set(c[0], c[1], c[2], state > c[4] ? P.AIR : c[3] == 0 ? P.GRIMY : c[3] == 1 ? P.DARK : P.CASE);

        // Ledger 2: lamp posts on pad 3's corners.
        PortSite.Stand p3 = PortSite.stand(3);
        for (int sx = -1; sx <= 1; sx += 2)
            for (int sz = -1; sz <= 1; sz += 2) {
                int x = p3.x() + 6 * sx, z = p3.z() + 6 * sz;
                if (!b.columnInChunk(x, z)) continue;
                b.set(x, 1, z, stage >= 2 ? P.BARS : P.AIR);
                b.set(x, 2, z, stage >= 2 ? P.BARS : P.AIR);
                b.set(x, 3, z, stage >= 2 ? strip(wing, false, UP, false) : P.AIR);
            }

        // Ledger 3: a dish off the west face of the tower's lowest stage.
        int dishX = PortSite.TOWER_X - 6, dishY = DISH_Y;
        for (int dz = -2; dz <= 2; dz++) {
            if (!b.columnInChunk(dishX, PortSite.TOWER_Z + dz)) continue;
            for (int dy = -2; dy <= 2; dy++) {
                if (Math.abs(dz) + Math.abs(dy) > 3) continue;
                b.set(dishX, dishY + dy, PortSite.TOWER_Z + dz, stage < 3 ? P.AIR : dz == 0 && dy == 0 ? P.DARK : P.WHITE);
            }
        }
        b.set(dishX - 1, dishY, PortSite.TOWER_Z, stage >= 3 ? P.BARS : P.AIR);
        b.set(dishX + 1, dishY, PortSite.TOWER_Z, stage >= 3 ? P.BARS : P.AIR);          // its arm back to the mast

        // Ledger 5: the plaque's alcove in the colony-door block's front, east of the colony door.
        int doorZ = PortSite.COLONY_DOOR.getZ();
        for (int x = PLAQUE_X - 1; x <= PLAQUE_X + 1; x++) {
            if (!b.columnInChunk(x, doorZ)) continue;
            if (stage >= 5) {
                b.set(x, 0, doorZ, x == PLAQUE_X ? P.DARK : P.AIR);
                b.set(x, 1, doorZ, x == PLAQUE_X ? P.DARK_SLAB : P.AIR);
                b.set(x, 2, doorZ, strip(wing, true, DOWN, true));
            } else {
                b.set(x, 0, doorZ, P.DARK);
                b.set(x, 1, doorZ, P.WHITE);
                b.set(x, 2, doorZ, P.WHITE);
            }
        }
    }

    private static final int PLAQUE_X = 52;

    private static void lights(Builder b, java.util.function.Consumer<Spot> group, int look) {
        group.accept((x, y, z, facing, across) -> b.set(x, y, z, strip(look, x > PortSite.GLASS_X, facing, across)));
    }

    /** The same, but always the amber strip: the eaves and the lamps that give the port its warm glow. */
    private static void amber(Builder b, java.util.function.Consumer<Spot> group, int look) {
        group.accept((x, y, z, facing, across) -> b.set(x, y, z, strip(look, false, facing, across)));
    }

    /**
     * Pad 2's kerb and the beds of its two rings: plate, or (while the launch is held) red glass over a
     * lamp under the kerb, so the hold reads as a broad red square from a lander coming down. The way
     * out along the main line is left as it is.
     */
    private static void holdKerb(Builder b, boolean held) {
        PortSite.Stand s = PortSite.stand(2);
        int kerb = PortSite.PLINTH_HALF + 2;
        if (!touches(b, s.x() - kerb - 1, s.z() - kerb - 1, s.x() + kerb + 1, s.z() + kerb + 1)) return;
        BlockState glass = Blocks.RED_STAINED_GLASS.defaultBlockState(), lamp = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
        for (int dx = -kerb - 1; dx <= kerb + 1; dx++)
            for (int dz = -kerb - 1; dz <= kerb + 1; dz++) {
                int m = Math.max(Math.abs(dx), Math.abs(dz)), n = Math.min(Math.abs(dx), Math.abs(dz));
                if (m < kerb - 1 || dx == m && Math.abs(dz) <= 1 && (m != kerb || dz != 0)) continue;
                if (m != kerb && n > m - (m < kerb ? 1 : 2)) continue;       // the rings stop short of their corners
                b.set(s.x() + dx, PortSite.FLOOR_Y, s.z() + dz, held ? glass : m == kerb ? P.WHITE : P.DARK);
                b.set(s.x() + dx, PortSite.FLOOR_Y - 1, s.z() + dz, !held ? P.STONE : m == kerb ? lamp : P.WHITE);
            }
    }

    /** The ship on its launch table (or the air where it stood), and the table's plate: scorched once it has gone. */
    private static void shipAndStand(Builder b, int state, boolean named) {
        if (!touches(b, GX + GH + 2, PortSite.SHIP_Z - 6, PortSite.SHIP_X + 6, PortSite.SHIP_Z + 6)) return;
        boolean gone = state == PortSite.LAUNCHED, lit = state == PortSite.PREP;
        for (int dx = -6; dx <= 6; dx++)
            for (int dz = -6; dz <= 6; dz++) {
                int x = PortSite.SHIP_X + dx, z = PortSite.SHIP_Z + dz;
                if (!b.columnInChunk(x, z)) continue;
                int m = Math.max(Math.abs(dx), Math.abs(dz));
                boolean burnt = gone && (m <= 4 || ((dx * 31 + dz * 17) & 3) != 0);
                if (m > 2) b.set(x, DECK_Y, z, burnt ? P.SCORCHED : P.DARK);                     // the table, round its exhaust hole
                if (m > 5) continue;
                for (int rel = 0; rel <= SHIP_H; rel++) {
                    BlockState s = ship(dx, rel, dz, lit, named);
                    if (s != null) b.set(x, SHIP_Y + rel, z, gone ? P.AIR : s);
                }
            }
        // The gantry's arms: two open decks swung out to the hull and the crew's glazed walkway near the top. Gone with the ship.
        int ax = GX + GH + 2;
        BlockState deck = gone ? P.AIR : P.DARK, rail = gone ? P.AIR : P.BARS;
        for (int dz = -1; dz <= 1; dz++) {
            int z = PortSite.SHIP_Z + dz;
            for (int y = ARM_LOW; y <= ARM_HIGH; y += ARM_HIGH - ARM_LOW)
                for (int x = ax; x <= PortSite.SHIP_X - 5; x++) {
                    b.set(x, y, z, deck);
                    if (dz != 0) b.set(x, y + 1, z, rail);
                }
            for (int x = ax; x <= PortSite.SHIP_X - 4; x++) {
                b.set(x, ARM_CREW, z, gone ? P.AIR : x == PortSite.SHIP_X - 4 ? P.ORANGE : P.DARK);
                b.set(x, ARM_CREW + 3, z, gone ? P.AIR : P.WHITE_SLAB);
                if (dz == 0) continue;
                b.set(x, ARM_CREW + 1, z, gone ? P.AIR : P.GLASS);
                b.set(x, ARM_CREW + 2, z, gone ? P.AIR : P.GLASS);
            }
        }
    }

    private static final int ARM_LOW = DECK_Y + 9, ARM_HIGH = DECK_Y + 25, ARM_CREW = DECK_Y + 33;

    // ================================================================ the port

    /** Build variant for the one redraw after generation: the apron and everything on it, not the skirt. */
    public static final int TIDY = 1;

    public static final class Field implements Design {
        private static final int SKIRT = 8;

        @Override
        public void build(Builder b) {
            ground(b);
            pads(b);
            mesa(b);
            gantry(b);
            tanks(b);
            wing(b);
            garden(b);
            habitats(b);
            colonyDome(b);
            tower(b);
            drifts(b);
            dressing(b);
            // The strips lie flush in the apron: a dark bed under every floor line and ring.
            Spot bed = (x, y, z, facing, across) -> b.set(x, PortSite.FLOOR_Y, z, P.DARK);
            for (PortSite.Stand s : PortSite.STANDS) if (s.pad()) ring(s, bed);
            ringWide(bed);
            mainLine(bed);
            spine(bed);
            stubs(bed);
            drawState(b, PortSite.stateNumber(PortSite.PREP, 0));
        }

        // ------------------------------------------------------------ 1. ground

        private static void ground(Builder b) {
            for (int x = PortSite.APRON_X0 - SKIRT; x <= PortSite.APRON_X1 + SKIRT; x++)
                for (int z = PortSite.APRON_Z0 - SKIRT; z <= PortSite.APRON_Z1 + SKIRT; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    // The lot is the player's, and so is what grows in the garden: a tidy pass never touches either.
                    if (b.variant == TIDY && (PortSite.inLot(x, z) || PortSite.inGarden(x, PortSite.FLOOR_Y, z))) continue;
                    int g = b.ground(x, z);
                    if (PortSite.inApron(x, z)) {
                        b.clearAbove(x, 0, z, PortSite.BOUNDS_Y1);
                        b.set(x, PortSite.FLOOR_Y, z, floor(b, x, z));
                        b.set(x, PortSite.FLOOR_Y - 1, z, P.STONE);
                        b.foundation(x, PortSite.FLOOR_Y - 1, z, P.STONE);
                        // Out on the open dust: a heap of broken regolith, or a low dune.
                        int heap = heap(b, x, z);
                        for (int y = 0; y < Math.abs(heap); y++) b.set(x, y, z, heap < 0 ? P.SAND : rock(b, x, y, z));
                        continue;
                    }
                    if (b.variant == TIDY) continue;   // the skirt was shaped from the untouched land: leave it
                    // The skirt: the land eased to the apron's level over eight blocks, under Mars sand.
                    int d = Math.max(Math.max(PortSite.APRON_X0 - x, x - PortSite.APRON_X1), Math.max(PortSite.APRON_Z0 - z, z - PortSite.APRON_Z1));
                    int top = (int) Math.round(PortSite.FLOOR_Y + (g - 1 - PortSite.FLOOR_Y) * (d / (SKIRT + 1.0)));
                    top = Math.max(PortSite.BOUNDS_Y0 + 1, Math.min(PortSite.BOUNDS_Y1 - 2, top));
                    for (int y = top + 1; y <= PortSite.BOUNDS_Y1; y++) b.set(x, y, z, P.AIR);
                    b.set(x, top - 1, z, P.STONE);
                    b.foundation(x, top - 1, z, P.STONE);
                    b.set(x, top, z, P.SAND);
                }
        }

        /** The port stands on dust. Plate is laid only where it is used: hardstands, lanes, the street, aprons round buildings. */
        private static BlockState floor(Builder b, int x, int z) {
            if (PortSite.inLot(x, z)) return lotFloor(b, x, z);
            // The build lot's frame: hazard dashes against its edge, a white line outside them.
            int lot = Math.max(Math.max(PortSite.LOT_X0 - x, x - PortSite.LOT_X1), Math.max(PortSite.LOT_Z0 - z, z - PortSite.LOT_Z1));
            if (lot == 1) return ((x + z) & 2) == 0 ? P.ORANGE : P.DARK;
            if (lot == 2) return P.WHITE;
            double ragged = smooth(b, x, z, 4, 4, 35);
            if (plateDist(x, z) <= (ragged > 0.62 ? 1 : ragged < 0.3 ? -1 : 0)) {
                // A dark seam every eight blocks, for the scale of the panels.
                return Math.floorMod(x - 4, 8) == 0 || Math.floorMod(z - 4, 8) == 0 ? P.DARK : P.FLOOR;
            }
            return b.chance(x, -1, z, 36, 0.05) ? rock(b, x, -1, z) : P.SAND;
        }

        /**
         * The build lot's floor (floor level only: everything above it is the player's). Brick, a plate
         * cross through its middle, dashed survey lines at the quarters with a pin where they meet, a
         * white angle in each corner, and dust blown in over the south and east edges.
         */
        private static BlockState lotFloor(Builder b, int x, int z) {
            int w = PortSite.LOT_X1 - PortSite.LOT_X0, lx = x - PortSite.LOT_X0, lz = z - PortSite.LOT_Z0;
            int cx = Math.min(lx, w - lx), cz = Math.min(lz, w - lz), q = w / 4;
            // The corner marks and the survey pins are never buried.
            if (cx == 1 && cz == 1) return P.ORANGE;
            if (cx == 1 && cz <= 4 && cz >= 1 || cz == 1 && cx <= 4 && cx >= 1) return P.WHITE;
            if (cx == q && cz == q) return P.ORANGE;
            if (cx == q && Math.abs(cz - q) == 1 || cz == q && Math.abs(cx - q) == 1) return P.WHITE;
            // Dust: tongues in from the south and the east, thinning to a scatter.
            double south = (w - lz) - (0.5 + smooth(b, x, 0, 5, 1, 51) * 11), east = (w - lx) - (0.5 + smooth(b, z, 0, 5, 1, 52) * 8);
            double dust = Math.min(south, east);
            boolean cross = cx == w / 2 || cz == w / 2;
            if (dust < (cross ? -2 : 0)) return P.SAND;
            if (!cross && dust < 4 && b.chance(x, -1, z, 53, 0.45 - dust * 0.1)) return P.SAND;
            if (cross) return cx == w / 2 && cz == w / 2 ? P.DARK : P.FLOOR;
            if (cx == q && (lz & 3) < 2 || cz == q && (lx & 3) < 2) return P.DARK;
            if (b.chance(x, -1, z, 54, 0.02)) return P.SAND;
            return b.chance(x, -1, z, 55, 0.1) ? P.LOT_WORN : P.LOT;
        }

        /** A smooth number in [0, 1): a coarse hashed grid, eased between its points. The same in every chunk. */
        private static double smooth(Builder b, int x, int z, int cellX, int cellZ, int salt) {
            int ix = Math.floorDiv(x, cellX), iz = Math.floorDiv(z, cellZ);
            double fx = (x - ix * cellX) / (double) cellX, fz = (z - iz * cellZ) / (double) cellZ;
            fx = fx * fx * (3 - 2 * fx);
            fz = fz * fz * (3 - 2 * fz);
            double n0 = b.noise(ix, -9, iz, salt) * (1 - fx) + b.noise(ix + 1, -9, iz, salt) * fx;
            double n1 = b.noise(ix, -9, iz + 1, salt) * (1 - fx) + b.noise(ix + 1, -9, iz + 1, salt) * fx;
            return n0 * (1 - fz) + n1 * fz;
        }

        private static BlockState rock(Builder b, int x, int y, int z) {
            return b.chance(x, y, z, 24, 0.4) ? P.COBBLE : P.STONE;
        }

        /** The fuel bowsers east of pads 1 and 3: the west end's x, and the z of pad 3's (pad 1's mirrors it). */
        private static final int BOWSER_X = 15, BOWSER_Z = 36;

        /** {x0, z0, x1, z1, margin}: where plate is laid, and how far past the box. The stands are added from PortSite. */
        private static final int[][] PLATE = {
                {9, -1, 31, 1, 2}, {12, -32, 12, 32, 2}, {-24, -16, 11, -16, 1}, {-24, 16, 11, 16, 1},        // the lit lines
                {-27, -10, -21, 10, 1}, {-28, -2, -10, 2, 1},                                                // the open stands, the way to the mesa
                {31, -9, 61, 9, 1}, {40, 10, 52, 22, 1},                                                      // the wing, the garden
                {62, 0, 99, 5, 0}, {70, -15, 98, -1, 1}, {66, -41, 90, -21, 1}, {34, -44, 62, -26, 2},        // the street, the blocks
                {44, -25, 48, -10, 0}, {63, -20, 99, -16, 0},                                                 // the colony door's path, the alley
                {-57, -28, -37, -22, 1}, {TRENCH_X0 - 1, MESA_Z + 1, TRENCH_X1 + 1, MESA_Z + 7, 0},           // the tank farm, the trench's mouth
                {PortSite.LOT_X0 - 2, PortSite.LOT_Z0 - 2, PortSite.LOT_X1 + 2, PortSite.LOT_Z1 + 2, 0},
        };

        /** How far (in blocks, past its margin) the column is from the nearest plate; zero or less means plate. */
        private static int plateDist(int x, int z) {
            int best = 99;
            for (PortSite.Stand s : PortSite.STANDS) {
                int half = s.pad() ? PortSite.PLINTH_HALF + 4 : 6;
                best = Math.min(best, Math.max(Math.abs(x - s.x()), Math.abs(z - s.z())) - half);
            }
            for (int[] k : PLATE) {
                int dx = Math.max(0, Math.max(k[0] - x, x - k[2])), dz = Math.max(0, Math.max(k[1] - z, z - k[3]));
                best = Math.min(best, Math.max(dx, dz) - k[4]);
            }
            return best;
        }

        /** {x0, z0, x1, z1}: open ground that still takes no heap: the mesa's own rock, parked things, the shots' viewpoints. */
        private static final int[][] NO_HEAP = {
                {MESA_X0 - 6, -MESA_Z - 6, MESA_X1 + 5, MESA_Z + 6},
                {BOWSER_X - 1, -BOWSER_Z - 3, BOWSER_X + 7, -BOWSER_Z + 4}, {BOWSER_X - 1, BOWSER_Z - 4, BOWSER_X + 7, BOWSER_Z + 3},
                {MAST_X - 1, -33, MAST_X + 1, 33}, {56, 25, 61, 38}, {68, 41, 94, 48}, {-35, 18, -31, 22}, {19, 6, 23, 9},
        };

        private static int edge(int x, int z) {
            return Math.min(Math.min(x - PortSite.APRON_X0, PortSite.APRON_X1 - x), Math.min(z - PortSite.APRON_Z0, PortSite.APRON_Z1 - z));
        }

        /**
         * What stands on the open dust at a column: so many blocks of rock (positive), so many of dust
         * (negative), or nothing. Heaps come thick and tall along the apron's edges and thin toward the
         * middle, and keep three blocks off every plate.
         */
        private static int heap(Builder b, int x, int z) {
            if (PortSite.inLot(x, z) || plateDist(x, z) < 3) return 0;
            for (int[] k : NO_HEAP) if (x >= k[0] && x <= k[2] && z >= k[1] && z <= k[3]) return 0;
            int rock = 0, gi = Math.floorDiv(x, 6), gj = Math.floorDiv(z, 6);
            for (int i = gi - 1; i <= gi + 1; i++)
                for (int j = gj - 1; j <= gj + 1; j++) {
                    int cx = i * 6 + (int) (b.noise(i, 1, j, 41) * 6), cz = j * 6 + (int) (b.noise(i, 2, j, 41) * 6);
                    int edge = edge(cx, cz);
                    if (b.noise(i, 3, j, 41) >= (edge < 10 ? 0.5 : edge < 22 ? 0.22 : 0.1)) continue;
                    int size = 1 + (int) (b.noise(i, 4, j, 41) * (edge < 10 ? 3.4 : 2.4));
                    rock = Math.max(rock, size - (int) Math.round(Math.hypot(x - cx, z - cz) * 1.15));
                }
            if (rock > 0) return rock;
            return smooth(b, x, z, 11, 6, 31) > 0.6 + Math.min(edge(x, z), 24) * 0.012 ? -1 : 0;
        }

        /** {x0, z0, x1, z1, side}: dust banked against a windward wall. Side 0: the wall is east of the strip; 1: south of it. */
        private static final int[][] DRIFTS = {
                {31, -42, 33, -28, 0}, {36, -47, 60, -45, 1}, {68, -44, 88, -42, 1}, {63, -39, 65, -23, 0}, {67, -13, 69, -5, 0}, {39, -11, 57, -9, 1},
        };

        private static void drifts(Builder b) {
            for (int[] d : DRIFTS) {
                if (!touches(b, d[0], d[1], d[2], d[3])) continue;
                for (int x = d[0]; x <= d[2]; x++)
                    for (int z = d[1]; z <= d[3]; z++) {
                        if (!b.columnInChunk(x, z)) continue;
                        int depth = d[4] == 0 ? d[2] - x : d[3] - z;                // 0 against the wall
                        double n = smooth(b, d[4] == 0 ? z : x, d[0] + d[1], 7, 1, 37);
                        int h = Math.min(2, (int) Math.round((n * 2.6 + 0.2) * (3 - depth) / 3.0));
                        for (int y = 0; y < h; y++) b.set(x, y, z, P.SAND);
                    }
            }
        }

        // ------------------------------------------------------------ 2. pads and overflow stands

        private static final String[][] NUMERALS = {
                {"..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."},
                {".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"},
                {"####.", "....#", "....#", ".###.", "....#", "....#", "####."},
        };

        private static void pads(Builder b) {
            int h = PortSite.PLINTH_HALF;
            for (PortSite.Stand s : PortSite.STANDS) {
                if (!touches(b, s.x() - h - 2, s.z() - h - 2, s.x() + h + 2, s.z() + h + 2)) continue;
                if (!s.pad()) {
                    // An overflow stand: a painted square on the apron and a launch pad.
                    for (int dx = -4; dx <= 4; dx++)
                        for (int dz = -4; dz <= 4; dz++)
                            if (Math.max(Math.abs(dx), Math.abs(dz)) == 4) b.set(s.x() + dx, PortSite.FLOOR_Y, s.z() + dz, P.WHITE);
                    launchPad(b, s.x(), s.y() - 1, s.z());
                    continue;
                }
                String[] glyph = NUMERALS[s.id() - 1];
                for (int dx = -h; dx <= h; dx++)
                    for (int dz = -h; dz <= h; dz++) {
                        boolean corner = Math.abs(dx) == h && Math.abs(dz) == h;
                        // The numeral lies west of the pad's centre, its top to the north, clear of the launch pad.
                        boolean numeral = dx >= -6 && dx <= -2 && Math.abs(dz) <= 3 && glyph[dz + 3].charAt(dx + 6) == '#';
                        // White chevrons on the corners: an L three blocks along each edge.
                        boolean chevron = Math.abs(dx) == h && Math.abs(dz) >= h - 3 || Math.abs(dz) == h && Math.abs(dx) >= h - 3;
                        b.set(s.x() + dx, 0, s.z() + dz, corner ? P.WHITE_SLAB : chevron ? P.WHITE : numeral ? P.ORANGE : P.DARK);
                    }
                // A white kerb in the apron at the plinth's foot, outside the ring of light.
                for (int d = -h - 2; d <= h + 2; d++) {
                    b.set(s.x() + d, PortSite.FLOOR_Y, s.z() - h - 2, P.WHITE);
                    b.set(s.x() + d, PortSite.FLOOR_Y, s.z() + h + 2, P.WHITE);
                    b.set(s.x() - h - 2, PortSite.FLOOR_Y, s.z() + d, P.WHITE);
                    b.set(s.x() + h + 2, PortSite.FLOOR_Y, s.z() + d, P.WHITE);
                }
                for (int dz = -1; dz <= 1; dz++) b.set(s.x() + h + 1, 0, s.z() + dz, P.DARK_STAIRS_WEST);   // the way off, toward the wing
                launchPad(b, s.x(), s.y() - 1, s.z());
            }
        }

        /** Ad Astra's launch pad (three by three, its centre here), or a dark slab without the mod. */
        private static void launchPad(Builder b, int x, int y, int z) {
            if (P.PAD == null) {
                b.set(x, y, z, P.DARK_SLAB);
                return;
            }
            for (int dz = -1; dz <= 1; dz++)
                for (int dx = -1; dx <= 1; dx++) b.set(x + dx, y, z + dz, P.PAD[(dz + 1) * 3 + dx + 1]);
        }

        // ------------------------------------------------------------ 3. the launch mesa, the gantry, the tank farm

        /**
         * The mesa: a deck seven blocks up on a core of rock, banked in steps with broken regolith on every side, a
         * ramp down toward the pads, and the flame trench cut through it from under the ship to the south
         * (the trench's floor is the apron's, and the returnee locker is in its west wall).
         */
        /** The mesa skirt: how many blocks of rock stand so far out from the deck (before the roughening). */
        private static final int[] BANK = {0, DECK_Y + 1, DECK_Y, DECK_Y - 2, DECK_Y - 3, DECK_Y - 5};

        private static void mesa(Builder b) {
            if (!touches(b, MESA_X0 - 5, -MESA_Z - 5, MESA_X1 + 4, MESA_Z + 5)) return;
            for (int x = MESA_X0 - 5; x <= MESA_X1 + 3; x++)
                for (int z = -MESA_Z - 5; z <= MESA_Z + 5; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    if (x >= TRENCH_X0 && x <= TRENCH_X1 && z >= TRENCH_Z0) {
                        b.set(x, PortSite.FLOOR_Y, z, x == TRENCH_X0 && z >= PortSite.LOCKER.getZ() ? P.ORANGE
                                : b.chance(x, 0, z, 21, 0.45) ? P.SCORCHED : P.DARK);
                        // The launch table over the trench's north end, open under the engines.
                        if (z <= TABLE_Z1 && Math.max(Math.abs(x - PortSite.SHIP_X), Math.abs(z - PortSite.SHIP_Z)) > 2) b.set(x, DECK_Y, z, P.DARK);
                        if (z == TABLE_Z1) b.set(x, DECK_Y + 1, z, P.BARS);
                        continue;
                    }
                    int ox = Math.max(0, Math.max(MESA_X0 - x, x - MESA_X1)), oz = Math.max(0, Math.abs(z) - MESA_Z);
                    int d = (int) Math.round(Math.hypot(ox, oz));
                    if (d == 0) {
                        boolean lining = (x == TRENCH_X0 - 1 || x == TRENCH_X1 + 1) && z >= TRENCH_Z0 - 1
                                || z == TRENCH_Z0 - 1 && x >= TRENCH_X0 && x <= TRENCH_X1;
                        boolean rim = x == MESA_X0 || x == MESA_X1 || Math.abs(z) == MESA_Z;
                        for (int y = 0; y < DECK_Y; y++)
                            b.set(x, y, z, lining || x == MESA_X1 ? (b.chance(x, y, z, 22, 0.3) ? P.GRIMY : P.DARK) : rim ? rock(b, x, y, z) : P.STONE);
                        b.set(x, DECK_Y, z, rim ? P.WHITE : Math.floorMod(x, 8) == 0 || Math.floorMod(z, 8) == 0 ? P.DARK : P.FLOOR);
                        boolean ramp = x == MESA_X1 && Math.abs(z) <= 2;
                        if (rim && !ramp || lining && z > TABLE_Z1) b.set(x, DECK_Y + 1, z, P.BARS);
                        continue;
                    }
                    if (x > MESA_X1 && Math.abs(z) <= 2) continue;                     // the ramp's own columns
                    if (d > 5) continue;
                    int h = BANK[d] - (int) (b.noise(x, 5, z, 23) * 2.2);                 // a stepped skirt: two terraces
                    if (h <= 0) continue;
                    for (int y = 0; y < h; y++) b.set(x, y, z, rock(b, x, y, z));
                    if (!PortSite.inApron(x, z)) b.foundation(x, 0, z, P.STONE);
                }
            // The ramp: steps down the east face, toward the pads.
            for (int i = 0; i <= DECK_Y; i++)
                for (int z = -2; z <= 2; z++) {
                    int x = MESA_X1 + 1 + DECK_Y - i;
                    for (int y = 0; y < i; y++) b.set(x, y, z, P.DARK);
                    b.set(x, i, z, P.DARK_STAIRS_WEST);
                }
            // The returnee locker, set in the trench's west wall under the launch table; an orange line in the floor leads in to it.
            BlockPos l = PortSite.LOCKER;
            b.set(l.getX(), l.getY() - 1, l.getZ(), P.DARK);
            b.set(l.getX(), l.getY(), l.getZ(), ModBlocks.portFixture(PortFixtureBlock.Kind.LOCKER, Direction.EAST));
            b.set(l.getX(), l.getY() + 1, l.getZ(), P.ORANGE);
            // The floodlight masts on the deck's east corners (their strips are the state's).
            for (int s = -1; s <= 1; s += 2) {
                b.fill(FLOOD_X, DECK_Y + 1, s * FLOOD_Z, FLOOD_X, FLOOD_H - 1, s * FLOOD_Z, P.BARS);
                b.fill(FLOOD_X, FLOOD_H, s * FLOOD_Z - 1, FLOOD_X, FLOOD_H + 1, s * FLOOD_Z + 1, P.DARK);
            }
        }

        /** A square lattice mast: dark posts at the corners, a ring beam every bay, bars crossing each face. */
        private static void lattice(Builder b, int cx, int cz, int h, int y0, int y1, int bay) {
            for (int dx = -h; dx <= h; dx++)
                for (int dz = -h; dz <= h; dz++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    if (ax != h && az != h || !b.columnInChunk(cx + dx, cz + dz)) continue;
                    boolean corner = ax == h && az == h;
                    int i = (ax == h ? dz : dx) + h;
                    for (int y = y0; y <= y1; y++) {
                        int rel = y - y0;
                        if (corner || rel % bay == 0) b.set(cx + dx, y, cz + dz, P.DARK);
                        else if (Math.floorMod(i + rel, bay) == 0 || Math.floorMod(i - rel, bay) == 0) b.set(cx + dx, y, cz + dz, P.BARS);
                    }
                }
        }

        /** A deck on a lattice mast: plate out to its faces, a slab walkway a block beyond them, a rail round that. */
        private static void deck(Builder b, int cx, int cz, int h, int y) {
            for (int dx = -h - 1; dx <= h + 1; dx++)
                for (int dz = -h - 1; dz <= h + 1; dz++) {
                    if (!b.columnInChunk(cx + dx, cz + dz)) continue;
                    int m = Math.max(Math.abs(dx), Math.abs(dz));
                    b.set(cx + dx, y, cz + dz, m == h ? P.DARK : P.DARK_SLAB);
                    if (m == h + 1) b.set(cx + dx, y + 1, cz + dz, P.BARS);
                }
        }

        private static void gantry(Builder b) {
            if (!touches(b, GX - 7, GZ - 6, GX + 11, GZ + 6)) return;
            lattice(b, GX, GZ, GH, GANTRY_Y0, GANTRY_TOP - 1, 8);
            for (int y = GANTRY_Y0 + 8; y <= GANTRY_TOP - 3; y += 8) deck(b, GX, GZ, GH, y);
            deck(b, GX, GZ, GH, GANTRY_TOP);
            // The lift shaft up the middle, an orange ring between decks; and the winch house on top.
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    int x = GX + dx, z = GZ + dz, m = Math.max(Math.abs(dx), Math.abs(dz));
                    if (!b.columnInChunk(x, z)) continue;
                    if (m <= 1)
                        for (int y = GANTRY_Y0; y < GANTRY_TOP; y++)
                            b.set(x, y, z, y % 8 == 0 ? P.ORANGE : b.chance(x, y, z, 25, 0.3) ? P.GRIMY : P.WHITE);
                    for (int y = GANTRY_TOP + 1; y <= GANTRY_TOP + 3; y++) b.set(x, y, z, m == 2 && y == BOOM_Y ? P.DARK : P.WHITE);
                    b.set(x, GANTRY_TOP + 4, z, P.DARK_SLAB);
                }
            // The boom: out east over the ship's nose, a counterweight on its west end.
            for (int x = GX - 6; x <= GX + 10; x++) {
                if (Math.abs(x - GX) <= 2) continue;
                b.set(x, BOOM_Y, GZ, x == GX + 10 ? P.ORANGE : P.DARK);
                if (x >= GX + 3 && x <= GX + 7 || x < GX - 2 && x > GX - 6) b.set(x, BOOM_Y + 1, GZ, P.BARS);
            }
            b.fill(GX - 6, BOOM_Y - 1, GZ - 1, GX - 5, BOOM_Y, GZ + 1, P.GRIMY);
            b.fill(GX, GANTRY_TOP + 5, GZ, GX, GANTRY_TOP + 8, GZ, P.BARS);
            b.set(GX, GANTRY_TOP + 9, GZ, strip(RED, false, UP, false));                        // a red lamp on the mast's tip, never out
        }

        /** Three fuel tanks north of the mesa on their own hardstand, and the pipe bridge up to the deck. */
        private static void tanks(Builder b) {
            if (!touches(b, -57, -28, -37, -14)) return;
            for (int t = 0; t < 3; t++) {
                int cx = -54 + 7 * t, cz = -25;
                for (int dx = -2; dx <= 2; dx++)
                    for (int dz = -2; dz <= 2; dz++) {
                        int m = Math.max(Math.abs(dx), Math.abs(dz)), n = Math.min(Math.abs(dx), Math.abs(dz));
                        if (m == 2 && n == 2 || !b.columnInChunk(cx + dx, cz + dz)) continue;
                        for (int y = 0; y <= 8; y++) b.set(cx + dx, y, cz + dz, y == 0 ? P.DARK : y == 5 || y == 6 ? P.ORANGE : P.WHITE);
                        b.set(cx + dx, 9, cz + dz, m == 2 ? P.WHITE_SLAB : P.WHITE);
                    }
                b.set(cx, 10, cz, P.VENT);
                b.fill(cx, 0, cz + 3, cx, 0, cz + 4, P.DARK_SLAB);                               // its feed to the manifold
            }
            b.fill(-56, 0, -21, -38, 0, -21, P.DARK_SLAB);
            for (int z = -21; z <= -MESA_Z - 1; z++) b.set(-47, DECK_Y + 1, z, P.PIPE_Z);
            b.fill(-47, 1, -21, -47, DECK_Y, -21, P.BARS);
        }

        // ------------------------------------------------------------ 4. the arrivals wing

        private static void wing(Builder b) {
            int x0 = PortSite.WING_X0, x1 = PortSite.WING_X1, z0 = PortSite.WING_Z0, z1 = PortSite.WING_Z1;
            if (!touches(b, 32, z0 - 1, x1 + 1, z1 + 1)) return;
            int roof = PortSite.ROOM_Y1 + 1;
            // Shell: a dark course at the foot, white panels above, grime on the windward faces, a raised roof line.
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                    b.set(x, PortSite.FLOOR_Y, z, P.WHITE);
                    if (wall) {
                        b.set(x, 0, z, P.DARK);
                        boolean windward = x == x0 || z == z0;
                        for (int y = 1; y < roof; y++) b.set(x, y, z, windward && b.chance(x, y, z, 11, 0.35) ? P.GRIMY : P.WHITE);
                    }
                    b.set(x, roof, z, P.WHITE);
                }
            // (The storey above, its dome and its roof plant are the habitat row's.) An orange strip either side of the lock.
            for (int z = z0; z <= z1; z++) if (Math.abs(z) >= 3) b.set(x0, 3, z, P.ORANGE);
            // The eaves: an orange course along the other three walls behind the strips, and a lip over them.
            for (int x = x0; x <= x1 + 1; x++) {
                if (x <= x1) b.set(x, 3, z0, P.ORANGE);
                if (x <= x1) b.set(x, 3, z1, P.ORANGE);
                b.set(x, roof, z0 - 1, P.WHITE_SLAB);
                b.set(x, roof, z1 + 1, P.WHITE_SLAB);
            }
            for (int z = z0; z <= z1; z++) {
                b.set(x1, 3, z, P.ORANGE);
                b.set(x1 + 1, roof, z, P.WHITE_SLAB);
            }
            // Noor's side: her room is narrower than the shell, so the margins north and south of it are solid.
            b.fill(PortSite.NOOR_X0, 0, z0 + 1, PortSite.NOOR_X1, PortSite.ROOM_Y1, PortSite.NOOR_Z0 - 1, P.WHITE);
            b.fill(PortSite.NOOR_X0, 0, PortSite.NOOR_Z1 + 1, PortSite.NOOR_X1, PortSite.ROOM_Y1, z1 - 1, P.WHITE);
            // The partition and the glass.
            int gx = PortSite.GLASS_X;
            b.fill(gx, 0, z0 + 1, gx, 0, z1 - 1, P.DARK);
            b.fill(gx, 1, z0 + 1, gx, PortSite.ROOM_Y1, z1 - 1, P.WHITE);
            b.fill(gx, 1, PortSite.GLASS_Z0, gx, PortSite.ROOM_Y1, PortSite.GLASS_Z1, P.GLASS);
            // The service door (never opens) and the short passage behind it round to Noor's room.
            door(b, PortSite.SERVICE_DOOR, Blocks.IRON_DOOR, Direction.EAST);
            b.air(gx + 1, 0, PortSite.SERVICE_DOOR.getZ(), gx + 1, 2, PortSite.NOOR_Z0 - 1);

            lock(b);
            playersRoom(b);
            noorsRoom(b);
        }

        /** A vent stack: a steel pipe so many high, capped. */
        private static void stack(Builder b, int x, int y, int z, int h) {
            b.fill(x, y, z, x, y + h - 1, z, P.STEEL);
            b.set(x, y + h, z, P.DARK_SLAB);
        }

        /** The lock: an orange portal on the wing's west face, a two-block vestibule, two copper doors. */
        private static void lock(Builder b) {
            int ox = PortSite.OUTER_DOOR.getX(), ix = PortSite.INNER_DOOR.getX();
            b.fill(ox, PortSite.FLOOR_Y, -2, ix - 1, PortSite.FLOOR_Y, 2, P.DARK);                // floor stripe
            b.fill(ox, 0, -2, ix - 1, 3, 2, P.WHITE);                                            // the box
            b.air(PortSite.VESTIBULE_X0, 0, -1, PortSite.VESTIBULE_X1, 2, 1);                    // its inside
            b.fill(ox, 0, -2, ox, 4, 2, P.ORANGE);                                               // the orange frame, five high
            door(b, PortSite.OUTER_DOOR, Blocks.WAXED_COPPER_DOOR, Direction.EAST);
            // The porch: orange posts and a lintel a block proud of the door, strips inside it.
            b.fill(ox - 1, 0, -2, ox - 1, 3, -2, P.ORANGE);
            b.fill(ox - 1, 0, 2, ox - 1, 3, 2, P.ORANGE);
            b.fill(ox - 1, 4, -2, ox - 1, 4, 2, P.ORANGE);
            // The inner door, in a dark frame in the wing's wall.
            b.fill(ix, 0, -1, ix, 2, 1, P.DARK);
            door(b, PortSite.INNER_DOOR, Blocks.WAXED_COPPER_DOOR, Direction.EAST);
        }

        private static void fitting(Builder b, BlockPos at, PortFixtureBlock.Kind kind, Direction facing) {
            b.set(at.getX(), at.getY() - 1, at.getZ(), P.DARK);
            b.set(at.getX(), at.getY(), at.getZ(), ModBlocks.portFixture(kind, facing));
        }

        private static void playersRoom(Builder b) {
            // An orange band in the floor from the inner door to the glass: the line outside, carried in.
            b.fill(PortSite.ROOM_X0, PortSite.FLOOR_Y, 0, PortSite.ROOM_X1, PortSite.FLOOR_Y, 0, P.ORANGE);
            fitting(b, PortSite.INTERCOM, PortFixtureBlock.Kind.INTERCOM, Direction.WEST);
            fitting(b, PortSite.HATCH, PortFixtureBlock.Kind.HATCH, Direction.WEST);
            fitting(b, PortSite.BOARD, PortFixtureBlock.Kind.BOARD, Direction.NORTH);
            fitting(b, PortSite.MANIFEST, PortFixtureBlock.Kind.MANIFEST, Direction.SOUTH);
            fitting(b, PortSite.BERTH, PortFixtureBlock.Kind.BERTH, Direction.SOUTH);
            // The relay screen on the north wall (the feed is the state's: the runtime keeps it, and shows each player their ending).
            for (int part = 0; part < 6; part++) {
                BlockPos s = PortSite.screen(part);
                b.set(s.getX(), s.getY(), s.getZ(), com.tmac2k.allclear.port.PortEpilogue.screenState(com.tmac2k.allclear.block.PortScreenBlock.Feed.CLEAR, part));
            }
            for (int x = PortSite.SCREEN_X0; x <= PortSite.SCREEN_X0 + 2; x++) b.set(x, 0, PortSite.SCREEN_Z, P.DARK);
            // The bunk: foot at the marked spot, head against the west wall.
            BlockPos bunk = PortSite.BUNK;
            BlockState bed = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.WEST);
            b.set(bunk.getX(), bunk.getY(), bunk.getZ(), bed.setValue(BedBlock.PART, BedPart.FOOT));
            b.set(bunk.getX() - 1, bunk.getY(), bunk.getZ(), bed.setValue(BedBlock.PART, BedPart.HEAD));
            BlockPos chest = PortSite.CHEST, bench = PortSite.BENCH;
            b.set(chest.getX(), chest.getY(), chest.getZ(), Blocks.ENDER_CHEST.defaultBlockState().setValue(EnderChestBlock.FACING, Direction.EAST));
            b.set(bench.getX(), bench.getY(), bench.getZ(), facing(ModBlocks.CRASH_SEAT.get(), Direction.EAST));
            b.set(43, 0, PortSite.ROOM_Z0, Blocks.CRAFTING_TABLE.defaultBlockState());            // the workbench
        }

        private static void noorsRoom(Builder b) {
            // Her desk, facing the glass: a console between two monitors, her seat behind it.
            for (int z = -1; z <= 1; z += 2) {
                b.set(56, 0, z, P.DARK);
                b.set(56, 1, z, facing(ModBlocks.MONITOR.get(), Direction.WEST));
            }
            b.set(56, 0, 0, facing(ModBlocks.FLIGHT_CONSOLE.get(), Direction.WEST));
            b.set(57, 0, 0, facing(ModBlocks.CRASH_SEAT.get(), Direction.WEST));
            // Shelves along the back wall, either side of the vault door.
            for (int z = 2; z <= 3; z++)
                for (int s = -1; s <= 1; s += 2) {
                    b.set(PortSite.NOOR_X1, 0, s * z, z == 3 ? P.BARREL : P.WHITE);
                    b.set(PortSite.NOOR_X1, 2, s * z, P.WHITE_SLAB);
                }
            b.fill(PortSite.WING_X1, 0, -1, PortSite.WING_X1, 2, 1, P.DARK);
            door(b, new BlockPos(PortSite.NOOR_X1, 0, 0), Blocks.IRON_DOOR, Direction.WEST);
        }

        // ------------------------------------------------------------ the domes

        /**
         * A glass hemisphere round a dome of air: every cell that isn't air but touches the dome's air,
         * so the air is closed whatever its outline. Cells that are some other room's air are left open.
         * A faceted dome has a ring half way up as well as the four main ribs, and amber panes below it (the state lights them from behind).
         */
        private static void shell(Builder b, int cx, int cz, int r, int base, BlockState foot, BlockState rib, boolean faceted) {
            for (int dx = -r - 1; dx <= r + 1; dx++)
                for (int dz = -r - 1; dz <= r + 1; dz++) {
                    int x = cx + dx, z = cz + dz;
                    if (!b.columnInChunk(x, z)) continue;
                    for (int y = 0; y <= r + 1; y++) {
                        if (PortSite.hasAir(x, y + base, z)) continue;
                        boolean touch = in(dx, y - 1, dz, r) || in(dx, y + 1, dz, r) || in(dx - 1, y, dz, r) || in(dx + 1, y, dz, r)
                                || in(dx, y, dz - 1, r) || in(dx, y, dz + 1, r);
                        if (!touch) continue;
                        boolean ribbed = dx == 0 || dz == 0 || faceted && y == (r + 1) / 2;
                        b.set(x, y + base, z, y == 0 ? foot : rib != null && ribbed ? rib : faceted && y < (r + 1) / 2 ? P.AMBER : P.GLASS);
                    }
                }
        }

        private static boolean in(int dx, int y, int dz, int r) {
            return y >= 0 && dx * dx + y * y + dz * dz <= r * r + r;
        }

        /** The garden: the connector south from the wing, and the dome with its soil, water and a first few plants. */
        private static void garden(Builder b) {
            int cx = PortSite.GARDEN_X, cz = PortSite.GARDEN_Z, r = PortSite.GARDEN_R;
            int kx0 = PortSite.CONNECTOR_X0, kx1 = PortSite.CONNECTOR_X1, kz0 = PortSite.CONNECTOR_Z0, kz1 = PortSite.CONNECTOR_Z1;
            if (!touches(b, cx - r - 1, kz0, cx + r + 1, cz + r + 1)) return;
            boolean tidy = b.variant == TIDY;       // a tidy pass leaves the soil and whatever grows in it alone
            for (int dx = -r - 1; dx <= r + 1; dx++)
                for (int dz = -r - 1; dz <= r + 1; dz++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 > r * r + r || !b.columnInChunk(cx + dx, cz + dz)) continue;
                    boolean soil = d2 <= r * r + 1;
                    if (soil && tidy) continue;
                    b.set(cx + dx, PortSite.FLOOR_Y, cz + dz, soil ? Blocks.GRASS_BLOCK.defaultBlockState() : P.DARK);
                    if (soil) b.set(cx + dx, PortSite.FLOOR_Y - 1, cz + dz, Blocks.DIRT.defaultBlockState());
                }
            shell(b, cx, cz, r, 0, P.DARK, P.DARK, false);
            // The connector: three wide, three high, glazed, open at both ends.
            b.fill(kx0, PortSite.FLOOR_Y, kz0, kx1, PortSite.FLOOR_Y, kz1, P.WHITE);
            for (int z = kz0 + 1; z <= kz1; z++) {
                boolean glazed = z > kz0 + 1 && z < kz1;
                for (int x = kx0 - 1; x <= kx1 + 1; x += kx1 - kx0 + 2) {
                    b.set(x, 0, z, P.DARK);
                    b.set(x, 1, z, glazed ? P.GLASS : P.WHITE);
                    b.set(x, 2, z, P.WHITE);
                }
                for (int x = kx0 - 1; x <= kx1 + 1; x++) b.set(x, 3, z, glazed && x == cx ? P.GLASS : P.WHITE);
            }
            b.air(kx0, 0, kz0, kx1, 2, kz1);                                                    // the doorway and the way through
            if (tidy) return;
            // Two sunk pools, a bed beside each (wheat, carrots), and a little green.
            BlockState farm = Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7);
            BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 3);
            BlockState carrots = Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 4);
            b.set(cx - 2, PortSite.FLOOR_Y, cz + 1, Blocks.WATER.defaultBlockState());
            b.set(cx + 2, PortSite.FLOOR_Y, cz - 1, Blocks.WATER.defaultBlockState());
            for (int[] p : new int[][]{{-3, 1}, {-2, 2}, {-3, 2}}) {
                b.set(cx + p[0], PortSite.FLOOR_Y, cz + p[1], farm);
                b.set(cx + p[0], 0, cz + p[1], wheat);
            }
            for (int[] p : new int[][]{{3, -1}, {2, -2}, {3, -2}}) {
                b.set(cx + p[0], PortSite.FLOOR_Y, cz + p[1], farm);
                b.set(cx + p[0], 0, cz + p[1], carrots);
            }
            BlockState grass = Blocks.SHORT_GRASS.defaultBlockState(), fern = Blocks.FERN.defaultBlockState();
            int[][] green = {{3, 1, 0}, {2, 3, 1}, {-1, 4, 0}, {-3, -2, 1}, {-4, -1, 0}, {1, 4, 2}, {0, 3, 3}, {4, 2, 0}};
            for (int[] p : green)
                b.set(cx + p[0], 0, cz + p[1], p[2] == 0 ? grass : p[2] == 1 ? fern : p[2] == 2 ? Blocks.POPPY.defaultBlockState()
                        : Blocks.DANDELION.defaultBlockState());
        }

        /** The colony dome, on the roof of its block: seen from outside only. Grass, a few low white buildings, three trees. */
        private static void colonyDome(Builder b) {
            int cx = PortSite.COLONY_X, cz = PortSite.COLONY_Z, r = PortSite.COLONY_R;
            if (!touches(b, cx - r - 1, cz - r - 1, cx + r + 1, cz + r + 1)) return;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (in(dx, 0, dz, r)) b.set(cx + dx, COLONY_BASE - 1, cz + dz, Blocks.GRASS_BLOCK.defaultBlockState());
            shell(b, cx, cz, r, COLONY_BASE, P.DARK, P.DARK, true);
            for (int[] h : COLONY_HOUSES) b.fill(cx + h[0], COLONY_BASE, cz + h[1], cx + h[2], COLONY_BASE + 1, cz + h[3], P.WHITE);
            tree(b, 0, 0, 4, 2);
            tree(b, -4, -4, 3, 1);
            tree(b, 4, 3, 3, 1);
        }

        /** A glass dome on a roof: grass under it, shrubs and a small tree, lamps in the floor (the state's). */
        private static void roofDome(Builder b, int cx, int cz, int r, int base) {
            if (!touches(b, cx - r - 1, cz - r - 1, cx + r + 1, cz + r + 1)) return;
            BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (!in(dx, 0, dz, r)) continue;
                    int x = cx + dx, z = cz + dz, d2 = dx * dx + dz * dz;
                    b.set(x, base - 1, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    if (floorLamp(dx, dz, r, true) || d2 < 3) continue;
                    // A hedge round the edge and clumps inside, never over a lamp.
                    boolean hedge = d2 >= (r - 1) * (r - 1) && in(dx, 1, dz, r);
                    if (hedge || b.chance(x, base, z, 26, 0.22)) b.set(x, base, z, leaves);
                    if (!hedge && d2 <= (r - 3) * (r - 3) && b.chance(x, base, z, 27, 0.08)) {
                        b.set(x, base, z, Blocks.OAK_LOG.defaultBlockState());
                        b.set(x, base + 1, z, Blocks.OAK_LOG.defaultBlockState());
                        b.set(x, base + 2, z, leaves);
                    }
                }
            shell(b, cx, cz, r, base, P.DARK, P.DARK, true);
        }

        /** A tree in the colony dome, at an offset from its centre, standing on the drum; leaves only inside the glass. */
        private static void tree(Builder b, int ox, int oz, int trunk, int spread) {
            BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            int x = PortSite.COLONY_X + ox, z = PortSite.COLONY_Z + oz, top = trunk + (spread > 1 ? 1 : 0);
            for (int dx = -spread; dx <= spread; dx++)
                for (int dz = -spread; dz <= spread; dz++)
                    for (int y = trunk - 1; y <= top; y++) {
                        int dy = y - trunk;
                        if (dx * dx + dz * dz + dy * dy * 2 > spread * spread + 1) continue;
                        if (in(ox + dx, y, oz + dz, PortSite.COLONY_R)) b.set(x + dx, y + COLONY_BASE, z + dz, leaves);
                    }
            for (int y = 0; y < trunk; y++) b.set(x, y + COLONY_BASE, z, Blocks.OAK_LOG.defaultBlockState());
        }

        // ------------------------------------------------------------ the habitat row

        private static BlockState rust(Builder b, int x, int y, int z) {
            return b.chance(x, y, z, 28, 0.3) ? P.RUST2 : P.RUST;
        }

        /** A block's wall: a dark foot and cornice, a belt at each storey, rust on the cut corners and some panels, grime to windward. */
        private static BlockState wallBlock(Builder b, int[] h, int x, int y, int z) {
            int hh = y - h[4], style = h[6];
            int cx = Math.min(x - h[0], h[2] - x), cz = Math.min(z - h[1], h[3] - z);
            boolean alongZ = cx == 0;
            int a = alongZ ? z : x, fromEnd = alongZ ? cz : cx;
            if (hh == 0 || y == h[5] - 1) return P.DARK;
            if (cx > 0 && cz > 0) return style == 0 ? rust(b, x, y, z) : P.DARK;                  // the cut corner
            if (hh == 5) return style == 1 ? P.DARK : P.ORANGE;
            if (hh == 10) return style == 1 ? P.ORANGE : P.DARK;
            if (style == 1 && Math.floorMod(a, 7) == 0) return P.DARK;
            if (style == 2 && hh < 5) return rust(b, x, y, z);
            if (style == 0 && hh < 5 && fromEnd <= 4) return rust(b, x, y, z);
            if (style == 0 && hh > 5 && b.noise(Math.floorDiv(a, 3), hh / 5, alongZ ? 1 : 0, 29 + h[0]) < 0.2) return rust(b, x, y, z);
            boolean windward = x == h[0] || z == h[1];
            return windward && b.chance(x, y, z, 12, 0.35) ? P.GRIMY : P.WHITE;
        }

        /** One block's shell: walls with cut corners, a flat roof inside a low parapet, a lip over the eaves. Hollow. */
        private static void habitat(Builder b, int[] h) {
            if (!touches(b, h[0] - 1, h[1] - 1, h[2] + 1, h[3] + 1)) return;
            int base = h[4], top = h[5], style = h[6];
            BlockState slab = style == 1 ? P.DARK_SLAB : P.WHITE_SLAB;
            for (int x = h[0] - 1; x <= h[2] + 1; x++)
                for (int z = h[1] - 1; z <= h[3] + 1; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    int kind = habKind(h, x, z);
                    if (kind == 0) {
                        boolean lip = (z < h[1] || z > h[3]) && x >= h[0] + 2 && x <= h[2] - 2 || (x < h[0] || x > h[2]) && z >= h[1] + 2 && z <= h[3] - 2;
                        if (lip) b.set(x, top, z, slab);
                    } else if (kind == 2) {
                        if (base > 0) b.set(x, base, z, P.DARK);                                // the floor of a storey that overhangs
                        boolean seam = Math.floorMod(x, 4) == 0 || Math.floorMod(z, 4) == 0;
                        b.set(x, top, z, style == 1 ? (seam ? P.GRIMY : P.DARK) : seam ? P.GRIMY : P.WHITE);
                    } else {
                        for (int y = base; y < top; y++) b.set(x, y, z, wallBlock(b, h, x, y, z));
                        b.set(x, top, z, P.DARK);
                        b.set(x, top + 1, z, slab);
                    }
                }
        }

        private static void habitats(Builder b) {
            for (int[] h : HAB) habitat(b, h);
            // The tower block's entrance: a low annex on the street, rust at its ends, its front corners cut.
            if (touches(b, ANNEX_X - ANNEX_HALF, HAB[1][3] + 1, ANNEX_X + ANNEX_HALF, ANNEX_Z))
                for (int x = ANNEX_X - ANNEX_HALF; x <= ANNEX_X + ANNEX_HALF; x++)
                    for (int z = HAB[1][3] + 1; z <= ANNEX_Z; z++) {
                        boolean side = Math.abs(x - ANNEX_X) == ANNEX_HALF, face = z == ANNEX_Z;
                        if (side && face) continue;
                        if (!side && !face) {
                            b.set(x, BAY_H + 1, z, P.GRIMY);
                            continue;
                        }
                        for (int y = 0; y <= BAY_H + 1; y++)
                            b.set(x, y, z, y == 0 || y == BAY_H + 1 ? P.DARK : side || Math.abs(x - ANNEX_X) >= 3 ? rust(b, x, y, z) : P.WHITE);
                        b.set(x, BAY_H + 2, z, P.WHITE_SLAB);
                    }
            windows((x, y, z, ix, iz) -> b.set(x, y, z, P.AMBER));
            // The door bays: a dark frame, the opening set back a block, steel leaves or a shutter behind (their strips are the state's).
            for (int[] bay : BAYS) {
                int mx = bay[0], fz = bay[1], hw = bay[2];
                if (!touches(b, mx - hw - 1, fz - 1, mx + hw + 1, fz + 1)) continue;
                for (int dx = -hw - 1; dx <= hw + 1; dx++)
                    for (int y = 0; y <= BAY_H; y++) {
                        if (Math.abs(dx) > hw || y == BAY_H || bay[3] == 1 && y == 0) {
                            b.set(mx + dx, y, fz, P.DARK);
                            continue;
                        }
                        b.set(mx + dx, y, fz, P.AIR);
                        b.set(mx + dx, y, fz - 1, bay[3] == 1 ? P.STEEL : (y & 1) == 0 ? P.DARK : P.GRIMY);
                    }
                if (bay[3] == 1) b.fill(mx - hw, 0, fz + 1, mx + hw, 0, fz + 1, P.DARK_SLAB);     // a step up to the sill
            }
            // The colony door: a dark portal seven wide, steel leaves, and the one small door that never opens.
            int front = PortSite.COLONY_DOOR.getZ(), door = PortSite.COLONY_DOOR.getX();
            b.fill(door - 3, 0, front, door + 3, 5, front, P.DARK);
            b.fill(door - 1, 0, front, door + 1, 3, front, P.STEEL);
            door(b, PortSite.COLONY_DOOR, Blocks.IRON_DOOR, Direction.NORTH);
            // The bridge from the wing's upper storey to the tower block: a glazed box on one leg.
            if (touches(b, BRIDGE_X0, BRIDGE_Z0, BRIDGE_X1, BRIDGE_Z1)) {
                for (int x = BRIDGE_X0; x <= BRIDGE_X1; x++)
                    for (int z = BRIDGE_Z0; z <= BRIDGE_Z1; z++) {
                        b.set(x, BRIDGE_Y0, z, P.DARK);
                        b.set(x, BRIDGE_Y1, z, P.WHITE);
                        if (z == BRIDGE_Z0 || z == BRIDGE_Z1) {
                            b.set(x, BRIDGE_Y0 + 1, z, P.WHITE);
                            b.set(x, BRIDGE_Y1 - 1, z, (x & 1) == 1 ? P.AMBER : P.WHITE);
                        }
                    }
                b.fill(65, 0, -2, 65, BRIDGE_Y0 - 1, -2, P.DARK);
            }
            // Legs under the corners of the storey that overhangs the wing.
            int[] w = HAB[0];
            for (int x = w[0] + 2; x <= w[2] - 2; x += w[2] - w[0] - 4)
                for (int z = w[1]; z <= w[3]; z += w[3] - w[1]) b.fill(x, 0, z, x, w[4] - 1, z, P.DARK);
            for (int[] d : DOMES) roofDome(b, d[0], d[1], d[2], d[3]);
            // Three buttresses up the tower block's street front, between its bays.
            for (int x = 73; x <= 95; x += 11) b.fill(x, 0, HAB[1][3] + 1, x, HAB[1][5] - 2, HAB[1][3] + 1, P.DARK);
            // Roof plant. Over the wing: stacks west of the dome, a cooler and a whip aerial east of it.
            stack(b, 38, 13, -4, 3);
            stack(b, 38, 13, -1, 2);
            b.set(38, 13, 3, P.VENT);
            b.fill(57, 13, -5, 58, 14, -3, P.GRIMY);
            b.fill(57, 15, -5, 58, 15, -3, P.DARK_SLAB);
            b.fill(58, 13, 4, 58, 19, 4, P.BARS);
            // The tower block: a penthouse west of the tower, two tanks and a mast east of it.
            b.fill(72, 15, -12, 76, 17, -5, P.WHITE);
            b.fill(72, 16, -12, 76, 16, -5, P.ORANGE);
            b.fill(72, 18, -12, 76, 18, -5, P.DARK_SLAB);
            stack(b, 73, 15, -3, 3);
            for (int z = -12; z <= -7; z += 5) {
                b.fill(93, 15, z, 94, 17, z + 1, P.WHITE);
                b.fill(93, 16, z, 94, 16, z + 1, P.ORANGE);
                b.fill(93, 18, z, 94, 18, z + 1, P.WHITE_SLAB);
            }
            b.set(96, 15, -4, P.VENT);
            b.fill(96, 15, -13, 96, 22, -13, P.BARS);
            // The colony-door block: stacks and a cooler either side of its dome.
            stack(b, 36, 14, -40, 4);
            stack(b, 36, 14, -37, 3);
            b.fill(59, 14, -41, 60, 15, -37, P.GRIMY);
            b.fill(59, 16, -41, 60, 16, -37, P.DARK_SLAB);
            b.set(59, 14, -31, P.VENT);
            b.fill(60, 14, -29, 60, 21, -29, P.BARS);
            // The block under the colony dome.
            stack(b, 67, 11, -39, 3);
            stack(b, 89, 11, -23, 2);
            b.fill(89, 11, -39, 89, 16, -39, P.BARS);
        }

        // ------------------------------------------------------------ the comms tower

        /**
         * The comms tower, on the tower block's roof: a stepped plinth, three lattice stages each narrower
         * than the last with a railed deck between, panel antennas on outriggers, and the light.
         */
        private static void tower(Builder b) {
            int tx = PortSite.TOWER_X, tz = PortSite.TOWER_Z, roof = HAB[1][5];
            if (!touches(b, tx - 7, tz - 7, tx + 7, tz + 7)) return;
            for (int dx = -6; dx <= 6; dx++)
                for (int dz = -6; dz <= 6; dz++) {
                    int x = tx + dx, z = tz + dz, m = Math.max(Math.abs(dx), Math.abs(dz));
                    if (!b.columnInChunk(x, z)) continue;
                    b.set(x, roof + 1, z, P.DARK);
                    if (m <= 5) for (int y = roof + 2; y <= roof + 3; y++) b.set(x, y, z, b.chance(x, y, z, 14, 0.3) ? P.DARK : P.GRIMY);
                }
            int y0 = roof + 4, bay = 8;
            for (int[] d : TOWER_DECKS) {
                lattice(b, tx, tz, d[1], y0, d[0] - 1, bay);
                deck(b, tx, tz, d[1], d[0]);
                y0 = d[0] + 1;
                bay -= 2;
            }
            int top = TOWER_BEACON - 1;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    boolean corner = dx != 0 && dz != 0;
                    for (int y = y0; y < top; y++) b.set(tx + dx, y, tz + dz, corner || dx == 0 && dz == 0 ? P.DARK : P.BARS);
                    b.set(tx + dx, top, tz + dz, Blocks.IRON_BLOCK.defaultBlockState());
                    if (corner) b.fill(tx + dx, top + 1, tz + dz, tx + dx, top + 4, tz + dz, P.BARS);   // whip aerials, clear of the beam
                }
            b.fill(tx, roof + 4, tz, tx, y0 - 1, tz, P.DARK);                                          // the cable trunk up the middle
            // Panel antennas, a block or two off the mast on outriggers: north and south on the middle stage, east and west higher.
            for (int s = -1; s <= 1; s += 2) {
                b.fill(tx - 1, 34, tz + 6 * s, tx + 1, 38, tz + 6 * s, P.WHITE);
                b.fill(tx, 36, tz + 4 * s, tx, 36, tz + 5 * s, P.BARS);
                b.fill(tx + 5 * s, 43, tz - 1, tx + 5 * s, 47, tz + 1, P.WHITE);
                b.fill(tx + 3 * s, 45, tz, tx + 4 * s, 45, tz, P.BARS);
            }
            // The lantern: amber glass round the last course under the top deck (the lamps behind it are the state's).
            int[] last = TOWER_DECKS[TOWER_DECKS.length - 1];
            for (int dx = -last[1] - 1; dx <= last[1] + 1; dx++)
                for (int dz = -last[1] - 1; dz <= last[1] + 1; dz++)
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == last[1] + 1) b.set(tx + dx, last[0] - 1, tz + dz, P.AMBER);
            // Red lamps on the lowest deck's corners, never out.
            int r = TOWER_DECKS[0][1] + 1, ry = TOWER_DECKS[0][0] + 2;
            for (int sx = -1; sx <= 1; sx += 2)
                for (int sz = -1; sz <= 1; sz += 2) b.set(tx + r * sx, ry, tz + r * sz, strip(RED, false, UP, false));
            // The light: a real beacon, red glass over it, open sky above. Never switched off.
            b.set(tx, TOWER_BEACON, tz, Blocks.BEACON.defaultBlockState());
            b.set(tx, TOWER_BEACON + 1, tz, Blocks.RED_STAINED_GLASS.defaultBlockState());
        }

        // ------------------------------------------------------------ crates, lot posts

        private static void dressing(Builder b) {
            // The build lot's corner posts, just outside its corners (the lamp on each is the state's).
            for (int x = PortSite.LOT_X0 - 1; x <= PortSite.LOT_X1 + 1; x += PortSite.LOT_X1 - PortSite.LOT_X0 + 2)
                for (int z = PortSite.LOT_Z0 - 1; z <= PortSite.LOT_Z1 + 1; z += PortSite.LOT_Z1 - PortSite.LOT_Z0 + 2) {
                    b.fill(x, 0, z, x, LOT_POST - 1, z, P.DARK);
                    b.set(x, LOT_POST, z, P.ORANGE);
                }
            // Low marker lamps along the frame: a block of amber glass over each lamp in the frame (the lamp is the state's).
            lotMarks((x, y, z) -> b.set(x, y, z, P.AMBER));
            // Materials staged for whoever builds there, all outside the lot's line: steel, plate, stone, rebar.
            int wx = PortSite.LOT_X0 - 6, sz = PortSite.LOT_Z1 + 4;
            b.fill(wx, 0, 27, wx + 1, 1, 28, P.STEEL);
            b.set(wx, 2, 27, P.STEEL);
            b.fill(wx + 2, 0, 27, wx + 2, 1, 27, P.BARS);
            b.set(wx + 2, 0, 28, P.BARS);
            b.fill(wx, 0, 31, wx + 1, 0, 33, P.WHITE);
            b.fill(wx, 1, 31, wx + 1, 1, 32, P.WHITE_SLAB);
            b.set(wx + 2, 0, 32, P.DARK_SLAB);
            b.fill(wx + 1, 0, 35, wx + 2, 0, 36, P.STONE);
            b.set(wx + 1, 1, 35, P.STONE);
            b.fill(80, 0, sz, 82, 0, sz + 1, P.GRIMY);
            b.fill(80, 1, sz, 81, 1, sz, P.ORANGE);
            b.set(83, 0, sz, P.DARK_SLAB);
            b.fill(86, 0, sz, 86, 1, sz, P.STEEL);
            b.set(87, 0, sz, P.STEEL);
            // A flatbed cart parked along the lot's south line, half loaded.
            for (int i = 0; i <= 2; i++)
                for (int j = 0; j <= 1; j++) {
                    b.set(70 + i, 0, sz + j, i == 1 ? P.GRIMY : P.DARK);
                    b.set(70 + i, 1, sz + j, i == 0 ? P.BARS : i == 2 && j == 0 ? P.STEEL : P.WHITE_SLAB);
                }
            // A fuel bowser and a few crates east of pads 1 and 3, off the kerbs, the spine and the masts.
            for (int s = -1; s <= 1; s += 2) {
                int z = s * BOWSER_Z;
                for (int i = 0; i <= 3; i++)
                    for (int j = 0; j <= 1; j++) {
                        b.set(BOWSER_X + i, 0, z + j * s, i == 0 || i == 3 ? P.DARK : P.GRIMY);
                        b.set(BOWSER_X + i, 1, z + j * s, i == 0 ? P.GLASS : i == 2 ? P.ORANGE : P.WHITE);
                        if (i > 0) b.set(BOWSER_X + i, 2, z + j * s, P.WHITE_SLAB);
                    }
                b.set(BOWSER_X + 5, 0, z - 2 * s, crate(0));
                b.set(BOWSER_X + 6, 0, z - 2 * s, crate(1));
                b.set(BOWSER_X + 5, 1, z - 2 * s, crate(2));
                b.set(BOWSER_X + 5, 0, z - 3 * s, crate(1));
            }
            // Stores by the lock (clear of the line to the door), by the blocks' doors and along the street.
            int[][] crates = {{29, 0, 5, 0}, {30, 0, 5, 1}, {29, 1, 5, 1}, {29, 0, 6, 2}, {30, 0, -5, 1}, {31, 0, -5, 0}, {30, 0, -6, 2},
                    {40, 0, -25, 0}, {41, 0, -25, 2}, {40, 1, -25, 1}, {66, 0, 3, 0}, {66, 0, 4, 1},
                    {84, 0, 1, 0}, {85, 0, 0, 1}, {85, 1, 0, 2}, {86, 0, 1, 1}, {96, 0, 0, 1}, {96, 1, 0, 0}, {97, 0, 1, 2}, {72, 0, 1, 1},
                    {76, 0, -19, 0}, {77, 0, -19, 1}, {76, 1, -19, 1}, {61, 0, 9, 1}, {61, 0, 10, 0}, {61, 1, 10, 2}};
            for (int[] c : crates) b.set(c[0], c[1], c[2], crate(c[3]));
            // A small stack off the south-west corner of each pad: clear of the plinth, the rings and the lines.
            for (PortSite.Stand s : PortSite.STANDS) {
                if (!s.pad()) continue;
                int x = s.x() - PortSite.PLINTH_HALF - 4, z = s.z() + PortSite.PLINTH_HALF + 3;
                b.set(x, 0, z, crate(0));
                b.set(x + 1, 0, z, crate(1));
                b.set(x, 1, z, crate(2));
                b.set(x, 0, z + 1, P.CASE);
            }
            // Two rovers: one parked south of the line to the lock, one by the ship's floodlights.
            rover(b, 20, 7, true);
            rover(b, -34, 19, false);
            // Four light masts beside the spine (their lamps are the state's).
            for (int z : MAST_Z) {
                b.set(MAST_X, 0, z, P.DARK);
                b.fill(MAST_X, 1, z, MAST_X, MAST_H - 1, z, P.BARS);
                b.set(MAST_X, MAST_H, z, P.DARK);
            }
        }

        /** A crate that is only a block (nothing on the apron holds things): orange, grimy or dark. */
        private static BlockState crate(int kind) {
            return kind == 0 ? P.ORANGE : kind == 1 ? P.GRIMY : P.DARK;
        }

        /** A small rover, three long (along x) and two wide: dark wheels, a white body, a glass cab at one end. */
        private static void rover(Builder b, int x, int z, boolean cabEast) {
            for (int i = 0; i <= 2; i++)
                for (int j = 0; j <= 1; j++) {
                    b.set(x + i, 0, z + j, i == 1 ? P.GRIMY : P.DARK);
                    b.set(x + i, 1, z + j, i == (cabEast ? 2 : 0) ? P.GLASS : P.WHITE);
                }
        }
    }

    // ================================================================ the state

    public static final class State implements Design {
        @Override
        public void build(Builder b) {
            drawState(b, b.variant);
        }
    }
}

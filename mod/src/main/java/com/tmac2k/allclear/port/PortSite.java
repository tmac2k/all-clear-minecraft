package com.tmac2k.allclear.port;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Lifeboat Field, Marian's surface port: every position the structure draws and the runtime uses, in
 * the port's own frame. The port is never rotated: local x is east, local z is south, and y = 0 is the
 * first free block above the apron (the apron's own blocks are at y = -1). World position = origin +
 * local. Pure numbers, no game state, so it can be unit tested.
 */
public final class PortSite {
    private PortSite() {}

    /** The design's seed: fixed, so the runtime can redraw the changing parts exactly as world generation drew them. */
    public static final long SEED = 0x4C1FEB0A7L;

    // ---------------------------------------------------------------- bounds

    public static final int APRON_X0 = -58, APRON_X1 = 100, APRON_Z0 = -52, APRON_Z1 = 52, FLOOR_Y = -1;
    /** The protected box's height range (local y). */
    public static final int BOUNDS_Y0 = -12, BOUNDS_Y1 = 60;
    /** The build lot: inside the apron's outline but the player's to build on. */
    public static final int LOT_X0 = 64, LOT_X1 = 95, LOT_Z0 = 8, LOT_Z1 = 39;
    /** Landers within this many blocks (flat distance) of the centre are braked and given a stand. */
    public static final int CENTRE_X = 21, CENTRE_Z = 0, COLUMN_RADIUS = 80;

    public static boolean inApron(int x, int z) {
        return x >= APRON_X0 && x <= APRON_X1 && z >= APRON_Z0 && z <= APRON_Z1;
    }

    public static boolean inLot(int x, int z) {
        return x >= LOT_X0 && x <= LOT_X1 && z >= LOT_Z0 && z <= LOT_Z1;
    }

    /** Inside the protected box: nothing here can be broken, placed or blown up (the garden has its own rule). */
    public static boolean inBounds(int x, int y, int z) {
        // No lid: the sky over the port is the port's too, or a bridge from the lot drops gravel on the lock.
        return inApron(x, z) && y >= BOUNDS_Y0 && !inLot(x, z);
    }

    public static boolean inColumn(double x, double z) {
        double dx = x - CENTRE_X, dz = z - CENTRE_Z;
        return dx * dx + dz * dz <= COLUMN_RADIUS * COLUMN_RADIUS;
    }

    // ---------------------------------------------------------------- stands

    /** Where a lander comes down. {@code y} is the top of the stand (what the lander rests on). */
    public record Stand(int id, int x, int y, int z, boolean pad) {}

    /** Pads 1 to 3 (on plinths, launch pad on top), then the two overflow stands on the apron. */
    public static final List<Stand> STANDS = List.of(
            new Stand(1, 0, 2, -32, true), new Stand(2, 0, 2, 0, true), new Stand(3, 0, 2, 32, true),
            new Stand(4, -24, 1, -24, false), new Stand(5, -24, 1, 24, false));
    /** Pads fill from the middle out; overflow after. */
    public static final int[] STAND_ORDER = {2, 1, 3, 4, 5};
    /** Half the plinth's width: the plinth is 15x15, one block high (y = 0), with the launch pad at y = 1. */
    public static final int PLINTH_HALF = 7;

    public static Stand stand(int id) {
        return STANDS.get(id - 1);
    }

    /** The Marian ship's stand and its gantry (west of the pads), and the returnee locker at the gantry's foot. */
    public static final int SHIP_X = -40, SHIP_Z = 0, GANTRY_X = -52, GANTRY_Z = 0;
    public static final BlockPos LOCKER = new BlockPos(-45, 1, 4);

    // ---------------------------------------------------------------- the wing

    /** The arrivals wing's shell (walls included) and the player's room inside it. */
    public static final int WING_X0 = 36, WING_X1 = 60, WING_Z0 = -6, WING_Z1 = 6;
    public static final int ROOM_X0 = 37, ROOM_X1 = 49, ROOM_Z0 = -5, ROOM_Z1 = 5, ROOM_Y1 = 3;
    /** The lock on the wing's west face: outer door, a two-block vestibule, inner door. All on z = 0. */
    public static final BlockPos OUTER_DOOR = new BlockPos(33, 0, 0), INNER_DOOR = new BlockPos(36, 0, 0);
    public static final int VESTIBULE_X0 = 34, VESTIBULE_X1 = 35;
    /** The glass between the player's room and Noor's: x = 50, z -3..3, y 1..3. The door she comes through. */
    public static final int GLASS_X = 50, GLASS_Z0 = -3, GLASS_Z1 = 3;
    public static final BlockPos SERVICE_DOOR = new BlockPos(50, 0, -5);
    public static final int NOOR_X0 = 51, NOOR_X1 = 59, NOOR_Z0 = -3, NOOR_Z1 = 3;

    public static final BlockPos INTERCOM = new BlockPos(49, 1, -4), HATCH = new BlockPos(49, 1, 4),
            BOARD = new BlockPos(41, 1, 5), MANIFEST = new BlockPos(40, 1, -5), BUNK = new BlockPos(38, 0, -5),
            CHEST = new BlockPos(37, 0, -4), BENCH = new BlockPos(37, 0, 5);
    /** The player's berth (a crew locker over the bunk's foot), and the relay screen on the north wall: x 44..46, y 1..2, facing south. */
    public static final BlockPos BERTH = new BlockPos(39, 1, -5);
    public static final int SCREEN_X0 = 44, SCREEN_Y0 = 1, SCREEN_Z = -5;
    /** The light left on: a window in the west wall beside the lock, over the bunk, and a lamp inside it. Lit only for a player whose story has ended. */
    public static final BlockPos[] WINDOW = {new BlockPos(36, 1, -4), new BlockPos(36, 2, -4), new BlockPos(36, 1, -3), new BlockPos(36, 2, -3)};
    public static final BlockPos WINDOW_LAMP = new BlockPos(37, 3, -4);

    /** The screen's six blocks: part 0 top left as you face it (looking north, so west is left). */
    public static BlockPos screen(int part) {
        return new BlockPos(SCREEN_X0 + part % 3, SCREEN_Y0 + 1 - part / 3, SCREEN_Z);
    }

    /** Noor's two posts: behind the glass, and (once the player is cleared) in the room with them. */
    public static final double[] NOOR_GLASS = {52.5, 0, 0.5}, NOOR_WING = {47.5, 0, 2.5};

    public static boolean inRoom(int x, int y, int z) {
        return x >= ROOM_X0 && x <= ROOM_X1 && z >= ROOM_Z0 && z <= ROOM_Z1 && y >= 0 && y <= ROOM_Y1;
    }

    // ---------------------------------------------------------------- domes, tower, door

    /** The garden: a three-wide connector south from the wing, then the dome. */
    public static final int CONNECTOR_X0 = 45, CONNECTOR_X1 = 47, CONNECTOR_Z0 = 6, CONNECTOR_Z1 = 10;
    public static final int GARDEN_X = 46, GARDEN_Z = 16, GARDEN_R = 5;
    public static final int COLONY_X = 78, COLONY_Z = -30, COLONY_R = 8;
    public static final int TOWER_X = 84, TOWER_Z = -8, BEACON_Y = 54;
    /** The colony door (never opens): in the cliff-like service block north of the wing, facing south. */
    public static final BlockPos COLONY_DOOR = new BlockPos(46, 0, -26);

    /** Inside the garden dome, soil layer included: the only place in the port where things can be planted. */
    public static boolean inGarden(int x, int y, int z) {
        int dx = x - GARDEN_X, dz = z - GARDEN_Z;
        if (y < FLOOR_Y || dx * dx + dz * dz > GARDEN_R * GARDEN_R + 1) return false;
        int dy = Math.max(0, y);
        return dx * dx + dy * dy + dz * dz <= GARDEN_R * GARDEN_R + GARDEN_R;
    }

    private static boolean inDome(int x, int y, int z, int cx, int cz, int r) {
        int dx = x - cx, dz = z - cz;
        return y >= 0 && dx * dx + y * y + dz * dz <= r * r + r;
    }

    // ---------------------------------------------------------------- air

    /** Boxes of breathable, warm air: {x0, y0, z0, x1, y1, z1}. The domes are added by shape. */
    private static final int[][] AIR_BOXES = {
            {33, 0, -1, 36, 2, 1},                                          // the lock, doors included
            {ROOM_X0, 0, ROOM_Z0, ROOM_X1, ROOM_Y1, ROOM_Z1},               // the player's room
            {GLASS_X, 0, -5, GLASS_X, 3, 5},                                // the glass wall and the service door
            {NOOR_X0, 0, NOOR_Z0, NOOR_X1, 3, NOOR_Z1},                     // Noor's room
            {NOOR_X0, 0, -5, NOOR_X0, 2, -4},                               // the service passage behind the door
            {CONNECTOR_X0, 0, CONNECTOR_Z0, CONNECTOR_X1, 2, CONNECTOR_Z1}, // the garden connector
    };

    /** True where the port keeps air and warmth. */
    public static boolean hasAir(int x, int y, int z) {
        for (int[] b : AIR_BOXES)
            if (x >= b[0] && x <= b[3] && y >= b[1] && y <= b[4] && z >= b[2] && z <= b[5]) return true;
        // The garden's soil layer too: its sunk water must stay warm enough not to freeze.
        if (y == FLOOR_Y) return inGarden(x, y, z);
        return inDome(x, y, z, GARDEN_X, GARDEN_Z, GARDEN_R) || inDome(x, y, z, COLONY_X, COLONY_Z, COLONY_R);
    }

    private static List<BlockPos> airCells;

    /** Every cell of air, local. A couple of thousand positions; computed once. */
    public static synchronized List<BlockPos> airCells() {
        if (airCells == null) {
            List<BlockPos> cells = new ArrayList<>();
            for (int x = 30; x <= COLONY_X + COLONY_R; x++)
                for (int z = COLONY_Z - COLONY_R; z <= GARDEN_Z + GARDEN_R; z++)
                    for (int y = FLOOR_Y; y <= COLONY_R; y++)
                        if (hasAir(x, y, z)) cells.add(new BlockPos(x, y, z));
            airCells = List.copyOf(cells);
        }
        return airCells;
    }

    // ---------------------------------------------------------------- state

    /** The world states the port can be in. */
    public static final int PREP = 0, HOLDING = 1, LAUNCHED = 2;
    /** Completed requests at which the colony's ledger reaches each stage (1 to 5). */
    public static final int[] STAGE_AT = {3, 8, 15, 25, 40};

    /** The number the {@code port_state} design is drawn with: the world state plus three times the ledger stage. */
    public static int stateNumber(int state, int stage) {
        return state + 3 * stage;
    }

    public static int stateOf(int number) {
        return Math.floorMod(number, 3);
    }

    public static int stageOf(int number) {
        return Math.max(0, Math.min(STAGE_AT.length, number / 3));
    }

    /** The ledger stage (0 to 5) for a count of completed requests. */
    public static int stageFor(int completed) {
        int stage = 0;
        for (int at : STAGE_AT) if (completed >= at) stage++;
        return stage;
    }
}

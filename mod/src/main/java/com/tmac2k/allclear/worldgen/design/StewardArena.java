package com.tmac2k.allclear.worldgen.design;

/**
 * Polish plan D (docs/steward-boss.md): the hex hall as STEWARD's arena, in the facility's local frame (the
 * same frame as {@link Facility}; y 0 is the hall's floor). Plain numbers with no game classes, so the fight
 * and the unit tests read the same layout without loading the block registry.
 */
public final class StewardArena {
    /** The hall's floor box (inclusive), matching {@code Facility.HEX_HALL}; the hex lattice is the wall at z 34. */
    public static final int X0 = -34, X1 = 5, Z0 = 18, Z1 = 33, H = 28;

    /** The plane just outside the hall's south side, where its doorways are sealed for the fight, and their height. */
    public static final int SEAL_Z = Z0 - 1, SEAL_H = 6;

    /**
     * Cover raised for the fight: {x, z, height} of 2x2 hex pillars (x to x+1, z to z+1), staggered in three rows
     * across the hall so no row hides the wall entirely and the floor pulses still have room to land. The row near
     * z 30 is the one to duck behind when the core's bolts come.
     */
    public static final int[][] COVER = {
            {-30, 23, 2}, {-22, 27, 3}, {-14, 23, 2}, {-6, 27, 3}, {4, 23, 2},   // clear of the processional on x 0
            {-26, 30, 2}, {-18, 30, 3}, {-10, 30, 2},
    };

    /** Whether local (x, y, z) is inside the hall's air (the fight's box). */
    public static boolean inHall(double x, double y, double z) {
        return x >= X0 && x < X1 + 1 && z >= Z0 && z < Z1 + 1 && y >= 0 && y < H;
    }

    private StewardArena() {}
}

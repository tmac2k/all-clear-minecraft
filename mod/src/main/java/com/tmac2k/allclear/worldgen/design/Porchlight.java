package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SmokerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jetbrains.annotations.Nullable;

/**
 * The Porchlight: the Pilgrim's uncrewed cargo stage, holding above the clouds (Line of Sight pitch, slice A).
 * A hull 288 long, 56 wide and 37 high with three decks, a hangar in the bow that spans the upper two, an
 * airlock between the hangar and the spine, and four room bays a side on each deck. Only the arrival rooms are
 * dressed (commons, quarters, suit room, refuge, the hangar overlook); the rest are sealed behind dark doors
 * until their deck wakes.
 *
 * <p>Local frame: x runs along the ship, bow (the hangar mouth) at +x; y 0 is the keel; z is the beam.
 *
 * <p>The design never writes air: the sky up there is empty, so a chunk drawn late (an old world) loses nothing,
 * and whatever a player has built aboard is left alone. Only the lights change after the first draw, and only
 * where a light of ours still stands ({@link #LIGHTS_ONLY}).
 *
 * <p>Variant: bits 0-3 the wake stage (0 asleep, {@link #AWAKE} everything released on arrival), bits 4-9 the six
 * bunk lamps, bit 30 a lights-only pass.
 */
public final class Porchlight implements Design {
    public static final String NAME = "porchlight";
    /** Hull extent. */
    public static final int X0 = -144, X1 = 143, Z0 = -28, Z1 = 27, TOP = 36;
    /** Everything drawn, pods, engines and mast included. */
    public static final int MIN_X = -160, MAX_X = 158, MIN_Z = -46, MAX_Z = 45, MAX_Y = 56;
    /** Deck floors. */
    public static final int DECK0 = 0, DECK1 = 12, DECK2 = 24;
    /** The hangar: its aft bulkhead and its mouth in the bow. */
    public static final int HANGAR_X = 72, MOUTH_Z0 = -16, MOUTH_Z1 = 15, MOUTH_Y0 = 13, MOUTH_Y1 = 31;
    /** The airlock chamber between the two bulkheads, on deck 1. */
    public static final int INNER_X = 64, OUTER_X = 71, LOCK_Z0 = -3, LOCK_Z1 = 2;
    /** The two hatches: cells z -1..0, three high from the deck. */
    public static final int HATCH_Z0 = -1, HATCH_Z1 = 0, HATCH_Y0 = DECK1 + 1, HATCH_Y1 = DECK1 + 3;
    /** The cradle on the hangar deck, waiting for the Pilgrim. */
    public static final int CRADLE_X0 = 92, CRADLE_X1 = 124, CRADLE_Z0 = -9, CRADLE_Z1 = 8;
    /** Bay edges (bulkheads) aft to bow; rooms sit between them either side of the spine. */
    public static final int[] BAYS = {-136, -88, -40, 8, 56};
    /** The spine corridor. */
    static final int SPINE_Z0 = -3, SPINE_Z1 = 2;
    /** Where the two ladders run, against the inner bulkhead. */
    public static final int LADDER_X = 63, LADDER_ZA = -6, LADDER_ZB = 5;

    public static final int AWAKE = 8, STAGE_MASK = 0xF, LAMP_SHIFT = 4, LIGHTS_ONLY = 1 << 30;
    /** Bunks along the quarters' outer wall: the player's first, then the five crew. */
    public static final String[] BUNKS = {"SURVEY", "ADEYEMI", "VOSS", "CASTILLO", "MORI", "HADDAD"};
    public static final int BUNK_X0 = 13, BUNK_STEP = 7;
    /** The long edges are cut back at 45 degrees over this many blocks: an eight-sided section, not a brick. */
    static final int CHAMFER = 5;
    /** Clear height of a room or the spine; the ceiling plate is the cell above. */
    static final int ROOM_H = 5;

    private static final BlockState WHITE = ModBlocks.HULL_PLATE.get().defaultBlockState();
    private static final BlockState DARK = ModBlocks.HULL_PLATE_DARK.get().defaultBlockState();
    private static final BlockState ORANGE = ModBlocks.HULL_PLATE_ORANGE.get().defaultBlockState();
    /** Deck floors are full blocks: the thin hull panel leaves furniture floating and a hatch you can see through. */
    private static final BlockState PANEL = ModBlocks.HULL_PLATE.get().defaultBlockState();
    private static final BlockState PANEL_DARK = ModBlocks.HULL_PLATE_DARK.get().defaultBlockState();
    private static final BlockState GLASS = Blocks.GLASS.defaultBlockState();
    private static final BlockState BARREL = Blocks.BARREL.defaultBlockState();
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();
    /** A light that is on, and the dark fitting that stands in the same cell while its deck sleeps. */
    public static final BlockState LIT = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    public static final BlockState UNLIT = Blocks.GRAY_CONCRETE.defaultBlockState();
    /** A shut hatch (the airlock swaps these for air). */
    public static final BlockState HATCH = Blocks.ORANGE_CONCRETE.defaultBlockState();

    /** More of the variant: the survey pilot has signed the crew board; their bunk lamp is switched off; a request to board waits. */
    public static final int SIGNED = 1 << 10, LAMP_OFF = 1 << 11, REQUEST = 1 << 12;
    /** The crew board on the bulkhead facing the inner hatch: six names along z from here, a lamp over each. */
    public static final int BOARD_X = 57, BOARD_Z0 = 4, BOARD_Y = DECK1 + 2;
    /** The two buttons in the overlook that answer a request to board. */
    public static final int ANSWER_X = INNER_X + 1, ANSWER_Y = DECK2 + 2, DECLINE_Z = 5, ADMIT_Z = 7;

    /**
     * Slice B. Bits 13-17 of the variant: the decks the five mission objectives have opened. Bit 18: the lighter
     * is berthed in the hangar.
     */
    public static final int DECK_SHIFT = 13, LIGHTER_HERE = 1 << 18;
    /** Bits 19-23: the opened decks whose lights have come on (a moment after their doors). */
    public static final int LIT_SHIFT = 19;
    /** A sealed door: the ship swaps these for air when the deck behind it opens. */
    public static final BlockState SEAL = Blocks.BLACK_CONCRETE.defaultBlockState();
    /** What a sealed doorway on the decks looks like: a steel door with a dark window across it. (The lighter keeps the plain seal.) */
    public static BlockState door(int y) {
        return (y > DECK2 ? y - DECK2 : y - DECK1) == 2 ? Blocks.TINTED_GLASS.defaultBlockState() : Blocks.IRON_BLOCK.defaultBlockState();
    }

    /** Always set in the variant: a ship drawn when the doors were plain black blocks gets its doors changed once. */
    public static final int STEEL_DOORS = 1 << 24;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** The lighter's berth on the hangar deck: a five by five pod, its door toward the centre line. */
    public static final int LIGHTER_X = 80, LIGHTER_Z = 10;

    /** Which objective (1-5) opens the rooms of this bay on this deck; 0 for the arrival bay (open) and deck 0 (never). */
    public static int section(int bay, int floor) {
        if (floor == DECK0 || bay >= 3) return 0;
        if (bay == 2) return 1;
        if (bay == 1) return floor == DECK1 ? 2 : 3;
        return floor == DECK2 ? 4 : 5;
    }

    public static boolean open(int variant, int section) {
        return (variant >> (DECK_SHIFT + section - 1) & 1) != 0;
    }

    /** What a switched cell (a light or a sealed door) should hold now. */
    public static BlockState state(int zone, int y, int variant) {
        if (zone >= 60) return open(variant, zone - 60) ? AIR : door(y);
        return lit(zone, variant) ? LIT : UNLIT;
    }

    /** Whether this cell still holds what the ship put there. */
    public static boolean ours(int zone, int y, BlockState s) {
        return zone >= 60 ? s == door(y) || s == SEAL : s == LIT || s == UNLIT;
    }

    /** Whether a block is one of the states the ship switches: anything else in such a cell is somebody's. */
    public static boolean ours(BlockState s) {
        return s == LIT || s == UNLIT || s == SEAL;
    }

    /** The lighter: a pad, four walls with a door and two ports, a roof with a lamp in it. Null inside. */
    @Nullable
    public static BlockState lighterShell(int dx, int dy, int dz) {
        if (dy == 0) return ORANGE;
        boolean wall = dx == 0 || dx == 4 || dz == 0 || dz == 4;
        if (dy == 4) return DARK;
        if (!wall) return null;
        if (dz == 0 && dx == 2 && dy <= 2) return null;                          // the door
        if ((dx == 0 || dx == 4) && (dz == 0 || dz == 4)) return DARK;
        if (dy == 2 && (dx == 0 || dx == 4) && dz == 2) return GLASS;
        return dy == 3 ? ORANGE : WHITE;
    }

    public static int variant(int stage, int lamps) {
        return (stage & STAGE_MASK) | (lamps & 0x3F) << LAMP_SHIFT;
    }

    @Override
    public void build(Builder b) {
        boolean lightsOnly = (b.variant & LIGHTS_ONLY) != 0;
        int stage = b.variant & STAGE_MASK, lamps = b.variant >> LAMP_SHIFT & 0x3F;
        for (int x = MIN_X; x <= MAX_X; x++)
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                if (!b.columnInChunk(x, z)) continue;
                for (int y = 0; y <= MAX_Y; y++) {
                    int zone = lightZone(x, y, z);
                    if (zone >= 0) {
                        BlockState want = state(zone, y, b.variant), now = b.get(x, y, z);
                        if (now != want && (ours(zone, y, now) || !lightsOnly && now.isAir())) b.set(x, y, z, want);
                        continue;
                    }
                    if (lightsOnly) continue;
                    BlockState s = at(x, y, z);
                    // Only into air (or over our own hatch): whatever already stands up here is somebody's.
                    if (s != null) {
                        BlockState now = b.get(x, y, z);
                        if (now.isAir() || now == HATCH) b.set(x, y, z, s);
                    }
                }
            }
        if (!lightsOnly) dress(b);
    }

    // ---------------------------------------------------------------- lights

    /**
     * Zones: 0-3 the hangar from the mouth inward, 4 the airlock, 5 the corridors, 6 the arrival rooms, 10+ the bunk
     * lamps, 20 the beacons, 30+ the crew board's lamps, 40 the lamp that says a request to board is waiting.
     */
    public static boolean lit(int zone, int variant) {
        int stage = variant & STAGE_MASK, lamps = variant >> LAMP_SHIFT & 0x3F;
        if (zone >= 50) return (variant >> (LIT_SHIFT + zone - 51) & 1) != 0;
        if (zone == 41) return (variant & LIGHTER_HERE) != 0;
        if (zone == 40) return (variant & REQUEST) != 0;
        if (zone == 30) return (variant & SIGNED) != 0;
        if (zone > 30) return (lamps >> (zone - 30) & 1) != 0;
        if (zone == 20) return true;
        if (zone == 10) return stage >= AWAKE && (variant & LAMP_OFF) == 0;
        if (zone > 10) return (lamps >> (zone - 10) & 1) != 0;
        return stage >= zone + 1;
    }

    /** Which light zone this cell belongs to, or -1 if it isn't a light. */
    public static int lightZone(int x, int y, int z) {
        // Beacons: the mast head in the bow and the three tower tops. Always on: this is the amber light.
        if (y == MAX_Y && x == 120 && z == 0) return 20;
        if (y == 15 && x == MAX_X && (z == -22 || z == 21)) return 20;                          // the two guide arms
        // Lamps round the hangar mouth, and one over the airlock door: the lights somebody left on.
        if (x == X1 && (z == MOUTH_Z0 - 1 || z == MOUTH_Z1 + 1) && (y == 15 || y == 22 || y == 29)) return 20;
        if (x == X1 && y == MOUTH_Y1 + 1 && (z == -11 || z == -1 || z == 0 || z == 10)) return 20;
        if (x == PORCH_X && y == DECK1 + 5 && (z == -1 || z == 0)) return 20;
        if (y == 49 && Math.floorMod(z, 2) == 0 && z >= -1 && z <= 0 && (x == -112 || x == -40 || x == 32)) return 20;
        if (x < X0 || x > X1 || z <= Z0 || z >= Z1 || y <= 0 || y >= TOP) return -1;
        // Bunk lamps, on a pedestal by each bunk's head.
        if (y == DECK2 + 2 && z == Z1 - 1) {
            for (int i = 0; i < BUNKS.length; i++) if (x == BUNK_X0 + i * BUNK_STEP - 2) return 10 + i;
        }
        if (x == BAYS[4] && y == BOARD_Y + 1 && z >= BOARD_Z0 && z < BOARD_Z0 + BUNKS.length) return 30 + z - BOARD_Z0;   // the crew board
        if (x == BAYS[4] && y == BOARD_Y + 3 && z >= BOARD_Z0 - 1 && z <= BOARD_Z0 + BUNKS.length && (z - BOARD_Z0) % 2 != 0) return 20;   // the board is always lit
        if (x == INNER_X && y == ANSWER_Y + 2 && z == (DECLINE_Z + ADMIT_Z) / 2) return 40;                                    // a request waits
        if (x > HANGAR_X) {
            if (x == LIGHTER_X + 2 && y == DECK1 + 4 && z == LIGHTER_Z + 2) return 41;                 // the lighter is berthed
            if (x >= LIGHTER_X && x <= LIGHTER_X + 4 && z >= LIGHTER_Z && z <= LIGHTER_Z + 4 && y <= DECK1 + 4) return -1;
            if (y == TOP - 1 && Math.floorMod(x, 12) == 6 && Math.floorMod(z, 12) == 6) return Math.min(3, (X1 - x) / 18);
            if (y == DECK1 + 5 && (z == Z0 + 1 || z == Z1 - 1) && Math.floorMod(x, 12) == 6) return Math.min(3, (X1 - x) / 18);   // wall lights
            if (y == DECK1 && (z == -3 || z == 2) && Math.floorMod(x, 6) == 0 && x < 140) return Math.min(3, (X1 - x) / 18);       // the approach, in the floor
            if (y == DECK1 && z == 16 && (x == 76 || x == 80 || x == 84)) return Math.min(3, (X1 - x) / 18);                        // in the floor before the six ground cases
            if (y == DECK1 + 13 && (x == 90 || x == 126) && (z == -12 || z == 11)) return Math.min(3, (X1 - x) / 18);                // under the gantry arches
            return -1;
        }
        if (x > INNER_X && x < OUTER_X) {
            if (y == DECK1 + 5 && x == 67 && z == 0) return 4;                                  // the chamber
            if (y == TOP - 1 && (x == 67 || x == 68) && Math.floorMod(z, 6) == 0 && Math.abs(z) <= 6) return 6;   // the overlook
            return -1;
        }
        if (x >= INNER_X) return -1;
        if (x > BAYS[4]) {                                                                         // the cross corridor: full height
            boolean top = y == DECK2 - 1 || y == TOP - 1;
            return top && Math.floorMod(z, 8) == 0 && x == 60 ? 5 : -1;
        }
        if (x <= BAYS[3] && x >= BAYS[0]) {
            // Aft of the arrival bay: every door is sealed (zones 60+) and every light dark (50+) until its objective.
            int floor = y > DECK2 ? DECK2 : y > DECK1 ? DECK1 : DECK0, h = y - floor;
            if (floor == DECK0) return -1;
            boolean doorH = h >= 1 && h <= 3;
            if (doorH && (z == -1 || z == 0)) {
                if (x == BAYS[3]) return 61;
                if (x == BAYS[2]) return floor == DECK1 ? 62 : 63;
                if (x == BAYS[1]) return floor == DECK2 ? 64 : 65;
            }
            if (x == BAYS[0] || x == BAYS[1] || x == BAYS[2] || x == BAYS[3]) return -1;
            int bay = bay(x), s = section(bay, floor);
            if (doorH && (z == SPINE_Z0 - 1 || z == SPINE_Z1 + 1) && (x == BAYS[bay] + 24 || x == BAYS[bay] + 25)) return 60 + s;
            if (h == ROOM_H + 1) {
                if (z >= SPINE_Z0 && z <= SPINE_Z1) return z == 0 && Math.floorMod(x, 6) == 0 ? 50 + s : -1;
                return Math.floorMod(x, 8) == 0 && Math.floorMod(z, 8) == 0 ? 50 + s : -1;
            }
            return -1;
        }
        if (y != DECK1 + ROOM_H + 1 && y != DECK2 + ROOM_H + 1) return -1;                          // deck 0 sleeps
        boolean spine = z >= SPINE_Z0 && z <= SPINE_Z1;
        if (spine) return z == 0 && Math.floorMod(x, 6) == 0 && x > BAYS[3] ? 5 : -1;             // the spine, bow bay only
        // The bunk room has no ceiling lights: one by its door, and after that the lamps by the bunks.
        if (y == DECK2 + ROOM_H + 1 && z > 12) return x == 44 && z == 15 ? 6 : -1;
        if (x > BAYS[3] && x < BAYS[4] && Math.floorMod(x, 8) == 0 && Math.floorMod(z, 8) == 0) return 6;   // the arrival rooms
        return -1;
    }

    // ---------------------------------------------------------------- the hull, cell by cell

    /** How far the side wall stands in from the full beam at this height. */
    public static int inset(int y) {
        return Math.max(0, Math.max(CHAMFER - y, y - (TOP - CHAMFER)));
    }

    /** What stands in this cell, or null for nothing (air is never written). */
    @Nullable
    public static BlockState at(int x, int y, int z) {
        boolean inHull = x >= X0 && x <= X1 && z >= Z0 && z <= Z1 && y >= 0 && y <= TOP;
        if (!inHull) return outside(x, y, z);
        int in = inset(y), lo = Z0 + in, hi = Z1 - in;
        if (z < lo || z > hi) return collar(x) && (z == lo - 1 || z == hi + 1) ? DARK : null;
        boolean side = z == lo || z == hi;
        if (x == X1) {
            if (z >= MOUTH_Z0 && z <= MOUTH_Z1 && y >= MOUTH_Y0 && y <= MOUTH_Y1) return null;    // the mouth
            boolean frame = z >= MOUTH_Z0 - 1 && z <= MOUTH_Z1 + 1 && y >= MOUTH_Y0 - 1 && y <= MOUTH_Y1 + 1;
            return frame ? ORANGE : y < CHAMFER ? DARK : WHITE;
        }
        if (x == X0) return DARK;
        if (y == 0) return DARK;
        if (y == TOP) return collar(x) ? DARK : WHITE;
        if (side) {
            if (collar(x)) return DARK;
            if (y < CHAMFER) return DARK;                                                           // a dark belly
            if (in == 0) {
                // Windows: the commons' long window to port, a porthole in each bunk alcove to starboard, and a row
                // of ports along deck 2 the rest of the way aft.
                if (z == Z0 && x >= 33 && x <= 53 && y >= DECK2 + 2 && y <= DECK2 + 4) return GLASS;
                if (z == Z1 && x >= 10 && x <= 54 && Math.floorMod(x - BUNK_X0, BUNK_STEP) == 3 && y >= DECK2 + 2 && y <= DECK2 + 3) return GLASS;
                if (x > BAYS[0] + 3 && x < BAYS[3] - 3 && Math.floorMod(x, 6) < 2 && y >= DECK2 + 4 && y <= DECK2 + 5) return GLASS;
                // The name, on both sides of the hangar, read from outside.
                if (y >= NAME_Y && y < NAME_Y + 7 && x >= NAME_X && x < NAME_X + 60 && letter(z == Z1 ? x - NAME_X : NAME_X + 59 - x, NAME_Y + 6 - y)) return DARK;
            }
            return y == 18 ? ORANGE : WHITE;
        }
        return x >= HANGAR_X ? hangar(x, y, z) : x >= INNER_X ? lock(x, y, z) : decks(x, y, z);
    }

    private static boolean collar(int x) {
        for (int e : BAYS) if (x >= e - 1 && x <= e + 2) return true;
        return false;
    }

    static final int NAME_X = 76, NAME_Y = 5;
    private static final String[][] FONT = {
        {"####.", "#...#", "#...#", "####.", "#....", "#....", "#...."},   // P
        {".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."},   // O
        {"####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"},   // R
        {".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."},   // C
        {"#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"},   // H
        {"#....", "#....", "#....", "#....", "#....", "#....", "#####"},   // L
        {"#####", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"},   // I
        {".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".###."},   // G
        {"#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."},   // T
    };
    /** PORCHLIGHT, as indexes into {@link #FONT}. */
    private static final int[] NAME_GLYPHS = {0, 1, 2, 3, 4, 5, 6, 7, 4, 8};

    /** Whether the name has a stroke at this column (0-59, left to right as read) and row (0-6, top down). */
    static boolean letter(int col, int row) {
        int c = col % 6;
        return c < 5 && FONT[NAME_GLYPHS[col / 6]][row].charAt(c) == '#';
    }

    /** 0 outside the box, 1 inside it, 2 on its shell. */
    private static int box(int x, int y, int z, int x0, int x1, int y0, int y1, int z0, int z1) {
        if (x < x0 || x > x1 || y < y0 || y > y1 || z < z0 || z > z1) return 0;
        return x == x0 || x == x1 || y == y0 || y == y1 || z == z0 || z == z1 ? 2 : 1;
    }

    /** A cargo pod's cell: 26 long with a gap of 6 to the next, 8 deep, its outer corners cut back. */
    private static boolean pod(int x, int y, int d) {
        if (d < 1) return true;                                          // the hull behind it
        if (d > 8 || x < -120 || x > 39 || Math.floorMod(x + 120, 32) > 25) return false;
        int cut = Math.max(0, d - 5);
        return y >= 6 + cut && y <= 22 - cut;
    }

    /** Collars, pods, radiators, the bridge, towers, the mast, the engines and the guide arms: the silhouette. */
    @Nullable
    private static BlockState outside(int x, int y, int z) {
        boolean overHull = x >= X0 && x <= X1;
        // Collars stand one block proud of the hull.
        if (overHull && collar(x)) {
            if ((z == Z0 - 1 || z == Z1 + 1) && y >= CHAMFER && y <= TOP - CHAMFER) return DARK;
            if (y == TOP + 1 && z >= Z0 + CHAMFER && z <= Z1 - CHAMFER) return DARK;
        }
        // Cargo pods along the waist, below the deck 2 windows, and the struts between them.
        if (overHull && (z < Z0 || z > Z1) && y <= 22) {
            int d = z < Z0 ? Z0 - z : z - Z1;
            if (pod(x, y, d)) {
                boolean shell = !pod(x - 1, y, d) || !pod(x + 1, y, d) || !pod(x, y - 1, d) || !pod(x, y + 1, d) || !pod(x, y, d + 1);
                if (!shell) return null;
                int seg = Math.floorMod(x + 120, 32);
                return seg == 0 || seg == 25 ? DARK : seg == 12 || seg == 13 ? ORANGE : WHITE;
            }
            if (d <= 3 && y >= 13 && y <= 15 && x > -120 && x < 39) return DARK;
        }
        if (y > TOP) {
            // The bridge over the arrival rooms: two tiers, a band of glass round the front of each.
            int lower = box(x, y, z, 14, 50, TOP + 1, TOP + 6, -14, 13);
            if (lower == 2) return y >= TOP + 3 && y <= TOP + 4 && x >= 30 && (x == 50 ? z > -14 && z < 13 : x < 50 && Math.floorMod(x, 4) != 0) ? GLASS : y == TOP + 6 ? DARK : WHITE;
            if (lower == 1) return null;
            int upper = box(x, y, z, 20, 40, TOP + 7, TOP + 10, -8, 7);
            if (upper == 2) return y >= TOP + 8 && y <= TOP + 9 && x == 40 && z > -8 && z < 7 ? GLASS : y == TOP + 10 ? ORANGE : DARK;
            if (upper == 1) return null;
            if (x == 32 && z == 0 && y <= 48) return DARK;                                         // its beacon post
            // Two sensor towers aft.
            for (int c : new int[]{-112, -40}) {
                int t = box(x, y, z, c - 3, c + 2, TOP + 1, 48, -3, 2);
                if (t == 2) return y == 44 ? ORANGE : DARK;
                if (t == 1) return null;
            }
            // The mast in the bow.
            if (x == 120 && z == 0 && y < MAX_Y) return DARK;
            // Radiators: two long panels rising off the aft shoulders.
            if (x >= -140 && x <= -100) {
                int k = z < 0 ? Z0 + CHAMFER - z : z - (Z1 - CHAMFER);
                if (k >= 0 && k <= 23 && y == TOP + 1 + k / 2)
                    return k == 23 ? ORANGE : x == -140 || x == -100 || Math.floorMod(x, 8) == 4 ? WHITE : DARK;
            }
            // A ridge down the roof's centreline.
            if (y == TOP + 1 && z >= -2 && z <= 1 && x >= -130 && x <= 130) return DARK;
            return null;
        }
        // Aft: a thrust plate and four engine bells.
        if (x < X0) {
            if (x >= X0 - 2) return z >= -19 && z <= 18 && y >= 4 && y <= 32 ? DARK : null;
            double r = 3.5 + (X0 - 3 - x) * 0.23;
            double dz = Math.abs(z + 0.5) - 10.5, dy = y + 0.5 - (y < 18 ? 12 : 25);
            double dist = Math.sqrt(dz * dz + dy * dy);
            if (dist >= r) return null;
            if (dist >= r - 1) return x == MIN_X ? ORANGE : DARK;
            return x == X0 - 3 ? ORANGE : null;                                                     // the throat
        }
        // Bow: two guide arms flanking the mouth, a light on each tip.
        if (x > X1) {
            int dx = x - X1;
            boolean arm = z >= -24 && z <= -21 || z >= 20 && z <= 23;
            if (arm && y >= 14 && y <= 20 - dx / 3) return dx == 15 ? ORANGE : y == 14 ? DARK : WHITE;
        }
        return null;
    }

    /** The hangar: one room from deck 1 to the roof; the space under its floor is sealed. */
    @Nullable
    private static BlockState hangar(int x, int y, int z) {
        if (x == HANGAR_X) return y > DECK1 ? null : y == DECK1 ? PANEL_DARK : DARK;   // the bulkhead itself is at OUTER_X
        if (y < DECK1) return null;
        if (x >= LIGHTER_X && x <= LIGHTER_X + 4 && z >= LIGHTER_Z && z <= LIGHTER_Z + 4 && y <= DECK1 + 4) return lighterShell(x - LIGHTER_X, y - DECK1, z - LIGHTER_Z);
        boolean inX = x >= CRADLE_X0 && x <= CRADLE_X1, inZ = z >= CRADLE_Z0 && z <= CRADLE_Z1;
        if (y == DECK1) {
            if (inX && inZ && (x == CRADLE_X0 || x == CRADLE_X1 || z == CRADLE_Z0 || z == CRADLE_Z1)) return ORANGE;
            if (x > CRADLE_X1 + 3 && x < 140 && (z == -1 || z == 0) && Math.floorMod(x, 4) < 2) return WHITE;   // the approach line
            if (x < CRADLE_X0 - 1 && (z == -1 || z == 0)) return ORANGE;                              // and the way to the door
            if (x >= 140) return Math.floorMod(z, 4) < 2 ? ORANGE : PANEL_DARK;                 // the sill
            return PANEL_DARK;
        }
        int h = y - DECK1, in = inset(y);
        // Ribs up the walls and across the roof.
        if (Math.floorMod(x, 12) == 0 && (z == Z0 + in + 1 || z == Z1 - in - 1 || y == TOP - 1)) return DARK;
        // The cradle: two rails, four saddles, a clamp arm at each end of every saddle.
        if (inX) {
            boolean saddle = Math.floorMod(x - CRADLE_X0, 8) == 4;
            if (h == 1 && (z == -5 || z == 4)) return WHITE;
            if (saddle) {
                if (h == 1 && inZ) return WHITE;
                if ((z == CRADLE_Z0 || z == CRADLE_Z1) && h <= 5) return DARK;
                if ((z == CRADLE_Z0 + 1 || z == CRADLE_Z1 - 1) && h == 5) return ORANGE;
            }
        }
        // The gantry over it: two arches, a beam down each side, chains off the beams.
        if (x == 90 || x == 126) {
            if ((z == -13 || z == 12) && h <= 13) return h <= 2 ? ORANGE : DARK;
            if (h == 14 && z >= -13 && z <= 12) return z == -13 || z == 12 ? DARK : ORANGE;
        }
        if (h == 14 && (z == -13 || z == 12) && x > 90 && x < 126) return DARK;
        if ((z == -13 || z == 12) && (x == 100 || x == 108 || x == 116) && h >= 10 && h <= 13) return CHAIN;
        // The porch: a canopy over the airlock door, on two posts.
        if (x > HANGAR_X && x <= PORCH_X + 1 && z >= -5 && z <= 4) {
            if (h == 6) return ORANGE;
            if (x == PORCH_X + 1 && (z == -5 || z == 4) && h <= 5) return DARK;
        }
        // Stores stacked against both walls by the airlock.
        if (x >= 75 && x <= 89 && (z >= -26 && z <= -21 || z >= 20 && z <= 25) && Math.floorMod(x, 3) != 2 && Math.floorMod(z, 3) != 2) {
            int stack = Math.floorDiv(x, 3) * 5 + Math.floorDiv(z, 3) * 3;
            if (h <= Math.floorMod(stack, 4)) {
                int kind = Math.floorMod(stack + h, 5);
                return kind == 0 ? ORANGE : kind < 3 ? DARK : BARREL;
            }
        }
        return null;
    }

    /** Between the two bulkheads: the airlock chamber on deck 1 and the hangar overlook on deck 2; the rest is solid. */
    @Nullable
    private static BlockState lock(int x, int y, int z) {
        boolean hatchCell = z >= HATCH_Z0 && z <= HATCH_Z1 && y >= HATCH_Y0 && y <= HATCH_Y1;
        if (x == INNER_X || x == OUTER_X) {
            if (hatchCell) return HATCH;
            if (x == INNER_X && z >= HATCH_Z0 && z <= HATCH_Z1 && y >= DECK2 + 1 && y <= DECK2 + 3) return null;   // the overlook's door
            if (x == OUTER_X && z >= -7 && z <= 6 && y >= DECK2 + 2 && y <= DECK2 + 7) return GLASS;               // and its window
            if (x == OUTER_X && hatchRim(y, z)) return ORANGE;
            return x == OUTER_X && y > DECK1 ? WHITE : DARK;
        }
        // The chamber.
        if (z >= LOCK_Z0 && z <= LOCK_Z1 && y > DECK1 && y <= DECK1 + 5) return null;
        // The overlook.
        if (z >= -8 && z <= 7 && y > DECK2 && y < TOP - 1) return null;
        if (y == DECK2 && z >= -8 && z <= 7) return PANEL;
        if (y == DECK1 && z >= LOCK_Z0 && z <= LOCK_Z1) return PANEL;
        return y > DECK1 && y <= DECK1 + 6 && z >= LOCK_Z0 - 1 && z <= LOCK_Z1 + 1 ? WHITE : DARK;
    }

    private static boolean hatchRim(int y, int z) {
        return z >= HATCH_Z0 - 1 && z <= HATCH_Z1 + 1 && y >= HATCH_Y0 - 1 && y <= HATCH_Y1 + 1;
    }

    /** The three decks aft of the airlock: floors, the spine, the cross corridor, bay bulkheads, room doors and walls. */
    @Nullable
    private static BlockState decks(int x, int y, int z) {
        boolean ladder = x == LADDER_X && (z == LADDER_ZA || z == LADDER_ZB);
        if (ladder) return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
        // Out of the airlock, an orange line on the deck: straight on to the spine, and across to both ladders.
        if (y == DECK1 && x > BAYS[4] && (z == -1 || z == 0 || x == LADDER_X - 1 && z >= LADDER_ZA && z <= LADDER_ZB)) return ORANGE;
        if (y == DECK1 || y == DECK2) return PANEL;
        if (x < BAYS[0]) return DARK;                                   // aft of the last bay: machinery, sealed
        if (x > BAYS[4]) return null;                                   // the cross corridor, open to the deck above
        int floor = y > DECK2 ? DECK2 : y > DECK1 ? DECK1 : DECK0;
        int h = y - floor;
        boolean spine = z >= SPINE_Z0 && z <= SPINE_Z1;
        for (int e : BAYS) if (x == e) return spine && e == BAYS[4] && h <= ROOM_H ? null : DARK;   // the spine is shut aft of the arrival bay
        // Rooms and the spine are five high under a ceiling plate; the space above it carries the ship's runs.
        if (h > ROOM_H + 1) return null;
        if (h == ROOM_H + 1) return WHITE;
        int bay = bay(x);
        if (z == SPINE_Z0 - 1 || z == SPINE_Z1 + 1) {
            int mid = bay == 3 ? DOOR_X : BAYS[bay] + 24;
            if ((x == mid || x == mid + 1) && h <= 3) return awake(bay, floor, z < 0) ? null : DARK;   // a sealed room: a dark door that doesn't open
            if ((x == mid || x == mid + 1) && h == 4) return floor != DECK0 ? ORANGE : DARK;
            if (Math.floorMod(x, 6) == 3) return DARK;                                            // ribs
            return h == 1 ? PANEL_DARK : h == 3 && bay == 3 ? ORANGE : WHITE;
        }
        return bay == 3 && floor != DECK0 && !spine ? room(x, h, z, floor) : null;   // the spine runs clear through every bay
    }

    /** Walls inside the arrival bay: each room is the bow half of its quarter; the quarters keep the whole length. */
    @Nullable
    private static BlockState room(int x, int h, int z, int floor) {
        boolean quarters = floor == DECK2 && z > 0;
        if (x == ROOM_X - 1 && !quarters) return WHITE;
        if (quarters) {
            // A vestibule inside the door, then the bunk room: an alcove for each bunk along the hull.
            if (z == 12) return x >= DOOR_X - 1 && x <= DOOR_X + 2 && h <= 3 ? null : WHITE;
            if (z < 12) return x == DOOR_X - 6 || x == DOOR_X + 7 ? WHITE : null;
            if (z >= 19 && x >= 10 && x <= 52 && Math.floorMod(x - BUNK_X0, BUNK_STEP) == 4) return WHITE;
        }
        return null;
    }

    /** Where the port rooms and the refuge begin; aft of it their bay is shut. */
    public static final int ROOM_X = 31;
    /** The arrival bay's four doors off the spine (two cells, this and the next), and the porch lamp's line in the hangar. */
    static final int DOOR_X = 43, PORCH_X = 75;

    private static int bay(int x) {
        for (int i = BAYS.length - 2; i >= 0; i--) if (x > BAYS[i]) return i;
        return 0;
    }

    /** Slice A: the four rooms of the bow bay on decks 1 and 2 are open from the start; the lights wait for the wake. */
    private static boolean awake(int bay, int floor, boolean port) {
        return bay == 3 && floor != DECK0;
    }

    // ---------------------------------------------------------------- dressing

    // ---------------------------------------------------------------- ship's plant: machines from the pack

    /** Where the ship's own machines stand (ship frame), and what stands there. They run where they are; they don't come out. */
    private static final java.util.Map<Long, net.minecraft.world.level.block.Block> PLANT = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile boolean planned;

    /** The machine designed for this cell, or null: the hull rule protects it like a plate. */
    public static net.minecraft.world.level.block.Block plant(net.minecraft.server.level.ServerLevel level, int x, int y, int z) {
        if (!planned) {
            // A dry run of the dressing into a builder that can write nowhere fills the map.
            dress(Builder.live(level, new net.minecraft.world.level.levelgen.structure.BoundingBox(0, -4000, 0, 0, -4000, 0), net.minecraft.core.BlockPos.ZERO, net.minecraft.world.level.block.Rotation.NONE));
            planned = true;
        }
        return PLANT.get(net.minecraft.core.BlockPos.asLong(x, y, z));
    }

    /** A block from another mod in the pack, or the stand-in where that mod is not installed. */
    public static BlockState mod(String id, BlockState or) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).map(net.minecraft.world.level.block.Block::defaultBlockState).orElse(or);
    }

    /** Turns a machine to face a way, whatever its mod calls the property. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static BlockState turned(BlockState s, Direction face) {
        if (com.tmac2k.allclear.worldgen.Drawers.is(s)) return com.tmac2k.allclear.worldgen.Drawers.turned(s, face);
        for (var p : s.getProperties())
            if (p.getValueClass() == Direction.class && ((java.util.Collection) p.getPossibleValues()).contains(face))
                return s.setValue((net.minecraft.world.level.block.state.properties.Property) p, face);
        return s;
    }

    private static void dress(Builder b) {
        commons(b);
        quarters(b);
        suitRoom(b);
        refuge(b);
        overlook(b);
        hangarDeck(b);
        wayfinding(b);
        aft(b);
    }

    // ---------------------------------------------------------------- slice B: the decks the objectives open

    /** A room off the spine. i runs 0-46 along the hull from the aft bulkhead; j runs 0-22 outward from the spine wall. */
    private record Room(Builder b, int bay, int floor, boolean port) {
        int x(int i) { return BAYS[bay] + 1 + i; }
        int z(int j) { return port ? -5 - j : 4 + j; }
        int y() { return floor + 1; }
        /** Facing back toward the spine. */
        Direction in() { return port ? Direction.SOUTH : Direction.NORTH; }
        void set(int i, int dy, int j, BlockState s) { b.set(x(i), y() + dy, z(j), s); }
        void box(int i0, int i1, int dy0, int dy1, int j0, int j1, BlockState s) {
            for (int i = i0; i <= i1; i++) for (int dy = dy0; dy <= dy1; dy++) for (int j = j0; j <= j1; j++) set(i, dy, j, s);
        }
        /** A sign on the hull-side wall, read from inside the room. */
        Direction out() { return in().getOpposite(); }
        /** One of the ship's machines, facing a way. */
        void plant(int i, int dy, int j, String id, BlockState or, Direction face) {
            BlockState s = turned(mod(id, or), face);
            set(i, dy, j, s);
            PLANT.put(net.minecraft.core.BlockPos.asLong(x(i), y() + dy, z(j)), s.getBlock());
        }
        /** A run of machines on the hull wall, facing the room: every other cell from i. */
        void line(int i, int j, Direction face, String... ids) {
            for (int k = 0; k < ids.length; k++) if (!ids[k].isEmpty()) plant(i + k, 0, j, ids[k], DARK, face);
        }
        void plantBox(int i0, int i1, int dy0, int dy1, int j0, int j1, String id, BlockState or, Direction face) {
            for (int i = i0; i <= i1; i++) for (int dy = dy0; dy <= dy1; dy++) for (int j = j0; j <= j1; j++) plant(i, dy, j, id, or, face);
        }
        void wallSign(int i, String... lines) { sign(b, x(i), y() + 2, z(22), in(), lines); }
        void chest(int i, int j, String table) { b.chest(x(i), y(), z(j), in(), ResourceLocation.fromNamespaceAndPath("allclear", "chests/porchlight_" + table)); }
        void stock(int i, int dy, int j, String item, int count) {
            set(i, dy, j, BARREL);
            b.data(x(i), y() + dy, z(j), tag -> {
                CompoundTag stack = new CompoundTag();
                stack.putByte("Slot", (byte) 13);
                stack.putString("id", item);
                stack.putInt("count", count);
                ListTag items = new ListTag();
                items.add(stack);
                tag.put("Items", items);
            });
        }
        /** Rows of stacked cases with an aisle through the middle. */
        /** Racks of the pack's own parts, each kind with what stands in for it when its mod is missing. They count as the ship's plant. */
        void partRacks(int[] rows, int tallest, String[] ids, BlockState... or) {
            for (int j : rows) for (int i = 4; i <= 42; i++) {
                if (i >= 22 && i <= 25 || i % 4 == 3) continue;
                int g = i / 4, tall = 1 + Math.floorMod(g * 5 + j * 3 + bay, tallest), k = Math.floorMod(g * 3 + j, ids.length);
                for (int dy = 0; dy < tall; dy++) {
                    if (ids[k].isEmpty()) set(i, dy, j, or[k]);
                    else plant(i, dy, j, ids[k], or[k], Direction.UP);
                }
            }
        }
        void racks(int[] rows, int tallest, BlockState... kinds) {
            // One kind and one height to a pallet of three, a gap between pallets: stores, not noise.
            for (int j : rows) for (int i = 4; i <= 42; i++) {
                if (i >= 22 && i <= 25 || i % 4 == 3) continue;
                int g = i / 4, tall = 1 + Math.floorMod(g * 5 + j * 3 + bay, tallest);
                BlockState kind = kinds[Math.floorMod(g * 3 + j, kinds.length)];
                for (int dy = 0; dy < tall; dy++) set(i, dy, j, kind);
            }
        }
        /** A full-height partition across the room at i, with a doorway three wide. */
        void partition(int i) {
            for (int j = 0; j <= 22; j++) for (int dy = 0; dy <= 4; dy++) if (!(j >= 10 && j <= 12 && dy <= 2)) set(i, dy, j, WHITE);
        }
        /** A console bank along the hull wall, with seats. */
        void consoles(BlockState screen) {
            for (int i = 6; i <= 40; i++) {
                if (i >= 22 && i <= 25) continue;
                set(i, 0, 21, DARK);
                set(i, 1, 21, i % 3 == 0 ? screen : i % 3 == 1 ? Blocks.TINTED_GLASS.defaultBlockState() : DARK);
                if (i % 6 == 0) set(i, 0, 19, chair(port ? Direction.SOUTH : Direction.NORTH));
            }
        }
    }

    private static void aft(Builder b) {
        BlockState glass = ModBlocks.DOMEGLASS.get().defaultBlockState();
        // A first issue of domeglass in the refuge, by the door: enough for a visor and a lens.
        for (int x = 34; x <= 36; x++) for (int z = 4; z <= 5; z++) b.set(x, DECK1 + 1, z, glass);
        sign(b, 31, DECK1 + 2, 5, Direction.EAST, "DOME SPARES", "SIX ON HAND", "MORE AFT", "WHEN CLEARED");

        // The lighter's button, inside on the far wall, and its plate by the door.
        b.set(LIGHTER_X + 2, DECK1 + 2, LIGHTER_Z + 3, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.NORTH));
        sign(b, LIGHTER_X + 1, DECK1 + 2, LIGHTER_Z - 1, Direction.NORTH, "LIGHTER TO:", "THE WRECK", "DOOR SHUT:", "PRESS TO CALL");
        b.set(LIGHTER_X + 3, DECK1 + 2, LIGHTER_Z - 1, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.NORTH));

        // Objective 1 (bay 2, both decks): hydroponics and medical above, galley stores and dome spares below.
        Room hydro = new Room(b, 2, DECK2, true);
        for (int j : new int[]{3, 4, 8, 9, 13, 14, 18, 19}) for (int i = 3; i <= 43; i++) {
            if (i >= 22 && i <= 25) continue;
            hydro.set(i, 0, j, Blocks.MOSS_BLOCK.defaultBlockState());
            int k = Math.floorMod(i * 3 + j, 7);
            hydro.set(i, 1, j, k < 2 ? Blocks.FERN.defaultBlockState() : k == 2 ? Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 3)
                    : k == 3 ? Blocks.FLOWERING_AZALEA.defaultBlockState() : k == 4 ? Blocks.MOSS_CARPET.defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState());
            if (i % 5 == 0 && (j == 3 || j == 8 || j == 13 || j == 18))
                hydro.set(i, 4, j, Blocks.CAVE_VINES.defaultBlockState().setValue(net.minecraft.world.level.block.CaveVines.BERRIES, true));
        }
        hydro.set(2, 0, 21, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        hydro.set(44, 0, 21, Blocks.COMPOSTER.defaultBlockState());
        hydro.set(20, 0, 21, Blocks.MELON.defaultBlockState());
        hydro.set(27, 0, 21, Blocks.PUMPKIN.defaultBlockState());
        hydro.line(5, 21, hydro.in(), "industrialforegoing:plant_sower", "", "industrialforegoing:plant_gatherer", "", "industrialforegoing:plant_fertilizer", "",
                "industrialforegoing:hydroponic_bed", "industrialforegoing:hydroponic_bed", "industrialforegoing:hydroponic_bed", "", "industrialforegoing:simulated_hydroponic_bed");
        hydro.line(30, 21, hydro.in(), "industrialforegoing:water_condensator", "", "industrialforegoing:sewage_composter", "", "industrialforegoing:sewer", "", "industrialforegoing:fluid_sieving_machine");
        hydro.plantBox(38, 39, 0, 2, 21, 21, "create:fluid_tank", Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(), hydro.in());
        hydro.plantBox(41, 42, 0, 2, 21, 21, "create:fluid_tank", Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(), hydro.in());
        for (int j : new int[]{3, 8, 13, 18}) {                                  // a feed main at the head of each bed
            hydro.plant(2, 0, j, "mekanism:basic_fluid_tank", Blocks.IRON_BLOCK.defaultBlockState(), hydro.in());
            hydro.plant(44, 0, j, "mekanism:electric_pump", DARK, hydro.in());
        }
        sign(b, hydro.x(36), hydro.y() + 1, hydro.z(21), hydro.in(), "FEED WATER", "RECLAIMED", "AND AGAIN");
        hydro.wallSign(23, "HYDROPONICS", "SLOW BUT", "STEADY");
        hydro.chest(26, 21, "hydroponics");

        // Medical: a treatment room, a ward of six cots behind screens, a dispensary.
        Room medical = new Room(b, 2, DECK2, false);
        medical.partition(11);
        medical.partition(35);
        for (int i : new int[]{13, 17, 21, 26, 30, 34}) {
            medical.box(i, i, 0, 0, 19, 21, Blocks.WHITE_WOOL.defaultBlockState());
            medical.set(i, 1, 21, Blocks.WHITE_CARPET.defaultBlockState());
        }
        for (int i : new int[]{15, 19, 28, 32}) medical.box(i, i, 0, 2, 18, 21, WHITE);
        for (int i : new int[]{14, 18, 22, 27, 31}) {
            medical.set(i, 0, 21, DARK);
            medical.set(i, 1, 21, Blocks.LANTERN.defaultBlockState());
        }
        medical.box(12, 34, 0, 0, 16, 17, Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
        medical.box(4, 7, 0, 0, 10, 11, DARK);
        medical.set(5, 4, 10, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        medical.set(6, 4, 11, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        medical.set(2, 0, 10, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        medical.stock(38, 0, 21, "minecraft:golden_carrot", 8);
        medical.stock(40, 0, 21, "minecraft:honey_bottle", 4);
        medical.stock(42, 0, 21, "minecraft:paper", 16);
        medical.stock(44, 0, 21, "minecraft:white_wool", 8);
        medical.plant(8, 0, 4, "industrialforegoing:stasis_chamber", Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(), medical.out());
        medical.plant(2, 0, 4, "mekanism:nutritional_liquifier", DARK, medical.out());
        medical.plant(2, 0, 16, "mekanism:chemical_washer", DARK, Direction.EAST);
        medical.plant(2, 0, 18, "mekanism:basic_chemical_tank", Blocks.IRON_BLOCK.defaultBlockState(), Direction.EAST);
        sign(b, medical.x(8), medical.y() + 1, medical.z(3), medical.out(), "STASIS", "ONE BERTH", "NEVER USED");
        medical.line(37, 1, medical.out(), "industrialforegoing:potion_brewer", "", "mekanism:chemical_infuser", "", "mekanism:rotary_condensentrator", "", "mekanism:basic_chemical_tank", "mekanism:basic_chemical_tank");
        medical.plant(45, 0, 10, "functionalstorage:oak_4", BARREL, Direction.WEST);
        medical.plant(45, 1, 10, "functionalstorage:oak_4", BARREL, Direction.WEST);
        medical.plant(45, 0, 11, "functionalstorage:oak_4", BARREL, Direction.WEST);
        medical.plant(45, 1, 11, "functionalstorage:oak_2", BARREL, Direction.WEST);
        medical.box(13, 33, 0, 0, 4, 4, Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
        for (int i : new int[]{14, 20, 28, 33}) {                               // a waiting bench along the spine wall
            medical.set(i, 0, 1, chair(medical.out()));
            medical.set(i + 1, 0, 1, chair(medical.out()));
        }
        medical.set(17, 0, 1, Blocks.FLOWERING_AZALEA.defaultBlockState());
        medical.set(31, 0, 1, Blocks.FLOWERING_AZALEA.defaultBlockState());
        medical.wallSign(24, "MEDICAL", "SELF SERVICE", "SIX COTS");
        medical.chest(24, 20, "medical");

        Room galley = new Room(b, 2, DECK1, true);
        galley.racks(new int[]{6, 12, 18}, 2, BARREL, DARK, BARREL, WHITE);
        galley.stock(3, 0, 21, "minecraft:bread", 24);
        galley.stock(5, 0, 21, "minecraft:cooked_beef", 16);
        galley.stock(7, 0, 21, "minecraft:golden_carrot", 12);
        galley.stock(9, 0, 21, "minecraft:honey_bottle", 6);
        galley.set(12, 0, 21, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.SmokerBlock.FACING, galley.in()));
        galley.plant(14, 0, 21, "farmersdelight:stove", Blocks.FURNACE.defaultBlockState(), galley.in());
        galley.plant(14, 1, 21, "farmersdelight:cooking_pot", Blocks.CAULDRON.defaultBlockState(), galley.in());
        galley.plant(15, 0, 21, "farmersdelight:stove", Blocks.FURNACE.defaultBlockState(), galley.in());
        galley.plant(17, 0, 21, "mekanism:nutritional_liquifier", DARK, galley.in());
        galley.plant(19, 0, 21, "industrialforegoing:fermentation_station", DARK, galley.in());
        for (int i = 30; i <= 37; i++) for (int dy = 0; dy <= 2; dy++)
            galley.plant(i, dy, 21, i == 34 && dy == 1 ? "functionalstorage:storage_controller" : (i + dy) % 3 == 0 ? "functionalstorage:oak_2" : "functionalstorage:oak_4", BARREL, galley.in());
        galley.wallSign(24, "GALLEY STORES", "SIX CREW", "TWO YEARS");
        galley.chest(26, 21, "galley");

        Room dome = new Room(b, 2, DECK1, false);
        for (int[] p : new int[][]{{8, 8}, {16, 8}, {30, 8}, {38, 8}, {12, 16}, {34, 16}}) {
            dome.box(p[0] - 1, p[0] + 2, 0, 0, p[1] - 1, p[1] + 2, DARK);
            dome.box(p[0], p[0] + 1, 1, 2, p[1], p[1] + 1, glass);
        }
        dome.box(21, 25, 0, 0, 3, 4, DARK);                                       // the cutting bench
        dome.plant(22, 1, 3, "create:mechanical_saw", Blocks.STONECUTTER.defaultBlockState(), Direction.UP);
        dome.plant(24, 1, 3, "mekanism:laser", Blocks.END_ROD.defaultBlockState(), Direction.UP);
        dome.set(23, 1, 4, glass);
        dome.plant(4, 0, 21, "create:rope_pulley", DARK, dome.in());
        dome.plant(42, 0, 21, "create:rope_pulley", DARK, dome.in());
        dome.chest(26, 21, "command");
        dome.wallSign(24, "DOME SPARES", "COLONY STOCK", "48 ON HAND", "NO MORE COMING");

        // Objective 2 (bay 1, deck 1): receiving, engineering spares.
        Room receiving = new Room(b, 1, DECK1, true);
        receiving.racks(new int[]{5, 10, 15, 20}, 3, WHITE, DARK, ORANGE, BARREL);
        receiving.stock(3, 0, 22, "minecraft:rail", 48);
        receiving.stock(5, 0, 22, "minecraft:coal", 32);
        receiving.stock(7, 0, 22, "minecraft:iron_ingot", 24);
        receiving.stock(9, 0, 22, "create:item_vault", 6);
        receiving.line(30, 0, receiving.out(), "ae2:interface", "ae2:io_port", "", "mekanism:logistical_sorter", "", "functionalstorage:storage_controller", "functionalstorage:compacting_drawer", "", "ae2:condenser");
        receiving.plantBox(4, 5, 0, 2, 0, 1, "create:item_vault", BARREL, Direction.EAST);
        receiving.plantBox(8, 9, 0, 2, 0, 1, "create:item_vault", BARREL, Direction.EAST);
        receiving.plant(12, 0, 0, "mekanism:basic_bin", BARREL, receiving.out());
        receiving.plant(13, 0, 0, "mekanism:basic_bin", BARREL, receiving.out());
        receiving.plant(12, 1, 0, "mekanism:basic_bin", BARREL, receiving.out());
        sign(b, receiving.x(33), receiving.y() + 1, receiving.z(0), receiving.out(), "SORT", "COUNT", "STOW");
        receiving.wallSign(24, "RECEIVING", "CHECK IN", "WHAT YOU DIG");
        receiving.chest(26, 22, "receiving");

        Room spares = new Room(b, 1, DECK1, false);
        spares.partRacks(new int[]{6, 12, 18}, 3, new String[]{"create:andesite_casing", "create:copper_casing", "", "mekanism:steel_casing", "create:brass_casing"},
                DARK, Blocks.WAXED_CUT_COPPER.defaultBlockState(), Blocks.IRON_BARS.defaultBlockState(), DARK, Blocks.REDSTONE_LAMP.defaultBlockState());
        spares.stock(3, 0, 22, "minecraft:redstone", 32);
        spares.stock(5, 0, 22, "minecraft:copper_ingot", 32);
        spares.stock(7, 0, 22, "minecraft:piston", 6);
        for (int j : new int[]{8, 10, 14, 16}) spares.plant(1, 0, j, "mekanism:basic_energy_cube", Blocks.REDSTONE_BLOCK.defaultBlockState(), Direction.EAST);
        spares.plant(1, 0, 12, "mekanism:basic_induction_cell", Blocks.REDSTONE_BLOCK.defaultBlockState(), Direction.EAST);
        spares.plantBox(44, 45, 0, 1, 8, 9, "mekanismgenerators:turbine_casing", DARK, Direction.WEST);
        spares.plant(44, 2, 8, "mekanismgenerators:turbine_rotor", Blocks.LIGHTNING_ROD.defaultBlockState(), Direction.UP);
        spares.plant(45, 2, 9, "mekanismgenerators:electromagnetic_coil", Blocks.COPPER_BLOCK.defaultBlockState(), Direction.UP);
        spares.plant(44, 0, 14, "powah:energy_cell_basic", Blocks.REDSTONE_BLOCK.defaultBlockState(), Direction.WEST);
        spares.plant(45, 0, 14, "powah:thermo_generator_basic", DARK, Direction.WEST);
        spares.plant(44, 0, 16, "mekanismgenerators:heat_generator", DARK, Direction.WEST);
        spares.plant(45, 0, 16, "mekanismgenerators:gas_burning_generator", DARK, Direction.WEST);
        spares.line(30, 0, spares.out(), "create:gearbox", "create:flywheel", "", "create:mechanical_pump", "create:fluid_tank", "", "create:stressometer", "create:speedometer");
        sign(b, spares.x(2), spares.y() + 1, spares.z(12), Direction.EAST, "SHIP'S CELLS", "CHARGE HELD", "SINCE LAUNCH");
        spares.wallSign(24, "ENGINEERING", "SPARES", "SIGN OUT", "BY NAME");
        spares.chest(26, 22, "engineering");

        // Objective 3 (bay 1, deck 2): fabrication, the vehicle workshop.
        // Fabrication: a line. Plate in at one end, a lane down the middle, a domeglass pane on chains at the other.
        Room fab = new Room(b, 1, DECK2, true);
        BlockState[] bench = {Blocks.CRAFTING_TABLE.defaultBlockState(), Blocks.SMITHING_TABLE.defaultBlockState(), DARK, Blocks.BLAST_FURNACE.defaultBlockState(),
                Blocks.FURNACE.defaultBlockState(), DARK, Blocks.STONECUTTER.defaultBlockState(), Blocks.FLETCHING_TABLE.defaultBlockState(), Blocks.CARTOGRAPHY_TABLE.defaultBlockState(), DARK};
        for (int i = 6; i <= 40; i++) if (i < 22 || i > 25) fab.set(i, 0, 21, bench[i % bench.length]);
        fab.box(4, 41, 0, 0, 13, 13, Blocks.ORANGE_CARPET.defaultBlockState());
        for (int j : new int[]{6, 16}) {
            for (int i : new int[]{8, 20, 27, 39}) fab.box(i, i, 0, 3, j, j, DARK);
            fab.box(8, 20, 4, 4, j, j, ORANGE);
            fab.box(27, 39, 4, 4, j, j, ORANGE);
        }
        fab.box(10, 12, 0, 1, 8, 10, WHITE);
        fab.box(10, 11, 2, 2, 8, 9, WHITE);
        fab.box(14, 18, 0, 0, 9, 10, DARK);
        fab.set(15, 1, 9, Blocks.ANVIL.defaultBlockState());
        fab.set(17, 1, 10, Blocks.GRINDSTONE.defaultBlockState());
        fab.box(30, 31, 2, 3, 11, 11, glass);                                   // the pane, hung
        fab.box(30, 31, 4, 4, 11, 11, CHAIN);
        fab.box(33, 35, 0, 1, 9, 10, glass);                                    // and twelve more, stacked
        fab.line(9, 18, fab.in(), "mekanism:crusher", "", "mekanism:enrichment_chamber", "", "mekanism:energized_smelter", "", "mekanism:metallurgic_infuser", "", "mekanism:osmium_compressor");
        fab.plant(19, 0, 18, "create:depot", DARK, fab.in());
        fab.plant(19, 2, 18, "create:mechanical_press", Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, Direction.DOWN), fab.in());
        fab.line(28, 18, fab.in(), "ae2:inscriber", "", "ae2:charger", "", "ae2:molecular_assembler", "ae2:pattern_provider", "ae2:molecular_assembler", "", "industrialforegoing:dissolution_chamber", "", "industrialforegoing:material_stonework_factory");
        fab.plant(36, 0, 9, "create:mechanical_arm", Blocks.LIGHTNING_ROD.defaultBlockState(), Direction.UP);
        fab.plant(29, 0, 9, "create:mechanical_arm", Blocks.LIGHTNING_ROD.defaultBlockState(), Direction.UP);
        // Behind the partition: what the line runs on.
        for (int j : new int[]{4, 6, 8}) fab.plant(45, 0, j, "mekanism:basic_energy_cube", Blocks.REDSTONE_BLOCK.defaultBlockState(), Direction.WEST);
        fab.plant(45, 0, 14, "mekanismgenerators:heat_generator", DARK, Direction.WEST);
        fab.plant(45, 0, 16, "mekanismgenerators:heat_generator", DARK, Direction.WEST);
        fab.plant(45, 0, 18, "powah:energy_cell_basic", Blocks.REDSTONE_BLOCK.defaultBlockState(), Direction.WEST);
        sign(b, fab.x(44), fab.y() + 1, fab.z(11), Direction.WEST, "LINE POWER", "COLD", "FEED IT AND", "IT RUNS");
        fab.partition(42);
        fab.wallSign(24, "FABRICATION", "MEASURE TWICE");
        fab.chest(26, 20, "fabrication");

        Room shop = new Room(b, 1, DECK2, false);
        for (int i : new int[]{14, 32}) for (int j : new int[]{6, 16}) {
            shop.box(i, i, 0, 2, j, j, DARK);
            shop.set(i, 4, j, CHAIN);
            shop.set(i, 3, j, ORANGE);
        }
        for (int i = 15; i <= 31; i++) for (int j : new int[]{6, 16}) shop.set(i, 0, j, Blocks.ORANGE_CARPET.defaultBlockState());
        for (int j = 7; j <= 15; j++) for (int i : new int[]{14, 32}) shop.set(i, 0, j, Blocks.ORANGE_CARPET.defaultBlockState());
        shop.racks(new int[]{21}, 2, DARK, BARREL, WHITE);
        shop.plant(23, 0, 11, "mekanism:chargepad", Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), Direction.EAST);
        shop.plantBox(7, 9, 0, 2, 0, 0, "create:mechanical_crafter", Blocks.CRAFTER.defaultBlockState(), shop.out());
        shop.plant(5, 0, 0, "mekanism:painting_machine", DARK, shop.out());
        shop.plant(12, 0, 0, "industrialforegoing:infinity_charger", DARK, shop.out());
        shop.plant(14, 0, 0, "mekanism:formulaic_assemblicator", Blocks.CRAFTING_TABLE.defaultBlockState(), shop.out());
        shop.plantBox(40, 41, 0, 2, 1, 2, "create:fluid_tank", Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), shop.out());
        shop.plant(38, 0, 1, "create:hose_pulley", DARK, Direction.EAST);
        sign(b, shop.x(39), shop.y() + 1, shop.z(1), shop.out(), "FUEL", "BRING IT UP", "IN THE LIGHTER");
        shop.plant(14, 3, 11, "create:rope_pulley", DARK, Direction.EAST);
        shop.plant(32, 3, 11, "create:rope_pulley", DARK, Direction.EAST);
        shop.wallSign(24, "VEHICLE BAY", "ONE AIRFRAME", "BRING", "YOUR OWN");
        shop.chest(26, 20, "workshop");

        // Objective 4 (bay 0, deck 2): communications, command.
        Room comms = new Room(b, 0, DECK2, true);
        comms.consoles(Blocks.REDSTONE_LAMP.defaultBlockState());
        comms.wallSign(23, "LAST CONTACT", "PILGRIM:", "DESCENT", "NO REPORT SINCE");
        comms.wallSign(25, "CARRIER: NONE", "SOMETHING", "IS LOUDER");
        comms.set(23, 0, 18, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, comms.in()));
        comms.chest(26, 19, "comms");
        // The ship's memory, racked along the spine wall, and a link whose far end is on Mars.
        String[][] rack = {{"ae2:energy_acceptor", "ae2:dense_energy_cell", "ae2:dense_energy_cell"}, {"ae2:drive", "ae2:drive", "ae2:drive"}, {"ae2:drive", "ae2:drive", "ae2:drive"},
                {"ae2:controller", "ae2:controller", "ae2:controller"}, {"ae2:drive", "ae2:drive", "ae2:drive"}, {"ae2:drive", "ae2:drive", "ae2:drive"},
                {"ae2:crafting_unit", "ae2:crafting_monitor", "ae2:crafting_unit"}, {"ae2:1k_crafting_storage", "ae2:4k_crafting_storage", "ae2:1k_crafting_storage"}, {"ae2:crafting_accelerator", "ae2:crafting_unit", "ae2:crafting_accelerator"}};
        for (int k = 0; k < rack.length; k++) for (int dy = 0; dy < 3; dy++) comms.plant(5 + k, dy, 0, rack[k][dy], dy == 1 ? Blocks.REDSTONE_LAMP.defaultBlockState() : DARK, comms.out());
        comms.plant(16, 0, 0, "mekanism:qio_drive_array", DARK, comms.out());
        comms.plant(18, 0, 0, "ae2:wireless_access_point", Blocks.END_ROD.defaultBlockState(), Direction.UP);
        sign(b, comms.x(9), comms.y() + 3, comms.z(0), comms.out(), "SHIP'S MEMORY", "EVERY DAY", "OF LISTENING");
        for (int i = 33; i <= 35; i++) for (int dy = 0; dy <= 2; dy++)
            comms.plant(i, dy, 0, i == 34 && dy == 1 ? "ae2:quantum_link" : "ae2:quantum_ring", i == 34 && dy == 1 ? Blocks.TINTED_GLASS.defaultBlockState() : DARK, comms.out());
        sign(b, comms.x(37), comms.y() + 1, comms.z(0), comms.out(), "BRIDGE", "NEAR END: HERE", "FAR END:", "NO ANSWER");
        comms.plant(40, 0, 0, "mekanism:quantum_entangloporter", DARK, comms.out());
        comms.stock(30, 0, 19, "allclear:domeglass", 3);
        sign(b, comms.x(30), comms.y(), comms.z(19) + 1, Direction.SOUTH, "DOMEGLASS", "THREE BLOCKS");

        // Command: a library, the table with the landing sites on it and six seats, a stores end.
        Room command = new Room(b, 0, DECK2, false);
        command.partition(9);
        command.partition(37);
        command.box(18, 28, 0, 0, 8, 14, DARK);
        for (int i = 20; i <= 26; i++) for (int j = 10; j <= 12; j++)
            command.set(i, 0, j, Math.floorMod(i * 7 + j * 3, 5) < 2 ? Blocks.GREEN_CONCRETE.defaultBlockState() : Blocks.BLUE_CONCRETE.defaultBlockState());
        BlockState candle = Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true);
        command.set(21, 1, 12, candle);                                          // three landing sites
        command.set(24, 1, 10, candle);
        command.set(26, 1, 11, candle);
        command.set(23, 1, 11, glass);
        for (int i : new int[]{19, 23, 27}) {
            command.set(i, 0, 6, chair(Direction.SOUTH));
            command.set(i, 0, 16, chair(Direction.NORTH));
        }
        command.box(1, 7, 0, 1, 21, 21, Blocks.BOOKSHELF.defaultBlockState());
        command.set(4, 0, 18, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, command.in()));
        command.racks(new int[]{21}, 2, DARK, BARREL, WHITE);
        command.box(0, 8, 0, 1, 21, 21, Blocks.BOOKSHELF.defaultBlockState());
        command.wallSign(24, "COMMAND", "HOLD FOR CREW", "SIX SEATS");
        command.chest(40, 19, "command");

        // Objective 5 (bay 0, deck 1): flight operations, and what the Pilgrim would need to leave again.
        Room flight = new Room(b, 0, DECK1, true);
        flight.consoles(Blocks.REDSTONE_LAMP.defaultBlockState());
        flight.wallSign(24, "RETURN WINDOW", "OPEN", "CREW ABOARD:", "SEE BOARD");
        flight.chest(26, 19, "flight");
        for (int i = 6; i <= 18; i += 4) flight.plantBox(i, i, 0, 3, 2, 2, "ae2:spatial_pylon", Blocks.IRON_BARS.defaultBlockState(), Direction.UP);
        flight.plant(12, 0, 0, "ae2:spatial_io_port", DARK, flight.out());
        flight.plant(23, 0, 17, "create:controls", Blocks.LECTERN.defaultBlockState(), flight.in());
        for (int i = 32; i <= 37; i++) flight.plant(i, 1, 0, "create:nixie_tube", Blocks.REDSTONE_LAMP.defaultBlockState(), flight.out());
        flight.box(32, 37, 0, 0, 0, 0, DARK);
        sign(b, flight.x(39), flight.y() + 1, flight.z(0), flight.out(), "WINDOW", "COUNTING", "SINCE DAY ONE");
        flight.plant(42, 0, 0, "mekanism:laser_amplifier", DARK, flight.out());
        flight.plant(4, 4, 11, "mekanism:industrial_alarm", Blocks.REDSTONE_LAMP.defaultBlockState(), Direction.DOWN);
        flight.stock(30, 0, 19, "minecraft:diamond", 8);

        Room refit = new Room(b, 0, DECK1, false);
        refit.racks(new int[]{6, 12, 18}, 3, ORANGE, DARK, WHITE, DARK);
        refit.stock(3, 0, 22, "allclear:hull_plate", 64);
        refit.stock(5, 0, 22, "allclear:hull_plate", 64);
        refit.stock(7, 0, 22, "allclear:hull_plate_orange", 32);
        refit.plantBox(44, 45, 0, 2, 14, 15, "create:fluid_tank", Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), Direction.WEST);
        for (int j : new int[]{7, 9}) for (int i : new int[]{44, 45}) refit.plant(i, 0, j, "mekanismgenerators:gas_burning_generator", DARK, Direction.WEST);
        refit.line(30, 0, refit.out(), "mekanism:basic_fluid_tank", "mekanism:basic_fluid_tank", "", "mekanism:electrolytic_separator", "", "mekanism:rotary_condensentrator", "", "mekanism:basic_chemical_tank", "mekanism:basic_chemical_tank");
        sign(b, refit.x(34), refit.y() + 1, refit.z(0), refit.out(), "PROPELLANT", "PLANT", "WATER IN", "FUEL OUT");
        refit.chest(26, 22, "flight");
        refit.wallSign(24, "PILGRIM", "REFIT STORES", "FOR THE", "WAY HOME");

        // A plate on the spine beside every door aft.
        String[][] names = {{"FLIGHT OPS", "REFIT STORES"}, {"COMMS", "COMMAND"}, {"RECEIVING", "ENGINEERING"}, {"FABRICATION", "VEHICLE BAY"}, {"GALLEY STORES", "DOME SPARES"}, {"HYDROPONICS", "MEDICAL"}};
        for (int bay = 0; bay < 3; bay++) for (int deck = 0; deck < 2; deck++) {
            int x = BAYS[bay] + 23, y = (deck == 0 ? DECK1 : DECK2) + 2;
            sign(b, x, y, SPINE_Z0, Direction.SOUTH, names[bay * 2 + deck][0]);
            sign(b, x, y, SPINE_Z1, Direction.NORTH, names[bay * 2 + deck][1]);
        }
    }

    /** A chair: a stair whose back is behind whoever sits looking {@code look}. Not a crash seat: those are beds. */
    private static BlockState chair(Direction look) {
        return ModBlocks.HULL_PLATE_STAIRS.get().defaultBlockState().setValue(StairBlock.FACING, look.getOpposite());
    }

    private static void planter(Builder b, int x, int y, int z) {
        b.set(x, y, z, Blocks.MOSS_BLOCK.defaultBlockState());
        b.set(x, y + 1, z, Blocks.FLOWERING_AZALEA.defaultBlockState());
    }

    private static void locker(Builder b, int x, int y, int z) {
        b.set(x, y, z, BARREL);
        b.set(x, y + 1, z, BARREL);
        b.set(x, y + 2, z, WHITE);
    }

    private static void sign(Builder b, int x, int y, int z, Direction facing, String... lines) {
        b.set(x, y, z, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        b.data(x, y, z, tag -> tag.put("front_text", signText(lines)));
    }

    private static CompoundTag signText(String... lines) {
        CompoundTag text = new CompoundTag();
        ListTag messages = new ListTag();
        int pad = lines.length < 3 ? 1 : 0;                                // one or two lines sit in the middle
        for (int i = 0; i < 4; i++) {
            int k = i - pad;
            messages.add(StringTag.valueOf("\"" + (k >= 0 && k < lines.length ? lines[k] : "") + "\""));
        }
        text.put("messages", messages);
        text.putString("color", "black");
        text.putBoolean("has_glowing_text", false);
        return text;
    }

    /** One named thing in a barrel: what somebody packed for somebody. */
    private static void keepsake(Builder b, int x, int y, int z, String item, String name, String note) {
        b.data(x, y, z, tag -> {
            CompoundTag stack = new CompoundTag();
            stack.putByte("Slot", (byte) 13);
            stack.putString("id", item);
            stack.putInt("count", 1);
            CompoundTag components = new CompoundTag();
            components.putString("minecraft:custom_name", "{\"text\":\"" + name + "\",\"italic\":false,\"color\":\"gold\"}");
            ListTag lore = new ListTag();
            lore.add(StringTag.valueOf("{\"text\":\"" + note + "\",\"italic\":true,\"color\":\"gray\"}"));
            components.put("minecraft:lore", lore);
            stack.put("components", components);
            ListTag items = new ListTag();
            items.add(stack);
            tag.put("Items", items);
        });
    }

    /** Deck 2, port: supper held for six under two lanterns, a galley, seats under the long window, a sofa by the door. */
    private static void commons(Builder b) {
        int y = DECK2 + 1;
        BlockState top = ModBlocks.HULL_PLATE_DARK_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState rug = Blocks.ORANGE_CARPET.defaultBlockState();
        for (int x = 35; x <= 50; x++) for (int z = -19; z <= -12; z++) b.set(x, y, z, rug);
        for (int x = 37; x <= 48; x++) for (int z = -16; z <= -15; z++) b.set(x, y, z, top);
        for (int x : new int[]{38, 42, 46}) {
            b.set(x, y, -17, chair(Direction.SOUTH));
            b.set(x, y, -14, chair(Direction.NORTH));
            b.set(x, y + 1, -16, Blocks.CAKE.defaultBlockState());
            b.set(x, y + 1, -15, Blocks.CAKE.defaultBlockState());
        }
        BlockState candle = Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true);
        b.set(40, y + 1, -16, candle);
        b.set(44, y + 1, -15, candle);
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        b.set(40, y + 4, -15, lantern);
        b.set(45, y + 4, -16, lantern);
        // The galley along the bow bulkhead.
        for (int z = -24; z <= -8; z++) {
            BlockState s = z == -20 ? Blocks.SMOKER.defaultBlockState().setValue(SmokerBlock.FACING, Direction.WEST).setValue(SmokerBlock.LIT, true)
                    : z == -17 ? Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3) : z == -13 || z == -12 ? BARREL : DARK;
            b.set(55, y, z, s);
        }
        // Shelves on the aft wall, and the house rule over them.
        for (int z = -22; z <= -10; z++) for (int dy = 0; dy <= 1; dy++)
            b.set(ROOM_X, y + dy, z, Math.floorMod(z, 4) == 2 ? DARK : Blocks.BOOKSHELF.defaultBlockState());
        sign(b, ROOM_X, y + 2, -16, Direction.EAST, "SIT FIRST.", "REPORT AFTER.");
        // Under the window: two pairs of seats looking out, green between them.
        for (int x : new int[]{33, 43, 53}) planter(b, x, y, Z0 + 1);
        for (int x : new int[]{37, 39, 47, 49}) b.set(x, y, -25, chair(Direction.NORTH));
        // By the door: a sofa, a low table, music.
        for (int x = 33; x <= 36; x++) b.set(x, y, -5, chair(Direction.NORTH));
        b.set(32, y, -5, Blocks.JUKEBOX.defaultBlockState());
        BlockState low = ModBlocks.HULL_PLATE_DARK_SLAB.get().defaultBlockState();
        b.set(34, y, -8, low);
        b.set(35, y, -8, low);
        planter(b, ROOM_X, y, -8);
    }

    /** What each bunk's footlocker holds: item id, name, a line about it. */
    private static final String[][] KEEPSAKES = {
        {"minecraft:paper", "Note, unsigned", "Whoever's up first: the kettle sticks. Leave a lamp for the others."},
        {"minecraft:leather", "Adeyemi's spare flight gloves", "Left hand worn through at the thumb."},
        {"minecraft:compass", "Voss's compass", "Set for a north that isn't Mars's."},
        {"minecraft:dried_kelp", "Castillo's tea tin", "Half full. Labelled DO NOT."},
        {"minecraft:flint", "Mori's rock", "Tagged: Arsia, first day out."},
        {"minecraft:book", "Haddad's logbook", "Every page blank. Saved for the surface."},
    };

    /** Deck 2, starboard: a vestibule of lockers, then six bunks in six alcoves, a name over each, a lamp by each head. */
    private static void quarters(Builder b) {
        int y = DECK2 + 1;
        BlockState slab = ModBlocks.HULL_PLATE_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState wood = Blocks.SPRUCE_PLANKS.defaultBlockState();
        for (int i = 0; i < BUNKS.length; i++) {
            int x = BUNK_X0 + i * BUNK_STEP;
            for (int dx = -2; dx <= 3; dx++) for (int z = 19; z <= Z1 - 1; z++) b.set(x + dx, y - 1, z, wood);
            for (int z = Z1 - 3; z <= Z1 - 1; z++) for (int dx = 0; dx <= 1; dx++) {
                b.set(x + dx, y, z, slab);
                b.set(x + dx, y + 1, z, (z == Z1 - 1 ? Blocks.WHITE_CARPET : i == 0 ? Blocks.ORANGE_CARPET : Blocks.LIGHT_GRAY_CARPET).defaultBlockState());
            }
            b.set(x - 2, y, Z1 - 1, DARK);                              // the lamp's pedestal (the lamp is a light cell)
            b.set(x + 3, y, Z1 - 1, BARREL);                            // a footlocker under the porthole
            String[] k = KEEPSAKES[i];
            keepsake(b, x + 3, y, Z1 - 1, k[0], k[1], k[2]);
            sign(b, x, y + 3, Z1 - 1, Direction.NORTH, BUNKS[i]);
        }
        // The aisle: a runner the length of the room, green at each end.
        for (int x = 10; x <= 54; x++) for (int z = 15; z <= 16; z++) b.set(x, y, z, Blocks.ORANGE_CARPET.defaultBlockState());
        planter(b, 9, y, 13);
        planter(b, 55, y, 13);
        // The vestibule: lockers down both walls.
        for (int z = 5; z <= 9; z += 2) {
            locker(b, DOOR_X - 5, y, z);
            locker(b, DOOR_X + 6, y, z);
        }
    }

    /** Deck 1, port: suit lockers, a bench before them, a workbench by the airlock. */
    private static void suitRoom(Builder b) {
        int y = DECK1 + 1;
        for (int x = 33; x <= 53; x += 2) locker(b, x, y, Z0 + 1);
        for (int x : new int[]{36, 37, 38, 46, 47, 48}) b.set(x, y, -24, chair(Direction.NORTH));
        BlockState[] bench = {DARK, Blocks.CRAFTING_TABLE.defaultBlockState(), DARK, Blocks.SMITHING_TABLE.defaultBlockState(), DARK,
                Blocks.ANVIL.defaultBlockState(), DARK, BARREL, DARK};
        for (int i = 0; i < bench.length; i++) b.set(55, y, -20 + i, bench[i]);
        BlockState crate = ModBlocks.SUPPLY_CASE.get().defaultBlockState();
        b.set(54, y, -9, crate);
        b.set(54, y, -8, crate);
        b.set(53, y, -8, crate);
    }

    /** Deck 1, starboard: the refuge. Three cots, and the ship's first stores on three racks. */
    private static void refuge(Builder b) {
        int y = DECK1 + 1;
        BlockState slab = ModBlocks.HULL_PLATE_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int x = 34; x <= 50; x += 4) b.set(x, y, Z1 - 1, ModBlocks.SUPPLY_CASE.get().defaultBlockState());
        for (int z = 10; z <= 20; z += 5) for (int x = 38; x <= 50; x++) {
            if (x == 44) continue;                                       // a way through each rack
            int tall = 1 + Math.floorMod(x * 5 + z * 3, 3);
            for (int dy = 0; dy < tall; dy++) {
                int kind = Math.floorMod(x + z + dy * 2, 4);
                b.set(x, y + dy, z, kind == 0 ? DARK : kind == 1 ? ORANGE : WHITE);
            }
        }
        // The sign means it: the barrel at each end of each rack is full.
        String[][] stores = {{"minecraft:bread", "12"}, {"minecraft:torch", "24"}, {"minecraft:iron_ingot", "8"},
                {"minecraft:cooked_cod", "8"}, {"minecraft:copper_ingot", "12"}, {"minecraft:glass", "12"}};
        for (int i = 0; i < stores.length; i++) {
            int x = i % 2 == 0 ? 37 : 51, z = 10 + i / 2 * 5;
            String id = stores[i][0];
            int count = Integer.parseInt(stores[i][1]);
            b.set(x, y, z, BARREL);
            b.data(x, y, z, tag -> {
                CompoundTag stack = new CompoundTag();
                stack.putByte("Slot", (byte) 13);
                stack.putString("id", id);
                stack.putInt("count", count);
                ListTag items = new ListTag();
                items.add(stack);
                tag.put("Items", items);
            });
        }
        for (int z = 7; z <= 19; z += 6) for (int dz = 0; dz <= 1; dz++) for (int x = ROOM_X; x <= ROOM_X + 2; x++) {
            b.set(x, y, z + dz, slab);
            b.set(x, y + 1, z + dz, (x == ROOM_X ? Blocks.WHITE_CARPET : Blocks.ORANGE_CARPET).defaultBlockState());
        }
        sign(b, ROOM_X, y + 3, 13, Direction.EAST, "REFUGE STORES", "TAKE WHAT", "YOU NEED");
        b.chest(54, y, 15, Direction.WEST, ResourceLocation.fromNamespaceAndPath("allclear", "chests/porchlight_refuge"));
    }

    /** Over the airlock: two seats at the hangar window, and the log of who has asked to come aboard. */
    private static void overlook(Builder b) {
        int y = DECK2 + 1;
        b.set(67, y, -2, chair(Direction.EAST));
        b.set(67, y, 1, chair(Direction.EAST));
        b.set(69, y, -7, Blocks.LANTERN.defaultBlockState());
        sign(b, ANSWER_X, y + 1, 3, Direction.EAST, "BOARDING", "REQUESTS", "CREW MAY", "ANSWER");
        BlockState button = Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.EAST);
        b.set(ANSWER_X, ANSWER_Y, DECLINE_Z, button);
        b.set(ANSWER_X, ANSWER_Y, ADMIT_Z, button);
        sign(b, ANSWER_X, ANSWER_Y + 1, DECLINE_Z, Direction.EAST, "DECLINE");
        sign(b, ANSWER_X, ANSWER_Y + 1, ADMIT_Z, Direction.EAST, "ADMIT");
    }

    /** The hangar's own words: who may come in, and whose berth that is. */
    /** The ground cases, in the order of the bunks: item id, name, a line about it. */
    private static final String[][] CASES = {
        {"minecraft:map", "Blank survey map", "For whoever goes first. Fill it in."},
        {"minecraft:firework_rocket", "Adeyemi's signal rocket", "One. For when we're all down."},
        {"minecraft:clock", "Voss's clock", "Earth hours. I've been practising."},
        {"minecraft:sweet_berries", "Castillo's berries", "Dried. Plant one before anyone eats one."},
        {"minecraft:brush", "Mori's brush", "Real soil. I am not going to be normal about it."},
        {"minecraft:oak_sapling", "Haddad's sapling", "Grown on Mars. It has never been outside."},
    };

    private static void hangarDeck(Builder b) {
        int y = DECK1 + 1;
        sign(b, OUTER_X + 1, y + 1, 2, Direction.EAST, "CARGO STAGE", "PORCHLIGHT", "CREW BY NAME", "NO PROXIES");
        for (int x = OUTER_X + 1; x <= OUTER_X + 2; x++) for (int z = -1; z <= 0; z++) b.set(x, y, z, Blocks.ORANGE_CARPET.defaultBlockState());
        b.set(OUTER_X + 2, y, 3, chair(Direction.EAST));
        b.set(OUTER_X + 3, y, -4, BARREL);
        // Six cases for the ground, one a name, along the starboard stores: what each of them meant to take down.
        for (int i = 0; i < CASES.length; i++) {
            int x = 75 + 2 * i;
            b.set(x, y, 19, BARREL);
            keepsake(b, x, y, 19, CASES[i][0], CASES[i][1], CASES[i][2]);
            sign(b, x, y, 18, Direction.NORTH, "GROUND CASE", BUNKS[i], "FIRST DAY");
        }
        b.set(128, y, 3, DARK);
        b.set(128, y + 1, 3, DARK);
        sign(b, 129, y + 1, 3, Direction.EAST, "PILGRIM", "DOCK HERE", "WE'LL HOLD");
    }

    /** Signs at every door off the spine and at both ladders, and the crew board facing the inner hatch. */
    private static void wayfinding(Builder b) {
        for (int i = 0; i < BUNKS.length; i++) sign(b, BOARD_X, BOARD_Y, BOARD_Z0 + i, Direction.EAST, BUNKS[i]);
        sign(b, BOARD_X, BOARD_Y, BOARD_Z0 + BUNKS.length, Direction.EAST, "CREW ABOARD", "SIGN BY NAME");
        b.set(BOARD_X, BOARD_Y - 1, BOARD_Z0, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.EAST));
        int x = DOOR_X + 3;
        sign(b, x, DECK1 + 2, SPINE_Z0, Direction.SOUTH, "SUIT ROOM");
        sign(b, x, DECK1 + 2, SPINE_Z1, Direction.NORTH, "REFUGE");
        sign(b, x, DECK2 + 2, SPINE_Z0, Direction.SOUTH, "COMMONS");
        sign(b, x, DECK2 + 2, SPINE_Z1, Direction.NORTH, "BUNKS");
        for (int z : new int[]{LADDER_ZA + 1, LADDER_ZB - 1}) {
            sign(b, LADDER_X, DECK1 + 2, z, Direction.WEST, "UP:", "COMMONS", "BUNKS");
            sign(b, LADDER_X, DECK2 + 2, z, Direction.WEST, "DOWN:", "SUIT ROOM", "REFUGE");
        }
    }
}

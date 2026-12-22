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
    public static final int MIN_X = -152, MAX_X = 143, MIN_Z = -36, MAX_Z = 35, MAX_Y = 56;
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
    static final int[] BAYS = {-136, -88, -40, 8, 56};
    /** The spine corridor. */
    static final int SPINE_Z0 = -3, SPINE_Z1 = 2;
    /** Where the two ladders run, against the inner bulkhead. */
    static final int LADDER_X = 63, LADDER_ZA = -6, LADDER_ZB = 5;

    public static final int AWAKE = 8, STAGE_MASK = 0xF, LAMP_SHIFT = 4, LIGHTS_ONLY = 1 << 30;
    /** Bunks along the quarters' outer wall: the player's first, then the five crew. */
    public static final String[] BUNKS = {"SURVEY", "ADEYEMI", "VOSS", "CASTILLO", "MORI", "HADDAD"};
    static final int BUNK_X0 = 13, BUNK_STEP = 7;

    private static final BlockState WHITE = ModBlocks.HULL_PLATE.get().defaultBlockState();
    private static final BlockState DARK = ModBlocks.HULL_PLATE_DARK.get().defaultBlockState();
    private static final BlockState ORANGE = ModBlocks.HULL_PLATE_ORANGE.get().defaultBlockState();
    private static final BlockState PANEL = ModBlocks.HULL_PANEL.get().defaultBlockState();
    private static final BlockState PANEL_DARK = ModBlocks.HULL_PANEL_DARK.get().defaultBlockState();
    private static final BlockState GLASS = Blocks.GLASS.defaultBlockState();
    /** A light that is on, and the dark fitting that stands in the same cell while its deck sleeps. */
    public static final BlockState LIT = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    public static final BlockState UNLIT = ModBlocks.HULL_PANEL_DARK.get().defaultBlockState();
    /** A shut hatch (the airlock swaps these for air). */
    public static final BlockState HATCH = ModBlocks.HULL_PANEL_ORANGE.get().defaultBlockState();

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
                        BlockState want = lit(zone, stage, lamps) ? LIT : UNLIT;
                        if (!lightsOnly) b.set(x, y, z, want);
                        else {
                            BlockState now = b.get(x, y, z);
                            if (now != want && (now == LIT || now == UNLIT)) b.set(x, y, z, want);
                        }
                        continue;
                    }
                    if (lightsOnly) continue;
                    BlockState s = at(x, y, z);
                    if (s != null) b.set(x, y, z, s);
                }
            }
        if (!lightsOnly) dress(b);
    }

    // ---------------------------------------------------------------- lights

    /** Zones: 0-3 the hangar from the mouth inward, 4 the airlock, 5 the corridors, 6 the arrival rooms, 10+ the bunk lamps, 20 the beacons. */
    public static boolean lit(int zone, int stage, int lamps) {
        if (zone == 20) return true;
        if (zone >= 10) return zone == 10 ? stage >= AWAKE : (lamps >> (zone - 10) & 1) != 0;
        return stage >= zone + 1;
    }

    /** Which light zone this cell belongs to, or -1 if it isn't a light. */
    public static int lightZone(int x, int y, int z) {
        // Beacons: the mast head in the bow and the three tower tops. Always on: this is the amber light.
        if (y == MAX_Y && x == 120 && z == 0) return 20;
        if (y == 49 && Math.floorMod(z, 2) == 0 && z >= -1 && z <= 0 && (x == -112 || x == -40 || x == 32)) return 20;
        if (x < X0 || x > X1 || z <= Z0 || z >= Z1 || y <= 0 || y >= TOP) return -1;
        // Bunk lamps, on a pedestal by each bunk's head.
        if (y == DECK2 + 2 && z == Z1 - 1) {
            for (int i = 0; i < BUNKS.length; i++) if (x == BUNK_X0 + i * BUNK_STEP - 2) return 10 + i;
        }
        if (x > HANGAR_X) {
            if (y == TOP - 1 && Math.floorMod(x, 12) == 6 && Math.floorMod(z, 12) == 6) return Math.min(3, (X1 - x) / 18);
            return -1;
        }
        if (x > INNER_X && x < OUTER_X) {
            if (y == DECK1 + 5 && x == 67 && z == 0) return 4;                                  // the chamber
            if (y == TOP - 1 && (x == 67 || x == 68) && Math.floorMod(z, 6) == 0 && Math.abs(z) <= 6) return 6;   // the overlook
            return -1;
        }
        if (x >= INNER_X) return -1;
        boolean ceiling = y == DECK1 - 1 || y == DECK2 - 1 || y == TOP - 1;
        if (!ceiling || y == DECK1 - 1) return -1;                                                 // deck 0 sleeps in slice A
        boolean spine = z >= SPINE_Z0 && z <= SPINE_Z1;
        if (x > BAYS[4]) return Math.floorMod(z, 8) == 0 && x == 60 ? 5 : -1;                      // the cross corridor
        if (spine) return z == 0 && Math.floorMod(x, 6) == 0 && x > BAYS[3] ? 5 : -1;             // the spine, bow bay only
        if (x > BAYS[3] && x < BAYS[4] && Math.floorMod(x, 8) == 0 && Math.floorMod(z, 8) == 0) return 6;   // the arrival rooms
        return -1;
    }

    // ---------------------------------------------------------------- the hull, cell by cell

    /** What stands in this cell, or null for nothing (air is never written). */
    @Nullable
    public static BlockState at(int x, int y, int z) {
        boolean inHull = x >= X0 && x <= X1 && z >= Z0 && z <= Z1 && y >= 0 && y <= TOP;
        if (!inHull) return outside(x, y, z);
        boolean side = z == Z0 || z == Z1;
        // The long edges are cut back one block: a bevel, not a brick.
        if (side && (y == 0 || y == TOP)) return null;
        if (x == X1) {
            if (z >= MOUTH_Z0 && z <= MOUTH_Z1 && y >= MOUTH_Y0 && y <= MOUTH_Y1) return null;    // the mouth
            boolean frame = z >= MOUTH_Z0 - 1 && z <= MOUTH_Z1 + 1 && y >= MOUTH_Y0 - 1 && y <= MOUTH_Y1 + 1;
            return frame ? ORANGE : WHITE;
        }
        if (x == X0) return DARK;
        if (y == 0) return DARK;
        if (y == TOP) return collar(x) ? DARK : WHITE;
        if (side) {
            // Windows: the commons' long window to port, portholes over the bunks to starboard.
            if (z == Z0 && x >= 14 && x <= 50 && y >= DECK2 + 3 && y <= DECK2 + 7) return GLASS;
            if (z == Z1 && x >= 10 && x <= 54 && Math.floorMod(x - BUNK_X0, BUNK_STEP) == 3 && y >= DECK2 + 4 && y <= DECK2 + 5) return GLASS;
            if (collar(x)) return DARK;
            return y == 18 ? ORANGE : WHITE;
        }
        return x >= HANGAR_X ? hangar(x, y, z) : x >= INNER_X ? lock(x, y, z) : decks(x, y, z);
    }

    private static boolean collar(int x) {
        for (int e : BAYS) if (x >= e - 1 && x <= e + 2) return true;
        return false;
    }

    /** Collars, side pods, towers, the mast and the engine block: the silhouette nobody walks in. */
    @Nullable
    private static BlockState outside(int x, int y, int z) {
        // Collars stand one block proud of the hull.
        if (x >= X0 && x <= X1 && collar(x)) {
            if ((z == Z0 - 1 || z == Z1 + 1) && y >= 2 && y <= TOP - 2) return DARK;
            if (y == TOP + 1 && z >= Z0 + 1 && z <= Z1 - 1) return DARK;
        }
        // Side pods: sealed shells along the waist.
        if (x >= -120 && x <= 40 && y >= 8 && y <= 28 && (z <= Z0 - 1 && z >= MIN_Z || z >= Z1 + 1 && z <= MAX_Z)) {
            boolean shell = x == -120 || x == 40 || y == 8 || y == 28 || z == MIN_Z || z == MAX_Z;
            if (shell) return Math.floorMod(x, 32) < 2 ? DARK : y == 18 ? ORANGE : WHITE;
            return null;
        }
        // Three towers on the roof.
        if (y > TOP && y <= 48 && z >= -6 && z <= 5) {
            for (int c : new int[]{-112, -40, 32})
                if (x >= c - 6 && x <= c + 5) {
                    boolean shell = x == c - 6 || x == c + 5 || z == -6 || z == 5 || y == 48;
                    return shell ? DARK : null;
                }
        }
        // The mast in the bow.
        if (x == 120 && z == 0 && y > TOP && y < MAX_Y) return DARK;
        // The engine block aft.
        if (x < X0 && x >= MIN_X && z >= -20 && z <= 19 && y >= 6 && y <= 30) {
            boolean shell = x == MIN_X || z == -20 || z == 19 || y == 6 || y == 30;
            if (!shell) return null;
            boolean nozzle = x == MIN_X && Math.floorMod(z + 20, 10) >= 3 && Math.floorMod(z + 20, 10) <= 6 && Math.floorMod(y - 6, 12) >= 4 && Math.floorMod(y - 6, 12) <= 7;
            return nozzle ? null : DARK;
        }
        return null;
    }

    /** The hangar: one room from deck 1 to the roof; the space under its floor is sealed. */
    @Nullable
    private static BlockState hangar(int x, int y, int z) {
        if (x == HANGAR_X) return y > DECK1 ? null : y == DECK1 ? PANEL_DARK : DARK;   // the bulkhead itself is at OUTER_X
        if (y < DECK1) return null;
        if (y > DECK1) {
            // Clamps at the cradle's corners.
            boolean cornerX = x == CRADLE_X0 || x == CRADLE_X1, cornerZ = z == CRADLE_Z0 || z == CRADLE_Z1;
            return cornerX && cornerZ && y <= DECK1 + 2 ? DARK : null;
        }
        boolean inX = x >= CRADLE_X0 && x <= CRADLE_X1, inZ = z >= CRADLE_Z0 && z <= CRADLE_Z1;
        if (inX && inZ && (x == CRADLE_X0 || x == CRADLE_X1 || z == CRADLE_Z0 || z == CRADLE_Z1)) return ORANGE;
        if (x > CRADLE_X1 + 1 && (z == -1 || z == 0) && Math.floorMod(x, 4) < 2) return WHITE;     // the approach line
        return PANEL_DARK;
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

    /** The three decks aft of the airlock: floors, the spine, the cross corridor, bay bulkheads and room doors. */
    @Nullable
    private static BlockState decks(int x, int y, int z) {
        boolean ladder = x == LADDER_X && (z == LADDER_ZA || z == LADDER_ZB);
        if (ladder) return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
        if (y == DECK1 || y == DECK2) return PANEL;
        if (x < BAYS[0]) return DARK;                                   // aft of the last bay: machinery, sealed
        if (x > BAYS[4]) return null;                                   // the cross corridor
        int floor = y > DECK2 ? DECK2 : y > DECK1 ? DECK1 : DECK0;
        boolean spine = z >= SPINE_Z0 && z <= SPINE_Z1;
        for (int e : BAYS) if (x == e) return spine && e != BAYS[0] ? null : DARK;
        if (z == SPINE_Z0 - 1 || z == SPINE_Z1 + 1) {
            int bay = bay(x);
            int mid = BAYS[bay] + 24;
            if ((x == mid || x == mid + 1) && y >= floor + 1 && y <= floor + 3)
                return awake(bay, floor, z < 0) ? null : DARK;         // a sealed room: a dark door that doesn't open
            if ((x == mid || x == mid + 1) && y == floor + 4) return awake(bay, floor, z < 0) ? ORANGE : DARK;
            return WHITE;
        }
        return null;
    }

    private static int bay(int x) {
        for (int i = BAYS.length - 2; i >= 0; i--) if (x > BAYS[i]) return i;
        return 0;
    }

    /** Slice A: the four rooms of the bow bay on decks 1 and 2 are open from the start; the lights wait for the wake. */
    private static boolean awake(int bay, int floor, boolean port) {
        return bay == 3 && floor != DECK0;
    }

    // ---------------------------------------------------------------- dressing

    private static void dress(Builder b) {
        commons(b);
        quarters(b);
        suitRoom(b);
        refuge(b);
    }

    /** Deck 2, port: a table laid for six under the long window. */
    private static void commons(Builder b) {
        int y = DECK2 + 1;
        BlockState top = ModBlocks.HULL_PLATE_DARK_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int x = 26; x <= 37; x++) for (int z = -17; z <= -16; z++) b.set(x, y, z, top);
        for (int x : new int[]{27, 31, 35}) {
            b.set(x, y, -19, CrashSite.seat(Direction.SOUTH));
            b.set(x, y, -14, CrashSite.seat(Direction.NORTH));
            b.set(x, y + 1, -17, Blocks.FLOWER_POT.defaultBlockState());
            b.set(x + 1, y + 1, -16, Blocks.FLOWER_POT.defaultBlockState());
        }
        // The galley counter by the door.
        for (int x = 46; x <= 53; x++) b.set(x, y, -6, x == 49 ? Blocks.SMOKER.defaultBlockState() : x == 50 ? Blocks.BARREL.defaultBlockState() : DARK);
    }

    /** Deck 2, starboard: six bunks, a name over each, a lamp by each head. */
    private static void quarters(Builder b) {
        int y = DECK2 + 1;
        BlockState slab = ModBlocks.HULL_PLATE_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        for (int i = 0; i < BUNKS.length; i++) {
            int x = BUNK_X0 + i * BUNK_STEP;
            for (int z = Z1 - 3; z <= Z1 - 1; z++) {
                b.set(x, y, z, slab);
                b.set(x, y + 1, z, Blocks.WHITE_CARPET.defaultBlockState());
            }
            b.set(x - 2, y, Z1 - 1, DARK);                              // the lamp's pedestal (the lamp is a light cell)
            b.set(x + 2, y, Z1 - 1, Blocks.BARREL.defaultBlockState()); // a locker
            b.set(x, y + 3, Z1 - 1, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.NORTH));
            String name = BUNKS[i];
            b.data(x, y + 3, Z1 - 1, tag -> tag.put("front_text", signText(name)));
        }
    }

    private static CompoundTag signText(String line) {
        CompoundTag text = new CompoundTag();
        ListTag messages = new ListTag();
        messages.add(StringTag.valueOf("\"\""));
        messages.add(StringTag.valueOf("\"" + line + "\""));
        messages.add(StringTag.valueOf("\"\""));
        messages.add(StringTag.valueOf("\"\""));
        text.put("messages", messages);
        text.putString("color", "black");
        text.putBoolean("has_glowing_text", false);
        return text;
    }

    /** Deck 1, port: lockers and cases by the airlock. */
    private static void suitRoom(Builder b) {
        int y = DECK1 + 1;
        for (int x = 12; x <= 52; x += 4) {
            b.set(x, y, Z0 + 1, Blocks.BARREL.defaultBlockState());
            b.set(x, y + 1, Z0 + 1, DARK);
        }
        for (int x = 20; x <= 44; x += 12) b.set(x, y, -14, ModBlocks.SUPPLY_CASE.get().defaultBlockState());
    }

    /** Deck 1, starboard: the refuge, with the ship's first stores. */
    private static void refuge(Builder b) {
        int y = DECK1 + 1;
        for (int x = 16; x <= 48; x += 8) b.set(x, y, Z1 - 1, ModBlocks.SUPPLY_CASE.get().defaultBlockState());
        b.chest(32, y, 14, Direction.NORTH, ResourceLocation.fromNamespaceAndPath("allclear", "chests/porchlight_refuge"));
    }
}

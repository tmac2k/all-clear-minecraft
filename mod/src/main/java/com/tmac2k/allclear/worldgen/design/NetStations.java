package com.tmac2k.allclear.worldgen.design;

import static com.tmac2k.allclear.worldgen.design.NetKit.AIR;
import static com.tmac2k.allclear.worldgen.design.NetKit.BARS;
import static com.tmac2k.allclear.worldgen.design.NetKit.BEACON;
import static com.tmac2k.allclear.worldgen.design.NetKit.CONCRETE;
import static com.tmac2k.allclear.worldgen.design.NetKit.DARK;
import static com.tmac2k.allclear.worldgen.design.NetKit.LAMP;
import static com.tmac2k.allclear.worldgen.design.NetKit.POST;
import static com.tmac2k.allclear.worldgen.design.NetKit.ROD;
import static com.tmac2k.allclear.worldgen.design.NetKit.SLAB;
import static com.tmac2k.allclear.worldgen.design.NetKit.cable;
import static com.tmac2k.allclear.worldgen.design.NetKit.mod;
import static com.tmac2k.allclear.worldgen.design.NetKit.sign;

import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The net's five ground stations (Line of Sight, slice C), each drawn unrotated with its origin on the first free
 * block over the ground. The cells a player works (sockets, switches, the hand wheel) are named here in local
 * coordinates; {@code Net} turns them into world positions and runs the verbs.
 */
public final class NetStations {
    private NetStations() {}

    private static final BlockState COBWEB = Blocks.COBWEB.defaultBlockState();
    private static final BlockState SPRUCE_STAIRS = Blocks.SPRUCE_STAIRS.defaultBlockState();
    private static final BlockState SPRUCE_SLAB = Blocks.SPRUCE_SLAB.defaultBlockState();

    /** Where each slot's part comes out of its machine when the station comes back (local), or null where there is no part. */
    public static final int[][] HATCH = {null, null, Tower.CAGE, Dish.WHEEL, Exchange.RACK_FRONT, null};

    /** A white rag on a gate post: a dead station still catches the eye by day. */
    static void rag(Builder b, int x, int z) {
        if (!b.columnInChunk(x, z)) return;
        int g = b.ground(x, z);
        if (Math.abs(g) > 3 || !b.get(x, g + 2, z).is(POST.getBlock())) return;
        b.soft(x, g + 3, z, mod("supplementaries:flag_white", Blocks.WHITE_BANNER.defaultBlockState()));
    }

    /** A lighter's pad: seven by seven, corner lamps set flush, a yellow cross. */
    static void landingPad(Builder b, int cx, int cz) {
        for (int x = cx - 3; x <= cx + 3; x++)
            for (int z = cz - 3; z <= cz + 3; z++) {
                if (!b.columnInChunk(x, z)) continue;
                b.clearAbove(x, 0, z, 16);
                boolean corner = Math.abs(x - cx) == 3 && Math.abs(z - cz) == 3;
                boolean mark = (x == cx && Math.abs(z - cz) <= 1 || z == cz && Math.abs(x - cx) <= 1)
                        || (Math.abs(x - cx) == 3 || Math.abs(z - cz) == 3) && (x + z & 1) == 0 && !corner;
                b.set(x, -1, z, corner ? LAMP : mark ? Blocks.YELLOW_CONCRETE.defaultBlockState() : NetKit.paving(b, x, -1, z));
                b.foundation(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
            }
    }

    // ================================================================= 1. the field repeater

    /**
     * A field repeater: a seven-block pad inside a torn fence, a mast with two sector plates and a whip, a cabinet
     * with two empty cradles, a solar array on a post, and what the last technician left: a stool, a kettle, a log.
     */
    public static final class Repeater implements Design {
        public static final String NAME = "net_repeater";
        public static final int RADIUS = 8;
        /** The battery cradle, the board rack and the speaker between them; the beacon on the mast. */
        public static final int[] BATTERY = {-1, 0, -3}, BOARD = {1, 0, -3}, SPEAKER = {0, 0, -3}, TOP = {0, 16, 0};
        /** The cradle is a charger's empty clamp in the pack; fitted, a cell sits in it. */
        public static BlockState batteryEmpty() {
            return mod("ae2:charger", Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState());
        }

        public static BlockState batteryFitted() {
            return mod("ae2:energy_cell", Blocks.REDSTONE_BLOCK.defaultBlockState());
        }
        public static final BlockState BOARD_EMPTY = Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);

        public static BlockState speaker() {
            return Porchlight.turned(mod("supplementaries:speaker_block", Blocks.NOTE_BLOCK.defaultBlockState()), Direction.SOUTH);
        }

        public static BlockState boardFitted() {
            BlockState s = BOARD_EMPTY;
            for (var p : ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES) s = s.setValue(p, true);
            return s;
        }

        @Override
        public void build(Builder b) {
            for (int x = -7; x <= 7; x++)
                for (int z = -7; z <= 7; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    NetKit.clearGrowth(b, x, -2, z, 26);
                    if (Math.abs(x) <= 3 && Math.abs(z) <= 3) {
                        b.clearAbove(x, 0, z, 20);
                        // The pad: one corner has sunk and broken away.
                        boolean broken = x + z >= 5 && b.chance(x, -1, z, 76, 0.7);
                        b.set(x, -1, z, broken ? Blocks.COARSE_DIRT.defaultBlockState() : NetKit.paving(b, x, -1, z));
                        b.foundation(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
                        if (broken && b.chance(x, 0, z, 77, 0.5)) b.set(x, 0, z, Blocks.MOSS_CARPET.defaultBlockState());
                    }
                }
            NetKit.fence(b, -5, -5, 5, 5, 0, 5);
            sign(b, 1, 1, 6, Direction.SOUTH, "REPEATER 7", "COUNTY NET", "UNATTENDED", "KEEP GATE SHUT");
            rag(b, -1, 5);
            rag(b, 1, 5);

            // The mast: a girder on a footing, braced, two sector plates on a cross-arm, the beacon and the whip.
            for (int[] f : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                b.set(f[0], 0, f[1], NetKit.stairs(Blocks.STONE_BRICK_STAIRS.defaultBlockState(), f[0] > 0 ? Direction.WEST : f[0] < 0 ? Direction.EAST : f[1] > 0 ? Direction.NORTH : Direction.SOUTH));
            for (int y = 0; y < TOP[1]; y++) b.set(0, y, 0, NetKit.girder());
            // A second cross-arm higher up, a sector plate at each end of it, and a climbing ring.
            for (int x = -2; x <= 2; x++) if (x != 0) b.set(x, 12, 0, BARS);
            b.set(2, 13, 0, NetKit.plate(Direction.EAST));
            b.set(-2, 13, 0, NetKit.plate(Direction.WEST));
            for (int[] f : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(f[0], 10, f[1], BARS);
            for (int y : new int[] {3, 6}) {
                b.set(1, y, 0, BARS);
                b.set(-1, y, 0, BARS);
            }
            b.set(0, 8, 1, BARS);
            b.set(0, 8, -1, BARS);
            for (int y = 7; y <= 8; y++) {
                b.set(0, y, 2, NetKit.plate(Direction.SOUTH));
                b.set(0, y, -2, NetKit.plate(Direction.NORTH));
            }
            b.set(TOP[0], TOP[1], TOP[2], BEACON);
            b.set(0, TOP[1] + 1, 0, ROD);
            b.set(0, TOP[1] + 2, 0, mod("supplementaries:wind_vane", ROD));

            // The cabinet on the north edge: cradle, speaker, rack; a status lamp over the speaker; a rain hood.
            b.set(BATTERY[0], BATTERY[1], BATTERY[2], batteryEmpty());
            b.set(SPEAKER[0], SPEAKER[1], SPEAKER[2], speaker());
            b.set(BOARD[0], BOARD[1], BOARD[2], BOARD_EMPTY);
            b.set(-1, 1, -3, mod("factory_blocks:old_vents", Blocks.WAXED_WEATHERED_COPPER_GRATE.defaultBlockState()));
            b.set(0, 1, -3, LAMP);
            b.set(1, 1, -3, mod("factory_blocks:circuit", Blocks.WAXED_EXPOSED_CHISELED_COPPER.defaultBlockState()));
            for (int x = -1; x <= 1; x++) b.set(x, 2, -3, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
            b.set(-2, 0, -3, POST);
            b.set(-2, 1, -3, POST);
            b.set(2, 0, -3, POST);
            b.set(2, 1, -3, POST);
            b.set(-2, 2, -3, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
            b.set(2, 2, -3, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
            sign(b, -1, 1, -2, Direction.SOUTH, "BATTERY", "FIT BELOW");
            sign(b, 1, 1, -2, Direction.SOUTH, "SIGNAL BOARD", "FIT BELOW");
            // The cable run: cabinet to mast, and out to the array.
            b.set(0, 0, -2, cable(Direction.UP, false));
            b.set(2, 0, -2, cable(Direction.UP, true));
            b.set(3, 0, -2, cable(Direction.UP, true));

            // The solar array on its post, tilted panels in a row.
            b.set(3, 0, -3, POST);
            b.set(3, 1, -3, POST);
            BlockState panel = mod("powah:solar_panel_starter", Blocks.DAYLIGHT_DETECTOR.defaultBlockState());
            b.set(3, 2, -3, panel);
            b.set(3, 2, -2, panel);
            b.set(3, 2, -1, panel);
            b.set(3, 0, -1, POST);
            b.set(3, 1, -1, POST);

            // What the technician left by the gate.
            NetKit.campKettle(b, -3, 0, 2);
            b.set(-1, 0, 2, NetKit.stairs(SPRUCE_STAIRS, Direction.EAST));
            NetKit.crate(b, -3, 0, 3, Direction.UP, "allclear:signal_board", "minecraft:redstone*3", "minecraft:paper*3", "minecraft:copper_ingot*2", "minecraft:bread*2");
            sign(b, -2, 0, 3, Direction.EAST, "SPARES", "ONE BOARD", "BATTERY:", "MAKE YOUR OWN");
            b.set(-3, 0, 0, Blocks.FLOWER_POT.defaultBlockState());
            b.lectern(-3, 0, 1, Direction.EAST, NetBooks.repeater());
        }
    }

    // ================================================================= 2. the rooftop relay

    /**
     * A four-storey county relay office with a bite out of one corner: stairs that still stand to the first floor,
     * a ladder where the next flight fell, a floor with a gap in it, a roof hatch, and the relay on the roof. A
     * painted pad beside it for the lighter.
     */
    public static final class Rooftop implements Design {
        public static final String NAME = "net_rooftop";
        public static final int RADIUS = 22;
        static final int H = 6, ROOF = 29;
        /** The relay's breaker on the roof; the beacon; the middle of the landing pad; the watch room's log. */
        public static final int[] SWITCH = {0, ROOF + 2, -4}, TOP = {-3, ROOF + 10, -3}, LANDING = {-14, 0, 0}, LOG = {-4, 25, -1};
        /** The plant floor, where the gap is. */
        public static final int PLANT = 10;

        /** The bite out of the south-east corner: deeper nearer the corner. */
        static boolean gone(Builder b, int x, int y, int z) {
            double dc = Math.max(0, 7.5 - Math.hypot(x - 6, z - 6));
            return dc > 0 && y > ROOF + 1 - dc * 3.0 - b.noise(x, y / 2, z, 78) * 2.5;
        }

        @Override
        public void build(Builder b) {
            BlockState frame = DARK, floor = SLAB, pane = Blocks.GRAY_STAINED_GLASS_PANE.defaultBlockState();
            for (int x = -H; x <= H; x++)
                for (int z = -H; z <= H; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    b.clearAbove(x, 0, z, ROOF + 14);
                    b.foundation(x, 0, z, Blocks.STONE_BRICKS.defaultBlockState());
                    boolean edge = Math.abs(x) == H || Math.abs(z) == H;
                    boolean column = (Math.abs(x) == H || Math.abs(x) == 2) && Math.abs(z) == H || (Math.abs(z) == H || Math.abs(z) == 2) && Math.abs(x) == H;
                    for (int y = -1; y <= ROOF + 1; y++) {
                        if (y >= 0 && gone(b, x, y, z)) continue;
                        boolean slabLevel = (y + 1) % 5 == 0;                       // -1, 4, 9, 14, 19, 24, 29
                        if (y == ROOF + 1) {                                         // the parapet
                            if (edge && !b.chance(x, y, z, 79, 0.12)) b.set(x, y, z, column ? frame : Blocks.STONE_BRICK_WALL.defaultBlockState());
                            continue;
                        }
                        if (edge) {
                            int in = Math.floorMod(y + 1, 5);                        // 0 at a floor, 1..4 above it
                            boolean window = !column && (in == 3 || in == 4) && y > 0;
                            if (window) {
                                if (b.chance(x, y, z, 80, 0.3)) b.set(x, y, z, pane);
                            } else b.set(x, y, z, column || slabLevel ? frame : NetKit.concrete(b, x, y, z));
                        } else if (slabLevel) b.set(x, y, z, y == -1 ? NetKit.paving(b, x, y, z) : floor);
                    }
                }
            // The fallen corner, heaped where it came down.
            for (int x = 2; x <= 10; x++)
                for (int z = 2; z <= 10; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    boolean inside = x < H && z < H;
                    double hgt = 4.2 - Math.hypot(x - 7, z - 7) * 0.85 + b.noise(x, 0, z, 81) * 1.6;
                    int base = inside ? 0 : b.ground(x, z);
                    if (Math.abs(base) > 4) continue;
                    for (int dy = 0; dy < hgt; dy++)
                        b.soft(x, base + dy, z, b.pick(x, dy, z, 82, Blocks.COBBLESTONE.defaultBlockState(), CONCRETE, Blocks.STONE_BRICKS.defaultBlockState(),
                                Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), Blocks.ANDESITE.defaultBlockState()));
                }

            // The door, south, with a step and a plate.
            b.air(-1, 0, H, 0, 1, H);
            for (int x = -1; x <= 0; x++) for (int z = H + 1; z <= H + 3; z++) {
                b.clearAbove(x, 0, z, 3);
                b.foundation(x, 0, z, Blocks.COBBLESTONE.defaultBlockState());
            }
            sign(b, 1, 1, H + 1, Direction.SOUTH, "COUNTY RELAY", "2ND GROUP", "ROOF ACCESS", "STAFF ONLY");

            ground(b);
            first(b);
            second(b);
            records(b);
            battery(b);
            third(b);
            scaffold(b);
            roof(b);
            riser(b);
            pad(b);
            worn(b);
        }

        /** A ladder cell with something sound behind it, whatever the windows did to the wall. */
        private static void rung(Builder b, int x, int y, int z, Direction away) {
            b.set(x - away.getStepX(), y, z - away.getStepZ(), DARK);
            b.set(x, y, z, NetKit.ladder(away));
        }

        /** Forty years with a corner open to the weather: moss creeping in from the bite, a slab down here and there. */
        private static void worn(Builder b) {
            for (int y = 5; y <= 25; y += 5)
                for (int x = -H + 1; x <= H - 1; x++)
                    for (int z = -H + 1; z <= H - 1; z++) {
                        double d = Math.hypot(x - 6, z - 6);
                        if (d > 11 || !b.get(x, y, z).isAir() || !b.get(x, y - 1, z).isSolid()) continue;
                        if (b.chance(x, y, z, 86, 0.3 - d * 0.02)) b.set(x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
                        else if (d < 8 && b.chance(x, y, z, 87, 0.08)) b.set(x, y, z, b.chance(x, y, z, 88, 0.5) ? Blocks.COBBLESTONE_SLAB.defaultBlockState() : Blocks.STONE_BRICK_SLAB.defaultBlockState());
                    }
        }

        /** Floor 3, records: the stacks, a reading desk, and the ladder up buried under the ceiling that came down. */
        private static void records(Builder b) {
            int y = 15;
            for (int z = -2; z <= 1; z += 3)
                for (int x = -4; x <= -1; x++)
                    for (int dy = 0; dy <= 1; dy++) {
                        if (z == 1 && x == -1 && dy == 1) continue;                    // a shelf's top has come down
                        b.set(x, y + dy, z, b.chance(x, y + dy, z, 89, 0.3) ? Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH)
                                : Blocks.BOOKSHELF.defaultBlockState());
                    }
            b.set(0, y, 2, Blocks.BOOKSHELF.defaultBlockState());                      // and lies where it fell
            b.set(1, y, 2, Blocks.SPRUCE_SLAB.defaultBlockState());
            desk(b, 1, y, -2);
            for (int z = 3; z <= 5; z++) NetKit.crate(b, -5, y, z, Direction.EAST, z == 4 ? new String[] {"minecraft:book*3", "minecraft:paper*9", "minecraft:feather"} : new String[0]);
            NetKit.crate(b, -5, y + 1, 5, Direction.EAST, "minecraft:name_tag");
            sign(b, -4, y + 1, -5, Direction.SOUTH, "RECORDS", "RETURN FILES", "TO THE STACK");
            // The inside ladder went with the ceiling: its foot, and the heap on it.
            b.set(0, y, -5, NetKit.ladder(Direction.SOUTH));
            b.set(0, y, -6, DARK);
            b.set(0, y, -4, Blocks.COBBLESTONE.defaultBlockState());
            b.set(1, y, -5, Blocks.STONE_BRICKS.defaultBlockState());
            b.set(1, y + 1, -5, Blocks.COBBLESTONE_SLAB.defaultBlockState());
            b.set(1, y, -4, Blocks.STONE_BRICK_SLAB.defaultBlockState());
            b.set(0, y + 1, -4, SLAB);
            sign(b, 2, y + 1, -5, Direction.SOUTH, "LADDER DOWN", "USE SCAFFOLD", "EAST WALL");
            b.set(-5, y + 3, -5, COBWEB);
        }

        /** Floor 4, the battery room: the relay's own bank in two rows, cable between them, dead forty years. */
        private static void battery(Builder b) {
            int y = 20;
            BlockState cube = mod("mekanism:basic_energy_cube", Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState());
            BlockState cell = mod("powah:energy_cell_starter", Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState());
            for (int x = -4; x <= 0; x++) {
                b.set(x, y, -4, cube);
                b.set(x, y + 1, -4, x % 2 == 0 ? cell : cube);
                b.set(x, y, -1, x == -2 ? AIR : cube);                                 // one was carried off
                if (x != -2) b.set(x, y + 1, -1, x % 2 == 0 ? cube : cell);
                b.set(x, y, -3, cable(Direction.UP, true));
            }
            b.set(-5, y, -3, mod("factory_blocks:metalbox", Blocks.WAXED_WEATHERED_COPPER.defaultBlockState()));
            b.set(-5, y + 2, -3, LAMP);
            b.set(-5, y + 1, -3, mod("create:nixie_tube", Blocks.REDSTONE_LAMP.defaultBlockState()));
            sign(b, -3, y + 1, -5, Direction.SOUTH, "BATTERY ROOM", "NO FLAME", "NO KETTLE");
            NetKit.crate(b, -5, y, 2, Direction.EAST, "minecraft:redstone*8", "minecraft:copper_ingot*4");
            NetKit.crate(b, -5, y, 3, Direction.EAST);
            NetKit.crate(b, -5, y + 1, 3, Direction.EAST, "minecraft:glowstone_dust*3");
            NetKit.campKettle(b, -3, y, 4);                                            // somebody ignored the sign
            b.set(-2, y, 4, NetKit.stairs(SPRUCE_STAIRS, Direction.WEST));
            b.set(-5, y + 3, 5, COBWEB);
        }

        /**
         * The one leg outside: scaffold up the east face from the records floor past the battery room to the watch
         * room, a catwalk landing at each, in the open with the drop below.
         */
        private static void scaffold(Builder b) {
            int x = H + 1, z = -4;
            for (int xx = x; xx <= x + 1; xx++) for (int zz = -5; zz <= -1; zz++) if (b.columnInChunk(xx, zz)) NetKit.clearGrowth(b, xx, 0, zz, 34);
            BlockState scaffold = mod("create:andesite_scaffolding", NetKit.ladder(Direction.EAST));
            for (int y = 15; y <= 24; y++) {
                b.set(H, y, z, DARK);
                b.set(x, y, z, scaffold);
            }
            for (int level = 15; level <= 25; level += 5) {
                b.air(H, level, -3, H, level + 1, -3);                                 // the way through the wall
                b.set(x, level - 1, -3, NetKit.grating());
                b.set(x, level - 1, -2, NetKit.grating());
                if (level == 15) b.set(x, level - 1, z, NetKit.grating());
                b.set(x + 1, level, -3, BARS);
                b.set(x + 1, level, -2, BARS);
                b.set(x, level, -1, BARS);
            }
            // What holds it up: two poles from the ground and a tie into the wall at each landing.
            int g = b.ground(x, -2);
            if (Math.abs(g) <= 4) for (int y = g; y <= 13; y++) b.set(x, y, -2, POST);
            g = b.ground(x + 1, z);
            if (Math.abs(g) <= 4) for (int y = g; y <= 24; y++) b.set(x + 1, y, z, POST);
            sign(b, 5, 16, -2, Direction.WEST, "SCAFFOLD", "TO FLOORS", "4 AND 5");
            b.set(H, 16, -2, DARK);
        }

        /** The lobby: a counter, a board of names, the one flight of stairs that still stands. */
        private static void ground(Builder b) {
            for (int k = 0; k <= 4; k++) {
                b.set(-5, k, 3 - k, NetKit.stairs(k == 2 ? Blocks.COBBLESTONE_STAIRS.defaultBlockState() : Blocks.STONE_BRICK_STAIRS.defaultBlockState(), Direction.NORTH));
                for (int y = 0; y < k; y++) b.set(-5, y, 3 - k, Blocks.STONE_BRICKS.defaultBlockState());
                for (int y = k + 1; y <= 4; y++) b.set(-5, y, 3 - k, AIR);
            }
            b.set(-5, 4, 3, AIR);
            b.set(-4, 0, -1, BARS);                                   // what's left of the rail
            b.set(-4, 1, 0, BARS);
            for (int x = 1; x <= 4; x++) b.set(x, 0, 1, Blocks.POLISHED_ANDESITE.defaultBlockState());
            b.set(3, 1, 1, Blocks.FLOWER_POT.defaultBlockState());
            b.set(2, 0, -1, NetKit.stairs(SPRUCE_STAIRS, Direction.NORTH));
            sign(b, 0, 1, -5, Direction.SOUTH, "1 OFFICE", "2 PLANT  3 FILES", "4 BATTERY", "5 WATCH  ROOF");
            sign(b, 1, 1, -5, Direction.SOUTH, "STAIRS CLOSED", "ABOVE FLOOR 1", "USE LADDERS");
            NetKit.crate(b, 5, 0, -5, Direction.UP, "minecraft:paper*6", "minecraft:glass_bottle*2");
            NetKit.crate(b, 4, 0, -5, Direction.UP);
            b.set(-3, 0, -5, Blocks.POTTED_DEAD_BUSH.defaultBlockState());
            b.set(5, 3, -5, COBWEB);
            b.set(-5, 3, 5, COBWEB);
            b.set(-2, 0, 4, Blocks.MOSS_CARPET.defaultBlockState());
            b.set(-1, 0, 3, Blocks.MOSS_CARPET.defaultBlockState());
        }

        /** Floor 1, the office: desks, files, the kettle, and the ladder where the next flight was. */
        private static void first(Builder b) {
            int y = 5;
            for (int[] d : new int[][] {{-3, 2}, {0, 2}, {3, 0}}) desk(b, d[0], y, d[1]);
            for (int z = -5; z <= -3; z++) NetKit.crate(b, -5, y, z, Direction.EAST, z == -4 ? new String[] {"minecraft:paper*8", "minecraft:book*2", "minecraft:ink_sac"} : new String[0]);
            NetKit.crate(b, -5, y + 1, -5, Direction.EAST, "minecraft:spruce_planks*4", "minecraft:iron_ingot*3", "minecraft:redstone*4");
            b.set(-5, y + 1, -4, mod("farmersdelight:spruce_cabinet", Blocks.BOOKSHELF.defaultBlockState()));
            NetKit.kettle(b, 5, y, -5);
            b.set(4, y, -5, Blocks.POLISHED_ANDESITE.defaultBlockState());
            sign(b, 4, y + 1, -5, Direction.SOUTH, "KETTLE", "OFF AT NIGHT", "- MGMT");
            // The flight to floor 2 fell: its first two steps, and the rest in a heap.
            b.set(5, y, 3, NetKit.stairs(Blocks.STONE_BRICK_STAIRS.defaultBlockState(), Direction.NORTH));
            b.set(5, y + 1, 2, NetKit.stairs(Blocks.COBBLESTONE_STAIRS.defaultBlockState(), Direction.NORTH));
            b.set(5, y, 2, Blocks.STONE_BRICKS.defaultBlockState());
            b.set(5, y, 1, Blocks.COBBLESTONE.defaultBlockState());
            b.set(4, y, 1, Blocks.COBBLESTONE_SLAB.defaultBlockState());
            b.set(5, y, 0, Blocks.STONE_BRICK_SLAB.defaultBlockState());
            // The ladder run, bolted to the north wall, through the floor above.
            for (int yy = y; yy <= y + 4; yy++) rung(b, 3, yy, -5, Direction.SOUTH);
            sign(b, 2, y + 1, -5, Direction.SOUTH, "LADDER", "ONE AT A TIME");
            b.set(-5, y + 3, 5, COBWEB);
        }

        /** Floor 2, the plant: racks and a battery bank, and the gap where the floor went. */
        private static void second(Builder b) {
            int y = PLANT;
            // The floor went, wall to wall, five wide. Somebody laid one plank out over it and stopped.
            for (int z = -5; z <= 5; z++) for (int x = -2; x <= 2; x++) b.set(x, y - 1, z, AIR);
            b.set(2, y - 1, 1, Blocks.SPRUCE_PLANKS.defaultBlockState());
            // The plant: drives in rows down the east wall, the store along the south.
            for (int z = -4; z <= -1; z++) for (int dy = 0; dy <= (z == -2 ? 1 : 2); dy++)
                b.set(5, y + dy, z, Porchlight.turned(mod(dy == 1 ? "ae2:drive" : "refinedstorage:disk_drive", Blocks.CHISELED_BOOKSHELF.defaultBlockState()), Direction.WEST));
            for (int x = -5; x <= -3; x++) for (int dy = 0; dy <= (x == -4 ? 2 : 1); dy++)
                b.set(x, y + dy, 5, Porchlight.turned(mod(dy == 0 ? "ae2:drive" : "refinedstorage:disk_drive", Blocks.CHISELED_BOOKSHELF.defaultBlockState()), Direction.NORTH));
            for (int z = -3; z <= 3; z += 2) NetKit.rack(b, -5, y, z, 2, Direction.EAST, z + 3);
            b.set(-5, y + 2, -1, LAMP);
            b.set(-5, y + 2, 1, LAMP);
            sign(b, 4, y + 1, -5, Direction.SOUTH, "MIND THE", "FLOOR");
            // The second ladder, on the far side of the gap.
            for (int yy = y; yy <= y + 4; yy++) rung(b, -3, yy, -5, Direction.SOUTH);
            b.set(3, y, 5, COBWEB);
            NetKit.crate(b, -5, y, -5, Direction.UP, "minecraft:copper_ingot*4", "minecraft:iron_nugget*7");
        }

        /** Floor 5, the watch room: a cot, a desk at the window, the log, and the ladder to the hatch. */
        private static void third(Builder b) {
            int y = 25;
            NetKit.cot(b, -5, y, 2, Direction.SOUTH, Blocks.GRAY_BED.defaultBlockState());
            desk(b, 1, y, -4);
            desk(b, -1, y, 1);
            b.set(2, y, 0, Blocks.GRAY_CARPET.defaultBlockState());
            sign(b, -1, y + 1, -5, Direction.SOUTH, "WATCH BILL", "DAYS: R. LUND", "NIGHTS: K. OSEI", "RELIEF: NONE");
            b.set(-5, y, -4, mod("supplementaries:globe", Blocks.FLOWER_POT.defaultBlockState()));
            b.set(-5, y, -3, Blocks.BOOKSHELF.defaultBlockState());
            b.lectern(LOG[0], LOG[1], LOG[2], Direction.EAST, NetBooks.rooftop());
            b.set(-5, y, -1, Blocks.BOOKSHELF.defaultBlockState());
            b.set(-5, y + 1, -1, Blocks.CANDLE.defaultBlockState());
            NetKit.campKettle(b, -5, y, 0);
            NetKit.crate(b, -5, y, 4, Direction.UP, "minecraft:golden_carrot*2", "minecraft:bread*3", "minecraft:candle*2");
            b.set(-4, y, 3, Blocks.GRAY_CARPET.defaultBlockState());
            b.set(-4, y, 2, Blocks.GRAY_CARPET.defaultBlockState());
            for (int yy = y; yy <= y + 4; yy++) rung(b, -2, yy, 5, Direction.NORTH);
            sign(b, -3, y + 1, 5, Direction.NORTH, "ROOF", "RELAY POWER", "AT THE CABINET");
        }

        /** The roof: the hatch, the relay mast with its drum, the cabinet and its breaker, the array. */
        private static void roof(Builder b) {
            int y = ROOF + 1;
            b.set(-2, ROOF, 5, NetKit.ladder(Direction.NORTH));
            b.set(-3, y, 5, AIR);
            // The mast, stayed to the parapet corner.
            for (int yy = y; yy <= y + 8; yy++) b.set(-3, yy, -3, NetKit.girder());
            b.set(-3, y - 1, -3, DARK);
            b.set(TOP[0], TOP[1], TOP[2], BEACON);
            b.set(-3, TOP[1] + 1, -3, ROD);
            b.set(-3, TOP[1] + 2, -3, ROD);
            b.set(-4, y + 3, -3, BARS);
            b.set(-2, y + 3, -3, BARS);
            // The microwave drum on the mast, looking north-west.
            b.set(-3, y + 6, -4, BARS);
            for (int dx = -2; dx <= 2; dx++) for (int dy = -2; dy <= 2; dy++) {
                if (Math.abs(dx) == 2 && Math.abs(dy) == 2) continue;                  // a disc, not a box
                b.set(-3 + dx, y + 6 + dy, -5, dx == 0 && dy == 0 ? Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState());
            }
            b.set(1, y + 3, -5, mod("mekanism:industrial_alarm", Blocks.LIGHTNING_ROD.defaultBlockState()));
            b.set(-4, y + 1, -3, NetKit.plate(Direction.WEST));
            // The cabinet along the north parapet, breaker in the middle.
            NetKit.rack(b, -1, y, -5, 2, Direction.SOUTH, 1);
            b.set(0, y, -5, mod("factory_blocks:engineer", Blocks.WAXED_EXPOSED_CHISELED_COPPER.defaultBlockState()));
            b.set(0, y + 1, -5, mod("factory_blocks:engineer1", Blocks.WAXED_EXPOSED_COPPER.defaultBlockState()));
            NetKit.rack(b, 1, y, -5, 2, Direction.SOUTH, 4);
            for (int x = -1; x <= 1; x++) b.set(x, y + 2, -5, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
            b.set(0, y + 2, -5, LAMP);
            b.set(SWITCH[0], SWITCH[1], SWITCH[2], NetKit.lever(Direction.SOUTH, false));
            sign(b, 1, y + 1, -4, Direction.SOUTH, "RELAY POWER", "THROW ONCE", "WAIT FOR LAMP");
            // Cable: cabinet to mast, cabinet to the array.
            b.set(-2, y, -4, cable(Direction.UP, true));
            b.set(-1, y, -4, cable(Direction.UP, true));
            b.set(2, y, -4, cable(Direction.UP, true));
            // The array, on a low frame.
            BlockState panel = mod("powah:solar_panel_starter", Blocks.DAYLIGHT_DETECTOR.defaultBlockState());
            for (int x = 3; x <= 4; x++) for (int z = -5; z <= -3; z++) {
                b.set(x, y, z, z == -4 ? BARS : POST);
                b.set(x, y + 1, z, panel);
            }
            // Somebody sat up here.
            b.set(-5, y, 1, NetKit.stairs(SPRUCE_STAIRS, Direction.WEST));
            b.set(-5, y, 2, Blocks.FLOWER_POT.defaultBlockState());
            b.set(-5, y, 4, LAMP);
        }

        /** The cable riser up the west face: the one line of light a restored relay shows from the ground. */
        private static void riser(Builder b) {
            for (int y = 1; y <= ROOF; y++) b.set(-H - 1, y, -4, cable(Direction.WEST, false));
            b.set(-H - 1, 0, -4, mod("factory_blocks:metalbox", Blocks.WAXED_WEATHERED_COPPER.defaultBlockState()));
            b.foundation(-H - 1, 0, -4, Blocks.COBBLESTONE.defaultBlockState());
        }

        /** The lighter's pad, west of the building. */
        private static void pad(Builder b) {
            int cx = LANDING[0];
            landingPad(b, cx, 0);
            b.set(cx + 4, 0, -3, POST);
            b.set(cx + 4, 1, -3, POST);
            sign(b, cx + 4, 1, -2, Direction.SOUTH, "LANDING", "KEEP CLEAR", "LAMPS ON RELAY");
        }

        private static void desk(Builder b, int x, int y, int z) {
            b.set(x, y, z, NetKit.topSlab(SPRUCE_SLAB));
            b.set(x + 1, y, z, NetKit.topSlab(SPRUCE_SLAB));
            b.set(x, y, z + 1, NetKit.stairs(SPRUCE_STAIRS, Direction.SOUTH));
            if (b.chance(x, y, z, 83, 0.6)) b.set(x + 1, y + 1, z, Blocks.FLOWER_POT.defaultBlockState());
        }
    }

    // ================================================================= 3. the wilderness tower

    /**
     * A lattice tower three sections high on four legs, a ladder up its spine, two platforms, and a generator hut
     * beside it inside a torn fence: the engine, its tank and stack, a battery bank, a cot, the kettle.
     */
    public static final class Tower implements Design {
        public static final String NAME = "net_tower";
        public static final int RADIUS = 18;
        /** The starter lever, the engine it starts, the top of the stack, the beacon. */
        public static final int[] LEVER = {10, 1, -2}, ENGINE = {11, 0, -2}, STACK = {11, 6, -2}, TOP = {0, 34, 0};
        /** The bars over the racked mast section (and the cell under them), the frame it hangs in, the middle of the tower's own pad. */
        public static final int[] CAGE = {11, 1, 1}, FRAME = {12, 1, 1}, LANDING = {-12, 0, 0};
        /** The lamps that come on as the bank fills, a set per third: up the tower, and along the hut's west wall. */
        public static final int[][][] BANK = {{{1, 10, -2}, {-1, 10, 2}, {7, 2, -1}}, {{2, 19, -1}, {7, 2, 0}}, {{7, 2, 1}}};

        public static BlockState engine(boolean running) {
            return Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                    .setValue(BlockStateProperties.LIT, running);
        }

        @Override
        public void build(Builder b) {
            for (int x = -7; x <= 15; x++)
                for (int z = -7; z <= 7; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    NetKit.clearGrowth(b, x, -3, z, x <= 4 && Math.abs(z) <= 4 ? 44 : 14);
                }
            NetKit.fence(b, -7, -7, 15, 7, 4, 7);
            sign(b, 5, 1, 8, Direction.SOUTH, "TOWER 3", "COUNTY NET", "DANGER", "LIVE WHEN LIT");
            tower(b);
            hut(b);
            landingPad(b, LANDING[0], LANDING[2]);
            sign(b, LANDING[0] + 4, 1, -2, Direction.SOUTH, "LANDING", "KEEP CLEAR", "LAMPS ON BANK");
            b.set(LANDING[0] + 4, 0, -3, POST);
            b.set(LANDING[0] + 4, 1, -3, POST);
            rag(b, 3, 7);
            rag(b, 5, 7);
        }

        private static void tower(Builder b) {
            // Footings, one under each leg and the spine.
            for (int x = -3; x <= 3; x++)
                for (int z = -3; z <= 3; z++) {
                    boolean foot = Math.abs(x) >= 2 && Math.abs(z) >= 2 || Math.abs(x) <= 1 && Math.abs(z) <= 1;
                    if (!foot || !b.columnInChunk(x, z)) continue;
                    b.clearAbove(x, 0, z, 4);
                    b.set(x, -1, z, NetKit.paving(b, x, -1, z));
                    b.foundation(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
                }
            // The spine, with the ladder up its south face.
            for (int y = 0; y <= 26; y++) {
                b.set(0, y, 0, DARK);
                b.set(0, y, 1, NetKit.ladder(Direction.SOUTH));
            }
            // Three sections of legs, each a block in from the last; a ring of bars at every fourth level, and a girder diagonal up two faces of each.
            for (int y = 0; y <= 26; y++) {
                int w = 3 - y / 9;
                for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) b.set(sx * w, y, sz * w, NetKit.girder());
                boolean ring = y % 9 == 8 || y % 9 == 4;
                if (w > 1 && !ring) {
                    int run = 2 * w - 1, k = Math.floorMod(y % 9, 2 * run - 2);
                    int i = -w + 1 + (k < run ? k : 2 * run - 2 - k);
                    b.set(i, y, -w, NetKit.girder());
                    b.set(w, y, -i, NetKit.girder());
                }
                for (int i = -w + 1; i <= w - 1; i++) {
                    boolean brace = ring;
                    if (!brace) continue;
                    b.set(i, y, -w, BARS);
                    if (w > 1 || i != 0) b.set(i, y, w, BARS);
                    b.set(-w, y, i, BARS);
                    b.set(w, y, i, BARS);
                }
            }
            // The platforms at the section breaks, open where the ladder comes through.
            for (int level : new int[] {9, 18}) {
                int w = 3 - level / 9 + 1;
                for (int x = -w; x <= w; x++)
                    for (int z = -w; z <= w; z++) {
                        if (x == 0 && (z == 0 || z == 1)) continue;
                        if (Math.abs(x) == w && Math.abs(z) == w) continue;
                        b.set(x, level, z, NetKit.grating());
                    }
                for (int i = -w; i <= w; i++) {
                    if (Math.abs(i) == w) continue;
                    b.set(i, level + 1, -w, BARS);
                    b.set(-w, level + 1, i, BARS);
                    b.set(w, level + 1, i, BARS);
                    b.set(i, level + 1, w, BARS);
                }
            }
            b.set(1, 10, -2, LAMP);
            b.set(-1, 10, 2, LAMP);
            // Sector plates round the upper section, and a pair on the lower one.
            for (int y = 20; y <= 22; y++) {
                b.set(2, y, 0, NetKit.plate(Direction.EAST));
                b.set(-2, y, 0, NetKit.plate(Direction.WEST));
                b.set(0, y, -2, NetKit.plate(Direction.NORTH));
            }
            for (int dy = 0; dy <= 1; dy++) for (int dz = 0; dz <= 1; dz++) b.set(-3, 13 + dy, -1 + dz, NetKit.plate(Direction.WEST));
            // The top: a thinner mast, the beacon, the whip. A cache for whoever climbs.
            for (int y = 27; y <= 33; y++) b.set(0, y, 0, POST);
            b.set(1, 30, 0, BARS);
            b.set(-1, 30, 0, BARS);
            b.set(0, 27, 1, AIR);
            b.set(TOP[0], TOP[1], TOP[2], BEACON);
            b.set(0, 35, 0, ROD);
            b.set(0, 36, 0, ROD);
            b.set(2, 19, -1, LAMP);
            NetKit.crate(b, 0, 19, -2, Direction.UP, "minecraft:golden_apple", "minecraft:golden_carrot*4", "minecraft:paper");
            // The riser: cable from the hut to the spine.
            for (int x = 1; x <= 6; x++) {
                if (!b.columnInChunk(x, 0)) continue;
                int g = x <= 1 ? 0 : b.ground(x, 0);
                if (Math.abs(g) <= 2) b.soft(x, g, 0, cable(Direction.UP, true));
            }
        }

        private static void hut(Builder b) {
            BlockState wall = Blocks.STONE_BRICKS.defaultBlockState(), roof = Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB.defaultBlockState();
            for (int x = 7; x <= 13; x++)
                for (int z = -3; z <= 2; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    b.clearAbove(x, 0, z, 10);
                    b.set(x, -1, z, NetKit.paving(b, x, -1, z));
                    b.foundation(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
                    boolean edge = x == 7 || x == 13 || z == -3 || z == 2;
                    if (edge) for (int y = 0; y <= 3; y++)
                        b.set(x, y, z, y == 0 ? wall : b.chance(x, y, z, 84, 0.12) ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                                : b.chance(x, y, z, 85, 0.1) ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : NetKit.concrete(b, x, y, z));
                }
            for (int x = 6; x <= 14; x++) for (int z = -4; z <= 3; z++) b.set(x, 4, z, roof);
            b.air(7, 0, 0, 7, 1, 0);                                              // the door, facing the tower
            for (int z = -1; z <= 1; z++) b.set(7, 2, z, LAMP);                   // the bank's three lamps, one a third
            for (int x = 9; x <= 11; x++) b.set(x, 2, 2, BARS);                   // the window
            sign(b, 6, 1, 1, Direction.WEST, "GENERATOR", "HUT", "EAR DEFENCE", "WHEN RUNNING");
            b.set(7, 1, 1, wall);
            // One machine, read from the east wall round: tank, engine, flywheel over it, the alternator under the starter, and the bank.
            b.set(ENGINE[0], ENGINE[1], ENGINE[2], engine(false));
            BlockState tank = mod("create:fluid_tank", Blocks.WAXED_EXPOSED_COPPER.defaultBlockState());
            b.set(12, 0, -2, tank);
            b.set(12, 1, -2, tank);
            b.set(12, 2, -2, mod("create:copper_valve_handle", Blocks.LIGHTNING_ROD.defaultBlockState()));
            b.set(11, 1, -2, mod("create:flywheel", Blocks.WAXED_WEATHERED_COPPER_GRATE.defaultBlockState()));
            for (int y = 2; y < STACK[1]; y++) b.set(11, y, -2, mod("factory_blocks:exhaust", POST));
            b.set(11, 4, -2, mod("factory_blocks:exhaust", DARK));
            b.set(11, STACK[1], -2, mod("create:steam_whistle", POST));
            b.set(10, 0, -2, mod("createaddition:alternator", Blocks.WAXED_EXPOSED_CHISELED_COPPER.defaultBlockState()));
            b.set(LEVER[0], LEVER[1], LEVER[2], NetKit.floorLever(Direction.SOUTH, false));
            sign(b, 10, 2, -2, Direction.SOUTH, "STARTER", "THROW LEVER", "IF SHE COUGHS", "THROW AGAIN");
            // The battery bank on the east wall, its lamp over it; cable to the door.
            BlockState bank = mod("createaddition:modular_accumulator", Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState());
            for (int z = -1; z <= 0; z++) for (int y = 0; y <= 1; y++) b.set(12, y, z, bank);
            b.set(12, 2, 0, LAMP);
            // The spare mast section, racked for the relay crews behind bars that let go when the bank is up.
            b.set(12, 0, 1, DARK);
            b.set(CAGE[0], CAGE[1], CAGE[2], BARS);
            b.set(CAGE[0], CAGE[1] - 1, CAGE[2], BARS);
            sign(b, 12, 2, 1, Direction.WEST, "RELAY CREWS", "SPARE MAST", "LOCKED TILL", "BANK IS UP");
            for (int x = 8; x <= 11; x++) b.set(x, 0, 0, cable(Direction.UP, true));
            // The cot, the kettle, the log, a parts crate.
            NetKit.cot(b, 8, 0, 1, Direction.EAST, Blocks.GRAY_BED.defaultBlockState());
            NetKit.kettle(b, 8, 0, -2);
            b.lectern(9, 0, -2, Direction.SOUTH, NetBooks.tower());
            b.set(12, 3, -2, COBWEB);
            b.set(8, 3, 1, COBWEB);
            // Fuel drums outside the north wall, one on its side; a workbench under the eave.
            NetKit.crate(b, 9, drop(b, 9, -5), -5, Direction.UP, "minecraft:coal*6");
            NetKit.crate(b, 10, drop(b, 10, -5), -5, Direction.UP);
            NetKit.crate(b, 12, drop(b, 12, -5), -5, Direction.EAST);
            b.set(13, drop(b, 13, 4), 4, Blocks.CRAFTING_TABLE.defaultBlockState());
        }

        private static int drop(Builder b, int x, int z) {
            int g = b.ground(x, z);
            return Math.abs(g) > 3 ? 0 : g;
        }
    }

    // ================================================================= 4. the microwave station

    /**
     * One end of a microwave hop: a dish seven across on a lattice pedestal over a concrete drum. The near end
     * (variant below 16: the azimuth step the far end lies on) has the hand wheel, a readout and an equipment
     * shelter; the far end (variant 16 + the step it looks along) stands alone, still aimed.
     */
    public static final class Dish implements Design {
        public static final String NAME = "net_dish";
        public static final int RADIUS = 12;
        /** The dish's pivot, the hand wheel and the readout plate up on the deck under it, the lamp on top of the yoke. */
        public static final int[] PIVOT = {0, 16, 0}, WHEEL = {0, 10, 1}, READOUT = {0, 9, 1}, TOP = {0, 22, 0};
        /** The deck's standing level; where the oscillator's oven lets go of its crystal, and the oven's own lamp. */
        public static final int DECK = 9;
        public static final int[] OVEN = {7, 0, 0}, OVEN_LAMP = {7, 1, -1};
        /** The alignment log's lectern in the shelter (near end only). */
        public static final int[] LOG = {6, 0, 1};
        /** How far off its mark the near dish was left. */
        public static final int LEFT_OFF = 6;

        /** The hand wheel: a valve handle in the pack, a grindstone without it. */
        public static BlockState wheel() {
            return Porchlight.turned(mod("create:copper_valve_handle", Blocks.GRINDSTONE.defaultBlockState()
                    .setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)), Direction.SOUTH);
        }

        @Override
        public void build(Builder b) {
            boolean far = b.variant >= NetKit.DISH_STEPS;
            int target = Math.floorMod(b.variant, NetKit.DISH_STEPS);
            int step = far ? target : Math.floorMod(target + LEFT_OFF, NetKit.DISH_STEPS);
            for (int x = -6; x <= 9; x++)
                for (int z = -6; z <= 6; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    NetKit.clearGrowth(b, x, -3, z, 30);
                    if (Math.abs(x) <= NetKit.DISH_R) b.clearAbove(x, 9, z, 14);
                    if (Math.abs(x) <= 3 && Math.abs(z) <= 3) {
                        b.clearAbove(x, 0, z, 18);
                        b.set(x, -1, z, NetKit.paving(b, x, -1, z));
                        b.foundation(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            // The drum, the lattice (carried up past the deck, so the head sits on a pedestal and not a stalk), the deck, the yoke.
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                b.set(x, 0, z, DARK);
                b.set(x, 1, z, NetKit.concrete(b, x, 1, z));
            }
            for (int y = 2; y <= DECK + 1; y++) {
                for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) b.set(sx, y, sz, NetKit.girder());
                if (y == 4 || y == 7) for (int[] c : new int[][] {{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) b.set(c[0], y, c[1], BARS);
            }
            // The deck: five by five under the dish, a rail outboard of it, and the ladder up the west face.
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                boolean rail = Math.abs(x) == 3 || Math.abs(z) == 3;
                if (!rail) {
                    if (Math.abs(x) != 1 || Math.abs(z) != 1) b.set(x, DECK - 1, z, x == 0 && z == 0 ? DARK : NetKit.grating());
                } else if (!(x == -3 && z == 0)) {
                    b.set(x, DECK - 1, z, BARS);
                    b.set(x, DECK, z, BARS);
                }
            }
            for (int y = 0; y <= DECK - 1; y++) {
                b.set(-2, y, 0, DARK);
                b.set(-3, y, 0, NetKit.ladder(Direction.WEST));
            }
            for (int y = 2; y <= PIVOT[1] - 1; y++) b.set(0, y, 0, DARK);
            for (NetKit.DishCell c : NetKit.dish(step)) b.set(c.x(), PIVOT[1] + c.y(), c.z(), NetKit.dishBlock(c, false));
            b.set(TOP[0], TOP[1], TOP[2], BEACON);                                  // the lamp on the yoke's hoop: the head turns under it
            // Guy footings at two corners, a lamp on each.
            for (int[] c : new int[][] {{-3, -3}, {3, 3}}) {
                b.set(c[0], 0, c[1], DARK);
                b.set(c[0], 1, c[1], LAMP);
            }
            if (far) {
                sign(b, 0, 1, 2, Direction.SOUTH, "HOP 4 FAR END", "UNATTENDED", "DO NOT", "TRAVERSE");
                NetKit.rack(b, 3, 0, -3, 2, Direction.SOUTH, 2);
                return;
            }
            b.set(WHEEL[0], WHEEL[1], WHEEL[2], wheel());
            readout(b, step, 0);
            sign(b, 0, 1, 2, Direction.SOUTH, "TRAVERSE", "WHEEL ON DECK", "TURN BY EAR", "THEN LOOK FAR");
            b.set(0, 0, 2, cable(Direction.UP, false));
            shelter(b, target);
        }

        /** The readout plate beside the wheel: the azimuth in degrees and how much of the far end it hears. */
        public static void readout(Builder b, int step, int bars) {
            sign(b, READOUT[0], READOUT[1], READOUT[2], Direction.SOUTH, "AZIMUTH", String.format("%03d", step * 360 / NetKit.DISH_STEPS), "SIGNAL", meter(bars));
        }

        public static String meter(int bars) {
            return "#".repeat(Math.max(0, Math.min(5, bars))) + "-".repeat(5 - Math.max(0, Math.min(5, bars)));
        }

        /** An open-fronted equipment shelter east of the pedestal: racks, the oscillator cabinet, the alignment log, the kettle. */
        private static void shelter(Builder b, int target) {
            for (int x = 5; x <= 9; x++)
                for (int z = -2; z <= 1; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    b.clearAbove(x, 0, z, 8);
                    b.set(x, -1, z, NetKit.paving(b, x, -1, z));
                    b.foundation(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
                    boolean back = z == -2, side = x == 5 || x == 9;
                    if (back || side && z < 1) for (int y = 0; y <= 2; y++) b.set(x, y, z, y == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : NetKit.concrete(b, x, y, z));
                    if (side && z == 1) for (int y = 0; y <= 2; y++) b.set(x, y, z, POST);
                }
            for (int x = 4; x <= 10; x++) for (int z = -3; z <= 2; z++) b.set(x, 3, z, Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB.defaultBlockState());
            NetKit.rack(b, 6, 0, -1, 2, Direction.SOUTH, 0);
            b.set(7, 0, -1, mod("ae2:crystal_resonance_generator", Blocks.WAXED_EXPOSED_CHISELED_COPPER.defaultBlockState()));
            b.set(7, 1, -1, LAMP);
            NetKit.rack(b, 8, 0, -1, 1, Direction.SOUTH, 3);
            b.set(8, 1, -1, mod("create:stressometer", Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState()));   // the level meter
            for (int x = 6; x <= 8; x += 2) b.set(x, 2, -1, mod("create:nixie_tube", Blocks.REDSTONE_LAMP.defaultBlockState()));
            sign(b, 7, 2, -1, Direction.SOUTH, "OSCILLATOR", "OVEN", "DO NOT OPEN", "WHEN WARM");
            b.lectern(LOG[0], LOG[1], LOG[2], Direction.SOUTH, NetBooks.dish(target * 360 / NetKit.DISH_STEPS));
            NetKit.campKettle(b, 8, 0, 0);
            b.set(8, 0, 1, NetKit.stairs(SPRUCE_STAIRS, Direction.NORTH));
            for (int x = 2; x <= 4; x++) b.set(x, 0, 2, cable(Direction.UP, true));
        }
    }

    // ================================================================= 5. the regional bunker

    /**
     * The regional exchange: a blockhouse over a stair, and below it a guard room, the exchange with its racks and
     * its logs, a dead power room and a mess where the last watch lived. Dark until the rack is woken; not empty.
     */
    public static final class Exchange implements Design {
        public static final String NAME = "net_bunker";
        public static final int RADIUS = 32;
        /** Standing level below, the floor block under it, and the ceiling block. */
        public static final int LOW = -10, FLOOR = -11, CEIL = -6;

        public static BlockState rack() {
            return Porchlight.turned(ModBlocks.COMMS_RACK.get().defaultBlockState(), Direction.SOUTH);
        }
        /** The working set on the exchange's north wall; the stub mast's beacon on the blockhouse. */
        public static final int[] RACK = {0, LOW + 1, -27}, TOP = {2, 11, -2};
        /** Where the set gives up its core; the door release at the guard desk; the changeover in the power room; the exchange's door (its lower half). */
        public static final int[] RACK_FRONT = {0, LOW + 1, -26}, DOOR_LEVER = {-3, LOW + 1, -15}, CHANGEOVER = {-13, LOW + 1, -22}, DOOR = {0, LOW, -18};
        /** What the changeover feeds: the ceiling cable from the power room to Set 5 and the lamp over it, as a box of two corners. */
        public static final int[][] FEED = {{-13, LOW + 2, -27}, {0, LOW + 3, -24}};
        /** Where the one Restless left down here stands, in the mess. */
        public static final int[] MESS = {10, LOW, -24};

        public static BlockState door(boolean upper, boolean open) {
            return Blocks.IRON_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.NORTH)
                    .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, open)
                    .setValue(net.minecraft.world.level.block.DoorBlock.HALF, upper ? net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER
                            : net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER);
        }

        private static void room(Builder b, int x0, int z0, int x1, int z1) {
            for (int x = x0 - 1; x <= x1 + 1; x++)
                for (int z = z0 - 1; z <= z1 + 1; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    boolean wall = x < x0 || x > x1 || z < z0 || z > z1;
                    for (int y = FLOOR; y <= CEIL; y++) {
                        if (wall || y == FLOOR || y == CEIL) {
                            b.set(x, y, z, y == FLOOR ? NetKit.paving(b, x, y, z) : y == CEIL ? DARK : NetKit.concrete(b, x, y, z));
                        } else b.set(x, y, z, AIR);
                    }
                }
        }

        private static void doorway(Builder b, int x, int z) {
            b.set(x, LOW, z, AIR);
            b.set(x, LOW + 1, z, AIR);
        }

        @Override
        public void build(Builder b) {
            // Below first, so the stair cuts into it. Guard room, exchange, power room, mess.
            room(b, -3, -17, 3, -12);
            room(b, -5, -27, 5, -19);
            room(b, -13, -26, -7, -20);
            room(b, 7, -26, 13, -20);
            b.set(DOOR[0], DOOR[1], DOOR[2], door(false, false));
            b.set(DOOR[0], DOOR[1] + 1, DOOR[2], door(true, false));
            doorway(b, -6, -23);
            doorway(b, 6, -23);
            blockhouse(b);
            stair(b);
            guard(b);
            exchange(b);
            power(b);
            mess(b);
        }

        private static void blockhouse(Builder b) {
            // Nothing grows within ten blocks of the blockhouse: it is low, and a tree in front of it hides it whole.
            for (int x = -12; x <= 12; x++)
                for (int z = -12; z <= 13; z++) {
                    if (!b.columnInChunk(x, z)) continue;
                    NetKit.clearGrowth(b, x, -3, z, 26);
                    if (Math.abs(x) > 2 || z > 2) continue;
                    b.clearAbove(x, 0, z, 12);
                    b.set(x, -1, z, NetKit.paving(b, x, -1, z));
                    b.foundation(x, -1, z, Blocks.COBBLESTONE.defaultBlockState());
                    boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
                    for (int y = 0; y <= 3; y++) if (edge) b.set(x, y, z, y == 3 || Math.abs(x) == 2 && Math.abs(z) == 2 ? DARK : NetKit.concrete(b, x, y, z));
                    b.set(x, 4, z, edge ? Blocks.SMOOTH_STONE_SLAB.defaultBlockState() : SLAB);
                }
            b.air(0, 0, 2, 0, 1, 2);                                                  // the door: the plate hangs open
            sign(b, 1, 1, 3, Direction.SOUTH, "REGIONAL", "EXCHANGE", "AUTHORISED", "STAFF ONLY");
            for (int x : new int[] {-2, 2}) for (int y = 1; y <= 2; y++) b.set(x, y, 0, BARS);   // slits
            // A short stub mast with a sector plate each side, and a vent cowl: nothing on this roof stands tall.
            for (int y = 5; y < TOP[1]; y++) b.set(TOP[0], y, TOP[2], NetKit.girder());
            for (int[] c : new int[][] {{1, 0}, {-1, 0}}) b.set(TOP[0] + c[0], 8, TOP[2] + c[1], BARS);
            b.set(TOP[0] - 1, 9, TOP[2], NetKit.plate(Direction.WEST));
            b.set(TOP[0] + 1, 9, TOP[2], NetKit.plate(Direction.EAST));
            // The compound: what is left of the wire, two whip aerials leaning in with a low wire slung between them, the fuel bund, a blast wall.
            NetKit.fence(b, -7, -7, 7, 8, 0, 8);
            rag(b, -1, 8);
            rag(b, 1, 8);
            // And one rag flown high, on a pole by the gate: this station has no mast to see it by.
            if (b.columnInChunk(3, 9)) {
                int g = b.ground(3, 9);
                if (Math.abs(g) <= 3) {
                    b.set(3, g, 9, DARK);
                    for (int y = 1; y <= 6; y++) b.set(3, g + y, 9, POST);
                    b.set(3, g + 7, 9, mod("supplementaries:flag_white", Blocks.WHITE_BANNER.defaultBlockState()));
                    b.set(2, g + 6, 9, Blocks.WHITE_WOOL.defaultBlockState());
                    b.set(2, g + 5, 9, Blocks.WHITE_CARPET.defaultBlockState());
                }
            }
            for (int[] c : new int[][] {{-5, -5}, {5, -5}}) {
                int g = b.ground(c[0], c[1]);
                if (Math.abs(g) > 3) continue;
                int in = c[0] < 0 ? 1 : -1;
                b.set(c[0], g, c[1], DARK);
                for (int y = 1; y <= 7; y++) b.set(c[0] + in * (y / 3), g + y, c[1], y < 4 ? POST : ROD);
                if (c[0] < 0) for (int x = -3; x <= 3; x++)
                    b.set(x, g + 6, c[1], Blocks.CHAIN.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            for (int x = -1; x <= 1; x++) {
                int g = b.ground(x, 6);
                if (Math.abs(g) > 2) continue;
                b.set(x, g, 6, DARK);
                b.set(x, g + 1, 6, x == 0 ? DARK : Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
            }
            for (int z = -1; z <= 0; z++) {
                int g = b.ground(5, z);
                if (Math.abs(g) > 2) continue;
                b.set(5, g, z, mod("mekanism:basic_fluid_tank", Blocks.WAXED_WEATHERED_COPPER.defaultBlockState()));
                b.set(5, g + 1, z, Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB.defaultBlockState());
            }
            for (int x = -3; x <= 3; x += 6) for (int z = -2; z <= 2; z += 4) {      // buttresses
                int g = b.ground(x, z);
                if (Math.abs(g) > 2) continue;
                for (int y = g; y <= 0; y++) b.set(x, y, z, DARK);
                b.set(x, 1, z, NetKit.stairs(Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState(), x < 0 ? Direction.EAST : Direction.WEST));
            }
            b.set(TOP[0], TOP[1], TOP[2], BEACON);
            b.set(TOP[0], TOP[1] + 1, TOP[2], ROD);
            b.set(-1, 5, 1, mod("factory_blocks:vent", Blocks.WAXED_WEATHERED_COPPER_GRATE.defaultBlockState()));
            b.set(-1, 5, -1, POST);
            b.set(-1, 6, -1, POST);
            b.set(1, 0, 1, LAMP);
            NetKit.crate(b, -1, 0, 1, Direction.UP, "minecraft:torch*8", "minecraft:bread*2");
            sign(b, 1, 2, -1, Direction.SOUTH, "BELOW:", "WATCH ROOM", "EXCHANGE", "MIND THE STEPS");
            b.set(1, 2, -2, DARK);
        }

        /** Ten steps down, north, one block wide, lined. */
        private static void stair(Builder b) {
            for (int k = 0; k <= 9; k++) {
                int y = -1 - k, z = -1 - k;
                for (int x = -1; x <= 1; x++) {
                    for (int yy = y - 1; yy <= y + 4; yy++) {
                        boolean open = x == 0 && yy >= y && yy <= y + 3;
                        if (open) b.set(x, yy, z, AIR);
                        else if (yy < 0 || z < -2) b.set(x, yy, z, NetKit.concrete(b, x, yy, z));
                    }
                }
                b.set(0, y, z, NetKit.stairs(Blocks.STONE_BRICK_STAIRS.defaultBlockState(), Direction.SOUTH));
                if (k % 4 == 2) b.set(0, y + 3, z, cable(Direction.DOWN, false));
            }
            // The foot of the stair opens into the guard room.
            for (int y = LOW; y <= LOW + 2; y++) b.set(0, y, -11, AIR);
        }

        /** The guard room: a desk behind bars, lockers, the sign-in book. */
        private static void guard(Builder b) {
            for (int x = -3; x <= -1; x++) b.set(x, LOW, -14, x == -1 ? POST : Blocks.POLISHED_ANDESITE.defaultBlockState());
            for (int x = -3; x <= -2; x++) b.set(x, LOW + 1, -14, BARS);
            // The door release, behind the barred desk where the guard could reach it and a visitor could not.
            b.set(DOOR_LEVER[0], DOOR_LEVER[1], DOOR_LEVER[2], NetKit.lever(Direction.EAST, false));
            sign(b, -3, LOW + 2, -15, Direction.EAST, "DOOR RELEASE", "EXCHANGE");
            b.set(-3, LOW, -16, NetKit.stairs(SPRUCE_STAIRS, Direction.NORTH));
            b.lectern(-2, LOW, -15, Direction.EAST, NetBooks.signIn());
            for (int z = -16; z <= -14; z++) {
                NetKit.crate(b, 3, LOW, z, Direction.WEST, z == -15 ? new String[] {"minecraft:iron_helmet", "minecraft:bread*4", "minecraft:torch*6"} : new String[0]);
                b.set(3, LOW + 1, z, NetKit.plate(Direction.WEST));
            }
            b.set(-3, LOW + 3, -13, LAMP);
            b.set(3, LOW + 3, -17, COBWEB);
            sign(b, 1, LOW + 1, -17, Direction.SOUTH, "EXCHANGE", "QUIET PLEASE", "SETS ARE LIVE");
            for (int z = -17; z <= -12; z++) b.set(0, LOW + 3, z, cable(Direction.DOWN, false));
        }

        /** The exchange: two aisles of racks, the working set on the north wall, three logs on the long desk. */
        private static void exchange(Builder b) {
            for (int z = -25; z <= -21; z++) {
                if (z == -23) continue;
                NetKit.rack(b, -3, LOW, z, 3, Direction.EAST, z);
                NetKit.rack(b, 3, LOW, z, 3, Direction.WEST, z + 2);
            }
            // The north wall: dead sets either side of the one that answers.
            for (int x = -4; x <= 4; x++) {
                if (x == 0) continue;
                b.set(x, LOW, -27, Blocks.POLISHED_ANDESITE.defaultBlockState());
                b.set(x, LOW + 1, -27, Math.abs(x) % 2 == 1 ? Porchlight.turned(ModBlocks.MONITOR.get().defaultBlockState(), Direction.SOUTH)
                        : mod("ae2:wireless_access_point", Blocks.WAXED_EXPOSED_CHISELED_COPPER.defaultBlockState()));
            }
            b.set(0, LOW, -27, Blocks.POLISHED_ANDESITE.defaultBlockState());
            b.set(RACK[0], RACK[1], RACK[2], rack());
            b.set(0, LOW + 2, -27, LAMP);
            sign(b, 1, LOW + 2, -27, Direction.SOUTH, "SET 5", "KEYSTONE BAND", "LAST TESTED", "SEE LOG");
            b.set(1, LOW + 2, -28, CONCRETE);
            // The long desk, south of the aisle, with the logs in order.
            b.lectern(-1, LOW, -20, Direction.SOUTH, NetBooks.lastWatch());
            b.lectern(0, LOW, -20, Direction.SOUTH, NetBooks.traffic());
            b.lectern(1, LOW, -20, Direction.SOUTH, NetBooks.handover());
            b.set(-2, LOW, -20, NetKit.topSlab(SPRUCE_SLAB));
            b.set(2, LOW, -20, NetKit.topSlab(SPRUCE_SLAB));
            b.set(-2, LOW + 1, -20, Blocks.FLOWER_POT.defaultBlockState());
            b.set(0, LOW, -19, AIR);
            // The room's own lamps are dead for good: it stays the colour of the screens, and one amber set.
            for (int x = -4; x <= 4; x += 4) b.set(x, LOW + 3, -23, Blocks.REDSTONE_LAMP.defaultBlockState());
            // The feed from the power room: along the ceiling and down the wall to Set 5.
            for (int x = -5; x <= 0; x++) b.set(x, LOW + 3, -24, cable(Direction.DOWN, true));
            for (int z = -26; z <= -25; z++) b.set(0, LOW + 3, z, cable(Direction.DOWN, false));
            for (int x = -3; x <= 3; x += 6) b.set(x, LOW, -23, mod("ae2:controller", Blocks.WAXED_OXIDIZED_CHISELED_COPPER.defaultBlockState()));
            b.set(-5, LOW + 3, -19, COBWEB);
            b.set(5, LOW + 3, -27, COBWEB);
        }

        /** The power room: a bank of cells that ran flat, the changeover board, drums. */
        private static void power(Builder b) {
            BlockState cell = mod("mekanism:basic_energy_cube", Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState());
            BlockState flat = mod("mekanism:basic_induction_cell", Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState());
            for (int x = -12; x <= -9; x++) {
                b.set(x, LOW, -26, flat);
                b.set(x, LOW + 1, -26, x % 2 == 0 ? cell : mod("powah:energy_cell_starter", Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState()));
                b.set(x, LOW, -25, cable(Direction.UP, false));
            }
            b.set(-13, LOW, -23, mod("factory_blocks:engineer2", Blocks.WAXED_EXPOSED_CHISELED_COPPER.defaultBlockState()));
            b.set(-13, LOW + 1, -23, mod("create:nixie_tube", Blocks.REDSTONE_LAMP.defaultBlockState()));
            sign(b, -12, LOW + 1, -23, Direction.EAST, "CHANGEOVER", "MAINS: DEAD", "BANK: 2%", "FEED: SET 5 ONLY");
            b.set(CHANGEOVER[0], CHANGEOVER[1], CHANGEOVER[2], NetKit.lever(Direction.EAST, false));
            NetKit.crate(b, -13, LOW, -20, Direction.UP, "minecraft:redstone*6", "minecraft:copper_ingot*5");
            NetKit.crate(b, -12, LOW, -20, Direction.UP);
            NetKit.crate(b, -13, LOW + 1, -20, Direction.EAST, "minecraft:iron_ingot*4");
            b.set(-10, LOW + 3, -23, LAMP);
            for (int x = -13; x <= -7; x++) b.set(x, LOW + 3, -24, cable(Direction.DOWN, true));
            b.set(-13, LOW + 3, -26, COBWEB);
        }

        /** The mess: three cots, a table laid for one, the kettle, a shelf of tins. */
        private static void mess(Builder b) {
            for (int z = -26; z <= -22; z += 2) NetKit.cot(b, 13, LOW, z, Direction.WEST, Blocks.GRAY_BED.defaultBlockState());
            b.set(9, LOW, -21, NetKit.topSlab(SPRUCE_SLAB));
            b.set(10, LOW, -21, NetKit.topSlab(SPRUCE_SLAB));
            b.set(9, LOW + 1, -21, Blocks.FLOWER_POT.defaultBlockState());
            b.set(10, LOW + 1, -21, Blocks.CANDLE.defaultBlockState());
            b.set(9, LOW, -22, NetKit.stairs(SPRUCE_STAIRS, Direction.NORTH));
            NetKit.kettle(b, 7, LOW, -26);
            NetKit.crate(b, 8, LOW, -26, Direction.UP, "minecraft:golden_carrot*6", "minecraft:honey_bottle*2", "minecraft:bread*6");
            b.set(8, LOW + 1, -26, mod("farmersdelight:spruce_cabinet", Blocks.BOOKSHELF.defaultBlockState()));
            sign(b, 9, LOW + 1, -26, Direction.SOUTH, "TEA ROTA", "MON WED: K.", "TUE THU: R.", "FRI: D. IF BACK");
            b.set(9, LOW + 1, -27, CONCRETE);
            b.set(10, LOW + 3, -23, LAMP);
            b.set(13, LOW + 3, -20, COBWEB);
        }
    }
}

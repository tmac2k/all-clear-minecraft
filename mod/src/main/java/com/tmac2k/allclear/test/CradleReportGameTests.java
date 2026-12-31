package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.design.CrashSite;
import com.tmac2k.allclear.worldgen.design.Horizon01;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Proves the room report and the paper views (CRADLE-01, tasks F5 and F7) on rooms we know: the Pilgrim's, which the owner
 * found empty and must fail; Horizon-01's bunkhouse, our best so far; an empty box; and a small room dressed properly.
 * The pictures land in build/cradle-views, the reports in the log under [CRADLE].
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class CradleReportGameTests {
    private static final String PLATFORM = "platform";
    /** Ticks for the light to settle after building. */
    private static final int SETTLE = 60;

    private CradleReportGameTests() {}

    private static Path views() {
        Path here = Path.of("").toAbsolutePath();                // the tests run in mod/run
        while (here.getParent() != null && !here.resolve("build.gradle").toFile().exists()) here = here.getParent();
        return here.resolve("build").resolve("cradle-views");
    }

    private static CradleReport.Result report(GameTestHelper h, CradleReport.Room room) {
        long t = System.nanoTime();
        var result = CradleReport.run(h.getLevel(), room);
        long measured = System.nanoTime();
        try {
            CradleViews.draw(h.getLevel(), room.name(), room.min(), room.max(), views());
        } catch (IOException e) {
            h.fail("could not draw " + room.name() + ": " + e);
        }
        AllClear.LOGGER.info("[CRADLE] {}\n  measured in {} ms, drawn in {} ms", result, (measured - t) / 1_000_000, (System.nanoTime() - measured) / 1_000_000);
        return result;
    }

    /** Fresh ground off the test grid, its chunks held round it. */
    private static BlockPos ground(GameTestHelper h, int dx, int dz, int radius) {
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        int x = (at.getX() + dx & ~15) + 8, z = (at.getZ() + dz & ~15) + 8;
        ServerLevel level = h.getLevel();
        for (int cx = x - radius >> 4; cx <= x + radius >> 4; cx++)
            for (int cz = z - radius >> 4; cz <= z + radius >> 4; cz++) level.setChunkForced(cx, cz, true);
        level.getChunk(x >> 4, z >> 4);
        return new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
    }

    private static void release(GameTestHelper h, BlockPos o, int radius) {
        for (int cx = o.getX() - radius >> 4; cx <= o.getX() + radius >> 4; cx++)
            for (int cz = o.getZ() - radius >> 4; cz <= o.getZ() + radius >> 4; cz++) h.getLevel().setChunkForced(cx, cz, false);
    }

    // ---------------------------------------------------------------- the Pilgrim

    /** A box in the ship's own frame (CrashSite: sy from the keel, lz from the car's centre line); dy and zoff are how the car lies. */
    private static CradleReport.Room pilgrim(String name, BlockPos o, int sx0, int sy0, int lz0, int sx1, int sy1, int lz1, int dy, int zoff, CradleReport.Target... targets) {
        return CradleReport.Room.of(name, o.offset(sx0, CrashSite.BASE + sy0 + dy, lz0 + zoff), o.offset(sx1, CrashSite.BASE + sy1 + dy, lz1 + zoff), targets);
    }

    private static CradleReport.Target to(String name, BlockPos o, int x, int sy, int z) {
        return new CradleReport.Target(name, o.offset(x, CrashSite.BASE + sy, z));
    }

    /** The owner's verdict on the lander was "empty": the report has to agree, room by room. */
    @GameTest(template = PLATFORM, batch = "cradle_report_pilgrim", timeoutTicks = 600)
    public static void pilgrimRoomsFail(GameTestHelper h) {
        BlockPos o = ground(h, -9000, 2000, 80);
        h.assertTrue(Builder.buildNow(h.getLevel(), "crash_site", o, Rotation.NONE, 7L, 0, 64), "no crash site design");
        h.runAfterDelay(SETTLE, () -> {
            var cabin = report(h, pilgrim("pilgrim cabin", o, -6, 2, -5, 10, 6, 5, 0, 0,
                    to("cockpit door", o, 11, 2, 0), to("cargo door", o, -7, 2, 0)));
            var cargo = report(h, pilgrim("pilgrim cargo bay", o, -18, 2, -4, -8, 6, 4, 1, 1,
                    to("cabin door", o, -7, 3, 0), to("tail door", o, -19, 3, 1), to("loft ladder", o, -8, 3, 3)));
            var loft = report(h, pilgrim("pilgrim loft", o, -6, 8, -5, 10, 10, 5, 0, 0, to("loft hatch", o, -7, 8, 0)));
            var aft = report(h, pilgrim("pilgrim aft loft", o, -18, 8, -4, -8, 10, 4, 1, 1,
                    to("loft ladder", o, -8, 9, 3), to("loft hatch", o, -7, 8, 0)));
            release(h, o, 80);
            for (var r : List.of(cabin, cargo, loft, aft)) h.assertFalse(r.pass(), r.room() + " passed, and it is known to be empty");
            h.assertFalse(loft.line(1).pass(), "a loft with one barrel and two boxes has enough dressing");
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- the bunkhouse

    /** Our best interior, with its power on. Not asserted to pass: its walls and ceiling are plain, and the report should say so. */
    @GameTest(template = PLATFORM, batch = "cradle_report_bunkhouse", timeoutTicks = 600)
    public static void bunkhouseIsMeasured(GameTestHelper h) {
        BlockPos at = ground(h, -9000, 3000, 48), o = at.offset(-64, 0, 28);   // the bunkhouse stands at 54..74, -36..-20 in the site
        for (int cx = at.getX() - 24 >> 4; cx <= at.getX() + 24 >> 4; cx++)
            for (int cz = at.getZ() - 24 >> 4; cz <= at.getZ() + 24 >> 4; cz++)
                h.assertTrue(Builder.buildChunk(h.getLevel(), Horizon01.NAME, o, Rotation.NONE, 7L, Horizon01.ALL_LIT << 8, cx, cz), "no Horizon-01 design");
        h.runAfterDelay(SETTLE, () -> {
            var r = report(h, CradleReport.Room.of("bunkhouse", o.offset(55, 0, -35), o.offset(73, 3, -21),
                    new CradleReport.Target("door", o.offset(64, 0, -20)), new CradleReport.Target("window table", o.offset(57, 0, -28)), new CradleReport.Target("locker", o.offset(72, 0, -22))));
            release(h, at, 48);
            h.assertTrue(r.line(11).pass(), "the bunkhouse can't be walked: " + r.line(11));
            h.assertTrue(r.line(7).pass(), "beds, lockers, a lectern and a stove aren't enough to use: " + r.line(7));
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- made-up rooms

    private static final int W = 11, H = 5, D = 9;

    private static void put(ServerLevel level, BlockPos o, int x, int y, int z, BlockState s) {
        level.setBlock(o.offset(x, y, z), s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static BlockState s(Block b) {
        return b.defaultBlockState();
    }

    /** A stone box with a doorway in the middle of its south wall. */
    private static void box(ServerLevel level, BlockPos o) {
        for (int x = -1; x <= W; x++)
            for (int y = -1; y <= H; y++)
                for (int z = -1; z <= D; z++) {
                    boolean skin = x < 0 || y < 0 || z < 0 || x == W || y == H || z == D, door = z == D && x == W / 2 && (y == 0 || y == 1);
                    put(level, o, x, y, z, skin && !door ? s(y < 0 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS) : s(Blocks.AIR));
                }
    }

    private static CradleReport.Room made(String name, BlockPos o) {
        return CradleReport.Room.of(name, o, o.offset(W - 1, H - 1, D - 1), new CradleReport.Target("door", o.offset(W / 2, 0, D)), new CradleReport.Target("desk", o.offset(5, 0, 1)));
    }

    @GameTest(template = PLATFORM, batch = "cradle_report_empty", timeoutTicks = 200)
    public static void emptyBoxFails(GameTestHelper h) {
        BlockPos o = ground(h, -9000, 4000, 24).above(20);
        box(h.getLevel(), o);
        h.runAfterDelay(SETTLE, () -> {
            var r = report(h, made("empty box", o));
            release(h, o, 24);
            for (int no : new int[]{1, 2, 3, 4, 5, 6, 7, 9}) h.assertFalse(r.line(no).pass(), "an empty box passes: " + r.line(no));
            for (int no : new int[]{8, 10, 11, 12}) h.assertTrue(r.line(no).pass(), "an empty box fails: " + r.line(no));
            h.succeed();
        });
    }

    /** Noise isn't detail: walls picked at random from three plain blocks are still one flat wall. */
    @GameTest(template = PLATFORM, batch = "cradle_report_noise", timeoutTicks = 200)
    public static void colourIsNotShape(GameTestHelper h) {
        BlockPos o = ground(h, -9000, 4200, 24).above(20);
        box(h.getLevel(), o);
        Block[] mix = {Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.LIGHT_GRAY_CONCRETE};
        var random = new java.util.Random(3);
        for (int x = -1; x <= W; x++)
            for (int y = 0; y <= H; y++)
                for (int z = -1; z <= D; z++)
                    if (!h.getLevel().getBlockState(o.offset(x, y, z)).isAir()) put(h.getLevel(), o, x, y, z, s(mix[random.nextInt(3)]));
        h.runAfterDelay(5, () -> {
            var r = CradleReport.run(h.getLevel(), made("noisy box", o));
            release(h, o, 24);
            h.assertFalse(r.line(1).pass() || r.line(3).pass() || r.line(4).pass(), "coloured noise passes for detail:\n" + r);
            h.succeed();
        });
    }

    /** The small room, a layer at a time from the floor up; north at the top, a letter a block ({@link #piece}). */
    private static final String[][] CABIN = {
            {"LcBLdTlLksL", "b.........w", "u.........f", "n.........g", "L..rrrrr..L", "C..rtttr..a", "p..rorhr..m", "y.........j", "Lqq.....iiL"},
            {"L2BL1..L4eL", "O.........5", "O..........", "6.........7", "L.........L", "8...1.2...9", "..........A", "..........A", "LEE.....FFL"},
            {"LSSLGGGL4SL", "S.........I", "S.........I", "WK.......KI", "L.........L", "R.........R", "R.........R", "R..........", "LHH.X.X.HHL"},
            {"L.VL.t.LV.L", "...........", "P..N...N..P", "P.........P", "L.........L", "P.........P", "P.N.....N.P", "...........", "L..V...V..L"},
            {"Lt.L.t.L.tL", "J.........J", "MMMMMMMMMMM", "J.D.D.D.D.J", "JxxxxxxxxxJ", "J.D.D.D.D.J", "MMMMMMMMMMM", "J.........J", "L..t...t..L"}};

    private static BlockState piece(char c, int x, int z) {
        Direction in = z == 0 ? Direction.SOUTH : z == D - 1 ? Direction.NORTH : x <= 1 ? Direction.EAST : Direction.WEST;
        BlockState s = switch (c) {
            case 'L', 'M' -> Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
            case 'c' -> s(Blocks.CHEST);
            case 'B' -> s(Blocks.BOOKSHELF);
            case 'd' -> s(Blocks.BARREL);
            case 'T' -> s(Blocks.CRAFTING_TABLE);
            case 'l' -> s(Blocks.LECTERN);
            case 'k' -> s(Blocks.SMOKER);
            case 's' -> s(Blocks.CAULDRON);
            case 'b' -> s(Blocks.RED_BED).setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD);
            case 'u' -> s(Blocks.RED_BED);
            case 'w' -> s(Blocks.COMPOSTER);
            case 'f' -> s(Blocks.BLAST_FURNACE);
            case 'n' -> s(Blocks.LOOM);
            case 'g' -> s(Blocks.GRINDSTONE).setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
            case 'r' -> s(Blocks.RED_CARPET);
            case 'C' -> s(Blocks.TRAPPED_CHEST);
            case 't' -> s(Blocks.SPRUCE_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP);
            case 'a' -> s(Blocks.ANVIL);
            case 'm' -> s(Blocks.STONECUTTER);
            case 'p' -> s(Blocks.HAY_BLOCK);
            case 'y' -> s(Blocks.BEEHIVE);
            case 'j' -> s(Blocks.JUKEBOX);
            case 'o', 'h', 'q' -> s(Blocks.DARK_OAK_STAIRS);
            case 'i' -> s(Blocks.DECORATED_POT);
            case '1' -> s(Blocks.CANDLE);
            case '2' -> s(Blocks.POTTED_FERN);
            case '3' -> s(Blocks.WHITE_CANDLE);
            case '4' -> s(Blocks.COPPER_GRATE);
            case 'e' -> s(Blocks.LEVER);
            case '5', 'A' -> s(Blocks.TRIPWIRE_HOOK);
            case '6' -> s(Blocks.FLOWER_POT);
            case '7', '9' -> s(Blocks.STONE_BUTTON);
            case '8' -> s(Blocks.POTTED_AZALEA);
            case 'O', 'E' -> s(Blocks.SPRUCE_TRAPDOOR).setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true);
            case 'F' -> s(Blocks.POTTED_CACTUS);
            case 'S' -> s(Blocks.SPRUCE_STAIRS).setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
            case 'I' -> s(Blocks.IRON_TRAPDOOR).setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true);
            case 'R' -> s(Blocks.LADDER);
            case 'W', 'H' -> s(Blocks.GRAY_WALL_BANNER);
            case 'X' -> s(Blocks.WALL_TORCH);
            case 'V' -> s(Blocks.COBWEB);
            case 'N' -> s(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);
            case 'P', 'x' -> s(Blocks.LIGHTNING_ROD);
            case 'J' -> s(Blocks.CUT_COPPER_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP);
            case 'D' -> s(Blocks.CHAIN);
            default -> s(Blocks.AIR);
        };
        if (c == 'M') return s.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X);
        if (c == 'P') return s.setValue(net.minecraft.world.level.block.LightningRodBlock.FACING, Direction.SOUTH);
        if (c == 'x') return s.setValue(net.minecraft.world.level.block.LightningRodBlock.FACING, Direction.EAST);
        if (c == 'b' || c == 'u') return s.setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.NORTH);
        if (c == 'o' || c == 'h') return s.setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.SOUTH);
        if (c == 'q' || c == 'S') in = in.getOpposite();         // a stair faces its back
        var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        return s.hasProperty(facing) ? s.setValue(facing, in) : s;
    }

    /** What a good room looks like to the report, in blocks we have in dev: ribs, beams, a recess, four zones, things to use. */
    @GameTest(template = PLATFORM, batch = "cradle_report_dressed", timeoutTicks = 200)
    public static void dressedRoomPasses(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = ground(h, -9000, 4400, 24).above(20);
        box(level, o);
        for (int x = 4; x <= 6; x++)                             // the niche over the desk
            for (int y = 1; y <= 2; y++) {
                put(level, o, x, y, -1, s(Blocks.AIR));
                put(level, o, x, y, -2, s(Blocks.STONE_BRICKS));
            }
        for (int y = 0; y < H; y++)
            for (int z = 0; z < D; z++)
                for (int x = 0; x < W; x++) if (CABIN[y][z].charAt(x) != '.') put(level, o, x, y, z, piece(CABIN[y][z].charAt(x), x, z));
        h.runAfterDelay(SETTLE, () -> {
            var r = report(h, made("dressed room", o));
            release(h, o, 24);
            h.assertTrue(r.pass(), "a properly dressed room fails:\n" + r);
            h.succeed();
        });
    }

    /** The faults a count can't see: one set stamped three times, a cyan light, a walled-off desk, a block on nothing. */
    @GameTest(template = PLATFORM, batch = "cradle_report_faults", timeoutTicks = 200)
    public static void faultsAreFound(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = ground(h, -9000, 4600, 24).above(20);
        box(level, o);
        for (int x : new int[]{1, 4, 8}) {
            put(level, o, x, 0, 7, s(Blocks.BARREL));
            put(level, o, x, 1, 7, s(Blocks.POTTED_FERN));
            put(level, o, x + 1, 0, 7, s(Blocks.CRAFTING_TABLE));
            put(level, o, x + 1, 1, 7, s(Blocks.LANTERN));
            put(level, o, x, 0, 6, s(Blocks.RED_CARPET));
        }
        for (int x = 0; x < W; x++) for (int y = 0; y < 2; y++) put(level, o, x, y, 3, s(Blocks.OAK_PLANKS));
        put(level, o, 5, 3, 5, s(Blocks.OAK_LEAVES).setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        put(level, o, 9, H - 1, 5, s(Blocks.SEA_LANTERN));
        h.runAfterDelay(SETTLE, () -> {
            var r = CradleReport.run(level, made("faulty box", o));
            // The same room with its bare floor declared: measure 2 lets it go.
            var plain = made("faulty box", o);
            var excused = CradleReport.run(level, new CradleReport.Room(plain.name(), plain.min(), plain.max(), false, 0,
                    List.of(new CradleReport.Clear(plain.min(), plain.max(), "test")), plain.targets(), Set.of(), List.of("create:shaft")));
            release(h, o, 24);
            for (int no : new int[]{8, 9, 11, 12}) h.assertFalse(r.line(no).pass(), "a planted fault wasn't found: " + r.line(no));
            for (int no : new int[]{2, 3, 4}) h.assertTrue(excused.line(no).pass(), "a clear area isn't excused: " + excused.line(no));
            h.assertFalse(excused.line(10).pass(), "a fallback was let through");
            h.succeed();
        });
    }
}

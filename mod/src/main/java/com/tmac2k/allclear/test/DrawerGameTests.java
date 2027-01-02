package com.tmac2k.allclear.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tmac2k.allclear.sky.Ship;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Drawers;
import com.tmac2k.allclear.worldgen.design.Horizon01;
import com.tmac2k.allclear.worldgen.design.Porchlight;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The drawers in our stations can be seen, asked of Functional Storage's own models, and those in older worlds are put
 * right with what they hold. Runs only with the mod loaded: {@code tools/drawer-check.sh}, not with the other tests.
 */
@GameTestHolder("allclear_drawers")
@PrefixGameTestTemplate(false)
public final class DrawerGameTests {
    private DrawerGameTests() {}

    private static final String PLATFORM = "platform";

    private static BlockState state(String id, String props) {
        return Builder.foreign("functionalstorage:" + id, props);
    }

    private static String value(BlockState s, String name) {
        return s.getValues().entrySet().stream().filter(e -> e.getKey().getName().equals(name)).map(e -> e.getValue().toString()).findFirst().orElse("");
    }

    /** Whether the mod's own blockstate file has a model for this state. */
    private static boolean seen(BlockState s) {
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        try (var in = s.getBlock().getClass().getResourceAsStream("/assets/functionalstorage/blockstates/" + id + ".json")) {
            for (JsonElement part : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("multipart")) {
                JsonObject when = part.getAsJsonObject().getAsJsonObject("when");
                if (when == null || when.entrySet().stream().allMatch(w -> Arrays.asList(w.getValue().getAsString().split("\\|")).contains(value(s, w.getKey())))) return true;
            }
            return false;
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Counts the mod's blocks in the box, failing on any with no model. */
    private static int count(GameTestHelper h, BlockPos a, BlockPos b) {
        int n = 0;
        StringBuilder bad = new StringBuilder();
        for (BlockPos p : BlockPos.betweenClosed(a, b)) {
            BlockState s = h.getLevel().getBlockState(p);
            if (s.isAir() || !BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("functionalstorage")) continue;
            n++;
            if (!seen(s)) bad.append("\n  ").append(p.toShortString()).append(' ').append(s);
        }
        h.assertTrue(bad.isEmpty(), "drawers that can't be seen:" + bad);
        return n;
    }

    @GameTest(template = PLATFORM, batch = "drawers_states")
    public static void everyStateComesOutVisible(GameTestHelper h) {
        h.assertTrue(!seen(state("oak_4", "facing=west,subfacing=north")), "the state 0.3.3 wrote has a model after all");
        int mended = 0;
        for (String id : new String[]{"oak_1", "oak_2", "oak_4", "compacting_drawer", "ender_drawer", "fluid_1"}) {
            for (BlockState s : state(id, null).getBlock().getStateDefinition().getPossibleStates()) {
                BlockState right = Drawers.repaired(s);
                if (right != s) {
                    mended++;
                    h.assertTrue(!seen(s), "a drawer that could be seen was turned: " + s);
                    h.assertTrue(seen(right) && value(right, "subfacing").equals(value(s, "facing")) && value(right, "locked").equals(value(s, "locked")), s + " became " + right);
                }
            }
            for (Direction d : Direction.values()) h.assertTrue(seen(Porchlight.turned(state(id, null), d)), id + " turned " + d + " can't be seen");
        }
        h.assertTrue(mended > 0, "nothing was mended");
        h.assertTrue(Drawers.repaired(state("storage_controller", null)) == state("storage_controller", null), "a controller is left alone");
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "drawers_ship", timeoutTicks = 1200)
    public static void stationsAreDrawnWithDrawersThatShow(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        BlockPos ship = new BlockPos(at.getX() & ~15, Ship.BASE_Y, at.getZ() + 4000 & ~15);
        Ship.place(level, ship);
        Ship.drawNow(level);
        int n = count(h, ship.offset(Porchlight.MIN_X, 0, Porchlight.MIN_Z), ship.offset(Porchlight.MAX_X, Porchlight.TOP, Porchlight.MAX_Z));
        com.tmac2k.allclear.AllClear.LOGGER.info("[DRAWERS] Porchlight: {}", n);
        h.assertTrue(n >= 28, "the Porchlight has its drawers, got " + n);
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "drawers_horizon", timeoutTicks = 1200)
    public static void aTurnedSiteTurnsItsDrawers(GameTestHelper h) {
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        int i = 0;
        for (Rotation r : new Rotation[]{Rotation.NONE, Rotation.CLOCKWISE_90}) {
            BlockPos o = new BlockPos((at.getX() & ~15) + 8, 100, (at.getZ() - 4000 - 1000 * i++ & ~15) + 8);
            Builder.buildNow(h.getLevel(), Horizon01.NAME, o, r, 1, 0, 112);
            int n = count(h, o.offset(-112, -30, -112), o.offset(112, 60, 112));
            com.tmac2k.allclear.AllClear.LOGGER.info("[DRAWERS] HORIZON-01 {}: {}", r, n);
            h.assertTrue(n >= 13, "HORIZON-01 has its drawers, got " + n);
            BlockState file = h.getLevel().getBlockState(o.offset(new BlockPos(85, 0, -2).rotate(r)));
            h.assertTrue(value(file, "subfacing").equals(r.rotate(Direction.EAST).getName()), "the workshop drawer faces the room, turned " + r + ": " + file);
        }
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "drawers_canopy", timeoutTicks = 2400)
    public static void canopyIsDrawnWithDrawersThatShow(GameTestHelper h) {
        BlockPos o = CanopyGameTests.station(h, true);
        int n = count(h, new BlockPos(o.getX() - 240, h.getLevel().getMinBuildHeight(), o.getZ() - 240), new BlockPos(o.getX() + 240, h.getLevel().getMaxBuildHeight() - 1, o.getZ() + 240));
        com.tmac2k.allclear.AllClear.LOGGER.info("[DRAWERS] CANOPY: {}", n);
        CanopyGameTests.force(h.getLevel(), o, false);
        h.assertTrue(n >= 3, "CANOPY has its drawers, got " + n);
        h.succeed();
    }

    /** An old world: a drawer left as 0.3.3 stood it, stocked, saved and loaded again. */
    @GameTest(template = PLATFORM, batch = "drawers_reload", timeoutTicks = 2400)
    public static void anOldDrawerIsPutRightWithWhatItHolds(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos p = h.absolutePos(BlockPos.ZERO).offset(3000, 20, 0);
        int cx = p.getX() >> 4, cz = p.getZ() >> 4;
        level.setChunkForced(cx, cz, true);
        level.getChunk(cx, cz);
        BlockState old = state("oak_4", "facing=west,subfacing=north");
        level.setBlock(p, old, Block.UPDATE_ALL);
        var in = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
        h.assertTrue(in != null && in.insertItem(0, new ItemStack(Items.DIAMOND, 40), false).isEmpty() && in.insertItem(1, new ItemStack(Items.BREAD, 7), false).isEmpty(), "the drawer takes its stock");
        CompoundTag before = level.getBlockEntity(p).saveWithoutMetadata(level.registryAccess());
        level.setChunkForced(cx, cz, false);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(level.getChunkSource().getChunkNow(cx, cz) == null && !level.getChunkSource().hasChunk(cx, cz), "the chunk is still loaded"))
                .thenIdle(40)
                .thenExecute(() -> level.setChunkForced(cx, cz, true))
                .thenWaitUntil(() -> h.assertTrue(level.getChunkSource().getChunkNow(cx, cz) != null, "the chunk is not back"))
                .thenIdle(5)
                .thenExecute(() -> {
                    BlockState now = level.getBlockState(p);
                    h.assertTrue(now == state("oak_4", "facing=down,subfacing=west") && seen(now), "the drawer stands facing west, got " + now);
                    CompoundTag after = level.getBlockEntity(p).saveWithoutMetadata(level.registryAccess());
                    h.assertTrue(after.equals(before), "it holds what it held:\n" + before + "\n" + after);
                    var out = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
                    h.assertTrue(out.getStackInSlot(0).getCount() == 40 && out.getStackInSlot(1).is(Items.BREAD), "and gives it back");
                    h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(p).inflate(8)).isEmpty(), "nothing fell out");
                    level.setChunkForced(cx, cz, false);
                })
                .thenSucceed();
    }
}

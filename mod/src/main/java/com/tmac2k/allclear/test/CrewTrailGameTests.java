package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.worldgen.CrewTrailFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The crew trail's three pages are part of the story: each is there whatever the ground is like where its marker falls. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class CrewTrailGameTests {
    private static final String PLATFORM = "platform";

    private CrewTrailGameTests() {}

    /** Ground by column round the marker: its height, and its top block. */
    private interface Land {
        int height(int dx, int dz);

        Block top(int dx, int dz);
    }

    private static Land land(java.util.function.IntBinaryOperator height, Block top) {
        return new Land() {
            @Override public int height(int dx, int dz) { return height.applyAsInt(dx, dz); }

            @Override public Block top(int dx, int dz) { return top; }
        };
    }

    @GameTest(template = PLATFORM, batch = "trail_pages", timeoutTicks = 100)
    public static void everyPageHasItsChest(GameTestHelper h) {
        var level = h.getLevel();
        var lands = new java.util.LinkedHashMap<String, Land>();
        lands.put("flat", land((x, z) -> 0, Blocks.GRASS_BLOCK));
        lands.put("steep", land((x, z) -> 3 * x + 12, Blocks.STONE));
        lands.put("spikes", land((x, z) -> 5 * Math.floorMod(x + 2 * z, 5), Blocks.STONE));
        lands.put("sea", land((x, z) -> 0, Blocks.WATER));
        lands.put("logs", land((x, z) -> 0, Blocks.OAK_LOG));
        lands.put("shore", new Land() {
            @Override public int height(int dx, int dz) { return dx > 2 ? 1 : 0; }

            @Override public Block top(int dx, int dz) { return dx > 2 ? Blocks.SAND : Blocks.WATER; }
        });
        // Well clear of other tests: nothing else builds up here.
        BlockPos at = h.absolutePos(BlockPos.ZERO).offset(0, 60, 0);
        for (var e : lands.entrySet()) for (int page = 1; page <= 3; page++) {
            for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
                for (int y = -1; y <= 45; y++) level.setBlock(at.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), 2);
                int top = e.getValue().height(dx, dz);
                for (int y = -1; y < top; y++) level.setBlock(at.offset(dx, y, dz), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(at.offset(dx, top, dz), e.getValue().top(dx, dz).defaultBlockState(), 2);
            }
            // Three heights along and across, as the trail lays them: the path runs by at z + 3.
            var m = new CrewTrailFeature.Marker(1, at.getX(), at.getZ(), CrewTrailFeature.Kind.PAGE, page, page == 2 ? 0 : 1, page == 2 ? 1 : 0,
                    at.getX() + (page == 2 ? 3 : 0), at.getZ() + (page == 2 ? 0 : 3));
            CrewTrailFeature.placePage(level, m);
            h.assertTrue(CrewTrailFeature.hasPage(level, m), "page " + page + " has no chest on this ground: " + e.getKey());
        }
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) for (int y = -1; y <= 45; y++)
            level.setBlock(at.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), 2);
        h.succeed();
    }
}

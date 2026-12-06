package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.StructurePlacer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Team feedback (fun review r1, batch 2): "I can't get up to the seats at the top of the cockpit." Walks the
 * stair from the flight deck to the pilots' pod on the real lander and fails on anything solid at head or
 * foot height, for every lane of the three-wide stair.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class CockpitStairTest {
    private CockpitStairTest() {}

    @GameTest(template = "platform", batch = "cockpit_stair", timeoutTicks = 400)
    public static void pilotSeatsCanBeReachedUpTheStair(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(3000, 0, -3000);
        level.getChunk(at);
        var start = StructurePlacer.place(level, AllClear.id("crash_site"), at);
        h.assertTrue(start != null, "crash site failed to generate");
        var piece = (BuildPiece) start.getPieces().get(0);
        Rotation rot = piece.rot();
        BlockPos origin = piece.origin();
        StringBuilder blocked = new StringBuilder();
        boolean anyLane = false;
        for (int lz = -1; lz <= 1; lz++) {
            boolean clear = true;
            // Standing on step k (block at sy 5+k): feet and head in sy 6+k and 7+k. Then the pod deck at sx 28, sy 11.
            for (int k = 0; k <= 7; k++) {
                int sx = 21 + k, floor = k == 7 ? 11 : 5 + k;
                for (int a = 1; a <= 2; a++) {
                    BlockPos p = origin.offset(new BlockPos(sx, CrashSite.y(sx, floor + a, lz), lz).rotate(rot));
                    if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                        clear = false;
                        blocked.append("lane ").append(lz).append(" sx ").append(sx).append(" sy ").append(floor + a)
                                .append(": ").append(level.getBlockState(p).getBlock().getName().getString()).append("; ");
                    }
                }
            }
            anyLane |= clear;
        }
        AllClear.LOGGER.info("[STORY] cockpit stair: {}", blocked.length() == 0 ? "clear" : blocked);
        h.assertTrue(anyLane, "no clear way up to the pilots' pod: " + blocked);
        h.succeed();
    }
}

package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.story.Shelter;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.StructurePlacer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Game plan 1.4: chapter 1 tells the player "the cockpit only has one doorway". This checks it on the
 * real lander: from the pilot's place the cockpit leaks, and once the bulkhead doorway (sx 11) is
 * plated over it's a sealed shelter. Lives in this package to use the crash site's local frame.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class CockpitShelterTest {
    private CockpitShelterTest() {}

    /**
     * The walk from the cabin through the hatch, across the flight deck and up the stair to the pilots' seats, on
     * each of the stair's three lanes: no rise of more than a block, and at every step two clear blocks over the new
     * footing in both this column and the one behind it (where your head is while you step up). The roof over
     * the stair's top used to catch the player's head (owner, Dec 4).
     */
    @GameTest(template = "platform", batch = "cockpit_shelter", timeoutTicks = 400)
    public static void cockpitStairIsWalkable(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(-6000, 0, 6000);
        level.getChunk(at);
        var start = StructurePlacer.place(level, AllClear.id("crash_site"), at);
        h.assertTrue(start != null, "crash site failed to generate");
        var piece = (BuildPiece) start.getPieces().get(0);
        for (int lz = -1; lz <= 1; lz++) {
            final int z = lz;
            java.util.function.BiPredicate<Integer, Integer> solid = (sx, wy) -> {
                BlockPos p = piece.origin().offset(new BlockPos(sx, wy, z).rotate(piece.rot()));
                var s = level.getBlockState(p);
                return !(s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) && !s.getCollisionShape(level, p).isEmpty();
            };
            // The centre lane starts on the cabin deck by the hatch; the side lanes on the flight deck past the bulkhead.
            int sx0 = z == 0 ? 11 : 15, feet = z == 0 ? CrashSite.y(10, 2, z) : CrashSite.y(14, 5, z);
            for (int sx = sx0; sx <= 28; sx++) {
                if (z != 0 && sx == 28) break;   // the seats either side of the pod
                // The new footing: the highest spot within a step up or down with something solid under it (the
                // stair's steps hang free, with air beneath them).
                int f = feet + 1;
                while (f >= feet - 1 && !(solid.test(sx, f - 1) && !solid.test(sx, f))) f--;
                h.assertTrue(f >= feet - 1, "lane " + z + ": no footing within a block of y " + feet + " at local x " + sx);
                for (int c = sx - 1; c <= sx; c++)
                    for (int dy = 0; dy <= 1; dy++)
                        if (solid.test(c, f + dy)) h.fail("lane " + z + ": stepping onto local x " + sx + ", a block at local x " + c + " y " + (f + dy) + " is in the way");
                feet = f;
            }
        }
        h.succeed();
    }

    @GameTest(template = "platform", batch = "cockpit_shelter", timeoutTicks = 400)
    public static void cockpitSealsWithOneDoorway(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(-3000, 0, 3000);
        level.getChunk(at);
        var start = StructurePlacer.place(level, AllClear.id("crash_site"), at);
        h.assertTrue(start != null, "crash site failed to generate");
        var piece = (BuildPiece) start.getPieces().get(0);
        Rotation rot = piece.rot();
        BlockPos origin = piece.origin();
        BlockPos cockpit = origin.offset(CrashSite.COCKPIT.rotate(rot));

        // The first day's arrows end on the real console and the real seat.
        h.assertTrue(level.getBlockState(origin.offset(CrashSite.LOG_CONSOLE.rotate(rot))).is(ModBlocks.FLIGHT_CONSOLE.get()), "no console where the log's arrow points");
        h.assertTrue(level.getBlockState(origin.offset(CrashSite.COCKPIT_SEAT.rotate(rot))).is(ModBlocks.CRASH_SEAT.get()), "no crash seat where the shelter's arrow points");
        var before = Shelter.check(level, cockpit);
        h.assertTrue(!before.sealed(), "the cockpit shouldn't be sealed before the doorway is closed");

        // The vestibule hatch: generated open; shutting it should be all a shelter needs.
        BlockPos hatch = origin.offset(new BlockPos(11, CrashSite.y(11, 2, 0), CrashSite.zoff(11)).rotate(rot));
        var hs = level.getBlockState(hatch);
        h.assertTrue(hs.getBlock() instanceof net.minecraft.world.level.block.DoorBlock, "no hatch in the cockpit doorway: " + hs);
        ((net.minecraft.world.level.block.DoorBlock) hs.getBlock()).setOpen(null, level, hs, hatch, false);
        h.assertTrue(Shelter.check(level, cockpit).sealed(), "shutting the cockpit hatch should seal the cockpit; drafts "
                + Shelter.check(level, cockpit).drafts().subList(0, Math.min(8, Shelter.check(level, cockpit).drafts().size())));
        // And nothing in it is soft: the nose lamps (froglights) were read as dirt walls (owner, Dec 8).
        var shut = Shelter.check(level, cockpit);
        StringBuilder softAt = new StringBuilder();
        int back = (4 - rot.ordinal()) % 4;
        for (BlockPos p : shut.softWalls().subList(0, Math.min(8, shut.softWalls().size())))
            softAt.append(level.getBlockState(p).getBlock()).append(" at local ").append(p.subtract(origin).rotate(Rotation.values()[back]).toShortString()).append("; ");
        h.assertTrue(shut.solid(), "the shut cockpit should have no soft walls; found " + shut.softWalls().size() + ": " + softAt);
        // Older worlds have no hatch: plating the doorway, as below, still works.
        // Plate over the bulkhead doorway into the cockpit: 3 wide (lz -1..1), up to sy 6.
        int plated = 0;
        for (int lz = -1; lz <= 1; lz++)
            for (int sy = 2; sy <= 6; sy++) {
                BlockPos p = origin.offset(new BlockPos(11, CrashSite.y(11, sy, lz), CrashSite.zoff(11) + lz).rotate(rot));
                if (Shelter.check(level, cockpit).sealed()) break;
                if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                    level.setBlockAndUpdate(p, ModBlocks.HULL_PLATE.get().defaultBlockState());
                    plated++;
                }
            }
        var after = Shelter.check(level, cockpit);
        StringBuilder where = new StringBuilder();
        int rotBack = (4 - rot.ordinal()) % 4;
        for (BlockPos d : after.drafts().subList(0, Math.min(8, after.drafts().size())))
            where.append(d.subtract(origin).rotate(Rotation.values()[rotBack]).toShortString()).append("; ");
        h.assertTrue(after.sealed(), "plating the doorway (" + plated + " plates) didn't seal the cockpit; drafts at local " + where
                + " cells " + after.cells());
        AllClear.LOGGER.info("[STORY] cockpit sealed with {} plates, {} cells, light {}, {} soft walls", plated, after.cells(), after.light(), after.softWalls().size());
        h.succeed();
    }
}

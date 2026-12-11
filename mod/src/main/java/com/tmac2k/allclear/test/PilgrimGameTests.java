package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.StructurePlacer;
import com.tmac2k.allclear.worldgen.design.CrashSite;
import com.tmac2k.allclear.worldgen.design.PilgrimRefit;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Pilgrim refit (docs/lander-flight-analysis.md). The dev environment has no Create, so these check the
 * shape the refit leaves (straight, plated, on legs, the cabin's contents carried along), not the machines.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public class PilgrimGameTests {
    private static final String PLATFORM = "platform";

    @GameTest(template = PLATFORM, batch = "pilgrim_refit", timeoutTicks = 600)
    public static void refitStraightensAndPlatesTheWreck(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO).offset(-6000, 0, 2000);   // fresh ground each run
        level.getChunk(at);
        var start = StructurePlacer.place(level, AllClear.id("crash_site"), at);
        h.assertTrue(start != null, "crash site failed to generate");
        var piece = (BuildPiece) start.getPieces().get(0);
        BlockPos origin = piece.origin();
        Rotation rot = piece.rot();
        h.runAfterDelay(40, () -> {
            int chestsBefore = lockers(level, PilgrimRefit.box(origin, rot));
            var survey = PilgrimRefit.survey(level, origin, rot);
            h.assertTrue(survey.mass() > 500 && survey.mass() < 6000, "implausible mass " + survey.mass());
            var result = PilgrimRefit.refit(level, origin, rot);
            h.assertTrue(result.ok(), "refit failed: " + result.message());
            h.assertTrue(result.moved() > 2000, "only " + result.moved() + " blocks moved");
            // Every car's roof spine now at the cabin car's height, straight down the middle.
            for (int sx : new int[]{-25, -12, 0, 20}) {
                int top = CrashSite.BASE + roofTop(sx);
                BlockPos roof = origin.offset(new BlockPos(sx, top, 0).rotate(rot));
                h.assertFalse(level.getBlockState(roof).isAir(), "no roof at x " + sx + " where the straight hull's spine is");
            }
            // The tail used to sit two blocks high and three to starboard: its old roof line is clear now (its spine, lz 3;
            // lz 4 is the starboard fin's now).
            BlockPos oldTail = origin.offset(new BlockPos(-25, CrashSite.BASE + 12 + 1, 3).rotate(rot));
            h.assertTrue(level.getBlockState(oldTail).isAir(), "something left where the kinked tail's roof was: " + level.getBlockState(oldTail));
            // The breach is plated: the port flank round the hatch is whole.
            int open = 0;
            for (int sx = -6; sx <= 7; sx++)
                for (int sy = 2; sy <= 6; sy++) {
                    BlockPos p = origin.offset(new BlockPos(sx, CrashSite.BASE + sy, -7).rotate(rot));
                    if (level.getBlockState(p).isAir()) open++;
                }
            h.assertTrue(open == 0, open + " holes left in the port flank where the breach was");
            // Four legs on pads.
            int pads = 0;
            for (int[] leg : new int[][]{{19, -5}, {19, 5}, {-20, -5}, {-20, 5}}) {
                BlockPos p = origin.offset(new BlockPos(leg[0], CrashSite.BASE - 3, leg[1]).rotate(rot));
                if (level.getBlockState(p).is(ModBlocks.HULL_PLATE_DARK.get())) pads++;
            }
            h.assertTrue(pads == 4, pads + " leg pads, expected 4");
            // Her dress (docs/pilgrim-detail-plan.md): all of it inside the glue box, every belly thruster's nozzle open below it,
            // and the shoulder bevel down on every car (flank half-width 6 on the rear cars, 7 forward).
            for (var p : com.tmac2k.allclear.worldgen.design.PilgrimDress.plan()) {
                h.assertTrue(p.sx() >= PilgrimRefit.GX0 && p.sx() <= PilgrimRefit.GX1 && p.sy() >= PilgrimRefit.GSY0 && p.sy() <= PilgrimRefit.GSY1
                        && p.lz() >= PilgrimRefit.GZ0 && p.lz() <= PilgrimRefit.GZ1, "dress piece outside the glue box: " + p);
            }
            for (var t : PilgrimRefit.machines(survey)) {
                if (t.kind() != PilgrimRefit.Kind.THRUSTER || t.facing() != net.minecraft.core.Direction.UP) continue;
                BlockPos nozzle = origin.offset(new BlockPos(t.sx(), CrashSite.BASE + t.sy() - 1, t.lz()).rotate(rot));
                h.assertTrue(level.getBlockState(nozzle).isAir() || !level.getBlockState(nozzle).isSolid(), "belly thruster at " + t.sx() + ", " + t.sy() + ", " + t.lz() + " fires into " + level.getBlockState(nozzle));
            }
            for (int[] c : new int[][]{{-24, 6}, {-12, 6}, {2, 7}, {18, 7}}) {
                BlockPos sh = origin.offset(new BlockPos(c[0], CrashSite.BASE + roofTop(c[0]) - 1, c[1]).rotate(rot));
                h.assertTrue(level.getBlockState(sh).is(ModBlocks.HULL_PLATE_SLOPE.get()), "no shoulder bevel at x " + c[0] + ": " + level.getBlockState(sh));
            }
            // The bow's chin, two rows under the keel.
            BlockPos chin = origin.offset(new BlockPos(22, CrashSite.BASE - 2, 0).rotate(rot));
            h.assertTrue(level.getBlockState(chin).is(ModBlocks.HULL_PLATE_DARK.get()), "no chin under the bow: " + level.getBlockState(chin));
            // Keels along the spine.
            int keels = 0;
            var glue = PilgrimRefit.glueBox(origin, rot);
            for (BlockPos p : BlockPos.betweenClosed(glue.minX(), glue.minY(), glue.minZ(), glue.maxX(), glue.maxY(), glue.maxZ()))
                if (level.getBlockState(p).is(ModBlocks.LATTICE_KEEL.get())) keels++;
            h.assertTrue(keels == result.keels() && keels >= PilgrimRefit.MIN_KEELS, keels + " keels found, " + result.keels() + " placed");
            // The lockers came along, contents and all.
            int chestsAfter = lockers(level, glue);
            h.assertTrue(chestsAfter == chestsBefore, chestsBefore + " lockers before the refit, " + chestsAfter + " after");
            // Still somewhere to wake: the cabin aisle.
            BlockPos wake = origin.offset(CrashSite.WAKE.rotate(rot));
            h.assertTrue(level.getBlockState(wake).isAir() && level.getBlockState(wake.below()).isSolid(), "the cabin aisle isn't a place to stand any more");
            // And no earth inside her glue box.
            int earth = 0;
            for (BlockPos p : BlockPos.betweenClosed(glue.minX(), glue.minY(), glue.minZ(), glue.maxX(), glue.maxY(), glue.maxZ()))
                if (level.getBlockState(p).is(Blocks.DIRT) || level.getBlockState(p).is(Blocks.GRASS_BLOCK) || level.getBlockState(p).is(Blocks.MUD)) earth++;
            h.assertTrue(earth == 0, earth + " blocks of earth inside her glue box would fly with her");
            // Her launch pad: nothing natural stands above her feet's plane ahead of the bow (the plough berm was there) or
            // beside her, and the ground plane itself is there to land on.
            int snags = 0, floorless = 0;
            java.util.List<String> what = new java.util.ArrayList<>();
            for (int sx = PilgrimRefit.GX1 + 1; sx <= PilgrimRefit.GX1 + PilgrimRefit.PAD_AHEAD; sx++)
                for (int lz = PilgrimRefit.GZ0 - 4; lz <= PilgrimRefit.GZ1 + 4; lz++) {
                    for (int sy = PilgrimRefit.GSY0 - 1; sy <= PilgrimRefit.GSY0 + 6; sy++) {
                        var s = level.getBlockState(origin.offset(new BlockPos(sx, CrashSite.BASE + sy, lz).rotate(rot)));
                        if (!s.isAir() && (PilgrimRefit.natural(s) || PilgrimRefit.wreckage(s)) && !s.canBeReplaced()) {   // built things are left, as the pad leaves them
                            snags++;
                            if (what.size() < 6) what.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath() + " at " + sx + "," + sy + "," + lz);
                        }
                    }
                    if (level.getBlockState(origin.offset(new BlockPos(sx, CrashSite.BASE + PilgrimRefit.GSY0 - 2, lz).rotate(rot))).isAir()) floorless++;
                }
            h.assertTrue(snags == 0, snags + " blocks still stand ahead of her bow, where her nose can catch them: " + what);
            h.assertTrue(floorless == 0, floorless + " holes in the ground plane ahead of her bow");
            AllClear.LOGGER.info("[PILGRIM] test: dress {} mass, its centre at sx {}; keels centred for sx {}", Math.round(com.tmac2k.allclear.worldgen.design.PilgrimDress.mass()),
                    String.format(java.util.Locale.ROOT, "%.1f", com.tmac2k.allclear.worldgen.design.PilgrimDress.momentX()
                            / Math.max(1, com.tmac2k.allclear.worldgen.design.PilgrimDress.mass() - 16 * 8 * 0.25 - 4 * 3 * 0.125)),
                    String.format(java.util.Locale.ROOT, "%.2f", survey.comX()));
            h.succeed();
        });
    }

    /**
     * {@code /allclear pilgrim reset}: once the refitted ship has flown off, the wreck goes back into her empty berth as the
     * crash left her and the world forgets its refit, so the keels refit her again.
     */
    @GameTest(template = PLATFORM, batch = "pilgrim_reset", timeoutTicks = 600)
    public static void resetPutsTheWreckBackForAnotherRefit(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO).offset(-7000, 0, 2000);
        level.getChunk(at);
        var start = StructurePlacer.place(level, AllClear.id("crash_site"), at);
        h.assertTrue(start != null, "crash site failed to generate");
        var piece = (BuildPiece) start.getPieces().get(0);
        BlockPos origin = piece.origin();
        Rotation rot = piece.rot();
        h.runAfterDelay(40, () -> {
            h.assertTrue(PilgrimRefit.refit(level, origin, rot).ok(), "first refit failed");
            h.assertTrue(PilgrimRefit.refitted(level), "the world doesn't remember the refit");
            // She flies off: nothing of her left in the berth.
            var w = PilgrimRefit.box(origin, rot);
            var g = PilgrimRefit.glueBox(origin, rot);
            for (BlockPos p : BlockPos.betweenClosed(Math.min(w.minX(), g.minX()), Math.min(w.minY(), g.minY()), Math.min(w.minZ(), g.minZ()),
                    Math.max(w.maxX(), g.maxX()), Math.max(w.maxY(), g.maxY()), Math.max(w.maxZ(), g.maxZ())))
                if (!level.getBlockState(p).isAir() && g.isInside(p)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
            h.assertTrue(PilgrimRefit.surveyBerth(level, origin, rot).hull() < PilgrimRefit.WRECK_HULL, "the berth isn't empty");
            h.assertTrue(PilgrimRefit.reset(level, origin, rot), "reset didn't build the wreck again");
            h.assertFalse(PilgrimRefit.refitted(level), "the world still remembers the refit");
            int hull = PilgrimRefit.surveyBerth(level, origin, rot).hull();
            h.assertTrue(hull >= PilgrimRefit.WRECK_HULL, "only " + hull + " hull blocks back in the berth");
            // A wreck lying there is left alone the second time.
            h.assertFalse(PilgrimRefit.reset(level, origin, rot), "reset built a second wreck over the first");
            var again = PilgrimRefit.refit(level, origin, rot);
            h.assertTrue(again.ok() && again.moved() > 2000, "second refit: " + again.message() + ", " + again.moved() + " blocks moved");
            h.succeed();
        });
    }

    /** CrashSite.roofTop, which is package-private there. */
    private static int roofTop(int sx) {
        if (sx == 11 || sx == -7 || sx == -19) return sx == -19 ? 9 : 10;
        if (sx >= 12) return Math.min(12 - Math.max(0, sx - 28) / 2, 35 + 6 - sx);
        return sx <= -20 ? 10 : 11;
    }

    private static int lockers(net.minecraft.server.level.ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
            if (level.getBlockEntity(p) instanceof ChestBlockEntity) n++;
        return n;
    }
}

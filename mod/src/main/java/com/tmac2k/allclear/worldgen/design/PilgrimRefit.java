package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Turning the Pilgrim wreck into a Create Aeronautics craft (docs/lander-flight-analysis.md).
 *
 * <p>Stage 0, calibration: {@link #strip} clears the earth, plants and water packed round the hull inside
 * the ship's box, {@link #glue} wraps that box in one Super Glue box and puts a Physics Assembler on the
 * cabin deck. Assembling then lifts the wreck as it lies, so its real Sable mass and centre of mass can be
 * read. It is destructive (the crash meadow loses its fill) and for the test instance only; the refit
 * proper will rebuild the ship straight before gluing.
 *
 * <p>Local frame as in {@link CrashSite}: x along the ship, nose at +x; y up from the crash site's origin.
 */
public final class PilgrimRefit {
    /** The ship's box in the crash site's frame: hull, engines, couplings, legs and their pads. */
    public static final int X0 = CrashSite.LEN0 - 4, X1 = CrashSite.LEN1 + 2, Y0 = 0, Y1 = CrashSite.BASE + 17, Z0 = -15, Z1 = 16;
    /** Where the calibration assembler stands: on the cabin deck, a step aft of where the player wakes. */
    public static final BlockPos ASSEMBLER = CrashSite.WAKE.offset(-2, 0, 0);

    private PilgrimRefit() {}

    public static BoundingBox box(BlockPos origin, Rotation rot) {
        BlockPos a = origin.offset(new BlockPos(X0, Y0, Z0).rotate(rot)), c = origin.offset(new BlockPos(X1, Y1, Z1).rotate(rot));
        return BoundingBox.fromCorners(a, c);
    }

    /** Ground, not ship: what the crash left packed round the hull. */
    static boolean terrain(BlockState s) {
        if (!s.getFluidState().isEmpty()) return true;
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.LEAVES)
                || s.is(BlockTags.LOGS) || s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
                || s.is(BlockTags.SNOW) || s.is(Blocks.GRAVEL) || s.is(Blocks.MUD) || s.is(Blocks.PACKED_MUD) || s.is(Blocks.CLAY)
                || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BAMBOO) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.MUDDY_MANGROVE_ROOTS) || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.POINTED_DRIPSTONE);
    }

    /** Clears the terrain in the ship's box. Returns the blocks cleared. */
    public static int strip(ServerLevel level, BlockPos origin, Rotation rot) {
        int cleared = 0;
        for (BlockPos p : BlockPos.betweenClosed(box(origin, rot).minX(), box(origin, rot).minY(), box(origin, rot).minZ(),
                box(origin, rot).maxX(), box(origin, rot).maxY(), box(origin, rot).maxZ())) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !terrain(s)) continue;
            level.setBlock(p, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            cleared++;
        }
        return cleared;
    }

    /** Non-air blocks left in the ship's box: what assembling would lift. */
    public static int blocks(ServerLevel level, BlockPos origin, Rotation rot) {
        BoundingBox b = box(origin, rot);
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()))
            if (!level.getBlockState(p).isAir()) n++;
        return n;
    }

    /**
     * Wraps the ship's box in one Super Glue box and stands a Physics Assembler on the cabin deck. False without
     * the pack's mods.
     */
    public static boolean glue(ServerLevel level, BlockPos origin, Rotation rot) {
        BlockState assembler = Builder.foreign("simulated:physics_assembler", "face=floor,facing=north");
        if (assembler == null) return false;
        Builder b = Builder.live(level, box(origin, rot).inflatedBy(2), origin, rot);
        b.glue(X0, Y0, Z0, X1, Y1, Z1);
        b.set(ASSEMBLER.getX(), ASSEMBLER.getY(), ASSEMBLER.getZ(), assembler);
        return true;
    }

    public static BlockPos assemblerAt(BlockPos origin, Rotation rot) {
        return origin.offset(ASSEMBLER.rotate(rot));
    }
}

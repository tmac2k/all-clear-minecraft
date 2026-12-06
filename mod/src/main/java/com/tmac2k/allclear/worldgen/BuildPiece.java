package com.tmac2k.allclear.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One piece of an All Clear structure, drawn by a {@link Design}. {@code minX..maxZ} is the piece's
 * extent in local coordinates (before rotation), used for its bounding box.
 */
public class BuildPiece extends StructurePiece {
    private final String design;
    private final BlockPos origin;
    private final Rotation rot;
    private final long seed;
    private final int variant;

    public BuildPiece(String design, BlockPos origin, Rotation rot, long seed, int variant,
                      int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        super(ModWorldgen.BUILD_PIECE.get(), 0, box(origin, rot, minX, minY, minZ, maxX, maxY, maxZ));
        this.design = design;
        this.origin = origin.immutable();
        this.rot = rot;
        this.seed = seed;
        this.variant = variant;
    }

    public BuildPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(ModWorldgen.BUILD_PIECE.get(), tag);
        this.design = tag.getString("Design");
        this.origin = NbtUtils.readBlockPos(tag, "Origin").orElse(BlockPos.ZERO);
        this.rot = Rotation.values()[Math.floorMod(tag.getInt("Rot"), 4)];
        this.seed = tag.getLong("Seed");
        this.variant = tag.getInt("Variant");
    }

    private static BoundingBox box(BlockPos origin, Rotation rot, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        BlockPos a = origin.offset(new BlockPos(minX, minY, minZ).rotate(rot));
        BlockPos b = origin.offset(new BlockPos(maxX, maxY, maxZ).rotate(rot));
        return BoundingBox.fromCorners(a, b);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putString("Design", design);
        tag.put("Origin", NbtUtils.writeBlockPos(origin));
        tag.putInt("Rot", rot.ordinal());
        tag.putLong("Seed", seed);
        tag.putInt("Variant", variant);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        Design d = Designs.get(design);
        if (d == null) return;
        long t0 = System.nanoTime();
        d.build(new Builder(level, chunkBox, origin, rot, seed, variant));
        GenTimings.record(design, System.nanoTime() - t0);
    }

    public String design() {
        return design;
    }

    public BlockPos origin() {
        return origin;
    }

    public Rotation rot() {
        return rot;
    }
}

package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * K6: the settlement's powder-blue banner (A2.1, A2.2). It hangs on a wall two blocks tall, from the
 * block it's placed in down into the one below. Unlike a vanilla banner it is a plain block model,
 * so it never sways in the wind: one of the fair-play clues that the settlement isn't what it seems.
 */
public class StillBannerBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<StillBannerBlock> CODEC = simpleCodec(StillBannerBlock::new);
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.NORTH, box(1, 0, 14, 15, 16, 16));
        SHAPES.put(Direction.SOUTH, box(1, 0, 0, 15, 16, 2));
        SHAPES.put(Direction.EAST, box(0, 0, 1, 2, 16, 15));
        SHAPES.put(Direction.WEST, box(14, 0, 1, 16, 16, 15));
    }

    public StillBannerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }
}

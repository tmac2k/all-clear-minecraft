package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * K1: a thin glowing strip, 2 pixels wide and 1 deep, that lies flat against the face it was placed
 * on. {@link #FACING} is the way the strip faces (out of the wall). {@link #ACROSS} turns it a quarter:
 * on a wall the strip runs up and down unless you sneak while placing it; on a floor or ceiling it
 * runs the way you're looking.
 *
 * <p>The models draw the strip at full brightness (NeoForge {@code neoforge_data} light), so it reads
 * as a light source even in daylight, and the block also lights its surroundings.
 */
public class LightStripBlock extends Block implements SimpleWaterloggedBlock {
    public static final MapCodec<LightStripBlock> CODEC = simpleCodec(LightStripBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty ACROSS = BooleanProperty.create("across");
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final Map<Direction, VoxelShape> ALONG = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> CROSS = new EnumMap<>(Direction.class);

    static {
        // "Along" is the model's own direction: on the floor it runs north-south; on a wall, up-down.
        ALONG.put(Direction.UP, box(7, 0, 0, 9, 1, 16));
        ALONG.put(Direction.DOWN, box(7, 15, 0, 9, 16, 16));
        ALONG.put(Direction.NORTH, box(7, 0, 15, 9, 16, 16));
        ALONG.put(Direction.SOUTH, box(7, 0, 0, 9, 16, 1));
        ALONG.put(Direction.EAST, box(0, 0, 7, 1, 16, 9));
        ALONG.put(Direction.WEST, box(15, 0, 7, 16, 16, 9));
        CROSS.put(Direction.UP, box(0, 0, 7, 16, 1, 9));
        CROSS.put(Direction.DOWN, box(0, 15, 7, 16, 16, 9));
        CROSS.put(Direction.NORTH, box(0, 7, 15, 16, 9, 16));
        CROSS.put(Direction.SOUTH, box(0, 7, 0, 16, 9, 1));
        CROSS.put(Direction.EAST, box(0, 7, 0, 1, 9, 16));
        CROSS.put(Direction.WEST, box(15, 7, 0, 16, 9, 16));
    }

    public LightStripBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(ACROSS, false)
                .setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends LightStripBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACROSS, WATERLOGGED);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        boolean across;
        if (face.getAxis().isVertical()) {
            // Floor/ceiling: run the way the player looks. The model runs north-south.
            across = ctx.getHorizontalDirection().getAxis() == Direction.Axis.X;
        } else {
            across = ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown();
        }
        boolean water = ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
        return defaultBlockState().setValue(FACING, face).setValue(ACROSS, across).setValue(WATERLOGGED, water);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return (state.getValue(ACROSS) ? CROSS : ALONG).get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return getShape(state, level, pos, ctx);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction facing = state.getValue(FACING);
        BlockState rotated = state.setValue(FACING, rotation.rotate(facing));
        // A quarter turn swaps which way a floor strip runs.
        if (facing.getAxis().isVertical()
                && (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90)) {
            rotated = rotated.setValue(ACROSS, !state.getValue(ACROSS));
        }
        return rotated;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}

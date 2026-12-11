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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A plate of hull three pixels thick, laid against the face it was placed on: raised welded panels, ribs, and
 * (hung under a block, {@link #FACING} down) the shadow ledges along the Pilgrim's flanks. As light as a trapdoor
 * in Sable, so a ship can wear a lot of them. {@link #FACING} is the way the plate faces, out of the surface.
 */
public class HullPanelBlock extends Block {
    public static final MapCodec<HullPanelBlock> CODEC = simpleCodec(HullPanelBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.UP, box(0, 0, 0, 16, 3, 16));
        SHAPES.put(Direction.DOWN, box(0, 13, 0, 16, 16, 16));
        SHAPES.put(Direction.NORTH, box(0, 0, 13, 16, 16, 16));
        SHAPES.put(Direction.SOUTH, box(0, 0, 0, 16, 16, 3));
        SHAPES.put(Direction.EAST, box(0, 0, 0, 3, 16, 16));
        SHAPES.put(Direction.WEST, box(13, 0, 0, 16, 16, 16));
    }

    public HullPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    @Override
    protected MapCodec<? extends HullPanelBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}

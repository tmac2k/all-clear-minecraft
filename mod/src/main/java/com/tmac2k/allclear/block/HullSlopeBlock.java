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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A 45-degree wedge of hull plate: the Pilgrim's chamfers (docs/pilgrim-detail-plan.md). Where a stair steps,
 * a run of these reads as one clean bevel. {@link #FACING} is the way the slope rises (the tall back is on that
 * side, as with stairs); {@link #HALF} top hangs it upside down, for undercuts and brows. The model draws one
 * smooth face over a stepped body; the shape is four steps.
 */
public class HullSlopeBlock extends Block {
    public static final MapCodec<HullSlopeBlock> CODEC = simpleCodec(HullSlopeBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;

    private static final Map<Direction, VoxelShape> BOTTOM = new EnumMap<>(Direction.class), TOP = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape lo = Shapes.empty(), hi = Shapes.empty();
            for (int k = 0; k < 4; k++) {
                // Step k: from 4k along the rise to the back, 4k..4k+4 high (bottom) or hanging from the top.
                int a = 4 * k;
                lo = Shapes.or(lo, along(d, a, 4 * k, 4 * k + 4));
                hi = Shapes.or(hi, along(d, a, 12 - 4 * k, 16 - 4 * k));
            }
            BOTTOM.put(d, lo.optimize());
            TOP.put(d, hi.optimize());
        }
    }

    /** A box from {@code from} (0..16 along the rise toward {@code d}) to the back, between heights y0 and y1. */
    private static VoxelShape along(Direction d, int from, int y0, int y1) {
        return switch (d) {
            case EAST -> box(from, y0, 0, 16, y1, 16);
            case WEST -> box(0, y0, 0, 16 - from, y1, 16);
            case SOUTH -> box(0, y0, from, 16, y1, 16);
            default -> box(0, y0, 0, 16, y1, 16 - from);
        };
    }

    public HullSlopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, Half.BOTTOM));
    }

    @Override
    protected MapCodec<? extends HullSlopeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        BlockPos pos = ctx.getClickedPos();
        boolean top = face == Direction.DOWN || face != Direction.UP && ctx.getClickLocation().y - pos.getY() > 0.5;
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection()).setValue(HALF, top ? Half.TOP : Half.BOTTOM);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return (state.getValue(HALF) == Half.TOP ? TOP : BOTTOM).get(state.getValue(FACING));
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

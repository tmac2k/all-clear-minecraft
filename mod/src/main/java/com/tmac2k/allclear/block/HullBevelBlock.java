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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A standing 45-degree wedge of hull plate: half a block cut on the diagonal in plan, full height. Where a run of
 * stairs steps round a corner, these make one clean taper: the survey skiff's wedge nose and the ends of its
 * sponsons (docs/skiff-mk2-plan.md). {@link #FACING} and the side clockwise of it are the two full faces, the
 * diagonal faces the other way. The model is the slope's, stood on its side; the shape is four steps.
 */
public class HullBevelBlock extends Block {
    public static final MapCodec<HullBevelBlock> CODEC = simpleCodec(HullBevelBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape s = Shapes.empty();
            // In the east frame (full faces east and south), step k fills x >= 4k, z >= 12 - 4k.
            for (int k = 0; k < 4; k++) s = Shapes.or(s, turned(d, 4 * k, 12 - 4 * k));
            SHAPES.put(d, s.optimize());
        }
    }

    /** The box x >= x0, z >= z0 of the east frame, turned so east becomes {@code d}. */
    private static VoxelShape turned(Direction d, int x0, int z0) {
        return switch (d) {
            case EAST -> box(x0, 0, z0, 16, 16, 16);
            case SOUTH -> box(0, 0, x0, 16 - z0, 16, 16);          // east -> south, south -> west
            case WEST -> box(0, 0, 0, 16 - x0, 16, 16 - z0);       // east -> west, south -> north
            default -> box(z0, 0, 0, 16, 16, 16 - x0);              // north: east -> north, south -> east
        };
    }

    public HullBevelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HullBevelBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        // The diagonal faces the player: the full faces are the two away from them.
        Direction look = ctx.getHorizontalDirection();
        boolean left = switch (look) {
            case NORTH -> ctx.getClickLocation().x - ctx.getClickedPos().getX() < 0.5;
            case SOUTH -> ctx.getClickLocation().x - ctx.getClickedPos().getX() > 0.5;
            case EAST -> ctx.getClickLocation().z - ctx.getClickedPos().getZ() < 0.5;
            default -> ctx.getClickLocation().z - ctx.getClickedPos().getZ() > 0.5;
        };
        return defaultBlockState().setValue(FACING, left ? look.getCounterClockWise() : look);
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
        // A mirror swaps which side is clockwise: the full faces d, cw(d) become m(d), m(cw(d)) = ccw of m(d)... so the new facing is m(cw(d)).
        Direction d = state.getValue(FACING);
        return mirror == Mirror.NONE ? state : state.setValue(FACING, mirror.mirror(d.getClockWise()));
    }
}

package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * K5: one screen of the Keystone bunker's seven-day monitor wall (A3.4). Days 1-6 glow calm teal;
 * day 7 is black. Placing a monitor next to another one facing the same way gives it the next day,
 * so seven in a row read 1 to 7. Right-click to step a screen to the next day by hand.
 */
public class MonitorBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<MonitorBlock> CODEC = simpleCodec(MonitorBlock::new);
    public static final IntegerProperty DAY = IntegerProperty.create("day", 1, 7);

    public MonitorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DAY, 1));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DAY);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        int day = 0;
        // The screen to the left/right (as you face it) or above/below sets the count.
        for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise(), Direction.UP, Direction.DOWN}) {
            BlockState next = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(side));
            if (next.is(this) && next.getValue(FACING) == facing) day = Math.max(day, next.getValue(DAY));
        }
        return defaultBlockState().setValue(FACING, facing).setValue(DAY, Math.min(7, day + 1));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(DAY, state.getValue(DAY) % 7 + 1), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4F, 1.6F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static boolean isLit(BlockState state) {
        return state.getValue(DAY) < 7;
    }
}

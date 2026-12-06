package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * K2: the bunker's failing teal strip. Each one flickers on its own clock: long stretches lit, then a
 * short drop-out (sometimes a double blink). Strips placed by structures start flickering on their
 * first random tick, so a corridor's strips never fall into step.
 */
public class FlickeringLightStripBlock extends LightStripBlock {
    public static final MapCodec<FlickeringLightStripBlock> CODEC = simpleCodec(FlickeringLightStripBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public FlickeringLightStripBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, true));
    }

    @Override
    protected MapCodec<? extends LightStripBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = super.getStateForPlacement(ctx);
        return state == null ? null : state.setValue(LIT, true);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this) && !level.isClientSide) level.scheduleTick(pos, this, litTime(level.random));
    }

    /** Kick-starts strips that were placed without onPlace (structures, /fill). */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, litTime(random));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT)) {
            level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, 2 + random.nextInt(6));
        } else {
            level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_CLIENTS);
            // One in three drop-outs comes back for a quick second blink.
            level.scheduleTick(pos, this, random.nextInt(3) == 0 ? 3 + random.nextInt(4) : litTime(random));
        }
    }

    private static int litTime(RandomSource random) {
        return 30 + random.nextInt(170);
    }
}

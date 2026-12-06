package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * T5 (A4.6): one cell of STEWARD's great hex wall. Dark until it gets a redstone signal (the pressure
 * plates in front of the wall); then it lights, and a moment later lights every node touching it, so
 * a wave of white hex light rolls across the whole wall toward the player. Each node goes dark again
 * {@link #HOLD} ticks after it lit, so the wave fades in the same order. It can be set off again.
 */
public class HexNodeBlock extends Block {
    public static final MapCodec<HexNodeBlock> CODEC = simpleCodec(HexNodeBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Whether this lit node has already passed the light on (and is now waiting to fade). */
    public static final BooleanProperty SPREAD = BooleanProperty.create("spread");
    static final int STEP = 3, HOLD = 240;

    public HexNodeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(SPREAD, false));
    }

    @Override
    protected MapCodec<? extends HexNodeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, SPREAD);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide && !state.getValue(LIT) && level.hasNeighborSignal(pos)) {
            light(level, pos, state);
            level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 0.6F);
        }
    }

    static void light(Level level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(LIT, true).setValue(SPREAD, false), Block.UPDATE_CLIENTS);
        level.scheduleTick(pos, state.getBlock(), STEP);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        if (!state.getValue(SPREAD)) {
            for (Direction d : Direction.values()) {
                BlockPos n = pos.relative(d);
                BlockState ns = level.getBlockState(n);
                if (ns.is(this) && !ns.getValue(LIT)) light(level, n, ns);
            }
            level.setBlock(pos, state.setValue(SPREAD, true), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, HOLD);
        } else {
            level.setBlock(pos, state.setValue(LIT, false).setValue(SPREAD, false), Block.UPDATE_CLIENTS);
        }
    }
}

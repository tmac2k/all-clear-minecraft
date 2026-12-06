package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Vesper socket south of STEWARD's dais (docs/steward-build-spec.md section 3). In the last phase of Stay and
 * fight, use it and stand by it for two seconds to seat the Vesper. Lit once seated. It can't be broken.
 */
public class StewardSocketBlock extends Block {
    public static final MapCodec<StewardSocketBlock> CODEC = simpleCodec(StewardSocketBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public StewardSocketBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends StewardSocketBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) com.tmac2k.allclear.story.Monolith.useSocket(sp, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

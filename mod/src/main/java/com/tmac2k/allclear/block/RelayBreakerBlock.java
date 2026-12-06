package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The STEWARD fight's shield relay breaker (docs/steward-build-spec.md section 3). Closed while STEWARD's shield
 * holds, open (lit) in the disconnect step, tripped once struck. Only an open breaker takes a hit: a blow, a use,
 * or a real arrow, all forwarded to {@link com.tmac2k.allclear.story.Monolith}. It can't be broken.
 */
public class RelayBreakerBlock extends Block {
    public static final MapCodec<RelayBreakerBlock> CODEC = simpleCodec(RelayBreakerBlock::new);

    public enum State implements StringRepresentable {
        CLOSED, OPEN, TRIPPED;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<State> STATE = EnumProperty.create("state", State.class);

    public RelayBreakerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STATE, State.CLOSED));
    }

    @Override
    protected MapCodec<? extends RelayBreakerBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STATE);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) com.tmac2k.allclear.story.Monolith.strikeBreaker(sp, pos, false);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import com.tmac2k.allclear.story.OwnVoice;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Game plan 7.1: the long-range relay. A transmitter that reaches Mars without going through STEWARD:
 * it has to be high (y 100 or more), under open sky, with an antenna mast of six lightning rods, iron
 * bars or walls straight above it. Use it to check the site, then to talk to Marian ({@link OwnVoice}).
 */
public class RelayBlock extends Block {
    public static final MapCodec<RelayBlock> CODEC = simpleCodec(RelayBlock::new);

    public RelayBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            com.tmac2k.allclear.story.Guidance.remember(sp, com.tmac2k.allclear.story.Guidance.RELAY_KEY, net.minecraft.core.GlobalPos.of(level.dimension(), pos));
            OwnVoice.use(sp, (ServerLevel) level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Visor guidance 13.6: the relay a player last placed is the one the card's site checks read. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer sp)
            com.tmac2k.allclear.story.Guidance.remember(sp, com.tmac2k.allclear.story.Guidance.RELAY_KEY, net.minecraft.core.GlobalPos.of(level.dimension(), pos));
    }
}

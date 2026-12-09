package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import com.tmac2k.allclear.registry.ModBlockEntities;
import com.tmac2k.allclear.story.EngineerCut;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** B8: a relay substation's service port. Armed by a Vigil-suited player the relays are open for; then it drinks FE. */
public class RelayServicePortBlock extends BaseEntityBlock {
    public static final MapCodec<RelayServicePortBlock> CODEC = simpleCodec(RelayServicePortBlock::new);

    public RelayServicePortBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RelayServicePortBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.RELAY_SERVICE_PORT.get(), RelayServicePortBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof RelayServicePortBlockEntity be) EngineerCut.arm(sp, be);
        return InteractionResult.CONSUME;
    }
}

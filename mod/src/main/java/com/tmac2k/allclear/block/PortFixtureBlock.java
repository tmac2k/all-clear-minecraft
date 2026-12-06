package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import com.tmac2k.allclear.port.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The fittings of Lifeboat Field's arrivals room: the intercom, the request board, the delivery hatch,
 * the returnee locker, the Pilgrim manifest and the player's berth. One class; what a use does is decided by {@link Kind}
 * in {@link Port#use}. The front faces north at facing=north.
 */
public class PortFixtureBlock extends HorizontalDirectionalBlock {
    public enum Kind { INTERCOM, BOARD, HATCH, LOCKER, MANIFEST, BERTH }

    public static final MapCodec<PortFixtureBlock> CODEC = simpleCodec(p -> new PortFixtureBlock(p, Kind.BOARD));
    private final Kind kind;

    public PortFixtureBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) Port.use(kind, sp, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

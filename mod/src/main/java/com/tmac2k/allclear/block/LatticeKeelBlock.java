package com.tmac2k.allclear.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * The Lattice Keel: Hexium coaxed back into STEWARD's lattice round a levitite core. Laid along a
 * Create Aeronautics craft's keel it carries far more than levitite and drags far less, which is what
 * makes a hull the Pilgrim's size flyable.
 *
 * <p>It lifts only while powered by redstone ({@link #POWERED}): Sable reads the block's floating material
 * from {@code data/allclear/physics_block_properties/lattice_keel.json}, which gives the powered state the
 * {@code allclear:lattice} material and the unpowered one {@code allclear:lattice_dormant} (no lift, a
 * little drag). A pilot lands by bleeding keels off; an unpowered keel is a parked ship.
 */
public class LatticeKeelBlock extends Block {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public LatticeKeelBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(POWERED, ctx.getLevel().hasNeighborSignal(ctx.getClickedPos()));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
        if (level.isClientSide) return;
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
    }
}

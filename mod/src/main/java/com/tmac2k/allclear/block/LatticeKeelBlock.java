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
 *
 * <p>On a full signal (15) it lifts fully; on a weaker one it is {@link #EASED} ({@code allclear:lattice_eased},
 * a little under full lift), which is how a ship whose keels carry nearly all her weight can be made to sink:
 * Ctrl at the Pilgrim's typewriter turns her keel lever down a notch.
 */
public class LatticeKeelBlock extends Block {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty EASED = BooleanProperty.create("eased");
    /** The signal a keel needs to lift fully. */
    public static final int FULL = 15;

    public LatticeKeelBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false).setValue(EASED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED, EASED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return powered(defaultBlockState(), ctx.getLevel().getBestNeighborSignal(ctx.getClickedPos()));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
        if (level.isClientSide) return;
        BlockState now = powered(state, level.getBestNeighborSignal(pos));
        if (now != state) level.setBlock(pos, now, Block.UPDATE_CLIENTS);
    }

    static BlockState powered(BlockState state, int signal) {
        return state.setValue(POWERED, signal > 0).setValue(EASED, signal > 0 && signal < FULL);
    }
}

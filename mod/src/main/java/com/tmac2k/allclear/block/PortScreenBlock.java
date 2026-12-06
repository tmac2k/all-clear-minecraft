package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import com.tmac2k.allclear.port.PortEpilogue;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The relay screen in Lifeboat Field's arrivals room: six blocks, three wide and two high, that together
 * show one picture ({@link #PART} 0 to 5, left to right then top to bottom as you face it). What it shows
 * ({@link #FEED}) is the port's world state, and for a player whose story has ended, their ending (sent to
 * them alone by {@link PortEpilogue}). The front faces north at facing=north.
 */
public class PortScreenBlock extends HorizontalDirectionalBlock {
    public enum Feed implements StringRepresentable {
        /** Nothing on. */
        OFF,
        /** STEWARD's clear skies, as the colony has watched them for forty years (launch prep). */
        CLEAR,
        /** The launch held. */
        HOLD,
        /** Earth's night side with no lights (destroy). */
        DARK,
        /** The Restless kneeling (the cure). */
        KNEEL,
        /** STEWARD's first honest report (amend). */
        TRUTH,
        /** Volunteers packing for the convoy (stay and fight). */
        CONVOY,
        /** The ship stood down (warn and leave). */
        SCRUBBED,
        /** No operator: static (the launch). */
        DEPARTED;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Feed> FEED = EnumProperty.create("feed", Feed.class);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
    public static final MapCodec<PortScreenBlock> CODEC = simpleCodec(PortScreenBlock::new);

    public PortScreenBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FEED, Feed.CLEAR).setValue(PART, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FEED, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) PortEpilogue.screen(sp);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

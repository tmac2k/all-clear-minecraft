package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import com.tmac2k.allclear.story.Noise;
import com.tmac2k.allclear.story.Story;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Game plan 1.4: a tin rattle on a timer, built from lander scrap. Wind it (use it) and walk away:
 * three seconds later it rattles for ten, and every Restless within earshot goes to look. Noise
 * somewhere else, so they aren't at your door.
 */
public class NoisemakerBlock extends Block {
    public static final MapCodec<NoisemakerBlock> CODEC = simpleCodec(NoisemakerBlock::new);
    /** 0 idle; 1-3 winding down (silent); 4-13 rattling. */
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 13);
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 9, 12);
    /** Who wound each noisemaker, so the story knows whose trick worked. */
    private static final Map<BlockPos, UUID> WOUND_BY = new HashMap<>();

    public NoisemakerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(STAGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(STAGE) != 0) return InteractionResult.PASS;
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(STAGE, 1), 3);
            level.scheduleTick(pos, this, 20);
            level.playSound(null, pos, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.BLOCKS, 0.6F, 1.5F);
            WOUND_BY.put(pos.immutable(), player.getUUID());
            player.displayClientMessage(Component.translatable("message.allclear.noisemaker.wound"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int stage = state.getValue(STAGE);
        if (stage == 0) return;
        int next = stage >= 13 ? 0 : stage + 1;
        level.setBlock(pos, state.setValue(STAGE, next), 3);
        if (stage >= 4) {
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.6F, 0.7F + random.nextFloat() * 0.6F);
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 1.4F, 0.6F + random.nextFloat() * 0.4F);
            level.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 1.0);
            int heard = Noise.loud(level, pos, null, Noise.NOISEMAKER);
            UUID who = WOUND_BY.get(pos);
            if (heard > 0 && who != null && level.getPlayerByUUID(who) instanceof ServerPlayer p) {
                if (Story.award(p, "noisemaker_lured")) com.tmac2k.allclear.story.Thoughts.think(p, "noisemaker_lured");
            }
        }
        if (next == 0) WOUND_BY.remove(pos);
        else level.scheduleTick(pos, this, 20);
    }
}

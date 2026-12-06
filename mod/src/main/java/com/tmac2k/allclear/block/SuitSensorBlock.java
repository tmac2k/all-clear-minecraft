package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.story.Story;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Game plan 1.4: a survey-suit motion sensor stripped out of the lander. It watches 8 blocks round
 * itself; when a Restless comes into range it pings the visor of every player nearby (silently, in
 * the suit: a bell would bring them) and gives a redstone signal while anything is there.
 */
public class SuitSensorBlock extends Block {
    public static final MapCodec<SuitSensorBlock> CODEC = simpleCodec(SuitSensorBlock::new);
    public static final BooleanProperty TRIPPED = BooleanProperty.create("tripped");
    public static final int RANGE = 8, NOTIFY_RANGE = 64, INTERVAL = 10;
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 4, 11);

    public SuitSensorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TRIPPED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(TRIPPED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, INTERVAL);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean seen = !level.getEntitiesOfClass(RestlessEntity.class, new AABB(pos).inflate(RANGE)).isEmpty();
        boolean was = state.getValue(TRIPPED);
        if (seen != was) {
            level.setBlock(pos, state.setValue(TRIPPED, seen), 3);
            level.updateNeighborsAt(pos, this);
            if (seen) ping(level, pos);
        }
        level.scheduleTick(pos, this, INTERVAL);
    }

    private static void ping(ServerLevel level, BlockPos pos) {
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(pos) > NOTIFY_RANGE * NOTIFY_RANGE) continue;
            int dx = pos.getX() - p.getBlockX(), dz = pos.getZ() - p.getBlockZ();
            int bearing = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz))), 360);
            p.displayClientMessage(Component.translatable("message.allclear.sensor.ping",
                    Component.translatable("message.allclear.radio.dir." + RadioBlock.compass(bearing)),
                    (int) Math.sqrt(dx * dx + dz * dz)).withStyle(ChatFormatting.GOLD), true);
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.4F, 1.8F);
            if (Story.award(p, "sensor_tripped")) com.tmac2k.allclear.story.Thoughts.think(p, "sensor_tripped");
        }
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        return state.getValue(TRIPPED) ? 15 : 0;
    }
}

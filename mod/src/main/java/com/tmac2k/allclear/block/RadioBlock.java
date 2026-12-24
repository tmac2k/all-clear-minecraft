package com.tmac2k.allclear.block;

import com.mojang.serialization.MapCodec;
import com.tmac2k.allclear.worldgen.Anchors;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * S3: the rebuilt short-range radio (A1.9). Cranking it (right-click) gives a few seconds of static,
 * then the settlement answers: a friendly voice with the bearing and distance to its gate, while a
 * powder-blue reply light blinks on top. The settlement's position comes from {@link Anchors}.
 */
public class RadioBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<RadioBlock> CODEC = simpleCodec(RadioBlock::new);
    /** The powder-blue reply light. */
    public static final BooleanProperty REPLY = BooleanProperty.create("reply");
    /** 0 idle; while calling, counts ticks of static (1-4) then blinks (5-15). */
    public static final IntegerProperty PHASE = IntegerProperty.create("phase", 0, 15);
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.NORTH, box(2, 0, 4, 14, 9, 12));
        SHAPES.put(Direction.SOUTH, box(2, 0, 4, 14, 9, 12));
        SHAPES.put(Direction.EAST, box(4, 0, 2, 12, 9, 14));
        SHAPES.put(Direction.WEST, box(4, 0, 2, 12, 9, 14));
    }

    public RadioBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(REPLY, false).setValue(PHASE, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, REPLY, PHASE);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PHASE) != 0) return InteractionResult.CONSUME;
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(PHASE, 1), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.6F, 0.5F);
            player.displayClientMessage(Component.translatable("message.allclear.radio.static").withStyle(ChatFormatting.GRAY), true);
            level.scheduleTick(pos, this, 15);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int phase = state.getValue(PHASE);
        if (phase == 0) return;
        if (phase < 4) {                                                       // static
            level.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.4F, 0.4F + random.nextFloat() * 0.3F);
            level.setBlock(pos, state.setValue(PHASE, phase + 1), Block.UPDATE_ALL);
            level.scheduleTick(pos, this, 15);
            return;
        }
        if (phase == 4) reply(level, pos);
        if (phase < 15) {                                                      // blink the reply light
            level.setBlock(pos, state.setValue(PHASE, phase + 1).setValue(REPLY, !state.getValue(REPLY)), Block.UPDATE_ALL);
            if (state.getValue(REPLY)) level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.3F, 1.6F);
            level.scheduleTick(pos, this, 8);
        } else {
            level.setBlock(pos, state.setValue(PHASE, 0).setValue(REPLY, false), Block.UPDATE_ALL);
        }
    }

    /** The settlement answers everyone near the radio. */
    private void reply(ServerLevel level, BlockPos pos) {
        Component msg;
        var target = Anchors.block(level.getSeed(), Anchors.SETTLEMENT);
        if (target.isEmpty() || level.dimension() != Level.OVERWORLD) {
            msg = Component.translatable("message.allclear.radio.nothing");
        } else {
            int dx = target.get().getX() - pos.getX(), dz = target.get().getZ() - pos.getZ();
            int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz) / 10.0) * 10;
            int bearing = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz))), 360);
            msg = distance < 60
                    ? Component.translatable("message.allclear.radio.here")
                    : Component.translatable("message.allclear.radio.reply", String.format("%03d", bearing),
                    Component.translatable("message.allclear.radio.dir." + compass(bearing)), distance);
        }
        Component line = Component.translatable("message.allclear.radio.voice").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(" ")).append(msg.copy().withStyle(ChatFormatting.WHITE));
        for (ServerPlayer p : level.players()) {
            if (!p.blockPosition().closerThan(pos, 16)) continue;
            p.sendSystemMessage(line);
            // A compass tuned to the voice, once per player, so the bearing isn't lost with the chat line.
            if (level.dimension() == Level.OVERWORLD) tuneCompass(p);
        }
    }

    /** The compass to the settlement, once for each player. */
    public static void tuneCompass(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        var target = Anchors.block(level.getSeed(), Anchors.SETTLEMENT);
        if (target.isEmpty() || !com.tmac2k.allclear.story.Story.award(p, "bearing_compass")) return;
        var compass = bearingCompass(level, target.get());
        if (!p.getInventory().add(compass)) p.drop(compass, false);
        p.displayClientMessage(Component.translatable("message.allclear.radio.compass").withStyle(ChatFormatting.GOLD), true);
    }

    /** A lodestone-style compass that points at the settlement (no lodestone needed). */
    static net.minecraft.world.item.ItemStack bearingCompass(ServerLevel level, BlockPos at) {
        var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COMPASS);
        stack.set(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER, new net.minecraft.world.item.component.LodestoneTracker(
                java.util.Optional.of(net.minecraft.core.GlobalPos.of(level.dimension(), at)), false));
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                Component.translatable("item.allclear.bearing_compass").withStyle(ChatFormatting.AQUA));
        return stack;
    }

    public static String compass(int bearing) {
        String[] dirs = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return dirs[Math.floorMod(Math.round(bearing / 45f), 8)];
    }
}

package com.tmac2k.allclear.item;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.story.Noise;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Game plan 1.3: the Pilgrim's hull cutter. Cuts a hull block free in one go and turns torn
 * plating into clean plate (two from a torn one) that can wall up a shelter. Fast, and very loud:
 * every Restless within earshot hears it, and it counts toward how big night one's pack is.
 */
public class CuttingTorchItem extends Item {
    /** Hull blocks the torch can cut free (plain and torn plate, slabs, stairs, the dark plate). */
    public static final TagKey<Block> CUTTABLE = TagKey.create(Registries.BLOCK, AllClear.id("cutting_torch_cuttable"));

    public CuttingTorchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(CUTTABLE)) return InteractionResult.PASS;
        if (level instanceof ServerLevel sl) {
            if (com.tmac2k.allclear.sky.Ship.isHull(sl, pos) || com.tmac2k.allclear.sky.Canopy.isHull(sl, pos)) return InteractionResult.FAIL;   // neither ship nor station is salvage
            boolean torn = state.is(ModBlocks.TORN_HULL_PLATE.get()) || state.is(ModBlocks.TORN_HULL_PLATE_ORANGE.get());
            ItemStack out = torn ? new ItemStack(ModBlocks.HULL_PLATE.get(), 2) : new ItemStack(state.getBlock().asItem());
            level.destroyBlock(pos, false, ctx.getPlayer());
            Block.popResource(level, pos, out);
            sl.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.0);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.4, 0.4, 0.4, 0.1);
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 1.4F);
            level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.4F, 1.8F);
            if (ctx.getPlayer() instanceof ServerPlayer player) {
                Noise.loud(sl, pos, player, Noise.TORCH);
                ctx.getItemInHand().hurtAndBreak(1, player, ctx.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                        ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.allclear.cutting_torch.desc").withStyle(ChatFormatting.GRAY));
    }
}

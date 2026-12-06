package com.tmac2k.allclear.item;

import com.tmac2k.allclear.registry.ModEffects;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Scent mask (R2): mud and crushed leaves smeared over the suit. Hold use for a moment to put it on;
 * for {@link #DURATION_TICKS} the Restless can only smell you from {@code Scent.MASKED_RANGE}
 * blocks. Sight and hearing still work, so stay out of view and keep quiet.
 */
public class ScentMaskItem extends Item {
    /** Three minutes. */
    public static final int DURATION_TICKS = 20 * 60 * 3;

    public ScentMaskItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 30;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BRUSH;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide) {
            entity.addEffect(new MobEffectInstance(ModEffects.MASKED, DURATION_TICKS, 0, false, false, true));
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.MUD_PLACE, SoundSource.PLAYERS, 1.0F, 0.9F);
        }
        if (!(entity instanceof Player player) || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.allclear.scent_mask.tooltip").withStyle(ChatFormatting.GRAY));
    }
}

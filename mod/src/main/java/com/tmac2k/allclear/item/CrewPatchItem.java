package com.tmac2k.allclear.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * W5: a crew member's shoulder patch, a clue found inside the settlement (A2.8). Right-click to
 * look at it closely: the text is in the lang file ({@code item.allclear.crew_patch_<n>.read}).
 */
public class CrewPatchItem extends Item {
    private final int crew;

    public CrewPatchItem(int crew, Properties properties) {
        super(properties);
        this.crew = crew;
    }

    public int crew() {
        return crew;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            player.sendSystemMessage(Component.translatable("item.allclear.crew_patch_" + crew + ".read")
                    .withStyle(ChatFormatting.GOLD));
        } else {
            player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.6F, 1.2F);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.allclear.crew_patch.tooltip").withStyle(ChatFormatting.GRAY));
    }
}

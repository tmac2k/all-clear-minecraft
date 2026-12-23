package com.tmac2k.allclear.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The net map (Line of Sight, slice C): the county net's own chart, handed over by the first station put back on
 * the air. Using it shows the crash, every station found (grey) or restored (amber) and STEWARD's sites (cyan),
 * with a bearing and a distance to each.
 */
public class NetMapItem extends Item {
    public NetMapItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) com.tmac2k.allclear.world.Net.sync(sp, true);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.allclear.net_map.desc").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.allclear.net_map.use").withStyle(ChatFormatting.GOLD));
    }
}

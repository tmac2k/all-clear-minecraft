package com.tmac2k.allclear.item;

import com.tmac2k.allclear.AllClear;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * Marian survey kit (game plan 1.3): pick, axe and shovel in one, iron grade. Its other virtue is
 * that it's quiet: broken carefully (sneaking), blocks make no sound the Restless can hear
 * (handled in {@link com.tmac2k.allclear.story.StoryEvents}).
 */
public class MultiToolItem extends DiggerItem {
    public static final TagKey<Block> MINEABLE = TagKey.create(Registries.BLOCK, AllClear.id("mineable/multitool"));

    public MultiToolItem(Tier tier, Properties properties) {
        super(tier, MINEABLE, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.allclear.marian_multitool.desc").withStyle(ChatFormatting.GRAY));
    }
}

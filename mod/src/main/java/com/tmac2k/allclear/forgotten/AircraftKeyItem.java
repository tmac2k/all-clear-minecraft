package com.tmac2k.allclear.forgotten;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** An aircraft key: uncut until it's used on an aircraft, then it fits that one (see {@link AircraftKeys}). */
public class AircraftKeyItem extends Item {
    public AircraftKeyItem(Properties props) {
        super(props.stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        String name = AircraftKeys.fitsName(stack);
        if (AircraftKeys.fits(stack) == null) {
            lines.add(Component.translatable("item.allclear.aircraft_key.uncut").withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("item.allclear.aircraft_key.fits", name).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("item.allclear.aircraft_key.toggle").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }
}

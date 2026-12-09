package com.tmac2k.allclear.registry;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * D2: a radio of my own, in three parts across chapters 3-5: a Cradlium mast, a Vigilite tuning crystal, and a
 * Keystone-band core from the bunker's comms rack (or a rough one crafted). The long-range relay is the parts plus fluix.
 */
public final class RelayParts {
    private RelayParts() {}

    public static final DeferredItem<Item> MAST = part("relay_mast");
    public static final DeferredItem<Item> CRYSTAL = part("tuning_crystal");
    public static final DeferredItem<Item> CORE = part("keystone_band_core");

    private static DeferredItem<Item> part(String name) {
        return ModItems.ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(16)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.translatable("item.allclear." + name + ".desc").withStyle(ChatFormatting.GRAY));
                tip.add(Component.translatable("item.allclear.relay_part").withStyle(ChatFormatting.GOLD));
            }
        });
    }

    public static void init() {}

    public static List<DeferredItem<Item>> all() {
        return List.of(MAST, CRYSTAL, CORE);
    }
}

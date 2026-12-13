package com.tmac2k.allclear.registry;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The six parts of the Keystone (docs/questline-review.md, chapter 3's hub). Clause 9 asks for the three
 * marks, so three parts are seals (Concord, Mandate, Vesper). The other three carry the order: a voice
 * STEWARD doesn't own, the power to send it, and an open sky. Each part's recipe takes one hard item
 * from one machine mod, so the Keystone takes all of them.
 */
public final class KeystoneParts {
    private KeystoneParts() {}

    public static final DeferredItem<Item> CONCORD_SEAL = part("concord_seal");
    public static final DeferredItem<Item> MANDATE_SEAL = part("mandate_seal");
    public static final DeferredItem<Item> VESPER_SEAL = part("vesper_seal");
    public static final DeferredItem<Item> MARIAN_UPLINK = part("marian_uplink");
    public static final DeferredItem<Item> KEYSTONE_CELL = part("keystone_cell");
    public static final DeferredItem<Item> SKY_VANE = part("sky_vane");
    /** The seventh part (docs/renewable-ores-plan.md): combs from the three ore bees, around a block of Cradlium. */
    public static final DeferredItem<Item> ACCORD_COMB = part("accord_comb");

    private static DeferredItem<Item> part(String name) {
        return ModItems.ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.translatable("item.allclear." + name + ".desc").withStyle(ChatFormatting.GRAY));
                if (name.equals("marian_uplink")) tip.add(com.tmac2k.allclear.story.UplinkTuning.isTuned(stack)
                        ? Component.translatable("item.allclear.marian_uplink.tuned").withStyle(ChatFormatting.AQUA)
                        : Component.translatable("item.allclear.marian_uplink.untuned").withStyle(ChatFormatting.RED));
                tip.add(Component.translatable("item.allclear.keystone_part").withStyle(ChatFormatting.DARK_AQUA));
            }
        });
    }

    /** Loads the class so the items above join the shared register before it fires. */
    public static void init() {}

    public static List<DeferredItem<Item>> all() {
        return List.of(CONCORD_SEAL, MANDATE_SEAL, VESPER_SEAL, MARIAN_UPLINK, KEYSTONE_CELL, SKY_VANE, ACCORD_COMB);
    }
}

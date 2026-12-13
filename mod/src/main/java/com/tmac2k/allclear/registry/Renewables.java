package com.tmac2k.allclear.registry;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Renewable materials (docs/renewable-ores-plan.md): Create's diamond and netherite tiers, and the story ores grown
 * as Mystical Agriculture crops on Magical Soil. The recipes are data with mod_loaded conditions; these are the items.
 */
public final class Renewables {
    private Renewables() {}

    // ---------------------------------------------------------------- nuggets and storage blocks

    public static final DeferredItem<Item> CRADLIUM_NUGGET = plain("cradlium_nugget", Rarity.UNCOMMON);
    public static final DeferredItem<Item> VIGILITE_NUGGET = plain("vigilite_nugget", Rarity.UNCOMMON);
    public static final DeferredItem<Item> HEXIUM_NUGGET = plain("hexium_nugget", Rarity.UNCOMMON);

    public static final DeferredBlock<Block> VIGILITE_BLOCK = ModBlocks.BLOCKS.register("vigilite_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN)
                    .strength(5F, 8F).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(s -> 6)));
    public static final DeferredBlock<Block> HEXIUM_BLOCK = ModBlocks.BLOCKS.register("hexium_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW)
                    .strength(5F, 8F).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 6)));
    public static final DeferredItem<BlockItem> VIGILITE_BLOCK_ITEM = ModItems.ITEMS.registerSimpleBlockItem(VIGILITE_BLOCK);
    public static final DeferredItem<BlockItem> HEXIUM_BLOCK_ITEM = ModItems.ITEMS.registerSimpleBlockItem(HEXIUM_BLOCK);

    // ---------------------------------------------------------------- Create: pressure diamond (chapter 3)

    public static final DeferredItem<Item> PRESSED_CARBON = described("pressed_carbon");
    /** Sequenced assembly's transitional item; never kept, so it doesn't stack. */
    public static final DeferredItem<Item> INCOMPLETE_CARBON_CORE = ModItems.ITEMS.register("incomplete_carbon_core",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> CARBON_CORE = described("carbon_core");

    // ---------------------------------------------------------------- Create: reforged netherite (chapter 4)

    public static final DeferredItem<Item> DEBRIS_COMPOUND = described("debris_compound");

    // ---------------------------------------------------------------- Mystical Agriculture: the crux

    /** The crux for the magical-tier crops: it sits under the farmland they grow on. */
    public static final DeferredBlock<Block> MAGICAL_SOIL = ModBlocks.BLOCKS.register("magical_soil",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN)
                    .strength(0.6F).sound(SoundType.GRASS).lightLevel(s -> 4)));
    public static final DeferredItem<BlockItem> MAGICAL_SOIL_ITEM = ModItems.ITEMS.register("magical_soil",
            () -> new BlockItem(MAGICAL_SOIL.get(), new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                    tip.add(Component.translatable("block.allclear.magical_soil.desc").withStyle(ChatFormatting.GRAY));
                }
            });

    private static DeferredItem<Item> plain(String name, Rarity rarity) {
        return ModItems.ITEMS.register(name, () -> new Item(new Item.Properties().rarity(rarity)));
    }

    private static DeferredItem<Item> described(String name) {
        return ModItems.ITEMS.register(name, () -> new Item(new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.translatable("item.allclear." + name + ".desc").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    /** Loads the class so everything above is registered before the registers fire. */
    public static void init() {}

    public static List<DeferredItem<? extends Item>> tabItems() {
        return List.of(CRADLIUM_NUGGET, VIGILITE_NUGGET, VIGILITE_BLOCK_ITEM, HEXIUM_NUGGET, HEXIUM_BLOCK_ITEM,
                PRESSED_CARBON, CARBON_CORE, DEBRIS_COMPOUND, MAGICAL_SOIL_ITEM);
    }
}

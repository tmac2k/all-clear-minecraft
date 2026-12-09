package com.tmac2k.allclear.forgotten;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * What a Forgotten takes from a container (docs/forgotten-spec.md section 5): one stack or part of one per
 * visit, up to {@link ForgottenConfig#maxStackTaken()} of a stackable item or one unstackable item, weighted
 * toward food and raw materials. Only the everyday and replaceable: never All Clear's own items (story and
 * quest items, the Kestrel), anything enchanted or above common rarity, anything that holds items,
 * fluid or energy (storage cells, toolboxes, tanks, batteries), shulker boxes, backpacks, named things, or
 * anything tagged {@code allclear:forgotten_wont_take}. Where it took the last of a stack it leaves a scrap of
 * torn cloth: the calling card that tells the player someone was here (review 0156).
 */
public final class ForgottenLoot {
    public static final TagKey<Item> WONT_TAKE = TagKey.create(Registries.ITEM, AllClear.id("forgotten_wont_take"));
    private static final TagKey<Item> ORES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static final TagKey<Item> INGOTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots"));
    private static final TagKey<Item> RAW = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "raw_materials"));
    private static final TagKey<Item> GEMS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "gems"));
    /** A container is only worth sneaking in for if it holds something they want at least this much. */
    static final int WORTH = 4;

    private ForgottenLoot() {}

    /** A container they may rummage in: lidded or GUI storage, not a machine, not unopened worldgen loot. */
    public static Container container(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof BaseContainerBlockEntity c)) return null;
        ResourceLocation id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
        if (id == null || id.getNamespace().equals("lootr")) return null;   // per-player loot: not theirs to take
        if (be instanceof net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity || id.getPath().contains("shulker")) return null;   // never a shulker box
        if (be instanceof RandomizableContainerBlockEntity r && r.getLootTable() != null) return null;
        String path = id.getPath();
        boolean storage = be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity
                || be instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity
                || path.contains("chest") || path.contains("barrel") || path.contains("crate") || path.contains("cabinet")
                || path.contains("drawer") || path.contains("locker");
        return storage ? c : null;
    }

    public static boolean wontTake(ItemStack s) {
        if (s.isEmpty() || s.is(WONT_TAKE)) return true;
        Item item = s.getItem();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (id.getNamespace().equals(AllClear.MODID) || id.getNamespace().equals("immersive_aircraft")) return true;
        String path = id.getPath();
        if (path.contains("backpack") || path.contains("shulker") || path.contains("toolbox") || path.contains("cell")
                || path.contains("tank") || path.contains("battery") || path.contains("drive")) return true;
        if (item instanceof SpawnEggItem) return true;
        if (item instanceof BlockItem b && b.getBlock() instanceof ShulkerBoxBlock) return true;
        if (s.has(DataComponents.WRITTEN_BOOK_CONTENT) || s.has(DataComponents.WRITABLE_BOOK_CONTENT)) return true;
        // Precious or irreplaceable: enchanted, rare, or a thing that holds other things.
        if (s.isEnchanted() || s.has(DataComponents.STORED_ENCHANTMENTS) || s.getRarity() != Rarity.COMMON) return true;
        if (s.has(DataComponents.CONTAINER) || s.has(DataComponents.BUNDLE_CONTENTS) || s.has(DataComponents.BLOCK_ENTITY_DATA)) return true;
        if (s.getCapability(Capabilities.ItemHandler.ITEM) != null || s.getCapability(Capabilities.FluidHandler.ITEM) != null
                || s.getCapability(Capabilities.EnergyStorage.ITEM) != null) return true;
        return s.has(DataComponents.CUSTOM_NAME);   // a named thing is someone's keepsake: leave it
    }

    /** How much they want it: 0 = never. Anything under {@link #WORTH} is only taken from a chest worth the trip. */
    static int want(ItemStack s) {
        if (wontTake(s)) return 0;
        FoodProperties food = s.get(DataComponents.FOOD);
        if (food != null) return food.effects().isEmpty() ? 10 : 1;   // not rotten flesh or spider eyes
        if (s.is(Items.POTION) || s.is(Items.HONEY_BOTTLE)) return 9;
        if (s.is(ORES) || s.is(INGOTS) || s.is(RAW) || s.is(GEMS)) return 8;
        if (s.is(ItemTags.ARROWS) || s.is(Items.GUNPOWDER)) return 6;
        if (s.isDamageableItem()) return 4;                 // plain tools, weapons, armour
        if (s.is(Items.TORCH) || s.is(Items.COAL) || s.is(Items.CHARCOAL) || s.is(Items.STRING) || s.is(Items.LEATHER)) return 4;
        return 1;
    }

    /** Whether the container holds anything worth sneaking in for. */
    public static boolean worthIt(Container c) {
        return value(c) > 0;
    }

    /** How tempting a container is: the sum of what they want in it, or 0 when there's nothing worth the trip. */
    public static int value(Container c) {
        int sum = 0, best = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            int w = want(c.getItem(i));
            sum += w;
            best = Math.max(best, w);
        }
        return best >= WORTH ? sum : 0;
    }

    /**
     * Takes their pick out of the container and returns it (empty if nothing suits). If the slot is left empty,
     * a scrap of torn cloth is left in it.
     */
    public static ItemStack take(Container c, RandomSource rnd, int maxStack) {
        int total = 0;
        int[] weights = new int[c.getContainerSize()];
        for (int i = 0; i < weights.length; i++) {
            int w = want(c.getItem(i));
            weights[i] = w * w;   // squared: strongly prefer survival things
            total += weights[i];
        }
        if (total == 0) return ItemStack.EMPTY;
        int roll = rnd.nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0) {
                ItemStack in = c.getItem(i);
                int n = in.isStackable() ? Math.min(maxStack, in.getCount()) : 1;
                ItemStack taken = c.removeItem(i, n);
                if (c.getItem(i).isEmpty()) c.setItem(i, new ItemStack(ModItems.TORN_CLOTH.get()));
                c.setChanged();
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }
}

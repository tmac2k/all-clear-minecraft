package com.tmac2k.allclear.forgotten;

import com.tmac2k.allclear.AllClear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;

/**
 * What a Forgotten takes from a container (docs/forgotten-spec.md section 5): one stack or part of one per
 * visit, up to {@link ForgottenConfig#maxStackTaken()} of a stackable item or one unstackable item, weighted
 * toward survival things. Never All Clear's own items (story and quest items, keys, the Kestrel), never
 * vehicles, shulker boxes, backpacks or anything tagged {@code allclear:forgotten_wont_take}.
 */
public final class ForgottenLoot {
    public static final TagKey<Item> WONT_TAKE = TagKey.create(Registries.ITEM, AllClear.id("forgotten_wont_take"));
    private static final TagKey<Item> ORES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static final TagKey<Item> INGOTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots"));
    private static final TagKey<Item> RAW = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "raw_materials"));
    private static final TagKey<Item> GEMS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "gems"));

    private ForgottenLoot() {}

    /** A container they may rummage in: lidded or GUI storage, not a machine, not unopened worldgen loot. */
    public static Container container(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof BaseContainerBlockEntity c)) return null;
        ResourceLocation id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
        if (id == null || id.getNamespace().equals("lootr")) return null;   // per-player loot: not theirs to take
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
        if (id.getPath().contains("backpack") || id.getPath().contains("shulker")) return true;
        if (item instanceof SpawnEggItem) return true;
        if (item instanceof BlockItem b && b.getBlock() instanceof ShulkerBoxBlock) return true;
        if (s.has(DataComponents.WRITTEN_BOOK_CONTENT) || s.has(DataComponents.WRITABLE_BOOK_CONTENT)) return true;
        return s.has(DataComponents.CUSTOM_NAME);   // a named thing is someone's keepsake: leave it
    }

    /** How much they want it: 0 = never. */
    static int want(ItemStack s) {
        if (wontTake(s)) return 0;
        if (s.has(DataComponents.FOOD)) return 10;
        if (s.is(Items.POTION) || s.is(Items.GOLDEN_APPLE) || s.is(Items.HONEY_BOTTLE)) return 9;
        if (s.is(ORES) || s.is(INGOTS) || s.is(RAW) || s.is(GEMS)) return 8;
        if (s.isDamageableItem()) return 7;                 // tools, weapons, armour
        if (s.is(ItemTags.ARROWS) || s.is(Items.GUNPOWDER)) return 6;
        if (s.is(Items.TORCH) || s.is(Items.COAL) || s.is(Items.CHARCOAL) || s.is(Items.STRING) || s.is(Items.LEATHER)) return 4;
        return 1;
    }

    /** Whether the container holds anything they'd take. */
    public static boolean worthIt(Container c) {
        for (int i = 0; i < c.getContainerSize(); i++) if (want(c.getItem(i)) > 0) return true;
        return false;
    }

    /** Takes their pick out of the container and returns it (empty if nothing suits). */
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
                ItemStack taken = in.split(n);
                c.setChanged();
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }
}

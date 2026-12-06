package com.tmac2k.allclear.registry;

import com.tmac2k.allclear.AllClear;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The survey suit the player wakes up in: the Cradlium suit's look (white shell, orange bands, orange-rimmed
 * helmet) as a thin, close-fitting suit with an open visor that shows the wearer's face. No 3D parts; the
 * client draws it tight to the body (SuitArmorModels). Worn from the first minute (StoryEvents' "wake").
 * Light protection, a little under iron, and it never breaks: it's the suit you came in.
 */
public final class SurveySuit {
    private SurveySuit() {}

    public static final String NAME = "survey_suit";

    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, AllClear.MODID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MATERIAL = MATERIALS.register(NAME, () -> {
        Map<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
        defense.put(ArmorItem.Type.HELMET, 2);
        defense.put(ArmorItem.Type.CHESTPLATE, 5);
        defense.put(ArmorItem.Type.LEGGINGS, 4);
        defense.put(ArmorItem.Type.BOOTS, 1);
        defense.put(ArmorItem.Type.BODY, 4);
        return new ArmorMaterial(defense, 12, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.EMPTY,
                List.of(new ArmorMaterial.Layer(AllClear.id(NAME))), 0.0F, 0.0F);
    });

    public static final DeferredItem<ArmorItem> HELMET = piece("helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> CHESTPLATE = piece("chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> LEGGINGS = piece("leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOOTS = piece("boots", ArmorItem.Type.BOOTS);

    private static DeferredItem<ArmorItem> piece(String part, ArmorItem.Type type) {
        return ModItems.ITEMS.register(NAME + "_" + part, () -> new ArmorItem(MATERIAL, type,
                new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).component(DataComponents.UNBREAKABLE, new Unbreakable(true))));
    }

    public static List<DeferredItem<ArmorItem>> pieces() {
        return List.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS);
    }

    public static void register(IEventBus modBus) {
        MATERIALS.register(modBus);
    }

    /** Puts the suit on: each piece into its slot if that slot is free, otherwise into the pack. */
    public static void equip(ServerPlayer player) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        List<DeferredItem<ArmorItem>> pieces = pieces();
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = new ItemStack(pieces.get(i).get());
            if (player.getItemBySlot(slots[i]).isEmpty()) player.setItemSlot(slots[i], stack);
            else if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }
}

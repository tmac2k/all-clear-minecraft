package com.tmac2k.allclear.registry;

import com.tmac2k.allclear.AllClear;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * One gear set per story ore (docs/gear-sets.md): the Cradle set (Cradlium), the Vigil set (Vigilite)
 * and the Sovereign set (Hexium). The numbers are Allthemodium's: Cradlium uses Allthemodium's, Vigilite
 * Vibranium's and Hexium Unobtainium's. Everything is unbreakable and fire resistant.
 */
public final class OreGear {
    private OreGear() {}

    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, AllClear.MODID);

    // ---------------------------------------------------------------- refining Vigilite and Hexium

    /** Four Vigilite shards pressed together; smelts into an ingot. */
    public static final DeferredItem<Item> UNREFINED_VIGILITE = ModItems.ITEMS.register("unrefined_vigilite",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> VIGILITE_INGOT = ModItems.ITEMS.register("vigilite_ingot",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    /** Four Hexium shards, their lattice coaxed back into one piece; only a blast furnace sets it. */
    public static final DeferredItem<Item> HEXIUM_LATTICE = ModItems.ITEMS.register("hexium_lattice",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> HEXIUM_INGOT = ModItems.ITEMS.register("hexium_ingot",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    // ---------------------------------------------------------------- the ladder (docs/questline-review.md)

    /** Ores only a Cradlium pick or better takes (Vigilite), and only a Vigilite pick or better (Hexium). */
    public static final TagKey<Block> NEEDS_CRADLIUM_TOOL = BlockTags.create(AllClear.id("needs_cradlium_tool"));
    public static final TagKey<Block> NEEDS_VIGILITE_TOOL = BlockTags.create(AllClear.id("needs_vigilite_tool"));
    public static final TagKey<Block> INCORRECT_FOR_CRADLIUM_TOOL = BlockTags.create(AllClear.id("incorrect_for_cradlium_tool"));
    public static final TagKey<Block> INCORRECT_FOR_VIGILITE_TOOL = BlockTags.create(AllClear.id("incorrect_for_vigilite_tool"));
    public static final TagKey<Block> INCORRECT_FOR_HEXIUM_TOOL = BlockTags.create(AllClear.id("incorrect_for_hexium_tool"));
    /** Tools that count as Cradlium grade or better, and Vigilite grade or better, whatever mod they are from. */
    public static final TagKey<Item> CRADLIUM_GRADE_TOOLS = ItemTags.create(AllClear.id("cradlium_grade_tools"));
    public static final TagKey<Item> VIGILITE_GRADE_TOOLS = ItemTags.create(AllClear.id("vigilite_grade_tools"));

    /**
     * Each suit is the one before it, upgraded at a smithing table: the piece, a plating of the new metal
     * and that tier's template. Templates are in every hold chest, and can be crafted and copied.
     */
    public static final DeferredItem<Item> CRADLIUM_PLATING = ModItems.ITEMS.register("cradlium_plating",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> VIGILITE_PLATING = ModItems.ITEMS.register("vigilite_plating",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> HEXIUM_PLATING = ModItems.ITEMS.register("hexium_plating",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> CRADLE_TEMPLATE = ModItems.ITEMS.register("cradle_upgrade_template",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> VIGIL_TEMPLATE = ModItems.ITEMS.register("vigil_upgrade_template",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> SOVEREIGN_TEMPLATE = ModItems.ITEMS.register("sovereign_upgrade_template",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    // ---------------------------------------------------------------- tiers (Allthemodium's ATMTier)

    public static final Tier CRADLIUM_TIER = new SimpleTier(INCORRECT_FOR_CRADLIUM_TOOL, 9001, 15.0F, 12.0F, 85,
            () -> Ingredient.of(StoryItems.CRADLIUM_INGOT.get()));
    public static final Tier VIGILITE_TIER = new SimpleTier(INCORRECT_FOR_VIGILITE_TOOL, 9001, 16.0F, 25.0F, 100,
            () -> Ingredient.of(VIGILITE_INGOT.get()));
    public static final Tier HEXIUM_TIER = new SimpleTier(INCORRECT_FOR_HEXIUM_TOOL, 9001, 18.0F, 35.0F, 125,
            () -> Ingredient.of(HEXIUM_INGOT.get()));

    // ---------------------------------------------------------------- armour materials (Allthemodium's ArmorRegistries)

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> CRADLIUM_ARMOR = armor("cradlium", 4, 9, 7, 4, 85, 5.0F, 0.5F,
            () -> Ingredient.of(StoryItems.CRADLIUM_INGOT.get()));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> VIGILITE_ARMOR = armor("vigilite", 6, 11, 9, 6, 105, 9.0F, 0.8F,
            () -> Ingredient.of(VIGILITE_INGOT.get()));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> HEXIUM_ARMOR = armor("hexium", 8, 13, 11, 8, 125, 15.0F, 1.0F,
            () -> Ingredient.of(HEXIUM_INGOT.get()));

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> armor(String name, int helmet, int chest, int legs, int boots,
                                                                      int enchant, float toughness, float knockback,
                                                                      Supplier<Ingredient> repair) {
        return ARMOR_MATERIALS.register(name, () -> {
            Map<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
            defense.put(ArmorItem.Type.HELMET, helmet);
            defense.put(ArmorItem.Type.CHESTPLATE, chest);
            defense.put(ArmorItem.Type.LEGGINGS, legs);
            defense.put(ArmorItem.Type.BOOTS, boots);
            defense.put(ArmorItem.Type.BODY, chest - 1);
            return new ArmorMaterial(defense, enchant, SoundEvents.ARMOR_EQUIP_NETHERITE, repair,
                    List.of(new ArmorMaterial.Layer(AllClear.id(name))), toughness, knockback);
        });
    }

    // ---------------------------------------------------------------- the three sets

    public static final Set CRADLIUM = new Set("cradlium", CRADLIUM_TIER, CRADLIUM_ARMOR,
            5, -1.4F, 2.0F, -1.0F, 9.0F, -3.2F, 2.0F, -1.0F);
    public static final Set VIGILITE = new Set("vigilite", VIGILITE_TIER, VIGILITE_ARMOR,
            10, -0.4F, 4.0F, -0.8F, 12.0F, -3.0F, 4.0F, -0.8F);
    public static final Set HEXIUM = new Set("hexium", HEXIUM_TIER, HEXIUM_ARMOR,
            15, 0.4F, 6.0F, -0.6F, 15.0F, -2.8F, 6.0F, -0.6F);

    /** A sword, pickaxe, axe and shovel, and four armour pieces, all of one metal. */
    public static final class Set {
        public final DeferredItem<SwordItem> sword;
        public final DeferredItem<PickaxeItem> pickaxe;
        public final DeferredItem<AxeItem> axe;
        public final DeferredItem<ShovelItem> shovel;
        public final DeferredItem<ArmorItem> helmet, chestplate, leggings, boots;

        Set(String metal, Tier tier, Holder<ArmorMaterial> material,
            int swordDamage, float swordSpeed, float pickDamage, float pickSpeed,
            float axeDamage, float axeSpeed, float shovelDamage, float shovelSpeed) {
            sword = ModItems.ITEMS.register(metal + "_sword", () -> new SwordItem(tier,
                    gear().attributes(SwordItem.createAttributes(tier, swordDamage, swordSpeed))));
            pickaxe = ModItems.ITEMS.register(metal + "_pickaxe", () -> new PickaxeItem(tier,
                    gear().attributes(PickaxeItem.createAttributes(tier, pickDamage, pickSpeed))));
            axe = ModItems.ITEMS.register(metal + "_axe", () -> new AxeItem(tier,
                    gear().attributes(AxeItem.createAttributes(tier, axeDamage, axeSpeed))));
            shovel = ModItems.ITEMS.register(metal + "_shovel", () -> new ShovelItem(tier,
                    gear().attributes(ShovelItem.createAttributes(tier, shovelDamage, shovelSpeed))));
            helmet = ModItems.ITEMS.register(metal + "_helmet", () -> new ArmorItem(material, ArmorItem.Type.HELMET, gear().stacksTo(1)));
            chestplate = ModItems.ITEMS.register(metal + "_chestplate", () -> new ArmorItem(material, ArmorItem.Type.CHESTPLATE, gear().stacksTo(1)));
            leggings = ModItems.ITEMS.register(metal + "_leggings", () -> new ArmorItem(material, ArmorItem.Type.LEGGINGS, gear().stacksTo(1)));
            boots = ModItems.ITEMS.register(metal + "_boots", () -> new ArmorItem(material, ArmorItem.Type.BOOTS, gear().stacksTo(1)));
        }

        public List<DeferredItem<? extends Item>> items() {
            return List.of(helmet, chestplate, leggings, boots, sword, pickaxe, axe, shovel);
        }
    }

    private static Item.Properties gear() {
        return new Item.Properties().rarity(Rarity.EPIC).fireResistant().component(DataComponents.UNBREAKABLE, new Unbreakable(true));
    }

    public static void register(IEventBus modBus) {
        ARMOR_MATERIALS.register(modBus);
    }

    /** For the creative tab: each ore's refining items, then its set. */
    public static List<DeferredItem<? extends Item>> tabItems() {
        var out = new java.util.ArrayList<DeferredItem<? extends Item>>(List.of(CRADLE_TEMPLATE, CRADLIUM_PLATING));
        out.addAll(CRADLIUM.items());
        out.addAll(List.of(UNREFINED_VIGILITE, VIGILITE_INGOT, VIGIL_TEMPLATE, VIGILITE_PLATING));
        out.addAll(VIGILITE.items());
        out.addAll(List.of(HEXIUM_LATTICE, HEXIUM_INGOT, SOVEREIGN_TEMPLATE, HEXIUM_PLATING));
        out.addAll(HEXIUM.items());
        return out;
    }
}

package com.tmac2k.allclear.registry;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.item.CrewPatchItem;
import com.tmac2k.allclear.item.ScentMaskItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AllClear.MODID);

    public static final DeferredItem<DeferredSpawnEggItem> RESTLESS_SPAWN_EGG = ITEMS.register(
            "restless_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.RESTLESS, 0xC2AE8C, 0xA8FF7A, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> FACSIMILE_SPAWN_EGG = ITEMS.register(
            "facsimile_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FACSIMILE, 0xF2EEE6, 0xA9C8E8, new Item.Properties()));


    public static final DeferredItem<DeferredSpawnEggItem> CREW_SPAWN_EGG = ITEMS.register(
            "crew_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.CREW, 0xEDEBE6, 0xE8742A, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> BLANK_SPAWN_EGG = ITEMS.register(
            "blank_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.BLANK, 0xFFFFFF, 0xDDE6EE, new Item.Properties()));

    /** R2: mud and leaves smeared on the suit. Hides your scent for a few minutes. */
    public static final DeferredItem<ScentMaskItem> SCENT_MASK = ITEMS.register(
            "scent_mask", () -> new ScentMaskItem(new Item.Properties().stacksTo(16)));

    /** Line of Sight: a visor cut from domeglass. Use it wearing the survey helmet: the cracked one comes out and the suit seals. */
    public static final DeferredItem<com.tmac2k.allclear.item.DomeglassVisorItem> DOMEGLASS_VISOR = ITEMS.register(
            "domeglass_visor", () -> new com.tmac2k.allclear.item.DomeglassVisorItem(new Item.Properties().stacksTo(1)));

    /** W2: places a pod with a sleeping crew member inside. Creative / structures only. */
    public static final DeferredItem<BlockItem> CREW_POD = ITEMS.registerSimpleBlockItem(ModBlocks.CREW_POD);

    /** Plain block items for the building blocks (light strips, panels, hull plates and so on). */
    public static final List<DeferredItem<BlockItem>> BLOCK_ITEMS = new ArrayList<>();

    static {
        for (var block : ModBlocks.WITH_ITEMS) BLOCK_ITEMS.add(ITEMS.registerSimpleBlockItem(block));
    }

    /** W5: one patch per crew member. */
    public static final List<DeferredItem<CrewPatchItem>> CREW_PATCHES = new ArrayList<>();

    static {
        for (int i = 1; i <= 5; i++) {
            int n = i;
            CREW_PATCHES.add(ITEMS.register("crew_patch_" + n,
                    () -> new CrewPatchItem(n, new Item.Properties().stacksTo(1))));
        }
    }

    /** Lifeboat Field's transponder: carried (inventory or off hand), it brings your lander down at the port. */
    public static final DeferredItem<Item> PORT_TRANSPONDER = ITEMS.register("port_transponder",
            () -> new Item(new Item.Properties().stacksTo(1)) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                            List<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
                    tooltip.add(net.minecraft.network.chat.Component.translatable("item.allclear.port_transponder.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    /** Your own crew patch, left on your berth at the port once your story has ended. */
    public static final DeferredItem<Item> PILGRIM_PATCH = ITEMS.register("pilgrim_patch",
            () -> new Item(new Item.Properties().stacksTo(1)) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                            List<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
                    tooltip.add(net.minecraft.network.chat.Component.translatable("item.allclear.pilgrim_patch.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    public static final DeferredItem<DeferredSpawnEggItem> NOOR_SPAWN_EGG = ITEMS.register(
            "noor_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.NOOR, 0xEDEBE6, 0x4F7FA8, new Item.Properties()));

    /** What the squad's bolt looks like in flight. Not in any tab. */
    public static final DeferredItem<Item> STEWARD_BOLT = ITEMS.registerSimpleItem("steward_bolt");

    /** Places a survey flyer (docs/survey-flyer-spec.md). The starter one waits on the skiff's deck; more can be built (recipe/survey_flyer.json). */
    public static final DeferredItem<immersive_aircraft.item.AircraftItem> SURVEY_FLYER = ITEMS.register("survey_flyer",
            () -> new immersive_aircraft.item.AircraftItem(new Item.Properties().stacksTo(1),
                    level -> new com.tmac2k.allclear.flyer.SurveyFlyerEntity(ModEntities.SURVEY_FLYER.get(), level)));

    /** Places an M-01 Kestrel (docs/kestrel-plan.md). The starter one waits on the skiff's deck; a wrecked one can be built again (recipe/kestrel.json). */
    public static final DeferredItem<DeferredSpawnEggItem> FORGOTTEN_SPAWN_EGG = ITEMS.register(
            "forgotten_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FORGOTTEN, 0x8F7A5A, 0x5D7590, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> FIRST_SETTLER_SPAWN_EGG = ITEMS.register(
            "first_settler_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FIRST_SETTLER, 0xDDD3BC, 0x93A9BE, new Item.Properties()));

    /** Left in a robbed chest slot by a Forgotten: the calling card that says someone was here. */
    public static final DeferredItem<Item> TORN_CLOTH = ITEMS.register("torn_cloth", () -> new Item(new Item.Properties()) {
        @Override
        public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext ctx, java.util.List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            lines.add(net.minecraft.network.chat.Component.translatable("item.allclear.torn_cloth.desc").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    });

    public static final DeferredItem<immersive_aircraft.item.AircraftItem> KESTREL = ITEMS.register("kestrel",
            () -> new immersive_aircraft.item.AircraftItem(new Item.Properties().stacksTo(1),
                    level -> new com.tmac2k.allclear.flyer.KestrelEntity(ModEntities.KESTREL.get(), level)));

    private ModItems() {}
}

package com.tmac2k.allclear.registry;

import com.tmac2k.allclear.block.FlareBlock;
import com.tmac2k.allclear.block.NoisemakerBlock;
import com.tmac2k.allclear.block.SuitSensorBlock;
import com.tmac2k.allclear.item.CuttingTorchItem;
import com.tmac2k.allclear.item.FlareItem;
import com.tmac2k.allclear.item.MultiToolItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Chapter 1's kit (game plan 1.3 and 1.4): what a stranded survey pilot salvages from the Pilgrim to
 * get through the first nights. Registered into the mod's shared block and item registers.
 */
public final class StoryItems {
    private StoryItems() {}

    /** A Marian hatch: heavy, but it opens by hand. The Restless can't claw through it. */
    public static final BlockSetType HATCH_SET = BlockSetType.register(new BlockSetType("allclear_hatch", true, true, false,
            BlockSetType.PressurePlateSensitivity.MOBS, SoundType.METAL,
            net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE, net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN,
            net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE, net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN,
            net.minecraft.sounds.SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, net.minecraft.sounds.SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
            net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_OFF, net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON));

    public static final DeferredBlock<DoorBlock> HULL_HATCH = ModBlocks.BLOCKS.register("hull_hatch",
            () -> new DoorBlock(HATCH_SET, BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(4F, 8F)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<FlareBlock> FLARE_BLOCK = ModBlocks.BLOCKS.register("flare",
            () -> new FlareBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).noCollission().instabreak()
                    .lightLevel(s -> 15).sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY).randomTicks()));

    public static final DeferredBlock<NoisemakerBlock> NOISEMAKER = ModBlocks.BLOCKS.register("noisemaker",
            () -> new NoisemakerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5F)
                    .sound(SoundType.COPPER).noOcclusion()));

    public static final DeferredBlock<SuitSensorBlock> SUIT_SENSOR = ModBlocks.BLOCKS.register("suit_sensor",
            () -> new SuitSensorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5F)
                    .sound(SoundType.COPPER).noOcclusion().lightLevel(s -> s.getValue(SuitSensorBlock.TRIPPED) ? 7 : 2)));

    public static final DeferredItem<MultiToolItem> MULTITOOL = ModItems.ITEMS.register("marian_multitool",
            () -> new MultiToolItem(Tiers.IRON, new Item.Properties().durability(420)
                    .attributes(net.minecraft.world.item.DiggerItem.createAttributes(Tiers.IRON, 3.0F, -2.6F))));

    public static final DeferredItem<CuttingTorchItem> CUTTING_TORCH = ModItems.ITEMS.register("cutting_torch",
            () -> new CuttingTorchItem(new Item.Properties().durability(64)));

    public static final DeferredItem<FlareItem> FLARE = ModItems.ITEMS.register("flare",
            () -> new FlareItem(new Item.Properties().stacksTo(16)));

    public static final DeferredItem<DoubleHighBlockItem> HULL_HATCH_ITEM = ModItems.ITEMS.register("hull_hatch",
            () -> new DoubleHighBlockItem(HULL_HATCH.get(), new Item.Properties()));

    public static final DeferredItem<BlockItem> NOISEMAKER_ITEM = ModItems.ITEMS.registerSimpleBlockItem(NOISEMAKER);
    public static final DeferredItem<BlockItem> SUIT_SENSOR_ITEM = ModItems.ITEMS.registerSimpleBlockItem(SUIT_SENSOR);

    /** The radio's heart, salvaged from the Pilgrim's consoles: without one, no radio. */
    public static final DeferredItem<Item> SIGNAL_BOARD = ModItems.ITEMS.register("signal_board",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.ThrownFlareEntity>> THROWN_FLARE =
            ModEntities.ENTITY_TYPES.register("thrown_flare", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.tmac2k.allclear.entity.ThrownFlareEntity>of(com.tmac2k.allclear.entity.ThrownFlareEntity::new,
                            net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(6).updateInterval(10)
                    .build(com.tmac2k.allclear.AllClear.id("thrown_flare").toString()));

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.PackleaderEntity>> PACKLEADER =
            ModEntities.ENTITY_TYPES.register("packleader", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.tmac2k.allclear.entity.PackleaderEntity>of(com.tmac2k.allclear.entity.PackleaderEntity::new,
                            net.minecraft.world.entity.MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10)
                    .build(com.tmac2k.allclear.AllClear.id("packleader").toString()));

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.ListenerEntity>> LISTENER =
            ModEntities.ENTITY_TYPES.register("listener", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.tmac2k.allclear.entity.ListenerEntity>of(com.tmac2k.allclear.entity.ListenerEntity::new,
                            net.minecraft.world.entity.MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10)
                    .build(com.tmac2k.allclear.AllClear.id("listener").toString()));

    /** Game plan 10.3: the Seventh, the secret boss under the first grave (a Restless, scaled up by its SCALE attribute). */
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.SeventhEntity>> SEVENTH =
            ModEntities.ENTITY_TYPES.register("seventh", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.tmac2k.allclear.entity.SeventhEntity>of(com.tmac2k.allclear.entity.SeventhEntity::new,
                            net.minecraft.world.entity.MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10)
                    .build(com.tmac2k.allclear.AllClear.id("seventh").toString()));

    // Fun review P1-11: three more kinds of Restless from chapter 3, all on the Restless model.
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.ThrowerEntity>> THROWER =
            ModEntities.ENTITY_TYPES.register("thrower", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.tmac2k.allclear.entity.ThrowerEntity>of(com.tmac2k.allclear.entity.ThrowerEntity::new,
                            net.minecraft.world.entity.MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10)
                    .build(com.tmac2k.allclear.AllClear.id("thrower").toString()));

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.CallerEntity>> CALLER =
            ModEntities.ENTITY_TYPES.register("caller", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.tmac2k.allclear.entity.CallerEntity>of(com.tmac2k.allclear.entity.CallerEntity::new,
                            net.minecraft.world.entity.MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10)
                    .build(com.tmac2k.allclear.AllClear.id("caller").toString()));

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.BurrowerEntity>> BURROWER =
            ModEntities.ENTITY_TYPES.register("burrower", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.tmac2k.allclear.entity.BurrowerEntity>of(com.tmac2k.allclear.entity.BurrowerEntity::new,
                            net.minecraft.world.entity.MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10)
                    .build(com.tmac2k.allclear.AllClear.id("burrower").toString()));

    /** What a Thrower lobs: a clod of dirt or cobble, drawn as the item. */
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.ClodEntity>> CLOD =
            ModEntities.ENTITY_TYPES.register("clod", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.tmac2k.allclear.entity.ClodEntity>of(com.tmac2k.allclear.entity.ClodEntity::new,
                            net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(10)
                    .build(com.tmac2k.allclear.AllClear.id("clod").toString()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> THROWER_SPAWN_EGG = ModItems.ITEMS.register(
            "thrower_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(THROWER, 0x8A6A4A, 0x6BFF3A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> CALLER_SPAWN_EGG = ModItems.ITEMS.register(
            "caller_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(CALLER, 0xC9C4D2, 0x6BFF3A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> BURROWER_SPAWN_EGG = ModItems.ITEMS.register(
            "burrower_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(BURROWER, 0x5A4A38, 0x6BFF3A, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> LISTENER_SPAWN_EGG = ModItems.ITEMS.register(
            "listener_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(LISTENER, 0x6F6A5E, 0xD8E6EE, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> PACKLEADER_SPAWN_EGG = ModItems.ITEMS.register(
            "packleader_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(PACKLEADER, 0x8C7A5E, 0x6BFF3A, new Item.Properties()));

    // ---------------------------------------------------------------- chapter 3: Cradlium and the mining base

    /**
     * Cradlite: Earth's own metal, formed only where life, water and moving continents worked rock for
     * billions of years. Deep in the deepslate, and never where air has touched it. Mars has none,
     * which is why Marian believed the recall. Orange ore spots in the deepslate, in the traditional style.
     */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> CRADLITE_ORE = ModBlocks.BLOCKS.register("cradlite_ore",
            () -> new net.minecraft.world.level.block.DropExperienceBlock(net.minecraft.util.valueproviders.UniformInt.of(3, 7),
                    BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(5F, 6F).requiresCorrectToolForDrops()
                            .sound(SoundType.DEEPSLATE)));

    public static final DeferredBlock<net.minecraft.world.level.block.Block> CRADLIUM_BLOCK = ModBlocks.BLOCKS.register("cradlium_block",
            () -> new net.minecraft.world.level.block.Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
                    .strength(5F, 8F).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 6)));

    public static final DeferredBlock<com.tmac2k.allclear.block.SurveyBeaconBlock> SURVEY_BEACON = ModBlocks.BLOCKS.register("survey_beacon",
            () -> new com.tmac2k.allclear.block.SurveyBeaconBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW)
                    .strength(3F, 6F).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(s -> s.getValue(com.tmac2k.allclear.block.SurveyBeaconBlock.LIT) ? 12 : 4)));

    public static final DeferredItem<BlockItem> CRADLITE_ORE_ITEM = ModItems.ITEMS.registerSimpleBlockItem(CRADLITE_ORE);
    public static final DeferredItem<BlockItem> CRADLIUM_BLOCK_ITEM = ModItems.ITEMS.registerSimpleBlockItem(CRADLIUM_BLOCK);
    public static final DeferredItem<BlockItem> SURVEY_BEACON_ITEM = ModItems.ITEMS.registerSimpleBlockItem(SURVEY_BEACON);
    public static final DeferredItem<Item> RAW_CRADLIUM = ModItems.ITEMS.register("raw_cradlium",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> CRADLIUM_INGOT = ModItems.ITEMS.register("cradlium_ingot",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** The Mk II: the multi-tool reforged with Cradlium. Diamond grade, still silent when used carefully. */
    public static final DeferredItem<MultiToolItem> MULTITOOL_MK2 = ModItems.ITEMS.register("marian_multitool_mk2",
            () -> new MultiToolItem(Tiers.DIAMOND, new Item.Properties().durability(2200).rarity(Rarity.UNCOMMON)
                    .attributes(net.minecraft.world.item.DiggerItem.createAttributes(Tiers.DIAMOND, 4.0F, -2.6F))));

    // ---------------------------------------------------------------- chapter 4: Vigilite

    /** Vigilite: the crystal the Truce edit lays down wherever the Restless have gathered for decades. */
    public static final DeferredItem<Item> VIGILITE_SHARD = ModItems.ITEMS.register("vigilite_shard",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** Holding it, the Restless within 24 blocks glow through walls. */
    public static final DeferredItem<Item> VIGILITE_LENS = ModItems.ITEMS.register("vigilite_lens",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext ctx,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("item.allclear.vigilite_lens.desc")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    public static final DeferredBlock<com.tmac2k.allclear.block.VigiliteHeartBlock> VIGILITE_HEART = ModBlocks.BLOCKS.register("vigilite_heart",
            () -> new com.tmac2k.allclear.block.VigiliteHeartBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN)
                    .strength(2.5F, 6F).sound(SoundType.AMETHYST_CLUSTER).noOcclusion().lightLevel(s -> 10)));
    public static final DeferredItem<BlockItem> VIGILITE_HEART_ITEM = ModItems.ITEMS.registerSimpleBlockItem(VIGILITE_HEART);

    /**
     * Vigilite ore: the Scorch (the Nether) is where the war ended, and where more of the dead gathered
     * than anywhere else on Earth. Decades of them laid Vigilite through the netherrack. Drops shards.
     */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> VIGILITE_ORE = ModBlocks.BLOCKS.register("vigilite_ore",
            () -> new net.minecraft.world.level.block.DropExperienceBlock(net.minecraft.util.valueproviders.UniformInt.of(2, 5),
                    BlockBehaviour.Properties.of().mapColor(MapColor.NETHER).strength(3F, 3F).requiresCorrectToolForDrops()
                            .sound(SoundType.NETHER_ORE)));
    public static final DeferredItem<BlockItem> VIGILITE_ORE_ITEM = ModItems.ITEMS.registerSimpleBlockItem(VIGILITE_ORE);

    // ---------------------------------------------------------------- chapter 5: Keystone and the Accord

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.CustodianEntity>> CUSTODIAN =
            ModEntities.ENTITY_TYPES.register("custodian", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.tmac2k.allclear.entity.CustodianEntity>of(com.tmac2k.allclear.entity.CustodianEntity::new,
                            net.minecraft.world.entity.MobCategory.MONSTER)
                    .sized(1.4F, 2.7F).clientTrackingRange(10)
                    .build(com.tmac2k.allclear.AllClear.id("custodian").toString()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> CUSTODIAN_SPAWN_EGG = ModItems.ITEMS.register(
            "custodian_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(CUSTODIAN, 0x6E7378, 0xD9DCDB, new Item.Properties()));

    /** Concord: Cradlium and Vigilite, Earth's metal and the Restless's crystal, bound by the Accord. */
    public static final DeferredItem<Item> CONCORD_INGOT = ModItems.ITEMS.register("concord_ingot",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    // ---------------------------------------------------------------- chapter 6: our own voice

    public static final DeferredBlock<com.tmac2k.allclear.block.RelayBlock> RELAY = ModBlocks.BLOCKS.register("long_range_relay",
            () -> new com.tmac2k.allclear.block.RelayBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW)
                    .strength(4F, 8F).requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> 9)));
    public static final DeferredItem<BlockItem> RELAY_ITEM = ModItems.ITEMS.registerSimpleBlockItem(RELAY);

    // ---------------------------------------------------------------- chapter 7: Hexium and the alloys

    /** Hexium: STEWARD's self-assembling lattice, the stuff of its hex panels. On Earth, only in what STEWARD built. */
    public static final DeferredItem<Item> HEXIUM_SHARD = ModItems.ITEMS.register("hexium_shard",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    /** D9: something of the crew's, taken off them when they were carried in; turns up in hold chests once one is freed. */
    public static final DeferredItem<Item> CREW_KEEPSAKE = ModItems.ITEMS.register("crew_keepsake",
            () -> new Item(new Item.Properties().stacksTo(16)));

    /**
     * Hexium ore: the debris ring (the End) is STEWARD's wreckage. Its lattice kept assembling after
     * the satellites broke up, and grew into the rock. Drops shards; needs a diamond pick.
     */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> HEXIUM_ORE = ModBlocks.BLOCKS.register("hexium_ore",
            () -> new net.minecraft.world.level.block.DropExperienceBlock(net.minecraft.util.valueproviders.UniformInt.of(4, 8),
                    BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(5F, 9F).requiresCorrectToolForDrops()
                            .sound(SoundType.STONE)));
    public static final DeferredItem<BlockItem> HEXIUM_ORE_ITEM = ModItems.ITEMS.registerSimpleBlockItem(HEXIUM_ORE);
    /** Mandate: Cradlium and Hexium. The tech path's alloy, and the ship's drive. */
    public static final DeferredItem<Item> MANDATE_INGOT = ModItems.ITEMS.register("mandate_ingot",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    /** Vesper: Vigilite and Hexium. Speaks to both the Restless and the Facsimiles. */
    public static final DeferredItem<Item> VESPER_INGOT = ModItems.ITEMS.register("vesper_ingot",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    // ---------------------------------------------------------------- one signature item per alloy

    /** Mandate Blade: STEWARD's lattice turned on its own. Hits Facsimiles hard and leaves them reeling. */
    public static final DeferredItem<net.minecraft.world.item.SwordItem> MANDATE_BLADE = ModItems.ITEMS.register("mandate_blade",
            () -> new net.minecraft.world.item.SwordItem(Tiers.NETHERITE, new Item.Properties().rarity(Rarity.RARE).fireResistant()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(Tiers.NETHERITE, 3, -2.4F))) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext ctx,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("item.allclear.mandate_blade.desc").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    /** Vesper Cloak: Vigilite and Hexium woven into the suit. The Restless can barely smell or see you. */
    public static final DeferredItem<net.minecraft.world.item.ArmorItem> VESPER_CLOAK = ModItems.ITEMS.register("vesper_cloak",
            () -> new net.minecraft.world.item.ArmorItem(net.minecraft.world.item.ArmorMaterials.NETHERITE, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().rarity(Rarity.RARE).fireResistant().durability(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE.getDurability(37))) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext ctx,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("item.allclear.vesper_cloak.desc").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    /** Concord Bell: rung, it speaks the Accord's bond. Every Restless close by forgets the hunt for a while. */
    public static final DeferredItem<Item> CONCORD_BELL = ModItems.ITEMS.register("concord_bell",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).durability(64)) {
                @Override
                public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(
                        net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
                    var stack = player.getItemInHand(hand);
                    if (!level.isClientSide) {
                        int calmed = 0;
                        for (var r : level.getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, player.getBoundingBox().inflate(16))) {
                            if (r instanceof com.tmac2k.allclear.entity.PackleaderEntity) continue;   // the leader doesn't listen
                            if (r instanceof com.tmac2k.allclear.entity.SeventhEntity) continue;   // the Seventh hears it below (the cure)
                            r.breakPack(player.blockPosition(), 600);
                            calmed++;
                        }
                        if (player instanceof net.minecraft.server.level.ServerPlayer sp && com.tmac2k.allclear.story.Seventh.bell(sp)) calmed++;
                        level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BELL_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.4F);
                        player.getCooldowns().addCooldown(this, 2400);
                        if (calmed > 0) stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                    }
                    return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
                }

                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext ctx,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("item.allclear.concord_bell.desc").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    /** Is this player wearing the Vesper Cloak? */
    public static boolean wearingVesper(net.minecraft.world.entity.player.Player p) {
        return p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(VESPER_CLOAK.get());
    }

    // ---------------------------------------------------------------- chapter 9: the Keystone

    /**
     * The Keystone: all three alloys, bound into a genuine Keystone order. STEWARD still obeys the
     * Protocol, so whoever holds one can give it an order. Used inside the facility, it offers the endings.
     */
    public static final DeferredItem<Item> KEYSTONE = ModItems.ITEMS.register("keystone",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)) {
                @Override
                public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(
                        net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
                    // The Sovereign suit carries the order (SuitGates).
                    if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp
                            && com.tmac2k.allclear.story.SuitGates.order(sp))
                        com.tmac2k.allclear.story.Endings.useKeystone(sp);
                    return net.minecraft.world.InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
                }

                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext ctx,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("item.allclear.keystone.desc").withStyle(net.minecraft.ChatFormatting.GRAY));
                }

                @Override
                public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
                    return true;
                }
            });

    /** Loads the class so everything above is registered before the registers fire. */
    public static void init() {}

    /** For the creative tab, in the order a player meets them. */
    public static java.util.List<DeferredItem<? extends Item>> tabItems() {
        return java.util.List.of(MULTITOOL, CUTTING_TORCH, FLARE, HULL_HATCH_ITEM, NOISEMAKER_ITEM, SUIT_SENSOR_ITEM, SIGNAL_BOARD,
                CRADLITE_ORE_ITEM, RAW_CRADLIUM, CRADLIUM_INGOT, CRADLIUM_BLOCK_ITEM, MULTITOOL_MK2, SURVEY_BEACON_ITEM,
                VIGILITE_ORE_ITEM, VIGILITE_SHARD, VIGILITE_LENS, VIGILITE_HEART_ITEM, CONCORD_INGOT, CUSTODIAN_SPAWN_EGG, RELAY_ITEM,
                HEXIUM_ORE_ITEM, HEXIUM_SHARD, MANDATE_INGOT, VESPER_INGOT, KEYSTONE, MANDATE_BLADE, VESPER_CLOAK, CONCORD_BELL);
    }
}

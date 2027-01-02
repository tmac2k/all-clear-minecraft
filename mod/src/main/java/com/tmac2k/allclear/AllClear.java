package com.tmac2k.allclear;

import com.mojang.logging.LogUtils;
import com.tmac2k.allclear.entity.BlankEntity;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEffects;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/** All Clear Core: story mobs and systems for the All Clear modpack. */
@Mod(AllClear.MODID)
public class AllClear {
    public static final String MODID = "allclear";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** Everything the mod adds, in one creative tab. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("all_clear",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.allclear"))
                    .icon(() -> ModItems.SCENT_MASK.get().getDefaultInstance())
                    .displayItems((params, out) -> {
                        out.accept(ModItems.SCENT_MASK.get());
                        out.accept(ModItems.DOMEGLASS_VISOR.get());
                        out.accept(ModItems.CREW_POD.get());
                        ModItems.BLOCK_ITEMS.forEach(b -> out.accept(b.get()));
                        ModItems.CREW_PATCHES.forEach(p -> out.accept(p.get()));
                        out.accept(ModItems.RESTLESS_SPAWN_EGG.get());
                        out.accept(ModItems.FACSIMILE_SPAWN_EGG.get());
                        out.accept(ModItems.CREW_SPAWN_EGG.get());
                        out.accept(ModItems.BLANK_SPAWN_EGG.get());
                        out.accept(ModItems.PORT_TRANSPONDER.get());
                        out.accept(ModItems.PILGRIM_PATCH.get());
                        out.accept(ModItems.NOOR_SPAWN_EGG.get());
                        out.accept(ModItems.SURVEY_FLYER.get());
                        out.accept(ModItems.KESTREL.get());
                        out.accept(ModItems.TORN_CLOTH.get());
                        out.accept(ModItems.FORGOTTEN_SPAWN_EGG.get());
                        out.accept(ModItems.FIRST_SETTLER_SPAWN_EGG.get());
                        com.tmac2k.allclear.registry.StoryItems.tabItems().forEach(i -> out.accept(i.get()));
                        com.tmac2k.allclear.registry.SurveySuit.pieces().forEach(i -> out.accept(i.get()));
                        com.tmac2k.allclear.registry.OreGear.tabItems().forEach(i -> out.accept(i.get()));
                        com.tmac2k.allclear.registry.KeystoneParts.all().forEach(i -> out.accept(i.get()));
                        com.tmac2k.allclear.registry.RelayParts.all().forEach(i -> out.accept(i.get()));
                        com.tmac2k.allclear.registry.Renewables.tabItems().forEach(i -> out.accept(i.get()));
                        out.accept(com.tmac2k.allclear.registry.StoryItems.CREW_KEEPSAKE.get());   // D9
                        out.accept(com.tmac2k.allclear.registry.StoryItems.PACKLEADER_SPAWN_EGG.get());
                        out.accept(com.tmac2k.allclear.registry.StoryItems.LISTENER_SPAWN_EGG.get());
                        out.accept(com.tmac2k.allclear.registry.StoryItems.THROWER_SPAWN_EGG.get());
                        out.accept(com.tmac2k.allclear.registry.StoryItems.CALLER_SPAWN_EGG.get());
                        out.accept(com.tmac2k.allclear.registry.StoryItems.BURROWER_SPAWN_EGG.get());
                    })
                    .build());

    public AllClear(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, com.tmac2k.allclear.forgotten.ForgottenConfig.SPEC);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, com.tmac2k.allclear.story.BlackBoxConfig.SPEC, "allclear-blackbox.toml");   // E S1
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, com.tmac2k.allclear.story.MissionConfig.SPEC, "allclear-mission.toml");   // E S2
        com.tmac2k.allclear.registry.StoryItems.init();   // chapter 1's kit, into the shared registers below
        com.tmac2k.allclear.registry.OreGear.register(modBus);   // the three ore gear sets, into the shared item register
        com.tmac2k.allclear.registry.KeystoneParts.init();   // the seven parts of the Keystone
        com.tmac2k.allclear.registry.RelayParts.init();   // D2: the relay in three parts
        com.tmac2k.allclear.registry.Renewables.init();   // Create diamond/netherite, MA story-ore crops
        com.tmac2k.allclear.registry.SurveySuit.register(modBus);   // the thin survey suit the player wakes up in
        ModEntities.ENTITY_TYPES.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        com.tmac2k.allclear.registry.ModComponents.COMPONENTS.register(modBus);   // D6: STEWARD's mark
        com.tmac2k.allclear.recipe.ProvenanceShapedRecipe.SERIALIZERS.register(modBus);
        com.tmac2k.allclear.registry.ModBlockEntities.register(modBus);   // B4: the flood strip
        ModItems.ITEMS.register(modBus);
        ModEffects.EFFECTS.register(modBus);
        com.tmac2k.allclear.registry.ModSounds.SOUNDS.register(modBus);
        com.tmac2k.allclear.worldgen.ModWorldgen.register(modBus);
        TABS.register(modBus);

        modBus.addListener(AllClear::onEntityAttributes);
        modBus.addListener(AllClear::onSpawnPlacements);
        modBus.addListener(AllClear::onCreativeTabs);
        modBus.addListener(com.tmac2k.allclear.network.Act0Network::register);
        modBus.addListener(com.tmac2k.allclear.network.StoryNetwork::register);
        com.tmac2k.allclear.story.HoldLoot.register(modBus);
        GameEvents.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.skiff.SkiffPilot.register(NeoForge.EVENT_BUS);   // the survey skiff, flown from its typewriter
        com.tmac2k.allclear.skiff.SkiffIntegrity.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.world.PilgrimEvents.register(NeoForge.EVENT_BUS);   // the Pilgrim refit: Lattice Keels handed to the wreck's console
        com.tmac2k.allclear.worldgen.GenTimings.register(NeoForge.EVENT_BUS);   // /allclear timings: chunk generation rate   // the parked skiff put right once its ground has generated
        com.tmac2k.allclear.worldgen.Drawers.register(NeoForge.EVENT_BUS);   // drawers our stations stood the wrong way, which could not be seen
        com.tmac2k.allclear.world.Fixtures.register(NeoForge.EVENT_BUS);   // no wrench takes what our sites keep
        com.tmac2k.allclear.port.Port.register(NeoForge.EVENT_BUS);   // Lifeboat Field, the Mars port
        com.tmac2k.allclear.sky.Ship.register(NeoForge.EVENT_BUS);   // the Porchlight, above the clouds
        com.tmac2k.allclear.story.Horizon.register(NeoForge.EVENT_BUS);   // HORIZON-01, the ear
        com.tmac2k.allclear.sky.Canopy.init(modBus, NeoForge.EVENT_BUS);   // CANOPY, STEWARD's ring, higher still
        com.tmac2k.allclear.world.Waypoints.register(NeoForge.EVENT_BUS);   // toppled pylons on the way to the facility
        com.tmac2k.allclear.world.Net.register(modBus, NeoForge.EVENT_BUS);   // the net: five ground stations and the amber map
        com.tmac2k.allclear.story.Seventh.register(NeoForge.EVENT_BUS);   // the first grave, and the Seventh under it
        com.tmac2k.allclear.story.WayFinder.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.cradle.CradleSite.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.cradle.CradleDrive.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.cradle.CradleSound.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.cradle.CradleControls.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.cradle.CradlePlant.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.story.CradleStory.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.story.CradleDefence.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.cradle.CradleLab.register(NeoForge.EVENT_BUS);
        com.tmac2k.allclear.story.Guidance.register(NeoForge.EVENT_BUS);   // visor guidance: the objective card and marker
        com.tmac2k.allclear.story.UplinkTuning.register(NeoForge.EVENT_BUS);   // the Uplink tunes once the Quantum Computer and Assembler Matrix are built
        com.tmac2k.allclear.forgotten.ForgottenSpawner.register(NeoForge.EVENT_BUS);   // the Forgotten: when and where they show up; dogs bark at them
        com.tmac2k.allclear.forgotten.AircraftFuel.register(NeoForge.EVENT_BUS);   // aircraft owners, and the take-the-fuel-out reminder
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.RESTLESS.get(), RestlessEntity.createAttributes().build());
        event.put(ModEntities.FACSIMILE.get(), FacsimileEntity.createAttributes().build());
        event.put(ModEntities.CREW.get(), CrewEntity.createAttributes().build());
        event.put(ModEntities.FORGOTTEN.get(), com.tmac2k.allclear.entity.ForgottenEntity.createAttributes().build());
        event.put(ModEntities.FIRST_SETTLER.get(), com.tmac2k.allclear.entity.FirstSettlerEntity.createAttributes().build());
        event.put(ModEntities.BLANK.get(), BlankEntity.createAttributes().build());
        event.put(ModEntities.NOOR.get(), com.tmac2k.allclear.entity.NoorEntity.createAttributes().build());
        event.put(ModEntities.ADAM.get(), com.tmac2k.allclear.entity.AdamEntity.createAttributes().build());
        event.put(com.tmac2k.allclear.registry.StoryItems.PACKLEADER.get(), com.tmac2k.allclear.entity.PackleaderEntity.createLeaderAttributes().build());
        event.put(com.tmac2k.allclear.registry.StoryItems.LISTENER.get(), com.tmac2k.allclear.entity.ListenerEntity.createListenerAttributes().build());
        event.put(com.tmac2k.allclear.registry.StoryItems.THROWER.get(), com.tmac2k.allclear.entity.ThrowerEntity.createThrowerAttributes().build());
        event.put(com.tmac2k.allclear.registry.StoryItems.CALLER.get(), com.tmac2k.allclear.entity.CallerEntity.createCallerAttributes().build());
        event.put(com.tmac2k.allclear.registry.StoryItems.BURROWER.get(), com.tmac2k.allclear.entity.BurrowerEntity.createBurrowerAttributes().build());
        event.put(com.tmac2k.allclear.registry.StoryItems.SEVENTH.get(), com.tmac2k.allclear.entity.SeventhEntity.createSeventhAttributes().build());
        event.put(com.tmac2k.allclear.registry.StoryItems.CUSTODIAN.get(), com.tmac2k.allclear.entity.CustodianEntity.createCustodianAttributes().build());
    }

    private static void onSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        // The Restless spawn in the dark like any monster. Biome spawns come from
        // data/allclear/neoforge/biome_modifier/restless_spawns.json. RestlessEntity.checkSpawnRules
        // adds the rest: never near a lit base, pack size by act (R3).
        event.register(ModEntities.RESTLESS.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private static void onCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ModItems.RESTLESS_SPAWN_EGG);
            event.accept(ModItems.FACSIMILE_SPAWN_EGG);
            event.accept(ModItems.CREW_SPAWN_EGG);
            event.accept(ModItems.BLANK_SPAWN_EGG);
            event.accept(ModItems.FORGOTTEN_SPAWN_EGG);
            event.accept(ModItems.FIRST_SETTLER_SPAWN_EGG);
        }
    }
}

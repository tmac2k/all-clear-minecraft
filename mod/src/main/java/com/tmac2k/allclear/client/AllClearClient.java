package com.tmac2k.allclear.client;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.client.renderer.BlankRenderer;
import com.tmac2k.allclear.client.renderer.CrewRenderer;
import com.tmac2k.allclear.client.renderer.FacsimileRenderer;
import com.tmac2k.allclear.client.renderer.RestlessRenderer;
import com.tmac2k.allclear.registry.ModEntities;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only setup. Never loaded on a dedicated server. */
@Mod(value = AllClear.MODID, dist = Dist.CLIENT)
public class AllClearClient {
    public AllClearClient(IEventBus modBus, ModContainer container) {
        modBus.addListener(AllClearClient::onRegisterRenderers);
        com.tmac2k.allclear.loading.LoadingBridge.register(modBus);   // FancyMenu loading-screen placeholders
        // Game plan 4.5: Shells, Bloom and Observers (re-cast skeleton, stray, creeper, enderman looks).
        modBus.addListener(com.tmac2k.allclear.client.renderer.RecastRenderers::registerLayers);
        modBus.addListener(com.tmac2k.allclear.client.renderer.CustodianRenderer::registerLayers);
        modBus.addListener(com.tmac2k.allclear.client.renderer.RecastRenderers::registerRenderers);
        com.tmac2k.allclear.client.armor.SuitArmorModels.register(modBus);   // 3D suit-upgrade armour
        ShotDirector.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        SkiffKeys.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // sneak lets go of a typewriter
        // Thruster loops as plain sounds: Create Propulsion streams them, and a ship of firing thrusters ran
        // Minecraft out of its 8 streams (music and ambience share them), so most played nothing.
        modBus.addListener((net.neoforged.neoforge.event.AddPackFindersEvent e) -> e.addPackFinders(AllClear.id("resourcepacks/thruster_sounds"),
                net.minecraft.server.packs.PackType.CLIENT_RESOURCES, net.minecraft.network.chat.Component.literal("All Clear: thruster sounds"),
                net.minecraft.server.packs.repository.PackSource.BUILT_IN, true, net.minecraft.server.packs.repository.Pack.Position.TOP));
        // Act 0 opening cinematic: viewer settings, start/handoff glue and the title-screen replay button.
        container.registerConfig(ModConfig.Type.CLIENT, com.tmac2k.allclear.client.cinematic.CinematicSettings.SPEC);
        com.tmac2k.allclear.client.cinematic.ClientCinematics.register(modBus, net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        StoryClient.register(modBus, net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        container.registerConfig(ModConfig.Type.CLIENT, StorySettings.SPEC, "allclear-story-client.toml");
        StoryHud.register(modBus, net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        MissionScreen.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // E S2: All Clear options on Create World
        SoundRing.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // E S5: the visor sound ring
        ChoiceScreen.register();
        MissionCardScreen.register();   // E S4: the mission card
        GraphicsPicker.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // E S7 part 2
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class, net.neoforged.neoforge.client.gui.ConfigurationScreen::new);   // E S9
        PerimeterBeamRenderer.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // the perimeter lasers
        BreakerOutline.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // the orange frame round a breaker to click
        SkyLights.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // the Porchlight's amber light
        NetMapScreen.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // the net map, and the restored masts' lights
        CanopySky.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // CANOPY's ring of light, and thin air
        MusicDirector.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // the score (docs/music-design.md)
        FirstRunDefaults.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // shaders and subtitles on, once
        com.tmac2k.allclear.client.menu.MenuArt.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);   // menu artwork
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.RESTLESS.get(), RestlessRenderer::new);
        event.registerEntityRenderer(ModEntities.FACSIMILE.get(), FacsimileRenderer::new);
        event.registerEntityRenderer(ModEntities.CREW.get(), CrewRenderer::new);
        event.registerEntityRenderer(ModEntities.BLANK.get(), BlankRenderer::new);
        event.registerEntityRenderer(ModEntities.FORGOTTEN.get(), com.tmac2k.allclear.client.renderer.ForgottenRenderer::new);
        event.registerEntityRenderer(ModEntities.FIRST_SETTLER.get(), com.tmac2k.allclear.client.renderer.FirstSettlerRenderer::new);
        event.registerEntityRenderer(ModEntities.NOOR.get(), com.tmac2k.allclear.client.renderer.NoorRenderer::new);
        event.registerEntityRenderer(ModEntities.STEWARD_CORE.get(), com.tmac2k.allclear.client.renderer.StewardCoreRenderer::new);
        event.registerEntityRenderer(ModEntities.ADAM.get(), com.tmac2k.allclear.client.renderer.AdamRenderer::new);
        event.registerEntityRenderer(ModEntities.STEWARD_BOLT.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.6F, true));
        event.registerEntityRenderer(ModEntities.SURVEY_FLYER.get(), com.tmac2k.allclear.flyer.SurveyFlyerRenderer::new);
        event.registerEntityRenderer(ModEntities.KESTREL.get(), com.tmac2k.allclear.flyer.KestrelRenderer::new);
        // The Packleader is a Restless (scaled up by its SCALE attribute), drawn by the same renderer.
        @SuppressWarnings({"unchecked", "rawtypes"})
        net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.RestlessEntity> leader =
                (net.minecraft.world.entity.EntityType) com.tmac2k.allclear.registry.StoryItems.PACKLEADER.get();
        event.registerEntityRenderer(leader, RestlessRenderer::new);
        @SuppressWarnings({"unchecked", "rawtypes"})
        net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.RestlessEntity> listener =
                (net.minecraft.world.entity.EntityType) com.tmac2k.allclear.registry.StoryItems.LISTENER.get();
        event.registerEntityRenderer(listener, RestlessRenderer::new);
        @SuppressWarnings({"unchecked", "rawtypes"})
        net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.RestlessEntity> seventh =
                (net.minecraft.world.entity.EntityType) com.tmac2k.allclear.registry.StoryItems.SEVENTH.get();
        event.registerEntityRenderer(seventh, RestlessRenderer::new);   // the Seventh: a Restless the size of a doorway
        // Fun review P1-11: Thrower, Caller and Burrower are Restless too, told apart by tint and scale.
        for (var kind : java.util.List.of(com.tmac2k.allclear.registry.StoryItems.THROWER, com.tmac2k.allclear.registry.StoryItems.CALLER,
                com.tmac2k.allclear.registry.StoryItems.BURROWER)) {
            @SuppressWarnings({"unchecked", "rawtypes"})
            net.minecraft.world.entity.EntityType<com.tmac2k.allclear.entity.RestlessEntity> type =
                    (net.minecraft.world.entity.EntityType) kind.get();
            event.registerEntityRenderer(type, RestlessRenderer::new);
        }
        event.registerEntityRenderer(com.tmac2k.allclear.registry.StoryItems.CLOD.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.75F, false));
        event.registerEntityRenderer(com.tmac2k.allclear.registry.StoryItems.THROWN_FLARE.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.0F, true));
        // The Custodian is a pre-war automaton on the iron golem's frame, with its own model and skin.
        @SuppressWarnings({"unchecked", "rawtypes"})
        net.minecraft.world.entity.EntityType<net.minecraft.world.entity.animal.IronGolem> custodian =
                (net.minecraft.world.entity.EntityType) com.tmac2k.allclear.registry.StoryItems.CUSTODIAN.get();
        event.registerEntityRenderer(custodian, com.tmac2k.allclear.client.renderer.CustodianRenderer::new);
    }
}

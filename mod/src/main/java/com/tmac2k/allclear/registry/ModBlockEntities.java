package com.tmac2k.allclear.registry;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.FloodStripBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Block entities (the first of them: B4's flood strip). */
public final class ModBlockEntities {
    private ModBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AllClear.MODID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FloodStripBlockEntity>> FLOOD_STRIP = TYPES.register("flood_strip",
            () -> BlockEntityType.Builder.of(FloodStripBlockEntity::new, ModBlocks.FLOOD_STRIP.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.tmac2k.allclear.block.RelayServicePortBlockEntity>> RELAY_SERVICE_PORT = TYPES.register("relay_service_port",
            () -> BlockEntityType.Builder.of(com.tmac2k.allclear.block.RelayServicePortBlockEntity::new, ModBlocks.RELAY_SERVICE_PORT.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.tmac2k.allclear.block.LabCaseBlock.Case>> LAB_CASE = TYPES.register("lab_case",
            () -> BlockEntityType.Builder.of(com.tmac2k.allclear.block.LabCaseBlock.Case::new, ModBlocks.LAB_CASE.get()).build(null));

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        modBus.addListener(ModBlockEntities::onCapabilities);
    }

    private static void onCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FLOOD_STRIP.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, RELAY_SERVICE_PORT.get(), (be, side) -> be.energy());   // B8
    }
}

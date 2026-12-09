package com.tmac2k.allclear.registry;

import com.mojang.serialization.Codec;
import com.tmac2k.allclear.AllClear;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Data components of our own. */
public final class ModComponents {
    private ModComponents() {}

    public static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, AllClear.MODID);

    /**
     * D6: how many of STEWARD's parts went into this (a bribe, or anything crafted from one). Its own component, not
     * custom_data: the Keystone recipe matches the Uplink on custom_data, and a second key there would break it.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STEWARD_MADE = COMPONENTS.register("steward_made",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
}

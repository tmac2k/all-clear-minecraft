package com.tmac2k.allclear.compat;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.forgotten.AircraftFuel;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade: looking at an aircraft says whether there's fuel in its boiler, which is what a Forgotten needs to fly it
 * off ({@link AircraftFuel}). The boiler is server-side, so the server sends the answer. Only loaded with Jade.
 */
@WailaPlugin
public class JadeAircraftFuel implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(Provider.INSTANCE, VehicleEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(Provider.INSTANCE, VehicleEntity.class);
    }

    enum Provider implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
        INSTANCE;

        private static final ResourceLocation UID = AllClear.id("aircraft_fuel");
        private static final String KEY = "AllClearFuelled";

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            data.putBoolean(KEY, AircraftFuel.hasFuel(accessor.getEntity()));
        }

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(KEY)) return;
            boolean fuelled = data.getBoolean(KEY);
            tooltip.add(Component.translatable(fuelled ? "jade.allclear.aircraft_fuelled" : "jade.allclear.aircraft_empty")
                    .withStyle(fuelled ? ChatFormatting.GOLD : ChatFormatting.GREEN));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}

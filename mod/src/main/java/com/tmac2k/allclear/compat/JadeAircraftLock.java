package com.tmac2k.allclear.compat;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.forgotten.AircraftKeys;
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
 * Jade (review 0156): looking at an aircraft says whether it's locked with a key ({@link AircraftKeys}). The lock
 * lives in the aircraft's server-side data, so the server sends it along. Only loaded when Jade is installed.
 */
@WailaPlugin
public class JadeAircraftLock implements IWailaPlugin {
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

        private static final ResourceLocation UID = AllClear.id("aircraft_lock");
        private static final String KEY = "AllClearLocked";

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            data.putBoolean(KEY, AircraftKeys.isLocked(accessor.getEntity()));
        }

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(KEY)) return;
            boolean locked = data.getBoolean(KEY);
            tooltip.add(Component.translatable(locked ? "jade.allclear.aircraft_locked" : "jade.allclear.aircraft_unlocked")
                    .withStyle(locked ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}

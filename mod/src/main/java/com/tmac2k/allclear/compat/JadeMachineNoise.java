package com.tmac2k.allclear.compat;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.MachineNoise;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** B4: looking at a machine says how loud it is to the Restless: loud, quiet or muffled. Never a number. Only with Jade. */
@WailaPlugin
public class JadeMachineNoise implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Provider.INSTANCE, BlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Provider.INSTANCE, Block.class);
    }

    enum Provider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final ResourceLocation UID = AllClear.id("machine_noise");
        private static final String KEY = "AllClearNoise";

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() == null) return;
            String label = MachineNoise.label(accessor.getLevel(), accessor.getBlockEntity());
            if (label != null) data.putString(KEY, label);
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(KEY)) return;
            String label = data.getString(KEY);
            tooltip.add(Component.translatable("jade.allclear.noise." + label)
                    .withStyle(label.equals("loud") ? ChatFormatting.RED : label.equals("muffled") ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}

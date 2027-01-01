package com.tmac2k.allclear.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A supply case that opens: nine places. It looks like the Pilgrim's, which are only to look at. */
public class LabCaseBlock extends MarianFixtureBlock implements EntityBlock {
    public LabCaseBlock(Properties properties) { super(properties, Block.box(0, 0, 3, 16, 8, 13)); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Case(pos, state); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Case c) player.openMenu(c);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        Containers.dropContentsOnDestroy(state, now, level, pos);
        super.onRemove(state, level, pos, now, moved);
    }

    public static class Case extends BaseContainerBlockEntity {
        private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);

        public Case(BlockPos pos, BlockState state) { super(com.tmac2k.allclear.registry.ModBlockEntities.LAB_CASE.get(), pos, state); }

        @Override
        protected Component getDefaultName() { return Component.translatable("block.allclear.lab_case"); }

        @Override
        protected NonNullList<ItemStack> getItems() { return items; }

        @Override
        protected void setItems(NonNullList<ItemStack> now) { items = now; }

        @Nullable
        @Override
        protected AbstractContainerMenu createMenu(int id, Inventory bag) { return new DispenserMenu(id, bag, this); }

        @Override
        public int getContainerSize() { return 9; }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            items = NonNullList.withSize(9, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag, items, registries);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            ContainerHelper.saveAllItems(tag, items, registries);
        }
    }
}

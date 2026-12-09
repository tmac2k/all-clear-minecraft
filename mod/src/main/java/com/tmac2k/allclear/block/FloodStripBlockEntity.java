package com.tmac2k.allclear.block;

import com.tmac2k.allclear.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;

/** B4: the flood strip's battery: 20,000 FE, 200 FE a tick while lit (lit only at night, while it has the power). */
public class FloodStripBlockEntity extends BlockEntity {
    public static final int CAPACITY = 20_000, DRAW = 200, INTAKE = 1_000;

    private final EnergyStorage energy = new EnergyStorage(CAPACITY, INTAKE, 0) {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int got = super.receiveEnergy(toReceive, simulate);
            if (got > 0 && !simulate) setChanged();
            return got;
        }
    };

    public FloodStripBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLOOD_STRIP.get(), pos, state);
    }

    public EnergyStorage energy() {
        return energy;
    }

    /** Takes {@code amount} straight from the battery (the strip's own draw). */
    void drain(int amount) {
        int stored = energy.getEnergyStored();
        energy.deserializeNBT(null, net.minecraft.nbt.IntTag.valueOf(Math.max(0, stored - amount)));
        setChanged();
    }

    public static boolean night(Level level) {
        long t = level.getDayTime() % 24000L;
        return t >= 12500 && t < 23500;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FloodStripBlockEntity be) {
        boolean lit = night(level) && be.energy.getEnergyStored() >= DRAW;
        if (lit) be.drain(DRAW);
        if (state.getValue(FloodStripBlock.LIT) != lit) level.setBlock(pos, state.setValue(FloodStripBlock.LIT, lit), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Energy", energy.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Energy")) energy.deserializeNBT(registries, tag.get("Energy"));
    }
}

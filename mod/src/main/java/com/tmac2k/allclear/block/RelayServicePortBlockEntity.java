package com.tmac2k.allclear.block;

import com.tmac2k.allclear.registry.ModBlockEntities;
import com.tmac2k.allclear.story.EngineerCut;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * B8: the port's state. A 200,000 FE buffer taking up to 10,000 FE/t (none while a technician's repair holds it), the
 * relay it serves, the progress in FE (saved, so an unloaded chunk only pauses it), and the feed's clocks.
 */
public class RelayServicePortBlockEntity extends BlockEntity {
    public static final int BUFFER = 200_000, INTAKE = 10_000;

    public int relay = -1;
    public boolean armed;
    public UUID armer;
    public long progress;
    public long refuseUntil;
    public int ticks, escorts;
    /** FE used over each of the last five seconds, for the 1,000 FE/t floor. */
    public final List<Long> perSecond = new ArrayList<>();
    public long thisSecond;
    public boolean jamCache;
    public final java.util.Map<UUID, Integer> repairing = new java.util.HashMap<>();
    public ServerBossEvent bar;

    private final EnergyStorage energy = new EnergyStorage(BUFFER, INTAKE, 0) {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            if (!armed || (level != null && level.getGameTime() < refuseUntil)) return 0;
            int got = super.receiveEnergy(toReceive, simulate);
            if (got > 0 && !simulate) setChanged();
            return got;
        }
    };

    public RelayServicePortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RELAY_SERVICE_PORT.get(), pos, state);
    }

    public EnergyStorage energy() {
        return energy;
    }

    /** Takes up to {@code max} FE from the buffer; returns what it took. */
    public int draw(int max) {
        int stored = energy.getEnergyStored(), take = Math.min(stored, max);
        if (take > 0) {
            energy.deserializeNBT(null, net.minecraft.nbt.IntTag.valueOf(stored - take));
            setChanged();
        }
        return take;
    }

    /** Tests and the direct route: puts FE straight in, as a cable would. */
    public int feed(int fe) {
        return energy.receiveEnergy(fe, false);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RelayServicePortBlockEntity be) {
        if (be.armed && level instanceof net.minecraft.server.level.ServerLevel sl) EngineerCut.tick(sl, be);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (bar != null) bar.removeAllPlayers();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (bar != null) bar.removeAllPlayers();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Energy", energy.serializeNBT(registries));
        tag.putInt("Relay", relay);
        tag.putBoolean("Armed", armed);
        if (armer != null) tag.putUUID("Armer", armer);
        tag.putLong("Progress", progress);
        tag.putInt("Escorts", escorts);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Energy")) energy.deserializeNBT(registries, tag.get("Energy"));
        relay = tag.contains("Relay") ? tag.getInt("Relay") : -1;
        armed = tag.getBoolean("Armed");
        armer = tag.hasUUID("Armer") ? tag.getUUID("Armer") : null;
        progress = tag.getLong("Progress");
        escorts = tag.getInt("Escorts");
    }
}

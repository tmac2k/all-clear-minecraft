package com.tmac2k.allclear.sky;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** The chapter that happens aboard CANOPY. Stage 1: the station only stands; the story hangs here. */
public final class CanopyStory {
    private CanopyStory() {}

    static final String[] STEPS = {};

    static void init(net.neoforged.bus.api.IEventBus bus) {}

    static void reset() {}

    static void near(ServerLevel level, ServerPlayer p, Canopy.Data d, int[] local, long tick) {}

    static void tick(ServerLevel level, Canopy.Data d, long tick) {}

    static void throughTheLock(ServerLevel level, Canopy.Data d) {}

    static void coreCut(ServerLevel level, Canopy.Data d, BlockPos pos) {}

    static void onLogin(ServerPlayer p) {}

    static boolean dev(ServerPlayer p, String step) {
        return false;
    }
}

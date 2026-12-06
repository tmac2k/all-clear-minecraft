package com.tmac2k.allclear.entity;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/**
 * Boss bars that don't spoil the surprise: a player sees the bar only once they've actually seen the
 * boss (line of sight within 32 blocks) or it's fighting them, and loses it when they get well away.
 * Tracking range alone would announce a boss through walls the moment it spawned.
 */
public final class BossBars {
    private BossBars() {}

    static final double SEE = 32, FORGET = 56;

    public static void update(Mob boss, ServerBossEvent bar, boolean show) {
        if (!(boss.level() instanceof ServerLevel level)) return;
        if (!show) { bar.removeAllPlayers(); return; }
        for (ServerPlayer p : level.players()) {
            double d = p.distanceToSqr(boss);
            boolean on = bar.getPlayers().contains(p);
            if (!on && d < SEE * SEE && (boss.getTarget() == p || p.hasLineOfSight(boss))) bar.addPlayer(p);
            else if (on && d > FORGET * FORGET) bar.removePlayer(p);
        }
    }
}

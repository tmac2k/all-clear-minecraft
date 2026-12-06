package com.tmac2k.allclear.entity.ai;

import com.tmac2k.allclear.registry.ModEffects;
import net.minecraft.world.entity.player.Player;

/**
 * How far a Restless can smell a player (R2). Smell needs no line of sight: it goes round corners
 * and through walls, which is why it is short. The scent mask (mud or crushed plants smeared on
 * the suit) shrinks it to almost nothing for a few minutes. Hunt nights double it (R4).
 */
public final class Scent {
    /** Normal scent range in blocks. */
    public static final double RANGE = 6.0;
    /** Scent range while masked: they only notice you if they bump into you. */
    public static final double MASKED_RANGE = 1.5;
    /** Hunt nights multiply both ranges by this. */
    public static final double HUNT_MULTIPLIER = 2.0;

    private Scent() {}

    public static double rangeFor(Player player, boolean huntNight) {
        double range = player.hasEffect(ModEffects.MASKED) ? MASKED_RANGE : RANGE;
        if (com.tmac2k.allclear.registry.StoryItems.wearingVesper(player)) range *= 0.5;
        return huntNight ? range * HUNT_MULTIPLIER : range;
    }

    public static boolean isMasked(Player player) {
        return player.hasEffect(ModEffects.MASKED);
    }
}

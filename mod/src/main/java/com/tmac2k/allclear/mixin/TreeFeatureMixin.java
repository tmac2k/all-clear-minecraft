package com.tmac2k.allclear.mixin;

import com.tmac2k.allclear.worldgen.Layouts;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No tree grows over or against the skiff's deck (owner, Dec 9). The deck clears the trees in its own chunks as it
 * builds, but a neighbouring chunk decorated afterwards could still hang a crown over the skiff, the survey flyer or
 * the Kestrel. A tree whose trunk stands within {@link #REACH} blocks of the deck's edge isn't placed at all, so
 * nothing is left cut in half.
 */
@Mixin(TreeFeature.class)
public abstract class TreeFeatureMixin {
    /** The deck's tree-cut band plus the widest crown a tree spreads from its trunk. */
    private static final int REACH = com.tmac2k.allclear.worldgen.design.ScoutLander.CLEAR + 7;

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void allclear$keepOffDeck(FeaturePlaceContext<TreeConfiguration> ctx, CallbackInfoReturnable<Boolean> cir) {
        var level = ctx.level();
        if (level.getLevel().dimension() != Level.OVERWORLD) return;
        if (Layouts.overDeck(level.getSeed(), ctx.origin().getX(), ctx.origin().getZ(), REACH)) cir.setReturnValue(false);
    }
}

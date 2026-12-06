package com.tmac2k.allclear.mixin;

import com.tmac2k.allclear.story.Monolith;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * STEWARD's vault holds still while the tower stands: no bucket, dispenser, piston or machine changes a block in it
 * (the player's own breaking and placing are refused, with a reason, by events in {@link Monolith}).
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true)
    private void allclear$vaultHeld(BlockPos pos, BlockState state, int flags, int recursionLeft, CallbackInfoReturnable<Boolean> cir) {
        Level self = (Level) (Object) this;
        if (!self.isClientSide() && Monolith.refuses(self, pos, state)) cir.setReturnValue(false);
    }
}

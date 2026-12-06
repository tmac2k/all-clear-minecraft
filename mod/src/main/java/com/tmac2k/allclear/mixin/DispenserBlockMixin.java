package com.tmac2k.allclear.mixin;

import com.tmac2k.allclear.port.PortProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A dispenser at the edge of Lifeboat Field never fires into it. */
@Mixin(DispenserBlock.class)
public abstract class DispenserBlockMixin {
    @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
    private void allclear$notIntoThePort(ServerLevel level, BlockState state, BlockPos pos, CallbackInfo ci) {
        if (PortProtection.blocksDispense(level, pos.relative(state.getValue(DispenserBlock.FACING)))) ci.cancel();
    }
}

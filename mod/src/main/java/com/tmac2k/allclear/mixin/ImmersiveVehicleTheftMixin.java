package com.tmac2k.allclear.mixin;

import com.tmac2k.allclear.forgotten.AircraftKeys;
import com.tmac2k.allclear.forgotten.Theft;
import immersive_aircraft.entity.VehicleEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every Immersive Aircraft craft: a stolen one flies the Forgotten's scripted route ({@link Theft#flight}) in
 * place of IA's own velocity, and a locked one ({@link AircraftKeys}) takes no passenger without its key.
 */
@Mixin(value = VehicleEntity.class, remap = false)
public abstract class ImmersiveVehicleTheftMixin {
    @ModifyArg(method = "tick", at = @At(value = "INVOKE",
            target = "Limmersive_aircraft/entity/VehicleEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"),
            index = 1, require = 0)
    private Vec3 allclear$theftFlight(Vec3 movement) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide) return movement;
        Vec3 scripted = Theft.flight(self);
        if (scripted == null) return movement;
        self.setDeltaMovement(scripted);
        return scripted;
    }

    @Inject(method = "canAddPassenger", at = @At("HEAD"), cancellable = true, require = 0)
    private void allclear$keyLock(Entity passenger, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!AircraftKeys.mayBoard(self, passenger)) cir.setReturnValue(false);
        else if (passenger instanceof com.tmac2k.allclear.entity.ForgottenEntity f) {
            // IA keeps the pilot seat for players; a thief takes it only when it means to, and the aircraft is empty.
            cir.setReturnValue(f.boarding() && self.getPassengers().isEmpty());
        }
    }

    /** A stolen aircraft, or one gliding down after its thief bailed out, isn't wrecked by trees or a hard landing. */
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void allclear$theftSafe(net.minecraft.world.damagesource.DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (source.getEntity() instanceof net.minecraft.world.entity.player.Player) return;
        if (self.getFirstPassenger() instanceof com.tmac2k.allclear.entity.ForgottenEntity
                || self.getPersistentData().getInt(Theft.GLIDE) > 0) cir.setReturnValue(false);
    }
}

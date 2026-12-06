package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.registry.StoryItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** A thrown flare: where it lands on something solid it plants itself and burns; otherwise it drops. */
public class ThrownFlareEntity extends ThrowableItemProjectile {
    public ThrownFlareEntity(EntityType<? extends ThrownFlareEntity> type, Level level) {
        super(type, level);
    }

    public ThrownFlareEntity(Level level, LivingEntity owner) {
        super(StoryItems.THROWN_FLARE.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return StoryItems.FLARE.get();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level().isClientSide) return;
        BlockPos at = result instanceof BlockHitResult bhr ? bhr.getBlockPos().relative(bhr.getDirection()) : blockPosition();
        BlockState flare = StoryItems.FLARE_BLOCK.get().defaultBlockState();
        // Settle onto the ground below the hit, a few blocks at most.
        for (int i = 0; i < 4 && level().getBlockState(at.below()).canBeReplaced(); i++) at = at.below();
        if (level().getBlockState(at).canBeReplaced() && flare.canSurvive(level(), at)) {
            level().setBlockAndUpdate(at, flare);
        } else {
            spawnAtLocation(getItem());
        }
        discard();
    }
}

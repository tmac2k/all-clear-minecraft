package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** F6: the squad's ranged attack. A fast cyan bolt that flies straight and fizzles after 3 seconds. */
public class StewardBoltEntity extends ThrowableItemProjectile {
    private static final float DAMAGE = 4.0F;

    public StewardBoltEntity(EntityType<? extends StewardBoltEntity> type, Level level) {
        super(type, level);
    }

    public StewardBoltEntity(Level level, LivingEntity shooter) {
        super(ModEntities.STEWARD_BOLT.get(), shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.STEWARD_BOLT.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 0, 0, 0);
        } else if (tickCount > 60) {
            discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (result.getEntity() instanceof FacsimileEntity) return; // no friendly fire
        result.getEntity().hurt(damageSources().thrown(this, getOwner()), DAMAGE);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            level().broadcastEntityEvent(this, (byte) 3);
            discard();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 3) {
            for (int i = 0; i < 8; i++) {
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(),
                        (random.nextDouble() - 0.5) * 0.3, random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.3);
            }
        }
    }
}

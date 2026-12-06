package com.tmac2k.allclear.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * B1: a "new humanity" blank. A featureless white figure in the Act 4 growth chambers. No AI,
 * doesn't move, can't be pushed or knocked back, never despawns. Structures place them.
 *
 * <p>Summon one already formed with {@code /summon allclear:blank}, or watch one form (fades in
 * over {@link #FORM_TICKS} ticks) with {@code /summon allclear:blank ~ ~ ~ {Forming:1b}}.
 */
public class BlankEntity extends PathfinderMob implements GeoEntity {
    /** Ten seconds to form. */
    public static final int FORM_TICKS = 200;

    private static final EntityDataAccessor<Integer> DATA_FORM =
            SynchedEntityData.defineId(BlankEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.blank.idle");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public BlankEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FORM, FORM_TICKS);
    }

    /** 0 = just starting to form, 1 = fully formed. */
    public float getFormProgress(float partialTick) {
        int t = entityData.get(DATA_FORM);
        if (t >= FORM_TICKS) return 1F;
        return Math.min(1F, (t + partialTick) / FORM_TICKS);
    }

    @Override
    public void tick() {
        super.tick();
        int t = entityData.get(DATA_FORM);
        if (!level().isClientSide && t < FORM_TICKS) {
            entityData.set(DATA_FORM, t + 1);
        }
    }

    @Override
    public boolean isEffectiveAi() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return net.minecraft.sounds.SoundEvents.WOOL_HIT;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return net.minecraft.sounds.SoundEvents.WOOL_BREAK;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        int t = entityData.get(DATA_FORM);
        if (t < FORM_TICKS) tag.putInt("FormTicks", t);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("Forming")) entityData.set(DATA_FORM, 0);
        if (tag.contains("FormTicks")) entityData.set(DATA_FORM, tag.getInt("FormTicks"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle", 0, state -> state.setAndContinue(IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}

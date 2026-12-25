package com.tmac2k.allclear.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Game plan 6.2: the Custodian, a pre-war military automaton still guarding a Keystone bunker's
 * vault forty years on. Loyal to neither side: it doesn't care about the edit, only about orders
 * nobody is left to give. Slow, enormously strong, and nearly blind: it hunts by sound, so sneaking is the counterplay. Climbing out of reach doesn't work: it stamps, and you come down.
 */
public class CustodianEntity extends IronGolem {
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.allclear.custodian"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);

    /** On the one that guards the bunker (Keystone.guard), not on spawn-egg or elder ones. */
    public static final String GUARD_TAG = "allclear_guard";

    /**
     * Tuned against a vigilite set, whose armour stops 80%: before armour, on Normal (Easy is about half, Hard 1.5x),
     * the ground slam and the stamp at someone above it. A vigilite sword does about 34 a hit, 51 in the opening.
     */
    public static final double HEALTH = 480.0;
    public static final double SLAM_DAMAGE = 35.0;
    public static final float STOMP_DAMAGE = 20.0F;

    public CustodianEntity(EntityType<? extends IronGolem> type, Level level) {
        super(type, level);
        xpReward = 60;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createCustodianAttributes() {
        return IronGolem.createAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.ATTACK_DAMAGE, SLAM_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.ARMOR, 6.0);
    }

    /** One saved by an older version carries that version's numbers: bring it up to these, as hurt as it was. */
    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        var damage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.setBaseValue(SLAM_DAMAGE);
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getBaseValue() != HEALTH) {
            float left = getHealth() / getMaxHealth();
            health.setBaseValue(HEALTH);
            setHealth(getMaxHealth() * left);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Blind with age: it hunts by sound. Anyone moving normally within 20 blocks is heard through walls;
        // sneak and it only finds you if it walks into you.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false,
                p -> !p.isShiftKeyDown() ? distanceToSqr(p) < 20 * 20 : distanceToSqr(p) < 3 * 3));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        // Replaced while it was off in unloaded country: there is only ever one.
        if (tickCount % 20 == 0 && getPersistentData().getBoolean(GUARD_TAG)) {
            var current = com.tmac2k.allclear.world.AllClearState.get(level()).getCustodian();
            if (current != null && !current.equals(getUUID())) { discard(); return; }
        }
        bar.setProgress(getHealth() / getMaxHealth());
        slam();
        windupStep();
        if (tickCount % 10 == 0) BossBars.update(this, bar, !getPersistentData().getBoolean("allclear_elder"));
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    /**
     * Someone out of reach above it (a pillar, a ledge) that it can see: it plants and stamps (a {@link #STOMP_TELL}
     * tick tell), and the floor throws them down. Behind a wall, or gone from above by then, nothing happens.
     */
    private int slamCooldown, stomp;
    public static final int STOMP_TELL = 10;

    private static boolean above(CustodianEntity c, net.minecraft.world.entity.LivingEntity t) {
        return t != null && t.isAlive() && t.getY() - c.getY() >= 2.5 && c.distanceToSqr(t) <= 10 * 10 && c.hasLineOfSight(t);
    }

    private void slam() {
        var t = getTarget();
        if (stomp > 0) {
            stomp--;
            getNavigation().stop();
            if (level() instanceof net.minecraft.server.level.ServerLevel sl && stomp % 3 == 0)
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 6, 0.8, 0.05, 0.8, 0.01);
            if (stomp > 0) return;
            if (!above(this, t)) return;   // it lost them: the stamp lands on nothing
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            level().playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.IRON_GOLEM_DAMAGE, net.minecraft.sounds.SoundSource.HOSTILE, 1.5F, 0.5F);
            t.hurt(damageSources().mobAttack(this), STOMP_DAMAGE);
            t.setDeltaMovement(t.getDeltaMovement().x * 0.2, -1.2, t.getDeltaMovement().z * 0.2);
            t.hurtMarked = true;
            return;
        }
        if (slamCooldown > 0) { slamCooldown--; return; }
        if (windup > 0 || !above(this, t)) return;
        slamCooldown = 60;
        stomp = STOMP_TELL;
        level().broadcastEntityEvent(this, (byte) 4);   // arms up: the tell
        level().playSound(null, blockPosition(), com.tmac2k.allclear.registry.ModSounds.CUSTODIAN_WINDUP.get(), net.minecraft.sounds.SoundSource.HOSTILE, 1.2F, 1.3F);
    }

    /** True while it plants for a stamp at someone above it (tests). */
    public boolean stomping() {
        return stomp > 0;
    }

    /** Fun review backlog 10: its blow is telegraphed. Wind-up ticks, and how far the slam reaches. */
    public static final int WINDUP = 22;
    public static final double SLAM_REACH = 3.2;
    /** After each ground slam it stands spent for RECOVERY ticks, taking RECOVERY_DAMAGE times the damage: the opening. */
    public static final int RECOVERY = 40;
    public static final float RECOVERY_DAMAGE = 1.5F;
    private int windup, recovery;

    /** True in the opening after a ground slam (tests). */
    public boolean recovering() {
        return recovery > 0;
    }

    /** In reach: it doesn't strike at once. It plants, rears back with a grinding roar, and then slams the floor. */
    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        if (windup == 0 && recovery == 0 && stomp == 0) {
            windup = WINDUP;
            getNavigation().stop();
            level().playSound(null, blockPosition(), com.tmac2k.allclear.registry.ModSounds.CUSTODIAN_WINDUP.get(), net.minecraft.sounds.SoundSource.HOSTILE, 1.4F, 1.0F);
            level().broadcastEntityEvent(this, (byte) 4);   // the golem's arms-up animation
        }
        return false;
    }

    /** True while it winds up (tests). */
    public boolean windingUp() {
        return windup > 0;
    }

    private void windupStep() {
        if (recovery > 0) {
            recovery--;
            getNavigation().stop();
            if (level() instanceof net.minecraft.server.level.ServerLevel sl && recovery % 8 == 0)
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, getX(), getY() + 2.2, getZ(), 4, 0.4, 0.2, 0.4, 0.01);
        }
        if (windup <= 0) return;
        windup--;
        getNavigation().stop();
        if (level() instanceof net.minecraft.server.level.ServerLevel sl && windup % 4 == 0)
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, getX(), getY() + 0.1, getZ(), 12, 1.2, 0.05, 1.2, 0.01);
        if (windup > 0) return;
        level().playSound(null, blockPosition(), com.tmac2k.allclear.registry.ModSounds.CUSTODIAN_SLAM.get(), net.minecraft.sounds.SoundSource.HOSTILE, 1.2F, 1.0F);
        if (level() instanceof net.minecraft.server.level.ServerLevel sl)
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 3, 1.0, 0.1, 1.0, 0);
        recovery = RECOVERY;
        float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (var e : level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, getBoundingBox().inflate(SLAM_REACH, 1, SLAM_REACH), e -> e != this && e.isAlive())) {
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            if (e instanceof CrewEntity) continue;   // the crew are under orders nobody gave it: it never means them
            e.hurt(damageSources().mobAttack(this), dmg);
            var away = e.position().subtract(position()).multiply(1, 0, 1).normalize();
            e.setDeltaMovement(away.x * 0.9, 0.5, away.z * 0.9);
            e.hurtMarked = true;
        }
    }

    /** A player killing the guard ends it for good; dying any other way, it wakes again on the next visit. */
    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (level().isClientSide || getPersistentData().getBoolean("allclear_elder")) return;
        if (!(source.getEntity() instanceof Player) && !(getKillCredit() instanceof Player)) return;
        var state = com.tmac2k.allclear.world.AllClearState.get(level());
        // A guard from before the tag (no guard remembered yet) counts too.
        if (getPersistentData().getBoolean(GUARD_TAG) || state.getCustodian() == null)
            state.firstTime(com.tmac2k.allclear.story.Keystone.CUSTODIAN_DOWN);
    }

    /** Shot from the dark: its plating turns half of it, and it comes for the shooter, fast and from farther off. */
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile && source.getEntity() instanceof Player shooter && !level().isClientSide) {
            amount *= 0.5F;
            setTarget(shooter);
            addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 120, 1));
            var range = getAttribute(Attributes.FOLLOW_RANGE);
            if (range != null) range.setBaseValue(48.0);
        }
        if (recovery > 0 && !level().isClientSide) amount *= RECOVERY_DAMAGE;
        return super.hurt(source, amount);
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return com.tmac2k.allclear.registry.ModSounds.CUSTODIAN_HURT.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return com.tmac2k.allclear.registry.ModSounds.CUSTODIAN_DEATH.get();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}

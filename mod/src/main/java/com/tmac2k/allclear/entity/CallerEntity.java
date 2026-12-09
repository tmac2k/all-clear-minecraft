package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Fun review P1-11: the Caller. It never attacks. Once it smells, sees or hears someone it calls, loud
 * enough to carry: every Restless within {@link #CALL_RANGE} blocks wakes and comes to where it stands,
 * and for {@link #CALLED_LATELY} ticks after a call the dark round it gives up a bigger pack ({@link #packBonus}).
 * Each call is told by a {@link #WINDUP}-tick rear-up. It won't call standing in light (block light
 * {@link #BRIGHT}+) or without sight of its quarry, and after {@link #MAX_CALLS} calls it is hoarse for
 * good. Fragile ({@link #HEALTH} hp), it keeps away from players and runs from light. Kill it first, and
 * keep quiet. Same model, small and pale.
 */
public class CallerEntity extends RestlessEntity {
    public static final double CALL_RANGE = 48;
    public static final float HEALTH = 12;
    /** Ticks between calls while it has someone. */
    static final int CALL_EVERY = 200;
    /** A call lets this many more Restless come out of the dark near it, for {@link #CALLED_LATELY} ticks. */
    static final int PACK_BONUS = 3, CALLED_LATELY = 1200;
    static final int BRIGHT = 8;
    /** The rear-up before each call (ticks), and the calls it has in it before it goes hoarse. */
    public static final int WINDUP = 20, MAX_CALLS = 3;

    private int cooldown, windup;
    private int calls;
    private long calledAt = Long.MIN_VALUE / 2;

    public CallerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 10;
    }

    public static AttributeSupplier.Builder createCallerAttributes() {
        return RestlessEntity.createAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 0.0)
                .add(Attributes.SCALE, 0.85);
    }

    @Override
    protected void addAttackGoals() {
        goalSelector.addGoal(1, new FleeLightGoal(this));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 8.0F, 1.0, 1.3));
    }

    @Override
    public int tint() {
        return 0xFFE4E0EC;
    }

    /** Calls made so far (for tests). */
    public int calls() {
        return calls;
    }

    /** Called itself out: no voice left for this life. */
    public boolean hoarse() {
        return calls >= MAX_CALLS;
    }

    /** Standing in light ({@link #BRIGHT}+ block light): it won't give itself away there. */
    public boolean inLight() {
        return level().getBrightness(LightLayer.BLOCK, blockPosition()) >= BRIGHT;
    }

    /** Rearing up to call. */
    public boolean windingUp() {
        return windup > 0;
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("allclear_calls", calls);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        calls = tag.getInt("allclear_calls");
    }

    /** Whether it would call now: not broken, not hoarse, in the dark, and (if it has a quarry) in sight of it. */
    private boolean mayCall(@Nullable LivingEntity target) {
        if (isBroken() || hoarse() || inLight()) return false;
        return target == null || target.isAlive() && hasLineOfSight(target);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || isNoAi()) return;
        if (cooldown > 0) cooldown--;
        if (windup > 0) { windupStep(); return; }
        LivingEntity t = getTarget();
        if (cooldown == 0 && t != null && mayCall(t)) startCall();
    }

    /** Its own ears caught someone (not another Restless's call): it calls. */
    @Override
    public void hearNoise(BlockPos pos, boolean callPack) {
        super.hearNoise(pos, callPack);
        if (callPack && cooldown == 0 && windup == 0 && !level().isClientSide && !isNoAi() && mayCall(getTarget())) startCall();
    }

    /** The tell: it stops, rears up and draws breath for {@link #WINDUP} ticks before the call. */
    private void startCall() {
        windup = WINDUP;
        cooldown = CALL_EVERY;
        getNavigation().stop();
        triggerAnim("attack", "attack");
        level().playSound(null, blockPosition(), ModSounds.RESTLESS_SNIFF.get(), SoundSource.HOSTILE, 1.5F, 0.6F);
    }

    private void windupStep() {
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (getTarget() != null) getLookControl().setLookAt(getTarget(), 30F, 30F);
        if (windup % 4 == 0 && level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.WHITE_ASH, getX(), getEyeY(), getZ(), 4, 0.2, 0.15, 0.2, 0.01);
        if (--windup > 0) return;
        // Lit up, or lost sight of it, mid wind-up: it swallows the call.
        if (mayCall(getTarget())) callOut();
    }

    /** The call: every Restless within {@link #CALL_RANGE} wakes and heads here. Hoarse, it has none left. */
    public void callOut() {
        if (hoarse()) return;
        if (com.tmac2k.allclear.story.SuitAbilities.hushed(this)) return;   // D7: it hit a Vigil suit, and it's hushed
        windup = 0;
        cooldown = CALL_EVERY;
        calls++;
        calledAt = level().getGameTime();
        BlockPos here = blockPosition();
        level().playSound(null, here, ModSounds.RESTLESS_CALL.get(), SoundSource.HOSTILE, 4.0F, 0.9F + getRandom().nextFloat() * 0.15F);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getEyeY() + 0.2, getZ(), 6, 0.25, 0.2, 0.25, 0.04);
        }
        AABB area = getBoundingBox().inflate(CALL_RANGE, 16, CALL_RANGE);
        for (RestlessEntity other : level().getEntitiesOfClass(RestlessEntity.class, area)) {
            // The Seventh keeps to its grave; Callers don't answer each other.
            if (other == this || other instanceof CallerEntity || other instanceof SeventhEntity
                    || other.distanceToSqr(this) > CALL_RANGE * CALL_RANGE) continue;
            other.wake();
            other.hearNoise(here, false);
        }
    }

    /** Within {@link #CALLED_LATELY} ticks of its last call (a clock that ran backwards counts as lapsed). */
    public boolean calledLately() {
        long since = level().getGameTime() - calledAt;
        return isAlive() && since >= 0 && since < CALLED_LATELY;
    }

    /** Extra pack room near a Caller that has called lately: {@link #PACK_BONUS} once, however many Callers. */
    public static int packBonus(LevelAccessor level, BlockPos at) {
        AABB box = new AABB(at).inflate(CALL_RANGE, 16, CALL_RANGE);
        return level.getEntitiesOfClass(CallerEntity.class, box, CallerEntity::calledLately).isEmpty() ? 0 : PACK_BONUS;
    }

    /** Light hurts it to stand in: it slinks to the nearest dark spot it can find. */
    static final class FleeLightGoal extends Goal {
        private final CallerEntity mob;
        private Vec3 to;

        FleeLightGoal(CallerEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean lit(BlockPos p) {
            return mob.level().getBrightness(LightLayer.BLOCK, p) >= BRIGHT;
        }

        @Override
        public boolean canUse() {
            if (mob.tickCount % 10 != 0 || !lit(mob.blockPosition())) return false;
            for (int i = 0; i < 10; i++) {
                Vec3 p = LandRandomPos.getPos(mob, 14, 5);
                if (p != null && !lit(BlockPos.containing(p))) {
                    to = p;
                    return true;
                }
            }
            return false;
        }

        @Override
        public void start() {
            mob.getNavigation().moveTo(to.x, to.y, to.z, 1.35);
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.getNavigation().isDone();
        }
    }
}

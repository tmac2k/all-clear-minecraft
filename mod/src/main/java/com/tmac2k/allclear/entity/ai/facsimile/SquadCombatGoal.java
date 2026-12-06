package com.tmac2k.allclear.entity.ai.facsimile;

import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.StewardBoltEntity;
import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * F6: how a squad Facsimile fights. Up close it hits; further off, with a clear shot, it stops and
 * fires a STEWARD bolt, then closes in again. Members of the same squad spread round the target
 * rather than queueing behind each other.
 */
public class SquadCombatGoal extends Goal {
    private static final double MELEE_RANGE_SQR = 2.2 * 2.2;
    private static final double SHOOT_MIN_SQR = 6.0 * 6.0;
    private static final double SHOOT_MAX_SQR = 24.0 * 24.0;
    private static final int MELEE_COOLDOWN = 20;
    private static final int SHOT_COOLDOWN = 50;
    /** Time spent standing still for a shot. */
    private static final int AIM_TICKS = 12;

    private final FacsimileEntity mob;
    private int meleeCooldown;
    private int shotCooldown;
    private int aimTicks;
    private int repathTicks;

    public SquadCombatGoal(FacsimileEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        return mob.getRole() == FacsimileEntity.Role.SQUAD && !mob.isDark() && target != null && target.isAlive();
    }

    @Override
    public void start() {
        shotCooldown = 20 + mob.getRandom().nextInt(30);
        aimTicks = 0;
        repathTicks = 0;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null) return;
        mob.getLookControl().setLookAt(target, 30F, 30F);
        if (meleeCooldown > 0) meleeCooldown--;
        if (shotCooldown > 0) shotCooldown--;

        double dist = mob.distanceToSqr(target);
        boolean canSee = mob.getSensing().hasLineOfSight(target);

        if (aimTicks > 0) {
            mob.getNavigation().stop();
            if (--aimTicks == 0) {
                shoot(target);
            }
            return;
        }

        if (dist <= MELEE_RANGE_SQR && canSee) {
            mob.getNavigation().stop();
            if (meleeCooldown == 0) {
                meleeCooldown = MELEE_COOLDOWN;
                mob.swing(InteractionHand.MAIN_HAND);
                mob.doHurtTarget(target);
            }
            return;
        }

        if (canSee && shotCooldown == 0 && dist >= SHOOT_MIN_SQR && dist <= SHOOT_MAX_SQR) {
            aimTicks = AIM_TICKS;
            mob.playSound(SoundEvents.BEACON_POWER_SELECT, 0.6F, 2.0F);
            return;
        }

        if (--repathTicks <= 0) {
            repathTicks = 10;
            Vec3 spot = flankSpot(target);
            mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.15);
        }
    }

    /** Each member aims for its own side of the target, so the squad closes in as a ring. */
    private Vec3 flankSpot(LivingEntity target) {
        double angle = (mob.getUUID().getLeastSignificantBits() & 7) * (Math.PI / 4);
        double d = Math.sqrt(mob.distanceToSqr(target)) > 6 ? 1.5 : 1.0;
        return target.position().add(Math.cos(angle) * d, 0, Math.sin(angle) * d);
    }

    private void shoot(LivingEntity target) {
        if (!mob.getSensing().hasLineOfSight(target)) return;
        shotCooldown = SHOT_COOLDOWN + mob.getRandom().nextInt(20);
        StewardBoltEntity bolt = new StewardBoltEntity(mob.level(), mob);
        Vec3 from = mob.getEyePosition().add(mob.getLookAngle().scale(0.6));
        bolt.setPos(from.x, from.y - 0.2, from.z);
        Vec3 aim = target.getEyePosition().subtract(0, 0.4, 0).subtract(bolt.position());
        bolt.shoot(aim.x, aim.y, aim.z, 1.4F, 2.0F);
        mob.level().addFreshEntity(bolt);
        mob.playShootAnimation();
        mob.playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.8F, 1.8F);
    }
}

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
    private LivingEntity lastTarget;
    private int holdFire;
    private int repathTicks;

    public SquadCombatGoal(FacsimileEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        // B1: a Lineman ignores players: it is there for the breaker.
        return mob.getRole() == FacsimileEntity.Role.SQUAD && !mob.isDark() && mob.getKind() != FacsimileEntity.SquadKind.LINEMAN
                && target != null && target.isAlive();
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
        // D7: a Sovereign suit is misread: on first sight, two seconds before anything is done about it.
        if (target != lastTarget) {
            lastTarget = target;
            holdFire = target instanceof net.minecraft.world.entity.player.Player pl && com.tmac2k.allclear.story.SuitAbilities.misread(pl) ? com.tmac2k.allclear.story.SuitAbilities.HOLD_FIRE : 0;
        }
        if (holdFire > 0) { holdFire--; return; }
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

        // B1: a Gunner keeps its distance, backing off inside six blocks; it only swings when cornered.
        if (gunner() && canSee && dist < SHOOT_MIN_SQR && --repathTicks <= 0) {
            repathTicks = 10;
            Vec3 away = mob.position().subtract(target.position()).multiply(1, 0, 1);
            if (away.lengthSqr() > 0.01) {
                Vec3 to = mob.position().add(away.normalize().scale(6));
                if (mob.getNavigation().moveTo(to.x, to.y, to.z, 1.2)) return;
            }
        }

        if (dist <= MELEE_RANGE_SQR && canSee) {
            mob.getNavigation().stop();
            if (meleeCooldown == 0) {
                meleeCooldown = com.tmac2k.allclear.story.FacsimileScaling.meleeCooldown(mob);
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
            Vec3 spot = gunner() && dist < 16 * 16 ? mob.position() : flankSpot(target);   // a Gunner holds at range
            mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.15);
        }
    }

    private boolean gunner() {
        return mob.getKind() == FacsimileEntity.SquadKind.GUNNER;
    }

    /** Each member aims for its own side of the target, so the squad closes in as a ring. */
    private Vec3 flankSpot(LivingEntity target) {
        double angle = (mob.getUUID().getLeastSignificantBits() & 7) * (Math.PI / 4);
        double d = Math.sqrt(mob.distanceToSqr(target)) > 6 ? 1.5 : 1.0;
        return target.position().add(Math.cos(angle) * d, 0, Math.sin(angle) * d);
    }

    private void shoot(LivingEntity target) {
        if (!mob.getSensing().hasLineOfSight(target)) return;
        shotCooldown = gunner() ? 30 + mob.getRandom().nextInt(16) : SHOT_COOLDOWN + mob.getRandom().nextInt(20);
        StewardBoltEntity bolt = new StewardBoltEntity(mob.level(), mob);
        bolt.setDamage(com.tmac2k.allclear.story.FacsimileScaling.bolt(mob));
        Vec3 from = mob.getEyePosition().add(mob.getLookAngle().scale(0.6));
        bolt.setPos(from.x, from.y - 0.2, from.z);
        Vec3 aim = target.getEyePosition().subtract(0, 0.4, 0).subtract(bolt.position());
        bolt.shoot(aim.x, aim.y, aim.z, 1.4F, 2.0F);
        mob.level().addFreshEntity(bolt);
        mob.playShootAnimation();
        mob.playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.8F, 1.8F);
    }
}

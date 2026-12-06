package com.tmac2k.allclear.entity.ai.facsimile;

import com.tmac2k.allclear.entity.FacsimileEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * F2: a settler goes about its day around its home point: walks to a spot, works there for a while
 * (looking down at its hands, the odd arm swing), then moves on. It does the same at night: a
 * Facsimile never sleeps, and never stops to eat.
 */
public class GoAboutDayGoal extends Goal {
    private static final int MIN_WORK = 100, MAX_WORK = 260;

    private final FacsimileEntity mob;
    @Nullable private Vec3 spot;
    private int workTicks;
    private boolean working;

    public GoAboutDayGoal(FacsimileEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.getRole() != FacsimileEntity.Role.SETTLER || mob.isDark() || mob.isVehicle()) return false;
        if (mob.getRandom().nextInt(reducedTickDelay(60)) != 0) return false;
        spot = pickSpot();
        return spot != null;
    }

    @Override
    public boolean canContinueToUse() {
        return mob.getRole() == FacsimileEntity.Role.SETTLER && !mob.isDark()
                && spot != null && (!working || workTicks > 0);
    }

    @Override
    public void start() {
        working = false;
        workTicks = 0;
        mob.getNavigation().moveTo(spot.x, spot.y, spot.z, 0.6);
    }

    @Override
    public void tick() {
        if (!working) {
            if (mob.getNavigation().isDone() || mob.position().distanceToSqr(spot) < 2.0) {
                working = true;
                workTicks = MIN_WORK + mob.getRandom().nextInt(MAX_WORK - MIN_WORK);
            }
            return;
        }
        workTicks--;
        // Working: eyes on the hands, now and then a swing as if hammering or sorting.
        Vec3 look = mob.getLookAngle();
        mob.getLookControl().setLookAt(mob.getX() + look.x, mob.getY() + 0.4, mob.getZ() + look.z);
        if (workTicks % 30 == 0 && mob.getRandom().nextBoolean()) {
            mob.swing(InteractionHand.MAIN_HAND);
        }
    }

    @Override
    public void stop() {
        spot = null;
        working = false;
        mob.getNavigation().stop();
    }

    @Nullable
    private Vec3 pickSpot() {
        BlockPos home = mob.getHome();
        if (home == null) return LandRandomPos.getPos(mob, 10, 4);
        Vec3 center = Vec3.atBottomCenterOf(home);
        // Prefer spots near home so they don't drift off.
        for (int i = 0; i < 5; i++) {
            Vec3 pos = LandRandomPos.getPos(mob, 12, 4);
            if (pos != null && pos.distanceToSqr(center) < FacsimileEntity.HOME_RADIUS * FacsimileEntity.HOME_RADIUS) {
                return pos;
            }
        }
        return LandRandomPos.getPosTowards(mob, 8, 4, center);
    }
}

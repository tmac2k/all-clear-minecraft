package com.tmac2k.allclear.entity.ai.facsimile;

import com.tmac2k.allclear.entity.FacsimileEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * W4: a rescuer walks steadily to its destination with a crew member over its shoulders, paying
 * the player no attention. When it gets there, or once no player is within
 * {@link #VANISH_DISTANCE} blocks, it and its passenger are gone.
 */
public class CarryAwayGoal extends Goal {
    private static final double VANISH_DISTANCE = 56.0;
    private static final int MAX_TICKS = 20 * 90;

    private final FacsimileEntity mob;
    private int ticks;
    private int repathTicks;

    public CarryAwayGoal(FacsimileEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        return mob.getRole() == FacsimileEntity.Role.RESCUER && !mob.isDark() && mob.getCarryTo() != null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        Vec3 to = mob.getCarryTo();
        if (to == null) return;
        ticks++;
        if (--repathTicks <= 0) {
            repathTicks = 20;
            mob.getNavigation().moveTo(to.x, to.y, to.z, 0.85);
        }
        mob.getLookControl().setLookAt(to.x, mob.getEyeY(), to.z);

        boolean arrived = mob.position().distanceToSqr(to) < 9.0;
        Player nearest = mob.level().getNearestPlayer(mob, VANISH_DISTANCE);
        if (arrived || nearest == null || ticks > MAX_TICKS) {
            for (Entity passenger : mob.getPassengers()) {
                passenger.discard();
            }
            mob.discard();
        }
    }
}

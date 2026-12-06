package com.tmac2k.allclear.entity.ai;

import com.tmac2k.allclear.entity.RestlessEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * A Restless that heard something walks to where the sound came from, then lingers there, sniffing
 * around, before giving up. It doesn't know who made the noise: if the player is gone or out of sight
 * by the time it arrives, nothing happens.
 */
public class InvestigateNoiseGoal extends Goal {
    /** Give up walking after this long (20 seconds). */
    private static final int MAX_TRAVEL_TICKS = 400;
    /** How long to search the spot once there (4 seconds). */
    private static final int LINGER_TICKS = 80;
    private static final double ARRIVED_DIST_SQR = 2.5 * 2.5;

    private final RestlessEntity mob;
    private final double speed;
    private BlockPos heading;
    private int travelTicks;
    private int lingerTicks;

    public InvestigateNoiseGoal(RestlessEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return mob.getNoisePos() != null && mob.getTarget() == null;
    }

    @Override
    public boolean canContinueToUse() {
        return mob.getNoisePos() != null && mob.getTarget() == null
                && travelTicks < MAX_TRAVEL_TICKS && lingerTicks < LINGER_TICKS;
    }

    @Override
    public void start() {
        travelTicks = 0;
        lingerTicks = 0;
        walkTo(mob.getNoisePos());
    }

    @Override
    public void tick() {
        BlockPos noise = mob.getNoisePos();
        if (noise == null) return;

        // A newer sound replaces the old one: head there instead and start over.
        if (!noise.equals(heading)) {
            travelTicks = 0;
            lingerTicks = 0;
            walkTo(noise);
        }

        boolean arrived = mob.distanceToSqr(noise.getCenter()) < ARRIVED_DIST_SQR;
        if (!arrived && mob.getNavigation().isDone() && travelTicks < 60) {
            // No path at first (it heard while still in the air, just spawned or called): try again shortly
            // rather than linger where it stands.
            if (++travelTicks % 10 == 0) walkTo(noise);
            return;
        }
        if (arrived || mob.getNavigation().isDone()) {
            lingerTicks++;
            if (lingerTicks % 20 == 0) {
                // Sniff around the spot: look in a new direction every second.
                mob.getLookControl().setLookAt(
                        noise.getX() + mob.getRandom().nextInt(9) - 4,
                        mob.getEyeY(),
                        noise.getZ() + mob.getRandom().nextInt(9) - 4);
            }
        } else {
            travelTicks++;
            mob.getLookControl().setLookAt(noise.getCenter());
        }
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        if (mob.getTarget() == null) {
            mob.clearNoise();
        }
        heading = null;
    }

    private void walkTo(BlockPos pos) {
        heading = pos;
        mob.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, speed);
    }
}

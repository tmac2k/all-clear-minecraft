package com.tmac2k.allclear.entity.ai;

import com.tmac2k.allclear.entity.RestlessEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/**
 * Playtest, Dec 5: hunting Restless got stuck around the lander's slabs. The real trap was the pathfinder's: with
 * the prey somewhere it can't path straight to (the cabin, up the ramp), it walks to the nearest spot it can
 * reach (under the belly, against a slab-edged strut pad) and stands there for the rest of the night.
 *
 * <p>This notices a hunt that has stopped closing in (no real progress for three seconds) and breaks out: a hop,
 * then a short detour round it, so the next path starts from somewhere new. Alternate tries take a
 * random detour instead, for traps that "away" leads straight back into. Clawing runs the clock at a tenth of the
 * speed: a siege gets thirty seconds a block (wood takes about twenty-five), but a Restless clawing at the dirt
 * under the hull, block after useless block, does in the end give up and go round.
 */
public class UnstickGoal extends Goal {
    /** How often progress is measured, and how long without it counts as stuck (ticks). */
    private static final int CHECK = 20, STUCK = 60;
    /** How much closer (blocks) counts as progress. */
    private static final double PROGRESS = 0.75;
    /** Longest a detour lasts before the hunt takes over again (ticks). */
    private static final int DETOUR_TICKS = 80;
    /** Moving this far (blocks) from where a stretch began means it is not stuck, closing in or not. */
    private static final double ROAMED = 4;

    private final RestlessEntity mob;
    @Nullable private LivingEntity hunted;
    private double best = Double.MAX_VALUE;
    private int sinceBetter, nextCheck, ticks, tries;
    @Nullable private Vec3 detour;
    /** Where this Restless was when the current stretch without progress began. */
    @Nullable private Vec3 windowStart;

    public UnstickGoal(RestlessEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive()) { reset(null); return false; }
        if (target != hunted) reset(target);
        if (mob.tickCount < nextCheck) return false;
        nextCheck = mob.tickCount + CHECK;
        double d = Math.sqrt(mob.distanceToSqr(target));
        if (d < 2.5 || d > 48) { best = d; sinceBetter = 0; return false; }
        var running = mob.runningGoals();
        // Fleeing a flare or mourning: the clock stops. Clawing: it runs slow (see above).
        if (running.contains("AvoidFlareGoal") || running.contains("MournGoal")) return false;
        boolean clawing = running.contains("ClawGoal");
        if (d < best - PROGRESS) { progressed(d); return false; }
        best = Math.min(best, d);
        // Review, Dec 5: a chase that isn't closing in can still be a good chase: prey kiting at the same distance, a
        // path round a lake that first leads away. A Restless that is really stuck isn't getting anywhere itself, so
        // only count the time while it stays put (it may pace, or cling and drop, but it ends up where it was).
        if (windowStart == null) windowStart = mob.position();
        double rx = mob.getX() - windowStart.x, rz = mob.getZ() - windowStart.z;   // across the ground: climbing up and down a wall is no way out
        if (rx * rx + rz * rz > ROAMED * ROAMED) { progressed(d); return false; }
        sinceBetter += clawing ? CHECK / 10 : CHECK;
        if (sinceBetter < STUCK) return false;
        // Back off first (off a roof, out from under a belly: that is what gets it out of a trap), then round it, as a
        // hunter circles, to a point off to one side at about the same distance; then anywhere at all.
        detour = switch (tries % 3) {
            case 0 -> DefaultRandomPos.getPosAway(mob, 16, 6, target.position());
            case 1 -> aside(target);
            default -> LandRandomPos.getPos(mob, 16, 6);
        };
        if (detour == null) detour = LandRandomPos.getPos(mob, 6, 3);
        if (detour != null && AvoidFlareGoal.flareNear(mob, BlockPos.containing(detour), AvoidFlareGoal.RADIUS)) detour = null;
        if (detour == null) {
            if (mob.onGround()) mob.getJumpControl().jump();   // nowhere to go: at least try to hop off the lip
            sinceBetter = 0;
            return false;
        }
        return true;
    }

    @Override
    public void start() {
        ticks = 0;
        tries++;
        mob.getNavigation().stop();   // drops the climber's straight-at-the-prey push too
        if (mob.onGround()) mob.getJumpControl().jump();
        // A climber clinging to the hull can't make a path at all (vanilla only paths from the ground), which is the
        // trap itself: so push it off the wall, then steer by hand until a path takes over.
        if (!mob.onGround() && !mob.isInLiquid()) {
            Vec3 off = new Vec3(detour.x - mob.getX(), 0, detour.z - mob.getZ()).normalize().scale(0.35);
            mob.setDeltaMovement(off.x, -0.2, off.z);
        }
        mob.getNavigation().moveTo(detour.x, detour.y, detour.z, 1.2);
    }

    @Override
    public boolean canContinueToUse() {
        if (ticks < DETOUR_TICKS && detour != null && mob.distanceToSqr(detour) > 2.0 && mob.getTarget() != null) {
            // This goal holds the legs ahead of the flare, dawn and mourning goals, so it gives way to them itself.
            if (ticks % 10 == 5 && (AvoidFlareGoal.flareNear(mob, mob.blockPosition(), AvoidFlareGoal.RADIUS)
                    || mob.level().isDay() && mob.level().canSeeSky(mob.blockPosition()))) return false;
            return true;
        }
        return false;
    }

    /** A point to one side of the line to the prey, about as far from it as this Restless is now. */
    @Nullable
    private Vec3 aside(LivingEntity target) {
        Vec3 to = target.position().subtract(mob.position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 1e-4) return LandRandomPos.getPos(mob, 16, 6);
        Vec3 side = new Vec3(-to.z, 0, to.x).normalize().scale(mob.getRandom().nextBoolean() ? 10 : -10);
        return DefaultRandomPos.getPosTowards(mob, 14, 6, mob.position().add(side), Math.PI / 2);
    }

    private void progressed(double d) {
        best = d;
        sinceBetter = 0;
        tries = 0;
        windowStart = mob.position();
    }

    @Override
    public void tick() {
        ticks++;
        if (mob.getNavigation().isDone() && mob.horizontalCollision && ticks % 10 == 0) {
            // Walking straight for the detour put a wall in the way (and a climber starts up it): pick another, push off.
            Vec3 next = LandRandomPos.getPos(mob, 10, 4);
            if (next != null) {
                detour = next;
                Vec3 off = new Vec3(next.x - mob.getX(), 0, next.z - mob.getZ()).normalize().scale(0.35);
                mob.setDeltaMovement(off.x, Math.min(mob.getDeltaMovement().y, -0.1), off.z);
            }
        }
        if (!mob.onGround() && mob.onClimbable() && !mob.isInLiquid()) {
            // A detour never goes up a wall: slide down it, so the next path starts from the ground.
            Vec3 v = mob.getDeltaMovement();
            mob.setDeltaMovement(v.x, Math.min(v.y, -0.15), v.z);
        }
        if (mob.getNavigation().isDone()) {   // no path (yet): walk straight for it, and path again once on the ground
            mob.getMoveControl().setWantedPosition(detour.x, detour.y, detour.z, 1.2);
            if (mob.onGround() && ticks % 10 == 0) mob.getNavigation().moveTo(detour.x, detour.y, detour.z, 1.2);
        }
    }

    @Override
    public void stop() {
        detour = null;
        LivingEntity target = mob.getTarget();   // a fresh window: the hunt gets three seconds from here to close in
        best = target != null ? Math.sqrt(mob.distanceToSqr(target)) : Double.MAX_VALUE;
        sinceBetter = 0;
        windowStart = mob.position();
        mob.getNavigation().stop();
    }

    private void reset(@Nullable LivingEntity target) {
        hunted = target;
        best = Double.MAX_VALUE;
        sinceBetter = 0;
        windowStart = null;
        tries = 0;
    }

    /** True while breaking out of a trap (for tests). */
    public boolean detouring() {
        return detour != null;
    }
}

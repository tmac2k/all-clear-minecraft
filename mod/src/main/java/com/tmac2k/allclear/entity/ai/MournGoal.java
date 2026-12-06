package com.tmac2k.allclear.entity.ai;

import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;

/**
 * The Restless still mourn. At dawn, a Restless near a grave (a decorated pot on turned earth, the
 * rough graves behind the ruined houses) walks to it and stands over it, head bowed, until the sun is
 * properly up, then goes back to keeping to the shade. A pack ends up gathered round the graves of the
 * people they lived with: what's left of the cooperation Truce gave them.
 *
 * <p>Only at dawn ({@link #isDawn}), and only while it isn't hunting. Any decorated pot counts, so a
 * player can lay one down to draw them.
 */
public class MournGoal extends Goal {
    /** How far a Restless looks for a grave, sideways and up and down. */
    static final int RANGE = 24, HEIGHT = 6;

    private final PathfinderMob mob;
    private BlockPos grave;
    private int nextSearch;
    private int dx, dz, retry;

    public MournGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** From first light until about an hour of game time after sunrise. */
    public static boolean isDawn(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t >= 22800 || t < 1200;
    }

    /**
     * A real grave, not any pot: a decorated pot on turned earth (coarse or rooted dirt) with a headstone
     * (a wall) beside it. A pot on a shelf doesn't draw a crowd to farm.
     */
    public static boolean isGrave(net.minecraft.world.level.Level level, BlockPos p) {
        if (!level.getBlockState(p).is(Blocks.DECORATED_POT)) return false;
        var below = level.getBlockState(p.below());
        if (!below.is(Blocks.COARSE_DIRT) && !below.is(Blocks.ROOTED_DIRT)) return false;
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(p.relative(d)).is(net.minecraft.tags.BlockTags.WALLS)) return true;
        }
        return false;
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || !isDawn(mob.level().getDayTime())) return false;
        if (mob.tickCount < nextSearch) return false;
        nextSearch = mob.tickCount + 100 + mob.getRandom().nextInt(40);
        Optional<BlockPos> found = BlockPos.findClosestMatch(mob.blockPosition(), RANGE, HEIGHT,
                p -> isGrave(mob.level(), p));
        if (found.isEmpty()) return false;
        grave = found.get().immutable();
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return grave != null && mob.getTarget() == null && isDawn(mob.level().getDayTime())
                && isGrave(mob.level(), grave);
    }

    @Override
    public void start() {
        if (mob.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation ground)
            ground.setAvoidSun(false);   // the graves are out in the open
        // Each one picks its own spot round the grave, so a pack stands in a loose ring.
        dx = mob.getRandom().nextInt(5) - 2;
        dz = mob.getRandom().nextInt(5) - 2;
        if (dx == 0 && dz == 0) dz = 2;
        walk();
    }

    @Override
    public void tick() {
        if (mob.getNavigation().isDone() && mob.distanceToSqr(grave.getCenter()) > 9 && ++retry % 10 == 0) walk();
        // Head bowed over the grave once it's there; just looking toward it on the way.
        double y = mob.distanceToSqr(grave.getCenter()) < 16 ? grave.getY() - 0.5 : grave.getY() + 0.5;
        mob.getLookControl().setLookAt(grave.getX() + 0.5, y, grave.getZ() + 0.5);
    }

    /** Heads for its own spot by the grave, or anywhere within three blocks of it if that spot can't be reached. */
    private void walk() {
        var nav = mob.getNavigation();
        var path = nav.createPath(grave.offset(dx, 0, dz), 1);
        if (path == null || !path.canReach()) path = nav.createPath(grave, 3);
        if (path != null) nav.moveTo(path, 0.8);
    }

    @Override
    public void stop() {
        grave = null;
        mob.getNavigation().stop();
    }
}

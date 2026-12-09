package com.tmac2k.allclear.entity.ai;

import com.tmac2k.allclear.entity.PackleaderEntity;
import com.tmac2k.allclear.registry.StoryItems;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Game plan 1.3: the Restless shy from a burning flare. Within a few blocks of one they drop what
 * they were doing and back off. It buys time; it doesn't make anyone safe:
 * <ul>
 *   <li>Each Restless gets used to flares, any flares: after backing off {@link #TOLERANCE} times in a
 *       couple of minutes it ignores them all until its nerve resets. Saved with the mob, so a ring of
 *       flares or a reload doesn't reset it.</li>
 *   <li>A Packleader isn't afraid at all. It walks up and stamps out a flare it can reach (claims
 *       permitting); one it can't reach, it ignores and fights on.</li>
 * </ul>
 */
public class AvoidFlareGoal extends Goal {
    static final int RADIUS = 5;
    /** Back-offs before a Restless stops caring about flares, and how long until its fear comes back. */
    static final int TOLERANCE = 3, NERVE_RESET = 2400;
    private static final String FLINCHES = "allclear_flinches", FLINCH_AT = "allclear_flinch_at";
    private final PathfinderMob mob;
    @Nullable private BlockPos flare;
    private int ticks;
    private int cooldown;

    public AvoidFlareGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean leader() {
        return mob instanceof PackleaderEntity;
    }

    private int flinches() {
        var d = mob.getPersistentData();
        if (mob.level().getGameTime() - d.getLong(FLINCH_AT) > NERVE_RESET) d.putInt(FLINCHES, 0);
        return d.getInt(FLINCHES);
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) { cooldown--; return false; }
        if ((mob.tickCount + mob.getId()) % 20 != 0) return false;
        if (!leader() && flinches() >= TOLERANCE) return false;
        flare = nearestFlare();
        if (flare == null) return false;
        if (leader()) {
            // Only for a flare it can actually get to; otherwise it would stand re-pathing and never fight.
            if (!net.neoforged.neoforge.event.EventHooks.canEntityGrief(mob.level(), mob)) return false;
            Path path = mob.getNavigation().createPath(flare, 1);
            if (path == null || !path.canReach()) { cooldown = 200; return false; }
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return ticks > 0;
    }

    @Override
    public void start() {
        ticks = 60;
        if (leader()) {
            mob.getNavigation().moveTo(flare.getX() + 0.5, flare.getY(), flare.getZ() + 0.5, 1.2);
            return;
        }
        var d = mob.getPersistentData();
        d.putInt(FLINCHES, flinches() + 1);
        d.putLong(FLINCH_AT, mob.level().getGameTime());
        mob.setTarget(null);
        Vec3 away = DefaultRandomPos.getPosAway(mob, 10, 4, Vec3.atCenterOf(flare));
        if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
    }

    @Override
    public void tick() {
        ticks--;
        if (flare == null) return;
        mob.getLookControl().setLookAt(Vec3.atCenterOf(flare));
        if (leader() && mob.distanceToSqr(Vec3.atCenterOf(flare)) < 2.5 * 2.5
                && mob.level().getBlockState(flare).is(StoryItems.FLARE_BLOCK.get())) {
            mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            mob.level().destroyBlock(flare, false, mob);
            mob.level().playSound(null, flare, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.0F, 0.8F);
            ticks = 0;
        }
    }

    @Nullable
    private BlockPos nearestFlare() {
        BlockPos at = mob.blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        int r = leader() ? RADIUS + 3 : RADIUS;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -2, -r), at.offset(r, 2, r))) {
            var s = mob.level().getBlockState(p);
            // B4: a lit flood strip is a flare that doesn't burn out (it drinks power instead).
            if (s.is(StoryItems.FLARE_BLOCK.get()) || (s.is(com.tmac2k.allclear.registry.ModBlocks.FLOOD_STRIP.get()) && s.getValue(com.tmac2k.allclear.block.FloodStripBlock.LIT))) {
                double d = p.distSqr(at);
                if (d < bestD) { bestD = d; best = p.immutable(); }
            }
        }
        return best;
    }

    /** True if a lit flare is within {@code r} blocks of the mob (for goals that must give way to one). */
    public static boolean flareNear(PathfinderMob mob, BlockPos around, int r) {
        for (BlockPos p : BlockPos.betweenClosed(around.offset(-r, -2, -r), around.offset(r, 2, r)))
            if (mob.level().getBlockState(p).is(StoryItems.FLARE_BLOCK.get())) return true;
        return false;
    }
}

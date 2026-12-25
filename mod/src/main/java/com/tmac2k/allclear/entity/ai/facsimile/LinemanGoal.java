package com.tmac2k.allclear.entity.ai.facsimile;

import com.tmac2k.allclear.entity.FacsimileEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * B1: a Lineman ignores players and walks to the relay breaker it was sent to. At the cradle it works on it (sparks,
 * the shoot animation). The relay isn't cut until it is beaten too ({@code FacilityDefenses.overrides}). Shove it off
 * and it walks back; hit it and it doesn't fight back.
 */
public class LinemanGoal extends Goal {
    /** Persistent data: the breaker it was sent to. */
    public static final String BREAKER_TAG = "allclear_breaker";
    /** Persistent data: a place to walk through first, when the way there is longer than one path can see. */
    public static final String VIA_TAG = "allclear_breaker_via";
    /** Persistent data: sent somewhere only to stand (nothing to mend): no sparks, nothing said. */
    public static final String IDLE_TAG = "allclear_breaker_idle";
    /** How close counts as working at the cradle. */
    public static final double WORK_RANGE = 2.0;

    private final FacsimileEntity mob;
    private int repath;

    public LinemanGoal(FacsimileEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    BlockPos breaker() {
        var pd = mob.getPersistentData();
        return pd.contains(BREAKER_TAG) ? BlockPos.of(pd.getLong(BREAKER_TAG)) : null;
    }

    @Override
    public boolean canUse() {
        return mob.getRole() == FacsimileEntity.Role.SQUAD && mob.getKind() == FacsimileEntity.SquadKind.LINEMAN && !mob.isDark() && breaker() != null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        BlockPos b = breaker();
        if (b == null) return;
        var pd = mob.getPersistentData();
        if (pd.contains(VIA_TAG)) {
            BlockPos via = BlockPos.of(pd.getLong(VIA_TAG));
            Vec3 to = Vec3.atBottomCenterOf(via);
            if (mob.position().distanceToSqr(to) > 1.5 * 1.5) {
                mob.getLookControl().setLookAt(to.x, to.y + 1.5, to.z);
                if (--repath <= 0) {
                    repath = 20;
                    mob.getNavigation().moveTo(to.x, to.y, to.z, 1.0);
                }
                return;
            }
            pd.remove(VIA_TAG);
            repath = 0;
        }
        Vec3 at = Vec3.atCenterOf(b);
        mob.getLookControl().setLookAt(at.x, at.y, at.z);
        if (mob.position().distanceToSqr(at) <= (WORK_RANGE + 0.5) * (WORK_RANGE + 0.5)) {
            mob.getNavigation().stop();
            if (mob.tickCount % 10 == 0 && !pd.getBoolean(IDLE_TAG) && mob.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.5, at.z, 5, 0.3, 0.3, 0.3, 0.08);
                mob.playShootAnimation();
                if (mob.tickCount % 40 == 0)
                    for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, mob.getBoundingBox().inflate(32)))
                        com.tmac2k.allclear.story.Thoughts.think(p, com.tmac2k.allclear.sky.Canopy.isOurs(mob) ? "canopy_lineman_first" : "lineman_first");
            }
            return;
        }
        if (--repath <= 0) {
            repath = 20;
            mob.getNavigation().moveTo(at.x, b.getY(), at.z, 1.0);
        }
    }

    /** True when this figure is a Lineman working at {@code breaker}. */
    public static boolean working(FacsimileEntity f, BlockPos breaker) {
        return f.getKind() == FacsimileEntity.SquadKind.LINEMAN && !f.isDark() && f.isAlive()
                && f.position().distanceToSqr(Vec3.atCenterOf(breaker)) <= (WORK_RANGE + 0.5) * (WORK_RANGE + 0.5);
    }
}

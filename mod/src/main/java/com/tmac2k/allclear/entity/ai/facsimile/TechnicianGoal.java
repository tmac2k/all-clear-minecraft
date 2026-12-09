package com.tmac2k.allclear.entity.ai.facsimile;

import com.tmac2k.allclear.block.RelayServicePortBlockEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.story.EngineerCut;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * B8: a technician walks to the service port it was sent to and undoes the feed. Five uninterrupted seconds at the
 * port is one repair. It never breaks or places blocks: walled out, it walks as close as it can and waits there. It
 * ignores players until one hits it; then it fights like any of STEWARD's figures.
 */
public class TechnicianGoal extends Goal {
    /** Persistent data: the port it was sent to. */
    public static final String PORT_TAG = "allclear_port";
    public static final double WORK_RANGE = 2.5;

    private final FacsimileEntity mob;
    private int repath, working;

    public TechnicianGoal(FacsimileEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.TARGET));
    }

    BlockPos port() {
        var pd = mob.getPersistentData();
        return pd.contains(PORT_TAG) ? BlockPos.of(pd.getLong(PORT_TAG)) : null;
    }

    /** Hit by someone: from then on it's a fight, not a repair job. */
    public static boolean provoked(FacsimileEntity f) {
        return f.getLastHurtByMob() != null;
    }

    @Override
    public boolean canUse() {
        return mob.getRole() == FacsimileEntity.Role.SQUAD && mob.getKind() == FacsimileEntity.SquadKind.TECHNICIAN && !mob.isDark()
                && port() != null && !provoked(mob);
    }

    @Override
    public boolean canContinueToUse() {
        return canUse() && mob.level().getBlockEntity(port()) instanceof RelayServicePortBlockEntity be && be.armed;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        working = 0;
    }

    @Override
    public void tick() {
        BlockPos b = port();
        if (b == null) return;
        if (mob.getTarget() != null) mob.setTarget(null);   // a job to do, not a fight
        Vec3 at = Vec3.atCenterOf(b);
        mob.getLookControl().setLookAt(at.x, at.y, at.z);
        if (mob.position().distanceToSqr(at) <= WORK_RANGE * WORK_RANGE) {
            mob.getNavigation().stop();
            working++;
            if (mob.level() instanceof ServerLevel sl) {
                if (working % 10 == 0) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.5, at.z, 4, 0.3, 0.3, 0.3, 0.06);
                    mob.playShootAnimation();
                }
                if (working >= EngineerCut.REPAIR_TICKS && sl.getBlockEntity(b) instanceof RelayServicePortBlockEntity be && be.armed) {
                    working = 0;
                    EngineerCut.repair(sl, be, sl.getGameTime());
                }
            }
            return;
        }
        working = 0;
        if (--repath <= 0) {
            // A partial path walks it to the nearest reachable spot: with the port walled in, it waits at the wall.
            repath = 20;
            mob.getNavigation().moveTo(at.x, b.getY(), at.z, 1.0);
        }
    }
}

package com.tmac2k.allclear.entity.ai.facsimile;

import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.story.StewardOffer;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

/**
 * D1: STEWARD's watcher holds its post on the base's roof. It turns to watch the nearest player within 16 blocks and
 * otherwise faces out from the beacon. Running ahead of the settler goals, it holds the move and look flags, so they
 * step aside.
 */
public class WatchPostGoal extends Goal {
    private final FacsimileEntity mob;

    public WatchPostGoal(FacsimileEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        return StewardOffer.isWatcher(mob) && mob.getHome() != null && mob.getTarget() == null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        BlockPos post = mob.getHome();
        if (post == null) return;
        if (mob.distanceToSqr(post.getX() + 0.5, post.getY(), post.getZ() + 0.5) > 1.5 * 1.5) {
            if (mob.getNavigation().isDone()) mob.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.7);
            return;
        }
        mob.getNavigation().stop();
        Player p = mob.level().getNearestPlayer(mob, 16);
        if (p != null) mob.getLookControl().setLookAt(p, 10F, 10F);
        else {
            BlockPos base = BlockPos.of(mob.getPersistentData().getLong(StewardOffer.WATCHER_BASE));
            double dx = mob.getX() - (base.getX() + 0.5), dz = mob.getZ() - (base.getZ() + 0.5);
            mob.getLookControl().setLookAt(mob.getX() + dx * 4, mob.getEyeY(), mob.getZ() + dz * 4);
        }
    }
}

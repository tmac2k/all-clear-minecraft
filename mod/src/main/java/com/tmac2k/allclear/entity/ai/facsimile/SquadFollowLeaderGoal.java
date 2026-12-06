package com.tmac2k.allclear.entity.ai.facsimile;

import com.tmac2k.allclear.entity.FacsimileEntity;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * F6: out of combat a squad moves as one. The member with the lowest UUID in a group is the leader
 * and wanders; everyone else keeps to a slot in a loose wedge behind it.
 */
public class SquadFollowLeaderGoal extends Goal {
    private static final double GROUP_RANGE = 16.0;

    private final FacsimileEntity mob;
    @Nullable private FacsimileEntity leader;
    private int slot;
    private int repathTicks;

    public SquadFollowLeaderGoal(FacsimileEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (mob.getRole() != FacsimileEntity.Role.SQUAD || mob.isDark() || mob.getTarget() != null) return false;
        if (mob.tickCount % 20 != 0) return false;
        List<FacsimileEntity> squad = new java.util.ArrayList<>(mob.nearbySquad(GROUP_RANGE));
        squad.add(mob);
        squad.sort(Comparator.comparing(FacsimileEntity::getUUID));
        FacsimileEntity first = squad.get(0);
        if (first == mob) return false; // I lead: wander normally
        leader = first;
        slot = squad.indexOf(mob);
        return mob.distanceToSqr(slotPos()) > 4.0;
    }

    @Override
    public boolean canContinueToUse() {
        return leader != null && leader.isAlive() && !leader.isDark() && mob.getTarget() == null
                && mob.getRole() == FacsimileEntity.Role.SQUAD && !mob.isDark()
                && mob.distanceToSqr(slotPos()) > 1.5;
    }

    @Override
    public void start() {
        repathTicks = 0;
    }

    @Override
    public void tick() {
        if (--repathTicks <= 0 && leader != null) {
            repathTicks = 10;
            Vec3 pos = slotPos();
            double speed = mob.distanceToSqr(pos) > 64 ? 1.1 : 0.8;
            mob.getNavigation().moveTo(pos.x, pos.y, pos.z, speed);
        }
    }

    @Override
    public void stop() {
        leader = null;
        mob.getNavigation().stop();
    }

    /** Slot n in a wedge behind the leader: alternate sides, two blocks further back per row. */
    private Vec3 slotPos() {
        if (leader == null) return mob.position();
        Vec3 back = Vec3.directionFromRotation(0F, leader.getYRot()).scale(-1);
        Vec3 side = new Vec3(-back.z, 0, back.x);
        int row = (slot + 1) / 2;
        int sign = slot % 2 == 0 ? 1 : -1;
        return leader.position().add(back.scale(2.0 * row)).add(side.scale(1.8 * row * sign));
    }
}

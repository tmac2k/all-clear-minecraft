package com.tmac2k.allclear.entity.ai;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.StoryEvents;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * B4: a Burrower sent at a loud machine knocks loose what feeds it: up to {@link #PER_NIGHT} blocks a night tagged
 * {@code allclear:machine_links} (pipes, cables, belts, shafts) next to the machine, dropped as items, never the machine
 * itself, and only where the claims let it ({@link BurrowGoal#mayBreakAt}).
 */
public class SabotageGoal extends Goal {
    public static final TagKey<Block> MACHINE_LINKS = TagKey.create(Registries.BLOCK, AllClear.id("machine_links"));
    public static final int PER_NIGHT = 2;
    static final String COUNT_TAG = "allclear_sabotaged", DAY_TAG = "allclear_sabotage_day";

    private final com.tmac2k.allclear.entity.RestlessEntity mob;
    private BlockPos link;
    private int ticks;

    public SabotageGoal(com.tmac2k.allclear.entity.RestlessEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    BlockPos machine() {
        var pd = mob.getPersistentData();
        return pd.contains(StoryEvents.MACHINE_TARGET_TAG) ? BlockPos.of(pd.getLong(StoryEvents.MACHINE_TARGET_TAG)) : null;
    }

    int tonight() {
        var pd = mob.getPersistentData();
        long day = mob.level().getDayTime() / 24000L;
        if (pd.getLong(DAY_TAG) != day) {
            pd.putLong(DAY_TAG, day);
            pd.putInt(COUNT_TAG, 0);
        }
        return pd.getInt(COUNT_TAG);
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || !(mob.level() instanceof ServerLevel)) return false;
        BlockPos m = machine();
        if (m == null || tonight() >= PER_NIGHT || mob.tickCount % 20 != 0) return false;
        link = findLink(mob.level(), m);
        return link != null;
    }

    /** A machine link touching the machine, or one block further along. */
    static BlockPos findLink(net.minecraft.world.level.Level level, BlockPos m) {
        for (BlockPos p : BlockPos.betweenClosed(m.offset(-2, -1, -2), m.offset(2, 1, 2)))
            if (!p.equals(m) && level.getBlockState(p).is(MACHINE_LINKS)) return p.immutable();
        return null;
    }

    @Override
    public boolean canContinueToUse() {
        return link != null && ticks < 200 && mob.getTarget() == null && mob.level().getBlockState(link).is(MACHINE_LINKS);
    }

    @Override
    public void start() {
        ticks = 0;
        mob.getNavigation().moveTo(link.getX() + 0.5, link.getY(), link.getZ() + 0.5, 1.1);
    }

    @Override
    public void tick() {
        ticks++;
        mob.getLookControl().setLookAt(Vec3.atCenterOf(link));
        if (mob.position().distanceToSqr(Vec3.atCenterOf(link)) > 3.5 * 3.5) {
            if (ticks % 20 == 0) mob.getNavigation().moveTo(link.getX() + 0.5, link.getY(), link.getZ() + 0.5, 1.1);
            return;
        }
        mob.getNavigation().stop();
        if (ticks % 10 == 0) mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (ticks >= 40 && BurrowGoal.mayBreakAt(mob, link) && net.neoforged.neoforge.event.EventHooks.canEntityGrief(mob.level(), mob)) {
            mob.level().destroyBlock(link, true, mob);
            mob.getPersistentData().putInt(COUNT_TAG, tonight() + 1);
            link = null;
        }
    }
}

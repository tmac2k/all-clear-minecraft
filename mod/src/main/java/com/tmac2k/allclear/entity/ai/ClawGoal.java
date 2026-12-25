package com.tmac2k.allclear.entity.ai;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.PackleaderEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.story.Shelter;
import com.tmac2k.allclear.world.HuntNight;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Game plan 1.4: a Restless that has a player's scent but no way to reach them claws through what's in
 * between. Soft walls (dirt, sand, leaves, wool, panes) go in seconds, doors in a few more, and wood
 * holds for about twenty-five ({@link Shelter#clawTicks}): wood buys minutes against a pack, not the
 * night. Stone, glass blocks and hull plate hold for good. A Packleader claws twice as fast. Every few
 * seconds of clawing calls the rest of the pack to the wall, so a siege grows the longer it lasts.
 *
 * <p>On a hunt night (probe nights included) a Packleader with nothing soft to get through rakes the stone
 * anyway: it leaves claw cracks ({@link Cracks}) that stay until dawn, and the stone still holds.
 *
 * <p>It picks the block actually in the way (nearest the line from it to its target), and respects
 * claim protection and the mobGriefing rule through NeoForge's griefing check.
 */
public class ClawGoal extends Goal {
    private static final int SEARCH = 5;
    /** Clawing this long calls the pack (ticks). */
    private static final int CALL_EVERY = 100;

    /** How long a Packleader rakes one stone block on a hunt night (ticks), and the deepest crack it leaves (of 9). */
    static final int SCRATCH_TICKS = 160, SCRATCH_STAGE = 6;

    private final Mob mob;
    @Nullable private BlockPos wall;
    /** Raking stone on a hunt night: cracks, never a hole. */
    private boolean scratching;
    private int progress, needed;
    private int cooldown;
    private int nextCheck;
    /** Ticks spent walking toward the wall without reaching it; past {@link #GIVE_UP} it tries another. */
    private int approachTicks;
    /** Close enough to claw, as of its last tick. */
    private boolean atWall;
    static final int GIVE_UP = 200;
    /** Ticks without getting any nearer the wall that say the same sooner: up the lander's side after a block under it, say. */
    static final int NO_NEARER = 60;
    /** The nearest it has been to the wall on this approach (squared), and when. */
    private double nearest;
    private int nearestAt;

    public ClawGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) { cooldown--; return false; }
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || mob.distanceToSqr(target) > 20 * 20) return false;
        if (mob.tickCount < nextCheck) return false;
        nextCheck = mob.tickCount + 10;
        if (!mob.onGround() && !mob.isInLiquid()) return false;   // no path can be made from mid-air: that says nothing about the walls
        Path path = mob.getNavigation().createPath(target, 0);
        if (path != null && path.canReach()) return false;
        scratching = false;
        wall = findWall(target, (p, s) -> Shelter.clawable(mob.level(), p, s));
        // On a hunt night (and so on a probe night) a Packleader with nothing soft to claw rakes the stone
        // instead: it leaves cracks the player can see, and the stone holds.
        if (wall == null && mob instanceof PackleaderEntity && HuntNight.isActive(mob.level())) {
            scratching = true;
            wall = findWall(target, (p, s) -> scratchable(mob.level(), p, s));
            scratching = wall != null;
        }
        if (wall != null && !net.neoforged.neoforge.event.EventHooks.canEntityGrief(mob.level(), mob)) wall = null;
        if (wall == null) cooldown = 40;
        return wall != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (wall == null || mob.getTarget() == null || !mob.getTarget().isAlive()) return false;
        BlockState s = mob.level().getBlockState(wall);
        if (scratching) return progress < SCRATCH_TICKS && scratchable(mob.level(), wall, s) && HuntNight.isActive(mob.level());
        return Shelter.clawable(mob.level(), wall, s);
    }

    /** Stone and the like: what a claw can mark but never get through (pickaxe blocks that aren't clawable). */
    static boolean scratchable(Level level, BlockPos p, BlockState s) {
        return !s.isAir() && !Shelter.clawable(level, p, s) && s.is(BlockTags.MINEABLE_WITH_PICKAXE)
                && s.getDestroySpeed(level, p) >= 0 && !s.hasBlockEntity() && s.isCollisionShapeFullBlock(level, p);
    }

    @Override
    public void start() {
        progress = 0;
        approachTicks = nearestAt = 0;
        nearest = Double.MAX_VALUE;
        BlockState s = mob.level().getBlockState(wall);
        needed = scratching ? SCRATCH_TICKS : Shelter.clawTicks(mob.level(), wall, s);
        if (mob instanceof PackleaderEntity && !scratching) needed /= 2;
        moveToWall();
    }

    @Override
    public void stop() {
        if (wall != null && !scratching) mob.level().destroyBlockProgress(mob.getId(), wall, -1);
        if (mob instanceof RestlessEntity r) r.standStill();   // or it goes on pushing at where the wall was
        atWall = false;
        if (scratching) cooldown = 60;   // done marking this block: look again in a while, maybe somewhere else
        wall = null;
        scratching = false;
        progress = 0;
    }

    /** Clawing, not walking to the wall. */
    public boolean digging() {
        return wall != null && atWall;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (wall == null) return;
        mob.getLookControl().setLookAt(wall.getX() + 0.5, wall.getY() + 0.5, wall.getZ() + 0.5);
        double d = mob.distanceToSqr(wall.getX() + 0.5, wall.getY() + 0.5, wall.getZ() + 0.5);
        atWall = d <= 2.6 * 2.6;
        if (!atWall) {
            if (d < nearest - 1) { nearest = d; nearestAt = approachTicks; }
            if (++approachTicks > GIVE_UP || approachTicks - nearestAt > NO_NEARER) {   // can't get there (say, a dirt floor inside a stone hut): give up for a while
                if (!scratching) mob.level().destroyBlockProgress(mob.getId(), wall, -1);
                wall = null;
                cooldown = 100;
                return;
            }
            if (mob.getNavigation().isDone()) moveToWall();
            return;
        }
        mob.getNavigation().stop();
        progress++;
        if (progress % 12 == 0) {
            mob.swing(InteractionHand.MAIN_HAND);
            mob.level().playSound(null, wall, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.6F, 1.3F + mob.getRandom().nextFloat() * 0.3F);
        }
        if (progress % CALL_EVERY == 0) callPack();
        if (scratching) {
            // Cracks only: they deepen to SCRATCH_STAGE and stay till dawn, and the stone never gives.
            if (mob.level() instanceof ServerLevel sl && progress % 20 == 0) Cracks.mark(sl, wall, progress * SCRATCH_STAGE / SCRATCH_TICKS);
            return;
        }
        mob.level().destroyBlockProgress(mob.getId(), wall, progress * 10 / Math.max(1, needed));
        if (progress >= needed) {
            BlockState was = mob.level().getBlockState(wall);
            mob.level().destroyBlock(wall, false, mob);
            mob.level().levelEvent(2001, wall, net.minecraft.world.level.block.Block.getId(was));
            if (mob.level() instanceof ServerLevel sl) com.tmac2k.allclear.story.StoryEvents.onClawedThrough(sl, wall);
            wall = null;
        }
    }

    /** The scraping carries: every Restless nearby without a target comes to help. */
    private void callPack() {
        for (RestlessEntity other : mob.level().getEntitiesOfClass(RestlessEntity.class, mob.getBoundingBox().inflate(24, 8, 24))) {
            if (other != mob && other.getTarget() == null) other.hearNoise(wall, false);
        }
    }

    private void moveToWall() {
        if (wall != null) mob.getNavigation().moveTo(wall.getX() + 0.5, wall.getY(), wall.getZ() + 0.5, 1.0);
    }

    /**
     * The block in the way: of everything clawable near the target, the one closest to the straight
     * line from this Restless to its target (ties go to softer, then nearer the target).
     */
    @Nullable
    private BlockPos findWall(LivingEntity target, java.util.function.BiPredicate<BlockPos, BlockState> candidate) {
        BlockPos t = target.blockPosition();
        Vec3 from = mob.position().add(0, 1, 0), to = target.position().add(0, 1, 0);
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(t.offset(-SEARCH, -2, -SEARCH), t.offset(SEARCH, 3, SEARCH))) {
            BlockState s = mob.level().getBlockState(p);
            if (!candidate.test(p, s)) continue;
            double line = distanceToSegment(Vec3.atCenterOf(p), from, to);
            if (line > 2.5) continue;   // not between us
            double score = line * 4 + p.distSqr(t) * 0.25 + (scratching ? 0 : Shelter.clawTicks(mob.level(), p, s) / 100.0);
            if (score < bestScore) { bestScore = score; best = p.immutable(); }
        }
        return best;
    }

    /**
     * Claw cracks left on stone on a hunt night, kept until dawn. The client forgets a block's crack after
     * 400 ticks without an update, so every crack is re-sent every ten seconds, under an id of its own
     * (negative, so it never clashes with an entity's) rather than the Packleader's.
     */
    @EventBusSubscriber(modid = AllClear.MODID)
    public static final class Cracks {
        private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> MARKS = new HashMap<>();
        private static final int REFRESH = 200;

        private Cracks() {}

        static int id(BlockPos p) {
            return -1 - (int) (p.asLong() & 0x3FFFFFFF);
        }

        static void mark(ServerLevel level, BlockPos pos, int stage) {
            Map<BlockPos, Integer> marks = MARKS.computeIfAbsent(level.dimension(), k -> new HashMap<>());
            int deepest = Math.max(stage, marks.getOrDefault(pos, 0));
            marks.put(pos.immutable(), deepest);
            level.destroyBlockProgress(id(pos), pos, deepest);
        }

        /** Cracks standing in this level (for tests). */
        public static int count(ServerLevel level) {
            return MARKS.getOrDefault(level.dimension(), Map.of()).size();
        }

        @SubscribeEvent
        public static void onLevelTick(LevelTickEvent.Post event) {
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            Map<BlockPos, Integer> marks = MARKS.get(level.dimension());
            if (marks == null || marks.isEmpty() || level.getGameTime() % REFRESH != 0) return;
            boolean dawn = !HuntNight.isActive(level);
            for (var it = marks.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                BlockPos p = e.getKey();
                if (dawn || !scratchable(level, p, level.getBlockState(p))) {
                    level.destroyBlockProgress(id(p), p, -1);
                    it.remove();
                } else if (level.isLoaded(p)) {
                    level.destroyBlockProgress(id(p), p, e.getValue());
                }
            }
        }

        @SubscribeEvent
        public static void onStopping(ServerStoppingEvent event) {
            MARKS.clear();
        }
    }

    static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len = ab.lengthSqr();
        double t = len == 0 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len));
        return p.distanceTo(a.add(ab.scale(t)));
    }
}

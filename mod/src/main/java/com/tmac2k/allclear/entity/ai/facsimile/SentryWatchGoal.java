package com.tmac2k.allclear.entity.ai.facsimile;

import com.tmac2k.allclear.entity.FacsimileEntity;
import java.util.EnumSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * F5: a sentry stands at its post (its home point) and slowly sweeps its gaze left and right. A
 * player inside its sight cone (within {@link #CONE_HALF_ANGLE} degrees of where it is looking,
 * {@link #SIGHT_RANGE} blocks, {@link #SNEAK_SIGHT_RANGE} if sneaking, clear line of sight) raises
 * the alarm: a loud chime, a warning on screen, nearby sentries turn to look and squad members
 * attack. Behind it or outside the cone, you can walk right past.
 */
public class SentryWatchGoal extends Goal {
    public static final float CONE_HALF_ANGLE = 40F;
    public static final double SIGHT_RANGE = 16.0;
    public static final double SNEAK_SIGHT_RANGE = 8.0;
    /** How far the gaze sweeps either side of the post's facing (degrees), and how long a sweep takes. */
    private static final float SWEEP = 50F;
    private static final int SWEEP_PERIOD = 160;
    /** Don't sound the alarm again for this long (10 seconds). */
    private static final int ALARM_COOLDOWN = 200;
    private static final double ALERT_RANGE = 32.0;

    private final FacsimileEntity mob;
    private int cooldown;
    private int stareTicks;
    private Player staringAt;

    public SentryWatchGoal(FacsimileEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return mob.getRole() == FacsimileEntity.Role.SENTRY && !mob.isDark();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (cooldown > 0) cooldown--;
        if (attackCooldown > 0) attackCooldown--;

        // Hit by a player: the nearest squad member within reach is sent after them, and an alerted watcher hunts them.
        if (mob.getLastHurtByMob() instanceof Player attacker && mob.getLastHurtByMobTimestamp() != lastHurtSeen) {
            lastHurtSeen = mob.getLastHurtByMobTimestamp();
            if (huntable(attacker)) {
                prey = attacker;
                callSquad(attacker);
            }
        }

        // C7: an alerted watcher (hit, seen you too long, or STEWARD's fight on) leaves its post: it hunts whoever
        // set it off, and walks a short beat round the post when there's no one to hunt.
        if (mob.isWatcher() && mob.isAlerted()) {
            if (prey != null && (!huntable(prey) || mob.distanceToSqr(prey) > HUNT_RANGE * HUNT_RANGE)) prey = null;
            if (prey != null) hunt(prey);
            else patrol();
            return;
        }
        prey = null;

        // Back to the post if pushed off it.
        BlockPos post = mob.getHome();
        if (post != null && mob.distanceToSqr(Vec3.atBottomCenterOf(post)) > 2.25) {
            if (mob.getNavigation().isDone()) {
                mob.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.7);
            }
            return;
        }
        mob.getNavigation().stop();
        mob.setYRot(mob.getPostYaw());
        mob.setYBodyRot(mob.getPostYaw());

        if (stareTicks > 0 && staringAt != null && staringAt.isAlive()) {
            stareTicks--;
            mob.getLookControl().setLookAt(staringAt, 30F, 30F);
            return;
        }

        // C7: a watcher in STEWARD's facility already knows you're there. Its head follows you; linger close in its
        // sight for three seconds (H1) and it rings after all, calls two of STEWARD's figures and comes for you.
        if (mob.isWatcher()) {
            if ((mob.tickCount + mob.getId()) % 5 == 0) watching = watched();
            if (watching != null && watching.isAlive() && mob.distanceToSqr(watching) < WATCH_RANGE * WATCH_RANGE) {
                mob.getLookControl().setLookAt(watching, 20F, 20F);
                // B3: once the Facility is alert, anywhere in the cone, and a second is enough.
                boolean alert = com.tmac2k.allclear.story.FacilityAlert.level() >= 1;
                boolean sees = (alert || mob.distanceToSqr(watching) < STARE_RANGE * STARE_RANGE) && canSee(watching, mob.getYHeadRot());
                if (sees && mob.level() instanceof net.minecraft.server.level.ServerLevel sl) com.tmac2k.allclear.story.FacilityAlert.seen(sl);
                if (sees) {
                    if (++seenTicks >= (alert ? 20 : STARE_TICKS) + (com.tmac2k.allclear.story.SuitAbilities.misread(watching) ? com.tmac2k.allclear.story.SuitAbilities.MISREAD_TICKS : 0) && cooldown == 0) {
                        seenTicks = 0;
                        raiseAlarm(watching);
                        callFigures(watching, 2);
                        mob.alert(20 * 60);
                        prey = watching;
                    }
                } else seenTicks = 0;
                return;
            }
            seenTicks = 0;
        }

        // Sweep the gaze.
        float offset = SWEEP * Mth.sin((mob.tickCount + mob.getId() * 7) * Mth.TWO_PI / SWEEP_PERIOD);
        float yaw = mob.getPostYaw() + offset;
        Vec3 dir = Vec3.directionFromRotation(0F, yaw);
        mob.getLookControl().setLookAt(mob.getX() + dir.x * 8, mob.getEyeY(), mob.getZ() + dir.z * 8);

        if (mob.tickCount % 5 == 0 && cooldown == 0 && !mob.isWatcher()) {
            for (Player player : mob.level().getEntitiesOfClass(Player.class,
                    mob.getBoundingBox().inflate(SIGHT_RANGE))) {
                if (canSee(player, mob.getYHeadRot())) {
                    raiseAlarm(player);
                    break;
                }
            }
        }
    }

    /** How near a player must be for a watcher's head to follow them. */
    public static final double WATCH_RANGE = 10.0;
    /** H1: a player this close in a watcher's sight for {@link #STARE_TICKS} sets it off. */
    public static final double STARE_RANGE = 6.0;
    public static final int STARE_TICKS = 60;
    /** How far an alerted watcher chases, and how far a hit sentry reaches for squad help. */
    public static final double HUNT_RANGE = 32.0, SQUAD_HELP_RANGE = 24.0;

    private int patrolWait;
    private Player watching;
    private int seenTicks;
    private int attackCooldown;
    private int lastHurtSeen;
    private Player prey;

    /** A player a sentry can go after: alive, playing (not creative or spectator), in this level. */
    private boolean huntable(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.getAbilities().instabuild && p.level() == mob.level();
    }

    /** Goes for the player: runs at them and strikes when in reach. */
    private void hunt(Player p) {
        mob.getLookControl().setLookAt(p, 30F, 30F);
        double reach = mob.getBbWidth() * 2F * mob.getBbWidth() * 2F + p.getBbWidth() + 1.5;
        if (mob.distanceToSqr(p) <= reach) {
            mob.getNavigation().stop();
            if (attackCooldown == 0 && mob.hasLineOfSight(p)) {
                mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                mob.doHurtTarget(p);
                attackCooldown = 20;
            }
        } else if ((mob.tickCount & 7) == 0 || mob.getNavigation().isDone()) {
            mob.getNavigation().moveTo(p, 0.95);
        }
    }

    /** Hit: the nearest squad member within {@link #SQUAD_HELP_RANGE} of the attacker that isn't busy goes for them. */
    private void callSquad(Player attacker) {
        FacsimileEntity best = null;
        double bestD = SQUAD_HELP_RANGE * SQUAD_HELP_RANGE;
        for (FacsimileEntity f : mob.level().getEntitiesOfClass(FacsimileEntity.class, attacker.getBoundingBox().inflate(SQUAD_HELP_RANGE),
                f -> f != mob && !f.isDark() && f.getRole() == FacsimileEntity.Role.SQUAD && f.getTarget() == null)) {
            double d = f.distanceToSqr(attacker);
            if (d < bestD) { best = f; bestD = d; }
        }
        if (best != null) best.setTarget(attacker);
    }

    /**
     * H1: STEWARD answers its watcher with {@code count} of its figures: android hunters stepping out beside the
     * sentry, set on the player. No more than {@link #CALLED_CAP} called ones within {@link #CALLED_CAP_RANGE} blocks
     * at once (design review P1: several watchers no longer pile them up); idle ones go (see FacsimileEntity).
     */
    private void callFigures(Player player, int count) {
        if (!(mob.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        int already = level.getEntitiesOfClass(FacsimileEntity.class, mob.getBoundingBox().inflate(CALLED_CAP_RANGE),
                f -> f.isAlive() && f.getPersistentData().getBoolean(CALLED_TAG)).size();
        for (int i = 0; i < count && already + i < CALLED_CAP; i++) {
            Vec3 at = net.minecraft.world.entity.ai.util.LandRandomPos.getPos(mob, 4, 2);
            if (at == null) at = mob.position();
            FacsimileEntity f = com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get().create(level);
            if (f == null) return;
            f.moveTo(at.x, at.y, at.z, mob.getRandom().nextFloat() * 360F, 0F);
            f.setVariant(FacsimileEntity.Variant.ANDROID);
            f.setRole(FacsimileEntity.Role.SQUAD);
            f.setFaceOpen(true);
            f.getPersistentData().putBoolean(CALLED_TAG, true);
            level.addFreshEntity(f);
            f.setTarget(player);
        }
    }

    /** Marks a figure a watcher called in. */
    public static final String CALLED_TAG = "allclear_sentry_called";
    /** At most this many called figures within this range of a watcher; one idle this long without a target goes. */
    public static final int CALLED_CAP = 6, CALLED_IDLE_TICKS = 2400;
    public static final double CALLED_CAP_RANGE = 96.0;

    /** The nearest player a watcher can see within {@link #WATCH_RANGE}, or null. */
    public Player watched() {
        Player best = null;
        double bestD = WATCH_RANGE * WATCH_RANGE;
        for (Player p : mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(WATCH_RANGE))) {
            if (p.isSpectator() || !p.isAlive() || p.isInvisible()) continue;
            double d = mob.distanceToSqr(p);
            if (d < bestD && mob.hasLineOfSight(p)) { best = p; bestD = d; }
        }
        return best;
    }

    /** Post, a spot a few blocks off it, a pause, back to the post, a pause, another spot. */
    private void patrol() {
        if (!mob.getNavigation().isDone()) return;
        Player near = watched();
        if (near != null) mob.getLookControl().setLookAt(near, 20F, 20F);
        if (patrolWait-- > 0) return;
        patrolWait = 30 + mob.getRandom().nextInt(30);
        BlockPos post = mob.getHome() != null ? mob.getHome() : mob.blockPosition();
        Vec3 home = Vec3.atBottomCenterOf(post);
        if (mob.distanceToSqr(home) < 4) {
            Vec3 to = net.minecraft.world.entity.ai.util.LandRandomPos.getPos(mob, 6, 2);
            if (to != null && to.distanceToSqr(home) <= 49) mob.getNavigation().moveTo(to.x, to.y, to.z, 0.6);
        } else {
            mob.getNavigation().moveTo(home.x, home.y, home.z, 0.6);
        }
    }

    /** Is the player inside the cone around {@code lookYaw}, in range and in clear view? */
    public boolean canSee(Player player, float lookYaw) {
        if (player.getAbilities().instabuild || player.isSpectator() || !player.isAlive() || player.isInvisible()) return false;
        double range = player.isCrouching() ? SNEAK_SIGHT_RANGE : SIGHT_RANGE;
        if (mob.distanceToSqr(player) > range * range) return false;
        Vec3 to = player.getEyePosition().subtract(mob.getEyePosition());
        float toYaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90F;
        if (Math.abs(Mth.wrapDegrees(toYaw - lookYaw)) > CONE_HALF_ANGLE) return false;
        return mob.hasLineOfSight(player);
    }

    private void raiseAlarm(Player player) {
        if (mob.isWatcher() && mob.level() instanceof net.minecraft.server.level.ServerLevel sl)
            com.tmac2k.allclear.story.FacilityAlert.raise(sl, player.blockPosition(), "watcher");   // B3
        cooldown = ALARM_COOLDOWN;
        stareTicks = 60;
        staringAt = player;
        mob.level().playSound(null, mob.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 2.0F, 1.6F);
        mob.level().playSound(null, mob.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.5F, 2.0F);
        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("message.allclear.sentry_alarm")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
        }
        for (FacsimileEntity other : mob.level().getEntitiesOfClass(FacsimileEntity.class,
                mob.getBoundingBox().inflate(ALERT_RANGE), f -> f != mob && !f.isDark())) {
            if (other.getRole() == FacsimileEntity.Role.SQUAD) {
                if (other.getTarget() == null) other.setTarget(player);
            } else if (other.getRole() == FacsimileEntity.Role.SENTRY) {
                other.getLookControl().setLookAt(player, 30F, 30F);
            }
        }
    }
}

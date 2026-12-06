package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fun review P1-11: the Thrower. It hangs back {@link #KEEP_MIN}-{@link #KEEP_MAX} blocks off, scoops a
 * clod and lobs it ({@link ClodEntity}: 3 damage, knocks out panes, and one torch a night). The scoop is a {@link #WINDUP}-tick
 * tell: it stops, rears and grits fly. It throws only along a clear arc ({@link #canLob}): over an open wall,
 * yes; under a roof, never. It doesn't claw or bite. Same model, a clay-brown tint.
 */
public class ThrowerEntity extends RestlessEntity {
    public static final double KEEP_MIN = 8, KEEP_MAX = 14;
    static final double THROW_MIN = 6, THROW_MAX = 16;
    public static final int WINDUP = 15;
    /** The lob tops out this far above the higher of its eyes and the target's. */
    static final double ARC = 2.5;
    static final double GRAVITY = 0.03;

    private int throwsMade;

    public ThrowerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 8;
    }

    public static AttributeSupplier.Builder createThrowerAttributes() {
        return RestlessEntity.createAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.29)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.SCALE, 0.95);
    }

    @Override
    protected void addAttackGoals() {
        goalSelector.addGoal(2, new ThrowGoal(this));
    }

    @Override
    public int tint() {
        return 0xFFC9A27E;
    }

    /** Clods thrown so far (for tests). */
    public int throwsMade() {
        return throwsMade;
    }

    /** The night (day number) it last knocked a torch down: one a night. */
    private long torchNight = -1;

    /** Hasn't knocked a torch down tonight yet. */
    public boolean mayKnockTorch() {
        return torchNight != level().getDayTime() / 24000L;
    }

    void knockedTorch() {
        torchNight = level().getDayTime() / 24000L;
    }

    private Vec3 apex(LivingEntity target) {
        Vec3 from = getEyePosition(), to = target.getEyePosition();
        return new Vec3((from.x + to.x) / 2, Math.max(from.y, to.y) + ARC, (from.z + to.z) / 2);
    }

    private boolean clear(Vec3 a, Vec3 b) {
        return level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** A clear lob: open air from its hand up to the top of the arc, and down from there to the target. A roof breaks it. */
    public boolean canLob(LivingEntity target) {
        Vec3 top = apex(target);
        return clear(getEyePosition(), top) && clear(top, target.getEyePosition());
    }

    private BlockState clodBlock() {
        return getBlockStateOn().is(BlockTags.BASE_STONE_OVERWORLD) || getBlockStateOn().is(Blocks.COBBLESTONE)
                ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.DIRT.defaultBlockState();
    }

    void telegraph(boolean start) {
        if (!(level() instanceof ServerLevel sl)) return;
        if (start) {
            triggerAnim("attack", "attack");
            playSound(ModSounds.RESTLESS_LUNGE.get(), 1.0F, 0.55F);
        }
        Vec3 hand = position().add(getLookAngle().scale(0.4)).add(0, getBbHeight() * 0.6, 0);
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, clodBlock()), hand.x, hand.y, hand.z, 4, 0.2, 0.2, 0.2, 0.05);
    }

    /** Lobs a clod along the arc {@link #canLob} checked: up to the apex, down onto the target. */
    void throwClod(LivingEntity target) {
        ClodEntity clod = new ClodEntity(level(), this);
        if (clodBlock().is(Blocks.COBBLESTONE)) clod.setItem(new ItemStack(Items.COBBLESTONE));
        Vec3 top = apex(target);
        double dx = target.getX() - clod.getX(), dz = target.getZ() - clod.getZ();
        double h = Math.max(0.5, Math.sqrt(dx * dx + dz * dz));
        double up = Math.max(0.5, top.y - clod.getY()), down = Math.max(0.5, top.y - target.getY(0.5));
        double vy = Math.sqrt(2 * GRAVITY * up);
        double ticks = vy / GRAVITY + Math.sqrt(2 * down / GRAVITY);
        double vx = h / ticks / Math.max(0.6, 1 - 0.005 * ticks);   // the air drags it a little
        double spread = 0.02;
        clod.setDeltaMovement(dx / h * vx + getRandom().triangle(0, spread), vy, dz / h * vx + getRandom().triangle(0, spread));
        level().addFreshEntity(clod);
        playSound(SoundEvents.SNOWBALL_THROW, 1.0F, 0.5F);
        throwsMade++;
    }

    /** Keep the distance, wind up, lob. */
    static final class ThrowGoal extends Goal {
        private final ThrowerEntity mob;
        private int windup, cooldown, repath;

        ThrowGoal(ThrowerEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = mob.getTarget();
            return t != null && t.isAlive() && mob.distanceToSqr(t) < 32 * 32 && !mob.isBroken();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            windup = 0;
            mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity t = mob.getTarget();
            if (t == null) return;
            mob.getLookControl().setLookAt(t, 30.0F, 30.0F);
            if (cooldown > 0) cooldown--;
            if (windup > 0) {
                mob.getNavigation().stop();
                windup--;
                if (windup % 3 == 0) mob.telegraph(false);
                if (windup == 0) {
                    if (mob.canLob(t)) mob.throwClod(t);   // lost the arc mid wind-up: it holds the clod
                    cooldown = 40 + mob.getRandom().nextInt(20);
                }
                return;
            }
            double d = mob.distanceTo(t);
            boolean arc = mob.canLob(t);
            if (d < KEEP_MIN) {
                if (--repath <= 0) {
                    repath = 10;
                    Vec3 away = mob.position().subtract(t.position()).multiply(1, 0, 1);
                    away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
                    Vec3 to = mob.position().add(away.scale(6));
                    mob.headFor(to.x, to.y, to.z, 1.2);
                }
            } else if (d > KEEP_MAX || !arc) {
                // Too far, or no clear arc from here: close in (it climbs, and may find one from a wall top).
                if (--repath <= 0) {
                    repath = 10;
                    mob.getNavigation().moveTo(t, 1.0);
                }
            } else {
                mob.getNavigation().stop();
            }
            if (cooldown == 0 && arc && d >= THROW_MIN && d <= THROW_MAX) {
                windup = WINDUP;
                mob.telegraph(true);
            }
        }
    }
}

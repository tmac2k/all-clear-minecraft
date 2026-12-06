package com.tmac2k.allclear.entity;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Game plan 8.3, Adam: the first finished new human, a Blank that came out right. He wakes in the growth
 * chambers the first time someone walks in ({@link com.tmac2k.allclear.story.Adam#onGrowth}), once per facility.
 * Passive: he trails whoever is near at a few blocks' distance and flinches when they come too close or too fast.
 * Use him to hear him talk; sneak and use him to take him with you (he follows like the crew) or leave him where
 * he stands.
 *
 * <p>Nothing in the world can hurt him but a player's own hand. Only a direct main-hand melee hit counts (no
 * arrows, sweeps, explosions, thorns or fake players), and only the second within {@link #WARN_TICKS} turns him:
 * the first is taken for an accident. A player who turns him gets {@link #TURN_TICKS} of a frightened man fighting
 * back, and then he dies anyway: no loot, and a thought that stays.
 *
 * <p>NBT: {@code Leader} (the player he follows), {@code Home} (where he waits), {@code WrongedBy}, {@code Turn},
 * {@code Facility} (the facility he woke in, {@link com.tmac2k.allclear.story.Adam#WOKEN}'s suffix), {@code LeftBy}.
 */
public class AdamEntity extends PathfinderMob implements GeoEntity {
    /** How long he fights back before he gives out. */
    public static final int TURN_TICKS = 80;
    /** How far he strays from where he waits while nobody has taken him. */
    static final int HOME_RADIUS = 12;
    /** A second deliberate hit within this many ticks of the first turns him. */
    public static final int WARN_TICKS = 100;

    private static final EntityDataAccessor<Integer> DATA_FLINCH =
            SynchedEntityData.defineId(AdamEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.crew.idle");
    private static final RawAnimation STUMBLE = RawAnimation.begin().thenLoop("animation.crew.stumble");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    @Nullable private UUID leader;
    @Nullable private BlockPos home;
    /** The player who hurt him, once someone has. */
    @Nullable private UUID wrongedBy;
    /** Ticks of fighting back left; when it runs out he dies. */
    private int turn;
    /** The facility he woke in (its origin as a long, in text), or empty. */
    private String facility = "";
    /** The player who last told him to wait, or null. */
    @Nullable private UUID leftBy;
    /** The first deliberate hit: who, and when. Not saved: a reload forgives it. */
    @Nullable private UUID warnedBy;
    private long warnedAt;
    /** The player whose own swing (AttackEntityEvent) is landing on him this tick. */
    @Nullable private UUID swingBy;
    private long swingAt = -1;

    public AdamEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FightBackGoal());
        goalSelector.addGoal(2, new FlinchGoal());
        goalSelector.addGoal(3, new TrailGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12F, 1.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FLINCH, 0);
    }

    // ---------------------------------------------------------------- state

    /** Flinching (or still finding his feet): drawn stumbling. */
    public boolean isFlinching() {
        return entityData.get(DATA_FLINCH) > 0;
    }

    public void flinch(int ticks) {
        entityData.set(DATA_FLINCH, Math.max(entityData.get(DATA_FLINCH), ticks));
    }

    /** The player he's following, or null while he waits. */
    @Nullable
    public UUID getLeader() {
        return leader;
    }

    public boolean isFollowing(Player p) {
        return p.getUUID().equals(leader);
    }

    /** Goes with {@code p}: follows them anywhere, like the crew. */
    public void follow(Player p) {
        leader = p.getUUID();
        restrictTo(BlockPos.ZERO, -1);
        getNavigation().stop();
    }

    /** Waits here: trails whoever is near, but never far from this spot. */
    public void stay(BlockPos at) {
        leader = null;
        home = at.immutable();
        restrictTo(home, HOME_RADIUS);
        getNavigation().stop();
    }

    public String getFacility() {
        return facility;
    }

    public void setFacility(@Nullable String facility) {
        this.facility = facility == null ? "" : facility;
    }

    @Nullable
    public UUID getLeftBy() {
        return leftBy;
    }

    public void setLeftBy(@Nullable UUID who) {
        leftBy = who;
    }

    /** From {@link com.tmac2k.allclear.story.Adam}'s AttackEntityEvent hook: {@code p} is swinging at him this tick. */
    public void markSwing(Player p) {
        swingBy = p.getUUID();
        swingAt = level().getGameTime();
    }

    /** Someone hurt him and he's fighting back. */
    public boolean isTurned() {
        return turn > 0;
    }

    @Nullable
    public UUID getWrongedBy() {
        return wrongedBy;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        // A copy of him was carried on to his leader (Adam#keepUp), or he died: this one, found again, isn't him.
        if (tickCount % 20 == 1 && com.tmac2k.allclear.story.Adam.isGone(level, getUUID())) {
            discard();
            return;
        }
        int f = entityData.get(DATA_FLINCH);
        if (f > 0) entityData.set(DATA_FLINCH, f - 1);
        if (turn > 0 && --turn == 0 && isAlive()) {
            // He gives out. Whoever started it finished it.
            Player who = wrongedBy == null ? null : level.getPlayerByUUID(wrongedBy);
            DamageSource src = who != null ? damageSources().playerAttack(who) : damageSources().genericKill();
            setHealth(1F);
            invulnerableTime = 0;
            hurt(src, Float.MAX_VALUE);
            if (isAlive()) kill();
        }
        if (turn == 0 && home == null && leader == null) stay(blockPosition());
    }

    // ---------------------------------------------------------------- talking and the choice

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        // Either hand is answered, so a name tag or lead is never applied to him.
        if (hand != InteractionHand.MAIN_HAND || isTurned()) return InteractionResult.sidedSuccess(level().isClientSide);
        if (player instanceof ServerPlayer sp) {
            if (sp.isShiftKeyDown()) com.tmac2k.allclear.story.Adam.choose(sp, this);
            else com.tmac2k.allclear.story.Adam.talk(sp, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // ---------------------------------------------------------------- harm

    /** Only a player's hand (or /kill) reaches him: the facility, the Restless and the fall never do. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) return false;
        if (source.getEntity() instanceof Player) return super.isInvulnerableTo(source);
        return true;
    }

    /** A player's own main-hand swing, landing on him and nobody else: not an arrow, sweep, blast or thorns. */
    private boolean directMelee(DamageSource source, ServerPlayer sp) {
        return source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() == sp && source.getEntity() == sp
                && sp.getUUID().equals(swingBy) && swingAt == level().getGameTime();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (level() instanceof ServerLevel level && source.getEntity() instanceof Player who && wrongedBy == null) {
            if (who instanceof net.neoforged.neoforge.common.util.FakePlayer || !(who instanceof ServerPlayer sp)) return false;
            boolean melee = directMelee(source, sp);
            swingBy = null;   // one swing, one hit: a sweep landing after it in the same tick doesn't count
            if (!melee) {
                // A stray arrow, a sweep, a blast: not meant for him. Following someone, he doesn't even notice.
                if (leader == null) flinch(10);
                return false;
            }
            long now = level.getGameTime();
            if (!sp.getUUID().equals(warnedBy) || now - warnedAt > WARN_TICKS) {
                // The first hit could be an accident: he flinches and steps back, and it doesn't count yet.
                warnedBy = sp.getUUID();
                warnedAt = now;
                flinch(20);
                playHurtSound(source);
                return false;
            }
            wrongedBy = sp.getUUID();
            turn = TURN_TICKS;
            if (leader != null) com.tmac2k.allclear.story.Adam.release(level, this, leader);
            leader = null;
            restrictTo(BlockPos.ZERO, -1);
            setTarget(sp);
            com.tmac2k.allclear.story.Adam.onTurned(sp, this);
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) com.tmac2k.allclear.story.Adam.onDeath(level, this);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    // ---------------------------------------------------------------- rules

    /** No name tags: he has a name. */
    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(Component.translatable("entity.allclear.adam"));
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return com.tmac2k.allclear.registry.ModSounds.CREW_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return com.tmac2k.allclear.registry.ModSounds.CREW_DEATH.get();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (leader != null) tag.putUUID("Leader", leader);
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
        if (wrongedBy != null) tag.putUUID("WrongedBy", wrongedBy);
        if (turn > 0) tag.putInt("Turn", turn);
        if (!facility.isEmpty()) tag.putString("Facility", facility);
        if (leftBy != null) tag.putUUID("LeftBy", leftBy);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        leader = tag.hasUUID("Leader") ? tag.getUUID("Leader") : null;
        NbtUtils.readBlockPos(tag, "Home").ifPresent(p -> home = p);
        wrongedBy = tag.hasUUID("WrongedBy") ? tag.getUUID("WrongedBy") : null;
        turn = tag.getInt("Turn");
        facility = tag.getString("Facility");
        leftBy = tag.hasUUID("LeftBy") ? tag.getUUID("LeftBy") : null;
        if (leader == null && home != null) restrictTo(home, HOME_RADIUS);
    }

    // ---------------------------------------------------------------- animation

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> {
            if (isFlinching()) return state.setAndContinue(STUMBLE);
            return state.setAndContinue(IDLE);   // walking is drawn in code from real speed (CrewGait), over the idle breathing
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---------------------------------------------------------------- goals

    @Nullable
    private Player leaderPlayer() {
        return leader == null ? null : level().getPlayerByUUID(leader);
    }

    /** The player he's watching: the one he follows, or the nearest one while he waits. */
    @Nullable
    private Player watched() {
        Player p = leaderPlayer();
        if (p != null) return p;
        return level().getNearestPlayer(this, 16.0);
    }

    /** Someone hurt him: he goes for them, clumsy and frightened, until he gives out. */
    private final class FightBackGoal extends Goal {
        private int cooldown;

        FightBackGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return isTurned() && getTarget() != null && getTarget().isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            var t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30F, 30F);
            if (cooldown > 0) cooldown--;
            if (distanceToSqr(t) <= 2.2 * 2.2) {
                getNavigation().stop();
                if (cooldown == 0) {
                    cooldown = 25;
                    swing(InteractionHand.MAIN_HAND);
                    doHurtTarget(t);
                }
            } else if (tickCount % 10 == 0) {
                getNavigation().moveTo(t, 1.1);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    /** Too close, or coming at him fast: he flinches and steps back. */
    private final class FlinchGoal extends Goal {
        @Nullable private Player from;
        private int ticks;

        FlinchGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (isTurned()) return false;
            Player p = level().getNearestPlayer(AdamEntity.this, 2.5);
            if (p == null || p.isSpectator()) return false;
            boolean sudden = p.isSprinting() || p.swinging || distanceToSqr(p) < 1.5 * 1.5;
            if (!sudden) return false;
            from = p;
            return true;
        }

        @Override
        public void start() {
            ticks = 20;
            flinch(20);
            if (getRandom().nextInt(3) == 0) playSound(SoundEvents.PLAYER_BREATH, 0.6F, 1.4F);
            if (from != null) {
                Vec3 away = position().subtract(from.position()).normalize().scale(3);
                getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 1.2);
            }
        }

        @Override
        public boolean canContinueToUse() {
            return ticks > 0 && !isTurned();
        }

        @Override
        public void tick() {
            ticks--;
            if (from != null) getLookControl().setLookAt(from, 30F, 30F);
        }

        @Override
        public void stop() {
            from = null;
        }
    }

    /**
     * Keeps a few blocks behind the player he's watching: the one he follows (teleporting after them when left
     * far behind), or whoever is near while he waits, as far as his home lets him.
     */
    private final class TrailGoal extends Goal {
        private int repath;

        TrailGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Player p = watched();
            return !isTurned() && p != null && !p.isSpectator() && distanceToSqr(p) > 6 * 6;
        }

        @Override
        public boolean canContinueToUse() {
            Player p = watched();
            return !isTurned() && p != null && distanceToSqr(p) > 4 * 4;
        }

        @Override
        public void tick() {
            Player p = watched();
            if (p == null) return;
            getLookControl().setLookAt(p, 10F, getMaxHeadXRot());
            if (--repath > 0) return;
            repath = 10;
            boolean following = isFollowing(p);
            if (following && distanceToSqr(p) > 24 * 24 && p.onGround()) {
                teleportTo(p.getX(), p.getY(), p.getZ());
                getNavigation().stop();
                return;
            }
            if (!following && home != null && !p.blockPosition().closerThan(home, HOME_RADIUS)) {
                getNavigation().stop();   // he won't leave the room on his own
                return;
            }
            getNavigation().moveTo(p, 0.9);
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}

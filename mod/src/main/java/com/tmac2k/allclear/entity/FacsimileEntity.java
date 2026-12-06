package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.entity.ai.facsimile.CarryAwayGoal;
import com.tmac2k.allclear.entity.ai.facsimile.GoAboutDayGoal;
import com.tmac2k.allclear.entity.ai.facsimile.SentryWatchGoal;
import com.tmac2k.allclear.entity.ai.facsimile.SquadCombatGoal;
import com.tmac2k.allclear.entity.ai.facsimile.SquadFollowLeaderGoal;
import com.tmac2k.allclear.world.AllClearState;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A Facsimile: a human-looking android controlled by STEWARD. One entity with two looks
 * ({@link Variant}) and a job ({@link Role}).
 *
 * <ul>
 *   <li><b>Settler</b> (F2): stays near its home point and goes about its day, day and night: it
 *       never sleeps or eats. Turns into a squad member when the act reaches 5 (F6).</li>
 *   <li><b>Sentry</b> (F5): stands at its post and scans; a player inside its sight cone raises
 *       the alarm.</li>
 *   <li><b>Squad</b> (F6): hostile. Melee up close, STEWARD bolts at range, moves as a group.</li>
 *   <li><b>Rescuer</b> (W4): carries a crew member away and vanishes. Can't be hurt.</li>
 * </ul>
 *
 * <p>States: <b>wounded</b> (F3, a seam on the hand and no blood after a hit), <b>face open</b>
 * (F4, the face splits to show white hex light) and <b>dark</b> (F7, shut down once STEWARD's core
 * is destroyed).
 *
 * <p>NBT for /summon: {@code Variant} ("settler"/"android"), {@code Role}
 * ("settler"/"sentry"/"squad"/"rescuer"), {@code Home} ([x,y,z], defaults to where it spawned),
 * {@code FaceOpen} (true/false).
 */
public class FacsimileEntity extends PathfinderMob implements GeoEntity {
    public enum Variant {
        SETTLER("settler"),
        ANDROID("android");

        private final String id;

        Variant(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public static Variant byId(String id) {
            for (Variant v : values()) {
                if (v.id.equals(id)) return v;
            }
            return SETTLER;
        }
    }

    public enum Role {
        SETTLER("settler"),
        SENTRY("sentry"),
        SQUAD("squad"),
        RESCUER("rescuer");

        private final String id;

        Role(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public static Role byId(String id) {
            for (Role r : values()) {
                if (r.id.equals(id)) return r;
            }
            return SETTLER;
        }
    }

    /** Settlers stay within this many blocks of home. */
    public static final int HOME_RADIUS = 16;
    /** The seam stays visible this long after a hit (5 minutes), then it's repaired. */
    private static final int WOUND_TICKS = 20 * 60 * 5;
    /** Squad members bring others within this range into a fight. */
    public static final double SQUAD_CALL_RANGE = 24.0;

    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(FacsimileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ROLE =
            SynchedEntityData.defineId(FacsimileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_WOUNDED =
            SynchedEntityData.defineId(FacsimileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FACE_OPEN =
            SynchedEntityData.defineId(FacsimileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_DARK =
            SynchedEntityData.defineId(FacsimileEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.facsimile.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.facsimile.walk");
    private static final RawAnimation DARK = RawAnimation.begin().thenPlayAndHold("animation.facsimile.dark");
    private static final RawAnimation CARRY = RawAnimation.begin().thenLoop("animation.facsimile.carry");
    private static final RawAnimation SENTRY = RawAnimation.begin().thenLoop("animation.facsimile.sentry");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.facsimile.attack");
    private static final RawAnimation SHOOT = RawAnimation.begin().thenPlay("animation.facsimile.shoot");
    private static final RawAnimation FACE_CLOSED = RawAnimation.begin().thenLoop("animation.facsimile.face_closed");
    private static final RawAnimation FACE_OPEN = RawAnimation.begin().thenPlayAndHold("animation.facsimile.face_open");
    private static final RawAnimation FACE_CLOSE = RawAnimation.begin()
            .thenPlay("animation.facsimile.face_close").thenLoop("animation.facsimile.face_closed");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    @Nullable private BlockPos home;
    /** Facing at the post, for sentries (degrees). */
    private float postYaw;
    /** Was a settler before the act-5 switch, so it can switch back if the act is lowered. */
    private boolean wasSettler;
    private int woundTicks;
    /** C7: a facility sentry that follows a nearby player with its head instead of sounding the alarm. */
    private boolean watcher;
    /** C7: ticks left on an alert, while a watcher walks a short patrol round its post. */
    private int alertTicks;
    /** Where a rescuer is heading. */
    @Nullable private Vec3 carryTo;
    /** Client only: the face has been opened at least once, so closing should animate. */
    private boolean faceEverOpened;

    public FacsimileEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new CarryAwayGoal(this));
        goalSelector.addGoal(2, new SquadCombatGoal(this));
        goalSelector.addGoal(3, new SentryWatchGoal(this));
        goalSelector.addGoal(4, onlyFor(Role.SETTLER, new MoveTowardsRestrictionGoal(this, 0.7)));
        goalSelector.addGoal(5, new GoAboutDayGoal(this));
        goalSelector.addGoal(5, new SquadFollowLeaderGoal(this));
        goalSelector.addGoal(6, onlyFor(Role.SQUAD, new WaterAvoidingRandomStrollGoal(this, 0.6)));
        goalSelector.addGoal(7, notFor(Role.SENTRY, new LookAtPlayerGoal(this, Player.class, 8.0F)));
        goalSelector.addGoal(8, notFor(Role.SENTRY, new RandomLookAroundGoal(this)));

        targetSelector.addGoal(1, onlyFor(Role.SQUAD, new HurtByTargetGoal(this)));
        targetSelector.addGoal(2, onlyFor(Role.SQUAD, new NearestAttackableTargetGoal<>(this, Player.class, true)));
    }

    /** Wraps a goal so it only runs for one role (and never while dark). */
    protected Goal onlyFor(Role role, Goal goal) {
        return new RoleGoal(goal, f -> f.getRole() == role);
    }

    protected Goal notFor(Role role, Goal goal) {
        return new RoleGoal(goal, f -> f.getRole() != role);
    }

    // ---------------------------------------------------------------- synced data

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, Variant.SETTLER.ordinal());
        builder.define(DATA_ROLE, Role.SETTLER.ordinal());
        builder.define(DATA_WOUNDED, false);
        builder.define(DATA_FACE_OPEN, false);
        builder.define(DATA_DARK, false);
    }

    public Variant getVariant() {
        return Variant.values()[entityData.get(DATA_VARIANT)];
    }

    public void setVariant(Variant variant) {
        entityData.set(DATA_VARIANT, variant.ordinal());
    }

    public Role getRole() {
        return Role.values()[entityData.get(DATA_ROLE)];
    }

    public void setRole(Role role) {
        Role old = getRole();
        entityData.set(DATA_ROLE, role.ordinal());
        if (old != role && !level().isClientSide) {
            setTarget(null);
            getNavigation().stop();
            if (role == Role.SENTRY) postYaw = getYRot();
            if (role == Role.SETTLER && home != null) restrictTo(home, HOME_RADIUS);
            if (role != Role.SETTLER) restrictTo(BlockPos.ZERO, -1);
        }
    }

    public boolean isWounded() {
        return entityData.get(DATA_WOUNDED);
    }

    public boolean isFaceOpen() {
        return entityData.get(DATA_FACE_OPEN);
    }

    public void setFaceOpen(boolean open) {
        entityData.set(DATA_FACE_OPEN, open);
        if (open && !level().isClientSide) {
            playSound(SoundEvents.BEACON_ACTIVATE, 0.8F, 1.8F);
        }
    }

    public boolean isDark() {
        return entityData.get(DATA_DARK);
    }

    @Nullable
    public BlockPos getHome() {
        return home;
    }

    public void setHome(@Nullable BlockPos pos) {
        this.home = pos == null ? null : pos.immutable();
        if (home != null && getRole() == Role.SETTLER) {
            restrictTo(home, HOME_RADIUS);
        }
    }

    public float getPostYaw() {
        return postYaw;
    }

    @Nullable
    public Vec3 getCarryTo() {
        return carryTo;
    }

    public void setCarryTo(@Nullable Vec3 target) {
        this.carryTo = target;
    }

    // ---------------------------------------------------------------- ticking

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel serverLevel) {
            if (alertTicks > 0) alertTicks--;
            if (woundTicks > 0 && --woundTicks == 0) {
                entityData.set(DATA_WOUNDED, false);
            }
            if ((tickCount + getId()) % 20 == 0) {
                followStory(AllClearState.get(serverLevel));
                calledIdle();
            }
        }
    }

    /** A figure a sentry called in. */
    public boolean isCalled() {
        return getPersistentData().getBoolean(SentryWatchGoal.CALLED_TAG);
    }

    /** A called figure left with nobody to hunt for {@link SentryWatchGoal#CALLED_IDLE_TICKS} ticks goes back where it came from. */
    private void calledIdle() {
        if (!isCalled()) return;
        var pd = getPersistentData();
        int idle = getTarget() != null && getTarget().isAlive() ? 0 : pd.getInt("allclear_called_idle") + 20;
        pd.putInt("allclear_called_idle", idle);
        if (idle >= SentryWatchGoal.CALLED_IDLE_TICKS) discard();
    }

    /** Called figures leave nothing: no loot, no experience (design review P1). */
    @Override
    protected boolean shouldDropLoot() {
        return !isCalled() && super.shouldDropLoot();
    }

    @Override
    public boolean shouldDropExperience() {
        return !isCalled() && super.shouldDropExperience();
    }

    /** Reacts to the act (settlers turn into the squad at act 5) and to STEWARD's fate. */
    protected void followStory(AllClearState state) {
        setDark(state.isStewardDestroyed());
        {
            if (getRole() == Role.SETTLER && state.getAct() >= 5) {
                wasSettler = true;
                setRole(Role.SQUAD);
            } else if (getRole() == Role.SQUAD && wasSettler && state.getAct() < 5) {
                wasSettler = false;
                setRole(Role.SETTLER);
            }
        }
    }

    /** F7: shut down. AI stops, eyes go out, it slumps where it stands. Undone if STEWARD comes back. */
    public void setDark(boolean dark) {
        if (dark == isDark()) return;
        entityData.set(DATA_DARK, dark);
        refreshAi();
        if (dark) playSound(SoundEvents.BEACON_DEACTIVATE, 1.0F, 0.7F);
    }

    /** Slumped where it stands with no AI: dark. */
    public boolean isSlumped() {
        return isDark();
    }

    /** Turns the AI off while slumped and back on afterwards. */
    protected void refreshAi() {
        boolean off = isSlumped();
        for (Goal.Flag flag : Goal.Flag.values()) {
            goalSelector.setControlFlag(flag, !off);
            targetSelector.setControlFlag(flag, !off);
        }
        if (off) {
            setTarget(null);
            getNavigation().stop();
            ejectPassengers();
        }
    }

    public boolean isWatcher() {
        return watcher;
    }

    public void setWatcher(boolean watcher) {
        this.watcher = watcher;
    }

    public boolean isAlerted() {
        return alertTicks > 0;
    }

    /** Alerts a watching sentry for at least {@code ticks}: it leaves its post to walk a short patrol. */
    public void alert(int ticks) {
        alertTicks = Math.max(alertTicks, ticks);
    }

    // ---------------------------------------------------------------- talking

    private int lastLine;

    /** Settlers talk when right-clicked ({@link SettlerTalk}); other roles ignore it. */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND || getRole() != Role.SETTLER)
            return super.mobInteract(player, hand);
        if (level().isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
        if (isDark()) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.settler.dark")
                    .withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC), true);
        } else {
            lastLine = SettlerTalk.talk(this, player, lastLine);
        }
        return net.minecraft.world.InteractionResult.CONSUME;
    }

    // ---------------------------------------------------------------- combat and damage

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Rescuers in the intro scene can't be stopped.
        if (getRole() == Role.RESCUER && !source.is(DamageTypes.FELL_OUT_OF_WORLD)
                && !source.is(DamageTypes.GENERIC_KILL)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && isAlive() && !level().isClientSide) {
            // F3: a clean seam opens on the hand. No blood: the renderer skips the red flash too.
            woundTicks = WOUND_TICKS;
            entityData.set(DATA_WOUNDED, true);
            // C7: hit a watching sentry and it, and the watchers round it, start to walk.
            if (watcher && getRole() == Role.SENTRY && source.getEntity() instanceof Player) {
                alert(20 * 120);
                for (FacsimileEntity other : level().getEntitiesOfClass(FacsimileEntity.class, getBoundingBox().inflate(16), f -> f.isWatcher() && f.getRole() == Role.SENTRY))
                    other.alert(20 * 120);
            }
        }
        return hurt;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) triggerAnim("action", "attack");
        return hit;
    }

    public void playShootAnimation() {
        triggerAnim("action", "shoot");
    }

    /** Squad members share targets: when one finds a player, the squad nearby joins in. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity previous = getTarget();
        super.setTarget(target);
        if (target instanceof Player && previous == null && getRole() == Role.SQUAD && !level().isClientSide) {
            for (FacsimileEntity other : nearbySquad(SQUAD_CALL_RANGE)) {
                if (other.getTarget() == null) other.setTarget(target);
            }
        }
    }

    public java.util.List<FacsimileEntity> nearbySquad(double range) {
        AABB area = getBoundingBox().inflate(range, 8.0, range);
        return level().getEntitiesOfClass(FacsimileEntity.class, area,
                f -> f != this && f.getRole() == Role.SQUAD && !f.isDark() && f.isAlive());
    }

    /** Facsimiles are on the same side: never fight one another. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof FacsimileEntity) && super.canAttack(target);
    }

    // ---------------------------------------------------------------- carrying (W4)

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof CrewEntity;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dimensions, float scale) {
        // Over the shoulders.
        return new Vec3(0, dimensions.height() * 0.78, 0);
    }

    // ---------------------------------------------------------------- spawning and saving

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        if (home == null) setHome(blockPosition());
        postYaw = getYRot();
        return result;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Variant", getVariant().id());
        tag.putString("Role", getRole().id());
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
        tag.putFloat("PostYaw", postYaw);
        tag.putBoolean("WasSettler", wasSettler);
        tag.putInt("WoundTicks", woundTicks);
        tag.putBoolean("Watcher", watcher);
        tag.putInt("AlertTicks", alertTicks);
        tag.putBoolean("FaceOpen", isFaceOpen());
        if (carryTo != null) {
            tag.putDouble("CarryToX", carryTo.x);
            tag.putDouble("CarryToY", carryTo.y);
            tag.putDouble("CarryToZ", carryTo.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Variant")) setVariant(Variant.byId(tag.getString("Variant")));
        if (tag.contains("Role")) entityData.set(DATA_ROLE, Role.byId(tag.getString("Role")).ordinal());
        NbtUtils.readBlockPos(tag, "Home").ifPresent(this::setHome);
        if (tag.contains("PostYaw")) postYaw = tag.getFloat("PostYaw");
        wasSettler = tag.getBoolean("WasSettler");
        woundTicks = tag.getInt("WoundTicks");
        watcher = tag.getBoolean("Watcher");
        alertTicks = tag.getInt("AlertTicks");
        entityData.set(DATA_WOUNDED, woundTicks > 0);
        entityData.set(DATA_FACE_OPEN, tag.getBoolean("FaceOpen"));
        if (tag.contains("CarryToX")) {
            carryTo = new Vec3(tag.getDouble("CarryToX"), tag.getDouble("CarryToY"), tag.getDouble("CarryToZ"));
        }
    }

    /** Settlements are placed, not spawned at random, so Facsimiles never despawn. */
    @Override
    public boolean requiresCustomPersistence() {
        return getRole() != Role.RESCUER || super.requiresCustomPersistence();
    }

    // ---------------------------------------------------------------- sounds

    // Fair-play clue: a disguised settler sounds human; a bare android sounds like metal.
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return getVariant() == Variant.ANDROID ? com.tmac2k.allclear.registry.ModSounds.ANDROID_HURT.get() : SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return getVariant() == Variant.ANDROID ? com.tmac2k.allclear.registry.ModSounds.ANDROID_DEATH.get() : SoundEvents.PLAYER_DEATH;
    }

    // ---------------------------------------------------------------- animation

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, state -> {
            if (isSlumped()) return state.setAndContinue(DARK);
            if (!getPassengers().isEmpty()) {
                return state.setAndContinue(state.isMoving() ? CARRY : CARRY);
            }
            if (state.isMoving()) return state.setAndContinue(WALK);
            return state.setAndContinue(getRole() == Role.SENTRY ? SENTRY : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "face", 0, state -> {
            if (isFaceOpen()) {
                faceEverOpened = true;
                return state.setAndContinue(FACE_OPEN);
            }
            return state.setAndContinue(faceEverOpened ? FACE_CLOSE : FACE_CLOSED);
        }));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("attack", ATTACK)
                .triggerableAnim("shoot", SHOOT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** Runs a goal only when the Facsimile matches a test. */
    private final class RoleGoal extends Goal {
        private final Goal inner;
        private final Predicate<FacsimileEntity> test;

        RoleGoal(Goal inner, Predicate<FacsimileEntity> test) {
            this.inner = inner;
            this.test = test;
            setFlags(inner.getFlags());
        }

        @Override
        public boolean canUse() {
            return test.test(FacsimileEntity.this) && inner.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return test.test(FacsimileEntity.this) && inner.canContinueToUse();
        }

        @Override
        public boolean isInterruptable() {
            return inner.isInterruptable();
        }

        @Override
        public void start() {
            inner.start();
        }

        @Override
        public void stop() {
            inner.stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return inner.requiresUpdateEveryTick();
        }

        @Override
        public void tick() {
            inner.tick();
        }
    }
}

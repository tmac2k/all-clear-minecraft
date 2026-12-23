package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.block.CrewPodBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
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
 * A member of the Pilgrim crew (W1–W3). One entity with five faces ({@code Variant} 1–5), all in
 * the survey suit with no helmet: Adeyemi, Voss, Castillo, Mori and Haddad (C1, {@link com.tmac2k.allclear.story.CrewTalk}).
 *
 * <p>States:
 * <ul>
 *   <li><b>Captive</b> (W2): asleep inside a crew pod, no AI, can't be hurt or pushed. Freed when
 *       the pod around it is broken. Also used while being carried by a rescuer (W4).</li>
 *   <li><b>Following</b> (W3): stumbles out, then follows the player who freed them. Teleports
 *       if left far behind. Flees from the Restless.</li>
 *   <li><b>Settled</b> (W3): stays at the base. They settle on their own when brought within
 *       {@link #SETTLE_RANGE} blocks of the player's bed (respawn point), or when told to stay.</li>
 * </ul>
 * Sneak and right-click a freed crew member to switch between following and staying; plain right-click talks (C1).
 *
 * <p>NBT for /summon: {@code Variant} (1–5), {@code CrewState} ("captive"/"following"/"settled").
 */
public class CrewEntity extends PathfinderMob implements GeoEntity {
    public enum State { CAPTIVE, FOLLOWING, SETTLED }

    public static final int VARIANTS = 5;
    private static final double SETTLE_RANGE = 12.0;
    private static final int HOME_RADIUS = 10;

    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(CrewEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(CrewEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DOWNED =
            SynchedEntityData.defineId(CrewEntity.class, EntityDataSerializers.BOOLEAN);
    /** How far a fighting crew member looks for a squad Facsimile to go for. */
    public static final double FIGHT_RANGE = 16.0;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.crew.idle");
    private static final RawAnimation ASLEEP = RawAnimation.begin().thenLoop("animation.crew.asleep");
    private static final RawAnimation STUMBLE = RawAnimation.begin().thenLoop("animation.crew.stumble");

    private static final RawAnimation[] FIDGETS = {
            RawAnimation.begin().thenPlay("animation.crew.fidget.wrist"),
            RawAnimation.begin().thenPlay("animation.crew.fidget.stretch"),
            RawAnimation.begin().thenPlay("animation.crew.fidget.shift"),
            RawAnimation.begin().thenPlay("animation.crew.fidget.shrug"),
    };

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** Client only: the tick of the next idle fidget (0 = not scheduled yet). */
    private int nextFidget;

    @Nullable private UUID leader;
    @Nullable private BlockPos home;
    /** Ticks of stumbling left after being freed. */
    private int stumbleTicks;
    /** STEWARD's last fight: the player this crew member is fighting beside, or null. */
    @Nullable private UUID ally;
    /** Settled at home before the fight called them: settle again when it ends. */
    private boolean settledBefore;

    public CrewEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ATTACK_DAMAGE, 4.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FightBesideGoal());
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, RestlessEntity.class, 10F, 1.0, 1.3) {
            @Override
            public boolean canUse() {
                return getCrewState() != State.CAPTIVE && ally == null && super.canUse();
            }
        });
        goalSelector.addGoal(2, new FollowLeaderGoal());
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return getCrewState() == State.SETTLED && super.canUse();
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                return getCrewState() == State.SETTLED && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8F) {
            @Override
            public boolean canUse() {
                return getCrewState() != State.CAPTIVE && super.canUse();
            }
        });
        goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return getCrewState() != State.CAPTIVE && super.canUse();
            }
        });
    }

    // ---------------------------------------------------------------- data

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, 1);
        builder.define(DATA_STATE, State.FOLLOWING.ordinal());
        builder.define(DATA_DOWNED, false);
    }

    // ---------------------------------------------------------------- STEWARD's last fight

    /** The player this crew member follows (or last followed), or null. */
    @Nullable
    public UUID getLeaderId() {
        return leader;
    }

    /** Stays where they are put, following nobody (the arrivals room on Mars, stage 16). */
    public void stayHome(BlockPos at) {
        leader = null;
        home = at;
        setCrewState(State.SETTLED);
    }

    /** Stands up to fight beside {@code player}: follows them, goes for squad Facsimiles, and goes down rather than dies. */
    public void joinFight(Player player) {
        if (ally == null) settledBefore = getCrewState() == State.SETTLED && home != null;
        ally = player.getUUID();
        leader = player.getUUID();
        setDowned(false);
        setCrewState(State.FOLLOWING);
    }

    /** The fight is over: back on their feet and healed; following you, or back home if that's where they were. */
    public void leaveFight() {
        ally = null;
        setDowned(false);
        setHealth(getMaxHealth());
        setTarget(null);
        if (settledBefore) setCrewState(State.SETTLED);
        settledBefore = false;
    }

    public boolean isFighting() {
        return ally != null;
    }

    @Nullable
    public UUID getAlly() {
        return ally;
    }

    /** Knocked down in the fight: out of it, on the floor, until it ends. */
    public boolean isDowned() {
        return entityData.get(DATA_DOWNED);
    }

    void setDowned(boolean downed) {
        entityData.set(DATA_DOWNED, downed);
        if (downed) {
            getNavigation().stop();
            setTarget(null);
        }
    }

    /** Still in the fight: fighting and on their feet. */
    public boolean isStanding() {
        return isFighting() && !isDowned() && isAlive();
    }

    @Nullable
    public BlockPos getHome() {
        return home;
    }

    public int getVariant() {
        return entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        entityData.set(DATA_VARIANT, Math.max(1, Math.min(VARIANTS, variant)));
    }

    public State getCrewState() {
        return State.values()[entityData.get(DATA_STATE)];
    }

    public void setCrewState(State state) {
        entityData.set(DATA_STATE, state.ordinal());
        setNoGravity(state == State.CAPTIVE);
        if (state == State.SETTLED && home != null) {
            restrictTo(home, HOME_RADIUS);
        } else {
            restrictTo(BlockPos.ZERO, -1);
        }
        getNavigation().stop();
    }

    /** Asleep in a pod or over a rescuer's shoulders. */
    public boolean isAsleep() {
        return getCrewState() == State.CAPTIVE || getVehicle() instanceof FacsimileEntity;
    }

    public boolean isStumbling() {
        return stumbleTicks > 0;
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.allclear.crew." + getVariant());
    }

    // ---------------------------------------------------------------- ticking

    @Override
    public void tick() {
        super.tick();
        if (stumbleTicks > 0) stumbleTicks--;
        if (!(level() instanceof ServerLevel level)) return;
        if (tickCount % 100 == 31) com.tmac2k.allclear.story.CrewTalk.tick(this);   // C1: first night at your base
        if (tickCount % 200 == 57) com.tmac2k.allclear.story.CrewJobs.tick(this);   // C3: a day's work

        if (getCrewState() == State.CAPTIVE && !isPassenger()) {
            // Held in place in the middle of the pod.
            BlockPos pos = blockPosition();
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.CREW_POD.get())) {
                setDeltaMovement(Vec3.ZERO);
                if (state.getValue(CrewPodBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) {
                    setPos(pos.getX() + 0.5, pos.getY() + 0.125, pos.getZ() + 0.5);
                }
                setYRot(state.getValue(CrewPodBlock.FACING).toYRot());
                setYBodyRot(getYRot());
                setYHeadRot(getYRot());
            } else {
                free(level);
            }
            return;
        }

        // A fight that ended while this one was out of reach (unloaded, or the fight dropped): stand down.
        if (ally != null && tickCount % 40 == 0 && level.getPlayerByUUID(ally) instanceof ServerPlayer sp
                && !com.tmac2k.allclear.story.StewardFight.active(sp)) {
            if (getPersistentData().contains(com.tmac2k.allclear.story.StewardFight.STAND_IN_TAG)) discard();
            else leaveFight();
        }

        if (getCrewState() == State.FOLLOWING && ally == null && tickCount % 20 == 0) {
            Player leaderPlayer = getLeader();
            if (leaderPlayer instanceof ServerPlayer sp && sp.getRespawnPosition() != null
                    && sp.getRespawnDimension() == level.dimension()
                    && distanceToSqr(Vec3.atCenterOf(sp.getRespawnPosition())) < SETTLE_RANGE * SETTLE_RANGE) {
                settle(sp.getRespawnPosition(), sp);
            }
        }
    }

    /** The pod is gone: stumble out and follow the nearest player. */
    private void free(ServerLevel level) {
        Player player = level.getNearestPlayer(this, 24.0);
        leader = player == null ? null : player.getUUID();
        setCrewState(player == null ? State.SETTLED : State.FOLLOWING);
        if (player == null) home = blockPosition();
        stumbleTicks = 60;
        addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2, false, false));
        playSound(SoundEvents.PLAYER_BREATH, 1.0F, 1.0F);
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.allclear.crew_freed", getName())
                    .withStyle(ChatFormatting.GOLD), true);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.tmac2k.allclear.story.Facility.onCrewFreed(sp, this);
        } else if (level.getNearestPlayer(this, 128.0) instanceof net.minecraft.server.level.ServerPlayer far) {
            // Broken from range (a drill, an explosion): the rescue still counts.
            com.tmac2k.allclear.story.Facility.onCrewFreed(far, this);
        }
    }

    private void settle(BlockPos where, @Nullable Player tell) {
        home = where.immutable();
        setCrewState(State.SETTLED);
        if (tell != null) {
            tell.displayClientMessage(Component.translatable("message.allclear.crew_settled", getName())
                    .withStyle(ChatFormatting.GOLD), true);
        }
    }

    @Nullable
    private Player getLeader() {
        return leader == null ? null : level().getPlayerByUUID(leader);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || isAsleep() || isDowned()) return InteractionResult.PASS;
        if (!level().isClientSide) {
            // C1: sneak-use toggles follow and stay; their own patch, held out, they look at; plain use talks.
            if (!player.isShiftKeyDown() && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                if (player.getMainHandItem().getItem() instanceof com.tmac2k.allclear.item.CrewPatchItem patch
                        && com.tmac2k.allclear.story.CrewTalk.patch(sp, this, patch.crew())) return InteractionResult.SUCCESS;
                if (com.tmac2k.allclear.story.CrewTalk.letter(sp, this, player.getMainHandItem())) return InteractionResult.SUCCESS;
                com.tmac2k.allclear.story.CrewTalk.talk(sp, this);
            } else if (getCrewState() == State.FOLLOWING) {
                settle(blockPosition(), null);
                player.displayClientMessage(Component.translatable("message.allclear.crew_stay", getName()), true);
            } else {
                leader = player.getUUID();
                setCrewState(State.FOLLOWING);
                player.displayClientMessage(Component.translatable("message.allclear.crew_follow", getName()), true);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** From a spawn egg or /summon with no state: stay where spawned. */
    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType reason,
            @Nullable net.minecraft.world.entity.SpawnGroupData data) {
        net.minecraft.world.entity.SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        if (getCrewState() == State.FOLLOWING && leader == null) {
            home = blockPosition();
            setCrewState(State.SETTLED);
        }
        return result;
    }

    // ---------------------------------------------------------------- captive rules

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isAsleep() && !source.is(DamageTypes.FELL_OUT_OF_WORLD) && !source.is(DamageTypes.GENERIC_KILL)) {
            return false;
        }
        boolean killing = source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL);
        if (isDowned() && !killing) return false;
        // The crew can't be killed (owner, Dec 4): they take the hit and flinch, but nothing short of /kill or the
        // void takes them below 1 health (setHealth below holds the floor whatever other mods add to the blow).
        // In STEWARD's fight the blow that would kill leaves them downed on the floor.
        allowDeath = killing;
        try {
            if (ally != null && !killing && amount >= getHealth()) {
                boolean hit = super.hurt(source, Math.max(0F, getHealth() - 1F));
                setDowned(true);
                playSound(SoundEvents.PLAYER_BREATH, 1.0F, 0.6F);
                if (level().getPlayerByUUID(ally) instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.allclear.crew_downed", getName())
                            .withStyle(ChatFormatting.RED), true);
                }
                return hit;
            }
            return super.hurt(source, amount);
        } finally {
            allowDeath = false;
        }
    }

    /** Set only while /kill or the void is hurting this crew member: the one way they can die. */
    private boolean allowDeath;

    @Override
    public void setHealth(float health) {
        super.setHealth(allowDeath || health > getHealth() ? health : Math.max(1F, health));
    }

    @Override
    public boolean isPushable() {
        return !isAsleep() && super.isPushable();
    }

    @Override
    protected void doPush(Entity entity) {
        if (!isAsleep()) super.doPush(entity);
    }

    @Override
    public boolean isEffectiveAi() {
        return !isAsleep() && !isDowned() && super.isEffectiveAi();
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // ---------------------------------------------------------------- saving

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", getVariant());
        tag.putString("CrewState", getCrewState().name().toLowerCase(java.util.Locale.ROOT));
        if (leader != null) tag.putUUID("Leader", leader);
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
        if (ally != null) tag.putUUID("Ally", ally);
        if (isDowned()) tag.putBoolean("Downed", true);
        if (settledBefore) tag.putBoolean("SettledBefore", true);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Variant")) setVariant(tag.getInt("Variant"));
        if (tag.hasUUID("Leader")) leader = tag.getUUID("Leader");
        NbtUtils.readBlockPos(tag, "Home").ifPresent(p -> home = p);
        ally = tag.hasUUID("Ally") ? tag.getUUID("Ally") : null;
        setDowned(tag.getBoolean("Downed"));
        settledBefore = tag.getBoolean("SettledBefore");
        if (tag.contains("CrewState")) {
            try {
                setCrewState(State.valueOf(tag.getString("CrewState").toUpperCase(java.util.Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                // keep the default
            }
        }
    }

    // ---------------------------------------------------------------- sounds and animation

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return com.tmac2k.allclear.registry.ModSounds.CREW_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return com.tmac2k.allclear.registry.ModSounds.CREW_DEATH.get();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, state -> {
            if (isAsleep() || isDowned()) return state.setAndContinue(ASLEEP);
            if (isStumbling()) return state.setAndContinue(STUMBLE);
            // Walking is drawn in code from real speed (CrewGait), on top of the idle breathing.
            return state.setAndContinue(IDLE);
        }));
        // Every so often while standing still: check the wrist unit, stretch, shift weight or shrug.
        // Runs on the client only, so each crew member fidgets on their own schedule.
        controllers.add(new AnimationController<>(this, "fidget", 6, state -> {
            AnimationController<CrewEntity> controller = state.getController();
            if (isAsleep() || isDowned() || isStumbling() || state.isMoving() || hurtTime > 0) {
                nextFidget = tickCount + 80 + getRandom().nextInt(160);
                return PlayState.STOP;
            }
            if (nextFidget == 0) nextFidget = tickCount + 60 + getRandom().nextInt(240);
            if (tickCount >= nextFidget) {
                nextFidget = tickCount + 160 + getRandom().nextInt(320);
                controller.forceAnimationReset();
                return state.setAndContinue(FIDGETS[getRandom().nextInt(FIDGETS.length)]);
            }
            if (controller.getCurrentRawAnimation() == null || controller.hasAnimationFinished()) return PlayState.STOP;
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /**
     * STEWARD's last fight: goes for the nearest squad Facsimile (Likenesses included) and hits it with whatever's to hand.
     * No weapons: they're there to pull the squad off you, not to win it for you.
     */
    private final class FightBesideGoal extends Goal {
        private static final double REACH_SQR = 2.4 * 2.4;
        private int cooldown, rescan;
        @Nullable private FacsimileEntity foe;

        FightBesideGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!isStanding()) return false;
            foe = nearestFoe();
            return foe != null;
        }

        @Override
        public boolean canContinueToUse() {
            return isStanding() && foe != null && foe.isAlive() && !foe.isDark() && distanceToSqr(foe) < FIGHT_RANGE * FIGHT_RANGE * 1.5;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (--rescan <= 0) {
                rescan = 20;
                FacsimileEntity nearer = nearestFoe();
                if (nearer != null) foe = nearer;
            }
            if (foe == null) return;
            setTarget(foe);
            getLookControl().setLookAt(foe, 30F, 30F);
            if (cooldown > 0) cooldown--;
            if (distanceToSqr(foe) <= REACH_SQR && getSensing().hasLineOfSight(foe)) {
                getNavigation().stop();
                if (cooldown == 0) {
                    cooldown = 20;
                    swing(InteractionHand.MAIN_HAND);
                    doHurtTarget(foe);
                }
            } else if (tickCount % 10 == 0) {
                getNavigation().moveTo(foe, 1.15);
            }
        }

        @Override
        public void stop() {
            foe = null;
            setTarget(null);
            getNavigation().stop();
        }

        @Nullable
        private FacsimileEntity nearestFoe() {
            return level().getEntitiesOfClass(FacsimileEntity.class, getBoundingBox().inflate(FIGHT_RANGE, 6, FIGHT_RANGE),
                            f -> f.getRole() == FacsimileEntity.Role.SQUAD && !f.isDark() && f.isAlive())
                    .stream().min(java.util.Comparator.comparingDouble(CrewEntity.this::distanceToSqr)).orElse(null);
        }
    }

    /** Follows the player who freed them; teleports to them if left more than 24 blocks behind. */
    private final class FollowLeaderGoal extends Goal {
        private int repath;

        FollowLeaderGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Player p = getLeader();
            return getCrewState() == State.FOLLOWING && p != null && !p.isSpectator()
                    && distanceToSqr(p) > 9.0;
        }

        @Override
        public boolean canContinueToUse() {
            Player p = getLeader();
            return getCrewState() == State.FOLLOWING && p != null && distanceToSqr(p) > 4.0;
        }

        @Override
        public void tick() {
            Player p = getLeader();
            if (p == null) return;
            getLookControl().setLookAt(p, 10F, getMaxHeadXRot());
            if (--repath > 0) return;
            repath = 10;
            if (distanceToSqr(p) > 24 * 24 && p.onGround()) {
                teleportTo(p.getX(), p.getY(), p.getZ());
                getNavigation().stop();
            } else {
                getNavigation().moveTo(p, isStumbling() ? 0.6 : 1.0);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}

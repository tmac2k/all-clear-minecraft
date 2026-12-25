package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.ai.InvestigateNoiseGoal;
import com.tmac2k.allclear.entity.ai.Scent;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.world.HuntNight;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Restless: humans turned by Project Truce. They hunt in packs at night, only attack
 * humans without the edit (players), and never target Facsimiles.
 *
 * <p>How they find the player (R1):
 * <ul>
 *   <li><b>Sight:</b> they attack a player they can see within {@link #SIGHT_RANGE} blocks.</li>
 *   <li><b>Hearing:</b> human noise within {@link #HEARING_RANGE} blocks (footsteps, block breaking,
 *       doors, explosions...) sends them to where the sound came from, through vanilla's vibration
 *       system. Sneaking footsteps make no vibration, as in vanilla. Noises from other Restless,
 *       Facsimiles and animals are ignored. The one that hears it brings its pack along.</li>
 *   <li><b>Scent (R2):</b> they smell a player within {@link Scent#RANGE} blocks, through walls and
 *       round corners. A scent mask shrinks that to {@link Scent#MASKED_RANGE}. Smelling someone
 *       makes a Restless stop and sniff; it attacks once it has smelled them for
 *       {@link #SNIFFS_TO_FIND} checks in a row. A Restless that can neither see nor smell its target
 *       for {@link #LOSE_TARGET_TICKS} loses it and goes to where it last was.</li>
 * </ul>
 *
 * <p>Spawning (R3): dark only (vanilla monster rules), never near a lit base, pack size grows with
 * the act. By day, a Restless caught in sunlight drops its hunt and heads for shade.
 * At dawn, before it does, it gathers with the others at the nearest grave ({@link com.tmac2k.allclear.entity.ai.MournGoal}).
 *
 * <p>Hunt nights (R4, {@link HuntNight}): scent range doubled and bigger packs.
 */
public class RestlessEntity extends Monster implements GeoEntity, VibrationSystem {
    /** Scent checks happen this often (ticks). */
    private static final int SCENT_INTERVAL = 10;
    /** Checks in a row a player has to be smelled before the Restless finds them (1.5 seconds). */
    private static final int SNIFFS_TO_FIND = 3;
    /** Lose a target that can't be seen or smelled for this long (5 seconds). */
    private static final int LOSE_TARGET_TICKS = 100;
    /** Re-finding a player it chased within this long (15 seconds) skips the sniffing. */
    private static final int RECENT_CHASE_TICKS = 300;
    /** Pack size cap per act (index = act). Hunt nights add {@link #HUNT_PACK_BONUS}. */
    private static final int[] PACK_CAP_BY_ACT = {4, 4, 5, 6, 6, 8};
    private static final int HUNT_PACK_BONUS = 3;
    /** A light at least this bright within {@link #BASE_LIGHT_RADIUS} blocks means a lit base. */
    private static final int BASE_LIGHT_LEVEL = 8;
    private static final int BASE_LIGHT_RADIUS = 24;
    /** How far a Restless calls its pack when it finds a target or hears a noise. */
    private static final double PACK_CALL_RANGE = 24.0;
    /** How far they can see a player (blocks). Sight needs a clear line of sight. */
    private static final double SIGHT_RANGE = 24.0;
    /** How far they can hear a noise (blocks). The Warden uses 16. */
    private static final int HEARING_RANGE = 16;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.restless.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.restless.walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.restless.attack");
    private static final RawAnimation SNIFF = RawAnimation.begin().thenLoop("animation.restless.sniff");
    private static final RawAnimation CLIMB = RawAnimation.begin().thenLoop("animation.restless.climb");
    /** R5: synced so the client can play the sniff and climb animations. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DATA_SNIFFING =
            net.minecraft.network.syncher.SynchedEntityData.defineId(RestlessEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DATA_CLIMBING =
            net.minecraft.network.syncher.SynchedEntityData.defineId(RestlessEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private final DynamicGameEventListener<VibrationSystem.Listener> vibrationListener;
    private final VibrationSystem.User vibrationUser;
    private VibrationSystem.Data vibrationData;

    /** Where the last noise came from, until it has been investigated. Not saved. */
    @Nullable
    private BlockPos noisePos;

    // Scent and target memory. Not saved: a reloaded Restless starts fresh.
    @Nullable private UUID sniffing;
    private int sniffCount;
    private int lostTicks;
    @Nullable private UUID lastChased;
    private long lastChasedAt = Long.MIN_VALUE;

    public RestlessEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.vibrationUser = new Hearing();
        this.vibrationData = new VibrationSystem.Data();
        this.vibrationListener = new DynamicGameEventListener<>(new VibrationSystem.Listener(this));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, SIGHT_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new com.tmac2k.allclear.entity.ai.MournGoal(this)); // at dawn: stand over the graves of their dead
        goalSelector.addGoal(1, new RestrictSunGoal(this)); // keeps to shade by day: "silent by day"
        goalSelector.addGoal(1, new SeekShadeGoal(this, 1.1)); // caught in the open at dawn: find shade
        goalSelector.addGoal(1, new com.tmac2k.allclear.entity.ai.AvoidFlareGoal(this)); // a lit flare drives them back for a moment
        addAttackGoals();
        goalSelector.addGoal(3, new InvestigateNoiseGoal(this, 1.1));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        // Sight: they have to see the player. Hearing (below) brings them close enough to look.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::canSpot));
        // The freed Pilgrim crew are humans without the edit too. Asleep in a pod or carried, they are left alone.
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, CrewEntity.class, 10, true, false,
                e -> e instanceof CrewEntity crew && !crew.isAsleep()));
        // The Forgotten are unturned people too (docs/forgotten-spec.md): fair game at dusk, before they go to ground.
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, ForgottenEntity.class, 10, true, false, null));
    }

    /**
     * How it goes at what it hunts (priorities 1-2): claw through a soft wall, then close and bite. The
     * Thrower, Caller and Burrower (fun review P1-11) swap these out. Runs from the constructor: use no fields.
     */
    protected void addAttackGoals() {
        goalSelector.addGoal(1, new com.tmac2k.allclear.entity.ai.ClawGoal(this)); // smelled but can't reach: claw through the soft wall
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, false));
        goalSelector.addGoal(0, new com.tmac2k.allclear.entity.ai.UnstickGoal(this)); // a hunt that stops closing in breaks out of the trap
    }

    /** The tint its renderer multiplies the Restless skin by (ARGB); kinds that share the model differ by this. */
    public int tint() {
        return 0xFFFFFFFF;
    }

    // ---------------------------------------------------------------- hearing

    @Nullable
    public BlockPos getNoisePos() {
        return noisePos;
    }

    public void clearNoise() {
        noisePos = null;
    }

    /** Ticks left of a broken pack (its leader or the Choir's heart gone): it flees and won't hunt. */
    private int brokenTicks;

    /** The pack breaks: drop the hunt, run from {@code from}, and don't take a target for a while. */
    public void breakPack(net.minecraft.core.BlockPos from, int ticks) {
        brokenTicks = Math.max(brokenTicks, ticks);
        setTarget(null);
        noisePos = null;
        var away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(this, 16, 6, net.minecraft.world.phys.Vec3.atCenterOf(from));
        if (away != null) getNavigation().moveTo(away.x, away.y, away.z, 1.3);
    }

    public boolean isBroken() {
        return brokenTicks > 0;
    }

    /** Their leader fell: drop the hunt, gather at the body and stand there a while (a window to slip away). */
    public void mournAt(BlockPos at, int ticks) {
        brokenTicks = Math.max(brokenTicks, ticks);
        setTarget(null);
        noisePos = null;
        getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.9);
    }

    // ---------------------------------------------------------------- dozing (holds by day)

    /** How well it smells, as a share of the normal range. */
    protected double scentFactor() {
        return 1.0;
    }

    /** Hit while mourning: the grief turns to rage, and the others round it join in. */
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && brokenTicks > 0 && source.getEntity() instanceof LivingEntity attacker) {
            for (RestlessEntity r : level().getEntitiesOfClass(RestlessEntity.class, getBoundingBox().inflate(16))) {
                r.brokenTicks = 0;
                r.wake();
                if (r.canAttack(attacker)) r.setTarget(attacker);
            }
        }
        if (hurt) wake();
        return hurt;
    }

    /** A death cry: every Restless close by wakes and comes to look. Silent killing has a limit. */
    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (level().isClientSide) return;
        for (RestlessEntity r : level().getEntitiesOfClass(RestlessEntity.class, getBoundingBox().inflate(12))) {
            if (r == this) continue;
            r.wake();
            r.hearNoise(blockPosition(), false);
        }
    }

    /** How far it hears (the Listener hears twice as far). */
    protected int hearingRange() {
        return HEARING_RANGE;
    }

    /** Woken by a noise or a blow: alert until this tick. */
    private int awakeUntil;

    /**
     * By day, in the shade, with nothing to hunt, they doze: half hearing, scent halved, and they only
     * see what's right in front of them. Rain, a noise or a blow wakes them; so does night. This is what
     * makes a hold safe-ish to creep through by day and deadly by night.
     */
    public boolean isDozing() {
        Level l = level();
        return l.isDay() && !l.isRaining() && getTarget() == null && tickCount > awakeUntil
                && tickCount - getLastHurtByMobTimestamp() > 600 && !isSunlit()
                // Deep shade only (a hold, a cave, a roofed hall): under trees they stay awake, so forests stay dangerous.
                && l.getBrightness(net.minecraft.world.level.LightLayer.SKY, blockPosition()) < 8;
    }

    public void wake() {
        awakeUntil = tickCount + 1200;
    }

    /** How far this Restless can see a player: from 8 blocks in the pitch dark to 24 in full light. */
    public double sightRange(LivingEntity target) {
        if (isDozing()) return 3.0;
        int light = level().getMaxLocalRawBrightness(BlockPos.containing(target.getEyePosition()));
        double range = 8.0 + (SIGHT_RANGE - 8.0) * light / 15.0;
        if (target.isShiftKeyDown()) range *= 0.6;
        if (target instanceof Player p && com.tmac2k.allclear.registry.StoryItems.wearingVesper(p)) range *= 0.5;
        if (level() instanceof ServerLevel sl && HuntNight.isActive(sl)) range *= 1.25;
        return range;
    }

    private boolean canSpot(LivingEntity target) {
        double r = sightRange(target);
        return distanceToSqr(target) <= r * r;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (brokenTicks > 0) {
            brokenTicks--;
            if (getTarget() != null) setTarget(null);
        }
    }

    /** Standing over a grave at dawn (R6). */
    public boolean isMourning() {
        return goalSelector.getAvailableGoals().stream()
                .anyMatch(g -> g.isRunning() && g.getGoal() instanceof com.tmac2k.allclear.entity.ai.MournGoal);
    }

    /**
     * Walk toward a spot. With no path (just spawned and not yet on the ground, or nothing reaches it) the
     * climber's navigation walks straight at it, at whatever speed its last real path had (none for a fresh
     * mob, so it stood still): set the speed first.
     */
    public void headFor(double x, double y, double z, double speed) {
        var nav = getNavigation();
        var path = nav.createPath(BlockPos.containing(x, y, z), 0);
        nav.setSpeedModifier(speed);
        if (path != null) nav.moveTo(path, speed);
        else nav.stop();   // drop any old path: the straight-line walk takes over
    }

    /** Stop where it is, and stop pushing at whatever is in the way too (a plain stop leaves a climber doing that). */
    public void standStill() {
        getNavigation().stop();
        if (getNavigation() instanceof HuntNavigation hunt) hunt.headed = null;
    }

    /** The whole way round to its prey, however long, or null if there is none (or it has only just looked). See {@link HuntNavigation#wayRound}. */
    @Nullable
    public net.minecraft.world.level.pathfinder.Path wayRound(Entity prey) {
        return getNavigation() instanceof HuntNavigation hunt ? hunt.wayRound(prey) : null;
    }

    /** Has its claws in a wall, not just on the way to one. */
    public boolean isDigging() {
        return goalSelector.getAvailableGoals().stream()
                .anyMatch(g -> g.isRunning() && g.getGoal() instanceof com.tmac2k.allclear.entity.ai.ClawGoal claw && claw.digging());
    }

    /** Has the plain hunter's UnstickGoal (the Thrower, Caller and Burrower hunt their own ways). */
    private boolean unsticks() {
        return goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof com.tmac2k.allclear.entity.ai.UnstickGoal);
    }

    /** The goals running now, by class name (for test failure messages). */
    public java.util.List<String> runningGoals() {
        return goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning())
                .map(g -> g.getGoal().getClass().getSimpleName()).toList();
    }

    /** Head for a noise. The one that hears it first brings the rest of its pack. */
    public void hearNoise(BlockPos pos, boolean callPack) {
        if (getTarget() != null) return;
        // A dozing Restless only stirs for a noise close by; once it's up, it stays up a while.
        if (isDozing() && !callPack && distanceToSqr(pos.getCenter()) > 8 * 8) return;
        wake();
        boolean fresh = noisePos == null;
        noisePos = pos.immutable();
        getLookControl().setLookAt(pos.getCenter());
        if (fresh) {
            playAmbientSound(); // an audible "it heard you" cue
        }
        if (callPack && !com.tmac2k.allclear.story.SuitAbilities.hushed(this)) {
            AABB area = getBoundingBox().inflate(PACK_CALL_RANGE, 8.0, PACK_CALL_RANGE);
            for (RestlessEntity other : level().getEntitiesOfClass(RestlessEntity.class, area)) {
                if (other != this) {
                    other.hearNoise(pos, false);
                }
            }
        }
    }

    /** Only human noise counts. Other Restless, Facsimiles and animals are background noise. */
    private static boolean isHumanNoise(@Nullable Entity source) {
        if (source == null) return true; // explosions, pistons, machines, falling blocks...
        if (source instanceof Player player) return !player.isSpectator();
        if (source instanceof Projectile projectile) return projectile.getOwner() instanceof Player;
        return source instanceof ItemEntity || source instanceof PrimedTnt;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel serverLevel) {
            entityData.set(DATA_CLIMBING, horizontalCollision);
            entityData.set(DATA_SNIFFING, sniffing != null && getTarget() == null);
            VibrationSystem.Ticker.tick(serverLevel, vibrationData, vibrationUser);
            if (!isNoAi() && (tickCount + getId()) % SCENT_INTERVAL == 0) {
                senseTick(serverLevel);
            }
        }
    }

    // ---------------------------------------------------------------- scent and target memory

    /** Runs every {@link #SCENT_INTERVAL} ticks: smell for players, forget lost targets, mind the sun. */
    private void senseTick(ServerLevel level) {
        boolean hunt = HuntNight.isActive(level);
        LivingEntity target = getTarget();

        // Daylight: a Restless out in the sun gives up the hunt and looks for shade, unless it was
        // just hit (then it fights back).
        if (isSunlit() && getLastHurtByMobTimestamp() + 400 < tickCount) {   // hit them, and the sun won't save you for 20 s
            if (target != null) setTarget(null);
            sniffing = null;
            sniffCount = 0;
            return;
        }

        if (target instanceof Player player) {
            lastChased = player.getUUID();
            lastChasedAt = level.getGameTime();
            if (getSensing().hasLineOfSight(player) || canSmell(player, hunt)) {
                lostTicks = 0;
            } else {
                lostTicks += SCENT_INTERVAL;
                if (lostTicks >= LOSE_TARGET_TICKS) {
                    // Lost them: go and search where they were last.
                    BlockPos last = player.blockPosition();
                    lostTicks = 0;
                    setTarget(null);
                    hearNoise(last, false);
                }
            }
            return;
        }
        lostTicks = 0;
        if (target != null) return;

        Player smelled = nearestSmelledPlayer(level, hunt);
        if (smelled == null) {
            sniffing = null;
            sniffCount = 0;
            return;
        }
        boolean recent = smelled.getUUID().equals(lastChased)
                && level.getGameTime() - lastChasedAt < RECENT_CHASE_TICKS;
        if (!smelled.getUUID().equals(sniffing)) {
            sniffing = smelled.getUUID();
            sniffCount = 0;
        }
        sniffCount++;
        if (recent || sniffCount >= SNIFFS_TO_FIND) {
            sniffing = null;
            sniffCount = 0;
            setTarget(smelled);
        } else {
            // Caught a whiff: stop, turn towards it and sniff. Doesn't bring the pack yet.
            getNavigation().stop();
            getLookControl().setLookAt(smelled.getX(), smelled.getEyeY(), smelled.getZ());
            if (sniffCount == 1) {
                playSound(com.tmac2k.allclear.registry.ModSounds.RESTLESS_SNIFF.get(), 1.0F, 1.0F);
            }
        }
    }

    private boolean canSmell(Player player, boolean hunt) {
        double range = Scent.rangeFor(player, hunt) * (isDozing() ? 0.5 : 1.0) * scentFactor();
        return distanceToSqr(player) <= range * range;
    }

    @Nullable
    private Player nearestSmelledPlayer(ServerLevel level, boolean hunt) {
        Player best = null;
        double bestDist = Double.MAX_VALUE;
        double maxRange = Scent.RANGE * Scent.HUNT_MULTIPLIER;
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(maxRange))) {
            if (player.getAbilities().instabuild || player.isSpectator() || !player.isAlive()) continue;
            double dist = distanceToSqr(player);
            double range = Scent.rangeFor(player, hunt) * (isDozing() ? 0.5 : 1.0) * scentFactor();
            if (dist <= range * range && dist < bestDist && canAttack(player)) {
                best = player;
                bestDist = dist;
            }
        }
        return best;
    }

    /** In daylight with open sky above its head (and not raining). */
    public boolean isSunlit() {
        if (getTags().contains(com.tmac2k.allclear.story.Horizon.PACK_TAG)) return false;      // shaken out of the dish: the sun does not call it off
        if (!level().isDay() || level().isRaining()) return false;
        BlockPos eyes = BlockPos.containing(getX(), getEyeY(), getZ());
        return level().canSeeSky(eyes);
    }

    // ---------------------------------------------------------------- spawning (R3, R4)

    /** Biggest pack allowed for the current act, plus the hunt night bonus. */
    public static int packCap(Level level) {
        if (level.isClientSide) return PACK_CAP_BY_ACT[1];
        int act = AllClearState.get(level).getAct();
        var profile = com.tmac2k.allclear.story.MissionProfile.of(level);   // E S2
        int cap = profile.packCap(PACK_CAP_BY_ACT[Math.max(0, Math.min(PACK_CAP_BY_ACT.length - 1, act))]);
        return HuntNight.isActive(level) ? cap + profile.huntBonus() : cap;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return packCap(level());
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor levelAccessor, MobSpawnType reason) {
        if (!super.checkSpawnRules(levelAccessor, reason)) return false;
        if (reason != MobSpawnType.NATURAL) return true;
        if (nearLitBase(levelAccessor, blockPosition())) return false;
        // D1: STEWARD's watcher keeps them off its base.
        if (level() instanceof net.minecraft.server.level.ServerLevel sl && com.tmac2k.allclear.story.StewardOffer.watched(sl, blockPosition(), 48)) return false;
        // Don't stack packs: too many Restless around already means no more here.
        int nearby = levelAccessor.getEntitiesOfClass(RestlessEntity.class,
                getBoundingBox().inflate(PACK_CALL_RANGE, 8.0, PACK_CALL_RANGE)).size();
        // A Caller that called here lately draws a bigger pack out of the dark.
        return nearby < packCap(level()) + CallerEntity.packBonus(levelAccessor, blockPosition());
    }

    /**
     * A lit base: any block light of {@link #BASE_LIGHT_LEVEL}+ on a grid around the spot. Torches
     * light 13 blocks around them, so this keeps spawns roughly 20–30 blocks off a lit base rather
     * than right outside the last torch.
     */
    private static boolean nearLitBase(LevelAccessor level, BlockPos pos) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -BASE_LIGHT_RADIUS; dx <= BASE_LIGHT_RADIUS; dx += 8) {
            for (int dz = -BASE_LIGHT_RADIUS; dz <= BASE_LIGHT_RADIUS; dz += 8) {
                for (int dy = 0; dy <= 4; dy += 4) {
                    p.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (!level.hasChunkAt(p)) continue;
                    if (level.getBrightness(LightLayer.BLOCK, p) >= BASE_LIGHT_LEVEL) return true;
                }
            }
        }
        return false;
    }

    /** Vanilla's FleeSunGoal only runs while burning; the Restless don't burn, so drop that check. */
    private static final class SeekShadeGoal extends FleeSunGoal {
        private final RestlessEntity restless;

        SeekShadeGoal(RestlessEntity mob, double speed) {
            super(mob, speed);
            this.restless = mob;
        }

        @Override
        public boolean canUse() {
            return restless.getTarget() == null && restless.isSunlit() && setWantedPos();
        }
    }

    @Override
    public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> consumer) {
        if (level() instanceof ServerLevel serverLevel) {
            consumer.accept(vibrationListener, serverLevel);
        }
    }

    @Override
    public VibrationSystem.Data getVibrationData() {
        return vibrationData;
    }

    @Override
    public VibrationSystem.User getVibrationUser() {
        return vibrationUser;
    }

    private class Hearing implements VibrationSystem.User {
        private final PositionSource positionSource =
                new EntityPositionSource(RestlessEntity.this, RestlessEntity.this.getEyeHeight());

        @Override
        public int getListenerRadius() {
            return isDozing() ? hearingRange() / 2 : hearingRange();
        }

        @Override
        public PositionSource getPositionSource() {
            return positionSource;
        }

        @Override
        public boolean canTriggerAvoidVibration() {
            return true; // sneaking past counts for the vanilla "Sneak 100" advancement
        }

        @Override
        public boolean canReceiveVibration(ServerLevel level, BlockPos pos, Holder<GameEvent> event,
                                           GameEvent.Context context) {
            return !isNoAi() && !isDeadOrDying() && getTarget() == null
                    && level.getWorldBorder().isWithinBounds(pos)
                    && isHumanNoise(context.sourceEntity());
        }

        @Override
        public void onReceiveVibration(ServerLevel level, BlockPos pos, Holder<GameEvent> event,
                                       @Nullable Entity source, @Nullable Entity projectileOwner, float distance) {
            hearNoise(pos, true);
        }
    }

    // ---------------------------------------------------------------- pack and combat

    /** Pack behavior: when one Restless locks onto a player, the rest of the pack nearby joins in. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity previous = getTarget();
        super.setTarget(target);
        if (target != null) {
            noisePos = null;
        }
        if (target instanceof Player && previous == null && !level().isClientSide && !com.tmac2k.allclear.story.SuitAbilities.hushed(this)) {
            AABB area = getBoundingBox().inflate(PACK_CALL_RANGE, 8.0, PACK_CALL_RANGE);
            for (RestlessEntity other : level().getEntitiesOfClass(RestlessEntity.class, area)) {
                if (other != this && other.getTarget() == null) {
                    other.setTarget(target);
                }
            }
        }
    }

    /** The Truce edit bonds carriers and Facsimiles register as "safe": never fight them. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof FacsimileEntity) && super.canAttack(target);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            triggerAnim("attack", "attack");
            playSound(com.tmac2k.allclear.registry.ModSounds.RESTLESS_LUNGE.get(), 1.0F, 0.9F + getRandom().nextFloat() * 0.2F);
        }
        return hit;
    }

    // ---------------------------------------------------------------- saving

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        RegistryOps<Tag> ops = registryAccess().createSerializationContext(NbtOps.INSTANCE);
        VibrationSystem.Data.CODEC.encodeStart(ops, vibrationData)
                .resultOrPartial(err -> AllClear.LOGGER.error("Failed to save Restless hearing: {}", err))
                .ifPresent(listener -> tag.put("listener", listener));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("listener", Tag.TAG_COMPOUND)) {
            RegistryOps<Tag> ops = registryAccess().createSerializationContext(NbtOps.INSTANCE);
            VibrationSystem.Data.CODEC.parse(ops, tag.getCompound("listener"))
                    .resultOrPartial(err -> AllClear.LOGGER.error("Failed to load Restless hearing: {}", err))
                    .ifPresent(data -> vibrationData = data);
        }
    }

    // ---------------------------------------------------------------- sounds and animation

    // R5: their own sounds (assets/allclear/sounds.json).
    @Override
    protected SoundEvent getAmbientSound() {
        return com.tmac2k.allclear.registry.ModSounds.RESTLESS_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return com.tmac2k.allclear.registry.ModSounds.RESTLESS_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return com.tmac2k.allclear.registry.ModSounds.RESTLESS_DEATH.get();
    }

    /** A skittering of hands and feet. */
    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(com.tmac2k.allclear.registry.ModSounds.RESTLESS_STEP.get(), 0.5F, 1.0F);
    }

    // R5: they climb walls like spiders (A1.2: they pour over everything).
    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SNIFFING, false);
        builder.define(DATA_CLIMBING, false);
    }

    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new HuntNavigation(level);
    }

    /**
     * When a Restless may next look for a long way round (game time): they take turns, so a pack never does it all in
     * one tick. A look that finds nothing is the dear one, and a pack round a sealed shelter finds nothing every time:
     * longer till the next, then.
     */
    private static long longSearchFrom;

    /** How a Restless finds its way: a climber's navigation, less the ways that leaves it hanging on a wall all night. */
    final class HuntNavigation extends net.minecraft.world.entity.ai.navigation.WallClimberNavigation {
        /** The long way round: how far it may walk, how many times the usual search it may cost, and how often one Restless looks (ticks). */
        private static final float LONG_WAY = 240F, LONG_SEARCH = 12F;
        private static final int LOOK_AGAIN = 200, LOOK_AGAIN_MOVED = 60;
        /** Ticks it stops pushing for, once it hangs under an overhang: long enough to drop. */
        private static final int LET_GO = 20;

        /**
         * Where it walks straight to once it has no path. The climber keeps its own copy, and an ordinary stop leaves
         * it be: that push is what climbs out of a pit. But nothing could ever clear it, so one that had to let go of
         * a wall went on pushing at it and hung there. {@link #standStill} clears this one.
         */
        @Nullable private BlockPos headed;
        private int letGo;
        private int lookedAt = -LOOK_AGAIN;
        private BlockPos lookedFrom = BlockPos.ZERO;

        HuntNavigation(Level level) {
            super(RestlessEntity.this, level);
        }

        /**
         * Twice vanilla's search budget: going round something as big as the lander (stern to the breach) ran out of
         * nodes, and the best partial path ended under the belly, right below the prey (playtest, Dec 5). Four times
         * was too dear in a siege, where every search fails and uses it all (review, Dec 5).
         */
        @Override
        protected net.minecraft.world.level.pathfinder.PathFinder createPathFinder(int maxVisitedNodes) {
            return super.createPathFinder(maxVisitedNodes * 2);
        }

        @Override
        public net.minecraft.world.level.pathfinder.Path createPath(BlockPos pos, int accuracy) {
            headed = pos;
            return super.createPath(pos, accuracy);
        }

        @Override
        public net.minecraft.world.level.pathfinder.Path createPath(Entity entity, int accuracy) {
            headed = entity.blockPosition();
            return super.createPath(entity, accuracy);
        }

        /**
         * With no path, a climber walks straight at its prey and climbs whatever is in the way. Up a wall to a
         * player on a roof, that's the point. Under a ceiling with the prey above it (the lander's belly and
         * flank overhang, a player's floor) it only clings there all night, and on a roof over its prey it only
         * paces: so not then. UnstickGoal walks it out, and the next path starts from open ground.
         */
        @Override
        public boolean moveTo(Entity entity, double speed) {
            var path = createPath(entity, 0);
            if (path != null) return moveTo(path, speed);
            // Only for a kind that can walk itself out (UnstickGoal): a Burrower stopped on a wall just hangs there.
            if (unsticks() && floorBetween(entity)) { standStill(); return false; }
            return super.moveTo(entity, speed);
        }

        @Override
        public void tick() {
            if (isDone() && unsticks()) {
                if (headed == null) return;   // standing still
                if (letGo > 0) { letGo--; return; }
                if (!onGround() && RestlessEntity.this.onClimbable() && underOverhang()) { letGo = LET_GO; return; }
            }
            super.tick();
        }

        /**
         * Something solid right over its head: nowhere left to climb. (Drawn in at the sides: the wall it is pressed
         * against is not over it. Nor is a block its head is already in: it can still climb out of that.)
         */
        private boolean underOverhang() {
            AABB box = getBoundingBox();
            for (var shape : level.getBlockCollisions(RestlessEntity.this, box.deflate(0.05, 0, 0.05).move(0, 0.3, 0)))
                if (!shape.isEmpty() && shape.min(net.minecraft.core.Direction.Axis.Y) >= box.maxY - 1e-3) return true;
            return false;
        }

        /**
         * The whole way to its prey. An ordinary search only looks at ways shorter than its sight (24 blocks of
         * walking), so from behind the lander it never saw the one round to the ramp, however long it hunted. This
         * looks much further and costs much more: only for a Restless that is stuck, only now and then, one at a time.
         * The far limit is what finds it (round the wings and in at the front is over a hundred blocks); a shorter one
         * costs as much and comes back with nothing.
         */
        @Nullable
        net.minecraft.world.level.pathfinder.Path wayRound(Entity prey) {
            long now = level.getGameTime();
            if (now < longSearchFrom && now > longSearchFrom - 100 || !canUpdatePath()) return null;
            // From the same spot the answer is the same; from another it may well not be (off a ledge, out from under a wing).
            if (tickCount - lookedAt < (lookedFrom.closerThan(blockPosition(), 4) ? LOOK_AGAIN : LOOK_AGAIN_MOVED)) return null;
            lookedAt = tickCount;
            lookedFrom = blockPosition();
            longSearchFrom = now + 5;
            standStill();   // or it would be handed back the path it is on
            setMaxVisitedNodesMultiplier(LONG_SEARCH);
            try {
                var path = createPath(java.util.Set.of(prey.blockPosition()), 16, true, 1, LONG_WAY);
                if (path != null && path.canReach()) return path;
                longSearchFrom = now + 40;
                return null;
            } finally {
                resetMaxVisitedNodesMultiplier();
            }
        }
    }

    /**
     * True if its prey is close by but above a ceiling just over this Restless's head, or below the floor it stands
     * on: no wall to climb, only a floor between them.
     */
    private boolean floorBetween(net.minecraft.world.entity.Entity prey) {
        double dx = prey.getX() - getX(), dz = prey.getZ() - getZ();
        if (dx * dx + dz * dz > 12 * 12) return false;
        int step;
        if (prey.getY() >= getY() + 2) step = 1;
        else if (prey.getY() <= getY() - 2 && (onGround() || onClimbable())) step = -1;   // on a roof over it, or clinging above it; mid-drop, it just lands
        else return false;
        BlockPos at = step > 0 ? blockPosition().above() : blockPosition();
        for (int k = 1; k <= 3; k++) {
            BlockPos p = at.offset(0, step * k, 0);
            if (!level().getBlockState(p).getCollisionShape(level(), p).isEmpty()) return true;
        }
        return false;
    }

    @Override
    public boolean onClimbable() {
        return entityData.get(DATA_CLIMBING);
    }

    public boolean isSniffing() {
        return entityData.get(DATA_SNIFFING);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5,
                state -> state.setAndContinue(onClimbable() && !onGround() ? CLIMB
                        : isSniffing() ? SNIFF : state.isMoving() ? WALK : IDLE)));
        controllers.add(new AnimationController<>(this, "attack", 0, state -> PlayState.STOP)
                .triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}

package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.forgotten.ForgottenConfig;
import com.tmac2k.allclear.forgotten.ForgottenLoot;
import com.tmac2k.allclear.forgotten.Theft;
import com.tmac2k.allclear.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Forgotten (docs/forgotten-spec.md, review 0156): unturned people left on Earth who live by scavenging.
 * Masked, timid and quick. A world nuisance, never a fight: they never attack, never open doors, never break
 * blocks.
 *
 * <p>One state machine, run every server tick in {@link #customServerAiStep()}:
 * <ul>
 *   <li><b>Scavenging:</b> wanders. Looks for a container it can reach through open doors (a closed door
 *       blocks the path, so closing up is the whole defence), but only while a player is near enough to catch it
 *       at it, and nobody is watching.</li>
 *   <li><b>Scatter:</b> a player within spot range is looking its way (or is very close), or a guard dog sitting
 *       nearby sees it: it bolts, each one of a group on its own bearing, until it's been out of sight a while.</li>
 *   <li><b>Creeping / Rummaging:</b> crouched, to the container; the lid opens, a rummage sound and a line for
 *       anyone close by, it takes its pick ({@link ForgottenLoot}), leaves the lid open and a scrap of cloth.</li>
 *   <li><b>Getaway:</b> carrying something: leaves in a vehicle nearby it can take ({@link Theft}), once, or runs,
 *       dropping a piece of its haul now and then while chased. Corner it or hit it and it screams through the mask
 *       and drops what it took; spared, it sometimes leaves a little something too.</li>
 * </ul>
 */
public class ForgottenEntity extends PathfinderMob {
    public static final int VARIANTS = 6;
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(ForgottenEntity.class, EntityDataSerializers.INT);
    /** A player has to be this close to a container for them to creep in: theft happens where it can be caught. */
    static final int CATCH_RANGE = 48;
    /** Persistent data on a robbed container: what was taken, for the player who opens it next. */
    public static final String ROBBED = "allclear_robbed";
    private static final double SCATTER_SPEED = 1.1, GETAWAY_SPEED = 1.15, CREEP_SPEED = 0.55;

    public enum State { SCAVENGING, SCATTER, CREEPING, RUMMAGING, GETAWAY, DRIVING }

    private State state = State.SCAVENGING;
    private int stateTicks;
    private int unseenTicks;
    private Vec3 fleeFrom;
    @Nullable private BlockPos container;
    private final Set<BlockPos> visited = new HashSet<>();
    private boolean stoleOnce;
    /** It has taken a vehicle once already: it never takes another (no re-steal loop). */
    private boolean tookVehicle;
    /** It has left a gift for being spared. */
    private boolean gifted;
    @Nullable private Entity wantedVehicle;
    private int vehicleTicks;
    /** Set only while it climbs in on purpose: the vehicle mixin seats it only then. */
    private boolean boarding;
    @Nullable private UUID stolenVehicle;
    @Nullable private BlockPos theftDestination;
    private int theftTicks;
    private int driveTicks;
    private Vec3 progressFrom = Vec3.ZERO;
    private int progressTick;
    private int cornerTicks;
    private int cryCooldown;
    private int trailTicks;
    /** Which bearing it runs on when scattering: 0, 1 or 2 (left, straight away, right). */
    private int scatterSlot = 1;

    public ForgottenEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.getNavigation().setCanFloat(true);
        this.setCanPickUpLoot(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
    }

    public int getVariant() {
        return entityData.get(VARIANT);
    }

    public void setVariant(int v) {
        entityData.set(VARIANT, Math.floorMod(v, VARIANTS));
    }

    public State state() {
        return state;
    }

    @Nullable
    public BlockPos theftDestination() {
        return theftDestination;
    }

    /** Ticks since the theft trip began, advanced once a tick by the flight script. */
    public int tickTheft() {
        return theftTicks++;
    }

    public boolean boarding() {
        return boarding;
    }

    public boolean carrying() {
        return !getMainHandItem().isEmpty();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Wolf.class, 12F, 1.0, 1.3, w -> ((Wolf) w).isTame()));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, RestlessEntity.class, 16F, 1.1, 1.35));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, FirstSettlerEntity.class, 12F, 1.0, 1.2));   // they've learned what blue aprons mean
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                return state == State.SCAVENGING && super.canUse();
            }
        });
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        setVariant(random.nextInt(VARIANTS));
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    // ---- the state machine -------------------------------------------------------------------------

    private void enter(State s) {
        if (state == State.RUMMAGING && s != State.RUMMAGING && container != null && !stoleOnce) closeContainer();
        state = s;
        stateTicks = 0;
        setPose(s == State.CREEPING || s == State.RUMMAGING ? Pose.CROUCHING : Pose.STANDING);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        stateTicks++;
        if (cryCooldown > 0) cryCooldown--;
        if (isPassenger()) {
            drive();
            return;
        }
        if (state == State.DRIVING) enter(carrying() ? State.GETAWAY : State.SCAVENGING);

        Player seen = spottedBy();
        Entity watcher = seen != null ? seen : guardDog();
        if (watcher != null && state == State.GETAWAY) fleeFrom = watcher.position();   // already running: keep making for a vehicle
        else if (watcher != null && state != State.SCATTER) scatter(watcher);
        if (watcher != null) unseenTicks = 0;
        else unseenTicks++;

        switch (state) {
            case SCATTER -> tickScatter(watcher);
            case SCAVENGING -> tickScavenging();
            case CREEPING -> tickCreeping();
            case RUMMAGING -> tickRummaging();
            case GETAWAY -> tickGetaway();
            default -> {}
        }
        checkCornered();
    }

    /** A player who has seen it: within spot range with a clear line, and looking its way or very close. */
    @Nullable
    public Player spottedBy() {
        double range = ForgottenConfig.spotRange();
        for (Player p : level().players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            double r = p.isShiftKeyDown() ? range / 2 : range;
            double d2 = p.distanceToSqr(this);
            if (d2 > r * r || !hasLineOfSight(p)) continue;
            if (d2 < 6 * 6) return p;
            Vec3 to = getEyePosition().subtract(p.getEyePosition()).normalize();
            if (p.getViewVector(1F).dot(to) > 0.55) return p;
        }
        return null;
    }

    /** A tamed dog sitting on guard nearby that can see it: as good as a watching player. */
    @Nullable
    private Wolf guardDog() {
        if (tickCount % 10 != 0) return null;
        for (Wolf w : level().getEntitiesOfClass(Wolf.class, getBoundingBox().inflate(12), w -> w.isTame() && w.isOrderedToSit())) {
            if (w.hasLineOfSight(this)) return w;
        }
        return null;
    }

    private void scatter(Entity from) {
        // A group splits up: take a bearing no nearby runner is using yet (straight away first).
        boolean[] taken = new boolean[3];
        for (ForgottenEntity o : level().getEntitiesOfClass(ForgottenEntity.class, getBoundingBox().inflate(16), o -> o != this && o.state == State.SCATTER))
            taken[o.scatterSlot] = true;
        scatterSlot = !taken[1] ? 1 : !taken[0] ? 0 : !taken[2] ? 2 : random.nextInt(3);
        fleeFrom = from.position();
        enter(State.SCATTER);
        unseenTicks = 0;
        level().playSound(null, blockPosition(), ModSounds.FORGOTTEN_STARTLED.get(), SoundSource.NEUTRAL, 0.8F, 0.9F + random.nextFloat() * 0.2F);
        fleeStep(SCATTER_SPEED);
    }

    /** Each one of a group runs on its own bearing: away from the player, turned by 70 degrees either way. */
    private void fleeStep(double speed) {
        if (fleeFrom == null) fleeFrom = position().add(1, 0, 0);
        Vec3 away = position().subtract(fleeFrom);
        if (away.horizontalDistanceSqr() < 1.0E-4) away = new Vec3(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5);
        double turn = Math.toRadians((scatterSlot - 1) * 70.0);
        double cos = Math.cos(turn), sin = Math.sin(turn);
        Vec3 dir = new Vec3(away.x * cos - away.z * sin, 0, away.x * sin + away.z * cos).normalize();
        Vec3 target = DefaultRandomPos.getPosTowards(this, 16, 7, position().add(dir.scale(16)), Math.PI / 8);
        if (target == null) target = DefaultRandomPos.getPosAway(this, 16, 7, fleeFrom);
        if (target != null) getNavigation().moveTo(target.x, target.y, target.z, speed);
    }

    private void tickScatter(@Nullable Entity seen) {
        if (seen != null) fleeFrom = seen.position();
        if (getNavigation().isDone() || stateTicks % 30 == 0) fleeStep(carrying() ? GETAWAY_SPEED : SCATTER_SPEED);
        if (unseenTicks > 200) enter(carrying() ? State.GETAWAY : State.SCAVENGING);
    }

    /** Day by the clock: a daytime thunderstorm doesn't send them home (vanilla isDay() would). */
    private boolean daytime() {
        return level().getDayTime() % 24000L <= 12500L;
    }

    // ---- night raids on the Pilgrim (ForgottenSpawner.spawnRaid) ---------------------------------------

    /** The wreck's middle while raiding it, else null. Not saved: a raider loaded back in later is an ordinary straggler. */
    @Nullable private BlockPos raidCentre;
    @Nullable private BlockPos raidInside;
    /** It goes inside, not just round. */
    private boolean boarder;
    private int raidTicks, raidLength, boardTicks;
    private boolean aboard;

    /** Sets it raiding the Pilgrim: circling her, or (a boarder) slipping into her cabin to take something, then running. */
    public void raid(BlockPos centre, BlockPos inside, boolean boarder) {
        this.raidCentre = centre;
        this.raidInside = inside;
        this.boarder = boarder;
        this.raidLength = 20 * (70 + random.nextInt(80));
    }

    public boolean raiding() {
        return raidCentre != null;
    }

    /** A boarder that has made it inside. */
    public boolean aboard() {
        return aboard;
    }

    private void tickRaid() {
        raidTicks++;
        if (daytime() || raidTicks > raidLength) {
            endRaid();
            return;
        }
        if (boarder && !stoleOnce) {
            tickBoarding();
            return;
        }
        // Round her at a distance, from one dark spot to the next.
        if (getNavigation().isDone() || stateTicks % 120 == 0) {
            double a = random.nextDouble() * Math.PI * 2, r = 12 + random.nextDouble() * 12;
            int x = raidCentre.getX() + (int) Math.round(Math.cos(a) * r), z = raidCentre.getZ() + (int) Math.round(Math.sin(a) * r);
            int y = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            getNavigation().moveTo(x + 0.5, y, z + 0.5, 0.6);
        }
    }

    /** Into the cabin; a look round; the best locker it can reach inside her, or straight back out. */
    private void tickBoarding() {
        boardTicks++;
        if (!aboard) {
            if (position().distanceToSqr(Vec3.atBottomCenterOf(raidInside)) < 2.5 * 2.5) {
                aboard = true;
                boardTicks = 0;
                getNavigation().stop();
                setPose(Pose.CROUCHING);
                for (Player p : level().players())
                    if (p instanceof ServerPlayer sp && !p.isSpectator() && sp.distanceToSqr(Vec3.atCenterOf(raidInside)) < CATCH_RANGE * CATCH_RANGE)
                        sp.displayClientMessage(Component.translatable("message.allclear.forgotten.in_ship").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            if (boardTicks > 20 * 50) {
                boarder = false;   // no way in: it circles with the rest
                return;
            }
            if (getNavigation().isDone() || boardTicks % 60 == 0)
                getNavigation().moveTo(raidInside.getX() + 0.5, raidInside.getY(), raidInside.getZ() + 0.5, CREEP_SPEED);
            return;
        }
        if (boardTicks < 50) {
            if (boardTicks % 15 == 0) getLookControl().setLookAt(position().add(random.nextDouble() * 8 - 4, 0.5, random.nextDouble() * 8 - 4));
            return;
        }
        BlockPos locker = level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) ? lockerAboard() : null;
        if (locker != null) {
            container = locker;
            enter(State.CREEPING);   // the day's own creep, rummage and getaway from here
            getNavigation().moveTo(locker.getX() + 0.5, locker.getY(), locker.getZ() + 0.5, CREEP_SPEED);
        } else {
            endRaid();
        }
    }

    /** The most tempting container inside the wreck it can walk to, or null. */
    @Nullable
    private BlockPos lockerAboard() {
        if (!(level() instanceof ServerLevel sl)) return null;
        BlockPos best = null;
        double bestScore = 0;
        for (BlockPos p : BlockPos.betweenClosed(raidInside.offset(-20, -4, -12), raidInside.offset(20, 8, 12))) {
            if (visited.contains(p) || !sl.getBlockState(p).hasBlockEntity()) continue;
            Container c = ForgottenLoot.container(sl, p);
            if (c == null || !com.tmac2k.allclear.world.WorldEvents.inWreck(sl, p)) continue;
            double score = ForgottenLoot.value(c) / (1.0 + Math.sqrt(p.distSqr(blockPosition())) / 8.0);
            if (score <= bestScore) continue;
            Path path = getNavigation().createPath(p, 1);
            if (path == null || !path.canReach()) {
                visited.add(p.immutable());
                continue;
            }
            best = p.immutable();
            bestScore = score;
        }
        return best;
    }

    /** The raid's over: it runs from the wreck, and once out of sight goes to ground for the night like any other. */
    private void endRaid() {
        fleeFrom = Vec3.atCenterOf(raidCentre);
        raidCentre = null;
        boarder = false;
        scatterSlot = random.nextInt(3);
        enter(State.SCATTER);
        unseenTicks = 0;
        fleeStep(SCATTER_SPEED);
    }

    private void tickScavenging() {
        if (raidCentre != null) {
            tickRaid();
            return;
        }
        if (!daytime() && !carrying() && unseenTicks > 40) {
            discard();   // night: they go to ground
            return;
        }
        if (stoleOnce || stateTicks % 40 != 0 || !onGround()) return;
        if (level() instanceof ServerLevel sl && !sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        BlockPos found = findContainer();
        if (found != null) {
            container = found;
            enter(State.CREEPING);
            getNavigation().moveTo(found.getX() + 0.5, found.getY(), found.getZ() + 0.5, CREEP_SPEED);
        }
    }

    /**
     * The most tempting container it can reach (doors already open): what's in it over how far it is, and only
     * with a player near enough to catch it at it. At most three paths are tried a scan.
     */
    @Nullable
    private BlockPos findContainer() {
        int range = ForgottenConfig.creepRange();
        BlockPos me = blockPosition();
        record Candidate(BlockPos pos, double score) {}
        List<Candidate> found = new ArrayList<>();
        int cr = (range >> 4) + 1;
        for (int cx = -cr; cx <= cr; cx++)
            for (int cz = -cr; cz <= cr; cz++) {
                LevelChunk chunk = level().getChunkSource().getChunkNow((me.getX() >> 4) + cx, (me.getZ() >> 4) + cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    double d = pos.distSqr(me);
                    if (d > range * range || visited.contains(pos)) continue;
                    Container c = ForgottenLoot.container(level(), pos);
                    if (c == null) continue;
                    int value = ForgottenLoot.value(c);
                    if (value <= 0 || !playerNear(pos)) continue;
                    found.add(new Candidate(pos.immutable(), value / (1.0 + Math.sqrt(d) / 8.0)));
                }
            }
        found.sort(Comparator.comparingDouble(Candidate::score).reversed());
        for (int i = 0; i < Math.min(3, found.size()); i++) {
            BlockPos pos = found.get(i).pos();
            if (com.tmac2k.allclear.story.FirstSettlers.near(this, pos)) continue;
            Path path = getNavigation().createPath(pos, 1);
            if (path == null) continue;          // not on the ground or no route this tick: try again later
            if (path.canReach()) return pos;
            visited.add(pos);                    // a real route that stops short: a closed door
        }
        return null;
    }

    private boolean playerNear(BlockPos pos) {
        for (Player p : level().players()) {
            if (!p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(pos)) < CATCH_RANGE * CATCH_RANGE) return true;
        }
        return false;
    }

    private void tickCreeping() {
        if (container == null) {
            enter(State.SCAVENGING);
            return;
        }
        double d = position().distanceToSqr(Vec3.atCenterOf(container));
        if (d < 2.4 * 2.4) {
            getNavigation().stop();
            openContainer(true);
            enter(State.RUMMAGING);
            return;
        }
        if (stateTicks > 600) {
            visited.add(container);
            container = null;
            enter(State.SCAVENGING);
            return;
        }
        if (getNavigation().isDone() && onGround()) {
            Path path = getNavigation().createPath(container, 1);
            if (path != null && !path.canReach()) {
                visited.add(container);
                container = null;
                enter(State.SCAVENGING);
            } else if (path != null) {
                getNavigation().moveTo(path, CREEP_SPEED);
            }
        }
    }

    private void tickRummaging() {
        if (container == null) {
            enter(State.SCAVENGING);
            return;
        }
        getLookControl().setLookAt(Vec3.atCenterOf(container));
        if (stateTicks == 8) {
            level().playSound(null, container, ModSounds.FORGOTTEN_RUMMAGE.get(), SoundSource.BLOCKS, 1.6F, 1.0F);
            tellNearby(container);
        }
        if (stateTicks < 30) return;
        Container c = ForgottenLoot.container(level(), container);
        ItemStack took = c == null ? ItemStack.EMPTY : ForgottenLoot.take(c, random, ForgottenConfig.maxStackTaken());
        visited.add(container);
        if (!took.isEmpty()) {
            // The lid is left open and the container remembers what went: the player can tell someone was here.
            BlockEntity be = level().getBlockEntity(container);
            if (be != null) {
                CompoundTag robbed = new CompoundTag();
                robbed.putString("Item", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(took.getItem()).toString());
                robbed.putInt("Count", took.getCount());
                be.getPersistentData().put(ROBBED, robbed);
                be.setChanged();
            }
            setItemInHand(InteractionHand.MAIN_HAND, took);
            setDropChance(EquipmentSlot.MAINHAND, 2.0F);
            stoleOnce = true;
            fleeFrom = Vec3.atCenterOf(container);
            container = null;
            enter(State.GETAWAY);
        } else {
            closeContainer();
            container = null;
            enter(State.SCAVENGING);
        }
    }

    /** "Something's rummaging in a chest to the north-east." for players near enough to do something about it. */
    private void tellNearby(BlockPos at) {
        for (Player p : level().players()) {
            if (!(p instanceof ServerPlayer sp) || p.isSpectator() || sp.distanceToSqr(Vec3.atCenterOf(at)) > CATCH_RANGE * CATCH_RANGE) continue;
            Component dir = Component.translatable("direction.allclear." + Theft.heading(sp.position(), at));
            sp.displayClientMessage(Component.translatable("message.allclear.forgotten.rummaging", dir).withStyle(ChatFormatting.GRAY), true);
        }
    }

    private void openContainer(boolean open) {
        if (container == null) return;
        BlockState s = level().getBlockState(container);
        if (s.getBlock() instanceof ChestBlock) {
            level().blockEvent(container, s.getBlock(), 1, open ? 1 : 0);
            level().playSound(null, container, open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 1.0F, 0.95F);
        } else if (s.hasProperty(BarrelBlock.OPEN) && level().getBlockEntity(container) instanceof BarrelBlockEntity) {
            level().setBlock(container, s.setValue(BarrelBlock.OPEN, open), 3);
            level().playSound(null, container, open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 1.0F, 0.95F);
        }
    }

    private void closeContainer() {
        openContainer(false);
    }

    private void tickGetaway() {
        if (!carrying()) {
            enter(State.SCAVENGING);
            return;
        }
        dropTrail();
        if (!tookVehicle) {
            if (wantedVehicle != null && (!wantedVehicle.isAlive() || !Theft.canTake(wantedVehicle))) wantedVehicle = null;
            if (wantedVehicle == null && stateTicks % 20 == 1) {
                wantedVehicle = findVehicle();
                vehicleTicks = 0;
            }
            if (wantedVehicle != null) {
                if (distanceToSqr(wantedVehicle) < 2.8 * 2.8) {
                    board(wantedVehicle);
                    return;
                }
                if (getNavigation().isDone() || stateTicks % 20 == 0) getNavigation().moveTo(wantedVehicle, GETAWAY_SPEED);
                if (++vehicleTicks > 400) wantedVehicle = null;   // can't get to it: run instead
                return;
            }
        }
        Player near = level().getNearestPlayer(this, 64);
        if (near != null) fleeFrom = near.position();
        if (getNavigation().isDone() || stateTicks % 30 == 0) fleeStep(GETAWAY_SPEED);
    }

    /** Chased hard, it loses bits of its haul: one item every three seconds while a player is within 16 blocks. */
    private void dropTrail() {
        ItemStack held = getMainHandItem();
        Player p = level().getNearestPlayer(this, 16);
        if (p == null || p.isSpectator() || held.getCount() < 2) {
            trailTicks = 0;
            return;
        }
        if (++trailTicks % 60 == 0) spawnAtLocation(held.split(1), 0.3F);
    }

    @Nullable
    private Entity findVehicle() {
        AABB box = getBoundingBox().inflate(Theft.VEHICLE_RANGE);
        List<Entity> options = level().getEntities(this, box, Theft::canTake);
        options.sort(Comparator.comparingDouble(this::distanceToSqr));
        for (int i = 0; i < Math.min(3, options.size()); i++) {
            Path path = getNavigation().createPath(options.get(i), 2);
            if (path != null && path.canReach()) return options.get(i);
        }
        return null;
    }

    private void board(Entity vehicle) {
        boarding = true;
        boolean in = startRiding(vehicle);
        boarding = false;
        if (!in) {
            wantedVehicle = null;
            return;
        }
        ServerLevel level = (ServerLevel) level();
        Vec3 away = fleeFrom == null ? vehicle.position().subtract(position()) : vehicle.position().subtract(fleeFrom);
        theftDestination = Theft.destination(level, vehicle.position(), away);
        stolenVehicle = vehicle.getUUID();
        tookVehicle = true;
        theftTicks = 0;
        driveTicks = 0;
        progressFrom = vehicle.position();
        progressTick = tickCount;
        wantedVehicle = null;
        enter(State.DRIVING);
        Theft.announce(level, vehicle, theftDestination);
    }

    /** Riding a stolen vehicle: aircraft fly by the script in {@link Theft#flight}; boats and horses are steered here. */
    private void drive() {
        Entity v = getVehicle();
        if (v == null || theftDestination == null || !v.getUUID().equals(stolenVehicle)) {
            stopRiding();   // put in something it didn't choose to take: get out
            return;
        }
        if (state != State.DRIVING) enter(State.DRIVING);
        driveTicks++;
        // Engines still spooling (or just mounted): a player right at the door pulls it out.
        if (driveTicks < Theft.SPOOL_TICKS) {
            Player p = level().getNearestPlayer(this, 3.5);
            if (p != null && !p.isSpectator()) {
                stopRiding();
                dropStolen(true);
                cry(0);
                scatter(p);
                return;
            }
        }
        double dx = theftDestination.getX() + 0.5 - v.getX(), dz = theftDestination.getZ() + 0.5 - v.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (Theft.unseen(v)) {
            finishUnseen(v);
            return;
        }
        if (dist < 6 && (v.onGround() || !Theft.isAircraft(v))) {
            arrive(v);
            return;
        }
        if (v instanceof Boat boat) steerBoat(boat, dx, dz, dist);
        else if (v instanceof AbstractHorse horse && (horse.getNavigation().isDone() || tickCount % 40 == 0)) {
            Vec3 step = DefaultRandomPos.getPosTowards(horse, 20, 7, v.position().add(dx / dist * 24, 0, dz / dist * 24), Math.PI / 3);
            if (step != null) horse.getNavigation().moveTo(step.x, step.y, step.z, 1.6);
        }
        // Stuck (a boat run aground, a horse boxed in, an aircraft wedged): leave the vehicle there and run.
        int patience = Theft.isAircraft(v) ? Theft.SPOOL_TICKS + 200 : 120;
        if (tickCount - progressTick > patience) {
            if (v.position().distanceToSqr(progressFrom) < 2 * 2) {
                arrive(v);
                return;
            }
            progressFrom = v.position();
            progressTick = tickCount;
        }
    }

    private void steerBoat(Boat boat, double dx, double dz, double dist) {
        float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float yaw = Mth.approachDegrees(boat.getYRot(), want, 4F);
        boat.setYRot(yaw);
        setYRot(yaw);
        if (boat.isInWater() || boat.level().getFluidState(boat.blockPosition()).isSource()) {
            Vec3 fwd = new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));
            boat.setDeltaMovement(boat.getDeltaMovement().add(fwd.scale(0.045)));
            boat.setPaddleState(true, true);
        }
    }

    /**
     * Nobody can see it any more: once the town's chunk has loaded (off-thread), the vehicle is set down there with
     * a signal fire and a barrel of what was stolen, and the thief is gone. Until then the trip goes on.
     */
    private void finishUnseen(Entity v) {
        ServerLevel level = (ServerLevel) level();
        if (!Theft.ready(level, theftDestination.getX(), theftDestination.getZ())) return;
        BlockPos dest = theftDestination;
        ItemStack loot = getMainHandItem().copy();
        setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        stopRiding();
        Theft.leave(level, v, dest, loot, random);
        discard();
    }

    /** Reached the town with someone watching (or got stuck): the vehicle is left there and the thief runs on foot. */
    private void arrive(Entity v) {
        stopRiding();
        v.setDeltaMovement(Vec3.ZERO);
        if (v instanceof immersive_aircraft.entity.EngineVehicle ev) ev.setEngineTarget(0F);
        fleeFrom = v.position();
        enter(carrying() ? State.GETAWAY : State.SCAVENGING);
    }

    @Override
    public void removeVehicle() {
        Entity v = getVehicle();
        super.removeVehicle();
        theftDestination = null;
        stolenVehicle = null;
        if (v instanceof immersive_aircraft.entity.EngineVehicle ev && !v.isVehicle()) ev.setEngineTarget(0F);
    }

    private void checkCornered() {
        if (!carrying()) {
            cornerTicks = 0;
            return;
        }
        Player p = level().getNearestPlayer(this, 1.8);
        cornerTicks = p != null && !p.isSpectator() ? cornerTicks + 1 : 0;
        if (cornerTicks > 15) {
            dropStolen(true);
            cry(0);
            scatter(p);
            cornerTicks = 0;
        }
    }

    // ---- hurt, death, voice ------------------------------------------------------------------------

    /** Drops what it took. Spared (hit or cornered, not killed), it may leave a little something of its own, once. */
    private void dropStolen(boolean spared) {
        ItemStack held = getMainHandItem();
        if (held.isEmpty()) return;
        spawnAtLocation(held.copy(), 0.5F);
        setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (spared && getLastHurtByMob() instanceof net.minecraft.server.level.ServerPlayer sp) {   // E S3 / S4: who spared it
            var d = com.tmac2k.allclear.story.StoryEvents.data(sp);
            d.putInt("ForgottenSpared", d.getInt("ForgottenSpared") + 1);
        }
        if (spared && !gifted && random.nextFloat() < 0.35F) {
            gifted = true;
            ItemStack[] gifts = {new ItemStack(Items.WHEAT_SEEDS, 4), new ItemStack(Items.CARROT, 2), new ItemStack(Items.POTATO, 2),
                    new ItemStack(Items.STRING, 3), new ItemStack(Items.FLINT, 2), new ItemStack(Items.APPLE), new ItemStack(Items.PAPER, 2),
                    new ItemStack(Items.SWEET_BERRIES, 4), new ItemStack(Items.BONE_MEAL, 3), new ItemStack(Items.CANDLE)};
            spawnAtLocation(gifts[random.nextInt(gifts.length)], 0.5F);
        }
    }

    /** A muffled cry, its words shown to everyone close by. 0 "Please, no!", 1 "Don't!", 2 "I'll give it back!" */
    private void cry(int line) {
        if (cryCooldown > 0) return;
        cryCooldown = 30;
        SoundEvent s = switch (line) {
            case 1 -> ModSounds.FORGOTTEN_CRY_DONT.get();
            case 2 -> ModSounds.FORGOTTEN_CRY_GIVE_BACK.get();
            default -> ModSounds.FORGOTTEN_CRY_PLEASE.get();
        };
        level().playSound(null, blockPosition(), s, SoundSource.NEUTRAL, 1.0F, 0.95F + random.nextFloat() * 0.15F);
        // A scream carries: any Restless close by comes to see.
        for (RestlessEntity r : level().getEntitiesOfClass(RestlessEntity.class, getBoundingBox().inflate(24))) r.hearNoise(blockPosition(), false);
        Component words = Component.translatable("message.allclear.forgotten.cry_" + line).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        for (Player p : level().players()) {
            if (p instanceof ServerPlayer sp && sp.distanceToSqr(this) < 16 * 16) sp.displayClientMessage(words, true);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity by = source.getEntity();
        // A dog chases them off and makes them drop it, but never mauls a begging person.
        if (by instanceof Wolf wolf && !level().isClientSide) {
            if (isInvulnerableTo(source)) return false;
            cry(carrying() ? 2 : 0);
            dropStolen(false);
            fleeFrom = wolf.position();
            enter(State.SCATTER);
            fleeStep(SCATTER_SPEED);
            wolf.setTarget(null);
            return false;
        }
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive()) {
            cry(carrying() ? 2 : random.nextInt(2));
            dropStolen(true);
            if (isPassenger()) bailOut();
            if (by instanceof Player p) scatter(p);
            else if (by != null) {
                fleeFrom = by.position();
                enter(State.SCATTER);
                fleeStep(SCATTER_SPEED);
            } else if (state == State.RUMMAGING) enter(State.SCATTER);
        }
        return hit;
    }

    /** Knocked out of a vehicle: from an aircraft in the air it drifts down under slow falling, and the aircraft glides. */
    private void bailOut() {
        Entity v = getVehicle();
        stopRiding();
        if (v != null && Theft.isAircraft(v) && !v.onGround()) {
            addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0, false, false));
            v.getPersistentData().putInt(Theft.GLIDE, 600);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (state == State.RUMMAGING) closeContainer();
        dropStolen(false);
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (state == State.RUMMAGING && !level().isClientSide) closeContainer();
        super.remove(reason);
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;   // the cry in hurt() is the hurt sound
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.FORGOTTEN_DEATH.get();
    }

    // ---- despawning and saving -----------------------------------------------------------------------

    /** A thief with something in hand lasts until it's 128 blocks from everyone, so there's time to chase. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return !isPassenger() && (!carrying() || distanceToClosestPlayer > 128 * 128);
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", getVariant());
        tag.putBoolean("StoleOnce", stoleOnce);
        tag.putBoolean("TookVehicle", tookVehicle);
        tag.putBoolean("Gifted", gifted);
        if (theftDestination != null) tag.put("TheftDestination", NbtUtils.writeBlockPos(theftDestination));
        if (stolenVehicle != null) tag.putUUID("StolenVehicle", stolenVehicle);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getInt("Variant"));
        stoleOnce = tag.getBoolean("StoleOnce");
        tookVehicle = tag.getBoolean("TookVehicle");
        gifted = tag.getBoolean("Gifted");
        theftDestination = NbtUtils.readBlockPos(tag, "TheftDestination").orElse(null);
        stolenVehicle = tag.hasUUID("StolenVehicle") ? tag.getUUID("StolenVehicle") : null;
        if (carrying()) {
            setDropChance(EquipmentSlot.MAINHAND, 2.0F);
            enter(State.GETAWAY);   // still getting away after a reload
        }
    }

    /** Test hook: put it in the getaway state holding an item, as if it had just stolen it. */
    public void giveStolen(ItemStack stack) {
        setItemInHand(InteractionHand.MAIN_HAND, stack);
        setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        stoleOnce = true;
        enter(State.GETAWAY);
    }
}

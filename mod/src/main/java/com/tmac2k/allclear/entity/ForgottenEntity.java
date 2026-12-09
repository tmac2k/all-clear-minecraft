package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.forgotten.ForgottenConfig;
import com.tmac2k.allclear.forgotten.ForgottenLoot;
import com.tmac2k.allclear.forgotten.Theft;
import com.tmac2k.allclear.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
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
 * The Forgotten (docs/forgotten-spec.md): unturned people left on Earth who live by scavenging. Masked, timid
 * and quick. A world nuisance, never a fight: they never attack, never open doors, never break blocks.
 *
 * <p>One state machine, run every server tick in {@link #customServerAiStep()}:
 * <ul>
 *   <li><b>Scavenging:</b> wanders. Looks for a container it can reach through open doors (a closed door
 *       blocks the path, so closing up is the whole defence) while nobody is watching.</li>
 *   <li><b>Scatter:</b> a player within spot range is looking its way (or is very close): it bolts, each one
 *       of a group on its own bearing, until it's been out of sight a while.</li>
 *   <li><b>Creeping / Rummaging:</b> crouched, to the container; the lid opens, a rummage sound and subtitle,
 *       it takes its pick ({@link ForgottenLoot}) and shows it in hand.</li>
 *   <li><b>Getaway:</b> carrying something: leaves in an unlocked vehicle nearby ({@link Theft}) or runs.
 *       Corner it or hit it and it screams through the mask and drops what it took.</li>
 * </ul>
 */
public class ForgottenEntity extends PathfinderMob {
    public static final int VARIANTS = 6;
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(ForgottenEntity.class, EntityDataSerializers.INT);

    public enum State { SCAVENGING, SCATTER, CREEPING, RUMMAGING, GETAWAY, DRIVING }

    private State state = State.SCAVENGING;
    private int stateTicks;
    private int unseenTicks;
    private Vec3 fleeFrom;
    @Nullable private BlockPos container;
    private final Set<BlockPos> visited = new HashSet<>();
    private boolean stoleOnce;
    @Nullable private Entity wantedVehicle;
    @Nullable private BlockPos theftDestination;
    private int theftTicks;
    private Vec3 progressFrom = Vec3.ZERO;
    private int progressTick;
    private int cornerTicks;
    private int cryCooldown;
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

    public boolean carrying() {
        return !getMainHandItem().isEmpty();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Wolf.class, 12F, 1.0, 1.3, w -> ((Wolf) w).isTame()));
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
        if (seen != null && state == State.GETAWAY) fleeFrom = seen.position();   // already running: keep making for a vehicle
        else if (seen != null && state != State.SCATTER) scatter(seen);
        if (seen != null) unseenTicks = 0;
        else unseenTicks++;

        switch (state) {
            case SCATTER -> tickScatter(seen);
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

    private void scatter(Player from) {
        if (state == State.RUMMAGING) closeContainer();
        // A group splits up: take a bearing no nearby runner is using yet (straight away first).
        boolean[] taken = new boolean[3];
        for (ForgottenEntity o : level().getEntitiesOfClass(ForgottenEntity.class, getBoundingBox().inflate(16), o -> o != this && o.state == State.SCATTER))
            taken[o.scatterSlot] = true;
        scatterSlot = !taken[1] ? 1 : !taken[0] ? 0 : !taken[2] ? 2 : random.nextInt(3);
        fleeFrom = from.position();
        enter(State.SCATTER);
        unseenTicks = 0;
        level().playSound(null, blockPosition(), ModSounds.FORGOTTEN_STARTLED.get(), SoundSource.NEUTRAL, 0.8F, 0.9F + random.nextFloat() * 0.2F);
        fleeStep(1.3);
    }

    /** Each one of a group runs on its own bearing: away from the player, turned by up to 55 degrees. */
    private void fleeStep(double speed) {
        if (fleeFrom == null) fleeFrom = position().add(1, 0, 0);
        Vec3 away = position().subtract(fleeFrom);
        if (away.horizontalDistanceSqr() < 1.0E-4) away = new Vec3(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5);
        double turn = Math.toRadians((scatterSlot - 1) * 60.0);
        double cos = Math.cos(turn), sin = Math.sin(turn);
        Vec3 dir = new Vec3(away.x * cos - away.z * sin, 0, away.x * sin + away.z * cos).normalize();
        Vec3 target = DefaultRandomPos.getPosTowards(this, 16, 7, position().add(dir.scale(16)), Math.PI / 4);
        if (target == null) target = DefaultRandomPos.getPosAway(this, 16, 7, fleeFrom);
        if (target != null) getNavigation().moveTo(target.x, target.y, target.z, speed);
    }

    private void tickScatter(@Nullable Player seen) {
        if (seen != null) fleeFrom = seen.position();
        if (getNavigation().isDone() || stateTicks % 30 == 0) fleeStep(1.3);
        if (unseenTicks > 200) enter(carrying() ? State.GETAWAY : State.SCAVENGING);
    }

    private void tickScavenging() {
        if (!level().isDay() && !carrying() && unseenTicks > 40) {
            discard();   // night: they go to ground; the Restless hunt them too
            return;
        }
        if (stoleOnce || stateTicks % 40 != 0) return;
        BlockPos found = findContainer();
        if (found != null) {
            container = found;
            enter(State.CREEPING);
            getNavigation().moveTo(found.getX() + 0.5, found.getY(), found.getZ() + 0.5, 0.55);
        }
    }

    /** The nearest container it can reach (doors already open) holding something it wants. */
    @Nullable
    private BlockPos findContainer() {
        int range = ForgottenConfig.creepRange();
        BlockPos me = blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        int cr = (range >> 4) + 1;
        for (int cx = -cr; cx <= cr; cx++)
            for (int cz = -cr; cz <= cr; cz++) {
                LevelChunk chunk = level().getChunkSource().getChunkNow((me.getX() >> 4) + cx, (me.getZ() >> 4) + cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    double d = pos.distSqr(me);
                    if (d > range * range || d >= bestD || visited.contains(pos)) continue;
                    Container c = ForgottenLoot.container(level(), pos);
                    if (c == null || !ForgottenLoot.worthIt(c)) continue;
                    Path path = getNavigation().createPath(pos, 1);
                    if (path == null || !path.canReach()) {
                        visited.add(pos.immutable());
                        continue;
                    }
                    best = pos.immutable();
                    bestD = d;
                }
            }
        return best;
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
        if (getNavigation().isDone()) {
            Path path = getNavigation().createPath(container, 1);
            if (path == null || !path.canReach() || stateTicks > 600) {
                visited.add(container);
                container = null;
                enter(State.SCAVENGING);
            } else {
                getNavigation().moveTo(path, 0.55);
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
            level().playSound(null, container, ModSounds.FORGOTTEN_RUMMAGE.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
        }
        if (stateTicks < 30) return;
        Container c = ForgottenLoot.container(level(), container);
        ItemStack took = c == null ? ItemStack.EMPTY : ForgottenLoot.take(c, random, ForgottenConfig.maxStackTaken());
        closeContainer();
        visited.add(container);
        if (!took.isEmpty()) {
            setItemInHand(InteractionHand.MAIN_HAND, took);
            setDropChance(EquipmentSlot.MAINHAND, 2.0F);
            stoleOnce = true;
            fleeFrom = Vec3.atCenterOf(container);
            enter(State.GETAWAY);
        } else {
            enter(State.SCAVENGING);
        }
        container = null;
    }

    private void openContainer(boolean open) {
        if (container == null) return;
        BlockState s = level().getBlockState(container);
        if (s.getBlock() instanceof ChestBlock) {
            level().blockEvent(container, s.getBlock(), 1, open ? 1 : 0);
            level().playSound(null, container, open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, 0.95F);
        } else if (s.hasProperty(BarrelBlock.OPEN) && level().getBlockEntity(container) instanceof BarrelBlockEntity) {
            level().setBlock(container, s.setValue(BarrelBlock.OPEN, open), 3);
            level().playSound(null, container, open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5F, 0.95F);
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
        if (wantedVehicle != null && (!wantedVehicle.isAlive() || !Theft.canTake(wantedVehicle))) wantedVehicle = null;
        if (wantedVehicle == null && stateTicks % 20 == 1) wantedVehicle = findVehicle();
        if (wantedVehicle != null) {
            if (distanceToSqr(wantedVehicle) < 2.8 * 2.8) {
                board(wantedVehicle);
                return;
            }
            if (getNavigation().isDone() || stateTicks % 20 == 0) getNavigation().moveTo(wantedVehicle, 1.15);
            if (stateTicks > 400) wantedVehicle = null;
            return;
        }
        Player near = level().getNearestPlayer(this, 64);
        if (near != null) fleeFrom = near.position();
        if (getNavigation().isDone() || stateTicks % 30 == 0) fleeStep(1.15);
    }

    @Nullable
    private Entity findVehicle() {
        AABB box = getBoundingBox().inflate(Theft.VEHICLE_RANGE);
        Entity best = null;
        double bestD = Double.MAX_VALUE;
        for (Entity e : level().getEntities(this, box, Theft::canTake)) {
            double d = distanceToSqr(e);
            if (d >= bestD) continue;
            Path path = getNavigation().createPath(e, 2);
            if (path == null || !path.canReach()) continue;
            best = e;
            bestD = d;
        }
        return best;
    }

    private void board(Entity vehicle) {
        if (!startRiding(vehicle)) {
            wantedVehicle = null;
            return;
        }
        ServerLevel level = (ServerLevel) level();
        Vec3 away = fleeFrom == null ? vehicle.position().subtract(position()) : vehicle.position().subtract(fleeFrom);
        theftDestination = Theft.destination(level, vehicle.position(), away);
        theftTicks = 0;
        progressFrom = vehicle.position();
        progressTick = tickCount;
        wantedVehicle = null;
        enter(State.DRIVING);
        Theft.announce(level, vehicle, theftDestination);
    }

    /** Riding a stolen vehicle: aircraft fly by the script in {@link Theft#flight}; boats and horses are steered here. */
    private void drive() {
        Entity v = getVehicle();
        if (v == null || theftDestination == null) {
            stopRiding();
            return;
        }
        if (state != State.DRIVING) enter(State.DRIVING);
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
        // Stuck (a boat run aground, a horse boxed in): give up on the vehicle and run.
        if (!Theft.isAircraft(v) && tickCount - progressTick > 120) {
            if (v.position().distanceToSqr(progressFrom) < 2 * 2) {
                stopRiding();
                theftDestination = null;
                enter(carrying() ? State.GETAWAY : State.SCAVENGING);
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

    /** Nobody can see it any more: set the vehicle down in the town at once and the thief walks off. */
    private void finishUnseen(Entity v) {
        ServerLevel level = (ServerLevel) level();
        BlockPos spot = Theft.ground(level, theftDestination.getX() + random.nextInt(9) - 4, theftDestination.getZ() + random.nextInt(9) - 4);
        stopRiding();
        v.teleportTo(level, spot.getX() + 0.5, spot.getY() + 0.05, spot.getZ() + 0.5, Set.of(), v.getYRot(), 0F);
        v.setDeltaMovement(Vec3.ZERO);
        discard();
    }

    /** Reached the town with someone watching: the vehicle is left there and the thief runs on foot. */
    private void arrive(Entity v) {
        stopRiding();
        v.setDeltaMovement(Vec3.ZERO);
        theftDestination = null;
        fleeFrom = v.position();
        enter(carrying() ? State.GETAWAY : State.SCAVENGING);
    }

    private void checkCornered() {
        if (!carrying()) {
            cornerTicks = 0;
            return;
        }
        Player p = level().getNearestPlayer(this, 1.8);
        cornerTicks = p != null && !p.isSpectator() ? cornerTicks + 1 : 0;
        if (cornerTicks > 15) {
            dropStolen();
            cry(0);
            scatter(p);
            cornerTicks = 0;
        }
    }

    // ---- hurt, death, voice ------------------------------------------------------------------------

    private void dropStolen() {
        ItemStack held = getMainHandItem();
        if (held.isEmpty()) return;
        spawnAtLocation(held.copy(), 0.5F);
        setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** A muffled cry, and its words shown to everyone close by. 0 "Please, no!", 1 "Don't!", 2 "I'll give it back!" */
    private void cry(int line) {
        if (cryCooldown > 0) return;
        cryCooldown = 30;
        SoundEvent s = switch (line) {
            case 1 -> ModSounds.FORGOTTEN_CRY_DONT.get();
            case 2 -> ModSounds.FORGOTTEN_CRY_GIVE_BACK.get();
            default -> ModSounds.FORGOTTEN_CRY_PLEASE.get();
        };
        level().playSound(null, blockPosition(), s, SoundSource.NEUTRAL, 1.0F, 0.95F + random.nextFloat() * 0.15F);
        Component words = Component.translatable("message.allclear.forgotten.cry_" + line);
        for (Player p : level().players()) {
            if (p instanceof ServerPlayer sp && sp.distanceToSqr(this) < 16 * 16) sp.displayClientMessage(words, true);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive()) {
            Entity by = source.getEntity();
            cry(carrying() ? 2 : random.nextInt(2));
            dropStolen();
            if (isPassenger()) stopRiding();
            if (by instanceof Player p) scatter(p);
            else if (by != null) {
                fleeFrom = by.position();
                enter(State.SCATTER);
                fleeStep(1.3);
            }
        }
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        dropStolen();
        super.die(source);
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
        if (theftDestination != null) tag.put("TheftDestination", NbtUtils.writeBlockPos(theftDestination));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getInt("Variant"));
        stoleOnce = tag.getBoolean("StoleOnce");
        theftDestination = NbtUtils.readBlockPos(tag, "TheftDestination").orElse(null);
        if (carrying()) setDropChance(EquipmentSlot.MAINHAND, 2.0F);
    }

    /** Test hook: put it in the getaway state holding an item, as if it had just stolen it. */
    public void giveStolen(ItemStack stack) {
        setItemInHand(InteractionHand.MAIN_HAND, stack);
        setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        stoleOnce = true;
        enter(State.GETAWAY);
    }
}

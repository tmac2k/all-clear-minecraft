package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.story.FirstSettlers;
import com.tmac2k.allclear.story.SettlerSwaps;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A First Settler (docs/first-settlers-spec.md): one of the people STEWARD grew from the Restless before it gave up
 * and built the settlement's machines. Alive, gentle, in the settlers' clothes gone old, and all with the same
 * eyes, brows and hair. {@link #VARIANTS} differ in stains and patches; apart from that, some have a villager's large
 * nose and some the flat face of the settlement's settlers. Drawn on the vanilla villager body, so Fresh Animations
 * moves it.
 *
 * <p>By day they tend the crops, stand at doors and eat; at dusk they go in to bed. They never fight: hurt one and it
 * cries out and runs, and the whole village stays indoors and won't swap for three days. {@link FirstSettlers} puts
 * them in their villages and does the talking. NBT: {@code Variant} (0 to 2), {@code BigNose}.
 */
public class FirstSettlerEntity extends PathfinderMob implements Merchant {
    public static final int VARIANTS = 3;
    /** They're home between these times of day. */
    static final int DUSK = 12300, DAWN = 23400;
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(FirstSettlerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BIG_NOSE = SynchedEntityData.defineId(FirstSettlerEntity.class, EntityDataSerializers.BOOLEAN);

    /** Its own bed (null if the village had none to spare), the village's middle, and which village it is. */
    @Nullable private BlockPos bed;
    @Nullable private BlockPos square;
    private long village;
    /** The one who keeps the village's book. */
    private boolean keeper;
    private long scaredUntil;
    private int lastLine;
    private long lastMeal = -1;
    @Nullable private Player customer;
    @Nullable private MerchantOffers offers;
    private long offersDay = -1;

    public FirstSettlerEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setDropChance(EquipmentSlot.MAINHAND, 0F);
        if (getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
            nav.setCanFloat(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 2.0));
        goalSelector.addGoal(2, new SwapGoal());
        goalSelector.addGoal(3, new BedGoal());
        goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        goalSelector.addGoal(4, new EatGoal());
        goalSelector.addGoal(5, new TendGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    // ---------------------------------------------------------------- who it is

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
        builder.define(BIG_NOSE, false);
    }

    public int getVariant() {
        return entityData.get(VARIANT);
    }

    public void setVariant(int v) {
        entityData.set(VARIANT, Mth.clamp(v, 0, VARIANTS - 1));
    }

    public boolean hasBigNose() {
        return entityData.get(BIG_NOSE);
    }

    public void setBigNose(boolean big) {
        entityData.set(BIG_NOSE, big);
    }

    /** Gives it a home: its bed, the village's middle (it stays within reach of that), and whether it keeps the book. */
    public void settle(@Nullable BlockPos bed, @Nullable BlockPos square, long village, boolean keeper) {
        this.bed = bed;
        this.square = square;
        this.village = village;
        this.keeper = keeper;
        stayClose();
    }

    private void stayClose() {
        if (square != null) restrictTo(square, bed == null ? 40 : (int) Math.max(40, Math.sqrt(bed.distSqr(square)) + 8));
    }

    @Nullable
    public BlockPos getBed() {
        return bed;
    }

    public boolean isKeeper() {
        return keeper;
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        setVariant(random.nextInt(VARIANTS));
        setBigNose(random.nextBoolean());
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", getVariant());
        tag.putBoolean("BigNose", hasBigNose());
        if (bed != null) tag.put("Bed", NbtUtils.writeBlockPos(bed));
        if (square != null) tag.put("Square", NbtUtils.writeBlockPos(square));
        tag.putLong("Village", village);
        tag.putBoolean("Keeper", keeper);
        tag.putLong("ScaredUntil", scaredUntil);
        tag.putLong("LastMeal", lastMeal);
        if (offers != null) {
            ListTag uses = new ListTag();
            for (MerchantOffer o : offers) uses.add(net.minecraft.nbt.IntTag.valueOf(o.getUses()));
            tag.put("SwapUses", uses);
            tag.putLong("SwapDay", offersDay);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getInt("Variant"));
        setBigNose(tag.getBoolean("BigNose"));
        bed = NbtUtils.readBlockPos(tag, "Bed").orElse(null);
        square = NbtUtils.readBlockPos(tag, "Square").orElse(null);
        village = tag.getLong("Village");
        keeper = tag.getBoolean("Keeper");
        scaredUntil = tag.getLong("ScaredUntil");
        lastMeal = tag.contains("LastMeal") ? tag.getLong("LastMeal") : -1;
        stayClose();
        if (tag.contains("SwapDay")) savedSwaps = tag.copy();   // the swaps themselves come from data, once it's asked for them
        // The bread is only in its hand while it eats.
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    @Nullable private CompoundTag savedSwaps;

    // ---------------------------------------------------------------- talk and swaps

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || isSleeping() || !isAlive()) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer sp) {
            getLookControl().setLookAt(player);
            FirstSettlers.talk(sp, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** One of {@code count} lines (from 1), never the one it said last. */
    public int nextLine(int count) {
        int n = 1 + random.nextInt(count);
        if (n == lastLine) n = 1 + n % count;
        lastLine = n;
        return n;
    }

    /** Opens its swaps, if it has any and nobody else is at them. */
    public boolean openSwaps(ServerPlayer player) {
        if (isScared() || customer != null || getOffers().isEmpty()) return false;
        setTradingPlayer(player);
        openTradingScreen(player, getDisplayName(), 0);
        return true;
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        customer = player;
    }

    @Override
    @Nullable
    public Player getTradingPlayer() {
        return customer;
    }

    @Override
    public MerchantOffers getOffers() {
        long day = level().getDayTime() / 24000L;
        if (offers == null) {
            offers = SettlerSwaps.offers(getUUID().getLeastSignificantBits());
            if (savedSwaps != null && savedSwaps.getLong("SwapDay") == day) {
                ListTag uses = savedSwaps.getList("SwapUses", net.minecraft.nbt.Tag.TAG_INT);
                for (int i = 0; i < Math.min(uses.size(), offers.size()); i++)
                    for (int u = 0; u < uses.getInt(i); u++) offers.get(i).increaseUses();
            }
            savedSwaps = null;
            offersDay = day;
        } else if (offersDay != day) {
            offers.forEach(MerchantOffer::resetUses);
            offersDay = day;
        }
        // The village's book: once, from the one who keeps it.
        offers.removeIf(FirstSettlerEntity::isBook);
        if (keeper && level() instanceof ServerLevel sl && FirstSettlers.bookLeft(sl, village)) offers.add(SettlerSwaps.bookOffer());
        return offers;
    }

    private static boolean isBook(MerchantOffer o) {
        return o.getResult().is(Items.WRITTEN_BOOK);
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {}

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        if (isBook(offer) && level() instanceof ServerLevel sl) FirstSettlers.bookTaken(sl, village);
        playSound(SoundEvents.VILLAGER_YES, 0.7F, getVoicePitch());
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide;
    }

    // ---------------------------------------------------------------- hurt

    public boolean isScared() {
        return level().getGameTime() < scaredUntil;
    }

    public void scare(long until) {
        scaredUntil = until;
        if (customer != null) {
            customer.closeContainer();
            customer = null;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && source.getEntity() instanceof Player) FirstSettlers.frighten(this);
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (source.getEntity() instanceof ServerPlayer p) FirstSettlers.killed(p);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    // ---------------------------------------------------------------- the day

    private long time() {
        return level().getDayTime() % 24000L;
    }

    /** Time to be in: dusk to dawn, or any time at all once somebody's been hurt. */
    private boolean bedtime() {
        return time() >= DUSK && time() < DAWN;
    }

    /** Standing still for whoever is swapping with it. */
    private class SwapGoal extends Goal {
        SwapGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return customer != null && customer.isAlive() && customer.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu && customer.distanceToSqr(FirstSettlerEntity.this) < 8 * 8;
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            getLookControl().setLookAt(customer);
        }

        @Override
        public void stop() {
            customer = null;
        }
    }

    /** In at dusk and asleep till dawn; or, frightened, in by the bed and staying there. */
    private class BedGoal extends Goal {
        private int tries, stuck;

        BedGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return bed != null && (bedtime() || isScared()) && level().isLoaded(bed) && isBed(level().getBlockState(bed));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            tries = stuck = 0;
        }

        @Override
        public void tick() {
            if (isSleeping()) {
                if (!bedtime()) stopSleeping();
                return;
            }
            double d = position().distanceToSqr(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5);
            if (d < 2.5 * 2.5) {
                getNavigation().stop();
                BlockState s = level().getBlockState(bed);
                if (bedtime() && !s.getValue(BedBlock.OCCUPIED)) startSleeping(bed);
                return;
            }
            if (tries++ % 40 == 0) getNavigation().moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, isScared() ? 1.6 : 1.0);
            // No way in (a wall across the door, a bed upstairs): after half a minute it's simply indoors, unless you'd see it.
            if (++stuck > 600 && level() instanceof ServerLevel sl && !sl.hasNearbyAlivePlayer(getX(), getY(), getZ(), 24) && !sl.hasNearbyAlivePlayer(bed.getX(), bed.getY(), bed.getZ(), 16)) {
                BlockPos at = FirstSettlers.standBeside(sl, bed);
                if (at != null) moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, getYRot(), 0F);
                stuck = 0;
            }
        }

        @Override
        public void stop() {
            if (isSleeping()) stopSleeping();
            getNavigation().stop();
        }

        private boolean isBed(BlockState s) {
            return s.getBlock() instanceof BedBlock;
        }
    }

    /** Bread at noon and before bed: what the machines at the settlement never did. */
    private class EatGoal extends Goal {
        private int left;

        EatGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        /** The meal it's time for (two a day), or -1. */
        private long meal() {
            long day = level().getDayTime() / 24000L, t = time();
            return t >= 5500 && t < 7000 ? day * 2 : t >= 11000 && t < DUSK ? day * 2 + 1 : -1;
        }

        @Override
        public boolean canUse() {
            long m = meal();
            return m >= 0 && m != lastMeal && random.nextInt(100) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            lastMeal = meal();
            left = 80;
            getNavigation().stop();
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BREAD));
        }

        @Override
        public void tick() {
            left--;
            if (left > 64 || left % 5 != 0 || !(level() instanceof ServerLevel sl)) return;
            playSound(SoundEvents.GENERIC_EAT, 0.5F, 0.9F + random.nextFloat() * 0.2F);
            var look = getViewVector(1F);
            sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BREAD)), getX() + look.x * 0.4, getEyeY() - 0.3, getZ() + look.z * 0.4, 4, 0.08, 0.05, 0.08, 0.03);
        }

        @Override
        public void stop() {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    /** Over to a row of crops, or somebody's door, and a while spent there. */
    private class TendGoal extends Goal {
        @Nullable private BlockPos at;
        private int left, walking;

        TendGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (random.nextInt(reducedTickDelay(160)) != 0) return false;
            at = null;
            for (int i = 0; i < 40 && at == null; i++) {
                BlockPos p = blockPosition().offset(random.nextInt(33) - 16, random.nextInt(7) - 3, random.nextInt(33) - 16);
                if (!level().isLoaded(p) || !isWithinRestriction(p)) continue;
                var block = level().getBlockState(p).getBlock();
                if (block instanceof CropBlock || block instanceof DoorBlock) at = p;
            }
            return at != null;
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0 && walking < 400 && at != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            left = 100 + random.nextInt(100);
            walking = 0;
            getNavigation().moveTo(getNavigation().createPath(at, 1), 0.8);
        }

        @Override
        public void tick() {
            if (at.closerToCenterThan(position(), 2.6)) {
                getNavigation().stop();
                getLookControl().setLookAt(at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5);
                left--;
                if (left % 40 == 20 && level().getBlockState(at).getBlock() instanceof CropBlock) playSound(SoundEvents.CROP_BREAK, 0.3F, 1.2F);
            } else {
                walking++;
                if (getNavigation().isDone()) walking += 20;   // no way there
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}

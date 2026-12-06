package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.port.PortTalk;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Noor Halvorsen, the port officer at Lifeboat Field: the first living person from home the player has
 * stood in front of since the Pilgrim left. She keeps to her post, looks at whoever is near, can't be
 * hurt or pushed and never despawns.
 *
 * <p>There are two of her, one each side of the glass ({@code Side} 0 behind the glass, 1 in the
 * arrivals room). Each player is only ever shown one: behind the glass until they are cleared to come
 * home ({@link PortTalk#cleared}), in the room with them after. A use by a player who can't see her does
 * nothing.
 */
public class NoorEntity extends PathfinderMob implements GeoEntity {
    public static final int GLASS = 0, WING = 1;

    private static final EntityDataAccessor<Integer> DATA_SIDE = SynchedEntityData.defineId(NoorEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.crew.idle");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public NoorEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 12F, 1.0F));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SIDE, GLASS);
    }

    public int getSide() {
        return entityData.get(DATA_SIDE);
    }

    public void setSide(int side) {
        entityData.set(DATA_SIDE, side == WING ? WING : GLASS);
    }

    /** Each player is sent only the Noor on their side of the story. */
    @Override
    public boolean broadcastToPlayer(ServerPlayer player) {
        return PortTalk.shows(player, getSide());
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        // Either hand is answered, so a name tag in the off hand is never applied.
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.sidedSuccess(level().isClientSide);
        if (player instanceof ServerPlayer sp && PortTalk.shows(sp, getSide())) PortTalk.talk(sp);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL) && !source.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD);
    }

    /** No name tags, leads, potions or effects: she is not a mob to be played with. */
    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        return false;
    }

    /** No name tags: she has a name. */
    @Override
    public void setCustomName(@org.jetbrains.annotations.Nullable net.minecraft.network.chat.Component name) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Side", getSide());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setSide(tag.getInt("Side"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "base", 5, state -> state.setAndContinue(IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}

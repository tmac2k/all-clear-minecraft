package com.tmac2k.allclear.entity;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

/**
 * STEWARD's body in the last fight: the Directive Monolith (docs/steward-boss.md v3, build spec section 3). A
 * stationary tower on the vault's dais that turns to face its target. It owns the fight's lasting state (saved
 * with the entity); the fight itself runs in {@link com.tmac2k.allclear.story.Monolith}, every tick.
 *
 * <p>The client sees the state, how far the armour is open, the lift, the aperture's charge and which relays are
 * lit, through synched data; {@code StewardCoreRenderer} draws the tower from those.
 */
public class StewardCoreEntity extends Entity {
    /** Body states for the renderer. */
    public static final int DORMANT = 0, SHIELDED = 1, OPEN = 2, UNRESTRICTED = 3, DEAD = 4, CONTAINED = 5;

    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(StewardCoreEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ARMOUR = SynchedEntityData.defineId(StewardCoreEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> CHARGE = SynchedEntityData.defineId(StewardCoreEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEAT = SynchedEntityData.defineId(StewardCoreEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> RELAYS = SynchedEntityData.defineId(StewardCoreEntity.class, EntityDataSerializers.INT);

    // ---- The fight's lasting state (server). Public: Monolith runs it.
    /** The vault's structure origin and rotation, so the arena's blocks can be found again. */
    public BlockPos origin = BlockPos.ZERO;
    public Rotation rot = Rotation.NONE;
    /** The player whose Keystone choice began the fight, and which ending it leads to ("destroy" or "fight"). */
    public UUID owner;
    public String ending = "";
    /** Fight state ({@code Monolith.State} ordinal), ticks spent in it. */
    public int state, stateTicks;
    public float health, maxHealth;
    /** E S2: the mission profile's boss factor at the start (Story ×0.75), so the party size derived from maxHealth stays right. */
    public float bossFactor = 1F;
    /** Cycles begun (for crew help and script variety). */
    public int cycle;
    /** Profile counts through Observation: counted melee and ranged hits, blocks moved between them. */
    public int meleeHits, rangedHits;
    public double moved;
    /** "melee", "ranged", "mobile" or "mixed", once decided at 75%. */
    public String profile = "";
    /** Containment (Stay and fight): attempt 1-3 (0 before seating), the Vesper's integrity. */
    public int attempt;
    public int integrity = 100;

    /** The boss bar (server only, never saved). */
    public final transient ServerBossEvent bar = new ServerBossEvent(net.minecraft.network.chat.Component.literal("STEWARD"),
            net.minecraft.world.BossEvent.BossBarColor.WHITE, net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
    /** Monolith's per-tick working state (attacks in flight, sparks, hit spacing). Lost on unload, which pauses the fight. */
    public transient Object run;

    public StewardCoreEntity(EntityType<? extends StewardCoreEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        bar.setVisible(false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(LOOK, DORMANT);
        b.define(ARMOUR, 0F);
        b.define(CHARGE, 0F);
        b.define(HEAT, 0F);
        b.define(RELAYS, 15);
    }

    public int look() { return entityData.get(LOOK); }
    public void setLook(int v) { if (look() != v) entityData.set(LOOK, v); }
    /** 0 shut, 1 fully open (the core shows). */
    public float armour() { return entityData.get(ARMOUR); }
    public void setArmour(float v) { if (armour() != v) entityData.set(ARMOUR, v); }
    /** 0 idle, 1 the aperture fully narrowed before a shot. */
    public float charge() { return entityData.get(CHARGE); }
    public void setCharge(float v) { if (Math.abs(charge() - v) > 0.01F) entityData.set(CHARGE, v); }
    /** 0 idle, 1 the heat-sink bands white-hot before a Vent or a Seismic slam. */
    public float heat() { return entityData.get(HEAT); }
    public void setHeat(float v) { if (Math.abs(heat() - v) > 0.01F) entityData.set(HEAT, v); }
    /** Bit i set: relay i (W, E, NW, NE) is lit (its light on the body shows). */
    public int relays() { return entityData.get(RELAYS); }
    public void setRelays(int v) { if (relays() != v) entityData.set(RELAYS, v); }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if (!level().isClientSide) com.tmac2k.allclear.story.Monolith.tick(this);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isInvulnerableTo(source)) return false;
        return com.tmac2k.allclear.story.Monolith.hurt(this, source, amount);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        // Only blows and shots from someone: no fire, lava, falling blocks, explosions or /kill short of the command.
        return source.getEntity() == null && !source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL);
    }

    @Override
    public void kill() {
        // The command's /kill is for clearing a broken test world; a fight never ends this way.
        bar.removeAllPlayers();
        discard();
    }

    @Override public boolean isPickable() { return isAlive(); }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
    @Override public boolean displayFireAnimation() { return false; }

    @Override
    public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        origin = BlockPos.of(tag.getLong("Origin"));
        rot = Rotation.values()[Math.floorMod(tag.getInt("Rot"), 4)];
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ending = tag.getString("Ending");
        state = tag.getInt("State");
        stateTicks = tag.getInt("StateTicks");
        health = tag.getFloat("Health");
        maxHealth = tag.getFloat("MaxHealth");
        bossFactor = tag.contains("BossFactor") ? tag.getFloat("BossFactor") : 1F;
        cycle = tag.getInt("Cycle");
        meleeHits = tag.getInt("Melee");
        rangedHits = tag.getInt("Ranged");
        moved = tag.getDouble("Moved");
        profile = tag.getString("Profile");
        attempt = tag.getInt("Attempt");
        integrity = tag.contains("Integrity") ? tag.getInt("Integrity") : 100;
        setLook(tag.getInt("Look"));
        setArmour(tag.getFloat("Armour"));
        setRelays(tag.contains("Relays") ? tag.getInt("Relays") : 15);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Origin", origin.asLong());
        tag.putInt("Rot", rot.ordinal());
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("Ending", ending);
        tag.putInt("State", state);
        tag.putInt("StateTicks", stateTicks);
        tag.putFloat("Health", health);
        tag.putFloat("MaxHealth", maxHealth);
        tag.putFloat("BossFactor", bossFactor);
        tag.putInt("Cycle", cycle);
        tag.putInt("Melee", meleeHits);
        tag.putInt("Ranged", rangedHits);
        tag.putDouble("Moved", moved);
        tag.putString("Profile", profile);
        tag.putInt("Attempt", attempt);
        tag.putInt("Integrity", integrity);
        tag.putInt("Look", look());
        tag.putFloat("Armour", armour());
        tag.putInt("Relays", relays());
    }
}

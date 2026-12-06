package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.ModSounds;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.Seventh;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Game plan 10.3: the Seventh, the secret boss under the first grave the Restless ever dug. Not one Restless
 * but the bond between all of them, given a body: a Restless the size of a doorway (the Restless model, scaled).
 * <ul>
 *   <li><b>Mourning</b>: found standing still at the room's centre, facing away from the door, silent and with no
 *       bar, until it's hit or someone comes within {@link #MOURN_WAKE} blocks. Then the fight starts.</li>
 *   <li>While it lives, every Restless within {@link #BOND_RANGE} is quicker (the bond runs through it).</li>
 *   <li>It calls its pack (onto the ground behind its target): when the fight starts, when it turns, again in the
 *       second phase if the room empties, and when its target stands somewhere it can't reach. Called Restless
 *       aren't kept: they go when the fight resets or ends.</li>
 *   <li>Two telegraphed attacks: a <b>scream</b> (it stops, rears and draws breath for {@link #SCREAM_TELL} ticks; then
 *       everyone in sight within {@link #SCREAM_RANGE} is slowed and hurt through shields, and anyone perched above it
 *       knocked back) and a <b>lunge</b> (it crouches for {@link #LUNGE_TELL} ticks, then leaps at where you stood; it
 *       hits only on contact, and knocks a raised shield aside).</li>
 *   <li>At half health it turns (phase 2): a three-second stop, then faster, shorter tells, and tired enough to hear
 *       the Concord. Ringing a Concord Bell near it, or offering it a Concord ingot, calms it instead of killing it.</li>
 *   <li>Co-op: tougher and with a bigger pack for every extra player round it when the fight starts.</li>
 * </ul>
 * Dead, it awards {@code seventh_down}; calmed, {@code seventh_cured} (story/Seventh.java keeps the world side).
 */
public class SeventhEntity extends RestlessEntity {
    public static final float MAX_HEALTH = 180F;
    public static final double BOND_RANGE = 24, SCREAM_RANGE = 10, STUCK_SCREAM_RANGE = 16, MOURN_WAKE = 5;
    public static final int SCREAM_TELL = 30, SCREAM_TELL_2 = 22, LUNGE_TELL = 16, LUNGE_TELL_2 = 12;
    public static final float SCREAM_DAMAGE = 3F, LUNGE_FACTOR = 1.5F;
    /** Most Restless it will have round it at once from its own calls (plus {@link #PACK_PER_PLAYER} per extra player). */
    public static final int PACK_CAP = 6, PACK_PER_PLAYER = 2;
    /** Extra health per extra player near it when the fight starts (a share of the base). */
    public static final double HEALTH_PER_PLAYER = 0.35;
    /** Ticks it stands calmed before it lies down for good. */
    public static final int CALM_TICKS = 80;
    /** Ticks its target can stay out of reach before it screams them down and calls the pack behind them. */
    public static final int STUCK_TICKS = 60;
    /** Ticks it stops at the turn. */
    public static final int TURN_PAUSE = 60;
    /** Ticks a lunge keeps a raised shield down. */
    public static final int SHIELD_DOWN = 60;
    /** The tag on the Restless it calls. */
    public static final String PACK_TAG = "allclear_seventh_pack";
    private static final ResourceLocation TURNED = com.tmac2k.allclear.AllClear.id("seventh_turned");
    private static final ResourceLocation COOP = com.tmac2k.allclear.AllClear.id("seventh_coop");

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.allclear.seventh"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);

    private int phase = 1;
    private boolean called, mourning;
    private float mournYaw;
    private int scream, screamCooldown = 80, lunge, lungeCooldown = 60, lunging, callCooldown, idle, calm, pause, stuck, extraPlayers;
    @Nullable private Vec3 lungeAt;
    private boolean lungeHit;
    /** Whoever it couldn't reach: its next scream reaches them further off. */
    @Nullable private LivingEntity screamFor;
    @Nullable private BlockPos home;

    public SeventhEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 120;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createSeventhAttributes() {
        return RestlessEntity.createAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
                .add(Attributes.SCALE, 1.9);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // A boss doesn't dig its way out of its own room, and a flare doesn't send it running.
        goalSelector.removeAllGoals(g -> g instanceof com.tmac2k.allclear.entity.ai.ClawGoal
                || g instanceof com.tmac2k.allclear.entity.ai.AvoidFlareGoal);
    }

    public void setHome(BlockPos at) {
        home = at.immutable();
        restrictTo(home, 14);
    }

    /** Found mourning: still, silent, facing {@code yaw} (away from the door), until it's hit or someone comes close. */
    public void startMourning(float yaw) {
        mourning = true;
        mournYaw = yaw;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        super.setTarget(null);
    }

    public boolean mourning() {
        return mourning;
    }

    public int phase() {
        return phase;
    }

    public ServerBossEvent bossBar() {
        return bar;
    }

    public boolean screaming() {
        return scream > 0;
    }

    public boolean windingLunge() {
        return lunge > 0;
    }

    public boolean calmed() {
        return calm > 0;
    }

    public boolean pausing() {
        return pause > 0;
    }

    public int packCap() {
        return PACK_CAP + PACK_PER_PLAYER * extraPlayers;
    }

    // ---------------------------------------------------------------- mourning

    /** It stops mourning: the fight starts with whoever woke it. */
    public void rouse(@Nullable LivingEntity by) {
        if (!mourning) return;
        mourning = false;
        var kb = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if (kb != null) kb.removeModifier(MOURN_ROOTED.id());
        if (level() instanceof ServerLevel sl) {
            sl.playSound(null, blockPosition(), ModSounds.RESTLESS_SNIFF.get(), SoundSource.HOSTILE, 2.0F, 0.45F);
            if (by != null && canAttack(by)) setTarget(by);
        }
    }

    /** Full knockback resistance while it mourns (taken off when it rouses). */
    private static final net.minecraft.world.entity.ai.attributes.AttributeModifier MOURN_ROOTED =
            new net.minecraft.world.entity.ai.attributes.AttributeModifier(com.tmac2k.allclear.AllClear.id("mourn_rooted"), 1.0,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);

    private void mournStep(ServerLevel sl) {
        getNavigation().stop();
        // Grief holds it to the candle: wander goals still tick and players push, so it takes no knockback and
        // no step of its own. Pushed off its spot, it drifts back slowly instead of snapping (no jitter).
        var kb = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if (kb != null && !kb.hasModifier(MOURN_ROOTED.id())) kb.addTransientModifier(MOURN_ROOTED);
        double vx = 0, vz = 0;
        if (home != null) {
            double ox = home.getX() + 0.5 - getX(), oz = home.getZ() + 0.5 - getZ();
            if (ox * ox + oz * oz > 0.3 * 0.3) { vx = Math.max(-0.05, Math.min(0.05, ox * 0.1)); vz = Math.max(-0.05, Math.min(0.05, oz * 0.1)); }
        }
        setDeltaMovement(vx, getDeltaMovement().y, vz);
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0);   // the move control mustn't walk it on
        zza = 0;
        xxa = 0;
        clearNoise();
        if (getTarget() != null) super.setTarget(null);
        setYRot(mournYaw);
        yBodyRot = mournYaw;
        yHeadRot = mournYaw;
        setXRot(25F);   // head bowed
        bar.removeAllPlayers();
        if (tickCount % 10 != 0) return;
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(16),
                p -> !p.isSpectator() && !p.getAbilities().instabuild)) {
            if (distanceToSqr(p) < MOURN_WAKE * MOURN_WAKE) { rouse(p); return; }
            if (holdsConcord(p) && hasLineOfSight(p)) com.tmac2k.allclear.story.Thoughts.think(p, "seventh_mourning_concord");
        }
    }

    static boolean holdsConcord(Player p) {
        for (InteractionHand hand : InteractionHand.values()) {
            var s = p.getItemInHand(hand);
            if (s.is(StoryItems.CONCORD_BELL.get()) || s.is(StoryItems.CONCORD_INGOT.get())) return true;
        }
        return false;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if ((mourning || calm > 0) && target != null) return;   // grief first; the fight starts through rouse()
        super.setTarget(target);
    }

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return mourning || calm > 0 ? null : super.getAmbientSound();
    }

    // ---------------------------------------------------------------- the fight

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        if (tickCount % 100 == 1 && over(sl)) return;
        if (calm > 0) { calmStep(sl); return; }
        if (tickCount % 20 == 0) bond(sl);
        if (mourning) { mournStep(sl); return; }
        bar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 10 == 0) BossBars.update(this, bar, true);
        if (phase == 1 && getHealth() <= getMaxHealth() * 0.5F) turn(sl);
        LivingEntity t = getTarget();
        if (t != null && t.isAlive() && !called) { called = true; firstAggro(sl); callPack(sl, 2); }
        if (pause > 0) { pauseStep(sl); resetWhenAlone(sl); return; }
        if (phase == 2 && t != null && --callCooldown <= 0) {
            callCooldown = 600;
            if (packNear(sl) < 3) callPack(sl, 2);
        }
        stuckStep(sl, t);
        screamStep(sl, t);
        lungeStep(sl, t);
        resetWhenAlone(sl);
    }

    /** The world says it's already down or calmed (a copy from an old save, say): it isn't here any more. */
    boolean over(ServerLevel sl) {
        String state = Seventh.Data.get(sl).state;
        if ("down".equals(state) || ("cured".equals(state) && calm <= 0)) {
            bar.removeAllPlayers();
            discard();
            return true;
        }
        return false;
    }

    /** The fight starts: tougher for every extra player close by. */
    void firstAggro(ServerLevel sl) {
        int players = sl.getEntitiesOfClass(Player.class, getBoundingBox().inflate(32),
                p -> !p.isSpectator() && !p.getAbilities().instabuild).size();
        extraPlayers = Math.max(0, players - 1);
        var hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        hp.removeModifier(COOP);
        if (extraPlayers > 0) {
            float share = getHealth() / getMaxHealth();
            hp.addPermanentModifier(new AttributeModifier(COOP, HEALTH_PER_PLAYER * extraPlayers, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            setHealth(getMaxHealth() * share);
        }
    }

    /** The bond: every Restless close by moves quicker while it lives. */
    void bond(ServerLevel sl) {
        for (RestlessEntity r : sl.getEntitiesOfClass(RestlessEntity.class, getBoundingBox().inflate(BOND_RANGE))) {
            if (r == this) continue;
            r.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 50, 0, false, false));
        }
    }

    /** Half health: it turns. A stop and a breath first (so the turn is felt), then faster, shorter tells, another call. */
    void turn(ServerLevel sl) {
        phase = 2;
        bar.setColor(BossEvent.BossBarColor.RED);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(TURNED))
            speed.addPermanentModifier(new AttributeModifier(TURNED, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        scream = 0;
        lunge = 0;
        lunging = 0;
        pause = TURN_PAUSE;
        getNavigation().stop();
        sl.playSound(null, blockPosition(), ModSounds.RESTLESS_DEATH.get(), SoundSource.HOSTILE, 1.6F, 0.4F);
        sl.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY() + 2, getZ(), 30, 1.2, 1.2, 1.2, 0.05);
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(32)))
            Seventh.turned(p);
    }

    /** The stop at the turn: it stands, its breath heaving; at the end, every throat in it at once, and the pack comes. */
    private void pauseStep(ServerLevel sl) {
        pause--;
        getNavigation().stop();
        if (pause % 20 == 10) sl.playSound(null, blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2.0F, 0.6F);
        if (pause % 6 == 0) sl.sendParticles(ParticleTypes.SOUL, getX(), getEyeY(), getZ(), 3, 0.5, 0.3, 0.5, 0.01);
        if (pause > 0) return;
        manyThroats(sl, 2.0F);
        callPack(sl, 3);
        callCooldown = 600;
        screamCooldown = Math.max(screamCooldown, 30);
        lungeCooldown = Math.max(lungeCooldown, 20);
    }

    /** The scream's sound: a Restless's call from many throats at once, pitched down, not one voice. */
    void manyThroats(ServerLevel sl, float volume) {
        BlockPos at = blockPosition();
        sl.playSound(null, at, ModSounds.RESTLESS_AMBIENT.get(), SoundSource.HOSTILE, volume, 0.42F);
        sl.playSound(null, at, ModSounds.RESTLESS_AMBIENT.get(), SoundSource.HOSTILE, volume, 0.53F);
        sl.playSound(null, at, ModSounds.RESTLESS_AMBIENT.get(), SoundSource.HOSTILE, volume, 0.66F);
        sl.playSound(null, at, ModSounds.RESTLESS_HURT.get(), SoundSource.HOSTILE, volume * 0.8F, 0.48F);
    }

    int packNear(ServerLevel sl) {
        return sl.getEntitiesOfClass(RestlessEntity.class, getBoundingBox().inflate(BOND_RANGE), r -> r != this && r.isAlive()).size();
    }

    /** Calls Restless up out of the dark behind its target (or round itself), never past {@link #packCap()} at once. */
    void callPack(ServerLevel sl, int n) {
        int room = packCap() - packNear(sl);
        sl.playSound(null, blockPosition(), ModSounds.RESTLESS_AMBIENT.get(), SoundSource.HOSTILE, 2.0F, 0.5F);
        LivingEntity t = getTarget();
        for (int i = 0; i < Math.min(n, room); i++) {
            BlockPos at = t != null ? behind(sl, t, i) : null;
            if (at == null) {
                double a = getRandom().nextDouble() * Math.PI * 2;
                at = BlockPos.containing(getX() + Math.cos(a) * 5, getY(), getZ() + Math.sin(a) * 5);
                if (!sl.getBlockState(at).isAir() || !sl.getBlockState(at.above()).isAir()) at = blockPosition();
            }
            RestlessEntity r = ModEntities.RESTLESS.get().spawn(sl, at, MobSpawnType.EVENT);
            if (r == null) continue;
            // Not kept: they go when the fight resets or ends (or despawn once everyone's gone).
            r.getPersistentData().putBoolean(PACK_TAG, true);
            if (t != null) r.setTarget(t);
        }
    }

    /**
     * Somewhere to stand just behind {@code t}, on the side away from it (up the stairs, if that's where they are):
     * two free blocks over something solid. Null when there's no such ground.
     */
    @Nullable
    BlockPos behind(ServerLevel sl, LivingEntity t, int i) {
        Vec3 away = t.position().subtract(position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
        away = away.normalize();
        Vec3 sideways = new Vec3(-away.z, 0, away.x).scale(i % 2 == 0 ? 0.0 : 1.0);
        for (int d : new int[] {3, 2, 4, 5}) {
            Vec3 c = t.position().add(away.scale(d)).add(sideways);
            BlockPos col = BlockPos.containing(c);
            for (int dy : new int[] {0, 1, -1, 2, -2, 3, 4}) {
                BlockPos p = col.above(dy);
                if (sl.getBlockState(p).getCollisionShape(sl, p).isEmpty() && sl.getBlockState(p.above()).getCollisionShape(sl, p.above()).isEmpty()
                        && sl.getFluidState(p).isEmpty() && sl.getBlockState(p.below()).isFaceSturdy(sl, p.below(), net.minecraft.core.Direction.UP))
                    return p;
            }
        }
        return null;
    }

    /** Its target stands where it can't reach (a ledge, a ladder, the stairs): scream them down and send the pack round. */
    void stuckStep(ServerLevel sl, @Nullable LivingEntity t) {
        if (t == null || !t.isAlive()) { stuck = Math.min(stuck, 0); return; }
        if (tickCount % 10 != 0) return;
        if (reachable(t)) { stuck = Math.min(stuck, 0); return; }
        stuck += 10;
        if (stuck < STUCK_TICKS) return;
        stuck = -100;   // not every three seconds
        screamFor = t;
        if (scream <= 0 && lunge <= 0 && lunging <= 0) startScream(sl);
        int room = packCap() - packNear(sl);
        for (int i = 0; i < Math.min(2, room); i++) {
            BlockPos at = behind(sl, t, i);
            if (at == null) continue;
            RestlessEntity r = ModEntities.RESTLESS.get().spawn(sl, at, MobSpawnType.EVENT);
            if (r == null) continue;
            r.getPersistentData().putBoolean(PACK_TAG, true);
            r.setTarget(t);
        }
    }

    /** Whether it can walk to {@code t} (a path that gets within reach of it). */
    public boolean reachable(LivingEntity t) {
        if (getBoundingBox().inflate(1.5).intersects(t.getBoundingBox())) return true;
        Path path = getNavigation().createPath(t, 1);
        if (path == null || !path.canReach()) return false;
        var end = path.getEndNode();
        return end != null && end.asVec3().add(0.5, 0, 0.5).distanceToSqr(t.position()) < 2.5 * 2.5;
    }

    /** The scream: stand, rear, draw breath (the tell), then everyone it can see close by is slowed and hurt. */
    void screamStep(ServerLevel sl, @Nullable LivingEntity t) {
        if (scream > 0) {
            scream--;
            getNavigation().stop();
            if (scream % 4 == 0) sl.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getEyeY(), getZ(), 4, 0.4, 0.3, 0.4, 0.02);
            if (scream > 0) return;
            land(sl);
            return;
        }
        if (screamCooldown > 0) { screamCooldown--; return; }
        if (lunge > 0 || lunging > 0 || t == null || distanceToSqr(t) > SCREAM_RANGE * SCREAM_RANGE || !hasLineOfSight(t)) return;
        startScream(sl);
    }

    /** The scream lands: through shields (a sound, not a blow), and anyone perched above it is knocked off. */
    private void land(ServerLevel sl) {
        manyThroats(sl, 2.5F);
        sl.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getEyeY(), getZ(), 1, 0, 0, 0, 0);
        int slow = phase == 2 ? 100 : 60;
        LivingEntity far = screamFor;
        screamFor = null;
        double reach = far != null ? STUCK_SCREAM_RANGE : SCREAM_RANGE;
        for (Player p : sl.getEntitiesOfClass(Player.class, getBoundingBox().inflate(reach))) {
            if (p.getAbilities().invulnerable || p.isSpectator() || !hasLineOfSight(p)) continue;
            if (p != far && distanceToSqr(p) > SCREAM_RANGE * SCREAM_RANGE + 4) continue;
            p.hurt(damageSources().sonicBoom(this), SCREAM_DAMAGE);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slow, 1));
            if (p.getY() > getY() + 3) {
                p.knockback(0.6, getX() - p.getX(), getZ() - p.getZ());
                p.hurtMarked = true;
            }
        }
        screamCooldown = phase == 2 ? 140 : 200;
    }

    public void startScream(ServerLevel sl) {
        scream = phase == 2 ? SCREAM_TELL_2 : SCREAM_TELL;
        getNavigation().stop();
        sl.playSound(null, blockPosition(), ModSounds.RESTLESS_SNIFF.get(), SoundSource.HOSTILE, 2.0F, 0.4F);
    }

    /** The lunge: it crouches (the tell), then leaps at where its target stood when it crouched. Hits on contact only. */
    void lungeStep(ServerLevel sl, @Nullable LivingEntity t) {
        if (lunging > 0) {
            lunging--;
            if (!lungeHit && t != null && t.isAlive() && lungeTouches(t)) {
                lungeHit = true;
                if (t instanceof Player p && p.isBlocking()) knockShield(p);
                t.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * LUNGE_FACTOR);
                triggerAnim("attack", "attack");
            }
            return;
        }
        if (lunge > 0) {
            lunge--;
            getNavigation().stop();
            if (lunge % 3 == 0) sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 5, 0.7, 0.05, 0.7, 0.01);
            if (lunge > 0 || lungeAt == null) return;
            Vec3 d = lungeAt.subtract(position()).multiply(1, 0, 1);
            double len = Math.max(1, d.length());
            Vec3 v = d.scale(Math.min(1.6, len * 0.16) / len);
            setDeltaMovement(v.x, 0.45, v.z);
            hurtMarked = true;
            playSound(ModSounds.RESTLESS_LUNGE.get(), 2.0F, 0.6F);
            lunging = 15;
            lungeHit = false;
            lungeCooldown = phase == 2 ? 80 : 120;
            return;
        }
        if (lungeCooldown > 0) { lungeCooldown--; return; }
        if (scream > 0 || t == null) return;
        double d2 = distanceToSqr(t);
        if (d2 < 4 * 4 || d2 > 14 * 14 || !hasLineOfSight(t)) return;
        startLunge(sl, t);
    }

    /** The lunge connects when its body meets theirs (with a hand's width of reach), not from a distance. */
    public boolean lungeTouches(LivingEntity t) {
        return getBoundingBox().inflate(0.4).intersects(t.getBoundingBox());
    }

    /** A raised shield is knocked aside and stays down a while. */
    public static void knockShield(Player p) {
        p.getCooldowns().addCooldown(p.getUseItem().getItem(), SHIELD_DOWN);
        p.stopUsingItem();
        p.level().broadcastEntityEvent(p, (byte) 30);
    }

    public void startLunge(ServerLevel sl, LivingEntity t) {
        lunge = phase == 2 ? LUNGE_TELL_2 : LUNGE_TELL;
        lungeAt = t.position();
        getNavigation().stop();
        sl.playSound(null, blockPosition(), ModSounds.RESTLESS_SNIFF.get(), SoundSource.HOSTILE, 2.0F, 0.5F);
    }

    /** Nobody left fighting it for ten seconds: it goes home and heals, the pack goes, and the fight starts over. */
    void resetWhenAlone(ServerLevel sl) {
        boolean near = getTarget() != null || !sl.getEntitiesOfClass(Player.class, getBoundingBox().inflate(24),
                p -> !p.isSpectator() && !p.getAbilities().invulnerable).isEmpty();
        idle = near ? 0 : idle + 1;
        if (idle < 200) return;
        idle = 0;
        if (called || getHealth() < getMaxHealth()) {
            var hp = getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) hp.removeModifier(COOP);
            extraPlayers = 0;
            setHealth(getMaxHealth());
            phase = 1;
            called = false;
            pause = 0;
            stuck = 0;
            bar.setColor(BossEvent.BossBarColor.PURPLE);
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(TURNED);
            dismissPack(sl, false);
        }
        if (home != null && distanceToSqr(home.getCenter()) > 16) getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.0);
    }

    /** The Restless it called go back into the dark (with a breath of soul smoke where they stood). */
    public void dismissPack(ServerLevel sl, boolean all) {
        AABB area = getBoundingBox().inflate(all ? 96 : 48);
        List<RestlessEntity> pack = sl.getEntitiesOfClass(RestlessEntity.class, area,
                r -> r != this && r.getPersistentData().getBoolean(PACK_TAG));
        for (RestlessEntity r : pack) {
            sl.sendParticles(ParticleTypes.SOUL, r.getX(), r.getY() + 1, r.getZ(), 6, 0.3, 0.6, 0.3, 0.02);
            r.discard();
        }
    }

    // ---------------------------------------------------------------- the cure

    /**
     * The Concord reaches it (a bell rung close by, or an ingot held out). Only once it has turned: before that the
     * hunt drowns it out. Returns true when it was calmed.
     */
    public boolean concord(ServerPlayer by) {
        if (calm > 0 || !isAlive()) return false;
        if (phase < 2) {
            by.displayClientMessage(Component.translatable("message.allclear.seventh.not_yet").withStyle(net.minecraft.ChatFormatting.GRAY), true);
            return false;
        }
        calm = CALM_TICKS;
        super.setTarget(null);
        getNavigation().stop();
        bar.removeAllPlayers();
        ServerLevel sl = by.serverLevel();
        sl.playSound(null, blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 2.0F, 0.8F);
        for (RestlessEntity r : sl.getEntitiesOfClass(RestlessEntity.class, getBoundingBox().inflate(32))) {
            if (r != this) r.mournAt(blockPosition(), 1200);
        }
        Seventh.cured(sl, this, by);
        return true;
    }

    private void calmStep(ServerLevel sl) {
        calm--;
        super.setTarget(null);
        getNavigation().stop();
        if (calm % 5 == 0) sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.5, getZ(), 4, 0.8, 1.0, 0.8, 0);
        if (calm % 20 == 0) sl.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1, getZ(), 8, 0.6, 1.0, 0.6, 0.02);
        if (calm <= 0) {
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.5, getZ(), 40, 0.8, 1.4, 0.8, 0.05);
            dismissPack(sl, true);   // the ones it called knelt with it; they lie down with it too
            discard();
        }
    }

    /** Offered a Concord ingot: the same as the bell. One ingot is spent. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!stack.is(StoryItems.CONCORD_INGOT.get())) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer sp && concord(sp) && !sp.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // ---------------------------------------------------------------- what it ignores

    /** Nothing breaks the bond itself: a bell, a fallen leader or a broken heart don't send it off. */
    @Override
    public void breakPack(BlockPos from, int ticks) {}

    @Override
    public void mournAt(BlockPos at, int ticks) {}

    @Override
    public boolean isDozing() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (calm > 0) return false;
        boolean wasMourning = mourning;
        boolean hurt = super.hurt(source, amount);
        if (wasMourning && !level().isClientSide && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
            rouse(source.getEntity() instanceof LivingEntity l ? l : null);
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            bar.removeAllPlayers();
            dismissPack(sl, true);   // the bond's gone: the ones it called come apart
            for (RestlessEntity r : sl.getEntitiesOfClass(RestlessEntity.class, getBoundingBox().inflate(32))) {
                if (r != this) r.mournAt(blockPosition(), 600);
            }
            Seventh.down(sl, this, source.getEntity() instanceof ServerPlayer p ? p : null);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("SeventhPhase", phase);
        tag.putBoolean("SeventhCalled", called);
        tag.putInt("SeventhCalm", calm);
        tag.putInt("SeventhExtraPlayers", extraPlayers);
        tag.putBoolean("SeventhMourning", mourning);
        tag.putFloat("SeventhMournYaw", mournYaw);
        if (home != null) tag.putLong("SeventhHome", home.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        phase = Math.max(1, tag.getInt("SeventhPhase"));
        called = tag.getBoolean("SeventhCalled");
        calm = tag.getInt("SeventhCalm");
        extraPlayers = tag.getInt("SeventhExtraPlayers");
        mourning = tag.getBoolean("SeventhMourning");
        mournYaw = tag.getFloat("SeventhMournYaw");
        if (phase == 2) bar.setColor(BossEvent.BossBarColor.RED);
        if (tag.contains("SeventhHome")) setHome(BlockPos.of(tag.getLong("SeventhHome")));
    }
}

package com.tmac2k.allclear.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Game plan 1.9: the Packleader, the first mini-boss. A Restless the others move around: bigger,
 * tougher, and the pack fights harder near it. When it's hurt it calls every Restless in range onto
 * whoever hurt it; when it dies, the pack nearby drops the hunt and gathers at the body to mourn for a minute. It leads the first
 * hunt night, the second night after night one.
 */
public class PackleaderEntity extends RestlessEntity {
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.allclear.packleader"),
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_6);

    public PackleaderEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 40;
    }

    public static AttributeSupplier.Builder createLeaderAttributes() {
        return RestlessEntity.createAttributes()
                .add(Attributes.MAX_HEALTH, 70.0)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.MOVEMENT_SPEED, 0.31)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.SCALE, 1.3);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 10 == 0) BossBars.update(this, bar, !getPersistentData().getBoolean("allclear_elder"));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker) {
            for (RestlessEntity other : level().getEntitiesOfClass(RestlessEntity.class, new AABB(blockPosition()).inflate(24))) {
                if (other != this && other.getTarget() == null) other.setTarget(attacker);
            }
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level().isClientSide) return;
        // The pack breaks: they drop the hunt and scatter.
        for (RestlessEntity other : level().getEntitiesOfClass(RestlessEntity.class, new AABB(blockPosition()).inflate(32))) {
            if (other != this) other.mournAt(blockPosition(), getPersistentData().getBoolean("allclear_elder") ? 300 : 1200);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}

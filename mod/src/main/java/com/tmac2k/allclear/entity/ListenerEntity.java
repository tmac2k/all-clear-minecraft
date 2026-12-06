package com.tmac2k.allclear.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * The Listener (persona critique H7, a new threat from chapter 3): a Restless whose eyes have gone, and
 * whose hearing has grown to make up for it. It can't see you at all, but it hears twice as far as the
 * others, never dozes, and moves fast toward any sound. Light and walls don't matter to it; silence
 * does. Sneak, use the multi-tool slowly, throw a noisemaker the other way.
 */
public class ListenerEntity extends RestlessEntity {
    public ListenerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 12;
    }

    public static AttributeSupplier.Builder createListenerAttributes() {
        return RestlessEntity.createAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.SCALE, 1.1);
    }

    /** Blind: it finds you only by touch. */
    @Override
    public double sightRange(LivingEntity target) {
        return 1.5;
    }

    @Override
    protected int hearingRange() {
        return 32;
    }

    /** Its nose has dulled too: half the usual scent range. */
    @Override
    protected double scentFactor() {
        return 0.5;
    }

    /** It doesn't sleep. */
    @Override
    public boolean isDozing() {
        return false;
    }
}

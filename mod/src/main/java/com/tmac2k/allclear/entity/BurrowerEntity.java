package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.entity.ai.BurrowGoal;
import com.tmac2k.allclear.entity.ai.ClawGoal;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * Fun review P1-11: the Burrower. A Restless that goes under: shut out by a built wall, it tunnels beneath
 * it through soft natural ground ({@link BurrowGoal}), at most {@link BurrowGoal#MAX_TUNNELS} a night, and
 * leaves the hole for the rest of the pack until dawn (or a minute after it dies), when the ground is put
 * back. Only when there's no way under does it claw like the others. Stone or cobble foundations 2 deep stop it.
 * Same model, low, broad and earth-dark.
 */
public class BurrowerEntity extends RestlessEntity {
    public BurrowerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 8;
    }

    public static AttributeSupplier.Builder createBurrowerAttributes() {
        return RestlessEntity.createAttributes()
                .add(Attributes.MAX_HEALTH, 28.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.SCALE, 0.9);
    }

    @Override
    protected void addAttackGoals() {
        BurrowGoal burrow = new BurrowGoal(this);
        goalSelector.addGoal(1, burrow);
        goalSelector.addGoal(1, new ClawGoal(this) {
            @Override
            public boolean canUse() {
                return burrow.blockedRecently() && super.canUse();   // under first; claw only where it can't dig
            }
        });
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, false));
        goalSelector.addGoal(3, new com.tmac2k.allclear.entity.ai.SabotageGoal(this));   // B4: sent at a machine, it cuts what feeds it
    }

    /** Dead, its holes close a minute later ({@link BurrowGoal.Refills}). */
    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (level() instanceof net.minecraft.server.level.ServerLevel sl) BurrowGoal.Refills.ownerDied(sl, getUUID());
    }

    @Override
    public int tint() {
        return 0xFF8E7A62;
    }
}

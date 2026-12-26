package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * STEWARD's forces scale with the story (proposal B1), as the Restless do ({@link RestlessScaling}). One table, read the
 * first time a Facsimile is a squad member, at the world's milestone (the chapter, plus one after the launch). A figure
 * keeps the numbers it got. Health also scales by squad kind; melee and bolts go through {@link StewardFight#UNIT_DAMAGE},
 * floored by the suit worn ({@link Monolith#armourFloor}): 40% gets through a Cradle suit, 30% a Vigil, 20% a Sovereign.
 * <p>
 * Exempt from the health table: figures with a tuned health of their own (the Likenesses, named after you, and the
 * Monolith's). They still hit with the unit damage type.
 */
public final class FacsimileScaling {
    private FacsimileScaling() {}

    public static final net.minecraft.resources.ResourceLocation ID = AllClear.id("facsimile_scaling");
    /** Persistent data: the milestone a figure was scaled at (its melee and bolts read it). */
    public static final String SCALED_TAG = "allclear_scaled";

    /** Per milestone 0-10: health, melee raw, bolt raw. */
    static final float[] HEALTH = {20, 20, 20, 30, 40, 55, 70, 90, 100, 110, 120};
    static final float[] MELEE = {4, 4, 4, 4.5F, 5, 5.5F, 6, 6.5F, 7, 8, 9};
    static final float[] BOLT = {4, 4, 4, 5, 5.5F, 6, 6.5F, 7, 7.5F, 8.5F, 9.5F};
    /** Melee cooldown from milestone 7, so a ring of four can't land ten a second. */
    public static final int SLOW_MELEE_FROM = 7;

    static int clamp(int milestone) {
        return Math.max(0, Math.min(HEALTH.length - 1, milestone));
    }

    public static boolean exempt(FacsimileEntity f) {
        return f.hasCustomName() || f.getPersistentData().getBoolean("allclear_likeness");
    }

    /** The milestone this figure was scaled at, or the world's now if it hasn't been. */
    public static int milestone(FacsimileEntity f) {
        var pd = f.getPersistentData();
        return pd.contains(SCALED_TAG) ? pd.getInt(SCALED_TAG) : clamp(RestlessScaling.milestone(f.level()));
    }

    /** Once per figure, on its first tick as a squad member. */
    public static void apply(FacsimileEntity f, int milestone) {
        int m = clamp(milestone);
        f.getPersistentData().putInt(SCALED_TAG, m);
        if (exempt(f)) return;
        var health = f.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        float target = HEALTH[m] * f.getKind().health;
        double base = health.getBaseValue();
        health.addOrReplacePermanentModifier(new AttributeModifier(ID, target - base, AttributeModifier.Operation.ADD_VALUE));
        f.setHealth(f.getMaxHealth());
        if (f.getKind() == FacsimileEntity.SquadKind.BULWARK) {
            var speed = f.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(0.22);
            var scale = f.getAttribute(Attributes.SCALE);
            if (scale != null) scale.setBaseValue(1.15);   // a head taller and broader: the tell until the panel model lands
        }
        if (f.getKind() == FacsimileEntity.SquadKind.LINEMAN) {
            var kb = f.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (kb != null) kb.setBaseValue(0);
        }
    }

    public static float melee(FacsimileEntity f) {
        float m = MELEE[milestone(f)];
        return f.getKind() == FacsimileEntity.SquadKind.BULWARK ? m * 1.3F : m;
    }

    public static float bolt(FacsimileEntity f) {
        return BOLT[milestone(f)];
    }

    /** Ticks between melee swings. */
    public static int meleeCooldown(FacsimileEntity f) {
        if (f.getKind() == FacsimileEntity.SquadKind.BULWARK) return 30;
        return milestone(f) >= SLOW_MELEE_FROM ? 25 : 20;
    }
}

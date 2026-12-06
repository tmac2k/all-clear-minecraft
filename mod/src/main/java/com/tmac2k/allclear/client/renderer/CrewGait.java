package com.tmac2k.allclear.client.renderer;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * The walk for everyone on the crew model (the crew, Adam), drawn in code from how fast they really
 * move instead of a fixed loop, so the feet keep pace at any speed and a run looks unlike an amble.
 *
 * <p>Runs over the idle animation, which keys every bone touched here on every frame (legs and body
 * position at zero), so adding to a bone's value never piles up from one frame to the next. Only the
 * head's Z turn is set outright, because nothing keys it.
 *
 * <p>Rotation signs in code are GeckoLib's, the reverse of Blockbench on X: a negative X tips a limb
 * or the head forward. Positions are in model pixels, Y up.
 *
 * <p>On top of the stride: shoulders twist against the hips, the body dips at each footfall, the head
 * nods and sways a touch, faster movers lean in and swing harder, and each person has their own stride
 * length, arm swing and bounce so a group walking together doesn't move as one. A hit makes them
 * flinch: head and shoulders jerk back, arms come up, knees give a little.
 */
public final class CrewGait {
    private CrewGait() {}

    /**
     * @param restTilt the head's Z tilt while standing (the caller's idle touch); faded out as they move
     */
    public static void apply(AnimationProcessor<?> bones, LivingEntity entity, AnimationState<?> state, float restTilt) {
        float partial = state.getPartialTick();
        float amount = Mth.clamp(state.getLimbSwingAmount(), 0F, 1F);
        // 0 standing, 1 at a steady walk; and 0 at a walk, 1 at a run.
        float walk = Mth.clamp(amount * 2.5F, 0F, 1F);
        float run = Mth.clamp((amount - 0.45F) / 0.4F, 0F, 1F);

        // Each person walks a little differently, fixed for life.
        int h = Mth.murmurHash3Mixer(entity.getId() * 0x9E3779B9);
        float stride = 0.92F + 0.16F * unit(h);
        float armSwing = 0.85F + 0.3F * unit(h >>> 8);
        float armOut = 0.02F + 0.06F * unit(h >>> 16);
        float bounce = 0.7F + 0.5F * unit(h >>> 24);

        float p = state.getLimbSwing() * 0.6662F * stride;
        float c = Mth.cos(p);
        float s = Mth.sin(p);

        // Legs: the vanilla stride at a walk, easing into a ceiling (about 45 degrees) at a run; the plain
        // vanilla swing reaches 90 degrees at full flee speed and they look like they're hurdling.
        float leg = c * soft(1.4F * amount, 0.8F);
        add(bones.getBone("right_leg"), leg, 0, 0);
        add(bones.getBone("left_leg"), -leg, 0, 0);

        // Arms swing against the legs; at a run they pump harder (up to about 50 degrees) and sit a
        // little out from the body.
        float arm = c * soft(amount * armSwing * (1F + 0.35F * run), 0.9F);
        float bend = -0.12F * run;                      // forearms forward when running (the whole arm, on this model)
        float out = armOut * walk + 0.08F * run;
        add(bones.getBone("right_arm"), -arm + bend, 0, out);
        add(bones.getBone("left_arm"), arm + bend, 0, -out);

        GeoBone body = bones.getBone("body");
        GeoBone head = bones.getBone("head");

        // Body: twist with the arms, dip at each footfall (down only: the torso never lifts off the legs),
        // and lean into the walk a little more at speed.
        if (body != null) {
            body.setRotY(body.getRotY() + s * 0.07F * walk);
            body.setRotX(body.getRotX() - (0.03F * walk + 0.06F * run));
            body.setPosY(body.getPosY() - Math.abs(c) * 0.55F * bounce * walk);
        }

        // Head: a small nod with each step, a slow sway side to side, and steadier at a run.
        if (head != null) {
            head.setRotX(head.getRotX() + Mth.sin(p * 2F) * 0.035F * walk * (1F - 0.5F * run));
            head.setRotZ(restTilt * (1F - walk) + s * 0.045F * walk);
        }

        flinch(entity, partial, body, head, bones.getBone("right_arm"), bones.getBone("left_arm"),
                bones.getBone("right_leg"), bones.getBone("left_leg"));
    }

    /** The jolt of a hit, sharp at once and easing off over the half second of hurt time. */
    private static void flinch(LivingEntity entity, float partial, GeoBone body, GeoBone head,
                               GeoBone rightArm, GeoBone leftArm, GeoBone rightLeg, GeoBone leftLeg) {
        if (entity.hurtTime <= 0 || entity.hurtDuration <= 0 || entity.deathTime > 0) return;
        float f = Mth.clamp((entity.hurtTime - partial) / entity.hurtDuration, 0F, 1F);
        float k = f * f * (3F - 2F * f);
        if (body != null) {
            body.setRotX(body.getRotX() + 0.16F * k);
            body.setPosY(body.getPosY() - 0.6F * k);
        }
        if (head != null) head.setRotX(head.getRotX() + 0.3F * k);
        add(rightArm, -0.45F * k, 0, 0.25F * k);
        add(leftArm, -0.45F * k, 0, -0.25F * k);
        add(rightLeg, -0.15F * k, 0, 0);
        add(leftLeg, 0.1F * k, 0, 0);
    }

    private static void add(GeoBone bone, float x, float y, float z) {
        if (bone == null) return;
        bone.setRotX(bone.getRotX() + x);
        bone.setRotY(bone.getRotY() + y);
        bone.setRotZ(bone.getRotZ() + z);
    }

    /** About {@code x} while small, never past {@code max}. */
    private static float soft(float x, float max) {
        return max * (float) Math.tanh(x / max);
    }

    /** 0..1 from the low 8 bits. */
    private static float unit(int bits) {
        return (bits & 0xFF) / 255F;
    }
}

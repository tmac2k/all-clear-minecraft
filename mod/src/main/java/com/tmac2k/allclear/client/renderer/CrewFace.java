package com.tmac2k.allclear.client.renderer;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * The moving face on the crew models (geo/entity/crew_N.geo.json and noor.geo.json, built by
 * tools/textures/BuildCrew.java): eye whites with pupils that slide, brows that lift and tilt, eyelids
 * that close from the top, and a mouth that drops open.
 *
 * <ul>
 *   <li><b>Eyes</b> look a little further than the head turns, and every few seconds glance off somewhere
 *       and come back, quickly, the way eyes jump. Walking, they look where they're going.</li>
 *   <li><b>Blinks</b> close and open over three ticks instead of flashing. Asleep or dead, shut; dazed,
 *       half shut.</li>
 *   <li><b>Brows</b> shoot up at a hit, lift and pinch together in fear (running, dazed), and drop and
 *       knit while swinging at something.</li>
 *   <li><b>The mouth</b> drops open at a hit and hangs a little open while running.</li>
 * </ul>
 *
 * Every value is set outright each frame (nothing in the animation files keys these bones), so there's no
 * build-up between frames. Signs are in the model's own axes: posX moves toward model +x, which is the
 * entity's left and the viewer's right; a positive Z turn on a brow lifts its inner (nose-side) end on
 * the entity's right brow.
 */
public final class CrewFace {
    private CrewFace() {}

    /** How shut the eyes are between blinks. */
    public enum Lids { OPEN, DAZED, SHUT }

    /** How far the eyes travel: a whole pixel, the width of the iris. */
    private static final float PUPIL_TRAVEL = 1F;

    public static void apply(AnimationProcessor<?> bones, LivingEntity entity, AnimationState<?> state, Lids lids) {
        float partial = state.getPartialTick();
        float time = entity.tickCount + partial;
        float amount = Mth.clamp(state.getLimbSwingAmount(), 0F, 1F);
        float walk = Mth.clamp(amount * 2.5F, 0F, 1F);
        float run = Mth.clamp((amount - 0.45F) / 0.35F, 0F, 1F);

        float hurt = 0F;
        if (entity.hurtTime > 0 && entity.hurtDuration > 0 && entity.deathTime == 0) {
            float f = Mth.clamp((entity.hurtTime - partial) / entity.hurtDuration, 0F, 1F);
            hurt = f * f * (3F - 2F * f);
        }
        float fear = Math.max(run, lids == Lids.DAZED ? 0.7F : 0F);
        float attack = entity.getAttackAnim(partial);
        float anger = attack > 0F ? Mth.sin(attack * Mth.PI) : 0F;

        // ---- lids
        float shut;
        if (lids == Lids.SHUT || entity.deathTime > 0) shut = 1F;
        else {
            shut = Math.max(blink(entity, time), lids == Lids.DAZED ? 0.45F : 0F);
            shut *= 1F - hurt;                       // eyes fly open at a hit
        }
        setLid(bones.getBone("right_lid"), shut);
        setLid(bones.getBone("left_lid"), shut);
        GeoBone lidGroup = bones.getBone("eyelids");
        if (lidGroup != null) lidGroup.setHidden(false);

        // ---- pupils: lead the head a little, and glance about when standing.
        float look = 0F;
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (data != null) look = Mth.clamp(data.netHeadYaw() / 50F, -0.6F, 0.6F);
        look += glance(entity, time) * (1F - walk) * (1F - fear);
        look = Mth.clamp(look, -1F, 1F) * PUPIL_TRAVEL;
        // The painted iris sits on each eye's inner pixel: one eye's pupil can only move outward (toward
        // model -x for the entity's right eye), the other's toward +x.
        setPosX(bones.getBone("right_pupil"), Math.min(0F, look));
        setPosX(bones.getBone("left_pupil"), Math.max(0F, look));

        // ---- brows
        float lift = 0.55F * hurt + 0.35F * fear - 0.3F * anger + 0.15F * browFlick(entity, time) * (1F - walk);
        float pinch = 0.28F * fear + 0.1F * hurt - 0.32F * anger;     // + inner ends up (worry), - knit (anger)
        GeoBone rb = bones.getBone("right_brow"), lb = bones.getBone("left_brow");
        if (rb != null) { rb.setPosY(lift); rb.setRotZ(pinch); }
        if (lb != null) { lb.setPosY(lift); lb.setRotZ(-pinch); }

        // ---- mouth
        float open = Math.max(hurt, 0.5F * run);
        GeoBone mouth = bones.getBone("mouth_open");
        if (mouth != null) {
            mouth.setHidden(open < 0.08F);
            mouth.setScaleY(Math.max(open, 0.01F));
        }
    }

    private static void setLid(GeoBone lid, float shut) {
        if (lid == null) return;
        lid.setHidden(shut < 0.04F);
        lid.setScaleY(Math.max(shut, 0.01F));
    }

    private static void setPosX(GeoBone bone, float x) {
        if (bone != null) bone.setPosX(x);
    }

    /**
     * 0 open to 1 shut. Each person blinks on their own irregular rhythm (one blink in every 4.5 s window,
     * now and then a double), closing and opening over three ticks.
     */
    public static float blink(LivingEntity e, float time) {
        float t = time + e.getId() * 53;
        int cycle = Mth.floor(t / 90F);
        float pos = t - cycle * 90F;
        int hash = Mth.murmurHash3Mixer(cycle * 31 + e.getId());
        int at = Math.floorMod(hash, 80);
        float s = blinkShape(pos - at);
        if ((hash & 0x700) == 0) s = Math.max(s, blinkShape(pos - at - 5));   // a double blink
        return s;
    }

    /** Down in one tick, held a tick, up over one and a half. */
    private static float blinkShape(float x) {
        if (x < 0F || x > 3.5F) return 0F;
        if (x < 1F) return x;
        if (x < 2F) return 1F;
        return 1F - (x - 2F) / 1.5F;
    }

    /**
     * Where the eyes wander when nothing holds them: a new place every 2.5 to 5 seconds, often straight
     * ahead, reached in about two ticks.
     */
    private static float glance(LivingEntity e, float time) {
        float t = time + e.getId() * 37;
        int slot = Mth.floor(t / 70F);
        float into = t - slot * 70F;
        float now = glanceAt(e, slot), before = glanceAt(e, slot - 1);
        float k = Mth.clamp(into / 2.5F, 0F, 1F);
        return Mth.lerp(k * k * (3F - 2F * k), before, now);
    }

    private static float glanceAt(LivingEntity e, int slot) {
        int h = Mth.murmurHash3Mixer(slot * 0x2545F491 + e.getId());
        return switch (Math.floorMod(h, 7)) {
            case 0 -> -0.9F;
            case 1 -> -0.5F;
            case 5 -> 0.5F;
            case 6 -> 0.9F;
            default -> 0F;
        };
    }

    /** Now and then the brows lift for a moment with a glance, as if something caught their interest. */
    private static float browFlick(LivingEntity e, float time) {
        float t = time + e.getId() * 37;
        int slot = Mth.floor(t / 70F);
        if ((Mth.murmurHash3Mixer(slot * 977 + e.getId()) & 7) != 0) return 0F;
        float into = t - slot * 70F;
        return into < 14F ? Mth.sin(into / 14F * Mth.PI) : 0F;
    }
}

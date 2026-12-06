package com.tmac2k.allclear.client.model;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Restless walk hunched over with their heads hanging. Every so often one lifts its head and
 * stares straight at you, then drops it again.
 *
 * <p>GeckoLib's built-in head turning ({@code turnsHead}) replaces the head bone's rotation, which
 * throws away the hunch and points the face at the ground, so it is off here. Instead the head keeps
 * its animated pose and, during a "look", blends towards facing the local player. The body is tipped
 * forward, so the look rotation is worked out in the body's frame to keep the face level.
 */
public class RestlessModel extends DefaultedEntityGeoModel<RestlessEntity> {
    /** Only look up at a player this close (blocks). */
    private static final double LOOK_RANGE = 16.0;
    /** Ticks between looks: 4 to 10 seconds. */
    private static final int MIN_GAP = 80, MAX_GAP = 200;
    /** How long a look lasts: 1.5 to 3 seconds. */
    private static final int MIN_LOOK = 30, MAX_LOOK = 60;
    /** Fraction of the way to the target pose covered per tick (raising, lowering). */
    private static final float RAISE_SPEED = 0.18F, LOWER_SPEED = 0.08F;
    private static final float MAX_YAW = 70F, MIN_PITCH = -45F, MAX_PITCH = 35F;

    private final Map<RestlessEntity, LookState> looks = new WeakHashMap<>();

    public RestlessModel() {
        super(AllClear.id("restless"), false);
    }

    @Override
    public void setCustomAnimations(RestlessEntity entity, long instanceId, AnimationState<RestlessEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);

        GeoBone head = getAnimationProcessor().getBone("head");
        GeoBone body = getAnimationProcessor().getBone("body");
        Player player = Minecraft.getInstance().player;
        if (head == null || body == null || player == null) return;

        float partialTick = state.getPartialTick();
        float age = entity.tickCount + partialTick;
        LookState look = looks.computeIfAbsent(entity, e -> new LookState(e.getRandom(), age));
        float blend = look.update(entity, player, age);
        if (blend <= 0.001F) return;

        // Where the player is, relative to the way the Restless is facing.
        Vec3 eyes = entity.getEyePosition(partialTick);
        Vec3 to = player.getEyePosition(partialTick).subtract(eyes);
        float worldYaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90F;
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float yaw = Mth.clamp(Mth.wrapDegrees(worldYaw - bodyYaw), -MAX_YAW, MAX_YAW);
        float pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
        pitch = Mth.clamp(pitch, MIN_PITCH, MAX_PITCH);

        // GeckoLib turns each bone Z, then Y, then X, with yaw and pitch negated compared to vanilla.
        // A head on an upright body would just use Ry(-yaw) * Rx(-pitch); undo the body's lean first
        // so the face ends up level.
        Quaternionf bodyRot = new Quaternionf().rotationZYX(body.getRotZ(), body.getRotY(), body.getRotX());
        Quaternionf target = bodyRot.conjugate()
                .mul(new Quaternionf().rotationY(-yaw * Mth.DEG_TO_RAD))
                .mul(new Quaternionf().rotationX(-pitch * Mth.DEG_TO_RAD));
        Quaternionf current = new Quaternionf().rotationZYX(head.getRotZ(), head.getRotY(), head.getRotX());
        Vector3f euler = current.slerp(target, blend).getEulerAnglesZYX(new Vector3f());
        head.setRotX(euler.x);
        head.setRotY(euler.y);
        head.setRotZ(euler.z);
    }

    /** One Restless's look timer and how far its head is raised (0 hanging, 1 staring). */
    private static final class LookState {
        private final RandomSource random;
        private float nextLookAt;
        private float lookUntil;
        private float lastAge;
        private float blend;

        LookState(RandomSource random, float age) {
            this.random = random;
            this.lastAge = age;
            this.nextLookAt = age + gap();
        }

        float update(RestlessEntity entity, Player player, float age) {
            float dt = Mth.clamp(age - lastAge, 0F, 5F);
            lastAge = age;

            boolean looking = age < lookUntil;
            if (!looking && age >= nextLookAt) {
                // Try again in a while either way; only look if it can actually see you.
                nextLookAt = age + gap();
                if (!entity.isDeadOrDying()
                        && entity.distanceToSqr(player) < LOOK_RANGE * LOOK_RANGE
                        && entity.hasLineOfSight(player)) {
                    lookUntil = age + MIN_LOOK + random.nextInt(MAX_LOOK - MIN_LOOK + 1);
                    nextLookAt = lookUntil + gap();
                    looking = true;
                }
            }

            float goal = looking ? 1F : 0F;
            float speed = looking ? RAISE_SPEED : LOWER_SPEED;
            blend += (goal - blend) * (1F - (float) Math.pow(1F - speed, dt));
            return blend;
        }

        private float gap() {
            return MIN_GAP + random.nextInt(MAX_GAP - MIN_GAP + 1);
        }
    }
}

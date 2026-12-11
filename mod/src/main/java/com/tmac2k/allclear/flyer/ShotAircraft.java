package com.tmac2k.allclear.flyer;

import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.worldgen.design.StarterAircraft;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Aircraft for the trailer's shot scripts ({@code /allclear shotcraft}): a Kestrel or survey flyer whose pilot's inputs
 * come from the script instead of a keyboard, so a parked camera can watch one take off, fly past and climb away.
 * Immersive Aircraft zeroes a non-player pilot's inputs every tick before the controller reads them, so the inputs are
 * applied inside the controller, like held keys (the same trick as the airfield game tests). Clients see ordinary
 * Kestrels and flyers: only the server-side object is this subclass, and a reload turns it back into a plain one.
 */
public final class ShotAircraft {
    private ShotAircraft() {}

    /** Held inputs per craft: x (turn / strafe), y (throttle / climb), z (pitch / forward), each -1..1. */
    private static final Map<UUID, float[]> INPUTS = new ConcurrentHashMap<>();

    public static final class Kestrel extends KestrelEntity {
        public Kestrel(ServerLevel level) {
            super(ModEntities.KESTREL.get(), level);
        }

        @Override
        protected void updateController() {
            float[] in = INPUTS.get(getUUID());
            if (in != null) setInputs(in[0], in[1], in[2]);
            super.updateController();
        }
    }

    public static final class Flyer extends SurveyFlyerEntity {
        public Flyer(ServerLevel level) {
            super(ModEntities.SURVEY_FLYER.get(), level);
        }

        @Override
        protected void updateController() {
            float[] in = INPUTS.get(getUUID());
            if (in != null) setInputs(in[0], in[1], in[2]);
            super.updateController();
            if (in == null || (in[1] == 0 && in[2] == 0)) return;
            // A scripted pilot isn't one the quadrocopter will start its rotors for: keep them turning, and if they're
            // still spooling, carry the craft on the inputs directly (up y, forward z along its heading).
            setEngineTarget(1F);
            if (getEnginePower() < 0.5F) {
                var fwd = Vec3.directionFromRotation(0, getYRot());
                setDeltaMovement(getDeltaMovement().scale(0.9).add(fwd.x * in[2] * 0.05, in[1] * 0.06 + 0.04, fwd.z * in[2] * 0.05));
            }
        }
    }

    /** A fuelled craft at {@code at} facing {@code yaw}, tagged {@code shotcraft} (and {@code tag}, if given), inputs at rest. */
    public static Entity spawn(ServerLevel level, boolean kestrel, Vec3 at, float yaw, String tag) {
        var craft = kestrel ? new Kestrel(level) : new Flyer(level);
        craft.moveTo(at.x, at.y, at.z, yaw, 0F);
        craft.setYRot(yaw);
        craft.yRotO = yaw;
        StarterAircraft.fillFuel(craft);
        craft.addTag("shotcraft");
        if (tag != null && !tag.isBlank()) craft.addTag(tag);
        level.addFreshEntity(craft);
        INPUTS.put(craft.getUUID(), new float[3]);
        return craft;
    }

    /** Sets the held inputs of every shot craft carrying {@code tag} ("shotcraft" for all). Returns how many. */
    public static int input(ServerLevel level, String tag, float x, float y, float z) {
        int n = 0;
        for (Entity e : level.getAllEntities()) {
            if ((e instanceof Kestrel || e instanceof Flyer) && e.getTags().contains(tag)) {
                INPUTS.put(e.getUUID(), new float[] {x, y, z});
                n++;
            }
        }
        return n;
    }

    /** Removes every shot craft (and lets go of their inputs). */
    public static int clear(ServerLevel level) {
        int n = 0;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof Kestrel || e instanceof Flyer) {
                e.ejectPassengers();
                e.discard();
                n++;
            }
        }
        INPUTS.clear();
        return n;
    }
}

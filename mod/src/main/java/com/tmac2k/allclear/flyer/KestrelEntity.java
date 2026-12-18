package com.tmac2k.allclear.flyer;

import com.tmac2k.allclear.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.AirplaneEntity;

/**
 * The M-01 Kestrel (docs/kestrel-plan.md): a one-seat reconnaissance aircraft with a sealed-looking canopy,
 * a split nose and twin aft engines. All flight comes from Immersive Aircraft's airplane (forward flight,
 * banking, takeoff and landing, no hover); its stats, seat and hitboxes are read from
 * data/allclear/aircraft/kestrel.json through this entity type's id.
 *
 * <p>Two things are its own. Landing thrusters: an IA airplane loses all lift below about 0.67 blocks a
 * tick, so throttling down to land made it fall like a stone, and IA turns any touchdown faster than about
 * 0.05 blocks a tick into collision damage (x40), which blew the Kestrel up. Near the ground its sink rate is
 * now capped, easing to a soft touchdown, and a stalled Kestrel settles instead of plunging. Sound: the
 * Create Propulsion thruster loop (the scout lander's rockets), played by {@code KestrelEngineSound}.
 */
public class KestrelEntity extends AirplaneEntity {
    /** Below this height the landing thrusters cap the sink rate. */
    static final double CUSHION_HEIGHT = 8.0;
    /** Sink rate at touchdown, in blocks a tick: under IA's collision-damage threshold. */
    static final double TOUCHDOWN_SINK = 0.04;
    /** Sink rate at the top of the cushion, and the most a stalled Kestrel sinks anywhere. */
    static final double SETTLE_SINK = 0.6;
    /** Horizontal speed under which the Kestrel counts as stalled (lift is gone). */
    static final double STALL_SPEED = 0.45;

    static final SoundEvent THRUSTER_STARTUP = sound("thruster_startup");
    static final SoundEvent THRUSTER_LOOP = sound("thruster_loop");
    static final SoundEvent THRUSTER_OFF = sound("thruster_off");

    /** 0..1: how hard the landing thrusters are working, for the sound. Set wherever this entity moves. */
    private float cushion;
    /** Client only: the looping engine sound (a {@code KestrelEngineSound}); typed loosely for the server. */
    private Object engineSound;

    public KestrelEntity(EntityType<? extends AircraftEntity> type, Level level) {
        super(type, level, true);
    }

    private static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("createpropulsion", name));
    }

    @Override
    public Item asItem() {
        return ModItems.KESTREL.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            com.tmac2k.allclear.client.KestrelEngineSound.tick(this);
        }
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        if (type == MoverType.SELF && movement.y < 0) {
            double maxSink = maxSink(movement);
            if (-movement.y > maxSink) {
                cushion = Math.min(1F, cushion + 0.25F);
                movement = new Vec3(movement.x, -maxSink, movement.z);
                Vec3 v = getDeltaMovement();
                setDeltaMovement(v.x, Math.max(v.y, -maxSink), v.z);
            } else {
                cushion = Math.max(0F, cushion - 0.05F);
            }
        } else {
            cushion = Math.max(0F, cushion - 0.05F);
        }
        super.move(type, movement);
    }

    /** The fastest the Kestrel may sink this tick: eased near the ground, capped when stalled. */
    private double maxSink(Vec3 movement) {
        double ground = groundBelow(Vec3.ZERO);
        double ahead = groundBelow(new Vec3(movement.x * 4, 0, movement.z * 4));
        double height = Math.min(ground, ahead);
        double limit = Double.MAX_VALUE;
        if (height < CUSHION_HEIGHT) {
            limit = TOUCHDOWN_SINK + (height / CUSHION_HEIGHT) * (SETTLE_SINK - TOUCHDOWN_SINK);
        }
        if (movement.horizontalDistance() < STALL_SPEED) {
            limit = Math.min(limit, SETTLE_SINK);
        }
        return limit;
    }

    /** Height of the Kestrel's underside above the first solid block or fluid below {@code offset}. */
    private double groundBelow(Vec3 offset) {
        Vec3 from = position().add(offset);
        Vec3 to = from.subtract(0, CUSHION_HEIGHT, 0);
        HitResult hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        return hit.getType() == HitResult.Type.MISS ? CUSHION_HEIGHT : from.y - hit.getLocation().y;
    }

    /** The thruster start-up roar, also played when a Forgotten fires up a stolen aircraft. */
    public static SoundEvent startupSound() {
        return THRUSTER_STARTUP;
    }

    /** How hard the landing thrusters are firing (0..1). */
    public float cushion() {
        return cushion;
    }

    public Object engineSoundInstance() {
        return engineSound;
    }

    public void setEngineSoundInstance(Object sound) {
        engineSound = sound;
    }

    public SoundEvent thrusterLoop() {
        return THRUSTER_LOOP;
    }

    public SoundEvent thrusterOff() {
        return THRUSTER_OFF;
    }

    /**
     * Silent: the rocket loop in {@code KestrelEngineSound} replaces IA's per-cycle propeller sound. IA plays it at
     * {@code min(1, getEngineVolume() + engineSpinUpStrength)}, and the spin-up term rises to full whenever the engine
     * speeds up or slows down, so a plain 0 here still let the propeller through under the rockets. Cancel it out.
     */
    @Override
    protected float getEngineVolume() {
        return -engineSpinUpStrength;
    }

    @Override
    protected SoundEvent getEngineStartSound() {
        return THRUSTER_STARTUP;
    }

    @Override
    public double getZoom() {
        return 5.0;
    }
}

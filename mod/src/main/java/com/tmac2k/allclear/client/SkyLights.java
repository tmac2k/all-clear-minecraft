package com.tmac2k.allclear.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tmac2k.allclear.sky.Ship;
import com.tmac2k.allclear.worldgen.design.Porchlight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * The amber light: the Porchlight's beacon, seen from the ground long before its chunks are in view (Line of
 * Sight, slice A). A small additive star drawn toward the ship, pulled in to just inside the view distance so the
 * terrain still hides it. It blinks a slow double hail. Close to, the real hull and its beacons take over and the
 * star fades out.
 */
public final class SkyLights {
    private SkyLights() {}

    /** Inside this range the real ship is in view, so the star fades. */
    static final double HANDOVER_NEAR = 160, HANDOVER_FAR = 260;
    /** A two-second hail: two short flashes, then dark. */
    static final int PERIOD = 40;

    public static void register(IEventBus bus) {
        bus.addListener(SkyLights::render);
        bus.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> { Ship.clientOrigin = null; Ship.clientSigned = false; });
    }

    /** How bright the hail is at {@code time} ticks: 1 in a flash, a low ember between them. */
    static float hail(float time) {
        float t = time % PERIOD;
        boolean flash = t < 4 || t >= 8 && t < 12 || Ship.clientSigned && t >= 16 && t < 20;   // a third blink once somebody has signed aboard
        return flash ? 1F : 0.18F;
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        BlockPos ship = Ship.clientOrigin;
        Minecraft mc = Minecraft.getInstance();
        if (ship == null || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        Vec3 cam = e.getCamera().getPosition();
        Vec3 beacon = new Vec3(ship.getX() + 120.5, ship.getY() + Porchlight.MAX_Y + 0.5, ship.getZ() + 0.5);
        Vec3 to = beacon.subtract(cam);
        double dist = to.length();
        if (dist < HANDOVER_NEAR) return;
        float fade = (float) Math.min(1, (dist - HANDOVER_NEAR) / (HANDOVER_FAR - HANDOVER_NEAR));
        // Draw it inside the far plane, in the ship's direction.
        double reach = Math.min(dist, mc.options.getEffectiveRenderDistance() * 16 * 0.9);
        Vec3 at = to.scale(reach / dist);
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float bright = hail(mc.level.getGameTime() + partial) * fade;
        float size = (float) (reach * 0.012);

        // A billboard facing the camera: two axes at right angles to the line of sight.
        Vec3 fwd = at.normalize();
        Vec3 right = fwd.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1e-6) right = new Vec3(1, 0, 0);
        right = right.normalize();
        Vec3 up = right.cross(fwd).normalize();

        PoseStack ps = e.getPoseStack();
        Matrix4f m = ps.last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(PerimeterBeamType.BEAM);
        // A hot core in two wider, fainter shells: Marian orange.
        quad(vc, m, at, right, up, size * 3.2F, 1F, 0.52F, 0.10F, 0.22F * bright);
        quad(vc, m, at, right, up, size * 1.7F, 1F, 0.62F, 0.18F, 0.55F * bright);
        quad(vc, m, at, right, up, size, 1F, 0.86F, 0.55F, 0.95F * bright);
        buffers.endBatch(PerimeterBeamType.BEAM);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 right, Vec3 up, float s, float r, float g, float b, float a) {
        Vec3 dr = right.scale(s), du = up.scale(s);
        vertex(vc, m, c.subtract(dr).subtract(du), r, g, b, a);
        vertex(vc, m, c.add(dr).subtract(du), r, g, b, a);
        vertex(vc, m, c.add(dr).add(du), r, g, b, a);
        vertex(vc, m, c.subtract(dr).add(du), r, g, b, a);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
    }
}

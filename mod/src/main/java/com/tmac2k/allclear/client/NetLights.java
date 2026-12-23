package com.tmac2k.allclear.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tmac2k.allclear.world.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * The net's mast lights (Line of Sight, slice C): every restored station shows a steady amber star at the top of
 * its mast, seen from far past the chunks that hold it, brightest at night. A slow aviation pulse, each mast on its
 * own beat. The microwave hop, once aligned, shows a thin amber line between its two dishes.
 */
public final class NetLights {
    private NetLights() {}

    /** Close to, the real lamp does the work: the star fades in over this range. */
    static final double NEAR = 24, FULL = 72;
    /** Past this the star is gone. */
    static final double FAR = 1400;

    public static void register(IEventBus bus) {
        bus.addListener(NetLights::render);
        bus.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> Net.clientEntries = java.util.List.of());
    }

    /** A slow pulse: mostly on, dipping every three seconds, offset per mast. */
    static float pulse(float time, int salt) {
        float t = (time + salt * 17) % 60 / 60F;
        return 0.55F + 0.45F * (float) Math.pow(Math.sin(t * Math.PI), 2);
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        var entries = Net.clientEntries;
        if (entries.isEmpty() || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        Vec3 cam = e.getCamera().getPosition();
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float time = mc.level.getGameTime() + partial;
        // By day the star is a faint glint; at night it carries.
        float dark = 1F - mc.level.getSkyDarken(partial);
        float night = 0.3F + 0.7F * Math.min(1F, dark * 1.6F);
        double view = mc.options.getEffectiveRenderDistance() * 16 * 0.9;
        PoseStack ps = e.getPoseStack();
        Matrix4f m = ps.last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(PerimeterBeamType.BEAM);
        Vec3 hopA = null, hopB = null;
        int salt = 0;
        for (Net.Entry en : entries) {
            salt++;
            // The far dish comes up with the signal the near one has of it: nothing off the mark, a star full on, in fifths between.
            float strength = 1F;
            if (en.kind() == Net.LISTED) {
                // Listed by the relay's sweep and not answering: a small grey light, a second on and two off, by day as well as by night.
                if ((time + salt * 23) % 60 >= 20) continue;
                Vec3 to = new Vec3(en.x() + 0.5, en.y() + 0.5, en.z() + 0.5).subtract(cam);
                double dist = to.length();
                if (dist < FULL) continue;
                double reach = Math.min(dist, view);
                Vec3 at = to.scale(reach / dist);
                float size = (float) (0.35 + reach * 0.006) * 0.5F;
                Vec3 right = at.normalize().cross(new Vec3(0, 1, 0)).normalize();
                Vec3 up = right.cross(at.normalize()).normalize();
                glow(vc, m, at, right, up, size * 3.4F, 0.72F, 0.78F, 0.84F, 0.30F);
                glow(vc, m, at, right, up, size * 1.2F, 0.9F, 0.93F, 0.96F, 0.85F);
                continue;
            }
            if (en.kind() == Net.FAR_FAINT) {
                strength = (en.name().charAt(en.name().length() - 1) - '0') / 5F * 0.8F;
                if (strength <= 0F) continue;
            } else if (en.kind() != Net.RESTORED && en.kind() != Net.FAR_END) continue;
            Vec3 lamp = new Vec3(en.x() + 0.5, en.y() + 0.5, en.z() + 0.5);
            if (en.name().equals("station_4")) hopA = lamp;
            if (en.kind() == Net.FAR_END) hopB = lamp;
            Vec3 to = lamp.subtract(cam);
            double dist = to.length();
            if (dist < NEAR || dist > FAR) continue;
            float fade = (float) Math.min(1, (dist - NEAR) / (FULL - NEAR)) * (float) Math.min(1, (FAR - dist) / 200);
            double reach = Math.min(dist, view);
            Vec3 at = to.scale(reach / dist);
            float bright = pulse(time, salt) * fade * night * strength;
            // Bigger than its distance alone would make it, so it reads as a light and not a pixel.
            float size = (float) (0.35 + reach * 0.006);
            Vec3 fwd = at.normalize();
            Vec3 right = fwd.cross(new Vec3(0, 1, 0));
            if (right.lengthSqr() < 1e-6) right = new Vec3(1, 0, 0);
            right = right.normalize();
            Vec3 up = right.cross(fwd).normalize();
            // A soft round glow, a hot core, and a four-point flare: a lamp seen through air, not a square.
            glow(vc, m, at, right, up, size * 4.2F, 1F, 0.55F, 0.10F, 0.34F * bright);
            glow(vc, m, at, right, up, size * 1.7F, 1F, 0.72F, 0.25F, 0.8F * bright);
            glow(vc, m, at, right, up, size * 0.7F, 1F, 0.92F, 0.70F, bright);
            lozenge(vc, m, at, right, up, size * 7F, size * 0.22F, 1F, 0.66F, 0.2F, 0.5F * bright);
            lozenge(vc, m, at, up, right, size * 5F, size * 0.22F, 1F, 0.66F, 0.2F, 0.4F * bright);
        }
        if (hopA != null && hopB != null) beam(vc, m, cam, hopA.add(0, -7, 0), hopB.add(0, -7, 0), view, 0.10F + 0.14F * night * pulse(time, 3));
        buffers.endBatch(PerimeterBeamType.BEAM);
    }

    /** The hop: a thin ribbon between the two dishes, in lengths short enough that the far plane never clips a whole one away. */
    private static void beam(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, double view, float alpha) {
        Vec3 span = b.subtract(a);
        int pieces = Math.max(1, (int) (span.length() / 16));
        for (int i = 0; i < pieces; i++) {
            Vec3 p0 = a.add(span.scale(i / (double) pieces)).subtract(cam), p1 = a.add(span.scale((i + 1) / (double) pieces)).subtract(cam);
            if (p0.length() > view && p1.length() > view) continue;
            Vec3 side = p1.subtract(p0).cross(p0.add(p1).scale(0.5)).normalize().scale(0.12 + p0.length() * 0.002);
            vertex(vc, m, p0.subtract(side), 1F, 0.7F, 0.25F, alpha);
            vertex(vc, m, p1.subtract(side), 1F, 0.7F, 0.25F, alpha);
            vertex(vc, m, p1.add(side), 1F, 0.7F, 0.25F, alpha);
            vertex(vc, m, p0.add(side), 1F, 0.7F, 0.25F, alpha);
        }
    }

    /** A round glow: bright at the middle, nothing at the rim. */
    private static void glow(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 right, Vec3 up, float s, float r, float g, float b, float a) {
        int n = 8;
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 0.5) / n, a2 = Math.PI * 2 * (i + 1) / n;
            vertex(vc, m, c, r, g, b, a);
            vertex(vc, m, c.add(right.scale(Math.cos(a0) * s)).add(up.scale(Math.sin(a0) * s)), r, g, b, 0F);
            vertex(vc, m, c.add(right.scale(Math.cos(a1) * s)).add(up.scale(Math.sin(a1) * s)), r, g, b, 0F);
            vertex(vc, m, c.add(right.scale(Math.cos(a2) * s)).add(up.scale(Math.sin(a2) * s)), r, g, b, 0F);
        }
    }

    /** A long thin diamond along {@code along}: one arm pair of the flare. */
    private static void lozenge(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 along, Vec3 across, float len, float thick, float r, float g, float b, float a) {
        for (int side = -1; side <= 1; side += 2) {
            vertex(vc, m, c.subtract(across.scale(thick)), r, g, b, a);
            vertex(vc, m, c.add(along.scale(len * side)), r, g, b, 0F);
            vertex(vc, m, c.add(along.scale(len * side)), r, g, b, 0F);
            vertex(vc, m, c.add(across.scale(thick)), r, g, b, a);
        }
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

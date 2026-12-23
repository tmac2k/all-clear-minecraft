package com.tmac2k.allclear.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tmac2k.allclear.sky.Canopy;
import com.tmac2k.allclear.worldgen.design.CanopyStation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * CANOPY from the ground: a ring of light in the night sky, long before its chunks are in view (Line of Sight,
 * slice E). Each point of the ring is drawn toward where it really is, pulled in to just inside the view distance,
 * so it keeps its true shape and the terrain still hides it. Up close the real hull's own lights take over.
 *
 * <p>Its colour is the state of the world: see {@link Canopy#skyMode}. Also here, because it is the same news from
 * the same place: sound thins when the player is out in thin air.
 */
public final class CanopySky {
    private CanopySky() {}

    static final int SEGMENTS = 96;
    static final double HANDOVER_NEAR = 170, HANDOVER_FAR = 290;
    /** How much of the sound is left in thin air, and in the breached core. */
    static final float[] GAIN = {1F, 0.5F, 0.22F};
    private static float gain = 1F;

    public static void register(IEventBus bus) {
        bus.addListener(CanopySky::render);
        bus.addListener(CanopySky::tick);
        bus.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> {
            Canopy.clientOrigin = null;
            Canopy.clientMode = 0;
            Canopy.clientAir = 0;
            restore();
        });
    }

    /** What a point of the ring shows: {r, g, b, brightness}, or null for dark. */
    static float[] colour(int mode, double degrees, float time) {
        boolean sector = degrees < 22.5 || degrees >= 337.5;
        switch (mode) {
            case 1: case 3: case 7: {
                if (mode == 3 && sector) return new float[]{1F, 0.62F, 0.15F, 1F};
                // The carrier: a slow brightening that runs round the ring.
                float sweep = 0.72F + 0.28F * (float) Math.sin(Math.toRadians(degrees) * 4 - time * 0.06F);
                return new float[]{0.25F, 0.95F, 1F, sweep};
            }
            case 2: return sector ? new float[]{1F, 0.62F, 0.15F, 1F} : null;
            case 5: return new float[]{1F, 0.62F, 0.15F, 0.9F};
            case 6: return new float[]{0.25F, 0.95F, 1F, 1F};
            default: return null;
        }
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        BlockPos o = Canopy.clientOrigin;
        int mode = Canopy.clientMode;
        Minecraft mc = Minecraft.getInstance();
        if (o == null || mode == 0 || mode == 4 || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        Vec3 cam = e.getCamera().getPosition();
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float time = mc.level.getGameTime() + partial;
        // Bright at night, a pale line by day.
        float night = 1F - (mc.level.getSkyDarken(partial) - 0.2F) / 0.8F;
        float sky = 0.3F + 0.7F * Math.max(0F, Math.min(1F, night));
        double reach = mc.options.getEffectiveRenderDistance() * 16 * 0.9;
        Matrix4f m = e.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(PerimeterBeamType.BEAM);
        ring(vc, m, cam, o.getX() + 0.5, o.getY() + 7.5, o.getZ() + 0.5, reach, mode, time, sky);
        if (mode == 7) ring(vc, m, cam, o.getX() + 0.5, mc.level.getSeaLevel() + 1.5, o.getZ() + 0.5, reach, -1, time, sky);
        buffers.endBatch(PerimeterBeamType.BEAM);
    }

    /** One ring of light at a height: {@code mode} -1 is the green one on the water after the cure. */
    private static void ring(VertexConsumer vc, Matrix4f m, Vec3 cam, double cx, double cy, double cz, double reach, int mode, float time, float sky) {
        Vec3[] at = new Vec3[SEGMENTS];
        float[] fade = new float[SEGMENTS];
        float[][] col = new float[SEGMENTS][];
        for (int i = 0; i < SEGMENTS; i++) {
            double deg = i * 360.0 / SEGMENTS, a = Math.toRadians(deg);
            Vec3 to = new Vec3(cx + Math.cos(a) * CanopyStation.R - cam.x, cy - cam.y, cz + Math.sin(a) * CanopyStation.R - cam.z);
            double dist = to.length();
            fade[i] = (float) Math.max(0, Math.min(1, (dist - HANDOVER_NEAR) / (HANDOVER_FAR - HANDOVER_NEAR)));
            at[i] = dist > reach ? to.scale(reach / dist) : to;
            col[i] = mode < 0 ? new float[]{0.3F, 1F, 0.45F, 0.8F} : colour(mode, deg, time);
            // The eight pylons stand out of the line as brighter points.
            if (col[i] != null && mode > 0 && Math.floorMod(i - 6, 12) == 0 && col[i][1] > 0.9F) col[i][3] = Math.min(1.6F, col[i][3] * 1.7F);
        }
        for (int i = 0; i < SEGMENTS; i++) {
            int j = (i + 1) % SEGMENTS;
            if (col[i] == null || col[j] == null || fade[i] <= 0 && fade[j] <= 0) continue;
            Vec3 a = at[i], b = at[j], mid = a.add(b).scale(0.5);
            Vec3 side = b.subtract(a).cross(mid);
            if (side.lengthSqr() < 1e-9) continue;
            // Never thinner than a hair of the view, so it reads from a thousand blocks off.
            double width = Math.max(mid.length() * 0.0022, 0.8 * mid.length() / Math.max(1, mid.length()));
            side = side.normalize();
            strip(vc, m, a, b, side.scale(width * 4.5), col[i], col[j], 0.16F * sky * fade[i], 0.16F * sky * fade[j]);
            strip(vc, m, a, b, side.scale(width * 2), col[i], col[j], 0.4F * sky * fade[i], 0.4F * sky * fade[j]);
            strip(vc, m, a, b, side.scale(width), new float[]{0.5F + col[i][0] * 0.5F, 0.5F + col[i][1] * 0.5F, 0.5F + col[i][2] * 0.5F, col[i][3]},
                    new float[]{0.5F + col[j][0] * 0.5F, 0.5F + col[j][1] * 0.5F, 0.5F + col[j][2] * 0.5F, col[j][3]}, 0.9F * sky * fade[i], 0.9F * sky * fade[j]);
        }
    }

    private static void strip(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 w, float[] ca, float[] cb, float alphaA, float alphaB) {
        float aa = Math.min(1F, alphaA * ca[3]), ab = Math.min(1F, alphaB * cb[3]);
        vertex(vc, m, a.subtract(w), ca, aa);
        vertex(vc, m, b.subtract(w), cb, ab);
        vertex(vc, m, b.add(w), cb, ab);
        vertex(vc, m, a.add(w), ca, aa);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Vec3 p, float[] c, float a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(c[0], c[1], c[2], a);
    }

    /** Sound thins with the air: the whole mix eases down, and back when a hull is round you again. */
    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (gain != 1F) restore();
            return;
        }
        float want = GAIN[Math.max(0, Math.min(2, Canopy.clientAir))];
        if (Math.abs(want - gain) < 0.005F) {
            if (gain == want) return;
            gain = want;
        } else gain += (want - gain) * 0.12F;
        mc.getSoundManager().updateSourceVolume(SoundSource.MASTER, mc.options.getSoundSourceVolume(SoundSource.MASTER) * gain);
    }

    private static void restore() {
        gain = 1F;
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().updateSourceVolume(SoundSource.MASTER, mc.options.getSoundSourceVolume(SoundSource.MASTER));
    }
}

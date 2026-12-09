package com.tmac2k.allclear.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tmac2k.allclear.network.StoryNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * STEWARD's perimeter lasers (docs/facility-defenses.md) as solid beams, not particle dots: a white-hot core in
 * layered cyan shells, drawn additively so it glows.
 * <ul>
 *   <li>0: the targeting thread of a tell, dashes running down it toward the target, brightening as the shot nears;</li>
 *   <li>1: the shot, swelling in, flickering, thinning out;</li>
 *   <li>2: a relay's sky beam, to find it from the perimeter;</li>
 *   <li>3: a lit spire's fainter sky beam, so lit and dark read from afar.</li>
 * </ul>
 * Beams to an entity follow it. A shot at the local player in first person stops short of the camera instead of
 * filling the screen. Sky beams widen with distance so they stay visible.
 */
public final class PerimeterBeamRenderer {
    private PerimeterBeamRenderer() {}

    private static final class Live {
        StoryNetwork.Beam b;
        int age;
        Live(StoryNetwork.Beam b) { this.b = b; }
    }

    private static final List<Live> BEAMS = new ArrayList<>();
    private static final int SIDES = 8;

    public static void register(IEventBus bus) {
        StoryNetwork.setClientBeamHandler(b -> Minecraft.getInstance().execute(() -> accept(b)));
        bus.addListener(PerimeterBeamRenderer::tick);
        bus.addListener(PerimeterBeamRenderer::render);
    }

    private static void accept(StoryNetwork.Beam b) {
        if (b.kind() <= 1) {
            // A new thread or the shot itself replaces the thread on the same target.
            BEAMS.removeIf(l -> l.b.kind() == 0 && l.b.target() == b.target() && b.target() >= 0);
            // A shot straight up from a relay is its feed burning out: its sky beam goes with it.
            if (b.target() < 0) BEAMS.removeIf(l -> l.b.kind() == 2 && l.b.fx() == b.fx() && l.b.fz() == b.fz());
        } else {
            // Sky beams are resent every two seconds: keep one per spot, its age carried on so the pulse doesn't jump.
            for (Live l : BEAMS)
                if (l.b.kind() == b.kind() && l.b.fx() == b.fx() && l.b.fz() == b.fz()) { l.b = b; l.age = 0; return; }
        }
        if (BEAMS.size() < 96) BEAMS.add(new Live(b));
    }

    private static void tick(ClientTickEvent.Post e) {
        if (Minecraft.getInstance().level == null) { BEAMS.clear(); return; }
        if (Minecraft.getInstance().isPaused()) return;
        for (Iterator<Live> it = BEAMS.iterator(); it.hasNext(); ) {
            Live l = it.next();
            if (++l.age >= l.b.ticks()) it.remove();
        }
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || BEAMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = e.getCamera().getPosition();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        Entity self = mc.getCameraEntity();
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = PerimeterBeamType.BEAM;
        VertexConsumer vc = buffers.getBuffer(type);
        float time = mc.level.getGameTime() + partial;
        for (Live l : BEAMS) {
            StoryNetwork.Beam b = l.b;
            Vec3 from = new Vec3(b.fx(), b.fy(), b.fz());
            Vec3 to = new Vec3(b.tx(), b.ty(), b.tz());
            Entity t = b.target() >= 0 ? mc.level.getEntity(b.target()) : null;
            if (t != null) to = t.getPosition(partial).add(0, t.getBbHeight() * 0.55, 0);
            // At your own camera: stop a couple of blocks short, so it comes at you rather than filling the view.
            if (t != null && t == self && firstPerson) {
                Vec3 d = to.subtract(from);
                double len = d.length();
                if (len > 3) to = from.add(d.scale((len - 2.2) / len));
            }
            float f = Math.min(1F, (l.age + partial) / Math.max(1, b.ticks()));
            switch (b.kind()) {
                case 1 -> {
                    // Swell in over the first 15%, hold, then thin out; a fast flicker on top.
                    float swell = f < 0.15F ? f / 0.15F : 1F - (float) Math.pow((f - 0.15F) / 0.85F, 2);
                    float w = swell * (StorySettings.reduceFlashes() ? 0.92F : 0.85F + 0.15F * (float) Math.sin(time * 2.7F));   // E S9: steady when flashes are reduced
                    prism(vc, m, from, to, 0.13F * w, 1F, 1F, 1F, StorySettings.reduceFlashes() ? 0.5F : 1F);
                    prism(vc, m, from, to, 0.32F * w, 0.35F, 0.95F, 1F, 0.75F);
                    prism(vc, m, from, to, 0.65F * w, 0.2F, 0.75F, 1F, 0.35F);
                    prism(vc, m, from, to, 1.1F * w, 0.15F, 0.55F, 1F, 0.15F);
                    prism(vc, m, from, from.add(to.subtract(from).normalize().scale(1.2)), 0.9F * w, 0.6F, 1F, 1F, 0.4F);
                }
                case 0 -> {
                    // Dashes running down the line toward the target: it reads as aiming, not firing.
                    float a = 0.35F + 0.6F * f;
                    Vec3 d = to.subtract(from);
                    double len = d.length();
                    if (len < 0.5) break;
                    Vec3 dn = d.scale(1 / len);
                    double dash = 1.6, gap = 1.0, period = dash + gap, off = (time * 0.6) % period;
                    for (double s = off - period; s < len; s += period) {
                        double s0 = Math.max(0, s), s1 = Math.min(len, s + dash);
                        if (s1 <= s0) continue;
                        Vec3 p0 = from.add(dn.scale(s0)), p1 = from.add(dn.scale(s1));
                        prism(vc, m, p0, p1, 0.035F, 1F, 0.95F, 0.9F, a);
                        prism(vc, m, p0, p1, 0.11F, 1F, 0.35F, 0.3F, a * 0.45F);
                    }
                }
                case 2, 3 -> {
                    boolean relay = b.kind() == 2;
                    // Wider far off, so a sky beam stays a few pixels across at the edge of view.
                    double dist = Math.sqrt(Math.pow(from.x - cam.x, 2) + Math.pow(from.z - cam.z, 2));
                    float grow = (float) Math.max(1, dist / (relay ? 48 : 64));
                    float pulse = 0.8F + 0.2F * (float) Math.sin(time * 0.15F + (float) from.x);
                    float fade = Math.max(0F, Math.min(1F, (b.ticks() - l.age - partial) / 10F));   // fades if not resent
                    if (relay) {
                        prism(vc, m, from, to, 0.16F * grow, 0.85F, 1F, 1F, 0.85F * pulse * fade);
                        prism(vc, m, from, to, 0.45F * grow, 0.3F, 0.85F, 1F, 0.3F * pulse * fade);
                        prism(vc, m, from, to, 0.9F * grow, 0.2F, 0.6F, 1F, 0.1F * pulse * fade);
                    } else {
                        prism(vc, m, from, to, 0.07F * grow, 0.7F, 1F, 1F, 0.45F * pulse * fade);
                        prism(vc, m, from, to, 0.22F * grow, 0.3F, 0.85F, 1F, 0.14F * pulse * fade);
                    }
                }
                default -> {}
            }
        }
        ps.popPose();
        buffers.endBatch(type);
    }

    /** An eight-sided tube of radius r from a to b. */
    private static void prism(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, float r, float red, float green, float blue, float alpha) {
        if (r <= 0.001F || alpha <= 0.002F) return;
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1e-6) return;
        Vec3 dn = d.normalize();
        Vec3 ref = Math.abs(dn.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = dn.cross(ref).normalize(), v = dn.cross(u).normalize();
        for (int i = 0; i < SIDES; i++) {
            double a0 = Math.PI * 2 * i / SIDES, a1 = Math.PI * 2 * (i + 1) / SIDES;
            Vec3 o0 = u.scale(Math.cos(a0) * r).add(v.scale(Math.sin(a0) * r));
            Vec3 o1 = u.scale(Math.cos(a1) * r).add(v.scale(Math.sin(a1) * r));
            quad(vc, m, a.add(o0), a.add(o1), b.add(o1), b.add(o0), red, green, blue, Math.min(1F, alpha));
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float r, float g, float b, float a) {
        vc.addVertex(m, (float) p0.x, (float) p0.y, (float) p0.z).setColor(r, g, b, a);
        vc.addVertex(m, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, a);
        vc.addVertex(m, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a);
        vc.addVertex(m, (float) p3.x, (float) p3.y, (float) p3.z).setColor(r, g, b, a);
    }
}

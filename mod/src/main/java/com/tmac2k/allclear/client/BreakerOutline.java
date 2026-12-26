package com.tmac2k.allclear.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tmac2k.allclear.block.RelayBreakerBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * An orange frame round every open relay breaker near the player, so the block to click can't be mistaken for the
 * lanterns beside it. Drawn as solid bars rather than with the glowing effect, which shader packs often leave out.
 */
public final class BreakerOutline {
    private BreakerOutline() {}

    /** How far round the player to look, across and up, and how often (ticks). */
    private static final int REACH = 12, RISE = 8, EVERY = 10;
    /** The bars' half thickness, and how far they stand off the block. */
    private static final float BAR = 0.035F, OFF = 0.02F;

    private static List<BlockPos> open = List.of();
    private static int wait;

    public static void register(IEventBus bus) {
        bus.addListener(BreakerOutline::tick);
        bus.addListener(BreakerOutline::render);
    }

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { open = List.of(); wait = 0; return; }
        if (--wait > 0) return;
        wait = EVERY;
        List<BlockPos> found = new ArrayList<>();
        BlockPos at = mc.player.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-REACH, -RISE, -REACH), at.offset(REACH, RISE, REACH)))
            if (open(mc.level.getBlockState(p))) found.add(p.immutable());
        open = found;
    }

    private static boolean open(BlockState s) {
        return s.is(ModBlocks.RELAY_BREAKER.get()) && s.getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.OPEN;
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || open.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) return;
        Vec3 cam = e.getCamera().getPosition();
        // A slow pulse, or a steady line when flashes are reduced.
        float time = mc.level.getGameTime() % 24000L + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float alpha = StorySettings.reduceFlashes() ? 1F : 0.85F + 0.15F * (float) Math.sin(time * 0.15F);
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.debugQuads();
        VertexConsumer vc = buffers.getBuffer(type);
        for (BlockPos p : open) {
            if (!open(mc.level.getBlockState(p))) continue;   // tripped since the last look
            ps.pushPose();
            ps.translate(p.getX() - cam.x, p.getY() - cam.y, p.getZ() - cam.z);
            frame(vc, ps.last().pose(), alpha);
            ps.popPose();
        }
        buffers.endBatch(type);
    }

    /** The twelve edges of a block, as bars. */
    private static void frame(VertexConsumer vc, Matrix4f m, float alpha) {
        float lo = -OFF, hi = 1 + OFF;
        for (float a : new float[]{lo, hi})
            for (float b : new float[]{lo, hi}) {
                bar(vc, m, lo - BAR, a - BAR, b - BAR, hi + BAR, a + BAR, b + BAR, alpha);
                bar(vc, m, a - BAR, lo - BAR, b - BAR, a + BAR, hi + BAR, b + BAR, alpha);
                bar(vc, m, a - BAR, b - BAR, lo - BAR, a + BAR, b + BAR, hi + BAR, alpha);
            }
    }

    private static void bar(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float a) {
        quad(vc, m, a, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(vc, m, a, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(vc, m, a, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        quad(vc, m, a, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(vc, m, a, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(vc, m, a, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }

    /** One face, in a strong orange that holds up against the lanterns' white. */
    private static void quad(VertexConsumer vc, Matrix4f m, float a, float... c) {
        for (int i = 0; i < 12; i += 3) vc.addVertex(m, c[i], c[i + 1], c[i + 2]).setColor(1F, 0.45F, 0.05F, a);
    }
}

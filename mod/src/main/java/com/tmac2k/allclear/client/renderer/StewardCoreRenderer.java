package com.tmac2k.allclear.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tmac2k.allclear.entity.StewardCoreEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Directive Monolith drawn from quads (docs/steward-boss.md, "The body"): a chamfered black tower 7 x 7 x 18 on
 * the pedestal, a 9 x 9 crown, the cyan spine down its front, the hex aperture (the eye) that narrows as it charges,
 * armour shutters over the core that part in the window, and four relay lights. Its front is +z in model space;
 * the entity's yaw turns it. Unrestricted, it stands two blocks higher with the armour gone. Dead, everything is dark.
 * Textures come from the block atlas, tiled one block per unit.
 */
public class StewardCoreRenderer extends EntityRenderer<StewardCoreEntity> {
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath("allclear", "block/black_glossy_panel");
    private static final ResourceLocation HEX = ResourceLocation.fromNamespaceAndPath("allclear", "block/steward_hex_panel");
    private static final ResourceLocation PLAIN = ResourceLocation.withDefaultNamespace("block/white_concrete");
    private static final ResourceLocation TRIMTEX = ResourceLocation.withDefaultNamespace("block/polished_blackstone");

    /** Per-entity smoothed armour and lift (the synched values jump; the body shouldn't). */
    private final java.util.Map<Integer, float[]> smooth = new java.util.HashMap<>();

    public StewardCoreRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0F;
    }

    @Override
    public ResourceLocation getTextureLocation(StewardCoreEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public boolean shouldRender(StewardCoreEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
        return e.shouldRenderAtSqrDistance(e.distanceToSqr(x, y, z)) && f.isVisible(e.getBoundingBox().inflate(2, 4, 2));
    }

    private static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(id);
    }

    @Override
    public void render(StewardCoreEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        int look = e.look();
        float[] s = smooth.computeIfAbsent(e.getId(), k -> new float[] {e.armour(), 0, e.charge(), 0});
        float wantLift = look == StewardCoreEntity.UNRESTRICTED ? 2F : 0F;
        s[0] = Mth.lerp(0.15F, s[0], look == StewardCoreEntity.UNRESTRICTED ? 1F : e.armour());
        s[1] = Mth.lerp(0.05F, s[1], wantLift);
        s[2] = Mth.lerp(0.3F, s[2], e.charge());
        // Heat rises slowly with the windup and drops at once on the slam.
        s[3] = e.heat() > s[3] ? Mth.lerp(0.3F, s[3], e.heat()) : Mth.lerp(0.6F, s[3], e.heat());
        float armour = s[0], heat = s[3], lift = s[1] + 0.6F * heat, charge = s[2];
        boolean dead = look == StewardCoreEntity.DEAD;
        boolean dormant = look == StewardCoreEntity.DORMANT;
        boolean open = look == StewardCoreEntity.OPEN, unrestricted = look == StewardCoreEntity.UNRESTRICTED;
        float time = (e.tickCount + partial) * 0.05F;
        float pulse = dead ? 0F : 0.75F + 0.25F * Mth.sin(time * (unrestricted ? 3F : open ? 3.6F : 1.2F));
        // The state's colour, for the spine and the crown band: cyan shielded, white open, a white strobe unrestricted.
        float strobe = !unrestricted ? 1F : com.tmac2k.allclear.client.StorySettings.reduceFlashes()
                ? 0.8F + 0.2F * Mth.sin(time * 0.157F) : (Mth.sin(time * 9F) > 0 ? 1F : 0.45F);   // E S9: a slow breathe instead of the strobe
        float[] tone = open || unrestricted ? new float[] {strobe, strobe, strobe} : new float[] {0.3F, 0.85F, 1F};

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, e.yRotO, e.getYRot())));
        pose.translate(0, lift, 0);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        TextureAtlasSprite panel = sprite(PANEL), hex = sprite(HEX), plain = sprite(PLAIN), trim = sprite(TRIMTEX);
        int body = light, glow = dead ? light : LightTexture.FULL_BRIGHT;

        // The tower: an octagon (7 wide, chamfered 1) from 0 to 18.
        float h = 18F, a = 3.5F, b = 2.5F;
        float[][] oct = {{-b, a}, {b, a}, {a, b}, {a, -b}, {b, -a}, {-b, -a}, {-a, -b}, {-a, b}};
        for (int i = 0; i < 8; i++) {
            float[] p0 = oct[i], p1 = oct[(i + 1) % 8];
            wall(vc, pose, panel, p1[0], p1[1], p0[0], p0[1], 0, h, body, 0.55F, 0.6F, 0.65F);
        }
        cap(vc, pose, panel, oct, h, body, true);
        // Recessed heat-sink bands on the sides: darker trim strips with a glowing slot that goes white-hot with heat.
        for (int i = 0; i < 4; i++) {
            float y0 = 2.5F + i * 3.6F;
            panelX(vc, pose, trim, a + 0.01F, -1.8F, 1.8F, y0, y0 + 1.6F, body, true);
            panelX(vc, pose, trim, -a - 0.01F, -1.8F, 1.8F, y0, y0 + 1.6F, body, false);
            if (!dead) {
                float hr = Mth.lerp(heat, 0.08F, 1F), hg = Mth.lerp(heat, 0.25F, 1F), hb = Mth.lerp(heat, 0.32F, 1F);
                sideStrip(vc, pose, plain, a + 0.02F, -1.6F, 1.6F, y0 + 0.65F, y0 + 0.95F, glow, hr, hg, hb, true);
                sideStrip(vc, pose, plain, -a - 0.02F, -1.6F, 1.6F, y0 + 0.65F, y0 + 0.95F, glow, hr, hg, hb, false);
            }
        }
        // Status LEDs: a dim, flickering grid on the bands and the chamfers, so the body reads as a machine, not a slab.
        if (!dead && !dormant) {
            for (int i = 0; i < 4; i++)
                for (int k = 0; k < 6; k++) {
                    float y = 2.5F + i * 3.6F + 1.3F, z = -1.5F + k * 0.6F;
                    float v = led(i * 7 + k, time);
                    sideStrip(vc, pose, plain, a + 0.03F, z - 0.16F, z + 0.16F, y - 0.16F, y + 0.16F, glow, 0.25F * v, 0.8F * v, v, true);
                    sideStrip(vc, pose, plain, -a - 0.03F, z - 0.16F, z + 0.16F, y - 0.16F, y + 0.16F, glow, 0.25F * v, 0.8F * v, v, false);
                }
            for (int c = 0; c < 4; c++) {
                float[] p0 = oct[c * 2 + 1], p1 = oct[(c * 2 + 2) % 8];
                float mx = (p0[0] + p1[0]) / 2, mz = (p0[1] + p1[1]) / 2;
                float dx = (p1[0] - p0[0]) * 0.1F, dz = (p1[1] - p0[1]) * 0.1F, nx = mx * 0.006F, nz = mz * 0.006F;
                // A thin cyan edge line up each chamfer, and a column of LEDs beside it.
                wall(vc, pose, plain, mx - dx * 3F + dx * 0.5F + nx, mz - dz * 3F + dz * 0.5F + nz, mx - dx * 3F - dx * 0.5F + nx, mz - dz * 3F - dz * 0.5F + nz, 0.5F, h - 0.5F, glow,
                        0.15F, 0.5F, 0.6F);
                for (int k = 0; k < 12; k++) {
                    float y = 1.2F + k * 1.35F, v = led(40 + c * 13 + k, time);
                    float ox = dx * 1.5F, oz = dz * 1.5F;
                    wall(vc, pose, plain, mx + ox + dx + nx * 1.5F, mz + oz + dz + nz * 1.5F, mx + ox - dx + nx * 1.5F, mz + oz - dz + nz * 1.5F,
                            y, y + 0.3F, glow, 0.25F * v, 0.8F * v, v);
                }
            }
        }
        // Crown: 9 x 9 x 2 with a glowing band in the state's colour.
        box(vc, pose, panel, -4.5F, h, -4.5F, 4.5F, h + 2F, 4.5F, body, 0.5F, 0.55F, 0.6F);
        float band = dead ? 0.15F : 0.9F * pulse;
        bandRing(vc, pose, hex, 4.52F, h + 0.7F, h + 1.3F, glow, tone[0] * band + 0.05F, tone[1] * band + 0.05F, tone[2] * band + 0.05F);

        // Heat on the front too, either side of the spine: the side bands are edge-on to anyone the tower faces.
        if (!dead && heat > 0.02F)
            for (float sx : new float[] {-2.2F, 1.6F})
                front(vc, pose, plain, sx, sx + 0.6F, 6F, 9F, a + 0.03F, glow, Mth.lerp(heat, 0.1F, 1F), Mth.lerp(heat, 0.3F, 1F), Mth.lerp(heat, 0.35F, 1F));
        // Spine: the line down the front. While the core is open it fills downward into it.
        float sp = dead ? 0.1F : pulse;
        float top = 11.5F, fill = open ? Mth.clamp(armour, 0F, 1F) : 1F;
        front(vc, pose, plain, -0.5F, 0.5F, 4.5F, top, a + 0.03F, glow, 0.3F * sp, 0.85F * sp, sp);
        if (open || unrestricted)
            front(vc, pose, plain, -0.5F, 0.5F, top - (top - 4.5F) * fill, top, a + 0.035F, glow, tone[0] * sp, tone[1] * sp, tone[2] * sp);
        front(vc, pose, plain, -0.5F, 0.5F, 15.6F, 17.2F, a + 0.03F, glow, tone[0] * sp, tone[1] * sp, tone[2] * sp);
        // Aperture: a hex eye at 12 to 15 that narrows when it charges. A lit cyan rim, a cyan-white eye.
        float r = 1.5F * (1F - 0.6F * charge);
        float eyeLight = dead ? 0.05F : dormant ? 0.45F : 0.9F + 0.1F * charge;
        float rim = dead ? 0.05F : 0.55F * pulse;
        hexagon(vc, pose, plain, 0, 13.5F, a + 0.05F, 1.75F, glow, 0.2F * rim, 0.8F * rim, rim);
        hexagon(vc, pose, plain, 0, 13.5F, a + 0.06F, 1.45F, glow, 0.02F, 0.05F, 0.07F);
        hexagon(vc, pose, plain, 0, 13.5F, a + 0.07F, r, glow, 0.75F * eyeLight, eyeLight, eyeLight);

        // The core, behind the shutters: bright white with a cyan rim, 3 x 4 at 1 to 5.
        float core = dead ? 0.05F : look == StewardCoreEntity.CONTAINED ? 0.5F : 1F;
        front(vc, pose, plain, -1.7F, 1.7F, 0.8F, 5.2F, a + 0.02F, glow, 0.2F * core, 0.8F * core, core);
        float beat = dead ? 1F : 0.8F + 0.2F * Mth.sin(time * 6F) * armour;
        front(vc, pose, hex, -1.4F, 1.4F, 1.1F, 4.9F, a + 0.04F, glow, core * beat, core * beat, core * beat);
        front(vc, pose, plain, -0.6F, 0.6F, 2.3F, 3.7F, a + 0.06F, glow, core * beat, core * beat, core);
        // Open: a solid white-hot face over the hex cells (their dark centres made the core read as shut, art review r2).
        if (open || unrestricted) front(vc, pose, plain, -1.4F, 1.4F, 1.1F, 4.9F, a + 0.05F, glow, 0.85F * beat + 0.15F, beat, beat);
        // Armour shutters: two plates that slide apart (gone when unrestricted).
        if (look != StewardCoreEntity.UNRESTRICTED || armour < 0.99F) {
            float slide = armour * 2.2F;
            box(vc, pose, trim, -1.9F - slide, 0.6F, a + 0.05F, -0.02F - slide, 5.4F, a + 0.6F, body, 0.7F, 0.72F, 0.75F);
            box(vc, pose, trim, 0.02F + slide, 0.6F, a + 0.05F, 1.9F + slide, 5.4F, a + 0.6F, body, 0.7F, 0.72F, 0.75F);
            // Lit seams on the shutters' inner edges, so you can see them part.
            if (!dead) {
                float seam = 0.5F + 0.5F * armour;
                front(vc, pose, plain, -0.2F - slide, -0.02F - slide, 0.7F, 5.3F, a + 0.61F, glow, 0.3F * seam, 0.9F * seam, seam);
                front(vc, pose, plain, 0.02F + slide, 0.2F + slide, 0.7F, 5.3F, a + 0.61F, glow, 0.3F * seam, 0.9F * seam, seam);
            }
        }
        // Four relay lights on the front corners: lit cyan, or dark once their relay is off.
        int mask = e.relays();
        float[][] spots = {{-2.6F, 9.5F}, {2.6F, 9.5F}, {-2.6F, 11F}, {2.6F, 11F}};
        for (int i = 0; i < 4; i++) {
            boolean on = !dead && (mask & (1 << i)) != 0;
            float v = on ? pulse : 0.08F;
            front(vc, pose, plain, spots[i][0] - 0.35F, spots[i][0] + 0.35F, spots[i][1] - 0.35F, spots[i][1] + 0.35F, a + 0.03F,
                    on ? glow : body, 0.4F * v, 0.9F * v, v);
        }
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    // ------------------------------------------------------------------ quads

    private static void vertex(VertexConsumer vc, PoseStack pose, float x, float y, float z, float u, float v, int light,
            float r, float g, float b, float nx, float ny, float nz) {
        vc.addVertex(pose.last(), x, y, z).setColor(r, g, b, 1F).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(), nx, ny, nz);
    }

    /**
     * A quad tiled one sprite per block. Corners a, b, c, d go counter-clockwise seen from the front; the quad is cut into
     * unit tiles along (a to b) and (a to d).
     */
    private static void tiled(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float[] a, float[] b, float[] d,
            int light, float r, float g, float bl, float nx, float ny, float nz) {
        float lenU = dist(a, b), lenV = dist(a, d);
        int nu = Math.max(1, (int) Math.ceil(lenU - 0.01F)), nv = Math.max(1, (int) Math.ceil(lenV - 0.01F));
        for (int i = 0; i < nu; i++)
            for (int j = 0; j < nv; j++) {
                float u0 = i / (float) nu, u1 = (i + 1) / (float) nu, v0 = j / (float) nv, v1 = (j + 1) / (float) nv;
                float su = Math.min(1F, lenU / nu), sv = Math.min(1F, lenV / nv);
                float tu0 = s.getU0(), tu1 = s.getU0() + (s.getU1() - s.getU0()) * su;
                float tv0 = s.getV1(), tv1 = s.getV1() - (s.getV1() - s.getV0()) * sv;
                float[] p00 = at(a, b, d, u0, v0), p10 = at(a, b, d, u1, v0), p11 = at(a, b, d, u1, v1), p01 = at(a, b, d, u0, v1);
                vertex(vc, pose, p00[0], p00[1], p00[2], tu0, tv0, light, r, g, bl, nx, ny, nz);
                vertex(vc, pose, p10[0], p10[1], p10[2], tu1, tv0, light, r, g, bl, nx, ny, nz);
                vertex(vc, pose, p11[0], p11[1], p11[2], tu1, tv1, light, r, g, bl, nx, ny, nz);
                vertex(vc, pose, p01[0], p01[1], p01[2], tu0, tv1, light, r, g, bl, nx, ny, nz);
            }
    }

    private static float dist(float[] p, float[] q) {
        float dx = p[0] - q[0], dy = p[1] - q[1], dz = p[2] - q[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float[] at(float[] a, float[] b, float[] d, float u, float v) {
        return new float[] {a[0] + (b[0] - a[0]) * u + (d[0] - a[0]) * v, a[1] + (b[1] - a[1]) * u + (d[1] - a[1]) * v,
                a[2] + (b[2] - a[2]) * u + (d[2] - a[2]) * v};
    }

    /** A vertical wall from (x0, z0) to (x1, z1), outward normal to the right of that direction... facing out of the tower. */
    private static void wall(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float x0, float z0, float x1, float z1,
            float y0, float y1, int light, float r, float g, float b) {
        float dx = x1 - x0, dz = z1 - z0, len = (float) Math.sqrt(dx * dx + dz * dz);
        float nx = dz / len, nz = -dx / len;
        tiled(vc, pose, s, new float[] {x1, y0, z1}, new float[] {x0, y0, z0}, new float[] {x1, y1, z1}, light, r, g, b, nx, 0, nz);
    }

    private static void cap(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float[][] oct, float y, int light, boolean top) {
        // A fan of quads from the centre (each a degenerate quad: centre, two rim points, centre).
        for (int i = 0; i < 8; i++) {
            float[] p0 = oct[i], p1 = oct[(i + 1) % 8];
            float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
            vertex(vc, pose, 0, y, 0, (u0 + u1) / 2, (v0 + v1) / 2, light, 0.5F, 0.55F, 0.6F, 0, 1, 0);
            vertex(vc, pose, p0[0], y, p0[1], u0, v0, light, 0.5F, 0.55F, 0.6F, 0, 1, 0);
            vertex(vc, pose, p1[0], y, p1[1], u1, v0, light, 0.5F, 0.55F, 0.6F, 0, 1, 0);
            vertex(vc, pose, 0, y, 0, (u0 + u1) / 2, (v0 + v1) / 2, light, 0.5F, 0.55F, 0.6F, 0, 1, 0);
        }
    }

    /** An axis-aligned box, all six faces facing out. */
    private static void box(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float x0, float y0, float z0, float x1, float y1, float z1,
            int light, float r, float g, float b) {
        tiled(vc, pose, s, new float[] {x0, y0, z1}, new float[] {x1, y0, z1}, new float[] {x0, y1, z1}, light, r, g, b, 0, 0, 1);   // front +z
        tiled(vc, pose, s, new float[] {x1, y0, z0}, new float[] {x0, y0, z0}, new float[] {x1, y1, z0}, light, r, g, b, 0, 0, -1);  // back
        tiled(vc, pose, s, new float[] {x1, y0, z1}, new float[] {x1, y0, z0}, new float[] {x1, y1, z1}, light, r, g, b, 1, 0, 0);   // +x
        tiled(vc, pose, s, new float[] {x0, y0, z0}, new float[] {x0, y0, z1}, new float[] {x0, y1, z0}, light, r, g, b, -1, 0, 0);  // -x
        tiled(vc, pose, s, new float[] {x0, y1, z1}, new float[] {x1, y1, z1}, new float[] {x0, y1, z0}, light, r, g, b, 0, 1, 0);   // top
        tiled(vc, pose, s, new float[] {x0, y0, z0}, new float[] {x1, y0, z0}, new float[] {x0, y0, z1}, light, r, g, b, 0, -1, 0);  // bottom
    }

    /** A flat panel on the +z face at depth z. */
    private static void front(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float x0, float x1, float y0, float y1, float z,
            int light, float r, float g, float b) {
        tiled(vc, pose, s, new float[] {x0, y0, z}, new float[] {x1, y0, z}, new float[] {x0, y1, z}, light, r, g, b, 0, 0, 1);
    }

    /** A flat panel on a side face (x fixed), facing +x or -x. */
    private static void panelX(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float x, float z0, float z1, float y0, float y1,
            int light, boolean plus) {
        if (plus) tiled(vc, pose, s, new float[] {x, y0, z1}, new float[] {x, y0, z0}, new float[] {x, y1, z1}, light, 0.35F, 0.38F, 0.4F, 1, 0, 0);
        else tiled(vc, pose, s, new float[] {x, y0, z0}, new float[] {x, y0, z1}, new float[] {x, y1, z0}, light, 0.35F, 0.38F, 0.4F, -1, 0, 0);
    }

    /** A coloured flat strip on a side face (x fixed), facing +x or -x. */
    private static void sideStrip(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float x, float z0, float z1, float y0, float y1,
            int light, float r, float g, float b, boolean plus) {
        if (plus) tiled(vc, pose, s, new float[] {x, y0, z1}, new float[] {x, y0, z0}, new float[] {x, y1, z1}, light, r, g, b, 1, 0, 0);
        else tiled(vc, pose, s, new float[] {x, y0, z0}, new float[] {x, y0, z1}, new float[] {x, y1, z0}, light, r, g, b, -1, 0, 0);
    }

    /** An LED's brightness, 0.3 to 0.75: each one blinks at its own rate. */
    private static float led(int i, float time) {
        int hash = i * 73856093 ^ 0x5bd1e995;
        float rate = 0.6F + (hash & 0xFF) / 255F * 2.4F, phase = ((hash >> 8) & 0xFF) / 40F;
        return Mth.sin(time * rate + phase) > 0.3F ? 0.75F : 0.3F;
    }

    /** A glowing band round the crown. */
    private static void bandRing(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float half, float y0, float y1, int light, float r, float g, float b) {
        wall(vc, pose, s, half, half, -half, half, y0, y1, light, r, g, b);
        wall(vc, pose, s, -half, -half, half, -half, y0, y1, light, r, g, b);
        wall(vc, pose, s, half, -half, half, half, y0, y1, light, r, g, b);
        wall(vc, pose, s, -half, half, -half, -half, y0, y1, light, r, g, b);
    }

    /** A hexagon on the +z face (six quads from the centre). */
    private static void hexagon(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float cx, float cy, float z, float radius,
            int light, float r, float g, float b) {
        float u = (s.getU0() + s.getU1()) / 2, v = (s.getV0() + s.getV1()) / 2;
        for (int i = 0; i < 6; i++) {
            double t0 = Math.PI / 6 + i * Math.PI / 3, t1 = t0 + Math.PI / 3;
            float x0 = cx + (float) Math.cos(t0) * radius, y0 = cy + (float) Math.sin(t0) * radius;
            float x1 = cx + (float) Math.cos(t1) * radius, y1 = cy + (float) Math.sin(t1) * radius;
            vertex(vc, pose, cx, cy, z, u, v, light, r, g, b, 0, 0, 1);
            vertex(vc, pose, x0, y0, z, u, v, light, r, g, b, 0, 0, 1);
            vertex(vc, pose, x1, y1, z, u, v, light, r, g, b, 0, 0, 1);
            vertex(vc, pose, cx, cy, z, u, v, light, r, g, b, 0, 0, 1);
        }
    }
}

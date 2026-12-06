package com.tmac2k.allclear.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tmac2k.allclear.AllClear;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.IronGolemCrackinessLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The Custodian's own look (texture from tools/textures/PaintCustodian.java): a grey civil-defence guard
 * automaton on the iron golem's frame, with its optics taped over and two listening dishes on its head,
 * because it is blind and hunts by sound. Its chest lamp burns amber while it waits and turns red once it
 * has heard someone ({@link IronGolem#isAggressive()}, which the melee goal sets and the client sees).
 * The vanilla cracks still show its damage; it never offers flowers.
 */
public class CustodianRenderer extends MobRenderer<IronGolem, IronGolemModel<IronGolem>> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(AllClear.id("custodian"), "main");
    private static final ResourceLocation TEXTURE = AllClear.id("textures/entity/custodian.png");
    private static final RenderType GLOW_IDLE = RenderType.eyes(AllClear.id("textures/entity/custodian_glow_idle.png"));
    private static final RenderType GLOW_HUNT = RenderType.eyes(AllClear.id("textures/entity/custodian_glow_hunt.png"));

    public CustodianRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new IronGolemModel<>(ctx.bakeLayer(LAYER)), 0.9F);
        addLayer(new IronGolemCrackinessLayer(this));
        addLayer(new Lamp(this));
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, CustodianRenderer::createBodyLayer);
    }

    /** The vanilla golem's boxes and UVs (so the cracks still line up), plus the dishes and the back pack in the free right side of the sheet. */
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0F, -12.0F, -5.5F, 8.0F, 10.0F, 8.0F)
                .texOffs(24, 0).addBox(-1.0F, -5.0F, -7.5F, 2.0F, 4.0F, 2.0F)            // the speaker snout
                // listening dishes: a stalk, a cup and a wide rim facing outward, on each side
                .texOffs(84, 0).addBox(4.0F, -9.0F, -2.5F, 2.0F, 2.0F, 2.0F)
                .texOffs(84, 8).addBox(6.0F, -10.0F, -4.5F, 1.0F, 6.0F, 6.0F)
                .texOffs(100, 0).addBox(7.0F, -11.0F, -5.5F, 1.0F, 8.0F, 8.0F)
                .texOffs(84, 0).mirror().addBox(-6.0F, -9.0F, -2.5F, 2.0F, 2.0F, 2.0F)
                .texOffs(84, 8).mirror().addBox(-7.0F, -10.0F, -4.5F, 1.0F, 6.0F, 6.0F)
                .texOffs(100, 0).mirror().addBox(-8.0F, -11.0F, -5.5F, 1.0F, 8.0F, 8.0F),
                PartPose.offset(0.0F, -7.0F, -2.0F));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 40).addBox(-9.0F, -2.0F, -6.0F, 18.0F, 12.0F, 11.0F)
                .texOffs(0, 70).addBox(-4.5F, 10.0F, -3.0F, 9.0F, 5.0F, 6.0F, new CubeDeformation(0.5F))
                .texOffs(84, 24).addBox(-5.0F, -1.0F, 5.0F, 10.0F, 8.0F, 3.0F),           // power pack on the back
                PartPose.offset(0.0F, -7.0F, 0.0F));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(60, 21).addBox(-13.0F, -2.5F, -3.0F, 4.0F, 30.0F, 6.0F),
                PartPose.offset(0.0F, -7.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(60, 58).addBox(9.0F, -2.5F, -3.0F, 4.0F, 30.0F, 6.0F),
                PartPose.offset(0.0F, -7.0F, 0.0F));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(37, 0).addBox(-3.5F, -3.0F, -3.0F, 6.0F, 16.0F, 5.0F),
                PartPose.offset(-4.0F, 11.0F, 0.0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(60, 0).mirror().addBox(-3.5F, -3.0F, -3.0F, 6.0F, 16.0F, 5.0F),
                PartPose.offset(5.0F, 11.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ResourceLocation getTextureLocation(IronGolem entity) {
        return TEXTURE;
    }

    /** The vanilla golem's side-to-side lumber. */
    @Override
    protected void setupRotations(IronGolem entity, PoseStack pose, float bob, float yBodyRot, float partialTick, float scale) {
        super.setupRotations(entity, pose, bob, yBodyRot, partialTick, scale);
        if (entity.walkAnimation.speed() >= 0.01) {
            float f = entity.walkAnimation.position(partialTick) + 6.0F;
            pose.mulPose(Axis.ZP.rotationDegrees(6.5F * (Math.abs(f % 13.0F - 6.5F) - 3.25F) / 3.25F));
        }
    }

    /** The chest lamp and the dish cores, full-bright: amber while it listens, red once it has heard you. */
    private static final class Lamp extends RenderLayer<IronGolem, IronGolemModel<IronGolem>> {
        Lamp(RenderLayerParent<IronGolem, IronGolemModel<IronGolem>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, IronGolem golem, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            VertexConsumer vc = buffers.getBuffer(golem.isAggressive() ? GLOW_HUNT : GLOW_IDLE);
            getParentModel().renderToBuffer(pose, vc, 15728640, OverlayTexture.NO_OVERLAY);
        }
    }
}

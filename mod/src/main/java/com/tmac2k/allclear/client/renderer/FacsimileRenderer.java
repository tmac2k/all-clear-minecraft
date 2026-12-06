package com.tmac2k.allclear.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * One model (geo/entity/facsimile.geo.json, standard player-skin UV layout, plus the face panels
 * and face light, plus an outer layer) with textures from tools/BuildMobModels.java: four settler
 * looks (facsimile_settler_1..4.png, picked by UUID), and facsimile_android.png, each with a glowmask.
 *
 * <ul>
 *   <li>No red flash when hurt: Facsimiles don't bleed (F3). A wounded one shows the seam overlay.</li>
 *   <li>Dark ones (F7) lose their glow and stop turning their heads.</li>
 *   <li>Rescuers (W4) are drawn a little taller.</li>
 * </ul>
 */
public class FacsimileRenderer extends GeoEntityRenderer<FacsimileEntity> {
    private static final ResourceLocation SEAM = AllClear.id("textures/entity/facsimile_seam.png");
    private static final float RESCUER_SCALE = 1.15F;

    public FacsimileRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, FacsimileEntity animatable, BakedGeoModel bakedModel,
                               RenderType renderType, MultiBufferSource bufferSource,
                               com.mojang.blaze3d.vertex.VertexConsumer buffer, float partialTick,
                               int packedLight, int packedOverlay) {
                if (!animatable.isSlumped()) {
                    super.render(poseStack, animatable, bakedModel, renderType, bufferSource, buffer,
                            partialTick, packedLight, packedOverlay);
                }
            }
        });
        addRenderLayer(new SeamLayer(this));
        shadowRadius = 0.5F;
    }

    @Override
    public void render(FacsimileEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        boolean tall = entity.getRole() == FacsimileEntity.Role.RESCUER;
        if (tall) {
            poseStack.pushPose();
            poseStack.scale(RESCUER_SCALE, RESCUER_SCALE, RESCUER_SCALE);
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        if (tall) poseStack.popPose();
    }

    /** No red hurt tint: there's no blood to see. */
    @Override
    public int getPackedOverlay(FacsimileEntity animatable, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), false);
    }

    private static final class Model extends DefaultedEntityGeoModel<FacsimileEntity> {
        Model() {
            super(AllClear.id("facsimile"), true);
        }

        @Override
        public ResourceLocation getTextureResource(FacsimileEntity animatable) {
            if (animatable.getVariant() == FacsimileEntity.Variant.SETTLER) {
                // F8: four settler looks (hair, skin), fixed per individual so the town isn't all twins.
                int look = 1 + Math.floorMod(animatable.getUUID().hashCode(), 4);
                return AllClear.id("textures/entity/facsimile_settler_" + look + ".png");
            }
            return AllClear.id("textures/entity/facsimile_" + animatable.getVariant().id() + ".png");
        }

        @Override
        public void setCustomAnimations(FacsimileEntity animatable, long instanceId, AnimationState<FacsimileEntity> state) {
            // Head turning off while slumped (dark or knocked out), so the head hangs.
            if (!animatable.isSlumped()) super.setCustomAnimations(animatable, instanceId, state);
        }
    }

    /** F3: draws the seam texture over the model while the Facsimile is wounded. */
    private static final class SeamLayer extends GeoRenderLayer<FacsimileEntity> {
        SeamLayer(GeoRenderer<FacsimileEntity> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, FacsimileEntity animatable, BakedGeoModel bakedModel,
                           RenderType renderType, MultiBufferSource bufferSource,
                           com.mojang.blaze3d.vertex.VertexConsumer buffer, float partialTick,
                           int packedLight, int packedOverlay) {
            if (!animatable.isWounded() || animatable.isInvisible()) return;
            RenderType seam = RenderType.entityCutoutNoCull(SEAM);
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, seam,
                    bufferSource.getBuffer(seam), partialTick, packedLight, packedOverlay, -1);
        }
    }
}

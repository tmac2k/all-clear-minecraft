package com.tmac2k.allclear.client.renderer;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.BlankEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/** B1: the featureless white figure. While forming it fades in from nothing. */
public class BlankRenderer extends GeoEntityRenderer<BlankEntity> {
    public BlankRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(AllClear.id("blank"), false));
        shadowRadius = 0.4F;
    }

    @Override
    public RenderType getRenderType(BlankEntity animatable, ResourceLocation texture, MultiBufferSource bufferSource,
                                    float partialTick) {
        return animatable.getFormProgress(partialTick) < 1F
                ? RenderType.entityTranslucent(texture)
                : super.getRenderType(animatable, texture, bufferSource, partialTick);
    }

    @Override
    public Color getRenderColor(BlankEntity animatable, float partialTick, int packedLight) {
        float p = animatable.getFormProgress(partialTick);
        int alpha = Math.round(255 * p * p);
        return Color.ofARGB(Math.max(8, alpha), 255, 255, 255);
    }

    /**
     * The texture is already matte white, but in the facility's dark rooms entity lighting shaded it to tan;
     * a blank carries a faint light of its own so it always reads white.
     */
    @Override
    protected int getBlockLightLevel(BlankEntity entity, net.minecraft.core.BlockPos pos) {
        return Math.max(12, super.getBlockLightLevel(entity, pos));
    }

    @Override
    public int getPackedOverlay(BlankEntity animatable, float u, float partialTick) {
        return OverlayTexture.NO_OVERLAY;
    }
}

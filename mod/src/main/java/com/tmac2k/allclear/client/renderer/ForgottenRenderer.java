package com.tmac2k.allclear.client.renderer;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.ForgottenEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * The Forgotten on the vanilla player model (wide arms), one of six skins from tools/textures/PaintForgotten.java.
 * HumanoidMobRenderer brings the held-item layer, so a thief shows what it took.
 */
public class ForgottenRenderer extends HumanoidMobRenderer<ForgottenEntity, PlayerModel<ForgottenEntity>> {
    private static final ResourceLocation[] SKINS = new ResourceLocation[ForgottenEntity.VARIANTS];

    static {
        for (int i = 0; i < SKINS.length; i++) SKINS[i] = AllClear.id("textures/entity/forgotten_" + (i + 1) + ".png");
    }

    public ForgottenRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(ForgottenEntity entity) {
        return SKINS[Math.floorMod(entity.getVariant(), SKINS.length)];
    }
}

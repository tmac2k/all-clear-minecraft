package com.tmac2k.allclear.client.renderer;

import com.tmac2k.allclear.client.model.RestlessModel;
import com.tmac2k.allclear.entity.RestlessEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Uses assets/allclear/geo/entity/restless.geo.json, animations/entity/restless.animation.json
 * and textures/entity/restless.png. The green eyes glow from restless_glowmask.png.
 * {@link RestlessModel} lifts the head now and then to stare at the player.
 */
public class RestlessRenderer extends GeoEntityRenderer<RestlessEntity> {
    public RestlessRenderer(EntityRendererProvider.Context context) {
        super(context, new RestlessModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        shadowRadius = 0.6F;
    }

    /** Kinds that share the model (Thrower, Caller, Burrower) are told apart by a tint ({@link RestlessEntity#tint}). */
    @Override
    public software.bernie.geckolib.util.Color getRenderColor(RestlessEntity animatable, float partialTick, int packedLight) {
        int tint = animatable.tint();
        return tint == 0xFFFFFFFF ? super.getRenderColor(animatable, partialTick, packedLight) : software.bernie.geckolib.util.Color.ofOpaque(tint);
    }
}

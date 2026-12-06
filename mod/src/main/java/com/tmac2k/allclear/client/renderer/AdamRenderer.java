package com.tmac2k.allclear.client.renderer;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.AdamEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Adam (game plan 8.3): a Blank that came out right. The crew's model and animations (geo/entity/crew.geo.json,
 * player-skin layout) wearing the Blank's own matte white skin (textures/entity/blank.png, the same layout), warmed
 * toward flesh by a tint, and he blinks, which no Blank does. No new art.
 */
public class AdamRenderer extends GeoEntityRenderer<AdamEntity> {
    private static final ResourceLocation TEXTURE = AllClear.id("textures/entity/blank.png");
    /** Warm, not white: the only one in the chambers with blood under the skin. */
    private static final Color WARM = Color.ofARGB(255, 255, 228, 208);

    public AdamRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 0.45F;
    }

    @Override
    public Color getRenderColor(AdamEntity animatable, float partialTick, int packedLight) {
        return WARM;
    }

    /** No nameplate, not even under the crosshair, until STEWARD has named him (Adam#keepUp makes it visible). */
    @Override
    public boolean shouldShowName(AdamEntity animatable) {
        return animatable.isCustomNameVisible() && super.shouldShowName(animatable);
    }

    /** Like the Blanks, a faint light of his own, so the dark chambers don't shade him to grey. */
    @Override
    protected int getBlockLightLevel(AdamEntity entity, net.minecraft.core.BlockPos pos) {
        return Math.max(9, super.getBlockLightLevel(entity, pos));
    }

    private static final class Model extends DefaultedEntityGeoModel<AdamEntity> {
        Model() {
            super(AllClear.id("crew"), true);
        }

        @Override
        public ResourceLocation getTextureResource(AdamEntity animatable) {
            return TEXTURE;
        }

        @Override
        public void setCustomAnimations(AdamEntity animatable, long instanceId, AnimationState<AdamEntity> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            // He blinks: slowly, and a little too often.
            int t = animatable.tickCount + animatable.getId() * 41;
            int at = Math.floorMod(Mth.murmurHash3Mixer((t / 60) * 31 + animatable.getId()), 50);
            GeoBone lids = getAnimationProcessor().getBone("eyelids");
            if (lids != null) lids.setHidden(!(animatable.deathTime > 0 || (t % 60 >= at && t % 60 < at + 5)));
            if (animatable.isFlinching()) return;   // the stumble holds the whole body
            float tilt = Mth.sin((animatable.tickCount + state.getPartialTick()) * 0.03F) * 0.09F;   // the head-tilt of someone listening hard
            CrewGait.apply(getAnimationProcessor(), animatable, state, tilt);
        }
    }
}

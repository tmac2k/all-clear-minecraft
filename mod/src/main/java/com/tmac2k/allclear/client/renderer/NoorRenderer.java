package com.tmac2k.allclear.client.renderer;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.NoorEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Noor wears the crew's animations with her own texture (port grey-blue, not Pilgrim orange) and her own
 * model built from it (geo/entity/noor.geo.json, tools/textures/BuildCrew.java): the same moving face and
 * outer layer in depth as the crew.
 */
public class NoorRenderer extends GeoEntityRenderer<NoorEntity> {
    private static final ResourceLocation TEXTURE = AllClear.id("textures/entity/noor.png");
    private static final ResourceLocation MODEL = AllClear.id("geo/entity/noor.geo.json");

    public NoorRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 0.5F;
    }

    private static final class Model extends DefaultedEntityGeoModel<NoorEntity> {
        Model() {
            super(AllClear.id("crew"), true);
        }

        @Override
        public ResourceLocation getModelResource(NoorEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(NoorEntity animatable) {
            return TEXTURE;
        }

        @Override
        public void setCustomAnimations(NoorEntity animatable, long instanceId, AnimationState<NoorEntity> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            CrewFace.apply(getAnimationProcessor(), animatable, state, CrewFace.Lids.OPEN);
            float tilt = Mth.sin((animatable.tickCount + state.getPartialTick()) * 0.021F) * 0.05F;
            CrewGait.apply(getAnimationProcessor(), animatable, state, tilt);
        }
    }
}

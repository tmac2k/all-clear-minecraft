package com.tmac2k.allclear.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * The crew use the player-skin layout with one texture per face (textures/entity/crew_1.png to
 * crew_5.png) and one model per face (geo/entity/crew_1.geo.json to crew_5.geo.json, built from the
 * skins by tools/textures/BuildCrew.java): the outer layer stands off the body in real depth, and the
 * face has eyes, brows, lids and a mouth that move. Carried by a rescuer, they lie across its shoulders.
 *
 * <p>Life touches done here rather than in the animation file: the head turns to what the crew
 * member looks at (GeckoLib's head turning) with a slow tilt on top, the walk follows their real
 * speed ({@link CrewGait}), and the face blinks, glances and reacts ({@link CrewFace}).
 */
public class CrewRenderer extends GeoEntityRenderer<CrewEntity> {
    public CrewRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 0.5F;
    }

    @Override
    protected void applyRotations(CrewEntity animatable, PoseStack poseStack, float ageInTicks, float rotationYaw,
                                  float partialTick, float nativeScale) {
        super.applyRotations(animatable, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
        if (animatable.getVehicle() instanceof FacsimileEntity) {
            // Lying face down across the shoulders, head to one side.
            poseStack.translate(0.0, 0.25, 0.0);
            poseStack.mulPose(Axis.ZP.rotationDegrees(90F));
            poseStack.translate(-0.9, -0.2, 0.0);
        }
    }

    private static final class Model extends DefaultedEntityGeoModel<CrewEntity> {
        Model() {
            super(AllClear.id("crew"), true);
        }

        @Override
        public ResourceLocation getModelResource(CrewEntity animatable) {
            return AllClear.id("geo/entity/crew_" + animatable.getVariant() + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(CrewEntity animatable) {
            return AllClear.id("textures/entity/crew_" + animatable.getVariant() + ".png");
        }

        @Override
        public void setCustomAnimations(CrewEntity animatable, long instanceId, AnimationState<CrewEntity> state) {
            boolean asleep = animatable.isAsleep();
            if (!asleep) super.setCustomAnimations(animatable, instanceId, state);

            boolean out = asleep || animatable.isDowned();
            CrewFace.apply(getAnimationProcessor(), animatable, state,
                    out ? CrewFace.Lids.SHUT : animatable.isStumbling() ? CrewFace.Lids.DAZED : CrewFace.Lids.OPEN);

            if (out || animatable.isStumbling()) return;   // those animations hold the whole body
            // A slow, small head tilt so they never stand perfectly still; the walk fades it out.
            float t = (animatable.tickCount + state.getPartialTick()) + animatable.getId() * 17;
            float tilt = Mth.sin(t * 0.021F) * 0.06F + Mth.sin(t * 0.057F) * 0.025F;
            CrewGait.apply(getAnimationProcessor(), animatable, state, tilt);
        }
    }
}

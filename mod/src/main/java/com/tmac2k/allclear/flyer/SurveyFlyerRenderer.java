package com.tmac2k.allclear.flyer;

import com.tmac2k.allclear.AllClear;
import immersive_aircraft.client.render.entity.renderer.AircraftEntityRenderer;
import immersive_aircraft.client.render.entity.renderer.utils.BBModelRenderer;
import immersive_aircraft.client.render.entity.renderer.utils.ModelPartRenderHandler;
import immersive_aircraft.client.render.entity.renderer.utils.ModelPartRenderer;
import immersive_aircraft.entity.AircraftEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the survey flyer from assets/allclear/objects/survey_flyer.bbmodel (made by tools/build-flyer.ps1).
 * Every part named glow_* is drawn full-bright with an emissive render type, so the amber strips, pod
 * exhausts and rear nozzle read as lit at night and under the shader.
 */
public class SurveyFlyerRenderer extends AircraftEntityRenderer<SurveyFlyerEntity> {
    private static final ResourceLocation ID = AllClear.id("survey_flyer");

    /** Light strips: always lit. */
    private static final String[] STRIPS = {
            "glow_nose_side_l", "glow_nose_side_r", "glow_nose_front_l", "glow_nose_front_r",
            "glow_wing_l", "glow_wing_r"};
    /** Engine glows: dim to a quarter when the engine is off. */
    private static final String[] ENGINE = {"glow_nozzle", "glow_pod_l", "glow_pod_r"};

    private final ModelPartRenderHandler<SurveyFlyerEntity> model = new ModelPartRenderHandler<>();
    private final ModelPartRenderHandler<SurveyFlyerEntity> glow = new ModelPartRenderHandler<SurveyFlyerEntity>()
            .vertexConsumerProvider((buffers, container, face) -> buffers.getBuffer(RenderType.eyes(face.texture.location)));

    public SurveyFlyerRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.2F;
        for (String name : STRIPS) model.add(name, glowPart(false));
        for (String name : ENGINE) model.add(name, glowPart(true));
    }

    private ModelPartRenderer.RenderConsumer<SurveyFlyerEntity> glowPart(boolean engine) {
        return (bb, object, buffers, entity, pose, light, time, handler) -> {
            float c = engine && entity.enginePower.getSmooth() < 0.01F ? 0.25F : 1.0F;
            // The part's transforms are already on the pose stack when a render consumer runs.
            BBModelRenderer.renderObjectInner(bb, object, pose, buffers, LightTexture.FULL_BRIGHT, time, entity, glow, c, c, c, 1.0F);
        };
    }

    @Override
    protected ModelPartRenderHandler<SurveyFlyerEntity> getModel(AircraftEntity entity) {
        return model;
    }

    @Override
    protected ResourceLocation getModelId() {
        return ID;
    }
}

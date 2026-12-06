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
 * Draws the Kestrel from assets/allclear/objects/kestrel.bbmodel (made by tools/build-kestrel.ps1).
 * Parts named glass_* go through a translucent render type so the canopy shows the pilot; parts named
 * glow_* are drawn full-bright and emissive, the engine nozzles dimming when the engine is off.
 */
public class KestrelRenderer extends AircraftEntityRenderer<KestrelEntity> {
    private static final ResourceLocation ID = AllClear.id("kestrel");

    private static final String[] GLASS = {"glass_side_l", "glass_side_r", "glass_side_a_l", "glass_side_a_r", "glass_side_b_l", "glass_side_b_r",
            "glass_side_c_l", "glass_side_c_r", "glass_rear", "glass_roof", "glass_front"};
    /** Marker lights: always lit. */
    private static final String[] LIGHTS = {"glow_hull_l", "glow_hull_r", "glow_prong_l", "glow_prong_r", "glow_wing_l", "glow_wing_r"};
    /** Engine nozzles: lit at 85% with the engine off (warm, never brown), full with it running. */
    private static final String[] ENGINE = {"glow_nozzle_l", "glow_nozzle_r"};

    private final ModelPartRenderHandler<KestrelEntity> model = new ModelPartRenderHandler<>();
    private final ModelPartRenderHandler<KestrelEntity> glass = new ModelPartRenderHandler<KestrelEntity>()
            .vertexConsumerProvider((buffers, container, face) -> buffers.getBuffer(RenderType.entityTranslucent(face.texture.location)));
    private final ModelPartRenderHandler<KestrelEntity> glow = new ModelPartRenderHandler<KestrelEntity>()
            .vertexConsumerProvider((buffers, container, face) -> buffers.getBuffer(RenderType.eyes(face.texture.location)));

    public KestrelRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.6F;
        for (String name : GLASS) {
            model.add(name, (bb, object, buffers, entity, pose, light, time, handler) ->
                    BBModelRenderer.renderObjectInner(bb, object, pose, buffers, light, time, entity, glass, 1.0F, 1.0F, 1.0F, 1.0F));
        }
        for (String name : LIGHTS) model.add(name, glowPart(false));
        for (String name : ENGINE) model.add(name, glowPart(true));
    }

    private ModelPartRenderer.RenderConsumer<KestrelEntity> glowPart(boolean engine) {
        return (bb, object, buffers, entity, pose, light, time, handler) -> {
            float c = engine ? 0.85F + 0.15F * Math.min(1.0F, entity.enginePower.getSmooth()) : 1.0F;
            // The part's transforms are already on the pose stack when a render consumer runs.
            BBModelRenderer.renderObjectInner(bb, object, pose, buffers, LightTexture.FULL_BRIGHT, time, entity, glow, c, c, c, 1.0F);
        };
    }

    @Override
    protected ModelPartRenderHandler<KestrelEntity> getModel(AircraftEntity entity) {
        return model;
    }

    @Override
    protected ResourceLocation getModelId() {
        return ID;
    }
}

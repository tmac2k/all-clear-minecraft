package com.tmac2k.allclear.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/**
 * The perimeter beams' render type: lightning's additive glow, but no depth write (a near-invisible outer shell mustn't
 * punch holes in rain or clouds) and no back-face culling (each face shows from inside and out).
 */
final class PerimeterBeamType extends RenderType {
    private PerimeterBeamType(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling,
                              boolean sort, Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    static final RenderType BEAM = create("allclear_perimeter_beam", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 1536, false, true,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                    .setWriteMaskState(COLOR_WRITE)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setOutputState(WEATHER_TARGET)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));
}

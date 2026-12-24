package com.tmac2k.allclear.client.renderer;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FirstSettlerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * The First Settlers on the vanilla villager model layer. That layer is what Fresh Animations replaces (through Entity
 * Model Features), so they blink, frown and move as its villagers do.
 *
 * <p>Two sets of skins from tools/textures/PaintFirstSettler.java. Fresh Animations draws the eyes, brows and mouth as
 * moving pieces over a bare face; the plain vanilla model has none, so without the pack the face is painted on.
 * Renderers are rebuilt when resource packs reload, so the choice follows the pack.
 */
public class FirstSettlerRenderer extends MobRenderer<FirstSettlerEntity, VillagerModel<FirstSettlerEntity>> {
    private static final ResourceLocation ANIMATED_MODEL = ResourceLocation.withDefaultNamespace("optifine/cem/villager.jem");

    /** By variant, then flat face (0) or large nose (1). The flat ones leave the nose's pixels clear, so it isn't drawn. */
    private final ResourceLocation[][] skins = new ResourceLocation[FirstSettlerEntity.VARIANTS][2];
    /** The same, eyes shut. */
    private final ResourceLocation[][] asleep = new ResourceLocation[FirstSettlerEntity.VARIANTS][2];

    public FirstSettlerRenderer(EntityRendererProvider.Context context) {
        super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        boolean animated = net.neoforged.fml.ModList.get().isLoaded("entity_model_features")
                && context.getResourceManager().getResource(ANIMATED_MODEL).isPresent();
        for (int i = 0; i < skins.length; i++)
            for (int nose = 0; nose < 2; nose++) {
                String skin = "textures/entity/first_settler_" + (i + 1) + (nose == 0 ? "_flat" : "");
                skins[i][nose] = AllClear.id(skin + (animated ? "" : "_still") + ".png");
                asleep[i][nose] = AllClear.id(skin + (animated ? "_asleep" : "_asleep_still") + ".png");
            }
    }

    @Override
    public ResourceLocation getTextureLocation(FirstSettlerEntity entity) {
        return (entity.isSleeping() ? asleep : skins)[entity.getVariant()][entity.hasBigNose() ? 1 : 0];
    }

    /** Looking at one says what it is, without a name tag. */
    @Override
    protected boolean shouldShowName(FirstSettlerEntity entity) {
        return super.shouldShowName(entity) || Minecraft.renderNames() && entity == entityRenderDispatcher.crosshairPickEntity && !entity.isInvisible();
    }
}

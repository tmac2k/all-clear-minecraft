package com.tmac2k.allclear.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tmac2k.allclear.AllClear;
import net.minecraft.client.model.CreeperModel;
import net.minecraft.client.model.EndermanModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.layers.CarriedBlockLayer;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SkeletonClothingLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Game plan 4.5: the re-cast vanilla mobs keep their vanilla behaviour but get our look (textures from
 * tools/BuildRecastMobs.java, names in lang/en_us.json).
 * <ul>
 *   <li>Skeleton, stray: <b>Shells</b> / <b>Frost Shells</b>, stripped early-model Facsimile frames with one eye slit (emissive).</li>
 *   <li>Creeper: <b>Bloom</b>, a Truce-edited fungus. Swelling, flash and charge swirl as vanilla.</li>
 *   <li>Enderman: <b>Observer</b>, a STEWARD watcher whose lens eyes are barely lit until it is stared at.</li>
 * </ul>
 * The models are the vanilla geometry baked under our own layer names, so resource packs that replace
 * the vanilla models through EMF (Fresh Animations, Mobs Refreshed with its own 64x64 UV layout) can't
 * put their geometry under our 64x32 textures.
 */
public final class RecastRenderers {
    public static final ModelLayerLocation SHELL = layer("shell", "main");
    public static final ModelLayerLocation FROST_SHELL = layer("frost_shell", "main");
    public static final ModelLayerLocation FROST_SHELL_WRAP = layer("frost_shell", "outer");
    public static final ModelLayerLocation BLOOM = layer("bloom", "main");
    public static final ModelLayerLocation BLOOM_CHARGE = layer("bloom", "charge");
    public static final ModelLayerLocation OBSERVER = layer("observer", "main");

    private RecastRenderers() {}

    private static ModelLayerLocation layer(String name, String part) {
        return new ModelLayerLocation(AllClear.id(name), part);
    }

    private static ResourceLocation tex(String name) {
        return AllClear.id("textures/entity/recast/" + name + ".png");
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SHELL, SkeletonModel::createBodyLayer);
        event.registerLayerDefinition(FROST_SHELL, SkeletonModel::createBodyLayer);
        event.registerLayerDefinition(FROST_SHELL_WRAP,
                () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(0.25F), 0.0F), 64, 32));
        event.registerLayerDefinition(BLOOM, () -> CreeperModel.createBodyLayer(CubeDeformation.NONE));
        event.registerLayerDefinition(BLOOM_CHARGE, () -> CreeperModel.createBodyLayer(new CubeDeformation(2.0F)));
        event.registerLayerDefinition(OBSERVER, EndermanModel::createBodyLayer);
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityType.SKELETON, ctx -> new ShellRenderer<>(ctx, SHELL,
                ModelLayers.SKELETON_INNER_ARMOR, ModelLayers.SKELETON_OUTER_ARMOR, tex("shell"), tex("shell_glow"), null, null));
        event.registerEntityRenderer(EntityType.STRAY, ctx -> new ShellRenderer<>(ctx, FROST_SHELL,
                ModelLayers.STRAY_INNER_ARMOR, ModelLayers.STRAY_OUTER_ARMOR, tex("frost_shell"), tex("frost_shell_glow"),
                FROST_SHELL_WRAP, tex("frost_shell_overlay")));
        event.registerEntityRenderer(EntityType.CREEPER, BloomRenderer::new);
        event.registerEntityRenderer(EntityType.ENDERMAN, ObserverRenderer::new);
    }

    /** A glow layer with a fixed texture (drawn full-bright, additive). */
    private static final class Glow<T extends Entity, M extends EntityModel<T>> extends EyesLayer<T, M> {
        private final RenderType type;

        Glow(RenderLayerParent<T, M> parent, ResourceLocation texture) {
            super(parent);
            this.type = RenderType.eyes(texture);
        }

        @Override
        public RenderType renderType() {
            return type;
        }
    }

    /** Shells: the vanilla skeleton renderer (armour, bow pose, the stray's conversion shake) on our frame. */
    public static final class ShellRenderer<T extends AbstractSkeleton> extends SkeletonRenderer<T> {
        private final ResourceLocation texture;

        ShellRenderer(EntityRendererProvider.Context ctx, ModelLayerLocation layer, ModelLayerLocation inner,
                      ModelLayerLocation outer, ResourceLocation texture, ResourceLocation glow,
                      @Nullable ModelLayerLocation wrap, @Nullable ResourceLocation wrapTexture) {
            super(ctx, layer, inner, outer);
            this.texture = texture;
            addLayer(new Glow<>(this, glow));
            if (wrap != null) addLayer(new SkeletonClothingLayer<>(this, ctx.getModelSet(), wrap, wrapTexture));   // the Frost Shell's frozen wrap
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return texture;
        }
    }

    /** Bloom: the creeper renderer's swelling and flash, on the fungus. */
    public static final class BloomRenderer extends MobRenderer<Creeper, CreeperModel<Creeper>> {
        private static final ResourceLocation TEXTURE = tex("bloom");
        private static final ResourceLocation CHARGE = ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");

        BloomRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new CreeperModel<>(ctx.bakeLayer(BLOOM)), 0.5F);
            CreeperModel<Creeper> chargeModel = new CreeperModel<>(ctx.bakeLayer(BLOOM_CHARGE));
            addLayer(new EnergySwirlLayer<>(this) {
                @Override
                protected float xOffset(float tickCount) {
                    return tickCount * 0.01F;
                }

                @Override
                protected ResourceLocation getTextureLocation() {
                    return CHARGE;
                }

                @Override
                protected EntityModel<Creeper> model() {
                    return chargeModel;
                }
            });
        }

        @Override
        protected void scale(Creeper creeper, PoseStack poseStack, float partialTick) {
            float f = creeper.getSwelling(partialTick);
            float wobble = 1.0F + Mth.sin(f * 100.0F) * f * 0.01F;
            f = Mth.clamp(f, 0.0F, 1.0F);
            f *= f;
            f *= f;
            poseStack.scale((1.0F + f * 0.4F) * wobble, (1.0F + f * 0.1F) / wobble, (1.0F + f * 0.4F) * wobble);
        }

        @Override
        protected float getWhiteOverlayProgress(Creeper creeper, float partialTick) {
            float f = creeper.getSwelling(partialTick);
            return (int) (f * 10.0F) % 2 == 0 ? 0.0F : Mth.clamp(f, 0.5F, 1.0F);
        }

        @Override
        public ResourceLocation getTextureLocation(Creeper creeper) {
            return TEXTURE;
        }
    }

    /** Observer: the enderman renderer (carried block, the stared-at shake), with lens eyes. */
    public static final class ObserverRenderer extends MobRenderer<EnderMan, EndermanModel<EnderMan>> {
        private static final ResourceLocation TEXTURE = tex("observer");
        private static final RenderType EYES_CALM = RenderType.eyes(tex("observer_eyes"));
        private static final RenderType EYES_STARED = RenderType.eyes(tex("observer_eyes_stared"));
        private final RandomSource random = RandomSource.create();

        ObserverRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new EndermanModel<>(ctx.bakeLayer(OBSERVER)), 0.5F);
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack poseStack, MultiBufferSource buffers, int light, EnderMan observer,
                                   float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                                   float netHeadYaw, float headPitch) {
                    VertexConsumer buffer = buffers.getBuffer(observer.isCreepy() ? EYES_STARED : EYES_CALM);
                    getParentModel().renderToBuffer(poseStack, buffer, 0xF00000, OverlayTexture.NO_OVERLAY);
                }
            });
            addLayer(new CarriedBlockLayer(this, ctx.getBlockRenderDispatcher()));
        }

        @Override
        public void render(EnderMan observer, float entityYaw, float partialTick, PoseStack poseStack,
                           MultiBufferSource buffers, int light) {
            EndermanModel<EnderMan> model = getModel();
            model.carrying = observer.getCarriedBlock() != null;
            model.creepy = observer.isCreepy();
            super.render(observer, entityYaw, partialTick, poseStack, buffers, light);
        }

        @Override
        public Vec3 getRenderOffset(EnderMan observer, float partialTick) {
            if (observer.isCreepy()) {
                double d = 0.02 * observer.getScale();
                return new Vec3(random.nextGaussian() * d, 0.0, random.nextGaussian() * d);
            }
            return super.getRenderOffset(observer, partialTick);
        }

        @Override
        public ResourceLocation getTextureLocation(EnderMan observer) {
            return TEXTURE;
        }
    }
}

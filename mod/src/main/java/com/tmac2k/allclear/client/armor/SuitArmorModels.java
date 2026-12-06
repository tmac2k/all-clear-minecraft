package com.tmac2k.allclear.client.armor;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.armor.SuitParts;
import com.tmac2k.allclear.registry.OreGear;
import com.tmac2k.allclear.registry.SurveySuit;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * 3D armour models for the three ore sets (docs/suit-armor-spec.md): the vanilla armour shell plus the
 * set's extra cubes from {@link SuitParts} (pauldrons, backpack, chest unit, visor frames, crystals).
 * Each set has an outer model (helmet, chestplate, boots) and an inner one (leggings), textured from
 * the set's 128x64 armour layers.
 */
public final class SuitArmorModels {
    private SuitArmorModels() {}

    private static final String[] SETS = {"cradlium", "vigilite", "hexium"};
    private static final Map<String, HumanoidModel<LivingEntity>> BAKED = new HashMap<>();

    static ModelLayerLocation layer(String set, boolean inner) {
        return new ModelLayerLocation(AllClear.id("suit_" + set), inner ? "inner" : "outer");
    }

    static ModelLayerLocation glowLayer(String set, boolean inner) {
        return new ModelLayerLocation(AllClear.id("suit_" + set), inner ? "inner_glow" : "outer_glow");
    }

    /** How far the glow model is inflated past the armour, so its pixels win the depth test. */
    static final float GLOW_INFLATE = 0.02F;

    public static void register(IEventBus modBus) {
        modBus.addListener(SuitArmorModels::onLayers);
        modBus.addListener(SuitArmorModels::onClientExtensions);
        modBus.addListener(SuitArmorModels::onAddLayers);
    }

    private static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (int i = 0; i < THIN.length; i++) {
            float inflate = THIN[i];
            event.registerLayerDefinition(thinLayer(i), () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(inflate), 0.0F), 64, 32));
        }
        for (String set : SETS) {
            event.registerLayerDefinition(layer(set, false), () -> create(set, false));
            event.registerLayerDefinition(layer(set, true), () -> create(set, true));
            event.registerLayerDefinition(glowLayer(set, false), () -> create(set, false, GLOW_INFLATE));
            event.registerLayerDefinition(glowLayer(set, true), () -> create(set, true, GLOW_INFLATE));
        }
    }

    /** The vanilla armour mesh (same inflation as vanilla) with the set's parts hung on head, body and limbs. */
    static LayerDefinition create(String set, boolean inner) {
        return create(set, inner, 0F);
    }

    static LayerDefinition create(String set, boolean inner, float extra) {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation((inner ? 0.5F : 1.0F) + extra), 0.0F);
        PartDefinition root = mesh.getRoot();
        for (SuitParts.Part p : SuitParts.forSet(set)) {
            if (p.inner() != inner) continue;
            switch (p.parent) {
                case HEAD -> add(root.getChild("head"), p, false, extra);
                case BODY -> add(root.getChild("body"), p, false, extra);
                case ARM -> { add(root.getChild("right_arm"), p, false, extra); add(root.getChild("left_arm"), p, true, extra); }
                case LEG -> { add(root.getChild("right_leg"), p, false, extra); add(root.getChild("left_leg"), p, true, extra); }
            }
        }
        return LayerDefinition.create(mesh, SuitParts.TEX_W, SuitParts.TEX_H);
    }

    private static void add(PartDefinition parent, SuitParts.Part p, boolean left, float extra) {
        float px = left ? -p.px : p.px, bx = left ? -(p.bx + p.w) : p.bx;
        float ry = left ? -p.ry : p.ry, rz = left ? -p.rz : p.rz;
        float rad = (float) (Math.PI / 180.0);
        parent.addOrReplaceChild(p.name + (left ? "_left" : ""),
                CubeListBuilder.create().texOffs(p.u, p.v).mirror(left).addBox(bx, p.by, p.bz, p.w, p.h, p.d, new CubeDeformation(extra)),
                PartPose.offsetAndRotation(px, p.py, p.pz, p.rx * rad, ry * rad, rz * rad));
    }

    // ---------------------------------------------------------------- the survey suit: thin, no extra parts

    /**
     * How far each survey-suit piece stands off the body, by slot (helmet, chestplate, leggings, boots). Vanilla
     * armour uses 1.0 and 0.5; the suit sits just outside the skin's own outer layer (hat 0.5, jacket,
     * sleeves and trousers 0.25), so it reads as fabric, not plate. Leggings stay inside the chestplate and
     * boots, as in vanilla.
     */
    static final float[] THIN = {0.6F, 0.4F, 0.3F, 0.4F};

    static ModelLayerLocation thinLayer(int slot) {
        return new ModelLayerLocation(AllClear.id(SurveySuit.NAME), new String[] {"head", "chest", "legs", "feet"}[slot]);
    }

    static HumanoidModel<LivingEntity> thinModel(EquipmentSlot slot) {
        int i = switch (slot) { case HEAD -> 0; case LEGS -> 2; case FEET -> 3; default -> 1; };
        return BAKED.computeIfAbsent("survey:" + i,
                k -> new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(thinLayer(i))));
    }

    static HumanoidModel<LivingEntity> glowModel(String set, boolean inner) {
        return BAKED.computeIfAbsent(set + (inner ? ":inner_glow" : ":outer_glow"),
                k -> new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(glowLayer(set, inner))));
    }

    static HumanoidModel<LivingEntity> model(String set, boolean inner) {
        return BAKED.computeIfAbsent(set + (inner ? ":inner" : ":outer"),
                k -> new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(layer(set, inner))));
    }

    /** The full-brightness glow layer (SuitGlowLayer) on players and armour stands. */
    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) addGlow(event.getSkin(skin));
        addGlow(event.getRenderer(net.minecraft.world.entity.EntityType.ARMOR_STAND));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addGlow(Object renderer) {
        if (renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer r && r.getModel() instanceof HumanoidModel)
r.addLayer(new SuitGlowLayer(r));
    }

    private static void onClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot,
                                                          HumanoidModel<?> original) {
                return thinModel(slot);
            }
        }, SurveySuit.HELMET.get(), SurveySuit.CHESTPLATE.get(), SurveySuit.LEGGINGS.get(), SurveySuit.BOOTS.get());
        OreGear.Set[] sets = {OreGear.CRADLIUM, OreGear.VIGILITE, OreGear.HEXIUM};
        for (int i = 0; i < sets.length; i++) {
            String set = SETS[i];
            OreGear.Set s = sets[i];
            event.registerItem(new IClientItemExtensions() {
                @Override
                public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot,
                                                              HumanoidModel<?> original) {
                    return model(set, slot == EquipmentSlot.LEGS);
                }
            }, s.helmet.get(), s.chestplate.get(), s.leggings.get(), s.boots.get());
        }
    }
}

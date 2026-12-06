package com.tmac2k.allclear.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.client.StorySettings;
import com.tmac2k.allclear.registry.OreGear;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

/**
 * Full-brightness glow for the ore armour (docs/armor-brightness-plan.md phase 3): renders the worn suit
 * model a second time with the set's glow mask ({@code <set>_layer_N_glow.png}: transparent except the
 * visors, glow lines, lights and sparkles) with the translucent-emissive render type (as the Warden's glowing parts and GeckoLib's glowmasks use), so those pixels shine in the dark and
 * read as emissive under shaders. Switch: {@code suitArmourGlow} in allclear-story-client.toml.
 */
public class SuitGlowLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static Map<Item, String> sets;

    public SuitGlowLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    private static String setOf(Item item) {
        if (sets == null) {
            sets = new HashMap<>();
            String[] names = {"cradlium", "vigilite", "hexium"};
            OreGear.Set[] all = {OreGear.CRADLIUM, OreGear.VIGILITE, OreGear.HEXIUM};
            for (int i = 0; i < all.length; i++)
                for (var piece : new Item[] {all[i].helmet.get(), all[i].chestplate.get(), all[i].leggings.get(), all[i].boots.get()})
                    sets.put(piece, names[i]);
        }
        return sets.get(item);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!StorySettings.suitGlow()) return;
        for (EquipmentSlot slot : SLOTS) {
            String set = setOf(entity.getItemBySlot(slot).getItem());
            if (set == null) continue;
            boolean inner = slot == EquipmentSlot.LEGS;
            HumanoidModel<LivingEntity> model = SuitArmorModels.glowModel(set, inner);   // inflated a hair, so it sits just in front of the armour (same depth hides it)
            getParentModel().copyPropertiesTo((HumanoidModel<T>) (HumanoidModel<?>) model);
            model.setAllVisible(false);
            switch (slot) {
                case HEAD -> { model.head.visible = true; model.hat.visible = true; }
                case CHEST -> { model.body.visible = true; model.rightArm.visible = true; model.leftArm.visible = true; }
                case LEGS -> { model.body.visible = true; model.rightLeg.visible = true; model.leftLeg.visible = true; }
                default -> { model.rightLeg.visible = true; model.leftLeg.visible = true; }
            }
            ResourceLocation tex = AllClear.id("textures/models/armor/" + set + "_layer_" + (inner ? 2 : 1) + "_glow.png");
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(tex)), 0xF000F0, OverlayTexture.NO_OVERLAY);
        }
    }
}

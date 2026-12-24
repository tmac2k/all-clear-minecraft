package com.tmac2k.allclear.item;

import com.tmac2k.allclear.registry.SurveySuit;
import com.tmac2k.allclear.story.Thoughts;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;

/**
 * A visor cut from domeglass (Line of Sight). The survey helmet's own visor cracked in the crash; this one
 * replaces it, and the suit seals for thin air. It goes into any helmet: use it with one on.
 */
public class DomeglassVisorItem extends Item {
    static final String TAG = "allclear_domeglass";

    public DomeglassVisorItem(Properties properties) {
        super(properties);
    }

    /** Whether this player's helmet carries a domeglass visor: the suit is sealed. */
    public static boolean sealed(Player player) {
        return sealed(player.getItemBySlot(EquipmentSlot.HEAD));
    }

    public static boolean sealed(ItemStack helmet) {
        CustomData data = helmet.get(DataComponents.CUSTOM_DATA);
        return !helmet.isEmpty() && data != null && data.contains(TAG);
    }

    /** Any helmet takes one, and keeps it through every upgrade at a smithing table (the item's data goes with it). */
    private static boolean helmet(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.ArmorItem a && a.getEquipmentSlot() == EquipmentSlot.HEAD;
    }

    /** Puts a visor into a helmet. */
    public static void fit(ItemStack helmet) {
        CustomData.update(DataComponents.CUSTOM_DATA, helmet, tag -> tag.putBoolean(TAG, true));
        helmet.update(DataComponents.LORE, ItemLore.EMPTY, lore -> lore.withLineAdded(
                Component.translatable("tooltip.allclear.domeglass_fitted").withStyle(s -> s.withColor(ChatFormatting.GOLD).withItalic(false))));
    }

    /** A survey helmet with the visor already in it. */
    public static ItemStack fitted() {
        ItemStack helmet = new ItemStack(SurveySuit.HELMET.get());
        fit(helmet);
        return helmet;
    }

    /** Fits a visor to the helmet this player is wearing. False if they wear none, or it has one. */
    public static boolean fitWorn(ServerPlayer player) {
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!helmet(helmet) || sealed(helmet)) return false;
        fit(helmet);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1F, 1.4F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 0.8F);
        Thoughts.think(player, "domeglass_visor");
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!helmet(helmet)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.allclear.visor_no_helmet"), true);
            return InteractionResultHolder.fail(held);
        }
        if (sealed(helmet)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.allclear.visor_fitted"), true);
            return InteractionResultHolder.fail(held);
        }
        if (!level.isClientSide) {
            fit(helmet);
            level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1F, 1.4F);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 0.8F);
            held.consume(1, player);
            if (player instanceof ServerPlayer sp) Thoughts.think(sp, "domeglass_visor");
        }
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.allclear.domeglass_visor").withStyle(ChatFormatting.GRAY));
    }
}

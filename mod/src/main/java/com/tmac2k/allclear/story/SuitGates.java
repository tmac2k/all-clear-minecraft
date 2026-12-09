package com.tmac2k.allclear.story;

import com.tmac2k.allclear.registry.OreGear;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * The suit ladder's two gates in chapter 3 (docs/questline-review.md): the Vigil suit to stand inside
 * STEWARD's facility, the Sovereign suit to give the Keystone order. A higher suit always counts.
 *
 * The facility is full of STEWARD's lattice field. Without a full Vigil suit it burns (wither, slow)
 * and the facility's story beats don't start; once STEWARD is gone, the field goes with it.
 */
public final class SuitGates {
    private SuitGates() {}

    public static final int NONE = 0, CRADLE = 1, VIGIL = 2, SOVEREIGN = 3;
    private static final String WARNED_TAG = "allclear_field_warned";

    /** The suit the player is wearing, by its weakest piece: a full Vigil suit with Cradle boots is a Cradle suit. */
    public static int suitTier(Player p) {
        int tier = SOVEREIGN;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            tier = Math.min(tier, tierOf(p.getItemBySlot(slot).getItem()));
        }
        return tier;
    }

    /** D7: the set a single armour piece belongs to (for its tooltip). */
    public static int pieceTier(Item item) { return tierOf(item); }

    static int tierOf(Item item) {
        if (in(OreGear.HEXIUM, item)) return SOVEREIGN;
        if (in(OreGear.VIGILITE, item)) return VIGIL;
        if (in(OreGear.CRADLIUM, item)) return CRADLE;
        return NONE;
    }

    private static boolean in(OreGear.Set s, Item item) {
        return item == s.helmet.get() || item == s.chestplate.get() || item == s.leggings.get() || item == s.boots.get();
    }

    private static boolean exempt(Player p) {
        return p.isCreative() || p.isSpectator();
    }

    /**
     * Called every few seconds while the player is inside a living STEWARD's facility. False when the field
     * turned them back: they take its burn and nothing in the facility counts until they come back suited.
     */
    public static boolean facility(ServerPlayer player) {
        if (exempt(player) || suitTier(player) >= VIGIL) return true;
        burn(player);
        return false;
    }

    /** The lattice field's burn and its warning (the first time with an explanation). */
    public static void burn(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
        player.displayClientMessage(Component.translatable("message.allclear.gate.facility").withStyle(ChatFormatting.RED), true);
        if (!player.getPersistentData().getBoolean(WARNED_TAG)) {
            player.getPersistentData().putBoolean(WARNED_TAG, true);
            player.sendSystemMessage(Component.translatable("message.allclear.gate.facility.first").withStyle(ChatFormatting.GRAY));
        }
    }

    /** The Keystone in hand. False (and a message) when the suit can't carry the order. */
    public static boolean order(ServerPlayer player) {
        if (exempt(player) || suitTier(player) >= SOVEREIGN) return true;
        player.displayClientMessage(Component.translatable("message.allclear.gate.order").withStyle(ChatFormatting.GOLD), true);
        return false;
    }
}

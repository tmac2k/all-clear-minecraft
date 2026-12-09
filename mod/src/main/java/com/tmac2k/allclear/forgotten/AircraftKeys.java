package com.tmac2k.allclear.forgotten;

import com.tmac2k.allclear.registry.ModItems;
import immersive_aircraft.entity.VehicleEntity;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Aircraft keys (docs/forgotten-spec.md, decision 7). Right-click an Immersive Aircraft (the Kestrel, the survey
 * flyer, any IA craft) with an uncut key to cut it to that aircraft; right-click again with its key to lock or
 * unlock it. A locked aircraft takes no passengers except a player carrying its key, so nobody else can fly it,
 * the Forgotten included. The lock is kept in the aircraft's own saved data.
 */
public final class AircraftKeys {
    static final String LOCKED = "allclear_locked";
    private static final String KEY_VEHICLE = "Vehicle", KEY_NAME = "VehicleName";

    private AircraftKeys() {}

    public static void register(IEventBus bus) {
        bus.addListener(AircraftKeys::onInteract);
    }

    public static boolean isLocked(Entity vehicle) {
        return vehicle.getPersistentData().getBoolean(LOCKED);
    }

    public static void setLocked(Entity vehicle, boolean locked) {
        vehicle.getPersistentData().putBoolean(LOCKED, locked);
    }

    /** The aircraft a key is cut for, or null if it's uncut. */
    public static UUID fits(ItemStack key) {
        CustomData data = key.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        CompoundTag tag = data.copyTag();
        return tag.hasUUID(KEY_VEHICLE) ? tag.getUUID(KEY_VEHICLE) : null;
    }

    public static String fitsName(ItemStack key) {
        CustomData data = key.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag().getString(KEY_NAME);
    }

    public static void cut(ItemStack key, Entity vehicle) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID(KEY_VEHICLE, vehicle.getUUID());
        tag.putString(KEY_NAME, vehicle.getDisplayName().getString());
        key.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /** Whether the player carries a key cut for this aircraft. */
    public static boolean carriesKey(Player player, Entity vehicle) {
        for (ItemStack s : player.getInventory().items) if (s.is(ModItems.AIRCRAFT_KEY.get()) && vehicle.getUUID().equals(fits(s))) return true;
        for (ItemStack s : player.getInventory().offhand) if (s.is(ModItems.AIRCRAFT_KEY.get()) && vehicle.getUUID().equals(fits(s))) return true;
        return false;
    }

    /** Called from the vehicle mixin: may this passenger board? */
    public static boolean mayBoard(Entity vehicle, Entity passenger) {
        if (!isLocked(vehicle)) return true;
        if (passenger instanceof Player p && carriesKey(p, vehicle)) return true;
        if (passenger instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("message.allclear.aircraft_key.locked", vehicle.getDisplayName()), true);
        }
        return false;
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModItems.AIRCRAFT_KEY.get()) || !(event.getTarget() instanceof VehicleEntity vehicle)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide) return;
        Player player = event.getEntity();
        UUID fits = fits(stack);
        if (fits == null) {
            if (isLocked(vehicle)) {
                player.displayClientMessage(Component.translatable("message.allclear.aircraft_key.cant_cut", vehicle.getDisplayName()), true);
                return;
            }
            cut(stack, vehicle);
            setLocked(vehicle, true);
            player.displayClientMessage(Component.translatable("message.allclear.aircraft_key.cut", vehicle.getDisplayName()), true);
            vehicle.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.8F, 1.6F);
        } else if (fits.equals(vehicle.getUUID())) {
            boolean locked = !isLocked(vehicle);
            setLocked(vehicle, locked);
            player.displayClientMessage(Component.translatable(locked ? "message.allclear.aircraft_key.locked_now" : "message.allclear.aircraft_key.unlocked",
                    vehicle.getDisplayName()), true);
            vehicle.level().playSound(null, vehicle.blockPosition(), locked ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN,
                    SoundSource.NEUTRAL, 0.8F, 1.6F);
        } else {
            player.displayClientMessage(Component.translatable("message.allclear.aircraft_key.wrong"), true);
        }
    }
}

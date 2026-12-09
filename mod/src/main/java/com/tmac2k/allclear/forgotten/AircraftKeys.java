package com.tmac2k.allclear.forgotten;

import com.tmac2k.allclear.registry.ModItems;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.VehicleEntity;
import java.util.UUID;
import javax.annotation.Nullable;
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
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Aircraft keys (docs/forgotten-spec.md, decision 7; review 0156). Sneak and right-click an Immersive Aircraft
 * (the Kestrel, the survey flyer, any IA craft) with an uncut key to cut it to that aircraft and lock it; sneak
 * and right-click again with its key to lock or unlock. A plain right-click just boards. A locked aircraft takes
 * no passengers except a player carrying its key, or anyone riding with such a player, so the Forgotten never
 * fly it. Each aircraft remembers who last rode it (its owner): only the owner cuts a key for it, and the owner
 * can cut a fresh key for a locked aircraft whose key is lost, after which the old key no longer fits. The first
 * time a player boards an aircraft with an uncut key in its cargo, the key is handed over. All of it lives in the
 * aircraft's own saved data.
 */
public final class AircraftKeys {
    static final String LOCKED = "allclear_locked";
    static final String LOCK_ID = "allclear_lock_id";
    static final String KEY_HANDED = "allclear_key_handed";
    private static final String KEY_VEHICLE = "Vehicle", KEY_NAME = "VehicleName", KEY_LOCK = "Lock";

    private AircraftKeys() {}

    public static void register(IEventBus bus) {
        bus.addListener(AircraftKeys::onInteract);
        bus.addListener(AircraftKeys::onMount);
    }

    public static boolean isLocked(Entity vehicle) {
        return vehicle.getPersistentData().getBoolean(LOCKED);
    }

    public static void setLocked(Entity vehicle, boolean locked) {
        vehicle.getPersistentData().putBoolean(LOCKED, locked);
    }

    /** The aircraft a key is cut for, or null if it's uncut. */
    @Nullable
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

    /** Whether this key opens this aircraft: cut for it, and for its current lock (a re-cut retires old keys). */
    public static boolean opens(ItemStack key, Entity vehicle) {
        if (!key.is(ModItems.AIRCRAFT_KEY.get()) || !vehicle.getUUID().equals(fits(key))) return false;
        CustomData data = key.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getInt(KEY_LOCK) == vehicle.getPersistentData().getInt(LOCK_ID);
    }

    public static void cut(ItemStack key, Entity vehicle) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID(KEY_VEHICLE, vehicle.getUUID());
        tag.putString(KEY_NAME, vehicle.getDisplayName().getString() + " " + shortId(vehicle));
        tag.putInt(KEY_LOCK, vehicle.getPersistentData().getInt(LOCK_ID));
        key.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /** Four characters of the aircraft's id, so two Kestrels' keys can be told apart. */
    static String shortId(Entity vehicle) {
        return "#" + vehicle.getUUID().toString().substring(0, 4).toUpperCase(java.util.Locale.ROOT);
    }

    /** Whether the player carries a key that opens this aircraft. */
    public static boolean carriesKey(Player player, Entity vehicle) {
        for (ItemStack s : player.getInventory().items) if (opens(s, vehicle)) return true;
        for (ItemStack s : player.getInventory().offhand) if (opens(s, vehicle)) return true;
        return false;
    }

    /** Called from the vehicle mixin: may this passenger board? Silent; see {@link #warnLocked}. */
    public static boolean mayBoard(Entity vehicle, Entity passenger) {
        if (!isLocked(vehicle)) return true;
        if (passenger instanceof Player p && carriesKey(p, vehicle)) return true;
        // Riding along with whoever holds the key.
        for (Entity aboard : vehicle.getPassengers()) if (aboard instanceof Player p && carriesKey(p, vehicle)) return passenger instanceof Player;
        return false;
    }

    @Nullable
    public static UUID owner(Entity vehicle) {
        var tag = vehicle.getPersistentData();
        return tag.hasUUID(Theft.OWNER) ? tag.getUUID(Theft.OWNER) : null;
    }

    private static boolean isOwner(Player p, Entity vehicle) {
        UUID o = owner(vehicle);
        return o == null || o.equals(p.getUUID());
    }

    private static void say(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("message.allclear.aircraft_key." + key, args), true);
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof VehicleEntity vehicle)) return;
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (!player.isShiftKeyDown() || !stack.is(ModItems.AIRCRAFT_KEY.get())) {
            // A plain right-click boards; say why when the lock stops it.
            if (!event.getLevel().isClientSide && isLocked(vehicle) && !mayBoard(vehicle, player)) say(player, "locked", vehicle.getDisplayName());
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide) return;
        UUID fits = fits(stack);
        if (fits == null) {
            if (!isOwner(player, vehicle)) {
                say(player, "not_yours", vehicle.getDisplayName());
                return;
            }
            boolean recut = isLocked(vehicle);
            if (recut) vehicle.getPersistentData().putInt(LOCK_ID, vehicle.getPersistentData().getInt(LOCK_ID) + 1);
            cut(stack, vehicle);
            setLocked(vehicle, true);
            vehicle.getPersistentData().putUUID(Theft.OWNER, player.getUUID());
            say(player, recut ? "recut" : "cut", vehicle.getDisplayName());
            vehicle.level().playSound(null, vehicle.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.NEUTRAL, 0.8F, 1.6F);
        } else if (opens(stack, vehicle)) {
            boolean locked = !isLocked(vehicle);
            setLocked(vehicle, locked);
            say(player, locked ? "locked_now" : "unlocked", vehicle.getDisplayName());
            vehicle.level().playSound(null, vehicle.blockPosition(), locked ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN,
                    SoundSource.NEUTRAL, 0.8F, 1.6F);
        } else {
            say(player, fits.equals(vehicle.getUUID()) ? "old" : "wrong");
        }
    }

    /** Remembers who rode a vehicle last, and hands over the uncut key a starter aircraft carries. */
    private static void onMount(EntityMountEvent event) {
        if (!event.isMounting() || event.getLevel().isClientSide || !(event.getEntityMounting() instanceof ServerPlayer player)) return;
        Entity vehicle = event.getEntityBeingMounted();
        if (vehicle == null || (vehicle instanceof VehicleEntity && !mayBoard(vehicle, player))) return;
        vehicle.getPersistentData().putUUID(Theft.OWNER, player.getUUID());
        if (vehicle instanceof InventoryVehicleEntity v && !v.getPersistentData().getBoolean(KEY_HANDED)) {
            v.getPersistentData().putBoolean(KEY_HANDED, true);
            var inv = v.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (!s.is(ModItems.AIRCRAFT_KEY.get()) || fits(s) != null) continue;
                inv.setItem(i, ItemStack.EMPTY);
                if (!player.getInventory().add(s)) player.drop(s, false);
                player.sendSystemMessage(Component.translatable("message.allclear.aircraft_key.handed", vehicle.getDisplayName()));
                break;
            }
        }
    }
}

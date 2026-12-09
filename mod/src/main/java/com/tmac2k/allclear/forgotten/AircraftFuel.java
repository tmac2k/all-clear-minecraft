package com.tmac2k.allclear.forgotten;

import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import immersive_aircraft.entity.inventory.slots.SlotDescription;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

/**
 * Keeping an aircraft from being flown off (replaces the 0.0.156 keys): the Forgotten only steal an aircraft with
 * fuel in its boiler, so a player who takes the fuel out when they leave keeps it. The first few times a player
 * steps out of a fuelled aircraft once the Forgotten can be around, they're reminded. Also remembers who rode a
 * vehicle last, so a theft tells its owner, and the first time a player boards an aircraft with an empty boiler, says
 * where the fuel goes (the starter aircraft stand empty, their coal in a shulker box beside each).
 */
public final class AircraftFuel {
    /** How many times a player is reminded to take the fuel out. */
    public static final int REMINDERS = 3;
    private static final String REMINDED = "allclear_fuel_reminders";
    private static final String TOLD_EMPTY = "allclear_fuel_told_empty";

    private AircraftFuel() {}

    public static void register(IEventBus bus) {
        bus.addListener(AircraftFuel::onMount);
    }

    /** Whether any boiler slot holds something that burns. Aircraft without a boiler count as empty. */
    public static boolean hasFuel(Entity vehicle) {
        if (!(vehicle instanceof InventoryVehicleEntity v)) return false;
        for (SlotDescription s : v.getInventoryDescription().getSlots(VehicleInventoryDescription.BOILER)) {
            ItemStack stack = v.getInventory().getItem(s.index());
            if (stack.isEmpty()) continue;
            try {
                if (immersive_aircraft.util.Utils.getFuelTime(stack) > 0) return true;
            } catch (RuntimeException ignored) {
                // An item IA can't price isn't fuel.
            }
        }
        return false;
    }

    /** Whether the Forgotten can turn up around this player yet (the same gate as {@link ForgottenSpawner}). */
    static boolean thievesAbout(ServerPlayer p) {
        if (!ForgottenConfig.enabled() || !ForgottenConfig.stealAircraft()) return false;
        return com.tmac2k.allclear.story.Story.has(p, "radio_called")
                || p.serverLevel().getDayTime() / 24000L >= ForgottenSpawner.STORY_FALLBACK_DAY;
    }

    /** Kept across deaths. */
    private static CompoundTag kept(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static int remindersGiven(Player p) {
        return kept(p).getInt(REMINDED);
    }

    /**
     * Boarding records the owner. Stepping out of a fuelled aircraft nobody else is still riding reminds the player,
     * the first {@link #REMINDERS} times, to take the fuel out.
     */
    private static void onMount(EntityMountEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntityMounting() instanceof ServerPlayer player)) return;
        Entity vehicle = event.getEntityBeingMounted();
        if (vehicle == null) return;
        if (event.isMounting()) {
            vehicle.getPersistentData().putUUID(Theft.OWNER, player.getUUID());
            if (vehicle instanceof InventoryVehicleEntity) tellEmpty(player, vehicle);
            return;
        }
        if (!(vehicle instanceof VehicleEntity) || player.isSpectator()) return;
        if (vehicle.getPassengers().stream().anyMatch(e -> e != player && e instanceof Player)) return;
        remind(player, vehicle);
    }

    /** The first time a player boards an aircraft with an empty boiler: where the fuel is and where it goes. */
    public static boolean tellEmpty(ServerPlayer player, Entity vehicle) {
        if (kept(player).getBoolean(TOLD_EMPTY) || hasFuel(vehicle)) return false;
        kept(player).putBoolean(TOLD_EMPTY, true);
        player.sendSystemMessage(Component.translatable("message.allclear.aircraft_fuel.empty", vehicle.getDisplayName()));
        return true;
    }

    /** The reminder itself; public for the game test. Returns whether it was given. */
    public static boolean remind(ServerPlayer player, Entity vehicle) {
        int given = remindersGiven(player);
        if (given >= REMINDERS || !hasFuel(vehicle) || !thievesAbout(player)) return false;
        kept(player).putInt(REMINDED, given + 1);
        player.sendSystemMessage(Component.translatable(given == 0 ? "message.allclear.aircraft_fuel.remind_first"
                : "message.allclear.aircraft_fuel.remind", vehicle.getDisplayName()));
        return true;
    }
}

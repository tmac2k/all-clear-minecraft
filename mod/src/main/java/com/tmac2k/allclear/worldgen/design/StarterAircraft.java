package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.AllClear;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import immersive_aircraft.entity.inventory.slots.SlotDescription;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The two starter aircraft parked on the skiff's deck ({@link ScoutLander}): the survey flyer on its pad and the
 * M-01 Kestrel on the port side (docs/kestrel-plan.md). Both stand engine off with a full boiler of the best fuel
 * they take. The Kestrel's own 30-block strip east of the deck was taken out on the owner's word (Dec 4).
 */
public final class StarterAircraft {
    private StarterAircraft() {}

    /** Faces the aircraft along {@code yaw} and fills its boiler with a full stack of the best fuel. */
    public static void park(net.minecraft.world.entity.Entity e, float yaw) {
        e.setYRot(yaw);
        e.yRotO = yaw;
        e.setXRot(0);
        if (e instanceof InventoryVehicleEntity v) fillFuel(v);
        if (e instanceof InventoryVehicleEntity v) giveKey(v);   // the Kestrel and the survey flyer alike
    }

    /** An uncut aircraft key in the first cargo slot, handed to the player when they first board (AircraftKeys). */
    public static void giveKey(InventoryVehicleEntity v) {
        var slots = v.getInventoryDescription().getSlots(VehicleInventoryDescription.INVENTORY);
        if (!slots.isEmpty()) v.getInventory().setItem(slots.get(0).index(), new ItemStack(com.tmac2k.allclear.registry.ModItems.AIRCRAFT_KEY.get()));
    }

    /** Fills every boiler slot to its limit with {@link #bestFuel()}. Engine off, cargo empty. */
    public static void fillFuel(InventoryVehicleEntity v) {
        Item fuel = bestFuel();
        if (fuel == null) return;
        for (SlotDescription s : v.getInventoryDescription().getSlots(VehicleInventoryDescription.BOILER)) {
            ItemStack stack = new ItemStack(fuel);
            stack.setCount(stack.getMaxStackSize());
            v.getInventory().setItem(s.index(), stack);
        }
    }

    private static Item best;

    /**
     * The fuel that keeps an aircraft flying longest per full boiler slot (spec p.10): the highest Immersive
     * Aircraft burn time times stack size among every item its boiler accepts, under the pack's config. Items
     * that leave a container behind (lava bucket) and creative-only items are left out. Ties go to the higher
     * burn time per item, then the lower registry id. With the pack's config this is 64 coal blocks unless a
     * mod adds a denser fuel. Worked out once and logged.
     */
    public static synchronized Item bestFuel() {
        if (best != null) return best;
        long bestScore = 0; int bestTime = 0; String bestId = null;
        for (Item item : BuiltInRegistries.ITEM) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            if (id.contains("creative")) continue;
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty() || stack.hasCraftingRemainingItem()) continue;
            int time;
            try {
                time = immersive_aircraft.util.Utils.getFuelTime(stack);
            } catch (RuntimeException ex) {
                continue;
            }
            if (time <= 0) continue;
            long score = (long) time * stack.getMaxStackSize();
            if (score > bestScore || score == bestScore && (time > bestTime || time == bestTime && id.compareTo(bestId) < 0)) {
                bestScore = score; bestTime = time; bestId = id; best = item;
            }
        }
        AllClear.LOGGER.info("Starter aircraft fuel: {} ({} ticks each, {} per full slot)", bestId, bestTime, bestScore);
        return best;
    }
}

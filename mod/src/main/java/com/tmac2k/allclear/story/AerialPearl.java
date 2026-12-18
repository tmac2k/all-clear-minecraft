package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.PackleaderEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.entity.SeventhEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Powah turns an Aerial Pearl into a Player Aerial Pearl on a zombie, husk or zombie villager, and
 * {@link Recast} leaves none of those in the world. So the Restless take their place, on Powah's own terms:
 * one pearl and the mob are spent. Leaders and the Seventh are exempt: a pearl is no way past a boss.
 */
public final class AerialPearl {
    private AerialPearl() {}

    private static final ResourceLocation PEARL = ResourceLocation.parse("powah:aerial_pearl");
    private static final String PLAYER_PEARL = "powah:player_aerial_pearl";

    public static void register(IEventBus bus) {
        // Low: StoryGates cancels a locked Powah item first, and a cancelled event never gets here.
        bus.addListener(EventPriority.LOW, AerialPearl::onInteract);
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(PEARL) || !takes(event.getTarget())) return;
        Item result = Bribes.item(PLAYER_PEARL);
        if (result == null) return;
        if (!event.getLevel().isClientSide) use(event.getEntity(), (RestlessEntity) event.getTarget(), stack, result);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    /** Any living Restless but a Packleader, an Elder (a Packleader too) or the Seventh. */
    public static boolean takes(Entity target) {
        return target instanceof RestlessEntity r && r.isAlive() && !(r instanceof PackleaderEntity) && !(r instanceof SeventhEntity);
    }

    /** Server side: spends one pearl and the Restless, and hands over {@code result}. */
    public static void use(Player player, RestlessEntity target, ItemStack pearl, Item result) {
        target.playSound(SoundEvents.ZOMBIE_DEATH, 0.5F, 1.0F);
        target.remove(Entity.RemovalReason.KILLED);
        if (!player.isCreative()) pearl.shrink(1);
        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(result));
    }
}

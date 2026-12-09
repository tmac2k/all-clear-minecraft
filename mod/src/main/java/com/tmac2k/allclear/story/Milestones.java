package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.KeystoneParts;
import com.tmac2k.allclear.registry.StoryItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Crafting milestones: the first time a player makes one of the Keystone's seals, or the Keystone itself,
 * someone remarks on it. STEWARD notices its own marks; Marian's instruments notice the Vesper. Each line
 * plays once per player ({@link Thoughts} remembers it, through death).
 *
 * <p>Text: {@code thought.allclear.craft_<part>} in {@code assets/allclear_story/lang/en_us.json}.
 */
@EventBusSubscriber(modid = AllClear.MODID)
public final class Milestones {
    private Milestones() {}

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) crafted(player, event.getCrafting());
    }

    /** Says the line for {@code stack}, if it's a milestone this player hasn't heard yet. */
    static void crafted(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (stack.is(KeystoneParts.CONCORD_SEAL.get())) Thoughts.say(player, "craft_concord", Thoughts.STEWARD);
        else if (stack.is(KeystoneParts.MANDATE_SEAL.get())) {
            Thoughts.say(player, "craft_mandate", Thoughts.STEWARD);
            CounterMoves.raidAfter(player);   // C12: the raid comes the next dusk
        }
        else if (stack.is(KeystoneParts.VESPER_SEAL.get())) Thoughts.say(player, "craft_vesper", Thoughts.MARIAN);
        else if (stack.is(StoryItems.KEYSTONE.get())) Thoughts.say(player, "craft_keystone", Thoughts.STEWARD);
        CrewJobs.onPart(player, stack);   // C3: the crew member whose job went into it
    }
}

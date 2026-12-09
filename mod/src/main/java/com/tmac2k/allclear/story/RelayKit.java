package com.tmac2k.allclear.story;

import com.tmac2k.allclear.registry.RelayParts;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * D2: a radio of my own. The three parts tick on the objective card ({@link #bits}) from the reveal until the relay
 * exists; each is a per-player event the first time it's in the pack. The bunker's comms rack gives one core a player.
 */
public final class RelayKit {
    private RelayKit() {}

    /** Bits for the card: 0 mast, 1 crystal, 2 core; -1 hides the line. */
    public static int bits(ServerPlayer p) {
        int chapter = com.tmac2k.allclear.world.AllClearState.get(p.server).getChapter();
        if (chapter < 3 || chapter > 6 || !Story.has(p, "the_reveal")) return -1;
        if (Story.has(p, "relay_online") || Guidance.recall(p, Guidance.RELAY_KEY) != null
                || p.getInventory().countItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        net.minecraft.resources.ResourceLocation.parse("allclear:long_range_relay"))) > 0) return -1;
        return (Story.has(p, "part_mast") ? 1 : 0) | (Story.has(p, "part_crystal") ? 2 : 0) | (Story.has(p, "part_core") ? 4 : 0);
    }

    /** Every two seconds from the player tick: a part in the pack, however it got there, counts. */
    static void check(ServerPlayer p) {
        var inv = p.getInventory();
        if (!Story.has(p, "part_mast") && inv.countItem(RelayParts.MAST.get()) > 0) {
            Story.award(p, "part_mast");
            if (!com.tmac2k.allclear.world.AllClearState.get(p.server).isStewardDestroyed()) Thoughts.say(p, "steward_mast", Thoughts.STEWARD);
        }
        if (!Story.has(p, "part_crystal") && inv.countItem(RelayParts.CRYSTAL.get()) > 0) {
            Story.award(p, "part_crystal");
            Thoughts.think(p, "crystal_made");
        }
        if (!Story.has(p, "part_core") && inv.countItem(RelayParts.CORE.get()) > 0) Story.award(p, "part_core");
    }

    /** The comms rack: one core a player, once. */
    public static boolean useRack(ServerPlayer p) {
        if (Story.has(p, "core_taken")) {
            p.displayClientMessage(Component.translatable("message.allclear.rack.empty").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        Story.award(p, "core_taken");
        Story.award(p, "part_core");
        ItemStack core = new ItemStack(RelayParts.CORE.get());
        if (!p.getInventory().add(core)) p.drop(core, false);
        Thoughts.think(p, "comms_rack");
        return true;
    }
}

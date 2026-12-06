package com.tmac2k.allclear.story;

import com.tmac2k.allclear.registry.OreGear;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The ore ladder (docs/questline-review.md): each story ore takes the pick of the tier before it.
 * Cradlite needs diamond (a plain block tag). Vigilite needs a Cradlium pick and Hexium a Vigilite
 * pick; the tool tiers' tags say so for vanilla picks, and this holds every other mod's hand tools
 * to the same rule, whatever tier they claim.
 */
public final class OreLadder {
    private OreLadder() {}

    public static void register(IEventBus bus) {
        bus.addListener(OreLadder::onHarvestCheck);
        bus.addListener(OreLadder::onLeftClick);
    }

    /** The message key for what this block still needs from this tool, or null when the tool will do. */
    public static String missing(BlockState state, ItemStack tool) {
        if (state.is(OreGear.NEEDS_VIGILITE_TOOL) && !tool.is(OreGear.VIGILITE_GRADE_TOOLS)) return "message.allclear.ladder.vigilite";
        if (state.is(OreGear.NEEDS_CRADLIUM_TOOL) && !tool.is(OreGear.CRADLIUM_GRADE_TOOLS)) return "message.allclear.ladder.cradlium";
        return null;
    }

    private static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        if (missing(event.getTargetBlock(), event.getEntity().getMainHandItem()) != null) event.setCanHarvest(false);
    }

    /** Say why, the moment the player starts on an ore the tool in hand can't take. */
    private static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (!(player instanceof ServerPlayer sp) || sp.getAbilities().instabuild) return;
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        String key = missing(event.getLevel().getBlockState(event.getPos()), sp.getMainHandItem());
        if (key != null) sp.displayClientMessage(Component.translatable(key), true);
    }
}

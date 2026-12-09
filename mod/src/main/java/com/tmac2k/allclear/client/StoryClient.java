package com.tmac2k.allclear.client;

import com.tmac2k.allclear.story.StoryGates;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Client side of the story layer: locked-item tooltips, and hiding HUD that belongs to a later chapter. */
public final class StoryClient {
    private StoryClient() {}

    /** Ars Nouveau's mana bar: the Accord, which opens in chapter 5. Until then there's no mana to show. */
    private static final ResourceLocation ARS_MANA = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "mana_hud");
    private static final int ACCORD_CHAPTER = 5;

    public static void register(IEventBus modBus, IEventBus gameBus) {
        gameBus.addListener(StoryClient::onTooltip);
        gameBus.addListener(StoryClient::onLayer);
    }

    private static void onTooltip(ItemTooltipEvent event) {
        // A one-line hint for the Pilgrim's own kit (item.allclear.<id>.hint or block.allclear.<id>.hint).
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (id.getNamespace().equals("allclear")) {
            for (String kind : new String[] {"item", "block"}) {
                String key = kind + ".allclear." + id.getPath() + ".hint";
                if (net.minecraft.client.resources.language.I18n.exists(key)) {
                    event.getToolTip().add(1, Component.translatable(key).withStyle(ChatFormatting.GRAY));
                    break;
                }
            }
        }
        // D6: STEWARD's work in it, carried from the bribe to whatever was crafted from it.
        if (event.getItemStack().getOrDefault(com.tmac2k.allclear.registry.ModComponents.STEWARD_MADE.get(), 0) > 0)
            event.getToolTip().add(1, Component.translatable("tooltip.allclear.steward_made").withStyle(ChatFormatting.AQUA));
        // D7: what the full set does.
        if (event.getItemStack().getItem() instanceof net.minecraft.world.item.ArmorItem) {
            int set = com.tmac2k.allclear.story.SuitGates.pieceTier(event.getItemStack().getItem());
            if (set > 0) event.getToolTip().add(1, Component.translatable("tooltip.allclear.set." + new String[] {"", "cradle", "vigil", "sovereign"}[set]).withStyle(ChatFormatting.DARK_AQUA));
        }
        int required = StoryGates.chapterFor(event.getItemStack());
        if (required <= 0 || event.getEntity() == null || !StoryGates.locked(event.getEntity(), required)) return;
        event.getToolTip().add(1, Component.translatable("tooltip.allclear.gate.locked", StoryGates.gateLabel(required))
                .withStyle(ChatFormatting.GOLD));
    }

    private static void onLayer(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(ARS_MANA) && StoryGates.clientChapter() < ACCORD_CHAPTER) event.setCanceled(true);
    }
}

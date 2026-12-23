package com.tmac2k.allclear.registry;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundOpenBookPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * CANOPY's one item: the spool case (Line of Sight, slice E). It holds three message spools from the Archive and
 * plays them back as pages. Which spools are in it is written on the case itself, so it can be handed on.
 */
public final class CanopyItems {
    private CanopyItems() {}

    public static final int SPOOLS = 8, HOLDS = 3;
    /** Pages in each spool's letter (lang keys {@code spool.allclear.<n>.p<k>}). */
    public static final int[] PAGES = {3, 3, 3, 3, 3, 3, 4, 3};
    static final String MASK = "allclear_spools", FIRST = "allclear_first", DELIVERED = "allclear_delivered";

    public static final DeferredItem<Item> SPOOL_CASE = ModItems.ITEMS.register("spool_case", () -> new Item(new Item.Properties().stacksTo(1)) {
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack held = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                if (mask(held) == 0) sp.displayClientMessage(Component.translatable("message.allclear.spool_case.empty"), true);
                else {
                    write(held);
                    sp.connection.send(new ClientboundOpenBookPacket(hand));
                }
            }
            return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            int mask = mask(stack);
            if (mask == 0) lines.add(Component.translatable("tooltip.allclear.spool_case.empty").withStyle(net.minecraft.ChatFormatting.GRAY));
            for (int i = 0; i < SPOOLS; i++)
                if ((mask >> i & 1) != 0) lines.add(Component.translatable("spool.allclear." + (i + 1) + ".title").withStyle(net.minecraft.ChatFormatting.AQUA));
            if ((mask & 31) != 0) lines.add(Component.translatable("tooltip.allclear.spool_case.hand").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    });

    /** Called from the mod's constructor so the item is registered with the rest. */
    public static void init() {}

    /** Which spools a case holds: bit n for spool n. */
    public static int mask(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getInt(MASK);
    }

    /** A case holding these spools, its pages written. */
    public static ItemStack caseOf(int mask, String first, boolean delivered) {
        ItemStack stack = new ItemStack(SPOOL_CASE.get());
        set(stack, mask, first, delivered);
        return stack;
    }

    /** {@code first}: what its owner told Marian the first time ("hopeful", "wary" or "alarm"), which is what spool 8 holds. {@code delivered}: STEWARD kept its word about spool 6. */
    public static void set(ItemStack stack, int mask, String first, boolean delivered) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, (CompoundTag tag) -> {
            tag.putInt(MASK, mask);
            tag.putString(FIRST, first);
            tag.putBoolean(DELIVERED, delivered);
        });
        write(stack);
    }

    /** The archive's label for a spool: yours says so once it has been delivered. */
    public static Component filed(int spool, boolean delivered) {
        return Component.translatable("spool.allclear." + (spool + 1) + ".filed" + (spool == 5 && delivered ? ".delivered" : ""));
    }

    /** One spool's letter, a page at a time. */
    public static List<Component> letter(int spool, String first) {
        List<Component> pages = new ArrayList<>();
        String own = spool == 7 && (first.equals("wary") || first.equals("alarm")) ? "." + first : "";
        for (int k = 1; k <= PAGES[spool]; k++) pages.add(Component.translatable("spool.allclear." + (spool + 1) + ".p" + k + (k == 1 ? own : "")));
        return pages;
    }

    /** Writes the case's pages from the spools in it: a label page for each, then its letter. */
    private static void write(ItemStack stack) {
        int mask = mask(stack);
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        String first = data == null ? "" : data.copyTag().getString(FIRST);
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 0; i < SPOOLS; i++) {
            if ((mask >> i & 1) == 0) continue;
            pages.add(Filterable.passThrough(Component.translatable("spool.allclear.label", Component.translatable("spool.allclear." + (i + 1) + ".title"),
                    filed(i, data != null && data.copyTag().getBoolean(DELIVERED)))));
            for (Component page : letter(i, first)) pages.add(Filterable.passThrough(page));
        }
        if (pages.isEmpty()) stack.remove(DataComponents.WRITTEN_BOOK_CONTENT);
        else stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Spool case"), "CANOPY Message Archive", 0, pages, true));
    }
}

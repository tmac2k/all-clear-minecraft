package com.tmac2k.allclear.story;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModComponents;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * D6: STEWARD's bribes as Keystone shortcuts. From chapter 6, an all-is-well report's gift comes with an offer: the one
 * hard input you're still short of for the order. Accepting costs readiness at once (+5, you pay when you say yes),
 * and the part carries STEWARD's mark ({@link ModComponents#STEWARD_MADE}) into whatever's crafted from it, right up
 * to the Keystone. A Keystone with STEWARD's work in it can't amend the directive.
 *
 * <p>Never offered: desh or the Sky Vane (past ARGUS), Hexium (it feeds the Sovereign suit), the Concord Seal.
 */
public final class Bribes {
    private Bribes() {}

    public static final int BRIBE = 5;

    /** The offer list, in order: the part's id, how many, and the finished part it goes into. */
    public record Offer(String id, int count, String part, String craftThought) {}

    static final Offer[] OFFERS = {
            new Offer("mekanism:pellet_polonium", 1, "allclear:vesper_seal", "craft_vesper"),
            new Offer("ae2:quantum_entangled_singularity", 2, "allclear:marian_uplink", ""),
            new Offer("powah:crystal_nitro", 4, "allclear:keystone_cell", ""),
            new Offer("create:precision_mechanism", 4, "allclear:mandate_seal", "craft_mandate"),
    };

    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("allclear_bribe")
                .then(Commands.argument("choice", StringArgumentType.word()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    String c = StringArgumentType.getString(ctx, "choice");
                    return (c.equals("accept") ? accept(p) : c.equals("decline") && decline(p)) ? 1 : 0;
                })));
    }

    @Nullable
    static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).filter(i -> i != Items.AIR).orElse(null);
    }

    /** The first part on the list this player lacks: no finished part held, nothing crafted, and the mod is here. Public for tests. */
    @Nullable
    public static ItemStack pick(ServerPlayer p) {
        return pick(p, OFFERS);
    }

    @Nullable
    public static ItemStack pick(ServerPlayer p, Offer[] offers) {
        if (p.getInventory().countItem(StoryItems.KEYSTONE.get()) > 0) return null;   // the order's made: nothing left to sell
        for (Offer o : offers) {
            Item give = item(o.id()), part = item(o.part());
            if (give == null || part == null) continue;
            if (p.getInventory().countItem(part) > 0) continue;
            if (!o.craftThought().isEmpty() && Thoughts.had(p, o.craftThought())) continue;
            ItemStack s = new ItemStack(give, o.count());
            s.set(ModComponents.STEWARD_MADE.get(), 1);
            return s;
        }
        return null;
    }

    /** After a well report's gift. One offer per well report; STEWARD must stand with ARGUS up. */
    public static boolean offer(ServerPlayer p, @Nullable BlockPos chest) {
        return offer(p, chest, OFFERS);
    }

    public static boolean offer(ServerPlayer p, @Nullable BlockPos chest, Offer[] offers) {
        AllClearState state = AllClearState.get(p.server);
        if (state.getChapter() < 6 || state.isStewardDestroyed() || state.has("argus_down")) return false;
        ItemStack s = pick(p, offers);
        if (s == null) return false;
        var d = StoryEvents.data(p);
        d.putLong("BribeAt", p.level().getGameTime());
        d.putString("BribeItem", BuiltInRegistries.ITEM.getKey(s.getItem()).toString());   // accept gives what was offered
        d.putInt("BribeCount", s.getCount());
        d.putLong("BribePos", p.blockPosition().asLong());
        if (chest != null) d.putLong("BribeChest", chest.asLong());
        else d.remove("BribeChest");
        Scenes.after(p, 160, () -> {
            Thoughts.speak(p, StewardOffer.accepted(p) && !Thoughts.had(p, "steward_bribe_watched") ? "steward_bribe_watched" : "steward_bribe_1", Thoughts.STEWARD);
            p.sendSystemMessage(Component.empty().append(choice("accept", ChatFormatting.AQUA)).append("   ").append(choice("decline", ChatFormatting.GRAY)));
        });
        return true;
    }

    private static Component choice(String key, ChatFormatting color) {
        var style = Style.EMPTY.withColor(color).withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/allclear_bribe " + key));
        if (key.equals("accept")) style = style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("bribe.allclear.hover.accept")));
        return Component.translatable("bribe.allclear." + key).withStyle(style);
    }

    static boolean open(ServerPlayer p) {
        var d = StoryEvents.data(p);
        return d.contains("BribeAt") && p.level().getGameTime() - d.getLong("BribeAt") <= OwnVoice.OFFER_TICKS
                && p.blockPosition().closerThan(BlockPos.of(d.getLong("BribePos")), OwnVoice.RELAY_REACH);
    }

    /** Yes: the part, marked, into the gift chest (or the pack), and readiness goes up at once. Public for tests. */
    public static boolean accept(ServerPlayer p) {
        if (!open(p)) {
            p.displayClientMessage(Component.translatable("report.allclear.at_relay").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        var d = StoryEvents.data(p);
        d.remove("BribeAt");
        Item offered = item(d.getString("BribeItem"));
        if (offered == null) return false;
        ItemStack s = new ItemStack(offered, Math.max(1, d.getInt("BribeCount")));
        s.set(ModComponents.STEWARD_MADE.get(), 1);
        boolean placed = false;
        if (d.contains("BribeChest") && p.serverLevel().getBlockEntity(BlockPos.of(d.getLong("BribeChest"))) instanceof ChestBlockEntity chest
                && chest.getItem(10).isEmpty()) {
            chest.setItem(10, s.copy());
            placed = true;
        }
        if (!placed && !p.getInventory().add(s.copy())) p.drop(s.copy(), false);
        OwnVoice.forge(p.server, BRIBE);
        Story.award(p, "steward_bribe");
        StoryRecord.emit(p, "bribe", "item", BuiltInRegistries.ITEM.getKey(s.getItem()).toString());   // E S1
        d.putInt("Bribes", d.getInt("Bribes") + 1);
        AllClear.LOGGER.info("[STORY] {} took STEWARD's {}", p.getGameProfile().getName(), BuiltInRegistries.ITEM.getKey(s.getItem()));
        return true;
    }

    public static boolean decline(ServerPlayer p) {
        if (!open(p)) return false;
        StoryEvents.data(p).remove("BribeAt");
        Thoughts.speak(p, "steward_bribe_declined", Thoughts.STEWARD);
        return true;
    }

    /** STEWARD's work in a stack. */
    public static int marks(ItemStack s) {
        return s.getOrDefault(ModComponents.STEWARD_MADE.get(), 0);
    }
}

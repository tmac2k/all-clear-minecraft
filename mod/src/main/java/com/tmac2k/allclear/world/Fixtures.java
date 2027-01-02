package com.tmac2k.allclear.world;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.port.PortProtection;
import com.tmac2k.allclear.sky.Canopy;
import com.tmac2k.allclear.sky.Ship;
import com.tmac2k.allclear.story.FacilityDefenses;
import com.tmac2k.allclear.story.FacilityHardware;
import com.tmac2k.allclear.story.Horizon;
import com.tmac2k.allclear.story.Monolith;
import com.tmac2k.allclear.story.TutorialRelay;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * What is bolted down stays bolted down, whatever is used on it. Each site refuses a block being broken; but a wrench
 * used while sneaking takes a machine up without breaking it, and only Create's own blocks ask first. Mekanism, Powah,
 * AE2 and Refined Storage don't, nor does Create's wrench for the buttons, levers and lamps it can pick up. So the
 * wrench is refused here, before any of them hears of it, by the same rules that refuse a pickaxe.
 */
public final class Fixtures {
    private Fixtures() {}

    private static final List<TagKey<Item>> WRENCHES = List.of(
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench")),
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "wrenches")));
    /** Not wrenches, but they pack a machine up or swap it for another, sneaking or not. */
    public static final TagKey<Item> TAKES_MACHINES = TagKey.create(Registries.ITEM, AllClear.id("takes_machines"));

    public static boolean fromAnotherMod(BlockState s) {
        String ns = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace();
        return !ns.equals("minecraft") && !ns.equals(AllClear.MODID);
    }

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, Fixtures::onUse);
        bus.addListener(Fixtures::onTick);
        bus.addListener((ServerStoppedEvent e) -> RESEND.clear());
    }

    /** Whether one of our sites keeps the block here from this player. The sites' own rules, asked without side effects. */
    public static boolean kept(ServerLevel level, BlockPos pos, Player who) {
        if (who.isCreative() && who.hasPermissions(2)) return false;                // operators building
        BlockState state = level.getBlockState(pos);
        if (!PortProtection.mayBreak(level, pos, state, who)) return true;
        if (level.dimension() == Level.OVERWORLD) {
            if (Ship.keeps(level, pos) || Canopy.keeps(level, pos)) return true;
            Net.Data net = Net.Data.get(level);
            if (Net.guarded(net, pos) || Net.plant(level, net, pos)) return true;
            if (Horizon.kept(Horizon.data(level), pos)) return true;
        }
        if (who.isCreative()) return false;                                        // the Facility's locks let any creative player through
        return Monolith.guarded(level, pos) || Monolith.held(level, pos) || FacilityHardware.guarded(level, pos, state) || TutorialRelay.sealedAt(level, pos)
                || level.dimension() == Level.OVERWORLD && FacilityDefenses.guarded(level, pos);
    }

    /** Whether this item, used this way on this block, could take it up. */
    private static boolean takes(ItemStack held, Player who, BlockState state) {
        if (held.is(TAKES_MACHINES)) return true;
        if (!who.isShiftKeyDown() && !who.isCrouching() || WRENCHES.stream().noneMatch(held::is)) return false;
        // Mekanism's configurator, set to anything but its wrench, only changes a Mekanism machine's sides.
        return !(BuiltInRegistries.ITEM.getKey(held.getItem()).toString().equals("mekanism:configurator")
                && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().startsWith("mekanism")
                && !held.canPerformAction(ItemAbility.get("wrench_dismantle")));
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        if (!takes(event.getItemStack(), event.getEntity(), level.getBlockState(pos)) || !kept(level, pos, event.getEntity())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (event.getEntity() instanceof ServerPlayer p) {
            tell(p);
            // The player's own game may already have taken the block away: show it again, with what is in it, once that settles.
            if (p.connection != null) RESEND.add(new Resend(p, level, pos.immutable(), level.getServer().getTickCount() + 3));
        }
    }

    /** Says why it won't come up. */
    public static void tell(Player p) {
        p.displayClientMessage(Component.translatable("message.allclear.bolted_down").withStyle(ChatFormatting.GRAY), true);
    }

    private record Resend(ServerPlayer to, ServerLevel level, BlockPos pos, int at) {}

    private static final List<Resend> RESEND = new ArrayList<>();

    private static void onTick(ServerTickEvent.Post event) {
        if (RESEND.isEmpty()) return;
        int now = event.getServer().getTickCount();
        RESEND.removeIf(r -> {
            if (now < r.at) return false;
            if (!r.to.hasDisconnected() && r.to.level() == r.level && r.level.isLoaded(r.pos)) {
                r.to.connection.send(new ClientboundBlockUpdatePacket(r.level, r.pos));
                BlockEntity be = r.level.getBlockEntity(r.pos);
                var data = be == null ? null : be.getUpdatePacket();
                if (data != null) r.to.connection.send(data);
            }
            return true;
        });
    }
}

package com.tmac2k.allclear.story;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.world.AllClearState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Mod gates (game plan 0.6): items, blocks and dimensions from a mod stay locked until the story
 * reaches the chapter that opens them. A locked item can be held and crafted but not placed, used or
 * swung, and its tooltip names the chapter, so nothing is ever locked without saying why.
 *
 * <p>Gates are data: {@code data/<ns>/allclear_gates/*.json}, each
 * <pre>{ "chapter": 3, "mods": ["oritech", ...], "items": ["modid:item", ...], "open": ["modid:item", ...] }</pre>
 * {@code mods} locks every id in those namespaces, {@code items} locks single ids, and {@code open}
 * exempts single ids (chapter 0). Single ids win over namespaces. Creative players are never gated.
 */
public final class StoryGates {
    private StoryGates() {}

    /** Synced to clients (for tooltips). On the integrated server both sides share these maps. */
    private static volatile Map<String, Integer> byNamespace = Map.of();
    private static volatile Map<String, Integer> byId = Map.of();
    /** The client's copy of the world's chapter (set by {@link StoryNetwork}). */
    private static volatile int clientChapter = 0;

    private static final Map<UUID, Long> lastMessage = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(StoryGates::onReloadListeners);
        bus.addListener(StoryGates::onDatapackSync);
        bus.addListener(StoryGates::onPlace);
        bus.addListener(StoryGates::onRightClickItem);
        bus.addListener(StoryGates::onRightClickBlock);
        bus.addListener(StoryGates::onEntityInteract);
        bus.addListener(StoryGates::onAttack);
        bus.addListener(StoryGates::onBreakSpeed);
        bus.addListener(StoryGates::onTravel);
        bus.addListener(StoryGates::onEquip);
    }

    // ---------------------------------------------------------------- the table

    /** The chapter that opens this id (0 = always open). */
    public static int chapterFor(ResourceLocation id) {
        Integer single = byId.get(id.toString());
        if (single != null) return single;
        return byNamespace.getOrDefault(id.getNamespace(), 0);
    }

    public static int chapterFor(ItemStack stack) {
        return stack.isEmpty() ? 0 : chapterFor(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static int chapterFor(BlockState state) {
        return chapterFor(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    public static Map<String, Integer> namespaces() {
        return byNamespace;
    }

    public static Map<String, Integer> ids() {
        return byId;
    }

    /** Client side: replace the table and chapter with what the server sent. */
    public static void acceptSync(int chapter, Map<String, Integer> namespaces, Map<String, Integer> ids) {
        clientChapter = chapter;
        byNamespace = Map.copyOf(namespaces);
        byId = Map.copyOf(ids);
        Runnable hook = onClientSync;
        if (hook != null) hook.run();
    }

    /** Run after each client sync (the JEI plugin hides and shows locked items). */
    public static volatile Runnable onClientSync;

    public static int clientChapter() {
        return clientChapter;
    }

    /** True when this player can't use something that opens in {@code required}. */
    public static boolean locked(Player player, int required) {
        if (required <= 0 || player.getAbilities().instabuild || player.isSpectator()) return false;
        // E S2: the open toolbox takes the mod locks off; places (space, the Aether) and the MekaSuit still wait.
        if (!player.level().isClientSide && required < TOOLBOX_KEEPS && AllClearState.get(player.level()).isToolbox()) return false;
        int chapter = player.level().isClientSide ? clientChapter : AllClearState.get(player.level()).getChapter();
        return chapter < required;
    }

    /** "Chapter 6": what a lock says, so a locked item never spoils a later chapter's title. */
    public static Component gateLabel(int chapter) {
        return Component.translatable("story.allclear.gate.chapter", bookChapter(chapter), bookPart(chapter));
    }

    /** First milestone of each of the book's four story chapters: 0-2 Stranded, 3-5 Keystone, 6 Line of Sight, 7-9 All Clear. */
    private static final int[] BOOK_STARTS = {0, 3, 6, 7};

    /** The book chapter (1-4) a story milestone (0-9) belongs to. */
    public static int bookChapter(int milestone) {
        int book = 1;
        for (int k = 1; k < BOOK_STARTS.length; k++) if (milestone >= BOOK_STARTS[k]) book = k + 1;
        return book;
    }

    /** Which part of its book chapter a milestone is (1 up); Mission Brief and Wake are both part 1. */
    public static int bookPart(int milestone) {
        int start = BOOK_STARTS[bookChapter(milestone) - 1];
        return Math.max(1, milestone - start + (start == 0 ? 0 : 1));
    }

    /** "Chapter 3: Dig In". */
    public static Component chapterName(int chapter) {
        return Component.translatable("story.allclear.chapter." + chapter);
    }

    // ---------------------------------------------------------------- loading

    private static void onReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new Loader());
    }

    private static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new com.google.gson.Gson(), "allclear_gates");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<String, Integer> ns = new HashMap<>(), ids = new HashMap<>();
            files.forEach((file, json) -> {
                try {
                    JsonObject o = GsonHelper.convertToJsonObject(json, file.toString());
                    int chapter = GsonHelper.getAsInt(o, "chapter");
                    for (JsonElement e : GsonHelper.getAsJsonArray(o, "mods", new com.google.gson.JsonArray())) ns.merge(e.getAsString(), chapter, Math::max);
                    for (JsonElement e : GsonHelper.getAsJsonArray(o, "items", new com.google.gson.JsonArray())) ids.merge(e.getAsString(), chapter, Math::max);
                    for (JsonElement e : GsonHelper.getAsJsonArray(o, "open", new com.google.gson.JsonArray())) ids.put(e.getAsString(), 0);
                } catch (RuntimeException e) {
                    AllClear.LOGGER.error("Bad gate file {}: {}", file, e.getMessage());
                }
            });
            byNamespace = Map.copyOf(ns);
            byId = Map.copyOf(ids);
            AllClear.LOGGER.info("[STORY] {} gated mods, {} single gates", ns.size(), ids.size());
        }
    }

    private static void onDatapackSync(OnDatapackSyncEvent event) {
        event.getRelevantPlayers().forEach(StoryGates::sync);
    }

    /** Sends the gate table and the chapter to one player. */
    public static void sync(ServerPlayer player) {
        AllClearState st = AllClearState.get(player.level());
        StoryNetwork.sendGates(player, st.getChapter(), st.isToolbox() ? open(byNamespace) : byNamespace, st.isToolbox() ? open(byId) : byId);
    }

    /** E S2: chapters the open toolbox never opens (8: space and the Aether; 9: the MekaSuit). */
    public static final int TOOLBOX_KEEPS = 8;

    /** The gate table as an open-toolbox client sees it: everything before {@link #TOOLBOX_KEEPS} unlocked. */
    static java.util.Map<String, Integer> open(java.util.Map<String, Integer> gates) {
        java.util.Map<String, Integer> out = new java.util.HashMap<>();
        gates.forEach((k, v) -> { if (v >= TOOLBOX_KEEPS) out.put(k, v); });
        return out;
    }

    public static void syncAll(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(StoryGates::sync);
    }

    // ---------------------------------------------------------------- enforcement

    private static boolean deny(Player player, int required) {
        if (!locked(player, required)) return false;
        if (player instanceof ServerPlayer sp) {
            long now = sp.level().getGameTime();
            Long last = lastMessage.get(sp.getUUID());
            if (last == null || now - last > 40) {
                lastMessage.put(sp.getUUID(), now);
                sp.displayClientMessage(Component.translatable("message.allclear.gate.locked", gateLabel(required))
                        .withStyle(net.minecraft.ChatFormatting.GOLD), true);
            }
        }
        return true;
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        int required = chapterFor(event.getPlacedBlock());
        if (event.getEntity() instanceof Player player) {
            if (deny(player, required)) event.setCanceled(true);
        } else if (required > 0 && event.getLevel() instanceof net.minecraft.server.level.ServerLevel sl && AllClearState.get(sl).getChapter() < required) {
            // Schematicannons, deployers, dispensers, contraptions: a locked block can't be placed by machine either.
            event.setCanceled(true);
        }
    }

    /** Locked armour or a locked jetpack can't be worn: it goes back in the pack. */
    private static void onEquip(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getSlot().isArmor()) return;
        var stack = event.getTo();
        if (stack.isEmpty() || !deny(player, chapterFor(stack))) return;
        player.setItemSlot(event.getSlot(), net.minecraft.world.item.ItemStack.EMPTY);
        if (!player.getInventory().add(stack.copy())) player.drop(stack.copy(), false);
    }

    private static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (deny(event.getEntity(), chapterFor(event.getItemStack()))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (deny(player, chapterFor(event.getLevel().getBlockState(event.getPos())))) {
            event.setUseBlock(TriState.FALSE);
        }
        if (locked(player, chapterFor(event.getItemStack()))) {
            event.setUseItem(TriState.FALSE);
            deny(player, chapterFor(event.getItemStack()));
        }
    }

    private static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (deny(event.getEntity(), chapterFor(event.getItemStack()))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static void onAttack(AttackEntityEvent event) {
        if (deny(event.getEntity(), chapterFor(event.getEntity().getMainHandItem()))) event.setCanceled(true);
    }

    /** A locked tool digs no faster than a bare hand. */
    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (locked(player, chapterFor(player.getMainHandItem()))) event.setNewSpeed(Math.min(event.getNewSpeed(), 1.0F));
    }

    private static void onTravel(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof Player player && deny(player, chapterFor(event.getDimension().location()))) {
            event.setCanceled(true);
        }
    }
}

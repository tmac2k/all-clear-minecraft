package com.tmac2k.allclear.port;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.Thoughts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * What Earth is for: the colony asks for things only Earth has, in bulk lots, and pays in things only
 * Mars has. The board lists the open requests; the hatch takes deliveries.
 *
 * <ul>
 *   <li>Up to {@link #MAX_OPEN} requests are open per world. A batch of three is posted when the port is
 *       first visited, and another every {@link #BATCH_TICKS} of game time while there is room. They never
 *       expire, and a part-filled lot keeps what it has.</li>
 *   <li>The hatch takes the held stack toward any open request that wants it (empty-handed: everything
 *       matching in the inventory). When a lot fills, whoever delivered most of it is paid (owed, if they're away),
 *       and the colony's ledger counts one.</li>
 *   <li>The ledger adds to the port in five stages ({@link PortSite#STAGE_AT}); everyone who delivered
 *       toward a lot that filled during the stage shares the stage pay.</li>
 *   <li>Sharing: with more than one player online, nobody finishes all three lots of a batch.</li>
 *   <li>After the launch the hatch still takes lots ("stored for return"), on automatic.</li>
 * </ul>
 */
public final class PortLedger {
    private PortLedger() {}

    public static final int MAX_OPEN = 12, BATCH = 3;
    public static final long BATCH_TICKS = 24000L;
    /** How long after a bare-handed look at the hatch a second press sends everything on the list. */
    static final long SEND_ALL_TICKS = 200L;
    /** Lots a bare-handed send-all leaves alone (fun review backlog 11): what everyone carries by accident. Hand them over on purpose. */
    static final java.util.Set<String> ON_PURPOSE = java.util.Set.of("dirt", "seeds", "saplings");

    /** One kind of lot. {@code what} is an item id, or a tag with a leading '#'. Pay is "item_id count" lines. */
    public record Lot(String key, String what, int need, String... pay) {}

    /**
     * The colony's list, in the order it asks. Pay is Mars-side only: rocket fuel, ostrum, ice shards,
     * Marian panels and warm-white strips, always worth less than an hour of picking would bring.
     */
    public static final List<Lot> POOL = List.of(
            new Lot("saplings", "#minecraft:saplings", 64, "ad_astra:fuel_bucket 2", "allclear:light_strip_warm_white 16"),
            new Lot("bread", "minecraft:bread", 256, "ad_astra:fuel_bucket 2", "ad_astra:ice_shard 16"),
            new Lot("cradlium", "allclear:cradlium_ingot", 64, "ad_astra:ostrum_ingot 6", "allclear:hull_plate 32"),
            new Lot("water", "minecraft:water_bucket", 16, "ad_astra:ice_shard 32", "ad_astra:fuel_bucket 1"),
            new Lot("bone_meal", "minecraft:bone_meal", 128, "allclear:hull_plate 32", "ad_astra:ice_shard 8"),
            new Lot("glass", "minecraft:glass", 128, "allclear:light_strip_warm_white 24", "ad_astra:fuel_bucket 1"),
            new Lot("vigilite", "allclear:vigilite_shard", 128, "ad_astra:ostrum_ingot 8", "ad_astra:fuel_bucket 2"),
            new Lot("seeds", "minecraft:wheat_seeds", 128, "ad_astra:ice_shard 16", "allclear:hull_plate 16"),
            new Lot("logs", "#minecraft:logs", 256, "ad_astra:fuel_bucket 2", "allclear:hull_plate 48"),
            new Lot("concord", "allclear:concord_ingot", 16, "ad_astra:ostrum_ingot 12", "ad_astra:fuel_bucket 3"),
            new Lot("wool", "#minecraft:wool", 64, "allclear:light_strip_warm_white 16", "ad_astra:ice_shard 8"),
            new Lot("iron", "minecraft:iron_ingot", 128, "ad_astra:ostrum_ingot 4", "allclear:hull_plate 32"),
            new Lot("dirt", "minecraft:dirt", 256, "ad_astra:ice_shard 16", "ad_astra:fuel_bucket 1"),
            new Lot("honey", "minecraft:honey_bottle", 16, "ad_astra:ostrum_ingot 4", "allclear:light_strip_warm_white 16"),
            new Lot("books", "minecraft:book", 32, "ad_astra:ostrum_ingot 4", "ad_astra:ice_shard 16"),
            new Lot("copper", "minecraft:copper_ingot", 128, "ad_astra:fuel_bucket 2", "allclear:hull_plate 32"));

    /** What each contributor gets when the ledger reaches a stage (1 to 5). */
    static final String[][] STAGE_PAY = {
            {"ad_astra:fuel_bucket 3", "allclear:light_strip_warm_white 32"},
            {"ad_astra:ostrum_ingot 8", "allclear:hull_plate 64"},
            {"ad_astra:fuel_bucket 4", "ad_astra:ostrum_ingot 8"},
            {"ad_astra:ostrum_ingot 16", "allclear:hull_plate 64"},
            {"ad_astra:fuel_bucket 6", "ad_astra:ostrum_ingot 24", "allclear:light_strip_warm_white 64"},
    };

    @Nullable
    public static Lot lot(String key) {
        for (Lot l : POOL) if (l.key().equals(key)) return l;
        return null;
    }

    static boolean takes(Lot lot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (lot.what().startsWith("#")) {
            return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(lot.what().substring(1))));
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(lot.what());
    }

    // ---------------------------------------------------------------- posting

    /** Once a second: a new batch when it's time and there's room. Nothing is posted before the first visit. */
    static void tick(ServerLevel level, PortData d) {
        if (d.nextRequests() < 0) return;
        long now = level.getServer().overworld().getGameTime();
        if (now < d.nextRequests()) return;
        d.setNextRequests(now + BATCH_TICKS);
        post(d);
    }

    /** The first batch goes up when someone first reads the board or uses the hatch. */
    static void open(MinecraftServer server, PortData d) {
        if (d.nextRequests() >= 0) return;
        d.setNextRequests(server.overworld().getGameTime() + BATCH_TICKS);
        post(d);
    }

    /** Posts a batch of three (fewer if the board is nearly full); skips kinds that are already open. */
    public static void post(PortData d) {
        if (d.requests().size() + BATCH > MAX_OPEN) return;
        d.nextBatch();
        int posted = 0;
        for (int tries = 0; posted < BATCH && tries < POOL.size(); tries++) {
            Lot lot = POOL.get(Math.floorMod(d.takePoolIndex(), POOL.size()));
            boolean open = d.requests().stream().anyMatch(r -> r.key.equals(lot.key()));
            // A lot whose item doesn't exist in this game (a missing mod) is never asked for.
            if (open || !lot.what().startsWith("#") && PortTalk.item(lot.what()) == null) continue;
            // The first list is a quarter the size: nobody knew to pack for it.
            d.addRequest(lot.key(), d.batch() == 1 ? Math.max(1, lot.need() / 4) : lot.need());
            posted++;
        }
    }

    // ---------------------------------------------------------------- the board

    public static void board(ServerPlayer p) {
        PortData d = PortData.get(p.server);
        AT_PORT.put(p.getUUID(), p.server.overworld().getGameTime());
        open(p.server, d);
        int state = PortState.state(p.server);
        p.sendSystemMessage(Component.translatable("message.allclear.port.board.header." + header(p, state)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (d.requests().isEmpty()) Port.tell(p, "board.none");
        for (PortData.Request r : d.requests()) {
            Lot lot = lot(r.key);
            if (lot == null) continue;
            int mine = r.by.getOrDefault(p.getUUID(), 0);
            MutableComponent line = Component.translatable("message.allclear.port.board.line",
                    Component.translatable("message.allclear.port.lot." + r.key), r.have, r.need);
            if (mine > 0) line.append(Component.translatable("message.allclear.port.board.mine", mine));
            p.sendSystemMessage(line.withStyle(r.have > 0 ? ChatFormatting.YELLOW : ChatFormatting.WHITE));
            MutableComponent pays = Component.empty();
            for (String pay : lot.pay()) {
                if (!pays.getSiblings().isEmpty()) pays.append(", ");
                pays.append(describe(pay));
            }
            p.sendSystemMessage(Component.translatable("message.allclear.port.board.pays", pays).withStyle(ChatFormatting.GRAY));
        }
        int stage = PortSite.stageFor(d.ledger());
        if (state == PortSite.LAUNCHED) Port.tell(p, "board.stored", d.ledger());
        else if (stage >= PortSite.STAGE_AT.length) Port.tell(p, "board.ledger_full", d.ledger());
        else Port.tell(p, "board.ledger", d.ledger(), PortSite.STAGE_AT[stage], Component.translatable("message.allclear.port.stage." + (stage + 1)));
        payOwed(p, d);
    }

    /** The board's first line: who the colony thinks this player is, by the state of the world and how their story ended. */
    static String header(ServerPlayer p, int state) {
        if (state == PortSite.LAUNCHED) return "launched";
        for (String e : com.tmac2k.allclear.story.Endings.ALL) if (Story.has(p, "ending_" + e)) return e;
        return state == PortSite.HOLDING ? "holding" : "prep";
    }

    // ---------------------------------------------------------------- the hatch

    /** Delivers the held stack toward the open requests; with an empty hand, every matching stack carried. */
    public static void deliver(ServerPlayer p) {
        PortData d = PortData.get(p.server);
        open(p.server, d);
        long now = p.level().getGameTime();
        CompoundTag hd = Port.data(p);
        boolean again = hd.contains("HatchAt") && now - hd.getLong("HatchAt") <= SEND_ALL_TICKS;
        // After an ending, a keepsake from Earth held in the hand goes to Noor, not to the vault's lots.
        if (PortEpilogue.letter(p, p.getMainHandItem())) return;   // C8: the Letter to Ana, before or after an ending
        if (PortEpilogue.keepsake(p, p.getMainHandItem())) return;
        if (p.getMainHandItem().isEmpty() && !again) {
            // A bare-handed look: the list, and how to send. Nothing is taken unasked; a second press sends it all.
            hd.putLong("HatchAt", now);
            board(p);
            Port.tell(p, "hatch.hint");
            return;
        }
        hd.remove("HatchAt");
        List<ItemStack> offered = new ArrayList<>();
        if (p.getMainHandItem().isEmpty()) offered.addAll(p.getInventory().items);
        else offered.add(p.getMainHandItem());
        int took = 0;
        boolean capped = false;
        for (ItemStack stack : offered) {
            if (stack.isEmpty()) continue;
            for (PortData.Request r : new ArrayList<>(d.requests())) {
                Lot lot = lot(r.key);
                if (lot == null || !takes(lot, stack) || stack.isEmpty()) continue;
                if (p.getMainHandItem().isEmpty() && ON_PURPOSE.contains(lot.key())) continue;   // only when held
                int room = r.need - r.have;
                // Sharing: with company online, nobody closes out a whole batch alone.
                // Whoever already filled two of a batch gives at most half of its third: the rest is for someone else.
                if (company(p, d) && d.batchDone(r.batch, p.getUUID()) >= BATCH - 1) {
                    room = Math.min(room, (r.need - 1) / 2 - r.by.getOrDefault(p.getUUID(), 0));
                    capped = true;
                }
                int n = Math.min(room, stack.getCount());
                if (n <= 0) continue;
                boolean bucket = stack.is(Items.WATER_BUCKET);
                stack.shrink(n);
                if (bucket) PortTalk.give(p, new ItemStack(Items.BUCKET, n));
                r.have += n;
                r.by.merge(p.getUUID(), n, Integer::sum);
                took += n;
                d.changed();
                if (r.have >= r.need) complete(p.server, d, r, lot);
            }
        }
        if (took == 0) {
            Port.tell(p, capped ? "hatch.share" : "hatch.nothing");
            return;
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.9F, 0.8F);
        Port.tell(p, "hatch.took", took);
        if (Story.award(p, "hatch_first")) Thoughts.think(p, "hatch_first");
    }

    /** Sharing applies when another crew member has been at the hatch or board in the last three days. */
    private static boolean company(ServerPlayer p, PortData d) {
        long now = p.server.overworld().getGameTime();
        AT_PORT.put(p.getUUID(), now);
        for (Map.Entry<UUID, Long> e : AT_PORT.entrySet())
            if (!e.getKey().equals(p.getUUID()) && now - e.getValue() < COMPANY_TICKS) return true;
        return false;
    }

    /** Who has used the hatch or board lately. Logging out doesn't make a crew of two a crew of one. */
    private static final Map<UUID, Long> AT_PORT = new java.util.HashMap<>();
    static final long COMPANY_TICKS = 72000L;

    static void forget() {
        AT_PORT.clear();
    }

    /** A lot is full: pay the top deliverer, count it, and see whether the ledger has reached a stage. */
    static void complete(MinecraftServer server, PortData d, PortData.Request r, Lot lot) {
        d.requests().remove(r);
        UUID top = null;
        int most = 0;
        for (Map.Entry<UUID, Integer> e : r.by.entrySet()) {
            if (e.getValue() > most) {
                most = e.getValue();
                top = e.getKey();
            }
            // Stage pay is for a real share of a lot, not one sapling through the hatch.
            if (e.getValue() >= Math.max(1, r.need / 4) && !d.stageContributors().contains(e.getKey())) d.stageContributors().add(e.getKey());
            if (server.getPlayerList().getPlayer(e.getKey()) != null) countDone(server, e.getKey());
            else d.owed(e.getKey()).add(CREDIT);   // story credit waits with the pay
        }
        if (top != null) {
            d.addBatchDone(r.batch, top);
            pay(server, d, top, lot.pay());
        }
        int before = PortSite.stageFor(d.ledger());
        d.addLedger();
        int after = PortSite.stageFor(d.ledger());
        AllClear.LOGGER.info("[PORT] lot filled: {} (ledger {}, stage {})", lot.key(), d.ledger(), after);
        Component name = Component.translatable("message.allclear.port.lot." + lot.key());
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (r.by.containsKey(p.getUUID())) Port.tell(p, "hatch.filled", name, d.ledger());
        if (after > before) {
            boolean launched = PortState.state(server) == PortSite.LAUNCHED;
            for (UUID who : d.stageContributors()) {
                pay(server, d, who, STAGE_PAY[after - 1]);
                ServerPlayer p = server.getPlayerList().getPlayer(who);
                if (p != null) Port.tell(p, launched ? "stage.stored" : "stage.reached", Component.translatable("message.allclear.port.stage." + after));
            }
            d.stageContributors().clear();
        }
        d.changed();
    }

    /** An owed line that is not pay: a filled lot to count for someone who was away. */
    private static final String CREDIT = "#lot";

    /** Story credit for a filled lot you delivered toward: the first, and the fifth. */
    private static void countDone(MinecraftServer server, UUID who) {
        ServerPlayer p = server.getPlayerList().getPlayer(who);
        if (p == null) return;
        CompoundTag pd = Port.data(p);
        int n = pd.getInt("LotsDone") + 1;
        pd.putInt("LotsDone", n);
        Story.award(p, "ledger_1");
        if (n >= 5) Story.award(p, "ledger_5");
    }

    /** Pays now if the player is online, else notes it for the next time they're in the room. */
    static void pay(MinecraftServer server, PortData d, UUID who, String... lines) {
        ServerPlayer p = server.getPlayerList().getPlayer(who);
        MutableComponent got = Component.empty();
        for (String line : lines) {
            if (p == null) {
                d.owed(who).add(line);
                continue;
            }
            if (!got.getSiblings().isEmpty()) got.append(", ");
            got.append(hand(p, line));
        }
        if (p != null && lines.length > 0) Port.tell(p, "hatch.paid", got);
        d.changed();
    }

    /** Anything the colony owes this player, handed over (at the board, the hatch, or on walking in). */
    static void payOwed(ServerPlayer p, PortData d) {
        if (!d.hasOwed(p.getUUID())) return;
        List<String> lines = d.owed(p.getUUID());
        for (String line : lines) {
            if (line.equals(CREDIT)) countDone(p.server, p.getUUID());
            else hand(p, line);
        }
        lines.clear();
        d.changed();
        Port.tell(p, "owed");
    }

    /** "item_id count" as the board shows it: "2 Fuel Bucket". */
    private static Component describe(String line) {
        int sp = line.lastIndexOf(' ');
        Item item = PortTalk.item(line.substring(0, sp));
        int count = Integer.parseInt(line.substring(sp + 1));
        if (item == null) {
            item = com.tmac2k.allclear.registry.ModBlocks.HULL_PLATE.get().asItem();
            count *= 4;
        }
        return Component.literal(count + " ").append(new ItemStack(item).getHoverName());
    }

    /** "item_id count" into the pack. An item this game doesn't have (no Ad Astra) is paid in Marian panels. */
    private static Component hand(ServerPlayer p, String line) {
        int sp = line.lastIndexOf(' ');
        Item item = PortTalk.item(line.substring(0, sp));
        int count = Integer.parseInt(line.substring(sp + 1));
        if (item == null) {
            item = com.tmac2k.allclear.registry.ModBlocks.HULL_PLATE.get().asItem();
            count *= 4;
        }
        Component what = Component.literal(count + " ").append(new ItemStack(item).getHoverName());
        while (count > 0) {
            int n = Math.min(count, item.getDefaultMaxStackSize());
            PortTalk.give(p, new ItemStack(item, n));
            count -= n;
        }
        return what;
    }
}

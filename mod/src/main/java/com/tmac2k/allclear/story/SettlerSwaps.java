package com.tmac2k.allclear.story;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tmac2k.allclear.AllClear;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * What the First Settlers swap (docs/first-settlers-spec.md section 6): goods for goods, because the instructions say
 * people exchange goods. No emeralds. Swaps are data, {@code data/<ns>/allclear_swaps/*.json}:
 * <pre>{ "swaps": [ { "want": {"item": "minecraft:bread", "count": 3}, "give": {"item": "minecraft:wheat_seeds", "count": 8} } ] }</pre>
 * A swap is left out, with a warning, if its item isn't in the game, if the story locks what it gives
 * ({@link StoryGates#chapterFor}) or it's a story item, ore or metal, or if what it gives is something another swap wants (no trading in circles).
 */
public final class SettlerSwaps {
    private SettlerSwaps() {}

    /** Uses of each swap, per settler, per day. */
    public static final int PER_DAY = 4;

    public record Swap(Item want, int wantCount, Item give, int giveCount) {}

    private static volatile List<Swap> loaded = List.of();

    public static void register(IEventBus bus) {
        bus.addListener((AddReloadListenerEvent e) -> e.addListener(new SimpleJsonResourceReloadListener(new Gson(), "allclear_swaps") {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                List<Swap> all = new ArrayList<>();
                files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(f -> all.addAll(read(f.getKey(), f.getValue())));
                loaded = List.copyOf(all);
                AllClear.LOGGER.info("[STORY] {} First Settler swaps loaded", all.size());
            }
        }));
    }

    static List<Swap> read(ResourceLocation file, JsonElement json) {
        List<Swap> out = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "swaps")) {
            JsonObject want = GsonHelper.getAsJsonObject(e.getAsJsonObject(), "want"), give = GsonHelper.getAsJsonObject(e.getAsJsonObject(), "give");
            Optional<Item> w = item(want), g = item(give);
            if (w.isEmpty() || g.isEmpty()) {
                AllClear.LOGGER.warn("[STORY] {}: a swap names an item that isn't in the game: {}", file, e);
                continue;
            }
            out.add(new Swap(w.get(), GsonHelper.getAsInt(want, "count", 1), g.get(), GsonHelper.getAsInt(give, "count", 1)));
        }
        return out;
    }

    private static Optional<Item> item(JsonObject o) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(GsonHelper.getAsString(o, "item"))).filter(i -> i != Items.AIR);
    }

    /** The swaps that may be offered, out of {@code all}. Public for the tests. */
    public static List<Swap> allowed(List<Swap> all) {
        Set<Item> wanted = new LinkedHashSet<>();
        all.forEach(s -> wanted.add(s.want()));
        List<Swap> out = new ArrayList<>();
        for (Swap s : all) {
            String why = refused(s.give());
            if (why == null && wanted.contains(s.give())) why = "another swap wants it";
            if (why == null) out.add(s);
            else if (WARNED.add(s)) AllClear.LOGGER.warn("[STORY] First Settler swap for {} left out: {}", s.give(), why);
        }
        return out;
    }

    /** Why villages can't hand this out (null if they can): it would skip part of the story, or be worth farming. */
    @javax.annotation.Nullable
    private static String refused(Item give) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(give);
        int gate = StoryGates.chapterFor(id);
        if (gate > 0) return "locked until chapter " + gate;
        if (id.getNamespace().equals(AllClear.MODID)) return "it's the story's own";
        ItemStack stack = new ItemStack(give);
        if (stack.is(Tags.Items.ORES) || stack.is(Tags.Items.RAW_MATERIALS) || stack.is(Tags.Items.INGOTS) || stack.is(Tags.Items.GEMS)
                || stack.is(Tags.Items.STORAGE_BLOCKS) || stack.is(Items.ENCHANTED_BOOK)) return "ore, metal, gems and enchanted books have to be found";
        return null;
    }

    private static final Set<Swap> WARNED = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    public static List<Swap> loaded() {
        return loaded;
    }

    /** The two or three swaps a settler makes, always the same for {@code seed}, each for something different. */
    public static MerchantOffers offers(long seed) {
        Random rnd = new Random(seed);
        List<Swap> pool = new ArrayList<>(allowed(loaded));
        java.util.Collections.shuffle(pool, rnd);
        MerchantOffers out = new MerchantOffers();
        Set<Item> used = new java.util.HashSet<>();
        int n = 2 + rnd.nextInt(2);
        for (Swap s : pool) {
            if (out.size() >= n) break;
            if (used.contains(s.want()) || used.contains(s.give())) continue;
            used.add(s.want());
            used.add(s.give());
            out.add(new MerchantOffer(new ItemCost(s.want(), s.wantCount()), new ItemStack(s.give(), s.giveCount()), PER_DAY, 0, 0F));
        }
        return out;
    }

    /** A clock for the village's own copy of its instructions. */
    public static MerchantOffer bookOffer() {
        return new MerchantOffer(new ItemCost(Items.CLOCK), FirstSettlers.book(), 1, 0, 0F);
    }
}

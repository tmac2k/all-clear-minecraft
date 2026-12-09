package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * C7: every time STEWARD forges a report, each revealed player gets a copy: a Forged Report sheet in their own
 * voice, true in every detail but the last line. It turns up in STEWARD's cyan-lit cache by their survey beacon
 * (a new small cache if there's none); with no beacon, or the beacon unloaded or in another dimension, it's in
 * their pack at the next login. Five chapter sheets and three corrections at most, per player.
 */
public final class ForgedReports {
    public static final String TAG = "allclear_forgery", SHEETS = "ForgedSheets", CORRECTIONS = "ForgedCorrections",
            PENDING = "ForgedPending", LAST_LINE = "LastForgeryLine";
    static final int MAX_CORRECTIONS = 3;
    static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:ores"));

    private ForgedReports() {}

    public static void register(IEventBus bus) {
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) deliverPending(p); });
    }

    /** The kind of sheet a chapter's forgery leaves (null: no sheet that chapter). */
    @Nullable
    static String kindFor(int chapter) {
        return switch (chapter) { case 3 -> "first"; case 4 -> "base"; case 5 -> "holds"; case 7 -> "relay"; case 8 -> "crew"; default -> null; };
    }

    /** Writes this player's sheet of {@code kind} and delivers it; false when capped or already given. */
    public static boolean write(ServerPlayer p, String kind) {
        CompoundTag d = StoryEvents.data(p);
        if (kind.equals("correction")) {
            if (d.getInt(CORRECTIONS) >= MAX_CORRECTIONS) return false;
            d.putInt(CORRECTIONS, d.getInt(CORRECTIONS) + 1);
        } else {
            ListTag done = d.getList(SHEETS, 8);
            for (int i = 0; i < done.size(); i++) if (done.getString(i).equals(kind)) return false;
            done.add(StringTag.valueOf(kind));
            d.put(SHEETS, done);
        }
        if (!deliver(p, sheet(p, kind))) {
            ListTag pending = d.getList(PENDING, 8);
            pending.add(StringTag.valueOf(kind));
            d.put(PENDING, pending);
        }
        return true;
    }

    /** The sheet itself: page text from the player's own facts; a missing fact leaves its sentence out. */
    public static ItemStack sheet(ServerPlayer p, String kind) {
        List<String> facts = new ArrayList<>();
        String head = tr("book.allclear.forged.head", Ledger.days(p));
        String body;
        switch (kind) {
            case "first" -> {
                String first = StoryEvents.data(p).getString(Welcome.FIRST_KEY);
                if (first.isEmpty()) first = "hopeful";
                body = tr("book.allclear.forged.first_" + first);
                facts.add(body);
            }
            case "base" -> {
                GlobalPos b = Guidance.recall(p, Guidance.BEACON_KEY);
                if (b != null) facts.add(tr("book.allclear.forged.base_where", b.pos().getX(), b.pos().getZ()));
                int ore = oreMined(p);
                if (ore > 0) facts.add(tr("book.allclear.forged.base_ore", ore));
                facts.add(tr("book.allclear.forged.base_settlers"));
                body = String.join(" ", facts);
            }
            case "holds" -> {
                int kinds = QuietEarth.holdKinds(p);
                if (kinds > 0) facts.add(tr("book.allclear.forged.holds_kinds", kinds));
                facts.add(tr("book.allclear.forged.holds_sleep"));
                int nights = Ledger.get(p, Ledger.NIGHTS);
                if (nights > 0) facts.add(tr("book.allclear.forged.holds_nights", nights));
                body = String.join(" ", facts);
            }
            case "relay" -> {
                CompoundTag d = StoryEvents.data(p);
                if (d.contains("OfferPos")) {
                    BlockPos r = BlockPos.of(d.getLong("OfferPos"));
                    facts.add(tr("book.allclear.forged.relay_where", r.getX(), r.getZ()));
                } else facts.add(tr("book.allclear.forged.relay_plain"));
                body = String.join(" ", facts);
            }
            case "crew" -> {
                int crew = StoryEvents.data(p).getInt("CrewFreed");
                facts.add(crew > 0 ? tr("book.allclear.forged.crew", crew) : tr("book.allclear.forged.crew_none"));
                body = String.join(" ", facts);
            }
            default -> {
                body = tr("book.allclear.forged.correction");
                facts.add(body);
            }
        }
        if (!facts.isEmpty()) StoryEvents.data(p).putString(LAST_LINE, facts.get(facts.size() - 1));
        String n = String.valueOf(sheetCount(p));
        ItemStack s = com.tmac2k.allclear.worldgen.Builder.book(tr("book.allclear.forged.title", n), "Pilgrim",
                head + "\n\n" + body + (kind.equals("first") ? "" : "\n\n" + tr("book.allclear.forged.end")));
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, kind);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return s;
    }

    static int sheetCount(ServerPlayer p) {
        CompoundTag d = StoryEvents.data(p);
        return d.getList(SHEETS, 8).size() + d.getInt(CORRECTIONS);
    }

    static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    static int oreMined(ServerPlayer p) {
        int n = 0;
        for (Block b : BuiltInRegistries.BLOCK) {
            if (b.defaultBlockState().is(ORES)) n += p.getStats().getValue(Stats.BLOCK_MINED.get(b));
        }
        return n;
    }

    /** Into STEWARD's cache by the beacon, or a new one there. False when that can't be done now. */
    static boolean deliver(ServerPlayer p, ItemStack sheet) {
        GlobalPos b = Guidance.recall(p, Guidance.BEACON_KEY);
        if (b == null || p.server.getLevel(b.dimension()) == null) return false;
        ServerLevel level = p.server.getLevel(b.dimension());
        if (!level.isLoaded(b.pos())) return false;
        ChestBlockEntity chest = cacheNear(level, b.pos());
        if (chest == null) {
            BlockPos at = MiningBase.cache(level, b.pos());
            if (at == null || !(level.getBlockEntity(at) instanceof ChestBlockEntity c)) return false;
            c.clearContent();   // only the sheet in this one
            chest = c;
        }
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (chest.getItem(i).isEmpty()) {
                chest.setItem(i, sheet);
                chest.setChanged();
                Thoughts.speak(p, "steward_forgery_left", Thoughts.STEWARD);
                Scenes.afterThoughts(p, 40, () -> Thoughts.think(p, "forged_sheet"));
                AllClear.LOGGER.info("[STORY] forged sheet for {} at {}", p.getGameProfile().getName(), chest.getBlockPos());
                return true;
            }
        }
        return false;
    }

    /** A chest within 6 of the beacon with STEWARD's cyan strip over it. */
    @Nullable
    static ChestBlockEntity cacheNear(ServerLevel level, BlockPos beacon) {
        for (BlockPos q : BlockPos.betweenClosed(beacon.offset(-6, -3, -6), beacon.offset(6, 3, 6))) {
            if (level.getBlockEntity(q) instanceof ChestBlockEntity c && level.getBlockState(q.above()).is(ModBlocks.LIGHT_STRIPS.get("cyan").get()))
                return c;
        }
        return null;
    }

    /** At login: sheets that couldn't be left in a cache are in the pack. */
    static void deliverPending(ServerPlayer p) {
        CompoundTag d = StoryEvents.data(p);
        ListTag pending = d.getList(PENDING, 8);
        if (pending.isEmpty()) return;
        for (int i = 0; i < pending.size(); i++) {
            ItemStack s = sheet(p, pending.getString(i));
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
        d.remove(PENDING);
        p.displayClientMessage(Component.translatable("message.allclear.forged.pack").withStyle(ChatFormatting.GRAY), false);
    }

    /** The kind on a sheet, or empty. */
    public static String kindOf(ItemStack s) {
        CustomData c = s.get(DataComponents.CUSTOM_DATA);
        return c == null ? "" : c.copyTag().getString(TAG);
    }
}

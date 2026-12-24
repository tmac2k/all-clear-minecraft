package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FirstSettlerEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.story.FirstSettlers;
import com.tmac2k.allclear.story.SettlerSwaps;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryGates;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.world.AllClearState;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The First Settlers (docs/first-settlers-spec.md). */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class FirstSettlerGameTests {
    private FirstSettlerGameTests() {}

    /** Its look survives a save, a bad number can't break the renderer, and it is alive: a hit hurts it, and it never fights back. */
    @GameTest(template = "platform")
    public static void firstSettlerKeepsItsLookAndNeverFights(GameTestHelper h) {
        FirstSettlerEntity s = h.spawn(ModEntities.FIRST_SETTLER.get(), 3, 2, 3);
        s.setVariant(2);
        s.setBigNose(true);
        CompoundTag tag = new CompoundTag();
        s.addAdditionalSaveData(tag);
        FirstSettlerEntity copy = ModEntities.FIRST_SETTLER.get().create(h.getLevel());
        copy.readAdditionalSaveData(tag);
        h.assertTrue(copy.getVariant() == 2 && copy.hasBigNose(), "its look didn't survive a save");
        tag.putInt("Variant", 99);
        copy.readAdditionalSaveData(tag);
        h.assertTrue(copy.getVariant() < FirstSettlerEntity.VARIANTS, "a look that doesn't exist was accepted");
        float before = s.getHealth();
        s.hurt(h.getLevel().damageSources().generic(), 1F);
        h.assertTrue(s.getHealth() < before && s.hurtTime > 0, "a hit didn't hurt it");
        h.assertTrue(s.getTarget() == null, "it fights back");
        h.succeed();
    }

    private static final String PLATFORM = "platform";

    /** V2: the same seed always picks the same villages and head counts, about one in four, six to ten people each. */
    @GameTest(template = PLATFORM)
    public static void sameSeedSameVillages(GameTestHelper h) {
        int lived = 0;
        for (int x = 0; x < 40; x++) for (int z = 0; z < 50; z++) {
            ChunkPos c = new ChunkPos(x * 7 - 100, z * 5 - 90);
            boolean yes = FirstSettlers.inhabited(1234L, c);
            h.assertTrue(yes == FirstSettlers.inhabited(1234L, new ChunkPos(c.x, c.z)), "one village, two answers");
            int n = FirstSettlers.residents(1234L, c);
            h.assertTrue(n >= 6 && n <= 10 && n == FirstSettlers.residents(1234L, c), n + " people in one village");
            if (yes) lived++;
        }
        h.assertTrue(lived > 400 && lived < 600, lived + " of 2000 villages lived in, not about 500");
        h.succeed();
    }

    /** V2: villagers made with the world go; one traded with, named or put there by a player stays. */
    @GameTest(template = PLATFORM)
    public static void onlyAPlayersVillagerStays(GameTestHelper h) {
        var plain = EntityType.VILLAGER.create(h.getLevel());
        h.assertFalse(FirstSettlers.keeps(plain), "an ordinary villager was kept");
        var traded = EntityType.VILLAGER.create(h.getLevel());
        var offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.WHEAT), new ItemStack(Items.EMERALD), 16, 1, 0F));
        traded.setOffers(offers);
        h.assertFalse(FirstSettlers.keeps(traded), "a villager nobody traded with was kept");
        var named = EntityType.VILLAGER.create(h.getLevel());
        named.setCustomName(Component.literal("Bob"));
        h.assertTrue(FirstSettlers.keeps(named), "a named villager was taken");
        var placed = h.spawn(EntityType.VILLAGER, 3, 2, 3);
        h.assertTrue(placed.isAlive() && FirstSettlers.keeps(placed), "a villager put there by hand was taken");
        // Loaded with a chunk: the plain one never arrives, the traded one does.
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        plain.moveTo(at, 0F, 0F);
        h.assertTrue(NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(plain, h.getLevel(), true)).isCanceled(), "a village's own villager loaded in");
        h.assertTrue(!NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(placed, h.getLevel(), true)).isCanceled(), "a player's villager was taken as it loaded");
        // Generated with new land: it never arrives, though the game announces it like a fresh spawn.
        var fresh = EntityType.VILLAGER.create(h.getLevel());
        fresh.moveTo(at, 0F, 0F);
        h.getLevel().addWorldGenChunkEntities(java.util.stream.Stream.of(fresh));
        h.assertTrue(h.getLevel().getEntity(fresh.getUUID()) == null, "a new village came with a villager");
        offers.get(0).increaseUses();
        h.assertTrue(FirstSettlers.keeps(traded), "a villager a player traded with was taken");
        h.succeed();
    }

    /** V2 and V6: a village fills once, with a bed each and the book on a lectern; emptied, it stays empty. */
    @GameTest(template = PLATFORM, batch = "first_settlers_fill")
    public static void villageFillsOnceWithBookAndBeds(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // A bed near a player is passed over, so nobody an earlier test left behind may be standing here.
        for (ServerPlayer left : List.copyOf(level.players())) level.getServer().getPlayerList().remove(left);
        for (int x = 1; x <= 5; x += 2) bed(h, new BlockPos(x, 2, 1));
        BoundingBox box = BoundingBox.fromCorners(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(7, 6, 7)));
        ChunkPos chunk = new ChunkPos(900000 + level.random.nextInt(100000), 7);
        h.runAfterDelay(5, () -> {
            int n = FirstSettlers.fill(level, chunk, box);
            var people = level.getEntitiesOfClass(FirstSettlerEntity.class, AABB.of(box).inflate(24));
            h.assertTrue(n >= 3 && people.size() == n, n + " placed, " + people.size() + " found");
            h.assertTrue(people.stream().filter(s -> s.getBed() != null).count() == 3, "three beds, but " + people.stream().filter(s -> s.getBed() != null).count() + " people with one; players near: " + level.players().stream().filter(q -> q.blockPosition().closerThan(h.absolutePos(BlockPos.ZERO), 64)).map(q -> q.blockPosition().toShortString()).toList()
                    + "; beds known: " + level.getPoiManager().getInSquare(k -> k.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.HOME), h.absolutePos(new BlockPos(3, 2, 3)), 12, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY).count());
            h.assertTrue(people.stream().filter(FirstSettlerEntity::isKeeper).count() == 1, "not one keeper of the book");
            // The keeper swaps the village its own instructions for a clock, once.
            var keeper = people.stream().filter(FirstSettlerEntity::isKeeper).findFirst().orElseThrow();
            var book = keeper.getOffers().get(keeper.getOffers().size() - 1);
            h.assertTrue(book.getResult().is(Items.WRITTEN_BOOK) && book.getCostA().is(Items.CLOCK), "the keeper has no book to swap");
            keeper.notifyTrade(book);
            h.assertTrue(keeper.getOffers().stream().noneMatch(o -> o.getResult().is(Items.WRITTEN_BOOK)), "a second copy of the book");
            people.forEach(net.minecraft.world.entity.Entity::discard);
            h.assertTrue(FirstSettlers.fill(level, chunk, box) == 0, "an emptied village filled again");
            var title = FirstSettlers.book().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT).title().raw();
            h.assertTrue(title.equals(FirstSettlers.BOOK_TITLE), "wrong book");
            h.succeed();
        });
    }

    private static void bed(GameTestHelper h, BlockPos foot) {
        var s = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        h.setBlock(foot, s.setValue(BedBlock.PART, BedPart.FOOT));
        h.setBlock(foot.south(), s.setValue(BedBlock.PART, BedPart.HEAD));
    }

    /** V3: nothing before the reveal; after it, the three facts in order, once; with STEWARD gone, your own words instead. */
    @GameTest(template = PLATFORM, batch = "first_settlers_visit")
    public static void firstVisitTellsWhoTheyAre(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var state = AllClearState.get(level);
        int chapter = state.getChapter();
        boolean gone = state.isStewardDestroyed();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            state.setStewardDestroyed(false);
            state.setChapter(4);
            var s = h.spawn(ModEntities.FIRST_SETTLER.get(), 3, 2, 3);
            h.spawn(ModEntities.FIRST_SETTLER.get(), 4, 2, 3);
            p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 2, 6.5)));
            FirstSettlers.visit(p, level);
            FirstSettlers.talk(p, s);
            h.assertTrue(Thoughts.queuedIds(p).stream().noneMatch(i -> i.contains("first_settler")) && !Story.has(p, "first_settlers_seen"), "told before the reveal: " + Thoughts.queuedIds(p));
            Story.award(p, "the_reveal");
            state.setChapter(3);
            FirstSettlers.visit(p, level);
            h.assertTrue(!Thoughts.queuedIds(p).contains("first_settlers_far"), "told before chapter 4");
            state.setChapter(4);
            FirstSettlers.visit(p, level);
            FirstSettlers.talk(p, s);
            FirstSettlers.visit(p, level);
            var ids = Thoughts.queuedIds(p).stream().filter(i -> i.contains("first_settler")).toList();
            h.assertTrue(ids.equals(List.of("first_settlers_far", "first_settlers_near", "steward_first_settlers", "first_settler_hello")), "the first visit went " + ids);
            h.assertTrue(Story.has(p, "first_settlers_seen") && Story.has(p, "first_settler_talked"), "no Archive entry or quest step");
            ServerPlayer late = h.makeMockServerPlayerInLevel();
            Story.award(late, "the_reveal");
            state.setStewardDestroyed(true);
            FirstSettlers.talk(late, s);
            ids = Thoughts.queuedIds(late).stream().filter(i -> i.contains("first_settler")).toList();
            h.assertTrue(ids.equals(List.of("first_settlers_far", "first_settlers_near", "first_settlers_known", "first_settler_hello")), "with STEWARD gone it went " + ids);
        } finally {
            state.setChapter(chapter);
            state.setStewardDestroyed(gone);
        }
        h.succeed();
    }

    /** V3: they never say the same thing twice running. */
    @GameTest(template = PLATFORM)
    public static void neverTheSameLineTwice(GameTestHelper h) {
        FirstSettlerEntity s = h.spawn(ModEntities.FIRST_SETTLER.get(), 3, 2, 3);
        int last = 0;
        for (int i = 0; i < 300; i++) {
            int n = s.nextLine(5);
            h.assertTrue(n >= 1 && n <= 5 && n != last, "line " + n + " after " + last);
            last = n;
        }
        h.succeed();
    }

    /** V4: the Restless know their own. */
    @GameTest(template = PLATFORM, batch = "first_settlers_restless", timeoutTicks = 200)
    public static void restlessLeavesThemAlone(GameTestHelper h) {
        var s = h.spawn(ModEntities.FIRST_SETTLER.get(), 3, 2, 3);
        var r = h.spawn(ModEntities.RESTLESS.get(), 4, 2, 4);
        h.onEachTick(() -> h.assertTrue(r.getTarget() != s, "a Restless hunted a First Settler"));
        h.runAfterDelay(120, () -> {
            h.assertTrue(s.getHealth() == s.getMaxHealth(), "a First Settler was hurt");
            h.succeed();
        });
    }

    /** V4: in bed at midnight, up in the morning. */
    @GameTest(template = PLATFORM, batch = "first_settlers_night", timeoutTicks = 400)
    public static void inBedAtMidnight(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        long before = level.getDayTime();
        bed(h, new BlockPos(5, 2, 4));
        var s = h.spawn(ModEntities.FIRST_SETTLER.get(), 1, 2, 1);
        s.settle(h.absolutePos(new BlockPos(5, 2, 5)), h.absolutePos(new BlockPos(3, 2, 3)), 1L, false);
        level.setDayTime(18000);
        h.runAfterDelay(200, () -> {
            boolean slept = s.isSleeping();
            level.setDayTime(24000 + 1000);
            h.runAfterDelay(30, () -> {
                boolean up = !s.isSleeping();
                level.setDayTime(before);
                h.assertTrue(slept, "not in bed at midnight, at " + h.relativePos(s.blockPosition()));
                h.assertTrue(up, "still in bed in the morning");
                h.succeed();
            });
        });
    }

    /** V4: hurt one, and nobody deals with you for three days; one that dies leaves nothing. */
    @GameTest(template = PLATFORM, batch = "first_settlers_hurt")
    public static void hurtOneAndTheyAllHide(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 2, 6.5)));
        var a = h.spawn(ModEntities.FIRST_SETTLER.get(), 3, 2, 3);
        var b = h.spawn(ModEntities.FIRST_SETTLER.get(), 5, 2, 3);
        h.assertFalse(b.isScared(), "frightened of nothing");
        a.hurt(h.getLevel().damageSources().playerAttack(p), 1F);
        h.assertTrue(a.isScared() && b.isScared(), "the village didn't notice");
        h.assertFalse(b.openSwaps(p), "still swapping after one was hurt");
        a.hurt(h.getLevel().damageSources().playerAttack(p), 100F);
        a.invulnerableTime = 0;
        a.hurt(h.getLevel().damageSources().playerAttack(p), 100F);
        h.runAfterDelay(30, () -> {
            h.assertFalse(a.isAlive(), "it didn't die");
            h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, h.getBounds().inflate(2)).isEmpty(), "it dropped something");
            h.succeed();
        });
    }

    /** V5: the shipped swaps all pass their own rules, and one that gives a locked item or feeds another is dropped. */
    @GameTest(template = PLATFORM)
    public static void swapsKeepTheRules(GameTestHelper h) {
        var all = SettlerSwaps.loaded();
        h.assertTrue(all.size() >= 12, "only " + all.size() + " swaps loaded");
        h.assertTrue(SettlerSwaps.allowed(all).size() == all.size(), "a shipped swap breaks the rules");
        for (var s : all) h.assertTrue(s.want() != Items.EMERALD && s.give() != Items.EMERALD, "emeralds");
        var gated = BuiltInRegistries.ITEM.stream().filter(i -> StoryGates.chapterFor(BuiltInRegistries.ITEM.getKey(i)) > 0).findFirst().orElseThrow();
        var story = BuiltInRegistries.ITEM.get(AllClear.id("vigilite_ingot"));
        h.assertTrue(story != Items.AIR, "no such story item");
        var bad = List.of(new SettlerSwaps.Swap(Items.TORCH, 1, Items.CLAY_BALL, 1), new SettlerSwaps.Swap(Items.BREAD, 1, gated, 1), new SettlerSwaps.Swap(Items.BREAD, 1, story, 1),
                new SettlerSwaps.Swap(Items.BREAD, 1, Items.IRON_INGOT, 1), new SettlerSwaps.Swap(Items.BREAD, 1, Items.DIAMOND_ORE, 1), new SettlerSwaps.Swap(Items.TORCH, 1, Items.BREAD, 1));
        h.assertTrue(SettlerSwaps.allowed(bad).equals(bad.subList(0, 1)), "kept " + SettlerSwaps.allowed(bad));
        h.succeed();
    }

    /** V5: two or three swaps, the same ones after a save, used up for the day and back the next. */
    @GameTest(template = PLATFORM, batch = "first_settlers_swaps")
    public static void swapsRunOutForTheDay(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        long before = level.getDayTime();
        FirstSettlerEntity s = h.spawn(ModEntities.FIRST_SETTLER.get(), 3, 2, 3);
        var offers = s.getOffers();
        h.assertTrue(offers.size() >= 2 && offers.size() <= 3, offers.size() + " swaps");
        for (int i = 0; i < SettlerSwaps.PER_DAY; i++) {
            h.assertFalse(offers.get(0).isOutOfStock(), "out after " + i);
            s.notifyTrade(offers.get(0));
        }
        h.assertTrue(s.getOffers().get(0).isOutOfStock(), "a fifth swap in one day");
        CompoundTag tag = new CompoundTag();
        s.saveWithoutId(tag);
        FirstSettlerEntity copy = ModEntities.FIRST_SETTLER.get().create(level);
        copy.load(tag);
        h.assertTrue(copy.getOffers().size() == offers.size() && copy.getOffers().get(0).isOutOfStock(), "a reload refilled its swaps");
        try {
            level.setDayTime(before + 24000);
            h.assertFalse(s.getOffers().get(0).isOutOfStock(), "still out the next day");
        } finally {
            level.setDayTime(before);
        }
        h.succeed();
    }

    /** V6: every line there is to say exists. */
    @GameTest(template = PLATFORM)
    public static void everyLineIsWritten(GameTestHelper h) {
        try (var in = FirstSettlerGameTests.class.getResourceAsStream("/assets/allclear_story/lang/en_us.json")) {
            var lang = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            List<String> ids = new java.util.ArrayList<>(List.of("village_empty", "first_settlers_far", "first_settlers_near", "steward_first_settlers",
                    "first_settlers_known", "first_settlers_restless", "steward_first_settler_killed", "first_settler_hello", "first_settler_scared", "crew_castillo_first_settlers"));
            for (int i = 1; i <= 5; i++) ids.add("first_settler_line_" + i);
            for (String d : List.of("n", "ne", "e", "se", "s", "sw", "w", "nw")) ids.add("first_settlers_smoke_" + d);
            for (String e : List.of("amend", "destroy", "cure", "fight", "leave")) ids.add("ending_" + e + "_first_settlers");
            for (String id : ids) h.assertTrue(lang.has("thought.allclear." + id), "no text for " + id);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        h.succeed();
    }
}

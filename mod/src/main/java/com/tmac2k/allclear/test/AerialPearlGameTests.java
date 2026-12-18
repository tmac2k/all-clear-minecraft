package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.AerialPearl;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Powah's Aerial Pearl on the Restless. Powah isn't in the test run, so vanilla pearls stand in for its two items. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class AerialPearlGameTests {
    private AerialPearlGameTests() {}

    @GameTest(template = "platform", batch = "aerial_pearl")
    public static void pearlTakesARestless(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var restless = h.spawn(ModEntities.RESTLESS.get(), 6, 1, 6);
        restless.setNoAi(true);
        h.assertTrue(AerialPearl.takes(restless), "the pearl should work on a Restless");
        ItemStack pearls = new ItemStack(Items.ENDER_PEARL, 2);
        AerialPearl.use(player, restless, pearls, Items.ENDER_EYE);
        h.assertTrue(restless.isRemoved(), "the Restless should be spent");
        h.assertTrue(pearls.getCount() == 1, "one pearl should be spent, left: " + pearls.getCount());
        h.assertTrue(player.getInventory().countItem(Items.ENDER_EYE) == 1, "the player should get one Player Aerial Pearl");
        h.assertTrue(!AerialPearl.takes(restless), "a spent Restless shouldn't take a second pearl");
        h.succeed();
    }

    @GameTest(template = "platform", batch = "aerial_pearl")
    public static void pearlSparesLeadersAndOthers(GameTestHelper h) {
        var level = h.getLevel();
        for (var kind : java.util.List.of(StoryItems.THROWER.get(), StoryItems.CALLER.get(), StoryItems.LISTENER.get())) {
            h.assertTrue(AerialPearl.takes(kind.create(level)), "the pearl should work on " + kind);
        }
        h.assertTrue(!AerialPearl.takes(StoryItems.PACKLEADER.get().create(level)), "no pearl on a Packleader or an Elder");
        h.assertTrue(!AerialPearl.takes(StoryItems.SEVENTH.get().create(level)), "no pearl on the Seventh");
        h.assertTrue(!AerialPearl.takes(EntityType.COW.create(level)), "no pearl on a cow");
        h.succeed();
    }

    /** The real right-click with Powah's own items. Only runs its checks with Powah in run/mods. */
    @GameTest(template = "platform", batch = "aerial_pearl_powah")
    public static void rightClickWithPowah(GameTestHelper h) {
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var pearl = items.getOptional(net.minecraft.resources.ResourceLocation.parse("powah:aerial_pearl")).orElse(null);
        var playerPearl = items.getOptional(net.minecraft.resources.ResourceLocation.parse("powah:player_aerial_pearl")).orElse(null);
        if (pearl == null || playerPearl == null) {
            AllClear.LOGGER.info("[TEST] aerial pearl: Powah isn't loaded, right-click not checked");
            h.succeed();
            return;
        }
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(hand, new ItemStack(pearl, 2));
        var state = com.tmac2k.allclear.world.AllClearState.get(h.getLevel());
        int chapter = state.getChapter();
        try {
            state.setChapter(6);
            var leader = h.spawn(StoryItems.PACKLEADER.get(), 3, 1, 3);
            leader.setNoAi(true);
            player.interactOn(leader, hand);
            h.assertTrue(leader.isAlive() && player.getInventory().countItem(playerPearl) == 0, "a Packleader shouldn't take the pearl");
            leader.discard();
            var restless = h.spawn(ModEntities.RESTLESS.get(), 6, 1, 6);
            restless.setNoAi(true);
            player.interactOn(restless, hand);
            h.assertTrue(restless.isRemoved(), "the right-click should spend the Restless");
            h.assertTrue(player.getInventory().countItem(playerPearl) == 1, "the right-click should give a Player Aerial Pearl");
            h.assertTrue(player.getInventory().countItem(pearl) == 1, "the right-click should spend one Aerial Pearl");
            AllClear.LOGGER.info("[TEST] aerial pearl: right-click checked with Powah");
        } finally {
            state.setChapter(chapter);
        }
        h.succeed();
    }
}

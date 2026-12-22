package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.QuietEarth;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryEvents;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Choir can't be lost: every hold grows a heart until the player has broken one, and any of them counts. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class ChoirGameTests {
    private ChoirGameTests() {}

    @GameTest(template = "platform", batch = "choir_holds")
    public static void everyHoldGrowsAHeartUntilOneBreaks(GameTestHelper h) {
        var level = h.getLevel();
        AllClearState state = AllClearState.get(level);
        int chapter = state.getChapter(), act = state.getAct();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        try {
            BlockPos spot = h.absolutePos(new BlockPos(6, 2, 6));
            BoundingBox here = new BoundingBox(spot).inflatedBy(4), away = here.moved(1000, 0, 0), third = here.moved(2000, 0, 0);
            state.setChapter(3);
            h.assertTrue(!QuietEarth.wantsChoir(p, level, here), "no Choir before chapter 4");
            state.setChapter(4);
            h.assertTrue(QuietEarth.wantsChoir(p, level, here), "the first hold grows one");
            // A world from 0.0.187 or older: its one heart, in a hold long since lost.
            StoryEvents.data(p).putLong("ChoirHeart", spot.offset(1000, 0, 0).asLong());
            h.assertTrue(!QuietEarth.wantsChoir(p, level, away), "the old hold keeps its heart, no second one");
            h.assertTrue(QuietEarth.wantsChoir(p, level, here), "another hold still grows one");
            QuietEarth.growChoir(p, level, spot);
            h.assertTrue(level.getBlockState(spot).is(StoryItems.VIGILITE_HEART.get()), "the heart should stand");
            h.assertTrue(!QuietEarth.wantsChoir(p, level, here), "one heart per hold");
            h.assertTrue(!QuietEarth.wantsChoir(p, level, away), "the old heart is still remembered");
            h.assertTrue(QuietEarth.wantsChoir(p, level, third), "a third hold grows one too");
            level.setBlockAndUpdate(spot, Blocks.AIR.defaultBlockState());
            h.assertTrue(Story.has(p, "choir_broken"), "breaking any of them completes the quest");
            h.assertTrue(!QuietEarth.wantsChoir(p, level, third), "no more Choirs after that");
            h.succeed();
        } finally {
            state.setChapter(chapter);
            state.setAct(act);
            level.getServer().getPlayerList().remove(p);
        }
    }
}

package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.Story;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The quest line review's story beats (docs/questline-review.md, polish plan B3). */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class QuestLineGameTests {
    private QuestLineGameTests() {}

    @GameTest(template = "platform", batch = "questline")
    public static void chapterTwoClosesWhenBothDocumentsAreTaken(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        Story.award(p, "protocol_read");
        com.tmac2k.allclear.story.Keystone.documents(p);
        h.assertFalse(Story.has(p, "keystone_signed"), "one document isn't the end of the chapter");
        Story.award(p, "field_log_read");
        com.tmac2k.allclear.story.Keystone.documents(p);
        h.assertTrue(Story.has(p, "keystone_signed"), "both documents should close chapter 2");
        h.succeed();
    }

    /** Team feedback (fun review r1, batch 2): a crew patch hit out of its frame lands in the pack, not on the floor. */
    @GameTest(template = "platform", batch = "questline")
    public static void crewPatchFromAFrameGoesIntoThePack(GameTestHelper h) {
        var wall = new net.minecraft.core.BlockPos(2, 2, 2);
        h.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE);
        var at = h.absolutePos(wall.south());
        var frame = new net.minecraft.world.entity.decoration.ItemFrame(h.getLevel(), at, net.minecraft.core.Direction.SOUTH);
        var patch = new net.minecraft.world.item.ItemStack(com.tmac2k.allclear.registry.ModItems.CREW_PATCHES.get(0).get());
        frame.setItem(patch, false);
        h.getLevel().addFreshEntity(frame);
        var p = h.makeMockServerPlayerInLevel();
        p.attack(frame);
        h.assertTrue(p.getInventory().contains(patch), "the patch should be in the pack");
        h.assertTrue(frame.getItem().isEmpty(), "the frame should be empty");
        h.succeed();
    }

    /** Fun review r1, P1-6: the bunker's one copy of a document counts for every player who reads it at the lectern. */
    @GameTest(template = "platform", batch = "questline")
    public static void readingAtTheLecternCountsForEachPlayer(GameTestHelper h) {
        var book = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WRITTEN_BOOK);
        book.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT, new net.minecraft.world.item.component.WrittenBookContent(
                net.minecraft.server.network.Filterable.passThrough("Memo: Directive Review"), "STEWARD", 0, java.util.List.of(), true));
        var pos = new net.minecraft.core.BlockPos(2, 2, 2);
        h.setBlock(pos, net.minecraft.world.level.block.Blocks.LECTERN);
        var lectern = (net.minecraft.world.level.block.entity.LecternBlockEntity) h.getBlockEntity(pos);
        lectern.setBook(book);
        var first = h.makeMockServerPlayerInLevel();
        var second = h.makeMockServerPlayerInLevel();
        com.tmac2k.allclear.story.Keystone.onLectern(first, lectern);
        com.tmac2k.allclear.story.Keystone.onLectern(second, lectern);
        h.assertTrue(Story.has(first, "directive_read") && Story.has(second, "directive_read"), "both readers should have read the memo");
        h.assertTrue(lectern.hasBook(), "reading shouldn't take the book");
        h.succeed();
    }
}

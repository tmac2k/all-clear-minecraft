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

    /** The Hall has one copy of the settlers' book: reading it where it lies counts for everybody. */
    @GameTest(template = "platform", batch = "questline")
    public static void theSettlersBookCountsAtItsLectern(GameTestHelper h) {
        var book = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WRITTEN_BOOK);
        book.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT, new net.minecraft.world.item.component.WrittenBookContent(
                net.minecraft.server.network.Filterable.passThrough("The Gift of the Truce"), "STEWARD", 0, java.util.List.of(), true));
        var pos = new net.minecraft.core.BlockPos(2, 2, 4);
        h.setBlock(pos, net.minecraft.world.level.block.Blocks.LECTERN);
        var lectern = (net.minecraft.world.level.block.entity.LecternBlockEntity) h.getBlockEntity(pos);
        lectern.setBook(book);
        var first = h.makeMockServerPlayerInLevel();
        var second = h.makeMockServerPlayerInLevel();
        com.tmac2k.allclear.story.Welcome.onLectern(first, lectern);
        com.tmac2k.allclear.story.Welcome.onLectern(second, lectern);
        h.assertTrue(Story.has(first, "truce_book") && Story.has(second, "truce_book"), "both readers have read the book");
        h.succeed();
    }

    /** Away on the first hunt night (the Nether, logged out): the hunt and its Packleader come the first night back, once. */
    @GameTest(template = "platform", batch = "questline_hunt")
    public static void aMissedHuntComesTheFirstNightBack(GameTestHelper h) {
        var state = com.tmac2k.allclear.world.AllClearState.get(h.getLevel().getServer());
        int was = state.getChapter();
        var p = h.makeMockServerPlayerInLevel();
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(6.5, 2, 6.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        var d = com.tmac2k.allclear.story.StoryEvents.data(p);
        try {
            state.setChapter(2);
            for (String e : new String[] {"wake", "first_dusk", "first_dawn", "survived_night_one"}) Story.award(p, e);
            d.putLong("WakeDay", 5);
            d.putLong("DuskDay", 5);
            long night = 10 * 24000L + com.tmac2k.allclear.story.StoryEvents.HUNT_STARTS + 20;
            com.tmac2k.allclear.story.StoryEventsTestAccess.nights(p, night - 3000);
            h.assertTrue(!d.getBoolean("HuntSent"), "not by day");
            com.tmac2k.allclear.story.StoryEventsTestAccess.nights(p, night);
            h.assertTrue(d.getBoolean("HuntSent") && d.hasUUID("HuntLeader"), "the hunt comes, with its Packleader");
            var leader = d.getUUID("HuntLeader");
            com.tmac2k.allclear.story.StoryEventsTestAccess.nights(p, night + 20);
            h.assertTrue(d.getUUID("HuntLeader").equals(leader) && d.getInt("HuntReruns") == 0, "and only one that night");
            h.succeed();
        } finally {
            state.setChapter(was);
            for (var r : h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, p.getBoundingBox().inflate(96))) r.discard();
            h.getLevel().getServer().getPlayerList().remove(p);
        }
    }

    /** A page nobody ticked can't hold the story: each chapter's events tick the pages behind them, and the report settles its chapter. */
    @GameTest(template = "platform", batch = "questbook_behind")
    public static void eventsSettleThePagesBehindThem(GameTestHelper h) {
        var table = com.tmac2k.allclear.story.QuestBook.table();
        var state = com.tmac2k.allclear.world.AllClearState.get(h.getLevel().getServer());
        int was = state.getChapter();
        var p = h.makeMockServerPlayerInLevel();
        try {
            for (String e : new String[]{"relay_online", "report_sent", "facility_entered"})
                h.assertTrue(table.containsKey(e) && !table.get(e).pages().isEmpty(), e + " has a page behind it");
            state.setChapter(5);
            h.assertTrue(com.tmac2k.allclear.story.QuestBook.due(p, "canopy_aboard").isEmpty(), "a place seen early settles nothing");
            state.setChapter(6);
            h.assertTrue(com.tmac2k.allclear.story.QuestBook.due(p, "canopy_aboard").equals(table.get("canopy_aboard").pages()), "in its chapter it ticks the pages, and gives nothing else away");
            // All but the Armistice, which nobody here has fought: the quest that passes it by goes in its place.
            String armistice = "3C4F221C9340A368";
            var settled = com.tmac2k.allclear.story.QuestBook.due(p, "report_sent");
            h.assertTrue(table.get("report_sent").all().contains(armistice), "the Armistice's task has a new id: update QuestBook");
            h.assertTrue(settled.containsAll(table.get("report_sent").all().stream().filter(t -> !t.equals(armistice)).toList()), "the report settles the whole chapter");
            h.assertTrue(!settled.contains(armistice) && settled.contains("0AF5DBA9597AEB99"), "the Armistice isn't ticked for a player who never fought it");
            com.tmac2k.allclear.story.Story.award(p, "armistice_down");
            h.assertTrue(com.tmac2k.allclear.story.QuestBook.due(p, "report_sent").contains(armistice), "won, it settles with the rest");
            h.assertTrue(table.get("report_sent").all().size() > table.get("report_sent").pages().size(), "which is more than its pages");
        } finally {
            state.setChapter(was);
        }
        h.succeed();
    }
}

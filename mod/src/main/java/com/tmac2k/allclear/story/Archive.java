package com.tmac2k.allclear.story;

import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

/**
 * Game plan 11.5, the Archive chapter of the quest book: story documents that had no story event of
 * their own (the settlement's shelf, each torn page of the crew's notebook) award {@code allclear:story/doc_*}
 * when you carry one or read it at a lectern, so the book can file them. Nothing else listens.
 */
public final class Archive {
    private Archive() {}

    /** Book title (as {@code worldgen} writes it) to story event. */
    static final Map<String, String> BOOKS = Map.ofEntries(
            Map.entry("Book of Remembrance", "doc_remembrance"),
            Map.entry("Public Notice: Project Truce", "doc_notice"),
            Map.entry("Remembering the Seven Days", "doc_seven_days"),
            Map.entry("Truce: Questions and Answers", "doc_questions"),
            Map.entry("A Letter to Ana", "doc_letter"),
            Map.entry("Why We Share", "doc_why_share"),
            Map.entry("Seventh Dayze", "doc_rhyme"),
            Map.entry("Torn notebook page (1)", "doc_page_1"),
            Map.entry("Torn notebook page (2)", "doc_page_2"),
            Map.entry("Torn notebook page (3)", "doc_page_3"),
            Map.entry(FirstSettlers.BOOK_TITLE, "doc_instructions"));

    /** A story book in the player's pack (from {@link Welcome}'s book scan). */
    static void onBook(ServerPlayer player, String title) {
        String event = BOOKS.get(title);
        if (event != null) Story.award(player, event);
    }

    /** A story book read at its lectern without taking it (from {@link StoryEvents}). */
    static void onLectern(ServerPlayer player, LecternBlockEntity lectern) {
        if (!lectern.hasBook()) return;
        ItemStack s = lectern.getBook();
        var book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (book != null && Story.isStoryBook(s, book)) onBook(player, book.title().raw());
    }
}

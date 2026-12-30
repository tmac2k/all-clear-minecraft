package com.tmac2k.allclear.story;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Small hooks for game tests into per-player story data. */
public final class StoryEventsTestAccess {
    private StoryEventsTestAccess() {}

    /** Lets a second report go out in the same chapter (normally one per chapter). */
    public static void clearLastReport(ServerPlayer player) {
        StoryEvents.data(player).remove("ReportChapter");
    }

    /** Opens a report offer at a relay, as using the relay would. */
    public static void openOffer(ServerPlayer player, BlockPos relay) {
        StoryEvents.data(player).putLong("OfferAt", player.level().getGameTime());
        StoryEvents.data(player).putLong("OfferPos", relay.asLong());
    }

    /** Sends whatever the player holds home by relay, as sneak-using the relay would. */
    public static boolean ship(ServerPlayer player, BlockPos relay) {
        return OwnVoice.ship(player, relay);
    }

    /** Walking into a bunker whose Custodian another player already put down. */
    public static void custodianAlreadyDown(ServerPlayer player) {
        Keystone.alreadyDown(player);
    }

    /** Runs the nights' clock once for this player at a given time of the world, whose own clock is put back. */
    public static void nights(ServerPlayer player, long dayTime) {
        var level = player.serverLevel();
        long was = level.getDayTime();
        level.setDayTime(dayTime);
        try {
            StoryEvents.dayOne(player, level);
        } finally {
            level.setDayTime(was);
        }
    }

    /** The sleep rule for a given state: is this player's night blocked? */
    public static boolean nightOneBlocks(ServerPlayer player, long wakeDay, Long duskDay, long dayTime) {
        var d = StoryEvents.data(player);
        d.putLong("WakeDay", wakeDay);
        if (duskDay == null) d.remove("DuskDay"); else d.putLong("DuskDay", duskDay);
        return StoryEvents.isNightOne(player, dayTime);
    }

    /** Marks a task as one the book was ticked for, as an older version left it. */
    public static void bookTicked(net.minecraft.server.level.ServerPlayer p, String task) {
        var ticked = StoryEvents.data(p).getCompound(QuestBook.TICKED);
        ticked.putBoolean(task, true);
        StoryEvents.data(p).put(QuestBook.TICKED, ticked);
    }
}

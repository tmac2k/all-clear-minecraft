package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * What a settler says when the player right-clicks one. Warm, helpful and slightly wrong: they point the
 * player at the Hall's books and the first report home, and the fair-play clues are in what they say:
 * <ul>
 *   <li>The first settler you speak to already knows your name. You never told anyone.</li>
 *   <li>Different settlers say the same sentence word for word ("We were the lucky ones.").</li>
 *   <li>They deflect questions about before the war, children and the missing crew.</li>
 *   <li>They don't sleep, and they're happy to keep watch at night.</li>
 * </ul>
 * Lines live in the lang file as {@code dialogue.allclear.settler.<pool>.<n>}. Each settler gets a
 * steady first name from its UUID, used only in chat. Every one of those names is also on the Hall's
 * Book of Remembrance, among the people who never woke on the seventh day.
 */
public final class SettlerTalk {
    private SettlerTalk() {}

    /** How many lines each pool has in the lang file. */
    private static final int DAY = 17, NIGHT = 4, DOUBT = 7;   // day 17 and doubt 7: the first grave (the Seventh's trail)

    private static final String[] NAMES = {"Margaret", "Thomas", "Ellen", "Samuel", "Ruth", "Daniel", "Grace", "Henry",
            "Alice", "Peter", "June", "Walter", "Iris", "Arthur", "Mae", "Joseph"};

    private static final String MET_TAG = "allclear_met_settlers";

    public static String nameOf(FacsimileEntity settler) {
        return NAMES[Math.floorMod(settler.getUUID().hashCode(), NAMES.length)];
    }

    /** Picks and sends a line. {@code last} is the settler's previous line, so it doesn't say it twice running. */
    public static int talk(FacsimileEntity settler, Player player, int last) {
        settler.getLookControl().setLookAt(player);
        if (settler.isFaceOpen()) {
            player.displayClientMessage(Component.translatable("message.allclear.settler.face_open")
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
            return last;
        }
        Component canopy = com.tmac2k.allclear.sky.CanopyStory.staffLine(settler, player);   // slice E: CANOPY's staff, and the news from upstairs
        if (canopy != null) {
            player.sendSystemMessage(Component.translatable("chat.allclear.settler_says", nameOf(settler), canopy));
            return last;
        }
        Component line;
        int pick = last;
        var data = player.getPersistentData();
        if (!data.getBoolean(MET_TAG)) {
            data.putBoolean(MET_TAG, true);
            line = Component.translatable("dialogue.allclear.settler.first", player.getName());
        } else if (settler.isWounded()) {
            line = Component.translatable("dialogue.allclear.settler.wounded");
        } else {
            int act = AllClearState.actOf(settler.level());
            boolean night = settler.level().isNight();
            String pool = act >= 3 ? "doubt" : night ? "night" : "day";
            int size = act >= 3 ? DOUBT : night ? NIGHT : DAY;
            pick = 1 + settler.getRandom().nextInt(size);
            if (pick == last && size > 1) pick = pick % size + 1;
            line = Component.translatable("dialogue.allclear.settler." + pool + "." + pick);
        }
        player.sendSystemMessage(Component.translatable("chat.allclear.settler_says", nameOf(settler), line));
        return pick;
    }
}

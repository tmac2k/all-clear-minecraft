package com.tmac2k.allclear.story;

import com.tmac2k.allclear.cinematic.Act0Server;
import com.tmac2k.allclear.sky.CanopyCommands;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Playtest: {@code /allclear play canopy} and {@code /allclear play horizon}. Starts chapter 6 at that place with
 * everything before it done, kitted out, in survival, and with no line of an earlier chapter waiting to be said. From
 * there it plays as it does in the story: nothing at the place itself is skipped.
 */
public final class ChapterStart {
    private ChapterStart() {}

    static final int CHAPTER = 6, DAY = 20;

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("allclear").requires(s -> s.hasPermission(2))
                .then(Commands.literal("play")
                        .then(Commands.literal("canopy").executes(ctx -> play(ctx.getSource().getPlayerOrException(), true)))
                        .then(Commands.literal("horizon").executes(ctx -> play(ctx.getSource().getPlayerOrException(), false)))));
    }

    private static int play(ServerPlayer p, boolean canopy) {
        if (Act0Server.isWatching(p)) {
            p.sendSystemMessage(Component.literal("Skip the opening first, then run this again.").withStyle(ChatFormatting.GOLD));
            return 0;
        }
        if (AllClearState.get(p.server).getChapter() > CHAPTER) {
            p.sendSystemMessage(Component.literal("This world is past that chapter. Make a new one.").withStyle(ChatFormatting.GOLD));
            return 0;
        }
        p.sendSystemMessage(Component.literal("Building it now. The game may stop for up to a minute.").withStyle(ChatFormatting.GOLD));
        // The message is seen before the server stops to build.
        Scenes.after(p, 10, () -> {
            begin(p, canopy);
            ServerLevel level = p.server.overworld();
            if (canopy) CanopyCommands.go(p, "deck");
            else {
                Horizon.visit(p);
                Horizon.answerNet(level);
            }
            p.setRespawnPosition(level.dimension(), p.blockPosition(), p.getYRot(), true, false);
            p.sendSystemMessage(Component.literal("Follow the card in the top left corner.").withStyle(ChatFormatting.GOLD));
        });
        return 1;
    }

    /** The story, up to the door of the place. Safe to run twice. */
    public static void begin(ServerPlayer p, boolean canopy) {
        ServerLevel level = p.server.overworld();
        AllClearState st = AllClearState.get(level);
        if (st.getChapter() < CHAPTER) st.setChapter(CHAPTER);
        if (level.getDayTime() / 24000L < DAY - 1) level.setDayTime((DAY - 1) * 24000L + 1000);
        CompoundTag d = StoryEvents.data(p);
        long day = level.getDayTime() / 24000L;
        d.putLong("WakeDay", day - (DAY - 1));
        d.putLong("DuskDay", day - 3);
        if (!d.contains(Welcome.FIRST_KEY)) d.putString(Welcome.FIRST_KEY, "hopeful");
        for (String t : LandingPoint.SKIPPED_THOUGHTS) Thoughts.mark(p, t);
        boolean kitted = Story.has(p, "relay_online");
        Story.quiet = true;
        try {
            Story.award(p, "wake");
            for (int ch = 0; ch < CHAPTER; ch++) for (String e : LandingPoint.events(ch)) Story.award(p, e);
            Story.award(p, "survived_night_one");
            Story.award(p, "relay_online");
            if (canopy) {
                for (String e : Horizon.EVENTS) Story.award(p, e);
                st.firstTime(Horizon.KNOWN_KEY);
                st.firstTime(Horizon.CANOPY_KEY);
            }
        } finally {
            Story.quiet = false;
        }
        LandingPoint.completeQuests(p, CHAPTER);
        StoryGates.syncAll(p.server);
        if (!kitted) {
            LandingPoint.kit(p);
            // The Vigil helmet goes in the pack: only the survey helmet takes a domeglass visor, and the ring has thin air outside.
            var vigil = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).copy();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, com.tmac2k.allclear.item.DomeglassVisorItem.fitted());
            p.getInventory().add(vigil);
        }
        p.setGameMode(GameType.SURVIVAL);
        Thoughts.drop(p, "");       // whatever the skipped chapters had left to say
    }
}

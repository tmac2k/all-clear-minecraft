package com.tmac2k.allclear;

import com.tmac2k.allclear.command.AllClearCommand;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Game-bus hooks: commands and world events. */
public final class GameEvents {
    private GameEvents() {}

    public static void register(IEventBus bus) {
        bus.addListener(GameEvents::onRegisterCommands);
        com.tmac2k.allclear.world.WorldEvents.register(bus);
        com.tmac2k.allclear.cinematic.Act0Server.register(bus);
        com.tmac2k.allclear.story.StoryGates.register(bus);
        com.tmac2k.allclear.story.StoryEvents.register(bus);
        com.tmac2k.allclear.story.OreLadder.register(bus);
        com.tmac2k.allclear.story.RestlessScaling.register(bus);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        AllClearCommand.register(event.getDispatcher());
        com.tmac2k.allclear.command.LocateCommand.register(event.getDispatcher());
        com.tmac2k.allclear.story.OwnVoice.registerCommand(event.getDispatcher());
        com.tmac2k.allclear.story.StewardOffer.registerCommand(event.getDispatcher());
        com.tmac2k.allclear.story.Bribes.registerCommand(event.getDispatcher());
        com.tmac2k.allclear.story.Welcome.registerCommand(event.getDispatcher());   // C9: the first report
        com.tmac2k.allclear.story.VoicedBounties.registerCommand(event.getDispatcher());   // D9
        com.tmac2k.allclear.story.MissionProfile.registerCommand(event.getDispatcher());   // E S2
        com.tmac2k.allclear.story.Hearing.registerCommand(event.getDispatcher());   // C10
        com.tmac2k.allclear.story.FlightLog.registerCommand(event.getDispatcher());   // E S4
        com.tmac2k.allclear.story.LandingPoint.registerCommand(event.getDispatcher());   // E S8
        com.tmac2k.allclear.story.ChapterStart.register(event);
        com.tmac2k.allclear.story.BlackBox.registerCommand(event.getDispatcher());
        com.tmac2k.allclear.story.Endings.registerCommand(event.getDispatcher());
    }
}

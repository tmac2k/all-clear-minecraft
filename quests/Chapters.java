import java.util.List;

/** Every chapter in the book, in display order. Add new chapter files here. */
final class Chapters {
    private Chapters() {}

    /** Section plates behind the quests (tools/textures/PaintBookArt.java). */
    static final String BAND = "allclear:textures/gui/quests/band_";

    static List<BuildQuests.Chapter> all() {
        return List.of(
                // Three story chapters (Dec 3 polish plan, track B), each built from the earlier stages as sections.
                // The ten internal milestones (/allclear chapter 0-9, the mod gates) are unchanged.
                // Dec 4 (docs/questline-review.md): chapter 2 is the ore ladder and ends in the bunker; Our Own Voice opens chapter 3.
                new BuildQuests.Chapter("story1", BuildQuests.Group.STORY, "allclear:hull_plate", "Chapter 1: Stranded",
                        "Wake alone, survive the nights, answer the voice on the radio")
                        // Left to right, one titled plate per section (design feedback, Dec 4). The chapter
                        // files name their sections.
                        .row(BAND + "amber.png", Ch0MissionBrief.build(), Ch1Wake.build(), Ch2Welcome.build())
                        .banner("Chapter 1: Stranded", 0xF0A060),
                Cradle.beside(new BuildQuests.Chapter("story2", BuildQuests.Group.STORY, "allclear:monitor", "Chapter 2: Keystone",
                        "Dig in, rebuild your suit, and learn what Earth signed")
                        // Cradle orange, then Vigil green, then the bunker's grey: the two rungs read as strata, left to right.
                        .row(BAND + "cradle.png", Ch3DigIn.build())
                        .row(BAND + "vigil.png", Ch4QuietEarth.build())
                        .row(BAND + "slate.png", Ch5Keystone.build())
                        .banner("Chapter 2: Keystone", 0xFFA766)),
                // Line of Sight: milestone 6 grown into a page of its own, between Keystone and the hub (which becomes chapter 4).
                new BuildQuests.Chapter("line_of_sight", BuildQuests.Group.STORY, "allclear:long_range_relay", "Chapter 3: Line of Sight",
                        "A voice of your own, an ear to hear with, and what is sitting on the channel")
                        .row(BAND + "cyan.png", Ch6OwnVoice.build())
                        .banner("Chapter 3: Line of Sight", 0xBFE3FF),
                Ch3Hub.build(),
                // Mars: the colony port. Its own chapter, after the story.
                Ch10LightLeftOn.build(),
                Accord.build(),
                ManualCreate.build(),
                ManualPower.oritech(),
                ManualPower.powah(),
                ManualMekanism.build(),
                ManualAE2.build(),
                ManualRFTools.build(),
                ManualAeronautics.build(),
                ManualAdAstra.build(),
                Atlas.build(),
                // Stage 11 polish: reference chapters beside the Atlas (game plan 11.3-11.5).
                Bestiary.build(),
                Archive.build(),
                Bounties.build(),
                Relics.build());
    }
}

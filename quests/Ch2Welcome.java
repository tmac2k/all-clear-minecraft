/**
 * Chapter 2, The Welcome (game plan stage 2): the settlement, the clues, and the first report, which
 * is the reveal. The clue quests are optional and rewarded; the reveal happens at the report whether
 * or not the player saw them coming. The fair-play rule: everything STEWARD is, the player could have
 * noticed first.
 */
final class Ch2Welcome {
    private Ch2Welcome() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch2", BuildQuests.Group.STORY, "allclear:still_banner", "The Welcome",
                "Someone answered.").autoclaim();   // like ch0-ch1: the reveal's payout can't be missed

        // ---------------------------------------------------------------- The Welcome: the settlement
        c.section("The Welcome: the settlement");

        c.quest("follow", 0, 0).title("Follow the Voice").icon("minecraft:compass").shape("hexagon").size(1.25).after("ch1.anyone")
                .subtitle("A bearing and a distance")
                .todo("Pick up your radio and take it with you. Hold the Bearing Compass and walk where it points until you reach the settlement.")
                .desc("A warm voice on the radio, a bearing and a distance. Survivors, behind walls.",
                        "",
                        "The radio tuned a &6bearing compass&r to them: hold it and walk. Go by day. Take flares.")
                .event("settlement_reached", "Follow the bearing compass to the settlement")
                .give("minecraft:bread", 8).xp(80);

        // Line of Sight, slice A: the Porchlight. Optional, open once the first report is answered, which opens its first rooms.
        c.quest("porchlight", 0, -3).title("Someone Left a Light On").icon("minecraft:ochre_froglight").optional().after("confirm")
                .subtitle("An amber light, above the cloud")
                .todo("Fly the skiff by the wreck up to the amber light, a ship called the Porchlight. On its upper deck, right-click the bunk marked SURVEY.")
                .desc("That light isn't a star. It blinks twice, and it has been there every night.",
                        "",
                        "Now that your radio works, something up there is answering it: &6PORCHLIGHT&r, holding for crew, six expected. It gave you a bearing.",
                        "",
                        "It is high: above the cloud. Nothing hostile has ever been seen near it.",
                        "",
                        "Your report has opened its first rooms. Your bunk is where you wake if you die, and there is a &6Domeglass Visor&r waiting in it.")
                .more("How to fly the skiff is written in the book on the lectern beside it.", "", "Wear a helmet when you right-click the bunk: the visor goes on it. You will need one later, to breathe where the air is thin.")
                .event("porchlight_bunk", "Claim your bunk on the Porchlight")
                .xp(100);

        c.quest("domeglass", -2, -3).title("Domeglass").icon("allclear:domeglass").optional().after("porchlight")
                .subtitle("What the dome at home is made of")
                .todo("Take a block of domeglass from the refuge on the Porchlight. Three of them and two iron ingots make a spare visor.")
                .desc("Fused Mars regolith, rust-orange. There are six blocks in the refuge and the colony's stock further aft, behind doors that open as the mission's objectives are met.",
                        "",
                        "A &6Domeglass Visor&r goes into any helmet: use it with the helmet on. The suit seals, and the visor stays in when you upgrade the helmet.",
                        "",
                        "&7It always drops itself when broken. There is no more coming.")
                .item("allclear:domeglass", 1)
                .xp(50);

        c.quest("lighter", 0, -4.5).title("The Lighter").icon("minecraft:stone_button").optional().after("porchlight")
                .subtitle("Ship to ground, and back")
                .todo("Stand in the lighter on the Porchlight's hangar deck and press its button.")
                .desc("The first trip up has to be flown. After that there is the lighter: a small pod, starboard side of the hangar by the airlock.",
                        "",
                        "It sets down by the wreck and waits wherever you left it. If its door is shut it is at the other end: press the button outside to call it.",
                        "",
                        "Every landing pad you bring back up on the ground is another place it can go. The plate by its door picks which.",
                        "",
                        "Crew who are following you ride with you.")
                .event("porchlight_lighter", "Ride the lighter")
                .xp(50);

        c.quest("lamps", -2, -4.5).title("Six Lamps").icon("minecraft:lantern").optional().after("porchlight").secret()
                .subtitle("Six bunks, six names, one lamp lit")
                .todo("Bring a freed crew member aboard the Porchlight.")
                .desc("The crew board by the inner hatch has six names. Yours is lit if you signed.",
                        "",
                        "Anyone else on that board who comes aboard lights their own.")
                .event("porchlight_lamp", "Bring a crew member aboard")
                .xp(150);

        c.quest("gate", 2, 0).title("The Gate").icon("allclear:still_banner").after("follow")
                .subtitle("They're so glad you came")
                .todo("Right-click any settler in the settlement to talk to them.")
                .desc("Smiles at the gate. Someone takes your arm. Someone says your name.",
                        "",
                        "Talk to a settler.")
                .event("settler_talked", "Talk to a settler")
                .xp(40);

        c.quest("blueprints", 4, -1.5).title("Blueprints").icon("create:wrench").shape("hexagon").size(1.25).after("gate")
                .subtitle("Drills, generators, smelters")
                .todo("Right-click any settler to talk to them. Completes with The Gate, gives Create starter parts, and opens the Create Field Manual.")
                .desc("They had drawings ready. Parts, too, and a wrench. As if they'd known you were coming.",
                        "",
                        "&6A new Field Manual is open.&r It starts with a water wheel and a drill. That's all the mining base needs.")
                .more("Opens: Create.")
                .event("settler_talked", "Talk to a settler")
                .give("create:wrench", 1).give("create:andesite_alloy", 16).give("create:shaft", 16)
                .give("create:cogwheel", 8).give("create:large_cogwheel", 2).give("create:water_wheel", 1).autoclaim();

        c.quest("gift", 4, 1.5).title("The Gift of the Truce").icon("minecraft:lectern").after("gate")
                .subtitle("Read the Hall's books")
                .todo("Take the book The Gift of the Truce from a lectern in the Hall (the big white building at the north end) into your inventory.")
                .desc("Three lecterns in the Hall, and a book inside every front door. Take the one called &6The Gift of the Truce&r.",
                        "",
                        "Read it carefully.")
                .event("truce_book", "Take The Gift of the Truce from a lectern in the Hall")
                .xp(60);

        c.quest("clue_patch", 4, -3).title("A Patch on a Shelf").icon("allclear:crew_patch_1").optional().after("gate")
                .subtitle("Ours")
                .todo("Optional. In the Hall, hit the framed crew patch on the shelf right of the dais to take it into your inventory.")
                .desc("A MARIAN COLONY shoulder patch, in a frame on a shelf in the settlers' Hall.")
                .event("patch_found", "Take the crew patch from the Hall's shelf")
                .xp(80);

        // The odd details. Optional, rewarded, and each one a thought that doesn't quite add up.
        c.quest("clue_notes", 4, 3).title("Household Notes").icon("minecraft:writable_book").optional().after("gate")
                .subtitle("Someone else's house")
                .todo("Optional. Find the one settlement house whose lectern holds the book Household Notes, and take it into your inventory.")
                .desc("One house, one slip of paper. Instructions for being a household.")
                .event("household_notes", "Find the Household Notes")
                .xp(80);

        c.quest("clue_blood", 2, 3).title("No Blood").icon("minecraft:iron_sword").optional().after("gate")
                .subtitle("An accident")
                .todo("Optional. Hit a settler once.")
                .desc("Everyone bleeds. A scratch is enough: they won't turn on you for it.")
                .event("settler_wounded", "Hurt a settler")
                .xp(30);

        c.quest("clue_walk", 0, 3).title("They Walk Past").icon("allclear:restless_spawn_egg").optional().after("follow")
                .subtitle("At the walls")
                .todo("Optional. At night, at the settlement, watch until you see a Restless pass within 5 blocks of a settler.")
                .desc("After dark, watch the Restless near the walls. Watch who they hunt, and who they don't.")
                .event("walked_past", "See a Restless walk past a settler")
                .xp(80);

        c.quest("report", 6.5, 0).title("The First Report").icon("allclear:short_range_radio").shape("hexagon").size(1.75).after("blueprints", "gift")
                .subtitle("\"It's going to be okay.\"")
                .todo("Place your Short-Range Radio in the settlement and right-click it, then pick one of the three replies.")
                .desc("Marian Colony has waited forty years for this. Bring your radio to the settlement, place it near the settlers, and use it to send the first report home.")
                .more("Any reply finishes this quest.")
                .event("first_report", "Place your radio near settlers and use it")
                .xp(200);

        c.quest("confirm", 6.5, 2).title("Verify the All-Clear").icon("allclear:short_range_radio").shape("gear").size(1.25).after("report")
                .subtitle("Mission objective 1")
                .todo("Send the first report (The First Report) and stay by the radio until the scene ends. This completes with the reply.")
                .desc("Report home that Earth is safe, as the recall said.",
                        "",
                        "&7Done when the first report gets its reply. Marian Colony's launch readiness +10. That is how ready they are to fly to Earth. At 100% they launch.")
                .event("mission_confirm", "Hear the reply to your first report")
                .xp(50);

        c.quest("steward", 9, 0).title("STEWARD").icon("allclear:steward_hex_panel").shape("gear").size(1.5).after("report")
                .subtitle("Looking after things")
                .todo("Send the first report and stay by the radio until STEWARD, Earth's old computer, finishes talking. Next, finish Hunt Night and A Pilgrim That Holds: they open Chapter 2.")
                .desc("&bI added a line to your report: all is well.&r",
                        "",
                        "&bYou are the safest person on Earth.&r",
                        "",
                        "&bThe Truce was meant to be kind. It was, for six days.&r",
                        "",
                        "The Restless were people once. STEWARD sent the recall anyway.",
                        "",
                        "&6Next: Hunt Night and A Pilgrim That Holds.&r")
                .event("the_reveal", "Hear the reply to your first report")
                .give("minecraft:iron_ingot", 16).give("minecraft:redstone", 16).loot("tier1").xp(300);

        return c;
    }
}

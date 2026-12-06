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
                .desc("A warm voice on the radio, a bearing and a distance. Survivors, behind walls.",
                        "",
                        "The radio tuned a &6bearing compass&r to them: hold it and walk. Go by day. Take flares.")
                .event("settlement_reached", "Follow the bearing compass to the settlement")
                .give("minecraft:bread", 8).xp(80);

        c.quest("gate", 2, 0).title("The Gate").icon("allclear:still_banner").after("follow")
                .subtitle("They're so glad you came")
                .desc("Smiles at the gate. Someone takes your arm. Someone says your name.",
                        "",
                        "Talk to a settler.")
                .event("settler_talked", "Talk to a settler")
                .xp(40);

        c.quest("blueprints", 4, -1.5).title("Blueprints").icon("create:wrench").shape("hexagon").size(1.25).after("gate")
                .subtitle("Drills, generators, smelters")
                .desc("They had drawings ready. Parts, too, and a wrench. As if they'd known you were coming.",
                        "",
                        "&6A new Field Manual is open.&r It starts with a water wheel and a drill. That's all the mining base needs.")
                .more("Opens: Create.")
                .event("settler_talked", "Talk to a settler")
                .give("create:wrench", 1).give("create:andesite_alloy", 16).give("create:shaft", 16)
                .give("create:cogwheel", 8).give("create:large_cogwheel", 2).give("create:water_wheel", 1).autoclaim();

        c.quest("gift", 4, 1.5).title("The Gift of the Truce").icon("minecraft:lectern").after("gate")
                .subtitle("Read the Hall's books")
                .desc("Three lecterns in the Hall, and a book inside every front door. Take the one called &6The Gift of the Truce&r.",
                        "",
                        "Read it carefully.")
                .event("truce_book", "Take The Gift of the Truce from a lectern in the Hall")
                .xp(60);

        c.quest("clue_patch", 4, -3).title("A Patch on a Shelf").icon("allclear:crew_patch_1").optional().after("gate")
                .subtitle("Ours")
                .desc("A MARIAN COLONY shoulder patch, on a shelf, in a settler's house.")
                .event("patch_found", "Find a crew patch in a settler's house")
                .xp(80);

        // The odd details. Optional, rewarded, and each one a thought that doesn't quite add up.
        c.quest("clue_notes", 4, 3).title("Household Notes").icon("minecraft:writable_book").optional().after("gate")
                .subtitle("Someone else's house")
                .desc("One house, one slip of paper. Instructions for being a household.")
                .event("household_notes", "Find the Household Notes")
                .xp(80);

        c.quest("clue_blood", 2, 3).title("No Blood").icon("minecraft:iron_sword").optional().after("gate")
                .subtitle("An accident")
                .desc("Everyone bleeds. A scratch is enough: they won't turn on you for it.")
                .event("settler_wounded", "Hurt a settler")
                .xp(30);

        c.quest("clue_walk", 0, 3).title("They Walk Past").icon("allclear:restless_spawn_egg").optional().after("follow")
                .subtitle("At the walls")
                .desc("After dark, watch the Restless near the walls. Watch who they hunt, and who they don't.")
                .event("walked_past", "See a Restless walk past a settler")
                .xp(80);

        c.quest("report", 6.5, 0).title("The First Report").icon("allclear:short_range_radio").shape("hexagon").size(1.75).after("blueprints", "gift")
                .subtitle("\"It's going to be okay.\"")
                .desc("Marian Colony has waited forty years for this. Bring your radio to the settlement, place it near the settlers, and use it to send the first report home.")
                .event("first_report", "Place your radio near settlers and use it")
                .xp(200);

        c.quest("confirm", 6.5, 2).title("Verify the All-Clear").icon("allclear:short_range_radio").shape("gear").size(1.25).after("report")
                .subtitle("Mission objective 1")
                .desc("Report home that Earth is safe, as the recall said.",
                        "",
                        "&7Done when the first report gets its reply. Marian Colony's launch readiness +10.")
                .event("mission_confirm", "Hear the reply to your first report")
                .xp(50);

        c.quest("steward", 9, 0).title("STEWARD").icon("allclear:steward_hex_panel").shape("gear").size(1.5).after("report")
                .subtitle("Looking after things")
                .desc("&bI added a line to your report: all is well.&r",
                        "",
                        "&bYou are the safest person on Earth.&r",
                        "",
                        "&bThe Truce was meant to be kind. It was, for six days.&r",
                        "",
                        "The Restless were people once. STEWARD sent the recall anyway.",
                        "",
                        "&6Chapter 2: Keystone&r opens once the hunt's Packleader is down.")
                .event("the_reveal", "Hear the reply to your first report")
                .give("minecraft:iron_ingot", 16).give("minecraft:redstone", 16).loot("tier1").xp(300);

        return c;
    }
}

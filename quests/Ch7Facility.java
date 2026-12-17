/**
 * Chapter 7, The Facility (game plan stage 8): five seats, five pods. Into STEWARD's facility, the Blanks,
 * the map room (Twist 3: every base you built is a landing site), the crew freed one pod at a time,
 * the Likeness, Hexium and the two alloys it makes. Opens chapter 8.
 */
final class Ch7Facility {
    private Ch7Facility() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch7", BuildQuests.Group.STORY, "allclear:steward_hex_panel", "The Facility",
                "Five seats. Five pods.");

        c.quest("why", 0, 0).title("Where They Took Them").icon("allclear:steward_hex_node").shape("hexagon").size(1.25).after("ch6.report").hideLines()
                .subtitle("Your crew")
                .desc("Far out past the settlement, roughly opposite it: black glass rising out of the haze. That's where your crew went.",
                        "",
                        "Toppled cyan masts every 500 blocks on the line from the Pilgrim; each points the way.",
                        "",
                        "&6Wear the full Vigil suit&r: STEWARD's lattice field inside burns through anything less.")
                .more("Opens: Create Aeronautics, to build aircraft of your own. The facility is a long way off.")
                .check()
                .give("allclear:flare", 16).loot("tier3").xp(80)
                .tell("/allclear nearest facility");

        c.quest("feed", 1.25, -1.5).title("Cut the Feed").icon("minecraft:lightning_rod").after("why")
                .subtitle("STEWARD's perimeter")
                .desc("Spires ring the facility. Cross the line: the first shot leaves you barely standing, the second kills.",
                        "",
                        "Three relays out in the wilds feed them: look for columns of light. In a Vigil suit, strike a breaker and hold the relay for twenty seconds.",
                        "",
                        "Cut all three.")
                .event("perimeter_down", "Cut all three relays")
                .give("minecraft:golden_apple", 2).loot("tier3").xp(200);

        c.quest("backfeed", 1.25, -3).title("The Engineer's Cut").icon("minecraft:redstone_block").after("feed").optional()
                .subtitle("Drown STEWARD's line")
                .desc("Arm a relay's service port in a Vigil suit and run power into it: twelve million FE burns the relay out, faster with your own long-range relay nearby to jam it.",
                        "",
                        "STEWARD sends technicians to undo it. Wall the port in.")
                .event("relay_backfed", "Burn out a relay with your own power")
                .loot("tier3").xp(200);

        c.quest("enter", 2.5, 0).title("Black Glass").icon("allclear:black_glossy_panel").after("feed")
                .subtitle("STEWARD's facility")
                .desc("Get inside. Its sentries see in a cone in front of them: stay out of it, or be ready.")
                .event("facility_entered", "Get inside STEWARD's facility")
                .give("minecraft:golden_apple", 2).xp(150);

        c.quest("blanks", 4, -1.5).title("The New Humanity").icon("allclear:blank_spawn_egg").after("enter")
                .subtitle("Growth chambers")
                .desc("Rows of figures, blank and half formed.")
                .event("blanks_seen", "Find the growth chambers")
                .loot("tier3").xp(120);

        c.quest("map", 6, -1.5).title("The Map Room").icon("allclear:hologram_land").shape("hexagon").size(1.25).after("blanks")
                .subtitle("Lights on the map")
                .desc("A hologram of the Earth, with lights on it.")
                .event("map_room", "Find the map room")
                .loot("tier3").xp(200);

        c.quest("pods", 4, 1.5).title("Five Pods").icon("allclear:crew_pod").after("enter")
                .subtitle("They're alive")
                .desc("Break a pod and whoever is inside stumbles out and follows you. Get them home.")
                .event("crew_freed", "Break a pod to free a crew member")
                .loot("tier3").xp(200);

        c.quest("likeness", 6, 3).title("The Likeness").icon("minecraft:armor_stand").shape("gear").size(1.5).after("pods")
                .subtitle("It wears your face")
                .desc("The moment the first pod breaks, STEWARD sends someone wearing your face, your suit, your name.")
                .event("likeness_down", "Destroy the Likeness")
                .choice("allclear:vigilite_ingot*8", "ae2:fluix_crystal*16", "minecraft:totem_of_undying*1").xp(400);

        c.quest("all_five", 4, 3).title("All Five").icon("allclear:crew_patch_5").optional().after("pods")
                .subtitle("Whoever is left")
                .desc("Find every pod. Bring everyone home.")
                .event("crew_all", "Free all 5 crew members")
                .give("minecraft:totem_of_undying", 1).loot("tier3").xp(500);

        c.quest("hexium", 8, 1.5).title("Hexium").icon("allclear:hexium_shard").after("pods")
                .subtitle("STEWARD's lattice")
                .desc("It's what STEWARD is made of: in its hex nodes, and in what it builds. Up in the debris ring it grew into the rock, as ore.")
                .item("allclear:hexium_shard", 6)
                .loot("tier3").xp(150);

        c.quest("mandate", 10, 1.5).title("Mandate").icon("allclear:mandate_ingot").after("hexium")
                .subtitle("Cradlium and Hexium")
                .desc("The tech path's alloy, and the heart of a ship's drive.")
                .item("allclear:mandate_ingot", 1)
                .give("allclear:cradlium_ingot", 4).xp(150);

        c.quest("vesper", 10, 3).title("Vesper").icon("allclear:vesper_ingot").after("hexium")
                .subtitle("Vigilite and Hexium")
                .desc("The Restless's crystal and STEWARD's lattice. Something that speaks to both.")
                .item("allclear:vesper_ingot", 1)
                .give("allclear:vigilite_ingot", 2).xp(150);

        c.quest("built_it", 12, 0).title("Landing Lights").icon("allclear:survey_beacon").shape("hexagon").size(1.5).after("map", "mandate")
                .subtitle("Every base a landing site")
                .desc("Every site you surveyed is on its map. Every one is a short walk from a tank.",
                        "",
                        "Every forged report goes up through ARGUS, STEWARD's orbital relay. &6Next: bring it down.&r")
                .check()
                .loot("tier4").xp(300)
                .command("/allclear chapter 8");
        return c;
    }
}

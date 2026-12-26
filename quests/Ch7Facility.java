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
                .todo("First click the checkmark under Tasks. Then follow the arrow or the Facility Compass from survey pylon to survey pylon, until the screen warns of STEWARD's perimeter.")
                .desc("Black glass, about 3,000 blocks from the Pilgrim. That's where your crew went.",
                        "",
                        "You're here for your crew. You can't stop STEWARD yet: that takes an order it will obey. You'll be back with one.",
                        "",
                        "&6Wear the full Vigil suit&r: STEWARD's lattice field inside burns through anything less.")
                .more("&6Survey pylons&r mark the way: fallen masts with a cyan light, one about every 500 blocks.", "", "The facility is a long way off. You can walk, or fly there in your skiff.", "", "The arrow works without the click. The click gives you flares and opens the next pages.")
                .check()
                .give("allclear:flare", 16).loot("tier3").xp(80)
                .tell("/allclear nearest facility");

        c.quest("feed", 1.25, -1.5).title("Cut the Feed").icon("minecraft:lightning_rod").after("why")
                .subtitle("STEWARD's perimeter")
                .todo("Wear the full Vigil suit. Follow the arrow to 3 shield relays under columns of light. Right-click each breaker, then beat the people STEWARD sends.")
                .desc("Spires ring the facility. Cross the line: the first shot leaves you barely standing, the second kills.",
                        "",
                        "Three &6shield relays&r out in the wilds feed them: look for columns of light. In a Vigil suit, open a breaker and beat the people STEWARD sends to close it.",
                        "",
                        "Cut all three.")
                .event("perimeter_down", "Cut all 3 shield relays")
                .give("minecraft:golden_apple", 2).loot("tier3").xp(200);

        c.quest("backfeed", 1.25, -3).title("The Engineer's Cut").icon("minecraft:redstone_block").after("feed").optional()
                .subtitle("Drown STEWARD's line")
                .todo("Optional. In the full Vigil suit, right-click a shield relay's Relay Service Port, then pipe 12 million FE into it. A Long-Range Relay within 32 blocks speeds it up.")
                .desc("Arm a shield relay's service port in a Vigil suit and run power into it: twelve million FE burns the relay out, faster with your own long-range relay nearby to jam it.",
                        "",
                        "STEWARD sends technicians to undo it. Wall the port in.")
                .event("relay_backfed", "Burn out a shield relay with your own power")
                .loot("tier3").xp(200);

        c.quest("enter", 2.5, 0).title("Black Glass").icon("allclear:black_glossy_panel").after("feed")
                .subtitle("STEWARD's facility")
                .todo("Wear the full Vigil suit (or better) and follow the arrow into STEWARD's facility, once all 3 shield relays are cut.")
                .desc("Get inside. Its sentries see in a cone in front of them: stay out of it, or be ready.")
                .more("Bring a &6shield&r and good food. Each time the alarm rises, it can bring a squad.", "", "&6Sneak&r as you break a Crew Pod and the noise won't raise the alarm. Be ready for a fight when the first one opens.")
                .event("facility_entered", "Walk inside STEWARD's facility in the Vigil suit")
                .give("minecraft:golden_apple", 2).xp(150);

        c.quest("blanks", 4, -1.5).title("The New Humanity").icon("allclear:blank_spawn_egg").after("enter")
                .subtitle("Growth chambers")
                .todo("Inside the facility, follow the arrow to the growth chambers and get within 12 blocks of a Blank (a half-formed figure).")
                .desc("Rows of figures, blank and half formed.")
                .event("blanks_seen", "Get close to a Blank in the growth chambers")
                .loot("tier3").xp(120);

        c.quest("map", 6, -1.5).title("The Map Room").icon("allclear:hologram_land").shape("hexagon").size(1.25).after("blanks")
                .subtitle("Lights on the map")
                .todo("Inside the facility, follow the arrow to the map room and stand within 6 blocks of the hologram of the Earth.")
                .desc("A hologram of the Earth, with lights on it.")
                .event("map_room", "Stand by the hologram in the map room")
                .loot("tier3").xp(200);

        c.quest("pods", 4, 1.5).title("Five Pods").icon("allclear:crew_pod").after("enter")
                .subtitle("They're alive")
                .todo("Inside the facility, follow the arrow to the pods room and break a Crew Pod to free the crew member inside. They follow you.")
                .desc("Break a pod and whoever is inside stumbles out and follows you. Get them home.")
                .more("One pod finishes this quest, but five of them hold your crew. Nobody has to go home yet: they keep up with you while you finish here, even when you fly. Later, lead them to within 12 blocks of the place you sleep, and they stay there.", "", "To leave one somewhere else, &6sneak and right-click&r them: they settle on that spot. Do it again and they follow you.")
                .event("crew_freed", "Break a pod to free a crew member")
                .loot("tier3").xp(200);

        c.quest("likeness", 6, 3).title("The Likeness").icon("minecraft:armor_stand").shape("gear").size(1.5).after("pods")
                .subtitle("It wears your face")
                .todo("Kill the Likeness, a copy of you that appears after you break the first Crew Pod. The arrow points to it.")
                .desc("The moment the first pod breaks, STEWARD sends someone wearing your face, your suit, your name.")
                .event("likeness_down", "Kill the Likeness")
                .choice("allclear:vigilite_ingot*8", "ae2:fluix_crystal*16", "minecraft:totem_of_undying*1").xp(400);

        c.quest("all_five", 4, 3).title("All Five").icon("allclear:crew_patch_5").optional().after("pods")
                .subtitle("Whoever is left")
                .todo("Optional. Break all 5 Crew Pods in the facility to free every crew member.")
                .desc("Find every pod. Bring everyone home.")
                .event("crew_all", "Free all 5 crew members")
                .give("minecraft:totem_of_undying", 1).loot("tier3").xp(500);

        c.quest("hexium", 8, 1.5).title("Hexium").icon("allclear:hexium_shard").after("pods")
                .subtitle("STEWARD's lattice")
                .todo("Have 6 Hexium Shards. The Likeness drops 6. STEWARD Hex Nodes, glowing in the facility's walls, sometimes drop one.")
                .desc("It's what STEWARD is made of: in its hex nodes, and in what it builds. Up in the debris ring (the End) it grew into the rock, as ore. You go there next.")
                .more("&6Hexium Ingot&r: craft 4 shards into a Hexium Lattice, then smelt it in a &6blast furnace&r. You will need ingots for your last suit and for the Keystone.")
                .item("allclear:hexium_shard", 6)
                .loot("tier3").xp(150);

        c.quest("mandate", 10, 1.5).title("Mandate").icon("allclear:mandate_ingot").after("hexium")
                .subtitle("Cradlium and Hexium")
                .todo("Craft a Mandate Ingot (2 Cradlium Ingots and 3 Hexium Shards, shapeless) and have it in your inventory.")
                .desc("The tech path's alloy, and the heart of a ship's drive.")
                .item("allclear:mandate_ingot", 1)
                .give("allclear:cradlium_ingot", 4).xp(150);

        c.quest("vesper", 10, 3).title("Vesper").icon("allclear:vesper_ingot").after("hexium")
                .subtitle("Vigilite and Hexium")
                .todo("Craft a Vesper Ingot (3 Vigilite Shards and 3 Hexium Shards, shapeless) and have it in your inventory.")
                .desc("The Restless's crystal and STEWARD's lattice. Something that speaks to both.")
                .item("allclear:vesper_ingot", 1)
                .give("allclear:vigilite_ingot", 2).xp(150);

        c.quest("built_it", 12, 0).title("Landing Lights").icon("allclear:survey_beacon").shape("hexagon").size(1.5).after("map", "mandate")
                .subtitle("Every base a landing site")
                .todo("Read this page, then click the checkmark under Tasks to complete it. Completing it opens Skyward: bring down ARGUS.")
                .desc("Every site you surveyed is on its map. Every one is a short walk from a tank.",
                        "",
                        "You're done here for now. Take your crew home.",
                        "",
                        "Every forged report goes up through ARGUS, STEWARD's orbital relay. &6Next: bring it down.&r")
                .check()
                .loot("tier4").xp(300)
                .command("/allclear chapter 8");
        return c;
    }
}

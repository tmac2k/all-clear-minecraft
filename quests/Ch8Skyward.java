/**
 * Chapter 8, Skyward (game plan stage 9): nothing has left Earth in forty years. ARGUS (the Ender
 * Dragon, STEWARD's sentinel over the debris ring), the first rocket, and leaving the world. Mission
 * objective 5, landing sites, is optional now: after the map room, completing it is a choice.
 */
final class Ch8Skyward {
    private Ch8Skyward() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch8", BuildQuests.Group.STORY, "ad_astra:tier_1_rocket", "Skyward",
                "Nothing has left Earth in forty years");

        c.quest("sky", 0, 0).title("Nothing Leaves").icon("minecraft:firework_rocket").shape("hexagon").size(1.25).after("ch7.built_it").hideLines()
                .subtitle("Why the Lifeboat was the last")
                .todo("Read this page, then click the checkmark under Tasks to complete it. This opens the Ad Astra and Create Propulsion Field Manuals.")
                .desc("Forty years, and nothing has gone up. Something in orbit sees to that.",
                        "",
                        "&6Find out what. New Field Manuals are open.&r")
                .more("Opens: Ad Astra.")
                .check()
                .loot("tier3").xp(100);

        c.quest("silo", 2, 1.5).title("Lifeboat Silo").icon("minecraft:ender_eye").after("sky")
                .subtitle("The way up")
                .todo("Bring 12 Silo Keys (Eyes of Ender). Follow the arrow to a Lifeboat silo (a stronghold), fill its frame with them and jump in to the debris ring (the End).")
                .desc("Project Lifeboat launched from silos like this. The silo keys still point the way.",
                        "",
                        "On the far side: the debris ring (the End), forty years of wreckage in orbit.")
                .more("Bring a &6Vigilite pickaxe&r (3 Vigilite ingots, 2 sticks). Hexium grows in the pale stone over there, and nothing weaker takes it. You need it for your next suit and for the Keystone: about 140 shards in all.", "", "Make a 13th Silo Key and keep it: the Sky Vane, one of the Keystone's parts, takes one.")
                .event("debris_ring", "Go through a Lifeboat silo to the debris ring (the End)")
                .loot("tier4").xp(200);

        c.quest("argus", 4, 1.5).title("ARGUS").icon("minecraft:dragon_head").shape("gear").size(1.75).after("silo")
                .subtitle("The eye over Earth")
                .todo("Kill ARGUS (the Ender Dragon) on the main island of the debris ring (the End), reached through a Lifeboat silo.")
                .desc("STEWARD's orbital sentinel. The reason nothing has left Earth since the Lifeboat.",
                        "",
                        "Bring it down and the sky is open, and STEWARD loses the relay it forges your reports through.")
                .kill("minecraft:ender_dragon", 1, "Bring down ARGUS")
                .give("allclear:hexium_shard", 8).choice("allclear:vigilite_ingot*8", "mekanism:alloy_atomic*4", "mekanism:jetpack*1").xp(1000);

        // The boss pass (Dec 9): Cataclysm's Ender Guardian as ARGUS's ground station, optional.
        c.quest("guardian", 2, 3.5).title("ARGUS's Keeper").icon("cataclysm:gauntlet_of_guard").shape("gear").optional().after("silo")
                .subtitle("The ground station")
                .todo("Optional. Kill the Ender Guardian (an L_Ender's Cataclysm boss) inside the Ruined Citadel, out in the debris ring (the End). An Explorer's Compass can point to it.")
                .desc("Out on the debris ring, a ruined citadel: where ARGUS was serviced, and the thing that guarded it still stands.",
                        "",
                        "&6Not needed.&r Its gauntlet is worth having.")
                .kill("cataclysm:ender_guardian", 1, "Stop ARGUS's keeper")
                .loot("tier4").xp(600);

        c.quest("rocket", 6, 0).title("A Way Off the World").icon("ad_astra:tier_1_rocket").shape("hexagon").size(1.25).after("argus")
                .subtitle("Steel, fuel, a suit")
                .todo("Build a Tier 1 Rocket (Ad Astra) at a NASA Workbench and have it in your inventory. The Ad Astra Field Manual lists every part.")
                .desc("ARGUS is gone, and the sky is open for the first time in forty years.",
                        "",
                        "&6Build a rocket.&r")
                .more("The &6Ad Astra Field Manual&r walks through it: steel, a workbench, fuel, a suit. Build one even if you have been to the debris ring: you need it for the Moon, and to fly home.")
                .item("ad_astra:tier_1_rocket", 1)
                .loot("tier4").xp(300);

        c.quest("leave", 8, 0).title("Lift-Off").icon("minecraft:elytra").shape("hexagon").size(1.5).after("rocket")
                .subtitle("Leave Earth")
                .todo("Place your Tier 1 Rocket on a Launch Pad (Ad Astra), fuel it, get in and launch. Already done if you went to the debris ring (the End).")
                .desc("Go up. Anywhere off the world counts.")
                .more("Wear a &6space suit&r with oxygen in it: there is no air up there. The fuel is the one a Fuel Refinery makes. The Ad Astra Field Manual shows both.")
                .event("left_earth", "Fly a rocket off Earth")
                .give("allclear:cradlium_block", 2).loot("tier4").xp(500);

        // The Pilgrim refit (docs/lander-flight-analysis.md): optional, on Hexium from the End.
        c.quest("keel", 2, -1.5).title("Lattice Keel").icon("allclear:lattice_keel").optional().after("sky")
                .subtitle("Its own material")
                .todo("Optional. Craft a Lattice Keel: 1 Hexium Ingot, 4 Levitite (Create Aeronautics), 4 Dark Pilgrim Hull Plates. Hexium Ingot: blast a Hexium Lattice (4 Hexium Shards).")
                .desc("Hexium is STEWARD's lattice. Coaxed round a levitite core and fed a signal, it holds up far more than levitite does, and drags far less.",
                        "",
                        "Enough of it could lift something the size of the Pilgrim.")
                .more("A Lattice Keel: one Hexium ingot, four levitite, four dark hull plates. It lifts only while powered.")
                .item("allclear:lattice_keel", 1)
                .xp(200);

        c.quest("pilgrim", 4, -1.5).title("The Pilgrim Flies").icon("allclear:flight_console").shape("hexagon").optional().after("keel")
                .subtitle("Back the way she came")
                .todo("Optional. Holding Lattice Keels, use a Flight Console in the Pilgrim wreck; it says how many she needs. Then fly her from the flight-deck dash (see the flight card).")
                .desc("The Pilgrim brought you down. Take a stack of Lattice Keels to one of her flight consoles: it reads her weight and tells you how many she needs.",
                        "",
                        "Give it enough and the lattice straightens her back. Then take her up.")
                .more("&6Use a flight console in the wreck with the keels in your hand.&r The refit gives you her flight card.")
                .event("pilgrim_refit", "Use a Flight Console in the Pilgrim with enough Lattice Keels")
                .event("pilgrim_flown", "Fly the Pilgrim from her flight-deck dash")
                .loot("tier4").xp(800);

        c.quest("landing", 0, 2).title("Prepare Landing Sites").icon("minecraft:beacon").optional().after("sky")
                .subtitle("Mission objective 5: or is it?")
                .todo("Optional. Sneak and right-click a complete Marian Colony Survey Beacon with an empty hand to send it as a landing site. Do it at 3 different bases.")
                .desc("Marian Colony's orders said to prepare landing sites. STEWARD's map says the same thing.",
                        "",
                        "&7Optional. Completing it raises Marian Colony's launch readiness by 20. You know where they'll land.&r",
                        "",
                        "Now &6sneak with an empty hand and use a complete survey beacon&r to transmit it as a landing site. Three sites completes it.")
                .event("mission_landing", "Transmit 3 survey beacons as landing sites")
                .xp(100);

        c.quest("onward", 10, 0).title("The Last Report").icon("allclear:long_range_relay").shape("hexagon").size(1.5).after("leave")
                .subtitle("The last part")
                .todo("With ARGUS dead, use your Long-Range Relay (or the Port Intercom on Mars) and send any report. Completing it opens the endings, beside The Keystone on the All Clear page.")
                .desc("You've seen everything. ARGUS is down: what you tell Marian Colony now reaches them as you said it.",
                        "",
                        "Whatever you choose to say, this time nothing rewrites it.",
                        "",
                        "&6Send a report from your relay.&r")
                .more("&7A report is due now even if you sent one earlier this chapter.&r")
                .event("report_free", "Send a report from your relay after ARGUS falls")
                .xp(300)
                .command("/allclear chapter 9");

        // The third rung of the suit ladder (docs/questline-review.md). Required: the Keystone order takes it (SuitGates).
        c.quest("sovereign", 4, 4).title("Sovereign Suit").icon("allclear:hexium_chestplate").shape("hexagon").size(1.25).after("silo")
                .subtitle("Earth's oppressor becomes your instrument")
                .todo("Make all 4 Sovereign suit pieces (Hexium armor). For each, join a Sovereign Suit Upgrade, that Vigil suit piece and Hexium Plating (2 Hexium Ingots) at a Smithing Table.")
                .desc("STEWARD only reads an order from a suit it takes for its own. Its lattice grew into the pale stone of the debris ring (the End).",
                        "",
                        "&6At the smithing table: a Sovereign upgrade, a piece of the Vigil suit, a Hexium plating. Four times.&r")
                .more("Hexium lies in the pale stone of the debris ring (the End), and only a &6Vigilite pickaxe&r takes it. You can mine it with ARGUS still overhead.",
                        "",
                        "&6Hexium Ingot&r: craft 4 shards into a Hexium Lattice, then smelt it in a &6blast furnace&r.",
                        "",
                        "&7The upgrade turns up in hold chests. Or: eight Hexium ingots around a diamond block. An upgrade and 2 Hexium ingots make two. With one upgrade found, the whole suit takes 14 ingots, or 56 shards. The Keystone's parts take about 80 more, so bring home about 140.",
                        "",
                        "&6You'll need it to give the Keystone order.&r")
                .more("&6The full set&r: once the spires round the facility are off, STEWARD's watchers and squads take me for one of their own, for a moment longer than they should.")
                .item("allclear:hexium_helmet", 1).item("allclear:hexium_chestplate", 1)
                .item("allclear:hexium_leggings", 1).item("allclear:hexium_boots", 1)
                .choice("allclear:vigilite_ingot*8", "minecraft:netherite_ingot*2", "minecraft:totem_of_undying*1").xp(400);
        return c;
    }
}

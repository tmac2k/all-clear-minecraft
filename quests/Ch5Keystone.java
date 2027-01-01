/**
 * Chapter 5, Keystone (game plan stage 6): what your own government signed. A Keystone Protocol bunker,
 * the seven-day wall, the Protocol, Project Truce's field log (Twist 2: the Restless were the cleanup),
 * STEWARD's directive memo, and the Custodian guarding the vault. Opens chapter 6.
 */
final class Ch5Keystone {
    private Ch5Keystone() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch5", BuildQuests.Group.STORY, "allclear:monitor", "Keystone",
                "What Earth's governments signed");

        // ---------------------------------------------------------------- The Keystone bunker
        c.section("The Keystone bunker");

        c.quest("bunkers", 0, 0).title("Before the War").icon("minecraft:iron_door").shape("hexagon").size(1.25).after("ch4.used_to_be")
                .subtitle("The settlers say not to bother")
                .todo("Follow the arrow to a Keystone bunker, a concrete door in a trench, and squeeze in through the crack. Sneak: its guard, the Custodian, hunts by sound.")
                .desc("\"Those old bunkers aren't safe. There's nothing in them you need.\"",
                        "",
                        "Half-buried concrete, a cracked seal, the Keystone mark on the door. Whoever built these had their own radios once, and didn't trust anyone else's.",
                        "",
                        "&6Find one. New Field Manuals are open.&r")
                .event("bunker_found", "Walk inside a Keystone bunker")
                .loot("tier2").xp(100);

        c.quest("seven", 2, 0).title("Seven Days").icon("allclear:monitor").after("bunkers")
                .subtitle("Six calm, one black")
                .todo("Inside the bunker, follow the arrow to the monitor room and stand within 5 blocks of the wall of screens.")
                .desc("A wall of monitors in the dark. Each one is a day.")
                .event("seven_days_seen", "Stand by the monitor wall in a bunker")
                .xp(80);


        c.quest("core", 2, -1.5).title("Built Not to Trust").icon("allclear:keystone_band_core").shape("gear").optional().after("seven")
                .subtitle("The third part of a radio")
                .todo("Optional. Get a Keystone-Band Core: right-click the Comms Rack in a bunker's archive, or craft one from a Steel Casing (Mekanism), 2 Cradlium Ingots and 2 Redstone.")
                .desc("In the archive, a rack of dead pre-war military radios. One of them still works.")
                .more("&7No rack? A Mekanism steel casing, two Cradlium ingots and two redstone make a rough one.")
                .item("allclear:keystone_band_core", 1)
                .xp(100);
        // Breadth (polish plan B4).
        c.quest("woke", 0, 1.5).title("Something Old").icon("minecraft:observer").optional().after("bunkers")
                .subtitle("Deeper in")
                .todo("Optional. Walk inside a Keystone bunker once you reach the bunkers (the Keystone section). The Custodian wakes and comes for you.")
                .desc("Under your feet, machinery that hasn't moved in forty years starts up.",
                        "",
                        "&6Go deep enough into a bunker to wake it.&r")
                .event("custodian_woke", "Walk inside a Keystone bunker and wake the Custodian")
                .give("minecraft:golden_apple", 1).xp(80);

        c.quest("custodian", 0, 3).title("The Custodian").icon("minecraft:iron_block").shape("gear").size(1.5).optional().after("woke")
                .subtitle("Still on guard")
                .todo("Optional. Kill The Custodian, the slow guardian that wakes in a Keystone bunker. Sneak so it can't hear you.")
                .desc("Something old still guards the vault. Pre-war, military, loyal to orders nobody is left to give. It doesn't care whether you carry the edit.",
                        "",
                        "It's slow, nearly blind, and it doesn't stop. It hunts by sound: &6sneak&r and it has to find you by touch. Climb out of reach and it stamps you down.",
                        "",
                        "There is only one. If a friend stopped it without you, walk into the bunker and it counts for you too.")
                .event("custodian_down", "Stop the Custodian")
                .give("allclear:cradlium_ingot", 6).give("minecraft:diamond", 4).choice("allclear:hexium_shard*1", "mekanism:ingot_osmium*16", "minecraft:enchanted_golden_apple*1").xp(400);

        c.quest("concord", 2, 1.5).title("Concord").icon("allclear:concord_ingot").optional().after("bunkers")
                .subtitle("Cradlium, Vigilite, source")
                .todo("Optional. Craft a Concord Ingot: 1 Cradlium Ingot, 4 Vigilite Shards and 1 Accord Gem (Ars Nouveau), shapeless in a crafting table.")
                .desc("The ground's metal, the Restless's crystal, and the source that binds them to each other. It rings when you strike it.",
                        "",
                        "&6Forge a Concord ingot.&r Forging it once keeps one ending open.")
                .event("forged_concord", "Craft a Concord Ingot")
                .loot("tier2").xp(150);

        c.quest("protocol", 4, -1.5).title("The Keystone Protocol").icon("minecraft:written_book").after("seven")
                .subtitle("Escape. Cleanup. Recall.")
                .todo("Follow the arrow to the lectern in the bunker's archive and open or take the book, The Keystone Protocol. Then right-click the Comms Rack across the room.")
                .desc("On a lectern in the archive: the Protocol itself, with every signature.")
                .more("The Comms Rack is the old radio cabinet in the same room. It gives you a &6Keystone-Band Core&r. You need one later for a radio of your own.")
                .event("protocol_read", "Open or take the Keystone Protocol at its lectern")
                .loot("tier2").xp(120);

        c.quest("memo", 4, 0).title("Directive Review").icon("allclear:steward_hex_panel").optional().after("protocol", "field_log")
                .subtitle("STEWARD's own notes")
                .todo("Optional. In a Keystone bunker's monitor room, open or take the book Memo: Directive Review from the lectern in the middle aisle.")
                .desc("A memo STEWARD wrote to itself, about its directive.")
                .event("directive_read", "Open or take the directive memo at its lectern")
                .xp(80);

        c.quest("field_log", 4, 1.5).title("The Field Log").icon("minecraft:writable_book").shape("hexagon").size(1.25).after("seven")
                .subtitle("What STEWARD knew")
                .todo("Follow the arrow to the lectern at the end of the desks in the monitor room. Open or take the book, Project Truce: Field Log.")
                .desc("Project Truce's field log, kept by STEWARD. You know what the Truce did. Read it to the end, and look at day three.")
                .event("field_log_read", "Open or take the Truce field log at its lectern")
                .loot("tier2").xp(150);

        // The boss pass (Dec 9): the Warden, recast as the war's first listening weapon, on the main line.
        c.quest("listener", 5.5, 3).title("The First Listener").icon("minecraft:sculk_shrieker").shape("gear").size(1.5).after("field_log")
                .subtitle("Where they learned it")
                .todo("Wear your Vigil suit. Follow the arrow down to an Ancient City and step on Sculk Shriekers until The First Listener (the Warden) comes. Kill it; be within 48 blocks.")
                .desc("Before the Truce, the war built something to hunt in the dark by sound alone. The Restless hear the way they do because of it.",
                        "",
                        "&6Find a deep city of sculk and put the First Listener down.&r")
                .more("Deep under mountains, below the deepslate line. An Explorer's Compass can point to an Ancient City. Shriekers call it up; every step you take, it hears.",
                        "",
                        "&6Sneak&r. Throw things to pull it off. Wool on the floor muffles you. When it charges its voice, get behind stone.",
                        "",
                        "&7In co-op, everyone close enough to fight it gets the credit.&r")
                .event("listener_down", "Put down the First Listener")
                .give("minecraft:golden_apple", 2).choice("allclear:vigilite_ingot*4", "minecraft:echo_shard*4", "minecraft:enchanted_golden_apple*1").xp(500);

        c.quest("signed", 7, 0).title("Signed").icon("minecraft:paper").shape("hexagon").size(1.5).after("protocol", "field_log", "listener", "lab_reactor")
                .subtitle("Full authority")
                .todo("Read both books in a bunker, The Keystone Protocol and Project Truce: Field Log, kill The First Listener, and reach CRADLE-01's Reactor Hall. This opens Chapter 3: Line of Sight.")
                .desc("Your own government gave STEWARD the authority. On day three STEWARD saw what the Truce was doing, wrote \"Continue\", and let day seven happen.",
                        "",
                        "And STEWARD called Marian Colony home anyway. You need a radio that doesn't go through it.",
                        "",
                        "&6Chapter 3: Line of Sight&r is open.")
                .event("keystone_signed", "Open or take both the Protocol and the field log")
                .loot("tier2").xp(250)
                .command("/allclear chapter 6");

        // Line of Sight, the net: the regional exchange.
        c.quest("exchange", 0, -1.5).title("Regional Exchange").icon("allclear:comms_rack").shape("gear").optional().after("bunkers")
                .subtitle("Still in service")
                .todo("Optional. Use your radio and pick the Regional Exchange. Go down the steps, follow the arrow and right-click Set 5. Bring a light.")
                .desc("A small bunker about 1,900 m out: the county net's exchange. Dark, and not empty.",
                        "",
                        "On the far wall is the one set built not to trust the rest. Wake it: it keeps a &6Keystone-Band Core&r.")
                .event("net_station_5", "Right-click Set 5 in the regional exchange")
                .give("minecraft:golden_carrot", 8).xp(250);

        return c;
    }
}

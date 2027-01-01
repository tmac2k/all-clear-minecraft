/**
 * Chapter 3, Dig In (game plan stage 3): the mission goes on, now that the player knows whose mission
 * it is. Earth's metal, a Cradlium tool, and a mining base the survey beacon signs off: mission
 * objectives 2 and 3. STEWARD helps the whole way, and marks the base as Marian Colony's first landing site.
 */
final class Ch3DigIn {
    private Ch3DigIn() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch3", BuildQuests.Group.STORY, "allclear:cradlium_ingot", "Dig In",
                "The mission goes on. Whose mission?");

        // ---------------------------------------------------------------- Cradlium and the Cradle suit
        c.section("Cradlium and the Cradle suit");

        c.quest("goes_on", 0, 0).title("The Mission Goes On").icon("allclear:steward_hex_panel").shape("hexagon").size(1.25).after("ch2.steward", "ch1.pilgrim", "ch1.hunt")
                .subtitle("Now you know")
                .todo("Read this page, then click the checkmark under Tasks to complete it.")
                .desc("The settlers are STEWARD's, and so is the only radio that reaches Mars. Your report went home with its words in it.",
                        "",
                        "A radio of your own takes Cradlium and machines. Start with a mast. Somewhere out there, your crew are alive.",
                        "",
                        "&6Dig in. New Field Manuals are open.&r")
                .more("Opens: every mod except Ad Astra.",
                        "",
                        "&7Too many machines? One path: a diamond pickaxe, Cradlium from deep down, the Cradle suit, then a survey beacon, Create's water wheel, a mechanical drill, a chest and a furnace. That finishes the chapter. The rest can wait.")
                .check()
                .xp(50);

        // The first rung of the suit ladder (docs/questline-review.md): diamond, Cradlium, the Cradle suit.
        c.quest("edge", 2, 0).title("A Harder Edge").icon("minecraft:diamond_pickaxe").after("goes_on")
                .subtitle("Diamond, or nothing")
                .todo("Have 1 Diamond Pickaxe: mine diamonds near height Y -59 (press F3 to see your Y) and craft one.")
                .desc("What Marian Colony wants lies in rock that iron only scratches.",
                        "",
                        "Find diamonds and make a &6diamond pickaxe&r. It's loud. Dig fast, and don't linger.")
                .item("minecraft:diamond_pickaxe", 1)
                .give("minecraft:torch", 16).xp(60);

        // Breadth (polish plan B4): side quests on mechanics the mod already has.
        c.quest("cradlite", 4, -1.5).title("Orange in the Dark").icon("allclear:raw_cradlium").optional().after("edge")
                .subtitle("The first glint")
                .todo("Optional. Mine Cradlite Ore (orange glow, near height Y -40) with a diamond pickaxe and pick up the Raw Cradlium.")
                .desc("Deep down, below the old bedrock line, the stone runs orange.",
                        "",
                        "&6Mine Cradlite with a diamond pickaxe.&r")
                .event("cradlite_found", "Mine Cradlite ore with a diamond pickaxe")
                .give("minecraft:torch", 32).xp(60);

        c.quest("deep", 4, 0).title("Deep Rock").icon("allclear:cradlite_ore").after("edge")
                .subtitle("Below the deepslate line")
                .todo("Have 1 Raw Cradlium: mine Cradlite Ore, which glows orange, with a diamond pickaxe. Look round height Y -40 (press F3 to see your Y).")
                .desc("&6Cradlite&r forms only where life, water and moving continents have worked rock for billions of years. Mars has none.",
                        "",
                        "Deep in the deepslate, in cave walls too. Its veins glow faintly. Iron only scratches it: bring the diamond pickaxe.")
                .item("allclear:raw_cradlium", 1)
                .give("minecraft:torch", 16).xp(60);

        c.quest("ingot", 6, 0).title("Cradlium").icon("allclear:cradlium_ingot").after("deep")
                .subtitle("What the recall promised")
                .todo("Smelt Raw Cradlium in a furnace and have 4 Cradlium Ingots.")
                .desc("Smelt it. This is what Marian Colony is running out of, and what made them believe the recall.")
                .more("Bring home all you find. The beacon, the Mk II Multi-Tool, a Cradlium pickaxe and the whole Cradle suit take 26 ingots. Much later, the Keystone's parts take about 70 more.")
                .item("allclear:cradlium_ingot", 4)
                .xp(80);

        c.quest("mk2", 8, -3).title("Mk II Multi-Tool").icon("allclear:marian_multitool_mk2").after("ingot")
                .subtitle("A better tool")
                .todo("Have 1 Marian Colony Multi-Tool Mk II: craft your Multi-Tool with 4 Cradlium Ingots (3 above it, 1 below).")
                .desc("Reforge the multi-tool with Cradlium: diamond grade, and still silent when you take it slow.")
                .item("allclear:marian_multitool_mk2", 1)
                .give("allclear:flare", 4).xp(60);

        c.quest("upgrade", 8, -1.5).title("Plate and Pattern").icon("allclear:cradle_upgrade_template").after("ingot")
                .subtitle("The suit, made to last")
                .todo("Have 1 Cradle Suit Upgrade (craft 4 Cradlium Ingots round a diamond) and 1 Cradlium Plating (craft 2 Cradlium Ingots, one above the other).")
                .desc("Your survey suit was built for a walk on a quiet world. Make it more.",
                        "",
                        "Craft a &6Cradle suit upgrade&r (four Cradlium ingots around a diamond) and a &6Cradlium plating&r (two ingots).",
                        "",
                        "&7Each suit piece uses up one upgrade.")
                .more("Copy it first: an upgrade and 2 Cradlium ingots make two. Copied that way, the whole suit takes 18 Cradlium ingots and 1 diamond.")
                .item("allclear:cradle_upgrade_template", 1).item("allclear:cradlium_plating", 1)
                .xp(80);

        c.quest("suit", 10, -1.5).title("Cradle Suit").icon("allclear:cradlium_chestplate").shape("hexagon").size(1.25).after("upgrade")
                .subtitle("Earth sustains you")
                .todo("At a Smithing Table, combine a Cradle Suit Upgrade, a piece of the Survey Suit you woke in, and Cradlium Plating (see Plate and Pattern). Make all 4 pieces.")
                .desc("At a &6smithing table&r: an upgrade, a piece of your suit, a plating. Four times.",
                        "",
                        "It's still Marian Colony's suit. Now it holds against claws.",
                        "",
                        "&7Lost a piece of the survey suit? Iron or diamond armour takes the plating too.")
                .more("&6The full set&r: my digging makes half the noise, and underground the visor chimes softly at the nearest Cradlite, Vigilite or diamond.")
                .item("allclear:cradlium_helmet", 1).item("allclear:cradlium_chestplate", 1)
                .item("allclear:cradlium_leggings", 1).item("allclear:cradlium_boots", 1)
                .choice("create:andesite_alloy*32", "minecraft:diamond*4", "minecraft:ender_pearl*8").xp(200);

        // D2: a radio of my own, in three parts.
        c.quest("mast", 6, 1.5).title("A Mast of My Own").icon("allclear:relay_mast").shape("gear").optional().after("ingot")
                .subtitle("The first part of a radio")
                .todo("Optional. Have 1 Cradlium Mast: craft 2 lightning rods with 4 Cradlium Ingots.")
                .desc("A radio that reaches Mars needs a mast that doesn't belong to STEWARD. Start there.")
                .item("allclear:relay_mast", 1)
                .give("minecraft:lightning_rod", 4).xp(80);

        c.quest("stockpile", 8, 1.5).title("A Stockpile for Marian Colony").icon("allclear:cradlium_block").optional().after("ingot")
                .subtitle("For later")
                .todo("Optional. Craft 1 Block of Cradlium from 9 Cradlium Ingots and keep it in your inventory.")
                .desc("Marian Colony's vault is nearly empty. Put some aside. Once you build your own relay, in Chapter 3, it can send this home.")
                .item("allclear:cradlium_block", 1)
                .xp(120);

        c.quest("listener", 2, 1.5).title("Blind, Not Deaf").icon("allclear:listener_spawn_egg").optional().after("goes_on")
                .subtitle("Something new in the dark")
                .todo("Optional. Kill 1 Listener, the eyeless Restless that hunts by sound.")
                .desc("Some of them have lost their eyes, and grown ears to make up for it. A &6Listener&r can't see you at all, and smells you only up close. It hears you from twice as far, and it never sleeps.",
                        "",
                        "And a warning: loud work carries. Breaking blocks out loud, the hull cutter. Too much in a day and a pack follows the noise home at dusk. You'll feel it coming. Sneaking with the multi-tool is silent, but slow.")
                .kill("allclear:listener", 1, "Kill a Listener")
                .loot("tier1").xp(150);

        c.quest("scorch", 2, 3).title("The Scorch (the Nether)").icon("minecraft:obsidian").optional().after("goes_on")
                .subtitle("Where the war ended")
                .todo("Optional. Build a Nether portal (obsidian frame, lit with flint and steel) and step through into the Scorch (the Nether).")
                .desc("Create's blaze burners need blaze rods, and blazes live on the far side of the pre-war transit gates (an obsidian frame, lit).",
                        "",
                        "On the far side, the war's last battlefield is still burning. Vigilite runs through its rock, and only a Cradlium pickaxe takes it.")
                .event("scorch", "Step through a lit transit gate (an obsidian frame)")
                .give("minecraft:golden_carrot", 6).xp(150);

        c.quest("fortress", 4, 3).title("Black Brick").icon("minecraft:nether_bricks").optional().after("scorch")
                .subtitle("What the war left standing")
                .todo("Optional. In the Scorch (the Nether), walk into the halls of a Nether fortress. An Explorer's Compass can point to one.")
                .desc("Nether brick halls nobody on Earth remembers building. Blazes guard them.",
                        "",
                        "&6Find a fortress.&r Blaze rods make eyes of ender, and the Keystone will want one.")
                .task(new BuildQuests.Task("advancement", "minecraft:nether/find_fortress", 1, "Find a Nether fortress"))
                .loot("tier2").xp(120);

        // Line of Sight, the net: the rooftop relay and the wilderness tower.
        c.quest("rooftop", 6, 3).title("County Relay").icon("minecraft:ladder").optional().after("goes_on")
                .subtitle("Six floors, and the stairs are gone")
                .todo("Optional. Use your radio and pick the County Relay. Follow the arrow to its roof, by ladder or by skiff, and throw the breaker.")
                .desc("A relay office about 700 m out, with a bite out of one corner. The stairs stop at the first floor. After that it is ladders, a floor with a gap in it, and two floors of scaffold up the outside.",
                        "",
                        "The breaker is on the roof. Throw it and the relay sweeps the county, and lights a pad for a landing.")
                .event("net_station_2", "Throw the breaker on the relay office roof")
                .give("minecraft:spyglass", 1).xp(120);

        c.quest("tower", 8, 3).title("Tower 3").icon("minecraft:blast_furnace").shape("gear").optional().after("rooftop")
                .subtitle("Stay with her")
                .todo("Optional. Use your radio and pick Tower 3. Throw the starter lever, then beat everything that comes to the noise.")
                .desc("A lattice tower about 1,100 m out, and a generator in its hut. The engine charges the tower's bank, and it is very loud.",
                        "",
                        "Stop the pack she calls and the bank fills. Then the tower gives up its spare &6Cradlium Mast&r.")
                .event("net_station_3", "Start the tower generator and beat what comes")
                .give("minecraft:cooked_beef", 8).xp(200);

        // ---------------------------------------------------------------- The mining base
        c.section("The mining base");
        c.quest("beacon", 0, 0).title("Survey Beacon").icon("allclear:survey_beacon").shape("hexagon").size(1.25).after("ingot")
                .subtitle("The heart of a mining base")
                .todo("Craft a Marian Colony Survey Beacon (glass, 4 iron ingots, 1 Cradlium Ingot, redstone) and place it where you'll mine.")
                .desc("Marian Colony's survey teams set one down wherever they meant to dig. It tells you what a base still lacks.",
                        "",
                        "&6Craft a survey beacon and place it where you'll mine.&r Right-click it any time to see what is missing.")
                .more("Within 12 blocks it looks for &6a drill&r, &6storage&r, &6smelting&r and &6power&r.",
                        "",
                        "The simple way: Create's &6mechanical drill&r on a &6water wheel&r, a chest, and a furnace. (Oritech's deep drill, millstones, pulverizers and generators count too.)",
                        "",
                        "It also reports the nearest Cradlite within 24 blocks.")
                .event("beacon_placed", "Place a survey beacon")
                .xp(60);

        c.quest("gift", 0, -1.5).title("Another Gift").icon("minecraft:chest").optional().after("beacon")
                .subtitle("From a friend")
                .todo("Optional. Place your first survey beacon. About 10 seconds later a chest with a cyan light appears beside it.")
                .desc("A chest that wasn't there a minute ago, with a cyan light on top. Exactly what you needed.",
                        "",
                        "Left before it came? Go back to your beacon and wait there.")
                .event("steward_cache", "Find STEWARD's cache")
                .xp(20);

        c.quest("helpers", 2, 3).title("Helping Hands").icon("allclear:facsimile_spawn_egg").optional().after("beacon")
                .subtitle("They never tire")
                .todo("Optional. Place your first survey beacon and wait about 30 seconds: 2 settlers come to your base.")
                .desc("Two settlers walk up to your base. They don't eat. They don't sleep. They're here to help.",
                        "",
                        "Left before they came? Go back to your beacon and wait there.")
                .event("base_settlers", "Wait for 2 settlers to walk to your base")
                .xp(20);

        c.quest("mine", 2, -1.5).title("A Working Mine").icon("create:mechanical_drill").shape("gear").size(1.25).after("beacon")
                .subtitle("Mission objective 2")
                .todo("Within 12 blocks of your survey beacon, place a drill (Create's Mechanical Drill, or any miner or quarry) and a chest or barrel. Then right-click the beacon.")
                .desc("A drill and somewhere to put what it digs, beside the beacon.",
                        "",
                        "&7Establish mining: Marian Colony's launch readiness +10.")
                .event("base_mining", "Use the beacon with a drill and storage within 12 blocks")
                .give("minecraft:diamond", 2).loot("tier1").xp(150);

        c.quest("power", 2, 1.5).title("Smelters and Power").icon("minecraft:blast_furnace").shape("gear").size(1.25).after("beacon")
                .subtitle("Mission objective 3")
                .todo("Within 12 blocks of your survey beacon, place a furnace and a power source (Create's Water Wheel, or any generator or solar panel). Then right-click the beacon.")
                .desc("Something to smelt with and something to power it, beside the beacon.",
                        "",
                        "&7Resources, power, technology: Marian Colony's launch readiness +10.")
                .event("base_power", "Use the beacon with smelting and power within 12 blocks")
                .give("minecraft:redstone_block", 2).loot("tier1").xp(150);

        // B4: machines make noise.
        c.quest("mill", 4, 3).title("They Can Hear the Mill").icon("allclear:cradlium_baffle").optional().after("mine")
                .subtitle("Louder than I ever was")
                .todo("Optional. Keep machines running near you (drills, mills, generators) until they make half a night pack's worth of noise in a day. A thought tells you.")
                .desc("Running machines are noise. A loud factory brings the night's pack, and it goes for the loudest machine, not for me.",
                        "",
                        "&6Cradlium baffles&r walled round a machine muffle it. &6Flood strips&r, fed with power, keep them back at night.")
                .event("machine_heat_half", "Run machines until they get loud")
                .give("allclear:cradlium_baffle", 8).xp(60);

        c.quest("flood", 6, 3).title("Lights That Don't Burn Out").icon("allclear:flood_strip").optional().after("mill")
                .subtitle("A flare that drinks power")
                .todo("Optional. Have 1 Flood Strip: craft a Cradlium Ingot, 2 glowstone dust, 2 copper ingots and redstone (makes 4).")
                .desc("Fed with power, a flood strip lights the dark all night. The Restless back away from it, as from a flare, until they get used to it.")
                .item("allclear:flood_strip", 1)
                .xp(40);

        c.quest("landing", 4, 0).title("Marked for Landing").icon("minecraft:beacon").shape("hexagon").size(1.5).after("mine", "power", "suit")
                .subtitle("\"Lovely work.\"")
                .todo("Finish the quests before this one, then right-click your survey beacon with a drill, storage, a furnace and power within 12 blocks. If you already did, it completes itself.")
                .desc("&bI've marked this site for the colony's first landing.&r",
                        "",
                        "That's what you came here to do. Isn't it?",
                        "",
                        "Next: The Quiet Earth. Its first page is Forty Years.")
                .event("landing_marked", "Use the beacon with a drill, storage, smelting and power")
                .xp(250)
                .command("/allclear chapter 4");

        // D1: STEWARD's Offer, the siege of the first mine.
        c.quest("offer", 6, -1.5).title("STEWARD's Offer").icon("allclear:steward_hex_panel").optional().secret().after("landing")
                .subtitle("A friend in the dark")
                .todo("Optional. The night after your base is marked, it is attacked. When STEWARD offers help in chat, click either answer.")
                .desc("It's offering to help. It always is.")
                .event("offer_answered", "Answer STEWARD's offer in chat")
                .xp(80);

        c.quest("held", 8, -2.25).title("We Held It").icon("minecraft:shield").optional().secret().after("offer")
                .subtitle("Nothing of its on my roof")
                .todo("Optional. When STEWARD offers help during the attack, click [We'll hold] (or don't answer), and keep your survey beacon standing until morning.")
                .desc("Held the base till morning, without STEWARD's help.")
                .event("base_held", "Hold the base until dawn")
                .loot("hold").loot("tier2").xp(250);

        c.quest("protected", 8, -0.75).title("Protected").icon("allclear:facsimile_spawn_egg").optional().secret().after("offer")
                .subtitle("Just keeping an eye on things")
                .todo("Optional. When STEWARD offers help during the attack on your base, click [Let it post a watcher] in chat.")
                .desc("One of its people on your roof. Nothing comes for this base now.")
                .event("steward_offer_accepted", "Let STEWARD post a watcher")
                .xp(50);

        return c;
    }
}

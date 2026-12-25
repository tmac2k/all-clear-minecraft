/**
 * Chapter 4, The Quiet Earth (game plan stage 4): forty years of quiet, and what lives in it. The holds
 * the Restless built, Vigilite and the lens that shows them, the Choir, and seeing them mourn. Opens
 * chapter 5 (Keystone, and the Accord).
 */
final class Ch4QuietEarth {
    private Ch4QuietEarth() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch4", BuildQuests.Group.STORY, "allclear:vigilite_shard", "The Quiet Earth",
                "Forty years of quiet, and what lives in it");

        // ---------------------------------------------------------------- The Quiet Earth: holds and Vigilite
        c.section("The Quiet Earth: holds and Vigilite");

        c.quest("quiet", 0, 0).title("Forty Years").icon("minecraft:spyglass").shape("hexagon").size(1.25).after("ch3.landing")
                .subtitle("Go and look")
                .todo("Read this page, then click the checkmark under Tasks to complete it.")
                .desc("STEWARD will answer anything you ask, and you can't believe a word of it. So go and see for yourself.",
                        "",
                        "Out past the settlement there are towers, forts and keeps that were never on any pre-war map.",
                        "",
                        "&6Go out and look.&r")
                .more("And you still need a radio of your own. Whatever you learn out there about what happened, you'll want it before you talk to Marian Colony.")
                .check()
                .give("allclear:flare", 8).xp(40)
                .tell("/allclear nearest first_settlers");

        c.quest("first_settlers", 0, 3).title("The First Settlers").icon("minecraft:lectern").optional().after("quiet")
                .subtitle("Smoke from chimneys")
                .todo("Optional. Find a village with people in it (bearing in chat), right-click one of them, and read Instructions for Settlers on the lectern in the middle.")
                .desc("Most of the villages out here are empty. Beds made, nobody home. But one of them has smoke.",
                        "",
                        "&7They won't hurt you. Don't hurt them. Right-click twice to swap: they take food, light and tools.&r")
                .event("first_settler_talked", "Right-click someone who lives in a village")
                .event("doc_instructions", "Read Instructions for Settlers on the village lectern")
                .give("minecraft:bread", 6).give("minecraft:honey_bottle", 2).xp(100);

        c.quest("hold", 2, 0).title("The Holds").icon("minecraft:cobblestone_wall").after("quiet")
                .subtitle("What they built")
                .todo("Wear armor, follow the arrow and walk inside a hold: a ruin, fort or camp full of Restless. Any hold counts.")
                .desc("The Restless build. Huge, communal, no lights. &6By day they doze inside&r, in the dark: half deaf, and nearly blind unless you're right in front of them. A noise wakes them, and wakes the next. &6By night they're wide awake.&r",
                        "",
                        "Enter a hold.")
                .more("No arrow, or want a different hold? &6Explorer's Compass&r: craft a Compass with 4 Cracked Stone Bricks on its sides and 4 Cobwebs in the corners. Right-click it and pick any Dungeons Arise place: they are all holds.")
                .event("hold_entered", "Enter a Restless hold")
                .xp(80);

        c.quest("mourn", 2, -1.5).title("They Mourn").icon("minecraft:decorated_pot").optional().after("hold")
                .subtitle("At dawn")
                .todo("Optional. At sunrise, stand still near a grave behind the settlement houses while the Restless gather to mourn there.")
                .desc("Watch them at first light, near one of the old graves behind the houses. Hold still. Let them grieve.")
                .event("saw_mourning", "Watch the Restless mourn at a grave at first light")
                .xp(120);

        // Breadth (polish plan B4): the Atlas's first milestone, met on the way.
        c.quest("five_holds", 2, 1.5).title("Five Kinds").icon("minecraft:mossy_stone_bricks").optional().after("hold")
                .subtitle("Who builds like this?")
                .todo("Optional. Enter 5 different kinds of hold. Track them in the quest book: Atlas and Aftermath, then Atlas.")
                .desc("Towers, camps, temples, a lighthouse: all built together, by people who can't remember being people.",
                        "",
                        "&6Enter five different kinds of hold.&r The Atlas keeps count.")
                .event("holds_5", "Enter 5 different kinds of hold")
                .loot("hold").xp(150);

        // The second rung of the suit ladder: a Cradlium pick, Vigilite from the Scorch, the Vigil suit.
        c.quest("pick", 4, -3).title("A Pick That Bites").icon("allclear:cradlium_pickaxe").after("hold")
                .subtitle("Cradlium, three ingots")
                .todo("Craft a Cradlium Pickaxe (3 Cradlium Ingots and 2 sticks, like any pickaxe) and have it in your inventory.")
                .desc("Vigilite shrugs off diamond. A &6Cradlium pickaxe&r takes it.",
                        "",
                        "The holds keep a little in their stores. The rest is in the Scorch (the Nether), past a transit gate (a Nether portal).")
                .item("allclear:cradlium_pickaxe", 1)
                .give("minecraft:obsidian", 10).xp(80);

        c.quest("shards", 4, 0).title("Vigilite").icon("allclear:vigilite_shard").after("hold")
                .subtitle("Pale green")
                .todo("Collect 4 Vigilite Shards. Follow the arrow to a hold and search its chests, or mine Vigilite Ore in the Scorch (the Nether) with a Cradlium Pickaxe.")
                .desc("A crystal the Truce edit lays down wherever the Restless have gathered for decades. It's in the holds' stores, and sometimes on them. The Scorch has the most: pale green ore in the netherrack, at almost any height. Diamond won't take it: bring a Cradlium pickaxe.")
                .more("The arrow moves on to a new hold once you have left the last one behind.", "", "Bring home all you find: the whole Vigil suit takes 56 shards. Much later, the Keystone's parts take about 84 more. Take every &6Vigil Suit Upgrade&r you see in a chest too.")
                .item("allclear:vigilite_shard", 4)
                .xp(60);

        // Game plan 30 (chapter 4 thin): a holds branch, all optional, on events and kills that already exist.
        c.quest("elder", 4, 3).title("Who Keeps a Hold").icon("minecraft:bell").optional().after("hold")
                .subtitle("The Elder")
                .todo("Optional. Kill an Elder, the tougher Restless that lives inside some holds. An Illager Fort or a Plague Asylum has one.")
                .desc("Some holds have an Elder or two: as tough as a Packleader, without the noise about it.",
                        "",
                        "Kill one, by day if you're wise, before the hold wakes round it.")
                .event("elder_killed", "Kill a hold's Elder")
                .loot("hold").xp(120);

        c.quest("vigil_ingot", 6, -3).title("Pale Green Metal").icon("allclear:vigilite_ingot").after("pick")
                .subtitle("Four shards to an ingot")
                .todo("Have 4 Vigilite Ingots. Craft 4 shards into Unrefined Vigilite and smelt it in a furnace: each one makes 1 ingot.")
                .desc("Press four shards together and smelt the lump. It rings when you set it down.")
                .item("allclear:vigilite_ingot", 4)
                .xp(100);

        c.quest("crystal", 6, -4.5).title("Tuned to Them").icon("allclear:tuning_crystal").shape("gear").optional().after("vigil_ingot")
                .subtitle("The second part of a radio")
                .todo("Optional. Craft a Vigilite Tuning Crystal: 2 Vigilite Shards, 2 Vigilite Ingots and an Amethyst Shard. You'll need it later for the Long-Range Relay.")
                .desc("The green crystal grows where the Truce bond is strongest. Whatever carries on that bond, STEWARD doesn't filter.")
                .item("allclear:tuning_crystal", 1)
                .xp(100);

        c.quest("lens", 6, 0).title("The Lens").icon("allclear:vigilite_lens").shape("hexagon").size(1.25).after("shards")
                .subtitle("See them through walls")
                .todo("Craft a Vigilite Lens: 3 Copper Ingots around a Vigilite Shard, with a stick below.")
                .desc("Set a shard in copper. Hold it and every Restless within 24 blocks glows, even through stone.",
                        "",
                        "It hums when they're near.")
                .item("allclear:vigilite_lens", 1)
                .xp(100);

        c.quest("choir", 6, 1.5).title("The Choir").icon("allclear:vigilite_heart").shape("gear").size(1.5).after("hold")
                .subtitle("Inside any hold")
                .todo("Follow the arrow into a hold. A glowing green heart grows there, with six Restless round it. Break the heart.")
                .desc("It grows 10 to 18 blocks from you once you're inside. The arrow shows it. No heart? &6Try another hold.&r",
                        "",
                        "While the &aheart&r stands they heal and shrug off blows. Break the heart.")
                .event("choir_broken", "Break the glowing green heart inside a hold")
                .give("minecraft:golden_apple", 2).choice("allclear:vigilite_shard*4", "create:brass_ingot*16", "minecraft:golden_apple*3").xp(300);

        c.quest("clear", 6, 3).title("Clear a Hold").icon("minecraft:iron_sword").optional().after("elder")
                .subtitle("Room by room")
                .todo("Optional. Kill 12 Restless.")
                .desc("A hold's spawners stop at six close by. Thin them out, then go deeper: twelve Restless, and the stores are yours to empty.",
                        "",
                        "&7A noise in one room wakes the next. Close doors behind you.&r")
                .kill("allclear:restless", 12, "Kill 12 Restless")
                .loot("tier2").loot("hold").xp(200);

        c.quest("pattern", 8, -3).title("A Pattern in the Holds").icon("allclear:vigil_upgrade_template").after("vigil_ingot")
                .subtitle("They kept one for you")
                .todo("Have a Vigil Suit Upgrade (from the chests in holds, or 8 Vigilite Ingots around a Diamond Block) and a Vigilite Plating (2 ingots, stacked).")
                .desc("The Restless keep the pattern for this in their stores: a &6Vigil Suit Upgrade&r, in the chests of any hold.",
                        "",
                        "&7No hold near you? Eight Vigilite ingots around a diamond block make one. Two more ingots copy it.")
                .item("allclear:vigil_upgrade_template", 1).item("allclear:vigilite_plating", 1)
                .xp(100);

        c.quest("seen", 8, -1.5).title("Through the Walls").icon("minecraft:tinted_glass").optional().after("lens")
                .subtitle("It hums")
                .todo("Optional. Hold the Vigilite Lens in your hand near a Restless until it glows.")
                .desc("Hold the lens near a hold and watch them light up through the stone: where they sleep, where they stand guard, which way is clear.")
                .event("lens_used", "Hold the Vigilite lens near a Restless")
                .give("allclear:scent_mask", 3).xp(60);

        c.quest("suit", 10, -3).title("Vigil Suit").icon("allclear:vigilite_chestplate").shape("hexagon").size(1.25).after("pattern")
                .subtitle("Earth's corruption strengthens you")
                .todo("Make all 4 Vigil suit pieces at a smithing table: a Vigil Suit Upgrade, a Cradle suit piece (Cradlium armor) and a Vigilite Plating for each.")
                .desc("The crystal grows where the orange was. What made them, now keeps them off you.",
                        "",
                        "&6At the smithing table: an upgrade, a piece of the Cradle suit, a Vigilite plating. Four times.&r")
                .more("Each piece uses up one upgrade. Copy it first: an upgrade and 2 Vigilite ingots make two. With one upgrade found, the whole suit takes 14 more ingots, or 56 shards.").more("&6Keep it&r: STEWARD's facility is full of a lattice field that only this suit, or better, holds out.")
                .more("&6The full set&r: crouch, and the visor shows the Restless through stone. One that strikes me can't call its pack for a while.")
                .item("allclear:vigilite_helmet", 1).item("allclear:vigilite_chestplate", 1)
                .item("allclear:vigilite_leggings", 1).item("allclear:vigilite_boots", 1)
                .choice("mekanism:alloy_infused*8", "create:precision_mechanism*2", "minecraft:totem_of_undying*1").xp(300);

        c.quest("all_ears", 10, -1.5).title("All Ears").icon("allclear:listener_spawn_egg").optional().after("seen")
                .subtitle("The Listener")
                .todo("Optional. Kill 3 Listeners (a Restless that never sleeps; the Vigilite Lens shows where they are).")
                .desc("The Listener never sleeps, and no wall hides you from it. The lens finds it before it hears you.",
                        "",
                        "Put three of them down. Sneak close, or lure them off with a noisemaker and come at them from behind.")
                .kill("allclear:listener", 3, "Kill 3 Listeners")
                .give("allclear:noisemaker", 2).loot("tier2").xp(200);

        c.quest("used_to_be", 12, 0).title("They Used to Be People").icon("allclear:restless_spawn_egg").shape("hexagon").size(1.5)
                .after("lens", "choir", "suit")
                .subtitle("Everything you've seen")
                .todo("Read this page, then click the checkmark under Tasks. Completing it opens the Keystone section to the right and shows the way to the Keystone bunker.")
                .desc("They build together. They share. They bury their dead and stand over the graves. They hunt anyone who isn't one of them.",
                        "",
                        "The Truce took everything that made them strangers, and left everything that made them kin. They still grieve.",
                        "",
                        "Next: the Keystone bunker.")
                .check()
                .loot("tier2").xp(200)
                .tell("/allclear nearest bunker")
                .command("/allclear chapter 5");

        // Line of Sight, the net: the microwave hop.
        c.quest("hop", 0, 1.5).title("Hop 4").icon("minecraft:grindstone").shape("gear").optional().after("quiet")
                .subtitle("Two hills talking")
                .todo("Optional. Use your radio and pick Hop 4. Climb to the dish's deck and right-click the hand wheel.")
                .desc("Two dishes on two hills, about 1,500 m out. A storm took the near one off its mark; the far one never moved.",
                        "",
                        "The wheel is rigged: touch it once and the dish winds itself round until a lamp shows on the far hill. Then the head under the wheel lets go of its &6Tuning Crystal&r.")
                .event("net_station_4", "Right-click the hand wheel on the near dish")
                .give("minecraft:compass", 1).xp(200);

        return c;
    }
}

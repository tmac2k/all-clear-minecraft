/**
 * Chapter 1, Wake (game plan stage 1): the first nights at the Pilgrim. Five sections, top to bottom:
 * Come To, Salvage, Before Dark, Night One, The Morning After. The thoughts say why; these quests
 * say what. Ends with the radio answered, which opens chapter 2.
 */
final class Ch1Wake {
    private Ch1Wake() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch1", BuildQuests.Group.STORY, "allclear:hull_plate", "Wake",
                "Alone at the Pilgrim. Night is coming.").autoclaim();

        // ---------------------------------------------------------------- Come to: search the Pilgrim
        c.section("Come to: search the Pilgrim");

        c.quest("seats", 0, 0).title("Empty Seats").icon("allclear:crash_seat").after("ch0.wake")
                .subtitle("Where is everyone?")
                .todo("Walk up to the Crash Seats inside the Pilgrim's cabin, where you woke (within 4 blocks of one).")
                .desc("Five seats besides yours. Harnesses cut open. Whatever took the crew could come back: &6the cockpit hatch shuts&r. Remember it.",
                        "",
                        "Your survey &6multi-tool&r is in your pack: pick, axe and shovel in one. &6Sneak while you use it&r and it makes no sound.")
                .more("&7Rewards in this chapter arrive by themselves. From Dig In on, open a finished quest and click its reward to claim it.")
                .event("seats_seen", "Look round the Pilgrim's cabin")
                .give("minecraft:dried_kelp", 6);

        c.quest("cut_free", 2.5, -3).title("Cut It Free").icon("allclear:hull_plate").after("seats")
                .subtitle("Plate for walls")
                .todo("Have 12 Pilgrim Hull Plates. Break plating off the Pilgrim with a pickaxe or the Hull Cutter, or craft 8 from 8 iron ingots around white dye.")
                .desc("Hull plate is the toughest thing you can build with. Nothing on this planet claws through it.",
                        "",
                        "Break loose plating with a pick, or cut it with the &6hull cutter&r: faster, and torn plate gives two clean plates. The cutter is &cvery loud&r.")
                .more("Plate can be made too: eight iron (ingots or Create sheets) round a white dye make eight. Dye it orange, grey or dark; smelt it to scorch it.")
                .item("allclear:hull_plate", 12)
                .give("minecraft:iron_nugget", 9);

        c.quest("stone", 2.5, -1.5).title("Wood and Stone").icon("minecraft:cobblestone").after("seats")
                .subtitle("The basics")
                .todo("Have 16 Cobblestone and 1 Crafting Table in your inventory.")
                .desc("Stone holds. Planks hold for a while. Dirt doesn't.",
                        "",
                        "Your multi-tool works as pick, axe and shovel. &6Sneak while you use it&r and it makes no sound at all.",
                        "",
                        "&7Every block you break out loud adds to tonight. The louder the day, the bigger the pack.")
                .item("minecraft:cobblestone", 16).item("minecraft:crafting_table", 1)
                .give("minecraft:torch", 4);

        c.quest("lockers", 2.5, 1.5).title("Lockers").icon("minecraft:chest").after("seats")
                .subtitle("What did they leave?")
                .todo("Open the crew lockers along the Pilgrim's cabin wall and take at least 1 Marian Colony Flare.")
                .desc("The crew lockers along the cabin wall: flares, food, scrap, and maybe the hull cutter.",
                        "",
                        "A flare, planted or thrown, burns for four minutes: the brightest light you'll have. The Restless, who hunt you at night, back away from it, until they get used to it.")
                .item("allclear:flare", 1, "Get 1 flare from the crew lockers")
                .xp(20);

        c.quest("outside", 2.5, 3).title("Step Outside").icon("minecraft:oak_sapling").after("seats")
                .subtitle("Quiet")
                .todo("Walk out of the Pilgrim, at least 18 blocks from where you woke, under open sky.")
                .desc("Earth. Overgrown, silent, warm. Nobody came to meet you.",
                        "",
                        "Look at the ground round the ship. Something left tracks.")
                .more("The survey skiff on the deck by the Pilgrim still flies. Her pre-flight card is on the lectern beside her.")
                .event("step_outside", "Step outside the Pilgrim")
                .give("allclear:scent_mask", 2);

        // ---------------------------------------------------------------- Before dark: build a shelter
        c.section("Before dark: build a shelter");
        c.quest("log", 0, 0).title("The Captain's Log").icon("allclear:flight_console").shape("hexagon").size(1.25).after("seats")
                .subtitle("&cBefore dark&r: what happened on the first night")
                .todo("Right-click a Flight Console at the front of the Pilgrim's cabin to take the Captain's Log.")
                .desc("The flight consoles at the front of the cabin still have power. The captain's log is in there.",
                        "",
                        "Use a &6flight console&r to take it.")
                .event("read_log", "Take the captain's log")
                .give("allclear:flare", 2);

        c.quest("shelter", 2, -2.875).title("Make a Shelter").icon("allclear:crash_seat").shape("hexagon").size(1.25).after("log")
                .subtitle("&cBefore dark&r: walls and a roof")
                .todo("Close yourself in round a Crash Seat (walls, roof, no gaps), then right-click the seat. Shutting the cockpit hatch works. Drifting dust shows any gaps.")
                .desc("They came after dark, and they came for the noise. Find somewhere you can close in completely: walls all round, a roof, no gaps.",
                        "",
                        "The cockpit has one doorway and a &6hatch&r. Shut it, and that's a start.",
                        "",
                        "&6Use a crash seat&r to check.")
                .more("If the space round the seat is still open, drifting dust shows where.",
                        "",
                        "Building somewhere else? Break a crash seat and take it with you.")
                .event("shelter_sealed", "Use a crash seat inside a shelter with no gaps")
                .give("allclear:hull_plate", 6);

        c.quest("mask", 2, -4.75).title("Don't Smell Like Dinner").icon("allclear:scent_mask").after("shelter")
                .subtitle("Scent")
                .todo("Have 1 Scent Mask: craft mud with any leaves (makes 2), or 2 leaves with a small flower.")
                .desc("They smell you through walls if you're close. A &6scent mask&r, mud and leaves smeared on the suit, hides you for a few minutes.",
                        "",
                        "Rain, a swim or a sprint wears it off sooner.")
                .item("allclear:scent_mask", 1)
                .give("minecraft:mud", 4);

        c.quest("solid", 4, -4.75).title("Walls That Hold").icon("minecraft:stone_bricks").after("shelter")
                .subtitle("Nothing soft")
                .todo("Right-click a Crash Seat in a sealed shelter with walls of stone, glass blocks or hull plate. No dirt, sand, wood, doors or glass panes. A hull hatch is fine.")
                .desc("The Restless &cdig through&r anything soft in seconds. Wood only slows them down. &6Stone, glass blocks and hull plate&r hold for good.",
                        "",
                        "&6No soft walls and no wood&r. The Pilgrim's cockpit counts, once it is closed up.")
                .more("Soft: anything that breaks in a moment by hand (dirt, sand, gravel, leaves, wool), and glass panes, doors and gates.",
                        "",
                        "&6Planks and logs&r: they'll get through, but it takes a while, and you'll hear it.",
                        "",
                        "At the crash seat, smoke marks soft walls and sparks mark wood. Floors and furniture don't count.")
                .event("shelter_solid", "Use the crash seat with no soft or wooden walls")
                .xp(40);

        c.quest("lit", 4, -3.5).title("Keep a Light On").icon("allclear:light_strip_orange").after("shelter")
                .subtitle("&cBefore dark&r: orange, like home")
                .todo("Put a torch, flare or Orange Light Strip inside your sealed shelter, then right-click the Crash Seat.")
                .desc("Light inside keeps them from spawning in the dark corners, and it's better to see what's coming.",
                        "",
                        "Torches, flares, or the Pilgrim's own orange strips.")
                .event("shelter_lit", "Use the crash seat with a light inside")
                .give("allclear:light_strip_orange", 4);

        c.quest("hatch", 4, -2.25).title("A Door That Holds").icon("allclear:hull_hatch").after("shelter")
                .subtitle("Wood won't do")
                .todo("Have 1 Hull Hatch: craft it from 6 Pilgrim Hull Plates (two columns of three).")
                .desc("A wooden door is one more thing for them to dig through. Six hull plates make a &6hull hatch&r: it opens by hand and nothing claws through it.")
                .item("allclear:hull_hatch", 1)
                .xp(30);

        c.quest("bunk", 4, -1).title("A Place to Sleep").icon("minecraft:red_bed").after("shelter")
                .subtitle("Where you'll wake")
                .todo("Right-click a Crash Seat inside a sealed shelter, with room beside it to stand. You'll respawn there.")
                .desc("Use a crash seat inside a sealed shelter and it becomes your bunk: if the night goes wrong, you'll wake there.")
                .event("bunk", "Make a crash seat your bunk")
                .give("allclear:flare", 2);

        // ---------------------------------------------------------------- Night one: survive till dawn
        c.section("Night one: survive till dawn");
        c.quest("dusk", 0, 0).title("The Birds Have Stopped").icon("minecraft:clock").after("log")
                .subtitle("Night one")
                .todo("Nothing to click: this completes at sunset on your first day. Be inside your shelter by then.")
                .desc("Stay inside. Stay quiet. Keep a wall between you and them.",
                        "",
                        "The louder your day, the more of them come.")
                .event("first_dusk", "Reach your first nightfall")
                .xp(20);

        c.quest("dawn", 2, 0).title("First Light").icon("minecraft:sunflower").shape("hexagon").size(1.5).after("dusk")
                .subtitle("You made it")
                .todo("Be in your shelter by sunset, then wait out your first night. This completes at sunrise, even if you died in the night.")
                .desc("The sun is up and they're gone, back into the shade. (Not in rain.)",
                        "",
                        "Daylight is yours.",
                        "",
                        "From tonight you can sleep in a bed or the sleeping bag this quest gives you: in a sealed shelter, with nothing hunting close by, and never two nights running.")
                .event("first_dawn", "Live until dawn")
                .give("allclear:flare", 4).give("minecraft:iron_ingot", 4).give("minecraft:cooked_beef", 4)
                .give("comforts:sleeping_bag_orange", 1).xp(100);

        c.quest("first_blood", 0, 1.75).title("They Bleed").icon("minecraft:iron_sword").optional().after("dusk")
                .subtitle("Know what you're up against")
                .todo("Optional. Kill 1 Restless.")
                .desc("Gaunt, grey-veined, eyes like pale green lamps. Under the dirt, something that looks almost like a face.",
                        "",
                        "Fighting is loud. Loud brings more.")
                .kill("allclear:restless", 1, "Kill a Restless")
                .xp(30);

        c.quest("untouched", 2, 1.75).title("Untouched").icon("minecraft:shield").optional().after("dusk")
                .subtitle("Not a scratch")
                .todo("Optional. Get through your first night without dying. Checked at sunrise.")
                .desc("Get through night one without dying.")
                .event("survived_night_one", "Survive night one without dying")
                .give("minecraft:golden_apple", 1);

        // ---------------------------------------------------------------- Day two: make it home
        c.section("Day two: make it home");
        // Chapter 1's vanilla step and its finale (docs/questline-review.md). With Hunt Night, these open chapter 2's spine.
        c.quest("iron", 0, -1.5).title("Iron in the Hills").icon("minecraft:iron_pickaxe").after("dawn")
                .subtitle("Your own kit")
                .todo("Have 1 Iron Pickaxe and 8 Iron Ingots in your inventory. Mine iron ore by day and smelt it.")
                .desc("The lockers won't last. Find iron by day and make your own tools.",
                        "",
                        "An &6iron pickaxe&r, and iron to spare.")
                .item("minecraft:iron_pickaxe", 1).item("minecraft:iron_ingot", 8)
                .give("minecraft:coal", 16).xp(60);

        c.quest("pilgrim", 2.5, -2.875).title("A Pilgrim That Holds").icon("allclear:hull_hatch").shape("hexagon").size(1.25)
                .after("solid", "lit", "hatch", "bunk", "iron")
                .subtitle("Somewhere to come back to")
                .todo("Finish Walls That Hold, Keep a Light On, A Door That Holds, A Place to Sleep and Iron in the Hills, then click the checkmark under Tasks.")
                .desc("Walls that hold, a light, a hatch, a bunk, and iron in your hands. The Pilgrim is a place to come back to.",
                        "",
                        "&7The Welcome opens on the radio. Hunt Night comes when it comes: be home for it.")
                .check()
                .give("allclear:flare", 8).loot("tier1").xp(200);

        c.quest("ore_hammer", 0, -3).title("Twice the Iron").icon("alltheores:copper_ore_hammer").optional().after("dawn")
                .subtitle("Day two: don't smelt raw ore")
                .todo("Optional. Craft a Copper Ore Hammer (2 Blocks of Copper, 3 sticks), put it in a crafting grid with Raw Iron, and have 2 Iron Dust.")
                .desc("Smelt raw iron and you get one ingot. Crack it first and you get two.",
                        "",
                        "Make an &6ore hammer&r: two &6blocks of copper&r and three sticks (JEI shows the shape). Put the hammer and a &6raw iron&r (or an iron ore block) in a crafting grid: out come &6two iron dust&r, and the hammer stays in the grid.",
                        "",
                        "Smelt the dust. Each one is an ingot.")
                .more("Raw gold works the same way, and copper, and most metals you'll dig up.",
                        "",
                        "Every crack wears the hammer down a little. Iron, bronze and the rest make hammers that last longer.")
                .item("alltheores:iron_dust", 2, "Crack raw iron into 2 iron dust")
                .give("minecraft:raw_iron", 4);

        c.quest("gold_dust", 0, -4.5).title("Gold Too").icon("minecraft:raw_gold").optional().after("ore_hammer")
                .subtitle("Same trick")
                .todo("Optional. Put your ore hammer in a crafting grid with Raw Gold, and have 2 Gold Dust.")
                .desc("Raw gold cracks into two &6gold dust&r with the same hammer. Smelt each into an ingot.")
                .item("alltheores:gold_dust", 2, "Crack raw gold into 2 gold dust")
                .give("minecraft:raw_gold", 3);

        c.quest("water", 0, 1.5).title("A Bucket of Water").icon("minecraft:water_bucket").optional().after("dawn")
                .subtitle("For later")
                .todo("Optional. Craft a Bucket (3 iron ingots), fill it at any water, and have 1 Water Bucket.")
                .desc("Water puts out a fire, breaks a fall, and later turns a wheel. Three iron ingots make a bucket.")
                .item("minecraft:water_bucket", 1, "Get 1 bucket of water")
                .give("minecraft:bread", 3);

        c.quest("noisemaker", 0, 3).title("Over There, Not Here").icon("allclear:noisemaker").optional().after("dawn")
                .subtitle("Day two: a tin rattle on a timer")
                .todo("Optional. Craft a Noisemaker (string, 3 copper ingots, iron nugget), place it, right-click to wind it, and let a Restless within earshot hear it rattle.")
                .desc("Sound brings them. So give them a sound somewhere else.",
                        "",
                        "Wind a &6noisemaker&r and walk away: three seconds later it rattles for ten, and every Restless in earshot goes to look.")
                .event("noisemaker_lured", "Lure a Restless with a noisemaker")
                .give("allclear:flare", 3);

        c.quest("sensor", 0, 4.5).title("Know Before They Knock").icon("allclear:suit_sensor").optional().after("dawn")
                .subtitle("Day two: a silent trip line")
                .todo("Optional. Craft a Suit Sensor (glass pane, 2 copper ingots, redstone), place it, and be nearby when a Restless comes within 8 blocks of it.")
                .desc("A &6suit sensor&r pings your visor, silently, when one of them comes within eight blocks. It gives a redstone signal too.")
                .event("sensor_tripped", "Place a suit sensor and let a Restless trip it")
                .give("minecraft:redstone", 6);

        c.quest("hunt", 2.5, 1.5).title("Hunt Night").icon("allclear:packleader_spawn_egg").shape("gear").size(1.25).after("dawn")
                .subtitle("Something leads them")
                .todo("On Hunt Night, two nights after your first, the pack comes to your shelter after sunset. Go out with a sword and armor and kill its Packleader, the biggest one.")
                .desc("Two nights after the first, the calls start before sunset. The pack comes in force, and one of them is bigger.",
                        "",
                        "Good walls keep them out, so you must open up and fight. Kill the &6Packleader&r and the rest scatter.",
                        "",
                        "Missed it? The pack comes back the next dusk.")
                .more("Still missed it? Another Packleader comes on a later hunt night. With friends, everyone near the kill gets the credit. An &6Elder&r counts too: a Packleader that lives inside some holds (ruins, forts and camps full of Restless), such as an Illager Fort.", "", "Chapter 2: Keystone waits for this quest and for A Pilgrim That Holds.")
                .event("packleader_down", "Kill the Packleader")
                .give("minecraft:iron_ingot", 8).give("allclear:scent_mask", 3).xp(200);

        // ---------------------------------------------------------------- The morning after: follow the trail
        c.section("The morning after: follow the trail");
        c.quest("trail", 0, 1.5).title("Drag Marks").icon("minecraft:orange_banner").after("outside").hideLines()
                .subtitle("They left a trail")
                .todo("By day, follow the arrow from the Pilgrim to an orange flag on the crew's trail and walk up to it. The two at the wreck don't count.")
                .desc("Scored grooves in the earth leading away from the ship, and orange liner flags staked along the way. Someone in the crew was marking the route.",
                        "",
                        "Follow them by day.")
                .event("trail_found", "Walk up to a flag on the crew's trail")
                .give("minecraft:bread", 4);

        c.quest("pages", 2, 1.5).title("Torn Pages").icon("minecraft:paper").after("trail")
                .subtitle("Written on the move")
                .todo("Open the chests beside the orange flags on the crew's trail and take a Torn notebook page into your inventory.")
                .desc("Chests along the trail hold torn pages from a crew notebook. Read them.",
                        "",
                        "The first chest has something else in it too.")
                .event("trail_page", "Find a notebook page in a trail chest")
                .xp(40);

        c.quest("radio", 4, 0).title("The Radio").icon("allclear:short_range_radio").shape("hexagon").size(1.25).after("pages", "dawn")
                .subtitle("Two signal boards")
                .todo("Have 1 Short-Range Radio: craft 2 Signal Boards (the locker in the cockpit, the first trail chest), 1 iron ingot, 1 redstone and 3 copper ingots.")
                .desc("A short-range radio needs two &6signal boards&r. One is in the locker in the cockpit; the crew left the other in the first chest on the trail. (The long way: copper, gold, redstone and glass make one.)",
                        "",
                        "Iron, copper and redstone for the rest.")
                .item("allclear:short_range_radio", 1)
                .xp(50);

        c.quest("anyone", 6, 0).title("Anyone Out There?").icon("allclear:short_range_radio").shape("hexagon").size(1.5).after("radio")
                .subtitle("Place it, and use it")
                .todo("Place your Short-Range Radio and right-click it. This opens the next chapter, The Welcome.")
                .desc("Somebody called you home. Call back.",
                        "",
                        "Place the radio and use it. If anyone answers, you get a &6bearing compass&r that points to them.")
                .event("radio_called", "Place the radio and use it")
                .xp(150)
                .command("/allclear chapter 2");

        // Line of Sight, the net: the first of five dead ground stations people built before the war.
        c.quest("repeater", 6, 1.5).title("Repeater 7").icon("allclear:signal_board").optional().after("radio")
                .subtitle("A dead carrier")
                .todo("Optional. After your first report, use your radio and pick Repeater 7. Follow the arrow and right-click its cabinet.")
                .desc("Under the hiss, the radio finds an old carrier: a field repeater people built, about 350 m out, away from the settlement.",
                        "",
                        "It wants one press to reset it. Then it prints its chart of the county net: grey where a station stands dead, &6amber&r where it answers.")
                .event("net_station_1", "Right-click the field repeater's cabinet")
                .give("minecraft:copper_ingot", 6).xp(80);

        return c;
    }
}

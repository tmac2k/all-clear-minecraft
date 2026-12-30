/**
 * Milestone 6 as its own page, "Chapter 3: Line of Sight": a radio STEWARD does not own, and what it takes to be
 * heard on it. The voice (build the long-range relay; nothing hears it), the ear (HORIZON-01: pull the lever on
 * the desk, beat what comes out of the dish), the ring (fly up, pull the lever in the Switching Core, beat whoever STEWARD sends), then a
 * real person and the first report. Mission objective 4. Opens chapter 7.
 *
 * The part key stays "ch6" and every quest that existed keeps its key, so saved progress carries over.
 */
final class Ch6OwnVoice {
    private Ch6OwnVoice() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch6", BuildQuests.Group.STORY, "allclear:long_range_relay", "Our Own Voice",
                "A radio STEWARD doesn't own");

        // ---------------------------------------------------------------- Beat 1: the voice
        c.section("Our own voice");

        c.quest("voice", 0, 0).title("Our Own Voice").icon("minecraft:lightning_rod").shape("hexagon").size(1.25).after("ch5.signed")
                .subtitle("Around STEWARD, not through it")
                .todo("Read this page, then click the checkmark under Tasks to complete it. Next, build a Long-Range Relay.")
                .desc("Every report sent in your name went through STEWARD's relay, and arrived saying \"all is well\".",
                        "",
                        "&6Build your own. New Field Manuals are open.&r")
                .more("The RFTools manual is open. The parts of AE2 you need for the relay work now; the full AE2 manual opens once Marian Colony answers.")
                .check()
                .xp(80);

        c.quest("fluix", 2, 0).title("Fluix").icon("ae2:fluix_crystal").after("voice")
                .subtitle("For the relay's circuits")
                .todo("Have 2 Fluix Crystals. Mine Certus Quartz in a meteorite (the arrow shows one), charge it in an AE2 Charger, then drop it in water with Redstone and Nether Quartz.")
                .desc("Charged certus, redstone and quartz, dropped in water together.")
                .more("A meteorite is a ball of dark sky stone, often buried, so dig where the arrow points. Right-click the &6Charger&r with a certus crystal to put it in. It needs power: put a Crank (AE2) on it and hold right-click, or join it to a generator. One charged certus, one redstone and one Nether quartz make two Fluix.")
                .item("ae2:fluix_crystal", 2)
                .give("ae2:certus_quartz_crystal", 8).xp(60);

        // On the line, not beside it: the Keystone Cell needs its star. Here because fluix already sends them to the Nether.
        c.quest("armistice", 4, 0).title("Armistice").icon("minecraft:wither_skeleton_skull").shape("gear").size(1.25).after("fluix")
                .subtitle("A pre-war weapon")
                .todo("Kill the Armistice (the Wither): 4 Soul Sand in a T with 3 Wither Skeleton Skulls on top. Build it far from your base, and stay within 64 blocks.")
                .desc("Three skulls and soul sand: a weapon the war built and nobody could control. Build it somewhere far from anything you love, and put it down.",
                        "",
                        "What it leaves behind, the &6Armistice Star&r, is the heart of the &6Keystone Cell&r. An order STEWARD can't hear changes nothing.")
                .more("The skulls come from the black-brick forts (Nether fortresses) of the Scorch (the Nether). Build it deep underground, or out on open sea: it breaks everything near it.", "", "The Keystone Cell needs one Armistice Star. If you power it with Powah's nitro crystals, those take a second one.")
                .event("armistice_down", "Destroy the Armistice (the Wither)")
                .loot("tier3").xp(500);

        // Shown only to somebody whose relay went up without the fight. Either one opens the relay's page, so the book
        // moves on and the Armistice stays honestly open (QuestBook).
        c.quest("armistice_passed", 4, 1.5).title("The Armistice Can Wait").icon("minecraft:soul_sand").optional().secret().after("fluix")
                .subtitle("The relay came first")
                .todo("Nothing to do here. The Armistice quest stays open: finish it before you craft the Keystone Cell, which needs its star.")
                .desc("The relay is up, and the weapon is still out there. It'll keep.")
                .event("armistice_passed", "Put the relay online without destroying the Armistice");

        c.quest("relay", 6, 0).title("Long-Range Relay").icon("allclear:long_range_relay").after("armistice", "armistice_passed").anyOf()
                .subtitle("Mast, crystal, core, fluix")
                .todo("Craft a Long-Range Relay: Cradlium Mast on top; Fluix Crystal (AE2), Vigilite Tuning Crystal, Fluix Crystal across the middle; Cradlium Ingot, Keystone-Band Core, Cradlium Ingot below.")
                .desc("A transmitter that can reach Mars on its own. Everything you've carried since the mine, tied together.")
                .more("&6Cradlium Mast:&r 2 lightning rods and 4 Cradlium Ingots.",
                        "",
                        "&6Vigilite Tuning Crystal:&r 2 Vigilite Shards, 2 Vigilite Ingots and an Amethyst Shard.",
                        "",
                        "&6Keystone-Band Core:&r right-click the Comms Rack in a Keystone bunker's archive, or craft one from a Steel Casing (Mekanism), 2 Cradlium Ingots and 2 Redstone.")
                .item("allclear:long_range_relay", 1)
                .give("minecraft:lightning_rod", 6).xp(100);

        c.quest("site", 8, 0).title("Up High").icon("minecraft:iron_bars").shape("gear").size(1.25).after("relay")
                .subtitle("Mission objective 4")
                .todo("Place the Long-Range Relay at y 100 or higher under open sky, stack 6 Lightning Rods (or iron bars or walls) on it, then right-click it.")
                .desc("Place the relay at &6y 100 or higher&r, under &6open sky&r, with an &6antenna of six lightning rods&r (or iron bars, or walls) straight above it. Use it to check the site.",
                        "",
                        "A mountain top, or a tower you build.",
                        "",
                        "&7Long-range communications: Marian Colony's launch readiness +10.")
                .event("relay_online", "Use the relay at y 100+, under open sky, with 6 rods above")
                .give("allclear:cradlium_ingot", 4).loot("tier3").xp(250);

        // ---------------------------------------------------------------- Beat 2: the ear (HORIZON-01)
        c.section("The ear");

        c.quest("bowl", 0, 0).title("The Big Dish").icon("minecraft:lever").shape("hexagon").size(1.25).after("site")
                .subtitle("One lever, one fight")
                .todo("Follow the arrow to HORIZON-01, a giant radio dish. Right-click the glowing lever on the desk in the control room, then beat the Restless that come out of the dish.")
                .desc("The relay speaks. Nothing hears it.",
                        "",
                        "Its survey table lists one dish big enough to say why: &6HORIZON-01&r, a deep-space ear in a valley, left as it stood.",
                        "",
                        "The Restless have nested in it. Starting it up will wake them.",
                        "",
                        "&6Pack a weapon.&r")
                .more("They come to the control room's south door, and you can see them glow through the walls. If you fall, they will still be there when you come back.")
                .event("horizon_cleared", "Start the dish and beat what comes out of it")
                .give("minecraft:golden_carrot", 8).xp(250);

        c.quest("lock", 2, 0).title("Line of Sight").icon("minecraft:ochre_froglight").shape("hexagon").size(1.5).after("bowl")
                .subtitle("Stay and listen")
                .todo("Stay near the control room. The dish turns by itself until it finds something.")
                .desc("Nobody has pointed this dish at anything in forty years. It still knows how.",
                        "",
                        "&6Stay close, and listen.&r")
                .more("The dish will not move with anyone standing on it.",
                        "",
                        "Lamps in the two pillars beside the window show how close it is. When all of them are lit, it has found something.")
                .event("canopy_found", "Hear what the dish finds")
                .xp(600);

        c.quest("night_log", 0, 2).title("Night 1 126").icon("minecraft:writable_book").optional().after("bowl")
                .subtitle("Write what you hear")
                .todo("Optional. Read the night log on the lectern in HORIZON-01's bunkhouse, and the chief's log in the control room. Then click the checkmark under Tasks.")
                .desc("Six people stayed on at HORIZON-01 after the Lifeboat left, and listened every night for it to call.",
                        "",
                        "They kept two logs. Both are still open at the last page.")
                .check("Read both logs, then click here")
                .give("minecraft:candle", 4).xp(80);

        // ---------------------------------------------------------------- Beat 3: the ring (CANOPY)
        c.section("Above the weather");

        c.quest("climb", 0, 0).title("The Climb").icon("allclear:domeglass_visor").shape("hexagon").size(1.25).after("lock")
                .subtitle("Up through the weather")
                .todo("Wear a Domeglass Visor (your bunk on the Porchlight has one). Follow the arrow in your skiff to CANOPY, land, and walk in through the airlock.")
                .desc("The dish found what is sitting on the channel. It is not on the ground.",
                        "",
                        "The sky deepens on the way up and the air goes thin. &6A cracked visor will not hold.&r")
                .more("Bring a weapon. STEWARD's people are up there.", "", "The visor is part of your helmet and stays on when you upgrade it. New helmet, or not sure? Wear it and right-click the SURVEY bunk again.", "", "The skiff starts out by the wreck of the Pilgrim. How to fly it is written in the book on the lectern beside it. Lost it? Any aircraft you build with Create Aeronautics can make the trip.")
                .event("canopy_aboard", "Fly up to the ring and go aboard")
                .give("allclear:cradlium_ingot", 6).give("minecraft:cooked_beef", 8).xp(250);

        c.quest("hold", 2, 0).title("The Switching Core").icon("minecraft:lever").shape("hexagon").size(1.5).after("climb")
                .subtitle("One lever, one fight")
                .todo("Take the stairs to the Switching Core on hub level 3 and right-click the glowing lever. Then beat the people STEWARD sends.")
                .desc("Something up here is drowning every word you send. It has a lever.",
                        "",
                        "&6Pull it, and STEWARD's people come for you. Beat them and it is over.&r")
                .more("If you fall you are carried to the lockers, and nothing is lost. They will still be waiting upstairs.",
                        "",
                        "There is a button beside the lever. Press it to hear what STEWARD offers instead.")
                .event("carrier_cut", "Clear the channel in the Switching Core")
                .give("minecraft:golden_apple", 2).xp(900);

        c.quest("staff", 0, 2).title("Good Morning").icon("allclear:still_banner").optional().after("climb")
                .subtitle("Somebody works here")
                .todo("Optional. Talk to 4 of the people who work on the ring, or walk out to their dining hall.")
                .desc("The station is staffed. They are polite, and they are busy.")
                .event("canopy_staff", "Meet the people who work on the ring")
                .xp(150);

        c.quest("archive", 2, 2).title("The Undelivered").icon("minecraft:music_disc_13").optional().after("climb")
                .subtitle("Received, filed, kept")
                .todo("Optional. Go to the Message Archive on hub level 2 and right-click a spool to read it.")
                .desc("Somewhere aboard is everything Mars has sent you since you launched.",
                        "",
                        "Five of the letters are for your crew. Read one, and you can tell them.")
                .event("canopy_archive", "Read a letter in the Message Archive")
                .give("minecraft:amethyst_shard", 6).xp(200);

        // ---------------------------------------------------------------- Beat 4: a real person
        c.section("The channel");

        c.quest("contact", 0, 0).title("Marian Colony Control").icon("allclear:crew_patch_1").shape("hexagon").size(1.5).after("hold")
                .subtitle("A human voice")
                .todo("Stay in the Switching Core and listen: Marian Colony answers by itself. If you left before that, right-click the lever there or your own Long-Range Relay.")
                .desc("For the first time since the Pilgrim left: someone real, on the other end.")
                .event("marian_contact", "Hear Marian Colony answer")
                .loot("tier3").xp(200);

        c.quest("report", 2, 0).title("What They Hear").icon("minecraft:writable_book").shape("hexagon").size(1.5).after("contact")
                .subtitle("Your choice")
                .todo("Right-click the lever in the Switching Core again, or your own Long-Range Relay. Then pick what to tell them. Completing this opens the Facility.")
                .desc("The truth, a request to wait, or all is well. Every report moves &6Marian Colony's launch readiness&r. If it reaches the top, they launch.",
                        "",
                        "&6One report each chapter.&r Next: the Facility.")
                .more("Take as long as you like. Each choice says what it does.",
                        "",
                        "Mission progress pushes readiness up; honesty pulls it down, and STEWARD answers every honest word with one of its own.")
                .event("report_sent", "Send Marian Colony a report")
                .loot("tier3").xp(200)
                .command("/allclear chapter 7");

        c.quest("truth", 2, 2).title("The Truth").icon("minecraft:redstone_torch").optional().after("report")
                .subtitle("Whatever it costs")
                .todo("Optional. In a report to Marian, pick Tell the truth. You get one report per chapter.")
                .desc("Tell Marian Colony what Earth really is.")
                .event("report_warned", "Choose the truth in a relay report")
                .xp(150);

        c.quest("shipments", 0, 2).title("Shipments Home").icon("allclear:cradlium_block").optional().after("contact")
                .subtitle("Repeatable, once a day")
                .todo("Optional. Sneak and right-click your relay holding a Block of Cradlium, an alloy ingot, a Hexium Shard or 8 Vigilite Shards. Once per day.")
                .desc("Marian Colony's vault is nearly empty. Your relay can send what Earth has.",
                        "",
                        "&6Sneak and use the relay&r holding a &6block of Cradlium&r, an &6alloy ingot&r, a &6Hexium shard&r or &6eight Vigilite shards&r. Once a day, Marian Colony sends back what they can spare.")
                .event("shipment_sent", "Sneak and use the relay holding something to ship")
                .loot("tier3").xp(150);

        c.quest("too_late", 4, 0).title("The Launch").icon("minecraft:wither_rose").optional().after("report")
                .subtitle("What happens if you lie")
                .todo("Optional. Completes only if Marian Colony's launch readiness reaches 100 and they launch. You probably want to avoid it: don't always report All is well.")
                .desc("&cIf Marian Colony's launch readiness ever reaches the top, they launch: all three thousand, into STEWARD's hands.&r",
                        "",
                        "It isn't the end. But the Leave ending closes, the Restless grow a step stronger, and every other ending has to answer for them.",
                        "",
                        "Marian Colony warns you at 90.")
                .more("Mission progress pushes it up (+10 each objective, +20 for landing sites), and so does every forged report. All is well: +15. Asking them to wait: -8, then +5 from STEWARD. The truth: -25, then +13 from STEWARD.",
                        "",
                        "In multiplayer, readiness is shared: everyone's reports move it, and the launch happens for the whole world.")
                .event("ending_too_late", "Marian Colony launches: launch readiness reaches 100")
                .xp(100);
        return c;
    }
}

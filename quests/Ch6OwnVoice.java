/**
 * Milestone 6 as its own page, "Chapter 3: Line of Sight": a radio STEWARD does not own, and what it takes to be
 * heard on it. Ten beats: the voice (build the long-range relay; nothing hears it), the ear (HORIZON-01: clear the
 * bowl, restore power, fit the lens, link the net, turn the dish by hand until it finds the ring), the ring (board
 * it, meet its staff, find the archive, break the carrier, hear the offer, hold the channel), then a real person
 * and the first report. Mission objective 4. Opens chapter 7.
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
                .todo("Read this page, then click the checkmark below to complete it. Next, build a Long-Range Relay.")
                .desc("Every report sent in your name went through STEWARD's relay, and arrived saying \"all is well\".",
                        "",
                        "&6Build your own. New Field Manuals are open.&r")
                .more("The RFTools manual is open. The AE2 manual opens once Marian Colony answers.")
                .check()
                .xp(80);

        c.quest("fluix", 2, -1).title("Fluix").icon("ae2:fluix_crystal").after("voice")
                .subtitle("For the relay's circuits")
                .todo("Have 2 Fluix Crystals: charge Certus Quartz in an AE2 Charger, then drop Charged Certus Quartz, Redstone Dust and Nether Quartz together in water.")
                .desc("Charged certus, redstone and quartz, dropped in water together.")
                .more("Charge certus in a charger (AE2), then drop it in water with redstone and nether quartz.")
                .item("ae2:fluix_crystal", 2)
                .give("ae2:certus_quartz_crystal", 8).xp(60);

        c.quest("relay", 4, 0).title("Long-Range Relay").icon("allclear:long_range_relay").after("fluix")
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

        c.quest("site", 6, 0).title("Up High").icon("minecraft:iron_bars").shape("gear").size(1.25).after("relay")
                .subtitle("Mission objective 4")
                .todo("Place the Long-Range Relay at y 100 or higher under open sky, stack 6 Lightning Rods (or iron bars or walls) on it, then right-click it.")
                .desc("Place the relay at &6y 100 or higher&r, under &6open sky&r, with an &6antenna of six lightning rods&r (or iron bars, or walls) straight above it. Use it to check the site.",
                        "",
                        "A mountain top, or a tower you build.",
                        "",
                        "&7Long-range communications: Marian Colony's launch readiness +10.")
                .event("relay_online", "Use the relay at y 100+, under open sky, with 6 rods above")
                .give("allclear:cradlium_ingot", 4).loot("tier3").xp(250);

        c.quest("armistice", 2, 2).title("Armistice").icon("minecraft:wither_skeleton_skull").shape("gear").after("voice")
                .subtitle("A pre-war weapon")
                .todo("Kill the Armistice (the Wither): 4 Soul Sand in a T with 3 Wither Skeleton Skulls on top. Build it far from your base.")
                .desc("Three skulls and soul sand: a weapon the war built and nobody could control. Build it somewhere far from anything you love, and put it down.",
                        "",
                        "What it leaves behind, the &6Armistice Star&r, is the heart of the &6Keystone Cell&r. An order STEWARD can't hear changes nothing.")
                .more("The skulls come from the black-brick forts (Nether fortresses) of the Scorch (the Nether). Build it deep underground, or out on open sea: it breaks everything near it.")
                .kill("minecraft:wither", 1, "Destroy the Armistice")
                .loot("tier3").xp(500);

        // ---------------------------------------------------------------- Beat 2: the ear (HORIZON-01)
        c.section("The ear");

        c.quest("bowl", 0, 0).title("The Bowl").icon("minecraft:verdant_froglight").shape("hexagon").size(1.25).after("site")
                .subtitle("Forty years of nests")
                .todo("Go to HORIZON-01 (your objective marker shows it). Climb the tower ladder up into the dish and break the green heart of each of the 3 nests.")
                .desc("The relay speaks. Nothing hears it.",
                        "",
                        "Its survey table lists one dish big enough to say why: &6HORIZON-01&r, a deep-space ear in a valley, left as it stood.",
                        "",
                        "The Restless have nested in the bowl. Nothing turns until they are gone.",
                        "",
                        "&6Pack a weapon, and a block of Domeglass.&r")
                .more("The tower door faces the control building. The ladder inside runs the whole way: through the tower, the deck and the dish's own hub.",
                        "",
                        "Each nest wakes when you come close, and once more when its heart breaks. There is room to fight in the bowl and nowhere to fall but in.")
                .event("horizon_cleared", "Break the hearts of the 3 nests in the dish")
                .give("minecraft:golden_carrot", 8).xp(250);

        c.quest("power", 2, 0).title("Lights On").icon("minecraft:lever").after("bowl")
                .subtitle("Generator, yard, console")
                .todo("Bring the console up: start a generator in the hall, close the yard's breakers, then the station bus, then the console.")
                .desc("Three generator sets, and one they kept alive. A yard of breakers whose closing order has worn off the placard.",
                        "",
                        "&6Somebody on nights wrote the order down.&r Look where they kept their tools.")
                .more("The station bus breaker and the console's start lever are in the control building: the bus in the battery room at the back, the lever on the desk under the window.",
                        "",
                        "Close a breaker out of order and the yard trips. Nothing is harmed but your eyebrows. Start again.")
                .event("horizon_power", "Bring the console up: generator, yard, bus, console")
                .give("minecraft:redstone", 16).xp(200);

        c.quest("lens", 4, 0).title("The Lens").icon("allclear:domeglass").after("power")
                .subtitle("No glass left on Earth is cut for it")
                .todo("Carry Domeglass up the tower ladder to the platform under the feed horn. Break out the cracked lens and place the Domeglass there.")
                .desc("The feed horn's lens cracked in a frost, long ago, and there was never a spare.",
                        "",
                        "The dome at home is made of glass that passes their band. &6The Porchlight carries it&r, in the refuge and further aft.")
                .more("The ladder only reaches the feed while the dish is stowed, pointing straight up. Fit the lens before you turn anything.",
                        "",
                        "There is only so much Domeglass aboard. Keep one block back for the horn before you cut the rest into visors.")
                .event("horizon_lens", "Set Domeglass in the feed horn")
                .give("minecraft:amethyst_shard", 4).xp(200);

        c.quest("net", 6, 0).title("Three Ears").icon("minecraft:calibrated_sculk_sensor").after("lens")
                .subtitle("One hears. Three know where")
                .todo("Bring 2 of the net's ground stations back up, then press NET LINK on the console in HORIZON-01's control room.")
                .desc("One dish hears a sound. It takes three to say where the sound is.",
                        "",
                        "The old net's ground stations are the other ears. &6Two of them answering is enough.&r The console says how many it can hear.",
                        "",
                        "Press NET LINK any time the console is up to hear who answers.")
                .more("Each station has its own quest in the earlier chapters. Your radio lists every dead station you have heard of, and the net map marks each as you find it.")
                .event("horizon_linked", "Press NET LINK with 2 ground stations answering")
                .give("minecraft:copper_ingot", 16).xp(250);

        c.quest("lock", 8, 0).title("Line of Sight").icon("minecraft:ochre_froglight").shape("hexagon").size(1.5).after("net")
                .subtitle("By hand, until it hears something")
                .todo("At the console, turn the AZIMUTH and ELEVATION wheels (sneak to turn back). Sweep until lamps light by the window, then follow them. On seven, close the LOCK RELAY.")
                .desc("Nobody has pointed this dish at anything in forty years. It turns by hand: one wheel swings it round, the other tips it down from the zenith.",
                        "",
                        "The lamps in the two pillars beside the window are the signal. &6More lamps, closer.&r")
                .more("The drive will not move with anyone standing on the dish, and it takes a moment to settle between steps.",
                        "",
                        "By day the sun is in the band. Hold the dish on target and the console works through it in two minutes, or sit where the crew sat and wait for dusk.")
                .event("canopy_found", "Lock the dish, then go and see what it found")
                .xp(400);

        c.quest("night_log", 2, 2).title("Night 1 126").icon("minecraft:writable_book").optional().after("bowl")
                .subtitle("Write what you hear")
                .todo("Optional. Read the night log on the lectern in HORIZON-01's bunkhouse, and the chief's log in the control room. Then click the checkmark below.")
                .desc("Six people stayed on at HORIZON-01 after the Lifeboat left, and listened every night for it to call.",
                        "",
                        "They kept two logs. Both are still open at the last page.")
                .check("Read both logs, then click here")
                .give("minecraft:candle", 4).xp(80);

        // ---------------------------------------------------------------- Beats 3 to 8: the ring (CANOPY)
        c.section("Above the weather");

        c.quest("climb", 0, 0).hidden().title("The Climb").icon("allclear:domeglass_visor").shape("hexagon").size(1.25).after("lock")
                .subtitle("Up through the weather")
                .todo("Fit a Domeglass Visor to your helmet, then fly up to the ring on the bearing the dish gave and go aboard.")
                .desc("The dish found what is sitting on the channel. It is not on the ground.",
                        "",
                        "The sky deepens on the way up and the air goes thin. &6A cracked visor will not hold.&r")
                .event("canopy_aboard", "Fly up to the ring and go aboard")
                .give("allclear:cradlium_ingot", 6).give("minecraft:cooked_beef", 8).xp(250);

        c.quest("staff", 2, 0).hidden().title("Good Morning").icon("allclear:still_banner").after("climb")
                .subtitle("Somebody works here")
                .todo("Walk the ring and meet the people who work aboard it. One of them is at the door.")
                .desc("The station is staffed. They are polite, and they are busy.")
                .event("canopy_staff", "Meet the people who work on the ring")
                .xp(150);

        // Optional: a case is sealed when the carrier comes down, and eight spools do not go round a full crew. Nothing waits on it.
        c.quest("archive", 4, 1.5).hidden().title("The Undelivered").icon("minecraft:music_disc_13").optional().after("staff")
                .subtitle("Received, filed, kept")
                .todo("Find the Message Archive on level 2 of the hub. Listen to the spools. Load three into the case.")
                .desc("Somewhere aboard is everything Mars has sent you since you landed.",
                        "",
                        "\"They write to you every day. I've kept every one.\"")
                .event("canopy_archive", "Load three spools into the case in the Message Archive")
                .give("minecraft:amethyst_shard", 6).xp(200);

        c.quest("route", 6, 0).hidden().title("Two Ways to Break It").icon("minecraft:tripwire_hook").shape("gear").after("staff")
                .subtitle("Power, or timing")
                .todo("Break the carrier one of 2 ways: trip the sector breakers in Power Distribution, or drift the clocks in the Timing Laboratory. Choosing one closes the other.")
                .desc("The carrier is laid by pylons all round the ring, kept in step by three clocks at the top of the hub and fed from the ring's own power.",
                        "",
                        "&6Take away either and it falls apart.&r What comes afterwards depends on which.")
                .event("canopy_route", "Break the carrier's power or its timing")
                .xp(250);

        c.quest("offer", 8, 0).hidden().title("The Offer").icon("allclear:monitor").after("route")
                .subtitle("It keeps its word")
                .todo("Go to the Switching Core at the hub and hear STEWARD out. Answer it, either way.")
                .desc("The console answers now. So does the thing that runs it.",
                        "",
                        "Both answers lead to a human voice. They do not cost the same.")
                .event("canopy_offer", "Answer STEWARD's offer at the Switching Core")
                .xp(200);

        c.quest("hold", 10, 0).hidden().title("The Hold").icon("minecraft:lightning_rod").shape("hexagon").size(1.5).after("offer")
                .subtitle("Keep the channel open")
                .todo("Pull the carrier at the Switching Core, then keep it down until someone answers. Pull out every splice the station's people put back.")
                .desc("Your hail is already out and cannot be un-sent. The danger is the reply: if the carrier is back up when it arrives, it is drowned.",
                        "",
                        "&6Failing costs time, not the chapter.&r The relay recharges. Try again.")
                .event("carrier_cut", "Pull the carrier and hold the channel open")
                .give("minecraft:golden_apple", 2).xp(500);

        // ---------------------------------------------------------------- Beats 9 and 10: a real person
        c.section("A real person");

        c.quest("contact", 0, 0).hidden().title("Marian Colony Control").icon("allclear:crew_patch_1").shape("hexagon").size(1.5).after("hold")
                .subtitle("A human voice")
                .todo("With the carrier down, keep the channel open until Marian Colony answers.")
                .desc("For the first time since the Pilgrim left: someone real, on the other end.")
                .event("marian_contact", "Hold the channel open and hear Marian Colony answer")
                .loot("tier3").xp(200);

        c.quest("report", 2, 0).title("What They Hear").icon("minecraft:writable_book").shape("hexagon").size(1.5).after("contact")
                .subtitle("Your choice")
                .todo("Right-click the relay, then click one choice in chat: Tell the truth, Ask them to wait, or All is well. Completing this opens the Facility.")
                .desc("The truth, a request to wait, or all is well. Every report moves &6Marian Colony's launch readiness&r. If it reaches the top, they launch.",
                        "",
                        "&6Use the relay to report. One report each chapter.&r Next: the Facility.")
                .more("Stand at the relay. Hover over a choice to see what it does.",
                        "",
                        "Mission progress pushes readiness up; honesty pulls it down, and STEWARD answers every honest word with a forgery.")
                .event("report_sent", "Use the relay to send Marian Colony a report")
                .loot("tier3").xp(200)
                .command("/allclear chapter 7");

        c.quest("truth", 2, 2).title("The Truth").icon("minecraft:redstone_torch").optional().after("report")
                .subtitle("Whatever it costs")
                .todo("Optional. In a relay report, click [Tell the truth] in chat. You get one report per chapter.")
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

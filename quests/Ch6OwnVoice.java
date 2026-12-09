/**
 * Chapter 6, Our Own Voice (game plan stage 7): a radio STEWARD doesn't own. Build the long-range
 * relay, hear Marian Colony for the first time, and choose what they hear. Mission objective 4. Opens chapter 7.
 */
final class Ch6OwnVoice {
    private Ch6OwnVoice() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch6", BuildQuests.Group.STORY, "allclear:long_range_relay", "Our Own Voice",
                "A radio STEWARD doesn't own");

        c.quest("voice", 0, 0).title("Our Own Voice").icon("minecraft:lightning_rod").shape("hexagon").size(1.25).after("ch5.signed")
                .subtitle("Around STEWARD, not through it")
                .desc("Every report sent in your name went through STEWARD's relay, and arrived saying \"all is well\".",
                        "",
                        "&6Build your own. New Field Manuals are open.&r")
                .more("Opens: RFTools. The AE2 manual opens once Marian Colony answers.")
                .check()
                .xp(80);

        c.quest("fluix", 2, -1).title("Fluix").icon("ae2:fluix_crystal").after("voice")
                .subtitle("For the relay's circuits")
                .desc("Charged certus, redstone and quartz, dropped in water together.")
                .more("Charge certus in a charger (AE2), then drop it in water with redstone and nether quartz.")
                .item("ae2:fluix_crystal", 2)
                .give("ae2:certus_quartz_crystal", 8).xp(60);

        c.quest("relay", 4, 0).title("Long-Range Relay").icon("allclear:long_range_relay").after("fluix")
                .subtitle("Mast, crystal, core, fluix")
                .desc("A transmitter that can reach Mars on its own. Everything you've carried since the mine, tied together.")
                .item("allclear:long_range_relay", 1)
                .give("minecraft:lightning_rod", 6).xp(100);

        c.quest("site", 6, 0).title("Up High").icon("minecraft:iron_bars").shape("gear").size(1.25).after("relay")
                .subtitle("Mission objective 4")
                .desc("Place the relay at &6y 100 or higher&r, under &6open sky&r, with an &6antenna of six lightning rods&r (or iron bars, or walls) straight above it. Use it to check the site.",
                        "",
                        "A mountain top, or a tower you build.",
                        "",
                        "&7Long-range communications: Marian Colony's launch readiness +10.")
                .event("relay_online", "Use the relay at y 100+, under open sky, with 6 rods above")
                .give("allclear:cradlium_ingot", 4).loot("tier3").xp(250);

        c.quest("contact", 8, 0).title("Marian Colony Control").icon("allclear:crew_patch_1").shape("hexagon").size(1.5).after("site")
                .subtitle("A human voice")
                .desc("For the first time since the Pilgrim left: someone real, on the other end.")
                .event("marian_contact", "Use the working relay and hear Marian Colony answer")
                .loot("tier3").xp(200);

        c.quest("report", 10, 0).title("What They Hear").icon("minecraft:writable_book").shape("hexagon").size(1.5).after("contact")
                .subtitle("Your choice")
                .desc("The truth, a request to wait, or all is well. Every report moves &6Marian Colony's launch readiness&r. If it reaches the top, they launch.",
                        "",
                        "&6Use the relay to report. One report each chapter.&r Next: the Facility.")
                .more("Stand at the relay. Hover over a choice to see what it does.",
                        "",
                        "Mission progress pushes readiness up; honesty pulls it down, and STEWARD answers every honest word with a forgery.")
                .event("report_sent", "Use the relay to send Marian Colony a report")
                .loot("tier3").xp(200)
                .command("/allclear chapter 7");

        c.quest("truth", 10, 2).title("The Truth").icon("minecraft:redstone_torch").optional().after("report")
                .subtitle("Whatever it costs")
                .desc("Tell Marian Colony what Earth really is.")
                .event("report_warned", "Choose the truth in a relay report")
                .xp(150);

        c.quest("shipments", 8, 2).title("Shipments Home").icon("allclear:cradlium_block").optional().after("contact")
                .subtitle("Repeatable, once a day")
                .desc("Marian Colony's vault is nearly empty. Your relay can send what Earth has.",
                        "",
                        "&6Sneak and use the relay&r holding a &6block of Cradlium&r, an &6alloy ingot&r, a &6Hexium shard&r or &6eight Vigilite shards&r. Once a day, Marian Colony sends back what they can spare.")
                .event("shipment_sent", "Sneak and use the relay holding something to ship")
                .loot("tier3").xp(150);

        c.quest("too_late", 12, 0).title("The Launch").icon("minecraft:wither_rose").optional().after("report")
                .subtitle("What happens if you lie")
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

        c.quest("armistice", 2, 2).title("Armistice").icon("minecraft:wither_skeleton_skull").shape("gear").after("voice")
                .subtitle("A pre-war weapon")
                .desc("Three skulls and soul sand: a weapon the war built and nobody could control. Build it somewhere far from anything you love, and put it down.",
                        "",
                        "What it leaves behind, the &6Armistice Star&r, is the heart of the &6Keystone Cell&r. An order STEWARD can't hear changes nothing.")
                .more("The skulls come from the Scorch's black-brick forts. Build it deep underground, or out on open sea: it breaks everything near it.")
                .kill("minecraft:wither", 1, "Destroy the Armistice")
                .loot("tier3").xp(500);
        return c;
    }
}

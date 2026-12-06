/**
 * Chapter 0, Mission Brief: the first page. "Wake Up" completes the moment the player wakes and
 * opens chapter 1, so nobody has to read before playing. The reading quests are optional. Along the
 * bottom are the Pilgrim's five mission objectives exactly as Marian Colony wrote them; they stay on this
 * page for the whole game and fill in as the story goes (chapters 2, 3, 3, 6, 8). After the reveal in
 * chapter 2 the player reads them differently: every one they complete helps STEWARD.
 */
final class Ch0MissionBrief {
    private Ch0MissionBrief() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch0", BuildQuests.Group.STORY, "allclear:crew_patch_1", "Mission Brief",
                "What Marian Colony sent the Pilgrim to do").autoclaim();
        c.section("Mission brief: your orders");

        c.quest("wake", 0, 0).title("Wake Up").icon("allclear:hull_plate").shape("hexagon").size(1.5)
                .subtitle("Something happened on the first night")
                .desc("You're in the Pilgrim's cabin. Your head hurts. The other five seats are empty. Find somewhere safe before dark.",
                        "",
                        "&6Chapter 1: Stranded&r is open. The rest of this page can wait.")
                .event("wake", "Wake up in the Pilgrim's cabin")
                .command("/allclear chapter 1");

        c.quest("recall", -2, -1.5).title("The Recall").icon("allclear:short_range_radio").shape("circle").size(0.75).optional().after("wake").xp(10)
                .subtitle("Forty years of waiting")
                .desc("When the war couldn't be stopped, three thousand people left Earth for Mars. They became Marian Colony.",
                        "",
                        "Forty years later a message came from &6STEWARD&r, the system Earth's governments left in charge. Its codes were valid. &oEarth is safe. Come home.&r",
                        "",
                        "Marian Colony didn't risk everyone on one message. It sent six people first, on the Pilgrim. You were one of them.")
                .check();

        c.quest("orders", 0, -1.5).title("Your Orders").icon("minecraft:map").shape("circle").size(0.75).optional().after("wake").xp(10)
                .subtitle("Five objectives")
                .desc("The Pilgrim's crew have five jobs. They're along the bottom of this page, and they stay there until they're done:",
                        "",
                        "&6Verify the all-clear and report to Marian Colony.&r",
                        "&6Establish mining operations.&r",
                        "&6Produce resources, power and technology.&r",
                        "&6Restore long-range communications.&r",
                        "&6Prepare landing sites.&r")
                .check();

        c.quest("book", 2, -1.5).title("This Book").icon("ftbquests:book").shape("circle").size(0.75).optional().after("wake").xp(10)
                .subtitle("How the story moves")
                .desc("The story comes one chapter at a time. Each chapter opens when you finish the one before it.",
                        "",
                        "Some tools are &6locked until their chapter&r. You can pick them up and craft them, but they won't work yet, and their tooltip says which chapter opens them.",
                        "",
                        "The &6Field Manuals&r teach each big machine mod once it opens. &6The World&r tracks what you find out there.")
                .check();

        c.quest("thoughts", 4, -1.5).title("Your Thoughts").icon("minecraft:spyglass").shape("circle").size(0.75).optional().after("wake").xp(10)
                .subtitle("Listen to yourself")
                .desc("Your own thoughts show up above your hotbar in orange, and stay in chat so you can scroll back.",
                        "",
                        "Thoughts notice things and say why they matter. This book says what to do about them.")
                .check();

        c.quest("keystone", 6.5, -1.5).title("The Keystone").icon("allclear:keystone").shape("hexagon").size(1.5).optional().after("wake")
                .subtitle("Where all this ends")
                .desc("Marian Colony's archive has one line about it: &oKeystone Protocol. Sealed.&r Nobody on Mars knows what it is.",
                        "",
                        "Everything in this book leads to building one.",
                        "",
                        "&7It will take everything you find, and the best of every machine you learn to build.")
                .item("allclear:keystone", 1);

        // The five objectives, along the bottom of the page. They complete later in the story.
        // The last column is the task's hover: what actually completes it (design feedback: say what's needed).
        String[][] objectives = {
                {"confirm", "Verify the All-Clear", "allclear:short_range_radio", "mission_confirm",
                        "Report home that Earth is safe, as the recall said.", "Chapter 1, part 2",
                        "Send your first radio report home from the settlement"},
                {"mining", "Establish Mining", "minecraft:iron_pickaxe", "mission_mining",
                        "Marian Colony is short of rare metals. Earth isn't. Find a deposit and set up a working mine.", "Chapter 2, part 1",
                        "Use a survey beacon with a drill and storage within 12 blocks"},
                {"power", "Resources, Power, Technology", "minecraft:blast_furnace", "mission_power",
                        "Turn raw ore into the machines a return needs.", "Chapter 2, part 1",
                        "Use a survey beacon with smelting and power within 12 blocks"},
                {"link", "Long-Range Communications", "minecraft:lightning_rod", "mission_link",
                        "Build a relay that can reach Mars on its own, without borrowing anyone's transmitter.", "Chapter 3, part 1",
                        "Bring your own long-range relay online"},
                {"landing", "Prepare Landing Sites", "minecraft:beacon", "mission_landing",
                        "Clear and mark sites where Marian Colony's ships can come down.", "Chapter 3, part 3",
                        "Transmit 3 survey beacons as landing sites"},
        };
        for (int i = 0; i < objectives.length; i++) {
            String[] o = objectives[i];
            c.quest("mission_" + o[0], -4 + i * 2.0, 2).title(o[1]).icon(o[2]).shape("octagon").size(0.9).after("wake")
                    .subtitle("Mission objective " + (i + 1) + " of 5")
                    .desc(o[4], "", "&7Finished later, in " + o[5] + ".", "", "&7When it's done, the colony sees progress: Marian Colony's launch readiness " + (o[0].equals("landing") ? "+20." : "+10."))
                    .event(o[3], o[6]);
        }
        return c;
    }
}

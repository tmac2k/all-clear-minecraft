/**
 * Chapter 0, Mission Brief: the first page. "Wake Up" completes the moment the player wakes and
 * opens chapter 1, so nobody has to read before playing. The reading quests are optional. "Your
 * Orders" lists the Pilgrim's five mission objectives as Marian Colony wrote them. Each objective is a quest
 * in the section where it's done (The Welcome, Dig In twice, Our Own Voice, Skyward), so every quest on a
 * page can be finished on that page. After the reveal they read differently: every one helps STEWARD.
 */
final class Ch0MissionBrief {
    private Ch0MissionBrief() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch0", BuildQuests.Group.STORY, "allclear:crew_patch_1", "Mission Brief",
                "What Marian Colony sent the Pilgrim to do").autoclaim();
        c.section("Mission brief: your orders");

        c.quest("wake", 0, 0).title("Wake Up").icon("allclear:hull_plate").shape("hexagon").size(1.5)
                .subtitle("Something happened on the first night")
                .todo("Nothing to do: this completes by itself when you wake in the Pilgrim's cabin.")
                .desc("You're in the Pilgrim's cabin. Your head hurts. The other five seats are empty. Find somewhere safe before dark.",
                        "",
                        "&6Chapter 1: Stranded&r is open. The rest of this page can wait.")
                .event("wake", "Wake up in the Pilgrim's cabin")
                .command("/allclear chapter 1");

        c.quest("recall", -2, -1.5).title("The Recall").icon("allclear:short_range_radio").shape("circle").size(0.75).optional().after("wake").xp(10)
                .subtitle("Forty years of waiting")
                .todo("Optional. Read this page, then click the checkmark under Tasks to complete it.")
                .desc("When the war couldn't be stopped, three thousand people left Earth for Mars. They became Marian Colony.",
                        "",
                        "Forty years later a message came from &6STEWARD&r, the system Earth's governments left in charge. Its codes were valid. &oEarth is safe. Come home.&r",
                        "",
                        "Marian Colony didn't risk everyone on one message. It sent six people first, on the Pilgrim. You were one of them.")
                .check();

        c.quest("orders", 0, -1.5).title("Your Orders").icon("minecraft:map").shape("circle").size(0.75).optional().after("wake").xp(10)
                .subtitle("Five objectives")
                .todo("Optional. Read this page, then click the checkmark under Tasks to complete it.")
                .desc("The Pilgrim's crew have five jobs:",
                        "",
                        "&6Verify the all-clear and report to Marian Colony.&r",
                        "&6Establish mining operations.&r",
                        "&6Produce resources, power and technology.&r",
                        "&6Restore long-range communications.&r",
                        "&6Prepare landing sites.&r",
                        "",
                        "Each one is a quest of its own, where the story gets to it. Every one done raises Marian Colony's launch readiness.")
                .check();

        c.quest("book", 2, -1.5).title("This Book").icon("ftbquests:book").shape("circle").size(0.75).optional().after("wake").xp(10)
                .subtitle("How the story moves")
                .todo("Optional. Read this page, then click the checkmark under Tasks to complete it.")
                .desc("The story comes one chapter at a time. Each chapter opens when you finish the one before it.",
                        "",
                        "Some tools are &6locked until their chapter&r. You can pick them up and craft them, but they won't work yet, and their tooltip says which chapter opens them.",
                        "",
                        "The &6Field Manuals&r teach each big machine mod once it opens. &6The World&r tracks what you find out there.")
                .more("&7While All Clear is in testing, it keeps a local play log: story steps, chapters, deaths, where you got stuck, and any notes you add with /allclear_note. It holds player names and positions, no chat. Nothing leaves your computer.",
                        "",
                        "&7It's in allclear-blackbox in your game folder; /allclear_blackbox shows a summary. Turn it off in config/allclear-blackbox.toml.")
                .check();

        c.quest("thoughts", 4, -1.5).title("Your Thoughts").icon("minecraft:spyglass").shape("circle").size(0.75).optional().after("wake").xp(10)
                .subtitle("Listen to yourself")
                .todo("Optional. Read this page, then click the checkmark under Tasks to complete it.")
                .desc("Your own thoughts show up above your hotbar in orange, and stay in chat so you can scroll back.",
                        "",
                        "Thoughts notice things and say why they matter. This book says what to do about them.")
                .check();

        c.quest("keystone", 6.5, -1.5).title("The Keystone").icon("allclear:keystone").shape("hexagon").size(1.5).optional().after("wake").xp(10)
                .subtitle("Where all this ends")
                .todo("Optional. Read this page, then click the checkmark under Tasks to complete it.")
                .desc("Marian Colony's archive has one line about it: &oKeystone Protocol. Sealed.&r Nobody on Mars knows what it is.",
                        "",
                        "Everything in this book leads to building one.",
                        "",
                        "&7It will take everything you find, and the best of every machine you learn to build.")
                .check();
        return c;
    }
}

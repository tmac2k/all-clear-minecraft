/**
 * CRADLE-01, the mountain laboratory, on a plate of its own under Chapter 2's page: below ground, as it is. Four required
 * quests run left to right from the Survey Beacon, which hears the lab, to Signed, which waits for them: the gate, the Deep
 * Hall, the Tunneler, the Reactor Hall. Any of it can be done at any time in the chapter. Lighting the reactor and five
 * quests beside the path stay optional. The mod's CradleStory gives the events, and gives the four by itself in a world
 * that has no lab.
 *
 * <p>The four are keyed as part of ch5, the part whose last page waits for them, so landing points, the card's list of open
 * quests and the playthrough all count them there.
 */
final class Cradle {
    private Cradle() {}

    static BuildQuests.Chapter under(BuildQuests.Chapter page) {
        double left = Double.MAX_VALUE, right = -Double.MAX_VALUE, bottom = -Double.MAX_VALUE, beacon = 0, signed = 0;
        for (var im : page.images) {
            if (!im.key().contains(".band_")) continue;
            right = Math.max(right, im.x() + im.w() / 2);
            bottom = Math.max(bottom, im.y() + im.h() / 2);
        }
        for (var q : page.quests) {
            if (q.key.equals("ch3.beacon")) beacon = q.x;
            if (q.key.equals("ch5.signed")) signed = q.x;
        }
        left = beacon - 1.5;
        double top = bottom + 0.75, high = 5, y = top + high / 2;
        page.place(path((signed - beacon) / 3), beacon, y);
        page.place(beside(signed - beacon), beacon, y);
        // The book draws a picture at 6/7 of the spacing between quests. On a plate this long that leaves the first quest outside it.
        double full = 7 / 6.0;
        page.backdrop("band_cradle_lab", Chapters.BAND + "slate_wide.png", (left + right) / 2, y, (right - left) * full, high * full, -2, null);
        // Right of the line that comes down from the beacon.
        return page.tab("cradle_lab", "CRADLE-01", Labels.colourFor(Chapters.BAND + "slate.png"), beacon + 1, top);
    }

    /** The main path, a {@code step} apart: the last stands right under Signed. */
    private static BuildQuests.Chapter path(double step) {
        var c = new BuildQuests.Chapter("ch5", BuildQuests.Group.STORY, "allclear:survey_beacon", "CRADLE-01", "The lab under the mountain");
        c.quest("lab_found", 0, 0).title("Something Still Turning").icon("create:cogwheel").shape("hexagon").size(1.25).after("ch3.beacon")
                .subtitle("It isn't ours")
                .todo("Walk to the gate of CRADLE-01.")
                .desc("Something is still turning under a mountain, a long way off.",
                        "",
                        "Right-click any survey beacon. It says in chat how far the gate is, which way, and its x and z.")
                .event("cradle_heard", "Hear it from your survey beacon")
                .event("cradle_found", "Walk to the gate of CRADLE-01")
                .give("minecraft:bread", 8).xp(60);

        c.quest("lab_deep", step, 0).title("The Deep Lift").icon("create:rope_pulley").shape("hexagon").size(1.25).after("lab_found")
                .subtitle("Seven stayed behind")
                .todo("Ride the Deep Lift down to the Deep Hall.")
                .desc("Forty-one people left here on the Lifeboat. Seven stayed, to fill the hold of a second ship.",
                        "",
                        "Their work went on a long way below the gate.")
                .event("cradle_deep", "Reach the Deep Hall")
                .give("minecraft:lantern", 8).xp(80);

        c.quest("lab_drive", 2 * step, 0).title("The Tunneler").icon("create:mechanical_drill").shape("hexagon").size(1.25).after("lab_deep")
                .subtitle("Start your own mine here")
                .todo("Climb into the Tunneler's cabin and pull the lever. Pull it again to stop.")
                .desc("You can run your mining from here. The Tunneler digs a tunnel and keeps the ore in its barrels. Its engines burn coal.",
                        "",
                        "Orange floor squares mark room for your own machines, so you can automate the rest.")
                .event("cradle_drive", "Start the Tunneler")
                .give("create:shaft", 16).xp(100);

        c.quest("lab_reactor", 3 * step, 0).title("Cold, Until Now").icon("mekanismgenerators:fission_reactor_casing").shape("hexagon").size(1.25).after("lab_drive")
                .subtitle("Fuel gone to Mars")
                .todo("Take the Hot Lift down and walk into the Reactor Hall.")
                .desc("The lab had its own reactor. They shut it down and sent the fuel to Mars, because Mars needed it more.",
                        "",
                        "The rest of it stayed, on an island in still water.")
                .event("cradle_reactor", "Reach the Reactor Hall")
                .give("create:brass_casing", 8).xp(150);

        return c;
    }

    private static BuildQuests.Chapter beside(double far) {
        var c = new BuildQuests.Chapter("cradle", BuildQuests.Group.STORY, "allclear:survey_beacon", "CRADLE-01", "The lab under the mountain");

        // Everything in it is built and piped; what a player brings is the fuel. Its waste ends as the Vesper Seal's polonium.
        c.quest("light", far - 3, 1.5).title("Somebody Should Tell Pranab").icon("mekanism:pellet_polonium").shape("gear").size(1.5).optional().hidden().after("ch5.lab_reactor").hideLines()
                .subtitle("Turn it back on")
                .todo("Optional. Pull the lever beside the reactor in CRADLE-01.")
                .desc("Pranab kept his morning round for fifty-two days after it went cold. Nothing in there is broken, and there is a cupful of fuel left.",
                        "",
                        "While it runs, it gives power, and the lab turns its waste into polonium pellets. There is enough fuel left for the first one.")
                .more("&lHow to keep it going&r",
                        "",
                        "The Fuel Works makes the fuel. Its pipes, power and acid are ready, but four machines are missing. Put each one on its numbered place, with its screen facing you:",
                        "",
                        "&62:&r Chemical Oxidizer",
                        "&63:&r Chemical Dissolution Chamber",
                        "&64:&r Chemical Infuser",
                        "&65:&r Isotopic Centrifuge",
                        "",
                        "The two drawers hold 10 Uranium Ingots and 5 Fluorite to start with. That makes the fuel for one pellet. Add more of both to keep going.",
                        "{@pagebreak}",
                        "&lWhere it all goes&r",
                        "",
                        "&6Power:&r the steam turns the turbine next door and comes back as water. The Battery Room stores the power.",
                        "",
                        "&6Waste:&r it goes up to the Sun Deck, which only works by day, and comes down to the Pellet Room as polonium.",
                        "",
                        "&6Pellets:&r take them out of the chamber in the Pellet Room. Each one uses a Fluorite Dust from the drawer above it.",
                        "",
                        "&cDon't break the waste pipes while it runs.&r If the reactor gets too hot or runs dry, it stops itself. Pull the lever to start it again.")
                .event("cradle_lit", "Start the reactor in CRADLE-01")
                .give("mekanism:alloy_atomic", 8).xp(400);

        c.quest("pellet", far - 0.25, 1.5).title("Small and Heavy").icon("mekanism:pellet_polonium").optional().hidden().after("light")
                .todo("Optional. Go to the Pellet Room when the first pellet is ready.")
                .desc("Leave the reactor running. A bell rings when the first pellet drops.",
                        "",
                        "The Pellet Room is off the Yellow Hall, outside the reactor's airlock.")
                .event("cradle_pellet", "See the first polonium pellet")
                .give("mekanism:dust_fluorite", 8).xp(200);

        // ---------------------------------------------------------------- beside it: the Works above, the quiet places below
        c.quest("loop", 2.75, -1.5).title("First Loop").icon("minecraft:lever").optional().hidden().after("ch5.lab_found")
                .todo("Optional. Pull the main lever in the First Loop.")
                .desc("The lab's first line, standing still.")
                .event("cradle_loop", "Pull the main lever in the First Loop")
                .give("create:andesite_alloy", 8).xp(60);

        c.quest("ore", 5.5, -1.5).title("Ore Without Legs").icon("create:crushing_wheel").optional().hidden().after("loop")
                .todo("Optional. Switch on the Ore Hall.")
                .desc("Ore can walk to the machines on its own.")
                .event("cradle_ore", "Switch on the Ore Hall")
                .give("create:andesite_alloy", 8).xp(80);

        c.quest("square", 8.25, -1.5).title("An Orange Square").icon("minecraft:orange_concrete").optional().hidden().after("ore")
                .todo("Optional. Put any machine on an orange square in CRADLE-01.")
                .desc("The marked squares are floor kept free for your own machines.")
                .event("cradle_square", "Put a machine on an orange square")
                .give("create:cogwheel", 16).xp(60);

        c.quest("pit", 11, -1.5).title("The Builder Pit").icon("rftoolsbuilder:builder").optional().hidden().after("square", "ch6.voice").hideLines()
                .todo("Optional. Place an RFTools Builder in the cavern of CRADLE-01's Builder Pit.")
                .desc("A pit cut square and left for a Builder that never came.")
                .event("cradle_pit", "Place a Builder by the pit")
                .give("minecraft:redstone_lamp", 8).xp(120);

        c.quest("garden", 2.75, 1.5).title("Seven Cups").icon("minecraft:flower_pot").optional().secret().after("ch5.lab_found")
                .todo("Optional. Climb to the garden above the greenhouse.")
                .desc("Somebody kept a garden up here, out of the way of the work.")
                .event("cradle_garden", "Reach the roof garden")
                .give("minecraft:bread", 16).xp(40);

        return c;
    }
}

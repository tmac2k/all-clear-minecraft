/**
 * CRADLE-01, the mountain laboratory: ten optional quests, five along a main path and five beside it, their own section at the right end of Chapter 2's page.
 * Each is one action, and the whole section stays off the page until there is a lab and the player has heard of it
 * (the mod's CradleStory gives the events). Added after the page is laid out, so nothing already on it moves.
 */
final class Cradle {
    private Cradle() {}

    static BuildQuests.Chapter beside(BuildQuests.Chapter page) {
        double right = -Double.MAX_VALUE, top = 0, bottom = 0;
        for (var im : page.images) {
            if (!im.key().contains(".band_")) continue;
            right = Math.max(right, im.x() + im.w() / 2);
            top = im.y() - im.h() / 2;
            bottom = im.y() + im.h() / 2;
        }
        double x0 = right + 0.75, width = 10;
        page.place(build(), x0 + 0.9, 0);
        // The plate and its title show once the gate is reached: an empty one would give the lab away.
        page.backdrop("band_cradle_lab", Chapters.BAND + "slate.png", x0 + width / 2, (top + bottom) / 2, width, bottom - top, -2, "cradle.found");
        var label = new Labels.Label(page.key + "_cradle_lab", "CRADLE-01", Labels.colourFor(Chapters.BAND + "slate.png"), false);
        BuildQuests.LABELS.add(label);
        double w = 0.5 * label.aspect();
        page.backdrop("title_cradle_lab", Labels.RES + label.name() + ".png", x0 + 0.45 + w / 2, top, w, 0.5, 1, "cradle.found");
        return page;
    }

    private static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("cradle", BuildQuests.Group.STORY, "allclear:survey_beacon", "CRADLE-01", "The lab under the mountain");

        // ---------------------------------------------------------------- the main path: gate, underground, Tunneler, reactor, power
        // Two tasks, and secret: it appears when the first is done, which is the beacon hearing the lab.
        c.quest("found", 0, 0).title("Something Still Turning").icon("create:cogwheel").shape("hexagon").size(1.25).optional().secret()
                .subtitle("It isn't ours")
                .todo("Optional. Walk to the gate of CRADLE-01.")
                .desc("Something is still turning under a mountain, a long way off.",
                        "",
                        "Lost the way? Right-click your survey beacon.")
                .event("cradle_heard", "Hear it from your survey beacon")
                .event("cradle_found", "Walk to the gate of CRADLE-01")
                .give("minecraft:bread", 8).xp(60);

        c.quest("deep", 2, 0).title("The Deep Lift").icon("create:rope_pulley").shape("hexagon").size(1.25).optional().hidden().after("found")
                .subtitle("Seven stayed behind")
                .todo("Optional. Ride the Deep Lift down to the Deep Hall.")
                .desc("Forty-one people left here on the Lifeboat. Seven stayed, to fill the hold of a second ship.",
                        "",
                        "Their work went on a long way below the gate.")
                .event("cradle_deep", "Reach the Deep Hall")
                .give("minecraft:lantern", 8).xp(80);

        c.quest("drive", 4, 0).title("The Tunneler").icon("create:mechanical_drill").shape("hexagon").size(1.25).optional().hidden().after("deep")
                .subtitle("Her last drive")
                .todo("Optional. Climb into the Tunneler's cabin and pull the lever.")
                .desc("The ship was late, then it had no date at all. They voted to finish the load anyway, and this is what they dug it with.",
                        "",
                        "She's parked with her cutting head to the rock.")
                .event("cradle_drive", "Start the Tunneler")
                .give("create:shaft", 16).xp(100);

        c.quest("reactor", 6, 0).title("Cold, Until Now").icon("mekanismgenerators:fission_reactor_casing").shape("hexagon").size(1.25).optional().hidden().after("drive")
                .subtitle("Fuel and rods gone to Mars")
                .todo("Optional. Take the Hot Lift down and walk into the Reactor Hall.")
                .desc("The lab had its own reactor. They shut it down and sent the fuel to Mars, because Mars needed it more.",
                        "",
                        "The shell stayed, on an island in still water.")
                .event("cradle_reactor", "Reach the Reactor Hall")
                .give("create:brass_casing", 8).xp(150);

        // The end of the path waits for late Chapter 2, when its parts can be made.
        c.quest("light", 8, 0).title("Somebody Should Tell Pranab").icon("mekanism:pellet_plutonium").shape("gear").size(1.5).optional().hidden().after("reactor", "hub.source").hideLines()
                .subtitle("Turn it back on")
                .todo("Optional. Finish the reactor in CRADLE-01, then right-click it and press Activate.")
                .desc("Pranab kept his morning round for fifty-two days after it went cold. Nothing in there is broken.",
                        "",
                        "It needs fuel, and water to keep it cool. Lit, it gives power, and the waste that plutonium is made from.")
                .more("&lWhat the shell is missing&r",
                        "",
                        "&6Inside:&r on each of the 9 lit squares, 6 Fission Fuel Assemblies with a Control Rod Assembly on top. That's 54 and 9.",
                        "",
                        "&6Walls:&r swap 4 glass blocks for Fission Reactor Ports: water in, fuel in, steam out, waste out.",
                        "",
                        "&6Last:&r close the doorway with 2 Reactor Glass.",
                        "",
                        "&cStart slowly. Keep the water coming and give the steam somewhere to go, or it overheats.&r The Fuel Works next door is laid out for making the fuel.")
                .event("cradle_lit", "Start the reactor in CRADLE-01")
                .give("mekanism:alloy_atomic", 8).xp(400);

        // ---------------------------------------------------------------- beside it: the Works above, the quiet places below
        c.quest("loop", 1, -1.5).title("First Loop").icon("minecraft:lever").optional().hidden().after("found")
                .todo("Optional. Pull the main lever in the First Loop.")
                .desc("The lab's first line, standing still.")
                .event("cradle_loop", "Pull the main lever in the First Loop")
                .give("create:andesite_alloy", 8).xp(60);

        c.quest("ore", 3, -1.5).title("Ore Without Legs").icon("create:crushing_wheel").optional().hidden().after("loop")
                .todo("Optional. Switch on the Ore Hall.")
                .desc("Ore can walk to the machines on its own.")
                .event("cradle_ore", "Switch on the Ore Hall")
                .give("create:andesite_alloy", 8).xp(80);

        c.quest("square", 5, -1.5).title("An Orange Square").icon("minecraft:orange_concrete").optional().hidden().after("ore")
                .todo("Optional. Put any machine on an orange square in CRADLE-01.")
                .desc("The marked squares are floor kept free for your own machines.")
                .event("cradle_square", "Put a machine on an orange square")
                .give("create:cogwheel", 16).xp(60);

        c.quest("pit", 7, -1.5).title("The Builder Pit").icon("rftoolsbuilder:builder").optional().hidden().after("square", "ch6.voice").hideLines()
                .todo("Optional. Place an RFTools Builder in the cavern of CRADLE-01's Builder Pit.")
                .desc("A pit cut square and left for a Builder that never came.")
                .event("cradle_pit", "Place a Builder by the pit")
                .give("minecraft:redstone_lamp", 8).xp(120);

        c.quest("garden", 1, 1.5).title("Seven Cups").icon("minecraft:flower_pot").optional().secret().after("found")
                .todo("Optional. Climb to the garden above the greenhouse.")
                .desc("Somebody kept a garden up here, out of the way of the work.")
                .event("cradle_garden", "Reach the roof garden")
                .give("minecraft:bread", 16).xp(40);

        return c;
    }
}

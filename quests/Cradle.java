/**
 * CRADLE-01, the mountain laboratory: nine optional quests, their own section at the right end of Chapter 2's page.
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
        double x0 = right + 0.75, width = 9.5;
        page.place(build(), x0 + 0.75, 0);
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

        c.quest("loop", 2, -1).title("First Loop").icon("minecraft:lever").optional().hidden().after("found")
                .todo("Optional. Pull the main lever in the First Loop.")
                .desc("The lab's first line, standing still.")
                .event("cradle_loop", "Pull the main lever in the First Loop")
                .give("create:andesite_alloy", 8).xp(60);

        c.quest("deep", 2, 1).title("The Deep Lift").icon("create:rope_pulley").optional().hidden().after("found")
                .todo("Optional. Ride a lift down to the Deep Hall.")
                .desc("The lab goes a long way below its gate.")
                .event("cradle_deep", "Reach the Deep Hall")
                .give("minecraft:lantern", 8).xp(80);

        c.quest("drive", 4, 1).title("The Tunneler").icon("create:mechanical_drill").optional().hidden().after("deep")
                .todo("Optional. Pull the lever that starts the Tunneler.")
                .desc("It has been waiting with its cutting head to the rock.")
                .event("cradle_drive", "Start the Tunneler")
                .give("create:shaft", 16).xp(100);

        c.quest("ore", 4, -1).title("Ore Without Legs").icon("create:crushing_wheel").optional().hidden().after("loop")
                .todo("Optional. Switch on the Ore Hall.")
                .desc("Ore can walk to the machines on its own.")
                .event("cradle_ore", "Switch on the Ore Hall")
                .give("create:andesite_alloy", 8).xp(80);

        c.quest("square", 6, -1).title("An Orange Square").icon("minecraft:orange_concrete").optional().hidden().after("ore")
                .todo("Optional. Put any machine on an orange square in CRADLE-01.")
                .desc("The marked squares are floor kept free for your own machines.")
                .event("cradle_square", "Put a machine on an orange square")
                .give("create:cogwheel", 16).xp(60);

        c.quest("pit", 6, 1).title("The Builder Pit").icon("rftoolsbuilder:builder").optional().hidden().after("square", "ch6.voice").hideLines()
                .todo("Optional. Place an RFTools Builder in the cavern of CRADLE-01's Builder Pit.")
                .desc("A pit cut square and left for a Builder that never came.")
                .event("cradle_pit", "Place a Builder by the pit")
                .give("minecraft:redstone_lamp", 8).xp(120);

        c.quest("reactor", 8, 0).title("Cold, Until Now").icon("mekanismgenerators:fission_reactor_casing").optional().hidden().after("drive", "hub.source").hideLines()
                .todo("Optional. Walk into the Reactor Hall of CRADLE-01 and look at the reactor.")
                .desc("A reactor shell on an island in still water. Nobody ever lit it.")
                .event("cradle_reactor", "Reach the Reactor Hall")
                .give("create:brass_casing", 8).xp(150);

        c.quest("garden", 0, 2).title("Seven Cups").icon("minecraft:flower_pot").optional().secret().after("found")
                .todo("Optional. Climb to the garden above the greenhouse.")
                .desc("Somebody kept a garden up here, out of the way of the work.")
                .event("cradle_garden", "Reach the roof garden")
                .give("minecraft:bread", 16).xp(40);

        return c;
    }
}

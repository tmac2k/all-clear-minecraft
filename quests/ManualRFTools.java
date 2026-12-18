/** Field manual: RFTools and Modular Routers (game plan 7.6), the relay's toolbox: screens, teleporters, routing. */
final class ManualRFTools {
    private ManualRFTools() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("manual_rftools", BuildQuests.Group.MANUALS, "rftoolsbase:machine_frame", "RFTools",
                "Screens, routers and a door between bases");
        c.quest("frame", 0, 0).title("Machine Frame").icon("rftoolsbase:machine_frame").after("ch6.voice")
                .todo("Craft 2 Machine Frames (RFTools); see the recipe in JEI.")
                .desc("Every RFTools machine starts as a frame: iron, gold and a little quartz. Build a few; you'll want more.")
                .item("rftoolsbase:machine_frame", 2).give("minecraft:gold_ingot", 8);
        c.quest("shards", 2, -1).title("Dimensional Shards").icon("rftoolsbase:dimensionalshard").after("frame")
                .todo("Collect 8 Dimensional Shards (RFTools): mine Dimensional Shard ore deep underground or in the Scorch (the Nether).")
                .desc("Glittering ore deep underground and in the Scorch. The teleporters and the best cells run on it.")
                .item("rftoolsbase:dimensionalshard", 8).xp(40);
        c.quest("power", 2, 1).title("Power Cells").icon("rftoolspower:cell1").after("frame")
                .todo("Craft a Powercell (Low) (RFTools Power); see its recipe in JEI.")
                .desc("A power cell banks energy for a whole base and shares it between cells in the same network.")
                .item("rftoolspower:cell1", 1).xp(40);
        c.quest("screen", 4, 1).title("Screens").icon("rftoolsutility:screen").after("power")
                .todo("Craft a Screen and a Screen Controller (RFTools Utility); see their recipes in JEI.")
                .desc("A screen, a controller and a module: your stores, your power and your tanks, read off a wall.",
                        "",
                        "STEWARD's facility is lined with them. Yours tell the truth.")
                .item("rftoolsutility:screen", 1).item("rftoolsutility:screen_controller", 1).loot("tier2").xp(60);
        c.quest("storage", 4, -1).title("Modular Storage").icon("rftoolsstorage:modular_storage").after("shards")
                .todo("Craft a Modular Storage block and a Tier 1 Storage Module (RFTools Storage); see their recipes in JEI.")
                .desc("Storage in a module you can pull out and carry. A base's stock in your pocket.")
                .item("rftoolsstorage:modular_storage", 1).item("rftoolsstorage:storage_module0", 1).xp(60);
        c.quest("router", 6, 1).title("Modular Router").icon("modularrouters:modular_router").after("screen")
                .todo("Craft a Modular Router and a Sender Module Mk1 (Modular Routers); see their recipes in JEI.")
                .desc("A small block that does one job forever: pull, push, place, break. Give it modules and walk away.")
                .item("modularrouters:modular_router", 1).item("modularrouters:sender_module_1", 1).xp(60);
        c.quest("teleport", 8, 0).title("A Door Between Bases").icon("rftoolsutility:matter_transmitter").shape("gear").size(1.5).after("storage", "router")
                .todo("Craft a Matter Transmitter, a Matter Receiver and a Dialing Device (RFTools Utility); see their recipes in JEI.")
                .desc("A transmitter, a receiver and a dialing device. Your mine, your farm and your relay, one step apart.",
                        "",
                        "&7The walk to the facility is still yours to make: nothing dials into a place you haven't been.")
                .item("rftoolsutility:matter_transmitter", 1).item("rftoolsutility:matter_receiver", 1).item("rftoolsutility:dialing_device", 1)
                .loot("tier3").xp(250);
        // Capstone (fun review r2), for the landing sites.
        c.quest("builder", 10, -1).title("The Builder").icon("rftoolsbuilder:builder").optional().after("teleport")
                .subtitle("Pads, not fields")
                .todo("Optional. Craft a Builder and a Shape Card (RFTools Builder); see their recipes in JEI.")
                .desc("Copies, moves and quarries whole volumes with a shape card.",
                        "",
                        "&7Marian Colony's orders say prepare landing sites. Whoever comes down, a flat pad beats a field, and the builder lays one in a minute.&r")
                .item("rftoolsbuilder:builder", 1).item("rftoolsbuilder:shape_card_def", 1).loot("tier4").xp(300);
        return c;
    }
}

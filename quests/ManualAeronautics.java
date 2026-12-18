/** Field manual: Create Aeronautics (game plan 7.6), the long way to the facility, by air. */
final class ManualAeronautics {
    private ManualAeronautics() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("manual_aeronautics", BuildQuests.Group.MANUALS, "aeronautics:propeller_bearing", "Aeronautics",
                "The facility is a long way off");
        c.quest("levitite", 0, 0).title("Levitite").icon("aeronautics:levitite").after("ch7.why")
                .todo("Have 8 Levitite (Create Aeronautics): make Levitite Blend and let it cure into Levitite; see JEI for both steps.")
                .desc("Levitite blend, cured, floats. Enough of it under a deck and the deck floats with it.")
                .item("aeronautics:levitite", 8).give("create:andesite_alloy", 16);
        c.quest("propeller", 2, -1).title("Propeller").icon("aeronautics:propeller_bearing").after("levitite")
                .todo("Craft a Propeller Bearing and an Andesite Propeller (Create Aeronautics); see their recipes in JEI.")
                .desc("A propeller bearing with sails on it pushes whatever it's built into. Rotation in, thrust out.")
                .item("aeronautics:propeller_bearing", 1).item("aeronautics:andesite_propeller", 1).xp(60);
        c.quest("envelope", 2, 1).title("Envelope and Burner").icon("aeronautics:white_envelope").after("levitite")
                .todo("Craft 8 Hot Air Envelopes and a Hot Air Burner (Create Aeronautics); see their recipes in JEI.")
                .desc("Or lift the old way: envelopes over an adjustable burner. Slower, cheaper, and quiet.")
                .item("aeronautics:white_envelope", 8).item("aeronautics:adjustable_burner", 1).xp(60);
        c.quest("helm", 4, 0).title("At the Helm").icon("simulated:navigation_table").after("propeller", "envelope")
                .todo("Craft a Navigation Table and a Gimbal Sensor (Create Aeronautics); see their recipes in JEI.")
                .desc("A navigation table steers; a gimbal sensor keeps her level. Your survey skiff taught you the rest.")
                .item("simulated:navigation_table", 1).item("simulated:gimbal_sensor", 1).loot("tier2").xp(80);
        c.quest("airship", 6, 0).title("Over the Dead Miles").icon("aeronautics:smart_propeller").shape("gear").size(1.5).after("helm")
                .todo("Craft 2 Smart Propellers (Create Aeronautics); see the recipe in JEI. Then build an airship that can carry you a long way.")
                .desc("Smart propellers that throttle themselves. Build something that can carry you, the crew and a hold across three thousand blocks of Restless country.",
                        "",
                        "&7Land well short of the plaza: STEWARD watches its sky.")
                .item("aeronautics:smart_propeller", 2).loot("tier3").xp(250);
        // Capstone (fun review r2).
        c.quest("dock", 8, 0).title("Docking").icon("simulated:docking_connector").optional().after("airship")
                .subtitle("A fleet")
                .todo("Optional. Craft 2 Docking Connectors (Create Aeronautics); see the recipe in JEI.")
                .desc("Docking connectors join two craft in the air. A fleet.",
                        "",
                        "&7Whatever comes down from Mars will want a tender to meet it.&r")
                .item("simulated:docking_connector", 2).loot("tier4").xp(200);
        return c;
    }
}

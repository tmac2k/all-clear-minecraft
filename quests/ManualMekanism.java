/** Field manual: Mekanism (game plan 6.5), the pre-war military industry the bunker opens. */
final class ManualMekanism {
    private ManualMekanism() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("manual_mekanism", BuildQuests.Group.MANUALS, "mekanism:steel_casing", "Mekanism",
                "Pre-war industry, out of the bunker's archive");
        c.quest("osmium", 0, 0).title("Osmium").icon("mekanism:ingot_osmium").after("ch5.bunkers")
                .todo("Have 8 Osmium Ingots (Mekanism): mine Osmium Ore and smelt the Raw Osmium in a furnace.")
                .desc("Mekanism's base metal. Mine osmium ore, smelt it.")
                .item("mekanism:ingot_osmium", 8).give("minecraft:redstone", 16);
        c.quest("infuser", 2, 0).title("Metallurgic Infuser").icon("mekanism:metallurgic_infuser").after("osmium")
                .todo("Craft a Metallurgic Infuser (Mekanism); see its recipe in JEI.")
                .desc("Infuses metals with carbon or redstone. Steel and infused alloy start here.")
                .item("mekanism:metallurgic_infuser", 1).xp(40);
        c.quest("steel", 4, -1).title("Steel Casing").icon("mekanism:steel_casing").after("infuser")
                .todo("Craft a Steel Casing and 4 Infused Alloy (Mekanism). Infused Alloy is Iron Ingots infused with Redstone in the Metallurgic Infuser; see JEI.")
                .desc("The frame every Mekanism machine is built on.")
                .item("mekanism:steel_casing", 1).item("mekanism:alloy_infused", 4).xp(60);
        c.quest("power", 4, 1).title("Power").icon("mekanismgenerators:heat_generator").after("infuser")
                .todo("Craft a Heat Generator, 8 Basic Universal Cables and a Basic Energy Cube (Mekanism); see their recipes in JEI.")
                .desc("A heat generator over lava, or solar by day. Cables carry it; a cube stores it.")
                .item("mekanismgenerators:heat_generator", 1).item("mekanism:basic_universal_cable", 8).item("mekanism:basic_energy_cube", 1)
                .xp(60);
        c.quest("enrich", 6, -1).title("Ore Doubling").icon("mekanism:enrichment_chamber").after("steel")
                .todo("Craft an Enrichment Chamber and an Energized Smelter (Mekanism); both are built on a Steel Casing; see JEI.")
                .desc("Enrichment chambers turn one ore into two dusts. Every Cradlite vein just got twice as rich.")
                .item("mekanism:enrichment_chamber", 1).item("mekanism:energized_smelter", 1).xp(80);
        c.quest("purify", 8, -1).title("Ore Tripling").icon("mekanism:purification_chamber").after("enrich")
                .todo("Craft a Purification Chamber (Mekanism); see its recipe in JEI. It needs oxygen gas to run.")
                .desc("Oxygen and a purification chamber: three from one.")
                .item("mekanism:purification_chamber", 1).xp(100);
        c.quest("logistics", 8, 1.4).title("Sorted").icon("mekanism:logistical_sorter").optional().after("enrich")
                .todo("Optional. Craft a Logistical Sorter and 16 Basic Logistical Transporters (Mekanism); see their recipes in JEI.")
                .desc("A logistical sorter and a run of transporters: ore in one end, ingots out the other, nobody carrying anything.")
                .item("mekanism:logistical_sorter", 1).item("mekanism:basic_logistical_transporter", 16).loot("tier2").xp(120);
        c.quest("miner", 10, 0).title("Digital Miner").icon("mekanism:digital_miner").shape("gear").size(1.5).after("purify", "power")
                .todo("Craft a Digital Miner (Mekanism); see its recipe in JEI.")
                .desc("Mines a whole area from where it stands, by filter. Quiet, steady, and it never needs to come up for air.")
                .item("mekanism:digital_miner", 1).give("allclear:cradlium_ingot", 4).xp(250);
        // Capstones (fun review r2): the tier 4 roll still buys something before the order.
        c.quest("sps", 12, -1).title("Antimatter").icon("mekanism:sps_casing").optional().after("miner")
                .subtitle("Past the Vesper seal")
                .todo("Optional. Craft an SPS Casing (Mekanism), part of the Supercritical Phase Shifter; see its recipe in JEI.")
                .desc("The polonium that seals the Vesper mark, pushed further: a supercritical phase shifter turns it into antimatter.",
                        "",
                        "&7STEWARD, on the relay: \"I kept the plans for forty years. Nobody was left to ask for them.\"&r")
                .item("mekanism:sps_casing", 1).loot("tier4").xp(300);
        c.quest("fusion", 12, 1).title("Fusion").icon("mekanismgenerators:fusion_reactor_controller").optional().after("miner")
                .subtitle("Power to be heard")
                .todo("Optional. Craft a Fusion Reactor Controller (Mekanism Generators); see its recipe in JEI.")
                .desc("A star in a box. Pre-war Earth was nearly there.",
                        "",
                        "&7The Keystone Cell has to reach everywhere STEWARD listens. Marian Colony, over the relay: \"Whatever you send, don't let it be the battery that fails.\"&r")
                .item("mekanismgenerators:fusion_reactor_controller", 1).loot("tier4").xp(400);
        Ch3Hub.spoke(c, 12, 2.5, "miner", "mekanism:pellet_polonium", 1, "Vesper Seal", "One polonium pellet: a fission reactor's waste, through a solar neutron activator. The far end of Mekanism; start early.");
        c.quests.get(c.quests.size() - 1).todo("Make 1 Polonium Pellet (Mekanism): Fission Reactor waste into a Solar Neutron Activator, then that Polonium, water and Fluorite Dust into a Pressurized Reaction Chamber.");
        return c;
    }
}

/** Field manual: Mekanism (game plan 6.5), the pre-war military industry the bunker opens. */
final class ManualMekanism {
    private ManualMekanism() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("manual_mekanism", BuildQuests.Group.MANUALS, "mekanism:steel_casing", "Mekanism",
                "Pre-war industry, out of the bunker's archive");
        c.quest("osmium", 0, 0).title("Osmium").icon("mekanism:ingot_osmium").after("ch5.bunkers")
                .desc("Mekanism's base metal. Mine osmium ore, smelt it.")
                .item("mekanism:ingot_osmium", 8).give("minecraft:redstone", 16);
        c.quest("infuser", 2, 0).title("Metallurgic Infuser").icon("mekanism:metallurgic_infuser").after("osmium")
                .desc("Infuses metals with carbon or redstone. Steel and infused alloy start here.")
                .item("mekanism:metallurgic_infuser", 1).xp(40);
        c.quest("steel", 4, -1).title("Steel Casing").icon("mekanism:steel_casing").after("infuser")
                .desc("The frame every Mekanism machine is built on.")
                .item("mekanism:steel_casing", 1).item("mekanism:alloy_infused", 4).xp(60);
        c.quest("power", 4, 1).title("Power").icon("mekanismgenerators:heat_generator").after("infuser")
                .desc("A heat generator over lava, or solar by day. Cables carry it; a cube stores it.")
                .item("mekanismgenerators:heat_generator", 1).item("mekanism:basic_universal_cable", 8).item("mekanism:basic_energy_cube", 1)
                .xp(60);
        c.quest("enrich", 6, -1).title("Ore Doubling").icon("mekanism:enrichment_chamber").after("steel")
                .desc("Enrichment chambers turn one ore into two dusts. Every Cradlite vein just got twice as rich.")
                .item("mekanism:enrichment_chamber", 1).item("mekanism:energized_smelter", 1).xp(80);
        c.quest("purify", 8, -1).title("Ore Tripling").icon("mekanism:purification_chamber").after("enrich")
                .desc("Oxygen and a purification chamber: three from one.")
                .item("mekanism:purification_chamber", 1).xp(100);
        c.quest("logistics", 8, 1.4).title("Sorted").icon("mekanism:logistical_sorter").optional().after("enrich")
                .desc("A logistical sorter and a run of transporters: ore in one end, ingots out the other, nobody carrying anything.")
                .item("mekanism:logistical_sorter", 1).item("mekanism:basic_logistical_transporter", 16).loot("tier2").xp(120);
        c.quest("miner", 10, 0).title("Digital Miner").icon("mekanism:digital_miner").shape("gear").size(1.5).after("purify", "power")
                .desc("Mines a whole area from where it stands, by filter. Quiet, steady, and it never needs to come up for air.")
                .item("mekanism:digital_miner", 1).give("allclear:cradlium_ingot", 4).xp(250);
        // Capstones for Skyward (fun review r2): open with chapter 8, so the tier 4 roll still buys something before the order.
        c.quest("sps", 12, -1).title("Antimatter").icon("mekanism:sps_casing").optional().after("miner", "ch8.sky")
                .subtitle("Past the Vesper seal")
                .desc("The polonium that seals the Vesper mark, pushed further: a supercritical phase shifter turns it into antimatter.",
                        "",
                        "&7STEWARD, on the relay: \"I kept the plans for forty years. Nobody was left to ask for them.\"&r")
                .item("mekanism:sps_casing", 1).loot("tier4").xp(300);
        c.quest("fusion", 12, 1).title("Fusion").icon("mekanism:fusion_reactor_controller").optional().after("miner", "ch8.sky")
                .subtitle("Power to be heard")
                .desc("A star in a box. Pre-war Earth was nearly there.",
                        "",
                        "&7The Keystone Cell has to reach everywhere STEWARD listens. Marian Colony, over the relay: \"Whatever you send, don't let it be the battery that fails.\"&r")
                .item("mekanism:fusion_reactor_controller", 1).loot("tier4").xp(400);
        Ch3Hub.spoke(c, 12, 2.5, "miner", "mekanism:pellet_polonium", 1, "Vesper Seal", "One polonium pellet: a fission reactor's waste, through a solar neutron activator. The far end of Mekanism; start early.");
        return c;
    }
}

/** Field manual: Applied Energistics 2 (game plan 7.6), digital storage for the long game. */
final class ManualAE2 {
    private ManualAE2() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("manual_ae2", BuildQuests.Group.MANUALS, "ae2:controller", "Applied Energistics",
                "Matter into data, and back");
        c.quest("certus", 0, 0).title("Certus Quartz").icon("ae2:certus_quartz_crystal").after("ch6.contact")
                .todo("Collect 8 Certus Quartz Crystals (Applied Energistics): mine them in meteorite craters, which a Meteorite Compass points to, or harvest clusters from Budding Certus Quartz.")
                .desc("Grows in meteorite craters and from budding certus. The start of everything AE2.")
                .item("ae2:certus_quartz_crystal", 8).give("minecraft:quartz", 16);
        c.quest("fluix", 2, 0).title("Fluix").icon("ae2:fluix_crystal").after("certus")
                .todo("Have 8 Fluix Crystals (Applied Energistics): drop a Charged Certus Quartz Crystal, Redstone Dust and Nether Quartz into water together.")
                .desc("Charged certus, redstone and nether quartz in water.")
                .item("ae2:fluix_crystal", 8).xp(40);
        c.quest("charger", 2, 2).title("Charger").icon("ae2:charger").after("certus")
                .todo("Craft a Charger (Applied Energistics); see its recipe in JEI. Once placed, it needs power to charge certus quartz.")
                .desc("Charges certus quartz. Needs power.")
                .item("ae2:charger", 1).xp(30);
        c.quest("inscriber", 4, 0).title("Inscriber").icon("ae2:inscriber").after("fluix")
                .todo("Craft an Inscriber (Applied Energistics); see its recipe in JEI. Its four presses come from breaking the Mysterious Cube inside a meteorite.")
                .desc("Presses circuits: the processors every AE2 device needs. Meteorites hold the presses.")
                .item("ae2:inscriber", 1).xp(60);
        c.quest("controller", 6, 0).title("ME Controller").icon("ae2:controller").shape("hexagon").size(1.25).after("inscriber")
                .todo("Craft an ME Controller (Applied Energistics); see its recipe in JEI. It needs processors made in the Inscriber.")
                .desc("The heart of a network.")
                .item("ae2:controller", 1).xp(80);
        c.quest("drive", 8, -1).title("Drive and Cells").icon("ae2:drive").after("controller")
                .todo("Craft an ME Drive and 2 1k ME Item Storage Cells (Applied Energistics); see their recipes in JEI.")
                .desc("A drive holds storage cells. Every item in one place, searchable.")
                .item("ae2:drive", 1).item("ae2:item_storage_cell_1k", 2).xp(80);
        c.quest("terminal", 8, 1).title("Crafting Terminal").icon("ae2:crafting_terminal").after("controller")
                .todo("Craft an ME Crafting Terminal (Applied Energistics); see its recipe in JEI.")
                .desc("See the network, and craft from it.")
                .item("ae2:crafting_terminal", 1).xp(60);
        c.quest("autocraft", 10, 0).title("Autocrafting").icon("ae2:molecular_assembler").shape("gear").size(1.5).after("drive", "terminal")
                .todo("Craft an ME Pattern Provider and a Molecular Assembler (Applied Energistics); see their recipes in JEI.")
                .desc("Pattern providers and molecular assemblers: ask the network for something and it makes it.")
                .item("ae2:pattern_provider", 1).item("ae2:molecular_assembler", 1).give("allclear:cradlium_ingot", 4).xp(250);
        // Optional extra: opens with the rest of the manual.
        c.quest("p2p", 12, -1).title("P2P Tunnels").icon("ae2:me_p2p_tunnel").optional().after("autocraft")
                .subtitle("One line, every channel")
                .todo("Optional. Craft 2 ME P2P Tunnels (Applied Energistics); see the recipe in JEI.")
                .desc("One cable, a thousand channels. Wire a whole base through a single line.")
                .item("ae2:me_p2p_tunnel", 2).loot("tier4").xp(200);
        // Capstone beside the Marian Colony Uplink it shares a trick with (fun review r2).
        c.quest("quantum", 12, 1).title("Quantum Link").icon("ae2:quantum_ring").optional().after("autocraft")
                .subtitle("The Uplink's trick, twice")
                .todo("Optional. Craft 8 ME Quantum Rings (Applied Energistics), enough for one end of a quantum bridge; see the recipe in JEI.")
                .desc("A network that spans any distance. Your bases, joined.",
                        "",
                        "&7The Marian Colony Uplink runs on the same entangled pair: one thing in two places, and nothing in between for STEWARD to rewrite.&r")
                .item("ae2:quantum_ring", 8).loot("tier4").xp(400);
        Ch3Hub.spoke(c, 10, 2.5, "autocraft", "ae2:quantum_entangled_singularity", 2, "Marian Colony Uplink", "Two quantum entangled singularities: a singularity from a matter condenser, then ender dust and a controlled explosion.");
        c.quests.get(c.quests.size() - 1).todo("Make 2 Quantum Entangled Singularities (Applied Energistics) for the Marian Colony Uplink: a Singularity and Ender Dust caught in an explosion; see JEI.");
        return c;
    }
}

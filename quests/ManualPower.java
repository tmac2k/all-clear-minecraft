/** Field manuals for chapter 3's machines: Oritech and Powah (game plan 3.5). */
final class ManualPower {
    private ManualPower() {}

    static BuildQuests.Chapter oritech() {
        var c = new BuildQuests.Chapter("manual_oritech", BuildQuests.Group.MANUALS, "oritech:pulverizer_block", "Oritech",
                "Industrial machines for the first base");
        c.quest("generator", 0, 0).title("Basic Generator").icon("oritech:basic_generator_block").after("ch3.goes_on")
                .todo("Craft a Basic Generator and 8 Energy Pipes (Oritech). Energy Pipes are 3 Electrum Ingots in a row; see JEI for the generator.")
                .desc("Burns fuel for power. Oritech machines run on energy, carried by energy pipes.")
                .item("oritech:basic_generator_block", 1).item("oritech:energy_pipe", 8).give("minecraft:coal", 16);
        c.quest("pulverizer", 2, -1).title("Pulverizer").icon("oritech:pulverizer_block").after("generator")
                .todo("Craft a Pulverizer (Oritech); see its recipe in JEI.")
                .desc("Grinds ore into dust: two from one. More metal from every vein.")
                .item("oritech:pulverizer_block", 1).xp(40);
        c.quest("furnace", 2, 1).title("Powered Furnace").icon("oritech:powered_furnace_block").after("generator")
                .todo("Craft a Powered Furnace (Oritech); see its recipe in JEI.")
                .desc("Smelts on power, fast, without fuel.")
                .item("oritech:powered_furnace_block", 1).xp(40);
        c.quest("pipes", 4, 1).title("Item Pipes").icon("oritech:item_pipe").after("furnace")
                .todo("Craft 16 Opaque Item Pipes (Oritech): Nickel Ingots between two rows of planks; see JEI.")
                .desc("Connect the pulverizer to the furnace and the furnace to a chest. The first automated line.")
                .item("oritech:item_pipe", 16).xp(30);
        c.quest("assembler", 4, -1).title("Assembler").icon("oritech:assembler_block").after("pulverizer")
                .todo("Craft an Assembler (Oritech); see its recipe in JEI.")
                .desc("Builds machine parts from plates and wire.")
                .item("oritech:assembler_block", 1).xp(60);
        c.quest("foundry", 6, -1).title("Foundry").icon("oritech:foundry_block").after("assembler")
                .todo("Craft a Foundry (Oritech); see its recipe in JEI.")
                .desc("Alloys metals. Electrum, steel and the stronger stuff.")
                .item("oritech:foundry_block", 1).xp(60);
        c.quest("centrifuge", 6, 1).title("Centrifuge").icon("oritech:centrifuge_block").after("pipes")
                .todo("Craft a Centrifuge (Oritech); see its recipe in JEI.")
                .desc("Separates. Dusts into their parts, fluids into theirs.")
                .item("oritech:centrifuge_block", 1).xp(60);
        c.quest("laser", 8, 0).title("Laser Arm").icon("oritech:laser_arm_block").shape("gear").size(1.5).after("foundry", "centrifuge")
                .todo("Craft an Enderic Laser (Oritech's laser arm); see its recipe in JEI.")
                .desc("A mining laser: points at a block far away and takes it, or at a tree, or a crop. Quiet, too.")
                .item("oritech:laser_arm_block", 1).give("allclear:cradlium_ingot", 2).xp(150);
        Ch3Hub.spoke(c, 10, 0, "laser", "oritech:overcharged_crystal", 4, "Keystone Cell", "Four overcharged crystals. Either these or Powah's nitro crystals: the cell takes either.");
        c.quests.get(c.quests.size() - 1).todo("Make 4 Overcharged Crystals (Oritech) for the Keystone Cell; see JEI. Powah's Nitro Crystals work instead.");
        return c;
    }

    static BuildQuests.Chapter powah() {
        var c = new BuildQuests.Chapter("manual_powah", BuildQuests.Group.MANUALS, "powah:energy_cell_basic", "Powah",
                "Power, stored and moved");
        c.quest("orb", 0, 0).title("Energizing Orb").icon("powah:energizing_orb").after("ch3.goes_on")
                .todo("Craft an Energizing Orb and an Energizing Rod (Starter) (Powah); see their recipes in JEI.")
                .desc("Powah's workbench: energizing rods charge the orb, and the orb turns ingredients into energized materials.")
                .item("powah:energizing_orb", 1).item("powah:energizing_rod_starter", 1).give("minecraft:iron_ingot", 8);
        c.quest("furnator", 2, -1).title("Furnator").icon("powah:furnator_starter").after("orb")
                .todo("Craft a Furnator (Starter) (Powah); see its recipe in JEI.")
                .desc("Burns anything that burns, for power.")
                .item("powah:furnator_starter", 1).xp(30);
        c.quest("solar", 2, 1).title("Solar Panel").icon("powah:solar_panel_starter").after("orb")
                .todo("Craft a Solar Panel (Starter) (Powah); see its recipe in JEI.")
                .desc("Power by day, silently. The Restless sleep by day too.")
                .item("powah:solar_panel_starter", 1).xp(30);
        c.quest("cell", 4, 0).title("Energy Cell").icon("powah:energy_cell_starter").after("furnator", "solar")
                .todo("Craft an Energy Cell (Starter) and 8 Energy Cable (Starter) (Powah); see their recipes in JEI.")
                .desc("Stores power for the night.")
                .more("Powah's Player Transmitter needs a Player Aerial Pearl. Craft an Aerial Pearl, then right-click a Restless with it.",
                        "That spends the pearl and the Restless. It does nothing to Packleaders or Elders.")
                .item("powah:energy_cell_starter", 1).item("powah:energy_cable_starter", 8).xp(40);
        c.quest("thermo", 6, 0).title("Thermo Generator").icon("powah:thermo_generator_starter").after("cell")
                .todo("Craft a Thermo Generator (Starter) (Powah); see its recipe in JEI.")
                .desc("Heat and coolant make power: lava or magma underneath, water on top.")
                .item("powah:thermo_generator_starter", 1).xp(60);
        c.quest("reactor", 8, 0).title("Reactor").icon("powah:reactor_starter").shape("gear").size(1.5).after("thermo")
                .todo("Craft 9 Reactor (Starter) blocks (Powah); see the recipe in JEI. Just craft them: building the reactor comes later.")
                .desc("A multiblock reactor running on uraninite. A lot of power, and a lot of responsibility.", "", "&7Craft the parts now. Building it waits for Powah's higher tiers: the tooltip says when.")
                .item("powah:reactor_starter", 9).loot("tier3").xp(200);
        c.quest("nitro", 10, 0).title("Nitro").icon("powah:reactor_nitro").optional().after("reactor")
                .subtitle("The top tier")
                .todo("Optional. Craft 9 Reactor (Nitro) blocks (Powah), the top-tier reactor; see the recipe in JEI.")
                .desc("The top tier. A reactor that could run a colony.")
                .item("powah:reactor_nitro", 9).loot("tier4").xp(400);
        Ch3Hub.spoke(c, 10, -2, "reactor", "powah:crystal_nitro", 4, "Keystone Cell", "Four nitro crystals from the energizing orb. Either these or Oritech's overcharged crystals: the cell takes either.");
        c.quests.get(c.quests.size() - 1).todo("Make 4 Nitro Crystals in the Energizing Orb (Powah) for the Keystone Cell; see JEI. Oritech's Overcharged Crystals work instead.");
        return c;
    }
}

/**
 * Field manual: Create (game plan 2.7). The settlers' blueprints, taught in order: rotation, the
 * first machines, processing, brass, then the drill that starts chapter 3's mining base. ATM-style:
 * every quest an item, every quest a reward.
 */
final class ManualCreate {
    private ManualCreate() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("manual_create", BuildQuests.Group.MANUALS, "create:cogwheel", "Create",
                "Gears, shafts and the settlers' blueprints");

        c.quest("alloy", 0, 0).title("Andesite Alloy").icon("create:andesite_alloy").after("ch2.blueprints")
                .todo("Have 16 Andesite Alloy (Create): craft Andesite with Iron Nuggets; see JEI for the layout.")
                .desc("Andesite and iron nuggets, mixed. Nearly every Create part starts here.")
                .item("create:andesite_alloy", 16).give("create:andesite_alloy", 8);
        c.quest("rotation", 2, 0).title("Something to Turn").icon("create:water_wheel").after("alloy")
                .todo("Craft a Water Wheel (Create); see its recipe in JEI. Placed in flowing water, it makes rotation.")
                .desc("Create machines need rotation. A water wheel in a stream is free and quiet.",
                        "",
                        "Quiet matters out here.")
                .item("create:water_wheel", 1).give("create:shaft", 16);
        c.quest("cogs", 4, 0).title("Shafts and Cogs").icon("create:cogwheel").after("rotation")
                .todo("Craft 4 Cogwheels and 1 Large Cogwheel (Create); see their recipes in JEI.")
                .desc("Shafts carry rotation in a line, cogs turn corners and change speed. Large to small doubles it.")
                .item("create:cogwheel", 4).item("create:large_cogwheel", 1).xp(20);
        c.quest("press", 6, -1).title("Mechanical Press").icon("create:mechanical_press").after("cogs")
                .todo("Craft a Mechanical Press (Create): needs a Shaft, an Andesite Casing and an Iron Block; see JEI.")
                .desc("Presses ingots into sheets. You'll want iron sheets for nearly everything next.")
                .item("create:mechanical_press", 1).give("minecraft:iron_ingot", 8);
        c.quest("millstone", 6, 1).title("Millstone").icon("create:millstone").after("cogs")
                .todo("Craft a Millstone (Create): needs a Cogwheel, an Andesite Casing and Stone; see JEI.")
                .desc("Grinds ore and stone. Gravel, flint, and more out of every ore.")
                .item("create:millstone", 1).xp(30);
        c.quest("fan", 8, 1).title("Encased Fan").icon("create:encased_fan").after("millstone")
                .todo("Craft an Encased Fan (Create): needs a Shaft, an Andesite Casing and a Propeller; see JEI.")
                .desc("Blow air through water to wash, through fire to smelt, through lava to blast. Bulk processing without a furnace in sight.")
                .item("create:encased_fan", 1).xp(40);
        c.quest("mixer", 8, -1).title("Mixer and Basin").icon("create:mechanical_mixer").after("press")
                .todo("Craft a Mechanical Mixer and a Basin (Create). The mixer needs a Cogwheel, an Andesite Casing and a Whisk; see JEI.")
                .desc("A mixer over a basin combines ingredients. Copper and zinc make brass.")
                .item("create:mechanical_mixer", 1).item("create:basin", 1).give("create:zinc_ingot", 4);
        c.quest("brass", 10, -1).title("Brass").icon("create:brass_ingot").after("mixer")
                .todo("Have 8 Brass Ingots (Create): mix Copper and Zinc Ingots in a Basin under a Mechanical Mixer, heated by a Blaze Burner.")
                .desc("The second tier. Brass makes the smarter machines.")
                .item("create:brass_ingot", 8).xp(60);
        c.quest("belts", 6, 3).title("Belts").icon("create:belt_connector").after("cogs")
                .todo("Craft 4 Mechanical Belts (from Dried Kelp) and 1 Depot (Create); see their recipes in JEI.")
                .desc("Belts move items and carry rotation. Depots hold one stack for a machine to work on.")
                .item("create:belt_connector", 4).item("create:depot", 1).xp(30);
        c.quest("drill", 10, 1).title("Mechanical Drill").icon("create:mechanical_drill").shape("hexagon").size(1.25).after("fan")
                .todo("Craft a Mechanical Drill (Create): needs Andesite Alloy, Iron Ingots and an Andesite Casing; see JEI.")
                .desc("A drill on a moving contraption chews through stone. Put one on a water wheel and you have the start of a mine.")
                .item("create:mechanical_drill", 1).give("create:andesite_alloy", 16);
        // Fun review backlog 17: each tech manual ends its first stretch with something that runs on its own.
        c.quest("automate", 12, 1).title("Hands Off").icon("create:mechanical_crafter").optional().after("drill", "belts")
                .todo("Optional. Craft 9 Mechanical Crafters (Create): each needs a Brass Casing, an Electron Tube and a Crafting Table; see JEI.")
                .desc("Nine mechanical crafters on a belt line: a recipe that makes itself while you're out. The point of all this rotation is not having to be there.")
                .item("create:mechanical_crafter", 9).loot("tier2").xp(120);
        c.quest("deployer", 12, -1).title("Deployer").icon("create:deployer").after("brass")
                .todo("Craft a Deployer (Create): needs a Brass Hand, an Andesite Casing and an Electron Tube; see JEI.")
                .desc("A mechanical hand: places, uses, presses. The heart of most automation.")
                .item("create:deployer", 1).xp(60);
        c.quest("precision", 14, 0).title("Precision Mechanism").icon("create:precision_mechanism").shape("gear").size(1.5).after("deployer")
                .todo("Make a Precision Mechanism (Create) by sequenced assembly: deployers add cogwheels and iron nuggets to a Golden Sheet, five loops. See JEI.")
                .desc("The capstone of early Create, assembled on a belt by deployers and presses. Proof you can build machines that build things.")
                .item("create:precision_mechanism", 1).give("create:brass_ingot", 16).xp(150);
        Ch3Hub.spoke(c, 16, 0, "precision", "create:precision_mechanism", 4, "Mandate Seal", "Four precision mechanisms. Build the sequenced assembly line once and let it run.");
        c.quests.get(c.quests.size() - 1).todo("Make 4 Precision Mechanisms (Create) for the Mandate Seal: build the sequenced assembly line once and let it run.");
        return c;
    }
}

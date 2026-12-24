/**
 * The Accord (game plan stage 5): Ars Nouveau, read as the Truce bond itself. Vigilite opens the codex;
 * the edited animals are what Truce was meant to do, and the Wilden what it did when it went wrong.
 * Concord, Cradlium bound to Vigilite, is the first alloy. A side chapter in the Story group, opened
 * with chapter 5.
 */
final class Accord {
    private Accord() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("accord", BuildQuests.Group.MANUALS, "ars_nouveau:novice_spell_book", "The Accord",
                "The bond between every Restless, and how to speak it");

        c.quest("bond", 0, 0).title("The Bond").icon("allclear:vigilite_shard").shape("hexagon").size(1.25).after("ch4.used_to_be")
                .subtitle("What Truce really made")
                .todo("Read this page, then click the checkmark under Tasks to complete it. The reward is 3 Vigilite Shards, enough for the Accord Codex.")
                .desc("Every Restless is bonded to every other. They share, they mourn, they hunt as one. That bond is real: you can measure it in anything alive.",
                        "",
                        "You don't carry the edit. But Vigilite carries the bond. With it, you can learn to speak it.")
                .check()
                .give("allclear:vigilite_shard", 3).xp(50);

        c.quest("codex", 2, 0).title("Accord Codex").icon("ars_nouveau:novice_spell_book").after("bond")
                .subtitle("Vigilite opens it")
                .todo("Craft an Accord Codex (Ars Nouveau's spell book), shapeless: 1 Book, 3 Vigilite Shards and 1 Copper Ingot. Have it in your inventory.")
                .desc("A book, three Vigilite shards and copper. Each page you learn is a phrase of the bond: a way to ask the world for something.")
                .item("ars_nouveau:novice_spell_book", 1)
                .xp(80);

        c.quest("jar", 4, -1).title("An Accord Jar").icon("ars_nouveau:source_jar").after("codex")
                .subtitle("Somewhere to keep it")
                .todo("Craft an Accord Jar: 3 Archwood Slabs on top, Glass left and right, 3 Archwood Slabs on the bottom. Archwood trees grow wild (Ars Nouveau).")
                .desc("The bond can be gathered and stored. Jars hold it for devices to draw on.")
                .item("ars_nouveau:source_jar", 1)
                .xp(60);

        c.quest("link", 6, -1).title("Accord Link").icon("ars_nouveau:agronomic_sourcelink").after("jar")
                .subtitle("From growing things")
                .todo("Craft an Agronomic Accord Link (Ars Nouveau): Accord Gem above and below, Gold Ingot left and right, Wheat in the middle.")
                .desc("An agronomic link gathers the bond from crops and trees growing nearby. Life makes it.")
                .item("ars_nouveau:agronomic_sourcelink", 1)
                .give("minecraft:bone_meal", 16).xp(60);

        c.quest("imbue", 6, 1).title("Imbuement").icon("ars_nouveau:imbuement_chamber").after("jar")
                .subtitle("Accord Gems")
                .todo("Craft an Imbuement Chamber (6 Archwood Planks, 2 Gold Ingots). Put Lapis Lazuli or Amethyst Shards in it to make Accord Gems. Have the chamber and 4 gems.")
                .desc("An imbuement chamber binds the bond into things. Lapis or amethyst becomes an Accord gem.")
                .item("ars_nouveau:imbuement_chamber", 1).item("ars_nouveau:source_gem", 4)
                .xp(80);

        c.quest("edited", 4, 2).title("Edited").icon("ars_nouveau:starbuncle_charm").optional().after("codex")
                .subtitle("Truce reached them too")
                .todo("Optional. Hold a Gold Nugget near a wild Edited Starbuncle to get a Starbuncle Token, then bind it with 4 Gold Ingots on a Binding Apparatus into a Starbuncle Charm.")
                .desc("Small creatures that help without being asked and never fight. This is what STEWARD meant Truce to make.",
                        "",
                        "Befriend one.")
                .item("ars_nouveau:starbuncle_charm", 1)
                .xp(80);

        c.quest("concord", 8, 0).title("Concord").icon("allclear:concord_ingot").shape("hexagon").size(1.25).after("imbue", "link")
                .subtitle("Earth's metal, bound by the bond")
                .todo("Craft a Concord Ingot (shapeless): 1 Cradlium Ingot, 4 Vigilite Shards and 1 Accord Gem (Ars Nouveau). Have it in your inventory.")
                .desc("Cradlium, four Vigilite shards and an Accord gem. The first of the three alloys.",
                        "",
                        "Whatever cures the Restless, if anything can, will be made of this.")
                .item("allclear:concord_ingot", 1)
                .give("allclear:concord_ingot", 1).xp(200);

        c.quest("first_edit", 10, 0).title("The First Edit").icon("ars_nouveau:wilden_tribute").shape("gear").size(1.5).optional().after("concord")
                .subtitle("Where Truce began")
                .todo("Optional. Kill The First Edit: on a Ritual Brazier, set a Summon Wilden ritual, add a Wilden Horn, Wilden Wing and Wilden Spike, and start it.")
                .desc("Truce's first test subject, in the wild where they let it go. What it did to animals before it ever touched a person.",
                        "",
                        "Summoned at a ritual brazier with a Wilden horn, wing and spike.")
                .kill("ars_nouveau:wilden_boss", 1, "Defeat the First Edit")
                .give("allclear:concord_ingot", 2).xp(400);
        return c;
    }
}

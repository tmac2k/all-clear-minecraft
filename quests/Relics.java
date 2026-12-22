/**
 * War Relics (proposal A, option S7, built in the boss pass of Dec 9): L_Ender's Cataclysm's bosses recast as
 * pre-war weapons STEWARD never cleaned up. One optional quest per boss, each opening with a found-document line.
 * Three of them drop what an alternative recipe takes in place of one Keystone part's hard input (ATM10's
 * either-or): the Harbinger for the Mandate Seal, the Netherite Monstrosity for the Keystone Cell, Ignis for the
 * Vesper Seal. Cataclysm opens at chapter 5, so the page does too. The Ender Guardian is on Skyward's page.
 */
final class Relics {
    private Relics() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("relics", BuildQuests.Group.WORLD, "cataclysm:witherite_block", "War Relics",
                "What the war left running");

        c.quest("intro", 0, 0).title("War Relics").icon("minecraft:written_book").shape("circle").optional().after("ch5.bunkers")
                .subtitle("What the war left running")
                .todo("Optional. Read this page, then click the checkmark below to complete it.")
                .desc("The bunker's inventory lists weapons the Protocol was meant to decommission. Most of them never were.",
                        "",
                        "STEWARD's cleanup took the people and left the machines. They're still out there, still guarding whatever they were last told to guard.",
                        "",
                        "An Explorer's Compass can point to each of their structures.",
                        "",
                        "&6None of this is needed.&r Three of them carry something that can stand in for a Keystone part.")
                .check()
                .xp(20);

        relic(c, "harbinger", 2, -2, "The Harbinger", "cataclysm:witherite_block", "cataclysm:the_harbinger", "A war machine", "an Ancient Factory (Overworld)", "Its Block of Witherite replaces the Mandate Seal's 4 Precision Mechanisms.",
                "\"Unit H-1 remains on station. Last order: hold the factory. Awaiting recall.\"",
                "Deep in an &6ancient factory&r: a war machine, still running its last order.",
                "Its &6witherite block&r stands in for the four precision mechanisms in the &6Mandate Seal&r.");
        relic(c, "monstrosity", 4, -2, "Netherite Monstrosity", "cataclysm:lava_power_cell", "cataclysm:netherite_monstrosity", "The forge's guard", "a Soul Black Smith in the Scorch (the Nether)", "Its Lava Power Cells replace the Keystone Cell's 4 crystals.",
                "\"Foundry sentinel. Do not approach while the forge is lit.\"",
                "In the Scorch, in a &6blacksmith's hall of soul fire&r: what was built to guard the war's forges.",
                "Its &6lava power cells&r stand in for the four crystals in the &6Keystone Cell&r.");
        relic(c, "ignis", 6, -2, "Ignis", "cataclysm:ignitium_ingot", "cataclysm:ignis", "The burning knight", "a Burning Arena in the Scorch (the Nether)", "Its Ignitium Ingot replaces the Vesper Seal's Polonium Pellet.",
                "\"Incendiary trial subject. Contained in the arena. Do not release.\"",
                "In the Scorch, in a &6burning arena&r: a trial that never ended.",
                "An &6ignitium ingot&r stands in for the polonium pellet in the &6Vesper Seal&r.");
        relic(c, "leviathan", 2, 2, "The Leviathan", "cataclysm:abyssal_egg", "cataclysm:the_leviathan", "Under the sea", "a Sunken City on the ocean floor", "It can only be hurt in water.",
                "\"Naval denial asset, deployed to the drowned city. Recovery: not attempted.\"",
                "Under the sea, in a &6sunken city&r. It's only beatable in the water: it can't be hurt anywhere else.",
                null);
        relic(c, "remnant", 4, 2, "Ancient Remnant", "cataclysm:remnant_skull", "cataclysm:ancient_remnant", "In the sand", "a Cursed Pyramid (desert)", null,
                "\"Site guardian, desert installation. Buried in place when the site was sealed.\"",
                "Under a &6cursed pyramid&r in the desert, buried with what it guarded.",
                null);
        relic(c, "maledictus", 6, 2, "Maledictus", "cataclysm:cursium_ingot", "cataclysm:maledictus", "In the ice", "a Frosted Prison (snowy biomes)", null,
                "\"Prisoner transferred to the northern facility. Containment indefinite.\"",
                "In a &6frosted prison&r, far north. Whatever it was, they kept it locked in the cold.",
                null);
        relic(c, "scylla", 8, 0, "Scylla", "cataclysm:essence_of_the_storm", "cataclysm:scylla", "The storm", "an Acropolis (out at sea)", null,
                "\"Weather-control trial, coastal acropolis. Storm activity ongoing.\"",
                "Out at sea, at an &6acropolis&r under a storm that has never cleared.",
                null);

        c.quest("all", 10, 0).title("Decommissioned").icon("minecraft:iron_block").shape("gear").size(1.5).optional().hidden().hideLines()
                .after("harbinger", "monstrosity", "ignis", "leviathan", "remnant", "maledictus", "scylla")
                .subtitle("Every one of them")
                .todo("Optional. Opens once all 7 War Relics bosses are dead. Read this page, then click the checkmark below to claim the reward.")
                .desc("Everything on the Protocol's list that was still running, stopped. Somebody had to finish the job.")
                .check()
                .loot("tier4").xp(1000);
        return c;
    }

    private static void relic(BuildQuests.Chapter c, String key, double x, double y, String title, String icon, String entity,
                              String subtitle, String site, String extra, String found, String where, String part) {
        var q = c.quest(key, x, y).title(title).icon(icon).shape("gear").size(1.25).optional().after("intro")
                .subtitle(subtitle)
                .todo("Optional. Find " + site + ", an L_Ender's Cataclysm structure, and kill " + title + " there."
                        + (extra == null ? "" : " " + extra));
        if (part == null) q.desc("&7&o" + found + "&r", "", where);
        else q.desc("&7&o" + found + "&r", "", where, "", part);
        q.kill(entity, 1, "Stop " + title).loot("tier3").xp(500);
    }
}

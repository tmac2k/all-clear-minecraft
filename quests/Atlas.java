/**
 * The Atlas (World group, game plan 4.8): one optional quest per kind of hold the Restless built,
 * found by walking into one. Completes on {@code allclear:story/hold_<structure>}.
 *
 * Game plan item 15 ("the Atlas is 29 identical quests"): the holds are grouped by country, one row
 * each, with a line of what that hold says about who built them. Each hold stays off the page until it's
 * entered (secret), so chapter 4's first hold doesn't open thirty quests at once, and pays a tier 1 roll
 * wherever it is: the higher tiers are the milestones'. Each row ends in a region milestone (every hold in
 * it, tier 2 or 3), and the count milestones (five kinds, fifteen, all) stand to the right, paying from the
 * hold table (five kinds pays only XP here: chapter 4's Five Kinds pays the roll for the same five). All
 * rewards are team rewards, so a team is paid once, not per member.
 */
final class Atlas {
    private Atlas() {}

    /** One row of the page: a kind of country, its holds, and what finishing it pays. */
    private record Region(String key, String title, String icon, String subtitle, String desc, String entryLoot, String[] milestoneLoot, String[][] holds) {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("atlas", BuildQuests.Group.WORLD, "minecraft:filled_map", "Atlas",
                "Every kind of hold the Restless built");
        Region[] regions = {
                new Region("open", "Open Country", "minecraft:grass_block", "Plains, forest, taiga",
                        "Every hold out in the open country. They build where the old towns were, and they build to be seen.",
                        "tier1", new String[]{"tier2", "hold"}, new String[][]{
                        {"keep_kayra", "Keep Kayra", "minecraft:stone_bricks", "A keep with no throne. Nobody rules here; everybody sleeps in the great hall."},
                        {"thornborn_towers", "Thornborn Towers", "minecraft:mossy_stone_bricks", "Twin towers grown over with thorn. They let the briars climb: it keeps everything else out."},
                        {"bandit_towers", "Watchtowers", "minecraft:spruce_planks", "They keep watch, but not for each other. For anyone who isn't one of them."},
                        {"bandit_village", "A Restless Village", "minecraft:campfire", "Cookfires, shared beds, a common store. It looks like a village because it is one."},
                        {"illager_fort", "The Fort", "minecraft:dark_oak_log", "Palisades and gates. Whatever they're afraid of, it isn't you."},
                        {"illager_campsite", "Campsite", "minecraft:white_wool", "Tents round a fire. A hunting party, gone out and not yet back."},
                        {"illager_windmill", "Windmill", "minecraft:wheat", "They grind grain. They don't eat bread. They do it anyway, as if they remember why."},
                }),
                new Region("under", "Under the Ground", "minecraft:deepslate", "Mines and forges",
                        "Every hold that digs. Forty years of tunnels, and every one of them dug by hand.",
                        "tier1", new String[]{"tier2", "hold"}, new String[][]{
                        {"foundry", "The Foundry", "minecraft:blast_furnace", "Forges still warm. They make tools, badly, the way a child copies handwriting."},
                        {"mining_complex", "Mining Complex", "minecraft:rail", "Rails and carts. Forty years of digging, and no idea what for."},
                        {"mining_system", "Deep Mines", "minecraft:iron_pickaxe", "Down where it's cool and dark. The deepest ones never come up at all."},
                        {"scorched_mines", "Scorched Mines", "minecraft:magma_block", "Burnt out, and they went back in. Something down there matters to them."},
                        {"mechanical_nest", "Mechanical Nest", "minecraft:piston", "Pre-war machines, rebuilt into a nest. They kept the parts that move."},
                }),
                new Region("old", "Old Places", "minecraft:chiseled_stone_bricks", "Built before, kept after",
                        "Every hold that was something else before the seventh day. They moved in, and kept what they found.",
                        "tier1", new String[]{"tier3"}, new String[][]{
                        {"monastery", "Monastery", "minecraft:bell", "Bells they still ring at dawn. Nobody taught them to."},
                        {"plague_asylum", "The Asylum", "minecraft:iron_bars", "Iron bars on the inside of the doors. This was built before. They moved in after."},
                        {"abandoned_temple", "Abandoned Temple", "minecraft:chiseled_sandstone", "Sand in the halls, and offerings on the altar. Fresh ones."},
                        {"infested_temple", "Infested Temple", "minecraft:cobweb", "Webs over everything. They leave the spiders be. Live and let live, for anything not human."},
                        {"coliseum", "Coliseum", "minecraft:smooth_quartz", "Stands for thousands. The sand in the middle has been raked smooth."},
                        {"bathhouse", "Bathhouse", "minecraft:water_bucket", "Warm water and quiet. Whatever else they lost, they kept this."},
                        {"kisegi_sanctuary", "Sanctuary", "minecraft:cherry_log", "Blossom and stillness. They come here to stand together and say nothing."},
                        {"jungle_tree_house", "Treehouse", "minecraft:jungle_log", "High in the canopy, rope bridges between. Children's work, or something like it."},
                }),
                new Region("coast", "The Coast", "minecraft:prismarine", "Shore and open sea",
                        "Every hold by the water. Bring a boat; some of them never touch land.",
                        "tier1", new String[]{"tier3"}, new String[][]{
                        {"lighthouse", "Lighthouse", "minecraft:lantern", "A lighthouse with no light. They don't need to see the sea to know it's there."},
                        {"fishing_hut", "Fishing Hut", "minecraft:fishing_rod", "Nets mended with care. They fish, and leave the catch for each other."},
                        {"illager_corsair", "Corsair", "minecraft:oak_boat", "A ship that never sails. They live aboard anyway, rocking with the tide."},
                        {"illager_galley", "Galley", "minecraft:dark_oak_boat", "Oars stacked neatly, as if someone might want them tomorrow."},
                        {"typhon", "Typhon", "minecraft:trident", "A monster of a ship, half sunk. The deep ones live in its hold."},
                }),
                new Region("sky", "The Sky", "minecraft:feather", "As high as they could reach",
                        "Every hold in the air. Nothing has left Earth in forty years, and they built as close to leaving as they could.",
                        "tier1", new String[]{"tier3", "tier2"}, new String[][]{
                        {"small_blimp", "Blimp", "minecraft:white_wool", "An airship, tethered. Nothing has left the ground in forty years. They tried."},
                        {"heavenly_rider", "Heavenly Rider", "minecraft:feather", "Up in the clouds. Closer to the sky they can't reach."},
                        {"heavenly_challenger", "Heavenly Challenger", "minecraft:phantom_membrane", "Higher still. Whatever they're climbing toward, it's up."},
                        {"heavenly_conqueror", "Heavenly Conqueror", "minecraft:elytra", "The highest thing anyone has built since the war. Built by them."},
                }),
        };
        // Quest clarity pass: what the Atlas is and how it counts, on the page from the start (every hold below is
        // secret until entered, so without this the page opens nearly empty).
        c.quest("how", -2.5, 5).title("How the Atlas Works").icon("minecraft:writable_book").shape("hexagon").size(1.25)
                .subtitle("A log of every hold you enter")
                .todo("Read this page, then click the checkmark under Tasks. Nothing to collect: the Atlas fills in by itself as you explore.")
                .desc("A &6hold&r is any When Dungeons Arise structure: towers, forts, keeps, mines, temples, ships, airships.",
                        "",
                        "Walk inside one and its entry appears on this page, ticked off, with a reward to claim. Each row is a region; finish a row, or enter 5, 15 or all 29 kinds, for bigger rewards.",
                        "",
                        "&7Entries stay hidden until you find them. The row milestones on the right list every hold by name.")
                .check()
                .xp(20);
        for (int r = 0; r < regions.length; r++) {
            Region g = regions[r];
            double y = r * 2.5;
            for (int i = 0; i < g.holds.length; i++) {
                String[] h = g.holds[i];
                c.quest(h[0], i * 1.75, y).title(h[1]).icon(h[2]).optional().secret().after("ch4.hold")
                        .subtitle(g.title)
                        .todo("Walk inside a " + structureName(h[0]) + " (a When Dungeons Arise structure). It ticks off the moment you're in it.")
                        .desc(h[3])
                        .event("hold_" + h[0], "Walk inside a " + structureName(h[0]))
                        .loot(g.entryLoot).xp(50 + 25 * r);
            }
            // The region milestone: every hold in the row, counted task by task.
            var m = c.quest("region_" + g.key, 14.5, y).title(g.title).icon(g.icon).shape("gear").size(1.25).optional().after("ch4.hold").hideLines()
                    .subtitle(g.subtitle)
                    .todo("Walk inside all " + g.holds.length + " When Dungeons Arise structures listed below. Each one ticks off as you enter it.")
                    .desc(g.desc)
                    .more("&7Two holds of a kind make evidence Marian Colony will believe: sent with the truth, STEWARD can't answer it.");
            for (String[] h : g.holds) m.event("hold_" + h[0], "Walk inside a " + structureName(h[0]));
            for (String t : g.milestoneLoot) m.loot(t);
            m.xp(150 + 50 * g.holds.length);
        }
        c.quest("five", 17.5, 0).title("Cartographer").icon("minecraft:map").shape("gear").size(1.25).optional().after("ch4.hold").hideLines()
                .subtitle("Five kinds of hold")
                .todo("Walk inside 5 different kinds of When Dungeons Arise structure. Two of the same kind count once.")
                .desc("Five different holds. Every one built together, by people who can't remember being people.")
                .event("holds_5", "Enter 5 different kinds of hold")
                .xp(200);   // chapter 4's Five Kinds pays the hold roll for the same five
        c.quest("fifteen", 17.5, 4).title("Surveyor").icon("minecraft:compass").shape("gear").size(1.25).optional().after("five")
                .subtitle("Fifteen kinds")
                .todo("Walk inside 15 different kinds of When Dungeons Arise structure. Two of the same kind count once.")
                .desc("Fifteen. A whole civilisation, forty years old, that nobody on Mars knows exists.")
                .event("holds_15", "Enter 15 different kinds of hold")
                .loot("hold").loot("tier2").xp(500);
        c.quest("all", 17.5, 8).title("The Atlas").icon("minecraft:filled_map").shape("gear").size(1.75).optional().after("fifteen")
                .subtitle("Every kind")
                .todo("Walk inside all 29 kinds of When Dungeons Arise structure. The row milestones on the left show which ones you're missing.")
                .desc("Every kind of hold the Restless built. Whatever happens next, someone saw all of it.")
                .event("holds_all", "Enter every kind of hold (the Atlas keeps count)")
                .loot("hold").loot("tier3").give("minecraft:totem_of_undying", 1).xp(1000);
        for (var q : c.quests) q.teamReward();
        return c;
    }

    /** A hold's When Dungeons Arise name, from its structure key ("illager_windmill" is "Illager Windmill"). */
    static String structureName(String key) {
        StringBuilder s = new StringBuilder();
        for (String w : key.split("_")) s.append(s.length() == 0 ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        return s.toString();
    }
}

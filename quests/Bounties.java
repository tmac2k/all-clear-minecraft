/**
 * Bounties (game plan 11.3, World group): standing work for after the hunt night. Repeatable optional
 * quests (FTB can_repeat) for thinning the packs, killing their leaders and clearing holds, each paying a
 * modest roll on the bounty table (flares, masks, noisemakers, food), with a tier roll on top for the long
 * jobs. Every one starts over once its rewards are claimed, after an FTB repeat_cooldown (real seconds:
 * a game day for the short jobs, two for the long ones). Rewards are team rewards: a team is paid once per job,
 * not once per member.
 */
final class Bounties {
    private Bounties() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("bounties", BuildQuests.Group.WORLD, "minecraft:iron_sword", "Bounties",
                "Standing work: thin the packs, clear the holds");

        c.quest("board", -2.5, 0).title("Standing Work").icon("minecraft:oak_sign").shape("circle").optional()
                .subtitle("Repeatable")
                .desc("Every Restless I put down is one fewer at my door. Every hold I clear is a store I can open.",
                        "",
                        "These start after the first hunt night. Claim the reward and the job starts over after a day or two. Fighting is loud, so pick my nights.")
                .check()
                .xp(10);

        c.quest("thin", 0, 0).title("Thin the Pack").icon("allclear:restless_spawn_egg").optional().hidden().repeatable().teamReward().after("ch1.hunt")
                .subtitle("Ten Restless")
                .desc("Ten of them, any night, anywhere. Fight with a wall at my back and a flare in the other hand.")
                .kill("allclear:restless", 10, "Kill 10 Restless")
                .loot("bounty").xp(60).cooldown(1200);

        c.quest("leaderless", 2, 0).title("Leaderless").icon("allclear:packleader_spawn_egg").optional().hidden().repeatable().teamReward().after("ch1.hunt")
                .subtitle("A Packleader or an Elder")
                .desc("Take the big one and the rest scatter. They lead the packs on hunt nights, and keep the holds by day.")
                .kill("allclear:packleader", 1, "Kill a Packleader or an Elder")
                .loot("bounty").xp(100).cooldown(1200);

        c.quest("quiet", 0, 2).title("Quiet Ears").icon("allclear:listener_spawn_egg").optional().hidden().repeatable().teamReward().after("ch3.goes_on")
                .subtitle("Three Listeners")
                .desc("Each one I put down is a night I can work a little louder. Sneak up on them; they never sleep.")
                .kill("allclear:listener", 3, "Kill 3 Listeners")
                .loot("bounty").xp(100).cooldown(1200);

        c.quest("hold", 2, 2).title("Clear a Hold").icon("minecraft:cobblestone_wall").optional().hidden().repeatable().teamReward().after("ch4.hold")
                .subtitle("Its Elder and its sleepers")
                .desc("Go in by day while they doze. Take the Elder, then the rest, one at a time, before the noise wakes the next.")
                .kill("allclear:packleader", 1, "Kill an Elder").kill("allclear:restless", 12, "Kill 12 Restless")
                .loot("tier2").loot("hold").xp(150).cooldown(2400);

        c.quest("night", 4, 1).title("Night Shift").icon("minecraft:clock").optional().hidden().repeatable().teamReward().after("ch4.hold")
                .subtitle("Twenty-five Restless")
                .desc("A long night's work. They get stronger as the story goes on; so does what they guard.")
                .kill("allclear:restless", 25, "Kill 25 Restless")
                .loot("tier1").loot("bounty").xp(200).cooldown(2400);
        return c;
    }
}

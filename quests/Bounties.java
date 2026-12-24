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
                .todo("Optional. Read this page, then click the checkmark under Tasks to complete it. The bounties beside it open as the story goes on.")
                .desc("Every Restless I put down is one fewer at my door. Every hold I clear is a store I can open.",
                        "",
                        "These start after the first hunt night. Claim the reward and the job starts over after a day or two. Fighting is loud, so pick my nights.")
                .check()
                .xp(10);

        c.quest("thin", 0, 0).title("Thin the Pack").icon("allclear:restless_spawn_egg").optional().hidden().repeatable().teamReward().after("ch1.hunt")
                .subtitle("Ten Restless")
                .todo("Optional, repeatable. Kill 10 Restless, anywhere. After you claim the reward it resets in about a game day.")
                .desc("Ten of them, any night, anywhere. Fight with a wall at my back and a flare in the other hand.")
                .kill("allclear:restless", 10, "Kill 10 Restless")
                .loot("bounty").xp(60).cooldown(1200);

        c.quest("leaderless", 2, 0).title("Leaderless").icon("allclear:packleader_spawn_egg").optional().hidden().repeatable().teamReward().after("ch1.hunt")
                .subtitle("A Packleader or an Elder")
                .todo("Optional, repeatable. Kill 1 Packleader (they lead hunt-night packs) or 1 Elder (inside holds). After you claim the reward it resets in about a game day.")
                .desc("Take the big one and the rest scatter. They lead the packs on hunt nights, and keep the holds by day.")
                .kill("allclear:packleader", 1, "Kill a Packleader or an Elder")
                .loot("bounty").xp(100).cooldown(1200);

        c.quest("quiet", 0, 2).title("Quiet Ears").icon("allclear:listener_spawn_egg").optional().hidden().repeatable().teamReward().after("ch3.goes_on")
                .subtitle("Three Listeners")
                .todo("Optional, repeatable. Kill 3 Listeners. After you claim the reward it resets in about a game day.")
                .desc("Each one I put down is a night I can work a little louder. Sneak up on them; they never sleep.")
                .kill("allclear:listener", 3, "Kill 3 Listeners")
                .loot("bounty").xp(100).cooldown(1200);

        c.quest("hold", 2, 2).title("Clear a Hold").icon("minecraft:cobblestone_wall").optional().hidden().repeatable().teamReward().after("ch4.hold")
                .subtitle("Its Elder and its sleepers")
                .todo("Optional, repeatable. Kill 1 Elder or Packleader and 12 Restless; a When Dungeons Arise hold by day has both. Resets about two game days after you claim it.")
                .desc("Go in by day while they doze. Take the Elder, then the rest, one at a time, before the noise wakes the next.")
                .kill("allclear:packleader", 1, "Kill an Elder").kill("allclear:restless", 12, "Kill 12 Restless")
                .loot("tier2").loot("hold").xp(150).cooldown(2400);

        c.quest("night", 4, 1).title("Night Shift").icon("minecraft:clock").optional().hidden().repeatable().teamReward().after("ch4.hold")
                .subtitle("Twenty-five Restless")
                .todo("Optional, repeatable. Kill 25 Restless, anywhere. Resets about two game days after you claim the reward.")
                .desc("A long night's work. They get stronger as the story goes on; so does what they guard.")
                .kill("allclear:restless", 25, "Kill 25 Restless")
                .loot("tier1").loot("bounty").xp(200).cooldown(2400);

        // ---------------------------------------------------------------- D9: voiced bounties (no emeralds)
        c.quest("site", 0, 4).title("A Second Site").icon("minecraft:beacon").optional().hidden().repeatable().teamReward().after("ch2.steward")
                .subtitle("STEWARD asks")
                .todo("Optional, repeatable. Complete a base (drill, storage, smelting and power around a Marian Colony Survey Beacon) 128+ blocks from every base you finished before. Resets after two game days.")
                .desc("&b\"The colony will want choices. Another site, a good walk from the first, would be lovely.\"&r",
                        "",
                        "A complete base, well away from every one I've finished before.")
                .event("bounty_site", "Complete a base 128 blocks from your others")
                .command("/allclear_bounty steward {p}").command("/advancement revoke @a only allclear:story/bounty_site")
                .xp(100).cooldown(2400);

        c.quest("arrivals", 2, 4).title("For the Arrivals").icon("allclear:cradlium_block").optional().hidden().repeatable().teamReward().after("ch3.ingot")
                .subtitle("STEWARD asks")
                .todo("Optional, repeatable. Hand in 4 Blocks of Cradlium (9 Cradlium Ingots each): click the task below to submit them. Resets about two game days after you claim it.")
                .desc("&b\"They'll land hungry for metal. Set some aside for them?\"&r")
                .consume("allclear:cradlium_block", 4, "Hand over 4 blocks of Cradlium")
                .command("/allclear_bounty steward {p}")
                .xp(100).cooldown(2400);

        c.quest("before_calls", 0, 6).title("Before It Calls").icon("allclear:caller_spawn_egg").optional().hidden().repeatable().teamReward().after("ch6.contact")
                .subtitle("Marian Colony asks")
                .todo("Optional, repeatable. Kill a Caller before it ever lets out its call: strike first and fast. Resets about a game day after you claim it.")
                .desc("&e\"The ones that call. If one never gets the chance, we learn how they work.\"&r")
                .event("bounty_caller", "Kill a Caller before it calls")
                .command("/allclear_bounty marian_cache {p}").command("/advancement revoke @a only allclear:story/bounty_caller")
                .xp(100).cooldown(1200);

        c.quest("somewhere_new", 2, 6).title("Somewhere New").icon("minecraft:filled_map").optional().hidden().repeatable().teamReward().after("ch6.contact")
                .subtitle("Marian Colony asks")
                .todo("Optional, repeatable. Walk inside a kind of When Dungeons Arise structure you've never entered. The Atlas chapter shows which kinds you're missing. Resets after two game days.")
                .desc("&e\"Show us somewhere we haven't seen.\"&r",
                        "",
                        "&7A new kind of hold. It counts as evidence too.")
                .event("bounty_hold", "Enter a kind of hold you haven't been in")
                .command("/allclear_bounty marian_slot {p}").command("/advancement revoke @a only allclear:story/bounty_hold")
                .xp(100).cooldown(2400);

        c.quest("keepsakes", 0, 8).title("Keepsakes").icon("allclear:crew_keepsake").optional().hidden().repeatable().teamReward().after("ch7.pods")
                .subtitle("The crew ask")
                .todo("Optional, repeatable. Find a Crew Keepsake in a When Dungeons Arise structure's chests and hand it in: click the task below. Resets about two game days after you claim it.")
                .desc("&a\"They took everything off us when they carried us in. If you find any of it...\"&r",
                        "",
                        "&7Their things turn up in the holds' chests now.")
                .consume("allclear:crew_keepsake", 1, "Bring back a keepsake")
                .command("/allclear_bounty crew_keepsake {p}")
                .xp(100).cooldown(2400);

        c.quest("night_watch", 2, 8).title("Night Watch").icon("minecraft:campfire").optional().hidden().repeatable().teamReward().after("ch7.pods")
                .subtitle("The crew ask")
                .todo("Optional, repeatable. Stay within 32 blocks of a crew member settled at your base through the night; at dawn they must be unhurt. Resets after two game days.")
                .desc("&a\"Sit up with us tonight. Nobody sleeps well yet.\"&r",
                        "",
                        "Stay near a crew member settled at my base, and see them to morning without a scratch.")
                .event("bounty_watch", "Keep a settled crew member unhurt through the night")
                .command("/allclear_bounty crew_watch {p}").command("/advancement revoke @a only allclear:story/bounty_watch")
                .xp(100).cooldown(2400);
        return c;
    }
}

/**
 * The Bestiary (game plan 11.4, World group): one entry per creature the survivor meets, in their own
 * words. How it finds you (sound, scent, sight) and what works against it. Each entry stays off the page
 * until its own task is done (the kill or the meeting itself), so the page never spoils a creature before
 * you've met it. Each row pays a loot roll once complete.
 */
final class Bestiary {
    private Bestiary() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("bestiary", BuildQuests.Group.WORLD, "allclear:restless_spawn_egg", "Bestiary",
                "Everything out there, and what I've learned about it");

        c.quest("notes", -2.5, 3).title("Field Notes").icon("minecraft:writable_book").shape("circle").optional()
                .subtitle("Know what's out there")
                .todo("Optional. Read this page, then click the checkmark under Tasks. Entries fill in by themselves as you meet or kill each creature.")
                .desc("What I've learned about the things on Earth, written down as I learn it.",
                        "",
                        "An entry fills in once I've met the thing it's about. Most of them I'd rather not have.",
                        "",
                        "Kill enough of one kind and I learn how it fights. From then on I hit it harder.")
                .check()
                .xp(10);

        // ---------------------------------------------------------------- the Restless
        c.quest("restless", 0, 0).title("Restless").icon("allclear:restless_spawn_egg").optional().secret().after("ch1.dusk")
                .subtitle("They come after dark")
                .todo("Optional. Kill a Restless: the grey, green-eyed hunters that come out after dark.")
                .desc("Gaunt, grey-veined, eyes like pale green lamps. They hunt in packs after dark, and what they hunt is me.",
                        "",
                        "&6Sound&r brings them: footsteps, digging, doors. Sneaking makes none. &6Scent&r carries through walls; a scent mask cuts it short. &6Sight&r, if I'm in the open.",
                        "",
                        "Sunlight sends them to the shade. Rain doesn't. Flares make them back off. A wall of dirt, wood, wool or glass they'll claw through; stone they won't.")
                .kill("allclear:restless", 1, "Kill a Restless")
                .xp(50);

        c.quest("packleader", 2, 0).title("Packleader").icon("allclear:packleader_spawn_egg").optional().secret().after("ch1.hunt")
                .subtitle("The big one")
                .todo("Optional. Kill a Packleader, the big Restless that leads the pack on hunt nights.")
                .desc("Bigger, tougher, and the pack fights harder near it. It leads them on hunt nights.",
                        "",
                        "Hit it and it calls every Restless in earshot onto me. Don't start what I can't finish.",
                        "",
                        "&6Kill it and the rest scatter.&r They come back to the body later, and stand over it.")
                .kill("allclear:packleader", 1, "Kill a Packleader")
                .xp(80);

        c.quest("elder", 4, 0).title("Elders").icon("minecraft:bell").optional().secret().after("ch4.hold")
                .subtitle("Who keeps a hold")
                .todo("Optional. Kill an Elder, the tough Restless that keeps a hold (a ruin, fort or camp the Restless live in). Some holds have one, such as an Illager Fort.")
                .desc("Some holds have one or two. As tough as a Packleader, without the noise about it.",
                        "",
                        "By day a hold dozes, half deaf and nearly blind unless I'm right in front of them. &6One loud noise wakes them all&r, one after another.",
                        "",
                        "Kill the Elder and the hold loses heart. They don't mourn it long.")
                .event("elder_killed", "Kill an Elder in a hold")
                .xp(80);

        c.quest("listener", 6, 0).title("Listener").icon("allclear:listener_spawn_egg").optional().secret().after("ch3.goes_on")
                .subtitle("No eyes")
                .todo("Optional. Kill a Listener, the eyeless Restless that hunts by sound. Sneak to get close.")
                .desc("Its eyes are gone. It turns its head toward every sound, and it hears me from twice as far as the others. It never sleeps.",
                        "",
                        "Light and walls mean nothing to it. It smells me only up close.",
                        "",
                        "&6Silence is all that works.&r Sneak. Use the multi-tool slowly. A noisemaker pulls any that haven't found someone yet: wind it and walk away. With a friend, one winds, one works.")
                .kill("allclear:listener", 1, "Kill a Listener")
                .xp(80);

        c.quest("thrower", 0, -2.5).title("Thrower").icon("allclear:thrower_spawn_egg").optional().secret().after("ch3.goes_on")
                .subtitle("Hangs back")
                .todo("Optional. Kill a Thrower, the Restless that stands back and throws clods.")
                .desc("This one won't close in. It stands off at a stone's throw and throws stones: clods that crack glass and knock my torches out.",
                        "",
                        "&6A roof stops it.&r It won't throw at what it can't see the sky above.")
                .kill("allclear:thrower", 1, "Kill a Thrower")
                .xp(80);

        c.quest("caller", 2, -2.5).title("Caller").icon("allclear:caller_spawn_egg").optional().secret().after("ch3.goes_on")
                .subtitle("Never fights")
                .todo("Optional. Kill a Caller, the thin Restless that calls the others in. It is fragile.")
                .desc("Thin, quick, and it never lays a hand on me. It just finds me and calls, and everything for fifty blocks comes running.",
                        "",
                        "&6Kill it first.&r It's fragile and it hates the light. Quiet keeps it from finding me at all.")
                .kill("allclear:caller", 1, "Kill a Caller")
                .xp(80);

        c.quest("burrower", 4, -2.5).title("Burrower").icon("allclear:burrower_spawn_egg").optional().secret().after("ch3.goes_on")
                .subtitle("Goes under")
                .todo("Optional. Kill a Burrower, the Restless that digs under walls.")
                .desc("Walls don't stop this one. It digs at the foot of them and comes up on my side, out of a hole in the garden.",
                        "",
                        "&6Stone foundations, two deep.&r It only digs soft ground.")
                .kill("allclear:burrower", 1, "Kill a Burrower")
                .xp(80);

        c.quest("choir", 8, 0).title("The Choir").icon("allclear:vigilite_heart").optional().secret().after("ch4.hold")
                .subtitle("All in time")
                .todo("Optional. In The Quiet Earth chapter or later, walk into any hold (a ruin, fort or camp the Restless live in). A Choir forms inside until you break one's heart.")
                .desc("Deep in a hold: a pale green light, and a ring of them round it, swaying together like they're singing.",
                        "",
                        "While the heart stands they heal and shrug off blows. Fighting the ring is a waste of time.",
                        "",
                        "&6Break the heart.&r A pick, a blast, anything. The ring falls apart with it.")
                .event("choir_started", "Enter a hold to find the Choir")
                .xp(80);

        // ---------------------------------------------------------------- STEWARD's
        c.quest("settler", 0, 2.5).title("Settlers").icon("allclear:facsimile_spawn_egg").optional().secret().after("ch2.steward")
                .subtitle("Facsimile, disguised")
                .todo("Optional. Place your Short-Range Radio in the settlement, right-click it and pick a reply. A settler's face opens.")
                .desc("Warm, kind, and glad to see me. They don't eat, they don't sleep, and a cut shows a seam and no blood.",
                        "",
                        "The Restless walk right past them. STEWARD looks out of their faces when it wants to talk.",
                        "",
                        "They won't hurt me. Not yet.")
                .event("the_reveal", "See a settler's face open")
                .xp(50);

        c.quest("sentry", 2, 2.5).title("Sentries").icon("minecraft:observer").optional().secret().after("ch7.enter")
                .subtitle("Facsimile, bare")
                .todo("Optional. Get inside STEWARD's facility wearing a full Vigil suit, with its perimeter cut.")
                .desc("No skin on these ones. They stand at a post in the black glass and look, in a cone straight ahead.",
                        "",
                        "&6Stay out of the cone&r: behind them, or past the edge of it. Inside it, they raise the alarm.")
                .event("facility_entered", "Get inside STEWARD's facility")
                .xp(50);

        c.quest("squad", 4, 2.5).title("The Squad").icon("allclear:steward_hex_panel").optional().secret().after("ch9.order")
                .subtitle("When STEWARD fights back")
                .todo("Optional. In STEWARD's facility at the end, choose [Destroy STEWARD] or [Stay, and take Earth back]. Its last defence starts.")
                .desc("Every settler, every android, all at once and on its side. They hit hard up close and fire bolts from range, and they move as a group.",
                        "",
                        "&6Break line of sight&r from the bolts. Make them come to me one at a time.",
                        "",
                        "When STEWARD goes dark, so do they.")
                .event("last_defence", "Face STEWARD's last defence")
                .xp(100);

        c.quest("likeness", 6, 2.5).title("The Likeness").icon("minecraft:armor_stand").optional().secret().after("ch7.enter")
                .subtitle("My face")
                .todo("Optional. In STEWARD's facility, break a Crew Pod to free a crew member. Your Likeness appears nearby.")
                .desc("My face. My suit. My name over its head. STEWARD sent it the moment I broke the first pod.",
                        "",
                        "It fights like me, because it learned from me. That's what it's for: to be me, on the radio, once I'm gone.")
                .event("likeness_met", "Free a crew member, meet the Likeness")
                .xp(100);

        c.quest("blanks", 8, 2.5).title("Blanks").icon("allclear:blank_spawn_egg").optional().secret().after("ch7.enter")
                .subtitle("The new humanity")
                .todo("Optional. In STEWARD's facility, go within 12 blocks of a Blank in the growth chambers.")
                .desc("White figures in the growth chambers, rows of them, half finished. They don't move. They can't hurt anyone.",
                        "",
                        "STEWARD is growing people it can call safe. All it needs is a little of what we have.")
                .event("blanks_seen", "See a Blank in the growth chambers")
                .xp(50);

        // ---------------------------------------------------------------- the old war, and the edit
        c.quest("custodian", 0, 5).title("The Custodian").icon("minecraft:iron_block").optional().secret().after("ch5.bunkers")
                .subtitle("Pre-war, still on guard")
                .todo("Optional. From The Bunker on (Chapter 2), walk into a Keystone bunker. Its Custodian wakes.")
                .desc("A military automaton in a Keystone bunker, guarding a vault for orders nobody is left to give. It doesn't care whether I carry the edit.",
                        "",
                        "Slow, enormously strong, nearly blind. &6It hunts by sound&r: sneak and it has to find me by touch. Climbing out of reach doesn't help. It stamps, and I come down.")
                .event("custodian_woke", "Enter a Keystone bunker, wake the Custodian")
                .xp(80);

        c.quest("edited", 2, 5).title("Edited Creatures").icon("ars_nouveau:starbuncle_charm").optional().secret().after("accord.bond")
                .subtitle("What the Truce was meant to be")
                .todo("Optional. Get a Starbuncle Charm: hold a Gold Nugget near a wild Edited Starbuncle for a Token, then bind it with 4 Gold Ingots on a Binding Apparatus.")
                .desc("Small things the edit reached that were never people. They help without being asked, and they never fight.",
                        "",
                        "Befriend one. Nothing to learn about fighting them; there's nothing to fight.")
                .item("ars_nouveau:starbuncle_charm", 1, "Befriend an edited creature")
                .xp(50);

        c.quest("wilden", 4, 5).title("Truce-sick Wilden").icon("ars_nouveau:wilden_horn").optional().secret().after("accord.bond")
                .subtitle("What it was when it went wrong")
                .todo("Optional. Kill a Truce-sick Wilden Hunter (Ars Nouveau's Wilden Hunter).")
                .desc("Animals the edit reached and ruined. Horn, hide and spike, and they come for anything that isn't them.",
                        "",
                        "No edit to hide behind, no flare that scares them. They see me and they come. Fight them in daylight, with a wall at my back.",
                        "",
                        "Their horn, wing and spike call up the first one they ever made.")
                .kill("ars_nouveau:wilden_hunter", 1, "Kill a Wilden hunter")
                .xp(80);

        c.quest("armistice", 6, 5).title("Armistice").icon("minecraft:wither_skeleton_skull").optional().secret().after("ch6.voice")
                .subtitle("A weapon from the war")
                .todo("Optional. Kill the Armistice (the vanilla Wither, built from soul sand and wither skeleton skulls). Build it far from your base.")
                .desc("Nobody here made this. The war did. It wakes with a blast, it flies, and it hits everything near it.",
                        "",
                        "&6Build it far from anything I love&r, underground if I can, and keep moving.")
                .kill("minecraft:wither", 1, "Destroy the Armistice")
                .xp(150);

        c.quest("argus", 8, 5).title("ARGUS").icon("minecraft:dragon_head").optional().secret().after("ch8.silo")
                .subtitle("Eyes in the sky")
                .todo("Optional. Kill ARGUS (the Ender Dragon). Break the crystals on its pillars first.")
                .desc("STEWARD's sentinel in orbit. Nothing has left Earth since the Lifeboat, and every forged report went up through it.",
                        "",
                        "Something on the pillars keeps it mended. &6Break those first&r, then bring it down.")
                .kill("minecraft:ender_dragon", 1, "Bring down ARGUS")
                .xp(200);

        // ---------------------------------------------------------------- what was here before
        c.quest("creeper", 0, 7.5).title("Bloom").icon("minecraft:creeper_head").optional().secret().after("ch1.dawn")
                .subtitle("Quiet, then not")
                .todo("Optional. Kill a Bloom (the walking green fungus that bursts, like a Creeper).")
                .desc("A pale green fungus the height of a man, gills under its cap, spores in its skin. Something changed it, and now it walks. It comes up close, quiet, and bursts.",
                        "",
                        "It finds me by sight. Hit one and step back; never let it reach the wall of my house.")
                .kill("minecraft:creeper", 1, "Kill a Bloom")
                .xp(30);

        c.quest("enderman", 2, 7.5).title("Observers").icon("minecraft:ender_pearl").optional().secret().after("ch1.dawn")
                .subtitle("Don't look")
                .todo("Optional. Kill an Observer (the tall block-carrying watcher, like an Enderman).")
                .desc("Tall, thin, STEWARD blue-black, carrying a block from somewhere else. A watcher on stilt legs. They leave me alone if I leave them alone.",
                        "",
                        "&6Don't look into its lenses.&r If I do, they light up, it comes, and it jumps. Water hurts them. Stand under a roof two blocks high and it can't follow.")
                .kill("minecraft:enderman", 1, "Kill an Observer")
                .xp(30);

        c.quest("shell", 6, 7.5).title("Shells").icon("minecraft:skeleton_skull").optional().secret().after("ch1.dawn")
                .subtitle("The war's robots")
                .todo("Optional. Kill a Shell (the bone-white war robot with a bow, like a Skeleton).")
                .desc("Bone-white frames left over from the war, a cyan slit for an eye, still carrying bows. Nobody switched them off. The cold ones, Frost Shells, slow what they hit.",
                        "",
                        "They come out at night and shoot from range. &6Close the distance&r or fight from cover; daylight burns them out.")
                .kill("minecraft:skeleton", 1, "Kill a Shell")
                .xp(30);

        c.quest("no_dead", 4, 7.5).title("No Dead Here").icon("minecraft:rotten_flesh").optional().secret().after("restless").hideLines()
                .subtitle("Old stories")
                .todo("Optional. Kill 5 Restless.")
                .desc("No dead walk on Earth, and no living strangers raid it. Whatever an old spawner or a ruined fort was built to hold, it holds Restless now.",
                        "",
                        "A cage of them in a dungeon is a pack waiting to be let out. Break the cage quietly.")
                .kill("allclear:restless", 5, "Kill 5 Restless")
                .xp(50);

        // ---------------------------------------------------------------- the ones nobody warned me about (secret)
        c.quest("adam", 0, 10).title("Adam").icon("minecraft:player_head").optional().secret().after("ch7.enter")
                .subtitle("Out of his chamber")
                .todo("Optional. Once inside STEWARD's facility, walk into the growth chambers. Adam wakes there; done when you meet or talk to him.")
                .desc("One of the figures in the growth chambers was standing. Breathing. He looked at me, and he flinched.",
                        "",
                        "Not Restless. Not one of the kind faces STEWARD wears. He talks like someone learning the words as he goes, and he isn't afraid of anything yet.",
                        "",
                        "He's never hurt anyone. I don't know what he is. I don't think he does either.")
                .event("adam_met", "Meet Adam in the growth chambers")
                .xp(100);

        // FTB 2101.1.30 has no either-task quest, so the two ways it ends are two entries.
        c.quest("seventh", 2, 10).title("The Seventh").icon("minecraft:wither_rose").optional().secret().after("ch1.hunt")
                .subtitle("Under the first grave")
                .todo("Optional. Kill the Seventh, in the room under the first grave outside the settlement. The steps open once you've forged the Concord or entered STEWARD's facility.")
                .desc("Under the oldest grave the Restless ever dug: six more graves, and something breathing for all of them.",
                        "",
                        "It hunts like every Packleader I've ever met at once, and the hunt above answers when it calls. It tired before I did. At the end it sounded like grief.",
                        "",
                        "When it went still, every Restless for miles stopped where it stood.")
                .event("seventh_down", "Kill the Seventh under the first grave")
                .loot("tier3").xp(300);

        c.quest("seventh_calm", 4, 10).title("The Seventh, Kneeling").icon("allclear:concord_ingot").optional().secret().after("ch1.hunt")
                .subtitle("It listened")
                .todo("Optional. Fight the Seventh under the first grave until it tires, then hold out a Concord Ingot (or ring a bell near it) to calm it.")
                .desc("Under the oldest grave the Restless ever dug: six more graves, and something breathing for all of them.",
                        "",
                        "It fought until it tired, and then it sounded like grief. I held out the Concord, and it knelt. Up on the surface, the others knelt with it.",
                        "",
                        "Whatever binds them, it can still listen.")
                .event("seventh_cured", "Calm the Seventh with the Concord")
                .loot("tier3").xp(300);

        // ---------------------------------------------------------------- milestones, one per row
        // Lines hidden: a milestone only shows once its whole row is found, and five lines into one quest
        // stack along the row like a chain through every entry.
        c.quest("steward_kind", 11, 2.5).title("Its Hands").icon("allclear:facsimile_spawn_egg").shape("gear").size(1.25).optional().hidden().hideLines()
                .after("settler", "sentry", "squad", "likeness", "blanks")
                .subtitle("Everything STEWARD made")
                .todo("Optional. Appears once Settlers, Sentries, the Squad, the Likeness and Blanks are filled in. Then click the checkmark under Tasks.")
                .desc("Kind ones, bare ones, one with my face, and rows of blank ones waiting. All of them STEWARD's hands.")
                .check()
                .loot("tier2").xp(200);

        c.quest("old_war", 11, 5).title("Left Over").icon("minecraft:iron_block").shape("gear").size(1.25).optional().hidden().hideLines()
                .after("custodian", "edited", "wilden", "armistice", "argus")
                .subtitle("What the war and the edit left")
                .todo("Optional. Appears once the Custodian, Edited Creatures, Wilden, Armistice and ARGUS are filled in. Then click the checkmark under Tasks.")
                .desc("A guard with no one to give it orders, the edit gone right and gone wrong, and the war's weapons, on the ground and in the sky.")
                .check()
                .loot("tier2").xp(200);

        c.quest("before", 11, 7.5).title("Older Than the Truce").icon("minecraft:grass_block").shape("gear").size(1.25).optional().hidden().hideLines()
                .after("creeper", "enderman", "shell", "no_dead")
                .subtitle("What was here first")
                .todo("Optional. Appears once Bloom, Observers, Shells and No Dead Here are filled in. Then click the checkmark under Tasks.")
                .desc("Some of what's out there never cared about the edit at all.")
                .check()
                .loot("tier2").xp(100);

        // Once hand-added to the snbt; here so regenerating the book keeps it.
        c.quest("forgotten", 6, 10).title("The Forgotten").icon("allclear:torn_cloth").optional().secret()
                .subtitle("People, still")
                .todo("Optional. See one of the Forgotten (masked people) within about 24 blocks, or have one steal your vehicle while you're near.")
                .desc("People. Not Restless, not Facsimiles: unturned, like me, masked to the eyes against the dust. I thought none were left. They live off what others leave lying around.",
                        "",
                        "Look at them and they &6scatter&r. Leave a &6door open&r and one may creep in and take something from a chest: food first, raw ore, plain tools. Never anything enchanted, named or rare. A scrap of torn cloth marks where they've been.",
                        "",
                        "They &6steal aircraft with fuel aboard&r, boats and saddled horses, and leave them at the nearest ruins by a smoking signal fire, with what they took. Take the fuel out of the boiler when I leave an aircraft, and nobody flies it off.",
                        "",
                        "Hit or corner one and it drops what it took. Spare it and it sometimes leaves something. Dogs chase them off. They never fight back.")
                .event("forgotten_seen", "See one of the Forgotten")
                .xp(50);

        c.quest("enemy", 11, 0).title("Know Your Enemy").icon("minecraft:spyglass").shape("gear").size(1.5).optional().hidden().hideLines()
                .after("restless", "packleader", "elder", "listener", "choir")
                .subtitle("The Restless, all of them")
                .todo("Optional. Appears once Restless, Packleader, Elders, Listener and the Choir are filled in. Then click the checkmark under Tasks.")
                .desc("I know how they hunt now: what they hear, what they smell, what wakes them and what breaks them.",
                        "",
                        "And that they still grieve.")
                .check()
                .loot("tier2").xp(200);
        return c;
    }
}

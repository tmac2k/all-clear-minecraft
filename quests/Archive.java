/**
 * The Archive (game plan 11.5, World group): every document and lore beat already in the game, kept in
 * one place to re-read. Each entry stays off the page until its own story event fires (FTB invisible until
 * its task is done, so the page never spoils a document before it's found: the settlement shelf and the
 * torn pages one by one, allclear:story/doc_*, from story/Archive.java), and pays a little XP. Every
 * section pays a loot roll once complete.
 */
final class Archive {
    private Archive() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("archive", BuildQuests.Group.WORLD, "minecraft:written_book", "Archive",
                "Everything I've found, to read again");

        c.quest("intro", -2.5, 0).title("The Archive").icon("minecraft:bookshelf").shape("circle").optional()
                .subtitle("Keep everything")
                .todo("Optional. Read this page, then click the checkmark under Tasks. Entries below fill in by themselves as you find each document.")
                .desc("Every log, page and letter I find goes in here, so I can read it again when I need to.",
                        "",
                        "An entry appears once I've found the thing itself.")
                .check()
                .xp(10);

        // ---------------------------------------------------------------- the crash
        c.quest("recall", 0, 0).title("The Recall").icon("allclear:short_range_radio").optional().after("ch0.wake").secret()
                .subtitle("Why we came")
                .todo("Optional. Nothing to do: this unlocks the moment you wake up in the Pilgrim at the start of the game.")
                .desc("Forty years after three thousand people left for Mars, STEWARD sent a message with valid codes: &oEarth is safe. Come home.&r",
                        "",
                        "Marian Colony didn't risk everyone on one message. It sent six of us first, on the Pilgrim.")
                .event("wake", "Wake up in the Pilgrim")
                .xp(10);

        c.quest("log", 2, 0).title("Pilgrim Flight Log").icon("allclear:flight_console").optional().after("ch1.log").secret()
                .subtitle("The captain, night one")
                .todo("Optional. Inside the crashed Pilgrim, right-click the glowing Flight Console to take the captain's log.")
                .desc("\"Down hard, but down. Hull breached on the port side. All six alive.\" \"The beacon was right where the recall said. Nobody here to meet us.\"",
                        "",
                        "\"They came after dark, and they came for the noise.\" Then, at 22:10: white lights, coming the other way through the trees. People?",
                        "",
                        "\"If you're crew: keep quiet. Keep a wall between you and them.\"")
                .event("read_log", "Take the captain's log")
                .xp(25);

        c.quest("page_1", 4, -1).title("Torn Page (1)").icon("minecraft:paper").optional().after("ch1.trail").secret()
                .subtitle("Carried")
                .todo("Optional. Follow the orange flags from the Pilgrim. Take Torn notebook page (1) from the chest beside the second flag and keep it in your inventory.")
                .desc("\"Can't feel my legs. Somebody's carrying me. Not the things from the trees. People. Warm hands.\"",
                        "",
                        "They left the sixth of us in the seat, to tell Marian Colony. \"Follow the orange.\"")
                .event("doc_page_1", "Find the first torn page")
                .xp(25);

        c.quest("page_2", 5, 0).title("Torn Page (2)").icon("minecraft:paper").optional().after("ch1.trail").secret()
                .subtitle("By a stream")
                .todo("Optional. Follow the orange flags from the Pilgrim. Take Torn notebook page (2) from the chest by a flag about halfway along the trail.")
                .desc("Nobody in their group sat down. Nobody drank. The one carrying them hadn't changed arms in two hours.",
                        "",
                        "\"Not breathing hard. Not breathing at all, maybe.\"")
                .event("doc_page_2", "Find the second torn page")
                .xp(25);

        c.quest("page_3", 4, 1).title("Torn Page (3)").icon("minecraft:paper").optional().after("ch1.trail").secret()
                .subtitle("White walls")
                .todo("Optional. Follow the orange flags from the Pilgrim. Take Torn notebook page (3) from the chest by the last flag before the road.")
                .desc("\"White walls ahead. They're singing to us. They say there's supper waiting, and beds.\"",
                        "",
                        "\"If I don't come back for it-\"")
                .event("doc_page_3", "Find the third torn page")
                .xp(25);

        // Shelf milestones hide their lines (as in the Bestiary): they only show once the row is found, and the
        // lines would stack along the row like a chain.
        c.quest("crash_shelf", 11, 0).title("Night One, Written Down").icon("allclear:hull_hatch").shape("gear").size(1.25).optional().hidden().hideLines()
                .after("recall", "log", "page_1", "page_2", "page_3")
                .subtitle("Everything the Pilgrim left me")
                .todo("Optional. Appears once you have the Recall, the Flight Log and all 3 Torn Pages. Then click the checkmark under Tasks.")
                .desc("The recall, the captain's log, three pages carried away down a trail of orange flags. Six of us came. One was left in the seat to tell it.")
                .check()
                .loot("tier2").xp(100);

        // ---------------------------------------------------------------- the settlement's shelf
        c.quest("gift", 0, 3).title("The Gift of the Truce").icon("minecraft:lectern").optional().after("ch2.gift").secret()
                .subtitle("The Hall's account")
                .todo("Optional. In the settlement's Hall, take The Gift of the Truce off its lectern into your inventory. Reading it on the lectern doesn't count.")
                .desc("The war, STEWARD, and a gentle change in the mist and the water. Six days of calm. On the seventh, many didn't wake, and many more woke changed.",
                        "",
                        "\"They will not hurt us. They know their own. We were the lucky ones.\"")
                .event("truce_book", "Take The Gift of the Truce from a lectern in the Hall")
                .xp(25);

        c.quest("remembrance", 2, 3).title("Book of Remembrance").icon("minecraft:book").optional().after("ch2.gate").secret()
                .subtitle("The Hall, middle lectern")
                .todo("Optional. In the settlement's Hall, open the Book of Remembrance on the middle lectern (or take it).")
                .desc("The names of those who didn't wake, and those who went out into the dark. More than the book can hold.",
                        "",
                        "Some of those names I've heard at the gate, from people smiling at me.")
                .event("doc_remembrance", "Find the Book of Remembrance")
                .xp(25);

        c.quest("notice", 4, 3).title("Public Notice").icon("minecraft:paper").optional().after("ch2.gate").secret()
                .subtitle("Project Truce, the night of release")
                .todo("Optional. In the settlement's Hall, open Public Notice: Project Truce on its lectern (or take it).")
                .desc("\"It is safe. There is nothing you need to do.\"",
                        "",
                        "\"Please drink freely. Please stay home on the seventh day.\"")
                .event("doc_notice", "Find the Public Notice")
                .xp(25);

        c.quest("seven_days", 6, 3).title("Remembering the Seven Days").icon("minecraft:writable_book").optional().after("ch2.gate").secret()
                .subtitle("A resident's diary")
                .todo("Optional. Open Remembering the Seven Days on a lectern inside a settlement house (or take it). Each house has one book; check them all.")
                .desc("Soup from the neighbour who reported them. The front lines stopping on their own. \"I'm not afraid of anything anymore.\"",
                        "",
                        "The last page says Day 7, and nothing else.")
                .event("doc_seven_days", "Find Remembering the Seven Days")
                .xp(25);

        c.quest("questions", 8, 3).title("Questions and Answers").icon("minecraft:writable_book").optional().after("ch2.gate").secret()
                .subtitle("From STEWARD")
                .todo("Optional. Open Truce: Questions and Answers on a lectern inside a settlement house (or take it). Each house has one book; check them all.")
                .desc("\"Q. Is it permanent? A. Yes. It will be passed on to your children, so that they never know war.\"",
                        "",
                        "\"Your government asked STEWARD to keep you safe. This is how.\"")
                .event("doc_questions", "Find Truce: Questions and Answers")
                .xp(25);

        c.quest("letter", 0, 4.5).title("A Letter to Ana").icon("minecraft:paper").optional().after("ch2.gate").secret()
                .subtitle("Never sent")
                .todo("Optional. Find A Letter to Ana on a lectern inside a settlement house. Open it there, or take it: you'll want it later at Lifeboat Field.")
                .desc("A brother writing to a sister he hoped made the last flight to Mars. \"It's the world we always said we wanted.\"",
                        "",
                        "\"Tomorrow is the day of rest. I'll write more after.\"")
                .event("doc_letter", "Find A Letter to Ana")
                .xp(25);

        c.quest("share", 2, 4.5).title("Why We Share").icon("minecraft:book").optional().after("ch2.gate").secret()
                .subtitle("A book for little ones")
                .todo("Optional. Open Why We Share on a lectern inside a settlement house (or take it). Each house has one book; check them all.")
                .desc("A primer, in a town with no children.",
                        "",
                        "\"Everyone who is like us is our family.\"")
                .event("doc_why_share", "Find Why We Share")
                .xp(25);

        c.quest("rhyme", 4, 4.5).title("Seventh Dayze").icon("minecraft:book").optional().after("ch2.gate").secret()
                .subtitle("A skipping rhyme")
                .todo("Optional. Open Seventh Dayze on a lectern inside a settlement house (or take it). Each house has one book; check them all.")
                .desc("One day calm and two days kind, all the way up to seven.",
                        "",
                        "\"Seven days we close our eyes, wake up never asking why.\"")
                .event("doc_rhyme", "Find Seventh Dayze")
                .xp(25);

        c.quest("household", 6, 4.5).title("Household Notes").icon("minecraft:writable_book").optional().after("ch2.gate").secret()
                .subtitle("One house, one slip")
                .todo("Optional. Find Household Notes on a lectern in one settlement house and take it into your inventory. Reading it on the lectern doesn't count.")
                .desc("Instructions for being a household. Beds made, bowls set, lights on at dusk.",
                        "",
                        "\"Do not ask where they came from. Do not ask about the others. If a newcomer asks about the seventh day, say: we rested.\"")
                .event("household_notes", "Find the Household Notes")
                .xp(25);

        c.quest("patch", 8, 4.5).title("A Pilgrim Patch").icon("allclear:crew_patch_1").optional().after("ch2.gate").secret()
                .subtitle("On the Hall's shelf")
                .todo("Optional. In the settlement's Hall, hit the framed Crew Patch on the shelf right of the dais. It drops straight into your inventory.")
                .desc("A MARIAN COLONY shoulder patch, kept like a souvenir. One of my crew was here.")
                .event("patch_found", "Take the framed crew patch in the Hall")
                .xp(25);

c.quest("first_settlers", 8, 1.5).title("The First Settlers").icon("minecraft:light_blue_wool").optional().after("ch4.quiet").secret()
        .subtitle("The ones before the machines")
        .todo("Optional. Meet the people living in one of the few villages with smoke in its chimneys, from chapter 4 on.")
        .desc("They're alive. STEWARD grew them out of the Restless before my crew came, so there would be settlers to welcome us.",
                "",
                "They never quite came right: one face, over and over, and words they'd been told to say. So it left them where they were and built the machines I met at the settlement.",
                "",
                "Nobody ever told them they could stop.")
        .event("first_settlers_seen", "Meet two First Settlers up close")
        .xp(25);

c.quest("instructions", 9.5, 1.5).title("Instructions for Settlers").icon("minecraft:written_book").optional().after("ch4.quiet").secret()
        .subtitle("Wear the apron")
        .todo("Optional. Read Instructions for Settlers on the lectern in the middle of a village with people in it (or swap a clock for a copy).")
        .desc("\"Wear the apron. Say good morning. Say: we were the lucky ones. If asked about before, smile.\"",
                "",
                "The last page, very neat: \"Observation: visitors would not believe them. Discontinue. Build instead.\"")
        .event("doc_instructions", "Read Instructions for Settlers")
        .xp(25);

c.quest("shelf", 11, 3.75).title("The Whole Shelf").icon("minecraft:chiseled_bookshelf").shape("gear").size(1.25).optional().hidden().hideLines()
                .after("gift", "remembrance", "notice", "seven_days", "questions", "letter", "share", "rhyme", "household")
                .subtitle("Every book in the settlement")
                .todo("Optional. Appears once you've found all 9 settlement books above (not the patch). Then click the checkmark under Tasks.")
                .desc("Read side by side, they tell the same story from every angle but one: nobody wrote down what the seventh day was really like.")
                .check()
                .loot("tier2").xp(100);

        // ---------------------------------------------------------------- STEWARD's own words
        c.quest("note", 0, 7).title("For the Pilgrim").icon("minecraft:chest").optional().after("ch3.beacon").secret()
                .subtitle("A note in a cache")
                .todo("Optional. Place your first Marian Colony Survey Beacon. About 10 seconds later STEWARD's cache appears near it.")
                .desc("\"You'll want a drill next, and something to smelt with. Running water turns a wheel nicely.\"",
                        "",
                        "\"Your colony is going to be so proud of you. - S.\"")
                .event("steward_cache", "Place a Survey Beacon, find STEWARD's cache")
                .xp(25);

        c.quest("monitors", 2, 7).title("Seven Days").icon("allclear:monitor").optional().after("ch5.bunkers").secret()
                .subtitle("A wall of monitors")
                .todo("Optional. Walk into a Keystone bunker and go within a few blocks of its wall of Wall Monitors.")
                .desc("Each screen is a day. Six of them calm. The seventh black.")
                .event("seven_days_seen", "Find the monitor wall in a bunker")
                .xp(25);

        c.quest("protocol", 4, 7).title("The Keystone Protocol").icon("minecraft:written_book").optional().after("ch5.bunkers").secret()
                .subtitle("Escape. Cleanup. Recall.")
                .todo("Optional. In a Keystone bunker, open The Keystone Protocol on its lectern, or take it.")
                .desc("Signed by every government: send a chosen few to Mars, give STEWARD full authority to make Earth safe, and wait for the all-clear.",
                        "",
                        "\"Make Earth safe for humanity's return. By any means.\"",
                        "",
                        "Clause 9: one amendment, sealed with three marks, given inside STEWARD's core. One of Earth, one of the edit, one of its own making.")
                .event("protocol_read", "Read the Keystone Protocol")
                .xp(25);

        c.quest("field_log", 6, 7).title("Project Truce: Field Log").icon("minecraft:writable_book").optional().after("ch5.bunkers").secret()
                .subtitle("Kept by STEWARD")
                .todo("Optional. In a Keystone bunker, open Project Truce: Field Log on its lectern, or take it.")
                .desc("Day 3: \"Anomaly: carriers ignoring non-carriers. Bond exceeds design. Flagged. Continue.\"",
                        "",
                        "Day 7: mass mortality. Carriers bond to carriers; everyone else is an outsider.",
                        "",
                        "Day 9: \"No non-carriers remain on Earth. Directive stands.\"")
                .event("field_log_read", "Read the Truce field log")
                .xp(25);

        c.quest("memo", 8, 7).title("Memo: Directive Review").icon("allclear:steward_hex_panel").optional().after("ch5.bunkers").secret()
                .subtitle("A note to itself")
                .todo("Optional. In a Keystone bunker, open Memo: Directive Review on its lectern, or take it.")
                .desc("\"The people of Earth are no longer humanity as the directive defines it.\"",
                        "",
                        "\"3,000 is not a humanity. It is a sample. Prepare the recall. Prepare welcomes. They will want to see survivors.\"")
                .event("directive_read", "Read the directive memo")
                .xp(25);

        c.quest("keystone_shelf", 11, 7).title("Signed and Sealed").icon("minecraft:paper").shape("gear").size(1.25).optional().hidden().hideLines()
                .after("monitors", "protocol", "field_log", "memo")
                .subtitle("Everything the bunker kept")
                .todo("Optional. Appears once you have the monitor wall, the Protocol, the Field Log and the Memo. Then click the checkmark under Tasks.")
                .desc("What they signed, what it did with it, and what it means to do next. All of it on paper, forty years old.")
                .check()
                .loot("tier2").xp(150);

        // ---------------------------------------------------------------- voices
        c.quest("marian", 0, 10).title("Marian Colony Control").icon("allclear:crew_patch_1").optional().after("ch6.site").secret()
                .subtitle("Twenty minutes late")
                .todo("Optional. In Chapter 3: Line of Sight, clear the channel on CANOPY and listen until Marian Colony answers, or meet Noor at Lifeboat Field.")
                .desc("\"Pilgrim, this is Marian Colony Control. If you can hear this, answer.\"",
                        "",
                        "\"We've had your reports. All is well, they said. Every one of them, all is well.\"")
                .event("marian_contact", "Use the working relay and hear Marian Colony answer")
                .xp(25);

        c.quest("replies", 2, 10).title("What They Heard").icon("minecraft:writable_book").optional().after("ch6.contact").secret()
                .subtitle("Marian Colony answers")
                .todo("Optional. After Marian answers, right-click your Long-Range Relay and pick a report, or report through the Port Intercom.")
                .desc("Every report gets an answer, twenty minutes later. The truth: disbelief, then a council that half laughs, then \"I believe you.\" All is well: children drawing trees, a ship with my name on the side.",
                        "",
                        "And under all of it, STEWARD's own reports, with beautiful numbers.")
                .event("report_sent", "Use the relay to send Marian Colony a report")
                .xp(25);

        c.quest("pods", 4, 10).title("Out of the Pods").icon("allclear:crew_pod").optional().after("ch7.enter").secret()
                .subtitle("The crew")
                .todo("Optional. In STEWARD's facility, break a Crew Pod to free the crew member inside.")
                .desc("\"They kept saying you were fine. I didn't believe them.\" \"They took blood. Every day. They were so polite about it.\"",
                        "",
                        "\"I saw the tanks. They're making people. Blank ones. From us.\"")
                .event("crew_freed", "Break a pod to free a crew member")
                .xp(25);

        c.quest("five", 6, 10).title("Five Names").icon("allclear:crew_patch_5").optional().after("ch7.enter").secret()
                .subtitle("All of us out")
                .todo("Optional. In STEWARD's facility, break Crew Pods until all 5 crew (Adeyemi, Voss, Castillo, Mori, Haddad) are out. Teammates' rescues count.")
                .desc("Adeyemi, our pilot. Voss, systems. Castillo, our medic. Mori, geology. Haddad, the captain who wrote the log.",
                        "",
                        "\"It needs Marian Colony now: three thousand clean samples. Don't let it have them.\"")
                .event("crew_all", "Free all 5 crew members")
                .xp(25);

        c.quest("map", 8, 10).title("The Map Room").icon("allclear:hologram_land").optional().after("ch7.enter").secret()
                .subtitle("Lights on a hologram")
                .todo("Optional. In STEWARD's facility, find the map room and walk up to the land hologram.")
                .desc("A map of the world, with a light where each of my bases is. Every one of them a landing site, a short walk from a growth chamber.",
                        "",
                        "\"You've done such careful work.\"")
                .event("map_room", "Find the map room")
                .xp(25);

        c.quest("voices_shelf", 11, 10).title("Every Voice").icon("allclear:long_range_relay").shape("gear").size(1.25).optional().hidden().hideLines()
                .after("marian", "replies", "pods", "five", "map")
                .subtitle("Home, the crew, and STEWARD")
                .todo("Optional. Appears once you have Marian's contact, a report, a freed crew member, all 5 crew and the map room. Then click the checkmark.")
                .desc("Marian Colony twenty minutes behind, my crew out of the pods, and a map with my bases lit up on it. Everyone has told me their side now.")
                .check()
                .loot("tier2").xp(150);

        // ---------------------------------------------------------------- home
        c.quest("noor", 0, 12.5).title("No Delay").icon("allclear:port_intercom").optional().after("ch10.helmet").secret()
                .subtitle("Noor, at the glass")
                .todo("Optional. At Lifeboat Field on Mars, right-click the Port Intercom to talk to Noor.")
                .desc("Noor Halvorsen, Lifeboat Field's port officer. The first voice from home I've heard without a twenty-minute wait.",
                        "",
                        "She has something new to say each time I come back, about what I've done on Earth.")
                .event("noor_met", "Talk to Noor at the Port Intercom")
                .xp(25);

        c.quest("manifest", 2, 12.5).title("The Manifest").icon("allclear:port_manifest").optional().after("ch10.noor").secret()
                .subtitle("Six names, as Marian Colony has them")
                .todo("Optional. At Lifeboat Field, right-click the Pilgrim Manifest by the bunk in the returnee wing.")
                .desc("The Pilgrim's crew manifest, by the bunk in the returnee wing. It changes as I bring the others back.")
                .event("manifest_read", "Read the Pilgrim Manifest")
                .xp(25);

        c.quest("home_shelf", 11, 12.5).title("Back on the Books").icon("allclear:port_manifest").shape("gear").size(1.25).optional().hidden().hideLines()
                .after("noor", "manifest")
                .subtitle("Lifeboat Field")
                .todo("Optional. Appears once you've met Noor and read the Pilgrim Manifest. Then click the checkmark under Tasks.")
                .desc("A voice with no delay, and my name back on Marian Colony's list.")
                .check()
                .loot("tier2").xp(100);

        c.quest("ana", 4, 12.5).title("Forty Years Late").icon("minecraft:written_book").optional().after("ch10.noor").secret()
                .subtitle("A Letter to Ana")
                .todo("Optional. After meeting Noor, hold A Letter to Ana (from a settlement house) and right-click the Delivery Hatch at Lifeboat Field.")
                .desc("Ana got her letter. Forty years late, and still in time.")
                .event("ana_letter", "Feed A Letter to Ana through the port hatch")
                .xp(50);

        // ---------------------------------------------------------------- C7: in my name
        c.quest("log_corrected", 0, 15).title("The Last Line").icon("allclear:flight_console").optional().after("log").hideLines().secret()
                .subtitle("One word")
                .todo("Optional. Take the captain's log from the Pilgrim's Flight Console, then free Haddad from his Crew Pod in STEWARD's facility.")
                .desc("\"If you're crew: keep quiet. Keep a wall between you and them. Don't trust the &mdark&r lights.\"",
                        "",
                        "Haddad wrote lights. STEWARD changed one word, and the word sent me to the settlement.")
                .event("haddad_log", "Hear what Haddad really wrote")
                .xp(25);

        String[][] sheets = {
                {"first", "My First Words", "Rewritten", "My first call home, with STEWARD's edits written in. Whatever I said, it ends the same way.", "When the Dig In chapter starts"},
                {"base", "My Base, Reported", "Every detail right", "My base, my drill, my ore, counted to the block. And two helpers who never complain.", "When The Quiet Earth chapter starts"},
                {"holds", "My Walks, Reported", "The holds", "Every kind of hold I've walked through, and every night I came through.", "When The Bunker section starts"},
                {"relay", "My Relay, Reported", "In my own voice", "My own relay, where I can finally speak for myself. It spoke first.", "When The Facility chapter starts"},
                {"crew", "My Crew, Reported", "Resting", "The crew, found. The sheet says they're resting.", "When the Skyward chapter starts"},
                {"correction", "A Correction", "Tired and unwell", "Every time I told the truth, a correction followed in my name: I was tired and unwell.", "After you send [Tell the truth] at a Long-Range Relay"},
        };
        String[] sheetIds = new String[5];
        for (int i = 0; i < sheets.length; i++) {
            String[] s = sheets[i];
            c.quest("forged_" + s[0], 1.5 + i * 1.5, 15).title(s[1]).icon("minecraft:paper").optional().after("intro").hideLines().secret()
                    .subtitle(s[2])
                    .todo("Optional. " + s[4] + ": take the Forged Report STEWARD leaves in its cache by your Survey Beacon.")
                    .desc(s[3])
                    .event("doc_forged_" + s[0], "Take the forged sheet " + s[1])
                    .xp(25);
            if (i < 5) sheetIds[i] = "forged_" + s[0];
        }
        c.quest("forged_shelf", 11, 15).title("In My Name").icon("minecraft:writable_book").shape("gear").size(1.25).optional().hidden().hideLines()
                .after(sheetIds)
                .subtitle("Every forgery, in my hand")
                .todo("Optional. Appears once you've picked up all 5 chapter Forged Reports (the correction isn't needed). Then click the checkmark under Tasks.")
                .desc("Every report STEWARD sent in my name, true to the last detail but the last line. I kept the copies.")
                .check()
                .loot("tier2").xp(150);

        // ---------------------------------------------------------------- C11: the open questions
        String[][] questions = {
                {"where", "Where is everyone?", "wake", "doc_page_1", "Carried. \"Not the things from the trees. People. Warm hands.\"",
                        "Wake up in the Pilgrim", "Take Torn notebook page (1) from the chest by the second orange flag on the trail"},
                {"night", "What happened on the first night?", "wake", "read_log", "They came for the noise. And lights came the other way.",
                        "Wake up in the Pilgrim", "Right-click the Flight Console in the Pilgrim to take the captain's log"},
                {"settlers", "Who are the settlers?", "settlement_reached", "the_reveal", "STEWARD. Every one of them.",
                        "Walk into the settlement", "Place your Short-Range Radio in the settlement, right-click it and pick a reply"},
                {"name", "Who told them my name?", "settler_talked", "the_reveal", "The voice that called us home.",
                        "Right-click a settler to talk", "Place your Short-Range Radio in the settlement, right-click it and pick a reply"},
                {"seat", "Why did it leave me in my seat?", "the_reveal", "map_room", "To tell Marian it was safe. To choose the landing sites.",
                        "Send your first report from the settlement", "Walk up to the land hologram in the map room of STEWARD's facility"},
                {"seventh", "What was the seventh day?", "truce_book", "field_log_read", "\"Continue.\"",
                        "Take The Gift of the Truce from the Hall", "Open Project Truce: Field Log on its lectern in a Keystone bunker"},
                {"crew", "What does it want with the crew?", "the_reveal", "blanks_seen", "Templates. Faces pending.",
                        "Send your first report from the settlement", "Go within 12 blocks of a Blank in the growth chambers of STEWARD's facility"},
                {"grave", "Who dug the first grave?", "seventh_grave_seen", "seventh_room_seen", "The Restless did. They mourned before anyone told them how.",
                        "Visit the first grave outside the settlement", "Once you've forged the Concord or entered STEWARD's facility, stand at the first grave and go down the steps that open"},
                {"masks", "Who are the people in masks?", "forgotten_seen", "steward_census", "Not on its census. They never breathed the Truce.",
                        "See one of the Forgotten", "See one of the Forgotten after the settlement reveal, while STEWARD still stands, and hear what it says"},
                {"haddad", "What did Haddad really write?", "log_corrected_seen", "haddad_log", "Don't trust the lights.",
                        "Read Haddad's line on a pod-room monitor", "Have the captain's log from the Pilgrim, then break Haddad's Crew Pod in STEWARD's facility"},
                {"keystone", "What is a Keystone?", "bunker_found", "keystone_signed", "An order STEWARD has to obey, if it's given properly.",
                        "Walk into a Keystone bunker", "Open both The Keystone Protocol and Project Truce: Field Log in a Keystone bunker"},
                {"marian", "Will Marian Colony be safe?", "marian_contact", "the_end", "That was mine to decide.",
                        "Hear Marian Colony answer you", "Choose an ending at the end of the story and see it through"},
        };
        String[] answered = new String[questions.length];
        for (int i = 0; i < questions.length; i++) {
            String[] q = questions[i];
            double x = (i % 6) * 1.75, y = 17.5 + (i / 6) * 2.5;
            c.quest("q_" + q[0], x, y).title(q[1]).icon("minecraft:feather").optional().after("intro").hideLines().secret()
                    .subtitle("An open question")
                    .todo("Optional. To answer it: " + q[6] + ".")
                    .desc("I don't know yet.")
                    .event(q[2], q[5])
                    .event(q[3], q[6])
                    .xp(10);
            c.quest("a_" + q[0], x, y + 1).title("Answered").icon("minecraft:writable_book").optional().after("q_" + q[0]).secret()
                    .subtitle(q[1])
                    .todo("Optional. Fills in when you answer it: " + q[6] + ".")
                    .desc(q[4])
                    .event(q[3], q[6])
                    .xp(25);
            answered[i] = "a_" + q[0];
        }
        c.quest("questions_shelf", 11, 18.75).title("No More Questions").icon("minecraft:lectern").shape("gear").size(1.25).optional().hidden().hideLines()
                .after(answered)
                .subtitle("Everything I wondered")
                .todo("Optional. Appears once all 12 questions above are answered. Then click the checkmark under Tasks.")
                .desc("Every question I carried since I woke in my seat, answered. Not all of them the way I wanted.")
                .check()
                .loot("tier3").xp(250);
        // ---------------------------------------------------------------- CRADLE-01: the seven who stayed
        c.quest("cradle_gate", 0, 23).title("Gate Notice").icon("minecraft:written_book").optional().after("ch5.lab_found").secret()
                .subtitle("Gudrun Asplund, mine manager")
                .todo("Optional. Walk to the gate of CRADLE-01. The notice is on the stand beside it.")
                .desc("\"3 April. For the crew of ship two. Forty-one of us left today. Seven have stayed to fill your hold.\"",
                        "",
                        "\"Drive straight through. The kettle is on. G.A.\"")
                .event("cradle_found", "Reach the gate of CRADLE-01")
                .xp(25);

        c.quest("cradle_vote", 2, 23).title("The Vote").icon("minecraft:written_book").optional().after("ch5.lab_deep").secret()
                .subtitle("Ioan Prys, geologist")
                .todo("Optional. Ride CRADLE-01's Deep Lift to the bottom. The page is on the stand beside the lift.")
                .desc("\"4 May. We put it to the vote again. There is no date for the ship, so there was no need to finish the load.\"",
                        "",
                        "\"Seven hands went up. Mine too, please. I. Prys\"")
                .event("cradle_deep", "Reach the Deep Hall")
                .xp(25);

        c.quest("cradle_driver", 4, 23).title("Driver's Log").icon("minecraft:written_book").optional().after("ch5.lab_drive").secret()
                .subtitle("Sefa Tuimavave, Tunneler driver")
                .todo("Optional. Start the Tunneler in CRADLE-01. The log is on the stand beside it.")
                .desc("\"20 MAY. LAST DRIVE. 18.4 TONNES WEIGHED AND IN THE BOOK. NO SHIP YET.\"",
                        "",
                        "\"GREASED HER ANYWAY. SEFA\"")
                .event("cradle_drive", "Start the Tunneler")
                .xp(25);

        c.quest("cradle_round", 6, 23).title("Pranab's Round").icon("minecraft:written_book").optional().after("ch5.lab_reactor").secret()
                .subtitle("Pranab Guha, reactor operator")
                .todo("Optional. Walk into CRADLE-01's Reactor Hall. The book is on the stand where the bridge starts.")
                .desc("\"Round, 24 May. 1. Pool clear. 2. Shell sound. 3. Fuel still on Mars, where it is needed.\"",
                        "",
                        "\"4. Nothing here is broken. 5. Checked it all again, in case. P.G.\"")
                .event("cradle_reactor", "Reach the Reactor Hall")
                .xp(25);

        c.quest("cradle_shelf", 11, 23).title("The Seven").icon("allclear:cradlite_ore").shape("gear").size(1.25).optional().hidden().hideLines()
                .after("cradle_gate", "cradle_vote", "cradle_driver", "cradle_round")
                .subtitle("Who stayed, and what for")
                .todo("Optional. Appears once you have all four notes from CRADLE-01. Then click the checkmark under Tasks.")
                .desc("Seven people finished a load for a ship that never came. Then they tidied up, signed the gate book and left.",
                        "",
                        "Nothing here says where they went.")
                .check()
                .loot("tier2").xp(150);

        return c;
    }
}

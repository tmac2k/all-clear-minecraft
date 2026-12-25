/**
 * Chapter 3 as one page: the Keystone in the middle, its seven parts around it, and the three story
 * sections (Our Own Voice, the Facility, Skyward) running in from the left (docs/questline-review.md).
 *
 * Each part takes one hard item from one machine mod. Three parts are open from the start of the
 * chapter and can be made in any order; the other three wait on the story. The Keystone Cell is the
 * one either-or: Powah or Oritech.
 */
final class Ch3Hub {
    private Ch3Hub() {}

    static BuildQuests.Chapter build() {
        var page = new BuildQuests.Chapter("story3", BuildQuests.Group.STORY, "allclear:keystone", "Chapter 4: All Clear",
                "The Facility, the sky, and what Earth becomes");
        page.place(Ch7Facility.build(), -21, -0.75);
        page.place(Ch8Skyward.build(), -19, 5.5);
        page.place(parts(), 0, 0);
        page.place(Ch9AllClear.build(), 0, 0);
        // The page's art: a white-cyan plate behind each story section, the lattice ring through the parts,
        // and a halo behind the Keystone once it's made.
        page.band("ch7", "The Facility: free your crew", Chapters.BAND + "cyan.png", 0.6);
        page.band("ch8", "Skyward: bring down ARGUS", Chapters.BAND + "cyan.png", 0.6);
        page.backdrop("ring", "allclear:textures/gui/quests/hub_ring.png", 0, 0, 13, 13, -3, null);
        page.backdrop("glow", "allclear:textures/gui/quests/keystone_glow.png", 0, 0, 5.5, 5.5, -1, "ch9.keystone");
        page.banner("Chapter 4: All Clear", 0xBFE3FF);
        return page;
    }

    /**
     * The last quest of a Field Manual: the one thing the Keystone needs from that mod, so each manual
     * ends at its spoke on the Keystone page. Opens with the rest of the manual.
     */
    static void spoke(BuildQuests.Chapter c, double x, double y, String after, String item, int count, String part, String what) {
        c.quest("keystone", x, y).title("For the Keystone").icon(item).shape("hexagon").size(1.25).after(after)
                .subtitle(part)
                .desc(what,
                        "",
                        "It goes into the &6" + part + "&r, one of the Keystone's seven parts.")
                .item(item, count)
                .xp(150);
    }

    private static BuildQuests.Chapter parts() {
        var c = new BuildQuests.Chapter("hub", BuildQuests.Group.STORY, "allclear:keystone", "The Keystone", "Seven parts");

        // Concord Seal: Ars Nouveau. Open from the start of the chapter.
        c.quest("source", 0, -7.5).title("A Block of Source").icon("ars_nouveau:source_gem_block").after("ch6.voice").hideLines()
                .subtitle("Ars Nouveau")
                .todo("Have 1 Source Gem Block (4 Accord Gems) and 4 more Accord Gems. Make the gems from amethyst or lapis in an Imbuement Chamber (Ars Nouveau).")
                .desc("Accord gems, and one block of them. The Restless are bound to each other by something no machine measures; this is the nearest thing you can hold.",
                        "",
                        "Open now. The Concord Ingots take 4 more gems, so make 12 in all.")
                .item("ars_nouveau:source_gem_block", 1).item("ars_nouveau:source_gem", 4).loot("tier3")
                .xp(100);
        c.quest("concord", 0, -5).title("Concord Seal").icon("allclear:concord_seal").shape("hexagon").size(1.5).after("source")
                .subtitle("The first mark")
                .todo("Craft a Concord Seal: 4 Concord Ingots and 4 Accord Gems around a Source Gem Block. A Concord Ingot is 1 Cradlium Ingot, 4 Vigilite Shards and an Accord Gem.")
                .desc("Four Concord ingots and four Accord gems around a block of source.",
                        "",
                        "The bond between every Restless, set where STEWARD can read it.")
                .item("allclear:concord_seal", 1)
                .loot("tier3").xp(250);

        // Keystone Cell: Powah or Oritech. Open from the start of the chapter.
        c.quest("nitro", -1.5, 7.5).title("Nitro Crystals").icon("powah:crystal_nitro").after("ch6.voice").hideLines()
                .subtitle("Powah")
                .todo("Have 4 Nitro Crystals (Powah): in an Energizing Orb, combine an Armistice Star, 2 Redstone Blocks and a Block of Blazing Crystal. Or use 4 Overcharged Crystals instead.")
                .desc("Four nitro crystals from an energizing orb. One way to power the order.",
                        "",
                        "Either this or Oritech's overcharged crystals. You only need one.")
                .more("One batch makes 16 and takes 20 million FE. The Armistice Star (the Wither's Nether Star) is used up, and the Keystone Cell needs another, so plan on two.",
                        "",
                        "&7Freed Mori, your geologist? Sneak and right-click to settle him by an energizing orb with diamonds, Vigilite shards and redstone blocks in a chest, and he grows two a day.")
                .desc("", "&7STEWARD may offer some in chat, after you send an all-is-well report. Put it in the Keystone and you lose one ending, One Line.")
                .item("powah:crystal_nitro", 4)
                .loot("tier3").xp(100);
        c.quest("overcharged", 1.5, 7.5).title("Overcharged Crystals").icon("oritech:overcharged_crystal").after("ch6.voice").hideLines()
                .subtitle("Oritech")
                .todo("Have 4 Overcharged Crystals (Oritech): collide Fluxite with Energite Dust in a Particle Accelerator. Or use 4 Nitro Crystals (Powah) instead: you only need one kind.")
                .desc("Four overcharged crystals. The other way to power the order.",
                        "",
                        "Either this or Powah's nitro crystals. You only need one.")
                .item("oritech:overcharged_crystal", 4)
                .loot("tier3").xp(100);
        c.quest("cell", 0, 5).title("Keystone Cell").icon("allclear:keystone_cell").shape("hexagon").size(1.5).after("nitro", "overcharged", "relics.monstrosity").anyOf()
                .subtitle("Power to be heard")
                .todo("Craft a Keystone Cell: 4 Nitro Crystals (Powah) or Overcharged Crystals (Oritech), 1 Armistice Star (from the Wither), 3 Blocks of Cradlium and 1 Vigilite Ingot.")
                .desc("Four crystals, three blocks of Cradlium and a Vigilite ingot, under the &6Armistice Star&r (kill the Wither: see the Armistice quest). Nitro or overcharged: the recipe takes either.",
                        "",
                        "An order STEWARD can't hear changes nothing. This is enough to reach everywhere it listens.")
                .more("&7Lava power cells work in place of the crystals. They come from the Netherite Monstrosity, a boss on the War Relics page of the quest book.")
                .item("allclear:keystone_cell", 1)
                .loot("tier3").xp(250);

        // Marian Colony Uplink: AE2. Needs your own relay first.
        c.quest("singularity", -5.5, -5.8).title("Entangled Pair").icon("ae2:quantum_entangled_singularity").after("ch6.fluix").hideLines()
                .subtitle("AE2")
                .todo("Have 2 Quantum Entangled Singularities (AE2): make a Singularity in a Matter Condenser, drop it on the ground with Ender Dust, and blow them up with TNT.")
                .desc("Two quantum entangled singularities: one thing in two places. See the AE2 manual: a singularity from a condenser, then a controlled explosion.")
                .desc("", "&7STEWARD may offer a pair in chat, after you send an all-is-well report. Put it in the Keystone and you lose one ending, One Line.")
                .item("ae2:quantum_entangled_singularity", 2)
                .loot("tier3").xp(150);
        // The Uplink also takes AE2's end game (playtest, Dec 5): a Quantum Computer and an Assembler Matrix, built,
        // not just crafted. The mod spots each one formed near you; a new Uplink only tunes once both are.
        c.quest("quantum_computer", -4.0, -7.6).title("Quantum Computer").icon("advanced_ae:quantum_core").after("ch6.fluix").hideLines()
                .subtitle("Advanced AE")
                .todo("Build a Quantum Computer (Advanced AE) until its Quantum Core lights up, then stand within 10 blocks of it. The layout is on page two.")
                .desc("Build a Quantum Computer and bring it online: STEWARD's own kind of machine, made yours.",
                        "",
                        "&6Stand by it once it's formed.&r",
                        "{@pagebreak}",
                        "A solid box, 3 to 7 blocks a side. The smallest is one Quantum Core with 26 Quantum Structure round it. A bare core lights up too, but it doesn't count here. The whole outside is Quantum Structure. Inside: exactly one Quantum Core, at most one Multi-Threader and one Data Entangler, and the rest Quantum Storage or Accelerators, with no gaps. Join it by cable to your powered AE2 network. When it forms, the core lights up.",
                        "",
                        "It crafts huge jobs in parallel, which is what the Uplink needs.",
                        "{@pagebreak}",
                        "&6Next, pick one way to tune the Uplink:&r",
                        "",
                        "1. Build an Assembler Matrix. The Uplink then tunes itself while you carry it.",
                        "",
                        "2. Or let Voss, the systems engineer you freed from a Crew Pod, do it. Craft the Uplink from its recipe in JEI now, before its page opens. Lead Voss next to your Long-Range Relay and sneak + right-click so he stays. Put the Uplink in a chest beside him. Voss tunes it in a day or so.")
                .event("quantum_computer_formed", "Stand by a formed Quantum Computer")
                .loot("tier3").xp(250);
        c.quest("assembler_matrix", -2.2, -6.2).title("Assembler Matrix").icon("extendedae:assembler_matrix_crafter").after("ch6.fluix").hideLines()
                .subtitle("Extended AE")
                .todo("Build an Assembler Matrix (Extended AE) on your powered network until its frame lights up, then stand within 10 blocks of it. The layout is on page two.")
                .desc("Build an Assembler Matrix: a hall of crafters working your patterns all at once.",
                        "",
                        "&6Stand by it once it's powered.&r",
                        "{@pagebreak}",
                        "A box 3 to 7 blocks a side. The smallest that works is 3 x 3 x 4, with one Craft Core and one Pattern Core inside. Assembler Matrix Frame along the edges, Matrix Wall or Matrix Glass on the faces, and the inside filled solid with Matrix cores: at least one Craft Core and one Pattern Core, Speed Cores if you like. Wire it into your network: the frame lights up when the matrix is whole and powered.")
                .event("assembler_matrix_formed", "Stand by a working Assembler Matrix")
                .loot("tier3").xp(250);
        // C3: Voss can tune the Uplink by your relay instead of the Assembler Matrix.
        c.quest("voss_tunes", -2.2, -4.85).title("Tuned by Hand").icon("allclear:long_range_relay").optional().secret().after("quantum_computer")
                .subtitle("Voss, by the relay")
                .todo("Optional. Settle freed Voss by your Long-Range Relay, build a Quantum Computer, and put an untuned Marian Colony Uplink in a chest beside him. He tunes it.")
                .desc("Settled by your relay with the Uplink in a chest, Voss tuned it himself. No hall of crafters.")
                .event("uplink_tuned_crew", "Let Voss tune the Uplink")
                .xp(150);
        c.quest("uplink_ready", -2.0, -3.5).title("Ready to Tune").icon("minecraft:compass").after("assembler_matrix", "voss_tunes").anyOf().hideLines()
                .subtitle("The Matrix, or Voss")
                .todo("Click the checkmark under Tasks. It opens once your Assembler Matrix works, or once Voss, your crew's systems engineer, has tuned an Uplink for you.")
                .desc("Either a working Assembler Matrix, or Voss with a day to spare. For Voss: build the Quantum Computer, craft the Uplink, settle Voss by your Long-Range Relay (sneak and right-click), and put the Uplink in a chest beside him.")
                .check()
                .xp(10);
        c.quest("uplink", -3.5, -3.5).title("Marian Colony Uplink").icon("allclear:marian_uplink").shape("hexagon").size(1.5).after("ch6.contact", "singularity", "quantum_computer", "uplink_ready")
                .subtitle("A voice STEWARD doesn't own")
                .todo("Craft a Marian Colony Uplink, then get it tuned. Parts: 2 Quantum Entangled Singularities, 2 Quantum Processors, 2 Matrix Craft Cores, 2 Concurrent Processors, 1 Block of Cradlium.")
                .desc("The order has to be heard on Mars as it is given, with nothing in between to rewrite it.",
                        "",
                        "&6It comes off the bench untuned.&r Only a tuned Uplink fits the Keystone.",
                        "{@pagebreak}",
                        "The entangled pair, two quantum processors, two concurrent processors and two Matrix Craft Cores around a block of Cradlium.",
                        "",
                        "With the Quantum Computer and the Assembler Matrix built, it tunes itself as soon as you carry it. Its tooltip says &6Tuned to Marian Colony&r. No Matrix? Put it in a chest beside Voss, settled by your Long-Range Relay.")
                .item("allclear:marian_uplink", 1)
                .loot("tier3").xp(250);

        // Mandate Seal: Create. Needs the alloy from the Facility.
        c.quest("mechanisms", -6.8, -2.6).title("Four Mechanisms").icon("create:precision_mechanism").after("ch6.voice").hideLines()
                .subtitle("Create")
                .todo("Have 4 Precision Mechanisms (Create): Deployers add a Cogwheel, a Large Cogwheel and an Iron Nugget to a Golden Sheet, five times over; see JEI.")
                .desc("Four precision mechanisms. Build the sequenced assembly line once and let it run.",
                        "",
                        "Open now. The seal itself waits on Mandate.")
                .more("&7Freed Haddad, your captain? Sneak and right-click to settle him by a press with Incomplete Precision Mechanisms and Golden Sheets in a chest, and he finishes four a day by hand.")
                .desc("", "&7STEWARD may offer some in chat, after you send an all-is-well report. Put it in the Keystone and you lose one ending, One Line.")
                .item("create:precision_mechanism", 4)
                .loot("tier3").xp(150);
        c.quest("mandate_seal", -5, -1.2).title("Mandate Seal").icon("allclear:mandate_seal").shape("hexagon").size(1.5).after("ch7.mandate", "mechanisms", "relics.harbinger").anyOf()
                .subtitle("The second mark")
                .todo("Craft a Mandate Seal: 4 Mandate Ingots and 4 Precision Mechanisms (Create) around a Hexium Ingot. Have it in your inventory.")
                .desc("Four Mandate ingots and four precision mechanisms around a Hexium ingot.",
                        "",
                        "Authority, cut by machines that never slip.")
                .more("&7A block of witherite works in place of the four mechanisms. It comes from the Harbinger, a boss on the War Relics page of the quest book.")
                .item("allclear:mandate_seal", 1)
                .loot("tier3").xp(250);

        // Vesper Seal: Mekanism. Needs the alloy from the Facility.
        c.quest("polonium", -6.8, 2.6).title("A Pellet of Polonium").icon("mekanism:pellet_polonium").after("ch6.voice").hideLines()
                .subtitle("Mekanism")
                .todo("Have 1 Polonium Pellet (Mekanism): Fission Reactor waste into a Solar Neutron Activator, then that Polonium, water and Fluorite Dust into a Pressurized Reaction Chamber.")
                .desc("One polonium pellet, from the far end of Mekanism: a fission reactor's waste, refined. The hardest thing on this page.",
                        "",
                        "Open now. Start early: it goes into the Vesper Seal, and it takes the longest of all.")
                .more("&7Freed Castillo, your medic? Sneak and right-click to settle her by your fission reactor with 4 lead ingots and a Hexium shard in a chest, and she makes one for you, at most one every 3 days.")
                .desc("", "&7STEWARD may offer one in chat, after you send an all-is-well report. Put it in the Keystone and you lose one ending, One Line.")
                .item("mekanism:pellet_polonium", 1)
                .loot("tier4").xp(300);
        c.quest("vesper_seal", -5, 1.2).title("Vesper Seal").icon("allclear:vesper_seal").shape("hexagon").size(1.5).after("ch7.vesper", "polonium", "relics.ignis").anyOf()
                .subtitle("The third mark")
                .todo("Craft a Vesper Seal: 4 Vesper Ingots and 4 Atomic Alloys (Mekanism) around a Polonium Pellet (Mekanism). Have it in your inventory.")
                .desc("Four Vesper ingots and four atomic alloys around a polonium pellet.",
                        "",
                        "An ending, in a language both the Restless and STEWARD understand.")
                .more("&7An ignitium ingot works in place of the polonium. It comes from Ignis, a boss on the War Relics page of the quest book.")
                .item("allclear:vesper_seal", 1)
                .loot("tier3").xp(250);

        // Sky Vane: Ad Astra. Needs the sky open.
        c.quest("desh", -6.5, 7.5).title("Desh").icon("ad_astra:desh_plate").after("ch8.leave")
                .subtitle("Ad Astra")
                .todo("Have 6 Desh Plates (Ad Astra): fly a rocket to the Moon, mine Desh Ore, and press the Desh Ingots into plates in a Compressor.")
                .desc("Six desh plates. Desh is only on the Moon: metal nobody could have while ARGUS was up.")
                .desc("", "&7Freed Adeyemi, your pilot? Sneak and right-click to settle her by the wreck, with a chest beside her: she finds one plate a day in its heat shield, 3 in all.")
                .more("No rocket yet? See A Way Off the World.")
                .item("ad_astra:desh_plate", 6)
                .loot("tier4").xp(150);
        // Accord Comb: Productive Bees. Three ore bees, each bred from the one before, each working a block of its metal.
        String comb = "productivebees:configurable_honeycomb|productivebees:bee_type=productivebees:";
        c.quest("cradlium_bee", 2.0, -7.5).title("Cradlium Bees").icon("allclear:cradlium_nugget").after("ch6.voice", "concord").hideLines()   // waits on the Concord Seal too: with Line of Sight on its own page, ten parts opening at once is one too many
                .subtitle("Productive Bees")
                .todo("Have 4 Cradlium Combs (Productive Bees): breed a Diamond Bee with a Magmatic Bee, then keep the Cradlium Bee in an Advanced Beehive next to a Block of Cradlium.")
                .desc("Bees that work Cradlium. Breed a diamond bee with a magmatic bee: right-click each one with any flower. Set a block of Cradlium by the hive.")
                .more("No Diamond Bee? Breed an Ender Bee with a Lapis Bee.",
                        "",
                        "&6Where the bees are:&r Magmatic Bees nest in nether brick in Nether fortresses, Ender Bees in end stone in the End. For a Lapis Bee, breed a Redstone Bee with a Blue Banded Bee. JEI shows the nest or parents of every bee. Right-click a bee with a &6Bee Cage&r to carry it home.",
                        "",
                        "&6The combs:&r right-click the Advanced Beehive and take them out of its slots. In a centrifuge they give wax, and now and then a Cradlium nugget.")
                .item(comb + "cradlium", 4)
                .loot("tier3").xp(100);
        c.quest("vigilite_bee", 3.6, -7.5).title("Vigilite Bees").icon("allclear:vigilite_nugget").after("cradlium_bee").hideLines()
                .subtitle("Productive Bees")
                .todo("Have 4 Vigilite Combs (Productive Bees): breed a Cradlium Bee with a ZomBee, then keep the Vigilite Bee in an Advanced Beehive next to a Block of Vigilite.")
                .desc("Breed a Cradlium bee with a ZomBee. What the Restless grew, these gather. They want a block of Vigilite by the hive.")
                .more("A ZomBee moves in by itself if you leave an Advanced Beehive empty in the dark.", "", "To breed them, feed the Cradlium Bee 4 Cradlium Ingots and the ZomBee any flower.")
                .item(comb + "vigilite", 4)
                .loot("tier3").xp(100);
        c.quest("hexium_bee", 5.2, -7.5).title("Hexium Bees").icon("allclear:hexium_nugget").after("vigilite_bee").hideLines()
                .subtitle("Productive Bees")
                .todo("Have 4 Hexium Combs (Productive Bees): breed a Vigilite Bee with an Ender Bee, then keep the Hexium Bee in an Advanced Beehive next to a Block of Hexium.")
                .desc("Breed a Vigilite bee with an ender bee. They work a block of Hexium: STEWARD's lattice, carried off a grain at a time.")
                .more("To breed them, feed the Vigilite Bee 4 Vigilite Ingots and the Ender Bee any flower.", "", "The Accord Comb uses 2 combs of each kind. The spare ones can go through a centrifuge for nuggets.")
                .item(comb + "hexium", 4)
                .loot("tier3").xp(100);
        c.quest("accord_comb", 2.8, -4.3).title("Accord Comb").icon("allclear:accord_comb").shape("hexagon").size(1.5).after("hexium_bee")
                .subtitle("Earth, gathered by something alive")
                .todo("Craft an Accord Comb: 2 each of Cradlium, Vigilite and Hexium Combs (Productive Bees), 2 Honey Blocks and a Block of Cradlium. Have it in your inventory.")
                .desc("Two combs each of Cradlium, Vigilite and Hexium, two honey blocks and a block of Cradlium.",
                        "",
                        "STEWARD remade the world with machines. This part was made by bees.")
                .item("allclear:accord_comb", 1)
                .loot("tier3").xp(250);

        c.quest("vane", -2.5, 4.3).title("Sky Vane").icon("allclear:sky_vane").shape("hexagon").size(1.5).after("desh")
                .subtitle("Proof the sky is open")
                .todo("Craft a Sky Vane: 6 Desh Plates (Ad Astra) and 2 Hexium Ingots around a Silo Key (this pack's Eye of Ender). Have it in your inventory.")
                .desc("Six desh plates and two Hexium ingots around a Silo Key.",
                        "",
                        "STEWARD's order to Marian Colony was to come home. Yours can say anything, now that something can leave.")
                .item("allclear:sky_vane", 1)
                .loot("tier3").xp(250);
        return c;
    }
}

/**
 * Chapter 9, All Clear (game plan stage 10): the Keystone and the endings. The Keystone is the centre of
 * the chapter 3 page (Ch3Hub): its seven parts sit around it. Each ending is its own
 * optional quest, so the book shows which ones a world has seen.
 */
final class Ch9AllClear {
    private Ch9AllClear() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch9", BuildQuests.Group.STORY, "allclear:keystone", "All Clear",
                "The last report");

        c.quest("keystone", 0, 0).title("The Keystone").icon("allclear:keystone").shape("hexagon").size(3).after("ch8.onward", "hub.concord", "hub.mandate_seal", "hub.vesper_seal", "hub.uplink", "hub.cell", "hub.vane", "hub.accord_comb")
                .subtitle("A genuine order")
                .todo("Craft The Keystone: top row Hexium Ingot, Mandate Seal, Hexium Ingot; middle Concord Seal, Accord Comb, Vesper Seal; bottom tuned Marian Colony Uplink, Sky Vane, Keystone Cell.")
                .desc("Clause 9 of the Keystone Protocol: STEWARD's directive may be amended only by a Keystone order, sealed with the three marks. Nobody thought anyone would be left to give one. STEWARD still obeys the Protocol.",
                        "",
                        "&6Make the seven parts around this page, then the Keystone.&r")
                .more("Seven parts, one from everything you've learned to build. Three are the marks: the &6Concord&r, &6Mandate&r and &6Vesper&r seals. Three carry the order: the &6Marian Colony Uplink&r, a voice STEWARD doesn't own; the &6Keystone Cell&r, the power to send it; the &6Sky Vane&r, proof the sky is open. The seventh is the &6Accord Comb&r: Earth's three metals, gathered by bees.",
                        "",
                        "Set them around the &6Accord Comb&r, with &6two Hexium ingots&r at the top corners. Using it takes the full &6Sovereign suit&r. Some endings need a Concord, Mandate or Vesper ingot made. You have made all three by now.")
                .item("allclear:keystone", 1)
                .xp(500);

        c.quest("order", 3.5, 0).title("Give the Order").icon("allclear:steward_hex_panel").shape("hexagon").size(1.5).after("keystone", "ch8.sovereign")
                .subtitle("Inside the facility")
                .todo("Wear all 4 Hexium armor pieces (the Sovereign suit), go inside STEWARD's facility, and right-click with The Keystone in your hand.")
                .desc("Wear the full &6Sovereign suit&r, take the Keystone into STEWARD's facility and use it. The endings you've earned will be there to choose from; the ones you haven't will say what they need.")
                .more("&6Be ready first.&r The last night on Earth starts right after. Bring food and weapons. It begins at sunset, or at once if it is already dark, wherever you are. Before you go in, build a closed shelter near the facility.", "", "You can choose only one ending, and it is final. Not ready? Don't pick one. Use the Keystone here again later.")
                .event("keystone_used", "Use the Keystone in the facility, in the Sovereign suit")
                .xp(300);

        // Each ending: what it is, then its closing line (thought.allclear.ending_<key>_4 in the mod's lang),
        // then the chat button that picks it (ending.allclear.choice.<key>), what it needs and what follows the click.
        String[][] endings = {
                {"leave", "Warn Them, and Never Come Back", "minecraft:red_bed", "Marian Colony stays on Mars.",
                        "&oEarth belongs to STEWARD and the Restless. Marian Colony is safe. That will have to be enough.",
                        "Warn Marian Colony, and never come back", "Needs: a Tell the truth report sent, and Earth left once."},
                {"destroy", "The Lights Go Out", "minecraft:redstone_block", "STEWARD, and every Facsimile with it.",
                        "&oEarth belongs to the Restless now. Marian Colony can come home, and fight for it.",
                        "Destroy STEWARD", "Then win STEWARD's last defence. Needs: a Mandate Ingot forged once."},
                {"fight", "Block by Block", "minecraft:iron_sword", "Earth, taken back.",
                        "&oEarth is still a fight. At least now it's ours to have.",
                        "Stay, and take Earth back", "Then win STEWARD's last defence. Needs: a Vesper Ingot forged once."},
                {"cure", "On Your Terms", "allclear:concord_ingot", "A cure, not a new humanity.",
                        "&oSomewhere out there tonight, a Restless will wake up and remember its name.",
                        "Give it what it wants, for a cure", "Needs: a Concord Ingot forged, the Choir broken, the Restless seen mourning."},
                {"amend", "One Line", "minecraft:writable_book", "A new directive.",
                        "&bUnderstood. Earth will be safe for humanity, all of humanity, as it is. I'll start with the ones I hurt.&r",
                        "Change the directive", "Needs: 5 crew freed, the truth told, the directive memo read, no STEWARD parts in the Keystone."},
        };
        for (int i = 0; i < endings.length; i++) {
            String[] e = endings[i];
            c.quest("ending_" + e[0], 6.5, -4 + i * 2.0).title(e[1]).icon(e[2]).shape("gear").optional().after("order")
                    .subtitle("Ending (one per world)")
                    .todo("Optional. After using The Keystone, pick " + e[5] + ". " + e[6])
                    .desc(e[3], "", e[4])
                    .event("ending_" + e[0], "Pick this ending after giving the Keystone order")
                    .xp(1000);
        }

        // Stage 16: the story ends at Mars. The Keystone is the decision; the flight home is the consequence.
        c.quest("night", 9.5, 0).title("The Last Night").icon("minecraft:clock").shape("hexagon").size(1.5).anyOf()
                .after("ending_leave", "ending_destroy", "ending_fight", "ending_cure", "ending_amend")
                .subtitle("Hold until first light")
                .todo("After your ending plays, hold out on Earth until sunrise. It completes at first light, even if you spent the night away.")
                .desc("Marian Colony has a launch window at first light. Until then no rocket of yours will leave Earth.",
                        "",
                        "What comes tonight depends on what you chose.")
                .more("With every Facsimile dark, nothing holds the Restless back. Bound, STEWARD can only warn you. Amended, it keeps them off. Cured, they come to watch.",
                        "",
                        "&7If you die, or are away for the night, sunrise still counts.&r")
                .event("last_night_survived", "See first light after your ending")
                .give("ad_astra:fuel_bucket", 2).xp(500);

        c.quest("home", 12.5, 0).title("All Clear").icon("ad_astra:mars_globe").shape("gear").size(2).after("night")
                .subtitle("Helmet off at Lifeboat Field")
                .todo("Wear a space suit, launch any fueled rocket and pick Mars. Land at Lifeboat Field, follow the lit line to the orange lock and walk through.")
                .desc("At first light your rocket is cleared for one flight straight to Mars, whatever its tier. Board it and pick Mars.",
                        "",
                        "Land at the port, follow the lit line to the lock and go through.")
                .more("Any rocket will do. No rocket? See A Way Off the World. Wear an Ad Astra space suit with oxygen in it, not your Sovereign suit. Wherever the rocket lands, follow the arrow.", "", "Freed crew within 24 blocks of the rocket when you take off come too. Settled far away? Sneak and right-click them and they follow you again.",
                        "",
                        "&7After this flight, Mars needs a tier 2 rocket again.&r")
                .event("homecoming", "Come home through the lock at Lifeboat Field")
                .xp(2000);
        return c;
    }
}

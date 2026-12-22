/**
 * Chapter 10, The Light Left On (docs/mars-base-design.md): the epilogue at Lifeboat Field, Marian Colony
 * Colony's surface port on Mars. It opens once the player has left Earth and can be played before or
 * after an ending. Every quest completes on a story event the port awards. Rewards are Mars-side
 * goods only, like the hatch's pay, so nothing here outruns the story's gates.
 */
final class Ch10LightLeftOn {
    private Ch10LightLeftOn() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("ch10", BuildQuests.Group.WORLD, "allclear:port_transponder", "The Light Left On",
                "Home is forty blocks from the pad");

        c.quest("home", 0, 0).title("Home").icon("ad_astra:mars_globe").shape("hexagon").size(1.5).after("ch8.leave")
                .subtitle("Land on Mars")
                .todo("Land on Mars: build a Tier 2 Rocket (Ad Astra; it needs Desh from the Moon) and fly there. After your ending, any rocket can fly straight to Mars.")
                .desc("Mars. You were born there. The Pilgrim left from Lifeboat Field, the colony's surface port, and it is still where it was.",
                        "",
                        "The Moon's desh builds a tier 2 rocket, and a tier 2 rocket reaches Mars. The &6Ad Astra field manual&r has the steps. After your ending and the last night, Marian Colony clears you for one flight straight here on any rocket.",
                        "",
                        "&7Your first landing on Mars is brought down at the port, wherever you launched from. Bring fuel for the trip back if you can; if you can't, the port has some. The colony is short of living things: a few saplings and a stack of bread will not go to waste.&r")
                .event("mars_reached", "Set foot on Mars")
                .give("ad_astra:ice_shard", 8).xp(300);

        c.quest("helmet", 2, 0).title("Helmet Off").icon("allclear:light_strip_orange").after("home")
                .subtitle("Through the lock")
                .todo("From the landing pad, follow the lit line east to the orange frame (the lock) and walk through it into the returnee wing.")
                .desc("From the pad, follow the lit line east to the orange frame. That is the lock, and you'll reach it long before your air runs out.",
                        "",
                        "Inside is the returnee wing: a bunk, a workbench, air you don't have to carry.",
                        "",
                        "&7Getting back: the &6returnee locker&r by the gantry, at the ship's stand west of the pads, has fuel for the trip back. Your &6port transponder&r comes from the hatch beside the glass, the first time you talk to Noor. Carry it in your inventory or off hand and your lander comes down at the port. Leave it in a chest and you land where you launched.&r",
                        "",
                        "&7The port can't be broken or built in. The bunk sets your spawn like any bed.&r")
                .event("port_inside", "Go through the lock into the returnee wing")
                .xp(100);

        c.quest("noor", 4, 0).title("No Delay").icon("allclear:port_intercom").shape("hexagon").size(1.25).after("helmet")
                .subtitle("A voice at the glass")
                .todo("In the arrivals room of the returnee wing, right-click the Port Intercom at the glass.")
                .desc("Every voice from home has reached you twenty minutes late. Use the &6intercom&r at the glass in the arrivals room.",
                        "",
                        "The intercom takes the same three reports as your relay, with the same effect on the launch, answered at once and to your face. Reaching Mars is worth one report of its own.",
                        "",
                        "&7Come back between trips. She has something new to say each visit, about what you've done on Earth.&r")
                .event("noor_met", "Use the intercom in the arrivals room")
                .give("allclear:light_strip_warm_white", 8).xp(200);

        c.quest("manifest", 6, -1.5).title("The Manifest").icon("allclear:port_manifest").after("noor")
                .subtitle("Six names")
                .todo("Right-click the Pilgrim Manifest hanging by the bunk in the returnee wing.")
                .desc("The Pilgrim's crew manifest hangs by the bunk. Use it.",
                        "",
                        "It shows the six of you as Marian Colony has you. It changes as you find the others, so read it again after each one you free.")
                .event("manifest_read", "Read the manifest by the bunk")
                .xp(100);

        c.quest("green", 6, 1.5).title("Something Green").icon("minecraft:oak_sapling").after("noor")
                .subtitle("The garden dome")
                .todo("Bring a sapling, seeds or a flower from Earth and plant it in the garden dome, south of the wing through the connector door.")
                .desc("South of the wing, through the connector door, is a glass dome with bare soil in it. Nothing on Mars grows outside a dome.",
                        "",
                        "Bring a sapling, seeds or a flower from Earth and plant it there.",
                        "",
                        "&7The garden dome is the one place in the port you can plant. You can till, plant, bone-meal and harvest there, and nothing else. It is one garden, shared by everyone.&r")
                .event("garden_planted", "Plant something in the garden dome")
                .give("minecraft:bone_meal", 16).xp(150);

        c.quest("hatch", 8, 0).title("What Earth Is For").icon("allclear:port_hatch").after("manifest", "green")
                .subtitle("The first delivery")
                .todo("Hold an item the Request Board asks for and right-click the Delivery Hatch by the glass.")
                .desc("The &6request board&r by the hatch lists what the colony's vault needs: bulk lots of things Earth has and Mars doesn't.",
                        "",
                        "Hold something the board asks for and use the &6delivery hatch&r. An empty hand shows the board; use it again straight away and it takes everything you carry that matches. Keep a sapling back for the garden.",
                        "",
                        "&7Lots can be part-filled, and requests never expire. Come with a full hold every few trips; this is not a daily chore.&r")
                .event("hatch_first", "Send something down the delivery hatch")
                .give("ad_astra:ice_shard", 8).xp(150);

        c.quest("list", 10, 0).title("The Colony's List").icon("allclear:port_board").shape("hexagon").size(1.25).after("hatch")
                .subtitle("A lot, filled")
                .todo("Keep delivering through the Delivery Hatch until a lot you delivered toward on the Request Board is completely filled.")
                .desc("See a whole lot filled. Any lot you delivered toward counts. Whoever delivered most of it is paid when it completes, in Mars-side goods: fuel, ostrum, ice, panels and lamps.",
                        "",
                        "Every filled lot adds one to the colony's ledger, shown on the board. At 3, 8, 15, 25 and 40 the colony builds something with it, and the port changes for everyone.",
                        "",
                        "&7The staked build lot east of the wing is yours. It has no air: a base there needs your own oxygen and heat.&r")
                .event("ledger_1", "Complete a lot on the request board")
                .give("allclear:hull_plate", 16).xp(300);

        c.quest("under", 12, -1.5).title("Under the Light").icon("minecraft:lantern").shape("gear").optional().after("list")
                .subtitle("Marian Colony left one on")
                .todo("Optional. After any ending, and with a [Tell the truth] report sent to Marian Colony, right-click the Port Intercom. Impossible once the colony has launched.")
                .desc("Nobody back from Earth passes the glass until the council clears them. The council clears people who finished what they went for and told it straight.",
                        "",
                        "Give the Keystone's order on Earth. Make sure Marian Colony has heard the truth from you: if you never told them, the intercom will let you say it after the ending. Then come back and use the intercom.",
                        "",
                        "&7Optional. Needs an ending, and the truth told. If the colony has already launched, there is nobody left to open the door.&r")
                .event("noor_home", "Use the intercom after an ending, with the truth told")
                .give("allclear:light_strip_warm_white", 16).xp(500);

        c.quest("ledger", 12, 1.5).title("The Ledger").icon("minecraft:writable_book").shape("gear").size(1.5).after("list")
                .subtitle("The long way home")
                .todo("Help fill 5 lots on the Request Board by delivering through the Delivery Hatch. The board adds 3 new requests a day.")
                .desc("Five filled lots that you delivered toward. The board fills while you are away: three new requests a day, up to twelve waiting.",
                        "",
                        "The ledger itself is the whole colony's and runs to forty. It ends in a plaque by the colony door with the name of everyone who filled a lot.",
                        "",
                        "&7With other crew using the port, whoever fills two lots of a batch gives at most half of the third.&r")
                .event("ledger_5", "Complete 5 lots on the request board")
                .give("ad_astra:ostrum_ingot", 4).give("ad_astra:fuel_bucket", 2).xp(1000);

        // After the story (game plan 10.5): small, optional, any ending.
        c.quest("told", 6, -3.5).title("How It Ended").icon("allclear:port_intercom").optional().after("noor")
                .subtitle("After any ending")
                .todo("Optional. After any ending, right-click the Port Intercom and listen until Noor talks about how your story ended.")
                .desc("Marian Colony heard the outcome over the relay. Noor would rather hear it from you.",
                        "",
                        "Once your story on Earth has ended, however it ended, go back to the intercom. She has things to say about it, a few each visit, and the relay screen beside the glass shows what Marian Colony has been watching.",
                        "",
                        "&7If the colony has launched, nobody answers. Listen to what she left anyway; she left more than one.&r")
                .event("noor_heard_ending", "Hear Noor on how your story ended")
                .give("allclear:light_strip_warm_white", 8).xp(200);

        c.quest("berth", 4, -3.5).title("A Light On").icon("allclear:pilgrim_patch").optional().after("noor")
                .subtitle("Your berth")
                .todo("Optional. After any ending, right-click the Pilgrim Berth over your bunk in the returnee wing to claim your crew patch and flight log.")
                .desc("Walking up the lit line to the lock after the story, look left of the door. One window in the wing is lit for you.",
                        "",
                        "Inside, the &6Pilgrim Berth&r over your bunk is locked until your story has ended. Then it is yours: your own crew patch, and Marian Colony's copy of the flight log with a page added for how it ended.",
                        "",
                        "&7Lost the log? The berth prints another.&r")
                .event("berth_claimed", "Open your berth after an ending")
                .give("ad_astra:ice_shard", 8).xp(300);

        c.quest("keepsake", 8, -3.5).title("Something From Earth").icon("minecraft:poppy").optional().after("told")
                .subtitle("Not for the vault")
                .todo("Optional. After any ending, hold a Wall Monitor, a named name tag, a Concord Bell, a Hexium Shard, a crew patch or a flower and right-click the Delivery Hatch.")
                .desc("After an ending, bring Noor something back. Hold it and use the delivery hatch, and it goes to her side of the glass, not to the vault's lots.",
                        "",
                        "She'll take one of each: a &6Wall Monitor&r from STEWARD's halls, a &6name tag&r for a Restless that remembered its name, a &6Concord Bell&r, a &6Hexium shard&r, a &6crew patch&r, or a flower from Earth.",
                        "",
                        "&7Optional, and any ending. Once the colony has gone, the vault files it for their return.&r")
                .event("keepsake_delivered", "Bring Noor a keepsake from Earth")
                .give("ad_astra:fuel_bucket", 1).xp(300);
        return c;
    }
}

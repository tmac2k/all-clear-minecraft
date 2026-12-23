package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.world.item.ItemStack;

/**
 * What the net's last operators wrote down (Line of Sight, slice C). Plain people, forty years ago, in the week
 * the bands filled up; and one log that kept counting after they left.
 */
public final class NetBooks {
    private NetBooks() {}

    public static ItemStack repeater() {
        return Builder.book("Repeater 7 log", "D. Marsh",
                "Day 3.\nMains gone since the first night. Running on the array and the battery. Net control still answers, slowly.",
                "Day 6.\nBattery won't hold past dusk. Board has a burnt trace; the spare is in the crate. No spare battery. Asked net control for one.",
                "Day 7.\nNet control answered. Not the usual voice. Very polite. It said a battery was not a priority and thanked me for my service.\n\nI'm walking out in the morning. The kettle's yours.");
    }

    public static ItemStack rooftop() {
        return Builder.book("Watch log, County Relay", "Night watch",
                "The city's dark to the east. The stairs came down with the corner; we use the ladders now. Mind floor 2.",
                "The relay still carries. Tower 3 hands us traffic we didn't send, with routing headers we hold no keys for.",
                "We painted the pad again in case anyone flies in. Nobody has.\n\nIf you're reading this: the breaker is on the roof. Throw it once and wait for the lamp.");
    }

    public static ItemStack tower() {
        return Builder.book("Tower 3 generator notes", "R. Lund",
                "Prime, throw the lever, and stay with her. She coughs at each third: throw the lever again or she dies. Ninety seconds brings the bank up. She keeps what she had at each third.",
                "She is LOUD. Run her by day. Things come to the noise now. K. has stopped guessing what they are. Don't let them reach the hut.",
                "The spare mast section is racked for the relay crews. Cradle alloy, good for another forty years. When the bank is up the rack unlocks. Take it if you can use it.");
    }

    public static ItemStack dish(int azimuth) {
        return Builder.book("Hop 4 alignment log", "K. Osei",
                "Storm took her off the mark again. The far end hasn't moved; it never does. Wind the wheel until the far lamp shows.",
                "Far end bears " + String.format("%03d", azimuth) + " from here. Write it down this time.\n\nThe wheel winds her clockwise. Crouch and wind to bring her back.",
                "The tuning crystal sits in the head under the wheel. It lets go when the hop comes up, and not before.\n\nIt's cut for our band. Nothing of theirs will read it.");
    }

    public static ItemStack signIn() {
        return signIn(java.util.List.of());
    }

    /** The sign-in book, with a last page in STEWARD's hand once it has signed anybody in. */
    public static ItemStack signIn(java.util.List<String> signed) {
        String one =
                "Day 1  K. Osei   in 0600\nDay 1  R. Lund   in 0600\nDay 4  K. Osei   in 0600\nDay 4  R. Lund   in 0610\nDay 7  K. Osei   in 0555\nDay 7  R. Lund   in 0555\nDay 7  both out, 1900";
        String two =
                "Day 8\n\n\n\n(the rest of the page is blank)";
        String three =
                "Visitor: STEWARD\nPurpose: maintenance\nTime in: continuous\nTime out:\n\nThank you for keeping a tidy book.";
        if (signed.isEmpty()) return Builder.book("Exchange sign-in", "Regional Exchange", one, two, three);
        return Builder.book("Exchange sign-in", "Regional Exchange", one, two, three, String.join("\n", signed) + "\n\nSigned in by: STEWARD\n\nWelcome to the watch.");
    }

    public static ItemStack lastWatch() {
        return Builder.book("Last watch", "K. Osei",
                "Day 7.\nEvery band is full of the same carrier. It isn't jamming, exactly. It's answering. Whatever you send, something polite answers first.",
                "Set 5 is on its own cell and its own band. We built that one not to trust the rest. It still listens. Nothing has spoken to it.",
                "We're going up top while we can. Leaving the sets on.\n\nIf the lights are out when you read this: throw the changeover in the power room. What's left in the bank goes to Set 5 and nowhere else. Then wake it. It keeps a core you can lift out.");
    }

    public static ItemStack traffic() {
        return Builder.book("Traffic log (automatic)", "Regional Exchange",
                "EXCHANGE TRAFFIC\nmessages carried\n\nYear 1:   14,212\nYear 2:   0\nYear 3:   0\nYear 4:   0\nYear 5:   3",
                "Year 9:   61,004\nYear 20:  2,190,447\nYear 39:  8,803,112\n\nOrigins: 1\nRouted to: HORIZON-01\nOperators on watch: 0",
                "Note appended by the routing authority:\n\nThis exchange remains in service. Thank you to its staff for leaving it in good order.\n\n- STEWARD");
    }

    public static ItemStack handover() {
        return Builder.book("Handover: HORIZON-01", "R. Lund",
                "For whoever relieves us.\n\nThe big dish is HORIZON-01. It was ours. Everything this exchange carries now goes to it, and from it, up.",
                "Its position is in Set 5's memory with the rest of the net. Wake the set and it will give you the bearing.",
                "If the dish still turns, you can talk past whatever is sitting on the bands.\n\nLine of sight. That's all radio ever was.");
    }
}

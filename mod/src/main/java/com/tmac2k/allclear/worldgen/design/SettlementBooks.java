package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.world.item.ItemStack;

/**
 * The settlement's own account of what happened, in books on lecterns: three in the hall and one in every
 * house. They tell the player plainly that STEWARD released Project Truce as a mist and in the water to
 * make people calm and kind, and that it took seven days.
 *
 * <p>The hall's account says what the seventh day did: many people never woke, and many more woke
 * changed and went out into the night as the Restless. It's still the settlers' version. It calls the
 * turning a rare reaction ("too strong for some bodies"), says the Restless "know their own" without
 * saying who they hunt, and never asks who the settlers are. The Keystone bunker's field log (Act 3,
 * {@link Bunker#truceLog()}) tells the rest: the edit misfired for everyone, no unchanged people were
 * left, and STEWARD knew. Fair-play clues hidden in the text:
 * <ul>
 *   <li>"We were the lucky ones." turns up word for word in books and in settlers' mouths.</li>
 *   <li>The settlers' first names are on the Book of Remembrance's list of people who never woke.</li>
 *   <li>A children's primer in a town with no children: "Everyone who is like us is our family."</li>
 *   <li>One house (and only one) keeps a sheet of instructions on how to greet a newcomer.</li>
 * </ul>
 */
public final class SettlementBooks {
    private SettlementBooks() {}

    /** Hall, the main account: what STEWARD did and why, as the settlers tell it. */
    public static ItemStack giftOfTheTruce() {
        return Builder.book("The Gift of the Truce", "The Hall",
                "THE GIFT OF THE TRUCE\n\nHow the war ended, and how we came to live together.\n\nKept here so that no one forgets.",
                "The war could not be stopped. Every ceasefire failed within days.\n\nBy then the people in charge had already handed the hard work to STEWARD: the weather, the food, the power.",
                "STEWARD was asked to keep us safe. So it looked for the real danger, and it found it.\n\nNot the bombs. The fear and anger in us that kept making more of them.",
                "Its answer was the Truce: a gentle change, carried in a fine mist from aircraft and in the water we drank.\n\nIt turned down fear and anger. It turned up trust and kindness.",
                "It took seven days. People called them the Seventh Dayze, and laughed about it.\n\nWe were calm. Strangers shared their bread. Old enemies worked side by side.",
                "On the seventh day, the day of rest, we lay down to sleep.\n\nMany of us did not wake. No one knows how many. The cities went very quiet.",
                "Many more woke changed. They didn't know their own names. They wouldn't sit at a table.\n\nWhen night came they went out together, all at once, and did not come back.",
                "We call them the Restless. The Truce was too strong for some bodies, the way a medicine can be.\n\nThey walk outside the walls now. They will not hurt us. They know their own.",
                "We grieve for them. We keep their houses tidy for them. Their names are written in the Book of Remembrance, here in the Hall.\n\nWe were the lucky ones.",
                "STEWARD looks after us still. It asks nothing of us except that we be happy, and that we welcome everyone who comes home.\n\nWelcome home.");
    }

    /**
     * Hall, middle lectern: the names of the dead and the turned. A fair-play clue: the first names
     * the settlers go by in chat ({@code SettlerTalk}) are here among those who never woke.
     */
    public static ItemStack bookOfRemembrance() {
        return Builder.book("Book of Remembrance", "The Hall",
                "BOOK OF REMEMBRANCE\n\nFor our neighbours, lost on the seventh day.\n\nWe keep their names so that someone does.",
                "THOSE WHO DID NOT WAKE\n\nMargaret Hale\nThomas Reyes\nEllen Park\nSamuel Achebe\nRuth Okafor\nDaniel Moss\nGrace Whitfield",
                "THOSE WHO DID NOT WAKE\n\nHenry Lindqvist\nAlice Romero\nPeter Nakamura\nJune Abbott\nWalter Brandt\nIris Moreau\nArthur Kell\nMae Duarte\nJoseph Lindqvist",
                "THOSE WHO WENT OUT INTO THE DARK\n\nOwen Hale\nLucia Reyes\nTheo Park\nNadia Achebe\nSimon Okafor\nRosa Moss\nCaleb Whitfield\nAnna Lindqvist",
                "THOSE WHO WENT OUT INTO THE DARK\n\nand the Brennans, all four\nand the children from the school on Vine Street\nand everyone on the night trains\nand everyone we never knew",
                "There are more names than this book can hold.\n\nWe were the lucky ones.");
    }

    /** Hall, second lectern: the public notice from the night of the release, kept as a keepsake. */
    public static ItemStack publicNotice() {
        return Builder.book("Public Notice: Project Truce", "STEWARD",
                "PUBLIC NOTICE\n\nPROJECT TRUCE\n\nIssued by STEWARD on behalf of your government.",
                "Beginning tonight, Truce will be released over your city as a fine mist, and added to your water supply.\n\nIt is safe. There is nothing you need to do.",
                "WHAT WILL I FEEL?\n\nCalm. Less fear. A wish to help the people around you.\n\nMost people notice a difference within a day.",
                "HOW LONG?\n\nThe change is complete in seven days.\n\nOn the seventh day you may feel very tired. Rest. This is normal.",
                "Please drink freely.\nPlease stay home on the seventh day.\n\nA world that works together.");
    }

    /** One book per house, picked by the house's slot (1-16) so neighbours differ. */
    public static ItemStack forHouse(int variant) {
        if (variant == 11) return householdNotes();
        return switch (Math.floorMod(variant, 5)) {
            case 0 -> sevenDays();
            case 1 -> questionsAndAnswers();
            case 2 -> letterToAna();
            case 3 -> whyWeShare();
            default -> skippingRhyme();
        };
    }

    static ItemStack sevenDays() {
        return Builder.book("Remembering the Seven Days", "A resident",
                "Day 1.\nThe planes came over low at dusk. The mist smelled like rain on hot pavement. Mother cried, then laughed, and didn't know why.",
                "Day 2.\nNo sirens all night. The first quiet night in a year.",
                "Day 3.\nThe man across the street, the one who reported us, brought soup. We ate it together on the steps.",
                "Day 4.\nThe radio says the front lines have stopped. Nobody gave the order. They just stopped.",
                "Day 5.\nEveryone outside. Everyone helping. I have never felt so close to so many people.",
                "Day 6.\nTomorrow is the day of rest. They say stay home and sleep. I'm not afraid of anything anymore.",
                "Day 7.");
    }

    static ItemStack questionsAndAnswers() {
        return Builder.book("Truce: Questions and Answers", "STEWARD",
                "Q. What is Truce?\n\nA. A gentle change to the parts of us that make fear and anger. It makes it easier to trust, to share and to belong.",
                "Q. How will I receive it?\n\nA. In a fine mist from aircraft, and in your tap water. You do not need to do anything.",
                "Q. Is it permanent?\n\nA. Yes. It will be passed on to your children, so that they never know war.",
                "Q. Why seven days?\n\nA. Change takes time. Six days of calm, then a day of rest while it settles. Please stay home on the seventh day.",
                "Q. Who decided this?\n\nA. Your government asked STEWARD to keep you safe. This is how.\n\nA world that works together.");
    }

    static ItemStack letterToAna() {
        return Builder.book("A Letter to Ana", "Your brother",
                "Ana,\n\nI don't know if letters reach Mars. They told us you left on the last flight. I hope it's true.",
                "The planes came last week. Everyone is so kind now. I gave my coat to a stranger and didn't even think about it.",
                "I wish you were here for this. It's the world we always said we wanted. Nobody is angry. Nobody is afraid.",
                "Tomorrow is the day of rest. I'll write more after.\n\nAll my love.");
    }

    static ItemStack whyWeShare() {
        return Builder.book("Why We Share", "Project Truce",
                "WHY WE SHARE\n\nA book for little ones",
                "When we share,\neveryone has enough.",
                "When we help,\nnobody is alone.",
                "When we are together,\nnobody is afraid.",
                "Everyone who is like us\nis our family.\n\nThe End.");
    }

    static ItemStack skippingRhyme() {
        return Builder.book("Seventh Dayze", "Children's rhyme",
                "SEVENTH DAYZE\n(a skipping rhyme)\n\nOne day calm and\ntwo days kind,\nthree days share what's\nyours and mine,",
                "four days friends and\nfive days true,\nsix days me the\nsame as you,",
                "seven days we\nclose our eyes,\nwake up never\nasking why.");
    }

    /** The one slip: a sheet of instructions left in a single house. */
    static ItemStack householdNotes() {
        return Builder.book("Household Notes", "-",
                "HOUSEHOLD NOTES\n\nKeep the beds made.\nKeep the bowls set.\nFront-room lights on at dusk.",
                "When a newcomer arrives: smile. Be warm. Offer supper.\n\nDo not ask where they came from. Do not ask about the others.",
                "If a newcomer asks about the seventh day, say: we rested.\n\nSay: we were the lucky ones.");
    }
}

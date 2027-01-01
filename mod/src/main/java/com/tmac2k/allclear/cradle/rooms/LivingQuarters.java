package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.worldgen.Builder;

/** T8, Living Quarters. Its card is in docs/cradle/rooms.md. */
public final class LivingQuarters {
    public static final CradleSpec SPEC = new CradleSpec();

    private LivingQuarters() {}

    public static void build(Builder b, CradlePlan.Card card) {
        CradleRooms.grey(b, card);
    }
}

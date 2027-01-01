package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.worldgen.Builder;

/** C2, Lake Cavern. Its card is in docs/cradle/rooms.md. */
public final class LakeCavern {
    public static final CradleSpec SPEC = new CradleSpec();

    private LakeCavern() {}

    public static void build(Builder b, CradlePlan.Card card) {
        CradleRooms.grey(b, card);
    }
}

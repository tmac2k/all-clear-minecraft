package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.worldgen.Builder;

/** W6, Fluids Plant. Its card is in docs/cradle/rooms.md. */
public final class FluidsPlant {
    public static final CradleSpec SPEC = new CradleSpec();

    private FluidsPlant() {}

    public static void build(Builder b, CradlePlan.Card card) {
        CradleRooms.grey(b, card);
    }
}

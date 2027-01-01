package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.worldgen.Builder;

/** H4, Turbine Hall. Its card is in docs/cradle/rooms.md. */
public final class TurbineHall {
    public static final CradleSpec SPEC = new CradleSpec();

    private TurbineHall() {}

    public static void build(Builder b, CradlePlan.Card card) {
        CradleRooms.grey(b, card);
    }
}

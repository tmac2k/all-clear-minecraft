package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.worldgen.Builder;

/** C4, Builder Cavern and pit. Its card is in docs/cradle/rooms.md. */
public final class BuilderCavern {
    public static final CradleSpec SPEC = new CradleSpec();

    private BuilderCavern() {}

    public static void build(Builder b, CradlePlan.Card card) {
        CradleRooms.grey(b, card);
    }
}

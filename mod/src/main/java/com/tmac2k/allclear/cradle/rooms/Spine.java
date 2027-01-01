package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.worldgen.Builder;

/** P1, The Spine. Its card is in docs/cradle/rooms.md. */
public final class Spine {
    public static final CradleSpec SPEC = new CradleSpec();

    private Spine() {}

    public static void build(Builder b, CradlePlan.Card card) {
        CradleRooms.grey(b, card);
    }
}

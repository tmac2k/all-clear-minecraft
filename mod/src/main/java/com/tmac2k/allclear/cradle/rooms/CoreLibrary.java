package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.worldgen.Builder;

/** T6, Core Library. Its card is in docs/cradle/rooms.md. */
public final class CoreLibrary {
    private CoreLibrary() {}

    public static void build(Builder b, CradlePlan.Card card) {
        CradleRooms.grey(b, card);
    }
}

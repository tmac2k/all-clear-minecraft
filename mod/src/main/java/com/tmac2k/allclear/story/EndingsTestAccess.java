package com.tmac2k.allclear.story;

import net.minecraft.server.level.ServerPlayer;

/** Game-test hooks into the endings. */
public final class EndingsTestAccess {
    private EndingsTestAccess() {}

    public static boolean canChoose(ServerPlayer p, String ending) {
        return Endings.canChoose(p, ending);
    }
}

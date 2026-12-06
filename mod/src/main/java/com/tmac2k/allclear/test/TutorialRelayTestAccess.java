package com.tmac2k.allclear.test;

import com.tmac2k.allclear.story.Monolith.Vault;
import com.tmac2k.allclear.story.TutorialRelay;
import net.minecraft.core.BlockPos;

/** World positions of the hex hall relay's parts, for the tests. */
final class TutorialRelayTestAccess {
    private TutorialRelayTestAccess() {}

    static BlockPos low(Vault v) { return TutorialRelay.pos(v, "low"); }
    static BlockPos high(Vault v) { return TutorialRelay.pos(v, "high"); }
    static BlockPos door(Vault v) { return TutorialRelay.pos(v, "door"); }
    static BlockPos chest(Vault v) { return TutorialRelay.pos(v, "chest"); }
}

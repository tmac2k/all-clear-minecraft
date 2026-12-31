package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cradle.CradlePlan;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** CRADLE-01's measurements hold together. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class CradlePlanGameTests {
    private CradlePlanGameTests() {}

    @GameTest(template = "platform")
    public static void cradle_plan_fits(GameTestHelper h) {
        var bad = CradlePlan.problems();
        h.assertTrue(bad.isEmpty(), bad.size() + " problems in the lab's plan: " + String.join("; ", bad.subList(0, Math.min(6, bad.size()))));
        h.succeed();
    }
}

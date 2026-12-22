package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.worldgen.SpawnClearing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Which structures may start near the lander ({@link SpawnClearing}). */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class SpawnClearingGameTests {
    private SpawnClearingGameTests() {}

    @GameTest(template = "platform", batch = "worldgen")
    public static void nobodyLivesByTheLander(GameTestHelper h) {
        check(h, BuiltinStructures.VILLAGE_PLAINS, 0, true);
        check(h, BuiltinStructures.VILLAGE_TAIGA, 900, true);
        check(h, BuiltinStructures.VILLAGE_PLAINS, 1100, false);
        // Other surface buildings only have to stay out of the clearing.
        check(h, BuiltinStructures.IGLOO, 100, true);
        check(h, BuiltinStructures.IGLOO, 300, false);
        // Underground, and our own, aren't touched.
        check(h, BuiltinStructures.MINESHAFT, 0, false);
        for (String ours : new String[] {"crash_site", "ruins", "settlement"})
            check(h, ResourceKey.create(Registries.STRUCTURE, AllClear.id(ours)), 0, false);
        h.succeed();
    }

    private static void check(GameTestHelper h, ResourceKey<Structure> key, int blocksAway, boolean refused) {
        Holder<Structure> s = h.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(key);
        BlockPos crash = new BlockPos(-408, 0, 8);
        h.assertTrue(SpawnClearing.refuses(s, crash, new ChunkPos(crash.east(blocksAway))) == refused,
                key.location() + " " + blocksAway + " blocks from the lander should be " + (refused ? "refused" : "allowed"));
    }
}

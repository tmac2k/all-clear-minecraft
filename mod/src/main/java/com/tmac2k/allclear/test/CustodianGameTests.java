package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.CustodianEntity;
import com.tmac2k.allclear.story.Keystone;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The bunker's guard stays with the story until a player kills it. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class CustodianGameTests {
    private CustodianGameTests() {}

    @GameTest(template = "platform", batch = "custodian_guard", timeoutTicks = 100)
    public static void custodianStaysUntilAPlayerKillsIt(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, Blocks.STONE);
            for (int y = 2; y <= 5; y++) h.setBlock(x, y, z, Blocks.AIR);
        }
        var level = h.getLevel();
        AllClearState state = AllClearState.get(level);
        BlockPos home = h.absolutePos(new BlockPos(4, 2, 4));
        BoundingBox bunker = BoundingBox.fromCorners(h.absolutePos(new BlockPos(1, 1, 1)), h.absolutePos(new BlockPos(11, 8, 11)));
        for (var other : level.getEntitiesOfClass(CustodianEntity.class, AABB.of(bunker).inflate(200))) other.discard();
        state.forgetOnce(Keystone.CUSTODIAN_DOWN);
        state.setCustodian(null);
        try {
            CustodianEntity first = Keystone.guard(level, home, bunker);
            h.assertTrue(first != null && first.blockPosition().equals(home), "it wakes at its post");
            h.assertTrue(Keystone.guard(level, home, bunker) == first, "a second visit finds the same one");

            first.teleportTo(home.getX() + 30.5, home.getY() + 9, home.getZ() + 0.5);
            h.assertTrue(Keystone.guard(level, home, bunker) == first && first.blockPosition().equals(home), "strayed, it is brought back");

            first.discard();
            CustodianEntity second = Keystone.guard(level, home, bunker);
            h.assertTrue(second != null && second != first && second.isAlive(), "gone, it wakes again");

            second.kill();
            h.assertTrue(!state.has(Keystone.CUSTODIAN_DOWN), "a death no player caused doesn't end it");
            second.discard();
            CustodianEntity third = Keystone.guard(level, home, bunker);
            h.assertTrue(third != null && third != second, "so it wakes again");

            var player = h.makeMockServerPlayerInLevel();
            player.setGameMode(GameType.SURVIVAL);
            third.hurt(level.damageSources().playerAttack(player), 10000F);
            level.getServer().getPlayerList().remove(player);
            h.assertTrue(state.has(Keystone.CUSTODIAN_DOWN), "a player's kill is remembered");
            third.discard();
            h.assertTrue(Keystone.guard(level, home, bunker) == null, "and it never comes back");
            h.succeed();
        } finally {
            state.forgetOnce(Keystone.CUSTODIAN_DOWN);
            state.setCustodian(null);
        }
    }
}

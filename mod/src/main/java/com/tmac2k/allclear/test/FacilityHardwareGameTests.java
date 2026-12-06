package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RelayBreakerBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.story.Monolith.Vault;
import com.tmac2k.allclear.story.TutorialRelay;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Facility's rooms (build spec step 7): the hex hall's damaged relay teaches the fight, and its locker holds. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class FacilityHardwareGameTests {
    private static final String PLATFORM = "platform";

    private FacilityHardwareGameTests() {}

    /** One breaker alone does nothing to the locker; the second (low and high, in either order) opens it. */
    @GameTest(template = PLATFORM, batch = "hex_relay", timeoutTicks = 60)
    public static void hexRelayOpensTheLockerWhenBothAreCut(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Vault v = new Vault(new BlockPos(18400, 120, 16000), Rotation.CLOCKWISE_90);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        try {
            TutorialRelay.install(level, v);
            BlockPos low = TutorialRelayTestAccess.low(v), high = TutorialRelayTestAccess.high(v), door = TutorialRelayTestAccess.door(v);
            h.assertTrue(level.getBlockState(low).getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.OPEN, "the low breaker starts open");
            h.assertFalse(level.getBlockState(door).isAir() || level.getBlockState(door.above()).isAir(), "the locker starts sealed");
            h.assertTrue(level.getBlockState(TutorialRelayTestAccess.chest(v)).is(Blocks.CHEST), "the locker holds a chest");
            h.assertTrue(TutorialRelay.strike(p, v, high), "the high breaker is the hall's");
            h.assertTrue(level.getBlockState(high).getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.TRIPPED, "the high breaker trips");
            h.assertFalse(level.getBlockState(door).isAir(), "one breaker leaves the locker sealed");
            h.assertFalse(TutorialRelay.strike(p, v, low.east(5)), "a cell that isn't a breaker isn't the relay");
            h.assertTrue(TutorialRelay.strike(p, v, low), "the low breaker is the hall's");
            h.assertTrue(level.getBlockState(door).isAir() && level.getBlockState(door.above()).isAir(), "both cut: the door opens");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }
}

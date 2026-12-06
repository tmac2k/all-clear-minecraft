package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.ai.facsimile.SentryWatchGoal;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.story.FacilityLife;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** STEWARD's facility watching back: its watchers ring when you linger, and only its own screens are terminals. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class FacilityWatchGameTests {
    private static final String PLATFORM = "platform";

    private FacilityWatchGameTests() {}

    /** Only the facility's own screens read as terminals; a monitor a player put anywhere else doesn't. */
    @GameTest(template = PLATFORM, batch = "facility_terminal_cells")
    public static void onlyTheFacilitysOwnScreensAreTerminals(GameTestHelper h) {
        for (var t : FacilityLife.TERMINALS)
            h.assertTrue(FacilityLife.isTerminal(new BlockPos(t.x(), t.y(), t.z())), "terminal " + t + " not recognised");
        for (int[] m : FacilityLife.MAP_SCREENS) {
            h.assertTrue(FacilityLife.isTerminal(new BlockPos(m[0], m[1], m[2])), "map screen not a terminal");
            h.assertTrue(FacilityLife.zone(new BlockPos(m[0], m[1], m[2])).equals("map"), "map screen at " + m[0] + "," + m[2] + " isn't in the map room");
        }
        h.assertTrue(!FacilityLife.isTerminal(new BlockPos(0, 2, -20)), "a corridor cell reads as a terminal");
        h.assertTrue(!FacilityLife.isTerminal(new BlockPos(14, 3, -25)), "the cell above a terminal reads as one");
        h.succeed();
    }

    /** H1: stand close in a watcher's sight for three seconds and it rings, calls two figures and comes for you. */
    @GameTest(template = PLATFORM, batch = "sentry_stare", timeoutTicks = 300)
    public static void lingeringByAWatcherRaisesTheAlarm(GameTestHelper h) {
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) for (int y = 1; y <= 4; y++) h.setBlock(x, y, z, Blocks.AIR);
        FacsimileEntity s = h.spawn(ModEntities.FACSIMILE.get(), 6, 1, 6);
        s.setYRot(0F);
        s.setVariant(FacsimileEntity.Variant.ANDROID);
        s.setRole(FacsimileEntity.Role.SENTRY);
        s.setHome(s.blockPosition());
        s.setWatcher(true);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 abs = h.absoluteVec(new Vec3(6.5, 1, 9.5));   // three blocks off, in plain view
        p.moveTo(abs.x, abs.y, abs.z, 180F, 0F);
        // The test is about the alarm, not the fight that follows (still a fair target: not invulnerable).
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 600, 4));
        h.runAfterDelay(30, () -> h.assertTrue(!s.isAlerted(), "rang before three seconds were up"));
        h.runAfterDelay(SentryWatchGoal.STARE_TICKS, () -> h.succeedWhen(() -> {
            h.assertTrue(s.isAlerted(), "a player lingering three blocks off never set the watcher off");
            var called = h.getLevel().getEntitiesOfClass(FacsimileEntity.class, s.getBoundingBox().inflate(16),
                    f -> f.getPersistentData().getBoolean(SentryWatchGoal.CALLED_TAG));
            h.assertTrue(called.size() == 2, "expected two figures called, got " + called.size());
            for (FacsimileEntity f : called)
                h.assertTrue(f.getRole() == FacsimileEntity.Role.SQUAD && f.getTarget() == p, "a called figure isn't hunting the player");
            called.forEach(FacsimileEntity::discard);
            h.getLevel().getServer().getPlayerList().remove(p);
        }));
    }
}

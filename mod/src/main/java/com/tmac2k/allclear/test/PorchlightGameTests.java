package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.sky.Ship;
import com.tmac2k.allclear.worldgen.design.Porchlight;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Game tests for the Porchlight (Line of Sight, slice A). The ship's rules read one saved site, so each test is
 * its own batch and puts the ship where it wants it, high over its own platform.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class PorchlightGameTests {
    private static final String PLATFORM = "platform";

    private PorchlightGameTests() {}

    private static BlockPos site;

    /** The ship over this test's platform, drawn in full. */
    private static BlockPos ship(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        // One spot for every test, well off the test grid: the design never writes air, so two ships drawn near each
        // other would run together, and a ship parked over another test's platform would be that test's sky.
        if (site == null) site = new BlockPos(at.getX() & ~15, Ship.BASE_Y, (at.getZ() + 4000) & ~15);
        BlockPos origin = site;
        Ship.place(level, origin);
        Ship.drawNow(level);
        forceShip(level, origin, true);
        return origin;
    }

    /** Keeps the ship's chunks loaded for the test: a mock player holds no chunk tickets. */
    private static void forceShip(ServerLevel level, BlockPos o, boolean on) {
        for (int cx = (o.getX() + Porchlight.MIN_X) >> 4; cx <= (o.getX() + Porchlight.MAX_X) >> 4; cx++)
            for (int cz = (o.getZ() + Porchlight.MIN_Z) >> 4; cz <= (o.getZ() + Porchlight.MAX_Z) >> 4; cz++) level.setChunkForced(cx, cz, on);
    }

    private static BlockState at(GameTestHelper h, BlockPos origin, int x, int y, int z) {
        return h.getLevel().getBlockState(origin.offset(x, y, z));
    }

    private static ServerPlayer crew(GameTestHelper h, BlockPos origin, int x, int y, int z, boolean radio) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        if (radio) p.getInventory().add(new ItemStack(ModBlocks.RADIO.get()));
        p.teleportTo(h.getLevel(), origin.getX() + x + 0.5, origin.getY() + y, origin.getZ() + z + 0.5, 0F, 0F);
        return p;
    }

    private static void done(GameTestHelper h, ServerPlayer... players) {
        for (ServerPlayer p : players) h.getLevel().getServer().getPlayerList().remove(p);
        BlockPos o = Ship.Data.get(h.getLevel().getServer()).origin();
        if (o != null) forceShip(h.getLevel(), o, false);
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "porchlight_hull", timeoutTicks = 400)
    public static void hullIsSealedAndAsleep(GameTestHelper h) {
        BlockPos o = ship(h);
        h.assertTrue(!at(h, o, 0, 0, 0).isAir(), "the keel is plated");
        h.assertTrue(!at(h, o, 0, Porchlight.TOP, 0).isAir(), "the roof is plated");
        h.assertTrue(at(h, o, Porchlight.X1, 20, 0).isAir(), "the hangar mouth is open");
        h.assertTrue(!at(h, o, Porchlight.X1, 20, Porchlight.MOUTH_Z1 + 3).isAir(), "the bow is plated beside the mouth");
        h.assertTrue(at(h, o, 100, 20, 0).isAir(), "the hangar is one open room");
        h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "the outer hatch is shut");
        h.assertTrue(at(h, o, Porchlight.INNER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "the inner hatch is shut");
        h.assertTrue(at(h, o, 67, Porchlight.DECK1 + 2, 0).isAir(), "the airlock chamber is hollow");
        h.assertTrue(at(h, o, 60, Porchlight.DECK2 - 1, 0) == Porchlight.UNLIT, "the corridor lights are dark before anyone comes");
        h.assertTrue(at(h, o, 120, Porchlight.MAX_Y, 0) == Porchlight.LIT, "the mast beacon is always lit");
        h.assertTrue(at(h, o, 63, 6, -6).is(Blocks.LADDER), "a ladder joins the decks");
        h.assertTrue(at(h, o, 13, Porchlight.DECK2 + 4, Porchlight.Z1 - 1).is(Blocks.OAK_WALL_SIGN), "each bunk has a name over it");
        // A sealed room: the door of the bay aft of the arrival rooms is a dark plate, not an opening.
        h.assertTrue(!at(h, o, -16, Porchlight.DECK2 + 2, -4).isAir(), "rooms whose deck sleeps are shut");
        h.assertTrue(at(h, o, 32, Porchlight.DECK2 + 2, -4).isAir(), "the commons door stands open, was " + at(h, o, 32, Porchlight.DECK2 + 2, -4));
        done(h);
    }

    @GameTest(template = PLATFORM, batch = "porchlight_wake", timeoutTicks = 600)
    public static void aKnownSuitWakesTheShip(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerPlayer p = crew(h, o, 130, Porchlight.DECK1 + 1, 0, true);
        Ship.Data d = Ship.Data.get(h.getLevel().getServer());
        h.runAfterDelay(30, () -> {
            h.assertTrue(d.stage() >= 1, "landing in the hangar starts the wake");
            h.assertTrue(at(h, o, 138, Porchlight.TOP - 1, 6) == Porchlight.LIT, "the lights by the mouth come on first");
        });
        h.runAfterDelay(260, () -> {
            h.assertTrue(d.stage() == Porchlight.AWAKE, "the wake runs to the end, was " + d.stage());
            h.assertTrue(at(h, o, 78, Porchlight.TOP - 1, 6) == Porchlight.LIT, "the hangar is lit to the back");
            h.assertTrue(at(h, o, 60, Porchlight.DECK2 - 1, 0) == Porchlight.LIT, "the corridor is lit");
            h.assertTrue(at(h, o, 11, Porchlight.DECK2 + 2, Porchlight.Z1 - 1) == Porchlight.LIT, "the first bunk's lamp is lit");
            h.assertTrue(at(h, o, 18, Porchlight.DECK2 + 2, Porchlight.Z1 - 1) == Porchlight.UNLIT, "the crew's lamps wait for the crew");
            // Walk to the airlock: the outer hatch opens for a known suit.
            p.teleportTo(h.getLevel(), o.getX() + 74.5, o.getY() + Porchlight.DECK1 + 1, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(280, () -> {
            h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0).isAir(), "the outer hatch opens");
            h.assertTrue(at(h, o, Porchlight.INNER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "the inner hatch stays shut");
            p.teleportTo(h.getLevel(), o.getX() + 66.5, o.getY() + Porchlight.DECK1 + 1, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(300, () -> {
            h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "the outer hatch shuts behind");
            h.assertTrue(at(h, o, Porchlight.INNER_X, Porchlight.HATCH_Y0, 0).isAir(), "the inner hatch opens");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "porchlight_stranger", timeoutTicks = 200)
    public static void anUnknownSuitStaysOutside(GameTestHelper h) {
        BlockPos o = ship(h);
        com.tmac2k.allclear.world.AllClearState state = com.tmac2k.allclear.world.AllClearState.get(h.getLevel());
        int chapter = state.getChapter();
        if (chapter >= 2) { h.succeed(); return; }   // a world past Wake knows every suit
        ServerPlayer p = crew(h, o, 74, Porchlight.DECK1 + 1, 0, false);
        h.runAfterDelay(40, () -> {
            h.assertTrue(Ship.Data.get(h.getLevel().getServer()).stage() == 0, "no radio: the ship stays asleep");
            h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "no radio: the hatch stays shut");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "porchlight_mobs", timeoutTicks = 200)
    public static void nothingHostileComesAboard(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        BlockPos deck = o.offset(100, Porchlight.DECK1 + 1, 0);
        Zombie z = EntityType.ZOMBIE.create(level);
        z.moveTo(deck.getX() + 0.5, deck.getY(), deck.getZ() + 0.5);
        level.addFreshEntity(z);
        h.assertTrue(level.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(deck).inflate(6)).isEmpty(), "a monster can't be put aboard");
        BlockPos roof = o.offset(0, Porchlight.TOP + 1, 0);
        h.assertTrue(EntityType.ZOMBIE.spawn(level, roof, MobSpawnType.EVENT) == null
                || level.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(roof).inflate(6)).isEmpty(), "nor on its roof");
        done(h);
    }
}

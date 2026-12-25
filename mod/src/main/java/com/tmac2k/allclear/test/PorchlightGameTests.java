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
        ServerLevel level = h.getLevel();
        h.assertTrue(!at(h, o, 0, 0, 0).isAir(), "the keel is plated");
        h.assertTrue(!at(h, o, 0, Porchlight.TOP, 0).isAir(), "the roof is plated");
        h.assertTrue(at(h, o, 0, 2, Porchlight.Z0).isAir() && !at(h, o, 0, 2, Porchlight.Z0 + 3).isAir(), "the long edges are cut back");
        h.assertTrue(at(h, o, Porchlight.X1, 20, 0).isAir(), "the hangar mouth is open");
        h.assertTrue(!at(h, o, Porchlight.X1, 20, Porchlight.MOUTH_Z1 + 3).isAir(), "the bow is plated beside the mouth");
        h.assertTrue(at(h, o, 100, 20, 0).isAir(), "the hangar is one open room");
        for (int x : new int[]{Porchlight.OUTER_X, Porchlight.INNER_X}) {
            BlockPos hatch = o.offset(x, Porchlight.HATCH_Y0, 0);
            h.assertTrue(level.getBlockState(hatch) == Porchlight.HATCH, "the hatch at " + x + " is shut");
            h.assertTrue(level.getBlockState(hatch).isCollisionShapeFullBlock(level, hatch), "a shut hatch is a whole block: nothing crawls through");
        }
        BlockPos deck = o.offset(40, Porchlight.DECK2, -10);
        h.assertTrue(level.getBlockState(deck).isCollisionShapeFullBlock(level, deck), "decks are whole blocks: the furniture stands on them");
        h.assertTrue(at(h, o, 67, Porchlight.DECK1 + 2, 0).isAir(), "the airlock chamber is hollow");
        h.assertTrue(at(h, o, 60, Porchlight.DECK2 - 1, 0) == Porchlight.UNLIT, "the corridor lights are dark before anyone comes");
        h.assertTrue(at(h, o, 120, Porchlight.MAX_Y, 0) == Porchlight.LIT, "the mast beacon is always lit");
        h.assertTrue(at(h, o, 75, Porchlight.DECK1 + 5, 0) == Porchlight.LIT, "and so is the lamp over the airlock door");
        h.assertTrue(at(h, o, 63, 6, -6).is(Blocks.LADDER), "a ladder joins the decks");
        h.assertTrue(at(h, o, 13, Porchlight.DECK2 + 4, Porchlight.Z1 - 1).is(Blocks.OAK_WALL_SIGN), "each bunk has a name over it");
        h.assertTrue(at(h, o, 38, Porchlight.DECK2 + 2, -16).is(Blocks.CAKE), "supper is laid");
        h.assertTrue(!at(h, o, -16, Porchlight.DECK2 + 2, -4).isAir(), "rooms whose deck sleeps are shut");
        h.assertTrue(!at(h, o, 8, Porchlight.DECK2 + 2, 0).isAir(), "the spine is shut aft of the arrival bay");
        h.assertTrue(at(h, o, 43, Porchlight.DECK2 + 2, -4).isAir(), "the commons door stands open");
        h.assertTrue(at(h, o, 43, Porchlight.DECK2 + 2, 12).isAir(), "and the way from the vestibule to the bunks");
        done(h);
    }

    @GameTest(template = PLATFORM, batch = "porchlight_wake", timeoutTicks = 600)
    public static void theShipWakesWhereYouWalk(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = crew(h, o, 130, Porchlight.DECK1 + 1, 0, true);
        Ship.Data d = Ship.Data.get(level.getServer());
        int lampX = Porchlight.BUNK_X0 - 2, lampY = Porchlight.DECK2 + 2, lampZ = Porchlight.Z1 - 1;
        h.runAfterDelay(40, () -> {
            h.assertTrue(d.stage() >= 1, "landing in the hangar starts the wake");
            h.assertTrue(at(h, o, 138, Porchlight.TOP - 1, 6) == Porchlight.LIT, "the lights by the mouth come on first");
        });
        h.runAfterDelay(150, () -> {
            h.assertTrue(d.stage() == 4, "the hangar lights, and then the ship waits for you: stage " + d.stage());
            h.assertTrue(at(h, o, 78, Porchlight.TOP - 1, 6) == Porchlight.LIT, "the hangar is lit to the back");
            h.assertTrue(at(h, o, 60, Porchlight.DECK2 - 1, 0) == Porchlight.UNLIT, "nothing past the airlock has come on");
            p.teleportTo(level, o.getX() + 74.5, o.getY() + Porchlight.DECK1 + 1, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(165, () -> {
            h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0).isAir(), "the outer hatch opens for a known suit");
            h.assertTrue(at(h, o, Porchlight.INNER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "the inner hatch stays shut");
            p.teleportTo(level, o.getX() + 67.5, o.getY() + Porchlight.DECK1 + 1, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(185, () -> {
            h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "the lock cycles: the outer hatch shuts behind");
            h.assertTrue(at(h, o, Porchlight.INNER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "and the inner one has not opened yet");
            h.assertTrue(d.stage() == 5, "the chamber's light is on: stage " + d.stage());
        });
        h.runAfterDelay(260, () -> {
            h.assertTrue(at(h, o, Porchlight.INNER_X, Porchlight.HATCH_Y0, 0).isAir(), "then the inner hatch opens");
            h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "with the outer one shut");
            p.teleportTo(level, o.getX() + 60.5, o.getY() + Porchlight.DECK1 + 1, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(275, () -> {
            h.assertTrue(d.stage() >= 6, "stepping through lights the corridor: stage " + d.stage());
            h.assertTrue(at(h, o, 60, Porchlight.DECK2 - 1, 0) == Porchlight.LIT, "the corridor is lit");
            h.assertTrue(com.tmac2k.allclear.story.Story.has(p, "porchlight_aboard"), "and you have been aboard");
            p.teleportTo(level, o.getX() + 14.5, o.getY() + Porchlight.DECK2 + 1, o.getZ() + 20.5, 0F, 0F);
        });
        h.runAfterDelay(300, () -> {
            h.assertTrue(d.stage() == 7, "the rooms are on, the lamp is not: stage " + d.stage());
            h.assertTrue(at(h, o, lampX, lampY, lampZ) == Porchlight.UNLIT, "your lamp waits until you have stood there a moment");
        });
        h.runAfterDelay(360, () -> {
            h.assertTrue(d.stage() == Porchlight.AWAKE, "the wake ends at your bunk: stage " + d.stage());
            h.assertTrue(at(h, o, lampX, lampY, lampZ) == Porchlight.LIT, "your lamp is lit");
            h.assertTrue(at(h, o, lampX + Porchlight.BUNK_STEP, lampY, lampZ) == Porchlight.UNLIT, "the crew's lamps wait for the crew");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "porchlight_stranger", timeoutTicks = 300)
    public static void anUnknownSuitStaysOutsideButIsNeverShutIn(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = crew(h, o, 74, Porchlight.DECK1 + 1, 0, false);
        h.runAfterDelay(40, () -> {
            h.assertTrue(Ship.Data.get(level.getServer()).stage() == 0, "no radio: the ship stays asleep");
            h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "no radio: the hatch stays shut");
            // However a stranger got into the chamber (walked in behind a crewmate), the way back out opens.
            p.teleportTo(level, o.getX() + 67.5, o.getY() + Porchlight.DECK1 + 1, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(130, () -> {
            h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0).isAir(), "a stranger in the chamber is let back out to the hangar");
            h.assertTrue(at(h, o, Porchlight.INNER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "and not into the ship");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "porchlight_mobs", timeoutTicks = 200)
    public static void nothingHostileComesAboard(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        BlockPos deck = o.offset(100, Porchlight.DECK1 + 1, 20);
        Zombie z = EntityType.ZOMBIE.create(level);
        z.moveTo(deck.getX() + 0.5, deck.getY(), deck.getZ() + 0.5);
        level.addFreshEntity(z);
        h.assertTrue(level.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(deck).inflate(6)).isEmpty(), "a monster can't be put aboard");
        BlockPos roof = o.offset(0, Porchlight.TOP + 3, 20);
        h.assertTrue(EntityType.ZOMBIE.spawn(level, roof, MobSpawnType.EVENT) == null
                || level.getEntitiesOfClass(Zombie.class, new net.minecraft.world.phys.AABB(roof).inflate(6)).isEmpty(), "nor on its roof");
        done(h);
    }

    @GameTest(template = PLATFORM, batch = "porchlight_hull_holds", timeoutTicks = 200)
    public static void theHullCannotBeQuarriedButTheFurnitureIsYours(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = crew(h, o, 40, Porchlight.DECK2 + 1, -10, true);
        BlockPos wall = o.offset(40, Porchlight.DECK2 + 2, Porchlight.Z0), hatch = o.offset(Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0);
        BlockPos cake = o.offset(38, Porchlight.DECK2 + 2, -16), light = o.offset(60, Porchlight.DECK2 - 1, 0);
        // Mock players are creative whatever their game mode says, so the rule is asked directly.
        h.assertTrue(Ship.isHull(level, wall), "the hull does not break");
        h.assertTrue(Ship.isHull(level, hatch), "nor a hatch");
        h.assertTrue(Ship.isHull(level, light), "nor a light fitting");
        h.assertTrue(!Ship.isHull(level, cake), "what is on the table is yours to take");
        BlockPos built = o.offset(40, Porchlight.DECK2 + 1, -8);
        level.setBlock(built, Blocks.COBBLESTONE.defaultBlockState(), 3);
        h.assertTrue(!Ship.isHull(level, built), "and what you build aboard you can take down");
        // A hatch cell somebody has filled with their own block is no longer the ship's.
        level.setBlock(hatch, Blocks.COBBLESTONE.defaultBlockState(), 3);
        h.assertTrue(!Ship.isHull(level, hatch), "a block you put in the doorway is yours");
        level.setBlock(hatch, Porchlight.HATCH, 3);
        done(h, p);
    }

    @GameTest(template = PLATFORM, batch = "porchlight_hands", timeoutTicks = 200)
    public static void theShipAnswersAHand(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = crew(h, o, 60, Porchlight.DECK1 + 1, 0, true);
        Ship.Data d = Ship.Data.get(level.getServer());
        int requestZ = (Porchlight.DECLINE_Z + Porchlight.ADMIT_Z) / 2;
        h.assertTrue(at(h, o, Porchlight.BOARD_X, Porchlight.BOARD_Y, Porchlight.BOARD_Z0).is(Blocks.OAK_WALL_SIGN), "the crew board faces the inner hatch");
        h.assertTrue(at(h, o, Porchlight.BOARD_X, Porchlight.BOARD_Y - 1, Porchlight.BOARD_Z0).is(Blocks.STONE_BUTTON), "with a button by SURVEY");
        h.runAfterDelay(15, () -> {
            h.assertTrue(at(h, o, Porchlight.BAYS[4], Porchlight.BOARD_Y + 1, Porchlight.BOARD_Z0) == Porchlight.UNLIT, "nobody has signed: the board is dark");
            h.assertTrue(at(h, o, Porchlight.INNER_X, Porchlight.ANSWER_Y + 2, requestZ) == Porchlight.LIT, "a request to board is waiting");
            Ship.sign(level, p, d);
            Ship.answer(level, p, d, true);
        });
        h.runAfterDelay(30, () -> {
            h.assertTrue(d.signed(), "signed aboard");
            h.assertTrue(at(h, o, Porchlight.BAYS[4], Porchlight.BOARD_Y + 1, Porchlight.BOARD_Z0) == Porchlight.LIT, "your lamp on the board is lit");
            h.assertTrue(at(h, o, Porchlight.BAYS[4], Porchlight.BOARD_Y + 1, Porchlight.BOARD_Z0 + 1) == Porchlight.UNLIT, "the other five are not");
            h.assertTrue(d.answeredDay() == level.getDayTime() / 24000L, "trying to admit it is still an answer: declined");
            h.assertTrue(at(h, o, Porchlight.INNER_X, Porchlight.ANSWER_Y + 2, requestZ) == Porchlight.UNLIT, "the request lamp goes out until tomorrow");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "porchlight_roof", timeoutTicks = 200)
    public static void standingOnTheHullIsNotAboard(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        // A stranger on the chamfered shoulder, outside the plating, and another on the roof.
        ServerPlayer shoulder = crew(h, o, 0, 32, Porchlight.Z0, false);
        ServerPlayer roof = crew(h, o, 0, Porchlight.TOP + 1, 0, false);
        h.runAfterDelay(60, () -> {
            h.assertFalse(Ship.aboard(shoulder), "the shoulder is outside");
            h.assertFalse(Ship.aboard(roof), "so is the roof");
            h.assertFalse(com.tmac2k.allclear.story.Story.has(shoulder, "porchlight_aboard"), "nobody boards by landing on it");
            h.assertTrue(Ship.Data.get(level.getServer()).stage() == 0, "and the ship sleeps on");
            h.assertTrue(at(h, o, Porchlight.OUTER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH && at(h, o, Porchlight.INNER_X, Porchlight.HATCH_Y0, 0) == Porchlight.HATCH, "both hatches shut");
            done(h, shoulder);
            done(h, roof);
        });
    }

    @GameTest(template = PLATFORM, batch = "porchlight_decks", timeoutTicks = 300)
    public static void aDeckOpensWithItsObjective(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = crew(h, o, 60, Porchlight.DECK1 + 1, 0, true);
        Ship.Data d = Ship.Data.get(level.getServer());
        int door = Porchlight.BAYS[2] + 24;
        h.assertTrue(at(h, o, Porchlight.BAYS[3], Porchlight.DECK1 + 2, 0) == Porchlight.door(Porchlight.DECK1 + 2), "the spine is sealed aft of the arrival bay");
        h.assertTrue(at(h, o, door, Porchlight.DECK1 + 2, -4) == Porchlight.door(Porchlight.DECK1 + 2), "and so is every room behind it");
        h.assertTrue(at(h, o, 34, Porchlight.DECK1 + 1, 4).is(ModBlocks.DOMEGLASS.get()), "a first issue of domeglass waits in the refuge");
        h.assertTrue(at(h, o, Porchlight.BAYS[2] + 9, Porchlight.DECK1 + 2, 12).is(ModBlocks.DOMEGLASS.get()), "the colony stock is behind the seal");
        h.runAfterDelay(10, () -> Ship.openDeck(level, d, 1));
        h.runAfterDelay(80, () -> {
            h.assertTrue(at(h, o, Porchlight.BAYS[3], Porchlight.DECK1 + 2, 0).isAir(), "objective one opens the spine door on deck 1");
            h.assertTrue(at(h, o, Porchlight.BAYS[3], Porchlight.DECK2 + 2, 0).isAir(), "and on deck 2");
            h.assertTrue(at(h, o, door, Porchlight.DECK1 + 2, -4).isAir(), "and the rooms off it");
            h.assertTrue(at(h, o, 0, Porchlight.DECK1 + 6, 0) == Porchlight.LIT, "its lights come on");
            h.assertTrue(at(h, o, Porchlight.BAYS[2], Porchlight.DECK1 + 2, 0) == Porchlight.door(Porchlight.DECK1 + 2), "the next bay stays shut");
            h.assertTrue(at(h, o, -48, Porchlight.DECK1 + 6, 0) == Porchlight.UNLIT, "and dark");
            h.assertFalse(Ship.isHull(level, o.offset(Porchlight.BAYS[3], Porchlight.DECK1 + 2, 0)), "an open doorway is nobody's hull");
            done(h, p);
        });
    }

    /** After the report the ship is worth the trip: rooms open on the way to the bunk, locked doors say why, the bunk pays. */
    @GameTest(template = PLATFORM, batch = "porchlight_bunk", timeoutTicks = 400)
    public static void theBunkIsWhatYouComeFor(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = crew(h, o, 60, Porchlight.DECK2 + 1, 5, true);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(com.tmac2k.allclear.registry.SurveySuit.HELMET.get()));
        com.tmac2k.allclear.story.Story.award(p, "wake");
        BlockPos one = o.offset(Porchlight.BAYS[3] + 1, Porchlight.DECK2 + 2, 1), two = o.offset(Porchlight.BAYS[2] + 1, Porchlight.DECK1 + 2, 1);
        BlockPos old = o.offset(Porchlight.BAYS[1], Porchlight.DECK1 + 1, 0);
        level.setBlock(old, Porchlight.SEAL, 3);
        h.runAfterDelay(90, () -> {
            h.assertTrue(level.getBlockState(one).is(Blocks.OAK_WALL_SIGN), "the locked door has a sign, got " + level.getBlockState(one));
            h.assertTrue(level.getBlockState(two).is(Blocks.OAK_WALL_SIGN), "and the next one aft");
            h.assertTrue(Ship.isHull(level, one), "which stays put");
            var card = com.tmac2k.allclear.story.Guidance.current(p);
            h.assertTrue(card.id().equals("ship_bunk") && card.target() != null, "aboard, the card is about the bunk, got " + card);
            h.assertTrue(card.target().pos().equals(o.offset(Porchlight.BUNK_X0, Porchlight.DECK2 + 1, Porchlight.Z1 - 2)), "on its deck the arrow is on the bunk, got " + card.target());
            for (int z : new int[]{-5, 4}) {
                p.teleportTo(level, o.getX() + 60.5, o.getY() + Porchlight.DECK1 + 1, o.getZ() + z + 0.5, 0F, 0F);
                BlockPos up = com.tmac2k.allclear.story.Guidance.current(p).target().pos();
                h.assertTrue(up.getY() == o.getY() + Porchlight.DECK2 + 1 && Math.abs(up.getZ() - o.getZ() - z) <= 1 && level.getBlockState(up.below(6)).is(Blocks.LADDER),
                        "from the deck below it is on the ladder on that side, got " + up + " over " + level.getBlockState(up.below(6)));
            }
            com.tmac2k.allclear.story.Story.award(p, "mission_confirm");
            p.teleportTo(level, o.getX() + 45.5, o.getY() + Porchlight.DECK2 + 1, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(220, () -> {
            h.assertTrue(at(h, o, Porchlight.BAYS[3], Porchlight.DECK2 + 2, 0).isAir(), "the first rooms open on the way to the bunks");
            h.assertTrue(level.getBlockState(one).isAir(), "and the sign goes with the door");
            h.assertTrue(level.getBlockState(two).is(Blocks.OAK_WALL_SIGN), "the next door keeps its own");
            h.assertTrue(level.getBlockState(old) == Porchlight.door(Porchlight.DECK1 + 1), "a black door from an older ship becomes a steel one");
            p.teleportTo(level, o.getX() + 14.5, o.getY() + Porchlight.DECK2 + 1, o.getZ() + 20.5, 0F, 0F);
            BlockPos bunk = o.offset(Porchlight.BUNK_X0, Porchlight.DECK2 + 1, Porchlight.Z1 - 2);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(p,
                    net.minecraft.world.InteractionHand.MAIN_HAND, bunk, new net.minecraft.world.phys.BlockHitResult(bunk.getCenter(), net.minecraft.core.Direction.UP, bunk, false)));
            h.assertTrue(p.getRespawnPosition() != null && p.getRespawnPosition().getY() == o.getY() + Porchlight.DECK2 + 1, "you wake there");
            h.assertTrue(com.tmac2k.allclear.item.DomeglassVisorItem.sealed(p), "and the visor is in your helmet");
            h.assertTrue(!com.tmac2k.allclear.story.Guidance.current(p).id().equals("ship_bunk"), "the card moves on");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "porchlight_lamps", timeoutTicks = 300)
    public static void aFreedCrewMemberLightsTheirLamp(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = crew(h, o, 60, Porchlight.DECK1 + 1, 0, true);
        var voss = com.tmac2k.allclear.registry.ModEntities.CREW.get().create(level);
        net.minecraft.nbt.CompoundTag tag = voss.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        tag.putInt("Variant", 2);
        tag.putString("CrewState", "settled");
        voss.load(tag);
        voss.moveTo(o.getX() + 50.5, o.getY() + Porchlight.DECK1 + 1, o.getZ() + 0.5);
        level.addFreshEntity(voss);
        h.runAfterDelay(100, () -> {
            Ship.Data d = Ship.Data.get(level.getServer());
            h.assertTrue((d.lamps() >> 2 & 1) != 0, "Voss is aboard: his lamp is lit");
            h.assertTrue(at(h, o, Porchlight.BAYS[4], Porchlight.BOARD_Y + 1, Porchlight.BOARD_Z0 + 2) == Porchlight.LIT, "on the crew board");
            h.assertTrue(at(h, o, Porchlight.BUNK_X0 + 2 * Porchlight.BUNK_STEP - 2, Porchlight.DECK2 + 2, Porchlight.Z1 - 1) == Porchlight.LIT, "and by his bunk");
            h.assertTrue(at(h, o, Porchlight.BAYS[4], Porchlight.BOARD_Y + 1, Porchlight.BOARD_Z0 + 3) == Porchlight.UNLIT, "Castillo's is not");
            voss.discard();
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "porchlight_lighter", timeoutTicks = 600)
    public static void theLighterGoesDownAndWaits(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        Ship.Data d = Ship.Data.get(level.getServer());
        BlockPos ground = o.offset(0, -60, 0);
        Ship.setGround(level, ground);
        ServerPlayer p = crew(h, o, Porchlight.LIGHTER_X + 2, Porchlight.DECK1 + 1, Porchlight.LIGHTER_Z + 2, true);
        h.assertTrue(at(h, o, Porchlight.LIGHTER_X + 2, Porchlight.DECK1 + 2, Porchlight.LIGHTER_Z + 3).is(Blocks.STONE_BUTTON), "the lighter has a button");
        h.runAfterDelay(10, () -> {
            h.assertTrue(at(h, o, Porchlight.LIGHTER_X + 2, Porchlight.DECK1 + 4, Porchlight.LIGHTER_Z + 2) == Porchlight.LIT, "berthed in the hangar: its lamp is lit");
            Ship.lighter(level, p, d, 0);
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue(at(h, o, 30, Porchlight.DECK1 + 2, 0).isAir(), "the spine runs clear on deck 1");
            h.assertTrue(level.getBlockState(ground.offset(2, 1, 0)).isAir(), "landed: the door is open");
            h.assertTrue(d.lighterAt() == 1, "it went down");
            h.assertTrue(p.blockPosition().distManhattan(ground.offset(2, 1, 2)) <= 1, "with its passenger");
            h.assertTrue(level.getBlockState(ground.offset(2, 4, 2)) == Porchlight.LIT, "the ground pod's lamp is lit");
            h.assertTrue(at(h, o, Porchlight.LIGHTER_X + 2, Porchlight.DECK1 + 4, Porchlight.LIGHTER_Z + 2) == Porchlight.UNLIT, "and the hangar's is out");
            Ship.lighter(level, p, d, 1);
        });
        h.runAfterDelay(400, () -> {
            h.assertTrue(level.getBlockState(ground.offset(2, 1, 0)) == Porchlight.SEAL, "gone: the ground pod is shut");
            h.assertTrue(d.lighterAt() == 0, "and it comes back up");
            h.assertTrue(Ship.aboard(p), "with its passenger");
            done(h, p);
        });
    }

    /** The lighter goes where its plate says, each pad keeps its own pod, and any pod can call it. Its ports are shut while it moves. */
    @GameTest(template = PLATFORM, batch = "porchlight_pads", timeoutTicks = 900)
    public static void theLighterHasMoreThanOnePad(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        Ship.Data d = Ship.Data.get(level.getServer());
        BlockPos wreck = o.offset(0, -60, 0), pad = o.offset(20, -60, 0);
        Ship.setGround(level, wreck);
        ServerPlayer p = crew(h, o, Porchlight.LIGHTER_X + 2, Porchlight.DECK1 + 1, Porchlight.LIGHTER_Z + 2, true);
        h.runAfterDelay(10, () -> {
            Ship.steer(level, d, "TOWER 3", pad);
            h.assertTrue(Ship.reload(d, level.registryAccess()).ground().equals(pad) && !Ship.isHull(level, pad.offset(2, 2, 2)), "a pad only picked has no pod yet");
            level.setBlock(pad.offset(1, 1, 1), Blocks.CHEST.defaultBlockState(), 3);
            Ship.lighter(level, p, d, 0);
            h.assertTrue(level.getBlockState(pad.offset(1, 1, 1)).is(Blocks.CHEST) && !Ship.isHull(level, pad.offset(1, 1, 1)), "it does not come down on somebody's chest");
            level.setBlock(pad.offset(1, 1, 1), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pad.offset(2, 1, -2), Blocks.DIRT.defaultBlockState(), 3);
            h.assertTrue(Ship.clear(level, pad), "a bank of earth at the doorstep is only the land");
            level.setBlock(pad.offset(2, 1, -2), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            h.assertTrue(!Ship.clear(level, pad), "a wall there is somebody's");
            level.setBlock(pad.offset(2, 1, -2), Blocks.DIRT.defaultBlockState(), 3);
            Ship.lighter(level, p, d, 0);
            h.assertTrue(at(h, o, Porchlight.LIGHTER_X, Porchlight.DECK1 + 2, Porchlight.LIGHTER_Z + 2) == Porchlight.SEAL, "its ports are shuttered on the way");
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue(p.blockPosition().distManhattan(pad.offset(2, 1, 2)) <= 1, "it went to the pad on its plate");
            h.assertTrue(level.getBlockState(pad.offset(0, 2, 2)) == Porchlight.lighterShell(0, 2, 2), "and its ports open again");
            h.assertTrue(level.getBlockState(wreck.offset(2, 1, 0)) == Porchlight.SEAL, "the pod by the wreck stays shut");
            Ship.Data back = reload(level, d);
            h.assertTrue(pad.equals(back.ground()) && back.lighterAt() == 1, "a restart remembers which pad it is on");
            Ship.lighter(level, p, d, 1);
        });
        h.runAfterDelay(400, () -> {
            h.assertTrue(d.lighterAt() == 0 && Ship.aboard(p), "and home again");
            Ship.lighter(level, p, d, 0);
        });
        h.runAfterDelay(600, () -> {
            h.assertTrue(d.lighterAt() == 1 && pad.equals(d.ground()), "out to the pad again");
            BlockPos button = wreck.offset(2, 2, 3);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(p, net.minecraft.world.InteractionHand.MAIN_HAND, button,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(button), net.minecraft.core.Direction.NORTH, button, false)));
            h.assertTrue(wreck.equals(d.ground()), "the button by the wreck calls it there");
        });
        h.runAfterDelay(840, () -> {
            h.assertTrue(d.lighterAt() == 1 && wreck.equals(d.ground()), "and it comes");
            done(h, p);
        });
    }

    private static Ship.Data reload(ServerLevel level, Ship.Data d) {
        return Ship.reload(d, level.registryAccess());
    }

    /** A chair at the supper table is a chair: one to a seat, and only a chair again once they get up. The stores can be opened and carried off. */
    @GameTest(template = PLATFORM, batch = "porchlight_seat", timeoutTicks = 300)
    public static void theSupperTableCanBeSatAt(GameTestHelper h) {
        BlockPos o = ship(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = crew(h, o, 42, Porchlight.DECK2 + 1, -18, false), other = crew(h, o, 41, Porchlight.DECK2 + 1, -18, false);
        BlockPos chair = o.offset(42, Porchlight.DECK2 + 1, -17), store = o.offset(75, Porchlight.DECK1 + 1, 19);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(chair), net.minecraft.core.Direction.UP, chair, false);
        h.runAfterDelay(20, () -> {
        for (ServerPlayer each : new ServerPlayer[]{p, other})
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(each, net.minecraft.world.InteractionHand.MAIN_HAND, chair, hit));
        h.assertTrue(p.isPassenger() && !other.isPassenger(), "one of them sits");
        h.assertTrue(level.getBlockState(store).is(Blocks.BARREL) && !Ship.isHull(level, store), "a supply case can be carried off");
        p.stopRiding();
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, new net.minecraft.world.phys.AABB(chair).inflate(2)).isEmpty(), "and nothing is left on the chair");
            done(h, p, other);
        });
    }

    /** An old world: the ship and the ring are never given a place somebody has built in, and keep off a home on the sea while there is anywhere else. */
    @GameTest(template = PLATFORM, batch = "sky_sites", timeoutTicks = 200)
    public static void theSkyIsGivenOnlyWhereNobodyIs(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        BlockPos taken = new BlockPos(at.getX() + 6000 & ~15, 246, at.getZ() & ~15), lived = taken.offset(0, 0, 160), open = taken.offset(0, 0, 320);
        for (BlockPos p : new BlockPos[]{taken, lived, open}) level.getChunk(p);
        // One block of a sky base, at the edge of the hull.
        BlockPos base = taken.offset(9, 30, 9);
        level.setBlock(base, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        level.getChunkAt(lived).setInhabitedTime(20L * 60 * 30);
        for (BlockPos p : new BlockPos[]{taken, lived, open}) level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
        h.runAfterDelay(5, () -> {
            var pick = com.tmac2k.allclear.sky.SkySite.chooseFor(level, java.util.List.of(taken, lived, open), 12, 246, 302);
            h.assertTrue(open.equals(pick), "a sky base and a lived-in sea are both passed over: " + pick);
            pick = com.tmac2k.allclear.sky.SkySite.chooseFor(level, java.util.List.of(taken, lived), 12, 246, 302);
            h.assertTrue(lived.equals(pick), "over somebody's home if there is nowhere else: " + pick);
            h.assertTrue(com.tmac2k.allclear.sky.SkySite.chooseFor(level, java.util.List.of(taken), 12, 246, 302) == null, "never through somebody's base");
            h.assertTrue(level.getBlockState(base).is(Blocks.OAK_PLANKS), "and looking changes nothing");
            h.assertTrue(open.equals(com.tmac2k.allclear.sky.SkySite.searchFor(level, java.util.List.of(taken, lived, open), 12, 246, 302)), "a tick at a time it finds the same place");
            h.assertTrue(lived.equals(com.tmac2k.allclear.sky.SkySite.searchFor(level, java.util.List.of(taken, lived), 12, 246, 302)), "and the same second best");
            // The same chunk as a save on disk has it.
            var saved = net.minecraft.world.level.chunk.storage.ChunkSerializer.write(level, level.getChunkAt(taken));
            h.assertTrue(com.tmac2k.allclear.sky.SkySite.lookSaved(saved, 246, 302) == com.tmac2k.allclear.sky.SkySite.BUILT, "read from disk it is built in");
            saved = net.minecraft.world.level.chunk.storage.ChunkSerializer.write(level, level.getChunkAt(lived));
            h.assertTrue(com.tmac2k.allclear.sky.SkySite.lookSaved(saved, 246, 302) == com.tmac2k.allclear.sky.SkySite.LIVED_UNDER, "read from disk it is lived in");
            saved = net.minecraft.world.level.chunk.storage.ChunkSerializer.write(level, level.getChunkAt(open));
            h.assertTrue(com.tmac2k.allclear.sky.SkySite.lookSaved(saved, 246, 302) == com.tmac2k.allclear.sky.SkySite.FREE, "read from disk it is free");
            // HORIZON-01 keeps off a rail line nobody lives beside, loaded or saved.
            h.assertTrue(!com.tmac2k.allclear.story.Horizon.somebodys(level, open.getX() >> 4, open.getZ() >> 4, false), "open ground is nobody's");
            BlockPos bed = open.offset(4, 100 - open.getY(), 4);
            level.setBlock(bed.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(bed, Blocks.RAIL.defaultBlockState(), 3);
            h.assertTrue(com.tmac2k.allclear.story.Horizon.somebodys(level, open.getX() >> 4, open.getZ() >> 4, false), "a rail line is somebody's");
            h.assertTrue(com.tmac2k.allclear.story.Horizon.somebodys(net.minecraft.world.level.chunk.storage.ChunkSerializer.write(level, level.getChunkAt(open))), "and on disk");
            level.setBlock(bed, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(bed.below(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(base, Blocks.AIR.defaultBlockState(), 3);
            for (BlockPos p : new BlockPos[]{taken, lived, open}) level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false);
            h.succeed();
        });
    }
}

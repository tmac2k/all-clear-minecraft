package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.CallerEntity;
import com.tmac2k.allclear.entity.ClodEntity;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.ai.BurrowGoal;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.Bestiary;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Fun review P1-11: the Thrower keeps its distance and lobs only along a clear arc; the Caller pulls the
 * pack to it; the Burrower tunnels under a wall on dirt but not under a cobble foundation 2 deep.
 * A freed crew member stands in for the hunted player (see StoryGameTests#quarry).
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class RestlessKindsGameTests {
    private static final String PLATFORM = "platform";

    private RestlessKindsGameTests() {}

    private static CrewEntity quarry(GameTestHelper h, int x, int y, int z) {
        CrewEntity crew = h.spawn(ModEntities.CREW.get(), x, y, z);
        crew.setNoAi(true);
        return crew;
    }

    /** A wall across the whole platform at {@code x}, from {@code y0} up to the arena's roof. */
    private static void wall(GameTestHelper h, int x, int y0, Block block) {
        for (int y = y0; y <= 6; y++) for (int z = 0; z < 13; z++) h.setBlock(x, y, z, block);
    }

    /** The platform as it should be: stone floor at y -1, air up to the barrier roof at y 7 (the test world keeps old blocks). */
    private static void clear(GameTestHelper h) {
        for (int x = 0; x < 13; x++) for (int z = 0; z < 13; z++) {
            h.setBlock(x, -1, z, Blocks.STONE);
            for (int y = 0; y <= 6; y++) h.setBlock(x, y, z, Blocks.AIR);
        }
    }

    @GameTest(template = PLATFORM, batch = "kinds_thrower", timeoutTicks = 220)
    public static void throwerKeepsDistanceAndThrows(GameTestHelper h) {
        h.getLevel().setDayTime(18000);   // midnight: at setNight's dusk they still keep out of the open sky
        clear(h);
        CrewEntity crew = quarry(h, 1, 1, 6);
        var t = h.spawn(StoryItems.THROWER.get(), 4, 1, 6);
        t.setTarget(crew);
        h.assertTrue(Bestiary.kindOf(t) == Bestiary.Kind.THROWER, "a Thrower should count as a Thrower");
        h.succeedWhen(() -> {
            t.setTarget(crew);
            double d = t.distanceTo(crew);
            h.assertTrue(d >= 7, "the Thrower should back off to 8+ blocks, is at " + String.format("%.1f", d));
            h.assertTrue(t.throwsMade() > 0, "the Thrower hasn't thrown yet (at " + String.format("%.1f", d) + ")");
        });
    }

    @GameTest(template = PLATFORM, batch = "kinds_thrower_blind", timeoutTicks = 200)
    public static void throwerHoldsWithoutAClearArc(GameTestHelper h) {
        h.getLevel().setDayTime(18000);   // midnight: at setNight's dusk they still keep out of the open sky
        clear(h);
        wall(h, 6, 0, Blocks.STONE);   // floor to roof: no arc over it
        CrewEntity crew = quarry(h, 1, 1, 6);
        var t = h.spawn(StoryItems.THROWER.get(), 11, 1, 6);
        t.setTarget(crew);
        h.runAfterDelay(160, () -> {
            h.assertTrue(!t.canLob(crew), "a floor-to-roof wall should leave no arc");
            h.assertTrue(t.throwsMade() == 0, "the Thrower threw without a clear arc (" + t.throwsMade() + ")");
            h.succeed();
        });
    }

    @GameTest(template = PLATFORM, batch = "kinds_caller", timeoutTicks = 200)
    public static void callerPullsTheRestlessToIt(GameTestHelper h) {
        h.getLevel().setDayTime(18000);   // midnight: at setNight's dusk they still keep out of the open sky
        clear(h);
        // The Caller's quarry is in a stone cell open only on the Caller's side, so the other Restless can't see
        // it: only the call brings it. (The Caller has to see what it calls about.)
        for (int x = 10; x <= 12; x++) for (int y = 0; y <= 2; y++) for (int z = 7; z <= 9; z++)
            h.setBlock(x, y, z, x == 11 && z >= 8 && y <= 1 ? Blocks.AIR : Blocks.STONE);
        var caller = h.spawn(StoryItems.CALLER.get(), 11, 0, 11);
        CrewEntity crew = quarry(h, 11, 0, 8);
        var r = h.spawn(ModEntities.RESTLESS.get(), 1, 0, 1);
        double before = r.distanceTo(caller);
        caller.setTarget(crew);
        h.assertTrue(Bestiary.kindOf(caller) == Bestiary.Kind.CALLER, "a Caller should count as a Caller");
        h.runAfterDelay(CallerEntity.WINDUP + 8, () -> {
            h.assertTrue(caller.calls() > 0, "the Caller should call once it has someone (after its rear-up)");
            BlockPos noise = r.getNoisePos();
            h.assertTrue(noise != null && noise.closerThan(caller.blockPosition(), 3),
                    "the call should send the Restless to the Caller (noise at " + noise + ")");
        });
        h.succeedWhen(() -> h.assertTrue(r.distanceTo(caller) < before - 5,
                "the Restless hasn't come to the call: " + String.format("%.1f of %.1f", r.distanceTo(caller), before)
                        + " restless " + h.relativeVec(r.position()) + " noise " + r.getNoisePos() + " target " + r.getTarget() + " caller " + h.relativeVec(caller.position()) +  " calls " + caller.calls() + " rticks " + r.tickCount + " goals " + r.runningGoals() + " path " + r.getNavigation().getPath() + " speed " + r.getSpeed()));
    }

    /** Dirt ground 3 deep (y 0-2; the platform floor is at y -1), the burrower at (9,3,6), its quarry at (2,3,6), a wall between at x 6. */
    private static void burrowYard(GameTestHelper h) {
        for (int x = 0; x < 13; x++) for (int y = 0; y <= 2; y++) for (int z = 0; z < 13; z++) h.setBlock(x, y, z, Blocks.DIRT);
    }

    /** A plank wall on dirt: tunnelled under, and at dawn the ground is put back as it was. */
    @GameTest(template = PLATFORM, batch = "kinds_burrow_dirt", timeoutTicks = 500)
    public static void burrowerTunnelsUnderAPlankWallAndRefillsAtDawn(GameTestHelper h) {
        h.getLevel().setDayTime(18000);   // midnight: at setNight's dusk they still keep out of the open sky
        clear(h);
        burrowYard(h);
        wall(h, 6, 3, Blocks.OAK_PLANKS);
        CrewEntity crew = quarry(h, 2, 3, 6);
        var b = h.spawn(StoryItems.BURROWER.get(), 9, 3, 6);
        b.setTarget(crew);
        h.assertTrue(Bestiary.kindOf(b) == Bestiary.Kind.BURROWER, "a Burrower should count as a Burrower");
        int pendingBefore = BurrowGoal.Refills.pending(h.getLevel());
        int[] tunnelZ = {-1};
        h.succeedWhen(() -> {
            if (tunnelZ[0] < 0) {
                b.setTarget(crew);
                int tunnels = 0, z0 = -1;
                for (int z = 0; z < 13; z++) {
                    boolean under = h.getBlockState(new BlockPos(6, 0, z)).isAir() && h.getBlockState(new BlockPos(6, 1, z)).isAir();
                    boolean wallStands = h.getBlockState(new BlockPos(6, 3, z)).is(Blocks.OAK_PLANKS) && h.getBlockState(new BlockPos(6, 4, z)).is(Blocks.OAK_PLANKS);
                    h.assertTrue(wallStands, "the wall itself was dug at z " + z + ": it should go under");
                    if (under) { tunnels++; z0 = z; }
                }
                h.assertTrue(tunnels > 0, "no tunnel under the wall yet (Burrower at " + h.relativeVec(b.position()) + ")");
                h.assertTrue(h.relativeVec(b.position()).x < 6, "the Burrower hasn't come up the far side (at " + h.relativeVec(b.position()) + " ticks " + b.tickCount + " ground " + b.onGround() + " v " + b.getDeltaMovement() + " speed " + b.getSpeed() + " goals " + b.runningGoals() + ")");
                h.assertTrue(BurrowGoal.Refills.pending(h.getLevel()) > pendingBefore, "the dug cells weren't recorded for refilling");
                // Through: now dawn comes, and the holes should close.
                tunnelZ[0] = z0;
                b.discard();
                h.getLevel().setDayTime(24000 + 1000);
                throw new net.minecraft.gametest.framework.GameTestAssertException("waiting for dawn's refill");
            }
            for (int y = 0; y <= 1; y++)
                h.assertTrue(h.getBlockState(new BlockPos(6, y, tunnelZ[0])).is(Blocks.DIRT),
                        "the tunnel under the wall wasn't filled back with dirt at dawn (y " + y + ")");
        });
    }

    /** A dirt bank (natural ground, nothing built in it) is no reason to dig: it doesn't. */
    @GameTest(template = PLATFORM, batch = "kinds_burrow_natural", timeoutTicks = 260)
    public static void burrowerWontDigUnderANaturalStep(GameTestHelper h) {
        h.getLevel().setDayTime(18000);
        clear(h);
        burrowYard(h);
        wall(h, 6, 3, Blocks.DIRT);   // floor to roof, so it can't climb over either: only digging would get it through
        CrewEntity crew = quarry(h, 2, 3, 6);
        var b = h.spawn(StoryItems.BURROWER.get(), 9, 3, 6);
        b.setTarget(crew);
        h.runAfterDelay(200, () -> {
            int dug = 0;
            for (int x = 0; x < 13; x++) for (int y = 0; y <= 2; y++) for (int z = 0; z < 13; z++)
                if (h.getBlockState(new BlockPos(x, y, z)).isAir()) dug++;
            h.assertTrue(dug == 0, "the Burrower dug " + dug + " blocks under a natural dirt bank");
            h.assertTrue(BurrowGoal.natural(Blocks.DIRT.defaultBlockState()) && BurrowGoal.natural(Blocks.OAK_LOG.defaultBlockState())
                    && !BurrowGoal.natural(Blocks.OAK_PLANKS.defaultBlockState()) && !BurrowGoal.natural(Blocks.STRIPPED_OAK_LOG.defaultBlockState()),
                    "dirt and trunks are natural, planks and stripped logs built");
            h.assertTrue(!Blocks.FARMLAND.defaultBlockState().is(BurrowGoal.BURROWABLE) && !Blocks.DIRT_PATH.defaultBlockState().is(BurrowGoal.BURROWABLE),
                    "farmland and paths shouldn't be burrowable");
            h.succeed();
        });
    }

    /** Standing in light the Caller keeps quiet, even with its quarry in plain sight. */
    @GameTest(template = PLATFORM, batch = "kinds_caller_light", timeoutTicks = 120)
    public static void callerSilentInLight(GameTestHelper h) {
        h.getLevel().setDayTime(18000);
        clear(h);
        // Light blocks over the whole platform: block light 8+ everywhere on it.
        for (int x = 1; x < 13; x += 4) for (int z = 1; z < 13; z += 4) h.setBlock(x, 2, z, Blocks.LIGHT);
        CrewEntity crew = quarry(h, 2, 0, 6);
        var caller = h.spawn(StoryItems.CALLER.get(), 9, 0, 6);
        // Rooted, so it can't run off the lit platform to call from the dark; its quarry once the light has spread.
        caller.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
        h.runAfterDelay(5, () -> caller.setTarget(crew));
        h.runAfterDelay(80, () -> {
            caller.setTarget(crew);
            h.assertTrue(caller.inLight(), "the Caller should be standing in light (block light "
                    + h.getLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, caller.blockPosition()) + ")");
            h.assertTrue(caller.hasLineOfSight(crew), "the Caller should see its quarry");
            h.assertTrue(caller.calls() == 0, "the Caller called " + caller.calls() + " times standing in light");
            h.succeed();
        });
    }

    /** Three calls and it's hoarse: no fourth, however long it has someone. */
    @GameTest(template = PLATFORM, batch = "kinds_caller_hoarse", timeoutTicks = 560)
    public static void callerHoarseAfterThreeCalls(GameTestHelper h) {
        h.getLevel().setDayTime(18000);
        clear(h);
        CrewEntity crew = quarry(h, 2, 0, 6);
        var caller = h.spawn(StoryItems.CALLER.get(), 9, 0, 6);
        caller.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
        caller.setTarget(crew);
        caller.callOut();
        caller.callOut();
        h.assertTrue(caller.calls() == 2 && !caller.hoarse(), "two calls in, it should still have its voice");
        h.runAfterDelay(260, () -> {
            caller.setTarget(crew);
            h.assertTrue(caller.calls() == 3, "the Caller should have made its third call by itself (" + caller.calls() + ")");
            h.assertTrue(caller.hoarse(), "three calls should leave it hoarse");
        });
        h.runAfterDelay(520, () -> {
            h.assertTrue(caller.calls() == 3, "a hoarse Caller called again (" + caller.calls() + ")");
            h.succeed();
        });
        h.onEachTick(() -> { if (caller.isAlive()) caller.setTarget(crew); });
    }

    /** A clod hurts players and hostile mobs, not an armor stand (nor animals, villagers or our people). */
    @GameTest(template = PLATFORM, batch = "kinds_clod", timeoutTicks = 100)
    public static void clodSparesArmorStands(GameTestHelper h) {
        h.getLevel().setDayTime(18000);
        clear(h);
        var stand = h.spawn(net.minecraft.world.entity.EntityType.ARMOR_STAND, 6, 0, 6);
        var pig = h.spawn(net.minecraft.world.entity.EntityType.PIG, 9, 0, 6);
        pig.setNoAi(true);
        var thrower = h.spawn(StoryItems.THROWER.get(), 6, 0, 1);
        thrower.setNoAi(true);
        h.assertTrue(!ClodEntity.hurts(stand) && !ClodEntity.hurts(pig) && !ClodEntity.hurts(quarry(h, 1, 0, 11)) && !ClodEntity.hurts(thrower),
                "armor stands, animals, crew and the Restless are spared");
        // The control: a hostile mob Recast doesn't turn into a Restless (a zombie would be).
        var hoglin = h.spawn(net.minecraft.world.entity.EntityType.HOGLIN, 3, 0, 6);
        hoglin.setNoAi(true);
        hoglin.setImmuneToZombification(true);
        h.assertTrue(ClodEntity.hurts(hoglin), "a hoglin (hostile) gets hurt");
        var clods = new java.util.ArrayList<ClodEntity>();
        for (var target : java.util.List.<net.minecraft.world.entity.Entity>of(stand, pig, hoglin)) {
            ClodEntity clod = new ClodEntity(h.getLevel(), thrower);
            clod.setPos(target.getX(), target.getY() + 3, target.getZ());
            clod.setDeltaMovement(0, -0.6, 0);
            h.getLevel().addFreshEntity(clod);
            clods.add(clod);
        }
        float pigHp = pig.getHealth(), hoglinHp = hoglin.getHealth();
        h.runAfterDelay(30, () -> {
            h.assertTrue(stand.isAlive() && !stand.isRemoved(), "the clod broke the armor stand");
            h.assertTrue(pig.getHealth() == pigHp, "the clod hurt the pig");
            h.assertTrue(hoglin.getHealth() < hoglinHp, "the clod should hurt the hoglin (control): clods " + clods.stream().map(c -> c.isRemoved() + "@" + h.relativeVec(c.position())).toList());
            h.succeed();
        });
    }

    @GameTest(template = PLATFORM, batch = "kinds_burrow_cobble", timeoutTicks = 260)
    public static void burrowerCantGetUnderCobble(GameTestHelper h) {
        h.getLevel().setDayTime(18000);   // midnight: at setNight's dusk they still keep out of the open sky
        clear(h);
        burrowYard(h);
        wall(h, 6, 1, Blocks.COBBLESTONE);   // a foundation 2 deep (y 1-2) under the wall
        CrewEntity crew = quarry(h, 2, 3, 6);
        var b = h.spawn(StoryItems.BURROWER.get(), 9, 3, 6);
        b.setTarget(crew);
        h.runAfterDelay(220, () -> {
            int dug = 0;
            for (int x = 0; x < 13; x++) for (int y = 0; y <= 2; y++) for (int z = 0; z < 13; z++)
                if (x != 6 && h.getBlockState(new BlockPos(x, y, z)).isAir()) dug++;
            for (int y = 1; y <= 4; y++) for (int z = 0; z < 13; z++)
                h.assertTrue(h.getBlockState(new BlockPos(6, y, z)).is(Blocks.COBBLESTONE), "the cobble wall was broken at y " + y + " z " + z);
            h.assertTrue(dug == 0, "the Burrower dug " + dug + " blocks with no way under the cobble");
            h.assertTrue(h.relativeVec(b.position()).x > 6.5, "the Burrower got past the cobble wall: at " + h.relativeVec(b.position()));
            h.succeed();
        });
    }
}

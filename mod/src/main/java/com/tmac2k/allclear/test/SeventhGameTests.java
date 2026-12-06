package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.entity.SeventhEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.Endings;
import com.tmac2k.allclear.story.Seventh;
import com.tmac2k.allclear.story.Story;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Game plan 10.3: the Seventh's bar, bond, phases, telegraphs, death and cure. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class SeventhGameTests {
    private static final String PLATFORM = "platform";

    private SeventhGameTests() {}

    private static void floor(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, Blocks.STONE);
            for (int y = 2; y <= 6; y++) h.setBlock(x, y, z, Blocks.AIR);
        }
    }

    /** A survivor who can't be hurt (so the fight can't end the test), standing in the open. */
    private static ServerPlayer survivor(GameTestHelper h, double x, double z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(x, 2, z));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2000, 4, false, false));
        return p;
    }

    private static void cleanUp(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
        for (var r : h.getLevel().getEntitiesOfClass(RestlessEntity.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(40))) r.discard();
        Seventh.Data.get(h.getLevel()).clear();
    }

    /** Music (docs/music-design.md): its room and steps cue the Seventh's score while it lives, and silence after. */
    @GameTest(template = PLATFORM, batch = "seventh_music")
    public static void seventhRoomCuesItsScore(GameTestHelper h) {
        ServerPlayer p = survivor(h, 6.5, 6.5);
        try {
            Seventh.Data d = Seventh.Data.get(h.getLevel());
            d.clear();
            d.opened = true;
            d.grave = h.absolutePos(new BlockPos(6, 2 + Seventh.DEPTH, -Seventh.DEPTH));
            d.room = h.absolutePos(new BlockPos(6, 2, 6));
            var place = com.tmac2k.allclear.story.MusicContext.Place.values()[com.tmac2k.allclear.story.MusicCues.compute(p)[0]];
            h.assertTrue(place == com.tmac2k.allclear.story.MusicContext.Place.SEVENTH, "in the room while it lives: " + place);
            d.state = "down";
            place = com.tmac2k.allclear.story.MusicContext.Place.values()[com.tmac2k.allclear.story.MusicCues.compute(p)[0]];
            h.assertTrue(place == com.tmac2k.allclear.story.MusicContext.Place.SEVENTH_AFTER, "silence once it is down: " + place);
            d.opened = false;
            place = com.tmac2k.allclear.story.MusicContext.Place.values()[com.tmac2k.allclear.story.MusicCues.compute(p)[0]];
            h.assertTrue(place != com.tmac2k.allclear.story.MusicContext.Place.SEVENTH, "no room, no score");
        } finally { cleanUp(h, p); }
        h.succeed();
    }

    /** It shows its bar to whoever it fights, quickens the Restless round it, turns at half health, and dying awards seventh_down. */
    @GameTest(template = PLATFORM, batch = "seventh_fight", timeoutTicks = 120)
    public static void seventhBarBondPhasesAndDeath(GameTestHelper h) {
        floor(h);
        SeventhEntity s = h.spawn(StoryItems.SEVENTH.get(), new BlockPos(6, 2, 6));
        RestlessEntity r = h.spawn(ModEntities.RESTLESS.get(), new BlockPos(2, 2, 2));
        ServerPlayer p = survivor(h, 10.5, 10.5);
        s.setTarget(p);
        h.runAfterDelay(25, () -> {
            try {
                h.assertTrue(s.bossBar().getPlayers().contains(p), "the bar shows to the player it fights");
                h.assertTrue(r.hasEffect(MobEffects.MOVEMENT_SPEED), "the Restless near it are quicker (the bond)");
                h.assertTrue(s.phase() == 1, "it starts in phase 1");
                h.assertTrue(s.getMaxHealth() == SeventhEntity.MAX_HEALTH, "its health is " + s.getMaxHealth());
                s.hurt(h.getLevel().damageSources().magic(), SeventhEntity.MAX_HEALTH * 0.55F);
            } catch (RuntimeException e) { cleanUp(h, p); throw e; }
            h.runAfterDelay(3, () -> {
                try {
                    h.assertTrue(s.phase() == 2, "at half health it turns");
                    h.assertTrue(s.bossBar().getColor() == BossEvent.BossBarColor.RED, "the bar turns red");
                    s.hurt(h.getLevel().damageSources().playerAttack(p), 1000F);
                    h.assertTrue(!s.isAlive(), "it dies");
                    h.assertTrue(Story.has(p, "seventh_down"), "its death awards seventh_down");
                    h.assertTrue("down".equals(Seventh.Data.get(h.getLevel()).state), "the world remembers it's down");
                    h.succeed();
                } finally {
                    cleanUp(h, p);
                }
            });
        });
    }

    /** The scream is told first: nothing lands while it draws breath, then whoever it sees is slowed. */
    @GameTest(template = PLATFORM, batch = "seventh_scream", timeoutTicks = 80)
    public static void seventhScreamIsTelegraphed(GameTestHelper h) {
        floor(h);
        SeventhEntity s = h.spawn(StoryItems.SEVENTH.get(), new BlockPos(6, 2, 6));
        ServerPlayer p = survivor(h, 9.5, 6.5);
        s.startScream(h.getLevel());
        h.assertTrue(s.screaming(), "it rears and draws breath first");
        h.assertTrue(!p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "nothing lands at once");
        h.runAfterDelay(SeventhEntity.SCREAM_TELL + 3, () -> {
            try {
                h.assertTrue(!s.screaming(), "the scream lands");
                h.assertTrue(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the scream slows whoever it sees");
                h.succeed();
            } finally {
                s.discard();
                cleanUp(h, p);
            }
        });
    }

    /** The Concord only reaches it once it has turned; then it calms, awards seventh_cured and opens the cure without the mourning. */
    @GameTest(template = PLATFORM, batch = "seventh_cure", timeoutTicks = 200)
    public static void seventhCuredWithConcord(GameTestHelper h) {
        floor(h);
        SeventhEntity s = h.spawn(StoryItems.SEVENTH.get(), new BlockPos(6, 2, 6));
        ServerPlayer p = survivor(h, 9.5, 6.5);
        Story.award(p, "forged_concord");
        Story.award(p, "choir_broken");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StoryItems.CONCORD_INGOT.get(), 2));
        try {
            h.assertTrue(!Endings.available(p, "cure"), "without the mourning or the Seventh, the cure is closed");
            s.interact(p, InteractionHand.MAIN_HAND);
            h.assertTrue(!s.calmed(), "before it turns, the hunt drowns the Concord out");
            h.assertTrue(p.getMainHandItem().getCount() == 2, "and no ingot is spent");
            s.hurt(h.getLevel().damageSources().magic(), SeventhEntity.MAX_HEALTH * 0.55F);
        } catch (RuntimeException e) { cleanUp(h, p); throw e; }
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(s.phase() == 2, "it turned");
                s.interact(p, InteractionHand.MAIN_HAND);
                h.assertTrue(s.calmed(), "the Concord calms it");
                h.assertTrue(p.getMainHandItem().getCount() == 1, "one ingot is spent");
                h.assertTrue(Story.has(p, "seventh_cured"), "calming it awards seventh_cured");
                boolean candle = false;
                for (int i = 0; i < p.getInventory().getContainerSize(); i++) candle |= Seventh.isTrophy(p.getInventory().getItem(i));
                h.assertTrue(candle, "the one who calmed it is left the first grave's candle");
                h.assertTrue(!Story.has(p, "seventh_down"), "it wasn't killed");
                h.assertTrue(Endings.available(p, "cure"), "the Seventh cured opens the cure ending in place of the mourning");
                float hp = s.getHealth();
                s.hurt(h.getLevel().damageSources().playerAttack(p), 10F);
                h.assertTrue(s.getHealth() == hp, "calmed, it can't be hurt");
            } catch (RuntimeException e) { cleanUp(h, p); throw e; }
            h.runAfterDelay(SeventhEntity.CALM_TICKS + 5, () -> {
                try {
                    h.assertTrue(s.isRemoved(), "it lies down for good");
                    h.assertTrue("cured".equals(Seventh.Data.get(h.getLevel()).state), "the world remembers it's cured");
                    h.succeed();
                } finally {
                    cleanUp(h, p);
                }
            });
        });
    }

    /** Found mourning it's still, silent and barless, until someone comes within reach: then the fight starts. */
    @GameTest(template = PLATFORM, batch = "seventh_mourning", timeoutTicks = 100)
    public static void seventhMourningUntilApproached(GameTestHelper h) {
        floor(h);
        SeventhEntity s = h.spawn(StoryItems.SEVENTH.get(), new BlockPos(3, 2, 6));
        s.startMourning(0F);
        ServerPlayer p = survivor(h, 10.5, 6.5);
        h.runAfterDelay(20, () -> {
            try {
                h.assertTrue(s.mourning(), "it keeps mourning while nobody comes close");
                h.assertTrue(s.getTarget() == null, "mourning, it hunts no one");
                h.assertTrue(s.bossBar().getPlayers().isEmpty(), "mourning, it shows no bar");
                var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(6.5, 2, 6.5));
                p.moveTo(at.x, at.y, at.z, 0F, 0F);
            } catch (RuntimeException e) { s.discard(); cleanUp(h, p); throw e; }
            h.runAfterDelay(20, () -> {
                try {
                    h.assertTrue(!s.mourning(), "someone within reach ends the mourning");
                    h.assertTrue(s.getTarget() == p, "and the fight starts with them");
                    h.succeed();
                } finally {
                    s.discard();
                    cleanUp(h, p);
                }
            });
        });
    }

    /** Calmed is saved with it, and a Seventh that isn't calmed in a world where it already was goes away (never both). */
    @GameTest(template = PLATFORM, batch = "seventh_calm_saved", timeoutTicks = 100)
    public static void seventhCalmPersists(GameTestHelper h) {
        floor(h);
        SeventhEntity s = h.spawn(StoryItems.SEVENTH.get(), new BlockPos(6, 2, 6));
        ServerPlayer p = survivor(h, 9.5, 6.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StoryItems.CONCORD_INGOT.get(), 1));
        s.hurt(h.getLevel().damageSources().magic(), SeventhEntity.MAX_HEALTH * 0.55F);
        h.runAfterDelay(3, () -> {
            SeventhEntity copy = null, stray = null;
            try {
                s.interact(p, InteractionHand.MAIN_HAND);
                h.assertTrue(s.calmed(), "the Concord calms it");
                var tag = s.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                copy = StoryItems.SEVENTH.get().create(h.getLevel());
                copy.load(tag);
                h.assertTrue(copy.calmed(), "calmed is saved: it can't come back from a reload ready to fight");
                stray = h.spawn(StoryItems.SEVENTH.get(), new BlockPos(2, 2, 2));
            } catch (RuntimeException e) { cleanUp(h, p); throw e; }
            SeventhEntity strayF = stray;
            h.runAfterDelay(6, () -> {
                try {
                    h.assertTrue(strayF.isRemoved(), "a Seventh that isn't calmed, in a world where it was, goes away");
                    h.succeed();
                } finally {
                    s.discard();
                    strayF.discard();
                    cleanUp(h, p);
                }
            });
        });
    }

    /**
     * The way down: checked again when it opens, it goes round a wall someone built across the first way (and falls
     * back to a ladder if every way is built across); the steps are two wide with five clear over them.
     */
    @GameTest(template = PLATFORM, batch = "seventh_way", timeoutTicks = 200)
    public static void seventhWayDownRevalidatesAndIsWide(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int x = 21000, y = 100, z = 21000, r = 2 + Seventh.DEPTH + 2 * Seventh.HALF + 3;
        for (int cx = (x - r) >> 4; cx <= (x + r) >> 4; cx++)
            for (int cz = (z - r) >> 4; cz <= (z + r) >> 4; cz++) level.getChunk(cx, cz).setInhabitedTime(0);
        fill(level, x, y, z, r, true);
        BlockPos grave = new BlockPos(x, y, z);
        try {
            h.assertTrue(Seventh.terrain(Blocks.STONE.defaultBlockState()) && !Seventh.terrain(Blocks.OAK_PLANKS.defaultBlockState())
                    && !Seventh.terrain(Blocks.GLASS.defaultBlockState()) && !Seventh.terrain(Blocks.WHITE_WOOL.defaultBlockState()),
                    "only untouched terrain may be cut");
            var clear = Seventh.chooseWay(level, grave, Direction.EAST);
            h.assertTrue(clear != null && !clear.ladder() && clear.dir() == Direction.EAST, "on open ground the steps go the first way: " + clear);
            // Someone builds a plank wall across the first way down.
            BlockPos wall = Seventh.stepAt(grave, Direction.EAST, 5).above(2);
            level.setBlock(wall, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            var round = Seventh.chooseWay(level, grave, Direction.EAST);
            h.assertTrue(round != null && !round.ladder() && round.dir() != Direction.EAST, "the steps go round the plank wall: " + round);
            for (Direction d : Direction.Plane.HORIZONTAL)
                level.setBlock(Seventh.stepAt(grave, d, 5).above(2), Blocks.OAK_PLANKS.defaultBlockState(), 2);
            var ladder = Seventh.chooseWay(level, grave, Direction.EAST);
            h.assertTrue(ladder != null && ladder.ladder(), "every way built across: a ladder shaft beside the grave: " + ladder);
            for (Direction d : Direction.Plane.HORIZONTAL) level.setBlock(Seventh.stepAt(grave, d, 5).above(2), Blocks.STONE.defaultBlockState(), 2);
            // The steps themselves: two wide, five clear over each, for a boss over a block wide and nearly four tall.
            Seventh.buildSteps(level, grave, Direction.SOUTH);
            Direction side = Direction.SOUTH.getClockWise();
            for (int i = 0; i < Seventh.DEPTH; i++)
                for (int w = 0; w < Seventh.STAIR_WIDTH; w++) {
                    BlockPos c = Seventh.stepAt(grave, Direction.SOUTH, i).relative(side, w);
                    h.assertTrue(level.getBlockState(c).is(Blocks.MUD_BRICK_STAIRS), "step " + i + "/" + w + " is " + level.getBlockState(c));
                    for (int k = 1; k <= Seventh.STAIR_CLEAR; k++)
                        h.assertTrue(level.getBlockState(c.above(k)).getCollisionShape(level, c.above(k)).isEmpty(),
                                "step " + i + "/" + w + " isn't clear " + k + " up");
                }
            h.succeed();
        } finally {
            fill(level, x, y, z, r, false);
        }
    }

    /** Solid stone under the grave's level and air over it (or all air, to clean up). */
    private static void fill(ServerLevel level, int x, int y, int z, int r, boolean ground) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        var stone = Blocks.STONE.defaultBlockState();
        var air = Blocks.AIR.defaultBlockState();
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                for (int yy = y - Seventh.DEPTH - 3; yy <= y + 8; yy++)
                    level.setBlock(m.set(x + dx, yy, z + dz), ground && yy < y ? stone : air, 2 | 16);
    }
}

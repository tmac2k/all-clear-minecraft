package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Playtest, Dec 5: the Restless got stuck on half blocks (the lander's slab ramp above all). A hunting Restless
 * crosses each slab layout and reaches its prey.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class SlabGameTests {
    private static final String PLATFORM = "platform";

    private SlabGameTests() {}

    private static ServerPlayer prey(GameTestHelper h, double x, double y, double z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 abs = h.absoluteVec(new Vec3(x, y, z));
        p.moveTo(abs.x, abs.y, abs.z, 0F, 0F);
        return p;
    }

    private static void slab(GameTestHelper h, int x, int y, int z, SlabType type) {
        h.setBlock(x, y, z, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, type));
    }

    /** The Restless starts at x 1 and hunts a player standing at x 11; it must get within reach. */
    private static void hunt(GameTestHelper h, double preyY) {
        h.setNight();
        RestlessEntity r = h.spawn(ModEntities.RESTLESS.get(), 1, 1, 6);
        ServerPlayer p = prey(h, 11.5, preyY, 6.5);
        p.getAbilities().invulnerable = true;
        r.setTarget(p);
        h.succeedWhen(() -> {
            if (r.getTarget() != p) r.setTarget(p);
            double d = Math.sqrt(r.distanceToSqr(p));
            h.assertTrue(d < 2.2, "Restless stuck at " + h.relativeVec(r.position()) + ", " + String.format("%.1f", d)
                    + " from its prey; goals " + r.runningGoals() + ", climbing " + r.onClimbable());
            h.getLevel().getServer().getPlayerList().remove(p);
        });
    }

    /** A single row of bottom slabs across the floor: a half step up, then down again. */
    @GameTest(template = PLATFORM, batch = "slabs_step", timeoutTicks = 300)
    public static void restlessCrossesASlabStep(GameTestHelper h) {
        for (int z = 0; z < 13; z++) slab(h, 5, 1, z, SlabType.BOTTOM);
        hunt(h, 1);
    }

    /** The lander's ramp: half steps up, slab then block, three blocks high, to a landing. */
    @GameTest(template = PLATFORM, batch = "slabs_ramp", timeoutTicks = 300)
    public static void restlessClimbsASlabRamp(GameTestHelper h) {
        for (int z = 0; z < 13; z++) {
            for (int i = 0; i < 6; i++) {
                int x = 4 + i, y = 1 + i / 2;
                for (int below = 1; below < y; below++) h.setBlock(x, below, z, Blocks.POLISHED_BLACKSTONE);
                if (i % 2 == 0) slab(h, x, y, z, SlabType.BOTTOM);
                else h.setBlock(x, y, z, Blocks.POLISHED_BLACKSTONE);
            }
            for (int x = 10; x <= 12; x++)
                for (int y = 1; y <= 3; y++) h.setBlock(x, y, z, Blocks.POLISHED_BLACKSTONE);
        }
        hunt(h, 4);
    }

    /** Slab stairs going down: the prey waits at the foot of a slab ramp the Restless comes down. */
    @GameTest(template = PLATFORM, batch = "slabs_down", timeoutTicks = 300)
    public static void restlessComesDownASlabRamp(GameTestHelper h) {
        for (int z = 0; z < 13; z++) {
            for (int x = 0; x <= 3; x++)
                for (int y = 1; y <= 2; y++) h.setBlock(x, y, z, Blocks.POLISHED_BLACKSTONE);
            slab(h, 4, 3, z, SlabType.BOTTOM);
            h.setBlock(4, 2, z, Blocks.POLISHED_BLACKSTONE);
            h.setBlock(4, 1, z, Blocks.POLISHED_BLACKSTONE);
            h.setBlock(5, 2, z, Blocks.POLISHED_BLACKSTONE);
            h.setBlock(5, 1, z, Blocks.POLISHED_BLACKSTONE);
            slab(h, 6, 2, z, SlabType.BOTTOM);
            h.setBlock(6, 1, z, Blocks.POLISHED_BLACKSTONE);
            h.setBlock(7, 1, z, Blocks.POLISHED_BLACKSTONE);
            slab(h, 8, 1, z, SlabType.BOTTOM);
        }
        h.setNight();
        RestlessEntity r = h.spawn(ModEntities.RESTLESS.get(), 1, 3, 6);
        ServerPlayer p = prey(h, 11.5, 1, 6.5);
        p.getAbilities().invulnerable = true;
        r.setTarget(p);
        h.succeedWhen(() -> {
            if (r.getTarget() != p) r.setTarget(p);
            double d = Math.sqrt(r.distanceToSqr(p));
            h.assertTrue(d < 2.2, "Restless stuck at " + h.relativeVec(r.position()) + ", " + String.format("%.1f", d)
                    + " from its prey; goals " + r.runningGoals() + ", climbing " + r.onClimbable());
            h.getLevel().getServer().getPlayerList().remove(p);
        });
    }

    /**
     * The real thing: a Restless in the meadow off the breach hunts a player waking in the cabin. It has to come
     * up the slab ramp (the fallen hull plate) and over the sill.
     */
    @GameTest(template = PLATFORM, batch = "slabs_lander", timeoutTicks = 900)
    public static void restlessComesUpTheLanderRamp(GameTestHelper h) {
        landerHunt(h, new BlockPos(2, 0, -22), new BlockPos(2000, 0, 0));
    }

    /** From under the belly, between the landing legs and their slab foot pads. */
    @GameTest(template = PLATFORM, batch = "slabs_lander_belly", timeoutTicks = 1200)
    public static void restlessGetsOutFromUnderTheLander(GameTestHelper h) {
        landerHunt(h, new BlockPos(-11, 0, 1), new BlockPos(2600, 0, 0));
    }

    /** From astern, round the engines and the starboard leg. */
    @GameTest(template = PLATFORM, batch = "slabs_lander_stern", timeoutTicks = 2400)
    public static void restlessComesRoundFromAstern(GameTestHelper h) {
        landerHunt(h, new BlockPos(-40, 0, 6), new BlockPos(3200, 0, 0));
    }

    /** {@code offset} from this test's own (random, fresh each run) spot: the test world persists, and building on last run's wreck spoils it. */
    private static void landerHunt(GameTestHelper h, BlockPos startLocal, BlockPos offset) {
        BlockPos at = h.absolutePos(BlockPos.ZERO).offset(offset);
        var level = h.getLevel();
        // A run that failed (or timed out) never got to its cleanup below, and the test world keeps forced chunks
        // between runs: let go of them first. Each lander hunt has its own batch, so no other test holds any now.
        for (long c : level.getForcedChunks().toLongArray()) {
            var cp = new net.minecraft.world.level.ChunkPos(c);
            level.setChunkForced(cp.x, cp.z, false);
        }
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("crash_site"), at);
        h.assertTrue(start != null, "crash site failed to generate");
        var piece = (com.tmac2k.allclear.worldgen.BuildPiece) start.getPieces().get(0);
        BlockPos wake = piece.origin().offset(com.tmac2k.allclear.worldgen.design.CrashSite.WAKE.rotate(piece.rot()));
        BlockPos outXZ = piece.origin().offset(startLocal.rotate(piece.rot()));
        BlockPos out = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, outXZ);
        var forced = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for (BlockPos c : new BlockPos[] {wake, outXZ})
            for (int dx = -3; dx <= 3; dx++)   // as far as a way round may lead: one that walks out of the ticking chunks just freezes there
                for (int dz = -3; dz <= 3; dz++) {
                    var cp = new net.minecraft.world.level.ChunkPos((c.getX() >> 4) + dx, (c.getZ() >> 4) + dz);
                    if (!forced.contains(cp) && level.setChunkForced(cp.x, cp.z, true)) forced.add(cp);
                }
        // The test world is four blocks deep, and the lander's crater cut right through it: nothing may fall out of the world.
        for (int dx = -56; dx <= 56; dx++)
            for (int dz = -56; dz <= 56; dz++) {
                BlockPos bottom = new BlockPos(wake.getX() + dx, level.getMinBuildHeight(), wake.getZ() + dz);
                if (level.getBlockState(bottom).isAir()) level.setBlock(bottom, Blocks.STONE.defaultBlockState(), 2);
            }
        level.setDayTime(18000);
        RestlessEntity r = ModEntities.RESTLESS.get().create(level);
        r.moveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(r);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().invulnerable = true;
        p.moveTo(wake.getX() + 0.5, wake.getY(), wake.getZ() + 0.5, 0F, 0F);
        r.setTarget(p);
        var back = net.minecraft.world.level.block.Rotation.values()[(4 - piece.rot().ordinal()) % 4];
        var trail = new java.util.ArrayDeque<String>();
        h.succeedWhen(() -> {
            if (r.getTarget() != p) r.setTarget(p);
            double d = Math.sqrt(r.distanceToSqr(p));
            BlockPos local = r.blockPosition().subtract(piece.origin()).rotate(back);
            // Where it has been (every five seconds), so a failure shows the loop it was caught in, not just where it ended.
            if (r.tickCount % 100 == 0) {
                trail.add(local.toShortString() + (r.onClimbable() ? " climb" : "") + (r.onGround() ? "" : " air") + " " + r.runningGoals());
                if (trail.size() > 10) trail.poll();
            }
            var soft = new StringBuilder();
            if (d >= 2.5) for (BlockPos q : BlockPos.betweenClosed(r.blockPosition().offset(-2, -1, -2), r.blockPosition().offset(2, 3, 2)))
                if (com.tmac2k.allclear.story.Shelter.clawable(level, q, level.getBlockState(q))) soft.append(q.subtract(piece.origin()).rotate(back).toShortString()).append("=").append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(q).getBlock()).getPath()).append(" ");
            h.assertTrue(d < 2.5, "Restless stuck at local " + local.toShortString() + " on " + level.getBlockState(r.blockPosition().below()).getBlock()
                    + " in " + level.getBlockState(r.blockPosition()).getBlock() + ", " + String.format("%.1f", d)
                    + " from its prey; goals " + r.runningGoals() + ", climbing " + r.onClimbable() + ", path " + (r.getNavigation().getPath() == null ? "none" : r.getNavigation().getPath().getEndNode()) + "; trail " + trail);
            r.discard();
            h.getLevel().getServer().getPlayerList().remove(p);
            for (var cp : forced) level.setChunkForced(cp.x, cp.z, false);
        });
    }

    /** A low ceiling of top slabs, 1.5 blocks of headroom: the Restless (1.4 tall) fits under it. */
    @GameTest(template = PLATFORM, batch = "slabs_ceiling", timeoutTicks = 300)
    public static void restlessPassesUnderTopSlabs(GameTestHelper h) {
        for (int z = 0; z < 13; z++)
            for (int x = 4; x <= 8; x++) slab(h, x, 2, z, SlabType.TOP);
        hunt(h, 1);
    }
}

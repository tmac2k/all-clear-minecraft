package com.tmac2k.allclear.world;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.design.CrashSite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** World setup hooks: things that happen once, when a world loads or a new one is made. */
public final class WorldEvents {
    private WorldEvents() {}

    /** How close (horizontally) to the world spawn vanilla must have put a player for us to move them into the cabin. */
    private static final double NEAR_SPAWN = 24;

    public static void register(IEventBus bus) {
        bus.addListener(WorldEvents::onLevelLoad);
        bus.addListener(WorldEvents::onCreateSpawn);
        bus.addListener(WorldEvents::onLogin);
        bus.addListener(WorldEvents::onRespawn);
        bus.addListener(WorldEvents::onSpawn);
    }

    /** Work out where the story set pieces go before any chunk is generated (L2, S3, T6). */
    private static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == ServerLevel.OVERWORLD) {
            Anchors.compute(level);
            com.tmac2k.allclear.worldgen.SpawnClearing.watch(level);
            Anchors.setNearBunker(level.getSeed(), AllClearState.ofOverworld(level).has(NEAR_BUNKER_KEY));
        }
    }

    /** Set on worlds made with the guaranteed nearby bunker (game plan 6.1); older worlds keep the rare spread only. */
    public static final String NEAR_BUNKER_KEY = "world_near_bunker";

    private static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ServerLevel.OVERWORLD) return;
        GameRules rules = level.getGameRules();
        // V2: no living humans are left, so no wandering traders and no illager patrols.
        rules.getRule(GameRules.RULE_DO_TRADER_SPAWNING).set(false, level.getServer());
        rules.getRule(GameRules.RULE_DO_PATROL_SPAWNING).set(false, level.getServer());
        com.tmac2k.allclear.story.MissionProfile.onNewWorld(level.getServer());   // E S2: the profile chosen for it
        // Act 0: a world made with this version plays the opening cinematic for each new player.
        // Existing saves never get here, so they keep playing without it.
        AllClearState.get(level).editIntro(intro -> intro.setWorldEligible(true));
        // 6.1: a new world, so none of its ground is generated yet: the nearby bunker can go in.
        AllClearState.get(level).firstTime(NEAR_BUNKER_KEY);
        // The parked skiff gets checked and put right once its ground has generated (SkiffIntegrity).
        AllClearState.get(level).firstTime(com.tmac2k.allclear.skiff.SkiffIntegrity.PENDING);
        Anchors.setNearBunker(level.getSeed(), true);
        long t0 = System.nanoTime();
        wakeInTheLander(level, event);   // generates the crash site and cabin chunks
        com.tmac2k.allclear.worldgen.GenTimings.record("spawn: wake in the lander", System.nanoTime() - t0);
    }

    /**
     * L2: the crash site generates on the spawn chunk (see {@code structure_set/crash_site.json}). Here
     * the spawn point is moved into the lander's cabin, in the aisle between the empty crew seats and
     * facing the torn flank, with no spawn spread, so every new player wakes where the storyboard starts
     * (A1.4).
     */
    private static void wakeInTheLander(ServerLevel level, LevelEvent.CreateSpawnPosition event) {
        var chunkPos = Anchors.get(level.getSeed(), Anchors.CRASH_SITE);
        if (chunkPos.isEmpty()) return;
        Structure crash = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceKey.create(Registries.STRUCTURE, AllClear.id("crash_site")));
        if (crash == null) return;
        // Only the structure start is needed (it holds the piece and so the cabin), not the generated chunk:
        // generating the crash site and cabin chunks here, one at a time on the main thread, took 3-6 s of every
        // new world (fixes plan 4.4). Spawn prep generates them straight after, in parallel.
        StructureStart start = level.getChunk(chunkPos.get().x, chunkPos.get().z,
                net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getStartForStructure(crash);
        if (start == null || !start.isValid() || !(start.getPieces().get(0) instanceof BuildPiece piece)) {
            AllClear.LOGGER.warn("No crash site on the spawn chunk {}; using the normal spawn", chunkPos.get());
            return;
        }
        BlockPos wake = piece.origin().offset(CrashSite.WAKE.rotate(piece.rot()));
        float yaw = piece.rot().rotate(CrashSite.WAKE_FACING).toYRot();
        event.getSettings().setSpawn(wake, yaw);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, level.getServer());
        AllClearState.get(level).setLanderSpawn(wake, yaw);
        event.setCanceled(true);
        AllClear.LOGGER.info("New world: spawn set in the lander cabin at {}", wake);
    }

    /**
     * Vanilla drops a new player on the highest block of the spawn column, which here is the hull's
     * roof. A player joining for the first time is moved down into the cabin instead.
     */
    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) > 0) return;   // not their first time here
        placeInLander(player);
    }

    /** Respawning without a bed lands on the roof too: wake in the cabin again. */
    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        BlockPos bed = player.getRespawnPosition();
        if (bed != null && player.getRespawnDimension() == ServerLevel.OVERWORLD
                && bed.distSqr(player.blockPosition()) < 4 * 4) return;   // woke at their own bed, near the wreck
        placeInLander(player);
    }

    private static void placeInLander(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != ServerLevel.OVERWORLD) return;
        AllClearState state = AllClearState.get(level);
        BlockPos wake = state.getLanderSpawn();
        if (wake == null || !wake.equals(level.getSharedSpawnPos())) return;   // the spawn was moved (/setworldspawn)
        double dx = player.getX() - (wake.getX() + 0.5), dz = player.getZ() - (wake.getZ() + 0.5);
        if (dx * dx + dz * dz > NEAR_SPAWN * NEAR_SPAWN) return;   // a bed or anchor elsewhere
        if (!level.getBlockState(wake).isAir() || !level.getBlockState(wake.above()).isAir()) return;   // built over
        if (level.getBlockState(wake.below()).isAir()) return;   // the refitted Pilgrim has flown: no cabin floor to wake on
        player.teleportTo(level, wake.getX() + 0.5, wake.getY(), wake.getZ() + 0.5, state.getLanderSpawnYaw(), 10F);
    }

    // ---------------------------------------------------------------- nothing spawns inside the wreck

    /** The crash site's piece, per level (looked up once; null if this world has none). */
    private static final java.util.Map<ServerLevel, java.util.Optional<BuildPiece>> CRASH =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /**
     * The Pilgrim's hull is a dark, roofed space, so skeletons and zombies used to spawn in the cargo bay and up
     * in the loft. The lights inside help, but a dark corner always slips through: no natural monster spawns
     * inside the hull at all. Outside it, the meadow is as dangerous as ever; Restless still walk in through
     * the breach.
     */
    private static void onSpawn(net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent event) {
        // Natural spawns only: chunk-generation spawns run on worldgen threads, and they're (all but) never monsters.
        if (event.getSpawnType() != net.minecraft.world.entity.MobSpawnType.NATURAL) return;
        if (!(event.getEntity() instanceof net.minecraft.world.entity.monster.Enemy)) return;
        ServerLevel level = event.getLevel().getLevel();
        if (level.dimension() != ServerLevel.OVERWORLD) return;
        BlockPos at = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (inWreck(level, at)) {
            event.setSpawnCancelled(true);
            event.setCanceled(true);
        }
    }

    /** True inside the Pilgrim's hull at the crash site. */
    public static boolean inWreck(ServerLevel level, BlockPos at) {
        var near = Anchors.block(level.getSeed(), Anchors.CRASH_SITE);
        if (near.isEmpty() || near.get().distManhattan(new BlockPos(at.getX(), near.get().getY(), at.getZ())) > 96) return false;
        BuildPiece piece = CRASH.computeIfAbsent(level, WorldEvents::findCrashPiece).orElse(null);
        return piece != null && CrashSite.inHull(piece.origin(), piece.rot(), at);
    }

    /** The crash site's piece on this world (cached), or null. */
    @org.jetbrains.annotations.Nullable
    public static BuildPiece crashPiece(ServerLevel level) {
        return CRASH.computeIfAbsent(level, WorldEvents::findCrashPiece).orElse(null);
    }

    private static java.util.Optional<BuildPiece> findCrashPiece(ServerLevel level) {
        var chunkPos = Anchors.get(level.getSeed(), Anchors.CRASH_SITE);
        if (chunkPos.isEmpty()) return java.util.Optional.empty();
        Structure crash = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceKey.create(Registries.STRUCTURE, AllClear.id("crash_site")));
        if (crash == null) return java.util.Optional.empty();
        StructureStart start = level.getChunk(chunkPos.get().x, chunkPos.get().z,
                net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getStartForStructure(crash);
        if (start == null || !start.isValid()) return java.util.Optional.empty();
        return start.getPieces().stream().filter(p -> p instanceof BuildPiece b && b.design().equals("crash_site"))
                .map(p -> (BuildPiece) p).findFirst();
    }
}

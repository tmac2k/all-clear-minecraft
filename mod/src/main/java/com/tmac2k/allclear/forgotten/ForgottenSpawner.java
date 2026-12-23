package com.tmac2k.allclear.forgotten;

import com.tmac2k.allclear.entity.ForgottenEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.worldgen.Anchors;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * When and where the Forgotten show up (docs/forgotten-spec.md section 3), and the dogs that bark at them
 * (counterplay 4). Every 10 seconds of overworld daytime, each player has a {@link ForgottenConfig#spawnChance()}
 * chance of a group of 1 to 3 appearing 24 to 40 blocks away, somewhere the player isn't looking, on dry
 * ground under open sky. Not before {@link ForgottenConfig#firstDay()}, never within 128 blocks of the
 * settlement (they keep away from the Facsimiles), at most {@link ForgottenConfig#maxPerPlayer()} near a
 * player, and a cooldown between groups.
 */
public final class ForgottenSpawner {
    private static final int PERIOD = 200;
    private static final int SETTLEMENT_CLEARANCE = 128;
    /** Without the radio call, they still turn up from this day on. */
    static final int STORY_FALLBACK_DAY = 4;
    /** No spawning this close to a container or bed: never inside someone's walls. */
    private static final int HOME_CLEARANCE = 12;
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    private ForgottenSpawner() {}

    public static void register(IEventBus bus) {
        bus.addListener(ForgottenSpawner::onTick);
        bus.addListener(ForgottenSpawner::onJoin);
        bus.addListener(ForgottenSpawner::onOpen);
        bus.addListener(ForgottenSpawner::onPlayerTick);
        bus.addListener((ServerStoppedEvent e) -> { NEXT.clear(); NEXT_RAID.clear(); });   // game times belong to one world
    }

    private static void onTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % PERIOD != 0 || !ForgottenConfig.enabled()) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !canSpawnNear(level, p)) continue;
            long now = level.getGameTime();
            if (NEXT.getOrDefault(p.getUUID(), 0L) > now) continue;
            if (level.random.nextDouble() >= ForgottenConfig.spawnChance()) continue;
            if (spawnGroup(level, p) > 0) NEXT.put(p.getUUID(), now + ForgottenConfig.groupCooldownTicks());
        }
        // Night raids on the Pilgrim.
        if (!ForgottenConfig.nightRaids()) return;
        Wreck wreck = null;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !raidTime(level, p)) continue;
            if (wreck == null && (wreck = wreck(level)) == null) return;
            if (p.distanceToSqr(wreck.centre().getCenter()) > RAID_RANGE * RAID_RANGE) continue;
            long now = level.getGameTime();
            if (NEXT_RAID.getOrDefault(p.getUUID(), 0L) > now) continue;
            if (level.random.nextDouble() >= ForgottenConfig.nightRaidChance()) continue;
            if (spawnRaid(level, p, wreck) > 0) NEXT_RAID.put(p.getUUID(), now + RAID_COOLDOWN);
        }
    }

    // ---- night raids on the Pilgrim --------------------------------------------------------------------

    /** A player this close to the wreck at night draws a raid. */
    static final int RAID_RANGE = 96;
    /** Raiders show up this far from the wreck's middle, and circle it this close. */
    static final int RAID_SPAWN_MIN = 34, RAID_SPAWN_MAX = 46;
    /** Ticks between raiding groups for one player: two or three a night. */
    static final int RAID_COOLDOWN = 20 * 150;
    private static final Map<UUID, Long> NEXT_RAID = new HashMap<>();

    /** Where the raiders go: the middle of the wreck, and the cabin aisle inside it (where a player wakes). */
    public record Wreck(BlockPos centre, BlockPos inside) {}

    /**
     * This world's Pilgrim, while she still lies (or stands) in her berth: her cabin aisle has a floor and a roof over it.
     * Null once she has flown off, or with no crash site.
     */
    @org.jetbrains.annotations.Nullable
    public static Wreck wreck(ServerLevel level) {
        var piece = com.tmac2k.allclear.world.WorldEvents.crashPiece(level);
        if (piece == null) return null;
        BlockPos inside = piece.origin().offset(com.tmac2k.allclear.worldgen.design.CrashSite.WAKE.rotate(piece.rot()));
        if (!level.isLoaded(inside) || !level.getBlockState(inside.below()).isSolid() || level.canSeeSky(inside)) return null;
        BlockPos centre = com.tmac2k.allclear.worldgen.design.PilgrimRefit.box(piece.origin(), piece.rot()).getCenter();
        return new Wreck(new BlockPos(centre.getX(), inside.getY(), centre.getZ()), inside);
    }

    /** Night, late enough in the game and the story (as for day groups), and not in the settlement's shelter. */
    static boolean raidTime(ServerLevel level, ServerPlayer p) {
        long t = level.getDayTime();
        if (t / 24000L < ForgottenConfig.firstDay() || t % 24000L < 13000L || t % 24000L > 22800L) return false;
        return com.tmac2k.allclear.story.Story.has(p, "radio_called") || t / 24000L >= STORY_FALLBACK_DAY;
    }

    /**
     * A raiding group of 3 to 5 out of the dark, on the far side of the wreck from where the player is looking: they
     * close in and circle her, and the first (sometimes a second) slips inside. Returns how many appeared.
     */
    public static int spawnRaid(ServerLevel level, ServerPlayer p, Wreck wreck) {
        RandomSource r = level.random;
        int room = ForgottenConfig.nightMaxNearShip()
                - level.getEntitiesOfClass(ForgottenEntity.class, new net.minecraft.world.phys.AABB(wreck.centre()).inflate(RAID_RANGE)).size();
        int size = Math.min(room, 3 + r.nextInt(3));
        for (int attempt = 0; attempt < 10 && size > 0; attempt++) {
            double a = r.nextDouble() * Math.PI * 2, dist = RAID_SPAWN_MIN + r.nextDouble() * (RAID_SPAWN_MAX - RAID_SPAWN_MIN);
            BlockPos at = spot(level, wreck.centre().getX() + Mth.floor(Math.cos(a) * dist), wreck.centre().getZ() + Mth.floor(Math.sin(a) * dist));
            if (at == null || seenFrom(level, p, at) || at.distSqr(p.blockPosition()) < 20 * 20) continue;
            int made = 0;
            for (int i = 0; i < size; i++) {
                BlockPos s = i == 0 ? at : spot(level, at.getX() + r.nextInt(9) - 4, at.getZ() + r.nextInt(9) - 4);
                if (s == null) continue;
                ForgottenEntity f = ModEntities.FORGOTTEN.get().create(level);
                if (f == null) continue;
                f.moveTo(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, r.nextFloat() * 360F, 0F);
                f.finalizeSpawn(level, level.getCurrentDifficultyAt(s), MobSpawnType.EVENT, null);
                f.raid(wreck.centre(), wreck.inside(), made == 0 || made == 1 && r.nextFloat() < 0.5F);
                level.addFreshEntity(f);
                made++;
            }
            if (made > 0) com.tmac2k.allclear.AllClear.LOGGER.info("[FORGOTTEN] night raid on the Pilgrim: {} from {}", made, at);
            return made;
        }
        return 0;
    }

    /**
     * Daytime, late enough in the game, away from the settlement, and room under the cap. Not before the player's
     * radio call has told them there are survivors (or day {@link #STORY_FALLBACK_DAY} for a player who skips it),
     * so the first days stay alone (review 0156).
     */
    public static boolean canSpawnNear(ServerLevel level, ServerPlayer p) {
        if (!timeAllows(level.getDayTime())) return false;
        if (com.tmac2k.allclear.story.Horizon.near(level, p.blockPosition(), 150)) return false;   // the ear is the Restless's
        if (!com.tmac2k.allclear.story.Story.has(p, "radio_called") && level.getDayTime() / 24000L < STORY_FALLBACK_DAY) return false;
        var settlement = Anchors.block(level.getSeed(), Anchors.SETTLEMENT);
        if (settlement.isPresent()) {
            double dx = settlement.get().getX() + 0.5 - p.getX(), dz = settlement.get().getZ() + 0.5 - p.getZ();
            if (dx * dx + dz * dz < SETTLEMENT_CLEARANCE * SETTLEMENT_CLEARANCE) return false;
        }
        int near = level.getEntitiesOfClass(ForgottenEntity.class, p.getBoundingBox().inflate(96)).size();
        return near < ForgottenConfig.maxPerPlayer();
    }

    /** Day and dusk only, and not before {@link ForgottenConfig#firstDay()}. */
    public static boolean timeAllows(long dayTime) {
        return dayTime / 24000L >= ForgottenConfig.firstDay() && dayTime % 24000L <= 12500L;
    }

    /** Spawns a group behind or beside the player; returns how many appeared. */
    public static int spawnGroup(ServerLevel level, ServerPlayer p) {
        RandomSource r = level.random;
        int room = ForgottenConfig.maxPerPlayer() - level.getEntitiesOfClass(ForgottenEntity.class, p.getBoundingBox().inflate(96)).size();
        int size = Math.min(room, 1 + r.nextInt(3));
        for (int attempt = 0; attempt < 8 && size > 0; attempt++) {
            float yaw = p.getYRot() + 180F + (r.nextFloat() - 0.5F) * 200F;   // mostly behind the player
            double dist = 24 + r.nextDouble() * 16;
            int x = Mth.floor(p.getX() - Mth.sin(yaw * Mth.DEG_TO_RAD) * dist);
            int z = Mth.floor(p.getZ() + Mth.cos(yaw * Mth.DEG_TO_RAD) * dist);
            BlockPos at = spot(level, x, z);
            if (at == null || seenFrom(level, p, at) || nearHome(level, at)) continue;
            int made = 0;
            for (int i = 0; i < size; i++) {
                BlockPos s = i == 0 ? at : spot(level, at.getX() + r.nextInt(7) - 3, at.getZ() + r.nextInt(7) - 3);
                if (s == null) continue;
                ForgottenEntity f = ModEntities.FORGOTTEN.get().create(level);
                if (f == null) continue;
                f.moveTo(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, r.nextFloat() * 360F, 0F);
                f.finalizeSpawn(level, level.getCurrentDifficultyAt(s), MobSpawnType.EVENT, null);
                level.addFreshEntity(f);
                made++;
            }
            return made;
        }
        return 0;
    }

    /** Dry, solid ground under open sky, with room to stand. */
    static BlockPos spot(Level level, int x, int z) {
        if (!level.hasChunk(x >> 4, z >> 4)) return null;
        if (com.tmac2k.allclear.sky.Ship.overShip(level, x, z)) return null;   // the Porchlight's roof is not ground
        if (com.tmac2k.allclear.sky.Canopy.over(level, x, z)) return null;   // nor CANOPY's
        if (level instanceof net.minecraft.server.level.ServerLevel sl && com.tmac2k.allclear.world.Net.near(sl.getSeed(), x, z, 8)) return null;   // nor the net's stations
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos pos = new BlockPos(x, y, z);
        BlockState below = level.getBlockState(pos.below());
        if (!below.isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP) || !level.getFluidState(pos.below()).isEmpty()) return null;
        if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) return null;
        return pos;
    }

    /** A container or bed close by: someone lives here, maybe inside walls with no roof. */
    static boolean nearHome(Level level, BlockPos at) {
        for (int cx = (at.getX() - HOME_CLEARANCE) >> 4; cx <= (at.getX() + HOME_CLEARANCE) >> 4; cx++)
            for (int cz = (at.getZ() - HOME_CLEARANCE) >> 4; cz <= (at.getZ() + HOME_CLEARANCE) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (var be : chunk.getBlockEntities().values()) {
                    if (be.getBlockPos().distSqr(at) > HOME_CLEARANCE * HOME_CLEARANCE) continue;
                    if (be instanceof net.minecraft.world.Container || be instanceof net.minecraft.world.level.block.entity.BedBlockEntity) return true;
                }
            }
        return false;
    }

    static boolean seenFrom(Level level, ServerPlayer p, BlockPos at) {
        Vec3 eye = p.getEyePosition();
        Vec3 target = Vec3.atCenterOf(at.above());
        Vec3 to = target.subtract(eye).normalize();
        if (p.getViewVector(1F).dot(to) < 0.3) return false;
        return level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    /** Opening a robbed container: says what went, once, and the first time a thought about the open door. */
    private static void onOpen(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof ServerPlayer player)) return;
        var be = event.getLevel().getBlockEntity(event.getPos());
        if (be == null || !be.getPersistentData().contains(ForgottenEntity.ROBBED)) return;
        var robbed = be.getPersistentData().getCompound(ForgottenEntity.ROBBED);
        be.getPersistentData().remove(ForgottenEntity.ROBBED);
        be.setChanged();
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(robbed.getString("Item")));
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.forgotten.robbed",
                robbed.getInt("Count"), new net.minecraft.world.item.ItemStack(item).getHoverName()), true);
        com.tmac2k.allclear.story.Thoughts.think(player, "forgotten_robbed");
    }

    /** The first time a player sees one: two thoughts, who they are and what to do about them. */
    private static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 30) return;
        if (com.tmac2k.allclear.story.Thoughts.had(player, "forgotten")) return;
        for (ForgottenEntity f : player.serverLevel().getEntitiesOfClass(ForgottenEntity.class, player.getBoundingBox().inflate(24))) {
            if (player.hasLineOfSight(f)) {
                com.tmac2k.allclear.story.Thoughts.think(player, "forgotten");
                com.tmac2k.allclear.story.Story.award(player, "forgotten_seen");   // the bestiary entry in the quest book
                com.tmac2k.allclear.story.Story.stewardForgotten(player);
                com.tmac2k.allclear.story.Thoughts.think(player, "forgotten_doors");
                return;
            }
        }
    }

    /** Tamed dogs chase off any Forgotten carrying something off, growling; the bite only makes it drop it (see hurt). */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Wolf wolf)) return;
        wolf.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(wolf, ForgottenEntity.class, 10, true, false,
                e -> wolf.isTame() && !wolf.isOrderedToSit() && e instanceof ForgottenEntity f && f.carrying()) {
            @Override
            public void start() {
                super.start();
                wolf.playSound(SoundEvents.WOLF_GROWL, 1.0F, 1.0F);
            }
        });
    }
}

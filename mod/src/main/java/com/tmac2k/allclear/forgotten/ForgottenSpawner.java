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
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    private ForgottenSpawner() {}

    public static void register(IEventBus bus) {
        bus.addListener(ForgottenSpawner::onTick);
        bus.addListener(ForgottenSpawner::onJoin);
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
    }

    /** Daytime, late enough in the game, away from the settlement, and room under the cap. */
    public static boolean canSpawnNear(ServerLevel level, ServerPlayer p) {
        if (!timeAllows(level.getDayTime())) return false;
        var settlement = Anchors.block(level.getSeed(), Anchors.SETTLEMENT);
        if (settlement.isPresent() && settlement.get().distToCenterSqr(p.position()) < SETTLEMENT_CLEARANCE * SETTLEMENT_CLEARANCE) return false;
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
            if (at == null || seenFrom(level, p, at)) continue;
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
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos pos = new BlockPos(x, y, z);
        BlockState below = level.getBlockState(pos.below());
        if (!below.isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP) || !level.getFluidState(pos.below()).isEmpty()) return null;
        if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) return null;
        return pos;
    }

    static boolean seenFrom(Level level, ServerPlayer p, BlockPos at) {
        Vec3 eye = p.getEyePosition();
        Vec3 target = Vec3.atCenterOf(at.above());
        Vec3 to = target.subtract(eye).normalize();
        if (p.getViewVector(1F).dot(to) < 0.3) return false;
        return level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    /** Tamed dogs go for any Forgotten in sight, barking as they do. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Wolf wolf)) return;
        wolf.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(wolf, ForgottenEntity.class, 10, true, false,
                e -> wolf.isTame() && !wolf.isOrderedToSit()) {
            @Override
            public void start() {
                super.start();
                wolf.playSound(SoundEvents.WOLF_GROWL, 1.0F, 1.0F);
            }
        });
    }
}

package com.tmac2k.allclear.entity.ai;

import com.mojang.authlib.GameProfile;
import com.tmac2k.allclear.AllClear;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fun review P1-11: the Burrower's way in. Hunting someone it can't reach, with a built wall straight in the
 * way, it digs a shaft at the foot of the wall, tunnels under it and comes up the other side, slow and head
 * first ({@link #EMERGE_TICKS}). The tunnel runs {@link #DEPTH} blocks under the ground line (it leaves the
 * top layer under the wall as a roof), and only through natural soft ground ({@link #BURROWABLE}: dirt, grass,
 * sand, gravel, clay). One stone, cobble, plank or brick block in the way and it won't start: a foundation
 * 2 deep stops it.
 *
 * <p>Design review: only a wall with something built in it (not a natural step, a tree trunk or a
 * cliff) is worth going under; a quarry up a pillar, on a roof or in a boat isn't; {@link #MAX_TUNNELS} a
 * night per Burrower; every block it digs is checked against claims ({@link #mayBreakAt}) and put back as it
 * was at dawn, or a minute after the Burrower dies ({@link Refills}).
 */
public class BurrowGoal extends Goal {
    public static final TagKey<Block> BURROWABLE = TagKey.create(Registries.BLOCK, AllClear.id("burrowable"));
    /** How far below the ground line the tunnel's floor block-row starts: it occupies y-2 and y-3 of its feet. */
    public static final int DEPTH = 3;
    /** Tunnels a Burrower may dig a night, and the pause at the exit before it climbs out. */
    public static final int MAX_TUNNELS = 2, EMERGE_TICKS = 20;
    static final int DIG_TICKS = 14, SCAN = 6, MAX_WALL = 4, CRAWL_TICKS = 160;

    private final com.tmac2k.allclear.entity.RestlessEntity mob;
    @Nullable private List<BlockPos> cells;
    private List<Vec3> stands = List.of();
    private BlockPos exit = BlockPos.ZERO;
    private Direction dir = Direction.NORTH;
    private int groundY;
    private int step, progress, stuck, crawl, cooldown, nextCheck, emerge;
    private int failedAt = -1000;
    private long tunnelNight = -1;
    private int tunnels;

    public BurrowGoal(com.tmac2k.allclear.entity.RestlessEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    /** No way under from here lately: the Burrower falls back to clawing. */
    public boolean blockedRecently() {
        return mob.tickCount - failedAt < 60;
    }

    /** Tunnels started tonight. */
    public int tunnelsTonight() {
        return tunnelNight == night() ? tunnels : 0;
    }

    private long night() {
        return mob.level().getDayTime() / 24000L;
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) { cooldown--; return false; }
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || mob.distanceToSqr(target) > 20 * 20 || !mob.onGround()) return false;
        if (mob.tickCount < nextCheck) return false;
        nextCheck = mob.tickCount + 10;
        Path path = mob.getNavigation().createPath(target, 0);
        if (path != null && path.canReach()) return false;
        // Up a pillar, on a roof, in a boat: a tunnel won't get it there.
        boolean worthIt = !target.isPassenger() && target.getY() <= mob.getY() + 1.5 && tunnelsTonight() < MAX_TUNNELS;
        if (!worthIt || !net.neoforged.neoforge.event.EventHooks.canEntityGrief(mob.level(), mob) || !plan(target)) {
            failedAt = mob.tickCount;
            cooldown = 40;
            return false;
        }
        return true;
    }

    /** Can it dig here? Air and loose plants yes, natural soft ground yes, water and everything built or hard no. */
    public static boolean diggable(Level level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (!s.getFluidState().isEmpty()) return false;
        if (s.isAir() || s.is(BURROWABLE)) return true;
        return s.canBeReplaced() && s.getCollisionShape(level, p).isEmpty();
    }

    /**
     * Ground as the world made it: earth, sand, stone, ore, ice and snow, standing tree trunks and leaves. A wall
     * of nothing else is a slope, a cliff or a tree, not something built, and not worth going under.
     */
    public static boolean natural(BlockState s) {
        if (s.is(BURROWABLE) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.LEAVES) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE)
                || s.is(BlockTags.TERRACOTTA) || s.is(net.neoforged.neoforge.common.Tags.Blocks.ORES)
                || s.is(net.neoforged.neoforge.common.Tags.Blocks.GRAVELS) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE)
                || s.is(Blocks.CACTUS) || s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON) || s.is(Blocks.MUSHROOM_STEM)
                || s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.BAMBOO)) return true;
        // A trunk stands upright and isn't stripped; logs laid on their side or stripped are a cabin wall.
        return s.is(BlockTags.LOGS) && s.hasProperty(BlockStateProperties.AXIS)
                && s.getValue(BlockStateProperties.AXIS) == Direction.Axis.Y
                && !BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().startsWith("stripped_");
    }

    private static final GameProfile BREAKER = new GameProfile(UUID.fromString("5e8b1c2a-7d4f-4c1e-9a3b-0c6d2f8e4a17"), "[AllClear Restless]");

    /**
     * May {@code breaker} (a mob, or what it threw) break the block at {@code pos}? The mob-griefing rule first, then the
     * block-break event a claim or protection mod listens to (FTB Chunks, the port's own protection...), fired by a
     * fake player standing where the breaker is: the usual way a machine or mob asks before breaking a block.
     */
    public static boolean mayBreakAt(Entity breaker, BlockPos pos) {
        if (!(breaker.level() instanceof ServerLevel level)) return false;
        if (com.tmac2k.allclear.story.CradleDefence.keeps(level, pos, level.getBlockState(pos))) return false;
        if (!net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, breaker)) return false;
        var fake = FakePlayerFactory.get(level, BREAKER);
        fake.moveTo(breaker.getX(), breaker.getY(), breaker.getZ(), breaker.getYRot(), breaker.getXRot());
        return !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), fake)).isCanceled();
    }

    private boolean open(BlockPos p) {
        return mob.level().getBlockState(p).getCollisionShape(mob.level(), p).isEmpty();
    }

    private boolean blocked(BlockPos column) {
        return !open(column) || !open(column.above());
    }

    /** Something built in this wall column (a placed or crafted block where it stops the way). */
    private boolean built(BlockPos column) {
        for (BlockPos p : new BlockPos[] {column, column.above()})
            if (!open(p) && !natural(mob.level().getBlockState(p))) return true;
        return false;
    }

    /** Lays out the dig: shaft down at the wall's foot, along under it, shaft up past it. False if any of it won't dig. */
    private boolean plan(LivingEntity target) {
        BlockPos start = mob.blockPosition();
        groundY = start.getY();
        double dx = target.getX() - mob.getX(), dz = target.getZ() - mob.getZ();
        dir = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        int wallStart = -1;
        for (int i = 1; i <= SCAN && wallStart < 0; i++) if (blocked(start.relative(dir, i))) wallStart = i;
        if (wallStart < 0) return false;   // nothing in the way along this line
        int wallEnd = -1;
        for (int i = wallStart + 1; i <= wallStart + MAX_WALL && wallEnd < 0; i++) if (!blocked(start.relative(dir, i))) wallEnd = i;
        if (wallEnd < 0) return false;   // too thick
        boolean built = false;
        for (int i = wallStart; i < wallEnd && !built; i++) built = built(start.relative(dir, i));
        if (!built) return false;   // a natural step, a trunk, a bank: it climbs or goes round
        BlockPos entry = start.relative(dir, wallStart - 1);
        exit = start.relative(dir, wallEnd);
        List<BlockPos> c = new ArrayList<>();
        List<Vec3> s = new ArrayList<>();
        for (int d = 1; d <= DEPTH; d++) { c.add(entry.below(d)); s.add(Vec3.atBottomCenterOf(entry)); }
        for (int i = wallStart; i < wallEnd; i++) {
            BlockPos col = start.relative(dir, i);
            Vec3 from = Vec3.atBottomCenterOf(start.relative(dir, i - 1));
            for (int d = DEPTH; d >= DEPTH - 1; d--) { c.add(col.below(d)); s.add(from); }
        }
        Vec3 last = Vec3.atBottomCenterOf(start.relative(dir, wallEnd - 1));
        for (int d = DEPTH; d >= 1; d--) { c.add(exit.below(d)); s.add(last); }
        for (BlockPos p : c) {
            if (!diggable(mob.level(), p)) return false;
            if (!mob.level().getBlockState(p).isAir() && !mayBreakAt(mob, p)) return false;   // claimed ground
        }
        cells = c;
        stands = s;
        return true;
    }

    @Override
    public void start() {
        step = 0;
        progress = 0;
        stuck = 0;
        crawl = 0;
        emerge = 0;
        long n = night();
        if (tunnelNight != n) { tunnelNight = n; tunnels = 0; }
        tunnels++;
        mob.getNavigation().stop();
    }

    @Override
    public boolean canContinueToUse() {
        if (cells == null || mob.getTarget() == null || !mob.getTarget().isAlive()) return false;
        if (step < cells.size()) return true;
        boolean out = crawl > 10 && mob.getY() >= groundY - 0.1;   // back up at ground level, past the wall
        return !out && crawl < CRAWL_TICKS;
    }

    @Override
    public void stop() {
        cells = null;
        cooldown = 20;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        double x = a.x - b.x, z = a.z - b.z;
        return Math.sqrt(x * x + z * z);
    }

    @Override
    public void tick() {
        if (cells == null) return;
        if (step < cells.size()) {
            BlockPos cell = cells.get(step);
            Vec3 stand = stands.get(step);
            if (horizontal(mob.position(), stand) > 0.6 && stuck < 60) {
                stuck++;
                if (stuck % 10 == 1) mob.headFor(stand.x, mob.getY(), stand.z, 0.8);
                return;
            }
            mob.getLookControl().setLookAt(cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5);
            BlockState s = mob.level().getBlockState(cell);
            if (s.isAir()) { next(); return; }
            progress++;
            if (progress % 5 == 0 && mob.level() instanceof ServerLevel sl) {
                mob.swing(InteractionHand.MAIN_HAND);
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), cell.getX() + 0.5, cell.getY() + 1.0, cell.getZ() + 0.5,
                        6, 0.3, 0.1, 0.3, 0.05);
                var sound = s.getSoundType(mob.level(), cell, mob);
                mob.level().playSound(null, cell, sound.getHitSound(), SoundSource.HOSTILE, 0.7F, 0.7F);
            }
            if (progress >= DIG_TICKS) {
                // Someone put a block in the way, or the ground is claimed: give up here.
                if (!diggable(mob.level(), cell) || !mayBreakAt(mob, cell)) {
                    failedAt = mob.tickCount;
                    cells = null;
                    return;
                }
                if (mob.level() instanceof ServerLevel sl) Refills.record(sl, cell, s, mob.getUUID());
                mob.level().destroyBlock(cell, false, mob);
                next();
            }
            return;
        }
        // Dug through: along the tunnel and up the far shaft (it climbs), with a pause at the foot of the exit.
        crawl++;
        if (emerge < EMERGE_TICKS && horizontal(mob.position(), Vec3.atBottomCenterOf(exit)) < 0.7 && mob.getY() < groundY - 0.5) {
            if (emerge == 0) mob.playSound(com.tmac2k.allclear.registry.ModSounds.RESTLESS_SNIFF.get(), 1.0F, 0.6F);
            emerge++;
            mob.getNavigation().stop();
            mob.setDeltaMovement(0, Math.min(0, mob.getDeltaMovement().y), 0);
            mob.getLookControl().setLookAt(exit.getX() + 0.5, groundY + 1.5, exit.getZ() + 0.5);
            if (emerge % 5 == 0 && mob.level() instanceof ServerLevel sl) {
                BlockState earth = mob.level().getBlockState(exit.below(DEPTH + 1));
                if (earth.isAir()) earth = Blocks.DIRT.defaultBlockState();
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, earth), exit.getX() + 0.5, groundY + 0.1, exit.getZ() + 0.5,
                        5, 0.3, 0.05, 0.3, 0.05);
            }
            return;
        }
        Vec3 out = Vec3.atBottomCenterOf(exit).add(dir.getStepX() * 1.5, 0, dir.getStepZ() * 1.5);
        if (crawl % 10 == 1) mob.headFor(out.x, groundY, out.z, 1.0);
    }

    private void next() {
        step++;
        progress = 0;
        stuck = 0;
    }

    /**
     * The holes Burrowers dig, put back as they were: at the next dawn after the dig, or {@link #AFTER_DEATH}
     * ticks after the Burrower that dug them dies, whichever is first. A cell someone has since filled is left
     * alone; one with someone standing in it waits. Kept in memory: a restart forgets open holes.
     */
    @EventBusSubscriber(modid = AllClear.MODID)
    public static final class Refills {
        public static final int AFTER_DEATH = 1200;
        private record Dug(BlockPos pos, BlockState state, UUID by, long dugAt, long dawnAt) {}
        private static final Map<ResourceKey<Level>, List<Dug>> DUG = new HashMap<>();
        private static final Map<UUID, Long> DIED = new HashMap<>();

        private Refills() {}

        static void record(ServerLevel level, BlockPos pos, BlockState state, UUID by) {
            long now = level.getDayTime();
            DUG.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(new Dug(pos.immutable(), state, by, now, (now / 24000L + 1) * 24000L));
        }

        /** A Burrower died: its holes close {@link #AFTER_DEATH} ticks from now (if dawn doesn't close them first). */
        public static void ownerDied(ServerLevel level, UUID by) {
            DIED.put(by, level.getGameTime() + AFTER_DEATH);
        }

        /** Dug cells still waiting to be put back in this level (for tests). */
        public static int pending(ServerLevel level) {
            return DUG.getOrDefault(level.dimension(), List.of()).size();
        }

        private static boolean due(ServerLevel level, Dug d) {
            long day = level.getDayTime();
            Long died = DIED.get(d.by());
            return day >= d.dawnAt() || day < d.dugAt() || died != null && level.getGameTime() >= died;
        }

        /** Puts one cell back; false if it has to wait (someone in it). */
        private static boolean refill(ServerLevel level, Dug d) {
            BlockState now = level.getBlockState(d.pos());
            boolean open = now.isAir() || now.canBeReplaced() && now.getCollisionShape(level, d.pos()).isEmpty() && now.getFluidState().isEmpty();
            if (!open) return true;   // filled since: leave it
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(d.pos())).isEmpty()) return false;
            level.setBlockAndUpdate(d.pos(), d.state());
            return true;
        }

        @SubscribeEvent
        public static void onLevelTick(LevelTickEvent.Post event) {
            if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
            List<Dug> dug = DUG.get(level.dimension());
            if (dug == null || dug.isEmpty()) return;
            // Deepest first, so sand and gravel put back sit on something.
            List<Dug> ready = new ArrayList<>();
            for (Dug d : dug) if (due(level, d) && level.isLoaded(d.pos())) ready.add(d);
            if (ready.isEmpty()) return;
            ready.sort(Comparator.comparingInt(d -> d.pos().getY()));
            for (Dug d : ready) if (refill(level, d)) dug.remove(d);
            DIED.keySet().removeIf(id -> DUG.values().stream().flatMap(List::stream).noneMatch(d -> d.by().equals(id)));
        }

        @SubscribeEvent
        public static void onStopping(ServerStoppingEvent event) {
            DUG.clear();
            DIED.clear();
        }
    }
}

package com.tmac2k.allclear.story;

import com.tmac2k.allclear.block.RelayServicePortBlockEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * B8: the engineer's cut. Arm a relay's service port (the relays open for you, a full Vigil suit) and pour power into
 * it until STEWARD's line gives: 12,000,000 FE at up to 10,000 FE/t. A long-range relay of your own within 32 blocks
 * jams it (progress per FE doubled, or a flat 1,500 FE/t with no power at all). Technicians walk out to undo it; at
 * each quarter an escort comes. At 100% the relay burns out exactly as if you'd held it.
 */
public final class EngineerCut {
    private EngineerCut() {}

    public static final long TOTAL = 12_000_000L;
    public static final int CAP = 10_000, FLOOR = 1_000, JAM_FLAT = 1_500, JAM_RANGE = 32, TECH_EVERY = 800, TECH_MAX = 6,
            REPAIR_TICKS = 100, REFUSE_TICKS = 200, BAR_RANGE = 64;
    public static final float REPAIR_COST = 0.15F, DECAY = 0.002F;
    static final String PORT_KEY = "facility_port:", TECH_TAG = "allclear_technician";

    /** Where relay {@code i}'s port stands: two blocks from the breaker, toward the Facility, on the ground. */
    static BlockPos portSite(ServerLevel level, BlockPos br, BlockPos c) {
        double dx = c.getX() - br.getX(), dz = c.getZ() - br.getZ(), len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
        int x = br.getX() + (int) Math.round(dx / len * 3), z = br.getZ() + (int) Math.round(dz / len * 3);
        return FacilityDefenses.ground(level, x, z);
    }

    /**
     * Where the port goes in the substation's side wall: the right-hand wall, level with the breaker, so a cable can
     * run to its outer face. Found from the building itself (the hex panel at the roof's centre and the glossy wall),
     * so it works for every relay already built. Null if the building isn't as placed.
     */
    public static BlockPos wallSite(ServerLevel level, BlockPos br) {
        BlockPos back = br.below();
        for (net.minecraft.core.Direction front : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos g = back.relative(front);
            BlockPos wall = g.relative(front.getClockWise(), 2).above();
            if (level.getBlockState(g.above(3)).is(ModBlocks.STEWARD_HEX_PANEL.get())
                    && (level.getBlockState(wall).is(ModBlocks.BLACK_GLOSSY_PANEL.get()) || level.getBlockState(wall).is(ModBlocks.RELAY_SERVICE_PORT.get())))
                return wall;
        }
        return null;
    }

    /**
     * From {@code FacilityDefenses.ensure}: every live relay gets its port once, set into its wall (old worlds too).
     * A free-standing port from 0.0.166 moves into the wall unless a feed is running through it.
     */
    static void ensurePort(ServerLevel level, int i, BlockPos br, BlockPos c) {
        AllClearState st = AllClearState.get(level);
        if (FacilityDefenses.cut(level, i) || !level.hasChunkAt(br)) return;
        BlockPos wall = wallSite(level, br);
        Optional<BlockPos> had = port(level, i);
        if (had.isPresent()) {
            if (wall == null || had.get().equals(wall) || !level.hasChunkAt(had.get())) return;
            if (level.getBlockEntity(had.get()) instanceof RelayServicePortBlockEntity old && old.armed) return;
            if (level.getBlockState(had.get()).is(ModBlocks.RELAY_SERVICE_PORT.get())) level.removeBlock(had.get(), false);
            st.forgetOnce(PORT_KEY + i + ":" + had.get().asLong());
        }
        BlockPos at = wall != null ? wall : portSite(level, br, c);
        if (!level.hasChunkAt(at)) return;
        place(level, i, at);
    }

    public static void place(ServerLevel level, int i, BlockPos at) {
        level.setBlockAndUpdate(at, ModBlocks.RELAY_SERVICE_PORT.get().defaultBlockState());
        if (level.getBlockEntity(at) instanceof RelayServicePortBlockEntity be) {
            be.relay = i;
            be.setChanged();
        }
        AllClearState.get(level).firstTime(PORT_KEY + i + ":" + at.asLong());
    }

    public static Optional<BlockPos> port(ServerLevel level, int i) {
        for (String k : AllClearState.get(level).keysStarting(PORT_KEY + i + ":"))
            return Optional.of(BlockPos.of(Long.parseLong(k.substring(k.lastIndexOf(':') + 1))));
        return Optional.empty();
    }

    // ---------------------------------------------------------------- arming

    /** Use the port. Returns true when this use armed it. */
    public static boolean arm(ServerPlayer p, RelayServicePortBlockEntity be) {
        ServerLevel level = p.serverLevel();
        int i = be.relay;
        if (i < 0 || FacilityDefenses.cut(level, i)) return false;
        if (be.armed) {
            p.displayClientMessage(Component.translatable("message.allclear.feed.progress", percent(be)).withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        boolean creative = p.gameMode.isCreative();
        if (!creative && !FacilityDefenses.authorised(p)) {
            p.displayClientMessage(Component.translatable("message.allclear.perimeter.relay_early").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (!creative && SuitGates.suitTier(p) < SuitGates.VIGIL) {
            p.displayClientMessage(Component.translatable("message.allclear.perimeter.relay_locked").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (FacilityDefenses.overriding(level, i)) {
            p.displayClientMessage(Component.translatable("message.allclear.feed.busy").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        be.armed = true;
        be.armer = p.getUUID();
        be.setChanged();
        level.playSound(null, be.getBlockPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 1.2F);
        Thoughts.think(p, "feed_armed");
        Thoughts.say(p, "steward_feed_start", Thoughts.STEWARD);
        StoryRecord.emit(p, "perimeter", "what", "feed", "relay", i);
        return true;
    }

    public static int percent(RelayServicePortBlockEntity be) {
        return (int) Math.min(100, be.progress * 100 / TOTAL);
    }

    /** A player-placed long-range relay within 32 blocks. */
    public static boolean jammed(ServerLevel level, BlockPos port) {
        for (BlockPos b : BlockPos.betweenClosed(port.offset(-JAM_RANGE, -8, -JAM_RANGE), port.offset(JAM_RANGE, 8, JAM_RANGE)))
            if (level.getBlockState(b).is(com.tmac2k.allclear.registry.StoryItems.RELAY.get())) return true;
        return false;
    }

    // ---------------------------------------------------------------- the feed

    /** Each tick of an armed port (only while its chunk is loaded: unloaded, it simply pauses). */
    public static void tick(ServerLevel level, RelayServicePortBlockEntity be) {
        BlockPos at = be.getBlockPos();
        int i = be.relay;
        if (i < 0 || FacilityDefenses.cut(level, i) || FacilityDefenses.down(level)) { disarm(be); return; }
        be.ticks++;
        int used = be.draw(CAP);
        be.thisSecond += used;
        boolean jam = be.ticks % 20 == 1 ? (be.jamCache = jammed(level, at)) : be.jamCache;
        long before = be.progress;
        if (jam) be.progress += Math.max(used * 2L, JAM_FLAT);
        else if (used > 0 && avg(be) >= FLOOR) be.progress += used;
        if (be.ticks % 20 == 0) {
            be.perSecond.add(be.thisSecond);
            while (be.perSecond.size() > 5) be.perSecond.remove(0);
            be.thisSecond = 0;
            if (!jam && avg(be) < FLOOR && be.perSecond.size() >= 5) {
                be.progress = Math.max(0, be.progress - (long) (TOTAL * DECAY));
                ServerPlayer armer = armer(level, be);
                if (armer != null) Thoughts.think(armer, "feed_weak");
            }
            technicians(level, be);
            bar(level, be);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.05);
        }
        be.setChanged();
        // The escort: one call at each quarter.
        while (be.escorts < 3 && be.progress >= TOTAL * (be.escorts + 1) / 4) {
            be.escorts++;
            ServerPlayer t = armer(level, be);
            if (t == null) t = nearest(level, at);
            Optional<BlockPos> br = FacilityDefenses.relay(level, i);
            if (t != null && br.isPresent()) FacilityDefenses.defenders(level, br.get(), t, 1 + FacilityDefenses.cutCount(level), be.escorts, i);
        }
        if (be.progress >= TOTAL && before < TOTAL || be.progress >= TOTAL) finish(level, be);
    }

    static long avg(RelayServicePortBlockEntity be) {
        if (be.perSecond.isEmpty()) return be.thisSecond * 20L / Math.max(1, be.ticks % 20);
        long s = 0;
        for (long v : be.perSecond) s += v;
        return s / be.perSecond.size() / 20;
    }

    static void finish(ServerLevel level, RelayServicePortBlockEntity be) {
        ServerPlayer p = armer(level, be);
        if (p == null) p = nearest(level, be.getBlockPos());
        if (p == null) return;   // waits, at 100%, for someone to be there
        Optional<BlockPos> br = FacilityDefenses.relay(level, be.relay);
        if (br.isEmpty()) { disarm(be); return; }
        int i = be.relay;
        disarm(be);
        HoldPlan.store(level, FacilityDefenses.cutCount(level) + 1, "engineer");   // B2
        FacilityDefenses.finishCut(p, level, i, br.get());
        for (ServerPlayer q : level.players())
            if (q.distanceToSqr(Vec3.atCenterOf(be.getBlockPos())) < BAR_RANGE * BAR_RANGE) {
                Thoughts.say(q, "steward_perimeter_backfed", Thoughts.STEWARD);
                Story.award(q, "relay_backfed");
            }
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, new AABB(be.getBlockPos()).inflate(48), f -> f.getPersistentData().getBoolean(TECH_TAG)))
            f.discard();
    }

    static void disarm(RelayServicePortBlockEntity be) {
        be.armed = false;
        be.repairing.clear();
        if (be.bar != null) be.bar.removeAllPlayers();
        be.bar = null;
        be.setChanged();
    }

    static ServerPlayer armer(ServerLevel level, RelayServicePortBlockEntity be) {
        return be.armer == null ? null : level.getServer().getPlayerList().getPlayer(be.armer) instanceof ServerPlayer p && p.level() == level ? p : null;
    }

    static ServerPlayer nearest(ServerLevel level, BlockPos at) {
        ServerPlayer best = null;
        for (ServerPlayer p : level.players())
            if (!p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(at)) < BAR_RANGE * BAR_RANGE && (best == null || p.distanceToSqr(Vec3.atCenterOf(at)) < best.distanceToSqr(Vec3.atCenterOf(at))))
                best = p;
        return best;
    }

    static void bar(ServerLevel level, RelayServicePortBlockEntity be) {
        if (be.bar == null) be.bar = new ServerBossEvent(Component.translatable("bossbar.allclear.perimeter.feed", be.relay + 1), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
        be.bar.setProgress(Math.min(1F, be.progress / (float) TOTAL));
        boolean refusing = level.getGameTime() < be.refuseUntil;
        be.bar.setColor(refusing ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE);
        Vec3 c = Vec3.atCenterOf(be.getBlockPos());
        for (ServerPlayer p : level.players()) {
            boolean near = p.distanceToSqr(c) < BAR_RANGE * BAR_RANGE;
            if (near && !be.bar.getPlayers().contains(p)) be.bar.addPlayer(p);
            else if (!near && be.bar.getPlayers().contains(p)) be.bar.removePlayer(p);
        }
    }

    // ---------------------------------------------------------------- technicians

    /** Once a second: technicians come on the clock (two every 40 s, up to the cap). */
    static void technicians(ServerLevel level, RelayServicePortBlockEntity be) {
        BlockPos at = be.getBlockPos();
        List<FacsimileEntity> techs = level.getEntitiesOfClass(FacsimileEntity.class, new AABB(at).inflate(48), f -> f.isAlive() && f.getPersistentData().getBoolean(TECH_TAG));
        int max = TECH_MAX + 2 * FacilityDefenses.cutCount(level);
        if (be.ticks % TECH_EVERY == 0 && techs.size() < max) {
            Optional<BlockPos> c = FacilityDefenses.center(level);
            for (int k = 0; k < 2 && techs.size() + k < max; k++) {
                FacsimileEntity t = spawnTech(level, at, c.orElse(at), k);
                if (t != null) techs.add(t);
            }
        }
        // Walking in and the repair itself are the technicians' own goal (TechnicianGoal).
    }

    public static FacsimileEntity spawnTech(ServerLevel level, BlockPos port, BlockPos facility, int k) {
        double dx = facility.getX() - port.getX(), dz = facility.getZ() - port.getZ(), len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
        int r = 24 + level.getRandom().nextInt(9);
        int x = port.getX() + (int) (dx / len * r) + (k == 0 ? 2 : -2), z = port.getZ() + (int) (dz / len * r);
        if (!level.hasChunkAt(new BlockPos(x, port.getY(), z))) return null;
        BlockPos at = FacilityDefenses.ground(level, x, z);
        FacsimileEntity t = ModEntities.FACSIMILE.get().spawn(level, at, MobSpawnType.EVENT);
        if (t == null) return null;
        t.setRole(FacsimileEntity.Role.SQUAD);
        t.setKind(FacsimileEntity.SquadKind.TECHNICIAN);
        t.getPersistentData().putBoolean(TECH_TAG, true);
        t.getPersistentData().putLong(com.tmac2k.allclear.entity.ai.facsimile.TechnicianGoal.PORT_TAG, port.asLong());
        t.setPersistenceRequired();
        return t;
    }

    /** A technician's five seconds at the port: progress -15%, and no power taken for ten seconds. */
    public static void repair(ServerLevel level, RelayServicePortBlockEntity be, long now) {
        be.progress = Math.max(0, be.progress - (long) (TOTAL * REPAIR_COST));
        be.refuseUntil = now + REFUSE_TICKS;
        be.setChanged();
        BlockPos at = be.getBlockPos();
        level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5F, 1.4F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 30, 0.5, 0.5, 0.5, 0.2);
        ServerPlayer p = armer(level, be);
        if (p != null) Thoughts.think(p, "feed_repair");
    }

    public static boolean technician(FacsimileEntity f) {
        return f.getPersistentData().getBoolean(TECH_TAG);
    }
}

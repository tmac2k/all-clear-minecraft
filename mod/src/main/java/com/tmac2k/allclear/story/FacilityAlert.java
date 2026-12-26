package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.design.Facility.Room;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;

/**
 * B3: the Facility's alert level, 0-3, world-wide (there's one Facility) and held at run time only: a restart resets
 * it, and it settles anyway. A watcher ringing, a watcher hit, a pod smashed standing up, two loud noises in half a
 * minute, or a Facsimile killed where another can see the body each raise it one step, at most once per 10 s. It
 * falls a step after a minute with no rise and no watcher seeing anyone (90 s from the top). Level 1: watchers ring
 * fast; 2: a squad walks out of the entry hall to the last sighting; 3: the pod room shuts for 30 s, and the
 * Likeness comes early. While a Likeness stands near, the alarm still rises but nobody answers it: that fight is
 * yours alone. A crew member freed at level 0 is unlogged: STEWARD's model of the room leaves them out.
 */
public final class FacilityAlert {
    public static final int RISE_GAP = 200, DECAY = 1200, DECAY_TOP = 1800, SEAL_TICKS = 600, LOUD_WINDOW = 600;
    public static final String SHUTTER_KEY = "alert_shutter:", UNLOGGED_KEY = "crew_unlogged:";

    static int level;
    static long raisedAt = Long.MIN_VALUE / 2, seenAt = Long.MIN_VALUE / 2, insideAt = Long.MIN_VALUE / 2, lastTick = -1;
    static long loudAt = Long.MIN_VALUE / 2, sealedAt;
    static int squads;
    @Nullable static BlockPos lastSighting;
    @Nullable static Arena frame;
    @Nullable static List<BlockPos> openings;   // the pod room's doorways, in world space, scanned once
    static final List<BlockPos> SHUTTERS = new ArrayList<>();

    private FacilityAlert() {}

    public static void register(IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) -> sweep(e.getServer().overworld()));
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> clearAll());
    }

    public static int level() { return level; }

    /** Someone has been inside the Facility within the last two seconds. */
    static boolean active(ServerLevel lvl) {
        return lvl.getGameTime() - insideAt < 40 && !AllClearState.get(lvl).isStewardDestroyed();
    }

    /** A watcher has eyes on someone: the level doesn't fall while that lasts. */
    public static void seen(ServerLevel lvl) { seenAt = lvl.getGameTime(); }

    /** One step up, at most once per {@link #RISE_GAP}. Returns whether it rose. */
    public static boolean raise(ServerLevel lvl, BlockPos at, String why) {
        if (!active(lvl)) return false;
        long now = lvl.getGameTime();
        lastSighting = at.immutable();
        if (now - raisedAt < RISE_GAP || level >= 3) return false;
        raisedAt = now;
        level++;
        AllClear_log(why);
        if (level >= 3) {   // before the squad: a Likeness that comes now holds it back
            ServerPlayer near = nearest(lvl, at);
            if (near != null && !Story.has(near, "likeness_met")) Facility.likeness(near);
        }
        boolean held = level >= 2 && likenessFight(lvl, at);
        for (ServerPlayer p : inside(lvl)) {
            // Level 2's line says someone is on the way: not said when nobody is.
            if (level != 2 || !held) Thoughts.speak(p, "steward_alert_" + level, Thoughts.STEWARD);
            if (level == 1) Scenes.afterThoughts(p, 60, () -> Thoughts.think(p, "alert_rising"));
            StoryRecord.emit(p, "alert", "level", level, "why", why);   // E S1
        }
        if (level >= 2 && !held) {
            squad(lvl, at);
            for (FacsimileEntity f : lvl.getEntitiesOfClass(FacsimileEntity.class, new AABB(at).inflate(64), FacsimileEntity::isWatcher)) f.alert(1200);
        }
        if (level >= 3) seal(lvl);
        return true;
    }

    /** A Likeness is standing within this of the sighting: no squad comes and no watcher leaves its post. */
    public static final double LIKENESS_HOLD = 64;

    static boolean likenessFight(ServerLevel lvl, BlockPos at) {
        return !lvl.getEntitiesOfClass(FacsimileEntity.class, new AABB(at).inflate(LIKENESS_HOLD),
                f -> f.isAlive() && f.getPersistentData().getBoolean("allclear_likeness")).isEmpty();
    }

    private static void AllClear_log(String why) {
        com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] Facility alert {} ({})", level, why);
    }

    /** Once a second while someone is inside (at most once a game tick): the level settles, the shutters lift. */
    static void tick(ServerLevel lvl, Arena here) {
        long now = lvl.getGameTime();
        insideAt = now;
        frame = here;
        if (now == lastTick) return;
        lastTick = now;
        if (AllClearState.get(lvl).isStewardDestroyed()) { if (!SHUTTERS.isEmpty()) unseal(lvl); level = 0; return; }
        if (!SHUTTERS.isEmpty() && now - sealedAt >= SEAL_TICKS) unseal(lvl);
        if (level > 0 && now - Math.max(raisedAt, seenAt) >= (level >= 3 ? DECAY_TOP : DECAY)) {
            level--;
            raisedAt = now;   // a step a minute from here
            if (level == 0) for (ServerPlayer p : inside(lvl)) Thoughts.speak(p, "steward_alert_calm", Thoughts.STEWARD);
        }
    }

    /** Two loud noises inside within half a minute raise it. */
    public static void loud(ServerLevel lvl, BlockPos at) {
        if (!active(lvl)) return;
        long now = lvl.getGameTime();
        if (now - loudAt <= LOUD_WINDOW) { loudAt = Long.MIN_VALUE / 2; raise(lvl, at, "noise"); }
        else loudAt = now;
    }

    /** A Facsimile killed where another (not dark, within 16) can see the body. Relay-hold defenders don't count. */
    public static void onFacsimileDeath(FacsimileEntity dead) {
        if (!(dead.level() instanceof ServerLevel lvl) || !active(lvl)) return;
        if (dead.getPersistentData().contains(FacilityDefenses.HOLD_TAG)) return;
        boolean witnessed = !lvl.getEntitiesOfClass(FacsimileEntity.class, dead.getBoundingBox().inflate(16),
                f -> f != dead && f.isAlive() && !f.isDark() && f.hasLineOfSight(dead)).isEmpty();
        if (witnessed) raise(lvl, dead.blockPosition(), "witness");
    }

    /** A crew member freed: at level 0, unlogged. */
    public static boolean onCrewFreed(ServerPlayer player, int n) {
        ServerLevel lvl = player.serverLevel();
        AllClearState st = AllClearState.get(lvl);
        if (level != 0 || st.isStewardDestroyed()) return false;
        if (!st.firstTime(UNLOGGED_KEY + n)) return false;
        Scenes.afterThoughts(player, 80, () -> Thoughts.say(player, "crew_unlogged_" + n, Thoughts.crew(n)));
        return true;
    }

    public static int unlogged(ServerLevel lvl) {
        return AllClearState.get(lvl).keysStarting(UNLOGGED_KEY).size();
    }

    // ---------------------------------------------------------------- squads

    /** Three of STEWARD's figures walk out of the entry hall to where you were seen; a Bulwark leads from the second. */
    static int squad(ServerLevel lvl, BlockPos to) {
        if (frame == null) return 0;
        Room e = com.tmac2k.allclear.worldgen.design.Facility.ENTRY;
        BlockPos from = frame.world((e.x0() + e.x1()) / 2, 0, (e.z0() + e.z1()) / 2);
        BlockPos spot = QuietEarth.openFloor(lvl, from, 0, 5);
        if (spot == null) spot = from;
        squads++;
        FacsimileEntity.SquadKind[] kinds = squads >= 2
                ? new FacsimileEntity.SquadKind[] {FacsimileEntity.SquadKind.BULWARK, FacsimileEntity.SquadKind.GUNNER, FacsimileEntity.SquadKind.BRAWLER}
                : new FacsimileEntity.SquadKind[] {FacsimileEntity.SquadKind.BRAWLER, FacsimileEntity.SquadKind.GUNNER, FacsimileEntity.SquadKind.BRAWLER};
        int made = 0;
        ServerPlayer target = nearest(lvl, to);
        for (FacsimileEntity.SquadKind kind : kinds) {
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(lvl, spot.offset(made - 1, 0, 0), MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(FacsimileEntity.Role.SQUAD);
            f.setKind(kind);
            f.getPersistentData().putBoolean("allclear_alert_squad", true);
            f.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1.0);
            if (target != null && target.distanceToSqr(f) < 48 * 48) f.setTarget(target);
            lvl.sendParticles(ParticleTypes.POOF, f.getX(), f.getY() + 1, f.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
            made++;
        }
        return made;
    }

    // ---------------------------------------------------------------- the seal

    /** Shutters fill the pod room's doorways for 30 s; never a cell anything stands in. */
    static int seal(ServerLevel lvl) {
        if (frame == null) return 0;
        if (openings == null) openings = openings(lvl, frame);
        AllClearState st = AllClearState.get(lvl);
        int put = 0;
        for (BlockPos p : openings) {
            if (!lvl.getBlockState(p).isAir()) continue;
            if (!lvl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(p)).isEmpty()) continue;
            lvl.setBlockAndUpdate(p, FacilityDefenses.hex());
            st.firstTime(SHUTTER_KEY + p.asLong());
            SHUTTERS.add(p.immutable());
            put++;
        }
        sealedAt = lvl.getGameTime();
        if (put > 0 && !openings.isEmpty())
            lvl.playSound(null, openings.get(0), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2F, 0.6F);
        return put;
    }

    static void unseal(ServerLevel lvl) {
        AllClearState st = AllClearState.get(lvl);
        for (BlockPos p : SHUTTERS) {
            if (lvl.getBlockState(p).is(com.tmac2k.allclear.registry.ModBlocks.STEWARD_HEX_PANEL.get())) lvl.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            st.forgetOnce(SHUTTER_KEY + p.asLong());
        }
        SHUTTERS.clear();
    }

    /** Server start (or STEWARD gone): shutters a crash left behind come down. */
    public static void sweep(ServerLevel lvl) {
        AllClearState st = AllClearState.get(lvl);
        for (String k : new ArrayList<>(st.keysStarting(SHUTTER_KEY))) {
            BlockPos p = BlockPos.of(Long.parseLong(k.substring(SHUTTER_KEY.length())));
            if (lvl.isLoaded(p) && lvl.getBlockState(p).is(com.tmac2k.allclear.registry.ModBlocks.STEWARD_HEX_PANEL.get()))
                lvl.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            st.forgetOnce(k);
        }
        SHUTTERS.clear();
    }

    /**
     * The 2-high doorways in the pod room's walls: on each side, the wall line is whichever of the three lines at the
     * room's edge is most solid at head height; a doorway is a cell on it with air at feet and head.
     */
    static List<BlockPos> openings(ServerLevel lvl, Arena f) {
        Room r = com.tmac2k.allclear.worldgen.design.Facility.PODS;
        List<BlockPos> out = new ArrayList<>();
        int[][] sides = {{0, -1}, {0, 1}, {1, -1}, {1, 1}};   // axis 0: x walls at x0/x1; axis 1: z walls at z0/z1
        for (int[] s : sides) {
            boolean xWall = s[0] == 0;
            int edge = xWall ? (s[1] < 0 ? r.x0() : r.x1()) : (s[1] < 0 ? r.z0() : r.z1());
            int lo = xWall ? r.z0() : r.x0(), hi = xWall ? r.z1() : r.x1();
            int best = edge, bestSolid = -1;
            for (int d = -1; d <= 1; d++) {
                int line = edge + d * s[1], solid = 0;
                for (int t = lo; t <= hi; t++) {
                    BlockPos w = xWall ? f.world(line, 1, t) : f.world(t, 1, line);
                    if (lvl.getBlockState(w).isSolid()) solid++;
                }
                if (solid > bestSolid) { bestSolid = solid; best = line; }
            }
            for (int t = lo; t <= hi; t++) {
                BlockPos feet = xWall ? f.world(best, 0, t) : f.world(t, 0, best);
                if (lvl.getBlockState(feet).isAir() && lvl.getBlockState(feet.above()).isAir()) {
                    out.add(feet.immutable());
                    out.add(feet.above().immutable());
                }
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- helpers

    static List<ServerPlayer> inside(ServerLevel lvl) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : lvl.players()) if (Arena.find(p) != null) out.add(p);
        return out;
    }

    @Nullable
    static ServerPlayer nearest(ServerLevel lvl, BlockPos at) {
        ServerPlayer best = null;
        double d = Double.MAX_VALUE;
        for (ServerPlayer p : lvl.players()) {
            if (p.isSpectator() || p.isCreative()) continue;
            double dd = p.distanceToSqr(at.getX(), at.getY(), at.getZ());
            if (dd < d) { d = dd; best = p; }
        }
        return best;
    }

    /** Tests: pretend someone is inside this frame now. */
    public static void testInside(ServerLevel lvl, Arena f) {
        insideAt = lvl.getGameTime();
        frame = f;
    }

    /** Tests: move the clocks back, as if {@code ticks} had passed. */
    public static void testAge(long ticks) {
        raisedAt -= ticks;
        seenAt -= ticks;
        sealedAt -= ticks;
        lastTick = -1;
    }

    public static List<BlockPos> shutters() { return List.copyOf(SHUTTERS); }

    public static void clearAll() {
        level = 0;
        raisedAt = seenAt = insideAt = loudAt = Long.MIN_VALUE / 2;
        lastTick = -1;
        squads = 0;
        lastSighting = null;
        frame = null;
        openings = null;
        SHUTTERS.clear();
    }

    /** Tests: shutters over these cells. */
    public static int sealCells(ServerLevel lvl, List<BlockPos> cells) {
        openings = new ArrayList<>(cells);
        Arena keep = frame;
        if (frame == null) frame = new Arena(BlockPos.ZERO, net.minecraft.world.level.block.Rotation.NONE);
        int n = seal(lvl);
        frame = keep;
        return n;
    }
}

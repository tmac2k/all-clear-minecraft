package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RelayBreakerBlock;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.world.Waypoints;
import com.tmac2k.allclear.worldgen.Anchors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * STEWARD's perimeter (docs/facility-defenses.md, review triage docs/review-perimeter-triage.md): the Facility can't
 * be walked up to early.
 *
 * <p>A square ring of eight lattice spires stands just outside the Facility's grounds. Inside {@link #ZONE} blocks of
 * its centre (any height: airships and tunnels count), and within {@link #COVER} of a lit spire, a live perimeter locks
 * on to a player: a three-second tell for every fresh lock (one second when a parked lock resumes), then a beam from
 * the nearest lit spire for {@link #FIRST} of max health, which never kills (it stops at half a heart), then
 * {@link #REPEAT} every {@link #GAP} ticks, which can. Leaving parks the lock for {@link #PARK}. The beam ignores
 * armour, enchantments and Resistance (not absorption), and nobody heals while locked. While the perimeter is live,
 * nobody gets into the Facility ({@code facility_entered}) however they got past it. It's a gate on the questline, not a
 * challenge: there's no login grace and no spawn point inside the line.
 *
 * <p>Three relay substations feed the ring, {@link #RELAY_DIST} blocks out; the first on the pylon line. Each holds a
 * relay breaker. Striking it once the story has sent the player here ({@link #authorised}: the chapter 6 report sent)
 * and in a full Vigil suit brings STEWARD's Facsimiles to
 * stop it; beating them cuts that relay (no clock, and nothing lost by leaving) and darkens the spires on its side, opening that sector.
 * All three cut, the perimeter is down for the world. It's down too once STEWARD is destroyed, and it leaves alone
 * anyone who already got inside before it existed, so old worlds keep playing.
 *
 * <p>Everything is placed at run time, once, when its chunks load, so old worlds get it too. No new blocks.
 */
public final class FacilityDefenses {
    private FacilityDefenses() {}

    /** Half-size of the square no-go zone round the Facility's centre (the grounds reach about 70). */
    public static final int ZONE = 104;
    /** Inside this (but outside {@link #ZONE}) a player sees the line and the warning. */
    public static final int WARN = ZONE + 48;
    /** The spires stand on a square this far out from the centre: just outside the exterior's 70-block footprint. */
    public static final int RING = 82, SPIRE_H = 20;
    /** A lit spire reaches this far (flat): with a sector's spires dark, its outer part is safe ground. */
    public static final int COVER = 96;
    /** Spires, local (x, z) in units of {@link #RING}. */
    static final int[][] SPIRES = {{0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}};
    public static final int RELAYS = 3, RELAY_DIST = 240;
    /**
     * The beam: the first shot's share of max health (clamped so it leaves at least half a heart), every shot after (which
     * can kill), the tells (three seconds for a fresh lock, one when a parked lock resumes) and the gap between shots.
     */
    public static final float FIRST = 0.9F, REPEAT = 0.9F;
    public static final int TELL = 20, FIRST_TELL = 60, GAP = 60;
    /** Quiet time after logging in, respawning or arriving from another dimension. */
    public static final int GRACE = 600;
    /** How close the striker has to be to use a breaker; how close somebody has to be for the fight there to go on and end. */
    public static final int REACH = 12, FIGHT = 32;
    /** STEWARD's people come to a relay in this many calls, each once the last is beaten. */
    public static final int CALLS = 3;

    public static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(AllClear.MODID, "perimeter"));

    static final String SPIRES_KEY = "facility_spires", RELAY_KEY = "facility_relay:", CUT_KEY = "facility_relay_cut:",
            DARK_KEY = "facility_spire_dark:", SPIRE_KEY = "facility_spire:";
    /**
     * Player tags: has seen the line (the full introduction, once the story sends them; the early one, before); the shot
     * count of a lock they logged out in; the once-only lines at a relay before the story opens it.
     */
    static final String WARNED_TAG = "allclear_perimeter_warned", WARNED_EARLY_TAG = "allclear_perimeter_warned_early",
            SHOTS_TAG = "allclear_perimeter_shots", RELAY_EARLY_TAG = "allclear_perimeter_relay_early",
            HANDSHAKE_TAG = "allclear_perimeter_handshake";
    /** Players taking a first shot right now: their damage is capped at half a heart short of death. */
    static final java.util.Set<UUID> NONLETHAL = new java.util.HashSet<>();
    /** Player tag: got into the Facility in creative or spectator while the perimeter was live, so it doesn't count. */
    static final String SKIPPED_TAG = "allclear_perimeter_skipped";

    /**
     * A player the perimeter has locked on to: when the next shot lands, how many have, and when they stepped out of
     * cover (-1 while covered). A parked lock picks up where it was if they come back within {@link #PARK}.
     */
    record Lock(long next, int shots, long left) {
        Lock(long next, int shots) { this(next, shots, -1); }
        boolean active() { return left < 0; }
    }

    /** How long a lock waits for a player who stepped out of cover: in and out again still costs. */
    public static final int PARK = 600;

    /** A relay override under way: who started it, which call of STEWARD's people is up, its bar. No clock in it. */
    static final class Override {
        final int relay;
        final UUID player;
        final ServerBossEvent bar;
        final int cuts;
        int waves = 1;
        int sent = 1;   // the most of this call seen standing, for the bar
        int quiet;   // checks in a row with nobody of STEWARD's left standing
        int togetherWith = -1;   // E S3: the relay whose override finished while this one ran
        int melee, ranged;   // B2: how the hold is being won
        double moved;
        Vec3 lastPos;
        final Map<UUID, Integer> kills = new HashMap<>();
        Override(int relay, UUID player, ServerBossEvent bar, int cuts) {
            this.relay = relay; this.player = player; this.bar = bar; this.cuts = cuts;
        }
        int relay() { return relay; }
        UUID player() { return player; }
        ServerBossEvent bar() { return bar; }
    }

    static final Map<UUID, Lock> LOCKS = new HashMap<>();
    static final Map<UUID, ServerBossEvent> LOCK_BARS = new HashMap<>();
    static final java.util.Set<UUID> TOLD_HEAL = new java.util.HashSet<>();
    static final Map<UUID, Long> GRACE_UNTIL = new HashMap<>();
    static final Map<Integer, Override> OVERRIDES = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(FacilityDefenses::onHeal);
        bus.addListener(FacilityDefenses::onDamagePre);
        bus.addListener(FacilityDefenses::onSetSpawn);
        bus.addListener(FacilityDefenses::onDrops);
        bus.addListener(FacilityDefenses::onLogin);
        bus.addListener(FacilityDefenses::onLogout);
        bus.addListener(FacilityDefenses::onRespawn);
        bus.addListener(FacilityDefenses::onDimension);
        bus.addListener(FacilityDefenses::onDeath);
        bus.addListener(FacilityDefenses::onBreak);
        bus.addListener(FacilityDefenses::onExplode);
        bus.addListener(FacilityDefenses::onStopped);
    }

    // ------------------------------------------------------------------ where

    /** The Facility's centre (y 0), from the world's anchors. Every Facility piece shares this origin. */
    public static Optional<BlockPos> center(ServerLevel level) {
        return Anchors.block(level.getSeed(), Anchors.FACILITY);
    }

    /** Inside the square zone round {@code c}, at any height. */
    public static boolean inZone(BlockPos p, BlockPos c, int half) {
        return Math.abs(p.getX() - c.getX()) <= half && Math.abs(p.getZ() - c.getZ()) <= half;
    }

    static BlockPos spire(BlockPos c, int k) {
        return new BlockPos(c.getX() + SPIRES[k][0] * RING, 0, c.getZ() + SPIRES[k][1] * RING);
    }

    /** Relay 0's bearing from the Facility: back down the pylon line toward the crash site, else from the seed. */
    static int baseBearing(ServerLevel level, BlockPos c) {
        return Anchors.block(level.getSeed(), Anchors.CRASH_SITE).map(cs -> Waypoints.bearing(c, cs))
                .orElse((int) Math.floorMod(level.getSeed() ^ 0x5EEDL, 360L));
    }

    static int relayBearing(ServerLevel level, BlockPos c, int i) {
        return baseBearing(level, c) + i * 120;
    }

    /** Where relay {@code i} is aimed, {@code dist} out along its bearing turned by {@code turn} degrees. */
    static BlockPos relayTarget(ServerLevel level, BlockPos c, int i, int dist, int turn) {
        double a = Math.toRadians(relayBearing(level, c, i) + turn);
        return new BlockPos(c.getX() + (int) Math.round(Math.sin(a) * dist), 0, c.getZ() - (int) Math.round(Math.cos(a) * dist));
    }

    public static BlockPos relayTarget(ServerLevel level, BlockPos c, int i) {
        return relayTarget(level, c, i, RELAY_DIST, 0);
    }

    /** The relay feeding spire {@code k}: the one whose bearing is nearest the spire's. */
    public static int spireRelay(ServerLevel level, BlockPos c, int k) {
        int sb = Waypoints.bearing(c, spire(c, k)), best = 0, bd = 999;
        for (int i = 0; i < RELAYS; i++) {
            int d = Math.abs(Math.floorMod(relayBearing(level, c, i) - sb + 180, 360) - 180);
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    /** Relay {@code i}'s breaker, once placed. */
    public static Optional<BlockPos> relay(ServerLevel level, int i) {
        for (String k : AllClearState.get(level).keysStarting(RELAY_KEY + i + ":"))
            return Optional.of(BlockPos.of(Long.parseLong(k.substring(k.lastIndexOf(':') + 1))));
        return Optional.empty();
    }

    public static boolean cut(ServerLevel level, int i) {
        return AllClearState.get(level).has(CUT_KEY + i);
    }

    public static int cutCount(ServerLevel level) {
        int n = 0;
        for (int i = 0; i < RELAYS; i++) if (cut(level, i)) n++;
        return n;
    }

    /** The perimeter is down: every relay cut, or STEWARD gone. */
    public static boolean down(ServerLevel level) {
        return AllClearState.get(level).isStewardDestroyed() || cutCount(level) >= RELAYS;
    }

    static boolean lit(ServerLevel level, BlockPos c, int k) {
        return !down(level) && !cut(level, spireRelay(level, c, k));
    }

    static boolean placed(AllClearState st, int k) { return st.has(SPIRES_KEY) || st.has(SPIRE_KEY + k); }

    /** The lit spire nearest {@code at} within {@link #COVER} (flat), or null: then the perimeter can't reach there. */
    static BlockPos coveringSpire(ServerLevel level, BlockPos c, Vec3 at) {
        BlockPos best = null;
        double bd = (double) COVER * COVER;
        for (int k = 0; k < SPIRES.length; k++) {
            if (!lit(level, c, k)) continue;
            BlockPos s = spire(c, k);
            double dd = Math.pow(s.getX() + 0.5 - at.x, 2) + Math.pow(s.getZ() + 0.5 - at.z, 2);
            if (dd <= bd) { bd = dd; best = s; }
        }
        return best;
    }

    /** Whether the live perimeter reaches {@code at}: in the zone and covered by a lit spire. Public for the tests. */
    public static boolean covered(ServerLevel level, BlockPos c, BlockPos at) {
        return !down(level) && inZone(at, c, ZONE) && coveringSpire(level, c, Vec3.atCenterOf(at)) != null;
    }

    // ------------------------------------------------------------------ every second

    /** Every second, from {@link StoryEvents}. */
    static void tick(ServerPlayer player, ServerLevel level) {
        Optional<BlockPos> c = center(level);
        if (c.isEmpty()) return;
        long now = level.getGameTime();
        ensure(level, c.get());
        overrides(player, level);
        beam(player, level, c.get(), now);
        if (now % 40 < 20) beacons(player, level);
        nearRelay(player, level);
        // The quest and the visor: everyone hears when the last relay goes, and anyone who got in before the perimeter
        // existed counts as past it.
        if (!Story.has(player, "perimeter_down") && (down(level) || pastLine(player)))
            Story.award(player, "perimeter_down");
    }

    /** Whether the perimeter shoots at this player at all. */
    static boolean targets(ServerPlayer p) {
        return !p.gameMode.isCreative() && !p.isSpectator() && p.isAlive() && p.level().dimension() == Level.OVERWORLD
                && !pastLine(p);
    }

    /**
     * Whether this player has got past the live perimeter for real: into the Facility in survival, or before the
     * perimeter existed (old worlds). A creative or spectator visit while it was live doesn't count.
     */
    public static boolean pastLine(ServerPlayer p) {
        return Story.has(p, "facility_entered") && !StoryEvents.data(p).getBoolean(SKIPPED_TAG);
    }

    /** From {@link Facility#tick} when a player first gets in: a creative or spectator entry past a live line. */
    public static void markSkipped(ServerPlayer p) { StoryEvents.data(p).putBoolean(SKIPPED_TAG, true); }

    /** From {@link Facility#tick}: in for real now (survival, with the perimeter down or STEWARD gone). */
    public static void clearSkipped(ServerPlayer p) { StoryEvents.data(p).remove(SKIPPED_TAG); }

    /**
     * True while this player can't be let in: the Facility's story doesn't start for them (from {@link Facility#tick}),
     * however they got past the spires. Creative players and anyone already in before are let through.
     */
    public static boolean blocksEntry(ServerPlayer p, ServerLevel level) {
        return !p.gameMode.isCreative() && !pastLine(p) && !down(level);
    }

    static boolean graced(ServerPlayer p, long now) {
        Long until = GRACE_UNTIL.get(p.getUUID());
        if (until == null) return false;
        if (now < until && until - now <= GRACE) return true;
        GRACE_UNTIL.remove(p.getUUID());
        return false;
    }

    /** Starts this player's grace (tests and the events below). */
    public static void grace(ServerPlayer p) {
        GRACE_UNTIL.put(p.getUUID(), p.serverLevel().getGameTime() + GRACE);
        dropLock(p.getUUID());
    }

    static void dropLock(UUID id) {
        LOCKS.remove(id);
        ServerBossEvent bar = LOCK_BARS.remove(id);
        if (bar != null) bar.removeAllPlayers();
    }

    /** The red countdown to the next shot, in place of action-bar text that other messages overwrite. */
    static void lockBar(ServerPlayer p, long left, long span) {
        ServerBossEvent bar = LOCK_BARS.computeIfAbsent(p.getUUID(), id -> new ServerBossEvent(Component.empty(),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
        bar.setName(Component.translatable("bossbar.allclear.perimeter.lock", (left + 19) / 20));
        bar.setProgress(Math.max(0F, Math.min(1F, left / (float) Math.max(1, span))));
        if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
    }

    static void hideLockBar(UUID id) {
        ServerBossEvent bar = LOCK_BARS.get(id);
        if (bar != null) bar.removeAllPlayers();
    }

    /**
     * One step of the lock for this player (public for the tests; {@code now} is the game time). Returns the damage
     * dealt this step (0 for none).
     */
    public static float beam(ServerPlayer p, ServerLevel level, BlockPos c, long now) {
        UUID id = p.getUUID();
        if (!targets(p) || down(level) || graced(p, now)) { dropLock(id); return 0; }
        Lock l = LOCKS.get(id);
        if (!covered(level, c, p.blockPosition())) {
            if (l != null && l.active()) {
                // Out of cover: the lock waits, it doesn't forget.
                LOCKS.put(id, new Lock(l.next(), l.shots(), now));
                hideLockBar(id);
                p.displayClientMessage(Component.translatable("message.allclear.perimeter.clear").withStyle(ChatFormatting.AQUA), true);
            } else {
                if (l != null && now - l.left() > PARK) dropLock(id);
                if (inZone(p.blockPosition(), c, WARN) && !inZone(p.blockPosition(), c, ZONE)) warn(p, level, c);
            }
            return 0;
        }
        if (l != null && !l.active()) {
            if (now - l.left() <= PARK && now >= l.left()) {
                // Back inside soon after: the count carries on, after at least a short tell.
                long next = Math.max(l.next(), now + TELL);
                LOCKS.put(id, new Lock(next, l.shots()));
                tell(p, level);
                laser(level, c, p, (int) (next - now), 0);
                lockBar(p, next - now, GAP);
                return 0;
            }
            l = null;
        }
        // A lock from another world or a long-gone visit is stale: start again.
        if (l == null || l.next() - now > GAP + FIRST_TELL || now - l.next() > GAP) {
            // Every fresh lock gets the full tell: arriving by air at speed, one second is no warning at all.
            LOCKS.put(id, new Lock(now + FIRST_TELL, 0));
            tell(p, level);
            laser(level, c, p, FIRST_TELL, 0);
            lockBar(p, FIRST_TELL, FIRST_TELL);
            introduce(p, level, c);
            return 0;
        }
        if (now >= l.next()) {
            Shot s = fire(p, level, c, l.shots());
            // Spawn protection swallowed it: not counted, try again in a second. A clamped zero-damage shot did land.
            LOCKS.put(id, s.landed() ? new Lock(now + GAP, l.shots() + 1) : new Lock(now + 20, l.shots()));
            lockBar(p, s.landed() ? GAP : 20, GAP);
            return s.dmg();
        }
        long left = l.next() - now;
        lockBar(p, left, GAP);
        if (left <= 60) p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 1F, 2F - left / 60F);
        if (left <= TELL) {
            tell(p, level);
            laser(level, c, p, (int) left, 0);
        }
        return 0;
    }

    /**
     * Whether the story has sent this player to the Facility, so a relay's lattice lock opens for them: the chapter 6
     * report went out over the colony's handshake, which STEWARD's relays still accept (or the world is in chapter 7).
     * Creative players are let through (dev).
     */
    public static boolean authorised(ServerPlayer p) {
        return p.gameMode.isCreative() || Waypoints.opened(p);
    }

    /**
     * The first sight of the line: what it is, STEWARD's warning, and where the relays are. Once per player. Before the
     * story sends them here, a shorter version (once too): the gate, no crew, no relays, no award, so the full one still
     * comes when the story opens the way.
     */
    static void introduce(ServerPlayer p, ServerLevel level, BlockPos c) {
        if (!authorised(p)) {
            if (StoryEvents.data(p).getBoolean(WARNED_EARLY_TAG)) return;
            StoryEvents.data(p).putBoolean(WARNED_EARLY_TAG, true);
            titleCard(p, "title.allclear.perimeter.sub_early");
            Thoughts.think(p, "perimeter_seen_early");
            Thoughts.say(p, "steward_perimeter_early", Thoughts.STEWARD);
            return;
        }
        if (StoryEvents.data(p).getBoolean(WARNED_TAG)) return;
        StoryEvents.data(p).putBoolean(WARNED_TAG, true);
        Story.award(p, "perimeter_seen");
        titleCard(p, "title.allclear.perimeter.sub");
        Thoughts.think(p, "perimeter_seen");
        Thoughts.say(p, "steward_perimeter", Thoughts.STEWARD);
        relays(p, level, c);
    }

    /** The title card at the line: an airship crosses the warning band in a couple of seconds. */
    static void titleCard(ServerPlayer p, String sub) {
        if (p.connection == null) return;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(5, 70, 20));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                Component.translatable(sub).withStyle(ChatFormatting.GOLD)));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                Component.translatable("title.allclear.perimeter").withStyle(ChatFormatting.AQUA)));
    }

    /** In the warning band: the line drawn where the player can see it, and how far it is. */
    static void warn(ServerPlayer p, ServerLevel level, BlockPos c) {
        introduce(p, level, c);
        int dx = Math.abs(p.getBlockX() - c.getX()) - ZONE, dz = Math.abs(p.getBlockZ() - c.getZ()) - ZONE;
        int gap = Math.max(0, Math.max(dx, dz));
        p.displayClientMessage(Component.translatable("message.allclear.perimeter.edge", gap).withStyle(ChatFormatting.GOLD), true);
        if (gap > 24) return;
        // The wall: a sheet of cyan along each edge the player is outside of, a stretch either side of them.
        for (int axis = 0; axis < 2; axis++) {
            int d = axis == 0 ? dx : dz;
            if (d < 0) continue;
            int sign = (axis == 0 ? p.getBlockX() - c.getX() : p.getBlockZ() - c.getZ()) > 0 ? 1 : -1;
            double edge = (axis == 0 ? c.getX() : c.getZ()) + sign * (ZONE + 0.5);
            // One packet a column: ten motes spread up and down it, from the ground to well over head height.
            for (double s = -16; s <= 16; s += 1) {
                double x = axis == 0 ? edge : p.getX() + s, z = axis == 0 ? p.getZ() + s : edge;
                level.sendParticles(p, CYAN_DIM, true, x, p.getY() + 3, z, 10, 0.05, 2.2, 0.05, 0);
            }
        }
    }

    static DamageSource source(ServerLevel level) {
        return level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(DAMAGE)
                .map(DamageSource::new)
                .orElseGet(() -> level.damageSources().magic());
    }

    /** The lock's tell: a rising tone and a ring of cyan round the player's feet. */
    static void tell(ServerPlayer p, ServerLevel level) {
        p.displayClientMessage(Component.translatable("message.allclear.perimeter.lock").withStyle(ChatFormatting.RED), true);
        level.playSound(null, p.blockPosition(), com.tmac2k.allclear.registry.ModSounds.PERIMETER_TELL.get(), SoundSource.HOSTILE, 1.5F, 1.8F);
        for (int a = 0; a < 360; a += 20) {
            double r = Math.toRadians(a);
            particle(level, CYAN, p.getX() + Math.cos(r) * 1.2, p.getY() + 0.1, p.getZ() + Math.sin(r) * 1.2, 1);
        }
    }

    static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.35F, 0.95F, 1F), 1.6F);
    static final DustParticleOptions CYAN_DIM = new DustParticleOptions(new Vector3f(0.3F, 0.9F, 1F), 2.2F);

    /** What a shot did: whether it landed (counts toward the lock) and the damage it was meant to deal. */
    record Shot(boolean landed, float dmg) {}

    /**
     * A shot: the beam from the nearest lit spire to the player, and the damage. The first shot of a lock never kills: it
     * stops half a heart short (absorption counted, as vanilla takes it first). Already on half a heart, it still lands,
     * with no damage, and the next one kills.
     */
    static Shot fire(ServerPlayer p, ServerLevel level, BlockPos c, int shots) {
        float dmg = p.getMaxHealth() * (shots == 0 ? FIRST : REPEAT);
        boolean clamped = false;
        if (shots == 0) {
            float most = p.getHealth() + p.getAbsorptionAmount() - 1F;
            if (dmg > most) { dmg = Math.max(0F, most); clamped = true; }
        }
        Vec3 from = emitter(level, c, p.position());
        Vec3 to = p.getEyePosition().subtract(0, 0.4, 0);
        laser(level, c, p, SHOT_TICKS, 1);
        particle(level, ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 30);
        particle(level, ParticleTypes.FLASH, to.x, to.y, to.z, 1);
        particle(level, ParticleTypes.END_ROD, from.x, from.y, from.z, 12);
        level.playSound(null, BlockPos.containing(from), com.tmac2k.allclear.registry.ModSounds.PERIMETER_SHOT.get(), SoundSource.HOSTILE, 3F, 1.6F);
        level.playSound(null, p.blockPosition(), com.tmac2k.allclear.registry.ModSounds.PERIMETER_SHOT.get(), SoundSource.HOSTILE, 1.2F, 1.9F);
        if (dmg <= 0F) {
            AllClear.LOGGER.info("[STORY] perimeter shot {} at {}: 0 damage (clamped)", shots + 1, p.getGameProfile().getName());
            return new Shot(true, 0F);
        }
        p.invulnerableTime = 0;
        if (shots == 0) NONLETHAL.add(p.getUUID());
        boolean hit;
        try {
            hit = p.hurt(source(level), dmg);
        } finally {
            NONLETHAL.remove(p.getUUID());
        }
        AllClear.LOGGER.info("[STORY] perimeter shot {} at {}: {} damage{}{}", shots + 1, p.getGameProfile().getName(), dmg,
                clamped ? " (clamped)" : "", hit ? "" : " (blocked)");
        StoryRecord.emit(p, "perimeter", "what", "shot", "shot", shots + 1, "dmg", hit ? dmg : 0F, "hp_after", p.getHealth());   // E S1
        return new Shot(hit, hit ? dmg : 0F);
    }

    /** The first shot's safety net: whatever another mod adds on the way, it stops half a heart short. */
    private static void onDamagePre(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NONLETHAL.contains(p.getUUID())) return;
        float most = Math.max(0F, p.getHealth() - 1F);
        if (event.getNewDamage() > most) event.setNewDamage(most);
    }

    /** How long a shot's beam stays up, in ticks. */
    static final int SHOT_TICKS = 16;

    /**
     * The solid beam everyone nearby sees (drawn by PerimeterBeamRenderer): from the covering spire's head to the
     * player, following them while it lasts. Kind 0 is the thin targeting line of the tell, kind 1 the shot.
     */
    static void laser(ServerLevel level, BlockPos c, ServerPlayer p, int ticks, int kind) {
        Vec3 from = emitter(level, c, p.position());
        Vec3 to = p.getEyePosition().subtract(0, 0.5, 0);
        var b = new StoryNetwork.Beam(from.x, from.y, from.z, p.getId(), to.x, to.y, to.z, ticks, kind);
        for (ServerPlayer v : level.players())
            if (v.distanceToSqr(to) < 256 * 256 || v.distanceToSqr(from) < 256 * 256) StoryNetwork.sendBeam(v, b);
    }

    /** Dev: a long-lasting beam from the covering spire to the ground 12 blocks to the player's right, to see it side-on. */
    public static boolean demoBeam(ServerPlayer p, int kind) {
        ServerLevel level = p.serverLevel();
        Optional<BlockPos> c = center(level);
        if (c.isEmpty()) return false;
        Vec3 from = emitter(level, c.get(), p.position());
        Vec3 right = Vec3.directionFromRotation(0, p.getYRot() + 90);
        Vec3 at = p.position().add(right.scale(12)).add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(10));
        BlockPos g = ground(level, (int) Math.floor(at.x), (int) Math.floor(at.z));
        Vec3 to = new Vec3(g.getX() + 0.5, g.getY() + 1, g.getZ() + 0.5);
        StoryNetwork.sendBeam(p, new StoryNetwork.Beam(from.x, from.y, from.z, -1, to.x, to.y, to.z, 200, kind));
        return true;
    }

    /** The top of the lit spire nearest {@code at}; high overhead if there's none loaded. */
    static Vec3 emitter(ServerLevel level, BlockPos c, Vec3 at) {
        BlockPos best = coveringSpire(level, c, at);
        if (best == null || !level.hasChunkAt(best)) return at.add(0, 40, 0);
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, best.getX(), best.getZ());
        return new Vec3(best.getX() + 0.5, top - 1.5, best.getZ() + 0.5);
    }

    /** Sends a particle to everyone within 160 blocks, past the usual 32-block limit. */
    static void particle(ServerLevel level, ParticleOptions type, double x, double y, double z, int count) {
        for (ServerPlayer v : level.players())
            if (v.distanceToSqr(x, y, z) < 160 * 160)
                level.sendParticles(v, type, true, x, y, z, count, count > 1 ? 0.3 : 0, count > 1 ? 0.3 : 0, count > 1 ? 0.3 : 0, count > 1 ? 0.1 : 0);
    }

    /** Where the relays are: a line in chat for each one still live, with a bearing and a rough distance. */
    static void relays(ServerPlayer p, ServerLevel level, BlockPos c) {
        int live = RELAYS - cutCount(level);
        if (live <= 0) return;
        p.sendSystemMessage(Component.translatable("message.allclear.perimeter.relays", live).withStyle(ChatFormatting.GOLD));
        for (int i = 0; i < RELAYS; i++) {
            if (cut(level, i)) continue;
            BlockPos at = relay(level, i).orElse(relayTarget(level, c, i));
            int dist = (int) (Math.round(Waypoints.flatDistance(p.blockPosition(), at) / 10.0) * 10);
            p.sendSystemMessage(Component.translatable("message.allclear.perimeter.relay", i + 1,
                    Component.translatable("message.allclear.perimeter.dir." + compass(Waypoints.bearing(p.blockPosition(), at))), dist)
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    static final String[] POINTS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    static String compass(int bearing) {
        return POINTS[Math.floorMod(Math.round(bearing / 45F), 8)];
    }

    /** The nearest live relay to this player (its breaker, or its spot before it's built), for the visor. */
    public static BlockPos nearestLiveRelay(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        int i = nearestLiveIndex(p);
        return i < 0 ? null : relay(level, i).orElseGet(() -> relayTarget(level, center(level).orElseThrow(), i));
    }

    /** Which relay that is (0 to 2), or -1 if there is none. */
    public static int nearestLiveIndex(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        Optional<BlockPos> c = center(level);
        if (c.isEmpty() || down(level)) return -1;
        int best = -1;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < RELAYS; i++) {
            if (cut(level, i)) continue;
            BlockPos at = relay(level, i).orElse(relayTarget(level, c.get(), i));
            double d = Waypoints.flatDistance(p.blockPosition(), at);
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    /**
     * Every two seconds, for this player: a sky beam over each live relay (over its spot even before it's built), so it
     * can be found from the perimeter, and a fainter one over each lit spire, so lit and dark read from afar.
     */
    static void beacons(ServerPlayer p, ServerLevel level) {
        if (down(level)) return;
        Optional<BlockPos> c = center(level);
        if (c.isEmpty()) return;
        // The relays' beams only once the story has sent them here: before that they'd be a marker for a place it hasn't told them about.
        for (int i = 0; i < RELAYS && authorised(p); i++) {
            if (cut(level, i)) continue;
            BlockPos at = relay(level, i).orElse(null);
            if (at == null) {
                BlockPos t = relayTarget(level, c.get(), i);
                at = new BlockPos(t.getX(), level.hasChunkAt(t) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, t.getX(), t.getZ()) : 64, t.getZ());
            }
            if (Waypoints.flatDistance(p.blockPosition(), at) > 1000) continue;
            StoryNetwork.sendBeam(p, new StoryNetwork.Beam(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, -1,
                    at.getX() + 0.5, at.getY() + 260, at.getZ() + 0.5, 50, 2));
        }
        AllClearState st = AllClearState.get(level);
        for (int k = 0; k < SPIRES.length; k++) {
            BlockPos s = spire(c.get(), k);
            if (!placed(st, k) || !lit(level, c.get(), k) || !level.hasChunkAt(s) || Waypoints.flatDistance(p.blockPosition(), s) > 480) continue;
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, s.getX(), s.getZ());
            StoryNetwork.sendBeam(p, new StoryNetwork.Beam(s.getX() + 0.5, top, s.getZ() + 0.5, -1,
                    s.getX() + 0.5, top + 70, s.getZ() + 0.5, 50, 3));
        }
    }

    /** Within a few blocks of a live relay: what to do with it. */
    static void nearRelay(ServerPlayer p, ServerLevel level) {
        if (down(level) || OVERRIDES.values().stream().anyMatch(o -> o.player().equals(p.getUUID()))) return;
        for (int i = 0; i < RELAYS; i++) {
            if (cut(level, i)) continue;
            Optional<BlockPos> b = relay(level, i);
            if (b.isPresent() && b.get().distSqr(p.blockPosition()) <= 64) {
                boolean suited = SuitGates.suitTier(p) >= SuitGates.VIGIL || p.gameMode.isCreative();
                String key = !authorised(p) ? "message.allclear.perimeter.relay_early"
                        : suited ? "message.allclear.perimeter.near_relay" : "message.allclear.perimeter.relay_locked";
                p.displayClientMessage(Component.translatable(key)
                        .withStyle(authorised(p) && suited ? ChatFormatting.AQUA : ChatFormatting.GRAY), true);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ placing

    /** Lays the spires and relays in once their ground is loaded, and keeps each spire's light in step with its relay. */
    static void ensure(ServerLevel level, BlockPos c) {
        AllClearState st = AllClearState.get(level);
        // Each spire goes up as soon as its own ground loads, well before anyone can reach the line it holds.
        if (!st.has(SPIRES_KEY)) {
            int placed = 0;
            for (int k = 0; k < SPIRES.length; k++) {
                BlockPos s = spire(c, k);
                if (!st.has(SPIRE_KEY + k) && level.hasChunksAt(s.getX() - 4, s.getZ() - 4, s.getX() + 4, s.getZ() + 4)) {
                    placeSpire(level, ground(level, s.getX(), s.getZ()));
                    st.firstTime(SPIRE_KEY + k);
                }
                if (st.has(SPIRE_KEY + k)) placed++;
            }
            if (placed == SPIRES.length) {
                st.firstTime(SPIRES_KEY);
                AllClear.LOGGER.info("[STORY] STEWARD's perimeter spires round {}", c);
            }
        }
        {
            for (int k = 0; k < SPIRES.length; k++) {
                if (!placed(st, k) || st.has(DARK_KEY + k) || lit(level, c, k)) continue;
                BlockPos s = spire(c, k);
                if (!level.hasChunkAt(s)) continue;
                darkSpire(level, s);
                st.firstTime(DARK_KEY + k);
            }
        }
        for (int i = 0; i < RELAYS; i++) {
            Optional<BlockPos> b = relay(level, i);
            if (b.isPresent()) {
                // The breaker can't be mined or blown up, but if anything ever took it the gate would never open.
                if (!cut(level, i) && level.hasChunkAt(b.get()) && !level.getBlockState(b.get()).is(ModBlocks.RELAY_BREAKER.get()))
                    level.setBlock(b.get(), breaker(RelayBreakerBlock.State.OPEN), 3);
                EngineerCut.ensurePort(level, i, b.get(), c);   // B8: the service port, old worlds too
                continue;
            }
            BlockPos site = relaySite(level, c, i);
            if (site == null) continue;
            BlockPos br = placeRelay(level, site, Waypoints.bearing(site, c));
            st.firstTime(RELAY_KEY + i + ":" + br.asLong());
            // Built after its relay was cut (the dev command) or after STEWARD fell: dark from the start.
            if (cut(level, i) || st.isStewardDestroyed()) cutRelay(level, i, br);
            AllClear.LOGGER.info("[STORY] STEWARD's perimeter relay {} at {}", i + 1, site);
        }
    }

    /**
     * Where relay {@code i} goes: the first good site along its bearing, spiralling outward (further out, then a few
     * degrees either side) and never into anyone's base. Null while the candidates' ground isn't loaded yet.
     */
    static BlockPos relaySite(ServerLevel level, BlockPos c, int i) {
        int[][] tries = {{0, 0}, {30, 0}, {0, 8}, {0, -8}, {60, 0}, {30, 12}, {30, -12}, {90, 0}, {60, 16}, {60, -16}};
        BlockPos fallback = null;
        for (int[] t : tries) {
            BlockPos p = relayTarget(level, c, i, RELAY_DIST + t[0], t[1]);
            if (!level.hasChunksAt(p.getX() - 40, p.getZ() - 40, p.getX() + 40, p.getZ() + 40)) {
                if (t == tries[0]) return null;   // the marker's own ground first
                continue;
            }
            BlockPos site = Waypoints.site(level, p);
            if (site != null) return site;
            if (fallback == null && !Waypoints.inhabited(level, p, 24)) {
                BlockPos g = ground(level, p.getX(), p.getZ());
                if (level.getFluidState(g.below()).isEmpty() && level.getFluidState(g).isEmpty()) fallback = g;   // not out at sea
            }
        }
        if (fallback != null) return fallback;
        BlockPos first = relayTarget(level, c, i, RELAY_DIST, 0);
        return ground(level, first.getX(), first.getZ());
    }

    /** The first free block over the ground at (x, z): not on a tree, plant or snow; on the water's surface over water. */
    static BlockPos ground(ServerLevel level, int x, int z) {
        BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        while (p.getY() > level.getMinBuildHeight() + 1) {
            BlockState below = level.getBlockState(p.below());
            if (below.is(BlockTags.LOGS) || below.is(BlockTags.LEAVES) || (below.canBeReplaced() && below.getFluidState().isEmpty())) p = p.below();
            else break;
        }
        return p;
    }

    static BlockState gloss() { return ModBlocks.BLACK_GLOSSY_PANEL.get().defaultBlockState(); }
    static BlockState hex() { return ModBlocks.STEWARD_HEX_PANEL.get().defaultBlockState(); }
    static BlockState breaker(RelayBreakerBlock.State s) { return ModBlocks.RELAY_BREAKER.get().defaultBlockState().setValue(RelayBreakerBlock.STATE, s); }

    static void put(ServerLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, 2);
    }

    /** Fills under {@code p} with {@code s} down to solid ground (through water and air), at most 64 blocks. */
    static void footing(ServerLevel level, BlockPos p, BlockState s) {
        for (int y = 0; y < 64; y++) {
            BlockPos q = p.below(y);
            BlockState at = level.getBlockState(q);
            if (y > 0 && !at.canBeReplaced() && at.getFluidState().isEmpty() && !at.is(BlockTags.LEAVES)) return;
            put(level, q, s);
        }
    }

    /** Clears leaves, logs, plants and snow from a column, {@code h} blocks up from {@code p}. */
    static void clear(ServerLevel level, BlockPos p, int h) {
        for (int y = 0; y < h; y++) {
            BlockPos q = p.above(y);
            BlockState s = level.getBlockState(q);
            if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || (s.canBeReplaced() && s.getFluidState().isEmpty())) put(level, q, Blocks.AIR.defaultBlockState());
        }
    }

    /** Every spire, lit. Public for the tests. */
    public static void placeSpires(ServerLevel level, BlockPos c) {
        for (int k = 0; k < SPIRES.length; k++) {
            BlockPos s = spire(c, k);
            placeSpire(level, ground(level, s.getX(), s.getZ()));
        }
    }

    /**
     * One spire on {@code g} (the first free block over the ground), {@link #SPIRE_H} tall: a 3x3 polished blackstone
     * plinth, a black glossy shaft with white strips up two faces, buttresses at its foot, a hex-panel collar with
     * blackstone fins, and a two-high emitter (sea lanterns under cyan glass) with a cyan strip crown.
     */
    public static void placeSpire(ServerLevel level, BlockPos g) {
        BlockState stone = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) {
                clear(level, g.offset(x, 0, z), SPIRE_H + 4);
                footing(level, g.offset(x, -1, z), stone);
                put(level, g.offset(x, 0, z), x == 0 && z == 0 ? gloss() : stone);
                if (x != 0 ^ z != 0) put(level, g.offset(x, 1, z), Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
            }
        int collarY = SPIRE_H - 5;
        for (int y = 1; y < collarY; y++) {
            BlockPos s = g.above(y);
            put(level, s, gloss());
            if (y >= 2 && y % 2 == 0) {
                put(level, s.north(), Monolith.strip("white", Direction.NORTH));
                put(level, s.south(), Monolith.strip("white", Direction.SOUTH));
            }
        }
        BlockPos collar = g.above(collarY);
        put(level, collar, hex());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            put(level, collar.relative(d), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
            put(level, collar.relative(d).above(), Monolith.strip("cyan", d));
        }
        put(level, collar.above(), gloss());
        put(level, collar.above(2), Blocks.SEA_LANTERN.defaultBlockState());
        put(level, collar.above(3), Blocks.SEA_LANTERN.defaultBlockState());
        put(level, collar.above(4), Blocks.CYAN_STAINED_GLASS.defaultBlockState());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            put(level, collar.above(2).relative(d), Blocks.CYAN_STAINED_GLASS.defaultBlockState());
            put(level, collar.above(3).relative(d), Monolith.strip("cyan", d));
        }
    }

    /**
     * A spire goes dark: its emitter's lanterns and glass to black, strips dead, the crown cracked off, and smoke.
     * Only the spire's own column, from its top down, is touched.
     */
    public static void darkSpire(ServerLevel level, BlockPos foot) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, foot.getX(), foot.getZ());
        for (int y = top - SPIRE_H - 3; y <= top + 1; y++)
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++) {
                    BlockPos p = new BlockPos(foot.getX() + x, y, foot.getZ() + z);
                    BlockState to = darkOf(level.getBlockState(p));
                    if (to != null) put(level, p, to);
                }
        // The crown snaps: its top block gone, the one under it cracked.
        BlockPos crown = new BlockPos(foot.getX(), top - 1, foot.getZ());
        if (level.getBlockState(crown).is(Blocks.TINTED_GLASS)) put(level, crown, Blocks.AIR.defaultBlockState());
        if (level.getBlockState(crown.below()).is(Blocks.BLACK_CONCRETE)) put(level, crown.below(), Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState());
        level.playSound(null, crown, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 4F, 0.6F);
        particle(level, ParticleTypes.LARGE_SMOKE, crown.getX() + 0.5, crown.getY() + 0.5, crown.getZ() + 0.5, 20);
        particle(level, ParticleTypes.ELECTRIC_SPARK, crown.getX() + 0.5, crown.getY() + 0.5, crown.getZ() + 0.5, 30);
    }

    /** The dark version of a lit block (null: leave it). */
    static BlockState darkOf(BlockState s) {
        if (s.is(Blocks.SEA_LANTERN)) return Blocks.BLACK_CONCRETE.defaultBlockState();
        if (s.is(Blocks.CYAN_STAINED_GLASS)) return Blocks.TINTED_GLASS.defaultBlockState();
        if (s.is(ModBlocks.STEWARD_HEX_PANEL.get())) return gloss();
        if (s.getBlock() instanceof com.tmac2k.allclear.block.LightStripBlock && !s.is(ModBlocks.LIGHT_STRIP_DARK.get()))
            return ModBlocks.LIGHT_STRIP_DARK.get().defaultBlockState()
                    .setValue(com.tmac2k.allclear.block.LightStripBlock.FACING, s.getValue(com.tmac2k.allclear.block.LightStripBlock.FACING));
        return null;
    }

    /**
     * A relay substation on {@code g} (the first free block over the ground), its open face toward {@code bearing}
     * (the Facility): a 5x5 black glossy bunker, white strips on its corners, a hex-panel roof light; inside, the
     * breaker in a cradle of cyan glass over sea lanterns; and a cable of black concrete running 12 blocks toward the
     * Facility. Returns the breaker's position. Public for the tests.
     */
    public static BlockPos placeRelay(ServerLevel level, BlockPos g, int bearing) {
        Direction front = Direction.fromYRot(bearing + 180);   // fromYRot: 0 = south; the bearing is clockwise from north
        Direction right = front.getClockWise();
        BlockState stone = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        for (int a = -2; a <= 2; a++)
            for (int f = -2; f <= 4; f++) {
                BlockPos col = g.relative(right, a).relative(front, f);
                if (f > 2) {
                    // The apron in front of the door: cleared and floored, so a hillside never seals it.
                    if (Math.abs(a) > 1) continue;
                    for (int y = 0; y <= 3; y++) put(level, col.above(y), Blocks.AIR.defaultBlockState());
                    footing(level, col.below(), stone);
                    continue;
                }
                clear(level, col, 6);
                footing(level, col.below(), stone);
                boolean edge = Math.abs(a) == 2 || Math.abs(f) == 2;
                for (int y = 0; y <= 2; y++) {
                    boolean door = f == 2 && Math.abs(a) <= 1 && y <= 1;
                    put(level, col.above(y), edge && !door ? gloss() : Blocks.AIR.defaultBlockState());
                }
                put(level, col.above(3), a == 0 && f == 0 ? hex() : stone);
            }
        for (int sa : new int[]{-2, 2})
            for (int sf : new int[]{-2, 2}) {
                BlockPos corner = g.relative(right, sa).relative(front, sf);
                Direction out = sf > 0 ? front : front.getOpposite();
                for (int y = 0; y <= 2; y++) put(level, corner.relative(out).above(y), Monolith.strip("white", out));
            }
        BlockPos back = g.relative(front, -1);
        put(level, back, hex());
        BlockPos br = back.above();
        put(level, br, breaker(RelayBreakerBlock.State.OPEN));
        put(level, back.above(2), Blocks.CYAN_STAINED_GLASS.defaultBlockState());
        for (Direction side : new Direction[]{right, right.getOpposite()}) {
            put(level, back.relative(side), Blocks.SEA_LANTERN.defaultBlockState());
            put(level, back.relative(side).above(), Blocks.CYAN_STAINED_GLASS.defaultBlockState());
        }
        for (int i = 5; i <= 16; i++) {
            BlockPos at = g.relative(front, i);
            BlockPos gr = ground(level, at.getX(), at.getZ()).below();
            if (!level.getFluidState(gr).isEmpty()) continue;
            put(level, gr, Blocks.BLACK_CONCRETE.defaultBlockState());
            if (i % 4 == 0 && level.getBlockState(gr.above()).canBeReplaced()) put(level, gr.above(), Monolith.strip("cyan", Direction.UP));
        }
        return br;
    }

    // ------------------------------------------------------------------ cutting a relay

    /** Which relay this breaker is, or -1. */
    static int relayAt(ServerLevel level, BlockPos pos) {
        for (int k = 0; k < RELAYS; k++) if (relay(level, k).map(pos::equals).orElse(false)) return k;
        return -1;
    }

    /**
     * A breaker struck (from {@link Monolith#strikeBreaker}): true if it was one of the perimeter relays. In a full
     * Vigil suit, it starts the relay's override.
     */
    public static boolean strike(ServerPlayer player, BlockPos pos) {
        StoryRecord.emit(player, "perimeter", "what", "strike", "pos", pos);   // E S1
        ServerLevel level = player.serverLevel();
        int i = relayAt(level, pos);
        if (i < 0) return false;
        if (cut(level, i)) return true;
        // The story first: a chapter 4 player in a Vigil suit hears "not yet", not "get a better suit".
        if (!authorised(player)) {
            player.displayClientMessage(Component.translatable("message.allclear.perimeter.relay_early").withStyle(ChatFormatting.GRAY), true);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1F, 0.6F);
            if (!StoryEvents.data(player).getBoolean(RELAY_EARLY_TAG)) {
                StoryEvents.data(player).putBoolean(RELAY_EARLY_TAG, true);
                Thoughts.think(player, "relay_early");
                Thoughts.say(player, "steward_relay_early", Thoughts.STEWARD);
            }
            return true;
        }
        if (!player.gameMode.isCreative() && SuitGates.suitTier(player) < SuitGates.VIGIL) {
            player.displayClientMessage(Component.translatable("message.allclear.perimeter.relay_locked").withStyle(ChatFormatting.GRAY), true);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1F, 0.6F);
            return true;
        }
        // The override is made at the cradle: an arrow from across the valley doesn't start one.
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > REACH * REACH) {
            player.displayClientMessage(Component.translatable("message.allclear.perimeter.override_far").withStyle(ChatFormatting.RED), true);
            return true;
        }
        Override o = OVERRIDES.get(i);
        if (o != null) {
            if (!o.bar().getPlayers().contains(player)) o.bar().addPlayer(player);   // in it together
            player.displayClientMessage(Component.translatable("message.allclear.perimeter.override_busy").withStyle(ChatFormatting.AQUA), true);
            return true;
        }
        ServerBossEvent bar = new ServerBossEvent(Component.translatable("bossbar.allclear.perimeter.override_start", i + 1),
                BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setProgress(0F);
        bar.addPlayer(player);
        o = new Override(i, player.getUUID(), bar, cutCount(level));
        o.waves = callReached(level, i);   // where an earlier try got to
        OVERRIDES.put(i, o);
        player.displayClientMessage(Component.translatable("message.allclear.perimeter.override_start").withStyle(ChatFormatting.AQUA), true);
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2F, 1.4F);
        level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 2F, 0.8F);
        // Whoever is still standing from an earlier try carries on; a new squad comes only if nobody is.
        if (squad(level, i, pos).isEmpty()) call(level, pos, player, o);
        adaptLine(level, pos, player);   // B2
        Thoughts.say(player, "steward_perimeter_override", Thoughts.STEWARD);
        if (!StoryEvents.data(player).getBoolean(HANDSHAKE_TAG)) {
            StoryEvents.data(player).putBoolean(HANDSHAKE_TAG, true);
            Thoughts.think(player, "relay_handshake");
        }
        return true;
    }

    /** World state: how far the fight at relay {@code i} has got, so that a death, a logout or a restart loses none of it. */
    static final String CALL_KEY = "facility_relay_call:";

    static int callReached(ServerLevel level, int i) {
        for (int n = CALLS; n > 1; n--) if (AllClearState.get(level).has(CALL_KEY + i + ":" + n)) return n;
        return 1;
    }

    static void forgetCalls(ServerLevel level, int i) {
        for (String k : AllClearState.get(level).keysStarting(CALL_KEY + i + ":")) AllClearState.get(level).forgetOnce(k);
    }

    /** Sends the call an override has reached. */
    private static void call(ServerLevel level, BlockPos br, ServerPlayer target, Override o) {
        AllClearState.get(level).firstTime(CALL_KEY + o.relay() + ":" + o.waves);
        o.quiet = 0;
        defenders(level, br, target, (o.waves == 1 ? 2 : 1) + o.cuts, o.waves, o.relay());
        o.sent = Math.max(1, squad(level, o.relay(), br).size());
    }

    /** STEWARD's people still standing at relay {@code i}. Public for the tests. */
    public static List<FacsimileEntity> squad(ServerLevel level, int i, BlockPos br) {
        return level.getEntitiesOfClass(FacsimileEntity.class, new net.minecraft.world.phys.AABB(br).inflate(64),
                f -> f.isAlive() && !f.isDark() && f.getPersistentData().getInt(HOLD_TAG) == i + 1);
    }

    /** Whether everybody who might be standing round the breaker has been loaded with it. Public for the tests. */
    public static boolean loaded(ServerLevel level, BlockPos br) {
        for (int cx = br.getX() - 24 >> 4; cx <= br.getX() + 24 >> 4; cx++)
            for (int cz = br.getZ() - 24 >> 4; cz <= br.getZ() + 24 >> 4; cz++)
                if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(cx, cz))) return false;
        return true;
    }

    /** STEWARD's Facsimiles come to keep the relay: {@code base}, one more for each other player near it, five at most. */
    static void defenders(ServerLevel level, BlockPos br, ServerPlayer target, int base) {
        defenders(level, br, target, base, 1);
    }

    /**
     * B1 + B2: what each call brings, from {@link HoldPlan}: the first hold teaches the Lineman (wave 2) and the
     * Bulwark (wave 3); later holds answer how the earlier ones were won. A Lineman walks in from 14-16 blocks on the
     * far side from the striker so you see it come; roof Gunners stand on the substation.
     */
    static void defenders(ServerLevel level, BlockPos br, ServerPlayer target, int base, int wave) {
        defenders(level, br, target, base, wave, relayAt(level, br));
    }

    static void defenders(ServerLevel level, BlockPos br, ServerPlayer target, int base, int wave, int relay) {
        int extra = (int) level.players().stream().filter(o -> o != target && o.distanceToSqr(Vec3.atCenterOf(br)) < 32 * 32).count();
        int n = MissionProfile.of(level).squad(base + extra);   // E S2: Story brings one fewer, at most four
        int hold = cutCount(level) + 1;
        HoldPlan.Plan plan = HoldPlan.compose(hold, wave, n, HoldPlan.profiles(level), AllClearState.get(level).has(HoldPlan.MET_BULWARK));
        int roofLeft = plan.roof();
        double side = Math.atan2(br.getZ() - target.getZ(), br.getX() - target.getX());
        int k = 0;
        for (FacsimileEntity.SquadKind kind : plan.kinds()) {
            double a, r;
            if (kind == FacsimileEntity.SquadKind.LINEMAN) {
                a = side + (level.random.nextDouble() - 0.5) * 0.8;
                r = 14 + level.random.nextInt(3);
            } else if (plan.split()) {
                a = side + (k % 2 == 0 ? Math.PI / 2 : -Math.PI / 2) + (level.random.nextDouble() - 0.5) * 0.6;   // two opposite sides
                r = 8 + level.random.nextInt(3);
            } else {
                a = level.random.nextDouble() * Math.PI * 2;
                r = 8 + level.random.nextInt(3);
            }
            k++;
            BlockPos at = ground(level, br.getX() + (int) Math.round(Math.cos(a) * r), br.getZ() + (int) Math.round(Math.sin(a) * r));
            if (kind == FacsimileEntity.SquadKind.GUNNER && roofLeft > 0) {
                BlockPos roof = br.above(3).offset(level.random.nextInt(3) - 1, 0, level.random.nextInt(3) - 1);
                if (level.getBlockState(roof).isAir() && level.getBlockState(roof.above()).isAir() && level.getBlockState(roof.below()).isSolid()) {
                    at = roof;
                    roofLeft--;
                }
            }
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, at, MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(FacsimileEntity.Role.SQUAD);
            f.setKind(kind);
            if (relay >= 0) f.getPersistentData().putInt(HOLD_TAG, relay + 1);
            if (kind == FacsimileEntity.SquadKind.BULWARK) AllClearState.get(level).firstTime(HoldPlan.MET_BULWARK);
            if (kind == FacsimileEntity.SquadKind.LINEMAN) f.getPersistentData().putLong(com.tmac2k.allclear.entity.ai.facsimile.LinemanGoal.BREAKER_TAG, br.asLong());
            else f.setTarget(target);
            level.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 12, 0.3, 0.6, 0.3, 0.02);
        }
    }

    /** B2: the hold a defender belongs to (relay index + 1). */
    public static final String HOLD_TAG = "allclear_hold";

    /** B2: a defender's death counts toward its hold's profile: ranged if a projectile did it, else melee. */
    static void onHoldDeath(FacsimileEntity f, net.minecraft.world.damagesource.DamageSource source) {
        int relay = f.getPersistentData().getInt(HOLD_TAG) - 1;
        Override o = relay < 0 ? null : OVERRIDES.get(relay);
        if (o == null) return;
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile) o.ranged++;
        else o.melee++;
        if (source.getEntity() instanceof ServerPlayer killer) o.kills.merge(killer.getUUID(), 1, Integer::sum);
    }

    /** B2: STEWARD names its answer as a later hold starts. */
    static void adaptLine(ServerLevel level, BlockPos br, ServerPlayer striker) {
        List<String> prior = HoldPlan.profiles(level);
        if (prior.isEmpty() || cutCount(level) == 0) return;
        String last = prior.get(Math.min(prior.size(), cutCount(level)) - 1);
        for (ServerPlayer p : level.players())
            if (p == striker || p.distanceToSqr(Vec3.atCenterOf(br)) < 96 * 96) Thoughts.speak(p, "steward_adapt_" + last, Thoughts.STEWARD);
        if (cutCount(level) >= 2) Scenes.afterThoughts(striker, 60, () -> Thoughts.think(striker, "adapt_noticed"));
    }

    /**
     * Every second for each player: the fight at each breaker they pulled. When everyone STEWARD sent is down the next
     * call comes, and when the last call is down the relay is cut. Nobody near: it waits as it is, for as long as it takes.
     */
    public static void overrides(ServerPlayer p, ServerLevel level) {
        for (Override o : new ArrayList<>(OVERRIDES.values())) {
            if (!o.player().equals(p.getUUID())) continue;
            Optional<BlockPos> b = relay(level, o.relay());
            if (b.isEmpty() || cut(level, o.relay())) { end(o); continue; }
            BlockPos br = b.get();
            Vec3 at = Vec3.atCenterOf(br);
            List<ServerPlayer> here = level.players().stream().filter(q -> q.isAlive() && !q.isSpectator() && q.distanceToSqr(at) <= FIGHT * FIGHT).toList();
            for (ServerPlayer q : here) o.bar().addPlayer(q);
            if (here.isEmpty()) {
                o.quiet = 0;
                o.bar().setName(Component.translatable("bossbar.allclear.perimeter.override_away", o.relay() + 1));
                continue;
            }
            if (o.lastPos != null) o.moved += p.position().distanceTo(o.lastPos);
            o.lastPos = p.position();
            List<FacsimileEntity> squad = squad(level, o.relay(), br);
            for (FacsimileEntity f : squad) {
                f.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 40, 0, false, false));   // never a search for the last one
                if (f.distanceToSqr(at) > 40 * 40) {   // strayed, or stuck a long way off: back to the fight
                    ServerPlayer by = here.contains(p) ? p : here.get(0);   // where somebody stands is always ground it can fight on
                    f.getNavigation().stop();
                    f.teleportTo(by.getX(), by.getY(), by.getZ());
                }
            }
            o.sent = Math.max(o.sent, squad.size());
            o.bar().setName(Component.translatable("bossbar.allclear.perimeter.override", o.relay() + 1, squad.size()));
            o.bar().setProgress(Math.min(1F, (o.waves - 1 + 1F - squad.size() / (float) o.sent) / CALLS));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.4, 0.4, 0.4, 0.1);
            // Twice in a row, with the ground loaded, so that people not yet loaded aren't taken for beaten.
            o.quiet = squad.isEmpty() && loaded(level, br) ? o.quiet + 1 : 0;
            if (o.quiet < 2) continue;
            if (o.waves < CALLS && togetherCuts(level) < 2) {   // E S3: after two cut together, only the opening squad
                o.waves++;
                call(level, br, p, o);
                level.playSound(null, br, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 1.5F, 1.2F);
                continue;
            }
            end(o);
            forgetCalls(level, o.relay());
            together(level, o);   // E S3: two lines at once
            HoldPlan.store(level, cutCount(level) + 1, HoldPlan.profile(o.melee, o.ranged, o.moved, o.kills));   // B2
            finishCut(p, level, o.relay(), br);
        }
    }

    /**
     * E S3: when an override finishes while another player's is still running, both count as cut together. After two
     * relays cut together STEWARD can't reroute: the next override brings only its opening squad.
     */
    static void together(ServerLevel level, Override done) {
        Override other = null;
        for (Override o : OVERRIDES.values()) if (o.relay() != done.relay() && !o.player().equals(done.player())) other = o;
        if (other != null) other.togetherWith = done.relay();   // counts once this one finishes too
        if (done.togetherWith < 0) return;
        AllClearState st = AllClearState.get(level);
        st.firstTime("facility_together:" + done.relay());
        st.firstTime("facility_together:" + done.togetherWith);
        if (togetherCuts(level) >= 2 && st.firstTime("facility_rerouted"))
            for (ServerPlayer p : level.players()) if (p.blockPosition().distSqr(relayCenter(level, done)) < 128 * 128) Thoughts.speak(p, "steward_perimeter_reroute", Thoughts.STEWARD);
    }

    static BlockPos relayCenter(ServerLevel level, Override o) {
        return relay(level, o.relay()).orElse(BlockPos.ZERO);
    }

    /** E S3: relays cut together (both overrides running at the same time). */
    public static int togetherCuts(ServerLevel level) {
        AllClearState st = AllClearState.get(level);
        int n = 0;
        for (int i = 0; i < RELAYS; i++) if (st.has("facility_together:" + i)) n++;
        return n;
    }

    /** Tests: whether relay {@code i} has an override running. */
    public static boolean overriding(ServerLevel level, int i) { return OVERRIDES.containsKey(i); }

    static void end(Override o) {
        o.bar().removeAllPlayers();
        OVERRIDES.remove(o.relay());
    }

    /** STEWARD's people are beaten: the relay is cut, the spires on its side go dark, and everyone near hears about it. */
    static void finishCut(ServerPlayer player, ServerLevel level, int i, BlockPos br) {
        StoryRecord.emit(player, "perimeter", "what", "cut", "relay", i);   // E S1
        StoryEvents.data(player).putInt("RelaysCut", StoryEvents.data(player).getInt("RelaysCut") + 1);   // E S3
        cutRelay(level, i, br);
        int n = cutCount(level);
        String line = n >= RELAYS ? "steward_perimeter_down" : "steward_perimeter_cut_" + n;
        for (ServerPlayer p : level.players()) {
            boolean near = p == player || p.distanceToSqr(Vec3.atCenterOf(br)) < 96 * 96;
            if (n >= RELAYS) p.displayClientMessage(Component.translatable("message.allclear.perimeter.down").withStyle(ChatFormatting.AQUA), true);
            else if (near) p.displayClientMessage(Component.translatable("message.allclear.perimeter.cut", n, RELAYS).withStyle(ChatFormatting.GOLD), true);
            if (near) Thoughts.say(p, line, Thoughts.STEWARD);
            // The feed burns out: a blaze up the relay's sky beam, seen from the perimeter.
            if (p.distanceToSqr(Vec3.atCenterOf(br)) < 1000 * 1000)
                StoryNetwork.sendBeam(p, new StoryNetwork.Beam(br.getX() + 0.5, br.getY() + 1, br.getZ() + 0.5, -1,
                        br.getX() + 0.5, br.getY() + 260, br.getZ() + 0.5, 40, 1));
        }
        Scenes.afterThoughts(player, 60, () -> Thoughts.think(player, n >= RELAYS ? "perimeter_down_crew" : "perimeter_cut_self_" + n));
        if (n >= RELAYS) {
            for (UUID id : new ArrayList<>(LOCKS.keySet())) dropLock(id);
            for (ServerPlayer p : level.players()) Story.award(p, "perimeter_down");
        } else {
            center(level).ifPresent(c -> relays(player, level, c));   // fresh bearings from where they stand
        }
        // A log from the cradle: what this relay was really for.
        ItemEntity log = new ItemEntity(level, br.getX() + 0.5, br.getY() + 0.5, br.getZ() + 0.5,
                com.tmac2k.allclear.worldgen.Builder.book(
                        Component.translatable("book.allclear.relay_log.title", i + 1).getString(), "STEWARD",
                        Component.translatable("book.allclear.relay_log." + (i + 1)).getString()));
        log.setDefaultPickUpDelay();
        level.addFreshEntity(log);
        // And the relay's core: two shards of what STEWARD is made of.
        ItemEntity core = new ItemEntity(level, br.getX() + 0.5, br.getY() + 0.5, br.getZ() + 0.5,
                new net.minecraft.world.item.ItemStack(com.tmac2k.allclear.registry.StoryItems.HEXIUM_SHARD.get(), 2));
        core.setDefaultPickUpDelay();
        level.addFreshEntity(core);
        center(level).ifPresent(c -> ensure(level, c));   // darkens this relay's spires now, where they're loaded
    }

    /** Cuts relay {@code i}: its breaker trips, its cradle goes dark. Public for the tests and the dev command. */
    public static void cutRelay(ServerLevel level, int i, BlockPos br) {
        AllClearState.get(level).firstTime(CUT_KEY + i);
        if (level.getBlockState(br).is(ModBlocks.RELAY_BREAKER.get())) put(level, br, breaker(RelayBreakerBlock.State.TRIPPED));
        for (BlockPos p : BlockPos.betweenClosed(br.offset(-2, -2, -2), br.offset(2, 2, 2))) {
            BlockState to = darkOf(level.getBlockState(p));
            if (to != null) put(level, p.immutable(), to);
        }
        level.playSound(null, br, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.2F, 0.6F);
        level.playSound(null, br, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 2F, 0.7F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, br.getX() + 0.5, br.getY() + 0.5, br.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.2);
    }

    // ------------------------------------------------------------------ events

    /** Nobody heals while the perimeter has a lock on them: regeneration can't outpace the beam. */
    private static void onHeal(net.neoforged.neoforge.event.entity.living.LivingHealEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Lock l = LOCKS.get(p.getUUID());
        if (l == null || !l.active()) return;
        event.setCanceled(true);
        if (TOLD_HEAL.add(p.getUUID()))
            p.sendSystemMessage(Component.translatable("message.allclear.perimeter.no_heal").withStyle(ChatFormatting.RED));
    }

    /** A perimeter death: the gear goes to just outside the line, so getting it back isn't a second death. */
    private static void onDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !event.getSource().is(DAMAGE)) return;
        ServerLevel level = p.serverLevel();
        Optional<BlockPos> c = center(level);
        if (c.isEmpty()) return;
        BlockPos safe = outside(level, c.get(), p.blockPosition());
        dropLock(p.getUUID());
        if (safe.equals(p.blockPosition())) return;   // nowhere loaded to move them: they stay, and STEWARD says nothing
        for (ItemEntity item : event.getDrops()) {
            item.setPos(safe.getX() + 0.5, safe.getY() + 0.5, safe.getZ() + 0.5);
            item.setDeltaMovement(Vec3.ZERO);
        }
        Thoughts.say(p, "steward_perimeter_death", Thoughts.STEWARD);
    }

    /** The first ground just outside the zone, straight out from the centre through {@code from}. Public for the tests. */
    public static BlockPos outside(ServerLevel level, BlockPos c, BlockPos from) {
        double dx = from.getX() - c.getX(), dz = from.getZ() - c.getZ();
        if (Math.abs(dx) < 1 && Math.abs(dz) < 1) dz = -1;
        double m = Math.max(Math.abs(dx), Math.abs(dz));
        // Step outward from just past the line to the first loaded column that isn't lava; none: leave them be.
        for (int out = ZONE + 6; out <= ZONE + 30; out += 4) {
            int x = c.getX() + (int) Math.round(dx * out / m), z = c.getZ() + (int) Math.round(dz * out / m);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) break;
            BlockPos g = ground(level, x, z);
            if (!level.getFluidState(g).is(net.minecraft.tags.FluidTags.LAVA) && !level.getFluidState(g.below()).is(net.minecraft.tags.FluidTags.LAVA)) return g;
        }
        return from;
    }

    private static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) loggedIn(p);
    }

    /**
     * Logging in. Outside the line: the usual grace. Inside it, none: save-and-quit isn't a way in. A lock waits; if the
     * server forgot it (single player stops with the save), a fresh one starts with the shots already taken, so logging
     * out after the first shot means the next one can kill. Public for the tests.
     */
    public static void loggedIn(ServerPlayer p) {
        loggedIn(p, center(p.serverLevel()).orElse(null));
    }

    /** {@link #loggedIn(ServerPlayer)} round a given centre (null: no Facility). Public for the tests. */
    public static void loggedIn(ServerPlayer p, BlockPos c) {
        net.minecraft.nbt.CompoundTag data = StoryEvents.data(p);
        int saved = data.getInt(SHOTS_TAG);
        data.remove(SHOTS_TAG);
        if (LOCKS.containsKey(p.getUUID())) return;   // relogging doesn't dodge a shot
        ServerLevel level = p.serverLevel();
        if (c != null && targets(p) && covered(level, c, p.blockPosition())) {
            GRACE_UNTIL.remove(p.getUUID());
            LOCKS.put(p.getUUID(), new Lock(level.getGameTime() + FIRST_TELL, saved));
            return;
        }
        grace(p);
    }

    private static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) loggedOut(p);
    }

    /** Logging out: the lock's shot count goes with the player, in case the server forgets the lock. Public for the tests. */
    public static void loggedOut(ServerPlayer p) {
        UUID id = p.getUUID();
        Lock l = LOCKS.get(id);
        if (l != null && l.shots() > 0) StoryEvents.data(p).putInt(SHOTS_TAG, l.shots());
        hideLockBar(id);   // the lock itself waits for them
        GRACE_UNTIL.remove(id);
        for (Override o : new ArrayList<>(OVERRIDES.values())) if (o.player().equals(id)) end(o);
    }

    /** No spawn point inside a live line: a bed there would be thirty seconds of respawn grace, again and again. */
    private static void onSetSpawn(net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewSpawn() == null) return;
        if (event.getSpawnLevel() != Level.OVERWORLD) return;
        if (blocksSpawn(p, event.getNewSpawn())) {
            event.setCanceled(true);
            p.displayClientMessage(Component.translatable("message.allclear.perimeter.no_spawn").withStyle(ChatFormatting.RED), true);
            if (!StoryEvents.data(p).getBoolean("allclear_perimeter_no_spawn")) {
                StoryEvents.data(p).putBoolean("allclear_perimeter_no_spawn", true);
                Thoughts.say(p, "steward_perimeter_spawn", Thoughts.STEWARD);
            }
        }
    }

    /** Whether a spawn point at {@code at} is refused: inside the zone of a live perimeter, for anyone it still targets. Public for the tests. */
    public static boolean blocksSpawn(ServerPlayer p, BlockPos at) {
        return blocksSpawn(p, at, center(p.server.overworld()).orElse(null));
    }

    /** {@link #blocksSpawn(ServerPlayer, BlockPos)} round a given centre (null: no Facility). Public for the tests. */
    public static boolean blocksSpawn(ServerPlayer p, BlockPos at, BlockPos c) {
        if (c == null || down(p.server.overworld()) || p.gameMode.isCreative() || pastLine(p)) return false;
        return inZone(at, c, ZONE);
    }

    private static void onRespawn(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) { grace(p); endOverrides(p.getUUID()); }
    }

    private static void onDimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        // No grace here: hopping through a portal doesn't buy time at the door. A lock waits for them to come back.
        if (event.getEntity() instanceof ServerPlayer p) { hideLockBar(p.getUUID()); endOverrides(p.getUUID()); }
    }

    private static void onDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) endOverrides(p.getUUID());
        else if (event.getEntity() instanceof FacsimileEntity f) { onHoldDeath(f, event.getSource()); FacilityAlert.onFacsimileDeath(f); }
    }

    /** A striker who dies or leaves the world: the bar goes, the fight waits. Using the breaker again picks it up where it was. */
    static void endOverrides(UUID id) {
        for (Override o : new ArrayList<>(OVERRIDES.values())) if (o.player().equals(id)) end(o);
    }

    private static void onStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        LOCKS.clear();
        for (ServerBossEvent bar : LOCK_BARS.values()) bar.removeAllPlayers();
        LOCK_BARS.clear();
        TOLD_HEAL.clear();
        GRACE_UNTIL.clear();
        for (Override o : new ArrayList<>(OVERRIDES.values())) end(o);
    }

    /** Lit spires and live relays can't be taken apart: "This equipment is allocated." */
    private static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (event.getPlayer() instanceof ServerPlayer sp && sp.gameMode.isCreative()) return;
        if (guarded(level, event.getPos())) {
            event.setCanceled(true);
            if (event.getPlayer() != null) FacilityHardware.refuse(event.getPlayer());
        }
    }

    /** Explosions don't take lit spires or live relays apart either. */
    private static void onExplode(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || down(level)) return;
        event.getAffectedBlocks().removeIf(b -> guarded(level, b));
    }

    /** Part of a lit spire or a live relay. Public for the tests. */
    public static boolean guarded(ServerLevel level, BlockPos at) {
        if (down(level)) return false;
        Optional<BlockPos> c = center(level);
        if (c.isEmpty()) return false;
        AllClearState st = AllClearState.get(level);
            for (int k = 0; k < SPIRES.length; k++) {
                BlockPos s = spire(c.get(), k);
                if (!placed(st, k) || Math.abs(at.getX() - s.getX()) > 1 || Math.abs(at.getZ() - s.getZ()) > 1 || !lit(level, c.get(), k)) continue;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, s.getX(), s.getZ());
                if (at.getY() >= top - SPIRE_H - 2 && at.getY() <= top) return true;
            }
        for (int i = 0; i < RELAYS; i++) {
            if (cut(level, i)) continue;
            Optional<BlockPos> b = relay(level, i);
            if (b.isPresent() && Math.abs(at.getX() - b.get().getX()) <= 4 && Math.abs(at.getZ() - b.get().getZ()) <= 4
                    && Math.abs(at.getY() - b.get().getY()) <= 4) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ dev

    /**
     * The dev command and shot scripts: puts the player in front of relay {@code n} (1-3), looking in at its breaker.
     * Before the relay is placed it lifts them over its spot instead, so its ground loads; run it again once it's up.
     */
    public static void view(ServerPlayer p, int n) {
        ServerLevel level = p.serverLevel();
        Optional<BlockPos> c = center(level);
        if (c.isEmpty() || n < 1 || n > RELAYS) return;
        Optional<BlockPos> b = relay(level, n - 1);
        if (b.isEmpty()) {
            BlockPos t = relayTarget(level, c.get(), n - 1);
            p.teleportTo(level, t.getX() + 0.5, 200, t.getZ() + 0.5, 0F, 90F);
            return;
        }
        BlockPos br = b.get();
        Direction front = Direction.fromYRot(Waypoints.bearing(br, c.get()) + 180);
        Vec3 eye = Vec3.atCenterOf(br).add(front.getStepX() * 8 + front.getClockWise().getStepX() * 3, 1.5,
                front.getStepZ() * 8 + front.getClockWise().getStepZ() * 3);
        // Never inside a hill: at least eye height over the ground there.
        int floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(eye.x), (int) Math.floor(eye.z));
        if (eye.y < floor + 1.7) eye = new Vec3(eye.x, floor + 1.7, eye.z);
        Vec3 d = Vec3.atCenterOf(br).subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        p.teleportTo(level, eye.x, eye.y - p.getEyeHeight(), eye.z, yaw, pitch);
    }

    /** The dev command: cuts every relay, placed or not. */
    public static void downAll(ServerLevel level) {
        for (int i = 0; i < RELAYS; i++) {
            final int k = i;
            relay(level, i).ifPresentOrElse(b -> cutRelay(level, k, b), () -> AllClearState.get(level).firstTime(CUT_KEY + k));
        }
        LOCKS.clear();
        for (Override o : new ArrayList<>(OVERRIDES.values())) end(o);
    }

    /** Tests and the dev command: brings every relay back (it doesn't relight blocks already dark). */
    public static void reset(ServerLevel level) {
        AllClearState st = AllClearState.get(level);
        HoldPlan.clear(level);
        for (int i = 0; i < RELAYS; i++) { st.forgetOnce(CUT_KEY + i); forgetCalls(level, i); }
        LOCKS.clear();
        GRACE_UNTIL.clear();
        for (Override o : new ArrayList<>(OVERRIDES.values())) end(o);
    }

    /** Tests: the relay records as they stand, to put back afterwards. */
    public static List<String> relayRecords(ServerLevel level) {
        return new ArrayList<>(AllClearState.get(level).keysStarting(RELAY_KEY));
    }

    public static void restoreRelayRecords(ServerLevel level, List<String> keep) {
        AllClearState st = AllClearState.get(level);
        for (String k : st.keysStarting(RELAY_KEY)) st.forgetOnce(k);
        for (String k : keep) st.firstTime(k);
    }
}

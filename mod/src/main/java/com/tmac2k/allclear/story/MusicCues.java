package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.CustodianEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.world.HuntNight;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The server half of the music (docs/music-design.md): every two seconds per player, works out what only the
 * server knows (inside the settlement, a hold, the bunker, the Facility or its hex hall, the Seventh's room;
 * STEWARD's phase; revealed, hunt night, post-game) and sends a {@link StoryNetwork.MusicCue} when it changes.
 * Endings send a one-off cue with the ending's flag. The client's {@code MusicDirector} does the rest.
 */
public final class MusicCues {
    private MusicCues() {}

    static final int PERIOD = 40;
    /** The settlement's wall is 36 blocks out from its centre. */
    static final int SETTLEMENT_REACH = 40;
    /** Holds are When Dungeons Arise structures. */
    static final String HOLD_NAMESPACE = "dungeons_arise";

    /** Last cue worked out per player (also kept for test players, who have no client to send it to). */
    private static final Map<UUID, Integer> LAST = new HashMap<>();
    private static final Map<UUID, Integer> SENT = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(MusicCues::onTick);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> forget(e.getEntity().getUUID()));
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % PERIOD != 0) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) refresh(p);
    }

    /** Works the cue out now and sends it if it changed (STEWARD's fight calls this on each phase change). */
    public static void refresh(ServerPlayer p) {
        int[] cue = compute(p);
        int packed = pack(cue[0], cue[1], cue[2]);
        Integer last = LAST.put(p.getUUID(), packed);
        if (last != null && last == packed) return;
        SENT.merge(p.getUUID(), 1, Integer::sum);
        StoryNetwork.sendMusic(p, cue[0], cue[1], cue[2]);
    }

    /** An ending's score starts (once, after the title and the Motif). */
    public static void ending(ServerPlayer p, boolean dark) {
        int[] cue = compute(p);
        int flags = cue[2] | (dark ? MusicContext.ENDING_DARK_CUE : MusicContext.ENDING_CUE);
        LAST.put(p.getUUID(), pack(cue[0], cue[1], flags));
        SENT.merge(p.getUUID(), 1, Integer::sum);
        StoryNetwork.sendMusic(p, cue[0], cue[1], flags);
    }

    /** {place ordinal, STEWARD phase, flags} for this player right now. */
    public static int[] compute(ServerPlayer p) {
        int phase = StewardFight.active(p) ? Math.max(1, Math.min(3, StewardFight.phase(p))) : Monolith.musicPhase(p);
        MusicContext.Place place = place(p);
        int flags = 0;
        if (Story.has(p, "the_reveal")) flags |= MusicContext.REVEALED;
        if (HuntNight.isActive(p.level())) flags |= MusicContext.HUNT_NIGHT;
        if (Endings.ended(p)) flags |= MusicContext.POST_GAME;
        flags |= FlightHome.musicFlags(p);
        boolean lastNight = (flags & MusicContext.LAST_NIGHT_ON) != 0;
        if (pack(p, lastNight && (flags & MusicContext.LAST_NIGHT_QUIET) == 0)) flags |= MusicContext.PACK_ON;
        if (p.level().dimension() == Level.OVERWORLD && StoryEvents.isNightOne(p, p.level().getDayTime())) flags |= MusicContext.NIGHT_ONE;
        if (place == MusicContext.Place.FACILITY) {
            if (Story.has(p, "likeness_met")) flags |= MusicContext.ALARM;
            if (likenessNear(p)) flags |= MusicContext.LIKENESS_NEAR;
        }
        if (place == MusicContext.Place.BUNKER && custodianAwake(p)) flags |= MusicContext.CUSTODIAN_AWAKE;
        return new int[] {place.ordinal(), phase, flags};
    }

    /** True while a score is on for this player: a fight, a pack, the last night (Ambience keeps its beds out of the way). */
    public static boolean scoring(ServerPlayer p) {
        Integer last = LAST.get(p.getUUID());
        if (last == null) return false;
        int place = last & 0xFF, phase = (last >>> 8) & 0xFF, flags = last >>> 16;
        return phase > 0 || place == MusicContext.Place.SEVENTH.ordinal()
                || (flags & (MusicContext.PACK_ON | MusicContext.LIKENESS_NEAR | MusicContext.LAST_NIGHT_ON)) != 0;
    }

    // ---------------------------------------------------------------- packs, the Likeness, the Custodian

    /** A pack: this many Restless hunting the player, this close. */
    static final int PACK_SIZE = 3;
    static final double PACK_RANGE = 24;
    /** Ticks a pack must hold before its music starts, ticks of quiet before it stops, and the rest before it can start again. */
    static final int PACK_HOLD = 120, PACK_RELEASE = 200, PACK_COOLDOWN = 3600;

    /** Per player: {pack seen since, quiet since, on (0/1), cooldown until}, in server ticks; -1 = not. */
    private static final Map<UUID, long[]> PACKS = new HashMap<>();

    /**
     * Whether the pack music is on for this player: three or more Restless hunting them for six seconds, held ten
     * seconds after the last one stops, then a three-minute rest. On the last night's scored kinds one hunter is
     * enough and there is no rest: the waves are the point.
     */
    static boolean pack(ServerPlayer p, boolean lastNight) {
        long now = p.server.getTickCount();
        int hunting = 0;
        for (RestlessEntity r : p.serverLevel().getEntitiesOfClass(RestlessEntity.class, p.getBoundingBox().inflate(PACK_RANGE), Entity::isAlive)) {
            if (r.getTarget() == p) hunting++;
        }
        long[] s = PACKS.computeIfAbsent(p.getUUID(), k -> new long[] {-1, -1, 0, -1});
        boolean enough = hunting >= (lastNight ? 1 : PACK_SIZE);
        if (s[2] == 0) {
            if (!enough || (!lastNight && s[3] > now)) {
                s[0] = -1;
                return false;
            }
            if (s[0] < 0) s[0] = now;
            if (now - s[0] < (lastNight ? 0 : PACK_HOLD)) return false;
            s[2] = 1;
            s[1] = -1;
            return true;
        }
        if (hunting > 0) {
            s[1] = -1;
            return true;
        }
        if (s[1] < 0) s[1] = now;
        if (now - s[1] < PACK_RELEASE) return true;
        s[2] = 0;
        s[0] = -1;
        s[3] = now + PACK_COOLDOWN;
        return false;
    }

    static boolean likenessNear(ServerPlayer p) {
        return !p.serverLevel().getEntitiesOfClass(FacsimileEntity.class, p.getBoundingBox().inflate(32),
                f -> f.isAlive() && f.getPersistentData().getBoolean("allclear_likeness")).isEmpty();
    }

    static boolean custodianAwake(ServerPlayer p) {
        return !p.serverLevel().getEntitiesOfClass(CustodianEntity.class, p.getBoundingBox().inflate(32),
                c -> c.isAlive() && c.getTarget() instanceof net.minecraft.world.entity.player.Player).isEmpty();
    }

    // ---------------------------------------------------------------- stingers

    /** A one-off stinger (First Light, Burn, First Contact). */
    public static void stinger(ServerPlayer p, MusicContext stinger) {
        if (!stinger.stinger()) throw new IllegalArgumentException(stinger.name());
        STINGERS.merge(p.getUUID(), 1, Integer::sum);
        StoryNetwork.sendStinger(p, stinger.ordinal());
    }

    private static final Map<UUID, Integer> STINGERS = new HashMap<>();

    /** Stingers sent to a player (game tests). */
    public static int stingers(ServerPlayer p) {
        return STINGERS.getOrDefault(p.getUUID(), 0);
    }

    /**
     * A rocket's countdown starts with this player aboard: Burn plays for the flight home, and for the first
     * launch of each kind of rocket, then never again, so it stays special.
     */
    public static void launch(ServerPlayer p, String rocket) {
        StoryEvents.data(p).putBoolean(Guidance.FLEW_ROCKET, true);
        var tag = p.getPersistentData();
        boolean home = FlightHome.cleared(p) && !tag.getBoolean("allclear_burn_home");
        boolean first = !tag.getBoolean("allclear_burn:" + rocket);
        if (!home && !first) return;
        tag.putBoolean("allclear_burn:" + rocket, true);
        if (home) tag.putBoolean("allclear_burn_home", true);
        stinger(p, MusicContext.BURN);
    }

    static MusicContext.Place place(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        Arena facility = Arena.find(p);
        if (facility != null) {
            BlockPos local = facility.local(at);
            var room = FacilityGuide.roomAt(local);
            if (room == com.tmac2k.allclear.worldgen.design.Facility.HEX_HALL) return MusicContext.Place.HEX_HALL;
            if (local.getY() >= -2 && local.getY() <= 30) return MusicContext.Place.FACILITY;
        }
        if (level.dimension() != Level.OVERWORLD) return MusicContext.Place.NONE;
        MusicContext.Place seventh = seventh(level, at);
        if (seventh != MusicContext.Place.NONE) return seventh;
        if (Keystone.inBunker(p, level)) return MusicContext.Place.BUNKER;
        if (com.tmac2k.allclear.cradle.CradleSound.below(level, at)) return MusicContext.Place.CRADLE;
        var centre = com.tmac2k.allclear.worldgen.Anchors.block(level.getSeed(), com.tmac2k.allclear.worldgen.Anchors.SETTLEMENT);
        if (centre.isPresent()) {
            double dx = at.getX() - centre.get().getX(), dz = at.getZ() - centre.get().getZ();
            if (dx * dx + dz * dz <= SETTLEMENT_REACH * SETTLEMENT_REACH) return MusicContext.Place.SETTLEMENT;
        }
        if (inHold(level, at)) return MusicContext.Place.HOLD;
        return MusicContext.Place.NONE;
    }

    /** On the Seventh's steps or in its room: SEVENTH while it lives, SEVENTH_AFTER once it is down or calmed. */
    static MusicContext.Place seventh(ServerLevel level, BlockPos at) {
        Seventh.Data d = Seventh.Data.get(level);
        if (!d.opened || d.room == null || d.grave == null) return MusicContext.Place.NONE;
        if (at.getY() >= d.grave.getY()) return MusicContext.Place.NONE;
        int x0 = Math.min(d.grave.getX(), d.room.getX()) - Seventh.HALF - 2, x1 = Math.max(d.grave.getX(), d.room.getX()) + Seventh.HALF + 2;
        int z0 = Math.min(d.grave.getZ(), d.room.getZ()) - Seventh.HALF - 2, z1 = Math.max(d.grave.getZ(), d.room.getZ()) + Seventh.HALF + 2;
        if (at.getX() < x0 || at.getX() > x1 || at.getZ() < z0 || at.getZ() > z1 || at.getY() < d.room.getY() - 3) return MusicContext.Place.NONE;
        return d.state.isEmpty() ? MusicContext.Place.SEVENTH : MusicContext.Place.SEVENTH_AFTER;
    }

    static boolean inHold(ServerLevel level, BlockPos at) {
        try {
            return level.structureManager().getStructureWithPieceAt(at,
                    h -> h.unwrapKey().map(k -> k.location().getNamespace().equals(HOLD_NAMESPACE)).orElse(false)).isValid();
        } catch (RuntimeException e) {
            return false;
        }
    }

    static int pack(int place, int phase, int flags) {
        return (place & 0xFF) | (phase & 0xFF) << 8 | (flags & 0xFFFF) << 16;
    }

    /** The last cue for a player, unpacked ({place, phase, flags}), or null (game tests). */
    public static int[] last(ServerPlayer p) {
        Integer v = LAST.get(p.getUUID());
        return v == null ? null : new int[] {v & 0xFF, (v >>> 8) & 0xFF, v >>> 16};
    }

    /** How many cues have gone to a player (game tests: an unchanged cue is not re-sent). */
    public static int sent(ServerPlayer p) {
        return SENT.getOrDefault(p.getUUID(), 0);
    }

    static void forget(UUID id) {
        LAST.remove(id);
        SENT.remove(id);
        PACKS.remove(id);
        STINGERS.remove(id);
    }

    static void clearAll() {
        LAST.clear();
        SENT.clear();
        PACKS.clear();
        STINGERS.clear();
    }

}

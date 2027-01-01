package com.tmac2k.allclear.story;

import com.tmac2k.allclear.cinematic.Act0Server;
import com.tmac2k.allclear.registry.ModSounds;
import com.tmac2k.allclear.world.AllClearState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Per-chapter ambience (game plan 11.1): now and then, a quiet bed for a player who is outdoors in the
 * overworld, chosen by the book chapter the world is in. Sparse by design, never a loop:
 *
 * <ul>
 *   <li>Chapter 1 (Stranded): wind; at night, sometimes a Restless calling far off.</li>
 *   <li>Chapter 2 (Keystone): machines humming at the player's base when they are near it; wind elsewhere.</li>
 *   <li>Chapter 3 (All Clear): a faint cyan tone, more often at night.</li>
 * </ul>
 * In every chapter a night may also carry the far call (never with a real Restless within 64 blocks), and indoors
 * at night it is the only thing heard, muffled.
 *
 * Each player is looked at once every {@link #CHECK_TICKS}; a bed plays on one look in {@link #CHANCE}
 * and never sooner than {@link #COOLDOWN_TICKS} after the last, so about one every three minutes outdoors.
 * A chapter change also plays the new chapter's bed once, after its title. All sounds are sent to the
 * one player (Ambient volume slider), nothing is saved.
 */
public final class Ambience {
    private Ambience() {}

    /** {@link #CALL}: only the far Restless call, at night (any chapter, and indoors through the walls). */
    public enum Bed { WIND, WIND_AND_CALL, HUM, CYAN, CALL }

    static final int CHECK_TICKS = 400;
    static final int CHANCE = 4;
    static final int COOLDOWN_TICKS = 2400;
    /** How near the player's base (respawn point) counts as "at the base" for the chapter 2 hum. */
    static final double BASE_RADIUS = 48.0;

    private static final Map<UUID, Long> LAST = new HashMap<>();
    /** Beds each player has been played (for the game test; cleared with the scenes). */
    private static final Map<UUID, Integer> PLAYED = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(Ambience::onTick);
    }

    /** Which bed a world chapter (0-9) plays, by night or day, near the player's base or not. Null: nothing this time. */
    public static Bed bedFor(int chapter, boolean night, boolean nearBase, RandomSource random) {
        return switch (StoryGates.bookChapter(chapter)) {
            case 1 -> night && random.nextBoolean() ? Bed.WIND_AND_CALL : Bed.WIND;
            case 2 -> nearBase ? Bed.HUM : random.nextInt(3) == 0 ? Bed.WIND : null;
            default -> night || random.nextBoolean() ? Bed.CYAN : null;
        };
    }

    private static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();
        if (tick % 20 != 0) return;
        int slot = (tick / 20) % (CHECK_TICKS / 20);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            // Spread the players over the window so no tick does them all.
            if (Math.floorMod(p.getUUID().hashCode(), CHECK_TICKS / 20) != slot) continue;
            Long last = LAST.get(p.getUUID());
            if (last != null && tick - last < COOLDOWN_TICKS) continue;
            if (p.getRandom().nextInt(CHANCE) != 0) continue;
            play(p);
        }
    }

    /** A chapter opened: once its title has had the screen, everyone outdoors hears the new chapter's bed. */
    static void onChapter(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Scenes.after(p, 240, () -> play(p));
    }

    /** No far call while a real Restless is this close: the player would take the bed for the real thing. */
    static final double REAL_RESTLESS_RANGE = 64.0;

    /**
     * Plays this player's bed now, if they are somewhere it belongs. Returns what played, or null. Indoors there
     * is no bed, but at night the far call ({@link Bed#CALL}) may come through the walls, quieter.
     */
    public static Bed play(ServerPlayer p) {
        if (!awake(p) || MusicCues.scoring(p)) return null;   // no bed under a fight's score
        ServerLevel level = p.serverLevel();
        boolean night = level.isNight();
        RandomSource r = p.getRandom();
        if (!outdoors(p)) {
            if (!night || r.nextBoolean() || restlessNear(p)) return null;
            markPlayed(p);
            farCall(p, true);
            return Bed.CALL;
        }
        BlockPos base = base(p);
        Bed bed = bedFor(AllClearState.get(p.server).getChapter(), night, base != null, r);
        // H3: at night, in any chapter, the far call may come on its own or over the chapter's bed.
        if (bed == null && night && r.nextInt(3) == 0) bed = Bed.CALL;
        if (bed == null) return null;
        markPlayed(p);
        boolean call = bed == Bed.WIND_AND_CALL || bed == Bed.CALL || (night && bed != Bed.WIND && r.nextInt(3) == 0);
        switch (bed) {
            case WIND, WIND_AND_CALL -> p.playNotifySound(ModSounds.AMBIENT_WIND.get(), SoundSource.AMBIENT, 0.35F, 0.85F + r.nextFloat() * 0.25F);
            case HUM -> send(p, ModSounds.AMBIENT_HUM, base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5, 3.0F, 0.9F + r.nextFloat() * 0.15F);
            case CYAN -> p.playNotifySound(ModSounds.AMBIENT_CYAN.get(), SoundSource.AMBIENT, 0.25F, 0.95F + r.nextFloat() * 0.1F);
            case CALL -> { }
        }
        if (call) Scenes.after(p, bed == Bed.CALL ? 1 : 40 + r.nextInt(60), () -> {
            if (awake(p) && !restlessNear(p)) farCall(p, !outdoors(p));
        });
        return bed;
    }

    private static void markPlayed(ServerPlayer p) {
        LAST.put(p.getUUID(), (long) p.server.getTickCount());
        PLAYED.merge(p.getUUID(), 1, Integer::sum);
    }

    /**
     * A Restless calling far off ("A distant howl"), somewhere round the player. Through walls it is about half as
     * loud: a positional sound fades linearly to nothing at 64 blocks, so it is placed further out.
     */
    static void farCall(ServerPlayer p, boolean muffled) {
        RandomSource r = p.getRandom();
        double a = r.nextDouble() * Math.PI * 2, d = muffled ? 50 + r.nextDouble() * 8 : 32 + r.nextDouble() * 20;
        send(p, ModSounds.AMBIENT_RESTLESS_FAR, p.getX() + Math.cos(a) * d, p.getY() + 2, p.getZ() + Math.sin(a) * d,
                4.0F, 0.85F + r.nextFloat() * 0.2F);
    }

    /** A real Restless within {@link #REAL_RESTLESS_RANGE}. */
    static boolean restlessNear(ServerPlayer p) {
        return !p.serverLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class,
                p.getBoundingBox().inflate(REAL_RESTLESS_RANGE), net.minecraft.world.entity.LivingEntity::isAlive).isEmpty();
    }

    /** No bed now: not playing, in a cinematic or a motif, or under a score. */
    public static boolean hushed(ServerPlayer p) {
        return !awake(p) || MusicCues.scoring(p);
    }

    /** Outdoors in the overworld, playing, and not in the middle of a cinematic or a motif. */
    static boolean fits(ServerPlayer p) {
        return awake(p) && outdoors(p);
    }

    /** In the overworld, playing, and not in the middle of a cinematic or a motif. */
    static boolean awake(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || p.hasDisconnected()) return false;
        if (p.level().dimension() != Level.OVERWORLD) return false;
        return !Act0Server.isWatching(p) && !Motif.busy(p);
    }

    static boolean outdoors(ServerPlayer p) {
        return p.level().canSeeSky(BlockPos.containing(p.getEyePosition()));
    }

    /** The player's respawn point when they are near it in this dimension, else null. */
    private static BlockPos base(ServerPlayer p) {
        BlockPos home = p.getRespawnPosition();
        if (home == null || p.getRespawnDimension() != p.level().dimension()) return null;
        return home.distToCenterSqr(p.position()) <= BASE_RADIUS * BASE_RADIUS ? home : null;
    }

    private static void send(ServerPlayer p, Holder<SoundEvent> sound, double x, double y, double z, float volume, float pitch) {
        p.connection.send(new ClientboundSoundPacket(sound, SoundSource.AMBIENT, x, y, z, volume, pitch, p.getRandom().nextLong()));
    }

    /** Beds this player has been played since the scenes were last cleared (game tests). */
    public static int played(ServerPlayer p) {
        return PLAYED.getOrDefault(p.getUUID(), 0);
    }

    static void forget(UUID id) {
        LAST.remove(id);
    }

    static void clearAll() {
        LAST.clear();
        PLAYED.clear();
    }
}

package com.tmac2k.allclear.client;

import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.story.MusicContext;
import com.tmac2k.allclear.story.StoryGates;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The client half of the music (docs/music-design.md). On every {@link SelectMusicEvent} (once a client tick) it
 * builds {@link MusicContext.Inputs} from what the client knows plus the server's last {@link StoryNetwork.MusicCue},
 * picks a context and either leaves vanilla's choice, silences it, hands Minecraft one of the music jar's events
 * (situational music), or plays a score itself: the STEWARD stems, the Seventh's loop and the endings, as
 * non-positional sounds on the Music channel with one-second fades.
 *
 * <p>NeoForge's music manager treats {@code setMusic(null)} as "stop now" and zeroes its delay, so whatever is
 * handed over next would start at once. The director therefore keeps a quiet spell of its own after any stretch
 * of silence or score: the next context's own min-max delay, capped at {@value #QUIET_MIN}-{@value #QUIET_MAX} ticks (vanilla's
 * 10-20 minutes outlasted a whole day, so after a silent night the day passed with no music), before its music
 * is let through. Two more things
 * keep it from cutting tracks: a change of time of day lets the playing track finish, and a place has to hold for
 * {@value #PLACE_SETTLE} ticks before it counts (walking along a settlement's edge does not flip the music).
 *
 * <p>The overworld pools share the slot with vanilla: each time a track slot comes up the director rolls
 * {@link MusicTracks#ourShare}, and otherwise leaves Minecraft's own choice (biome music included) alone.
 *
 * <p>The music jar is optional: events are looked up by id, and anything missing falls back to vanilla
 * (STEWARD to the Ender Dragon's music, as before the score existed; the endings to the Motif alone).
 */
public final class MusicDirector {
    private MusicDirector() {}

    private static final float FADE_STEP = 0.05F;
    /** -6 dB while the Motif's bells sound, for four seconds. */
    private static final float DUCK = 0.5F;
    private static final int DUCK_TICKS = 80;
    /** A place must hold this long before the music follows it (six seconds). */
    static final int PLACE_SETTLE = 120;

    private static final RandomSource RNG = RandomSource.create();
    private static StoryNetwork.MusicCue cue = new StoryNetwork.MusicCue(0, 0, 0);
    @Nullable private static ScorePlayer score;
    @Nullable private static MusicContext scoreContext;
    /** An ending's score is under way: it plays out whatever the place does. */
    private static boolean endingPlaying;
    private static int duckTicks;
    private static final Map<MusicContext, Music> MUSIC = new EnumMap<>(MusicContext.class);

    /** Client ticks seen (one {@link SelectMusicEvent} each). */
    private static int ticks;
    /** The last tick handed the manager nothing; the next music waits out a quiet spell first. */
    private static boolean held;
    private static int quietUntil;
    @Nullable private static MusicContext lastContext;
    private static boolean lastNight;
    /** What went to the manager last tick (null = silence). */
    @Nullable private static Music lastMusic;
    /** A time-of-day change waits for the playing track to end. */
    private static boolean finishing;
    private static int stablePlace, pendingPlace, pendingSince;
    @Nullable private static MusicContext poolContext;
    private static boolean poolOurs, poolWasPlaying;

    /** After a death, two minutes without situational music: silence instead of a sting. */
    static final int RESPAWN_QUIET = 2 * 60 * 20;
    private static int respawnQuietUntil = Integer.MIN_VALUE;

    public static void register(IEventBus bus) {
        StoryNetwork.setClientMusicHandler(MusicDirector::onCue);
        StoryNetwork.setClientStingerHandler(MusicDirector::onStinger);
        bus.addListener(MusicDirector::onSelectMusic);
        bus.addListener(MusicDirector::onPlaySound);
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> reset());
        bus.addListener((ClientPlayerNetworkEvent.Clone e) -> {
            if (e.getOldPlayer().isDeadOrDying()) respawnQuietUntil = ticks + RESPAWN_QUIET;
        });
    }

    /** A story beat's stinger: plays once over whatever was on (it fades), like an ending. */
    private static void onStinger(int ordinal) {
        MusicContext[] all = MusicContext.values();
        if (ordinal < 0 || ordinal >= all.length || !all[ordinal].stinger()) return;
        if (StorySettings.music() == MusicContext.Mode.OFF) return;
        if (endingPlaying && scoreContext != null && !scoreContext.stinger()) return;   // an ending is never cut
        stopScore();
        if (startScore(all[ordinal], 0)) endingPlaying = true;
    }

    private static void reset() {
        cue = new StoryNetwork.MusicCue(0, 0, 0);
        stopScore();
        endingPlaying = false;
        stablePlace = pendingPlace = 0;
        lastContext = null;
        lastMusic = null;
        finishing = false;
        poolContext = null;
    }

    private static void onCue(StoryNetwork.MusicCue c) {
        MusicContext before = MusicContext.ending(cue.flags());
        MusicContext ending = MusicContext.ending(c.flags());
        cue = c;
        if (ending != null && before == null && StorySettings.music() != MusicContext.Mode.OFF) {
            stopScore();
            if (startScore(ending, 0)) {
                endingPlaying = true;
                StorySettings.markEndingHeard();
            }
        }
        // The last night: Pack fades up under Window while a wave is on.
        if (score != null && scoreContext == MusicContext.LAST_NIGHT) score.targets(MusicContext.LAST_NIGHT, 0, c.flags());
    }

    private static void onPlaySound(PlaySoundEvent event) {
        SoundInstance s = event.getSound();
        if (s == null) return;
        ResourceLocation id = s.getLocation();
        if (id.getNamespace().equals("allclear") && id.getPath().startsWith("story.recall")) duckTicks = DUCK_TICKS;
    }

    private static void onSelectMusic(SelectMusicEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if (duckTicks > 0) duckTicks--;
        Music want = choose(mc, event);
        if (want == null) {
            held = true;
        } else if (held) {
            held = false;
            quietUntil = ticks + delay(want);
        }
        Music out = want != null && ticks - quietUntil < 0 ? null : paced(want);
        lastMusic = out;
        if (out != event.getMusic()) event.setMusic(out);
    }

    /** What the manager should have this tick: null for silence (or a score of ours), else a {@link Music}. */
    @Nullable
    private static Music choose(Minecraft mc, SelectMusicEvent event) {
        if (endingPlaying) {
            if (score != null && score.playing()) return null;
            endingPlaying = false;
            score = null;
            scoreContext = null;
        }
        MusicContext.Inputs in = inputs(mc, event.getOriginalMusic());
        MusicContext ctx = MusicContext.pick(in);
        SoundInstance playing = event.getPlayingMusic();
        boolean active = playing != null && mc.getSoundManager().isActive(playing);
        // Dusk and dawn don't cut a track: it plays out, then the new context takes over.
        if (lastContext != null && ctx != lastContext && in.night() != lastNight && !ctx.score() && !lastContext.score()
                && active && lastMusic != null) {
            finishing = true;
        }
        lastNight = in.night();
        lastContext = ctx;
        if (MusicTracks.ourShare(ctx) >= 1F) poolContext = null;   // coming back to a shared pool rolls afresh
        if (finishing) {
            if (active && !ctx.score() && lastMusic != null) return lastMusic;
            finishing = false;
        }

        // STEWARD's fight plays no music (owner, Dec 10: the score there sounded wrong); its own sounds carry it.
        if (isSteward(ctx)) {
            if (score != null) stopScore();
            return null;
        }
        if (ctx.score()) {
            if (!startScore(ctx, in.stewardPhase()) && (isSteward(ctx) || ctx == MusicContext.ARGUS)) {
                // No music jar: STEWARD and ARGUS fall back to the dragon's music, the rest to silence.
                stopScore();
                return Musics.END_BOSS;
            }
            return null;
        }
        if (score != null) stopScore();
        // Two minutes' quiet after a death.
        if (ticks - respawnQuietUntil < 0) return null;
        if (ctx == MusicContext.DRAGON) return Musics.END_BOSS;
        if (ctx == MusicContext.VANILLA) return event.getOriginalMusic();
        if (ctx.silent()) return null;
        Music ours = music(mc, ctx);
        if (ours == null) return event.getOriginalMusic();
        float share = MusicTracks.ourShare(ctx);
        if (share >= 1F) return ours;
        if (share <= 0F) return event.getOriginalMusic();
        // A shared pool: roll once per track slot (on entering the context, and each time a track ends).
        if (ctx != poolContext || (!active && poolWasPlaying)) {
            poolContext = ctx;
            poolOurs = RNG.nextFloat() < share;
        }
        poolWasPlaying = active;
        return poolOurs ? ours : event.getOriginalMusic();
    }

    /** The quiet spell after silence is at most one to three minutes. */
    static final int QUIET_MIN = 60 * 20, QUIET_MAX = 3 * 60 * 20;

    private static final Map<Music, Music> PACED = new java.util.IdentityHashMap<>();

    /**
     * The same music with its gap between tracks capped at {@value #QUIET_MIN}-{@value #QUIET_MAX} ticks. Vanilla's
     * overworld music waits 10-20 minutes between tracks (and on joining a world), and it holds most of the day's
     * slots, so a short session often heard no music at all. The manager also pulls a pending delay down to the
     * music's max each tick, so a long wait already under way shortens too. Cached, so the same music stays the
     * same instance from tick to tick.
     */
    @Nullable
    private static Music paced(@Nullable Music m) {
        if (m == null || m.getMaxDelay() <= QUIET_MAX) return m;
        return PACED.computeIfAbsent(m, k -> new Music(k.getEvent(),
                Math.min(QUIET_MIN, k.getMinDelay()), QUIET_MAX, k.replaceCurrentMusic()));
    }

    /** The quiet spell before music returns after silence: the music's own min-max delay, capped at one to three minutes. */
    private static int delay(Music m) {
        int min = Math.min(QUIET_MIN, Math.max(0, m.getMinDelay()));
        int max = Math.max(min, Math.min(QUIET_MAX, m.getMaxDelay()));
        return min + (max > min ? RNG.nextInt(max - min + 1) : 0);
    }

    private static boolean isSteward(MusicContext ctx) {
        return ctx == MusicContext.STEWARD_1 || ctx == MusicContext.STEWARD_2 || ctx == MusicContext.STEWARD_3;
    }

    static MusicContext.Inputs inputs(Minecraft mc, @Nullable Music original) {
        Level level = mc.level;
        boolean title = level == null || mc.player == null;
        MusicContext.Dimension dim = MusicContext.Dimension.OVERWORLD;
        boolean night = false, deep = false;
        int roll = 0;
        if (level != null) {
            dim = dimension(level.dimension().location());
            long time = level.getDayTime();
            long t = Math.floorMod(time, 24000L);
            // A thunderstorm by day follows the night's rules: mobs spawn in it, and the music agrees.
            night = dim == MusicContext.Dimension.OVERWORLD && (t >= 13000 && t < 23000 || level.isThundering());
            roll = MusicContext.nightRoll(time);
            if (mc.player != null && dim == MusicContext.Dimension.OVERWORLD && mc.player.getY() < 0) {
                deep = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, mc.player.blockPosition()) == 0;
            }
        }
        String orig = original == null ? "" : original.getEvent().value().getLocation().toString();
        return new MusicContext.Inputs(StorySettings.music(),
                mc.screen instanceof com.tmac2k.allclear.client.cinematic.CinematicScreen,
                mc.screen instanceof WinScreen, title, dim, night, roll, StoryGates.clientChapter(),
                title ? MusicContext.Place.NONE : MusicContext.Place.of(settledPlace(cue.place())), title ? 0 : cue.phase(), title ? 0 : cue.flags(),
                orig.equals("minecraft:music.dragon"), orig.equals("minecraft:music.under_water"), orig.equals("minecraft:music.creative"),
                deep, StorySettings.endingHeard());
    }

    /**
     * The cue's place once it has held for {@link #PLACE_SETTLE} ticks. The Seventh's room switches at once both
     * ways in (its fight and its mourning are story beats); leaving it settles like any other place.
     */
    private static int settledPlace(int raw) {
        if (raw != pendingPlace) {
            pendingPlace = raw;
            pendingSince = ticks;
        }
        boolean immediate = raw == MusicContext.Place.SEVENTH.ordinal() || raw == MusicContext.Place.SEVENTH_AFTER.ordinal();
        if (raw != stablePlace && (immediate || ticks - pendingSince >= PLACE_SETTLE)) stablePlace = raw;
        return stablePlace;
    }

    static MusicContext.Dimension dimension(ResourceLocation id) {
        String s = id.toString();
        if (s.equals("minecraft:overworld")) return MusicContext.Dimension.OVERWORLD;
        if (s.equals("minecraft:the_nether")) return MusicContext.Dimension.NETHER;
        if (s.equals("minecraft:the_end")) return MusicContext.Dimension.END;
        if (id.getNamespace().equals("ad_astra")) {
            if (id.getPath().equals("moon")) return MusicContext.Dimension.MOON;
            if (id.getPath().equals("mars")) return MusicContext.Dimension.MARS;
            if (id.getPath().endsWith("_orbit")) return MusicContext.Dimension.ORBIT;
        }
        return MusicContext.Dimension.OTHER;
    }

    /** The jar's event for a context, if the jar is installed. */
    @Nullable
    private static SoundEvent event(Minecraft mc, MusicContext ctx) {
        MusicTracks.Track t = MusicTracks.get(ctx);
        return t == null ? null : event(mc, t.event());
    }

    @Nullable
    private static SoundEvent event(Minecraft mc, String path) {
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(MusicTracks.NAMESPACE, path);
        if (mc.getSoundManager().getSoundEvent(rl) == null) return null;
        return SoundEvent.createVariableRangeEvent(rl);
    }

    @Nullable
    private static Music music(Minecraft mc, MusicContext ctx) {
        Music cached = MUSIC.get(ctx);
        if (cached != null && mc.getSoundManager().getSoundEvent(cached.getEvent().value().getLocation()) != null) return cached;
        SoundEvent e = event(mc, ctx);
        MusicTracks.Track t = MusicTracks.get(ctx);
        if (e == null || t == null) return null;
        Music m = new Music(Holder.direct(e), t.minDelay(), t.maxDelay(), t.replace());
        MUSIC.put(ctx, m);
        return m;
    }

    // ---------------------------------------------------------------- the score player

    /**
     * Makes sure the score for {@code ctx} is playing. STEWARD's three stems start together on the first phase
     * and stay running; a phase change only fades stems in or out, so the fight never restarts from bar 1.
     *
     * @return false if the music jar lacks it
     */
    private static boolean startScore(MusicContext ctx, int stewardPhase) {
        Minecraft mc = Minecraft.getInstance();
        boolean steward = isSteward(ctx);
        if (score != null && scoreContext != null && (scoreContext == ctx || (steward && isSteward(scoreContext)))) {
            score.targets(ctx, stewardPhase, cue.flags());
            scoreContext = ctx;
            return true;
        }
        List<SoundEvent> events = new ArrayList<>();
        if (steward) {
            for (MusicContext stem : MusicTracks.STEWARD_STEMS) {
                SoundEvent e = event(mc, stem);
                if (e == null) return false;
                events.add(e);
            }
        } else {
            SoundEvent e = event(mc, ctx);
            if (e == null) return false;
            events.add(e);
            for (String layer : MusicTracks.extraLayers(ctx)) {
                SoundEvent extra = event(mc, layer);
                if (extra == null) return false;
                events.add(extra);
            }
        }
        stopScore();
        score = new ScorePlayer(events, ctx.loops());
        score.targets(ctx, stewardPhase, cue.flags());
        scoreContext = ctx;
        score.play(mc);
        return true;
    }

    /** Fades the playing score out (its layers stop themselves at silence). */
    private static void stopScore() {
        if (score != null) score.fadeOut();
        score = null;
        scoreContext = null;
    }

    /** One score: one or more layers started on the same tick, each with its own fade target. */
    private static final class ScorePlayer {
        final List<Layer> layers = new ArrayList<>();

        ScorePlayer(List<SoundEvent> events, boolean loop) {
            for (SoundEvent e : events) layers.add(new Layer(e, loop));
        }

        void play(Minecraft mc) {
            for (Layer l : layers) mc.getSoundManager().play(l);
        }

        /**
         * Each layer's level: STEWARD's stem i sounds from phase i on; on the last night Pack (the second layer)
         * runs at half level while a wave is on and silent otherwise; every other layer plays in full.
         */
        void targets(MusicContext ctx, int phase, int flags) {
            for (int i = 0; i < layers.size(); i++) {
                float t;
                if (isSteward(ctx)) t = i < Math.max(1, phase) ? 1F : 0F;
                else if (ctx == MusicContext.LAST_NIGHT && i == 1) t = (flags & MusicContext.PACK_ON) != 0 ? 0.5F : 0F;
                else t = 1F;
                layers.get(i).target = t;
            }
        }

        void fadeOut() {
            for (Layer l : layers) {
                l.target = 0F;
                l.fadingOut = true;
            }
        }

        boolean playing() {
            Layer first = layers.get(0);
            return !first.isStopped() && Minecraft.getInstance().getSoundManager().isActive(first);
        }
    }

    /** A score layer: non-positional, on the Music slider, fading a second at a time; silent layers keep running. */
    private static final class Layer extends AbstractTickableSoundInstance {
        private float level;
        float target = 1F;
        private boolean fadingOut;

        Layer(SoundEvent event, boolean loop) {
            super(event, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.looping = loop;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.0001F;
        }

        @Override
        public void tick() {
            float goal = target * (duckTicks > 0 ? DUCK : 1F);
            if (level < goal) level = Math.min(goal, level + FADE_STEP);
            else if (level > goal) level = Math.max(goal, level - FADE_STEP);
            // A stem waiting for its phase sits at silence but keeps running; only a stopped score lets go.
            if (fadingOut && level <= 0F) {
                stop();
                return;
            }
            this.volume = Math.max(0.0001F, level);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}

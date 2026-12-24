package com.tmac2k.allclear.network;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.StoryGates;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Story messages, all server → client:
 * <ul>
 *   <li>{@link Gates}: the chapter and the mod gate table, for tooltips.</li>
 *   <li>{@link Thought}: one of the player's own thoughts (or STEWARD's voice) to show as a caption.</li>
 *   <li>{@link Visor}: the day-one sunset countdown on or off.</li>
 * </ul>
 */
public final class StoryNetwork {
    private StoryNetwork() {}

    public static final String VERSION = "5";   // 2: the relay parts line (D2); 3: thought arguments (C0); 4: the mission card (E S4); 5: choices

    private static Consumer<Thought> clientThoughtHandler = t -> {};
    private static Consumer<Visor> clientVisorHandler = v -> {};

    public static void setClientHandlers(Consumer<Thought> thought, Consumer<Visor> visor) {
        clientThoughtHandler = thought;
        clientVisorHandler = visor;
    }

    private static Consumer<MusicCue> clientMusicHandler = c -> {};

    public static void setClientMusicHandler(Consumer<MusicCue> music) {
        clientMusicHandler = music;
    }

    private static Consumer<Integer> clientStingerHandler = c -> {};

    public static void setClientStingerHandler(Consumer<Integer> stinger) {
        clientStingerHandler = stinger;
    }

    private static final StreamCodec<ByteBuf, Map<String, Integer>> MAP =
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.stringUtf8(256), ByteBufCodecs.VAR_INT);

    public record Gates(int chapter, Map<String, Integer> namespaces, Map<String, Integer> ids) implements CustomPacketPayload {
        public static final Type<Gates> TYPE = new Type<>(AllClear.id("story_gates"));
        public static final StreamCodec<ByteBuf, Gates> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Gates::chapter, MAP, Gates::namespaces, MAP, Gates::ids, Gates::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * @param key translation key of the line
     * @param voice 0 = the player's own thought (orange), 1 = STEWARD (cyan)
     */
    /** @param args C0: at most four arguments for the line (names), only ever for STEWARD, Marian, Noor and the crew. */
    public record Thought(String key, int voice, java.util.List<String> args) implements CustomPacketPayload {
        public Thought(String key, int voice) { this(key, voice, java.util.List.of()); }

        public static final Type<Thought> TYPE = new Type<>(AllClear.id("story_thought"));
        public static final StreamCodec<ByteBuf, Thought> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(128), Thought::key, ByteBufCodecs.VAR_INT, Thought::voice,
                ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(4)), Thought::args, Thought::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** @param sunsetTick the day time (0–24000) of sunset to count down to, or -1 to hide the visor line */
    public record Visor(int sunsetTick) implements CustomPacketPayload {
        public static final Type<Visor> TYPE = new Type<>(AllClear.id("story_visor"));
        public static final StreamCodec<ByteBuf, Visor> CODEC = StreamCodec.composite(ByteBufCodecs.INT, Visor::sunsetTick, Visor::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * What only the server knows about where the player is, musically (docs/music-design.md): the place
     * ({@code MusicContext.Place} ordinal), STEWARD's fight phase (0 = none) and {@code MusicContext} flag bits
     * (revealed, hunt night, post-game, an ending's score starting).
     */
    public record MusicCue(int place, int phase, int flags) implements CustomPacketPayload {
        public static final Type<MusicCue> TYPE = new Type<>(AllClear.id("story_music"));
        public static final StreamCodec<ByteBuf, MusicCue> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MusicCue::place, ByteBufCodecs.VAR_INT, MusicCue::phase, ByteBufCodecs.VAR_INT, MusicCue::flags, MusicCue::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A one-off music stinger at a story beat: a {@code MusicContext} ordinal (First Light, Burn, First Contact). */
    public record MusicStinger(int context) implements CustomPacketPayload {
        public static final Type<MusicStinger> TYPE = new Type<>(AllClear.id("story_stinger"));
        public static final StreamCodec<ByteBuf, MusicStinger> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MusicStinger::context, MusicStinger::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Visor guidance (game plan 13.1): the player's current objective ({@code Guidance.Objective}). An empty
     * id clears the card; a target with a dimension puts up the distance marker; checks are a checklist's
     * line names ({@code guidance.allclear.<id>.<name>}), with bit i of {@code ticked} set when line i is met.
     */
    public record Objective(String id, int have, int need, boolean hasTarget, long target, String dimension,
                            java.util.List<String> checks, int ticked, int relay) implements CustomPacketPayload {
        public static final Type<Objective> TYPE = new Type<>(AllClear.id("story_objective"));
        private static final StreamCodec<ByteBuf, java.util.List<String>> CHECKS = ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(8));
        public static final StreamCodec<ByteBuf, Objective> CODEC = StreamCodec.of(
                (buf, o) -> {
                    ByteBufCodecs.stringUtf8(64).encode(buf, o.id());
                    ByteBufCodecs.VAR_INT.encode(buf, o.have());
                    ByteBufCodecs.VAR_INT.encode(buf, o.need());
                    ByteBufCodecs.BOOL.encode(buf, o.hasTarget());
                    ByteBufCodecs.VAR_LONG.encode(buf, o.target());
                    ByteBufCodecs.stringUtf8(128).encode(buf, o.dimension());
                    CHECKS.encode(buf, o.checks());
                    ByteBufCodecs.VAR_INT.encode(buf, o.ticked());
                    ByteBufCodecs.VAR_INT.encode(buf, o.relay() + 1);   // D2: -1 (hidden) sent as 0
                },
                buf -> new Objective(ByteBufCodecs.stringUtf8(64).decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf),
                        ByteBufCodecs.stringUtf8(128).decode(buf), CHECKS.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf) - 1));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Stage 16: whether this player is cleared for the one flight home, so the planet screen offers Mars. */
    public record Clearance(boolean cleared) implements CustomPacketPayload {
        public static final Type<Clearance> TYPE = new Type<>(AllClear.id("story_clearance"));
        public static final StreamCodec<ByteBuf, Clearance> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Clearance::cleared, Clearance::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void sendClearance(ServerPlayer player, boolean cleared) {
        send(player, new Clearance(cleared));
    }

    /** Line of Sight: where the Porchlight holds, so the client can draw its light in the sky from the ground. */
    public record Sky(long porchlight, boolean signed) implements CustomPacketPayload {
        public static final Type<Sky> TYPE = new Type<>(AllClear.id("story_sky"));
        public static final StreamCodec<ByteBuf, Sky> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Sky::porchlight, ByteBufCodecs.BOOL, Sky::signed, Sky::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void sendSky(ServerPlayer player, net.minecraft.core.BlockPos porchlight, boolean signed) {
        send(player, new Sky(porchlight.asLong(), signed));
    }

    /**
     * Proposal D3: Marian Colony's launch readiness on the visor. {@code mode} 0 STEWARD's (cyan), 1 Marian's (you
     * speak to them yourself), 2 launched, 3 hidden. {@code delta} the last move (0 on login or the reveal).
     */
    public record Readiness(int value, int delta, int mode) implements CustomPacketPayload {
        public static final Type<Readiness> TYPE = new Type<>(AllClear.id("story_readiness"));
        public static final StreamCodec<ByteBuf, Readiness> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Readiness::value,
                ByteBufCodecs.VAR_INT, Readiness::delta, ByteBufCodecs.VAR_INT, Readiness::mode, Readiness::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static java.util.function.Consumer<Readiness> clientReadinessHandler = r -> {};

    public static void setClientReadinessHandler(java.util.function.Consumer<Readiness> handler) {
        clientReadinessHandler = handler;
    }

    /** The readiness this player should see, or null before the reveal (they don't know what STEWARD is yet). */
    public static Readiness readinessFor(ServerPlayer player, int delta) {
        if (!com.tmac2k.allclear.story.Story.has(player, "the_reveal")) return null;
        var state = com.tmac2k.allclear.world.AllClearState.get(player.server);
        int mode;
        if (com.tmac2k.allclear.story.Endings.ended(player)) mode = 3;
        else if (state.has("launched")) mode = 2;
        else if (com.tmac2k.allclear.story.Story.has(player, "marian_contact") || state.has("argus_down") || state.isStewardDestroyed()) mode = 1;
        else mode = 0;
        return new Readiness(state.getReadiness(), delta, mode);
    }

    public static void sendReadiness(ServerPlayer player, int delta) {
        Readiness r = readinessFor(player, delta);
        if (r != null) send(player, r);
    }

    private static Consumer<Objective> clientObjectiveHandler = o -> {};

    public static void setClientObjectiveHandler(Consumer<Objective> handler) {
        clientObjectiveHandler = handler;
    }

    /**
     * A perimeter laser (docs/facility-defenses.md), drawn as a solid beam by {@code PerimeterBeamRenderer}: from a
     * spire head to a point, or to an entity it follows while it lasts.
     *
     * @param target entity id the beam follows, or -1 to end at (tx, ty, tz)
     * @param kind 0 = the thin targeting line of the tell, 1 = the shot
     */
    public record Beam(double fx, double fy, double fz, int target, double tx, double ty, double tz, int ticks, int kind)
            implements CustomPacketPayload {
        public static final Type<Beam> TYPE = new Type<>(AllClear.id("perimeter_beam"));
        public static final StreamCodec<ByteBuf, Beam> CODEC = StreamCodec.of(
                (buf, b) -> {
                    buf.writeDouble(b.fx()); buf.writeDouble(b.fy()); buf.writeDouble(b.fz());
                    ByteBufCodecs.VAR_INT.encode(buf, b.target());
                    buf.writeDouble(b.tx()); buf.writeDouble(b.ty()); buf.writeDouble(b.tz());
                    ByteBufCodecs.VAR_INT.encode(buf, b.ticks());
                    ByteBufCodecs.VAR_INT.encode(buf, b.kind());
                },
                buf -> new Beam(buf.readDouble(), buf.readDouble(), buf.readDouble(), ByteBufCodecs.VAR_INT.decode(buf),
                        buf.readDouble(), buf.readDouble(), buf.readDouble(), ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static Consumer<Beam> clientBeamHandler = b -> {};

    public static void setClientBeamHandler(Consumer<Beam> handler) {
        clientBeamHandler = handler;
    }

    public static void sendBeam(ServerPlayer player, Beam beam) {
        send(player, beam);
    }

    /** True when this player's client draws the objective card (a real client with the channel). */
    public static boolean takesGuidance(ServerPlayer player) {
        return player.connection != null && player.connection.hasChannel(Objective.TYPE);
    }

    public static void sendObjective(ServerPlayer player, com.tmac2k.allclear.story.Guidance.Objective o) {
        send(player, new Objective(o.id(), o.have(), o.need(), o.target() != null,
                o.target() == null ? 0L : o.target().pos().asLong(),
                o.target() == null ? "" : o.target().dimension().location().toString(), o.checks(), o.ticked(), o.relay()));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.playToClient(MissionCard.TYPE, MissionCard.CODEC, (p, ctx) -> clientCardHandler.accept(p));   // E S4
        registrar.playToClient(Choice.TYPE, Choice.CODEC, (p, ctx) -> clientChoiceHandler.accept(p));
        registrar.playToClient(Gates.TYPE, Gates.CODEC, (p, ctx) -> StoryGates.acceptSync(p.chapter(), p.namespaces(), p.ids()));
        registrar.playToClient(Thought.TYPE, Thought.CODEC, (p, ctx) -> clientThoughtHandler.accept(p));
        registrar.playToClient(Visor.TYPE, Visor.CODEC, (p, ctx) -> clientVisorHandler.accept(p));
        registrar.playToClient(MusicCue.TYPE, MusicCue.CODEC, (p, ctx) -> clientMusicHandler.accept(p));
        registrar.playToClient(MusicStinger.TYPE, MusicStinger.CODEC, (p, ctx) -> clientStingerHandler.accept(p.context()));
        registrar.playToClient(Objective.TYPE, Objective.CODEC, (p, ctx) -> clientObjectiveHandler.accept(p));
        registrar.playToClient(Beam.TYPE, Beam.CODEC, (p, ctx) -> clientBeamHandler.accept(p));
        registrar.playToClient(Clearance.TYPE, Clearance.CODEC, (p, ctx) -> com.tmac2k.allclear.story.FlightHome.clientCleared = p.cleared());
        registrar.playToClient(Sky.TYPE, Sky.CODEC, (p, ctx) -> {
            com.tmac2k.allclear.sky.Ship.clientOrigin = net.minecraft.core.BlockPos.of(p.porchlight());
            com.tmac2k.allclear.sky.Ship.clientSigned = p.signed();
        });
        registrar.playToClient(Readiness.TYPE, Readiness.CODEC, (p, ctx) -> clientReadinessHandler.accept(p));
    }

    /** A question on the player's screen: its title, and for each answer a label, what it does (translation keys) and the command it runs. */
    public record Choice(String title, java.util.List<String> labels, java.util.List<String> details, java.util.List<String> commands) implements CustomPacketPayload {
        public static final Type<Choice> TYPE = new Type<>(AllClear.id("story_choice"));
        private static final StreamCodec<ByteBuf, java.util.List<String>> LIST = ByteBufCodecs.stringUtf8(128).apply(ByteBufCodecs.list(6));
        public static final StreamCodec<ByteBuf, Choice> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(128), Choice::title, LIST, Choice::labels, LIST, Choice::details, LIST, Choice::commands, Choice::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static Consumer<Choice> clientChoiceHandler = c -> {};

    public static void setClientChoiceHandler(Consumer<Choice> h) {
        clientChoiceHandler = h;
    }

    public static void sendChoice(ServerPlayer player, Choice choice) {
        send(player, choice);
    }

    /** E S4: the mission card, as lines already in words. */
    public record MissionCard(java.util.List<String> lines) implements CustomPacketPayload {
        public static final Type<MissionCard> TYPE = new Type<>(AllClear.id("mission_card"));
        public static final StreamCodec<ByteBuf, MissionCard> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), MissionCard::lines, MissionCard::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static java.util.function.Consumer<MissionCard> clientCardHandler = c -> {};

    public static void setClientCardHandler(java.util.function.Consumer<MissionCard> h) {
        clientCardHandler = h;
    }

    public static void sendCard(ServerPlayer player, java.util.List<String> lines) {
        send(player, new MissionCard(new java.util.ArrayList<>(lines)));
    }

    /** True when this player's client takes music cues (a real client with the channel). */
    public static boolean takesMusic(ServerPlayer player) {
        return player.connection != null && player.connection.hasChannel(MusicCue.TYPE);
    }

    public static void sendMusic(ServerPlayer player, int place, int phase, int flags) {
        send(player, new MusicCue(place, phase, flags));
    }

    public static void sendStinger(ServerPlayer player, int context) {
        send(player, new MusicStinger(context));
    }

    /** Sends to a real client only: test mock players and clients without the channel are skipped. */
    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection == null || !player.connection.hasChannel(payload.type())) return;
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void sendGates(ServerPlayer player, int chapter, Map<String, Integer> namespaces, Map<String, Integer> ids) {
        send(player, new Gates(chapter, new HashMap<>(namespaces), new HashMap<>(ids)));
    }

    public static void sendThought(ServerPlayer player, String key, int voice) {
        send(player, new Thought(key, voice));
    }

    public static void sendThought(ServerPlayer player, String key, int voice, java.util.List<String> args) {
        send(player, new Thought(key, voice, args));
    }

    public static void sendVisor(ServerPlayer player, int sunsetTick) {
        send(player, new Visor(sunsetTick));
    }
}

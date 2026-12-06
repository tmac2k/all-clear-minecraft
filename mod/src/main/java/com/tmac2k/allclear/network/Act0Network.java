package com.tmac2k.allclear.network;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cinematic.Act0Server;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Act 0 opening cinematic messages. The server decides when the opening plays and records the
 * result; the client only plays it.
 *
 * <ul>
 *   <li>{@link Start} (server → client): play the opening for this session, offering to resume from
 *       the scene {@code resumeSceneId} names, if any.</li>
 *   <li>{@link Progress} (client → server): the player reached a scene (kept for resume).</li>
 *   <li>{@link Finish} (client → server): the opening ended (completed, skipped or failed).</li>
 * </ul>
 * Handlers run on the main thread (the registrar default). The client handler is installed by the
 * client-only mod class, so this class never references client code.
 */
public final class Act0Network {
    private Act0Network() {}

    /** 2: Start and Progress carry the stable scene id (resume survives scenes being inserted). */
    public static final String VERSION = "2";
    private static final int MAX_SCENE_ID = 64;

    /** Set by {@code AllClearClient}; does nothing on a dedicated server (which never receives Start). */
    private static Consumer<Start> clientStartHandler = start -> {};

    public static void setClientStartHandler(Consumer<Start> handler) {
        clientStartHandler = handler;
    }

    /** @param resumeSceneId stable id of the scene to offer resuming from, {@code ""} to start at the beginning */
    public record Start(int session, String resumeSceneId) implements CustomPacketPayload {
        public static final Type<Start> TYPE = new Type<>(AllClear.id("act0_start"));
        public static final StreamCodec<ByteBuf, Start> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Start::session, ByteBufCodecs.stringUtf8(MAX_SCENE_ID), Start::resumeSceneId, Start::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** @param scene position in the client's cut; {@code sceneId} its stable id (what resume uses) */
    public record Progress(int session, int scene, String sceneId) implements CustomPacketPayload {
        public static final Type<Progress> TYPE = new Type<>(AllClear.id("act0_progress"));
        public static final StreamCodec<ByteBuf, Progress> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Progress::session, ByteBufCodecs.VAR_INT, Progress::scene,
                ByteBufCodecs.stringUtf8(MAX_SCENE_ID), Progress::sceneId, Progress::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * @param outcome ordinal of {@link com.tmac2k.allclear.cinematic.CinematicController.Outcome}
     * @param completionVersion the cut the client played
     */
    public record Finish(int session, int outcome, int scene, int completionVersion) implements CustomPacketPayload {
        public static final Type<Finish> TYPE = new Type<>(AllClear.id("act0_finish"));
        public static final StreamCodec<ByteBuf, Finish> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Finish::session, ByteBufCodecs.VAR_INT, Finish::outcome,
                ByteBufCodecs.VAR_INT, Finish::scene, ByteBufCodecs.VAR_INT, Finish::completionVersion, Finish::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.playToClient(Start.TYPE, Start.CODEC, (payload, ctx) -> clientStartHandler.accept(payload));
        registrar.playToServer(Progress.TYPE, Progress.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) Act0Server.handleProgress(player, payload);
        });
        registrar.playToServer(Finish.TYPE, Finish.CODEC, Act0Network::onFinish);
    }

    private static void onFinish(Finish payload, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) Act0Server.handleFinish(player, payload);
    }
}

package com.tmac2k.allclear.network;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.sky.Canopy;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * CANOPY's own messages, server to client: where the ring holds and how it shows in the sky ({@link Sky}), and
 * what air the player is in ({@link Air}), so sound can thin with it.
 */
public final class CanopyNetwork {
    private CanopyNetwork() {}

    public record Sky(long origin, int mode) implements CustomPacketPayload {
        public static final Type<Sky> TYPE = new Type<>(AllClear.id("canopy_sky"));
        public static final StreamCodec<ByteBuf, Sky> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Sky::origin, ByteBufCodecs.VAR_INT, Sky::mode, Sky::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Air(int air) implements CustomPacketPayload {
        public static final Type<Air> TYPE = new Type<>(AllClear.id("canopy_air"));
        public static final StreamCodec<ByteBuf, Air> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Air::air, Air::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Sky.TYPE, Sky.CODEC, (p, ctx) -> {
            Canopy.clientOrigin = BlockPos.of(p.origin());
            Canopy.clientMode = p.mode() & 15;
            Canopy.clientPylons = p.mode() >> 8 & 255;                                  // which pylons are transmitting, for their beams
        });
        registrar.playToClient(Air.TYPE, Air.CODEC, (p, ctx) -> Canopy.clientAir = p.air());
    }

    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection == null || !player.connection.hasChannel(payload.type())) return;
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void sendSky(ServerPlayer player, BlockPos origin, int mode) {
        send(player, new Sky(origin.asLong(), mode));
    }

    public static void sendAir(ServerPlayer player, int air) {
        send(player, new Air(air));
    }
}

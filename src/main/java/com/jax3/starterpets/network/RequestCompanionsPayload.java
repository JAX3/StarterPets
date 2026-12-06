package com.jax3.starterpets.network;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.companion.Companions;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: the companion key was pressed. The server answers with the player's companions (opening the
 * companion screen), or with the starter screen if they haven't picked a starter yet.
 */
public record RequestCompanionsPayload(boolean open) implements CustomPacketPayload {
    public static final Type<RequestCompanionsPayload> TYPE = new Type<>(StarterPets.id("request_companions"));
    public static final StreamCodec<ByteBuf, RequestCompanionsPayload> STREAM_CODEC = StreamCodec.composite(
            net.minecraft.network.codec.ByteBufCodecs.BOOL, RequestCompanionsPayload::open, RequestCompanionsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RequestCompanionsPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        if (payload.open() && !Companions.records(player).claimed && Companions.records(player).entries().isEmpty()) {
            Net.send(player, new OpenStarterPayload());
            return;
        }
        Net.send(player, CompanionListPayload.of(player, payload.open()));
    }
}

package com.jax3.starterpets.network;

import com.jax3.starterpets.StarterPets;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: open the starter screen (a player who hasn't picked a starter joined, or asked for it). */
public record OpenStarterPayload() implements CustomPacketPayload {
    public static final Type<OpenStarterPayload> TYPE = new Type<>(StarterPets.id("open_starter"));
    public static final StreamCodec<ByteBuf, OpenStarterPayload> STREAM_CODEC = StreamCodec.unit(new OpenStarterPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenStarterPayload payload, IPayloadContext context) {
        com.jax3.starterpets.client.ClientPackets.openStarter();
    }
}

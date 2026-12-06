package com.jax3.starterpets.network;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Every packet the mod sends, registered in one place. A GameTest finds every {@link CustomPacketPayload} in the mod
 * and checks it's in {@link #registered()}, so a packet left out here fails the tests instead of the game.
 */
public final class ModNetwork {
    public static final String PROTOCOL_VERSION = "1";
    private static final Set<CustomPacketPayload.Type<?>> REGISTERED = new LinkedHashSet<>();

    private ModNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        toClient(registrar, SyncSpeciesPayload.TYPE, SyncSpeciesPayload.STREAM_CODEC, SyncSpeciesPayload::handle);
        toClient(registrar, OpenStarterPayload.TYPE, OpenStarterPayload.STREAM_CODEC, OpenStarterPayload::handle);
        toClient(registrar, CompanionListPayload.TYPE, CompanionListPayload.STREAM_CODEC, CompanionListPayload::handle);
        toServer(registrar, ClaimStarterPayload.TYPE, ClaimStarterPayload.STREAM_CODEC, ClaimStarterPayload::handle);
        toServer(registrar, RequestCompanionsPayload.TYPE, RequestCompanionsPayload.STREAM_CODEC, RequestCompanionsPayload::handle);
        toServer(registrar, CompanionActionPayload.TYPE, CompanionActionPayload.STREAM_CODEC, CompanionActionPayload::handle);
    }

    public static Set<CustomPacketPayload.Type<?>> registered() {
        return Collections.unmodifiableSet(REGISTERED);
    }

    private static <T extends CustomPacketPayload> void toClient(PayloadRegistrar registrar, CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec, IPayloadHandler<T> handler) {
        registrar.playToClient(type, codec, handler);
        REGISTERED.add(type);
    }

    private static <T extends CustomPacketPayload> void toServer(PayloadRegistrar registrar, CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec, IPayloadHandler<T> handler) {
        registrar.playToServer(type, codec, handler);
        REGISTERED.add(type);
    }
}

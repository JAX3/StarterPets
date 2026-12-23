package com.jax3.starterpets.network;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.companion.Companions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the player picked their starter, named it and chose its colour ({@code colour}: empty for none). */
public record ClaimStarterPayload(Identifier species, String name, String colour) implements CustomPacketPayload {
    public static final Type<ClaimStarterPayload> TYPE = new Type<>(StarterPets.id("claim_starter"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClaimStarterPayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, ClaimStarterPayload::species,
            ByteBufCodecs.stringUtf8(64), ClaimStarterPayload::name,
            ByteBufCodecs.stringUtf8(128), ClaimStarterPayload::colour,
            ClaimStarterPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ClaimStarterPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        Component refused = Companions.claimStarter(player, payload.species(), payload.name(), payload.colour());
        if (refused != null) player.sendSystemMessage(refused);
        CompanionListPayload.sendTo(player);
    }
}

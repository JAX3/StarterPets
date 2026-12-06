package com.jax3.starterpets.network;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.species.CompanionSpecies;
import com.jax3.starterpets.species.SpeciesRegistry;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: every companion species, on join and after {@code /reload}. */
public record SyncSpeciesPayload(List<CompanionSpecies.Entry> species) implements CustomPacketPayload {
    public static final Type<SyncSpeciesPayload> TYPE = new Type<>(StarterPets.id("sync_species"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncSpeciesPayload> STREAM_CODEC = StreamCodec.composite(
            CompanionSpecies.Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncSpeciesPayload::species,
            SyncSpeciesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncSpeciesPayload payload, IPayloadContext context) {
        var map = new LinkedHashMap<net.minecraft.resources.Identifier, CompanionSpecies>();
        payload.species().forEach(e -> map.put(e.id(), e.species()));
        SpeciesRegistry.setClient(new SpeciesRegistry(map));
    }
}

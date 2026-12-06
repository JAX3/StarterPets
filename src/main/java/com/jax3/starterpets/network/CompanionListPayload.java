package com.jax3.starterpets.network;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.companion.CompanionData;
import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.companion.PlayerCompanions;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the player's companions, for the companion screen. {@code open}: open the screen too. */
public record CompanionListPayload(boolean claimed, boolean open, List<View> companions) implements CustomPacketPayload {
    public static final Type<CompanionListPayload> TYPE = new Type<>(StarterPets.id("companion_list"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CompanionListPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CompanionListPayload::claimed,
            ByteBufCodecs.BOOL, CompanionListPayload::open,
            View.STREAM_CODEC.apply(ByteBufCodecs.list()), CompanionListPayload::companions,
            CompanionListPayload::new);

    /** Where a companion is, as the screen shows it. */
    public enum Status {
        /** Loaded, in the player's dimension. */
        NEARBY,
        /** In the world but not loaded, or in another dimension. */
        AWAY,
        STORED,
        KNOCKED_OUT
    }

    /**
     * One companion. {@code health} is -1 when it isn't loaded. {@code abilityReadyIn} and {@code knockedOutFor} are
     * ticks from now.
     */
    public record View(UUID uuid, CompanionData data, Status status, float health, float maxHealth, int abilityReadyIn,
                       int knockedOutFor, int entityId) {
        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, View::uuid,
                CompanionData.STREAM_CODEC, View::data,
                ByteBufCodecs.VAR_INT.map(i -> Status.values()[i], Status::ordinal), View::status,
                ByteBufCodecs.FLOAT, View::health,
                ByteBufCodecs.FLOAT, View::maxHealth,
                ByteBufCodecs.VAR_INT, View::abilityReadyIn,
                ByteBufCodecs.VAR_INT, View::knockedOutFor,
                ByteBufCodecs.VAR_INT, View::entityId,
                View::new);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static CompanionListPayload of(ServerPlayer player, boolean open) {
        PlayerCompanions records = Companions.records(player);
        List<View> views = new ArrayList<>();
        long time = player.level().getGameTime();
        for (PlayerCompanions.Entry entry : records.entries()) {
            Mob mob = entry.place == PlayerCompanions.Place.OUT ? Companions.find(player.level().getServer(), entry.uuid) : null;
            CompanionData data = mob != null ? Companions.data(mob) : entry.data;
            Status status;
            if (entry.place == PlayerCompanions.Place.STORED) status = Status.STORED;
            else if (mob == null || mob.level() != player.level()) status = Status.AWAY;
            else if (data.isDowned(mob.level().getGameTime())) status = Status.KNOCKED_OUT;
            else status = Status.NEARBY;
            long mobTime = mob != null ? mob.level().getGameTime() : time;
            views.add(new View(entry.uuid, data.copy(), status,
                    mob != null ? mob.getHealth() : -1, mob != null ? mob.getMaxHealth() : -1,
                    (int) Math.max(0, data.timers.abilityReadyAt() - mobTime),
                    (int) Math.max(0, data.timers.downedUntil() - mobTime),
                    mob != null && mob.level() == player.level() ? mob.getId() : -1));
        }
        return new CompanionListPayload(records.claimed, open, views);
    }

    /** Sends the player their companions without opening the screen (it refreshes if it's open). */
    public static void sendTo(ServerPlayer player) {
        Net.send(player, of(player, false));
    }

    public static void handle(CompanionListPayload payload, IPayloadContext context) {
        com.jax3.starterpets.client.ClientPackets.companions(payload);
    }
}

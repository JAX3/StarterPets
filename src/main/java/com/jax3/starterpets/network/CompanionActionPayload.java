package com.jax3.starterpets.network;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.companion.Abilities;
import com.jax3.starterpets.companion.CompanionBehaviour;
import com.jax3.starterpets.companion.CompanionData;
import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.companion.Mode;
import com.jax3.starterpets.companion.PlayerCompanions;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: an order for one of the player's companions, from the companion screen or the ability key. With
 * no companion given (the ability key), it goes to the nearest companion that's out and awake.
 */
public record CompanionActionPayload(Optional<UUID> companion, Action action, String text) implements CustomPacketPayload {
    public static final Type<CompanionActionPayload> TYPE = new Type<>(StarterPets.id("companion_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CompanionActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), CompanionActionPayload::companion,
            ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal), CompanionActionPayload::action,
            ByteBufCodecs.stringUtf8(64), CompanionActionPayload::text,
            CompanionActionPayload::new);

    public enum Action {
        FOLLOW, SIT, STAY, WANDER, GUARD, TOGGLE_PASSIVE, SUMMON, STORE, ABILITY, RENAME;

        public Mode mode() {
            return switch (this) {
                case SIT -> Mode.SIT;
                case STAY -> Mode.STAY;
                case WANDER -> Mode.WANDER;
                case GUARD -> Mode.GUARD;
                default -> Mode.FOLLOW;
            };
        }
    }

    public CompanionActionPayload(UUID companion, Action action) {
        this(Optional.of(companion), action, "");
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CompanionActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        Component message = perform(player, payload);
        if (message != null) player.sendOverlayMessage(message);
        CompanionListPayload.sendTo(player);
    }

    /** Carries out the order. Returns what to tell the player, if anything. Public for GameTests. */
    public static Component perform(ServerPlayer player, CompanionActionPayload payload) {
        PlayerCompanions records = Companions.records(player);
        UUID uuid = payload.companion().orElse(null);
        if (uuid == null) {
            Mob nearest = Companions.nearby(player, 32).stream()
                    .filter(m -> !Companions.data(m).isDowned(m.level().getGameTime()))
                    .filter(m -> Companions.species(Companions.data(m), false).map(s -> s.active().isPresent()).orElse(false))
                    .min(Comparator.comparingDouble(m -> m.distanceToSqr(player))).orElse(null);
            if (nearest == null) return Component.translatable("starterpets.message.no_companion_near");
            uuid = nearest.getUUID();
        }
        PlayerCompanions.Entry entry = records.get(uuid);
        if (entry == null) return null; // not theirs
        Mob mob = entry.place == PlayerCompanions.Place.OUT ? Companions.find(player.level().getServer(), uuid) : null;
        Component name = Companions.displayName(entry.data);
        switch (payload.action()) {
            case SUMMON -> {
                Mob summoned = Companions.summon(player, uuid);
                return summoned == null ? Component.translatable("starterpets.message.cannot_spawn")
                        : Component.translatable("starterpets.message.summoned", name);
            }
            case STORE -> {
                return Companions.store(player, uuid) ? Component.translatable("starterpets.message.stored", name)
                        : Component.translatable("starterpets.message.cannot_store", name);
            }
            case RENAME -> {
                String clean = Companions.cleanName(payload.text(), entry.data.species);
                CompanionData data = (mob != null ? Companions.data(mob) : entry.data).copy();
                data.name = clean;
                if (mob != null) {
                    if (clean.isBlank()) mob.setCustomName(null);
                    else mob.setCustomName(Component.literal(clean));
                    Companions.update(mob, data);
                } else {
                    entry.data = data;
                    Companions.saveRecords(player, records);
                }
                return null;
            }
            default -> { }
        }
        if (mob == null) return Component.translatable("starterpets.message.not_here", name);
        if (mob.level() != player.level()) return Component.translatable("starterpets.message.too_far", name);
        switch (payload.action()) {
            case ABILITY -> {
                return Abilities.use(mob, player);
            }
            case TOGGLE_PASSIVE -> {
                CompanionData data = Companions.data(mob).copy();
                data.passive = !data.passive;
                Companions.update(mob, data);
                return Component.translatable(data.passive ? "starterpets.message.passive_on" : "starterpets.message.passive_off", name);
            }
            default -> {
                if (Companions.data(mob).isDowned(mob.level().getGameTime())) {
                    return Component.translatable("starterpets.message.knocked_out", name);
                }
                Mode mode = payload.action().mode();
                CompanionBehaviour.command(mob, mode);
                return Component.translatable("starterpets.message.mode", name, Component.translatable(mode.translationKey()));
            }
        }
    }
}

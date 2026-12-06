package com.jax3.starterpets.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/** Sends packets to players, skipping players that aren't really connected (GameTest mock players). */
public final class Net {
    private Net() {}

    public static void send(Player player, CustomPacketPayload payload) {
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null
                && serverPlayer.level().getServer().getPlayerList().getPlayer(serverPlayer.getUUID()) == serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, payload);
        }
    }
}

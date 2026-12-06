package com.jax3.starterpets.client;

import com.jax3.starterpets.client.screen.CompanionScreen;
import com.jax3.starterpets.client.screen.StarterScreen;
import com.jax3.starterpets.compat.McClient;
import com.jax3.starterpets.network.CompanionListPayload;
import net.minecraft.client.Minecraft;

/** What the client does with the mod's packets. Only called from packet handlers on the client. */
public final class ClientPackets {
    /** The last companion list the server sent, for the companion screen. */
    private static CompanionListPayload latest = new CompanionListPayload(false, false, java.util.List.of());

    private ClientPackets() {}

    public static CompanionListPayload latest() {
        return latest;
    }

    public static void openStarter() {
        Minecraft mc = Minecraft.getInstance();
        if (!(McClient.screen(mc) instanceof StarterScreen)) McClient.setScreen(mc, new StarterScreen());
    }

    public static void companions(CompanionListPayload payload) {
        latest = payload;
        Minecraft mc = Minecraft.getInstance();
        if (McClient.screen(mc) instanceof CompanionScreen screen) {
            screen.refresh(payload);
        } else if (payload.open()) {
            McClient.setScreen(mc, new CompanionScreen(payload));
        } else if (McClient.screen(mc) instanceof StarterScreen && payload.claimed()) {
            McClient.setScreen(mc, null); // claimed: close the starter screen
        }
    }
}

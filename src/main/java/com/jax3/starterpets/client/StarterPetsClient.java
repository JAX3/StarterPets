package com.jax3.starterpets.client;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.compat.McClient;
import com.jax3.starterpets.network.CompanionActionPayload;
import com.jax3.starterpets.network.RequestCompanionsPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Optional;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

/** Client-only entry point: key bindings, the config screen and companion tints. Never loaded on a dedicated server. */
@Mod(value = StarterPets.MOD_ID, dist = Dist.CLIENT)
public final class StarterPetsClient {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(StarterPets.id("companions"));
    /** Opens the companion screen (or the starter screen, before a starter is picked). */
    public static final KeyMapping OPEN = inGame(new KeyMapping("key.starterpets.companions", InputConstants.KEY_K, CATEGORY));
    /** Uses the nearest companion's active ability. */
    public static final KeyMapping ABILITY = inGame(new KeyMapping("key.starterpets.ability", InputConstants.KEY_V, CATEGORY));

    private static KeyMapping inGame(KeyMapping key) {
        key.setKeyConflictContext(KeyConflictContext.IN_GAME);
        return key;
    }

    public StarterPetsClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.registerCategory(CATEGORY);
            event.register(OPEN);
            event.register(ABILITY);
        });
        modBus.addListener(CompanionTint::register);
        NeoForge.EVENT_BUS.addListener(StarterPetsClient::onTick);
        if (!net.neoforged.fml.loading.FMLEnvironment.isProduction() && Boolean.getBoolean("starterpets.screenCheck")) {
            StarterPets.devOnly("gametest.ScreenCheck", "register", null, null);
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || McClient.screen(mc) != null) return;
        while (OPEN.consumeClick()) {
            ClientPacketDistributor.sendToServer(new RequestCompanionsPayload(true));
        }
        while (ABILITY.consumeClick()) {
            ClientPacketDistributor.sendToServer(new CompanionActionPayload(Optional.empty(), CompanionActionPayload.Action.ABILITY, ""));
        }
    }
}

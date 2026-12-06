package com.jax3.starterpets;

import com.jax3.starterpets.command.StarterPetsCommand;
import com.jax3.starterpets.companion.CompanionEvents;
import com.jax3.starterpets.compat.Mc;
import com.jax3.starterpets.config.ModConfigs;
import com.jax3.starterpets.network.ModNetwork;
import com.jax3.starterpets.registry.ModAttachments;
import com.jax3.starterpets.species.SpeciesManager;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** Entry point for Starter Pets: registries, configs and event listeners are hooked up here. */
@Mod(StarterPets.MOD_ID)
public final class StarterPets {
    public static final String MOD_ID = "starterpets";
    public static final Logger LOGGER = LogUtils.getLogger();

    public StarterPets(IEventBus modBus, ModContainer container) {
        ModAttachments.REGISTER.register(modBus);
        container.registerConfig(Mc.SYNCED_CONFIG, ModConfigs.SERVER_SPEC, MOD_ID + "-synced.toml");
        modBus.addListener(ModNetwork::register);

        NeoForge.EVENT_BUS.register(SpeciesManager.Events.class);
        NeoForge.EVENT_BUS.register(CompanionEvents.class);
        NeoForge.EVENT_BUS.register(StarterPetsCommand.class);

        // GameTests are a dev tool: released jars leave them out (see build.gradle).
        if (!net.neoforged.fml.loading.FMLEnvironment.isProduction()) {
            devOnly("gametest.DevGameTests", "register", IEventBus.class, modBus);
        }
    }

    /** Calls a dev-only class by name, so production code never refers to the classes the released jar leaves out. */
    public static void devOnly(String className, String method, Class<?> argType, Object arg) {
        try {
            Class<?> type = Class.forName("com.jax3.starterpets." + className);
            if (argType == null) type.getMethod(method).invoke(null);
            else type.getMethod(method, argType).invoke(null, arg);
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("Dev-only {} is not available", className, e);
        }
    }

    /** An identifier in this mod's namespace: {@code starterpets:<path>}. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}

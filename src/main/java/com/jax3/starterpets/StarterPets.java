package com.jax3.starterpets;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Entry point for Starter Pets: registries, configs and event listeners are hooked up here. */
@Mod(StarterPets.MOD_ID)
public final class StarterPets {
    public static final String MOD_ID = "starterpets";
    public static final Logger LOGGER = LogUtils.getLogger();

    public StarterPets(IEventBus modBus, ModContainer container) {
        LOGGER.info("Starter Pets loading");
    }

    /** An identifier in this mod's namespace: {@code starterpets:<path>}. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}

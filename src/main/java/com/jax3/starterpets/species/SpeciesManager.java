package com.jax3.starterpets.species;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.network.SyncSpeciesPayload;
import com.mojang.serialization.DataResult;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.StrictJsonParser;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Loads the companion species from {@code data/<namespace>/starterpets/species/*.json}, again on {@code /reload}, and
 * sends them to every client. A file may use NeoForge load conditions, and a broken file is skipped with an error in
 * the log instead of stopping the others.
 */
public final class SpeciesManager extends SimplePreparableReloadListener<Map<Identifier, JsonElement>> {
    public static final Identifier ID = StarterPets.id("species");
    public static final FileToIdConverter LISTER = FileToIdConverter.json("starterpets/species");

    @Override
    protected Map<Identifier, JsonElement> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<Identifier, JsonElement> raw = new HashMap<>();
        for (Map.Entry<Identifier, Resource> entry : LISTER.listMatchingResources(manager).entrySet()) {
            Identifier id = LISTER.fileToId(entry.getKey());
            try (Reader reader = entry.getValue().openAsReader()) {
                raw.put(id, StrictJsonParser.parse(reader));
            } catch (IOException | JsonParseException | IllegalArgumentException e) {
                StarterPets.LOGGER.error("Companion species '{}' is not valid JSON: {}", id, e.getMessage());
            }
        }
        return raw;
    }

    @Override
    protected void apply(Map<Identifier, JsonElement> raw, ResourceManager manager, ProfilerFiller profiler) {
        var ops = makeConditionalOps();
        var codec = ConditionalOps.createConditionalCodec(CompanionSpecies.CODEC);
        Map<Identifier, CompanionSpecies> loaded = new HashMap<>();
        for (var entry : raw.entrySet()) {
            DataResult<Optional<CompanionSpecies>> result = codec.parse(ops, entry.getValue());
            if (result.error().isPresent()) {
                StarterPets.LOGGER.error("Skipping companion species '{}': {}", entry.getKey(), result.error().get().message());
                continue;
            }
            result.getOrThrow().ifPresent(species -> loaded.put(entry.getKey(), species));
        }
        SpeciesRegistry.setServer(new SpeciesRegistry(loaded));
        StarterPets.LOGGER.info("Loaded {} companion species", loaded.size());
    }

    /** Game-bus listeners: register the loader and keep clients in step. */
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void addReloadListener(AddServerReloadListenersEvent event) {
            event.addListener(ID, new SpeciesManager());
        }

        /** When a player joins and after {@code /reload}. */
        @SubscribeEvent
        public static void onDatapackSync(OnDatapackSyncEvent event) {
            var payload = new SyncSpeciesPayload(SpeciesRegistry.server().entries());
            // Sent directly: a joining player isn't in the player list yet, which Net.send checks for.
            event.getRelevantPlayers().forEach(player -> net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload));
        }

        @SubscribeEvent
        public static void onServerStopped(ServerStoppedEvent event) {
            SpeciesRegistry.setServer(new SpeciesRegistry(Map.of()));
        }
    }
}

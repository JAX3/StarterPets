package com.jax3.starterpets.species;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

/** The loaded species: one set on the server (from data packs) and one on the client (synced from the server). */
public final class SpeciesRegistry {
    private static volatile SpeciesRegistry server = new SpeciesRegistry(Map.of());
    private static volatile SpeciesRegistry client = new SpeciesRegistry(Map.of());

    private final Map<Identifier, CompanionSpecies> byId;

    public SpeciesRegistry(Map<Identifier, CompanionSpecies> byId) {
        Map<Identifier, CompanionSpecies> sorted = new LinkedHashMap<>();
        byId.entrySet().stream()
                .sorted(Comparator.<Map.Entry<Identifier, CompanionSpecies>>comparingInt(e -> e.getValue().order()).thenComparing(e -> e.getKey().toString()))
                .forEach(e -> sorted.put(e.getKey(), e.getValue()));
        this.byId = Map.copyOf(sorted);
        this.ordered = List.copyOf(sorted.keySet());
    }

    private final List<Identifier> ordered;

    public static SpeciesRegistry server() {
        return server;
    }

    public static void setServer(SpeciesRegistry registry) {
        server = registry;
    }

    public static SpeciesRegistry client() {
        return client;
    }

    public static void setClient(SpeciesRegistry registry) {
        client = registry;
    }

    /** The registry for one side: the client's when {@code clientSide}, else the server's. */
    public static SpeciesRegistry get(boolean clientSide) {
        return clientSide ? client : server;
    }

    public Optional<CompanionSpecies> get(Identifier id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** Every species id, in screen order. */
    public List<Identifier> ids() {
        return ordered;
    }

    public List<Identifier> starters() {
        return ordered.stream().filter(id -> byId.get(id).starter()).toList();
    }

    public Collection<CompanionSpecies> all() {
        return byId.values();
    }

    public List<CompanionSpecies.Entry> entries() {
        return ordered.stream().map(id -> new CompanionSpecies.Entry(id, byId.get(id))).toList();
    }

    /** The first species for a mob type, if there is one. */
    public Optional<Identifier> forEntity(EntityType<?> type) {
        return ordered.stream().filter(id -> byId.get(id).entity() == type).findFirst();
    }
}

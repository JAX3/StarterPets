package com.jax3.starterpets.species;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Gives a companion the coat its owner picked ({@link CompanionSpecies.Colours}): sets the mob's variant component, as
 * a spawn egg with that component would. Works on both sides (the starter screen's preview uses it too). A tint
 * changes nothing on the mob: it's kept in the companion's data, and the client draws it from there.
 */
public final class SpeciesColours {
    private SpeciesColours() {}

    /** Whether {@code colour} is one of the species' colours. */
    public static boolean offers(CompanionSpecies species, String colour) {
        return !colour.isEmpty() && species.colourValues().contains(colour);
    }

    /** Gives {@code entity} the colour; false (and nothing changes) if the species doesn't offer it or it can't be read. */
    public static boolean apply(Entity entity, CompanionSpecies species, String colour) {
        if (!offers(species, colour)) return false;
        if (species.colours().orElseThrow().component().isEmpty()) return true; // a tint: nothing to set
        Identifier componentId = species.colours().orElseThrow().component().get();
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(componentId);
        Object value = parse(type, colour, entity.level().registryAccess());
        if (type == null || value == null) return false;
        set(entity, type, value);
        return true;
    }

    /** The component value {@code colour} stands for, or null if it isn't one. */
    public static @Nullable Object parse(@Nullable DataComponentType<?> type, String colour, HolderLookup.Provider registries) {
        if (type == null || type.codec() == null) return null;
        return type.codec().parse(RegistryOps.create(JsonOps.INSTANCE, registries), new JsonPrimitive(colour)).result().orElse(null);
    }

    /** Whether every colour of the species stands for a value of its component (for the GameTests). */
    public static boolean allValid(CompanionSpecies species, HolderLookup.Provider registries) {
        if (species.colours().isEmpty()) return true;
        if (species.colours().get().component().isEmpty()) return species.colours().get().tints().size() == species.colourValues().size();
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(species.colours().get().component().get());
        for (String colour : species.colourValues()) {
            if (parse(type, colour, registries) == null) return false;
        }
        return !species.colourValues().isEmpty();
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(Entity entity, DataComponentType<T> type, Object value) {
        entity.setComponent(type, (T) value);
    }
}

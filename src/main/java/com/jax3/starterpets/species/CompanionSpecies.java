package com.jax3.starterpets.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A kind of companion, read from {@code data/<namespace>/starterpets/species/<name>.json}. The companion is the
 * vanilla mob named by {@code entity}; this adds what it's good at, how it grows and what it can do.
 *
 * @param entity          the vanilla mob
 * @param starter         whether it's offered on the starter screen
 * @param order           where it sits on the starter screen (lowest first)
 * @param speciality      what it's best at: a translation key suffix ({@code starterpets.speciality.<speciality>})
 * @param ratings         1 to 5 for combat, defence, mobility, support and utility, for the starter screen
 * @param foods           what it eats: feeding heals it and builds friendship
 * @param favouriteFoods  the foods it likes best (each companion picks one of these as its favourite)
 * @param perLevel        attribute bonus per level above 1 (max_health, attack_damage, armor, movement_speed)
 * @param passives        abilities that are always on
 * @param active          the ability its owner triggers with the ability key
 * @param cooldown        seconds between uses of the active ability, before level and friendship shorten it
 * @param evolutions      evolution paths, each a list of stages (shown now; evolving comes in a later version)
 * @param colours         the coats a player can pick for it on the starter screen, if its mob has any
 */
public record CompanionSpecies(EntityType<?> entity, boolean starter, int order, String speciality, Ratings ratings,
                               List<Item> foods, List<Item> favouriteFoods, Map<String, Double> perLevel,
                               List<Ability> passives, Optional<Ability> active, int cooldown,
                               List<List<String>> evolutions, Optional<Colours> colours) {
    public static final Codec<CompanionSpecies> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("entity").forGetter(CompanionSpecies::entity),
            Codec.BOOL.optionalFieldOf("starter", false).forGetter(CompanionSpecies::starter),
            Codec.INT.optionalFieldOf("order", 100).forGetter(CompanionSpecies::order),
            Codec.STRING.fieldOf("speciality").forGetter(CompanionSpecies::speciality),
            Ratings.CODEC.optionalFieldOf("ratings", Ratings.DEFAULT).forGetter(CompanionSpecies::ratings),
            BuiltInRegistries.ITEM.byNameCodec().listOf().optionalFieldOf("foods", List.of()).forGetter(CompanionSpecies::foods),
            BuiltInRegistries.ITEM.byNameCodec().listOf().optionalFieldOf("favourite_foods", List.of()).forGetter(CompanionSpecies::favouriteFoods),
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("per_level", Map.of()).forGetter(CompanionSpecies::perLevel),
            Ability.CODEC.listOf().optionalFieldOf("passives", List.of()).forGetter(CompanionSpecies::passives),
            Ability.CODEC.optionalFieldOf("active").forGetter(CompanionSpecies::active),
            Codec.intRange(1, 3600).optionalFieldOf("cooldown", 60).forGetter(CompanionSpecies::cooldown),
            Codec.STRING.listOf().listOf().optionalFieldOf("evolutions", List.of()).forGetter(CompanionSpecies::evolutions),
            Colours.CODEC.optionalFieldOf("colours").forGetter(CompanionSpecies::colours)
    ).apply(i, CompanionSpecies::new));

    /** A species with its id, for sending to clients. */
    public record Entry(Identifier id, CompanionSpecies species) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Entry::id,
                ByteBufCodecs.fromCodecWithRegistries(CODEC), Entry::species,
                Entry::new);
    }

    /** Translation key of a species' name: {@code starterpets.species.<path>}. */
    public static String nameKey(Identifier id) {
        return "starterpets.species." + id.getPath();
    }

    /** Translation key of an evolution stage's name. */
    public static String evolutionKey(String stage) {
        return "starterpets.evolution." + stage;
    }

    /** The colours a player can pick, the first one shown first; empty when its mob comes in one colour. */
    public List<String> colourValues() {
        return colours.map(Colours::values).orElse(List.of());
    }

    /** Translation key of a colour's name: {@code starterpets.colour.<species>.<colour>} (the colour without its namespace). */
    public static String colourKey(Identifier species, String colour) {
        int colon = colour.indexOf(':');
        return "starterpets.colour." + species.getPath() + "." + (colon >= 0 ? colour.substring(colon + 1) : colour);
    }

    /** The tint the colour gives its model ({@code 0xFFRRGGBB}), or -1 (none) for a coat or a colour it doesn't offer. */
    public int tint(String colour) {
        if (colours.isEmpty() || colours.get().tints().isEmpty()) return -1;
        int index = colours.get().values().indexOf(colour);
        return index < 0 ? -1 : colours.get().tints().get(index);
    }

    /**
     * The colours a player can pick, one of two kinds. Coats: a data component of the mob
     * ({@code minecraft:wolf/variant}, {@code minecraft:fox/variant}...) and the values it can take, written as that
     * component writes them ({@code minecraft:black} for a wolf, {@code snow} for a fox). Tints, for a mob that comes in
     * one coat: names for {@code values} and a {@code "#RRGGBB"} for each in {@code tints}: the mob is drawn from a
     * greyscale copy of its texture in that colour ({@code "#FFFFFF"} leaves it as it is). {@code lighten} (0 to 1,
     * default 0) brightens that copy first, for a dark mob whose pale tints would otherwise look grey (the Turtle). Applied with {@link SpeciesColours}.
     */
    public record Colours(Optional<Identifier> component, List<String> values, List<Integer> tints, float lighten) {
        private static final Codec<Integer> HEX = Codec.STRING.comapFlatMap(s -> {
            if (!s.matches("#[0-9A-Fa-f]{6}")) return DataResult.error(() -> "Not a #RRGGBB colour: " + s);
            return DataResult.success(0xFF000000 | Integer.parseInt(s.substring(1), 16));
        }, c -> String.format(java.util.Locale.ROOT, "#%06X", c & 0xFFFFFF));
        public static final Codec<Colours> CODEC = RecordCodecBuilder.<Colours>create(i -> i.group(
                Identifier.CODEC.optionalFieldOf("component").forGetter(Colours::component),
                Codec.STRING.listOf().fieldOf("values").forGetter(Colours::values),
                HEX.listOf().optionalFieldOf("tints", List.of()).forGetter(Colours::tints),
                Codec.floatRange(0, 1).optionalFieldOf("lighten", 0f).forGetter(Colours::lighten)
        ).apply(i, Colours::new)).validate(c -> {
            if (c.values().isEmpty()) return DataResult.error(() -> "No colours in values");
            if (c.component().isPresent() == !c.tints().isEmpty()) return DataResult.error(() -> "Give either a component or tints");
            if (!c.tints().isEmpty() && c.tints().size() != c.values().size()) {
                return DataResult.error(() -> c.values().size() + " colours but " + c.tints().size() + " tints");
            }
            return DataResult.success(c);
        });
    }

    public boolean eats(ItemStack stack) {
        return foods.contains(stack.getItem()) || favouriteFoods.contains(stack.getItem());
    }

    /** The bonus for {@code attribute} (max_health, attack_damage, armor, movement_speed) per level above 1. */
    public double perLevel(String attribute) {
        return perLevel.getOrDefault(attribute, 0.0);
    }

    /** Star ratings shown on the starter screen, 1 to 5 each. */
    public record Ratings(int combat, int defence, int mobility, int support, int utility) {
        public static final Ratings DEFAULT = new Ratings(3, 3, 3, 3, 3);
        private static final Codec<Integer> STARS = Codec.intRange(1, 5);
        public static final Codec<Ratings> CODEC = RecordCodecBuilder.create(i -> i.group(
                STARS.optionalFieldOf("combat", 3).forGetter(Ratings::combat),
                STARS.optionalFieldOf("defence", 3).forGetter(Ratings::defence),
                STARS.optionalFieldOf("mobility", 3).forGetter(Ratings::mobility),
                STARS.optionalFieldOf("support", 3).forGetter(Ratings::support),
                STARS.optionalFieldOf("utility", 3).forGetter(Ratings::utility)
        ).apply(i, Ratings::new));
    }
}

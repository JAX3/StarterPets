package com.jax3.starterpets.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;

/**
 * One companion ability, as written in a species file. Every ability has a {@link Type}; the other fields are the
 * settings that type reads (the rest are ignored). Ranges and durations grow with the companion's ability strength.
 *
 * @param type      what the ability does
 * @param name      translation key of its name; its description is the same key + {@code .desc}
 * @param effects   effects given (aura, boost)
 * @param duration  how long a boost or a detection lasts, in ticks
 * @param range     blocks around the companion it reaches
 * @param target    what detect looks for, or what grow grows
 * @param condition when an aura applies
 * @param allies    whether a boost also reaches the owner's other companions and tamed animals nearby
 * @param interval  ticks between a passive collect's pickups (1 to 200; default 20, once a second)
 * @param stacks    stacks a passive collect picks up each time (default 4)
 * @param seek      for a passive collect: blocks around its owner (or its post, wandering) it goes after loose items
 *                  in; 0 (the default) stays put and only picks up what's in {@code range}
 */
public record Ability(Type type, String name, List<EffectEntry> effects, int duration, double range, Target target,
                      Condition condition, boolean allies, int interval, int stacks, double seek) {
    public static final Codec<Ability> CODEC = RecordCodecBuilder.create(i -> i.group(
            Type.CODEC.fieldOf("type").forGetter(Ability::type),
            Codec.STRING.fieldOf("name").forGetter(Ability::name),
            EffectEntry.CODEC.listOf().optionalFieldOf("effects", List.of()).forGetter(Ability::effects),
            Codec.intRange(1, 72000).optionalFieldOf("duration", 200).forGetter(Ability::duration),
            Codec.doubleRange(0, 64).optionalFieldOf("range", 8.0).forGetter(Ability::range),
            Target.CODEC.optionalFieldOf("target", Target.HOSTILE).forGetter(Ability::target),
            Condition.CODEC.optionalFieldOf("condition", Condition.ALWAYS).forGetter(Ability::condition),
            Codec.BOOL.optionalFieldOf("allies", false).forGetter(Ability::allies),
            Codec.intRange(1, 200).optionalFieldOf("interval", 20).forGetter(Ability::interval),
            Codec.intRange(1, 64).optionalFieldOf("stacks", 4).forGetter(Ability::stacks),
            Codec.doubleRange(0, 48).optionalFieldOf("seek", 0.0).forGetter(Ability::seek)
    ).apply(i, Ability::new));

    /** An effect and its level (0 is level I). */
    public record EffectEntry(Holder<MobEffect> effect, int amplifier) {
        public static final Codec<EffectEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(EffectEntry::effect),
                Codec.intRange(0, 4).optionalFieldOf("amplifier", 0).forGetter(EffectEntry::amplifier)
        ).apply(i, EffectEntry::new));
    }

    public enum Type implements StringRepresentable {
        /** Passive: keeps the effects on the owner while they're in range (and the condition holds). */
        AURA,
        /** Active: gives the effects for {@code duration}, to the owner (and allies, if set) in range. */
        BOOST,
        /** Passive: picks up dropped items in range and hands them to the owner. Active: one big sweep. */
        COLLECT,
        /** Finds the target in range: glowing mobs, marked containers, or a warning naming the direction. */
        DETECT,
        /** Grows crops in range, as bone meal does: now and then (passive) or a burst (active). */
        GROW,
        /** Passive: attacks whatever attacks its owner, or whatever its owner attacks. */
        PROTECT;

        public static final Codec<Type> CODEC = StringRepresentable.fromEnum(Type::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public enum Target implements StringRepresentable {
        HOSTILE, SLIMES, CONTAINERS, CROPS;

        public static final Codec<Target> CODEC = StringRepresentable.fromEnum(Target::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public enum Condition implements StringRepresentable {
        ALWAYS, IN_WATER, SNEAKING;

        public static final Codec<Condition> CODEC = StringRepresentable.fromEnum(Condition::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}

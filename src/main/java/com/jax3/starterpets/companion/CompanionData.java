package com.jax3.starterpets.companion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

/**
 * Everything that makes a mob someone's companion, attached to the mob. A mob without an owner here is an ordinary
 * mob. Change it only through {@link Companions#update}, which saves it, syncs it and keeps the owner's records
 * current.
 */
public final class CompanionData {
    /** The most biomes remembered for the "new biome" experience. */
    public static final int MAX_BIOMES = 256;

    public static final Codec<CompanionData> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(d -> Optional.ofNullable(d.owner)),
            Identifier.CODEC.fieldOf("species").forGetter(d -> d.species),
            Codec.STRING.optionalFieldOf("name", "").forGetter(d -> d.name),
            Codec.INT.optionalFieldOf("level", 1).forGetter(d -> d.level),
            Codec.INT.optionalFieldOf("xp", 0).forGetter(d -> d.xp),
            Codec.INT.optionalFieldOf("friendship", 20).forGetter(d -> d.friendship),
            Personality.CODEC.optionalFieldOf("personality", Personality.LOYAL).forGetter(d -> d.personality),
            Mode.CODEC.optionalFieldOf("mode", Mode.FOLLOW).forGetter(d -> d.mode),
            Codec.BOOL.optionalFieldOf("passive", false).forGetter(d -> d.passive),
            BlockPos.CODEC.optionalFieldOf("post").forGetter(d -> Optional.ofNullable(d.post)),
            BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("favourite").forGetter(d -> Optional.ofNullable(d.favourite)),
            Codec.INT.optionalFieldOf("generation", 0).forGetter(d -> d.generation),
            Timers.CODEC.optionalFieldOf("timers", Timers.NONE).forGetter(d -> d.timers),
            Identifier.CODEC.listOf().optionalFieldOf("biomes", List.of()).forGetter(d -> d.biomes),
            Codec.STRING.optionalFieldOf("colour", "").forGetter(d -> d.colour)
    ).apply(i, CompanionData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CompanionData> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public @Nullable UUID owner;
    public Identifier species;
    public String name;
    public int level;
    public int xp;
    public int friendship;
    public Personality personality;
    public Mode mode;
    /** Never starts a fight (it still defends itself as its mob does). */
    public boolean passive;
    /** Where it was told to sit, stay, wander or guard. */
    public @Nullable BlockPos post;
    public @Nullable Item favourite;
    /** Goes up each time it's summoned from its owner's records, so an older copy of it that loads later is removed. */
    public int generation;
    public Timers timers;
    public List<Identifier> biomes;
    /** The coat its owner picked (one of its species' colours), or empty for the one its mob was born with. */
    public String colour;

    private CompanionData(Optional<UUID> owner, Identifier species, String name, int level, int xp, int friendship,
                          Personality personality, Mode mode, boolean passive, Optional<BlockPos> post, Optional<Item> favourite,
                          int generation, Timers timers, List<Identifier> biomes, String colour) {
        this.owner = owner.orElse(null);
        this.species = species;
        this.name = name;
        this.level = level;
        this.xp = xp;
        this.friendship = friendship;
        this.personality = personality;
        this.mode = mode;
        this.passive = passive;
        this.post = post.orElse(null);
        this.favourite = favourite.orElse(null);
        this.generation = generation;
        this.timers = timers;
        this.biomes = new ArrayList<>(biomes);
        this.colour = colour;
    }

    /** What an ordinary mob carries: no owner, so not a companion. */
    public static CompanionData none() {
        return new CompanionData(Optional.empty(), Identifier.withDefaultNamespace("none"), "", 1, 0, 0, Personality.LOYAL,
                Mode.FOLLOW, false, Optional.empty(), Optional.empty(), 0, Timers.NONE, List.of(), "");
    }

    public static CompanionData create(UUID owner, Identifier species, String name, Personality personality, @Nullable Item favourite, int friendship) {
        return new CompanionData(Optional.of(owner), species, name, 1, 0, friendship, personality, Mode.FOLLOW, false,
                Optional.empty(), Optional.ofNullable(favourite), 0, Timers.NONE, List.of(), "");
    }

    public boolean isCompanion() {
        return owner != null;
    }

    public boolean isDowned(long gameTime) {
        return timers.downedUntil > gameTime;
    }

    public CompanionData copy() {
        return new CompanionData(Optional.ofNullable(owner), species, name, level, xp, friendship, personality, mode, passive,
                Optional.ofNullable(post), Optional.ofNullable(favourite), generation, timers, biomes, colour);
    }

    /**
     * Game times when things happen. {@code downedUntil}: knocked out until then (0: not knocked out). The others: when
     * the ability, petting and feeding next count.
     */
    public record Timers(long downedUntil, long abilityReadyAt, long petReadyAt, long feedReadyAt) {
        public static final Timers NONE = new Timers(0, 0, 0, 0);
        public static final Codec<Timers> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.optionalFieldOf("downed_until", 0L).forGetter(Timers::downedUntil),
                Codec.LONG.optionalFieldOf("ability_ready_at", 0L).forGetter(Timers::abilityReadyAt),
                Codec.LONG.optionalFieldOf("pet_ready_at", 0L).forGetter(Timers::petReadyAt),
                Codec.LONG.optionalFieldOf("feed_ready_at", 0L).forGetter(Timers::feedReadyAt)
        ).apply(i, Timers::new));

        public Timers withDownedUntil(long t) {
            return new Timers(t, abilityReadyAt, petReadyAt, feedReadyAt);
        }

        public Timers withAbilityReadyAt(long t) {
            return new Timers(downedUntil, t, petReadyAt, feedReadyAt);
        }

        public Timers withPetReadyAt(long t) {
            return new Timers(downedUntil, abilityReadyAt, t, feedReadyAt);
        }

        public Timers withFeedReadyAt(long t) {
            return new Timers(downedUntil, abilityReadyAt, petReadyAt, t);
        }
    }
}

package com.jax3.starterpets.companion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;

/**
 * A player's companions, attached to the player and kept through death. Each entry holds the companion's data (the
 * truth for its level, friendship and so on) and, while it isn't in the world, a saved copy of the mob to bring back.
 */
public final class PlayerCompanions {
    public static final Codec<PlayerCompanions> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("claimed", false).forGetter(p -> p.claimed),
            Entry.CODEC.listOf().optionalFieldOf("companions", List.of()).forGetter(p -> p.entries)
    ).apply(i, PlayerCompanions::new));

    /** Whether the player has picked their starter (they can only ever pick one). */
    public boolean claimed;
    private final List<Entry> entries;

    private PlayerCompanions(boolean claimed, List<Entry> entries) {
        this.claimed = claimed;
        this.entries = new ArrayList<>(entries);
    }

    public static PlayerCompanions empty() {
        return new PlayerCompanions(false, List.of());
    }

    public boolean isEmpty() {
        return !claimed && entries.isEmpty();
    }

    public List<Entry> entries() {
        return entries;
    }

    public @Nullable Entry get(UUID uuid) {
        for (Entry e : entries) if (e.uuid.equals(uuid)) return e;
        return null;
    }

    public void add(Entry entry) {
        entries.add(entry);
    }

    public boolean remove(UUID uuid) {
        return entries.removeIf(e -> e.uuid.equals(uuid));
    }

    /** Where a companion is. */
    public enum Place {
        /** In the world (loaded or not). */
        OUT,
        /** Put away by its owner: only its saved copy exists, until it's summoned. */
        STORED,
        /** Away with its owner while they're offline or between dimensions: comes back when they log in. */
        WITH_OWNER
    }

    public static final class Entry {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("uuid").forGetter(e -> e.uuid),
                CompanionData.CODEC.fieldOf("data").forGetter(e -> e.data),
                CompoundTag.CODEC.optionalFieldOf("snapshot").forGetter(e -> Optional.ofNullable(e.snapshot)),
                Codec.STRING.xmap(s -> Place.valueOf(s.toUpperCase(java.util.Locale.ROOT)), p -> p.name().toLowerCase(java.util.Locale.ROOT))
                        .optionalFieldOf("place", Place.OUT).forGetter(e -> e.place)
        ).apply(i, Entry::new));

        public final UUID uuid;
        public CompanionData data;
        /** The mob as last saved, to bring it back from (null until it's first saved). */
        public @Nullable CompoundTag snapshot;
        public Place place;

        public Entry(UUID uuid, CompanionData data, Optional<CompoundTag> snapshot, Place place) {
            this.uuid = uuid;
            this.data = data;
            this.snapshot = snapshot.orElse(null);
            this.place = place;
        }
    }
}

package com.jax3.starterpets.companion;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.config.ModConfigs;
import com.jax3.starterpets.registry.ModAttachments;
import com.jax3.starterpets.species.CompanionSpecies;
import com.jax3.starterpets.species.SpeciesColours;
import com.jax3.starterpets.species.SpeciesRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Making, finding, moving and changing companions. Server side only. The owner's records
 * ({@link PlayerCompanions}) are the truth for a companion's data; the mob carries a copy, updated together through
 * {@link #update}.
 */
public final class Companions {
    /** Most names are at most this long. */
    public static final int MAX_NAME = 24;

    private Companions() {}

    public static CompanionData data(Entity entity) {
        return entity.getData(ModAttachments.COMPANION);
    }

    public static boolean isCompanion(Entity entity) {
        return entity instanceof Mob && entity.hasData(ModAttachments.COMPANION) && data(entity).isCompanion();
    }

    public static PlayerCompanions records(Player player) {
        return player.getData(ModAttachments.PLAYER_COMPANIONS);
    }

    /** Saves the player's records (attachments are saved when set; the object is changed in place, so set it again). */
    public static void saveRecords(Player player, PlayerCompanions records) {
        player.setData(ModAttachments.PLAYER_COMPANIONS, records);
    }

    public static Optional<CompanionSpecies> species(CompanionData data, boolean clientSide) {
        return SpeciesRegistry.get(clientSide).get(data.species);
    }

    /** Players that own companions without being in the player list: GameTest mock players. */
    private static final java.util.Map<UUID, ServerPlayer> UNLISTED_OWNERS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The companion's owner, if they're online. */
    public static @Nullable ServerPlayer owner(MinecraftServer server, CompanionData data) {
        if (data.owner == null) return null;
        ServerPlayer player = server.getPlayerList().getPlayer(data.owner);
        return player != null ? player : UNLISTED_OWNERS.get(data.owner);
    }

    /** Lets a player that isn't in the player list (a GameTest mock player) own companions, until removed. */
    public static void addUnlistedOwner(ServerPlayer player) {
        UNLISTED_OWNERS.put(player.getUUID(), player);
    }

    public static void removeUnlistedOwner(ServerPlayer player) {
        UNLISTED_OWNERS.remove(player.getUUID());
    }

    /** Stores {@code data} on the mob (syncing it to clients) and in the owner's records if they're online. */
    public static void update(Mob mob, CompanionData data) {
        mob.setData(ModAttachments.COMPANION, data);
        if (mob.level() instanceof ServerLevel level) {
            ServerPlayer owner = owner(level.getServer(), data);
            if (owner != null) {
                PlayerCompanions records = records(owner);
                PlayerCompanions.Entry entry = records.get(mob.getUUID());
                if (entry != null) {
                    entry.data = data.copy();
                    saveRecords(owner, records);
                }
            }
        }
    }

    /** Finds a companion that's loaded in any dimension. */
    public static @Nullable Mob find(MinecraftServer server, UUID uuid) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(uuid) instanceof Mob mob && isCompanion(mob)) return mob;
        }
        return null;
    }

    /** The player's companions that are loaded and near them (same dimension, within {@code range}). */
    public static List<Mob> nearby(ServerPlayer player, double range) {
        List<Mob> found = new ArrayList<>();
        for (PlayerCompanions.Entry entry : records(player).entries()) {
            if (entry.place != PlayerCompanions.Place.OUT) continue;
            if (player.level().getEntity(entry.uuid) instanceof Mob mob && isCompanion(mob) && mob.distanceToSqr(player) <= range * range) {
                found.add(mob);
            }
        }
        return found;
    }

    // ------------------------------------------------------------------ claiming

    /** Why a claim was refused, or null when it worked. */
    public static @Nullable Component claimStarter(ServerPlayer player, Identifier speciesId, String name) {
        return claimStarter(player, speciesId, name, "");
    }

    /**
     * Why a claim was refused, or null when it worked. {@code colour}: the coat picked on the starter screen, one of the
     * species' colours; anything else (or empty) leaves it the colour its mob is born with.
     */
    public static @Nullable Component claimStarter(ServerPlayer player, Identifier speciesId, String name, String colour) {
        PlayerCompanions records = records(player);
        if (records.claimed) return Component.translatable("starterpets.message.already_claimed");
        Optional<CompanionSpecies> species = SpeciesRegistry.server().get(speciesId);
        if (species.isEmpty() || !species.get().starter()) return Component.translatable("starterpets.message.not_a_starter");
        Mob mob = create(player, speciesId, species.get(), cleanName(name, speciesId), colour);
        if (mob == null) return Component.translatable("starterpets.message.cannot_spawn");
        records.claimed = true;
        saveRecords(player, records);
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 7, 0.4, 0.3, 0.4, 0.0);
        level.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.6f, 1.4f);
        player.sendSystemMessage(Component.translatable("starterpets.message.claimed", mob.getName(),
                Component.translatable(CompanionSpecies.nameKey(speciesId))));
        return null;
    }

    /** Trims a name to something that fits; a blank name becomes the species' name. */
    public static String cleanName(String name, Identifier speciesId) {
        String clean = name == null ? "" : name.strip().replaceAll("[\\p{Cntrl}§]", "");
        if (clean.length() > MAX_NAME) clean = clean.substring(0, MAX_NAME).strip();
        return clean;
    }

    /** Makes a new companion of {@code species} for {@code player}, next to them, and records it. */
    public static @Nullable Mob create(ServerPlayer player, Identifier speciesId, CompanionSpecies species, String name) {
        return create(player, speciesId, species, name, "");
    }

    /** As {@link #create(ServerPlayer, Identifier, CompanionSpecies, String)}, in the coat {@code colour} if the species offers it. */
    public static @Nullable Mob create(ServerPlayer player, Identifier speciesId, CompanionSpecies species, String name, String colour) {
        ServerLevel level = player.level();
        Entity entity = species.entity().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (!(entity instanceof Mob mob)) {
            if (entity != null) entity.discard();
            return null;
        }
        Vec3 at = spotNear(player);
        mob.snapTo(at.x, at.y, at.z, player.getYRot() + 180, 0);
        net.neoforged.neoforge.event.EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        if (mob instanceof net.minecraft.world.entity.AgeableMob ageable) ageable.setAge(0);
        // After the spawn rules, which pick a coat for the biome or at random.
        boolean coloured = SpeciesColours.apply(mob, species, colour);
        Item favourite = species.favouriteFoods().isEmpty() ? null
                : species.favouriteFoods().get(level.getRandom().nextInt(species.favouriteFoods().size()));
        CompanionData data = CompanionData.create(player.getUUID(), speciesId, name, Personality.random(level.getRandom()), favourite, 20);
        if (coloured) data.colour = colour;
        mob.setData(ModAttachments.COMPANION, data);
        CompanionBehaviour.makeCompanion(mob, player, data);
        // Recorded before it joins the world: a companion that joins without a record is treated as released.
        PlayerCompanions records = records(player);
        records.add(new PlayerCompanions.Entry(mob.getUUID(), data.copy(), Optional.empty(), PlayerCompanions.Place.OUT));
        saveRecords(player, records);
        if (!level.addFreshEntity(mob)) {
            records.remove(mob.getUUID());
            saveRecords(player, records);
            return null;
        }
        return mob;
    }

    /** A spot beside the player for a companion to appear: their feet, one block back from where they look. */
    private static Vec3 spotNear(ServerPlayer player) {
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0e-4) look = new Vec3(0, 0, 1);
        Vec3 ahead = player.position().add(look.normalize().scale(1.5));
        BlockPos pos = BlockPos.containing(ahead);
        if (player.level().getBlockState(pos).isSuffocating(player.level(), pos)
                || !player.level().getBlockState(pos.below()).isFaceSturdy(player.level(), pos.below(), net.minecraft.core.Direction.UP)) {
            return player.position();
        }
        return new Vec3(pos.getX() + 0.5, player.getY(), pos.getZ() + 0.5);
    }

    // ------------------------------------------------------------------ saving and bringing back

    /** Saves the mob into its owner's record, for bringing it back later. */
    public static void snapshot(Mob mob, PlayerCompanions.Entry entry) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        if (mob.save(out)) {
            entry.snapshot = out.buildResult();
        }
        entry.data = data(mob).copy();
    }

    /** Puts the companion away: saved into its owner's records and removed from the world. */
    public static boolean store(ServerPlayer owner, UUID uuid) {
        PlayerCompanions records = records(owner);
        PlayerCompanions.Entry entry = records.get(uuid);
        if (entry == null || entry.place == PlayerCompanions.Place.STORED) return false;
        Mob mob = find(owner.level().getServer(), uuid);
        if (mob != null) {
            if (data(mob).isDowned(mob.level().getGameTime())) return false;
            ((ServerLevel) mob.level()).sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + 0.5, mob.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
            snapshot(mob, entry);
            mob.discard();
        }
        entry.place = PlayerCompanions.Place.STORED;
        saveRecords(owner, records);
        return true;
    }

    /**
     * Brings the companion to its owner: teleports it if it's loaded, otherwise makes it again from its saved copy (an
     * older copy that loads later removes itself, see {@link #isOutdated}).
     */
    public static @Nullable Mob summon(ServerPlayer owner, UUID uuid) {
        PlayerCompanions records = records(owner);
        PlayerCompanions.Entry entry = records.get(uuid);
        if (entry == null) return null;
        Mob mob = find(owner.level().getServer(), uuid);
        if (mob != null && entry.place == PlayerCompanions.Place.OUT) {
            Mob moved = teleportTo(mob, owner);
            if (moved != null) {
                CompanionData data = data(moved).copy();
                data.mode = Mode.FOLLOW;
                data.post = null;
                update(moved, data);
            }
            return moved;
        }
        return respawn(owner, entry, Mode.FOLLOW);
    }

    /** Makes the companion again beside its owner from its record (its saved copy, or a fresh mob if there's none). */
    public static @Nullable Mob respawn(ServerPlayer owner, PlayerCompanions.Entry entry, Mode mode) {
        ServerLevel level = owner.level();
        PlayerCompanions records = records(owner);
        Optional<CompanionSpecies> species = SpeciesRegistry.server().get(entry.data.species);
        Mob mob = null;
        if (entry.snapshot != null) {
            CompoundTag tag = entry.snapshot.copy();
            tag.remove("UUID");
            Optional<Entity> loaded = Optional.empty();
            Optional<EntityType<?>> type = EntityType.by(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            if (type.isPresent()) {
                loaded = EntityType.create(type.get(), TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag), level, EntitySpawnReason.LOAD);
            }
            if (loaded.isPresent() && loaded.get() instanceof Mob m) mob = m;
        }
        if (mob == null) {
            if (species.isEmpty()) return null;
            Entity entity = species.get().entity().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (!(entity instanceof Mob m)) return null;
            mob = m;
            // Made afresh, with no saved copy: give it back the coat its owner picked.
            SpeciesColours.apply(mob, species.get(), entry.data.colour);
        }
        mob.setUUID(entry.uuid);
        Vec3 at = spotNear(owner);
        mob.snapTo(at.x, at.y, at.z, owner.getYRot() + 180, 0);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.fallDistance = 0;
        CompanionData data = entry.data.copy();
        data.generation++;
        data.mode = mode;
        if (mode == Mode.FOLLOW) data.post = null;
        mob.setData(ModAttachments.COMPANION, data);
        CompanionBehaviour.makeCompanion(mob, owner, data);
        // An entity with this UUID may still be loaded (a dimension we don't look in, or one being removed): it would
        // stop the new one being added. find() checked the loaded ones, so drop any stale one here.
        Mob old = find(level.getServer(), entry.uuid);
        if (old != null) old.discard();
        // The record is updated first, so the join check sees this copy as the current one.
        PlayerCompanions.Place before = entry.place;
        CompanionData previous = entry.data;
        entry.data = data.copy();
        entry.place = PlayerCompanions.Place.OUT;
        saveRecords(owner, records);
        if (!level.addFreshEntity(mob)) {
            entry.data = previous;
            entry.place = before;
            saveRecords(owner, records);
            return null;
        }
        level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + 0.5, mob.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        return mob;
    }

    /** Moves the companion next to its owner, across dimensions too. Returns the mob at the new place. */
    public static @Nullable Mob teleportTo(Mob mob, ServerPlayer owner) {
        Vec3 at = spotNear(owner);
        Entity moved = mob.teleport(new net.minecraft.world.level.portal.TeleportTransition(owner.level(), at, Vec3.ZERO,
                owner.getYRot() + 180, 0, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
        if (moved instanceof Mob m) {
            m.getNavigation().stop();
            m.fallDistance = 0;
            return m;
        }
        return null;
    }

    /** Whether a loaded companion is an older copy than its owner's record says (it was summoned again since). */
    public static boolean isOutdated(Mob mob, PlayerCompanions.@Nullable Entry entry) {
        CompanionData data = data(mob);
        if (entry == null) return false;
        return entry.place == PlayerCompanions.Place.STORED || data.generation < entry.data.generation;
    }

    /** Takes the companion out of its owner's records and frees the mob (it stays as an ordinary mob). */
    public static void release(ServerPlayer owner, UUID uuid) {
        PlayerCompanions records = records(owner);
        records.remove(uuid);
        saveRecords(owner, records);
        Mob mob = find(owner.level().getServer(), uuid);
        if (mob != null) {
            CompanionBehaviour.release(mob);
        }
    }

    /** Resets the player: releases every companion and lets them pick a starter again. */
    public static void reset(ServerPlayer player) {
        for (PlayerCompanions.Entry entry : List.copyOf(records(player).entries())) {
            release(player, entry.uuid);
        }
        PlayerCompanions records = records(player);
        records.claimed = false;
        saveRecords(player, records);
        StarterPets.LOGGER.debug("Reset companions of {}", player.getGameProfile().name());
    }

    /** The companion's display name: its own name, or its species' name. */
    public static Component displayName(CompanionData data) {
        return data.name.isBlank() ? Component.translatable(CompanionSpecies.nameKey(data.species)) : Component.literal(data.name);
    }

    public static int xpForNextLevel(int level) {
        return 50 + 25 * level;
    }

    public static int maxLevel() {
        return ModConfigs.get(ModConfigs.SERVER.maxLevel);
    }
}

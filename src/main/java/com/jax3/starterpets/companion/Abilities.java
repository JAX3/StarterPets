package com.jax3.starterpets.companion;

import com.jax3.starterpets.compat.Mc;
import com.jax3.starterpets.config.ModConfigs;
import com.jax3.starterpets.species.Ability;
import com.jax3.starterpets.species.CompanionSpecies;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What companion abilities do. Passives run from the companion's tick; the active one when its owner asks. */
public final class Abilities {
    /** Auras are topped up when they have less than this left, so effects that act on a timer (regeneration) still act. */
    private static final int AURA_REFRESH = 40;
    private static final int AURA_DURATION = 100;

    private static final java.util.Set<String> SLIMES = java.util.Set.of("minecraft:slime", "minecraft:magma_cube");

    private Abilities() {}

    /** Ability strength: ranges and durations grow 2% a level. */
    public static double strength(CompanionData data) {
        return 1.0 + 0.02 * (data.level - 1);
    }

    public static double range(Ability ability, CompanionData data) {
        return ability.range() * strength(data);
    }

    public static int duration(Ability ability, CompanionData data) {
        return (int) Math.round(ability.duration() * strength(data));
    }

    /** Ticks between uses of the active ability: shorter with friendship (up to 30% at 100). */
    public static int cooldownTicks(CompanionSpecies species, CompanionData data) {
        double friendship = Mth.clamp(data.friendship, 0, 100) / 100.0;
        return (int) Math.round(species.cooldown() * 20 * (1.0 - 0.3 * friendship) * ModConfigs.get(ModConfigs.SERVER.cooldownMultiplier));
    }

    // ------------------------------------------------------------------ passives

    static void tickPassives(Mob mob, CompanionData data, CompanionSpecies species, ServerPlayer owner, ServerLevel level) {
        long time = level.getGameTime();
        // Collect runs on its own interval (the Allay's is quicker than once a second); the rest once a second.
        for (Ability ability : species.passives()) {
            if (ability.type() == Ability.Type.COLLECT && time % ability.interval() == mob.getId() % ability.interval()) {
                collect(mob, owner, level, range(ability, data), ability.stacks());
            }
        }
        if (time % 20 != mob.getId() % 20) return;
        for (Ability ability : species.passives()) {
            switch (ability.type()) {
                case AURA -> aura(mob, data, ability, owner);
                case COLLECT -> { } // above, on its own interval
                case DETECT -> warn(mob, data, ability, owner, level);
                case GROW -> {
                    if (time % 100 == mob.getId() % 100 && level.getRandom().nextInt(2) == 0) grow(mob, level, range(ability, data), 1);
                }
                case BOOST, PROTECT -> { } // boost is active only; protect is part of picking targets
            }
        }
    }

    private static boolean conditionHolds(Ability ability, ServerPlayer owner) {
        return switch (ability.condition()) {
            case ALWAYS -> true;
            case IN_WATER -> owner.isInWater();
            case SNEAKING -> owner.isShiftKeyDown();
        };
    }

    private static void aura(Mob mob, CompanionData data, Ability ability, ServerPlayer owner) {
        if (mob.distanceTo(owner) > range(ability, data) || !conditionHolds(ability, owner)) return;
        for (Ability.EffectEntry entry : ability.effects()) {
            MobEffectInstance current = owner.getEffect(entry.effect());
            if (current != null && (current.getAmplifier() > entry.amplifier() || current.getDuration() > AURA_REFRESH)) continue;
            owner.addEffect(new MobEffectInstance(entry.effect(), AURA_DURATION, entry.amplifier(), true, false, true), mob);
        }
    }

    /**
     * Whether a companion of {@code owner} would pick {@code item} up: not one a player threw (its owner, or someone
     * handing items over), and its owner has room. Drops from mobs, blocks and deaths have no thrower.
     */
    static boolean collectable(ItemEntity item, ServerPlayer owner) {
        if (!item.isAlive() || item.getOwner() instanceof net.minecraft.world.entity.player.Player) return false;
        var inventory = owner.getInventory();
        return inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(item.getItem()) >= 0;
    }

    /** Picks up loose items near the companion and gives them to its owner; at most {@code limit} stacks. */
    static int collect(Mob mob, ServerPlayer owner, ServerLevel level, double range, int limit) {
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(range),
                item -> !item.hasPickUpDelay() && collectable(item, owner));
        int taken = 0;
        for (ItemEntity item : items) {
            if (taken >= limit) break;
            ItemStack stack = item.getItem().copy();
            int before = stack.getCount();
            if (!owner.getInventory().add(stack)) {
                if (stack.getCount() == before) continue;
            }
            if (stack.isEmpty()) item.discard();
            else item.setItem(stack);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, item.getX(), item.getY() + 0.2, item.getZ(), 2, 0.1, 0.1, 0.1, 0.0);
            taken++;
        }
        if (taken > 0) {
            level.playSound(null, owner.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3f, 1.6f);
        }
        return taken;
    }

    /** Passive detection: warns its owner of a hostile mob nearby, at most every 10 seconds. */
    private static void warn(Mob mob, CompanionData data, Ability ability, ServerPlayer owner, ServerLevel level) {
        CompanionBehaviour.State state = CompanionBehaviour.state(mob);
        if (level.getGameTime() - state.warnedAt < 200) return;
        Optional<Mob> found = nearest(level, owner, range(ability, data), matcher(ability.target()));
        if (found.isEmpty()) return;
        state.warnedAt = level.getGameTime();
        owner.sendOverlayMessage(Component.translatable("starterpets.ability.warning", Companions.displayName(data),
                found.get().getName(), direction(owner.position(), found.get().position())));
        level.playSound(null, mob.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.5f, 1.8f);
    }

    /** Grows up to {@code count} crops or saplings near the companion one bone meal's worth. Returns how many grew. */
    static int grow(Mob mob, ServerLevel level, double range, int count) {
        int r = (int) Math.ceil(range);
        List<BlockPos> crops = new ArrayList<>();
        BlockPos centre = mob.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-r, -2, -r), centre.offset(r, 2, r))) {
            BlockState state = level.getBlockState(pos);
            if ((state.is(BlockTags.CROPS) || state.getBlock() instanceof net.minecraft.world.level.block.SaplingBlock) && pos.distSqr(centre) <= range * range) {
                crops.add(pos.immutable());
            }
        }
        java.util.Collections.shuffle(crops, new java.util.Random(level.getRandom().nextLong()));
        int grown = 0;
        for (BlockPos pos : crops) {
            if (grown >= count) break;
            if (Mc.bonemeal(level, pos, level.getBlockState(pos))) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.0);
                grown++;
            }
        }
        return grown;
    }

    // ------------------------------------------------------------------ active

    /** Uses the companion's active ability. Returns why it couldn't, or null when it worked. */
    public static @Nullable Component use(Mob mob, ServerPlayer owner) {
        CompanionData data = Companions.data(mob).copy();
        Optional<CompanionSpecies> species = Companions.species(data, false);
        if (species.isEmpty() || species.get().active().isEmpty()) return Component.translatable("starterpets.message.no_ability");
        ServerLevel level = (ServerLevel) mob.level();
        long time = level.getGameTime();
        if (data.isDowned(time)) return Component.translatable("starterpets.message.knocked_out", Companions.displayName(data));
        if (data.timers.abilityReadyAt() > time) {
            return Component.translatable("starterpets.message.cooldown", Companions.displayName(data),
                    (data.timers.abilityReadyAt() - time + 19) / 20);
        }
        if (owner.level() != level || mob.distanceTo(owner) > 32) return Component.translatable("starterpets.message.too_far", Companions.displayName(data));
        Ability ability = species.get().active().get();
        Component result = activate(mob, data, ability, owner, level);
        data.timers = data.timers.withAbilityReadyAt(time + cooldownTicks(species.get(), data));
        Companions.update(mob, data);
        Progression.addXp(mob, Progression.ABILITY_XP);
        level.sendParticles(ParticleTypes.ENCHANT, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 20, 0.4, 0.4, 0.4, 0.5);
        owner.sendOverlayMessage(result);
        return null;
    }

    /** Does the ability's work and returns what to tell the owner. */
    static Component activate(Mob mob, CompanionData data, Ability ability, ServerPlayer owner, ServerLevel level) {
        Component name = Companions.displayName(data);
        Component abilityName = Component.translatable(ability.name());
        double range = range(ability, data);
        int duration = duration(ability, data);
        switch (ability.type()) {
            case BOOST, AURA -> {
                List<LivingEntity> targets = new ArrayList<>();
                targets.add(owner);
                if (ability.allies()) {
                    targets.addAll(level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(range), e -> e != owner
                            && (Companions.isCompanion(e) && owner.getUUID().equals(Companions.data(e).owner)
                            || e instanceof TamableAnimal t && t.isOwnedBy(owner))));
                }
                for (LivingEntity target : targets) {
                    for (Ability.EffectEntry entry : ability.effects()) {
                        target.addEffect(new MobEffectInstance(entry.effect(), duration, entry.amplifier()), mob);
                    }
                }
                level.playSound(null, mob.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.NEUTRAL, 0.6f, 1.5f);
                return Component.translatable("starterpets.ability.used.boost", name, abilityName, targets.size());
            }
            case COLLECT -> {
                int taken = collect(mob, owner, level, range, Integer.MAX_VALUE);
                return Component.translatable("starterpets.ability.used.collect", name, abilityName, taken);
            }
            case GROW -> {
                int grown = grow(mob, level, range, 12) + grow(mob, level, range, 12);
                return Component.translatable("starterpets.ability.used.grow", name, abilityName, grown);
            }
            case DETECT -> {
                if (ability.target() == Ability.Target.CONTAINERS) {
                    List<BlockPos> found = containers(level, owner.blockPosition(), range);
                    for (BlockPos pos : found) {
                        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 12, 0.1, 0.6, 0.1, 0.01);
                    }
                    if (found.isEmpty()) return Component.translatable("starterpets.ability.used.detect_none", name, abilityName);
                    BlockPos nearest = found.stream().min(Comparator.comparingDouble(p -> p.distSqr(owner.blockPosition()))).get();
                    return Component.translatable("starterpets.ability.used.containers", name, found.size(),
                            direction(owner.position(), Vec3.atCenterOf(nearest)));
                }
                List<Mob> found = level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(range), matcher(ability.target()));
                for (Mob m : found) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, duration, 0), mob);
                if (found.isEmpty()) return Component.translatable("starterpets.ability.used.detect_none", name, abilityName);
                return Component.translatable("starterpets.ability.used.detect", name, found.size());
            }
            case PROTECT -> {
                return Component.translatable("starterpets.ability.used.boost", name, abilityName, 0);
            }
        }
        return abilityName;
    }

    private static Predicate<Mob> matcher(Ability.Target target) {
        return switch (target) {
            case SLIMES -> m -> m.isAlive() && SLIMES.contains(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString());
            default -> m -> m.isAlive() && m instanceof Enemy && !Companions.isCompanion(m);
        };
    }

    private static Optional<Mob> nearest(ServerLevel level, ServerPlayer owner, double range, Predicate<Mob> filter) {
        return level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(range), filter).stream()
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(owner)));
    }

    /** Block entities that hold items (chests, barrels, hoppers, furnaces...) within {@code range}. */
    static List<BlockPos> containers(ServerLevel level, BlockPos centre, double range) {
        List<BlockPos> found = new ArrayList<>();
        int r = (int) Math.ceil(range);
        for (int cx = (centre.getX() - r) >> 4; cx <= (centre.getX() + r) >> 4; cx++) {
            for (int cz = (centre.getZ() - r) >> 4; cz <= (centre.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof Container && be.getBlockPos().distSqr(centre) <= range * range) found.add(be.getBlockPos());
                }
            }
        }
        return found;
    }

    /** "north", "south-east" and so on, from {@code from} towards {@code to}. */
    static Component direction(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double angle = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = north, 90 = east
        int sector = Math.floorMod((int) Math.round(angle / 45.0), 8);
        String[] names = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};
        return Component.translatable("starterpets.direction." + names[sector]);
    }
}

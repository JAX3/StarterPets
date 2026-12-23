package com.jax3.starterpets.companion;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.config.ModConfigs;
import com.jax3.starterpets.species.Ability;
import com.jax3.starterpets.species.CompanionSpecies;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LandOnOwnersShoulderGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * How a companion moves and fights. The mob keeps its vanilla goals for everything else (looking around, idling,
 * swimming); this steers it while it's away from where it should be, holds it still when told to, and picks its
 * fights. Mobs run by goals are steered with their navigation, with the goals' movement paused; mobs run by a brain
 * (axolotl, frog, allay) are steered by setting where their brain walks to.
 */
public final class CompanionBehaviour {
    private static final Identifier LEVEL_MODIFIER = StarterPets.id("companion_level");
    /** Within this of its target it stops steering and lets the mob idle. */
    private static final double CLOSE = 3.5;
    /** Wandering companions roam this far from their post. */
    private static final double WANDER_RADIUS = 12;
    /** Guarding companions keep within this of their post, and fight hostile mobs this close to it. */
    private static final double GUARD_RADIUS = 10;
    /** Protecting companions fight what threatens their owner within this. */
    private static final double PROTECT_RADIUS = 16;

    /** Per-mob state that doesn't need saving. */
    private static final Map<Mob, State> STATE = new WeakHashMap<>();

    static final class State {
        @Nullable LivingEntity target;
        int attackCooldown;
        @Nullable Vec3 lastPos;
        double travelled;
        long warnedAt;
        boolean steering;
        /** The loose item it's going after (a collector that seeks), or null. */
        @Nullable ItemEntity seeking;
    }

    static State state(Mob mob) {
        return STATE.computeIfAbsent(mob, m -> new State());
    }

    private CompanionBehaviour() {}

    /** Turns the mob into its owner's companion: tames it if it can be tamed, keeps it loaded, names it. */
    public static void makeCompanion(Mob mob, ServerPlayer owner, CompanionData data) {
        mob.setPersistenceRequired();
        if (mob instanceof TamableAnimal tamable && !tamable.isOwnedBy(owner)) {
            tamable.tame(owner);
        }
        if (!data.name.isBlank()) mob.setCustomName(Component.literal(data.name));
        prepare(mob);
        applyLevel(mob, data, true);
    }

    /**
     * Removes the vanilla goals that fight being a companion: running from players, panicking, landing on shoulders,
     * and stops it picking up items.
     * Goals aren't saved, so this runs again each time the mob is loaded.
     */
    public static void prepare(Mob mob) {
        mob.setCanPickUpLoot(false); // a fox or allay would keep what its collect ability should hand over
        mob.goalSelector.removeAllGoals(goal -> goal instanceof AvoidEntityGoal<?> || goal instanceof PanicGoal
                || goal instanceof LandOnOwnersShoulderGoal);
        if (mob instanceof Allay allay && mob.getData(com.jax3.starterpets.registry.ModAttachments.COMPANION).owner != null) {
            allay.getBrain().setMemory(MemoryModuleType.LIKED_PLAYER, mob.getData(com.jax3.starterpets.registry.ModAttachments.COMPANION).owner);
        }
    }

    /** Makes the mob an ordinary mob again (when released or reset). */
    public static void release(Mob mob) {
        mob.removeData(com.jax3.starterpets.registry.ModAttachments.COMPANION);
        for (Holder<Attribute> attribute : SCALED) {
            AttributeInstance instance = mob.getAttribute(attribute);
            if (instance != null) instance.removeModifier(LEVEL_MODIFIER);
        }
        resumeGoals(mob);
        mob.setNoAi(false);
        com.jax3.starterpets.compat.Mc.setInvulnerable(mob, false);
        STATE.remove(mob);
    }

    private static final List<Holder<Attribute>> SCALED = List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.MOVEMENT_SPEED);

    private static String key(Holder<Attribute> attribute) {
        if (attribute == Attributes.MAX_HEALTH) return "max_health";
        if (attribute == Attributes.ATTACK_DAMAGE) return "attack_damage";
        if (attribute == Attributes.ARMOR) return "armor";
        return "movement_speed";
    }

    /** Sets the level bonuses on its attributes; {@code heal} tops its health up to the new maximum. */
    public static void applyLevel(Mob mob, CompanionData data, boolean heal) {
        Optional<CompanionSpecies> species = Companions.species(data, mob.level().isClientSide());
        if (species.isEmpty()) return;
        for (Holder<Attribute> attribute : SCALED) {
            AttributeInstance instance = mob.getAttribute(attribute);
            if (instance == null) continue;
            instance.removeModifier(LEVEL_MODIFIER);
            double bonus = species.get().perLevel(key(attribute)) * (data.level - 1);
            if (bonus != 0) {
                AttributeModifier.Operation op = attribute == Attributes.MOVEMENT_SPEED
                        ? AttributeModifier.Operation.ADD_MULTIPLIED_BASE : AttributeModifier.Operation.ADD_VALUE;
                instance.addPermanentModifier(new AttributeModifier(LEVEL_MODIFIER, bonus, op));
            }
        }
        if (heal) mob.setHealth(mob.getMaxHealth());
        else if (mob.getHealth() > mob.getMaxHealth()) mob.setHealth(mob.getMaxHealth());
    }

    /** How hard it hits: its attack attribute if it has one, else from its combat rating. Grows with level. */
    public static float attackDamage(Mob mob, CompanionData data, CompanionSpecies species) {
        AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) return (float) attack.getValue();
        return (float) (1.0 + species.ratings().combat() * 0.75 + species.perLevel("attack_damage") * (data.level - 1));
    }

    public static boolean canFight(CompanionSpecies species) {
        return species.ratings().combat() >= 2;
    }

    // ------------------------------------------------------------------ ticking

    /** Runs every tick for a loaded companion on the server. */
    public static void tick(Mob mob, CompanionData data, ServerLevel level) {
        long time = level.getGameTime();
        if (data.isDowned(time)) {
            KnockOut.tickDowned(mob, data, level);
            return;
        }
        if (data.timers.downedUntil() > 0) {
            KnockOut.revive(mob, 0.25f); // got up on its own
            data = Companions.data(mob);
        }
        Optional<CompanionSpecies> species = Companions.species(data, false);
        if (species.isEmpty()) return;
        ServerPlayer owner = Companions.owner(level.getServer(), data);
        if (mob instanceof net.minecraft.world.entity.animal.axolotl.Axolotl) mob.setAirSupply(mob.getMaxAirSupply());
        mob.fallDistance = 0; // companions don't take fall damage (they follow their owner off ledges)

        State state = state(mob);
        if (state.attackCooldown > 0) state.attackCooldown--;
        pickTarget(mob, data, species.get(), owner, state, level);

        if (state.target != null) {
            fight(mob, data, species.get(), state, level);
        } else {
            move(mob, data, species.get(), owner, state, level);
        }

        if (owner != null && owner.level() == level) {
            Abilities.tickPassives(mob, data, species.get(), owner, level);
            Progression.tickExploring(mob, data, owner, level, state);
        }
        if (time % 200 == mob.getId() % 200 && level.getRandom().nextInt(3) == 0) idleParticles(mob, data, level);
    }

    private static void move(Mob mob, CompanionData data, CompanionSpecies species, @Nullable ServerPlayer owner, State state,
                             ServerLevel level) {
        if (data.mode != Mode.FOLLOW && data.mode != Mode.WANDER) state.seeking = null;
        switch (data.mode) {
            case FOLLOW -> {
                if (owner == null || owner.level() != mob.level() || owner.isSpectator()) {
                    holdStill(mob, false);
                    return;
                }
                double distance = mob.distanceTo(owner);
                if (distance > ModConfigs.get(ModConfigs.SERVER.teleportDistance) && owner.onGround()) {
                    Companions.teleportTo(mob, owner);
                    stopSteering(mob, state);
                } else if (seek(mob, data, species, owner, owner.position(), state, level)) {
                    sit(mob, false);
                } else if (distance > CLOSE + 2) {
                    steer(mob, owner.position(), owner, distance > 10 ? 1.4 : 1.1, state);
                } else if (distance < CLOSE) {
                    stopSteering(mob, state);
                }
                sit(mob, false);
            }
            case SIT -> {
                holdStill(mob, true);
            }
            case STAY -> {
                holdStill(mob, false);
            }
            case WANDER, GUARD -> {
                sit(mob, false);
                BlockPos post = data.post != null ? data.post : mob.blockPosition();
                double radius = data.mode == Mode.WANDER ? WANDER_RADIUS : GUARD_RADIUS / 2;
                double distance = Math.sqrt(mob.distanceToSqr(Vec3.atBottomCenterOf(post)));
                if (data.mode == Mode.WANDER && owner != null && owner.level() == level
                        && seek(mob, data, species, owner, Vec3.atBottomCenterOf(post), state, level)) {
                    return;
                }
                if (distance > radius) {
                    steer(mob, Vec3.atBottomCenterOf(post), null, 1.1, state);
                } else if (distance < radius - 2) {
                    stopSteering(mob, state);
                }
            }
        }
    }

    /**
     * A collector that seeks (its passive collect has a {@code seek} radius, as the Allay's does) goes after the nearest
     * loose item its owner would take within that radius of {@code around}: its owner when following, its post when
     * wandering. Items already in its reach are left to the passive. Returns whether it's going after one.
     */
    private static boolean seek(Mob mob, CompanionData data, CompanionSpecies species, ServerPlayer owner, Vec3 around,
                                State state, ServerLevel level) {
        Ability collect = null;
        for (Ability a : species.passives()) {
            if (a.type() == Ability.Type.COLLECT && a.seek() > 0) collect = a;
        }
        if (collect == null) {
            state.seeking = null;
            return false;
        }
        double radius = collect.seek() * Abilities.strength(data);
        double reach = Abilities.range(collect, data);
        ItemEntity item = state.seeking;
        if (item != null && (item.level() != level || item.position().distanceTo(around) > radius || !Abilities.collectable(item, owner))) {
            item = null;
        }
        if (item == null && level.getGameTime() % 10 == mob.getId() % 10) {
            item = level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(around, radius * 2, radius * 2, radius * 2),
                            i -> Abilities.collectable(i, owner) && i.position().distanceTo(around) <= radius
                                    && !mob.getBoundingBox().inflate(reach).contains(i.position()))
                    .stream().min(java.util.Comparator.comparingDouble(i -> i.distanceToSqr(mob))).orElse(null);
        }
        state.seeking = item;
        if (item == null) return false;
        steer(mob, item.position(), null, 1.4, state);
        return true;
    }

    private static void pickTarget(Mob mob, CompanionData data, CompanionSpecies species, @Nullable ServerPlayer owner, State state, ServerLevel level) {
        if (state.target != null && (!state.target.isAlive() || state.target.level() != level
                || state.target.distanceToSqr(mob) > 32 * 32 || data.passive || data.mode == Mode.SIT || data.mode == Mode.STAY)) {
            state.target = null;
        }
        if (data.passive || !canFight(species) || data.mode == Mode.SIT || data.mode == Mode.STAY) return;
        if (state.target != null || level.getGameTime() % 10 != mob.getId() % 10) return;
        boolean protects = species.passives().stream().anyMatch(a -> a.type() == Ability.Type.PROTECT);
        if (owner != null && owner.level() == level && (protects || data.mode == Mode.FOLLOW) && mob.distanceTo(owner) < PROTECT_RADIUS) {
            LivingEntity attacker = owner.getLastHurtByMob();
            if (valid(attacker, owner, mob) && owner.tickCount - owner.getLastHurtByMobTimestamp() < 100) {
                state.target = attacker;
                return;
            }
            if (protects) {
                LivingEntity attacked = owner.getLastHurtMob();
                if (valid(attacked, owner, mob) && owner.tickCount - owner.getLastHurtMobTimestamp() < 100) {
                    state.target = attacked;
                    return;
                }
            }
        }
        if (data.mode == Mode.GUARD) {
            BlockPos post = data.post != null ? data.post : mob.blockPosition();
            List<Mob> hostiles = level.getEntitiesOfClass(Mob.class, new AABB(post).inflate(GUARD_RADIUS),
                    m -> m instanceof Enemy && m.isAlive() && !Companions.isCompanion(m));
            hostiles.stream().min((a, b) -> Double.compare(a.distanceToSqr(mob), b.distanceToSqr(mob)))
                    .ifPresent(m -> state.target = m);
        }
    }

    private static boolean valid(@Nullable LivingEntity target, ServerPlayer owner, Mob mob) {
        if (target == null || !target.isAlive() || target == mob || target.level() != mob.level()) return false;
        if (target instanceof net.minecraft.world.entity.player.Player) return false; // never fights players
        if (Companions.isCompanion(target)) return false;
        return !(target instanceof TamableAnimal t && t.isOwnedBy(owner));
    }

    private static void fight(Mob mob, CompanionData data, CompanionSpecies species, State state, ServerLevel level) {
        LivingEntity target = state.target;
        mob.getLookControl().setLookAt(target, 30, 30);
        double reach = mob.getBbWidth() * 0.5 + target.getBbWidth() * 0.5 + 1.2;
        if (mob.distanceTo(target) > reach) {
            steer(mob, target.position(), target, 1.3, state);
        } else if (state.attackCooldown == 0) {
            com.jax3.starterpets.compat.Mc.swing(mob);
            boolean hit = target.hurtServer(level, level.damageSources().mobAttack(mob), attackDamage(mob, data, species));
            state.attackCooldown = 20;
            if (hit && !target.isAlive()) state.target = null;
        }
    }

    private static boolean usesBrain(Mob mob) {
        return mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED);
    }

    private static void steer(Mob mob, Vec3 to, @Nullable LivingEntity following, double speed, State state) {
        state.steering = true;
        if (usesBrain(mob)) {
            WalkTarget target = following != null ? new WalkTarget(new EntityTracker(following, false), (float) speed, 2)
                    : new WalkTarget(new BlockPosTracker(BlockPos.containing(to)), (float) speed, 2);
            mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, target);
            return;
        }
        mob.goalSelector.disableControlFlag(Goal.Flag.MOVE);
        mob.goalSelector.disableControlFlag(Goal.Flag.JUMP);
        if (mob.tickCount % 10 == 0 || mob.getNavigation().isDone()) {
            if (following != null) mob.getNavigation().moveTo(following, speed);
            else mob.getNavigation().moveTo(to.x, to.y, to.z, speed);
        }
    }

    private static void stopSteering(Mob mob, State state) {
        if (!state.steering) return;
        state.steering = false;
        if (usesBrain(mob)) {
            mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        } else {
            mob.getNavigation().stop();
            resumeGoals(mob);
        }
    }

    private static void holdStill(Mob mob, boolean sitting) {
        State state = state(mob);
        state.steering = true; // so a later stopSteering hands control back to the goals
        sit(mob, sitting);
        mob.getNavigation().stop();
        if (usesBrain(mob)) {
            mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(mob.blockPosition(), 0.0f, 0));
        } else {
            mob.goalSelector.disableControlFlag(Goal.Flag.MOVE);
            mob.goalSelector.disableControlFlag(Goal.Flag.JUMP);
        }
        Vec3 motion = mob.getDeltaMovement();
        if (mob.onGround() || mob.isInWater()) mob.setDeltaMovement(0, motion.y, 0);
    }

    private static void sit(Mob mob, boolean sitting) {
        if (mob instanceof TamableAnimal tamable && tamable.isOrderedToSit() != sitting) {
            tamable.setOrderedToSit(sitting);
            tamable.setInSittingPose(sitting);
        }
    }

    static void resumeGoals(Mob mob) {
        mob.goalSelector.enableControlFlag(Goal.Flag.MOVE);
        mob.goalSelector.enableControlFlag(Goal.Flag.JUMP);
    }

    /** Sets a new order. Posts go where the companion is standing now. */
    public static void command(Mob mob, Mode mode) {
        CompanionData data = Companions.data(mob).copy();
        data.mode = mode;
        data.post = mode.usesPost() ? mob.blockPosition() : null;
        State state = state(mob);
        state.target = null;
        if (mode == Mode.FOLLOW || mode == Mode.WANDER || mode == Mode.GUARD) {
            state.steering = true;
            stopSteering(mob, state);
        }
        sit(mob, mode == Mode.SIT);
        Companions.update(mob, data);
    }

    /** Hearts, notes and so on now and then, by personality. */
    private static void idleParticles(Mob mob, CompanionData data, ServerLevel level) {
        var particle = switch (data.personality) {
            case PLAYFUL, LOYAL -> ParticleTypes.HEART;
            case CURIOUS, ENERGETIC -> ParticleTypes.NOTE;
            case PROTECTIVE -> ParticleTypes.CRIT;
            case SLEEPY -> ParticleTypes.CLOUD;
            case SHY -> ParticleTypes.SMOKE;
            case MISCHIEVOUS -> ParticleTypes.WITCH;
        };
        level.sendParticles(particle, mob.getX(), mob.getY() + mob.getBbHeight() + 0.3, mob.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
    }
}
